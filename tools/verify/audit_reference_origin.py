"""audit_reference_origin.py -- mide la referencia y decide en que origen esta cada numero.

QUE hace
--------
Vuelve a medir sobre Redesing Visual/NuevaInterfazAugustus.png (1672x941) los bordes
del panel, el hairline del rail y una lista de elementos del layout, y expresa cada
medida en las DOS bases de coordenadas que circulan por el proyecto:

  base "brief" : (116.00, 78.00)  primer pixel/linea totalmente interiores del panel
  base "true"  : (112.64, 75.82)  borde real del panel (cruce al 50% del antialias)

Para cada elemento dice cuanto se aparta de lo que declara target_spec.py en cada base
y cual gana. Eso es lo que justifica el campo `basis` del spec y lo que permite avisar
de que los numeros del brief NO estan todos en el mismo origen.

POR QUE
-------
Un error de origen no se ve en una tabla de numeros: se ve cuando el 90% de las claves
del bloque de contenido fallan por el mismo -2.73 / -1.77 px. Medir el borde real y
compararlo con las dos bases convierte esa sospecha en un dato.

COMO SE EJECUTA
---------------
  python audit_reference_origin.py             # informe completo
  python audit_reference_origin.py --json a.json
  python audit_reference_origin.py --only panel rail content
"""

from __future__ import annotations

import argparse
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import target_spec as spec  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
IMAGE = os.path.join(WORKSPACE, spec.REFERENCE_IMAGE)

SCALE = spec.SCALE
BASE_BRIEF = spec.ORIGIN_BRIEF
BASE_TRUE = spec.ORIGIN_TRUE


# --------------------------------------------------------------- utilidades ---
def _lum(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def _median(vals):
    v = sorted(vals)
    return v[len(v) // 2]


class Ref:
    def __init__(self, path):
        self.im = Image.open(path).convert("RGB")
        self.px = self.im.load()
        self.w, self.h = self.im.size

    def lum(self, x, y):
        return _lum(self.px[x, y])

    def col_profile(self, x0, x1, y0, y1):
        return [max(self.lum(x, y) for y in range(y0, y1 + 1)) for x in range(x0, x1 + 1)]

    def row_profile(self, x0, x1, y0, y1):
        return [max(self.lum(x, y) for x in range(x0, x1 + 1)) for y in range(y0, y1 + 1)]

    def median_col(self, x0, x1, y0, y1):
        """mediana de la columna x sobre y0..y1"""
        return [_median([self.lum(x, y) for y in range(y0, y1 + 1)]) for x in range(x0, x1 + 1)]

    def median_row(self, x0, x1, y0, y1):
        return [_median([self.lum(x, y) for x in range(x0, x1 + 1)]) for y in range(y0, y1 + 1)]

    def pct(self, x0, x1, y0, y1, q):
        vals = sorted(self.lum(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1))
        return vals[max(0, min(len(vals) - 1, int(len(vals) * q)))]


def crossing(profile, offset, level, lo, hi):
    """Cruce sub-pixel de `level` recorriendo el perfil de lo a hi."""
    rng = range(lo, hi) if lo < hi else range(lo, hi, -1)
    for i in rng:
        if i < 0 or i >= len(profile) - 1:
            continue
        a, b = profile[i], profile[i + 1]
        if a == b:
            continue
        if (a - level) * (b - level) <= 0:
            return offset + i + (level - a) / (b - a)
    return None


def step_edge(profile, offset, bg_level, fg_level):
    """Primer cruce al 50% entre el fondo y el primer plano, recorriendo desde el indice 0."""
    level = (bg_level + fg_level) / 2.0
    return crossing(profile, offset, level, 0, len(profile) - 1)


def ink_box(ref, x0, x1, y0, y1, bg=None, frac=0.5):
    """Caja sub-pixel de la tinta de una ventana, con el mismo criterio que measure_target_full.py."""
    if bg is None:
        bg = ref.pct(x0, x1, y0, y1, 0.10)
    cp = ref.col_profile(x0, x1, y0, y1)
    rp = ref.row_profile(x0, x1, y0, y1)
    peak = max(max(cp), max(rp))
    level = bg + (peak - bg) * frac
    icp = [i for i, v in enumerate(cp) if v >= level]
    irp = [i for i, v in enumerate(rp) if v >= level]
    if not icp or not irp:
        return None
    xa = crossing(cp, x0, level, max(0, icp[0] - 1), 0)
    xb = crossing(cp, x0, level, min(len(cp) - 2, icp[-1]), len(cp) - 1)
    ya = crossing(rp, y0, level, max(0, irp[0] - 1), 0)
    yb = crossing(rp, y0, level, min(len(rp) - 2, irp[-1]), len(rp) - 1)
    if None in (xa, xb, ya, yb):
        return None
    return (xa, xb, ya, yb)


# ------------------------------------------------------------------ medidas ---
def panel_edges(ref):
    """Bordes del panel al 50% entre el interior y lo que hay fuera."""
    left = []
    for y in range(120, 840, 6):
        inside = _median([ref.lum(x, y) for x in range(118, 124)])
        outside = _median([ref.lum(x, y) for x in range(104, 110)])
        if outside - inside < 20:
            continue
        e = crossing([ref.lum(x, y) for x in range(104, 126)], 104, (inside + outside) / 2, 0, 21)
        if e:
            left.append(e)
    right = []
    for y in range(120, 840, 6):
        inside = _median([ref.lum(x, y) for x in range(1544, 1556)])
        outside = _median([ref.lum(x, y) for x in range(1564, 1578)])
        if outside - inside < 20:
            continue
        e = crossing([ref.lum(x, y) for x in range(1544, 1590)], 1544,
                     (inside + outside) / 2, 45, 0)
        if e:
            right.append(e)
    top = []
    for x in range(200, 1500, 8):
        inside = _median([ref.lum(x, y) for y in range(84, 90)])
        outside = _median([ref.lum(x, y) for y in range(66, 72)])
        if outside - inside < 20:
            continue
        e = crossing([ref.lum(x, y) for y in range(66, 92)], 66, (inside + outside) / 2, 0, 25)
        if e:
            top.append(e)
    bottom = []
    for x in range(200, 1500, 8):
        inside = _median([ref.lum(x, y) for y in range(852, 860)])
        outside = _median([ref.lum(x, y) for y in range(868, 880)])
        if outside - inside < 10:
            continue
        e = crossing([ref.lum(x, y) for y in range(852, 892)], 852, (inside + outside) / 2, 0, 39)
        if e:
            bottom.append(e)
    return {
        "left": _median(left) if left else None,
        "right": _median(right) if right else None,
        "top": _median(top) if top else None,
        "bottom": _median(bottom) if bottom else None,
        "n": (len(left), len(right), len(top), len(bottom)),
    }


def rail_hairline(ref):
    """x del hairline que separa rail y contenido, y su deriva con y."""
    xs = []
    for y in range(120, 850, 10):
        seg = [ref.lum(x, y) for x in range(386, 402)]
        base = _median(seg)
        i = seg.index(max(seg))
        if max(seg) - base < 4:
            continue
        if i == 0 or i == len(seg) - 1:
            xs.append((y, 386 + i))
            continue
        a, b, c = seg[i - 1], seg[i], seg[i + 1]
        # centroide de la linea (3 px) sobre la base local
        w = [max(v - base, 0) for v in (a, b, c)]
        tot = sum(w)
        xs.append((y, 386 + i - 1 + (w[1] + 2 * w[2]) / tot if tot else 386 + i))
    if not xs:
        return None
    return {"median": _median([x for _, x in xs]), "min": min(x for _, x in xs),
            "max": max(x for _, x in xs), "n": len(xs)}


def line_centre(ref, x0, x1, y_guess, span=6):
    """Centro sub-pixel de una linea horizontal brillante: promedio de sus dos cruces al 50%."""
    cp = ref.median_row(x0, x1, y_guess - span, y_guess + span)
    bg = min(cp)
    level = bg + (max(cp) - bg) * 0.5
    a = crossing(cp, y_guess - span, level, 0, len(cp) - 1)
    b = crossing(cp, y_guess - span, level, len(cp) - 1, 0)
    if a is None or b is None:
        return None
    return (a + b) / 2.0


def plate_edges(ref, x0, x1, y0, y1, bg_l, bg_r, fg):
    """Bordes izquierdo y derecho de una placa. bg_l / bg_r / fg son ventanas de columnas
    (rangos inclusive) con el fondo a la izquierda, el fondo a la derecha y el relleno."""
    cp = ref.median_col(x0, x1, y0, y1)

    def med(win):
        return _median(cp[win[0] - x0:win[1] - x0 + 1])

    f = med(fg)
    left = crossing(cp, x0, (med(bg_l) + f) / 2.0, 0, len(cp) - 1)
    right = crossing(cp, x0, (med(bg_r) + f) / 2.0, len(cp) - 1, 0)
    return left, right


def probes(ref):
    """[(etiqueta, clave del spec o None, eje, valor en px de imagen, vota)]"""
    out = []

    def add(tag, key, axis, value, vote=True):
        if value is not None:
            out.append((tag, key, axis, value, vote))

    # --- bloque CONTENIDO
    b = ink_box(ref, 515, 625, 98, 130)
    if b:
        add("tinta del titulo 'Modules' (x0)", "header.title.x0", "x", b[0])
        add("tinta del titulo 'Modules' (y0)", "header.title.y0", "y", b[2])
    add("regla bajo la cabecera (centro)", "header.rule_y", "y", line_centre(ref, 600, 900, 147))
    cp = ref.median_row(1330, 1360, 214, 232)
    add("borde de arriba de la tarjeta 1", "cards.first_y0", "y",
        step_edge(cp, 214, _median(cp[:3]), _median(cp[-3:])))
    b = ink_box(ref, 436, 526, 238, 266)
    if b:
        add("tinta del nombre (AntiBot)", "card.name.x", "x", b[0])
    left, right = plate_edges(ref, 1440, 1470, 252, 268, (1441, 1445), (1465, 1468), (1454, 1460))
    add("track del toggle (borde izq.)", "card.toggle.track_x0", "x", left)
    left, right = plate_edges(ref, 1492, 1520, 252, 268, (1512, 1516), (1500, 1508), (1495, 1499))
    add("track del toggle (borde der.; el pomo tapa el borde)", "card.toggle.track_x1", "x", right,
        vote=False)
    left, right = plate_edges(ref, 1526, 1552, 320, 420, (1527, 1531), (1546, 1550), (1537, 1540))
    add("scrollbar (borde izq. del pulgar)", "scroll.x0", "x", left)
    add("scrollbar (borde der. del pulgar)", "scroll.x1", "x", right)
    left, right = plate_edges(ref, 404, 424, 176, 182, (404, 409), (421, 423), (415, 419))
    add("chip 'All' (borde izq.; solo 8 niveles de contraste)", "chips.All.x0", "x", left, vote=False)
    left, right = plate_edges(ref, 488, 512, 176, 182, (506, 510), (494, 499), (494, 499))
    add("chip 'All' (borde der.; tinta cercana)", "chips.All.x1", "x", right, vote=False)

    # --- bloque SIDEBAR
    b = ink_box(ref, 125, 300, 200, 232)
    if b:
        add("cabecera 'MODULES & CONFIG' (centro y)", "sidebar.group1.yc", "y", (b[2] + b[3]) / 2)
        add("cabecera 'MODULES & CONFIG' (x0)", "sidebar.group.x", "x", b[0])
    b = ink_box(ref, 125, 300, 478, 512)
    if b:
        add("cabecera 'APPEARANCE' (centro y)", "sidebar.group2.yc", "y", (b[2] + b[3]) / 2)
    add("separador 1", "sidebar.sep1.y", "y", line_centre(ref, 150, 370, 463))
    add("separador 2", "sidebar.sep2.y", "y", line_centre(ref, 150, 370, 783))
    rows = [(1, 264.8, True), (2, 318.2, True), (3, 370.2, False), (4, 421.9, False),
            (5, 538.9, True), (6, 590.2, True), (7, 640.7, True)]
    for i, yc, vote in rows:
        y0, y1 = int(yc) - 13, int(yc) + 13
        b = ink_box(ref, 206, 296, y0, y1)
        if b:
            note = "" if vote else " (con descendente: no vota)"
            add("fila %d (centro y de la etiqueta)%s" % (i, note), "sidebar.row%d.yc" % i, "y",
                (b[2] + b[3]) / 2, vote)
            if i == 1:
                add("etiqueta de la fila 1 (x0)", "sidebar.row.label_x", "x", b[0])
        bi = ink_box(ref, 140, 198, y0, y1)
        if bi:
            add("icono de la fila %d (centro x)" % i, "sidebar.row.icon_cx", "x", (bi[0] + bi[1]) / 2)
    left, right = plate_edges(ref, 314, 380, 254, 272, (316, 320), (374, 377), (340, 352))
    add("chapa del contador, fila 1 (centro x)", "sidebar.row.count_cx", "x",
        None if left is None or right is None else (left + right) / 2)
    b = ink_box(ref, 130, 215, 90, 175, bg=44.0, frac=0.4)
    if b:
        add("logo (x0)", "sidebar.brand.logo.x", "x", b[0])
        add("logo (y0)", "sidebar.brand.logo.y", "y", b[2])
    b = ink_box(ref, 205, 330, 105, 146)
    if b:
        add("'Augustus' (x0)", "sidebar.brand.wordmark.x0", "x", b[0])
    b = ink_box(ref, 190, 305, 798, 826)
    if b:
        add("nombre del footer (x0)", "sidebar.footer.name.x", "x", b[0])
    left, right = plate_edges(ref, 116, 150, 240, 288, (116, 120), (144, 147), (134, 140))
    add("placa activa (borde izq.)", "sidebar.plate.x", "x", left)
    return out


def to_content(img_value, axis, base):
    return (img_value - (base[0] if axis == "x" else base[1])) / SCALE


def classify(ref):
    """El objetivo del spec NO se mueve: lo que se mueve es la base de medida. Si el autor
    midio en (116, 78), el delta en esa base sale ~0 y en la otra ~shift; y al reves."""
    rows = []
    for tag, key, axis, img, vote in probes(ref):
        if key is None or key not in spec.SPEC:
            rows.append({"tag": tag, "key": key, "axis": axis, "img": img,
                         "brief": None, "true": None, "d_brief": None, "d_true": None, "wins": "-"})
            continue
        e = spec.SPEC[key]
        target = e["value"]
        c_brief = to_content(img, axis, BASE_BRIEF)
        c_true = to_content(img, axis, BASE_TRUE)
        d_brief = c_brief - target
        d_true = c_true - target
        if not vote:
            wins = "n/a"
        elif e["basis"] == "ext":
            wins = "n/a"
        elif abs(d_brief) <= 0.6 and abs(d_true) <= 0.6:
            wins = "empate"
        elif abs(d_brief) < abs(d_true):
            wins = "brief"
        else:
            wins = "true"
        rows.append({"tag": tag, "key": key, "axis": axis, "img": img,
                     "brief": c_brief, "true": c_true, "d_brief": d_brief, "d_true": d_true,
                     "wins": wins, "vote": vote})
    return rows


# ------------------------------------------------------------------- informe ---
def main(argv=None):
    ap = argparse.ArgumentParser(description="Comprueba en que origen de coordenadas esta cada numero.")
    ap.add_argument("--json", metavar="PATH")
    ap.add_argument("--only", nargs="*", default=[], help="panel rail content sidebar")
    a = ap.parse_args(argv)

    ref = Ref(IMAGE)
    edges = panel_edges(ref)
    hair = rail_hairline(ref)
    rows = classify(ref)

    print("=" * 104)
    print("AUDITORIA DEL ORIGEN  -  %s  (%dx%d)" % (spec.REFERENCE_IMAGE, ref.w, ref.h))
    print("=" * 104)

    if not a.only or "panel" in a.only:
        print("\n1) BORDES DEL PANEL (cruce al 50% del antialias, px de imagen)")
        for k, v in (("izquierdo", edges["left"]), ("superior", edges["top"]),
                     ("derecho", edges["right"]), ("inferior", edges["bottom"])):
            print("   %-10s %s   (n=%d)" % (k, "%.2f" % v if v is not None else "no medible",
                                            edges["n"][("izquierdo", "superior", "derecho", "inferior").index(k)]))
        if edges["left"] and edges["top"] and edges["right"] and edges["bottom"]:
            w = (edges["right"] - edges["left"]) / SCALE
            h = (edges["bottom"] - edges["top"]) / SCALE
            print("   extension  : %.2f x %.2f px de contenido" % (w, h))
            print("   spec dice  : %.2f x %.2f  -> delta %+.2f / %+.2f"
                  % (spec.SPEC["panel.w"]["value"], spec.SPEC["panel.h"]["value"],
                     spec.SPEC["panel.w"]["value"] - w, spec.SPEC["panel.h"]["value"] - h))
            print("   => el origen del cliente es el borde real (%.2f, %.2f); con (116, 78) la extension"
                  % (edges["left"], edges["top"]))
            print("      habria sido %.2f x %.2f y no cuadraria con el brief"
                  % ((edges["right"] - 116) / SCALE, (edges["bottom"] - 78) / SCALE))

    if not a.only or "rail" in a.only:
        print("\n2) HAIRLINE DEL RAIL")
        if hair:
            print("   x = %.2f  (deriva %.2f..%.2f con y, n=%d)" % (hair["median"], hair["min"], hair["max"], hair["n"]))
            print("   ancho del rail desde el borde real : %.2f px contenido  (spec %.2f)"
                  % ((hair["median"] - BASE_TRUE[0]) / SCALE, spec.SPEC["panel.rail_w"]["value"]))
            print("   ancho del rail desde (116.00, 78) : %.2f px contenido"
                  % ((hair["median"] - BASE_BRIEF[0]) / SCALE))

    if not a.only or "content" in a.only or "sidebar" in a.only:
        print("\n3) ELEMENTOS: medida en las dos bases y contra el spec")
        print("   %-38s %-26s %9s %9s %8s %8s  %s"
              % ("elemento", "clave", "brief", "true", "d_brief", "d_true", "gana"))
        for r in rows:
            if not a.only and r["brief"] is None:
                continue
            if r["brief"] is None:
                print("   %-38s %-26s %9.2f %9.2f %8s %8s  %s" % (r["tag"], r["key"] or "-", 0, 0, "-", "-", "-"))
                continue
            print("   %-38s %-26s %9.2f %9.2f %+8.2f %+8.2f  %s"
                  % (r["tag"], r["key"], r["brief"], r["true"], r["d_brief"], r["d_true"], r["wins"]))

    votes = [r["wins"] for r in rows if r["wins"] in ("brief", "true")]
    print("\n4) VEREDICTO")
    print("   %d elementos con base inequivoca: %d a favor de 'true' (borde real), %d de 'brief' (116/78), %d empates"
          % (len(votes), votes.count("true"), votes.count("brief"),
             sum(1 for r in rows if r["wins"] == "empate")))
    brief_keys = sorted({r["key"].split(".")[0] for r in rows if r["wins"] == "brief"})
    true_keys = sorted({r["key"].split(".")[0] for r in rows if r["wins"] == "true"})
    print("   secciones en 'brief' : %s" % (", ".join(brief_keys) or "-"))
    print("   secciones en 'true'  : %s" % (", ".join(true_keys) or "-"))
    print("   => el brief mezcla las dos bases: las posiciones del bloque CONTENIDO estan en (116, 78)")
    print("      y las del SIDEBAR en (112.64, 75.82). Con el cliente usando el borde real, cada")
    print("      posicion del contenido necesita +%.3f px en x y +%.3f px en y." % spec.SHIFT)

    if a.json:
        with open(a.json, "w", encoding="utf-8") as fh:
            json.dump({"edges": edges, "hairline": hair, "rows": rows,
                       "votes": {"true": votes.count("true"), "brief": votes.count("brief"),
                                 "tie": sum(1 for r in rows if r["wins"] == "empate")}}, fh,
                      indent=2, ensure_ascii=False)
        print("\n   informe: %s" % a.json)
    return 0


if __name__ == "__main__":
    sys.exit(main())