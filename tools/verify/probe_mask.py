"""Prints an ASCII plate mask for the header wells so the corner radius can be read off directly.

WHY: a soft 1px-corner fit is unreliable when the glass behind the panel varies by +-3 levels, but the
rounded corner is obvious in a mask that compares each pixel with the row's own outside level. The
mask gives the corner onset columns, from which the radius follows as (centre-row left edge) minus
(first column where the top edge starts to fall).

Output: stdout only.
Run:    python probe_mask.py   (from OpenAugustus/tools/verify)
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

    def mask(label, x0, x1, y0, y1, lref, rref, thr=-2.0):
        print(f"\n--- {label}  x {x0}..{x1} y {y0}..{y1}  (outside refs x{lref} x{rref},"
              f" thr {thr}) ---")
        print("     " + "".join(str(x // 100 % 10) for x in range(x0, x1)))
        print("     " + "".join(str(x // 10 % 10) for x in range(x0, x1)))
        for y in range(y0, y1):
            base = (sum(lum(px[x, y]) for x in range(*lref)) / (lref[1] - lref[0])
                    + sum(lum(px[x, y]) for x in range(*rref)) / (rref[1] - rref[0])) / 2.0
            row = "".join("#" if lum(px[x, y]) - base < thr else "." for x in range(x0, x1))
            print(f"{y:4d} " + row)

    mask("arrows well", 396, 516, 86, 146, (396, 405), (508, 517))
    mask("buttons well", 1398, 1558, 86, 146, (1398, 1406), (1520, 1530))
    mask("search field", 1064, 1400, 86, 146, (1064, 1074), (1390, 1400))
    return 0


if __name__ == "__main__":
    sys.exit(main())