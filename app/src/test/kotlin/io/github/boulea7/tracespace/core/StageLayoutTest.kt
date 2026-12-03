package io.github.boulea7.tracespace.core

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StageLayout] 纯布局数学测试：标量用例移植自上游
 * `TraceSceneGeometryTest`（MIT，snapshot third_party/tracing-kernel），
 * placement 基向量 / 1 mm 抬升 / 米制缩放与上游 `paperTransform` /
 * `reticleTransform` 的设备测试断言同值（PICO Transform 映射在
 * StageScene，由 assembleDebug 编译与真机验收覆盖）。
 */
class StageLayoutTest {

    private val tolerance = 0.00001f

    @Test
    fun fittedArtworkKeepsAspectWhenTurnedOnNarrowPaper() {
        assertEquals(0.001f, StageLayout.fittedPixelMeters(200, 100, 0.2f, 0.3f, 0), tolerance)
        assertEquals(0.0015f, StageLayout.fittedPixelMeters(200, 100, 0.2f, 0.3f, 90), tolerance)
        assertEquals(0.0015f, StageLayout.fittedPixelMeters(200, 100, 0.2f, 0.3f, -90), tolerance)
        assertEquals(0.001f, StageLayout.fittedPixelMeters(200, 100, 0.2f, 0.3f, 180), tolerance)
        val diagonal = 0.2f / (300f / sqrt(2f))
        assertEquals(diagonal, StageLayout.fittedPixelMeters(200, 100, 0.2f, 0.3f, 45), tolerance)
    }

    @Test
    fun paperPlacementLiftsOneMmAndScalesPanelToFrame() {
        val center = Vec3(0.1f, 0.75f, -0.4f)
        val sheets = listOf(
            PaperFrame(center, Vec3.X, Vec3.Y, Vec3.Z, 0.21f, 0.297f),
            PaperFrame(center, Vec3.X, Vec3(0f, 0f, -1f), Vec3.Y, 0.21f, 0.297f),
            PaperFrame(center, Vec3(-1f, 0f, 0f), Vec3.Y, Vec3(0f, 0f, -1f), 0.21f, 0.297f),
        )
        for (frame in sheets) {
            val placement = StageLayout.paperPlacement(frame)
            // 法线抬 1 mm。
            assertEquals(
                center + frame.normal * CalibrationConstants.OVERLAY_LIFT_M,
                placement.position,
            )
            // 基向量原样保留（StageScene 据此构造列基四元数）。
            assertEquals(frame.right, placement.right)
            assertEquals(frame.up, placement.up)
            assertEquals(frame.normal, placement.normal)
            // 0.5 m 基准面板缩放到 frame 宽 / 高。
            assertEquals(frame.widthM / StageLayout.PAPER_PANEL_SIDE_METERS, placement.scaleX, tolerance)
            assertEquals(frame.heightM / StageLayout.PAPER_PANEL_SIDE_METERS, placement.scaleY, tolerance)
        }
    }

    @Test
    fun reticlePlacementShrinksBackingToEightMmTarget() {
        val half = sqrt(0.5f)
        val point = Vec3(0.2f, 0.7f, -0.4f)
        val right = Vec3(0f, 1f, 0f)
        val up = Vec3(-half, 0f, half)
        val normal = Vec3(half, 0f, half)
        val placement = StageLayout.reticlePlacement(point, right, up, normal)

        assertEquals(point, placement.position)
        assertEquals(right, placement.right)
        assertEquals(up, placement.up)
        assertEquals(normal, placement.normal)
        // scale * 0.12 m 背板 = 0.008 m 目标（上游 TraceReticleTest 冻结断言）。
        assertEquals(
            StageLayout.RETICLE_SIDE_METERS,
            placement.scale * StageLayout.RETICLE_PANEL_METERS,
            0.000001f,
        )
        assertTrue(StageLayout.RETICLE_BACKING_SCALE in 0.05f..0.08f)
    }
}
