"""First-pass probe of the target CONTENT area (header + chips + module list).

WHY: the content column has to be rebuilt from measured numbers, so before writing the precise
measurement script I need to know where the features actually are: the panel/seam edges, the content
background colours, and the vertical rhythm (header rule, chip row, card boundaries). Everything is
printed in reference pixels first; conversion to content px happens in measure_target_content.py.

Output: stdout only.
Run:    python probe_content.py   (from OpenAugustus/tools/verify)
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
    w, h = img.size
    print(f"image {w}x{h}")

    # --- panel box: scan a row deep inside the panel, and a column --------------
    def is_panel(x, y):
        r, g, b = px[x, y]
        return (r + g + b) < 260

    for probe_y in (90, 500, 880):
        xs = [x for x in range(w) if is_panel(x, probe_y)]
        if xs:
            print(f"row y={probe_y}: panel x {xs[0]}..{xs[-1]}")
    for probe_x in (200, 700, 1400):
        ys = [y for y in range(h) if is_panel(probe_x, y)]
        if ys:
            print(f"col x={probe_x}: panel y {ys[0]}..{ys[-1]}")

    print("\n--- left edge profile at y=500 ---")
    for x in range(110, 126):
        print(f"  x={x} {px[x, 500]}")
    print("--- seam profile at y=500 ---")
    for x in range(390, 406):
        print(f"  x={x} {px[x, 500]}")
    print("--- right edge profile at y=500 ---")
    for x in range(1545, 1560):
        print(f"  x={x} {px[x, 500]}")
    print("--- top edge profile at x=700 ---")
    for y in range(72, 88):
        print(f"  y={y} {px[700, y]}")
    print("--- bottom edge profile at x=700 ---")
    for y in range(895, 908):
        print(f"  y={y} {px[700, y]}")

    print("\n--- content bg samples ---")
    for (x, y) in [(410, 90), (410, 300), (410, 600), (410, 860), (1540, 300),
                   (1560, 300), (1580, 300), (760, 300), (760, 560), (760, 838)]:
        print(f"  ({x},{y}) {px[x, y]}")

    print("\n--- column of content bg down x=1545 / x=1550 ---")
    for y in range(90, 900, 50):
        print(f"  y={y}  x1545 {px[1545, y]}   x1550 {px[1550, y]}")

    print("\n--- horizontal luminance profile inside content (mean over x 405..1540) ---")
    for y in range(80, 900):
        s = sum(sum(px[x, y]) for x in range(405, 1540, 3))
        n = len(range(405, 1540, 3))
        print(f"  y={y:4d} mean {s / n:7.2f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())