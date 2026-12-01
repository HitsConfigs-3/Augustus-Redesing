"""Crop the same logical regions out of the target and the live screenshot, upscaled."""
import sys
from PIL import Image, ImageDraw

T = r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png"
N = r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png"

# target: origin (112.59, 75.94), S = 1.23424
TO = (112.59, 75.94)
TS = 1.23424
# now: measured
NO = (289.0, 133.0)
NS = 1298.0 / 1173.0

ti = Image.open(T).convert("RGB")
ni = Image.open(N).convert("RGB")


def crop(img, ox, oy, s, cx, cy, cw, ch, zoom):
    box = (int(round(ox + cx * s)), int(round(oy + cy * s)),
           int(round(ox + (cx + cw) * s)), int(round(oy + (cy + ch) * s)))
    c = img.crop(box)
    return c.resize((c.width * zoom, c.height * zoom), Image.NEAREST)


def pair(name, cx, cy, cw, ch, zoom=3):
    a = crop(ti, TO[0], TO[1], TS, cx, cy, cw, ch, zoom)
    b = crop(ni, NO[0], NO[1], NS, cx, cy, cw, ch, zoom)
    h = max(a.height, b.height)
    w = a.width + b.width + 12
    out = Image.new("RGB", (w, h + 20), (0, 0, 0))
    out.paste(a, (0, 20))
    out.paste(b, (a.width + 12, 20))
    d = ImageDraw.Draw(out)
    d.text((2, 4), "TARGET", fill=(255, 255, 0))
    d.text((a.width + 14, 4), "NOW", fill=(0, 255, 255))
    out.save(rf"C:\Users\Jose Daniel\Desktop\Augustus Redesing\dist\cmp-{name}.png")
    print(name, "target px", a.width // zoom, a.height // zoom, "now px", b.width // zoom, b.height // zoom)


# header controls: back/fwd well, title, view-mode chip, search, window controls
pair("header-left", 230, 4, 200, 52, 4)
pair("header-right", 770, 4, 400, 52, 3)
pair("brand", 10, 10, 200, 70, 4)
pair("chips", 240, 60, 300, 44, 3)
pair("card1", 245, 112, 900, 72, 1)
pair("card1r", 980, 112, 170, 72, 3)
pair("plate", 5, 120, 220, 55, 3)
pair("footer", 5, 570, 240, 70, 3)
