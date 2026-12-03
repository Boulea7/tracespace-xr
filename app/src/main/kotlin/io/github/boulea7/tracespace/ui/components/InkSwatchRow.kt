package io.github.boulea7.tracespace.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.tokens.TraceTokens

/**
 * 五色线稿色板（SPEC §4 冻结色）。每个色板 ≥60 dp 热区，选中态 Jade 环 +
 * 勾选；contentDescription 含颜色名（中英随语言）。纸白色板加暖发丝边保证
 * 在浅色玻璃上可见，勾选改用墨色。
 */
@Composable
fun InkSwatchRow(
    selected: InkColor,
    language: AppLanguage,
    onSelect: (InkColor) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = "Line color",
) {
    Row(
        modifier = modifier,
        // 相邻可点色板间距遵守 GapMin=16dp（每个色板本身 60dp 热区）。
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InkColor.entries.forEach { ink ->
            val color = Color(ink.argb)
            val isSelected = ink == selected
            val colorName = if (language == AppLanguage.EN_US) ink.displayNameEn else ink.displayNameZh
            Box(
                modifier = Modifier
                    .size(TraceTokens.HitMin)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) TraceTokens.Jade else TraceTokens.HairlineStrong,
                        shape = CircleShape,
                    )
                    .clickable(enabled = enabled) { onSelect(ink) }
                    .semantics {
                        role = Role.RadioButton
                        this.selected = isSelected
                        contentDescription = "$label: $colorName"
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = TraceIcons.Check,
                        contentDescription = null,
                        tint = if (ink == InkColor.PAPER_WHITE) TraceTokens.Ink1 else Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}
