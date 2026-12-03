package io.github.boulea7.tracespace.core

/**
 * 计时 / 节律 / 时序规则引擎（纯 Kotlin）。
 *
 * 所有时间都经 [Clock] 或显式 `nowMs` 参数注入，核心不直接读系统时钟，
 * 因此跨天、倒计时边界、暂停恢复与 10 s 宽限都可在 JVM 测试中确定性验证。
 */

/** 可注入时钟；生产用 [SystemClock]，测试用自定义假时钟或直接传 nowMs。 */
interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/**
 * 固定时长倒计时（3 s 取点倒计时 / 3 s 重标确认的底层）。
 *
 * 不可变值对象：[start] / [cancel] 返回新实例；[remainingMs] / [isFinished]
 * 为纯查询。UI 的 50 ms 跟踪循环每帧用当前时间查询即可，无需协程。
 */
data class Countdown(
    val durationMs: Long,
    val startedAtMs: Long? = null,
) {
    val isRunning: Boolean get() = startedAtMs != null

    fun start(nowMs: Long): Countdown = copy(startedAtMs = nowMs)

    fun cancel(): Countdown = copy(startedAtMs = null)

    /** 剩余毫秒；未启动时返回完整时长；到期后钳为 0。 */
    fun remainingMs(nowMs: Long): Long {
        val started = startedAtMs ?: return durationMs
        return (started + durationMs - nowMs).coerceAtLeast(0L)
    }

    /** 是否已到点（到达 deadline 当刻即 true）。 */
    fun isFinished(nowMs: Long): Boolean {
        val started = startedAtMs ?: return false
        return nowMs >= started + durationMs
    }

    /** 进度 0..1（已流逝比例），未启动为 0。 */
    fun progress(nowMs: Long): Float {
        val started = startedAtMs ?: return 0f
        if (durationMs <= 0L) return 1f
        val elapsed = (nowMs - started).coerceIn(0L, durationMs)
        return elapsed.toFloat() / durationMs.toFloat()
    }

    companion object {
        /** SPEC §5.4：裸手捏合后的 3 秒取点倒计时。 */
        fun markCountdown(): Countdown = Countdown(CalibrationConstants.MARK_COUNTDOWN_MS)

        /** SPEC §5.5：重新标定按钮的 3 秒二次确认窗口。 */
        fun recalibrateConfirm(): Countdown = Countdown(CalibrationConstants.RECALIBRATE_CONFIRM_MS)
    }
}

/** 二次确认门的点击结果。 */
enum class ConfirmClickResult {
    /** 第一次点击：已进入待确认（arm），按钮显示「再点一次确认」。 */
    ARMED,
    /** 窗口内第二次点击：确认成立，调用方执行破坏性动作。 */
    CONFIRMED,
    /** 上一次 arm 已超时：本次点击重新 arm（不执行动作）。 */
    REARMED_AFTER_TIMEOUT,
}

/**
 * 「再点一次确认」门（重新标定，SPEC §5.5）。
 *
 * - 首次 [click] → [ConfirmClickResult.ARMED]，记录 arm 时刻；
 * - 窗口 [windowMs]（默认 3 s）内再次 [click] → [ConfirmClickResult.CONFIRMED] 并撤防；
 * - 超时后点击 → [ConfirmClickResult.REARMED_AFTER_TIMEOUT]，以本次为新的第一次；
 * - [disarm] 用于倒计时结束 / 路由离开 / 锁定等场景。
 */
class TwoStepConfirm(
    private val windowMs: Long = CalibrationConstants.RECALIBRATE_CONFIRM_MS,
) {
    private var armedAtMs: Long? = null

    val isArmed: Boolean get() = armedAtMs != null

    fun isArmedAt(nowMs: Long): Boolean {
        val armed = armedAtMs ?: return false
        return nowMs - armed in 0L..windowMs
    }

    fun remainingWindowMs(nowMs: Long): Long {
        val armed = armedAtMs ?: return 0L
        return (armed + windowMs - nowMs).coerceAtLeast(0L)
    }

    fun click(nowMs: Long): ConfirmClickResult {
        val armed = armedAtMs
        return when {
            armed == null -> {
                armedAtMs = nowMs
                ConfirmClickResult.ARMED
            }
            nowMs - armed in 0L..windowMs -> {
                armedAtMs = null
                ConfirmClickResult.CONFIRMED
            }
            else -> {
                armedAtMs = nowMs
                ConfirmClickResult.REARMED_AFTER_TIMEOUT
            }
        }
    }

    fun disarm() {
        armedAtMs = null
    }
}

/** 头姿 / 平面中断恢复阶段（SPEC §5.6）。 */
enum class RecoveryPhase {
    /** 头姿样本 ≤300 ms 新鲜且 provider 运行。 */
    HEALTHY,
    /** 已有 frame 但头姿中断 ≤10 s：保留 frame，隐藏准星，提示恢复中。 */
    RECOVERING,
    /** 中断 >10 s 或 provider 停止：清 frame，INVALID(POSE_LOST)。 */
    POSE_LOST,
}

/**
 * 恢复宽限规则引擎。阈值为冻结值：300 ms 新鲜度与 10 s 宽限
 * （`>10 s` 才判 POSE_LOST，边界 10000 ms 仍 RECOVERING）。
 *
 * 前置条件：调用方仅在已完成标定（存在 frame）时调用；无 frame 的
 * 标定中途失效由 [CalibrationMachine] / 平面事件路径处理。
 */
object RecoveryMonitor {
    fun evaluate(
        lastPoseAtMs: Long?,
        nowMs: Long,
        providerRunning: Boolean,
        hasFrame: Boolean,
    ): RecoveryPhase {
        if (!providerRunning) return RecoveryPhase.POSE_LOST
        if (!hasFrame) return RecoveryPhase.HEALTHY

        val ageMs = if (lastPoseAtMs == null) Long.MAX_VALUE else nowMs - lastPoseAtMs
        if (ageMs < 0L) return RecoveryPhase.HEALTHY // 未来样本按新鲜处理（时钟回拨兜底）
        if (ageMs <= CalibrationConstants.MAX_POSE_AGE_MS) return RecoveryPhase.HEALTHY
        return if (ageMs > CalibrationConstants.RECOVERY_GRACE_MS) {
            RecoveryPhase.POSE_LOST
        } else {
            RecoveryPhase.RECOVERING
        }
    }
}

/**
 * 防抖门（线稿强度滑块 120 ms，SPEC §5.5）。
 * [schedule] 重置期望触发时刻；[consumeDue] 在到点时一次性返回 true 并清除。
 * 纯时间逻辑，IO 处理由 Android 层在触发后投递。
 */
class DebounceGate(
    private val delayMs: Long = AdjustmentLimits.LINE_ART_DEBOUNCE_MS,
) {
    private var dueAtMs: Long? = null

    fun schedule(nowMs: Long) {
        dueAtMs = nowMs + delayMs
    }

    fun cancel() {
        dueAtMs = null
    }

    fun isPendingAt(nowMs: Long): Boolean {
        val due = dueAtMs ?: return false
        return nowMs < due
    }

    /** 到点消费：返回 true 并清除调度（单次触发）；未到点 / 未调度返回 false。 */
    fun consumeDue(nowMs: Long): Boolean {
        val due = dueAtMs ?: return false
        return if (nowMs >= due) {
            dueAtMs = null
            true
        } else {
            false
        }
    }
}
