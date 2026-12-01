"""Builds the sidebar refinement comparison sheet against the target reference.

WHAT this produces and WHY: the refinement is a set of geometry decisions (row pitch, row columns,
group header, floating selected item, brand block, footer) that have to be read against the target
screenshot. This renders one sheet with the target's sidebar, the same sidebar with the IMPLEMENTED
boxes drawn over it, the metric table and the measured target centres, so a mismatch is visible as a
number and as a box that does not land where the reference's own ink does.

Output: dist/sidebar-refinement-spec.png
Run:    <bundled python> make_sidebar_spec.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
OUT = os.path.join(WORKSPACE, "dist", "sidebar-refinement-spec.png")

# Detected from the reference (reference pixels).
PANEL_LEFT, PANEL_TOP, PANEL_BOTTOM = 116, 78, 902
# The panel box detected by measure_reference.py keeps the drop shadow; the panel's own bottom edge is
# the last row of its fill, which is where the footer band ends.
PANEL_EDGE_BOTTOM = 862
SEAM_X = 397
# The reference's own scale: its rail is 228 content px wide across 281 reference px.
RAIL_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_W

BG = (13, 14, 20)
INK = (236, 234, 255)
DIM = (150, 158, 176)
KEY = (150, 200, 255)
ROW = (110, 220, 200)
HDR = (245, 200, 120)
FTR = (235, 110, 140)
ICON = (120, 190, 255)
PLATE = (200, 140, 255)

# Implemented values, mirrored from MainClickGuiWindow's sidebar block (content px).
IMPL = [
    ("SIDEBAR_WIDTH", 228, "expanded rail column"),
    ("SIDEBAR_COLLAPSED_WIDTH", 56, "folded rail column"),
    ("RAIL_ROW_X", 12, "row gutter, both sides"),
    ("SIDEBAR_ITEM_H", 38, "row box / hit box"),
    ("SIDEBAR_ITEM_STEP", 42, "row pitch"),
    ("SIDEBAR_GROUP1_TOP", 102, "MODULES header top (label y=112)"),
    ("RAIL_GROUP_HEADER_H", 20, "group header box"),
    ("RAIL_GROUP_LABEL_GAP", 9, "header -> first row"),
    ("RAIL_GROUP_GAP", 30, "last row -> next header"),
    ("RAIL_GROUP_RULE_OFFSET", 12.5, "header top -> its rule"),
    ("RAIL_ICON_CENTER_X", 38.9, "row icon column centre"),
    ("RAIL_ICON_SIZE", 24.0, "Tabler icon size"),
    ("RAIL_LABEL_X", 74.0, "row label origin"),
    ("RAIL_COUNT_CENTER_X", 190.0, "count column centre"),
    ("RAIL_PLATE_OVERHANG", 3.5, "plate beyond the row box"),
    ("FOOTER_HEIGHT", 64, "pinned profile footer"),
    ("FOOTER_AVATAR_SIZE", 37, "avatar box at x=14"),
    ("FOOTER_SHORTCUT_INSET", 21.0, "shortcut centre <- rail end"),
]

# Measured from the reference, in content px from the panel top.
TARGET_ROW_CENTRES = [150.1, 193.1, 235.3, 277.5, 372.4, 413.8, 454.8]
TARGET_HEADER_CENTRES = [112.0, 335.1]

ITEM_H, STEP, ROW_X, HDR_H, LABEL_GAP, GROUP_GAP, RULE_OFF = 38, 42, 12, 20, 9, 30, 12.5
ICON_CX, ICON_SIZE, LABEL_X, COUNT_CX, PLATE_OVER = 38.9, 24.0, 74.0, 190.0, 3.5
FOOTER_H, AVATAR_SIZE, AVATAR_X, SHORTCUT_INSET, SHORTCUT_STEP = 64, 37, 14.0, 21.0, 27.0


def impl_layout():
    """The rail as the code lays it out: (kind, label, y, h) in content px from the panel top."""
    boxes = []
    y = 102
    boxes.append(("header", "MODULES", y, HDR_H))
    y += HDR_H + LABEL_GAP
    for name in ("Modules", "Active", "Configs", "Keybinds"):
        boxes.append(("row", name, y, ITEM_H))
        y += STEP
    y += GROUP_GAP - (STEP - ITEM_H)
    boxes.append(("header", "GENERAL", y, HDR_H))
    y += HDR_H + LABEL_GAP
    for name in ("ClickGUI", "Blur & Glow", "Client Color"):
        boxes.append(("row", name, y, ITEM_H))
        y += STEP
    rail_bottom = y - (STEP - ITEM_H)
    return boxes, rail_bottom


def main() -> int:
    if not os.path.exists(REF):
        print(f"missing reference: {REF}")
        return 2

    src = Image.open(REF).convert("RGB")
    sidebar = src.crop((PANEL_LEFT, PANEL_TOP, SEAM_X, PANEL_BOTTOM))

    col_w = 430
    scale = col_w / float(sidebar.width)
    scaled = sidebar.resize((col_w, int(sidebar.height * scale)), Image.LANCZOS)

    pad = 22
    table_w = 470
    title_h = 30
    out_w = pad * 3 + col_w * 2 + table_w
    out_h = title_h + scaled.height + pad * 2
    sheet = Image.new("RGB", (out_w, out_h), BG)
    draw = ImageDraw.Draw(sheet)

    x1 = pad
    x2 = pad * 2 + col_w
    y1 = pad + title_h
    draw.text((x1, pad + 6), "TARGET  (reference screenshot, sidebar region)", fill=INK)
    draw.text((x2, pad + 6), "TARGET  +  implemented geometry", fill=INK)
    sheet.paste(scaled, (x1, y1))
    sheet.paste(scaled, (x2, y1))

    # The crop is PANEL_BOTTOM - PANEL_TOP REFERENCE px tall, and one content px is S reference px,
    # so a content y maps onto the sheet by the very same factor the x axis uses. (Getting this wrong
    # draws every box short of the ink it is supposed to be checked against, which is worse than no
    # overlay at all.)
    def to_sheet(content_y):
        return y1 + content_y / RAIL_W * col_w

    def to_sheet_x(content_x):
        return x2 + content_x / RAIL_W * col_w

    ov = ImageDraw.Draw(sheet, "RGBA")
    boxes, rail_bottom = impl_layout()
    for kind, name, by, bh in boxes:
        top, bottom = to_sheet(by), to_sheet(by + bh)
        colour = HDR if kind == "header" else ROW
        ov.rectangle([to_sheet_x(ROW_X), top, to_sheet_x(RAIL_W - ROW_X), bottom], outline=colour + (255,))
        if kind == "header":
            rule = to_sheet(by - RULE_OFF)
            ov.line([to_sheet_x(ROW_X), rule, to_sheet_x(RAIL_W - ROW_X), rule], fill=HDR + (255,), width=2)
            ov.text((to_sheet_x(ROW_X) + 4, top + 2), f"{name} y={by}", fill=colour + (255,))
        else:
            # The row's three columns, so the composition is checked and not just the rhythm.
            ov.rectangle(
                [to_sheet_x(ICON_CX - ICON_SIZE / 2.0), top + 2,
                 to_sheet_x(ICON_CX + ICON_SIZE / 2.0), bottom - 2], outline=ICON + (230,))
            ov.line([to_sheet_x(LABEL_X), top, to_sheet_x(LABEL_X), bottom], fill=(160, 255, 160, 220), width=2)
            ov.line([to_sheet_x(COUNT_CX), top, to_sheet_x(COUNT_CX), bottom], fill=(255, 210, 110, 200), width=2)
            ov.text((to_sheet_x(ROW_X) + 4, top + 2), f"{name} y={by}", fill=colour + (255,))

    # The floating selected plate around the first row (the only one the reference shows selected).
    plate_top = to_sheet(boxes[1][2] - PLATE_OVER)
    plate_bottom = to_sheet(boxes[1][2] - PLATE_OVER + ITEM_H + 2 * PLATE_OVER)
    ov.rectangle([to_sheet_x(ROW_X), plate_top, to_sheet_x(RAIL_W - ROW_X), plate_bottom], outline=PLATE + (255,), width=2)

    # Footer band: the rule, the avatar box and the two shortcuts. The panel's own bottom edge is well
    # above the crop's, because the crop keeps the drop shadow below the panel.
    content_bottom = (PANEL_EDGE_BOTTOM - PANEL_TOP) / S
    foot_top = to_sheet(content_bottom - FOOTER_H)
    ov.rectangle([to_sheet_x(ROW_X), foot_top, to_sheet_x(RAIL_W - ROW_X), to_sheet(content_bottom)], outline=FTR + (255,))
    avatar_top = to_sheet(content_bottom - FOOTER_H / 2.0 - AVATAR_SIZE / 2.0 + 2.5)
    avatar_bottom = to_sheet(content_bottom - FOOTER_H / 2.0 + AVATAR_SIZE / 2.0 + 2.5)
    ov.rectangle([to_sheet_x(AVATAR_X), avatar_top, to_sheet_x(AVATAR_X + AVATAR_SIZE), avatar_bottom], outline=(255, 150, 200, 255))
    for cx in (RAIL_W - SHORTCUT_INSET - SHORTCUT_STEP, RAIL_W - SHORTCUT_INSET):
        ov.line([to_sheet_x(cx), foot_top, to_sheet_x(cx), to_sheet(content_bottom)], fill=(255, 190, 120, 220), width=2)
    # The shared capsule the two shortcuts sit in (63 x 32.5, measured off the target's own chrome).
    pill_x = RAIL_W - SHORTCUT_INSET - SHORTCUT_STEP - 31.5
    pill_cy = content_bottom - FOOTER_H / 2.0 + 2.0
    ov.rounded_rectangle(
        [to_sheet_x(pill_x), to_sheet(pill_cy - 16.25), to_sheet_x(pill_x + 63.0), to_sheet(pill_cy + 16.25)],
        radius=8, outline=(150, 220, 255, 255), width=2,
    )

    # Measured target centres on the clean column, so the two rhythms can be compared by eye too.
    marks = ImageDraw.Draw(sheet, "RGBA")
    for c in TARGET_ROW_CENTRES:
        ty = to_sheet(c)
        marks.line([x1 + 2, ty, x1 + 18, ty], fill=ROW + (255,), width=2)
    for c in TARGET_HEADER_CENTRES:
        ty = to_sheet(c)
        marks.line([x1 + 2, ty, x1 + 18, ty], fill=HDR + (255,), width=2)

    # ---- metrics column ------------------------------------------------------------------------
    x3 = pad * 3 + col_w * 2
    yt = pad + 6
    draw.text((x3, yt), "IMPLEMENTED METRICS (content px)", fill=INK)
    yt += 18
    for name, value, note in IMPL:
        draw.text((x3, yt), name, fill=KEY)
        draw.text((x3 + 190, yt), f"{value:>6}", fill=(255, 255, 255))
        draw.text((x3 + 244, yt), note, fill=DIM)
        yt += 15

    yt += 10
    draw.text((x3, yt), "MEASURED AGAINST THE TARGET", fill=HDR)
    yt += 16
    lines = [
        "row centres      150.1 193.1 235.3 277.5   (impl 150 192 234 276)",
        "                 372.4 413.8 454.8         (impl 373 415 457)",
        "header centres   112.0 / 335.1              (impl 112 / 335)",
        "row pitch        42.2                       (impl 42)",
        "icon column      centre 38.9, ink 19.5 x 17 (impl 24px box)",
        "label column     x 74.6                    (impl 74)",
        "count column     centre 190                 (impl 190)",
        "selected plate   45 tall, 204.5 wide, spine 4px at its edge",
        "footer band      64 tall, rule at y 572, avatar 37 at x 14",
        "",
        "Worst residual: 2.2px on Client Color, from the reference's",
        "own 42.2/41.2 pitch drift that an integer step cannot follow.",
        "",
        f"rail bottom (content px): {rail_bottom}",
        "rail viewport 58..band: fits with room to spare, no scroll.",
    ]
    for i, line in enumerate(lines):
        draw.text((x3, yt + i * 14), line, fill=(190, 196, 214))

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.save(OUT)
    print(f"wrote {OUT}  ({sheet.width}x{sheet.height})")
    print(f"reference scale: {S:.4f} ref px per content px")
    return 0


if __name__ == "__main__":
    sys.exit(main())
