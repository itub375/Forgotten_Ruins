"""Vorschau des Nether-Altars (0.30, NE1/NE2) in den vier Biom-Varianten: docs/nether_altar_vorschau.png

Aufruf:  python tools/preview_nether_altar.py
Liest den Altar aus dem Datapack, wendet Verfall und den Nether-Materialsatz an (wie NetherPalette.java, vereinfacht)
und zeichnet ihn isometrisch auf einer Bodenplatte des jeweiligen Biombodens.
"""
import os, random
import nbtlib
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NBT = os.path.join(ROOT, "src/main/resources/datapack/data/forgotten_ruins/structure/forgotten_shrine.nbt")

COL = {
    "polished_blackstone_bricks": (48, 42, 50), "cracked_polished_blackstone_bricks": (42, 36, 44),
    "chiseled_polished_blackstone": (56, 50, 60), "polished_blackstone": (54, 48, 58), "blackstone": (40, 34, 42),
    "gilded_blackstone": (120, 90, 40), "polished_blackstone_brick": (48, 42, 50), "blackstone_wall": (40, 34, 42),
    "netherrack": (110, 50, 50), "crimson_nylium": (140, 30, 30), "warped_nylium": (40, 120, 110), "soul_soil": (75, 57, 46),
    "soul_sand": (85, 65, 52), "gravel": (131, 127, 126), "bone_block": (229, 225, 207), "chest": (150, 105, 40),
    "candle": (225, 215, 180), "cobweb": (230, 230, 230), "skeleton_skull": (210, 210, 200), "wither_skeleton_skull": (40, 40, 40),
    "chiseled_tuff": (89, 93, 87), "reinforced_deepslate": (80, 82, 78), "nether_wart_block": (120, 20, 20),
    "warped_wart_block": (30, 130, 120), "crimson_roots": (170, 30, 40), "warped_roots": (30, 160, 140),
    "nether_sprouts": (30, 160, 140), "crimson_fungus": (180, 50, 30), "warped_fungus": (30, 150, 130), "wither_rose": (30, 30, 25),
    "polished_basalt": (90, 90, 95),
}
PLANTS = {"crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "wither_rose", "cobweb"}
SOIL = {"CRIMSON": "crimson_nylium", "WARPED": "warped_nylium", "SOUL": "soul_soil", "WASTES": "netherrack"}
TITLE = {"CRIMSON": "Karmesinwald", "WARPED": "Wirrwald", "SOUL": "Seelensandtal", "WASTES": "Nether-Wastes"}


def plant(theme, flower):
    r = random.random()
    if theme == "CRIMSON": return "crimson_fungus" if flower else "crimson_roots"
    if theme == "WARPED": return "warped_fungus" if flower else ("warped_roots" if r < .5 else "nether_sprouts")
    if theme == "SOUL": return "wither_rose" if flower else None
    return ("wither_rose" if r < .5 else "crimson_fungus") if flower else ("crimson_roots" if r < .33 else None)


def convert(n, theme):
    if n in ("chiseled_tuff", "reinforced_deepslate", "chest", "candle", "bone_block", "cobweb", "gravel"): return n
    if n in ("cobblestone", "mossy_cobblestone"): return "gilded_blackstone" if random.random() < .06 else "blackstone"
    if n == "stone_bricks": return "cracked_polished_blackstone_bricks" if random.random() < .15 else "polished_blackstone_bricks"
    if n == "skeleton_skull": return "wither_skeleton_skull" if random.random() < .3 else n
    if n in ("grass", "short_grass", "fern"): return plant(theme, False)
    if n == "moss_carpet": return plant(theme, False) if random.random() < .5 else None
    if n in ("grass_block", "moss_block"): return SOIL[theme]
    if n in ("dirt", "coarse_dirt"): return "soul_soil" if theme == "SOUL" else "netherrack"
    if n in ("mossy_stone_bricks", "cracked_stone_bricks"): return "cracked_polished_blackstone_bricks"
    if n == "chiseled_stone_bricks": return "chiseled_polished_blackstone"
    if n == "stone": return "polished_blackstone"
    for a, b in (("mossy_stone_brick_", "polished_blackstone_brick_"), ("stone_brick_", "polished_blackstone_brick_"),
                 ("mossy_cobblestone_", "blackstone_"), ("cobblestone_", "blackstone_")):
        if n.startswith(a): return b + n[len(a):]
    return n


def color(n):
    if n in COL: return COL[n]
    base = n.replace("_slab", "").replace("_stairs", "").replace("_wall", "")
    return COL.get(base, COL.get(base + "s", (150, 60, 150)))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def build(theme, seed):
    random.seed(seed)
    f = nbtlib.load(NBT)
    pal = [(str(p["Name"]).split(":")[1], {str(k): str(v) for k, v in p.get("Properties", {}).items()}) for p in f["palette"]]
    grid = {}
    for b in f["blocks"]:
        n, props = pal[int(b["state"])]
        if n == "air": continue
        # Verfall wie forgotten_shrine_decay
        if n == "stone_bricks":
            r = random.random()
            n = "mossy_stone_bricks" if r < .3 else "cracked_stone_bricks" if r < .5 else n
        elif n == "cobblestone" and random.random() < .5:
            n = "mossy_cobblestone"
        if props.get("half") == "upper": continue
        m = convert(n, theme)
        if m is None: continue
        grid[tuple(int(v) for v in b["pos"])] = (m, props)
    sx, sy, sz = (int(v) for v in f["size"])
    for x in range(-2, sx + 2):                 # Bodenplatte ringsum
        for z in range(-2, sz + 2):
            if (x, 1, z) not in grid and (x, 0, z) not in grid:
                grid[(x, 0, z)] = (SOIL[theme] if random.random() < .8 else "netherrack", {})
    return grid, (sx, sy, sz)


def render(grid, size, scale=11):
    S = max(size[0], size[2]) + 4
    H = size[1] + 2
    W = int(S * 2 * scale) + 20
    Hh = int((S + H * 1.25) * scale) + 20
    img = Image.new("RGB", (W, Hh), (60, 22, 22))
    d = ImageDraw.Draw(img)
    ox, oy = W // 2, int(H * 1.25 * scale) + 10

    def proj(x, y, z):
        return (ox + (x - z) * scale, oy + (x + z) * scale * .5 - y * scale * 1.25)

    items = sorted(((x + z, y, x, z, n, p) for (x, y, z), (n, p) in grid.items()), key=lambda t: (t[0], t[1]))
    for (_, y, x, z, n, p) in items:
        x, z = x + 2, z + 2
        c = color(n)
        h, inset = 1.0, 0.0
        if n.endswith("_slab"):
            h = .5
            if p.get("type") == "top": y += .5
        elif n.endswith("_wall"): inset = .3
        elif n in ("candle", "skeleton_skull", "wither_skeleton_skull"): inset, h = .32, .45
        elif n in PLANTS:
            px, py = proj(x + .5, y, z + .5)
            d.line([px, py, px, py - scale * .8], fill=c, width=max(2, scale // 3))
            continue
        x0, x1, z0, z1 = x + inset, x + 1 - inset, z + inset, z + 1 - inset
        d.polygon([proj(x0, y, z1), proj(x1, y, z1), proj(x1, y + h, z1), proj(x0, y + h, z1)], fill=shade(c, .72))
        d.polygon([proj(x1, y, z0), proj(x1, y, z1), proj(x1, y + h, z1), proj(x1, y + h, z0)], fill=shade(c, .86))
        d.polygon([proj(x0, y + h, z0), proj(x1, y + h, z0), proj(x1, y + h, z1), proj(x0, y + h, z1)], fill=c)
        if n == "candle":
            px, py = proj(x + .5, y + h + .15, z + .5)
            d.ellipse([px - 2, py - 2, px + 2, py + 2], fill=(255, 200, 80))
    return img


def main():
    tiles = []
    for i, theme in enumerate(("CRIMSON", "WARPED", "SOUL", "WASTES")):
        grid, size = build(theme, 30 + i)
        tiles.append((theme, render(grid, size)))
    tw, th = tiles[0][1].size
    sheet = Image.new("RGB", (tw * 2, th * 2), (40, 16, 16))
    for i, (t, im) in enumerate(tiles):
        sheet.paste(im, ((i % 2) * tw, (i // 2) * th))
        ImageDraw.Draw(sheet).text(((i % 2) * tw + 8, (i // 2) * th + 6), f"Nether-Altar: {TITLE[t]}", fill=(240, 220, 200))
    out = os.path.join(ROOT, "docs", "nether_altar_vorschau.png")
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main()
