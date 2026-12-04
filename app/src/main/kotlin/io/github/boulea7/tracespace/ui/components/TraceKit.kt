package io.github.boulea7.tracespace.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.SwitchDefaults
import com.pico.spatial.ui.design.Text
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.tokens.traceHitTarget

/** 按钮层级色调（每屏一个 Jade prominent 主按钮）。 */
enum class TraceTone { PRIMARY, SECONDARY, DANGER, OK, WARN, FROST }

/** 固定的容器 / 墨色对（颜色是令牌常量，无需 @Composable 读取）。 */
data class TraceButtonPalette(val container: Color, val ink: Color)

fun traceTonePalette(tone: TraceTone): TraceButtonPalette = when (tone) {
    TraceTone.PRIMARY -> TraceButtonPalette(TraceTokens.Jade, TraceTokens.AccentInk)
    TraceTone.SECONDARY -> TraceButtonPalette(TraceTokens.GlassCardHover, TraceTokens.TextPrimary)
    TraceTone.FROST -> TraceButtonPalette(TraceTokens.FrostGlass, TraceTokens.Ink1)
    TraceTone.DANGER -> TraceButtonPalette(TraceTokens.DangerSoft, TraceTokens.DangerInk)
    TraceTone.OK -> TraceButtonPalette(TraceTokens.JadeMist, TraceTokens.JadeMistInk)
    TraceTone.WARN -> TraceButtonPalette(TraceTokens.WarningSoft, TraceTokens.WarnInk)
}

@Composable
fun traceSwitchColors() = SwitchDefaults.switchColors(
    checkedTrackColor = TraceTokens.Jade,
    checkedThumbColor = Color.White,
    uncheckedTrackColor = TraceTokens.SwitchUncheckedTrack,
    uncheckedThumbColor = Color.White,
)

@Composable
fun traceSliderColors() = SliderDefaults.sliderColors(
    trackColor = TraceTokens.ControlTrack,
    progressColor = TraceTokens.ControlProgress,
    progressHighColor = TraceTokens.JadeStrong,
    thumbColor = TraceTokens.Thumb,
    thumbHighColor = TraceTokens.Thumb,
)

/**
 * 统一按钮：≥60 dp 热区、16 dp 圆角、完整 contentDescription。
 * 所有点击反馈（触觉 / 音效）由调用方在 onClick 内经 TraceFeedback 触发，
 * 组件本身不产生任何 hover 震动 / 音效。
 */
@Composable
fun TraceButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: TraceTone = TraceTone.PRIMARY,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val palette = traceTonePalette(tone)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.traceHitTarget(),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.container,
            contentColor = palette.ink,
        ),
        shape = RoundedCornerShape(TraceTokens.RadiusControl),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = text,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.StrongWeight,
                color = palette.ink,
                maxLines = 1,
                // weight(fill=false)：在宽度受外层约束的按钮（如 HUD 三按钮行
                // 里 Button 自身 weight(1f)）中，文本只占图标 + 间距后的剩余
                // 宽度并以 Ellipsis 省略超长英文标签；在 wrap-content 按钮
                // （W1 顶栏 / 图库导入行 / 控制台 FlowRow）中，fill=false 让
                // 文本保持固有宽度，按钮按内容收缩。若用默认 fill=true，
                // wrap-content 按钮内的加权文本会吃掉 Row 的最大约束宽度，
                // 把按钮拉成整行宽并挤塌同行的 weight 列（JVM 库帧 P2-11
                // 竖排品牌 / 网格消失 / 语言钮拉宽的根因）。
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (contentDescription != null) {
                            Modifier.semantics { this.contentDescription = contentDescription }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
fun TraceIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: TraceTone = TraceTone.SECONDARY,
    iconSize: Int = 26,
) {
    val palette = traceTonePalette(tone)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.traceHitTarget(),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.container,
            contentColor = palette.ink,
        ),
        shape = RoundedCornerShape(TraceTokens.RadiusControl),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.ink,
            modifier = Modifier.size(iconSize.dp),
        )
    }
}

/** 玻璃承载卡片（默认内卡 tier；opaque 跟随「实底面板」设置）。 */
@Composable
fun TraceGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(TraceTokens.RadiusPanel),
    fill: Color = TraceTokens.GlassSurface,
    opaque: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.traceGlassSurface(shape = shape, fill = fill, opaque = opaque),
        content = content,
    )
}

@Composable
fun TraceSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = TraceTokens.TitleSize,
        fontWeight = TraceTokens.StrongWeight,
        color = TraceTokens.TextPrimary,
    )
}

@Composable
fun TraceMeta(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TraceTokens.TextSecondary,
    fontWeight: FontWeight = TraceTokens.BodyWeight,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = TraceTokens.MetaSize,
        fontWeight = fontWeight,
        color = color,
        textAlign = textAlign ?: TextAlign.Unspecified,
        lineHeight = 22.sp,
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun TraceBadge(text: String, tone: TraceTone = TraceTone.OK, modifier: Modifier = Modifier) {
    val palette = traceTonePalette(tone)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(TraceTokens.RadiusPill))
            .background(palette.container)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            fontSize = TraceTokens.MetaSize,
            fontWeight = TraceTokens.StrongWeight,
            color = palette.ink,
        )
    }
}

/** 设置行：左标签（+可选说明）+ 右侧 PICO Switch，热区 ≥60 dp。 */
@Composable
fun TraceSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = TraceTokens.Space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = TraceTokens.GapMin)) {
            Text(
                text = label,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.BodyWeight,
                color = if (enabled) TraceTokens.TextPrimary else TraceTokens.TextMuted,
            )
            if (description != null) {
                Text(
                    text = description,
                    fontSize = TraceTokens.MetaSize,
                    fontWeight = TraceTokens.RegularWeight,
                    color = TraceTokens.TextMuted,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            modifier = Modifier
                .traceHitTarget()
                .semantics { contentDescription = label },
            colors = traceSwitchColors(),
        )
    }
}

/**
 * 滑块行：标题 + 当前值，下方「− / Slider / ＋」。滑块本身 minHeight 60 dp，
 * 两端步进按钮 ≥60 dp；[keyboardModifier] 可挂方向键微调（旋转 ±1 / Shift ±5）。
 */
@Composable
fun TraceSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardModifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.BodyWeight,
                color = if (enabled) TraceTokens.TextPrimary else TraceTokens.TextMuted,
            )
            Text(
                text = valueText,
                fontSize = TraceTokens.TitleSmSize,
                fontWeight = TraceTokens.StrongWeight,
                // 禁用态数值必须与标签 / 步进钮 / 轨道一起退到 muted，
                // 否则满饱和 Jade 读数会让用户以为仍可拖动修改（评审 Finding）。
                color = if (enabled) TraceTokens.Jade else TraceTokens.TextMuted,
                textAlign = TextAlign.End,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().then(keyboardModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
        ) {
            TraceIconButton(
                icon = TraceIconsMinus,
                contentDescription = "$decreaseDescription$label",
                onClick = onDecrease,
                enabled = enabled && value > valueRange.start,
                iconSize = 22,
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                colors = traceSliderColors(),
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = TraceTokens.HitMin)
                    .semantics { contentDescription = label },
            )
            TraceIconButton(
                icon = TraceIconsPlus,
                contentDescription = "$increaseDescription$label",
                onClick = onIncrease,
                enabled = enabled && value < valueRange.endInclusive,
                iconSize = 22,
            )
        }
    }
}

private val TraceIconsMinus: ImageVector by lazy {
    ImageVector.Builder(
        name = "TraceMinus", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(TraceTokens.Ink1),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
    ) { moveTo(5f, 12f); lineTo(19f, 12f) }.build()
}

private val TraceIconsPlus: ImageVector by lazy {
    ImageVector.Builder(
        name = "TracePlus", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(TraceTokens.Ink1),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
    ) {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(5f, 12f); lineTo(19f, 12f)
    }.build()
}

/** 空状态：图标 + 标题 + 完整说明 + 主动作。 */
@Composable
fun TraceEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = TraceTokens.Space32, horizontal = TraceTokens.WindowPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TraceTokens.TextMuted,
                modifier = Modifier.size(56.dp),
            )
        }
        Text(
            text = title,
            fontSize = TraceTokens.TitleSize,
            fontWeight = TraceTokens.StrongWeight,
            color = TraceTokens.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            fontSize = TraceTokens.BodySize,
            fontWeight = TraceTokens.BodyWeight,
            color = TraceTokens.TextSecondary,
            lineHeight = 26.sp,
            textAlign = TextAlign.Center,
        )
        if (actionText != null && onAction != null) {
            TraceButton(
                text = actionText,
                onClick = onAction,
                tone = TraceTone.PRIMARY,
                leadingIcon = TraceIcons.Image,
                modifier = Modifier.padding(top = TraceTokens.Space8),
            )
        }
    }
}

/** 错误 / 提示条（柔底 + 关闭；可选动作）。 */
@Composable
fun TraceErrorBanner(
    message: String,
    dismissDescription: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    tone: TraceTone = TraceTone.DANGER,
) {
    val palette = traceTonePalette(tone)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TraceTokens.RadiusPanel))
            .background(palette.container)
            .padding(horizontal = TraceTokens.CardPadding, vertical = TraceTokens.Space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
    ) {
        Icon(
            imageVector = TraceIcons.Close,
            contentDescription = null,
            tint = palette.ink,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            fontSize = TraceTokens.BodySize,
            fontWeight = TraceTokens.BodyWeight,
            color = palette.ink,
            lineHeight = 24.sp,
        )
        if (actionText != null && onAction != null) {
            TraceButton(
                text = actionText,
                onClick = onAction,
                tone = TraceTone.SECONDARY,
            )
        }
        TraceIconButton(
            icon = TraceIcons.Close,
            contentDescription = dismissDescription,
            onClick = onDismiss,
            tone = TraceTone.SECONDARY,
            iconSize = 20,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        )
    }
}

/** 通用模态确认框（返回键 / 取消 / 确认三条关闭路径）。 */
@Composable
fun TraceConfirmOverlay(
    title: String,
    body: String,
    confirmLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    opaque: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TraceTokens.GlassScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .sizeIn(maxWidth = 620.dp)
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                    fill = TraceTokens.GlassElevated,
                    opaque = opaque,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(TraceTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
        ) {
            Text(
                text = title,
                fontSize = TraceTokens.TitleSize,
                fontWeight = TraceTokens.StrongWeight,
                color = TraceTokens.TextPrimary,
            )
            Text(
                text = body,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.BodyWeight,
                color = TraceTokens.TextSecondary,
                lineHeight = 26.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = TraceTokens.Space8),
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.DestructiveGap),
            ) {
                TraceButton(
                    text = cancelLabel,
                    onClick = onDismiss,
                    tone = TraceTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                TraceButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    tone = if (destructive) TraceTone.DANGER else TraceTone.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 旋转滑块行的键盘等价：聚焦后 ←/→ ±1°，Shift + ←/→ ±5°（SPEC §8）。 */
fun Modifier.traceRotationKeyAdjust(onDelta: (Int) -> Unit): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val shift = event.nativeKeyEvent.isShiftPressed
    val delta = when (event.key) {
        Key.DirectionLeft -> if (shift) -5 else -1
        Key.DirectionRight -> if (shift) 5 else 1
        else -> return@onPreviewKeyEvent false
    }
    onDelta(delta)
    true
}
