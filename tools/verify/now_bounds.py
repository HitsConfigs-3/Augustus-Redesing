"""Precise panel bounds of the live screenshot."""
from PIL import Image

im = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\now.png").convert("RGB")
px = im.load()
W, H = im.size
print("image", W, H)

# vertical scan at a column inside the panel body but away from content
for x in (330, 1500, 700):
    col = []
    for y in range(H):
        col.append(px[x, y])
    # find where the panel's dark navy starts/ends vs the world
    print("col", x, "top10", [col[y] for y in range(126, 140)])
    print("        bottom", [(y, col[y]) for y in range(835, 856)])

for y in (300, 700):
    row = [px[x, y] for x in range(W)]
    print("row", y, "left", [(x, row[x]) for x in range(284, 296)])
    print("        right", [(x, row[x]) for x in range(1580, 1596)])
