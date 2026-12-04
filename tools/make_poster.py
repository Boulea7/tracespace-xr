#!/usr/bin/env python3
"""VibeLab Starter store-material pipeline.

Produces the PICO Vibe Lab / Space Program marketing images from a screenshot and
the bundled SIL-OFL Noto Sans SC font (no network, no Node):

  store/poster-2560x1440.jpg        required wide poster, exact 2560x1440 JPG <= 5 MiB
  store/detail-1.jpg                required detail image, exact 2560x1440 JPG <= 5 MiB
  store/square-poster-1024.jpg      Space Program square poster, 1024x1024 JPG <= 5 MiB

Pass a real headset/JVM screenshot with --screenshot (any size). Real frames
are contain-fitted into the glass frame (full UI visible, warm glass backing
in the margins); the built-in mock is cover-rendered at the exact frame size.
The wide poster defaults to the W1 library + W2 console dual-window hero
(``paste_glass_window`` / ``compose_dual_windows``) using
``store/screens/real-console-ink-zh.png``; pass ``--no-dual-window`` for the
single-frame path or ``--console-screenshot`` to pick another W2 frame.
Without --screenshot the script renders a clean TraceSpace two-window UI mock
(library grid + compact dock + adjustment console) so the committed materials
are spec-valid and on-brand; the store detail series is produced by
``tools/make_detail_series.py`` and the MR illustration by
``tools/make_mr_composite.py``.

Requirements: Pillow. Install into a virtualenv (recommended on Homebrew/uv
Python, which is PEP 668 externally managed):
``python3 -m venv .venv && .venv/bin/pip install pillow`` then run with
``.venv/bin/python tools/make_poster.py``; or ``python3 -m pip install --user pillow``
on a Python that allows user installs.

Examples:
  python3 tools/make_poster.py
  python3 tools/make_poster.py --screenshot store/source/tracespace-capture.png \
      --title "临摹台 TraceSpace" --title-en "TraceSpace"
"""

from __future__ import annotations

import argparse
import io
import math
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required by tools/make_poster.py.\n"
        "Recommended (works on Homebrew/uv/PEP 668 Python):\n"
        "  python3 -m venv .venv && .venv/bin/pip install pillow\n"
        "  .venv/bin/python tools/make_poster.py\n"
        "Or with uv:  uv venv && uv pip install pillow && uv run python tools/make_poster.py\n"
        "On a non-externally-managed Python you may also use:  python3 -m pip install --user pillow\n"
    )
    raise SystemExit(2)

# ``python3 -I script.py`` (isolated mode implies -P on Python 3.11+) does not
# prepend the script's own directory to sys.path; ensure the sibling
# cjk_wrap module is importable both when this file is run as a script and when
# it is imported by the unittest suite (which already inserts tools/).
_TOOLS_DIR = Path(__file__).resolve().parent
if str(_TOOLS_DIR) not in sys.path:
    sys.path.insert(0, str(_TOOLS_DIR))

# The Pillow-free CJK wrapping core (tokenizer, greedy ``wrap_text`` and the
# 避头尾 kinsoku rules) lives in ``cjk_wrap.py`` (ported from the VibeLab
# starter template, with ``tools/test_cjk_wrap.py`` covering it under
# ``python3 -I``). The names are re-exported here so callers/tests using
# ``make_poster.wrap_text`` and friends keep working.
from cjk_wrap import (  # noqa: E402
    CJK_UNBREAKABLE_WORDS,
    KINSUKU_LINE_END_FORBIDDEN,
    KINSUKU_LINE_START_FORBIDDEN,
    _CJK_PUNCT_CHARS,
    _CJK_PUNCT_RANGES,
    _WrapToken,
    _render_tokens,
    apply_kinsoku,
    is_cjk_punct_char,
    is_han_char,
    tokenize_cjk,
    wrap_text,
)

W, H = 2560, 1440
SQUARE = 1024
MAX_JPG_BYTES = 5 * 1024 * 1024

# TraceSpace 品牌色（与 app tokens/TraceTokens.kt 冻结值一致）：
# 宣纸暖白 Paper #F7F4EC、墨绿 Jade #1B6458、深 Jade #145047、暖墨文字。
INK = (32, 54, 50)            # #203632 Ink1
INK_SECONDARY = (69, 94, 88)  # #455E58 Ink2
INK_MUTED = (92, 107, 102)    # #5C6B66 Ink3
ACCENT = (27, 100, 88)        # #1B6458 Jade
ACCENT_DEEP = (20, 80, 71)    # #145047 JadeStrong
PAPER = (247, 244, 236)       # #F7F4EC
WHITE = (255, 255, 255)
BG_TOP = (255, 255, 255)
BG_BOTTOM = (236, 232, 222)   # 暖宣纸渐变下端
GLASS = (255, 253, 248)

# 海报固定品牌文案（可用 CLI 参数覆盖标题 / 副标题 / 图注）。
BADGE_TEXT = "PICO SPACE PROGRAM · TRACESPACE"
# 页脚与 app 内 WORDMARK / 第 4 项品牌口径统一为「临摹台」（闭合 onboarding #8
# 同海报中文名三套口径）；INK_SECONDARY #455E58 在暖白渐变上对比 ≥ 6:1
# （glass P3-18），不再用 INK_MUTED #5C6B66。
FOOTER_TEXT = "github.com/Boulea7/tracespace-xr  ·  离线 MR 临摹台 · Offline MR tracing"
# 面向买家 / 评审的卖点 chip：不使用「60dp 热区」这类 Android 布局术语
# （无障碍触控指标写进商店描述与 README，不进营销图）。
FEATURE_CHIPS = ["三点标定 3-point", "16 原创线稿", "中英双语 ZH/EN", "离线可用 · 无账号"]
WIDE_CAPTION = "图库 + 调整控制台双窗"
DETAIL_CAPTION_ZH = "选图 → 校准格 → 三点标定 → 描图"
DETAIL_CAPTION_EN = "Pick · Calibrate · Trace in MR"


# --------------------------------------------------------------------------- #
# Fonts and text
# --------------------------------------------------------------------------- #

def load_font(size: int, weight: int = 700, font_path: Path | None = None) -> ImageFont.FreeTypeFont:
    candidates = []
    if font_path is not None:
        candidates.append(font_path)
    root = Path(__file__).resolve().parent.parent
    candidates.append(root / "tools/fonts/NotoSansSC-VF.ttf")
    candidates.extend(
        [
            Path("/System/Library/Fonts/PingFang.ttc"),
            Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
            Path("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"),
            Path("/usr/share/fonts/truetype/noto/NotoSansSC-Regular.ttf"),
        ]
    )
    for path in candidates:
        try:
            font = ImageFont.truetype(str(path), size)
            try:
                font.set_variation_by_axes([weight])
            except Exception:
                try:
                    font.set_variation_by_name("Bold" if weight >= 600 else "Regular")
                except Exception:
                    pass
            return font
        except Exception:
            continue
    return ImageFont.load_default()


def text_width(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont) -> float:
    box = draw.textbbox((0, 0), text, font=font)
    return box[2] - box[0]


# CJK-aware wrapping core (tokenizer, greedy ``wrap_text`` and the
# 避头尾 kinsoku rules) lives in ``cjk_wrap.py`` and is re-exported at the
# top of this module; ``wrap_cjk`` below is the Pillow adapter used by the
# poster and detail-series renderers.


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont, max_width: int) -> list[str]:
    """Wrap ``text`` to ``max_width`` pixels using the loaded Pillow font.

    Delegates to :func:`cjk_wrap.wrap_text`: ASCII/Latin runs stay atomic,
    common Chinese words stay unbroken, greedy breaks prefer punctuation /
    spaces, and the kinsoku pass guarantees closing punctuation never starts a
    line and opening brackets never end one.
    """
    return wrap_text(text, int(max_width), lambda line: text_width(draw, line, font))


def draw_text_block(
    draw: ImageDraw.ImageDraw,
    text: str,
    xy: tuple[int, int],
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int],
    max_width: int | None = None,
    line_gap: int = 12,
) -> int:
    x, y = xy
    if max_width is None:
        draw.text((x, y), text, font=font, fill=fill)
        return y + font.size
    lines = wrap_cjk(draw, text, font, max_width)
    for line in lines:
        draw.text((x, y), line, font=font, fill=fill)
        y += font.size + line_gap
    return y - line_gap


def rounded_pill(
    draw: ImageDraw.ImageDraw,
    xy: tuple[int, int, int, int],
    fill: tuple[int, int, int, int] | None,
    outline: tuple[int, int, int, int] | None = None,
    width: int = 2,
    radius: int | None = None,
) -> None:
    x0, y0, x1, y1 = xy
    r = radius if radius is not None else (y1 - y0) // 2
    draw.rounded_rectangle(xy, radius=r, fill=fill, outline=outline, width=width)


# --------------------------------------------------------------------------- #
# Backgrounds and frames
# --------------------------------------------------------------------------- #

def gradient_bg(size: tuple[int, int], top=BG_TOP, bottom=BG_BOTTOM) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def add_glows(canvas: Image.Image) -> None:
    w, h = canvas.size
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((-w * 0.18, -h * 0.28, w * 0.5, h * 0.55), fill=ACCENT + (34,))
    d.ellipse((w * 0.62, h * 0.55, w * 1.2, h * 1.25), fill=(27, 100, 88, 34))
    d.ellipse((w * 0.35, -h * 0.2, w * 0.9, h * 0.35), fill=(214, 228, 222, 60))
    layer = layer.filter(ImageFilter.GaussianBlur(120))
    canvas.alpha_composite(layer)


def decorative_rings(canvas: Image.Image, box: tuple[int, int, int, int]) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for r, alpha, width in ((760, 26, 6), (620, 34, 4), (480, 22, 3)):
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=ACCENT + (alpha,), width=width)
    canvas.alpha_composite(layer)


def cover_fit(image: Image.Image, box_w: int, box_h: int) -> Image.Image:
    """Scale image to cover box, center-crop to exact box size."""
    src_w, src_h = image.size
    scale = max(box_w / src_w, box_h / src_h)
    new_w, new_h = max(1, round(src_w * scale)), max(1, round(src_h * scale))
    resized = image.resize((new_w, new_h), Image.Resampling.LANCZOS)
    left = (new_w - box_w) // 2
    top = (new_h - box_h) // 2
    return resized.crop((left, top, left + box_w, top + box_h))


def contain_fit(image: Image.Image, box_w: int, box_h: int) -> tuple[Image.Image, int, int]:
    """Scale image to fit *inside* the box preserving aspect ratio (no crop).

    Used for real Compose frames whose full UI (top bar + bottom dock / status
    pill) must stay visible; the caller draws a glass backing plate around the
    centered result. Returns the resized image and its ``(width, height)``.
    """
    src_w, src_h = image.size
    scale = min(box_w / src_w, box_h / src_h)
    new_w = max(1, round(src_w * scale))
    new_h = max(1, round(src_h * scale))
    return image.resize((new_w, new_h), Image.Resampling.LANCZOS), new_w, new_h


def rounded_frame(
    canvas: Image.Image,
    content: Image.Image,
    box: tuple[int, int, int, int],
    radius: int,
    shadow: bool = True,
    border: bool = True,
    fit: str = "cover",
    backing: tuple[int, int, int, int] | None = (255, 253, 248, 255),
) -> None:
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow_layer)
        # 暖墨投影（与 TraceTokens Ink1 同源），不用冷蓝 / 深灰实色。
        sd.rounded_rectangle((x0, y0 + 26, x1, y1 + 26), radius=radius, fill=(32, 54, 50, 90))
        shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(34))
        canvas.alpha_composite(shadow_layer)
    if fit == "contain":
        # 玻璃背板：真实帧完整居中，两侧 / 上下留边由暖玻璃板承接。
        if backing is not None:
            bd0 = ImageDraw.Draw(canvas)
            bd0.rounded_rectangle(box, radius=radius, fill=backing)
        fitted, fw, fh = contain_fit(content.convert("RGBA"), w, h)
        fx0 = x0 + (w - fw) // 2
        fy0 = y0 + (h - fh) // 2
        mask = Image.new("L", (fw, fh), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, fw, fh), radius=min(radius, fw // 2, fh // 2), fill=255)
        canvas.paste(fitted, (fx0, fy0), mask)
    else:
        mask = Image.new("L", (w, h), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=radius, fill=255)
        fitted = cover_fit(content.convert("RGBA"), w, h)
        canvas.paste(fitted, (x0, y0), mask)
    if border:
        bd = ImageDraw.Draw(canvas)
        bd.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 230), width=4)
        bd.rounded_rectangle(
            (x0 + 3, y0 + 3, x1 - 3, y1 - 3), radius=radius - 3, outline=ACCENT + (60,), width=2
        )


# --------------------------------------------------------------------------- #
# Dual-window hero composition (glass 升级点 2 / P2-5)
# --------------------------------------------------------------------------- #

# 宽海报双窗主视觉的固定取景盒（2560×1440 画布）：
# W1 图库主窗在左后（1000×732 盒，与 2240×1640 真实库帧同比例），
# W2 调整控制台在右前（606×720 盒，1240×1440 帧 contain 后约 606×704），
# W2 左缘 1930 与 W1 右缘 2150 重叠约 220 px，呈右前悬浮分层；
# 两窗均不越 2560×1440，且左缘 ≥1150，不压 x<1100 的左侧文案列。
DUAL_W1_BOX: tuple[int, int, int, int] = (1150, 330, 2150, 1062)
DUAL_W1_RADIUS = 44
DUAL_W2_BOX: tuple[int, int, int, int] = (1930, 290, 2536, 1010)
DUAL_W2_RADIUS = 36


def paste_glass_window(
    canvas: Image.Image,
    shot: Image.Image,
    rect: tuple[int, int, int, int],
    radius: int = 40,
) -> tuple[int, int, int, int]:
    """Contain-fit ``shot`` inside ``rect`` centered and paste it as one glass
    window onto ``canvas``.

    Recipe identical to ``make_detail_series.frame_screenshot``: warm-ink
    shadow layer (rounded rect offset +24 y, ``(32,54,50,92)`` blurred 32 px),
    rounded-alpha mask paste, then a 5 px white ``(255,255,255,235)`` outer
    rim and a 2 px ``ACCENT+(64)`` inner rim. Returns the fitted rect
    ``(fx0, fy0, fx1, fy1)`` actually occupied by the frame.
    """
    x0, y0, x1, y1 = rect
    box_w, box_h = x1 - x0, y1 - y0
    fitted, fw, fh = contain_fit(shot.convert("RGBA"), box_w, box_h)
    fx0 = x0 + (box_w - fw) // 2
    fy0 = y0 + (box_h - fh) // 2
    fitted_rect = (fx0, fy0, fx0 + fw, fy0 + fh)
    mask_radius = min(radius, fw // 2, fh // 2)

    # 暖墨阴影层（与 make_detail_series.frame_screenshot:170-175 同款）。
    shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow_layer)
    sd.rounded_rectangle(
        (fx0, fy0 + 24, fx0 + fw, fy0 + fh + 24),
        radius=radius,
        fill=(32, 54, 50, 92),
    )
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(32))
    canvas.alpha_composite(shadow_layer)

    mask = Image.new("L", (fw, fh), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, fw, fh), radius=mask_radius, fill=255
    )
    canvas.paste(fitted, (fx0, fy0), mask)

    # 5 px 白色外描边 + 2 px Jade 64-alpha 内描边（:182-184 同款）。
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle(fitted_rect, radius=radius, outline=(255, 255, 255, 235), width=5)
    d.rounded_rectangle(
        (fx0 + 4, fy0 + 4, fx0 + fw - 4, fy0 + fh - 4),
        radius=max(0, radius - 4),
        outline=ACCENT + (64,),
        width=2,
    )
    return fitted_rect


def compose_dual_windows(
    canvas: Image.Image,
    w1: Image.Image,
    w2: Image.Image,
    w1_box: tuple[int, int, int, int] = DUAL_W1_BOX,
    w2_box: tuple[int, int, int, int] = DUAL_W2_BOX,
) -> tuple[tuple[int, int, int, int], tuple[int, int, int, int]]:
    """Compose the W1 library + W2 console dual-window hero on ``canvas``.

    W1 is pasted first (left/back); W2 is pasted afterwards so its shadow and
    rim composite over W1's right edge, giving the right-front floating layer
    with ~200 px overlap. The W1 library frame goes through
    :func:`soften_library_grid_peek` — the same pure-Pillow band fade used by
    detail-2/3 — so the half-visible second grid row does not read as a strip
    of sage bricks at poster scale. Returns ``(w1_fitted_rect, w2_fitted_rect)``.
    """
    w1_softened = soften_library_grid_peek(w1)
    r1 = paste_glass_window(canvas, w1_softened, w1_box, DUAL_W1_RADIUS)
    r2 = paste_glass_window(canvas, w2, w2_box, DUAL_W2_RADIUS)
    return r1, r2


# --------------------------------------------------------------------------- #
# Library grid peek softening (review P2-3)
# --------------------------------------------------------------------------- #

# The JVM library frame's adaptive grid shows the blank JadeMist thumbnail
# tops of the second row as a strip of "sage bricks" around source y
# 0.685-0.735 of the 2240x1640 PNG (measured ~y1131-1182). The test frame
# itself must stay truthful (we do not fake the grid), so marketing
# composites fade that band vertically toward the warm window-surface colour
# instead of cropping the frame. Pixels outside the band are untouched.
LIBRARY_GRID_PEEK_BAND = (0.685, 0.735)
LIBRARY_GRID_PEEK_FADE_COLOR = (244, 241, 232)  # warm window face #F4F1E8
LIBRARY_GRID_PEEK_MAX_ALPHA = 235


def soften_library_grid_peek(
    img: Image.Image,
    band: tuple[float, float] = LIBRARY_GRID_PEEK_BAND,
    fade_color: tuple[int, int, int] = LIBRARY_GRID_PEEK_FADE_COLOR,
    max_alpha: int = LIBRARY_GRID_PEEK_MAX_ALPHA,
) -> Image.Image:
    """Fade the library grid's second-row blank tile-top band toward the warm
    window colour with a vertical alpha ramp.

    Returns a new image; every pixel outside ``band`` (fractions of the source
    height) is copied unchanged. Inside the band the blend alpha follows a
    smooth sine profile (0 at both edges, ``max_alpha`` at the centre) so no
    hard seam appears. Pure Pillow, deterministic, no network. Used by
    ``make_detail_series.build_detail`` for the real-library slots
    (detail-2/3) and by the item-9 dual-window poster W1 composition.
    """
    src = img.convert("RGBA")
    width, height = src.size
    y0 = int(round(height * band[0]))
    y1 = int(round(height * band[1]))
    if y1 <= y0 or max_alpha <= 0:
        return src

    band_h = y1 - y0
    # 1px-wide vertical alpha profile, then stretch across the band width.
    profile = Image.new("L", (1, band_h), 0)
    pp = profile.load()
    for yy in range(band_h):
        t = (yy + 0.5) / band_h
        pp[0, yy] = int(round(max_alpha * math.sin(math.pi * t)))
    mask = profile.resize((width, band_h), Image.Resampling.BILINEAR)

    overlay = Image.new("RGBA", (width, band_h), fade_color + (255,))
    overlay.putalpha(mask)

    result = src.copy()
    band_region = result.crop((0, y0, width, y1))
    result.paste(Image.alpha_composite(band_region, overlay), (0, y0))
    return result


# --------------------------------------------------------------------------- #
# Built-in TraceSpace two-window UI mock (used when no --screenshot is given)
# --------------------------------------------------------------------------- #

def render_mock_screenshot(w: int, h: int, font_path: Path | None = None) -> Image.Image:
    """Clean TraceSpace two-window mock: W1 library grid + compact dock and W2
    adjustment console. Drawn with PIL primitives only (no emoji, no network)."""
    img = gradient_bg((w, h), (252, 251, 247), (232, 228, 218)).convert("RGBA")
    d = ImageDraw.Draw(img)
    s = h / 900.0  # proportional scale against the reference 900 px height

    def f(size: int, weight: int = 700) -> ImageFont.FreeTypeFont:
        return load_font(max(12, int(size * s)), weight, font_path)

    p = int(42 * s)
    jade_mist = (220, 234, 228, 255)
    card_outline = (214, 224, 218, 255)

    def card(box: tuple[int, int, int, int], radius: int, fill=(255, 253, 248, 252),
             outline=card_outline, width: int = 2) -> None:
        sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle(
            (box[0], box[1] + int(18 * s), box[2], box[3] + int(18 * s)),
            radius=radius, fill=(32, 54, 50, 70),
        )
        sh = sh.filter(ImageFilter.GaussianBlur(int(22 * s)))
        img.alpha_composite(sh)
        d.rounded_rectangle(box, radius=radius, fill=fill,
                            outline=outline, width=max(1, int(width * s)))

    def ginkgo(cx: float, cy: float, r: float, color: tuple[int, int, int], width: int) -> None:
        """Simple ginkgo fan glyph centered at (cx, cy) with radius r."""
        pts = [(cx, cy + r * 0.18)]
        for i in range(61):
            deg = 20.0 + 140.0 * i / 60
            a = math.radians(deg)
            notch = r * 0.26 * math.exp(-((deg - 90.0) / 9.0) ** 2)
            rr = r - notch + r * 0.03 * math.sin(math.radians(12 * deg))
            pts.append((cx + rr * math.cos(a), cy + r * 0.18 - rr * math.sin(a)))
        d.line(pts + [pts[0]], fill=color, width=width, joint="curve")
        d.line([(cx, cy + r * 0.18), (cx, cy + r * 1.02)], fill=color, width=width)
        for deg in (38, 58, 76, 104, 122, 142):
            a = math.radians(deg)
            rr = r * 0.8
            d.line([(cx, cy + r * 0.18),
                    (cx + rr * math.cos(a), cy + r * 0.18 - rr * math.sin(a))],
                   fill=color, width=max(1, width // 2))

    def corner_mark(cx: float, cy: float, r: float, color: tuple[int, int, int], width: int) -> None:
        """Three L calibration corners motif."""
        for ox, oy in ((-r, -r), (r, -r), (-r, r)):
            x, y = cx + ox, cy + oy
            arm = r * 0.55
            d.line([(x, y + arm), (x, y), (x + arm, y)], fill=color, width=width)

    # ---- Main W1 window (left, ~64% width) ----
    main_box = (p, p, int(w * 0.635), h - p)
    mx0, my0, mx1, my1 = main_box
    card(main_box, int(34 * s))

    # Brand header: Jade tile with ginkgo + wordmark.
    tile = (mx0 + int(40 * s), my0 + int(34 * s), mx0 + int(104 * s), my0 + int(98 * s))
    d.rounded_rectangle(tile, radius=int(16 * s), fill=jade_mist)
    ginkgo((tile[0] + tile[2]) / 2, (tile[1] + tile[3]) / 2 - int(4 * s),
           int(20 * s), ACCENT, max(2, int(3 * s)))
    d.text((mx0 + int(122 * s), my0 + int(30 * s)), "TraceSpace", font=f(34, 700), fill=ACCENT)
    d.text((mx0 + int(122 * s), my0 + int(72 * s)), "TraceSpace 临摹台", font=f(22, 500), fill=INK_MUTED)

    # Import buttons (top right of W1).
    btn_font = f(22, 700)
    for i, (label, fill, ink) in enumerate((("GazeDrop", (220, 234, 228, 255), INK),
                                            ("选择图片", ACCENT, WHITE))):
        bw = int(text_width(d, label, btn_font)) + int(44 * s)
        bh = int(52 * s)
        bx1 = mx1 - int(40 * s) - i * (bw + int(16 * s))
        bx0 = bx1 - bw
        by0 = my0 + int(38 * s)
        d.rounded_rectangle((bx0, by0, bx1, by0 + bh), radius=int(16 * s), fill=fill)
        d.text((bx0 + int(22 * s), by0 + int(12 * s)), label, font=btn_font, fill=ink)

    inner_x = mx0 + int(40 * s)
    inner_w = mx1 - mx0 - int(80 * s)
    cy = my0 + int(128 * s)

    # Filter segmented row.
    chips = ["全部", "内置线稿", "我的导入"]
    cx = inner_x
    for i, label in enumerate(chips):
        cw = int(text_width(d, label, f(24, 600))) + int(52 * s)
        ch = int(56 * s)
        fill = ACCENT if i == 0 else (255, 255, 255, 255)
        ink = WHITE if i == 0 else INK_SECONDARY
        d.rounded_rectangle((cx, cy, cx + cw, cy + ch), radius=int(16 * s),
                            fill=fill, outline=card_outline, width=max(1, int(2 * s)))
        d.text((cx + int(26 * s), cy + int(13 * s)), label, font=f(24, 600), fill=ink)
        cx += cw + int(16 * s)
    cy += int(84 * s)

    # Library grid: 4 columns x 2 rows of compact reference cards.
    grid_top = cy
    grid_bottom = my1 - int(196 * s)  # leave room for the dock
    cols, rows = 4, 2
    gap = int(16 * s)
    card_w = (inner_w - gap * (cols - 1)) / cols
    card_h = (grid_bottom - grid_top - gap * (rows - 1)) / rows
    motifs = (ginkgo, corner_mark)
    for row in range(rows):
        for col in range(cols):
            x0 = inner_x + col * (card_w + gap)
            y0 = grid_top + row * (card_h + gap)
            x1 = x0 + card_w
            y1 = y0 + card_h
            selected = (row == 0 and col == 0)
            d.rounded_rectangle((x0, y0, x1, y1), radius=int(20 * s),
                                fill=(255, 255, 255, 252),
                                outline=ACCENT if selected else card_outline,
                                width=max(2, int(3 * s) if selected else int(2 * s)))
            thumb_h = card_h * 0.62
            d.rounded_rectangle((x0 + int(12 * s), y0 + int(12 * s),
                                 x1 - int(12 * s), y0 + int(12 * s) + thumb_h),
                                radius=int(14 * s), fill=jade_mist)
            mcolor = ACCENT if selected else INK_SECONDARY
            if (row + col) % 2 == 0:
                ginkgo((x0 + x1) / 2, y0 + int(12 * s) + thumb_h * 0.52,
                       thumb_h * 0.30, mcolor, max(2, int(4 * s)))
            else:
                corner_mark((x0 + x1) / 2, y0 + int(12 * s) + thumb_h * 0.5,
                            thumb_h * 0.26, mcolor, max(2, int(4 * s)))
            d.rounded_rectangle((x0 + int(16 * s), y1 - int(40 * s),
                                 x0 + card_w * 0.55, y1 - int(22 * s)),
                                radius=int(8 * s), fill=(226, 232, 228, 255))

    # Compact selected-reference dock.
    dock_h = int(150 * s)
    dock_box = (inner_x, my1 - int(40 * s) - dock_h, mx1 - int(40 * s), my1 - int(40 * s))
    d.rounded_rectangle(dock_box, radius=int(28 * s), fill=(251, 248, 241, 255),
                        outline=card_outline, width=max(1, int(2 * s)))
    pv = int(96 * s)
    pv_box = (dock_box[0] + int(24 * s), dock_box[1] + (dock_h - pv) // 2,
              dock_box[0] + int(24 * s) + pv, dock_box[1] + (dock_h + pv) // 2)
    d.rounded_rectangle(pv_box, radius=int(18 * s), fill=jade_mist)
    ginkgo((pv_box[0] + pv_box[2]) / 2, (pv_box[1] + pv_box[3]) / 2 - int(6 * s),
           int(30 * s), ACCENT, max(2, int(4 * s)))
    tx = pv_box[2] + int(24 * s)
    d.text((tx, dock_box[1] + int(26 * s)), "当前参考 · 银杏纹样", font=f(24, 600), fill=INK_MUTED)
    d.rounded_rectangle((tx, dock_box[1] + int(62 * s), tx + int(360 * s), dock_box[1] + int(86 * s)),
                        radius=int(10 * s), fill=(226, 232, 228, 255))
    d.rounded_rectangle((tx, dock_box[1] + int(98 * s), tx + int(260 * s), dock_box[1] + int(120 * s)),
                        radius=int(10 * s), fill=(232, 236, 232, 255))
    cta_font = f(28, 700)
    cta_text = "开始标定"
    cta_w = int(text_width(d, cta_text, cta_font)) + int(64 * s)
    cta_h = int(72 * s)
    cta_box = (dock_box[2] - int(28 * s) - cta_w,
               dock_box[1] + (dock_h - cta_h) // 2,
               dock_box[2] - int(28 * s), dock_box[1] + (dock_h + cta_h) // 2)
    d.rounded_rectangle(cta_box, radius=int(18 * s), fill=ACCENT)
    d.text((cta_box[0] + int(32 * s), cta_box[1] + int(16 * s)),
           cta_text, font=cta_font, fill=WHITE)

    # ---- Second window (right, ~33% width) : adjustment console ----
    comp_box = (int(w * 0.672), p + int(56 * s), w - p, h - p - int(56 * s))
    cx0, cy0, cx1, cy1 = comp_box
    card(comp_box, int(30 * s), outline=ACCENT + (120,), width=3)
    c_inner = cx0 + int(36 * s)
    c_w = cx1 - cx0 - int(72 * s)
    d.text((c_inner, cy0 + int(40 * s)), "调整控制台", font=f(40, 700), fill=INK)
    d.text((c_inner, cy0 + int(100 * s)), "Adjustment console · live sync",
           font=f(22, 600), fill=INK_MUTED)

    # Status pill.
    pill_y = cy0 + int(150 * s)
    d.rounded_rectangle((c_inner, pill_y, c_inner + int(250 * s), pill_y + int(52 * s)),
                        radius=int(26 * s), fill=(227, 240, 232, 255))
    d.ellipse((c_inner + int(20 * s), pill_y + int(18 * s), c_inner + int(36 * s), pill_y + int(34 * s)),
              fill=ACCENT)
    d.text((c_inner + int(50 * s), pill_y + int(11 * s)), "三点标定中", font=f(22, 600), fill=ACCENT_DEEP)

    # Slider rows (tight vertical rhythm so the console fits its frame).
    row_y = pill_y + int(78 * s)
    for label, value_frac in (("不透明度", 0.62), ("大小", 0.55), ("旋转", 0.5)):
        d.text((c_inner, row_y), label, font=f(23, 600), fill=INK_SECONDARY)
        track_y = row_y + int(38 * s)
        track_h = int(13 * s)
        d.rounded_rectangle((c_inner, track_y, c_inner + c_w, track_y + track_h),
                            radius=track_h // 2, fill=(196, 212, 206, 255))
        fill_w = int(c_w * value_frac)
        d.rounded_rectangle((c_inner, track_y, c_inner + fill_w, track_y + track_h),
                            radius=track_h // 2, fill=ACCENT)
        thumb_r = int(18 * s)
        tx = c_inner + fill_w
        d.ellipse((tx - thumb_r, track_y + track_h // 2 - thumb_r,
                   tx + thumb_r, track_y + track_h // 2 + thumb_r), fill=WHITE,
                  outline=ACCENT, width=max(2, int(3 * s)))
        row_y += int(94 * s)

    # Ink swatches.
    sw_y = row_y + int(2 * s)
    d.text((c_inner, sw_y), "线稿颜色", font=f(23, 600), fill=INK_SECONDARY)
    sw_colors = [(31, 42, 40), (31, 58, 138), (179, 52, 42), (27, 100, 88), (245, 242, 233)]
    sw = int(46 * s)
    for i, color in enumerate(sw_colors):
        sx = c_inner + i * (sw + int(18 * s))
        sy = sw_y + int(42 * s)
        d.ellipse((sx, sy, sx + sw, sy + sw), fill=color,
                  outline=ACCENT if i == 3 else (200, 210, 205), width=max(2, int(3 * s)))

    # Action buttons.
    btn_y = cy1 - int(84 * s)
    for i, (label, fill, ink) in enumerate((("锁定", (255, 255, 255, 255), INK),
                                            ("进入 MR 舞台", ACCENT, WHITE))):
        bf = f(24, 700)
        bw = int(text_width(d, label, bf)) + int(52 * s)
        bh = int(60 * s)
        bx0 = c_inner + i * (bw + int(16 * s))
        d.rounded_rectangle((bx0, btn_y, bx0 + bw, btn_y + bh), radius=int(16 * s), fill=fill,
                            outline=card_outline, width=max(1, int(2 * s)))
        d.text((bx0 + int(26 * s), btn_y + int(13 * s)), label, font=bf, fill=ink)
    return img


def make_wide_poster(screenshot: Image.Image | None, font_path: Path | None,
                     title_zh: str, title_en: str, subtitle: str,
                     console_screenshot: Image.Image | None = None) -> Image.Image:
    canvas = gradient_bg((W, H)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    font_badge = load_font(34, 600, font_path)
    font_title = load_font(168, 700, font_path)
    font_title_en = load_font(104, 700, font_path)
    font_sub = load_font(42, 400, font_path)
    font_chip = load_font(32, 600, font_path)
    font_footer = load_font(30, 400, font_path)

    left_x = 150
    # Badge pill.
    badge_text = BADGE_TEXT
    bw = text_width(d, badge_text, font_badge) + 64
    rounded_pill(d, (left_x, 132, left_x + int(bw), 206), fill=ACCENT, radius=37)
    d.text((left_x + 32, 146), badge_text, font=font_badge, fill=WHITE)

    # Titles.
    d.text((left_x - 6, 250), title_zh, font=font_title, fill=INK)
    d.text((left_x, 470), title_en, font=font_title_en, fill=ACCENT)

    # Subtitle (kept short so it stays above the feature chips).
    draw_text_block(d, subtitle, (left_x, 648), font_sub, INK_SECONDARY,
                    max_width=1020, line_gap=14)

    # Feature chips.
    chips = FEATURE_CHIPS
    cx = left_x
    cy = 900
    for chip in chips:
        cw = int(text_width(d, chip, font_chip)) + 56
        ch = 72
        if cx + cw > 1180:
            cx = left_x
            cy += 92
        rounded_pill(d, (cx, cy, cx + cw, cy + ch), fill=(255, 255, 255, 235),
                     outline=(210, 222, 216, 255), width=2, radius=36)
        d.text((cx + 28, cy + 16), chip, font=font_chip, fill=INK)
        cx += cw + 24

    d.text((left_x, 1300), FOOTER_TEXT, font=font_footer, fill=INK_SECONDARY)

    # Right-side visual. With a real console frame the poster carries the
    # W1 library + W2 console dual-window hero (glass 升级点 2, closes the
    #「图库 + 调整控制台双窗」capsule without picture evidence, P2-5);
    # otherwise the original single contain-fitted glass frame path.
    decorative_rings(canvas, (1180, 240, 2470, 1140))
    if console_screenshot is not None:
        # No --screenshot in a dual run: render the built-in mock at the real
        # W1 frame aspect so the composition stays valid (the documented
        # regeneration always passes --screenshot real-library-zh.png).
        w1 = screenshot if screenshot is not None else render_mock_screenshot(
            2240, 1640, font_path
        )
        compose_dual_windows(canvas, w1, console_screenshot)
    else:
        # Real frames use contain framing so the full UI (brand tile, top bar,
        # bottom dock / status pill) is never cropped; the built-in mock is
        # drawn cover at the exact frame size.
        frame_box = (1230, 300, 2420, 1080)
        shot = screenshot if screenshot is not None else render_mock_screenshot(
            frame_box[2] - frame_box[0], frame_box[3] - frame_box[1], font_path
        )
        rounded_frame(
            canvas, shot, frame_box, radius=44,
            fit="contain" if screenshot is not None else "cover",
        )

    # Small floating caption under the frame.
    cap_font = load_font(34, 600, font_path)
    cap_text = WIDE_CAPTION
    cap_w = int(text_width(d, cap_text, cap_font)) + 64
    rounded_pill(d, (1230, 1110, 1230 + cap_w, 1180), fill=INK + (235,), radius=35)
    d.text((1262, 1126), cap_text, font=cap_font, fill=WHITE)

    return canvas.convert("RGB")


def make_detail(screenshot: Image.Image | None, font_path: Path | None,
                caption_zh: str, caption_en: str) -> Image.Image:
    canvas = gradient_bg((W, H), (255, 255, 255), (226, 232, 226)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)
    font_cap = load_font(92, 700, font_path)
    font_cap_en = load_font(46, 700, font_path)
    d.text((110, 70), caption_zh, font=font_cap, fill=INK)
    d.text((114, 196), caption_en, font=font_cap_en, fill=ACCENT)

    frame_box = (80, 290, 2480, 1360)
    shot = screenshot if screenshot is not None else render_mock_screenshot(
        frame_box[2] - frame_box[0], frame_box[3] - frame_box[1], font_path
    )
    rounded_frame(
        canvas, shot, frame_box, radius=40,
        fit="contain" if screenshot is not None else "cover",
    )
    return canvas.convert("RGB")


def make_square_poster(icon: Image.Image | None, font_path: Path | None,
                       title_zh: str, title_en: str) -> Image.Image:
    canvas = gradient_bg((SQUARE, SQUARE), (255, 255, 255), (228, 232, 224)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)
    if icon is not None:
        icon = cover_fit(icon.convert("RGBA"), 460, 460)
        mask = Image.new("L", (460, 460), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 460, 460), radius=104, fill=255)
        # Soft shadow under icon.
        sh = Image.new("RGBA", (SQUARE, SQUARE), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((282, 250, 742, 710), radius=104, fill=(32, 54, 50, 80))
        sh = sh.filter(ImageFilter.GaussianBlur(30))
        canvas.alpha_composite(sh)
        canvas.paste(icon, (282, 220), mask)
    font_title = load_font(118, 700, font_path)
    font_en = load_font(64, 700, font_path)
    zh_w = text_width(d, title_zh, font_title)
    d.text(((SQUARE - zh_w) / 2, 760), title_zh, font=font_title, fill=INK)
    en_w = text_width(d, title_en, font_en)
    d.text(((SQUARE - en_w) / 2, 900), title_en, font=font_en, fill=ACCENT)
    return canvas.convert("RGB")


def save_jpg_limited(image: Image.Image, path: Path, max_bytes: int) -> int:
    quality = 90
    while quality >= 55:
        buf = io.BytesIO()
        image.save(buf, format="JPEG", quality=quality, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or quality == 55:
            path.write_bytes(data)
            return len(data)
        quality -= 5
    raise RuntimeError("could not compress JPEG under limit")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate Vibe Lab poster/detail/square JPGs.")
    default_root = Path(__file__).resolve().parent.parent
    parser.add_argument("--root", type=Path, default=default_root)
    parser.add_argument("--out-dir", type=Path, default=None, help="Output directory (default: <root>/store)")
    parser.add_argument("--screenshot", type=Path, default=None, help="Real screenshot PNG/JPG (any size)")
    parser.add_argument(
        "--console-screenshot",
        type=Path,
        default=None,
        help=(
            "Real W2 console PNG for the W1+W2 dual-window wide poster "
            "(default: <root>/store/screens/real-console-ink-zh.png when it exists)"
        ),
    )
    parser.add_argument(
        "--no-dual-window",
        action="store_true",
        help="Disable the dual-window hero and use the single --screenshot frame path",
    )
    parser.add_argument("--font", type=Path, default=None, help="TTF/OTF font (default: bundled Noto Sans SC)")
    parser.add_argument("--title", default="临摹台", help="Chinese title")
    parser.add_argument("--title-en", default="TraceSpace", help="English title")
    parser.add_argument(
        "--subtitle",
        default="离线 MR 空间临摹 / 墙绘起型投影台：选图、三点标定，"
        "把线稿按真实尺寸对齐到纸面或墙面，照着描。",
    )
    parser.add_argument("--caption", default=DETAIL_CAPTION_ZH)
    parser.add_argument("--caption-en", default=DETAIL_CAPTION_EN)
    args = parser.parse_args(argv)

    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    font_path = args.font.resolve() if args.font else None

    screenshot = None
    if args.screenshot is not None:
        shot_path = args.screenshot.resolve()
        if not shot_path.exists():
            print(f"ERROR: screenshot not found: {shot_path}", file=sys.stderr)
            return 2
        screenshot = Image.open(shot_path)
        print(f"[..] using screenshot {shot_path} ({screenshot.size})")
    else:
        print("[..] no --screenshot given; rendering built-in TraceSpace UI mock")

    # Dual-window hero: the committed real console ink frame is the default W2
    # whenever it exists; --console-screenshot overrides it; --no-dual-window
    # falls back to the original single-frame poster.
    console_screenshot = None
    if not args.no_dual_window:
        if args.console_screenshot is not None:
            console_path = args.console_screenshot.resolve()
            if not console_path.exists():
                print(f"ERROR: console screenshot not found: {console_path}", file=sys.stderr)
                return 2
        else:
            console_path = root / "store" / "screens" / "real-console-ink-zh.png"
        if console_path.exists():
            console_screenshot = Image.open(console_path)
            print(f"[..] using console screenshot {console_path} ({console_screenshot.size})")
        else:
            print(f"[..] console frame not found at {console_path}; using single-frame poster")

    poster = make_wide_poster(
        screenshot,
        font_path,
        args.title,
        args.title_en,
        args.subtitle,
        console_screenshot=console_screenshot,
    )
    detail = make_detail(screenshot, font_path, args.caption, args.caption_en)

    icon = None
    for candidate in (root / "store/icon-1024.jpg",
                     root / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"):
        if candidate.exists():
            icon = Image.open(candidate)
            break
    square = make_square_poster(icon, font_path, args.title, args.title_en)

    outputs = [
        (poster, out_dir / "poster-2560x1440.jpg", (W, H)),
        (detail, out_dir / "detail-1.jpg", (W, H)),
        (square, out_dir / "square-poster-1024.jpg", (SQUARE, SQUARE)),
    ]
    ok = True
    for image, path, expected_size in outputs:
        nbytes = save_jpg_limited(image, path, MAX_JPG_BYTES)
        with Image.open(path) as check:
            size_ok = check.size == expected_size
        size_ok = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and size_ok
        print(f"[{'ok' if size_ok else 'FAIL'}] {path.relative_to(root)} "
              f"{expected_size[0]}x{expected_size[1]} JPEG {nbytes // 1024} KiB (limit 5 MiB)")
    if not ok:
        print("ERROR: poster pipeline verification failed.", file=sys.stderr)
        return 1
    print("Poster pipeline complete. Replace detail-1.jpg with real headset captures before submission.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
