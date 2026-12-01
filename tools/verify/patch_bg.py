"""One-off patch: rewrite sec_bg to sample gap rows and gutters (cards cover the middle)."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
start = s.index("def sec_bg(img):")
end = s.index("def main() -> int:")

new = '''def sec_bg(img):
    print("\\n=================== 5. CONTENT BACKGROUND / BORDERS ===================")
    print("  NOTE: the glass is translucent, so the world behind it tints the fill; the values below")
    print("  are the rendered colours, not a flat design token. Vertical sampling is in the card GAP")
    print("  rows (the cards cover the middle of the column).")
    print("\\n  header background (ref x 749..762, no content there):")
    for y in (80, 90, 100, 110, 120, 130, 140, 150, 160, 170, 180, 190, 200):
        print(f"    y {y:4d} (cont {cy(y):6.2f}) rgb{img.colour(749, 762, y - 1, y + 2)}")
    bands = card_bands(img)
    print("\\n  body background in the card gaps (ref x 1330..1360):")
    for i, (top, bot) in enumerate(bands):
        print(f"    gap below card {i + 1} (y {bot}..{bot + 5}) rgb"
              f"{img.colour(1330, 1360, bot + 1, bot + 6)}")
    print("\\n  bottom strip below the last card (y 856..864): rgb"
          f"{img.colour(1330, 1360, 856, 864)}")
    print("\\n  left gutter inside the content (ref x 402..418), above/below the cards:")
    for y in (205, 215, 520, 700, 860):
        print(f"    y {y:4d} rgb{img.colour(402, 419, y - 2, y + 3)}")
    print("\\n  right gutter (ref x 1522..1533), between card edge and scrollbar:")
    for y in (230, 400, 600, 800):
        print(f"    y {y:4d} rgb{img.colour(1522, 1534, y - 2, y + 3)}")
    print("\\n  right border of the panel at ref y=500 (per pixel):")
    for x in range(1544, 1566):
        print(f"    x {x} (cont {cx(x):7.2f}) rgb{img.px[x, 500]}")
    print("\\n  panel inner top edge at ref x=700 (per pixel):")
    for y in range(76, 90):
        print(f"    y {y} (cont {cy(y):7.2f}) rgb{img.px[700, y]}")
    return


'''
s = s[:start] + new + s[end:]
io.open(P, "w", encoding="utf-8").write(s)
print("patched")