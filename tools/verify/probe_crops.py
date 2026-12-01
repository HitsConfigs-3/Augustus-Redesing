"""Writes zoomed crops of the target content area so the geometry can be eyeballed against numbers.

WHY: the measurement windows (which columns are plain fill, where a badge ends, how far a toggle
overhangs) are easier to choose from an enlarged view; the printed numbers stay authoritative.

Output: dist/target-content-probe-*.png
Run:    python probe_crops.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
DIST = os.path.join(WORKSPACE, "dist")

REGIONS = {
    "header": (400, 78, 1560, 200),
    "chips": (400, 150, 1560, 215),
    "card1": (410, 210, 1560, 300),
    "card2": (410, 290, 1560, 380),
    "right": (1330, 210, 1560, 420),
    "chipzoom": (410, 150, 800, 215),
}


def main() -> int:
    img = Image.open(REF).convert("RGB")
    os.makedirs(DIST, exist_ok=True)
    for name, box in REGIONS.items():
        crop = img.crop(box)
        f = 2 if crop.width < 700 else 1
        f = max(f, 3 if crop.width < 400 else f)
        big = crop.resize((crop.width * f, crop.height * f), Image.NEAREST)
        out = os.path.join(DIST, f"target-content-probe-{name}.png")
        big.save(out)
        print(f"{out}  {big.width}x{big.height}  (crop {box}, x{f})")
    return 0


if __name__ == "__main__":
    sys.exit(main())