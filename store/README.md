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
  PY=~/Developer/Personal/vibelab-starter/.venv/bin/python  # Pillow 13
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
PY=~/Developer/Personal/vibelab-starter/.venv/bin/python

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
# Render all fifteen store frames straight into store/screens/real-*.png.
# The dependency set is already in the local Gradle cache (same baseline as the
# sibling lamp-letters-xr / cloudbreath-xr / vibelab-starter apps); add
# --offline as below once resolved, or drop it for the first resolution.
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# The same fifteen screenshot tests also run as part of the full gate:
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

The fifteen committed frames (qualifier density xhdpi = 2.0, so dp sizes render at
2x pixels; dimensions verified from IHDR and re-Read after the 2026-12-04
Stage-HUD-parity / onboarding / calibration / single-ink-composite round):

| File | Size (px) | Frame / state |
| --- | --- | --- |
| `screens/real-library-zh.png` | 2240×1640 | W1 `MainPlanarWindow` at the manifest default `1120×820 dp` (`pico.spatial.windowcontainer.defaultsize`, also `TraceTokens.MainWindowDefaultWidth/Height`), Chinese first frame: wordmark「临摹台」, adaptive grid with the 16 bundled vector line arts really drawn by `BundledArt` (ginkgo selected with Jade check, sprout / lotus / koi in the first row and more peeking), filter row, current-reference dock with the live adjustment summary and the finalized Step 1 status pill |
| `screens/real-library-en.png` | 2240×1640 | Same W1 window in English locale: all chrome, card names, source badges (`Original`) and categories (`Plants` / `Traditional pattern` / `Animals`) localized; the Calibration nav label is the finalized `Calibration` (not `Sheet`) |
| `screens/real-calibration-step-zh.png` | 2240×1640 | `TracePaperStage` three-point flow at the MIDDLE step `AIM_TR` (CALIBRATING, **1-based `角点 2/3`** — Item 1; the fixture advances `CalibrationStepAdvanced(AIM_TR)` and `cornerProgressNumber` maps AIM_TR to 2; `CornerGuide` still consumes the 0-based `cornerIndex`), instruction「请将准星对准纸面或墙面的右上角。」, the real bottom HUD card (556 dp max width = `TraceTokens.StageHudWidth`; the JVM host frames it at 560 dp so the full hint fits) with status badge, corner progress, 倒计时取点 / 立即取点 and 重新取点 / 调整控制台 / 退出舞台 rows plus the wired-paths-only mark hint. The JVM frame renders the HUD card tree only: there is deliberately **no central 2D reticle**; the production reticle is the StageScene head-ray 3D open刻线 on device |
| `screens/real-calibration-step-en.png` | 2240×1640 | Same AIM_TR middle step in EN_US: `Corner 2/3` (singular `Corner n/3`), `Aim at the top-right corner of the paper or wall.`, and the three-button row (`Retake corners` / `Console` / `Exit stage`) guarded against English label clipping / ellipsis |
| `screens/real-calibrated-en.png` | 2240×1640 | Completed CALIBRATED frame in EN_US: badge `Calibrated`, `Corner 3/3` (`cornerProgressNumber` returns 3 for CALIBRATED/RESTORED), the post-calibration row (`Recalibrate` / `Console` / `Exit stage` — the row where the long English console label used to clip), and the new amber `calibDoneHint` (`Calibration complete. Check that the projected art lines up with the 100 mm box … use Scale … or Recalibrate …`) rendered as `TraceMeta(WarnInk, Medium)` between the action row and the keyboard hint, only for CALIBRATED/RESTORED |
| `screens/real-console-adjusted-zh.png` | 1240×1440 | W2 `tracespace_console` at `620×720 dp` (`TraceTokens.ConsoleWidth/Height`, `WindowContainerSize`), scroll top (`initialScrollPx = 0`): title bar, calibration status card with the three-corner guide at AIM_TL and **`角点 1/3`** +「请将准星对准纸面或墙面的左上角。」, 进入 MR 舞台 CTA and 图层调整 with enabled 不透明度 72% / 大小 115% / 旋转 -12° sliders at their real positions; the「线稿颜色」label is fully above the scroll fold |
| `screens/real-console-ink-zh.png` | 1240×1440 | Same W2 scrolled (`ConsoleContent(initialScrollPx = CONSOLE_INK_SCROLL_PX = 668)`) to the ink section: five line-color swatches with 朱红 / Vermilion selected (Jade ring + check), 线稿增强 switch on with 增强强度 64%, and the 隐藏参考图 / 锁定 / 重新标定 action row whose rounded bottoms end ≈17 px above the y=1392 scroll clip — the clean seam reference for the locked action frame |
| `screens/real-console-locked-zh.png` | 1240×1440 | Locked state from the same adjusted sample (the fixture starts the three-point flow, so the status badge reads「三点标定中」/ **`角点 1/3`**; then `setLocked(true)`). Rendered with `ConsoleCaptureHost(initialScrollPx = StoreScreenFixtures.CONSOLE_LOCKED_SCROLL_PX = 132)` so the full status card, the amber lock banner「已锁定：变换控件已禁用，可隐藏参考图或解锁。」and all three disabled slider rows (muted value readings) are inside the frame; the status-card message is the short「参考图已锁定」(the full hint lives only in the amber banner). The frame ends cleanly at the「线稿颜色」section label (glyph bottom ≈ y1371; 69 px to the PNG bottom). The review hint to tune this offset to 150–180 was measured and rejected: the five 60 dp swatch circles start only ~24 content px below the label, so at 168 their arcs are hard-clipped by the y=1392 fold (saturated swatch pixels confirmed at rows 1359–1391); offsets ≤136 keep the swatch row below the fold, and the swatch + action seam is covered by the next frame |
| `screens/real-console-locked-actions-zh.png` | 1240×1440 | Dedicated locked color/actions seam (`CONSOLE_LOCKED_ACTIONS_SCROLL_PX = 792`, derived by 1 px geometry from the clean ink seam plus the ~127 px locked-banner shift): the disabled five-color swatch row (vermilion selected) and the FlowRow with 隐藏参考图 / **解锁** (both stay enabled) / 重新标定 (disabled, muted) are all fully inside the PNG with complete rounded button bottoms at ≈ y1377 (matching the ink frame); the amber banner bottom lands at ≈ y36, fully above the y=48 top clip (no half-cut banner sliver). Used as `detail-7.jpg`'s right-hand second device frame |
| `screens/real-permission-rationale-zh.png` | 2240×1640 | First-calibration in-app permission rationale overlay (`PermissionRationaleOverlay` over an opaque `StoreBackdrop`): title「为什么需要空间数据权限？」, the §4.2 finalized body (Spatial Data detects paper/wall planes and head pose; no camera frames are read; images stay on the headset), and 暂不 / 继续 actions |
| `screens/real-permission-rationale-en.png` | 2240×1640 | Same overlay in EN_US: `Why Spatial Data permission?`, the finalized English privacy wording and `Not now` / `Continue` actions. The gate wiring (`StageLaunchGate` in `LibraryScreen` / `ConsoleWindow`, NEED_PERMISSION banner action → `LaunchActivity.openApplicationDetailsSettings()`) is covered by compilation and the copy-completeness gate; the two frames render the real overlay tree |
| `screens/real-stage-recal-arm-zh.png` | 2240×1640 | The extracted internal `StageRecalibrateButton` in its 3-second armed state inside a 556 dp HUD-width glass card: DANGER soft-red tone with the refresh icon and the finalized armed label「再点一次确认清除当前标定」(the shared `rememberRecalibrateArm` handle drives the HUD button and keyboard R; the arm timer / propagation split is covered by compilation and the JVM gate) |
| `screens/real-onboarding-zh.png` | 2240×1640 | First-run three-step guide (`OnboardingGuideOverlay`, §4.1 finalized ZH copy) over the StoreBackdrop with its own GlassScrim: hero title / offline subtitle, three Jade numbered step blocks (the render strips the duplicated ①/`1.` title prefix because the circle carries the number, same convention as the CalibrationScreen StepCards), the Ink3 two-line footer pointing to Settings → Privacy policy (no unresolved privacy/email placeholders), and 先看校准页 / 开始选图 actions. The `OnboardingGate` persistence (`settings.onboardingSeen`) and the Settings replay button are wired in production `TraceDeskRoot` / `SettingsScreen`; the screenshot host renders the overlay directly |
| `screens/real-onboarding-en.png` | 2240×1640 | Same guide in EN_US: `Trace your line art onto real paper in 3 steps`, the three finalized English step bodies (16 built-in arts, Actual size / 100% sheet, three corners), `View calibration sheet` / `Start picking` and the offline footer |
| `screens/real-calibration-screen-zh.png` | 2240×1640 | The W1 Calibration route (`CalibrationScreen`) in the real W1 glass window + padding: finalized intro, the Compose A4 preview whose Canvas now draws the TL/TR/BL Jade numbered badges 1/2/3 and the BR Muted check badge via native Canvas/Paint (same semantics as the 300 dpi PNG renderer), the three StepCards, the 100% print note and the full-width 分享校准页 PNG button. The share-failure banner path reuses `sheetRenderFailed` via `controller.reportSheetShareFailed()` |

The vector line-art canvases use a frozen 500×500 viewport; `BundledArt` scales
it with `scale(scale, scale, pivot = Offset.Zero)` so the viewport maps onto the
square canvas. (The Compose `DrawScope.scale` default pivot is the canvas center;
the JVM renders caught that the two-argument call shifted every motif
bottom-right and clipped it — the explicit origin pivot fixes the framing for
both the JVM frames and the headset UI.)

Real frames fed to `make_poster.py --screenshot` are **contain-fitted** into
the glass frame (the whole UI stays visible; a warm glass backing fills the
margins). Since the glass 升级点 2 round the wide poster is the **W1 library +
W2 console dual-window hero**: `make_wide_poster(..., console_screenshot=...)`
calls `compose_dual_windows`, which pastes W1
(`screens/real-library-zh.png`, box `(1150,330,2150,1062)`, radius 44) first
and W2 (`screens/real-console-ink-zh.png`, box `(1930,290,2536,1010)`,
radius 36) afterwards via `paste_glass_window` — the same warm-ink blurred
shadow / rounded mask / 5 px white + 2 px Jade-64 rim recipe as
`make_detail_series.frame_screenshot`; W2 overlaps W1's right edge by ~220 px
as the right-front floating window, both stay inside 2560×1440 and left of
x=1150 so the left copy column is untouched. The W1 frame passes through
`soften_library_grid_peek` first (same band fade as detail-2/3). The exact
wide-poster regeneration used for this round (the console frame is loaded
automatically from `store/screens/real-console-ink-zh.png`; pass
`--console-screenshot` to override or `--no-dual-window` for the old
single-frame path):

```sh
PY=~/Developer/Personal/vibelab-starter/.venv/bin/python  # Pillow 13
$PY tools/make_poster.py \
  --screenshot store/screens/real-library-zh.png \
  --title "临摹台" --title-en "TraceSpace" \
  --subtitle "离线 MR 空间临摹 / 墙绘起型投影台：选图、三点标定，把线稿按真实尺寸对齐到纸面或墙面，照着描。" \
  --caption "选图 → 校准格 → 三点标定 → 描图" \
  --caption-en "Pick · Calibrate · Trace in MR"
# rewrites store/poster-2560x1440.jpg (dual-window hero + unified 临摹台
# footer in INK_SECONDARY), store/detail-1.jpg (poster-style; the detail
# series below overwrites detail-1 with the MR composite) and
# store/square-poster-1024.jpg (uses the current store/icon-1024.jpg).
# The dual composition is covered by tools/test_make_poster_dual.py
# (8 PIL tests; skips when Pillow is absent).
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
PY=~/Developer/Personal/vibelab-starter/.venv/bin/python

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
`detail-3` library EN → `detail-4` calibration HUD (caption「标定中：第 2 点 ·
右上角（角点 2/3）」plus a slot-only `backdrop_note` in zh/en stating the HUD is
the real Compose card while the passthrough backdrop is a JVM render placeholder,
not a headset capture; note 2 states the production reticle is the StageScene
head-ray 3D open刻线 pending real-device verification) → `detail-5` console
adjusted → `detail-6` console ink/color/actions → `detail-7` console locked as a
**two-device-frame slot**: left `real-console-locked-zh.png` (banner + disabled
sliders + label seam at scroll 132), right `real-console-locked-actions-zh.png`
(disabled five-swatch palette + the FlowRow with 解锁 at scroll 792), both
contain-fitted in matching rounded boxes `(790,300,1600,1296)` and
`(1640,300,2450,1296)` with the shared shadow / rounded / white-5 px + Jade-64
alpha rim.

The library frames (`detail-2`/`detail-3`) pass through the pure-Pillow
`soften_library_grid_peek(img)` helper in `tools/make_poster.py` before
compositing: it fades only the band y≈0.685–0.735 (the half-visible second grid
row) toward the window color `(244,241,232)` with a vertical sine alpha ramp
(peak alpha 235); every pixel outside the band is copied unchanged. The same
helper is applied to the W1 frame inside `compose_dual_windows` for the
wide-poster dual-window hero.
`tools/test_store_seam.py` (stdlib `unittest`, skips when Pillow is missing)
asserts the outside-band pixels are byte-identical, the band center fades toward
the window color, custom-band/RGBA inputs work, and the `SERIES` detail-7
`screen2` / dual-box coordinates and detail-4 note/caption content are wired.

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

## Brand marks and icon slots (review P2-10 / P2-12)

The project keeps **two distinct marks** and must not merge them:

- **App icon / R1001 upload mark — the three-point geometry mark.**
  `store/icon-1024.jpg` is the full-bleed 1024×1024 JPG (≤ 4 MiB, sRGB, no
  EXIF) used as the Vibe Lab `app.icon` upload; it is the Pillow-drawn white
  liquid-glass tracing sheet carrying the Jade circle / inscribed triangle and
  the three calibration dots (`store/source/icon-source-1024.png`, generator
  `../tools/draw_icon_source.py`). The PICO **PXRC-Package-R1001 layered upload**
  is a separate, in-repo artifact set built by `../tools/make_icon.py`:
  `../app/src/main/res/drawable/icon_3d_layer_0.png` (opaque inscribed-circle
  background, alpha == 255 redline), `icon_3d_layer_1.png` (the Jade glass card)
  and `icon_3d_layer_2.png` (the auto-fitted front geometry mark), plus the SDF
  masks and `values/drawables_3d.xml` array order `[layer_2, layer_1, layer_0]`.
  Verify with `$PY tools/make_icon.py --check` — it must print `check: OK` with
  **FAIL=0 WARN=0** (R1001 redline, JPG byte limit, card margins).
- **Content / wordmark mark — the ginkgo leaf.** The ginkgo
  (`store/source/tracespace-ginkgo-1024.png` and the bundled Compose line art
 「银杏叶 / Ginkgo Leaf」) is the **content mark**: it appears in the W1 top-bar
  brand tile next to the `TraceSpace` wordmark and as the seeded selected
  reference artwork / poster content. It is intentionally NOT the R1001 icon
  geometry mark; the two may coexist (icon = alignment geometry, in-app content =
  the ginkgo line art being traced).

## Before submission (device milestone)

1. All fifteen real Compose frames in `screens/real-*.png` are rendered by the
   JVM pipeline above and individually Read back for the visual gate (no
   clipping, no half-cut labels/cards at folds, no overlap, no CJK line starting
   with a closing punctuation): library zh/en, calibration middle step zh/en
   (`角点/Corner 2/3` with the shared `StageCornerGuide` in the HUD status row),
   completed EN (`Corner 3/3` + quick-adjust ink/swatch and 60 dp hide/lock/
   rotation row + amber done hint + full keyboard hint at the 720 dp test
   frame cap), recal-arm ZH, onboarding zh/en, calibration-screen ZH (numbered
   preview badges), console adjusted / ink / locked (scroll 132 label seam) /
   locked-actions (scroll 792 palette + 解锁 row), and permission rationale
   zh/en. **Re-run `:app:recordStoreScreens` after ANY UI, layout, token or
   TraceCopy string change (including copy-only edits), then re-run
   `make_mr_composite.py` + `make_detail_series.py` + the poster command and
   Read the regenerated JPGs** — committed frames and JPGs must never lag the
   source. The 2026-12-04 parity round also re-recorded the stage frames after
   the Item 1 HUD work and regenerated `detail-1` / `detail-mr-tracing`
   (single-InkBlack ginkgo veins) and `detail-4` (CornerGuide in the embedded
   HUD). Still capture real 2560×1440 headset screenshots on PICO Space Pro after
   the TracePaperStage tracking runtime lands for the frames the JVM cannot
   show: the live MR tracing hook frame with the metric overlay and real
   passthrough, the calibration sheet share flow on device, the armed recal
   state in the live Stage, and the W1+W2 dual-window Shared Space view.
   The JVM onboarding / recal-arm / calibration-screen frames already exist
   as `screens/real-*.png` but are not yet slotted into `detail-1..7`.
2. When real MR captures exist, add them as new `detail-*.jpg` slots (the list
   allows 1–7; replace the synthetic `detail-1` slot or swap the weakest frame)
   and update `../vibelab.yaml`; keep the synthetic composite's 示意 badge and
   `source/PAPER_SOURCES.md` entry truthful — never relabel it as a capture.
3. Re-run the Python pipelines after any brand change, then
   `$PY tools/make_icon.py --check` (must print `check: OK`, FAIL=0 WARN=0) and
   the tool tests `$PY -I -m unittest discover -s tools -p 'test_*.py'`
   (91 tests as of the dual-window poster round, including `test_store_seam.py`,
   `test_mr_composite_colors.py` which asserts the ginkgo veins stay InkBlack
   with zero Jade-dominant sampled pixels, and `test_make_poster_dual.py` which
   covers the W1+W2 dual-window geometry / shadow / overlap / CLI; under a
   system interpreter without Pillow the Pillow classes skip —
   `python3 -I -m unittest discover -s tools` reports 91 ran / 37 skipped).
4. Rebuild the APK (`./gradlew --offline :app:recordStoreScreens assembleRelease`
   also refreshes the frames and the unsigned release APK at
   `app/build/outputs/apk/release/app-release-unsigned.apk`) and run the official
   checker `python3 -I /Users/ln/Developer/Personal/vibelab-starter/tools/vibelab_check.py /Users/ln/Developer/Personal/tracespace-xr`
   from any cwd (or `python3 -I tools/vibelab_check.py` from the repo root; it
   auto-detects the APK and runs the `zipalign -P 16` / ELF 16 KB checks); the
   acceptance line is **FAIL 0**.
