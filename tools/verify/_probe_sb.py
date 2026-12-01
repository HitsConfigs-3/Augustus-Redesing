"""Scratch probe for sidebar structure (dev only)."""
from PIL import Image
import sys

IMG = r"Redesing Visual\NuevaInterfazAugustus.png"
im = Image.open(IMG).convert("RGB")
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def prof(y0, y1, x0=120, x1=396):
    ol = []
    for x in range(x0, x1):
        m = max(L(px[x, y]) for y in range(y0, y1 + 1))
        ol.append(m)
    return ol


def render(vals, x0, scale=2):
    out = []
    for i in range(0, len(vals), scale):
        v = max(vals[i:i + scale])
        out.append(' ' if v < 60 else ('.' if v < 100 else ('-' if v < 140 else ('+' if v < 180 else ('*' if v < 215 else '#')))))
    print('   x=%d..%d (each char %dpx)' % (x0, x0 + len(vals) - 1, scale))
    print('   |' + ''.join(out))


bands = [('MODULEShdr', 211, 222), ('ModulesRow', 236, 292), ('ActiveRow', 300, 332),
         ('ConfigsRow', 355, 380), ('KeybindsRow', 408, 432), ('APPEARhdr', 486, 497),
         ('ClickGUI', 524, 550), ('BlurGlow', 573, 603), ('ClientColor', 625, 653),
         ('Footer', 800, 850)]
for name, y0, y1 in bands:
    print(name, y0, y1)
    render(prof(y0, y1), 120)
    print()