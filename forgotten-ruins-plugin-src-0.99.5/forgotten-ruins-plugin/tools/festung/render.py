"""Vorschaubilder: isometrisch (4 Seiten), Ebenenpläne mit Weg, Schnitt."""
import json, sys, math, numpy as np
from PIL import Image, ImageDraw, ImageFont
import pruefen
G = pruefen.G; M = pruefen.M; PAL = M["pal"]; Y0 = M["y0"]
NX, NY, NZ = G.shape
FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 15)
FONTS = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 12)

COL = {
    "polished_blackstone_bricks": (54, 48, 58), "cracked_polished_blackstone_bricks": (46, 41, 49),
    "blackstone": (40, 36, 44), "polished_blackstone": (62, 56, 66), "polished_blackstone_slab": (62, 56, 66),
    "polished_blackstone_wall": (62, 56, 66), "polished_blackstone_brick_stairs": (78, 70, 82),
    "deepslate_bricks": (76, 76, 80), "deepslate_brick_slab": (76, 76, 80), "cracked_deepslate_bricks": (66, 66, 70), "deepslate_tiles": (56, 56, 60),
    "cracked_deepslate_tiles": (52, 52, 56), "polished_deepslate": (82, 82, 86), "polished_basalt": (92, 92, 98),
    "basalt": (80, 80, 86), "netherrack": (112, 48, 48), "soul_soil": (78, 60, 48), "gravel": (110, 104, 102),
    "lava": (235, 120, 25), "magma_block": (150, 60, 20), "iron_bars": (165, 165, 170), "iron_chain": (100, 104, 116),
    "crimson_planks": (110, 50, 74), "crimson_slab": (110, 50, 74), "crimson_fence": (110, 50, 74),
    "soul_lantern": (90, 210, 220), "soul_campfire": (90, 210, 220), "cobweb": (225, 225, 225),
    "anvil": (70, 70, 74), "grindstone": (120, 120, 120), "lava_cauldron": (220, 110, 30),
    "nether_wart_block": (120, 4, 6), "bone_block": (225, 220, 200), "wither_skeleton_skull": (30, 30, 30),
    "skeleton_skull": (200, 200, 200), "barrel": (115, 84, 52), "chest": (160, 110, 40),
    "cobbled_deepslate": (70, 70, 74), "cobbled_deepslate_slab": (70, 70, 74), "deepslate_brick_slab": (76, 76, 80),
    "nether_bricks": (45, 22, 26), "cracked_nether_bricks": (42, 20, 24), "chiseled_nether_bricks": (50, 24, 28),
    "chiseled_polished_blackstone": (70, 62, 74), "crimson_stem": (92, 26, 30), "crimson_stairs": (110, 50, 74),
    "crimson_trapdoor": (110, 50, 74), "crimson_door": (110, 50, 74), "red_wall_banner": (170, 20, 20),
    "weeping_vines": (140, 10, 10), "weeping_vines_plant": (140, 10, 10), "fire": (255, 150, 40), "soul_fire": (90, 210, 220),
    "bookshelf": (120, 90, 60), "blast_furnace": (90, 90, 95), "smithing_table": (70, 60, 60), "polished_blackstone_brick_slab": (54, 48, 58),
    "candle": (220, 210, 180),
    "STATUE": (235, 40, 235), "STATUE_BOSS": (255, 60, 60),
}
def col(n):
    n = n.split("@")[0]
    c = COL.get(n, (255, 0, 255))
    if n in ("lava", "magma_block", "netherrack", "soul_soil", "lava_cauldron", "STATUE", "STATUE_BOSS"): return c
    return tuple(min(255, int(v * 1.75 + 12)) for v in c)
THIN = {"iron_bars", "iron_chain", "cobweb", "soul_lantern", "wither_skeleton_skull", "skeleton_skull", "lava", "fire", "soul_fire", "weeping_vines", "weeping_vines_plant", "red_wall_banner", "candle"}
thin_ids = [i for i, n in enumerate(PAL) if n.split("@")[0] in THIN] + [0]

def iso(arr, S=6, ymin=-3, crop=None, path=None):
    nx, ny, nz = arr.shape
    W = int((nx + nz) * S) + 20; H = int((nx + nz) * S / 2 + ny * S) + 20
    img = Image.new("RGB", (W, H), (24, 18, 22)); d = ImageDraw.Draw(img)
    ox = nz * S + 10; oy = ny * S + 10 - (ymin + Y0) * 0
    see = np.isin(arr, thin_ids)
    def P(x, y, z): return (ox + (x - z) * S, oy + (x + z) * S / 2 - (y) * S)
    cells = []
    for x in range(nx):
        for z in range(nz):
            col_ = arr[x, :, z]
            for yi in range(ymin + Y0, ny):
                b = col_[yi]
                if b == 0: continue
                top = yi + 1 >= ny or see[x, yi + 1, z]
                ea = x + 1 >= nx or see[x + 1, yi, z]
                so = z + 1 >= nz or see[x, yi, z + 1]
                if top or ea or so: cells.append((x + z + yi, x, yi, z, b, top, ea, so))
    cells.sort()
    for _, x, yi, z, b, top, ea, so in cells:
        c = col(PAL[b]); y = yi
        if top: d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=c)
        if ea: d.polygon([P(x + 1, y, z), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x + 1, y + 1, z)],
                         fill=tuple(int(v * .72) for v in c))
        if so: d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)],
                         fill=tuple(int(v * .55) for v in c))
    bb = img.getbbox()
    return img.crop(bb)

def rot(arr, k):
    return np.rot90(arr, k, axes=(0, 2)).copy()

def plan(y, reach, path, title, S=7, labels=()):
    """Draufsicht auf die Stehhöhe y (Block darunter = Boden)."""
    img = Image.new("RGB", (NX * S, NZ * S + 30), (24, 18, 22)); d = ImageDraw.Draw(img)
    yi = y + Y0
    for x in range(NX):
        for z in range(NZ):
            a, b, f = PAL[G[x, yi, z]], PAL[G[x, yi + 1, z]], PAL[G[x, yi - 1, z]]
            if a == "air" and b == "air":
                c = col(f); c = tuple(min(255, int(v * 1.6 + 30)) for v in c)
                if f == "air": c = (24, 18, 22)
            elif a in ("iron_bars",) or b == "iron_bars":
                c = (170, 170, 178)
            else:
                c = col(a if a != "air" else b); c = tuple(int(v * .7) for v in c)
            if "stairs" in a or "stairs" in f: c = (200, 170, 90)
            if a.startswith("STATUE") or b.startswith("STATUE"): c = (235, 40, 235)
            d.rectangle([x * S, z * S + 30, x * S + S - 1, z * S + S - 1 + 30], fill=c)
    for (x, yy, z) in reach:
        if yy in (y, y - 1, y + 1, y - 2):
            d.rectangle([x * S + 2, z * S + 32, x * S + S - 3, z * S + S - 3 + 30], fill=(80, 190, 90))
    pts = [(x * S + S / 2, z * S + S / 2 + 30) for (x, yy, z) in path if y - 3 <= yy <= y + 4]
    for i in range(1, len(pts)):
        if abs(pts[i][0] - pts[i - 1][0]) + abs(pts[i][1] - pts[i - 1][1]) <= S * 1.5:
            d.line([pts[i - 1], pts[i]], fill=(255, 210, 40), width=3)
    d.text((8, 6), title, font=FONT, fill=(240, 230, 220))
    for (x, z, t) in labels:
        d.text((x * S, z * S + 30), t, font=FONT, fill=(255, 255, 255), stroke_width=2, stroke_fill=(0, 0, 0))
    return img

if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "all"
    st = tuple(M["start"])
    prev = pruefen.bfs(st)
    reach = [(x, y - Y0, z) for (x, y, z) in prev]
    path = json.load(open("weg.json")) if what != "noweg" else []
    if what in ("all", "plan", "noweg"):
        for y, t in ((1, "Ebene 1 (Stehhöhe y1)"), (9, "Ebene 2 (y9)"), (17, "Ebene 3 Wehrgang (y17)"), (33, "Ebene 4 Bergfried oben (y33)")):
            plan(y, reach, path, t).save(f"plan_y{y}.png")
    if what in ("all", "iso"):
        for k in range(4):
            iso(rot(G, k), S=5).save(f"iso_{k}.png")

def plan2(y, path, title, labels, S=7, x0=0, x1=140, z0=14, z1=140):
    w, h = (x1 - x0) * S, (z1 - z0) * S
    img = Image.new("RGB", (w, h + 34), (20, 16, 20)); d = ImageDraw.Draw(img)
    yi = y + Y0
    for x in range(x0, x1):
        for z in range(z0, z1):
            a, b, f = PAL[G[x, yi, z]], PAL[G[x, yi + 1, z]], PAL[G[x, yi - 1, z]]
            if a.startswith("STATUE") or b.startswith("STATUE"): c = (235, 40, 235)
            elif "stairs" in a or "stairs" in f: c = (205, 170, 80)
            elif a in ("chest",) : c = (230, 140, 40)
            elif a == "iron_bars" or b == "iron_bars": c = (175, 175, 185)
            elif a in ("air", "cobweb", "iron_chain", "soul_lantern") and b in ("air", "cobweb", "iron_chain", "soul_lantern", "iron_bars"):
                if f == "lava": c = (200, 90, 20)
                elif f in ("air",): c = (20, 16, 20)
                elif f in ("soul_soil", "bone_block"): c = (120, 114, 124)
                elif f == "nether_wart_block": c = (150, 20, 20)
                elif f in ("netherrack", "soul_soil", "basalt", "blackstone", "gravel", "crimson_planks") and (x < 26 or x > 110 or z < 26 or z > 112): c = (70, 40, 40)
                else: c = (120, 114, 124)
            else: c = (52, 46, 56)
            d.rectangle([(x - x0) * S, (z - z0) * S + 34, (x - x0) * S + S - 1, (z - z0) * S + S + 33], fill=c)
    seg = []
    for (x, yy, z) in path:
        if y - 3 <= yy <= y + 6 and x0 <= x < x1 and z0 <= z < z1: seg.append(((x - x0) * S + S / 2, (z - z0) * S + S / 2 + 34))
        else: seg.append(None)
    for i in range(1, len(seg)):
        if seg[i] and seg[i - 1]: d.line([seg[i - 1], seg[i]], fill=(255, 215, 40), width=4)
    d.text((8, 8), title, font=FONT, fill=(240, 230, 220))
    for (x, z, t) in labels:
        X, Z = (x - x0) * S, (z - z0) * S + 34
        d.ellipse([X - 13, Z - 13, X + 13, Z + 13], fill=(200, 30, 30), outline=(255, 255, 255), width=2)
        d.text((X, Z), t, font=FONT, fill=(255, 255, 255), anchor="mm")
    return img
