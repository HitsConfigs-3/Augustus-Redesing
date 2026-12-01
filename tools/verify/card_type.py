"""Compare card typography: target vs the live screenshot."""
from PIL import Image

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
OX, OY, S = 112.59, 75.94, 1.23424
px = T.load()


def ink_rows(x0, x1, y0, y1, thresh=150):
    rows = []
    for y in range(y0, y1):
        n = 0
        for x in range(x0, x1):
            c = px[x, y]
            if c[0] + c[1] + c[2] > thresh * 3:
                n += 1
        if n:
            rows.append(y)
    return (min(rows), max(rows)) if rows else None


# target card 1: name ink around content y 127..145, x 264..360
c = lambda cx, cy: (int(round(OX + cx * S)), int(round(OY + cy * S)))
x0, y0 = c(264, 124)
x1, y1 = c(370, 150)
r = ink_rows(x0, x1, y0, y1)
print("target name ink rows", r, "-> cap %.2f content px" % ((r[1] - r[0] + 1) / S) if r else None)
print("target name ink content y %.2f..%.2f" % ((r[0] - OY) / S, (r[1] - OY) / S))

x0, y0 = c(264, 148)
x1, y1 = c(560, 168)
r2 = ink_rows(x0, x1, y0, y1, 110)
if r2:
    print("target desc ink content y %.2f..%.2f caps %.2f" % ((r2[0] - OY) / S, (r2[1] - OY) / S, (r2[1] - r2[0] + 1) / S))

# now: panel origin (289, 133), scale 1298/1173
N = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png").convert("RGB")
np_ = N.load()
NOX, NOY, NS = 289.0, 133.0, 1298.0 / 1173.0


def ink_rows_now(x0, x1, y0, y1, thresh=150):
    rows = []
    for y in range(y0, y1):
        n = 0
        for x in range(x0, x1):
            p = np_[x, y]
            if p[0] + p[1] + p[2] > thresh * 3:
                n += 1
        if n:
            rows.append(y)
    return (min(rows), max(rows)) if rows else None


def nc(cx, cy):
    return (int(round(NOX + cx * NS)), int(round(NOY + cy * NS)))


a, b = nc(264, 124)
d, e = nc(400, 152)
r3 = ink_rows_now(a, d, b, e)
if r3:
    print("now   name ink content y %.2f..%.2f caps %.2f" % ((r3[0] - NOY) / NS, (r3[1] - NOY) / NS, (r3[1] - r3[0] + 1) / NS))