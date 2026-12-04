package io.github.boulea7.tracespace.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 「角点 n/3」1 基计数门禁（onboarding 问题 3 / §4.2 cornerProgress）。
 *
 * 历史缺陷：UI 直接插值 0 基 [CalibrationStep.cornerIndex]，首点 AIM_TL
 * 显示「角点 0/3」、第二点 AIM_TR 显示「角点 1/3」，与引导句点名的角位
 * （左上 / 右上 / 左下）错位。[cornerProgressNumber] 把进行中的步骤映射为
 * 1 基当前角号，已完成 / 已恢复状态固定为 3。
 */
class CornerProgressNumberTest {

    @Test
    fun calibratingStepsAreOneBasedCornerNumbers() {
        assertEquals(1, cornerProgressNumber(CalibrationStatus.CALIBRATING, CalibrationStep.AIM_TL))
        assertEquals(2, cornerProgressNumber(CalibrationStatus.CALIBRATING, CalibrationStep.AIM_TR))
        assertEquals(3, cornerProgressNumber(CalibrationStatus.CALIBRATING, CalibrationStep.AIM_BL))
    }

    @Test
    fun terminalCalibratedAndRestoredReportThree() {
        assertEquals(3, cornerProgressNumber(CalibrationStatus.CALIBRATED, CalibrationStep.DONE))
        assertEquals(3, cornerProgressNumber(CalibrationStatus.RESTORED, CalibrationStep.DONE))
        // 即使状态不是 CALIBRATING（如 INVALID 停在某一步），计数仍按当前步骤
        // 的 1 基角号派生，不出现 0。
        assertEquals(2, cornerProgressNumber(CalibrationStatus.INVALID, CalibrationStep.AIM_TR))
        assertEquals(1, cornerProgressNumber(CalibrationStatus.NO_REFERENCE, CalibrationStep.AIM_TL))
    }
}
