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
            if pred(img.getpixel((x, y))):
                xs.append(x); ys.append(y)
    if not xs: return None
    f = lambda v, off: (v - off) / S
    return (f(min(xs), PL), f(max(xs)+1, PL), f(min(ys), PT), f(max(ys)+1, PT))
def pr(tag, b):
    if b is None: print(f"  {tag:20s} -"); return
    print(f"  {tag:20s} x {b[0]:6.1f}..{b[1]:6.1f} (w {b[1]-b[0]:5.1f}, c {(b[0]+b[1])/2:6.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:5.1f}, c {(b[2]+b[3])/2:6.1f})")

print("--- header band samples (x=100) ---")
for cy in range(4, 60, 4): print(f"    y={cy:3d} rgb{g(100, cy)}")
print("--- header band samples (x=30) ---")
for cy in range(10, 60, 6): print(f"    y={cy:3d} rgb{g(30, cy)}")
bright = lambda p: lum(p) > 165
print("--- wordmark / version / mark (luminance) ---")
pr("wordmark", box(55, 226, 14, 36, bright))
pr("version", box(55, 226, 36, 52, lambda p: 95 < lum(p) < 175))
markp = lambda p: p[2] > 140 and p[2] - p[1] > 70
pr("mark violet", box(4, 90, 6, 60, markp))
print("  mark column x=44:", [ (cy, g(44, cy)) for cy in range(8, 60, 6)])
print("--- plate left edge / spine (y=150.1) ---")
for cx in range(6, 30): print(f"    x={cx:3d} rgb{g(cx, 150.1)}")
print("--- plate top/bottom edge (x=18) ---")
for cy in list(range(122, 140, 2)) + list(range(164, 182, 2)): print(f"    y={cy:3d} rgb{g(18, cy)}")
print("--- footer: avatar / name / status / buttons ---")
pr("avatar block", box(0, 60, 580, 655, lambda p: lum(p) > 80))
pr("name text", box(55, 176, 584, 616, bright))
pr("status text", box(55, 176, 616, 650, lambda p: 90 < lum(p) < 190))
pr("button band", box(160, 228, 584, 660, lambda p: lum(p) > 70))
print("  button band row y=618:", [ (cx, g(cx, 618)) for cx in range(160, 228, 4)])
print("  avatar column x=32:", [ (cy, g(32, cy)) for cy in range(580, 650, 5)])
