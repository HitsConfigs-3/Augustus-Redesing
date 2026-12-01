import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
pix = img.load()
def g(cx, cy): return pix[int(round(PL+cx*S)), int(round(PT+cy*S))]
def bl(p): return (p[0]*299+p[1]*587+p[2]*114)//1000
# baseline curve: median luminance of background columns outside the capsule, per row
import statistics
print("row   base(med of x 130..155)  inside(x 170..192)  delta")
for cy in [584+1.0*i for i in range(52)]:
    base = statistics.median([bl(g(cx,cy)) for cx in [130+1.0*j for j in range(26)]])
    ins  = statistics.median([bl(g(cx,cy)) for cx in [170+1.0*j for j in range(23)]])
    print(f"{cy:6.1f}  {base:6.1f}  {ins:6.1f}  {ins-base:+5.1f}")
print()
print("--- left edge scan, rows 600..612, x 158..172 ---")
for cy in (600.0, 604.0, 608.0, 612.0):
    print(f"cy={cy:.0f} " + " ".join(f"{cx:.1f}:{bl(g(cx,cy))}" for cx in [158+0.5*j for j in range(29)]))
print()
print("--- right edge scan, rows 600..612, x 218..232 ---")
for cy in (600.0, 604.0, 608.0, 612.0):
    print(f"cy={cy:.0f} " + " ".join(f"{cx:.1f}:{bl(g(cx,cy))}" for cx in [218+0.5*j for j in range(29)]))
