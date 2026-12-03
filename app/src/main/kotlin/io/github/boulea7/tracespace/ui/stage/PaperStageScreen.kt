package io.github.boulea7.tracespace.ui.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.components.TraceBadge
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import io.github.boulea7.tracespace.ui.rememberTraceActions
import io.github.boulea7.tracespace.ui.rememberTraceFeedback
import kotlinx.coroutines.launch

/**
 * S1 MR 临摹舞台的 Stage 内容外壳（SPEC §5.4 / §6）。
 *
 * 本步骤落地已验证的 Stage 声明形态（对齐 SPATIAL_API_NOTES §3.6 与
 * MIT 参考 `tracing-table/TracingApp.kt`）：彩色 Mixed 透视中的
 * 开口准星 + 相机锚定风格 HUD（556 dp 宽、最高 400 dp 可滚动），
 * HUD 状态全部来自共享 [TraceSessionController]（三点步骤 / 角点进度 /
 * 状态句），并提供「调整控制台」（按固定 id 打开 W2）与「退出舞台」。
 *
 * 不变量：米制纸面叠加（AttachmentPanel + 参考位图）只在 Stage 跟踪
 * 运行时验证出有效 PaperFrame 后才渲染；跟踪 / 三点取点运行时接入前，
 * 这里**不渲染任何图层叠加**，避免把未验证几何投到真实表面。
 * Stage 组合销毁（系统返回 / 退出按钮 / 系统关闭）时同步 ExitStage。
 */
@Composable
fun PaperStageContent(controller: TraceSessionController) {
    val navigator = LocalSpatialNavigator.current
    val feedback = rememberTraceFeedback(controller)
    val actions = rememberTraceActions(controller, feedback)
    val scope = rememberCoroutineScope()

    // Stage 组合销毁（系统返回 / 退出按钮 / 系统关闭）时同步 ExitStage。
    DisposableEffect(Unit) {
        onDispose { controller.dispatch(TraceIntent.ExitStage) }
    }

    StageCalibrationContent(
        controller = controller,
        onOpenConsole = {
            feedback.select()
            actions.openConsole()
        },
        onExit = {
            feedback.close()
            scope.launch { runCatching { navigator.closeStage() } }
        },
    )
}

/**
 * MR 舞台内的三点标定 HUD 精确内容树（开口准星 + 底部相机锚定风格玻璃
 * HUD 卡）。本组合不读取 `LocalSpatialNavigator` 等 Spatial SDK
 * CompositionLocal，JVM 截图测试可直接以真实标定状态（如 AIM_TR 中间
 * 步骤）渲染；动作回调在测试中传空 lambda，生产调用点
 * [PaperStageContent] 接入真实 navigator / 反馈，行为不变。
 */
@Composable
internal fun StageCalibrationContent(
    controller: TraceSessionController,
    onOpenConsole: () -> Unit,
    onExit: () -> Unit,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency

    val cornerIndex = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> 3
        else -> state.calibrationStep.cornerIndex
    }
    val statusLabel = when (state.calibrationStatus) {
        CalibrationStatus.NO_REFERENCE -> copy.statusNoReference
        CalibrationStatus.CALIBRATING -> copy.statusCalibrating
        CalibrationStatus.CALIBRATED -> copy.statusCalibrated
        CalibrationStatus.RECOVERING -> copy.statusRecovering
        CalibrationStatus.INVALID -> copy.statusInvalid
        CalibrationStatus.RESTORED -> copy.statusRestored
    }
    val statusTone = when (state.calibrationStatus) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> TraceTone.OK
        CalibrationStatus.CALIBRATING, CalibrationStatus.RECOVERING -> TraceTone.WARN
        CalibrationStatus.INVALID -> TraceTone.DANGER
        CalibrationStatus.NO_REFERENCE -> TraceTone.SECONDARY
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 开口双色准星（品牌 Jade + 暖白衬线，保证在透视背景上可读）。
        StageReticle(
            modifier = Modifier
                .align(Alignment.Center)
                // HUD 准星的屏幕绘制尺寸；3D 中 0.12 m 准星面板由后续
                // AttachmentPanel 运行时按 ReticlePanelMeters 放置。
                .size(120.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .widthIn(max = TraceTokens.StageHudWidth)
                .heightIn(max = TraceTokens.StageHudMaxHeight)
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                    fill = TraceTokens.GlassWindowStrong,
                    opaque = opaque,
                )
                .padding(TraceTokens.CardPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    TraceSectionTitle(text = copy.stageHudTitle)
                    TraceMeta(text = copy.stageHudSubtitle)
                }
                TraceIconButton(
                    icon = TraceIcons.Close,
                    contentDescription = copy.stageExit,
                    onClick = onExit,
                    tone = TraceTone.SECONDARY,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
            ) {
                TraceBadge(text = statusLabel, tone = statusTone)
                TraceMeta(
                    text = copy.cornerProgress(cornerIndex),
                    color = TraceTokens.TextMuted,
                    // weight(1f) 让 Text 占满徽标右侧剩余宽度；End 对齐把
                    // 「角点 n/3」固定到卡片右缘，与 W2 状态卡 SpaceBetween
                    // 的对齐语言一致（评审 Finding：进度文字紧贴徽标、右半空白）。
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
            TraceMeta(
                text = copy.status(state.statusKey, state.statusArg),
                color = TraceTokens.TextPrimary,
                fontWeight = FontWeight.Medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
            ) {
                TraceButton(
                    text = copy.stageOpenConsole,
                    onClick = onOpenConsole,
                    tone = TraceTone.FROST,
                    leadingIcon = TraceIcons.Console,
                    contentDescription = copy.openConsole,
                    modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                )
                TraceButton(
                    text = copy.stageExit,
                    onClick = onExit,
                    tone = TraceTone.SECONDARY,
                    leadingIcon = TraceIcons.Close,
                    contentDescription = copy.stageExit,
                    modifier = Modifier.weight(1f).height(TraceTokens.ButtonMinHeight),
                )
            }
        }
    }
}

/** 开口准星：四段直角刻线（不画中心实心点），Jade 主线 + 暖白外衬。 */
@Composable
private fun StageReticle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.minDimension * 0.42f
        val inner = size.minDimension * 0.26f
        val stroke = size.minDimension * 0.045f
        val cap = StrokeCap.Round
        // 暖白衬线（透视复杂背景上的对比层）。
        val halo = TraceTokens.Paper2
        val ticks = listOf(
            ReticleTick(cx - outer, cy, cx - inner, cy), // 左
            ReticleTick(cx + inner, cy, cx + outer, cy), // 右
            ReticleTick(cx, cy - outer, cx, cy - inner), // 上
            ReticleTick(cx, cy + inner, cx, cy + outer), // 下
        )
        ticks.forEach { tick ->
            drawLine(
                halo,
                Offset(tick.x1, tick.y1),
                Offset(tick.x2, tick.y2),
                strokeWidth = stroke * 2.1f,
                cap = cap,
            )
            drawLine(
                TraceTokens.Jade,
                Offset(tick.x1, tick.y1),
                Offset(tick.x2, tick.y2),
                strokeWidth = stroke,
                cap = cap,
            )
        }
    }
}

private data class ReticleTick(val x1: Float, val y1: Float, val x2: Float, val y2: Float)
