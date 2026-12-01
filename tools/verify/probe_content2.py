"""Second-pass probe: band-limited row profiles, so text does not blur the card edges.

WHY: the full-width mean profile is dominated by glyphs. Sampling only columns that hold plain card
fill (between the gear and the scrollbar, and the narrow left gutter inside the card) shows the exact
rows where a card starts and ends, and where the header rule sits.

Output: stdout only.
Run:    python probe_content2.py   (from OpenAugustus/tools/verify)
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

    def band_mean(y, x0, x1, step=1):
        xs = range(x0, x1, step)
        return sum(sum(px[x, y]) for x in xs) / (3.0 * len(list(range(x0, x1, step))))

    print("--- row profile, plain fill band x 1460..1500 (per-channel mean) ---")
    for y in range(78, 880):
        m = band_mean(y, 1460, 1500)
        print(f"  y={y:4d} {m:7.2f}")

    print("\n--- header rule search: rows y 195..225 at several x windows ---")
    for x0 in (420, 700, 1000, 1300, 1500):
        print(f"  x {x0}..{x0 + 20}")
        for y in range(195, 226):
            print(f"    y={y} {band_mean(y, x0, x0 + 20):7.2f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())