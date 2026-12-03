package dev.spacepro.tracing

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.min

internal const val ReticleSideMeters = 0.008f
internal const val ReticlePanelMeters = 0.12f
private const val ReticleSideMm = ReticleSideMeters * 1000f
private const val DarkInk = 0xff202320.toInt()
private const val LightInk = 0xffffffff.toInt()

internal class TraceReticlePainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Draws only the rectangular ticks. Existing pixels in the center and outside the ticks stay intact. */
    fun draw(canvas: Canvas, widthPx: Float, heightPx: Float) {
        forEachTraceReticleRect(widthPx, heightPx) { left, top, right, bottom, color ->
            paint.color = color
            canvas.drawRect(left, top, right, bottom, paint)
        }
    }
}

/** Pixel rectangles shared by the device drawing and the off-screen contrast and gap checks. */
internal fun forEachTraceReticleRect(
    widthPx: Float,
    heightPx: Float,
    draw: (left: Float, top: Float, right: Float, bottom: Float, color: Int) -> Unit,
) {
    if (!widthPx.isFinite() || !heightPx.isFinite() || widthPx <= 0f || heightPx <= 0f) return
    val pxPerMm = min(widthPx, heightPx) / ReticleSideMm
    val x = widthPx * 0.5f
    val y = heightPx * 0.5f
    fun ticks(innerMm: Float, outerMm: Float, widthMm: Float, color: Int) {
        val inner = innerMm * pxPerMm
        val outer = outerMm * pxPerMm
        val half = widthMm * pxPerMm * 0.5f
        draw(x + inner, y - half, x + outer, y + half, color)
        draw(x - outer, y - half, x - inner, y + half, color)
        draw(x - half, y + inner, x + half, y + outer, color)
        draw(x - half, y - outer, x + half, y - inner, color)
    }
    ticks(innerMm = 1.80f, outerMm = 3.95f, widthMm = 0.80f, color = DarkInk)
    ticks(innerMm = 2.04f, outerMm = 3.71f, widthMm = 0.34f, color = LightInk)
}
