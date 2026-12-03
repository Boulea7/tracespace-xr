package io.github.boulea7.tracespace.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.Settings
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import io.github.boulea7.tracespace.state.TraceSessionController
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * TraceSpace 唯一 Spatial 入口 Activity（PICO Spatial SDK 6.3.4
 * [SpatialLaunchActivity]，实为 FragmentActivity 子类；`singleTask` +
 * 全 configChanges，语言切换不重建）。
 *
 * 职责：
 * 1. 注册 Android 13+ [OnBackInvokedCallback]，把系统返回 / 手柄 B / Esc
 *    统一交给 [TraceSessionController.handleBack]（确认框 → W1 路由栈 → 根页 finish）；
 * 2. 托管 SAF 选图（ACTION_OPEN_DOCUMENT，image 类型，含 U 盘 / 文档提供方）、
 *    GazeDrop 收件目录定位（EXTRA_INITIAL_URI 指向 primary:Download/GazeDrop）
 *    与 com.picovr.permission.SPATIAL_DATA 运行时请求；Compose 屏幕通过
 *    [pickImage] / [pickGazeDrop] / [requestSpatialDataPermission] 调用，
 *    回调一次性清空，Activity 不被单例控制器持有；
 * 3. 接收外部 VIEW / SEND 图片分享（冷启动 onCreate、热启动 onNewIntent），
 *    交给控制器导入私有图库。
 */
class LaunchActivity : SpatialLaunchActivity() {

    private var backCallback: OnBackInvokedCallback? = null

    private var imagePicker: ActivityResultLauncher<Array<String>>? = null
    private var imageCallback: ((Uri?) -> Unit)? = null

    private var gazePicker: ActivityResultLauncher<Intent>? = null
    private var gazeCallback: ((Uri?) -> Unit)? = null

    private var permissionLauncher: ActivityResultLauncher<String>? = null
    private var permissionCallback: ((Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val callback = imageCallback
            imageCallback = null
            callback?.invoke(uri)
        }
        gazePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = gazeCallback
            gazeCallback = null
            callback?.invoke(result.data?.data)
        }
        permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val callback = permissionCallback
            permissionCallback = null
            callback?.invoke(granted)
        }

        registerBackCallback()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            else -> null
        }
        if (uri != null) {
            TraceSessionController.shared.importSharedUri(uri)
        }
    }

    fun hasSpatialDataPermission(): Boolean =
        checkSelfPermission(SPATIAL_DATA_PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun requestSpatialDataPermission(onResult: (Boolean) -> Unit) {
        val launcher = permissionLauncher
        if (launcher == null) {
            onResult(false)
            return
        }
        permissionCallback = onResult
        try {
            launcher.launch(SPATIAL_DATA_PERMISSION)
        } catch (_: Throwable) {
            permissionCallback = null
            onResult(false)
        }
    }

    /** 拉起系统 SAF 图片选择器；[onResult] 主线程一次性回调（取消为 null）。 */
    fun pickImage(onResult: (Uri?) -> Unit) {
        val launcher = imagePicker
        if (launcher == null) {
            onResult(null)
            return
        }
        imageCallback = onResult
        try {
            launcher.launch(arrayOf("image/*"))
        } catch (_: Throwable) {
            imageCallback = null
            TraceSessionController.shared.onPickerLaunchFailed()
            onResult(null)
        }
    }

    /**
     * 拉起 SAF 并尝试把初始位置设为 `Download/GazeDrop`
     * （提供方不接受 EXTRA_INITIAL_URI 时正常打开，用户手动进入即可）。
     */
    fun pickGazeDrop(onResult: (Uri?) -> Unit) {
        val launcher = gazePicker
        if (launcher == null) {
            onResult(null)
            return
        }
        gazeCallback = onResult
        val initialUri = runCatching {
            DocumentsContract.buildDocumentUri(
                EXTERNAL_STORAGE_PROVIDER,
                "primary:$GAZEDROP_DIR",
            )
        }.getOrNull()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            if (initialUri != null) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            }
        }
        try {
            launcher.launch(intent)
        } catch (_: Throwable) {
            gazeCallback = null
            TraceSessionController.shared.onPickerLaunchFailed()
            onResult(null)
        }
    }

    /** 打开本应用的系统详情设置页（权限被拒后的引导，SPEC §5.1）。 */
    fun openApplicationDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: Throwable) {
            // 个别设备无设置 Activity；UI 保留文案引导。
        }
    }

    private fun registerBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val callback = OnBackInvokedCallback {
            val handled = TraceSessionController.shared.handleBack()
            if (!handled) finish()
        }
        backCallback = callback
        try {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        } catch (_: Throwable) {
            // Dispatcher 未就绪时系统仍走默认返回（finish）。
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // dispatcher 可能已分离。
                }
                backCallback = null
            }
        }
        imageCallback = null
        gazeCallback = null
        permissionCallback = null
        imagePicker = null
        gazePicker = null
        permissionLauncher = null
        super.onDestroy()
    }

    companion object {
        const val SPATIAL_DATA_PERMISSION = "com.picovr.permission.SPATIAL_DATA"
        private const val EXTERNAL_STORAGE_PROVIDER = "com.android.externalstorage.documents"
        private const val GAZEDROP_DIR = "Download/GazeDrop"

        /** 从 Compose 的 LocalContext 解析宿主 Activity（兼容 ContextWrapper 包装）。 */
        fun from(context: Context): LaunchActivity? {
            var current: Context? = context
            while (current is android.content.ContextWrapper) {
                if (current is LaunchActivity) return current
                current = current.baseContext
            }
            return current as? LaunchActivity
        }
    }
}
