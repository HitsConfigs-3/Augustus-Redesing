"""One-off patch: fixes wall() direction and replaces sec_cards with a complete version."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()

# --- fix wall() rising direction -------------------------------------------------------------
old = """        if vo is None or vi is None:
            continue
        x = cross(prof, (vo + vi) / 2.0, rising=(vi > vo))"""
new = """        if vo is None or vi is None:
            continue
        rising = (vi > vo) if side == "left" else (vi < vo)
        x = cross(prof, (vo + vi) / 2.0, rising=rising)"""
assert old in s
s = s.replace(old, new, 1)

# --- replace sec_cards -----------------------------------------------------------------------
start = s.index("def sec_cards(img, n_report=5):")
end = s.index("# =============================================================================================\n# 4. SCROLLBAR")

new_cards = '''def sec_cards(img, n_report=5):
    print("\\n=================== 3. MODULE CARDS ===================")
    bands = card_bands(img)
    print("  card bands (ref y, detected from the top-rim brightness step):")
    for i, (a, b) in enumerate(bands):
        print(f"    {i + 1}: {a}..{b}")

    geo = []
    for i, (ya, yb) in enumerate(bands):
        if yb is None:
            yb = ya + 70
        top = edge_y(img, (1330, 1360), (ya - 5, ya + 5), (ya - 6, ya - 2), (ya + 3, ya + 8),
                     rising=True)["y"]
        bot = edge_y(img, (1330, 1360), (yb - 5, yb + 5), (yb - 8, yb - 4), (yb + 3, yb + 8),
                     rising=False)["y"]
        rows = (int(top) + 4, int(top) + 11)
        left = wall(img, rows, 424, side="left")
        right = wall(img, rows, 1519, side="right")
        if top is None:
            top = ya - 1.0
        if bot is None:
            bot = yb + 0.5
        geo.append((top, bot, left, right))

    fills = []
    for i, (top, bot, left, right) in enumerate(geo):
        name = CARD_NAMES[i] if i < len(CARD_NAMES) else f"row {i + 1}"
        fill = img.colour(1290, 1330, int(top) + 18, int(top) + 34)
        fills.append((name, fill, top, bot))
        if i >= n_report or left is None or right is None:
            continue
        print(f"\\n  --- card {i + 1}: {name} ---")
        reg("card box", left, right, top, bot, f"fill rgb{fill}")
        rr = fit_radius(left, top, lambda x: top_edge_at(img, x, (top - 6, top - 2),
                                                         (top + 4, top + 10)))
        if rr:
            print(f"    corner radius (least squares): {rr[0]:.1f} ref = {rr[0] / S:.2f} cont "
                  f"(rms {rr[1]:.2f} px)")
        print(f"    top rim rows (x 1330..1360): "
              + "  ".join(f"{int(top) + k}:{img.row_mean(int(top) + k, 1330, 1360):.1f}"
                          for k in (-2, -1, 0, 1, 2)))
        # ---- badge first (chroma), so it does not pollute the name's ink box
        bb = mask_bbox(img, int(left) + 100, int(left) + 330, int(top) + 6, int(top) + 34, PURPLE)
        nm_right = int(left) + 320 if not bb else bb["left"] - 4
        nm = ink_box(img, int(left) + 12, nm_right, int(top) + 5, int(top) + 34)
        if nm and None not in (nm["left"], nm["right"], nm["top"], nm["bottom"]):
            ncol, _ = img.ink_colour(int(left) + 12, nm_right, int(top) + 5, int(top) + 34,
                                     nm["thr"])
            regb("module name ink", nm, f"rgb{ncol}")
            cap = ink_box(img, nm["left"] - 1, nm["left"] + 14, int(top) + 5, int(top) + 34)
            regb("  1st cap letter", cap)
        if bb:
            bcol, _ = img.chroma_colour(bb["left"] + 2, bb["left"] + 10, bb["top"] + 2,
                                        bb["bottom"] - 2, PURPLE)
            reg("badge box", bb["left"], bb["right"], bb["top"], bb["bottom"],
                f"fill rgb{bcol}")
            if nm and nm["right"]:
                print(f"    name -> badge gap ref {bb['left'] - nm['right']:.2f} = "
                      f"{(bb['left'] - nm['right']) / S:.2f} cont")
            bt = ink_box(img, bb["left"] + 3, bb["right"] - 3, bb["top"] + 1, bb["bottom"] - 1,
                         frac=0.6)
            if bt and None not in (bt["left"], bt["right"], bt["top"], bt["bottom"]):
                tcol, _ = img.ink_colour(bb["left"] + 3, bb["right"] - 3, bb["top"] + 1,
                                         bb["bottom"] - 1, bt["thr"])
                regb("badge text ink", bt, f"rgb{tcol}")
        de = ink_box(img, int(left) + 12, int(right) - 30, int(top) + 46, int(bot) - 3)
        if de and None not in (de["left"], de["right"], de["top"], de["bottom"]):
            dcol, _ = img.ink_colour(int(left) + 12, int(right) - 30, int(top) + 46,
                                     int(bot) - 3, de["thr"])
            regb("description ink", de, f"rgb{dcol}")
        gb = ink_box(img, int(right) - 135, int(right) - 95, int(top) + 8, int(bot) - 8)
        if gb and None not in (gb["left"], gb["right"], gb["top"], gb["bottom"]):
            gcol, _ = img.ink_colour(int(right) - 135, int(right) - 95, int(top) + 8,
                                     int(bot) - 8, gb["thr"])
            regb("gear ink", gb, f"rgb{gcol}")
            print(f"    gear centre ref ({((gb['left'] + gb['right']) / 2):.2f},"
                  f"{((gb['top'] + gb['bottom']) / 2):.2f}) = cont "
                  f"({cx((gb['left'] + gb['right']) / 2):.2f},"
                  f"{cy((gb['top'] + gb['bottom']) / 2):.2f})")
            print(f"    gear ink size {gb['right'] - gb['left']:.2f} x "
                  f"{gb['bottom'] - gb['top']:.2f} ref = {(gb['right'] - gb['left']) / S:.2f} x "
                  f"{(gb['bottom'] - gb['top']) / S:.2f} cont")
        tb = mask_bbox(img, int(right) - 95, int(right) + 6, int(top) + 4, int(bot) - 4, PURPLE)
        kb = mask_bbox(img, int(right) - 95, int(right) + 6, int(top) + 4, int(bot) - 4, WHITE)
        if tb:
            tcol, _ = img.chroma_colour(tb["left"] + 2, tb["left"] + 10,
                                        (tb["top"] + tb["bottom"]) // 2 - 1,
                                        (tb["top"] + tb["bottom"]) // 2 + 2, PURPLE)
            reg("toggle track", tb["left"], tb["right"], tb["top"], tb["bottom"],
                f"on-fill rgb{tcol}")
            print(f"    track radius (pill) = height/2 = {(tb['bottom'] - tb['top']) / 2:.2f} ref "
                  f"= {(tb['bottom'] - tb['top']) / 2 / S:.2f} cont")
        if kb:
            kcol, _ = img.chroma_colour(kb["left"], kb["right"], kb["top"], kb["bottom"], WHITE)
            reg("toggle knob", kb["left"], kb["right"], kb["top"], kb["bottom"], f"rgb{kcol}")
            print(f"    knob diameter ref {((kb['right'] - kb['left']) + (kb['bottom'] - kb['top'])) / 2:.2f}"
                  f" = {((kb['right'] - kb['left']) + (kb['bottom'] - kb['top'])) / 2 / S:.2f} cont")
            if tb:
                print(f"    knob insets: right {tb['right'] - kb['right']:.2f}, top "
                      f"{kb['top'] - tb['top']:.2f}, bottom {tb['bottom'] - kb['bottom']:.2f} ref")
        if gb and tb:
            print(f"    gear right -> track left gap {tb['left'] - gb['right']:.2f} ref = "
                  f"{(tb['left'] - gb['right']) / S:.2f} cont")
        print(f"    card height {(bot - top):.2f} ref = {(bot - top) / S:.2f} cont; "
              f"card right -> content right (ref 1519/1556)")

    print("\\n-- 3g. pitch / gaps --")
    for i in range(len(geo) - 1):
        gap = geo[i + 1][0] - geo[i][1]
        pitch = geo[i + 1][0] - geo[i][0]
        print(f"    card {i + 1} -> {i + 2}: gap {gap:6.2f} ref = {gap / S:5.2f} cont;"
              f"  pitch {pitch:6.2f} ref = {pitch / S:5.2f} cont;  height "
              f"{geo[i + 1][1] - geo[i + 1][0]:6.2f} ref = {(geo[i + 1][1] - geo[i + 1][0]) / S:5.2f} cont")
    print("\\n-- 3h. card fills (is one row highlighted?) --")
    base = fills[0][1]
    for name, fill, top, bot in fills:
        print(f"    {name:>12s} top {top:7.2f} fill rgb{fill} lum {lum(fill):.1f}  "
              f"delta vs card 1 ({fill[0] - base[0]:+d},{fill[1] - base[1]:+d},"
              f"{fill[2] - base[2]:+d})")
    return geo


'''
s = s[:start] + new_cards + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")