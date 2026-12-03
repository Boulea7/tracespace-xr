package io.github.boulea7.tracespace.spatial.stage

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [forEachTraceReticleRect] 纯几何测试：用例移植自上游
 * `TraceReticleTest`（MIT snapshot `tracing/TraceReticle.kt`）的前两个
 * 不依赖 PICO Transform 的用例——内 3 mm 无像素、8 个矩形、暗边 / 亮芯
 * 像素着色与背景保留。第三个 Transform 用例的 placement 断言由
 * `core.StageLayoutTest.reticlePlacementShrinksBackingToEightMmTarget` 覆盖。
 */
class StageReticleRectTest {

    @Test
    fun nothingPaintsTheInnerThreeMillimetersAtAnyBackingSize() {
        for (size in listOf(32f, 64f, 160f, 512f)) {
            var nearestEdge = Float.POSITIVE_INFINITY
            var farthestEdge = 0f
            var rectangles = 0
            val center = size * 0.5f
            forEachTraceReticleRect(size, size) { l, t, r, b, _ ->
                val nearestX = center.coerceIn(l, r)
                val nearestY = center.coerceIn(t, b)
                val dx = nearestX - center
                val dy = nearestY - center
                nearestEdge = min(nearestEdge, sqrt(dx * dx + dy * dy))
                farthestEdge = maxOf(farthestEdge, abs(l - center), abs(r - center), abs(t - center), abs(b - center))
                rectangles++
            }
            val mmPerPixel = RETICLE_TARGET_MM / size
            assertEquals(8, rectangles)
            assertEquals(3.60f, 2f * nearestEdge * mmPerPixel, 0.0001f)
            assertEquals(7.90f, 2f * farthestEdge * mmPerPixel, 0.0001f)
            // Allow half a filtered pixel at each edge even on a low resolution backing surface.
            assertTrue((2f * nearestEdge - 1f) * mmPerPixel > 3f)
        }
    }

    @Test
    fun allFourTicksHaveLightCoresAndDarkEdgesAndLeaveTheBackgroundUntouched() {
        val width = 160
        val height = 200
        val whitePaper = 0xffffffff.toInt()
        val darkPaper = 0xff101110.toInt()
        for (background in listOf(whitePaper, darkPaper)) {
            val pixels = IntArray(width * height) { background }
            forEachTraceReticleRect(width.toFloat(), height.toFloat()) { l, t, r, b, color ->
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        if (x + 0.5f >= l && x + 0.5f < r && y + 0.5f >= t && y + 0.5f < b) {
                            pixels[y * width + x] = color
                        }
                    }
                }
            }
            fun at(x: Int, y: Int) = pixels[(y + height / 2) * width + x + width / 2]
            assertEquals(background, at(0, 0))
            assertEquals(background, at(18, 18))
            for (sign in listOf(-1, 1)) {
                assertEquals(whitePaper, at(sign * 55, 0))
                assertEquals(whitePaper, at(0, sign * 55))
                assertEquals(STAGE_RETICLE_DARK_INK, at(sign * 55, 6))
                assertEquals(STAGE_RETICLE_DARK_INK, at(6, sign * 55))
            }
        }
    }

    private companion object {
        /** 与 `StageLayout.RETICLE_SIDE_METERS * 1000` 同源的目标毫米数。 */
        const val RETICLE_TARGET_MM = 8f
    }
}
