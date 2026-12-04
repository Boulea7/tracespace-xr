package io.github.boulea7.tracespace.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.boulea7.tracespace.core.CalibrationConstants
import kotlinx.coroutines.delay

/**
 * 「重新标定」3 秒武装两态句柄（SPEC §5.5 / §8 等价表：R 二次确认）。
 *
 * 首次点击 / 首次按 R 只进入武装态（按钮切换为危险色与
 * `recalibrateArmed` 文案）；[CalibrationConstants.RECALIBRATE_CONFIRM_MS]
 * 后由 [rememberRecalibrateArm] 内的 `LaunchedEffect` 自动复位。武装窗口内
 * 第二次点击 / 第二次 R 立即执行 [onConfirm] 并复位。
 *
 * W2 控制台与 S1 Stage HUD 共用同一语义，避免两处各写一份计时状态。
 */
class RecalibrateArmHandle internal constructor(
    private val onConfirm: () -> Unit,
) {
    /** 是否处于「再点一次确认」武装态；Compose 状态，读取即重组。 */
    var armed: Boolean by mutableStateOf(false)
        internal set

    /**
     * 点击路径（按钮 onClick）：未武装 → 武装；已武装 → 复位并立即确认。
     */
    fun armOrConfirm() {
        if (armed) {
            armed = false
            onConfirm()
        } else {
            armed = true
        }
    }

    /**
     * 键盘路径的第一次 R：只武装，不触发重标；武装态内的第二次 R 调用
     * [armOrConfirm] 完成确认（与按钮同一入口）。
     */
    fun arm() {
        armed = true
    }

    /** 超时自动复位（仅 [rememberRecalibrateArm] 的计时效应调用）。 */
    internal fun disarm() {
        armed = false
    }
}

/**
 * 创建并持有 [RecalibrateArmHandle]：武装后启动
 * [CalibrationConstants.RECALIBRATE_CONFIRM_MS] 自动复位计时；每次武装态
 * 变化（含第二次确认复位）都会取消并重启效应。
 *
 * @param onConfirm 第二次确认时执行的重标动作（W2 为
 *   `controller.confirmRecalibrate()`；Stage 为 `runtime.requestRecalibrate()`，
 *   两者内部都有锁定守卫）。
 */
@Composable
fun rememberRecalibrateArm(onConfirm: () -> Unit): RecalibrateArmHandle {
    val handle = remember { RecalibrateArmHandle(onConfirm) }
    LaunchedEffect(handle.armed) {
        if (handle.armed) {
            delay(CalibrationConstants.RECALIBRATE_CONFIRM_MS.toLong())
            handle.disarm()
        }
    }
    return handle
}
