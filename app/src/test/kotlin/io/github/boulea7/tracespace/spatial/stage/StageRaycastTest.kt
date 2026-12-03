package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Triangle
import io.github.boulea7.tracespace.core.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StageRaycast] 纯几何测试：锁定上游 `nearestSurfaceHit` 的有界最近命中
 * 语义（8 m 上限、方向归一化、三角形边界、最近 anchor、退化输入）。
 */
class StageRaycastTest {

    private fun horizontalSquareSurface(
        id: String = "table",
        y: Float = 0f,
        x0: Float = 0f,
        x1: Float = 1f,
        z0: Float = 0f,
        z1: Float = 1f,
    ): StageSurface {
        val a = Vec3(x0, y, z0)
        val b = Vec3(x1, y, z0)
        val c = Vec3(x1, y, z1)
        val d = Vec3(x0, y, z1)
        return StageSurface(
            id = id,
            basis = listOf(Vec3(x0, y, z0), Vec3(x1, y, z0), Vec3(x0, y + 1f, z0), Vec3(x0, y, z1)),
            triangles = listOf(Triangle(a, b, c), Triangle(a, c, d)),
        )
    }

    private fun assertVec(expected: Vec3, actual: Vec3, eps: Float = 1e-5f) {
        assertEquals(expected.x, actual.x, eps)
        assertEquals(expected.y, actual.y, eps)
        assertEquals(expected.z, actual.z, eps)
    }

    @Test
    fun downwardRayHitsHorizontalSquareAndReportsAnchor() {
        val surfaces = listOf(horizontalSquareSurface())
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 1.5f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = surfaces,
        )
        assertTrue(hit != null)
        assertEquals("table", hit!!.anchorId)
        assertEquals(1.5f, hit.distanceM, 1e-5f)
        assertVec(Vec3(0.5f, 0f, 0.5f), hit.point)
    }

    @Test
    fun nonUnitDirectionIsNormalizedBeforeDistance() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 1.5f, 0.5f),
            direction = Vec3(0f, -2f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
        )
        assertTrue(hit != null)
        assertEquals(1.5f, hit!!.distanceM, 1e-5f)
        assertVec(Vec3(0.5f, 0f, 0.5f), hit.point)
    }

    @Test
    fun rayOutsideTriangleBoundsReturnsNull() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(5f, 1.5f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
        )
        assertNull(hit)
    }

    @Test
    fun rayAwayFromSurfaceReturnsNull() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 1.5f, 0.5f),
            direction = Vec3(0f, 1f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
        )
        assertNull(hit)
    }

    @Test
    fun hitBeyondEightMeterLimitIsRejected() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 20f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
        )
        assertNull(hit)
    }

    @Test
    fun distanceLimitIsInclusiveAtBoundary() {
        val atLimit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 8f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
            maxDistanceM = 8f,
        )
        assertTrue(atLimit != null)
        assertEquals(8f, atLimit!!.distanceM, 1e-5f)

        val beyond = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 8.0001f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
            maxDistanceM = 8f,
        )
        assertNull(beyond)
    }

    @Test
    fun nearestSurfaceWinsAcrossAnchors() {
        val near = horizontalSquareSurface(id = "near", y = 0f)
        val far = horizontalSquareSurface(id = "far", y = -2f)
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 1.5f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(far, near),
        )
        assertTrue(hit != null)
        assertEquals("near", hit!!.anchorId)
        assertEquals(1.5f, hit.distanceM, 1e-5f)
    }

    @Test
    fun parallelRayReturnsNull() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 0.5f, 0.5f),
            direction = Vec3(1f, 0f, 0f),
            surfaces = listOf(horizontalSquareSurface()),
        )
        assertNull(hit)
    }

    @Test
    fun verticalWallIsHit() {
        // x = 0 墙面：A(0,0,0) B(0,1,0) C(0,0,1)
        val wall = StageSurface(
            id = "wall",
            basis = listOf(Vec3.ZERO, Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 0f, 1f)),
            triangles = listOf(Triangle(Vec3(0f, 0f, 0f), Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f))),
        )
        val hit = StageRaycast.nearestHit(
            origin = Vec3(2f, 0.5f, 0.5f),
            direction = Vec3(-1f, 0f, 0f),
            surfaces = listOf(wall),
        )
        assertTrue(hit != null)
        assertEquals("wall", hit!!.anchorId)
        assertEquals(2f, hit.distanceM, 1e-5f)
        assertVec(Vec3(0f, 0.5f, 0.5f), hit.point)
    }

    @Test
    fun blankAnchorIdSurfaceIsSkipped() {
        val hit = StageRaycast.nearestHit(
            origin = Vec3(0.5f, 1.5f, 0.5f),
            direction = Vec3(0f, -1f, 0f),
            surfaces = listOf(horizontalSquareSurface(id = "  ")),
        )
        assertNull(hit)
    }

    @Test
    fun invalidInputsReturnNull() {
        val surface = listOf(horizontalSquareSurface())
        assertNull(
            StageRaycast.nearestHit(
                origin = Vec3(Float.NaN, 1f, 0f),
                direction = Vec3(0f, -1f, 0f),
                surfaces = surface,
            ),
        )
        assertNull(
            StageRaycast.nearestHit(
                origin = Vec3(0.5f, 1.5f, 0.5f),
                direction = Vec3.ZERO,
                surfaces = surface,
            ),
        )
        assertNull(
            StageRaycast.nearestHit(
                origin = Vec3(0.5f, 1.5f, 0.5f),
                direction = Vec3(0f, -1f, 0f),
                surfaces = surface,
                maxDistanceM = 0f,
            ),
        )
        assertNull(
            StageRaycast.nearestHit(
                origin = Vec3(0.5f, 1.5f, 0.5f),
                direction = Vec3(0f, -1f, 0f),
                surfaces = surface,
                maxDistanceM = Float.NaN,
            ),
        )
        assertTrue(StageRaycast.nearestHit(Vec3.ZERO, Vec3(0f, -1f, 0f), emptyList()) == null)
    }
}
