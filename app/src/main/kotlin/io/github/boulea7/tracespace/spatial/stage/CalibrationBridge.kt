/*
 * TraceSpace Stage 取点桥接（docs/RUNTIME_WIRING.md §2 的纯决策部分）。
 *
 * 把 `CalibrationMachine.mark` 的不可变结果翻译成 Stage runtime 可直接派发的
 * [TraceIntent] 序列与平面失效原因映射；本文件不持有协程 / Android / PICO
 * 类型，可在 JVM 单测中锁定三步推进、五类拒绝只发反馈不回退步骤、完成载荷
 * 与失效原因映射。单次拒绝反馈窗为 3.5 s（glass 评审 interaction #14：
 * 七条 20–30 字中英补救句需要可读时长；参考内核 `TraceTracking.showFeedback`
 * 的 1.8 s `feedbackUntil` 是上游冻结值，本产品口径已加长，推进 / 成功 /
 * 失效仍即时清反馈，超时由 runtime 兜底清除）。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.CalibrationMachine
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.MarkInput
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.TraceIntent

/** 参考内核单次拒绝反馈的展示窗（毫秒）；本产品按补救句可读时长加长到 3.5 s。 */
const val STAGE_FEEDBACK_WINDOW_MS: Long = 3_500L

/** 一次取点经机器裁决后的桥接结果。 */
sealed interface StageMarkOutcome {
    /** 机器返回的最新流程状态（runtime 持有）。 */
    val flow: CalibrationFlowState

    /** 取点被接受且步骤推进（含第三点完成时 step=DONE）。 */
    data class Advanced(
        override val flow: CalibrationFlowState,
        val step: CalibrationStep,
    ) : StageMarkOutcome

    /** 第三点被接受、frame 构建成功。 */
    data class Completed(
        override val flow: CalibrationFlowState,
        val frame: PaperFrame,
    ) : StageMarkOutcome

    /** 取点被拒：marks 与步骤保留，[error] 驱动短时反馈文案。 */
    data class Rejected(
        override val flow: CalibrationFlowState,
        val error: CalibrationError,
    ) : StageMarkOutcome

    /** 已完成 / 重复派发等机器忽略情形。 */
    data class Ignored(override val flow: CalibrationFlowState) : StageMarkOutcome
}

object CalibrationBridge {

    private val machine = CalibrationMachine()

    /**
     * 唯一取点裁决：把 [input] 喂给 [CalibrationMachine]，并按前后状态差异
     * 分类为 [StageMarkOutcome]。校验顺序与错误键完全由核心机锁定，本桥不
     * 重新判定几何。
     */
    fun mark(
        previous: CalibrationFlowState,
        input: MarkInput,
    ): StageMarkOutcome {
        if (previous.completed || previous.frame != null) {
            return StageMarkOutcome.Ignored(previous)
        }
        val next = machine.mark(previous, input)
        return when {
            next.completed && next.frame != null ->
                StageMarkOutcome.Completed(next, next.frame)
            next.step != previous.step ->
                StageMarkOutcome.Advanced(next, next.step)
            next.lastError != null ->
                StageMarkOutcome.Rejected(next, next.lastError)
            else ->
                StageMarkOutcome.Ignored(next)
        }
    }

    /**
     * 把桥接结果翻译成 Controller 意图序列（Controller 仍是唯一状态入口）：
     * - 步骤推进 → `CalibrationStepAdvanced(step)`（reducer 同时清反馈）；
     * - 完成 → 先推进到 DONE 再 `CalibrationSucceeded`；
     * - 拒绝 → 仅 `CalibrationFeedback(error)`，不改步骤；
     * - 忽略 → 空序列。
     */
    fun intentsFor(outcome: StageMarkOutcome): List<TraceIntent> = when (outcome) {
        is StageMarkOutcome.Advanced ->
            listOf(TraceIntent.CalibrationStepAdvanced(outcome.step))
        is StageMarkOutcome.Completed ->
            listOf(
                TraceIntent.CalibrationStepAdvanced(CalibrationStep.DONE),
                TraceIntent.CalibrationSucceeded,
            )
        is StageMarkOutcome.Rejected ->
            listOf(TraceIntent.CalibrationFeedback(outcome.error))
        is StageMarkOutcome.Ignored ->
            emptyList()
    }

    /**
     * 平面失效事件 → 标定失效原因（与 `StagePlaneRoom` 的裁决一一对应）；
     * [StageTrackingEvent.PendingAimLost] 只清待取准星，不丢已取 marks，
     * 返回 null（runtime 不派发失效意图）。
     */
    fun invalidationReason(event: StageTrackingEvent): CalibrationError? = when (event) {
        is StageTrackingEvent.AnchorRemoved -> CalibrationError.ANCHOR_REMOVED
        is StageTrackingEvent.AnchorMoved -> CalibrationError.ANCHOR_MOVED
        is StageTrackingEvent.MarksNotCovered -> CalibrationError.POINTS_NOT_COVERED
        is StageTrackingEvent.PendingAimLost -> null
    }
}
