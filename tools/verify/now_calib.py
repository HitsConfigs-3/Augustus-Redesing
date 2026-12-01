"""Calibrate the live screenshot's origin and scale from features whose content position we know."""
from PIL import Image

im = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png").convert("RGB")
px = im.load()
W, H = im.size

# 1. panel top/bottom/left/right by luminance jumps at fixed columns/rows
def first_y(x, lo, hi, test):
    for y in range(lo, hi):
        if test(px[x, y]):
            return y
    return None


def violet(c):
    r, g, b = c
    return b > 90 and b > g + 40 and r > g + 10


# left/right edges at y=500
row = 500
L = None
for x in range(200, 400):
    if violet(px[x, row + 200]) or True:
        pass
# use the body colour (dark navy) instead
def dark(c):
    return sum(c) < 200

for x in range(280, 300):
    print("x", x, px[x, 500])
for x in range(1580, 1595):
    print("x", x, px[x, 500])
