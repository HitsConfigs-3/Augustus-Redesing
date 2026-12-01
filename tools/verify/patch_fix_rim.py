"""Insert rim_edge_x at module level (before cross())."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
if "def rim_edge_x(" in s:
    print("already present")
else:
    helper = '''def rim_edge_x(img, rows, x_lo, x_hi, drop=3.0):
    """Outer edge of a 1 px bright rim: the row-band maximum is the rim, its right flank is the edge.

    Needed because the card's right side sits next to the scrollbar glow, so "fill vs background"
    comparisons are ambiguous there, while the rim itself is the brightest point in the band.
    """
    prof = h_prof(img, rows[0], rows[1], x_lo, x_hi)
    if not prof:
        return None
    pk = max(prof, key=lambda t: t[1])
    thr = pk[1] - drop
    started = False
    for i in range(1, len(prof)):
        if prof[i][0] > pk[0]:
            started = True
        if started and prof[i][1] < thr:
            x0, v0 = prof[i - 1]
            x1, v1 = prof[i]
            if v0 == v1:
                return float(x1)
            return x0 + (v0 - thr) / (v0 - v1) * (x1 - x0)
    return None


'''
    anchor = "def cross(prof, thr, rising=True, last=False):"
    s = s.replace(anchor, helper + anchor, 1)
    io.open(P, "w", encoding="utf-8").write(s)
    print("inserted")