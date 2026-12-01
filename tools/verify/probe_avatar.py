import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
pix = img.load()
def g(cx, cy): return pix[int(round(PL+cx*S)), int(round(PT+cy*S))]
# hair area of the skin head: column cx=34 (should be skin at mid-face)
print("--- avatar column scans (skin = warm: r>g>b, r-b > 30) ---")
for cx in (18.0, 24.0, 30.0, 34.0, 40.0, 46.0):
    ys = []
    for k in range(0, 61):
        cy = 580 + 0.5*k
        p = g(cx, cy)
        if p[0] > 90 and p[0]-p[2] > 25: ys.append(cy)
    if ys: print(f"  cx={cx:5.1f}: skin y {ys[0]:.1f}..{ys[-1]:.1f} (h {ys[-1]-ys[0]+0.5:.1f})")
    else: print(f"  cx={cx:5.1f}: none")
print("--- avatar row scans (skin across x) ---")
for cy in (588.0, 590.0, 596.0, 602.0, 608.0, 614.0, 618.0, 620.0, 622.0):
    xs = []
    for j in range(0, 101):
        cx = 4 + 0.5*j
        p = g(cx, cy)
        if max(p)-min(p) > 24 and p[0] > 80: xs.append(cx)
    if xs: print(f"  cy={cy:6.1f}: x {xs[0]:.1f}..{xs[-1]:.1f} (w {xs[-1]-xs[0]+0.5:.1f})")
    else: print(f"  cy={cy:6.1f}: none")
