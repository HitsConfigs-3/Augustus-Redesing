"""Sub-pixel measurement of the target content column: header, chip row, module cards, scrollbar.

WHY: the content column of the redesign target must be rebuilt from measured numbers rather than from
an impression of the screenshot, and the screenshot is a soft, grainy render of a translucent panel
over a bright world, so naive thresholding is off by 1-3 px. Every edge reported here is a 50 %-
intensity crossing taken from a profile that crosses the feature but no glyph; low-contrast or blurred
edges are called out in the output instead of being silently trusted.

Values are printed twice: reference px (ref) and content px (cont). Content coordinates are measured
from the panel's own top-left corner (panel_left=116, panel_top=78), matching the established sidebar
work, so the rail occupies cont x 0..228 and the content column starts at cont x 228.

Output: stdout report + dist/target-content-zoom.png (annotated crop for re-measuring).
Run:    python measure_target_content.py [all|header|chips|cards|scroll|bg]   (from tools/verify)
"""

import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
REF = os.path.join(WORKSPACE, "Redesing Visual", "NuevaInterfazAugustus.png")
ZOOM_OUT = os.path.join(WORKSPACE, "dist", "target-content-zoom.png")

PANEL_LEFT, PANEL_TOP = 116, 78
SEAM_X = 397
RAIL_CONTENT_W = 228.0
S = (SEAM_X - PANEL_LEFT) / RAIL_CONTENT_W          # ref px per content px


def lum(p):
    return (p[0] + p[1] + p[2]) / 3.0


class Img:
    def __init__(self, path):
        self.im = Image.open(path).convert("RGB")
        self.px = self.im.load()
        self.w, self.h = self.im.size

    def p(self, x, y):
        x = max(0, min(self.w - 1, int(round(x))))
        y = max(0, min(self.h - 1, int(round(y))))
        return self.px[x, y]

    def l(self, x, y):
        return lum(self.p(x, y))

    def row_mean(self, y, x0, x1):
        vals = [lum(self.px[x, int(y)]) for x in range(int(x0), int(x1))]
        return sum(vals) / len(vals) if vals else 0.0

    def col_mean(self, x, y0, y1):
        vals = [lum(self.px[int(x), y]) for y in range(int(y0), int(y1))]
        return sum(vals) / len(vals) if vals else 0.0

    def win_mean(self, x0, x1, y0, y1):
        vals = [lum(self.px[x, y])
                for x in range(int(x0), int(x1)) for y in range(int(y0), int(y1))]
        return sum(vals) / len(vals) if vals else 0.0

    def colour(self, x0, x1, y0, y1):
        """Per-channel median over a window: the noise-robust colour of a flat fill."""
        cs = ([], [], [])
        for x in range(int(x0), int(x1)):
            for y in range(int(y0), int(y1)):
                p = self.px[x, y]
                cs[0].append(p[0])
                cs[1].append(p[1])
                cs[2].append(p[2])
        return tuple(sorted(c)[len(c) // 2] for c in cs)

    def ink_colour(self, x0, x1, y0, y1, thr, top=0.25):
        """Per-channel colour of glyph strokes: median of the brightest `top` share of inked px."""
        px_list = [self.px[x, y] for x in range(int(x0), int(x1))
                   for y in range(int(y0), int(y1)) if lum(self.px[x, y]) >= thr]
        if not px_list:
            return None, 0
        px_list.sort(key=lum)
        n = len(px_list)
        core = px_list[max(0, int(n * (1 - top))):]
        cs = ([p[0] for p in core], [p[1] for p in core], [p[2] for p in core])
        return tuple(sorted(c)[len(c) // 2] for c in cs), n

    def chroma_colour(self, x0, x1, y0, y1, pred):
        cs = ([], [], [])
        for x in range(int(x0), int(x1)):
            for y in range(int(y0), int(y1)):
                p = self.px[x, y]
                if pred(p):
                    cs[0].append(p[0])
                    cs[1].append(p[1])
                    cs[2].append(p[2])
        if not cs[0]:
            return None, 0
        n = len(cs[0])
        return tuple(sorted(c)[n // 2] for c in cs), n


def rim_edge_x(img, rows, x_lo, x_hi, drop=3.0):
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


def cross(prof, thr, rising=True, last=False):
    """Sub-pixel crossing of a (pos, value) profile; the last crossing when last=True."""
    out = None
    for i in range(1, len(prof)):
        p0, v0 = prof[i - 1]
        p1, v1 = prof[i]
        hit = None
        if rising and v0 < thr <= v1:
            hit = p0 + (thr - v0) / (v1 - v0) * (p1 - p0)
        elif not rising and v0 > thr >= v1:
            hit = p0 + (thr - v0) / (v1 - v0) * (p1 - p0)
        if hit is not None:
            if not last:
                return hit
            out = hit
    return out


def pmed(prof, a, b):
    vals = sorted(v for p, v in prof if a <= p < b)
    return vals[len(vals) // 2] if vals else None


def h_prof(img, y0, y1, x0, x1):
    return [(x, img.col_mean(x, y0, y1)) for x in range(int(x0), int(x1))]


def v_prof(img, x0, x1, y0, y1):
    return [(y, img.row_mean(y, x0, x1)) for y in range(int(y0), int(y1))]


def edge_x(img, rows, scan, outside, inside, rising=None, last=False):
    lo = min(scan[0], outside[0], inside[0])
    hi = max(scan[1], outside[1], inside[1])
    prof = h_prof(img, rows[0], rows[1], lo, hi)
    vo = pmed(prof, *outside)
    vi = pmed(prof, *inside)
    if vo is None or vi is None:
        return {"x": None, "thr": 0, "outside": vo, "inside": vi}
    thr = (vo + vi) / 2.0
    if rising is None:
        rising = vi > vo
    return {"x": cross(prof, thr, rising=rising, last=last), "thr": thr,
            "outside": vo, "inside": vi}


def edge_y(img, cols, scan, outside, inside, rising=None, last=False):
    lo = min(scan[0], outside[0], inside[0])
    hi = max(scan[1], outside[1], inside[1])
    prof = v_prof(img, cols[0], cols[1], lo, hi)
    vo = pmed(prof, *outside)
    vi = pmed(prof, *inside)
    if vo is None or vi is None:
        return {"y": None, "thr": 0, "outside": vo, "inside": vi}
    thr = (vo + vi) / 2.0
    if rising is None:
        rising = vi > vo
    return {"y": cross(prof, thr, rising=rising, last=last), "thr": thr,
            "outside": vo, "inside": vi}


def wall(img, rows, hint, side="left", half=6, pad=7):
    """Median sub-pixel x of a near-vertical plate wall at a known x, over a row band.

    side="left":  background to the left, plate to the right  -> falling profile in x.
    side="right": plate to the left, background to the right  -> rising profile in x.
    """
    xs = []
    for y in range(int(rows[0]), int(rows[1])):
        if side == "left":
            out_band = (hint - half - pad, hint - half)
            in_band = (hint + half, hint + half + pad)
        else:
            in_band = (hint - half - pad, hint - half)
            out_band = (hint + half, hint + half + pad)
        prof = [(x, img.l(x, y)) for x in range(int(hint - half - pad),
                                                int(hint + half + pad))]
        vo = pmed(prof, *out_band)
        vi = pmed(prof, *in_band)
        if vo is None or vi is None:
            continue
        rising = (vi > vo) if side == "left" else (vi < vo)
        x = cross(prof, (vo + vi) / 2.0, rising=rising)
        if x is not None:
            xs.append(x)
    if not xs:
        return None
    xs.sort()
    return xs[len(xs) // 2]


def strong_edge_x(img, rows, x_lo, x_hi, side="left"):
    """Sub-pixel x of the strongest luminance gradient in a window, averaged over a row band.

    The chip run boundaries are only +-5 px hints (the detection threshold is soft), so the wall is
    located directly from the sharpest step instead of from a chosen threshold level.
    """
    prof = []
    for x in range(int(x_lo), int(x_hi)):
        prof.append((x, img.col_mean(x, rows[0], rows[1])))
    sm = []
    for i, (x, v) in enumerate(prof):
        lo = max(0, i - 1)
        hi = min(len(prof) - 1, i + 1)
        sm.append((x, sum(v2 for _, v2 in prof[lo:hi + 1]) / float(hi - lo + 1)))
    d = []
    for i in range(1, len(sm) - 1):
        d.append((sm[i][0], (sm[i + 1][1] - sm[i - 1][1]) / 2.0))
    if not d:
        return None
    if side == "left":
        cand = [t for t in d if t[1] > 0]
    else:
        cand = [t for t in d if t[1] < 0]
    if not cand:
        return None
    best = max(cand, key=lambda t: abs(t[1]))
    return best[0]


def top_edge_at(img, x, out_band, in_band):
    """Sub-pixel y of a horizontal plate top edge at one column."""
    prof = [(y, img.l(x, y)) for y in range(int(out_band[0]) - 2, int(in_band[1]) + 2)]
    vo = pmed(prof, *out_band)
    vi = pmed(prof, *in_band)
    if vo is None or vi is None:
        return None
    return cross(prof, (vo + vi) / 2.0, rising=(vi > vo))


def fit_radius(x_left, y_top, edge_fn, rmax=26, span=None):
    """Least-squares circular radius from a measured top-left corner curve."""
    if span is None:
        span = int(rmax) + 4
    samples = []
    for i in range(0, span):
        x = x_left + i + 0.9
        y = edge_fn(x)
        if y is not None:
            samples.append((x - x_left, y - y_top))
    best = None
    for R10 in range(40, rmax * 10 + 1):
        R = R10 / 10.0
        err = 0.0
        n = 0
        for dx, dy in samples:
            if dx > R + 2:
                continue
            pred = R - (R * R - max(0.0, R - dx) ** 2) ** 0.5
            err += (dy - pred) ** 2
            n += 1
        if n >= 6:
            err = (err / n) ** 0.5
            if best is None or err < best[1]:
                best = (R, err)
    return best


def chroma_edge_x(img, rows, scan, outside, inside, score, rising=None):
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


def ink_box(img, x0, x1, y0, y1, frac=0.5):
    """Sub-pixel ink box of glyphs: 50 % between the window background and the peak ink."""
    vals = sorted(img.l(x, y) for x in range(int(x0), int(x1))
                  for y in range(int(y0), int(y1)))
    if not vals:
        return None
    bg = vals[int(len(vals) * 0.10)]
    ink = vals[-1]
    if ink - bg < 10:
        return None
    thr = bg + frac * (ink - bg)
    cols = [(x, max(img.l(x, y) for y in range(int(y0), int(y1))))
            for x in range(int(x0), int(x1))]
    rows = [(y, max(img.l(x, y) for x in range(int(x0), int(x1))))
            for y in range(int(y0), int(y1))]
    if max(v for _, v in cols) < thr or max(v for _, v in rows) < thr:
        return None
    return {"left": cross(cols, thr, True), "right": cross(cols, thr, False, True),
            "top": cross(rows, thr, True), "bottom": cross(rows, thr, False, True),
            "bg": bg, "ink": ink, "thr": thr}


def mask_bbox(img, x0, x1, y0, y1, pred, min_run=2):
    xs, ys = [], []
    for x in range(int(x0), int(x1)):
        for y in range(int(y0), int(y1)):
            if pred(img.px[x, y]):
                xs.append(x)
                ys.append(y)
    if not xs:
        return None
    return {"left": min(xs), "right": max(xs) + 1, "top": min(ys), "bottom": max(ys) + 1}


def cx(x):
    return (x - PANEL_LEFT) / S


def cy(y):
    return (y - PANEL_TOP) / S


def reg(tag, lx, rx, ty, by, extra=""):
    if None in (lx, rx, ty, by):
        print(f"    {tag:24s} (incomplete: l={lx} r={rx} t={ty} b={by})")
        return
    w, h = rx - lx, by - ty
    print(f"    {tag:24s} ref x {lx:8.2f}..{rx:8.2f} w {w:7.2f} | y {ty:7.2f}..{by:7.2f} "
          f"h {h:6.2f}")
    print(f"    {'':24s} con x {cx(lx):7.2f}..{cx(rx):7.2f} w {w / S:6.2f} | y {cy(ty):7.2f}.."
          f"{cy(by):7.2f} h {h / S:6.2f}  c=({cx((lx + rx) / 2):.2f},{cy((ty + by) / 2):.2f}) "
          f"{extra}")


def regb(tag, b, extra=""):
    if not b:
        print(f"    {tag:24s} -")
        return
    reg(tag, b["left"], b["right"], b["top"], b["bottom"],
        f"ink {b.get('ink', 0):.0f} bg {b.get('bg', 0):.0f} " + extra)


# =============================================================================================
# 1. HEADER
# =============================================================================================
def sec_header(img):
    print("\n=================== 1. HEADER ===================")
    out = {}

    print("\n-- 1a. back / forward arrows (inside a darker rounded well) --")
    for tag, win, well in [
        ("back arrow", (414, 460), None),
        ("forward arrow", (462, 510), None),
    ]:
        b = ink_box(img, win[0], win[1], 96, 138)
        col, n = img.ink_colour(win[0], win[1], 96, 138, b["thr"])
        regb(tag, b, f"ink rgb{col} n={n}")

    print("\n   arrows well (darker plate):")
    left = wall(img, (110, 120), 406, side="left")
    right = wall(img, (110, 120), 501, side="right")
    top = edge_y(img, (443, 468), (82, 105), (84, 92), (96, 104), rising=False)
    bot = edge_y(img, (443, 468), (126, 152), (96, 104), (137, 145), rising=True)
    reg("arrows well", left, right, top["y"], bot["y"],
        f"fill rgb{img.colour(430, 445, 96, 106)} bg rgb{img.colour(396, 404, 96, 106)}")
    rr = fit_radius(left, top["y"],
                    lambda x: top_edge_at(img, x, (84, 92), (100, 110)))
    if rr:
        print(f"    corner radius (top-left, least squares): {rr[0]:.1f} ref = {rr[0] / S:.2f} "
              f"cont  (rms {rr[1]:.2f} px)")

    print("\n-- 1b. title 'Modules' --")
    t = ink_box(img, 518, 624, 92, 142)
    col, n = img.ink_colour(518, 624, 92, 142, t["thr"])
    regb("title ink", t, f"ink rgb{col}")
    m = ink_box(img, 520, 546, 92, 142)
    regb("'M' (cap height)", m)

    print("\n-- 1c. search field (darker rounded plate) --")
    f_left = wall(img, (110, 120), 1078, side="left")
    f_right = wall(img, (110, 120), 1388, side="right")
    f_top = edge_y(img, (1290, 1360), (82, 105), (84, 90), (96, 104), rising=False)
    f_bot = edge_y(img, (1290, 1360), (122, 152), (96, 104), (138, 146), rising=True)
    reg("search field", f_left, f_right, f_top["y"], f_bot["y"],
        f"fill rgb{img.colour(1290, 1355, 124, 133)}")
    print(f"    vertical: outside above {f_top['outside']:.1f} inside {f_top['inside']:.1f};"
          f" outside below {f_bot['outside']:.1f} inside {f_bot['inside']:.1f}")
    rr = fit_radius(f_left, f_top["y"],
                    lambda x: top_edge_at(img, x, (84, 90), (100, 110)))
    if rr:
        print(f"    corner radius (top-left, least squares): {rr[0]:.1f} ref = {rr[0] / S:.2f} "
              f"cont  (rms {rr[1]:.2f} px)")

    mag = ink_box(img, 1090, 1120, 96, 136)
    regb("magnifier icon", mag)
    mcol, mn = img.ink_colour(1090, 1120, 96, 136, mag["thr"])
    print(f"    {'':24s} ink rgb{mcol} n={mn}")
    ph = ink_box(img, 1126, 1260, 100, 132)
    pcol, pn = img.ink_colour(1126, 1260, 100, 132, ph["thr"])
    regb("placeholder text", ph, f"ink rgb{pcol}")
    s_ = ink_box(img, 1128, 1148, 100, 132)
    regb("'S' (cap height)", s_)

    print("\n-- 1d. window buttons --")
    for tag, (bx0, bx1) in [("minimise", (1414, 1446)), ("maximise", (1462, 1494)),
                            ("close", (1508, 1540))]:
        b = ink_box(img, bx0, bx1, 100, 128)
        col, n = img.ink_colour(bx0, bx1, 100, 128, b["thr"])
        regb(tag, b, f"ink rgb{col}")
        out[tag] = (b["left"] + b["right"]) / 2
    print(f"    glyph centres ref x: min {out['minimise']:.2f} max {out['maximise']:.2f} "
          f"close {out['close']:.2f}")
    print(f"    centre gaps ref: min->max {out['maximise'] - out['minimise']:.2f} "
          f"({(out['maximise'] - out['minimise']) / S:.2f} cont), "
          f"max->close {out['close'] - out['maximise']:.2f} "
          f"({(out['close'] - out['maximise']) / S:.2f} cont)")
    print("\n   buttons well (darker rounded plate):")
    bw_left = wall(img, (110, 120), 1406, side="left")
    bw_top = edge_y(img, (1492, 1512), (82, 105), (84, 90), (96, 110), rising=False)
    bw_bot = edge_y(img, (1492, 1512), (122, 152), (100, 120), (138, 146), rising=True)
    print(f"    left  x = {bw_left:.2f} (sharp step)")
    print(f"    top   y = {bw_top['y']:.2f}  (outside {bw_top['outside']:.1f} "
          f"inside {bw_top['inside']:.1f})")
    print(f"    bottom y = {bw_bot['y']:.2f}  (outside {bw_bot['outside']:.1f} "
          f"inside {bw_bot['inside']:.1f})")
    print(f"    right edge NOT reliably measurable: the fill fades into the panel edge glow "
          f"(no step between x 1530 and 1560). Symmetry estimate from equal glyph padding: "
          f"{out['close'] + (out['minimise'] - bw_left):.2f}")
    rr = fit_radius(bw_left, bw_top["y"],
                    lambda x: top_edge_at(img, x, (84, 90), (100, 110)))
    if rr:
        print(f"    corner radius (top-left, least squares): {rr[0]:.1f} ref = {rr[0] / S:.2f} "
              f"cont  (rms {rr[1]:.2f} px)")

    print("\n-- 1e. header separator line --")
    prof = v_prof(img, 700, 1000, 138, 160)
    pk = max(prof, key=lambda t: t[1])
    above = img.win_mean(700, 1000, 141, 145)
    below = img.win_mean(700, 1000, 149, 153)
    thr = (pk[1] + (above + below) / 2) / 2
    ty = cross(prof, thr, rising=True)
    by = cross(prof, thr, rising=False, last=True)
    print(f"    peak row y={pk[0]} value {pk[1]:.2f}; background above {above:.2f} below "
          f"{below:.2f}")
    print(f"    50% extent y {ty:.2f}..{by:.2f}  thickness {by - ty:.2f} ref = "
          f"{(by - ty) / S:.2f} cont;  centre {cy((ty + by) / 2):.2f} cont")
    print(f"    colour rgb{img.colour(700, 1000, int(ty), int(by) + 1)} vs bg above rgb"
          f"{img.colour(700, 1000, 140, 145)}")
    # x extent: per-pixel excess over the local background
    xs = []
    for x in range(400, 1556):
        ex = img.l(x, 147) - (img.l(x, 143) + img.l(x, 144) + img.l(x, 151) + img.l(x, 152)) / 4.0
        if ex > 2.0:
            xs.append(x)
    if xs:
        print(f"    x extent where the line is >2 levels above bg: {min(xs)}..{max(xs)} "
              f"(cont {cx(min(xs)):.2f}..{cx(max(xs)):.2f});"
              f" coverage {len(xs)}/{1556 - 400} columns")

    print("\n-- 1f. faint vertical divider between search field and window buttons --")
    ys = []
    for y in range(80, 160):
        ex = img.l(1396, y) - (img.l(1390, y) + img.l(1402, y)) / 2.0
        if ex > 2.0:
            ys.append(y)
    if ys:
        print(f"    1 px line at ref x 1396 (cont {cx(1396):.2f}), y {min(ys)}..{max(ys)} "
              f"(cont {cy(min(ys)):.2f}..{cy(max(ys)):.2f}); mean excess "
              f"{sum(img.l(1396, y) - (img.l(1390, y) + img.l(1402, y)) / 2.0 for y in ys) / len(ys):.2f}"
              f" levels")
    return out


# =============================================================================================
# 2. CHIP ROW
# =============================================================================================
CHIP_NAMES = ["All", "Legit", "Movement", "Render", "Misc", "Combat", "Latency", "Player",
              "World", "sliders"]


def sec_chips(img):
    print("\n=================== 2. CHIP ROW ===================")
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
    print(f"\n  raw plate runs: " + ", ".join(f"{a}..{b}" for a, b in runs))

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
        name = "sliders button" if i == len(runs) - 1 and len(runs) == len(CHIP_NAMES) \
            else (CHIP_NAMES[i] if i < len(CHIP_NAMES) - 1 else f"chip{i}")
        wl = strong_edge_x(img, wall_rows, a - 12, a + 12, side="left")
        wr = strong_edge_x(img, wall_rows, b - 12, b + 12, side="right")
        if wl is None or wr is None:
            print(f"\n  [{i}] {name}: walls unmeasurable, skipped")
            continue
        left = wl - inset
        right = wr + inset
        fill = img.colour(int(wl) + 2, int(wl) + 8, int(row_top) + 5, int(row_top) + 11)
        print(f"\n  [{i}] {name}")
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
            groups = []
            if clusters:
                st = clusters[0][0]
                prev = clusters[0][1]
                for a_, b_ in clusters[1:]:
                    if a_ - prev > 3.5:
                        groups.append((st, prev))
                        st = a_
                    prev = b_
                groups.append((st, prev))
            print(f"    ink groups (ref x, gaps > 3.5 px split): {groups}")
            if len(groups) >= 2:
                icon_r = groups[0][1]
                label_l = groups[1][0]
                icon = ink_box(img, int(left) + 6, icon_r + 3, int(row_top) + 5,
                               int(row_bot) - 5, frac=0.55)
                label = ink_box(img, label_l, groups[-1][1] + 3, int(row_top) + 5,
                                int(row_bot) - 5, frac=0.55)
                if icon and None not in (icon["left"], icon["right"]):
                    print(f"    icon  ref x {icon['left']:8.2f}..{icon['right']:8.2f} "
                          f"(w {icon['right'] - icon['left']:5.2f} = "
                          f"{(icon['right'] - icon['left']) / S:4.2f} cont)  y "
                          f"{icon['top']:7.2f}..{icon['bottom']:7.2f} "
                          f"(h {(icon['bottom'] - icon['top']) / S:4.2f} cont)")
                if label and None not in (label["left"], label["right"], label["top"],
                                          label["bottom"]):
                    lcol, _ = img.ink_colour(label_l, groups[-1][1] + 3, int(row_top) + 5,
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

    print("\n-- 2b. chips: widths, gaps, extents --")
    for name, l, r, t, bo in results:
        print(f"    {name:>14s} ref x {l:8.2f}..{r:8.2f} w {r - l:6.2f} | cont x "
              f"{cx(l):7.2f}..{cx(r):7.2f} w {(r - l) / S:6.2f}")
    if results:
        print("\n    gaps (ref / cont):")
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


# =============================================================================================
# 3. MODULE CARDS
# =============================================================================================
def card_bands(img):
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
        bi = None
        for j in range(ti + 40, min(len(v) - 2, ti + 130)):
            if v[j] - v[j - 1] < -3.5:
                bi = j
                break
        out.append((ys[ti], ys[bi] if bi is not None else None))
    return out


CARD_NAMES = ["AntiBot", "AntiFireBall", "AutoGapple", "AutoPot", "AutoSoup", "BowAimbot",
              "Criticals", "GommeMode"]
PURPLE = lambda p: p[2] - p[1] > 40 and p[2] > 70          # noqa: E731
PSCORE = lambda p: float(p[2]) - float(p[1])                # noqa: E731
LSCORE = lambda p: lum(p)                                   # noqa: E731
WHITE = lambda p: lum(p) > 200                              # noqa: E731


def sec_cards(img, n_report=5):
    print("\n=================== 3. MODULE CARDS ===================")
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
        right = rim_edge_x(img, rows, 1508, 1528)
        if right is None:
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
        print(f"\n  --- card {i + 1}: {name} ---")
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
        bb = mask_bbox(img, int(left) + 100, int(left) + 330, int(top) + 8, int(top) + 38, PURPLE)
        nm_right = int(left) + 320 if not bb else bb["left"] - 4
        nm = ink_box(img, int(left) + 12, nm_right, int(top) + 8, int(top) + 42)
        if nm and None not in (nm["left"], nm["right"], nm["top"], nm["bottom"]):
            ncol, _ = img.ink_colour(int(left) + 12, nm_right, int(top) + 8, int(top) + 42,
                                     nm["thr"])
            regb("module name ink", nm, f"rgb{ncol}")
            cap = ink_box(img, nm["left"] - 1, nm["left"] + 14, int(top) + 8, int(top) + 42)
            regb("  1st cap letter", cap)
        if bb:
            bcol, _ = img.chroma_colour(bb["left"] + 2, bb["left"] + 10, bb["top"] + 2,
                                        bb["bottom"] - 2, PURPLE)
            rows_b = (int(top) + 10, int(top) + 34)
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
            reg("badge box", bl, br, bt_, bb_, f"fill rgb{bcol}")
            if nm and nm["right"]:
                print(f"    name -> badge gap ref {bb['left'] - nm['right']:.2f} = "
                      f"{(bb['left'] - nm['right']) / S:.2f} cont")
            bt = ink_box(img, bb["left"] + 3, bb["right"] - 3, bb["top"] + 1, bb["bottom"] - 1,
                         frac=0.6)
            if bt and None not in (bt["left"], bt["right"], bt["top"], bt["bottom"]):
                tcol, _ = img.ink_colour(bb["left"] + 3, bb["right"] - 3, bb["top"] + 1,
                                         bb["bottom"] - 1, bt["thr"])
                regb("badge text ink", bt, f"rgb{tcol}")
        de = ink_box(img, int(left) + 12, int(right) - 150, int(top) + 44, int(bot) - 4)
        if de and None not in (de["left"], de["right"], de["top"], de["bottom"]):
            dcol, _ = img.ink_colour(int(left) + 12, int(right) - 150, int(top) + 44,
                                     int(bot) - 4, de["thr"])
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
            rows_t = (int(top) + 18, int(bot) - 18)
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
                    f"on-fill rgb{tcol}")
            print(f"    track radius (pill) = height/2 = {(tb['bottom'] - tb['top']) / 2:.2f} ref "
                  f"= {(tb['bottom'] - tb['top']) / 2 / S:.2f} cont")
        if kb:
            kcol, _ = img.chroma_colour(kb["left"], kb["right"], kb["top"], kb["bottom"], WHITE)
            rows_k = (int(top) + 18, int(bot) - 18)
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
                reg("toggle knob", kl, kr, kt, kbo, f"rgb{kcol}")
            print(f"    knob diameter ref {((kb['right'] - kb['left']) + (kb['bottom'] - kb['top'])) / 2:.2f}"
                  f" = {((kb['right'] - kb['left']) + (kb['bottom'] - kb['top'])) / 2 / S:.2f} cont")
            if tb:
                print(f"    knob insets: right {tb['right'] - kb['right']:.2f}, top "
                      f"{kb['top'] - tb['top']:.2f}, bottom {tb['bottom'] - kb['bottom']:.2f} ref")
        if gb and tb and gb.get("right"):
            print(f"    gear right -> track left gap {tb['left'] - gb['right']:.2f} ref = "
                  f"{(tb['left'] - gb['right']) / S:.2f} cont")
        print(f"    card height {(bot - top):.2f} ref = {(bot - top) / S:.2f} cont; "
              f"card right -> content right (ref 1519/1556)")

    print("\n-- 3g. pitch / gaps --")
    for i in range(len(geo) - 1):
        gap = geo[i + 1][0] - geo[i][1]
        pitch = geo[i + 1][0] - geo[i][0]
        print(f"    card {i + 1} -> {i + 2}: gap {gap:6.2f} ref = {gap / S:5.2f} cont;"
              f"  pitch {pitch:6.2f} ref = {pitch / S:5.2f} cont;  height "
              f"{geo[i + 1][1] - geo[i + 1][0]:6.2f} ref = {(geo[i + 1][1] - geo[i + 1][0]) / S:5.2f} cont")
    print("\n-- 3h. card fills (is one row highlighted?) --")
    base = fills[0][1]
    for name, fill, top, bot in fills:
        print(f"    {name:>12s} top {top:7.2f} fill rgb{fill} lum {lum(fill):.1f}  "
              f"delta vs card 1 ({fill[0] - base[0]:+d},{fill[1] - base[1]:+d},"
              f"{fill[2] - base[2]:+d})")
    return geo


# =============================================================================================
# 4. SCROLLBAR
# =============================================================================================
def sec_scroll(img, cards):
    print("\n=================== 4. SCROLLBAR ===================")
    pred = lambda p: p[2] - p[1] > 60 and p[2] > 120       # noqa: E731
    bb = mask_bbox(img, 1522, 1552, 200, 880, pred)
    if not bb:
        print("  not found")
        return
    left = wall(img, (mid_rows(cards)), bb["left"] + 1, side="left")
    right = wall(img, (mid_rows(cards)), bb["right"] - 2, side="right")
    x0 = bb["left"]
    ys = [y for y in range(200, 880) if pred(img.px[x0 + 3, y])]
    print(f"  thumb: ref x {bb['left']}..{bb['right']} (w {bb['right'] - bb['left']}) "
          f"= cont x {cx(bb['left']):.2f}..{cx(bb['right']):.2f} "
          f"(w {(bb['right'] - bb['left']) / S:.2f})")
    print(f"  thumb y {min(ys)}..{max(ys) + 1} = cont y {cy(min(ys)):.2f}..{cy(max(ys) + 1):.2f}"
          f"  (length {max(ys) + 1 - min(ys)} ref = {(max(ys) + 1 - min(ys)) / S:.2f} cont)")
    print(f"  colour rgb{img.colour(bb['left'] + 1, bb['right'] - 1, min(ys) + 10, max(ys) - 10)}")
    # rail (track) behind the thumb, if any
    print(f"  track colour above thumb rgb{img.colour(bb['left'], bb['right'], 210, 220)};"
          f" below thumb rgb{img.colour(bb['left'], bb['right'], int(max(ys)) + 20, int(max(ys)) + 40)}")
    print(f"  cards right edge -> scrollbar left: {bb['left'] - cards[0][3]:.2f} ref = "
          f"{(bb['left'] - cards[0][3]) / S:.2f} cont")
    print(f"  scrollbar right -> panel inner right (~1555): {1555 - bb['right']:.2f} ref = "
          f"{(1555 - bb['right']) / S:.2f} cont")


def mid_rows(cards):
    return (cards[0][0] + 6, cards[0][1] - 6)


# =============================================================================================
# 5. BACKGROUND / BORDERS
# =============================================================================================
def sec_bg(img):
    print("\n=================== 5. CONTENT BACKGROUND / BORDERS ===================")
    print("  NOTE: the glass is translucent, so the world behind it tints the fill; the values below")
    print("  are the rendered colours, not a flat design token. Vertical sampling is in the card GAP")
    print("  rows (the cards cover the middle of the column).")
    print("\n  header background (ref x 749..762, no content there):")
    for y in (80, 90, 100, 110, 120, 130, 140, 150, 160, 170, 180, 190, 200):
        print(f"    y {y:4d} (cont {cy(y):6.2f}) rgb{img.colour(749, 762, y - 1, y + 2)}")
    bands = card_bands(img)
    print("\n  body background in the card gaps (ref x 1330..1360):")
    for i, (top, bot) in enumerate(bands):
        print(f"    gap below card {i + 1} (y {bot}..{bot + 5}) rgb"
              f"{img.colour(1330, 1360, bot + 1, bot + 6)}")
    print("\n  bottom strip below the last card (y 856..864): rgb"
          f"{img.colour(1330, 1360, 856, 864)}")
    print("\n  left gutter inside the content (ref x 402..418), above/below the cards:")
    for y in (205, 215, 520, 700, 860):
        print(f"    y {y:4d} rgb{img.colour(402, 419, y - 2, y + 3)}")
    print("\n  right gutter (ref x 1522..1533), between card edge and scrollbar:")
    for y in (230, 400, 600, 800):
        print(f"    y {y:4d} rgb{img.colour(1522, 1534, y - 2, y + 3)}")
    print("\n  right border of the panel at ref y=500 (per pixel):")
    for x in range(1544, 1566):
        print(f"    x {x} (cont {cx(x):7.2f}) rgb{img.px[x, 500]}")
    print("\n  panel inner top edge at ref x=700 (per pixel):")
    for y in range(76, 90):
        print(f"    y {y} (cont {cy(y):7.2f}) rgb{img.px[700, y]}")
    return


def main() -> int:
    sections = sys.argv[1:] or ["all"]
    want = lambda s: "all" in sections or s in sections   # noqa: E731
    img = Img(REF)
    print(f"reference: {img.w}x{img.h}   panel origin ({PANEL_LEFT},{PANEL_TOP})  seam x={SEAM_X}")
    print(f"scale S = (seam-panel_left)/228 = {S:.5f} ref px / content px "
          f"(1 ref px = {1 / S:.5f} cont px)")
    print(f"content column ref x {SEAM_X}..~1556 = cont x {cx(SEAM_X):.2f}..{cx(1556):.2f}")
    if want("header"):
        sec_header(img)
    if want("chips"):
        sec_chips(img)
    cards = None
    if want("cards"):
        cards = sec_cards(img)
    if want("scroll"):
        sec_scroll(img, cards or sec_cards(img, n_report=0))
    if want("bg"):
        sec_bg(img)
    if want("zoom"):
        make_zoom(img)
    return 0


def make_zoom(img):
    """Annotated 1:1 crop of the content column, for re-measuring by eye."""
    crop = img.im.crop((396, 78, 1560, 880))
    sheet = Image.new("RGB", (crop.width + 40, crop.height + 60), (12, 13, 20))
    sheet.paste(crop, (20, 40))
    d = ImageDraw.Draw(sheet)
    d.text((20, 12), "TARGET content column - ref crop x 396..1560, y 78..880 (1:1)", fill=(230, 232, 245))
    sheet.save(ZOOM_OUT)
    print(f"\nwrote {ZOOM_OUT} ({sheet.width}x{sheet.height})")


if __name__ == "__main__":
    sys.exit(main())