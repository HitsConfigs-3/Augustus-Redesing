"""One-off patch: card bands = bright top border + gap above, bottom from the fill level."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def card_bands(img):")
end = s.index("CARD_NAMES = [")

new = '''def card_bands(img):
    """Row bands of the module cards, from each card's bright 1-2 px top border.

    Measured at ref x 1330..1360 (a column band with no glyphs): every card begins with a light rim
    (e.g. 39.1 -> 55.4 -> 56.3 at y 222..224) and ends with a step down to the gap. The test is
    "local maximum whose rows just above are clearly darker than the fill just below", which rejects
    the bright end-of-card rows.
    """
    prof = v_prof(img, 1330, 1360, 203, 874)
    v = [value for _, value in prof]
    ys = [y for y, _ in prof]
    cand = []
    i = 4
    while i < len(v) - 6:
        w = v[max(0, i - 7):i + 8]
        if v[i] == max(w) and v[i] - min(w) > 6.0:
            cand.append(i)
            i += 6
            continue
        i += 1
    tops = []
    for i in cand:
        if v[i - 2] < v[i + 3] - 4.0:
            tops.append(i)
    out = []
    for ti in tops:
        fill = sorted(v[ti + 2:ti + 30])
        fill = fill[len(fill) // 2]
        bi = None
        for j in range(ti + 40, min(len(v) - 2, ti + 130)):
            if v[j] < fill - 5.0 and v[j + 1] < fill - 5.0:
                bi = j
                break
        out.append((ys[ti], ys[bi] if bi is not None else None))
    return out


'''
s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")