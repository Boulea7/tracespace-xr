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
 * 目录清理后仍可用）→ 读取原始宽高 → 生成 ≤320 px 缩略图到
 * `cache/thumb/<id>.png` → 构造 [ReferenceItem]。
 *
 * 全部重活在注入的单线程 [ioExecutor] 上；回调切回 [mainHandler]。
 * 解码长边上限 2048 的约束作用于后续 Stage 位图；这里保留原始副本，
 * 缩略图只用于图库网格。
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

        resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
        } ?: throw IllegalStateException("Cannot open input stream for $uri")

        // 原始尺寸（仅解码边界，不分配全图）。
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(target.absolutePath, bounds)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)

        writeThumbnail(target, id)

        val displayName = resolveDisplayName(uri)
            ?: target.nameWithoutExtension.ifBlank { "imported-$id" }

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
    }

    /** 生成长边 ≤320 的 PNG 缩略图；任何失败都不阻断导入（网格可用占位）。 */
    private fun writeThumbnail(source: File, id: String) {
        val thumbDir = File(store.rootDir, "cache/thumb").apply { mkdirs() }
        val thumbFile = File(thumbDir, "$id.png")
        var decoded: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            val sample = sampleSize(bounds.outWidth, bounds.outHeight, THUMB_LONG_EDGE)
            decoded = BitmapFactory.decodeFile(
                source.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return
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
        } catch (_: Throwable) {
            // 缩略图失败：图库卡片回退到矢量占位，导入条目仍然有效。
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
        const val DECODE_LONG_EDGE = 2048
    }
}
