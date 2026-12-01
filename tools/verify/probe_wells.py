"""Measures the three header wells (arrows, search field, window buttons) and the divider.

WHY: the zoomed crop shows the arrows and the window buttons each sit in a rounded well, and the glass
behind them also brightens/darkens, so each edge needs a symmetric inside/outside comparison on rows
(or columns) that carry no glyphs, plus a corner scan to fit the radius.

Output: stdout only.
Run:    python probe_wells.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()

    def lum(p):
        return (p[0] + p[1] + p[2]) / 3.0

    def rowm(y, x0, x1):
        return sum(lum(px[x, int(y)]) for x in range(x0, x1)) / float(x1 - x0)

    def colm(x, y0, y1):
        return sum(lum(px[int(x), y]) for y in range(y0, y1)) / float(y1 - y0)

    def show_rows(label, x0, x1, y0, y1):
        print(f"\n--- {label}: rows x {x0}..{x1} ---")
        line = []
        for y in range(y0, y1):
            line.append(f"{y}:{rowm(y, x0, x1):6.2f}")
            if len(line) == 8:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    def show_cols(label, x0, x1, y0, y1, step=1):
        print(f"\n--- {label}: cols y {y0}..{y1} ---")
        line = []
        for x in range(x0, x1, step):
            line.append(f"{x}:{colm(x, y0, y1):6.2f}")
            if len(line) == 8:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    show_rows("arrows well (!) glyph-free columns 443..467", 443, 467, 84, 152)
    show_cols("arrows well (!) rows 128..136", 396, 525, 128, 136)
    show_rows("buttons well rows x 1492..1512", 1492, 1512, 82, 152)
    show_cols("buttons well rows 96..104", 1390, 1560, 96, 105)
    show_cols("search field rows 96..104", 1060, 1110, 96, 105)
    show_rows("search field rows x 1290..1360", 1290, 1360, 84, 150)
    show_cols("divider region rows 120..140", 1380, 1420, 120, 141)
    show_rows("divider region rows x 1394..1400", 1394, 1400, 80, 160)
    return 0


if __name__ == "__main__":
    sys.exit(main())