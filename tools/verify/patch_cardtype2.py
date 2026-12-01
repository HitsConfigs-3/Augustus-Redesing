import io

p = r"src\main\java\net\augustus\clickgui\MainClickGuiWindow.java"
s = io.open(p, encoding="utf-8").read()

subs = [
    ("          String safeTitle = ModernSettingsPanel.trimToWidth(FontManager.interSemiBold, module.getGuiTitle(), maxTitleW);",
     "          CustomFontUtil nameFace = this.cardTitleFont();\n"
     "          String safeTitle = ModernSettingsPanel.trimToWidth(nameFace, module.getGuiTitle(), maxTitleW);"),
    ("          FontManager.interSemiBold.drawString(safeTitle, (double)textLeft, (double)titleY, nameColor);",
     "          nameFace.drawString(safeTitle, (double)textLeft, (double)titleY, nameColor);"),
    ("          float pillX = textLeft + FontManager.interSemiBold.getStringWidth(safeTitle) + 17.3F;",
     "          float pillX = textLeft + nameFace.getStringWidth(safeTitle) + 17.3F;"),
    ("          float pillY = titleY + (FontManager.interSemiBold.getFontHeight() - pillH) * 0.5F;",
     "          float pillY = titleY + (nameFace.getFontHeight() - pillH) * 0.5F;"),
]
for a, b in subs:
    n = s.count(a)
    print(("ok " if n == 1 else "WARN%d " % n) + a.strip()[:70])
    s = s.replace(a, b)

io.open(p, "w", encoding="utf-8", newline="\n").write(s)
print("written")