package io.github.boulea7.tracespace.ui.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.state.DeskRoute
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.InkSwatchRow
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceGlassCard
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceSliderRow
import io.github.boulea7.tracespace.ui.components.TraceSwitchRow
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import kotlin.math.roundToInt

/**
 * W1 S6 设置页（SPEC §5.7）：语言即时切换、显示与无障碍（实底面板 / 大字号 /
 * 减少动效）、触觉 / 音效 / 准星开关、新标定默认线稿色与默认不透明度、
 * 关于（版本 / Apache-2.0 / 第三方与 PICO EULA / 原创声明 / 离线）。
 * 所有变更经控制器 reducer / settings 持久化，两个窗口即时生效。
 */
@Composable
fun SettingsScreen(
    controller: TraceSessionController,
    feedback: TraceFeedback,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val settings = state.settings
    val opaque = settings.reduceTransparency

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
    ) {
        TraceSectionTitle(text = copy.settingsTitle)

        // ---- 语言 ----
        SettingsCard(title = copy.sectionLanguage, opaque = opaque) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
            ) {
                TraceButton(
                    text = copy.languageZh,
                    onClick = { feedback.select(); controller.setLanguage(AppLanguage.ZH_CN) },
                    tone = if (settings.language == AppLanguage.ZH_CN) TraceTone.PRIMARY else TraceTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                TraceButton(
                    text = copy.languageEn,
                    onClick = { feedback.select(); controller.setLanguage(AppLanguage.EN_US) },
                    tone = if (settings.language == AppLanguage.EN_US) TraceTone.PRIMARY else TraceTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // ---- 显示与无障碍 ----
        SettingsCard(title = copy.sectionAccessibility, opaque = opaque) {
            TraceSwitchRow(
                label = copy.reduceTransparency,
                description = copy.reduceTransparencyDesc,
                checked = settings.reduceTransparency,
                onCheckedChange = { v ->
                    feedback.select()
                    controller.updateSettings { it.copy(reduceTransparency = v) }
                },
            )
            TraceSwitchRow(
                label = copy.largeFont,
                description = copy.largeFontDesc,
                checked = settings.largeFont,
                onCheckedChange = { v ->
                    feedback.select()
                    controller.updateSettings { it.copy(largeFont = v) }
                },
            )
            TraceSwitchRow(
                label = copy.reduceMotion,
                description = copy.reduceMotionDesc,
                checked = settings.reduceMotion,
                onCheckedChange = { v ->
                    feedback.select()
                    controller.updateSettings { it.copy(reduceMotion = v) }
                },
            )
        }

        // ---- 触觉与音效 ----
        SettingsCard(title = copy.sectionFeedback, opaque = opaque) {
            TraceSwitchRow(
                label = copy.haptics,
                description = copy.hapticsDesc,
                checked = settings.hapticsEnabled,
                onCheckedChange = { v ->
                    // 打开时给一次确认触觉（此时开关已是新值）；关闭则静默。
                    controller.updateSettings { it.copy(hapticsEnabled = v) }
                    if (v) feedback.commit()
                },
            )
            TraceSwitchRow(
                label = copy.sound,
                description = copy.soundDesc,
                checked = settings.soundEnabled,
                onCheckedChange = { v ->
                    controller.updateSettings { it.copy(soundEnabled = v) }
                    if (v) feedback.commit()
                },
            )
            TraceSwitchRow(
                label = copy.reticle,
                description = copy.reticleDesc,
                checked = settings.reticleEnabled,
                onCheckedChange = { v ->
                    feedback.select()
                    controller.updateSettings { it.copy(reticleEnabled = v) }
                },
            )
        }

        // ---- 新标定默认调整 ----
        SettingsCard(title = copy.sectionDefaults, opaque = opaque) {
            TraceMeta(text = copy.defaultInk, fontWeight = FontWeight.SemiBold, color = TraceTokens.TextPrimary)
            InkSwatchRow(
                selected = settings.defaultInk,
                language = settings.language,
                label = copy.inkLabel,
                onSelect = { ink: InkColor ->
                    feedback.select()
                    controller.updateSettings { it.copy(defaultInk = ink) }
                },
            )
            val defaultPercent = AdjustmentsRules.opacityPercent(settings.defaultOpacity)
            TraceSliderRow(
                label = copy.defaultOpacity,
                valueText = "$defaultPercent%",
                value = defaultPercent.toFloat(),
                valueRange = 0f..100f,
                onValueChange = { p ->
                    controller.updateSettings {
                        it.copy(defaultOpacity = AdjustmentsRules.opacityFromPercent(p.roundToInt()))
                    }
                },
                onDecrease = {
                    controller.updateSettings {
                        it.copy(defaultOpacity = AdjustmentsRules.opacityFromPercent((defaultPercent - 1).coerceAtLeast(0)))
                    }
                },
                onIncrease = {
                    controller.updateSettings {
                        it.copy(defaultOpacity = AdjustmentsRules.opacityFromPercent((defaultPercent + 1).coerceAtMost(100)))
                    }
                },
                decreaseDescription = copy.decreaseDesc,
                increaseDescription = copy.increaseDesc,
            )
        }

        // ---- 关于 ----
        SettingsCard(title = copy.sectionAbout, opaque = opaque) {
            // 首启三步引导重看入口（onboarding 问题 1）：置 onboardingSeen=false
            // 后 TraceDeskRoot 层的 OnboardingGate 立即显示遮罩，覆盖设置页；
            // 引导卡主 / 次按钮再负责置回 seen 并导航。
            TraceButton(
                text = copy.onboardingReplay,
                onClick = {
                    feedback.select()
                    controller.updateSettings { it.copy(onboardingSeen = false) }
                },
                tone = TraceTone.FROST,
                leadingIcon = TraceIcons.FrameCorners,
                contentDescription = copy.onboardingReplay,
                modifier = Modifier.fillMaxWidth(),
            )
            AboutRow(copy.aboutVersion, copy.versionName)
            TraceMeta(text = copy.aboutLicense, fontWeight = FontWeight.SemiBold, color = TraceTokens.TextPrimary)
            TraceMeta(text = copy.aboutLicenseBody)
            TraceMeta(text = copy.aboutArt, fontWeight = FontWeight.SemiBold, color = TraceTokens.TextPrimary)
            TraceMeta(text = copy.aboutArtBody)
            TraceMeta(text = copy.aboutOffline, fontWeight = FontWeight.SemiBold, color = TraceTokens.TextPrimary)
            TraceMeta(text = copy.aboutOfflineBody)
            TraceButton(
                text = copy.privacyEntry,
                onClick = {
                    feedback.select()
                    controller.openSubRoute(DeskRoute.PRIVACY)
                },
                tone = TraceTone.FROST,
                leadingIcon = TraceIcons.Shield,
                contentDescription = copy.privacyTitle,
                modifier = Modifier.fillMaxWidth(),
            )
            TraceMeta(
                text = "TraceSpace · io.github.boulea7.tracespace",
                color = TraceTokens.TextMuted,
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    opaque: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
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
            TraceSectionTitle(text = title, modifier = Modifier.padding(bottom = TraceTokens.Space4))
            content()
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TraceMeta(text = label, color = TraceTokens.TextSecondary)
        TraceMeta(text = value, color = TraceTokens.TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}
