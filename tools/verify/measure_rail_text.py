"""Reads the target rail's row and header positions from the reference's text columns.

WHY two separate columns: caps group labels start at the rail's leading inset and are wider than any
row label, while row labels start after the icon. Scanning them together conflates icons, labels and
caps captions, which is what made the first pass of this measurement ambiguous. Scanning the label
column (x 52..190) and the caps column (x 8..46) separately separates them cleanly.
"""

import os
import sys

from PIL import Image

WORKSPACE = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")

PL, PT, PR, PB = 116, 78, 1554, 902
SEAM = 397
S = (SEAM - PL) / 228.0


def text_bands(px, x0c, x1c, thr, minh=3.0, maxh=28.0, need=3):
    xr = range(PL + int(x0c * S), PL + int(x1c * S))
    bands, run = [], None
    for y in range(PT, PB):
        hits = sum(1 for x in xr if sum(px[x, y]) >= thr)
        if hits >= need:
            run = [y, y] if run is None else [run[0], y]
        else:
            if run is not None and minh <= (run[1] - run[0]) / S <= maxh:
                bands.append(((run[0] - PT) / S, (run[1] - PT) / S))
            run = None
    return bands


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()
    print(f"scale: {S:.4f} reference px per content px\n")

    print("=== row-label column (content x 52..190) ===")
    labels = text_bands(px, 52, 190, 430)
    centres = []
    for a, b in labels:
        c = (a + b) / 2.0
        centres.append(c)
        print(f"  y {a:6.1f} .. {b:6.1f}   h {b - a:5.1f}   centre {c:6.1f}")
    if len(centres) > 1:
        print("  deltas:", [round(centres[i + 1] - centres[i], 1) for i in range(len(centres) - 1)])

    print("\n=== caps caption column (content x 8..46) ===")
    caps = text_bands(px, 8, 46, 400, minh=3.0, maxh=14.0, need=2)
    for a, b in caps:
        print(f"  y {a:6.1f} .. {b:6.1f}   h {b - a:5.1f}   centre {(a + b) / 2.0:6.1f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
