import math, numpy as np, sys
F=3
solid=set()
skip=('carpet','candle','lantern','chain','light[','end_rod','resin_brick_wall','mud_brick_wall')
for l in open(sys.argv[2] if len(sys.argv)>2 else 'blocks.txt'):
    x,y,z,b=l.split()
    if any(s in b for s in skip): continue
    solid.add((int(x),int(y),int(z)))
spots=[tuple(map(float,l.split()[1:4])) for l in open(sys.argv[3] if len(sys.argv)>3 else 'spots.txt') if l[0]=='B']
from collections import defaultdict
def los(a,b):
    d=math.dist(a,b); n=int(d/0.1)
    for i in range(1,n):
        t=i/n; p=(a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,a[2]+(b[2]-a[2])*t)
        if (math.floor(p[0]),math.floor(p[1]),math.floor(p[2])) in solid: return False
    return True
# Spielerpositionen: begehbarer Boden im Langhaus, Vierung, Querhaus, Chor (Raster 3)
pts=[]
for x in range(-40,41,3):
    for z in range(-50,31,3):
        if (x,F,z) in solid or (x,F+1,z) in solid: continue
        if (x,F-1,z) not in solid: continue
        ax=abs(x)
        if not ((ax<=20 and -56<=z<=30) or (ax<=43 and -25<=z<=-3)): continue
        pts.append((x+0.5,F+1.6,z+0.5))
R=float(sys.argv[1]) if len(sys.argv)>1 else 22
tot=0; vis=0; inr=0; covered=set()
for p in pts:
    seen=False
    for s in spots:
        e=(s[0],s[1]+1.5,s[2])
        if math.dist(e,p)>R: continue
        if los(e,p): seen=True; break
    if seen: covered.add(p)
print(f"Bodenpunkte {len(pts)}, von mind. einem Balkon-Engel sichtbar und in {R} Bloecken: {len(covered)} ({100*len(covered)/len(pts):.0f} %)")
# je Bereich
def area(p):
    x,z=abs(p[0]),p[2]
    if z>-2: return 'Langhaus'
    if z<-26: return 'Chor'
    if x>12: return 'Querhaus'
    return 'Vierung'
from collections import Counter
a=Counter(area(p) for p in pts); c=Counter(area(p) for p in covered)
for k in a: print(f"  {k}: {c[k]}/{a[k]}")
