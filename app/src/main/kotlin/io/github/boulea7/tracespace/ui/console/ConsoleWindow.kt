package io.github.boulea7.tracespace.ui.console

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.tracespace.core.AdjustmentLimits
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.TraceStatusKey
import io.github.boulea7.tracespace.core.cornerProgressNumber
import io.github.boulea7.tracespace.platform.LaunchActivity
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceActions
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.InkSwatchRow
import io.github.boulea7.tracespace.ui.components.StageCornerGuide
import io.github.boulea7.tracespace.ui.components.TraceBadge
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceErrorBanner
import io.github.boulea7.tracespace.ui.components.TraceGlassCard
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceSliderRow
import io.github.boulea7.tracespace.ui.components.TraceSwitchRow
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import io.github.boulea7.tracespace.ui.components.rememberRecalibrateArm
import io.github.boulea7.tracespace.ui.components.traceRotationKeyAdjust
import io.github.boulea7.tracespace.ui.rememberStageLaunchGate
import io.github.boulea7.tracespace.ui.rememberTraceActions
import io.github.boulea7.tracespace.ui.rememberTraceFeedback
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 纸白对比度兜底提示的可见时长（ms）：与 Stage HUD 同一 4.2 s 一次性窗口。 */
private const val PAPER_WHITE_CONTRAST_NOTICE_MS = 4_200L

/**
 * W2 独立第二窗口「调整控制台」（SPEC §6，固定 id
 * [TraceSessionController.CONSOLE_WINDOW_ID]，620×720 Planar）。
 *
 * 与 W1 共享 [TraceSessionController.shared]：W1 切语言 / 选参考、
 * 本窗拖滑块 / 换色 / 锁定都在同一 StateFlow 上即时重组；Stage HUD
 * （后续步骤）复用同一控件语义。本宿主只负责取 navigator 关闭自身；
 * 内容树 [ConsoleContent] 不依赖 navigator，便于复用与测试。
 */
@Composable
fun ConsoleWindowContent(controller: TraceSessionController) {
    val navigator = LocalSpatialNavigator.current
    val feedback = rememberTraceFeedback(controller)
    val actions = rememberTraceActions(controller, feedback)

    // 系统标题栏关闭容器时组合被销毁：同步控制器 consoleOpen=false，
    // 保证 W1 按钮状态与实际窗口数一致（反复开关幂等）。
    DisposableEffect(Unit) {
        onDispose { controller.setConsoleOpen(false) }
    }

    ConsoleContent(
        controller = controller,
        feedback = feedback,
        actions = actions,
        onClose = {
            feedback.close()
            runCatching {
                navigator.closeWindowContainer(
                    TraceSessionController.CONSOLE_WINDOW_ID,
                    TraceSessionController.CONSOLE_WINDOW_ID,
                )
            }
            controller.setConsoleOpen(false)
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConsoleContent(
    controller: TraceSessionController,
    feedback: TraceFeedback,
    actions: TraceActions,
    onClose: () -> Unit,
    /**
     * Initial vertical scroll offset in pixels. Production always uses the
     * default 0 (top of the console); the JVM store screenshot tests pass a
     * tuned offset to frame the ink-color / line-art section that sits below
     * the fold of the real 620x720dp default window.
     */
    initialScrollPx: Int = 0,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val settings = state.settings
    val adjustments = state.adjustments
    val opaque = settings.reduceTransparency
    val locked = adjustments.locked
    // 权限说明门：CTA 与错误条重试都经 gate.launch；NEED_PERMISSION 错误条
    // 单独提供「打开系统设置」出口（见下方 TraceErrorBanner 分流）。
    val launchGate = rememberStageLaunchGate(controller, feedback, actions)
    val context = LocalContext.current

    // 重新标定二次确认：3 秒内再点成立，超时自动恢复（SPEC §5.5）。
    // 武装状态 / 计时由共享句柄持有，Stage HUD 复用同一实现。
    val recalArm = rememberRecalibrateArm { controller.confirmRecalibrate() }

    // 选纸白触发对比度兜底后的一次性双语提示（4.2 s 自动消失；瞬时态不进商店帧）。
    var paperWhiteNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(paperWhiteNotice) {
        if (paperWhiteNotice != null) {
            delay(PAPER_WHITE_CONTRAST_NOTICE_MS)
            paperWhiteNotice = null
        }
    }

    val cornerIndex = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> 3
        else -> state.calibrationStep.cornerIndex
    }
    val statusTone = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> TraceTone.OK
        CalibrationStatus.CALIBRATING, CalibrationStatus.RECOVERING -> TraceTone.WARN
        CalibrationStatus.INVALID -> TraceTone.DANGER
        CalibrationStatus.NO_REFERENCE -> TraceTone.SECONDARY
    }
    val statusLabel = when (state.calibrationStatus) {
        CalibrationStatus.NO_REFERENCE -> copy.statusNoReference
        CalibrationStatus.CALIBRATING -> copy.statusCalibrating
        CalibrationStatus.CALIBRATED -> copy.statusCalibrated
        CalibrationStatus.RECOVERING -> copy.statusRecovering
        CalibrationStatus.INVALID -> copy.statusInvalid
        CalibrationStatus.RESTORED -> copy.statusRestored
    }
    // 锁定态下状态卡只保留短状态；完整动作提示（可隐藏参考图或解锁）由
    // 图层调整卡内的琥珀横幅唯一承载，避免同一句提示在一屏重复两次。
    val statusCardMessage = if (locked && state.statusKey == TraceStatusKey.LOCKED_HINT) {
        copy.statusLockedShort
    } else {
        copy.status(state.statusKey, state.statusArg)
    }

    // 根 Box 承载权限说明 overlay（全屏遮罩）；滚动 Column 是唯一内容流，
    // gate.Host 作为末尾兄弟节点挂在滚动容器之外。
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                // 内容最小宽度 480 dp（TraceTokens.ConsoleMinWidth）：SDK 6.3.4 的
                // windowContainerConstraints 数值约束修饰符为 internal，公开 DSL 的
                // defaultResizeRestriction 只控制等比/非等比；这里用公开 widthIn
                // 声明内容下限，默认 620 dp 窗口不受影响。
                .widthIn(min = TraceTokens.ConsoleMinWidth)
                .fillMaxSize()
                // 与 W1 一致：玻璃面铺满容器（圆角 clip + 系统 material 背景），
                // 内容统一用内层 WindowPadding=24 留白；旧版外层 12dp 造成两窗
                // 玻璃外边距不一致（评审 #17）。
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                    fill = TraceTokens.GlassWindow,
                    opaque = opaque,
                )
                .padding(TraceTokens.WindowPadding)
                .verticalScroll(rememberScrollState(initial = initialScrollPx))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.H -> {
                            controller.setVisible(!adjustments.visible); true
                        }
                        Key.L -> {
                            controller.setLocked(!locked); true
                        }
                        Key.R -> {
                            if (!locked) {
                                feedback.commit()
                                recalArm.armOrConfirm()
                            }
                            true
                        }
                        Key.Escape -> {
                            onClose(); true
                        }
                        else -> false
                    }
                },
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
        ) {
            // ---- 标题栏 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    TraceSectionTitle(text = copy.consoleTitle)
                    TraceMeta(text = copy.consoleSubtitle)
                }
                TraceIconButton(
                    icon = TraceIcons.Close,
                    contentDescription = copy.closeConsole,
                    onClick = onClose,
                    tone = TraceTone.SECONDARY,
                )
            }

            // ---- Stage 错误条 ----
            controller.stageError?.let { error ->
                val message = when (error) {
                    StageError.NEED_PERMISSION -> copy.permissionDenied
                    StageError.NO_TRACKING -> copy.stageNoTracking
                    StageError.UNAVAILABLE -> copy.stageUnavailable
                }
                if (error == StageError.NEED_PERMISSION) {
                    // onboarding #10：权限被拒后的出口是系统应用详情设置页
                    // （LaunchActivity.openApplicationDetailsSettings 自带
                    // NEW_TASK 与 try/catch）；上下文解析不到 Activity 时
                    // 退化为关闭错误条，保留文案引导。
                    TraceErrorBanner(
                        message = message,
                        dismissDescription = copy.close,
                        onDismiss = controller::dismissStageError,
                        actionText = copy.openSystemSettings,
                        onAction = {
                            LaunchActivity.from(context)?.openApplicationDetailsSettings()
                                ?: controller.dismissStageError()
                        },
                    )
                } else {
                    TraceErrorBanner(
                        message = message,
                        dismissDescription = copy.close,
                        onDismiss = controller::dismissStageError,
                        actionText = copy.retry,
                        onAction = {
                            controller.dismissStageError()
                            launchGate.launch()
                        },
                    )
                }
            }

            // ---- 标定状态卡 ----
            TraceGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(TraceTokens.RadiusPanel),
                fill = TraceTokens.GlassCard,
                opaque = opaque,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(TraceTokens.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
                ) {
                    StageCornerGuide(corner = cornerIndex, modifier = Modifier.size(86.dp, 62.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TraceBadge(text = statusLabel, tone = statusTone)
                            // 「角点 n/3」用 1 基当前角号；CornerGuide 仍用上面的
                            // 0 基 cornerIndex（index<corner 已完成 / index==corner 当前）。
                            TraceMeta(
                                text = copy.cornerProgress(
                                    cornerProgressNumber(state.calibrationStatus, state.calibrationStep),
                                ),
                            )
                        }
                        TraceMeta(
                            text = statusCardMessage,
                            color = TraceTokens.TextPrimary,
                            fontWeight = TraceTokens.BodyWeight,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }

            TraceButton(
                text = copy.enterStage,
                onClick = launchGate::launch,
                tone = TraceTone.PRIMARY,
                leadingIcon = TraceIcons.FrameCorners,
                contentDescription = copy.enterStageDesc,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            )

            // ---- 图层调整 ----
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
                    verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
                ) {
                    TraceSectionTitle(text = copy.sectionAdjustments)

                    if (locked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .traceGlassSurface(
                                    shape = RoundedCornerShape(TraceTokens.RadiusRow),
                                    fill = TraceTokens.WarningSoft,
                                    opaque = true,
                                    elevation = 0.dp,
                                )
                                .padding(TraceTokens.Space12),
                        ) {
                            com.pico.spatial.ui.design.Icon(
                                imageVector = TraceIcons.Lock,
                                contentDescription = null,
                                tint = TraceTokens.WarnInk,
                                modifier = Modifier.size(22.dp),
                            )
                            TraceMeta(
                                text = copy.status(TraceStatusKey.LOCKED_HINT, null),
                                color = TraceTokens.WarnInk,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    val opacityPercent = AdjustmentsRules.opacityPercent(adjustments.opacity)
                    TraceSliderRow(
                        label = copy.opacityLabel,
                        valueText = "$opacityPercent%",
                        value = opacityPercent.toFloat(),
                        valueRange = 0f..100f,
                        onValueChange = { p -> controller.setOpacityPercent(p.roundToInt()) },
                        onDecrease = { controller.setOpacityPercent((opacityPercent - 1).coerceAtLeast(0)) },
                        onIncrease = { controller.setOpacityPercent((opacityPercent + 1).coerceAtMost(100)) },
                        decreaseDescription = copy.decreaseDesc,
                        increaseDescription = copy.increaseDesc,
                        enabled = !locked,
                    )

                    val scalePercent = (adjustments.scale * 100).roundToInt()
                    TraceSliderRow(
                        label = copy.scaleLabel,
                        valueText = "$scalePercent%",
                        value = scalePercent.toFloat(),
                        valueRange = AdjustmentLimits.SCALE_MIN * 100..AdjustmentLimits.SCALE_MAX * 100,
                        onValueChange = { p -> controller.setScale(p / 100f) },
                        onDecrease = { controller.setScale(((scalePercent - 1) / 100f).coerceAtLeast(AdjustmentLimits.SCALE_MIN)) },
                        onIncrease = { controller.setScale(((scalePercent + 1) / 100f).coerceAtMost(AdjustmentLimits.SCALE_MAX)) },
                        decreaseDescription = copy.decreaseDesc,
                        increaseDescription = copy.increaseDesc,
                        enabled = !locked,
                    )

                    TraceSliderRow(
                        label = copy.rotationLabel,
                        valueText = "${adjustments.rotationDeg}°",
                        value = adjustments.rotationDeg.toFloat(),
                        valueRange = AdjustmentLimits.ROTATION_MIN_DEG.toFloat()..AdjustmentLimits.ROTATION_MAX_DEG.toFloat(),
                        onValueChange = { deg -> controller.setRotationDeg(deg.roundToInt()) },
                        onDecrease = { controller.rotateBy(-AdjustmentLimits.ROTATION_STEP_DEG) },
                        onIncrease = { controller.rotateBy(AdjustmentLimits.ROTATION_STEP_DEG) },
                        decreaseDescription = copy.decreaseDesc,
                        increaseDescription = copy.increaseDesc,
                        enabled = !locked,
                        keyboardModifier = Modifier.traceRotationKeyAdjust { delta -> controller.rotateBy(delta) },
                    )

                    // 线稿色板
                    Column(verticalArrangement = Arrangement.spacedBy(TraceTokens.Space8)) {
                        TraceMeta(text = copy.inkLabel, color = TraceTokens.TextPrimary, fontWeight = FontWeight.SemiBold)
                        InkSwatchRow(
                            selected = adjustments.ink,
                            language = state.language,
                            label = copy.inkLabel,
                            enabled = !locked,
                            onSelect = { ink ->
                                feedback.select()
                                controller.setInk(ink)
                                // SPEC §5.5 纸白兜底（core 纯策略
                                // AdjustmentsRules.paperWhiteFallback 的 UI 派发）：
                                // 纸白与浅色背景明度接近，自动开增强并把不透明度
                                // 提到 ≥85%；锁定时色板 enabled=false 不会触发。
                                if (ink == InkColor.PAPER_WHITE && !locked) {
                                    if (!adjustments.lineArtEnabled) {
                                        controller.setLineArtEnabled(true)
                                    }
                                    if (AdjustmentsRules.opacityPercent(adjustments.opacity) <
                                        AdjustmentsRules.PAPER_WHITE_FALLBACK_PERCENT
                                    ) {
                                        controller.setOpacityPercent(
                                            AdjustmentsRules.PAPER_WHITE_FALLBACK_PERCENT,
                                        )
                                    }
                                    paperWhiteNotice = copy.paperWhiteContrastHint
                                }
                            },
                        )
                        paperWhiteNotice?.let { notice ->
                            TraceMeta(
                                text = notice,
                                color = TraceTokens.WarnInk,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }

                    TraceSwitchRow(
                        label = copy.lineArtToggle,
                        description = copy.lineArtHint,
                        checked = adjustments.lineArtEnabled,
                        enabled = !locked,
                        onCheckedChange = { v ->
                            feedback.select()
                            controller.setLineArtEnabled(v)
                        },
                    )
                    if (adjustments.lineArtEnabled) {
                        TraceSliderRow(
                            label = copy.lineArtStrength,
                            valueText = "${adjustments.lineArtStrength}${copy.strengthPercent}",
                            value = adjustments.lineArtStrength.toFloat(),
                            valueRange = AdjustmentLimits.STRENGTH_MIN.toFloat()..AdjustmentLimits.STRENGTH_MAX.toFloat(),
                            onValueChange = { v -> controller.setLineArtStrength(v.roundToInt()) },
                            onDecrease = { controller.setLineArtStrength((adjustments.lineArtStrength - 5).coerceAtLeast(AdjustmentLimits.STRENGTH_MIN)) },
                            onIncrease = { controller.setLineArtStrength((adjustments.lineArtStrength + 5).coerceAtMost(AdjustmentLimits.STRENGTH_MAX)) },
                            decreaseDescription = copy.decreaseDesc,
                            increaseDescription = copy.increaseDesc,
                            enabled = !locked,
                        )
                    }

                    // ---- 操作按钮组 ----
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
                        verticalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
                    ) {
                        TraceButton(
                            text = if (adjustments.visible) copy.visibilityHide else copy.visibilityShow,
                            onClick = {
                                feedback.commit()
                                controller.setVisible(!adjustments.visible)
                            },
                            tone = TraceTone.FROST,
                            leadingIcon = if (adjustments.visible) TraceIcons.EyeOff else TraceIcons.Eye,
                            contentDescription = copy.visibilityDesc,
                            modifier = Modifier.height(60.dp),
                        )
                        TraceButton(
                            text = if (locked) copy.unlock else copy.lock,
                            onClick = {
                                feedback.lockToggle()
                                controller.setLocked(!locked)
                            },
                            tone = TraceTone.SECONDARY,
                            leadingIcon = if (locked) TraceIcons.LockOpen else TraceIcons.Lock,
                            contentDescription = copy.lockDesc,
                            modifier = Modifier.height(60.dp),
                        )
                        TraceButton(
                            text = if (recalArm.armed) copy.recalibrateArmed else copy.recalibrate,
                            onClick = {
                                feedback.commit()
                                if (!locked) recalArm.armOrConfirm()
                            },
                            tone = if (recalArm.armed) TraceTone.DANGER else TraceTone.SECONDARY,
                            leadingIcon = TraceIcons.Refresh,
                            enabled = !locked,
                            contentDescription = copy.recalibrateDesc,
                            modifier = Modifier.height(60.dp),
                        )
                    }

                    TraceMeta(text = copy.keyboardHint, color = TraceTokens.TextMuted)
                }
            }
        }

        launchGate.Host(opaque = opaque)
    }
}
