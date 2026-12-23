# Nahansicht mit echten Stufen/Platten: jede Zelle -> Liste von Quadern
import sys
sys.path.insert(0, sys.argv[2]); import iso
from PIL import Image, ImageDraw
iso.COL.update({"cauldron":(70,70,75),"lava_cauldron":(70,70,75),"quartz_pillar":(232,228,220),"birch_wall_sign":(200,185,130),"quartz_bricks":(234,229,221)})
F=None; G={}
for line in open(sys.argv[1]):
    p=line.split()
    if p[0]=='F': F=int(p[1]); continue
    if p[0]=='SIGN': continue
    x,y,z=map(int,p[:3]); G[(x,y,z)]=p[3]
def props(s):
    d={}
    if '[' in s:
        for kv in s[s.index('[')+1:-1].split(','):
            k,v=kv.split('='); d[k]=v
    return s.split('[')[0], d
def boxes(x,y,z,s):
    n,pr=props(s)
    if n.endswith('_stairs'):
        out=[(x,y,z,1,0.5,1)]
        f=pr.get('facing','north'); sh=pr.get('shape','straight')
        # hoher Teil: Haelfte zur facing-Seite
        q={'north':(0,0,1,0.5),'south':(0,0.5,1,0.5),'west':(0,0,0.5,1),'east':(0.5,0,0.5,1)}[f]
        if sh.startswith('outer'):
            left={'north':'west','south':'east','west':'south','east':'north'}[f]
            right={'north':'east','south':'west','west':'north','east':'south'}[f]
            side=left if sh=='outer_left' else right
            qx0,qz0=q[0],q[1]; w,dd=q[2],q[3]
            if side=='west': w=0.5
            if side=='east': qx0=0.5; w=0.5
            if side=='north': dd=0.5
            if side=='south': qz0=0.5; dd=0.5
            q=(qx0,qz0,w,dd)
        out.append((x+q[0],y+0.5,z+q[1],q[2],0.5,q[3]))
        return out,n
    if n.endswith('_slab'): return [(x,y,z,1,0.5,1)],n
    if 'sign' in n:
        f=pr.get('facing','north'); t=0.12
        b={'north':(x+0.1,y+0.25,z+1-t,0.8,0.5,t),'south':(x+0.1,y+0.25,z,0.8,0.5,t),'east':(x,y+0.25,z+0.1,t,0.5,0.8),'west':(x+1-t,y+0.25,z+0.1,t,0.5,0.8)}[f]
        return [b],n
    if n.endswith('_wall'): return [(x+0.3,y,z+0.3,0.4,1,0.4)],n
    if 'cauldron' in n: return [(x+0.05,y,z+0.05,0.9,0.95,0.9)],n
    if 'lantern' in n or 'candle' in n: return [(x+0.35,y,z+0.35,0.3,0.5,0.3)],n
    if n in iso.PLANTS: return [],n
    return [(x,y,z,1,1,1)],n
def render(cells, path, scale, extra=()):
    items=[]
    for (x,y,z),s in cells.items():
        bs,n=boxes(x,y,z,s)
        for b in bs: items.append((b,n,s))
    for b,n in extra: items.append((b,n,n))
    xs=[b[0][0] for b in items]; zs=[b[0][2] for b in items]; ys=[b[0][1] for b in items]
    x0,z0,y0=min(xs),min(zs),min(ys)
    def P(X,Y,Z): return ((X-x0)-(Z-z0))*scale*0.87, ((X-x0)+(Z-z0))*scale*0.5-(Y-y0)*scale
    pts=[P(b[0][0]+dx*b[0][3],b[0][1]+dy*b[0][4],b[0][2]+dz*b[0][5]) for b in items for dx in(0,1) for dy in(0,1) for dz in(0,1)]
    mu=min(p[0] for p in pts); Mu=max(p[0] for p in pts); mv=min(p[1] for p in pts); Mv=max(p[1] for p in pts)
    img=Image.new('RGB',(int(Mu-mu)+40,int(Mv-mv)+40),(205,220,235)); d=ImageDraw.Draw(img)
    ox,oy=20-mu,20-mv
    items.sort(key=lambda it:(it[0][0]+it[0][3]/2+it[0][2]+it[0][5]/2, it[0][1]))
    for (bx,by,bz,w,h,dd),n,s in items:
        c=iso.color(n)
        if n=='lava_cauldron': c=(70,70,75)
        Q=lambda X,Y,Z:(ox+P(X,Y,Z)[0],oy+P(X,Y,Z)[1])
        top=[Q(bx,by+h,bz),Q(bx+w,by+h,bz),Q(bx+w,by+h,bz+dd),Q(bx,by+h,bz+dd)]
        left=[Q(bx,by,bz+dd),Q(bx+w,by,bz+dd),Q(bx+w,by+h,bz+dd),Q(bx,by+h,bz+dd)]
        right=[Q(bx+w,by,bz),Q(bx+w,by,bz+dd),Q(bx+w,by+h,bz+dd),Q(bx+w,by+h,bz)]
        d.polygon(left,fill=iso.shade(c,0.72),outline=iso.shade(c,0.55))
        d.polygon(right,fill=iso.shade(c,0.86),outline=iso.shade(c,0.65))
        d.polygon(top,fill=c,outline=iso.shade(c,0.8))
        if n=='lava_cauldron':
            i=0.15; d.polygon([Q(bx+i,by+h-0.05,bz+i),Q(bx+w-i,by+h-0.05,bz+i),Q(bx+w-i,by+h-0.05,bz+dd-i),Q(bx+i,by+h-0.05,bz+dd-i)],fill=(240,130,30))
    img.save(path)
lit='lit' in sys.argv[4:]
def region(cx,cz,r,ymin):
    out={}
    for (x,y,z),s in G.items():
        if abs(x-cx)<=r and abs(z-cz)<=r and y>=ymin:
            if lit and s.startswith('cauldron'): s='lava_cauldron'
            if lit and (x,z) in statues and y==(F+3 if (x,z)==(0,-16) else F+2): s='gold_block'
            out[(x,y,z)]=s
    return out
statues={(-11,-16),(-10,-10),(-6,-6),(6,-6),(10,-10),(11,-16),(0,-16)}
out=sys.argv[3]
# Engel Azrael (-10,-10) mit Schale, Michael (0,-16)
ext=[]
if lit:
    for (x,z) in statues:
        h=3.3 if (x,z)==(0,-16) else 2.4
        ext.append(((x+0.25,F+(4 if (x,z)==(0,-16) else 3),z+0.25,0.5,h,0.5),'calcite'))
reg=region(-10,-10,4,F-1)
render(reg,out+'/nah_engel.png',34,[e for e in ext if abs(e[0][0]+10.25)<1 and abs(e[0][2]+9.75)<1])
reg=region(0,-16,5,F-1)
render({k:v for k,v in reg.items() if k[2]>=-22},out+'/nah_michael.png',30,[e for e in ext if abs(e[0][0]-0.25)<1 and abs(e[0][2]+15.75)<1])
