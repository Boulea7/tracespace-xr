package io.github.boulea7.tracespace.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * 16 张内置原创线稿的 Compose Canvas 矢量绘制（SPEC §7.4 冻结清单）。
 *
 * 当前界面步骤先用程序化路径保证图库网格 / 选中卡 / 参考预览在首帧即可渲染
 * （不依赖存储与 aapt 矢量资源）；素材步骤会补齐权威
 * `artwork/lineart/<id>.svg` 母版与 `res/drawable/line_<id>.xml`（viewport 500），
 * 届时本文件的路径坐标与 XML 保持同源。全部母题为项目原创 Apache-2.0，
 * 不使用任何第三方角色 / 对标应用云库素材。
 *
 * 所有图形在 500×500 视口内以圆角描边绘制，调用方应给正方形画布。
 */
@Composable
fun BundledArt(
    id: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Canvas(
        modifier = modifier
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
    ) {
        val scale = size.minDimension / VIEWPORT
        // Scale the frozen 500x500 viewport about the origin so viewport
        // coordinates map 1:1 onto the square canvas (0..500 -> 0..size).
        // DrawScope.scale's default pivot is the canvas center; with raw
        // viewport coordinates that would shift every motif bottom-right and
        // clip it at the canvas edge (caught by the JVM store renders).
        scale(scale, scale, pivot = Offset.Zero) {
            drawBundledArt(id, tint, STROKE)
        }
    }
}

/** 网格卡片用的正方形缩略图。 */
@Composable
fun BundledArtThumb(
    id: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    BundledArt(
        id = id,
        tint = tint,
        modifier = modifier.fillMaxWidth().aspectRatio(1f),
        contentDescription = contentDescription,
    )
}

private const val VIEWPORT = 500f
private const val STROKE = 13f

/**
 * 在 500×500 视口坐标系内绘制指定内置线稿（调用方负责把视口缩放到目标
 * 画布）。`internal` 供 Stage 米制纸面面板 [io.github.boulea7.tracespace.ui.stage.StagePaperPanel]
 * 在同一套拟合 / 旋转变换中复用同一批冻结路径，保证图库缩略图与 Stage 投影
 * 中的内置线稿同源。
 */
internal fun DrawScope.drawBundledArt(id: String, tint: Color, width: Float) {
    val stroke = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun path(block: Path.() -> Unit) {
        drawPath(Path().apply(block), color = tint, style = stroke)
    }
    fun circle(cx: Float, cy: Float, r: Float, w: Float = width) {
        drawCircle(tint, radius = r, center = Offset(cx, cy), style = Stroke(width = w, cap = StrokeCap.Round))
    }
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = width) {
        drawLine(tint, Offset(x1, y1), Offset(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
    }
    fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, w: Float = width) {
        drawArc(
            color = tint,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
            style = Stroke(width = w, cap = StrokeCap.Round),
        )
    }

    when (id) {
        "leaf-ginkgo" -> {
            // 银杏扇形叶：中央凹口 + 放射叶脉 + 叶柄。
            path {
                moveTo(250f, 330f)
                cubicTo(150f, 320f, 70f, 250f, 96f, 178f)
                cubicTo(130f, 120f, 200f, 118f, 250f, 168f)
                cubicTo(300f, 118f, 370f, 120f, 404f, 178f)
                cubicTo(430f, 250f, 350f, 320f, 250f, 330f)
                close()
            }
            listOf(
                Offset(120f, 190f), Offset(150f, 150f), Offset(190f, 132f), Offset(225f, 150f),
                Offset(275f, 150f), Offset(310f, 132f), Offset(350f, 150f), Offset(380f, 190f),
                Offset(105f, 235f), Offset(395f, 235f),
            ).forEach { line(250f, 322f, it.x, it.y, w = 7f) }
            path { moveTo(250f, 330f); cubicTo(246f, 380f, 252f, 420f, 250f, 452f) }
        }

        "branch-sprout" -> {
            // 斜枝 + 四片叶 + 顶芽。
            path { moveTo(110f, 430f); cubicTo(200f, 330f, 300f, 240f, 392f, 110f) }
            val leaves = listOf(
                Triple(170f, 360f, -0.7f), Triple(235f, 300f, 0.9f),
                Triple(290f, 240f, -0.7f), Triple(345f, 175f, 0.9f),
            )
            leaves.forEach { (x, y, dir) ->
                path {
                    moveTo(x, y)
                    cubicTo(x + 46 * dir, y - 70f, x + 120 * dir, y - 66f, x + 128 * dir, y - 8f)
                    cubicTo(x + 70 * dir, y + 18f, x + 24 * dir, y + 14f, x, y)
                    close()
                }
                line(x, y, x + 118 * dir, y - 12f, w = 6f)
            }
            path {
                moveTo(392f, 110f)
                cubicTo(380f, 70f, 400f, 40f, 430f, 30f)
                cubicTo(432f, 66f, 418f, 96f, 392f, 110f)
            }
        }

        "lotus" -> {
            // 莲花：中央花瓣 + 两侧花瓣 + 水面叶。
            path {
                moveTo(250f, 120f)
                cubicTo(200f, 210f, 205f, 300f, 250f, 350f)
                cubicTo(295f, 300f, 300f, 210f, 250f, 120f)
                close()
            }
            path {
                moveTo(250f, 350f)
                cubicTo(150f, 330f, 96f, 260f, 110f, 180f)
                cubicTo(170f, 200f, 224f, 260f, 250f, 350f)
            }
            path {
                moveTo(250f, 350f)
                cubicTo(350f, 330f, 404f, 260f, 390f, 180f)
                cubicTo(330f, 200f, 276f, 260f, 250f, 350f)
            }
            path {
                moveTo(250f, 352f)
                cubicTo(180f, 380f, 120f, 380f, 70f, 360f)
                moveTo(250f, 352f)
                cubicTo(320f, 380f, 380f, 380f, 430f, 360f)
            }
            line(120f, 420f, 380f, 420f, w = 8f)
            line(160f, 448f, 340f, 448f, w = 8f)
        }

        "koi" -> {
            // 锦鲤：朝左鱼身、尾鳍、眼、鳞弧。
            path {
                moveTo(120f, 250f)
                cubicTo(170f, 160f, 300f, 150f, 360f, 230f)
                cubicTo(330f, 300f, 210f, 330f, 120f, 250f)
                close()
            }
            path {
                moveTo(356f, 232f)
                lineTo(440f, 160f)
                cubicTo(420f, 220f, 420f, 280f, 440f, 340f)
                lineTo(356f, 268f)
            }
            circle(168f, 232f, 12f, w = 9f)
            path { moveTo(210f, 200f); cubicTo(240f, 230f, 240f, 270f, 210f, 300f) }
            path { moveTo(260f, 190f); cubicTo(290f, 225f, 290f, 275f, 260f, 310f) }
            path { moveTo(150f, 268f); cubicTo(180f, 286f, 210f, 288f, 236f, 278f) }
            path { moveTo(250f, 168f); cubicTo(270f, 130f, 310f, 128f, 330f, 158f) }
        }

        "swallow" -> {
            // 燕子：展开的双翼 + 叉尾。
            path {
                moveTo(250f, 250f)
                cubicTo(210f, 180f, 130f, 130f, 60f, 120f)
                cubicTo(120f, 170f, 170f, 220f, 236f, 262f)
            }
            path {
                moveTo(250f, 250f)
                cubicTo(290f, 180f, 370f, 130f, 440f, 120f)
                cubicTo(380f, 170f, 330f, 220f, 264f, 262f)
            }
            path {
                moveTo(236f, 262f)
                cubicTo(240f, 300f, 246f, 330f, 250f, 350f)
                cubicTo(254f, 330f, 260f, 300f, 264f, 262f)
            }
            path { moveTo(250f, 348f); lineTo(200f, 420f); moveTo(250f, 348f); lineTo(300f, 420f) }
            circle(250f, 246f, 10f, w = 8f)
            path { moveTo(250f, 236f); lineTo(262f, 222f) }
        }

        "cat-profile" -> {
            // 猫侧脸（朝左）：双耳、额头、鼻口、胡须。
            path {
                moveTo(330f, 150f)
                lineTo(300f, 90f)
                lineTo(250f, 140f)
                cubicTo(210f, 132f, 170f, 150f, 150f, 185f)
                cubicTo(120f, 190f, 100f, 210f, 104f, 232f)
                cubicTo(112f, 250f, 132f, 252f, 146f, 246f)
                cubicTo(150f, 300f, 190f, 340f, 250f, 344f)
                cubicTo(320f, 348f, 360f, 300f, 356f, 230f)
                cubicTo(354f, 196f, 344f, 170f, 330f, 150f)
                close()
            }
            path { moveTo(296f, 108f); lineTo(286f, 140f); lineTo(312f, 132f) }
            circle(215f, 210f, 11f, w = 9f)
            path { moveTo(108f, 226f); lineTo(128f, 224f) }
            line(150f, 240f, 70f, 232f, w = 7f)
            line(150f, 252f, 72f, 258f, w = 7f)
            line(152f, 264f, 84f, 286f, w = 7f)
            path { moveTo(150f, 246f); cubicTo(160f, 258f, 176f, 260f, 188f, 252f) }
        }

        "rabbit" -> {
            // 兔子：长耳、圆头、身体、短尾。
            path {
                moveTo(215f, 190f)
                cubicTo(190f, 110f, 196f, 50f, 226f, 44f)
                cubicTo(252f, 40f, 250f, 120f, 246f, 188f)
            }
            path {
                moveTo(272f, 188f)
                cubicTo(268f, 110f, 282f, 48f, 312f, 52f)
                cubicTo(340f, 56f, 322f, 130f, 300f, 196f)
            }
            circle(258f, 250f, 78f)
            path {
                moveTo(196f, 300f)
                cubicTo(150f, 330f, 150f, 410f, 210f, 430f)
                lineTo(320f, 430f)
                cubicTo(372f, 410f, 372f, 340f, 322f, 306f)
            }
            circle(232f, 240f, 10f, w = 9f)
            path { moveTo(258f, 262f); lineTo(250f, 272f); lineTo(266f, 272f); close() }
            circle(372f, 380f, 26f, w = 10f)
            line(220f, 430f, 210f, 452f, w = 9f)
            line(300f, 430f, 310f, 452f, w = 9f)
        }

        "mountain-sun" -> {
            // 山峦日出：太阳 + 双峰 + 水面。
            circle(250f, 170f, 62f)
            listOf(0f, 30f, 60f, 90f, 120f, 150f, 180f).forEach { deg ->
                val rad = Math.toRadians(deg.toDouble())
                line(
                    250f + (78 * kotlin.math.cos(rad)).toFloat(),
                    170f + (78 * kotlin.math.sin(rad)).toFloat(),
                    250f + (104 * kotlin.math.cos(rad)).toFloat(),
                    170f + (104 * kotlin.math.sin(rad)).toFloat(),
                    w = 8f,
                )
            }
            path {
                moveTo(40f, 380f)
                lineTo(170f, 210f)
                lineTo(250f, 300f)
                lineTo(330f, 190f)
                lineTo(460f, 380f)
                close()
            }
            path { moveTo(170f, 210f); lineTo(196f, 246f); lineTo(150f, 240f) }
            path { moveTo(330f, 190f); lineTo(356f, 226f); lineTo(306f, 222f) }
            line(70f, 410f, 430f, 410f, w = 9f)
            line(110f, 442f, 390f, 442f, w = 9f)
        }

        "cottage" -> {
            // 林间小屋：屋顶、屋身、门、窗、烟囱、树。
            path { moveTo(120f, 250f); lineTo(250f, 140f); lineTo(380f, 250f) }
            path { moveTo(150f, 240f); lineTo(150f, 400f); lineTo(350f, 400f); lineTo(350f, 240f) }
            path {
                moveTo(225f, 400f)
                lineTo(225f, 322f)
                quadraticBezierTo(250f, 292f, 275f, 322f)
                lineTo(275f, 400f)
            }
            path { moveTo(175f, 285f); lineTo(215f, 285f); lineTo(215f, 325f); lineTo(175f, 325f); close() }
            line(195f, 285f, 195f, 325f, w = 6f)
            line(175f, 305f, 215f, 305f, w = 6f)
            path { moveTo(300f, 180f); lineTo(300f, 130f); lineTo(330f, 130f); lineTo(330f, 205f) }
            // 树
            path { moveTo(80f, 400f); lineTo(80f, 330f) }
            circle(80f, 300f, 46f, w = 11f)
            line(400f, 400f, 400f, 340f)
            circle(400f, 312f, 40f, w = 11f)
            line(110f, 400f, 390f, 400f, w = 9f)
        }

        "bicycle" -> {
            // 自行车：两轮 + 车架 + 车把 + 座。
            circle(130f, 350f, 82f)
            circle(370f, 350f, 82f)
            circle(130f, 350f, 8f, w = 8f)
            circle(370f, 350f, 8f, w = 8f)
            path {
                moveTo(130f, 350f)
                lineTo(230f, 350f)
                lineTo(300f, 250f)
                lineTo(200f, 250f)
                lineTo(230f, 350f)
                moveTo(200f, 250f)
                lineTo(170f, 350f)
                moveTo(300f, 250f)
                lineTo(370f, 350f)
                moveTo(300f, 250f)
                lineTo(318f, 205f)
                lineTo(350f, 200f)
                moveTo(200f, 250f)
                lineTo(196f, 218f)
                lineTo(232f, 218f)
            }
            circle(230f, 350f, 14f, w = 8f)
        }

        "coffee-still" -> {
            // 咖啡静物：杯、把、碟、热气。
            path {
                moveTo(150f, 230f)
                lineTo(165f, 360f)
                cubicTo(170f, 392f, 330f, 392f, 335f, 360f)
                lineTo(350f, 230f)
                close()
            }
            path {
                moveTo(350f, 250f)
                cubicTo(410f, 250f, 414f, 330f, 352f, 330f)
            }
            path { moveTo(120f, 400f); cubicTo(180f, 424f, 320f, 424f, 380f, 400f) }
            path { moveTo(120f, 400f); lineTo(380f, 400f) }
            path { moveTo(210f, 190f); cubicTo(190f, 160f, 230f, 140f, 210f, 110f) }
            path { moveTo(260f, 190f); cubicTo(240f, 160f, 280f, 140f, 260f, 110f) }
            path { moveTo(300f, 190f); cubicTo(282f, 162f, 318f, 142f, 300f, 116f) }
            path { moveTo(150f, 230f); cubicTo(200f, 248f, 300f, 248f, 350f, 230f) }
        }

        "mandala" -> {
            // 曼陀罗：同心环 + 12 花瓣 + 点。
            circle(250f, 250f, 190f, w = 10f)
            circle(250f, 250f, 130f, w = 9f)
            circle(250f, 250f, 60f, w = 10f)
            for (i in 0 until 12) {
                val deg = i * 30.0
                val rad = Math.toRadians(deg)
                val cx = 250f + (95 * kotlin.math.cos(rad)).toFloat()
                val cy = 250f + (95 * kotlin.math.sin(rad)).toFloat()
                // 花瓣：沿径向的小椭圆（用两段弧近似）。
                drawPath(
                    Path().apply {
                        val tx = 250f + (150 * kotlin.math.cos(rad)).toFloat()
                        val ty = 250f + (150 * kotlin.math.sin(rad)).toFloat()
                        val px = 250f + (70 * kotlin.math.cos(rad - 0.35)).toFloat()
                        val py = 250f + (70 * kotlin.math.sin(rad - 0.35)).toFloat()
                        val qx = 250f + (70 * kotlin.math.cos(rad + 0.35)).toFloat()
                        val qy = 250f + (70 * kotlin.math.sin(rad + 0.35)).toFloat()
                        moveTo(px, py)
                        cubicTo(cx - 30f, cy - 30f, tx, ty, tx, ty)
                        cubicTo(tx, ty, cx + 30f, cy + 30f, qx, qy)
                    },
                    color = tint,
                    style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                circle(
                    250f + (172 * kotlin.math.cos(rad)).toFloat(),
                    250f + (172 * kotlin.math.sin(rad)).toFloat(),
                    7f, w = 8f,
                )
            }
            circle(250f, 250f, 16f, w = 10f)
        }

        "geometric-face" -> {
            // 几何人像：圆脸 + 三角鼻 + 线眼 + 几何发。
            circle(250f, 260f, 150f)
            path {
                moveTo(110f, 220f)
                cubicTo(120f, 110f, 380f, 110f, 390f, 220f)
                lineTo(360f, 190f)
                cubicTo(330f, 150f, 170f, 150f, 140f, 190f)
                close()
            }
            line(180f, 250f, 225f, 250f, w = 11f)
            line(275f, 250f, 320f, 250f, w = 11f)
            path { moveTo(250f, 262f); lineTo(232f, 320f); lineTo(268f, 320f); close() }
            path { moveTo(205f, 356f); cubicTo(235f, 378f, 265f, 378f, 295f, 356f) }
            line(250f, 110f, 250f, 150f, w = 9f)
            line(170f, 140f, 190f, 175f, w = 9f)
            line(330f, 140f, 310f, 175f, w = 9f)
        }

        "robot-buddy" -> {
            // 小机器人：方头、天线、眼、嘴、身体、手臂。
            path {
                moveTo(150f, 150f)
                lineTo(350f, 150f)
                quadraticBezierTo(380f, 150f, 380f, 180f)
                lineTo(380f, 300f)
                quadraticBezierTo(380f, 330f, 350f, 330f)
                lineTo(150f, 330f)
                quadraticBezierTo(120f, 330f, 120f, 300f)
                lineTo(120f, 180f)
                quadraticBezierTo(120f, 150f, 150f, 150f)
                close()
            }
            line(250f, 150f, 250f, 100f)
            circle(250f, 88f, 14f, w = 10f)
            circle(200f, 235f, 22f, w = 11f)
            circle(300f, 235f, 22f, w = 11f)
            path { moveTo(205f, 285f); lineTo(295f, 285f) }
            listOf(220, 250, 280).forEach { line(it.toFloat(), 285f, it.toFloat(), 305f, w = 7f) }
            path {
                moveTo(180f, 330f); lineTo(180f, 420f)
                lineTo(320f, 420f); lineTo(320f, 330f)
            }
            line(180f, 360f, 120f, 380f)
            line(320f, 360f, 380f, 380f)
            circle(112f, 384f, 16f, w = 10f)
            circle(388f, 384f, 16f, w = 10f)
            line(210f, 420f, 210f, 452f)
            line(290f, 420f, 290f, 452f)
        }

        "dino" -> {
            // 简笔恐龙：长脖小头、圆身、尾、腿、背刺。
            path {
                moveTo(120f, 330f)
                cubicTo(150f, 280f, 210f, 270f, 250f, 290f)
                cubicTo(270f, 220f, 280f, 150f, 320f, 120f)
                cubicTo(350f, 98f, 392f, 110f, 396f, 140f)
                cubicTo(398f, 162f, 372f, 172f, 350f, 164f)
                cubicTo(330f, 190f, 322f, 240f, 320f, 290f)
                cubicTo(360f, 300f, 392f, 320f, 420f, 300f)
                cubicTo(400f, 350f, 350f, 380f, 280f, 380f)
                lineTo(180f, 380f)
                cubicTo(140f, 372f, 118f, 356f, 120f, 330f)
                close()
            }
            circle(368f, 138f, 8f, w = 8f)
            path { moveTo(392f, 150f); lineTo(404f, 152f) }
            // 背刺
            listOf(
                Triple(210f, 286f, 0f), Triple(240f, 282f, 1f), Triple(270f, 286f, 2f),
            ).forEach { (x, y, _) ->
                path { moveTo(x - 14f, y); lineTo(x, y - 34f); lineTo(x + 14f, y) }
            }
            path { moveTo(210f, 380f); lineTo(200f, 440f); lineTo(236f, 440f) }
            path { moveTo(290f, 380f); lineTo(300f, 440f); lineTo(336f, 440f) }
            path { moveTo(150f, 330f); cubicTo(120f, 320f, 96f, 330f, 80f, 350f) }
        }

        "flower-bouquet" -> {
            // 花束：三朵花 + 茎叶 + 绑带。
            fun flower(cx: Float, cy: Float, r: Float) {
                for (i in 0 until 6) {
                    val rad = Math.toRadians((i * 60).toDouble())
                    val px = cx + (r * 0.72 * kotlin.math.cos(rad)).toFloat()
                    val py = cy + (r * 0.72 * kotlin.math.sin(rad)).toFloat()
                    circle(px, py, r * 0.42f, w = 10f)
                }
                circle(cx, cy, r * 0.34f, w = 11f)
            }
            flower(180f, 170f, 52f)
            flower(320f, 150f, 58f)
            flower(250f, 240f, 50f)
            path { moveTo(180f, 222f); cubicTo(190f, 300f, 220f, 360f, 240f, 430f) }
            path { moveTo(320f, 208f); cubicTo(310f, 290f, 280f, 360f, 262f, 430f) }
            path { moveTo(250f, 290f); cubicTo(250f, 340f, 250f, 390f, 250f, 432f) }
            path { moveTo(210f, 330f); cubicTo(170f, 320f, 150f, 290f, 156f, 262f); cubicTo(190f, 272f, 208f, 296f, 210f, 330f) }
            path { moveTo(292f, 320f); cubicTo(332f, 310f, 352f, 280f, 346f, 252f); cubicTo(312f, 262f, 294f, 286f, 292f, 320f) }
            path {
                moveTo(214f, 400f); lineTo(286f, 400f); lineTo(276f, 452f); lineTo(224f, 452f); close()
            }
            path { moveTo(214f, 408f); cubicTo(190f, 420f, 180f, 440f, 186f, 458f) }
            path { moveTo(286f, 408f); cubicTo(310f, 420f, 320f, 440f, 314f, 458f) }
        }

        else -> {
            // 防御性占位：方框 + 中心笔触（目录 id 全部已知，不应到达）。
            path {
                moveTo(120f, 120f); lineTo(380f, 120f); lineTo(380f, 380f); lineTo(120f, 380f); close()
            }
            path { moveTo(170f, 330f); cubicTo(220f, 200f, 280f, 200f, 330f, 330f) }
        }
    }
}
