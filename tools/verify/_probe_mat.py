from PIL import Image
import sys

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def mat(x0, x1, y0, y1):
    print("     " + "".join("%3d" % x for x in range(x0, x1 + 1)))
    for y in range(y0, y1 + 1):
        print("%4d " % y + "".join("%3.0f" % L(px[x, y]) for x in range(x0, x1 + 1)))


a = sys.argv[1]
if a == "cnt1":
    mat(328, 374, 250, 280)
elif a == "cnt2":
    mat(330, 374, 300, 330)
elif a == "cnt3":
    mat(330, 374, 352, 382)
elif a == "icon1":
    mat(145, 185, 240, 285)
elif a == "hdr1":
    mat(130, 300, 206, 226)