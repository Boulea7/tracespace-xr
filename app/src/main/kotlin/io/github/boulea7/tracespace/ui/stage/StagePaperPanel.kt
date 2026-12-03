/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceScene.kt
 * （`PaperImage` 的纸米坐标变换链：fittedPixelMeters × 用户 scale、
 * 面板中心平移、`size/frame` 各向异性映射、旋转保比例、Paint alpha；
 * upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * TraceSpace 扩展：透明度 / 大小 / 旋转 / 可见性取自共享
 * `TraceSessionState.adjustments`（W2 控制台同源，拖动即时重组到本面板）；
 * 导入位图的五色着色走 `core.LineArt.inkMatrix` ColorMatrix（白底→透明、
 * 黑线→所选墨色，端点由 LineArtTest 锁定），线稿增强开启时改画 IO 产出、
 * 按 referenceId + 强度桶缓存的白色 alpha 遮罩并换 `inkMaskMatrix`
 * （切墨色只换矩阵不重算）。内置 16 张线稿是 Compose 程序化矢量，直接以
 * 所选墨色 tint 绘制，与图库缩略图同源。
 */
package io.github.boulea7.tracespace.ui.stage

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.LineArt
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.StageLayout
import io.github.boulea7.tracespace.ui.art.drawBundledArt
import kotlin.math.roundToInt

/** 内置线稿母版视口边长（与 `ui/art/BundledLineArt.kt` 的 VIEWPORT 同源）。 */
private const val BUNDLED_VIEWPORT_PX = 500

/** 内置线稿视口中心（路径坐标围绕 250,250 构图）。 */
private const val BUNDLED_CENTER_PX = 250f

/**
 * 纸面 AttachmentPanel 内容：在 0.5 m 基准面板的 Compose 画布内，按
 * [frame] 的米制矩形与 [adjustments] 绘制参考图。ECS 实体的
 * `paperTransform` 已把面板缩放到 frame 尺寸并沿法线抬 1 mm；本画布只
 * 负责把图片以旋转保比例的拟合尺寸画进 frame 矩形。
 *
 * 线程红线：本组合内零 IO、零位图解码；[bitmap] 由
 * [rememberStageReferenceBitmap] 在 IO 加载。Paint / RectF remember 复用。
 */
@Composable
fun StagePaperPanel(
    frame: PaperFrame?,
    adjustments: Adjustments,
    bitmap: Bitmap?,
    bundledId: String?,
    /** 线稿增强遮罩位图（IO 产出 + 缓存）；非空且增强开启时优先于原图。 */
    enhancedBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val destination = remember { RectF() }

    val useEnhanced = adjustments.lineArtEnabled &&
        enhancedBitmap != null && !enhancedBitmap.isRecycled
    // ColorFilter 只在墨色 / 着色通路切换时重建；每帧只更新 Paint.alpha，
    // 满足 SpatialView update 帧回调内零大对象分配的红线。
    val inkColorFilter = remember(adjustments.ink, useEnhanced) {
        val coefficients = if (useEnhanced) {
            LineArt.inkMaskMatrix(adjustments.ink.argb)
        } else {
            LineArt.inkMatrix(adjustments.ink.argb)
        }
        ColorMatrixColorFilter(ColorMatrix(coefficients))
    }

    Canvas(modifier = modifier) {
        val paper = frame ?: return@Canvas
        if (!adjustments.visible ||
            adjustments.opacity <= 0f ||
            adjustments.scale <= 0f ||
            !adjustments.opacity.isFinite() ||
            !adjustments.scale.isFinite()
        ) {
            return@Canvas
        }
        val sourceBitmap = if (useEnhanced) enhancedBitmap else bitmap
        val hasBitmap = sourceBitmap != null && !sourceBitmap.isRecycled
        val hasBundled = bundledId != null
        if (!hasBitmap && !hasBundled) return@Canvas

        val artWidthPx = if (hasBitmap) sourceBitmap!!.width else BUNDLED_VIEWPORT_PX
        val artHeightPx = if (hasBitmap) sourceBitmap!!.height else BUNDLED_VIEWPORT_PX
        // 纸米 / 艺术像素：旋转拟合后再乘用户大小（reducer clamp 0.25..2）。
        val metersPerArtPixel = StageLayout.fittedPixelMeters(
            widthPx = artWidthPx,
            heightPx = artHeightPx,
            paperWidthM = paper.widthM,
            paperHeightM = paper.heightM,
            rotationDeg = adjustments.rotationDeg,
        ) * adjustments.scale
        val halfWidthM = artWidthPx * metersPerArtPixel * 0.5f
        val halfHeightM = artHeightPx * metersPerArtPixel * 0.5f

        paint.alpha = (255f * adjustments.opacity.coerceIn(0f, 1f)).roundToInt()
        paint.colorFilter = if (hasBitmap) inkColorFilter else null

        // 变换链与上游 PaperImage 逐段同构（嵌套顺序对应 Android Canvas
        // translate → scale → rotate 的矩阵复合）：
        // 1) 画布中心（面板像素中心）；
        // 2) frame 米 → 面板像素的各向异性映射（实体缩放已对齐世界尺寸）；
        // 3) 绕图片中心旋转（角度规范化由 AdjustmentsRules 保证）；
        // 4) 在纸米坐标内以居中目标矩形绘制。
        translate(size.width * 0.5f, size.height * 0.5f) {
            scale(size.width / paper.widthM, size.height / paper.heightM, pivot = Offset.Zero) {
                rotate(adjustments.rotationDeg.toFloat(), pivot = Offset.Zero) {
                    if (hasBitmap) {
                        destination.set(-halfWidthM, -halfHeightM, halfWidthM, halfHeightM)
                        drawIntoCanvas { surface ->
                            surface.nativeCanvas.drawBitmap(sourceBitmap, null, destination, paint)
                        }
                    } else {
                        // 内置矢量：500 视口坐标 → 纸米（mpp 缩放）并把
                        // 视口中心 (250,250) 移到变换原点（图片中心）。
                        scale(metersPerArtPixel, metersPerArtPixel, pivot = Offset.Zero) {
                            translate(-BUNDLED_CENTER_PX, -BUNDLED_CENTER_PX) {
                                drawBundledArt(
                                    id = bundledId!!,
                                    tint = Color(adjustments.ink.argb)
                                        .copy(alpha = adjustments.opacity.coerceIn(0f, 1f)),
                                    width = BUNDLED_STROKE_WIDTH,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 内置线稿在 500 视口下的冻结描边宽度（与 BundledLineArt.STROKE 一致）。 */
private const val BUNDLED_STROKE_WIDTH = 13f
