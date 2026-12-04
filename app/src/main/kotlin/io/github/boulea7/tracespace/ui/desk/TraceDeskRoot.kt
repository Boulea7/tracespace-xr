package io.github.boulea7.tracespace.ui.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.Grid
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.TraceStatusKey
import io.github.boulea7.tracespace.platform.LaunchActivity
import io.github.boulea7.tracespace.state.DeskRoute
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceActions
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceConfirmOverlay
import io.github.boulea7.tracespace.ui.components.TraceErrorBanner
import io.github.boulea7.tracespace.ui.components.TraceIconButton
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import io.github.boulea7.tracespace.ui.art.BundledArt
import io.github.boulea7.tracespace.ui.onboarding.OnboardingGate
import io.github.boulea7.tracespace.ui.rememberTraceActions
import io.github.boulea7.tracespace.ui.rememberTraceFeedback
import kotlinx.coroutines.delay

/** 语言切换轻提示可见时长（ms）与距窗口底部偏移（dp，避开底部状态条与 Dock）。 */
private const val LANGUAGE_NOTICE_VISIBLE_MS = 2400L
private val LANGUAGE_NOTICE_BOTTOM = 88.dp

/**
 * W1 图库台主窗口根组合（SPEC §6 主 Planar 窗口）的 Spatial 宿主入口。
 *
 * 只做平台接线：构造跨屏幕共享的 [TraceFeedback] / [TraceActions]，并从
 * Compose 上下文解析宿主 [LaunchActivity]。窗口内部完整内容树在
 * [TraceDeskContent]——白色液态玻璃主面 + 顶部品牌 / 语言 / 调整窗 / 设置 +
 * 三段 W1 内路由（图库 / 校准页 / 设置）+ 反馈条（导入错误、Stage 错误、
 * 数据恢复）+ 底部状态 live region + 语言轻提示 + 移除确认模态。所有屏幕与
 * W2 共享 [TraceSessionController.shared]。
 */
@Composable
fun TraceDeskRoot(controller: TraceSessionController) {
    val feedback: TraceFeedback = rememberTraceFeedback(controller)
    val actions: TraceActions = rememberTraceActions(controller, feedback)
    val context = LocalContext.current
    val activity = LaunchActivity.from(context)
    // 根 Box 承载 W1 内容树与首启引导门（overlay 是全屏兄弟节点，盖在
    // 图库 / 校准页 / 设置任意路由之上；截图测试直接渲染 TraceDeskContent，
    // 不经过本门，故既有库帧不受 onboardingSeen 默认值影响）。
    Box(modifier = Modifier.fillMaxSize()) {
        TraceDeskContent(
            controller = controller,
            feedback = feedback,
            actions = actions,
            activity = activity,
        )
        OnboardingGate(controller = controller, feedback = feedback)
    }
}

/**
 * W1 图库台窗口的精确内部内容树（`DefaultWindowContainer` 面板内的同一棵
 * 组合）。本组合不读取任何 Spatial SDK CompositionLocal（navigator /
 * haptic / audio 等），因此 JVM 截图测试可以用 Robolectric + Roborazzi 直接
 * 渲染：测试喂入真实 [TraceSessionController] 样例状态，动作集合用
 * navigator=null 的真实 [TraceActions]（或空回调路径），[activity] 为 null
 * 时 SAF / 权限 / 设置通道全部安全降级。生产调用点 [TraceDeskRoot] 的行为
 * 与抽取前完全一致。
 */
@Composable
internal fun TraceDeskContent(
    controller: TraceSessionController,
    feedback: TraceFeedback,
    actions: TraceActions,
    activity: LaunchActivity?,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                // 物理键盘 Esc 与 Android 13+ 返回回调同一路由优先级。
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    if (!controller.handleBack()) activity?.finish()
                    true
                } else {
                    false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 玻璃面铺满窗口容器（圆角由 traceGlassSurface 的 clip 处理，
                // 容器 material 背景只在圆角外可见）；内容统一用内层
                // WindowPadding=24 留白，消除旧版外层 + 内层双重 24dp 纵向占用。
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                    fill = TraceTokens.GlassWindow,
                    opaque = opaque,
                )
                .padding(TraceTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
        ) {
            DeskTopBar(
                controller = controller,
                actions = actions,
                onOpenSettings = {
                    feedback.select()
                    controller.openRoute(DeskRoute.SETTINGS)
                },
            )

            DeskNavTabs(controller = controller, feedback = feedback)

            // ---- 反馈条堆叠（错误 / 恢复；不遮挡主流程）----
            val recoveryKey = controller.recoveryKey
            val showImportError = controller.importFailed
            val showPickerError = controller.pickerFailed
            val stageError = controller.stageError
            if (recoveryKey != null || showImportError || showPickerError || stageError != null) {
                Column(verticalArrangement = Arrangement.spacedBy(TraceTokens.Space8)) {
                    recoveryKey?.let { key ->
                        TraceErrorBanner(
                            message = copy.status(key, null),
                            dismissDescription = copy.close,
                            onDismiss = controller::dismissRecovery,
                            tone = TraceTone.OK,
                        )
                    }
                    if (showImportError) {
                        TraceErrorBanner(
                            message = copy.importErrorUnreadable,
                            dismissDescription = copy.close,
                            onDismiss = controller::dismissImportError,
                        )
                    }
                    if (showPickerError) {
                        TraceErrorBanner(
                            message = copy.importPickerFailed,
                            dismissDescription = copy.close,
                            onDismiss = controller::dismissImportError,
                        )
                    }
                    stageError?.let { error ->
                        val message = when (error) {
                            StageError.NEED_PERMISSION -> copy.permissionDenied
                            StageError.NO_TRACKING -> copy.stageNoTracking
                            StageError.UNAVAILABLE -> copy.stageUnavailable
                        }
                        TraceErrorBanner(
                            message = message,
                            dismissDescription = copy.close,
                            onDismiss = controller::dismissStageError,
                            actionText = if (error == StageError.NEED_PERMISSION) copy.openSystemSettings else copy.retry,
                            onAction = {
                                if (error == StageError.NEED_PERMISSION) {
                                    activity?.openApplicationDetailsSettings()
                                } else {
                                    controller.dismissStageError()
                                    actions.launchStage()
                                }
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (controller.route) {
                    DeskRoute.LIBRARY -> LibraryScreen(
                        controller = controller,
                        actions = actions,
                        feedback = feedback,
                        activity = activity,
                    )
                    DeskRoute.CALIBRATION -> CalibrationScreen(
                        controller = controller,
                        feedback = feedback,
                    )
                    DeskRoute.SETTINGS -> SettingsScreen(
                        controller = controller,
                        feedback = feedback,
                    )
                    DeskRoute.PRIVACY -> PrivacyScreen(
                        controller = controller,
                        feedback = feedback,
                    )
                }
            }

            DeskStatusBar(
                statusText = copy.status(state.statusKey, state.statusArg),
                status = state.calibrationStatus,
            )
        }

        // ---- 语言切换一次性轻提示（noticeToken 驱动；不占用持久状态行）----
        var languageNotice by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(controller.noticeToken) {
            if (controller.noticeToken == 0) return@LaunchedEffect
            languageNotice = controller.copy.status(TraceStatusKey.LANGUAGE_SWITCHED, null)
            delay(LANGUAGE_NOTICE_VISIBLE_MS)
            languageNotice = null
        }
        languageNotice?.let { message ->
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LANGUAGE_NOTICE_BOTTOM)
                    .clip(RoundedCornerShape(TraceTokens.RadiusToast))
                    .traceGlassSurface(
                        shape = RoundedCornerShape(TraceTokens.RadiusToast),
                        fill = TraceTokens.GlassChromeStrong,
                        opaque = opaque,
                        elevation = 4.dp,
                    )
                    .padding(horizontal = TraceTokens.CardPadding, vertical = TraceTokens.Space12)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space8),
            ) {
                Icon(
                    imageVector = TraceIcons.Check,
                    contentDescription = null,
                    tint = TraceTokens.Jade,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = message,
                    fontSize = TraceTokens.MetaSize,
                    fontWeight = TraceTokens.StrongWeight,
                    color = TraceTokens.TextPrimary,
                )
            }
        }

        // ---- 移除导入图确认模态（最上层；返回键优先关闭）----
        controller.removeConfirm?.let { request ->
            TraceConfirmOverlay(
                title = copy.removeConfirmTitle,
                body = copy.removeConfirmBody,
                confirmLabel = copy.remove,
                cancelLabel = copy.cancel,
                destructive = true,
                opaque = opaque,
                onDismiss = controller::dismissRemoveConfirm,
                onConfirm = {
                    feedback.commit()
                    controller.confirmRemoveReference()
                },
            )
        }
    }
}

@Composable
private fun DeskTopBar(
    controller: TraceSessionController,
    actions: TraceActions,
    onOpenSettings: () -> Unit,
) {
    val copy = controller.copy
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
    ) {
        // 品牌标记：Jade 柔底砖 + 银杏线稿。
        Box(
            modifier = Modifier
                .size(56.dp)
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusIcon),
                    fill = TraceTokens.JadeMist,
                    opaque = true,
                    elevation = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BundledArt(
                id = "leaf-ginkgo",
                tint = TraceTokens.Jade,
                modifier = Modifier.size(40.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = copy.brand,
                fontSize = TraceTokens.TitleSize,
                fontWeight = FontWeight.Bold,
                color = TraceTokens.Jade,
            )
            Text(
                text = copy.wordmark,
                fontSize = TraceTokens.MetaSize,
                fontWeight = TraceTokens.BodyWeight,
                color = TraceTokens.TextSecondary,
            )
        }

        TraceButton(
            text = copy.languageButton,
            onClick = actions::toggleLanguage,
            tone = TraceTone.FROST,
            leadingIcon = TraceIcons.Globe,
            contentDescription = copy.switchLanguageDesc,
        )
        TraceButton(
            text = copy.openConsole,
            onClick = actions::openConsole,
            tone = TraceTone.SECONDARY,
            leadingIcon = TraceIcons.Console,
            contentDescription = copy.openConsole,
        )
        TraceIconButton(
            icon = PicoIcons.Filled.Gear,
            contentDescription = copy.settingsDesc,
            onClick = onOpenSettings,
            tone = TraceTone.SECONDARY,
        )
    }
}

/** 三段 W1 内路由导航（单一导航权威；返回键走控制器路由栈）。 */
@Composable
private fun DeskNavTabs(controller: TraceSessionController, feedback: TraceFeedback) {
    val copy = controller.copy
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.GapMin),
    ) {
        NavTab(
            label = copy.navLibrary,
            selected = controller.route == DeskRoute.LIBRARY,
            icon = PicoIcons.Filled.Grid,
            modifier = Modifier.weight(1f),
        ) {
            feedback.select()
            controller.openRoute(DeskRoute.LIBRARY)
        }
        NavTab(
            label = copy.navCalibration,
            selected = controller.route == DeskRoute.CALIBRATION,
            icon = TraceIcons.FrameCorners,
            modifier = Modifier.weight(1f),
        ) {
            feedback.select()
            controller.openRoute(DeskRoute.CALIBRATION)
        }
        NavTab(
            label = copy.navSettings,
            selected = controller.route == DeskRoute.SETTINGS,
            icon = PicoIcons.Filled.Gear,
            modifier = Modifier.weight(1f),
        ) {
            feedback.select()
            controller.openRoute(DeskRoute.SETTINGS)
        }
    }
}

@Composable
private fun NavTab(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TraceButton(
        text = label,
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
        tone = if (selected) TraceTone.PRIMARY else TraceTone.SECONDARY,
        leadingIcon = icon,
    )
}

@Composable
private fun DeskStatusBar(statusText: String, status: CalibrationStatus) {
    val dotColor = when (status) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> TraceTokens.Jade
        CalibrationStatus.CALIBRATING -> TraceTokens.Warning
        CalibrationStatus.RECOVERING -> TraceTokens.Warning
        CalibrationStatus.INVALID -> TraceTokens.Danger
        CalibrationStatus.NO_REFERENCE -> TraceTokens.TextMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .traceGlassSurface(
                shape = RoundedCornerShape(TraceTokens.RadiusPill),
                fill = TraceTokens.GlassPill,
                opaque = false,
                elevation = 2.dp,
            )
            .padding(horizontal = TraceTokens.CardPadding, vertical = TraceTokens.Space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(dotColor),
        )
        Text(
            text = statusText,
            modifier = Modifier.weight(1f),
            fontSize = TraceTokens.MetaSize,
            fontWeight = TraceTokens.BodyWeight,
            color = TraceTokens.TextSecondary,
            maxLines = 2,
        )
    }
}
