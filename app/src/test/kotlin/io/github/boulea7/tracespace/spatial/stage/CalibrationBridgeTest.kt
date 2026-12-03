package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.MarkInput
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [CalibrationBridge] 纯桥接测试（docs/RUNTIME_WIRING.md §6 桥接状态流）：
 * 三步推进的结果分类与意图序列、五类拒绝只发 feedback 不回退步骤 / 保留
 * marks、完成载荷、已完成忽略、平面失效事件 → 错误原因映射。
 */
class CalibrationBridgeTest {

    private val now = 1_000_000L

    // 合法直角三点：左上 (0,0,0) → 右上 (0.21,0,0) → 左下 (0,0.297,0)。
    private val m0 = Vec3(0f, 0f, 0f)
    private val m1 = Vec3(0.21f, 0f, 0f)
    private val m2 = Vec3(0f, 0.297f, 0f)

    private fun mark(
        point: Vec3,
        anchorId: String? = "anchor-1",
        observedAt: Long? = now,
        nowMs: Long = now,
        hasSurfaceHit: Boolean = true,
    ) = MarkInput(
        point = point,
        anchorId = anchorId,
        observedPoseAtMs = observedAt,
        nowMs = nowMs,
        hasSurfaceHit = hasSurfaceHit,
    )

    @Test
    fun threeAcceptedMarksAdvanceStepsAndCompleteFrame() {
        var flow = CalibrationFlowState()

        val first = CalibrationBridge.mark(flow, mark(m0))
        assertTrue(first is StageMarkOutcome.Advanced)
        assertEquals(CalibrationStep.AIM_TR, (first as StageMarkOutcome.Advanced).step)
        assertEquals(1, first.flow.marks.size)
        assertEquals(
            listOf(TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TR)),
            CalibrationBridge.intentsFor(first),
        )
        flow = first.flow

        val second = CalibrationBridge.mark(flow, mark(m1))
        assertTrue(second is StageMarkOutcome.Advanced)
        assertEquals(CalibrationStep.AIM_BL, (second as StageMarkOutcome.Advanced).step)
        assertEquals(2, second.flow.marks.size)
        assertEquals(
            listOf(TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_BL)),
            CalibrationBridge.intentsFor(second),
        )
        flow = second.flow

        val third = CalibrationBridge.mark(flow, mark(m2))
        assertTrue(third is StageMarkOutcome.Completed)
        val completed = third as StageMarkOutcome.Completed
        assertEquals(3, completed.flow.marks.size)
        assertEquals(CalibrationStep.DONE, completed.flow.step)
        assertTrue(completed.flow.completed)
        assertEquals(0.21f, completed.frame.widthM, 1e-6f)
        assertEquals(0.297f, completed.frame.heightM, 1e-6f)
        assertEquals(
            listOf(
                TraceIntent.CalibrationStepAdvanced(CalibrationStep.DONE),
                TraceIntent.CalibrationSucceeded,
            ),
            CalibrationBridge.intentsFor(third),
        )
    }

    @Test
    fun noSurfaceRejectionKeepsEmptyFlowAndEmitsFeedbackOnly() {
        val outcome = CalibrationBridge.mark(
            CalibrationFlowState(),
            mark(point = Vec3.ZERO, anchorId = null, hasSurfaceHit = false),
        )
        assertTrue(outcome is StageMarkOutcome.Rejected)
        assertEquals(CalibrationError.NO_SURFACE, (outcome as StageMarkOutcome.Rejected).error)
        assertEquals(0, outcome.flow.marks.size)
        assertEquals(CalibrationStep.AIM_TL, outcome.flow.step)
        assertEquals(
            listOf(TraceIntent.CalibrationFeedback(CalibrationError.NO_SURFACE)),
            CalibrationBridge.intentsFor(outcome),
        )
    }

    @Test
    fun stalePoseAfterFirstMarkRejectsWithoutRollingBackStep() {
        val first = CalibrationBridge.mark(CalibrationFlowState(), mark(m0))
        val flowAfterFirst = (first as StageMarkOutcome.Advanced).flow

        val rejected = CalibrationBridge.mark(
            flowAfterFirst,
            mark(m1, observedAt = now - 1_000L, nowMs = now),
        )
        assertTrue(rejected is StageMarkOutcome.Rejected)
        assertEquals(CalibrationError.POSE_STALE, (rejected as StageMarkOutcome.Rejected).error)
        // 已取的第一点保留，步骤仍停在 AIM_TR（可重试当前角点）。
        assertEquals(1, rejected.flow.marks.size)
        assertEquals(CalibrationStep.AIM_TR, rejected.flow.step)
        assertEquals(
            listOf(TraceIntent.CalibrationFeedback(CalibrationError.POSE_STALE)),
            CalibrationBridge.intentsFor(rejected),
        )
    }

    @Test
    fun crossPlaneRejectionKeepsFirstAnchorAndMark() {
        val first = CalibrationBridge.mark(CalibrationFlowState(), mark(m0, anchorId = "a1"))
        val flow = (first as StageMarkOutcome.Advanced).flow

        val rejected = CalibrationBridge.mark(flow, mark(m1, anchorId = "a2"))
        assertTrue(rejected is StageMarkOutcome.Rejected)
        assertEquals(CalibrationError.CROSS_PLANE, (rejected as StageMarkOutcome.Rejected).error)
        assertEquals("a1", rejected.flow.anchorId)
        assertEquals(1, rejected.flow.marks.size)
    }

    @Test
    fun marksOutsideEdgeRangeRejectWithEdgeError() {
        val first = CalibrationBridge.mark(CalibrationFlowState(), mark(m0))
        val flow = (first as StageMarkOutcome.Advanced).flow
        // 4 m 跨度超出 3 m 上限。
        val far = Vec3(4f, 0f, 0f)
        val rejected = CalibrationBridge.mark(flow, mark(far))
        assertTrue(rejected is StageMarkOutcome.Rejected)
        assertEquals(CalibrationError.EDGE_RANGE, (rejected as StageMarkOutcome.Rejected).error)
    }

    @Test
    fun furtherMarksAfterCompletionAreIgnored() {
        var flow = CalibrationFlowState()
        flow = (CalibrationBridge.mark(flow, mark(m0)) as StageMarkOutcome.Advanced).flow
        flow = (CalibrationBridge.mark(flow, mark(m1)) as StageMarkOutcome.Advanced).flow
        flow = (CalibrationBridge.mark(flow, mark(m2)) as StageMarkOutcome.Completed).flow

        val extra = CalibrationBridge.mark(flow, mark(Vec3(0.01f, 0.01f, 0f)))
        assertTrue(extra is StageMarkOutcome.Ignored)
        assertEquals(emptyList<TraceIntent>(), CalibrationBridge.intentsFor(extra))
    }

    @Test
    fun invalidationEventsMapToCalibrationErrorsExceptPendingAimLost() {
        assertEquals(
            CalibrationError.ANCHOR_REMOVED,
            CalibrationBridge.invalidationReason(StageTrackingEvent.AnchorRemoved("a")),
        )
        assertEquals(
            CalibrationError.ANCHOR_MOVED,
            CalibrationBridge.invalidationReason(StageTrackingEvent.AnchorMoved("a")),
        )
        assertEquals(
            CalibrationError.POINTS_NOT_COVERED,
            CalibrationBridge.invalidationReason(StageTrackingEvent.MarksNotCovered("a")),
        )
        assertNull(CalibrationBridge.invalidationReason(StageTrackingEvent.PendingAimLost("a")))
    }
}
