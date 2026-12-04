package io.github.boulea7.tracespace.i18n

import io.github.boulea7.tracespace.core.TraceStatusKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 双语键齐全性门禁（SPEC §8：键齐全性由数据类字符串表 + 本测试保证）。
 * 任何新增 UI 文案必须同时进入 [TraceCopyKeys.ALL] 与 zh/en 两张表，
 * 且每个核心状态键都能解析为非空完整句。
 */
class TraceCopyCompletenessTest {

    @Test
    fun everyDeclaredKeyIsPresentAndNonBlankInBothLanguages() {
        TraceCopyKeys.ALL.forEach { key ->
            assertTrue("zh copy missing/blank key: $key", TraceI18n.ZH_CN.strings[key]?.isNotBlank() == true)
            assertTrue("en copy missing/blank key: $key", TraceI18n.EN_US.strings[key]?.isNotBlank() == true)
        }
    }

    @Test
    fun copyMapsContainExactlyTheDeclaredKeySet() {
        assertEquals(TraceCopyKeys.ALL.toSet(), TraceI18n.ZH_CN.strings.keys)
        assertEquals(TraceCopyKeys.ALL.toSet(), TraceI18n.EN_US.strings.keys)
    }

    @Test
    fun everyStatusKeyResolvesToLocalizedSentence() {
        val keys = listOf(
            TraceStatusKey.READY,
            TraceStatusKey.LANGUAGE_SWITCHED,
            TraceStatusKey.CALIB_AIM_TL,
            TraceStatusKey.CALIB_AIM_TR,
            TraceStatusKey.CALIB_AIM_BL,
            TraceStatusKey.CALIB_DONE,
            TraceStatusKey.CALIB_COUNTDOWN,
            TraceStatusKey.CALIB_CANCEL_COUNTDOWN,
            TraceStatusKey.CALIB_RETAKE,
            TraceStatusKey.CALIB_EXIT,
            TraceStatusKey.ERROR_NO_SURFACE,
            TraceStatusKey.ERROR_POSE_STALE,
            TraceStatusKey.ERROR_CROSS_PLANE,
            TraceStatusKey.ERROR_EDGE_RANGE,
            TraceStatusKey.ERROR_SKEW,
            TraceStatusKey.ERROR_HEIGHT_RANGE,
            TraceStatusKey.ERROR_DUPLICATE,
            TraceStatusKey.RECOVERING,
            TraceStatusKey.RESTORED,
            TraceStatusKey.INVALID_ANCHOR_REMOVED,
            TraceStatusKey.INVALID_ANCHOR_MOVED,
            TraceStatusKey.INVALID_POINTS_NOT_COVERED,
            TraceStatusKey.INVALID_POSE_LOST,
            TraceStatusKey.RECALIBRATE_CONFIRM,
            TraceStatusKey.LOCKED_HINT,
            TraceStatusKey.DATA_RESTORED,
            TraceStatusKey.DATA_RESET,
        )
        keys.forEach { key ->
            val zh = TraceI18n.ZH_CN.status(key, 0)
            val en = TraceI18n.EN_US.status(key, 0)
            assertTrue("zh status unresolved: $key -> '$zh'", zh.isNotBlank() && zh != key)
            assertTrue("en status unresolved: $key -> '$en'", en.isNotBlank() && en != key)
        }
    }

    @Test
    fun languageSwitchChangesVisibleCopy() {
        assertEquals("图库", TraceI18n.ZH_CN.navLibrary)
        assertEquals("Library", TraceI18n.EN_US.navLibrary)
        assertEquals("左上角", TraceI18n.ZH_CN.cornerName(0))
        assertEquals("top-right", TraceI18n.EN_US.cornerName(1))
        assertEquals("左下角", TraceI18n.ZH_CN.cornerName(2))
        assertEquals("简体中文", TraceI18n.ZH_CN.languageZh)
        assertEquals("English", TraceI18n.EN_US.languageEn)
    }

    @Test
    fun cornerProgressUsesOneBasedCurrentCornerNumber() {
        // 入参为 1 基当前角号（core.cornerProgressNumber 的输出口径）：
        // 首点必须是「角点 1/3」而不是旧的「角点 0/3」。
        assertEquals("角点 1/3", TraceI18n.ZH_CN.cornerProgress(1))
        assertEquals("角点 2/3", TraceI18n.ZH_CN.cornerProgress(2))
        assertEquals("角点 3/3", TraceI18n.ZH_CN.cornerProgress(3))
        assertEquals("Corner 1/3", TraceI18n.EN_US.cornerProgress(1))
        assertEquals("Corner 2/3", TraceI18n.EN_US.cornerProgress(2))
        assertEquals("Corner 3/3", TraceI18n.EN_US.cornerProgress(3))
    }
}
