package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纸白选色兜底策略锁定（SPEC §5.5）：普通四色只改 ink；纸白自动打开
 * 线稿增强并把不透明度抬到 ≥85%（glass P2 轮与
 * [AdjustmentsRules.paperWhiteFallback] 统一口径），已更高的不透明度保留。
 */
class InkSelectionPolicyTest {

    @Test
    fun nonPaperWhiteOnlyChangesInk() {
        val current = Adjustments(
            ink = InkColor.INK_BLACK,
            opacity = 0.42f,
            lineArtEnabled = false,
            locked = false,
        )
        val next = InkSelectionPolicy.adjustmentsAfterInkSelected(current, InkColor.VERMILION)
        assertEquals(InkColor.VERMILION, next.ink)
        assertEquals(0.42f, next.opacity, 1e-6f)
        assertFalse(next.lineArtEnabled)
        assertEquals(current.locked, next.locked)
    }

    @Test
    fun paperWhiteEnablesEnhancementAndRaisesOpacityFloor() {
        val current = Adjustments(
            ink = InkColor.INK_BLACK,
            opacity = 0.62f,
            lineArtEnabled = false,
        )
        val next = InkSelectionPolicy.adjustmentsAfterInkSelected(current, InkColor.PAPER_WHITE)
        assertEquals(InkColor.PAPER_WHITE, next.ink)
        assertTrue("paper white must enable edge enhancement", next.lineArtEnabled)
        assertTrue(
            "paper white opacity must be at least ${InkSelectionPolicy.PAPER_WHITE_MIN_OPACITY}",
            next.opacity >= InkSelectionPolicy.PAPER_WHITE_MIN_OPACITY - 1e-6f,
        )
        assertEquals(AdjustmentsRules.opacityFromPercent(85), next.opacity, 1e-6f)
    }

    @Test
    fun paperWhiteKeepsHigherUserOpacity() {
        val current = Adjustments(
            ink = InkColor.JADE,
            opacity = 0.97f,
            lineArtEnabled = true,
            lineArtStrength = 80,
        )
        val next = InkSelectionPolicy.adjustmentsAfterInkSelected(current, InkColor.PAPER_WHITE)
        assertEquals(0.97f, next.opacity, 1e-6f)
        assertTrue(next.lineArtEnabled)
        assertEquals(80, next.lineArtStrength)
    }

    @Test
    fun policyOutputStaysWithinClampedLimits() {
        val current = Adjustments(opacity = 1f)
        val next = InkSelectionPolicy.adjustmentsAfterInkSelected(current, InkColor.PAPER_WHITE)
        assertTrue(next.opacity <= AdjustmentLimits.OPACITY_MAX + 1e-6f)
    }
}
