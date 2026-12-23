"""Himmelsportal-Textur (Wunsch Patrick 10.12.2026, Referenz: Treppe in den Wolken zum Licht).

Zwei animierte Texturen in Form des Spitzbogens (5 breit, 10 hoch, oben spitz):
  - portal/himmelstor     : Himmelstor in der Oberwelt – eine Treppe fuehrt hinter dem Tor nach oben ins Licht
  - portal/himmelsabstieg : Rueckkehrportal im Himmel – eine Treppe fuehrt nach unten, tief unten die Welt
Beide: Himmel mit Verlauf, Sonne mit drehenden Lichtstrahlen, Wolkenbaenke links und rechts, die langsam ziehen,
Stufen, die langsam zum Licht (bzw. in die Tiefe) wandern, ein paar funkelnde Lichtpunkte. Alles nahtlos in Schleife.

Aufruf: python tools/gen_himmelsportal.py [--preview ordner]   (schreibt nach resourcepack/, Vorschau nach docs/)
"""
import json, math, os, sys
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "resourcepack", "assets", "forgotten_ruins")
PPB = 16               # Pixel je Block (wie normale Bloecke; 0.96: Minecraft-Stil)
CANVAS = 11            # Flaeche 11 x 11 Bloecke: dx -5..5, dy 0..10 (Oeffnung 5 x 10 in der Mitte)
FRAMES = 40
FRAMETIME = 4          # Ticks je Bild -> 8 s je Schleife

ARCH = ({(dx, dy) for dy in range(7) for dx in range(-2, 3)}
        | {(dx, dy) for dy in (7, 8) for dx in range(-1, 2)} | {(0, 9)})

rng = np.random.default_rng(777)


# --------------------------------------------------------------------------------------------- Rauschen (periodisch)
def _grid(px, py):
    return rng.random((py, px))


def _vnoise(g, X, Y):
    py, px = g.shape
    x0 = np.floor(X).astype(int); y0 = np.floor(Y).astype(int)
    fx = X - x0; fy = Y - y0
    fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
    a = g[y0 % py, x0 % px]; b = g[y0 % py, (x0 + 1) % px]; c = g[(y0 + 1) % py, x0 % px]; d = g[(y0 + 1) % py, (x0 + 1) % px]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


OCT = [(_grid(4 * 2 ** i, 8 * 2 ** i), 2 ** i, 0.55 ** i) for i in range(5)]


def fbm(X, Y):
    """X periodisch mit 4, Y periodisch mit 8."""
    s = 0; n = 0
    for g, f, a in OCT:
        s = s + a * _vnoise(g, X * f, Y * f); n += a
    return s / n


def lerp(a, b, t):
    t = np.clip(t, 0, 1)[..., None]
    return np.asarray(a, float) * (1 - t) + np.asarray(b, float) * t


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


# --------------------------------------------------------------------------------------------- ein Bild
def frame(t, down):
    """t in [0,1): Zeit in der Schleife. down: Treppe nach unten (Rueckkehrportal im Himmel)."""
    S = CANVAS * PPB
    y, x = np.mgrid[0:S, 0:S].astype(float)
    bx = np.floor(x / PPB) - 5; by = np.floor((S - 1 - y) / PPB)
    inside = np.zeros((S, S), bool)
    for dx, dy in ARCH:
        inside |= (bx == dx) & (by == dy)
    cx = S / 2                                   # Mitte der Oeffnung
    top = S - 10 * PPB                           # Oberkante der Oeffnung (Spitze)
    H = S - top                                  # Hoehe der Oeffnung in Pixeln
    u = (x - cx) / (2.5 * PPB)                   # -1..1 ueber die Breite der Oeffnung
    v = (y - top) / H                            # 0 oben .. 1 unten

    # Sonne, Horizont, Fluchtpunkt der Treppe
    if not down:
        sy, vy, hz = 0.30, 0.355, None           # Aufstieg: Treppe laeuft zur Sonne hinauf
    else:
        sy, vy, hz = 0.17, 0.70, 0.44            # Abstieg: Horizont auf Augenhoehe, Treppe faellt darunter weg
    dxs = u * 0.5; dys = v - sy
    r = np.sqrt(dxs ** 2 + (dys * 0.9) ** 2)
    ang = np.arctan2(dys, dxs)

    # Himmel
    sky = lerp((40, 98, 210), (150, 205, 255), smooth(0.0, 0.5 if not down else 0.42, v))
    glow = np.exp(-(r / 0.15) ** 2)
    halo = np.exp(-(r / 0.40) ** 2)
    sky = lerp(sky, (255, 250, 225), halo * 0.55)
    n = 14                                       # Strahlen drehen je Schleife genau um einen Strahlabstand
    ray = 0.5 + 0.5 * np.cos(n * ang + 2 * math.pi * t)
    ray2 = 0.5 + 0.5 * np.cos(9 * ang - 2 * math.pi * t + 1.3)
    rays = (ray ** 6 * 0.75 + ray2 ** 8 * 0.45) * np.exp(-r / 0.55) * smooth(0.04, 0.12, r)
    sky = lerp(sky, (255, 248, 210), np.clip(rays, 0, 1) * 0.65)
    sky = lerp(sky, (255, 255, 246), glow)
    img = sky

    # Abstieg: tief unten die Welt (Wiesen, Waelder, ein Fluss) im Dunst unter dem Horizont
    if down:
        below = v > hz
        d = np.clip(v - hz, 1e-3, None)
        gx = u / d * 0.08                         # Bodenkoordinaten in Perspektive
        gz = 0.06 / d
        f = fbm((gx * 0.9) % 4, (gz * 2.0) % 8)
        f2 = fbm((gx * 3.1 + 1.7) % 4, (gz * 5.0 + 2.2) % 8)
        ground = lerp((118, 168, 82), (62, 118, 60), smooth(0.45, 0.62, f))      # Wiese / Wald
        ground = lerp(ground, (196, 188, 120), smooth(0.70, 0.78, f2) * 0.6)      # Felder
        river = np.exp(-((gx - 0.25 * np.sin(gz * 2.1)) / 0.05) ** 2) * smooth(0.0, 0.2, d)
        ground = lerp(ground, (120, 170, 220), river * 0.8)
        haze = np.exp(-(v - hz) / 0.10)
        ground = lerp(ground, (196, 222, 245), haze * 0.85)
        img = np.where(below[..., None], ground, img)
        # Wolkenschicht ueber der Welt, mit Luecken, zieht langsam
        c = fbm((gx * 0.5 + t * 4) % 4, (gz * 1.2) % 8)
        cl = smooth(0.50, 0.60, c) * below
        img = lerp(img, lerp((214, 228, 246), (255, 255, 255), smooth(0.5, 0.8, c)), cl * 0.95)

    # Treppe in Zentralperspektive. Aufstieg: man sieht die Setzstufen (breit) und schmale Tritte.
    # Abstieg: man schaut auf die Trittflaechen, die Setzstufen sind abgewandt (nur Schattenkanten).
    near = np.clip(v - vy, 1e-4, None)
    depth = 1.0 / near
    halfw = (0.78 if not down else 0.95) * (near / (1 - vy))
    on_stair = (np.abs(u) < halfw) & (v > vy + 0.004)
    phase = depth * (0.50 if not down else 0.26) + 0.35        # 0.96: Treppe steht still
    frac = phase - np.floor(phase)
    if not down:
        part = np.where(frac < 0.30, 0, 1)                 # 0 = Tritt (hell, von oben beschienen), 1 = Setzstufe
        col = np.where(part[..., None] == 0, np.array((252, 252, 255), float), np.array((214, 226, 244), float))
        col = np.where((frac > 0.30)[..., None] & (frac < 0.38)[..., None], col * 0.86, col)   # Schatten unter der Kante
    else:
        col = np.broadcast_to(np.array((246, 248, 255), float), (S, S, 3)).copy()
        col = np.where((frac < 0.10)[..., None], np.array((178, 196, 226), float), col)     # Kante zur naechsten Stufe
    side = 1 - 0.22 * (np.abs(u) / np.maximum(halfw, 1e-3)) ** 4
    col = col * side[..., None]
    rim = np.abs(np.abs(u) - halfw) < 0.018                     # Wange der Treppe
    col = np.where(rim[..., None], col * 0.82, col)
    fade = smooth(0.0, 0.20 if not down else 0.10, v - vy)
    img = lerp(img, col, on_stair * (0.30 + 0.70 * fade) * (1 - glow * 0.7))

    # Wolkenbaenke links und rechts (Mitte bleibt frei), plastisch: Oberseite hell, Unterseite blaugrau
    for side_ in (-1, 1):
        drift = -t * 4 * side_
        X = (u * 0.9 + drift) % 4
        c = fbm(X, (v * 3.5) % 8)
        c_lo = fbm(X, (v * 3.5 + 0.35) % 8)
        inner = (0.36 if not down else 0.50) + 0.22 * (1 - v) ** 1.5
        mask = smooth(inner - 0.04, inner + 0.06, side_ * u + (c - 0.5) * 0.7)
        lit = np.clip(0.62 + (c - c_lo) * 5.0 - (v - 0.5) * 0.25, 0, 1)
        cloud = lerp((150, 172, 210), (255, 255, 255), lit)
        cloud = lerp(cloud, (255, 246, 220), halo * 0.4)
        img = lerp(img, cloud, mask)
    if not down:                                  # Wolkenmeer am Fuss: die Treppe beginnt in den Wolken
        X = (u * 1.1 + t * 4) % 4
        c = fbm(X, (v * 5 + 3) % 8); c_lo = fbm(X, (v * 5 + 3.3) % 8)
        foot = smooth(0.86, 0.93, v + (c - 0.5) * 0.22)
        lit = np.clip(0.65 + (c - c_lo) * 5.0, 0, 1)
        img = lerp(img, lerp((170, 190, 225), (255, 255, 255), lit), foot)

    # Funkeln: feste Punkte, die zeitversetzt aufleuchten (Schleife ueber t)
    prng = np.random.default_rng(42 + down)
    for _ in range(14):
        px_, py_ = prng.integers(int(cx - 2.4 * PPB), int(cx + 2.4 * PPB)), prng.integers(top + 4, S - 6)
        ph = prng.random()
        a = max(0.0, math.sin(2 * math.pi * (t + ph))) ** 6
        if a < 0.05:
            continue
        for ox, oy, k in ((0, 0, 1.0),):
            yy, xx = py_ + oy, px_ + ox
            img[yy, xx] = img[yy, xx] * (1 - a * k) + np.array([255, 255, 240]) * a * k

    # leichtes Leuchten am Rand der Oeffnung (Gold)
    out = pixelate(np.clip(img, 0, 255), y, x)
    a = np.where(inside, 255, 0).astype(np.uint8)
    return np.dstack([out, a])


# 0.96: Minecraft-Palette – wenige feste Farben, Uebergaenge per 2x2-Raster (wie Vanilla-Himmel/Wolken-Texturen)
PALETTE = np.array([
    (38, 86, 190), (52, 108, 214), (74, 134, 232), (104, 160, 242), (134, 186, 250), (170, 210, 255), (206, 230, 255),
    (232, 242, 255), (255, 255, 255), (255, 252, 226), (255, 238, 170), (248, 214, 120),   # Himmel, Wolken, Licht
    (158, 176, 214), (186, 202, 232), (214, 224, 242),                                         # Wolkenschatten
    (124, 176, 84), (92, 148, 64), (62, 118, 52), (178, 190, 120), (108, 160, 214),           # Welt unten
    (188, 204, 230), (150, 168, 204),                                                          # Treppenkanten
], float)
BAYER = np.array([[0, 2], [3, 1]], float) / 4 - 0.375


def pixelate(img, y, x):
    d = BAYER[(y.astype(int) % 2), (x.astype(int) % 2)][..., None] * 26
    q = img + d
    dist = ((q[:, :, None, :] - PALETTE[None, None, :, :]) ** 2).sum(-1)
    return PALETTE[dist.argmin(-1)].astype(np.uint8)


# ============================================================================== 0.96: Pixel-Art im Minecraft-Stil
# Flache Farbflaechen statt Verlaeufen, eckige Sonne mit Pixelstrahlen, Wolken aus 4x4-Bloecken (wie Vanilla-Wolken),
# feste Treppe. Bewegt sich: Strahlen (an/aus im Wechsel), kleine Wolkenstreifen ziehen 2 px je Bild durch, Funkeln.
SKY = [(48, 104, 214), (66, 124, 228), (88, 146, 238), (114, 168, 246), (146, 192, 252), (182, 216, 255), (214, 234, 255)]
SUN_RIM, SUN, SUN_CORE = (255, 236, 150), (255, 248, 200), (255, 255, 240)
RAY = (255, 244, 196)
CL_TOP, CL, CL_SH, CL_SH2 = (255, 255, 255), (238, 244, 255), (204, 218, 242), (176, 194, 228)
ST_TREAD, ST_RISER, ST_EDGE, ST_SIDE = (246, 248, 255), (210, 220, 240), (170, 186, 220), (150, 166, 204)
GRASS = [(126, 178, 86), (104, 158, 70), (84, 136, 60), (66, 116, 54)]
FIELD, RIVER = (190, 186, 116), (96, 150, 214)
HAZE = [(150, 190, 236), (176, 206, 240), (202, 222, 246)]


def _cloud_cells(seed, w, h, fill, smooth_rows=True):
    """Zufaellige Wolkenform auf einem 4-px-Raster: Liste von (zx, zy) Zellen."""
    r = np.random.default_rng(seed)
    cells = set()
    g = r.random((h, w))
    for zy in range(h):
        for zx in range(w):
            if g[zy, zx] < fill:
                cells.add((zx, zy))
    return cells


def frame_px(t, down):
    S = CANVAS * PPB                                   # 176
    img = np.zeros((S, S, 3), np.uint8)
    x0, x1 = 3 * PPB, 8 * PPB                          # Oeffnung 48..128
    top = S - 10 * PPB                                 # 16
    W, H = x1 - x0, S - top                            # 80 x 160
    cx = (x0 + x1) // 2                                # 88 (zwischen zwei Pixeln: Mitte 87|88)
    sun_y = top + (44 if not down else 30)
    # --- Himmel: waagrechte Baender, zur Sonne hin heller (Ringe um die Sonne in 8-px-Stufen)
    yy, xx = np.mgrid[0:S, 0:S]
    band = np.clip((yy - top) // 22, 0, 6)                        # oben dunkel, unten hell
    ring = np.maximum(np.abs(xx - cx + 0.5), np.abs(yy - sun_y) * 0.8) // 10
    lvl = np.clip(np.maximum(band, 6 - ring), 0, 6).astype(int)
    img[:] = np.array(SKY, np.uint8)[lvl]
    # --- Strahlen: 8 Richtungen, 1 px breit; abwechselnd lang/kurz (Schleife ueber t)
    phase = int(t * 4) % 2
    dirs = [(1, 0), (-1, 0), (0, -1), (0, 1), (1, 1), (-1, 1), (1, -1), (-1, -1), (2, 1), (-2, 1), (2, -1), (-2, -1)]
    for i, (dx, dy) in enumerate(dirs):
        long = (i + phase) % 2 == 0
        n = 34 if long else 20
        if i >= 8:
            n = 26 if not long else 14
        for k in range(7, n):
            px = cx + int(round(dx * k / max(abs(dx), 1)))
            py = sun_y + int(round(dy * k / max(abs(dx), abs(dy))))
            if 0 <= py < S and 0 <= px < S:
                img[py, px] = RAY if k < n - 4 else SKY[6]
                if dx and dy == 0 and 0 <= py + 1 < S:
                    img[py + 1, px] = RAY if k < n - 4 else SKY[6]
    # --- Sonne: eckig wie in Minecraft, 14 x 12 mit hellem Kern
    img[sun_y - 6:sun_y + 6, cx - 7:cx + 7] = SUN_RIM
    img[sun_y - 5:sun_y + 5, cx - 6:cx + 6] = SUN
    img[sun_y - 3:sun_y + 3, cx - 4:cx + 4] = SUN_CORE

    # --- Abstieg: die Welt unten
    hz = top + (56 if down else 999)
    if down:
        r = np.random.default_rng(5)
        for y in range(hz, S):
            d = y - hz + 1
            for x in range(x0, x1):
                gx = (x - cx + 0.5) / d * 6                     # Bodenkoordinaten
                gz = 400 / d
                cellx, cellz = int(np.floor(gx / 6)), int(np.floor(gz / 3))
                h = hash((cellx, cellz)) % 97 / 97
                col = GRASS[int(h * 4) % 4] if h < 0.82 else FIELD
                if abs(gx - 4 * math.sin(gz * 0.35)) < 2.2:
                    col = RIVER
                if d < 6:
                    col = HAZE[min(2, 2 - d // 2)]
                elif d < 12:
                    col = HAZE[0] if (x + y) % 2 == 0 and d < 9 else col
                img[y, x] = col
        img[hz - 1, x0:x1] = HAZE[2]

    # --- Wolken aus 4-px-Bloecken: grosse Baenke links und rechts (fest), Fuss beim Aufstieg
    def draw_cells(cells, ox, oy, size=4):
        for (zx, zy) in cells:
            X, Y = ox + zx * size, oy + zy * size
            img[Y:Y + size, X:X + size] = CL
        for (zx, zy) in cells:
            X, Y = ox + zx * size, oy + zy * size
            if (zx, zy - 1) not in cells:
                img[Y:Y + 1, X:X + size] = CL_TOP
            if (zx, zy + 1) not in cells:
                img[Y + size - 2:Y + size, X:X + size] = CL_SH
                img[Y + size - 1:Y + size, X:X + size] = CL_SH2

    def bank(seed, side, y_from, y_to):
        r = np.random.default_rng(seed)
        cells = set()
        ncols = W // 4
        for zy in range((y_to - y_from) // 4):
            frac = zy / max(1, (y_to - y_from) // 4 - 1)
            reach = int(round((0.16 + 0.20 * frac) * ncols + r.integers(-1, 2)))      # unten breiter
            for zx in range(reach):
                cells.add((zx if side < 0 else ncols - 1 - zx, zy))
        # Ausfransen
        for zy in range((y_to - y_from) // 4):
            for zx in range(ncols):
                if (zx, zy) in cells and r.random() < 0.12:
                    edge = (zx + (1 if side < 0 else -1), zy) not in cells
                    if edge:
                        cells.discard((zx, zy))
        draw_cells(cells, x0, y_from)

    if not down:
        bank(11, -1, top + 64, S); bank(12, 1, top + 68, S)
    else:
        bank(21, -1, top + 60, S); bank(22, 1, top + 66, S)

    # --- Treppe (steht still): Stufen in Zentralperspektive
    vy = top + (50 if not down else 76)               # Fluchtpunkt
    vy_draw = vy + 2
    n_steps = 9 if not down else 7
    # Stufengrenzen: geometrisch zum Fluchtpunkt
    rows = []
    for k in range(n_steps + 1):
        f = 0.80 ** k
        rows.append(int(round(vy + (S - vy) * f)))
    for k in range(n_steps):
        y_near, y_far = rows[k], rows[k + 1]           # y_near > y_far
        if y_near - y_far < 1:
            continue
        for y in range(y_far, y_near):
            near = (y - vy) / (S - vy)
            half = int(round(W * (0.40 if not down else 0.44) * near))
            if half < 1:
                continue
            if not down:
                riser = (y - y_far) > (y_near - y_far) * 0.40      # unten Setzstufe, oben Tritt
                col = ST_RISER if riser else ST_TREAD
                if y == y_far:
                    col = ST_EDGE
            else:
                col = ST_TREAD if (y - y_far) > 0 else ST_EDGE    # nur Tritte, Kante zur naechsten Stufe
            img[y, cx - half:cx + half] = col
            img[y, cx - half] = ST_SIDE
            img[y, cx + half - 1] = ST_SIDE

    if not down:                                        # Wolkenmeer am Fuss vor der Treppe
        r = np.random.default_rng(13)
        foot = {(zx, zy) for zx in range(W // 4) for zy in range(3) if zy > 0 or r.random() < 0.6}
        draw_cells(foot, x0, S - 12)

    # --- kleine Wolkenstreifen ziehen durch den Himmel (2 px je Bild, Schleife = Breite der Oeffnung)
    shift = int(round(t * FRAMES * 2)) % W
    for (wy, wl, off) in ((top + 22, 18, 0), (top + 34 if not down else top + 46, 12, 41)):
        for k in range(wl):
            x = x0 + (off + shift + k) % W
            img[wy, x] = CL_TOP
            img[wy + 1, x] = CL
            if 3 <= k < wl - 3:
                img[wy - 1, x] = CL_TOP
                img[wy + 2, x] = CL_SH

    # --- Funkeln
    prng = np.random.default_rng(42 + down)
    for _ in range(10):
        px_, py_ = int(prng.integers(x0 + 2, x1 - 2)), int(prng.integers(top + 4, S - 20))
        ph = prng.random()
        a = math.sin(2 * math.pi * (t + ph))
        if a > 0.6:
            img[py_, px_] = (255, 255, 255)
            if a > 0.85:
                for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    img[py_ + oy, px_ + ox] = (255, 250, 220)

    bx = np.floor(xx / PPB) - 5; by = np.floor((S - 1 - yy) / PPB)
    inside = np.zeros((S, S), bool)
    for dx, dy in ARCH:
        inside |= (bx == dx) & (by == dy)
    a = np.where(inside, 255, 0).astype(np.uint8)
    return np.dstack([img, a])


def write(name, frames):
    tex_dir = os.path.join(PACK, "textures", "block", "portal")
    os.makedirs(tex_dir, exist_ok=True)
    strip = np.concatenate(frames, 0)
    Image.fromarray(strip, "RGBA").save(os.path.join(tex_dir, name + ".png"))
    with open(os.path.join(tex_dir, name + ".png.mcmeta"), "w") as f:
        json.dump({"animation": {"frametime": FRAMETIME, "interpolate": False}}, f, indent=1)
    model = {
        "textures": {"sky": f"forgotten_ruins:block/portal/{name}", "particle": f"forgotten_ruins:block/portal/{name}"},
        "elements": [{
            "from": [0, 7.95, 0], "to": [16, 8.05, 16], "shade": False, "light_emission": 15,
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#sky"},
                      "down": {"uv": [0, 16, 16, 0], "texture": "#sky"}}
        }],
        "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}
    }
    mdir = os.path.join(PACK, "models", "block", "portal"); os.makedirs(mdir, exist_ok=True)
    with open(os.path.join(mdir, name + ".json"), "w") as f:
        json.dump(model, f, indent=1)
    idir = os.path.join(PACK, "items", "portal"); os.makedirs(idir, exist_ok=True)
    with open(os.path.join(idir, name + ".json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"forgotten_ruins:block/portal/{name}"}}, f)


def preview(folder, up, down):
    """Standbild mit beiden Varianten im Sandsteinrahmen und GIFs."""
    os.makedirs(folder, exist_ok=True)
    S = CANVAS * PPB
    def framed(a):
        bg = np.zeros((S, S, 3), np.uint8); bg[:] = (214, 196, 150)              # Sandstein
        yy, xx = np.mgrid[0:S, 0:S]
        bg[((xx // 4 + (yy // 4) % 2) % 2 == 0)] = (206, 187, 140)
        im = Image.fromarray(bg); im.paste(Image.fromarray(a, "RGBA"), (0, 0), Image.fromarray(a, "RGBA"))
        return im.crop((int(2.6 * PPB), int(0.4 * PPB), int(8.4 * PPB), S))
    a, b = framed(up[0]), framed(down[0])
    w, h = a.size
    sheet = Image.new("RGB", (w * 2 + 30, h + 25), (40, 36, 44))
    sheet.paste(a, (10, 20)); sheet.paste(b, (w + 20, 20))
    sheet = sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST)
    sheet.save(os.path.join(folder, "himmelsportal_vorschau.png"))
    for name, fr in (("himmelstor", up), ("himmelsabstieg", down)):
        ims = [framed(f).resize((w * 4, h * 4), Image.NEAREST) for f in fr]
        ims[0].save(os.path.join(folder, name + ".gif"), save_all=True, append_images=ims[1:],
                    duration=FRAMETIME * 50, loop=0)


if __name__ == "__main__":
    up = [frame_px(i / FRAMES, False) for i in range(FRAMES)]
    down = [frame_px(i / FRAMES, True) for i in range(FRAMES)]
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], up, down)
    else:
        write("himmelstor", up)
        write("himmelsabstieg", down)
        preview(os.path.join(ROOT, "docs"), up, down)
    print("ok")
