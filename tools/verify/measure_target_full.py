"""
measure_target_full.py
======================
Sub-pixel measurement of the SIDEBAR region of
`Redesing Visual/NuevaInterfazAugustus.png`  (1672x941, RGB).

Every value is reported in IMAGE pixels and in CONTENT pixels
(content px = image px / S, with S = 281/228 = 1.232456).

Read-only w.r.t. client files.  Writes only optional zoom crops into dist/.

Method
------
* luminance  L = .299R + .587G + .114B
* "ink" boxes: profile peak P, local background B -> threshold (B+P)/2,
  edges are linearly interpolated crossings of that level (sub-pixel).
  The same box is also reported at a 25% level (full antialiased extent).
* surfaces (plates, separators, buttons): differential luminance against
  clean neighbouring rows / columns of the same height.
"""
import os
import sys
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
IMG = os.path.join(ROOT, "Redesing Visual", "NuevaInterfazAugustus.png")
DIST = os.path.join(ROOT, "dist")

S = 281.0 / 228.0            # image px per content px (from previous session)

im = Image.open(IMG).convert("RGB")
W, H = im.size
px = im.load()


def L(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def Lxy(x, y):
    return L(px[x, y])


def f(v, d=2):
    return ("%." + str(d) + "f") % v


def both(v, ref=0.0, d=2):
    """image px | content px"""
    return "IM %s  | CON %s" % (f(v, d), f((v - ref) / S, d))


def hp(t):
    print("\n" + "=" * 84)
    print(t)
    print("=" * 84)


def sp(t):
    print("\n-- " + t)


# ------------------------------------------------------------------ helpers
def median(vals):
    v = sorted(vals)
    return v[len(v) // 2]


def pct(vals, p):
    v = sorted(vals)
    return v[max(0, min(len(v) - 1, int(len(v) * p)))]


def patch_med(x0, x1, y0, y1):
    return median([Lxy(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)])


def color_med(x0, x1, y0, y1):
    rs = sorted(px[x, y][0] for y in range(y0, y1 + 1) for x in range(x0, x1 + 1))
    gs = sorted(px[x, y][1] for y in range(y0, y1 + 1) for x in range(x0, x1 + 1))
    bs = sorted(px[x, y][2] for y in range(y0, y1 + 1) for x in range(x0, x1 + 1))
    m = len(rs) // 2
    return (rs[m], gs[m], bs[m])


def color_mean(x0, x1, y0, y1):
    n = 0
    r = g = b = 0
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            p = px[x, y]
            r += p[0]; g += p[1]; b += p[2]; n += 1
    return (r / n, g / n, b / n)


def crisp_color(x0, x1, y0, y1, frac=0.05):
    """mean RGB of the brightest `frac` of pixels (text/icon core colour)"""
    vals = sorted(((Lxy(x, y), px[x, y]) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)),
                  key=lambda t: -t[0])
    k = max(1, int(len(vals) * frac))
    top = [p for _, p in vals[:k]]
    return (sum(p[0] for p in top) / k, sum(p[1] for p in top) / k, sum(p[2] for p in top) / k)


def prof_col(x0, x1, y0, y1):
    return [max(Lxy(x, y) for y in range(y0, y1 + 1)) for x in range(x0, x1 + 1)]


def prof_row(x0, x1, y0, y1):
    return [max(Lxy(x, y) for x in range(x0, x1 + 1)) for y in range(y0, y1 + 1)]


def cross(vals, off, level, lo, hi):
    """first crossing of `level` scanning from index lo to hi; returns sub-pixel"""
    rng = range(lo, hi) if lo < hi else range(lo, hi, -1)
    for i in rng:
        if i < 0 or i >= len(vals) - 1:
            continue
        a, b = vals[i], vals[i + 1]
        if (a - level) * (b - level) <= 0 and a != b:
            return off + i + (level - a) / (b - a)
    return None


def ink_box(x0, x1, y0, y1, bg=None, frac=0.5, verbose=False):
    """sub-pixel box of the ink inside the window; edges at `frac` of (bg..peak)"""
    if bg is None:
        bg = pct([Lxy(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)], 0.10)
    cp = prof_col(x0, x1, y0, y1)
    rp = prof_row(x0, x1, y0, y1)
    peak = max(max(cp), max(rp))
    lvl = bg + (peak - bg) * frac
    icp = [i for i, v in enumerate(cp) if v >= lvl]
    irp = [i for i, v in enumerate(rp) if v >= lvl]
    if not icp or not irp:
        return None
    xa = cross(cp, x0, lvl, max(0, icp[0] - 1), 0) if icp[0] > 0 else x0
    xb = cross(cp, x0, lvl, min(len(cp) - 2, icp[-1]), len(cp) - 1) if icp[-1] < len(cp) - 1 else x1
    ya = cross(rp, y0, lvl, max(0, irp[0] - 1), 0) if irp[0] > 0 else y0
    yb = cross(rp, y0, lvl, min(len(rp) - 2, irp[-1]), len(rp) - 1) if irp[-1] < len(rp) - 1 else y1
    if xa is None or xb is None or ya is None or yb is None:
        return None
    d = dict(x0=xa, x1=xb, y0=ya, y1=yb, w=xb - xa, h=yb - ya, bg=bg, peak=peak)
    if verbose:
        print("      bg=%.1f peak=%.1f level=%.1f" % (bg, peak, lvl))
    return d


def show(name, b, xref=0.0, yref=0.0, extra=""):
    if not b:
        print("   %-14s NO MEDIBLE" % name)
        return
    print("   %-14s x0: IM %s (%.2f desde borde izq) | CON %s (%.2f)"
          % (name, f(b["x0"]), b["x0"] - xref, f((b["x0"] - xref) / S), (b["x0"] - xref) / S))
    print("   %-14s x1: IM %s | CON %s    ancho: IM %s | CON %s"
          % ("", f(b["x1"]), f((b["x1"] - xref) / S), f(b["w"]), f(b["w"] / S)))
    print("   %-14s y0: IM %s (%s desde borde sup) | CON %s    alto: IM %s | CON %s%s"
          % ("", f(b["y0"]), f(b["y0"] - yref), f((b["y0"] - yref) / S), f(b["h"]), f(b["h"] / S),
             ("  " + extra) if extra else ""))
    print("   %-14s centro IM (%.2f, %.2f) | CON (%.2f, %.2f)"
          % ("", (b["x0"] + b["x1"]) / 2, (b["y0"] + b["y1"]) / 2,
             (b["x0"] + b["x1"]) / 2 / S, (b["y0"] - yref) / S))


# =================================================================== 1 PANEL
def sec_panel():
    hp("1) PANEL COMPLETO  (bordes, esquinas, escala)")
    print("Imagen %dx%d   S = 281/228 = %.5f img/con" % (W, H, S))

    # --- left edge, 50% crossing between extrapolated outside and inside
    lefts = []
    for y in range(120, 845, 5):
        inside = patch_med(119, 124, y, y)
        outside = patch_med(102, 109, y, y)
        if outside - inside < 20:
            continue
        lvl = (inside + outside) / 2
        e = cross([Lxy(x, y) for x in range(104, 126)], 104, lvl, 0, 21)
        if e:
            lefts.append(e)
    panelL = median(lefts)
    print("\nBORDE IZQUIERDO  50%%: %s   n=%d  p10=%s p90=%s"
          % (both(panelL), len(lefts), f(pct(lefts, .1)), f(pct(lefts, .9))))

    rights = []
    for y in range(120, 845, 5):
        inside = patch_med(1548, 1553, y, y)
        outside = patch_med(1566, 1574, y, y)
        if outside - inside < 20:
            continue
        lvl = (inside + outside) / 2
        e = cross([Lxy(x, y) for x in range(1544, 1576)], 1544, lvl, 31, 0)
        if e:
            rights.append(e)
    panelR = median(rights)
    print("BORDE DERECHO    50%%: %s   n=%d  p10=%s p90=%s"
          % (both(panelR), len(rights), f(pct(rights, .1)), f(pct(rights, .9))))

    tops = []
    for x in range(180, 1520, 7):
        inside = patch_med(x, x, 82, 88)
        outside = patch_med(x, x, 64, 71)
        if outside - inside < 20:
            continue
        lvl = (inside + outside) / 2
        e = cross([Lxy(x, y) for y in range(66, 90)], 66, lvl, 0, 23)
        if e:
            tops.append(e)
    panelT = median(tops)
    print("BORDE SUPERIOR   50%%: %s   n=%d  p10=%s p90=%s"
          % (both(panelT), len(tops), f(pct(tops, .1)), f(pct(tops, .9))))

    bots = []
    for x in range(180, 1520, 7):
        inside = patch_med(x, x, 852, 858)
        outside = patch_med(x, x, 876, 884)
        if outside - inside < 20:
            continue
        lvl = (inside + outside) / 2
        e = cross([Lxy(x, y) for y in range(848, 890)], 848, lvl, 41, 0)
        if e:
            bots.append(e)
    panelB = median(bots)
    print("BORDE INFERIOR   50%%: %s   n=%d  p10=%s p90=%s"
          % (both(panelB), len(bots), f(pct(bots, .1)), f(pct(bots, .9))))

    print("\nANCHO PANEL : %s" % both(panelR - panelL))
    print("ALTO  PANEL : %s" % both(panelB - panelT))

    sp("perfil del borde izquierdo (antialiasing)")
    y = 470
    print("   y=470:", [(x, round(Lxy(x, y))) for x in range(106, 122)])
    print("   -> rampa de 3 px (112..114): el PNG esta reescalado ~1.23x")
    print("   primer pixel 100%% interior (lum estable): x=116  -> contexto previo 'x=116' = interior")
    sp("perfil del borde superior")
    print("   x=800:", [(yy, round(Lxy(800, yy))) for yy in range(70, 86)])

    # ---- corner radius: follow left edge as x(y) in the corner zone
    sp("RADIO DE ESQUINA superior-izquierda (x del borde por fila)")
    prof = []
    for y in range(int(panelT) - 2, int(panelT) + 22):
        inside = patch_med(130, 150, y, y)
        e = None
        for x in range(int(panelL) - 6, 190):
            a, b = Lxy(x, y), Lxy(x + 1, y)
            lvl = 100.0
            if a >= lvl > b:
                e = x + (a - lvl) / (a - b)
                break
        prof.append((y, e))
        print("    y=%4d  x_borde=%s  (dx vs recta %s)"
              % (y, f(e) if e else "--", f(e - panelL) if e else "--"))
    sp("RADIO DE ESQUINA inferior-izquierda")
    for y in range(int(panelB) + 2, int(panelB) - 22, -1):
        e = None
        for x in range(int(panelL) - 6, 190):
            a, b = Lxy(x, y), Lxy(x + 1, y)
            if a >= 95 > b:
                e = x + (a - 95) / (a - b)
                break
        print("    y=%4d  x_borde=%s  (dx vs recta %s)"
              % (y, f(e) if e else "--", f(e - panelL) if e else "--"))
    print("\n  Lectura: el borde se vuelve recto (dx~0) a ~%d px de la esquina."
          % 12)
    print("  => radio aprox 12 px img = %.1f px contenido (ver nota en informe)" % (12 / S))
    return dict(left=panelL, right=panelR, top=panelT, bottom=panelB)


# ============================================================ 0b DIVIDER
def sec_divider(panel):
    hp("0b) LINEA VERTICAL sidebar | contenido")
    print("  Para cada y: columna de maximo brillo en x 385..399 (hairline)")
    tr = []
    for y in range(100, 860, 10):
        vals = [Lxy(x, y) for x in range(385, 400)]
        i = vals.index(max(vals))
        tr.append((y, 385 + i, max(vals)))
    for y, x, v in tr[::6]:
        print("    y=%4d -> x=%d (lum %.0f)" % (y, x, v))
    xs = [t[1] for t in tr]
    print("\n  x del hairline: min=%d (y=100) max=%d (y=850) mediana=%d"
          % (min(xs), max(xs), median(xs)))
    print("  *** NO es vertical: deriva de x=%d a x=%d a lo largo del panel" % (xs[0], xs[-1]))
    print("  Como %s del borde izq:" % "posicion", both(median(xs), 0)[0:0] or "IM %d | CON %.2f" % (median(xs), (median(xs) - panel["left"]) / S))
    print("\n  Un pixel a la derecha del hairline ya es fondo de contenido:")
    for y in (200, 500, 800):
        print("   y=%d:" % y, [(x, px[x, y]) for x in range(392, 400)])
    print("\n  ANCHO DEL SIDEBAR (borde izq -> hairline), a distintas alturas:")
    for y, x, v in [(tr[0][0], tr[0][1], 0), (tr[len(tr) // 2][0], tr[len(tr) // 2][1], 0), (tr[-1][0], tr[-1][1], 0)]:
        print("    y=%4d : %s" % (y, both(x - panel["left"])))
    return dict(hairline_med=median(xs), sidebar_w=median(xs) - panel["left"])


# ================================================================ 8 BG
def sec_bg(panel):
    hp("8) FONDO DEL SIDEBAR (degradado)")
    sp("vertical (x=378..386, zona limpia de tinta)")
    print("   y_img  y_con    R     G     B    lum")
    for y in range(92, 862, 30):
        c = color_mean(378, 386, y, y + 1)
        print("  %5d  %6.1f  %5.1f %5.1f %5.1f  %5.1f"
              % (y, (y - panel["top"]) / S, c[0], c[1], c[2], L(c)))
    sp("horizontal (filas sin tinta)")
    for y in (170, 480, 700, 770):
        print("   y=%d: " % y + "  ".join("%d:(%d,%d,%d)" % ((x,) + color_med(x, x, y, y))
                                          for x in (125, 160, 200, 250, 300, 340, 375)))
    sp("valores de referencia")
    print("   ARRIBA  (y 92..96, x 300..340) : %s  lum %.1f"
          % (tuple(int(v) for v in color_mean(300, 340, 92, 96)), L(color_mean(300, 340, 92, 96))))
    print("   MEDIO   (y 470..474, x 300..340): %s  lum %.1f"
          % (tuple(int(v) for v in color_mean(300, 340, 470, 474)), L(color_mean(300, 340, 470, 474))))
    print("   ABAJO   (y 760..764, x 300..340): %s  lum %.1f"
          % (tuple(int(v) for v in color_mean(300, 340, 760, 764)), L(color_mean(300, 340, 760, 764))))
    print("   -> si hay degradado: lum baja de ~%.0f (arriba) a ~%.0f (abajo)"
          % (L(color_mean(300, 340, 92, 96)), L(color_mean(300, 340, 760, 764))))


# ================================================================ BRAND
def sec_brand(panel):
    hp("2) BLOQUE DE MARCA (logo, 'Augustus', 'BETA RELEASE 2.8.0')")
    L_ = panel["left"]
    T_ = panel["top"]

    sp("filas con tinta en el bloque (x 130..330, y 96..175)")
    for y in range(96, 176):
        vals = [Lxy(x, y) for x in range(130, 331)]
        n = sum(1 for v in vals if v > 90)
        if n:
            print("   y=%3d  n=%3d  peak=%.0f  x_ini=%d  x_fin=%d"
                  % (y, n, max(vals),
                     min(x for x in range(130, 331) if Lxy(x, y) > 90),
                     max(x for x in range(130, 331) if Lxy(x, y) > 90)))

    sp("LOGO 'A' (ventana x 150..205, y 100..170)")
    b = ink_box(150, 205, 100, 170, bg=patch_med(250, 300, 100, 104), verbose=True)
    show("logo A", b, L_, T_)
    if b:
        print("   color nucleo: %s" % (tuple(int(v) for v in crisp_color(int(b["x0"]), int(b["x1"]), int(b["y0"]), int(b["y1"]), 0.03)),))
    sp("muestreo de color del logo (mismo x, varias y) para detectar degradado")
    for x in (172, 178, 184, 190):
        col = [round(Lxy(x, y)) for y in range(104, 168, 4)]
        print("   x=%d lum(y=104..164): %s" % (x, col))
    print("   RGB en puntos concretos:")
    for (x, y) in [(180, 108), (180, 125), (180, 145), (176, 160), (186, 120), (190, 150), (170, 130), (196, 152)]:
        print("     (%d,%d) -> %s" % (x, y, px[x, y]))

    sp("TEXTO 'Augustus' (ventana x 205..320, y 112..142)")
    b2 = ink_box(205, 330, 112, 142, bg=patch_med(340, 370, 112, 116), verbose=True)
    show("wordmark", b2, L_, T_)
    if b2:
        print("   color nucleo: %s" % (tuple(int(v) for v in crisp_color(int(b2["x0"]), int(b2["x1"]), int(b2["y0"]), int(b2["y1"]), 0.03)),))

    sp("TEXTO 'BETA RELEASE 2.8.0' (ventana x 205..320, y 143..162)")
    b3 = ink_box(205, 330, 143, 164, bg=patch_med(340, 370, 144, 148), verbose=True)
    show("beta", b3, L_, T_)
    if b3:
        print("   color nucleo: %s" % (tuple(int(v) for v in crisp_color(int(b3["x0"]), int(b3["x1"]), int(b3["y0"]), int(b3["y1"]), 0.05)),))


# ================================================================ HEADERS
def sec_headers(panel):
    hp("3) CABECERAS DE GRUPO")
    L_, T_ = panel["left"], panel["top"]
    for name, (y0, y1) in (("MODULES & CONFIG", (204, 230)), ("APPEARANCE", (479, 503))):
        sp(name)
        b = ink_box(125, 340, y0, y1, bg=patch_med(345, 375, y0, y1), verbose=True)
        show("tinta", b, L_, T_)
        if b:
            c = crisp_color(int(b["x0"]), int(b["x1"]), int(b["y0"]), int(b["y1"]), 0.04)
            print("   color nucleo RGB: (%d,%d,%d)" % (int(c[0]), int(c[1]), int(c[2])))
            print("   alto mayusculas (tinta completa) = %s" % both(b["h"]))
        sp("  buscar chevron a la derecha (x 300..390)")
        found = False
        for y in range(y0, y1 + 1):
            vals = [Lxy(x, y) for x in range(300, 390)]
            mx = max(vals)
            if mx > 60:
                print("    y=%d  peak=%.0f  x=%d" % (y, mx, 300 + vals.index(mx)))
                found = True
        if not found:
            print("    sin tinta (peak < 60) -> NO hay chevron visible")


# ================================================================ ROWS
ROWS = [("Modules", 232, 292), ("Active", 296, 338), ("Configs", 350, 388),
        ("Keybinds", 402, 440), ("ClickGUI", 516, 558), ("Blur & Glow", 568, 610),
        ("Client Color", 616, 660)]


def sec_rows(panel):
    hp("4) LAS 7 FILAS DEL SIDEBAR")
    L_, T_ = panel["left"], panel["top"]
    for name, y0, y1 in ROWS:
        sp("%s   (banda y %d..%d)" % (name, y0, y1))
        bg = patch_med(340, 375, y0, y1) if name != "Modules" else patch_med(340, 375, y0, y0 + 2)
        # icon
        bi = ink_box(140, 190, y0, y1, bg=bg, frac=0.5)
        show("icono(50%)", bi, L_, T_)
        bi25 = ink_box(140, 190, y0, y1, bg=bg, frac=0.25)
        if bi25:
            print("   icono(25%%)       x %.2f..%.2f (w %.2f)  y %.2f..%.2f (h %.2f)"
                  % (bi25["x0"], bi25["x1"], bi25["w"], bi25["y0"], bi25["y1"], bi25["h"]))
        if bi:
            c = crisp_color(int(bi["x0"]), int(bi["x1"]), int(bi["y0"]), int(bi["y1"]), 0.04)
            print("   color icono RGB: (%d,%d,%d)  peak=%.0f"
                  % (int(c[0]), int(c[1]), int(c[2]), bi["peak"]))
        # label
        bl = ink_box(196, 310, y0, y1, bg=bg, frac=0.5)
        show("etiqueta", bl, L_, T_)
        if bl:
            c = crisp_color(int(bl["x0"]), int(bl["x1"]), int(bl["y0"]), int(bl["y1"]), 0.04)
            print("   color etiqueta RGB: (%d,%d,%d)   peak=%.0f"
                  % (int(c[0]), int(c[1]), int(c[2]), bl["peak"]))
            print("   alto mayusculas = %s" % both(bl["h"]))
        # counter
        bc = ink_box(320, 378, y0, y1, bg=bg, frac=0.5)
        if bc and bc["peak"] > bg + 40:
            show("contador", bc, L_, T_)
            c = crisp_color(int(bc["x0"]), int(bc["x1"]), int(bc["y0"]), int(bc["y1"]), 0.06)
            print("   color contador RGB: (%d,%d,%d)  peak=%.0f"
                  % (int(c[0]), int(c[1]), int(c[2]), bc["peak"]))
        else:
            print("   contador: NO HAY tinta en x 320..378 (peak %.0f vs bg %.0f)"
                  % (bc["peak"] if bc else -1, bg))


# ================================================================ PLATE
def sec_plate(panel):
    hp("5) FILA ACTIVA (Modules) - placa / spine")
    L_, T_ = panel["left"], panel["top"]
    sp("extension vertical de la placa (columna limpia x=372 y x=200)")
    for x in (200, 300, 372):
        col = [(y, round(Lxy(x, y))) for y in range(226, 300)]
        print("   x=%d:" % x)
        print("     " + " ".join("%d:%.0f" % t for t in col))
    sp("extension horizontal de la placa (fila central y=262 y y=240)")
    for y in (240, 262, 280):
        row = [(x, round(Lxy(x, y))) for x in range(118, 140)]
        print("   y=%d izq %s" % (y, row))
        row = [(x, round(Lxy(x, y))) for x in range(362, 386)]
        print("   y=%d der %s" % (y, row))
    sp("colores de la placa (relleno) - muestras lejos de tinta")
    for (x, y) in [(140, 240), (140, 268), (200, 240), (200, 284), (300, 240), (300, 284),
                   (330, 240), (365, 262), (230, 262), (128, 262), (130, 240), (130, 284)]:
        print("   (%d,%d) -> %s" % (x, y, px[x, y]))
    sp("spine izquierdo (barra vertical brillante)")
    for x in range(122, 140):
        vals = [round(Lxy(x, y)) for y in range(236, 290, 6)]
        print("   x=%d lum=%s  RGB(y=262)=%s" % (x, vals, px[x, 262]))
    sp("spine: extension vertical (x=130)")
    print("   " + " ".join("%d:%.0f" % (y, Lxy(130, y)) for y in range(228, 298)))
    return


# ================================================================ SEPARATORS
def sec_separators(panel):
    hp("6) LINEAS SEPARADORAS HORIZONTALES")
    sp("barrido: filas cuyo brillo medio (x 200..360) supera en >5 la media de sus vecinas")
    for y in range(120, 860):
        m = sum(Lxy(x, y) for x in range(200, 361)) / 161.0
        u = sum(Lxy(x, y - 5 + k) for k in range(3) for x in range(200, 361)) / (161.0 * 3)
        d = sum(Lxy(x, y + 3 + k) for k in range(3) for x in range(200, 361)) / (161.0 * 3)
        if m - (u + d) / 2 > 5:
            print("   y=%4d  lum=%.1f  base=%.1f  delta=+%.1f" % (y, m, (u + d) / 2, m - (u + d) / 2))
    sp("detalle de cada linea: extension en x y color")
    for y in (463, 464, 783):
        row = []
        for x in range(118, 396):
            base = (Lxy(x, y - 5) + Lxy(x, y - 6) + Lxy(x, y + 5) + Lxy(x, y + 6)) / 4.0
            row.append((x, Lxy(x, y) - base))
        mx = max(v for _, v in row)
        lit = [x for x, v in row if v > mx * 0.5]
        print("   y=%d  delta_max=%.1f  x %d..%d  (w=%d img, %.2f con)"
              % (y, mx, lit[0], lit[-1], lit[-1] - lit[0], (lit[-1] - lit[0]) / S))
        xm = (lit[0] + lit[-1]) // 2
        print("        color en el centro: %s   a 1/4: %s" % (px[xm, y], px[lit[0] + (lit[-1] - lit[0]) // 4, y]))
        print("        desfase desde borde izq: %s ; hasta hairline: %s"
              % (both(lit[0] - panel["left"]), both(median([394]) - lit[-1])))


# ================================================================ FOOTER
def sec_footer(panel):
    hp("7) FOOTER")
    L_, T_ = panel["left"], panel["top"]
    sp("perfil vertical (x 320..380, zona del boton) y (x 250..290)")
    for x0, x1 in ((320, 380), (250, 290)):
        print("   x %d..%d:" % (x0, x1))
        print("     " + " ".join("%d:%.0f" % (y, sum(Lxy(x, y) for x in range(x0, x1 + 1)) / (x1 - x0 + 1))
                                 for y in range(776, 800)))
        print("     " + " ".join("%d:%.0f" % (y, sum(Lxy(x, y) for x in range(x0, x1 + 1)) / (x1 - x0 + 1))
                                 for y in range(800, 850)))
    sp("AVATAR")
    ba = ink_box(126, 190, 796, 852, bg=patch_med(300, 320, 790, 800), frac=0.5)
    show("avatar", ba, L_, T_)
    if ba:
        print("   color medio: %s" % (tuple(int(v) for v in color_mean(int(ba["x0"]) + 4, int(ba["x1"]) - 4,
                                                                     int(ba["y0"]) + 4, int(ba["y1"]) - 4)),))
    sp("NOMBRE DE JUGADOR")
    bn = ink_box(192, 300, 800, 826, bg=patch_med(300, 320, 790, 800), frac=0.5)
    show("nombre", bn, L_, T_)
    if bn:
        c = crisp_color(int(bn["x0"]), int(bn["x1"]), int(bn["y0"]), int(bn["y1"]), 0.05)
        print("   color RGB: (%d,%d,%d)" % (int(c[0]), int(c[1]), int(c[2])))
    sp("ESTADO (segunda linea)")
    bs = ink_box(192, 300, 826, 850, bg=patch_med(300, 320, 820, 828), frac=0.5)
    show("estado", bs, L_, T_)
    if bs:
        c = crisp_color(int(bs["x0"]), int(bs["x1"]), int(bs["y0"]), int(bs["y1"]), 0.05)
        print("   color RGB: (%d,%d,%d)" % (int(c[0]), int(c[1]), int(c[2])))
    sp("BOTON REDONDEADO DERECHO")
    for y in range(800, 848, 2):
        row = []
        for x in range(310, 392):
            base = (Lxy(x, 790) + Lxy(x, 792)) / 2.0
            row.append((x, Lxy(x, y) - base))
        lit = [x for x, v in row if v > 4]
        print("   y=%d  x %s..%s" % (y, lit[0] if lit else "-", lit[-1] if lit else "-"))
    sp("colores del boton")
    for (x, y) in [(322, 822), (330, 812), (348, 822), (376, 822), (350, 806), (350, 842), (320, 823), (378, 823)]:
        print("   (%d,%d) -> %s" % (x, y, px[x, y]))
    sp("icono de sliders dentro del boton")
    bi = ink_box(328, 372, 810, 836, bg=patch_med(310, 318, 810, 836), frac=0.5)
    show("icono sliders", bi, L_, T_)
    if bi:
        c = crisp_color(int(bi["x0"]), int(bi["x1"]), int(bi["y0"]), int(bi["y1"]), 0.05)
        print("   color RGB: (%d,%d,%d)" % (int(c[0]), int(c[1]), int(c[2])))


def letter_cap(x0, x1, y0, y1, bg):
    """cap height of the FIRST letter of a label (excludes descenders)"""
    cp = prof_col(x0, x1, y0, y1)
    thr = bg + (max(cp) - bg) * 0.5
    # first run of columns above threshold = leading capital
    i = 0
    while i < len(cp) and cp[i] < thr:
        i += 1
    j = i
    while j + 1 < len(cp) and cp[j + 1] >= thr:
        j += 1
    if j <= i:
        return None
    lx0, lx1 = x0 + i, x0 + j
    b = ink_box(lx0, lx1, y0, y1, bg=bg, frac=0.5)
    return lx0, lx1, b


def sec_extra(panel):
    L_, T_ = panel["left"], panel["top"]
    hp("4b) ALTO DE MAYUSCULAS (solo la letra inicial, sin descendentes)")
    for name, y0, y1 in ROWS:
        bg = patch_med(340, 375, y0, y1) if name != "Modules" else patch_med(340, 375, y0, y0 + 2)
        r = letter_cap(200, 310, y0, y1, bg)
        if r:
            lx0, lx1, b = r
            print("   %-13s 1a letra x %.2f..%.2f  cap-height %s  (y %.2f..%.2f)"
                  % (name, lx0, lx1, both(b["h"]) if b else "--", b["y0"], b["y1"]))
    for name, (y0, y1) in (("MODULES&CONFIG", (204, 230)), ("APPEARANCE", (479, 503))):
        bg = patch_med(345, 375, y0, y1)
        r = letter_cap(128, 340, y0, y1, bg)
        if r:
            lx0, lx1, b = r
            print("   %-13s 1a letra x %.2f..%.2f  cap-height %s (todas mayusculas)"
                  % (name, lx0, lx1, both(b["h"])))

    hp("5b) PLACA ACTIVA: radio, chapa del contador, gradiente")
    sp("radio de esquina derecha de la placa (x del borde derecho por fila)")
    for y in range(234, 252):
        e = None
        for x in range(384, 350, -1):
            a, b = Lxy(x, y), Lxy(x - 1, y)
            if a >= 46 > b:
                e = x - (a - 46) / (a - b)
                break
        print("    y=%d  x_der=%s  (dx vs recta %s)" % (y, f(e) if e else "--",
                                                       f(378.5 - e) if e else "--"))
    sp("gradiente del relleno de la placa (fila y=240 y y=284, sin tinta)")
    for y in (240, 284):
        print("   y=%d: " % y + "  ".join("%d:%s" % (x, px[x, y]) for x in (136, 160, 200, 240, 280, 320, 360, 374)))
    sp("chapa (badge) del contador dentro de la placa")
    for y in (248, 252, 262, 274, 278):
        row = " ".join("%d:%.0f" % (x, Lxy(x, y)) for x in range(325, 378, 4))
        print("   y=%d %s" % (y, row))
    print("   bordes de la chapa con umbral lum>65 :")
    for y in (250, 262, 274):
        xs = [x for x in range(320, 380) if Lxy(x, y) > 65]
        print("     y=%d -> x %d..%d" % (y, min(xs), max(xs)))
    print("   color de la chapa: (365,262)=%s  (368,268)=%s" % (px[365, 262], px[368, 268]))

    hp("7b) BOTON DEL FOOTER: caja, radio, relleno, borde")
    sp("borde: maximo local de luminancia por fila (izquierda y derecha)")
    for y in range(802, 846, 2):
        lx = min(range(310, 400), key=lambda x: 0)  # placeholder
        vals = [(x, Lxy(x, y)) for x in range(310, 386)]
        # left border = local max among x 312..330 ; right = local max 370..384
        lseg = max([v for v in vals if v[0] <= 332], key=lambda t: t[1])
        rseg = max([v for v in vals if v[0] >= 370], key=lambda t: t[1])
        print("   y=%d  izq x=%d lum=%.0f   der x=%d lum=%.0f" % (y, lseg[0], lseg[1], rseg[0], rseg[1]))
    sp("borde superior/inferior (maximo por columna en y 798..806 y 838..848)")
    for x in (330, 350, 370):
        top = max([(y, Lxy(x, y)) for y in range(796, 810)], key=lambda t: t[1])
        bot = max([(y, Lxy(x, y)) for y in range(836, 850)], key=lambda t: t[1])
        print("   x=%d  top y=%d lum=%.0f   bottom y=%d lum=%.0f" % (x, top[0], top[1], bot[0], bot[1]))
    sp("relleno del boton (puntos interiores sin tinta)")
    for p in [(330, 836), (345, 812), (352, 838), (360, 810), (368, 836), (326, 824), (374, 838)]:
        print("   %s -> %s" % (p, px[p[0], p[1]]))
    sp("extension del icono de sliders (dos pistas verticales)")
    for y in (816, 822, 828):
        xs = [x for x in range(320, 384) if Lxy(x, y) > 90]
        print("   y=%d tinta brillante: %s" % (y, xs))
    bi = ink_box(322, 384, 808, 838, bg=patch_med(330, 380, 836, 842), frac=0.5)
    show("icono sliders", bi, L_, T_)

    hp("2b) LOGO: caja exacta y gradiente")
    b = ink_box(140, 216, 98, 172, bg=44.0, frac=0.4)
    show("logo A", b, L_, T_)
    sp("gradiente vertical del trazo (puntos dentro de la tinta)")
    pts = [(181, 107), (184, 112), (186, 118), (170, 130), (163, 140), (157, 150), (152, 160),
           (190, 120), (196, 152), (172, 162)]
    for p in pts:
        print("   (%d,%d) -> %s  lum %d" % (p[0], p[1], px[p[0], p[1]], Lxy(p[0], p[1])))
    sp("barrido horizontal del logo (y=110 y y=150)")
    for y in (110, 150):
        xs = [x for x in range(140, 220) if Lxy(x, y) > 70]
        print("   y=%d tinta x %s..%s" % (y, min(xs) if xs else '-', max(xs) if xs else '-'))

    hp("4c) VERIFICACION: contadores de las 7 filas (tinta en x 300..390)")
    for name, y0, y1 in ROWS:
        bg = patch_med(340, 375, y0, y1)
        vals = [(x, max(Lxy(x, y) for y in range(y0, y1 + 1))) for x in range(300, 390)]
        hot = [x for x, v in vals if v > bg + 35]
        print("   %-13s bg=%.0f  columnas con tinta: %s"
              % (name, bg, ("%d..%d (%d cols)" % (min(hot), max(hot), len(hot))) if hot else "NINGUNA"))


def crops():
    """zoom crops for visual cross-check (written to dist/)"""
    if not os.path.isdir(DIST):
        os.makedirs(DIST)
    jobs = [("target-sidebar-zoom.png", (110, 74, 400, 868), 3),
            ("target-brand-zoom.png", (120, 90, 340, 180), 4),
            ("target-plate-zoom.png", (118, 226, 400, 300), 4),
            ("target-footer-zoom.png", (120, 776, 400, 860), 4),
            ("target-hdr-zoom.png", (120, 200, 400, 235), 4),
            ("target-sep-zoom.png", (120, 450, 400, 480), 6)]
    for name, box, k in jobs:
        c = im.crop(box)
        c = c.resize((c.width * k, c.height * k), Image.NEAREST)
        p = os.path.join(DIST, name)
        c.save(p)
        print("   %s  %s  (x%d)" % (p, c.size, k))


if __name__ == "__main__":
    which = sys.argv[1] if len(sys.argv) > 1 else "all"
    panel = sec_panel()
    if which in ("all", "div"):
        sec_divider(panel)
    if which in ("all", "bg"):
        sec_bg(panel)
    if which in ("all", "brand"):
        sec_brand(panel)
    if which in ("all", "hdr"):
        sec_headers(panel)
    if which in ("all", "rows"):
        sec_rows(panel)
    if which in ("all", "plate"):
        sec_plate(panel)
    if which in ("all", "sep"):
        sec_separators(panel)
    if which in ("all", "foot"):
        sec_footer(panel)
    if which in ("all", "extra"):
        sec_extra(panel)
    if which in ("all", "crops"):
        hp("CROPS (dist/)")
        crops()