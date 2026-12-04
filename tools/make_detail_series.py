#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""make_detail_series.py — build the seven 2560x1440 store detail images.

Narrative order (matches vibelab.yaml ``app.detail_images``):

  detail-1.jpg  MR tracing hook — the labelled synthetic composite produced by
                ``tools/make_mr_composite.py`` (copied from
                ``store/detail-mr-tracing.jpg``);
  detail-2.jpg  real W1 library, Chinese frame (16 real line-art thumbnails);
  detail-3.jpg  real W1 library, English frame;
  detail-4.jpg  real Stage calibration HUD, middle step (AIM_TR, 角点 2/3);
                carries the small backdrop provenance note (real Compose HUD;
                JVM-rendered placeholder backdrop, not a headset capture);
  detail-5.jpg  real W2 console, adjusted top (status + CTA + 3 sliders);
  detail-6.jpg  real W2 console, ink / color / enhancement / actions section;
  detail-7.jpg  real W2 console locked state in TWO frames: the locked banner
                + disabled sliders seam and the disabled palette + Unlock
                actions seam (screen2).

Each real ``store/screens/real-*.png`` (2240x1640 or 1240x1440, not upload
spec-compliant on its own) is composited onto a dedicated 2560x1440 warm
paper / jade-mist showcase canvas: bilingual header, buyer-facing note cards
in the left column and a shadowed white-glass device frame that
**contain-fits the whole frame** (no cover cropping of top bar / dock /
controls). Every output is an exact 2560x1440 JPEG <= 5 MiB.

Run with the Pillow venv:
    ~/Developer/Personal/vibelab-starter/.venv/bin/python \\
        tools/make_detail_series.py
"""

from __future__ import annotations

import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter
except ImportError:  # pragma: no cover
    sys.stderr.write("ERROR: Pillow is required: use the vibelab-starter venv python.\n")
    raise SystemExit(2)

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_poster import (  # noqa: E402
    ACCENT,
    ACCENT_DEEP,
    INK,
    INK_MUTED,
    INK_SECONDARY,
    MAX_JPG_BYTES,
    W,
    H,
    WHITE,
    gradient_bg,
    add_glows,
    load_font,
    save_jpg_limited,
    soften_library_grid_peek,
    text_width,
    wrap_cjk,
)

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"
SCREENS = STORE / "screens"
FONT_PATH = ROOT / "tools/fonts/NotoSansSC-VF.ttf"
FONT = FONT_PATH if FONT_PATH.exists() else None

CARD_OUTLINE = (214, 224, 218, 255)
TAG_FILL = (255, 255, 255, 238)

# Right-hand stage box the device frame is contain-fitted inside.
STAGE_BOX = (790, 300, 2450, 1296)
# detail-7 dual-frame slot: two equal device boxes side by side inside the
# same stage band (left = locked banner/sliders seam, right = swatches + Unlock
# actions seam). Each is 810x996 px at the 2560x1440 canvas.
STAGE_BOX_DUAL_LEFT = (790, 300, 1600, 1296)
STAGE_BOX_DUAL_RIGHT = (1640, 300, 2450, 1296)
NOTES_X0, NOTES_X1 = 110, 724
NOTES_TOP = 318


# --------------------------------------------------------------------------- #
# Drawing helpers
# --------------------------------------------------------------------------- #

def draw_step_pill(d: ImageDraw.ImageDraw, x: int, y: int, text: str,
                   font) -> int:
    """Jade pill with the narrative step label; returns its right edge."""
    pad_x, h = 34, 66
    w = int(text_width(d, text, font)) + pad_x * 2
    d.rounded_rectangle((x, y, x + w, y + h), radius=h // 2, fill=ACCENT + (255,))
    d.text((x + pad_x, y + (h - font.size) // 2 - 3), text, font=font, fill=WHITE)
    return x + w


def draw_real_ui_tag(canvas: Image.Image, font) -> None:
    d = ImageDraw.Draw(canvas)
    text = "真实应用界面 · Real Compose UI"
    pad_x, h = 30, 62
    dot_r = 9
    w = int(text_width(d, text, font)) + pad_x * 2 + dot_r * 2 + 12
    x1 = W - 110
    x0 = x1 - w
    y0 = 60
    d.rounded_rectangle((x0, y0, x1, y0 + h), radius=h // 2,
                        fill=TAG_FILL, outline=CARD_OUTLINE, width=2)
    dcx = x0 + pad_x + dot_r
    d.ellipse((dcx - dot_r, y0 + h // 2 - dot_r, dcx + dot_r, y0 + h // 2 + dot_r),
              fill=ACCENT + (255,))
    d.text((dcx + dot_r + 12, y0 + (h - font.size) // 2 - 3),
           text, font=font, fill=INK_SECONDARY)


def draw_backdrop_note(canvas: Image.Image, note_zh: str, note_en: str,
                       font_zh, font_en) -> None:
    """Small provenance qualifier under the top-right Real UI tag (detail-4
    only): the HUD is a real Compose tree while the passthrough-style backdrop
    in the JVM frame is a render placeholder, not a headset capture.

    Right-aligned to the tag's right edge (W - 110); the ZH line is 29 px and
    the EN line 21 px, both wrapped to a 1240 px budget so they never collide
    with the left title block or the stage box starting at y=300.
    """
    d = ImageDraw.Draw(canvas)
    right_x = W - 110
    y = 136
    for text, font, fill, gap in (
        (note_zh, font_zh, INK_MUTED, 6),
        (note_en, font_en, INK_MUTED, 0),
    ):
        for line in wrap_cjk(d, text, font, 1240):
            tw = text_width(d, line, font)
            d.text((right_x - tw, y), line, font=font, fill=fill)
            y += font.size + 7
        y += gap


def draw_note_card(canvas: Image.Image, x0: int, y0: int, x1: int,
                   index: int, title: str, body: str,
                   font_title, font_body) -> int:
    """One glass note card with a Jade numeral, bold title and wrapped body.

    Returns the card bottom y.
    """
    d = ImageDraw.Draw(canvas)
    pad = 30
    inner_w = x1 - x0 - pad * 2
    body_lines = wrap_cjk(d, body, font_body, inner_w - 0)
    line_gap = 10
    body_h = len(body_lines) * (font_body.size + line_gap) - line_gap
    title_row_h = 58
    card_h = pad * 2 + title_row_h + 14 + body_h

    # Soft warm shadow.
    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.rounded_rectangle((x0, y0 + 18, x1, y0 + card_h + 18),
                         radius=28, fill=(32, 54, 50, 70))
    sh = sh.filter(ImageFilter.GaussianBlur(26))
    canvas.alpha_composite(sh)

    d.rounded_rectangle((x0, y0, x1, y0 + card_h), radius=28,
                        fill=(255, 255, 255, 240),
                        outline=CARD_OUTLINE, width=2)

    # Jade numeral disc.
    dc = y0 + pad + title_row_h // 2
    dr = 27
    d.ellipse((x0 + pad, dc - dr, x0 + pad + dr * 2, dc + dr),
              fill=ACCENT + (255,))
    num_font = load_font(28, 700, FONT)
    nw = text_width(d, str(index), num_font)
    d.text((x0 + pad + dr - nw / 2, dc - num_font.size / 2 - 2),
           str(index), font=num_font, fill=WHITE)

    # Title beside the disc.
    tx = x0 + pad + dr * 2 + 18
    d.text((tx, y0 + pad + (title_row_h - font_title.size) // 2 - 2),
           title, font=font_title, fill=INK)

    # Body below.
    by = y0 + pad + title_row_h + 14
    for line in body_lines:
        d.text((x0 + pad, by), line, font=font_body, fill=INK_SECONDARY)
        by += font_body.size + line_gap
    return y0 + card_h


def frame_screenshot(canvas: Image.Image, shot: Image.Image,
                    box: tuple[int, int, int, int], radius: int = 42) -> None:
    """Contain-fit the whole screenshot inside ``box`` and draw a glass frame
    hugging the fitted rect (shadow + rounded mask + white/Jade rims)."""
    bx0, by0, bx1, by1 = box
    bw, bh = bx1 - bx0, by1 - by0
    src_w, src_h = shot.size
    scale = min(bw / src_w, bh / src_h)
    fw, fh = max(1, round(src_w * scale)), max(1, round(src_h * scale))
    fitted = shot.convert("RGBA").resize((fw, fh), Image.Resampling.LANCZOS)
    fx0 = bx0 + (bw - fw) // 2
    fy0 = by0 + (bh - fh) // 2
    rect = (fx0, fy0, fx0 + fw, fy0 + fh)

    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.rounded_rectangle((fx0, fy0 + 24, fx0 + fw, fy0 + fh + 24),
                         radius=radius, fill=(32, 54, 50, 92))
    sh = sh.filter(ImageFilter.GaussianBlur(32))
    canvas.alpha_composite(sh)

    mask = Image.new("L", (fw, fh), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, fw, fh), radius=radius, fill=255)
    canvas.paste(fitted, (fx0, fy0), mask)

    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle(rect, radius=radius, outline=(255, 255, 255, 235), width=5)
    d.rounded_rectangle((fx0 + 4, fy0 + 4, fx0 + fw - 4, fy0 + fh - 4),
                        radius=radius - 4, outline=ACCENT + (64,), width=2)


def draw_bottom_caption(canvas: Image.Image, text: str, font) -> None:
    d = ImageDraw.Draw(canvas)
    tw = text_width(d, text, font)
    pad_x, h = 44, 74
    w = int(tw + pad_x * 2)
    x0 = (W - w) // 2
    y0 = H - 112
    d.rounded_rectangle((x0, y0, x0 + w, y0 + h), radius=h // 2,
                        fill=INK + (238,))
    d.text((x0 + pad_x, y0 + (h - font.size) // 2 - 4), text, font=font, fill=WHITE)


# --------------------------------------------------------------------------- #
# Series content (buyer-facing, no layout jargon; ZH default + EN subtitle)
# --------------------------------------------------------------------------- #

SERIES = [
    {
        "out": "detail-2.jpg",
        "screen": "real-library-zh.png",
        "step": "02 · 选图",
        "title": "16 张原创线稿，选一张就开工",
        "en": "16 original line arts — pick one and start",
        "notes": [
            ("真实线稿缩略图", "银杏、新芽枝叶、莲花、锦鲤等 16 张程序化原创线稿，网格中每张都真实绘制。"),
            ("多种导入方式", "相册 SAF、U 盘、系统分享与 GazeDrop 收件目录都能选图；损坏图片有明确错误态且不替换当前参考。"),
            ("默认中文 · 一键 EN", "简体中文为默认语言，可一键切换完整 English，W1 图库与 W2 控制台状态实时同步。"),
        ],
        "caption": "选图：真实线稿缩略图与当前参考卡",
    },
    {
        "out": "detail-3.jpg",
        "screen": "real-library-en.png",
        "step": "03 · 双语",
        "title": "English UI · 完整双语切换",
        "en": "Full English interface with one-tap switch",
        "notes": [
            ("全量英文文案", "导航、按钮、卡片名、分类与状态句均有完整英文，实测无省略、无溢出。"),
            ("Original 来源徽标", "内置线稿标注 Original，分类为 Plants / Traditional pattern / Animals。"),
            ("同一状态模型", "语言切换走同一个 reducer，切语言不丢选择、不重置标定与调整。"),
        ],
        "caption": "English locale · 中文默认，一键切换",
    },
    {
        "out": "detail-4.jpg",
        "screen": "real-calibration-step-zh.png",
        "step": "04 · 标定",
        "title": "三点标定，把线稿对齐真实纸面",
        "en": "Three-point calibration to real paper size",
        # S-level provenance qualifier (glass P1-2): the JVM frame renders
        # the real Compose HUD card; the soft gradient behind it is a test
        # backdrop standing in for color passthrough, not a device capture.
        "backdrop_note": "HUD 为真实 Compose 界面；透视背景为 JVM 渲染占位，非头显实拍",
        "backdrop_note_en": "Real Compose HUD; backdrop is a JVM render placeholder, not a headset capture",
        "notes": [
            ("三个 L 角", "依次对准纸面或墙面的左上、右上、左下三个 L 形角标，引导语随步骤双语提示；进度按 1 基显示角点 1/3、2/3、3/3。"),
            ("真实 HUD 与生产准星", "标定 HUD 是真实 Compose 卡片；生产准星是 StageScene 中头部射线驱动的 3D 开口刻线，真机表现待验。"),
            ("A4 100 mm 校准格", "也可打印 300 dpi A4 校准页，尺量核对 100 mm 方框后用大小微调补偿。"),
        ],
        "caption": "标定中：第 2 点 · 右上角（角点 2/3）",
    },
    {
        "out": "detail-5.jpg",
        "screen": "real-console-adjusted-zh.png",
        "step": "05 · 调整",
        "title": "透明度 · 大小 · 旋转实时微调",
        "en": "Opacity, scale and rotation in real time",
        "notes": [
            ("完整参数范围", "不透明度 25–100%、大小 25–200%、旋转 ±180°，1° 步进，支持键盘方向键微调。"),
            ("双窗实时同步", "W2 控制台与 W1 图库共享同一控制器，滑块改动即时同步到图库底部参考卡摘要。"),
            ("全宽主 CTA", "顶部「进入 MR 舞台」全宽按钮直接打开彩色透视 Stage 开始三点标定。"),
        ],
        "caption": "调整示例：不透明度 72% · 大小 115% · 旋转 -12°",
    },
    {
        "out": "detail-6.jpg",
        "screen": "real-console-ink-zh.png",
        "step": "06 · 配色增强",
        "title": "五色墨线与边缘提取增强",
        "en": "Five ink colors and edge-extraction enhancement",
        "notes": [
            ("五色线稿", "墨黑、靛蓝、朱红、Jade 墨绿、纸白；当前朱红带 Jade 圆环与白色对勾。"),
            ("边缘提取增强", "把导入照片处理成墨色线条 + 透明底，增强强度 0–100% 可调，换色不重新处理。"),
            ("隐藏参考描真迹", "一键隐藏参考图，即可看纸上已描的真实笔迹；隐藏 / 锁定 / 重标操作行完整可达。"),
        ],
        "caption": "配色与增强：朱红选中 · 增强强度 64%",
    },
    {
        "out": "detail-7.jpg",
        "screen": "real-console-locked-zh.png",
        "screen2": "real-console-locked-actions-zh.png",
        "step": "07 · 锁定",
        "title": "一键锁定，变换控件防误触",
        "en": "Lock transforms to prevent accidental edits",
        "notes": [
            ("锁定即禁用", "锁定后变换、颜色、增强与重新标定全部禁用，右侧数值读数同步变灰，不再像可拖动。"),
            ("关键操作保留", "隐藏参考图与解锁始终可用；琥珀横幅用完整句子说明可做的动作，状态卡只留短状态。"),
            ("键盘快捷", "H 隐藏参考 · L 锁定 / 解锁 · R 重新标定 · Esc 关闭控制台。"),
        ],
        "caption": "锁定态：控件与数值变灰，隐藏 / 解锁仍可用",
    },
]


def build_detail(item: dict, fonts: dict) -> Image.Image:
    canvas = gradient_bg((W, H), (255, 255, 255), (228, 234, 228)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    draw_step_pill(d, 110, 58, item["step"], fonts["step"])
    draw_real_ui_tag(canvas, fonts["tag"])

    d.text((104, 138), item["title"], font=fonts["title"], fill=INK)
    d.text((110, 226), item["en"], font=fonts["en"], fill=ACCENT_DEEP)

    y = NOTES_TOP
    for i, (ntitle, nbody) in enumerate(item["notes"], 1):
        y = draw_note_card(canvas, NOTES_X0, y, NOTES_X1, i, ntitle, nbody,
                            fonts["note_title"], fonts["note_body"]) + 26

    shot = Image.open(SCREENS / item["screen"])
    if item["screen"].startswith("real-library-"):
        # P2-3: soften the blank second-row Sage tile-top band in the source
        # frame (the test frame itself is untouched / truthful).
        shot = soften_library_grid_peek(shot)

    screen2 = item.get("screen2")
    if screen2:
        # detail-7 dual-frame same slot: banner/sliders seam (left) and the
        # disabled palette + Unlock actions seam (right), each contain-fitted
        # with the same shadow / rounded mask / white + Jade double rims.
        frame_screenshot(canvas, shot, STAGE_BOX_DUAL_LEFT)
        shot2 = Image.open(SCREENS / screen2)
        frame_screenshot(canvas, shot2, STAGE_BOX_DUAL_RIGHT)
    else:
        frame_screenshot(canvas, shot, STAGE_BOX)

    if item.get("backdrop_note"):
        draw_backdrop_note(
            canvas,
            item["backdrop_note"],
            item.get("backdrop_note_en", ""),
            fonts["backdrop_note"],
            fonts["backdrop_note_en"],
        )

    draw_bottom_caption(canvas, item["caption"], fonts["caption"])
    return canvas.convert("RGB")


def main() -> int:
    fonts = {
        "step": load_font(30, 700, FONT),
        "tag": load_font(28, 600, FONT),
        "backdrop_note": load_font(29, 500, FONT),
        "backdrop_note_en": load_font(21, 500, FONT),
        "title": load_font(70, 700, FONT),
        "en": load_font(36, 700, FONT),
        "note_title": load_font(33, 700, FONT),
        "note_body": load_font(26, 400, FONT),
        "caption": load_font(35, 600, FONT),
    }

    ok = True
    # detail-1 is the MR composite master produced by make_mr_composite.py.
    mr_master = STORE / "detail-mr-tracing.jpg"
    detail1 = STORE / "detail-1.jpg"
    if mr_master.exists():
        mr = Image.open(mr_master)
        nbytes = save_jpg_limited(mr.convert("RGB"), detail1, MAX_JPG_BYTES)
        with Image.open(detail1) as check:
            good = check.size == (W, H) and nbytes <= MAX_JPG_BYTES
        ok &= good
        print(f"[{'ok' if good else 'FAIL'}] store/detail-1.jpg (MR composite copy) "
              f"{W}x{H} JPEG {nbytes // 1024} KiB")
    else:
        print("[WARN] store/detail-mr-tracing.jpg missing; run tools/make_mr_composite.py first")

    for item in SERIES:
        image = build_detail(item, fonts)
        out = STORE / item["out"]
        nbytes = save_jpg_limited(image, out, MAX_JPG_BYTES)
        with Image.open(out) as check:
            size_ok = check.size == (W, H)
        good = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and good
        print(f"[{'ok' if good else 'FAIL'}] store/{item['out']} <- {item['screen']} "
              f"{W}x{H} JPEG {nbytes // 1024} KiB (limit 5 MiB)")

    if not ok:
        print("ERROR: detail series verification failed.", file=sys.stderr)
        return 1
    print("Detail series complete: detail-1 (MR illustration) + detail-2..7 (real frames).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
