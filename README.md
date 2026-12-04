# 临摹台 TraceSpace

临摹台（TraceSpace，包名 `io.github.boulea7.tracespace`）是面向 PICO Space Pro 与 Vibe Lab 的**离线 MR 空间临摹 / 墙绘起型投影台**：从内置 16 张原创线稿、SAF 本地图片（含 U 盘）、系统分享或 GazeDrop 收件目录选图，用三点标定把半透明图层按真实米制尺寸对齐到纸面 / 墙面，再调节透明度、大小、旋转、线稿色与增强、网格、锁定与锚点恢复。完整范围以 [`docs/SPEC.md`](docs/SPEC.md) 为准。

- Kotlin 2.1.20 + AGP 8.13.2 + PICO Spatial SDK 6.3.4（Spatial Compose），JDK 21 构建（云端 JDK 17 兼容）
- `arm64-v8a`，`compileSdk/targetSdk = 35`，`minSdk = 32`
- 离线、无账号、不申请 `INTERNET`；相机 / 透视只用 PICO 公开 API（透视由系统 VST 合成）
- 默认简体中文，可即时切换 English；白色液态玻璃界面；可点区域 ≥ 60 dp

## 截图与物料 / Screenshots

宽幅海报（2560×1440，Vibe Lab 必填横图）：

![TraceSpace 临摹台宽幅海报：PICO Space Program 参赛作品，W1 图库与 W2 调整控制台双窗](store/poster-2560x1440.jpg)

| 1024×1024 赛事方海报 | 2560×1440 功能详情图 |
| --- | --- |
| ![临摹台 TraceSpace 1024 方海报与应用图标](store/square-poster-1024.jpg) | ![带「示意」徽标的 MR 描图合成详情图：三点 L 角标定与银杏线稿投影（程序合成，非真机截图）](store/detail-1.jpg) |

> 宽海报与方海报由 `tools/make_poster.py` 用 Pillow + 捆绑 OFL 字体排版，海报内嵌界面帧是 Roborazzi + Robolectric 在 JVM 渲染的**真实 Compose 图库帧** `store/screens/real-library-zh.png`（非头显截图，整帧 contain 取景不裁切），方海报同时嵌入当前 `store/icon-1024.jpg`。图标源 `store/source/icon-source-1024.png` 由
> `tools/draw_icon_source.py` 手绘（白色玻璃描图纸 + Jade 圆内三角 + 三点标定
> 圆点），经 `tools/make_icon.py` 生成 R1001 三层图标与 `store/icon-1024.jpg`。
> 上表右栏 `store/detail-1.jpg` 是 `tools/make_mr_composite.py` 产出的程序合成 MR 示意图（常驻中英「示意 / Illustration」徽标，非真机截图；母版 `store/detail-mr-tracing.jpg`，纸面 / 纹理来源台账见 [`store/source/PAPER_SOURCES.md`](store/source/PAPER_SOURCES.md)）；上传详情组共 7 张，`detail-2..7` 由 `tools/make_detail_series.py` 从 `store/screens/real-*.png` 的 15 张真实 JVM Compose 帧取景生成（detail-7 同槽左右双锁定帧；库帧砖顶经 `soften_library_grid_peek` 柔化，双窗海报的 W1 库帧在 `compose_dual_windows` 内同样先柔化），叙事顺序、尺寸与再生命令见 [`store/README.md`](store/README.md)。
> 参赛冻结前仍需补拍 PICO Space Pro 真机 2560×1440 截图（MR 描图 hook、选图、A4 校准页、三点标定、W1+W2 双窗）替换 / 补充合成槽位，清单见 [`store/README.md`](store/README.md) 末尾的设备里程碑。

## 当前进度

- [x] 仓库脚手架（VibeLab Starter 壳、Manifest、R1001 三层图标、CI、Vibe Lab 清单与工具）
- [x] `docs/SPEC.md` v1.0 实现基线
- [x] **纯 Kotlin 领域核心 `io.github.boulea7.tracespace.core` + JVM 单元测试**
- [x] **空间界面步骤**：W1 图库台（16 张程序化原创线稿网格、SAF / GazeDrop / 分享导入与私有副本、空态 / 错误态）、W1 校准页（A4 300 dpi PNG 实时渲染 + FileProvider 分享）、W1 设置（中英即时切换、实底面板 / 大字号 / 减少动效、触觉 / 音效 / 准星开关、默认线稿色与不透明度、关于）、自研 `TraceCopy` 双语表与键齐全测试
- [x] **W2 独立第二窗口** `tracespace_console`（620×720 Planar，固定 id 幂等开关）：标定状态卡 + 全部调整控件（透明度 / 大小 / 旋转步进与键盘 ±1°/±5°、五色板、线稿增强、隐藏、锁定、重标二次确认），与 W1 共享进程级 `TraceSessionController`（StateFlow + reducer）实时同步
- [x] 白色液态玻璃主题令牌 `tokens/TraceTokens.kt`（落地 Glass v1 颜色 / 圆角 / 间距 / 字阶 / 反光边 + SPEC 冻结 Jade 纸色板）；提交时刻触觉 / 音效（设置可关，hover 零反馈）；Android 13+ `OnBackInvokedCallback` 路由（W2 关闭 → Stage 退出 → 页面返回 → 退出）；`ASSET_CREDITS.md` 登记代码合成 CC0 提示音
- [x] **评审修复轮（2026-12-04）**：W1 布局预算重排（玻璃铺满容器、单一内边距、卡片缩略图统一 120 dp、Adaptive 220 dp 网格、底部单一 60 dp 主 CTA Dock、删除钮 48 dp 命中）；可点区域 ≥ 60 dp；选图取消与启动失败区分（`PickerResult(uri, cancelled)`）；导入解码校验（长边 ≤ 2048 采样、缩略图失败回滚半成品）；覆盖判定遍历索引网格全部三角形（Möller–Trumbore 最近命中 + 1 mm 容差）；导航历史对齐 starter（根 Tab 清栈，仅隐私页为下钻）；语言切换改为一次性 toast（不再污染持久状态文案）；新增中英双语 `docs/PRIVACY.md` 与应用内隐私页（设置 → 关于 → 隐私政策）；根 `LICENSE` 更正为 Apache-2.0 全文，MIT 参考内核快照入 `third_party/tracing-kernel/` 并建 `THIRD_PARTY_NOTICES.md`；品牌银杏图标 / 海报重生成并通过 R1001 `--check`
- [x] **上架物料定稿轮（2026-12-04）**：新增 `tools/draw_icon_source.py`，用 Pillow 4× 超采样手绘 1024 透明源 `store/source/icon-source-1024.png`（白色液态玻璃描图纸 + Jade `#1B6458` 圆内三角几何 + 三点标定圆点，无文字 / emoji）；`tools/make_icon.py --accent '#1B6458'` 重生成 R1001 三层图标 / SDF 掩码 / 启动器 PNG / `store/icon-1024.jpg`（`--check` 输出 `check: OK`，FAIL=0 WARN=0，最小卡边距 15.1% PASS，R1001 内切圆 alpha=255 红线通过）；`tools/make_poster.py` 重生成 2560×1440 宽海报、`store/detail-1.jpg` 与 1024 方海报（标题「临摹台」）；新增根 [`PRIVACY.md`](PRIVACY.md) 双语隐私政策与本 README 截图位；`vibelab.yaml` 标签沿用官方枚举 `vibelab_server_vibe_app_tag_education`、描述首行保留赛事前缀、`ai_tool: Claude Code`、`ai_model` 如实写「Claude（Haiku 与 Opus 混合）」、`repo_url` 为 `https://github.com/Boulea7/tracespace-xr`；官方 `vibelab_check.py` 汇总 **PASS 21 · WARN 0 · FAIL 0**
- [x] **`TracePaperStage` Stage 声明与 HUD 外壳**：`TraceApp` 注册 `Stage(id="TracePaperStage", immersion=Immersion(0,0,100))`，`PaperStageScreen` 含状态徽标 / 角点进度 / 状态文案、四角 Jade 角点引导、底部 556 dp 玻璃 HUD（打开控制台 / 退出舞台，均 60 dp）与返回路由；Stage 可由 W2「进入 MR 舞台」打开（评审轮的 120 dp 居中屏幕准星在接线轮由 `StageScene` 的头部射线 3D 开口准星取代，避免双准星，见下条）
- [x] **`TracePaperStage` MR 跟踪运行时已接线（2026-12-04，分支 `claude/wire-mr-runtime`）**：MIT 参考内核原样快照入库 `third_party/tracing-kernel/upstream/`（8 个上游源文件 + `LICENSE-MIT`，登记于 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)，上游 commit `564f960658dfb8496219bfaf56e196412d5e2b40`）；按 [`docs/RUNTIME_WIRING.md`](docs/RUNTIME_WIRING.md) 把 PlaneTracking 订阅 / 3.5 s `loadAllAnchors` 快照竞争 / 进程级 Mutex / 50 ms HMD 头姿循环与 finally 释放顺序、索引三角形展开与 8 m 头部射线、四段双色开口准星、`SpatialView` 三 AttachmentPanel 米制纸面叠加（法线抬 1 mm、scale=frame/0.5 m、旋转保比例、alpha / ColorMatrix 五色着色 / 增强位图）逐段移植到 `app/src/main/kotlin/io/github/boulea7/tracespace/spatial/stage/` 与 `ui/stage/`，直接移植文件头均注明 `Adapted from pico-space-pro-kit examples/tracing-table (MIT)`；取点唯一派发点经 `CalibrationBridge` 喂纯 Kotlin `CalibrationMachine`，再由共享 `TraceSessionController` 统一状态，覆盖 1.8 s 拒绝反馈窗、10 s 头姿中断宽限、标定 profile 保存 / 跨会话恢复 / 失效落盘 / 重标删除与跟踪不可用降级。JVM 测试增至 **25 个测试类 185 用例（0 failures / 0 errors / 0 skipped）**；JDK 21 离线 `./gradlew --offline testDebugUnitTest assembleRelease` `BUILD SUCCESSFUL`，release APK 24.44 MiB 通过官方 `vibelab_check.py` 全部 APK 检查（汇总 **PASS 27 · WARN 1 · FAIL 0**）
- [x] **定稿对齐轮（2026-12-04，Item 1–4）**：角点进度改 1 基（`CoreModel.cornerProgressNumber`：首点「角点 1/3」、AIM_TR「角点 2/3」、CALIBRATED/RESTORED「角点 3/3」；0 基 `cornerIndex` 仍驱动 `CornerGuide` 与重取可见性；提交 `daf8b5d`，新增 `CornerProgressNumberTest` 与完整性断言）；首次标定前新增应用内权限说明门 `ui/PermissionRationale.kt`（`PermissionRationaleOverlay` 复用 `TraceConfirmOverlay`，`StageLaunchGate` 统一 W1 图库 Dock 与 W2 CTA 入口，NEED_PERMISSION 错误条提供「打开系统设置」出口；提交 `2487020`，新增中英权限帧）；按定稿替换全部引导 / 标定 / 分享 / 关于 / 动效文案，中文品牌词统一「临摹台」、EN 导航 `Calibration`，新增 CALIBRATED/RESTORED 专属琥珀 `calibDoneHint`（提交 `35c960b`，新增 `TraceCopyWordingTest`）；商店物料全量对齐（Item 2 提交）：修复 `TraceButton` 文本 `Modifier.weight(1f)` 默认 fill 导致 wrap-content 按钮被拉伸 / 权重列塌陷 / 库网格零高的回归（改 `weight(1f, fill=false)`），11 张真实帧重录并逐张 Read 目检，锁定两帧滚动偏移按 1 px 几何定稿（132 / 792），`detail-7` 改双锁定框、`detail-4` 加真实 HUD / JVM 占位背景说明与角点 2/3 caption，新增 `soften_library_grid_peek` 与 `tools/test_store_seam.py`（Python 套件 81 测试），重生成 detail-1..7 与海报，同步 `store/README.md`、`vibelab.yaml`、`docs/SPEC.md`（W1 1120×820）与本 README。
- [x] **玻璃分段控件 + W1/W2 双窗海报轮（2026-12-04，工作流 Item 1–4；提交 `46ff788` / `4ebdd05` / `c0d59ba` / `7f3cf24`）**：`tools/make_poster.py` 新增 W1+W2 双窗英雄合成（`paste_glass_window`：contain 取景 + 圆角遮罩 + 高斯投影 + 白 235/ Jade 64 双层描边；`compose_dual_windows` 固定 W1 盒 `(1150,330,2150,1062)` r44、W2 盒 `(1930,290,2536,1010)` r36，W1 帧先经 `soften_library_grid_peek`），页脚与海报 mock 词标统一为「TraceSpace 临摹台」与中英双语 footer（`INK_SECONDARY`），CLI 新增 `--console-screenshot` / `--no-dual-window`（默认自动取 `store/screens/real-console-ink-zh.png`），新增 `tools/test_make_poster_dual.py` 8 个 Pillow 用例（双窗几何 / 阴影 / 重叠 / JPEG 限幅 / CLI）并按 `store/README.md` 再生命令重生成宽海报与 detail-2/3；W1 根导航与图库筛选改用新组件 `ui/components/TraceSegmented.kt` 的 `TraceSegmentedControl`（60 dp 玻璃胶囊轨、白色拇指、`TraceSegmentOption(label, icon)`，根导航 `Role.Tab` 三档带图标、图库筛选 `Role.RadioButton` 三档），语言按钮降为 `TraceTone.SECONDARY`，EN 墨色摘要修正（`InkColor.summaryNameEn`：InkBlack 显示 `Ink`，其余用英文名），库卡删除钮 `contentDescription` 改用 `copy.removeReference`，新增 `InkColorSummaryTest` 3 例并重录中英库帧；纸白对比度兜底统一到 `AdjustmentsRules.paperWhiteFallback`（选中纸白时开启线稿增强且不透明度取 `PAPER_WHITE_FALLBACK_PERCENT=85` 与现值较大者，用户已设的 92% / 其他墨色等全部保留），`ConsoleWindow` 色板与 Stage 快捷行 / HUD 接入同一策略并显示 4.2 s 双语 `paper_white_contrast_hint`（Polite live region），新增 `PaperWhiteContrastPolicyTest` 4 例；Stage 恢复三修——`TraceSessionController.adjustmentsTouchedInSession` 标志使 `CalibrationRestored` 携带的恢复快照不再覆盖会话内已调参数、`markCorner` 在恢复等待期收到手动取点即 GAVE_UP 中止等待并走正常取点、拒绝反馈窗 `STAGE_FEEDBACK_WINDOW_MS` 1.8 s→3.5 s（`docs/RUNTIME_WIRING.md` 同步），并修复新回归测试暴露的接线缺陷（拒绝反馈发射的状态曾被 `onControllerStateChanged` 误判为 RecalibrateConfirmed 而 `resetCalibrationFlow()` 取消反馈清除计时；重标判定增加 `calibFeedback == null` 条件），`TraceStageRuntimeProfileTest` 新增 4 个运行时用例。全量 JVM 实测 **31 测试类 / 222 用例 / 0 failures / 0 errors / 0 skipped**，Python 工具套件 **91 tests OK**。
- [ ] **`TracePaperStage` 待真机验收（Day6–10 设备里程碑；本轮不勾选、不运行 adb）**：PICO Space Pro 真机上 PlaneTracking 订阅与 3.5 s 快照竞争、HMD 50 ms 循环与时间戳一致性、平面识别时延；三点标定倒计时 / 扳机 / Space / 裸手取点端到端；打印 100 mm 校准格实测误差 ≤3 mm、偏差 ≤5 mm（亮白纸 / 深色卡纸 / 浅色墙面 × 光照）；3D 准星亮暗背景可见性、相机锚定 HUD 与固定坐标回退、Stage Back/Esc、provider 停止后 logcat 无持续循环、W2 开关 30 次、**30 分钟 soak** 与 force-stop 后 profile 恢复；并补真机 2560×1440 MR 截图替换 `store/detail-1.jpg` 等程序合成 / JVM 帧物料（合成图继续保留「示意」标注，不得冒充真机截图）
- [ ] 16 张原创线稿 SVG / VectorDrawable / catalog 母版三处齐备、真机验收截图替换品牌 mock 海报与 30 分钟 soak
- [x] 仓库已配置公开 origin 并推送基线（2026-12-04 核对：`origin = https://github.com/Boulea7/tracespace-xr.git`，`origin/main` 位于 `c9bacca`；本工作流 Item 1–4 提交 `daf8b5d` / `2487020` / `35c960b` 及商店对齐提交尚在本地 `main` 领先，按任务约束不执行 push、不加 remote / tag；推送后续提交并冻结 40 位 commit SHA 需用户授权）

## 领域核心（`app/src/main/kotlin/io/github/boulea7/tracespace/core`）

不依赖任何 Android / Compose / PICO 类型，可直接在 JVM 测试：

| 文件 | 职责 |
| --- | --- |
| `CoreModel.kt` | `AppLanguage`、`InkColor`（SPEC 冻结五色）、`SourceKind`、`CalibrationStatus/Step/Error`、`Adjustments` + clamp 规则、`TraceSettings`、`ReferenceItem`、`TraceSessionState`、状态文案键 |
| `Geometry.kt` | `Vec3`、`PaperFrame.fromMarks`（SPEC §7.3 冻结公式）、`CalibrationConstants`（2 cm–3 m 边限、300 ms 姿态新鲜、1 mm 漂移、0.42 直角容差、5 mm/1 mm 覆盖）、三角形覆盖求交 |
| `CalibrationMachine.kt` | 三点标定不可变状态机：有效命中 → 姿态新鲜 → 同平面 → 边限 → 偏斜 → 高度，精确拒绝原因与重试 / 重取 / 中途失效 |
| `Timing.kt` | 可注入 `Clock`、`Countdown`（3 s 取点）、`TwoStepConfirm`（3 s 重标确认）、`RecoveryMonitor`（300 ms / 10 s 边界）、`DebounceGate`（120 ms） |
| `LineArt.kt` | Rec.601 亮度、增强阈值曲线、五色着色端点、灰度 / 反相、Sobel 边缘、强度缓存桶 |
| `Practice.kt` | 暂停感知练习计时器 `PracticeSession`、`PracticeRecord`、跨天 `PracticeCalendar` 与 `PracticeStats`（今日 / 近 7 天 / 连续天数 / 汇总） |
| `Profile.kt` | `CalibrationProfile`、`AnchorTransform` 局部↔世界往返、`AnchorCodec.canRestore`（移动 / 覆盖 / 失效前置校验） |
| `Codec.kt` | 全部模型的 org.json 序列化（schemaVersion=1，坏条目跳过 / 越界 clamp） |
| `Store.kt` | `JsonFileStore`：`*.tmp` → fsync → 原子 rename、`.bak` 轮转、主→备→默认恢复、`*.corrupt-<ts>` 隔离、迁移链；`TraceStore` 门面管理 `settings/library/profiles/practice.json` |
| `Library.kt` | 16 张原创线稿权威目录（id / 中英名 / 分类 / Apache-2.0）与图库增删规则（内置不可删） |
| `SessionReducer.kt` | `TraceIntent` + `TraceSessionReducer`：clamp 不变量、锁定守卫（锁定后仅隐藏 / 解锁可用）、标定状态迁移、参考与窗口生命周期 |

测试位于 `app/src/test/kotlin/io/github/boulea7/tracespace/`（31 个测试类，222 个用例；2026-12-04 玻璃分段 / 双窗海报轮实测 XML 汇总 0 failures / 0 errors / 0 skipped），覆盖关键路径与边界：跨天聚合 / 连续天数、暂停恢复计时、主文件损坏从 `.bak` 恢复、主备皆坏隔离、高 schemaVersion、clamp 与锁定、五类标定错误、几何边界值与**索引网格多三角形覆盖遍历**（首三角形退化 / 点仅落在第二三角形 / 法向偏移容差）、codec 往返与坏 JSON 回退，以及双语键齐全性（`TraceCopyCompletenessTest`，含角点 1 基断言 `cornerProgress(1)=角点 1/3`、`(3)=角点 3/3` 与 EN `Corner 1/3`/`Corner 3/3`）、定稿文案锁定（`TraceCopyWordingTest`：品牌词「临摹台」、EN `Calibration`、`calibDoneHint` 口径）、角点序号纯函数（`CornerProgressNumberTest`）、五色英文名摘要（`InkColorSummaryTest`：InkBlack 的 EN 摘要为 `Ink` 而非 `Ink Black`，其余色用 `displayNameEn`）、纸白对比度 fallback（`PaperWhiteContrastPolicyTest`：默认纸白 → 增强开 + 不透明度 0.85；用户已设 0.92 / 其他墨色 / 强度 64 等现值保留；锁定 / 隐藏配置只改这两个字段）与校准页 100 mm = 1181 px 几何常量（`CalibrationSheetSpecTest`）。MR 接线轮新增 Stage 层 JVM 测试：`StageLayoutTest`（`fittedPixelMeters` 五角度拟合、1 mm 抬升与准星比例）、`StagePlaneRoomTest`（订阅房间、3.5 s 快照竞争集合、REMOVED 遗忘、1 mm 漂移裁决、索引三角形展开）、`StageRaycastTest`（8 m 有界最近命中与退化三角形）、`StageReticleRectTest`（四段刻线像素边界）、`StageTrackingRunnerTest`（假平面 / 头源驱动 50 ms 循环、快照与 finally 释放顺序、生命周期暂停重建）、`CalibrationBridgeTest`（三步推进 intent 序列、五类拒绝只发 feedback、完成 profile 字段映射、失效原因映射）、`StageProfileBridgeTest` 与 `TraceStageRuntimeProfileTest`（basis 四点契约、profile 往返 / 恢复 / 失效落盘 / 重标删除、10 s 头姿宽限，以及玻璃轮新增 4 例：会话内调整经 `adjustmentsTouchedInSession` 在恢复后保留、恢复等待期手动取点中止等待转 GAVE_UP、拒绝反馈窗持续 3.5 s、反馈态不被误判为重标确认而取消计时）、`CalibrationFeedbackReducerTest`、`TraceSessionControllerProfileTest`、`StageLineArtCacheTest`；Roborazzi 真实 Compose 帧共 15 张（`StoreScreenScreenshotTest`，xhdpi 密度 2：W1 / W2 帧 2240×1640、W2 控制台帧 1240×1440）：W1 库中英（玻璃分段轨 + 次级语言按钮新 UI）、首启三步引导中英、权限说明门中英、校准页中英、Stage HUD 三点标定中中英（AIM_TR = 角点/Corner 2/3）、重标武装中帧、已标定 EN（Corner 3/3 + 完成自检句裁切回归帧）、W2 控制台调整 / 墨色摘要 / 配色 / 锁定（132 px 标签缝）/ 锁定操作（792 px 五色板 + 解锁双框素材）。

## 构建与测试

```bash
# 本机（JDK 21）
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest

# 云端 JDK 17
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-17 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest
```

最近一次验证（JDK 21 Temurin `$HOME/.local/share/mise/installs/java/temurin-21`，离线，2026-12-04 玻璃分段 / 双窗海报轮收尾）：每个 Item 后均运行 `./gradlew --offline testDebugUnitTest assembleDebug`（全绿），收尾命令 `./gradlew --offline :app:recordStoreScreens assembleRelease` 同样 `BUILD SUCCESSFUL`；汇总 `app/build/test-results/testDebugUnitTest/TEST-*.xml` 为 **31 个测试类 / 222 tests / 0 failures / 0 errors / 0 skipped**（含 `StoreScreenScreenshotTest` 15 张真实 Compose 帧；本轮新增 `InkColorSummaryTest` 3 例、`PaperWhiteContrastPolicyTest` 4 例、`TraceStageRuntimeProfileTest` 4 例）；`assembleRelease` 产出 `app/build/outputs/apk/release/app-release-unsigned.apk`（24.52 MiB，`arm64-v8a`）。官方自检器 `python3 -I "$HOME/Developer/Personal/vibelab-starter/tools/vibelab_check.py" "$PWD"`（starter v1.2.3；仓内 `tools/vibelab_check.py` 同规则族）汇总 **PASS 27 · WARN 0 · FAIL 0**：vibelab 清单 Schema / 文本长度 / 占位扫描、9 张提交图片尺寸体积（含双窗宽海报与重生成 detail-2/3）、APK 时效（APK 新于全部 git 跟踪构建输入）、体积、`zipalign -P 16` 与原生库 PT_LOAD 16 KB 对齐全部 PASS。仓内 Python 工具套件用 Pillow venv `~/Developer/Personal/vibelab-starter/.venv/bin/python -I -m unittest discover -s tools` 为 **91 tests OK**（含本轮 `test_make_poster_dual.py` 8 例；系统 `python3 -I` 直接 discover 为 91 ran / 37 个 Pillow 用例 skip），`tools/make_icon.py --check` 输出 `check: OK`（FAIL=0 WARN=0，最小卡边距 15.1% PASS，R1001 内切圆 alpha=255 红线通过）。

## 窗口与界面结构

- **W1 图库台**（主 `DefaultWindowContainer`，Manifest `MainPlanarWindow`，默认 1120×820 dp）：顶部品牌 / 语言（中⇄EN 即时，不重建 Activity，切换结果以一次性 toast 提示；语言按钮为次级 `TraceTone.SECONDARY` 样式）/ 调整窗 / 设置；根内路由用 `TraceSegmentedControl` 玻璃胶囊分段轨（`图库 / 校准页 / 设置` 三档 + 图标，`Role.Tab`，选中档白色拇指），设置内下钻 `隐私政策`（独立 `PrivacyScreen`，系统返回优先回设置）；图库筛选同为玻璃分段轨（`全部 / 内置 / 导入` 三档，`Role.RadioButton`，取代旧 FilterChip 行）；底部状态 live region 与错误 / 恢复条；移除导入图确认模态。图库为 Adaptive(220 dp) 网格 + 统一 120 dp 缩略图 + 底部单一选中参考 Dock（60 dp「开始标定」主按钮），所有可点区域 ≥ 60 dp；库卡删除钮有无障碍标签 `copy.removeReference`。
- **W2 调整控制台**（独立 `WindowContainer(id="tracespace_console")`，620×720 dp，最小宽 480 dp 可纵向滚动）：标定状态卡 + 角点进度图、进入 MR 舞台、透明度 / 大小 / 旋转（滑块 + 步进 + 键盘 ←/→，Shift ±5°）、五色线稿板、线稿增强开关 / 强度、隐藏（H）、锁定（L）、重标二次确认（R，3 s）、Esc 关闭。选中纸白（Paper White）墨色时执行 `AdjustmentsRules.paperWhiteFallback`：开启线稿增强并把不透明度提到至少 85%（保留更高的用户现值），色板下方出现 4.2 s 琥珀色双语提示（`paper_white_contrast_hint`，Polite live region），两项均可手动改回。
- **TracePaperStage 舞台**（`Stage(id="TracePaperStage", immersion=Immersion(0,0,100))`，Mixed 风格）：MR 跟踪运行时已接线——`TraceStageRuntime` 是 Stage 内唯一编排者，持有 `StageTrackingRunner`（PICO PlaneTracking / HMD 适配层 `PicoStageTrackingSources` 是生产代码中唯一引用 `com.pico.spatial.*` 的边界）、`CalibrationMachine`、3 s 倒计时与反馈 / 宽限计时（拒绝反馈窗 `STAGE_FEEDBACK_WINDOW_MS = 3500 ms`）；`StageScene` 以 `SpatialView` 三 AttachmentPanel 渲染头部 8 m 射线 3D 开口准星与按 `PaperFrame` 米制放置的参考图实体，HUD 为 556 dp 玻璃卡片（打开控制台 / 退出舞台，均 60 dp）与返回路由，底部快捷行含五色 / 隐藏 / 锁定 / 旋转等高频操作（纸白同样走 85% 兜底并显示 4.2 s 双语提示）；profile 恢复期间 HUD 状态文案为「正在恢复上次标定… / Restoring your last calibration…」且两个标定操作按钮禁用；恢复快照只补未被会话内调整触碰的字段（Controller `adjustmentsTouchedInSession` 标志），恢复等待期内用户手动取点会中止等待（GAVE_UP）并正常派发取点；取点、反馈、profile 恢复全部经 `CalibrationBridge` 进共享 Controller。JVM 测试与 release 构建已通过；真机 PlaneTracking / HMD 联调、100 mm 精度与 30 分钟 soak 仍待设备验收（见「当前进度」两条 Stage 项）。
- 两个窗口、Stage 与 `LaunchActivity` 返回 / 分享回调共用 `TraceSessionController.shared`（`StateFlow<TraceSessionState>` + 纯 Kotlin `TraceSessionReducer`）；W1 参考卡的调整摘要随 W2 滑块实时变化。
- 反馈只在捏合 / 按钮提交、卡片选中、取点 / 标定 / 锁定时刻触发一次 ≤20 ms 触觉与轻音，分别受设置开关控制；hover / 拖动 / 聚焦零反馈。

## 隐私

TraceSpace 完全离线、无账号、不申请 `INTERNET` 权限，不收集任何数据。导入图片仅复制到应用私有目录，标定 / 设置 / 练习记录保存在本机 JSON；PICO 空间数据（SPATIAL_DATA）仅用于设备端标定与投影。完整中英双语说明见 [`docs/PRIVACY.md`](docs/PRIVACY.md)，应用内入口为「设置 → 关于 → 隐私政策」。

## 许可与来源

产品代码与 16 张原创线稿为 Apache-2.0（见根 [`LICENSE`](LICENSE)，含完整 Apache 2.0 文本与第三方 MIT 说明）。素材 / 音频 / 图标 / 设计令牌来源与许可见 [`ASSET_CREDITS.md`](ASSET_CREDITS.md)（提示音为 `tools/gen_commit_cue.py` 代码合成并以 CC0 贡献；界面图标为自绘 Compose 矢量；启动器与商店图标由 `tools/make_icon.py` 从 `tools/draw_icon_source.py` 用 Pillow 绘制的原创白色玻璃几何源 `store/source/icon-source-1024.png`（描图纸 + 圆内三角 + 三点标定）生成，海报与方海报由 `tools/make_poster.py` 渲染（标题「临摹台」），`store/source/tracespace-ginkgo-1024.png` 银杏母题保留为备选品牌源与内置线稿「银杏纹样」；主题令牌落地自项目自有 White Liquid Glass v1）。标定数学 / 严格失效语义对齐 MIT 参考内核 `pico-space-pro-kit/examples/tracing-table` 与 `spatial-measure`（上游快照 commit `564f960658dfb8496219bfaf56e196412d5e2b40`，Copyright (c) 2026 Boulea7）；MIT 许可文本与原样快照已入库 `third_party/tracing-kernel/`（不参与 Gradle 编译），完整文件清单与移植计划见 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
