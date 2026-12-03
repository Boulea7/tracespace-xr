/*
 * TraceSpace Stage 纸面的线稿增强位图管线（docs/RUNTIME_WIRING.md §3）。
 *
 * 像素规则全部来自纯 Kotlin `core.LineArt`（冻结曲线与端点有 JVM 测试）；
 * 本文件只负责 Android 位图缩放 / 逐像素映射 / IO 调度与按
 * `referenceId + strengthBucket` 的 ≤6 张 LRU 缓存。增强位图以「白色 RGB +
 * 增强 alpha 遮罩」形式缓存，切换五色墨色时 `StagePaperPanel` 只换
 * `LineArt.inkMaskMatrix` ColorMatrix，不重算像素。
 *
 * 缓存桶粒度（`LineArt.strengthBucket`，0..10）是计划冻结的缓存折中：
 * 同一桶内的强度滑块复用同一张遮罩，增强按桶代表强度 `bucket * 10`
 * 计算（bucket=10 对应 strength=100）；滑块读数仍显示精确百分比。
 */
package io.github.boulea7.tracespace.ui.stage

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import io.github.boulea7.tracespace.core.LineArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 增强遮罩位图的线程安全 LRU 缓存。访问顺序 LinkedHashMap + `@Synchronized`；
 * 淘汰 / [clear] 时 recycle 位图。缓存所有权属于组合层（`PaperStageContent`
 * `remember` + `onDispose { clear() }`），消费方不得回收缓存内位图。
 */
class StageLineArtCache(private val maxSize: Int = MAX_CACHED_BITMAPS) {

    private val entries = LinkedHashMap<String, Bitmap>(16, 0.75f, true)

    @Synchronized
    fun peek(key: String): Bitmap? = entries[key]?.takeIf { !it.isRecycled }

    /** 取缓存；未命中时在调用线程（生产为 IO 调度器）执行 [producer] 并按 LRU 淘汰。 */
    @Synchronized
    fun getOrCreate(key: String, producer: () -> Bitmap): Bitmap {
        entries[key]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val bitmap = producer()
        entries[key] = bitmap
        while (entries.size > maxSize) {
            val eldestKey = entries.keys.firstOrNull() ?: break
            val eldest = entries.remove(eldestKey)
            if (eldest != null && eldest !== bitmap) {
                runCatching { if (!eldest.isRecycled) eldest.recycle() }
            }
        }
        return bitmap
    }

    @Synchronized
    fun clear() {
        entries.values.forEach { bitmap ->
            runCatching { if (!bitmap.isRecycled) bitmap.recycle() }
        }
        entries.clear()
    }

    companion object {
        const val MAX_CACHED_BITMAPS = 6
        const val BUCKET_STEP = 10

        fun cacheKey(referenceId: String, strength: Int): String =
            "$referenceId#${LineArt.strengthBucket(strength)}"

        /** 桶代表强度（0,10,…,100），作为遮罩像素曲线的输入。 */
        fun bucketStrength(strength: Int): Int =
            LineArt.strengthBucket(strength.coerceIn(0, 100)) * BUCKET_STEP
    }
}

/** 阻塞式增强：长边缩到 ≤1600 后逐像素映射为白色 RGB + 增强 alpha。 */
object StageLineArtEnhancer {

    fun enhanceMask(source: Bitmap, strength: Int): Bitmap {
        val bucketStrength = StageLineArtCache.bucketStrength(strength)
        val longEdge = maxOf(source.width, source.height)
        val factor = if (longEdge > WORK_LONG_EDGE_PX) {
            WORK_LONG_EDGE_PX.toFloat() / longEdge
        } else {
            1f
        }
        val work = if (factor < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * factor).toInt().coerceAtLeast(1),
                (source.height * factor).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            source
        }
        val width = work.width
        val height = work.height
        val pixels = IntArray(width * height)
        work.getPixels(pixels, 0, width, 0, 0, width, height)
        for (index in pixels.indices) {
            pixels[index] = LineArt.enhanceMaskArgb(pixels[index], bucketStrength)
        }
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        if (work !== source) work.recycle()
        return output
    }

    private const val WORK_LONG_EDGE_PX = 1_600
}

/**
 * Stage 纸面用的线稿增强遮罩：[enabled] 关闭 / 源位图缺失时返回 null
 * （面板回退普通五色着色）。解码源位图由 [rememberStageReferenceBitmap]
 * 在 IO 加载并在参考切换时回收；本钩子产出的是独立新位图，进 [cache]。
 * 任何异常返回 null——增强是渲染增强，失败不得影响标定 / 准星 / 普通着色。
 */
@Composable
fun rememberStageEnhancedMask(
    source: Bitmap?,
    referenceId: String?,
    enabled: Boolean,
    strength: Int,
    cache: StageLineArtCache,
): Bitmap? {
    val currentSource by rememberUpdatedState(source)
    val cacheKey = if (enabled && referenceId != null && source != null && !source.isRecycled) {
        StageLineArtCache.cacheKey(referenceId, strength)
    } else {
        null
    }

    val mask by produceState<Bitmap?>(initialValue = null, cacheKey) {
        val key = cacheKey
        if (key == null) {
            value = null
            return@produceState
        }
        cache.peek(key)?.let {
            value = it
            return@produceState
        }
        val sourceBitmap = currentSource
        if (sourceBitmap == null || sourceBitmap.isRecycled) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                // 缓存键按桶号（strength/10）生成，烘焙强度也必须用桶代表值
                // bucket*10（enhanceMask 内部同样归一化），保证键与烘焙曲线一致；
                // 桶内拖动滑块不会重启 produceState，故不能把首次原始强度传入。
                cache.getOrCreate(key) {
                    StageLineArtEnhancer.enhanceMask(
                        sourceBitmap,
                        StageLineArtCache.bucketStrength(strength),
                    )
                }
            }.getOrNull()
        }
    }
    return mask
}
