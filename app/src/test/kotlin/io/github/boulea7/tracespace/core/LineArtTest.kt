package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineArtTest {

    private fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF
    private fun rgb(argb: Int): Int = argb and 0x00FFFFFF

    @Test
    fun rec601LuminanceEndpointsAndKnownValue() {
        assertEquals(255, LineArt.luminance(255, 255, 255))
        assertEquals(0, LineArt.luminance(0, 0, 0))
        // (100,150,200): (29900 + 88050 + 22800) / 1000 = 140
        assertEquals(140, LineArt.luminance(100, 150, 200))
        // 纯红亮度 76。
        assertEquals(76, LineArt.luminance(255, 0, 0))
    }

    @Test
    fun enhanceWhiteBackgroundIsAlwaysTransparent() {
        for (strength in 0..100 step 10) {
            assertEquals(0, LineArt.enhanceAlpha(255, strength))
            val out = LineArt.enhanceArgb(0xFF, 0xFF, 0xFF, strength, InkColor.INK_BLACK.argb)
            assertEquals(0, alpha(out))
        }
    }

    @Test
    fun enhanceBlackLineReachesFullInkAtHighStrengthAndMonotonicForCore() {
        // strength=0 退化为轻度阈值曲线：纯黑 alpha = 255*0.55 = 140。
        assertEquals(140, LineArt.enhanceAlpha(0, 0))
        // strength=100：系数 0.55 + 100/220 ≈ 1.0045 → 钳到 255。
        assertEquals(255, LineArt.enhanceAlpha(0, 100))
        val alphas = (0..100 step 10).map { LineArt.enhanceAlpha(0, it) }
        assertEquals(alphas.sorted(), alphas) // 暗线核心随强度单调增强
        assertTrue(alphas.last() >= alphas.first())
    }

    @Test
    fun enhanceAlphaCurveIsIndependentOfInkColor() {
        val a = LineArt.enhanceArgb(20, 20, 20, 50, InkColor.INK_BLACK.argb)
        val b = LineArt.enhanceArgb(20, 20, 20, 50, InkColor.PAPER_WHITE.argb)
        assertEquals(alpha(a), alpha(b))
        assertEquals(rgb(InkColor.INK_BLACK.argb), rgb(a))
        assertEquals(rgb(InkColor.PAPER_WHITE.argb), rgb(b))
    }

    @Test
    fun tintEndpointsLockBlackToInkAndWhiteToTransparent() {
        val blackOpaque = 0xFF000000.toInt()
        val whiteOpaque = 0xFFFFFFFF.toInt()

        val inkOnBlack = LineArt.tintArgb(blackOpaque, InkColor.INK_BLACK.argb)
        assertEquals(InkColor.INK_BLACK.argb, inkOnBlack) // 黑线 → ink 实色

        val inkOnWhite = LineArt.tintArgb(whiteOpaque, InkColor.INK_BLACK.argb)
        assertEquals(0, alpha(inkOnWhite)) // 白底 → 透明

        val whiteInkOnBlack = LineArt.tintArgb(blackOpaque, InkColor.PAPER_WHITE.argb)
        assertEquals(InkColor.PAPER_WHITE.argb, whiteInkOnBlack)

        // 中间灰产生半透明线条。
        val mid = LineArt.tintArgb(0xFF808080.toInt(), InkColor.INDIGO.argb)
        assertTrue(alpha(mid) in 100..160)
        assertEquals(rgb(InkColor.INDIGO.argb), rgb(mid))
    }

    @Test
    fun grayscaleAndInvertPreserveAlpha() {
        val red = 0xFFFF0000.toInt()
        val gray = LineArt.grayscaleArgb(red)
        assertEquals(255, alpha(gray))
        val l = LineArt.luminance(255, 0, 0)
        assertEquals((l shl 16) or (l shl 8) or l, rgb(gray))

        val inverted = LineArt.invertArgb(red)
        assertEquals(0xFF00FFFF.toInt(), inverted) // 红 → 青
        assertEquals(255, alpha(inverted))
    }

    @Test
    fun strengthBucketsAreTenCacheBuckets() {
        assertEquals(0, LineArt.strengthBucket(0))
        assertEquals(5, LineArt.strengthBucket(50))
        assertEquals(9, LineArt.strengthBucket(99))
        assertEquals(10, LineArt.strengthBucket(100))
        assertEquals(10, LineArt.strengthBucket(250))
    }

    @Test
    fun sobelFindsVerticalEdgeAndUniformRegionsAreFlat() {
        // 4x4：左两列黑、右两列白，形成竖直边缘。
        val w = 4
        val h = 4
        val gray = IntArray(w * h) { index ->
            val x = index % w
            if (x >= 2) 255 else 0
        }
        val edge = LineArt.edgeMap(gray, w, h)
        val boundary = edge[1 * w + 1] // x=1，紧邻边缘
        val uniformDark = edge[1 * w + 0]
        val uniformLight = edge[1 * w + 3]
        assertTrue("boundary magnitude=$boundary", boundary > 100)
        assertEquals(0, uniformDark)
        assertEquals(0, uniformLight)
        // 边缘图尺寸与输入一致且钳制在 0..255。
        assertEquals(w * h, edge.size)
        assertTrue(edge.all { it in 0..255 })
    }
}
