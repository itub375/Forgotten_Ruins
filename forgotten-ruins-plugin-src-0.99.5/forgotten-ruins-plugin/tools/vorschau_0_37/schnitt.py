import sys
sys.path.insert(0, sys.argv[2])
import iso
from PIL import Image, ImageDraw
exec(open('render.py').read().split("src, out, label")[0].split("import iso\n",1)[1])
G={}; F=None
for line in open(sys.argv[1]):
    p=line.split()
    if p[0]=='F': F=int(p[1]); continue
    if p[0]=='SIGN': continue
    x,y,z=map(int,p[:3])
    if x==int(sys.argv[5]): G[(z,y)]=p[3].split('[')[0]
sc=6; za,zb=-62,26
img=Image.new("RGB",((zb-za+1)*sc+20,128*sc+40),(30,22,24)); d=ImageDraw.Draw(img)
for (z,y),n in G.items():
    c=iso.color(n)
    if n=='lava': c=(240,120,20)
    d.rectangle([10+(z-za)*sc,30+(127-y)*sc,10+(z-za+1)*sc-1,30+(128-y)*sc-1],fill=c)
d.line([10,30+(127-121)*sc,10+(zb-za+1)*sc,30+(127-121)*sc],fill=(90,90,200))
d.text((8,8),sys.argv[4],fill=(235,200,170))
img.save(sys.argv[3])
