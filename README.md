# 临摹台 TraceSpace

简体中文 · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

戴上 PICO Space Pro，把半透明线稿叠在纸张、画板或墙面上，沿着轮廓落笔。临摹台为 Vibe Lab 开发，离线运行，无需账号。应用界面支持简体中文和英文。

![TraceSpace · PICO Space Pro](store/poster-2560x1440.jpg)

## 第一次临摹

1. 在图库（W1）选一张内置线稿，例如银杏纹样。也可以用系统文件选择器从相册、U 盘或 `Download/GazeDrop` 导入，或从其他应用分享图片。
2. 准备一张纸，或在墙上标出矩形。要检查尺寸，可从「校准页」分享 A4 图片，按 100% 实际大小打印，关闭「适应页面」。用尺量 100 mm 方框，误差超过 2 mm 就重新打印。
3. 点「开始标定」，允许访问空间数据。缓慢环顾，让头显识别平面。依次对准同一平面的**左上 → 右上 → 左下**，逐角点「立即取点」，也可用 3 秒倒计时留出转头时间。
4. 用右下角核对位置。若只有尺寸不符，在调整窗（W2）微调「大小」。若边线不平行，或恢复上次标定后发现纸张移位，请重新标定。
5. 在 W2 调不透明度、旋转和五种墨色，满意后按 `L` 锁定，再按 `L` 解锁。按 `H` 隐藏或显示参考图，检查笔迹。选「纸白」会开启线稿增强，并将不透明度提高到至少 85%，之后仍可手调。

| 商店方形海报 | MR 临摹示意 |
| --- | --- |
| ![商店方形海报](store/square-poster-1024.jpg) | ![MR 临摹示意](store/detail-1.jpg) |

海报使用 JVM 渲染的 Compose 界面，右图为程序合成。两者均非头显实拍。 [物料制作](store/README.md) · [纸张来源](store/source/PAPER_SOURCES.md)

## 构建与验证

`io.github.boulea7.tracespace` · arm64-v8a · Android API 32+ · Kotlin 2.1.20 · AGP 8.13.2 · PICO Spatial SDK 6.3.4

使用 JDK 17（CI）或 21，将 `ANDROID_HOME` 指向装有 API 35 和 Build Tools 35.0.0 的 Android SDK。在仓库根目录运行

```sh
./gradlew assembleDebug testDebugUnitTest
```

连接已授权调试的头显后，用 `./gradlew installDebug` 安装。依赖缓存齐全时可加 `--offline`。默认发布包未签名，由 Vibe Lab 云端签名。

**待真机验收**。100 mm 方框边长误差 ≤3 mm、角点与边中点偏差 ≤5 mm 是目标。平面跟踪、重启后恢复和连续使用 30 分钟仍需在头显上验证。

[规格](docs/SPEC.md) · [运行时](docs/RUNTIME_WIRING.md) · [开发记录](docs/DEVELOPMENT.md) · [参与贡献](CONTRIBUTING.md)

## 隐私政策 · Apache-2.0 · MIT

应用未声明 `INTERNET` 权限。导入图片保存在应用私有目录，删除图库中的导入项会清除副本和缩略图，原图保留。 [隐私政策](PRIVACY.md)

产品代码与 16 张原创线稿 · [Apache-2.0](LICENSE)

[MIT 参考内核 · pico-space-pro-kit](THIRD_PARTY_NOTICES.md) · [LICENSE-MIT](third_party/tracing-kernel/LICENSE-MIT) · [素材署名](ASSET_CREDITS.md)
