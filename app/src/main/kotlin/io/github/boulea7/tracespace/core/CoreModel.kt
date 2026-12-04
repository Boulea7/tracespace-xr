package io.github.boulea7.tracespace.core

/**
 * TraceSpace 纯 Kotlin 领域核心 —— 会话状态模型、枚举与不可变值对象。
 *
 * 本包不依赖任何 Android / Compose / PICO 类型，可直接在 JVM 单元测试中运行。
 * 产品规格：`docs/SPEC.md` §7（数据模型与持久化）、§5.4–§5.6（标定状态机）、
 * §8（双语与无障碍设置）。
 */

/** 应用语言。默认简中（SPEC §8：全 UI 简中默认 / English 即时切换）。 */
enum class AppLanguage(val wire: String) {
    ZH_CN("zh"),
    EN_US("en");

    companion object {
        fun fromWire(value: String?): AppLanguage =
            entries.firstOrNull { it.wire == value } ?: ZH_CN
    }
}

/**
 * 叠加线稿可选五色（SPEC §4 / §5.5）。[argb] 为不透明 ARGB 颜色，
 * 与 `docs/SPEC.md` 冻结色值一致；禁止黑色/深灰实色描边指面板边框，
 * 线稿墨色 `INK_BLACK #1F2A28` 是用户可选的描图线条色。
 */
enum class InkColor(val argb: Int, val wire: String, val displayNameZh: String, val displayNameEn: String) {
    INK_BLACK(0xFF1F2A28.toInt(), "ink_black", "墨黑", "Ink black"),
    INDIGO(0xFF1F3A8A.toInt(), "indigo", "靛蓝", "Indigo"),
    VERMILION(0xFFB3342A.toInt(), "vermilion", "朱红", "Vermilion"),
    JADE(0xFF1B6458.toInt(), "jade", "墨绿", "Jade"),
    PAPER_WHITE(0xFFF5F2E9.toInt(), "paper_white", "纸白", "Paper white");

    /**
     * 紧凑英文摘要名（Dock / HUD 单行调整摘要用）：墨黑在摘要里写作 "Ink"，
     * 避免 "Line color Ink black" 的重复；色板 contentDescription 仍用
     * [displayNameEn]（"Ink black"）保证颜色名完整。
     */
    val summaryNameEn: String
        get() = if (this == INK_BLACK) "Ink" else displayNameEn

    companion object {
        fun fromWire(value: String?): InkColor =
            entries.firstOrNull { it.wire == value } ?: INK_BLACK
    }
}

/** 参考图来源通道（SPEC §5.2 / §7.1）。 */
enum class SourceKind(val wire: String) {
    /** 内置 16 张原创线稿（不可删，storedFile 为空）。 */
    BUNDLED("bundled"),
    /** SAF `ACTION_OPEN_DOCUMENT` 选图（含 U 盘 / 文档提供方）。 */
    SAF("saf"),
    /** GazeDrop 收件目录 `Download/GazeDrop`。 */
    GAZEDROP("gazedrop"),
    /** 系统分享 VIEW/SEND 接收。 */
    SHARE("share"),
    /** U 盘 / 外部存储直接导入（与 SAF 同源但标记来源）。 */
    USB("usb");

    companion object {
        fun fromWire(value: String?): SourceKind =
            entries.firstOrNull { it.wire == value } ?: SAF
    }
}

/**
 * 标定总状态（SPEC §5.6 枚举）。
 *
 * 迁移由 [TraceSessionReducer] 与 Stage runtime 回调共同驱动：
 * NO_REFERENCE → CALIBRATING → CALIBRATED ⇄ RECOVERING → INVALID；
 * 跨会话锚点恢复成功为 RESTORED（之后中断恢复回 CALIBRATED）。
 */
enum class CalibrationStatus {
    NO_REFERENCE,
    CALIBRATING,
    CALIBRATED,
    RECOVERING,
    INVALID,
    RESTORED,
}

/** 三点标定步骤（SPEC §5.4）：左上 → 右上 → 左下 → 完成。 */
enum class CalibrationStep(val cornerIndex: Int, val guideKey: String) {
    AIM_TL(0, TraceStatusKey.CALIB_AIM_TL),
    AIM_TR(1, TraceStatusKey.CALIB_AIM_TR),
    AIM_BL(2, TraceStatusKey.CALIB_AIM_BL),
    DONE(3, TraceStatusKey.CALIB_DONE);

    /** 下一步；DONE 之后返回 null。 */
    fun next(): CalibrationStep? = entries.getOrNull(ordinal + 1)

    companion object {
        fun first(): CalibrationStep = AIM_TL
    }
}

/**
 * 角点进度文案使用的 **1 基当前角号**（onboarding §4.2 / cornerProgress 口径）：
 * 标定进行中返回当前步骤的 1 基角号 —— [CalibrationStep.AIM_TL] → 1、
 * [CalibrationStep.AIM_TR] → 2、[CalibrationStep.AIM_BL] → 3，与引导句点名的
 * 角位（左上 / 右上 / 左下）一一对应；[CalibrationStatus.CALIBRATED] /
 * [CalibrationStatus.RESTORED] 表示三点已完成，返回 3。
 *
 * 注意 [CalibrationStep.cornerIndex] 仍是 0 基（AIM_TL=0 / AIM_TR=1 /
 * AIM_BL=2），用于 [io.github.boulea7.tracespace.ui.console.CornerGuide] 的
 * 已完成 / 当前点语义与「重新取点」按钮显隐（`cornerIndex > 0`）；那些调用点
 * 不要改用本函数。只有「角点 n/3」这类面向用户的进度计数走本函数。
 */
fun cornerProgressNumber(status: CalibrationStatus, step: CalibrationStep): Int =
    when (status) {
        CalibrationStatus.CALIBRATED, CalibrationStatus.RESTORED -> 3
        else -> step.cornerIndex + 1
    }

/**
 * 标定拒绝 / 失效原因码。每个码对应 `TraceCopy` 中的一条完整中英句
 * （UI 层键表在 i18n 步骤补齐；核心只持有稳定键，不持有文案）。
 */
enum class CalibrationError(val key: String) {
    /** 无命中平面 / 无效表面。 */
    NO_SURFACE(TraceStatusKey.ERROR_NO_SURFACE),
    /** 取点头姿样本过期（>300 ms）或缺失。 */
    POSE_STALE(TraceStatusKey.ERROR_POSE_STALE),
    /** 两点不在同一 anchor / 平面。 */
    CROSS_PLANE(TraceStatusKey.ERROR_CROSS_PLANE),
    /** 两角间距超出 2 cm–3 m。 */
    EDGE_RANGE(TraceStatusKey.ERROR_EDGE_RANGE),
    /** 第三点偏斜超过 42%，纸边不接近直角。 */
    SKEW_NOT_RIGHT(TraceStatusKey.ERROR_SKEW),
    /** 高度边超出 2 cm–3 m。 */
    HEIGHT_RANGE(TraceStatusKey.ERROR_HEIGHT_RANGE),
    /** 重复点 / 重合点。 */
    DUPLICATE_POINT(TraceStatusKey.ERROR_DUPLICATE),
    /** 锚点被系统移除。 */
    ANCHOR_REMOVED(TraceStatusKey.INVALID_ANCHOR_REMOVED),
    /** 锚点 basis 相对基线任一轴位移 >1 mm（纸被移动）。 */
    ANCHOR_MOVED(TraceStatusKey.INVALID_ANCHOR_MOVED),
    /** 恢复的三点不被当前索引三角形覆盖。 */
    POINTS_NOT_COVERED(TraceStatusKey.INVALID_POINTS_NOT_COVERED),
    /** 头姿连续中断 >10 s 或平面 provider 停止。 */
    POSE_LOST(TraceStatusKey.INVALID_POSE_LOST);
}

/**
 * 稳定的状态文案键。UI 层 `TraceCopy` 必须为每个键提供 zh/en 完整句；
 * 核心与测试只依赖键常量，避免领域层出现用户可见字面量。
 */
object TraceStatusKey {
    const val READY = "status_ready"
    const val LANGUAGE_SWITCHED = "status_language_switched"

    const val CALIB_AIM_TL = "calib_aim_tl"
    const val CALIB_AIM_TR = "calib_aim_tr"
    const val CALIB_AIM_BL = "calib_aim_bl"
    const val CALIB_DONE = "calib_done"
    const val CALIB_COUNTDOWN = "calib_countdown"
    const val CALIB_CANCEL_COUNTDOWN = "calib_cancel_countdown"
    const val CALIB_RETAKE = "calib_retake"
    const val CALIB_EXIT = "calib_exit"

    const val ERROR_NO_SURFACE = "error_no_surface"
    const val ERROR_POSE_STALE = "error_pose_stale"
    const val ERROR_CROSS_PLANE = "error_cross_plane"
    const val ERROR_EDGE_RANGE = "error_edge_range"
    const val ERROR_SKEW = "error_skew_not_right"
    const val ERROR_HEIGHT_RANGE = "error_height_range"
    const val ERROR_DUPLICATE = "error_duplicate_point"

    const val RECOVERING = "status_recovering"
    const val RESTORED = "status_restored"
    const val INVALID_ANCHOR_REMOVED = "invalid_anchor_removed"
    const val INVALID_ANCHOR_MOVED = "invalid_anchor_moved"
    const val INVALID_POINTS_NOT_COVERED = "invalid_points_not_covered"
    const val INVALID_POSE_LOST = "invalid_pose_lost"

    const val RECALIBRATE_CONFIRM = "recalibrate_confirm"
    const val LOCKED_HINT = "adjust_locked_hint"
    const val DATA_RESTORED = "data_restored_from_backup"
    const val DATA_RESET = "data_reset_from_corrupt"

    /** 所有错误 / 失效键集合（i18n 键齐全性测试据此核对）。 */
    val ALL_ERROR_KEYS: Set<String> = CalibrationError.entries.map { it.key }.toSet()
}

/** 调整参数的冻结范围与默认值（SPEC §5.5 / §7.1）。 */
object AdjustmentLimits {
    const val OPACITY_MIN = 0f
    const val OPACITY_MAX = 1f
    const val OPACITY_DEFAULT = 0.62f

    const val SCALE_MIN = 0.25f
    const val SCALE_MAX = 2f
    const val SCALE_DEFAULT = 1f

    const val ROTATION_MIN_DEG = -180
    const val ROTATION_MAX_DEG = 180
    const val ROTATION_DEFAULT_DEG = 0
    const val ROTATION_STEP_DEG = 1
    const val ROTATION_SHIFT_STEP_DEG = 5

    const val STRENGTH_MIN = 0
    const val STRENGTH_MAX = 100
    const val STRENGTH_DEFAULT = 50

    /** 线稿增强强度防抖（SPEC §5.5）。 */
    const val LINE_ART_DEBOUNCE_MS: Long = 120L
}

/**
 * 不可变调整参数。所有不变量由 [AdjustmentsRules] 在领域变更边界 clamp；
 * 持久化解码同样经过 clamp，UI 与 Stage 同源读取本对象。
 */
data class Adjustments(
    /** 不透明度 0..1；UI 百分比 = `(opacity * 100)`，默认 62%。 */
    val opacity: Float = AdjustmentLimits.OPACITY_DEFAULT,
    /** 大小缩放 0.25..2.0（作用于旋转包围盒拟合尺寸）。 */
    val scale: Float = AdjustmentLimits.SCALE_DEFAULT,
    /** 旋转角度（整数度），规范化到 -180..180；旋转中心为图片中心。 */
    val rotationDeg: Int = AdjustmentLimits.ROTATION_DEFAULT_DEG,
    val ink: InkColor = InkColor.INK_BLACK,
    val lineArtEnabled: Boolean = false,
    /** 线稿增强强度 0..100。 */
    val lineArtStrength: Int = AdjustmentLimits.STRENGTH_DEFAULT,
    /** 锁定后变换 / 颜色 / 增强 / 重标被拒，仅隐藏显示与解锁可用。 */
    val locked: Boolean = false,
    /** 参考图可见性（快捷键 H）；隐藏时面板透明不绘制。 */
    val visible: Boolean = true,
)

/** clamp 与角度规范化规则（领域层唯一的参数不变量入口）。 */
object AdjustmentsRules {
    fun clampOpacity(value: Float): Float =
        value.coerceIn(AdjustmentLimits.OPACITY_MIN, AdjustmentLimits.OPACITY_MAX)

    fun clampScale(value: Float): Float =
        value.coerceIn(AdjustmentLimits.SCALE_MIN, AdjustmentLimits.SCALE_MAX)

    fun clampRotation(valueDeg: Int): Int =
        valueDeg.coerceIn(AdjustmentLimits.ROTATION_MIN_DEG, AdjustmentLimits.ROTATION_MAX_DEG)

    fun clampStrength(value: Int): Int =
        value.coerceIn(AdjustmentLimits.STRENGTH_MIN, AdjustmentLimits.STRENGTH_MAX)

    /** UI 不透明度百分比（0..100 整数）→ 领域 opacity 比率。 */
    fun opacityFromPercent(percent: Int): Float =
        clampOpacity(percent.coerceIn(0, 100) / 100f)

    /** 领域 opacity → UI 百分比（四舍五入到整数百分点）。 */
    fun opacityPercent(opacity: Float): Int =
        (clampOpacity(opacity) * 100f).let { kotlin.math.round(it).toInt() }.coerceIn(0, 100)

    /**
     * 角度增量规范化到 [-180, 180]。`+180` 与 `-180` 同朝向，
     * 跨越边界时回绕（如 179° + 1° → -180°）。
     */
    fun normalizeRotation(deg: Int): Int {
        val wrapped = ((deg + 180) % 360 + 360) % 360 - 180
        // 上式把 +180 映射为 -180（等价朝向）；直接设置的边界值仍由 clampRotation 保留 +180。
        return wrapped
    }

    fun rotateBy(currentDeg: Int, deltaDeg: Int): Int =
        normalizeRotation(currentDeg + deltaDeg)

    fun withOpacity(a: Adjustments, value: Float): Adjustments = a.copy(opacity = clampOpacity(value))
    fun withOpacityPercent(a: Adjustments, percent: Int): Adjustments =
        a.copy(opacity = opacityFromPercent(percent))
    fun withScale(a: Adjustments, value: Float): Adjustments = a.copy(scale = clampScale(value))
    fun withRotation(a: Adjustments, deg: Int): Adjustments = a.copy(rotationDeg = clampRotation(deg))
    fun rotate(a: Adjustments, deltaDeg: Int): Adjustments =
        a.copy(rotationDeg = rotateBy(a.rotationDeg, deltaDeg))
    fun withInk(a: Adjustments, ink: InkColor): Adjustments = a.copy(ink = ink)
    fun withLineArtEnabled(a: Adjustments, enabled: Boolean): Adjustments =
        a.copy(lineArtEnabled = enabled)
    fun withLineArtStrength(a: Adjustments, strength: Int): Adjustments =
        a.copy(lineArtStrength = clampStrength(strength))
    fun withLocked(a: Adjustments, locked: Boolean): Adjustments = a.copy(locked = locked)
    fun withVisible(a: Adjustments, visible: Boolean): Adjustments = a.copy(visible = visible)

    /**
     * 纸白选色的不透明度兜底地板（百分比）。纸白 `InkColor.PAPER_WHITE`
     * （#F5F2E9）与宣纸 / 亮墙明度几乎相同（对比度约 1.02:1），普通
     * ColorMatrix 通路下纸白线在亮背景近不可见；glass 评审 P2 轮统一钉在
     * 85%（SPEC §5.5「选纸白时自动建议增强 + 高不透明度」的可测口径）。
     */
    const val PAPER_WHITE_FALLBACK_PERCENT: Int = 85

    /**
     * 纸白对比度兜底纯策略：开启线稿边缘增强，并把不透明度抬到
     * [PAPER_WHITE_FALLBACK_PERCENT]% 地板；用户已开增强 / 已设更高不透明度
     * 时保留（[maxOf] 不降低），其余字段（颜色 / 缩放 / 旋转 / 强度 / 锁定 /
     * 可见性）原样保留。W2 控制台色板回调与 Stage HUD 快捷色板共用本策略。
     */
    fun paperWhiteFallback(a: Adjustments): Adjustments = a.copy(
        lineArtEnabled = true,
        opacity = maxOf(a.opacity, opacityFromPercent(PAPER_WHITE_FALLBACK_PERCENT)),
    )

    /** 解码 / 外部构造后的规范化副本，保证持久化数据也满足不变量。 */
    fun normalized(a: Adjustments): Adjustments = a.copy(
        opacity = clampOpacity(a.opacity),
        scale = clampScale(a.scale),
        rotationDeg = clampRotation(a.rotationDeg),
        lineArtStrength = clampStrength(a.lineArtStrength),
    )
}

/** 设置页模型（SPEC §5.7 / §7.2 `settings.json`）。 */
data class TraceSettings(
    val language: AppLanguage = AppLanguage.ZH_CN,
    /** 新标定完成时套用的默认调整。 */
    val defaultOpacity: Float = AdjustmentLimits.OPACITY_DEFAULT,
    val defaultScale: Float = AdjustmentLimits.SCALE_DEFAULT,
    val defaultRotationDeg: Int = AdjustmentLimits.ROTATION_DEFAULT_DEG,
    val defaultInk: InkColor = InkColor.INK_BLACK,
    val defaultLineArtEnabled: Boolean = false,
    val defaultLineArtStrength: Int = AdjustmentLimits.STRENGTH_DEFAULT,
    /** 实底面板（Reduce Transparency）。 */
    val reduceTransparency: Boolean = false,
    /** 大字号（19 sp 两档）。 */
    val largeFont: Boolean = false,
    /** 减少动效。 */
    val reduceMotion: Boolean = false,
    /** 取点 / 标定 / 锁定短触觉开关。 */
    val hapticsEnabled: Boolean = true,
    /** 轻音效开关。 */
    val soundEnabled: Boolean = true,
    /** 准星刻线辅助开关。 */
    val reticleEnabled: Boolean = true,
    /** 首启三步引导是否已看过（首次启动 false → 显示 OnboardingGuide；设置页可重看置回 false）。 */
    val onboardingSeen: Boolean = false,
) {
    /** 用默认调整构造一份 [Adjustments]（新标定完成时套用，SPEC §5.7）。 */
    fun defaultAdjustments(): Adjustments = Adjustments(
        opacity = AdjustmentsRules.clampOpacity(defaultOpacity),
        scale = AdjustmentsRules.clampScale(defaultScale),
        rotationDeg = AdjustmentsRules.clampRotation(defaultRotationDeg),
        ink = defaultInk,
        lineArtEnabled = defaultLineArtEnabled,
        lineArtStrength = AdjustmentsRules.clampStrength(defaultLineArtStrength),
    )

    fun normalized(): TraceSettings = copy(
        defaultOpacity = AdjustmentsRules.clampOpacity(defaultOpacity),
        defaultScale = AdjustmentsRules.clampScale(defaultScale),
        defaultRotationDeg = AdjustmentsRules.clampRotation(defaultRotationDeg),
        defaultLineArtStrength = AdjustmentsRules.clampStrength(defaultLineArtStrength),
    )
}

/**
 * 图库参考条目（SPEC §7.1）。
 *
 * 导入图的 [storedFile] 是相对 `filesDir/tracespace/` 的私有副本路径
 * （`references/<id>.<ext>`）；内置线稿为 null，从矢量资源 / assets 渲染。
 */
data class ReferenceItem(
    val id: String,
    /** 默认（中文）显示名；英文见 [nameEn]。 */
    val displayName: String,
    val sourceKind: SourceKind,
    val sourceUri: String? = null,
    val storedFile: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val addedAtEpochMs: Long = 0L,
    val license: String? = null,
    val nameEn: String? = null,
    val category: String? = null,
) {
    val isBundled: Boolean get() = sourceKind == SourceKind.BUNDLED

    fun displayNameFor(language: AppLanguage): String =
        if (language == AppLanguage.EN_US && !nameEn.isNullOrBlank()) nameEn!! else displayName
}

/**
 * 应用级会话状态（SPEC §7.1 的纯 Kotlin 版本）。
 *
 * Android 层的 `TraceSessionController` 持有本状态并通过 StateFlow 暴露；
 * 所有变更必须经 [TraceSessionReducer]，UI 不直接持有可变参数。
 */
data class TraceSessionState(
    val language: AppLanguage = AppLanguage.ZH_CN,
    val references: List<ReferenceItem> = emptyList(),
    val currentId: String? = null,
    val adjustments: Adjustments = Adjustments(),
    val calibrationStatus: CalibrationStatus = CalibrationStatus.NO_REFERENCE,
    val calibrationStep: CalibrationStep = CalibrationStep.AIM_TL,
    val invalidReason: CalibrationError? = null,
    /**
     * 单次取点被 [CalibrationMachine] 拒绝时的短时反馈原因（对齐参考内核
     * `TraceTracking.showFeedback` 的反馈窗；本产品窗口已加长到 3.5 s 以容纳
     * 20–30 字补救句）。与 [invalidReason] 不同：它不改变标定总状态 / 步骤，
     * 已取 marks 保留；Stage runtime 到时派发 `CalibrationFeedback(null)`
     * 清除。[calibFeedbackSeq] 自增以保证同一错误连续出现时 HUD 反馈区重新触发。
     */
    val calibFeedback: CalibrationError? = null,
    val calibFeedbackSeq: Long = 0L,
    /** 当前状态文案键（[TraceStatusKey]），可配合 [statusArg]（角点序号 0..2）。 */
    val statusKey: String? = TraceStatusKey.READY,
    val statusArg: Int? = null,
    val settings: TraceSettings = TraceSettings(),
    val consoleOpen: Boolean = false,
    val stageOpen: Boolean = false,
) {
    val current: ReferenceItem? get() = references.firstOrNull { it.id == currentId }

    /** 叠加当前是否允许可见几何：仅 CALIBRATED / RESTORED 且有 frame 由上层判定；
     *  状态层面 INVALID / RECOVERING / CALIBRATING / NO_REFERENCE 都不得显示错位图像。 */
    val overlayStatusAllowsRender: Boolean
        get() = calibrationStatus == CalibrationStatus.CALIBRATED ||
            calibrationStatus == CalibrationStatus.RESTORED

    companion object {
        /**
         * 首帧同步可用的初始状态：内置 16 张原创线稿入库，默认选中银杏
         * （SPEC §5.1：W1 首帧即显示默认选中的银杏线稿，不依赖存储加载）。
         */
        fun initial(): TraceSessionState = TraceSessionState(
            language = AppLanguage.ZH_CN,
            references = BundledLineArt.items,
            currentId = BundledLineArt.DEFAULT_ID,
            adjustments = Adjustments(),
            calibrationStatus = CalibrationStatus.NO_REFERENCE,
            statusKey = TraceStatusKey.READY,
        )
    }
}
