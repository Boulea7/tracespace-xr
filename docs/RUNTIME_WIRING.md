# RUNTIME_WIRING — MR Stage 跟踪闭环接线计划

> 日期：2026-12-04｜分支：`claude/wire-mr-runtime`（worktree `tracespace-xr-runtime`）
> 目标：把只读参考 B（`pico-space-pro-kit/examples/tracing-table`，MIT；冻结快照在 `third_party/tracing-kernel/upstream/`，登记于 `THIRD_PARTY_NOTICES.md`）已真机连通的 PICO 跟踪闭环，按 `docs/SPEC.md` §5.4–§5.6、§6、§9 接入 A（TraceSpace）现有领域核心与 Controller。
> 边界：本文件只定接线方案；后续移植进 `app` 的每个文件头注明 `Adapted from pico-space-pro-kit examples/tracing-table (MIT)` 与快照来源；数学/跟踪/准星/渲染语义不做产品化改写，只做包名、状态桥接与产品参数扩展。不写设备标识、地址与凭据；真机项只列验收，不勾复选框。

## 1. B 闭环六段 → A 结构映射

| B 已接通件（上游文件） | 运行时职责（保留语义） | A 落点（新增 / 修改） |
| --- | --- | --- |
| `TraceTracking.kt`：`PlaneTrackingManager.subscribeAnchorUpdate` + `start()`；3.5 s `loadAllAnchors` 快照与 `changedDuringSnapshot` 获胜集合；进程级 `planeProviderLock` Mutex；REMOVED→forget、ADDED/LOADED/UPDATED→put；`anchor.transform` 经 `Matrix4.point` 展开 basis 与索引三角形 | 平面订阅 / 快照竞争 / 清理顺序逐段保留；PICO 类型转 `core.Vec3`/`core.Triangle`；每 50 ms 输出瞄准样本与平面状态 | 新增 `spatial/stage/TraceStageTracker.kt`（Adapted 头）；三角形展开与射线求交与 `core/Geometry.kt` 的 Möller–Trumbore 同构，头部射线 8 m 有界求交抽为 `spatial/stage/StageRaycast.kt` |
| 同文件 `HMDTrackingProvider` + `DataListener<HMDTrackingData>`；`hmdPose.rotation × (0,0,-1)` 头前向、`(1,0,0)/(0,1,0)` 右/上；300 ms 新鲜度；`head.supportState` 区分无权限 / 不支持；finally 退订、removeListener、stop | 头姿循环与新鲜度保留；时间戳用同一时钟源填 `MarkInput.observedPoseAtMs/nowMs`（建议 `System.currentTimeMillis()`，与 `core.Clock` 一致；B 的 `elapsedRealtime` 只服务其反馈计时） | 循环在 `TraceStageTracker`；新鲜度直接走 `CalibrationRules.isFreshPose`（300 ms 已冻结） |
| `TracingApp.kt`：`seconds` 倒计时 LaunchedEffect（3→0 调 `tracker.mark()`）；「倒计时取点 / 取消」按钮；扳机 / A / 空格立即取点（SPEC §8 等价表） | 3 s 倒计时用 A 已有纯核心 `core.Countdown.markCountdown()`（`Timing.kt`，可注入时钟）；到点与立即两条路径进同一取点派发点 | 新增 `ui/stage/StageHudCard.kt`：从 `PaperStageScreen.kt` 抽出 `StageCalibrationContent` 卡片树，保持 `(controller, onOpenConsole, onExit)` 签名供 Roborazzi 截图测试；倒计时态由 `TraceStageRuntime` 暴露；按键在 `PaperStageContent` 用 `Modifier.onKeyEvent`（Space/Enter 取点，H/L/R/Esc） |
| `TraceGeometry.kt`：`PaperFrame.fromMarks` 同公式、`PaperRegistration.add` 五类校验、`surfaceMoved`/`coversPoint` | A 已有独立纯 Kotlin 等价物且更完整：`core.PaperFrame`、`CalibrationMachine.mark(MarkInput)`（校验顺序与错误键一一对应）、`AnchorCodec`；不引入第二套状态机 | 取点结果一律喂 `CalibrationMachine`；B 的 `PaperRegistration` 仅作语义对照（快照不参与 Gradle 编译） |
| `TraceScene.kt`：`SpatialView` + 三个 `AttachmentPanel`（paper/controls/reticle）；`TraceStage` ECS 绑定、`paperTransform`（法线抬 1 mm、scale=frame/0.5 m）、`reticleTransform`（8 mm/0.12 m 比例）、`fittedPixelMeters` 旋转保比例；`close()` 按 disable→removeChild→removeEntity→destroy 清理；update 整体 catch→fail | 米制实体与变换逐行移植；绘制参数从 B 的三 Float 扩展为 A 的 `Adjustments`（alpha/scale/rotation/ink/visible + 增强位图） | 新增 `spatial/stage/StageScene.kt`（SpatialView 宿主 + ECS 生命周期，Adapted 头）、`ui/stage/PaperOverlay.kt`（PaperImage Canvas + ColorMatrix 着色 / 增强位图）、`ui/stage/StageReferenceBitmap.kt`（内置 VectorDrawable→Bitmap 与导入图 ImageDecoder 2048/sRGB/软件解码，IO 加载、切换 recycle） |
| `TraceReticle.kt`：0.12 m 面板内 8 mm 目标、四段矩形刻线（内 1.80/外 3.95 mm 暗线 + 2.04/3.71 mm 亮衬） | 3D 命中准星替换 `PaperStageScreen` 的 120 dp 屏幕 Canvas 准星；仅 `aim != null && frame == null` 时 enabled；保留 `enableSpatialHittestProvider(false)` | 新增 `spatial/stage/StageReticlePanel.kt`（`TraceReticlePainter` + 纯函数 `forEachTraceReticleRect`，Adapted 头）；删除 HUD 树内居中 `StageReticle`，避免双准星 |
| `TraceScene.kt` `bindControls`：HUD 挂 `AnchorEntity(AnchorTarget.createCameraTarget())`，`positionOffset=(0,-0.31,-1.35)` m；锚定异常回退 `content.addEntity` + 固定 position；场景失败 → `onSceneFailure` → 置 failed 并 closeStage | 相机锚定与失败回退原样保留；HUD 卡片 556 dp 宽、最高 400 dp 滚动（`TraceTokens.StageHudWidth/MaxHeight` 已对齐 B）作为 Controls AttachmentPanel 内容 | `StageScene.kt` 的 `bindControls`；`StageHudCard` 作为该面板 content；失败回调接 Controller 错误态与关 Stage |

## 2. 接线架构：取点派发点与 Controller 注释位

新增 `spatial/stage/TraceStageRuntime.kt`：Stage 组合用 `remember` 创建，绑定 `rememberCoroutineScope` + `SupervisorJob`，`DisposableEffect.onDispose` 调 `close()` 停循环、拆实体。它是 Stage 内唯一跟踪编排者，持有 `TraceStageTracker`（PICO 循环 + `StateFlow<StageAim?>` / 平面状态 / 失效事件）、`CalibrationMachine` 与 `CalibrationFlowState`、`Countdown.markCountdown()`、当前 anchor basis 缓存与恢复用 profile。

取点唯一派发点 `runtime.markCorner()`（倒计时到点与按键立即取点共用）：

1. 取 tracker 最新 `StageAim`（世界命中点、`anchorId`、头姿样本时间、命中是否有效）；无 aim 时以 `hasSurfaceHit=false` 入机，由机器判 `NO_SURFACE`。
2. 构造 `core.MarkInput(point=Vec3(...), anchorId, observedPoseAtMs=..., nowMs=clock.nowMillis(), hasSurfaceHit=...)`，调 `machine.mark(calibState, input)` 得新状态。
3. 机器结果翻译成 Controller 意图（Controller 仍是唯一状态入口，UI 不持有标定状态）：
   - `step` 推进 → `controller.dispatch(TraceIntent.CalibrationStepAdvanced(next.step))`（现有意图当前无生产者，本接线补上）；
   - `lastError != null`（单次取点被拒、marks 保留）→ 新增 `TraceIntent.CalibrationFeedback(val error: CalibrationError?)` 与 `TraceSessionState.calibFeedback` 字段；reducer 只写反馈、不改 step；runtime 按 `STAGE_FEEDBACK_WINDOW_MS` 延迟派发 null 清除（上游 B 冻结值 1.8 s；glass 评审 interaction #8 起本产品窗口加长到 3.5 s 以容纳 20–30 字补救句，推进 / 成功 / 失效即时清反馈）；文案复用 `TraceCopy` 已有的 `CalibrationError.key` 全键（`TraceCopyCompletenessTest` 已锁齐全）；
   - `completed && frame != null` → 先构造并保存 `CalibrationProfile`（§4），再 `dispatch(TraceIntent.CalibrationSucceeded)`；触发已有 `SpatialHapticFeedback` / `SpatialAudioCuePlayer` 成功反馈（受设置开关控制，try/catch 静默）；
   - 中途平面失效（tracker 的 REMOVED / 移动 / 覆盖事件）→ `machine.invalidateMidCalibration(reason)` 并调 Controller 现有 `reportCalibrationInvalid(reason)`（`TraceSessionController.kt` 约 306 行「下一阶段接线」注释处即此调用点）；已完成 frame 时同样派发 `CalibrationInvalid`，Scene 观察 `overlayStatusAllowsRender=false` 立即 `paper.enabled=false`。
4. 头姿中断宽限（SPEC §5.6，相对 B 的有意增强补丁）：frame 已存在且头姿不新鲜 → 派发 `CalibrationRecovering`（frame 与实体保留、准星隐藏）；恢复 → `CalibrationRecovered`；连续超过 `CalibrationConstants.RECOVERY_GRACE_MS`（10 s）→ `CalibrationInvalid(POSE_LOST)`。计时经 `core.Clock` 注入，可 JVM 测。

`TraceSessionController` 改动集中在「Stage 入口结果 / 校准回调」区（约 284–307 行）：新增 `calibFeedback` 状态通路与 `reportMarkStep` / `reportCalibrationFeedback` / `reportRecovering` / `reportRecovered` 薄方法（或 runtime 直接 `dispatch`）；新增 `saveCalibrationProfile(profile)` / `markProfileInvalid(referenceId, nowMs)` / `deleteProfileForCurrent()`；`applyHydration` 把 `bundle.profiles` 存入控制器（当前被忽略）；`confirmRecalibrate()` 在派发 `RecalibrateConfirmed` 同时删除当前 reference 的 profile（SPEC §5.5），runtime 观察状态回到 `CALIBRATING/AIM_TL` 后重置 machine、倒计时与准星 / 纸面实体。`PaperStageContent` 现有 `DisposableEffect.onDispose { dispatch(ExitStage) }` 保留；runtime close 对齐 B finally 顺序（取消快照 Job、退订 anchor 更新、removeListener、head.stop、`PlaneTrackingManager.stop`，进程级 Mutex 保证下一 Stage 可启动）。

## 3. 调整参数如何作用到纸面实体

`PaperStageContent` collect `controller.state`，把 `adjustments` 与 `state.current` 位图经 `rememberUpdatedState` 送入 `StageScene`（等价 B 的 `TraceArtwork`，但参数取自共享状态而非 Stage 本地 remember）：

- 透明度 → `Paint.alpha = (255*opacity).roundToInt()`（默认 0.62，与 W2 百分比语义一致，顺带修正 B 滑块反向显示）；`visible=false` 或 opacity=0 时 PaperImage 不绘制、paper 实体 `enabled=false`（隐藏参考图看纸上笔迹）。
- 大小 → `fittedPixelMeters(bitmapW, bitmapH, frame.widthM, frame.heightM, rotationDeg) * scale`；scale 已由 reducer clamp 0.25–2，任意旋转保持比例且不超出标定矩形。
- 旋转 → Canvas `rotate(rotationDeg % 360)`，中心为图片中心；角度经 `AdjustmentsRules` 规范化；Stage HUD 的 −/＋ 1° 与键盘 ±1°（Shift ±5°）全部走现有 `setRotationDeg` / `rotateBy`。
- 颜色 → 普通模式 `Paint.colorFilter = ColorMatrixColorFilter(LineArt.inkMatrix(ink.argb))`（复用 `core/LineArt.kt` 已测端点：白底→透明 / 极淡、黑线→所选墨色）；线稿增强开启时绘制 `LineArtProcessor.enhance` 产出的 ARGB 位图（IO、按 referenceId + strengthBucket 缓存 ≤6 张），切颜色只换 ColorMatrix 不重算。
- 锁定 → reducer 已拒绝变换 / 颜色 / 增强 / 重标（`SessionReducer` 锁定守卫与测试齐备），HUD / W2 控件禁用；跟踪循环、失效检测、隐藏 / 显示、解锁、退出不受锁影响。
- 线程与分配红线：位图解码 / 增强在 IO；`SpatialView.update` 内零 IO、零大对象分配，Paint/RectF/Matrix/ColorMatrix remember 复用；参考图切换 recycle 旧 bitmap；Stage 关闭完整拆树。

## 4. 标定 profile 保存与跨会话恢复

保存（标定成功序列）：runtime 以首个取点的 `anchorId` 为 `anchorUuid`；缓存该 anchor 标定时的 basis 四向量（origin + 三轴，由 `anchor.transform` 变换单位 LocalBasis 得到，与 B `put()` 同一算法）为 `basisBaseline`；三点世界坐标经 `AnchorTransform.fromFrameAnchor(basis, machine.state.marks)` 转锚点局部 `localMarks`；写 `frameWidthM/frameHeightM` 与世界 frame 快照；`adjustments` 存当前全部调整；`createdAtEpochMs` 用注入时钟；`schemaVersion=1`。Controller 按 `referenceId` upsert 一条最近 profile，经 `TraceAppContainer` 新增的 `saveProfilesAsync` 落盘（底层 `TraceStore.saveProfiles` 与 `profiles.json` 原子 tmp→fsync→rename + .bak 轮转已存在）。

恢复（Stage 启动且平面 RUNNING、快照合并后）：runtime 取当前 `currentId` 的 profile；按 `anchorUuid` 在 room 中找当前 `PlaneAnchor`，展开 currentBasis 与全部三角形；`AnchorCodec.canRestore(profile, currentBasis, triangles)`（未失效、basis 任一轴位移 ≤1 mm、三点覆盖通过，纯 JVM 已测）通过 → `profile.restoreFrame(currentBasis)` 重建 frame，runtime 进入已完成视图并派发 `TraceIntent.CalibrationRestored`；需把保存的 `Adjustments` 一并恢复：给该意图增加 `adjustments: Adjustments?` 载荷或新增 `RestoreAdjustments` 意图 + reducer 分支，实现时同步更新 `SessionReducerTest`；HUD 显示 RESTORED 句。任一校验失败或锚点找不到 → 静默留在三点标定，不弹错误框。运行中严格失效时把 profile `invalidated(nowMs)` 落盘，下次不自动恢复；重新标定确认时删除该 reference 的 profile。force-stop 后数据由现有存储链保证不丢。

## 5. 跟踪不可用的降级路径

- 权限：W1 主按钮已走 `rememberStageLauncher`（先查 `SPATIAL_DATA`，未授予弹系统请求，拒绝映射 `StageError.NEED_PERMISSION` + 系统设置引导）；Stage 内 tracker 捕获 `SecurityException` → runtime 上报权限态，HUD 显示「空间数据权限已关闭，请退出后重新授权」与退出；`TraceStageGateway.open` 的 SecurityException / LinkageError / Throwable 三分类保持不变。
- 系统不支持 / 无跟踪：`HMDTrackingProvider.supportState=DEVICE_NOT_SUPPORTED` 抛 `UnsupportedOperationException`、`LinkageError` 或 collectRoom 的 RuntimeException → `StageError.NO_TRACKING` / `UNAVAILABLE`，HUD 给对应完整句与退出；任何跟踪不可用时不渲染纸面 / 准星叠加（`overlayStatusAllowsRender` 与 Scene `enabled=false` 双保险），不提供手动坐标输入的假标定。
- 平面未 RUNNING / 快照超时：不判失败，50 ms 循环持续，HUD 状态「正在启动平面跟踪 / 缓慢环顾，让头显识别纸面或墙面」；`loadAllAnchors` 3.5 s 超时或异常被吞，实时订阅仍可建立 surface。
- 头姿缺失 / 过期：准星与命中一起消失（B 的 TrackedHit 语义），取点被 `POSE_STALE` 拒绝并给文案；已标定后走 §2 的 RECOVERING 宽限。
- 场景 ECS 失败：`StageScene` update 捕获 Exception / LinkageError → 全部面板 `enabled=false` + `onSceneFailure` → Controller `reportStageError(UNAVAILABLE)` 并 `navigator.closeStage()`（对齐 B），W1 错误条可重试。
- HUD 相机锚定失败：自动回退固定坐标实体 `(0,-0.31,-1.35)`，标定主流程不受影响。
- 参考位图缺失（导入文件被清）：纸面无图但标定 / 准星可用；进入 Stage 前由 W1 参考卡与导入校验兜底，Stage 内位图加载失败显示状态句并允许退出重导。

## 6. 验证分层

可 JVM 单测（`app/src/test`，JUnit4 + 假时钟）：

- 几何 / 布局：`fittedPixelMeters` 五角度拟合（移植 B `TraceSceneGeometryTest` 标量用例）、`paperTransform` 的 1 mm 抬升与 scale=frame/0.5、准星矩形像素边界（移植 `TraceReticleTest` 三例的纯函数部分）；A 已有 `GeometryTest` / `CalibrationMachineTest` / `CodecTest` / `SessionReducerTest` / `TimingRulesTest` 锁定冻结值。
- 桥接状态流：把「machine 结果 → intent / feedback / profile 事件」抽成纯 `CalibrationBridge`，测三步推进的 intent 序列、五类拒绝只发 feedback 不回退步骤、完成时 profile 字段映射、失效原因映射、10 s 宽限迁移。
- profile 往返：用 core `AnchorTransform` 构造 basis / localMarks → `TraceCodec.profileToJson/FromJson` → `canRestore/restoreFrame` 全链路；失效 profile 不恢复。
- Compose 截图：扩展现有 Roborazzi 管线渲染 `StageHudCard` 的 AIM_TR / 拒绝态 / 已完成调整态；`StageCalibrationContent` 已被 `StoreScreenScreenshotTest` 引用，抽卡时保持不依赖 Spatial CompositionLocal。

只能真机 / 设备测试（列入 SPEC §12 D/G/I 验收，本计划不勾选）：

- PlaneTracking 订阅 + 3.5 s 快照竞争、HMD 50 ms 循环与时间戳一致性、平面识别时延；三点倒计时与扳机 / 空格 / 裸手三路径端到端。
- 100 mm 打印格尺测误差 ≤3 mm、偏差 ≤5 mm（亮白纸 / 深色卡纸 / 浅色墙面 × 光照）；3D 准星亮 / 暗背景可见性：移植 B `TracingDeviceTest` 两例到新建 `app/src/androidTest`（含 `QuietTestRunner` 与准星像素断言）。
- AttachmentPanel / 相机锚定与回退、Stage Back/B/Esc、协程与 provider 停止（logcat 无持续循环）、W2 开关 30 次、30 分钟 soak 与 force-stop 恢复。

## 7. 依赖对比（A 与 B 的 `app/build.gradle.kts`）

两者 catalog 基线相同：AGP 8.13.2、Kotlin 2.1.20、compileSdk/targetSdk 35、Java 11、`platform(com.pico.spatial:bom:6.3.4)`，且七个 Spatial 制品坐标完全一致：`com.pico.spatial.core:core`、`com.pico.spatial.foundation:foundation`、`com.pico.spatial.ui:platform`、`com.pico.spatial.ui:foundation`、`com.pico.spatial.ui:design`、`com.pico.spatial.sense:sense`、`com.pico.spatial.tracking:tracking`；`configurations.all` 的四个 androidx.compose 排除也相同。

B 用到而 A 尚未直接引用的 API 全部落在上述已声明制品内，**不需要新增任何 Spatial 依赖，版本天然与 A 现有 BOM 6.3.4 一致**：

| 移植 API | 所属已声明制品（A catalog 别名） |
| --- | --- |
| `PlaneTrackingManager` / `PlaneAnchor` / `AnchorUpdate` / `TrackingState` | `com.pico.spatial.sense:sense`（`spatial-ui-sense`） |
| `HMDTrackingProvider` / `HMDTrackingData` / `DataProvider` | `com.pico.spatial.tracking:tracking`（`spatial-ui-tracking`） |
| `SpatialView` / `SpatialViewAttachments` / `panelSize` / `enableSpatialHittestProvider` | `com.pico.spatial.ui:foundation`（`spatial-ui-foundation`） |
| `SpatialViewContent` / `Entity` / `TransformComponent` / `AnchorEntity` / `AnchorComponent` / `AnchorTarget` / `Matrix4` / `Quat` / `Transform` / `Vector3` / `Vector4` / `Cancellable` | `com.pico.spatial.core:core`（`spatial-core`） |
| `Stage` / `Immersion` DSL、`LocalSpatialNavigator` / `openStage` / `OpenStageResult` / `StageStyle` / `UpperLimbRenderMode` / `SpatialLaunchActivity` | `com.pico.spatial.ui:platform`（`spatial-ui-platform`） |
| `PicoTheme` / `Button` / `Slider` / `Text` | `com.pico.spatial.ui:design`（`spatial-ui-design`） |

非 Spatial 的可选差异：B 显式依赖 `androidx.activity:activity-compose:1.10.1`（仅为 `TraceScene.StageBack` 的 `BackHandler`）；A 的返回路由已由 `LaunchActivity` 的 `OnBackInvokedCallback` + `closeStage()` 统一处理，推荐 Stage 内不引 `BackHandler`，故不加该依赖；若移植时保留 `StageBack`，则在 `gradle/libs.versions.toml` 加 `androidx-activity-compose = "1.10.1"`（androidx 版本，不受 Spatial BOM 约束）。B 的 `androidTestImplementation androidx.test:runner:1.7.0`、`androidx.test.ext:junit:1.3.0` 与 `testInstrumentationRunner` 仅在新建 `app/src/androidTest` 时按 B 坐标新增（不进 APK）。A 已有的 JUnit / org.json / Roborazzi / Robolectric 测试依赖与本次接线互补，无需改动。

## 8. 实施步骤（建议顺序，每步可独立提交）

1. **核心桥接与状态扩展**：改 `core/CoreModel.kt`（`calibFeedback` 字段、`CalibrationRestored` 载荷）、`core/SessionReducer.kt`（feedback / restored 套用 adjustments / 重标清 profile 分支）、`state/TraceSessionController.kt`（hydration 载入 profiles、profile 保存 / 失效 / 删除、接线方法）、`data/TraceAppContainer.kt`（`saveProfilesAsync` / `deleteProfileAsync`）；新增 `core/StageLayout.kt`（`fittedPixelMeters` 等纯布局数学）与 `spatial/stage/CalibrationBridge.kt`（machine 结果→意图事件）；补 JVM 测试。
2. **跟踪层移植**：新增 `spatial/stage/TraceStageTracker.kt`（Adapted 头：订阅 / 快照 / 竞争 / Mutex / 50 ms 循环 / 头姿 / 网格展开 / 失效裁决）与 `spatial/stage/StageRaycast.kt`；`CalibrationBridge` 接 `CalibrationMachine`；JVM 测桥接与倒计时调度（假时钟）。
3. **场景与渲染移植**：新增 `spatial/stage/StageReticlePanel.kt`、`spatial/stage/StageScene.kt`（SpatialView 三面板 + ECS 生命周期 + 相机锚定回退）、`ui/stage/PaperOverlay.kt`（alpha / 旋转 / 拟合 / ColorMatrix / 增强位图）、`ui/stage/StageReferenceBitmap.kt`；着色复用 `core/LineArt.kt`。
4. **Stage UI 接线**：抽 `ui/stage/StageHudCard.kt`（保留 `StageCalibrationContent` 签名与截图测试），改 `ui/stage/PaperStageScreen.kt` 挂载 `TraceStageRuntime` + `StageScene`、倒计时按钮、键盘等价通道、反馈与错误态；`ui/TraceApp.kt` 的 Stage 声明（id / immersion 已与 B 一致）无需改。
5. **profile 闭环与恢复**：接通保存 / 恢复 / 失效落盘 / 重标删除，RESTORED 套用 adjustments；补 profile 往返与恢复 JVM 测试、Stage HUD 截图帧。
6. **测试与门禁**：跑 `./gradlew --offline assembleDebug testDebugUnitTest` 与 `assembleDebugAndroidTest`（先建 androidTest 移植设备像素测试；不运行 adb）、`node tools/spatial-lint/cli.mjs --strict`、IP / 许可门禁；在 `THIRD_PARTY_NOTICES.md` 把已移植文件从「快照对照」更新为「已移植并带 Adapted 头」；真机验收留待设备轮，本文不勾选。
