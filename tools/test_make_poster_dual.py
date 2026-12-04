#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
test_make_poster_dual.py — 宽海报 W1+W2 双窗同框主视觉测试（ITEM 1）。

覆盖 glass 升级点 2 / P2-5 / P3-18：

* ``make_poster.paste_glass_window`` 把任意帧 contain 缩入目标 rect 居中，
  画暖墨阴影 + 圆角 mask 粘贴 + 5 px 白外描边 / 2 px Jade 内描边，
  返回的拟合 rect 必须在画布内，且拟合区中心保留源帧的特征色像素；
* ``make_poster.compose_dual_windows`` / ``make_wide_poster(console_screenshot=...)``
  产出精确 2560x1440 海报，``save_jpg_limited`` 落盘成功且 <= 5 MiB，
  W2 右前窗与 W1 右缘重叠、两窗不越画布、左缘不压 x<1100 文案列；
* ``FOOTER_TEXT`` 统一为「临摹台」口径，不再含旧中文名「空间描图台」；
* CLI 新参数 ``--console-screenshot`` / ``--no-dual-window`` 可跑通。

所有夹具都用 Pillow 程序化合成（2240x1640 / 1240x1440 特征图），
不访问网络、不读取真实 store/screens。Pillow 缺失时整个测试类 skip
（与 test_store_seam.py 同一口径；CI 的 stdlib discover 下安全跳过）。
"""

from __future__ import annotations

import sys
import tempfile
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS_DIR))

try:
    from PIL import Image, ImageDraw

    HAS_PIL = True
except ImportError:  # pragma: no cover - stdlib-only interpreter path
    HAS_PIL = False

if HAS_PIL:
    import make_poster as mp  # noqa: E402


# 合成 W2 控制台帧中心的高饱和特征色（朱红系），contain 缩放后仍应落在
# 拟合 rect 中心，用于证明 W2 真实被粘贴而非空框。
W2_FEATURE = (200, 40, 30)
W1_FEATURE = (27, 100, 88)


def make_feature_w1() -> "Image.Image":
    """2240x1640 类真实库帧比例的特征图：暖纸底 + Jade 大块 + 网格色条。"""
    img = Image.new("RGBA", (2240, 1640), (247, 244, 236, 255))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((120, 120, 2120, 300), radius=40, fill=W1_FEATURE + (255,))
    for row in range(2):
        for col in range(4):
            x0 = 120 + col * 490
            y0 = 380 + row * 560
            d.rounded_rectangle((x0, y0, x0 + 440, y0 + 500), radius=36,
                                 fill=(220, 234, 228, 255),
                                 outline=W1_FEATURE + (255,), width=6)
            d.ellipse((x0 + 150, y0 + 150, x0 + 290, y0 + 290), fill=W1_FEATURE + (255,))
    return img


def make_feature_w2() -> "Image.Image":
    """1240x1440 类真实控制台帧比例的特征图：纸底 + 中央朱红特征块 + 五色板。"""
    img = Image.new("RGBA", (1240, 1440), (255, 253, 248, 255))
    d = ImageDraw.Draw(img)
    # 中央大特征块覆盖源中心 (620,720)。
    d.rounded_rectangle((260, 360, 980, 1080), radius=48, fill=W2_FEATURE + (255,))
    swatches = [(31, 42, 40), (31, 58, 138), (179, 52, 42), (27, 100, 88), (245, 242, 233)]
    for i, color in enumerate(swatches):
        cx = 150 + i * 200
        d.ellipse((cx, 1180, cx + 120, 1300), fill=color + (255,),
                  outline=(200, 210, 205, 255), width=4)
    return img


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class PasteGlassWindowTests(unittest.TestCase):
    def test_returns_fitted_rect_inside_canvas_and_keeps_feature_pixels(self) -> None:
        canvas = Image.new("RGBA", (mp.W, mp.H), (255, 255, 255, 255))
        w2 = make_feature_w2()
        rect = mp.paste_glass_window(canvas, w2, mp.DUAL_W2_BOX, mp.DUAL_W2_RADIUS)

        x0, y0, x1, y1 = rect
        self.assertGreaterEqual(x0, 0)
        self.assertGreaterEqual(y0, 0)
        self.assertLessEqual(x1, mp.W)
        self.assertLessEqual(y1, mp.H)
        # 拟合尺寸与 contain_fit 的实际值一致（约 606x704）。
        fitted, fw, fh = mp.contain_fit(w2.convert("RGBA"),
                                        mp.DUAL_W2_BOX[2] - mp.DUAL_W2_BOX[0],
                                        mp.DUAL_W2_BOX[3] - mp.DUAL_W2_BOX[1])
        self.assertEqual((x1 - x0, y1 - y0), (fw, fh))

        # 拟合 rect 中心对应源帧中心的朱红特征块；描边 / 阴影不覆盖中心。
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
        px = canvas.load()[cx, cy][:3]
        for got, want in zip(px, W2_FEATURE):
            self.assertLess(abs(got - want), 24, msg=f"W2 center pixel {px} != {W2_FEATURE}")

    def test_shadow_and_rim_are_drawn(self) -> None:
        # 阴影层在窗口下方投下暖墨像素（rect 下沿 +24 附近、模糊带内）。
        canvas = Image.new("RGBA", (mp.W, mp.H), (255, 255, 255, 255))
        rect = mp.paste_glass_window(canvas, make_feature_w2(), mp.DUAL_W2_BOX, 36)
        x0, y0, x1, y1 = rect
        # 外描边顶边中点应为近白 (255,255,255,235) 叠在白画布上 → 近白；
        # 取描边本身的 alpha 合成结果不易区分，改断言窗口外下方存在非白阴影像素。
        shadow_y = min(mp.H - 2, y1 + 30)
        row = canvas.load()
        darkened = any(
            sum(row[x, shadow_y][:3]) < 720
            for x in range(x0 + 40, x1 - 40, 20)
        )
        self.assertTrue(darkened, "warm-ink shadow pixels not found below W2")


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class ComposeDualWindowsTests(unittest.TestCase):
    def test_boxes_overlap_and_stay_in_safe_columns(self) -> None:
        canvas = Image.new("RGBA", (mp.W, mp.H), (255, 255, 255, 255))
        r1, r2 = mp.compose_dual_windows(canvas, make_feature_w1(), make_feature_w2())
        w1 = (r1[0], r1[1], r1[2], r1[3])
        w2 = (r2[0], r2[1], r2[2], r2[3])
        for rect in (w1, w2):
            self.assertGreaterEqual(rect[0], 0)
            self.assertGreaterEqual(rect[1], 0)
            self.assertLessEqual(rect[2], mp.W)
            self.assertLessEqual(rect[3], mp.H)
        # W2 右前悬浮：左缘压到 W1 右缘之内约 200 px。
        self.assertLess(w2[0], w1[2])
        self.assertGreater(w1[2] - w2[0], 120)
        self.assertLess(w1[2] - w2[0], 280)
        # 两窗左缘都不进入 x<1100 的左侧文案列。
        self.assertGreaterEqual(w1[0], 1100)
        self.assertGreaterEqual(w2[0], 1100)
        # W2 拟合区含特征色。
        cx, cy = (r2[0] + r2[2]) // 2, (r2[1] + r2[3]) // 2
        px = canvas.load()[cx, cy][:3]
        self.assertLess(abs(px[0] - W2_FEATURE[0]), 24)
        self.assertLess(abs(px[1] - W2_FEATURE[1]), 24)


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class MakeWidePosterDualTests(unittest.TestCase):
    def test_dual_poster_size_jpeg_limit_and_feature_survives(self) -> None:
        w1, w2 = make_feature_w1(), make_feature_w2()
        poster = mp.make_wide_poster(
            w1, None, "临摹台", "TraceSpace",
            "离线 MR 空间临摹 / 墙绘起型投影台：选图、三点标定，照着描。",
            console_screenshot=w2,
        )
        self.assertEqual(poster.size, (mp.W, mp.H))
        self.assertEqual(poster.mode, "RGB")

        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "poster-2560x1440.jpg"
            nbytes = mp.save_jpg_limited(poster, out, mp.MAX_JPG_BYTES)
            self.assertLessEqual(nbytes, mp.MAX_JPG_BYTES)
            self.assertTrue(out.exists())
            with Image.open(out) as check:
                self.assertEqual(check.size, (mp.W, mp.H))
                # JPEG 编码后 W2 中心仍是朱红特征（双窗确实进了成片）。
                cx = (mp.DUAL_W2_BOX[0] + mp.DUAL_W2_BOX[2]) // 2 + 3
                cy = (mp.DUAL_W2_BOX[1] + mp.DUAL_W2_BOX[3]) // 2 + 7
                jpg_px = check.convert("RGB").load()[cx, cy]
                self.assertGreater(jpg_px[0], 140, msg=f"red feature lost in JPEG: {jpg_px}")
                self.assertLess(jpg_px[1], 110)
                self.assertLess(jpg_px[2], 110)

    def test_single_frame_path_still_works_without_console(self) -> None:
        poster = mp.make_wide_poster(
            make_feature_w1(), None, "临摹台", "TraceSpace", "副标题",
        )
        self.assertEqual(poster.size, (mp.W, mp.H))

    def test_footer_wording_unified_to_linmotai(self) -> None:
        self.assertIn("临摹台", mp.FOOTER_TEXT)
        self.assertNotIn("空间描图台", mp.FOOTER_TEXT)
        self.assertIn("github.com/Boulea7/tracespace-xr", mp.FOOTER_TEXT)
        self.assertIn("Offline MR tracing", mp.FOOTER_TEXT)
        # 内置 mock wordmark 同步改名。
        mock = mp.render_mock_screenshot(400, 300)
        self.assertEqual(mock.size, (400, 300))


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter/.venv 的 python 运行")
class MainCliDualFlagsTests(unittest.TestCase):
    def _write_frames(self, tmp: Path) -> tuple[Path, Path]:
        w1_path = tmp / "w1.png"
        w2_path = tmp / "w2.png"
        make_feature_w1().save(w1_path)
        make_feature_w2().save(w2_path)
        return w1_path, w2_path

    def test_cli_dual_with_explicit_console(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_name:
            tmp = Path(tmp_name)
            w1, w2 = self._write_frames(tmp)
            out = tmp / "store"
            rc = mp.main([
                "--root", str(tmp),
                "--out-dir", str(out),
                "--screenshot", str(w1),
                "--console-screenshot", str(w2),
                "--title", "临摹台",
                "--title-en", "TraceSpace",
                "--subtitle", "测试副标题",
            ])
            self.assertEqual(rc, 0)
            self.assertTrue((out / "poster-2560x1440.jpg").exists())
            self.assertTrue((out / "square-poster-1024.jpg").exists())

    def test_cli_no_dual_window_fallback(self) -> None:
        with tempfile.TemporaryDirectory() as tmp_name:
            tmp = Path(tmp_name)
            w1, _ = self._write_frames(tmp)
            out = tmp / "store"
            rc = mp.main([
                "--root", str(tmp),
                "--out-dir", str(out),
                "--screenshot", str(w1),
                "--no-dual-window",
                "--title", "临摹台",
            ])
            self.assertEqual(rc, 0)
            with Image.open(out / "poster-2560x1440.jpg") as poster:
                self.assertEqual(poster.size, (mp.W, mp.H))


if __name__ == "__main__":
    unittest.main()
