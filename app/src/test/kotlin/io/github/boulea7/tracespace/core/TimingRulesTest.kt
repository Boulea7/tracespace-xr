package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimingRulesTest {

    @Test
    fun countdownLifecycleAndBoundaries() {
        val cd = Countdown.markCountdown()
        assertEquals(3_000L, cd.durationMs)
        assertFalse(cd.isRunning)
        assertEquals(3_000L, cd.remainingMs(0L))

        val running = cd.start(1_000L)
        assertTrue(running.isRunning)
        assertEquals(3_000L, running.remainingMs(1_000L))
        assertEquals(1L, running.remainingMs(3_999L))
        assertEquals(0L, running.remainingMs(4_000L))
        assertTrue(running.isFinished(4_000L)) // deadline 当刻即完成
        assertTrue(running.isFinished(9_999L))
        assertEquals(0L, running.remainingMs(9_999L))
        assertEquals(1f, running.progress(4_000L), 1e-6f)
        assertEquals(0.5f, running.progress(2_500L), 1e-6f)

        val cancelled = running.cancel()
        assertFalse(cancelled.isRunning)
        assertEquals(3_000L, cancelled.remainingMs(5_000L))
        assertFalse(cancelled.isFinished(5_000L))
    }

    @Test
    fun twoStepConfirmArmsConfirmsAndTimesOut() {
        val gate = TwoStepConfirm(windowMs = 3_000L)
        assertEquals(ConfirmClickResult.ARMED, gate.click(0L))
        assertTrue(gate.isArmedAt(1_000L))
        assertEquals(2_000L, gate.remainingWindowMs(1_000L))
        // 窗口边界（含 3000 ms）内第二次点击确认。
        assertEquals(ConfirmClickResult.CONFIRMED, gate.click(3_000L))
        assertFalse(gate.isArmed)

        // 超时后点击：重新 arm，不执行。
        assertEquals(ConfirmClickResult.ARMED, gate.click(10_000L))
        assertEquals(ConfirmClickResult.REARMED_AFTER_TIMEOUT, gate.click(13_001L))
        assertTrue(gate.isArmedAt(13_001L))
        // 新窗口内确认。
        assertEquals(ConfirmClickResult.CONFIRMED, gate.click(15_000L))
        assertFalse(gate.isArmed)

        // disarm 后点击视为第一次。
        assertEquals(ConfirmClickResult.ARMED, gate.click(20_000L))
        gate.disarm()
        assertFalse(gate.isArmedAt(20_001L))
        assertEquals(ConfirmClickResult.ARMED, gate.click(20_002L))
    }

    @Test
    fun recoveryMonitorThresholds() {
        val now = 100_000L
        fun phase(ageMs: Long?, providerRunning: Boolean = true, hasFrame: Boolean = true) =
            RecoveryMonitor.evaluate(
                lastPoseAtMs = ageMs?.let { now - it },
                nowMs = now,
                providerRunning = providerRunning,
                hasFrame = hasFrame,
            )

        assertEquals(RecoveryPhase.HEALTHY, phase(0L))
        assertEquals(RecoveryPhase.HEALTHY, phase(300L))   // 300 ms 仍新鲜
        assertEquals(RecoveryPhase.RECOVERING, phase(301L)) // 刚过期
        assertEquals(RecoveryPhase.RECOVERING, phase(9_999L))
        assertEquals(RecoveryPhase.RECOVERING, phase(10_000L)) // 宽限含 10 s
        assertEquals(RecoveryPhase.POSE_LOST, phase(10_001L))  // 超过 10 s
        assertEquals(RecoveryPhase.POSE_LOST, phase(null))
        assertEquals(RecoveryPhase.POSE_LOST, phase(100L, providerRunning = false))
        // 无 frame（标定未完成）不走恢复语义。
        assertEquals(RecoveryPhase.HEALTHY, phase(5_000L, hasFrame = false))
    }

    @Test
    fun debounceGateFiresOnceAfterDelay() {
        val gate = DebounceGate(delayMs = 120L)
        assertFalse(gate.isPendingAt(0L))
        gate.schedule(0L)
        assertTrue(gate.isPendingAt(100L))
        assertFalse(gate.consumeDue(100L))
        assertTrue(gate.consumeDue(120L))
        // 一次性：再次消费为 false。
        assertFalse(gate.consumeDue(120L))
        gate.schedule(0L)
        gate.cancel()
        assertFalse(gate.consumeDue(999L))
    }

    @Test
    fun systemClockReturnsCurrentTime() {
        val before = System.currentTimeMillis()
        val now = SystemClock.nowMillis()
        val after = System.currentTimeMillis()
        assertTrue(now in before..after)
    }
}
