package io.github.boulea7.tracespace.i18n

import io.github.boulea7.tracespace.core.AppLanguage
import io.github.boulea7.tracespace.core.TraceStatusKey

/**
 * TraceSpace 自研双语字符串表（SPEC §8）。
 *
 * 不用 Android resources locale 重建 Activity：语言切换只替换
 * [TraceI18n] 返回的 [TraceCopy]，所有 Compose 屏幕经 StateFlow 重组，
 * Stage / 跟踪协程不重建。启动器标签仍走 res 下 values 与 values-en、
 * values-zh-rCN 的 strings.xml。
 *
 * 表以稳定键 [K] 为权威；类型化访问器（如 [TraceCopy.brand]）供屏幕使用，
 * `I18nCompletenessTest` 断言 zh/en 两张表覆盖 [K.ALL] 全部键且非空白，
 * 并为每个 [TraceStatusKey] / 标定错误键提供完整句。
 */
class TraceCopy internal constructor(
    val language: AppLanguage,
    val strings: Map<String, String>,
) {
    operator fun get(key: String): String = strings[key] ?: key

    // ---- 品牌 / 框架 ----
    val brand: String get() = this[TraceCopyKeys.BRAND]
    val wordmark: String get() = this[TraceCopyKeys.WORDMARK]
    val tagline: String get() = this[TraceCopyKeys.TAGLINE]
    val loading: String get() = this[TraceCopyKeys.LOADING]

    // ---- 导航 / 窗口 ----
    val navLibrary: String get() = this[TraceCopyKeys.NAV_LIBRARY]
    val navCalibration: String get() = this[TraceCopyKeys.NAV_CALIBRATION]
    val navSettings: String get() = this[TraceCopyKeys.NAV_SETTINGS]
    val openConsole: String get() = this[TraceCopyKeys.OPEN_CONSOLE]
    val closeConsole: String get() = this[TraceCopyKeys.CLOSE_CONSOLE]
    val consoleTitle: String get() = this[TraceCopyKeys.CONSOLE_TITLE]
    val consoleSubtitle: String get() = this[TraceCopyKeys.CONSOLE_SUBTITLE]
    val languageButton: String get() = this[TraceCopyKeys.LANGUAGE_BUTTON]
    val switchLanguageDesc: String get() = this[TraceCopyKeys.SWITCH_LANGUAGE_DESC]
    val settingsDesc: String get() = this[TraceCopyKeys.SETTINGS_DESC]
    val back: String get() = this[TraceCopyKeys.BACK]
    val cancel: String get() = this[TraceCopyKeys.CANCEL]
    val confirm: String get() = this[TraceCopyKeys.CONFIRM]
    val retry: String get() = this[TraceCopyKeys.RETRY]
    val close: String get() = this[TraceCopyKeys.CLOSE]

    // ---- W1 图库 ----
    val libraryTitle: String get() = this[TraceCopyKeys.LIBRARY_TITLE]
    val librarySubtitle: String get() = this[TraceCopyKeys.LIBRARY_SUBTITLE]
    val filterAll: String get() = this[TraceCopyKeys.FILTER_ALL]
    val filterBundled: String get() = this[TraceCopyKeys.FILTER_BUNDLED]
    val filterMine: String get() = this[TraceCopyKeys.FILTER_MINE]
    val bundledSection: String get() = this[TraceCopyKeys.BUNDLED_SECTION]
    val importedSection: String get() = this[TraceCopyKeys.IMPORTED_SECTION]
    val emptyMineTitle: String get() = this[TraceCopyKeys.EMPTY_MINE_TITLE]
    val emptyMineBody: String get() = this[TraceCopyKeys.EMPTY_MINE_BODY]
    val emptyMineAction: String get() = this[TraceCopyKeys.EMPTY_MINE_ACTION]
    val pickImage: String get() = this[TraceCopyKeys.PICK_IMAGE]
    val pickImageDesc: String get() = this[TraceCopyKeys.PICK_IMAGE_DESC]
    val pickGazeDrop: String get() = this[TraceCopyKeys.PICK_GAZEDROP]
    val pickGazeDropDesc: String get() = this[TraceCopyKeys.PICK_GAZEDROP_DESC]
    val importing: String get() = this[TraceCopyKeys.IMPORTING]
    val importErrorUnreadable: String get() = this[TraceCopyKeys.IMPORT_ERROR_UNREADABLE]
    val importPickerFailed: String get() = this[TraceCopyKeys.IMPORT_PICKER_FAILED]
    val sourceBundled: String get() = this[TraceCopyKeys.SOURCE_BUNDLED]
    val sourceSaf: String get() = this[TraceCopyKeys.SOURCE_SAF]
    val sourceGazeDrop: String get() = this[TraceCopyKeys.SOURCE_GAZEDROP]
    val sourceShare: String get() = this[TraceCopyKeys.SOURCE_SHARE]
    val sourceUsb: String get() = this[TraceCopyKeys.SOURCE_USB]
    val selectedLabel: String get() = this[TraceCopyKeys.SELECTED_LABEL]
    val removeReference: String get() = this[TraceCopyKeys.REMOVE_REFERENCE]
    val removeReferenceDesc: String get() = this[TraceCopyKeys.REMOVE_REFERENCE_DESC]
    val removeConfirmTitle: String get() = this[TraceCopyKeys.REMOVE_CONFIRM_TITLE]
    val removeConfirmBody: String get() = this[TraceCopyKeys.REMOVE_CONFIRM_BODY]
    val remove: String get() = this[TraceCopyKeys.REMOVE]
    val startCalibration: String get() = this[TraceCopyKeys.START_CALIBRATION]
    val startCalibrationDesc: String get() = this[TraceCopyKeys.START_CALIBRATION_DESC]
    val openCalibrationSheet: String get() = this[TraceCopyKeys.OPEN_CALIBRATION_SHEET]
    val openCalibrationSheetDesc: String get() = this[TraceCopyKeys.OPEN_CALIBRATION_SHEET_DESC]
    val adjustmentSummary: String get() = this[TraceCopyKeys.ADJUSTMENT_SUMMARY]
    val adjOpacity: String get() = this[TraceCopyKeys.ADJ_OPACITY]
    val adjScale: String get() = this[TraceCopyKeys.ADJ_SCALE]
    val adjRotation: String get() = this[TraceCopyKeys.ADJ_ROTATION]
    val adjInk: String get() = this[TraceCopyKeys.ADJ_INK]
    val adjLocked: String get() = this[TraceCopyKeys.ADJ_LOCKED]
    val adjHidden: String get() = this[TraceCopyKeys.ADJ_HIDDEN]
    val permissionExplain: String get() = this[TraceCopyKeys.PERMISSION_EXPLAIN]
    val permissionDenied: String get() = this[TraceCopyKeys.PERMISSION_DENIED]
    val permissionRationaleTitle: String get() = this[TraceCopyKeys.PERMISSION_RATIONALE_TITLE]
    val permissionRationaleContinue: String get() = this[TraceCopyKeys.PERMISSION_RATIONALE_CONTINUE]
    val permissionRationaleNotNow: String get() = this[TraceCopyKeys.PERMISSION_RATIONALE_NOT_NOW]
    val openSystemSettings: String get() = this[TraceCopyKeys.OPEN_SYSTEM_SETTINGS]
    val stageNeedPermission: String get() = this[TraceCopyKeys.STAGE_NEED_PERMISSION]
    val stageNoTracking: String get() = this[TraceCopyKeys.STAGE_NO_TRACKING]
    val stageUnavailable: String get() = this[TraceCopyKeys.STAGE_UNAVAILABLE]
    val readyHint: String get() = this[TraceCopyKeys.READY_HINT]
    val artThumbDescPrefix: String get() = this[TraceCopyKeys.ART_THUMB_DESC_PREFIX]
    val selectedBadge: String get() = this[TraceCopyKeys.SELECTED_BADGE]

    // ---- S2 校准页 ----
    val calSheetTitle: String get() = this[TraceCopyKeys.CAL_SHEET_TITLE]
    val calSheetIntro: String get() = this[TraceCopyKeys.CAL_SHEET_INTRO]
    val calStep1Title: String get() = this[TraceCopyKeys.CAL_STEP1_TITLE]
    val calStep1CardTitle: String get() = this[TraceCopyKeys.CAL_STEP1_CARD_TITLE]
    val calStep1Body: String get() = this[TraceCopyKeys.CAL_STEP1_BODY]
    val calStep2Title: String get() = this[TraceCopyKeys.CAL_STEP2_TITLE]
    val calStep2CardTitle: String get() = this[TraceCopyKeys.CAL_STEP2_CARD_TITLE]
    val calStep2Body: String get() = this[TraceCopyKeys.CAL_STEP2_BODY]
    val calStep3Title: String get() = this[TraceCopyKeys.CAL_STEP3_TITLE]
    val calStep3CardTitle: String get() = this[TraceCopyKeys.CAL_STEP3_CARD_TITLE]
    val calStep3Body: String get() = this[TraceCopyKeys.CAL_STEP3_BODY]
    val shareSheet: String get() = this[TraceCopyKeys.SHARE_SHEET]
    val shareSheetDesc: String get() = this[TraceCopyKeys.SHARE_SHEET_DESC]
    val renderingSheet: String get() = this[TraceCopyKeys.RENDERING_SHEET]
    val sheetShareChooserTitle: String get() = this[TraceCopyKeys.SHEET_SHARE_CHOOSER_TITLE]
    val sheetRenderFailed: String get() = this[TraceCopyKeys.SHEET_RENDER_FAILED]
    val sheetPreviewDesc: String get() = this[TraceCopyKeys.SHEET_PREVIEW_DESC]
    val sheetPrintNote: String get() = this[TraceCopyKeys.SHEET_PRINT_NOTE]
    val sheetCheckLabel: String get() = this[TraceCopyKeys.SHEET_CHECK_LABEL]

    // ---- S6 设置 ----
    val settingsTitle: String get() = this[TraceCopyKeys.SETTINGS_TITLE]
    val sectionLanguage: String get() = this[TraceCopyKeys.SECTION_LANGUAGE]
    val languageZh: String get() = this[TraceCopyKeys.LANGUAGE_ZH]
    val languageEn: String get() = this[TraceCopyKeys.LANGUAGE_EN]
    val sectionAccessibility: String get() = this[TraceCopyKeys.SECTION_ACCESSIBILITY]
    val reduceTransparency: String get() = this[TraceCopyKeys.REDUCE_TRANSPARENCY]
    val reduceTransparencyDesc: String get() = this[TraceCopyKeys.REDUCE_TRANSPARENCY_DESC]
    val largeFont: String get() = this[TraceCopyKeys.LARGE_FONT]
    val largeFontDesc: String get() = this[TraceCopyKeys.LARGE_FONT_DESC]
    val reduceMotion: String get() = this[TraceCopyKeys.REDUCE_MOTION]
    val reduceMotionDesc: String get() = this[TraceCopyKeys.REDUCE_MOTION_DESC]
    val sectionFeedback: String get() = this[TraceCopyKeys.SECTION_FEEDBACK]
    val haptics: String get() = this[TraceCopyKeys.HAPTICS]
    val hapticsDesc: String get() = this[TraceCopyKeys.HAPTICS_DESC]
    val sound: String get() = this[TraceCopyKeys.SOUND]
    val soundDesc: String get() = this[TraceCopyKeys.SOUND_DESC]
    val reticle: String get() = this[TraceCopyKeys.RETICLE]
    val reticleDesc: String get() = this[TraceCopyKeys.RETICLE_DESC]
    val sectionDefaults: String get() = this[TraceCopyKeys.SECTION_DEFAULTS]
    val defaultInk: String get() = this[TraceCopyKeys.DEFAULT_INK]
    val defaultOpacity: String get() = this[TraceCopyKeys.DEFAULT_OPACITY]
    val sectionAbout: String get() = this[TraceCopyKeys.SECTION_ABOUT]
    val aboutVersion: String get() = this[TraceCopyKeys.ABOUT_VERSION]
    val aboutLicense: String get() = this[TraceCopyKeys.ABOUT_LICENSE]
    val aboutLicenseBody: String get() = this[TraceCopyKeys.ABOUT_LICENSE_BODY]
    val aboutArt: String get() = this[TraceCopyKeys.ABOUT_ART]
    val aboutArtBody: String get() = this[TraceCopyKeys.ABOUT_ART_BODY]
    val aboutOffline: String get() = this[TraceCopyKeys.ABOUT_OFFLINE]
    val aboutOfflineBody: String get() = this[TraceCopyKeys.ABOUT_OFFLINE_BODY]
    val versionName: String get() = this[TraceCopyKeys.VERSION_NAME]
    val privacyEntry: String get() = this[TraceCopyKeys.PRIVACY_ENTRY]
    val privacyTitle: String get() = this[TraceCopyKeys.PRIVACY_TITLE]
    val privacyBody: String get() = this[TraceCopyKeys.PRIVACY_BODY]

    // ---- 首启三步引导卡（onboarding 评审 §4.1 定稿；设置页可重看）----
    val onboardingTitle: String get() = this[TraceCopyKeys.ONBOARDING_TITLE]
    val onboardingSubtitle: String get() = this[TraceCopyKeys.ONBOARDING_SUBTITLE]
    val onboardingStep1Title: String get() = this[TraceCopyKeys.ONBOARDING_STEP1_TITLE]
    val onboardingStep1Body: String get() = this[TraceCopyKeys.ONBOARDING_STEP1_BODY]
    val onboardingStep2Title: String get() = this[TraceCopyKeys.ONBOARDING_STEP2_TITLE]
    val onboardingStep2Body: String get() = this[TraceCopyKeys.ONBOARDING_STEP2_BODY]
    val onboardingStep3Title: String get() = this[TraceCopyKeys.ONBOARDING_STEP3_TITLE]
    val onboardingStep3Body: String get() = this[TraceCopyKeys.ONBOARDING_STEP3_BODY]
    val onboardingPrimary: String get() = this[TraceCopyKeys.ONBOARDING_PRIMARY]
    val onboardingSecondary: String get() = this[TraceCopyKeys.ONBOARDING_SECONDARY]
    val onboardingFooter: String get() = this[TraceCopyKeys.ONBOARDING_FOOTER]
    val onboardingReplay: String get() = this[TraceCopyKeys.ONBOARDING_REPLAY]

    // ---- Stage HUD（S1 MR 舞台外壳；跟踪运行时接入后复用同一文案）----
    val stageHudTitle: String get() = this[TraceCopyKeys.STAGE_HUD_TITLE]
    val stageHudSubtitle: String get() = this[TraceCopyKeys.STAGE_HUD_SUBTITLE]
    val stageExit: String get() = this[TraceCopyKeys.STAGE_EXIT]
    val stageOpenConsole: String get() = this[TraceCopyKeys.STAGE_OPEN_CONSOLE]
    /** 倒计时主按钮：空闲态启动 3 s 取点倒计时。 */
    val stageMarkCountdown: String get() = this[TraceCopyKeys.STAGE_MARK_COUNTDOWN]
    /** 立即取点按钮（Space/Enter / 扳机等价路径的屏幕入口）。 */
    val stageMarkNow: String get() = this[TraceCopyKeys.STAGE_MARK_NOW]
    /** 标定中途清空已取角点、回到第 1 点。 */
    val stageRetakeCorners: String get() = this[TraceCopyKeys.STAGE_RETAKE_CORNERS]
    /** 平面跟踪启动 / 等待环境平面阶段的状态句。 */
    val stageWaitPlanes: String get() = this[TraceCopyKeys.STAGE_WAIT_PLANES]
    /** 平面就绪但头部姿态缺失 / 过期阶段的状态句。 */
    val stageWaitHead: String get() = this[TraceCopyKeys.STAGE_WAIT_HEAD]
    /** 启动 profile 自动恢复等待房间表面期间的 HUD 状态句（Item 4 问题 7）。 */
    val stageRestoringProfile: String get() = this[TraceCopyKeys.STAGE_RESTORING_PROFILE]
    /** SpatialView / ECS 场景初始化或帧更新失败。 */
    val stageSceneFailed: String get() = this[TraceCopyKeys.STAGE_SCENE_FAILED]
    /** HUD 常驻的取点路径提示（倒计时 / 空格 / Enter）。 */
    val stageMarkHint: String get() = this[TraceCopyKeys.STAGE_MARK_HINT]
    /** 标定完成后的精度自检与微调引导（长句；CALIB_DONE 短句保留给 live region）。 */
    val calibDoneHint: String get() = this[TraceCopyKeys.CALIB_DONE_HINT]
    /** Stage 退出（closeStage / 场景失败自动关闭）抛异常或失败时的兜底提示（interaction #18）。 */
    val stageExitFailed: String get() = this[TraceCopyKeys.STAGE_EXIT_FAILED]

    // ---- W2 控制台 ----
    val calStatusTitle: String get() = this[TraceCopyKeys.CAL_STATUS_TITLE]
    val statusNoReference: String get() = this[TraceCopyKeys.STATUS_NO_REFERENCE]
    /** 锁定态状态卡内的短状态；完整动作提示只出现在调整卡的琥珀横幅。 */
    val statusLockedShort: String get() = this[TraceCopyKeys.STATUS_LOCKED_SHORT]
    val statusCalibrating: String get() = this[TraceCopyKeys.STATUS_CALIBRATING]
    val statusCalibrated: String get() = this[TraceCopyKeys.STATUS_CALIBRATED]
    val statusRecovering: String get() = this[TraceCopyKeys.STATUS_RECOVERING]
    val statusInvalid: String get() = this[TraceCopyKeys.STATUS_INVALID]
    val statusRestored: String get() = this[TraceCopyKeys.STATUS_RESTORED]
    val enterStage: String get() = this[TraceCopyKeys.ENTER_STAGE]
    val enterStageDesc: String get() = this[TraceCopyKeys.ENTER_STAGE_DESC]
    val recalibrate: String get() = this[TraceCopyKeys.RECALIBRATE]
    val recalibrateArmed: String get() = this[TraceCopyKeys.RECALIBRATE_ARMED]
    val recalibrateDesc: String get() = this[TraceCopyKeys.RECALIBRATE_DESC]
    val sectionAdjustments: String get() = this[TraceCopyKeys.SECTION_ADJUSTMENTS]
    val opacityLabel: String get() = this[TraceCopyKeys.OPACITY_LABEL]
    val scaleLabel: String get() = this[TraceCopyKeys.SCALE_LABEL]
    val rotationLabel: String get() = this[TraceCopyKeys.ROTATION_LABEL]
    val decreaseDesc: String get() = this[TraceCopyKeys.DECREASE_DESC]
    val increaseDesc: String get() = this[TraceCopyKeys.INCREASE_DESC]
    val inkLabel: String get() = this[TraceCopyKeys.INK_LABEL]
    /** 选纸白触发对比度兜底（增强开 + 不透明度 85%）后的一次性双语提示（Item 3）。 */
    val paperWhiteContrastHint: String get() = this[TraceCopyKeys.PAPER_WHITE_CONTRAST_HINT]
    val lineArtToggle: String get() = this[TraceCopyKeys.LINE_ART_TOGGLE]
    val lineArtStrength: String get() = this[TraceCopyKeys.LINE_ART_STRENGTH]
    val lineArtHint: String get() = this[TraceCopyKeys.LINE_ART_HINT]
    val visibilityShow: String get() = this[TraceCopyKeys.VISIBILITY_SHOW]
    val visibilityHide: String get() = this[TraceCopyKeys.VISIBILITY_HIDE]
    val visibilityDesc: String get() = this[TraceCopyKeys.VISIBILITY_DESC]
    val lock: String get() = this[TraceCopyKeys.LOCK]
    val unlock: String get() = this[TraceCopyKeys.UNLOCK]
    val lockDesc: String get() = this[TraceCopyKeys.LOCK_DESC]
    val keyboardHint: String get() = this[TraceCopyKeys.KEYBOARD_HINT]
    val strengthPercent: String get() = this[TraceCopyKeys.STRENGTH_PERCENT]

    // ---- 参数化 ----
    fun cornerName(index: Int): String = when (language) {
        AppLanguage.EN_US -> when (index.coerceIn(0, 2)) {
            0 -> "top-left"
            1 -> "top-right"
            else -> "bottom-left"
        }
        AppLanguage.ZH_CN -> when (index.coerceIn(0, 2)) {
            0 -> "左上角"
            1 -> "右上角"
            else -> "左下角"
        }
    }

    /**
     * 三点角点进度文案。入参 [done] 是 **1 基当前角号**：首点（左上 AIM_TL）
     * 传 1，第二点（右上 AIM_TR）传 2，第三点（左下 AIM_BL）与标定完成传 3。
     * 调用方应传 [io.github.boulea7.tracespace.core.cornerProgressNumber] 的结果，
     * 不要直接传 0 基的 `CalibrationStep.cornerIndex`（否则首点会显示「角点 0/3」，
     * 与引导句点名的角位错位）。
     */
    fun cornerProgress(done: Int): String = if (language == AppLanguage.EN_US) {
        "Corner $done/3"
    } else {
        "角点 $done/3"
    }

    fun countdown(seconds: Int): String = if (language == AppLanguage.EN_US) {
        "Marking in $seconds s"
    } else {
        "$seconds 秒后取点"
    }

    fun categoryName(zhCategory: String?): String {
        if (language == AppLanguage.ZH_CN) return zhCategory.orEmpty()
        return when (zhCategory) {
            "植物" -> "Plants"
            "传统纹样" -> "Traditional pattern"
            "动物" -> "Animals"
            "风景" -> "Landscape"
            "建筑" -> "Architecture"
            "器物" -> "Objects"
            "几何" -> "Geometric"
            "趣味" -> "Fun"
            else -> zhCategory.orEmpty()
        }
    }

    /**
     * 把核心稳定状态键（[TraceStatusKey] / [CalibrationError] 键）解析为
     * 当前语言的完整句子。未知键回退为键本身（测试会锁定全覆盖）。
     */
    fun status(key: String?, arg: Int? = null): String {
        if (key == null) return ""
        val corner = arg ?: 0
        return when (key) {
            TraceStatusKey.READY -> readyHint
            TraceStatusKey.LANGUAGE_SWITCHED ->
                if (language == AppLanguage.EN_US) "Language switched to English."
                else "已切换为简体中文。"
            TraceStatusKey.CALIB_AIM_TL,
            TraceStatusKey.CALIB_AIM_TR,
            TraceStatusKey.CALIB_AIM_BL ->
                if (language == AppLanguage.EN_US)
                    "Aim at the ${cornerName(corner)} corner of the paper or wall."
                else "请将准星对准纸面或墙面的${cornerName(corner)}。"
            TraceStatusKey.CALIB_DONE ->
                if (language == AppLanguage.EN_US) "Paper located. Adjust the overlay below."
                else "纸面已定位，可在控制台微调图层。"
            TraceStatusKey.CALIB_COUNTDOWN -> countdown(arg ?: 3)
            TraceStatusKey.CALIB_CANCEL_COUNTDOWN ->
                if (language == AppLanguage.EN_US) "Cancel countdown" else "取消倒计时"
            TraceStatusKey.CALIB_RETAKE ->
                if (language == AppLanguage.EN_US) "Retake corners" else "重新取点"
            TraceStatusKey.CALIB_EXIT ->
                if (language == AppLanguage.EN_US) "Exit stage" else "退出舞台"
            TraceStatusKey.ERROR_NO_SURFACE ->
            if (language == AppLanguage.EN_US)
                "Look at a recognized paper or wall surface and place the reticle on the plane before marking."
            else "看向已识别的纸面或墙面，让准星落在平面上再取点。"
            TraceStatusKey.ERROR_POSE_STALE ->
                if (language == AppLanguage.EN_US)
                    "Head pose is stale; hold your head steady and mark again."
                else "头部姿态数据已过期，请保持头部稳定后再取点。"
            TraceStatusKey.ERROR_CROSS_PLANE ->
                if (language == AppLanguage.EN_US)
                    "Pick all three corners on the same plane: one sheet or one wall."
                else "请在同一平面上选角：三个角必须属于同一张纸或同一面墙。"
            TraceStatusKey.ERROR_EDGE_RANGE ->
                if (language == AppLanguage.EN_US)
                    "The distance between two corners must be between 2 cm and 3 m."
                else "两角间距须为 2 厘米至 3 米，请重新对准。"
            TraceStatusKey.ERROR_SKEW ->
                if (language == AppLanguage.EN_US)
                    "Aim at the bottom-left corner so the two paper edges are close to a right angle."
                else "请对准左下角，让两条纸边接近直角。"
            TraceStatusKey.ERROR_HEIGHT_RANGE ->
                if (language == AppLanguage.EN_US)
                    "The edge length must be between 2 cm and 3 m; mark again."
                else "纸边高度须为 2 厘米至 3 米，请重新取点。"
            TraceStatusKey.ERROR_DUPLICATE ->
                if (language == AppLanguage.EN_US)
                    "Two corners coincide; pick a different corner."
                else "两个角点重合，请换一个角取点。"
            TraceStatusKey.RECOVERING ->
                if (language == AppLanguage.EN_US)
                    "Head tracking interrupted; recovering… stay in place."
                else "头部跟踪中断，正在恢复…请保持在原位。"
            TraceStatusKey.RESTORED ->
                if (language == AppLanguage.EN_US)
                    "Last calibration restored. Recalibrate if it looks wrong."
                else "已恢复上次标定，如不对请重新标定。"
            TraceStatusKey.INVALID_ANCHOR_REMOVED ->
                if (language == AppLanguage.EN_US)
                    "The calibration anchor was removed by the system; recalibrate."
                else "标定锚点已被系统移除，请重新标定。"
            TraceStatusKey.INVALID_ANCHOR_MOVED ->
                if (language == AppLanguage.EN_US)
                    "The original surface moved more than 1 mm; mark the corners again."
                else "原平面已移动（超过 1 毫米），请重新取点。"
            TraceStatusKey.INVALID_POINTS_NOT_COVERED ->
                if (language == AppLanguage.EN_US)
                    "The saved corners are no longer covered by the current plane; recalibrate."
                else "原来的三个角已不在当前平面上，请重新标定。"
            TraceStatusKey.INVALID_POSE_LOST ->
                if (language == AppLanguage.EN_US)
                    "Head tracking was lost for over 10 seconds; calibration expired. Recalibrate."
                else "头部跟踪连续中断超过 10 秒，标定已失效，请重新标定。"
            TraceStatusKey.RECALIBRATE_CONFIRM -> recalibrateArmed
            TraceStatusKey.LOCKED_HINT ->
                if (language == AppLanguage.EN_US)
                    "Locked: transform controls are disabled; you can hide the reference or unlock."
                else "已锁定：变换控件已禁用，可隐藏参考图或解锁。"
            TraceStatusKey.DATA_RESTORED ->
                if (language == AppLanguage.EN_US)
                    "The main data file was corrupt; data was restored from the backup."
                else "本地数据主文件损坏，已从备份恢复。"
            TraceStatusKey.DATA_RESET ->
                if (language == AppLanguage.EN_US)
                    "Both data files were corrupt; the app restarted with defaults."
                else "本地数据与备份均损坏，已以默认设置重新启动。"
            else -> key
        }
    }
}

/** 字符串键常量与全量键清单（[TraceCopyCompletenessTest] 据此核对）。 */
object TraceCopyKeys {
    const val BRAND = "brand"
    const val WORDMARK = "wordmark"
    const val TAGLINE = "tagline"
    const val LOADING = "loading"
    const val NAV_LIBRARY = "nav_library"
    const val NAV_CALIBRATION = "nav_calibration"
    const val NAV_SETTINGS = "nav_settings"
    const val OPEN_CONSOLE = "open_console"
    const val CLOSE_CONSOLE = "close_console"
    const val CONSOLE_TITLE = "console_title"
    const val CONSOLE_SUBTITLE = "console_subtitle"
    const val LANGUAGE_BUTTON = "language_button"
    const val SWITCH_LANGUAGE_DESC = "switch_language_desc"
    const val SETTINGS_DESC = "settings_desc"
    const val BACK = "back"
    const val CANCEL = "cancel"
    const val CONFIRM = "confirm"
    const val RETRY = "retry"
    const val CLOSE = "close"
    const val LIBRARY_TITLE = "library_title"
    const val LIBRARY_SUBTITLE = "library_subtitle"
    const val FILTER_ALL = "filter_all"
    const val FILTER_BUNDLED = "filter_bundled"
    const val FILTER_MINE = "filter_mine"
    const val BUNDLED_SECTION = "bundled_section"
    const val IMPORTED_SECTION = "imported_section"
    const val EMPTY_MINE_TITLE = "empty_mine_title"
    const val EMPTY_MINE_BODY = "empty_mine_body"
    const val EMPTY_MINE_ACTION = "empty_mine_action"
    const val PICK_IMAGE = "pick_image"
    const val PICK_IMAGE_DESC = "pick_image_desc"
    const val PICK_GAZEDROP = "pick_gazedrop"
    const val PICK_GAZEDROP_DESC = "pick_gazedrop_desc"
    const val IMPORTING = "importing"
    const val IMPORT_ERROR_UNREADABLE = "import_error_unreadable"
    const val IMPORT_PICKER_FAILED = "import_picker_failed"
    const val SOURCE_BUNDLED = "source_bundled"
    const val SOURCE_SAF = "source_saf"
    const val SOURCE_GAZEDROP = "source_gazedrop"
    const val SOURCE_SHARE = "source_share"
    const val SOURCE_USB = "source_usb"
    const val SELECTED_LABEL = "selected_label"
    const val REMOVE_REFERENCE = "remove_reference"
    const val REMOVE_REFERENCE_DESC = "remove_reference_desc"
    const val REMOVE_CONFIRM_TITLE = "remove_confirm_title"
    const val REMOVE_CONFIRM_BODY = "remove_confirm_body"
    const val REMOVE = "remove"
    const val START_CALIBRATION = "start_calibration"
    const val START_CALIBRATION_DESC = "start_calibration_desc"
    const val OPEN_CALIBRATION_SHEET = "open_calibration_sheet"
    const val OPEN_CALIBRATION_SHEET_DESC = "open_calibration_sheet_desc"
    const val ADJUSTMENT_SUMMARY = "adjustment_summary"
    const val ADJ_OPACITY = "adj_opacity"
    const val ADJ_SCALE = "adj_scale"
    const val ADJ_ROTATION = "adj_rotation"
    const val ADJ_INK = "adj_ink"
    const val ADJ_LOCKED = "adj_locked"
    const val ADJ_HIDDEN = "adj_hidden"
    const val PERMISSION_EXPLAIN = "permission_explain"
    const val PERMISSION_DENIED = "permission_denied"
    const val PERMISSION_RATIONALE_TITLE = "permission_rationale_title"
    const val PERMISSION_RATIONALE_CONTINUE = "permission_rationale_continue"
    const val PERMISSION_RATIONALE_NOT_NOW = "permission_rationale_not_now"
    const val OPEN_SYSTEM_SETTINGS = "open_system_settings"
    const val STAGE_NEED_PERMISSION = "stage_need_permission"
    const val STAGE_NO_TRACKING = "stage_no_tracking"
    const val STAGE_UNAVAILABLE = "stage_unavailable"
    const val READY_HINT = "ready_hint"
    const val ART_THUMB_DESC_PREFIX = "art_thumb_desc_prefix"
    const val SELECTED_BADGE = "selected_badge"
    const val CAL_SHEET_TITLE = "cal_sheet_title"
    const val CAL_SHEET_INTRO = "cal_sheet_intro"
    const val CAL_STEP1_TITLE = "cal_step1_title"
    const val CAL_STEP1_CARD_TITLE = "cal_step1_card_title"
    const val CAL_STEP1_BODY = "cal_step1_body"
    const val CAL_STEP2_TITLE = "cal_step2_title"
    const val CAL_STEP2_CARD_TITLE = "cal_step2_card_title"
    const val CAL_STEP2_BODY = "cal_step2_body"
    const val CAL_STEP3_TITLE = "cal_step3_title"
    const val CAL_STEP3_CARD_TITLE = "cal_step3_card_title"
    const val CAL_STEP3_BODY = "cal_step3_body"
    const val SHARE_SHEET = "share_sheet"
    const val SHARE_SHEET_DESC = "share_sheet_desc"
    const val RENDERING_SHEET = "rendering_sheet"
    const val SHEET_SHARE_CHOOSER_TITLE = "sheet_share_chooser_title"
    const val SHEET_RENDER_FAILED = "sheet_render_failed"
    const val SHEET_PREVIEW_DESC = "sheet_preview_desc"
    const val SHEET_PRINT_NOTE = "sheet_print_note"
    const val SHEET_CHECK_LABEL = "sheet_check_label"
    const val SETTINGS_TITLE = "settings_title"
    const val SECTION_LANGUAGE = "section_language"
    const val LANGUAGE_ZH = "language_zh"
    const val LANGUAGE_EN = "language_en"
    const val SECTION_ACCESSIBILITY = "section_accessibility"
    const val REDUCE_TRANSPARENCY = "reduce_transparency"
    const val REDUCE_TRANSPARENCY_DESC = "reduce_transparency_desc"
    const val LARGE_FONT = "large_font"
    const val LARGE_FONT_DESC = "large_font_desc"
    const val REDUCE_MOTION = "reduce_motion"
    const val REDUCE_MOTION_DESC = "reduce_motion_desc"
    const val SECTION_FEEDBACK = "section_feedback"
    const val HAPTICS = "haptics"
    const val HAPTICS_DESC = "haptics_desc"
    const val SOUND = "sound"
    const val SOUND_DESC = "sound_desc"
    const val RETICLE = "reticle"
    const val RETICLE_DESC = "reticle_desc"
    const val SECTION_DEFAULTS = "section_defaults"
    const val DEFAULT_INK = "default_ink"
    const val DEFAULT_OPACITY = "default_opacity"
    const val SECTION_ABOUT = "section_about"
    const val ABOUT_VERSION = "about_version"
    const val ABOUT_LICENSE = "about_license"
    const val ABOUT_LICENSE_BODY = "about_license_body"
    const val ABOUT_ART = "about_art"
    const val ABOUT_ART_BODY = "about_art_body"
    const val ABOUT_OFFLINE = "about_offline"
    const val ABOUT_OFFLINE_BODY = "about_offline_body"
    const val VERSION_NAME = "version_name"
    const val PRIVACY_ENTRY = "privacy_entry"
    const val PRIVACY_TITLE = "privacy_title"
    const val PRIVACY_BODY = "privacy_body"

    // ---- 首启三步引导（onboarding §4.1；12 键）----
    const val ONBOARDING_TITLE = "onboarding_title"
    const val ONBOARDING_SUBTITLE = "onboarding_subtitle"
    const val ONBOARDING_STEP1_TITLE = "onboarding_step1_title"
    const val ONBOARDING_STEP1_BODY = "onboarding_step1_body"
    const val ONBOARDING_STEP2_TITLE = "onboarding_step2_title"
    const val ONBOARDING_STEP2_BODY = "onboarding_step2_body"
    const val ONBOARDING_STEP3_TITLE = "onboarding_step3_title"
    const val ONBOARDING_STEP3_BODY = "onboarding_step3_body"
    const val ONBOARDING_PRIMARY = "onboarding_primary"
    const val ONBOARDING_SECONDARY = "onboarding_secondary"
    const val ONBOARDING_FOOTER = "onboarding_footer"
    const val ONBOARDING_REPLAY = "onboarding_replay"
    const val STAGE_HUD_TITLE = "stage_hud_title"
    const val STAGE_HUD_SUBTITLE = "stage_hud_subtitle"
    const val STAGE_EXIT = "stage_exit"
    const val STAGE_OPEN_CONSOLE = "stage_open_console"
    const val STAGE_MARK_COUNTDOWN = "stage_mark_countdown"
    const val STAGE_MARK_NOW = "stage_mark_now"
    const val STAGE_RETAKE_CORNERS = "stage_retake_corners"
    const val STAGE_WAIT_PLANES = "stage_wait_planes"
    const val STAGE_WAIT_HEAD = "stage_wait_head"
    /** 启动 profile 恢复等待期状态句（HUD profileRestoring）。 */
    const val STAGE_RESTORING_PROFILE = "stage_restoring_profile"
    const val STAGE_SCENE_FAILED = "stage_scene_failed"
    const val STAGE_MARK_HINT = "stage_mark_hint"
    /** 标定完成后的精度自检句（HUD 已完成分支，区别于短状态 CALIB_DONE）。 */
    const val CALIB_DONE_HINT = "calib_done_hint"
    /** Stage 退出失败兜底行（系统返回键 / 再点退出）。 */
    const val STAGE_EXIT_FAILED = "stage_exit_failed"
    const val CAL_STATUS_TITLE = "cal_status_title"
    const val STATUS_NO_REFERENCE = "status_no_reference"
    const val STATUS_LOCKED_SHORT = "status_locked_short"
    const val STATUS_CALIBRATING = "status_calibrating"
    const val STATUS_CALIBRATED = "status_calibrated"
    const val STATUS_RECOVERING = "status_recovering"
    const val STATUS_INVALID = "status_invalid"
    const val STATUS_RESTORED = "status_restored"
    const val ENTER_STAGE = "enter_stage"
    const val ENTER_STAGE_DESC = "enter_stage_desc"
    const val RECALIBRATE = "recalibrate"
    const val RECALIBRATE_ARMED = "recalibrate_armed"
    const val RECALIBRATE_DESC = "recalibrate_desc"
    const val SECTION_ADJUSTMENTS = "section_adjustments"
    const val OPACITY_LABEL = "opacity_label"
    const val SCALE_LABEL = "scale_label"
    const val ROTATION_LABEL = "rotation_label"
    const val DECREASE_DESC = "decrease_desc"
    const val INCREASE_DESC = "increase_desc"
    const val INK_LABEL = "ink_label"
    /** 纸白选色对比度兜底的一次性提示（W2 色板 / Stage HUD 共用）。 */
    const val PAPER_WHITE_CONTRAST_HINT = "paper_white_contrast_hint"
    const val LINE_ART_TOGGLE = "line_art_toggle"
    const val LINE_ART_STRENGTH = "line_art_strength"
    const val LINE_ART_HINT = "line_art_hint"
    const val VISIBILITY_SHOW = "visibility_show"
    const val VISIBILITY_HIDE = "visibility_hide"
    const val VISIBILITY_DESC = "visibility_desc"
    const val LOCK = "lock"
    const val UNLOCK = "unlock"
    const val LOCK_DESC = "lock_desc"
    const val KEYBOARD_HINT = "keyboard_hint"
    const val STRENGTH_PERCENT = "strength_percent"

    /** 全量键；新增文案必须同时加入两张表与本清单。 */
    val ALL: List<String> = listOf(
        BRAND, WORDMARK, TAGLINE, LOADING,
        NAV_LIBRARY, NAV_CALIBRATION, NAV_SETTINGS,
        OPEN_CONSOLE, CLOSE_CONSOLE, CONSOLE_TITLE, CONSOLE_SUBTITLE,
        LANGUAGE_BUTTON, SWITCH_LANGUAGE_DESC, SETTINGS_DESC, BACK, CANCEL, CONFIRM,
        RETRY, CLOSE,
        LIBRARY_TITLE, LIBRARY_SUBTITLE, FILTER_ALL, FILTER_BUNDLED, FILTER_MINE,
        BUNDLED_SECTION, IMPORTED_SECTION, EMPTY_MINE_TITLE, EMPTY_MINE_BODY, EMPTY_MINE_ACTION,
        PICK_IMAGE, PICK_IMAGE_DESC, PICK_GAZEDROP, PICK_GAZEDROP_DESC, IMPORTING,
        IMPORT_ERROR_UNREADABLE, IMPORT_PICKER_FAILED,
        SOURCE_BUNDLED, SOURCE_SAF, SOURCE_GAZEDROP, SOURCE_SHARE, SOURCE_USB,
        SELECTED_LABEL, REMOVE_REFERENCE, REMOVE_REFERENCE_DESC, REMOVE_CONFIRM_TITLE,
        REMOVE_CONFIRM_BODY, REMOVE, START_CALIBRATION, START_CALIBRATION_DESC,
        OPEN_CALIBRATION_SHEET, OPEN_CALIBRATION_SHEET_DESC, ADJUSTMENT_SUMMARY,
        ADJ_OPACITY, ADJ_SCALE, ADJ_ROTATION, ADJ_INK, ADJ_LOCKED, ADJ_HIDDEN,
        PERMISSION_EXPLAIN, PERMISSION_DENIED,
        PERMISSION_RATIONALE_TITLE, PERMISSION_RATIONALE_CONTINUE, PERMISSION_RATIONALE_NOT_NOW,
        OPEN_SYSTEM_SETTINGS,
        STAGE_NEED_PERMISSION, STAGE_NO_TRACKING, STAGE_UNAVAILABLE, READY_HINT,
        ART_THUMB_DESC_PREFIX, SELECTED_BADGE,
        CAL_SHEET_TITLE, CAL_SHEET_INTRO, CAL_STEP1_TITLE, CAL_STEP1_CARD_TITLE, CAL_STEP1_BODY,
        CAL_STEP2_TITLE, CAL_STEP2_CARD_TITLE, CAL_STEP2_BODY,
        CAL_STEP3_TITLE, CAL_STEP3_CARD_TITLE, CAL_STEP3_BODY,
        SHARE_SHEET, SHARE_SHEET_DESC, RENDERING_SHEET, SHEET_SHARE_CHOOSER_TITLE,
        SHEET_RENDER_FAILED, SHEET_PREVIEW_DESC, SHEET_PRINT_NOTE, SHEET_CHECK_LABEL,
        SETTINGS_TITLE, SECTION_LANGUAGE, LANGUAGE_ZH, LANGUAGE_EN,
        SECTION_ACCESSIBILITY, REDUCE_TRANSPARENCY, REDUCE_TRANSPARENCY_DESC,
        LARGE_FONT, LARGE_FONT_DESC, REDUCE_MOTION, REDUCE_MOTION_DESC,
        SECTION_FEEDBACK, HAPTICS, HAPTICS_DESC, SOUND, SOUND_DESC, RETICLE, RETICLE_DESC,
        SECTION_DEFAULTS, DEFAULT_INK, DEFAULT_OPACITY,
        SECTION_ABOUT, ABOUT_VERSION, ABOUT_LICENSE, ABOUT_LICENSE_BODY, ABOUT_ART,
        ABOUT_ART_BODY, ABOUT_OFFLINE, ABOUT_OFFLINE_BODY, VERSION_NAME,
        PRIVACY_ENTRY, PRIVACY_TITLE, PRIVACY_BODY,
        ONBOARDING_TITLE, ONBOARDING_SUBTITLE,
        ONBOARDING_STEP1_TITLE, ONBOARDING_STEP1_BODY,
        ONBOARDING_STEP2_TITLE, ONBOARDING_STEP2_BODY,
        ONBOARDING_STEP3_TITLE, ONBOARDING_STEP3_BODY,
        ONBOARDING_PRIMARY, ONBOARDING_SECONDARY, ONBOARDING_FOOTER, ONBOARDING_REPLAY,
        STAGE_HUD_TITLE, STAGE_HUD_SUBTITLE, STAGE_EXIT, STAGE_OPEN_CONSOLE,
        STAGE_MARK_COUNTDOWN, STAGE_MARK_NOW, STAGE_RETAKE_CORNERS,
        STAGE_WAIT_PLANES, STAGE_WAIT_HEAD, STAGE_RESTORING_PROFILE,
        STAGE_SCENE_FAILED, STAGE_MARK_HINT,
        CALIB_DONE_HINT, STAGE_EXIT_FAILED,
        CAL_STATUS_TITLE, STATUS_NO_REFERENCE, STATUS_LOCKED_SHORT, STATUS_CALIBRATING, STATUS_CALIBRATED,
        STATUS_RECOVERING, STATUS_INVALID, STATUS_RESTORED,
        ENTER_STAGE, ENTER_STAGE_DESC, RECALIBRATE, RECALIBRATE_ARMED, RECALIBRATE_DESC,
        SECTION_ADJUSTMENTS, OPACITY_LABEL, SCALE_LABEL, ROTATION_LABEL,
        DECREASE_DESC, INCREASE_DESC, INK_LABEL, PAPER_WHITE_CONTRAST_HINT,
        LINE_ART_TOGGLE, LINE_ART_STRENGTH,
        LINE_ART_HINT, VISIBILITY_SHOW, VISIBILITY_HIDE, VISIBILITY_DESC,
        LOCK, UNLOCK, LOCK_DESC, KEYBOARD_HINT, STRENGTH_PERCENT,
    )
}

object TraceI18n {
    val ZH_CN: TraceCopy = TraceCopy(AppLanguage.ZH_CN, mapOf(
        TraceCopyKeys.BRAND to "TraceSpace",
        TraceCopyKeys.WORDMARK to "临摹台",
        TraceCopyKeys.TAGLINE to "MR 空间临摹 / 墙绘起型投影台",
        TraceCopyKeys.LOADING to "正在启动 TraceSpace…",
        TraceCopyKeys.NAV_LIBRARY to "图库",
        TraceCopyKeys.NAV_CALIBRATION to "校准页",
        TraceCopyKeys.NAV_SETTINGS to "设置",
        TraceCopyKeys.OPEN_CONSOLE to "调整窗",
        TraceCopyKeys.CLOSE_CONSOLE to "关闭调整窗",
        TraceCopyKeys.CONSOLE_TITLE to "调整控制台",
        TraceCopyKeys.CONSOLE_SUBTITLE to "与图库窗共享同一状态，实时同步",
        TraceCopyKeys.LANGUAGE_BUTTON to "EN",
        TraceCopyKeys.SWITCH_LANGUAGE_DESC to "切换到 English",
        TraceCopyKeys.SETTINGS_DESC to "设置",
        TraceCopyKeys.BACK to "返回",
        TraceCopyKeys.CANCEL to "取消",
        TraceCopyKeys.CONFIRM to "确认",
        TraceCopyKeys.RETRY to "重试",
        TraceCopyKeys.CLOSE to "关闭",
        TraceCopyKeys.LIBRARY_TITLE to "图库台",
        TraceCopyKeys.LIBRARY_SUBTITLE to "选一张原创线稿或本地图片，在 MR 透视里把它对齐到纸面或墙面。",
        TraceCopyKeys.FILTER_ALL to "全部",
        TraceCopyKeys.FILTER_BUNDLED to "内置线稿",
        TraceCopyKeys.FILTER_MINE to "我的导入",
        TraceCopyKeys.BUNDLED_SECTION to "原创线稿 · 16 张",
        TraceCopyKeys.IMPORTED_SECTION to "我的参考图",
        TraceCopyKeys.EMPTY_MINE_TITLE to "还没有导入图片",
        TraceCopyKeys.EMPTY_MINE_BODY to "从相册、U 盘或 GazeDrop 收件目录选一张图；导入后复制到应用私有目录，离线也能用。",
        TraceCopyKeys.EMPTY_MINE_ACTION to "选择图片",
        TraceCopyKeys.PICK_IMAGE to "选择图片",
        TraceCopyKeys.PICK_IMAGE_DESC to "用系统文件选择器选图（含 U 盘 / 文档提供方）",
        TraceCopyKeys.PICK_GAZEDROP to "GazeDrop 收件箱",
        TraceCopyKeys.PICK_GAZEDROP_DESC to "打开系统文件选择器，可进入 Download/GazeDrop 收件目录选图",
        TraceCopyKeys.IMPORTING to "正在导入并生成缩略图…",
        TraceCopyKeys.IMPORT_ERROR_UNREADABLE to "这张图片无法读取，请重新选择本机图片或 U 盘文件。",
        TraceCopyKeys.IMPORT_PICKER_FAILED to "系统文件选择器未能打开；也可以从文件或相册分享一张图片到描图台。",
        TraceCopyKeys.SOURCE_BUNDLED to "内置原创",
        TraceCopyKeys.SOURCE_SAF to "本地文件",
        TraceCopyKeys.SOURCE_GAZEDROP to "GazeDrop",
        TraceCopyKeys.SOURCE_SHARE to "分享接收",
        TraceCopyKeys.SOURCE_USB to "U 盘",
        TraceCopyKeys.SELECTED_LABEL to "当前参考",
        TraceCopyKeys.REMOVE_REFERENCE to "移除",
        TraceCopyKeys.REMOVE_REFERENCE_DESC to "删除应用内私有副本与索引，不删除设备上的原文件",
        TraceCopyKeys.REMOVE_CONFIRM_TITLE to "移除这张参考图？",
        TraceCopyKeys.REMOVE_CONFIRM_BODY to "将删除应用内的私有图片副本与缩略图；你设备上的原文件不会被删除。",
        TraceCopyKeys.REMOVE to "移除",
        TraceCopyKeys.START_CALIBRATION to "开始标定",
        TraceCopyKeys.START_CALIBRATION_DESC to "检查空间数据权限，进入三点标定舞台",
        TraceCopyKeys.OPEN_CALIBRATION_SHEET to "打印校准格",
        TraceCopyKeys.OPEN_CALIBRATION_SHEET_DESC to "查看并分享 A4 100 mm 校准页",
        TraceCopyKeys.ADJUSTMENT_SUMMARY to "当前调整",
        TraceCopyKeys.ADJ_OPACITY to "不透明度",
        TraceCopyKeys.ADJ_SCALE to "大小",
        TraceCopyKeys.ADJ_ROTATION to "旋转",
        TraceCopyKeys.ADJ_INK to "线稿色",
        TraceCopyKeys.ADJ_LOCKED to "已锁定",
        TraceCopyKeys.ADJ_HIDDEN to "已隐藏",
        TraceCopyKeys.PERMISSION_EXPLAIN to "标定需要「空间数据」权限：头显用它识别纸面 / 墙面的平面和头部位置，才能把线稿对齐到真实尺寸。应用不读取相机画面，图片不会离开头显。",
        TraceCopyKeys.PERMISSION_DENIED to "未授予「空间数据」权限，无法标定。请在系统设置中允许该权限，返回后点「重试」。",
        TraceCopyKeys.PERMISSION_RATIONALE_TITLE to "为什么需要空间数据权限？",
        TraceCopyKeys.PERMISSION_RATIONALE_CONTINUE to "继续",
        TraceCopyKeys.PERMISSION_RATIONALE_NOT_NOW to "暂不",
        TraceCopyKeys.OPEN_SYSTEM_SETTINGS to "打开系统设置",
        TraceCopyKeys.STAGE_NEED_PERMISSION to "需要空间数据权限",
        TraceCopyKeys.STAGE_NO_TRACKING to "当前系统未提供空间跟踪",
        TraceCopyKeys.STAGE_UNAVAILABLE to "空间跟踪暂不可用，请重试",
        TraceCopyKeys.READY_HINT to "第 1 步：点选一张线稿，准备好纸面后点「开始标定」；要精确尺寸，先到「校准页」打印 A4 校准格。",
        TraceCopyKeys.ART_THUMB_DESC_PREFIX to "线稿缩略图：",
        TraceCopyKeys.SELECTED_BADGE to "已选中",
        TraceCopyKeys.CAL_SHEET_TITLE to "打印校准格",
        TraceCopyKeys.CAL_SHEET_INTRO to "打印一张 A4 校准格，投影就能对齐到精确的 100 mm 方框；打印请选「实际大小 / 100%」。不打印也可以：任意 A4 纸、笔记本的三个角，或墙面上矩形区域的三个角都能标定。校准格四角都有 L 标记，标定只取左上、右上、左下，右下角仅用于核对。",
        TraceCopyKeys.CAL_STEP1_TITLE to "① 打印选实际大小",
        TraceCopyKeys.CAL_STEP1_BODY to "打印时选择「实际大小 / 100%」，关闭「适应页面」，否则 100 mm 方框会被缩放。",
        TraceCopyKeys.CAL_STEP2_TITLE to "② 尺量核对 100 mm",
        TraceCopyKeys.CAL_STEP2_BODY to "打印后用尺量方框边长，应为 100 mm；误差超过 2 mm 请重新打印，或标定后用「大小」微调补偿。",
        TraceCopyKeys.CAL_STEP3_TITLE to "③ 依次取三个 L 角",
        TraceCopyKeys.CAL_STEP3_BODY to "标定依次取方框的左上、右上、左下三个 L 形角标（右下角 L 不用取）；三个角必须在同一平面（同一张纸或同一面墙）。用普通纸或墙面时，对准矩形的三个物理角即可。",
        // 应用内 StepCard 已有 Jade 数字徽章，标题不再重复序号；带①②③的
        // CAL_STEP*_TITLE 仅用于 A4 PNG（PNG 上没有徽章，需要序号）。
        TraceCopyKeys.CAL_STEP1_CARD_TITLE to "打印选实际大小",
        TraceCopyKeys.CAL_STEP2_CARD_TITLE to "尺量核对 100 mm",
        TraceCopyKeys.CAL_STEP3_CARD_TITLE to "依次取三个 L 角",
        TraceCopyKeys.SHARE_SHEET to "分享校准页 PNG",
        TraceCopyKeys.SHARE_SHEET_DESC to "渲染并分享 A4 校准页 PNG",
        TraceCopyKeys.RENDERING_SHEET to "正在渲染校准页…",
        TraceCopyKeys.SHEET_SHARE_CHOOSER_TITLE to "分享校准页",
        TraceCopyKeys.SHEET_RENDER_FAILED to "校准页渲染失败，请重试。",
        TraceCopyKeys.SHEET_PREVIEW_DESC to "A4 校准格预览：100 mm 方框、四角 L 标记（标定取左上、右上、左下）、10 mm 网格与 0–100 mm 刻度",
        TraceCopyKeys.SHEET_PRINT_NOTE to "请用 100%（实际大小）打印在 A4 纸上",
        TraceCopyKeys.SHEET_CHECK_LABEL to "核对",
        TraceCopyKeys.SETTINGS_TITLE to "设置",
        TraceCopyKeys.SECTION_LANGUAGE to "语言",
        TraceCopyKeys.LANGUAGE_ZH to "简体中文",
        TraceCopyKeys.LANGUAGE_EN to "English",
        TraceCopyKeys.SECTION_ACCESSIBILITY to "显示与无障碍",
        TraceCopyKeys.REDUCE_TRANSPARENCY to "实底面板（降低透明度）",
        TraceCopyKeys.REDUCE_TRANSPARENCY_DESC to "所有玻璃面板改为不透明暖白 + 实色边，在复杂透视背景上更易读。",
        TraceCopyKeys.LARGE_FONT to "大字号",
        TraceCopyKeys.LARGE_FONT_DESC to "正文从 17 sp 放大到 19 sp；大字号下控件纵向堆叠，不截断。",
        TraceCopyKeys.REDUCE_MOTION to "减少动效",
        TraceCopyKeys.REDUCE_MOTION_DESC to "关闭非必要的过渡与 hover 位移（部分界面生效）；偏好会持久保存。",
        TraceCopyKeys.SECTION_FEEDBACK to "触觉与音效",
        TraceCopyKeys.HAPTICS to "取点触觉",
        TraceCopyKeys.HAPTICS_DESC to "捏合提交、取点成功、标定完成、锁定切换时给一次 ≤20 ms 短触觉；不可用设备静默。",
        TraceCopyKeys.SOUND to "取点音效",
        TraceCopyKeys.SOUND_DESC to "仅在上述提交时刻播放轻短提示音；hover、滑块拖动与聚焦零音效。",
        TraceCopyKeys.RETICLE to "准星刻线辅助",
        TraceCopyKeys.RETICLE_DESC to "Stage 中显示开口双色准星与角点高亮（随 Stage 标定步骤生效）。",
        TraceCopyKeys.SECTION_DEFAULTS to "新标定默认调整",
        TraceCopyKeys.DEFAULT_INK to "默认线稿色",
        TraceCopyKeys.DEFAULT_OPACITY to "默认不透明度",
        TraceCopyKeys.SECTION_ABOUT to "关于",
        TraceCopyKeys.ABOUT_VERSION to "版本",
        TraceCopyKeys.ABOUT_LICENSE to "许可与来源",
        TraceCopyKeys.ABOUT_LICENSE_BODY to "产品代码与 16 张原创线稿为 Apache-2.0；标定算法参考 MIT 许可的开源实现；PICO Spatial SDK 适用其专有许可。完整声明见仓库 ASSET_CREDITS.md 与 THIRD_PARTY_NOTICES.md。",
        TraceCopyKeys.ABOUT_ART to "素材与隐私",
        TraceCopyKeys.ABOUT_ART_BODY to "线稿与图标均为项目原创或 CC0，无第三方角色素材；提示音为代码合成 CC0。应用不申请 INTERNET，无账号、无遥测，图片只保存在头显私有目录。",
        TraceCopyKeys.ABOUT_OFFLINE to "离线",
        TraceCopyKeys.ABOUT_OFFLINE_BODY to "内置线稿、校准页生成、标定与全部调整离线可用；飞行模式下主流程不依赖网络。",
        TraceCopyKeys.VERSION_NAME to "0.1.0 (1)",
        TraceCopyKeys.PRIVACY_ENTRY to "隐私政策",
        TraceCopyKeys.PRIVACY_TITLE to "隐私政策",
        TraceCopyKeys.PRIVACY_BODY to "TraceSpace 临摹台是完全离线的 MR 空间描图工具。\n\n" +
            "1. 网络与账号：应用不申请 INTERNET 权限，没有账号，不收集遥测或使用统计；全部功能在飞行模式下可用。\n" +
            "2. 图片数据：你从相册（SAF）、U 盘、系统分享或 GazeDrop 收件目录选择的图片，会复制到应用私有目录 files/tracespace/references，缩略图存于 cache/thumb；图库索引、设置、标定档案与练习记录以 JSON 保存在同一私有目录。可在图库删除任意导入参考（同时删除私有副本与缩略图）；卸载应用会清除全部数据。\n" +
            "3. 空间数据权限：com.picovr.permission.SPATIAL_DATA 仅用于在本机识别纸面 / 墙面平面与头部姿态，以完成三点标定和锚点恢复；应用不读取相机帧，彩色透视由 PICO 系统合成。空间数据只在设备本地处理，不离开头显。\n" +
            "4. 第三方：PICO Spatial SDK 是运行时平台能力，适用 PICO 许可协议；应用不向任何第三方共享你的图片或空间数据。\n" +
            "5. 你的权利与反馈：如需查询、更正或删除数据，或提出隐私投诉，可在公开仓库提交 Issue：https://github.com/Boulea7/tracespace-xr/issues 。",
        TraceCopyKeys.ONBOARDING_TITLE to "三步，把线稿描到真实纸上",
        TraceCopyKeys.ONBOARDING_SUBTITLE to "TraceSpace 临摹台 · 全程离线，图片只保存在这台头显里",
        TraceCopyKeys.ONBOARDING_STEP1_TITLE to "① 选一张线稿",
        TraceCopyKeys.ONBOARDING_STEP1_BODY to "内置 16 张原创线稿，点卡片选中即可；也可以用「选择图片」导入相册或 U 盘里的图。GazeDrop 收件箱是本机文件投递目录，不用也没关系。",
        TraceCopyKeys.ONBOARDING_STEP2_TITLE to "② 准备纸面",
        TraceCopyKeys.ONBOARDING_STEP2_BODY to "最准的做法是到「校准页」打印 A4 校准格，打印时选「实际大小 100%」。没有打印机也可以：一张 A4 纸、笔记本，或墙面上矩形区域的三个角都能标定。",
        TraceCopyKeys.ONBOARDING_STEP3_TITLE to "③ 三点标定，开始描",
        TraceCopyKeys.ONBOARDING_STEP3_BODY to "点「开始标定」进入 MR 舞台，缓慢环顾让头显识别平面；按提示把准星依次对准左上、右上、左下三个角并取点。完成后调透明度、大小和颜色，照着投影描红。",
        TraceCopyKeys.ONBOARDING_PRIMARY to "开始选图",
        TraceCopyKeys.ONBOARDING_SECONDARY to "先看校准页",
        TraceCopyKeys.ONBOARDING_FOOTER to "无账号 · 不联网 · 不收集数据　隐私与反馈见「设置 → 隐私政策」",
        TraceCopyKeys.ONBOARDING_REPLAY to "重新查看使用引导",
        TraceCopyKeys.STAGE_HUD_TITLE to "MR 标定舞台",
        TraceCopyKeys.STAGE_HUD_SUBTITLE to "缓慢环顾，让头显识别纸面或墙面；然后按提示把准星依次对准矩形的三个角——打印页上的 L 角，或纸张 / 墙面的物理角。",
        TraceCopyKeys.STAGE_EXIT to "退出舞台",
        TraceCopyKeys.STAGE_OPEN_CONSOLE to "调整控制台",
        TraceCopyKeys.STAGE_MARK_COUNTDOWN to "倒计时取点",
        TraceCopyKeys.STAGE_MARK_NOW to "立即取点",
        TraceCopyKeys.STAGE_RETAKE_CORNERS to "重新取点",
        TraceCopyKeys.STAGE_WAIT_PLANES to "正在启动平面跟踪，请缓慢环顾，让头显识别纸面或墙面。",
        TraceCopyKeys.STAGE_WAIT_HEAD to "正在等待头部跟踪，请保持头部稳定。",
        TraceCopyKeys.STAGE_RESTORING_PROFILE to "正在恢复上次标定…",
        TraceCopyKeys.STAGE_SCENE_FAILED to "绘图表面无法显示，请退出后重新打开。",
        TraceCopyKeys.STAGE_MARK_HINT to "对准角点后，用手柄射线点「立即取点」（或捏合 / 扳机）；也可启动 3 秒倒计时，留出转头时间。键盘：Space / Enter 取点，H 隐藏，L 锁定，R 重标，Esc 退出。",
        TraceCopyKeys.CALIB_DONE_HINT to "标定完成。请核对投影线稿与纸面 100 mm 方框是否重合：偏大 / 偏小用「大小」微调；两条边不平行请「重新标定」。",
        TraceCopyKeys.STAGE_EXIT_FAILED to "退出失败，请按系统返回键，或再点一次退出。",
        TraceCopyKeys.CAL_STATUS_TITLE to "标定状态",
        TraceCopyKeys.STATUS_NO_REFERENCE to "待标定",
        TraceCopyKeys.STATUS_LOCKED_SHORT to "参考图已锁定",
        TraceCopyKeys.STATUS_CALIBRATING to "三点标定中",
        TraceCopyKeys.STATUS_CALIBRATED to "已标定",
        TraceCopyKeys.STATUS_RECOVERING to "跟踪恢复中",
        TraceCopyKeys.STATUS_INVALID to "标定失效",
        TraceCopyKeys.STATUS_RESTORED to "已恢复标定",
        TraceCopyKeys.ENTER_STAGE to "进入 MR 舞台",
        TraceCopyKeys.ENTER_STAGE_DESC to "打开彩色透视 Mixed Stage，进行三点标定与图层叠加",
        TraceCopyKeys.RECALIBRATE to "重新标定",
        TraceCopyKeys.RECALIBRATE_ARMED to "再点一次确认清除当前标定",
        TraceCopyKeys.RECALIBRATE_DESC to "清除当前标定并回到第 1 点；透明度 / 颜色等调整保留",
        TraceCopyKeys.SECTION_ADJUSTMENTS to "图层调整",
        TraceCopyKeys.OPACITY_LABEL to "不透明度",
        TraceCopyKeys.SCALE_LABEL to "大小",
        TraceCopyKeys.ROTATION_LABEL to "旋转",
        TraceCopyKeys.DECREASE_DESC to "减少",
        TraceCopyKeys.INCREASE_DESC to "增加",
        TraceCopyKeys.INK_LABEL to "线稿颜色",
        TraceCopyKeys.PAPER_WHITE_CONTRAST_HINT to "纸白线在浅色背景上对比度低：已开启线稿增强并把不透明度提到 85%，可手动改回。",
        TraceCopyKeys.LINE_ART_TOGGLE to "线稿增强（边缘提取）",
        TraceCopyKeys.LINE_ART_STRENGTH to "增强强度",
        TraceCopyKeys.LINE_ART_HINT to "后台处理为墨色线条 + 透明底；切换颜色只改着色，不重新处理。",
        TraceCopyKeys.VISIBILITY_SHOW to "显示参考图",
        TraceCopyKeys.VISIBILITY_HIDE to "隐藏参考图",
        TraceCopyKeys.VISIBILITY_DESC to "隐藏后可看纸上真实笔迹（快捷键 H）",
        TraceCopyKeys.LOCK to "锁定",
        TraceCopyKeys.UNLOCK to "解锁",
        TraceCopyKeys.LOCK_DESC to "锁定后变换 / 颜色 / 增强 / 重标禁用，仅隐藏显示与解锁可用（快捷键 L）",
        TraceCopyKeys.KEYBOARD_HINT to "键盘：←/→ 微调旋转（Shift ±5°）· H 隐藏 · L 锁定 · R 重标 · Esc 返回",
        TraceCopyKeys.STRENGTH_PERCENT to "%",
    ))

    val EN_US: TraceCopy = TraceCopy(AppLanguage.EN_US, mapOf(
        TraceCopyKeys.BRAND to "TraceSpace",
        TraceCopyKeys.WORDMARK to "Tracing Desk",
        TraceCopyKeys.TAGLINE to "MR spatial tracing & wall-projection desk",
        TraceCopyKeys.LOADING to "Starting TraceSpace…",
        TraceCopyKeys.NAV_LIBRARY to "Library",
        TraceCopyKeys.NAV_CALIBRATION to "Calibration",
        TraceCopyKeys.NAV_SETTINGS to "Settings",
        TraceCopyKeys.OPEN_CONSOLE to "Console",
        TraceCopyKeys.CLOSE_CONSOLE to "Close console",
        TraceCopyKeys.CONSOLE_TITLE to "Adjustment console",
        TraceCopyKeys.CONSOLE_SUBTITLE to "Shares one state with the library window · live sync",
        TraceCopyKeys.LANGUAGE_BUTTON to "中",
        TraceCopyKeys.SWITCH_LANGUAGE_DESC to "Switch to 简体中文",
        TraceCopyKeys.SETTINGS_DESC to "Settings",
        TraceCopyKeys.BACK to "Back",
        TraceCopyKeys.CANCEL to "Cancel",
        TraceCopyKeys.CONFIRM to "Confirm",
        TraceCopyKeys.RETRY to "Retry",
        TraceCopyKeys.CLOSE to "Close",
        TraceCopyKeys.LIBRARY_TITLE to "Library desk",
        TraceCopyKeys.LIBRARY_SUBTITLE to "Pick an original line art or a local image and align it to real paper or a wall in MR passthrough.",
        TraceCopyKeys.FILTER_ALL to "All",
        TraceCopyKeys.FILTER_BUNDLED to "Line art",
        TraceCopyKeys.FILTER_MINE to "My imports",
        TraceCopyKeys.BUNDLED_SECTION to "Original line art · 16",
        TraceCopyKeys.IMPORTED_SECTION to "My references",
        TraceCopyKeys.EMPTY_MINE_TITLE to "No imported images yet",
        TraceCopyKeys.EMPTY_MINE_BODY to "Choose an image from Photos, a USB drive or the GazeDrop inbox. It is copied into private app storage and works offline.",
        TraceCopyKeys.EMPTY_MINE_ACTION to "Choose image",
        TraceCopyKeys.PICK_IMAGE to "Choose image",
        TraceCopyKeys.PICK_IMAGE_DESC to "Pick an image with the system file picker (USB / document providers supported)",
        TraceCopyKeys.PICK_GAZEDROP to "GazeDrop inbox",
        TraceCopyKeys.PICK_GAZEDROP_DESC to "Open the system file picker; you can choose images from the Download/GazeDrop inbox folder",
        TraceCopyKeys.IMPORTING to "Importing and building thumbnail…",
        TraceCopyKeys.IMPORT_ERROR_UNREADABLE to "This image cannot be read. Please choose another local or USB image.",
        TraceCopyKeys.IMPORT_PICKER_FAILED to "The system file picker could not open; you can also share an image from Files or Photos into TraceSpace.",
        TraceCopyKeys.SOURCE_BUNDLED to "Original",
        TraceCopyKeys.SOURCE_SAF to "Local file",
        TraceCopyKeys.SOURCE_GAZEDROP to "GazeDrop",
        TraceCopyKeys.SOURCE_SHARE to "Shared",
        TraceCopyKeys.SOURCE_USB to "USB",
        TraceCopyKeys.SELECTED_LABEL to "Current reference",
        TraceCopyKeys.REMOVE_REFERENCE to "Remove",
        TraceCopyKeys.REMOVE_REFERENCE_DESC to "Delete the private copy and index; the original file on your device is kept",
        TraceCopyKeys.REMOVE_CONFIRM_TITLE to "Remove this reference?",
        TraceCopyKeys.REMOVE_CONFIRM_BODY to "The app's private image copy and thumbnail will be deleted. Your original file is not touched.",
        TraceCopyKeys.REMOVE to "Remove",
        TraceCopyKeys.START_CALIBRATION to "Start calibration",
        TraceCopyKeys.START_CALIBRATION_DESC to "Check spatial-data permission and enter the 3-point calibration stage",
        TraceCopyKeys.OPEN_CALIBRATION_SHEET to "Print calibration sheet",
        TraceCopyKeys.OPEN_CALIBRATION_SHEET_DESC to "View and share the A4 100 mm calibration sheet",
        TraceCopyKeys.ADJUSTMENT_SUMMARY to "Adjustments",
        TraceCopyKeys.ADJ_OPACITY to "Opacity",
        TraceCopyKeys.ADJ_SCALE to "Scale",
        TraceCopyKeys.ADJ_ROTATION to "Rotation",
        TraceCopyKeys.ADJ_INK to "Line color",
        TraceCopyKeys.ADJ_LOCKED to "Locked",
        TraceCopyKeys.ADJ_HIDDEN to "Hidden",
        TraceCopyKeys.PERMISSION_EXPLAIN to "Calibration needs Spatial Data permission so the headset can detect paper/wall planes and your head pose and align the art to real size. The app never reads camera frames; images stay on the headset.",
        TraceCopyKeys.PERMISSION_DENIED to "Spatial Data permission is required for calibration. Allow it in system settings, then return and tap Retry.",
        TraceCopyKeys.PERMISSION_RATIONALE_TITLE to "Why Spatial Data permission?",
        TraceCopyKeys.PERMISSION_RATIONALE_CONTINUE to "Continue",
        TraceCopyKeys.PERMISSION_RATIONALE_NOT_NOW to "Not now",
        TraceCopyKeys.OPEN_SYSTEM_SETTINGS to "Open system settings",
        TraceCopyKeys.STAGE_NEED_PERMISSION to "Spatial Data permission required",
        TraceCopyKeys.STAGE_NO_TRACKING to "Spatial tracking is not provided by this system",
        TraceCopyKeys.STAGE_UNAVAILABLE to "Spatial tracking is temporarily unavailable; please retry",
        TraceCopyKeys.READY_HINT to "Step 1: pick a line art and prepare your paper, then tap Start calibration. For an exact size, print the A4 sheet from the Calibration tab first.",
        TraceCopyKeys.ART_THUMB_DESC_PREFIX to "Line art thumbnail: ",
        TraceCopyKeys.SELECTED_BADGE to "Selected",
        TraceCopyKeys.CAL_SHEET_TITLE to "Print calibration sheet",
        TraceCopyKeys.CAL_SHEET_INTRO to "Print an A4 calibration sheet to align the projection to the exact 100 mm box; choose Actual size / 100% when printing. No printer? Any A4 sheet, notebook, or three corners of a rectangular wall area work. The sheet has four L marks; calibration uses top-left, top-right and bottom-left — the bottom-right mark is only for checking.",
        TraceCopyKeys.CAL_STEP1_TITLE to "1. Print at actual size",
        TraceCopyKeys.CAL_STEP1_BODY to "Choose Actual size / 100% and turn off Fit to page, or the 100 mm box will be scaled.",
        TraceCopyKeys.CAL_STEP2_TITLE to "2. Verify 100 mm",
        TraceCopyKeys.CAL_STEP2_BODY to "Measure the box edge after printing: it should be 100 mm. If the error exceeds 2 mm, reprint or compensate with Scale after calibration.",
        TraceCopyKeys.CAL_STEP3_TITLE to "3. Mark the three L corners",
        TraceCopyKeys.CAL_STEP3_BODY to "Mark the top-left, top-right and bottom-left L marks in order (the bottom-right L is not used). All three must lie on one plane — one sheet or one wall. With plain paper or a wall, aim at the three physical corners of the rectangle.",
        TraceCopyKeys.CAL_STEP1_CARD_TITLE to "Print at actual size",
        TraceCopyKeys.CAL_STEP2_CARD_TITLE to "Verify 100 mm",
        TraceCopyKeys.CAL_STEP3_CARD_TITLE to "Mark the three L corners",
        TraceCopyKeys.SHARE_SHEET to "Share sheet PNG",
        TraceCopyKeys.SHARE_SHEET_DESC to "Render and share the A4 calibration sheet PNG",
        TraceCopyKeys.RENDERING_SHEET to "Rendering calibration sheet…",
        TraceCopyKeys.SHEET_SHARE_CHOOSER_TITLE to "Share calibration sheet",
        TraceCopyKeys.SHEET_RENDER_FAILED to "Failed to render the calibration sheet; please retry.",
        TraceCopyKeys.SHEET_PREVIEW_DESC to "A4 sheet preview: 100 mm box, four L marks (calibration uses top-left, top-right, bottom-left), 10 mm grid and 0–100 mm ruler",
        TraceCopyKeys.SHEET_PRINT_NOTE to "Print on A4 at 100% (actual size)",
        TraceCopyKeys.SHEET_CHECK_LABEL to "Check",
        TraceCopyKeys.SETTINGS_TITLE to "Settings",
        TraceCopyKeys.SECTION_LANGUAGE to "Language",
        TraceCopyKeys.LANGUAGE_ZH to "简体中文",
        TraceCopyKeys.LANGUAGE_EN to "English",
        TraceCopyKeys.SECTION_ACCESSIBILITY to "Display & accessibility",
        TraceCopyKeys.REDUCE_TRANSPARENCY to "Opaque panels (Reduce transparency)",
        TraceCopyKeys.REDUCE_TRANSPARENCY_DESC to "All glass panels become opaque warm-white with solid edges for readability over the complex passthrough room.",
        TraceCopyKeys.LARGE_FONT to "Large text",
        TraceCopyKeys.LARGE_FONT_DESC to "Body text grows from 17 sp to 19 sp; controls stack vertically without truncation.",
        TraceCopyKeys.REDUCE_MOTION to "Reduce motion",
        TraceCopyKeys.REDUCE_MOTION_DESC to "Turns off non-essential transitions and hover movement (takes effect in parts of the UI); the preference is persisted.",
        TraceCopyKeys.SECTION_FEEDBACK to "Haptics & sound",
        TraceCopyKeys.HAPTICS to "Mark haptics",
        TraceCopyKeys.HAPTICS_DESC to "A single pulse of at most 20 ms on pinch commit, mark success, calibration done and lock toggle; silent when unavailable.",
        TraceCopyKeys.SOUND to "Mark sounds",
        TraceCopyKeys.SOUND_DESC to "Soft cues only on the commit moments above; silent on hover, slider drag and focus.",
        TraceCopyKeys.RETICLE to "Reticle guides",
        TraceCopyKeys.RETICLE_DESC to "Show the open two-color reticle and corner highlights in the Stage (takes effect with the Stage step).",
        TraceCopyKeys.SECTION_DEFAULTS to "Defaults for new calibrations",
        TraceCopyKeys.DEFAULT_INK to "Default line color",
        TraceCopyKeys.DEFAULT_OPACITY to "Default opacity",
        TraceCopyKeys.SECTION_ABOUT to "About",
        TraceCopyKeys.ABOUT_VERSION to "Version",
        TraceCopyKeys.ABOUT_LICENSE to "License & sources",
        TraceCopyKeys.ABOUT_LICENSE_BODY to "Product code and the 16 original line arts are Apache-2.0; the calibration approach follows an MIT-licensed open-source reference; the PICO Spatial SDK is under its proprietary license. Full notices: ASSET_CREDITS.md and THIRD_PARTY_NOTICES.md in the repository.",
        TraceCopyKeys.ABOUT_ART to "Assets & privacy",
        TraceCopyKeys.ABOUT_ART_BODY to "Line art and icons are original or CC0 with no third-party characters; the cue sound is code-synthesized CC0. The app declares no INTERNET permission, has no account or telemetry, and images stay in private headset storage.",
        TraceCopyKeys.ABOUT_OFFLINE to "Offline",
        TraceCopyKeys.ABOUT_OFFLINE_BODY to "Bundled line art, sheet generation, calibration and all adjustments work offline; the main flow does not need the network in airplane mode.",
        TraceCopyKeys.VERSION_NAME to "0.1.0 (1)",
        TraceCopyKeys.PRIVACY_ENTRY to "Privacy policy",
        TraceCopyKeys.PRIVACY_TITLE to "Privacy Policy",
        TraceCopyKeys.PRIVACY_BODY to "TraceSpace is a fully offline MR spatial tracing tool.\n\n" +
            "1. Network and accounts: the app declares no INTERNET permission, has no account and collects no telemetry or usage statistics; every feature works in airplane mode.\n" +
            "2. Image data: images you choose from Photos (SAF), a USB drive, system share or the GazeDrop inbox are copied into the app-private directory files/tracespace/references, with thumbnails in cache/thumb; the library index, settings, calibration profiles and practice records are stored as JSON in the same private directory. You can delete any imported reference from the library (its private copy and thumbnail are removed too); uninstalling the app erases all data.\n" +
            "3. Spatial Data permission: com.picovr.permission.SPATIAL_DATA is used only on-device to detect paper/wall planes and head pose for the 3-point calibration and anchor restore. The app never reads camera frames; color passthrough is composited by the PICO system. This data is processed locally and never leaves the headset.\n" +
            "4. Third parties: the PICO Spatial SDK is a runtime platform capability under the PICO license; the app does not share your images or spatial data with any third party.\n" +
            "5. Your rights and feedback: to access, correct or delete your data, or to file a privacy complaint, open an issue at https://github.com/Boulea7/tracespace-xr/issues.",
        TraceCopyKeys.ONBOARDING_TITLE to "Trace your line art onto real paper in 3 steps",
        TraceCopyKeys.ONBOARDING_SUBTITLE to "TraceSpace Tracing Desk · fully offline; your images stay on this headset",
        TraceCopyKeys.ONBOARDING_STEP1_TITLE to "1. Pick a reference",
        TraceCopyKeys.ONBOARDING_STEP1_BODY to "Choose from 16 built-in original line arts by tapping a card, or import your own image from Photos or a USB drive with Choose image. GazeDrop inbox is just a local file-drop folder — you can ignore it.",
        TraceCopyKeys.ONBOARDING_STEP2_TITLE to "2. Prepare a surface",
        TraceCopyKeys.ONBOARDING_STEP2_BODY to "For best accuracy, open the Calibration tab and print the A4 calibration sheet at Actual size / 100%. No printer? Any A4 sheet, notebook, or three corners of a rectangular area on a wall works.",
        TraceCopyKeys.ONBOARDING_STEP3_TITLE to "3. Calibrate and trace",
        TraceCopyKeys.ONBOARDING_STEP3_BODY to "Tap Start calibration to enter the MR stage and look around slowly so the headset finds the plane. Aim the reticle at the top-left, top-right and bottom-left corners in turn and mark each. Then adjust opacity, size and color and trace over the projection.",
        TraceCopyKeys.ONBOARDING_PRIMARY to "Start picking",
        TraceCopyKeys.ONBOARDING_SECONDARY to "View calibration sheet",
        TraceCopyKeys.ONBOARDING_FOOTER to "No account · no network · no data collection　Privacy & feedback in Settings → Privacy policy",
        TraceCopyKeys.ONBOARDING_REPLAY to "Replay the quick guide",
        TraceCopyKeys.STAGE_HUD_TITLE to "MR calibration stage",
        TraceCopyKeys.STAGE_HUD_SUBTITLE to "Look around slowly so the headset recognizes the paper or wall. Then follow the prompts and aim the reticle at three corners of the rectangle — the L marks on the printed sheet or the physical corners of paper or wall.",
        TraceCopyKeys.STAGE_EXIT to "Exit stage",
        TraceCopyKeys.STAGE_OPEN_CONSOLE to "Console",
        TraceCopyKeys.STAGE_MARK_COUNTDOWN to "Start countdown",
        TraceCopyKeys.STAGE_MARK_NOW to "Mark now",
        TraceCopyKeys.STAGE_RETAKE_CORNERS to "Retake corners",
        TraceCopyKeys.STAGE_WAIT_PLANES to "Starting plane tracking; look around slowly so the headset can recognize the paper or wall.",
        TraceCopyKeys.STAGE_WAIT_HEAD to "Waiting for head tracking; hold your head steady.",
        TraceCopyKeys.STAGE_RESTORING_PROFILE to "Restoring your last calibration…",
        TraceCopyKeys.STAGE_SCENE_FAILED to "The drawing surface could not be displayed; exit and reopen.",
        TraceCopyKeys.STAGE_MARK_HINT to "Aim at a corner, then point the controller ray at Mark now and press trigger / pinch; or start the 3-second countdown to give yourself time. Keyboard: Space / Enter mark, H hide, L lock, R recalibrate, Esc exit.",
        TraceCopyKeys.CALIB_DONE_HINT to "Calibration complete. Check that the projected art lines up with the 100 mm box on the sheet: use Scale to fix size, or Recalibrate if the edges are not parallel.",
        TraceCopyKeys.STAGE_EXIT_FAILED to "Could not exit the stage. Use the system back button or tap Exit again.",
        TraceCopyKeys.CAL_STATUS_TITLE to "Calibration status",
        TraceCopyKeys.STATUS_NO_REFERENCE to "Not calibrated yet",
        TraceCopyKeys.STATUS_LOCKED_SHORT to "Reference locked",
        TraceCopyKeys.STATUS_CALIBRATING to "Calibrating 3 points",
        TraceCopyKeys.STATUS_CALIBRATED to "Calibrated",
        TraceCopyKeys.STATUS_RECOVERING to "Recovering tracking",
        TraceCopyKeys.STATUS_INVALID to "Calibration invalid",
        TraceCopyKeys.STATUS_RESTORED to "Calibration restored",
        TraceCopyKeys.ENTER_STAGE to "Enter MR stage",
        TraceCopyKeys.ENTER_STAGE_DESC to "Open the color Mixed Stage for 3-point calibration and the overlay",
        TraceCopyKeys.RECALIBRATE to "Recalibrate",
        TraceCopyKeys.RECALIBRATE_ARMED to "Tap again to confirm clearing the current calibration",
        TraceCopyKeys.RECALIBRATE_DESC to "Clear the current calibration and return to corner 1; opacity and color are kept",
        TraceCopyKeys.SECTION_ADJUSTMENTS to "Layer adjustments",
        TraceCopyKeys.OPACITY_LABEL to "Opacity",
        TraceCopyKeys.SCALE_LABEL to "Scale",
        TraceCopyKeys.ROTATION_LABEL to "Rotation",
        TraceCopyKeys.DECREASE_DESC to "Decrease",
        TraceCopyKeys.INCREASE_DESC to "Increase",
        TraceCopyKeys.INK_LABEL to "Line color",
        TraceCopyKeys.PAPER_WHITE_CONTRAST_HINT to "Paper-white lines have low contrast on light surfaces: enhancement is on and opacity is set to 85%; you can change both back.",
        TraceCopyKeys.LINE_ART_TOGGLE to "Line-art enhancement (edge extraction)",
        TraceCopyKeys.LINE_ART_STRENGTH to "Enhancement strength",
        TraceCopyKeys.LINE_ART_HINT to "Processed in background to ink lines on a transparent background; switching color only re-tints.",
        TraceCopyKeys.VISIBILITY_SHOW to "Show reference",
        TraceCopyKeys.VISIBILITY_HIDE to "Hide reference",
        TraceCopyKeys.VISIBILITY_DESC to "Hide to inspect real strokes on paper (H)",
        TraceCopyKeys.LOCK to "Lock",
        TraceCopyKeys.UNLOCK to "Unlock",
        TraceCopyKeys.LOCK_DESC to "When locked, transform/color/enhance/recalibrate are disabled; only hide and unlock work (L)",
        TraceCopyKeys.KEYBOARD_HINT to "Keyboard: ←/→ nudge rotation (Shift ±5°) · H hide · L lock · R recalibrate · Esc back",
        TraceCopyKeys.STRENGTH_PERCENT to "%",
    ))

    fun copyFor(language: AppLanguage): TraceCopy =
        if (language == AppLanguage.EN_US) EN_US else ZH_CN
}
