package dev.spacepro.tracing

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import dev.spacepro.measure.V3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PaperId = "tracing-paper-image"
private const val ControlsId = "tracing-controls"
private const val ReticleId = "tracing-open-reticle"
private const val PanelSideMeters = 0.5f

@Composable
internal fun TraceScene(
    bitmap: Bitmap?,
    frame: PaperFrame?,
    target: TraceAim?,
    opacity: Float,
    scale: Float,
    rotationDegrees: Float,
    visible: Boolean,
    onSceneFailure: () -> Unit,
    exitStage: () -> Unit,
    hud: @Composable (onClose: () -> Unit) -> Unit,
) {
    val scene = remember { TraceStage() }
    val artwork by rememberUpdatedState(TraceArtwork(bitmap, frame, opacity, scale, rotationDegrees, visible))
    val cursor by rememberUpdatedState(target)
    val failure by rememberUpdatedState(onSceneFailure)
    val onClose by rememberUpdatedState(exitStage)
    val controls by rememberUpdatedState(hud)
    val paperSize = panelSize(PanelSideMeters, PanelSideMeters)
    val reticleSize = panelSize(ReticlePanelMeters, ReticlePanelMeters)
    DisposableEffect(scene) { onDispose { scene.close() } }
    SpatialView(
        modifier = Modifier.fillMaxSize(),
        attachments = {
            AttachmentPanel(id = PaperId, size = paperSize) {
                StageBack(onClose)
                PaperImage(artwork)
            }
            AttachmentPanel(id = ControlsId) {
                StageBack(onClose)
                controls(onClose)
            }
            AttachmentPanel(id = ReticleId, size = reticleSize) {
                StageBack(onClose)
                val painter = remember { TraceReticlePainter() }
                Canvas(Modifier.fillMaxSize().enableSpatialHittestProvider(false)) {
                    drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height) }
                }
            }
        },
        initial = { content, attachments ->
            scene.attach(content)
            scene.update(attachments, artwork, cursor, failure)
        },
        update = { _, attachments -> scene.update(attachments, artwork, cursor, failure) },
    )
}

@Composable
private fun StageBack(onClose: () -> Unit) {
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(onBack = onClose)
}

private data class TraceArtwork(
    val bitmap: Bitmap?,
    val frame: PaperFrame?,
    val opacity: Float,
    val scale: Float,
    val degrees: Float,
    val visible: Boolean,
) {
    val drawable: Boolean get() = visible && bitmap != null && !bitmap.isRecycled &&
        frame != null && frame.width > 0f && frame.height > 0f &&
        opacity.isFinite() && opacity > 0f && scale.isFinite() && scale > 0f && degrees.isFinite()
}

@Composable
private fun PaperImage(art: TraceArtwork) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val destination = remember { RectF() }
    Canvas(Modifier.fillMaxSize()) {
        val bitmap = art.bitmap ?: return@Canvas
        val frame = art.frame ?: return@Canvas
        if (!art.drawable) return@Canvas
        // Work in paper meters so a turn on a rectangular sheet preserves the image's aspect ratio.
        val metersPerPixel = fittedPixelMeters(bitmap.width, bitmap.height, frame.width, frame.height, art.degrees) * art.scale
        val halfWidth = bitmap.width * metersPerPixel * 0.5f
        val halfHeight = bitmap.height * metersPerPixel * 0.5f
        destination.set(-halfWidth, -halfHeight, halfWidth, halfHeight)
        paint.alpha = (255f * art.opacity.coerceIn(0f, 1f)).roundToInt()
        drawIntoCanvas { surface ->
            val canvas = surface.nativeCanvas
            val saved = canvas.save()
            try {
                canvas.clipRect(0f, 0f, size.width, size.height)
                canvas.translate(size.width * 0.5f, size.height * 0.5f)
                canvas.scale(size.width / frame.width, size.height / frame.height)
                canvas.rotate(art.degrees % 360f)
                // A null source rect keeps Android's top-left bitmap origin and ignores density metadata.
                canvas.drawBitmap(bitmap, null, destination, paint)
            } finally {
                canvas.restoreToCount(saved)
            }
        }
    }
}

private class TraceStage : AutoCloseable {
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

    fun update(attachments: SpatialViewAttachments, art: TraceArtwork, aim: TraceAim?, onFailure: () -> Unit) {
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
                if (aim != null && frame == null) {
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

internal fun fittedPixelMeters(width: Int, height: Int, paperWidth: Float, paperHeight: Float, degrees: Float): Float {
    val radians = Math.toRadians((degrees % 360f).toDouble())
    val c = abs(cos(radians)).toFloat()
    val s = abs(sin(radians)).toFloat()
    return min(paperWidth / (c * width + s * height), paperHeight / (s * width + c * height))
}

internal fun paperTransform(frame: PaperFrame): Transform {
    val n = frame.normal
    val center = frame.center
    // The transparent attachment has zero model thickness. Lift its face 1 mm off the measured surface.
    val position = Vector3(center.x + n.x * 0.001f, center.y + n.y * 0.001f, center.z + n.z * 0.001f)
    return Transform(position, stageRotation(frame.right, frame.up, n),
        Vector3(frame.width / PanelSideMeters, frame.height / PanelSideMeters, 1f))
}

internal fun reticleTransform(aim: TraceAim): Transform {
    val hit = aim.point
    // Draw on a larger backing surface, then shrink uniformly so all four ticks stay sharp on the 8 mm target.
    val ratio = ReticleSideMeters / ReticlePanelMeters
    return Transform(Vector3(hit.x, hit.y, hit.z), stageRotation(aim.right, aim.up, aim.normal),
        Vector3(ratio, ratio, 1f))
}

private fun stageRotation(r: V3, u: V3, n: V3): Quat = Matrix4(
    r.x, u.x, n.x, 0f,
    r.y, u.y, n.y, 0f,
    r.z, u.z, n.z, 0f,
    0f, 0f, 0f, 1f,
).rotation
