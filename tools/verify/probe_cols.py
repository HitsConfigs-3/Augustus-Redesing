import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
bg = img.getpixel((int(PL + 200 * S), int(PT + 250 * S)))
print("idle bg rgb", bg)
def profile(cy, cx0, cx1):
    out = []
    for cx in [cx0 + i * 1.0 for i in range(int(cx1 - cx0) + 1)]:
        x = int(PL + cx * S)
        n = 0
        for y in range(int(PT + (cy - 9) * S), int(PT + (cy + 9) * S)):
            p = img.getpixel((x, y))
            if abs(p[0]-bg[0]) > 20 or abs(p[1]-bg[1]) > 20 or abs(p[2]-bg[2]) > 20:
                n += 1
        out.append((int(cx), n))
    return out
for cy, name in ((235.3, "Configs"), (372.4, "ClickGUI")):
    pr = profile(cy, 20, 110)
    print("---", name, "row; ink hits per content px column (x: n) ---")
    line = "  ".join(f"{x}:{n}" for x, n in pr if n)
    print(line)
