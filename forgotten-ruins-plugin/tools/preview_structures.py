"""Isometrische Vorschau der Friedhoefe (docs/friedhoefe_vorschau.png).

Aufruf:  python tools/preview_structures.py [--no-canopy]
Zeichnet jeden Block als kleinen Wuerfel (Platten halb, Teppiche flach, Mauern als Pfosten, Pflanzen als Kreuz).
Mit --no-canopy werden Baumkronen ueber Kopfhoehe weggelassen, damit man die Graeber sieht.
"""
import os, sys
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_graveyard as G

COL = {
    "grass_block": (98, 140, 58), "moss_block": (89, 116, 48), "podzol": (106, 76, 40), "coarse_dirt": (119, 85, 59),
    "rooted_dirt": (130, 94, 66), "dirt": (134, 96, 67), "dirt_path": (148, 122, 65), "gravel": (131, 127, 126),
    "soul_soil": (75, 57, 46), "mossy_cobblestone": (110, 118, 94), "cobblestone": (122, 122, 122),
    "stone_bricks": (122, 121, 122), "mossy_stone_bricks": (115, 121, 105), "cracked_stone_bricks": (118, 117, 118),
    "chiseled_stone_bricks": (130, 130, 130), "polished_andesite": (132, 135, 134), "polished_deepslate": (72, 72, 73),
    "deepslate_tiles": (54, 54, 55), "cobbled_deepslate": (77, 77, 80), "tuff_bricks": (98, 102, 95), "polished_tuff": (97, 104, 99),
    "chiseled_tuff": (89, 93, 87), "chiseled_deepslate": (54, 54, 55), "reinforced_deepslate": (80, 82, 78),
    "spruce_planks": (114, 84, 48), "stripped_spruce_log": (115, 89, 52), "dark_oak_log": (60, 46, 26), "dark_oak_wood": (60, 46, 26),
    "oak_log": (109, 85, 50), "spruce_log": (58, 37, 16), "bone_block": (229, 225, 207), "iron_bars": (110, 112, 112),
    "spruce_leaves": (54, 86, 54), "dark_oak_leaves": (62, 98, 32), "oak_leaves": (72, 115, 40), "azalea_leaves": (90, 120, 45),
    "flowering_azalea_leaves": (110, 120, 80), "chest": (150, 105, 40), "barrel": (120, 85, 45), "composter": (110, 80, 40),
    "candle": (225, 215, 180), "lantern": (240, 190, 90), "soul_lantern": (110, 210, 220), "skeleton_skull": (210, 210, 200),
    "moss_carpet": (89, 116, 48), "fern": (80, 120, 50), "short_grass": (100, 145, 60), "tall_grass": (100, 145, 60),
    "large_fern": (80, 120, 50), "dead_bush": (140, 100, 50), "vine": (60, 110, 40), "cobweb": (230, 230, 230),
    "glass_pane": (190, 220, 225), "spruce_door": (100, 75, 45), "spruce_fence": (114, 84, 48), "spruce_trapdoor": (114, 84, 48),
    "brown_mushroom": (150, 110, 80), "sweet_berry_bush": (150, 40, 50), "pumpkin": (210, 130, 30), "hay_block": (200, 170, 50),
    "stripped_spruce_log_": (115, 89, 52), "crafting_table": (130, 95, 55), "cauldron": (70, 70, 70), "red_carpet": (160, 40, 40),
    "spruce_fence_gate": (114, 84, 48), "dark_oak_stairs": (66, 43, 20), "packed_mud": (140, 105, 80), "spruce_stairs": (114, 84, 48), "dark_oak_slab": (66, 43, 20), "wither_rose": (40, 40, 30), "smooth_stone_slab": (160, 160, 160),
}
FLOWERS = {"lily_of_the_valley": (240, 240, 240), "azure_bluet": (220, 230, 240), "oxeye_daisy": (240, 240, 210),
           "allium": (190, 120, 220), "white_tulip": (240, 240, 240), "cornflower": (80, 110, 220), "poppy": (200, 40, 30)}
COL["flowering_azalea_leaves"] = (196, 120, 170)          # 0.48: Bluetenlaub der Obstbaeume rosa
PLANTS = {"sweet_berry_bush", "fern", "short_grass", "tall_grass", "large_fern", "dead_bush", "brown_mushroom", "wither_rose", "vine", "cobweb"} | set(FLOWERS)


def color(n):
    if n in COL: return COL[n]
    if n in FLOWERS: return FLOWERS[n]
    base = n.replace("_slab", "").replace("_stairs", "").replace("_wall", "")
    for k, v in COL.items():
        if base == k or base + "s" == k or base.replace("brick", "bricks") == k: return v
    if "deepslate" in n: return (70, 70, 72)
    if "tuff" in n: return (100, 104, 98)
    if "andesite" in n: return (132, 135, 134)
    if "mossy" in n: return (112, 120, 100)
    if "stone" in n: return (125, 125, 125)
    return (150, 60, 150)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def render(grid, scale=9, no_canopy=False):
    S, H = G.S, G.H
    W = int((S * 2) * scale) + 20
    Hh = int((S + H * 1.25) * scale) + 20
    img = Image.new("RGB", (W, Hh), (205, 205, 205))
    d = ImageDraw.Draw(img)
    ox, oy = W // 2, int(H * 1.25 * scale) + 10

    def proj(x, y, z):
        return (ox + (x - z) * scale, oy + (x + z) * scale * 0.5 - y * scale * 1.25)

    items = []
    for (x, y, z), (n, p, nb) in grid.items():
        n = n.split(":")[1]
        if n == "air": continue
        if no_canopy and n.endswith("leaves") and y > G.F + 3 and 0 < x < S - 1 and 0 < z < S - 1: continue
        items.append((x + z, y, x, z, n, p))
    items.sort(key=lambda t: (t[0], t[1]))
    for (_, y, x, z, n, p) in items:
        c = color(n)
        h, inset = 1.0, 0.0
        if n.endswith("_slab"):
            h = .5
            if p.get("type") == "top": y += .5
        elif n.endswith("carpet"): h = .08
        elif n.endswith("_wall") or n in ("spruce_fence", "iron_bars"): inset = .3
        elif n in ("candle", "lantern", "soul_lantern", "skeleton_skull"): inset, h = .32, .45
        elif n in PLANTS:
            px, py = proj(x + .5, y, z + .5)
            d.line([px, py, px, py - scale * (1.0 if n not in ("short_grass", "fern") else .7)], fill=c, width=max(2, scale // 3))
            continue
        x0, x1, z0, z1 = x + inset, x + 1 - inset, z + inset, z + 1 - inset
        top = [proj(x0, y + h, z0), proj(x1, y + h, z0), proj(x1, y + h, z1), proj(x0, y + h, z1)]
        left = [proj(x0, y, z1), proj(x1, y, z1), proj(x1, y + h, z1), proj(x0, y + h, z1)]
        right = [proj(x1, y, z0), proj(x1, y, z1), proj(x1, y + h, z1), proj(x1, y + h, z0)]
        d.polygon(left, fill=shade(c, .72))
        d.polygon(right, fill=shade(c, .86))
        d.polygon(top, fill=c)
    return img


def main():
    no_canopy = "--no-canopy" in sys.argv
    tiles = []
    for v in range(6):                                  # 0.48: Variante 5 = Obstgarten
        grid, _ = G.build(v)
        tiles.append((v, render(grid, no_canopy=no_canopy)))
    tw, th = tiles[0][1].size
    sheet = Image.new("RGB", (tw * 3, th * 2), (235, 235, 235))
    for i, (v, im) in enumerate(tiles):
        sheet.paste(im, ((i % 3) * tw, (i // 3) * th))
        ImageDraw.Draw(sheet).text(((i % 3) * tw + 8, (i // 3) * th + 6), f"Variante {v}: {G.NAMES[v]}", fill=(20, 20, 20))
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out = os.path.join(root, "docs", "friedhoefe_vorschau" + ("_ohne_kronen" if no_canopy else "") + ".png")
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main()
