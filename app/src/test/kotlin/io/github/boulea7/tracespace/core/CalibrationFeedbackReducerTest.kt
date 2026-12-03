package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `CalibrationFeedback` 短时反馈通路的 reducer 锁定：反馈只写
 * `calibFeedback` / 自增 seq，不改标定状态与步骤；步骤推进 / 成功 /
 * 失效 / 重标 / 退出都会清反馈。
 */
class CalibrationFeedbackReducerTest {

    private val reducer = TraceSessionReducer

    @Test
    fun feedbackDoesNotChangeCalibrationStepOrStatus() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.CalibrationStarted)
        assertEquals(CalibrationStatus.CALIBRATING, state.calibrationStatus)
        assertEquals(CalibrationStep.AIM_TL, state.calibrationStep)

        state = reducer.reduce(state, TraceIntent.CalibrationFeedback(CalibrationError.NO_SURFACE))
        assertEquals(CalibrationError.NO_SURFACE, state.calibFeedback)
        assertEquals(1L, state.calibFeedbackSeq)
        assertEquals(CalibrationStatus.CALIBRATING, state.calibrationStatus)
        assertEquals(CalibrationStep.AIM_TL, state.calibrationStep)
        assertEquals(TraceStatusKey.CALIB_AIM_TL, state.statusKey)

        // 同一错误连续出现：seq 自增，HUD 可据此重新触发反馈区。
        state = reducer.reduce(state, TraceIntent.CalibrationFeedback(CalibrationError.NO_SURFACE))
        assertEquals(2L, state.calibFeedbackSeq)

        // 反馈窗结束清除。
        state = reducer.reduce(state, TraceIntent.CalibrationFeedback(null))
        assertNull(state.calibFeedback)
        assertEquals(3L, state.calibFeedbackSeq)
    }

    @Test
    fun stepAdvancedClearsPendingFeedback() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.CalibrationStarted)
        state = reducer.reduce(state, TraceIntent.CalibrationFeedback(CalibrationError.POSE_STALE))
        assertEquals(CalibrationError.POSE_STALE, state.calibFeedback)

        state = reducer.reduce(state, TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TR))
        assertNull(state.calibFeedback)
        assertEquals(CalibrationStep.AIM_TR, state.calibrationStep)
    }

    @Test
    fun terminalAndResetIntentsClearFeedback() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.CalibrationStarted)
        state = reducer.reduce(state, TraceIntent.CalibrationFeedback(CalibrationError.EDGE_RANGE))

        val invalid = reducer.reduce(state, TraceIntent.CalibrationInvalid(CalibrationError.ANCHOR_MOVED))
        assertNull(invalid.calibFeedback)
        assertEquals(CalibrationStatus.INVALID, invalid.calibrationStatus)

        val recalibrated = reducer.reduce(invalid, TraceIntent.RecalibrateConfirmed)
        assertNull(recalibrated.calibFeedback)
        assertEquals(CalibrationStatus.CALIBRATING, recalibrated.calibrationStatus)

        val withFeedback = reducer.reduce(recalibrated, TraceIntent.CalibrationFeedback(CalibrationError.DUPLICATE_POINT))
        val exited = reducer.reduce(withFeedback, TraceIntent.ExitStage)
        assertNull(exited.calibFeedback)
        assertEquals(CalibrationStatus.NO_REFERENCE, exited.calibrationStatus)
    }
}
