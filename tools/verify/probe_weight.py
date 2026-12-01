import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
print("image size", img.size)
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
lum = lambda p: (p[0]*299+p[1]*587+p[2]*114)//1000
SUB = 4
def sample(cx, cy):
    r=g=b=0; n=0
    for dx in range(SUB):
        for dy in range(SUB):
            px = int(round(PL + (cx + (dx+0.5)/SUB - 0.5)*S))
            py = int(round(PT + (cy + (dy+0.5)/SUB - 0.5)*S))
            p = img.getpixel((px,py)); r+=p[0]; g+=p[1]; b+=p[2]; n+=1
    return (r//n, g//n, b//n)
def runs_at(cy, x0, x1, thr):
    xs=[x0+0.25*i for i in range(int((x1-x0)/0.25)+1)]
    ink=[x for x in xs if lum(sample(x,cy))>thr]
    out=[]; 
    if ink:
        cur=[ink[0]]
        for x in ink[1:]:
            if x-cur[-1] <= 0.30: cur.append(x)
            else: out.append((cur[0],cur[-1])); cur=[x]
        out.append((cur[0],cur[-1]))
    return out, len(ink)
def probe(name, x0, x1, y0, y1, thr):
    rows={}
    for i in range(int((y1-y0)/0.5)+1):
        cy=y0+0.5*i
        r,n = runs_at(cy,x0,x1,thr)
        if n: rows[cy]=r
    if not rows: print(name, "NO INK"); return
    top=min(rows); bot=max(rows)
    print(f"--- {name}: ink y {top:.2f}..{bot:.2f} (h={bot-top+0.5:.2f}) ---")
    mid = [y for y in rows if top + (bot-top)*0.35 <= y <= top + (bot-top)*0.7]
    for cy in mid:
        print(f"   y={cy:.2f}: " + " ".join(f"w={b-a+0.25:.2f}" for a,b in rows[cy]))
probe("group header MODULES (x 20..190, y 100..122)", 20, 190, 100, 122, 90)
probe("row label Modules (x 70..170, y 140..162)", 70, 170, 140, 162, 90)
probe("player name Player78 (x 60..180, y 592..616)", 60, 180, 592, 616, 90)
probe("count 248 (x 175..205, y 140..162)", 175, 205, 140, 162, 90)
