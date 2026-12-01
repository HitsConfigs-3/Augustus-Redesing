import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
def g(cx, cy): return img.getpixel((int(PL+cx*S), int(PT+cy*S)))
lum = lambda p: (p[0]*299+p[1]*587+p[2]*114)//1000
print("--- per-row ink counts, brand text columns x 90..210 (lum>95) ---")
for cy in range(26, 66, 1):
    n = sum(1 for cx in range(90, 210) if lum(g(cx, cy)) > 95)
    xs = [cx for cx in range(90, 210) if lum(g(cx, cy)) > 95]
    if n: print(f"  y={cy:3d} n={n:3d}  x {min(xs)}..{max(xs)}")
print("--- per-row ink counts, header chevron zone x 96..130 (lum>70), y 104..122 ---")
for cy in range(104, 122):
    xs = [cx for cx in range(96, 132) if lum(g(cx, cy)) > 70]
    print(f"  y={cy:3d} {'-' if not xs else str(min(xs))+'..'+str(max(xs))+' n='+str(len(xs))}")
print("--- mark ink rows (sat violet b-g>60, b>150) ---")
for cy in range(14, 64, 2):
    xs = [cx for cx in range(20, 92) if (lambda p: p[2] > 150 and p[2]-p[1] > 60)(g(cx, cy))]
    if xs: print(f"  y={cy:3d} x {min(xs)}..{max(xs)} n={len(xs)}")
