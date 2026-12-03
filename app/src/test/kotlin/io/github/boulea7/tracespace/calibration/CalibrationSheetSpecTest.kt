package io.github.boulea7.tracespace.calibration

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 校准页几何常量锁定（SPEC §5.3：JVM 测试锁定几何常量）。
 * A4 300 dpi = 2480×3508；100 mm 方框 = 1181 px；10 mm 网格 10 格。
 */
class CalibrationSheetSpecTest {

    @Test
    fun a4At300DpiDimensions() {
        assertEquals(2480, CalibrationSheetSpec.PAGE_WIDTH_PX)
        assertEquals(3508, CalibrationSheetSpec.PAGE_HEIGHT_PX)
        assertEquals(300, CalibrationSheetSpec.DPI)
    }

    @Test
    fun hundredMillimeterBoxIs1181Pixels() {
        assertEquals(1181, CalibrationSheetSpec.BOX_SIZE_PX)
        val exact = 100f / 25.4f * 300f
        assertTrue("expected ~1181.10, got $exact", abs(exact - 1181f) < 0.6f)
    }

    @Test
    fun gridIsTenTenMillimeterCells() {
        assertEquals(10, CalibrationSheetSpec.GRID_CELLS)
        assertEquals(118.1f, CalibrationSheetSpec.GRID_CELL_PX, 0.01f)
    }

    @Test
    fun boxIsCenteredAndInsidePage() {
        val layout = CalibrationSheetSpec.layout()
        assertEquals(CalibrationSheetSpec.BOX_SIZE_PX, layout.boxSize)
        assertEquals(
            CalibrationSheetSpec.boxRightPx - CalibrationSheetSpec.boxLeftPx,
            layout.boxSize,
        )
        assertTrue(layout.boxLeft > CalibrationSheetSpec.MARGIN_X_PX)
        assertTrue(
            CalibrationSheetSpec.PAGE_WIDTH_PX - CalibrationSheetSpec.boxRightPx >
                CalibrationSheetSpec.MARGIN_X_PX,
        )
        // 水平居中误差 ≤ 1 px。
        val center = (CalibrationSheetSpec.boxLeftPx + CalibrationSheetSpec.boxRightPx) / 2f
        assertEquals(CalibrationSheetSpec.PAGE_WIDTH_PX / 2f, center, 1f)
    }

    @Test
    fun tickOffsetsSpanZeroToFullBox() {
        assertEquals(0f, CalibrationSheetSpec.tickOffsetPx(0), 0.001f)
        assertEquals(
            CalibrationSheetSpec.BOX_SIZE_PX.toFloat(),
            CalibrationSheetSpec.tickOffsetPx(CalibrationSheetSpec.GRID_CELLS),
            0.001f,
        )
        assertEquals(CalibrationSheetSpec.GRID_CELL_PX, CalibrationSheetSpec.tickOffsetPx(1), 0.001f)
    }
}
