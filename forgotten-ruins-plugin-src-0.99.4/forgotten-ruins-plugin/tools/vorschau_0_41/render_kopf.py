"""Vorschau 0.41: zeichnet eine .vol-Datei (NetherHarness) einer Kopfueber-Kirche.

  python render_kopf.py <eingabe.vol> <ausgabe.png> [Titel]

Links: Ansicht von der Seite, schraeg von unten (nur Gebautes, davor der Fels der Decke als Band). Rechts: zwei
senkrechte Schnitte durch die Mitte (entlang x und z) mit Fels, Lava und Luft.
"""
import struct, sys
from PIL import Image, ImageDraw, ImageFont, ImageChops
sys.path.insert(0, __file__.rsplit("/", 1)[0] + "/../vorschau_0_34")
from render import load, color, shade

NATURAL = ("netherrack", "lava", "bedrock", "glowstone", "soul_soil", "soul_sand", "crimson_nylium", "warped_nylium",
           "basalt", "blackstone", "nether_gold_ore", "nether_quartz_ore", "magma_block", "weeping_vines", "weeping_vines_plant",
           "twisting_vines", "twisting_vines_plant", "nether_wart_block", "warped_wart_block", "shroomlight", "crimson_stem",
           "warped_stem", "crimson_roots", "warped_roots", "crimson_fungus", "warped_fungus", "nether_sprouts", "wither_rose")

def main():
    v = load(sys.argv[1]); out = sys.argv[2]; title = sys.argv[3] if len(sys.argv) > 3 else ""
    sx, sz, ids, names = v["sx"], v["sz"], v["ids"], v["names"]
    cols = [color(n) for n in names]
    natural = {i for i, n in enumerate(names) if n in NATURAL}
    air = {i for i, c in enumerate(cols) if c is None}
    at = lambda x, y, z: ids[(x * 128 + y) * sz + z]
    ceil = v["floor"]; r0, r1, r2, r3 = v["rect"]
    cx, cz = (r0 + r2) // 2 - v["x0"], (r1 + r3) // 2 - v["z0"]
    # --- Seitenansicht schraeg von unten: Blick entlang +z, leicht von unten (y nach oben, z verschiebt nach unten/rechts)
    s = 5
    W1 = (sx + sz // 2) * s + 40
    H1 = (128 + sz // 3) * s + 40
    img1 = Image.new("RGB", (W1, H1), (20, 16, 22))
    d1 = ImageDraw.Draw(img1)
    fx0, fx1 = max(0, r0 - v["x0"] - 6), min(sx - 1, r2 - v["x0"] + 6)
    fz0, fz1 = max(0, r1 - v["z0"] - 6), min(sz - 1, r3 - v["z0"] + 6)
    for z in range(sz - 1, -1, -1):                      # von hinten nach vorne
        for x in range(sx):
            for y in range(128):
                i = at(x, y, z)
                if i in air:
                    continue
                inside = fx0 <= x <= fx1 and fz0 <= z <= fz1
                if i in natural:
                    if not (inside and ceil <= y <= ceil + 22):  # nur das Felsband der Decke ueber der Kirche
                        continue
                c = cols[i]
                f = 0.55 + 0.45 * (1 - z / max(1, sz))
                px = 20 + x * s + (sz - z) * s // 2
                py = 20 + (127 - y) * s - (sz - z) * s // 3 + sz * s // 3
                d1.rectangle([px, py, px + s - 1, py + s - 1], fill=shade(c, f))
    # --- Schnitte
    t = 3
    W2 = (sx + sz) * t + 60
    img2 = Image.new("RGB", (W2, 128 * t + 30), (20, 16, 22))
    d2 = ImageDraw.Draw(img2)
    for x in range(sx):
        for y in range(128):
            c = cols[at(x, y, cz)]
            d2.rectangle([10 + x * t, 20 + (127 - y) * t, 10 + x * t + t - 1, 20 + (127 - y) * t + t - 1],
                         fill=(32, 28, 36) if c is None else c)
    off = 30 + sx * t
    for z in range(sz):
        for y in range(128):
            c = cols[at(cx, y, z)]
            d2.rectangle([off + z * t, 20 + (127 - y) * t, off + z * t + t - 1, 20 + (127 - y) * t + t - 1],
                         fill=(32, 28, 36) if c is None else c)
    d2.text((10, 4), "Schnitt entlang x", fill=(220, 220, 220))
    d2.text((off, 4), "Schnitt entlang z", fill=(220, 220, 220))
    bb = ImageChops.difference(img1, Image.new("RGB", img1.size, (20, 16, 22))).getbbox()
    if bb:
        img1 = img1.crop((max(0, bb[0] - 20), max(0, bb[1] - 20), min(img1.width, bb[2] + 20), min(img1.height, bb[3] + 20)))
        W1, H1 = img1.size
    W = W1 + W2 + 10
    H = max(H1, img2.height) + 30
    img = Image.new("RGB", (W, H), (20, 16, 22))
    img.paste(img1, (0, 30))
    img.paste(img2, (W1 + 10, 30))
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 15)
    except OSError:
        font = None
    ImageDraw.Draw(img).text((10, 8), title + f"  (Decke y {ceil})", fill=(235, 235, 235), font=font)
    img.save(out)

if __name__ == "__main__":
    main()
