package io.github.boulea7.tracespace.screenshot

import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.state.TraceSessionController

/**
 * Sample-state builders for the JVM store screenshots of TraceSpace.
 *
 * Every frame is driven through the app's own [TraceSessionController] and the
 * pure-Kotlin `TraceSessionReducer` intents — the same state path the
 * production W1 library window, W2 console and Stage HUD share. A bare
 * controller is never attached to `TraceAppContainer`, so persistence /
 * SharedPreferences-style IO is a safe no-op; the initial state already seeds
 * the authoritative 16 bundled Compose line-art catalog with the ginkgo
 * selected (`TraceSessionState.initial()`). UI action callbacks in the test
 * hosts are empty lambdas (or a real [io.github.boulea7.tracespace.ui.TraceActions]
 * with a null SpatialNavigator, whose platform calls are null-safe).
 */
object StoreScreenFixtures {

    /**
     * W1 library window: the true first-run frame — Simplified Chinese
     * default, all 16 bundled vector line arts in the adaptive grid, ginkgo
     * selected with the Jade check badge, default adjustments in the dock
     * summary. For the English frame the language goes through the real
     * `SetLanguage` reducer intent directly (the same transition
     * `toggleLanguage()` dispatches), without bumping the one-shot language
     * toast token so the store frame stays on the settled English UI.
     */
    fun libraryController(locale: AppLanguage = AppLanguage.ZH_CN): TraceSessionController {
        val controller = TraceSessionController()
        if (locale == AppLanguage.EN_US) {
            controller.dispatch(TraceIntent.SetLanguage(AppLanguage.EN_US))
        }
        return controller
    }

    /**
     * Three-point calibration flow at its MIDDLE step: calibration started
     * (status CALIBRATING, first corner AIM_TL = 角点 1/3) then advanced to
     * [CalibrationStep.AIM_TR] — aim at the paper's top-right corner
     * (「请将准星对准纸面或墙面的右上角。」), so the 1-based progress reads
     * 角点 2/3 (AIM_TR = 第 2 点) with the top-right guide dot active.
     * Driven by the same intents the Stage runtime bridges from
     * [io.github.boulea7.tracespace.core.CalibrationMachine].
     *
     * The English variant renders the same AIM_TR frame in EN_US so the
     * three-button HUD row (Retake corners / Console / Exit stage) is covered
     * by the screenshot gate against label clipping / ellipsis.
     */
    fun calibrationMidStepController(
        locale: AppLanguage = AppLanguage.ZH_CN,
    ): TraceSessionController {
        val controller = TraceSessionController()
        if (locale == AppLanguage.EN_US) {
            controller.dispatch(TraceIntent.SetLanguage(AppLanguage.EN_US))
        }
        controller.dispatch(TraceIntent.CalibrationStarted)
        controller.dispatch(TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TR))
        return controller
    }

    /**
     * Completed calibration frame (status CALIBRATED, step DONE): the HUD
     * shows the post-calibration action row (Recalibrate / Console / Exit
     * stage) whose English labels previously overflowed the fixed 556 dp card.
     * The English variant is the clipping-regression frame; the Chinese default
     * documents the settled completed HUD.
     */
    fun calibratedController(
        locale: AppLanguage = AppLanguage.ZH_CN,
    ): TraceSessionController {
        val controller = TraceSessionController()
        if (locale == AppLanguage.EN_US) {
            controller.dispatch(TraceIntent.SetLanguage(AppLanguage.EN_US))
        }
        controller.dispatch(TraceIntent.CalibrationStarted)
        controller.dispatch(TraceIntent.CalibrationSucceeded)
        return controller
    }

    /**
     * W2 adjustment console with a lively real sample configuration so every
     * control shows a non-default value: opacity 72%, scale 115%, rotation
     * -12°, vermilion ink swatch selected, line-art edge extraction on with
     * strength 64%. All set through the controller's public setters (which
     * run the locked-guarded reducer and clamp rules).
     *
     * The reference is the seeded ginkgo and the three-point flow has just
     * started ([TraceIntent.CalibrationStarted], step AIM_TL / 1-based
     * 角点 1/3), so the status card badge reads「三点标定中」instead of the
     * first-run「待标定」state — the configured transforms are being adjusted
     * against a reference whose calibration is in progress, matching the
     * store narrative (pick → calibrate → adjust → trace).
     */
    fun consoleAdjustedController(): TraceSessionController {
        val controller = TraceSessionController()
        controller.dispatch(TraceIntent.CalibrationStarted)
        controller.setOpacityPercent(OPACITY_PERCENT)
        controller.setScale(SCALE)
        controller.setRotationDeg(ROTATION_DEG)
        controller.setInk(InkColor.VERMILION)
        controller.setLineArtEnabled(true)
        controller.setLineArtStrength(LINE_ART_STRENGTH)
        return controller
    }

    /**
     * Locked state: the same adjusted configuration, then the real lock
     * intent. The reducer keeps the adjustments (lock never resets them) and
     * switches the status key to the locked hint; the console renders the
     * amber lock banner and disables every transform / color / enhancement /
     * recalibrate control while Hide and Unlock stay available.
     */
    fun consoleLockedController(): TraceSessionController {
        val controller = consoleAdjustedController()
        controller.setLocked(true)
        return controller
    }

    const val OPACITY_PERCENT = 72
    const val SCALE = 1.15f
    const val ROTATION_DEG = -12
    const val LINE_ART_STRENGTH = 64

    // Panel / frame sizes read from code, at xhdpi (density 2.0 -> dp sizes
    // render at 2x pixels in the PNG IHDR):
    //  - W1 MainPlanarWindow: AndroidManifest meta-data
    //    pico.spatial.windowcontainer.defaultsize = "1120x820" dp and
    //    TraceTokens.MainWindowDefaultWidth/Height = 1120/820 dp.
    //  - W2 console: TraceTokens.ConsoleWidth/Height = 620/720 dp
    //    (TraceApp WindowContainerSize).
    //  - The TracePaperStage is a Full-Space Immersion with no fixed panel
    //    size; the store frame uses the canonical 1120x820 dp framing and
    //    renders the exact Stage HUD card tree (StageCalibrationContent)
    //    whose card is fixed 556 dp wide (TraceTokens.StageHudWidth); the
    //    3D reticle / paper entities are hosted by StageScene on device.
    const val MAIN_QUALIFIERS = "w1120dp-h820dp-xhdpi"
    const val CONSOLE_QUALIFIERS = "w620dp-h720dp-xhdpi"
    const val STAGE_QUALIFIERS = "w1120dp-h820dp-xhdpi"

    /**
     * Scroll offset (px at xhdpi) for the console frame that frames the
     * opacity / scale / rotation sliders together with the ink-color swatch
     * row, line-art strength and the visibility/lock/recalibrate actions
     * below the fold of the 620x720 dp default window. Tuned against the
     * rendered PNG and clamped by the real scroll state to the content max.
     */
    const val CONSOLE_INK_SCROLL_PX = 668

    /**
     * Scroll offset (px at xhdpi) for the locked frame. The locked state adds
     * the ~95 px amber lock banner inside the adjustments card, which pushes
     * the third (rotation) slider past the scroll viewport bottom at offset 0
     * (its track and the −/＋ buttons were clipped in the original frame).
     *
     * Tuned against the rendered 1240x1440 PNG with 1 px Pillow geometry
     * measurements (scroll viewport clip is y∈[48,1392], i.e. inside the
     * 24 dp window padding): the title bar is cleanly scrolled off, the full
     * calibration status card (「三点标定中」badge + 角点 1/3 + short
     *「参考图已锁定」message) sits with a comfortable top inset, the amber
     * banner and all three disabled slider rows (including the muted value
     * readings) are fully visible, and the frame ends at the「线稿颜色」
     * section label (glyph bottom ≈ y1371, 69 physical px above the PNG
     * bottom / 21 px above the scroll fold) — the P3-17 breathing ask is
     * met in the artifact.
     *
     * The review hint to try 150-180 was measured and rejected: the five
     * 60 dp swatch circles start only ~24 content px below the label
     * (swatch-row content top ≈ 1480). At offset 168 their arcs land at
     * PNG y≈1359-1391 and are hard-clipped by the y=1392 fold (red/blue/
     * jade pixels confirmed at the clip row). Offsets ≤ 136 keep the whole
     * swatch row below the fold; 132 is the proven committed seam and is
     * reproduced with the Item 1/4 copy updates. The swatch + action seam is
     * covered by the dedicated [CONSOLE_LOCKED_ACTIONS_SCROLL_PX] frame.
     */
    const val CONSOLE_LOCKED_SCROLL_PX = 132

    /**
     * Scroll offset (px at xhdpi) for the dedicated locked-actions seam frame
     * (`real-console-locked-actions-zh.png`). It frames the lower region of
     * the locked sample: the disabled five-color swatch row (vermilion
     * selected with the Jade ring) and the FlowRow with 隐藏参考图 / 解锁
     * (both stay enabled) / 重新标定 (disabled, muted) — the detail-7
     * dual-frame slot.
     *
     * Derived from pixel geometry against the clean non-locked ink frame
     * ([CONSOLE_INK_SCROLL_PX] = 668, whose action buttons end at PNG y≈1375
     * with the fold crossing blank card space): the locked tree inserts the
     * ~95 px amber banner plus one 32 px spacing gap (~127 px total shift)
     * above this region, so the action-row button bottoms sit at content
     * y≈2120. Offset 792 places those bottoms at PNG y≈1376 (same clean
     * seam as the ink frame) while the amber banner bottom (content y≈780)
     * lands at PNG y≈36, fully scrolled above the y=48 top clip — no
     * half-cut banner sliver at the top. The real scroll state clamps the
     * initial offset to the content max (≈878 px for this tree), so 792 is
     * honoured; the rendered PNG is Read back to confirm both folds are clean
     * (glass P2-6).
     */
    const val CONSOLE_LOCKED_ACTIONS_SCROLL_PX = 792
}
