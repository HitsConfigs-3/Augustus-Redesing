from PIL import Image

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def scan(y):
    return [(x, px[x, y], round(L(px[x, y]))) for x in range(386, 402)]


for y in (95, 110, 300, 470, 700, 830, 858):
    print("y=%d" % y)
    print("  " + "  ".join("%d:%s/%.0f" % (x, p, l) for x, p, l in scan(y)))

print()
print("transition: first x where lum drops below 32 scanning right from 380")
for y in range(95, 865, 10):
    xs = None
    for x in range(380, 410):
        if L(px[x, y]) < 32 and L(px[x + 1, y]) < 32:
            xs = x
            break
    print("  y=%3d  x_drop=%s" % (y, xs))