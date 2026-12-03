package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.Vec3
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [TraceStageRuntime] 的 profile 闭环编排测试（docs/RUNTIME_WIRING.md §2/§4）：
 * 用假平面 / 头源 + 固定时钟驱动真实 50 ms 轮询与快照合并，验证
 * 1) 三点完成后把 anchor basis / 局部 marks / adjustments 存入 Controller
 *    profile（内存镜像，无容器 → 不落盘但映射完整）；
 * 2) 第二次 Stage 进入用同一 profile + 当前房间表面自动 RESTORED 并套用
 *    保存的 adjustments；
 * 3) 恢复后锚点 basis 移动 >1 mm → INVALID(ANCHOR_MOVED) 且 profile 标记
 *    invalidated（下次不自动恢复）；
 * 4) 无关 anchor 的事件不影响当前标定闭环（对齐上游 invalidate 过滤）。
 */
class TraceStageRuntimeProfileTest {

    private class FakeClock(var now: Long = 10_000L) : Clock {
        override fun nowMillis(): Long = now
    }

    private class FakePlaneSource(
        var stateValue: StagePlaneState = StagePlaneState.RUNNING,
        var loadAllResult: List<StageAnchorData> = emptyList(),
    ) : StagePlaneSource {
        override val state: StagePlaneState get() = stateValue
        val subscriptions = mutableListOf<(StagePlaneUpdate) -> Unit>()
        var subscriptionCancelled = false

        override fun subscribe(onUpdate: (StagePlaneUpdate) -> Unit): StageSubscription {
            subscriptions += onUpdate
            return StageSubscription { subscriptionCancelled = true }
        }

        override fun start() {}
        override fun stop() {}
        override suspend fun loadAllAnchors(): List<StageAnchorData> = loadAllResult

        fun emit(update: StagePlaneUpdate) {
            subscriptions.forEach { it(update) }
        }
    }

    private class FakeHeadSource : StageHeadSource {
        override val state: StageHeadState = StageHeadState.STARTED
        override val supportState: StageHeadSupport = StageHeadSupport.SUPPORTED
        val listeners = mutableListOf<(StageHeadPose) -> Unit>()

        override fun addListener(onPose: (StageHeadPose) -> Unit) {
            listeners += onPose
        }

        override fun removeListener(onPose: (StageHeadPose) -> Unit) {
            listeners.remove(onPose)
        }

        override fun start() {}
        override fun stop() {}

        fun emitPose(pose: StageHeadPose) {
            listeners.forEach { it(pose) }
        }
    }

    /** XZ 平面（y=0）1 m 方形双三角形，与 StageTrackingRunnerTest 同构。 */
    private fun quad(id: String = "p1", basis: List<Vec3> = IDENTITY_BASIS): StageAnchorData =
        StageAnchorData(
            id = id,
            basis = basis,
            vertices = listOf(
                Vec3(0f, 0f, 0f),
                Vec3(1f, 0f, 0f),
                Vec3(1f, 0f, 1f),
                Vec3(0f, 0f, 1f),
            ),
            indices = listOf(0, 1, 2, 0, 2, 3),
        )

    // 落在 quad 内的直角三点（XZ 平面）：宽 0.21 m（+X），高 0.297 m（+Z）。
    private val m0 = Vec3(0.10f, 0f, 0.10f)
    private val m1 = Vec3(0.31f, 0f, 0.10f)
    private val m2 = Vec3(0.10f, 0f, 0.397f)

    /** 头在目标点正上方 1 m、垂直向下，8 m 射线命中该点。 */
    private fun downwardPoseAt(target: Vec3): StageHeadPose = StageHeadPose(
        origin = Vec3(target.x, 1f, target.z),
        forward = Vec3(0f, -1f, 0f),
        right = Vec3.X,
        up = Vec3.Y,
    )

    private suspend fun waitUntil(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!condition()) delay(10L)
        }
    }

    private fun approx(a: Vec3?, b: Vec3): Boolean =
        a != null && kotlin.math.abs(a.x - b.x) < 1e-4f &&
            kotlin.math.abs(a.y - b.y) < 1e-4f &&
            kotlin.math.abs(a.z - b.z) < 1e-4f

    @Test
    fun saveRestoreAndStrictInvalidationLoop() = runBlocking {
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        // 标定前在 W2 调好墨色与透明度；profile 必须保存并在恢复时套用。
        controller.setInk(InkColor.JADE)
        controller.setOpacityPercent(40)
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        // 第一次进入 Stage（生产路径由 TraceActions.launchStage 在打开成功后触发）。
        controller.onStageOpened()

        // ---- 第一次 Stage 进入：三点标定 → profile 保存 ----
        val planes1 = FakePlaneSource(loadAllResult = listOf(quad()))
        val head1 = FakeHeadSource()
        val runtime1 = TraceStageRuntime(controller, clock) { planes1 to head1 }
        runtime1.start(this)
        try {
            waitUntil { planes1.subscriptions.isNotEmpty() && head1.listeners.isNotEmpty() }

            head1.emitPose(downwardPoseAt(m0))
            waitUntil { approx(runtime1.ui.value.aim?.point, m0) }
            runtime1.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)

            head1.emitPose(downwardPoseAt(m1))
            waitUntil { approx(runtime1.ui.value.aim?.point, m1) }
            runtime1.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_BL, controller.value.calibrationStep)

            head1.emitPose(downwardPoseAt(m2))
            waitUntil { approx(runtime1.ui.value.aim?.point, m2) }
            runtime1.markCorner(clock.nowMillis())

            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }
            val saved = controller.profileFor(referenceId)
            assertNotNull(saved)
            saved!!
            assertEquals("p1", saved.anchorUuid)
            assertEquals(3, saved.localMarks.size)
            assertEquals(m0, saved.localMarks[0])
            assertEquals(m1, saved.localMarks[1])
            assertEquals(m2, saved.localMarks[2])
            assertEquals(0.21f, saved.frameWidthM, 1e-6f)
            assertEquals(0.297f, saved.frameHeightM, 1e-6f)
            assertEquals(InkColor.JADE, saved.adjustments.ink)
            assertEquals(0.4f, saved.adjustments.opacity, 1e-6f)
            assertTrue(runtime1.ui.value.frame != null)
        } finally {
            runtime1.close()
        }

        // ---- 第二次 Stage 进入：同 controller（profile 内存保留），新跟踪会话 ----
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)

        val planes2 = FakePlaneSource(loadAllResult = listOf(quad()))
        val head2 = FakeHeadSource()
        val runtime2 = TraceStageRuntime(controller, clock) { planes2 to head2 }
        runtime2.start(this)
        try {
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RESTORED }
            assertEquals(CalibrationStep.DONE, controller.value.calibrationStep)
            // 保存的 adjustments 经 CalibrationRestored 载荷套用。
            assertEquals(InkColor.JADE, controller.value.adjustments.ink)
            assertEquals(0.4f, controller.value.adjustments.opacity, 1e-6f)
            assertTrue(runtime2.ui.value.frame != null)
            assertEquals(3, runtime2.ui.value.markCount)

            // ---- 运行中锚点移动 11 mm → INVALID + profile 失效落标记 ----
            val moved = quad(
                basis = listOf(
                    Vec3(0.011f, 0f, 0f),
                    Vec3.X,
                    Vec3.Y,
                    Vec3.Z,
                ),
            )
            planes2.emit(StagePlaneUpdate(StagePlaneEvent.UPDATED, "p1", moved))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.INVALID }
            assertEquals(CalibrationError.ANCHOR_MOVED, controller.value.invalidReason)
            assertTrue(controller.profileFor(referenceId)!!.isInvalidated)
            assertTrue(runtime2.ui.value.frame == null || controller.value.calibrationStatus != CalibrationStatus.RESTORED)
        } finally {
            runtime2.close()
        }
    }

    @Test
    fun unrelatedAnchorEventsDoNotInvalidateActiveCalibration() = runBlocking {
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        // 生产路径：Stage 打开成功后 TraceActions 调 onStageOpened → CalibrationStarted。
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = listOf(quad("p1")))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() }
            // 在 p1 上取第一点，建立 flow.anchorId = p1。
            head.emitPose(downwardPoseAt(m0))
            waitUntil { approx(runtime.ui.value.aim?.point, m0) }
            runtime.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)

            // 无关锚点 p2 被移除：上游 invalidate(id) 的 paper.anchorId 过滤应忽略。
            planes.emit(StagePlaneUpdate(StagePlaneEvent.REMOVED, "p2"))
            delay(150L) // 让事件协程与 controller collect 跑完
            assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)
            assertEquals(1, runtime.ui.value.markCount)

            // 本锚点 p1 移除 → 立即 INVALID。
            planes.emit(StagePlaneUpdate(StagePlaneEvent.REMOVED, "p1"))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.INVALID }
            assertEquals(CalibrationError.ANCHOR_REMOVED, controller.value.invalidReason)
        } finally {
            runtime.close()
        }
    }

    private companion object {
        val IDENTITY_BASIS: List<Vec3> = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)
    }
}
