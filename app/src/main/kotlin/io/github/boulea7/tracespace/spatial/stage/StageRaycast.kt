/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/measure/Geometry.kt
 * （`nearestSurfaceHit` 有界最近命中语义）与
 * third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`nearestSurfaceHit(origin, forward, faces, 8f)` 头部射线），
 * upstream commit 564f960, Copyright (c) 2026 Boulea7, MIT License。
 *
 * 求交改用 A 核心 `core/Geometry.kt` 同构的 Möller–Trumbore 三角形求交
 * （参考集成把 PICO 平面索引网格展开为大量三角形，头部射线遍历全部三角形
 * 取 8 m 内最近命中）；纯 Kotlin，JVM 可测。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationConstants
import io.github.boulea7.tracespace.core.Triangle
import io.github.boulea7.tracespace.core.Vec3
import kotlin.math.abs

/** 头部射线最近命中：世界点、所属 anchor id 与沿单位方向的距离（米）。 */
data class StageRayHit(
    val anchorId: String,
    val point: Vec3,
    val distanceM: Float,
)

/**
 * 8 m 有界头部射线求交（SPEC §5.4 / `CalibrationConstants.RAY_LIMIT_M`）。
 *
 * 语义对齐上游 `nearestSurfaceHit`：
 * - 原点 / 方向非有限、上限非正或 NaN、方向零向量 → `null`；
 * - 方向先归一化，`t` 即距离；只接受 `0 < t <= maxDistanceM`；
 * - 遍历全部表面的全部三角形，取最近命中；同距保留先遍历到的 anchor。
 */
object StageRaycast {

    fun nearestHit(
        origin: Vec3,
        direction: Vec3,
        surfaces: Collection<StageSurface>,
        maxDistanceM: Float = CalibrationConstants.RAY_LIMIT_M,
    ): StageRayHit? {
        if (!origin.isFinite() || !direction.isFinite()) return null
        if (maxDistanceM.isNaN() || maxDistanceM <= 0f) return null
        val rawLength = direction.length()
        if (!rawLength.isFinite() || rawLength <= 1e-12f) return null
        val unitDirection = direction * (1f / rawLength)

        var nearestT = Float.MAX_VALUE
        var nearestAnchorId: String? = null
        for (surface in surfaces) {
            if (surface.id.isBlank()) continue
            for (triangle in surface.triangles) {
                val t = intersectTriangle(origin, unitDirection, triangle) ?: continue
                if (t <= 0f || t > maxDistanceM) continue
                if (t < nearestT) {
                    nearestT = t
                    nearestAnchorId = surface.id
                }
            }
        }
        val anchorId = nearestAnchorId ?: return null
        return StageRayHit(
            anchorId = anchorId,
            point = origin + unitDirection * nearestT,
            distanceM = nearestT,
        )
    }

    /**
     * Möller–Trumbore 求交（与 `CalibrationRules` 内私有实现同构），
     * 返回沿单位方向的参数 `t`；平行 / 交点在三角形外返回 `null`。
     * 距离边界由调用方统一过滤。
     */
    private fun intersectTriangle(
        origin: Vec3,
        direction: Vec3,
        triangle: Triangle,
    ): Float? {
        val edge1 = triangle.b - triangle.a
        val edge2 = triangle.c - triangle.a
        val pvec = direction.cross(edge2)
        val determinant = edge1.dot(pvec)
        if (abs(determinant) < 1e-9f) return null // 射线与三角形平面平行
        val invDet = 1f / determinant

        val tvec = origin - triangle.a
        val u = tvec.dot(pvec) * invDet
        if (u < 0f || u > 1f) return null

        val qvec = tvec.cross(edge1)
        val v = direction.dot(qvec) * invDet
        if (v < 0f || u + v > 1f) return null

        return edge2.dot(qvec) * invDet
    }
}
