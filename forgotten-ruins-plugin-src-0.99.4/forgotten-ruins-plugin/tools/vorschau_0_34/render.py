"""Vorschau 0.34: zeichnet eine .vol-Datei von NetherHarness.

  python render.py <eingabe.vol> <ausgabe.png> [Titel]

Oben: Blick schraeg von oben (Hoehlendecke ab Gewoelbe weggelassen). Unten: zwei senkrechte Schnitte durch die Mitte
(entlang x und entlang z), damit man sieht, wie der Ort im Fels sitzt (Felssockel, Keller, Lava, Gewoelbe).
"""
import struct, sys
from PIL import Image, ImageDraw

def load(path):
    with open(path, "rb") as f:
        x0, z0, sx, sz, floor, r0, r1, r2, r3, n = struct.unpack(">10i", f.read(40))
        names = []
        for _ in range(n):
            ln = struct.unpack(">H", f.read(2))[0]
            names.append(f.read(ln).decode("utf-8"))
        data = f.read()
    ids = struct.unpack(">%dH" % (len(data) // 2), data)
    return dict(x0=x0, z0=z0, sx=sx, sz=sz, floor=floor, rect=(r0, r1, r2, r3), names=names, ids=ids)

C = [("air", None), ("cave_air", None), ("lava", (230, 110, 20)), ("bedrock", (40, 40, 40)),
     ("netherrack", (110, 45, 45)), ("crimson_nylium", (150, 25, 30)), ("warped_nylium", (30, 120, 110)),
     ("soul_soil", (80, 60, 48)), ("soul_sand", (90, 70, 55)), ("glowstone", (240, 210, 120)),
     ("basalt", (78, 78, 84)), ("blackstone", (42, 36, 44)), ("nether_gold_ore", (150, 95, 50)), ("quartz_ore", (140, 80, 80)),
     ("red_nether", (115, 15, 20)), ("nether_brick", (60, 30, 36)), ("polished_blackstone", (58, 52, 62)),
     ("deepslate", (70, 70, 74)), ("tuff", (90, 90, 85)), ("glass", (200, 120, 60)), ("crimson", (120, 45, 70)),
     ("warped", (40, 110, 100)), ("wart", (120, 20, 20)), ("candle", (230, 220, 190)), ("chest", (150, 105, 40)),
     ("lantern", (90, 200, 210)), ("torch", (90, 200, 210)), ("bone", (225, 220, 205)), ("skull", (210, 210, 200)),
     ("cobweb", (235, 235, 235)), ("reinforced", (80, 82, 78)), ("chiseled", (70, 60, 70)), ("bell", (210, 175, 60)),
     ("orange", (210, 110, 40)), ("gray", (110, 110, 110)), ("magenta", (170, 70, 160)), ("terracotta", (150, 70, 50)),
     ("roots", (170, 40, 50)), ("fungus", (190, 60, 30)), ("rose", (30, 30, 25)), ("sprouts", (30, 160, 140)),
     ("smooth_basalt", (72, 72, 78)), ("stone", (120, 120, 120))]

def color(name):
    for k, c in C:
        if k == name or (len(k) > 4 and k in name):
            return c
    return (150, 140, 150)

def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)

def main():
    v = load(sys.argv[1]); out = sys.argv[2]; title = sys.argv[3] if len(sys.argv) > 3 else ""
    sx, sz, ids, names = v["sx"], v["sz"], v["ids"], v["names"]
    cols = [color(n) for n in names]
    natural = {names.index(n) for n in names if n in ("netherrack", "lava", "bedrock", "glowstone", "soul_soil", "soul_sand",
                                                       "crimson_nylium", "warped_nylium", "basalt", "blackstone", "nether_gold_ore",
                                                       "nether_quartz_ore")}
    def at(x, y, z):
        return ids[(x * 128 + y) * sz + z]
    floor = v["floor"]; r0, r1, r2, r3 = v["rect"]
    cx, cz = (r0 + r2) // 2 - v["x0"], (r1 + r3) // 2 - v["z0"]
    # Hoehe, ab der die Hoehlendecke weggelassen wird: hoechster nicht-natuerlicher Block + 3
    cut = floor + 8
    for x in range(max(0, r0 - v["x0"]), min(sx, r2 - v["x0"] + 1)):
        for z in range(max(0, r1 - v["z0"]), min(sz, r3 - v["z0"] + 1)):
            for y in range(127, floor, -1):
                i = at(x, y, z)
                if cols[i] is not None and i not in natural:
                    cut = max(cut, y + 3); break
    s = 4
    W = (sx + sz) * s + 40
    H1 = (sx + sz) * s // 2 + (cut - floor + 40) * s + 40
    sec = 3
    H2 = 128 * sec + 30
    img = Image.new("RGB", (max(W, (sx + sz) * sec + 60), H1 + H2 + 40), (20, 16, 22))
    d = ImageDraw.Draw(img)
    # schraeg von oben: Malerverfahren (hinten nach vorne, unten nach oben)
    ox, oy = sz * s + 20, (cut + 10) * s - (floor - 30) * s + 20
    ylo = max(0, floor - 40)
    for x in range(sx):
        for z in range(sz):
            for y in range(ylo, min(cut, 127) + 1):
                i = at(x, y, z)
                c = cols[i]
                if c is None:
                    continue
                if y < 127 and cols[at(x, y + 1, z)] is not None and x + 1 < sx and z + 1 < sz \
                        and cols[at(x + 1, y, z)] is not None and cols[at(x, y, z + 1)] is not None:
                    continue
                px = ox + (x - z) * s
                py = oy + (x + z) * s // 2 - (y - ylo) * s
                d.polygon([(px, py), (px + s, py + s // 2), (px, py + s), (px - s, py + s // 2)], fill=shade(c, 1.1))
                d.polygon([(px - s, py + s // 2), (px, py + s), (px, py + 2 * s), (px - s, py + s + s // 2)], fill=shade(c, 0.75))
                d.polygon([(px, py + s), (px + s, py + s // 2), (px + s, py + s + s // 2), (px, py + 2 * s)], fill=shade(c, 0.55))
    d.text((10, 6), title + f"  (Boden y {floor}, Decke ab y {cut} weggelassen)", fill=(230, 230, 230))
    # Schnitte
    y0 = H1 + 30
    d.text((10, y0 - 18), f"Schnitt entlang x (z = {cz + v['z0']})", fill=(220, 220, 220))
    for x in range(sx):
        for y in range(128):
            c = cols[at(x, y, cz)]
            if c is not None:
                d.rectangle([10 + x * sec, y0 + (127 - y) * sec, 10 + x * sec + sec - 1, y0 + (127 - y) * sec + sec - 1], fill=c)
    x2 = 10 + sx * sec + 30
    d.text((x2, y0 - 18), f"Schnitt entlang z (x = {cx + v['x0']})", fill=(220, 220, 220))
    for z in range(sz):
        for y in range(128):
            c = cols[at(cx, y, z)]
            if c is not None:
                d.rectangle([x2 + z * sec, y0 + (127 - y) * sec, x2 + z * sec + sec - 1, y0 + (127 - y) * sec + sec - 1], fill=c)
    for xx, w in ((10, sx), (x2, sz)):
        for yy in (floor, 121, 6):
            d.line([xx, y0 + (127 - yy) * sec, xx + w * sec, y0 + (127 - yy) * sec], fill=(90, 200, 90) if yy == floor else (200, 60, 60))
    img.save(out)

main()
