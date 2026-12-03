/*
 * Adapted from pico-space-pro-kit examples/tracing-table (MIT)
 * Frozen snapshot: third_party/tracing-kernel/upstream/tracing/TraceScene.kt
 * （`TraceScene` 的 SpatialView 三 AttachmentPanel（paper/controls/reticle）、
 * `TraceStage` ECS 绑定与 close 清理顺序、`paperTransform` 1 mm 抬升 /
 * frame 米制缩放、`reticleTransform` 8 mm/0.12 m 收缩、HUD 相机锚定
 * `(0,-0.31,-1.35)` 与失败回退固定坐标、update 异常 → fail 关 Stage；
 * upstream commit 564f960658dfb8496219bfaf56e196412d5e2b40,
 *  Copyright (c) 2026 Boulea7, MIT License）。
 *
 * 包名 / 状态桥接按 TraceSpace 接线改写：几何值对象用 `core.PaperFrame` /
 * `core.Vec3` / `core.StageLayout`，瞄准样本用适配层 `StageAim`；HUD 内容
 * 由调用方以 Compose 槽传入（生产为 `ui.stage.StageCalibrationContent`
 * 卡片树，JVM 截图测试不经过本 Spatial 宿主）。不引入 `BackHandler`：
 * 返回路由由 `platform.LaunchActivity` 的 OnBackInvokedCallback 统一处理。
 */
package io.github.boulea7.tracespace.spatial.stage

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.AnchorEntity
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.math.Matrix4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Transform
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.spatialhittest.enableSpatialHittestProvider
import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.StageLayout
import io.github.boulea7.tracespace.core.Vec3
import io.github.boulea7.tracespace.ui.stage.StagePaperPanel

private const val PaperId = "tracespace-paper-image"
private const val ControlsId = "tracespace-controls"
private const val ReticleId = "tracespace-open-reticle"

/** 每帧推给 ECS 绑定的纸面绘制参数（等价上游 `TraceArtwork`）。 */
data class StageSceneArt(
    val frame: PaperFrame?,
    val adjustments: Adjustments,
    val bitmap: Bitmap?,
    val bundledId: String?,
    /** 线稿增强遮罩位图（IO 管线产出）；null 时面板按普通五色着色绘制原图。 */
    val enhancedBitmap: Bitmap? = null,
) {
    /** 与上游 `TraceArtwork.drawable` 同一有效性条件（产品参数扩展为 adjustments）。 */
    val drawable: Boolean
        get() {
            val f = frame ?: return false
            val a = adjustments
            val hasArt = bitmap != null && !bitmap.isRecycled || bundledId != null
            return hasArt &&
                f.widthM > 0f && f.heightM > 0f &&
                a.opacity.isFinite() && a.opacity > 0f &&
                a.scale.isFinite() && a.scale > 0f &&
                a.rotationDeg in -180..180 &&
                a.visible
        }
}

/**
 * MR Stage 的 SpatialView 宿主：三个 AttachmentPanel（纸面 / HUD 控制卡 /
 * 3D 开口准星）与 ECS 实体生命周期。所有 PICO 类型只出现在本文件与
 * `PicoStageTrackingSources`；本组合不被 JVM 截图测试直接渲染。
 */
@Composable
fun StageScene(
    art: StageSceneArt,
    aim: StageAim?,
    reticleGuidesEnabled: Boolean,
    onSceneFailure: () -> Unit,
    hud: @Composable () -> Unit,
) {
    val scene = remember { StageEcsScene() }
    val artwork by rememberUpdatedState(art)
    val cursor by rememberUpdatedState(aim)
    val guides by rememberUpdatedState(reticleGuidesEnabled)
    val failure by rememberUpdatedState(onSceneFailure)
    val controls by rememberUpdatedState(hud)
    val paperSize = panelSize(StageLayout.PAPER_PANEL_SIDE_METERS, StageLayout.PAPER_PANEL_SIDE_METERS)
    val reticleSize = panelSize(StageLayout.RETICLE_PANEL_METERS, StageLayout.RETICLE_PANEL_METERS)

    DisposableEffect(scene) { onDispose { scene.close() } }

    SpatialView(
        modifier = Modifier.fillMaxSize(),
        attachments = {
            AttachmentPanel(id = PaperId, size = paperSize) {
                StagePaperPanel(
                    frame = artwork.frame,
                    adjustments = artwork.adjustments,
                    bitmap = artwork.bitmap,
                    bundledId = artwork.bundledId,
                    enhancedBitmap = artwork.enhancedBitmap,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AttachmentPanel(id = ControlsId) {
                controls()
            }
            AttachmentPanel(id = ReticleId, size = reticleSize) {
                val painter = remember { StageReticlePainter() }
                Canvas(Modifier.fillMaxSize().enableSpatialHittestProvider(false)) {
                    drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height) }
                }
            }
        },
        initial = { content, attachments ->
            scene.attach(content)
            scene.update(attachments, artwork, cursor, guides, failure)
        },
        update = { _, attachments ->
            scene.update(attachments, artwork, cursor, guides, failure)
        },
    )
}

/**
 * ECS 绑定与逐帧 placement（上游 `TraceStage` 的逐段移植）。
 *
 * 线程模型：`update` 由 SpatialView 帧回调在主线程调用；内部零 IO、
 * 零大对象分配（Transform / Vector3 由 SDK 构造，与上游一致）。
 */
class StageEcsScene : AutoCloseable {
    private var content: SpatialViewContent? = null
    private var root: Entity? = null
    private var camera: AnchorEntity? = null
    private var paper: Entity? = null
    private var controls: Entity? = null
    private var fixedControls = false
    private var cursor: Entity? = null
    private var failed = false

    fun attach(next: SpatialViewContent) {
        if (content === next) return
        close()
        content = next
    }

    fun update(
        attachments: SpatialViewAttachments,
        art: StageSceneArt,
        aim: StageAim?,
        reticleEnabled: Boolean,
        onFailure: () -> Unit,
    ) {
        val content = content ?: return
        try {
            bindControls(content, attachments)
            if (failed) return
            val parent = root ?: Entity().also {
                root = it
                content.addEntity(it)
            }
            paper = bindWorldPanel(parent, attachments.entity(PaperId), paper)
            cursor = bindWorldPanel(parent, attachments.entity(ReticleId), cursor)
            val frame = art.frame
            paper?.let { sheet ->
                if (art.drawable && frame != null) {
                    // Stage-space coordinates stay authoritative if the containing SpatialView moves.
                    place(parent, sheet, paperTransform(frame))
                    sheet.enabled = true
                } else {
                    sheet.enabled = false
                }
            }
            cursor?.let { marker ->
                // 与上游一致：仅在有待取命中且 frame 尚未建立时显示 3D 准星。
                if (aim != null && frame == null && reticleEnabled) {
                    place(parent, marker, reticleTransform(aim))
                    marker.enabled = true
                } else {
                    marker.enabled = false
                }
            }
        } catch (_: Exception) {
            fail(onFailure)
        } catch (_: LinkageError) {
            fail(onFailure)
        }
    }

    private fun bindWorldPanel(parent: Entity, next: Entity?, previous: Entity?): Entity? {
        if (next?.id == previous?.id) return previous
        previous?.let {
            it.enabled = false
            parent.removeChild(it)
        }
        next?.let {
            it.enabled = false
            check(parent.addChild(it))
        }
        return next
    }

    private fun bindControls(content: SpatialViewContent, attachments: SpatialViewAttachments) {
        val next = attachments.entity(ControlsId) ?: return
        if (next.id == controls?.id) return
        controls?.let { child ->
            if (fixedControls) content.removeEntity(child) else camera?.removeChild(child)
        }
        val offset = Vector3(0f, -0.31f, -1.35f)
        val cameraAttached = try {
            val anchor = camera ?: AnchorEntity(AnchorTarget.createCameraTarget()).also {
                camera = it
                requireNotNull(it.components[AnchorComponent::class.java]).positionOffset = offset
                content.addEntity(it)
            }
            anchor.addChild(next)
        } catch (_: Exception) {
            false
        } catch (_: LinkageError) {
            false
        }
        fixedControls = !cameraAttached
        if (fixedControls) {
            // Preserve the exit button at the initial viewing position when a camera anchor is unavailable.
            content.addEntity(next)
            requireNotNull(next.components[TransformComponent::class.java]).position = offset
        }
        controls = next
    }

    private fun place(parent: Entity, entity: Entity, stageTransform: Transform) {
        val local = parent.convertTransformFrom(stageTransform, null)
        requireNotNull(entity.components[TransformComponent::class.java]).apply {
            position = local.position
            quaternion = local.quaternion
            scaleVector = local.scale
        }
    }

    private fun fail(onFailure: () -> Unit) {
        if (failed) return
        failed = true
        runCatching { paper?.enabled = false }
        runCatching { cursor?.enabled = false }
        onFailure()
    }

    override fun close() {
        // SpatialView owns the compositions and their entities. Detach them before destroying their parents.
        listOfNotNull(paper, cursor).forEach { child ->
            runCatching { child.enabled = false }
            runCatching { root?.removeChild(child) }
        }
        controls?.let { child ->
            runCatching { if (fixedControls) content?.removeEntity(child) else camera?.removeChild(child) }
        }
        listOfNotNull(root, camera).forEach { parent ->
            runCatching { content?.removeEntity(parent) }
            runCatching { parent.destroy(recursively = false) }
        }
        cursor = null
        paper = null
        controls = null
        camera = null
        root = null
        content = null
        fixedControls = false
        failed = false
    }
}

/** `core.PaperFrame` → 上游同构的 PICO [Transform]（1 mm 抬升 + frame/0.5 m 缩放）。 */
private fun paperTransform(frame: PaperFrame): Transform {
    val placement = StageLayout.paperPlacement(frame)
    return Transform(
        Vector3(placement.position.x, placement.position.y, placement.position.z),
        stageRotation(placement.right, placement.up, placement.normal),
        Vector3(placement.scaleX, placement.scaleY, 1f),
    )
}

/** `StageAim` → 准星 [Transform]：命中点 + 头基朝向（法线取 -headForward 朝向头显）+ 8 mm/0.12 m 收缩。 */
private fun reticleTransform(aim: StageAim): Transform {
    val towardHead = aim.pose.forward * -1f
    val placement = StageLayout.reticlePlacement(
        point = aim.point,
        right = aim.pose.right,
        up = aim.pose.up,
        normalTowardHead = towardHead,
    )
    return Transform(
        Vector3(placement.position.x, placement.position.y, placement.position.z),
        stageRotation(placement.right, placement.up, placement.normal),
        Vector3(placement.scale, placement.scale, 1f),
    )
}

/** 与上游 `stageRotation` 相同的列基矩阵 → 四元数（参数按行传入列向量分量）。 */
private fun stageRotation(r: Vec3, u: Vec3, n: Vec3): Quat = Matrix4(
    r.x, u.x, n.x, 0f,
    r.y, u.y, n.y, 0f,
    r.z, u.z, n.z, 0f,
    0f, 0f, 0f, 1f,
).rotation
