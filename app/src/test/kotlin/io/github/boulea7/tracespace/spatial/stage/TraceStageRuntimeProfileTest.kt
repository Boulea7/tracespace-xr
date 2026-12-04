package io.github.boulea7.tracespace.spatial.stage

import io.github.boulea7.tracespace.core.CalibrationError
import io.github.boulea7.tracespace.core.CalibrationFlowState
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.CalibrationStep
import io.github.boulea7.tracespace.core.Clock
import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.AdjustmentsRules
import io.github.boulea7.tracespace.core.InkColor
import io.github.boulea7.tracespace.core.PaperFrame
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.Vec3
import io.github.boulea7.tracespace.state.TraceSessionController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        var startCount = 0
            private set
        var stopCount = 0
            private set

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

        override suspend fun loadAllAnchors(): List<StageAnchorData> = loadAllResult

        fun emit(update: StagePlaneUpdate) {
            subscriptions.forEach { it(update) }
        }
    }

    private class FakeHeadSource : StageHeadSource {
        override val state: StageHeadState = StageHeadState.STARTED
        override val supportState: StageHeadSupport = StageHeadSupport.SUPPORTED
        val listeners = mutableListOf<(StageHeadPose) -> Unit>()
        var startCount = 0
            private set
        var stopCount = 0
            private set

        override fun addListener(onPose: (StageHeadPose) -> Unit) {
            listeners += onPose
        }

        override fun removeListener(onPose: (StageHeadPose) -> Unit) {
            listeners.remove(onPose)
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

    /**
     * 非原点锚点的真机同形夹具：basis 是单位 LocalBasis 经含平移仿射变换后的
     * 四个世界点 `[O, O+X, O+Y, O+Z]`，网格顶点是同一平移后的 XZ 1 m 方形
     * （平面位于 y=O.y，x/z 跨度随 O 平移）。
     */
    private fun translatedQuad(id: String, origin: Vec3): StageAnchorData {
        val basis = listOf(
            origin,
            origin + Vec3.X,
            origin + Vec3.Y,
            origin + Vec3.Z,
        )
        val at = { x: Float, z: Float -> origin + Vec3(x, 0f, z) }
        return StageAnchorData(
            id = id,
            basis = basis,
            vertices = listOf(at(0f, 0f), at(1f, 0f), at(1f, 1f), at(0f, 1f)),
            indices = listOf(0, 1, 2, 0, 2, 3),
        )
    }

    /** 落在 [translatedQuad] 方形内的直角三点（相对原点 +X 0.21 / +Z 0.297）。 */
    private fun translatedMarks(origin: Vec3): List<Vec3> = listOf(
        origin + Vec3(0.10f, 0f, 0.10f),
        origin + Vec3(0.31f, 0f, 0.10f),
        origin + Vec3(0.10f, 0f, 0.397f),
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

    /** 驱动真实轮询完成三点标定；marks 为三个目标世界点（顺序 TL/TR/BL）。 */
    private suspend fun calibrateThreeCorners(
        runtime: TraceStageRuntime,
        head: FakeHeadSource,
        clock: FakeClock,
        marks: List<Vec3> = listOf(m0, m1, m2),
    ) {
        marks.forEachIndexed { index, target ->
            head.emitPose(downwardPoseAt(target))
            waitUntil { approx(runtime.ui.value.aim?.point, target) }
            runtime.markCorner(clock.nowMillis())
            if (index < marks.size - 1) {
                val expectedStep = when (index) {
                    0 -> CalibrationStep.AIM_TR
                    else -> CalibrationStep.AIM_BL
                }
                waitUntil { runtime.ui.value.step == expectedStep }
            }
        }
        waitUntil { runtime.ui.value.frame != null }
    }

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
            // 生产路径 PaperStageContent.onDispose 在 runtime.close() 之后派发
            // ExitStage；两次进入之间必有该信号（onStageOpened 幂等守卫依赖它）。
            controller.dispatch(TraceIntent.ExitStage)
        }

        // ---- 第二次 Stage 进入：同 controller（profile 内存保留），新跟踪会话 ----
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)

        val planes2 = FakePlaneSource(loadAllResult = listOf(quad()))
        val head2 = FakeHeadSource()
        val runtime2 = TraceStageRuntime(controller, clock) { planes2 to head2 }
        runtime2.start(this)
        try {
            waitUntil { head2.listeners.isNotEmpty() }
            // 固定假时钟下给新会话一个新鲜头姿样本，避免恢复状态机因尚无样本
            // （lastPoseAtMs=null）裁决 POSE_LOST 干扰本用例的锚点移动断言。
            head2.emitPose(downwardPoseAt(m2))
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

    @Test
    fun nonOriginPointBasisSaveRestoreLoop() = runBlocking {
        // 评审 blocker 回归：真机 anchor 原点必然非 0，适配器产出点形式 basis
        // [O, O+Rx, O+Ry, O+Rz]；旧代码把 basis[1..3] 当单位轴，恢复闭环
        // 必然 POINTS_NOT_COVERED 并毒化 profile。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        controller.onStageOpened()

        val origin = Vec3(0.30f, 0.75f, -0.50f)
        val marks = translatedMarks(origin)

        // ---- 第一次进入：非原点点 basis 下三点标定 → profile ----
        val planes1 = FakePlaneSource(loadAllResult = listOf(translatedQuad("p1", origin)))
        val head1 = FakeHeadSource()
        val runtime1 = TraceStageRuntime(controller, clock) { planes1 to head1 }
        runtime1.start(this)
        try {
            waitUntil { planes1.subscriptions.isNotEmpty() && head1.listeners.isNotEmpty() }
            calibrateThreeCorners(runtime1, head1, clock, marks)
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }

            val saved = controller.profileFor(referenceId)
            assertNotNull(saved)
            saved!!
            assertEquals("p1", saved.anchorUuid)
            // 点 basis 经 fromBasisPoints 还原纯平移轴契约后，局部坐标是相对 O
            // 的米制坐标（旧错误变换会写出 [0.04,-0.01,0.04] 之类的脏值）。
            assertEquals(0.10f, saved.localMarks[0].x, 1e-4f)
            assertEquals(0f, saved.localMarks[0].y, 1e-4f)
            assertEquals(0.10f, saved.localMarks[0].z, 1e-4f)
            assertEquals(0.31f, saved.localMarks[1].x, 1e-4f)
            assertEquals(0.397f, saved.localMarks[2].z, 1e-4f)
            assertEquals(
                listOf(origin, origin + Vec3.X, origin + Vec3.Y, origin + Vec3.Z),
                saved.basisBaseline,
            )
            assertTrue(runtime1.ui.value.frame != null)
        } finally {
            runtime1.close()
            controller.dispatch(TraceIntent.ExitStage)
        }

        // ---- 第二次进入：同形非原点表面 → 必须 RESTORED（旧代码确定性 INVALID）----
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
        val planes2 = FakePlaneSource(loadAllResult = listOf(translatedQuad("p1", origin)))
        val head2 = FakeHeadSource()
        val runtime2 = TraceStageRuntime(controller, clock) { planes2 to head2 }
        runtime2.start(this)
        try {
            waitUntil { head2.listeners.isNotEmpty() }
            head2.emitPose(downwardPoseAt(marks[2]))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RESTORED }
            assertEquals(CalibrationStep.DONE, controller.value.calibrationStep)
            assertTrue(runtime2.ui.value.frame != null)
            assertEquals(3, runtime2.ui.value.markCount)
            // 恢复 frame 由校正后的世界三点重建，宽高与标定纸面一致。
            assertEquals(0.21f, runtime2.ui.value.frame!!.widthM, 1e-5f)
            assertEquals(0.297f, runtime2.ui.value.frame!!.heightM, 1e-5f)
            assertTrue(controller.profileFor(referenceId)?.isInvalidated != true)
        } finally {
            runtime2.close()
        }
    }

    @Test
    fun unrelatedAnchorEventsBeforeFirstPointDoNotInvalidate() = runBlocking {
        // 评审 major 回归：flow.anchorId 与 profileAnchorId 都为 null 的首点前
        // 窗口，任何无关 anchor 的 REMOVED / 空三角形 AnchorRemoved 都必须忽略。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = emptyList())
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() }

            // 无关房间锚点 p2 被移除（StagePlaneRoom.remove 无条件发 AnchorRemoved）。
            planes.emit(StagePlaneUpdate(StagePlaneEvent.REMOVED, "p2"))
            // 空索引锚点经 put 的空三角形分支同样发 AnchorRemoved("empty")。
            val emptyTriangleAnchor = StageAnchorData(
                id = "empty",
                basis = IDENTITY_BASIS,
                vertices = listOf(Vec3.ZERO, Vec3.X, Vec3.Y),
                indices = emptyList(),
            )
            planes.emit(StagePlaneUpdate(StagePlaneEvent.UPDATED, "empty", emptyTriangleAnchor))
            delay(250L) // 让订阅协程 / 事件回调 / controller collect 跑完

            assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
            assertEquals(CalibrationStep.AIM_TL, controller.value.calibrationStep)
            assertEquals(0, runtime.ui.value.markCount)
            assertEquals(null, controller.value.invalidReason)
            assertTrue(runtime.ui.value.frame == null)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun exitStageAfterCountdownDoesNotCompleteCalibrationOrWriteProfile() = runBlocking {
        // 评审 major 生命周期竞态：LaunchActivity 返回先派发 ExitStage，
        // closeStage / onDispose → close() 异步；窗口内倒计时到点或排队取点
        // 不得完成三点、写 profile 或把状态抬回 CALIBRATED。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = listOf(quad()))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            // 已取两个角，停在 AIM_BL，倒计时为第三角运行中。
            head.emitPose(downwardPoseAt(m0))
            waitUntil { approx(runtime.ui.value.aim?.point, m0) }
            runtime.markCorner(clock.nowMillis())
            head.emitPose(downwardPoseAt(m1))
            waitUntil { approx(runtime.ui.value.aim?.point, m1) }
            runtime.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_BL, controller.value.calibrationStep)
            assertEquals(2, runtime.ui.value.markCount)

            runtime.toggleCountdown()
            assertTrue(runtime.ui.value.countdownRunning)

            // 系统返回路径：先同步 ExitStage（reducer 把 CALIBRATING 重置）。
            controller.dispatch(TraceIntent.ExitStage)
            assertEquals(CalibrationStatus.NO_REFERENCE, controller.value.calibrationStatus)
            assertFalse(controller.value.stageOpen)

            // 越过 3 s deadline：pollLoop 的倒计时到点路径进入 markCorner，
            // 但 stageOpen 守卫必须短路。
            clock.now = 20_000L
            delay(250L)
            // 同一窗口内队列中的立即取点 / 按键也被短路。
            runtime.markCorner(clock.nowMillis())
            delay(100L)

            assertEquals(CalibrationStatus.NO_REFERENCE, controller.value.calibrationStatus)
            assertEquals(CalibrationStep.AIM_TL, controller.value.calibrationStep)
            assertEquals(2, runtime.ui.value.markCount)
            assertFalse(runtime.ui.value.countdownRunning)
            assertEquals(null, controller.profileFor(referenceId))
        } finally {
            runtime.close()
        }
    }

    @Test
    fun manualMarkCancelsRunningCountdownAndNoSecondAutoMark() = runBlocking {
        // 评审 major/minor 倒计时互斥：运行中手动取点被接受后必须取消倒计时，
        // 越过原 deadline 不得产生第二次自动 mark。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = listOf(quad()))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            head.emitPose(downwardPoseAt(m0))
            waitUntil { approx(runtime.ui.value.aim?.point, m0) }

            runtime.toggleCountdown()
            assertTrue(runtime.ui.value.countdownRunning)
            assertEquals(3, runtime.ui.value.countdownSeconds)

            // 「立即取点」/ Space 路径在倒计时运行中成功取第一角。
            runtime.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)
            assertEquals(1, runtime.ui.value.markCount)
            assertFalse(runtime.ui.value.countdownRunning)
            assertEquals(0, runtime.ui.value.countdownSeconds)

            // 时钟越过原 3 s deadline 并驱动多个 poll tick：没有第二次取点。
            clock.now = 20_000L
            delay(250L)
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)
            assertEquals(1, runtime.ui.value.markCount)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun restoredProfileCancelsRunningCountdown() = runBlocking {
        // 评审 minor：applyRestoredProfile 替换为 completed flow 时必须取消
        // 运行中的倒计时，否则 HUD 优先级句会盖过 RESTORED 状态。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        // 直接预置一条与 quad() 同形的 identity profile（等价首次标定产物）。
        val frame = PaperFrame.fromMarks(m0, m1, m2)!!
        val completed = CalibrationFlowState(
            anchorId = "p1",
            marks = listOf(m0, m1, m2),
            step = CalibrationStep.DONE,
            frame = frame,
            completed = true,
        )
        val profile = StageProfileBridge.buildProfile(
            referenceId = referenceId,
            flow = completed,
            basis = IDENTITY_BASIS,
            adjustments = Adjustments(),
            nowMs = 10_000L,
        )!!
        controller.saveCalibrationProfile(profile)
        controller.onStageOpened()

        // 表面初始缺失（loadAll 空），先启动倒计时，再经实时订阅放入锚点。
        val planes = FakePlaneSource(loadAllResult = emptyList())
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            head.emitPose(downwardPoseAt(m2))
            runtime.toggleCountdown()
            assertTrue(runtime.ui.value.countdownRunning)

            planes.emit(StagePlaneUpdate(StagePlaneEvent.UPDATED, "p1", quad()))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RESTORED }
            assertTrue(runtime.ui.value.frame != null)
            assertFalse(runtime.ui.value.countdownRunning)
            assertEquals(0, runtime.ui.value.countdownSeconds)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun recoveryMonitorDrivesRecoveringRecoveredAndPoseLostSequence() = runBlocking {
        // 评审 major §5.6 接线回归：用假时钟锁定 300 ms 新鲜度 / 10000 ms 宽限
        // 边界上的意图序列 CALIBRATED → RECOVERING → CALIBRATED → INVALID(POSE_LOST)，
        // 且 POSE_LOST 不把磁盘 profile 标记失效。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        val transitions = mutableListOf<CalibrationStatus>()
        val collectJob = launch { controller.state.collect { transitions += it.calibrationStatus } }
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = listOf(quad()))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            calibrateThreeCorners(runtime, head, clock)
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }
            delay(120L)
            assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)

            // 年龄恰好 300 ms：仍新鲜（边界闭区间），不进 RECOVERING。
            clock.now = 10_300L
            delay(180L)
            assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)

            // 301 ms：进入 RECOVERING（边沿只派发一次）。
            clock.now = 10_301L
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RECOVERING }
            delay(120L)
            assertEquals(CalibrationStatus.RECOVERING, controller.value.calibrationStatus)

            // 年龄恰好 10000 ms：宽限含边界，仍 RECOVERING。
            clock.now = 20_000L
            delay(180L)
            assertEquals(CalibrationStatus.RECOVERING, controller.value.calibrationStatus)

            // 新头姿样本（20_000 盖章）→ HEALTHY 边沿 → CalibrationRecovered。
            head.emitPose(downwardPoseAt(m2))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }

            // 年龄 10001 ms > 10 s 宽限 → POSE_LOST → INVALID(POSE_LOST)。
            clock.now = 30_001L
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.INVALID }
            assertEquals(CalibrationError.POSE_LOST, controller.value.invalidReason)
            assertTrue(runtime.ui.value.frame == null)
            assertTrue(controller.profileFor(referenceId)?.isInvalidated != true)

            // 等独立收集协程处理完最后一次状态发射，再核对意图序列。
            waitUntil { transitions.lastOrNull() == CalibrationStatus.INVALID }
            val sequence = transitions.fold(mutableListOf<CalibrationStatus>()) { acc, status ->
                if (acc.isEmpty() || acc.last() != status) acc.add(status)
                acc
            }
            assertEquals(
                listOf(
                    CalibrationStatus.CALIBRATED,
                    CalibrationStatus.RECOVERING,
                    CalibrationStatus.CALIBRATED,
                    CalibrationStatus.INVALID,
                ),
                sequence.takeLast(4),
            )
        } finally {
            collectJob.cancel()
            runtime.close()
        }
    }

    @Test
    fun pauseTrackingReleasesProvidersAndPreservesFrameUntilResume() = runBlocking {
        // 评审 minor 生命周期暂停：pause 取消 runner 会话并触发 provider 释放；
        // 后台超过 10 s 也不得清 frame / 进 INVALID；resume 重建会话并恢复瞄准。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = listOf(quad()))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            calibrateThreeCorners(runtime, head, clock)
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }
            assertTrue(runtime.ui.value.frame != null)

            runtime.pauseTracking()
            waitUntil { planes.stopCount >= 1 && head.stopCount >= 1 }
            assertEquals(1, planes.stopCount)
            assertEquals(1, head.stopCount)
            assertTrue(runtime.ui.value.frame != null)
            assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)

            // 后台时钟越过 10 s 宽限：轮询短路，恢复状态机不得误判 POSE_LOST。
            clock.now = 30_000L
            delay(250L)
            assertTrue(runtime.ui.value.frame != null)
            assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)

            runtime.resumeTracking()
            waitUntil { planes.subscriptions.size >= 2 }
            waitUntil { head.listeners.size >= 1 }
            head.emitPose(downwardPoseAt(m2))
            waitUntil { approx(runtime.ui.value.aim?.point, m2) }
            delay(150L)
            assertTrue(runtime.ui.value.frame != null)
            assertTrue(controller.value.calibrationStatus != CalibrationStatus.INVALID)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun adjustmentsChangedInSessionAreNotRolledBackByRestore() = runBlocking {
        // interaction 问题 6（同进程重进调整回退）：三点保存后同进程在 W2 改了
        // 不透明度 / 墨色（adjustmentsTouchedInSession=true），同 controller 新建
        // runtime 再次进入并自动恢复时，CalibrationRestored 载荷为 null，reducer
        // 保留用户最新调整，而不是 profile 保存的默认 62% / 墨黑。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        controller.onStageOpened()

        val planes1 = FakePlaneSource(loadAllResult = listOf(quad()))
        val head1 = FakeHeadSource()
        val runtime1 = TraceStageRuntime(controller, clock) { planes1 to head1 }
        runtime1.start(this)
        try {
            waitUntil { planes1.subscriptions.isNotEmpty() && head1.listeners.isNotEmpty() }
            calibrateThreeCorners(runtime1, head1, clock)
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.CALIBRATED }
            assertNotNull(controller.profileFor(referenceId))
        } finally {
            runtime1.close()
            controller.dispatch(TraceIntent.ExitStage)
        }

        // 三点保存之后用户在 W2 / HUD 调整（七个调整入口之一置进程级标记）。
        controller.setOpacityPercent(80)
        controller.setInk(InkColor.VERMILION)
        assertTrue(controller.adjustmentsTouchedInSession)
        assertEquals(0.80f, controller.value.adjustments.opacity, 1e-6f)
        assertEquals(InkColor.VERMILION, controller.value.adjustments.ink)

        // 同 controller、新 runtime（= 同进程再次进入 Stage），假源返回可恢复 quad。
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
        val planes2 = FakePlaneSource(loadAllResult = listOf(quad()))
        val head2 = FakeHeadSource()
        val runtime2 = TraceStageRuntime(controller, clock) { planes2 to head2 }
        runtime2.start(this)
        try {
            waitUntil { head2.listeners.isNotEmpty() }
            head2.emitPose(downwardPoseAt(m2))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RESTORED }
            assertEquals(0.80f, controller.value.adjustments.opacity, 1e-6f)
            assertEquals(InkColor.VERMILION, controller.value.adjustments.ink)
            assertTrue(runtime2.ui.value.frame != null)
        } finally {
            runtime2.close()
        }
    }

    @Test
    fun coldStartWithoutSessionAdjustmentsAppliesProfileAdjustments() = runBlocking {
        // interaction 问题 6 冷启动分支：新 controller（未触碰任何调整入口，
        // adjustmentsTouchedInSession=false）预置一条 72% / 朱红 profile，
        // 进入 Stage 恢复必须套用 profile 保存值（SPEC §5.6 跨会话）。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)
        assertFalse(controller.adjustmentsTouchedInSession)

        val frame = PaperFrame.fromMarks(m0, m1, m2)!!
        val completed = CalibrationFlowState(
            anchorId = "p1",
            marks = listOf(m0, m1, m2),
            step = CalibrationStep.DONE,
            frame = frame,
            completed = true,
        )
        val profileAdjustments = Adjustments(
            opacity = AdjustmentsRules.opacityFromPercent(72),
            ink = InkColor.VERMILION,
        )
        val profile = StageProfileBridge.buildProfile(
            referenceId = referenceId,
            flow = completed,
            basis = IDENTITY_BASIS,
            adjustments = profileAdjustments,
            nowMs = 10_000L,
        )!!
        controller.saveCalibrationProfile(profile)
        controller.onStageOpened()

        val planes = FakePlaneSource(loadAllResult = listOf(quad()))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { head.listeners.isNotEmpty() }
            head.emitPose(downwardPoseAt(m2))
            waitUntil { controller.value.calibrationStatus == CalibrationStatus.RESTORED }
            assertEquals(
                AdjustmentsRules.opacityFromPercent(72),
                controller.value.adjustments.opacity,
                1e-6f,
            )
            assertEquals(InkColor.VERMILION, controller.value.adjustments.ink)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun manualMarkWhileRestoreWaitingGivesUpAutoRestore() = runBlocking {
        // interaction 问题 7（恢复等待期取点被覆盖）：profile 锚点 p1 的表面
        // 尚未进入房间（恢复 Pending），房间里只有另一个锚点 aim-surface 供
        // 瞄准；此时手动取第一点必须让 runtime 放弃自动恢复，随后 p1 表面变得
        // 可恢复也不得 RESTORED，本机已取 marks 保留。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        val referenceId = controller.value.currentId
        assertNotNull(referenceId)

        val frame = PaperFrame.fromMarks(m0, m1, m2)!!
        val completed = CalibrationFlowState(
            anchorId = "p1",
            marks = listOf(m0, m1, m2),
            step = CalibrationStep.DONE,
            frame = frame,
            completed = true,
        )
        val profile = StageProfileBridge.buildProfile(
            referenceId = referenceId,
            flow = completed,
            basis = IDENTITY_BASIS,
            adjustments = Adjustments(),
            nowMs = 10_000L,
        )!!
        controller.saveCalibrationProfile(profile)
        controller.onStageOpened()

        // 瞄准表面是另一个锚点（同形 quad，id=aim-surface），覆盖 m0 射线落点；
        // profile 的 p1 表面缺失 → tryRestoreProfile 裁决 Pending。
        val planes = FakePlaneSource(loadAllResult = listOf(quad("aim-surface")))
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }
            head.emitPose(downwardPoseAt(m0))
            waitUntil { approx(runtime.ui.value.aim?.point, m0) }
            waitUntil { runtime.ui.value.profileRestoring }

            // 恢复等待期手动取第一点：markCorner 先把恢复阶段置 GAVE_UP，
            // 取点被机器接受并推进到 AIM_TR。
            runtime.markCorner(clock.nowMillis())
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)
            assertEquals(1, runtime.ui.value.markCount)
            assertFalse(runtime.ui.value.profileRestoring)

            // 随后 p1 表面进入房间、桥已可恢复：阶段已是 GAVE_UP，不得 RESTORED，
            // 本机 flow 的 1 个 marks 不被 profile 三点整体替换。
            planes.emit(StagePlaneUpdate(StagePlaneEvent.UPDATED, "p1", quad()))
            delay(300L)
            assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
            assertEquals(CalibrationStep.AIM_TR, controller.value.calibrationStep)
            assertEquals(1, runtime.ui.value.markCount)
            assertTrue(runtime.ui.value.frame == null)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun rejectedMarkFeedbackWindowLastsThreeAndHalfSeconds() = runBlocking {
        // interaction 问题 8（拒绝文案 1.8 s 过短）：STAGE_FEEDBACK_WINDOW_MS
        // 加长到 3.5 s。无准星命中触发 NO_SURFACE 拒绝后，越过旧 1.8 s 窗口
        // 反馈必须仍在；约 3.5 s 时 runtime 兜底清除 calibFeedback。
        val clock = FakeClock(10_000L)
        val controller = TraceSessionController()
        controller.onStageOpened()
        val planes = FakePlaneSource(loadAllResult = emptyList())
        val head = FakeHeadSource()
        val runtime = TraceStageRuntime(controller, clock) { planes to head }
        runtime.start(this)
        try {
            waitUntil { planes.subscriptions.isNotEmpty() && head.listeners.isNotEmpty() }

            runtime.markCorner(clock.nowMillis())
            assertEquals(CalibrationError.NO_SURFACE, controller.value.calibFeedback)

            // 已过旧窗 1.8 s（留调度余量到 2.1 s）：新窗 3.5 s 内反馈不清除。
            delay(2_100L)
            assertEquals(CalibrationError.NO_SURFACE, controller.value.calibFeedback)

            // 3.5 s 兜底清除（从拒绝时刻起，本等待从 2.1 s 处开始，余量 2.6 s）。
            waitUntil(timeoutMs = 2_600L) { controller.value.calibFeedback == null }
        } finally {
            runtime.close()
        }
    }

    private companion object {
        val IDENTITY_BASIS: List<Vec3> = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z)
    }
}
