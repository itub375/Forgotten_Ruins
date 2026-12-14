"""Vorschau Hoellentor (Phase 5): iso von Sueden, Draufsicht mit Namen, Seitenansicht."""
import sys
sys.path.insert(0, sys.argv[2])
import iso
from PIL import Image, ImageDraw
iso.COL.update({"netherrack":(110,45,45),"crimson_nylium":(150,25,30),"soul_soil":(80,60,48),"nether_wart_block":(120,20,20),
 "basalt":(78,78,84),"smooth_basalt":(72,72,78),"polished_basalt":(95,95,100),"magma_block":(220,100,30),"nether_gold_ore":(150,95,50),
 "gilded_blackstone":(95,70,40),"lava":(240,120,20),"red_nether_bricks":(115,15,20),"red_nether_brick":(115,15,20),"cauldron":(70,70,75),
 "lava_cauldron":(230,120,30),"crimson_roots":(170,40,50),"crimson_fungus":(190,60,30),"nether_sprouts":(30,160,140),"fire":(255,150,40),
 "soul_fire":(60,220,230),"soul_lantern":(90,200,210),"weeping_vines":(150,25,30),"weeping_vines_plant":(150,25,30),"crimson_wall_sign":(120,50,60),
 "netherrack_x":(110,45,45),"cracked_deepslate_bricks":(66,66,68),"blackstone_wall":(42,36,41)})
iso.PLANTS=iso.PLANTS+("crimson_roots","crimson_fungus","nether_sprouts","fire","soul_fire","weeping_vines","weeping_vines_plant")
src, out, label = sys.argv[1], sys.argv[3], sys.argv[4]
F=None; G={}; signs={}
for line in open(src):
    p=line.split()
    if p[0]=='F': F=int(p[1]); continue
    if p[0]=='SIGN':
        xyz=p[1].split(','); signs[(int(p[1]),int(p[3]))]=p[4].split('|')[0] if len(p)>4 else ''; continue
    x,y,z=map(int,p[:3]); G[(x,y,z)]=p[3].split('[')[0]
BG=(30,22,24)
def render(grid, path, rot, title):
    img=iso.render(grid, path, scale=11, rot=rot, title=None)
    # dunkler Hintergrund wie im Nether
    px=img.load(); W,H=img.size
    for i in range(W):
        for j in range(H):
            if px[i,j]==(214,222,230): px[i,j]=BG
    d=ImageDraw.Draw(img); d.text((10,8),title,fill=(235,200,170)); img.save(path)
render(G, out+f"/hoellentor_{label}_sued.png", 2, f"Hoellentor (Entwurf) - {label} - von Sueden")
render({k:v for k,v in G.items() if k[1]>=F-1}, out+f"/hoellentor_{label}_ritual.png", 0, f"Hoellentor (Entwurf) - Platz und Portal")
# Draufsicht
sc=16; x0,x1,z0,z1=-28,28,-40,12
img=Image.new("RGB",((x1-x0+1)*sc,(z1-z0+1)*sc+30),BG); d=ImageDraw.Draw(img)
top={}
for (x,y,z),n in G.items():
    if x0<=x<=x1 and z0<=z<=z1 and y>=F-3:
        if (x,z) not in top or y>top[(x,z)][0]: top[(x,z)]=(y,n)
for (x,z),(y,n) in top.items():
    c=iso.color(n)
    if y>=F: c=iso.shade(c,1.15)
    d.rectangle([(x-x0)*sc,(z-z0)*sc+30,(x-x0+1)*sc-1,(z-z0+1)*sc+29],fill=c)
    if n=='cauldron': d.ellipse([(x-x0)*sc+3,(z-z0)*sc+33,(x-x0+1)*sc-4,(z-z0+1)*sc+26],fill=(255,120,30))
    if n=='chiseled_polished_blackstone' and y>F: d.rectangle([(x-x0)*sc+2,(z-z0)*sc+32,(x-x0+1)*sc-3,(z-z0+1)*sc+27],outline=(240,240,240),width=2)
for (x,z),t in signs.items():
    d.rectangle([(x-x0)*sc+4,(z-z0)*sc+34,(x-x0+1)*sc-5,(z-z0+1)*sc+25],fill=(200,60,60))
    d.text(((x-x0)*sc-12,(z-z0)*sc+30+sc),t,fill=(255,230,210))
d.text((8,8),"Hoellentor (Entwurf) - Draufsicht, Norden oben. Rahmen = Sockel, rot = Namensschild, orange = Feuerschale",fill=(235,200,170))
img.save(out+f"/hoellentor_{label}_draufsicht.png")
# Seitenansicht (von Osten, Schnitt durch die Mitte x=0 und alles dahinter)
sc=8; ys=[k[1] for k in G]; y0,y1=min(ys),max(ys); zs=[k[2] for k in G]; za,zb=min(zs),max(zs)
img=Image.new("RGB",((zb-za+1)*sc+20,(y1-y0+1)*sc+40),BG); d=ImageDraw.Draw(img)
best={}
for (x,y,z),n in G.items():
    if x<0: continue
    k=(z,y)
    if k not in best or x<best[k][0]: best[k]=(x,n)
for (z,y),(x,n) in best.items():
    c=iso.shade(iso.color(n), 1.0 if x==0 else max(0.45,1-x*0.025))
    d.rectangle([10+(z-za)*sc,30+(y1-y)*sc,10+(z-za+1)*sc-1,30+(y1-y+1)*sc-1],fill=c)
d.text((8,8),f"Seitenansicht von Osten (Sueden rechts), Schnitt durch die Mitte - {label}",fill=(235,200,170))
img.save(out+f"/hoellentor_{label}_seite.png")
