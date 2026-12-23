import sys
sys.path.insert(0, sys.argv[2])
import iso
from PIL import Image, ImageDraw, ImageFont
iso.COL.update({"campfire":(120,80,40),"cauldron":(70,70,75),"lava_cauldron":(230,120,30),"quartz_pillar":(232,228,220),"smooth_quartz_stairs":(236,230,223),"birch_wall_sign":(200,185,130),"quartz_bricks":(234,229,221),"sandstone_wall":(220,208,160),"smooth_sandstone_stairs":(223,214,170)})
F=None; G={}; signs={}
for line in open(sys.argv[1]):
    p=line.split()
    if p[0]=='F': F=int(p[1]); continue
    if p[0]=='SIGN': signs[(int(p[1]),int(p[3]))]=p[4] if len(p)>4 else ''; continue
    x,y,z=map(int,p[:3]); n=p[3].split('[')[0]; G[(x,y,z)]=n
    if 'lit=true' in p[3]: G[('meta',x,y,z)]='lit'
sel={k:v for k,v in G.items() if k[0]!='meta' and -26<=k[0]<=26 and -38<=k[2]<=10 and k[1]>=F-14}
out=sys.argv[3]
iso.render(sel, out+"/iso_sued.png", scale=12, rot=2)
iso.render(sel, out+"/iso_west.png", scale=12, rot=1)
# Draufsicht
sc=16; x0,x1,z0,z1=-26,26,-38,10
img=Image.new("RGB",((x1-x0+1)*sc,(z1-z0+1)*sc+30),(214,222,230)); d=ImageDraw.Draw(img)
top={}
for (x,y,z),n in G.items() if False else [(k,v) for k,v in G.items() if k[0]!='meta']:
    if x0<=x<=x1 and z0<=z<=z1 and y>=F-14:
        if (x,z) not in top or y>top[(x,z)][0]: top[(x,z)]=(y,n)
for (x,z),(y,n) in top.items():
    c=iso.color(n)
    if y>F: c=iso.shade(c,1.08)
    d.rectangle([(x-x0)*sc,(z-z0)*sc+30,(x-x0+1)*sc-1,(z-z0+1)*sc+29],fill=c)
    if n=='cauldron': d.ellipse([(x-x0)*sc+3,(z-z0)*sc+33,(x-x0+1)*sc-4,(z-z0+1)*sc+26],fill=(255,120,30))
    if n in('chiseled_quartz_block','gold_block') and y>=F+2: d.rectangle([(x-x0)*sc+2,(z-z0)*sc+32,(x-x0+1)*sc-3,(z-z0+1)*sc+27],outline=(60,60,60),width=2)
for (x,z),t in signs.items():
    name=t.split('|')[0]
    d.rectangle([(x-x0)*sc+4,(z-z0)*sc+34,(x-x0+1)*sc-5,(z-z0+1)*sc+25],fill=(160,120,50))
    d.text(((x-x0)*sc-10,(z-z0)*sc+30+sc),name,fill=(20,20,20))
d.text((8,8),"Himmelstor 0.28.1 - Draufsicht (Norden oben). Rahmen = Sockel, braun = Namensschild, orange = Feuerschale",fill=(20,20,20))
img.save(out+"/draufsicht.png")
# Variante mit angedeuteten Statuen (weisse Saeulen) und brennenden Schalen
ped=[(-11,-16),(-10,-10),(-6,-6),(6,-6),(10,-10),(11,-16),(0,-16)]
sel2=dict(sel)
for i,(x,z) in enumerate(ped):
    t=F+3 if i==6 else F+2
    sel2[(x,t,z)]='gold_block'
    for y in range(t+1,t+(4 if i==6 else 3)): sel2[(x,y,z)]='calcite_wall'
for k,v in list(sel2.items()):
    if v=='cauldron': sel2[k]='lava_cauldron'
iso.COL['calcite_wall']=(240,240,236)
iso.render(sel2, out+"/iso_ritual.png", scale=12, rot=0, title="Himmelstor 0.28.1 - alle 7 Statuen gesetzt (angedeutet), Feuerschalen brennen")
iso.render(sel, out+"/iso_leer.png", scale=12, rot=0, title="Himmelstor 0.28.1 - Halbkreis leer")
