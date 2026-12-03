package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 三点标定状态机关键路径与五类错误边界（SPEC §5.4）。
 */
class CalibrationMachineTest {

    private val machine = CalibrationMachine()
    private val now = 1_000_000L
    private val freshPoseAt = now - 100L // 100 ms 前的头姿样本

    private fun input(
        point: Vec3,
        anchorId: String? = "paper",
        observedAt: Long? = freshPoseAt,
        nowMs: Long = now,
        hasHit: Boolean = true,
    ) = MarkInput(point = point, anchorId = anchorId, observedPoseAtMs = observedAt, nowMs = nowMs, hasSurfaceHit = hasHit)

    /** 标准 10 cm 纸面：m0 左上原点，m1 右上 +X 0.1，m2 左下 −Y 0.1。 */
    private fun completeFlow(): CalibrationFlowState {
        var s = machine.mark(CalibrationFlowState(), input(Vec3.ZERO))
        assertEquals(CalibrationStep.AIM_TR, s.step)
        s = machine.mark(s, input(Vec3(0.1f, 0f, 0f)))
        assertEquals(CalibrationStep.AIM_BL, s.step)
        s = machine.mark(s, input(Vec3(0f, -0.1f, 0f)))
        return s
    }

    @Test
    fun happyPathCompletesFrameWithFrozenFormula() {
        val s = completeFlow()
        assertTrue(s.completed)
        assertEquals(CalibrationStep.DONE, s.step)
        assertEquals(3, s.marks.size)
        assertNull(s.lastError)
        val frame = s.frame!!
        assertEquals(0.1f, frame.widthM, 1e-6f)
        assertEquals(0.1f, frame.heightM, 1e-6f)
        assertVector(Vec3(0.05f, -0.05f, 0f), frame.center)
        assertVector(Vec3.X, frame.right)
        assertVector(Vec3.Y, frame.up)
        assertVector(Vec3.Z, frame.normal)
    }

    private fun assertVector(expected: Vec3, actual: Vec3) {
        assertEquals(expected.x, actual.x, 1e-5f)
        assertEquals(expected.y, actual.y, 1e-5f)
        assertEquals(expected.z, actual.z, 1e-5f)
    }

    @Test
    fun firstMarkRejectsInvalidSurfaceAndBadPose() {
        val initial = CalibrationFlowState()
        assertEquals(CalibrationError.NO_SURFACE, machine.mark(initial, input(Vec3.ZERO, hasHit = false)).lastError)
        assertEquals(CalibrationError.NO_SURFACE, machine.mark(initial, input(Vec3.ZERO, anchorId = "  ")).lastError)
        assertEquals(CalibrationError.NO_SURFACE, machine.mark(initial, input(Vec3(Float.NaN, 0f, 0f))).lastError)
        assertEquals(CalibrationError.POSE_STALE, machine.mark(initial, input(Vec3.ZERO, observedAt = now - 301)).lastError)
        assertEquals(CalibrationError.POSE_STALE, machine.mark(initial, input(Vec3.ZERO, observedAt = null)).lastError)
        // 拒绝后没有任何 marks。
        val rejected = machine.mark(initial, input(Vec3.ZERO, observedAt = now - 400))
        assertEquals(0, rejected.marks.size)
        assertEquals(CalibrationStep.AIM_TL, rejected.step)
    }

    @Test
    fun crossPlaneRejectionKeepsFirstCorner() {
        val first = machine.mark(CalibrationFlowState(), input(Vec3.ZERO, anchorId = "paper"))
        val otherPlane = machine.mark(first, input(Vec3(0.1f, 0f, 0f), anchorId = "wall"))
        assertEquals(CalibrationError.CROSS_PLANE, otherPlane.lastError)
        assertEquals(listOf(Vec3.ZERO), otherPlane.marks)
        assertEquals(CalibrationStep.AIM_TR, otherPlane.step)
        // 回到同一平面后可继续。
        val accepted = machine.mark(otherPlane, input(Vec3(0.1f, 0f, 0f), anchorId = "paper"))
        assertNull(accepted.lastError)
        assertEquals(2, accepted.marks.size)
    }

    @Test
    fun edgeRangeRejectionBoundariesDoNotDiscardEarlierCorners() {
        val first = machine.mark(CalibrationFlowState(), input(Vec3.ZERO))
        for (bad in listOf(0f, 0.019f, 3.001f)) {
            val rejected = machine.mark(first, input(Vec3(bad, 0f, 0f)))
            assertEquals(CalibrationError.EDGE_RANGE, rejected.lastError)
            assertEquals(first.marks, rejected.marks)
        }
        val two = machine.mark(first, input(Vec3(3f, 0f, 0f)))
        assertNull(two.lastError)
        // 第三点（左下）高度越界：(0, -3.001) 跨度 3.001 m 先触发边限。
        val badHeight = machine.mark(two, input(Vec3(0f, -3.001f, 0f)))
        assertEquals(CalibrationError.EDGE_RANGE, badHeight.lastError)
        assertEquals(2, badHeight.marks.size)
        // 边界 3 m 合法完成（m0=原点、m1=(3,0)、m2=(0,-3)）。
        val done = machine.mark(two, input(Vec3(0f, -3f, 0f)))
        assertTrue(done.completed)
        assertEquals(3f, done.frame!!.widthM, 1e-6f)
        assertEquals(3f, done.frame.heightM, 1e-6f)
    }

    @Test
    fun skewRejectionForNonRightAngleThirdCorner() {
        val two = machine.mark(
            machine.mark(CalibrationFlowState(), input(Vec3.ZERO)),
            input(Vec3(0.1f, 0f, 0f)),
        )
        // skew=0.05，span≈0.1118，42% 限≈0.047 → 拒绝。
        val skewed = machine.mark(two, input(Vec3(0.05f, -0.1f, 0f)))
        assertEquals(CalibrationError.SKEW_NOT_RIGHT, skewed.lastError)
        assertEquals(2, skewed.marks.size)
        // 允许的瞄准误差（与内核倾斜用例同量级）。
        val ok = machine.mark(two, input(Vec3(0.04f, -0.1f, 0f)))
        assertNull(ok.lastError)
        assertTrue(ok.completed)
    }

    @Test
    fun heightRangeReachableAfterSkewPass() {
        val two = machine.mark(
            machine.mark(CalibrationFlowState(), input(Vec3.ZERO)),
            input(Vec3(0.1f, 0f, 0f)),
        )
        // 构造 skew=8 mm、height=19 mm：跨度 20.6 mm 过边限，偏斜比 0.388 < 0.42，
        // 但高度 19 mm < 2 cm → HEIGHT_RANGE。
        val rejected = machine.mark(two, input(Vec3(0.008f, -0.019f, 0f)))
        assertEquals(CalibrationError.HEIGHT_RANGE, rejected.lastError)
        assertEquals(2, rejected.marks.size)
    }

    @Test
    fun retakeClearsAllMarksBackToFirstStep() {
        val mid = machine.mark(
            machine.mark(CalibrationFlowState(), input(Vec3.ZERO)),
            input(Vec3(0.1f, 0f, 0f)),
        )
        val reset = machine.retake(mid)
        assertEquals(0, reset.marks.size)
        assertNull(reset.frame)
        assertEquals(CalibrationStep.AIM_TL, reset.step)
        assertNull(reset.lastError)
        assertFalse(reset.completed)
    }

    @Test
    fun invalidateMidCalibrationClearsMarksWithReason() {
        val invalid = machine.invalidateMidCalibration(CalibrationError.ANCHOR_MOVED)
        assertEquals(0, invalid.marks.size)
        assertEquals(CalibrationStep.AIM_TL, invalid.step)
        assertEquals(CalibrationError.ANCHOR_MOVED, invalid.lastError)
    }

    @Test
    fun marksAfterCompletionAreIgnored() {
        val done = completeFlow()
        val again = machine.mark(done, input(Vec3(5f, 5f, 5f)))
        assertEquals(done, again)
    }

    @Test
    fun poseFreshnessIsEnforcedAtEveryMark() {
        // 即使几何合法，过期姿态的第三点也被拒且不推进。
        var s = machine.mark(CalibrationFlowState(), input(Vec3.ZERO, observedAt = freshPoseAt))
        s = machine.mark(s, input(Vec3(0.1f, 0f, 0f), observedAt = freshPoseAt))
        val stale = machine.mark(s, input(Vec3(0f, -0.1f, 0f), observedAt = now - 301))
        assertEquals(CalibrationError.POSE_STALE, stale.lastError)
        assertEquals(2, stale.marks.size)
        assertNull(s.frame)
    }
}
