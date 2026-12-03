/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceScene.kt
 * （`fittedPixelMeters` 与 `paperTransform` / `reticleTransform` 的米制布局
 * 语义，upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 本文件只保留 PICO 无关的纯数学 /  placement 值对象：旋转保比例的拟合
 * 米/像素、纸面面板 1 mm 法线抬升与 frame/0.5 m 缩放、准星 8 mm 目标在
 * 0.12 m 背板上的统一收缩比。PICO `Transform` / `Quat` 映射在
 * `spatial/stage/StageScene.kt`，因此本层可在 JVM 单测中逐值锁定
 * （用例移植自上游 `TraceSceneGeometryTest` / `TraceReticleTest`）。
 */
package io.github.boulea7.tracespace.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Stage 米制实体布局的冻结常量与纯函数（SPEC §5.4 / §7.3）。
 * 数值与 MIT 参考内核 `TraceScene.kt` / `TraceReticle.kt` 一一对应，
 * 产品层不改数学，只把三 Float 扩展为 A 的 [Adjustments] 与 [PaperFrame]。
 */
object StageLayout {

    /** 纸面 AttachmentPanel 的基准边长（上游 `PanelSideMeters = 0.5f`）。 */
    const val PAPER_PANEL_SIDE_METERS: Float = CalibrationConstants.PANEL_SIDE_METERS

    /** 3D 准星目标边长（上游 `ReticleSideMeters = 0.008f`，即 8 mm）。 */
    const val RETICLE_SIDE_METERS: Float = 0.008f

    /** 准星 AttachmentPanel 背板边长（上游 `ReticlePanelMeters = 0.12f`，即 120 mm）。 */
    const val RETICLE_PANEL_METERS: Float = 0.12f

    /** 准星背板相对目标的统一收缩比：8 mm / 120 mm（上游 `ratio`）。 */
    const val RETICLE_BACKING_SCALE: Float = RETICLE_SIDE_METERS / RETICLE_PANEL_METERS

    /**
     * 旋转保比例的拟合：把宽 [widthPx] × 高 [heightPx] 的位图在旋转
     * [rotationDeg] 后放进 [paperWidthM] × [paperHeightM] 的标定矩形，
     * 返回位图每个像素对应的米数（取两个方向约束的较小值）。
     *
     * 逐行移植上游 `fittedPixelMeters`：`c = |cos θ|`、`s = |sin θ|`，
     * `min(pw / (c·w + s·h), ph / (s·w + c·h))`。任意旋转角度都保持
     * 图片自身宽高比且不超出标定矩形。
     */
    fun fittedPixelMeters(
        widthPx: Int,
        heightPx: Int,
        paperWidthM: Float,
        paperHeightM: Float,
        rotationDeg: Int,
    ): Float {
        val radians = Math.toRadians((rotationDeg % 360).toDouble())
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        return min(
            paperWidthM / (c * widthPx + s * heightPx),
            paperHeightM / (s * widthPx + c * heightPx),
        )
    }

    /**
     * 纸面实体在 Stage 世界坐标中的 placement（上游 `paperTransform`）：
     * 透明 AttachmentPanel 零厚度，沿 frame 法线抬 [CalibrationConstants.OVERLAY_LIFT_M]
     * （1 mm）防 z-fight；实体缩放把 0.5 m 基准面板拉到 frame 的宽 / 高。
     */
    fun paperPlacement(frame: PaperFrame): PaperPlacement {
        val n = frame.normal
        val lifted = frame.center + n * CalibrationConstants.OVERLAY_LIFT_M
        return PaperPlacement(
            position = lifted,
            right = frame.right,
            up = frame.up,
            normal = n,
            scaleX = frame.widthM / PAPER_PANEL_SIDE_METERS,
            scaleY = frame.heightM / PAPER_PANEL_SIDE_METERS,
        )
    }

    /**
     * 准星实体 placement（上游 `reticleTransform`）：位于命中点，朝向用
     * 头部右 / 上基与「指向头显」的法线（`normal = -headForward`，由
     * StageScene 从 [StageAim] 的 pose 计算后传入 core 类型）；
     * 三轴统一缩放 [RETICLE_BACKING_SCALE]，把 0.12 m 背板收缩到 8 mm 目标。
     */
    fun reticlePlacement(
        point: Vec3,
        right: Vec3,
        up: Vec3,
        normalTowardHead: Vec3,
    ): ReticlePlacement = ReticlePlacement(
        position = point,
        right = right,
        up = up,
        normal = normalTowardHead,
        scale = RETICLE_BACKING_SCALE,
    )
}

/** 纸面 ECS 变换的 PICO 无关值对象（StageScene 映射为 `com.pico...Transform`）。 */
data class PaperPlacement(
    val position: Vec3,
    val right: Vec3,
    val up: Vec3,
    val normal: Vec3,
    val scaleX: Float,
    val scaleY: Float,
)

/** 准星 ECS 变换的 PICO 无关值对象。 */
data class ReticlePlacement(
    val position: Vec3,
    val right: Vec3,
    val up: Vec3,
    val normal: Vec3,
    val scale: Float,
)
