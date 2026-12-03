package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdjustmentsTest {

    @Test
    fun defaultsMatchSpec() {
        val a = Adjustments()
        assertEquals(0.62f, a.opacity, 1e-6f)
        assertEquals(1f, a.scale, 1e-6f)
        assertEquals(0, a.rotationDeg)
        assertEquals(InkColor.INK_BLACK, a.ink)
        assertEquals(false, a.lineArtEnabled)
        assertEquals(50, a.lineArtStrength)
        assertEquals(false, a.locked)
        assertEquals(true, a.visible)
    }

    @Test
    fun opacityPercentMapsBothWays() {
        assertEquals(62, AdjustmentsRules.opacityPercent(0.62f))
        assertEquals(0.62f, AdjustmentsRules.opacityFromPercent(62), 1e-6f)
        assertEquals(0f, AdjustmentsRules.opacityFromPercent(-10), 1e-9f)
        assertEquals(1f, AdjustmentsRules.opacityFromPercent(150), 1e-9f)
        assertEquals(0, AdjustmentsRules.opacityPercent(0f))
        assertEquals(100, AdjustmentsRules.opacityPercent(1f))
    }

    @Test
    fun clampsAllRanges() {
        val a = Adjustments()
        assertEquals(0f, AdjustmentsRules.withOpacity(a, -2f).opacity, 1e-9f)
        assertEquals(1f, AdjustmentsRules.withOpacity(a, 5f).opacity, 1e-9f)
        assertEquals(0.25f, AdjustmentsRules.withScale(a, 0.01f).scale, 1e-9f)
        assertEquals(2f, AdjustmentsRules.withScale(a, 99f).scale, 1e-9f)
        assertEquals(-180, AdjustmentsRules.withRotation(a, -999).rotationDeg)
        assertEquals(180, AdjustmentsRules.withRotation(a, 999).rotationDeg)
        assertEquals(0, AdjustmentsRules.withLineArtStrength(a, -1).lineArtStrength)
        assertEquals(100, AdjustmentsRules.withLineArtStrength(a, 101).lineArtStrength)
    }

    @Test
    fun rotationStepAndWrap() {
        val a = Adjustments()
        assertEquals(1, AdjustmentsRules.rotate(a, 1).rotationDeg)
        assertEquals(-1, AdjustmentsRules.rotate(a, -1).rotationDeg)
        // Shift ±5 steps are just larger deltas from the UI/keyboard layer.
        assertEquals(5, AdjustmentsRules.rotate(a, 5).rotationDeg)
        // 179 + 1 wraps to the equivalent -180 orientation.
        val at179 = AdjustmentsRules.withRotation(a, 179)
        assertEquals(-180, AdjustmentsRules.rotate(at179, 1).rotationDeg)
        val atMinus180 = AdjustmentsRules.withRotation(a, -180)
        assertEquals(179, AdjustmentsRules.rotate(atMinus180, -1).rotationDeg)
        // Direct set keeps the inclusive boundary values.
        assertEquals(180, AdjustmentsRules.withRotation(a, 180).rotationDeg)
        assertEquals(-180, AdjustmentsRules.withRotation(a, -180).rotationDeg)
    }

    @Test
    fun normalizedCopyClampsDecodedValues() {
        val raw = Adjustments(opacity = 3f, scale = 0.01f, rotationDeg = 400, lineArtStrength = 250)
        val n = AdjustmentsRules.normalized(raw)
        assertEquals(1f, n.opacity, 1e-9f)
        assertEquals(0.25f, n.scale, 1e-9f)
        assertEquals(180, n.rotationDeg)
        assertEquals(100, n.lineArtStrength)
    }

    @Test
    fun settingsDefaultAdjustmentsCarryDefaults() {
        val settings = TraceSettings()
        val adj = settings.defaultAdjustments()
        assertEquals(0.62f, adj.opacity, 1e-6f)
        assertEquals(InkColor.INK_BLACK, adj.ink)
        assertEquals(50, adj.lineArtStrength)
    }

    @Test
    fun inkColorsMatchFrozenPalette() {
        assertEquals(0xFF1F2A28.toInt(), InkColor.INK_BLACK.argb)
        assertEquals(0xFF1F3A8A.toInt(), InkColor.INDIGO.argb)
        assertEquals(0xFFB3342A.toInt(), InkColor.VERMILION.argb)
        assertEquals(0xFF1B6458.toInt(), InkColor.JADE.argb)
        assertEquals(0xFFF5F2E9.toInt(), InkColor.PAPER_WHITE.argb)
        assertEquals(InkColor.JADE, InkColor.fromWire("jade"))
        assertEquals(InkColor.INK_BLACK, InkColor.fromWire("not-a-color"))
        assertTrue(InkColor.entries.size == 5)
    }

    @Test
    fun languageWireRoundTrip() {
        assertEquals("zh", AppLanguage.ZH_CN.wire)
        assertEquals("en", AppLanguage.EN_US.wire)
        assertEquals(AppLanguage.EN_US, AppLanguage.fromWire("en"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromWire(null))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromWire("fr"))
    }
}
