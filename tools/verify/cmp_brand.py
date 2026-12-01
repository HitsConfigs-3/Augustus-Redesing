"""Analyse the A mark: target ink box + facet colours, and the source asset's luminance map."""
from PIL import Image

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
tp = T.load()
TO = (112.59, 75.94, 1.23424)

# brand area in target image px
x0 = int(TO[0] + 8 * TO[2]); y0 = int(TO[1] + 8 * TO[2])
x1 = int(TO[0] + 90 * TO[2]); y1 = int(TO[1] + 80 * TO[2])
print("target brand region image px", x0, y0, x1, y1)

xs, ys, cols = [], [], []
for y in range(y0, y1):
    for x in range(x0, x1):
        r, g, b = tp[x, y]
        # violet: blue high, red mid, green low
        if b > 90 and b > g + 40 and r > g + 10:
            xs.append(x); ys.append(y); cols.append((r, g, b))
print("mark ink bbox image", min(xs), min(ys), max(xs), max(ys))
print("content bbox x %.2f..%.2f  y %.2f..%.2f  w=%.2f h=%.2f" % (
    (min(xs) - TO[0]) / TO[2], (max(xs) - TO[0]) / TO[2],
    (min(ys) - TO[1]) / TO[2], (max(ys) - TO[1]) / TO[2],
    (max(xs) - min(xs) + 1) / TO[2], (max(ys) - min(ys) + 1) / TO[2]))
print("mean colour", tuple(round(sum(c[i] for c in cols) / len(cols)) for i in range(3)))

# column profile: for each content column, the ink's vertical extent + mean colour
print("\ncolumn profile (content x -> count, top y, bottom y, mean rgb)")
for cx in range(8, 90, 4):
    x = int(round(TO[0] + cx * TO[2]))
    yy = []
    cc = []
    for y in range(y0, y1):
        r, g, b = tp[x, y]
        if b > 90 and b > g + 40 and r > g + 10:
            yy.append(y); cc.append((r, g, b))
    if yy:
        print("  x=%3d n=%2d  y %.1f..%.1f  rgb %s" % (
            cx, len(yy), (min(yy) - TO[1]) / TO[2], (max(yy) - TO[1]) / TO[2],
            tuple(round(sum(c[i] for c in cc) / len(cc)) for i in range(3))))

# row profile
print("\nrow profile (content y -> count, left x, right x, mean rgb)")
for cy in range(10, 80, 4):
    y = int(round(TO[1] + cy * TO[2]))
    xx = []
    cc = []
    for x in range(x0, x1):
        r, g, b = tp[x, y]
        if b > 90 and b > g + 40 and r > g + 10:
            xx.append(x); cc.append((r, g, b))
    if xx:
        print("  y=%3d n=%2d  x %.1f..%.1f  rgb %s" % (
            cy, len(xx), (min(xx) - TO[0]) / TO[2], (max(xx) - TO[0]) / TO[2],
            tuple(round(sum(c[i] for c in cc) / len(cc)) for i in range(3))))

# source asset luminance map
A = Image.open(r"C:\Users\Jose Daniel\Desktop\Augustus Redesing\OpenAugustus\src\main\resources\assets\augustus\branding\augustus-mark.png").convert("RGBA")
ap = A.load()
lums = []
for y in range(A.height):
    for x in range(A.width):
        r, g, b, a = ap[x, y]
        if a > 8:
            lums.append((0.2126 * r + 0.7152 * g + 0.0722 * b, a))
lums.sort()
m = len(lums)
print("\nasset: %d covered px, lum p05=%.0f p25=%.0f p50=%.0f p75=%.0f p95=%.0f max=%.0f" % (
    m, lums[m // 20][0], lums[m // 4][0], lums[m // 2][0], lums[3 * m // 4][0],
    lums[19 * m // 20][0], lums[-1][0]))
