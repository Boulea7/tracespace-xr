package io.github.boulea7.tracespace.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.github.boulea7.tracespace.tokens.TraceTokens

/**
 * TraceSpace 自绘线性图标（SPEC §4：禁止 emoji 当图标；PICO 图标集缺少
 * globe / close / 窗口 / 锁 / 眼睛等语义图标，按 Glass v1 规范自绘 24 dp
 * 线性矢量，描边 1.8–2 dp、圆角端点）。
 *
 * 矢量描边色占位为 [TraceTokens.Ink1]；调用方经 `Icon(tint = …)` 着色，
 * tint 会覆盖矢量描边色（与 WordSpace WsIcons 同一已验证用法）。
 */
object TraceIcons {

    private fun builder(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        lineWidth: Float = 1.9f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(TraceTokens.Ink1),
            strokeLineWidth = lineWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    /** 地球：语言切换。 */
    val Globe: ImageVector by lazy {
        builder("TraceGlobe") {
            strokePath {
                moveTo(3.2f, 12f)
                arcTo(8.8f, 8.8f, 0f, false, true, 20.8f, 12f)
                arcTo(8.8f, 8.8f, 0f, false, true, 3.2f, 12f)
                close()
                moveTo(12f, 3.2f)
                arcTo(4.1f, 8.8f, 0f, false, true, 12f, 20.8f)
                arcTo(4.1f, 8.8f, 0f, false, true, 12f, 3.2f)
                close()
                moveTo(3.6f, 12f)
                lineTo(20.4f, 12f)
            }
        }
    }

    /** 关闭 X。 */
    val Close: ImageVector by lazy {
        builder("TraceClose") {
            strokePath(lineWidth = 2f) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    /** 返回箭头（左）。 */
    val Back: ImageVector by lazy {
        builder("TraceBack") {
            strokePath(lineWidth = 2f) {
                moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
                moveTo(8.5f, 12f); lineTo(20f, 12f)
            }
        }
    }

    /** 盾牌（隐私政策 / 数据说明）。 */
    val Shield: ImageVector by lazy {
        builder("TraceShield") {
            strokePath(lineWidth = 1.9f) {
                moveTo(12f, 3f)
                lineTo(19f, 5.6f)
                lineTo(19f, 11.2f)
                curveTo(19f, 15.4f, 16.2f, 18.6f, 12f, 20.6f)
                curveTo(7.8f, 18.6f, 5f, 15.4f, 5f, 11.2f)
                lineTo(5f, 5.6f)
                close()
                moveTo(8.6f, 12f)
                lineTo(11f, 14.4f)
                lineTo(15.6f, 9.6f)
            }
        }
    }

    /** 独立窗口 / 控制台。 */
    val Console: ImageVector by lazy {
        builder("TraceConsole") {
            strokePath {
                moveTo(3.5f, 5.5f)
                lineTo(14.5f, 5.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 16f, 7f)
                lineTo(16f, 17f)
                arcTo(1.5f, 1.5f, 0f, false, true, 14.5f, 18.5f)
                lineTo(3.5f, 18.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 2f, 17f)
                lineTo(2f, 7f)
                arcTo(1.5f, 1.5f, 0f, false, true, 3.5f, 5.5f)
                close()
                moveTo(2f, 9.5f); lineTo(16f, 9.5f)
                moveTo(19.5f, 8f)
                lineTo(21f, 8f)
                arcTo(1f, 1f, 0f, false, true, 22f, 9f)
                lineTo(22f, 18f)
                arcTo(1f, 1f, 0f, false, true, 21f, 19f)
                lineTo(17.5f, 19f)
            }
        }
    }

    /** 图片 / 选图。 */
    val Image: ImageVector by lazy {
        builder("TraceImage") {
            strokePath {
                moveTo(4f, 4.5f)
                lineTo(20f, 4.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 21.5f, 6f)
                lineTo(21.5f, 18f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 19.5f)
                lineTo(4f, 19.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 2.5f, 18f)
                lineTo(2.5f, 6f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 4.5f)
                close()
                moveTo(8.2f, 9.2f)
                arcTo(1.5f, 1.5f, 0f, false, true, 11.2f, 9.2f)
                arcTo(1.5f, 1.5f, 0f, false, true, 8.2f, 9.2f)
                close()
                moveTo(2.8f, 17.5f)
                lineTo(9.5f, 11f)
                lineTo(13f, 14.5f)
                lineTo(15.5f, 12f)
                lineTo(21.2f, 17.8f)
            }
        }
    }

    /** 收件箱 / GazeDrop。 */
    val Inbox: ImageVector by lazy {
        builder("TraceInbox") {
            strokePath {
                moveTo(3f, 13f)
                lineTo(5.2f, 5.8f)
                arcTo(1.5f, 1.5f, 0f, false, true, 6.6f, 4.8f)
                lineTo(17.4f, 4.8f)
                arcTo(1.5f, 1.5f, 0f, false, true, 18.8f, 5.8f)
                lineTo(21f, 13f)
                lineTo(21f, 18f)
                arcTo(1.5f, 1.5f, 0f, false, true, 19.5f, 19.5f)
                lineTo(4.5f, 19.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 3f, 18f)
                close()
                moveTo(3f, 13f)
                lineTo(8f, 13f)
                arcTo(2.5f, 2.5f, 0f, false, true, 10.5f, 15.5f)
                lineTo(13.5f, 15.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 16f, 13f)
                lineTo(21f, 13f)
                moveTo(12f, 7f); lineTo(12f, 12.5f)
                moveTo(9.6f, 10.2f); lineTo(12f, 12.6f); lineTo(14.4f, 10.2f)
            }
        }
    }

    /** 四角标定框 / 校准页。 */
    val FrameCorners: ImageVector by lazy {
        builder("TraceFrameCorners") {
            strokePath(lineWidth = 2f) {
                moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
                moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
                moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
                moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
                moveTo(12f, 10.2f)
                arcTo(1.8f, 1.8f, 0f, false, true, 12f, 13.8f)
                arcTo(1.8f, 1.8f, 0f, false, true, 12f, 10.2f)
                close()
            }
        }
    }

    /** 锁定。 */
    val Lock: ImageVector by lazy {
        builder("TraceLock") {
            strokePath {
                moveTo(5.5f, 10.5f)
                lineTo(18.5f, 10.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 12f)
                lineTo(20f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 20.5f)
                lineTo(5.5f, 20.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 19f)
                lineTo(4f, 12f)
                arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 10.5f)
                close()
                moveTo(7.5f, 10.5f)
                lineTo(7.5f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 16.5f, 7.5f)
                lineTo(16.5f, 10.5f)
                moveTo(12f, 14.2f); lineTo(12f, 16.8f)
            }
        }
    }

    /** 解锁。 */
    val LockOpen: ImageVector by lazy {
        builder("TraceLockOpen") {
            strokePath {
                moveTo(5.5f, 10.5f)
                lineTo(18.5f, 10.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20f, 12f)
                lineTo(20f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 20.5f)
                lineTo(5.5f, 20.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4f, 19f)
                lineTo(4f, 12f)
                arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 10.5f)
                close()
                moveTo(7.5f, 10.5f)
                lineTo(7.5f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 16.2f, 5.6f)
                moveTo(12f, 14.2f); lineTo(12f, 16.8f)
            }
        }
    }

    /** 眼睛（显示参考）。 */
    val Eye: ImageVector by lazy {
        builder("TraceEye") {
            strokePath {
                moveTo(2.5f, 12f)
                curveTo(5.5f, 6.5f, 8.7f, 4.5f, 12f, 4.5f)
                curveTo(15.3f, 4.5f, 18.5f, 6.5f, 21.5f, 12f)
                curveTo(18.5f, 17.5f, 15.3f, 19.5f, 12f, 19.5f)
                curveTo(8.7f, 19.5f, 5.5f, 17.5f, 2.5f, 12f)
                close()
                moveTo(12f, 9f)
                arcTo(3f, 3f, 0f, false, true, 12f, 15f)
                arcTo(3f, 3f, 0f, false, true, 12f, 9f)
                close()
            }
        }
    }

    /** 闭眼（隐藏参考）。 */
    val EyeOff: ImageVector by lazy {
        builder("TraceEyeOff") {
            strokePath {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(10.6f, 5.1f)
                curveTo(11.1f, 5f, 11.5f, 4.9f, 12f, 4.9f)
                curveTo(15.3f, 4.9f, 18.5f, 6.9f, 21.5f, 12f)
                curveTo(20.6f, 13.6f, 19.5f, 14.9f, 18.2f, 15.9f)
                moveTo(6.2f, 6.9f)
                curveTo(4.7f, 8.2f, 3.5f, 10f, 2.5f, 12f)
                curveTo(5.5f, 17.5f, 8.7f, 19.5f, 12f, 19.5f)
                curveTo(13.6f, 19.5f, 15.1f, 19f, 16.5f, 18.2f)
                moveTo(9.9f, 9.9f)
                arcTo(3f, 3f, 0f, false, false, 14.1f, 14.1f)
            }
        }
    }

    /** 重新标定（环形箭头）。 */
    val Refresh: ImageVector by lazy {
        builder("TraceRefresh") {
            strokePath {
                moveTo(20f, 12f)
                arcTo(8f, 8f, 0f, false, true, 6.4f, 17.6f)
                moveTo(4f, 12f)
                arcTo(8f, 8f, 0f, false, true, 17.6f, 6.4f)
                moveTo(20f, 4f); lineTo(20f, 9f); lineTo(15f, 9f)
                moveTo(4f, 20f); lineTo(4f, 15f); lineTo(9f, 15f)
            }
        }
    }

    /** 勾选。 */
    val Check: ImageVector by lazy {
        builder("TraceCheck") {
            strokePath(lineWidth = 2.2f) {
                moveTo(4.5f, 12.5f); lineTo(10f, 18f); lineTo(19.5f, 6.5f)
            }
        }
    }

    /** 垃圾桶（移除导入图）。 */
    val Trash: ImageVector by lazy {
        builder("TraceTrash") {
            strokePath {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(9f, 7f)
                lineTo(9f, 5f)
                arcTo(1f, 1f, 0f, false, true, 10f, 4f)
                lineTo(14f, 4f)
                arcTo(1f, 1f, 0f, false, true, 15f, 5f)
                lineTo(15f, 7f)
                moveTo(6.5f, 7f)
                lineTo(7.3f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 8.8f, 20.4f)
                lineTo(15.2f, 20.4f)
                arcTo(1.5f, 1.5f, 0f, false, true, 16.7f, 19f)
                lineTo(17.5f, 7f)
                moveTo(10f, 11f); lineTo(10f, 17f)
                moveTo(14f, 11f); lineTo(14f, 17f)
            }
        }
    }

    /** 分享 / 导出。 */
    val Share: ImageVector by lazy {
        builder("TraceShare") {
            strokePath {
                moveTo(12f, 15f); lineTo(12f, 4f)
                moveTo(8.2f, 7.8f); lineTo(12f, 4f); lineTo(15.8f, 7.8f)
                moveTo(5f, 13f)
                lineTo(5f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 19f, 19f)
                lineTo(19f, 13f)
            }
        }
    }

    /** 减号（旋转 / 步进 −；与滑块行旧私有矢量同几何）。 */
    val Minus: ImageVector by lazy {
        builder("TraceMinus") {
            strokePath(lineWidth = 2.2f) {
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    /** 加号（旋转 / 步进 ＋；与滑块行旧私有矢量同几何）。 */
    val Plus: ImageVector by lazy {
        builder("TracePlus") {
            strokePath(lineWidth = 2.2f) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }
}
