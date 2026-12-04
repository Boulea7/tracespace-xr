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

    @Test
    fun onboardingCopyMatchesFinalSection41AndHasNoPlaceholders() {
        val zh = TraceI18n.ZH_CN
        val en = TraceI18n.EN_US
        assertEquals("三步，把线稿描到真实纸上", zh.onboardingTitle)
        assertEquals("Trace your line art onto real paper in 3 steps", en.onboardingTitle)
        assertEquals("开始选图", zh.onboardingPrimary)
        assertEquals("Start picking", en.onboardingPrimary)
        assertEquals("先看校准页", zh.onboardingSecondary)
        assertEquals("View calibration sheet", en.onboardingSecondary)
        assertEquals("重新查看使用引导", zh.onboardingReplay)
        assertEquals("Replay the quick guide", en.onboardingReplay)
        // 三步标题 / 正文关键口径（16 张、实际大小 100%、三个角、离线）。
        assertTrue(zh.onboardingStep1Body.contains("16 张原创线稿"))
        assertTrue(en.onboardingStep1Body.contains("16 built-in original line arts"))
        assertTrue(zh.onboardingStep2Body.contains("实际大小 100%"))
        assertTrue(en.onboardingStep2Body.contains("Actual size / 100%"))
        assertTrue(zh.onboardingStep3Body.contains("左上、右上、左下"))
        assertTrue(en.onboardingStep3Body.contains("top-left, top-right and bottom-left"))
        assertTrue(zh.onboardingFooter.contains("设置 → 隐私政策"))
        assertTrue(en.onboardingFooter.contains("Settings → Privacy policy"))
        // 发行方信息未提供：页脚不得保留评审稿占位符，也不得引入网址 / 邮箱。
        listOf(zh.onboardingFooter, en.onboardingFooter, zh.onboardingTitle, en.onboardingTitle)
            .forEach { text ->
                assertTrue("placeholder leaked: $text", !text.contains("{{"))
                assertTrue("placeholder leaked: $text", !text.contains("}}"))
            }
    }
}
