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
     * (status CALIBRATING, first corner AIM_TL) then advanced to
     * [CalibrationStep.AIM_TR] — aim at the paper's top-right corner
     * (「请将准星对准纸面或墙面的右上角。」), corner progress 1/3 with the
     * top-right guide dot active. Driven by the same intents the Stage
     * runtime bridges from [io.github.boulea7.tracespace.core.CalibrationMachine].
     */
    fun calibrationMidStepController(): TraceSessionController {
        val controller = TraceSessionController()
        controller.dispatch(TraceIntent.CalibrationStarted)
        controller.dispatch(TraceIntent.CalibrationStepAdvanced(CalibrationStep.AIM_TR))
        return controller
    }

    /**
     * W2 adjustment console with a lively real sample configuration so every
     * control shows a non-default value: opacity 72%, scale 115%, rotation
     * -12°, vermilion ink swatch selected, line-art edge extraction on with
     * strength 64%. All set through the controller's public setters (which
     * run the locked-guarded reducer and clamp rules).
     */
    fun consoleAdjustedController(): TraceSessionController {
        val controller = TraceSessionController()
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
    //    renders the exact Stage HUD tree whose card is 556 dp max width
    //    (TraceTokens.StageHudWidth) with the 120 dp reticle.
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
}
