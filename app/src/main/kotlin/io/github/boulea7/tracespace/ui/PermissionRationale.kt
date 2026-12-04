package io.github.boulea7.tracespace.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.boulea7.tracespace.platform.LaunchActivity
import io.github.boulea7.tracespace.state.StageError
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.ui.components.TraceConfirmOverlay

/**
 * 首次标定前的应用内权限说明卡（onboarding §4.2 PERMISSION_EXPLAIN 定稿）。
 *
 * 复用 [TraceConfirmOverlay] 的 GlassScrim 遮罩 + 620 dp traceGlassSurface 卡 +
 * 双 TraceButton 布局（「暂不」SECONDARY /「继续」PRIMARY，遮罩点击等同「暂不」），
 * 正文 17 sp / lineHeight 26 sp；文案全部来自 [TraceSessionController.copy]
 * 的双语键，不在这里硬编码用户可见字面量。
 */
@Composable
internal fun PermissionRationaleOverlay(
    title: String,
    body: String,
    continueLabel: String,
    dismissLabel: String,
    opaque: Boolean,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    TraceConfirmOverlay(
        title = title,
        body = body,
        confirmLabel = continueLabel,
        cancelLabel = dismissLabel,
        onDismiss = onDismiss,
        onConfirm = onContinue,
        opaque = opaque,
    )
}

/**
 * 「开始标定 / 进入舞台」的权限状态门（把原 `rememberStageLauncher` 的逻辑
 * 搬入可组合状态门，并在系统权限请求之前先展示应用内说明卡）：
 *
 * 1. [launch]（W1 Dock 主 CTA 与 W2「进入 MR 舞台」CTA 的统一入口）：
 *    宿主 [LaunchActivity] 已持有 `com.picovr.permission.SPATIAL_DATA`
 *    授予 → 直接 [TraceActions.launchStage]；否则置 [showRationale] 弹出
 *    [PermissionRationaleOverlay]（接上此前只有死文案 PERMISSION_EXPLAIN、
 *    没有任何展示入口的缺口）。
 * 2. [confirm]（说明卡「继续」）：关闭卡片并调
 *    [LaunchActivity.requestSpatialDataPermission]；授予则打开 Stage，
 *    拒绝则 `controller.reportStageError(StageError.NEED_PERMISSION)`，
 *    由 W2 错误条提供「打开系统设置」出口。宿主 Activity 为 null（JVM
 *    截图 / 测试上下文）时与旧 launcher 的 null 安全口径一致，直接上报
 *    NEED_PERMISSION。
 * 3. [dismiss]（「暂不」/ 遮罩点击）：仅关层，不发起请求、不改错误态。
 *
 * [Host] 必须挂在窗口根 Box 的末尾（overlay 是全屏遮罩），不得放进
 * `verticalScroll` 内容里。
 */
class StageLaunchGate internal constructor(
    private val controller: TraceSessionController,
    private val feedback: TraceFeedback,
    private val actions: TraceActions,
    private val activity: LaunchActivity?,
) {
    /** 权限说明卡是否可见；由 [Host] 读取以驱动重组。 */
    var showRationale by mutableStateOf(false)
        private set

    fun launch() {
        feedback.commit()
        if (activity?.hasSpatialDataPermission() == true) {
            actions.launchStage()
        } else {
            showRationale = true
        }
    }

    fun confirm() {
        showRationale = false
        val host = activity
        if (host == null) {
            controller.reportStageError(StageError.NEED_PERMISSION)
            return
        }
        host.requestSpatialDataPermission { granted ->
            if (granted) {
                actions.launchStage()
            } else {
                controller.reportStageError(StageError.NEED_PERMISSION)
            }
        }
    }

    fun dismiss() {
        showRationale = false
    }

    /** 渲染权限说明 overlay；[opaque] 跟随设置「实底面板」。 */
    @Composable
    fun Host(opaque: Boolean) {
        if (showRationale) {
            val copy = controller.copy
            PermissionRationaleOverlay(
                title = copy.permissionRationaleTitle,
                body = copy.permissionExplain,
                continueLabel = copy.permissionRationaleContinue,
                dismissLabel = copy.permissionRationaleNotNow,
                opaque = opaque,
                onContinue = ::confirm,
                onDismiss = ::dismiss,
            )
        }
    }
}

/**
 * 记住一个 [StageLaunchGate]。从 Compose `LocalContext` 解析宿主
 * [LaunchActivity]（兼容 ContextWrapper 包装，见 [LaunchActivity.from]）；
 * JVM 截图测试的上下文不是 LaunchActivity 时得到 null，门保持 null 安全。
 */
@Composable
fun rememberStageLaunchGate(
    controller: TraceSessionController,
    feedback: TraceFeedback,
    actions: TraceActions,
): StageLaunchGate {
    val context = LocalContext.current
    val activity = remember(context) { LaunchActivity.from(context) }
    return remember(controller, feedback, actions, activity) {
        StageLaunchGate(controller, feedback, actions, activity)
    }
}
