"""One canvas where the TARGET screenshot's own pixels are drawn with OUR layout boxes on top.

WHAT and WHY: the goal is a 1:1 visual copy of the target, so every box this file knows about is a
box the client also draws. Putting the boxes over the target's own ink is the only way to see, per
element, whether the box landed on the reference chrome or beside it -- a table of numbers cannot
show a box that is 3 px high, but a box drawn over the target can.

The coordinates here are CONTENT pixels (the client's own units); the two helpers convert them into
the reference image's pixels through S, the reference's own scale (its rail is RAIL_W content px
across SEAM_X - PANEL_LEFT reference px). Change a constant here and the overlay moves; when the
overlay lands on the target's ink and the client draws the same constant, the two agree.

Output: dist/target-layout-boxes.png
Run:    python layout_target_boxes.py     (from OpenAugustus/tools/verify)
"""

import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
OUT = os.path.join(WORKSPACE, "dist", "target-layout-boxes.png")

# Detected from the reference (reference pixels), see measure_reference.py.
PANEL_LEFT, PANEL_TOP = 116, 78
SEAM_X = 397
RAIL_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_W

# Semantic colours: one hue per layer of the composition, reused on both canvases.
CLR_RAIL = (110, 220, 200)
CLR_HEADER = (245, 200, 120)
CLR_CHIP = (150, 200, 255)
CLR_CARD = (235, 110, 140)
CLR_FOOTER = (200, 140, 255)
CLR_TAIL = (255, 255, 255)


def sx(content_x):
    return PANEL_LEFT + content_x * S


def sy(content_y):
    return PANEL_TOP + content_y * S


class Canvas:
    """A drawing surface addressed in CONTENT pixels, backed by a scale factor."""

    def __init__(self, image):
        self.image = image
        self.draw = ImageDraw.Draw(image, "RGBA")

    def box(self, x, y, w, h, colour, width=2, label=None):
        self.draw.rectangle([sx(x), sy(y), sx(x + w), sy(y + h)], outline=colour + (255,), width=width)
        if label:
            self.draw.text((sx(x) + 3, sy(y) - 11), label, fill=colour + (255,))

    def vline(self, x, y0, y1, colour, width=2):
        self.draw.line([sx(x), sy(y0), sx(x), sy(y1)], fill=colour + (255,), width=width)

    def hline(self, y, x0, x1, colour, width=2):
        self.draw.line([sx(x0), sy(y), sx(x1), sy(y)], fill=colour + (255,), width=width)

    def cross(self, x, y, colour, size=5):
        self.draw.line([sx(x) - size, sy(y), sx(x) + size, sy(y)], fill=colour + (255,), width=2)
        self.draw.line([sx(x), sy(y) - size, sx(x), sy(y) + size], fill=colour + (255,), width=2)


# ---- the layout under verification, in CONTENT pixels -------------------------------------------
# Mirrors the constants in MainClickGuiWindow. Everything the client draws has a row here, so the
# overlay is also the checklist: an element with no row is an element nobody has located.
RAIL = {
    "SIDEBAR_WIDTH": 228.0,
    "HEADER_HEIGHT": 54.0,
    "BRAND_MARK_HEIGHT": 40.0,
    "BRAND_ROW_HEIGHT": 30.0,
    "RAIL_BRAND_X": 27.0,
    "RAIL_GROUP1_TOP": 102.0,
    "RAIL_GROUP_HEADER_H": 20.0,
    "SIDEBAR_ITEM_H": 38.0,
    "SIDEBAR_ITEM_STEP": 42.0,
    "RAIL_ROW_X": 12.0,
    "FOOTER_HEIGHT": 64.0,
}

PANEL_BOTTOM = 636.0
FOOTER_TOP = PANEL_BOTTOM - RAIL["FOOTER_HEIGHT"]


def main():
    image = Image.open(REF).convert("RGB")
    canvas = Canvas(image)

    canvas.vline(0.0, 0.0, PANEL_BOTTOM, CLR_RAIL, 2)
    canvas.vline(RAIL["SIDEBAR_WIDTH"], 0.0, PANEL_BOTTOM, CLR_RAIL, 2)
    canvas.hline(RAIL["HEADER_HEIGHT"], 0.0, RAIL["SIDEBAR_WIDTH"], CLR_HEADER, 2)
    canvas.hline(FOOTER_TOP, 0.0, RAIL["SIDEBAR_WIDTH"], CLR_FOOTER, 2)
    canvas.hline(PANEL_BOTTOM, 0.0, RAIL["SIDEBAR_WIDTH"], CLR_TAIL, 2)

    # Brand block.
    canvas.box(RAIL["RAIL_BRAND_X"], 22.0, RAIL["BRAND_MARK_HEIGHT"] * (94.0 / 70.0), RAIL["BRAND_MARK_HEIGHT"],
               CLR_TAIL, 2, "mark")
    canvas.box(95.0, 30.0, 95.0, 30.0, CLR_TAIL, 1, "wordmark")

    image.save(OUT)
    print("wrote", OUT, image.size)
    print("scale: %.5f ref px per content px   rail %.1f content px -> %.1f ref px"
          % (S, RAIL_W, SEAM_X - PANEL_LEFT))


if __name__ == "__main__":
    main()
