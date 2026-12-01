import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
def g(cx, cy): return img.getpixel((int(PL + cx * S), int(PT + cy * S)))
lum = lambda p: (p[0]*299 + p[1]*587 + p[2]*114)//1000
def box(cx0, cx1, cy0, cy1, pred):
    xs, ys = [], []
    for x in range(int(PL + cx0 * S), int(PL + cx1 * S)):
        for y in range(int(PT + cy0 * S), int(PT + cy1 * S)):
            if pred(img.getpixel((x, y))): xs.append(x); ys.append(y)
    if not xs: return None
    f = lambda v, off: (v - off) / S
    return (f(min(xs), PL), f(max(xs)+1, PL), f(min(ys), PT), f(max(ys)+1, PT))
def pr(tag, b):
    if b is None: print(f"  {tag:20s} -"); return
    print(f"  {tag:20s} x {b[0]:6.1f}..{b[1]:6.1f} (w {b[1]-b[0]:5.1f}, c {(b[0]+b[1])/2:6.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:5.1f}, c {(b[2]+b[3])/2:6.1f})")
bright = lambda p: lum(p) > 170
print("--- brand ---")
pr("wordmark(near-white)", box(55, 226, 26, 50, bright))
pr("version(gray)", box(55, 226, 46, 62, lambda p: 95 < lum(p) < 200))
pr("mark(sat violet)", box(4, 92, 10, 62, lambda p: p[2] > 150 and p[2] - p[1] > 60))
print("--- plate edges ---")
print("  top edge at x=100:", [(cy, g(100, cy)) for cy in (124, 126, 127, 128, 130, 132)])
print("  bottom edge at x=100:", [(cy, g(100, cy)) for cy in (169, 171, 172, 173, 174, 176)])
print("  right edge at y=150.1:", [(cx, g(cx, 150.1)) for cx in (204, 206, 208, 210, 211, 212, 213, 214, 216)])
print("--- footer ---")
pr("avatar", box(0, 60, 578, 640, lambda p: max(p) - min(p) > 28 or lum(p) > 200))
pr("name", box(58, 176, 584, 614, bright))
pr("status", box(58, 176, 612, 636, lambda p: 90 < lum(p) < 190))
pr("gear glyph", box(160, 195, 590, 640, lambda p: lum(p) > 110))
pr("exit glyph", box(195, 226, 590, 640, lambda p: lum(p) > 110))
pr("well", box(160, 226, 580, 650, lambda p: lum(p) > 25))
print("  footer columns y=606:", " ".join(f"{cx}:{g(cx,606)[0]}" for cx in range(158, 226, 4)))
print("  footer columns y=622:", " ".join(f"{cx}:{g(cx,622)[0]}" for cx in range(158, 226, 4)))
print("  avatar box col x=10:", [(cy, g(10, cy)) for cy in (584, 588, 592, 600, 608, 616, 620, 624, 628)])
print("  avatar box row y=606:", [(cx, g(cx, 606)) for cx in (2, 4, 6, 8, 12, 20, 30, 40, 44, 48, 52, 56)])
