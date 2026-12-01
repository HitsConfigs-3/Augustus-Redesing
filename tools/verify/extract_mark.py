"""Extract the reference's Augustus "A" mark into a clean, high-resolution RGBA texture.

The reference render is the only place the real artwork exists (the bundled augustus-mark.png is a
different drawing: it scores 0.73 silhouette IoU against the reference, and it is the asset being
drawn today, which is why the mark reads as "the design is gone"). The mark is a saturated violet on
a violet-tinted navy corner wash, and the two separate cleanly on purple excess (B - G): the mark sits
above 140 everywhere, the wash never exceeds ~95.
"""
from PIL import Image, ImageFilter

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
px = T.load()
OX, OY, S = 112.59, 75.94, 1.23424

# content-px box of the mark plus a small margin
cx0, cy0, cx1, cy1 = 27.07 - 2, 22.73 - 2, 77.30 + 2, 72.16 + 2
ix0 = int(round(OX + cx0 * S)); iy0 = int(round(OY + cy0 * S))
ix1 = int(round(OX + cx1 * S)); iy1 = int(round(OY + cy1 * S))
w = ix1 - ix0
h = iy1 - iy0
print("source crop image", (ix0, iy0, ix1, iy1), "size", w, h)

raw = [[px[ix0 + x, iy0 + y] for x in range(w)] for y in range(h)]
excess = [[raw[y][x][2] - raw[y][x][1] for x in range(w)] for y in range(h)]
mask = [[1.0 if excess[y][x] >= 132 else 0.0 for x in range(w)] for y in range(h)]
print("mask px", int(sum(sum(r) for r in mask)), "of", w * h)


def inside(y, x):
    return 0 <= y < h and 0 <= x < w and mask[y][x] > 0.5


# 3x3 median of the interior colour: the reference render dithers, so single pixels are noisy.
colour = [[list(raw[y][x]) for x in range(w)] for y in range(h)]
for y in range(h):
    for x in range(w):
        vals = [[], [], []]
        for dy in range(-1, 2):
            for dx in range(-1, 2):
                if inside(y + dy, x + dx):
                    c = raw[y + dy][x + dx]
                    vals[0].append(c[0]); vals[1].append(c[1]); vals[2].append(c[2])
        if vals[0]:
            colour[y][x] = [sorted(v)[len(v) // 2] for v in vals]

# Outside the mask, copy the nearest interior colour so the LANCZOS upscale has nothing to bleed in
# from the wash.
for _ in range(4):
    nxt = [[list(colour[y][x]) for x in range(w)] for y in range(h)]
    for y in range(h):
        for x in range(w):
            if mask[y][x] > 0.5:
                continue
            acc = [0, 0, 0]
            n = 0
            for dy in range(-1, 2):
                for dx in range(-1, 2):
                    if inside(y + dy, x + dx):
                        c = colour[y + dy][x + dx]
                        acc[0] += c[0]; acc[1] += c[1]; acc[2] += c[2]
                        n += 1
            if n:
                nxt[y][x] = [acc[0] // n, acc[1] // n, acc[2] // n]
    colour = nxt

am = Image.new("L", (w, h))
am.putdata([int(mask[y][x] * 255) for y in range(h) for x in range(w)])
am = am.filter(ImageFilter.GaussianBlur(0.62))

SCALE = 6
big = (w * SCALE, h * SCALE)
chan = []
for i in range(3):
    im = Image.new("L", (w, h))
    im.putdata([colour[y][x][i] for y in range(h) for x in range(w)])
    chan.append(im.resize(big, Image.LANCZOS))
am = am.resize(big, Image.LANCZOS)

out = Image.new("RGBA", big)
pixels = []
a_data = list(am.getdata())
for i in range(big[0] * big[1]):
    pixels.append((
        min(255, max(0, chan[0].getdata()[i])),
        min(255, max(0, chan[1].getdata()[i])),
        min(255, max(0, chan[2].getdata()[i])),
        min(255, max(0, a_data[i])),
    ))
out.putdata(pixels)
dest = r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\OpenAugustus\src\main\resources\assets\augustus\branding\augustus-mark-reference.png"
out.save(dest)
print("wrote", dest, out.size, "aspect %.4f" % (out.width / out.height))

prev = out.resize((big[0] // 4, big[1] // 4), Image.LANCZOS)
canvas = Image.new("RGB", (prev.width, prev.height), (30, 33, 60))
canvas.paste(prev, (0, 0), prev)
canvas.resize((prev.width * 2, prev.height * 2), Image.NEAREST).save(
    r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\dist\mark-extracted.png")

solid = [c for c in pixels if c[3] > 240]
print("mean RGB of the new file:",
      tuple(round(sum(c[i] for c in solid) / len(solid)) for i in range(3)), len(solid), "px")