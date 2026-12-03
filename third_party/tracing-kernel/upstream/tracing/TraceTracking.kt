package dev.spacepro.tracing

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Matrix4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.Vector4
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.TrackingState
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDTrackingData
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import dev.spacepro.measure.PlanePatch
import dev.spacepro.measure.SurfaceHit
import dev.spacepro.measure.V3
import dev.spacepro.measure.nearestSurfaceHit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private data class HeadSample(val data: HMDTrackingData, val observedAt: Long)
private data class RoomSurface(val basis: List<V3>, val faces: List<PlanePatch>)
internal data class TraceAim(val point: V3, val right: V3, val up: V3, val normal: V3)
private data class TrackedHit(val hit: SurfaceHit, val reticle: TraceAim)
private val LocalBasis = listOf(V3(0f, 0f, 0f), V3(1f, 0f, 0f), V3(0f, 1f, 0f), V3(0f, 0f, 1f))
// The PICO plane provider is process-wide. Let the previous stage finish stopping it before starting another.
private val planeProviderLock = Mutex()

internal class TraceTracking {
    private var trackedHit by mutableStateOf<TrackedHit?>(null)
    private val target get() = trackedHit?.hit
    val aim get() = trackedHit?.reticle
    private var paper by mutableStateOf(PaperRegistration())
    val marks: List<V3> get() = paper.marks
    val frame: PaperFrame? get() = paper.frame
    var message by mutableStateOf("正在启动平面跟踪")
        private set

    private val room = mutableMapOf<String, RoomSurface>()
    private var faces: List<PlanePatch> = emptyList()
    private var sampledAt: Long? = null
    private var feedbackUntil = 0L

    fun mark(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!isFreshPose(sampledAt, now)) {
            if (sampledAt != null) loseTracking("头部跟踪中断，请重新定位")
            return false
        }
        val hit = target ?: return false
        val next = paper.add(hit)
        paper = next
        if (next.error != null) {
            showFeedback(next.error, now)
            return false
        }
        feedbackUntil = 0L
        message = guidance()
        return true
    }

    fun reset() {
        paper = PaperRegistration()
        feedbackUntil = 0L
        message = if (target == null) "看向纸面或墙面" else guidance()
    }

    private fun guidance(): String = when (marks.size) {
        0 -> "对准左上角并取点"
        1 -> "对准同一平面的右上角"
        2 -> "对准同一平面的左下角"
        else -> "纸面已定位"
    }

    private fun showFeedback(text: String, now: Long = SystemClock.elapsedRealtime()) {
        message = text
        feedbackUntil = now + 1800L
    }

    private fun loseTracking(reason: String) {
        paper = PaperRegistration()
        trackedHit = null
        sampledAt = null
        feedbackUntil = 0L
        message = reason
    }

    suspend fun run() = withContext(Dispatchers.Main.immediate) {
        planeProviderLock.withLock {
            loseTracking("正在启动平面跟踪")
            try {
                collectRoom()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                message = "需要空间数据权限才能定位"
            } catch (_: RuntimeException) {
                message = "空间跟踪暂不可用"
            } catch (_: LinkageError) {
                message = "当前系统未提供空间跟踪"
            } finally {
                room.clear()
                faces = emptyList()
                loseTracking(if (isActive) message else "定位已暂停")
            }
        }
    }

    private suspend fun collectRoom() = coroutineScope {
        val head = HMDTrackingProvider()
        val latest = AtomicReference<HeadSample?>(null)
        val headListener = DataProvider.DataListener<HMDTrackingData> { data ->
            latest.set(HeadSample(data, SystemClock.elapsedRealtime()))
        }
        var updates: Cancellable? = null
        var startedPlanes = false
        var startedHead = false
        var listeningHead = false
        var active = true
        var wasRunning = false
        var snapshot: Job? = null
        var changedDuringSnapshot: MutableSet<String>? = null

        fun loadSnapshot() {
            val changed = mutableSetOf<String>()
            changedDuringSnapshot = changed
            snapshot = launch {
                try {
                    val anchors = withTimeoutOrNull(3500L) { PlaneTrackingManager.loadAllAnchors() }
                    // Let removals and updates received during the snapshot win, including after a restart.
                    if (active && isActive && changedDuringSnapshot === changed && PlaneTrackingManager.state == TrackingState.RUNNING) {
                        anchors?.forEach { if (it.anchorUUID.toString() !in changed) put(it) }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (denied: SecurityException) {
                    throw denied
                } catch (_: RuntimeException) {
                    // Live updates still provide new surfaces if the initial enumeration is unavailable.
                } finally {
                    if (changedDuringSnapshot === changed) changedDuringSnapshot = null
                }
            }
        }

        try {
            updates = PlaneTrackingManager.subscribeAnchorUpdate { update ->
                launch {
                    if (!active || PlaneTrackingManager.state != TrackingState.RUNNING) return@launch
                    val id = update.anchor.anchorUUID.toString()
                    changedDuringSnapshot?.add(id)
                    when (update.event) {
                        AnchorUpdate.Event.REMOVED -> forget(id)
                        AnchorUpdate.Event.ADDED, AnchorUpdate.Event.LOADED, AnchorUpdate.Event.UPDATED -> put(update.anchor)
                        else -> Unit
                    }
                }
            }
            startedPlanes = true
            PlaneTrackingManager.start()
            listeningHead = true
            head.addListener(headListener)
            startedHead = true
            head.start()
            while (isActive) {
                val planeState = PlaneTrackingManager.state
                val running = planeState == TrackingState.RUNNING
                if (running && !wasRunning) {
                    latest.set(null)
                    loadSnapshot()
                } else if (!running && wasRunning) {
                    changedDuringSnapshot = null
                    snapshot?.cancel()
                    latest.set(null)
                    room.clear()
                    faces = emptyList()
                }
                wasRunning = running
                val headReady = head.state == DataProvider.State.STARTED
                if (!headReady) when (head.supportState) {
                    DataProvider.SupportState.WITHOUT_PERMISSION -> throw SecurityException()
                    DataProvider.SupportState.DEVICE_NOT_SUPPORTED -> throw UnsupportedOperationException()
                    else -> Unit
                }
                updateTarget(running, headReady, latest.get())
                delay(50L)
            }
        } finally {
            active = false
            changedDuringSnapshot = null
            snapshot?.cancel()
            updates?.let { runCatching { it.cancel() } }
            if (listeningHead) runCatching { head.removeListener(headListener) }
            if (startedHead) runCatching { head.stop() }
            if (startedPlanes) runCatching { PlaneTrackingManager.stop() }
        }
    }

    private fun updateTarget(planesReady: Boolean, headReady: Boolean, sample: HeadSample?) {
        if (!planesReady) return loseTracking("等待环境平面跟踪")
        val now = SystemClock.elapsedRealtime()
        if (!headReady || sample == null || !isFreshPose(sample.observedAt, now)) {
            return loseTracking("等待头部跟踪，请重新定位")
        }
        val pose = sample.data.hmdPose
        val origin = pose.position.toV3()
        val forward = pose.rotation.rotateVector(Vector3(0f, 0f, -1f)).toV3()
        if (!origin.finite() || !forward.finite() || forward.dot(forward) < 0.0001f) {
            return loseTracking("头部位置不可用，请重新定位")
        }
        sampledAt = sample.observedAt
        val hit = nearestSurfaceHit(origin, forward, faces, 8f)
        trackedHit = hit?.let {
            val right = pose.rotation.rotateVector(Vector3(1f, 0f, 0f)).toV3()
            val up = pose.rotation.rotateVector(Vector3(0f, 1f, 0f)).toV3()
            // The hit and its head-facing basis must disappear together on the next invalid pose.
            if (right.finite() && up.finite()) TrackedHit(it, TraceAim(it.point, right, up, forward * -1f)) else null
        }
        if (now < feedbackUntil) return
        message = when {
            frame != null -> guidance()
            faces.isEmpty() -> "缓慢环顾，让头显识别纸面或墙面"
            target == null -> "看向已识别的纸面或墙面"
            marks.isNotEmpty() && target?.id != paper.anchorId -> "请看回第一点所在的平面"
            else -> guidance()
        }
    }

    private fun invalidate(id: String, reason: String) {
        if (target?.id == id) trackedHit = null
        if (paper.anchorId == id) {
            paper = paper.withoutAnchor(id)
            showFeedback(reason)
        }
    }

    private fun forget(id: String) {
        room.remove(id)
        faces = room.values.flatMap { it.faces }
        invalidate(id, "原平面已丢失，请重新取点")
    }

    private fun put(anchor: PlaneAnchor) {
        val id = anchor.anchorUUID.toString()
        val transform = anchor.transform.toMatrix4()
        val basis = LocalBasis.map { transform.point(it) ?: return forget(id) }
        val vertices = anchor.vertices.map { transform.point(it.toV3()) }
        val indices = anchor.indices
        val triangles = buildList {
            for (i in 0 until indices.size - 2 step 3) {
                val a = vertices.getOrNull(indices[i]) ?: continue
                val b = vertices.getOrNull(indices[i + 1]) ?: continue
                val c = vertices.getOrNull(indices[i + 2]) ?: continue
                if ((b - a).cross(c - a).let { it.dot(it) } > 1e-12f) add(PlanePatch(id, listOf(a, b, c)))
            }
        }
        if (triangles.isEmpty()) return forget(id)
        val previous = room[id]
        // Compare to a fixed baseline so repeated submillimeter refinements cannot accumulate unnoticed.
        val moved = previous != null && surfaceMoved(previous.basis, basis)
        val pending = target
        if (moved || (paper.anchorId == id && marks.any { !coversPoint(it, triangles) })) {
            invalidate(id, "平面位置已更新，请重新取点")
        } else if (pending != null && pending.id == id && !coversPoint(pending.point, triangles)) {
            // A new boundary can exclude a pending hit even when no corner has been placed.
            trackedHit = null
        }
        room[id] = RoomSurface(if (moved || previous == null) basis else previous.basis, triangles)
        faces = room.values.flatMap { it.faces }
    }

}

private fun Vector3.toV3() = V3(x, y, z)

private fun Matrix4.point(point: V3): V3? {
    val v = this * Vector4(point.x, point.y, point.z, 1f)
    if (!v.w.isFinite() || abs(v.w) < 0.000001f) return null
    return V3(v.x / v.w, v.y / v.w, v.z / v.w).takeIf { it.finite() }
}
