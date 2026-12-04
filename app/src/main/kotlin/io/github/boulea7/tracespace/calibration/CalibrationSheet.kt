package io.github.boulea7.tracespace.calibration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import io.github.boulea7.tracespace.i18n.TraceI18n
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * A4 300 dpi 校准页几何常量（SPEC §5.3 / §7.3）。
 *
 * 100 mm 方框在 300 dpi 下 = `100 / 25.4 * 300 = 1181.1 px` → 1181 px，
 * 由 [CalibrationSheetSpecTest] 锁定；JVM 测试只依赖本纯 Kotlin 规格，
 * 不触碰 Android Canvas。
 */
object CalibrationSheetSpec {
    const val DPI = 300
    const val A4_WIDTH_MM = 210
    const val A4_HEIGHT_MM = 297
    const val PAGE_WIDTH_PX = 2480   // round(210 / 25.4 * 300)
    const val PAGE_HEIGHT_PX = 3508  // round(297 / 25.4 * 300)

    const val BOX_MM = 100
    val BOX_SIZE_PX: Int = (BOX_MM / 25.4f * DPI).roundToInt() // 1181

    const val GRID_CELLS = 10 // 10 mm 网格
    val GRID_CELL_PX: Float = BOX_SIZE_PX / GRID_CELLS.toFloat()

    /** 四角 L 标记臂长 / 线宽（px）。 */
    const val L_ARM_PX = 150
    const val L_STROKE_PX = 26f

    const val MARGIN_X_PX = 300
    const val TITLE_TOP_PX = 150
    const val NOTE_TOP_PX = 300
    const val BOX_TOP_PX = 620
    const val RULER_GAP_PX = 70
    const val BOTTOM_TOP_PX = 2050

    val boxLeftPx: Int = ((PAGE_WIDTH_PX - BOX_SIZE_PX) / 2f).roundToInt()
    val boxTopPx: Int = BOX_TOP_PX
    val boxRightPx: Int = boxLeftPx + BOX_SIZE_PX
    val boxBottomPx: Int = boxTopPx + BOX_SIZE_PX

    /** 刻度位置（0..100 mm，每 10 mm 一条），返回相对方框左边的 px。 */
    fun tickOffsetPx(index: Int): Float = BOX_SIZE_PX * (index / GRID_CELLS.toFloat())

    /** 纯布局描述（测试与渲染器共用）。 */
    data class Layout(
        val pageWidth: Int,
        val pageHeight: Int,
        val boxLeft: Int,
        val boxTop: Int,
        val boxSize: Int,
        val gridCell: Float,
        val lArm: Int,
        val lStroke: Float,
    )

    fun layout(): Layout = Layout(
        pageWidth = PAGE_WIDTH_PX,
        pageHeight = PAGE_HEIGHT_PX,
        boxLeft = boxLeftPx,
        boxTop = boxTopPx,
        boxSize = BOX_SIZE_PX,
        gridCell = GRID_CELL_PX,
        lArm = L_ARM_PX,
        lStroke = L_STROKE_PX,
    )
}

/**
 * 设备端 A4 校准页渲染器：白底 + 双语标题 / 打印说明 + 100 mm 方框、
 * 四角 L 标记、10 mm 网格、0–100 mm 刻度与双语三步说明。
 *
 * 位图绘制完立即 recycle；只在 IO 线程调用（[TraceAppContainer]）。
 * 文案全部取自 [TraceI18n] 双语表，渲染器内不硬编码用户可见中文。
 */
object CalibrationSheetRenderer {

    private val Ink = Color.rgb(0x20, 0x36, 0x32)
    private val Jade = Color.rgb(0x1B, 0x64, 0x58)
    private val Grid = Color.rgb(0xC4, 0xD4, 0xCE)
    private val Muted = Color.rgb(0x5C, 0x6B, 0x66)

    fun render(target: File): Boolean {
        val spec = CalibrationSheetSpec.layout()
        val zh = TraceI18n.ZH_CN
        val en = TraceI18n.EN_US
        var bitmap: Bitmap? = null
        try {
            bitmap = Bitmap.createBitmap(
                spec.pageWidth, spec.pageHeight, Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val titlePaint = textPaint(88f, Ink, bold = true)
            val subtitlePaint = textPaint(46f, Jade, bold = false)
            val bodyPaint = textPaint(42f, Ink, bold = false)
            val smallPaint = textPaint(36f, Muted, bold = false)
            val rulerPaint = textPaint(40f, Ink, bold = true)
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Grid; strokeWidth = 3f
            }
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Ink; strokeWidth = 10f; style = Paint.Style.STROKE
            }
            val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Jade; strokeWidth = spec.lStroke; style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            // 标定三角序号徽标（TL/TR/BL：Jade 圆 + 白边 + 白色 1/2/3；
            // BR：Muted 灰圆 + 白 ✓ +「核对」小字，明确右下仅核对）。
            val badgeJadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Jade; style = Paint.Style.FILL
            }
            val badgeMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Muted; style = Paint.Style.FILL
            }
            val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 6f
            }
            val badgeNumberPaint = textPaint(56f, Color.WHITE, bold = true).apply {
                textAlign = Paint.Align.CENTER
            }
            val badgeCheckPaint = textPaint(44f, Color.WHITE, bold = true).apply {
                textAlign = Paint.Align.CENTER
            }
            val checkLabelPaint = textPaint(36f, Muted, bold = false).apply {
                textAlign = Paint.Align.CENTER
            }

            // ---- 标题区（双语）----
            drawCentered(canvas, "${zh.brand} · ${zh.wordmark}", CalibrationSheetSpec.TITLE_TOP_PX.toFloat(), titlePaint)
            drawCentered(
                canvas,
                "${zh.calSheetTitle}  /  ${en.calSheetTitle}",
                CalibrationSheetSpec.TITLE_TOP_PX + 110f,
                subtitlePaint,
            )
            drawCentered(
                canvas,
                "${zh.sheetPrintNote}  /  ${en.sheetPrintNote}",
                CalibrationSheetSpec.NOTE_TOP_PX.toFloat(),
                smallPaint,
            )

            val left = spec.boxLeft.toFloat()
            val top = spec.boxTop.toFloat()
            val right = left + spec.boxSize
            val bottom = top + spec.boxSize

            // ---- 10 mm 网格（框内）----
            for (i in 1 until CalibrationSheetSpec.GRID_CELLS) {
                val offset = CalibrationSheetSpec.tickOffsetPx(i)
                canvas.drawLine(left + offset, top, left + offset, bottom, gridPaint)
                canvas.drawLine(left, top + offset, right, top + offset, gridPaint)
            }
            // ---- 方框 ----
            canvas.drawRect(RectF(left, top, right, bottom), boxPaint)

            // ---- 四角 L 标记（TL / TR / BL 为标定三角；BR 一并画出供核对）----
            val arm = spec.lArm.toFloat()
            // 左上：沿顶向右、沿左向下
            canvas.drawLine(left, top, left + arm, top, lPaint)
            canvas.drawLine(left, top, left, top + arm, lPaint)
            // 右上：沿顶向左、沿右向下
            canvas.drawLine(right, top, right - arm, top, lPaint)
            canvas.drawLine(right, top, right, top + arm, lPaint)
            // 左下：沿底向右、沿左向上
            canvas.drawLine(left, bottom, left + arm, bottom, lPaint)
            canvas.drawLine(left, bottom, left, bottom - arm, lPaint)
            // 右下
            canvas.drawLine(right, bottom, right - arm, bottom, lPaint)
            canvas.drawLine(right, bottom, right, bottom - arm, lPaint)

            // ---- 标定三角序号（onboarding 问题 4：明确取 TL/TR/BL 三个角，
            //      BR 仅核对）。圆心由方框 left/top/right/bottom 与 L 臂长
            //      派生，落在 L 形内角一侧、不压住 L 描边。----
            val badgeOffset = arm * 0.62f
            val badgeRadius = 46f
            val tlCx = left + badgeOffset
            val tlCy = top + badgeOffset
            val trCx = right - badgeOffset
            val trCy = top + badgeOffset
            val blCx = left + badgeOffset
            val blCy = bottom - badgeOffset
            val brCx = right - badgeOffset
            val brCy = bottom - badgeOffset
            listOf(
                Triple(tlCx, tlCy, "1"),
                Triple(trCx, trCy, "2"),
                Triple(blCx, blCy, "3"),
            ).forEach { (cx, cy, number) ->
                canvas.drawCircle(cx, cy, badgeRadius, badgeJadePaint)
                canvas.drawCircle(cx, cy, badgeRadius, badgeRingPaint)
                // 56 px Bold 数字按基线视觉居中（baseline ≈ center + size*0.35）。
                canvas.drawText(number, cx, cy + 19f, badgeNumberPaint)
            }
            // BR 核对徽标：小灰圆 + 白 ✓，下方 36 px 灰色双语「核对 · Check」（文案取自双语表）。
            val checkRadius = 40f
            canvas.drawCircle(brCx, brCy, checkRadius, badgeMutedPaint)
            canvas.drawCircle(brCx, brCy, checkRadius, badgeRingPaint)
            canvas.drawText("✓", brCx, brCy + 15f, badgeCheckPaint)
            canvas.drawText("${zh.sheetCheckLabel} · ${en.sheetCheckLabel}", brCx, brCy + checkRadius + 40f, checkLabelPaint)

            // ---- 顶部 0–100 mm 刻度 ----
            val rulerY = top - CalibrationSheetSpec.RULER_GAP_PX
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Ink; strokeWidth = 5f
            }
            for (i in 0..CalibrationSheetSpec.GRID_CELLS) {
                val x = left + CalibrationSheetSpec.tickOffsetPx(i)
                val tickLen = if (i % 5 == 0) 46f else 26f
                canvas.drawLine(x, rulerY, x, rulerY - tickLen, tickPaint)
                if (i % 2 == 0) {
                    val label = (i * (CalibrationSheetSpec.BOX_MM / CalibrationSheetSpec.GRID_CELLS)).toString()
                    val w = rulerPaint.measureText(label)
                    canvas.drawText(label, x - w / 2f, rulerY - 58f, rulerPaint)
                }
            }
            drawCentered(canvas, "100 mm", (bottom + 110f), subtitlePaint)

            // ---- 底部双语三步说明 ----
            var y = CalibrationSheetSpec.BOTTOM_TOP_PX.toFloat()
            val lines = listOf(
                zh.calStep1Title to zh.calStep1Body,
                zh.calStep2Title to zh.calStep2Body,
                zh.calStep3Title to zh.calStep3Body,
                en.calStep1Title to en.calStep1Body,
                en.calStep2Title to en.calStep2Body,
                en.calStep3Title to en.calStep3Body,
            )
            for ((title, body) in lines) {
                canvas.drawText(title, CalibrationSheetSpec.MARGIN_X_PX.toFloat(), y, bodyPaint)
                y += 58f
                CalibrationTextWrap.wrap(
                    text = body,
                    maxWidthPx = CalibrationSheetSpec.PAGE_WIDTH_PX - 2 * CalibrationSheetSpec.MARGIN_X_PX,
                    measure = { line -> smallPaint.measureText(line) },
                ).forEach { line ->
                    canvas.drawText(line, CalibrationSheetSpec.MARGIN_X_PX.toFloat(), y, smallPaint)
                    y += 48f
                }
                y += 26f
            }

            target.parentFile?.mkdirs()
            FileOutputStream(target).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return false
                out.flush()
            }
            return true
        } catch (_: Throwable) {
            return false
        } finally {
            bitmap?.recycle()
        }
    }

    private fun textPaint(sizePx: Float, color: Int, bold: Boolean): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            isFakeBoldText = bold
        }

    private fun drawCentered(canvas: Canvas, text: String, y: Float, paint: Paint) {
        val width = paint.measureText(text)
        canvas.drawText(text, (CalibrationSheetSpec.PAGE_WIDTH_PX - width) / 2f, y, paint)
    }
}
