import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
pix = img.load()
def g(cx, cy): return pix[int(round(PL+cx*S)), int(round(PT+cy*S))]
def bl(p): return (p[0]*299+p[1]*587+p[2]*114)//1000
# bright glyphs: luminance well above the capsule fill (~32)
print("--- glyph ink columns (max lum over y 596..616) inside capsule x 160..230 ---")
cols = {}
for j in range(0, 141):
    cx = 160 + 0.5*j
    v = max(bl(g(cx, cy)) for cy in [596+0.5*k for k in range(41)])
    cols[cx] = v
run = []
for cx, v in cols.items():
    if v > 70: run.append(cx)
    elif run:
        print(f"  ink {run[0]:.1f}..{run[-1]:.1f}  w={run[-1]-run[0]:.1f}  centre={(run[0]+run[-1])/2:.1f}  peak={max(cols[x] for x in run)}")
        run = []
if run: print(f"  ink {run[0]:.1f}..{run[-1]:.1f}  w={run[-1]-run[0]:.1f}  centre={(run[0]+run[-1])/2:.1f}")
print()
print("--- glyph ink rows (max lum over x 171..188 and 197..215) ---")
for label, x0, x1 in (("gui", 171, 188), ("color", 197, 216)):
    rows = []
    for k in range(0, 49):
        cy = 590 + 0.5*k
        v = max(bl(g(cx, cy)) for cx in [x0+0.5*j for j in range(int((x1-x0)/0.5)+1)])
        if v > 70: rows.append((cy, v))
    if rows:
        print(f"  {label}: y {rows[0][0]:.1f}..{rows[-1][0]:.1f} (h {rows[-1][0]-rows[0][0]:.1f}) centre={(rows[0][0]+rows[-1][0])/2:.1f}")
