package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 英文 Dock / HUD 单行颜色摘要名门禁（glass 升级点 / onboarding #13）：
 * 墨黑在紧凑摘要里写作 "Ink"（避免 "Line color Ink black" 重复），
 * 其余四色沿用完整英文展示名；中文展示名与色板完整名不受影响。
 * InkSwatchRow 色板仍使用 [InkColor.displayNameEn]（"Ink black"）。
 */
class InkColorSummaryTest {

    @Test
    fun inkBlackSummaryUsesShortInkName() {
        assertEquals("Ink", InkColor.INK_BLACK.summaryNameEn)
    }

    @Test
    fun otherInksUseEnglishDisplayNames() {
        assertEquals("Indigo", InkColor.INDIGO.summaryNameEn)
        assertEquals("Vermilion", InkColor.VERMILION.summaryNameEn)
        assertEquals("Jade", InkColor.JADE.summaryNameEn)
        assertEquals("Paper white", InkColor.PAPER_WHITE.summaryNameEn)
    }

    @Test
    fun swatchDisplayNamesStayFull() {
        // 色板 contentDescription 口径不变：墨黑仍是完整 "Ink black"。
        assertEquals("Ink black", InkColor.INK_BLACK.displayNameEn)
        assertEquals("墨黑", InkColor.INK_BLACK.displayNameZh)
        assertEquals("朱红", InkColor.VERMILION.displayNameZh)
    }
}
