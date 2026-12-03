package io.github.boulea7.tracespace.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import io.github.boulea7.tracespace.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.ui.console.ConsoleWindowContent
import io.github.boulea7.tracespace.ui.desk.TraceDeskRoot
import io.github.boulea7.tracespace.ui.stage.PaperStageContent

/**
 * TraceSpace Spatial 窗口图（SPEC §6）：
 *
 * 1. [DefaultWindowContainer]：W1 图库台主 Planar 窗口（Manifest meta
 *    `MainPlanarWindow`，1120×680 dp），承载图库 / 校准页 / 设置三个 W1 内路由；
 * 2. [WindowContainer] id=[TraceSessionController.CONSOLE_WINDOW_ID]
 *    （`tracespace_console`，620×720 dp，最小 480）：W2 独立调整控制台，
 *    运行时由 W1 顶部「调整窗」或 Stage HUD 经 SpatialNavigator 按固定 id
 *    打开，反复开关幂等；与 W1 共享 [TraceSessionController.shared]，
 *    滑块 / 开关 / 语言 / 锁定实时同步。
 * 3. [Stage] id=[TraceSessionController.STAGE_ID]（`TracePaperStage`，
 *    `Immersion(0,0,100)`，Mixed）：S1 MR 标定舞台，承载 TraceStageRuntime
 *    跟踪编排、StageScene 的 3D 准星 / 米制参考图实体与相机锚定 HUD 卡片；
 *    profile 保存 / 跨会话恢复在后续闭环步骤接入。
 *
 * 三个表面都包裹 PicoTheme、零 hover 震动配置与大字号 Density 覆盖。
 */
fun traceSpaceApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                TraceTextDensity(TraceSessionController.shared) {
                    TraceDeskRoot(controller = TraceSessionController.shared)
                }
            }
        }
    }

    WindowContainer(
        id = TraceSessionController.CONSOLE_WINDOW_ID,
        resizeType = ContainerResizeType.Automatic,
        defaultSize = WindowContainerSize(
            width = TraceTokens.ConsoleWidth,
            height = TraceTokens.ConsoleHeight,
            depth = 0.dp,
        ),
        form = Form.Planar,
        worldScale = WorldScale.Dynamic,
        enableMaterialBackground = true,
    ) {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                TraceTextDensity(TraceSessionController.shared) {
                    ConsoleWindowContent(controller = TraceSessionController.shared)
                }
            }
        }
    }

    // S1 MR 临摹舞台（SPEC §6）：Full Space 彩色 Mixed 透视，id 与
    // TraceStageGateway.open 的 STAGE_ID 一致；网关经 navigator.openStage
    // 打开本声明。Stage 内容 PaperStageContent 挂载 TraceStageRuntime +
    // StageScene：PICO 平面 / 头姿跟踪驱动 3D 开口准星，三点取点经
    // CalibrationMachine 与 TraceIntent 接入共享 Controller，标定成功后
    // 按 PaperFrame 米制放置参考图实体（几何未验证不渲染叠加）。
    Stage(
        id = TraceSessionController.STAGE_ID,
        immersion = Immersion(0, 0, 100),
    ) {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                TraceTextDensity(TraceSessionController.shared) {
                    PaperStageContent(controller = TraceSessionController.shared)
                }
            }
        }
    }
}

/** 大字号设置对两个窗口的所有 sp 文本等比放大（17 → 19 sp 档）。 */
@Composable
fun TraceTextDensity(controller: TraceSessionController, content: @Composable () -> Unit) {
    val state by controller.state.collectAsState()
    val fontScale = if (state.settings.largeFont) TraceTokens.LARGE_FONT_SCALE else 1f
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = LocalDensity.current.density,
            fontScale = fontScale,
        ),
    ) {
        content()
    }
}
