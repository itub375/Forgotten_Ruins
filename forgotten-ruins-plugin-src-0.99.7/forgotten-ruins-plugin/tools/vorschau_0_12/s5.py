import sys, random; sys.path.insert(0,'.'); sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from previews import load
from iso import render
from PIL import Image
random.seed(4)
def compose():
    g=dict(load('ruined_chapel'))
    gy=load('forgotten_graveyard_0')
    for (x,y,z),n in gy.items(): g[(x-36,y+18,z+4)]=n
    return g
KEEP={'chest','reinforced_deepslate','chiseled_polished_blackstone','chiseled_tuff','chiseled_deepslate'}
PL=("short_grass","fern","grass","tall_grass","large_fern","dead_bush","moss_carpet","vine","cobweb")
def entrance(g):
    floor=19
    for x in range(-3,6):
        for z in range(18,21):
            edge=z!=19
            for y in range(floor+1,floor+4):
                if y==floor+3 and edge and x==5: continue
                if x==-3 and y>floor+2: continue
                n=g.get((x,y,z),'air')
                if n=='air' or n in KEEP: continue
                if x==-3 and n not in PL: continue
                g[(x,y,z)]='air'
            if x==-3: continue
            if g.get((x,floor,z),'air') in KEEP: continue
            r=random.randrange(6)
            g[(x,floor,z)]='gravel' if r==0 else 'coarse_dirt' if r<3 else 'mossy_cobblestone' if r==3 else ('cobblestone' if x>=4 else 'dirt_path')
            if g.get((x,floor-1,z),'air')=='air': g[(x,floor-1,z)]='dirt'
    for p,n in (((4,20,17),'mossy_cobblestone'),((4,20,21),'cobblestone_slab'),((3,20,21),'mossy_cobblestone_slab')):
        if g.get(p,'air')=='air': g[p]=n
def view(g): return {k:v for k,v in g.items() if -10<=k[0]<=11 and 17<=k[1]<=24 and 11<=k[2]<=27}
a=compose(); b=compose(); entrance(b)
i1=render(view(a),'s5_v.png',16,'Kirche (rechts) und Friedhof (links): vorher',rot=3)
i2=render(view(b),'s5_n.png',16,'nachher: Durchbruch in der Westwand, Lücke in der Hecke, Pfad',rot=3)
W=max(i1.width,i2.width); c=Image.new('RGB',(W,i1.height+i2.height),(214,222,230)); c.paste(i1,(0,0)); c.paste(i2,(0,i1.height)); c.save('s5_vorschau.png')
