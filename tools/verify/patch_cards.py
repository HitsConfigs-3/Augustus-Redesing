"""One-off patch: card band detection from edge derivatives instead of an absolute threshold."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def card_bands(img):")
end = s.index("CARD_NAMES = [")

new = '''def card_bands(img):
    """Row bands of the module cards.

    The card fill is only 4-8 levels above the gap fill and both drift downward with the glass
    gradient, so an absolute threshold is unreliable. The card top/bottom edges are sharp steps
    (16 levels in one row at the top), so the bands are found from those edges instead.
    """
    prof = v_prof(img, 1330, 1360, 205, 872)
    v = [value for _, value in prof]
    ys = [y for y, _ in prof]
    d = [0.0] * len(v)
    for i in range(2, len(v) - 2):
        d[i] = (v[i + 2] - v[i - 2]) / 4.0
    sm = [sum(d[max(0, i - 1):i + 2]) / len(d[max(0, i - 1):i + 2]) for i in range(len(d))]
    tops, bots = [], []
    i = 2
    while i < len(sm) - 2:
        if sm[i] > 4.0 and sm[i] >= max(sm[max(0, i - 6):i + 7]):
            tops.append(ys[i])
            i += 6
            continue
        i += 1
    i = 2
    while i < len(sm) - 2:
        if sm[i] < -3.0 and sm[i] <= min(sm[max(0, i - 6):i + 7]):
            bots.append(ys[i])
            i += 6
            continue
        i += 1
    print(f"  card top edges (ref y): {tops}")
    print(f"  card bottom edges (ref y): {bots}")
    out = []
    for t in tops:
        cand = [b for b in bots if 40 < b - t < 120]
        if cand:
            out.append((t, min(cand)))
    return out


'''
s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched cards bands")