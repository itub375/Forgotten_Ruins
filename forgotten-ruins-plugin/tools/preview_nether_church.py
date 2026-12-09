"""Vorschau der Nether-Kirche (0.31, NE2): docs/nether_kirche_vorschau.png

Aufruf:  python tools/preview_nether_church.py
Liest die Kirche aus dem Datapack, wendet Verfall und den Nether-Materialsatz an (wie NetherPalette.java, vereinfacht)
und zeichnet sie isometrisch von zwei Seiten, je im Karmesinwald und im Seelensandtal. Unten ein Schnitt durch die
Keller (Erdmantel aus Netherrack).
"""
import os, random
import nbtlib
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NBT = os.path.join(ROOT, "src/main/resources/datapack/data/forgotten_ruins/structure/ruined_chapel.nbt")
G = 19   # Bodenblock

COL = {
    "polished_blackstone_bricks": (48, 42, 50), "cracked_polished_blackstone_bricks": (42, 36, 44),
    "chiseled_polished_blackstone": (56, 50, 60), "polished_blackstone": (58, 52, 62), "blackstone": (40, 34, 42),
    "gilded_blackstone": (120, 90, 40), "polished_blackstone_brick": (48, 42, 50), "nether_bricks": (60, 30, 36),
    "nether_brick": (60, 30, 36), "red_nether_bricks": (110, 14, 18), "red_nether_brick": (110, 14, 18),
    "chiseled_nether_bricks": (70, 34, 40), "smooth_basalt": (72, 72, 78), "polished_basalt": (95, 95, 100),
    "basalt": (80, 80, 86), "netherrack": (110, 50, 50), "crimson_nylium": (140, 30, 30), "warped_nylium": (40, 120, 110),
    "soul_soil": (75, 57, 46), "soul_sand": (85, 65, 52), "gravel": (131, 127, 126), "bone_block": (229, 225, 207),
    "chest": (150, 105, 40), "candle": (225, 215, 180), "black_candle": (40, 40, 40), "cobweb": (230, 230, 230),
    "skeleton_skull": (210, 210, 200), "wither_skeleton_skull": (40, 40, 40), "reinforced_deepslate": (80, 82, 78),
    "nether_wart_block": (120, 20, 20), "warped_wart_block": (30, 130, 120), "crimson_roots": (170, 30, 40),
    "warped_roots": (30, 160, 140), "nether_sprouts": (30, 160, 140), "crimson_fungus": (180, 50, 30),
    "warped_fungus": (30, 150, 130), "wither_rose": (30, 30, 25), "deepslate_bricks": (70, 70, 72),
    "cracked_deepslate_bricks": (64, 64, 66), "deepslate_tiles": (55, 55, 58), "cracked_deepslate_tiles": (50, 50, 53),
    "deepslate_brick": (70, 70, 72), "deepslate_tile": (55, 55, 58), "cobbled_deepslate": (80, 80, 82),
    "polished_deepslate": (72, 72, 74), "chiseled_deepslate": (60, 60, 62), "crimson_planks": (101, 48, 70),
    "crimson": (101, 48, 70), "crimson_stem": (92, 25, 29), "stripped_crimson_stem": (137, 57, 90), "crimson_door": (101, 48, 70),
    "red_stained_glass": (150, 40, 40), "orange_stained_glass": (200, 110, 40), "magenta_stained_glass": (170, 70, 160),
    "yellow_stained_glass": (220, 200, 60), "purple_stained_glass": (120, 50, 160), "red_carpet": (150, 35, 35),
    "chain": (60, 60, 70), "iron_bars": (110, 110, 110), "soul_lantern": (90, 200, 210), "soul_wall_torch": (90, 200, 210),
    "bell": (200, 170, 60), "lightning_rod": (190, 110, 80), "crying_obsidian": (40, 10, 70), "obsidian": (20, 15, 30),
    "nether_quartz_ore": (130, 70, 70), "nether_gold_ore": (140, 90, 50),
}
PLANTS = {"crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "wither_rose", "cobweb", "chain"}
SOIL = {"CRIMSON": "crimson_nylium", "WARPED": "warped_nylium", "SOUL": "soul_soil", "WASTES": "netherrack"}
TITLE = {"CRIMSON": "Karmesinwald", "WARPED": "Wirrwald", "SOUL": "Seelensandtal", "WASTES": "Nether-Wastes"}
DIRECT = {
    "dirt": "netherrack", "coarse_dirt": "netherrack", "rooted_dirt": "netherrack", "mud": "netherrack", "packed_mud": "netherrack",
    "mossy_stone_bricks": "cracked_polished_blackstone_bricks", "cracked_stone_bricks": "cracked_polished_blackstone_bricks",
    "chiseled_stone_bricks": "chiseled_nether_bricks",   # nicht die Sockelmarkierung der Kirche
    "stone": "polished_blackstone", "andesite": "polished_basalt", "polished_andesite": "polished_basalt",
    "smooth_sandstone": "polished_blackstone_bricks", "sandstone": "polished_blackstone_bricks", "mud_bricks": "polished_blackstone_bricks",
    "cut_sandstone": "polished_blackstone", "chiseled_sandstone": "chiseled_nether_bricks", "white_terracotta": "nether_bricks",
    "granite": "nether_bricks", "calcite": "smooth_basalt", "bricks": "red_nether_bricks", "tuff": "blackstone",
}
PRE = [("mossy_stone_brick_", "polished_blackstone_brick_"), ("stone_brick_", "polished_blackstone_brick_"),
       ("mossy_cobblestone_", "blackstone_"), ("cobblestone_", "blackstone_"), ("smooth_sandstone_", "polished_blackstone_brick_"),
       ("sandstone_", "polished_blackstone_"), ("mud_brick_", "polished_blackstone_brick_"), ("brick_", "red_nether_brick_"),
       ("granite_", "nether_brick_"), ("dark_oak_", "crimson_")]
GLASS = [("light_blue", "orange"), ("blue", "red"), ("cyan", "magenta"), ("lime", "yellow")]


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


def convert(n, theme, under):
    if n in ("reinforced_deepslate", "chiseled_polished_blackstone"): return n
    if under and n in ("stone", "andesite", "tuff", "dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol"): return ground(theme)
    if n in ("cobblestone", "mossy_cobblestone"): return "gilded_blackstone" if random.random() < .06 else "blackstone"
    if n == "stone_bricks": return "cracked_polished_blackstone_bricks" if random.random() < .15 else "polished_blackstone_bricks"
    if n == "skeleton_skull": return "wither_skeleton_skull" if random.random() < .3 else n
    if n in ("grass", "short_grass", "fern", "dead_bush"): return plant(theme, False)
    if n == "moss_carpet": return plant(theme, False) if random.random() < .5 else None
    if n == "vine": return None
    if n in ("grass_block", "moss_block", "podzol"): return SOIL[theme]
    if n.endswith("_leaves"):
        if theme == "CRIMSON": return "nether_wart_block"
        if theme == "WARPED": return "warped_wart_block"
        return "nether_wart_block" if random.random() < .4 else None
    if n in DIRECT: return DIRECT[n]
    for a, b in PRE:
        if n.startswith(a): return b + n[len(a):]
    for a, b in GLASS:
        if n.startswith(a + "_stained_glass"): return b + n[len(a):]
    if n == "dark_oak_log": return "crimson_stem"
    if n == "stripped_dark_oak_log": return "stripped_crimson_stem"
    if n == "soul_soil" and theme != "SOUL": return n
    return n


def color(n):
    if n in COL: return COL[n]
    base = n.replace("_slab", "").replace("_stairs", "").replace("_wall", "").replace("_pane", "")
    return COL.get(base, COL.get(base + "s", (150, 60, 150)))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def load():
    f = nbtlib.load(NBT)
    pal = [(str(p["Name"]).split(":")[1], {str(k): str(v) for k, v in p.get("Properties", {}).items()}) for p in f["palette"]]
    cells = []
    for b in f["blocks"]:
        n, props = pal[int(b["state"])]
        if n == "air": continue
        cells.append((tuple(int(v) for v in b["pos"]), n, props))
    return cells, tuple(int(v) for v in f["size"])


def collapse(cells, size, seed):
    """0.32: Turm ueber Schiffhoehe kappen (wie StructureTemplate.collapsed), Rueckgabe Zellen, Schutt, Turm, Richtung."""
    sx, sy, sz = size
    top = {}
    for (x, y, z), n, p in cells: top[(x, z)] = max(top.get((x, z), -1), y)
    tops = sorted(t for t in top.values() if t > G + 3)
    cut = tops[int(0.87 * (len(tops) - 1))]
    tw = [k for k, t in top.items() if t > cut + 2]
    x0, x1 = min(k[0] for k in tw), max(k[0] for k in tw)
    z0, z1 = min(k[1] for k in tw), max(k[1] for k in tw)
    mx, mz = sum(k[0] for k in tw) / len(tw) - (sx - 1) / 2, sum(k[1] for k in tw) / len(tw) - (sz - 1) / 2
    d = (1 if mx >= 0 else -1, 0) if abs(mx) >= abs(mz) else (0, 1 if mz >= 0 else -1)
    r = random.Random(seed)
    jag = {(x, z): r.randrange(5) for x in range(sx) for z in range(sz)}
    keep, fallen = [], []
    for (x, y, z), n, p in cells:
        inside = x0 <= x <= x1 and z0 <= z <= z1
        edge = cut - (jag[(x, z)] if inside else 0)
        if y > edge or inside and y > edge - 3 and r.random() < .25: fallen.append(((x, y, z), n, p))
        else: keep.append(((x, y, z), n, p))
    return keep, fallen, cut, (x0, z0, x1, z1), d


def rubble(grid, fallen, cut, tw, d, theme, seed):
    r = random.Random(seed)
    solids = [n for _, n, p in fallen if not n.endswith(("_stairs", "_slab", "_pane", "_wall")) and n not in
              ("bell", "lightning_rod", "chain", "air", "iron_bars", "soul_wall_torch", "soul_lantern", "cobweb", "candle", "black_candle")
              and "glass" not in n]
    tops = [n for _, n, p in fallen if n.endswith(("_stairs", "_slab"))]
    x0, z0, x1, z1 = tw
    alongx = d[0] != 0
    sign = d[0] if alongx else d[1]
    start = (x1 + 1 if sign > 0 else x0 - 1) if alongx else (z1 + 1 if sign > 0 else z0 - 1)
    a0, a1 = (z0, z1) if alongx else (x0, x1)
    length = max(8, max(c[0][1] for c in fallen) - cut) + 2
    mid, half0 = (a0 + a1) / 2, (a1 - a0) / 2 + 1
    for k in range(length + 1):
        frac = k / length
        half = half0 + frac * 2.5
        for s in range(int(mid - half) - 1, int(mid + half) + 2):
            e = (s - mid) / half
            ef = 1 - e * e
            if ef <= 0: continue
            h = round((3.8 * (1 - frac) + 1.0) * ef + r.gauss(0, .6))
            lx, lz = (start + sign * k, s) if alongx else (s, start + sign * k)
            base = G
            while (lx, base + 1, lz) in grid: base += 1
            for i in range(1, h + 1):
                n = r.choice(tops) if i == h and tops and r.random() < .55 else r.choice(solids)
                m = convert(n, theme, False)
                if m: grid[(lx, base + i, lz)] = (m, {"type": "bottom"})
            if k == length // 2 and abs(s - mid) < 1:
                grid[(lx, base + h + 1, lz)] = ("bell", {})


def build(cells, theme, seed, ymin, broken=False, size=None):
    random.seed(seed)
    grid = {}
    fallen = None
    if broken:
        cells, fallen, cut, tw, d = collapse(cells, size, seed)
    for (x, y, z), n, props in cells:
        if y < ymin: continue
        r = random.random()
        if n == "stone_bricks": n = "mossy_stone_bricks" if r < .25 else "cracked_stone_bricks" if r < .4 else n
        elif n == "deepslate_bricks" and r < .2: n = "cracked_deepslate_bricks"
        elif n == "cobblestone" and r < .3: n = "mossy_cobblestone"
        if props.get("half") == "upper" and n in ("grass", "fern", "tall_grass"): continue
        m = convert(n, theme, y < G)
        if m is None: continue
        grid[(x, y, z)] = (m, props)
    if broken:
        sx, sy, sz = size
        for x in range(sx, sx + 22):                                   # Gelaende neben der Kirche (Schuttseite)
            for z in range(-2, sz + 2):
                grid.setdefault((x, G, z), (SOIL[theme] if random.random() < .8 else "netherrack", {}))
        rubble(grid, fallen, cut, tw, d, theme, seed)
    return grid


def render(grid, size, scale, flip=False, ymin=0, bg=(60, 22, 22)):
    sx, sy, sz = size
    sx += 22 if any(k[0] >= size[0] for k in grid) else 0
    if flip: grid = {(sx - 1 - x, y, sz - 1 - z): v for (x, y, z), v in grid.items()}
    S = sx + sz
    H = sy - ymin + 2
    W = int(S * scale) + 40
    Hh = int((S * .5 + H * 1.25) * scale) + 40
    img = Image.new("RGB", (W, Hh), bg)
    d = ImageDraw.Draw(img)
    ox, oy = 20 + sz * scale, int(H * 1.25 * scale) + 20

    def proj(x, y, z):
        return (ox + (x - z) * scale, oy + (x + z) * scale * .5 - (y - ymin) * scale * 1.25)

    items = sorted(((x + z, y, x, z, n, p) for (x, y, z), (n, p) in grid.items()), key=lambda t: (t[0], t[1]))
    for (_, y, x, z, n, p) in items:
        c = color(n)
        h, inset = 1.0, 0.0
        if n.endswith("_slab"):
            h = .5
            if p.get("type") == "top": y += .5
        elif n.endswith("_wall") or n.endswith("_pane") or n == "iron_bars": inset = .3
        elif n in ("candle", "black_candle", "skeleton_skull", "wither_skeleton_skull", "soul_lantern", "soul_wall_torch"): inset, h = .32, .45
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
            d.ellipse([px - 3, py - 3, px + 3, py + 3], fill=(120, 230, 240))
    return img


def section(cells, size, theme, scale):
    """Schnitt in der Mitte (Bauplan z), von Sueden: Erdmantel, Gruft, Katakomben, Schiff."""
    random.seed(7)
    sx, sy, sz = size
    zc = 19
    img = Image.new("RGB", (sx * scale + 20, sy * scale + 20), (25, 10, 10))
    d = ImageDraw.Draw(img)
    best = {}
    for (x, y, z), n, p in cells:
        if z < zc: continue
        if (x, y) not in best or z < best[(x, y)][0]: best[(x, y)] = (z, n)
    for (x, y), (z, n) in best.items():
        skin = y < G and (y == 0 or x == 0 or x == sx - 1)              # 0.32: Aussenhaut wie Fels
        m = ground(theme) if skin and n not in ("reinforced_deepslate", "air") else convert(n, theme, y < G)
        if m is None: continue
        c = shade(color(m), 1.0 if z == zc else max(.35, 1 - (z - zc) * .05))
        d.rectangle([10 + x * scale, 10 + (sy - 1 - y) * scale, 10 + (x + 1) * scale - 1, 10 + (sy - y) * scale - 1], fill=c)
    return img


def main():
    cells, size = load()
    views = []
    for i, theme in enumerate(("CRIMSON", "SOUL")):
        grid = build(cells, theme, 40 + i, G - 2, True, size)
        views.append((f"Nether-Kirche (0.32, Turm eingestürzt), {TITLE[theme]}, von Südwesten", render(grid, size, 8, False, G - 2)))
        views.append((f"Nether-Kirche (0.32, Turm eingestürzt), {TITLE[theme]}, von Nordosten", render(grid, size, 8, True, G - 2)))
    tw, th = views[0][1].size
    sec = section(collapse(cells, size, 40)[0], size, "CRIMSON", 9)
    sheet = Image.new("RGB", (tw * 2, th * 2 + sec.size[1] + 30), (40, 16, 16))
    dr = ImageDraw.Draw(sheet)
    for i, (t, im) in enumerate(views):
        sheet.paste(im, ((i % 2) * tw, (i // 2) * th))
        dr.text(((i % 2) * tw + 10, (i // 2) * th + 8), t, fill=(240, 220, 200))
    sheet.paste(sec, ((tw * 2 - sec.size[0]) // 2, th * 2 + 25))
    dr.text(((tw * 2 - sec.size[0]) // 2 + 10, th * 2 + 6), "Schnitt: Schiff, Turmstumpf, Gruft und Katakomben (Erdmantel und Außenhaut aus Netherrack)",
            fill=(240, 220, 200))
    out = os.path.join(ROOT, "docs", "nether_kirche_vorschau.png")
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
