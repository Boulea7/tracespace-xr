package io.github.boulea7.tracespace.state

import android.app.Application
import android.os.Looper
import io.github.boulea7.tracespace.core.Adjustments
import io.github.boulea7.tracespace.core.CalibrationProfile
import io.github.boulea7.tracespace.core.CalibrationStatus
import io.github.boulea7.tracespace.core.ReferenceItem
import io.github.boulea7.tracespace.core.SourceKind
import io.github.boulea7.tracespace.core.TraceCodec
import io.github.boulea7.tracespace.core.TraceIntent
import io.github.boulea7.tracespace.core.Vec3
import io.github.boulea7.tracespace.data.TraceAppContainer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * [TraceSessionController] 的 profile 生命周期闭环测试（评审 findings #4/#5）：
 * - [TraceSessionController.onStageOpened] 对已打开状态幂等，重复入口不得
 *   重放与 RecalibrateConfirmed 同形的 CalibrationStarted；
 * - [TraceSessionController.confirmRemoveReference] 必须同步删除该参考的
 *   profile 内存记录，并经容器把裁剪后的整表原子落盘到 profiles.json。
 *
 * 持久化用例在 Robolectric 下构造真实 [TraceAppContainer]（临时 filesDir），
 * 与 StoreScreenScreenshotTest 同一测试运行器；无容器的内存用例是纯 JVM 路径。
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TraceSessionControllerProfileTest {

    private val containers = mutableListOf<TraceAppContainer>()

    @After
    fun shutdownContainers() {
        containers.forEach { runCatching { it.shutdown() } }
    }

    @Test
    fun onStageOpenedIsIdempotentWhileStageAlreadyOpen() {
        val controller = TraceSessionController()
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
        assertTrue(controller.value.stageOpen)

        // 三点标定完成后状态为 CALIBRATED；同一 Stage 存活期间 W2 常驻
        // 「进入 Stage」按钮 / 错误条重试再次调用 onStageOpened 不得重置。
        controller.dispatch(TraceIntent.CalibrationSucceeded)
        assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATED, controller.value.calibrationStatus)
        assertTrue(controller.value.stageOpen)

        // 正常关闭路径派发 ExitStage 后，再次进入重新开始标定。
        controller.dispatch(TraceIntent.ExitStage)
        assertFalse(controller.value.stageOpen)
        controller.onStageOpened()
        assertEquals(CalibrationStatus.CALIBRATING, controller.value.calibrationStatus)
        assertTrue(controller.value.stageOpen)
    }

    @Test
    fun confirmRemoveReferenceDeletesProfileFromInMemoryMirror() {
        val controller = TraceSessionController()
        val item = importedItem("imported-memory-1")
        controller.dispatch(TraceIntent.AddReference(item))
        assertEquals(item.id, controller.value.currentId)

        controller.saveCalibrationProfile(sampleProfile(item.id))
        assertNotNull(controller.profileFor(item.id))

        controller.requestRemoveReference(item.id)
        assertNotNull(controller.removeConfirm)
        controller.confirmRemoveReference()

        assertNull(controller.removeConfirm)
        assertNull(controller.profileFor(item.id))
        assertTrue(controller.value.references.none { it.id == item.id })
    }

    @Test
    fun confirmRemoveReferenceRemovesProfileRecordFromProfilesJson() {
        val context = RuntimeEnvironment.getApplication()
        val container = TraceAppContainer(context)
        containers += container
        val controller = TraceSessionController()
        controller.attach(container)
        // 等初始 loadAll 的单线程 IO 任务完成，并跑完主线程 hydration 回调，
        // 避免空表 hydration 在后续保存之后回写内存镜像。
        container.ioExecutor.submit { }.get(10, TimeUnit.SECONDS)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val item = importedItem("imported-persist-1")
        controller.dispatch(TraceIntent.AddReference(item))
        controller.saveCalibrationProfile(sampleProfile(item.id))
        container.ioExecutor.submit { }.get(10, TimeUnit.SECONDS)

        val profilesFile = File(container.rootDir, "profiles.json")
        assertTrue("profiles.json should be written after save", profilesFile.exists())
        assertTrue(
            TraceCodec.profilesFromJson(org.json.JSONObject(profilesFile.readText()))
                .any { it.referenceId == item.id },
        )

        controller.requestRemoveReference(item.id)
        controller.confirmRemoveReference()
        // RemoveReference 落库 + deleteProfile 整表落盘 + 参考文件清理均在同一 IO 串行器。
        container.ioExecutor.submit { }.get(10, TimeUnit.SECONDS)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertNull(controller.profileFor(item.id))
        val onDisk = TraceCodec.profilesFromJson(org.json.JSONObject(profilesFile.readText()))
        assertTrue(
            "profiles.json must no longer contain the removed reference's profile: $onDisk",
            onDisk.none { it.referenceId == item.id },
        )
    }

    private fun importedItem(id: String): ReferenceItem = ReferenceItem(
        id = id,
        displayName = "Imported sheet $id",
        sourceKind = SourceKind.SAF,
        sourceUri = "content://example.invalid/$id",
    )

    private fun sampleProfile(referenceId: String): CalibrationProfile = CalibrationProfile(
        referenceId = referenceId,
        anchorUuid = "anchor-$referenceId",
        localMarks = listOf(
            Vec3(0.10f, 0f, 0.10f),
            Vec3(0.31f, 0f, 0.10f),
            Vec3(0.10f, 0f, 0.397f),
        ),
        frameWidthM = 0.21f,
        frameHeightM = 0.297f,
        frame = null,
        basisBaseline = listOf(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z),
        adjustments = Adjustments(),
        createdAtEpochMs = 1_700_000_000_000L,
    )
}
