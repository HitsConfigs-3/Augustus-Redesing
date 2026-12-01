"""Recompute the header / chip geometry the Java now produces and overlay it on the reference."""
from PIL import Image, ImageDraw

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
OX, OY, S = 112.59, 75.94, 1.23424

RAIL = 228.0
HEADER_LEAD_PAD = 7.0          # Math.round(6.8F)
HEADER_TRAIL_PAD = 10.0        # Math.round(9.9F)
WELL_Y, WELL_H = 12.8, 35.6
SIDE = 22.0                    # CONTENT_PADDING
CONTENT_TRAIL = 35.0
CAT_Y, CAT_H = 66.0, 34.0

boxes = {}
x0 = RAIL + HEADER_LEAD_PAD
boxes["arrow well"] = (x0, WELL_Y, 76.6, WELL_H)
boxes["back arrow"] = (x0 + 20.1 - 6.475, WELL_Y + WELL_H / 2 - 5.45, 12.95, 10.9)
boxes["fwd arrow"] = (x0 + 20.1 + 38.6 - 6.475, WELL_Y + WELL_H / 2 - 5.45, 12.95, 10.9)
boxes["title"] = (x0 + 76.6 + 17.6, WELL_Y + WELL_H / 2 - 7.3, 76.0, 14.6)
capX = 1173 - HEADER_TRAIL_PAD - 117
boxes["winctl well"] = (capX, WELL_Y, 117.0, WELL_H)
for name, cx in (("min", capX + 21), ("max", capX + 60), ("close", capX + 97)):
    boxes[name] = (cx - 6.2, WELL_Y + WELL_H / 2 - 6.2, 12.4, 12.4)
search_right = capX - 14
boxes["search"] = (search_right - 250, WELL_Y, 250.0, WELL_H)
boxes["view mode btn"] = (CONTENT_TRAIL_R if False else 1173 - CONTENT_TRAIL - 52, CAT_Y, 52.0, CAT_H)
boxes["all chip"] = (RAIL + SIDE, CAT_Y, 62.8, CAT_H)

out = T.copy()
d = ImageDraw.Draw(out)


def rect(b, colour, label):
    cx, cy, cw, ch = b
    x1, y1 = OX + cx * S, OY + cy * S
    x2, y2 = OX + (cx + cw) * S, OY + (cy + ch) * S
    d.rectangle([x1, y1, x2, y2], outline=colour, width=1)
    d.text((x1 + 2, y1 - 9), label, fill=colour)


palette = [(0, 255, 0), (255, 255, 0), (0, 255, 255), (255, 120, 255), (255, 160, 0), (120, 255, 120)]
for i, (name, b) in enumerate(boxes.items()):
    rect(b, palette[i % len(palette)], name)

out.save(r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\dist\header-check.png")
for name, b in boxes.items():
    print("%-16s x %7.2f..%7.2f  y %6.2f..%6.2f" % (name, b[0], b[0] + b[2], b[1], b[1] + b[3]))
print("saved dist/header-check.png")