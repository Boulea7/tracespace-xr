package io.github.boulea7.tracespace.ui.art

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.ui.design.Icon
import io.github.boulea7.tracespace.core.ReferenceItem
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.ui.components.TraceIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 导入参考图的 ≤320 px 缩略图（`cache/thumb/<id>.png`，由
 * [io.github.boulea7.tracespace.data.ReferenceImporter] 生成）。
 * IO 解码在后台；缺失 / 损坏时回退到图片矢量占位，不影响图库交互。
 */
@Composable
fun ReferenceThumb(
    item: ReferenceItem,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val thumbPath = File(context.filesDir, "tracespace/cache/thumb/${item.id}.png")
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, item.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (thumbPath.exists()) {
                    BitmapFactory.decodeFile(thumbPath.absolutePath)
                } else {
                    // 缩略图缺失时退化解私有副本（仅用于小卡片）。
                    item.storedFile?.let {
                        BitmapFactory.decodeFile(File(context.filesDir, "tracespace/$it").absolutePath)
                    }
                }
            }.getOrNull()
        }
    }
    val bmp = bitmap
    Box(
        modifier = modifier.background(TraceTokens.JadeMist),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = TraceIcons.Image,
                contentDescription = contentDescription,
                tint = TraceTokens.Jade,
                modifier = Modifier.fillMaxSize(0.45f),
            )
        }
    }
}

/** 预览用（Fit 不裁剪）的导入图。 */
@Composable
fun ReferencePreview(
    item: ReferenceItem,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, item.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val thumb = File(context.filesDir, "tracespace/cache/thumb/${item.id}.png")
                when {
                    thumb.exists() -> BitmapFactory.decodeFile(thumb.absolutePath)
                    item.storedFile != null -> BitmapFactory.decodeFile(
                        File(context.filesDir, "tracespace/${item.storedFile}").absolutePath,
                    )
                    else -> null
                }
            }.getOrNull()
        }
    }
    val bmp = bitmap
    Box(modifier = modifier.background(Color(0xCCDFEAE5)), contentAlignment = Alignment.Center) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Icon(
                imageVector = TraceIcons.Image,
                contentDescription = contentDescription,
                tint = TraceTokens.Jade,
                modifier = Modifier.fillMaxSize(0.4f),
            )
        }
    }
}
