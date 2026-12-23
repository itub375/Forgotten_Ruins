import sys, json, random
sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); sys.path.insert(0,'.')
from nbtread import rd
from iso import render
from PIL import Image
import os
RES=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','src','main','resources')+os.sep
def load(name):
    d=rd(RES+f'datapack/data/forgotten_ruins/structure/{name}.nbt'); pal=d['palette']; g={}
    for b in d['blocks']: g[tuple(b['pos'])]=pal[b['state']]['Name'].split(':')[1]
    return g
PLANT=("short_grass","fern","grass","tall_grass","large_fern","dead_bush","moss_carpet","vine","cobweb","oxeye_daisy","lily_of_the_valley","azure_bluet")
def free(g,p): return g.get(p,'air')=='air' or g.get(p) in PLANT
def place(g,p,n):
    if free(g,p): g[p]=n
def stone_floor(n):
    return ('stone_bricks' in n or 'cobblestone' in n or n in ('stone','andesite') or ('deepslate' in n and not n.startswith('chiseled') and n!='reinforced_deepslate'))
def backpiece(g,s,angel,baseY,dist):
    sx,sy,sz=s; fx,fz=0,1
    bx,bz=sx-fx*dist,sz-fz*dist; rx,rz=-fz,fx
    base='calcite' if angel else 'polished_blackstone_bricks'; pil='diorite_wall' if angel else 'polished_blackstone_brick_wall'
    for k in (-1,0,1): place(g,(bx+rx*k,baseY,bz+rz*k),base)
    place(g,(bx-rx,baseY+1,bz-rz),pil); place(g,(bx+rx,baseY+1,bz+rz),pil)
    place(g,(bx,baseY+1,bz),'chiseled_quartz_block' if angel else 'polished_blackstone')
    if angel:
        for p in [(bx,baseY+2,bz),(bx-rx,baseY+2,bz-rz),(bx+rx,baseY+2,bz+rz)]: place(g,p,'white_candle')
    else:
        place(g,(bx,baseY+2,bz),'wither_skeleton_skull'); place(g,(bx-rx,baseY+2,bz-rz),'red_candle'); place(g,(bx+rx,baseY+2,bz+rz),'red_candle')
def runner(g,s,angel,floorY,frm,ln):
    for k in range(frm,frm+ln):
        p=(s[0],floorY+1,s[2]+k)
        if g.get((p[0],p[1]-1,p[2]),'air')=='air': break
        place(g,p,'white_carpet' if angel else 'red_carpet')
def graveyard_altar(g,s,angel):
    sx,sy,sz=s
    for dx in range(-2,3):
        for dz in range(-2,3):
            p=(sx+dx,sy-1,sz+dz)
            if not stone_floor(g.get(p,'air')): continue
            ring=max(abs(dx),abs(dz))==2
            g[p]=('polished_diorite' if ring else 'calcite') if angel else ('deepslate_tiles' if ring else 'polished_deepslate')
    for dx in range(-2,3):
        for dz in range(-2,3):
            if max(abs(dx),abs(dz))!=2: continue
            if abs(dx)==2 and abs(dz)==2:
                place(g,(sx+dx,sy,sz+dz),'diorite_wall' if angel else 'deepslate_brick_wall'); place(g,(sx+dx,sy+1,sz+dz),'white_candle' if angel else 'red_candle')
            elif dz>0 and dx==0: continue
            else: place(g,(sx+dx,sy,sz+dz),'polished_diorite_slab' if angel else 'deepslate_tile_slab')
    backpiece(g,s,angel,sy,3); runner(g,s,angel,sy-1,2,3)
def church_altar(g,s,angel):
    sx,sy,sz=s; step=sy-1
    stairs='polished_diorite_stairs' if angel else 'polished_blackstone_brick_stairs'; slab='polished_diorite_slab' if angel else 'polished_blackstone_brick_slab'
    for dx in range(-2,3):
        for dz in range(-2,3):
            if max(abs(dx),abs(dz))!=2 or dx==0 or dz==0: continue
            place(g,(sx+dx,step,sz+dz), slab if (abs(dx)==2 and abs(dz)==2) else stairs)
    backpiece(g,s,angel,step,3); runner(g,s,angel,step-1,3,3)
def crop(g,x0,x1,y0,y1,z0,z1):
    return {(x,y,z):n for (x,y,z),n in g.items() if x0<=x<=x1 and y0<=y<=y1 and z0<=z<=z1}
imgs=[]
# Friedhof: Engel und Teufel
for angel in (True,False):
    g=load('forgotten_graveyard_0'); s=(17,2,5)
    before=crop(g,12,22,1,5,2,11)
    graveyard_altar(g,s,angel)
    after=crop(g,12,22,1,5,2,11)
    if angel: render(before,'gy_before.png',16,'Friedhof vorher', rot=2)
    render(after,f'gy_{"engel" if angel else "teufel"}.png',16,'Friedhof nachher ('+('Engel' if angel else 'Teufel')+')', rot=2)
# Kirche: beide Sockel
g=load('ruined_chapel')
before=crop(g,5,21,1,6,3,13)
church_altar(g,(9,3,7),True); church_altar(g,(17,3,7),False)
after=crop(g,5,21,1,6,3,13)
render(before,'ch_before.png',14,'Kirchenkeller vorher', rot=2); render(after,'ch_after.png',14,'Kirchenkeller nachher (links Engel, rechts Teufel)', rot=2)
