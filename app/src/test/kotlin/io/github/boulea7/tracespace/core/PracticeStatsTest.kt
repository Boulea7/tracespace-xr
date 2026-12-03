package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PracticeStatsTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun epoch(date: LocalDate, hour: Int = 12, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun record(
        id: String,
        day: LocalDate,
        activeMs: Long,
        hour: Int = 12,
        endedHour: Int = hour + 1,
    ): PracticeRecord = PracticeRecord(
        id = id,
        startedAtEpochMs = epoch(day, hour),
        endedAtEpochMs = epoch(day, endedHour),
        activeMs = activeMs,
    )

    @Test
    fun aggregatesAcrossDaysAndBuildsSevenDayBuckets() {
        val dec3 = LocalDate.of(2026, 12, 3)
        val dec4 = LocalDate.of(2026, 12, 4)
        val records = listOf(
            record("a", dec3, 20 * 60_000L, hour = 23, endedHour = 23), // 跨天开始但归属 12-03
            record("b", dec4, 30 * 60_000L, hour = 0, endedHour = 1),
            record("c", dec4, 10 * 60_000L, hour = 20, endedHour = 21),
        )
        val now = epoch(dec4, 20, 30)

        assertEquals("2026-12-03", PracticeStats.dayKey(records[0].startedAtEpochMs, zone))
        val today = PracticeStats.dayAggregate(records, "2026-12-04", zone)
        assertEquals(40 * 60_000L, today.activeMs)
        assertEquals(2, today.sessions)
        assertEquals(40 * 60_000L, PracticeStats.todayActiveMs(records, now, zone))
        assertEquals(2, PracticeStats.todaySessions(records, now, zone))

        val buckets = PracticeStats.lastDayBuckets(records, now, 7, zone)
        assertEquals(7, buckets.size)
        assertEquals("2026-11-28", buckets.first().dayKey)
        assertEquals("2026-12-04", buckets.last().dayKey)
        assertEquals(20 * 60_000L, buckets[5].activeMs) // 12-03 = offset 1 → index 5
        assertEquals(40 * 60_000L, buckets[6].activeMs)
        // 无记录日补 0。
        assertEquals(0L, buckets[4].activeMs) // 12-02
    }

    @Test
    fun streakCountsConsecutiveDaysIncludingCrossMonth() {
        val records = listOf(
            record("a", LocalDate.of(2026, 12, 30), 20 * 60_000L),
            record("b", LocalDate.of(2026, 12, 31), 20 * 60_000L),
            record("c", LocalDate.of(2027, 1, 1), 20 * 60_000L),
        )
        val now = epoch(LocalDate.of(2027, 1, 1), 20)
        assertEquals(3, PracticeStats.streakDays(records, now, zone))

        // 今天还没练：连续到昨天仍成立。
        val nowNextMorning = epoch(LocalDate.of(2027, 1, 2), 8)
        assertEquals(3, PracticeStats.streakDays(records, nowNextMorning, zone))

        // 断档语义：到 01-03 时今天（01-03）与昨天（01-02）都没有记录，
        // 连续天数归零（即使 01-01 仍有记录）。
        val nowJan3 = epoch(LocalDate.of(2027, 1, 3), 12)
        assertEquals(0, PracticeStats.streakDays(records, nowJan3, zone))

        // 若 01-03 当天又练习，则从今天起算 1 天。
        val withJan3 = records + record("d", LocalDate.of(2027, 1, 3), 20 * 60_000L)
        assertEquals(1, PracticeStats.streakDays(withJan3, nowJan3, zone))
    }

    @Test
    fun streakRespectsMinimumSessionThreshold() {
        val today = LocalDate.of(2026, 12, 4)
        val records = listOf(
            record("tiny", today, 30_000L), // 30 s 误触，不计练习日
            record("real", today.minusDays(1), 5 * 60_000L),
        )
        val now = epoch(today, 20)
        // 今天只有 30 s 会话 → 今天不算活跃；昨天有 5 min → streak=1。
        assertEquals(1, PracticeStats.streakDays(records, now, zone))
        // 降低阈值后今天计入 → 连续 2 天。
        assertEquals(2, PracticeStats.streakDays(records, now, zone, minCountedSessionMs = 1_000L))
    }

    @Test
    fun snapshotTotalsAndLongest() {
        val records = listOf(
            record("a", LocalDate.of(2026, 12, 3), 20 * 60_000L),
            record("b", LocalDate.of(2026, 12, 4), 45 * 60_000L),
            record("c", LocalDate.of(2026, 12, 4), 5 * 60_000L),
        )
        val snap = PracticeStats.snapshot(records, epoch(LocalDate.of(2026, 12, 4), 20), zone)
        assertEquals(3, snap.totalSessions)
        assertEquals(70 * 60_000L, snap.totalActiveMs)
        assertEquals(45 * 60_000L, snap.longestSessionMs)
        assertEquals(50 * 60_000L, snap.todayActiveMs)
        assertEquals(2, snap.todaySessions)
        assertEquals(2, snap.streakDays)
        assertEquals(7, snap.last7Days.size)
    }

    @Test
    fun emptyRecordsGiveZeroSnapshot() {
        val snap = PracticeStats.snapshot(emptyList(), epoch(LocalDate.of(2026, 12, 4)), zone)
        assertEquals(0L, snap.todayActiveMs)
        assertEquals(0, snap.streakDays)
        assertEquals(0L, snap.totalActiveMs)
        assertEquals(7, snap.last7Days.size)
        assertTrue(snap.last7Days.all { it.activeMs == 0L && it.sessions == 0 })
    }
}
