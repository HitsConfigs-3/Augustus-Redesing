"""One-off patch: card right edge from the bright rim peak; guard missing gear."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()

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
s = s.replace("def ink_colour(self, x0, x1, y0, y1, thr, top=0.25):",
              helper + "def ink_colour(self, x0, x1, y0, y1, thr, top=0.25):", 1)

old = '        right = wall(img, rows, 1519, side="right")'
new = ('        right = rim_edge_x(img, rows, 1508, 1528)\n'
       '        if right is None:\n'
       '            right = wall(img, rows, 1519, side="right")')
assert old in s
s = s.replace(old, new, 1)

old2 = '''        if gb and tb:
            print(f"    gear right -> track left gap {tb['left'] - gb['right']:.2f} ref = "'''
new2 = '''        if gb and tb and gb.get("right"):
            print(f"    gear right -> track left gap {tb['left'] - gb['right']:.2f} ref = "'''
assert old2 in s
s = s.replace(old2, new2, 1)
io.open(P, "w", encoding="utf-8").write(s)
print("patched")