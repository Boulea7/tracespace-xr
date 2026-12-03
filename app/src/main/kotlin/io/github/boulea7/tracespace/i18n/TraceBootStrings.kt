package io.github.boulea7.tracespace.i18n

import io.github.boulea7.tracespace.core.AppLanguage

/**
 * 领域核心落地阶段的最小启动屏双语表。
 *
 * 完整 `TraceCopy` 字符串表（SPEC §8：数据类 + zh/en 全覆盖 +
 * `I18nCompletenessTest`）由后续 W1/i18n 步骤补齐；本文件只覆盖临时
 * 启动根的少量文案，保证 Kotlin 源码中不残留模板中文硬编码。
 */
data class TraceBootCopy(
    val brand: String,
    val wordmarkZh: String,
    val subtitle: String,
    val coreReady: String,
    val languageToggle: String,
    val defaultReferenceLabel: String,
    val adjustmentsLabel: String,
)

object TraceBootStrings {
    private val zhCn = TraceBootCopy(
        brand = "TraceSpace",
        wordmarkZh = "空间描图台",
        subtitle = "MR 空间临摹 / 墙绘起型投影台",
        coreReady = "领域核心已就绪：标定状态机 · 冻结几何 · 原子存储与损坏恢复 · 练习统计",
        languageToggle = "EN",
        defaultReferenceLabel = "默认参考",
        adjustmentsLabel = "当前调整",
    )

    private val enUs = TraceBootCopy(
        brand = "TraceSpace",
        wordmarkZh = "Tracing Desk",
        subtitle = "MR spatial tracing & wall-projection desk",
        coreReady = "Domain core ready: calibration state machine, frozen geometry, atomic store with recovery, practice stats",
        languageToggle = "中",
        defaultReferenceLabel = "Default reference",
        adjustmentsLabel = "Adjustments",
    )

    fun forLanguage(language: AppLanguage): TraceBootCopy =
        if (language == AppLanguage.EN_US) enUs else zhCn
}
