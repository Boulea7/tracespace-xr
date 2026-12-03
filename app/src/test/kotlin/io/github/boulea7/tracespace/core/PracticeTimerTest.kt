package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PracticeTimerTest {

    @Test
    fun pauseExcludesWallClockAndAccumulatesSegments() {
        val session = PracticeSession(id = "s1", referenceId = "leaf-ginkgo", calibrationCompleted = true)
        assertEquals(PracticeTimerState.IDLE, session.state)

        session.start(0L)
        assertEquals(PracticeTimerState.RUNNING, session.state)
        assertEquals(0L, session.activeDurationMs(0L))

        session.pause(10_000L) // 第一段 10 s
        assertEquals(PracticeTimerState.PAUSED, session.state)
        // 暂停期间墙钟走到 60 s，活跃时长仍为 10 s。
        assertEquals(10_000L, session.activeDurationMs(60_000L))

        session.resume(60_000L)
        session.pause(70_000L) // 第二段 10 s
        assertEquals(20_000L, session.activeDurationMs(120_000L))

        session.resume(120_000L)
        val record = session.finish(130_000L)!! // 第三段 10 s

        assertEquals(PracticeTimerState.FINISHED, session.state)
        assertEquals(30_000L, record.activeMs)
        assertEquals(2, record.pausedSegments)
        assertEquals(0L, record.startedAtEpochMs)
        assertEquals(130_000L, record.endedAtEpochMs)
        assertEquals("leaf-ginkgo", record.referenceId)
        assertEquals(true, record.calibrationCompleted)
        assertEquals("s1", record.id)
    }

    @Test
    fun illegalTransitionsAreNoOpAndFinishGuarded() {
        val session = PracticeSession("s2")
        session.pause(1L) // IDLE 暂停无效
        assertEquals(PracticeTimerState.IDLE, session.state)
        assertNull(session.finish(2L)) // 未开始不能结束

        session.start(10L)
        session.resume(20L) // RUNNING 时 resume 无效
        assertEquals(PracticeTimerState.RUNNING, session.state)
        session.pause(30L)
        session.pause(40L) // PAUSED 时再 pause 无效（不重复计数）
        val record = session.finish(50L)!!
        assertEquals(20L, record.activeMs) // 10→30 的运行段共 20 ms
        assertEquals(1, record.pausedSegments)
        assertNull(session.finish(60L)) // 已结束
    }

    @Test
    fun runningSessionCrossingMidnightCountsFullActiveDuration() {
        val zone = ZoneId.of("UTC")
        val start = LocalDate.of(2026, 12, 3).atTime(23, 50).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 12, 4).atTime(0, 10).atZone(zone).toInstant().toEpochMilli()
        val session = PracticeSession("cross-day")
        session.start(start)
        val record = session.finish(end)!!
        assertEquals(20L * 60_000L, record.activeMs)
        // 开始时刻属于 12-03 学习日。
        assertEquals("2026-12-03", PracticeStats.dayKey(record.startedAtEpochMs, zone))
        assertEquals("2026-12-04", PracticeStats.dayKey(record.endedAtEpochMs, zone))
    }

    @Test
    fun finishWhilePausedUsesAccumulatedOnly() {
        val session = PracticeSession("paused-end")
        session.start(0L)
        session.pause(5_000L)
        val record = session.finish(999_999L)!! // 暂停很久后结束
        assertEquals(5_000L, record.activeMs)
        assertEquals(1, record.pausedSegments)
        assertNotNull(record)
    }
}
