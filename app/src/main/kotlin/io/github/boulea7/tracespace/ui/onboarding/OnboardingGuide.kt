package io.github.boulea7.tracespace.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.tracespace.i18n.TraceCopy
import io.github.boulea7.tracespace.state.DeskRoute
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons

/**
 * 首启三步引导卡（onboarding 评审 §4.1 定稿；SPEC 产品流程第 1 步）。
 *
 * 全屏 [TraceTokens.GlassScrim] 遮罩（点击遮罩等同关闭，仅置
 * `onboardingSeen=true`）+ 居中 680 dp 宽、最高 [cardMaxHeight]（生产
 * 640 dp）可纵向滚动的 `traceGlassSurface(RadiusWindow, GlassElevated)`
 * 卡：标题 / 副标题、三个 Jade 序号圆步骤块、离线页脚（Ink3，最多两行）、
 * 次按钮「先看校准页」(SECONDARY, weight 1) + 主按钮「开始选图」
 * (PRIMARY, weight 1, 60 dp) 与右上关闭钮。所有文案取自 [TraceCopy]，
 * 语言切换即时重组；不使用评审稿中的隐私网址 / 邮箱占位（发行方信息未
 * 提供且不引入网络），页脚改为应用内「设置 → 隐私政策」指引。
 *
 * [cardMaxHeight] 是测试取景参数：JVM 商店帧传入更大上限以在一张静态
 * PNG 内完整收录三步长正文；生产默认 640 dp，超出部分卡片内滚动。
 */
@Composable
fun OnboardingGuideOverlay(
    copy: TraceCopy,
    opaque: Boolean,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onDismiss: () -> Unit,
    cardMaxHeight: Dp = 640.dp,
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
                .width(ONBOARDING_CARD_WIDTH)
                .heightIn(max = cardMaxHeight)
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                    fill = TraceTokens.GlassElevated,
                    opaque = opaque,
                )
                // 卡片自身消费点击，避免点卡片内容穿透到遮罩关闭。
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(TraceTokens.WindowPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = TraceTokens.Space8),
                    verticalArrangement = Arrangement.spacedBy(TraceTokens.Space4),
                ) {
                    Text(
                        text = copy.onboardingTitle,
                        fontSize = ONBOARDING_TITLE_SIZE,
                        fontWeight = FontWeight.Bold,
                        color = TraceTokens.TextPrimary,
                    )
                    Text(
                        text = copy.onboardingSubtitle,
                        fontSize = TraceTokens.BodySize,
                        fontWeight = TraceTokens.BodyWeight,
                        color = TraceTokens.TextSecondary,
                        lineHeight = ONBOARDING_BODY_LINE_HEIGHT,
                    )
                }
                TraceIconButton(
                    icon = TraceIcons.Close,
                    contentDescription = copy.close,
                    onClick = onDismiss,
                    tone = TraceTone.SECONDARY,
                )
            }

            OnboardingStep(number = "1", title = stepTitleWithoutNumber(copy.onboardingStep1Title), body = copy.onboardingStep1Body)
            OnboardingStep(number = "2", title = stepTitleWithoutNumber(copy.onboardingStep2Title), body = copy.onboardingStep2Body)
            OnboardingStep(number = "3", title = stepTitleWithoutNumber(copy.onboardingStep3Title), body = copy.onboardingStep3Body)

            TraceMeta(
                text = copy.onboardingFooter,
                color = TraceTokens.Ink3,
                maxLines = 2,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TraceButton(
                    text = copy.onboardingSecondary,
                    onClick = onSecondary,
                    tone = TraceTone.SECONDARY,
                    modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                )
                TraceButton(
                    text = copy.onboardingPrimary,
                    onClick = onPrimary,
                    tone = TraceTone.PRIMARY,
                    modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                )
            }
        }
    }
}

/** 单个引导步骤：Jade 实心序号圆（白数字）+ SemiBold 标题 + Ink2 正文（24 sp 行高）。 */
@Composable
private fun OnboardingStep(number: String, title: String, body: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(ONBOARDING_NUMBER_SIZE)
                .clip(CircleShape)
                .background(TraceTokens.Jade),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                fontSize = TraceTokens.TitleSmSize,
                fontWeight = FontWeight.Bold,
                color = TraceTokens.AccentInk,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space4),
        ) {
            Text(
                text = title,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.StrongWeight,
                color = TraceTokens.TextPrimary,
            )
            Text(
                text = body,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.BodyWeight,
                color = TraceTokens.TextSecondary,
                lineHeight = ONBOARDING_BODY_LINE_HEIGHT,
            )
        }
    }
}

/**
 * 首启引导挂载门：挂在 [io.github.boulea7.tracespace.ui.desk.TraceDeskRoot]
 * 根 Box 末尾（全屏 overlay 兄弟节点，不进窗口滚动内容）。收集
 * `settings.onboardingSeen`：未看过时渲染 [OnboardingGuideOverlay]；
 * 主 / 次按钮与遮罩关闭都先持久化 `onboardingSeen=true`，主按钮落图库
 * （默认路由），次按钮跳校准页。设置页「重新查看使用引导」把标记置回
 * false 后本门随即重组显示遮罩。
 */
@Composable
fun OnboardingGate(
    controller: TraceSessionController,
    feedback: TraceFeedback,
) {
    val state by controller.state.collectAsState()
    if (state.settings.onboardingSeen) return
    val copy = controller.copy
    OnboardingGuideOverlay(
        copy = copy,
        opaque = state.settings.reduceTransparency,
        onPrimary = {
            feedback.select()
            controller.updateSettings { it.copy(onboardingSeen = true) }
            controller.openRoute(DeskRoute.LIBRARY)
        },
        onSecondary = {
            feedback.select()
            controller.updateSettings { it.copy(onboardingSeen = true) }
            controller.openRoute(DeskRoute.CALIBRATION)
        },
        onDismiss = {
            feedback.close()
            controller.updateSettings { it.copy(onboardingSeen = true) }
        },
    )
}

private val ONBOARDING_CARD_WIDTH = 680.dp
private val ONBOARDING_NUMBER_SIZE = 44.dp
private val ONBOARDING_TITLE_SIZE = 28.sp
private val ONBOARDING_BODY_LINE_HEIGHT = 24.sp

/**
 * 步骤标题定稿文案自带序号前缀（ZH「① …」/ EN「1. …」，与 onboarding
 * 评审 §4.1 的纯文本列表一致；同一批带序号标题也供无圆标的物料使用）。
 * 卡片步骤块已有 Jade 序号圆承载 1/2/3，渲染时去掉重复的行首序号，
 * 与校准页 StepCard「Jade 数字徽章 + 不带序号标题」的既有约定一致。
 * 字符串键与双语定稿保持不变（完整性 / 措辞测试仍锁定原串）。
 */
private fun stepTitleWithoutNumber(title: String): String =
    title
        .replace(Regex("^[①②③④⑤⑥⑦⑧⑨⑩]\\s*"), "")
        .replace(Regex("^\\d+[.、]\\s*"), "")
