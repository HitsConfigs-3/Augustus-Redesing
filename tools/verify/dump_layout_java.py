"""dump_layout_java.py -- genera el bloque Java que vuelca la geometria real del cliente.

QUE hace
--------
Toma la lista de claves de `target_spec.py` y escribe el codigo Java que el agente
principal puede pegar dentro de MainClickGuiWindow: un metodo `dumpLayout()` que
imprime una linea `clave=valor` por clave en `dist/layout_dump.txt`, con 3 decimales
y punto decimal (Locale.ROOT, para que un locale es-CO no meta comas).

Cada linea lleva como comentario el valor objetivo, y usa como expresion la constante
del cliente cuando el nombre se conoce (tabla LEGACY_CLIENT de target_spec.py: p.ej.
`panel.rail_w` -> `SIDEBAR_WIDTH`). El resto queda como `0.0 /* TODO */` para que el
agente sustituya la expresion; el bloque compila tal cual, asi que se puede pegar y
ejecutar antes de rellenarlo.

POR QUE
-------
El comparador solo puede hablar de lo que el cliente declara. Sin este volcado no hay
forma de saber si el layout dibujado coincide con la referencia, y la alternativa
(leer constantes a mano del .java) se desincroniza al primer refactor.

COMO SE EJECUTA
---------------
  python dump_layout_java.py                              # bloque Java a stdout (origen borde real)
  python dump_layout_java.py --out dist/LayoutDump.java    # a un archivo
  python dump_layout_java.py --origin brief                # objetivos con los numeros del brief
  python dump_layout_java.py --expr-map expr.json          # {"clave": "expr. Java"} propio
  python dump_layout_java.py --mode constants              # constantes objetivo como Java
  python dump_layout_java.py --only chips cards            # solo esos prefijos
  python dump_layout_java.py --list                        # claves y expresion resuelta
Ejemplo real de expr-map (expr.json):
  {"cards.x0": "CARD_X", "card.toggle.track_x0": "toggleX",
   "chips.All.fill": "fill.r, fill.g, fill.b", "card.toggle.track_pill": "true"}
Las claves de color esperan los TRES argumentos (r, g, b) separados por comas.
"""

from __future__ import annotations

import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import target_spec as spec  # noqa: E402

LEGACY_EXPR = {key: name for name, _before, key, _unit in spec.LEGACY_CLIENT}

HEADER = """// ===== BEGIN layout dump -- generado por OpenAugustus/tools/verify/dump_layout_java.py =====
// Pegar dentro de MainClickGuiWindow. Llamar a dumpLayout() UNA vez por frame despues de
// calcular la geometria (y antes de dibujar) o desde el manejador de teclas que interese.
// Escribe dist/layout_dump.txt, que compare_layout.py contrasta contra target_spec.py.
// Los comentarios de cada linea son el valor objetivo en px de contenido (origen = borde real
// del panel): sustituir cada expresion TODO / constante por el calculo real del cliente.
private static final java.util.Locale DUMP_LOCALE = java.util.Locale.ROOT;

private static String dnum(String key, double value) {
   return key + "=" + String.format(DUMP_LOCALE, "%.3f", value) + "\\n";
}

private static String dcolor(String key, int r, int g, int b) {
   return key + "=" + r + "," + g + "," + b + "\\n";
}

private static String dflag(String key, boolean value) {
   return key + "=" + (value ? "true" : "false") + "\\n";
}

private static void dumpLayout() {
   StringBuilder out = new StringBuilder(4096);
"""

FOOTER = """   java.io.File dir = new java.io.File("dist");
   if (!dir.exists() && !dir.mkdirs()) {
      System.out.println("[layout] no se pudo crear " + dir.getAbsolutePath());
      return;
   }
   java.io.File target = new java.io.File(dir, "layout_dump.txt");
   try (java.io.PrintWriter writer = new java.io.PrintWriter(
         new java.io.OutputStreamWriter(new java.io.FileOutputStream(target),
               java.nio.charset.StandardCharsets.UTF_8))) {
      writer.print(out);
   } catch (java.io.IOException e) {
      System.out.println("[layout] no se pudo escribir " + target.getAbsolutePath() + ": " + e);
   }
}
// ===== END layout dump =====
"""


def java_const_name(key):
    return "T_" + key.replace(".", "_").replace("-", "_").upper()


def expr_for(key, expr_map):
    """(expresion o lista de argumentos, es_placeholder). expr-map manda; despues la
    constante del cliente si se conoce; si no, un valor neutro (0) marcado TODO."""
    if key in expr_map:
        return expr_map[key], False
    if key in LEGACY_EXPR:
        return LEGACY_EXPR[key], False
    kind = spec.SPEC[key]["kind"]
    if kind == "flag":
        return "false", True
    if kind in ("color", "color_range"):
        return "0, 0, 0", True
    return "0.0", True


def emit_dump(origin="true", expr_map=None, only=(), list_only=False):
    expr_map = expr_map or {}
    keys = [k for k, e in spec.SPEC.items() if e["kind"] != "note"
            and (not only or any(k.startswith(p) for p in only))]
    lines = []
    if list_only:
        for k in keys:
            expr, todo = expr_for(k, expr_map)
            lines.append("%-32s %-24s %s" % (k, expr, "TODO" if todo else "constante del cliente"))
        return "\n".join(lines)

    body = []
    for k in keys:
        e = spec.SPEC[k]
        expr, todo = expr_for(k, expr_map)
        tgt = spec.target_of(k, origin)
        comment = spec.format_value(tgt, e["unit"])
        if e["basis"] == "brief" and origin == "true":
            comment += "  (brief %s)" % spec.format_value(e["value"], e["unit"])
        if todo:
            comment = "objetivo " + comment + "  <- sustituir por la expresion real"
        else:
            comment = "objetivo " + comment
        if e["advisory"]:
            comment = "[%s] %s" % (e["advisory"], comment)
        if e["kind"] == "flag":
            body.append('   out.append(dflag("%s", %s)); // %s' % (k, expr, comment))
        elif e["kind"] in ("color", "color_range"):
            body.append('   out.append(dcolor("%s", %s)); // %s' % (k, expr, comment))
        else:
            body.append('   out.append(dnum("%s", %s)); // %s' % (k, expr, comment))
    return HEADER + "\n".join(body) + "\n" + FOOTER


def emit_constants(origin="true", only=()):
    lines = ["// ===== valores objetivo (px de contenido, origen %s) -- generado por dump_layout_java.py =====" % origin,
             "// Pegar en el cliente para que dibujo y verificacion lean los mismos numeros.",
             "// Los tamanos no dependen del origen; las posiciones del bloque CONTENIDO si (ver target_spec.py).",
             ""]
    for k, e in spec.SPEC.items():
        if only and not any(k.startswith(p) for p in only):
            continue
        if e["kind"] == "note":
            lines.append("// %-30s %s" % (k, e["value"]))
            continue
        tgt = spec.target_of(k, origin)
        if e["kind"] == "flag":
            lines.append("private static final boolean %s = %s;" % (java_const_name(k), "true" if tgt else "false"))
        elif e["kind"] == "color":
            lines.append("private static final int %s = 0xFF%02X%02X%02X; // %s"
                         % (java_const_name(k), tgt[0], tgt[1], tgt[2], spec.format_value(tgt, e["unit"])))
        elif e["kind"] == "color_range":
            (lo, hi) = tgt
            lines.append("private static final int[] %s_LO = { %d, %d, %d }; %s_HI = { %d, %d, %d };"
                         % (java_const_name(k), lo[0], lo[1], lo[2], java_const_name(k), hi[0], hi[1], hi[2]))
        else:
            lines.append("private static final float %s = %.3fF; // %s%s"
                         % (java_const_name(k), tgt, e["unit"],
                            ("  [%s]" % e["advisory"]) if e["advisory"] else ""))
    return "\n".join(lines) + "\n"


def main(argv=None):
    ap = argparse.ArgumentParser(description="Genera el bloque Java que vuelca la geometria del cliente.")
    ap.add_argument("--mode", choices=("dump", "constants"), default="dump")
    ap.add_argument("--origin", choices=("true", "brief"), default="true")
    ap.add_argument("--out", metavar="PATH", help="escribe el resultado (defecto stdout)")
    ap.add_argument("--expr-map", metavar="JSON", help='{"clave": "expresion Java"}')
    ap.add_argument("--only", nargs="*", default=[], metavar="PREFIJO",
                    help="solo claves con esos prefijos (ej: chips cards sidebar)")
    ap.add_argument("--list", action="store_true", help="solo la tabla clave -> expresion")
    a = ap.parse_args(argv)

    expr_map = {}
    if a.expr_map:
        with open(a.expr_map, "r", encoding="utf-8") as fh:
            expr_map = json.load(fh)

    text = (emit_dump(a.origin, expr_map, a.only, a.list) if a.mode == "dump"
            else emit_constants(a.origin, a.only))
    if a.out:
        with open(a.out, "w", encoding="utf-8") as fh:
            fh.write(text)
        print("escrito %s (%d lineas)" % (a.out, text.count("\n")))
    else:
        sys.stdout.write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
