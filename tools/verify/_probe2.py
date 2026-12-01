"""Scratch probe 2: numeric ink run extraction in the sidebar."""
from PIL import Image

IMG = r"Redesing Visual\NuevaInterfazAugustus.png"
im = Image.open(IMG).convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def colmax(y0, y1, x0, x1):
    return [max(L(px[x, y]) for y in range(y0, y1 + 1)) for x in range(x0, x1)]


def runs(vals, x0, bg, minw=1):
    """Runs above midpoint between bg and the run's own peak."""
    out = []
    i = 0
    n = len(vals)
    thr0 = bg + 12
    while i < n:
        if vals[i] > thr0:
            j = i
            while j + 1 < n and vals[j + 1] > thr0:
                j += 1
            peak = max(vals[i:j + 1])
            half = (bg + peak) / 2.0
            # left subpixel
            a = i - 1
            if a >= 0 and vals[a] < half:
                xl = (a + (half - vals[a]) / (vals[i] - vals[a]))
            else:
                xl = i - 0.5
            b = j + 1
            if b < n and vals[b] < half:
                xr = (j + (half - vals[j]) / (vals[b] - vals[j]))
            else:
                xr = j + 0.5
            out.append((x0 + xl, x0 + xr, peak, j - i + 1))
            i = j + 1
        else:
            i += 1
    return out


def rowmax(x0, x1, y0, y1):
    return [max(L(px[x, y]) for x in range(x0, x1 + 1)) for y in range(y0, y1 + 1)]


def vruns(vals, y0, bg):
    out = []
    i = 0
    n = len(vals)
    thr0 = bg + 12
    while i < n:
        if vals[i] > thr0:
            j = i
            while j + 1 < n and vals[j + 1] > thr0:
                j += 1
            peak = max(vals[i:j + 1])
            half = (bg + peak) / 2.0
            a = i - 1
            if a >= 0 and vals[a] < half:
                yl = a + (half - vals[a]) / (vals[i] - vals[a])
            else:
                yl = i - 0.5
            b = j + 1
            if b < n and vals[b] < half:
                yr = j + (half - vals[j]) / (vals[b] - vals[j])
            else:
                yr = j + 0.5
            out.append((y0 + yl, y0 + yr, peak))
            i = j + 1
        else:
            i += 1
    return out


X0, X1 = 122, 392
bands = [('MODULEShdr', 205, 228), ('Modules', 236, 292), ('Active', 298, 334),
         ('Configs', 352, 384), ('Keybinds', 404, 436), ('APPEARhdr', 480, 503),
         ('ClickGUI', 520, 554), ('BlurGlow', 570, 606), ('ClientColor', 621, 657),
         ('Footer', 790, 858)]
for name, y0, y1 in bands:
    cm = colmax(y0, y1, X0, X1)
    print('== %s  y=%d..%d' % (name, y0, y1))
    for seg in runs(cm, X0, 40, 2):
        print('   x %7.2f .. %7.2f  w=%6.2f  peak=%5.1f' % (seg[0], seg[1], seg[1] - seg[0], seg[2]))
print()
print('column values (max over band) for Modules/Active:')
for name, y0, y1 in [('Modules', 236, 292), ('Active', 298, 334)]:
    cm = colmax(y0, y1, X0, X1)
    print(name)
    for i in range(0, len(cm), 1):
        pass
    line = ' '.join('%d:%.0f' % (X0 + i, v) for i, v in enumerate(cm) if v > 45)
    print('  ', line)