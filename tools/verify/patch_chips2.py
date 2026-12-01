"""One-off patch: replaces sec_chips with a pill-aware version."""

import io
import re

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def sec_chips(img):")
end = s.index("# =============================================================================================\n# 3. MODULE CARDS")

new = '''def sec_chips(img):
    print("\\n=================== 2. CHIP ROW ===================")
    print("  method: chip plates are pills. The vertical extent is measured where the plate")
    print("  contrast is strongest; the walls are measured on glyph-free rows just above the")
    print("  bottom edge and corrected by the circular inset of the pill at those rows.")

    # ---- candidate plate columns: a chip column is brighter than the bg BELOW it ----------
    def score(x):
        inside = img.win_mean(x, x + 1, 192, 200)
        below = img.win_mean(x, x + 1, 205, 213)
        return inside - below

    runs, cur = [], None
    for x in range(404, 1556):
        if score(x) > 3.5:
            if cur is None:
                cur = [x, x]
            else:
                cur[1] = x
        else:
            if cur is not None and cur[1] - cur[0] >= 38:
                runs.append(tuple(cur))
            cur = None
    if cur and cur[1] - cur[0] >= 38:
        runs.append(tuple(cur))
    print(f"\\n  raw plate runs: " + ", ".join(f"{a}..{b}" for a, b in runs))

    # ---- vertical extent: per chip where measurable, then the row median -------------------
    tops, bots = [], []
    for a, b in runs:
        c = (a + int((b - a) * 0.25), a + int((b - a) * 0.75))
        t = edge_y(img, c, (150, 178), (149, 156), (162, 168), rising=None)["y"]
        bo = edge_y(img, c, (188, 214), (191, 197), (205, 213), rising=None)["y"]
        fill = img.win_mean(a + 6, a + 14, 163, 169)
        abv = img.win_mean(a + 6, a + 14, 149, 156)
        if t is not None and 152 < t < 166 and abs(fill - abv) > 3.0:
            tops.append(t)
        if bo is not None and 192 < bo < 208:
            bots.append(bo)
    row_top = sorted(tops)[len(tops) // 2]
    row_bot = sorted(bots)[len(bots) // 2]
    yc = (row_top + row_bot) / 2.0
    R = (row_bot - row_top) / 2.0
    print(f"  chip-row top    {row_top:.2f} ref = {cy(row_top):.2f} cont   "
          f"({len(tops)} chips measurable)")
    print(f"  chip-row bottom {row_bot:.2f} ref = {cy(row_bot):.2f} cont   "
          f"({len(bots)} chips measurable)")
    print(f"  chip height     {row_bot - row_top:.2f} ref = {(row_bot - row_top) / S:.2f} cont")
    print(f"  pill radius     r = height/2 = {R:.2f} ref = {R / S:.2f} cont "
          f"(fully rounded ends)")

    wall_rows = (191, 197)
    dy = abs((wall_rows[0] + wall_rows[1] - 1) / 2.0 - yc)
    inset = R - (R * R - min(R, dy) ** 2) ** 0.5
    print(f"  wall rows {wall_rows[0]}..{wall_rows[1]} sit dy={dy:.2f} from the pill centre, so "
          f"they are inset {inset:.2f} ref px from the widest point; corrected below.")

    results = []
    for i, (a, b) in enumerate(runs):
        name = "sliders button" if i == len(runs) - 1 and len(runs) == len(CHIP_NAMES) \\
            else (CHIP_NAMES[i] if i < len(CHIP_NAMES) - 1 else f"chip{i}")
        wl = wall(img, wall_rows, a + 5, side="left", half=6, pad=7)
        wr = wall(img, wall_rows, b - 4, side="right", half=6, pad=7)
        if wl is None or wr is None:
            print(f"\\n  [{i}] {name}: walls unmeasurable, skipped")
            continue
        left = wl - inset
        right = wr + inset
        fill = img.colour(int(wl) + 2, int(wl) + 8, int(row_top) + 5, int(row_top) + 11)
        print(f"\\n  [{i}] {name}")
        reg("chip box", left, right, row_top, row_bot, f"fill rgb{fill}")
        lip = h_prof(img, wall_rows[0], wall_rows[1], int(wl) - 9, int(wl) + 9)
        rip = h_prof(img, wall_rows[0], wall_rows[1], int(wr) - 9, int(wr) + 9)
        print(f"    wall rows: L in {pmed(lip, int(wl) + 2, int(wl) + 8):.1f} out "
              f"{pmed(lip, int(wl) - 9, int(wl) - 2):.1f} | R in "
              f"{pmed(rip, int(wr) - 8, int(wr) - 2):.1f} out "
              f"{pmed(rip, int(wr) + 2, int(wr) + 9):.1f}")
        # 1 px border: the maximum of the profile inside the wall window
        lmax = max((v, x) for x, v in lip)
        rmax = max((v, x) for x, v in rip)
        print(f"    1px rim highlight: left peak {lmax[0]:.1f} at x {lmax[1]} "
              f"(fill {pmed(lip, int(wl) + 2, int(wl) + 8):.1f}), right peak {rmax[0]:.1f} at x "
              f"{rmax[1]}")
        inner = ink_box(img, int(left) + 6, int(right) - 6, int(row_top) + 5,
                        int(row_bot) - 5, frac=0.55)
        if inner and None not in (inner["left"], inner["right"], inner["top"], inner["bottom"]):
            icol, _ = img.ink_colour(int(left) + 6, int(right) - 6, int(row_top) + 5,
                                     int(row_bot) - 5, inner["thr"])
            print(f"    ink (icon+label)  ref x {inner['left']:.2f}..{inner['right']:.2f}"
                  f"  y {inner['top']:.2f}..{inner['bottom']:.2f}   rgb{icol}")
            spans = [(x, max(img.l(x, y) for y in range(int(row_top) + 5, int(row_bot) - 4)))
                     for x in range(int(left) + 6, int(right) - 5)]
            hits = [x for x, v in spans if v >= inner["thr"]]
            clusters = []
            st = hits[0]
            for j in range(1, len(hits)):
                if hits[j] - hits[j - 1] > 2:
                    clusters.append((st, hits[j - 1]))
                    st = hits[j]
            clusters.append((st, hits[-1]))
            print(f"    ink clusters (ref x): {clusters}")
            if len(clusters) >= 2:
                big = max(range(1, len(clusters)),
                          key=lambda k: clusters[k][0] - clusters[k - 1][1])
                icon_r = clusters[big - 1][1]
                label_l = clusters[big][0]
                icon = ink_box(img, int(left) + 6, icon_r + 1, int(row_top) + 5,
                               int(row_bot) - 5, frac=0.55)
                label = ink_box(img, label_l, int(right) - 5, int(row_top) + 5,
                                int(row_bot) - 5, frac=0.55)
                if icon and None not in (icon["left"], icon["right"]):
                    print(f"    icon  ref x {icon['left']:8.2f}..{icon['right']:8.2f} "
                          f"(w {icon['right'] - icon['left']:5.2f} = "
                          f"{(icon['right'] - icon['left']) / S:4.2f} cont)  y "
                          f"{icon['top']:7.2f}..{icon['bottom']:7.2f} "
                          f"(h {(icon['bottom'] - icon['top']) / S:4.2f} cont)")
                if label and None not in (label["left"], label["right"], label["top"],
                                          label["bottom"]):
                    lcol, _ = img.ink_colour(label_l, int(right) - 5, int(row_top) + 5,
                                             int(row_bot) - 5, label["thr"])
                    print(f"    label ref x {label['left']:8.2f}..{label['right']:8.2f} "
                          f"(w {label['right'] - label['left']:5.2f}) y {label['top']:7.2f}.."
                          f"{label['bottom']:7.2f} (h {(label['bottom'] - label['top']) / S:4.2f}"
                          f" cont) rgb{lcol}")
                    if icon and icon["right"]:
                        print(f"    icon->label gap ref {label['left'] - icon['right']:.2f} = "
                              f"{(label['left'] - icon['right']) / S:.2f} cont")
            print(f"    padding: left to ink {hits[0] - left:.2f} ref "
                  f"({(hits[0] - left) / S:.2f} cont); right "
                  f"{right - (hits[-1] + 1):.2f} ref ({((right - (hits[-1] + 1)) / S):.2f} cont)")
        results.append((name, left, right, row_top, row_bot))

    print("\\n-- 2b. chips: widths, gaps, extents --")
    for name, l, r, t, bo in results:
        print(f"    {name:>14s} ref x {l:8.2f}..{r:8.2f} w {r - l:6.2f} | cont x "
              f"{cx(l):7.2f}..{cx(r):7.2f} w {(r - l) / S:6.2f}")
    if results:
        print("\\n    gaps (ref / cont):")
        for i in range(len(results) - 1):
            g = results[i + 1][1] - results[i][2]
            print(f"      {results[i][0]:>14s} -> {results[i + 1][0]:<14s} {g:6.2f} / {g / S:5.2f}")
        gs = [results[i + 1][1] - results[i][2] for i in range(len(results) - 1)]
        gs2 = sorted(gs)
        print(f"    gap median {gs2[len(gs2) // 2]:.2f} ref = {gs2[len(gs2) // 2] / S:.2f} cont")
        print(f"    first chip left  {results[0][1]:.2f} ref = {cx(results[0][1]):.2f} cont")
        print(f"    last chip right {results[-1][2]:.2f} ref = {cx(results[-1][2]):.2f} cont")
        print(f"    row top {results[0][3]:.2f} ref = {cy(results[0][3]):.2f} cont ; "
              f"row bottom {results[0][4]:.2f} ref = {cy(results[0][4]):.2f} cont")
    return results


'''

s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched chips")