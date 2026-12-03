# Store materials / 提交物料

This folder holds the PICO Vibe Lab and PICO Space Program marketing assets for
**TraceSpace 临摹台**. The canonical icon source is the Pillow-drawn white-glass
geometric mark `source/icon-source-1024.png` (generator `../tools/draw_icon_source.py`);
the icon set is built by `../tools/make_icon.py`; the wide poster / square
poster by `../tools/make_poster.py` (optionally from a screenshot); the
seven-image 2560×1440 detail series by `../tools/make_detail_series.py`; and
the labelled MR tracing illustration by `../tools/make_mr_composite.py`.
Since 2026-12-04 the **real Compose UI is rendered on the JVM** into
`screens/real-*.png` (Roborazzi + Robolectric, no headset / adb needed; see
[Regenerate the real Compose screens on the JVM](#regenerate-the-real-compose-screens-on-the-jvm)).
The committed `detail-2.jpg` … `detail-7.jpg` are dedicated 2560×1440 showcase
frames built from those real PNGs (the whole frame is contain-fitted, never
cropped); `detail-1.jpg` is the clearly labelled **synthetic MR composite**
(`detail-mr-tracing.jpg`; procedural paper plus the same ginkgo paths, with a
persistent 「示意 / Illustration」 badge — not a device capture; provenance in
`source/PAPER_SOURCES.md`). The device-milestone checklist at the bottom still
lists optional 2560×1440 headset captures of the live MR stage.

## Specs (from `../docs/VIBELAB_RULES.md`, evidence 2026-12-04)

| File | Spec | Required by |
| --- | --- | --- |
| `icon-1024.jpg` | 1024×1024 JPG, ≤ 4 MiB, sRGB, no EXIF | Vibe Lab app icon (optional in the form) |
| `poster-2560x1440.jpg` | 2560×1440 (16:9) JPG, ≤ 5 MiB | Wide poster, **required** |
| `detail-1.jpg` | 2560×1440 JPG/PNG, ≤ 5 MiB each, 1–7 images | Detail screenshots, **required** |
| `square-poster-1024.jpg` | 1024×1024 JPG, ≤ 5 MiB | Space Program contest square poster |

The in-package launcher assets are not in this folder: `../app/src/main/res/`
contains the `PXRC-Package-R1001` three-layer PNG icon
(`drawable/icon_3d_layer_{0,1,2}.png`), the matching SDF/depth masks
(`drawable/icon_3d_sdf_{0,1,2}.png`), the flat `mipmap-xxxhdpi/ic_spatial_launcher.png`,
and the `icon_3d_list` / `icon_sdf_list` arrays in
`values/drawables_3d.xml`. The suffix convention matches the official PICO icon
tool and the proven template: **`layer_0` is the opaque inscribed-circle
background** (the R1001 alpha == 255 redline layer), `layer_1` is the single
brand-accent glass card (576×392 at canvas box `(224,316)-(800,708)`, radius
100; TraceSpace accent `#1B6458` Jade), and `layer_2` is the auto-fitted front
mark (the Pillow-drawn white-glass tracing sheet with Jade circle/triangle
geometry and three calibration dots). The XML arrays list the stack
as `[layer_2, layer_1, layer_0]`.

## Brand source marks

- `source/icon-source-1024.png` — **the canonical TraceSpace icon source** (the
  path `make_icon.py` defaults to). A transparent 1024×1024 PNG drawn by
  `../tools/draw_icon_source.py` with Pillow at 4× supersampling: a white liquid
  glass rounded tracing sheet carrying a Jade (`#1B6458`) circle enclosing an
  inscribed triangle (the line-art / projection target) and three Jade
  calibration dots with white clearance halos (the 3-point alignment frame).
  No text, no emoji, no third-party artwork; project-original, Apache-2.0.
  Regenerate with:

  ```sh
  PY=/Users/ln/Developer/Personal/vibelab-starter/.venv/bin/python  # Pillow 13
  $PY tools/draw_icon_source.py
  ```

  (System `python3` has no Pillow; alternatively create
  `/tmp/tracespace-xr-venv` and `pip install pillow`.)
- `source/tracespace-ginkgo-1024.png` — the earlier review-pass brand mark: a
  rice-paper warm-white (`#F7F4EC`) ginkgo leaf with Jade radial veins on a
  transparent 1024×1024 canvas (project-original, Apache-2.0). It stays in the
  repo as an alternate `make_icon.py --source` input and matches bundled line
  art「银杏纹样」; it is no longer the shipped icon source.

## Regenerate the icon set

```sh
# Pillow is required; the sibling vibelab-starter venv already has it, or create
# a venv:  python3 -m venv .venv && .venv/bin/pip install pillow
PY=/Users/ln/Developer/Personal/vibelab-starter/.venv/bin/python

$PY tools/draw_icon_source.py   # optional: redraw source/icon-source-1024.png
$PY tools/make_icon.py --accent '#1B6458'
$PY tools/make_icon.py --check   # expects "check: OK", FAIL=0 WARN=0
```

`make_icon.py` produces the upload JPG, the flat launcher PNG, the three R1001
color layers, the three signed-distance masks and `drawables_3d.xml`, then
verifies the PXRC redline (1024×1024 and every pixel inside the inscribed circle
of `icon_3d_layer_0.png` has alpha == 255), the JPG byte limit and the card
margins. The geometric source run reports source bbox 576×481, fitted mark
329×274 and minimum side padding 15.1% -> PASS.

**Composition rule:** the icon is the unchanged R1001 circle background + one
Jade glass card + the front mark — no ring, no second plate. The mark is
auto-fitted: its alpha ≥ 128 bounding box is scaled to at most 70% of the card
width and 70% of the card height and centered, leaving ≥ 12% padding on every
side.

## Regenerate the real Compose screens on the JVM

The screenshot test
(`../app/src/test/kotlin/io/github/boulea7/tracespace/screenshot/StoreScreenScreenshotTest.kt`)
renders TraceSpace's **real** inner Compose content on the JVM with Roborazzi +
Robolectric (NATIVE Skia graphics) and writes the committed frames to
`screens/real-*.png`. No headset and no `adb` are involved. The Spatial SDK hosts
(`DefaultWindowContainer` / `WindowContainer` / `Stage`, `PicoTheme`, and the
navigator / haptic / audio CompositionLocals) are not rendered; the tests target
the extracted internal content trees — `TraceDeskContent` (W1 library window),
`StageCalibrationContent` (MR three-point HUD), and the already-internal
`ConsoleContent` (W2) — which are the exact composables inside the Spatial panels.
The production call sites in `../app/src/main/kotlin/.../ui/TraceApp.kt`,
`ui/desk/TraceDeskRoot.kt`, `ui/stage/PaperStageScreen.kt` and
`ui/console/ConsoleWindow.kt` keep the same wiring and behavior. Sample state is
built by `StoreScreenFixtures` through the app's own `TraceSessionController` /
`TraceSessionReducer` public intents (the initial state already seeds the 16
bundled Canvas line arts with the ginkgo selected); action callbacks are empty
lambdas or a real `TraceActions` with a null SpatialNavigator.

```sh
# Render the six store frames straight into store/screens/real-*.png.
# The dependency set is already in the local Gradle cache (same baseline as the
# sibling lamp-letters-xr / cloudbreath-xr / vibelab-starter apps); add
# --offline as below once resolved, or drop it for the first resolution.
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# The same six tests also run as part of the full gate:
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest
# Plain testDebugUnitTest writes PNGs under app/build/store-screens so the
# normal unit-test run never mutates the tracked store/screens assets.
```

Each test asserts the PNG exists, is larger than 30 KB and has positive
dimensions parsed straight from the IHDR chunk (the `BitmapFactory` path trips
Robolectric's FileDescriptor interceptor on JDK 21). The Gradle `Test` tasks add
`--add-opens=java.base/java.io|java.lang|java.util=ALL-UNNAMED` for Robolectric
reflection on JDK 21, set `roborazzi.test.record=true` (without the Roborazzi
Gradle plugin this property is what makes `captureRoboImage` rasterize instead of
silently no-op), and `testOptions.unitTests.isIncludeAndroidResources = true`
provides the merged manifest/resources. `app/src/test/resources/robolectric.properties`
sets `graphicsMode=NATIVE`; without it Roborazzi outputs its hierarchy-dump
diagram instead of the real Compose render (the tests still pass). The pinned
versions are Roborazzi / roborazzi-compose `1.49.0`, Robolectric `4.18.1` and
`androidx.test:core` `1.6.1`, all `testImplementation` only and never packaged
into the APK; Roborazzi 1.8x ships Kotlin 2.3 metadata that this repo's Kotlin
2.1.20 compiler cannot read.

The six committed frames (qualifier density xhdpi = 2.0, so dp sizes render at
2x pixels; dimensions verified from IHDR):

| File | Size (px) | Frame / state |
| --- | --- | --- |
| `screens/real-library-zh.png` | 2240×1640 | W1 `MainPlanarWindow` at the manifest default `1120×820 dp` (`pico.spatial.windowcontainer.defaultsize`, also `TraceTokens.MainWindowDefaultWidth/Height`), Chinese first frame: adaptive grid with the 16 bundled vector line arts really drawn by `BundledArt` (ginkgo selected with Jade check, sprout / lotus / koi in the first row and more peeking), filter row, current-reference dock with the live adjustment summary and the bottom status pill |
| `screens/real-library-en.png` | 2240×1640 | Same W1 window in English locale: all chrome, card names, source badges (`Original`) and categories (`Plants` / `Traditional pattern` / `Animals`) localized |
| `screens/real-calibration-step-zh.png` | 2240×1640 | `TracePaperStage` three-point flow at the MIDDLE step `AIM_TR` (CALIBRATING, `角点 1/3`,「请将准星对准纸面或墙面的右上角。」): the open Jade/white reticle and the real bottom HUD card (556 dp max width = `TraceTokens.StageHudWidth`) with status badge, corner progress and 调整控制台 / 退出舞台 actions. The Stage is a Full-Space Immersion with no fixed panel size; the 1120×820 canvas is the store framing of the exact HUD tree |
| `screens/real-console-adjusted-zh.png` | 1240×1440 | W2 `tracespace_console` at `620×720 dp` (`TraceTokens.ConsoleWidth/Height`, `WindowContainerSize`), scroll top: title bar, calibration status card with the three-corner guide, 进入 MR 舞台 CTA and 图层调整 with 不透明度 72% / 大小 115% / 旋转 -12° sliders at their real positions |
| `screens/real-console-ink-zh.png` | 1240×1440 | Same W2 scrolled (`ConsoleContent(initialScrollPx = 668)`) to the ink section: five line-color swatches with 朱红 / Vermilion selected (Jade ring + check), 线稿增强 switch on with 增强强度 64%, and the 隐藏参考图 / 锁定 / 重新标定 action row |
| `screens/real-console-locked-zh.png` | 1240×1440 | Locked state from the same adjusted sample (the fixture starts the three-point flow, so the status badge reads「三点标定中」/ `角点 0/3`; then `setLocked(true)`). Rendered with `ConsoleCaptureHost(initialScrollPx = StoreScreenFixtures.CONSOLE_LOCKED_SCROLL_PX = 132)` so the full status card, the amber lock banner「已锁定：变换控件已禁用，可隐藏参考图或解锁。」and all three disabled slider rows are inside the frame (the old `initialScrollPx = 0` clipped the rotation row); the status-card message is the short「参考图已锁定」(the full hint lives only in the amber banner). Labels, −/＋ icons, tracks **and the 72% / 115% / -12° value readings** are muted / desaturated via the `enabled`-aware `TraceSliderRow` value colour; the frame ends cleanly at the「线稿颜色」section label |

The vector line-art canvases use a frozen 500×500 viewport; `BundledArt` scales
it with `scale(scale, scale, pivot = Offset.Zero)` so the viewport maps onto the
square canvas. (The Compose `DrawScope.scale` default pivot is the canvas center;
the JVM renders caught that the two-argument call shifted every motif
bottom-right and clipped it — the explicit origin pivot fixes the framing for
both the JVM frames and the headset UI.)

Real frames fed to `make_poster.py --screenshot` are **contain-fitted** into
the glass frame (the whole UI stays visible; a warm glass backing fills the
margins). The exact wide-poster regeneration used for this review round:

```sh
PY=/Users/ln/Developer/Personal/vibelab-starter/.venv/bin/python  # Pillow 13
$PY tools/make_poster.py \
  --screenshot store/screens/real-library-zh.png \
  --title "临摹台" --title-en "TraceSpace" \
  --subtitle "离线 MR 空间临摹 / 墙绘起型投影台：选图、三点标定，把线稿按真实尺寸对齐到纸面或墙面，照着描。" \
  --caption "选图 → 校准格 → 三点标定 → 描图" \
  --caption-en "Pick · Calibrate · Trace in MR"
# rewrites store/poster-2560x1440.jpg, store/detail-1.jpg (poster-style; the
# detail series below overwrites detail-1 with the MR composite) and
# store/square-poster-1024.jpg (uses the current store/icon-1024.jpg).
```

Note: invoking `PY=…/python tools/make_poster.py` as a shell prefix only sets
an env var and runs the script via its shebang (system `python3`, which has no
Pillow); run the venv interpreter as `$PY tools/make_poster.py …` as above.

The script uses the bundled OFL font `../tools/fonts/NotoSansSC-VF.ttf`
(Noto Sans SC, SIL OFL 1.1, license alongside the font) so Chinese title text
renders deterministically offline. Outputs are re-encoded below the 5 MiB limit
and checked for exact pixel dimensions. Without `--screenshot` it renders the
built-in two-window UI mock (library grid + dock + console) used only as a
fallback; the shipped poster uses the real library frame.

## Regenerate the seven detail images (detail-1..7)

The upload set listed in `../vibelab.yaml` is produced by two scripts in this
order (both need the Pillow venv):

```sh
PY=/Users/ln/Developer/Personal/vibelab-starter/.venv/bin/python

# 1) MR hook illustration -> store/detail-mr-tracing.jpg AND store/detail-1.jpg
#    (procedural paper + ported ginkgo paths + L marks + reticle + 示意 badge).
$PY tools/make_mr_composite.py

# 2) Showcase frames detail-2..7 from store/screens/real-*.png (bilingual
#    header, buyer note cards, whole-frame contain-fit glass device frame,
#    bottom caption); also re-copies the MR master onto detail-1.jpg.
$PY tools/make_detail_series.py
```

Every output is verified to be exactly 2560×1440 JPEG ≤ 5 MiB. The narrative
order is: `detail-1` MR composite (labelled 示意) → `detail-2` library ZH →
`detail-3` library EN → `detail-4` calibration HUD → `detail-5` console
adjusted → `detail-6` console ink/color/actions → `detail-7` console locked.
The raw `screens/real-*.png` are 2240×1640 / 1240×1440 and do **not** meet
the CLI's exact 2560×1440 check (`docs/VIBELAB_RULES.md`); the series canvases
are the uploadable assets. Paper/texture provenance for the composite is
registered in `source/PAPER_SOURCES.md`.

## Regenerate the icon set

After any `tools/make_icon.py` colour change, regenerate the icon first (the
square poster embeds `store/icon-1024.jpg`), then re-run the poster command so
`square-poster-1024.jpg` picks up the new icon:

```sh
$PY tools/make_icon.py --accent '#1B6458'   # icon JPG + R1001 layers + SDF + XML + launcher PNG
$PY tools/make_icon.py --check              # expects "check: OK", FAIL=0 WARN=0
```

The background disk / flat composite now use the warm rice-paper → jade-mist
gradient (`#FCFAF5 → #E2ECE5`) with Jade + warm-rice glows and a warm-ink
shadow, matching `TraceTokens.kt`; the old cool-blue ambient family is gone.

## Before submission (device milestone)

1. The library (zh/en), the three-point calibration middle step (with the
   right-aligned corner progress), and the W2 console (adjusted / ink section /
   locked with the tuned 132 px scroll and disabled value colours) are rendered
   as real Compose frames in `screens/real-*.png` by the JVM pipeline above;
   re-run `:app:recordStoreScreens` after any UI change and then re-run
   `make_detail_series.py`. Still capture real 2560×1440 headset screenshots on
   PICO Space Pro after the TracePaperStage tracking runtime lands for the
   frames the JVM cannot show: the live MR tracing hook frame with the metric
   overlay, the calibration sheet share flow, and the W1+W2 dual-window
   Shared Space view with real passthrough.
2. When real MR captures exist, add them as new `detail-*.jpg` slots (the list
   allows 1–7; replace the synthetic `detail-1` slot or swap the weakest frame)
   and update `../vibelab.yaml`; keep the synthetic composite's 示意 badge and
   `source/PAPER_SOURCES.md` entry truthful — never relabel it as a capture.
3. Re-run the Python pipelines after any brand change, then
   `$PY tools/make_icon.py --check` (must print `check: OK`) and the tool
   tests `$PY -I -m unittest discover -s tools -p 'test_*.py'`.
4. Rebuild the APK and run `python3 -I tools/vibelab_check.py` from the
   repo root (it auto-detects the APK and runs the `zipalign -P 16` / ELF 16 KB
   checks).
