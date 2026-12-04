package io.github.boulea7.tracespace.ui

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import io.github.boulea7.tracespace.spatial.stage.TraceStageGateway
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * W1 / W2 共享的窗口与 Stage 动作集合。所有动作先经 [TraceFeedback]
 * （仅提交时刻反馈，受设置开关控制），再驱动控制器 / SpatialNavigator。
 */
class TraceActions(
    val controller: TraceSessionController,
    val feedback: TraceFeedback,
    private val navigator: SpatialNavigator?,
    private val scope: CoroutineScope,
) {
    fun toggleLanguage() {
        feedback.select()
        controller.toggleLanguage()
    }

    /** 按固定 id 打开 W2；已打开时系统导航器幂等，控制器标志同步。 */
    fun openConsole() {
        feedback.commit()
        runCatching {
            navigator?.openWindowContainer(
                TraceSessionController.CONSOLE_WINDOW_ID,
                TraceSessionController.CONSOLE_WINDOW_ID,
                Bundle(),
            )
        }
        controller.setConsoleOpen(true)
    }

    fun closeConsole() {
        feedback.close()
        runCatching {
            navigator?.closeWindowContainer(
                TraceSessionController.CONSOLE_WINDOW_ID,
                TraceSessionController.CONSOLE_WINDOW_ID,
            )
        }
        controller.setConsoleOpen(false)
    }

    /** 经网关打开 Mixed Stage；结果映射为控制器错误态 / 标定开始。 */
    fun launchStage() {
        val nav = navigator ?: return
        scope.launch {
            when (val outcome = TraceStageGateway.open(nav)) {
                is io.github.boulea7.tracespace.spatial.stage.StageOpenOutcome.Opened ->
                    controller.onStageOpened()
                is io.github.boulea7.tracespace.spatial.stage.StageOpenOutcome.Failed ->
                    controller.reportStageError(outcome.error)
            }
        }
    }
}

@Composable
fun rememberTraceActions(
    controller: TraceSessionController,
    feedback: TraceFeedback,
): TraceActions {
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    return remember(controller, feedback, navigator, scope) {
        TraceActions(controller, feedback, navigator, scope)
    }
}
