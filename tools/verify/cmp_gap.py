"""Zoom the target header gap and the chip-row trailing button."""
from PIL import Image

T = Image.open(r"C:\Users\Jose Daniel\AppData\Local\Temp\target.png").convert("RGB")
TO = (112.59, 75.94, 1.23424)


def zoom(name, cx, cy, cw, ch, z=4):
    box = (int(TO[0] + cx * TO[2]), int(TO[1] + cy * TO[2]),
           int(TO[0] + (cx + cw) * TO[2]), int(TO[1] + (cy + ch) * TO[2]))
    c = T.crop(box).resize(((box[2] - box[0]) * z, (box[3] - box[1]) * z), Image.NEAREST)
    c.save(rf"C:\Users\Jose Daniel\Desktop\Augustus Redesing\dist\tz-{name}.png")
    print(name, box, "->", c.size)


zoom("hdrgap", 400, 4, 420, 52, 2)
zoom("chiprow", 240, 58, 940, 48, 2)
zoom("chipend", 880, 58, 300, 48, 3)
