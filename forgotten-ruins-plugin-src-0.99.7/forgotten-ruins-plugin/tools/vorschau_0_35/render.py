"""Vorschau 0.35: zeichnet eine .vol-Datei von OverworldHarness.

  python render.py <eingabe.vol> <ausgabe.png> [Titel]

Oben: Draufsicht (hoechster Block, schattiert nach Hoehe und Hang). Unten: zwei senkrechte Schnitte durch die Mitte
des Ortes (entlang x und entlang z): Boeschung, Mauer, Unterbau, Keller, gefuellte Hoehlen.
"""
import struct, sys
from PIL import Image, ImageDraw


def load(path):
    with open(path, "rb") as f:
        x0, z0, sx, sz, miny, h, floor = struct.unpack(">7i", f.read(28))
        rect = struct.unpack(">4i", f.read(16))
        annex = struct.unpack(">4i", f.read(16))
        n = struct.unpack(">i", f.read(4))[0]
        names = []
        for _ in range(n):
            ln = struct.unpack(">H", f.read(2))[0]
            names.append(f.read(ln).decode("utf-8"))
        data = f.read()
    ids = struct.unpack(">%dH" % (len(data) // 2), data)
    return dict(x0=x0, z0=z0, sx=sx, sz=sz, miny=miny, h=h, floor=floor, rect=rect, annex=annex, names=names, ids=ids)


C = [("air", None), ("cave_air", None), ("water", (50, 90, 200)), ("bedrock", (30, 30, 30)), ("grass_block", (95, 150, 60)),
     ("short_grass", (110, 170, 70)), ("dirt", (120, 85, 55)), ("coarse_dirt", (110, 80, 55)), ("sand", (215, 200, 140)),
     ("gravel", (130, 125, 120)), ("oak_log", (100, 75, 40)), ("oak_leaves", (50, 110, 40)), ("leaves", (50, 110, 40)),
     ("mossy_cobblestone", (95, 115, 85)), ("cobblestone", (115, 115, 115)), ("moss", (80, 120, 50)),
     ("stone_bricks", (150, 150, 150)), ("mossy_stone_bricks", (120, 140, 110)), ("cracked_stone_bricks", (135, 135, 135)),
     ("deepslate", (70, 70, 74)), ("tuff", (105, 105, 95)), ("andesite", (135, 135, 135)), ("stone", (120, 120, 120)),
     ("chest", (150, 105, 40)), ("candle", (230, 220, 190)), ("lantern", (90, 200, 210)), ("torch", (240, 200, 90)),
     ("reinforced", (80, 82, 78)), ("chiseled", (90, 80, 90)), ("bell", (210, 175, 60)), ("glass", (180, 210, 220)),
     ("planks", (160, 125, 75)), ("spruce", (110, 80, 50)), ("dark_oak", (70, 50, 30)), ("snow", (240, 240, 245)),
     ("path", (150, 120, 70)), ("podzol", (100, 70, 40)), ("calcite", (220, 220, 215)), ("skull", (210, 210, 200)),
     ("bone", (225, 220, 205)), ("cobweb", (235, 235, 235)), ("iron_bars", (90, 90, 95)), ("slab", (140, 140, 140)),
     ("stairs", (140, 140, 140)), ("wall", (125, 125, 125)), ("brick", (150, 150, 150))]


def color(name):
    for k, c in C:
        if k == name:
            return c
    for k, c in C:
        if len(k) > 4 and k in name:
            return c
    return (170, 150, 170)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def main():
    v = load(sys.argv[1]); out = sys.argv[2]; title = sys.argv[3] if len(sys.argv) > 3 else ""
    sx, sz, H, miny, ids, names = v["sx"], v["sz"], v["h"], v["miny"], v["ids"], v["names"]
    cols = [color(n) for n in names]

    def at(x, y, z):
        return ids[(x * H + (y - miny)) * sz + z]

    floor = v["floor"]
    top = [[None] * sz for _ in range(sx)]
    for x in range(sx):
        for z in range(sz):
            for y in range(miny + H - 1, miny, -1):
                if cols[at(x, y, z)] is not None:
                    top[x][z] = (y, at(x, y, z))
                    break
    S = 3
    W = sx * S
    secH = 80
    img = Image.new("RGB", (max(W, (sx + sz) * 2 + 20), sz * S + 2 * secH * 2 + 60), (25, 25, 30))
    d = ImageDraw.Draw(img)
    for x in range(sx):
        for z in range(sz):
            t = top[x][z]
            if t is None:
                continue
            y, i = t
            c = cols[i]
            yn = top[x - 1][z - 1][0] if x > 0 and z > 0 and top[x - 1][z - 1] else y
            f = 1.0 + (y - floor) * 0.012 + (y - yn) * 0.08
            d.rectangle([x * S, z * S, x * S + S - 1, z * S + S - 1], fill=shade(c, f))
    for r in (v["rect"], v["annex"]):
        d.rectangle([(r[0] - v["x0"]) * S, (r[1] - v["z0"]) * S, (r[2] - v["x0"] + 1) * S - 1, (r[3] - v["z0"] + 1) * S - 1], outline=(255, 60, 60))
    r = v["rect"]
    cx, cz = (r[0] + r[2]) // 2 - v["x0"], (r[1] + r[3]) // 2 - v["z0"]
    d.line([(0, cz * S + 1), (W, cz * S + 1)], fill=(255, 255, 0))
    d.line([(cx * S + 1, 0), (cx * S + 1, sz * S)], fill=(255, 255, 0))
    base = sz * S + 30
    y0, y1 = floor - secH // 2, floor + secH // 2
    for k, (n, fn) in enumerate([(sx, lambda a, y: at(a, y, cz)), (sz, lambda a, y: at(cx, y, a))]):
        oy = base + k * (2 * secH + 10)
        for a in range(n):
            for y in range(y0, y1):
                c = cols[fn(a, y)]
                if c is None:
                    continue
                py = oy + (y1 - y) * 2
                d.rectangle([a * 2, py, a * 2 + 1, py + 1], fill=c)
        py = oy + (y1 - floor) * 2
        d.line([(0, py), (n * 2, py)], fill=(255, 60, 60))
        d.text((4, oy + 2), "Schnitt entlang " + ("x" if k == 0 else "z") + " (rot: Boden y %d)" % floor, fill=(230, 230, 230))
    d.text((4, sz * S + 8), title, fill=(255, 255, 255))
    img.save(out)


main()
