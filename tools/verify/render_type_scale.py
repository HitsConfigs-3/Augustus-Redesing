"""Type-scale match sheet: the reference's own ink beside our faces at the sizes the rail now uses.

WHY: the rail's geometry is verified numerically (SidebarLayoutProbe) and against the reference's
measured ink (dist/sidebar-refinement-spec.png), but neither says whether the TYPE is the right size.
The ClickGUI cannot be rendered headlessly, so this sheet isolates the one thing that can be checked
faithfully: the same strings, drawn with the same TTFs the client ships, at the sizes the rail passes
to InterFontUtil, compared with the reference's own ink over its own backdrop.

Method: every item is cropped out of the reference at 1 content px = SCALE sheet px, after converting
its measured content-px ink box back to reference px with the project's established S = 1.2325
ref px per content px (rail left 116, panel top 76.5). Our half renders the same string with
FreeType at size * SCALE on a flat patch of the reference's own rail material, so the only variable
left between the two halves is the type itself.

Run with the bundled Python (needs Pillow):
  python tools/verify/render_type_scale.py
"""

from PIL import Image, ImageDraw, ImageFont
import os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
REFERENCE = os.path.join(ROOT, "..", "Redesing Visual", "NuevaInterfazAugustus.png")
FONTS = os.path.join(ROOT, "src", "main", "resources", "assets", "augustus", "fonts")
OUT = os.path.join(ROOT, "..", "dist", "type-scale-match.png")

S = 1.2325          # reference px per content px
RAIL_LEFT = 116.0   # reference px
PANEL_TOP = 76.5    # reference px
SCALE = 3           # sheet px per content px

MEDIUM = os.path.join(FONTS, "inter-medium.ttf")
SEMIBOLD = os.path.join(FONTS, "inter-semibold.ttf")

BG = (21, 22, 34)
TEXT = (233, 230, 245)
MUTED = (150, 146, 172)

# (caption, string, face, size in content px, reference search window, ink threshold, colour, note)
ITEMS = [
    ("wordmark", "Augustus", SEMIBOLD, 17.0, (92.0, 14.0, 182.0, 48.0), 190, TEXT, ""),
    ("version", "BETA b4.23.3", MEDIUM, 11.0, (92.0, 48.0, 208.0, 68.0), 110, MUTED, "ref string is BETA RELEASE 2.8.0"),
    ("group header", "MODULES", MEDIUM, 11.4, (10.0, 102.0, 200.0, 124.0), 110, MUTED, "ref string is MODULES & CONFIG"),
    ("row label", "ClickGUI", MEDIUM, 13.4, (70.0, 358.0, 170.0, 388.0), 190, TEXT, ""),
    ("row label", "Client Color", MEDIUM, 13.4, (70.0, 442.0, 170.0, 470.0), 190, TEXT, ""),
    ("count", "248", MEDIUM, 12.25, (170.0, 140.0, 206.0, 162.0), 180, TEXT, ""),
    ("player name", "Player78", SEMIBOLD, 13.4, (56.0, 584.0, 128.0, 610.0), 150, TEXT, ""),
    ("status", "Augustus b4.23.3", MEDIUM, 11.2, (56.0, 608.0, 152.0, 630.0), 100, MUTED, "ref string is Augustus 2.8.0"),
]


def to_ref(cx, cy):
    return RAIL_LEFT + cx * S, PANEL_TOP + cy * S


def ink_window(ref, window, threshold):
    """Exact ink box of the reference text inside a generous content-px window."""
    px = ref.load()
    x0, y0 = to_ref(window[0], window[1])
    x1, y1 = to_ref(window[2], window[3])
    xmin = ymin = 10 ** 9
    xmax = ymax = -1
    for y in range(int(y0), min(int(y1), ref.height)):
        for x in range(int(x0), min(int(x1), ref.width)):
            r, g, b = px[x, y]
            if 0.299 * r + 0.587 * g + 0.114 * b >= threshold:
                xmin, xmax = min(xmin, x), max(xmax, x)
                ymin, ymax = min(ymin, y), max(ymax, y)
    if xmax < 0:
        return None
    return xmin, ymin, xmax + 1, ymax + 1


def ink_metrics(font_path, size, text):
    font = ImageFont.truetype(font_path, max(1, int(round(size * SCALE))))
    box = font.getbbox(text)
    return font, box


def main():
    ref = Image.open(REFERENCE).convert("RGB")
    pad = 10
    rows = []
    for caption, text, face, size, window, threshold, colour, note in ITEMS:
        ink = ink_window(ref, window, threshold)
        if ink is None:
            print("no ink found for", caption)
            continue
        crop = ref.crop(ink)
        crop = crop.resize((max(1, int(crop.width / S * SCALE)), max(1, int(crop.height / S * SCALE))), Image.LANCZOS)

        need_w = max(crop.width, int(size * SCALE * len(text) * 0.75)) + pad * 2
        need_h = max(crop.height, int(size * SCALE * 1.6)) + pad * 2
        ours = Image.new("RGB", (need_w, need_h), BG)
        draw = ImageDraw.Draw(ours)
        font, fbox = ink_metrics(face, size, text)
        draw.text((pad - fbox[0], pad - fbox[1] + 2), text, font=font, fill=colour)
        rows.append((caption, note, size, crop, ours))

    col_w = max(max(c.width for _, _, _, c, _ in rows), max(o.width for _, _, _, _, o in rows)) + pad
    row_h = [max(c.height, o.height) + 26 for _, _, _, c, o in rows]
    width = col_w * 2 + pad * 4
    height = sum(row_h) + 54
    sheet = Image.new("RGB", (width, height), (14, 14, 20))
    draw = ImageDraw.Draw(sheet)
    head = ImageFont.truetype(MEDIUM, 13)
    draw.text((pad, 14), "REFERENCE (measured ink, scaled to content px)", font=head, fill=(200, 196, 220))
    draw.text((col_w + pad * 2, 14), "OURS (same TTF, size now passed to the rail)", font=head, fill=(200, 196, 220))

    y = 44
    for (caption, note, size, crop, ours), h in zip(rows, row_h):
        label = "%s  %gpx" % (caption, size)
        if note:
            label += "   (" + note + ")"
        draw.text((pad, y - 4), label, font=head, fill=(140, 138, 160))
        sheet.paste(crop, (pad, y + 14))
        sheet.paste(ours, (col_w + pad * 2, y + 14))
        y += h
    sheet.save(OUT)
    print("wrote", OUT, sheet.size)


if __name__ == "__main__":
    main()