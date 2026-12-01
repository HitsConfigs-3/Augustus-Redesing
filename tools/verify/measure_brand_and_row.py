"""Measures the target's brand block and its selected-row box, in content pixels.

WHY these two specifically: the icon size and the caps-label cap height already match the target (see
measure_rail_rhythm.py), so the remaining differences between our rail and the target's are the brand
block's height and the vertical rhythm. Both are read here as bounding boxes of the two obvious visual
objects in the reference: the violet "A" mark, and the violet selected row.
"""

import os
import sys

from PIL import Image

WORKSPACE = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")

PANEL_LEFT, PANEL_TOP, PANEL_RIGHT, PANEL_BOTTOM = 116, 78, 1554, 902
SEAM_X = 397
SCALE = (SEAM_X - PANEL_LEFT) / 228.0            # reference px per content px


def content(box):
    l, t, r, b = box
    return ((l - PANEL_LEFT) / SCALE, (t - PANEL_TOP) / SCALE, (r - PANEL_LEFT) / SCALE, (b - PANEL_TOP) / SCALE)


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()
    print(f"scale: {SCALE:.4f} reference px per content px")

    # ---- the violet "A" mark ------------------------------------------------------------------
    # It is the only strongly saturated violet object in the top-left corner.
    l0, t0 = PANEL_LEFT, PANEL_TOP
    r1, b1 = PANEL_LEFT + int(120 * SCALE), PANEL_TOP + int(120 * SCALE)
    xs, ys = [], []
    for y in range(t0, b1):
        for x in range(l0, r1):
            r, g, b = px[x, y]
            if b > 120 and b - g > 40 and r - g > 0:
                xs.append(x)
                ys.append(y)
    if xs:
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
        cl, ct, cr, cb = content(box)
        print(f"\n'A' mark       content x {cl:6.1f} .. {cr:6.1f}   y {ct:6.1f} .. {cb:6.1f}"
              f"   -> {cr - cl:5.1f} x {cb - ct:5.1f} content px")
        print(f"               aspect {((cr - cl) / (cb - ct)) if (cb - ct) > 0 else 0:.3f}")

    # ---- the violet selected row --------------------------------------------------------------
    # Same signature, but in the body of the rail below the brand block and above the footer.
    xs, ys = [], []
    for y in range(PANEL_TOP + int(120 * SCALE), PANEL_TOP + int(400 * SCALE)):
        for x in range(PANEL_LEFT + int(4 * SCALE), SEAM_X - int(4 * SCALE)):
            r, g, b = px[x, y]
            if b > 90 and b - g > 35 and r >= 60:
                xs.append(x)
                ys.append(y)
    if xs:
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
        cl, ct, cr, cb = content(box)
        print(f"\nselected row   content x {cl:6.1f} .. {cr:6.1f}   y {ct:6.1f} .. {cb:6.1f}"
              f"   -> {cr - cl:5.1f} x {cb - ct:5.1f} content px")
        print(f"               inset from rail left: {cl:.1f}, right: {228 - cr:.1f}")

    # ---- caps-label baselines, re-read on the narrow caps column ------------------------------
    # The group labels start at the rail's leading inset; scan only their first ~60 content px.
    label_x = range(PANEL_LEFT + int(10 * SCALE), PANEL_LEFT + int(70 * SCALE))
    runs, run = [], None
    for y in range(PANEL_TOP, PANEL_BOTTOM):
        hits = sum(1 for x in label_x if sum(px[x, y]) >= 430)
        if hits >= 4:
            run = [y, y] if run is None else [run[0], y]
        else:
            if run is not None and 5 <= run[1] - run[0] <= 22:
                runs.append(tuple(run))
            run = None
    print("\ncaps/text runs in the rail's leading column (content px):")
    for a, b in runs:
        print(f"  y {(a - PANEL_TOP) / SCALE:6.1f} .. {(b - PANEL_TOP) / SCALE:6.1f}   height {(b - a) / SCALE:4.1f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
