"""Prints a coarse luminance map of the content area to expose its band structure at a glance.

WHY: the content column is glass over a sky, so "the background" is a gradient with several faint
plates. A 16x16 block map shows where those plates start and end (header band, chip row, card
boundaries, right gutter) before any per-element measurement is attempted.

Output: stdout only.
Run:    python probe_map.py [block]   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")

RAMP = " .:-=+*#%@"


def main() -> int:
    blk = int(sys.argv[1]) if len(sys.argv) > 1 else 16
    img = Image.open(REF).convert("RGB")
    px = img.load()
    x0, x1, y0, y1 = 398, 1560, 78, 900
    print(f"block {blk}x{blk}, x {x0}..{x1}, y {y0}..{y1}")
    header = "      " + "".join(str((x0 + i * blk) // 100 % 10) for i in range((x1 - x0) // blk))
    print(header)
    for by in range(y0, y1 - blk + 1, blk):
        row = []
        for bx in range(x0, x1 - blk + 1, blk):
            s = 0
            n = 0
            for yy in range(by, by + blk):
                for xx in range(bx, bx + blk):
                    s += sum(px[xx, yy])
                    n += 3
            v = s / n                      # 0..255
            idx = int((v - 24) / (60.0 - 24.0) * (len(RAMP) - 1))
            idx = max(0, min(len(RAMP) - 1, idx))
            row.append(RAMP[idx])
        print(f"{by:5d} " + "".join(row))
    return 0


if __name__ == "__main__":
    sys.exit(main())