"""Probes the search field's true vertical extent, the arrow wells, and glyph colours.

WHY: the first pass mis-located the search field because the placeholder text sat inside the
"inside" reference band, and the glyph colour was reported as the window median (mostly background).
This prints the raw profiles and the median colour of the inked pixels only.

Output: stdout only.
Run:    python probe_search.py   (from OpenAugustus/tools/verify)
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

    print("--- search field: rows, mean over x 1290..1360 (fill only, no text) ---")
    for y in range(82, 160):
        m = sum(lum(px[x, y]) for x in range(1290, 1360)) / 70.0
        print(f"  y={y:4d} {m:7.2f}")

    print("\n--- search field: cols, mean over y 96..104 (above placeholder text) ---")
    line = []
    for x in list(range(1050, 1100)) + list(range(1360, 1420)):
        m = sum(lum(px[x, y]) for y in range(96, 105)) / 9.0
        line.append(f"{x}:{m:6.2f}")
        if len(line) == 8:
            print("  " + " ".join(line))
            line = []
    if line:
        print("  " + " ".join(line))

    print("\n--- arrow wells: cols mean over y 96..104 and y 124..134, x 400..520 ---")
    for band, (ya, yb) in [("96..104", (96, 105)), ("124..134", (124, 135))]:
        line = []
        for x in range(400, 525):
            m = sum(lum(px[x, y]) for y in range(ya, yb)) / float(yb - ya)
            line.append(f"{x}:{m:5.1f}")
            if len(line) == 10:
                print(f"  y{band} " + " ".join(line))
                line = []
        if line:
            print(f"  y{band} " + " ".join(line))

    print("\n--- arrow glyph colour: median of pixels brighter than 100 in windows ---")
    for tag, (x0, x1) in (("back", (414, 460)), ("fwd", (462, 510))):
        cs = ([], [], [])
        for x in range(x0, x1):
            for y in range(96, 138):
                p = px[x, y]
                if lum(p) > 100:
                    cs[0].append(p[0])
                    cs[1].append(p[1])
                    cs[2].append(p[2])
        print(f"  {tag}: n={len(cs[0])} median rgb{tuple(sorted(c)[len(c) // 2] for c in cs)}"
              f" max rgb{tuple(max(c) for c in cs)}")

    print("\n--- header line at y~147: excess over local bg, per x ---")
    line = []
    for x in range(398, 1560, 2):
        v = lum(px[x, 147]) - (lum(px[x, 143]) + lum(px[x, 144]) + lum(px[x, 151])
                               + lum(px[x, 152])) / 4.0
        line.append(f"{x}:{v:+5.1f}")
        if len(line) == 10:
            print("  " + " ".join(line))
            line = []
    if line:
        print("  " + " ".join(line))
    return 0


if __name__ == "__main__":
    sys.exit(main())