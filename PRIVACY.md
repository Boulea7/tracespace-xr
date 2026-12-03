# 隐私政策 / Privacy Policy — TraceSpace 临摹台

最后更新 / Last updated: 2026-12-04

本文件是 TraceSpace（临摹台，包名 `io.github.boulea7.tracespace`）面向仓库与
商店页面的隐私政策；应用内「设置 → 关于 → 隐私政策」与
[`docs/PRIVACY.md`](docs/PRIVACY.md) 内容一致。本应用完全离线运行，设计上不收集
任何个人数据。

This is the privacy policy for TraceSpace (`io.github.boulea7.tracespace`) for
the repository and store listings. The in-app privacy page (Settings → About →
Privacy) and [`docs/PRIVACY.md`](docs/PRIVACY.md) carry the same text. The app
runs fully offline and is designed not to collect personal data.

---

## 简体中文

### 1. 离线运行、无账号、无遥测

- TraceSpace 不申请 `INTERNET` 权限，不包含账号系统，不集成任何分析、崩溃
  上报或广告 SDK。
- 内置 16 张原创线稿、校准页 PNG 渲染、三点标定、图层调整与锚点恢复全部在
  头显本地完成；飞行模式下主流程可用。
- 应用声明的权限只有 `com.picovr.permission.SPATIAL_DATA`（PICO 空间数据
  权限），以及 AndroidX 自动生成的 `io.github.boulea7.tracespace
  .DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；不申请相机、麦克风、存储全量
  访问或位置权限。彩色透视画面由 PICO 系统合成，应用不读取相机帧。

### 2. 图片与本地数据

- 你通过系统相册 / SAF 文件选择器（含 U 盘与文档提供方）、系统分享，或
  GazeDrop 收件目录选择的图片，会被复制到应用私有目录
  `files/tracespace/references/<id>.<ext>`，缩略图写入
  `cache/thumb/<id>.png`。自持副本保证来源 URI 失效或 GazeDrop 目录清理后
  仍可使用。
- 图库索引、设置、标定档案（含锚点变换与三点坐标）、练习记录以 JSON 文件
  保存在应用私有目录 `files/tracespace/` 下，带原子写入与备份轮转。
- 你可以在图库中删除任意自己导入的参考图：应用会同时删除私有副本与缩略图，
  但不会删除设备上的原始文件。卸载应用会清除全部应用数据。
- 校准页 PNG 由设备本地渲染并通过系统分享面板导出；是否分享、分享给谁完全
  由你决定。

### 3. 空间数据权限的用途

`com.picovr.permission.SPATIAL_DATA` 仅用于：

- 在本地识别纸面 / 墙面的平面与索引网格；
- 获取头部姿态以完成三点标定、取点新鲜度校验与锚点恢复；
- 判断标定表面是否移动 / 失效。

这些空间数据只在设备本地、在标定会话期间处理，不写入网络、不离开头显，
也不与任何第三方共享。拒绝该权限时，图库、导入、校准页等非 MR 功能仍可
正常使用，仅「开始标定 / 进入 MR 舞台」不可用并显示引导。

### 4. 第三方组件

- PICO Spatial SDK 6.3.4 是运行时平台能力（窗口、Stage、平面跟踪、设计
  组件、系统音效），适用 PICO 的许可与设备条款；SDK 本身的网络 / 数据行为
  以 PICO 官方隐私说明为准，TraceSpace 不通过 SDK 发送你的图片或标定数据。
- 构建工具与测试依赖（AndroidX、Kotlin、JUnit、org.json 等）仅在开发 /
  构建期使用，不随应用收集数据。
- 仓库内 `third_party/` 的 MIT 参考内核、OFL 字体与 CC0 音频的许可与来源见
  [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) 与
  [`ASSET_CREDITS.md`](ASSET_CREDITS.md)。

### 5. 你的权利与联系方式

你对自己设备上的上述数据拥有完全控制权：可在应用内删除导入参考、在系统设置
中撤销空间数据权限，或卸载应用清除全部数据。

如对本政策有任何疑问、需要查询 / 更正 / 删除数据，或提出隐私投诉，请在公开
仓库提交 Issue：<https://github.com/Boulea7/tracespace-xr/issues>。
我们会通过 Issue 回复处理。本政策不收集你的真实姓名、手机号或邮箱；请勿在
Issue 中粘贴密码、令牌或其他敏感信息。

---

## English

### 1. Offline, no account, no telemetry

- TraceSpace does not request the `INTERNET` permission. It has no account
  system and ships no analytics, crash-reporting or advertising SDK.
- The 16 bundled original line arts, calibration-sheet rendering, 3-point
  calibration, layer adjustments and anchor restore all run on the headset;
  the main flow works in airplane mode.
- The only runtime permission declared is `com.picovr.permission.SPATIAL_DATA`
  (PICO Spatial Data), plus the AndroidX-generated
  `io.github.boulea7.tracespace.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
  No camera, microphone, broad storage or location permission is requested.
  Color passthrough is composited by the PICO system; the app never reads
  camera frames.

### 2. Images and local data

- Images you pick with the system Photos/SAF picker (including USB drives and
  document providers), receive via system share, or choose from the GazeDrop
  inbox are copied into the app-private directory
  `files/tracespace/references/<id>.<ext>`; thumbnails go to
  `cache/thumb/<id>.png`. The private copy keeps the library usable after the
  source URI expires or the GazeDrop folder is cleaned.
- The library index, settings, calibration profiles (anchor transforms and the
  three marks) and practice records are stored as JSON under the app-private
  `files/tracespace/` directory with atomic writes and backup rotation.
- You can delete any imported reference from the library; the private copy and
  thumbnail are removed together, while the original file on your device is
  untouched. Uninstalling the app erases all app data.
- The calibration sheet PNG is rendered on-device and exported only through the
  system share sheet; sharing is entirely your choice.

### 3. Use of the Spatial Data permission

`com.picovr.permission.SPATIAL_DATA` is used only to:

- detect paper/wall planes and indexed meshes on-device;
- obtain head pose for the 3-point calibration, mark-freshness checks and
  anchor restore;
- detect whether the calibrated surface moved or became invalid.

This spatial data is processed locally on the headset during calibration
sessions only; it is never written to the network, never leaves the headset and
is never shared with third parties. If the permission is denied, the library,
import and calibration-sheet features keep working; only Start calibration /
Enter MR stage is unavailable, with an in-app guidance banner.

### 4. Third-party components

- The PICO Spatial SDK 6.3.4 is a runtime platform capability (windows, Stage,
  plane tracking, design components, system sounds) under the PICO license and
  device terms; the SDK's own network/data behavior is governed by PICO's
  official privacy notice. TraceSpace does not send your images or calibration
  data through the SDK.
- Build and test dependencies (AndroidX, Kotlin, JUnit, org.json, etc.) are
  used at development/build time only.
- Licenses and sources of the MIT reference kernel under `third_party/`, the
  OFL font and the CC0 cue sound are recorded in
  [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) and
  [`ASSET_CREDITS.md`](ASSET_CREDITS.md).

### 5. Your rights and contact

You fully control the data on your device: delete imported references in the app,
revoke the Spatial Data permission in system settings, or uninstall the app to
erase everything.

For questions about this policy, to access/correct/delete data, or to file a
privacy complaint, open an issue at
<https://github.com/Boulea7/tracespace-xr/issues>. We reply through the issue
tracker. This policy does not ask for your real name, phone number or email;
please do not paste passwords, tokens or other sensitive information into
issues.
