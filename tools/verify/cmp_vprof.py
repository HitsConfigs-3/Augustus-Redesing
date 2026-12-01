"""Vertical extent of the header wells in the target by row-averaged colour."""
from PIL import Image

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
px = T.load()
TO = (112.59, 75.94, 1.23424)


def vprof(name, cx0, cx1, cy0, cy1):
    ix0 = int(round(TO[0] + cx0 * TO[2])); ix1 = int(round(TO[0] + cx1 * TO[2]))
    iy0 = int(round(TO[1] + cy0 * TO[2])); iy1 = int(round(TO[1] + cy1 * TO[2]))
    print(f"\n== {name}  content x {cx0}..{cx1} ==")
    for y in range(iy0, iy1 + 1):
        tot = [0.0, 0.0, 0.0]
        n = ix1 - ix0 + 1
        for x in range(ix0, ix1 + 1):
            c = px[x, y]
            for i in range(3):
                tot[i] += c[i]
        m = tuple(round(t / n) for t in tot)
        print("  y=%4d cy=%6.2f  mean %s" % (y, (y - TO[1]) / TO[2], m))


# a slice of the search field with no glyph or text: right of the placeholder text
vprof("search-empty-slice", 1000, 1020, 4, 56)
# arrow well: the vertical strip between the two arrows
vprof("arrowwell-gap", 270, 280, 4, 56)
# window controls: strip between the minimax and close glyphs
vprof("winctl-gap", 1105, 1115, 4, 56)
# plain panel background just left of the arrow well
vprof("bg-ref", 200, 220, 4, 56)
