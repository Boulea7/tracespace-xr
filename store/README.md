# Store materials / 提交物料

This folder holds the PICO Vibe Lab and PICO Space Program marketing assets for
**TraceSpace 临摹台**. The canonical icon source is the Pillow-drawn white-glass
geometric mark `source/icon-source-1024.png` (generator `../tools/draw_icon_source.py`);
the icon set is built by `../tools/make_icon.py`, and the posters / detail image by
`../tools/make_poster.py` (optionally from a real headset screenshot). The committed
wide poster, detail image and square poster are on-brand generated mockups of the W1
library + W2 console; before the final submission freeze they should be supplemented
/ replaced with real 2560×1440 headset captures (see the checklist at the bottom).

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

## Regenerate the poster and detail image

```sh
# Branded mock (no screenshot needed): TraceSpace library grid + dock + console.
$PY tools/make_poster.py

# With a real headset capture (any size; cover-fitted into the glass frame):
$PY tools/make_poster.py \
  --screenshot store/source/tracespace-capture.png \
  --title "临摹台" --title-en "TraceSpace" \
  --subtitle "离线 MR 空间临摹 / 墙绘起型投影台：选图、三点标定，把线稿按真实尺寸对齐到纸面或墙面，照着描。" \
  --caption "选图 → 校准格 → 三点标定 → 描图" \
  --caption-en "Pick · Calibrate · Trace in MR"
```

The script uses the bundled OFL font `../tools/fonts/NotoSansSC-VF.ttf`
(Noto Sans SC, SIL OFL 1.1, license alongside the font) so Chinese title text
renders deterministically offline. Outputs are re-encoded below the 5 MiB limit
and checked for exact pixel dimensions.

## Before submission (device milestone)

1. Capture real 2560×1440 headset screenshots on PICO Space Pro after the
   TracePaperStage tracking runtime lands: hook frame (MR tracing result),
   image pick / library, calibration sheet, three-point marking with reticle,
   metric overlay tracing, and the W1+W2 dual-window Shared Space view.
2. Replace `detail-1.jpg` and add `detail-2.jpg` … `detail-7.jpg` in the
   narrative order hook → pick → calibration sheet → 3-point mark → trace →
   dual-window console; list them in `../vibelab.yaml`.
3. Re-run both scripts after any brand change, then
   `$PY tools/make_icon.py --check` (must print `check: OK`).
4. Rebuild the release APK and run `python3 -I tools/vibelab_check.py` from the
   repo root (it auto-detects the APK and runs the `zipalign -P 16` / ELF 16 KB
   checks).
