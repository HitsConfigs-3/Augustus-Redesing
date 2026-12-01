"""One-off patch: icon/label split by clustering ink columns (gap <= 3.5 px groups)."""

import io

P = "measure_target_content.py"
s = io.open(P, encoding="utf-8").read()
old = """            if len(clusters) >= 2:
                big = max(range(1, len(clusters)),
                          key=lambda k: clusters[k][0] - clusters[k - 1][1])
                icon_r = clusters[big - 1][1]
                label_l = clusters[big][0]"""
new = """            groups = []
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
                label_l = groups[1][0]"""
assert old in s
s = s.replace(old, new, 1)
old2 = '''                label = ink_box(img, label_l, int(right) - 5, int(row_top) + 5,
                                int(row_bot) - 5, frac=0.55)'''
new2 = '''                label = ink_box(img, label_l, groups[-1][1] + 1, int(row_top) + 5,
                                int(row_bot) - 5, frac=0.55)'''
assert old2 in s
s = s.replace(old2, new2, 1)
old3 = '''                    lcol, _ = img.ink_colour(label_l, int(right) - 5, int(row_top) + 5,
                                             int(row_bot) - 5, label["thr"])'''
new3 = '''                    lcol, _ = img.ink_colour(label_l, groups[-1][1] + 1, int(row_top) + 5,
                                             int(row_bot) - 5, label["thr"])'''
assert old3 in s
s = s.replace(old3, new3, 1)

# ---- zoom sheet at the end of main() ----
old4 = """    if want("bg"):
        sec_bg(img)
    return 0"""
new4 = """    if want("bg"):
        sec_bg(img)
    if want("zoom"):
        make_zoom(img)
    return 0


def make_zoom(img):
    \"\"\"Annotated 1:1 crop of the content column, for re-measuring by eye.\"\"\"
    crop = img.im.crop((396, 78, 1560, 880))
    sheet = Image.new("RGB", (crop.width + 40, crop.height + 60), (12, 13, 20))
    sheet.paste(crop, (20, 40))
    d = ImageDraw.Draw(sheet)
    d.text((20, 12), "TARGET content column - ref crop x 396..1560, y 78..880 (1:1)", fill=(230, 232, 245))
    sheet.save(ZOOM_OUT)
    print(f"\\nwrote {ZOOM_OUT} ({sheet.width}x{sheet.height})")"""
assert old4 in s
s = s.replace(old4, new4, 1)
io.open(P, "w", encoding="utf-8").write(s)
print("patched")