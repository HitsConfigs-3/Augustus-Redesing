import io

p = r"src\main\java\net\augustus\clickgui\MainClickGuiWindow.java"
s = io.open(p, encoding="utf-8").read()

subs = [
    ("float titleY = (float)rowY + 11.2F + pressT * 0.3F;",
     "float titleY = (float)rowY + 14.0F + pressT * 0.3F;"),
    ('String safeTitle = ModernSettingsPanel.trimToWidth(FontManager.interSemiBold, module.getGuiTitle(), maxTitleW);\n'
     '          FontManager.interSemiBold.drawString(safeTitle, (double)textLeft, (double)titleY, nameColor);',
     'CustomFontUtil nameFace = this.cardTitleFont();\n'
     '          String safeTitle = ModernSettingsPanel.trimToWidth(nameFace, module.getGuiTitle(), maxTitleW);\n'
     '          nameFace.drawString(safeTitle, (double)textLeft, (double)titleY, nameColor);'),
    ("float pillX = textLeft + FontManager.interSemiBold.getStringWidth(safeTitle) + 17.3F;\n"
     "          float pillY = titleY + (FontManager.interSemiBold.getFontHeight() - pillH) * 0.5F;",
     "float pillX = textLeft + nameFace.getStringWidth(safeTitle) + 17.3F;\n"
     "          float pillY = titleY + (nameFace.getFontHeight() - pillH) * 0.5F;"),
    ('String safeSub = ModernSettingsPanel.trimToWidth(FontManager.interRegular, sub, textMaxW);',
     'CustomFontUtil descFace = this.cardDescFont();\n'
     '          String safeSub = ModernSettingsPanel.trimToWidth(descFace, sub, textMaxW);'),
    ("FontManager.interRegular.drawString(safeSub, (double)textLeft, (double)(titleY + FontManager.interSemiBold.getFontHeight() + 4.0F), fadedArgb(UiTheme.mutedTextColor()));",
     "descFace.drawString(safeSub, (double)textLeft, (double)(titleY + nameFace.getFontHeight() + 6.0F), fadedArgb(UiTheme.mutedTextColor()));"),
]
for a, b in subs:
    n = s.count(a)
    print(("ok " if n == 1 else "WARN%d " % n) + a[:70].replace("\n", " "))
    s = s.replace(a, b)

io.open(p, "w", encoding="utf-8", newline="\n").write(s)
print("written")