"""One-off patch: card bands from a slowly-adapting percentile of the row profile."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def card_bands(img):")
end = s.index("CARD_NAMES = [")

new = '''def card_bands(img):
    """Row bands of the module cards.

    The card fill is 6-9 levels above the gap fill and both drift downward with the glass gradient,
    so the threshold adapts: the gap level is the 12th percentile of the row profile over a +-45 row
    window (a 77-row card with 10-row gaps puts the gap rows at ~12 % of any such window).
    """
    prof = v_prof(img, 1330, 1360, 203, 874)
    v = [value for _, value in prof]
    out, cur = [], None
    for i, (y, value) in enumerate(prof):
        w = sorted(v[max(0, i - 45):i + 46])
        gap = w[int(len(w) * 0.12)]
        if value > gap + 5.5:
            if cur is None:
                cur = [y, y]
            else:
                cur[1] = y
        else:
            if cur is not None and cur[1] - cur[0] > 40:
                out.append(tuple(cur))
            cur = None
    if cur and cur[1] - cur[0] > 40:
        out.append(tuple(cur))
    return out


'''
s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")