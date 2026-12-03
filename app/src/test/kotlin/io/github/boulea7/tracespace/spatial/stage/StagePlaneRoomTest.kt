package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StageAnchorMesh] / [StagePlaneRoom] / [StageSnapshotGate] 纯逻辑测试：
 * 锁定上游 `TraceTracking.put/forget` 的索引展开、1 mm 移动裁决、覆盖裁决、
 * 待取命中边界排除与快照竞争集合语义。
 */
class StagePlaneRoomTest {

    private val downPose = StageHeadPose(
        origin = Vec3(0.5f, 1.5f, 0.5f),
        forward = Vec3(0f, -1f, 0f),
        right = Vec3.X,
        up = Vec3.Y,
    )

    /** 水平 1 m 方格（y=0，x/z ∈ [0,1]）的四个顶点与两个三角形索引。 */
    private fun squareVertices(y: Float = 0f): List<Vec3?> = listOf(
        Vec3(0f, y, 0f),
        Vec3(1f, y, 0f),
        Vec3(1f, y, 1f),
        Vec3(0f, y, 1f),
    )

    private val squareIndices: List<Int> = listOf(0, 1, 2, 0, 2, 3)

    private fun squareAnchor(
        id: String = "p1",
        origin: Vec3 = Vec3.ZERO,
        y: Float = 0f,
    ): StageAnchorData {
        val basis = listOf(
            origin,
            origin + Vec3(1f, 0f, 0f),
            origin + Vec3(0f, 1f, 0f),
            origin + Vec3(0f, 0f, 1f),
        )
        return StageAnchorData(
            id = id,
            basis = basis,
            vertices = squareVertices(y),
            indices = squareIndices,
        )
    }

    private fun tinyTriangleAnchor(
        id: String = "p1",
        center: Vec3 = Vec3(10f, 0f, 10f),
        basis: List<Vec3> = squareAnchor(id).basis,
    ): StageAnchorData {
        val vertices = listOf(
            center,
            center + Vec3(0.1f, 0f, 0f),
            center + Vec3(0f, 0f, 0.1f),
        )
        return StageAnchorData(
            id = id,
            basis = basis,
            vertices = vertices,
            indices = listOf(0, 1, 2),
        )
    }

    private fun pendingAim(id: String = "p1", point: Vec3 = Vec3(0.5f, 0f, 0.5f)) =
        StageAim(
            point = point,
            anchorId = id,
            distanceM = 1.5f,
            pose = downPose,
            observedPoseAtMs = 1_000L,
        )

    // ---- StageAnchorMesh -------------------------------------------------

    @Test
    fun expandIndexedMeshProducesOneTrianglePerIndexTriplet() {
        val triangles = StageAnchorMesh.expandTriangles("p1", squareVertices(), squareIndices)
        assertEquals(2, triangles.size)
        // 第一组索引 (0,1,2)
        assertEquals(Vec3(0f, 0f, 0f), triangles[0].a)
        assertEquals(Vec3(1f, 0f, 0f), triangles[0].b)
        assertEquals(Vec3(1f, 0f, 1f), triangles[0].c)
        // 第二组索引 (0,2,3)
        assertEquals(Vec3(0f, 0f, 0f), triangles[1].a)
        assertEquals(Vec3(1f, 0f, 1f), triangles[1].b)
        assertEquals(Vec3(0f, 0f, 1f), triangles[1].c)
    }

    @Test
    fun expandSkipsTriangleWithNullVertex() {
        val vertices = listOf<Vec3?>(Vec3.ZERO, null, Vec3(0f, 0f, 1f))
        val triangles = StageAnchorMesh.expandTriangles("p1", vertices, listOf(0, 1, 2))
        assertTrue(triangles.isEmpty())
    }

    @Test
    fun expandSkipsOutOfRangeIndex() {
        val triangles = StageAnchorMesh.expandTriangles(
            "p1",
            listOf(Vec3.ZERO, Vec3.X, Vec3.Z),
            listOf(0, 5, 2),
        )
        assertTrue(triangles.isEmpty())
    }

    @Test
    fun expandFiltersDegenerateTriangle() {
        val collinear = listOf(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(2f, 0f, 0f))
        val triangles = StageAnchorMesh.expandTriangles("p1", collinear, listOf(0, 1, 2))
        assertTrue(triangles.isEmpty())
    }

    @Test
    fun expandEmptyIndicesReturnsEmpty() {
        assertTrue(StageAnchorMesh.expandTriangles("p1", squareVertices(), emptyList()).isEmpty())
    }

    // ---- StagePlaneRoom: basic put / remove ------------------------------

    @Test
    fun putNewAnchorStoresSurfaceWithoutEvents() {
        val room = StagePlaneRoom()
        val events = room.put(squareAnchor(), calibration = null, pendingAim = null)
        assertTrue(events.isEmpty())
        assertEquals(1, room.planeCount)
        assertEquals(2, room.surface("p1")!!.triangles.size)
        assertEquals(squareAnchor().basis, room.surface("p1")!!.basis)
        assertEquals(2, room.allTriangles.size)
    }

    @Test
    fun removeEmitsAnchorRemovedAndClearsSurface() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)
        val events = room.remove("p1")
        assertEquals(listOf(StageTrackingEvent.AnchorRemoved("p1")), events)
        assertEquals(0, room.planeCount)
        assertNull(room.surface("p1"))
    }

    @Test
    fun applyUpdateRemovedRoutesToRemove() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)
        val events = room.applyUpdate(
            StagePlaneUpdate(StagePlaneEvent.REMOVED, "p1"),
            calibration = null,
            pendingAim = null,
        )
        assertEquals(StageTrackingEvent.AnchorRemoved("p1"), events.single())
        assertEquals(0, room.planeCount)
    }

    @Test
    fun unknownEventIsNoOp() {
        val room = StagePlaneRoom()
        val events = room.applyUpdate(
            StagePlaneUpdate(StagePlaneEvent.UNKNOWN, "p1", squareAnchor()),
            null,
            null,
        )
        assertTrue(events.isEmpty())
        assertEquals(0, room.planeCount)
    }

    @Test
    fun putWithEmptyTrianglesEmitsRemoved() {
        val room = StagePlaneRoom()
        val emptyMesh = StageAnchorData(
            id = "p1",
            basis = squareAnchor().basis,
            vertices = emptyList(),
            indices = emptyList(),
        )
        val events = room.put(emptyMesh, null, null)
        assertEquals(StageTrackingEvent.AnchorRemoved("p1"), events.single())
        assertEquals(0, room.planeCount)
    }

    // ---- movement adjudication ------------------------------------------

    @Test
    fun basisShiftOfTwoMillimetersEmitsAnchorMovedAndReplacesBaseline() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)

        val moved = squareAnchor(origin = Vec3(0.002f, 0f, 0f))
        val events = room.put(moved, null, null)

        assertEquals(listOf(StageTrackingEvent.AnchorMoved("p1")), events)
        assertEquals(0.002f, room.surface("p1")!!.basis[0].x, 1e-6f)
    }

    @Test
    fun basisShiftOfHalfMillimeterKeepsOldBaselineAndNoMoveEvent() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)

        val refined = squareAnchor(origin = Vec3(0.0005f, 0f, 0f))
        val events = room.put(refined, null, null)

        assertTrue(events.isEmpty())
        // 非移动更新保留旧 basis，防止亚毫米反复精化累积。
        assertEquals(0f, room.surface("p1")!!.basis[0].x, 1e-7f)
    }

    // ---- coverage adjudication ------------------------------------------

    @Test
    fun placedMarkOutsideNewMeshEmitsMarksNotCovered() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), calibration = null, pendingAim = null)

        val farMark = Vec3(5f, 0f, 5f)
        val calibration = StageCalibrationContext(anchorId = "p1", marks = listOf(farMark))
        val events = room.put(
            tinyTriangleAnchor(center = Vec3(10f, 0f, 10f)),
            calibration = calibration,
            pendingAim = null,
        )

        assertTrue(events.any { it is StageTrackingEvent.MarksNotCovered && it.anchorId == "p1" })
    }

    @Test
    fun placedMarkInsideNewMeshProducesNoCoverageEvent() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)

        val coveredMark = Vec3(0.5f, 0f, 0.5f)
        val calibration = StageCalibrationContext("p1", listOf(coveredMark))
        val events = room.put(squareAnchor(), calibration, null)

        assertTrue(events.none { it is StageTrackingEvent.MarksNotCovered })
    }

    @Test
    fun calibrationAnchorMismatchDoesNotCheckMarks() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(id = "p1"), null, null)

        // 标定锚点是另一个 id：p1 的网格更新不触发 marks 覆盖裁决。
        val calibration = StageCalibrationContext("other", listOf(Vec3(5f, 0f, 5f)))
        val events = room.put(squareAnchor(id = "p1"), calibration, null)
        assertTrue(events.isEmpty())
    }

    @Test
    fun pendingAimExcludedByNewBoundaryEmitsPendingAimLost() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)

        val events = room.put(
            tinyTriangleAnchor(center = Vec3(10f, 0f, 10f)),
            calibration = null,
            pendingAim = pendingAim(point = Vec3(0.5f, 0f, 0.5f)),
        )
        assertTrue(events.any { it is StageTrackingEvent.PendingAimLost && it.anchorId == "p1" })
    }

    @Test
    fun pendingAimStillCoveredProducesNoPendingEvent() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(), null, null)
        val events = room.put(squareAnchor(), null, pendingAim())
        assertTrue(events.none { it is StageTrackingEvent.PendingAimLost })
    }

    // ---- snapshot race ---------------------------------------------------

    @Test
    fun mergeSnapshotSkipsIdsChangedDuringSnapshot() {
        val room = StagePlaneRoom()
        room.put(squareAnchor(id = "live"), null, null)

        val gate = StageSnapshotGate()
        val token = gate.begin()
        gate.noteChanged("live")

        val anchors = listOf(squareAnchor(id = "live"), squareAnchor(id = "snap2"))
        val events = room.mergeSnapshot(
            anchors = anchors,
            changedIds = token,
            planeRunning = true,
            calibration = null,
            pendingAim = null,
        )

        assertTrue(events.isEmpty())
        assertEquals(2, room.planeCount)
        assertTrue(room.surface("snap2") != null)
        assertTrue(room.surface("live") != null)
    }

    @Test
    fun mergeSnapshotAppliesAllWhenNothingChanged() {
        val room = StagePlaneRoom()
        val gate = StageSnapshotGate()
        val token = gate.begin()
        val events = room.mergeSnapshot(
            anchors = listOf(squareAnchor(id = "a"), squareAnchor(id = "b")),
            changedIds = token,
            planeRunning = true,
            calibration = null,
            pendingAim = null,
        )
        assertTrue(events.isEmpty())
        assertEquals(2, room.planeCount)
    }

    @Test
    fun mergeSnapshotSkippedWhenPlaneNotRunning() {
        val room = StagePlaneRoom()
        val gate = StageSnapshotGate()
        val token = gate.begin()
        val events = room.mergeSnapshot(
            anchors = listOf(squareAnchor()),
            changedIds = token,
            planeRunning = false,
            calibration = null,
            pendingAim = null,
        )
        assertTrue(events.isEmpty())
        assertEquals(0, room.planeCount)
    }

    @Test
    fun snapshotGateTokenIdentityAndFinish() {
        val gate = StageSnapshotGate()
        val first = gate.begin()
        assertTrue(gate.isCurrent(first))
        gate.noteChanged("x")
        assertEquals(setOf("x"), first)

        gate.finish(first)
        assertTrue(!gate.isCurrent(first))

        val second = gate.begin()
        assertTrue(gate.isCurrent(second))
        assertTrue(!gate.isCurrent(first))

        gate.cancel()
        assertTrue(!gate.isCurrent(second))
    }
}
