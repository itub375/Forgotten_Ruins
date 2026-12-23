# Vorschau 0.12.0-g: Altar an einem Sockel des Hoellentors (wie GateBuilder.hellAltars). Aufruf: python hoelle_altar.py
import iso
iso.COL.update({"red_nether_bricks":(69,7,9),"nether_bricks":(44,21,26),"gilded_blackstone":(70,52,35),"shroomlight":(240,146,70),
"red_nether_brick_wall":(80,10,12),"red_nether_brick_stairs":(69,7,9),"basalt":(80,80,85),"soul_soil":(75,57,46)})
g={}
import random; random.seed(3)
for x in range(-5,6):
    for z in range(-5,8):
        g[(x,0,z)]=random.choice(["polished_blackstone","cracked_polished_blackstone_bricks","blackstone","basalt"])
def floor(x,z,m): g[(x,0,z)]=m
def put(x,y,z,m):
    if g.get((x,y,z),'air')=='air': g[(x,y,z)]=m
g[(0,1,0)]="chiseled_polished_blackstone"
for dx in range(-2,3):
    for dz in range(-2,3):
        if dx==0 and dz==0: continue
        r=max(abs(dx),abs(dz))
        if r==1: m="gilded_blackstone" if abs(dx)==1 and abs(dz)==1 else "red_nether_bricks"
        elif dx==0 or dz==0: m="shroomlight"
        else: m="nether_bricks"
        floor(dx,dz,m)
for dx in range(-2,3):
    for dz in range(-2,3):
        if max(abs(dx),abs(dz))!=2: continue
        if abs(dx)<=1 and dz==2: continue
        if abs(dx)==2 and abs(dz)==2:
            put(dx,1,dz,"red_nether_brick_wall"); put(dx,2,dz,"red_nether_brick_wall")
            put(dx,3,dz,"wither_skeleton_skull" if dz<0 else "red_candle")
        else: put(dx,1,dz,"red_nether_brick_stairs")
for k in (3,4,5): put(0,1,k,"red_carpet")
iso.render(g,"../../docs/hoellenaltar_vorschau.png",scale=26,title="Hoellentor: Altar an einem Sockel (0.12.0-g), offene Seite vorne",rot=0)
print("ok")
