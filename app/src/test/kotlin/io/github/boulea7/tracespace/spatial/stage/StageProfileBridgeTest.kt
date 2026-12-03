package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.AnchorTransform
import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.TraceCodec
import io.github.boulea7.tracespace.core.Triangle
import io.github.boulea7.tracespace.core.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StageProfileBridge] 纯逻辑测试（docs/RUNTIME_WIRING.md §4 / §6）：
 * 标定 flow → profile 字段映射（世界三点 ↔ 锚点局部坐标、basis 基线、
 * adjustments）、启动恢复的成功 / 等待 / 移动 / 覆盖 / 失效裁决，以及
 * `TraceCodec` JSON 往返后的全链路恢复。
 */
class StageProfileBridgeTest {

    // 纸面三点（XY 平面，直角）：左上 → 右上（0.21 m）→ 左下（0.297 m）。
    private val m0 = Vec3(0.10f, 0.10f, 0f)
    private val m1 = Vec3(0.31f, 0.10f, 0f)
    private val m2 = Vec3(0.10f, 0.397f, 0f)

    private val identityBasis: List<Vec3> = AnchorTransform.IDENTITY.toBasis()

    /** 覆盖三点的 1 m × 1 m XY 四边形（两个索引三角形）。 */
    private fun coveringTriangles(offset: Vec3 = Vec3.ZERO): List<Triangle> {
        val a = offset + Vec3(0f, 0f, 0f)
        val b = offset + Vec3(1f, 0f, 0f)
        val c = offset + Vec3(1f, 1f, 0f)
        val d = offset + Vec3(0f, 1f, 0f)
        return listOf(Triangle(a, b, c), Triangle(a, c, d))
    }

    private fun completedFlow(marks: List<Vec3> = listOf(m0, m1, m2), anchorId: String = "anchor-1"): CalibrationFlowState {
        val frame = PaperFrame.fromMarks(marks[0], marks[1], marks[2])!!
        return CalibrationFlowState(
            anchorId = anchorId,
            marks = marks,
            step = io.github.boulea7.tracespace.core.CalibrationStep.DONE,
            frame = frame,
            completed = true,
        )
    }

    private val sampleAdjustments = Adjustments(
        opacity = 0.42f,
        scale = 1.25f,
        rotationDeg = -12,
        ink = InkColor.JADE,
        lineArtEnabled = true,
        lineArtStrength = 64,
    )

    @Test
    fun buildProfileMapsWorldMarksToAnchorLocalAndKeepsBaselineAndAdjustments() {
        val profile = StageProfileBridge.buildProfile(
            referenceId = "leaf-ginkgo",
            flow = completedFlow(),
            basis = identityBasis,
            adjustments = sampleAdjustments,
            nowMs = 12_345L,
        )
        requireNotNull(profile)
        assertEquals("leaf-ginkgo", profile.referenceId)
        assertEquals("anchor-1", profile.anchorUuid)
        assertEquals(12_345L, profile.createdAtEpochMs)
        assertEquals(1, profile.schemaVersion)
        // 单位锚点变换：局部坐标 == 世界坐标。
        assertEquals(listOf(m0, m1, m2), profile.localMarks)
        assertEquals(identityBasis, profile.basisBaseline)
        assertEquals(0.21f, profile.frameWidthM, 1e-6f)
        assertEquals(0.297f, profile.frameHeightM, 1e-6f)
        assertEquals(sampleAdjustments, profile.adjustments)
        assertNull(profile.invalidatedAtEpochMs)
    }

    @Test
    fun fromBasisPointsConvertsTransformedWorldPointsToOriginAndAxes() {
        // 真机形状：O=(0.3,0.75,-0.5)，单位 LocalBasis 经含平移 / 旋转的
        // 锚点仿射变换后得到四个世界点；这里用纯平移 + 单位轴锁定减法契约。
        val origin = Vec3(0.3f, 0.75f, -0.5f)
        val pointBasis = listOf(origin, origin + Vec3.X, origin + Vec3.Y, origin + Vec3.Z)
        val transform = AnchorTransform.fromBasisPoints(pointBasis)!!
        assertEquals(origin, transform.origin)
        // tip - origin 的浮点减法有 ~1e-8 舍入，用容差比较轴。
        assertEquals(1f, transform.xAxis.x, 1e-6f)
        assertEquals(0f, transform.xAxis.y, 1e-6f)
        assertEquals(0f, transform.xAxis.z, 1e-6f)
        assertEquals(0f, transform.yAxis.x, 1e-6f)
        assertEquals(1f, transform.yAxis.y, 1e-6f)
        assertEquals(0f, transform.yAxis.z, 1e-6f)
        assertEquals(0f, transform.zAxis.x, 1e-6f)
        assertEquals(0f, transform.zAxis.y, 1e-6f)
        assertEquals(1f, transform.zAxis.z, 1e-6f)
        // 往返：局部点 → 世界点 = O + 轴分量。
        val local = Vec3(0.21f, 0.30f, 0f)
        val expectedWorld = origin + Vec3(0.21f, 0.30f, 0f)
        assertEquals(expectedWorld.x, transform.toWorld(local).x, 1e-6f)
        assertEquals(expectedWorld.y, transform.toWorld(local).y, 1e-6f)
        assertEquals(expectedWorld.z, transform.toWorld(local).z, 1e-6f)

        // size != 4 / 含非有限点 → null（旧 fromBasis 不做有限校验）。
        assertNull(AnchorTransform.fromBasisPoints(listOf(origin, origin + Vec3.X)))
        val nonFinite = listOf(
            origin,
            Vec3(Float.NaN, 0f, 0f),
            origin + Vec3.Y,
            origin + Vec3.Z,
        )
        assertNull(AnchorTransform.fromBasisPoints(nonFinite))

        // 原点为 0 的单位点 basis 与轴形式重合（旧夹具掩盖问题的原因）。
        val identityPoints = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)
        val viaPoints = AnchorTransform.fromBasisPoints(identityPoints)!!
        assertEquals(AnchorTransform.IDENTITY, viaPoints)
    }

    @Test
    fun buildProfileConvertsWorldMarksThroughTranslatedPointBasis() {
        val origin = Vec3(0.2f, 0.1f, 0.3f)
        // 与 StagePlaneRoomTest.squareAnchor(origin=) 及 PicoStageTrackingSources
        // 真实输出同形：四个「变换后世界点」，而非 [origin, 单位轴...]。
        val basis = listOf(origin, origin + Vec3.X, origin + Vec3.Y, origin + Vec3.Z)
        val anchor = AnchorTransform.fromBasisPoints(basis)!!
        val local = listOf(
            Vec3(0.10f, 0.10f, 0f),
            Vec3(0.31f, 0.10f, 0f),
            Vec3(0.10f, 0.397f, 0f),
        )
        val world = local.map { anchor.toWorld(it) }
        val profile = StageProfileBridge.buildProfile(
            referenceId = "ref-2",
            flow = completedFlow(world),
            basis = basis,
            adjustments = Adjustments(),
            nowMs = 1L,
        )
        requireNotNull(profile)
        // 世界三点 → 锚点局部坐标应还原为原始 local。
        local.forEachIndexed { index, expected ->
            assertEquals(expected.x, profile.localMarks[index].x, 1e-5f)
            assertEquals(expected.y, profile.localMarks[index].y, 1e-5f)
            assertEquals(expected.z, profile.localMarks[index].z, 1e-5f)
        }
        // 原始四点基线原样保留（漂移比较用点形式）。
        assertEquals(basis, profile.basisBaseline)

        // 当前房间用同一点 basis + 平移后的覆盖三角形 → 恢复出的世界三点一致。
        val surface = StageSurface("anchor-1", basis, coveringTriangles(origin))
        val outcome = StageProfileBridge.restore(profile, surface)
        assertTrue(outcome is StageProfileBridge.RestoreOutcome.Restored)
        val restored = outcome as StageProfileBridge.RestoreOutcome.Restored
        world.forEachIndexed { index, expected ->
            assertEquals(expected.x, restored.worldMarks[index].x, 1e-5f)
            assertEquals(expected.y, restored.worldMarks[index].y, 1e-5f)
            assertEquals(expected.z, restored.worldMarks[index].z, 1e-5f)
        }
        assertEquals(0.21f, restored.frame.widthM, 1e-5f)
        assertEquals(0.297f, restored.frame.heightM, 1e-5f)
    }

    @Test
    fun restoreSucceedsWithIdentityBasisAndCoveringTriangles() {
        val profile = StageProfileBridge.buildProfile(
            "ref-1", completedFlow(), identityBasis, Adjustments(), 1L,
        )!!
        val surface = StageSurface("anchor-1", identityBasis, coveringTriangles())

        val outcome = StageProfileBridge.restore(profile, surface)
        assertTrue(outcome is StageProfileBridge.RestoreOutcome.Restored)
        val restored = outcome as StageProfileBridge.RestoreOutcome.Restored
        assertEquals(listOf(m0, m1, m2), restored.worldMarks)
        assertEquals(0.21f, restored.frame.widthM, 1e-6f)
        assertEquals(0.297f, restored.frame.heightM, 1e-6f)
    }

    @Test
    fun restoreIsPendingWhenSurfaceMissingOrProfileInvalidated() {
        val profile = StageProfileBridge.buildProfile(
            "ref-1", completedFlow(), identityBasis, Adjustments(), 1L,
        )!!
        assertTrue(StageProfileBridge.restore(profile, null) is StageProfileBridge.RestoreOutcome.Pending)

        val invalidated = profile.invalidated(9_999L)
        assertEquals(9_999L, invalidated.invalidatedAtEpochMs)
        // 即使表面就绪，已失效 profile 也不恢复。
        val surface = StageSurface("anchor-1", identityBasis, coveringTriangles())
        assertTrue(
            StageProfileBridge.restore(invalidated, surface) is StageProfileBridge.RestoreOutcome.Pending,
        )
        // invalidated 幂等：保留首次时间。
        assertEquals(9_999L, invalidated.invalidated(12_345L).invalidatedAtEpochMs)
    }

    @Test
    fun restoreReportsAnchorMovedWhenBasisDriftsBeyondOneMillimeter() {
        val profile = StageProfileBridge.buildProfile(
            "ref-1", completedFlow(), identityBasis, Adjustments(), 1L,
        )!!
        // 点形式 basis：原点沿 X 位移 11 mm（> 1 mm 阈值），轴点随原点平移。
        val movedOrigin = Vec3(0.011f, 0f, 0f)
        val movedBasis = listOf(
            movedOrigin,
            movedOrigin + Vec3.X,
            movedOrigin + Vec3.Y,
            movedOrigin + Vec3.Z,
        )
        val surface = StageSurface("anchor-1", movedBasis, coveringTriangles())

        val outcome = StageProfileBridge.restore(profile, surface)
        assertTrue(outcome is StageProfileBridge.RestoreOutcome.Unavailable)
        assertEquals(
            CalibrationError.ANCHOR_MOVED,
            (outcome as StageProfileBridge.RestoreOutcome.Unavailable).reason,
        )
    }

    @Test
    fun restoreReportsPointsNotCoveredWhenTrianglesDoNotCoverMarks() {
        val profile = StageProfileBridge.buildProfile(
            "ref-1", completedFlow(), identityBasis, Adjustments(), 1L,
        )!!
        // 三角形在远离标定三点的位置。
        val farTriangles = listOf(
            Triangle(Vec3(5f, 5f, 5f), Vec3(6f, 5f, 5f), Vec3(6f, 6f, 5f)),
        )
        val surface = StageSurface("anchor-1", identityBasis, farTriangles)

        val outcome = StageProfileBridge.restore(profile, surface)
        assertTrue(outcome is StageProfileBridge.RestoreOutcome.Unavailable)
        assertEquals(
            CalibrationError.POINTS_NOT_COVERED,
            (outcome as StageProfileBridge.RestoreOutcome.Unavailable).reason,
        )
    }

    @Test
    fun profileJsonRoundTripThenRestoreFullChain() {
        val profile = StageProfileBridge.buildProfile(
            referenceId = "leaf-ginkgo",
            flow = completedFlow(),
            basis = identityBasis,
            adjustments = sampleAdjustments,
            nowMs = 555L,
        )!!

        val json = TraceCodec.profilesToJson(listOf(profile))
        val decoded = TraceCodec.profilesFromJson(json)
        assertEquals(1, decoded.size)
        val restoredProfile = decoded.first()
        assertEquals(profile, restoredProfile)

        val surface = StageSurface("anchor-1", identityBasis, coveringTriangles())
        val outcome = StageProfileBridge.restore(restoredProfile, surface)
        assertTrue(outcome is StageProfileBridge.RestoreOutcome.Restored)
        val restored = outcome as StageProfileBridge.RestoreOutcome.Restored
        assertEquals(InkColor.JADE, restoredProfile.adjustments.ink)
        assertEquals(0.42f, restoredProfile.adjustments.opacity, 1e-6f)
        assertEquals(0.21f, restored.frame.widthM, 1e-6f)
    }

    @Test
    fun buildProfileReturnsNullWhenRequiredDataMissing() {
        val flow = completedFlow()
        assertEquals(
            null,
            StageProfileBridge.buildProfile(null, flow, identityBasis, Adjustments(), 1L),
        )
        assertEquals(
            null,
            StageProfileBridge.buildProfile("r", flow, null, Adjustments(), 1L),
        )
        assertEquals(
            null,
            StageProfileBridge.buildProfile("r", flow, listOf(Vec3.ZERO, Vec3.X), Adjustments(), 1L),
        )
        val incomplete = CalibrationFlowState()
        assertEquals(
            null,
            StageProfileBridge.buildProfile("r", incomplete, identityBasis, Adjustments(), 1L),
        )
        val noAnchor = completedFlow().copy(anchorId = "  ")
        assertEquals(
            null,
            StageProfileBridge.buildProfile("r", noAnchor, identityBasis, Adjustments(), 1L),
        )
    }
}
