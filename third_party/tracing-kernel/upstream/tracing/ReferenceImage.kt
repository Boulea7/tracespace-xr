package dev.spacepro.tracing

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal data class TraceReference(val bitmap: Bitmap, val name: String)

internal fun bundledReference(context: Context): TraceReference {
    val drawable = requireNotNull(context.getDrawable(R.drawable.calibration_leaf))
    val bitmap = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, bitmap.width, bitmap.height)
    drawable.draw(Canvas(bitmap))
    return TraceReference(bitmap, "银杏校准图")
}

internal fun decodeReferenceBitmap(source: ImageDecoder.Source): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        require(width > 0 && height > 0)
        val factor = minOf(1.0, 2048.0 / maxOf(width, height))
        decoder.setTargetSize((width * factor).roundToInt().coerceAtLeast(1),
            (height * factor).roundToInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
    }

internal fun decodeReference(context: Context, uri: Uri): TraceReference {
    require(uri.scheme == "content")
    val resolver = context.contentResolver
    val bitmap = decodeReferenceBitmap(ImageDecoder.createSource(resolver, uri))
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.replace(Regex("[\\p{Cntrl}]"), "")?.take(160)?.takeIf { it.isNotBlank() }
    return TraceReference(bitmap, name ?: "参考图片")
}

internal class ReferenceLibrary(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val preferences = context.getSharedPreferences("reference", Context.MODE_PRIVATE)
    private var loading: Job? = null
    private var generation = 0
    var reference by mutableStateOf(bundledReference(context))
        private set
    var busy by mutableStateOf(false)
        private set
    var detail by mutableStateOf<String?>(null)
        private set

    init {
        preferences.getString("document", null)?.let { open(Uri.parse(it), save = true) }
    }

    fun showStageError() {
        detail = "绘图表面无法显示，已返回选图窗口。请重新进入透视空间。"
    }

    fun open(uri: Uri, save: Boolean) {
        if (uri.scheme != "content") {
            detail = "请从系统文件中选择图片。"
            return
        }
        val request = ++generation
        loading?.cancel()
        loading = scope.launch {
            busy = true
            detail = null
            try {
                val next = withContext(Dispatchers.IO) { decodeReference(context, uri) }
                reference = next
                if (save) rememberDocument(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (preferences.getString("document", null) == uri.toString()) {
                    preferences.edit().remove("document").apply()
                }
                detail = "这张图片无法读取。请重新选择本机图片或已连接的 U 盘文件。"
            } finally { if (generation == request) busy = false }
        }
    }

    private fun rememberDocument(uri: Uri) {
        val resolver = context.contentResolver
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        // Some document providers allow a single read only. Keep its decoded bitmap for this session.
        val retained = runCatching { resolver.takePersistableUriPermission(uri, read) }.isSuccess
        val previous = preferences.getString("document", null)
        if (retained) preferences.edit().putString("document", uri.toString()).apply()
        else preferences.edit().remove("document").apply()
        if (previous != null && (previous != uri.toString() || !retained)) {
            runCatching { resolver.releasePersistableUriPermission(Uri.parse(previous), read) }
        }
    }
}
