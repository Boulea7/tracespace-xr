/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceTracking.kt
 * （`PlaneAnchor` 索引三角形展开段，upstream commit 564f960,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 纯 Kotlin 索引网格展开：不依赖 PICO / Android 类型，JVM 可测。
 */
package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Triangle
import io.github.boulea7.tracespace.core.Vec3

/**
 * 把 PICO 平面索引网格展开为 [Triangle] 列表，逐段保留上游 `TraceTracking.put`
 * 的语义：
 *
 * - 索引每 3 个一组（`0 until indices.size - 2 step 3`）；
 * - 顶点下标越界或该顶点世界变换失败（`null`）时跳过整个三角形；
 * - 叉积平方 `> 1e-12f`（即面法线长度 > 1e-6）才保留，丢弃退化三角形；
 * - 不做顶点去重 / 焊接：PICO 索引本身已给出三角形拓扑。
 */
object StageAnchorMesh {

    fun expandTriangles(
        @Suppress("UNUSED_PARAMETER") anchorId: String,
        vertices: List<Vec3?>,
        indices: List<Int>,
    ): List<Triangle> = buildList {
        for (i in 0 until indices.size - 2 step 3) {
            val a = vertices.getOrNull(indices[i]) ?: continue
            val b = vertices.getOrNull(indices[i + 1]) ?: continue
            val c = vertices.getOrNull(indices[i + 2]) ?: continue
            val cross = (b - a).cross(c - a)
            if (cross.dot(cross) > 1e-12f) {
                add(Triangle(a, b, c))
            }
        }
    }
}
