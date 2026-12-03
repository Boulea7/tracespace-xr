# ASSET_CREDITS — TraceSpace 素材与来源台账

本仓库公开、离线、无账号。所有随 APK 分发的素材均为项目原创（Apache-2.0）、
CC0-1.0 或宽松许可（MIT / ISC / Apache-2.0）。**不包含**任何对标应用的云库
图片、角色线稿、商标或第三方音频。许可证据与来源 commit 在本文件逐件登记。

最后更新：2026-12-04（空间界面步骤）。

## 1. 音频

| 文件 | 来源 / 作者 | 许可 | 说明 |
| --- | --- | --- | --- |
| `app/src/main/assets/audio/spatial_commit_cue.wav` | TraceSpace 项目**代码合成原创**，生成器 `tools/gen_commit_cue.py`（仅 Python 标准库 `wave/math/struct`） | **CC0-1.0**（项目将该合成音贡献至公有领域，https://creativecommons.org/publicdomain/zero/1.0/ ） | 0.147 s、48 kHz、mono、16-bit 双音（E6→A6）柔和提交音；仅在捏合/按钮提交、取点成功、标定完成、锁定切换时播放，hover 与滑块拖动不发声。可用 `python3 -I tools/gen_commit_cue.py` 重新生成。 |

界面即时反馈同时使用 PICO Spatial SDK 自带的系统音效
（`com.pico.spatial.ui.platform.SpatialAudioEffectPlayer.playSystem(...)`，
`StateSuccess / StateSelected / OpClick / OpClose`），这些是 SDK 运行时能力，
不是本仓库分发的音频文件，适用 PICO Spatial SDK 专有 EULA。

设置中「取点音效」关闭后，上述资产与系统音效均不播放；「取点触觉」关闭后
不调用控制器触觉。

> 素材库 `/Users/ln/Developer/Personal/pico-asset-library` 的 CC0 提示音
> （Kenney Interface Sounds，CC0；OpenGameArt `gentle-notification/bell-ding-*.wav`，
> CC0，作者 pwl）已核验可用于本项目，但当前版本采用代码合成短音以保证时长与
> 反馈语义精确匹配；若后续替换为库内音频，将在本表逐文件登记来源 URL 与许可。

## 2. 图标与界面图形

- 全部界面图标为项目自绘的 Compose `ImageVector` 线性矢量
  （`app/src/main/kotlin/io/github/boulea7/tracespace/ui/components/TraceIcons.kt`），
  24 dp viewport、1.8–2 dp 圆角描边，随产品代码以 **Apache-2.0** 发布。
  不使用 emoji 作为图标；不复制任何第三方图标包。
- 启动器三层 1024 图标（`app/src/main/res/drawable/icon_3d_layer_*.png`、
  `icon_3d_sdf_*.png`、`mipmap-xxxhdpi/ic_spatial_launcher.png`）由仓库
  `tools/make_icon.py` 生成（VibeLab Starter 工具链，项目自有）。
- 图库 16 张线稿在当前界面步骤由 `ui/art/BundledLineArt.kt` 的 Compose Canvas
  程序化原创绘制（植物 / 动物 / 风景 / 器物 / 纹样 / 趣味共 16 个母题），
  随产品代码 Apache-2.0。权威矢量母版 `artwork/lineart/<id>.svg` 与
  `app/src/main/res/drawable/line_<id>.xml`、`assets/lineart/catalog.json`
  在素材步骤补齐并在本表追加逐张登记；全部为项目原创，IP 敏感词门禁为 0 命中。
- 校准页 A4 300 dpi PNG 由 `calibration/CalibrationSheet.kt` 在设备上按
  `CalibrationSheetSpec` 常量实时渲染（100 mm 方框 = 1181 px），矢量母版
  `artwork/calibration/calibration-sheet-a4.svg` 随素材步骤入库。

## 3. 设计令牌

`app/src/main/kotlin/io/github/boulea7/tracespace/tokens/TraceTokens.kt`
落地自项目自有 White Liquid Glass v1 设计系统
（`/Users/ln/Developer/Personal/pico-design-lab/glass/v1/compose/GlassTokens.kt`
与 `tokens.css`，同一作者），并按 `docs/SPEC.md` §4 冻结的 TraceSpace 色板
（宣纸暖白 `#F7F4EC`、墨色 `#203632`、墨绿 Jade `#1B6458`、雾绿玻璃
`#CCDFEAE5`，五色线稿 `#1F2A28 / #1F3A8A / #B3342A / #1B6458 / #F5F2E9`）
重新落值。反光边、同心圆角、60 dp 热区、字阶与间距契约沿用 Glass v1。

## 4. 第三方代码与 SDK

- PICO Spatial SDK 6.3.4（`com.pico.spatial:*`，PICO 专有许可）仅在构建时从
  配置的 PICO 制品镜像拉取，**不提交 SDK 二进制**；前置条件见 README。
- 标定数学 / 严格失效语义对齐 MIT 参考实现
  `pico-space-pro-kit/examples/tracing-table` 与 `examples/spatial-measure`
  （快照 commit `564f960`，Copyright (c) 2026 Boulea7）。vendored 内核原件、
  修改点与版权声明将在 vendoring 步骤写入 `THIRD_PARTY_NOTICES.md`；
  当前 `core/` 包为按 SPEC §7.3 冻结公式重写的纯 Kotlin 实现并配 JVM 测试。
- 构建工具链（AGP / Kotlin / AndroidX / JUnit / org.json）许可均为
  Apache-2.0 / MIT / EPL 等宽松许可，见各依赖上游。

## 5. 许可文本

- 项目产品代码与原创素材：Apache License 2.0（见仓库根 `LICENSE`）。
- CC0 1.0 Universal 法律文本：https://creativecommons.org/publicdomain/zero/1.0/legalcode
