# Third-Party Notices / 第三方声明

TraceSpace（临摹台，`io.github.boulea7.tracespace`）产品代码与 16 张内置原创
线稿以 **Apache License 2.0** 发布（见根目录 [`LICENSE`](LICENSE)）。本文件登记
随仓库分发或在构建 / 素材管线中复用的第三方代码、字体与素材许可。

最后更新：2026-12-04（评审修复轮：许可一致性 + MIT 内核快照 vendoring）。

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
（`Geometry.kt`、`CalibrationMachine.kt`、`Profile.kt`、`Codec.kt` 等）是按
`docs/SPEC.md` §7.3 冻结公式独立重写的纯 Kotlin 实现，不依赖 PICO 类型，
并由 96 个 JVM 单元测试锁定边界语义；其中 `CalibrationRules.coversPoint`
已与冻结内核对齐：法线取第一个三角形，射线求交遍历全部索引三角形并取最近命中。
Stage 运行时接线（Day6 里程碑）将按 SPEC §9 的分层把内核最小补丁以
`dev.spacepro.tracing.kernel` 原包形式引入 `app` 源码集，文件头保留本声明、
来源 commit 与 MIT 许可；数学 / 跟踪 / 准星 / 渲染不做产品化改写。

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
