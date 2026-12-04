# TraceSpace 空间描图台 — 仓库规格（SPEC）

> 版本：v1.0（2026-12-04）｜状态：实现基线
> 平台：PICO Space Pro（PICO OS 6 / Android 16，arm64-v8a），PICO Spatial SDK 6.3.4（Kotlin Spatial Compose）
> 包名：`io.github.boulea7.tracespace`｜桌面标签：**空间描图台**（品牌 TraceSpace）
> 输入：头部准星瞄准 + 裸手捏合为主，手柄射线与物理键盘为等价通道
> 本文件是 833 行母规格 `pico-space-pro-kit-claude/docs/clones/tracespace-SPEC.md` 的仓库压缩版，范围以本文件为准；冲突时先改本文件再改代码。
> 许可：产品代码与 16 张原创线稿 Apache-2.0；vendored 标定内核（源自 `pico-space-pro-kit/examples/tracing-table` 与 `spatial-measure`，MIT，Copyright (c) 2026 Boulea7）保留版权声明，登记于 `THIRD_PARTY_NOTICES.md` 与 `ASSET_CREDITS.md`。

---

## 1. 一句话

TraceSpace 是**离线可用的 MR 空间临摹 / 墙绘起型投影台**：从内置 16 张原创线稿、SAF 本地图片（含 U 盘）、系统分享或 GazeDrop 收件目录选一张参考图，打印 100 mm 校准格（或直接用任意 A4 纸三角），用**三点标定**把半透明图层按真实米制尺寸精确叠加到纸面、画板或墙面上；随后调节透明度、大小、旋转、线稿色与线稿增强、网格辅助、锁定防误触；标定 profile 可保存，锚点有效时重进自动恢复，纸被移动或锚点丢失时明确提示重标——**任何几何未验证的时刻叠加必须隐藏，永不显示错位图像**。

## 2. 目标用户与核心场景

**目标用户**

1. 墙绘 / 文化墙 / 壁画职业与半职业画师：真实墙面起型，需要按真实尺寸投影、移动后快速恢复或明确重标。
2. 绘画学习者与临摹爱好者：书桌纸张/画板临摹，单次 20–40 分钟，需要可调透明度描图台。
3. PICO Space Pro 早期用户与 Space Program 评委：看重原生 Spatial Compose、眼手交互、多窗口与开源完成度。
4. GazeDrop 用户：手机/Mac 投图到头显后「打开即临摹」的下游。
5. 长时间佩戴与无障碍敏感用户：大字号、实底高对比面板、纯手柄/纯键盘路径、可调线稿色与透明度。

**核心场景**

- **桌面临摹（参赛演示主路径）**：打印 100 mm 银杏校准格 → W1 选内置银杏线稿 → 三点标定（左上/右上/左下）→ 不透明度 62%、墨黑线稿 → 沿投影在纸上落笔 → 「隐藏参考图」检查笔迹 → 显示继续。
- **GazeDrop 投图**：手机/Mac 经 GazeDrop 发图到 `Downloads/GazeDrop` → W1「GazeDrop 收件箱」（SAF 定位该目录）或系统分享「用空间描图台打开」→ 复制进应用私有图库 → 标定。
- **墙面起型**：同一平面链路取墙面矩形三角（边 2 cm–3 m），按真实米制尺寸叠加；MVP 支持平面墙面，不做曲面校正。
- **多窗精调**：W1 图库窗选图/看校准说明，W2 控制台拖滑块、换色、锁定；Stage 内相机锚定 HUD 保留标定步骤与高频操作。
- **中断恢复**：摘头显/离开后回来，锚点与基准未动则自动恢复标定与全部调整；纸被碰动则提示「原平面已移动，请重新取点」，不残留错位图。
- **无网络环境**（宿舍、赛场、离线评审）：内置线稿、校准页生成、全部标定与调整可用；Manifest 不声明 `INTERNET`。

## 3. 对标与差异化（只比功能，不用对方任何资产）

对标 PICO 国区付费品（金冉画板 ¥69.9、墙绘投影 ¥29.9、铅笔 Pencil ¥34.9）与国际验证品类（Sketchar VR、Stencil VR、Contour、Quest Pencil!）。品类差评高度收敛于两点，本产品以可测试的状态机对策：

| 品类痛点 | TraceSpace 硬性功能对策 |
| --- | --- |
| 标定漂移、重启锚点重置、纸被碰动后无法重新对齐（Pencil 实测、Sketchar 承认重启重置、Stencil 2026-10 才加锚定、Contour 20 版仍 2.8 分） | 复用带 JVM 几何测试与设备测试的标定内核：严格失效语义（300 ms 头姿新鲜度、1 mm 基准漂移、三角形覆盖校验、2 cm–3 m 边限、42% 直角容差）；profile 持久化 + 跨会话恢复；移动/丢失即 ≤1 s 隐藏叠加并给原因；标定后短暂头姿中断进入 RECOVERING 不丢 frame |
| 自定义图片导入摩擦、订阅墙（Sketchar 自定义上传 $79.99/年；Pencil 浏览器/USB 导图） | SAF 选图（含 U 盘/文档提供方）+ VIEW/SEND 分享接收 + GazeDrop 收件目录三通道；导入即复制私有目录自持；自定义图片永久免费、无账号、无内购、Apache-2.0 开源 |
| 内置图少且疑似未授权角色线稿（金冉云库出现蜡笔小新、史迪奇等） | 16 张全部原创矢量线稿（植物/动物/风景/器物/纹样/趣味），catalog 与 LICENSES 逐张登记；IP 敏感词 grep 门禁 |
| 无教程、无口碑、评审无法复现 | 中英分步引导 + 应用内生成 A4 300 dpi 可打印校准格（FileProvider 分享/经 GazeDrop 打印）+ 尺测精度自检方法；任意 A4 纸三角亦可标定 |
| 包体大（Pencil 1.71 GB、课程 DLC） | APK 目标 ≤80 MB、arm64-only、无模型/音视频/课程大包 |

功能等价清单（评委可逐项验证）：内置库 + 本地文件 + U 盘 + 分享接收 + GazeDrop；三点标定；打印校准格；透明度/大小/旋转（1° 微调、保持比例）；5 色线稿着色与线稿增强；网格辅助线；隐藏参考图；锁定；重新标定；锚点保存/恢复；失效提示；中英双语；W1+W2 双独立窗口 + Stage HUD；30 分钟稳定运行。

## 4. 设计基调与交互原则

- 白色液态玻璃 / 描图纸 + 木桌语言：宣纸暖白 `#F7F4EC`、墨色 `#203632`、墨绿主色 Jade `#1B6458`、雾绿玻璃 `#CCDFEAE5`；玻璃面板大留白、渐变反光边、圆角；**禁止黑色或深灰实色描边**（grep 门禁 `#000`/`#111` 实色边框）。
- 叠加线稿颜色为用户可选：墨黑 `#1F2A28`、靛蓝 `#1F3A8A`、朱红 `#B3342A`、青绿 `#1B6458`、纸白 `#F5F2E9`。准星保持高对比双色开口刻线，不随主题变色。
- 少按钮、强状态：标定阶段屏幕只有「下一步看哪里」的引导与一个主操作；调整阶段才出现滑块组。所有状态文案为完整句子并进入中英双语键表；**禁止 emoji 当图标**，图标用自绘 VectorDrawable 或台账登记的 CC0/ISC/MIT/Apache 图标。
- 可点区域 ≥60 dp、间距 ≥16 dp、破坏性操作间隔 ≥24 dp；文字对比 ≥4.5:1；所有可点元素有 contentDescription。
- 反馈克制：hover 零震动；捏合/取点成功/标定完成/锁定切换给一次 ≤20 ms 短触觉（try/catch 兜底，不可用静默）与轻音效（自录/CC0 短音或纯代码生成，不引入音频包）。
- 正确性优先于顺滑：无法验证几何时叠加隐藏或禁用。

## 5. 核心体验流程（注视 + 捏合，逐步界面状态）

### 5.1 S0 启动与权限

1. 冷启动：Application 初始化 `TraceSessionController`（IO 线程加载 settings/library/profiles），创建 W1；W1 首帧即显示内置默认选中的银杏线稿（VectorDrawable 同步可渲染，不依赖存储）。界面状态：**图库台·就绪**，底部参考卡显示「银杏叶 / Ginkgo Leaf」与主按钮「开始标定」。
2. 首次捏合「开始标定」：检查 `com.picovr.permission.SPATIAL_DATA`；未授予则弹系统权限请求，说明文案「用于识别纸面/墙面的平面与头部位置，图片不出头显」。界面状态：**权限说明**。
3. 授予 → 打开 Mixed Stage；拒绝 → W1 内反馈条 +「打开系统设置」按钮（`ACTION_APPLICATION_DETAILS_SETTINGS`），不进 Stage。SDK 异常分类映射：`SecurityException`→「需要空间数据权限」；`LinkageError`→「当前系统未提供空间跟踪」；其他→「空间跟踪暂不可用，请重试」。
4. 不申请相机（透视由系统 VST 合成，App 不取相机帧）、麦克风、存储全量、位置权限。

### 5.2 S1 W1 图库台选图（眼手）

- **浏览内置库**：注视线稿卡片出现系统 hover 高亮；捏合选中 → 一次短触觉，卡片 Jade 勾选描边，底部参考卡更新。`LazyVerticalGrid` 列数随宽度 2–4 自适应；滚动用注视滚动条 + 捏合拖拽或手柄射线拖拽，键盘 PageUp/Down 等价。界面状态：**已选参考**。
- **选择图片文件**：捏合大按钮 → 系统 SAF（`ACTION_OPEN_DOCUMENT image/*`，含 U 盘/文档提供方）→ 返回后 IO 解码（`ImageDecoder`，长边 ≤2048、sRGB、软件分配）+ 复制到 `files/tracespace/references/<id>.<ext>` + 生成 ≤320 px 缩略图 + 入库；按钮 busy 禁用并显示进度。失败显示「这张图片无法读取，请重新选择本机图片或 U 盘文件」，保留当前参考。
- **GazeDrop 收件箱**：SAF 带 `EXTRA_INITIAL_URI` 定位 `primary:Download/GazeDrop`（提供方不接受则正常打开、手动进入）；选中走同一管线，来源标记 `GazeDrop`。
- **外部分享**：GazeDrop/文件/相册「分享 → 空间描图台」或「打开方式」→ Activity 解析 `ACTION_SEND`/`ACTION_VIEW` content URI → 导入并设为当前参考（冷启动走 `onCreate`、热启动走 `onNewIntent`，`singleTask`）。
- **移除导入图**：卡片菜单「移除」删私有副本与索引，不删用户原文件；内置 16 张不可删。
- **语言切换**：顶部「EN / 中」捏合即切，所有文案经 `TraceI18n` StateFlow 重组，持久化；不重建 Activity、不重启 Stage。

### 5.3 S2 校准页（W1 内二级路由，非新窗口）

- 界面：校准格预览（按比例 fit）+ 三段中英说明：① 打印选「实际大小/100%」、关闭「适应页面」；② 打印后尺量方框边长应为 100 mm（误差 >2 mm 重打或用大小微调补偿）；③ 标定取方框**左上、右上、左下**三个 L 形角标。
- 捏合「分享校准页 PNG」：IO 线程渲染 A4 300 dpi（2480×3508）PNG（100 mm 方框 = 1181 px，含四角 L 标记、10 mm 网格、0–100 mm 刻度、双语小字），写 `cache/calibration/sheet.png`，经 FileProvider（authority `io.github.boulea7.tracespace.fileprovider`）`ACTION_SEND image/png` 拉起分享面板（可选 GazeDrop 发到电脑打印）；位图绘制完立即 recycle。仓内附矢量母版 `artwork/calibration/calibration-sheet-a4.svg`，JVM 测试锁定几何常量。
- 不强制打印：任意 A4 纸/笔记本三个角同样可标定。

### 5.4 S3 三点标定（核心眼手流程）

瞄准机制如实定义：准星 = **头部前向射线**（`hmdPose.rotation × (0,0,-1)`）与已识别平面索引三角形的最近有界交点（上限 8 m），不是眼动视线；准星为 0.12 m 面板内 8 mm 目标的开口双色刻线（中心留空 ≥3.6 mm 让纸角透出），`enableSpatialHittestProvider(false)` 不抢射线；面板按钮 hover 才用系统眼动。

状态机 `CalibrationStep: AIM_TL → AIM_TR → AIM_BL → DONE`：

1. **进入 Stage**：HUD 状态「正在启动平面跟踪」→「缓慢环顾，让头显识别纸面或墙面」；合并房间平面快照（3.5 s `loadAllAnchors`）与实时更新。界面状态：**跟踪启动**。
2. **命中平面**：准星显示在命中点并随头部移动；HUD 角点图高亮「左上角」，主按钮「倒计时取点」；无命中时状态「看向已识别的纸面或墙面」，取点被拒。
3. **取点 A（裸手主路径）**：注视「倒计时取点」捏合 → 按钮变「取消倒计时」，HUD「3 秒后取点」；3 秒内转头使准星对准纸左上 L 角并保持；到 0 调用 `mark()`（要求头姿新鲜 ≤300 ms 且有命中）。成功：短触觉 + 轻音 + 角点图第一点变 Jade 实心 + 状态「对准同一平面的右上角」。
4. **取点 B（手柄/键盘精确路径）**：头瞄对准角点后按手柄扳机 / `A`、或键盘 `Space`/`Enter` 立即取点；HUD 常驻提示「对准后按扳机/空格取点」。
5. **第 2 点（右上）校验**：须与第一点同 anchor、间距 2 cm–3 m。失败文案精确：跨平面→「请在同一平面上选角」；越界→「两角间距须为 2 厘米至 3 米」；可「重新取点」回第 1 点。
6. **第 3 点（左下）校验**：顶边偏斜 `|skew| > span×0.42` →「请对准左下角，让两条纸边接近直角」；高度边限同前。成功构建 `PaperFrame`（中心/right/up/normal/width/height），世界叠加面板 `enabled=true`，按 `paperTransform` 放置（法线抬升 1 mm 防 z-fight、按 frame 米制缩放），HUD 切调整态，Controller 保存 profile；触觉 + 轻音 +「纸面已定位」。
7. **精度自检常驻提示**：「用尺核对叠加方框应与打印 100 mm 框重合；整体偏大/偏小用『大小』微调；边不平行请重新取角。」
8. 任何步骤可「重新取点」（清 marks 回第 1 点、取消倒计时）或「退出」关 Stage。标定中途平面失效 → 清空 marks 并提示原因，引导重新环顾取点。

### 5.5 S4 临摹调整（眼手 + 多通道，W2 与 Stage HUD 同一控件）

所有参数经 Controller 更新不可变 `Adjustments`（clamp 在领域层），W2 与 Stage `PaperImage` 同源；滑块拖动每帧更新 StateFlow，位图不重新解码。

- **不透明度** 0–100%（默认 62%；领域 `opacity=0.62` 反向映射），步进 1%。
- **大小** 25–200%（默认 100%，作用于旋转包围盒拟合 `fittedPixelMeters × scale`，任意旋转保持比例且不超出标定矩形）。
- **旋转** −180°…180° 整数：滑块 + `−/＋` 各 1° + 键盘左右方向键 ±1°（Shift ±5°）；旋转中心为图片中心。
- **线稿色**：5 色板按钮（选中 ring + contentDescription 含颜色名）；普通模式用 `ColorMatrix` 以亮度为明度把线条染成所选色、保留抗锯齿与透明通道（端点测试锁定：白底→透明/极淡、黑线→ink 实色）。
- **线稿增强**：开关 + 强度 0–100（防抖 120 ms）；IO 线程纯函数 `LineArtProcessor.enhance`（Rec.601 亮度 + 强度阈值曲线，输出「墨色线条 + 透明底」ARGB，长边 ≤1600），按 `referenceId + strengthBucket` 缓存（≤6 张 LRU），切颜色只改 ColorMatrix 不重算；处理中轻量进度不阻塞 HUD。选纸白时自动建议增强 + 高不透明度。
- **隐藏/显示参考图**（快捷键 `H`）：隐藏时面板透明不绘制，用于看纸上真实笔迹；按钮文案随状态切换。
- **锁定**（`L`）：锁定后变换/颜色/增强/重标控件全部禁用（锁形语义），仅保留隐藏/显示、解锁、退出；防止临摹误触；不影响跟踪与失效检测。
- **重新标定**（`R`）：点击后按钮进入 3 秒确认态「再点一次确认清除当前标定」，倒计时结束恢复；确认后清 `PaperRegistration`、删当前 profile、回 S3 第 1 步，调整参数保留。

### 5.6 S5 锚点保存、恢复与失效状态机

状态枚举 `CalibrationStatus`：`NO_REFERENCE / CALIBRATING(step) / CALIBRATED / RECOVERING / INVALID(reason) / RESTORED`。

- **保存**：标定完成写 `profiles.json`（按 referenceId 一条最近 profile）：referenceId、anchorUuid、三点在锚点局部坐标系坐标、frame 宽高/yaw、anchor transform 原点+三轴基线 `basisBaseline`、全部 adjustments、时间戳、schemaVersion。
- **同会话中断**：头姿样本 >300 ms 不新鲜且已有 frame → 不清 frame，状态 `RECOVERING`、隐藏准星、live region「头部跟踪中断，正在恢复…」；姿态与平面恢复 → `CALIBRATED`；连续中断 >10 s 或平面 provider 停止 → `INVALID(POSE_LOST)` 清 frame。
- **平面严格失效（阈值不改）**：锚点 REMOVED → `INVALID(ANCHOR_REMOVED)`；basis 相对基线任一轴位移 >1 mm → `INVALID(ANCHOR_MOVED)`；恢复三点不被当前索引三角形覆盖（法向 5 mm 偏移射线 + 1 mm 容差）→ `INVALID(POINTS_NOT_COVERED)`。失效时叠加立即 `enabled=false`（≤1 s），HUD/W2 显示原因与「重新标定」主按钮；profile 保留但标记 `invalidatedAt`，下次不自动恢复。
- **跨会话恢复**：Stage 启动且平面 RUNNING + 快照加载后，当前参考有 profile 时按 anchorUuid 查找；锚点存在、`surfaceMoved` 为 false（0.9 mm 不动 / 1.1 mm 动，有边界测试）、三点覆盖校验通过 → 用当前 anchor transform 把局部点变回世界、`PaperFrame.fromMarks` 重建 frame、套用保存的 adjustments，状态 `RESTORED` 并提示「已恢复上次标定，如不对请重新标定」；找不到锚点或校验失败 → 引导三点标定，不弹错误框。`am force-stop` 后数据不丢。

### 5.7 S6 设置页（W1 内路由）

语言（简中/English 即时）；默认不透明度/线稿色/增强（新标定完成时套用）；无障碍开关（见 §8）；标定辅助（准星刻线、取点触觉、取点音效，默认开）；关于（版本、Apache-2.0、第三方许可与 PICO SDK 专有 EULA 说明、素材原创声明、仓库地址；无网络故不做在线反馈）。

## 6. 窗口结构与多窗口

| 表面 | 形态 / id | 尺寸 / 位置 | 角色 | 生命周期 |
| --- | --- | --- | --- | --- |
| **W1 图库台** | 主 Planar `WindowContainer`（Manifest meta `MainPlanarWindow`，Form.Planar） | 默认 1120×820 dp（Manifest `pico.spatial.windowcontainer.defaultsize` 与 `TraceTokens.MainWindowDefaultWidth/Height` 一致），可缩放/移动，首开距人约 1.5–2 m | 选图、16 张线稿库、我的参考、校准页、设置、语言、应用入口 | 进程级，Launcher 启动即建；根页 Back = 退出应用 |
| **W2 调整控制台** | 独立第二 `WindowContainer`，固定 id `tracespace_console`，`WindowContainerSize(620.dp, 720.dp, 480.dp)` | Shared Space 中可拖到 W1 右侧 | 标定状态卡 + 全部调整控件 + 锁定/隐藏/重标/进入舞台 | W1 顶部「调整窗」按钮或 Stage HUD「精调」按固定 id 路由打开；可独立关闭；反复开关幂等，禁止每次点击 new 容器 |
| **S1 MR 临摹舞台** | `Stage(id="TracePaperStage", immersion=Immersion(0,0,100))`，`StageStyle.Mixed` | 彩色透视；世界坐标纸面面板按 frame 放置（0.5 m 基准 AttachmentPanel 缩放）；相机锚定 HUD（offset `(0,-0.31,-1.35)` m，556 dp 宽、最高 400 dp 可滚动，锚定失败回退固定坐标）；准星 0.12 m 面板 | 三点标定、准星、叠加渲染、Stage 精简 HUD | W1「开始标定」经权限检查后 `openStage`；Back/手柄 B/Esc 经 `BackHandler` + `OnBackInvokedCallback` 关 Stage；`DisposableEffect` 中 `TraceStage.close()` 拆实体、停跟踪协程、释放面板 |
| 校准页 / 设置 | W1 内 Composable 路由 | 1120×820（随 W1 容器） | S2 / S6 | W1 内导航，Back 按路由栈返回 |

**多窗口红线由 W1 + W2 两个独立 Planar 窗口满足**：评委可在 Shared Space 同时看到图库与调整台并操作，满足 Space Program「多窗口是基本要求」。W2 与 S1 在 Stage 打开时的同屏可见性以 Space Pro 真机 SDK 6.3.4 行为为准（Day6 联调回写）；即使 Stage 切换后 W2 被系统暂存，W2 在进 Stage 前与退出后均完整可用，且 Stage HUD 提供等价高频操作，主流程不依赖三表面同屏。

**状态共享**：`TraceApplication` 持有 app 单例 `TraceSessionController`（`SupervisorJob + Main.immediate`，暴露 `StateFlow<TraceSessionState>`），下挂 `LibraryRepository`、`TraceStore`、`TraceI18n`；W1/W2/Stage 均 collect 同一实例并发 intent，**禁止各 Composable 自建控制器**。Stage 内 `TraceStageRuntime` 持有 50 ms 跟踪循环与 kernel 场景，通过回调把标定完成/失效上报 Controller。Stage STOPPED 时暂停跟踪循环并保留 controller 中 profile/状态，RESUMED 先走恢复校验，不直接清空已完成 frame。W2 开关 30 次后用 `dumpsys activity activities` / `dumpsys window` 核对窗口数恒定。

## 7. 数据模型与持久化

### 7.1 会话状态

```kotlin
data class TraceSessionState(
    val language: AppLanguage = AppLanguage.ZH_CN,
    val references: List<ReferenceItem> = emptyList(),
    val current: ReferenceItem? = null,
    val adjustments: Adjustments = Adjustments(),
    val calibration: CalibrationState = CalibrationState.Idle,
    val statusMessageKey: String? = null,   // TraceCopy 键，可带角点序号参数
    val settings: TraceSettings = TraceSettings(),
    val consoleOpen: Boolean = false,
)
data class Adjustments(
    val opacity: Float = 0.62f,          // 0..1（UI 显示不透明度百分比）
    val scale: Float = 1f,                // 0.25..2.0
    val rotationDeg: Int = 0,            // -180..180
    val ink: InkColor = InkColor.INK_BLACK,
    val lineArtEnabled: Boolean = false,
    val lineArtStrength: Int = 50,       // 0..100
    val locked: Boolean = false,
    val visible: Boolean = true,
)
enum class CalibrationStatus { NO_REFERENCE, CALIBRATING, CALIBRATED, RECOVERING, INVALID, RESTORED }
```

`ReferenceItem(id, displayName, sourceKind: BUNDLED|SAF|GAZEDROP|SHARE|USB, sourceUri?, storedFile, width, height, addedAtEpochMs, license?)`。所有变更经 Controller reducer 方法，clamp 与状态机迁移在领域层并配单测；锁定后变更被拒。

### 7.2 存储位置与文件

根目录 `context.filesDir/tracespace/`（`/data/data/io.github.boulea7.tracespace/files/tracespace/`）：

- `settings.json`：schemaVersion、language、默认调整、无障碍开关、触觉/音效开关。
- `library.json`：`{schemaVersion:1, items:[...]}`；内置 16 条 `storedFile` 为空（从 `res/drawable/line_*.xml` / assets 渲染）。
- `profiles.json`：§5.6 profile 数组。
- `references/<id>.<ext>`：导入图片字节副本（复制而非仅持 URI，GazeDrop 目录清理/URI 失效后仍可用）。
- `cache/thumb/<id>.png`（≤320 px，Lru 内存缓存 ≤32 张）、`cache/calibration/sheet.png`；增强位图缓存 ≤6 张 LRU。

写入统一 `TraceStore.writeJsonAtomic`：写 `*.tmp` → fsync → rename；每次成功保留 `.bak`（上一版主文件）；读取顺序主文件 → `.bak` → 默认；主备皆坏则改名 `*.corrupt-<ts>` 隔离并以默认状态启动（状态条提示，不崩溃）。`schemaVersion=1`，预留迁移链与测试。`allowBackup=false`，不进云备份。

### 7.3 标定数学常量（kernel 冻结值，测试锁定，产品层不改数学）

`MinEdgeM=0.02`、`MaxEdgeM=3f`、`MaxPoseAgeMs=300`、`DriftToleranceM=0.001f`、`SkewRatioLimit=0.42f`、`RayLimitM=8f`、覆盖探测偏移 5 mm/容差 1 mm/射线上限 10 mm、`OverlayLiftM=0.001f`、`PanelSideMeters=0.5f`、准星目标 8 mm/面板 0.12 m、解码长边 2048、线稿处理长边 1600。

三点定 frame：`width=|m1−m0|`；`right=(m1−m0)/width`；`skew=(m2−m0)·right`；`down=(m2−m0)−right·skew`；`height=|down|`；`up=−down/height`；`normal=right×up`；`center=m0+right·width/2−up·height/2`。产品化仅把 frame 构造抽为纯函数 `PaperFrame.fromMarks` 并增加锚点局部坐标编解码恢复工厂（`AnchorCodec` 纯 Kotlin 数学 + JSON，JVM 往返测试）。

### 7.4 内置线稿库（16 张原创，Apache-2.0）

`leaf-ginkgo`（银杏·校准同款，复用已验证 ginkgo.svg）、`branch-sprout` 新芽、`lotus` 莲花、`koi` 锦鲤、`swallow` 燕子、`cat-profile` 猫侧脸、`rabbit` 兔子、`mountain-sun` 山峦日出、`cottage` 林间小屋、`bicycle` 自行车、`coffee-still` 咖啡静物、`mandala` 曼陀罗、`geometric-face` 几何人像、`robot-buddy` 小机器人、`dino` 简笔恐龙、`flower-bouquet` 花束。每张同时产出 `artwork/lineart/<id>.svg` 母版与 `res/drawable/line_<id>.xml`（viewport 500），`assets/lineart/catalog.json` 登记 id/中英文名/分类/建议尺寸/许可，`assets/lineart/LICENSES.md` 逐张声明原创 Apache-2.0；CI 校验 16 条三处齐备且 XML 良构。**禁止**从任何对标应用云库或含第三方角色来源取图。

## 8. 音频、触觉与无障碍

**音频/触觉**

- 仅三类短反馈：取点成功、标定完成、锁定切换；≤20 ms 短触觉经矩阵封装 `SpatialHapticFeedback`（Vibrator/HyperSense，try/catch，设备不可用静默）；轻音效经 `SpatialAudioCuePlayer` 播放自录/CC0 短音或代码生成音，不引入音频包、不申请音频权限。
- hover、滑块拖动、按钮聚焦零震动零音效；设置中可分别关闭「取点触觉」「取点音效」。

**无障碍**

- **降低透明度 / 实底面板**：设置「实底面板（Reduce Transparency）」开启后所有玻璃面板改不透明暖白 `#FBF8F1` + 实色边，复杂透视背景上保证可读；叠加参考图本身的不透明度由用户独立调节（最低可到全透明）。
- **大字号**：标准 17 sp 正文 / 大 19 sp 两档，作用于 `TraceTokens` 文本样式令牌；大字号下控件纵向堆叠不截断，中英 × 字号截图回归。
- **减少动效**：关闭倒计时以外的过渡/弹簧与 hover 位移。
- **手柄/键盘等价**：

| 操作 | 裸手眼手 | 手柄 | 物理键盘 |
| --- | --- | --- | --- |
| 面板按钮 | 注视 hover + 捏合 | 射线指向 + 扳机 | Tab 焦点 + Enter/Space |
| 标定取点 | 倒计时捏合后转头保持 3 s | 头瞄角点 + 扳机/`A` | 头瞄角点 + `Space`/`Enter` |
| 滑块微调 | 注视/捏合拖拽 | 射线拖拽/摇杆 | 聚焦后 `←/→`（±1，Shift ±5） |
| 隐藏参考图 | 按钮 | 按钮 | `H` |
| 锁定/解锁 | 按钮 | 按钮 | `L` |
| 重新标定 | 按钮 + 二次确认 | 同 | `R`（二次确认） |
| 退出 Stage/关窗 | 退出按钮/系统返回手势 | B 键/系统返回 | `Esc` |
| 语言切换 | W1 顶部按钮 | 按钮 | Tab 到按钮 Enter |

- 所有可点元素 ≥60 dp 且有 contentDescription；滑块有 semantics 与方向键支持；纯键盘可完成选图→标定→调整→退出全流程；不做文本输入，无 IME 依赖。
- 全 UI 简中（默认）/ English 双语：自研 Kotlin `TraceCopy` 数据类字符串表 + `AppLanguage` + `TraceI18n.copyFor(language)` 即时切换（不用资源 locale 重建 Activity，避免 Stage/tracker 重建）；启动器 `app_name` 走 `values/strings.xml`（中文默认）与 `values-en/strings.xml`；键齐全性由编译期数据类 + `I18nCompletenessTest` 保证。

## 9. 技术栈、架构与边界

- Kotlin 2.1.20 + AGP 8.13.2 + JDK 21 + compileSdk/minSdk/targetSdk 35 + Gradle wrapper；PICO Spatial BOM 6.3.4（core/foundation/ui.platform/ui.foundation/ui.design/ui.sense/ui.tracking）；`arm64-v8a`；`useLegacyPackaging=false`、16 KB 对齐；Manifest 仅 `com.picovr.permission.SPATIAL_DATA`，含 VIEW/SEND `image/*` intent-filter、`pico.spatial.use_experimental_api=1`、R1001 三层图标 meta（`icon.3d.list`/`icon.sdf.list`）、`configChanges` 全、`enableOnBackInvokedCallback`、`allowBackup=false`。
- 不引入 Coil/Glide、Room/DataStore、OkHttp/Retrofit、OpenCV/ZXing/AprilTag、任何分析/崩溃 SDK；依赖面与已验证 tracing-table 基线对齐，许可全宽松（Apache-2.0/MIT/ISC/BSD）或 PICO 专有 SDK（构建时从 PICO 制品镜像拉取，**不提交 SDK 二进制**，README 写明前置）。
- 分层依赖方向：`platform → ui → app(controller) → domain/data → kernel`；kernel（保留原包 `dev.spacepro.tracing.kernel` / `dev.spacepro.measure`，文件头 vendoring 声明：来源仓、快照 commit、MIT、修改点）不依赖产品层；`TraceStore` 用 org.json + java.io 且路径可注入（JVM 临时目录测试）；`LineArtProcessor`/`AnchorCodec`/frame 数学为纯 Kotlin。内核最小补丁：frame 抽纯函数 + restore 工厂、跟踪 RECOVERING 宽限与 `restore(frame, anchorId)`、PaperImage 绘制参数扩展 `TracePaintParams(alpha, inkColor, enhancedBitmap)`、HUD/Application 产品化替换；数学/跟踪/准星/渲染不动。
- 线程：应用级 `SupervisorJob + Main.immediate` 作用域；IO/解码/像素/JSON 在 `Dispatchers.IO`；禁止 GlobalScope 与主线程重活；跟踪循环 50 ms（20 Hz）、平面 provider 进程级 Mutex；`CancellationException` 重抛；导入 generation 取消旧解码。
- 渲染：单张参考位图 + Android Canvas 绘制到 Spatial `AttachmentPanel`，无 OpenGL/自定义 shader/引擎；`SpatialView.update` 内零 IO、零大对象分配；Paint/RectF/Matrix remember 复用；旧 bitmap 切换时 recycle；Stage 关闭完整拆树。
- 外部边界：与 GazeDrop（独立仓）无代码/构建依赖，仅约定 `Downloads/GazeDrop` 目录与 `image/*` 分享 Intent；不修改 `pico-space-pro-kit` 仓库，只复制冻结快照并在 `ASSET_CREDITS.md`/`THIRD_PARTY_NOTICES.md` 注明来源 commit；与矩阵其他仓无构建依赖。
- 构建与验证命令：`JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew --offline assembleDebug testDebugUnitTest`；另跑 `assembleDebugAndroidTest`、`node tools/spatial-lint/cli.mjs --strict`、`scripts/check-ip-gate.sh`、`scripts/zero-leak-audit.sh`、`scripts/verify-licenses.sh`；GitHub Actions JDK21 跑单测与 lint。

## 10. 明确不做（MVP v1.0 范围外，不得留半成品入口）

- 曲面墙/柱面 warp、透视畸变校正、任意非平面投影。
- AprilTag/二维码打印标记自动检测与重定位（二期；许可已预核 BSD-2/Apache-2.0，引入时走台账与 SHA 固定）。
- OpenCV 边缘检测、线稿矢量化、图片/笔迹导出；MVP 的「作品」是用户在真实纸上的笔迹，App 不采集笔迹。
- 课程库、视频教程、语音引导/TTS（二期可联动 HoloVoice）。
- 云图库、账号、云同步、订阅、付费 DLC、内购、排行榜、社交、多人协作/共享标定。
- 眼动追踪取点（MVP 瞄准用头部前向射线；眼动仅用于面板 hover）。
- 任何网络请求、遥测、崩溃上报；不申请 INTERNET。
- Full Space 独占沉浸（本产品是 Shared Space 空间应用 + Mixed 透视 Stage）。

## 11. 性能与稳定性预算

- APK ≤ 80 MB（arm64-only、矢量素材、无大资源）；冷启动到 W1 可交互 ≤ 3 s；「开始标定」到 Stage 准星出现 ≤ 5 s。
- 运行 PSS 稳态 ≤ 500 MB（红线 700 MB）；soak 第 5 分钟后稳态，末 10 分钟均值较第 5–10 分钟增长 < 20%，无单调线性泄漏；W2 开关 30 次窗口/Compose 树/Activity 数不增长，无 Bitmap 未回收告警。
- 90 Hz 下 W1/W2 交互稳态 ≥ 80 fps；滑块拖动 gfxinfo 90 百分位帧 ≤ 11.1 ms、jank 比例 < 5%；Stage 每帧 App 侧 ≤ 6 ms，跟踪射线求交（三角形通常 <500）单次 < 1 ms；`SpatialView.update` 零分配。
- 30 分钟连续 Stage 会话无 thermal throttling/severe，温度曲线末段趋平，佩戴无烫感/眩晕主诉。
- 标定精度真机目标：100 mm 打印格三点标定后尺测叠加方框边长误差 ≤ 3 mm、四角/边中点目视偏差 ≤ 5 mm（亮白纸/深色卡纸/浅色墙面 × 顶灯/侧光记录实测；不达标不得带已知错位提交）。

## 12. 验收清单（评审可逐项验证）

**A. 交付与准入**

- [ ] Space Pro（PICO OS 6）安装/启动/退出/再启动恢复正常；包名 `io.github.boulea7.tracespace`、标签「空间描图台」；APK ≤80 MB、arm64-v8a、16 KB 对齐、R1001 三层 1024 图标 meta 齐备。
- [ ] 公开仓含 Apache-2.0 LICENSE、`THIRD_PARTY_NOTICES.md`、`ASSET_CREDITS.md`（MIT 内核来源 commit、CC0/图标许可）、README（构建/安装/测试/标定/参赛）；锁定参赛 Commit ID；图标与海报规格达标。
- [ ] `assembleDebug`、`testDebugUnitTest`（内核 3 个既有测试类 + codec/线稿/存储/状态/i18n/catalog 新增测试全绿）、`assembleDebugAndroidTest`、`spatial-lint --strict`、IP/secret/许可门禁均通过。

**B. 首启、权限与离线**

- [ ] 清数据首启即见 W1 图库与默认选中银杏，30 秒内可点「开始标定」；无登录。
- [ ] **Manifest 无 INTERNET；飞行模式下完成内置库选图、三点标定、全部调整、校准页生成与分享面板拉起全流程，无崩溃、无网络等待卡死。**
- [ ] 首次进 Stage 触发 SPATIAL_DATA 说明与请求；拒绝后有设置引导且不崩溃；权限列表仅含 SPATIAL_DATA（无相机/麦克风/存储全量/位置）。

**C. 选图与校准页**

- [ ] 16 张原创线稿网格显示/选中/标定可用；catalog、drawable、SVG 三处齐备；IP 门禁 0 命中。
- [ ] SAF 本地图片（含 U 盘）解码方向/透明/长边正确，复制私有目录、缩略图与来源标记正确；坏文件有错误态且不丢当前图。
- [ ] VIEW/SEND 分享图片冷启动与热启动各一次正确接收并设为当前参考。
- [ ] GazeDrop 收件箱可定位 `Download/GazeDrop`（或手动导航）并打开测试图，真机端到端一次成功。
- [ ] 校准页 A4 PNG 经 FileProvider 分享无 FileUriExposed 异常；SVG 母版与 100 mm 常量几何测试通过。

**D. 三点标定与精度**

- [ ] 开口双色准星在亮/暗背景下纸角中心可见；命中平面跟随头部；无命中/姿态过期（>300 ms）取点被拒并有文案。
- [ ] 倒计时取点三步走通；扳机/A/空格立即取点等价；裸手捏合 HUD 路径可用。
- [ ] 五类错误（无表面/跨平面/边距 2 cm–3 m/直角 42%/姿态）文案正确且可重试。
- [ ] 100 mm 打印格尺测边长误差 ≤3 mm、偏差 ≤5 mm（三种表面记录）；旋转 90°/45° 保持比例且包围盒适配；隐藏参考图可看清笔迹。

**E. 调整与线稿**

- [ ] 透明度（默认 62%）、大小 25–200%、旋转 ±180° 1° 步进在滑块/按钮/键盘下全部生效并 clamp；W2 与 Stage HUD 实时同步。
- [ ] 5 色着色端点正确（黑线→所选色、白底透明）；增强开关/强度后台生效、有缓存与进度；纸白在暗底可读。
- [ ] 锁定后变换/重标禁用而隐藏/解锁/退出可用；重新标定二次确认生效且参数保留。

**F. 锚点恢复与失效**

- [ ] 标定后 `profiles.json` 合法可解析；force-stop 重启同参考进 Stage，锚点有效时自动 RESTORED frame 与全部调整并提示。
- [ ] 移除锚点/移动纸 >1 mm/三点脱离覆盖时，叠加 ≤1 s 隐藏并显示对应原因，无错位残留；重新标定恢复。
- [ ] 头姿短暂中断（<10 s）RECOVERING 且 frame 不丢；超时 INVALID。
- [ ] JSON 主文件损坏从 `.bak` 恢复；主备皆坏隔离并默认启动不崩溃。

**G. 多窗口与生命周期**

- [ ] W1 与 W2 为两个独立 Planar 窗口，可移动/缩放/关闭；W2 调整即时影响 Stage 叠加（Stage 打开时）或下次进入。
- [ ] W2 反复开关 ≥30 次无崩溃、无重复容器、窗口数与内存不增长。
- [ ] Stage 退出/返回/B/Esc 层级正确；关闭后跟踪协程与 50 ms 循环停止（logcat 无持续循环）。

**H. 双语与无障碍**

- [ ] 中/英切换即时覆盖 Stage HUD、W2、设置、错误文案，不重启 Stage、不丢标定；i18n 键齐全测试通过；除注释与 TraceCopy 外无硬编码中文。
- [ ] zh/en × 标准/大字号 × 透明/实底截图无截断重叠；对比 ≥4.5:1；热区 ≥60 dp；contentDescription 齐全；纯键盘全流程走通。
- [ ] 减少动效下无弹簧/hover 位移；实底面板在复杂透视背景可读。

**I. 30 分钟稳定性（赛事准入硬门槛）**

- [ ] 在 Space Pro 真机按 soak 脚本执行至少一轮完整 30 分钟、6 轮循环（图库滚动与选图、W2 全部调整各 5 次、两条取点路径标定、SAF/分享导入、校准页分享、W2 开关累计 ≥30 次、语言切换 4 次、无障碍切换、≥2 轮抽纸/移纸失效演练、≥2 次 force-stop 恢复演练），报告写入 `docs/soak-tracespace-<date>.md`（设备序列号脱敏）。
- [ ] **30 分钟 0 崩溃、0 ANR、无卡死、无数据丢失**；每轮主流程 ≤6 分钟可重复。
- [ ] 每 5 分钟采样 meminfo/gfxinfo/thermalservice/thermal_zone/logcat：PSS 稳态且增长 <20% 无泄漏；帧率达 §11 预算；无 THROTTLING/SEVERE；无 FATAL/ANR。
- [ ] 数据一致性：三个 JSON 合法且 schemaVersion=1；kill 后主文件或 `.bak` 完整；导入副本与 library 条目一一对应。
- [ ] 真机裸手（无手柄）完成「选图→标定→调整→隐藏→退出→恢复」全流程；手柄与键盘路径分别验收；佩戴 30 分钟无明显眩晕/眼干/烫感主诉。
- [ ] 另录 <3 分钟真实实录视频（前 15 秒为「A4 三角标定 → 原创银杏线稿精确叠加 → 落笔」闭环），并备 3 个连续标定会话 + 3 次导入 + 20 次 W2 开关 + 2 次 kill 恢复的演示短测。

## 13. 里程碑（对齐 2026-12-19 提交截止）

Day1（12-05）仓与 vendoring 内核冻结、assembleDebug + 内核测试绿；Day2 领域层/Controller/存储/codec/导入；Day3 W1 骨架 + i18n + 首批线稿；Day4 16 张线稿齐备 + 三条选图通道；Day5 校准页 + 内核产品化补丁；Day6 Stage 标定集成 + W2 首版；Day7 调整全量 + 联调；Day8 锚点恢复 + 设置/无障碍/i18n 走查；Day9（12-13）Space Pro 真机第一轮（三通道、精度、GazeDrop、性能、门禁、R1001 图标）；Day10（12-14）30 分钟 soak 与报告、APK、文档定稿；12-15–16 回归与素材；12-17 材料冻结（Commit ID）；12-18 模拟提审；12-19 09:00（UTC+8）前提交。非 MVP 项一律不插入。
