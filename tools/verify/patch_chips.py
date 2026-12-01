"""One-off patch: replaces the per-chip reporting block in measure_target_content.py."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index('    print("\\n-- 2a. per chip --")')
end = s.index("    return results", start)

new = '''    print("\\n-- 2a. per chip --")
    # pass 1: walls, and top/bottom where the plate really stands out from the band edges
    geo = []
    for i, (a, b) in enumerate(runs):
        left = wall(img, (172, 188), a + 2, side="left")
        right = wall(img, (172, 188), b - 1, side="right")
        cols = (a + int((b - a) * 0.25), a + int((b - a) * 0.75))
        top = edge_y(img, cols, (150, 178), (149, 156), (162, 168), rising=None)
        bot = edge_y(img, cols, (188, 214), (191, 197), (205, 213), rising=None)
        geo.append((left, right, top, bot))
    toks, boks = [], []
    for i, (left, right, top, bot) in enumerate(geo):
        a, b = runs[i]
        fill = img.win_mean(a + 6, a + 14, 163, 169)
        abv = img.win_mean(a + 6, a + 14, 149, 156)
        if abs(fill - abv) > 3.0 and top["y"] is not None and 152 < top["y"] < 166:
            toks.append(top["y"])
        if bot["y"] is not None and 192 < bot["y"] < 208:
            boks.append(bot["y"])
    row_top = sorted(toks)[len(toks) // 2] if toks else None
    row_bot = sorted(boks)[len(boks) // 2] if boks else None
    if row_top:
        print(f"  chip-row top edge    (median of {len(toks)} measurable chips): "
              f"{row_top:.2f} ref = {cy(row_top):.2f} cont")
    if row_bot:
        print(f"  chip-row bottom edge (median of {len(boks)} chips):           "
              f"{row_bot:.2f} ref = {cy(row_bot):.2f} cont")
    if row_top and row_bot:
        print(f"  chip height {row_bot - row_top:.2f} ref = {(row_bot - row_top) / S:.2f} cont")

    results = []
    for i, (a, b) in enumerate(runs):
        name = CHIP_NAMES[i] if i < len(CHIP_NAMES) - 1 else "sliders button"
        if i == len(runs) - 1:
            name = "sliders button" if len(runs) == len(CHIP_NAMES) else f"chip{i}"
        left, right, top_d, bot_d = geo[i]
        top = top_d["y"] if (top_d["y"] is not None and 152 < top_d["y"] < 166) else row_top
        bot = bot_d["y"] if (bot_d["y"] is not None and 192 < bot_d["y"] < 208) else row_bot
        if left is None or right is None or top is None or bot is None:
            print(f"\\n  [{i}] {name}: incomplete edges, skipped")
            continue
        fill = img.colour(int(left) + 5, int(left) + 11, int(top) + 5, int(top) + 11)
        print(f"\\n  [{i}] {name}   (plate run {a}..{b})")
        reg("chip box", left, right, top, bot, f"fill rgb{fill}")
        lp = h_prof(img, 172, 188, int(left) - 8, int(left) + 14)
        rp = h_prof(img, 172, 188, int(right) - 14, int(right) + 8)
        print(f"    wall levels: L fill {pmed(lp, int(left) + 4, int(left) + 13):.1f} bg "
              f"{pmed(lp, int(left) - 8, int(left) - 2):.1f} | R fill "
              f"{pmed(rp, int(right) - 13, int(right) - 4):.1f} bg "
              f"{pmed(rp, int(right) + 3, int(right) + 8):.1f}")
        rr = fit_radius(left, top, lambda x: top_edge_at(img, x, (top - 7, top - 3),
                                                         (top + 4, top + 10)))
        if rr and rr[1] < 2.0:
            print(f"    corner radius (least squares): {rr[0]:.1f} ref = {rr[0] / S:.2f} cont "
                  f"(rms {rr[1]:.2f} px)")
        else:
            print(f"    corner radius: top edge too soft to fit; plate is a pill, so "
                  f"r = height/2 = {(bot - top) / 2:.2f} ref = {(bot - top) / 2 / S:.2f} cont")
        inner = ink_box(img, int(left) + 3, int(right) - 3, int(top) + 4, int(bot) - 4,
                        frac=0.55)
        good = inner and None not in (inner["left"], inner["right"], inner["top"],
                                      inner["bottom"])
        if good:
            icol, inum = img.ink_colour(int(left) + 3, int(right) - 3, int(top) + 4,
                                        int(bot) - 4, inner["thr"])
            print(f"    ink (icon+label)  ref x {inner['left']:.2f}..{inner['right']:.2f}"
                  f"  y {inner['top']:.2f}..{inner['bottom']:.2f}   rgb{icol}")
            cols2 = [(x, max(img.l(x, y) for y in range(int(inner["top"]),
                                                        int(inner["bottom"]) + 1)))
                     for x in range(int(inner["left"]), int(inner["right"]))]
            hits = [x for x, v in cols2 if v >= inner["thr"]]
            gaps = []
            for j in range(1, len(hits)):
                if hits[j] - hits[j - 1] > 1:
                    gaps.append((hits[j] - hits[j - 1], hits[j - 1], hits[j]))
            gaps = [g for g in gaps if g[1] < left + (right - left) * 0.6]
            icon = label = None
            if gaps:
                g = max(gaps)
                icon = ink_box(img, int(left) + 3, g[1] + 1, int(top) + 4, int(bot) - 4,
                               frac=0.55)
                label = ink_box(img, g[2], int(right) - 3, int(top) + 4, int(bot) - 4,
                                frac=0.55)
                if icon and None not in (icon["left"], icon["right"]):
                    print(f"    icon  ref x {icon['left']:8.2f}..{icon['right']:8.2f} "
                          f"(w {icon['right'] - icon['left']:5.2f} = "
                          f"{(icon['right'] - icon['left']) / S:4.2f} cont)  y "
                          f"{icon['top']:7.2f}..{icon['bottom']:7.2f} (h "
                          f"{(icon['bottom'] - icon['top']) / S:4.2f} cont)")
                if label and icon and None not in (label["left"], label["right"],
                                                   label["top"], label["bottom"]):
                    lcol, _ = img.ink_colour(g[2], int(right) - 3, int(top) + 4, int(bot) - 4,
                                             label["thr"])
                    print(f"    label ref x {label['left']:8.2f}..{label['right']:8.2f} "
                          f"(w {label['right'] - label['left']:5.2f}) y {label['top']:7.2f}.."
                          f"{label['bottom']:7.2f} (h {(label['bottom'] - label['top']) / S:4.2f}"
                          f" cont) rgb{lcol}")
                    print(f"    icon->label gap ref {label['left'] - icon['right']:.2f} = "
                          f"{(label['left'] - icon['right']) / S:.2f} cont")
            print(f"    left padding to ink ref {hits[0] - left:.2f} = {(hits[0] - left) / S:.2f}"
                  f" cont; right padding ref {right - (hits[-1] + 1):.2f} = "
                  f"{(right - (hits[-1] + 1)) / S:.2f} cont")
        else:
            print("    ink box: not measurable (glyph contrast too low in this window)")
        results.append((name, left, right, top, bot))

    print("\\n-- 2b. row height / pitch --")
    if results:
        tops = sorted(r[3] for r in results)
        bots = sorted(r[4] for r in results)
        t = tops[len(tops) // 2]
        bo = bots[len(bots) // 2]
        print(f"    chip top median    {t:.2f} ref = {cy(t):.2f} cont")
        print(f"    chip bottom median {bo:.2f} ref = {cy(bo):.2f} cont")
        print(f"    chip height        {bo - t:.2f} ref = {(bo - t) / S:.2f} cont")
        print("\\n    chip gaps (ref / cont):")
        for i in range(len(results) - 1):
            g = results[i + 1][1] - results[i][2]
            print(f"      {results[i][0]:>14s} -> {results[i + 1][0]:<14s} {g:6.2f} / {g / S:5.2f}")
        print(f"    first chip left  {results[0][1]:.2f} ref = {cx(results[0][1]):.2f} cont")
        print(f"    last chip right {results[-1][2]:.2f} ref = {cx(results[-1][2]):.2f} cont")
        print(f"    first chip top   {results[0][3]:.2f} ref = {cy(results[0][3]):.2f} cont")
'''

s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")