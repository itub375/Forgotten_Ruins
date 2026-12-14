# Vorschaubilder fuer 0.12 (Altaere, Seiteneingang, Himmelsinsel, Gelaende). Aufruf aus diesem Ordner: python previews2.py | python island.py 3 | python s5.py | python gelaende.py
# Kleine isometrische Vorschau: grid = {(x,y,z): name}
from PIL import Image, ImageDraw
COL = {"grass_block":(98,140,58),"moss_block":(89,116,48),"podzol":(106,76,40),"coarse_dirt":(119,85,59),"rooted_dirt":(130,94,66),
"dirt":(134,96,67),"dirt_path":(148,122,65),"gravel":(131,127,126),"mossy_cobblestone":(110,118,94),"cobblestone":(122,122,122),
"stone_bricks":(122,121,122),"mossy_stone_bricks":(115,121,105),"cracked_stone_bricks":(118,117,118),"stone":(125,125,125),
"polished_deepslate":(72,72,73),"deepslate_tiles":(54,54,55),"cracked_deepslate_tiles":(58,58,60),"deepslate_bricks":(70,70,72),"cobbled_deepslate":(77,77,80),
"chiseled_deepslate":(54,54,55),"polished_blackstone_bricks":(48,42,50),"polished_blackstone":(53,48,56),"blackstone":(42,36,41),
"chiseled_polished_blackstone":(53,48,56),"obsidian":(20,18,30),"crying_obsidian":(40,10,80),"calcite":(223,224,220),"diorite":(188,188,188),
"polished_diorite":(193,193,195),"chiseled_quartz_block":(231,226,218),"smooth_sandstone":(223,214,170),"cut_sandstone":(217,206,159),
"chiseled_sandstone":(216,203,155),"sandstone":(216,203,155),"smooth_quartz":(236,230,223),"gold_block":(246,208,61),"andesite":(132,135,134),
"tuff":(108,109,102),"smooth_stone":(160,160,160),"spruce_leaves":(54,86,54),"dark_oak_leaves":(62,98,32),"oak_leaves":(72,115,40),
"azalea_leaves":(90,120,45),"flowering_azalea_leaves":(110,120,80),"oak_log":(109,85,50),"dark_oak_log":(60,46,26),"spruce_log":(58,37,16),
"white_carpet":(233,236,236),"red_carpet":(160,39,34),"white_candle":(240,240,240),"red_candle":(170,40,40),"candle":(225,215,180),"black_candle":(30,30,35),
"lantern":(240,190,90),"wither_skeleton_skull":(40,40,40),"skeleton_skull":(210,210,200),"short_grass":(100,145,60),"fern":(80,120,50),
"oxeye_daisy":(240,240,210),"lily_of_the_valley":(240,240,240),"azure_bluet":(220,230,240),"white_tulip":(240,240,240),"flowering_azalea":(120,140,80),
"hanging_roots":(150,110,90),"pointed_dripstone":(130,100,85),"spore_blossom":(220,120,180),"glass":(200,230,240),"bricks":(150,97,83),
"vine":(60,110,40),"cobweb":(230,230,230),"dead_bush":(140,100,50),"white_terracotta":(209,178,161),"moss_carpet":(89,116,48),"granite":(150,103,85),
"chest":(150,105,40),"chain":(60,60,70),"grass":(100,145,60),"red_stained_glass_pane":(160,50,50),"blue_stained_glass_pane":(60,80,170),"lime_stained_glass_pane":(120,190,40),"cyan_stained_glass_pane":(40,130,150),"purple_stained_glass_pane":(120,50,160),"magenta_stained_glass_pane":(180,70,170),"reinforced_deepslate":(80,82,78),"red_carpet":(160,39,34)}
THIN={"carpet":0.08,"slab":0.5}
PLANTS=("short_grass","fern","oxeye_daisy","lily_of_the_valley","azure_bluet","white_tulip","flowering_azalea","dead_bush","hanging_roots","pointed_dripstone","spore_blossom","vine","cobweb")
def color(n):
    if n in COL: return COL[n]
    b=n.replace("_slab","").replace("_stairs","").replace("_wall","").replace("_carpet","")
    for k,v in COL.items():
        if b==k or b+"s"==k or b.replace("brick","bricks")==k: return v
    if "deepslate" in n: return (70,70,72)
    if "blackstone" in n: return (48,42,50)
    if "diorite" in n: return (190,190,190)
    if "sandstone" in n: return (220,208,160)
    if "stone" in n: return (125,125,125)
    if "candle" in n: return (230,230,230)
    return (150,60,150)
def shade(c,f): return tuple(max(0,min(255,int(v*f))) for v in c)
def render(grid, path, scale=14, title=None, rot=0):
    if not grid: return
    # Drehung um die Hochachse fuer eine andere Blickrichtung
    def R(x,z):
        for _ in range(rot%4): x,z=-z,x
        return x,z
    pts=[(R(x,z)[0],y,R(x,z)[1],n) for (x,y,z),n in grid.items() if n!='air']
    xs=[p[0] for p in pts]; ys=[p[1] for p in pts]; zs=[p[2] for p in pts]
    x0,x1,y0,y1,z0,z1=min(xs),max(xs),min(ys),max(ys),min(zs),max(zs)
    def proj(x,y,z):
        u=(x-x0)-(z-z0); v=(x-x0)+(z-z0)
        return u*scale*0.87, v*scale*0.5-(y-y0)*scale
    us=[];vs=[]
    for x in (x0,x1+1):
        for z in (z0,z1+1):
            for y in (y0,y1+1):
                u,v=proj(x,y,z); us.append(u); vs.append(v)
    W=int(max(us)-min(us))+40; H=int(max(vs)-min(vs))+40+(30 if title else 0)
    ox=-min(us)+20; oy=-min(vs)+20+(30 if title else 0)
    img=Image.new("RGB",(W,H),(214,222,230)); d=ImageDraw.Draw(img)
    pts.sort(key=lambda p:(p[0]+p[2],p[1]))
    for x,y,z,n in pts:
        c=color(n)
        h=1.0; post=False; small=False
        if "carpet" in n: h=0.08
        elif "slab" in n: h=0.5
        elif n.endswith("_wall") or n=="chain": post=True
        elif "candle" in n or "lantern" in n or "skull" in n: small=True
        if n in PLANTS:
            u,v=proj(x+0.5,y,z+0.5); r=scale*0.3
            d.ellipse([ox+u-r,oy+v-r*2,ox+u+r,oy+v],fill=c); continue
        if small or post:
            ins=0.35 if small else 0.3; hh=0.5 if small else 1.0
            a,b,e=x+ins,z+ins,1-2*ins
        else:
            a,b,e,hh=x,z,1,h
        P=lambda X,Y,Z:(ox+proj(X,Y,Z)[0],oy+proj(X,Y,Z)[1])
        top=[P(a,y+hh,b),P(a+e,y+hh,b),P(a+e,y+hh,b+e),P(a,y+hh,b+e)]
        left=[P(a,y,b+e),P(a+e,y,b+e),P(a+e,y+hh,b+e),P(a,y+hh,b+e)]
        right=[P(a+e,y,b),P(a+e,y,b+e),P(a+e,y+hh,b+e),P(a+e,y+hh,b)]
        d.polygon(left,fill=shade(c,0.72),outline=shade(c,0.55))
        d.polygon(right,fill=shade(c,0.86),outline=shade(c,0.65))
        d.polygon(top,fill=c,outline=shade(c,0.8))
        if "candle" in n and "lit" in grid.get(('meta',x,y,z),'lit'):
            fx,fy=P(x+0.5,y+0.65,z+0.5); d.ellipse([fx-2,fy-4,fx+2,fy],fill=(255,190,60))
    if title: d.text((10,8),title,fill=(30,30,30))
    img.save(path)
    return img
