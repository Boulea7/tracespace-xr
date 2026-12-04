#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
test_mr_composite_colors.py — tools/make_mr_composite.py 的单色银杏回归测试。

背景（glass P2-7 / 升级点 4 一致性核心）：App 内五色着色是整幅线稿的单色
ColorMatrix（ConsoleWindow / core.LineArt / SPEC §5.5），而旧合成图把十条
放射叶脉画成 Jade #1B6458、主轮廓画成 Ink，抬高了真实输出预期。本测试在
临时 RGBA 层上直接调用 ``draw_ginkgo_on_paper``，按脚本真实变换
（s=1.8、ox=(PW-500*s)/2、oy=235）采样叶脉端点区域，断言：

  * 存在暖墨描线像素（近中性、低亮度：max(r,g,b)-min < 24 且均值亮度 < 120）；
  * Jade 绿主导像素（g > r+15 且 g > b+5）计数为 0 —— 银杏全叶只能是
    InkBlack 单色（层次靠 alpha：轮廓 160 / 叶脉 120）。

另用 PIL 打开重新生成的 store/detail-1.jpg 与 store/detail-mr-tracing.jpg，
断言均为 2560×1440。

Pillow 缺失时（系统 python3 -I）整个测试类 skip，与 test_make_icon.py 同一
模式；用 vibelab-starter 的 Pillow venv 可真正执行：

    ~/Developer/Personal/vibelab-starter/.venv/bin/python -I \\
        -m unittest tools/test_mr_composite_colors.py -v
"""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))

try:
    from PIL import Image

    HAS_PIL = True
except ImportError:  # pragma: no cover - stdlib-only interpreter path
    HAS_PIL = False

if HAS_PIL:
    import make_mr_composite as mc  # noqa: E402


@unittest.skipUnless(HAS_PIL, "Pillow 未安装；用 vibelab-starter venv 运行本测试")
class MrCompositeGinkgoColorTests(unittest.TestCase):
    """银杏线稿必须是单一 InkBlack 色系，不得出现 Jade 叶脉。"""

    def test_vein_tip_regions_contain_warm_ink_and_no_jade(self) -> None:
        layer = Image.new("RGBA", (mc.PW, mc.PH), (0, 0, 0, 0))
        mc.draw_ginkgo_on_paper(layer)
        pixels = layer.load()

        # 与 draw_ginkgo_on_paper 内部完全一致的视口→图层变换。
        scale = 1.8
        ox = (mc.PW - 500 * scale) / 2.0
        oy = 235.0
        sample_radius = 16  # 图层 px；叶脉描边宽约 13 px + 圆头

        ink_pixels = 0
        jade_pixels = 0
        sampled_regions = 0

        for vx, vy in mc.GINKGO_VEIN_ENDS:
            cx = int(round(ox + vx * scale))
            cy = int(round(oy + vy * scale))
            sampled_regions += 1
            for y in range(cy - sample_radius, cy + sample_radius + 1):
                for x in range(cx - sample_radius, cx + sample_radius + 1):
                    if not (0 <= x < mc.PW and 0 <= y < mc.PH):
                        continue
                    r, g, b, a = pixels[x, y]
                    if a == 0:
                        continue
                    # 暖墨描线：近中性（Ink #203632 的通道极差为 22）且暗。
                    if max(r, g, b) - min(r, g, b) < 24 and (r + g + b) / 3.0 < 120:
                        ink_pixels += 1
                    # Jade 绿主导（ACCENT #1B6458：g-r=73、g-b=12）。
                    if g > r + 15 and g > b + 5:
                        jade_pixels += 1

        self.assertEqual(
            sampled_regions, len(mc.GINKGO_VEIN_ENDS),
            "expected one sampled region per vein endpoint",
        )
        self.assertGreater(
            ink_pixels, 100,
            f"expected warm-ink vein strokes in sampled regions, got {ink_pixels}",
        )
        self.assertEqual(
            jade_pixels, 0,
            f"ginkgo must be single InkBlack; found {jade_pixels} Jade-green pixels",
        )

    def test_regenerated_detail_artifacts_are_2560x1440(self) -> None:
        for relative in ("store/detail-1.jpg", "store/detail-mr-tracing.jpg"):
            path = REPO_ROOT / relative
            self.assertTrue(
                path.exists(),
                f"{path} missing; run tools/make_mr_composite.py with the Pillow venv first",
            )
            with Image.open(path) as image:
                self.assertEqual(
                    image.size, (2560, 1440),
                    f"{relative} must be exactly 2560x1440, got {image.size}",
                )


if __name__ == "__main__":
    unittest.main()
