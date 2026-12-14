# Nachbau der Zielhoehe aus TerrainShaper.column (ohne Rauschen und mit Rauschen) an einem kuenstlichen Hang.
import numpy as np, matplotlib
matplotlib.use('Agg'); import matplotlib.pyplot as plt
rng=np.random.default_rng(3)
N=140; xs=np.arange(N); zs=np.arange(N)
X,Z=np.meshgrid(xs,zs)
# Hang: steigt nach Osten um 0.35 je Block, dazu Huegel
H=64+0.12*(X-70)+2.5*np.sin(X/11)+2*np.cos(Z/13)
H=np.round(H).astype(int)
rect=(52,48,84,90)   # Kirche 33 x 43
def noise(x,z):  # Ersatz fuer fbm: glatte Zufallsfelder
    return np.sin(x/9.0*1.3+z/9.0*0.7)*0.6+np.cos(z/9.0*1.7-x/9.0*0.4)*0.4
ins=H[rect[1]:rect[3]+1, rect[0]:rect[2]+1]
F=int(np.round(np.median(ins)))
print('Boden der Kirche',F,'Spanne in der Flaeche',ins.max()-ins.min())
def shape(minM,maxM,slope=1.6):
    T=H.copy()
    for z in zs:
        for x in xs:
            dx=max(rect[0]-x,0,x-rect[2]); dz=max(rect[1]-z,0,z-rect[3]); d=(dx*dx+dz*dz)**0.5
            if d==0: T[z,x]=F; continue
            diff=H[z,x]-F
            M=round(max(minM,min(maxM,abs(diff)*slope+2)))
            if d>M: continue
            u=max(0,min(1,(d-0.5+noise(x,z)*1.5)/M)); s=u*u*(3-2*u)
            T[z,x]=round(F+diff*s)
    return T
T=shape(5,20)
fig,ax=plt.subplots(1,3,figsize=(16,5))
for a,data,t in [(ax[0],H,'vorher'),(ax[1],T,'nachher (Plugin)')]:
    im=a.imshow(data,cmap='terrain',origin='lower'); a.set_title(t); plt.colorbar(im,ax=a,shrink=0.8)
    a.add_patch(plt.Rectangle((rect[0],rect[1]),rect[2]-rect[0],rect[3]-rect[1],fill=False,ec='red'))
z=70
ax[2].plot(xs,H[z],label='Gelände vorher',color='gray'); ax[2].plot(xs,T[z],label='nachher',color='green')
ax[2].axvspan(rect[0],rect[2],color='red',alpha=0.15,label='Kirche')
ax[2].set_title('Schnitt bei z=%d (West→Ost)'%z); ax[2].legend(); ax[2].set_xlabel('x'); ax[2].set_ylabel('Höhe')
plt.tight_layout(); plt.savefig('shaper_sim2.png',dpi=90)
# groesste Stufe zwischen Nachbarn ausserhalb
g=np.maximum(np.abs(np.diff(T,axis=1)).max(),np.abs(np.diff(T,axis=0)).max())
print('groesster Sprung zwischen Nachbarsaeulen nachher:',g,' vorher:',max(np.abs(np.diff(H,axis=1)).max(),np.abs(np.diff(H,axis=0)).max()))
