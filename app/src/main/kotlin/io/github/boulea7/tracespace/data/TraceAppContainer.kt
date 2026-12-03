package io.github.boulea7.tracespace.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.boulea7.tracespace.core.TraceBundle
import io.github.boulea7.tracespace.core.TraceStore
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * TraceSpace 应用级容器（SPEC §6 状态共享 / §7.2 存储位置）。
 *
 * 由 [io.github.boulea7.tracespace.platform.SpatialApplication] 创建一次，
 * 持有 [TraceStore]（`filesDir/tracespace/` 下 settings/library/profiles/practice
 * 四个原子 JSON）、单线程 IO 执行器与 [ReferenceImporter]。进程级
 * [io.github.boulea7.tracespace.state.TraceSessionController.shared] 与 W1 / W2
 * 两个窗口共享同一容器与控制器。
 *
 * 所有文件 / 解码 / 渲染工作都在 [ioExecutor] 单线程串行执行（同一时刻只有一个
 * 写者触碰 JSON 与导入目录）；结果经 [mainHandler] 回主线程写 Compose 状态。
 */
class TraceAppContainer(val appContext: Context) {

    val rootDir: File = File(appContext.filesDir, TRACESPACE_DIR)

    val store: TraceStore = TraceStore(rootDir)

    /** 单线程 IO：JSON 读写、图片复制解码、校准页渲染。 */
    val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "trace-io").apply { isDaemon = true }
    }

    val mainHandler: Handler = Handler(Looper.getMainLooper())

    val importer: ReferenceImporter = ReferenceImporter(appContext, store, ioExecutor, mainHandler)

    /** 后台一次性加载四个 JSON（含 .bak / 损坏隔离恢复状态），主线程回调。 */
    fun loadAllAsync(onLoaded: (TraceBundle) -> Unit) {
        ioExecutor.execute {
            val bundle = try {
                store.loadAll()
            } catch (_: Throwable) {
                // 存储层已对单文件做恢复；极端异常下以默认状态启动，不崩溃。
                TraceBundle(
                    settings = io.github.boulea7.tracespace.core.TraceSettings(),
                    references = io.github.boulea7.tracespace.core.BundledLineArt.items,
                    profiles = emptyList(),
                    practiceRecords = emptyList(),
                    recovery = emptyMap(),
                )
            }
            mainHandler.post { onLoaded(bundle) }
        }
    }

    fun saveSettingsAsync(settings: io.github.boulea7.tracespace.core.TraceSettings) {
        ioExecutor.execute {
            runCatching { store.saveSettings(settings) }
        }
    }

    fun saveLibraryAsync(items: List<io.github.boulea7.tracespace.core.ReferenceItem>) {
        ioExecutor.execute {
            runCatching { store.saveLibrary(items) }
        }
    }

    /**
     * 原子写 `profiles.json`（tmp → fsync → .bak → rename 由 [TraceStore]
     * 保证）。Controller 维护按 referenceId upsert / 失效 / 删除后的完整列表，
     * 本方法只负责把整表串行落盘；失败静默——内存中的恢复闭环仍可用，
     * 下次保存会重试（docs/RUNTIME_WIRING.md §4）。
     */
    fun saveProfilesAsync(profiles: List<io.github.boulea7.tracespace.core.CalibrationProfile>) {
        ioExecutor.execute {
            runCatching { store.saveProfiles(profiles) }
        }
    }

    /** 移除导入图时删除私有副本与缩略图（不触碰用户原文件）。 */
    fun deleteReferenceFilesAsync(item: io.github.boulea7.tracespace.core.ReferenceItem) {
        if (item.isBundled) return
        ioExecutor.execute {
            runCatching {
                item.storedFile?.let { relative ->
                    File(rootDir, relative).takeIf { it.exists() }?.delete()
                }
                File(rootDir, "cache/thumb/${item.id}.png").takeIf { it.exists() }?.delete()
            }
        }
    }

    /** 渲染 A4 300 dpi 校准页 PNG 到 cache/calibration/sheet.png，主线程回调文件（失败 null）。 */
    fun renderCalibrationSheetAsync(onResult: (File?) -> Unit) {
        ioExecutor.execute {
            val file = File(rootDir, "cache/calibration/sheet.png")
            val ok = runCatching {
                io.github.boulea7.tracespace.calibration.CalibrationSheetRenderer.render(file)
            }.getOrDefault(false)
            mainHandler.post { onResult(if (ok) file else null) }
        }
    }

    fun shutdown() {
        ioExecutor.shutdown()
    }

    companion object {
        const val TRACESPACE_DIR = "tracespace"
        const val FILE_PROVIDER_AUTHORITY = "io.github.boulea7.tracespace.fileprovider"
    }
}
