import io

p = r"src\main\java\net\augustus\clickgui\MainClickGuiWindow.java"
s = io.open(p, encoding="utf-8").read()

subs = [
    ('MaskedTexture.of("/assets/augustus/branding/augustus-mark.png")',
     'MaskedTexture.of("/assets/augustus/branding/augustus-mark-reference.png")'),
    ("private static final float BRAND_MARK_HEIGHT = 40.0F;",
     "private static final float BRAND_MARK_HEIGHT = 52.64F;"),
    ("private static final float BRAND_MARK_GAP = 14.0F;",
     "private static final float BRAND_MARK_GAP = 19.1F;"),
    ("private static final float RAIL_BRAND_X = 27.0F;",
     "private static final float RAIL_BRAND_X = 25.45F;"),
    ("float brandY = 24.0F;", "float brandY = 25.56F;"),
    ("float subY = brandY + 20.0F;", "float subY = brandY + 19.45F;"),
    ("this.brandWordmarkFont = FontManager.interSemiBold.deriveSize(17.0F);",
     "this.brandWordmarkFont = FontManager.interSemiBold.deriveSize(15.2F);"),
    ("this.brandVersionFont = FontManager.interMedium.deriveSize(11.0F);",
     "this.brandVersionFont = FontManager.interMedium.deriveSize(9.86F);"),
]
for a, b in subs:
    n = s.count(a)
    print(("ok   " if n == 1 else "WARN%d " % n) + a[:64])
    s = s.replace(a, b)

io.open(p, "w", encoding="utf-8", newline="\n").write(s)
print("written")