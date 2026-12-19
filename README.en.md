# TraceSpace

[简体中文](README.md) · [繁體中文](README.zh-TW.md) · English · [日本語](README.ja.md) · [Русский](README.ru.md)

Trace a translucent drawing on paper, a drawing board or a wall with PICO Space Pro. Built for Vibe Lab, TraceSpace works offline without an account. The app interface supports Simplified Chinese and English.

![TraceSpace · PICO Space Pro](store/poster-2560x1440.jpg)

## Trace your first drawing

1. Pick a built-in drawing such as the ginkgo in the library (W1). You can also use the system picker to import from Photos, a USB drive or `Download/GazeDrop`, or share an image from another app.
2. Lay out a sheet of paper or mark a rectangle on the wall. To check scale, share the A4 sheet from **Calibration** and print at 100% with Fit to page off. Measure the 100 mm square with a ruler. Reprint if the error exceeds 2 mm.
3. Select **Start calibration**, allow spatial data access and slowly look around until the headset detects the surface. Mark **top left → top right → bottom left** on the same plane. Mark each point immediately or use the three-second countdown to turn and aim.
4. Check the bottom-right corner. If only the size is off, adjust **Scale** in the console (W2). Recalibrate if the edges diverge or the paper has moved since the last saved calibration.
5. In W2, adjust opacity and rotation and choose one of five ink colors. Press `L` to lock or unlock, and `H` to hide or show the reference to check your strokes. Paper White enables line enhancement and raises opacity to at least 85%. You can change both afterward.

| Square store poster | Illustrated MR overlay |
| --- | --- |
| ![Square store poster](store/square-poster-1024.jpg) | ![Illustrated MR overlay](store/detail-1.jpg) |

The posters use Compose frames rendered on the JVM. The right image is a composite. These are illustrative previews, not headset captures. [Store artwork](store/README.md) · [Paper sources](store/source/PAPER_SOURCES.md)

## Build and verify

`io.github.boulea7.tracespace` · arm64-v8a · Android API 32+ · Kotlin 2.1.20 · AGP 8.13.2 · PICO Spatial SDK 6.3.4

Use JDK 17 (CI) or 21. Set `ANDROID_HOME` to an Android SDK with API 35 and Build Tools 35.0.0. Run from the repository root.

```sh
./gradlew assembleDebug testDebugUnitTest
```

With a headset connected and debugging authorized, run `./gradlew installDebug`. Add `--offline` once all dependencies are cached. Vibe Lab signs the default unsigned release APK in the cloud.

**Headset validation pending.** The targets for a 100 mm square are ≤3 mm side-length error and ≤5 mm offset at corners and edge midpoints. Plane tracking, restoration after restart and a 30-minute session also need device testing.

[Specification](docs/SPEC.md) · [Runtime](docs/RUNTIME_WIRING.md) · [Development notes](docs/DEVELOPMENT.md) · [Contributing](CONTRIBUTING.md)

## Privacy · Apache-2.0 · MIT

The app declares no `INTERNET` permission. Imports go into private app storage. Removing an import deletes the copy and thumbnail and leaves the original intact. [Privacy](PRIVACY.md)

Product code and 16 original drawings · [Apache-2.0](LICENSE)

[MIT reference kernel · pico-space-pro-kit](THIRD_PARTY_NOTICES.md) · [LICENSE-MIT](third_party/tracing-kernel/LICENSE-MIT) · [Asset credits](ASSET_CREDITS.md)
