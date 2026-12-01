"""Locates the horizontal extents of the header and chip-row elements by thresholded runs.

WHY: the content column has ~8 header elements and 10 chips. Printing every column's mean would be
unreadable, so this collapses the profile into runs of "above background" columns, which gives the
element order and rough bounds that the precise measurement script then refines at sub-pixel level.

Output: stdout only.
Run:    python probe_runs.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")


def col_profile(px, x0, x1, y0, y1, ch=3):
    out = []
    for x in range(x0, x1):
        s = sum(sum(px[x, y]) for y in range(y0, y1)) / (3.0 * (y1 - y0))
        out.append((x, s))
    return out


def row_profile(px, x0, x1, y0, y1):
    out = []
    for y in range(y0, y1):
        s = sum(sum(px[x, y]) for x in range(x0, x1)) / (3.0 * (x1 - x0))
        out.append((y, s))
    return out


def runs(prof, thr, min_len=1):
    res, cur = [], None
    for pos, v in prof:
        if v > thr:
            if cur is None:
                cur = [pos, pos, v]
            else:
                cur[1] = pos
                cur[2] = max(cur[2], v)
        else:
            if cur is not None and cur[1] - cur[0] + 1 >= min_len:
                res.append(tuple(cur))
            cur = None
    if cur is not None and cur[1] - cur[0] + 1 >= min_len:
        res.append(tuple(cur))
    return res


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()

    bands = {
        "header row (y 96..140)": (96, 140, 400, 1560),
        "header row (y 100..132)": (100, 132, 400, 1560),
        "chips row (y 160..200)": (160, 200, 400, 1560),
        "chip text band (y 172..190)": (172, 190, 400, 1560),
    }
    for name, (y0, y1, x0, x1) in bands.items():
        prof = col_profile(px, x0, x1, y0, y1)
        base = sorted(v for _, v in prof)[len(prof) // 5]
        print(f"\n--- {name}: 20th pct bg {base:.2f} ---")
        for a, b, v in runs(prof, base + 2.0, 2):
            print(f"  x {a:4d}..{b:4d}  w {b - a + 1:4d}  peak {v:6.2f}")

    print("\n--- header row-profile at x 415..470 (back/forward arrows) ---")
    for y, v in row_profile(px, 415, 470, 90, 150):
        print(f"  y={y} {v:7.2f}")
    print("\n--- header row-profile at x 520..625 (title) ---")
    for y, v in row_profile(px, 520, 625, 90, 150):
        print(f"  y={y} {v:7.2f}")
    print("\n--- header row-profile at x 1085..1400 (search field) ---")
    for y, v in row_profile(px, 1085, 1400, 90, 165):
        print(f"  y={y} {v:7.2f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())