package io.github.boulea7.tracespace.spatial.stage

import android.os.Bundle
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.CancellationException

/**
 * 生产单调时钟：与上游 B 的 `TraceTracking` 头姿盖章 / 新鲜度判定 / 取点复检
 * 及 3 s 倒计时同一时间基（`android.os.SystemClock.elapsedRealtime()`），
 * 不受用户手动改墙钟或 NITZ/NTP 跳变影响（core 的 [Clock] 接口与假时钟测试
 * 保持不变）。profile 的 `createdAtEpochMs` / `invalidatedAtEpochMs` 因此是
 * boot 相对时间：每个 reference 只保留一条 profile（upsert 按 reference 替换，
 * `profileFor` 的 maxBy 排序不受影响），失效语义只看是否非空。
 */
object ElapsedRealtimeClock : Clock {
    override fun nowMillis(): Long = android.os.SystemClock.elapsedRealtime()
}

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
     * 跟踪类型的薄转换层）；生产时钟注入 [ElapsedRealtimeClock]，使头姿
     * 盖章、50 ms tick、取点复检与倒计时全部使用单调时间基；测试可直接
     * 构造 [TraceStageRuntime] 并注入假 source / 假时钟。
     */
    fun newStageRuntime(
        controller: TraceSessionController,
        clock: Clock = ElapsedRealtimeClock,
    ): TraceStageRuntime =
        TraceStageRuntime(controller = controller, clock = clock)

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
