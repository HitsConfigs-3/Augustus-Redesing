from PIL import Image
import sys

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def mask(x0, x1, y0, y1, thr):
    print("     " + "".join(str((x // 10) % 10) for x in range(x0, x1 + 1)))
    print("     " + "".join(str(x % 10) for x in range(x0, x1 + 1)))
    for y in range(y0, y1 + 1):
        print("%4d " % y + "".join("#" if L(px[x, y]) > thr else ("+" if L(px[x, y]) > thr * 0.55 else ".") for x in range(x0, x1 + 1)))


a = sys.argv[1]
if a == "cnt1":
    mask(326, 376, 250, 280, 110)
elif a == "cnt2":
    mask(330, 374, 300, 330, 110)
elif a == "cnt3":
    mask(330, 374, 352, 382, 110)
elif a == "icon1":
    mask(143, 190, 236, 290, 110)
elif a == "icon2":
    mask(143, 190, 340, 392, 110)
elif a == "label1":
    mask(200, 280, 240, 285, 110)
elif a == "brand":
    mask(130, 300, 98, 170, 90)
elif a == "beta":
    mask(130, 300, 138, 168, 70)
elif a == "footerL":
    mask(180, 290, 800, 850, 90)
elif a == "btn":
    mask(310, 390, 800, 848, 40)