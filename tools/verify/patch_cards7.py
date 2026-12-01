"""One-off patch: fix card sub-windows and add chroma-based sub-pixel edges for badge / toggle."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()

# ---- helper: chroma profile + sub-pixel edge ------------------------------------------------
helper = '''def chroma_edge_x(img, rows, scan, outside, inside, score, rising=None):
    prof = [(x, sum(score(img.px[x, y]) for y in range(int(rows[0]), int(rows[1])))
             / float(int(rows[1]) - int(rows[0]))) for x in range(int(scan[0]), int(scan[1]))]
    vo = pmed(prof, *outside)
    vi = pmed(prof, *inside)
    if vo is None or vi is None:
        return None
    if rising is None:
        rising = vi > vo
    return cross(prof, (vo + vi) / 2.0, rising=rising)


def chroma_edge_y(img, cols, scan, outside, inside, score, rising=None):
    prof = [(y, sum(score(img.px[x, y]) for x in range(int(cols[0]), int(cols[1])))
             / float(int(cols[1]) - int(cols[0]))) for y in range(int(scan[0]), int(scan[1]))]
    vo = pmed(prof, *outside)
    vi = pmed(prof, *inside)
    if vo is None or vi is None:
        return None
    if rising is None:
        rising = vi > vo
    return cross(prof, (vo + vi) / 2.0, rising=rising)


'''
s = s.replace("def ink_box(img, x0, x1, y0, y1, frac=0.5):", helper + "def ink_box(img, x0, x1, y0, y1, frac=0.5):", 1)

# ---- PURPLE / WHITE helpers already defined; add purple score ------------------------------
s = s.replace("PURPLE = lambda p: p[2] - p[1] > 40 and p[2] > 70          # noqa: E731",
              "PURPLE = lambda p: p[2] - p[1] > 40 and p[2] > 70          # noqa: E731\n"
              "PSCORE = lambda p: float(p[2]) - float(p[1])                # noqa: E731\n"
              "LSCORE = lambda p: lum(p)                                   # noqa: E731", 1)

# ---- name / badge / description windows ---------------------------------------------------
s = s.replace(
    'bb = mask_bbox(img, int(left) + 100, int(left) + 330, int(top) + 6, int(top) + 34, PURPLE)',
    'bb = mask_bbox(img, int(left) + 100, int(left) + 330, int(top) + 8, int(top) + 38, PURPLE)',
    1)
s = s.replace(
    'nm = ink_box(img, int(left) + 12, nm_right, int(top) + 5, int(top) + 34)',
    'nm = ink_box(img, int(left) + 12, nm_right, int(top) + 8, int(top) + 42)', 1)
s = s.replace(
    'ncol, _ = img.ink_colour(int(left) + 12, nm_right, int(top) + 5, int(top) + 34,\n                                     nm["thr"])',
    'ncol, _ = img.ink_colour(int(left) + 12, nm_right, int(top) + 8, int(top) + 42,\n                                     nm["thr"])',
    1)
s = s.replace(
    'cap = ink_box(img, nm["left"] - 1, nm["left"] + 14, int(top) + 5, int(top) + 34)',
    'cap = ink_box(img, nm["left"] - 1, nm["left"] + 14, int(top) + 8, int(top) + 42)', 1)
s = s.replace(
    'de = ink_box(img, int(left) + 12, int(right) - 30, int(top) + 46, int(bot) - 3)',
    'de = ink_box(img, int(left) + 12, int(right) - 150, int(top) + 44, int(bot) - 4)', 1)
s = s.replace(
    'dcol, _ = img.ink_colour(int(left) + 12, int(right) - 30, int(top) + 46,\n                                     int(bot) - 3, de["thr"])',
    'dcol, _ = img.ink_colour(int(left) + 12, int(right) - 150, int(top) + 44,\n                                     int(bot) - 4, de["thr"])',
    1)

# ---- sub-pixel badge box ------------------------------------------------------------------
old_badge = '''            reg("badge box", bb["left"], bb["right"], bb["top"], bb["bottom"],
                f"fill rgb{bcol}")'''
new_badge = '''            rows_b = (int(top) + 10, int(top) + 34)
            bl = chroma_edge_x(img, rows_b, (bb["left"] - 8, bb["left"] + 8),
                               (bb["left"] - 8, bb["left"] - 3),
                               (bb["left"] + 3, bb["left"] + 8), PSCORE)
            br = chroma_edge_x(img, rows_b, (bb["right"] - 8, bb["right"] + 8),
                               (bb["right"] - 8, bb["right"] - 3),
                               (bb["right"] + 3, bb["right"] + 8), PSCORE, rising=False)
            cols_b = (int(left) + 150, int(left) + 260)
            bt_ = chroma_edge_y(img, (bl + 4, bl + 30), (bb["top"] - 7, bb["top"] + 7),
                                (bb["top"] - 7, bb["top"] - 2), (bb["top"] + 3, bb["top"] + 7),
                                PSCORE)
            bb_ = chroma_edge_y(img, (bl + 4, bl + 30), (bb["bottom"] - 7, bb["bottom"] + 7),
                                (bb["bottom"] - 7, bb["bottom"] - 2),
                                (bb["bottom"] + 3, bb["bottom"] + 7), PSCORE, rising=False)
            reg("badge box", bl, br, bt_, bb_, f"fill rgb{bcol}")'''
assert old_badge in s
s = s.replace(old_badge, new_badge, 1)

# ---- sub-pixel toggle track + knob --------------------------------------------------------
old_track = '''            reg("toggle track", tb["left"], tb["right"], tb["top"], tb["bottom"],
                f"on-fill rgb{tcol}")'''
new_track = '''            rows_t = (int(top) + 18, int(bot) - 18)
            tl = chroma_edge_x(img, rows_t, (tb["left"] - 8, tb["left"] + 8),
                               (tb["left"] - 8, tb["left"] - 3),
                               (tb["left"] + 3, tb["left"] + 8), PSCORE)
            tr = chroma_edge_x(img, rows_t, (tb["right"] - 8, tb["right"] + 8),
                               (tb["right"] - 8, tb["right"] - 3),
                               (tb["right"] + 3, tb["right"] + 8), PSCORE, rising=False)
            tt = chroma_edge_y(img, (tl + 6, tl + 20), (tb["top"] - 7, tb["top"] + 7),
                               (tb["top"] - 7, tb["top"] - 2), (tb["top"] + 3, tb["top"] + 7),
                               PSCORE)
            tbo = chroma_edge_y(img, (tl + 6, tl + 20), (tb["bottom"] - 7, tb["bottom"] + 7),
                                (tb["bottom"] - 7, tb["bottom"] - 2),
                                (tb["bottom"] + 3, tb["bottom"] + 7), PSCORE, rising=False)
            if tl is not None and tr is not None and tt is not None and tbo is not None:
                reg("toggle track", tl, tr, tt, tbo, f"on-fill rgb{tcol}")
            else:
                reg("toggle track", tb["left"], tb["right"], tb["top"], tb["bottom"],
                    f"on-fill rgb{tcol}")'''
assert old_track in s
s = s.replace(old_track, new_track, 1)

old_knob = '''            reg("toggle knob", kb["left"], kb["right"], kb["top"], kb["bottom"], f"rgb{kcol}")'''
new_knob = '''            rows_k = (int(top) + 18, int(bot) - 18)
            kl = chroma_edge_x(img, rows_k, (kb["left"] - 7, kb["left"] + 7),
                               (kb["left"] - 7, kb["left"] - 2),
                               (kb["left"] + 2, kb["left"] + 7), LSCORE)
            kr = chroma_edge_x(img, rows_k, (kb["right"] - 7, kb["right"] + 7),
                               (kb["right"] + 2, kb["right"] + 7),
                               (kb["right"] - 7, kb["right"] - 2), LSCORE, rising=False)
            cols_k = (int(kb["left"]) + 6, int(kb["right"]) - 6)
            kt = chroma_edge_y(img, cols_k, (kb["top"] - 7, kb["top"] + 7),
                               (kb["top"] - 7, kb["top"] - 2), (kb["top"] + 2, kb["top"] + 7),
                               LSCORE)
            kbo = chroma_edge_y(img, cols_k, (kb["bottom"] - 7, kb["bottom"] + 7),
                                (kb["bottom"] + 2, kb["bottom"] + 7),
                                (kb["bottom"] - 7, kb["bottom"] - 2), LSCORE, rising=False)
            if None in (kl, kr, kt, kbo):
                reg("toggle knob", kb["left"], kb["right"], kb["top"], kb["bottom"], f"rgb{kcol}")
            else:
                reg("toggle knob", kl, kr, kt, kbo, f"rgb{kcol}")'''
assert old_knob in s
s = s.replace(old_knob, new_knob, 1)

io.open(P, "w", encoding="utf-8").write(s)
print("patched")