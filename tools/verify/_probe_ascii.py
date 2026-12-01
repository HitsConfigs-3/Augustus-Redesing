from PIL import Image
import sys

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def base(y0, y1, x0, x1):
    """approximate local background = 10th percentile of the region"""
    vals = sorted(L(px[x, y]) for y in range(y0, y1 + 1, 3) for x in range(x0, x1 + 1, 2))
    return vals[int(len(vals) * 0.12)]


def dump(x0, x1, y0, y1, b=None, step=1):
    if b is None:
        b = base(y0, y1, x0, x1)
    print("   baseline=%.1f  (region x%d..%d y%d..%d)" % (b, x0, x1, y0, y1))
    xs = list(range(x0, x1 + 1, step))
    print("      " + "".join(str((x // 100) % 10) for x in xs))
    print("      " + "".join(str((x // 10) % 10) for x in xs))
    print("      " + "".join(str(x % 10) for x in xs))
    for y in range(y0, y1 + 1):
        line = ""
        for x in xs:
            v = L(px[x, y]) - b
            if v > 120:
                line += "@"
            elif v > 60:
                line += "#"
            elif v > 25:
                line += "*"
            elif v > 10:
                line += "-"
            elif v > -8:
                line += " "
            else:
                line += ","
        print("%5d %s" % (y, line))


what = sys.argv[1] if len(sys.argv) > 1 else "footer"
if what == "footer":
    dump(125, 395, 780, 860)
elif what == "footerright":
    dump(300, 395, 795, 850)
elif what == "brand":
    dump(125, 395, 96, 175)
elif what == "hdr1":
    dump(125, 395, 200, 232)
elif what == "plate":
    dump(118, 250, 226, 296)
elif what == "plateR":
    dump(300, 395, 226, 296)
elif what == "row_active":
    dump(118, 395, 296, 338)
elif what == "row_cfg":
    dump(118, 395, 350, 386)
elif what == "hdr2":
    dump(125, 395, 476, 508)