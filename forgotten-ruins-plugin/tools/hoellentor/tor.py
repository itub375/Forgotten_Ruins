"""Vorschau Höllentor neu (SH26): runde Insel, Schlund Ø9, Heptagramm, 7 Sockel im Kreis.
Zustände: zu (vor dem Ritual), ritual (Stern + Ringriss glühen), offen (Boden eingebrochen, Lavastrudel unten)."""
import math, sys, numpy as np
from PIL import Image, ImageDraw, ImageFont

R_ISL = 21          # Inselradius
R_SOCK = 16.5       # Sockel-Kreis
R_STAR = 12.5       # Sternspitzen
R_HOLE = 4.5        # Schacht unter dem Pentagramm
R_PENT = 8.5        # Pentagramm-Spitzen (Kreis bei 6.5)
DEPTH = 22          # Schachttiefe bis zur Lava
N = 2 * R_ISL + 5
FLOOR = DEPTH + 8   # y der Bodenoberfläche (Block)
NY = FLOOR + 6
C = N // 2

PAL = ["air", "blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "polished_blackstone",
       "red_nether_bricks", "magma_block", "lava", "basalt", "chiseled_polished_blackstone", "STATUE",
       "netherrack", "shroomlight", "soul_lantern", "gilded_blackstone_NO", "polished_blackstone_brick_stairs",
       "nether_bricks", "deepslate_tiles"]
I = {n: i for i, n in enumerate(PAL)}
COL = {"blackstone": (40, 36, 44), "polished_blackstone_bricks": (54, 48, 58), "cracked_polished_blackstone_bricks": (46, 41, 49),
       "polished_blackstone": (62, 56, 66), "red_nether_bricks": (95, 12, 14), "magma_block": (150, 60, 20),
       "lava": (240, 120, 25), "basalt": (80, 80, 86), "chiseled_polished_blackstone": (70, 62, 74), "STATUE": (235, 40, 235),
       "netherrack": (112, 48, 48), "shroomlight": (250, 160, 70), "soul_lantern": (90, 210, 220),
       "polished_blackstone_brick_stairs": (78, 70, 82), "nether_bricks": (48, 24, 30), "deepslate_tiles": (56, 56, 60)}
BRIGHT = {"lava", "magma_block", "netherrack", "STATUE", "shroomlight", "red_nether_bricks", "soul_lantern"}


def h(x, z, s=0):
    v = math.sin(x * 12.9898 + z * 78.233 + s * 37.7) * 43758.5453
    return v - math.floor(v)


def in_star(x, z):
    V = []
    for k in range(10):
        t = 2 * math.pi * k / 10 + math.pi / 2
        rr = R_PENT + .4 if k % 2 == 0 else (R_PENT + .4) * 0.382
        V.append((C + math.cos(t) * rr, C + math.sin(t) * rr))
    inside = False
    for i in range(10):
        (x0, z0), (x1, z1) = V[i], V[(i + 1) % 10]
        if (z0 > z) != (z1 > z) and x < x0 + (z - z0) * (x1 - x0) / (z1 - z0): inside = not inside
    return inside


def build(state):
    G = np.zeros((N, NY, N), np.uint8)
    for x in range(N):
        for z in range(N):
            dx, dz = x - C, z - C
            r = math.hypot(dx, dz)
            if r > R_ISL + 0.5: continue
            # Inselkörper: oben flach, unten kegelig ausgefranst
            under = int((R_ISL - r) * 2.1 + 6 + h(x, z) * 5)
            for y in range(max(0, FLOOR - under), FLOOR + 1):
                b = "blackstone" if h(x, z, y) > .25 else ("basalt" if h(x, z, y + 3) > .4 else "netherrack")
                G[x, y, z] = I[b]
            # Boden
            top = "polished_blackstone_bricks" if h(x, z, 1) > .22 else "cracked_polished_blackstone_bricks"
            if r > R_ISL - 1.2: top = "blackstone"
            G[x, FLOOR, z] = I[top]
    star = "shroomlight" if state == "ritual" else "red_nether_bricks"
    def segd(px, pz, x0, z0, x1, z1):
        vx, vz = x1 - x0, z1 - z0; t = max(0, min(1, ((px - x0) * vx + (pz - z0) * vz) / (vx * vx + vz * vz)))
        return math.hypot(px - x0 - t * vx, pz - z0 - t * vz)
    segs, rings = [], [(C, C, R_PENT + .5)]
    PP = [(C + math.cos(2 * math.pi * k / 5 + math.pi / 2) * R_PENT, C + math.sin(2 * math.pi * k / 5 + math.pi / 2) * R_PENT) for k in range(5)]
    for k in range(5): segs.append((*PP[k], *PP[(k + 2) % 5]))          # umgedrehtes Pentagramm, Spitze Süd
    for k in range(7):
        t = 2 * math.pi * k / 7 - math.pi / 2
        segs.append((C + math.cos(t) * (R_PENT + 1), C + math.sin(t) * (R_PENT + 1), C + math.cos(t) * (R_SOCK - 2.5), C + math.sin(t) * (R_SOCK - 2.5)))
        rings.append((C + math.cos(t) * R_SOCK, C + math.sin(t) * R_SOCK, 2.5))
    for x in range(N):
        for z in range(N):
            on = any(segd(x, z, *sg) < .5 for sg in segs) or any(abs(math.hypot(x - cx, z - cz) - rr) < .5 for cx, cz, rr in rings)
            if on: G[x, FLOOR, z] = I[star]
    # Sockel + Statuen (schauen zur Mitte)
    for k in range(7):
        t = 2 * math.pi * k / 7 - math.pi / 2
        x, z = round(C + math.cos(t) * R_SOCK), round(C + math.sin(t) * R_SOCK)
        for ddx in (-1, 0, 1):
            for ddz in (-1, 0, 1):
                G[x + ddx, FLOOR + 1, z + ddz] = I["polished_blackstone"]
        G[x, FLOOR + 1, z] = I["chiseled_polished_blackstone"]
        if state != "zu" or True:
            G[x, FLOOR + 2, z] = I["STATUE"]; G[x, FLOOR + 3, z] = I["STATUE"]
        # Seelenlaterne außen hinter dem Sockel
        lx, lz = round(C + math.cos(t) * (R_SOCK + 2.5)), round(C + math.sin(t) * (R_SOCK + 2.5))
        G[lx, FLOOR + 1, lz] = I["soul_lantern"]
    # Mitte
    R_IN = R_PENT                                   # alles innerhalb des Kreises
    for x in range(N):
        for z in range(N):
            r = math.hypot(x - C, z - C)
            if state == "ritual" and r < R_IN - .2 and PAL[G[x, FLOOR, z]] != "shroomlight" and h(x, z, 7) > .6:
                G[x, FLOOR, z] = I["magma_block"]
            if state == "offen":
                if r < R_IN - .05: G[x, FLOOR - 1:FLOOR + 1, z] = 0
                for d in range(2, FLOOR - 1):           # Trichter bis Radius 4.5
                    if r < max(R_HOLE, R_IN - .05 - (d - 1) * .55) + (h(x, z, d) - .5) * .6: G[x, FLOOR - d, z] = 0
    if state == "offen":
        # Kessel unten breiter (Ø ~15), Lavastrudel
        for x in range(N):
            for z in range(N):
                r = math.hypot(x - C, z - C)
                rc = 7.5 + h(x, z, 2) * .8
                for y in range(1, 9):
                    if r <= rc - (y - 1) * .35 and y >= 2: G[x, y, z] = 0
                    if r <= rc + 1.5 and G[x, y, z] == 0 and y <= 1: G[x, y, z] = I["basalt"]
                if r <= rc:
                    G[x, 1, z] = I["basalt"]
                    ang = math.atan2(z - C, x - C)
                    arm = (ang * 3 / (2 * math.pi) * 2 + r * .28) % 1     # 3 Spiralarme
                    G[x, 2, z] = I["magma_block"] if arm < .22 else I["lava"]
                    if r < 1.2: G[x, 2, z] = I["magma_block"]
        # zwei Lavafälle von der Schachtwand
        for t in (0.6, 3.6):
            x, z = round(C + math.cos(t) * (R_HOLE + .2)), round(C + math.sin(t) * (R_HOLE + .2))
            for y in range(3, FLOOR - 9): G[x, y, z] = I["lava"]
    return G


def col(n):
    c = COL.get(n, (255, 0, 255))
    if n in BRIGHT: return c
    return tuple(min(255, int(v * 1.75 + 12)) for v in c)


THIN = {"lava", "soul_lantern"}


def iso(G, S=9, cut=False):
    if cut:
        G = G.copy(); G[:, :, C + 1:] = 0
    nx, ny, nz = G.shape
    W = int((nx + nz) * S) + 20; H = int((nx + nz) * S / 2 + ny * S) + 20
    img = Image.new("RGB", (W, H), (30, 14, 12)); d = ImageDraw.Draw(img)
    ox = nz * S + 10; oy = ny * S + 10
    see = np.isin(G, [0] + [I[n] for n in THIN])
    def P(x, y, z): return (ox + (x - z) * S, oy + (x + z) * S / 2 - y * S)
    cells = []
    for x in range(nx):
        for z in range(nz):
            for y in range(ny):
                b = G[x, y, z]
                if not b: continue
                top = y + 1 >= ny or see[x, y + 1, z]; ea = x + 1 >= nx or see[x + 1, y, z]; so = z + 1 >= nz or see[x, y, z + 1]
                if top or ea or so: cells.append((x + z + y, x, y, z, b, top, ea, so))
    cells.sort()
    for _, x, y, z, b, top, ea, so in cells:
        c = col(PAL[b])
        if top: d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=c)
        if ea: d.polygon([P(x + 1, y, z), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x + 1, y + 1, z)], fill=tuple(int(v * .72) for v in c))
        if so: d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=tuple(int(v * .55) for v in c))
    return img.crop(img.getbbox())


def top(G, S=14):
    img = Image.new("RGB", (N * S, N * S), (30, 14, 12)); d = ImageDraw.Draw(img)
    for x in range(N):
        for z in range(N):
            for y in range(NY - 1, -1, -1):
                if G[x, y, z]:
                    c = col(PAL[G[x, y, z]]); f = .55 + .45 * y / NY
                    if PAL[G[x, y, z]] in BRIGHT: f = max(f, .8)
                    d.rectangle([x * S, z * S, x * S + S - 1, z * S + S - 1], fill=tuple(int(v * f) for v in c)); break
    return img


def label(img, t):
    F = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    out = Image.new("RGB", (img.width, img.height + 40), (30, 14, 12)); out.paste(img, (0, 40))
    ImageDraw.Draw(out).text((12, 8), t, font=F, fill=(240, 225, 210)); return out


if __name__ == "__main__":
    zu, ri, of = build("zu"), build("ritual"), build("offen")
    a = label(iso(zu), "1  Vor dem Ritual: Pentagramm, Pfade, Kreise")
    b = label(iso(ri), "2  Ritual: Linien glühen, Fläche im Kreis reißt")
    c = label(iso(of), "3  Offen: alles im Kreis eingebrochen")
    dd = label(iso(of, cut=True), "4  Schnitt: Schacht 22 tief, Lavastrudel unten")
    W = max(a.width, b.width) * 2; Hh = max(a.height, b.height) + max(c.height, dd.height)
    sheet = Image.new("RGB", (a.width + b.width, max(a.height, b.height) + max(c.height, dd.height)), (30, 14, 12))
    sheet.paste(a, (0, 0)); sheet.paste(b, (a.width, 0)); sheet.paste(c, (0, max(a.height, b.height))); sheet.paste(dd, (c.width, max(a.height, b.height)))
    sheet.save("hoellentor_vorschau.png")
    t1, t2 = label(top(zu), "Draufsicht vor dem Ritual"), label(top(of), "Draufsicht offen (Lavastrudel)")
    s2 = Image.new("RGB", (t1.width * 2 + 20, t1.height), (30, 14, 12)); s2.paste(t1, (0, 0)); s2.paste(t2, (t1.width + 20, 0))
    s2.save("hoellentor_draufsicht.png")
