"""Measure corner radii of wells/plates in either image from its bounding box."""
import sys
from PIL import Image

def load(p):
    return Image.open(p).convert("RGB")


def bbox_of(pred, px, x0, x1, y0, y1):
    xs, ys = [], []
    for y in range(y0, y1):
        for x in range(x0, x1):
            if pred(px[x, y]):
                xs.append(x); ys.append(y)
    if not xs:
        return None
    return min(xs), min(ys), max(xs), max(ys)


def radius(pred, px, box, edge="left"):
    x0, y0, x1, y1 = box
    lefts = {}
    for y in range(y0, y1 + 1):
        row = [x for x in range(x0 - 3, x1 + 4) if pred(px[x, y])]
        if row:
            lefts[y] = (min(row), max(row))
    if not lefts:
        return None
    flat_min = min(v[0] for v in lefts.values())
    flat_max = max(v[1] for v in lefts.values())
    # first y (from top) whose left edge is within 0.5px of the flat minimum
    for y in range(y0, y1 + 1):
        if y in lefts and lefts[y][0] <= flat_min + 0.5:
            return y - y0
    return None


def radius_right(pred, px, box):
    x0, y0, x1, y1 = box
    rights = {}
    for y in range(y0, y1 + 1):
        row = [x for x in range(x0 - 3, x1 + 4) if pred(px[x, y])]
        if row:
            rights[y] = max(row)
    flat = max(rights.values())
    for y in range(y0, y1 + 1):
        if y in rights and rights[y] >= flat - 0.5:
            return y - y0
    return None


T = load(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png")
tp = T.load()
N = load(r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png")
np_ = N.load()

TO = (112.59, 75.94, 1.23424)
NO = (289.0, 133.0, 1298.0 / 1173.0)


def T_img(cx, cy):
    return int(round(TO[0] + cx * TO[2])), int(round(TO[1] + cy * TO[2]))


def N_img(cx, cy):
    return int(round(NO[0] + cx * NO[2])), int(round(NO[1] + cy * NO[2]))


def report(name, cx, cy, cw, ch, pred, img, px, o, s):
    ix0, iy0 = int(round(o[0] + cx * s)), int(round(o[1] + cy * s))
    ix1, iy1 = int(round(o[0] + (cx + cw) * s)), int(round(o[1] + (cy + ch) * s))
    box = bbox_of(pred, px, ix0, ix1, iy0, iy1)
    if box is None:
        print(name, "no ink")
        return
    x0, y0, x1, y1 = box
    rl = radius(pred, px, box, "left")
    rr = radius_right(pred, px, box)
    h = y1 - y0 + 1
    print(f"{name}: img box x{x0}..{x1} y{y0}..{y1}  content w={(x1-x0+1)/s:.2f} h={h/s:.2f} "
          f"x={(x0-o[0])/s:.2f} y={(y0-o[1])/s:.2f}  rL={rl/s if rl is not None else None:.2f} "
          f"rR={rr/s if rr is not None else None:.2f}  pillR={h/s/2:.2f}")


# search well: lighter fill than the header bg
def brighter_than(th):
    return lambda c: (c[0] + c[1] + c[2]) / 3.0 > th


print("=== TARGET (S=%.4f) ===" % TO[2])
report("search", 770, 4, 290, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, T, tp, TO, TO[2])
report("winctl", 1035, 4, 145, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, T, tp, TO, TO[2])
report("arrowwell", 225, 4, 100, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, T, tp, TO, TO[2])
print("=== NOW (S=%.4f) ===" % NO[2])
report("search", 770, 4, 290, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, N, np_, NO, NO[2])
report("winctl", 1035, 4, 145, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, N, np_, NO, NO[2])
report("arrowwell", 225, 4, 100, 52, lambda c: c[2] > 52 and c[2] > c[0] + 12, N, np_, NO, NO[2])
