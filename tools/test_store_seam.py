#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
test_store_seam.py — 商店物料管线的库帧砖顶柔化助手与 detail-7 双帧槽位测试。

覆盖 Item 2（glass P2-3 / P2-6）：

* ``make_poster.soften_library_grid_peek`` 是纯 PIL 助手：只对源图
  y≈0.685-0.735 带状区做向窗面色 (244,241,232) 的垂直 alpha 渐隐，
  带外像素必须逐字节不变；带内像素被淡化并向窗面色靠拢。
* ``make_detail_series.SERIES`` 第 7 项（detail-7.jpg）必须声明
  ``screen2 = real-console-locked-actions-zh.png``，使锁定横幅帧与
  禁用五色板 + 解锁按钮帧同槽双框；detail-4 必须带 backdrop_note 与
  角点 2/3 caption。

所有夹具都用 Pillow 合成，不访问网络、不读取真实 store/screens。
Pillow 缺失时整个测试类 skip（与 test_make_icon.py 同一口径）；
纯标准库测试见 test_vibelab_check.py / test_cjk_wrap.py。
"""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS_DIR))

try:
    from PIL import Image

    HAS_PIL = True
except ImportError:  # pragma: no cover - stdlib-only interpreter path
    HAS_PIL = False

if HAS_PIL:
    import make_detail_series as mds  # noqa: E402
    import make_poster as mp  # noqa: E402


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class SoftenLibraryGridPeekTests(unittest.TestCase):
    def test_outside_band_pixels_unchanged(self) -> None:
        # 200x400 合成图：整体 Sage 砖色，带外任何像素都不得改变。
        sage = (190, 205, 198)
        src = Image.new("RGB", (200, 400), sage)
        out = mp.soften_library_grid_peek(src)
        self.assertEqual(out.size, src.size)
        self.assertEqual(out.mode, "RGBA")

        y0 = round(400 * mp.LIBRARY_GRID_PEEK_BAND[0])
        y1 = round(400 * mp.LIBRARY_GRID_PEEK_BAND[1])
        src_px = src.convert("RGBA").load()
        out_px = out.load()
        for y in list(range(0, y0)) + list(range(y1, 400)):
            for x in (0, 1, 99, 199):
                self.assertEqual(
                    out_px[x, y][:3],
                    src_px[x, y][:3],
                    msg=f"band-out pixel changed at ({x},{y})",
                )

    def test_inside_band_fades_toward_window_color(self) -> None:
        sage = (190, 205, 198)
        fade = mp.LIBRARY_GRID_PEEK_FADE_COLOR
        src = Image.new("RGB", (224, 164), sage)
        out = mp.soften_library_grid_peek(src).convert("RGB")
        y0 = round(164 * mp.LIBRARY_GRID_PEEK_BAND[0])
        y1 = round(164 * mp.LIBRARY_GRID_PEEK_BAND[1])
        out_px = out.load()

        # 带内至少有像素被改变。
        changed = any(
            out_px[x, y] != sage
            for y in range(y0, y1)
            for x in range(0, 224, 7)
        )
        self.assertTrue(changed, "band pixels were not softened")

        # 带中心（alpha 剖面峰值）应明显向窗面色靠拢：到 fade 色的距离
        # 小于源 Sage 到 fade 色的距离。
        cy = (y0 + y1) // 2
        center = out_px[112, cy]
        dist_src = sum((s - f) ** 2 for s, f in zip(sage, fade))
        dist_out = sum((c - f) ** 2 for c, f in zip(center, fade))
        self.assertLess(dist_out, dist_src)
        # 峰值 alpha 235/255 ≈ 0.92：中心像素应已非常接近窗面色。
        for c, f in zip(center, fade):
            self.assertLess(abs(c - f), 28, msg=f"center {center} not close to {fade}")

    def test_custom_band_and_rgba_input(self) -> None:
        src = Image.new("RGBA", (100, 100), (10, 20, 30, 255))
        out = mp.soften_library_grid_peek(
            src, band=(0.4, 0.6), fade_color=(255, 255, 255), max_alpha=200
        )
        self.assertEqual(out.size, (100, 100))
        # 带外保持原色（含 alpha）。
        self.assertEqual(out.load()[50, 10], (10, 20, 30, 255))
        # 带内中心被白色淡化。
        cy = 50
        self.assertNotEqual(out.load()[50, cy][:3], (10, 20, 30))


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class DetailSeriesSlotTests(unittest.TestCase):
    def _item(self, out_name: str) -> dict:
        for item in mds.SERIES:
            if item["out"] == out_name:
                return item
        self.fail(f"{out_name} not found in SERIES")

    def test_detail7_has_dual_locked_actions_screen(self) -> None:
        item = self._item("detail-7.jpg")
        self.assertEqual(item["screen"], "real-console-locked-zh.png")
        self.assertEqual(item["screen2"], "real-console-locked-actions-zh.png")
        # 双框坐标都在 2560x1440 画布内且左右不重叠。
        left, right = mds.STAGE_BOX_DUAL_LEFT, mds.STAGE_BOX_DUAL_RIGHT
        self.assertEqual(left[0], 790)
        self.assertEqual(left[2], 1600)
        self.assertEqual(right[0], 1640)
        self.assertEqual(right[2], 2450)
        self.assertLess(left[2], right[0])
        for box in (left, right):
            self.assertGreaterEqual(box[0], 0)
            self.assertLessEqual(box[2], mds.W)
            self.assertGreaterEqual(box[1], 0)
            self.assertLessEqual(box[3], mds.H)

    def test_detail4_carries_backdrop_note_and_two_based_caption(self) -> None:
        item = self._item("detail-4.jpg")
        self.assertIn("backdrop_note", item)
        self.assertIn("JVM", item["backdrop_note"])
        self.assertIn("非头显实拍", item["backdrop_note"])
        self.assertIn("backdrop_note_en", item)
        self.assertIn("not a headset capture", item["backdrop_note_en"])
        self.assertIn("角点 2/3", item["caption"])
        # 旧的 2D 准星稳定暗示必须从 notes 中移除。
        notes_text = " ".join(body for _, body in item["notes"])
        self.assertNotIn("在彩色透视背景上稳定", notes_text)
        self.assertIn("StageScene", notes_text)


if __name__ == "__main__":
    unittest.main()
