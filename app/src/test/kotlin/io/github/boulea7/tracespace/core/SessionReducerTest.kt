package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReducerTest {

    private val reducer = TraceSessionReducer

    @Test
    fun initialStateSeedsSixteenBundledAndGinkgoCurrent() {
        val state = TraceSessionState.initial()
        assertEquals(16, state.references.size)
        assertEquals(BundledLineArt.DEFAULT_ID, state.currentId)
        assertEquals("leaf-ginkgo", state.current?.id)
        assertEquals(AppLanguage.ZH_CN, state.language)
        assertEquals(CalibrationStatus.NO_REFERENCE, state.calibrationStatus)
        assertEquals(0.62f, state.adjustments.opacity, 1e-6f)
    }

    @Test
    fun languageSwitchUpdatesStateAndSettings() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.SetLanguage(AppLanguage.EN_US))
        assertEquals(AppLanguage.EN_US, state.language)
        assertEquals(AppLanguage.EN_US, state.settings.language)
        // 语言切换不占用持久状态行：初始 READY 键保留，一次性提示走 noticeToken。
        assertEquals(TraceStatusKey.READY, state.statusKey)
        state = reducer.reduce(state, TraceIntent.SetLanguage(AppLanguage.ZH_CN))
        assertEquals(AppLanguage.ZH_CN, state.language)
        assertEquals(TraceStatusKey.READY, state.statusKey)
    }

    @Test
    fun adjustmentIntentsClampAtDomainBoundary() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.SetOpacityPercent(150))
        assertEquals(1f, state.adjustments.opacity, 1e-9f)
        state = reducer.reduce(state, TraceIntent.SetOpacityPercent(-20))
        assertEquals(0f, state.adjustments.opacity, 1e-9f)
        state = reducer.reduce(state, TraceIntent.SetOpacityPercent(62))
        assertEquals(0.62f, state.adjustments.opacity, 1e-6f)

        state = reducer.reduce(state, TraceIntent.SetScale(9f))
        assertEquals(2f, state.adjustments.scale, 1e-9f)
        state = reducer.reduce(state, TraceIntent.SetScale(0.01f))
        assertEquals(0.25f, state.adjustments.scale, 1e-9f)

        state = reducer.reduce(state, TraceIntent.SetRotationDeg(999))
        assertEquals(180, state.adjustments.rotationDeg)
        // 180° 再 +1° 按无限旋转规范化回绕到等价区间：181° ≡ -179°。
        state = reducer.reduce(state, TraceIntent.RotateBy(1))
        assertEquals(-179, state.adjustments.rotationDeg)
        state = reducer.reduce(state, TraceIntent.SetLineArtStrength(200))
        assertEquals(100, state.adjustments.lineArtStrength)
        state = reducer.reduce(state, TraceIntent.SetInk(InkColor.VERMILION))
        assertEquals(InkColor.VERMILION, state.adjustments.ink)
        state = reducer.reduce(state, TraceIntent.SetLineArtEnabled(true))
        assertTrue(state.adjustments.lineArtEnabled)
    }

    @Test
    fun lockRejectsTransformsButAllowsHideAndUnlock() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.SetOpacityPercent(30))
        assertEquals(0.30f, state.adjustments.opacity, 1e-6f)

        state = reducer.reduce(state, TraceIntent.SetLocked(true))
        assertTrue(state.adjustments.locked)
        assertEquals(TraceStatusKey.LOCKED_HINT, state.statusKey)

        // 锁定后所有变换 / 颜色 / 增强被拒，状态不变。
        val locked = state
        state = reducer.reduce(state, TraceIntent.SetOpacityPercent(10))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.SetScale(0.5f))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.SetRotationDeg(90))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.RotateBy(5))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.SetInk(InkColor.JADE))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.SetLineArtEnabled(true))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.SetLineArtStrength(80))
        assertEquals(locked, state)
        state = reducer.reduce(state, TraceIntent.RecalibrateConfirmed)
        assertEquals(locked, state)

        // 隐藏 / 显示与解锁仍可用。
        state = reducer.reduce(state, TraceIntent.SetVisible(false))
        assertFalse(state.adjustments.visible)
        assertTrue(state.adjustments.locked)
        state = reducer.reduce(state, TraceIntent.SetLocked(false))
        assertFalse(state.adjustments.locked)
        // 解锁后重标可进入第 1 步，且调整参数保留。
        state = reducer.reduce(state, TraceIntent.RecalibrateConfirmed)
        assertEquals(CalibrationStatus.CALIBRATING, state.calibrationStatus)
        assertEquals(CalibrationStep.AIM_TL, state.calibrationStep)
        assertEquals(0.30f, state.adjustments.opacity, 1e-6f)
        assertFalse(state.adjustments.visible) // 隐藏状态也保留
    }

    @Test
    fun referenceSelectionAndImportRemovalLifecycle() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.SelectReference("koi"))
        assertEquals("koi", state.currentId)
        assertEquals(CalibrationStatus.NO_REFERENCE, state.calibrationStatus)

        // 未知 id 不改变状态。
        state = reducer.reduce(state, TraceIntent.SelectReference("does-not-exist"))
        assertEquals("koi", state.currentId)

        val imported = ReferenceItem(
            id = "imp-42", displayName = "导入图", sourceKind = SourceKind.SAF,
            storedFile = "references/imp-42.jpg", addedAtEpochMs = 1L,
        )
        state = reducer.reduce(state, TraceIntent.AddReference(imported))
        assertEquals(17, state.references.size)
        assertEquals("imp-42", state.currentId)

        // 移除当前导入图 → 回退默认银杏。
        state = reducer.reduce(state, TraceIntent.RemoveReference("imp-42"))
        assertEquals(16, state.references.size)
        assertEquals(BundledLineArt.DEFAULT_ID, state.currentId)

        // 内置图不可删。
        val before = state
        state = reducer.reduce(state, TraceIntent.RemoveReference(BundledLineArt.DEFAULT_ID))
        assertEquals(before, state)
        assertEquals(16, state.references.size)
    }

    @Test
    fun calibrationHappyPathAndRecoveryTransitions() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.CalibrationStarted)
        assertTrue(state.stageOpen)
        assertEquals(CalibrationStatus.CALIBRATING, state.calibrationStatus)
        assertEquals(CalibrationStep.AIM_TL, state.calibrationStep)
        assertEquals(0, state.statusArg)

        state = reducer.reduce(state, TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TR))
        assertEquals(CalibrationStep.AIM_TR, state.calibrationStep)
        assertEquals(1, state.statusArg)
        state = reducer.reduce(state, TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_BL))
        assertEquals(2, state.statusArg)

        state = reducer.reduce(state, TraceIntent.CalibrationSucceeded)
        assertEquals(CalibrationStatus.CALIBRATED, state.calibrationStatus)
        assertEquals(CalibrationStep.DONE, state.calibrationStep)
        assertNull(state.invalidReason)

        state = reducer.reduce(state, TraceIntent.CalibrationRecovering)
        assertEquals(CalibrationStatus.RECOVERING, state.calibrationStatus)
        assertEquals(TraceStatusKey.RECOVERING, state.statusKey)

        state = reducer.reduce(state, TraceIntent.CalibrationRecovered)
        assertEquals(CalibrationStatus.CALIBRATED, state.calibrationStatus)

        state = reducer.reduce(state, TraceIntent.CalibrationInvalid(CalibrationError.ANCHOR_MOVED))
        assertEquals(CalibrationStatus.INVALID, state.calibrationStatus)
        assertEquals(CalibrationError.ANCHOR_MOVED, state.invalidReason)
        assertEquals(TraceStatusKey.INVALID_ANCHOR_MOVED, state.statusKey)

        // 重新开始标定。
        state = reducer.reduce(state, TraceIntent.CalibrationStarted)
        assertEquals(CalibrationStatus.CALIBRATING, state.calibrationStatus)
        assertNull(state.invalidReason)
    }

    @Test
    fun recoveryAndRestoreGuards() {
        // 非 CALIBRATED/RESTORED 状态下 Recovering 为 no-op。
        val initial = TraceSessionState.initial()
        assertEquals(initial, TraceSessionReducer.reduce(initial, TraceIntent.CalibrationRecovering))

        var restored = TraceSessionState.initial().copy(calibrationStatus = CalibrationStatus.RESTORED)
        restored = reducer.reduce(restored, TraceIntent.CalibrationRecovering)
        assertEquals(CalibrationStatus.RECOVERING, restored.calibrationStatus)

        // 跨会话恢复（无 adjustments 载荷：当前调整保留）。
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.CalibrationRestored())
        assertEquals(CalibrationStatus.RESTORED, state.calibrationStatus)
        assertEquals(CalibrationStep.DONE, state.calibrationStep)
        assertTrue(state.overlayStatusAllowsRender)
        assertEquals(Adjustments(), state.adjustments)

        // 跨会话恢复携带 profile 保存的全部调整时一并套用（经 clamp 规范化）。
        val savedAdjustments = Adjustments(
            opacity = 0.42f,
            scale = 1.35f,
            rotationDeg = -12,
            ink = InkColor.VERMILION,
            lineArtEnabled = true,
            lineArtStrength = 64,
            locked = false,
            visible = true,
        )
        state = reducer.reduce(state, TraceIntent.CalibrationRestored(savedAdjustments))
        assertEquals(CalibrationStatus.RESTORED, state.calibrationStatus)
        assertEquals(0.42f, state.adjustments.opacity, 1e-6f)
        assertEquals(1.35f, state.adjustments.scale, 1e-6f)
        assertEquals(-12, state.adjustments.rotationDeg)
        assertEquals(InkColor.VERMILION, state.adjustments.ink)
        assertTrue(state.adjustments.lineArtEnabled)
        assertEquals(64, state.adjustments.lineArtStrength)

        // 非法保存值经 normalized 钳制，不破坏不变量。
        val weirdSaved = Adjustments(opacity = 9f, scale = 0.01f, rotationDeg = 999, lineArtStrength = 999)
        state = reducer.reduce(state, TraceIntent.CalibrationRestored(weirdSaved))
        assertEquals(1f, state.adjustments.opacity, 1e-6f)
        assertEquals(AdjustmentLimits.SCALE_MIN, state.adjustments.scale, 1e-6f)
        assertEquals(AdjustmentLimits.ROTATION_MAX_DEG, state.adjustments.rotationDeg)
        assertEquals(AdjustmentLimits.STRENGTH_MAX, state.adjustments.lineArtStrength)

        // INVALID 状态不允许渲染。
        state = reducer.reduce(state, TraceIntent.CalibrationInvalid(CalibrationError.POSE_LOST))
        assertFalse(state.overlayStatusAllowsRender)
    }

    @Test
    fun exitStageDropsMidCalibrationButKeepsCompleted() {
        var mid = TraceSessionState.initial()
        mid = reducer.reduce(mid, TraceIntent.CalibrationStarted)
        mid = reducer.reduce(mid, TraceIntent.ExitStage)
        assertFalse(mid.stageOpen)
        assertEquals(CalibrationStatus.NO_REFERENCE, mid.calibrationStatus)

        var done = TraceSessionState.initial()
        done = reducer.reduce(done, TraceIntent.CalibrationStarted)
        done = reducer.reduce(done, TraceIntent.CalibrationSucceeded)
        done = reducer.reduce(done, TraceIntent.ExitStage)
        assertFalse(done.stageOpen)
        assertEquals(CalibrationStatus.CALIBRATED, done.calibrationStatus)
    }

    @Test
    fun consoleAndSettingsIntents() {
        var state = TraceSessionState.initial()
        state = reducer.reduce(state, TraceIntent.SetConsoleOpen(true))
        assertTrue(state.consoleOpen)
        state = reducer.reduce(state, TraceIntent.UpdateSettings(TraceSettings(largeFont = true, reduceMotion = true)))
        assertTrue(state.settings.largeFont)
        assertTrue(state.settings.reduceMotion)
        // 非法设置值经 normalized 钳制。
        val weird = TraceSettings(defaultOpacity = 9f, defaultLineArtStrength = 999)
        state = reducer.reduce(state, TraceIntent.UpdateSettings(weird))
        assertEquals(1f, state.settings.defaultOpacity, 1e-9f)
        assertEquals(100, state.settings.defaultLineArtStrength)
    }

    @Test
    fun statusKeyForEveryInvalidReasonIsStable() {
        CalibrationError.entries.forEach { reason ->
            val s = reducer.reduce(TraceSessionState.initial(), TraceIntent.CalibrationInvalid(reason))
            assertEquals(reason.key, s.statusKey)
            assertNotNull(TraceStatusKey.ALL_ERROR_KEYS.contains(reason.key))
        }
    }
}
