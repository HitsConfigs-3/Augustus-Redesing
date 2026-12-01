"""Finds the reference screenshot's window box and its sidebar boundary.

WHY this is measured rather than eyeballed: every number in the sidebar refinement (row pitch, group
gap, brand block height, stage padding) is compared against the target image, and an eyeballed crop
makes that comparison meaningless. This prints the detected edges so the numbers can be quoted.
"""

import os
import sys
from PIL import Image

# tools/verify -> OpenAugustus -> workspace root
WORKSPACE = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")


def main() -> int:
    img = Image.open(REF).convert("RGB")
    w, h = img.size
    px = img.load()
    print(f"reference: {w}x{h}")

    # The window is a dark glass panel over a bright sky/grass world. Threshold on that darkness.
    def is_panel(x, y):
        r, g, b = px[x, y]
        return (r + g + b) < 260

    # Vertical extent: scan a column well inside the panel.
    probe_x = w // 2
    top = next((y for y in range(h) if is_panel(probe_x, y)), None)
    bottom = next((y for y in range(h - 1, -1, -1) if is_panel(probe_x, y)), None)

    # Horizontal extent: scan the row just under the panel top.
    probe_y = (top + 6) if top is not None else h // 2
    left = next((x for x in range(w) if is_panel(x, probe_y)), None)
    right = next((x for x in range(w - 1, -1, -1) if is_panel(x, probe_y)), None)
    print(f"panel box: left={left} top={top} right={right} bottom={bottom}")

    if None in (left, right, top, bottom):
        print("could not detect the panel")
        return 1

    # The sidebar/content seam: the column with the darkest average inside the panel body, excluding
    # the rail's own left edge. Averaged over a tall band so one stray row cannot win.
    band_top, band_bottom = top + 120, min(bottom - 120, top + 700)
    best_x, best_v = None, None
    for x in range(left + 20, left + int((right - left) * 0.45)):
        total = sum(sum(px[x, y]) for y in range(band_top, band_bottom, 2))
        avg = total / max(1, len(range(band_top, band_bottom, 2)))
        if best_v is None or avg < best_v:
            best_v, best_x = avg, x
    print(f"sidebar seam: x={best_x} (mean luma {best_v:.1f})")
    print(f"sidebar width in reference pixels: {best_x - left}")
    print(f"panel size         in reference pixels: {right - left} x {bottom - top}")
    if best_x and best_x != left:
        ratio = (right - left) / float(best_x - left)
        print(f"panel/sidebar ratio: {ratio:.3f}  -> at SIDEBAR_WIDTH=228 the panel would be {228 * ratio:.0f}px")
    return 0


if __name__ == "__main__":
    sys.exit(main())
