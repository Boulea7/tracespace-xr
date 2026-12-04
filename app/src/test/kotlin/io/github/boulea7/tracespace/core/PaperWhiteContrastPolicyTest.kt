package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纸白对比度兜底纯策略门禁（ITEM 3 / SPEC §5.5 / glass P2）：
 * [AdjustmentsRules.paperWhiteFallback] 必须开启线稿增强并把不透明度抬到
 * ≥85% 地板；用户已设更高不透明度 / 已开增强时不得降低；除
 * lineArtEnabled / opacity 外的字段（颜色、大小、旋转、强度、锁定、可见）
 * 原样保留。W2 控制台与 Stage HUD 快捷色板共用本策略。
 */
class PaperWhiteContrastPolicyTest {

    @Test
    fun defaultAdjustmentsEnableEnhancementAndRaiseOpacityTo85() {
        val result = AdjustmentsRules.paperWhiteFallback(Adjustments())

        assertTrue("paper white fallback must enable line-art enhancement", result.lineArtEnabled)
        val floor = AdjustmentsRules.opacityFromPercent(
            AdjustmentsRules.PAPER_WHITE_FALLBACK_PERCENT,
        )
        assertTrue(
            "opacity must be at least 85% floor ($floor), was ${result.opacity}",
            result.opacity >= floor - 1e-6f,
        )
        // 默认 opacity 62% 低于地板：恰好抬到 85%。
        assertEquals(AdjustmentsRules.opacityFromPercent(85), result.opacity, 1e-6f)
        assertEquals(85, AdjustmentsRules.opacityPercent(result.opacity))
    }

    @Test
    fun alreadyHighOpacityAndEnhancementAreNotLowered() {
        val current = Adjustments(
            opacity = 0.92f,
            scale = 1.15f,
            rotationDeg = -12,
            ink = InkColor.VERMILION,
            lineArtEnabled = true,
            lineArtStrength = 64,
            locked = false,
            visible = true,
        )

        val result = AdjustmentsRules.paperWhiteFallback(current)

        assertTrue(result.lineArtEnabled)
        assertEquals(0.92f, result.opacity, 1e-6f)
        assertEquals(92, AdjustmentsRules.opacityPercent(result.opacity))
        // 其余字段一律不变。
        assertEquals(InkColor.VERMILION, result.ink)
        assertEquals(1.15f, result.scale, 1e-6f)
        assertEquals(-12, result.rotationDeg)
        assertEquals(64, result.lineArtStrength)
        assertEquals(false, result.locked)
        assertEquals(true, result.visible)
    }

    @Test
    fun highOpacityWithoutEnhancementOnlyEnablesEnhancement() {
        val current = Adjustments(opacity = 0.97f, lineArtEnabled = false)

        val result = AdjustmentsRules.paperWhiteFallback(current)

        assertTrue(result.lineArtEnabled)
        assertEquals(0.97f, result.opacity, 1e-6f)
    }

    @Test
    fun fallbackChangesOnlyEnhancementAndOpacity() {
        val current = Adjustments(
            opacity = 0.4f,
            scale = 1.4f,
            rotationDeg = 37,
            ink = InkColor.JADE,
            lineArtEnabled = false,
            lineArtStrength = 55,
            locked = true,
            visible = false,
        )

        val result = AdjustmentsRules.paperWhiteFallback(current)

        // 锁定 / 隐藏状态也不被策略改动（UI 在锁定时根本不触发选色）。
        assertEquals(current.ink, result.ink)
        assertEquals(current.scale, result.scale, 1e-6f)
        assertEquals(current.rotationDeg, result.rotationDeg)
        assertEquals(current.lineArtStrength, result.lineArtStrength)
        assertEquals(current.locked, result.locked)
        assertEquals(current.visible, result.visible)
        // 仅这两个字段按兜底规则变化。
        assertTrue(result.lineArtEnabled)
        assertEquals(AdjustmentsRules.opacityFromPercent(85), result.opacity, 1e-6f)
    }
}
