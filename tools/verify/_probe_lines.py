from PIL import Image

im = Image.open(r"Redesing Visual\NuevaInterfazAugustus.png").convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def hline(y, x0=115, x1=396):
    """print lum deltas of row y relative to rows y-4 and y+4"""
    out = []
    for x in range(x0, x1):
        v = L(px[x, y])
        up = (L(px[x, y - 4]) + L(px[x, y - 5])) / 2
        dn = (L(px[x, y + 4]) + L(px[x, y + 5])) / 2
        base = (up + dn) / 2
        out.append((x, v, v - base))
    return out


for y in (463, 464, 783, 804, 842, 863):
    d = hline(y)
    xs = [t for t in d if t[2] > 3]
    print("y=%d  n(elev>3)=%d  x range %s..%s  mean delta on-run=%.1f"
          % (y, len(xs), xs[0][0] if xs else '-', xs[-1][0] if xs else '-',
             sum(t[2] for t in xs) / len(xs) if xs else 0))
    if xs:
        print("   sample:", [(t[0], round(t[1]), round(t[2], 1)) for t in xs[::12]])
        # colour of run
        c = [px[t[0], y] for t in xs]
        print("   colors:", c[:6], "..." if len(c) > 6 else "", c[-3:])
print()
print("rows 775..815 at x=200 and x=360 (lum)")
for y in range(775, 816):
    print("  y=%d  x150=%s x200=%s x300=%s x360=%s x390=%s" %
          (y, px[150, y], px[200, y], px[300, y], px[360, y], px[390, y]))
print()
print("rows 455..472 at x=200, x=360")
for y in range(455, 473):
    print("  y=%d  x150=%s x200=%s x300=%s x360=%s x390=%s" %
          (y, px[150, y], px[200, y], px[300, y], px[360, y], px[390, y]))