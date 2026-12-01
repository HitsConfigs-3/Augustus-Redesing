"""Measures the header wells on the row band through their vertical centre.

WHY: the first attempt sampled rows 96..104 / 128..136, which are inside the rounded corners, so the
reported left/right edges were inset by several px. The vertical centre row band is where a rounded
plate is at its full width, and the corner scan then fits the radius from how fast the top edge falls
away from the plateau.

Output: stdout only.
Run:    python probe_wells2.py   (from OpenAugustus/tools/verify)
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

    def colm(x, y0, y1):
        return sum(lum(px[int(x), y]) for y in range(y0, y1)) / float(y1 - y0)

    def rowm(y, x0, x1):
        return sum(lum(px[x, int(y)]) for x in range(x0, x1)) / float(x1 - x0)

    def show_cols(label, x0, x1, y0, y1):
        print(f"\n--- {label}: cols y {y0}..{y1} ---")
        line = []
        for x in range(x0, x1):
            line.append(f"{x}:{colm(x, y0, y1):6.2f}")
            if len(line) == 8:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    def top_edge_scan(label, x0, x1, y0, y1):
        """For each column, the darkest-first crossing: where the well interior starts."""
        print(f"\n--- {label}: per-column first darker row (scan y {y0}..{y1}) ---")
        line = []
        for x in range(x0, x1):
            prev = colm(x, y0, y0 + 3)
            hit = None
            for y in range(y0 + 3, y1):
                v = lum(px[x, y])
                if v < prev - 6:
                    # linear interpolation on this column
                    v0 = lum(px[x, y - 1])
                    v1 = v
                    hit = (y - 1) + (prev - 4 - v0) / (v1 - v0) if v1 != v0 else y
                    break
            line.append(f"{x}:{('%.1f' % hit) if hit else '  - '}")
            if len(line) == 8:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    show_cols("arrows well, centre rows 108..120", 398, 424, 108, 121)
    show_cols("arrows well, centre rows 108..120 (right)", 482, 515, 108, 121)
    show_cols("search field, centre rows 108..118 (left)", 1060, 1100, 108, 119)
    show_cols("search field, centre rows 108..118 (right)", 1355, 1410, 108, 119)
    show_cols("buttons well, centre rows 108..120 (left)", 1390, 1425, 108, 121)
    show_cols("buttons well, centre rows 108..120 (right)", 1525, 1560, 108, 121)
    top_edge_scan("arrows well top edge", 410, 500, 80, 105)
    top_edge_scan("buttons well top edge", 1406, 1545, 80, 105)
    print("\n--- arrows well bottom edge (scan up) ---")
    line = []
    for x in range(410, 500):
        hit = None
        for y in range(148, 130, -1):
            v = lum(px[x, y])
            if v > lum(px[x, y - 1]) + 2.5:
                hit = y
                break
        line.append(f"{x}:{hit if hit else '-'}")
        if len(line) == 8:
            print("  " + " ".join(line))
            line = []
    if line:
        print("  " + " ".join(line))
    print("\n--- divider line at x~1396: per-row excess over x 1390 and x 1402 ---")
    for y in range(80, 160, 2):
        v = lum(px[1396, y]) - (lum(px[1390, y]) + lum(px[1402, y])) / 2.0
        print(f"  y={y} excess {v:+5.2f}  vals {lum(px[1390, y]):.1f}/{lum(px[1396, y]):.1f}/"
              f"{lum(px[1402, y]):.1f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())