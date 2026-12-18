"""TP5 Vorschau: verbrannter Riesenbaum fuer die Hoelle (gleicher Algorithmus wie spaeter in Java)."""
import math, sys, random
import numpy as np
sys.path.insert(0, "../hoellentor")
from PIL import Image, ImageDraw, ImageFont

COL = {"wood": (52, 38, 30), "char": (28, 24, 24), "coal": (20, 20, 22), "ember": (200, 70, 20), "fire": (255, 150, 40),
       "black": (40, 36, 44), "magma": (150, 60, 20), "rack": (112, 48, 48), "ash": (90, 86, 84)}
BRIGHT = {"ember", "fire", "magma"}

def tree(seed):
    r = random.Random(seed)
    B = {}
    def put(x, y, z, m, over=True):
        if over or (x, y, z) not in B: B[(x, y, z)] = m
    H = r.randint(14, 22)
    def trunk_mat(y, x, z):
        h = (x * 73 + y * 31 + z * 17 + seed) % 11
        if h == 0: return "ember" if y < H * 0.6 else "coal"
        if h < 3: return "char"
        if h < 5: return "coal"
        return "wood"
    # Stamm: unten 2x2, ab 1/3 Hoehe 1x1, leicht gebogen
    ox = oz = 0.0
    lean = (r.uniform(-0.25, 0.25), r.uniform(-0.25, 0.25))
    tops = []
    for y in range(H):
        ox += lean[0] * (y / H); oz += lean[1] * (y / H)
        cx, cz = int(round(ox)), int(round(oz))
        w = 2 if y < H * 0.4 else 1
        for dx in range(w):
            for dz in range(w):
                put(cx + dx, y, cz + dz, trunk_mat(y, cx + dx, cz + dz))
    tops.append((cx, H - 1, cz))
    # Wurzeln
    for k in range(r.randint(3, 5)):
        a = r.uniform(0, 2 * math.pi); L = r.randint(2, 4)
        for i in range(1, L + 1):
            x, z = int(round(0.5 + math.cos(a) * (i + 0.6))), int(round(0.5 + math.sin(a) * (i + 0.6)))
            put(x, 0 if i < L else -0, z, "char" if i % 2 else "wood")
            if i == 1: put(x, 1, z, "char")
    # Aeste: steigen schraeg auf, verzweigen einmal
    def branch(x, y, z, a, length, rise, depth):
        fx, fy, fz = float(x), float(y), float(z)
        for i in range(length):
            fx += math.cos(a); fz += math.sin(a); fy += rise
            put(int(round(fx)), int(round(fy)), int(round(fz)), trunk_mat(int(fy), int(fx), int(fz)) if depth == 0 else "char")
        end = (int(round(fx)), int(round(fy)), int(round(fz)))
        if depth == 0 and r.random() < 0.8:
            branch(*end, a + r.uniform(-0.9, 0.9), max(2, length // 2), rise + 0.2, 1)
        tops.append(end)
    nb = r.randint(3, 5)
    a0 = r.uniform(0, 2 * math.pi)
    for k in range(nb):
        y = int(H * r.uniform(0.45, 0.85))
        ys = [p for p in B if p[1] == y]
        bx, _, bz = ys[0] if ys else (0, y, 0)
        branch(bx, y, bz, a0 + k * 2 * math.pi / nb + r.uniform(-0.3, 0.3), r.randint(3, 6), r.uniform(0.35, 0.8), 0)
    # Feuer auf den Astenden und der Spitze
    for (x, y, z) in tops:
        if r.random() < 0.85: put(x, y + 1, z, "fire")
    # Glut-/Ascheboden
    for dx in range(-3, 5):
        for dz in range(-3, 5):
            d = math.hypot(dx - 0.5, dz - 0.5)
            if d < 3.6:
                m = "magma" if r.random() < 0.12 else ("black" if r.random() < 0.5 else "ash")
                put(dx, -1, dz, m)
                if r.random() < 0.06: put(dx, 0, dz, "fire", False)
    return B

def iso(B, S=12):
    xs = [p[0] for p in B]; ys = [p[1] for p in B]; zs = [p[2] for p in B]
    W = (max(xs) - min(xs) + max(zs) - min(zs) + 4) * S; Hh = ((max(xs) - min(xs) + max(zs) - min(zs)) * S // 2 + (max(ys) - min(ys) + 4) * S)
    img = Image.new("RGB", (int(W) + 40, int(Hh) + 40), (58, 14, 10)); d = ImageDraw.Draw(img)
    ox = (max(zs) - min(zs) + 2) * S + 20; oy = (max(ys) + 2) * S + 20
    def P(x, y, z): return (ox + (x - min(xs) - (z - min(zs))) * S, oy + (x - min(xs) + z - min(zs)) * S / 2 - y * S)
    for (x, y, z), m in sorted(B.items(), key=lambda kv: kv[0][0] + kv[0][2] + kv[0][1]):
        c = COL[m]
        if m == "fire":
            pts = [P(x + .2, y, z + .5), P(x + .5, y + .9, z + .5), P(x + .8, y, z + .5)]
            d.polygon(pts, fill=(255, 140, 30)); d.polygon([P(x + .35, y, z + .5), P(x + .5, y + .55, z + .5), P(x + .65, y, z + .5)], fill=(255, 230, 120)); continue
        d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=c)
        d.polygon([P(x + 1, y, z), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x + 1, y + 1, z)], fill=tuple(int(v * (.9 if m in BRIGHT else .7)) for v in c))
        d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=tuple(int(v * (.8 if m in BRIGHT else .5)) for v in c))
    return img.crop(img.getbbox())

if __name__ == "__main__":
    ims = [iso(tree(s)) for s in (3, 11, 27)]
    Hh = max(i.height for i in ims); W = sum(i.width for i in ims) + 60
    sheet = Image.new("RGB", (W, Hh + 50), (58, 14, 10)); x = 10
    for i in ims: sheet.paste(i, (x, Hh - i.height + 40)); x += i.width + 20
    F = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    ImageDraw.Draw(sheet).text((12, 8), "Verbrannte Riesenbäume (3 Beispiele, 14–22 hoch)", font=F, fill=(240, 220, 200))
    sheet.save("../../docs/tp5_hoelle_baeume_vorschau.png")
