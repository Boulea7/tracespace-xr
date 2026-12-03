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
 * Stage 打开与运行时装配的唯一入口（SPEC §5.1 / §6，docs/RUNTIME_WIRING.md §2）。
 *
 * `TracePaperStage` 已在 `ui/TraceApp.kt` 的 app 图中声明
 * （`Stage(id = STAGE_ID, immersion = Immersion(0,0,100))`），Stage 内容为
 * `PaperStageContent`：经 [newStageRuntime] 装配 [TraceStageRuntime]
 * （PICO 跟踪适配层 + `CalibrationMachine` + 3 s 倒计时的唯一编排者），
 * 挂载 `StageScene` 的头部射线 3D 准星与按 PaperFrame 米制放置的参考图
 * 实体。本网关把权限之后的打开动作与 SDK 异常分类
 * （SecurityException → 权限；LinkageError → 系统无空间跟踪；
 * 其他 → 暂不可用）集中在一处，UI 只消费 [StageOpenOutcome] 并映射双语错误条。
 */
sealed interface StageOpenOutcome {
    data object Opened : StageOpenOutcome
    data class Failed(val error: StageError) : StageOpenOutcome
}

object TraceStageGateway {

    /**
     * 创建 Stage 内唯一的跟踪 / 标定运行时。生产 source 由
     * [PicoStageTrackingSources] 装配（唯一引用 `com.pico.spatial.*`
     * 跟踪类型的薄转换层）；测试可直接构造 [TraceStageRuntime] 并注入假 source。
     */
    fun newStageRuntime(controller: TraceSessionController): TraceStageRuntime =
        TraceStageRuntime(controller = controller)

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
