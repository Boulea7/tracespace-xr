package dev.spacepro.tracing

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val StageId = "TracePaperStage"
private const val SpatialData = "com.picovr.permission.SPATIAL_DATA"

class TracingApplication : Application() {
    internal lateinit var library: ReferenceLibrary
        private set

    override fun onCreate() {
        super.onCreate()
        library = ReferenceLibrary(this)
        launch {
            DefaultWindowContainer { PicoTheme { ReferenceDesk(library) } }
            Stage(id = StageId, immersion = Immersion(0, 0, 100)) {
                PicoTheme { PaperStage(library.reference, library::showStageError) }
            }
        }
    }
}

class TracingActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openSharedImage(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSharedImage(intent)
    }

    private fun openSharedImage(intent: Intent?) {
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            else -> null
        } ?: return
        (application as TracingApplication).library.open(uri, save = false)
    }
}

@Composable
private fun ReferenceDesk(library: ReferenceLibrary) {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    var entering by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { feedback = null; library.open(uri, save = true) }
    }
    val openStage: () -> Unit = {
        scope.launch {
            try {
                if (navigator.openStage(StageId, StageStyle.Mixed, Bundle(), UpperLimbRenderMode.Default)
                    != OpenStageResult.Allowed) feedback = "无法进入透视空间。请返回 PICO 主界面后重试。"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                feedback = "未能进入透视空间，请重试。"
            } finally { entering = false }
        }
        Unit
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) openStage() else {
            entering = false
            feedback = "需要空间数据权限。再次点「标定纸面」可打开系统应用设置。"
        }
    }
    TraceWelcome(library.reference, entering || library.busy, feedback ?: library.detail,
        onPick = {
            feedback = null
            try { picker.launch(arrayOf("image/*")) } catch (_: RuntimeException) {
                feedback = "系统文件选择器未能打开，可以从文件应用分享一张图片。"
            }
        },
        onEnter = {
            feedback = null
            if (context.checkSelfPermission(SpatialData) == PackageManager.PERMISSION_GRANTED) {
                entering = true
                denied = false
                openStage()
            } else if (denied) {
                val settings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { context.startActivity(settings) } catch (_: RuntimeException) {
                    feedback = "请在系统设置中打开描图台的空间数据权限。"
                }
            } else {
                entering = true
                try { permission.launch(SpatialData) } catch (_: RuntimeException) {
                    entering = false
                    feedback = "请在系统设置中打开描图台的空间数据权限。"
                }
            }
        })
}

@Composable
private fun PaperStage(reference: TraceReference, reportFailure: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val tracker = remember(reference.bitmap) { TraceTracking() }
    var active by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var failed by remember { mutableStateOf(false) }
    var seconds by remember(tracker) { mutableIntStateOf(0) }
    var opacity by remember { mutableFloatStateOf(.62f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableIntStateOf(0) }
    var visible by remember(tracker) { mutableStateOf(true) }
    var previousMarks by remember(tracker) { mutableIntStateOf(0) }
    var exitError by remember { mutableStateOf(false) }
    val permitted = context.checkSelfPermission(SpatialData) == PackageManager.PERMISSION_GRANTED
    DisposableEffect(lifecycle, tracker) {
        val observer = LifecycleEventObserver { _, _ ->
            active = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (!active) { seconds = 0; tracker.reset() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); tracker.reset() }
    }
    LaunchedEffect(active, permitted, failed, tracker) {
        if (active && permitted && !failed) tracker.run()
    }
    val marks = tracker.marks.size
    LaunchedEffect(marks) {
        if (marks < previousMarks) seconds = 0
        previousMarks = marks
    }
    LaunchedEffect(failed) {
        if (failed) {
            reportFailure()
            try { navigator.closeStage() } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) { exitError = true }
        }
    }
    LaunchedEffect(seconds, active, tracker, permitted, failed) {
        if (seconds > 0 && active && permitted && !failed) {
            delay(1000)
            if (seconds == 1) { seconds = 0; tracker.mark() } else seconds--
        }
    }
    val ready = active && permitted && !failed
    TraceScene(reference.bitmap, tracker.frame.takeIf { ready }, tracker.aim.takeIf { ready },
        opacity, scale, rotation.toFloat(), visible, onSceneFailure = { failed = true; tracker.reset() },
        exitStage = {
            seconds = 0
            scope.launch {
                try { navigator.closeStage() } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: RuntimeException) { exitError = true }
            }
        }) { onClose ->
        val status = when {
            exitError -> "请按系统主键返回，或再点一次退出。"
            failed -> "绘图表面无法显示，请退出后重新打开。"
            !permitted -> "空间数据权限已关闭，请退出后重新授权。"
            else -> tracker.message
        }
        TraceHud(marks, status, seconds, opacity, scale, rotation, visible,
            canMark = ready && tracker.frame == null,
            onCount = { seconds = if (seconds == 0) 3 else 0 },
            onReset = { seconds = 0; visible = true; tracker.reset() },
            onOpacity = { opacity = it.coerceIn(0f, 1f) }, onScale = { scale = it.coerceIn(.25f, 2f) },
            onRotate = { rotation = it.coerceIn(-180, 180) }, onToggle = { visible = !visible },
            onExit = onClose)
    }
}
