package io.github.boulea7.tracespace.core

/**
 * 线稿选色的纸白兜底策略（SPEC §5.5：「选纸白时自动建议增强 + 高不透明度」）。
 *
 * 纸白 `InkColor.PAPER_WHITE`（#F5F2E9）与暖白纸面（#F7F4EC）明度几乎相同，
 * 单色着色后线条在真实纸上对比不足；因此选中纸白时：
 *  1. 打开线稿边缘增强（输出高对比墨线遮罩后再按所选色着色）；
 *  2. 把不透明度抬到 [PAPER_WHITE_MIN_OPACITY] 以上（用户已设更高值时保留）。
 *
 * 其它四色只改 `ink`，不产生附带调整。本对象是纯函数，UI / Controller 负责
 * 把结果经既有 setter 派发（锁定守卫仍在 reducer）；交互计划第 11 项的
 * 「纸白兜底策略助手」复用本策略。
 */
object InkSelectionPolicy {

    /** 纸白线条的最低不透明度（领域比率；对应 UI 90%）。 */
    const val PAPER_WHITE_MIN_OPACITY: Float = 0.9f

    /**
     * 计算选中 [ink] 后应有的完整调整参数（含新 ink）。调用方仍需把
     * `ink` 与附带变更分别经 Controller 派发，或据此构造单一变更。
     */
    fun adjustmentsAfterInkSelected(current: Adjustments, ink: InkColor): Adjustments {
        val withInk = AdjustmentsRules.withInk(current, ink)
        if (ink != InkColor.PAPER_WHITE) return withInk
        return withInk.copy(
            lineArtEnabled = true,
            opacity = AdjustmentsRules.clampOpacity(
                maxOf(withInk.opacity, PAPER_WHITE_MIN_OPACITY),
            ),
        )
    }
}
