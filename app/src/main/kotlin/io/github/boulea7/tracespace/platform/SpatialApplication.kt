package io.github.boulea7.tracespace.platform

import android.app.Application
import io.github.boulea7.tracespace.mainApp
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * TraceSpace Application。
 *
 * 领域核心（`io.github.boulea7.tracespace.core`）为纯 Kotlin，存储根目录与
 * 应用级 `TraceSessionController`（IO 加载 settings/library/profiles/practice）
 * 由后续 Controller / 数据层步骤在此初始化；当前先启动 W1 主窗口壳。
 */
class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
