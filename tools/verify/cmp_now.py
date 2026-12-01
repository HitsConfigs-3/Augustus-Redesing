"""Locate the live-screenshot panel edges so 'now' can be compared to the target.

Usage: python cmp_now.py [path/now.png]
"""
import sys
from PIL import Image, ImageDraw

NOW = sys.argv[1] if len(sys.argv) > 1 else r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png"
im = Image.open(NOW).convert("RGB")
W, H = im.size
px = im.load()
print("size", W, H)


def row_scan(y):
    out = []
    prev = None
    for x in range(W):
        c = px[x, y]
        lum = sum(c) / 3.0
        if prev is None or abs(lum - prev) > 6:
            out.append((x, c))
        prev = lum
    return out


def col_scan(x):
    out = []
    prev = None
    for y in range(H):
        c = px[x, y]
        lum = sum(c) / 3.0
        if prev is None or abs(lum - prev) > 6:
            out.append((y, c))
        prev = lum
    return out


# horizontal scan through the middle of the panel body (below the chips)
for y in (300, 400, 500, 900):
    e = row_scan(y)
    print("row", y, e[:6], "...", e[-6:])

for x in (700, 1500, 1600):
    e = col_scan(x)
    print("col", x, e[:6], "...", e[-6:])
