"""Measure control corner radii by differencing against the panel background gradient."""
from PIL import Image

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
N = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png").convert("RGB")
TO = (112.59, 75.94, 1.23424)
NO = (289.0, 133.0, 1298.0 / 1173.0)


def analyse(img, o, s, name, cx, cy, cw, ch, thresh=5.0):
    px = img.load()
    ix0 = int(round(o[0] + cx * s)); ix1 = int(round(o[0] + (cx + cw) * s))
    iy0 = int(round(o[1] + cy * s)); iy1 = int(round(o[1] + (cy + ch) * s))
    # background reference: sample rows a few px above and below the band, per column
    up = {}
    dn = {}
    for x in range(ix0, ix1 + 1):
        up[x] = px[x, iy0 - 1]
        dn[x] = px[x, iy1 + 1]
    def bg(x, y):
        t = (y - iy0 + 1) / float(iy1 + 2 - iy0)
        return tuple(up[x][i] * (1 - t) + dn[x][i] * t for i in range(3))
    mask = {}
    for y in range(iy0, iy1 + 1):
        for x in range(ix0, ix1 + 1):
            c = px[x, y]; b = bg(x, y)
            if max(abs(c[i] - b[i]) for i in range(3)) > thresh:
                mask[(x, y)] = True
    if not mask:
        print(name, "no ink"); return
    ys = [k[1] for k in mask]
    ytop, ybot = min(ys), max(ys)
    # widest row defines the flat span
    rows = {}
    for (x, y) in mask:
        rows.setdefault(y, []).append(x)
    flat = max(rows[y][-1] - rows[y][0] for y in rows)
    flatrows = [y for y in rows if rows[y][-1] - rows[y][0] >= flat - 1]
    fy0, fy1 = min(flatrows), max(flatrows)
    h = (fy1 - fy0 + 1) / s
    w = (flat + 1) / s
    r_top = (fy0 - ytop) / s
    r_bot = (ybot - fy1) / s
    print(f"{name}: w={w:.2f} h={h:.2f}  (content x={(min(rows[fy0]) - o[0]) / s:.2f} "
          f"y={(ytop - o[1]) / s:.2f})  rTop={r_top:.2f} rBot={r_bot:.2f}  pillR={h / 2:.2f}")


print("--- TARGET S=%.4f ---" % TO[2])
for nm, box in [("arrowwell", (228, 4, 92, 50)), ("search", (774, 4, 264, 50)),
                ("winctl", (1039, 4, 130, 50)), ("chipAll", (250, 62, 74, 42)),
                ("chipLegit", (327, 62, 80, 42)), ("sliders", (897, 62, 58, 42))]:
    analyse(T, TO, TO[2], nm, *box)
print("--- NOW S=%.4f ---" % NO[2])
for nm, box in [("arrowwell", (228, 4, 92, 50)), ("search", (774, 4, 264, 50)),
                ("winctl", (1039, 4, 130, 50)), ("chipAll", (250, 62, 74, 42)),
                ("chipLegit", (327, 62, 80, 42)), ("sliders", (897, 62, 58, 42))]:
    analyse(N, NO, NO[2], nm, *box)
