import math, sys
sys.path.insert(0,'.')
from iso import render
def h(x,y,z,s):
    v=(x*0x632BE59BD9B4E019 ^ y*0x9E3779B97F4A7C15 ^ z*0x8CB92BA72F3D8DD7 ^ s*0xBF58476D1CE4E5B9) & ((1<<64)-1)
    v^=v>>33; v=(v*0xFF51AFD7ED558CCD)&((1<<64)-1); v^=v>>33
    return (v>>11)*2.0**-53
RX,RZ=12,16
gx,gz=0,0; cz=gz-11; plane=gz-22
def rad(x,z):
    nx=(x-gx)/RX; nz=(z-cz)/RZ; a=math.atan2(nz,nx)
    w=1+0.10*math.sin(a*5+1.3)+0.06*math.cos(a*3-0.4)+0.04*math.sin(a*9+2.0)
    return math.hypot(nx,nz)/w
G={}
ground=lambda x,z: 64+int(2*math.sin(x/9)+1.5*math.cos(z/11))
# Wald
for x in range(-20,21):
    for z in range(-40,40):
        gy=ground(x,z); G[(x,gy,z)]='grass_block'
        if h(x,0,z,5)<0.025 and abs(x)>2:
            for y in range(gy+1,gy+7): G[(x,y,z)]='oak_log'
            for dx in range(-2,3):
                for dz in range(-2,3):
                    for y in range(gy+5,gy+9):
                        if abs(dx)+abs(dz)+max(0,y-gy-7)<4 and (x+dx,y,z+dz) not in G: G[(x+dx,y,z+dz)]='oak_leaves'
obstacle=max(y for (x,y,z) in G if abs(x)<=15 and cz-19<=z<=cz+19)
f=max(obstacle+15, 64+18)+1
def s(x,y,z,n): G[(x,y,z)]=n
for x in range(-15,16):
    for z in range(cz-19,cz+20):
        r=rad(x,z)
        if r>1: continue
        for y in range(f,f+16): G.pop((x,y,z),None)
        s(x,f-1,z,'moss_block' if r>0.93 and h(x,0,z,21)<0.5 else 'grass_block')
        depth=max(1,round((1-r**1.6)*11+(h(x,0,z,22)-0.5)*3)); bottom=f-1-depth
        for y in range(f-2,bottom-1,-1):
            if y>=f-3: n='rooted_dirt' if h(x,y,z,23)<0.2 else 'dirt'
            else:
                q=h(x,y,z,24); n='stone' if q<0.45 else 'calcite' if q<0.65 else 'diorite' if q<0.8 else 'andesite' if q<0.92 else 'tuff'
            s(x,y,z,n)
        q=h(x,1,z,25)
        if q<0.18: s(x,bottom-1,z,'hanging_roots')
        elif q<0.27: s(x,bottom-1,z,'spore_blossom')
        fl=h(x,2,z,26)
        if abs(x)>2 and fl<0.14: s(x,f,z,'oxeye_daisy' if fl<0.04 else 'lily_of_the_valley' if fl<0.07 else 'azure_bluet' if fl<0.1 else 'short_grass')
south=gz
while rad(gx,south+1)<=1: south+=1
for z in range(plane+1,south+1):
    for dx in (-1,0,1): s(dx,f-1,z,'chiseled_sandstone' if dx==0 and (z-gz)%4==0 else 'smooth_sandstone'); G.pop((dx,f,z),None)
for z in range(plane+1,plane+5):
    for dx in range(-5,6): s(dx,f-1,z,'stone_bricks' if h(dx,0,z,2)<0.5 else 'smooth_stone'); G.pop((dx,f,z),None)
# Portal (Spitzbogen 5 breit, Hoehe 10) in Wandscheibe
op=set()
for dy in range(0,7):
    for dx in range(-2,3): op.add((dx,dy))
for dy in (7,8):
    for dx in (-1,0,1): op.add((dx,dy))
op.add((0,9))
for dx in range(-5,6):
    for dy in range(0,12):
        if (dx,dy) not in op: s(dx,f+dy,plane,'cut_sandstone' if abs(dx)<=3 else 'smooth_sandstone')
        else: s(dx,f+dy,plane-1,'smooth_sandstone')
s(0,f+10,plane,'gold_block')
for side in (-1,1):
    for dy in range(9): s(side*6,f+dy,plane,'chiseled_sandstone' if dy==8 else 'cut_sandstone')
    s(side*6,f+9,plane,'lantern')
for p in ((-4,-19),(0,-11),(4,-19)): s(p[0],f,p[1],'chiseled_quartz_block')
for dx in range(-2,3):
    for dz in range(-2,3):
        if dx*dx+dz*dz<=5 and (dx,dz)!=(0,0): s(dx,f,-11+dz,'smooth_sandstone_slab')
for z in (gz-2,gz-7):
    for side in (-1,1): s(side*3,f,z,'sandstone_wall'); s(side*3,f+1,z,'lantern')
# Treppe
for k in range(1,81):
    z=south+k; y=f-1-k; gr=max(ground(dx,z) for dx in (-1,0,1))
    if y<=gr:
        for j in range(3):
            for dx in (-1,0,1): s(dx,ground(dx,z+j),z+j,'smooth_stone')
        break
    for dx in range(-2,3):
        for a in range(1,5): G.pop((dx,y+a,z),None)
    for dx in (-1,0,1): s(dx,y,z,'smooth_sandstone_stairs'); s(dx,y-1,z,'smooth_sandstone_slab')
    for side in (-1,1):
        s(side*2,y,z,'smooth_sandstone'); s(side*2,y+1,z,'sandstone_wall')
        if k%5==0: s(side*2,y+2,z,'lantern')
print('F',f,'Treppe bis z',z,'Stufen',k)
import sys as _s; r=int(_s.argv[1]); render({k:v for k,v in G.items() if -18<=k[0]<=18 and -32<=k[2]<=30},f's7_insel_{r}.png',10,'Himmelstor als schwebende Insel',rot=r)
