package io.github.boulea7.tracespace.tokens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * TraceSpace 白色液态玻璃主题令牌（SPEC §4 设计基调）。
 *
 * 材质配方落地自项目自有 White Liquid Glass v1
 * （`pico-design-lab/glass/v1/compose/GlassTokens.kt`：四层玻璃、1.5 dp 反光
 * 渐变边、暖调阴影、同心圆角、60 dp 热区、空间字阶），色板按 SPEC 冻结值
 * 重新落为「描图纸 + 木桌 / 墨绿」语言：
 * - 宣纸暖白 `Paper #F7F4EC`、实底降级 `#FBF8F1`；
 * - 墨色文字 `Ink #203632`（深墨绿，不是纯黑）；
 * - 墨绿主色 Jade `#1B6458`（每屏唯一 prominent 主按钮 / 选中态 / 进度）；
 * - 雾绿玻璃 Frost `#CCDFEAE5`（次级按钮 / 铬件）；
 * - 五色可选线稿与 `core.InkColor` 的 ARGB 一一对应。
 *
 * 全套件没有任何黑色 / 深灰实色描边：玻璃边是 [EdgeLight] 反光渐变；
 * 「实底面板」降级用 1 dp [HairlineStrong] 暖墨低透明发丝边。
 * 所有屏幕只允许引用本对象取值，不散落硬编码色值 / 尺寸。
 */
object TraceTokens {

    // ==================================================================
    // 1. 间距（4 dp 基准）与眼手热区契约
    // ==================================================================
    val Space4: Dp = 4.dp
    val Space8: Dp = 8.dp
    val Space12: Dp = 12.dp
    val Space16: Dp = 16.dp
    val Space20: Dp = 20.dp
    val Space24: Dp = 24.dp
    val Space32: Dp = 32.dp
    val Space40: Dp = 40.dp
    val Space48: Dp = 48.dp

    val GapMin: Dp = 16.dp          // 相邻可点控件间距下限
    val CardPadding: Dp = 20.dp
    val WindowPadding: Dp = 24.dp
    val SectionGap: Dp = 24.dp
    val DestructiveGap: Dp = 24.dp  // 破坏性操作间隔 ≥24 dp

    val HitMin: Dp = 60.dp          // 注视 + 捏合最小可点区域
    val HitSm: Dp = 52.dp
    val IconButtonSize: Dp = 60.dp
    val ButtonMinHeight: Dp = 60.dp

    // 窗口 / 第二窗口尺寸（SPEC §6）。W1 默认高度按评审纵向预算重排提到 820 dp
    // （Manifest pico.spatial.windowcontainer.defaultsize 同步），保证默认尺寸下
    // 图库网格在压缩铬件后仍有充足可见行数；用户仍可自由缩放窗口。
    val MainWindowDefaultWidth: Dp = 1120.dp
    val MainWindowDefaultHeight: Dp = 820.dp
    val ConsoleWidth: Dp = 620.dp
    val ConsoleHeight: Dp = 720.dp
    val ConsoleMinWidth: Dp = 480.dp
    val StageHudWidth: Dp = 556.dp
    val StageHudMaxHeight: Dp = 400.dp
    val ReticlePanelMeters: Float = 0.12f
    val ReticleTargetMm: Int = 8

    // ==================================================================
    // 2. 同心圆角（外窗 32 / 面板 24 / 行 18 / 控件 16 / 图标砖 14）
    // ==================================================================
    val RadiusWindow: Dp = 32.dp
    val RadiusPanel: Dp = 24.dp
    val RadiusRow: Dp = 18.dp
    val RadiusControl: Dp = 16.dp
    val RadiusIcon: Dp = 14.dp
    val RadiusTile: Dp = 15.dp
    val RadiusToast: Dp = 20.dp
    val RadiusPill: Dp = 999.dp
    val RimWidth: Dp = 1.5.dp

    // ==================================================================
    // 3. 纸面 / 墨色板（SPEC §4 冻结 hex；ARGB 1:1）
    // ==================================================================
    val Paper: Color = Color(0xFFF7F4EC)          // 宣纸暖白（窗口兜底）
    val Paper1: Color = Color(0xFFFAF8F3)         // 最浅奶白
    val Paper2: Color = Color(0xFFFFFDF8)        // 最高亮纸面（卡片 / 模态）
    val OpaqueWindow: Color = Color(0xFFFBF8F1)   // 降低透明度：实底暖白（SPEC §8）
    val OpaquePanel: Color = Color(0xFFFBF8F1)
    val OpaqueCard: Color = Color(0xFFF7F4EC)

    val Ink1: Color = Color(0xFF203632)           // 墨色主文字 #203632
    val Ink2: Color = Color(0xFF455E58)           // 次文字（雾墨绿）
    val Ink3: Color = Color(0xFF5C6B66)           // 弱文字（≥4.5:1 on glass）
    val Ink4: Color = Color(0xFF7A857F)          // 占位 / 更弱说明
    val InkOnJade: Color = Color(0xFFF7F4EC)     // Jade 面上的暖白文字

    // 品牌主色：墨绿 Jade（每屏唯一 prominent 主按钮）
    val Jade: Color = Color(0xFF1B6458)          // #1B6458
    val JadeStrong: Color = Color(0xFF145047)    // 按压 / 渐变下端
    val JadeSoft: Color = Color(0x1F1B6458)       // rgba(27,100,88,.12)
    val JadeMist: Color = Color(0xFFDCEAE4)       // 柔绿实底（选中砖 / 徽标底）
    val JadeMistInk: Color = Color(0xFF145047)

    // 雾绿玻璃（SPEC §4 次级玻璃 / 次级按钮底）
    val FrostGlass: Color = Color(0xCCDFEAE5)    // #CCDFEAE5
    val FrostSolid: Color = Color(0xFFDFEAE5)
    val FrostTrack: Color = Color(0xFFC4D4CE)

    // 语义色（文字用加深档保证对比；soft 为低透明 / 柔底）
    val Success: Color = Color(0xFF2F6B45)
    val SuccessSoft: Color = Color(0xFFE3F0E8)
    val Warning: Color = Color(0xFF8A6116)
    val WarningSoft: Color = Color(0xFFF6ECD6)
    val Danger: Color = Color(0xFFB3342A)        // 朱红（也是可选线稿色之一）
    val DangerStrong: Color = Color(0xFF8E2A22)
    val DangerSoft: Color = Color(0xFFF6E2DE)

    // 五色可选线稿（与 core.InkColor 冻结 ARGB 一致；这是描图线条色，
    // 不是面板描边，不受「禁止黑色实色描边」门禁约束）。
    val LineInkBlack: Color = Color(0xFF1F2A28)
    val LineIndigo: Color = Color(0xFF1F3A8A)
    val LineVermilion: Color = Color(0xFFB3342A)
    val LineJade: Color = Color(0xFF1B6458)
    val LinePaperWhite: Color = Color(0xFFF5F2E9)

    // ==================================================================
    // 4. 玻璃材质四层（alpha 取自 Glass v1 CSS rgba 配方，色调换 TraceSpace）
    // ==================================================================
    val GlassWindow: Color = Color(0xDBF7F4EC)    // 主阅读窗 86% 宣纸暖白
    val GlassWindowStrong: Color = Color(0xF0FBF8F1) // 模态 / 强阅读面 94%
    val GlassCard: Color = Color(0xB8FFFDF8)      // 面板内卡 / 行 72%
    val GlassPlate: Color = Color(0x94FFFFFF)     // 轻内容层 58% 白
    val GlassCardHover: Color = Color(0xEBFFFEFA) // 卡片 hover 92%
    val GlassPill: Color = Color(0xCCDFEAE5)      // 铬件 / 胶囊 = 雾绿玻璃
    val GlassChromeStrong: Color = Color(0xCCFDFBF7)
    val GlassInput: Color = Color(0xA8FFFFFF)
    val GlassScrim: Color = Color(0x42203632)     // 模态遮罩（墨绿暖黑 26%）

    // 既有屏幕语义成员名
    val TextPrimary: Color = Ink1
    val TextSecondary: Color = Ink2
    val TextMuted: Color = Ink3
    val TextPlaceholder: Color = Ink4
    val AccentSurface: Color = Jade
    val AccentSurfacePressed: Color = JadeStrong
    val AccentInk: Color = InkOnJade
    val GlassSurface: Color = GlassCard
    val GlassElevated: Color = GlassWindowStrong

    val OkSurface: Color = SuccessSoft
    val OkInk: Color = Success
    val WarnSurface: Color = WarningSoft
    val WarnInk: Color = Warning
    val DangerSurface: Color = DangerSoft
    val DangerInk: Color = DangerStrong

    // 滑块 / 进度 / 开关轨道
    val ControlTrack: Color = FrostTrack
    val ControlProgress: Color = Jade
    val Thumb: Color = Color(0xFFFFFFFF)
    val SwitchUncheckedTrack: Color = Color(0xFFD8DCD4)

    // 分隔线 / 轨道：暖墨低透明，绝不用黑色描边
    val Hairline: Color = Color(0x26203632)      // rgba(32,54,50,.15)
    val HairlineStrong: Color = Color(0x3D203632) // rgba(32,54,50,.24)
    val Track: Color = Color(0x1F203632)

    // ==================================================================
    // 5. 光学画笔：左上柔光箱 + 右下暖反弹；1.5 dp 反光渐变边
    // ==================================================================
    val FaceLight: Brush = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.90f),
        0.42f to Color.White.copy(alpha = 0.10f),
        0.56f to Color.Transparent,
        1.00f to Color(0x40FFF0DB), // 右下暖色环境反弹
    )

    val EdgeLight: Brush = Brush.linearGradient(
        0.00f to Color(0xFAFFFFFF),
        0.14f to Color(0xB8FFFFFF),
        0.38f to Color(0x2EFFFFFF),
        0.52f to Color(0x0DFFFFFF),
        0.74f to Color(0x4DFFFFFF),
        1.00f to Color(0xD1FFFFFF),
    )

    // ==================================================================
    // 6. 阴影（暖墨绿 tint 的 Compose elevation 映射）
    // ==================================================================
    val ShadowTint: Color = Color(0x4D203632)
    val ShadowPanelElevation: Dp = 10.dp
    val ShadowFloatElevation: Dp = 8.dp
    val ShadowControlElevation: Dp = 4.dp

    // ==================================================================
    // 7. 字阶（空间臂长阅读：正文 17 sp Medium；大字号档 fontScale≈1.12 → 19 sp）
    // ==================================================================
    val DisplaySize = 34.sp
    val TitleSize = 22.sp
    val TitleSmSize = 19.sp
    val BodySize = 17.sp
    val MetaSize = 15.sp
    val CaptionSize = 13.sp

    val BodyWeight: FontWeight = FontWeight.Medium
    val StrongWeight: FontWeight = FontWeight.SemiBold
    val RegularWeight: FontWeight = FontWeight.Normal
    val BoldWeight: FontWeight = FontWeight.Bold

    /** 大字号档缩放：17 sp 正文 → 约 19 sp（SPEC §8 两档）。 */
    const val LARGE_FONT_SCALE: Float = 19f / 17f

    // ==================================================================
    // 8. 动效（减少动效设置下屏幕退化为即时切换 / 纯淡入）
    // ==================================================================
    const val DurFastMs: Int = 150
    const val DurBaseMs: Int = 220

    fun <T> contentSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/** 强制 60×60 dp 眼手捏合热区。 */
fun Modifier.traceHitTarget(): Modifier =
    this.sizeIn(minWidth = TraceTokens.HitMin, minHeight = TraceTokens.HitMin)

/**
 * TraceSpace 统一白色液态玻璃承载面。
 *
 * 暖调投影 → clip → 暖纸半透填充 → [TraceTokens.FaceLight] 打光 →
 * 1.5 dp [TraceTokens.EdgeLight] 反光渐变边（光边，禁止黑 / 深灰实色描边）。
 *
 * @param opaque 「实底面板（Reduce Transparency）」无障碍降级：填充不透明
 *   [TraceTokens.OpaqueWindow] 系 + 1 dp [TraceTokens.HairlineStrong] 暖发丝边。
 */
fun Modifier.traceGlassSurface(
    shape: Shape = RoundedCornerShape(TraceTokens.RadiusPanel),
    fill: Color = TraceTokens.GlassSurface,
    opaque: Boolean = false,
    rim: Brush = TraceTokens.EdgeLight,
    faceLight: Brush = TraceTokens.FaceLight,
    elevation: Dp = TraceTokens.ShadowPanelElevation,
    shadowTint: Color = TraceTokens.ShadowTint,
): Modifier {
    if (opaque) {
        return this
            .clip(shape)
            .background(fill.copy(alpha = 1f))
            .border(width = 1.dp, color = TraceTokens.HairlineStrong, shape = shape)
    }
    return this
        .shadow(elevation, shape, clip = false, ambientColor = shadowTint, spotColor = shadowTint)
        .clip(shape)
        .background(fill)
        .background(faceLight)
        .border(width = TraceTokens.RimWidth, brush = rim, shape = shape)
}
