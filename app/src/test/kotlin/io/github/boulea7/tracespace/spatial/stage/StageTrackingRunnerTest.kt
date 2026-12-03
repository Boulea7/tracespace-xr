package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.core.Vec3
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StageTrackingRunner] 适配编排测试：PICO 类型全部隔离在
 * [StagePlaneSource] / [StageHeadSource] 薄接口后，用假实现 + 假时钟驱动
 * 50 ms 评估、新鲜度、支持态异常、事件分发与完整订阅 / 释放生命周期。
 */
class StageTrackingRunnerTest {

    private class FakeClock(var now: Long = 1_000_000L) : Clock {
        override fun nowMillis(): Long = now
    }

    private class FakePlaneSource(
        var stateValue: StagePlaneState = StagePlaneState.RUNNING,
    ) : StagePlaneSource {
        override val state: StagePlaneState get() = stateValue

        val subscriptions = mutableListOf<(StagePlaneUpdate) -> Unit>()
        var subscriptionCancelled = false
        var startCount = 0
        var stopCount = 0
        var loadAllResult: List<StageAnchorData> = emptyList()
        var loadAllCalls = 0

        override fun subscribe(onUpdate: (StagePlaneUpdate) -> Unit): StageSubscription {
            subscriptions += onUpdate
            return StageSubscription { subscriptionCancelled = true }
        }

        override fun start() {
            startCount++
        }

        override fun stop() {
            stopCount++
        }

        override suspend fun loadAllAnchors(): List<StageAnchorData> {
            loadAllCalls++
            return loadAllResult
        }

        fun emit(update: StagePlaneUpdate) {
            subscriptions.forEach { it(update) }
        }
    }

    private class FakeHeadSource(
        var stateValue: StageHeadState = StageHeadState.STARTED,
        var supportValue: StageHeadSupport = StageHeadSupport.SUPPORTED,
    ) : StageHeadSource {
        override val state: StageHeadState get() = stateValue
        override val supportState: StageHeadSupport get() = supportValue

        val listeners = mutableListOf<(StageHeadPose) -> Unit>()
        val removedListeners = mutableListOf<(StageHeadPose) -> Unit>()
        var startCount = 0
        var stopCount = 0

        override fun addListener(onPose: (StageHeadPose) -> Unit) {
            listeners += onPose
        }

        override fun removeListener(onPose: (StageHeadPose) -> Unit) {
            listeners.remove(onPose)
            removedListeners += onPose
        }

        override fun start() {
            startCount++
        }

        override fun stop() {
            stopCount++
        }

        fun emitPose(pose: StageHeadPose) {
            listeners.forEach { it(pose) }
        }
    }

    private fun horizontalSquare(id: String = "p1"): StageAnchorData {
        val vertices = listOf(
            Vec3(0f, 0f, 0f),
            Vec3(1f, 0f, 0f),
            Vec3(1f, 0f, 1f),
            Vec3(0f, 0f, 1f),
        )
        val basis = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)
        return StageAnchorData(id = id, basis = basis, vertices = vertices, indices = listOf(0, 1, 2, 0, 2, 3))
    }

    private fun downwardPose(): StageHeadPose = StageHeadPose(
        origin = Vec3(0.5f, 1.5f, 0.5f),
        forward = Vec3(0f, -1f, 0f),
        right = Vec3.X,
        up = Vec3.Y,
    )

    private fun newRunner(
        planes: FakePlaneSource = FakePlaneSource(),
        head: FakeHeadSource = FakeHeadSource(),
        clock: FakeClock = FakeClock(10_000L),
        events: MutableList<StageTrackingEvent> = mutableListOf(),
    ): Triple<StageTrackingRunner, FakePlaneSource, FakeHeadSource> {
        val runner = StageTrackingRunner(
            planes = planes,
            head = head,
            clock = clock,
            eventSink = { events.add(it) },
        )
        return Triple(runner, planes, head)
    }

    @Test
    fun freshPoseAndSurfaceProducesAimWithCoreTypes() {
        val events = mutableListOf<StageTrackingEvent>()
        val (runner, _, _) = newRunner(events = events)
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))
        runner.onHeadPose(downwardPose(), observedAtMs = 10_000L)

        val snapshot = runner.evaluateTick(nowMs = 10_000L)

        assertEquals(StageTrackingPhase.TRACKING, snapshot.phase)
        assertNotNull(snapshot.aim)
        val aim = snapshot.aim!!
        assertEquals("p1", aim.anchorId)
        assertEquals(0.5f, aim.point.x, 1e-5f)
        assertEquals(0f, aim.point.y, 1e-5f)
        assertEquals(0.5f, aim.point.z, 1e-5f)
        assertEquals(1.5f, aim.distanceM, 1e-5f)
        assertEquals(10_000L, aim.observedPoseAtMs)
        assertEquals(1, snapshot.planeCount)
        assertEquals(2, snapshot.triangleCount)
        assertTrue(events.isEmpty())
    }

    @Test
    fun stalePoseBeyond300MsMovesToWaitHeadAndClearsAim() {
        val (runner, _, _) = newRunner()
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))
        runner.onHeadPose(downwardPose(), observedAtMs = 10_000L)
        runner.evaluateTick(nowMs = 10_000L)
        assertNotNull(runner.snapshot.aim)

        val snapshot = runner.evaluateTick(nowMs = 10_400L)

        assertEquals(StageTrackingPhase.WAIT_HEAD, snapshot.phase)
        assertNull(snapshot.aim)
        assertNull(runner.snapshot.aim)
        assertEquals(10_000L, snapshot.lastPoseAtMs)
    }

    @Test
    fun missingHeadSampleWaitsForHead() {
        val (runner, _, _) = newRunner()
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))
        val snapshot = runner.evaluateTick(nowMs = 1_000L)
        assertEquals(StageTrackingPhase.WAIT_HEAD, snapshot.phase)
        assertNull(snapshot.aim)
    }

    @Test
    fun planeNotRunningWaitsForPlanes() {
        val planes = FakePlaneSource(stateValue = StagePlaneState.NOT_RUNNING)
        val (runner, _, _) = newRunner(planes = planes)
        val snapshot = runner.evaluateTick(nowMs = 1_000L)
        assertEquals(StageTrackingPhase.WAIT_PLANES, snapshot.phase)
        assertNull(snapshot.aim)
    }

    @Test
    fun withoutPermissionSupportThrowsSecurityException() {
        val head = FakeHeadSource(
            stateValue = StageHeadState.NOT_STARTED,
            supportValue = StageHeadSupport.WITHOUT_PERMISSION,
        )
        val (runner, _, _) = newRunner(head = head)
        assertThrows(SecurityException::class.java) { runner.evaluateTick(nowMs = 1_000L) }
    }

    @Test
    fun deviceNotSupportedThrowsUnsupportedOperationException() {
        val head = FakeHeadSource(
            stateValue = StageHeadState.NOT_STARTED,
            supportValue = StageHeadSupport.DEVICE_NOT_SUPPORTED,
        )
        val (runner, _, _) = newRunner(head = head)
        assertThrows(UnsupportedOperationException::class.java) {
            runner.evaluateTick(nowMs = 1_000L)
        }
    }

    @Test
    fun removedAnchorEmitsEventAndClearsMatchingAim() {
        val events = mutableListOf<StageTrackingEvent>()
        val (runner, _, _) = newRunner(events = events)
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))
        runner.onHeadPose(downwardPose(), observedAtMs = 10_000L)
        runner.evaluateTick(nowMs = 10_000L)
        assertNotNull(runner.snapshot.aim)

        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.REMOVED, "p1"))

        assertEquals(StageTrackingEvent.AnchorRemoved("p1"), events.single())
        assertNull(runner.snapshot.aim)
        assertEquals(0, runner.snapshot.planeCount)
    }

    @Test
    fun movedAnchorWithCalibrationContextEmitsAnchorMoved() {
        val events = mutableListOf<StageTrackingEvent>()
        val (runner, _, _) = newRunner(events = events)
        runner.calibrationContext = StageCalibrationContext(anchorId = "p1", marks = emptyList())
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))

        val movedBasis = horizontalSquare().copy(
            basis = listOf(
                Vec3(0.002f, 0f, 0f),
                Vec3(1.002f, 0f, 0f),
                Vec3(0.002f, 1f, 0f),
                Vec3(0.002f, 0f, 1f),
            ),
        )
        runner.onPlaneUpdate(StagePlaneUpdate(StagePlaneEvent.UPDATED, "p1", movedBasis))

        assertTrue(events.any { it is StageTrackingEvent.AnchorMoved && it.anchorId == "p1" })
    }

    @Test
    fun lifecycleSubscribesProducesAimAndReleasesAllProvidersOnCancel() = runBlocking {
        val clock = FakeClock(20_000L)
        val planes = FakePlaneSource()
        val head = FakeHeadSource()
        val runner = StageTrackingRunner(
            planes = planes,
            head = head,
            clock = clock,
            tickIntervalMs = 5L,
        )

        val job = runner.start(this)
        try {
            withTimeout(2_000L) {
                while (planes.subscriptions.isEmpty() || head.listeners.isEmpty()) delay(10L)
            }
            assertEquals(1, planes.startCount)
            assertEquals(1, head.startCount)

            // 等首个 tick 跑完（active=true、循环已建立）再注入更新。
            withTimeout(2_000L) {
                while (runner.snapshot.phase == StageTrackingPhase.STARTING) delay(10L)
            }

            planes.emit(StagePlaneUpdate(StagePlaneEvent.ADDED, "p1", horizontalSquare()))
            head.emitPose(downwardPose())

            withTimeout(2_000L) {
                while (runner.snapshot.aim == null) delay(10L)
            }
            assertEquals("p1", runner.snapshot.aim!!.anchorId)
            // 首个 RUNNING 边沿触发过一次 3.5 s 快照（假源立即返回空列表）。
            assertTrue(planes.loadAllCalls >= 1)
        } finally {
            job.cancel()
            job.join()
        }

        assertTrue(planes.subscriptionCancelled)
        assertEquals(1, planes.stopCount)
        assertEquals(1, head.stopCount)
        assertTrue(head.removedListeners.isNotEmpty())
    }
}
