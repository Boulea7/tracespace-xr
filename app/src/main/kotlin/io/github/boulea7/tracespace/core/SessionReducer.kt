package io.github.boulea7.tracespace.core

/**
 * 应用会话的 reducer 状态机（SPEC §7.1 + §5.4–§5.6）。
 *
 * 纯函数 `reduce(state, intent) -> state`：不持有协程 / Android 类型，
 * 未来的 `TraceSessionController`（StateFlow + IO 加载）只负责把 UI 事件、
 * Stage runtime 回调与存储结果翻译成 [TraceIntent] 并串行 reduce。
 *
 * 关键不变量（均有单测锁定）：
 * - Adjustments 所有变更经 [AdjustmentsRules] clamp；
 * - `locked=true` 时变换 / 颜色 / 增强 / 重标意图被拒，仅隐藏显示与解锁可用；
 * - 标定状态迁移按 SPEC §5.6 允许的边进行，非法迁移为 no-op；
 * - 切换参考 / 移除当前参考会回到 NO_REFERENCE（标定按 referenceId 隔离）。
 */
sealed interface TraceIntent {

    // 语言与设置
    data class SetLanguage(val language: AppLanguage) : TraceIntent
    data class UpdateSettings(val settings: TraceSettings) : TraceIntent

    // 图库
    data class SelectReference(val id: String?) : TraceIntent
    data class AddReference(val item: ReferenceItem) : TraceIntent
    data class RemoveReference(val id: String) : TraceIntent

    // 窗口 / Stage 可见性
    data class SetConsoleOpen(val open: Boolean) : TraceIntent
    data class SetStageOpen(val open: Boolean) : TraceIntent

    // 调整参数（锁定守卫在 reducer 内）
    data class SetOpacityPercent(val percent: Int) : TraceIntent
    data class SetOpacityRatio(val opacity: Float) : TraceIntent
    data class SetScale(val scale: Float) : TraceIntent
    data class SetRotationDeg(val degrees: Int) : TraceIntent
    data class RotateBy(val deltaDegrees: Int) : TraceIntent
    data class SetInk(val ink: InkColor) : TraceIntent
    data class SetLineArtEnabled(val enabled: Boolean) : TraceIntent
    data class SetLineArtStrength(val strength: Int) : TraceIntent
    data class SetLocked(val locked: Boolean) : TraceIntent
    data class SetVisible(val visible: Boolean) : TraceIntent

    // 标定状态机（Stage runtime 回调）
    /** 进入 Stage 并开始三点标定（权限通过后）。 */
    object CalibrationStarted : TraceIntent
    /** 三点流程步骤推进（由 [CalibrationMachine] 结果桥接）。 */
    data class CalibrationStepAdvanced(val step: CalibrationStep) : TraceIntent
    /**
     * 单次取点被拒的短时反馈（[error] 非空）或反馈窗结束清除（null）。
     * 只写反馈字段，不改变标定状态 / 步骤 / marks。
     */
    data class CalibrationFeedback(val error: CalibrationError?) : TraceIntent
    /** 三点完成、frame 构建成功、profile 已保存。 */
    object CalibrationSucceeded : TraceIntent
    /** 头姿中断进入 RECOVERING（frame 保留）。 */
    object CalibrationRecovering : TraceIntent
    /** 姿态 / 平面恢复，回到 CALIBRATED。 */
    object CalibrationRecovered : TraceIntent
    /** 严格失效（锚点移除 / 移动 / 覆盖丢失 / 姿态超时）。 */
    data class CalibrationInvalid(val reason: CalibrationError) : TraceIntent
    /**
     * 跨会话锚点恢复成功。[adjustments] 为 profile 保存的全部调整参数时
     * 一并套用（SPEC §5.6：恢复 frame 与全部调整）；null 表示仅恢复状态
     * （测试 / 旧调用方），当前调整保留。
     */
    data class CalibrationRestored(val adjustments: Adjustments? = null) : TraceIntent
    /** 重新标定二次确认成立：清标定回第 1 步，调整参数保留。 */
    object RecalibrateConfirmed : TraceIntent
    /** 退出 Stage（进行中的标定放弃；已完成状态保留）。 */
    object ExitStage : TraceIntent
}

object TraceSessionReducer {

    fun reduce(state: TraceSessionState, intent: TraceIntent): TraceSessionState = when (intent) {
        is TraceIntent.SetLanguage -> state.copy(
            language = intent.language,
            settings = state.settings.copy(language = intent.language),
            // 不把 LANGUAGE_SWITCHED 写入持久状态行：语言确认是一次性轻提示，
            // 由控制器 noticeToken 驱动短时 Toast；这里保留当前状态键，
            // 底部状态条 / W2 状态卡会以新语言重新解析同一句状态。
        )

        is TraceIntent.UpdateSettings -> state.copy(
            settings = intent.settings.normalized(),
            language = intent.settings.language,
        )

        is TraceIntent.SelectReference -> selectReference(state, intent.id)

        is TraceIntent.AddReference -> {
            val items = Library.upsertImported(state.references, intent.item)
            state.copy(
                references = items,
                currentId = intent.item.id,
                calibrationStatus = CalibrationStatus.NO_REFERENCE,
                calibrationStep = CalibrationStep.AIM_TL,
                invalidReason = null,
                statusKey = TraceStatusKey.READY,
                statusArg = null,
            )
        }

        is TraceIntent.RemoveReference -> removeReference(state, intent.id)

        is TraceIntent.SetConsoleOpen -> state.copy(consoleOpen = intent.open)

        is TraceIntent.SetStageOpen -> state.copy(stageOpen = intent.open)

        // ---- 调整参数：锁定守卫 ----
        is TraceIntent.SetOpacityPercent ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withOpacityPercent(state.adjustments, intent.percent),
            )

        is TraceIntent.SetOpacityRatio ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withOpacity(state.adjustments, intent.opacity),
            )

        is TraceIntent.SetScale ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withScale(state.adjustments, intent.scale),
            )

        is TraceIntent.SetRotationDeg ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withRotation(state.adjustments, intent.degrees),
            )

        is TraceIntent.RotateBy ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.rotate(state.adjustments, intent.deltaDegrees),
            )

        is TraceIntent.SetInk ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withInk(state.adjustments, intent.ink),
            )

        is TraceIntent.SetLineArtEnabled ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withLineArtEnabled(state.adjustments, intent.enabled),
            )

        is TraceIntent.SetLineArtStrength ->
            if (state.adjustments.locked) state else state.copy(
                adjustments = AdjustmentsRules.withLineArtStrength(state.adjustments, intent.strength),
            )

        // 锁定本身与隐藏 / 显示在锁定后仍可用（SPEC §5.5）。
        is TraceIntent.SetLocked -> state.copy(
            adjustments = AdjustmentsRules.withLocked(state.adjustments, intent.locked),
            statusKey = if (intent.locked) TraceStatusKey.LOCKED_HINT else state.statusKey,
        )

        is TraceIntent.SetVisible -> state.copy(
            adjustments = AdjustmentsRules.withVisible(state.adjustments, intent.visible),
        )

        // ---- 标定状态机 ----
        TraceIntent.CalibrationStarted -> state.copy(
            stageOpen = true,
            calibrationStatus = CalibrationStatus.CALIBRATING,
            calibrationStep = CalibrationStep.AIM_TL,
            invalidReason = null,
            calibFeedback = null,
            statusKey = CalibrationStep.AIM_TL.guideKey,
            statusArg = CalibrationStep.AIM_TL.cornerIndex,
        )

        is TraceIntent.CalibrationFeedback -> state.copy(
            calibFeedback = intent.error,
            calibFeedbackSeq = state.calibFeedbackSeq + 1L,
        )

        is TraceIntent.CalibrationStepAdvanced -> state.copy(
            calibrationStep = intent.step,
            calibFeedback = null,
            statusKey = intent.step.guideKey,
            statusArg = intent.step.cornerIndex,
        )

        TraceIntent.CalibrationSucceeded -> state.copy(
            calibrationStatus = CalibrationStatus.CALIBRATED,
            calibrationStep = CalibrationStep.DONE,
            invalidReason = null,
            calibFeedback = null,
            statusKey = TraceStatusKey.CALIB_DONE,
            statusArg = null,
        )

        TraceIntent.CalibrationRecovering ->
            if (state.calibrationStatus == CalibrationStatus.CALIBRATED ||
                state.calibrationStatus == CalibrationStatus.RESTORED
            ) {
                state.copy(
                    calibrationStatus = CalibrationStatus.RECOVERING,
                    statusKey = TraceStatusKey.RECOVERING,
                    statusArg = null,
                )
            } else {
                state
            }

        TraceIntent.CalibrationRecovered ->
            if (state.calibrationStatus == CalibrationStatus.RECOVERING) {
                state.copy(
                    calibrationStatus = CalibrationStatus.CALIBRATED,
                    statusKey = TraceStatusKey.CALIB_DONE,
                    statusArg = null,
                )
            } else {
                state
            }

        is TraceIntent.CalibrationInvalid -> state.copy(
            calibrationStatus = CalibrationStatus.INVALID,
            invalidReason = intent.reason,
            calibFeedback = null,
            statusKey = intent.reason.key,
            statusArg = null,
        )

        is TraceIntent.CalibrationRestored -> state.copy(
            calibrationStatus = CalibrationStatus.RESTORED,
            calibrationStep = CalibrationStep.DONE,
            invalidReason = null,
            calibFeedback = null,
            statusKey = TraceStatusKey.RESTORED,
            statusArg = null,
            // 恢复 profile 时套用保存的全部调整（经 normalized 保证不变量）；
            // 锁定 / 隐藏状态也按保存值恢复，用户可在 Stage 内用 L / H 或 W2 改回。
            adjustments = intent.adjustments?.let { AdjustmentsRules.normalized(it) }
                ?: state.adjustments,
        )

        TraceIntent.RecalibrateConfirmed ->
            if (state.adjustments.locked) {
                state // 锁定时重标控件禁用（SPEC §5.5）
            } else {
                state.copy(
                    calibrationStatus = CalibrationStatus.CALIBRATING,
                    calibrationStep = CalibrationStep.AIM_TL,
                    invalidReason = null,
                    calibFeedback = null,
                    statusKey = CalibrationStep.AIM_TL.guideKey,
                    statusArg = CalibrationStep.AIM_TL.cornerIndex,
                )
                // adjustments 原样保留（透明度 / 颜色 / 增强等不重置）。
            }

        TraceIntent.ExitStage -> {
            val midCalibration = state.calibrationStatus == CalibrationStatus.CALIBRATING
            state.copy(
                stageOpen = false,
                calibrationStatus = if (midCalibration) CalibrationStatus.NO_REFERENCE else state.calibrationStatus,
                calibrationStep = if (midCalibration) CalibrationStep.AIM_TL else state.calibrationStep,
                invalidReason = if (midCalibration) null else state.invalidReason,
                calibFeedback = null,
                statusKey = if (midCalibration) TraceStatusKey.READY else state.statusKey,
                statusArg = if (midCalibration) null else state.statusArg,
            )
        }
    }

    private fun selectReference(state: TraceSessionState, id: String?): TraceSessionState {
        if (id != null && state.references.none { it.id == id }) return state
        if (id == state.currentId) return state
        return state.copy(
            currentId = id,
            calibrationStatus = CalibrationStatus.NO_REFERENCE,
            calibrationStep = CalibrationStep.AIM_TL,
            invalidReason = null,
            statusKey = TraceStatusKey.READY,
            statusArg = null,
        )
    }

    private fun removeReference(state: TraceSessionState, id: String): TraceSessionState {
        val target = state.references.firstOrNull { it.id == id } ?: return state
        if (target.isBundled) return state // 内置 16 张不可删
        val remaining = Library.remove(state.references, id)
        val wasCurrent = state.currentId == id
        val newCurrentId = if (wasCurrent) Library.fallbackCurrentId(remaining, id) else state.currentId
        return state.copy(
            references = remaining,
            currentId = newCurrentId,
            calibrationStatus = if (wasCurrent) CalibrationStatus.NO_REFERENCE else state.calibrationStatus,
            calibrationStep = if (wasCurrent) CalibrationStep.AIM_TL else state.calibrationStep,
            invalidReason = if (wasCurrent) null else state.invalidReason,
            statusKey = if (wasCurrent) TraceStatusKey.READY else state.statusKey,
            statusArg = if (wasCurrent) null else state.statusArg,
        )
    }
}
