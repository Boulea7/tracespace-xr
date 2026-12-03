package io.github.boulea7.tracespace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.TraceSessionReducer
import io.github.boulea7.tracespace.core.TraceSessionState
import io.github.boulea7.tracespace.i18n.TraceBootStrings
import io.github.boulea7.tracespace.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.tracespace.tokens.SpatialTokens
import io.github.boulea7.tracespace.tokens.spatialGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

/**
 * TraceSpace 应用入口（W1 图库台主窗口）。
 *
 * 当前为领域核心落地阶段的最小启动根：验证 PICO Spatial Compose 壳与
 * `io.github.boulea7.tracespace.core` reducer 的真实接线。完整 W1 图库 /
 * 校准页 / 设置路由、W2 控制台与 Stage 由后续 UI 步骤替换本文件内容；
 * 所有业务状态仍只经 [TraceSessionReducer] 变更。
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    TraceBootRoot()
                }
            }
        }
    }

private val BrandJade = Color(0xFF1B6458)
private val BrandInk = Color(0xFF203632)
private val BrandMuted = Color(0xFF5C6B66)
private val PaperWarm = Color(0xF5F7F4EC)

@Composable
private fun TraceBootRoot() {
    // 临时本地状态；正式实现由 TraceApplication 单例 TraceSessionController 持有 StateFlow。
    var state by remember { mutableStateOf(TraceSessionState.initial()) }
    val copy = TraceBootStrings.forLanguage(state.language)
    val reference = state.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(SpatialTokens.WindowPadding)
            .spatialGlassSurface(
                shape = RoundedCornerShape(SpatialTokens.RadiusWindow),
                fill = PaperWarm,
                opaque = false,
            )
            .padding(SpatialTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(SpatialTokens.SectionGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = copy.brand,
                fontSize = SpatialTokens.DisplaySize,
                fontWeight = FontWeight.SemiBold,
                color = BrandJade,
            )
            Text(
                text = copy.wordmarkZh,
                fontSize = SpatialTokens.TitleSize,
                fontWeight = FontWeight.Medium,
                color = BrandInk,
            )
        }

        Text(
            text = copy.subtitle,
            fontSize = SpatialTokens.BodySize,
            fontWeight = FontWeight.Medium,
            color = BrandInk,
        )
        Text(
            text = copy.coreReady,
            fontSize = SpatialTokens.MetaSize,
            fontWeight = FontWeight.Normal,
            color = BrandMuted,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .spatialGlassSurface(
                    shape = RoundedCornerShape(SpatialTokens.RadiusPanel),
                    fill = Color(0xCCFFFFFF),
                    opaque = false,
                )
                .padding(SpatialTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = copy.defaultReferenceLabel,
                fontSize = SpatialTokens.MetaSize,
                fontWeight = FontWeight.SemiBold,
                color = BrandMuted,
            )
            Text(
                text = if (reference != null) {
                    "${reference.displayNameFor(state.language)} · ${reference.id}"
                } else {
                    "-"
                },
                fontSize = SpatialTokens.TitleSize,
                fontWeight = FontWeight.SemiBold,
                color = BrandInk,
            )
            Text(
                text = copy.adjustmentsLabel,
                fontSize = SpatialTokens.MetaSize,
                fontWeight = FontWeight.SemiBold,
                color = BrandMuted,
            )
            Text(
                text = "opacity ${AdjustmentsRules.opacityPercent(state.adjustments.opacity)}%  ·  " +
                    "scale ${state.adjustments.scale}  ·  " +
                    "rotation ${state.adjustments.rotationDeg}°  ·  " +
                    "strength ${state.adjustments.lineArtStrength}  ·  " +
                    "${state.adjustments.ink.name}",
                fontSize = SpatialTokens.BodySize,
                fontWeight = FontWeight.Medium,
                color = BrandInk,
            )
            Text(
                text = "status=${state.statusKey}  calibration=${state.calibrationStatus.name}",
                fontSize = SpatialTokens.MetaSize,
                fontWeight = FontWeight.Normal,
                color = BrandMuted,
            )
        }

        Button(
            onClick = {
                val next = if (state.language == io.github.boulea7.tracespace.core.AppLanguage.ZH_CN) {
                    io.github.boulea7.tracespace.core.AppLanguage.EN_US
                } else {
                    io.github.boulea7.tracespace.core.AppLanguage.ZH_CN
                }
                state = TraceSessionReducer.reduce(state, TraceIntent.SetLanguage(next))
            },
            modifier = Modifier.padding(top = 4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandJade,
                contentColor = Color.White,
            ),
        ) {
            Text(
                text = copy.languageToggle,
                fontSize = SpatialTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
