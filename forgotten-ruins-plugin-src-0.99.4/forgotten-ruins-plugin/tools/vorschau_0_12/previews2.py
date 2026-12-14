import sys; sys.path.insert(0,'.'); sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from previews import load, crop, church_altar, graveyard_altar
from iso import render
from PIL import Image
out=[]
for angel,s in ((True,(9,3,7)),(False,(17,3,7))):
    g=load('ruined_chapel'); sx,sy,sz=s
    b=crop(g,sx-3,sx+3,1,5,sz-3,sz+5); b={k:v for k,v in b.items() if v!='chain'}
    church_altar(g,s,angel)
    a=crop(g,sx-3,sx+3,1,5,sz-3,sz+5); a={k:v for k,v in a.items() if v!='chain'}
    name='Engel' if angel else 'Teufel'
    out.append(render(b,f'c_{name}_v.png',24,f'Kirchenkeller {name}: vorher',rot=0))
    out.append(render(a,f'c_{name}_n.png',24,f'Kirchenkeller {name}: nachher',rot=0))
for angel in (True,False):
    g=load('forgotten_graveyard_0'); s=(17,2,5)
    b=crop(g,13,21,1,5,2,10)
    graveyard_altar(g,s,angel)
    a=crop(g,13,21,1,5,2,10)
    name='Engel' if angel else 'Teufel'
    if angel: out.append(render(b,'f_v.png',22,'Friedhof: vorher',rot=0))
    out.append(render(a,f'f_{name}.png',22,f'Friedhof {name}: nachher',rot=0))
# Raster 2 Spalten
cols=2; rows=(len(out)+1)//2
W=max(i.width for i in out); H=max(i.height for i in out)
sheet=Image.new('RGB',(W*cols,H*rows),(214,222,230))
for k,i in enumerate(out): sheet.paste(i,((k%cols)*W,(k//cols)*H))
sheet.save('s6_vorschau.png'); print(sheet.size)
