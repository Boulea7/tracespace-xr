/*
 * TraceSpace Stage 唯一跟踪编排者（docs/RUNTIME_WIRING.md §2）。
 *
 * 组合用 `remember` 创建、绑定 `rememberCoroutineScope` + SupervisorJob，
 * `DisposableEffect.onDispose` 调 [close]：取消轮询 / 反馈计时并经
 * `StageTrackingRunner.close` 按上游 finally 顺序释放 PICO provider。
 *
 * 本类持有 Stage 内唯一的 `CalibrationMachine` 流程状态与 3 s
 * `core.Countdown`；[markCorner] 是倒计时到点与按键 / 按钮立即取点共用的
 * 唯一派发点：最新 `StageAim` → `core.MarkInput` → 机器 → [CalibrationBridge]
 * → `TraceSessionController.dispatch(TraceIntent)`（Controller 仍是唯一状态
 * 入口，HUD 不持有标定状态）。平面失效事件重置本机流程并派发
 * `CalibrationInvalid`；跟踪会话终态映射 `StageError` 供 HUD 与 W1 错误条。
 *
 * PICO 类型不进入本文件：生产 source 工厂装配 `PicoStageTrackingSources`，
 * JVM 测试可注入假 source（桥接纯逻辑另见 [CalibrationBridgeTest]）。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.CalibrationMachine
import io.github.boulea7.tracespace.core.CalibrationProfile
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.core.Countdown
import io.github.boulea7.tracespace.core.MarkInput
import io.github.boulea7.tracespace.core.SystemClock
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.TraceSessionState
import io.github.boulea7.tracespace.core.Vec3
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Stage 组合层每帧消费的不可变运行时 UI 快照。 */
data class StageRuntimeUi(
    val phase: StageTrackingPhase = StageTrackingPhase.STARTING,
    val aim: StageAim? = null,
    /** 机器构建出的标定 frame；非空时 Scene 渲染纸面、隐藏 3D 准星。 */
    val frame: io.github.boulea7.tracespace.core.PaperFrame? = null,
    val markCount: Int = 0,
    val step: CalibrationStep = CalibrationStep.AIM_TL,
    /** 倒计时显示秒数 3/2/1；0 表示未在倒计时。 */
    val countdownSeconds: Int = 0,
    val countdownRunning: Boolean = false,
    /** StageScene ECS update 失败（对齐上游 failed → 关 Stage）。 */
    val sceneFailed: Boolean = false,
    /** 跟踪会话终态分类（权限 / 不支持 / 不可用）；null 为正常运行。 */
    val terminalError: StageError? = null,
)

class TraceStageRuntime(
    private val controller: TraceSessionController,
    private val clock: Clock = SystemClock,
    private val sourcesFactory: () -> Pair<StagePlaneSource, StageHeadSource> = {
        PicoStagePlaneSource() to PicoStageHeadSource()
    },
) {
    private val _ui = MutableStateFlow(StageRuntimeUi())
    val ui: StateFlow<StageRuntimeUi> = _ui.asStateFlow()

    /** 取点被接受（步骤推进 [Boolean] false / 三点完成 true）时的反馈回调。 */
    var onMarkAccepted: ((completed: Boolean) -> Unit)? = null

    private var scope: CoroutineScope? = null
    private var runner: StageTrackingRunner? = null
    private var pollJob: Job? = null
    private var feedbackJob: Job? = null
    private var controllerCollectJob: Job? = null
    private var terminalReported: StageError? = null

    private var flow: CalibrationFlowState = CalibrationFlowState()
    private var countdown: Countdown = Countdown.markCountdown()
    private var countdownSeconds: Int = 0

    // ---- 跨会话 profile 恢复 / 保存闭环（docs/RUNTIME_WIRING.md §4）----
    /** 启动恢复尝试阶段；每个 runtime 实例（= 一次 Stage 进入）独立。 */
    private enum class ProfileRestorePhase { WAITING, RESTORED, GAVE_UP }

    private var profileRestorePhase: ProfileRestorePhase = ProfileRestorePhase.WAITING
    private var profileRestoreDeadlineMs: Long = 0L

    /**
     * 当前标定闭环对应的 anchor id：启动时为待恢复 profile 的 anchorUuid，
     * 标定完成 / 恢复成功后为 machine flow 的 anchorId。跟踪失效事件只对
     * 该 anchor 生效（对齐上游 `invalidate(id)` 的 `paper.anchorId == id` 过滤）。
     */
    private var profileAnchorId: String? = null

    /** 在 Stage 组合的 scope 中启动跟踪循环与 UI 轮询；重复调用先清理。 */
    fun start(scope: CoroutineScope) {
        if (this.scope === scope && runner != null) return
        close()
        this.scope = scope
        resetProfileRestore()
        val currentRunner = newRunner()
        runner = currentRunner
        currentRunner.start(scope)
        pollJob = scope.launch { pollLoop() }
        controllerCollectJob = scope.launch {
            controller.state.collect { state -> onControllerStateChanged(state) }
        }
        publishSnapshot()
    }

    /** 释放全部协程与跟踪会话（runner 取消走上游 finally 释放顺序）。 */
    fun close() {
        feedbackJob?.cancel()
        pollJob?.cancel()
        controllerCollectJob?.cancel()
        runner?.close()
        feedbackJob = null
        pollJob = null
        controllerCollectJob = null
        runner = null
        scope = null
        terminalReported = null
        profileAnchorId = null
        profileRestorePhase = ProfileRestorePhase.WAITING
        profileRestoreDeadlineMs = 0L
    }

    /** 倒计时按钮：空闲 → 启动 3 s；运行中 → 取消（对齐 B `onCount` 翻转）。 */
    fun toggleCountdown() {
        if (flow.completed || flow.frame != null) return
        if (countdown.isRunning) {
            countdown = countdown.cancel()
            countdownSeconds = 0
        } else {
            countdown = Countdown.markCountdown().start(clock.nowMillis())
            countdownSeconds = COUNTDOWN_START_SECONDS
        }
        publishSnapshot()
    }

    /** 取消倒计时（HUD 取消动作 / 失效 / 重标时内部复用）。 */
    fun cancelCountdown() {
        if (!countdown.isRunning) return
        countdown = countdown.cancel()
        countdownSeconds = 0
        publishSnapshot()
    }

    /**
     * 唯一取点派发点：倒计时到点、Space/Enter、HUD「立即取点」共用。
     * 无有效 aim 时以 `hasSurfaceHit=false` 入机，由机器判 `NO_SURFACE`；
     * 头姿时间戳取命中样本（缺失时回退最近头姿样本时间）。
     */
    fun markCorner(nowMs: Long = clock.nowMillis()) {
        val currentRunner = runner ?: return
        val snapshot = currentRunner.snapshot
        val aim = snapshot.aim
        val input = MarkInput(
            point = aim?.point ?: Vec3.ZERO,
            anchorId = aim?.anchorId,
            observedPoseAtMs = aim?.observedPoseAtMs ?: snapshot.lastPoseAtMs,
            nowMs = nowMs,
            hasSurfaceHit = aim != null,
        )
        val outcome = CalibrationBridge.mark(flow, input)
        flow = outcome.flow
        currentRunner.calibrationContext = calibrationContext()

        // 完成序列（docs/RUNTIME_WIRING.md §4）：先构造并保存 profile，
        // 再派发 DONE 推进 + CalibrationSucceeded（Controller 仍是唯一状态入口）。
        if (outcome is StageMarkOutcome.Completed) {
            saveCompletedProfile(outcome.flow, nowMs)
        }

        CalibrationBridge.intentsFor(outcome).forEach(controller::dispatch)

        when (outcome) {
            is StageMarkOutcome.Advanced -> {
                cancelFeedbackTimer()
                onMarkAccepted?.invoke(false)
            }
            is StageMarkOutcome.Completed -> {
                cancelFeedbackTimer()
                onMarkAccepted?.invoke(true)
            }
            is StageMarkOutcome.Rejected -> scheduleFeedbackClear()
            is StageMarkOutcome.Ignored -> Unit
        }
        publishSnapshot()
    }

    /**
     * 三点完成 → 用当前 anchor basis 构造 [CalibrationProfile] 并交 Controller
     * upsert 落盘。basis 缺失（理论上不会：命中来自房间表面）时跳过保存，
     * 标定成功态与纸面渲染不受影响。
     */
    private fun saveCompletedProfile(completedFlow: CalibrationFlowState, nowMs: Long) {
        val currentRunner = runner ?: return
        val anchorId = completedFlow.anchorId ?: return
        val basis = currentRunner.surfaceFor(anchorId)?.basis
        val profile = StageProfileBridge.buildProfile(
            referenceId = controller.value.currentId,
            flow = completedFlow,
            basis = basis,
            adjustments = controller.value.adjustments,
            nowMs = nowMs,
        ) ?: return
        controller.saveCalibrationProfile(profile)
        profileAnchorId = profile.anchorUuid
        profileRestorePhase = ProfileRestorePhase.RESTORED
    }

    /** 标定中途「重新取点」：本机 flow 回第 1 点，Controller 步骤同步回 AIM_TL。 */
    fun retakeCorners() {
        resetCalibrationFlow()
        controller.dispatch(TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TL))
        publishSnapshot()
    }

    /** HUD / R 键的重新标定：清本机 flow 并走 Controller 的重标确认迁移
     *  （锁定守卫在 Controller / reducer；[TraceSessionController.confirmRecalibrate]
     *  同时删除当前 reference 的 profile，SPEC §5.5）。 */
    fun requestRecalibrate() {
        if (controller.value.adjustments.locked) return
        resetCalibrationFlow()
        controller.confirmRecalibrate()
        publishSnapshot()
    }

    /** 跟踪会话终态后的「重试」：重建 runner（新 HMD provider），保留已完成 frame。 */
    fun restartTracking() {
        val activeScope = scope ?: return
        runner?.close()
        terminalReported = null
        resetProfileRestore()
        val currentRunner = newRunner()
        runner = currentRunner
        currentRunner.start(activeScope)
        publishSnapshot()
    }

    /** StageScene ECS 失败回调：置 UI 态并上报 W1 错误条；组合层随即 closeStage。 */
    fun onSceneFailure() {
        if (_ui.value.sceneFailed) return
        _ui.value = _ui.value.copy(sceneFailed = true)
        controller.reportStageError(StageError.UNAVAILABLE)
    }

    // ------------------------------------------------------------------
    // 内部
    // ------------------------------------------------------------------

    private fun newRunner(): StageTrackingRunner {
        val (planes, head) = sourcesFactory()
        return StageTrackingRunner(
            planes = planes,
            head = head,
            clock = clock,
            eventSink = { event -> onTrackingEvent(event) },
        ).also { it.calibrationContext = calibrationContext() }
    }

    private suspend fun pollLoop() = coroutineScope {
        while (isActive) {
            val nowMs = clock.nowMillis()
            tickCountdown(nowMs)
            publishSnapshot()
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun tickCountdown(nowMs: Long) {
        if (!countdown.isRunning) return
        if (countdown.isFinished(nowMs)) {
            countdown = countdown.cancel()
            countdownSeconds = 0
            markCorner(nowMs)
        } else {
            val remaining = countdown.remainingMs(nowMs)
            countdownSeconds = ((remaining + 999L) / 1_000L).toInt().coerceIn(1, COUNTDOWN_START_SECONDS)
        }
    }

    private fun scheduleFeedbackClear() {
        feedbackJob?.cancel()
        val activeScope = scope ?: return
        feedbackJob = activeScope.launch {
            delay(STAGE_FEEDBACK_WINDOW_MS)
            controller.reportCalibrationFeedback(null)
        }
    }

    private fun cancelFeedbackTimer() {
        feedbackJob?.cancel()
        feedbackJob = null
    }

    /**
     * 平面失效事件（锚点 REMOVED / 移动 >1 mm / 已取点不被覆盖）：
     * 对齐上游 `TraceTracking.invalidate(id)` 的过滤——只有事件 anchor 属于
     * 当前标定 anchor（[CalibrationFlowState.anchorId]）或启动时待恢复
     * profile 的 anchor（[profileAnchorId]）才清空本机三点流程；房间内其他
     * 平面锚点的事件与本纸无关。命中相关 anchor 时取消倒计时 / 反馈窗，
     * 把当前 reference 的 profile 标记失效落盘（下次不自动恢复），并派发
     * `CalibrationInvalid` 让 HUD 进入 INVALID 态提供重标。
     * `PendingAimLost` 只清待取准星（runner 已清 snapshot.aim），不丢 marks。
     */
    private fun onTrackingEvent(event: StageTrackingEvent) {
        val reason = CalibrationBridge.invalidationReason(event) ?: return
        val relevantAnchorId = flow.anchorId ?: profileAnchorId
        if (relevantAnchorId != null && event.anchorId != relevantAnchorId) return
        handleStrictInvalidation(reason)
    }

    /**
     * 严格失效的统一收尾：重置本机 machine 流程、取消倒计时 / 反馈、同步
     * runner 标定上下文、落盘 profile 失效并派发 Controller 失效意图。
     * 启动恢复裁决出确定性失败（锚点移动 / 覆盖丢失）时也走这里，使 HUD
     * 直接进入 A 已有的 INVALID + 重标提示态（任务第 3 步验收项）。
     */
    private fun handleStrictInvalidation(reason: CalibrationError) {
        flow = CalibrationMachine().invalidateMidCalibration(reason)
        countdown = countdown.cancel()
        countdownSeconds = 0
        cancelFeedbackTimer()
        profileRestorePhase = ProfileRestorePhase.GAVE_UP
        runner?.calibrationContext = calibrationContext()
        controller.value.currentId?.let { referenceId ->
            controller.markProfileInvalid(referenceId, clock.nowMillis())
        }
        controller.reportCalibrationInvalid(reason)
        publishSnapshot()
    }

    // ------------------------------------------------------------------
    // Profile 跨会话恢复（Stage 启动后随 50 ms 快照轮询尝试）
    // ------------------------------------------------------------------

    /** 初始化 / 重置一次 Stage 进入的恢复尝试：取当前参考未失效 profile 的 anchor。 */
    private fun resetProfileRestore() {
        profileRestorePhase = ProfileRestorePhase.WAITING
        profileRestoreDeadlineMs = clock.nowMillis() + PROFILE_RESTORE_WINDOW_MS
        val profile = controller.profileFor(controller.value.currentId)
        profileAnchorId = profile?.takeIf { !it.isInvalidated }?.anchorUuid
    }

    /**
     * 每次 UI 轮询（50 ms）调用：房间表面就绪后用 [StageProfileBridge]
     * 裁决恢复。成功 → 用重建 frame 填充本机 completed flow 并派发带
     * adjustments 载荷的 `CalibrationRestored`；确定性失败 → INVALID 通路；
     * 锚点尚未出现则等到 [PROFILE_RESTORE_WINDOW_MS]（覆盖 3.5 s 快照 +
     * 合并余量），超时静默回到三点标定（SPEC §5.6：不弹错误框）。
     */
    private fun tryRestoreProfile() {
        if (profileRestorePhase != ProfileRestorePhase.WAITING) return
        val referenceId = controller.value.currentId
        val profile = controller.profileFor(referenceId)
        if (profile == null || profile.isInvalidated) {
            profileRestorePhase = ProfileRestorePhase.GAVE_UP
            return
        }
        val currentRunner = runner ?: return
        when (val outcome = StageProfileBridge.restore(
            profile = profile,
            surface = currentRunner.surfaceFor(profile.anchorUuid),
        )) {
            is StageProfileBridge.RestoreOutcome.Restored -> applyRestoredProfile(profile, outcome)
            is StageProfileBridge.RestoreOutcome.Unavailable ->
                handleStrictInvalidation(outcome.reason)
            StageProfileBridge.RestoreOutcome.Pending -> {
                if (clock.nowMillis() >= profileRestoreDeadlineMs) {
                    profileRestorePhase = ProfileRestorePhase.GAVE_UP
                }
            }
        }
    }

    /** 恢复成功：本机 flow 直接进入已完成视图（frame + 世界三点），Controller 切 RESTORED 并套用保存调整。 */
    private fun applyRestoredProfile(
        profile: CalibrationProfile,
        restored: StageProfileBridge.RestoreOutcome.Restored,
    ) {
        flow = CalibrationFlowState(
            anchorId = profile.anchorUuid,
            marks = restored.worldMarks,
            step = CalibrationStep.DONE,
            frame = restored.frame,
            lastError = null,
            completed = true,
        )
        profileAnchorId = profile.anchorUuid
        profileRestorePhase = ProfileRestorePhase.RESTORED
        runner?.calibrationContext = calibrationContext()
        controller.dispatch(TraceIntent.CalibrationRestored(profile.adjustments))
        publishSnapshot()
    }

    /**
     * 观察 Controller：W2 控制台或键盘 R 经 `RecalibrateConfirmed` 把状态
     * 带回 CALIBRATING/AIM_TL 时，同步重置 runtime 本机 machine flow 与
     * 倒计时 / 准星纸面（Stage 启动时 flow 本就为空，不会误重置）。
     */
    private fun onControllerStateChanged(state: TraceSessionState) {
        val recalibrated = state.calibrationStatus == io.github.boulea7.tracespace.core.CalibrationStatus.CALIBRATING &&
            state.calibrationStep == CalibrationStep.AIM_TL &&
            (flow.marks.isNotEmpty() || flow.completed || flow.lastError != null)
        if (recalibrated) {
            resetCalibrationFlow()
            publishSnapshot()
        }
    }

    private fun resetCalibrationFlow() {
        flow = CalibrationFlowState()
        countdown = countdown.cancel()
        countdownSeconds = 0
        cancelFeedbackTimer()
        // 显式重取 / 重标后旧 profile 闭环作废（重标确认已删 profile），
        // 不再尝试自动恢复。
        profileAnchorId = null
        profileRestorePhase = ProfileRestorePhase.GAVE_UP
        runner?.calibrationContext = calibrationContext()
    }

    private fun calibrationContext(): StageCalibrationContext =
        StageCalibrationContext(anchorId = flow.anchorId, marks = flow.marks)

    private fun publishSnapshot() {
        // 恢复尝试可能把 flow 替换为已完成的 RESTORED frame；必须在构造
        // UI 快照之前执行（成功 / 失效分支内部会递归 publish，阶段守卫防重入）。
        tryRestoreProfile()
        val snapshot = runner?.snapshot
        val phase = snapshot?.phase ?: StageTrackingPhase.STOPPED
        val terminal = when (phase) {
            StageTrackingPhase.FAILED_PERMISSION -> StageError.NEED_PERMISSION
            StageTrackingPhase.FAILED_UNSUPPORTED -> StageError.NO_TRACKING
            StageTrackingPhase.FAILED_UNAVAILABLE -> StageError.UNAVAILABLE
            else -> null
        }
        if (terminal != null && terminalReported != terminal) {
            terminalReported = terminal
            controller.reportStageError(terminal)
        }
        _ui.value = StageRuntimeUi(
            phase = phase,
            aim = snapshot?.aim,
            frame = flow.frame,
            markCount = flow.marks.size,
            step = flow.step,
            countdownSeconds = countdownSeconds,
            countdownRunning = countdown.isRunning,
            sceneFailed = _ui.value.sceneFailed,
            terminalError = terminal,
        )
    }

    private companion object {
        /** UI 轮询 / 倒计时粒度（与跟踪循环 50 ms 同节律）。 */
        const val POLL_INTERVAL_MS: Long = 50L

        /** 倒计时起始显示秒数（`CalibrationConstants.MARK_COUNTDOWN_MS` = 3000）。 */
        const val COUNTDOWN_START_SECONDS = 3

        /**
         * 启动恢复等待房间快照的窗口：上游 `loadAllAnchors` 超时 3.5 s，
         * 加 0.5 s 合并 / 调度余量；超时后静默回到三点标定。
         */
        const val PROFILE_RESTORE_WINDOW_MS: Long = 4_000L
    }
}
