# 参与 TraceSpace 开发

从[首页](README.md)的三点标定流程开始。先确认问题发生在图库（W1）、调整窗（W2）还是 MR 舞台。反馈错位时，记录表面材质、光照、打印方框实测边长、取点顺序和是否恢复了旧标定。

## 定位改动

- [领域核心](app/src/main/kotlin/io/github/boulea7/tracespace/core/)处理几何、标定状态机、锁定和持久化。保持纯 Kotlin，在 [JVM 测试目录](app/src/test/kotlin/io/github/boulea7/tracespace/)补充边界用例，例如第二点落在另一平面、姿态过期或恢复期间手动取点。
- [跟踪层](app/src/main/kotlin/io/github/boulea7/tracespace/spatial/stage/)与[舞台界面](app/src/main/kotlin/io/github/boulea7/tracespace/ui/stage/)的职责见[运行时接线说明](docs/RUNTIME_WIRING.md)。修改窗口状态时检查 W1、W2 和舞台是否同步。
- 文案改动同步更新 [TraceCopy](app/src/main/kotlin/io/github/boulea7/tracespace/i18n/TraceCopy.kt) 的简中与英文，并检查两种语言下的截断和角点编号。新增素材请更新[来源清单](ASSET_CREDITS.md)，保留[第三方声明](THIRD_PARTY_NOTICES.md)。

## 提交前验证

按首页准备 JDK 与 Android SDK，在仓库根目录运行相关检查。

```sh
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
python3 -I tools/vibelab_check.py "$PWD"
```

JVM 测试报告位于 `app/build/reports/tests/testDebugUnitTest/index.html`。默认 release 产物为 `app/build/outputs/apk/release/app-release-unsigned.apk`。仅修改文档时可检查相对链接、五语导航与 `git diff --check`。

修改商店工具时，在安装 Pillow 的环境中运行 `python3 -I -m unittest discover -s tools`，核对跳过项。普通单测将界面帧写入构建目录，`./gradlew :app:recordStoreScreens` 会覆盖受版本控制的图片，仅在有意更新时按[物料说明](store/README.md)使用。

PR 中说明复现步骤、改动前后表现、已执行的检查和未测项。涉及跟踪时，按[规格](docs/SPEC.md)分别记录 100 mm 方框误差、重启恢复与 30 分钟运行结果。清楚标注真机截图、JVM 渲染帧和合成示意图。
