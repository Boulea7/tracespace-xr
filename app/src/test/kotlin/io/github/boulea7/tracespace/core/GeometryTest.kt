package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * 几何冻结值测试：与参考内核 `TraceGeometryTest` 的关键断言对齐
 * （10 cm 水平 / 垂直 / 倾斜纸面、边限、漂移边界、覆盖校验、姿态新鲜度）。
 */
class GeometryTest {

    private val origin = Vec3.ZERO
    private val x = Vec3.X
    private val y = Vec3.Y
    private val z = Vec3.Z

    private fun assertVector(expected: Vec3, actual: Vec3, eps: Float = 1e-5f) {
        assertEquals(expected.x, actual.x, eps)
        assertEquals(expected.y, actual.y, eps)
        assertEquals(expected.z, actual.z, eps)
    }

    private fun square(topLeft: Vec3, right: Vec3, up: Vec3): PaperFrame =
        PaperFrame.fromMarks(
            m0 = topLeft,
            m1 = topLeft + right * 0.1f,
            m2 = topLeft - up * 0.1f,
        )!!

    @Test
    fun tenCentimeterSquareOnATableFacesUpward() {
        val topLeft = Vec3(0f, 0.7f, -0.8f)
        val frame = square(topLeft, x, z * -1f)
        assertEquals(0.1f, frame.widthM, 1e-6f)
        assertEquals(0.1f, frame.heightM, 1e-6f)
        assertVector(Vec3(0.05f, 0.7f, -0.75f), frame.center)
        assertVector(x, frame.right)
        assertVector(z * -1f, frame.up)
        assertVector(y, frame.normal)
    }

    @Test
    fun tenCentimeterSquareOnAWallFacesTheViewer() {
        val frame = square(Vec3(0f, 1f, -1f), x, y)
        assertEquals(0.1f, frame.widthM, 1e-6f)
        assertEquals(0.1f, frame.heightM, 1e-6f)
        assertVector(Vec3(0.05f, 0.95f, -1f), frame.center)
        assertVector(z, frame.normal)
    }

    @Test
    fun tiltedPaperKeepsOrientationAndProjectsAimingError() {
        val topLeft = Vec3(1f, 2f, -3f)
        val right = (x + z) * (1f / sqrt(2f).toFloat())
        val up = (Vec3(-1f, 2f, 1f)) * (1f / sqrt(6f).toFloat())
        val frame = PaperFrame.fromMarks(
            topLeft,
            topLeft + right * 0.2f,
            topLeft - up * 0.1f + right * 0.005f,
        )!!
        assertVector(right, frame.right)
        assertVector(up, frame.up)
        assertVector(right.cross(up), frame.normal)
        assertVector(topLeft + right * 0.1f - up * 0.05f, frame.center)
    }

    @Test
    fun fromMarksRejectsDegenerateAndNonFinite() {
        assertNull(PaperFrame.fromMarks(origin, origin, y))
        assertNull(PaperFrame.fromMarks(origin, x, x))
        assertNull(PaperFrame.fromMarks(Vec3(Float.NaN, 0f, 0f), x, y))
        assertNotNull(PaperFrame.fromMarks(origin, x * 0.1f, y * -0.1f))
    }

    @Test
    fun edgeRangeBoundariesAreClosed() {
        assertFalse(CalibrationRules.edgeSpanValid(0f))
        assertFalse(CalibrationRules.edgeSpanValid(0.019f))
        assertTrue(CalibrationRules.edgeSpanValid(0.02f))
        assertTrue(CalibrationRules.edgeSpanValid(1f))
        assertTrue(CalibrationRules.edgeSpanValid(3f))
        assertFalse(CalibrationRules.edgeSpanValid(3.001f))
        assertFalse(CalibrationRules.edgeSpanValid(Float.NaN))
    }

    @Test
    fun skewLimitBoundary() {
        val span = 0.1f
        assertTrue(CalibrationRules.skewWithinLimit(0.042f, span))
        assertFalse(CalibrationRules.skewWithinLimit(0.0421f, span))
        assertTrue(CalibrationRules.skewWithinLimit(-0.042f, span))
    }

    @Test
    fun surfaceMovedUsesOneMillimeterBoundary() {
        val basis = listOf(origin, x, y, z)
        // 0.6 mm / 0.9 mm 位移：不动。
        assertFalse(CalibrationRules.surfaceMoved(basis, basis.map { it + x * 0.0006f }))
        assertFalse(CalibrationRules.surfaceMoved(basis, basis.map { it + x * 0.0009f }))
        // 1.1 mm / 1.2 mm：移动。
        assertTrue(CalibrationRules.surfaceMoved(basis, basis.map { it + x * 0.0011f }))
        assertTrue(CalibrationRules.surfaceMoved(basis, basis.map { it + x * 0.0012f }))
        // 轴顺序变化 / 轴数变化。
        assertTrue(CalibrationRules.surfaceMoved(basis, listOf(origin, z, y, x)))
        assertTrue(CalibrationRules.surfaceMoved(basis, listOf(origin, x, y)))
    }

    @Test
    fun coverageChecksTriangleContainmentAndOffsetTolerance() {
        val triangle = listOf(Triangle(origin, x, y))
        assertTrue(CalibrationRules.coversPoint(Vec3(0.2f, 0.2f, 0f), triangle))
        assertFalse(CalibrationRules.coversPoint(Vec3(0.8f, 0.8f, 0f), triangle))
        // 离平面 3 mm：投影虽在三角形内，但超出 1 mm 容差。
        assertFalse(CalibrationRules.coversPoint(Vec3(0.2f, 0.2f, 0.003f), triangle))
        assertFalse(CalibrationRules.coversPoint(origin, emptyList()))
        // 退化三角形。
        assertFalse(CalibrationRules.coversPoint(origin, listOf(Triangle(origin, origin, x))))
    }

    @Test
    fun coverageTraversesEveryTriangleOfAnIndexedMesh() {
        // 单位正方形沿对角线切成两个三角形的索引网格；恢复点 (0.8, 0.8)
        // 只落在第 2 个三角形内，第 1 个三角形远离该点。旧实现只求交
        // triangles.first()，会把真实平面网格上的恢复误判为 POINTS_NOT_COVERED。
        val first = Triangle(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f))
        val second = Triangle(Vec3(1f, 0f, 0f), Vec3(1f, 1f, 0f), Vec3(0f, 1f, 0f))
        val mesh = listOf(first, second)

        assertTrue(CalibrationRules.coversPoint(Vec3(0.8f, 0.8f, 0f), mesh))
        // 点落在第 1 个三角形内的既有语义保持。
        assertTrue(CalibrationRules.coversPoint(Vec3(0.2f, 0.2f, 0f), mesh))
        // 网格之外 / 离面超容差仍判不覆盖。
        assertFalse(CalibrationRules.coversPoint(Vec3(1.5f, 1.5f, 0f), mesh))
        assertFalse(CalibrationRules.coversPoint(Vec3(0.8f, 0.8f, 0.003f), mesh))
        // 法线仍取自第一个三角形：把第一个三角形换成退化片时整体判 false，
        // 即使第二个三角形有效（与冻结内核「只用第一个 Patch 求法线」一致）。
        val degenerateFirst = listOf(
            Triangle(origin, origin, x),
            second,
        )
        assertFalse(CalibrationRules.coversPoint(Vec3(0.8f, 0.8f, 0f), degenerateFirst))
    }

    @Test
    fun poseFreshnessBoundaries() {
        assertFalse(CalibrationRules.isFreshPose(null, 500L))
        assertTrue(CalibrationRules.isFreshPose(200L, 500L))   // age 300 exactly
        assertFalse(CalibrationRules.isFreshPose(200L, 501L))  // age 301
        assertFalse(CalibrationRules.isFreshPose(501L, 500L))  // future sample
        assertFalse(CalibrationRules.isFreshPose(-1L, 100L))
    }

    @Test
    fun vectorOperatorsAndDistance() {
        assertEquals(0.1f, origin.distanceTo(x * 0.1f), 1e-6f)
        assertVector(Vec3(2f, 0f, 0f), x + x)
        assertVector(Vec3(2f, 0f, 0f), x * 2f)
        assertVector(Vec3(0f, 0f, 1f), x.cross(y))
        assertVector(Vec3(1f, 0f, 0f), Vec3(3f, 0f, 0f).normalized())
    }
}
