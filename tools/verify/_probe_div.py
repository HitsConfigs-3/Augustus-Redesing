from PIL import Image

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


print("lum matrix x=382..402")
print("      " + " ".join("%4d" % x for x in range(382, 403)))
for y in range(90, 870, 20):
    print("%4d  " % y + " ".join("%4.0f" % L(px[x, y]) for x in range(382, 403)))
print()
print("brightest column in 385..399 per y")
for y in range(90, 870, 20):
    vals = [L(px[x, y]) for x in range(385, 400)]
    i = vals.index(max(vals))
    print("  y=%4d  max x=%d lum=%.0f   vals=%s" % (y, 385 + i, max(vals), " ".join("%.0f" % v for v in vals)))