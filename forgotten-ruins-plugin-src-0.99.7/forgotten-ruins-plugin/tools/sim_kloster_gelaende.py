# Nachbau der 0.24-Logik (SiteSearch Bodenhoehe + TerrainShaper.column) fuer einen Schnitt quer durchs Kloster.
import math, random
import matplotlib; matplotlib.use('Agg')
import matplotlib.pyplot as plt
import numpy as np
SLOPE=1.6; MINM,MAXM=6,24; WMIN,WMAX=5,10; THICK=2.0; SEA=62
W=110  # Klosterbreite
def floor_of(heights_dry, pct=0.75, raise_=1, coast=True):
    s=sorted(heights_dry); idx=pct*(len(s)-1); lo,hi=math.floor(idx),math.ceil(idx)
    v=s[lo]+(s[hi]-s[lo])*(idx-lo); f=round(v)+raise_
    return max(f,SEA+2) if coast else f
def noise(x): return 0.35*math.sin(x/9.0*2.1)+0.25*math.sin(x/9.0*3.7+1)
def shape(nat, x0, x1, floor, bottom_rel=-4, walls=True):
    out=[]; kind=[]
    for x,h in enumerate(nat):
        d=max(x0-x,x-x1,0)
        if d==0:
            under = floor+bottom_rel  # unterste Vorlagezelle (lokal y27 bei Boden y31 -> floor-4)
            if h>floor: out.append(floor); kind.append('cut')
            elif h<under-1: out.append(floor); kind.append('under')
            else: out.append(floor); kind.append('in')
            continue
        diff=h-floor; drop=-diff
        wall=0
        if walls and drop+noise(x)*1.5>=WMIN: wall=min(drop,WMAX)
        if wall>0 and d<=THICK: out.append(floor); kind.append('wall'); continue
        base=floor-wall; dd=d-THICK if wall>0 else d; bdiff=h-base
        m=round(max(MINM,min(MAXM,abs(bdiff)*SLOPE+2)))
        if dd>m: out.append(h); kind.append('nat'); continue
        u=max(0,min(1,(dd-0.5+noise(x)*1.5)/m)); s=u*u*(3-2*u)
        t=round(base+bdiff*s); out.append(t); kind.append('fill' if t>h else ('cut' if t<h else 'nat'))
    return out,kind
def plot(ax,title,nat,coast):
    pad=40; n=W+2*pad; x0,x1=pad,pad+W-1
    dry=[h for i,h in enumerate(nat[x0:x1+1]) if h>SEA or not coast]
    f=floor_of(dry,coast=coast); med=floor_of(dry,0.5,0,coast)
    new,kind=shape(nat,x0,x1,f)
    xs=np.arange(n)
    ax.fill_between(xs,30,nat,color='#b9a27a',lw=0,label='Gelände vorher')
    if coast: ax.fill_between(xs,nat,SEA,where=np.array(nat)<SEA,color='#7fb3e0',lw=0,label='Wasser')
    for i,(h,t,k) in enumerate(zip(nat,new,kind)):
        if k=='fill': ax.bar(i,t-h,bottom=h,width=1,color='#8bbf6a' if t>SEA+1 or not coast else '#e8d58c',lw=0)
        if k=='cut': ax.bar(i,h-t,bottom=t,width=1,color='#ffffff',hatch='///',edgecolor='#c9a',lw=0)
        if k=='wall': ax.bar(i,f-h,bottom=h,width=1,color='#8a8f98',lw=0)
        if k=='under': ax.bar(i,(f-4)-h,bottom=h,width=1,color='#6f6a63',lw=0)
    ax.bar(np.arange(x0,x1+1),4,bottom=f-4,width=1,color='#5d8a3a',lw=0)
    ax.plot(xs,new,color='#222',lw=1.2,label='Gelände nachher')
    ax.axhline(f,xmin=x0/n,xmax=(x1+1)/n,color='#c03',lw=2)
    ax.text(x0+2,f+1.5,f'Klosterboden {f} (Mitte des Landes wäre {med})',fontsize=8,color='#c03')
    ax.set_title(title,fontsize=10,loc='left'); ax.set_ylim(min(nat)-6,f+14); ax.set_xlim(0,n)
    ax.set_xlabel('Blöcke'); ax.set_ylabel('Höhe')
    return f,kind
rng=random.Random(4)
pad=40; n=W+2*pad
hill=[round(78-0.11*i+1.2*math.sin(i/7)+rng.random()*0.6) for i in range(n)]
coastt=[]
for i in range(n):
    if i<pad+70: h=72-0.05*i+math.sin(i/8)
    elif i<pad+95: h=72-0.05*i-(i-pad-70)*0.55
    else: h=56+math.sin(i/6)
    coastt.append(round(h))
fig,axs=plt.subplots(3,1,figsize=(11,11))
f1,k1=plot(axs[0],'A  Hang (12 Blöcke Gefälle): Kloster oben auf dem Sockel, Stützmauer talseitig, Unterbau',hill,False)
f2,k2=plot(axs[1],'B  Küste: Land rechts fällt ins Meer, Kaimauer + Strand/Unterwasser-Böschung',coastt,True)
flat=[round(70+0.8*math.sin(i/11)+rng.random()) for i in range(n)]
f3,k3=plot(axs[2],'C  fast eben: 1 Block Sockel, keine Mauer',flat,False)
import matplotlib.patches as mp
h=[mp.Patch(color=c,label=l) for c,l in [('#b9a27a','Gelände vorher'),('#8bbf6a','aufgefüllt (Gras)'),('#e8d58c','aufgefüllt (Sand)'),('#8a8f98','Stützmauer'),('#6f6a63','Unterbau'),('#5d8a3a','Bodenplatte Vorlage'),('#7fb3e0','Wasser')]]
fig.legend(handles=h,loc='lower center',ncol=7,fontsize=8)
plt.tight_layout(rect=[0,0.04,1,1]); plt.savefig('/root/work/sim/kloster_gelaende.png',dpi=110)
from collections import Counter
for name,k in [('Hang',k1),('Küste',k2),('eben',k3)]: print(name,Counter(k))
