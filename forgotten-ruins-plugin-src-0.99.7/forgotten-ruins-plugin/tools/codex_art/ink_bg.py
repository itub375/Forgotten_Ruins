"""Weitere Tinten-Hintergruende fuer die Codex-Figuren (0.45.5): gerade, spiegelsymmetrisch, im Blockraster.

Jede Szene bekommt einen Kontext c mit H, W, k (Massstab), B (Block), cx, xx, yy, inner (innerhalb des Rahmens),
lw/thin (Strichbreiten), per (Schraffurabstand) und schreibt in c.ink (braune Tinte) und c.red (rote Tinte).
"""
import math
import numpy as np


class Ctx:
    def __init__(self, **kw):
        self.__dict__.update(kw)


def _helpers():
    import stile as S
    return S._seg, S._poly, S._rect, S._straight, S._stair_arch


# ------------------------------------------------------------------ gemeinsame Bausteine
def floor_tiles(c, horizon, vy_up=4, rows=(0.12, 0.3, 0.55), spacing=1.4, val=0.8):
    seg, *_ = _helpers()
    c.ink[seg(c.H, c.W, 20 * c.k, horizon, c.W - 20 * c.k, horizon, c.lw)] = 1
    vy = horizon - vy_up * c.B
    t = (horizon - vy) / (c.H - vy)
    for j in range(-7, 8):
        xb = c.cx + j * spacing * c.B
        c.ink[seg(c.H, c.W, c.cx + (xb - c.cx) * t, horizon, xb, c.H, c.thin) & c.inner] = val
    for f in rows:
        y = horizon + f * (c.H - horizon)
        c.ink[seg(c.H, c.W, 20 * c.k, y, c.W - 20 * c.k, y, c.thin) & c.inner] = val


def bricks(c, y_top, y_bot, h=0.5, w=1.0, val=0.55, x0=None, x1=None):
    """Regelmaessiges Mauerwerk, Fugen symmetrisch zur Mitte."""
    seg, *_ = _helpers()
    x0 = 20 * c.k if x0 is None else x0
    x1 = c.W - 20 * c.k if x1 is None else x1
    y, row = y_bot, 0
    while y - h * c.B >= y_top - 1:
        y2 = y - h * c.B
        c.ink[seg(c.H, c.W, x0, y2, x1, y2, c.thin)] = val
        off = 0.5 if row % 2 else 0.0
        j = 0
        while (j + off) * w * c.B < c.W / 2:
            for sx in (-1, 1):
                x = c.cx + sx * (j + off) * w * c.B
                if x0 <= x <= x1:
                    c.ink[seg(c.H, c.W, x, y2, x, y, c.thin)] = val
            j += 1
        y, row = y2, row + 1


def stepped_ceiling(c, prof):
    """Gestufte Decke (Bloecke von aussen zur Mitte, wird gespiegelt), kreuzschraffiert. Rueckgabe: Hoehe je x."""
    _, poly, _, straight, _ = _helpers()
    prof = list(prof) + list(prof)[::-1]
    ceil_y = np.zeros(c.W)
    pts = []
    for i, h in enumerate(prof):
        x0, x1 = i * c.B, (i + 1) * c.B
        y = 20 * c.k + h * c.B
        ceil_y[int(x0):int(min(c.W, x1 + 1))] = y
        pts += [(x0, y), (x1, y)]
    cy = ceil_y[np.clip(c.xx.astype(int), 0, c.W - 1)]
    rock = (c.yy < cy) & c.inner
    c.ink[rock & (straight(c.H, c.W, 45, c.per * 0.8, 6 * c.k) | straight(c.H, c.W, 135, c.per * 0.8, 6 * c.k))] = 0.95
    c.ink[poly(c.H, c.W, pts, c.lw) & c.inner] = 1
    return ceil_y


def flame(c, x, base, height, width, target="red"):
    """Gestufte Flamme, symmetrisch um x."""
    _, poly, *_ = _helpers()
    levels = [(1.0, 0.0), (0.66, 0.25), (0.4, 0.5), (0.18, 0.75)]
    pts = []
    for w, h in levels:
        pts.append((x - w / 2 * width, base - h * height))
        pts.append((x - w / 2 * width, base - (h + 0.25) * height))
    pts.append((x, base - 1.1 * height))
    pts += [(2 * x - px, py) for px, py in reversed(pts[:-1])]
    getattr(c, target)[poly(c.H, c.W, pts, c.thin)] = 1


def pillar(c, x, top, bot, half, hatch=True, joints=2.0):
    seg, _, rect, straight, _ = _helpers()
    col = (np.abs(c.xx - x) < half) & (c.yy > top) & (c.yy < bot) & c.inner
    if hatch:
        c.ink[col & straight(c.H, c.W, 90, c.per * 0.7, 5 * c.k)] = 0.9
    for xe in (x - half, x + half):
        c.ink[seg(c.H, c.W, xe, top, xe, bot, c.lw)] = 1
    if joints:
        for yj in np.arange(bot - joints * c.B, top, -joints * c.B):
            c.ink[seg(c.H, c.W, x - half, yj, x + half, yj, c.thin)] = 1


def mirrored(fn, offsets):
    for off in offsets:
        for sx in (-1, 1):
            fn(sx, off)


def octagon(cx, cy, r):
    return [(cx + r * math.cos(math.pi / 8 + i * math.pi / 4), cy + r * math.sin(math.pi / 8 + i * math.pi / 4))
            for i in range(9)]


# ================================================================== Engel
def kathedrale(c):
    """Uriel: Rosenfenster, zwei hohe Saeulen, Stufen."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.8 * H / (B / 2)) * (B / 2)
    bricks(c, 20 * c.k, horizon, h=0.5, w=1.0, val=0.45)
    # Rosenfenster: Achteck, inneres Achteck, Speichen (Mauerfugen innen frei)
    ry = 0.3 * H
    c.ink[np.hypot(c.xx - cx, c.yy - ry) < 2.3 * B] = 0
    c.ink[poly(H, W, octagon(cx, ry, 2.4 * B), c.lw)] = 1
    c.ink[poly(H, W, octagon(cx, ry, 1.0 * B), c.lw)] = 1
    for i in range(8):
        a = i * math.pi / 4
        c.ink[seg(H, W, cx + 1.0 * B * math.cos(a), ry + 1.0 * B * math.sin(a),
                  cx + 2.4 * B * math.cos(a) * 0.93, ry + 2.4 * B * math.sin(a) * 0.93, c.thin)] = 1
    # Saeulen mit Kapitell
    for sx in (-1, 1):
        x = cx + sx * 5.6 * B
        pillar(c, x, 20 * c.k, horizon, 0.45 * B, hatch=True, joints=0)
        c.ink[rect(H, W, x - 0.7 * B, 0.18 * H, x + 0.7 * B, 0.18 * H + 0.35 * B, c.lw)] = 1
        c.ink[rect(H, W, x - 0.7 * B, horizon - 0.35 * B, x + 0.7 * B, horizon, c.lw)] = 1
    # drei Stufen vorn
    for i in range(3):
        y = horizon + (i + 1) * 0.28 * (H - horizon)
        c.ink[seg(H, W, 20 * c.k, y, W - 20 * c.k, y, c.lw if i == 0 else c.thin)] = 1
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1


def friedhof(c):
    """Azrael: Vollmond, Zaun, Grabkreuze und Grabsteine, gespiegelt."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.7 * H / (B / 2)) * (B / 2)
    # Mond: Achteck oben mittig, Schraffur am Rand
    my = 0.2 * H
    c.ink[poly(H, W, octagon(cx, my, 1.3 * B), c.lw)] = 1
    # Wolkenstreifen (gerade, gestrichelt)
    for y, off in ((0.12 * H, 0.0), (0.3 * H, 0.5)):
        dash = np.mod(c.xx - cx + off * B, 2 * B) < 1.2 * B
        c.ink[(np.abs(c.yy - y) < 1.6 * c.k) & dash & c.inner & (np.abs(c.xx - cx) > 1.8 * B)] = 0.6
    # Zaun am Horizont
    c.ink[seg(H, W, 20 * c.k, horizon - 0.9 * B, W - 20 * c.k, horizon - 0.9 * B, c.thin)] = 1
    c.ink[seg(H, W, 20 * c.k, horizon - 0.4 * B, W - 20 * c.k, horizon - 0.4 * B, c.thin)] = 1
    for j in range(-14, 15):
        x = cx + j * 0.5 * B
        c.ink[seg(H, W, x, horizon - 1.15 * B, x, horizon, c.thin) & c.inner] = 1
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1
    # Boden: gerade Linien
    for f in (0.15, 0.35, 0.6, 0.85):
        y = horizon + f * (H - horizon)
        c.ink[seg(H, W, 20 * c.k, y, W - 20 * c.k, y, c.thin) & c.inner] = 0.5

    def cross(sx, off):
        x = cx + sx * off * B
        base = horizon + 0.45 * B
        c.ink[rect(H, W, x - 0.12 * B, base - 2.0 * B, x + 0.12 * B, base, c.thin)] = 1
        c.ink[rect(H, W, x - 0.55 * B, base - 1.6 * B, x + 0.55 * B, base - 1.35 * B, c.thin)] = 1
        c.ink[seg(H, W, x - 0.6 * B, base, x + 0.6 * B, base, c.lw)] = 1

    def stone(sx, off):
        x = cx + sx * off * B
        base = horizon + 1.0 * B
        pts = [(x - 0.55 * B, base), (x - 0.55 * B, base - 1.1 * B), (x - 0.3 * B, base - 1.1 * B),
               (x - 0.3 * B, base - 1.3 * B), (x + 0.3 * B, base - 1.3 * B), (x + 0.3 * B, base - 1.1 * B),
               (x + 0.55 * B, base - 1.1 * B), (x + 0.55 * B, base), (x - 0.55 * B, base)]
        c.ink[poly(H, W, pts, c.lw)] = 1
        c.ink[seg(H, W, x - 0.15 * B, base - 0.75 * B, x + 0.15 * B, base - 0.75 * B, c.thin)] = 1
        c.ink[seg(H, W, x, base - 0.95 * B, x, base - 0.5 * B, c.thin)] = 1
    mirrored(cross, (3.2, 5.6))
    mirrored(stone, (2.0, 4.4))


def himmel(c):
    """Jophiel: Lichtstrahlen von oben, gestufte Wolkenbank, kleine Wolken gespiegelt."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    top = 20 * c.k
    for a in range(-60, 61, 12):
        r = math.radians(a)
        c.ink[seg(H, W, cx, top, cx + math.sin(r) * 1.6 * H, top + math.cos(r) * 1.6 * H, c.thin) & c.inner] = 0.6
    # Wolkenbank unten: Stufenprofil (gespiegelt)
    prof = [3.4, 3.2, 3.6, 3.0, 2.8, 3.2, 2.6]           # Hoehe ueber Unterkante in Bloecken
    prof = prof + prof[::-1]
    ys = np.zeros(W)
    pts = []
    for i, h in enumerate(prof):
        x0, x1 = i * B, (i + 1) * B
        y = H - 20 * c.k - h * B * 0.6
        ys[int(x0):int(min(W, x1 + 1))] = y
        pts += [(x0, y), (x1, y)]
    cloud = (c.yy > ys[np.clip(c.xx.astype(int), 0, W - 1)]) & c.inner
    c.ink[cloud] = 0
    c.ink[poly(H, W, pts, c.lw) & c.inner] = 1
    c.ink[cloud & straight(H, W, 0, c.per * 1.4, 3 * c.k) & (c.yy > H - 20 * c.k - 1.0 * B)] = 0.6

    def small(sx, off):
        x, y = cx + sx * off[0] * B, off[1] * H
        pts = [(x - 1.2 * B, y), (x - 1.2 * B, y - 0.3 * B), (x - 0.6 * B, y - 0.3 * B), (x - 0.6 * B, y - 0.6 * B),
               (x + 0.4 * B, y - 0.6 * B), (x + 0.4 * B, y - 0.3 * B), (x + 1.2 * B, y - 0.3 * B), (x + 1.2 * B, y),
               (x - 1.2 * B, y)]
        box = (np.abs(c.xx - x) < 1.2 * B) & (c.yy < y) & (c.yy > y - 0.6 * B)
        c.ink[box] = 0
        c.ink[poly(H, W, pts, c.lw)] = 1
    mirrored(small, ((4.4, 0.24), (5.0, 0.52)))


def kreuzgang(c):
    """Raphael: drei Treppenboegen nebeneinander auf Pfeilern, Rasen davor."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.76 * H / (B / 2)) * (B / 2)
    spring = horizon - 3.5 * B
    # Dachzone oben
    c.ink[seg(H, W, 20 * c.k, 0.16 * H, W - 20 * c.k, 0.16 * H, c.lw)] = 1
    roof = (c.yy < 0.16 * H) & c.inner
    c.ink[roof & straight(H, W, 90, c.per * 0.8, 4 * c.k)] = 0.8
    wall = (c.yy > 0.16 * H) & (c.yy < horizon) & c.inner
    c.ink[wall & straight(H, W, 45, c.per, 5 * c.k) & (c.xx < cx)] = 0.85
    c.ink[wall & straight(H, W, 135, c.per, 5 * c.k) & (c.xx >= cx)] = 0.85
    steps = [(0.3 * B, 0.6 * B), (0.4 * B, 0.4 * B), (0.5 * B, 0.3 * B)]
    for ax in (-4.2, 0.0, 4.2):
        x = cx + ax * B
        half = 1.6 * B
        a = stair(x, half, spring, steps)
        # Oeffnung frei machen (Rasterpunkte unter dem Bogen)
        xs = np.array([p[0] for p in a]); yv = np.array([p[1] for p in a])
        open_ = (np.abs(c.xx - x) < half) & (c.yy < horizon)
        arch_y = np.full(W, 1e9)
        for (x0, y0), (x1, y1) in zip(a, a[1:]):
            if abs(y0 - y1) < 1e-6:
                arch_y[int(max(0, min(x0, x1))):int(min(W, max(x0, x1) + 1))] = y0
        open_ &= c.yy > arch_y[np.clip(c.xx.astype(int), 0, W - 1)]
        c.ink[open_ & c.inner] = 0
        c.ink[poly(H, W, [(x - half, horizon)] + a + [(x + half, horizon)], c.lw)] = 1
    # Pfeiler zwischen den Boegen haben Kaempfer
    for ax in (-2.1, 2.1):
        x = cx + ax * B
        c.ink[rect(H, W, x - 0.55 * B, spring - 0.2 * B, x + 0.55 * B, spring, c.thin)] = 1
    # Rasen: Reihen kurzer senkrechter Striche
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1
    for i, y in enumerate(np.arange(horizon + 0.5 * B, H - 20 * c.k, 0.55 * B)):
        for j in range(-14, 15):
            x = c.cx + (j + (0.5 if i % 2 else 0)) * 0.5 * B
            c.ink[seg(H, W, x, y - 0.2 * B, x, y, c.thin) & c.inner] = 0.7


def glockenturm(c):
    """Gabriel: Balken mit Streben, zwei Glocken, Bretterboden, Turmfenster."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.8 * H / (B / 2)) * (B / 2)
    # Turmoeffnung: grosser Treppenbogen
    a = stair(cx, 5.8 * B, 0.42 * H, [(0.5 * B, 0.8 * B), (0.8 * B, 0.5 * B), (1.2 * B, 0.4 * B)])
    arch_y = np.full(W, 1e9)
    for (x0, y0), (x1, y1) in zip(a, a[1:]):
        if abs(y0 - y1) < 1e-6:
            arch_y[int(max(0, min(x0, x1))):int(min(W, max(x0, x1) + 1))] = y0
    outside = ((c.yy < arch_y[np.clip(c.xx.astype(int), 0, W - 1)]) | (np.abs(c.xx - cx) > 5.8 * B)) & (c.yy < horizon) & c.inner
    c.ink[outside & straight(H, W, 0, c.per * 0.9, 4.5 * c.k)] = 0.75
    c.ink[outside & straight(H, W, 90, c.per * 1.8, 4 * c.k)] = 0.6
    c.ink[poly(H, W, [(cx - 5.8 * B, horizon)] + a + [(cx + 5.8 * B, horizon)], c.lw)] = 1
    # Balken mit Streben
    by = 0.3 * H
    c.ink[rect(H, W, cx - 5.4 * B, by, cx + 5.4 * B, by + 0.4 * B, c.lw)] = 1
    for sx in (-1, 1):
        x = cx + sx * 5.4 * B
        c.ink[seg(H, W, x, by + 0.4 * B, cx + sx * 4.4 * B, by + 1.4 * B, c.thin)] = 1
        # Glocke: gestufte Glockenform am Seil
        gx = cx + sx * 3.6 * B
        c.ink[seg(H, W, gx, by + 0.4 * B, gx, by + 0.9 * B, c.thin)] = 1
        y0 = by + 0.9 * B
        pts = [(gx - 0.3 * B, y0), (gx - 0.3 * B, y0 + 0.3 * B), (gx - 0.5 * B, y0 + 0.3 * B),
               (gx - 0.5 * B, y0 + 1.0 * B), (gx - 0.75 * B, y0 + 1.0 * B), (gx - 0.75 * B, y0 + 1.3 * B)]
        pts = pts + [(2 * gx - px, py) for px, py in reversed(pts)] + [pts[0]]
        bell = (np.abs(c.xx - gx) < 0.5 * B) & (c.yy > y0 + 0.3 * B) & (c.yy < y0 + 1.0 * B)
        c.ink[bell & straight(H, W, 90, c.per * 0.7, 4 * c.k)] = 0.9
        c.ink[poly(H, W, pts, c.lw)] = 1
        c.ink[rect(H, W, gx - 0.12 * B, y0 + 1.3 * B, gx + 0.12 * B, y0 + 1.55 * B, c.thin)] = 1
    # Bretterboden
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1
    for j in range(-7, 8):
        x = cx + j * B
        c.ink[seg(H, W, x, horizon, x, H - 20 * c.k, c.thin) & c.inner] = 0.8
    for f, off in ((0.4, 0.0), (0.75, 0.5)):
        y = horizon + f * (H - horizon)
        for j in range(-7, 8):
            x = cx + (j + off) * B
            c.ink[seg(H, W, x - 0.08 * B, y, x + 0.08 * B, y, c.thin) & c.inner] = 1


def altar(c):
    """Camael: Altartisch mit Kreuz, Kerzen und Bannern, Stufen."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.74 * H / (B / 2)) * (B / 2)
    bricks(c, 20 * c.k, horizon, h=0.5, w=1.0, val=0.45)
    # grosses Wandkreuz hinter der Figur
    c.ink[rect(H, W, cx - 0.35 * B, 0.07 * H, cx + 0.35 * B, horizon - 1.4 * B, c.lw)] = 1
    c.ink[rect(H, W, cx - 2.2 * B, 0.2 * H, cx + 2.2 * B, 0.2 * H + 0.7 * B, c.lw)] = 1
    # Altartisch
    c.ink[rect(H, W, cx - 3.2 * B, horizon - 1.4 * B, cx + 3.2 * B, horizon, c.lw)] = 1
    c.ink[rect(H, W, cx - 3.5 * B, horizon - 1.6 * B, cx + 3.5 * B, horizon - 1.4 * B, c.lw)] = 1
    for sx in (-1, 1):
        # Banner mit gestuftem Saum
        x = cx + sx * 4.6 * B
        pts = [(x - 0.7 * B, 0.08 * H), (x - 0.7 * B, 0.48 * H), (x - 0.35 * B, 0.48 * H), (x - 0.35 * B, 0.53 * H),
               (x, 0.53 * H), (x, 0.56 * H)]
        pts = pts + [(2 * x - px, py) for px, py in reversed(pts)]
        ban = (np.abs(c.xx - x) < 0.7 * B) & (c.yy > 0.08 * H) & (c.yy < 0.48 * H)
        c.ink[ban] = 0
        c.ink[ban & straight(H, W, 90, c.per, 4 * c.k)] = 0.8
        c.ink[poly(H, W, pts, c.lw)] = 1
        c.ink[rect(H, W, x - 0.3 * B, 0.2 * H, x + 0.3 * B, 0.2 * H + 0.6 * B, c.thin)] = 1
        # Kerzenstaender mit Kerze und Flamme
        kx = cx + sx * 6.0 * B
        c.ink[rect(H, W, kx - 0.5 * B, horizon - 0.25 * B, kx + 0.5 * B, horizon, c.thin)] = 1
        c.ink[seg(H, W, kx, horizon - 0.25 * B, kx, horizon - 2.6 * B, c.lw)] = 1
        c.ink[rect(H, W, kx - 0.35 * B, horizon - 2.8 * B, kx + 0.35 * B, horizon - 2.6 * B, c.thin)] = 1
        c.ink[rect(H, W, kx - 0.15 * B, horizon - 3.6 * B, kx + 0.15 * B, horizon - 2.8 * B, c.thin)] = 1
        flame(c, kx, horizon - 3.65 * B, 0.55 * B, 0.3 * B)
        # Kerzen auf dem Altar
        ax = cx + sx * 2.4 * B
        c.ink[rect(H, W, ax - 0.12 * B, horizon - 2.3 * B, ax + 0.12 * B, horizon - 1.6 * B, c.thin)] = 1
        flame(c, ax, horizon - 2.35 * B, 0.4 * B, 0.22 * B)
    # Stufen
    for i in range(3):
        y = horizon + (i + 1) * 0.28 * (H - horizon)
        c.ink[seg(H, W, 20 * c.k + i * 0.4 * B, y, W - 20 * c.k - i * 0.4 * B, y, c.thin) & c.inner] = 1
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1


# ================================================================== Teufel
def lavasee(c):
    """Asmoday: gestufte Decke, zwei Lavafaelle, Lavasee, Felsplattform in der Mitte."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    ceil = stepped_ceiling(c, [1.5, 1.5, 1.0, 1.0, 0.5, 0.5, 0.5])
    lake = round(0.72 * H / (B / 2)) * (B / 2)
    for sx in (-1, 1):
        x = cx + sx * 4.8 * B
        top = ceil[int(x)]
        for d in (-0.45 * B, 0.0, 0.45 * B):
            c.red[seg(H, W, x + d, top, x + d, lake, 3 * c.k)] = 1
        c.ink[seg(H, W, x - 0.7 * B, top, x - 0.7 * B, lake, c.thin)] = 1
        c.ink[seg(H, W, x + 0.7 * B, top, x + 0.7 * B, lake, c.thin)] = 1
    c.ink[seg(H, W, 20 * c.k, lake, W - 20 * c.k, lake, c.lw)] = 1
    for i, y in enumerate(np.arange(lake + 0.35 * B, H - 20 * c.k, 0.35 * B)):
        dash = np.mod(c.xx - cx + (0.5 * B if i % 2 else 0), B) < 0.6 * B
        c.red[(np.abs(c.yy - y) < 2.2 * c.k) & dash & c.inner] = 1
    # Plattform
    top = lake + 0.6 * B
    plat = (np.abs(c.xx - cx) < 3.2 * B) & (c.yy > top) & c.inner
    c.red[plat] = 0
    c.ink[plat & straight(H, W, 45, c.per, 4.5 * c.k)] = 0.85
    c.ink[rect(H, W, cx - 3.2 * B, top, cx + 3.2 * B, H - 20 * c.k, c.lw)] = 1


def feuer(c):
    """Aym: Mauer aus Schwarzstein, zwei Feuerschalen auf Saeulen, Flammenwand."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.8 * H / (B / 2)) * (B / 2)
    bricks(c, 20 * c.k, horizon - 2.2 * B, h=0.5, w=1.5, val=0.55)
    # Flammenwand am Horizont
    for j in range(-6, 7):
        flame(c, cx + j * B, horizon, (1.4 + 0.4 * (abs(j) % 2)) * B, 0.9 * B)
    for sx in (-1, 1):
        x = cx + sx * 5.4 * B
        pillar(c, x, 0.42 * H, horizon, 0.4 * B, hatch=True, joints=1.0)
        bowl = [(x - 0.9 * B, 0.42 * H - 0.6 * B), (x + 0.9 * B, 0.42 * H - 0.6 * B), (x + 0.6 * B, 0.42 * H),
                (x - 0.6 * B, 0.42 * H), (x - 0.9 * B, 0.42 * H - 0.6 * B)]
        c.ink[poly(H, W, bowl, c.lw)] = 1
        flame(c, x, 0.42 * H - 0.6 * B, 1.6 * B, 1.4 * B)
    floor_tiles(c, horizon, spacing=1.2)


def festung(c):
    """Amon: Netherziegel-Festung mit Zinnen, zwei Fenstern, Bruecke mit Gelaender."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    deck = round(0.74 * H / (B / 2)) * (B / 2)
    wall_top = 0.2 * H
    # Himmel dunkel kreuzschraffiert
    sky = (c.yy < wall_top) & c.inner
    c.ink[sky & (straight(H, W, 45, c.per * 0.8, 5 * c.k) | straight(H, W, 135, c.per * 0.8, 5 * c.k))] = 0.9
    # Zinnen
    pts = []
    for j in range(-7, 7):
        x0, x1 = cx + j * B, cx + (j + 1) * B
        y = wall_top if j % 2 == 0 else wall_top - 0.5 * B
        pts += [(x0, y), (x1, y)]
    merl = np.zeros((H, W), bool)
    for j in range(-7, 7):
        if j % 2:
            merl |= (c.xx > cx + j * B) & (c.xx < cx + (j + 1) * B) & (c.yy > wall_top - 0.5 * B) & (c.yy < wall_top)
    c.ink[merl & c.inner] = 0
    c.ink[poly(H, W, pts, c.lw) & c.inner] = 1
    bricks(c, wall_top, deck - 1.0 * B, h=0.35, w=0.7, val=0.5)
    for sx in (-1, 1):
        x = cx + sx * 4.2 * B
        win = (np.abs(c.xx - x) < 0.6 * B) & (c.yy > 0.32 * H) & (c.yy < 0.5 * H)
        c.ink[win] = 0
        c.red[win & straight(H, W, 0, c.per * 1.2, 3 * c.k)] = 0.8
        c.ink[rect(H, W, x - 0.6 * B, 0.32 * H, x + 0.6 * B, 0.5 * H, c.lw)] = 1
    # Gelaender
    c.ink[seg(H, W, 20 * c.k, deck - 1.0 * B, W - 20 * c.k, deck - 1.0 * B, c.lw)] = 1
    for j in range(-14, 15):
        x = cx + j * 0.5 * B
        c.ink[seg(H, W, x, deck - 1.0 * B, x, deck, c.thin) & c.inner] = 1
    c.ink[seg(H, W, 20 * c.k, deck, W - 20 * c.k, deck, c.lw)] = 1
    # unter der Bruecke: Boegen ins Dunkle
    below = (c.yy > deck + 0.4 * B) & c.inner
    c.ink[below & straight(H, W, 45, c.per * 0.7, 6 * c.k)] = 0.9
    for ax in (-4.0, 0.0, 4.0):
        a = stair(cx + ax * B, 1.4 * B, H, [(0.4 * B, 0.6 * B), (0.5 * B, 0.3 * B)])
        ay = np.full(W, 1e9)
        for (x0, y0), (x1, y1) in zip(a, a[1:]):
            if abs(y0 - y1) < 1e-6:
                ay[int(max(0, min(x0, x1))):int(min(W, max(x0, x1) + 1))] = y0
        hole = (np.abs(c.xx - (cx + ax * B)) < 1.4 * B) & (c.yy > ay[np.clip(c.xx.astype(int), 0, W - 1)])
        c.ink[hole & c.inner] = 0
        c.ink[poly(H, W, a, c.thin) & c.inner] = 1
    c.ink[seg(H, W, 20 * c.k, deck + 0.4 * B, W - 20 * c.k, deck + 0.4 * B, c.thin)] = 1


def seelensand(c):
    """Focalor: Seelensandtal mit riesigen Rippenboegen, Schaedeln und Seelenfeuer."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.76 * H / (B / 2)) * (B / 2)
    # Rippen: gespiegelte Treppenboegen hintereinander
    for i, (half, hgt) in enumerate(((6.2 * B, 0.62 * H), (4.8 * B, 0.5 * H), (3.4 * B, 0.38 * H))):
        steps = [(0.4 * B, hgt * 0.35), (0.6 * B, hgt * 0.25), (1.0 * B, hgt * 0.15)]
        a = stair(cx, half, horizon, steps)
        c.ink[poly(H, W, a, c.lw if i == 0 else c.thin)] = 1
        a2 = stair(cx, half - 0.3 * B, horizon, steps)
        c.ink[poly(H, W, a2, c.thin)] = 1
    # Duenen am Horizont (gestuft) und Sand
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1
    sand = (c.yy > horizon) & c.inner
    dots = (np.mod(c.xx - cx, 0.5 * B) < 3 * c.k) & (np.mod(c.yy - horizon, 0.4 * B) < 3 * c.k)
    c.ink[sand & dots] = 0.8

    def skull(sx, off):
        x = cx + sx * off * B
        y = horizon + 1.4 * B
        c.ink[rect(H, W, x - 0.45 * B, y - 0.8 * B, x + 0.45 * B, y, c.lw)] = 1
        for ex in (-0.2, 0.2):
            c.ink[(np.abs(c.xx - (x + ex * B)) < 0.1 * B) & (np.abs(c.yy - (y - 0.45 * B)) < 0.1 * B)] = 1
        for tx in (-0.25, 0.0, 0.25):
            c.ink[seg(H, W, x + tx * B, y - 0.2 * B, x + tx * B, y, c.thin)] = 1
    mirrored(skull, (3.0, 5.4))
    for sx in (-1, 1):
        flame(c, cx + sx * 4.2 * B, horizon, 1.2 * B, 0.7 * B, target="ink")
        flame(c, cx + sx * 6.0 * B, horizon, 0.9 * B, 0.55 * B, target="ink")


def karmesinwald(c):
    """Morax: zwei riesige Karmesinpilze, Ranken, Nyliumboden."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.8 * H / (B / 2)) * (B / 2)
    for sx in (-1, 1):
        x = cx + sx * 4.6 * B
        # Stiel
        pillar(c, x, 0.32 * H, horizon, 0.45 * B, hatch=True, joints=1.0)
        # Hut: gestuft, breit
        cap_bot = 0.32 * H
        pts = [(x - 2.2 * B, cap_bot), (x - 2.2 * B, cap_bot - 0.7 * B), (x - 1.6 * B, cap_bot - 0.7 * B),
               (x - 1.6 * B, cap_bot - 1.3 * B), (x - 0.8 * B, cap_bot - 1.3 * B), (x - 0.8 * B, cap_bot - 1.7 * B)]
        pts = pts + [(2 * x - px, py) for px, py in reversed(pts)] + [pts[0]]
        cap = (np.abs(c.xx - x) < 2.2 * B) & (c.yy < cap_bot) & (c.yy > cap_bot - 0.7 * B)
        cap |= (np.abs(c.xx - x) < 1.6 * B) & (c.yy < cap_bot) & (c.yy > cap_bot - 1.3 * B)
        cap |= (np.abs(c.xx - x) < 0.8 * B) & (c.yy < cap_bot) & (c.yy > cap_bot - 1.7 * B)
        c.ink[cap & straight(H, W, 45 if sx < 0 else 135, c.per * 0.8, 5 * c.k)] = 0.9
        c.ink[poly(H, W, pts, c.lw)] = 1
        # Leuchtpunkte (rot) und haengende Ranken
        for dx in (-1.5, -0.6, 0.6, 1.5):
            c.red[(np.abs(c.xx - (x + dx * B)) < 0.12 * B) & (np.abs(c.yy - (cap_bot - 0.35 * B)) < 0.12 * B)] = 1
        for dx, ln in ((-1.9, 1.6), (-1.2, 2.4), (1.2, 2.4), (1.9, 1.6)):
            xv = x + dx * B
            c.red[seg(H, W, xv, cap_bot, xv, cap_bot + ln * B, 3 * c.k)] = 1
            for yv in np.arange(cap_bot + 0.4 * B, cap_bot + ln * B, 0.5 * B):
                c.red[seg(H, W, xv - 0.12 * B, yv, xv + 0.12 * B, yv, 2.5 * c.k)] = 1
    # kleine Pilze vorn
    for sx in (-1, 1):
        x = cx + sx * 2.2 * B
        c.ink[rect(H, W, x - 0.1 * B, horizon - 0.6 * B, x + 0.1 * B, horizon, c.thin)] = 1
        c.ink[rect(H, W, x - 0.45 * B, horizon - 0.9 * B, x + 0.45 * B, horizon - 0.6 * B, c.thin)] = 1
    c.ink[seg(H, W, 20 * c.k, horizon, W - 20 * c.k, horizon, c.lw)] = 1
    ground = (c.yy > horizon) & c.inner
    c.ink[ground & straight(H, W, 90, c.per * 0.6, 3 * c.k) & (np.mod(c.yy - horizon, 0.6 * B) < 0.25 * B)] = 0.7


def hoellentor(c):
    """Malphas: Rundbogen-Portal (gestuft) mit roter Fuellung, Sockel mit Feuer, Schwarzsteinboden."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B, cx = c.H, c.W, c.B, c.cx
    horizon = round(0.78 * H / (B / 2)) * (B / 2)
    sky = (c.yy < horizon) & c.inner
    c.ink[sky & straight(H, W, 0, c.per * 0.9, 4 * c.k)] = 0.6
    half = 3.2 * B
    steps = [(0.2 * B, 1.0 * B), (0.4 * B, 0.6 * B), (0.6 * B, 0.4 * B), (1.0 * B, 0.3 * B)]
    spring = horizon - 3.6 * B
    a_in = stair(cx, half, spring, steps)
    arch_y = np.full(W, 1e9)
    for (x0, y0), (x1, y1) in zip(a_in, a_in[1:]):
        if abs(y0 - y1) < 1e-6:
            arch_y[int(max(0, min(x0, x1))):int(min(W, max(x0, x1) + 1))] = y0
    portal = (np.abs(c.xx - cx) < half) & (c.yy > arch_y[np.clip(c.xx.astype(int), 0, W - 1)]) & (c.yy < horizon)
    c.ink[portal] = 0
    c.red[portal & straight(H, W, 0, c.per * 1.1, 3.5 * c.k)] = 0.9
    a_out = stair(cx, half + 0.8 * B, spring, [(0.2 * B, 1.3 * B), (0.5 * B, 0.7 * B), (0.7 * B, 0.5 * B), (1.2 * B, 0.4 * B)])
    frame = ~portal & (np.abs(c.xx - cx) < half + 0.8 * B) & (c.yy < horizon)
    ay2 = np.full(W, 1e9)
    for (x0, y0), (x1, y1) in zip(a_out, a_out[1:]):
        if abs(y0 - y1) < 1e-6:
            ay2[int(max(0, min(x0, x1))):int(min(W, max(x0, x1) + 1))] = y0
    frame &= c.yy > ay2[np.clip(c.xx.astype(int), 0, W - 1)]
    c.ink[frame] = 0
    c.ink[frame & straight(H, W, 90, c.per * 0.7, 5 * c.k)] = 0.9
    c.ink[poly(H, W, [(cx - half, horizon)] + a_in + [(cx + half, horizon)], c.lw)] = 1
    c.ink[poly(H, W, [(cx - half - 0.8 * B, horizon)] + a_out + [(cx + half + 0.8 * B, horizon)], c.lw)] = 1
    for sx in (-1, 1):
        x = cx + sx * 5.6 * B
        c.ink[rect(H, W, x - 0.6 * B, horizon - 1.4 * B, x + 0.6 * B, horizon, c.lw)] = 1
        c.ink[rect(H, W, x - 0.75 * B, horizon - 1.6 * B, x + 0.75 * B, horizon - 1.4 * B, c.thin)] = 1
        flame(c, x, horizon - 1.6 * B, 1.4 * B, 1.2 * B)
    floor_tiles(c, horizon, spacing=1.0)


def rahmen(c):
    """Nur der Rahmen: der Hintergrund kommt aus gerenderten Bloecken (0.46)."""


def nachthimmel(c):
    """Mond und Sterne fuer Szenen bei Nacht (der Rest kommt aus gerenderten Bloecken)."""
    seg, poly, rect, straight, stair = _helpers()
    H, W, B = c.H, c.W, c.B
    mx, my = c.W - 3.0 * B, 2.4 * B
    c.ink[poly(H, W, octagon(mx, my, 1.0 * B), c.lw)] = 1
    c.ink[(np.hypot(c.xx - mx - 0.35 * B, c.yy - my) < 0.8 * B) & straight(H, W, 45, c.per * 0.8, 4 * c.k)] = 0.8
    for x, y in ((1.5, 1.5), (3.2, 3.0), (5.0, 1.2), (7.2, 2.2), (9.0, 1.0), (2.2, 4.4), (12.4, 4.2)):
        px, py = x * B, y * B
        c.ink[seg(H, W, px - 0.15 * B, py, px + 0.15 * B, py, 2.5 * c.k)] = 1
        c.ink[seg(H, W, px, py - 0.15 * B, px, py + 0.15 * B, 2.5 * c.k)] = 1
    # Nachthimmel: lockere waagrechte Schraffur
    c.ink[c.inner & (c.yy < 0.6 * H) & straight(H, W, 0, c.per * 1.3, 2.5 * c.k)] = 0.45
    c.ink[np.hypot(c.xx - mx, c.yy - my) < 1.0 * B - 2] = 0
    c.ink[poly(H, W, octagon(mx, my, 1.0 * B), c.lw)] = 1


SCENES = {
    "rahmen": rahmen, "nachthimmel": nachthimmel,
    "kathedrale": kathedrale, "friedhof": friedhof, "himmel": himmel, "kreuzgang": kreuzgang,
    "glockenturm": glockenturm, "altar": altar,
    "lavasee": lavasee, "feuer": feuer, "festung": festung, "seelensand": seelensand,
    "karmesinwald": karmesinwald, "hoellentor": hoellentor,
}
