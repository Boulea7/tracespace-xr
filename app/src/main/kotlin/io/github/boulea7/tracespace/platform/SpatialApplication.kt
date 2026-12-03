package io.github.boulea7.tracespace.platform

import android.app.Application
import io.github.boulea7.tracespace.data.TraceAppContainer
import io.github.boulea7.tracespace.state.TraceSessionController
import io.github.boulea7.tracespace.ui.traceSpaceApp
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * TraceSpace Application。
 *
 * 创建唯一 [TraceAppContainer]（原子 JSON 存储 + IO 执行器 + 图片导入 +
 * 校准页渲染），注入进程级 [TraceSessionController.shared]（W1 主窗口、
 * W2 `tracespace_console` 第二窗口与 Activity 返回 / 分享回调共享同一状态），
 * 然后构建 Spatial 窗口图（主 Planar 窗口 + 独立控制台 WindowContainer）。
 *
 * 不持有任何 Activity 引用；所有持久化在控制器变更时经 IO 队列原子落盘。
 */
class SpatialApplication : Application() {

    lateinit var container: TraceAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = TraceAppContainer(this)
        TraceSessionController.shared.attach(container)
        launch(::traceSpaceApp)
    }
}
