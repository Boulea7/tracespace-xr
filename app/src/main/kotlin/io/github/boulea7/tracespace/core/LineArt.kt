package io.github.boulea7.tracespace.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 线稿模式纯像素规则（SPEC §5.5 与母规格 §7.3）。
 *
 * 不依赖 Android `Bitmap` / `ColorMatrix`：所有函数操作 Int ARGB / 灰度数组，
 * 可在 JVM 单测锁定端点与曲线。Android 层的 `LineArtProcessor` 负责位图解码、
 * 长边 ≤1600 缩放、按 `referenceId + strengthBucket` 的 LRU 缓存与 IO 调度，
 * 像素计算调用本对象；普通着色的 ColorMatrix 端点以 [tintArgb] 为参考实现。
 */
object LineArt {

    /** Rec.601 亮度（0..255）。 */
    fun luminance(r: Int, g: Int, b: Int): Int =
        (r.coerceIn(0, 255) * 299 + g.coerceIn(0, 255) * 587 + b.coerceIn(0, 255) * 114) / 1000

    fun luminanceOfArgb(argb: Int): Int =
        luminance((argb ushr 16) and 0xFF, (argb ushr 8) and 0xFF, argb and 0xFF)

    /** 灰度化：保留 alpha，RGB 三通道置为 Rec.601 亮度。 */
    fun grayscaleArgb(argb: Int): Int {
        val a = (argb ushr 24) and 0xFF
        val l = luminanceOfArgb(argb)
        return (a shl 24) or (l shl 16) or (l shl 8) or l
    }

    /** 反相：保留 alpha，RGB 取 255 − 原通道。 */
    fun invertArgb(argb: Int): Int {
        val a = (argb ushr 24) and 0xFF
        val r = 255 - ((argb ushr 16) and 0xFF)
        val g = 255 - ((argb ushr 8) and 0xFF)
        val b = 255 - (argb and 0xFF)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * 线稿增强 alpha 曲线（母规格 §7.3 冻结公式）。
     *
     * 阈值 `t = 255 - (90 + strength*1.2)`（strength 0 → t=165；100 → t=45）：
     * - `lum >= t` 的亮像素 → alpha 0（白底透明）；
     * - 暗像素 alpha = `(t - lum)/t * 255 * (0.55 + strength/220)`，钳 0..255。
     *
     * 颜色不参与 alpha 曲线（[enhanceArgb] 只在最后把 ink RGB 写入）。
     */
    fun enhanceAlpha(lum: Int, strength: Int): Int {
        val s = strength.coerceIn(0, 100)
        val t = 255f - (90f + s * 1.2f)
        val l = lum.coerceIn(0, 255)
        if (l >= t) return 0
        val alpha = ((t - l) / t) * 255f * (0.55f + s / 220f)
        return alpha.toInt().coerceIn(0, 255)
    }

    /** 增强后的 ARGB：线条颜色取 [inkArgb]（忽略其 alpha），alpha 由曲线决定。 */
    fun enhanceArgb(r: Int, g: Int, b: Int, strength: Int, inkArgb: Int): Int {
        val alpha = enhanceAlpha(luminance(r, g, b), strength)
        return (inkArgb and 0x00FFFFFF) or (alpha shl 24)
    }

    fun enhanceArgb(argb: Int, strength: Int, inkArgb: Int): Int =
        enhanceArgb((argb ushr 16) and 0xFF, (argb ushr 8) and 0xFF, argb and 0xFF, strength, inkArgb)

    /**
     * 普通着色模式的纯函数参考（对应 Android ColorMatrix 的端点语义）：
     * 以亮度 `L = lum/255` 为明度，线条 alpha = 源 alpha × (1 − L)，
     * RGB 一律取所选线稿色。锁定端点：
     * - 纯白不透明底（lum=255, srcA=255）→ alpha 0（透明）；
     * - 纯黑线条（lum=0, srcA=255）→ ink 实色（alpha 255，RGB = ink）。
     */
    fun tintArgb(r: Int, g: Int, b: Int, sourceAlpha: Int, inkArgb: Int): Int {
        val l = luminance(r, g, b) / 255f
        val lineStrength = (1f - l).coerceIn(0f, 1f)
        val alpha = (sourceAlpha.coerceIn(0, 255) / 255f * lineStrength * 255f)
            .toInt()
            .coerceIn(0, 255)
        return (inkArgb and 0x00FFFFFF) or (alpha shl 24)
    }

    fun tintArgb(argb: Int, inkArgb: Int): Int = tintArgb(
        r = (argb ushr 16) and 0xFF,
        g = (argb ushr 8) and 0xFF,
        b = argb and 0xFF,
        sourceAlpha = (argb ushr 24) and 0xFF,
        inkArgb = inkArgb,
    )

    /**
     * 普通五色着色的 Android `ColorMatrix` 系数（4×5 行优先，Android
     * `ColorMatrixColorFilter` 的 255 空间约定：前四列乘 0..255 分量，
     * 第五列为 0..255 偏移）。
     *
     * 对不透明线稿位图（扫描 / 照片，源 alpha=255）与 [tintArgb] 端点同构：
     * RGB 三行输出恒定墨色；alpha 行 `255 - 0.299R - 0.587G - 0.114B`
     * 即 `alpha = 255 * (1 - L)`——纯白底（lum=255）→ alpha 0，
     * 纯黑线（lum=0）→ 所选墨色实色。带逐像素 alpha 的 PNG 请走
     * [enhanceMaskArgb] 增强遮罩 + [inkMaskMatrix] 通路。
     */
    fun inkMatrix(inkArgb: Int): FloatArray {
        val r = (inkArgb ushr 16) and 0xFF
        val g = (inkArgb ushr 8) and 0xFF
        val b = inkArgb and 0xFF
        return floatArrayOf(
            0f, 0f, 0f, 0f, r.toFloat(),
            0f, 0f, 0f, 0f, g.toFloat(),
            0f, 0f, 0f, 0f, b.toFloat(),
            -0.299f, -0.587f, -0.114f, 0f, 255f,
        )
    }

    /**
     * 线稿增强遮罩的着色矩阵：RGB 行输出恒定墨色，alpha 行直通遮罩自带的
     * 增强 alpha（`A' = A`）。增强位图按 `referenceId + strengthBucket`
     * 缓存且像素 RGB 置白，切换墨色只需换本矩阵、不重算增强。
     */
    fun inkMaskMatrix(inkArgb: Int): FloatArray {
        val r = (inkArgb ushr 16) and 0xFF
        val g = (inkArgb ushr 8) and 0xFF
        val b = inkArgb and 0xFF
        return floatArrayOf(
            0f, 0f, 0f, 0f, r.toFloat(),
            0f, 0f, 0f, 0f, g.toFloat(),
            0f, 0f, 0f, 0f, b.toFloat(),
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /**
     * 线稿增强遮罩像素：RGB 置白（供 [inkMaskMatrix] 替换为墨色），
     * alpha 取 [enhanceAlpha] 冻结曲线。与 [enhanceArgb] 的区别是不烘焙
     * 墨色，使同一张增强位图可被五种墨色复用。
     */
    fun enhanceMaskArgb(argb: Int, strength: Int): Int {
        val alpha = enhanceAlpha(luminanceOfArgb(argb), strength)
        return (alpha shl 24) or 0x00FFFFFF
    }

    /** 强度缓存桶（0..10）：`referenceId + strengthBucket` 作为增强位图缓存键。 */
    fun strengthBucket(strength: Int): Int = strength.coerceIn(0, 100) / 10

    /**
     * Sobel 边缘幅度（0..约 1442），输入为行优先灰度数组（值 0..255）。
     * 边界像素用钳制邻域采样，保证任意坐标可调用。
     */
    fun sobelMagnitude(gray: IntArray, width: Int, height: Int, x: Int, y: Int): Int {
        if (width <= 0 || height <= 0 || gray.size < width * height) return 0
        fun at(px: Int, py: Int): Int {
            val cx = px.coerceIn(0, width - 1)
            val cy = py.coerceIn(0, height - 1)
            return gray[cy * width + cx].coerceIn(0, 255)
        }
        val tl = at(x - 1, y - 1); val tc = at(x, y - 1); val tr = at(x + 1, y - 1)
        val ml = at(x - 1, y);                         val mr = at(x + 1, y)
        val bl = at(x - 1, y + 1); val bc = at(x, y + 1); val br = at(x + 1, y + 1)

        val gx = -tl - 2 * ml - bl + tr + 2 * mr + br
        val gy = -tl - 2 * tc - tr + bl + 2 * bc + br
        return abs(gx) + abs(gy)
    }

    /** 整图 Sobel 边缘幅度图（行优先，幅度钳到 0..255 便于直接作 alpha/灰度）。 */
    fun edgeMap(gray: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                out[y * width + x] = min(255, max(0, sobelMagnitude(gray, width, height, x, y) / 2))
            }
        }
        return out
    }
}
