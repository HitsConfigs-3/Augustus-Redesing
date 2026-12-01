"""Measures the target screenshot's sidebar rhythm in CONTENT pixels.

WHY: the refinement's row pitch, row height, brand block height and icon size all have to come from the
target rather than from an impression of it. The reference's own scale is derivable because its rail is
the same nominal width as ours (228 content px): 1 content px = (seam - panel_left) / 228 reference px.

This prints the measurements as content pixels so they can be compared with MainClickGuiWindow's
constants directly, and detects the row centres from the ICON column (icons are the brightest,
most consistently placed element in each row).
"""

import os
import sys
import statistics

from PIL import Image

WORKSPACE = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")

# Detected by measure_reference.py, in reference pixels.
PANEL_LEFT, PANEL_TOP, PANEL_RIGHT, PANEL_BOTTOM = 116, 78, 1554, 902
SEAM_X = 397

SIDEBAR_CONTENT_W = 228.0
SCALE = (SEAM_X - PANEL_LEFT) / SIDEBAR_CONTENT_W      # reference px per content px


def luma(px, x, y):
    r, g, b = px[x, y]
    return r + g + b


def main() -> int:
    img = Image.open(REF).convert("RGB")
    px = img.load()
    print(f"scale: {SCALE:.4f} reference px per content px\n")

    # --- icon column ---------------------------------------------------------------------------
    # Icons sit around content x 23 (reference x ~ 116 + 23*SCALE = 144). Scan a narrow band there and
    # look for rows whose brightness peaks: those are the icon rows.
    band_x = range(PANEL_LEFT + int(14 * SCALE), PANEL_LEFT + int(34 * SCALE))
    profile = []
    for y in range(PANEL_TOP + 60, PANEL_BOTTOM - 60):
        peak = max(luma(px, x, y) for x in band_x)
        profile.append((y, peak))

    threshold = 520
    bands = []
    run = None
    for y, peak in profile:
        if peak >= threshold:
            if run is None:
                run = [y, y, peak]
            else:
                run[1] = y
                run[2] = max(run[2], peak)
        else:
            if run is not None and run[1] - run[0] >= 8:
                bands.append(tuple(run))
            run = None
    if run is not None and run[1] - run[0] >= 8:
        bands.append(tuple(run))

    print("icon bands detected in the target rail:")
    centres = []
    for a, b, peak in bands:
        ca = (a - PANEL_TOP) / SCALE
        cb = (b - PANEL_TOP) / SCALE
        centres.append((ca + cb) / 2.0)
        print(f"  content y {ca:6.1f} .. {cb:6.1f}   height {cb - ca:5.1f}   centre {(ca + cb) / 2.0:6.1f}")

    if len(centres) >= 3:
        diffs = [round(centres[i + 1] - centres[i], 1) for i in range(len(centres) - 1)]
        print(f"\ncentre deltas (content px): {diffs}")
        # Drop the group-boundary outlier (Keybinds -> ClickGUI crosses a header) to get the row pitch.
        typical = [d for d in diffs if d < statistics.median(diffs) * 1.6]
        if typical:
            print(f"row pitch  ~ {statistics.median(typical):.1f} content px")
        if bands:
            heights = [(b - a) / SCALE for a, b, _ in bands]
            print(f"icon height ~ {statistics.median(heights):.1f} content px")

    # --- brand block + group headers ------------------------------------------------------------
    # Bright text rows across the label column, to find the header baselines and the wordmark.
    label_x = range(PANEL_LEFT + int(40 * SCALE), PANEL_LEFT + int(200 * SCALE))
    text_rows = []
    for y in range(PANEL_TOP, PANEL_TOP + int(160 * SCALE)):
        hits = sum(1 for x in label_x if luma(px, x, y) >= 430)
        if hits >= 3:
            text_rows.append(y)
    if text_rows:
        print(f"\nbrand/label text spans content y {(text_rows[0] - PANEL_TOP) / SCALE:.1f}"
              f" .. {(text_rows[-1] - PANEL_TOP) / SCALE:.1f}")

    # The group-header caps labels are the widest bright text in the label column.
    caps = []
    run = None
    for y in range(PANEL_TOP, PANEL_BOTTOM):
        hits = sum(1 for x in label_x if luma(px, x, y) >= 430)
        if hits >= 6:
            if run is None:
                run = [y, y]
            else:
                run[1] = y
        else:
            if run is not None and 6 <= run[1] - run[0] <= 20:
                caps.append(tuple(run))
            run = None
    print("\ncandidate caps labels (content px):")
    for a, b in caps:
        print(f"  y {(a - PANEL_TOP) / SCALE:6.1f} .. {(b - PANEL_TOP) / SCALE:6.1f}"
              f"   cap height {(b - a) / SCALE:4.1f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
