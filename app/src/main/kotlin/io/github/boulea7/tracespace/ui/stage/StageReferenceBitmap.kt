/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/ReferenceImage.kt
 * （`decodeReferenceBitmap` 的 2048 长边 / 软件解码 / sRGB 色彩空间与
 * IO 线程加载语义，upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * TraceSpace 的内置 16 张线稿是 Compose 程序化矢量（`ui/art/BundledLineArt.kt`），
 * 不经过位图；本加载器只服务导入参考图：从应用私有副本
 * `filesDir/tracespace/<ReferenceItem.storedFile>` 解码，缺失时回退
 * `cache/thumb/<id>.png`。解码在 IO 调度器，切换参考时回收旧位图。
 */
package io.github.boulea7.tracespace.ui.stage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import io.github.boulea7.tracespace.core.CalibrationConstants
import io.github.boulea7.tracespace.core.ReferenceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Stage 纸面面板用的参考位图；内置线稿返回 null（由 [StagePaperPanel]
 * 直接绘制矢量路径）。导入图按上游冻结参数解码：长边 ≤ 2048、
 * `ALLOCATOR_SOFTWARE`、sRGB。任何失败返回 null——纸面无图但标定 / 准星
 * 主流程不受影响（docs/RUNTIME_WIRING.md §5）。
 */
@Composable
fun rememberStageReferenceBitmap(item: ReferenceItem?): Bitmap? {
    val context = LocalContext.current
    val currentItem by rememberUpdatedState(item)
    val bitmap by produceState<Bitmap?>(initialValue = null, currentItem?.id, currentItem?.storedFile) {
        val target = currentItem ?: return@produceState
        if (target.isBundled) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) { decodeStageReferenceBitmap(context, target) }
    }
    // 参考切换 / Stage 离开时回收「本 effect 持有的」那张位图。必须捕获
    // key 对应的实例：onDispose 若读 produceState 委托的当前值，key 切换时
    // 旧 effect 会误回收刚加载的新位图。
    DisposableEffect(bitmap) {
        val loaded = bitmap
        onDispose {
            loaded?.let { if (!it.isRecycled) runCatching { it.recycle() } }
        }
    }
    return bitmap
}

/** 阻塞解码（IO 调度器内调用）；优先私有原图，回退缩略图。 */
internal fun decodeStageReferenceBitmap(context: Context, item: ReferenceItem): Bitmap? {
    val base = File(context.filesDir, "tracespace")
    val original = item.storedFile?.let { File(base, it) }
    val thumb = File(base, "cache/thumb/${item.id}.png")
    val sourceFile = when {
        original?.exists() == true -> original
        thumb.exists() -> thumb
        else -> null
    } ?: return null
    return runCatching {
        if (sourceFile.name.endsWith(".png", ignoreCase = true) ||
            sourceFile.name.endsWith(".webp", ignoreCase = true)
        ) {
            // PNG / WebP 走 ImageDecoder 以套用 2048 / sRGB / 软件解码参数。
            decodeWithImageDecoder(ImageDecoder.createSource(sourceFile))
        } else {
            decodeWithBitmapFactory(sourceFile)
        }
    }.getOrNull()
}

private fun decodeWithImageDecoder(source: ImageDecoder.Source): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        require(width > 0 && height > 0)
        val factor = minOf(1.0, CalibrationConstants.DECODE_LONG_EDGE_PX.toDouble() /
            maxOf(width, height))
        decoder.setTargetSize(
            (width * factor).roundToInt().coerceAtLeast(1),
            (height * factor).roundToInt().coerceAtLeast(1),
        )
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
    }

/** JPEG 等格式的 BitmapFactory 兜底（同样限制长边 2048）。 */
private fun decodeWithBitmapFactory(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
    while (longEdge / sample > CalibrationConstants.DECODE_LONG_EDGE_PX) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}
