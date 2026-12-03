/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * and third_party/tracing-kernel/upstream/measure/Geometry.kt
 * (upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License).
 *
 * 跟踪适配层的 PICO 无关数据模型。所有 `com.pico.spatial.*` 类型只允许出现在
 * `PicoStageTrackingSources.kt` 的薄转换层；订阅循环、快照竞争、失效裁决与
 * 射线求交全部基于 `core.Vec3` / `core.Triangle`，因此本层可在 JVM 单测中
 * 用假 `StagePlaneSource` / `StageHeadSource` 驱动。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Triangle
import io.github.boulea7.tracespace.core.Vec3

/**
 * 转换后的平面锚点原始数据（上游 `TraceTracking.put` 的输入形态）。
 *
 * @param basis 以 `anchor.transform` 变换单位 `LocalBasis`
 * （原点 + X/Y/Z 三轴）得到的 4 个世界点，作为锚点基线；
 * @param vertices 世界变换后的网格顶点；变换失败的顶点保留 `null` 以维持与
 * `indices` 的下标对齐（上游用 `getOrNull(indices[i]) ?: continue` 跳过）；
 * @param indices PICO 索引网格，每 3 个索引展开一个三角形。
 */
data class StageAnchorData(
    val id: String,
    val basis: List<Vec3>,
    val vertices: List<Vec3?>,
    val indices: List<Int>,
)

/**
 * 房间内一个已裁决表面。
 *
 * @param basis 防亚毫米累积的保存基线：非移动更新时保留上一份 basis
 * （与上游 `room[id] = RoomSurface(if (moved || previous == null) basis else previous.basis, ...)` 一致）；
 * @param triangles 展开后的索引三角形，头部射线与覆盖校验遍历全部三角形。
 */
data class StageSurface(
    val id: String,
    val basis: List<Vec3>,
    val triangles: List<Triangle>,
)

/**
 * HMD 头姿（世界坐标，米）。语义逐段对齐上游 `updateTarget`：
 * `forward = rotation × (0,0,-1)`（头部前向），`right = rotation × (1,0,0)`，
 * `up = rotation × (0,1,0)`。
 */
data class StageHeadPose(
    val origin: Vec3,
    val forward: Vec3,
    val right: Vec3,
    val up: Vec3,
)

/** 带接收时间戳的头姿样本；[observedAtMs] 为注入时钟的 epoch 毫秒。 */
data class StageHeadSample(
    val pose: StageHeadPose,
    val observedAtMs: Long,
)

/**
 * 50 ms 循环产出的瞄准样本：头部 8 m 射线与最近平面三角形的命中，
 * 以及该命中对应的头姿基与样本时间。Stage runtime 的唯一取点派发点
 * 据此构造 `core.MarkInput`。
 */
data class StageAim(
    val point: Vec3,
    val anchorId: String,
    val distanceM: Float,
    val pose: StageHeadPose,
    val observedPoseAtMs: Long,
)

/** 平面订阅更新事件（与 PICO `AnchorUpdate.Event` 一一对应，`UNKNOWN` 为上游忽略项）。 */
enum class StagePlaneEvent { ADDED, LOADED, UPDATED, REMOVED, UNKNOWN }

/** 一次平面订阅更新；REMOVED / UNKNOWN 不携带锚点几何。 */
data class StagePlaneUpdate(
    val event: StagePlaneEvent,
    val anchorId: String,
    val anchor: StageAnchorData? = null,
)

/** 平面 provider 运行态（PICO `TrackingState.RUNNING` 映射为 [RUNNING]）。 */
enum class StagePlaneState { RUNNING, NOT_RUNNING }

/** HMD provider 运行态（PICO `DataProvider.State.STARTED` 映射为 [STARTED]）。 */
enum class StageHeadState { STARTED, NOT_STARTED }

/** HMD 支持态分类；权限 / 不支持两类需要循环抛出对应异常以走降级路径。 */
enum class StageHeadSupport { SUPPORTED, WITHOUT_PERMISSION, DEVICE_NOT_SUPPORTED, OTHER }

/**
 * 跟踪循环阶段。适配层不持有用户可见文案（A 的文案键在 `i18n.TraceCopy`），
 * Stage runtime / UI 把阶段映射为 `TraceStatusKey` 与 `state.StageError`。
 */
enum class StageTrackingPhase {
    /** 会话已启动，正在获取平面 / 头姿 provider。 */
    STARTING,
    /** 平面未 RUNNING：等待环境平面跟踪（上游「等待环境平面跟踪」）。 */
    WAIT_PLANES,
    /** 平面就绪但头姿缺失 / 过期 / 非法：等待头部跟踪。 */
    WAIT_HEAD,
    /** 平面与新鲜头姿均就绪，每 tick 产出 [StageTrackingSnapshot.aim]。 */
    TRACKING,
    /** `SecurityException`：空间数据权限被拒（映射 `StageError.NEED_PERMISSION`）。 */
    FAILED_PERMISSION,
    /** `UnsupportedOperationException` / `LinkageError`：系统不提供空间跟踪。 */
    FAILED_UNSUPPORTED,
    /** 其他 `RuntimeException`：跟踪暂不可用。 */
    FAILED_UNAVAILABLE,
    /** 会话已释放（取消 / 异常收尾后）。 */
    STOPPED,
}

/** 每 tick 暴露的不可变跟踪快照。 */
data class StageTrackingSnapshot(
    val phase: StageTrackingPhase,
    val aim: StageAim? = null,
    val planeCount: Int = 0,
    val triangleCount: Int = 0,
    /** 最近一次收到的头姿样本时间（无论是否新鲜），供 runtime 区分 POSE_STALE / NO_SURFACE。 */
    val lastPoseAtMs: Long? = null,
)

/**
 * 标定上下文：Stage runtime 用 `CalibrationFlowState` 的
 * `anchorId` 与已取 marks 填充，供平面更新时做移动 / 覆盖裁决
 * （对应上游 `put` 中对 `paper.anchorId` / `paper.marks` 的判断）。
 */
data class StageCalibrationContext(
    val anchorId: String?,
    val marks: List<Vec3>,
)

/**
 * 平面状态变更事件。Stage runtime 据此驱动 `CalibrationMachine`
 * （中途失效 → `invalidateMidCalibration` + `Controller.reportCalibrationInvalid`）
 * 与已完成 frame 的严格失效路径。
 */
sealed interface StageTrackingEvent {
    /** 事件所属平面锚点 id（各子类均携带；runtime 据此做上游同构的 anchor 过滤）。 */
    val anchorId: String

    /** 锚点被系统 REMOVED（→ `CalibrationError.ANCHOR_REMOVED`）。 */
    data class AnchorRemoved(override val anchorId: String) : StageTrackingEvent

    /** 锚点 basis 相对基线任一轴位移 > 1 mm（→ `CalibrationError.ANCHOR_MOVED`）。 */
    data class AnchorMoved(override val anchorId: String) : StageTrackingEvent

    /** 已取角点不再被更新后的索引三角形覆盖（→ `CalibrationError.POINTS_NOT_COVERED`）。 */
    data class MarksNotCovered(override val anchorId: String) : StageTrackingEvent

    /** 待取命中点被新边界排除（仅清准星，不丢已取 marks；上游 `trackedHit = null`）。 */
    data class PendingAimLost(override val anchorId: String) : StageTrackingEvent
}
