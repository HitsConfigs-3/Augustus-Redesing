"""target_spec.py -- fuente unica de verdad de la geometria objetivo del ClickGUI.

QUE es
------
Todas las medidas que el cliente (Java) debe dibujar, en px de CONTENIDO, con
origen en la esquina superior izquierda del panel. El cliente vuelca su geometria
real a dist/layout_dump.txt y `compare_layout.py` contrasta clave por clave.

POR QUE existe el campo `basis` (leer antes de tocar cualquier numero)
---------------------------------------------------------------------
La referencia Redesing Visual/NuevaInterfazAugustus.png (1672x941) tiene el borde
real del panel en (112.64, 75.82) (cruce al 50% del borde, medido en
audit_reference_origin.py). Los numeros del brief NO salieron todos de ese origen:

  * borde real      (112.64, 75.82) -> bloque SIDEBAR + todos los tamanos
  * primer pixel interior (116, 78) -> bloque CONTENIDO (cabecera, chips, tarjetas,
                                       scrollbar, barra de titulo)

Comprobacion: la tinta del titulo "Modules" esta en x imagen 523.95; el brief dice
331.01 = (523.95-116)/S, mientras el borde real da 333.73. En cambio el centro del
header "MODULES & CONFIG" esta en y imagen 216.16; el brief dice 113.86 =
(216.16-75.82)/S (el origen interior daria 112.09). Es decir: los dos bloques del
brief usan origenes distintos, y con el cliente usando el borde real (como manda el
brief) TODAS las posiciones del bloque CONTENIDO quedan +2.727 px en x y +1.769 px
en y respecto a su tinta.

Por eso cada entrada guarda:
  value     = el numero tal como lo dio el brief (columna "brief")
  basis     = "brief" (posicion en el origen interior), "true" (posicion ya medida
              desde el borde real) o "ext" (tamano/gap/radio: invariante al origen)
  true_value= value + desplazamiento para las posiciones de basis "brief"

`compare_layout.py --origin true` (por defecto) compara contra `true_value`;
`--origin brief` compara contra el numero literal del brief.

QUE NO hace
-----------
No dibuja ni mide el cliente: solo declara objetivos y verificaciones internas
(`python target_spec.py`).

COMO SE EJECUTA
---------------
  python target_spec.py                       informe: origen, self-checks, tabla de constantes
  python target_spec.py --json spec.json      export legible por maquina
  python target_spec.py --emit-dump dist/layout_dump.sample.txt --origin brief
  python target_spec.py --legacy              solo la tabla de constantes del cliente
"""

from __future__ import annotations

import argparse
import json
import os
import sys

# ---------------------------------------------------------------- referencia ---
REFERENCE_IMAGE = os.path.join("Redesing Visual", "NuevaInterfazAugustus.png")
REFERENCE_SIZE = (1672, 941)

# px de imagen por px de contenido. El brief la fija en 281/228 (el mismo valor que
# se usa para pasar de una base a otra); se valida abajo en self_checks contra dos
# extensiones medidas de forma independiente (panel y rail).
SCALE = 1.232456

# Origen del cliente = borde real del panel (cruce al 50%, px de imagen).
ORIGIN_TRUE = (112.64, 75.82)
# Origen con el que se midieron las posiciones del bloque CONTENIDO del brief = primer
# pixel/linea totalmente interiores del panel.
ORIGIN_BRIEF = (116.0, 78.0)

SHIFT = ((ORIGIN_BRIEF[0] - ORIGIN_TRUE[0]) / SCALE, (ORIGIN_BRIEF[1] - ORIGIN_TRUE[1]) / SCALE)

# Tolerancias por defecto (px de contenido / nivel por canal RGB).
DEFAULT_TOL = 0.6
COLOR_TOL = 3

# Anclas medidas sobre la referencia (px de imagen) en audit_reference_origin.py.
MEASURED_ANCHORS = {
    "panel.border_img": {
        "value": (112.7, 75.9, 1558.4, 865.6),
        "note": "bordes izq/arr/der/aba al 50%; extension = 1173.05 x 640.70 px contenido",
    },
    "panel.rail_divider_img_x": {
        "value": 394.0,
        "note": "centro del hairline; deriva de 392.5 (arriba) a 395.5 (abajo); 228.28 px contenido desde el borde real",
    },
    "sidebar.count_column_img_cx": {
        "value": 346.5,
        "note": "centro de la chapa del contador en la fila activa (tinta 325..367, bordes al 50% 326..368); "
                "189.4..190.5 px contenido desde el borde real. El brief dice 283 -> conflicto registrado",
    },
}

POSITIONAL_KINDS = ("pos_x", "pos_y")
_KIND_UNIT = {
    "pos_x": "px",
    "pos_y": "px",
    "ext": "px",
    "color": "rgb",
    "color_range": "rgb",
    "flag": "bool",
    "note": "texto",
}

SPEC: "dict[str, dict]" = {}


def _entry(key, value, kind, *, basis=None, tol=None, note="", src="brief",
           as_given=None, advisory=None):
    """Registra una clave. `advisory` marca claves que NO deciden el veredicto:
    'derived' (objetivo deducido, no medido) o 'conflict' (el brief y la referencia
    no coinciden; se comparan solo con --strict)."""
    if kind not in _KIND_UNIT:
        raise ValueError("kind desconocido: %r" % (kind,))
    if basis is None:
        basis = "ext"
    if kind not in POSITIONAL_KINDS:
        basis = "ext"          # tamanos, colores y flags no dependen del origen
    if tol is None:
        tol = DEFAULT_TOL
    SPEC[key] = {
        "key": key,
        "value": value,
        "unit": _KIND_UNIT[kind],
        "kind": kind,
        "tol": tol,
        "basis": basis,
        "note": note,
        "src": src,
        "as_given": as_given,
        "advisory": advisory,
    }


def _builder(prefix, default_basis, src="brief"):
    def add(key, value, kind, **kw):
        kw.setdefault("basis", default_basis)
        kw.setdefault("src", src)
        _entry("%s.%s" % (prefix, key), value, kind, **kw)
    return add


def _shift_for(kind):
    return SHIFT[0] if kind == "pos_x" else SHIFT[1]


def target_of(key, origin="true"):
    """Valor objetivo de una clave. origin='true' = borde real (cliente),
    origin='brief' = numero literal del brief."""
    e = SPEC[key]
    if origin == "brief":
        return e["value"]
    if e["basis"] == "brief":
        return round(e["value"] + _shift_for(e["kind"]), 3)
    return e["value"]


def is_advisory(key):
    return SPEC[key]["advisory"]


# ------------------------------------------------------------------- PANEL ----
# El panel esta medido desde su borde real, asi que su posicion ya es basis "true".
panel = _builder("panel", "true")
panel("w", 1173.12, "ext", note="ancho del panel; medido (1558.4-112.7)/S = 1173.05")
panel("h", 640.89, "ext", note="alto del panel; medido (865.6-75.9)/S = 640.70")
panel("corner_radius", 15.0, "ext")
panel("rail_w", 228.3, "ext", note="railon x 0..228.3; medido 228.28 hasta el centro del hairline")
panel("rail_divider_x", 228.3, "pos_x",
      note="hairline vertical en el borde del rail (x imagen 394.0, deriva +-1.5 px con y)")

# ------------------------------------------------------------------ HEADER ----
# Bloque CONTENIDO: posiciones en la base del brief (origen interior).
hdr = _builder("header", "brief")
hdr("nav_well.x0", 234.80, "pos_x", note="pozo redondeado de las flechas")
hdr("nav_well.x1", 313.43, "pos_x")
hdr("nav_well.y0", 11.16, "pos_y")
hdr("nav_well.y1", 47.51, "pos_y")
hdr("nav_well.w", 78.63, "ext")
hdr("nav_well.h", 36.35, "ext")
hdr("nav_well.radius", 13.0, "ext", note="brief ~13; medido 12.90")
hdr("title.x0", 331.01, "pos_x", note="tinta de 'Modules'")
hdr("title.x1", 406.85, "pos_x")
hdr("title.y0", 21.14, "pos_y")
hdr("title.y1", 36.12, "pos_y")
hdr("title.cap", 14.39, "ext", note="cap height de la 'M'")
hdr("title.fill", (255, 255, 255), "color", note="blanco puro")
hdr("search.x0", 779.64, "pos_x", note="placa del buscador")
hdr("search.x1", 1032.03, "pos_x")
hdr("search.y0", 11.22, "pos_y")
hdr("search.y1", 46.81, "pos_y")
hdr("search.w", 252.39, "ext")
hdr("search.h", 35.59, "ext")
hdr("search.radius", 13.8, "ext", note="medido 13.79")
hdr("window_well.x0", 1045.2, "pos_x", note="pozo de los botones de ventana")
hdr("window_well.x1", 1163.1, "pos_x", note="brief 1163.1; medido 1160.9 (el borde der se pierde en el glow)")
hdr("window_well.y0", 11.0, "pos_y")
hdr("window_well.y1", 47.5, "pos_y")
hdr("window_well.w", 117.1, "ext")
hdr("window_well.h", 36.5, "ext")
hdr("window_well.radius", 13.0, "ext", note="brief ~13; medido 12.98")
hdr("rule_y", 55.92, "pos_y", note="regla bajo la cabecera; fila de pico en y imagen 147")
hdr("rule_thickness", 1.0, "ext")
hdr("rule.x0", 249.1, "pos_x", note="x imagen 423")
hdr("rule.x1", 1136.8, "pos_x", note="x imagen 1517")

# ------------------------------------------------------------------ CHIPS ----
band = _builder("chips", "brief")
band("band_y0", 64.59, "pos_y", note="banda de chips, y imagen 157.60")
band("band_y1", 99.45, "pos_y", note="y imagen 200.56")
band("band_h", 34.86, "ext")
band("pill_radius", 17.43, "ext", advisory="derived", note="= alto/2 (las chips son pildoras)")
band("icon_w", 11.4, "ext")
band("icon_h", 11.4, "ext", note="icono de chip ~11.4 x 11.4")
band("icon_to_text", 16.05, "ext", note="separacion icono -> texto")
band("text_cap_min", 10.1, "ext", note="cap del texto de chip, extremo bajo del brief (10.1..10.7)")
band("text_cap_max", 10.7, "ext", note="cap del texto de chip, extremo alto del brief")
band("pill", True, "flag", note="chips = pildora (radio = alto/2)")

_CHIPS = [
    ("All", 242.96, 312.84, (76, 38, 165), True),
    ("Legit", 316.80, 396.41, None, False),
    ("Movement", 402.81, 515.68, None, False),
    ("Render", 522.08, 613.86, None, False),
    ("Misc", 620.26, 697.43, None, False),
    ("Combat", 703.83, 798.05, (58, 44, 110), True),
    ("Latency", 805.26, 896.22, None, False),
    ("Player", 902.62, 983.85, None, False),
    ("World", 991.06, 1073.11, None, False),
]
for _name, _x0, _x1, _fill, _active in _CHIPS:
    c = _builder("chips." + _name, "brief")
    note = "chip activo" if _active else ""
    c("x0", _x0, "pos_x", note=note)
    c("x1", _x1, "pos_x")
    c("w", round(_x1 - _x0, 2), "ext", advisory="derived", note="= x1 - x0")
    if _fill:
        c("fill", _fill, "color", note="relleno del chip activo")

sl = _builder("chips.Sliders", "brief")
sl("x0", 1090.05, "pos_x", note="boton de sliders")
sl("x1", 1141.26, "pos_x")
sl("w", 51.21, "ext")
sl("h", 34.86, "ext")
sl("radius", 11.0, "ext", note="radio ~11: NO es pildora")
sl("pill", False, "flag")

# ------------------------------------------------------------------ CARDS ----
cards = _builder("cards", "brief")
cards("x0", 250.4, "pos_x", note="la columna de tarjetas")
cards("x1", 1143.0, "pos_x",
      note="brief 1143.0; medido 1138.7 -> contradice card.right_pad=14.0 (ver self-checks)")
cards("w", 893.0, "ext")
cards("h", 61.0, "ext", note="alto de tarjeta; medido 61.56 en la fila 2")
cards("step", 68.8, "ext", note="paso entre filas")
cards("gap", 7.8, "ext", advisory="derived", note="= step - h")
cards("radius", 9.2, "ext", note="medido 9.17..9.66")
cards("first_y0", 117.2, "pos_y", note="primera fila; borde de arriba en y imagen 222.39")

card = _builder("card", "brief")
card("name.x", 264.0, "pos_x", note="tinta del nombre del modulo; medido 263.92")
card("name.cap", 13.4, "ext")
card("name.fill", (255, 255, 255), "color", note="blanco puro")
card("name_to_badge", 17.3, "ext", note="separacion nombre -> badge; medido 17.26..17.38")
card("badge.h", 20.4, "ext")
card("badge.w_combat", 61.1, "ext", note="ancho para el badge 'Combat'")
card("badge.x0_row1", 344.9, "pos_x", note="inicio del badge en la fila 1; medido 345.02")
card("badge.radius", 5.5, "ext", note="radio ~5.5")
card("badge.text_cap", 9.89, "ext")
card("desc.x", 264.1, "pos_x", note="descripcion; medido 264.11..264.75")
card("desc.cap", 10.1, "ext")
card("desc.fill", (143, 152, 190), "color")
card("gear.cx", 1052.4, "pos_x", note="centro del engranaje; medido 1052.33..1052.39")
card("gear.w", 15.3, "ext", note="brief ~15.3; medido 15.11..15.21")
card("gear.h", 16.8, "ext", note="brief ~16.8; medido 16.66..16.99")
card("gear.plate_present", False, "flag", note="sin boton detras del engranaje")
card("toggle.track_x0", 1082.4, "pos_x", note="track del toggle; medido 1082.31..1082.38")
card("toggle.track_x1", 1124.8, "pos_x", note="medido 1124.54..1124.97")
card("toggle.track_w", 42.4, "ext")
card("toggle.track_h", 23.8, "ext", note="medido 23.68..23.87")
card("toggle.track_radius", 11.9, "ext", advisory="derived", note="= alto/2 (pildora)")
card("toggle.track_pill", True, "flag")
card("toggle.knob_d", 19.9, "ext", note="diametro del pomo; medido 19.88..20.28")
card("toggle.knob_inset", 2.4, "ext")
card("toggle.knob_fill", "blanco roto", "note",
     note="medido rgb(242..248, 244..248, 253..254): no se compara")
card("toggle.fill_on", ((95, 45, 190), (105, 45, 207)), "color_range",
     note="relleno encendido: el brief da rangos por canal y azul/rojo dependen del fondo translucido")
card("gear_to_toggle", 22.5, "ext", note="separacion engranaje -> toggle; medido 21.63..21.69 (+-0.9)")
card("right_pad", 14.0, "ext", note="borde derecho de tarjeta -> toggle; medido 13.75")

sc = _builder("scroll", "brief")
sc("x0", 1151.4, "pos_x", note="scrollbar; medido 1151.36")
sc("x1", 1157.0, "pos_x", note="medido 1157.04")
sc("w", 5.68, "ext")
sc("radius", 2.84, "ext", advisory="derived", note="= ancho/2 (pildora)")
sc("pill", True, "flag")
sc("thumb_y0", 117.65, "pos_y", note="pulgar; y imagen 223")
sc("thumb_y1", 454.4, "pos_y", note="y imagen 638")
sc("thumb_h", 336.75, "ext", advisory="derived", note="= y1 - y0")

# ---------------------------------------------------------------- SIDEBAR ----
# Bloque medido desde el borde real: las posiciones ya son basis "true".
s = _builder("sidebar", "true")
s("rail_w", 228.3, "ext", advisory="derived", note="alias de panel.rail_w util para el dump del rail")
s("brand.logo.x", 27.2, "pos_x", note="caja del logo; medido (27.18, 22.55)")
s("brand.logo.y", 22.6, "pos_y")
s("brand.logo.w", 49.9, "ext", note="medido 49.9")
s("brand.logo.h", 49.3, "ext", note="medido 49.3")
s("brand.wordmark.x0", 98.8, "pos_x", note="tinta 'Augustus'; medido 98.78")
s("brand.wordmark.x1", 171.3, "pos_x", note="medido 171.35")
s("brand.wordmark.y0", 34.4, "pos_y")
s("brand.wordmark.y1", 50.2, "pos_y", note="brief 50.2; medido 56.57 con descendente de la 'g'")
s("brand.wordmark.fill", (255, 255, 255), "color", note="blanco")
s("brand.version.x0", 99.5, "pos_x", note="tinta 'BETA RELEASE 2.8.0'")
s("brand.version.x1", 172.6, "pos_x")
s("brand.version.y0", 55.9, "pos_y")
s("brand.version.y1", 63.9, "pos_y")
s("group1.yc", 113.86, "pos_y", note="centro de 'MODULES & CONFIG'; y imagen 216.16")
s("group2.yc", 336.99, "pos_y", note="centro de 'APPEARANCE'; y imagen 491.15")
s("group.x", 17.5, "pos_x", note="tinta de las cabeceras; medido 17.20..17.82")
s("group1.cap", 8.56, "ext")
s("group2.cap", 8.84, "ext")
s("group.chevron", False, "flag", note="SIN chevron")
s("group1.top", 103.86, "pos_y", advisory="derived",
  note="= group1.yc - RAIL_GROUP_HEADER_H(20)/2; sirve para comparar SIDEBAR_GROUP1_TOP")
s("sep.thickness", 1.0, "ext")
s("sep1.y", 314.6, "pos_y", note="separador 1; fila medida y imagen 463.5")
s("sep1.x0", 17.1, "pos_x")
s("sep1.x1", 210.7, "pos_x")
s("sep2.y", 573.8, "pos_y", note="separador 2; fila medida y imagen 783.0")
s("sep2.x0", 17.1, "pos_x")
s("sep2.x1", 214.5, "pos_x")
s("row_step", 42.0, "ext", advisory="derived",
  note="media de los 5 huecos entre centros de fila (43.3, 42.2, 41.9, 41.6, 41.0)")
s("group_gap", 95.0, "ext", advisory="derived", note="= row5.yc - row4.yc (salto entre grupos)")
s("row.icon_cx", 41.3, "pos_x", note="centro del icono 20x20; medido x imagen 163.5")
s("row.icon_w", 20.0, "ext")
s("row.icon_h", 20.0, "ext")
s("row.label_x", 77.4, "pos_x", note="tinta de la etiqueta; medido 77.29")
s("row.label_cap", 10.34, "ext")
s("row.count_cx", 189.5, "pos_x", as_given=283.0, advisory="conflict", src="medido", tol=1.5,
  note="centro de la chapa del contador: 189.4 por centroide de la tinta (x imagen 325..367) y 190.5 "
       "por bordes al 50%; tolerancia 1.5 por el bajo contraste de la chapa. El brief dice 283, "
       "que cae dentro del CONTENIDO (x imagen 461): no puede ser la columna del rail")
s("plate.x", 11.4, "pos_x", note="placa activa")
s("plate.y", 128.8, "pos_y")
s("plate.w", 204.3, "ext", note="placa (11.4..215.7) dentro de un rail de 228.3")
s("plate.h", 44.6, "ext")
s("plate.radius", 8.9, "ext")
for _i, _yc in enumerate((151.6, 194.9, 237.1, 279.0, 374.0, 415.6, 456.6), start=1):
    s("row%d.yc" % _i, _yc, "pos_y", src="medido",
      note="centro de la fila %d (tinta sin descendente medida en y imagen %s)"
           % (_i, ("262.8", "316.1", "369.9", "421.2", "536.7", "587.9", "638.5")[_i - 1]))
s("footer.avatar.x", 17.8, "pos_x")
s("footer.avatar.y", 589.4, "pos_y")
s("footer.avatar.w", 34.6, "ext")
s("footer.avatar.h", 35.3, "ext")
s("footer.name.x", 67.2, "pos_x", note="medido 67.15")
s("footer.name.cap", 10.5, "ext")
s("footer.name.fill", (255, 255, 255), "color", note="blanco")
s("footer.status.x", 66.3, "pos_x", note="medido 66.32")
s("footer.status.cap", 7.7, "ext")
s("footer.button.x", 166.1, "pos_x", note="boton redondeado")
s("footer.button.y", 590.3, "pos_y")
s("footer.button.w", 57.0, "ext")
s("footer.button.h", 32.5, "ext")
s("footer.button.radius", 12.2, "ext")
s("footer.sliders_icon.w", 42.2, "ext", note="icono sliders dentro del boton")
s("footer.sliders_icon.h", 15.7, "ext")
s("footer.h", 67.09, "ext", advisory="derived", note="= panel.h - sep2.y; el brief no lo fija")

# ------------------------------------------- constantes del cliente (antes) ----
# nombre en MainClickGuiWindow.java -> (valor anterior, clave del spec, unidad)
LEGACY_CLIENT = [
    ("SIDEBAR_WIDTH", 228, "panel.rail_w", "px"),
    ("HEADER_HEIGHT", 54, "header.rule_y", "px"),
    ("CATEGORY_BAR_Y", 64, "chips.band_y0", "px"),
    ("CATEGORY_BAR_HEIGHT", 30, "chips.band_h", "px"),
    ("GRID_TOP_Y", 104, "cards.first_y0", "px"),
    ("RAIL_ROW_X", 12, "sidebar.plate.x", "px"),
    ("SIDEBAR_ITEM_H", 38, "sidebar.plate.h", "px"),
    ("SIDEBAR_ITEM_STEP", 42, "sidebar.row_step", "px"),
    ("SIDEBAR_GROUP1_TOP", 102, "sidebar.group1.top", "px"),
    ("FOOTER_HEIGHT", 64, "sidebar.footer.h", "px"),
    ("RAIL_ICON_CENTER_X", 38.9, "sidebar.row.icon_cx", "px"),
    ("RAIL_ICON_SIZE", 24.0, "sidebar.row.icon_w", "px"),
    ("RAIL_LABEL_X", 77.4, "sidebar.row.label_x", "px"),
    ("RAIL_COUNT_CENTER_X", 283.0, "sidebar.row.count_cx", "px"),
]


def legacy_rows(tol=DEFAULT_TOL, origin="true"):
    """[(nombre_java, valor_anterior, clave, objetivo, delta, veredicto, nota)]"""
    rows = []
    for name, before, key, unit in LEGACY_CLIENT:
        tgt = target_of(key, origin)
        delta = tgt - before
        if unit == "px":
            if abs(delta) > tol:
                verdict = "CAMBIAR" if abs(delta) > 1.5 * tol else "ajustar"
            elif abs(delta) > 0.5 * tol:
                verdict = "ok~"
            else:
                verdict = "ok"
        else:
            verdict = "ok" if delta == 0 else "CAMBIAR"
        note = SPEC[key]["note"]
        if SPEC[key]["advisory"]:
            note = "[%s] %s" % (SPEC[key]["advisory"], note)
        rows.append((name, before, key, tgt, delta, verdict, note))
    return rows


def legacy_mismatches(tol=DEFAULT_TOL, origin="true"):
    return [r for r in legacy_rows(tol, origin) if r[5] not in ("ok", "ok~")]


# ------------------------------------------------------------ self-checks ----
def self_checks(tol=DEFAULT_TOL):
    """Coherencia interna del spec (no del cliente). Devuelve [(nombre, ok, detalle)]."""
    out = []

    def chk(name, a, b, t=tol, detail=""):
        """igualdad dentro de tolerancia"""
        d = a - b
        out.append((name, abs(d) <= t, "%s vs %s -> delta %.3f%s" % (_f(a), _f(b), d, detail)))

    def chk_le(name, a, limit, detail=""):
        """desigualdad: a debe ser <= limit"""
        out.append((name, a <= limit, "%s <= %s -> %s%s" % (_f(a), _f(limit),
                                                            "ok" if a <= limit else "FALLA", detail)))

    def chk_lt(name, a, limit, detail=""):
        """desigualdad estricta (con 0.01 px de margen para redondeos del brief)"""
        ok = a <= limit + 0.01
        out.append((name, ok, "%s < %s -> %s%s" % (_f(a), _f(limit), "ok" if ok else "FALLA", detail)))

    chk("panel.rail_w == panel.rail_divider_x", SPEC["panel.rail_w"]["value"],
        SPEC["panel.rail_divider_x"]["value"])
    chk("chips.band_h == band_y1 - band_y0", SPEC["chips.band_h"]["value"],
        SPEC["chips.band_y1"]["value"] - SPEC["chips.band_y0"]["value"])
    for name in [c[0] for c in _CHIPS] + ["Sliders"]:
        a = SPEC["chips.%s.x0" % name]["value"]
        b = SPEC["chips.%s.x1" % name]["value"]
        w = SPEC["chips.%s.w" % name]["value"]
        chk("chips.%s.w == x1 - x0" % name, w, b - a)
    chk("cards.w == x1 - x0", SPEC["cards.w"]["value"],
        SPEC["cards.x1"]["value"] - SPEC["cards.x0"]["value"])
    chk("cards.gap == step - h", SPEC["cards.gap"]["value"],
        SPEC["cards.step"]["value"] - SPEC["cards.h"]["value"])
    chk("card.toggle.track_w == x1 - x0", SPEC["card.toggle.track_w"]["value"],
        SPEC["card.toggle.track_x1"]["value"] - SPEC["card.toggle.track_x0"]["value"])
    chk("card.gear_to_toggle == track_x0 - (gear.cx + gear.w/2)", SPEC["card.gear_to_toggle"]["value"],
        SPEC["card.toggle.track_x0"]["value"] - (SPEC["card.gear.cx"]["value"] + SPEC["card.gear.w"]["value"] / 2))
    chk("card.right_pad == cards.x1 - toggle.track_x1", SPEC["card.right_pad"]["value"],
        SPEC["cards.x1"]["value"] - SPEC["card.toggle.track_x1"]["value"],
        detail="  <-- contradiccion del brief: cards.x1 (1143.0) es 4.4 px mas ancho que la tarjeta medida (1138.7)")
    chk("scroll.w == x1 - x0", SPEC["scroll.w"]["value"],
        SPEC["scroll.x1"]["value"] - SPEC["scroll.x0"]["value"])
    chk("scroll.thumb_h == y1 - y0", SPEC["scroll.thumb_h"]["value"],
        SPEC["scroll.thumb_y1"]["value"] - SPEC["scroll.thumb_y0"]["value"])
    ycs = [SPEC["sidebar.row%d.yc" % i]["value"] for i in range(1, 8)]
    gaps = [b - a for a, b in zip(ycs, ycs[1:]) if b - a < 60]
    chk("sidebar.row_step == media de huecos", SPEC["sidebar.row_step"]["value"],
        sum(gaps) / len(gaps), t=0.15)
    chk("sidebar.group_gap == row5.yc - row4.yc", SPEC["sidebar.group_gap"]["value"],
        ycs[4] - ycs[3])
    chk("sidebar.footer.h == panel.h - sep2.y", SPEC["sidebar.footer.h"]["value"],
        SPEC["panel.h"]["value"] - SPEC["sidebar.sep2.y"]["value"], t=0.01)
    chk_le("sidebar.plate cabe en el rail (x + w <= rail_w)",
           SPEC["sidebar.plate.x"]["value"] + SPEC["sidebar.plate.w"]["value"],
           SPEC["panel.rail_w"]["value"])
    chk_le("sidebar.row.count_cx dentro del rail (<= rail_w - 20)",
           SPEC["sidebar.row.count_cx"]["value"],
           SPEC["panel.rail_w"]["value"] - 20,
           detail="  <-- el brief da 283, fuera de un rail de 228.3")
    o = SPEC["panel.w"]["value"] - SPEC["panel.rail_w"]["value"]
    chk_lt("header.rule cabe en el contenido (x1 - rail_w <= ancho contenido)",
           SPEC["header.rule.x1"]["value"] - SPEC["panel.rail_w"]["value"], o,
           detail="  (ancho de contenido = %.2f)" % o)
    chk_lt("chips.Sliders.x1 antes de la columna de tarjetas",
           SPEC["chips.Sliders.x1"]["value"], SPEC["cards.x1"]["value"],
           detail="  (%.2f px de aire hasta cards.x1)" % (SPEC["cards.x1"]["value"] - SPEC["chips.Sliders.x1"]["value"]))
    chk_le("header.rule_y por encima de la banda de chips",
           SPEC["header.rule_y"]["value"], SPEC["chips.band_y0"]["value"])
    chk_le("chips.band_y1 por encima de la primera tarjeta",
           SPEC["chips.band_y1"]["value"], SPEC["cards.first_y0"]["value"])
    chk_le("sidebar.sep1.y por encima de sep2.y",
           SPEC["sidebar.sep1.y"]["value"], SPEC["sidebar.sep2.y"]["value"])
    return out


def _f(v):
    return ("%g" % v) if isinstance(v, (int, float)) else str(v)


def format_value(value, unit):
    if unit == "px":
        return "%.3f" % value
    if unit == "rgb":
        if isinstance(value, tuple) and value and isinstance(value[0], tuple):
            return "rgb(%d..%d,%d,%d..%d)" % (value[0][0], value[1][0], value[0][1], value[0][2], value[1][2])
        return "rgb(%d,%d,%d)" % tuple(value)
    if unit == "bool":
        return "true" if value else "false"
    return str(value)


def as_json(origin="true"):
    return {
        "reference": {"image": REFERENCE_IMAGE, "size": list(REFERENCE_SIZE), "scale_img_per_content": SCALE},
        "origin": {"true_border_img": list(ORIGIN_TRUE), "brief_content_img": list(ORIGIN_BRIEF),
                   "shift_content_px": [round(SHIFT[0], 4), round(SHIFT[1], 4)], "used": origin},
        "measured_anchors": MEASURED_ANCHORS,
        "tolerances": {"content_px": DEFAULT_TOL, "color_per_channel": COLOR_TOL},
        "keys": {k: {**e, "target": target_of(k, origin)} for k, e in SPEC.items()},
        "legacy_client": [
            {"constant": n, "before": b, "key": k, "target": t, "delta": round(d, 3), "verdict": v}
            for n, b, k, t, d, v, _ in legacy_rows(DEFAULT_TOL, origin)
        ],
    }


def dump_lines(origin="true"):
    """Las lineas 'clave=valor' que un cliente correcto escribiria en dist/layout_dump.txt."""
    lines = ["# layout objetivo generado por target_spec.py --emit-dump", "# origen: %s" % origin]
    for k, e in SPEC.items():
        v = target_of(k, origin)
        if e["kind"] == "note":
            continue
        if e["kind"] == "color":
            lines.append("%s=%d,%d,%d" % (k, v[0], v[1], v[2]))
        elif e["kind"] == "color_range":
            lines.append("%s=%d,%d,%d" % (k, (v[0][0] + v[1][0]) // 2, v[0][1], (v[0][2] + v[1][2]) // 2))
        elif e["kind"] == "flag":
            lines.append("%s=%s" % (k, "true" if v else "false"))
        else:
            lines.append("%s=%.3f" % (k, v))
    return lines


# --------------------------------------------------------------------- CLI ----
def _print_origin():
    print("ORIGEN")
    print("  borde real del panel (imagen)   : (%.2f, %.2f)  <- origen del cliente" % ORIGIN_TRUE)
    print("  base del bloque CONTENIDO       : (%.1f, %.1f)  <- origen interior (primer pixel/linea)" % ORIGIN_BRIEF)
    print("  desplazamiento de la base brief : (+%.3f, +%.3f) px de contenido" % SHIFT)
    pos_brief = [k for k, e in SPEC.items() if e["basis"] == "brief"]
    pos_true = [k for k, e in SPEC.items() if e["basis"] == "true"]
    print("  claves posicionales que se desplazan: %d (bloque CONTENIDO)" % len(pos_brief))
    print("  claves posicionales ya en el borde real: %d (bloque SIDEBAR)" % len(pos_true))
    print("  => con --origin true esos %d objetivos valen value + desplazamiento; con --origin brief"
          % len(pos_brief))
    print("     valen el numero literal del brief. Los tamanos/gaps/radios no cambian nunca.")


def _print_self_checks():
    checks = self_checks()
    bad = [c for c in checks if not c[1]]
    print("SELF-CHECKS DEL SPEC: %d/%d ok" % (len(checks) - len(bad), len(checks)))
    for name, ok, detail in checks:
        if not ok:
            print("  WARN  %-46s %s" % (name, detail))
    if bad:
        print("  (%d avisos: son contradicciones internas del brief, no del cliente;"
              " no afectan al codigo de salida salvo --strict)" % len(bad))
    return bad


def _print_legacy(tol=DEFAULT_TOL, origin="true"):
    print("CONSTANTES DEL CLIENTE (MainClickGuiWindow.java) vs OBJETIVO (origen=%s)" % origin)
    print("  %-22s %9s %9s %9s  %s" % ("constante", "antes", "objetivo", "delta", "veredicto"))
    for name, before, key, tgt, delta, verdict, note in legacy_rows(tol, origin):
        print("  %-22s %9.3f %9.3f %+9.3f  %-8s %s" % (name, before, tgt, delta, verdict,
                                                      "" if verdict in ("ok", "ok~") else note[:70]))
    mism = legacy_mismatches(tol, origin)
    print("  -> %d/%d constantes necesitan cambio (tolerancia %.2f px)"
          % (len(mism), len(LEGACY_CLIENT), tol))
    return mism


def _print_keys(origin="true"):
    print("CLAVES DEL SPEC (%d; objetivo con origen=%s)" % (len(SPEC), origin))
    print("  %-30s %-10s %10s %10s  %s" % ("clave", "unidad", "brief", "objetivo", "base"))
    for k, e in SPEC.items():
        v = target_of(k, origin)
        print("  %-30s %-10s %10s %10s  %s" % (k, e["unit"], format_value(e["value"], e["unit"]),
                                               format_value(v, e["unit"]), e["basis"]))


def _print_shifted(tol=DEFAULT_TOL):
    pos = [k for k, e in SPEC.items() if e["basis"] == "brief"]
    print("CLAVES DESPLAZADAS POR EL ORIGEN (%d): objetivo = valor del brief + (%.3f, %.3f)"
          % (len(pos), SHIFT[0], SHIFT[1]))
    groups = {}
    for k in pos:
        groups.setdefault(k.rsplit(".", 1)[0], []).append(k)
    for g in sorted(groups):
        print("  %-28s %2d %s: %s" % (g, len(groups[g]), "clave" if len(groups[g]) == 1 else "claves",
                                      ", ".join(x.rsplit(".", 1)[1] for x in groups[g])))
    print("  Las %d claves de SIDEBAR y todos los tamanos ya estan en el borde real: no se tocan."
          % sum(1 for e in SPEC.values() if e["basis"] == "true"))


def main(argv=None):
    ap = argparse.ArgumentParser(description="Especificacion objetivo del layout del ClickGUI.")
    ap.add_argument("--origin", choices=("true", "brief"), default="true",
                    help="true = borde real del panel (defecto); brief = numero literal del brief")
    ap.add_argument("--tol", type=float, default=DEFAULT_TOL)
    ap.add_argument("--json", metavar="PATH", help="exporta el spec a JSON")
    ap.add_argument("--emit-dump", metavar="PATH", help="escribe un dist/layout_dump.txt ideal")
    ap.add_argument("--legacy", action="store_true", help="solo la tabla de constantes del cliente")
    ap.add_argument("--keys", action="store_true", help="solo la lista de claves del spec")
    ap.add_argument("--shifted", action="store_true", help="solo las claves que mueve el origen")
    ap.add_argument("--strict", action="store_true", help="devuelve 1 si un self-check falla")
    a = ap.parse_args(argv)

    if a.json:
        with open(a.json, "w", encoding="utf-8") as fh:
            json.dump(as_json(a.origin), fh, indent=2, ensure_ascii=False)
        print("escrito %s (%d claves)" % (a.json, len(SPEC)))
        return 0
    if a.emit_dump:
        lines = dump_lines(a.origin)
        with open(a.emit_dump, "w", encoding="utf-8") as fh:
            fh.write("\n".join(lines) + "\n")
        print("escrito %s (%d lineas, origen=%s)" % (a.emit_dump, len(lines) - 2, a.origin))
        return 0

    if a.legacy:
        _print_legacy(a.tol, a.origin)
        return 0
    if a.keys:
        _print_keys(a.origin)
        return 0
    if a.shifted:
        _print_shifted(a.tol)
        return 0

    _print_origin()
    print()
    bad = _print_self_checks()
    print()
    _print_legacy(a.tol, a.origin)
    print()
    print("Referencia: %s %dx%d   S=%.6f img/con" % (REFERENCE_IMAGE, REFERENCE_SIZE[0],
                                                     REFERENCE_SIZE[1], SCALE))
    print("%d claves: %d posicionales (%d en base brief), %d tamanos, %d colores, %d flags, %d notas"
          % (len(SPEC),
             sum(1 for e in SPEC.values() if e["kind"] in POSITIONAL_KINDS),
             sum(1 for e in SPEC.values() if e["basis"] == "brief"),
             sum(1 for e in SPEC.values() if e["kind"] == "ext"),
             sum(1 for e in SPEC.values() if e["kind"] in ("color", "color_range")),
             sum(1 for e in SPEC.values() if e["kind"] == "flag"),
             sum(1 for e in SPEC.values() if e["kind"] == "note")))
    return 1 if (a.strict and bad) else 0


if __name__ == "__main__":
    sys.exit(main())
