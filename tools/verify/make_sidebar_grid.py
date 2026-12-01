"""Renders 4x crops of the target sidebar with a content-px grid, so the horizontal composition can be
read exactly instead of inferred from windowed scans.

WHAT and WHY: the scan windows in measure_sidebar_detail*.py narrowed the numbers but several bounds
were set by the window rather than by ink. This draws the target at exactly 4 content px per pixel with
a labelled 10-content-px grid, for the header, the active row, two idle rows and the footer, beside the
implemented anchor positions. Numbers are then read off the grid and confirmed by the scans.

Output: dist/sidebar-detail-grid.png
Run:    <bundled python> make_sidebar_grid.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
OUT = os.path.join(WORKSPACE, "dist", "sidebar-detail-grid.png")

PANEL_LEFT, PANEL_TOP = 116, 78
SEAM_X = 397
RAIL_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_W            # ref px per content px
Z = 4.0                                       # sheet px per content px


def main() -> int:
    if not os.path.exists(REF):
        print(f"missing reference: {REF}")
        return 2
    img = Image.open(REF).convert("RGB")

    bands = [
        ("brand header",         0.0, 58.0),
        ("active row (Modules)", 120.0, 180.0),
        ("idle rows (Configs/Keybinds)", 210.0, 300.0),
        ("general header + rows", 300.0, 400.0),
        ("footer", 560.0, 668.0),
    ]
    w = int(RAIL_W * Z)
    gap = 26
    head = 22
    height = sum(int((b - a) * Z) + head + gap for _, a, b in bands) + gap
    sheet = Image.new("RGB", (w + 96, height), (10, 11, 16))
    d = ImageDraw.Draw(sheet)

    y = gap
    for title, cy0, cy1 in bands:
        d.text((10, y), f"{title}   (content y {cy0:.0f} .. {cy1:.0f})", fill=(236, 234, 255))
        y += head
        crop = img.crop((PANEL_LEFT, int(PANEL_TOP + cy0 * S), SEAM_X, int(PANEL_TOP + cy1 * S)))
        zoom = crop.resize((w, int(crop.height / S * Z)), Image.LANCZOS)
        sheet.paste(zoom, (82, y))
        ov = ImageDraw.Draw(sheet, "RGBA")
        # vertical grid every 10 content px
        for cx in range(0, 230, 10):
            x = 82 + cx * Z
            major = cx % 50 == 0
            ov.line([x, y, x, y + zoom.height], fill=(255, 255, 255, 70 if major else 34))
            if major:
                d.text((x + 2, y - 12), str(cx), fill=(150, 200, 255))
        # horizontal grid every 10 content px, labelled with absolute content y
        for k in range(int(cy0) // 10 * 10, int(cy1) + 10, 10):
            yy = y + (k - cy0) * Z
            if yy < y or yy > y + zoom.height:
                continue
            ov.line([82, yy, 82 + w, yy], fill=(255, 255, 255, 60))
            d.text((40, yy - 6), str(k), fill=(245, 200, 120))
        d.text((82 + w + 6, y + 4), "impl anchors", fill=(200, 206, 224))
        for label, cx in (("rowX", 12.0), ("icon c", 27.0), ("label", 40.0),
                          ("row right", 216.0), ("plate right", 213.4)):
            x = 82 + cx * Z
            col = (255, 120, 120) if "right" not in label else (255, 200, 100)
            ov.line([x, y, x, y + zoom.height], fill=col + (200,))
            d.text((82 + w + 6, y + 18 + 13 * (("rowX", "icon c", "label", "row right", "plate right").index(label))),
                   label, fill=col)
        y += zoom.height + gap

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.save(OUT)
    print(f"wrote {OUT}  ({sheet.width}x{sheet.height})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
