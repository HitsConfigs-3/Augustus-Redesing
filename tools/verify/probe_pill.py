import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
pix = img.load()
# native-pixel scan of the capsule band, print R,G,B along rows
print("native row y for cy=622:", int(PT+622*S), " cy=590:", int(PT+590*S))
for cy in (588.0, 590.0, 600.0, 616.0, 622.0, 625.0):
    ny = int(round(PT + cy*S))
    row = []
    for cx in range(150, 232, 2):
        nx = int(round(PL + cx*S))
        p = pix[nx, ny]
        row.append(f"{cx}:{p[0]},{p[1]},{p[2]}")
    print(f"cy={cy:6.1f} ny={ny:4d} " + " | ".join(row))
print()
# vertical scan at cx=170 (inside capsule, left of gear) and cx=155 (outside)
for cx in (150.0, 156.0, 162.0, 168.0, 220.0, 224.0):
    nx = int(round(PL + cx*S))
    col = []
    for cy in range(584, 634, 2):
        ny = int(round(PT + cy*S))
        p = pix[nx, ny]
        col.append(f"{cy}:{p[0]},{p[1]},{p[2]}")
    print(f"cx={cx:6.1f} nx={nx:4d} " + " | ".join(col))
