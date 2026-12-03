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
    fun inkMatrixMatchesTintEndpointsIn255Space() {
        val ink = InkColor.INDIGO.argb
        val m = LineArt.inkMatrix(ink)
        assertEquals(20, m.size)
        val inkR = (ink ushr 16) and 0xFF
        val inkG = (ink ushr 8) and 0xFF
        val inkB = ink and 0xFF
        // RGB 三行：零系数 + 恒定墨色偏移。
        assertEquals(inkR.toFloat(), m[4])
        assertEquals(inkG.toFloat(), m[9])
        assertEquals(inkB.toFloat(), m[14])
        // alpha 行：A' = 255 - 0.299R - 0.587G - 0.114B（源 alpha=255）。
        fun matrixAlpha(r: Int, g: Int, b: Int): Int =
            (m[15] * r + m[16] * g + m[17] * b + m[19]).toInt().coerceIn(0, 255)
        // 纯白底 → alpha 0（与 tintArgb 白底透明端点一致）。
        assertEquals(0, matrixAlpha(255, 255, 255))
        // 纯黑线 → alpha 255。
        assertEquals(255, matrixAlpha(0, 0, 0))
        // 矩阵输出 RGB 恒为墨色（与 tintArgb 的 RGB 端点一致）。
        fun matrixR(): Int = m[4].toInt()
        assertEquals(inkR, matrixR())
        // 中灰 (128,128,128) 的矩阵 alpha 与纯函数参考同值（浮点截断允许 1 级差）。
        val midAlpha = matrixAlpha(128, 128, 128)
        val tinted = LineArt.tintArgb(0xFF808080.toInt(), ink)
        val tintedAlpha = (tinted ushr 24) and 0xFF
        assertTrue("matrix=$midAlpha tint=$tintedAlpha", kotlin.math.abs(midAlpha - tintedAlpha) <= 1)
    }

    @Test
    fun inkMaskMatrixKeepsEnhancedAlphaAndPaintsInk() {
        val ink = InkColor.VERMILION.argb
        val m = LineArt.inkMaskMatrix(ink)
        // alpha 行直通源 alpha：A' = A。
        assertEquals(0f, m[15])
        assertEquals(0f, m[16])
        assertEquals(0f, m[17])
        assertEquals(1f, m[18])
        assertEquals(0f, m[19])
        // RGB 行输出朱红。
        assertEquals(((ink ushr 16) and 0xFF).toFloat(), m[4])
        assertEquals(((ink ushr 8) and 0xFF).toFloat(), m[9])
        assertEquals((ink and 0xFF).toFloat(), m[14])
    }

    @Test
    fun enhanceMaskArgbIsWhiteRgbWithCurveAlpha() {
        val white = 0xFFFFFFFF.toInt()
        val mask = LineArt.enhanceMaskArgb(white, 50)
        assertEquals(0, (mask ushr 24) and 0xFF) // 白底透明
        assertEquals(0x00FFFFFF, mask and 0x00FFFFFF) // RGB 置白
        val blackMask = LineArt.enhanceMaskArgb(0xFF000000.toInt(), 100)
        assertEquals(255, (blackMask ushr 24) and 0xFF) // 黑线条全 alpha
        assertEquals(0x00FFFFFF, blackMask and 0x00FFFFFF)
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
