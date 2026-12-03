package io.github.boulea7.tracespace.ui.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.TraceGlassCard
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons

/**
 * W1 隐私政策页（评审 #14 / VIBELAB_RULES §7.4）：设置 → 关于 → 隐私政策
 * 下钻进入（[io.github.boulea7.tracespace.state.DeskRoute.PRIVACY] 压栈），
 * 手柄 B / 系统返回 / 左上角返回按钮回到设置。全文与仓库 `docs/PRIVACY.md`
 * 及 Vibe Lab 隐私问卷口径一致：完全离线、无 INTERNET / 账号 / 遥测，
 * SPATIAL_DATA 仅用于本机平面与头姿标定。
 */
@Composable
fun PrivacyScreen(
    controller: TraceSessionController,
    feedback: TraceFeedback,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
        ) {
            TraceIconButton(
                icon = TraceIcons.Back,
                contentDescription = copy.back,
                onClick = {
                    feedback.close()
                    controller.handleBack()
                },
                tone = TraceTone.SECONDARY,
            )
            TraceSectionTitle(text = copy.privacyTitle)
        }

        TraceGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(TraceTokens.RadiusPanel),
            fill = TraceTokens.GlassCard,
            opaque = opaque,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(TraceTokens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
            ) {
                TraceMeta(
                    text = copy.privacyBody,
                    color = TraceTokens.TextPrimary,
                )
            }
        }
    }
}
