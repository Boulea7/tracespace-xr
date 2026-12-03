# 临摹台 TraceSpace

临摹台（TraceSpace，包名 `io.github.boulea7.tracespace`）是面向 PICO Space Pro 与 Vibe Lab 的**离线 MR 空间临摹 / 墙绘起型投影台**：从内置 16 张原创线稿、SAF 本地图片（含 U 盘）、系统分享或 GazeDrop 收件目录选图，用三点标定把半透明图层按真实米制尺寸对齐到纸面 / 墙面，再调节透明度、大小、旋转、线稿色与增强、网格、锁定与锚点恢复。完整范围以 [`docs/SPEC.md`](docs/SPEC.md) 为准。

- Kotlin 2.1.20 + AGP 8.13.2 + PICO Spatial SDK 6.3.4（Spatial Compose），JDK 21 构建（云端 JDK 17 兼容）
- `arm64-v8a`，`compileSdk/targetSdk = 35`，`minSdk = 32`
- 离线、无账号、不申请 `INTERNET`；相机 / 透视只用 PICO 公开 API（透视由系统 VST 合成）
- 默认简体中文，可即时切换 English；白色液态玻璃界面；可点区域 ≥ 60 dp

## 当前进度

- [x] 仓库脚手架（VibeLab Starter 壳、Manifest、R1001 三层图标、CI、Vibe Lab 清单与工具）
- [x] `docs/SPEC.md` v1.0 实现基线
- [x] **纯 Kotlin 领域核心 `io.github.boulea7.tracespace.core` + 86 个 JVM 单元测试（本提交）**
- [ ] W1 图库台 / 校准页 / 设置路由与双语 `TraceCopy`
- [ ] vendored 标定内核（MIT，`dev.spacepro.tracing.kernel`）与 Stage 集成、W2 控制台
- [ ] 16 张原创线稿矢量 / catalog / 校准页、真机验收与 30 分钟 soak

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

测试位于 `app/src/test/kotlin/io/github/boulea7/tracespace/core/`（11 个测试类，86 个用例），覆盖关键路径与边界：跨天聚合 / 连续天数、暂停恢复计时、主文件损坏从 `.bak` 恢复、主备皆坏隔离、高 schemaVersion、clamp 与锁定、五类标定错误、几何边界值、codec 往返与坏 JSON 回退。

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

最近一次验证（JDK 21，离线）：`BUILD SUCCESSFUL`，`testDebugUnitTest` 86 tests / 0 failures。

## 许可与来源

产品代码与 16 张原创线稿为 Apache-2.0（见 `LICENSE`）。标定数学 / 严格失效语义对齐 MIT 参考内核 `pico-space-pro-kit/examples/tracing-table` 与 `spatial-measure`（上游快照 commit `564f960`，Copyright (c) 2026 Boulea7）；vendored 原件、`THIRD_PARTY_NOTICES.md` 与 `ASSET_CREDITS.md` 在 vendoring / 素材步骤登记。
