package dev.spacepro.tracing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Text
import kotlin.math.roundToInt

private val Ink = Color(0xFF203632)
private val MutedInk = Color(0xFF455E58)
private val Jade = Color(0xFF1B6458)
private val Frost = Color(0xCCDFEAE5)
private val Glass = Brush.verticalGradient(listOf(Color(0xF9FFFFFF), Color(0xE8EFF5F2)))
private val Sheet = RoundedCornerShape(30.dp)

@Composable
internal fun TraceWelcome(
    reference: TraceReference,
    busy: Boolean,
    detail: String?,
    onPick: () -> Unit,
    onEnter: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Glass, Sheet).padding(26.dp)) {
        val compact = maxWidth < 525.dp
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("描图台", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
            if (compact) {
                ReferencePreview(reference, Modifier.fillMaxWidth().height(136.dp))
                ReferenceInfo(reference)
            } else {
                Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(23.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReferencePreview(reference, Modifier.width(210.dp).height(145.dp))
                    ReferenceInfo(reference, Modifier.weight(1f))
                }
            }
            if (!detail.isNullOrBlank()) Feedback(detail)
            Actions {
                TraceButton("选择图片", onPick, enabled = !busy)
                TraceButton("标定纸面", onEnter, enabled = !busy, primary = true)
            }
        }
    }
}

@Composable
private fun ReferencePreview(reference: TraceReference, modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(17.dp)).background(Color(0xCDE0E8E2)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = remember(reference.bitmap) { reference.bitmap.asImageBitmap() }
        Image(bitmap, contentDescription = "参考图预览",
            modifier = Modifier.fillMaxSize().padding(9.dp), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun ReferenceInfo(reference: TraceReference, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(reference.name, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("把纸铺平，依次对准左上角、右上角和左下角。", color = MutedInk, fontSize = 18.sp)
    }
}

private enum class Adjustment(val title: String) {
    OPACITY("透明度"), SCALE("大小"), ROTATION("旋转"),
}

@Composable
internal fun TraceHud(
    corner: Int,
    status: String,
    countdown: Int,
    opacity: Float,
    scale: Float,
    rotation: Int,
    visible: Boolean,
    canMark: Boolean,
    onCount: () -> Unit,
    onReset: () -> Unit,
    onOpacity: (Float) -> Unit,
    onScale: (Float) -> Unit,
    onRotate: (Int) -> Unit,
    onToggle: () -> Unit,
    onExit: () -> Unit,
) {
    Column(
        Modifier.width(556.dp).heightIn(max = 400.dp).background(Glass, Sheet)
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (corner < 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(17.dp), verticalAlignment = Alignment.CenterVertically) {
                val where = listOf("左上角", "右上角", "左下角")[corner.coerceIn(0, 2)]
                CornerGuide(corner)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (countdown > 0) "${countdown} 秒后取点" else "对准纸面$where",
                        color = Ink, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text("第 ${corner.coerceIn(0, 2) + 1} 个角，共 3 个", color = MutedInk, fontSize = 17.sp)
                }
            }
            if (status.isNotBlank()) Feedback(status)
            Actions {
                TraceButton(if (countdown > 0) "取消倒计时" else "倒计时取点", onCount,
                    primary = true, enabled = canMark || countdown > 0)
                if (corner > 0) TraceButton("重新取点", onReset)
                TraceButton("退出", onExit)
            }
        } else {
            OverlayAdjustments(opacity, scale, rotation, onOpacity, onScale, onRotate)
            Actions {
                TraceButton(if (visible) "隐藏参考图" else "显示参考图", onToggle, primary = true)
                TraceButton("重新标定", onReset)
                TraceButton("退出", onExit)
            }
        }
    }
}

@Composable
private fun CornerGuide(corner: Int) {
    Canvas(Modifier.size(86.dp, 62.dp)) {
        val inset = 9.dp.toPx()
        val topLeft = Offset(inset, inset)
        val topRight = Offset(size.width - inset, inset)
        val bottomLeft = Offset(inset, size.height - inset)
        drawRoundRect(Color(0xC5D4E4DB), topLeft,
            Size(topRight.x - topLeft.x, bottomLeft.y - topLeft.y), CornerRadius(4.dp.toPx()))
        listOf(topLeft, topRight, bottomLeft).forEachIndexed { index, point ->
            if (index == corner) {
                drawCircle(Color.White, 9.dp.toPx(), point)
                drawCircle(Jade, 6.dp.toPx(), point)
            } else if (index < corner) {
                drawCircle(Jade, 3.dp.toPx(), point)
            }
        }
    }
}

@Composable
private fun OverlayAdjustments(
    opacity: Float,
    scale: Float,
    rotation: Int,
    onOpacity: (Float) -> Unit,
    onScale: (Float) -> Unit,
    onRotate: (Int) -> Unit,
) {
    var active by remember { mutableStateOf(Adjustment.OPACITY) }
    val value = when (active) {
        Adjustment.OPACITY -> (1f - opacity) * 100f
        Adjustment.SCALE -> scale * 100f
        Adjustment.ROTATION -> rotation.toFloat()
    }
    val bounds = when (active) {
        Adjustment.OPACITY -> 0f..100f
        Adjustment.SCALE -> 25f..200f
        Adjustment.ROTATION -> -180f..180f
    }
    val change: (Float) -> Unit = {
        val next = it.roundToInt().toFloat().coerceIn(bounds.start, bounds.endInclusive)
        when (active) {
            Adjustment.OPACITY -> onOpacity(1f - next / 100f)
            Adjustment.SCALE -> onScale(next / 100f)
            Adjustment.ROTATION -> onRotate(next.toInt())
        }
    }
    Actions {
        Adjustment.entries.forEach { choice ->
            TraceButton(choice.title, { active = choice }, chosen = choice == active)
        }
    }
    val unit = if (active == Adjustment.ROTATION) "°" else "%"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TraceButton("−", { change(value - 1f) }, enabled = value > bounds.start,
            description = "减少${active.title}")
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${value.roundToInt()}$unit", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Slider(value = value.coerceIn(bounds.start, bounds.endInclusive), onValueChange = change,
                valueRange = bounds, colors = SliderDefaults.sliderColors(trackColor = Color(0xFFBACDC2),
                    progressColor = Jade, progressHighColor = Ink, thumbColor = Color.White, thumbHighColor = Color.White),
                modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 60.dp)
                    .semantics { contentDescription = active.title })
        }
        TraceButton("＋", { change(value + 1f) }, enabled = value < bounds.endInclusive,
            description = "增加${active.title}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Feedback(message: String) {
    Text(message, color = MutedInk, fontSize = 17.sp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun TraceButton(
    label: String,
    action: () -> Unit,
    enabled: Boolean = true,
    primary: Boolean = false,
    chosen: Boolean? = null,
    description: String? = null,
) {
    val accented = primary || chosen == true
    Button(onClick = action, enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = 60.dp, minHeight = 60.dp).semantics {
            if (chosen != null) selected = chosen
            if (description != null) contentDescription = description
        },
        colors = ButtonDefaults.buttonColors(containerColor = if (accented) Jade else Frost,
            contentColor = if (accented) Color.White else Ink)) {
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
