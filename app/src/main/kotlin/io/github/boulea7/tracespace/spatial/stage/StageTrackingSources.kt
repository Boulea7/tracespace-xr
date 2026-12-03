/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`PlaneTrackingManager` 订阅 / start / stop / loadAllAnchors 与
 * `HMDTrackingProvider` 监听 / 状态 / 支持态的调用面，upstream commit 564f960,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 跟踪循环只依赖本文件的薄接口与 `StageTrackingModel` 的 core 类型；
 * PICO SDK 类型集中在 `PicoStageTrackingSources`，JVM 测试用假实现替换。
 */
package io.github.boulea7.tracespace.spatial.stage

/** 可取消订阅句柄（对应 PICO `com.pico.spatial.core.lifecycle.Cancellable`）。 */
fun interface StageSubscription {
    fun cancel()
}

/**
 * 平面跟踪源（PICO `PlaneTrackingManager` 的薄抽象）。
 *
 * 实现方负责把 SDK 异常原样抛出（`SecurityException` / `RuntimeException` /
 * `LinkageError`），由 `StageTrackingRunner` 分类为降级阶段。
 */
interface StagePlaneSource {
    /** 当前 provider 状态；仅 `RUNNING` 驱动快照与取点。 */
    val state: StagePlaneState

    /** 订阅锚点更新；返回的 [StageSubscription] 用于 finally 退订。 */
    fun subscribe(onUpdate: (StagePlaneUpdate) -> Unit): StageSubscription

    fun start()

    fun stop()

    /** 一次性全量锚点枚举（生产侧由调用方套 3.5 s 超时）。 */
    suspend fun loadAllAnchors(): List<StageAnchorData>
}

/**
 * HMD 头姿源（PICO `HMDTrackingProvider` 的薄抽象）。
 *
 * 监听器只投递转换后的 [StageHeadPose]；接收时间戳由 runner 用注入时钟
 * 加盖，保证新鲜度判定可在 JVM 测试中确定性验证。
 */
interface StageHeadSource {
    val state: StageHeadState

    val supportState: StageHeadSupport

    fun addListener(onPose: (StageHeadPose) -> Unit)

    fun removeListener(onPose: (StageHeadPose) -> Unit)

    fun start()

    fun stop()
}
