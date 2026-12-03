/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceReticle.kt
 * （`TraceReticlePainter` 与 `forEachTraceReticleRect` 的四段矩形刻线几何、
 * 8 mm 目标 / 0.12 m 背板比例与暗线 + 亮衬双色，upstream commit
 * 564f960658dfb8496219bfaf56e196412d5e2b40, Copyright (c) 2026 Boulea7,
 * MIT License）。
 *
 * 纯函数 [forEachTraceReticleRect] 不依赖 Android Canvas，JVM 单测移植
 * 上游 `TraceReticleTest` 的像素边界用例；[StageReticlePainter] 只在
 * AttachmentPanel 的 Compose Canvas 中把同一组矩形画到 native Canvas。
 */
package io.github.boulea7.tracespace.spatial.stage

import android.graphics.Canvas
import android.graphics.Paint

/** 准星暗线颜色（上游 `DarkInk = 0xff202320`）。 */
const val STAGE_RETICLE_DARK_INK: Int = 0xFF202320.toInt()

/** 准星亮衬颜色（上游 `LightInk = 0xffffffff`）。 */
const val STAGE_RETICLE_LIGHT_INK: Int = 0xFFFFFFFF.toInt()

/**
 * 把四段直角刻线画到 Android [Canvas]：只画矩形刻线，中心与刻线外像素保持
 * AttachmentPanel 透明背景（上游 `TraceReticlePainter.draw`）。
 */
class StageReticlePainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, widthPx: Float, heightPx: Float) {
        forEachTraceReticleRect(widthPx, heightPx) { left, top, right, bottom, color ->
            paint.color = color
            canvas.drawRect(left, top, right, bottom, paint)
        }
    }
}

/**
 * 枚举准星的 8 个矩形（每段刻线先画暗线底层、再画亮衬芯）。
 *
 * 几何逐行移植上游 `forEachTraceReticleRect`：以背板短边为基准换算
 * `pxPerMm = min(w,h) / 8mm`（[io.github.boulea7.tracespace.core.StageLayout.RETICLE_SIDE_METERS]
 * 的目标尺寸），暗线内 1.80 / 外 3.95 mm、线宽 0.80 mm；亮衬内 2.04 /
 * 外 3.71 mm、线宽 0.34 mm。矩形回调参数为像素坐标与 ARGB 颜色。
 */
fun forEachTraceReticleRect(
    widthPx: Float,
    heightPx: Float,
    draw: (left: Float, top: Float, right: Float, bottom: Float, color: Int) -> Unit,
) {
    if (!widthPx.isFinite() || !heightPx.isFinite() || widthPx <= 0f || heightPx <= 0f) return
    val pxPerMm = minOf(widthPx, heightPx) / RETICLE_SIDE_MM
    val x = widthPx * 0.5f
    val y = heightPx * 0.5f

    fun ticks(innerMm: Float, outerMm: Float, widthMm: Float, color: Int) {
        val inner = innerMm * pxPerMm
        val outer = outerMm * pxPerMm
        val half = widthMm * pxPerMm * 0.5f
        draw(x + inner, y - half, x + outer, y + half, color) // 右
        draw(x - outer, y - half, x - inner, y + half, color) // 左
        draw(x - half, y + inner, x + half, y + outer, color) // 下
        draw(x - half, y - outer, x + half, y - inner, color) // 上
    }

    ticks(innerMm = 1.80f, outerMm = 3.95f, widthMm = 0.80f, color = STAGE_RETICLE_DARK_INK)
    ticks(innerMm = 2.04f, outerMm = 3.71f, widthMm = 0.34f, color = STAGE_RETICLE_LIGHT_INK)
}

/** 准星目标边长的毫米数（与 `StageLayout.RETICLE_SIDE_METERS` 同源冻结值）。 */
private const val RETICLE_SIDE_MM: Float = 8f
