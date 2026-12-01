"""Quick colour/geometry probe of one module card row (AntiBot) for the badge, gear and toggle.

WHY: the badge, gear and toggle live inside the card and are coloured (purple / near-white), so their
extent is easier to read from chroma than from luminance. This prints horizontal scans across one row
so the exact windows for the final measurement can be chosen.

Output: stdout only.
Run:    python probe_card_row.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()

    def lum(p):
        return (p[0] + p[1] + p[2]) / 3.0

    print("--- row scan of card 1 through the name/badge line ---")
    for y in (244, 250, 256):
        print(f"\n y={y}")
        line = []
        for x in range(430, 780, 2):
            r, g, b = px[x, y]
            line.append(f"{x}:{r},{g},{b}")
            if len(line) == 6:
                print("   " + "  ".join(line))
                line = []
        if line:
            print("   " + "  ".join(line))
    print("\n--- row scan of card 1 through the toggle, y 246..262 ---")
    for y in (250, 254, 258):
        print(f" y={y}")
        line = []
        for x in range(1380, 1545, 2):
            r, g, b = px[x, y]
            line.append(f"{x}:{r},{g},{b}")
            if len(line) == 6:
                print("   " + "  ".join(line))
                line = []
        if line:
            print("   " + "  ".join(line))
    print("\n--- vertical scans: gear column and toggle centre ---")
    for x, tag in ((1408, "gear"), (1470, "toggle-left"), (1500, "toggle-knob"), (1520, "toggle-knob2")):
        print(f" x={x} ({tag})")
        line = []
        for y in range(232, 292, 2):
            r, g, b = px[x, y]
            line.append(f"{y}:{r},{g},{b}")
            if len(line) == 6:
                print("   " + "  ".join(line))
                line = []
        if line:
            print("   " + "  ".join(line))
    print("\n--- description row centre ---")
    for x, tag in ((460, "desc"),):
        line = []
        for y in range(268, 296):
            print(f"  {tag} y={y} {px[x, y]}")
    return 0


if __name__ == "__main__":
    sys.exit(main())