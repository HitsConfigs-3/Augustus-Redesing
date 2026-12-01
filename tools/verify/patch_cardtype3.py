import io

p = r"src\main\java\net\augustus\clickgui\MainClickGuiWindow.java"
lines = io.open(p, encoding="utf-8").read().split("\n")

# 1-based: 2971 -> insert nameFace, rewrite the title/pill/desc block
assert "String safeTitle = ModernSettingsPanel.trimToWidth(FontManager.interSemiBold" in lines[2970], lines[2970]
assert "FontManager.interSemiBold.drawString(safeTitle" in lines[2971], lines[2971]
assert "FontManager.interSemiBold.getStringWidth(safeTitle)" in lines[2976], lines[2976]
assert "FontManager.interSemiBold.getFontHeight()" in lines[2977], lines[2977]
assert lines[2986].strip().startswith("String safeSub"), lines[2986]

lines[2970] = "          CustomFontUtil nameFace = this.cardTitleFont();"
lines.insert(2971, "          String safeTitle = ModernSettingsPanel.trimToWidth(nameFace, module.getGuiTitle(), maxTitleW);")
lines[2972] = "          nameFace.drawString(safeTitle, (double)textLeft, (double)titleY, nameColor);"
lines[2977] = "          float pillX = textLeft + nameFace.getStringWidth(safeTitle) + 17.3F;"
lines[2978] = "          float pillY = titleY + (nameFace.getFontHeight() - pillH) * 0.5F;"
lines[2987] = "          String safeSub = ModernSettingsPanel.trimToWidth(descFace, sub, textMaxW);"

io.open(p, "w", encoding="utf-8", newline="\n").write("\n".join(lines))
print("done")
for i in range(2966, 2992):
    print(i + 1, lines[i])