package io.github.boulea7.tracespace.spatial.stage

import android.os.Bundle
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.CancellationException

/**
 * Stage 打开的唯一入口（SPEC §5.1 / §6）。
 *
 * `TracePaperStage` 已在 `ui/TraceApp.kt` 的 app 图中声明
 * （`Stage(id = STAGE_ID, immersion = Immersion(0,0,100))`），Stage 内容为
 * 开口准星 + 标定 HUD 外壳；PlaneTracking / 三点取点 / 米制叠加运行时
 * 仍在后续 Stage 集成步骤接入。本网关把权限之后的打开动作与 SDK 异常分类
 * （SecurityException → 权限；LinkageError → 系统无空间跟踪；
 * 其他 → 暂不可用）集中在一处，UI 只消费 [StageOpenOutcome] 并映射双语错误条。
 */
sealed interface StageOpenOutcome {
    data object Opened : StageOpenOutcome
    data class Failed(val error: StageError) : StageOpenOutcome
}

object TraceStageGateway {

    suspend fun open(navigator: SpatialNavigator): StageOpenOutcome {
        return try {
            val result = navigator.openStage(
                TraceSessionController.STAGE_ID,
                StageStyle.Mixed,
                Bundle(),
                UpperLimbRenderMode.Default,
            )
            if (result == OpenStageResult.Allowed) {
                StageOpenOutcome.Opened
            } else {
                StageOpenOutcome.Failed(StageError.UNAVAILABLE)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            StageOpenOutcome.Failed(StageError.NEED_PERMISSION)
        } catch (_: LinkageError) {
            StageOpenOutcome.Failed(StageError.NO_TRACKING)
        } catch (_: Throwable) {
            StageOpenOutcome.Failed(StageError.UNAVAILABLE)
        }
    }
}
