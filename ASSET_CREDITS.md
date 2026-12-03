# ASSET_CREDITS — TraceSpace 素材与来源台账

本仓库公开、离线、无账号。所有随 APK 分发的素材均为项目原创（Apache-2.0）、
CC0-1.0 或宽松许可（MIT / ISC / Apache-2.0）。**不包含**任何对标应用的云库
图片、角色线稿、商标或第三方音频。许可证据与来源 commit 在本文件逐件登记。

最后更新：2026-12-04（真实界面评审修复轮：海报改用真实库帧 + 买家 chip、
图标管线改暖纸 / Jade 色板并重生成全套 R1001 资产、新增
`tools/make_mr_composite.py` 标注示意 MR 合成图与 `tools/make_detail_series.py`
七张 2560×1440 详情组图、`store/source/PAPER_SOURCES.md` 纸面来源台账；
此前上架物料轮新增 Pillow 几何图标源生成器 `tools/draw_icon_source.py` 与根
`PRIVACY.md`，图标 / 海报按规定管线重生成；更早评审修复轮完成品牌图标 /
海报重生成、Apache-2.0 LICENSE 与 MIT 内核台账）。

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
  `icon_3d_sdf_*.png`、`mipmap-xxxhdpi/ic_spatial_launcher.png`）与
  `store/icon-1024.jpg` 由仓库 `tools/make_icon.py`（VibeLab Starter 工具链）
  以 `--accent '#1B6458'` 从当前 canonical 源
  `store/source/icon-source-1024.png` 生成。该源由仓库
  `tools/draw_icon_source.py` 用 Python Pillow 以 4× 超采样手绘：白色液态
  玻璃圆角描图纸 + Jade `#1B6458` 圆内三角几何（线稿 / 投影目标）+ 三个
  Jade 三点标定圆点（白色清除环），无文字、无 emoji、无第三方素材，项目
  原创并以 Apache-2.0 发布；可用
  `/Users/ln/Developer/Personal/vibelab-starter/.venv/bin/python -I tools/draw_icon_source.py`
  重新生成（仅需 Pillow）。`tools/make_icon.py --check` 结果 `check: OK`、
  FAIL=0 WARN=0，标记最小边距 15.1% PASS，R1001 内切圆 alpha=255 红线通过。
- 备选品牌母题 `store/source/tracespace-ginkgo-1024.png`（宣纸暖白
  `#F7F4EC` 银杏叶 + Jade `#1B6458` 放射叶脉，项目原创，Apache-2.0）保留
  在仓库中，对应内置 16 张线稿之一「银杏纹样」，也可作为
  `tools/make_icon.py --source` 的替代输入；它不再是当前商店图标源。
- `store/poster-2560x1440.jpg`、`store/square-poster-1024.jpg` 由
  `tools/make_poster.py` 以 TraceSpace 色板、捆绑 OFL 字体与**真实 JVM
  Compose 库帧** `store/screens/real-library-zh.png`（contain 取景，完整保留
  顶栏 / 网格 / Dock / 状态 pill）重生成；特性 chip 为买家语言
  （三点标定 / 16 原创线稿 / 中英双语 / 离线无账号），方海报嵌入当前暖色
  几何图标。脚本无网络、无第三方图片。
- `store/detail-1.jpg` … `store/detail-7.jpg`（均精确 2560×1440 JPG）由
  `tools/make_detail_series.py` 生成：`detail-2..7` 是六张真实 Compose 帧
  （`store/screens/real-*.png`，Roborazzi/Robolectric JVM 渲染，非真机
  capture）的专用取景画布（双语标题、卖点卡、白色液态玻璃设备框，整帧
  contain 不裁切）；`detail-1.jpg` 是 `tools/make_mr_composite.py` 产出的
  **明确标注「示意」的合成演示图** `store/detail-mr-tracing.jpg`——程序生成
  暖纸纹理（固定种子，无第三方照片）、1:1 移植 `BundledLineArt.kt` 的银杏
  路径（约 62% 不透明度墨色 + Jade 叶脉）、三点 L 角与开口准星经透视贴到
  纸面，常驻中英「示意 / Illustration · 合成演示，非真机截图」徽标。纸面
  纹理与全部合成元素的来源 / 许可台账见 `store/source/PAPER_SOURCES.md`。
  真机 MR hook 帧待 TracePaperStage 运行时落地后补充，合成图不得冒充截图。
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
  （上游快照 commit `564f960658dfb8496219bfaf56e196412d5e2b40`，
  Copyright (c) 2026 Boulea7）。MIT 许可文本与原样冻结的参考快照已入库于
  `third_party/tracing-kernel/`（`LICENSE-MIT` + `upstream/`），完整来源、
  文件清单与移植计划见根目录 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
  当前 `core/` 包为按 SPEC §7.3 冻结公式重写的纯 Kotlin 实现并配 96 个 JVM
  测试；`CalibrationRules.coversPoint` 已按冻结语义遍历全部索引三角形。
- 构建工具链（AGP / Kotlin / AndroidX / JUnit / org.json）许可均为
  Apache-2.0 / MIT / EPL 等宽松许可，见各依赖上游。

## 5. 许可文本

- 项目产品代码与原创素材：Apache License 2.0（见仓库根 `LICENSE`）。
- CC0 1.0 Universal 法律文本：https://creativecommons.org/publicdomain/zero/1.0/legalcode
