package io.github.boulea7.tracespace.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.tokens.traceHitTarget

/**
 * 玻璃胶囊轨道分段选项（glass 设计系统 §3.4 的 TraceSpace 落地）。
 *
 * @param label 段文本（已本地化）。
 * @param icon 可选前置图标（导航三段带品牌图标；筛选三段为纯文字）。
 */
data class TraceSegmentOption(
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * 玻璃胶囊轨道 + 白色浮起 thumb 的分段控件。
 *
 * 视觉双指示（不依赖颜色单一通道）：选中段内有 [TraceTokens.GlassCardHover]
 * 白色圆形浮 thumb（[TraceTokens.ShadowControlElevation] 暖墨投影），且图标 /
 * 文本转为 Jade / JadeStrong 并加粗；未选段为 TextSecondary + Medium。
 * 轨道是 [TraceTokens.GlassPill] 雾绿玻璃胶囊（60 dp 高、4 dp 内边距），
 * 每段等宽并保留 60 dp 眼手热区语义。
 *
 * 本轮刻意不加 thumb 位移动画：选中态在组合中即时落定，保证 Roborazzi
 * 终态截图确定（动画后续按 reduceMotion 偏好接入）。
 *
 * @param semanticsRole 每段的无障碍角色：根导航用 [Role.Tab]，筛选用
 *   [Role.RadioButton]；选中态同时写入 semantics.selected。
 */
@Composable
fun TraceSegmentedControl(
    options: List<TraceSegmentOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    semanticsRole: Role = Role.Tab,
) {
    Row(
        modifier = modifier
            .height(TraceTokens.ButtonMinHeight)
            .traceGlassSurface(
                shape = CircleShape,
                fill = TraceTokens.GlassPill,
                opaque = false,
                elevation = 2.dp,
            )
            .padding(TraceTokens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .traceHitTarget()
                    .clip(CircleShape)
                    .clickable(role = semanticsRole) { onSelect(index) }
                    .semantics { if (selected) this.selected = true },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    // 白色浮 thumb：4 dp 内缩 + 暖墨控制阴影 + 不透明玻璃面。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(TraceTokens.Space4)
                            .shadow(
                                elevation = TraceTokens.ShadowControlElevation,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = TraceTokens.ShadowTint,
                                spotColor = TraceTokens.ShadowTint,
                            )
                            .traceGlassSurface(
                                shape = CircleShape,
                                fill = TraceTokens.GlassCardHover,
                                opaque = true,
                                elevation = TraceTokens.ShadowControlElevation,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        SegmentLabel(option = option, selected = true)
                    }
                } else {
                    SegmentLabel(option = option, selected = false)
                }
            }
        }
    }
}

@Composable
private fun SegmentLabel(option: TraceSegmentOption, selected: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
    ) {
        if (option.icon != null) {
            Icon(
                imageVector = option.icon,
                contentDescription = null,
                tint = if (selected) TraceTokens.Jade else TraceTokens.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = option.label,
            fontSize = TraceTokens.BodySize,
            fontWeight = if (selected) FontWeight.Bold else TraceTokens.BodyWeight,
            color = if (selected) TraceTokens.JadeStrong else TraceTokens.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
