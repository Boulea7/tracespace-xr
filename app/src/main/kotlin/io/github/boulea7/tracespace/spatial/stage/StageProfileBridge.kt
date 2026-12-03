package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.AnchorCodec
import io.github.boulea7.tracespace.core.AnchorTransform
import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.CalibrationProfile
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.Vec3

/**
 * 标定 profile 的纯映射 / 恢复裁决（docs/RUNTIME_WIRING.md §4）。
 *
 * 本对象不持有协程 / Android / PICO 类型：输入只有核心值对象与适配层的
 * [StageSurface]（PICO 无关的 basis + 索引三角形），因此保存字段映射与
 * 启动恢复裁决都可在 JVM 单测中锁定。持久化 JSON 往返见
 * `core.TraceCodec` / `CodecTest`，恢复前置规则复用 `core.AnchorCodec`。
 */
object StageProfileBridge {

    /**
     * 标定完成序列 → 待持久化 profile。
     *
     * - `anchorUuid` 取首个取点的 anchorId（machine 已保证三点同 anchor）；
     * - `basis` 取跟踪房间为该 anchor 保存的基线四**世界点**（与上游 `put()`
     *   用 `anchor.transform` 变换单位 LocalBasis 同一算法，且经防亚毫米
     *   累积保留）；构造轴变换时用 [AnchorTransform.fromBasisPoints] 把
     *   `[O, O+Rx, O+Ry, O+Rz]` 还原为原点 + 三轴；
     * - 三点世界坐标经 [AnchorTransform.fromFrameAnchor] 转锚点局部坐标；
     * - adjustments 取共享控制器当前值并经 [AdjustmentsRules.normalized]。
     *
     * 任一必要数据缺失（无当前参考 / flow 未完成 / 无 anchor / basis 非
     * 四向量 /  marks 非三点）返回 null，调用方跳过保存但不阻断成功态。
     */
    fun buildProfile(
        referenceId: String?,
        flow: CalibrationFlowState,
        basis: List<Vec3>?,
        adjustments: Adjustments,
        nowMs: Long,
    ): CalibrationProfile? {
        if (referenceId == null) return null
        if (!flow.completed || flow.frame == null) return null
        val anchorUuid = flow.anchorId?.takeIf { it.isNotBlank() } ?: return null
        if (flow.marks.size != 3) return null
        val baseline = basis?.takeIf { it.size == 4 } ?: return null
        // 房间 basis 是四个变换后世界点（真机形状），轴 = tip - origin。
        val anchor = AnchorTransform.fromBasisPoints(baseline) ?: return null

        val localMarks = AnchorTransform.fromFrameAnchor(anchor, flow.marks)
        val frame = flow.frame
        return CalibrationProfile(
            referenceId = referenceId,
            anchorUuid = anchorUuid,
            localMarks = localMarks,
            frameWidthM = frame.widthM,
            frameHeightM = frame.heightM,
            frame = frame,
            basisBaseline = baseline,
            adjustments = AdjustmentsRules.normalized(adjustments),
            createdAtEpochMs = nowMs,
        )
    }

    /** 启动恢复裁决。 */
    sealed interface RestoreOutcome {
        /** 校验通过：[frame] 为当前 basis 重建的标定框，[worldMarks] 为三点世界坐标。 */
        data class Restored(
            val frame: PaperFrame,
            val worldMarks: List<Vec3>,
            val basis: List<Vec3>,
        ) : RestoreOutcome

        /**
         * 暂不可恢复且原因未定：profile 已失效，或对应 anchor 尚未进入房间
         * （3.5 s 快照 / 实时订阅仍在填充）。调用方应继续等待或按超时静默
         * 回到三点标定（SPEC §5.6：找不到锚点 / 校验失败引导三点标定）。
         */
        data object Pending : RestoreOutcome

        /** 确定性恢复失败：[reason] 为严格失效原因，供运行时走 INVALID 通路。 */
        data class Unavailable(val reason: CalibrationError) : RestoreOutcome
    }

    /**
     * 用当前房间表面裁决 profile 能否恢复：
     * 已失效 / 表面缺失 → [RestoreOutcome.Pending]（失效 profile 由调用方
     * 直接放弃，不重试）；当前点 basis 无法还原轴契约 →
     * [CalibrationError.POINTS_NOT_COVERED]；原始四点逐点漂移 >1 mm →
     * [CalibrationError.ANCHOR_MOVED]；恢复三点不被当前三角形覆盖 →
     * [CalibrationError.POINTS_NOT_COVERED]；全部通过 →
     * [RestoreOutcome.Restored]（frame 由校正后的 worldMarks 经
     * [PaperFrame.fromMarks] 重建）。
     */
    fun restore(profile: CalibrationProfile, surface: StageSurface?): RestoreOutcome {
        if (profile.isInvalidated) return RestoreOutcome.Pending
        if (surface == null) return RestoreOutcome.Pending

        val currentBasis = surface.basis
        // 点形式 basis 必须能还原为有限轴契约（size==4 且全有限）。
        val transform = AnchorTransform.fromBasisPoints(currentBasis)
            ?: return RestoreOutcome.Unavailable(CalibrationError.POINTS_NOT_COVERED)
        // 漂移比较仍用原始四点 basisBaseline / currentBasis 逐点比较，
        // 与 StagePlaneRoom.put 的 surfaceMoved 语义一致（点形式）。
        if (AnchorCodec.surfaceMoved(profile.basisBaseline, currentBasis)) {
            return RestoreOutcome.Unavailable(CalibrationError.ANCHOR_MOVED)
        }

        val worldMarks = profile.localMarks.map { transform.toWorld(it) }
        if (worldMarks.size != 3 ||
            worldMarks.any { !AnchorCodec.coversPoint(it, surface.triangles) }
        ) {
            return RestoreOutcome.Unavailable(CalibrationError.POINTS_NOT_COVERED)
        }
        val frame = profile.restoreFrame(currentBasis)
            ?: return RestoreOutcome.Unavailable(CalibrationError.POINTS_NOT_COVERED)
        return RestoreOutcome.Restored(frame, worldMarks, currentBasis)
    }
}
