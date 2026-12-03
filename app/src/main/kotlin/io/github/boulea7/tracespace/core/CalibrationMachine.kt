package io.github.boulea7.tracespace.core

/**
 * 三点标定状态机（SPEC §5.4）。
 *
 * 这是与 PICO 跟踪解耦的纯领域机：Stage runtime 把每次命中 + 头姿样本
 * 包装成 [MarkInput] 喂给 [CalibrationMachine.mark]，机内执行与参考内核
 * `PaperRegistration.add` 相同顺序的严格校验，但把中文错误文案替换为稳定的
 * [CalibrationError] 键，便于双语表与精确重试提示。
 *
 * 状态不可变：每次 [mark] / [retake] / [invalidate] 返回新的
 * [CalibrationFlowState]，调用方（未来的 TraceSessionController）持有最新值。
 */

/** 一次取点输入。 */
data class MarkInput(
    /** 命中点（世界坐标，米）。 */
    val point: Vec3,
    /** 命中平面 / anchor id；空白视为无有效表面。 */
    val anchorId: String?,
    /** 头姿样本时间戳（epoch ms）；null 表示无新鲜姿态。 */
    val observedPoseAtMs: Long?,
    /** 当前时间（epoch ms），由注入时钟提供。 */
    val nowMs: Long,
    /** 跟踪层是否报告了有效命中（准星有交点）。 */
    val hasSurfaceHit: Boolean = true,
)

/** 标定流程状态（仅 S3 三点取点子流程；总状态见 [TraceSessionState]）。 */
data class CalibrationFlowState(
    val anchorId: String? = null,
    val marks: List<Vec3> = emptyList(),
    val step: CalibrationStep = CalibrationStep.AIM_TL,
    val frame: PaperFrame? = null,
    /** 最近一次拒绝 / 失效原因；成功推进时清空。 */
    val lastError: CalibrationError? = null,
    val completed: Boolean = false,
) {
    val markCount: Int get() = marks.size

    /** 已取角点序号（0..2）；完成后为 3。 */
    val cornerIndex: Int get() = marks.size
}

class CalibrationMachine {

    /**
     * 处理一次取点。校验顺序与内核一致：
     * 有效命中 → 姿态新鲜 → 同平面 → 边限 → 直角偏斜 → 高度边限 → 构造 frame。
     * 任何拒绝都保留已取 marks（可重试当前角点），不回退步骤。
     */
    fun mark(state: CalibrationFlowState, input: MarkInput): CalibrationFlowState {
        if (state.completed || state.frame != null) {
            // 已完成：忽略多余取点（产品层应已切到调整态）。
            return state
        }

        // 1) 有效表面 / 命中点合法性。
        val anchorId = input.anchorId?.takeIf { it.isNotBlank() }
        if (!input.hasSurfaceHit || anchorId == null || !input.point.isFinite()) {
            return state.withError(CalibrationError.NO_SURFACE)
        }

        // 2) 头姿新鲜度（≤300 ms，且非未来样本）。
        if (!CalibrationRules.isFreshPose(input.observedPoseAtMs, input.nowMs)) {
            return state.withError(CalibrationError.POSE_STALE)
        }

        // 3) 第一点：记录 anchor 与左上点，进入右上。
        if (state.marks.isEmpty()) {
            return CalibrationFlowState(
                anchorId = anchorId,
                marks = listOf(input.point),
                step = CalibrationStep.AIM_TR,
                lastError = null,
            )
        }

        // 4) 后续点必须与第一点同一 anchor / 平面。
        if (state.anchorId != null && anchorId != state.anchorId) {
            return state.withError(CalibrationError.CROSS_PLANE)
        }

        val m0 = state.marks.first()
        val fromFirst = input.point - m0
        val span = fromFirst.length()

        // 5) 跨度边限（第二点为顶边宽；第三点为左上→左下跨度，与内核一致）。
        if (!CalibrationRules.edgeSpanValid(span)) {
            return state.withError(CalibrationError.EDGE_RANGE)
        }

        // 6) 第二点（右上）：边限通过即接受，进入左下。
        if (state.marks.size == 1) {
            if (span <= 1e-9f) return state.withError(CalibrationError.DUPLICATE_POINT)
            return state.copy(
                marks = state.marks + input.point,
                step = CalibrationStep.AIM_BL,
                lastError = null,
            )
        }

        // 7) 第三点（左下）：直角偏斜校验。
        val m1 = state.marks[1]
        val width = m0.distanceTo(m1)
        val right = (m1 - m0) * (1f / width)
        val skew = fromFirst.dot(right)
        if (!CalibrationRules.skewWithinLimit(skew, span)) {
            return state.withError(CalibrationError.SKEW_NOT_RIGHT)
        }

        val downEdge = fromFirst - right * skew
        val height = downEdge.length()
        if (!CalibrationRules.edgeSpanValid(height)) {
            return state.withError(CalibrationError.HEIGHT_RANGE)
        }

        val frame = PaperFrame.fromMarks(m0, m1, input.point)
            ?: return state.withError(CalibrationError.DUPLICATE_POINT)

        return state.copy(
            marks = state.marks + input.point,
            step = CalibrationStep.DONE,
            frame = frame,
            lastError = null,
            completed = true,
        )
    }

    /**
     * 「重新取点」：清空 marks / frame / anchor，回到第 1 点
     * （SPEC §5.4 第 8 步；同时取消倒计时由计时层 [Countdown] 负责）。
     */
    fun retake(): CalibrationFlowState = CalibrationFlowState()

    fun retake(state: CalibrationFlowState): CalibrationFlowState = retake()

    /**
     * 标定中途平面失效（锚点移除 / 移动 / 覆盖丢失）：清空 marks 回第 1 点，
     * 携带原因引导重新环顾取点（SPEC §5.4 第 8 步）。
     */
    fun invalidateMidCalibration(reason: CalibrationError): CalibrationFlowState =
        CalibrationFlowState(lastError = reason)
}

private fun CalibrationFlowState.withError(reason: CalibrationError): CalibrationFlowState =
    copy(lastError = reason)
