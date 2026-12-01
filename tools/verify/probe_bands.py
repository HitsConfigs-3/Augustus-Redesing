"""Probes the vertical band structure of the content header using a clean gap column.

WHY: two candidates for horizontal structure turned up - a 1px bright row near y=147 and a step down
at y=200.5. Only a column that carries no chip/card/text can tell them apart, so this prints the
column-mean luminance of a narrow gap between two chips for the whole header/body transition.

Output: stdout only.
Run:    python probe_bands.py   (from OpenAugustus/tools/verify)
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

    def rows(x0, x1, y0, y1, label):
        print(f"\n--- {label}: x {x0}..{x1} ---")
        line = []
        for y in range(y0, y1):
            m = sum(sum(px[x, y]) for x in range(x0, x1)) / (3.0 * (x1 - x0))
            line.append(f"{y}:{m:6.2f}")
            if len(line) == 8:
                print("  " + " ".join(line))
                line = []
        if line:
            print("  " + " ".join(line))

    rows(603, 615, 78, 235, "chip gap column")
    rows(752, 762, 78, 235, "chip gap column 2")
    rows(1506, 1532, 78, 240, "right gutter inside content")

    # x-extent of the y=147 line and of the y=200 step
    print("\n--- horizontal extent of the y~147 bright row ---")
    for y in (145, 146, 147, 148, 149):
        vals = []
        for x0 in range(400, 1560, 80):
            m = sum(sum(px[x, y]) for x in range(x0, x0 + 80)) / (3.0 * 80)
            vals.append(f"{x0}:{m:6.2f}")
        print(f"  y={y} " + " ".join(vals))

    print("\n--- per-row mean of the y 140..210 band per 20px x window (left/right ends) ---")
    for x0 in (398, 405, 500, 1540):
        m_list = []
        for y in range(140, 212, 4):
            m = sum(sum(px[x, y]) for x in range(x0, x0 + 6)) / (3.0 * 6)
            m_list.append(f"{y}:{m:6.2f}")
        print(f"  x={x0} " + " ".join(m_list))
    return 0


if __name__ == "__main__":
    sys.exit(main())