"""Probes the chip row and card row on single scan lines (no text), to find plate edges.

WHY: the chip plates and module cards are subtle fills over the content background, so a whole-band
mean hides their edges. A single row that crosses the plate but no glyph shows the fill plateau
directly, and a single column inside a plate shows the plate's vertical extent.

Output: stdout only.
Run:    python probe_lines.py   (from OpenAugustus/tools/verify)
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

    def dump_row(y, x0, x1, label):
        print(f"\n--- row y={y} ({label}) x {x0}..{x1} ---")
        line = []
        for x in range(x0, x1):
            r, g, b = px[x, y]
            line.append(f"{x}:{r},{g},{b}")
            if len(line) == 5:
                print("  " + "  ".join(line))
                line = []
        if line:
            print("  " + "  ".join(line))

    def dump_col(x, y0, y1, label):
        print(f"\n--- col x={x} ({label}) y {y0}..{y1} ---")
        line = []
        for y in range(y0, y1):
            r, g, b = px[x, y]
            line.append(f"{y}:{r},{g},{b}")
            if len(line) == 5:
                print("  " + "  ".join(line))
                line = []
        if line:
            print("  " + "  ".join(line))

    dump_row(166, 405, 560, "chip top band, no glyphs")
    dump_row(196, 405, 560, "chip bottom band")
    dump_col(1060, 152, 210, "gap column between chips? vertical")
    dump_col(1480, 152, 210, "sliders-button column vertical")
    dump_row(215, 405, 560, "between chips and card 1")
    dump_col(1340, 205, 320, "card 1 fill column")
    dump_row(240, 420, 520, "inside card 1 left gutter")
    return 0


if __name__ == "__main__":
    sys.exit(main())