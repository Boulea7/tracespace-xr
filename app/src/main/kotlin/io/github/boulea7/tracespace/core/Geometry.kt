package io.github.boulea7.tracespace.core

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * 标定几何与严格失效规则（SPEC §7.3「kernel 冻结值，测试锁定，产品层不改数学」）。
 *
 * 数学与阈值对齐 MIT 许可的参考内核
 * `pico-space-pro-kit/examples/tracing-table`（`TraceGeometry.kt`，
 * 上游快照 commit `564f960`，Copyright (c) 2026 Boulea7）与
 * `examples/spatial-measure`；本文件为 TraceSpace 产品核心的独立纯 Kotlin
 * 实现，不依赖 PICO 类型，JVM 可测。vendored 原包 `dev.spacepro.tracing.kernel`
 * 由后续 vendoring 步骤按 SPEC §9 原样冻结并保留版权声明。
 */

/** 米制三维向量（世界坐标或锚点局部坐标）。 */
data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(b: Vec3): Vec3 = Vec3(x + b.x, y + b.y, z + b.z)
    operator fun minus(b: Vec3): Vec3 = Vec3(x - b.x, y - b.y, z - b.z)
    operator fun times(scale: Float): Vec3 = Vec3(x * scale, y * scale, z * scale)

    fun dot(b: Vec3): Float = x * b.x + y * b.y + z * b.z

    fun cross(b: Vec3): Vec3 = Vec3(
        x = y * b.z - z * b.y,
        y = z * b.x - x * b.z,
        z = x * b.y - y * b.x,
    )

    fun length(): Float = sqrt(dot(this))

    fun distanceTo(b: Vec3): Float = (this - b).length()

    fun normalized(): Vec3 {
        val len = length()
        return if (len.isFinite() && len > 1e-12f) this * (1f / len) else ZERO
    }

    fun isFinite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val X = Vec3(1f, 0f, 0f)
        val Y = Vec3(0f, 1f, 0f)
        val Z = Vec3(0f, 0f, 1f)
    }
}

/** 平面三角形（已识别平面索引网格的最小单元）。 */
data class Triangle(val a: Vec3, val b: Vec3, val c: Vec3)

/**
 * 三点标定得到的纸面坐标系（SPEC §7.3）。
 *
 * - `widthM` = |m1 − m0|（顶边，左上→右上）
 * - `right` = 顶边单位向量
 * - `down` 为第三点在垂直于 right 方向上的分量；`heightM` = |down|
 * - `up` = −down/height；`normal` = right × up
 * - `center` = m0 + right·width/2 − up·height/2
 */
data class PaperFrame(
    val center: Vec3,
    val right: Vec3,
    val up: Vec3,
    val normal: Vec3,
    val widthM: Float,
    val heightM: Float,
) {
    companion object {
        /**
         * 纯函数构造 frame。三点重合 / 退化（边长或高度为 0、非有限）返回 null；
         * 物理范围与直角校验由 [CalibrationRules] / [CalibrationMachine] 负责。
         */
        fun fromMarks(m0: Vec3, m1: Vec3, m2: Vec3): PaperFrame? {
            if (!m0.isFinite() || !m1.isFinite() || !m2.isFinite()) return null
            val width = m0.distanceTo(m1)
            if (!width.isFinite() || width <= 1e-9f) return null
            val right = (m1 - m0) * (1f / width)
            val toThird = m2 - m0
            val skew = toThird.dot(right)
            val down = toThird - right * skew
            val height = down.length()
            if (!height.isFinite() || height <= 1e-9f) return null
            val up = down * (-1f / height)
            val normal = right.cross(up)
            val center = m0 + right * (width / 2f) - up * (height / 2f)
            return PaperFrame(
                center = center,
                right = right,
                up = up,
                normal = normal,
                widthM = width,
                heightM = height,
            )
        }
    }
}

/** 标定数学 / 时序冻结常量（SPEC §7.3，测试锁定，产品层不改）。 */
object CalibrationConstants {
    /** 取点边限：2 cm – 3 m。 */
    const val MIN_EDGE_M: Float = 0.02f
    const val MAX_EDGE_M: Float = 3f

    /** 取点头姿新鲜度上限。 */
    const val MAX_POSE_AGE_MS: Long = 300L

    /** 锚点 basis 漂移容差：任一轴位移 > 1 mm 即判定纸被移动。 */
    const val DRIFT_TOLERANCE_M: Float = 0.001f

    /** 顶边偏斜比例上限：|skew| > span × 0.42 判非直角。 */
    const val SKEW_RATIO_LIMIT: Float = 0.42f

    /** 准星头部射线有界上限 8 m。 */
    const val RAY_LIMIT_M: Float = 8f

    /** 覆盖校验：法向偏移 5 mm、容差 1 mm、射线上限 10 mm。 */
    const val COVERAGE_OFFSET_M: Float = 0.005f
    const val COVERAGE_TOLERANCE_M: Float = 0.001f
    const val COVERAGE_RAY_LIMIT_M: Float = 0.010f

    /** 叠加面板沿法线抬升 1 mm 防 z-fight。 */
    const val OVERLAY_LIFT_M: Float = 0.001f

    /** 基准 AttachmentPanel 边长 0.5 m。 */
    const val PANEL_SIDE_METERS: Float = 0.5f

    /** 标定后头部中断宽限：≤10 s 进入 RECOVERING 不丢 frame；超过判 POSE_LOST。 */
    const val RECOVERY_GRACE_MS: Long = 10_000L

    /** 裸手倒计时取点时长。 */
    const val MARK_COUNTDOWN_MS: Long = 3_000L

    /** 重新标定二次确认窗口。 */
    const val RECALIBRATE_CONFIRM_MS: Long = 3_000L

    /** 线稿强度滑块防抖。 */
    const val LINE_ART_DEBOUNCE_MS: Long = 120L

    /** 导入解码长边上限。 */
    const val DECODE_LONG_EDGE_PX: Int = 2048

    /** 线稿增强处理长边上限。 */
    const val LINE_ART_LONG_EDGE_PX: Int = 1600

    /** 持久化 schema 版本（预留迁移链）。 */
    const val SCHEMA_VERSION: Int = 1
}

/** 标定规则引擎：全部为无副作用纯函数，边界值与参考内核测试对齐。 */
object CalibrationRules {

    /** 头姿样本是否新鲜：样本时间存在、非未来、年龄 ≤ 300 ms。 */
    fun isFreshPose(observedAtMs: Long?, nowMs: Long): Boolean =
        observedAtMs != null &&
            observedAtMs >= 0L &&
            nowMs >= observedAtMs &&
            nowMs - observedAtMs <= CalibrationConstants.MAX_POSE_AGE_MS

    /** 边长 / 跨度是否在 [2 cm, 3 m] 闭区间。 */
    fun edgeSpanValid(spanM: Float): Boolean =
        spanM.isFinite() && spanM in CalibrationConstants.MIN_EDGE_M..CalibrationConstants.MAX_EDGE_M

    /** 顶边偏斜是否在直角容差内。[spanM] 为第一点到第三点的跨度（与内核一致）。 */
    fun skewWithinLimit(skewM: Float, spanM: Float): Boolean =
        abs(skewM) <= spanM * CalibrationConstants.SKEW_RATIO_LIMIT

    /**
     * 锚点 basis 基线比较（SPEC §5.6）：基线与当前各轴向量逐一比较，
     * 任一轴位移超出 1 mm 闭区间（或轴数变化）即判定表面移动。
     * 0.9 mm 不动、1.1 mm 移动由测试锁定。
     */
    fun surfaceMoved(baselineBasis: List<Vec3>, currentBasis: List<Vec3>): Boolean {
        if (baselineBasis.size != currentBasis.size) return true
        return baselineBasis.indices.any { i ->
            val displacement = baselineBasis[i].distanceTo(currentBasis[i])
            displacement !in 0f..CalibrationConstants.DRIFT_TOLERANCE_M
        }
    }

    /**
     * 三点覆盖校验（SPEC §5.6）：法向取**第一个三角形**的面法线（与冻结内核
     * `TraceGeometry.coversPoint` 只用第一个 Patch 求法线一致），从待覆盖点沿
     * 法向 +5 mm 发射、沿 −normal 且射线上限 10 mm；但求交遍历**全部**三角形
     * （参考集成把 PICO 平面索引网格展开成几十上百个 Triangle，恢复点可能落在
     * 任意一个三角形内），取 10 mm 内最近命中；最近交点与原点距离 ≤ 1 mm
     * 且交点落在该三角形内才算覆盖。纯 Kotlin Möller–Trumbore。
     */
    fun coversPoint(point: Vec3, triangles: List<Triangle>): Boolean {
        val first = triangles.firstOrNull() ?: return false
        val faceNormal = (first.b - first.a).cross(first.c - first.a)
        val magnitude = faceNormal.length()
        if (!magnitude.isFinite() || magnitude <= 1e-6f) return false
        val normal = faceNormal * (1f / magnitude)

        val rayOrigin = point + normal * CalibrationConstants.COVERAGE_OFFSET_M
        val rayDirection = normal * -1f

        var nearest: RayHit? = null
        for (triangle in triangles) {
            val hit = rayIntersectsTriangle(
                rayOrigin, rayDirection, triangle, CalibrationConstants.COVERAGE_RAY_LIMIT_M,
            ) ?: continue
            if (nearest == null || hit.t < nearest.t) nearest = hit
        }
        val hit = nearest ?: return false
        return hit.point.distanceTo(point) <= CalibrationConstants.COVERAGE_TOLERANCE_M
    }

    /** 射线命中点与沿射线的参数 t（方向为单位向量时 t 即原点到命中的距离）。 */
    private data class RayHit(val point: Vec3, val t: Float)

    /** 射线与三角形求交；返回命中（要求 0 ≤ t ≤ [maxDistanceM]），否则 null。 */
    private fun rayIntersectsTriangle(
        origin: Vec3,
        direction: Vec3,
        triangle: Triangle,
        maxDistanceM: Float,
    ): RayHit? {
        val edge1 = triangle.b - triangle.a
        val edge2 = triangle.c - triangle.a
        val pvec = direction.cross(edge2)
        val determinant = edge1.dot(pvec)
        if (abs(determinant) < 1e-9f) return null // 射线与平面平行
        val invDet = 1f / determinant

        val tvec = origin - triangle.a
        val u = tvec.dot(pvec) * invDet
        if (u < 0f || u > 1f) return null

        val qvec = tvec.cross(edge1)
        val v = direction.dot(qvec) * invDet
        if (v < 0f || u + v > 1f) return null

        val t = edge2.dot(qvec) * invDet
        if (t < 0f || t > maxDistanceM) return null
        return RayHit(origin + direction * t, t)
    }
}
