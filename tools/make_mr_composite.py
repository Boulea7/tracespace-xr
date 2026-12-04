#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""make_mr_composite.py — TraceSpace store detail image #1: the MR tracing hook.

Produces ``store/detail-mr-tracing.jpg`` (and the numbered upload slot
``store/detail-1.jpg``), both exact 2560x1440 JPEGs <= 5 MiB, showing the
product's core promise — the bundled ginkgo line art rendered semi-transparent
over a real paper sheet with the three L calibration corners and the open
reticle — as a clearly labelled **synthetic illustration**, never as a fake
device capture:

  * the warm rice-paper texture is fully procedural (fixed-seed grain, fibres
    and blotches; no third-party photo). Provenance is registered in
    ``store/source/PAPER_SOURCES.md``;
  * the ginkgo paths are a 1:1 port of the frozen 500x500 viewport paths in
    ``app/src/main/kotlin/io/github/boulea7/tracespace/ui/art/BundledLineArt.kt``
    (``"leaf-ginkgo"``), stroked as a **single InkBlack family** semi-transparent
    line model: the fan outline / stem use ink ``#203632`` at ~63% alpha and
    the ten radial veins use the same hue at ~47% alpha (``INK + (120,)``);
    hierarchy comes only from alpha and the procedural paper texture, matching
    the app's five-color whole-art ColorMatrix tint model (SPEC §5.5) — the
    composite must not raise the real output expectation with Jade veins;
  * the three L marks (TL / TR / BL) and the open two-colour reticle mirror
    the in-app calibration language (``CornerGuide`` / ``StageReticle``);
  * a persistent bilingual badge reads「示意 · 合成演示，非真机截图 /
    Illustration · synthetic composite, not a device capture」.

The real headset MR hook frame (metric overlay, dual-window Shared Space) is
added later from the TracePaperStage runtime per ``store/README.md``.

Requirements: Pillow (the sibling vibelab-starter venv has Pillow 13):
    ~/Developer/Personal/vibelab-starter/.venv/bin/python \\
        tools/make_mr_composite.py
"""

from __future__ import annotations

import math
import random
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter
except ImportError:  # pragma: no cover
    sys.stderr.write("ERROR: Pillow is required: use the vibelab-starter venv python.\n")
    raise SystemExit(2)

# Reuse the frozen brand palette / font / JPEG writer from the poster pipeline.
sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_poster import (  # noqa: E402
    ACCENT,
    ACCENT_DEEP,
    H,
    INK,
    MAX_JPG_BYTES,
    W,
    WHITE,
    gradient_bg,
    load_font,
    save_jpg_limited,
    text_width,
)

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"

# Brand / scene colours (same frozen values as TraceTokens.kt).
PAPER_TOP = (249, 244, 233)      # 暖宣纸亮面
PAPER_BOTTOM = (231, 220, 199)    # 暖纸暗面
PAPER_FIBER_DARK = (176, 158, 128)
PAPER_FIBER_LIGHT = (255, 252, 244)
SCENE_TOP = (240, 235, 225)       # 暖石膏墙
SCENE_BOTTOM = (211, 221, 213)    # 雾绿环境反弹
SHADOW_WARM = (32, 54, 50)        # 暖墨投影

ILLUSTRATION_BADGE_ZH = "示意 · 合成演示，非真机截图"
ILLUSTRATION_BADGE_EN = "Illustration · synthetic composite, not a device capture"
HEADLINE_ZH = "线稿叠在纸面 · 照着描"
HEADLINE_EN = "Semi-transparent line art on real paper — trace it in MR"
BOTTOM_CAPTION = "三点 L 角标定 · 线稿按真实尺寸对齐纸面"

# Paper local canvas (portrait A4-ish ratio 0.8).
PW, PH = 1200, 1500
PAPER_PAD = 180  # transparent padding around the sheet for perspective warping

# Ten radial vein endpoints in the frozen 500x500 ginkgo viewport
# (Kotlin BundledLineArt.kt 'leaf-ginkgo' list of Offset endpoints from
# (250, 322), stroke width 7). Shared with tools/test_mr_composite_colors.py
# so the color test samples the real transformed vein tips.
GINKGO_VEIN_ENDS = [
    (120, 190), (150, 150), (190, 132), (225, 150),
    (275, 150), (310, 132), (350, 150), (380, 190),
    (105, 235), (395, 235),
]


# --------------------------------------------------------------------------- #
# Procedural warm paper texture
# --------------------------------------------------------------------------- #

def make_paper_texture(w: int, h: int, seed: int = 20261204) -> Image.Image:
    """Deterministic warm rice-paper texture: gradient + grain + fibres + blotches."""
    rng = random.Random(seed)
    paper = gradient_bg((w, h), PAPER_TOP, PAPER_BOTTOM).convert("RGBA")

    # Fine luminance grain (Pillow's C noise generator, no numpy needed).
    noise = Image.effect_noise((w, h), 20).convert("L")
    grain = Image.merge("RGBA", (noise, noise, noise,
                                 Image.new("L", (w, h), 26)))
    paper = Image.alpha_composite(paper, grain)

    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)

    # Long paper fibres: sparse short strokes in warm dark / light tones.
    for _ in range(320):
        x = rng.randint(0, w)
        y = rng.randint(0, h)
        length = rng.randint(18, 130)
        # Mostly horizontal fibres with a scatter of vertical ones.
        angle = rng.uniform(-0.22, 0.22) if rng.random() < 0.72 else rng.uniform(
            math.pi / 2 - 0.22, math.pi / 2 + 0.22
        )
        dx = int(length * math.cos(angle))
        dy = int(length * math.sin(angle))
        dark = rng.random() < 0.6
        color = PAPER_FIBER_DARK if dark else PAPER_FIBER_LIGHT
        alpha = rng.randint(8, 22) if dark else rng.randint(10, 26)
        width = 1 if rng.random() < 0.85 else 2
        d.line((x, y, x + dx, y + dy), fill=color + (alpha,), width=width)

    # Soft pulp blotches.
    for _ in range(16):
        cx = rng.randint(0, w)
        cy = rng.randint(0, h)
        r = rng.randint(60, 220)
        tone = (214, 196, 160) if rng.random() < 0.6 else (255, 250, 238)
        alpha = rng.randint(8, 16)
        blot = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        bd = ImageDraw.Draw(blot)
        bd.ellipse((cx - r, cy - r * 0.7, cx + r, cy + r * 0.7),
                   fill=tone + (alpha,))
        blot = blot.filter(ImageFilter.GaussianBlur(r // 3))
        layer = Image.alpha_composite(layer, blot)

    paper = Image.alpha_composite(paper, layer)

    # Gentle edge shading so the sheet reads as a physical page.
    edge = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ed = ImageDraw.Draw(edge)
    ed.rectangle((0, 0, w, h), outline=SHADOW_WARM + (26,), width=26)
    edge = edge.filter(ImageFilter.GaussianBlur(18))
    paper = Image.alpha_composite(paper, edge)
    return paper


# --------------------------------------------------------------------------- #
# Vector helpers (cubic Bezier flattening + round-capped strokes)
# --------------------------------------------------------------------------- #

def cubic_points(p0, p1, p2, p3, steps: int = 26):
    pts = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1.0 - t
        x = (mt ** 3 * p0[0] + 3 * mt * mt * t * p1[0]
             + 3 * mt * t * t * p2[0] + t ** 3 * p3[0])
        y = (mt ** 3 * p0[1] + 3 * mt * mt * t * p1[1]
             + 3 * mt * t * t * p2[1] + t ** 3 * p3[1])
        pts.append((x, y))
    return pts


class PaperPen:
    """Draws the frozen 500-viewport BundledLineArt coordinates onto the paper."""

    def __init__(self, image: Image.Image, scale: float, ox: float, oy: float):
        self.d = ImageDraw.Draw(image)
        self.s = scale
        self.ox = ox
        self.oy = oy

    def p(self, x: float, y: float) -> tuple[float, float]:
        return (self.ox + x * self.s, self.oy + y * self.s)

    def stroke(self, points_view, color, width_view: float, closed: bool = False):
        pts = [self.p(x, y) for x, y in points_view]
        width = max(2, int(round(width_view * self.s)))
        self.d.line(pts + ([pts[0]] if closed else []), fill=color,
                    width=width, joint="curve")
        # Round caps.
        r = width / 2
        for cx, cy in (pts[0], pts[-1]):
            self.d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color)

    def cubic(self, cmds, color, width_view: float, closed: bool = False):
        """cmds: list of ('M',x,y) / ('C',x1,y1,x2,y2,x,y); flattened per segment."""
        cur = None
        chain: list[tuple[float, float]] = []
        for cmd in cmds:
            if cmd[0] == "M":
                if chain:
                    self.stroke(chain, color, width_view)
                cur = (cmd[1], cmd[2])
                chain = [cur]
            elif cmd[0] == "C":
                p1 = (cmd[1], cmd[2])
                p2 = (cmd[3], cmd[4])
                p3 = (cmd[5], cmd[6])
                seg = cubic_points(cur, p1, p2, p3)
                chain.extend(seg[1:])
                cur = p3
        if chain:
            self.stroke(chain, color, width_view, closed=closed)


def draw_ginkgo_on_paper(layer: Image.Image) -> None:
    """Port of BundledLineArt.kt 'leaf-ginkgo' (viewport 500, STROKE=13).

    The motif is scaled to 900 px (S=1.8) and centred on the 1200x1500 sheet.
    The whole leaf uses ONE InkBlack hue (``make_poster.INK`` #203632), matching
    the app's monochrome ColorMatrix tint model: the main fan + stem are ink at
    ~63% alpha (``INK + (160,)``) and the ten radial veins are the same ink at
    ~47% alpha (``INK + (120,)``). Layer hierarchy comes only from stroke alpha
    and the procedural paper grain — never from a second hue (the old Jade veins
    made the marketing composite promise a two-color output the app does not
    produce). Calibration L marks / reticle / badge keep their Jade semantic
    color and are drawn separately by :func:`draw_calibration_marks`.
    """
    s = 1.8
    ox = (PW - 500 * s) / 2.0
    oy = 235.0
    pen = PaperPen(layer, s, ox, oy)
    ink_overlay = INK + (160,)     # 160/255 ~= 63%：主轮廓 / 茎
    vein_overlay = INK + (120,)    # 120/255 ~= 47%：同色叶脉，靠透明度分层

    # Fan outline (same four cubic segments + close as the Kotlin path).
    pen.cubic([
        ("M", 250, 330),
        ("C", 150, 320, 70, 250, 96, 178),
        ("C", 130, 120, 200, 118, 250, 168),
        ("C", 300, 118, 370, 120, 404, 178),
        ("C", 430, 250, 350, 320, 250, 330),
    ], ink_overlay, 13, closed=True)

    # Ten radial veins (Kotlin list of Offset endpoints from (250,322), w=7).
    for ex, ey in GINKGO_VEIN_ENDS:
        pen.stroke([(250, 322), (ex, ey)], vein_overlay, 7)

    # Petiole / stem.
    pen.cubic([
        ("M", 250, 330),
        ("C", 246, 380, 252, 420, 250, 452),
    ], ink_overlay, 13)


def draw_calibration_marks(layer: Image.Image) -> None:
    """Three L corner targets (TL/TR/BL) + open reticle, app HUD language."""
    d = ImageDraw.Draw(layer)

    def l_mark(vx: float, vy: float, dx: int, dy: int) -> None:
        arm = 82
        # White clearance halo first.
        halo = (255, 255, 255, 215)
        d.line((vx, vy + dy * arm, vx, vy, vx + dx * arm, vy),
               fill=halo, width=30, joint="curve")
        core = ACCENT + (255,)
        d.line((vx, vy + dy * arm, vx, vy, vx + dx * arm, vy),
               fill=core, width=14, joint="curve")
        r = 7
        d.ellipse((vx - r, vy - r, vx + r, vy + r), fill=core)

    m = 92
    l_mark(m, m, +1, +1)                       # top-left
    l_mark(PW - m, m, -1, +1)                  # top-right
    l_mark(m, PH - m, +1, -1)                  # bottom-left

    # Open two-colour reticle near the top-right corner (AIM_TR framing).
    cx, cy = 990, 268
    gap, arm_len, w = 30, 52, 11
    bars = [
        (cx, cy - gap - arm_len, cx, cy - gap),          # top
        (cx, cy + gap, cx, cy + gap + arm_len),         # bottom
        (cx - gap - arm_len, cy, cx - gap, cy),         # left
        (cx + gap, cy, cx + gap + arm_len, cy),         # right
    ]
    for x0, y0, x1, y1 in bars:
        d.line((x0, y0, x1, y1), fill=(255, 255, 255, 225), width=w + 14)
    for x0, y0, x1, y1 in bars:
        d.line((x0, y0, x1, y1), fill=ACCENT + (255,), width=w)
    for x0, y0, x1, y1 in bars:
        r = w / 2
        d.ellipse((x0 - r, y0 - r, x0 + r, y0 + r), fill=ACCENT + (255,))
        d.ellipse((x1 - r, y1 - r, x1 + r, y1 + r), fill=ACCENT + (255,))


def build_paper_layer() -> Image.Image:
    paper = make_paper_texture(PW, PH)
    draw_ginkgo_on_paper(paper)
    draw_calibration_marks(paper)
    return paper


# --------------------------------------------------------------------------- #
# Perspective warp (pure-Python homography -> Pillow PERSPECTIVE coeffs)
# --------------------------------------------------------------------------- #

def _solve_linear(matrix: list[list[float]], rhs: list[float]) -> list[float]:
    n = len(rhs)
    a = [row[:] + [rhs[i]] for i, row in enumerate(matrix)]
    for col in range(n):
        pivot = max(range(col, n), key=lambda r: abs(a[r][col]))
        if abs(a[pivot][col]) < 1e-12:
            raise RuntimeError("singular homography system")
        a[col], a[pivot] = a[pivot], a[col]
        pv = a[col][col]
        for j in range(col, n + 1):
            a[col][j] /= pv
        for r in range(n):
            if r == col:
                continue
            factor = a[r][col]
            for j in range(col, n + 1):
                a[r][j] -= factor * a[col][j]
    return [a[i][n] for i in range(n)]


def perspective_coeffs(dst: list[tuple[float, float]],
                       src: list[tuple[float, float]]) -> tuple[float, ...]:
    """Coeffs mapping output (dst quad) pixels -> input (src quad) coords.

    Pillow PERSPECTIVE wants ``x_src=(a x+b y+c)/(g x+h y+1)`` and
    ``y_src=(d x+e y+f)/(g x+h y+1)``.
    """
    rows: list[list[float]] = []
    rhs: list[float] = []
    for (x, y), (u, v) in zip(dst, src):
        rows.append([x, y, 1, 0, 0, 0, -x * u, -y * u])
        rhs.append(u)
        rows.append([0, 0, 0, x, y, 1, -x * v, -y * v])
        rhs.append(v)
    a, b, c, d, e, f, g, h = _solve_linear(rows, rhs)
    return (a, b, c, d, e, f, g, h)


def warp_paper_onto_scene(paper: Image.Image, quad: list[tuple[int, int]]) -> Image.Image:
    """Warp the portrait paper sheet onto ``quad`` (TL, TR, BR, BL) on canvas."""
    padded = Image.new("RGBA", (PW + 2 * PAPER_PAD, PH + 2 * PAPER_PAD), (0, 0, 0, 0))
    padded.alpha_composite(paper, (PAPER_PAD, PAPER_PAD))
    src_quad = [
        (PAPER_PAD, PAPER_PAD),
        (PAPER_PAD + PW, PAPER_PAD),
        (PAPER_PAD + PW, PAPER_PAD + PH),
        (PAPER_PAD, PAPER_PAD + PH),
    ]
    coeffs = perspective_coeffs([(float(x), float(y)) for x, y in quad], src_quad)
    return padded.transform((W, H), Image.Transform.PERSPECTIVE, coeffs,
                             Image.Resampling.BICUBIC)


# --------------------------------------------------------------------------- #
# Scene + overlay typography
# --------------------------------------------------------------------------- #

def build_scene_background() -> Image.Image:
    canvas = gradient_bg((W, H), SCENE_TOP, SCENE_BOTTOM).convert("RGBA")
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # Warm light pool top-left and jade-mist bounce right (soft room ambience).
    for cx, cy, r, color, alpha in (
        (420, 260, 520, (255, 248, 235), 70),
        (2250, 520, 620, (190, 214, 205), 60),
        (1280, 1500, 900, (206, 196, 178), 80),
    ):
        blob = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        bd = ImageDraw.Draw(blob)
        bd.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
        blob = blob.filter(ImageFilter.GaussianBlur(150))
        layer = Image.alpha_composite(layer, blob)
    canvas = Image.alpha_composite(canvas, layer)
    # Subtle scene grain.
    noise = Image.effect_noise((W // 2, H // 2), 10).resize((W, H), Image.Resampling.BILINEAR)
    grain = Image.merge("RGBA", (noise, noise, noise, Image.new("L", (W, H), 10)))
    return Image.alpha_composite(canvas, grain)


def draw_badge(canvas: Image.Image, font_zh, font_en) -> None:
    d = ImageDraw.Draw(canvas)
    pad_x, pad_y = 34, 22
    tag = 58
    gap_tag = 22
    tx = 90 + pad_x + tag + gap_tag
    w_zh = text_width(d, ILLUSTRATION_BADGE_ZH, font_zh)
    w_en = text_width(d, ILLUSTRATION_BADGE_EN, font_en)
    text_w = max(w_zh, w_en)
    pill_w = int(tx + text_w + pad_x - 90)
    pill_h = int(pad_y * 2 + font_zh.size + 10 + font_en.size)
    x0, y0 = 90, 56
    box = (x0, y0, x0 + pill_w, y0 + pill_h)
    d.rounded_rectangle(box, radius=pill_h // 2,
                        fill=(255, 255, 255, 240),
                        outline=ACCENT + (150,), width=3)
    # Jade「示」tag.
    tag_box = (x0 + pad_x, y0 + (pill_h - tag) // 2,
               x0 + pad_x + tag, y0 + (pill_h - tag) // 2 + tag)
    d.rounded_rectangle(tag_box, radius=16, fill=ACCENT + (255,))
    tag_font = load_font(34, 700)
    tw = text_width(d, "示", tag_font)
    d.text((tag_box[0] + (tag - tw) / 2, tag_box[1] + 8), "示",
           font=tag_font, fill=WHITE)
    d.text((tx, y0 + pad_y - 4), ILLUSTRATION_BADGE_ZH, font=font_zh, fill=INK)
    d.text((tx, y0 + pad_y - 4 + font_zh.size + 10),
           ILLUSTRATION_BADGE_EN, font=font_en, fill=ACCENT_DEEP)


def draw_headline(canvas: Image.Image, font_zh, font_en) -> None:
    d = ImageDraw.Draw(canvas)
    right = W - 90
    zh_w = text_width(d, HEADLINE_ZH, font_zh)
    d.text((right - zh_w, 52), HEADLINE_ZH, font=font_zh, fill=INK)
    en_w = text_width(d, HEADLINE_EN, font_en)
    d.text((right - en_w, 152), HEADLINE_EN, font=font_en, fill=ACCENT_DEEP)


def draw_bottom_caption(canvas: Image.Image, font) -> None:
    d = ImageDraw.Draw(canvas)
    tw = text_width(d, BOTTOM_CAPTION, font)
    pad_x, h = 46, 78
    w = int(tw + pad_x * 2)
    x0 = (W - w) // 2
    y0 = H - 118
    d.rounded_rectangle((x0, y0, x0 + w, y0 + h), radius=h // 2,
                        fill=INK + (238,))
    d.text((x0 + pad_x, y0 + (h - font.size) // 2 - 4),
           BOTTOM_CAPTION, font=font, fill=WHITE)


def render_composite(font_path: Path | None) -> Image.Image:
    canvas = build_scene_background()

    # Paper quad on the 2560x1440 scene (TL, TR, BR, BL): a portrait sheet
    # with a mild bottom-wider perspective (closer edge).
    quad = [(820, 232), (1722, 202), (1824, 1258), (700, 1302)]

    # Soft warm shadow under the sheet.
    shadow_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow_layer)
    shadow_quad = [(x, y + 34) for x, y in quad]
    sd.polygon(shadow_quad, fill=SHADOW_WARM + (96,))
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(46))
    canvas.alpha_composite(shadow_layer)

    paper = build_paper_layer()
    warped = warp_paper_onto_scene(paper, quad)
    canvas.alpha_composite(warped)

    # Crisp marketing / provenance overlay (always on top, never warped).
    font_badge_zh = load_font(36, 700, font_path)
    font_badge_en = load_font(24, 600, font_path)
    font_head_zh = load_font(80, 700, font_path)
    font_head_en = load_font(34, 700, font_path)
    font_caption = load_font(36, 600, font_path)
    draw_badge(canvas, font_badge_zh, font_badge_en)
    draw_headline(canvas, font_head_zh, font_head_en)
    draw_bottom_caption(canvas, font_caption)
    return canvas.convert("RGB")


def main(argv: list[str] | None = None) -> int:
    font_path = ROOT / "tools/fonts/NotoSansSC-VF.ttf"
    image = render_composite(font_path if font_path.exists() else None)

    STORE.mkdir(parents=True, exist_ok=True)
    outputs = [
        STORE / "detail-mr-tracing.jpg",
        STORE / "detail-1.jpg",  # numbered narrative slot #1 (MR hook)
    ]
    ok = True
    for path in outputs:
        nbytes = save_jpg_limited(image, path, MAX_JPG_BYTES)
        with Image.open(path) as check:
            size_ok = check.size == (W, H)
        size_ok = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and size_ok
        print(f"[{'ok' if size_ok else 'FAIL'}] {path.relative_to(ROOT)} "
              f"{W}x{H} JPEG {nbytes // 1024} KiB (limit 5 MiB)")
    if not ok:
        print("ERROR: MR composite verification failed.", file=sys.stderr)
        return 1
    print("MR composite complete: labelled synthetic illustration (not a device capture).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
