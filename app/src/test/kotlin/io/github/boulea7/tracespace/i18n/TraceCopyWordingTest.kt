package io.github.boulea7.tracespace.i18n

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * onboarding §4.2/§4.3 文案定稿门禁（Item 4）：锁定品牌词、导航命名与
 * 标定完成自检句的关键口径，防止后续回退到旧措辞（「空间描图台」、
 * 英文 Tab 名 "Sheet"、缺少 100 mm 核对引导）。
 *
 * 键齐全性 / 双语非空由 [TraceCopyCompletenessTest] 强制；本类只锁
 * 评审定稿的关键字符串。
 */
class TraceCopyWordingTest {

    @Test
    fun brandAndNavWordingMatchOnboardingFinalCopy() {
        assertEquals("临摹台", TraceI18n.ZH_CN.wordmark)
        assertEquals("Tracing Desk", TraceI18n.EN_US.wordmark)
        assertEquals("Calibration", TraceI18n.EN_US.navCalibration)
        assertEquals("校准页", TraceI18n.ZH_CN.navCalibration)
    }

    @Test
    fun calibrationDoneHintGuides100mmCheckAndScaleOrRecalibrate() {
        val zh = TraceI18n.ZH_CN.calibDoneHint
        val en = TraceI18n.EN_US.calibDoneHint
        assertTrue("ZH calibDoneHint must mention 100 mm: $zh", zh.contains("100 mm"))
        assertTrue("ZH calibDoneHint must mention 大小微调: $zh", zh.contains("大小"))
        assertTrue("ZH calibDoneHint must mention 重新标定: $zh", zh.contains("重新标定"))
        assertTrue("EN calibDoneHint must mention 100 mm: $en", en.contains("100 mm"))
        assertTrue("EN calibDoneHint must mention Scale: $en", en.contains("Scale"))
        assertTrue("EN calibDoneHint must mention Recalibrate: $en", en.contains("Recalibrate"))
    }

    @Test
    fun markHintOnlyPromisesWiredPaths() {
        // 只描述已接线路径（HUD 按钮 / 3 秒倒计时 / 键盘）；不得承诺尚未接线的
        // 直接扳机取点映射。
        val zh = TraceI18n.ZH_CN.stageMarkHint
        val en = TraceI18n.EN_US.stageMarkHint
        assertTrue(zh.contains("立即取点"))
        assertTrue(zh.contains("Space / Enter"))
        assertTrue(en.contains("Mark now"))
        assertTrue(en.contains("Space / Enter"))
    }
}
