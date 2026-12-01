"""Second pass: the target sidebar's unresolved numbers, with strict colour classifiers.

WHAT and WHY: the first pass established the vertical rhythm and the rail's colours, but several
horizontal numbers were still clipped by the scan windows it guessed. This pass scans full bands and
classifies by colour (saturated plate violet vs the pale count chip vs idle ink) so each element's box
is measured without a window doing the work. Everything is printed in content px, the rail being 228
content px / 281 reference px wide.

Output: stdout report + dist/sidebar-detail-zoom.png
Run:    <bundled python> measure_sidebar_detail2.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")

PANEL_LEFT, PANEL_TOP, PANEL_RIGHT, PANEL_BOTTOM = 116, 78, 1554, 902
SEAM_X = 397
RAIL_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_W

ROW_CENTRES = [150.1, 193.1, 235.3, 277.5, 372.4, 413.8, 454.8]

img = Image.open(REF).convert("RGB") if os.path.exists(REF) else None
if img is None:
    print(f"missing reference: {REF}")
    sys.exit(2)


def px(cx, cy):
    return img.getpixel((int(PANEL_LEFT + cx * S), int(PANEL_TOP + cy * S)))


def x_span(pred, cy0, cy1, cx0=0.0, cx1=RAIL_W, min_col=1):
    """Column span where at least min_col pixels in the y band satisfy pred."""
    good = []
    for x in range(int(PANEL_LEFT + cx0 * S), int(PANEL_LEFT + cx1 * S)):
        n = 0
        for y in range(int(PANEL_TOP + cy0 * S), int(PANEL_TOP + cy1 * S)):
            if pred(img.getpixel((x, y))):
                n += 1
        if n >= min_col:
            good.append(x)
    if not good:
        return None
    return ((good[0] - PANEL_LEFT) / S, (good[-1] + 1 - PANEL_LEFT) / S)


def y_span(pred, cx0, cx1, cy0, cy1, min_row=1):
    good = []
    for y in range(int(PANEL_TOP + cy0 * S), int(PANEL_TOP + cy1 * S)):
        n = 0
        for x in range(int(PANEL_LEFT + cx0 * S), int(PANEL_LEFT + cx1 * S)):
            if pred(img.getpixel((x, y))):
                n += 1
        if n >= min_row:
            good.append(y)
    if not good:
        return None
    return ((good[0] - PANEL_TOP) / S, (good[-1] + 1 - PANEL_TOP) / S)


def line(tag, sx, sy=None):
    if sx is None:
        print(f"  {tag:26s} -")
        return None
    out = f"  {tag:26s} x {sx[0]:6.1f}..{sx[1]:6.1f} (w {sx[1] - sx[0]:5.1f}, centre {(sx[0] + sx[1]) / 2:6.1f})"
    if sy:
        out += f"   y {sy[0]:6.1f}..{sy[1]:6.1f} (h {sy[1] - sy[0]:5.1f})"
    print(out)
    return sx


# saturated plate violet: strong blue over green, and not the pale chip
plate = lambda p: p[2] - p[1] > 40 and p[0] < 170 and p[2] > 90          # noqa: E731
# pale count chip / its text
chip = lambda p: p[0] > 150 and p[1] > 130 and p[2] > 170               # noqa: E731
# any ink that is not the idle rail background (25,28,52)
idle_bg = px(200.0, 250.0)
ink = lambda p: (abs(p[0] - idle_bg[0]) > 22 or abs(p[1] - idle_bg[1]) > 22  # noqa: E731
                 or abs(p[2] - idle_bg[2]) > 22)

print("--- active item plate (row 1, saturated violet) ---")
line("plate", x_span(plate, 128, 172), y_span(plate, 60, 210, 120, 180))
line("plate spine (bright violet)", x_span(lambda p: p[2] > 200 and p[0] > 140 and p[1] < 140, 130, 170, 0, 40, 2))
line("count chip (pale lilac)", x_span(chip, 136, 165, 150, RAIL_W, 2),
     y_span(chip, 150, RAIL_W, 136, 166, 2))
print(f"  plate fill at (60,150.1) rgb{px(60.0, 150.1)}")
print(f"  plate fill at (100,150.1) rgb{px(100.0, 150.1)}")
print(f"  plate fill at (128,150.1) rgb{px(128.0, 150.1)}")
print(f"  plate fill at (150,140) rgb{px(150.0, 140.0)}")

print("\n--- rows: icon and label columns, scanned clean (rows 2..7) ---")
for i, c in enumerate(ROW_CENTRES[1:], start=2):
    icon = x_span(ink, c - 9.5, c + 9.5, 18.0, 70.0)
    lab = x_span(ink, c - 9.5, c + 9.5, 56.0, 175.0)
    laby = y_span(ink, 60.0, 170.0, c - 12, c + 12)
    if icon:
        print(f"  row {i} centre {c:6.1f}: icon x {icon[0]:5.1f}..{icon[1]:5.1f}"
              f" (w {icon[1] - icon[0]:4.1f}, centre {(icon[0] + icon[1]) / 2:5.1f})")
    if lab:
        print(f"                       label x {lab[0]:5.1f}..{lab[1]:5.1f}"
              f"   y {laby[0]:6.1f}..{laby[1]:6.1f} (cap {laby[1] - laby[0]:4.1f})")

print("\n--- row 1 (inside the plate): icon, label, count ---")
line("icon+label ink", x_span(lambda p: p[0] > 190 and p[1] > 185, 141, 160, 0, RAIL_W, 1))
line("count text", x_span(lambda p: p[0] > 150 and p[1] > 140 and p[2] > 175, 143, 158, 150, RAIL_W, 2))

print("\n--- footer ---")
line("footer separator", x_span(lambda p: p[0] > idle_bg[0] + 10, 570, 574, 0, RAIL_W, 1),
     y_span(lambda p: p[0] > idle_bg[0] + 10, 30, 200, 540, 600, 60))
line("avatar ink", x_span(ink, 590, 668, 0, 60, 3), y_span(ink, 4, 52, 580, 668, 3))
line("name text", x_span(ink, 596, 626, 56, 175, 2), y_span(ink, 60, 170, 590, 632, 2))
line("status text", x_span(ink, 632, 664, 30, 175, 2), y_span(ink, 60, 170, 630, 668, 2))
line("button wells", x_span(ink, 600, 660, 168, RAIL_W, 2))
for cx in (176.0, 180.0, 186.0, 196.0, 202.0, 208.0, 214.0):
    print(f"  footer column x={cx:5.1f} rgb{px(cx, 620.0)}")
line("gear ink", x_span(lambda p: p[0] > 90, 606, 648, 168, 200, 1))
line("exit ink", x_span(lambda p: p[0] > 90, 606, 648, 200, RAIL_W, 1))

print("\n--- group header rule above each header ---")
for c in (112.0, 335.1):
    sy = y_span(lambda p: p[0] > idle_bg[0] + 8, 20, 205, c - 30, c - 4, 80)
    line(f"rule before header @{c}", x_span(lambda p: p[0] > idle_bg[0] + 8, c - 24, c - 18, 0, RAIL_W, 1))
    if sy:
        print(f"     rule y {sy[0]:6.1f}..{sy[1]:6.1f}  (header centre {c})")
