/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`PlaneTrackingManager.subscribeAnchorUpdate` / `start` / `stop` /
 * `loadAllAnchors`、`HMDTrackingProvider` 监听循环、`LocalBasis` 经
 * `Matrix4.point` 展开 basis 与索引三角形、头姿旋转基转换，
 * upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * PICO Spatial 类型隔离边界：本文件是适配层中唯一引用 `com.pico.spatial.*`
 * 的生产代码；所有输出都转换为 `core.Vec3` 与 `StageTrackingModel` 的
 * PICO 无关类型。跟踪循环 / 裁决 / 求交在 `StageTrackingRunner` 等纯 Kotlin
 * 类中，可用假 source 在 JVM 单测覆盖。
 *
 * 依赖坐标与参考套件一致：PICO Spatial BOM 6.3.4 的
 * `com.pico.spatial.sense:sense` 与 `com.pico.spatial.tracking:tracking`
 * （数学 / Cancellable 类由已声明的 `com.pico.spatial.foundation:foundation`
 * 提供），无需新增依赖。
 */
package io.github.boulea7.tracespace.spatial.stage

import com.pico.spatial.core.math.Matrix4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Vector4
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.TrackingState
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDTrackingData
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import io.github.boulea7.tracespace.core.Vec3
import kotlin.math.abs

/** 单位 LocalBasis：原点 + X/Y/Z 三轴（与上游 `LocalBasis` 相同）。 */
private val LOCAL_BASIS: List<Vec3> = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)

/**
 * 生产环境平面跟踪源：直接包进程级 [PlaneTrackingManager] 单例。
 * 方法不吞 SDK 异常——权限 / 运行时异常由 `StageTrackingRunner` 分类。
 */
class PicoStagePlaneSource : StagePlaneSource {

    override val state: StagePlaneState
        get() = if (PlaneTrackingManager.state == TrackingState.RUNNING) {
            StagePlaneState.RUNNING
        } else {
            StagePlaneState.NOT_RUNNING
        }

    override fun subscribe(onUpdate: (StagePlaneUpdate) -> Unit): StageSubscription {
        val cancellable = PlaneTrackingManager.subscribeAnchorUpdate { update ->
            onUpdate(update.toStageUpdate())
        }
        return StageSubscription { runCatching { cancellable.cancel() } }
    }

    override fun start() {
        PlaneTrackingManager.start()
    }

    override fun stop() {
        PlaneTrackingManager.stop()
    }

    override suspend fun loadAllAnchors(): List<StageAnchorData> =
        PlaneTrackingManager.loadAllAnchors()
            ?.mapNotNull { anchor -> anchor.toStageAnchorData() }
            ?: emptyList()
}

/**
 * 生产环境 HMD 头姿源：每个 Stage 会话新建一个 [HMDTrackingProvider]
 * （与上游 `collectRoom` 内 `HMDTrackingProvider()` 一致），监听器在
 * removeListener 时按同一包装实例移除。
 */
class PicoStageHeadSource : StageHeadSource {

    private val provider = HMDTrackingProvider()
    private val listeners =
        LinkedHashMap<(StageHeadPose) -> Unit, DataProvider.DataListener<HMDTrackingData>>()

    override val state: StageHeadState
        get() = if (provider.state == DataProvider.State.STARTED) {
            StageHeadState.STARTED
        } else {
            StageHeadState.NOT_STARTED
        }

    override val supportState: StageHeadSupport
        get() = when (provider.supportState) {
            DataProvider.SupportState.WITHOUT_PERMISSION -> StageHeadSupport.WITHOUT_PERMISSION
            DataProvider.SupportState.DEVICE_NOT_SUPPORTED -> StageHeadSupport.DEVICE_NOT_SUPPORTED
            DataProvider.SupportState.SUPPORTED,
            DataProvider.SupportState.NONE,
            DataProvider.SupportState.NOT_IN_FULL_SPACE,
            DataProvider.SupportState.UNKNOWN,
        -> StageHeadSupport.OTHER
        }

    override fun addListener(onPose: (StageHeadPose) -> Unit) {
        val picoListener = DataProvider.DataListener<HMDTrackingData> { data ->
            onPose(data.hmdPose.toStagePose())
        }
        listeners[onPose] = picoListener
        provider.addListener(picoListener)
    }

    override fun removeListener(onPose: (StageHeadPose) -> Unit) {
        val picoListener = listeners.remove(onPose) ?: return
        runCatching { provider.removeListener(picoListener) }
    }

    override fun start() {
        provider.start()
    }

    override fun stop() {
        runCatching { provider.stop() }
    }
}

/** `AnchorUpdate<PlaneAnchor>` → 适配层更新模型（事件枚举一一映射）。 */
private fun AnchorUpdate<PlaneAnchor>.toStageUpdate(): StagePlaneUpdate {
    val plane = anchor
    val mappedEvent = when (event) {
        AnchorUpdate.Event.ADDED -> StagePlaneEvent.ADDED
        AnchorUpdate.Event.LOADED -> StagePlaneEvent.LOADED
        AnchorUpdate.Event.UPDATED -> StagePlaneEvent.UPDATED
        AnchorUpdate.Event.REMOVED -> StagePlaneEvent.REMOVED
        AnchorUpdate.Event.UNKNOWN -> StagePlaneEvent.UNKNOWN
    }
    val data = if (mappedEvent == StagePlaneEvent.ADDED ||
        mappedEvent == StagePlaneEvent.LOADED ||
        mappedEvent == StagePlaneEvent.UPDATED
    ) {
        plane.toStageAnchorData()
    } else {
        null
    }
    return StagePlaneUpdate(
        event = mappedEvent,
        anchorId = plane.anchorUUID.toString(),
        anchor = data,
    )
}

/**
 * `PlaneAnchor` → [StageAnchorData]，逐行移植上游 `put` 的变换展开：
 * `anchor.transform.toMatrix4()` 后用齐次除法变换单位 LocalBasis 与顶点；
 * 任一 basis 点变换失败返回 null（上游 `?: return forget(id)`）。
 */
private fun PlaneAnchor.toStageAnchorData(): StageAnchorData? {
    val id = anchorUUID.toString()
    val matrix = transform.toMatrix4()
    val basis = LOCAL_BASIS.map { point -> matrix.transformPoint(point) ?: return null }
    val vertices = vertices.map { vertex ->
        matrix.transformPoint(Vec3(vertex.x, vertex.y, vertex.z))
    }
    return StageAnchorData(
        id = id,
        basis = basis,
        vertices = vertices,
        indices = indices,
    )
}

/** 上游私有 `Matrix4.point(V3)` 的 core 版本：齐次坐标透视除法 + 有限性校验。 */
private fun Matrix4.transformPoint(point: Vec3): Vec3? {
    val projected = times(Vector4(point.x, point.y, point.z, 1f))
    if (!projected.w.isFinite() || abs(projected.w) < 0.000001f) return null
    return Vec3(
        x = projected.x / projected.w,
        y = projected.y / projected.w,
        z = projected.z / projected.w,
    ).takeIf { it.isFinite() }
}

/** `HMDPose` → [StageHeadPose]：前向 / 右 / 上旋转基与上游 `updateTarget` 相同。 */
private fun com.pico.spatial.tracking.hmd.HMDPose.toStagePose(): StageHeadPose {
    val rotation = rotation
    return StageHeadPose(
        origin = position.toCoreVec3(),
        forward = rotation.rotateVector(Vector3(0f, 0f, -1f)).toCoreVec3(),
        right = rotation.rotateVector(Vector3(1f, 0f, 0f)).toCoreVec3(),
        up = rotation.rotateVector(Vector3(0f, 1f, 0f)).toCoreVec3(),
    )
}

private fun Vector3.toCoreVec3(): Vec3 = Vec3(x = x, y = y, z = z)
