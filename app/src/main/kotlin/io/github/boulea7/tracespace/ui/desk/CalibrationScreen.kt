package io.github.boulea7.tracespace.ui.desk

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.pico.spatial.ui.design.Text
import io.github.boulea7.tracespace.calibration.CalibrationSheetSpec
import io.github.boulea7.tracespace.data.TraceAppContainer
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.tokens.TraceTokens
import io.github.boulea7.tracespace.tokens.traceGlassSurface
import io.github.boulea7.tracespace.ui.TraceFeedback
import io.github.boulea7.tracespace.ui.components.TraceButton
import io.github.boulea7.tracespace.ui.components.TraceErrorBanner
import io.github.boulea7.tracespace.ui.components.TraceMeta
import io.github.boulea7.tracespace.ui.components.TraceSectionTitle
import io.github.boulea7.tracespace.ui.components.TraceTone
import io.github.boulea7.tracespace.ui.components.TraceIcons
import java.io.File

/**
 * W1 S2 校准页路由（SPEC §5.3，W1 内二级路由，非新窗口）：
 * 校准格比例预览 + 三段中英说明 + 后台渲染 A4 300 dpi PNG 并经
 * FileProvider 分享（可经 GazeDrop 发到电脑打印）。
 */
@Composable
fun CalibrationScreen(
    controller: TraceSessionController,
    feedback: TraceFeedback,
) {
    val state by controller.state.collectAsState()
    val copy = controller.copy
    val opaque = state.settings.reduceTransparency
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
    ) {
        TraceSectionTitle(text = copy.calSheetTitle)
        TraceMeta(text = copy.calSheetIntro)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
            verticalAlignment = Alignment.Top,
        ) {
            // 校准格按比例预览（与设备渲染同一几何常量）。
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .height(300.dp)
                    .traceGlassSurface(
                        shape = RoundedCornerShape(TraceTokens.RadiusPanel),
                        fill = Color.White,
                        opaque = true,
                        elevation = 2.dp,
                    )
                    .padding(TraceTokens.Space12),
                contentAlignment = Alignment.Center,
            ) {
                CalibrationSheetPreview(
                    modifier = Modifier.fillMaxSize().semantics {
                        contentDescription = copy.sheetPreviewDesc
                    },
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TraceTokens.Space12),
            ) {
                StepCard(
                    index = "1",
                    title = copy.calStep1CardTitle,
                    body = copy.calStep1Body,
                    opaque = opaque,
                )
                StepCard(
                    index = "2",
                    title = copy.calStep2CardTitle,
                    body = copy.calStep2Body,
                    opaque = opaque,
                )
                StepCard(
                    index = "3",
                    title = copy.calStep3CardTitle,
                    body = copy.calStep3Body,
                    opaque = opaque,
                )
            }
        }

        TraceMeta(text = copy.sheetPrintNote, color = TraceTokens.Jade, fontWeight = FontWeight.SemiBold)

        if (controller.sheetFailed) {
            TraceErrorBanner(
                message = copy.sheetRenderFailed,
                dismissDescription = copy.close,
                onDismiss = controller::dismissSheetError,
            )
        }

        TraceButton(
            text = if (controller.sheetBusy) copy.renderingSheet else copy.shareSheet,
            onClick = {
                feedback.commit()
                controller.renderCalibrationSheet { success ->
                    // 渲染成功后再拉起分享；分享本身失败（文件缺失 / chooser
                    // 启动异常，onboarding #16）也要显示失败横幅，不再静默。
                    if (success &&
                        !shareCalibrationSheet(context, copy.sheetShareChooserTitle)
                    ) {
                        controller.reportSheetShareFailed()
                    }
                }
            },
            tone = TraceTone.PRIMARY,
            leadingIcon = TraceIcons.Share,
            enabled = !controller.sheetBusy,
            contentDescription = copy.shareSheetDesc,
            modifier = Modifier.fillMaxWidth().height(64.dp),
        )
    }
}

@Composable
private fun StepCard(index: String, title: String, body: String, opaque: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .traceGlassSurface(
                shape = RoundedCornerShape(TraceTokens.RadiusPanel),
                fill = TraceTokens.GlassCard,
                opaque = opaque,
            )
            .padding(TraceTokens.CardPadding),
        horizontalArrangement = Arrangement.spacedBy(TraceTokens.Space16),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .traceGlassSurface(
                    shape = RoundedCornerShape(TraceTokens.RadiusIcon),
                    fill = TraceTokens.Jade,
                    opaque = true,
                    elevation = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = index,
                fontSize = TraceTokens.TitleSmSize,
                fontWeight = FontWeight.Bold,
                color = TraceTokens.AccentInk,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                fontSize = TraceTokens.BodySize,
                fontWeight = TraceTokens.StrongWeight,
                color = TraceTokens.TextPrimary,
            )
            TraceMeta(text = body, color = TraceTokens.TextSecondary)
        }
    }
}

/** 校准格的 Compose 预览：A4 比例纸面 + 100 mm 方框 + 网格 + 四角 L。 */
@Composable
private fun CalibrationSheetPreview(modifier: Modifier = Modifier) {
    val ink = TraceTokens.Ink1
    val jade = TraceTokens.Jade
    val grid = Color(0xFFC4D4CE)
    Canvas(modifier = modifier) {
        // A4 比例 210:297，fit 到画布。
        val pageRatio = CalibrationSheetSpec.A4_WIDTH_MM.toFloat() / CalibrationSheetSpec.A4_HEIGHT_MM
        val pageW: Float
        val pageH: Float
        if (size.width / size.height > pageRatio) {
            pageH = size.height
            pageW = pageH * pageRatio
        } else {
            pageW = size.width
            pageH = pageW / pageRatio
        }
        val ox = (size.width - pageW) / 2f
        val oy = (size.height - pageH) / 2f
        // 方框在页面中的相对几何（与 CalibrationSheetSpec 同比例）。
        val boxFraction = CalibrationSheetSpec.BOX_SIZE_PX.toFloat() / CalibrationSheetSpec.PAGE_WIDTH_PX
        val boxSize = pageW * boxFraction
        val boxLeft = ox + (pageW - boxSize) / 2f
        val boxTop = oy + pageH * (CalibrationSheetSpec.BOX_TOP_PX.toFloat() / CalibrationSheetSpec.PAGE_HEIGHT_PX)
        val boxRight = boxLeft + boxSize
        val boxBottom = boxTop + boxSize

        // 网格
        val gridStroke = Stroke(width = 1.2f)
        for (i in 1 until CalibrationSheetSpec.GRID_CELLS) {
            val off = boxSize * i / CalibrationSheetSpec.GRID_CELLS
            drawLine(grid, Offset(boxLeft + off, boxTop), Offset(boxLeft + off, boxBottom), strokeWidth = 1.2f)
            drawLine(grid, Offset(boxLeft, boxTop + off), Offset(boxRight, boxTop + off), strokeWidth = 1.2f)
        }
        // 方框
        drawRect(
            color = ink,
            topLeft = Offset(boxLeft, boxTop),
            size = Size(boxSize, boxSize),
            style = Stroke(width = 3f),
        )
        // 四角 L
        val arm = boxSize * 0.13f
        val lStroke = Stroke(width = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxLeft, boxTop), Offset(boxLeft + arm, boxTop), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxLeft, boxTop), Offset(boxLeft, boxTop + arm), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxRight, boxTop), Offset(boxRight - arm, boxTop), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxRight, boxTop), Offset(boxRight, boxTop + arm), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxLeft, boxBottom), Offset(boxLeft + arm, boxBottom), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxLeft, boxBottom), Offset(boxLeft, boxBottom - arm), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxRight, boxBottom), Offset(boxRight - arm, boxBottom), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(jade, Offset(boxRight, boxBottom), Offset(boxRight, boxBottom - arm), strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)

        // 序号标注与 A4 打印 PNG 同一语义（onboarding 问题 4）：TL/TR/BL
        // 画按 boxSize*0.05 缩放的 Jade 圆 + 白色 1/2/3，BR 画 Muted 灰圆
        // + 白 ✓（右下仅核对）。用 nativeCanvas + android.graphics.Paint
        // 与打印渲染器同一套绘制指令，保证应用内预览与打印稿语义一致。
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val badgeRadius = boxSize * 0.05f
        val badgeInset = arm * 0.62f
        val badgeFill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            color = android.graphics.Color.rgb(0x1B, 0x64, 0x58)
        }
        val badgeMuted = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            color = android.graphics.Color.rgb(0x5C, 0x6B, 0x66)
        }
        val badgeRing = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            color = android.graphics.Color.WHITE
            strokeWidth = badgeRadius * 0.14f
        }
        val numberPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = badgeRadius * 1.25f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val checkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = badgeRadius * 1.1f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        fun drawCornerBadge(
            cx: Float,
            cy: Float,
            fill: android.graphics.Paint,
            label: String,
            labelPaint: android.graphics.Paint,
            radius: Float,
        ) {
            nativeCanvas.drawCircle(cx, cy, radius, fill)
            nativeCanvas.drawCircle(cx, cy, radius, badgeRing)
            nativeCanvas.drawText(label, cx, cy + labelPaint.textSize * 0.35f, labelPaint)
        }
        drawCornerBadge(boxLeft + badgeInset, boxTop + badgeInset, badgeFill, "1", numberPaint, badgeRadius)
        drawCornerBadge(boxRight - badgeInset, boxTop + badgeInset, badgeFill, "2", numberPaint, badgeRadius)
        drawCornerBadge(boxLeft + badgeInset, boxBottom - badgeInset, badgeFill, "3", numberPaint, badgeRadius)
        drawCornerBadge(boxRight - badgeInset, boxBottom - badgeInset, badgeMuted, "✓", checkPaint, badgeRadius * 0.87f)
    }
}

/**
 * 拉起校准页 PNG 的系统分享 chooser。
 * @return true 表示文件存在且 `startActivity` 未抛异常；false 表示文件缺失
 *   或分享通道失败（调用方据此显示 [TraceErrorBanner]，不再静默吞掉）。
 */
private fun shareCalibrationSheet(context: android.content.Context, chooserTitle: String): Boolean {
    val file = File(context.filesDir, "tracespace/cache/calibration/sheet.png")
    if (!file.exists()) return false
    return runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            TraceAppContainer.FILE_PROVIDER_AUTHORITY,
            file,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }.isSuccess
}
