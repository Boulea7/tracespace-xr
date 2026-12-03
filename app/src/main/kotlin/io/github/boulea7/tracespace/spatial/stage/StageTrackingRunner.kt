/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`TraceTracking.run` / `collectRoom` / `loadSnapshot` / `updateTarget`
 * 的订阅 + 3.5 s 快照竞争 + 50 ms 头姿循环 + 进程级 Mutex + finally 释放顺序，
 * upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 本类是跟踪适配层的编排者：只依赖 [StagePlaneSource] / [StageHeadSource]
 * 薄接口与 `core` 类型，不直接引用任何 PICO 类；生产装配见
 * `PicoStageTrackingSources`，Stage runtime（后续接线步骤）持有本类并把
 * [snapshot] 的 [StageAim] 喂给 `CalibrationMachine`。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.core.SystemClock
import io.github.boulea7.tracespace.core.CalibrationRules
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Stage 跟踪会话编排器（上游 `TraceTracking` 的循环 / 生命周期部分）。
 *
 * 线程模型与上游一致：会话循环应在 `Dispatchers.Main.immediate` 的 scope
 * 中启动（Stage runtime 的 scope 负责），房间状态因此被单线程收敛；
 * JVM 测试可在 `runBlocking` 中用假 source 驱动同一套循环。
 *
 * @param tickIntervalMs 头姿 / 求交循环间隔（上游冻结 50 ms）。
 * @param snapshotTimeoutMs 全量锚点快照超时（上游冻结 3500 ms）。
 * @param eventSink 平面失效事件的同步回调（runtime 桥接用）；
 *  同一事件也进入 [events] SharedFlow。
 */
class StageTrackingRunner(
    private val planes: StagePlaneSource,
    private val head: StageHeadSource,
    private val clock: Clock = SystemClock,
    private val tickIntervalMs: Long = TICK_INTERVAL_MS,
    private val snapshotTimeoutMs: Long = SNAPSHOT_TIMEOUT_MS,
    private val eventSink: ((StageTrackingEvent) -> Unit)? = null,
) {

    private val room = StagePlaneRoom()
    private val snapshotGate = StageSnapshotGate()
    private val latestHead = AtomicReference<StageHeadSample?>(null)

    private val _events = MutableSharedFlow<StageTrackingEvent>(extraBufferCapacity = EVENT_BUFFER)
    /** 平面失效事件流（[StageTrackingEvent]）；无订阅者时 tryEmit 不挂起。 */
    val events: SharedFlow<StageTrackingEvent> = _events.asSharedFlow()

    /**
     * 标定上下文（machine 的 anchorId + 已取 marks）。Stage runtime 在每次
     * 平面更新前更新；为 `null` 时只做表面维护与待取命中裁决。
     */
    @Volatile
    var calibrationContext: StageCalibrationContext? = null

    /** 最新跟踪快照（aim / 阶段 / 计数 / 最近头姿时间）。 */
    @Volatile
    var snapshot: StageTrackingSnapshot = StageTrackingSnapshot(StageTrackingPhase.STARTING)
        private set

    /**
     * 按 anchor id 取当前房间表面（basis 基线 + 展开三角形），供 Stage
     * runtime 的 profile 恢复裁决使用；锚点尚未经订阅 / 快照进入房间时 null。
     */
    fun surfaceFor(anchorId: String): StageSurface? = room.surface(anchorId)

    /**
     * 平面 / 头姿 provider 是否均处于运行态，作为
     * [io.github.boulea7.tracespace.core.RecoveryMonitor] 的 `providerRunning`
     * 输入：会话 finally 释放（stop）或 provider 自身离开 RUNNING/STARTED 时
     * 头姿中断状态机按 POSE_LOST 裁决。
     */
    val providersRunning: Boolean
        get() = planes.state == StagePlaneState.RUNNING && head.state == StageHeadState.STARTED

    private var sessionJob: Job? = null
    private var snapshotJob: Job? = null
    private var planeSubscription: StageSubscription? = null
    private var active = false
    private var wasRunning = false
    private var startedPlanes = false
    private var startedHead = false
    private var listeningHead = false

    /** 在 [scope] 中启动跟踪会话；返回会话 Job（取消即按上游顺序释放）。 */
    fun start(scope: CoroutineScope): Job {
        val job = scope.launch { runSession() }
        sessionJob = job
        return job
    }

    /** 生命周期释放：取消会话循环；collect 的 finally 完成退订 / stop。 */
    fun close() {
        sessionJob?.cancel()
    }

    /**
     * 会话入口：进程级 [planeProviderLock] 串行化（PICO 平面 provider 进程级，
     * 必须等上一个 Stage 完全 stop 后再启动下一个），异常三分类对齐
     * `TraceStageGateway.open` 与上游 `run()`。
     */
    suspend fun runSession() {
        planeProviderLock.withLock {
            publish(StageTrackingPhase.STARTING, aim = null, lastPoseAtMs = null)
            var terminalPhase: StageTrackingPhase? = null
            try {
                collectRoom()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                terminalPhase = StageTrackingPhase.FAILED_PERMISSION
                publish(StageTrackingPhase.FAILED_PERMISSION, aim = null)
            } catch (_: LinkageError) {
                terminalPhase = StageTrackingPhase.FAILED_UNSUPPORTED
                publish(StageTrackingPhase.FAILED_UNSUPPORTED, aim = null)
            } catch (_: RuntimeException) {
                terminalPhase = StageTrackingPhase.FAILED_UNAVAILABLE
                publish(StageTrackingPhase.FAILED_UNAVAILABLE, aim = null)
            } finally {
                room.clear()
                snapshotGate.cancel()
                publish(terminalPhase ?: StageTrackingPhase.STOPPED, aim = null)
            }
        }
    }

    /**
     * 订阅 + 启动 + 50 ms 循环 + finally 释放，结构逐段对齐上游 `collectRoom`。
     */
    private suspend fun collectRoom() = coroutineScope {
        val headCallback: (StageHeadPose) -> Unit = { pose ->
            latestHead.set(StageHeadSample(pose, clock.nowMillis()))
        }

        // 与上游一致：订阅建立前即置 active，早到的订阅更新不会被守卫丢弃。
        active = true
        try {
            planeSubscription = planes.subscribe { update ->
                launch {
                    if (!active || planes.state != StagePlaneState.RUNNING) return@launch
                    onPlaneUpdate(update)
                }
            }
            startedPlanes = true
            planes.start()

            listeningHead = true
            head.addListener(headCallback)
            startedHead = true
            head.start()

            while (isActive) {
                val nowMs = clock.nowMillis()
                val running = planes.state == StagePlaneState.RUNNING
                handlePlaneTransition(running, this)
                evaluateTick(nowMs)
                delay(tickIntervalMs)
            }
        } finally {
            active = false
            snapshotGate.cancel()
            snapshotJob?.cancel()
            planeSubscription?.let { runCatching { it.cancel() } }
            if (listeningHead) runCatching { head.removeListener(headCallback) }
            if (startedHead) runCatching { head.stop() }
            if (startedPlanes) runCatching { planes.stop() }
        }
    }

    /**
     * 处理一条平面更新（订阅协程与测试直接调用共用）。先记入快照竞争集合，
     * 再走房间裁决并分发事件。
     */
    fun onPlaneUpdate(update: StagePlaneUpdate) {
        snapshotGate.noteChanged(update.anchorId)
        val events = room.applyUpdate(update, calibrationContext, snapshot.aim)
        dispatchEvents(events)
    }

    /** 注入 / 接收一个头姿样本；生产路径由 head 监听器以注入时钟盖章。 */
    fun onHeadPose(pose: StageHeadPose, observedAtMs: Long = clock.nowMillis()) {
        latestHead.set(StageHeadSample(pose, observedAtMs))
    }

    /**
     * 平面 RUNNING 边沿处理（上游 while 内的状态切换段）：
     * false→true 清旧头姿并启动 3.5 s 快照；true→false 作废快照、清房间。
     */
    private fun handlePlaneTransition(running: Boolean, scope: CoroutineScope) {
        if (running && !wasRunning) {
            latestHead.set(null)
            launchSnapshot(scope)
        } else if (!running && wasRunning) {
            snapshotGate.cancel()
            snapshotJob?.cancel()
            latestHead.set(null)
            room.clear()
        }
        wasRunning = running
    }

    /**
     * 单次 50 ms 迭代的瞄准评估（上游 `updateTarget` 的纯决策部分）。
     * 公开以便 JVM 假源测试；生产循环每 tick 调用。
     *
     * 头姿支持态为无权限 / 不支持时抛出对应异常，由 [runSession] 分类。
     */
    fun evaluateTick(nowMs: Long = clock.nowMillis()): StageTrackingSnapshot {
        val latest = latestHead.get()
        val planesReady = planes.state == StagePlaneState.RUNNING
        if (!planesReady) {
            return publish(
                StageTrackingPhase.WAIT_PLANES,
                aim = null,
                lastPoseAtMs = latest?.observedAtMs,
            )
        }

        val headReady = head.state == StageHeadState.STARTED
        if (!headReady) {
            when (head.supportState) {
                StageHeadSupport.WITHOUT_PERMISSION ->
                    throw SecurityException("Spatial data permission is not granted")
                StageHeadSupport.DEVICE_NOT_SUPPORTED ->
                    throw UnsupportedOperationException("HMD tracking is not supported on this device")
                StageHeadSupport.SUPPORTED,
                StageHeadSupport.OTHER -> Unit
            }
            return publish(
                StageTrackingPhase.WAIT_HEAD,
                aim = null,
                lastPoseAtMs = latest?.observedAtMs,
            )
        }

        if (latest == null || !CalibrationRules.isFreshPose(latest.observedAtMs, nowMs)) {
            return publish(
                StageTrackingPhase.WAIT_HEAD,
                aim = null,
                lastPoseAtMs = latest?.observedAtMs,
            )
        }

        val pose = latest.pose
        if (!pose.origin.isFinite() ||
            !pose.forward.isFinite() ||
            pose.forward.dot(pose.forward) < FORWARD_MIN_SQUARED_LENGTH
        ) {
            return publish(
                StageTrackingPhase.WAIT_HEAD,
                aim = null,
                lastPoseAtMs = latest.observedAtMs,
            )
        }

        val hit = StageRaycast.nearestHit(pose.origin, pose.forward, room.surfaceList())
        // 命中与头姿基在下一次无效姿态时一起消失（上游 TrackedHit 语义）。
        val aim = if (hit != null && pose.right.isFinite() && pose.up.isFinite()) {
            StageAim(
                point = hit.point,
                anchorId = hit.anchorId,
                distanceM = hit.distanceM,
                pose = pose,
                observedPoseAtMs = latest.observedAtMs,
            )
        } else {
            null
        }
        return publish(
            StageTrackingPhase.TRACKING,
            aim = aim,
            lastPoseAtMs = latest.observedAtMs,
        )
    }

    /**
     * 启动 3.5 s 全量快照（上游 `loadSnapshot`）。快照期间实时更新已处理的
     * id 在竞争集合中获胜；超时 / RuntimeException 被吞（实时订阅仍可建立
     * surface）；SecurityException 向上抛给会话分类。
     */
    private fun launchSnapshot(scope: CoroutineScope) {
        val token = snapshotGate.begin()
        snapshotJob?.cancel()
        snapshotJob = scope.launch {
            try {
                val anchors = withTimeoutOrNull(snapshotTimeoutMs) { planes.loadAllAnchors() }
                if (active && isActive &&
                    snapshotGate.isCurrent(token) &&
                    planes.state == StagePlaneState.RUNNING
                ) {
                    val events = room.mergeSnapshot(
                        anchors = anchors ?: emptyList(),
                        changedIds = token,
                        planeRunning = true,
                        calibration = calibrationContext,
                        pendingAim = snapshot.aim,
                    )
                    dispatchEvents(events)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                throw SecurityException("Plane anchor snapshot denied")
            } catch (_: RuntimeException) {
                // 初始枚举不可用不致命：实时订阅仍提供新表面。
            } finally {
                snapshotGate.finish(token)
            }
        }
    }

    private fun dispatchEvents(events: List<StageTrackingEvent>) {
        for (event in events) {
            eventSink?.invoke(event)
            _events.tryEmit(event)
            val anchorId = when (event) {
                is StageTrackingEvent.AnchorRemoved -> event.anchorId
                is StageTrackingEvent.AnchorMoved -> event.anchorId
                is StageTrackingEvent.MarksNotCovered -> event.anchorId
                is StageTrackingEvent.PendingAimLost -> event.anchorId
            }
            // 上游 invalidate：被影响 anchor 上的当前命中立即消失。
            if (snapshot.aim?.anchorId == anchorId) {
                publish(snapshot.phase, aim = null)
            }
        }
    }

    private fun publish(
        phase: StageTrackingPhase,
        aim: StageAim? = snapshot.aim,
        lastPoseAtMs: Long? = snapshot.lastPoseAtMs,
    ): StageTrackingSnapshot {
        val next = StageTrackingSnapshot(
            phase = phase,
            aim = aim,
            planeCount = room.planeCount,
            triangleCount = room.allTriangles.size,
            lastPoseAtMs = lastPoseAtMs,
        )
        snapshot = next
        return next
    }

    companion object {
        /** 上游冻结循环节律。 */
        const val TICK_INTERVAL_MS: Long = 50L

        /** 上游冻结快照超时。 */
        const val SNAPSHOT_TIMEOUT_MS: Long = 3_500L

        private const val EVENT_BUFFER = 128

        /**
         * PICO 平面 provider 进程级单例锁（上游文件级 `planeProviderLock`）：
         * 让上一个 Stage 完成 stop 后再启动下一个 Stage。
         */
        private val planeProviderLock = Mutex()

        /** 上游 `updateTarget` 的前向退化阈值：`forward.dot(forward) < 0.0001f`。 */
        private const val FORWARD_MIN_SQUARED_LENGTH = 0.0001f
    }
}
