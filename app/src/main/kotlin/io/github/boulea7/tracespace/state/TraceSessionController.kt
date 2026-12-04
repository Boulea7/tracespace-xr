package io.github.boulea7.tracespace.state

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.core.BundledLineArt
import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.FileRecoveryStatus
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.SourceKind
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.TraceSessionReducer
import io.github.boulea7.tracespace.core.TraceSessionState
import io.github.boulea7.tracespace.core.TraceSettings
import io.github.boulea7.tracespace.core.TraceStatusKey
import io.github.boulea7.tracespace.data.ImportOutcome
import io.github.boulea7.tracespace.data.TraceAppContainer
import io.github.boulea7.tracespace.i18n.TraceCopy
import io.github.boulea7.tracespace.i18n.TraceI18n
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** W1 主窗口内的一级路由（校准页 / 设置是 W1 内路由，不是新窗口，SPEC §6）。 */
enum class DeskRoute { LIBRARY, CALIBRATION, SETTINGS, PRIVACY }

/** Stage 打开结果到错误态的映射（SPEC §5.1.3 SDK 异常分类）。 */
enum class StageError { NEED_PERMISSION, NO_TRACKING, UNAVAILABLE }

/** 移除导入图的确认请求（破坏性操作间隔 ≥24 dp，确认框隔离）。 */
data class RemoveConfirm(val itemId: String, val name: String)

/**
 * TraceSpace 唯一应用级状态控制器（SPEC §6 状态共享红线）。
 *
 * 进程级单例 [shared]：W1 图库台（[io.github.boulea7.tracespace.ui.TraceDeskRoot]）、
 * W2 独立调整控制台（[io.github.boulea7.tracespace.ui.ConsoleWindowContent]）与
 * [io.github.boulea7.tracespace.platform.LaunchActivity] 的返回 / 分享回调都读写
 * 同一实例。会话状态以 [StateFlow] 暴露（Compose 用 `collectAsState` 重组），
 * 所有业务变更经纯 Kotlin [TraceSessionReducer]；导航 / 一次性 UI 标志用
 * Compose state。禁止任何 Composable 自建控制器。
 *
 * 持久化：设置与图库变更在 [TraceAppContainer] 的单线程 IO 上原子落盘；
 * 启动时加载 settings/library 并合并内置 16 张目录。
 */
class TraceSessionController {

    private val _state = MutableStateFlow(TraceSessionState.initial())
    val state: StateFlow<TraceSessionState> = _state.asStateFlow()
    val value: TraceSessionState get() = _state.value

    val copy: TraceCopy get() = TraceI18n.copyFor(value.language)
    val opaqueSurfaces: Boolean get() = value.settings.reduceTransparency
    val largeFont: Boolean get() = value.settings.largeFont
    val reduceMotion: Boolean get() = value.settings.reduceMotion

    // ---- W1 导航与返回栈 ----
    // 三个 DeskRoute 根目的地（图库 / 校准页 / 设置）是平级 Tab：根切换直接
    // 替换 route 并清空返回栈，与 vibelab-starter 已验证的 handleSpatialBackNavigation
    // 一致——非图库根页 Back 回图库，图库根页 Back 返回 false 由 Activity finish。
    // 只有真正的下钻页（如设置 → 隐私政策）才经 openSubRoute 压栈。
    var route by mutableStateOf(DeskRoute.LIBRARY)
        private set
    private val backStack = mutableStateListOf<DeskRoute>()

    // ---- 一次性 UI 状态 ----
    var removeConfirm by mutableStateOf<RemoveConfirm?>(null)
        private set
    var importBusy by mutableStateOf(false)
        private set
    var importFailed by mutableStateOf(false)
        private set
    var pickerFailed by mutableStateOf(false)
        private set
    var stageError by mutableStateOf<StageError?>(null)
        private set
    var recoveryKey by mutableStateOf<String?>(null)
        private set
    var sheetBusy by mutableStateOf(false)
        private set
    var sheetFailed by mutableStateOf(false)
        private set
    /** 语言切换等轻提示的自增 token；UI 可据此显示短暂状态条。 */
    var noticeToken by mutableStateOf(0)
        private set

    private var container: TraceAppContainer? = null

    /**
     * 已持久化的标定 profile 整表（`profiles.json` 的内存镜像）。按
     * referenceId 一条最近 profile；由 hydration 载入，Stage runtime 在
     * 标定成功 / 严格失效 / 重标确认时经下面的方法 upsert / 标记 / 删除并
     * 异步落盘。Compose 不直接观察本表（HUD 只看会话状态），故用普通
     * `@Volatile` 引用而非 StateFlow。
     */
    @Volatile
    private var profiles: List<io.github.boulea7.tracespace.core.CalibrationProfile> = emptyList()

    fun attach(container: TraceAppContainer) {
        this.container = container
        container.loadAllAsync { bundle -> applyHydration(bundle) }
    }

    private fun applyHydration(bundle: io.github.boulea7.tracespace.core.TraceBundle) {
        val settings = bundle.settings.normalized()
        // 内置 16 张以权威目录为准（按 id 合并），持久化的导入图追加在后。
        val imported = bundle.references.filterNot { it.isBundled }
        val refs = BundledLineArt.items + imported
        profiles = bundle.profiles
        val recoveryKeys = bundle.recovery.values
        recoveryKey = when {
            recoveryKeys.any {
                it == FileRecoveryStatus.RESTORED_FROM_BACKUP ||
                    it == FileRecoveryStatus.LOADED_FROM_BACKUP
            } -> TraceStatusKey.DATA_RESTORED
            recoveryKeys.any { it == FileRecoveryStatus.RESET_FROM_CORRUPT } ->
                TraceStatusKey.DATA_RESET
            else -> null
        }
        _state.value = TraceSessionState.initial().copy(
            language = settings.language,
            settings = settings,
            references = refs,
        )
    }

    // ------------------------------------------------------------------
    // 唯一状态变更入口
    // ------------------------------------------------------------------

    fun dispatch(intent: TraceIntent) {
        val previous = _state.value
        val next = TraceSessionReducer.reduce(previous, intent)
        if (next === previous) return
        _state.value = next
        persistAfter(intent, next)
    }

    private fun persistAfter(intent: TraceIntent, next: TraceSessionState) {
        val app = container ?: return
        when (intent) {
            is TraceIntent.SetLanguage,
            is TraceIntent.UpdateSettings -> app.saveSettingsAsync(next.settings)
            is TraceIntent.AddReference -> app.saveLibraryAsync(next.references)
            is TraceIntent.RemoveReference -> app.saveLibraryAsync(next.references)
            else -> Unit
        }
    }

    // ------------------------------------------------------------------
    // 语言 / 设置
    // ------------------------------------------------------------------

    fun toggleLanguage() {
        val next = if (value.language == AppLanguage.ZH_CN) AppLanguage.EN_US else AppLanguage.ZH_CN
        dispatch(TraceIntent.SetLanguage(next))
        noticeToken += 1
    }

    fun setLanguage(language: AppLanguage) {
        if (language != value.language) {
            dispatch(TraceIntent.SetLanguage(language))
            noticeToken += 1
        }
    }

    fun updateSettings(transform: (TraceSettings) -> TraceSettings) {
        dispatch(TraceIntent.UpdateSettings(transform(value.settings)))
    }

    // ------------------------------------------------------------------
    // 图库选择 / 导入 / 移除
    // ------------------------------------------------------------------

    fun selectReference(id: String?) = dispatch(TraceIntent.SelectReference(id))

    fun importPicked(uri: Uri, channel: SourceKind) {
        val app = container ?: return
        importBusy = true
        importFailed = false
        pickerFailed = false
        app.importer.import(uri, channel) { outcome ->
            importBusy = false
            when (outcome) {
                is ImportOutcome.Ok -> dispatch(TraceIntent.AddReference(outcome.item))
                ImportOutcome.Failed -> importFailed = true
            }
        }
    }

    /** 系统分享 / 打开 Intent 入口（LaunchActivity onCreate / onNewIntent）。 */
    fun importSharedUri(uri: Uri?) {
        if (uri != null) importPicked(uri, SourceKind.SHARE)
    }

    fun onPickerLaunchFailed() {
        pickerFailed = true
    }

    fun dismissImportError() {
        importFailed = false
        pickerFailed = false
    }

    fun requestRemoveReference(itemId: String) {
        val item = value.references.firstOrNull { it.id == itemId } ?: return
        if (item.isBundled) return
        removeConfirm = RemoveConfirm(item.id, item.displayNameFor(value.language))
    }

    fun dismissRemoveConfirm() {
        removeConfirm = null
    }

    fun confirmRemoveReference() {
        val request = removeConfirm ?: return
        val item = value.references.firstOrNull { it.id == request.itemId }
        removeConfirm = null
        dispatch(TraceIntent.RemoveReference(request.itemId))
        // 删除参考即清除其全部标定 profile（内存镜像 + profiles.json 原子落盘），
        // 与 docs/PRIVACY.md「删除导入参考即清除应用内相关数据」一致；
        // deleteProfile 对无记录为 no-op。
        deleteProfile(request.itemId)
        if (item != null) container?.deleteReferenceFilesAsync(item)
    }

    // ------------------------------------------------------------------
    // 窗口 / 导航
    // ------------------------------------------------------------------

    fun setConsoleOpen(open: Boolean) = dispatch(TraceIntent.SetConsoleOpen(open))

    /** 平级根目的地切换（顶部齿轮 / 三段 NavTab）：不保留 Tab 间历史。 */
    fun openRoute(target: DeskRoute) {
        if (route == target) return
        backStack.clear()
        route = target
    }

    /** 真正的下钻导航（设置 → 隐私政策等）：把当前根页压栈，Back 逐级返回。 */
    fun openSubRoute(target: DeskRoute) {
        if (route == target) return
        backStack.add(route)
        route = target
    }

    /**
     * Android 13+ OnBackInvokedCallback / 手柄 B / Esc 的统一入口。
     * @return true 表示应用内已处理；false 表示图库根页，Activity 应 finish。
     */
    fun handleBack(): Boolean {
        if (removeConfirm != null) {
            removeConfirm = null
            return true
        }
        if (backStack.isNotEmpty()) {
            route = backStack.removeAt(backStack.lastIndex)
            return true
        }
        if (route != DeskRoute.LIBRARY) {
            route = DeskRoute.LIBRARY
            return true
        }
        return false
    }

    // ------------------------------------------------------------------
    // 调整参数（W2 与未来 Stage HUD 同源；锁定守卫在 reducer）
    // ------------------------------------------------------------------

    /**
     * 进程级标记：本次进程内用户是否手动改过任一调整参数（不透明度 / 大小 /
     * 旋转 / 墨色 / 增强开关 / 强度）。普通字段，**不入 StateFlow / JSON**：
     * Stage 跨进入恢复 profile 时，冷启动新实例（false）套用 profile 保存的
     * adjustments（SPEC §5.6 跨会话）；同进程内 W2 / HUD 调过滑块后退出再进
     * Stage（true），[io.github.boulea7.tracespace.spatial.stage.TraceStageRuntime]
     * 派发 `CalibrationRestored(null)` 保留用户最新调整，不被 profile 回退
     * （interaction 问题 6）。[setLocked] / [setVisible] 不属于调整变更，不置位。
     */
    var adjustmentsTouchedInSession: Boolean = false
        private set

    fun setOpacityPercent(percent: Int) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetOpacityPercent(percent))
    }

    fun setScale(scale: Float) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetScale(scale))
    }

    fun setRotationDeg(degrees: Int) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetRotationDeg(degrees))
    }

    fun rotateBy(deltaDegrees: Int) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.RotateBy(deltaDegrees))
    }

    fun setInk(ink: InkColor) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetInk(ink))
    }

    fun setLineArtEnabled(enabled: Boolean) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetLineArtEnabled(enabled))
    }

    fun setLineArtStrength(strength: Int) {
        adjustmentsTouchedInSession = true
        dispatch(TraceIntent.SetLineArtStrength(strength))
    }

    fun setLocked(locked: Boolean) = dispatch(TraceIntent.SetLocked(locked))

    fun setVisible(visible: Boolean) = dispatch(TraceIntent.SetVisible(visible))

    /** 重新标定二次确认成立（W2 按钮 3 秒确认态后调用）。 */
    fun confirmRecalibrate() {
        // 与 reducer 的锁定守卫一致：锁定时重标被拒，也不得删除 profile。
        if (value.adjustments.locked) return
        val referenceId = value.currentId
        dispatch(TraceIntent.RecalibrateConfirmed)
        // SPEC §5.5：确认重标即删除当前 reference 的 profile；下次进 Stage
        // 不再自动恢复旧锚点，三点标定完成后以新 profile 覆盖。
        if (referenceId != null) deleteProfile(referenceId)
    }

    // ------------------------------------------------------------------
    // 标定 profile（profiles.json 内存镜像 + 原子落盘；docs/RUNTIME_WIRING.md §4）
    // ------------------------------------------------------------------

    /** 当前参考的最近一条 profile（含已失效记录；调用方按 isInvalidated 裁决）。 */
    fun profileFor(referenceId: String?): io.github.boulea7.tracespace.core.CalibrationProfile? {
        if (referenceId == null) return null
        return profiles
            .filter { it.referenceId == referenceId }
            .maxByOrNull { it.createdAtEpochMs }
    }

    /**
     * 标定成功：按 referenceId upsert 一条最近 profile（同一参考的旧记录
     * （含失效记录）被替换），并异步原子写 `profiles.json`。
     */
    fun saveCalibrationProfile(profile: io.github.boulea7.tracespace.core.CalibrationProfile) {
        profiles = profiles.filterNot { it.referenceId == profile.referenceId } + profile
        container?.saveProfilesAsync(profiles)
    }

    /**
     * 运行中严格失效（锚点移除 / 移动 / 覆盖丢失）：把该参考的 profile
     * 标记 `invalidatedAt` 并落盘，下次进入 Stage 不自动恢复（SPEC §5.6）。
     * 幂等：已有失效时间或无 profile 时不触发写盘。
     */
    fun markProfileInvalid(referenceId: String, nowMs: Long) {
        val current = profiles.filter { it.referenceId == referenceId }
        if (current.none { !it.isInvalidated }) return
        profiles = profiles.map { if (it.referenceId == referenceId) it.invalidated(nowMs) else it }
        container?.saveProfilesAsync(profiles)
    }

    /** 删除某参考的全部 profile 记录（重标确认 / 参考移除后的闭环）。 */
    fun deleteProfile(referenceId: String) {
        if (profiles.none { it.referenceId == referenceId }) return
        profiles = profiles.filterNot { it.referenceId == referenceId }
        container?.saveProfilesAsync(profiles)
    }

    // ------------------------------------------------------------------
    // Stage 入口结果 / 校准回调（Stage runtime 步骤接入）
    // ------------------------------------------------------------------

    fun reportStageError(error: StageError) {
        stageError = error
    }

    fun dismissStageError() {
        stageError = null
    }

    fun dismissRecovery() {
        recoveryKey = null
    }

    /**
     * Stage 打开成功后的标定开始信号（[TraceActions.launchStage]）。
     *
     * 对已打开状态幂等：W2 控制台常驻「进入 Stage」按钮 / W1·W2 错误条重试
     * 在同一 Stage 已打开时会再次走到这里（`openStage` 对同 id 通常返回
     * Allowed / 聚焦）。重放 `CalibrationStarted` 会产生与
     * `RecalibrateConfirmed` 完全同形的 CALIBRATING/AIM_TL 状态，Stage
     * runtime 的状态收集器会把它误判为重标信号并清空已恢复 / 已完成的
     * 本机 flow。正常关闭路径（PaperStageContent.onDispose 与 LaunchActivity
     * 返回回调）都会派发 `ExitStage` 把 [TraceSessionState.stageOpen] 置 false，
     * 因此首次进入与两次进入之间不受本守卫影响。
     */
    fun onStageOpened() {
        stageError = null
        if (value.stageOpen) return
        dispatch(TraceIntent.CalibrationStarted)
    }

    /** Stage runtime 上报标定失效（下一阶段接线；UI 状态卡已可渲染）。 */
    fun reportCalibrationInvalid(reason: CalibrationError) =
        dispatch(TraceIntent.CalibrationInvalid(reason))

    /**
     * Stage runtime 上报单次取点被拒的短时反馈（3.5 s 窗，见
     * [io.github.boulea7.tracespace.spatial.stage.STAGE_FEEDBACK_WINDOW_MS]）；
     * [error] 为 null 表示反馈窗结束 / 新一次成功推进，HUD 回到步骤引导句。
     */
    fun reportCalibrationFeedback(error: CalibrationError?) =
        dispatch(TraceIntent.CalibrationFeedback(error))

    // ------------------------------------------------------------------
    // 校准页 PNG 渲染 + 分享
    // ------------------------------------------------------------------

    fun renderCalibrationSheet(onResult: (Boolean) -> Unit) {
        val app = container ?: run { onResult(false); return }
        sheetBusy = true
        sheetFailed = false
        app.renderCalibrationSheetAsync { file ->
            sheetBusy = false
            if (file != null) {
                sheetFailed = false
                onResult(true)
            } else {
                sheetFailed = true
                onResult(false)
            }
        }
    }

    fun dismissSheetError() {
        sheetFailed = false
    }

    /**
     * 校准页 PNG 已渲染成功，但分享 / 打开系统 chooser 失败（文件缺失或
     * startActivity 抛异常，onboarding #16 的静默失败路径）：复用
     * [sheetFailed] → CalibrationScreen 的 TraceErrorBanner
     * （copy.sheetRenderFailed）给出可见反馈。
     */
    fun reportSheetShareFailed() {
        sheetFailed = true
    }

    companion object {
        /** 进程级共享：W1 / W2 / Activity 回调共用同一实例。 */
        val shared: TraceSessionController = TraceSessionController()

        /** 固定第二窗口 id（SPEC §6：禁止每次点击 new 容器）。 */
        const val CONSOLE_WINDOW_ID = "tracespace_console"

        /** Stage id（Stage 集成步骤在 app 图中声明同名 Stage）。 */
        const val STAGE_ID = "TracePaperStage"
    }
}
