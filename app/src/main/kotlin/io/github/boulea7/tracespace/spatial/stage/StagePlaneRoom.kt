/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`room` / `RoomSurface` / `put` / `forget` / `invalidate` 裁决与
 * `loadSnapshot` 的 `changedDuringSnapshot` 竞争集合，upstream commit 564f960,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 纯 Kotlin 表面仓库：不持有协程 / PICO 类型，所有裁决复用 A 核心冻结规则
 * （`CalibrationRules.surfaceMoved` 1 mm 漂移、`CalibrationRules.coversPoint`
 * 三角形覆盖），JVM 可测。协程侧的快照 Job 与令牌身份检查在
 * `StageTrackingRunner`。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationRules
import io.github.boulea7.tracespace.core.Triangle

/**
 * 快照竞争集合（上游 `changedDuringSnapshot`）。
 *
 * 快照启动时 [begin] 产生一个新的可变集合令牌；快照期间实时订阅到达的 id
 * 经 [noteChanged] 记入当前令牌。快照合并时只处理**不在**令牌中的锚点
 * （实时更新已获胜），并通过 [isCurrent] 校验令牌身份——快照被取消 / 重启后
 * 旧 Job 的结果不得再合并。
 */
class StageSnapshotGate {
    private var activeChanged: MutableSet<String>? = null

    /** 开启新一轮快照竞争，返回令牌集合（同时作为合并时的 changedIds）。 */
    fun begin(): MutableSet<String> {
        val changed = mutableSetOf<String>()
        activeChanged = changed
        return changed
    }

    /** 记录快照期间到达的实时更新 id；无活动快照时为空操作。 */
    fun noteChanged(anchorId: String) {
        activeChanged?.add(anchorId)
    }

    /** 令牌是否仍是当前活动集合（身份比较，与上游 `=== changed` 一致）。 */
    fun isCurrent(token: MutableSet<String>): Boolean = activeChanged === token

    /** 快照结束；仅当令牌仍为当前集合时清除。 */
    fun finish(token: MutableSet<String>) {
        if (activeChanged === token) activeChanged = null
    }

    /** provider 离开 RUNNING / 会话收尾：作废所有进行中的快照竞争。 */
    fun cancel() {
        activeChanged = null
    }
}

/**
 * 房间表面仓库 + 失效裁决（上游 `TraceTracking` 的 `room` / `faces` 与
 * `put` / `forget` / `invalidate` 段的纯逻辑部分）。
 *
 * 所有方法均为同步、非挂起；生产循环把全部房间访问收敛在同一协程上下文
 * （Stage runtime 的 Main-immediate scope），与上游单线程语义一致。
 */
class StagePlaneRoom {

    private val surfaces = LinkedHashMap<String, StageSurface>()

    val planeCount: Int get() = surfaces.size

    /** 全部表面的全部三角形（头部射线遍历用）。 */
    val allTriangles: List<Triangle> get() = surfaces.values.flatMap { it.triangles }

    /** 当前表面快照列表（射线求交入参；每次调用生成新列表）。 */
    fun surfaceList(): List<StageSurface> = surfaces.values.toList()

    fun surface(anchorId: String): StageSurface? = surfaces[anchorId]

    /** 平面 provider 停止 / 会话结束时清空（上游 `room.clear(); faces = emptyList()`）。 */
    fun clear() {
        surfaces.clear()
    }

    /**
     * 应用一条订阅更新。
     *
     * @param calibration 当前标定上下文（machine 的 anchorId + 已取 marks）；
     * 标定尚未开始时传 `null`，只做表面维护与待取命中边界裁决。
     * @param pendingAim 最近一次瞄准命中；用于「新边界排除待取点」裁决。
     * @return 本次更新产生的跟踪事件（可能为空）。
     */
    fun applyUpdate(
        update: StagePlaneUpdate,
        calibration: StageCalibrationContext?,
        pendingAim: StageAim?,
    ): List<StageTrackingEvent> = when (update.event) {
        StagePlaneEvent.REMOVED -> remove(update.anchorId)
        StagePlaneEvent.UNKNOWN -> emptyList()
        else -> {
            val anchor = update.anchor ?: return emptyList()
            put(anchor, calibration, pendingAim)
        }
    }

    /**
     * REMOVED 处理（上游 `forget` → `invalidate(id, ...)`）：
     * 无论房间中是否已有该锚点都发出 [StageTrackingEvent.AnchorRemoved]，
     * 由 runtime 按 machine 当前状态决定是否清标定。
     */
    fun remove(anchorId: String): List<StageTrackingEvent> {
        surfaces.remove(anchorId)
        return listOf(StageTrackingEvent.AnchorRemoved(anchorId))
    }

    /**
     * ADDED / LOADED / UPDATED 处理（上游 `put`）。
     *
     * 裁决顺序与阈值逐段保留：
     * 1. 展开三角形为空 → 按 `forget(id)` 处理；
     * 2. basis 相对保存基线任一轴位移 > 1 mm → [StageTrackingEvent.AnchorMoved]；
     * 3. 否则若标定锚点正是该 id 且任一已取点不被新三角形覆盖 →
     *    [StageTrackingEvent.MarksNotCovered]；
     * 4. 待取命中属于该 id 且不被新边界覆盖 → [StageTrackingEvent.PendingAimLost]；
     * 5. 保存 basis：移动或首次出现用新 basis，否则保留旧基线（防止亚毫米
     *    反复精化累积）。
     */
    fun put(
        anchor: StageAnchorData,
        calibration: StageCalibrationContext?,
        pendingAim: StageAim?,
    ): List<StageTrackingEvent> {
        val id = anchor.id
        if (id.isBlank()) return emptyList()

        val triangles = StageAnchorMesh.expandTriangles(id, anchor.vertices, anchor.indices)
        if (triangles.isEmpty()) {
            surfaces.remove(id)
            return listOf(StageTrackingEvent.AnchorRemoved(id))
        }

        val previous = surfaces[id]
        val moved = previous != null && CalibrationRules.surfaceMoved(previous.basis, anchor.basis)
        val events = ArrayList<StageTrackingEvent>(2)

        if (moved) {
            events += StageTrackingEvent.AnchorMoved(id)
        } else if (
            calibration?.anchorId == id &&
            calibration.marks.any { mark -> !CalibrationRules.coversPoint(mark, triangles) }
        ) {
            events += StageTrackingEvent.MarksNotCovered(id)
        }

        if (pendingAim != null &&
            pendingAim.anchorId == id &&
            !CalibrationRules.coversPoint(pendingAim.point, triangles)
        ) {
            events += StageTrackingEvent.PendingAimLost(id)
        }

        val storedBasis = if (moved || previous == null) anchor.basis else previous.basis
        surfaces[id] = StageSurface(id = id, basis = storedBasis, triangles = triangles)
        return events
    }

    /**
     * 合并 3.5 s `loadAllAnchors` 快照（上游 `loadSnapshot` 的合并段）。
     *
     * 快照期间已通过实时订阅处理的 id 在 [changedIds] 中，一律跳过
     * （实时更新获胜，包括快照后重启的场景）；[planeRunning] 为 false 时
     * 整批跳过（调用方已先校验状态，这里再兜底）。
     */
    fun mergeSnapshot(
        anchors: List<StageAnchorData>,
        changedIds: Set<String>,
        planeRunning: Boolean,
        calibration: StageCalibrationContext?,
        pendingAim: StageAim?,
    ): List<StageTrackingEvent> {
        if (!planeRunning) return emptyList()
        val events = ArrayList<StageTrackingEvent>()
        for (anchor in anchors) {
            if (anchor.id in changedIds) continue
            events += put(anchor, calibration, pendingAim)
        }
        return events
    }
}
