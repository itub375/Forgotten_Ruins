"""Vorschau des Nether-Klosters (0.33, NE3): docs/nether_kloster_vorschau.png

Aufruf:  python tools/preview_nether_monastery.py
Liest das Kloster aus dem Datapack, wendet Verfall, den Einsturz der Zwiebeltuerme (wie StructureTemplate.towers) und den
Nether-Materialsatz an (wie NetherPalette.java, vereinfacht) und zeichnet es isometrisch von zwei Seiten, je im
Karmesinwald und im Seelensandtal, mit dem Schutt der Tuerme. Unten ein Schnitt durch Labyrinth und Bosshalle
(Erdmantel aus Netherrack, Kellerwaende als Mauerwerk).
"""
import os, random
import nbtlib
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NBT = os.path.join(ROOT, "src/main/resources/datapack/data/forgotten_ruins/structure/forgotten_monastery.nbt")
G = 31          # Bodenblock (floor_y 32 - 1)
PAD = 24        # Gelaende ringsum (fuer den Schutt)

COL = {
    "polished_blackstone_bricks": (48, 42, 50), "cracked_polished_blackstone_bricks": (42, 36, 44),
    "chiseled_polished_blackstone": (56, 50, 60), "polished_blackstone": (58, 52, 62), "blackstone": (40, 34, 42),
    "gilded_blackstone": (120, 90, 40), "polished_blackstone_brick": (48, 42, 50), "nether_bricks": (60, 30, 36),
    "nether_brick": (60, 30, 36), "red_nether_bricks": (110, 14, 18), "red_nether_brick": (110, 14, 18),
    "chiseled_nether_bricks": (70, 34, 40), "smooth_basalt": (72, 72, 78), "polished_basalt": (95, 95, 100),
    "basalt": (80, 80, 86), "netherrack": (110, 50, 50), "crimson_nylium": (140, 30, 30), "warped_nylium": (40, 120, 110),
    "soul_soil": (75, 57, 46), "soul_sand": (85, 65, 52), "gravel": (131, 127, 126), "bone_block": (229, 225, 207),
    "chest": (150, 105, 40), "candle": (225, 215, 180), "white_candle": (225, 215, 180), "cobweb": (230, 230, 230),
    "skeleton_skull": (210, 210, 200), "wither_skeleton_skull": (40, 40, 40), "reinforced_deepslate": (80, 82, 78),
    "nether_wart_block": (120, 20, 20), "warped_wart_block": (30, 130, 120), "crimson_roots": (170, 30, 40),
    "warped_roots": (30, 160, 140), "nether_sprouts": (30, 160, 140), "crimson_fungus": (180, 50, 30),
    "warped_fungus": (30, 150, 130), "wither_rose": (30, 30, 25), "nether_wart": (150, 20, 25),
    "deepslate_bricks": (70, 70, 72), "cracked_deepslate_bricks": (64, 64, 66), "deepslate_tiles": (55, 55, 58),
    "cracked_deepslate_tiles": (50, 50, 53), "deepslate_brick": (70, 70, 72), "deepslate_tile": (55, 55, 58),
    "cobbled_deepslate": (80, 80, 82), "polished_deepslate": (72, 72, 74), "chiseled_deepslate": (60, 60, 62),
    "crimson_planks": (101, 48, 70), "crimson": (101, 48, 70), "crimson_stem": (92, 25, 29),
    "stripped_crimson_stem": (137, 57, 90), "crimson_door": (101, 48, 70), "crimson_fence": (101, 48, 70),
    "warped_planks": (43, 104, 99), "warped": (43, 104, 99), "warped_stem": (58, 58, 77), "stripped_warped_stem": (57, 150, 147),
    "red_stained_glass": (150, 40, 40), "orange_stained_glass": (200, 110, 40), "magenta_stained_glass": (170, 70, 160),
    "yellow_stained_glass": (220, 200, 60), "gray_stained_glass": (70, 70, 70), "glass": (200, 220, 230),
    "red_carpet": (150, 35, 35), "white_carpet": (220, 220, 220), "chain": (60, 60, 70), "iron_bars": (110, 110, 110),
    "soul_lantern": (90, 200, 210), "soul_wall_torch": (90, 200, 210), "bell": (200, 170, 60),
    "lightning_rod": (190, 110, 80), "gold_block": (230, 190, 60), "lava": (230, 100, 20), "orange_terracotta": (160, 83, 37),
    "yellow_terracotta": (186, 133, 35), "red_terracotta": (143, 61, 46), "bookshelf": (110, 80, 50), "lectern": (150, 110, 70),
    "hay_block": (170, 140, 30), "barrel": (120, 90, 55), "end_rod": (240, 235, 220), "white_wool": (230, 230, 230),
    "gray_wool": (70, 70, 74), "red_concrete": (142, 32, 32), "orange_concrete": (224, 97, 0), "potted_crimson_fungus": (160, 80, 60),
    "potted_wither_rose": (60, 50, 40), "nether_quartz_ore": (130, 70, 70), "nether_gold_ore": (140, 90, 50),
    "cauldron": (60, 60, 60), "anvil": (60, 60, 60), "furnace": (100, 100, 100), "smoker": (90, 80, 70),
    "blast_furnace": (90, 90, 95), "brewing_stand": (120, 110, 90), "crafting_table": (130, 90, 60),
    "smithing_table": (60, 60, 70), "flower_pot": (120, 60, 40), "campfire": (90, 70, 50), "soul_campfire": (90, 200, 210),
}
PLANTS = {"crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "wither_rose", "cobweb",
          "chain", "nether_wart", "end_rod"}
SOIL = {"CRIMSON": "crimson_nylium", "WARPED": "warped_nylium", "SOUL": "soul_soil", "WASTES": "netherrack"}
TITLE = {"CRIMSON": "Karmesinwald", "WARPED": "Wirrwald", "SOUL": "Seelensandtal", "WASTES": "Nether-Wastes"}
DIRECT = {
    "dirt": "netherrack", "coarse_dirt": "netherrack", "rooted_dirt": "netherrack", "mud": "netherrack", "packed_mud": "netherrack",
    "farmland": "soul_sand",
    "mossy_stone_bricks": "cracked_polished_blackstone_bricks", "cracked_stone_bricks": "cracked_polished_blackstone_bricks",
    "chiseled_stone_bricks": "chiseled_polished_blackstone", "stone": "polished_blackstone", "smooth_stone": "polished_blackstone",
    "andesite": "polished_basalt", "polished_andesite": "polished_basalt",
    "smooth_sandstone": "polished_blackstone_bricks", "sandstone": "polished_blackstone_bricks", "mud_bricks": "polished_blackstone_bricks",
    "polished_tuff": "polished_blackstone_bricks", "tuff_bricks": "polished_blackstone_bricks",
    "cut_sandstone": "polished_blackstone", "chiseled_sandstone": "chiseled_nether_bricks", "white_terracotta": "nether_bricks",
    "granite": "nether_bricks", "polished_granite": "nether_bricks", "calcite": "smooth_basalt", "bricks": "red_nether_bricks",
    "tuff": "blackstone", "lantern": "soul_lantern", "torch": "soul_torch", "campfire": "soul_campfire",
    # 0.33
    "smooth_quartz": "polished_blackstone", "quartz_block": "polished_blackstone", "chiseled_quartz_block": "chiseled_nether_bricks",
    "quartz_pillar": "polished_basalt", "diorite": "basalt", "polished_diorite": "smooth_basalt",
    "smooth_red_sandstone": "red_nether_bricks", "red_sandstone": "red_nether_bricks", "cut_red_sandstone": "red_nether_bricks",
    "light_blue_terracotta": "orange_terracotta", "cut_copper": "nether_bricks", "exposed_cut_copper": "nether_bricks",
    "weathered_cut_copper": "nether_bricks", "oxidized_cut_copper": "nether_bricks",
}
PRE = [("mossy_stone_brick_", "polished_blackstone_brick_"), ("stone_brick_", "polished_blackstone_brick_"),
       ("mossy_cobblestone_", "blackstone_"), ("cobblestone_", "blackstone_"), ("smooth_stone_", "polished_blackstone_"),
       ("polished_andesite_", "polished_blackstone_"), ("andesite_", "polished_blackstone_"), ("stone_", "polished_blackstone_"),
       ("smooth_sandstone_", "polished_blackstone_brick_"), ("cut_sandstone_", "polished_blackstone_"),
       ("sandstone_", "polished_blackstone_"), ("mud_brick_", "polished_blackstone_brick_"), ("brick_", "red_nether_brick_"),
       ("polished_granite_", "nether_brick_"), ("granite_", "nether_brick_"), ("tuff_brick_", "polished_blackstone_brick_"),
       ("polished_tuff_", "polished_blackstone_"), ("tuff_", "blackstone_"),
       ("smooth_quartz_", "polished_blackstone_"), ("quartz_", "polished_blackstone_"),
       ("polished_diorite_", "polished_blackstone_"), ("diorite_", "blackstone_"),
       ("smooth_red_sandstone_", "red_nether_brick_"), ("cut_red_sandstone_", "red_nether_brick_"),
       ("red_sandstone_", "red_nether_brick_"),
       ("exposed_cut_copper_", "nether_brick_"), ("weathered_cut_copper_", "nether_brick_"),
       ("oxidized_cut_copper_", "nether_brick_"), ("cut_copper_", "nether_brick_")]
GLASS = [("light_blue", "orange"), ("blue", "red"), ("cyan", "magenta"), ("lime", "yellow"), ("green", "red"), ("white", "gray")]
WOODS = ["dark_oak", "pale_oak", "oak", "spruce", "birch", "jungle", "acacia", "mangrove", "cherry"]


def plant(theme, flower):
    r = random.random()
    if theme == "CRIMSON": return "crimson_fungus" if flower else "crimson_roots"
    if theme == "WARPED": return "warped_fungus" if flower else ("warped_roots" if r < .5 else "nether_sprouts")
    if theme == "SOUL": return "wither_rose" if flower else None
    return ("wither_rose" if r < .5 else "crimson_fungus") if flower else ("crimson_roots" if r < .33 else None)


def ground(theme):
    k = random.random()
    if theme == "SOUL": return "netherrack" if k < .55 else "soul_soil" if k < .85 else "basalt"
    return "nether_quartz_ore" if k < .01 else "nether_gold_ore" if k < .02 else "netherrack" if k < .86 else "blackstone" if k < .94 else "basalt"


FLOWERS = {"poppy", "dandelion", "cornflower", "lily_of_the_valley", "oxeye_daisy", "allium", "azalea", "flowering_azalea"}


def convert(n, theme, mantle):
    if n in ("reinforced_deepslate", "chiseled_tuff_bricks"): return n
    if mantle and n in ("stone", "andesite", "tuff", "diorite", "granite", "dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol"):
        return ground(theme)
    if n in ("cobblestone", "mossy_cobblestone"): return "gilded_blackstone" if random.random() < .06 else "blackstone"
    if n == "stone_bricks": return "cracked_polished_blackstone_bricks" if random.random() < .15 else "polished_blackstone_bricks"
    if n == "skeleton_skull": return "wither_skeleton_skull" if random.random() < .3 else n
    if n in ("short_grass", "fern", "tall_grass", "dead_bush"): return plant(theme, False)
    if n == "moss_carpet": return plant(theme, False) if random.random() < .5 else None
    if n in FLOWERS: return plant(theme, True)
    if n in ("wheat", "carrots", "potatoes", "beetroots"): return "nether_wart"
    if n == "water": return "lava"
    if n.startswith("potted_"): return {"CRIMSON": "potted_crimson_fungus", "SOUL": "potted_wither_rose"}.get(theme, "potted_crimson_fungus")
    if n in ("vine", "glow_lichen"): return None
    if n in ("grass_block", "moss_block", "podzol", "mycelium"): return SOIL[theme]
    if n.endswith("_leaves"):
        if theme == "CRIMSON": return "nether_wart_block"
        if theme == "WARPED": return "warped_wart_block"
        return "nether_wart_block" if random.random() < .4 else None
    if n in DIRECT: return DIRECT[n]
    for a, b in PRE:
        if n.startswith(a): return b + n[len(a):]
    if "stained_glass" in n or n.endswith("_concrete") or n.endswith("_wool"):
        for a, b in GLASS:
            if n.startswith(a + "_"): return b + n[len(a):]
        return n
    wood = "warped" if theme == "WARPED" else "crimson"
    for w in WOODS:
        if n == w + "_log": return wood + "_stem"
        if n == "stripped_" + w + "_log": return "stripped_" + wood + "_stem"
        if n.startswith(w + "_"): return wood + n[len(w):]
    return n


def color(n):
    if n in COL: return COL[n]
    base = n.replace("_slab", "").replace("_stairs", "").replace("_wall", "").replace("_pane", "").replace("_fence", "") \
        .replace("_trapdoor", "").replace("_door", "")
    return COL.get(base, COL.get(base + "s", (150, 60, 150)))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def load():
    f = nbtlib.load(NBT)
    pal = [(str(p["Name"]).split(":")[1], {str(k): str(v) for k, v in p.get("Properties", {}).items()}) for p in f["palette"]]
    cells, air = [], set()
    for b in f["blocks"]:
        n, props = pal[int(b["state"])]
        pos = tuple(int(v) for v in b["pos"])
        if n == "air":
            air.add(pos)
            continue
        cells.append((pos, n, props))
    return cells, air, tuple(int(v) for v in f["size"])


def without_template_trees(cells):
    """Wie StructureTemplate.removeTemplateTree: Staemme und ihre Kronen im Bauplan entfallen."""
    trunks = [c[0] for c in cells if (c[1].endswith("_log") or c[1].endswith("_wood")) and not c[1].startswith("stripped_")]
    out = []
    for (x, y, z), n, p in cells:
        if (n.endswith("_log") or n.endswith("_wood")) and not n.startswith("stripped_"): continue
        if n.endswith("_leaves") and any(abs(t[0] - x) <= 4 and abs(t[2] - z) <= 4 and -2 <= y - t[1] <= 4 for t in trunks): continue
        out.append(((x, y, z), n, p))
    return out


def groups(top, above):
    hi = {k for k, v in top.items() if v > above}
    seen, out = set(), []
    for k in hi:
        if k in seen: continue
        st, comp = [k], []
        seen.add(k)
        while st:
            c = st.pop()
            comp.append(c)
            for d in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nb = (c[0] + d[0], c[1] + d[1])
                if nb in hi and nb not in seen:
                    seen.add(nb)
                    st.append(nb)
        out.append(comp)
    return out


def towers(cells, size, seed):
    """Wie StructureTemplate.towers (0.33)."""
    sx, sy, sz = size
    top = {}
    for (x, y, z), n, p in cells: top[(x, z)] = max(top.get((x, z), -1), y)
    tops = sorted(t for t in top.values() if t > G + 3)
    cut = tops[int(0.87 * (len(tops) - 1))]
    gs = groups(top, cut + 2)
    while cut < max(top.values()) and max(len(g) for g in gs) > 160:
        cut += 1
        gs = groups(top, cut + 2)
    boxes = []
    for g in gs:
        if len(g) < 9: continue
        x0, x1 = min(p[0] for p in g), max(p[0] for p in g)
        z0, z1 = min(p[1] for p in g), max(p[1] for p in g)
        w, d = x1 - x0 + 1, z1 - z0 + 1
        if max(w, d) > 2.5 * min(w, d): continue
        boxes.append((x0, z0, x1, z1))
    r = random.Random(seed)
    jag = {(x, z): r.randrange(5) for x in range(sx) for z in range(sz)}
    keep, fallen = [], [[] for _ in boxes]
    for (x, y, z), n, p in cells:
        k = next((i for i, b in enumerate(boxes) if b[0] <= x <= b[2] and b[1] <= z <= b[3]), -1)
        if k < 0:
            keep.append(((x, y, z), n, p))
            continue
        edge = cut - jag[(x, z)]
        if y > edge or y > edge - 3 and r.random() < .25: fallen[k].append(((x, y, z), n, p))
        else: keep.append(((x, y, z), n, p))
    out = []
    for b, f in zip(boxes, fallen):
        if not f: continue
        length = max(8, max(c[0][1] for c in f) - cut) + 2
        out.append((b, fall_dir(top, b, length, size), cut, f))
    return keep, out


def fall_dir(top, b, length, size):
    sx, sy, sz = size
    cx, cz = (b[0] + b[2]) / 2 - (sx - 1) / 2, (b[1] + b[3]) / 2 - (sz - 1) / 2
    best, bs = None, None
    for d in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        alongx = d[0] != 0
        start = (b[2] + 1 if d[0] > 0 else b[0] - 1) if alongx else (b[3] + 1 if d[1] > 0 else b[1] - 1)
        a0, a1 = (b[1], b[3]) if alongx else (b[0], b[2])
        blocked = 0
        for k in range(length):
            for s in range(a0 - 1, a1 + 2):
                lx, lz = (start + (k if d[0] > 0 else -k), s) if alongx else (s, start + (k if d[1] > 0 else -k))
                if top.get((lx, lz), -1) > G + 1: blocked += 1
        score = blocked - 0.001 * (d[0] * cx + d[1] * cz)
        if bs is None or score < bs: best, bs = d, score
    return best


def rubble(grid, tw_list, theme, seed):
    r = random.Random(seed)
    allf = [c for t in tw_list for c in t[3]]
    solids = [n for _, n, p in allf if not n.endswith(("_stairs", "_slab", "_pane", "_wall", "_fence")) and n not in
              ("bell", "lightning_rod", "chain", "iron_bars", "soul_wall_torch", "soul_lantern", "lantern", "cobweb", "white_candle", "end_rod")
              and "glass" not in n]
    tops = [n for _, n, p in allf if n.endswith(("_stairs", "_slab"))]
    for (x0, z0, x1, z1), d, cut, fallen in tw_list:
        alongx = d[0] != 0
        sign = d[0] if alongx else d[1]
        start = (x1 + 1 if sign > 0 else x0 - 1) if alongx else (z1 + 1 if sign > 0 else z0 - 1)
        a0, a1 = (z0, z1) if alongx else (x0, x1)
        length = max(8, max(c[0][1] for c in fallen) - cut) + 2
        bell = any(n == "bell" for _, n, p in fallen)
        mid, half0 = (a0 + a1) / 2, (a1 - a0) / 2 + 1
        for k in range(length + 1):
            frac = k / length
            half = half0 + frac * 2.5
            for s in range(int(mid - half) - 1, int(mid + half) + 2):
                e = (s - mid) / half
                ef = 1 - e * e
                if ef <= 0: continue
                h = round((3.8 * (1 - frac) + 1.0) * ef + r.gauss(0, .6))
                if h <= 0: continue
                lx, lz = (start + sign * k, s) if alongx else (s, start + sign * k)
                base = G
                while (lx, base + 1, lz) in grid and base < G + 10: base += 1
                for i in range(1, h + 1):
                    if (lx, base + i, lz) in grid: break
                    n = r.choice(tops) if i == h and tops and r.random() < .55 else r.choice(solids)
                    m = convert(n, theme, False)
                    if m: grid[(lx, base + i, lz)] = (m, {"type": "bottom"})
                if bell and k == length // 2 and abs(s - mid) < 1:
                    grid[(lx, base + h + 1, lz)] = ("bell", {})


def build(cells, air, size, theme, seed):
    random.seed(seed)
    sx, sy, sz = size
    keep, tw = towers(cells, size, seed)
    grid = {}
    for (x, y, z), n, props in keep:
        if y < G - 1: continue
        r = random.random()
        if n == "stone_bricks": n = "mossy_stone_bricks" if r < .2 else "cracked_stone_bricks" if r < .32 else n
        elif n == "cobblestone" and r < .3: n = "mossy_cobblestone"
        if props.get("half") == "upper" and n in ("short_grass", "fern", "tall_grass"): continue
        m = convert(n, theme, False)
        if m is None: continue
        grid[(x, y, z)] = (m, props)
    for x in range(-PAD, sx + PAD):                                       # Nether-Boden ringsum
        for z in range(-PAD, sz + PAD):
            if 0 <= x < sx and 0 <= z < sz: continue
            grid[(x, G, z)] = (SOIL[theme] if random.random() < .8 else "netherrack", {})
    rubble(grid, tw, theme, seed)
    return grid, tw


def render(grid, size, scale, flip=False, ymin=G):
    sx, sy, sz = size
    X0, Z0 = -PAD, -PAD
    W_, D_ = sx + 2 * PAD, sz + 2 * PAD
    g = {}
    for (x, y, z), v in grid.items():
        lx, lz = x - X0, z - Z0
        if flip: lx, lz = W_ - 1 - lx, D_ - 1 - lz
        g[(lx, y, lz)] = v
    S = W_ + D_
    H = sy - ymin + 2
    W = int(S * scale) + 40
    Hh = int((S * .5 + H * 1.25) * scale) + 40
    img = Image.new("RGB", (W, Hh), (60, 22, 22))
    d = ImageDraw.Draw(img)
    ox, oy = 20 + D_ * scale, int(H * 1.25 * scale) + 20

    def proj(x, y, z):
        return (ox + (x - z) * scale, oy + (x + z) * scale * .5 - (y - ymin) * scale * 1.25)

    items = sorted(((x + z, y, x, z, n, p) for (x, y, z), (n, p) in g.items()), key=lambda t: (t[0], t[1]))
    for (_, y, x, z, n, p) in items:
        c = color(n)
        h, inset = 1.0, 0.0
        if n.endswith("_slab"):
            h = .5
            if p.get("type") == "top": y += .5
        elif n.endswith(("_wall", "_pane", "_fence")) or n == "iron_bars": inset = .3
        elif n in ("white_candle", "skeleton_skull", "wither_skeleton_skull", "soul_lantern", "soul_wall_torch", "bell"): inset, h = .3, .5
        elif n in PLANTS:
            px, py = proj(x + .5, y, z + .5)
            d.line([px, py, px, py - scale * .8], fill=c, width=max(1, scale // 3))
            continue
        x0, x1, z0, z1 = x + inset, x + 1 - inset, z + inset, z + 1 - inset
        d.polygon([proj(x0, y, z1), proj(x1, y, z1), proj(x1, y + h, z1), proj(x0, y + h, z1)], fill=shade(c, .70))
        d.polygon([proj(x1, y, z0), proj(x1, y, z1), proj(x1, y + h, z1), proj(x1, y + h, z0)], fill=shade(c, .85))
        d.polygon([proj(x0, y + h, z0), proj(x1, y + h, z0), proj(x1, y + h, z1), proj(x0, y + h, z1)], fill=c)
        if n in ("soul_lantern", "soul_wall_torch"):
            px, py = proj(x + .5, y + h, z + .5)
            d.ellipse([px - 2, py - 2, px + 2, py + 2], fill=(120, 230, 240))
    return img


def section(cells, air, size, theme, scale, zc):
    """Schnitt bei Bauplan z = zc, von Sueden: Labyrinth, Bosshalle, Erdmantel; Waende an Luft bleiben Mauerwerk."""
    random.seed(7)
    sx, sy, sz = size
    img = Image.new("RGB", (sx * scale + 20, sy * scale + 20), (25, 10, 10))
    d = ImageDraw.Draw(img)
    best = {}
    for (x, y, z), n, p in cells:
        if z < zc: continue
        if (x, y) not in best or z < best[(x, y)][0]: best[(x, y)] = (z, n)
    for (x, y), (z, n) in best.items():
        under = y < G
        skin = under and (y == 0 or x == 0 or x == sx - 1 or z == 0 or z == sz - 1)
        exposed = any((x + a, y + b, z + c) in air for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        if skin and n not in ("reinforced_deepslate", "chiseled_tuff_bricks"): m = ground(theme)
        else: m = convert(n, theme, under and not exposed)
        if m is None: continue
        c = shade(color(m), 1.0 if z == zc else max(.35, 1 - (z - zc) * .05))
        d.rectangle([10 + x * scale, 10 + (sy - 1 - y) * scale, 10 + (x + 1) * scale - 1, 10 + (sy - y) * scale - 1], fill=c)
    return img


def main():
    cells, air, size = load()
    cells = without_template_trees(cells)
    views = []
    for i, theme in enumerate(("CRIMSON", "SOUL")):
        grid, tw = build(cells, air, size, theme, 40 + i)
        if i == 0:
            for b, d, cut, f in tw:
                print("Turm", b, "fällt nach", d, "Bruchkante y", cut, "Blöcke", len(f))
        views.append((f"Nether-Kloster (0.33, Zwiebeltürme eingestürzt), {TITLE[theme]}, von Südwesten", render(grid, size, 4, False)))
        views.append((f"Nether-Kloster (0.33), {TITLE[theme]}, von Nordosten", render(grid, size, 4, True)))
    tw_, th = views[0][1].size
    sec = section(cells, air, size, "CRIMSON", 7, 74)
    sheet = Image.new("RGB", (tw_ * 2, th * 2 + sec.size[1] + 30), (40, 16, 16))
    dr = ImageDraw.Draw(sheet)
    for i, (t, im) in enumerate(views):
        sheet.paste(im, ((i % 2) * tw_, (i // 2) * th))
        dr.text(((i % 2) * tw_ + 10, (i // 2) * th + 8), t, fill=(240, 220, 200))
    sheet.paste(sec, ((tw_ * 2 - sec.size[0]) // 2, th * 2 + 25))
    dr.text(((tw_ * 2 - sec.size[0]) // 2 + 10, th * 2 + 6),
            "Schnitt durch Lavabrunnen, Labyrinth (Ebene 1 und 2) und Bosshalle: Kellerwände Mauerwerk, Erdmantel und Außenhaut Netherrack",
            fill=(240, 220, 200))
    out = os.path.join(ROOT, "docs", "nether_kloster_vorschau.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
