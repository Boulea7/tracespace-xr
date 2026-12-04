#!/usr/bin/env python3
"""Draw the TraceSpace store icon source mark with Pillow.

Output: ``store/source/icon-source-1024.png`` — a 1024x1024 transparent PNG
used as the front-mark input of ``tools/make_icon.py`` (which auto-fits it to
the R1001 glass card and emits the store JPG, the flat launcher icon and the
PXRC three-layer / SDF assets).

Artwork concept (original, project-owned, Apache-2.0):
  A white liquid-glass tracing sheet carrying the product's core geometry —
  a Jade circle enclosing an inscribed triangle (the line-art / projection
  target) and three Jade calibration dots with white clearance halos forming
  the 3-point alignment frame. No text, no emoji, no third-party artwork.

The drawing is supersampled 4x for smooth curves and downscaled with LANCZOS.
Only Pillow is required (the VibeLab starter venv ships Pillow 13):

    ~/Developer/Personal/vibelab-starter/.venv/bin/python -I \\
        tools/draw_icon_source.py
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    from PIL import Image, ImageChops, ImageDraw, ImageFilter
except ImportError:  # Pillow is optional only for running this generator.
    Image = None  # type: ignore[assignment]
    ImageChops = ImageDraw = ImageFilter = None  # type: ignore[assignment]

SIZE = 1024
SS = 4  # supersampling factor

# TraceSpace frozen brand tokens (see app tokens/TraceTokens.kt).
JADE = (27, 100, 88)        # #1B6458 brand Jade
JADE_DEEP = (20, 80, 71)    # #145047
WHITE = (255, 255, 255)

# Hero tracing sheet box in final 1024 coordinates (w=576 h=480, radius 78).
SHEET_BOX = (224, 272, 800, 752)
SHEET_RADIUS = 78

# Central geometric figure: circle enclosing an inscribed triangle (clear gap).
FIGURE_CENTER = (512, 524)
CIRCLE_R = 112
CIRCLE_STROKE = 26
TRI_R = 82
TRI_STROKE = 22

# Three-point calibration frame (Jade dots with white clearance halos).
CAL_POINTS = ((332, 664), (692, 664), (512, 352))
CAL_HALO_R = 27
CAL_CORE_R = 19


def _sc(v: float) -> int:
    """Scale a final-1024 coordinate to the supersampled canvas."""
    return int(round(v * SS))


def _box(box: tuple[float, float, float, float]) -> tuple[int, int, int, int]:
    return tuple(_sc(v) for v in box)  # type: ignore[return-value]


def _width(w: float) -> int:
    return max(1, int(round(w * SS)))


def _vertical_gradient(size: int, stops: list[tuple[float, tuple[int, int, int, int]]]) -> Image.Image:
    """Vertical RGBA gradient on a ``size`` tall column, stretched to size x size."""
    column = Image.new("RGBA", (1, size))
    px = column.load()
    for y in range(size):
        t = y / max(1, size - 1)
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= t <= p1:
                u = 0.0 if p1 == p0 else (t - p0) / (p1 - p0)
                px[0, y] = tuple(
                    int(round(c0[k] + (c1[k] - c0[k]) * u)) for k in range(4)
                )  # type: ignore[arg-type]
                break
        else:
            px[0, y] = stops[-1][1]
    return column.resize((size, size), Image.Resampling.BILINEAR)


def _sheet_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        _box(SHEET_BOX), radius=_sc(SHEET_RADIUS), fill=255
    )
    return mask


def draw_source() -> Image.Image:
    """Return the 1024x1024 RGBA source mark."""
    s = SIZE * SS
    canvas = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    mask = _sheet_mask(s)

    # --- Soft drop shadow under the glass sheet (peak alpha < 128 so the
    #     alpha>=128 bbox used by make_icon tracks the solid sheet). --------
    shadow_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow_layer)
    sd.rounded_rectangle(
        _box((SHEET_BOX[0], SHEET_BOX[1] + 18, SHEET_BOX[2], SHEET_BOX[3] + 18)),
        radius=_sc(SHEET_RADIUS),
        fill=(16, 56, 48, 80),
    )
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(_sc(24)))
    canvas.alpha_composite(shadow_layer)

    # --- Luminous white halo around the sheet (also below bbox threshold). --
    halo = Image.new("RGBA", (s, s), (255, 255, 255, 0))
    halo.putalpha(
        mask.filter(ImageFilter.GaussianBlur(_sc(36))).point(lambda v: int(v * 0.30))
    )
    canvas.alpha_composite(halo)

    # --- White liquid-glass sheet body: white top -> cool cloud -> faint
    #     Jade-tinted base, gradient stops mapped to the sheet's vertical span.
    t_top = SHEET_BOX[1] / SIZE
    t_bot = SHEET_BOX[3] / SIZE
    body_grad = _vertical_gradient(
        s,
        [
            (0.0, (255, 255, 255, 255)),
            (t_top, (255, 255, 255, 255)),
            ((t_top + t_bot) / 2.0, (244, 249, 247, 255)),
            (t_bot, (224, 237, 233, 255)),
            (1.0, (224, 237, 233, 255)),
        ],
    )
    canvas.paste(body_grad, (0, 0), mask)

    # --- Top sheen clipped to the sheet. ------------------------------------
    sheen = _vertical_gradient(
        s,
        [
            (t_top, (255, 255, 255, 150)),
            (t_top + 0.20, (255, 255, 255, 0)),
            (1.0, (255, 255, 255, 0)),
        ],
    )
    sheen.putalpha(ImageChops.multiply(sheen.getchannel("A"), mask))
    canvas.alpha_composite(sheen)

    # --- All artwork strokes / dots on one layer for correct alpha blending.
    art = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(art)

    # Glass rims: bright white outer rim + faint Jade inner hairline (no dark
    # solid outline, per the TraceSpace icon contract).
    d.rounded_rectangle(
        _box(SHEET_BOX), radius=_sc(SHEET_RADIUS),
        outline=(255, 255, 255, 235), width=_width(5),
    )
    inset = 12
    d.rounded_rectangle(
        _box((SHEET_BOX[0] + inset, SHEET_BOX[1] + inset,
              SHEET_BOX[2] - inset, SHEET_BOX[3] - inset)),
        radius=_sc(SHEET_RADIUS - inset),
        outline=JADE + (46,), width=_width(2),
    )

    # Central circle (the projected line-art target).
    cx, cy = FIGURE_CENTER
    r = _sc(CIRCLE_R)
    d.ellipse(
        (_sc(cx) - r, _sc(cy) - r, _sc(cx) + r, _sc(cy) + r),
        outline=JADE + (255,), width=_width(CIRCLE_STROKE),
    )

    # Inscribed equilateral triangle (vertices on the circle centreline).
    tri_pts_final = [
        (cx, cy - TRI_R),                                   # top
        (cx - TRI_R * 0.8660254, cy + TRI_R * 0.5),         # bottom-left
        (cx + TRI_R * 0.8660254, cy + TRI_R * 0.5),         # bottom-right
    ]
    tri_pts = [(_sc(x), _sc(y)) for x, y in tri_pts_final]
    d.line(tri_pts + [tri_pts[0]], fill=JADE + (255,),
           width=_width(TRI_STROKE), joint="curve")

    # Three calibration dots: opaque white clearance halo (keeps the dot
    # readable on the white glass sheet) + solid Jade core.
    for px, py in CAL_POINTS:
        rx, ry = _sc(px), _sc(py)
        hr = _sc(CAL_HALO_R)
        d.ellipse((rx - hr, ry - hr, rx + hr, ry + hr), fill=WHITE + (255,))
        cr = _sc(CAL_CORE_R)
        d.ellipse((rx - cr, ry - cr, rx + cr, ry + cr), fill=JADE + (255,))

    canvas = Image.alpha_composite(canvas, art)

    return canvas.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    default_out = Path(__file__).resolve().parent.parent / "store/source/icon-source-1024.png"
    parser.add_argument("--out", type=Path, default=default_out,
                        help="Output PNG path (default: <repo>/store/source/icon-source-1024.png)")
    args = parser.parse_args(argv)

    if Image is None:
        print(
            "ERROR: Pillow is required to draw the icon source. Install it into a "
            "venv, e.g.\n"
            "  python3 -m venv /tmp/tracespace-xr-venv && "
            "/tmp/tracespace-xr-venv/bin/pip install pillow\n"
            "or use the VibeLab starter venv: "
            f"{Path.home() / 'Developer/Personal/vibelab-starter/.venv/bin/python'}",
            file=sys.stderr,
        )
        return 2

    mark = draw_source()

    if mark.size != (SIZE, SIZE):
        print(f"ERROR: unexpected size {mark.size}", file=sys.stderr)
        return 1
    args.out.parent.mkdir(parents=True, exist_ok=True)
    mark.save(args.out, format="PNG", optimize=True)

    alpha = mark.getchannel("A")
    bbox = alpha.point(lambda v: 255 if v >= 128 else 0).getbbox()
    print(f"[ok] wrote {args.out} ({args.out.stat().st_size // 1024} KiB, "
          f"{SIZE}x{SIZE} RGBA, alpha>=128 bbox={bbox})")
    print("[next] tools/make_icon.py --source store/source/icon-source-1024.png "
          "--accent '#1B6458'")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
