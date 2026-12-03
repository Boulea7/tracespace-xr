package io.github.boulea7.tracespace.platform

import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * Spatial entry Activity wired with Android 13+/16 [OnBackInvokedCallback]
 * so PICO 6DoF controller Y/B Back closes the current surface cleanly.
 *
 * 后续 W1 路由栈 / Stage / W2 的返回层级由 TraceSessionController 与
 * NavHost 提供（SPEC §6：Back 按路由栈返回，根页 Back = 退出应用）；
 * 当前启动占位阶段根返回直接 finish。
 */
class LaunchActivity : SpatialLaunchActivity() {
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                finish()
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // Ignore if dispatcher already detached.
                }
            }
            backCallback = null
        }
        super.onDestroy()
    }
}
