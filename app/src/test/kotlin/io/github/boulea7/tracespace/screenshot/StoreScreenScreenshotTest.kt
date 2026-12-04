package io.github.boulea7.tracespace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.i18n.TraceCopy
import io.github.boulea7.tracespace.i18n.TraceI18n
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.PermissionRationaleOverlay
import io.github.boulea7.tracespace.ui.TraceActions
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.console.ConsoleContent
import io.github.boulea7.tracespace.ui.desk.CalibrationScreen
import io.github.boulea7.tracespace.ui.desk.TraceDeskContent
import io.github.boulea7.tracespace.ui.onboarding.OnboardingGuideOverlay
import io.github.boulea7.tracespace.ui.stage.StageCalibrationContent
import io.github.boulea7.tracespace.ui.stage.StageRecalibrateButton
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream

/**
 * Renders TraceSpace's REAL Compose window content on the JVM (Robolectric
 * NATIVE graphics + Roborazzi) and writes the store screenshots to the
 * directory in the `store.screens.dir` system property (set by the Gradle
 * test tasks):
 *
 *   real-library-zh.png          W1 MainPlanarWindow 1120x820dp, Chinese
 *                                default first frame: all 16 bundled vector
 *                                line-art thumbnails in the adaptive grid,
 *                                ginkgo selected, current-reference dock +
 *                                bottom status pill
 *   real-library-en.png          same W1 window in English locale
 *   real-calibration-step-zh.png TracePaperStage HUD card at the middle step of
 *                                the three-point flow (AIM_TR / top-right,
 *                                角点 2/3 in the 1-based corner count,
 *                                CALIBRATING) with the countdown /
 *                                mark-now / retake actions and the bilingual
 *                                mark hint. The 3D reticle and paper entities
 *                                live in StageScene (Spatial host, not rendered
 *                                on the JVM); this frame renders the exact
 *                                StageCalibrationContent card tree.
 *   real-calibration-step-en.png  same AIM_TR middle step in EN_US: guards the
 *                                three-button row (Retake corners / Console /
 *                                Exit stage) against English label clipping.
 *   real-calibrated-en.png        completed CALIBRATED HUD in EN_US with the
 *                                post-calibration row (Recalibrate / Console /
 *                                Exit stage), the row where the long English
 *                                console label used to be clipped; Item 1 adds
 *                                the shared CornerGuide to the status row and
 *                                the quick-adjust section (five ink swatches +
 *                                hide/lock/rotation −/＋ icon buttons).
 *   real-stage-recal-arm-zh.png   the extracted StageRecalibrateButton in its
 *                                3-second armed state (DANGER tone,
 *                                「再点一次确认清除当前标定」) inside a 556 dp
 *                                HUD-width card; guards the armed label.
 *   real-console-adjusted-zh.png W2 console 620x720dp with opacity 72% /
 *                                scale 115% / rotation -12° and the top of
 *                                the adjustment card
 *   real-console-ink-zh.png      same W2 scrolled to the five ink swatches
 *                                (vermilion selected), line-art strength 64%
 *                                and the visibility/lock/recalibrate actions
 *   real-console-locked-zh.png   W2 in the locked state: amber lock hint and
 *                                disabled transform/color/enhancement controls
 *   real-console-locked-actions-zh.png
 *                                Same locked sample scrolled to the color/actions
 *                                seam: the disabled five-color swatch row and
 *                                the FlowRow with 隐藏参考图 / 解锁 / 重新标定
 *                                (Unlock stays enabled) for the detail-7
 *                                dual-frame slot.
 *   real-permission-rationale-zh.png / -en.png
 *                                First-calibration in-app permission rationale
 *                                overlay (Why Spatial Data permission? /
 *                                为什么需要空间数据权限？) with the finalized
 *                                privacy wording and 暂不/继续 (Not now/Continue)
 *                                actions, rendered directly from the real
 *                                PermissionRationaleOverlay tree.
 *
 * The Spatial SDK panel/scene hosts (`DefaultWindowContainer` /
 * `WindowContainer` / `Stage`, `PicoTheme`, navigator / haptic / audio
 * CompositionLocals) are intentionally not rendered: the tests target the
 * extracted internal content composables ([TraceDeskContent],
 * [StageCalibrationContent], [ConsoleContent]) which are the exact trees
 * inside the Spatial panels; production call sites in `TraceApp.kt`,
 * `TraceDeskRoot.kt`, `PaperStageScreen.kt` and `ConsoleWindow.kt` behave
 * unchanged. Sample state comes from [StoreScreenFixtures] through the real
 * controller / reducer; every action callback is an empty lambda or a real
 * [TraceActions] with a null navigator. Run via
 * `./gradlew :app:recordStoreScreens` to write directly into store/screens/.
 */
@RunWith(RobolectricTestRunner::class)
class StoreScreenScreenshotTest {

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realLibraryChinese() {
        val controller = StoreScreenFixtures.libraryController(AppLanguage.ZH_CN)
        captureStorePng("real-library-zh.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realLibraryEnglish() {
        val controller = StoreScreenFixtures.libraryController(AppLanguage.EN_US)
        captureStorePng("real-library-en.png") { DeskCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.STAGE_QUALIFIERS, application = Application::class)
    fun realCalibrationMidStepChinese() {
        val controller = StoreScreenFixtures.calibrationMidStepController()
        captureStorePng("real-calibration-step-zh.png") { StageCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.STAGE_QUALIFIERS, application = Application::class)
    fun realCalibrationMidStepEnglish() {
        val controller = StoreScreenFixtures.calibrationMidStepController(AppLanguage.EN_US)
        captureStorePng("real-calibration-step-en.png") { StageCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.STAGE_QUALIFIERS, application = Application::class)
    fun realCalibratedEnglish() {
        val controller = StoreScreenFixtures.calibratedController(AppLanguage.EN_US)
        captureStorePng("real-calibrated-en.png") { StageCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.STAGE_QUALIFIERS, application = Application::class)
    fun realStageRecalArmChinese() {
        captureStorePng("real-stage-recal-arm-zh.png") {
            StageRecalArmCaptureHost(TraceI18n.ZH_CN)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realOnboardingChinese() {
        captureStorePng("real-onboarding-zh.png") {
            OnboardingCaptureHost(TraceI18n.ZH_CN)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realOnboardingEnglish() {
        captureStorePng("real-onboarding-en.png") {
            OnboardingCaptureHost(TraceI18n.EN_US)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realCalibrationScreenChinese() {
        val controller = TraceSessionController()
        captureStorePng("real-calibration-screen-zh.png") {
            CalibrationScreenCaptureHost(controller)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.CONSOLE_QUALIFIERS, application = Application::class)
    fun realConsoleAdjustedChinese() {
        val controller = StoreScreenFixtures.consoleAdjustedController()
        captureStorePng("real-console-adjusted-zh.png") {
            ConsoleCaptureHost(controller, initialScrollPx = 0)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.CONSOLE_QUALIFIERS, application = Application::class)
    fun realConsoleInkSectionChinese() {
        val controller = StoreScreenFixtures.consoleAdjustedController()
        captureStorePng("real-console-ink-zh.png") {
            ConsoleCaptureHost(
                controller,
                initialScrollPx = StoreScreenFixtures.CONSOLE_INK_SCROLL_PX,
            )
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.CONSOLE_QUALIFIERS, application = Application::class)
    fun realConsoleLockedChinese() {
        val controller = StoreScreenFixtures.consoleLockedController()
        captureStorePng("real-console-locked-zh.png") {
            ConsoleCaptureHost(
                controller,
                initialScrollPx = StoreScreenFixtures.CONSOLE_LOCKED_SCROLL_PX,
            )
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.CONSOLE_QUALIFIERS, application = Application::class)
    fun realConsoleLockedActionsChinese() {
        val controller = StoreScreenFixtures.consoleLockedController()
        captureStorePng("real-console-locked-actions-zh.png") {
            ConsoleCaptureHost(
                controller,
                initialScrollPx = StoreScreenFixtures.CONSOLE_LOCKED_ACTIONS_SCROLL_PX,
            )
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realPermissionRationaleChinese() {
        captureStorePng("real-permission-rationale-zh.png") {
            PermissionRationaleCaptureHost(TraceI18n.ZH_CN)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realPermissionRationaleEnglish() {
        captureStorePng("real-permission-rationale-en.png") {
            PermissionRationaleCaptureHost(TraceI18n.EN_US)
        }
    }

    private fun captureStorePng(fileName: String, content: @Composable () -> Unit) {
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, fileName)
        // roborazzi.test.record=true is set by the Gradle Test tasks; without
        // it Roborazzi defaults to task type None and silently no-ops.
        captureRoboImage(out.absolutePath) { content() }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("screenshot too small: ${out.absolutePath} (${out.length()} bytes)", out.length() > 30_000)
        // Read dimensions straight from the PNG IHDR chunk. BitmapFactory.decodeFile
        // trips Robolectric's FileDescriptor interceptor on JDK 21 module access.
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        println("STORE_SCREEN $fileName ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
    }

    /** Parses the PNG IHDR width/height (big-endian uint32 at bytes 16..23). */
    private fun readPngDimensions(png: File): Pair<Int, Int> {
        DataInputStream(FileInputStream(png)).use { input ->
            val signature = ByteArray(8)
            input.readFully(signature)
            check(signature.contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )) {
                "not a PNG: ${png.absolutePath}"
            }
            input.readInt() // IHDR chunk length
            val type = ByteArray(4)
            input.readFully(type)
            check(type.contentEquals("IHDR".toByteArray())) { "missing IHDR: ${png.absolutePath}" }
            val width = input.readInt()
            val height = input.readInt()
            return width to height
        }
    }

    /**
     * Host for the 1120x820dp W1 library window: the exact extracted desk
     * content tree over a soft warm mist backdrop standing in for the Spatial
     * window material background visible around the 32dp glass corners.
     * Feedback/platform players are null-safe test doubles and the actions
     * carry a null SpatialNavigator (every navigator call is null-guarded).
     */
    @Composable
    private fun DeskCaptureHost(controller: TraceSessionController) {
        val feedback = remember(controller) {
            TraceFeedback(haptic = null, cue = null) { controller.value.settings }
        }
        val scope = rememberCoroutineScope()
        val actions = remember(controller, feedback, scope) {
            TraceActions(controller, feedback, navigator = null, scope = scope)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            TraceDeskContent(
                controller = controller,
                feedback = feedback,
                actions = actions,
                activity = null,
            )
        }
    }

    /** Host for the Full-Space Stage HUD card (the Controls AttachmentPanel tree). */
    @Composable
    private fun StageCaptureHost(controller: TraceSessionController) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            // StageCalibrationContent is the 556 dp HUD card itself (the 3D
            // reticle / paper entities live in StageScene, which needs the
            // Spatial host and is not rendered on the JVM). Frame it at the
            // bottom center like the camera-anchored Controls panel.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
            ) {
                StageCalibrationContent(
                    controller = controller,
                    onOpenConsole = { },
                    onExit = { },
                    // 商店静态帧完整收录加长后的双语副标题 / 取点 hint 与
                    // 标定自检句；生产默认仍为 400 dp 滚动上限。Item 1 起
                    // 已完成分支新增 CornerGuide 状态行与快捷调整区（五色 +
                    // 四个 60 dp 图标钮），树高超过 560 dp，取景上限提到
                    // 720 dp 以保证末行 keyboardHint 不被滚动裁切。
                    cardMaxHeight = 720.dp,
                )
            }
        }
    }

    /**
     * Host for the Stage recalibrate 3-second armed state: renders the real
     * extracted [StageRecalibrateButton] with `armed = true` and the settled
     * Chinese armed copy (`再点一次确认清除当前标定`, DANGER tone) inside a
     * 556 dp glass card matching the HUD width. The arm timer / keyboard R
     * wiring is covered by compilation and the shared
     * `rememberRecalibrateArm` semantics; this frame guards the armed label
     * against clipping.
     */
    @Composable
    private fun StageRecalArmCaptureHost(copy: TraceCopy) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(TraceTokens.StageHudWidth)
                    .traceGlassSurface(
                        shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                        fill = TraceTokens.GlassWindowStrong,
                        opaque = false,
                    )
                    .padding(TraceTokens.CardPadding),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16)) {
                    TraceSectionTitle(text = copy.stageHudTitle)
                    TraceMeta(text = copy.recalibrateDesc)
                    StageRecalibrateButton(
                        armed = true,
                        text = copy.recalibrate,
                        armedText = copy.recalibrateArmed,
                        onClick = { },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(TraceTokens.ButtonMinHeight),
                    )
                }
            }
        }
    }

    /** Host for the 620x720dp W2 console content tree. */
    @Composable
    private fun ConsoleCaptureHost(controller: TraceSessionController, initialScrollPx: Int) {        val feedback = remember(controller) {
            TraceFeedback(haptic = null, cue = null) { controller.value.settings }
        }
        val scope = rememberCoroutineScope()
        val actions = remember(controller, feedback, scope) {
            TraceActions(controller, feedback, navigator = null, scope = scope)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            ConsoleContent(
                controller = controller,
                feedback = feedback,
                actions = actions,
                onClose = { },
                initialScrollPx = initialScrollPx,
            )
        }
    }

    /**
     * Host for the first-calibration permission rationale overlay: renders the
     * exact [io.github.boulea7.tracespace.ui.PermissionRationaleOverlay] tree
     * with the settled ZH/EN copy (the overlay owns its GlassScrim and 620 dp
     * card, so no extra backdrop is needed). Callbacks are no-ops in the
     * frame test; the gate wiring itself is covered by compilation and the
     * copy-completeness gate.
     */
    @Composable
    private fun PermissionRationaleCaptureHost(copy: TraceCopy) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 与其它帧一致的不透明暖调背景：overlay 自身的 GlassScrim 是 26%
            // 半透明遮罩，生产中压在真实 UI 上；测试帧用 StoreBackdrop 承接，
            // 避免 PNG 带透明通道、Read / 合成时底色不确定。
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            PermissionRationaleOverlay(
                title = copy.permissionRationaleTitle,
                body = copy.permissionExplain,
                continueLabel = copy.permissionRationaleContinue,
                dismissLabel = copy.permissionRationaleNotNow,
                opaque = false,
                onContinue = { },
                onDismiss = { },
            )
        }
    }

    /**
     * Host for the first-run three-step onboarding guide: renders the exact
     * [OnboardingGuideOverlay] tree with the settled ZH/EN §4.1 copy and
     * empty callbacks (the OnboardingGate persistence/navigation wiring is
     * covered by compilation and the Codec/completeness gates). The overlay
     * owns its GlassScrim; StoreBackdrop sits behind it so the PNG has an
     * opaque warm base. cardMaxHeight is raised above the production 640 dp
     * so the long step bodies + footer + both buttons are all captured
     * without the card's internal scroll clipping (same framing convention
     * as StageCaptureHost).
     */
    @Composable
    private fun OnboardingCaptureHost(copy: TraceCopy) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            OnboardingGuideOverlay(
                copy = copy,
                opaque = false,
                onPrimary = { },
                onSecondary = { },
                onDismiss = { },
                cardMaxHeight = 780.dp,
            )
        }
    }

    /**
     * Host for the W1 Calibration route screen: renders the real
     * [CalibrationScreen] (including the Compose sheet preview with the new
     * TL/TR/BL number badges and BR check badge drawn via native Canvas/Paint)
     * inside the same W1 glass window + WindowPadding as TraceDeskContent.
     * The null-platform TraceFeedback double is safe because the frame only
     * composes (the share click path needs a real Context and is covered by
     * compilation / the controller banner wiring).
     */
    @Composable
    private fun CalibrationScreenCaptureHost(controller: TraceSessionController) {
        val feedback = remember(controller) {
            TraceFeedback(haptic = null, cue = null) { controller.value.settings }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .traceGlassSurface(
                        shape = RoundedCornerShape(TraceTokens.RadiusWindow),
                        fill = TraceTokens.GlassWindow,
                        opaque = false,
                    )
                    .padding(TraceTokens.WindowPadding),
            ) {
                CalibrationScreen(controller = controller, feedback = feedback)
            }
        }
    }

    /**
     * Soft jade-mist -> rice-paper -> jade-mist vertical backdrop standing in
     * for the Spatial window material / color-passthrough environment behind
     * the translucent white liquid-glass panels. Test-only decoration; the
     * rendered tree itself is the real app UI.
     */
    @Composable
    private fun StoreBackdrop(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFD4E0DA),
                        Color(0xFFF0E9D9),
                        Color(0xFFCEDBD5),
                    ),
                ),
            ),
        )
    }
}
