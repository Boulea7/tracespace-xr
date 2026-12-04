/*
 * TraceSpace MR 临摹舞台界面（SPEC §5.4 / §6 / §8；接线方案见
 * docs/RUNTIME_WIRING.md）。本文件是 TraceSpace 自有的 Stage 内容外壳与
 * HUD 卡片树；其中后台暂停 / 恢复时释放与重建跟踪会话的生命周期模式
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * （upstream `TracingApp.PaperStage` 的 LocalLifecycleOwner RESUMED 观察 +
 * `LaunchedEffect(active) { tracker.run() }`，快照 commit
 * 564f960658dfb8496219bfaf56e196412d5e2b40，Copyright (c) 2026 Boulea7），
 * 对应函数 KDoc 内保留同一注记。直接移植的跟踪 / 几何 / 准星 / 场景 /
 * 位图代码分别在 `spatial/stage/` 与 `ui/stage/` 各新文件的文件头注明。
 */
package io.github.boulea7.tracespace.ui.stage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.tracespace.core.AdjustmentLimits
import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.InkSelectionPolicy
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.cornerProgressNumber
import io.github.boulea7.tracespace.spatial.stage.StageScene
import io.github.boulea7.tracespace.spatial.stage.StageSceneArt
import io.github.boulea7.tracespace.spatial.stage.StageTrackingPhase
import io.github.boulea7.tracespace.spatial.stage.TraceStageGateway
import io.github.boulea7.tracespace.spatial.stage.TraceStageRuntime
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.InkSwatchRow
import io.github.boulea7.tracespace.ui.components.RecalibrateArmHandle
import io.github.boulea7.tracespace.ui.components.StageCornerGuide
import io.github.boulea7.tracespace.ui.components.TraceBadge
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceErrorBanner
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import io.github.boulea7.tracespace.ui.components.rememberRecalibrateArm
import io.github.boulea7.tracespace.ui.rememberTraceActions
import io.github.boulea7.tracespace.ui.rememberTraceFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 纸白对比度兜底提示在 HUD 状态区的可见时长（ms），与 W2 控制台一致。 */
private const val PAPER_WHITE_HUD_NOTICE_MS = 4_200L

/**
 * S1 MR 临摹舞台的 Stage 内容外壳（SPEC §5.4 / §6 / §8，
 * docs/RUNTIME_WIRING.md §2–§4）。
 *
 * 本步骤把已接通的 PICO 跟踪适配层（[io.github.boulea7.tracespace.spatial.stage.StageTrackingRunner]）
 * 经 [TraceStageRuntime] 接入：[StageScene] 以 B 的方式渲染头部 8 m 射线
 * 3D 开口准星与按 `PaperFrame` 米制放置的参考图实体（法线抬 1 mm、
 * 旋转保比例）；3 秒倒计时与 Space/Enter/按钮立即取点共用
 * [TraceStageRuntime.markCorner] 唯一派发点，每次取点喂 `CalibrationMachine`
 * 并翻译为 [TraceIntent] 驱动共享 [TraceSessionController]。HUD 失败 / 拒绝
 * 文案全部复用 `TraceCopy` 的中英完整句（错误键由
 * `TraceCopyCompletenessTest` 锁定）。
 *
 * 不变量：米制纸面叠加只在机器构建出有效 frame 后由 Scene 渲染；
 * Stage 组合销毁（系统返回 / 退出按钮 / 系统关闭）时同步 ExitStage 并
 * 释放跟踪会话与 ECS 实体。
 *
 * 后台暂停 / 恢复时按生命周期释放与重建跟踪会话的模式
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * （upstream `TracingApp.PaperStage` 的 `LocalLifecycleOwner` RESUMED 观察 +
 * `LaunchedEffect(active) { tracker.run() }`，Copyright (c) 2026 Boulea7）。
 */
@Composable
fun PaperStageContent(controller: TraceSessionController) {
    val navigator = LocalSpatialNavigator.current
    val feedback = rememberTraceFeedback(controller)
    val actions = rememberTraceActions(controller, feedback)
    val scope = rememberCoroutineScope()
    val runtime = remember { TraceStageGateway.newStageRuntime(controller) }

    val ui by runtime.ui.collectAsState()
    val state by controller.state.collectAsState()
    val reference = state.current
    val paperBitmap = rememberStageReferenceBitmap(reference)

    // 重标 3 秒武装两态由 Stage 外壳持有（SPEC §5.5 / §8）：HUD 按钮与
    // 键盘 R 共用同一 handle；第二次确认走 runtime.requestRecalibrate()。
    val recalArm = rememberRecalibrateArm { runtime.requestRecalibrate() }

    // 退出失败兜底（interaction #18）：closeStage 抛异常时在 HUD 显示
    // STAGE_EXIT_FAILED Warn 行，引导系统返回键或再点退出。
    var exitFailed by remember { mutableStateOf(false) }

    // 线稿增强遮罩：IO 像素管线 + referenceId/强度桶 LRU 缓存；W2 控制台
    // 的开关 / 强度 / 五色经共享 state 即时作用到 Stage 纸面实体。
    val enhanceCache = remember { StageLineArtCache() }
    val enhancedBitmap = rememberStageEnhancedMask(
        source = paperBitmap,
        referenceId = reference?.id,
        enabled = state.adjustments.lineArtEnabled,
        strength = state.adjustments.lineArtStrength,
        cache = enhanceCache,
    )
    DisposableEffect(enhanceCache) {
        onDispose { enhanceCache.clear() }
    }

    // Stage 组合销毁（系统返回 / 退出按钮 / 系统关闭）时释放运行时并 ExitStage。
    DisposableEffect(runtime) {
        runtime.onMarkAccepted = { feedback.commit() }
        runtime.start(scope)
        onDispose {
            runtime.onMarkAccepted = null
            runtime.close()
            controller.dispatch(TraceIntent.ExitStage)
        }
    }

    // 生命周期后台暂停（Home / 系统遮罩使 Activity 低于 RESUMED，但 Stage
    // 组合通常仍存活）：释放平面 / 头姿 provider 与轮询；回到 RESUMED 重建
    // 跟踪会话。flow.frame 与 profile 恢复态由 runtime 保留（对齐上游 B）。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, runtime) {
        val observer = LifecycleEventObserver { _, _ ->
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                runtime.resumeTracking()
            } else {
                runtime.pauseTracking()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 场景 ECS 失败对齐上游：置失败态后关闭 Stage，W1 错误条可重试。
    // closeStage 异常（容器已销毁 / SDK 拒绝）时不静默：置 exitFailed，
    // HUD 给出系统返回键 / 再点退出的兜底提示（interaction #18）。
    LaunchedEffect(ui.sceneFailed) {
        if (ui.sceneFailed) {
            val closed = runCatching { navigator.closeStage() }.isSuccess
            if (!closed) exitFailed = true
        }
    }

    val exitStage: () -> Unit = {
        feedback.close()
        scope.launch {
            val closed = runCatching { navigator.closeStage() }.isSuccess
            if (!closed) exitFailed = true
        }
    }
    val openConsole: () -> Unit = {
        feedback.select()
        actions.openConsole()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .stageKeyBindings(controller, runtime, recalArm, exitStage),
    ) {
        StageScene(
            art = StageSceneArt(
                frame = ui.frame,
                adjustments = state.adjustments,
                bitmap = paperBitmap,
                bundledId = reference?.takeIf { it.isBundled }?.id,
                enhancedBitmap = enhancedBitmap,
            ),
            aim = ui.aim,
            reticleGuidesEnabled = state.settings.reticleEnabled,
            onSceneFailure = runtime::onSceneFailure,
            hud = {
                StageCalibrationContent(
                    controller = controller,
                    onOpenConsole = openConsole,
                    onExit = exitStage,
                    recalArm = recalArm,
                    exitFailed = exitFailed,
                    onDismissExitFailed = { exitFailed = false },
                    hud = StageHudState(
                        countdownSeconds = ui.countdownSeconds,
                        countdownRunning = ui.countdownRunning,
                        phase = ui.phase,
                        terminalError = ui.terminalError,
                        sceneFailed = ui.sceneFailed,
                        profileRestoring = ui.profileRestoring,
                    ),
                    onToggleCountdown = {
                        feedback.commit()
                        runtime.toggleCountdown()
                    },
                    onMarkNow = runtime::markCorner,
                    onRetake = runtime::retakeCorners,
                    onRecalibrate = runtime::requestRecalibrate,
                    onRetryTracking = runtime::restartTracking,
                    feedbackOverride = feedback,
                )
            },
        )
    }
}

/**
 * Stage HUD 卡片的运行时派生状态（不进 Controller：倒计时 / 跟踪阶段 /
 * 场景与跟踪终态是 Stage 本地编排态；标定步骤与反馈仍在共享状态）。
 * 默认 [phase] 为 [StageTrackingPhase.TRACKING]，使 JVM 截图测试在
 * 无运行时时渲染真实的 AIM_TR 引导句。
 */
internal data class StageHudState(
    val countdownSeconds: Int = 0,
    val countdownRunning: Boolean = false,
    val phase: StageTrackingPhase = StageTrackingPhase.TRACKING,
    val terminalError: StageError? = null,
    val sceneFailed: Boolean = false,
    /** 启动 profile 自动恢复等待中（runtime 快照透传）；默认 false 保证既有夹具不变。 */
    val profileRestoring: Boolean = false,
)

/**
 * MR 舞台内的三点标定 HUD 卡片树（相机锚定 Controls AttachmentPanel 的
 * 内容；556 dp 宽、最高 400 dp 滚动，对齐上游 `TraceHud` 尺寸与
 * `TraceTokens.StageHudWidth/MaxHeight`）。本组合不读取
 * `LocalSpatialNavigator` 等 Spatial SDK CompositionLocal，JVM 截图测试
 * 可直接以真实标定状态（如 AIM_TR 中间步骤）渲染；动作回调在测试中传
 * 空 lambda / 默认 no-op，生产调用点 [PaperStageContent] 接入运行时。
 *
 * 签名 `(controller, onOpenConsole, onExit)` 保持不变以兼容
 * `StoreScreenScreenshotTest`；其余参数均有默认值。
 *
 * [cardMaxHeight] 默认取 [TraceTokens.StageHudMaxHeight]（生产 400 dp，超出
 * 卡片纵向滚动）；JVM 商店帧为了在一张静态 PNG 内完整收录加长后的双语引导
 * 与标定自检句，由 StageCaptureHost 传入更大的上限——树、文案与布局不变，
 * 只是不触发滚动裁切（与 ConsoleContent.initialScrollPx 同为测试取景参数）。
 */
@Composable
internal fun StageCalibrationContent(
    controller: TraceSessionController,
    onOpenConsole: () -> Unit,
    onExit: () -> Unit,
    hud: StageHudState = StageHudState(),
    onToggleCountdown: () -> Unit = {},
    onMarkNow: () -> Unit = {},
    onRetake: () -> Unit = {},
    onRecalibrate: () -> Unit = {},
    onRetryTracking: () -> Unit = {},
    /**
     * 快捷调整行的刻意提交反馈。生产由 [PaperStageContent] 传入真实
     * [TraceFeedback]（平台触觉 / 音效）；JVM 截图宿主省略时退化为
     * null 平台双保险（点击回调在帧测试中不会触发）。
     */
    feedbackOverride: TraceFeedback? = null,
    /**
     * 重标 3 秒武装句柄。生产由 [PaperStageContent] 持有并同时驱动键盘 R；
     * JVM 截图宿主省略时使用独立的未武装句柄（武装态帧由
     * [StageRecalibrateButton] 直接渲染）。
     */
    recalArm: RecalibrateArmHandle = rememberRecalibrateArm { onRecalibrate() },
    /** 退出失败兜底提示（[PaperStageContent] catch closeStage 后置位）。 */
    exitFailed: Boolean = false,
    onDismissExitFailed: () -> Unit = {},
    cardMaxHeight: Dp = TraceTokens.StageHudMaxHeight,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency
    val locked = state.adjustments.locked
    val feedback = feedbackOverride ?: remember(controller) {
        TraceFeedback(haptic = null, cue = null) { controller.value.settings }
    }

    // Stage 快捷色板选纸白后的一次性双语提示（与 W2 控制台同一 copy 键、
    // 同一 4.2 s 窗口；瞬时态不进商店静态帧）。
    var paperWhiteNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(paperWhiteNotice) {
        if (paperWhiteNotice != null) {
            delay(PAPER_WHITE_HUD_NOTICE_MS)
            paperWhiteNotice = null
        }
    }

    // 倒计时切换按钮的无障碍名称必须与当前动作同源：运行中可见文本是
    // 「取消倒计时 / Cancel countdown」，contentDescription 不能恒为启动动作。
    val countdownToggleText = if (hud.countdownRunning) {
        copy.status(io.github.boulea7.tracespace.core.TraceStatusKey.CALIB_CANCEL_COUNTDOWN)
    } else {
        copy.stageMarkCountdown
    }
    val countdownToggleDesc = countdownToggleText

    val cornerIndex = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> 3
        else -> state.calibrationStep.cornerIndex
    }
    val statusLabel = when (state.calibrationStatus) {
        CalibrationStatus.NO_REFERENCE -> copy.statusNoReference
        CalibrationStatus.CALIBRATING -> copy.statusCalibrating
        CalibrationStatus.CALIBRATED -> copy.statusCalibrated
        CalibrationStatus.RECOVERING -> copy.statusRecovering
        CalibrationStatus.INVALID -> copy.statusInvalid
        CalibrationStatus.RESTORED -> copy.statusRestored
    }
    val statusTone = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> TraceTone.OK
        CalibrationStatus.CALIBRATING, CalibrationStatus.RECOVERING -> TraceTone.WARN
        CalibrationStatus.INVALID -> TraceTone.DANGER
        CalibrationStatus.NO_REFERENCE -> TraceTone.SECONDARY
    }

    // 状态句优先级：profile 恢复等待句 > 单次取点拒绝反馈（3.5 s 窗）>
    // 场景失败 > 跟踪终态 > 倒计时读数 > 平面 / 头姿启动阶段提示 > 标定步骤
    // 引导句。全部走 TraceCopy。
    val feedbackError = state.calibFeedback
    val statusText = when {
        hud.profileRestoring -> copy.stageRestoringProfile
        feedbackError != null -> copy.status(feedbackError.key)
        hud.sceneFailed -> copy.stageSceneFailed
        hud.terminalError != null -> when (hud.terminalError) {
            StageError.NEED_PERMISSION -> copy.stageNeedPermission
            StageError.NO_TRACKING -> copy.stageNoTracking
            StageError.UNAVAILABLE -> copy.stageUnavailable
        }
        hud.countdownRunning -> copy.countdown(hud.countdownSeconds.coerceIn(1, 3))
        state.calibrationStatus == CalibrationStatus.CALIBRATING &&
            (hud.phase == StageTrackingPhase.STARTING || hud.phase == StageTrackingPhase.WAIT_PLANES) ->
            copy.stageWaitPlanes
        state.calibrationStatus == CalibrationStatus.CALIBRATING &&
            hud.phase == StageTrackingPhase.WAIT_HEAD -> copy.stageWaitHead
        else -> copy.status(state.statusKey, state.statusArg)
    }
    val statusColor = when {
        hud.profileRestoring -> TraceTokens.TextMuted
        feedbackError != null ||
            state.calibrationStatus == CalibrationStatus.INVALID ||
            hud.terminalError != null ||
            hud.sceneFailed -> TraceTokens.Danger
        else -> TraceTokens.TextPrimary
    }

    Column(
        modifier = Modifier
            .width(TraceTokens.StageHudWidth)
            .heightIn(max = cardMaxHeight)
            .traceGlassSurface(
                shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                fill = TraceTokens.GlassWindowStrong,
                opaque = opaque,
            )
            .padding(TraceTokens.CardPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                TraceSectionTitle(text = copy.stageHudTitle)
                TraceMeta(text = copy.stageHudSubtitle)
            }
            TraceIconButton(
                icon = TraceIcons.Close,
                contentDescription = copy.stageExit,
                onClick = onExit,
                tone = TraceTone.SECONDARY,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
        ) {
            TraceBadge(text = statusLabel, tone = statusTone)
            // 与 W2 状态卡同一个 CornerGuide（86×62 dp）：record 后 Read
            // 复核 Badge / 角点图 / 进度文字在 556 dp 卡内不挤压。
            StageCornerGuide(corner = cornerIndex, modifier = Modifier.size(86.dp, 62.dp))
            TraceMeta(
                // 进度计数走 1 基角号（首点「角点 1/3」）；上面的 0 基
                // cornerIndex 仍只用于「重新取点」按钮显隐等 CornerGuide 语义。
                text = copy.cornerProgress(
                    cornerProgressNumber(state.calibrationStatus, state.calibrationStep),
                ),
                color = TraceTokens.TextMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        TraceMeta(
            text = statusText,
            color = statusColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )

        // 纸白对比度兜底提示（HUD 状态区；W2 控制台同一 copy 键）。
        paperWhiteNotice?.let { notice ->
            TraceMeta(
                text = notice,
                color = TraceTokens.WarnInk,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        // 退出失败兜底 Warn 行（interaction #18）：不阻断 HUD，可关闭；
        // 主路径仍是系统返回键 / 再点退出。
        if (exitFailed) {
            TraceErrorBanner(
                message = copy.stageExitFailed,
                dismissDescription = copy.close,
                onDismiss = onDismissExitFailed,
                tone = TraceTone.WARN,
            )
        }

        when {
            hud.sceneFailed -> {
                StageHudActionRow {
                    TraceButton(
                        text = copy.stageExit,
                        onClick = onExit,
                        tone = TraceTone.SECONDARY,
                        leadingIcon = TraceIcons.Close,
                        contentDescription = copy.stageExit,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                }
            }

            hud.terminalError != null -> {
                StageHudActionRow {
                    TraceButton(
                        text = copy.retry,
                        onClick = onRetryTracking,
                        tone = TraceTone.PRIMARY,
                        leadingIcon = TraceIcons.Refresh,
                        contentDescription = copy.retry,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                    TraceButton(
                        text = copy.stageExit,
                        onClick = onExit,
                        tone = TraceTone.SECONDARY,
                        leadingIcon = TraceIcons.Close,
                        contentDescription = copy.stageExit,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                }
            }

            state.calibrationStatus == CalibrationStatus.CALIBRATING -> {
                StageHudActionRow {
                    TraceButton(
                        text = countdownToggleText,
                        onClick = onToggleCountdown,
                        tone = TraceTone.PRIMARY,
                        leadingIcon = TraceIcons.FrameCorners,
                        contentDescription = countdownToggleDesc,
                        // 恢复等待期禁用屏幕取点入口；键盘 Space 仍经
                        // runtime.markCorner 的 GAVE_UP 路径放行（问题 7）。
                        enabled = !hud.profileRestoring,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                    TraceButton(
                        text = copy.stageMarkNow,
                        onClick = onMarkNow,
                        tone = TraceTone.FROST,
                        leadingIcon = TraceIcons.FrameCorners,
                        contentDescription = copy.stageMarkNow,
                        enabled = !hud.profileRestoring,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                }
                StageHudActionRow {
                    if (cornerIndex > 0) {
                        // 三按钮等宽行去掉 leadingIcon：556 dp 卡内每个按钮约
                        // 161 dp，图标 + 间距会把英文长标签（Retake corners）
                        // 的文本预算压到 ~99 dp 而省略；图标语义由文本与
                        // contentDescription 承载（评审 finding #8）。
                        TraceButton(
                            text = copy.stageRetakeCorners,
                            onClick = onRetake,
                            enabled = !locked,
                            tone = TraceTone.SECONDARY,
                            contentDescription = copy.stageRetakeCorners,
                            modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                        )
                    }
                    TraceButton(
                        text = copy.stageOpenConsole,
                        onClick = onOpenConsole,
                        tone = TraceTone.FROST,
                        contentDescription = copy.openConsole,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                    TraceButton(
                        text = copy.stageExit,
                        onClick = onExit,
                        tone = TraceTone.SECONDARY,
                        contentDescription = copy.stageExit,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                }
                TraceMeta(text = copy.stageMarkHint, color = TraceTokens.TextMuted)
            }

            else -> {
                // CALIBRATED / RESTORED / INVALID / NO_REFERENCE：纸面已由
                // StageScene 按 frame 渲染；HUD 提供重标 / 控制台 / 退出。
                val completed = state.calibrationStatus == CalibrationStatus.CALIBRATED ||
                    state.calibrationStatus == CalibrationStatus.RESTORED
                if (completed) {
                    // 已完成分支的等价高频快捷行（SPEC §8 / 升级 U2/U3）：
                    // 五色 + 隐藏 / 锁定 / 旋转 ±1，全部在卡片 400 dp
                    // maxHeight 滚动内；锁定时变换 / 颜色控件禁用，reducer
                    // 另有锁定守卫，隐藏与解锁仍可用。
                    StageQuickAdjustSection(
                        controller = controller,
                        feedback = feedback,
                        locked = locked,
                        onPaperWhiteFallback = {
                            paperWhiteNotice = copy.paperWhiteContrastHint
                        },
                    )
                }
                // 三按钮等宽行同样不放 leadingIcon，保证英文标签完整（见上）。
                StageHudActionRow {
                    if (completed) {
                        // CALIBRATED / RESTORED：重标走 3 秒武装两态（按钮与
                        // 键盘 R 共用 recalArm；SPEC §5.5 / §8 R 二次确认）。
                        StageRecalibrateButton(
                            armed = recalArm.armed,
                            text = copy.recalibrate,
                            armedText = copy.recalibrateArmed,
                            onClick = { if (!locked) recalArm.armOrConfirm() },
                            enabled = !locked,
                            modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                        )
                    } else {
                        // INVALID / NO_REFERENCE：重标是恢复主路径，保持即时
                        // PRIMARY（不武装），点击直接走 runtime.requestRecalibrate。
                        TraceButton(
                            text = copy.recalibrate,
                            onClick = onRecalibrate,
                            enabled = !locked,
                            tone = if (state.calibrationStatus == CalibrationStatus.INVALID) {
                                TraceTone.PRIMARY
                            } else {
                                TraceTone.FROST
                            },
                            contentDescription = copy.recalibrate,
                            modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                        )
                    }
                    TraceButton(
                        text = copy.stageOpenConsole,
                        onClick = onOpenConsole,
                        tone = TraceTone.FROST,
                        contentDescription = copy.openConsole,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                    TraceButton(
                        text = copy.stageExit,
                        onClick = onExit,
                        tone = TraceTone.SECONDARY,
                        contentDescription = copy.stageExit,
                        modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                    )
                }
                // 标定完成精度自检句（onboarding §4.2/§4.3）：仅 CALIBRATED /
                // RESTORED 显示；INVALID / NO_REFERENCE 不显示。CALIB_DONE 短句
                // 仍保留给 live region 与 W2 状态卡，这里是完整的核对引导。
                if (completed) {
                    TraceMeta(
                        text = copy.calibDoneHint,
                        color = TraceTokens.WarnInk,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TraceMeta(text = copy.keyboardHint, color = TraceTokens.TextMuted)
            }
        }
    }
}

/**
 * Stage HUD 重标按钮（武装两态）。抽成 internal 独立组合以便 JVM 商店帧
 * 直接渲染武装态（`StoreScreenScreenshotTest.realStageRecalArmChinese`
 * 产出 `real-stage-recal-arm-zh.png`）；生产树由
 * [StageCalibrationContent] 已完成分支调用。
 */
@Composable
internal fun StageRecalibrateButton(
    armed: Boolean,
    text: String,
    armedText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TraceButton(
        text = if (armed) armedText else text,
        onClick = onClick,
        tone = if (armed) TraceTone.DANGER else TraceTone.FROST,
        enabled = enabled,
        leadingIcon = TraceIcons.Refresh,
        modifier = modifier,
    )
}

/**
 * 已完成标定 HUD 的快捷调整区（SPEC §8 等价高频操作）：
 * 第一行五色 [InkSwatchRow]（纸白走 [AdjustmentsRules.paperWhiteFallback]
 * 兜底策略，与 W2 控制台同一 core 助手）；
 * 第二行四个 60 dp [TraceIconButton]——隐藏/显示参考图、锁定/解锁、
 * 旋转 −/＋（各 1°）。所有点击经 [TraceFeedback] 给刻意提交反馈。
 * 选中纸白时经 [onPaperWhiteFallback] 在 HUD 状态区显示同一双语提示。
 */
@Composable
private fun StageQuickAdjustSection(
    controller: TraceSessionController,
    feedback: TraceFeedback,
    locked: Boolean,
    onPaperWhiteFallback: () -> Unit = {},
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    Column(verticalArrangement = Arrangement.spacedBy(TraceTokens.Space8)) {
        InkSwatchRow(
            selected = state.adjustments.ink,
            language = state.language,
            label = copy.inkLabel,
            enabled = !locked,
            onSelect = { ink ->
                feedback.select()
                selectStageInk(controller, state.adjustments, ink)
                if (ink == InkColor.PAPER_WHITE) onPaperWhiteFallback()
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TraceIconButton(
                icon = if (state.adjustments.visible) TraceIcons.EyeOff else TraceIcons.Eye,
                contentDescription = copy.visibilityDesc,
                onClick = {
                    feedback.commit()
                    controller.setVisible(!state.adjustments.visible)
                },
                modifier = Modifier.size(TraceTokens.IconButtonSize),
            )
            TraceIconButton(
                icon = if (locked) TraceIcons.LockOpen else TraceIcons.Lock,
                contentDescription = copy.lockDesc,
                onClick = {
                    feedback.lockToggle()
                    controller.setLocked(!locked)
                },
                modifier = Modifier.size(TraceTokens.IconButtonSize),
            )
            TraceIconButton(
                icon = TraceIcons.Minus,
                contentDescription = "${copy.decreaseDesc}${copy.rotationLabel}",
                onClick = {
                    feedback.commit()
                    controller.rotateBy(-AdjustmentLimits.ROTATION_STEP_DEG)
                },
                enabled = !locked,
                iconSize = 22,
                modifier = Modifier.size(TraceTokens.IconButtonSize),
            )
            TraceIconButton(
                icon = TraceIcons.Plus,
                contentDescription = "${copy.increaseDesc}${copy.rotationLabel}",
                onClick = {
                    feedback.commit()
                    controller.rotateBy(AdjustmentLimits.ROTATION_STEP_DEG)
                },
                enabled = !locked,
                iconSize = 22,
                modifier = Modifier.size(TraceTokens.IconButtonSize),
            )
        }
    }
}

/**
 * Stage HUD 五色选择接线：先派发选色，纸白时复用与 W2 控制台同一 core 策略
 * [AdjustmentsRules.paperWhiteFallback]（开增强 + 85% 不透明度地板，保留更高
 * 值），再把附带的增强 / 不透明度变更经 Controller 既有 setter 派发
 * （锁定守卫在 reducer）。
 */
private fun selectStageInk(
    controller: TraceSessionController,
    current: Adjustments,
    ink: InkColor,
) {
    controller.setInk(ink)
    if (ink != InkColor.PAPER_WHITE) return
    val target = AdjustmentsRules.paperWhiteFallback(current)
    if (target.lineArtEnabled != current.lineArtEnabled) {
        controller.setLineArtEnabled(target.lineArtEnabled)
    }
    if (target.opacity != current.opacity) {
        controller.setOpacityPercent(AdjustmentsRules.opacityPercent(target.opacity))
    }
}

/** HUD 按钮行：等间距、可横向滚动由外层卡片纵向滚动兜底（按钮文本单行省略）。 */
@Composable
private fun StageHudActionRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Stage 键盘等价通道（SPEC §8 等价表，KDoc 同步引用）：
 *
 * - **Space / Enter 焦点分流（问题 9）**：preview 阶段对 Space/Enter 一律
 *   返回 false，不无条件消费；改由同一 Modifier 的 bubble [onKeyEvent]
 *   处理 `KeyDown(repeatCount==0)` → [TraceStageRuntime.markCorner] 并消费。
 *   这样当焦点在 HUD 按钮（如「立即取点」/「重新标定」）上时，Button 的
 *   默认点击先在 bubble 链上消费该事件，外层 Box 的 bubble 处理器不再取点，
 *   避免「按 Enter 同时触发焦点按钮和全局取点」的双动作；无焦点按钮时
 *   Space/Enter 仍是全局立即取点路径。
 * - H 隐藏 / 显示参考图；L 锁定 / 解锁；R 在 CALIBRATED/RESTORED 下走
 *   3 秒武装两态（首次 [RecalibrateArmHandle.arm]，武装态内第二次经
 *   [RecalibrateArmHandle.armOrConfirm] 触发重标），INVALID 等状态直接
 *   请求重标；锁定时 R 拒绝。
 * - Esc 退出 Stage；←/→ 旋转 1°（Shift ±5°，走 Controller 锁定守卫）。
 *
 * H/L/R/Esc/方向键保留 preview 全局处理：它们不是 HUD 按钮的默认激活键，
 * 且需要在任意焦点位置生效。
 */
private fun Modifier.stageKeyBindings(
    controller: TraceSessionController,
    runtime: TraceStageRuntime,
    recalArm: RecalibrateArmHandle,
    onExit: () -> Unit,
): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val native = event.nativeKeyEvent
        when (event.key) {
            // Space/Enter 不在 preview 消费：交给 bubble onKeyEvent 与焦点
            // 按钮的默认点击做传播分流（见函数 KDoc）。
            Key.Spacebar, Key.Enter -> false
            Key.H -> {
                controller.setVisible(!controller.value.adjustments.visible)
                true
            }
            Key.L -> {
                controller.setLocked(!controller.value.adjustments.locked)
                true
            }
            Key.R -> {
                if (!controller.value.adjustments.locked) {
                    val status = controller.value.calibrationStatus
                    val completed = status == CalibrationStatus.CALIBRATED ||
                        status == CalibrationStatus.RESTORED
                    if (completed) {
                        // 首次 R 只武装；武装态内第二次 R 经 armOrConfirm
                        // 复位并执行 recalArm 的 onConfirm（requestRecalibrate）。
                        if (recalArm.armed) recalArm.armOrConfirm() else recalArm.arm()
                    } else {
                        runtime.requestRecalibrate()
                    }
                }
                true
            }
            Key.Escape -> {
                onExit()
                true
            }
            Key.DirectionLeft -> {
                val delta = if (native.isShiftPressed) {
                    -AdjustmentLimits.ROTATION_SHIFT_STEP_DEG
                } else {
                    -AdjustmentLimits.ROTATION_STEP_DEG
                }
                controller.rotateBy(delta)
                true
            }
            Key.DirectionRight -> {
                val delta = if (native.isShiftPressed) {
                    AdjustmentLimits.ROTATION_SHIFT_STEP_DEG
                } else {
                    AdjustmentLimits.ROTATION_STEP_DEG
                }
                controller.rotateBy(delta)
                true
            }
            else -> false
        }
    }
    .onKeyEvent { event ->
        // Bubble 阶段的 Space/Enter：仅处理首次按下（忽略长按重复）。
        // 焦点按钮已消费的事件不会到达这里（Compose 传播链消费即止）。
        if (event.type == KeyEventType.KeyDown &&
            (event.key == Key.Spacebar || event.key == Key.Enter) &&
            event.nativeKeyEvent.repeatCount == 0
        ) {
            runtime.markCorner()
            true
        } else {
            false
        }
    }
