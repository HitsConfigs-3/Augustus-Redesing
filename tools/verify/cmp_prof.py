"""Print the left-edge inset profile of a control so the corner radius can be fitted."""
from PIL import Image
import math

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
TO = (112.59, 75.94, 1.23424)


def profile(name, cx, cy, cw, ch, bgc=None):
    px = T.load()
    ix0 = int(round(TO[0] + cx * TO[2])); ix1 = int(round(TO[0] + (cx + cw) * TO[2]))
    iy0 = int(round(TO[1] + cy * TO[2])); iy1 = int(round(TO[1] + (cy + ch) * TO[2]))
    print(f"\n== {name} image x{ix0}..{ix1} y{iy0}..{iy1} ==")
    for y in range(iy0, iy1 + 1):
        # background from just left of the button
        b = px[ix0 - 5, y]
        row = []
        for x in range(ix0 - 3, ix1 + 4):
            c = px[x, y]
            d = sum(abs(c[i] - b[i]) for i in range(3)) / 3.0
            row.append(d)
        mx = max(row)
        if mx < 3:
            print("  y=%4d  flat (max d=%.1f)  bg=%s" % (y, mx, b))
            continue
        # first crossing over 45% of the plateau (skip the outer 6 px near the edge to avoid glow)
        thr = mx * 0.45
        idx = next((i for i, d in enumerate(row) if d > thr), None)
        edx = ix0 - 3 + idx if idx is not None else None
        print("  y=%4d  bg=%s  peak=%.1f  edgeX=%s  inset=%.2f cmp" % (
            y, b, mx, edx, ((edx - ix0) / TO[2]) if edx is not None else -99))


profile("target search", 774, 4, 264, 50)
