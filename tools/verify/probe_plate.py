import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
def g(cx, cy):
    return img.getpixel((int(PL + cx * S), int(PT + cy * S)))
def box(cx0, cx1, cy0, cy1, pred):
    xs, ys = [], []
    for x in range(int(PL + cx0 * S), int(PL + cx1 * S)):
        for y in range(int(PT + cy0 * S), int(PT + cy1 * S)):
            if pred(img.getpixel((x, y))):
                xs.append(x); ys.append(y)
    if not xs:
        return None
    f = lambda v, off: (v - off) / S
    return (f(min(xs), PL), f(max(xs) + 1, PL), f(min(ys), PT), f(max(ys) + 1, PT))
def pr(tag, b):
    if b is None:
        print(f"  {tag:22s} -"); return
    print(f"  {tag:22s} x {b[0]:6.1f}..{b[1]:6.1f} (w {b[1]-b[0]:5.1f}, c {(b[0]+b[1])/2:6.1f})  y {b[2]:6.1f}..{b[3]:6.1f} (h {b[3]-b[2]:5.1f}, c {(b[2]+b[3])/2:6.1f})")

print("--- plate, strict violet (fill is ~rgb(75,34,163) left -> rgb(47,29,100) right) ---")
plate = lambda p: p[2] > 85 and p[2] - p[1] > 45 and p[0] < 130
pr("plate strict", box(0, RAILW, 120, 180, plate))
print("  plate fill samples: ", [ (cx, g(cx, 150.1)) for cx in (14, 20, 30, 60, 100, 140, 170, 200, 210, 214)])
print("  plate column at x=18: ", [ (cy, g(18, cy)) for cy in (131, 133, 135, 137, 140, 150, 160, 164, 166, 168, 170, 172)])
print("--- plate spine (bright violet) ---")
pr("spine", box(0, 40, 125, 175, lambda p: p[0] > 120 and p[2] > 190 and p[1] < 150))
print("--- count chip on the plate (lighter violet) ---")
chip = lambda p: 100 < p[2] < 235 and p[0] > 90 and p[2] - p[1] > 35 and p[0] < 200
pr("chip", box(150, 215, 130, 172, chip))
print("  chip row scan y=150.1:", [ (cx, g(cx, 150.1)) for cx in range(160, 214, 4)])
print("  chip col scan x=172:", [ (cy, g(172, cy)) for cy in (134, 138, 140, 142, 146, 150, 154, 158, 162, 164, 166)])
print("--- plain count '9' on the Active row ---")
pr("count 9", box(170, 216, 183, 203, lambda p: p[0] > 90))
print("--- brand mark (violet) ---")
pr("mark", box(0, 90, 0, 60, lambda p: p[2] - p[1] > 40 and p[2] > 70 and p[0] < 200))
pr("wordmark", box(70, 226, 0, 34, lambda p: p[0] > 150 and p[1] > 145))
pr("version", box(60, 226, 30, 58, lambda p: p[0] > 90 and p[1] > 90 and p[2] > 100))
