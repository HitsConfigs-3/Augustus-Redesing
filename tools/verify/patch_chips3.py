"""One-off patch: chip walls via strongest-gradient search (run boundaries are only +-5 px hints)."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()

# 1) add the derivative-based wall finder after wall()
anchor = "def top_edge_at(img, x, out_band, in_band):"
helper = '''def strong_edge_x(img, rows, x_lo, x_hi, side="left"):
    """Sub-pixel x of the strongest luminance gradient in a window, averaged over a row band.

    The chip run boundaries are only +-5 px hints (the detection threshold is soft), so the wall is
    located directly from the sharpest step instead of from a chosen threshold level.
    """
    prof = []
    for x in range(int(x_lo), int(x_hi)):
        prof.append((x, img.col_mean(x, rows[0], rows[1])))
    sm = []
    for i, (x, v) in enumerate(prof):
        lo = max(0, i - 1)
        hi = min(len(prof) - 1, i + 1)
        sm.append((x, sum(v2 for _, v2 in prof[lo:hi + 1]) / float(hi - lo + 1)))
    d = []
    for i in range(1, len(sm) - 1):
        d.append((sm[i][0], (sm[i + 1][1] - sm[i - 1][1]) / 2.0))
    if not d:
        return None
    if side == "left":
        cand = [t for t in d if t[1] > 0]
    else:
        cand = [t for t in d if t[1] < 0]
    if not cand:
        return None
    best = max(cand, key=lambda t: abs(t[1]))
    return best[0]


'''
s = s.replace(anchor, helper + anchor, 1)

# 2) use it in sec_chips
old = '''        wl = wall(img, wall_rows, a + 5, side="left", half=6, pad=7)
        wr = wall(img, wall_rows, b - 4, side="right", half=6, pad=7)'''
new = '''        wl = strong_edge_x(img, wall_rows, a - 12, a + 12, side="left")
        wr = strong_edge_x(img, wall_rows, b - 12, b + 12, side="right")'''
s = s.replace(old, new, 1)
io.open(P, "w", encoding="utf-8").write(s)
print("patched")