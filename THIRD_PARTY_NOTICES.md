# Third-Party Notices / 第三方声明

TraceSpace（临摹台，`io.github.boulea7.tracespace`）产品代码与 16 张内置原创
线稿以 **Apache License 2.0** 发布（见根目录 [`LICENSE`](LICENSE)）。本文件登记
随仓库分发或在构建 / 素材管线中复用的第三方代码、字体与素材许可。

最后更新：2026-12-04（MR 运行时接线轮：参考内核已移植进 `app` 源码集，直接移植文件头均带 Adapted 声明）。

## 1. Vendored MIT 标定内核（`third_party/tracing-kernel/`）

以下参考实现来自同一作者维护的只读参考套件
[`pico-space-pro-kit`](https://github.com/Boulea7/pico-space-pro-kit)
（本地快照路径 `~/Developer/Personal/pico-space-pro-kit`），上游快照 commit：

- **`564f960658dfb8496219bfaf56e196412d5e2b40`**（短 SHA `564f960`，
  `docs(wireless): distinguish background policy from DNS configuration`）

许可：**MIT License**，Copyright (c) 2026 Boulea7。完整许可文本见
[`third_party/tracing-kernel/LICENSE-MIT`](third_party/tracing-kernel/LICENSE-MIT)。

原样冻结的快照文件（不参与本仓 Gradle 编译，仅作为 Stage 集成步骤的移植来源与
语义对照）：

| 快照路径 | 上游来源 | 用途 |
| --- | --- | --- |
| `third_party/tracing-kernel/upstream/tracing/TraceGeometry.kt` | `examples/tracing-table/.../dev/spacepro/tracing/TraceGeometry.kt` | 三点 frame、覆盖校验、冻结常量 |
| `third_party/tracing-kernel/upstream/tracing/TraceTracking.kt` | 同目录 `TraceTracking.kt` | PlaneTracking / HMD 头姿 50 ms 跟踪循环、索引网格展开 |
| `third_party/tracing-kernel/upstream/tracing/TraceScene.kt` | 同目录 `TraceScene.kt` | `SpatialView` + `AttachmentPanel` 米制纸面叠加、准星 |
| `third_party/tracing-kernel/upstream/tracing/TraceReticle.kt` | 同目录 `TraceReticle.kt` | 开口双色准星几何与对比校验 |
| `third_party/tracing-kernel/upstream/tracing/TraceControls.kt` | 同目录 `TraceControls.kt` | Stage HUD 控件 |
| `third_party/tracing-kernel/upstream/tracing/ReferenceImage.kt` | 同目录 `ReferenceImage.kt` | 参考位图解码 / 绘制参数 |
| `third_party/tracing-kernel/upstream/tracing/TracingApp.kt` | 同目录 `TracingApp.kt` | `Stage(id="TracePaperStage", immersion=Immersion(0,0,100))` 已验证形态 |
| `third_party/tracing-kernel/upstream/measure/Geometry.kt` | `examples/spatial-measure/.../dev/spacepro/measure/Geometry.kt` | 空间测量几何（Möller–Trumbore / 网格求交对照） |

当前产品核心 `app/src/main/kotlin/io/github/boulea7/tracespace/core/`
（`Geometry.kt`、`CalibrationMachine.kt`、`Profile.kt`、`Codec.kt`、
`StageLayout.kt` 等）是按 `docs/SPEC.md` §7.3 冻结公式独立重写的纯 Kotlin
实现，不依赖 PICO 类型，由 25 个测试类 185 个 JVM 用例锁定边界语义
（2026-12-04 实测 0 failures / 0 errors）；其中三角形覆盖与头部射线求交
已与冻结内核对齐：法线取第一个三角形，射线遍历全部索引三角形并取 8 m 内
最近命中。

MR Stage 运行时接线已于 2026-12-04 在分支 `claude/wire-mr-runtime` 落地
（接线方案与分层见 [`docs/RUNTIME_WIRING.md`](docs/RUNTIME_WIRING.md)）：
参考内核的跟踪 / 几何 / 准星 / 场景 / 位图语义按原算法移植进 `app` 源码集，
包名与状态桥接改为 TraceSpace 分层；每个直接移植文件的文件头均注明
`Adapted from pico-space-pro-kit examples/tracing-table (MIT)`、快照路径、
上游 commit `564f960658dfb8496219bfaf56e196412d5e2b40` 与
Copyright (c) 2026 Boulea7 / MIT。移植落点对照：

| 移植文件（`app/src/main/kotlin/io/github/boulea7/tracespace/`） | 上游来源（`third_party/tracing-kernel/upstream/`） |
| --- | --- |
| `spatial/stage/PicoStageTrackingSources.kt`、`StageTrackingSources.kt`、`StageTrackingModel.kt`、`StageTrackingRunner.kt`、`StagePlaneRoom.kt`、`StageAnchorMesh.kt` | `tracing/TraceTracking.kt`：PlaneTracking 订阅 / 3.5 s 快照竞争 / 进程级 Mutex / 50 ms HMD 循环 / finally 释放顺序 / basis 与索引三角形展开 |
| `spatial/stage/StageRaycast.kt` | `tracing/TraceTracking.kt` + `measure/Geometry.kt`：8 m 有界头部射线最近命中 |
| `core/StageLayout.kt`、`spatial/stage/StageScene.kt`、`spatial/stage/StagePaperPanel.kt` | `tracing/TraceScene.kt`：米制纸面变换链（1 mm 抬升、frame/0.5 m 缩放、旋转保比例）、三 AttachmentPanel、ECS 生命周期与 close 清理、HUD 相机锚定 `(0,-0.31,-1.35)` 与失败回退 |
| `spatial/stage/StageReticlePanel.kt` | `tracing/TraceReticle.kt`：四段矩形刻线几何、8 mm / 0.12 m 比例与暗线 + 亮衬双色 |
| `ui/stage/StageReferenceBitmap.kt` | `tracing/ReferenceImage.kt`：2048 长边 / 软件解码 / sRGB / IO 加载与回收 |
| `ui/stage/PaperStageScreen.kt`（暂停 / 恢复生命周期段，函数 KDoc 与文件头注记） | `tracing/TracingApp.kt`：`PaperStage` 的 `LocalLifecycleOwner` RESUMED 观察 + `LaunchedEffect(active) { tracker.run() }` |

`spatial/stage/CalibrationBridge.kt`、`StageProfileBridge.kt`、
`TraceStageRuntime.kt` 与 `ui/stage/StageLineArtEnhancer.kt` 是 TraceSpace
自有的编排 / 状态桥接 / 位图缓存代码，复用上述移植语义与 `core` 冻结规则，
不构成上游代码复制。真机 PlaneTracking / HMD 联调、100 mm 精度与 30 分钟
soak 尚未验收，README「当前进度」中对应复选框保持未勾选。

## 2. 字体

- `tools/fonts/NotoSansSC-VF.ttf`：Noto Sans SC 可变字体，版权归 Google /
  Adobe 等 Noto 作者，以 **SIL Open Font License 1.1** 发布；许可文本见
  `tools/fonts/NotoSansSC-OFL.txt`，来源与说明见 `tools/fonts/README.md`。
  该字体仅用于仓库内图标 / 海报生成脚本（开发期素材管线），**不打包进 APK**；
  应用内文字使用 PICO Spatial SDK 设计系统字体。

## 3. 音频

- `app/src/main/assets/audio/spatial_commit_cue.wav` 由本项目
  `tools/gen_commit_cue.py`（仅 Python 标准库）代码合成，以 **CC0-1.0**
  贡献至公有领域（https://creativecommons.org/publicdomain/zero/1.0/ ）。
- 界面反馈同时调用 PICO Spatial SDK 自带系统音效
  （`SpatialAudioEffectPlayer.playSystem(...)`），属于 SDK 运行时能力，
  不随本仓分发音频文件，适用 PICO Spatial SDK 专有 EULA。

## 4. 图标 / 海报 / 设计令牌

- 应用内全部界面图标为项目自绘 Compose `ImageVector` 线性矢量
  （`ui/components/TraceIcons.kt`），随产品代码 Apache-2.0 发布；不使用
  emoji 作为图标，不复制第三方图标包。
- 启动器 R1001 三层图标、SDF 掩码、`store/icon-1024.jpg` 与
  `store/poster-2560x1440.jpg`、`store/detail-1.jpg`、
  `store/square-poster-1024.jpg` 由本仓 `tools/make_icon.py` /
  `tools/make_poster.py` 离线生成；图标源 `store/source/icon-source-1024.png`
  由 `tools/draw_icon_source.py` 用 Pillow 手绘（白色玻璃描图纸 + Jade
  `#1B6458` 圆内三角 + 三点标定圆点），海报 mock 沿用 TraceSpace 色板
  （宣纸暖白 `#F7F4EC`、Jade `#1B6458`）与银杏 / 描图角标母题；全部生成
  产物随产品代码 Apache-2.0 发布。脚本工具链源自 VibeLab Starter（同作者，
  Apache-2.0 脚手架）并已按 TraceSpace 品牌本地化。
- 白色液态玻璃主题令牌落地自项目自有 White Liquid Glass v1 设计系统
  （`pico-design-lab/glass/v1/compose/GlassTokens.kt`，同一作者），色板按
  SPEC §4 冻结值重落。

## 5. 平台 SDK 与构建依赖

- **PICO Spatial SDK 6.3.4**（`com.pico.spatial:*`，BOM `6.3.4`）为
  PICO 专有许可的平台 SDK，仅在构建时从配置的 PICO 制品镜像拉取，
  不提交 SDK 二进制；运行时能力（窗口 / Stage / 平面跟踪 / 设计组件 /
  系统音效）适用 PICO 相关许可与设备条款。
- Android Gradle Plugin 8.13.2、Kotlin 2.1.20、AndroidX、JUnit 4.13.2、
  org.json 20240303 等构建 / 测试依赖均为 Apache-2.0 / MIT / EPL 等
  宽松许可，详见各依赖上游。
- 素材库 `pico-asset-library` 的 CC0 提示音已核验但当前版本未使用；
  若后续引入，将在 `ASSET_CREDITS.md` 逐件登记来源 URL 与许可。
