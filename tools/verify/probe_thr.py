import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
bg = img.getpixel((int(PL + 200 * S), int(PT + 250 * S)))
lum = lambda p: (p[0]*299 + p[1]*587 + p[2]*114) // 1000
bl = lum(bg)
print("bg", bg, "lum", bl)
def bbox(cx0, cx1, cy0, cy1, thr):
    xs, ys = [], []
    for x in range(int(PL + cx0 * S), int(PL + cx1 * S)):
        for y in range(int(PT + cy0 * S), int(PT + cy1 * S)):
            if lum(img.getpixel((x, y))) - bl >= thr:
                xs.append(x); ys.append(y)
    if not xs:
        return None
    f = lambda v, off: (v - off) / S
    return (f(min(xs), PL), f(max(xs) + 1, PL), f(min(ys), PT), f(max(ys) + 1, PT))
for thr in (18, 30, 45, 60, 90, 120):
    b = bbox(20, 60, 226, 246, thr)
    c = bbox(60, 175, 226, 246, thr)
    print(f"thr {thr:3d}: folder icon x {b[0]:5.1f}..{b[1]:5.1f} (w {b[1]-b[0]:4.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:4.1f})"
          f"   label x {c[0]:5.1f}.. (cap {c[3]-c[2]:4.1f})")
print()
for thr in (30, 60, 90):
    b = bbox(20, 60, 400, 430, thr)
    print(f"thr {thr:3d}: sun icon    x {b[0]:5.1f}..{b[1]:5.1f} (w {b[1]-b[0]:4.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:4.1f})")
    b = bbox(20, 60, 270, 292, thr)
    print(f"thr {thr:3d}: keyboard    x {b[0]:5.1f}..{b[1]:5.1f} (w {b[1]-b[0]:4.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:4.1f})")
    b = bbox(2, 175, 100, 125, thr)
    print(f"thr {thr:3d}: header caps x {b[0]:5.1f}..{b[1]:5.1f} (w {b[1]-b[0]:4.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:4.1f})")
    b = bbox(55, 175, 226, 246, thr)
    print(f"thr {thr:3d}: label Core  x {b[0]:5.1f}..{b[1]:5.1f}  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:4.1f})")
