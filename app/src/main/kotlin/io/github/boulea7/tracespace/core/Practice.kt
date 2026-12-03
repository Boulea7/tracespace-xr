package io.github.boulea7.tracespace.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 临摹练习计时与统计（纯 Kotlin 领域核心）。
 *
 * 产品场景是单次 20–40 分钟的桌面/墙面临摹（SPEC §2），应用离线记录每次
 * 练习会话的**活跃时长**（暂停段不计），按本地日历日聚合今日时长、近 7 天
 * 柱状与连续练习天数。数据经 [TraceStore] 的 `practice.json` 持久化，
 * 损坏恢复与其它三个 JSON 同一套原子写 / .bak / 隔离语义。
 *
 * 这是无 UI 入口的领域能力：Controller / 后续统计界面可直接消费
 * [PracticeStats.snapshot]，本步骤不新增任何界面入口。
 */

/** 一次已结束的练习会话记录（持久化模型）。 */
data class PracticeRecord(
    val id: String,
    /** 会话开始 epoch ms（日聚合与跨天判定以开始时刻所属本地日为准）。 */
    val startedAtEpochMs: Long,
    /** 会话结束 epoch ms。 */
    val endedAtEpochMs: Long,
    /** 活跃毫秒数（扣除暂停段）。 */
    val activeMs: Long,
    val referenceId: String? = null,
    /** 本次会话是否完成过三点标定。 */
    val calibrationCompleted: Boolean = false,
    /** 暂停次数（用于边界与统计口径核对）。 */
    val pausedSegments: Int = 0,
    val schemaVersion: Int = CalibrationConstants.SCHEMA_VERSION,
)

enum class PracticeTimerState { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * 暂停感知的练习计时器状态机。
 *
 * 时长只累计 RUNNING 段：`activeMs(now) = 已闭合段累计 + 当前运行段流逝`。
 * 因此跨午夜的会话时长不受日期切换影响；暂停期间墙钟流逝不计入。
 * 非法迁移（如未开始就暂停）为 no-op，保证 UI 重复事件不崩溃。
 */
class PracticeSession(
    val id: String,
    val referenceId: String? = null,
    val calibrationCompleted: Boolean = false,
) {
    var state: PracticeTimerState = PracticeTimerState.IDLE
        private set

    private var segmentStartedAtMs: Long? = null
    private var accumulatedActiveMs: Long = 0L
    private var pauseCount: Int = 0
    private var startedAtEpochMs: Long? = null
    private var endedAtEpochMs: Long? = null

    fun start(nowMs: Long): PracticeSession {
        if (state != PracticeTimerState.IDLE) return this
        state = PracticeTimerState.RUNNING
        startedAtEpochMs = nowMs
        segmentStartedAtMs = nowMs
        return this
    }

    fun pause(nowMs: Long): PracticeSession {
        if (state != PracticeTimerState.RUNNING) return this
        val start = segmentStartedAtMs ?: return this
        accumulatedActiveMs += (nowMs - start).coerceAtLeast(0L)
        segmentStartedAtMs = null
        pauseCount += 1
        state = PracticeTimerState.PAUSED
        return this
    }

    fun resume(nowMs: Long): PracticeSession {
        if (state != PracticeTimerState.PAUSED) return this
        segmentStartedAtMs = nowMs
        state = PracticeTimerState.RUNNING
        return this
    }

    /** 当前活跃时长（含进行中的段）；FINISHED 后为最终值。 */
    fun activeDurationMs(nowMs: Long): Long {
        val current = segmentStartedAtMs
        val runningSegment = if (state == PracticeTimerState.RUNNING && current != null) {
            (nowMs - current).coerceAtLeast(0L)
        } else {
            0L
        }
        return accumulatedActiveMs + runningSegment
    }

    /**
     * 结束会话并产出记录；从未 start 或已 finish 返回 null。
     * 若结束时仍在 RUNNING，闭合当前段；PAUSED 状态直接以已累计时长结束。
     */
    fun finish(nowMs: Long): PracticeRecord? {
        val start = startedAtEpochMs ?: return null
        if (state == PracticeTimerState.FINISHED) return null
        if (state == PracticeTimerState.RUNNING) {
            val segStart = segmentStartedAtMs
            if (segStart != null) {
                accumulatedActiveMs += (nowMs - segStart).coerceAtLeast(0L)
            }
            segmentStartedAtMs = null
        }
        state = PracticeTimerState.FINISHED
        endedAtEpochMs = nowMs
        return PracticeRecord(
            id = id,
            startedAtEpochMs = start,
            endedAtEpochMs = nowMs.coerceAtLeast(start),
            activeMs = accumulatedActiveMs,
            referenceId = referenceId,
            calibrationCompleted = calibrationCompleted,
            pausedSegments = pauseCount,
        )
    }
}

/** 本地日历日工具（默认系统时区；测试可注入固定 [ZoneId]）。 */
class PracticeCalendar(val zone: ZoneId = ZoneId.systemDefault()) {
    fun day(epochMs: Long): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

    fun dayKey(epochMs: Long): String = day(epochMs).toString()

    fun dayStartEpochMs(day: LocalDate): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    companion object {
        /** 计入「练习日」的最短活跃时长：少于 1 分钟的误触会话不参与连续天数。 */
        const val MIN_COUNTED_SESSION_MS: Long = 60_000L
    }
}

/** 某一天的练习聚合（柱状图 / 日历）。 */
data class DayPractice(
    val dayKey: String,
    val activeMs: Long,
    val sessions: Int,
)

/** 统计看板快照（未来统计界面 / W2 状态卡共用）。 */
data class PracticeStatsSnapshot(
    val todayActiveMs: Long,
    val todaySessions: Int,
    val streakDays: Int,
    val totalSessions: Int,
    val totalActiveMs: Long,
    val longestSessionMs: Long,
    val last7Days: List<DayPractice>,
)

/** 练习统计口径（纯函数；时间与日历显式注入）。 */
object PracticeStats {

    fun dayKey(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        PracticeCalendar(zone).dayKey(epochMs)

    /** 某日（ISO yyyy-MM-dd，按 [zone] 日历）的活跃毫秒合计与会话数。 */
    fun dayAggregate(
        records: List<PracticeRecord>,
        dayKey: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DayPractice {
        val calendar = PracticeCalendar(zone)
        val dayRecords = records.filter { calendar.dayKey(it.startedAtEpochMs) == dayKey }
        return DayPractice(
            dayKey = dayKey,
            activeMs = dayRecords.sumOf { it.activeMs },
            sessions = dayRecords.size,
        )
    }

    fun todayActiveMs(records: List<PracticeRecord>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        dayAggregate(records, dayKey(nowMs, zone), zone).activeMs

    fun todaySessions(records: List<PracticeRecord>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        dayAggregate(records, dayKey(nowMs, zone), zone).sessions

    fun totalActiveMs(records: List<PracticeRecord>): Long = records.sumOf { it.activeMs }

    fun totalSessions(records: List<PracticeRecord>): Int = records.size

    fun longestSessionMs(records: List<PracticeRecord>): Long =
        records.maxOfOrNull { it.activeMs } ?: 0L

    /**
     * 连续练习天数：活跃日集合（会话活跃时长 ≥ [minCountedSessionMs]）中，
     * 今天有记录则从今天起算，否则从昨天起算（今天还没练不打断既有连续），
     * 逐日向前计数，遇到断档即止。跨天 / 跨月 / 跨年由 [LocalDate] 自然处理。
     */
    fun streakDays(
        records: List<PracticeRecord>,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        minCountedSessionMs: Long = PracticeCalendar.MIN_COUNTED_SESSION_MS,
    ): Int {
        val calendar = PracticeCalendar(zone)
        val activeDays = records
            .filter { it.activeMs >= minCountedSessionMs }
            .map { calendar.day(it.startedAtEpochMs) }
            .toSet()
        val today = calendar.day(nowMs)
        var cursor = if (today in activeDays) today else today.minusDays(1)
        var streak = 0
        while (cursor in activeDays) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** 最近 [days] 个日历日（含今天）的聚合，无记录日补 0，按日期升序。 */
    fun lastDayBuckets(
        records: List<PracticeRecord>,
        nowMs: Long,
        days: Int = 7,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DayPractice> {
        val calendar = PracticeCalendar(zone)
        val today = calendar.day(nowMs)
        val aggregates = records.groupBy { calendar.dayKey(it.startedAtEpochMs) }
        return (days - 1 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val key = day.toString()
            val dayRecords = aggregates[key].orEmpty()
            DayPractice(
                dayKey = key,
                activeMs = dayRecords.sumOf { it.activeMs },
                sessions = dayRecords.size,
            )
        }
    }

    /** 一次性计算看板快照。 */
    fun snapshot(
        records: List<PracticeRecord>,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PracticeStatsSnapshot {
        val todayKey = dayKey(nowMs, zone)
        val today = dayAggregate(records, todayKey, zone)
        return PracticeStatsSnapshot(
            todayActiveMs = today.activeMs,
            todaySessions = today.sessions,
            streakDays = streakDays(records, nowMs, zone),
            totalSessions = records.size,
            totalActiveMs = totalActiveMs(records),
            longestSessionMs = longestSessionMs(records),
            last7Days = lastDayBuckets(records, nowMs, 7, zone),
        )
    }
}
