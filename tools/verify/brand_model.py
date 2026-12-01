"""Verify the brand block by compositing our own pieces onto the reference and diffing."""
from PIL import Image, ImageDraw

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
OX, OY, S = 112.59, 75.94, 1.23424

# --- brand wash model, evaluated the same way the shader does it -------------------------------
import math
WASH = (65, 50, 144)          # #41328F, the accent scaled per channel
BASE_TOP = (35, 39, 61)
BASE_BOT = (26, 27, 43)

def base_at(y):
    t = max(0.0, min(1.0, y / 641.0))
    return tuple(BASE_TOP[i] + (BASE_BOT[i] - BASE_TOP[i]) * t for i in range(3))

def wash_at(x, y):
    u = math.exp(-abs(x / 178.0) ** 1.5 - abs(y / 46.0) ** 1.3)
    b = base_at(y)
    return tuple(int(round(b[i] + (WASH[i] - b[i]) * u)) for i in range(3))

out = T.copy()
px = out.load()
# repaint the whole rail strip (x 0..228, y 0..110) with base+wash, so we can compare against the
# reference in the one place the wash dominates
for cy in range(0, 110):
    iy = int(round(OY + cy * S))
    for cx in range(0, 229):
        ix = int(round(OX + cx * S))
        if 0 <= ix < out.width and 0 <= iy < out.height:
            px[ix, iy] = wash_at(cx, cy)

mark = Image.open(r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\OpenAugustus\src\main\resources\assets\augustus\branding\augustus-mark-reference.png").convert("RGBA")
mw = int(round(53.45 * S))
mh = int(round(52.64 * S))
mark = mark.resize((mw, mh), Image.LANCZOS)
mx = int(round(OX + 25.45 * S))
my = int(round(OY + 21.11 * S))
out.paste(mark, (mx, my), mark)

# side by side, 2x, brand area only
cx0, cy0, cx1, cy1 = 0, 0, 228, 105
box = (int(OX + cx0 * S), int(OY + cy0 * S), int(OX + cx1 * S), int(OY + cy1 * S))
a = T.crop(box)
b = out.crop(box)
z = 3
canvas = Image.new("RGB", (a.width * z * 2 + 12, a.height * z + 22), (0, 0, 0))
canvas.paste(a.resize((a.width * z, a.height * z), Image.NEAREST), (0, 22))
canvas.paste(b.resize((b.width * z, b.height * z), Image.NEAREST), (a.width * z + 12, 22))
d = ImageDraw.Draw(canvas)
d.text((2, 6), "REFERENCE", fill=(255, 255, 0))
d.text((a.width * z + 14, 6), "OUR MODEL (wash + extracted mark)", fill=(0, 255, 255))
canvas.save(r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\dist\brand-model.png")
print("wrote dist/brand-model.png", canvas.size)

# numeric check of the wash at the fitted checkpoints
for (cx, cy) in [(9, 6), (9, 9), (72, 8), (105, 8), (8, 36), (8, 90), (10, 45), (10, 60), (200, 5)]:
    ref = T.load()[int(round(OX + cx * S)), int(round(OY + cy * S))]
    print("  (%3d,%3d) ref %s  model %s" % (cx, cy, ref, wash_at(cx, cy)))