"""Probes the header's vertical structure and the search field / window-button boxes.

WHY: the header has no visible rule at first glance, so I need row profiles from columns that carry
nothing but background (right of the buttons is outside; between search field and title is empty) to
decide whether a separator line exists and where the search field's top/bottom edges are.

Output: stdout only.
Run:    python probe_header.py   (from OpenAugustus/tools/verify)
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

    def rowp(x0, x1, y0, y1, label, step=1):
        print(f"\n--- rows {label}  x {x0}..{x1} ---")
        line = []
        for y in range(y0, y1, step):
            m = sum(sum(px[x, y]) for x in range(x0, x1)) / (3.0 * (x1 - x0))
            line.append(f"{y}:{m:6.2f}")
            if len(line) == 6:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    def colp(x0, x1, y0, y1, label):
        print(f"\n--- cols {label}  y {y0}..{y1} ---")
        line = []
        for x in range(x0, x1):
            m = sum(sum(px[x, y]) for y in range(y0, y1)) / (3.0 * (y1 - y0))
            line.append(f"{x}:{m:6.2f}")
            if len(line) == 6:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    # plain background columns inside content: x 745..860 sits between title and search field? check
    rowp(1000, 1080, 80, 220, "plain bg left of search field")
    rowp(1420, 1470, 80, 160, "left of window buttons")
    # search field vertical extent
    rowp(1160, 1180, 88, 150, "inside search field (no text)")
    # search field horizontal extent: row through middle, left/right ends
    colp(1075, 1105, 105, 125, "search left end")
    colp(1380, 1415, 105, 125, "search right end / buttons start")
    colp(1420, 1560, 108, 122, "window buttons glyph row band")
    # header rule search
    rowp(1300, 1420, 150, 215, "plain bg under buttons")
    rowp(430, 520, 185, 215, "plain bg under arrows")
    return 0


if __name__ == "__main__":
    sys.exit(main())