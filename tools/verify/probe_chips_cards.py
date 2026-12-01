"""Probes the chip plates and the card columns with per-column background subtraction.

WHY: chips/cards are low-contrast plates on a glass gradient. For each column I estimate the local
background from rows just above and below the feature, so the plate mask is not fooled by the vertical
gradient; then runs of "plate" columns give each chip's horizontal extent and each card's row can be
tracked down the whole list.

Output: stdout only.
Run:    python probe_chips_cards.py   (from OpenAugustus/tools/verify)
"""

import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")


def lum(p):
    return (p[0] + p[1] + p[2]) / 3.0


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()

    # ---- chips: per-column plate mask over y 159..200, bg from y 148..156 & y 203..212 ----
    print("--- chip column mask (y 159..200, bg = mean y 148..156 + 203..212) ---")
    runs, cur = [], None
    for x in range(400, 1560):
        bg = [sum(px[x, y][c] for y in list(range(148, 157)) + list(range(203, 213))) / 19.0
              for c in range(3)]
        hits = 0
        for y in range(159, 201):
            p = px[x, y]
            if abs(lum(p) - lum(bg)) > 3.0 or abs(p[2] - bg[2]) > 4.0:
                hits += 1
        frac = hits / 42.0
        if frac > 0.55:
            if cur is None:
                cur = [x, x]
            else:
                cur[1] = x
        else:
            if cur is not None:
                runs.append(tuple(cur))
            cur = None
    if cur:
        runs.append(tuple(cur))
    for a, b in runs:
        print(f"  plate run x {a:4d}..{b:4d}  width {b - a + 1:4d}   colour mid {px[(a + b) // 2, 180]}")

    # ---- cards: column x=1340 (plain fill between description and gear) ----
    print("\n--- card boundaries at x 1330..1360 (bg-subtracted per row) ---")
    prof = []
    for y in range(205, 875):
        m = sum(lum(px[x, y]) for x in range(1330, 1360)) / 30.0
        prof.append((y, m))
    for i in range(1, len(prof) - 1):
        y, v = prof[i]
        y0, v0 = prof[i - 1]
        y1, v1 = prof[i + 1]
        if (v - v0) > 2.0 and (v - v1) > 2.0:
            print(f"  local max y={y} v={v:6.2f}  (prev {v0:6.2f} next {v1:6.2f})")
        if (v - v0) < -2.0 and (v - v1) < -2.0:
            print(f"  local min y={y} v={v:6.2f}  (prev {v0:6.2f} next {v1:6.2f})")

    # ---- card left/right edges, using a plain row inside card 1 (y 226..232) ----
    print("\n--- card 1 horizontal edges (rows 226..232) ---")
    line = []
    for x in list(range(414, 440)) + list(range(1500, 1545)):
        m = sum(sum(px[x, y]) for y in range(226, 233)) / (3.0 * 7)
        line.append(f"{x}:{m:6.2f}")
        if len(line) == 6:
            print("  " + " ".join(line))
            line = []
    if line:
        print("  " + " ".join(line))

    # ---- scrollbar: columns 1520..1545, rows 210..870 ----
    print("\n--- scrollbar columns (per-column mean over y 240..800) ---")
    for x in range(1515, 1550):
        m = sum(sum(px[x, y]) for y in range(240, 800)) / (3.0 * 560)
        print(f"  x={x} mean {m:6.2f}  sample {px[x, 300]} {px[x, 500]}")

    print("\n--- scrollbar thumb rows at x 1535 ---")
    prev = None
    for y in range(205, 880):
        p = px[1535, y]
        inside = p[2] - p[1] > 60
        if prev is None or inside != prev:
            print(f"  y={y} {p} inside={inside}")
            prev = inside
    return 0


if __name__ == "__main__":
    sys.exit(main())