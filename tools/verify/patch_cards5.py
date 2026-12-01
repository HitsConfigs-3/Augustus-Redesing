"""One-off patch: card bottoms from the sharp step down at the end of each card."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
old = """        fill = sorted(v[ti + 2:ti + 30])
        fill = fill[len(fill) // 2]
        bi = None
        for j in range(ti + 40, min(len(v) - 2, ti + 130)):
            if v[j] < fill - 5.0 and v[j + 1] < fill - 5.0:
                bi = j
                break"""
new = """        bi = None
        for j in range(ti + 40, min(len(v) - 2, ti + 130)):
            if v[j] - v[j - 1] < -3.5:
                bi = j
                break"""
assert old in s
s = s.replace(old, new, 1)

old2 = """    cards = []
    for i, (ya, yb) in enumerate(bands):"""
new2 = """    cards = []
    for i, (ya, yb) in enumerate(bands):
        if yb is None:
            yb = ya + 70"""
assert old2 in s
s = s.replace(old2, new2, 1)
io.open(P, "w", encoding="utf-8").write(s)
print("patched")