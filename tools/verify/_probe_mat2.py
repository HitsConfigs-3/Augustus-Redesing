from PIL import Image
import sys

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def mat(x0, x1, y0, y1, sx=1, sy=1):
    xs = list(range(x0, x1 + 1, sx))
    print("     " + "".join("%3d" % x for x in xs))
    for y in range(y0, y1 + 1, sy):
        print("%4d " % y + "".join("%3.f" % L(px[x, y]) for x in xs))


a = sys.argv[1]
if a == "btn":
    mat(310, 394, 800, 848, 2, 2)
elif a == "logo":
    mat(140, 212, 100, 170, 2, 2)
elif a == "wordmark":
    mat(200, 340, 112, 140, 2, 1)
elif a == "status":
    mat(186, 300, 826, 848, 2, 1)
elif a == "cfgcnt":
    mat(300, 394, 352, 384, 2, 2)
elif a == "actcnt":
    mat(330, 380, 300, 332, 1, 1)