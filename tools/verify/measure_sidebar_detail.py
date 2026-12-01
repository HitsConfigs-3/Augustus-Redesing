"""Measures the target sidebar's inner geometry so the implemented rail can be matched numerically.

WHAT and WHY: the rail's vertical rhythm already matches the measured row/header centres. What remains
is the horizontal composition - where the logo mark, wordmark, version line, row icon, row label, count
badge, footer avatar and the footer buttons actually sit inside the rail - plus the rail's own colours.
All bounds are converted from reference px to *content* px (1 content px = 1.2325 ref px, derived from
the rail's nominal 228 content px width) so the numbers can be pasted into MainClickGuiWindow directly.

Also renders dist/sidebar-detail-zoom.png: the target sidebar scaled to the implemented rail width with
the implemented anchor lines drawn over it.

Output: stdout report + dist/sidebar-detail-zoom.png
Run:    <bundled python> measure_sidebar_detail.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
ZOOM_OUT = os.path.join(WORKSPACE, "dist", "sidebar-detail-zoom.png")

PANEL_LEFT, PANEL_TOP, PANEL_RIGHT, PANEL_BOTTOM = 116, 78, 1554, 902
SEAM_X = 397
RAIL_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_W          # ref px per content px, identical on both axes

ROW_CENTRES = [150.1, 193.1, 235.3, 277.5, 372.4, 413.8, 454.8]
HEADER_CENTRES = [112.0, 335.1]


def rx(cx):
    """content x -> absolute reference x."""
    return PANEL_LEFT + cx * S


def ry(cy):
    """content y (from panel top) -> absolute reference y."""
    return PANEL_TOP + cy * S


def cx_of(ref_x):
    return (ref_x - PANEL_LEFT) / S


def cy_of(ref_y):
    return (ref_y - PANEL_TOP) / S


def is_ink(px, bg, tol=24):
    return (abs(px[0] - bg[0]) > tol or abs(px[1] - bg[1]) > tol or abs(px[2] - bg[2]) > tol)


def box(img, cx0, cx1, cy0, cy1, bg, min_hits=1):
    """Bounding box of ink inside a content-px window, returned in content px."""
    x0, x1 = int(rx(cx0)), int(rx(cx1))
    y0, y1 = int(ry(cy0)), int(ry(cy1))
    col_hits = {}
    xs, ys = [], []
    for x in range(x0, x1):
        n = 0
        for y in range(y0, y1):
            if is_ink(img.getpixel((x, y)), bg):
                n += 1
                ys.append(y)
        if n >= min_hits:
            col_hits[x] = n
            xs.append(x)
    if not xs:
        return None
    return (cx_of(min(xs)), cy_of(min(ys)), cx_of(max(xs) + 1), cy_of(max(ys) + 1))


def show(tag, b, extra=""):
    if b is None:
        print(f"  {tag:22s} -")
        return
    print(f"  {tag:22s} x {b[0]:6.1f}..{b[2]:6.1f} (w {b[2] - b[0]:5.1f}, centre {(b[0] + b[2]) / 2:6.1f})"
          f"   y {b[1]:6.1f}..{b[3]:6.1f} (h {b[3] - b[1]:5.1f}){extra}")


def main() -> int:
    if not os.path.exists(REF):
        print(f"missing reference: {REF}")
        return 2
    img = Image.open(REF).convert("RGB")

    print("--- rail colours ---")
    for name, (cx, cy) in {
        "rail bg top band": (200.0, 70.0),
        "rail bg mid gap": (200.0, 250.0),
        "rail bg lower": (200.0, 520.0),
        "content bg": (300.0, 520.0),
        "panel bg above rail": (40.0, 6.0),
        "idle row fill": (150.0, 235.0),
    }.items():
        print(f"  {name:22s} rgb{img.getpixel((int(rx(cx)), int(ry(cy))))}")

    bg = img.getpixel((int(rx(200.0)), int(ry(250.0))))

    print("\n--- brand header ---")
    show("mark", box(img, 2, 62, 4, 52, bg))
    show("wordmark", box(img, 62, 224, 4, 32, bg))
    show("version", box(img, 62, 224, 30, 52, bg))

    print("\n--- rows (icon / label / count column) ---")
    for i, c in enumerate(ROW_CENTRES):
        icon = box(img, 20, 62, c - 11, c + 11, bg)
        label = box(img, 48, 168, c - 11, c + 11, bg)
        count = box(img, 172, 226, c - 11, c + 11, bg)
        print(f"  row {i + 1} centre {c:6.1f}")
        show("    icon", icon)
        show("    label", label)
        show("    count", count)

    print("\n--- group headers ---")
    for c in HEADER_CENTRES:
        show("header label", box(img, 2, 224, c - 9, c + 9, bg))

    print("\n--- active item plate (purple mask) ---")


    def is_plate(px):
        return px[2] > 95 and px[2] - px[1] > 25 and px[0] < 215

    xs, ys = [], []
    for x in range(int(rx(0)), int(rx(RAIL_W))):
        for y in range(int(ry(105)), int(ry(200))):
            if is_plate(img.getpixel((x, y))):
                xs.append(x)
                ys.append(y)
    if xs:
        print(f"  plate x {cx_of(min(xs)):6.1f}..{cx_of(max(xs) + 1):6.1f}"
              f"  (w {cx_of(max(xs) + 1) - cx_of(min(xs)):.1f},"
              f" centre {(cx_of(min(xs)) + cx_of(max(xs) + 1)) / 2:.1f})"
              f"   y {cy_of(min(ys)):6.1f}..{cy_of(max(ys) + 1):6.1f}"
              f"  (h {cy_of(max(ys) + 1) - cy_of(min(ys)):.1f})")
    for tag, (cx, cy) in {
        "plate fill (icon side)": (24.0, 150.1),
        "plate fill (mid)": (100.0, 143.0),
        "plate fill (right)": (196.0, 150.1),
        "plate border left": (9.2, 150.1),
        "plate spine check": (10.0, 150.1),
        "count badge fill": (196.0, 150.1),
    }.items():
        print(f"  {tag:24s} rgb{img.getpixel((int(rx(cx)), int(ry(cy))))}")

    print("\n--- count badge chip (row 1, right side) ---")
    show("chip bright text", box(img, 168, 226, 140, 161, bg))
    # chip background: brighter than the plate fill around the count
    chip = box(img, 160, 228, 138, 163, img.getpixel((int(rx(120.0)), int(ry(150.1)))), 1)
    show("chip vs plate", chip)

    print("\n--- footer (scan of the lower band) ---")
    show("whole footer band", box(img, 0, RAIL_W, 560, 668, bg))
    show("avatar", box(img, 2, 55, 595, 665, bg))
    show("name", box(img, 55, 172, 595, 632, bg))
    show("status line", box(img, 55, 172, 632, 665, bg))
    show("settings button", box(img, 172, 200, 595, 668, bg))
    show("exit button", box(img, 200, 226, 595, 668, bg))
    for tag, (cx, cy) in {"avatar rgb": (16.0, 620.0), "button well rgb": (185.0, 620.0),
                          "footer bg rgb": (100.0, 580.0)}.items():
        print(f"  {tag:24s} rgb{img.getpixel((int(rx(cx)), int(ry(cy))))}")
    # locate the footer's own separator rule: the brightest horizontal line in the lower band
    best = None
    for y in range(int(ry(560)), int(ry(640))):
        score = sum(1 for x in range(int(rx(15)), int(rx(213)))
                    if img.getpixel((x, y))[0] > bg[0] + 12)
        if best is None or score > best[1]:
            best = (y, score)
    if best:
        print(f"  footer rule at content y {cy_of(best[0]):.1f}  (row score {best[1]}/{int(198 * S)})")

    # ---- zoom sheet --------------------------------------------------------------------------
    col_w = 480
    scale = col_w / float(SEAM_X - PANEL_LEFT)
    crop = img.crop((PANEL_LEFT, PANEL_TOP, SEAM_X, PANEL_BOTTOM))
    zoom = crop.resize((col_w, int(crop.height * scale)), Image.LANCZOS)
    sheet = Image.new("RGB", (col_w * 2 + 66, zoom.height + 44), (13, 14, 20))
    d = ImageDraw.Draw(sheet)
    d.text((22, 12), "TARGET sidebar (scaled to 228 content px wide)", fill=(236, 234, 255))
    d.text((col_w + 44, 12), "same + implemented anchors", fill=(236, 234, 255))
    sheet.paste(zoom, (22, 34))
    sheet.paste(zoom, (col_w + 44, 34))
    ov = ImageDraw.Draw(sheet, "RGBA")
    ty = lambda cy: 34 + cy * scale            # noqa: E731
    tx = lambda cx: col_w + 44 + cx * scale    # noqa: E731
    for cy in ROW_CENTRES:
        ov.line([tx(0), ty(cy), tx(RAIL_W), ty(cy)], fill=(110, 220, 200, 190))
    for cy in HEADER_CENTRES:
        ov.line([tx(0), ty(cy), tx(RAIL_W), ty(cy)], fill=(245, 200, 120, 220))
    for cx, col in ((12.0, (255, 120, 120)), (27.0, (120, 200, 255)), (38.5, (255, 255, 120)),
                    (204.0, (255, 120, 120)), (216.0, (255, 200, 100))):
        ov.line([tx(cx), 34, tx(cx), 34 + zoom.height], fill=col + (150,))
    os.makedirs(os.path.dirname(ZOOM_OUT), exist_ok=True)
    sheet.save(ZOOM_OUT)
    print(f"\nwrote {ZOOM_OUT}  ({sheet.width}x{sheet.height})")
    print(f"scale: 1 content px = {S:.4f} ref px")
    return 0


if __name__ == "__main__":
    sys.exit(main())
