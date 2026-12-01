import os
from PIL import Image
W = os.path.abspath(os.path.join(os.getcwd(), "..", "..", ".."))
img = Image.open(os.path.join(W, "Redesing Visual", "NuevaInterfazAugustus.png")).convert("RGB")
PL, PT, SEAM, RAILW = 116, 78, 397, 228.0
S = (SEAM - PL) / RAILW
print("S =", S)
lum = lambda p: (p[0]*299+p[1]*587+p[2]*114)//1000
def cxrange(a,b,step=0.25):
    out=[]; x=a
    while x<=b: out.append(x); x+=step
    return out
# wordmark: content x 94..190, y 26..40 ; find ink using bilinear-free nearest
SUB = 4
def sample(cx, cy):
    # average a SUBxSUB block in reference space
    r=g=b=0; n=0
    for dx in range(SUB):
        for dy in range(SUB):
            px = int(round(PL + (cx + (dx+0.5)/SUB - 0.5)*S))
            py = int(round(PT + (cy + (dy+0.5)/SUB - 0.5)*S))
            p = img.getpixel((px,py)); r+=p[0]; g+=p[1]; b+=p[2]; n+=1
    return (r//n, g//n, b//n)
THR = 90
print("--- wordmark per-row ink (x 92..192) ---")
rows={}
for cy in [26+0.5*i for i in range(0,32)]:
    xs=[cx for cx in cxrange(92,192) if lum(sample(cx,cy))>THR]
    rows[cy]=xs
    if xs: print(f"  y={cy:6.2f} x {min(xs):6.2f}..{max(xs):6.2f} n={len(xs)}")
top=min(y for y,x in rows.items() if x); bot=max(y for y,x in rows.items() if x)
print(f"  ink rows: {top:.2f}..{bot:.2f}  height={bot-top+0.5:.2f}")
print("--- horizontal runs through stems (mid-cap row) ---")
for cy in [top+ (bot-top)*f for f in (0.35,0.5,0.65)]:
    xs=[cx for cx in cxrange(92,192) if lum(sample(cx,cy))>THR]
    runs=[]; 
    if xs:
        cur=[xs[0]]
        for x in xs[1:]:
            if x-cur[-1] <= 0.30: cur.append(x)
            else: runs.append((cur[0],cur[-1])); cur=[x]
        runs.append((cur[0],cur[-1]))
    print(f"  y={cy:.2f}: " + " ".join(f"{a:.2f}-{b:.2f}(w={b-a+0.25:.2f})" for a,b in runs))
print("--- version line: per-row ink (x 92..200, y 42..56) ---")
for cy in [42+0.5*i for i in range(0,28)]:
    xs=[cx for cx in cxrange(92,200) if lum(sample(cx,cy))>THR]
    if xs: print(f"  y={cy:6.2f} x {min(xs):6.2f}..{max(xs):6.2f} n={len(xs)}")
