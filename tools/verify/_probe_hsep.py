from PIL import Image

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


print("mean lum (x=330..378) per y  y=80..870  [clean right area]")
base = None
for y in range(80, 872):
    m = sum(L(px[x, y]) for x in range(330, 379)) / 49.0
    # compare with rows above/below
    print("%4d %6.2f" % (y, m), end="   ")
    if (y - 80) % 4 == 3:
        print()