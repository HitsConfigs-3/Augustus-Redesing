import io

p = r"src\main\java\net\augustus\clickgui\MainClickGuiWindow.java"
s = io.open(p, encoding="utf-8").read()

subs = [
    ('int allW = (int)FontManager.interMedium.getStringWidth("All") + 46;',
     'int allW = (int)ModernTabs.chipLabelFont().getStringWidth("All") + 44;'),
    ('int pillW = (int)FontManager.interMedium.getStringWidth(name) + 46;',
     'int pillW = (int)ModernTabs.chipLabelFont().getStringWidth(name) + 44;'),
]
for a, b in subs:
    n = s.count(a)
    print(("ok " if n == 1 else "WARN%d " % n) + a[:70])
    s = s.replace(a, b)

io.open(p, "w", encoding="utf-8", newline="\n").write(s)
print("written")