package io.github.boulea7.tracespace.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.provider.OpenableColumns
import io.github.boulea7.tracespace.core.ReferenceItem
import io.github.boulea7.tracespace.core.SourceKind
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor

/** 导入结果：成功携带入库条目；失败只给稳定错误（UI 映射完整句）。 */
sealed interface ImportOutcome {
    data class Ok(val item: ReferenceItem) : ImportOutcome
    data object Failed : ImportOutcome
}

/**
 * 参考图导入管线（SPEC §5.2 / §7.2）：
 * SAF / 分享 / GazeDrop 的 content URI → 复制字节到
 * `filesDir/tracespace/references/<id>.<ext>`（自持副本，URI 失效 / GazeDrop
 * 目录清理后仍可用）→ 校验主图可解码（边界 + 长边 ≤2048 采样解码）→
 * 读取原始宽高 → 生成 ≤320 px 缩略图到 `cache/thumb/<id>.png` →
 * 构造 [ReferenceItem]。
 *
 * 全部重活在注入的单线程 [ioExecutor] 上；回调切回 [mainHandler]。
 * 损坏 / 截断 / 不支持的图片在入库前即判失败：[import] 转成
 * [ImportOutcome.Failed]，控制器显示不可读错误且不 dispatch AddReference，
 * 当前参考保持不变（SPEC §5.2 验收 C）。
 */
class ReferenceImporter(
    private val appContext: Context,
    private val store: io.github.boulea7.tracespace.core.TraceStore,
    private val ioExecutor: Executor,
    private val mainHandler: Handler,
) {

    fun import(uri: Uri, channel: SourceKind, onResult: (ImportOutcome) -> Unit) {
        ioExecutor.execute {
            val outcome = try {
                ImportOutcome.Ok(doImport(uri, channel))
            } catch (_: Throwable) {
                ImportOutcome.Failed
            }
            mainHandler.post { onResult(outcome) }
        }
    }

    private fun doImport(uri: Uri, channel: SourceKind): ReferenceItem {
        val resolver = appContext.contentResolver
        val extension = resolveExtension(uri)
        val id = "imp-" + UUID.randomUUID().toString().replace("-", "").take(12)

        val referencesDir = File(store.rootDir, "references").apply { mkdirs() }
        val storedFile = "references/$id.$extension"
        val target = File(referencesDir, "$id.$extension")
        val thumbFile = File(store.rootDir, "cache/thumb/$id.png")

        var committed = false
        try {
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            } ?: throw IllegalStateException("Cannot open input stream for $uri")

            // 原始尺寸（仅解码边界，不分配全图）；边界非法即损坏 / 不支持。
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0) {
                throw IllegalStateException("Image bounds unreadable for $uri")
            }

            // 入库前可解码性校验：按长边 ≤2048 采样做一次真实解码，
            // 覆盖截断 / 损坏 / 解码器不支持的文件（SPEC §5.2）。
            validateDecodable(target, width, height)

            if (!writeThumbnail(target, id)) {
                throw IllegalStateException("Thumbnail decode failed for $uri")
            }

            val displayName = resolveDisplayName(uri)
                ?: target.nameWithoutExtension.ifBlank { "imported-$id" }

            committed = true
            return ReferenceItem(
                id = id,
                displayName = displayName,
                sourceKind = channel,
                sourceUri = uri.toString(),
                storedFile = storedFile,
                width = width,
                height = height,
                addedAtEpochMs = System.currentTimeMillis(),
            )
        } finally {
            // 失败路径清理半成品私有副本，避免坏文件堆积并被未来流程误读。
            if (!committed) {
                runCatching { target.delete() }
                runCatching { thumbFile.delete() }
            }
        }
    }

    /** 以长边 ≤ [CalibrationConstants.DECODE_LONG_EDGE_PX] 的采样真实解码一次；null 即不可解码。 */
    private fun validateDecodable(source: File, width: Int, height: Int) {
        val sample = sampleSize(width, height, io.github.boulea7.tracespace.core.CalibrationConstants.DECODE_LONG_EDGE_PX)
        val decoded = BitmapFactory.decodeFile(
            source.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: throw IllegalStateException("Image decode returned null: ${source.name}")
        decoded.recycle()
    }

    /**
     * 生成长边 ≤320 的 PNG 缩略图；成功返回 true。解码返回 null / 压缩异常
     * 返回 false，由 [doImport] 决定整单失败（主图已通过解码校验，
     * 缩略图失败通常意味着 IO / 内存异常，不应静默入库一个无预览条目）。
     */
    private fun writeThumbnail(source: File, id: String): Boolean {
        val thumbDir = File(store.rootDir, "cache/thumb").apply { mkdirs() }
        val thumbFile = File(thumbDir, "$id.png")
        var decoded: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            val sample = sampleSize(bounds.outWidth, bounds.outHeight, THUMB_LONG_EDGE)
            decoded = BitmapFactory.decodeFile(
                source.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return false
            val longEdge = maxOf(decoded.width, decoded.height)
            scaled = if (longEdge > THUMB_LONG_EDGE) {
                val ratio = THUMB_LONG_EDGE.toFloat() / longEdge
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                decoded
            }
            thumbFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            if (scaled != null && scaled !== decoded) scaled.recycle()
            decoded?.recycle()
        }
    }

    private fun resolveExtension(uri: Uri): String {
        val mime = appContext.contentResolver.getType(uri).orEmpty().lowercase()
        val fromMime = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> null
        }
        if (fromMime != null) return fromMime
        val name = queryDisplayName(uri)
        val dot = name?.lastIndexOf('.') ?: -1
        if (dot >= 0 && dot < (name?.length ?: 0) - 1) {
            return name!!.substring(dot + 1).lowercase().take(5).ifBlank { "jpg" }
        }
        return "jpg"
    }

    private fun resolveDisplayName(uri: Uri): String? =
        queryDisplayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }

    private fun queryDisplayName(uri: Uri): String? = try {
        appContext.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)
            else null
        }
    } catch (_: Throwable) {
        null
    }

    private fun sampleSize(width: Int, height: Int, targetLongEdge: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        val longEdge = maxOf(width, height)
        while (longEdge / sample > targetLongEdge * 2) {
            sample *= 2
        }
        return sample
    }

    companion object {
        const val THUMB_LONG_EDGE = 320
    }
}
