"""compare_layout.py -- compara la geometria que dibuja el cliente contra la referencia.

QUE hace
--------
Lee `target_spec.py` (fuente unica de verdad, en px de CONTENIDO) y, si existe,
`dist/layout_dump.txt` (una linea `clave=valor` por clave, 3 decimales y punto).
Imprime una tabla clave / actual / objetivo / delta / veredicto y sale con codigo 1
si alguna clave comparable se sale de la tolerancia (0.6 px de contenido por
defecto). Si el volcado todavia no existe lo dice, compara la parte del spec que si
esta disponible (origen + self-checks internos) y sale con 0: no hay nada que
reprochar a un cliente que aun no ha volcado nada.

POR QUE
-------
Una tabla de desviaciones es la unica forma de que un cambio de layout falle de
forma ruidosa y con nombre propio en vez de "se ve distinto".

FORMATO DEL VOLCADO (lo que debe escribir el cliente)
-----------------------------------------------------
  # comentario
  panel.w=1173.120
  chips.All.fill=76,38,165
  card.toggle.track_pill=true
Numeros con 3 decimales y punto decimal; colores `r,g,b` (tambien acepta
`rgb(r,g,b)` y `#rrggbb`); flags `true|false` (tambien 1|0).

COMO SE EJECUTA
---------------
  python compare_layout.py                          # usa dist/layout_dump.txt si existe
  python compare_layout.py --dump otro.txt --tol 0.35
  python compare_layout.py --origin brief           # compara contra el numero literal del brief
  python compare_layout.py --strict                 # +keys derivadas/en conflicto y self-checks cuentan
  python compare_layout.py --json informe.json
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import target_spec as spec  # noqa: E402  (necesita el sys.path de arriba)

HERE = os.path.dirname(os.path.abspath(__file__))
WORKSPACE = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
DEFAULT_DUMP = os.path.join(WORKSPACE, "dist", "layout_dump.txt")

RGB_RE = re.compile(r"^#?([0-9a-fA-F]{6})$")


def parse_value(raw):
    """Devuelve (kind, valor) a partir del texto del volcado. kind: 'num'|'rgb'|'bool'|'text'."""
    t = raw.strip()
    if not t:
        return ("text", "")
    low = t.lower()
    if low in ("true", "false", "yes", "no"):
        return ("bool", low in ("true", "yes"))
    if t in ("0", "1"):
        return ("bool", t == "1")
    m = re.match(r"^rgb\(\s*(\d+)\s*[, ]\s*(\d+)\s*[, ]\s*(\d+)\s*\)$", low)
    if m:
        return ("rgb", tuple(int(g) for g in m.groups()))
    m = RGB_RE.match(t)
    if m:
        h = m.group(1)
        return ("rgb", tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)))
    parts = t.split(",")
    if len(parts) == 3:
        try:
            return ("rgb", tuple(int(float(p)) for p in parts))
        except ValueError:
            pass
    try:
        return ("num", float(t))
    except ValueError:
        return ("text", t)


def read_dump(path):
    """[(clave, kind, valor, linea)] a partir de un `clave=valor` por linea."""
    entries = []
    with open(path, "r", encoding="utf-8", errors="replace") as fh:
        for lineno, line in enumerate(fh, 1):
            s = line.strip()
            if not s or s.startswith("#"):
                continue
            if "#" in s:
                s = s.split("#", 1)[0].strip()
            if "=" not in s:
                continue
            k, v = s.split("=", 1)
            entries.append((k.strip(), *parse_value(v), lineno))
    return entries


def compare(dump, origin="true", tol=spec.DEFAULT_TOL, color_tol=spec.COLOR_TOL, strict=False):
    """[(clave, actual_str, objetivo_str, delta_str, veredicto, detalle, cuenta_para_fallar)]"""
    rows = []
    seen = set()
    for k, dk, dv, lineno in dump:
        seen.add(k)
        if k not in spec.SPEC:
            rows.append((k, fmt_actual(dk, dv), "?", "-", "sin ref",
                         "clave del volcado que no existe en target_spec.py (linea %d)" % lineno, False))
            continue
        e = spec.SPEC[k]
        target = spec.target_of(k, origin)
        if e["kind"] == "note":
            rows.append((k, fmt_actual(dk, dv), "nota", "-", "n/c", e["note"], False))
            continue
        ok, delta = check(e, dk, dv, target, tol, color_tol)
        verdict = "ok" if ok else "FUERA"
        if ok and isinstance(delta, float) and abs(delta) > 0.5 * tol:
            verdict = "ok~"
        detail = e["note"]
        if e["advisory"]:
            detail = "[%s] %s" % (e["advisory"], detail)
            if not strict and not ok:
                verdict = "revisar*"
        rows.append((k, fmt_actual(dk, dv), spec.format_value(target, e["unit"]),
                     fmt_delta(delta, e["unit"]), verdict, detail, (not ok) and (not e["advisory"] or strict)))
    for k, e in spec.SPEC.items():
        if k in seen or e["kind"] == "note":
            continue
        target = spec.target_of(k, origin)
        rows.append((k, "-", spec.format_value(target, e["unit"]), "-", "sin dato",
                     "la clave no aparece en el volcado", False))
    return rows


def check(e, dk, dv, target, tol, color_tol):
    """(ok, delta) para una clave del spec contra el valor volcado."""
    kind = e["kind"]
    if kind in ("pos_x", "pos_y", "ext"):
        if dk != "num":
            return (False, None)
        return (abs(dv - target) <= tol, dv - target)
    if kind in ("color", "color_range"):
        if dk != "rgb":
            return (False, None)
        if kind == "color":
            diffs = [abs(int(dv[i]) - target[i]) for i in range(3)]
            return (max(diffs) <= color_tol, float(max(diffs)))
        lows, highs = target
        over = [max(lows[i] - dv[i], dv[i] - highs[i], 0) for i in range(3)]
        return (max(over) <= color_tol, float(max(over)))
    if kind == "flag":
        if dk != "bool":
            return (False, None)
        return (dv == bool(target), 0.0 if dv == bool(target) else 1.0)
    return (True, 0.0)


def fmt_actual(dk, dv):
    if dk == "num":
        return "%.3f" % dv
    if dk == "rgb":
        return "rgb(%d,%d,%d)" % dv
    if dk == "bool":
        return "true" if dv else "false"
    return str(dv)


def fmt_delta(delta, unit):
    if delta is None:
        return "?"
    if unit == "rgb":
        return "max %d" % int(round(delta))
    if unit == "bool":
        return "distinto" if delta else "0"
    return "%+.3f" % delta


def print_header(dump_path, n_dump, origin, tol, color_tol):
    print("=" * 108)
    print("COMPARADOR DE LAYOUT  -  geometria del cliente vs referencia del ClickGUI")
    print("=" * 108)
    print("  spec      : %s  (%d claves)" % (os.path.relpath(os.path.join(HERE, "target_spec.py"), WORKSPACE),
                                            len(spec.SPEC)))
    print("  volcado   : %s  (%s)" % (os.path.relpath(dump_path, WORKSPACE),
                                      ("%d claves" % n_dump) if n_dump is not None else "NO EXISTE"))
    print("  origen    : %s (%s)" % (
        origin,
        "borde real del panel en la imagen (%.2f, %.2f)" % spec.ORIGIN_TRUE if origin == "true"
        else "numero literal del brief, origen interior (%.1f, %.1f)" % spec.ORIGIN_BRIEF))
    if origin == "true":
        print("              %d claves posicionales del bloque CONTENIDO llevan +%.3f/+%.3f px"
              % (sum(1 for e in spec.SPEC.values() if e["basis"] == "brief"), spec.SHIFT[0], spec.SHIFT[1]))
    print("  tolerancia: %.2f px de contenido   color: %d por canal" % (tol, color_tol))
    print()


def print_table(rows, tol, origin):
    print("  %-32s %-17s %-17s %-10s %s" % ("clave", "actual", "objetivo", "delta", "veredicto"))
    print("  " + "-" * 104)
    for k, actual, target, delta, verdict, _detail, _counts in rows:
        print("  %-32s %-17s %-17s %-10s %s" % (k, actual, target, delta, verdict))
    print()


def print_details(rows, origin):
    bad = [(k, a, t, d, v, det) for k, a, t, d, v, det, _c in rows if v.startswith("FUERA") or v == "sin ref"]
    adv = [(k, a, t, d, v, det) for k, a, t, d, v, det, c in rows if v.endswith("*")]
    if adv:
        print("AVISOS (no deciden el resultado sin --strict):")
        for k, a, t, d, v, det in adv:
            print("  %-32s actual %-14s objetivo %-14s delta %-9s %s" % (k, a, t, d, v.rstrip("* ")))
            if det:
                print("      %s" % det)
        print()
    if bad:
        print("DESVIACIONES (%d):" % len(bad))
        for k, a, t, d, v, det in bad:
            print("  %-32s actual %-14s objetivo %-14s delta %-9s %s" % (k, a, t, d, v))
            e = spec.SPEC.get(k)
            if e:
                extra = ""
                if e["basis"] == "brief" and origin == "true":
                    extra = " (el brief lo da como %s, base interior)" % spec.format_value(e["value"], e["unit"])
                if e["as_given"] is not None:
                    extra += " (el brief dice %s)" % e["as_given"]
                print("      %s%s" % (det, extra))
        print()
    return len(bad)


def print_no_dump(origin):
    print("NO HAY VOLCADO DEL CLIENTE: no existe dist/layout_dump.txt.")
    print("  El cliente todavia no ha escrito su geometria.  Nada que comparar, y por eso")
    print("  este script NO falla (codigo de salida 0).  Cuando el cliente llame a dumpLayout()")
    print("  (ver dump_layout_java.py) y escriba dist/layout_dump.txt, vuelve a ejecutarlo.")
    print()
    print("  Lo que si se puede comprobar sin volcado: coherencia interna del spec y el origen.")
    print()
    bad = spec._print_self_checks()
    print()
    spec._print_legacy(spec.DEFAULT_TOL, origin)
    return len(bad)


def main(argv=None):
    ap = argparse.ArgumentParser(description="Compara la geometria del cliente contra la referencia.")
    ap.add_argument("--dump", default=DEFAULT_DUMP, help="ruta del volcado (defecto dist/layout_dump.txt)")
    ap.add_argument("--tol", type=float, default=spec.DEFAULT_TOL, help="tolerancia en px de contenido")
    ap.add_argument("--color-tol", type=float, default=spec.COLOR_TOL, help="tolerancia por canal RGB")
    ap.add_argument("--origin", choices=("true", "brief"), default="true",
                    help="true = borde real del panel (defecto); brief = numero literal del brief")
    ap.add_argument("--strict", action="store_true",
                    help="las claves derivadas/en conflicto y los self-checks cuentan como fallo")
    ap.add_argument("--json", metavar="PATH", help="escribe el informe completo en JSON")
    ap.add_argument("--quiet", action="store_true", help="no imprime la tabla (solo resumen)")
    a = ap.parse_args(argv)

    dump_path = a.dump
    if not os.path.isabs(dump_path):
        cand = os.path.abspath(dump_path)
        if not os.path.exists(cand):
            alt = os.path.join(WORKSPACE, dump_path)
            if os.path.exists(alt):
                cand = alt
        dump_path = cand

    if os.path.isfile(dump_path):
        dump = read_dump(dump_path)
        rows = compare(dump, a.origin, a.tol, a.color_tol, a.strict)
        print_header(dump_path, len(dump), a.origin, a.tol, a.color_tol)
        if not a.quiet:
            print_table(rows, a.tol, a.origin)
        n_bad = print_details(rows, a.origin)
        n_ok = sum(1 for r in rows if r[4].startswith("ok"))
        n_warn = sum(1 for r in rows if r[4].endswith("*"))
        n_missing = sum(1 for r in rows if r[4] == "sin dato")
        n_extra = sum(1 for r in rows if r[4] == "sin ref")
        checks_bad = [c for c in spec.self_checks() if not c[1]]
        print("RESUMEN  %d ok / %d desviadas / %d sin dato / %d sin ref / %d avisos"
              % (n_ok, n_bad, n_missing, n_extra, n_warn))
        print("         self-checks del spec: %d/%d%s"
              % (len(spec.self_checks()) - len(checks_bad), len(spec.self_checks()),
                 "" if not checks_bad else " (ver target_spec.py)"))
        fail = n_bad > 0 or (a.strict and (n_missing or n_extra or n_warn or checks_bad))
        print("         -> %s%s" % ("FALLA" if fail else "OK",
                                    " (exit 1)" if fail else " (exit 0)"))
        if a.json:
            with open(a.json, "w", encoding="utf-8") as fh:
                json.dump({"dump": dump_path, "origin": a.origin, "tol": a.tol,
                           "rows": [{"key": r[0], "actual": r[1], "target": r[2], "delta": r[3],
                                     "verdict": r[4], "note": r[5]} for r in rows],
                           "summary": {"ok": n_ok, "bad": n_bad, "missing": n_missing,
                                       "extra": n_extra, "warn": n_warn, "fail": fail}}, fh,
                          indent=2, ensure_ascii=False)
            print("         informe: %s" % a.json)
        return 1 if fail else 0

    print_header(dump_path, None, a.origin, a.tol, a.color_tol)
    n_bad = print_no_dump(a.origin)
    fail = bool(a.strict and n_bad)
    print("RESUMEN  sin volcado: 0 claves comparadas; %d avisos internos del spec" % n_bad)
    print("         -> %s" % ("FALLA (exit 1, --strict): el spec se contradice" if fail
                              else "OK (exit 0): falta el volcado del cliente, no es un fallo"))
    return 1 if fail else 0


if __name__ == "__main__":
    sys.exit(main())
