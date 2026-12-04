package io.github.boulea7.tracespace.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.boulea7.tracespace.tokens.TraceTokens

/**
 * 三点角点进度图（TL / TR / BL 三角；与 tracing-table CornerGuide 同构，
 * 色板换 TraceTokens）。
 *
 * 从 W2 `ConsoleWindow` 的私有 `CornerGuide` 原样提取为共享组件，供 W2
 * 状态卡与 S1 Stage HUD 状态行复用（SPEC §8：Stage HUD 提供与控制台等价的
 * 高频状态可视化）。几何 / 色值保持不变：
 * - `corner < index`：该角已完成（Jade 实心 3 dp）；
 * - `corner == index`：当前角（白环 9 dp + Jade 心 6 dp）；
 * - `corner > index`：未到（HairlineStrong 3 dp）；
 * - `corner = 3`（CALIBRATED / RESTORED）：三角全部为已完成 Jade 点。
 */
@Composable
internal fun StageCornerGuide(corner: Int, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val inset = 9.dp.toPx()
        val topLeft = Offset(inset, inset)
        val topRight = Offset(size.width - inset, inset)
        val bottomLeft = Offset(inset, size.height - inset)
        drawRoundRect(
            color = TraceTokens.JadeMist,
            topLeft = topLeft,
            size = Size(topRight.x - topLeft.x, bottomLeft.y - topLeft.y),
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
        listOf(topLeft, topRight, bottomLeft).forEachIndexed { index, point ->
            when {
                index < corner -> {
                    drawCircle(TraceTokens.Jade, radius = 3.dp.toPx(), center = point)
                }
                index == corner -> {
                    drawCircle(Color.White, radius = 9.dp.toPx(), center = point)
                    drawCircle(TraceTokens.Jade, radius = 6.dp.toPx(), center = point)
                }
                else -> {
                    drawCircle(TraceTokens.HairlineStrong, radius = 3.dp.toPx(), center = point)
                }
            }
        }
    }
}
