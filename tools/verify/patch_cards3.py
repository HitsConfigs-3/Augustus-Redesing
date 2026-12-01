"""One-off patch: card bands from the bright 1-2 px top border of each card."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def card_bands(img):")
end = s.index("CARD_NAMES = [")

new = '''def card_bands(img):
    """Row bands of the module cards, from each card's bright 1-2 px top border.

    Every card starts with a light rim (measured at ref x 1330..1360: 38.7 -> 55.7 in one row), the
    brightest feature in that column band, so the tops are found by local prominence; the bottom is
    the first row below the card's own fill level.
    """
    prof = v_prof(img, 1330, 1360, 203, 874)
    v = [value for _, value in prof]
    ys = [y for y, _ in prof]

    def prom(i, k=7):
        w = v[max(0, i - k):i + k + 1]
        return v[i] - min(w)

    tops = []
    i = 3
    while i < len(v) - 3:
        if prom(i) > 8.0 and v[i] >= max(v[max(0, i - 5):i + 6]):
            tops.append(i)
            i += 8
            continue
        i += 1
    out = []
    for ti in tops:
        fill = sorted(v[ti + 2:ti + 32])
        fill = fill[len(fill) // 2]
        bi = None
        for j in range(ti + 40, min(len(v), ti + 130)):
            if v[j] < fill - 5.0:
                bi = j
                break
        if bi is not None:
            out.append((ys[ti], ys[bi]))
    return out


'''
s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")