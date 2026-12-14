"""Drei Bildstile fuer Codex-Testbilder (0.45): Tinte (Federzeichnung), Holzschnitt, Pixelart.

Alle Stile bekommen die Puffer aus render.render() und liefern ein RGBA-Bild. Transparente Stellen zeigen spaeter
das Papier der Buchseite.
"""
import math
import numpy as np
from PIL import Image
from scipy import ndimage as ndi

INK = np.array((43, 33, 24), float)        # wie CodexBook.INK
RED = np.array((128, 30, 26), float)       # Rubrik (rote Tinte)
BLACK = np.array((22, 18, 16), float)


def _edges(out, depth_thr=1.5):
    """Kanten zwischen Flaechen (Flaechen-Kennung wechselt) und Umriss."""
    f = out["face"]; m = out["mask"]; d = np.nan_to_num(out["depth"], nan=1e9)
    e = np.zeros_like(m)
    for dy, dx in ((0, 1), (1, 0), (1, 1), (1, -1)):
        f2 = np.roll(np.roll(f, dy, 0), dx, 1)
        d2 = np.roll(np.roll(d, dy, 0), dx, 1)
        n1 = out["nrm"]; n2 = np.roll(np.roll(n1, dy, 0), dx, 1)
        ndiff = 1 - (n1 * n2).sum(-1)
        diff = (f != f2) & ((np.abs(d - d2) > depth_thr) | (ndiff > 0.15))
        e |= diff
    sil = m ^ ndi.binary_erosion(m)
    return e & (m | np.roll(m, 1, 0) | np.roll(m, 1, 1)), sil


def _tone(out):
    """Helligkeit 0 (dunkel) .. 1 (hell), auf die Figur normiert, damit auch dunkler Stein lesbar bleibt."""
    m = out["mask"]
    lum = out["albedo"] @ np.array([0.3, 0.55, 0.15])
    if m.any():
        lo, hi = np.percentile(lum[m], 4), np.percentile(lum[m], 96)
        lumn = np.clip((lum - lo) / max(hi - lo, 1e-3), 0, 1)
    else:
        lumn = lum
    lum_abs = np.clip(lum / 0.55, 0, 1)
    t = out["shade"] * (0.42 + 0.58 * lum_abs) * 0.8 + 0.2 * lumn
    return np.where(m, np.clip(t, 0, 1), 1.0)


def _wobble_lines(H, W, angle_deg, period, width, seed, amp=0.9):
    """Parallele, leicht zitternde Linien wie von Hand (Abstand period, Breite width)."""
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    a = math.radians(angle_deg)
    p = xx * math.cos(a) + yy * math.sin(a)
    q = -xx * math.sin(a) + yy * math.cos(a)
    ph = rng.uniform(0, 2 * math.pi, 3)
    p = p + amp * (np.sin(q / 23 + ph[0]) + 0.6 * np.sin(q / 9.7 + ph[1]) + 0.3 * np.sin(p / 31 + ph[2]))
    f = np.mod(p, period)
    return np.abs(f - period / 2) < width / 2


def _down(rgba, size):
    return np.array(Image.fromarray(rgba.astype(np.uint8), "RGBA").resize(size, Image.LANCZOS))


def _rgba(color, alpha):
    H, W = alpha.shape
    o = np.zeros((H, W, 4))
    o[..., :3] = color
    o[..., 3] = np.clip(alpha, 0, 1) * 255
    return o


def _over(dst, color, cov):
    """Deckt dst (RGBA float) mit Farbe in Deckung cov (0..1)."""
    a0 = dst[..., 3:4] / 255.0
    c = cov[..., None]
    a = c + a0 * (1 - c)
    rgb = (np.array(color, float) * c + dst[..., :3] * a0 * (1 - c)) / np.maximum(a, 1e-6)
    dst[..., :3] = rgb
    dst[..., 3:4] = a * 255
    return dst



# ---------------------------------------------------------------- Tinte: Hintergruende (0.45.2)
def _seg(H, W, x0, y0, x1, y1, w):
    """Maske einer Strecke der Breite w (nur im umgebenden Rechteck gerechnet)."""
    m = np.zeros((H, W), bool)
    xa, xb = int(max(0, min(x0, x1) - w - 1)), int(min(W, max(x0, x1) + w + 2))
    ya, yb = int(max(0, min(y0, y1) - w - 1)), int(min(H, max(y0, y1) + w + 2))
    if xa >= xb or ya >= yb:
        return m
    yy, xx = np.mgrid[ya:yb, xa:xb].astype(float)
    dx, dy = x1 - x0, y1 - y0
    L2 = dx * dx + dy * dy
    t = np.clip(((xx - x0) * dx + (yy - y0) * dy) / L2, 0, 1) if L2 > 0 else 0
    d = np.hypot(xx - (x0 + t * dx), yy - (y0 + t * dy))
    m[ya:yb, xa:xb] = d < w / 2
    return m


def _poly(H, W, pts, w, rng=None, jitter=0.0):
    m = np.zeros((H, W), bool)
    pts = list(pts)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        if rng is not None and jitter:
            x1 += rng.normal(0, jitter); y1 += rng.normal(0, jitter)
        m |= _seg(H, W, x0, y0, x1, y1, w)
    return m


def _pointed(cx, half, y_spring, rise, n=14):
    """Spitzbogen: Punkte von links unten ueber den Scheitel nach rechts unten."""
    left = [(cx - half + half * (1 - math.cos(a)), y_spring - rise * math.sin(a) / math.sin(math.pi / 3))
            for a in np.linspace(0, math.pi / 3, n)]
    right = [(2 * cx - x, y) for x, y in reversed(left)]
    return left + right[1:]


def _straight(H, W, angle_deg, period, width):
    """Gerade, gleichmaessige Schraffur (ohne Zittern)."""
    return _wobble_lines(H, W, angle_deg, period, width, 0, amp=0.0)


def _rect(H, W, x0, y0, x1, y1, w):
    return _poly(H, W, [(x0, y0), (x1, y0), (x1, y1), (x0, y1), (x0, y0)], w)


def _stair_arch(cx, half, y_spring, steps):
    """Treppenbogen im Blockraster: steps = Liste (Breite nach innen, Hoehe nach oben) je Stufe, von aussen nach
    innen. Liefert die linke Haelfte bis zur Mitte und gespiegelt die rechte – exakt symmetrisch."""
    x, y = cx - half, y_spring
    left = [(x, y)]
    for dx, dy in steps:
        y -= dy; left.append((x, y))
        x += dx; left.append((x, y))
    left.append((cx, y))
    right = [(2 * cx - px, py) for px, py in reversed(left)]
    return left + right[1:]


def _ink_background(kind, H, W, k, seed):
    """Hintergrund als Federzeichnung, gerade und spiegelsymmetrisch im Blockraster (0.45.3):
    (Deckung braune Tinte, Deckung rote Tinte), beides 0..1."""
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    ink = np.zeros((H, W)); red = np.zeros((H, W))
    lw, thin = 4.5 * k, 3.0 * k
    per = 19.0 * k
    cx = W / 2
    B = W / 14.0                                       # ein "Block" im Bild
    # Rahmen: doppelte Linie
    ink[_rect(H, W, 6 * k, 6 * k, W - 6 * k, H - 6 * k, 6 * k)] = 1
    ink[_rect(H, W, 17 * k, 17 * k, W - 17 * k, H - 17 * k, 3 * k)] = 1
    inner = (xx > 20 * k) & (xx < W - 20 * k) & (yy > 20 * k) & (yy < H - 20 * k)

    if kind == "kloster":
        horizon = round(0.78 * H / (B / 2)) * (B / 2)
        xl, xr = cx - 5.5 * B, cx + 5.5 * B             # Saeulenmitten
        spring = horizon - 5 * B
        # Wand: regelmaessiges Quadermauerwerk (halbe Bloecke hoch, versetzte Fugen, symmetrisch zur Mitte)
        row = 0
        y = horizon
        while y > 20 * k:
            y2 = y - B / 2
            ink[_seg(H, W, 20 * k, y2, W - 20 * k, y2, thin)] = 0.55
            off = 0.5 if row % 2 else 0.0
            j = 0
            while (j + off) * B < W / 2:
                for sx in (-1, 1):
                    x = cx + sx * (j + off) * B
                    ink[_seg(H, W, x, y2, x, y, thin)] = 0.55
                j += 1
            y, row = y2, row + 1
        # zwei Fenster mit Treppenbogen, gespiegelt
        for sx in (-1, 1):
            wx = cx + sx * 3 * B
            half, bot, top = 0.75 * B, horizon - 1.5 * B, horizon - 5.5 * B
            arch = _stair_arch(wx, half, top, [(0.25 * B, 0.25 * B), (0.25 * B, 0.25 * B)])
            outline = [(wx - half, bot)] + arch + [(wx + half, bot), (wx - half, bot)]
            win = (np.abs(xx - wx) < half) & (yy < bot) & (yy > top - 0.5 * B)
            ink[win] = 0
            ink[_poly(H, W, outline, lw)] = 1
            ink[_seg(H, W, wx, top - 0.5 * B, wx, bot, thin)] = 1                   # Mittelpfosten
            ink[_seg(H, W, wx - half, top + 1.5 * B, wx + half, top + 1.5 * B, thin)] = 1
            for d in (-0.4, 0.4):                                                  # senkrechte Lichtstrahlen
                ink[_seg(H, W, wx + d * B, bot + 0.15 * B, wx + d * B, horizon - 0.1 * B, 1.8 * k)] = 0.55
        # Arkade vorn: zwei Saeulen und Treppenbogen als Doppellinie
        for x in (xl, xr):
            for d in (-0.3 * B, 0.3 * B):
                ink[_seg(H, W, x + d, spring, x + d, horizon, lw)] = 1
            ink[_rect(H, W, x - 0.5 * B, spring - 0.3 * B, x + 0.5 * B, spring, lw)] = 1     # Kapitell
            ink[_rect(H, W, x - 0.5 * B, horizon - 0.3 * B, x + 0.5 * B, horizon, lw)] = 1   # Basis
        steps = [(0.5 * B, 1.0 * B), (0.5 * B, 0.75 * B), (1.0 * B, 0.5 * B), (1.5 * B, 0.5 * B)]
        a_out = _stair_arch(cx, (xr - xl) / 2 + 0.3 * B, spring - 0.3 * B, steps)
        a_in = _stair_arch(cx, (xr - xl) / 2 - 0.3 * B, spring - 0.3 * B, [(dx, dy) for dx, dy in steps])
        ink[_poly(H, W, a_out, lw)] = 1
        ink[_poly(H, W, a_in, lw)] = 1
        # Flaechen ausserhalb des Bogens: gerade Schraffur, links / und rechts \ (spiegelbildlich)
        ys_arch = np.full(W, -1.0)
        pts = a_out
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if abs(y0 - y1) < 1e-6:                                                # waagrechte Stufe
                lo, hi = int(max(0, min(x0, x1))), int(min(W, max(x0, x1) + 1))
                ys_arch[lo:hi] = y0
        arch_y = ys_arch[np.clip(xx.astype(int), 0, W - 1)]
        within = (xx > xl - 0.3 * B) & (xx < xr + 0.3 * B)
        outside = ((within & (yy < arch_y)) | ~within) & (yy < horizon) & inner
        left = xx < cx
        ink[outside & left & _straight(H, W, 45, per, 5.5 * k)] = 0.9
        ink[outside & ~left & _straight(H, W, 135, per, 5.5 * k)] = 0.9
        # Fliesenboden in Fluchtpunktperspektive (symmetrisch zur Mitte)
        ink[_seg(H, W, 20 * k, horizon, W - 20 * k, horizon, lw)] = 1
        vy = horizon - 4 * B
        for j in range(-7, 8):
            xb = cx + j * 1.4 * B
            t = (horizon - vy) / (H - vy)
            ink[_seg(H, W, cx + (xb - cx) * t, horizon, xb, H, thin) & inner] = 0.8
        for f in (0.12, 0.3, 0.55):
            y = horizon + f * (H - horizon)
            ink[_seg(H, W, 20 * k, y, W - 20 * k, y, thin) & inner] = 0.8
    elif kind == "nether":
        ground = round(0.8 * H / (B / 2)) * (B / 2)
        lava_y = ground + 0.75 * B
        # Felsdecke: Stufenprofil im Blockraster, spiegelsymmetrisch, darueber gerade Kreuzschraffur
        prof = [2.0, 2.0, 1.5, 1.5, 1.0, 1.5, 1.0]          # Deckenunterkante in Bloecken, von aussen zur Mitte
        prof = prof + prof[::-1]
        ceil_y = np.zeros(W)
        pts = []
        for i, h in enumerate(prof):
            x0, x1 = i * B, (i + 1) * B
            y = 20 * k + h * B
            ceil_y[int(x0):int(min(W, x1 + 1))] = y
            pts += [(x0, y), (x1, y)]
        cy = ceil_y[np.clip(xx.astype(int), 0, W - 1)]
        rock = (yy < cy) & inner
        ink[rock & (_straight(H, W, 45, per * 0.8, 6 * k) | _straight(H, W, 135, per * 0.8, 6 * k))] = 0.95
        ink[_poly(H, W, pts, lw) & inner] = 1
        # Tropfsteine als Bloecke (gespiegelt)
        for sx in (-1, 1):
            for off, hgt in ((2.5, 1.5), (4.5, 1.0)):
                x = cx + sx * off * B
                top = ceil_y[int(np.clip(x, 0, W - 1))]
                for i in range(int(hgt * 2)):
                    w = (0.5 - i * 0.12) * B
                    y0 = top + i * 0.5 * B
                    r = _rect(H, W, x - w / 2, y0, x + w / 2, y0 + 0.5 * B, thin)
                    ink[r] = 1
                    ink[(np.abs(xx - x) < w / 2) & (yy > y0) & (yy < y0 + 0.5 * B) & _straight(H, W, 90, per * 0.6, 4 * k)] = 0.9
        # Basaltsaeulen links und rechts (gerade, gleiche Fugen)
        for sx in (-1, 1):
            x0, x1 = sorted((cx + sx * 5.5 * B, cx + sx * 6.6 * B))
            col = (xx > x0) & (xx < x1) & (yy < ground) & inner
            ink[col & _straight(H, W, 90, per * 0.7, 5 * k)] = 0.9
            for x in (x0, x1):
                ink[_seg(H, W, x, 20 * k, x, ground, lw)] = 1
            for yj in np.arange(ground - 2 * B, 30 * k, -2 * B):
                ink[_seg(H, W, x0, yj, x1, yj, thin)] = 1
        # Feuerzungen (rote Tinte) als gestufte Flammen, gespiegelt
        for off in (-3.2, -1.4, 1.4, 3.2):
            x = cx + off * B
            levels = [(0.9, 0.0), (0.6, 0.5), (0.35, 1.0), (0.15, 1.5)]        # (Breite, Hoehe) in Bloecken
            pts = []
            for w, h in levels:
                pts.append((x - w / 2 * B, ground - h * B)); pts.append((x - w / 2 * B, ground - (h + 0.5) * B))
            pts.append((x, ground - 2.2 * B))
            pts += [(2 * x - px, py) for px, py in reversed(pts[:-1])]
            red[_poly(H, W, pts, thin)] = 1
        # Boden: gerade Kante, darunter Steinfugen, vorn Lava in geraden Strichreihen
        ink[_seg(H, W, 20 * k, ground, W - 20 * k, ground, lw)] = 1
        for j in range(-7, 8):
            x = cx + j * B
            ink[_seg(H, W, x, ground, x, lava_y, thin) & inner] = 0.8
        ink[_seg(H, W, 20 * k, lava_y, W - 20 * k, lava_y, thin)] = 1
        for i, y in enumerate(np.arange(lava_y + 0.35 * B, H - 20 * k, 0.35 * B)):
            dash = np.mod(xx - cx + (0.5 * B if i % 2 else 0), B) < 0.6 * B
            red[(np.abs(yy - y) < 2.2 * k) & dash & inner] = 1
        # Glutfunken: feste, gespiegelte Punkte
        for dx, y in ((1.0, 0.35), (2.2, 0.5), (3.6, 0.3), (4.4, 0.6), (2.8, 0.68), (0.6, 0.62), (4.9, 0.42)):
            for sx in (-1, 1):
                x = cx + sx * dx * B
                red[(np.abs(xx - x) < 3 * k) & (np.abs(yy - y * H) < 3 * k)] = 1
    else:                                                    # weitere Szenen (0.45.5)
        import ink_bg
        ink_bg.SCENES[kind](ink_bg.Ctx(H=H, W=W, k=k, B=B, cx=cx, xx=xx, yy=yy, inner=inner, lw=lw, thin=thin,
                                       per=per, ink=ink, red=red))
    return ink, red


# ====================================================================== Tinte (Federzeichnung)
def tinte(out, size, accent=None, seed=1, ground=True, background=None, tone=1.0, shadow=True, detail=0.0,
          face_raster=False):
    """Federzeichnung in brauner Tinte auf transparentem Grund (das Buchpapier scheint durch).
    accent: Maske fuer rote Tinte (z. B. Glutadern), optional.
    background: None oder 'kloster' / 'nether' – ebenfalls als Federzeichnung mit Rahmen (0.45.2).
    tone: < 1 schraffiert dunkler (heller Stein der Engel, 0.45.4)."""
    H, W = out["mask"].shape
    k = H / 830.0
    bg_img = None
    if background:
        bink, bred = _ink_background(background, H, W, k, seed + 20)
        halo = ndi.binary_dilation(out["mask"], iterations=max(1, int(9 * k)))
        bg_img = _rgba(INK, np.zeros((H, W)))
        bg_img = _over(bg_img, INK, np.where(halo, 0, bink))
        bg_img = _over(bg_img, RED, np.where(halo, 0, bred) * 0.95)
        ground = False
    e, sil = _edges(out)
    t = _tone(out) ** (1.0 / tone) if tone != 1.0 else _tone(out)
    m = out["mask"]
    per, wid = 19.0 * k, 6.5 * k
    cov = np.zeros((H, W))
    fm = out.get("figmask", m)
    props = m & ~fm
    if props.any():
        # 0.46.1: Requisiten anders schraffiert als die Figur (waagrecht/senkrecht statt schraeg), heller,
        # und ein freier Rand um die Figur – so hebt sie sich deutlich ab.
        tp = 0.35 + 0.65 * _tone(out)
        cov[props & (tp < 0.7) & _wobble_lines(H, W, 0, per * 1.1, wid * 0.8, seed + 7, amp=0.4)] = 0.75
        cov[props & (tp < 0.45) & _wobble_lines(H, W, 90, per * 1.1, wid * 0.8, seed + 8, amp=0.4)] = 0.8
        cov[props & (tp < 0.2)] = 0.85
        pe = e & props
        cov[ndi.binary_dilation(pe, iterations=max(1, int(1.5 * k)))] = 1
        psil = props ^ ndi.binary_erosion(props)
        cov[ndi.binary_dilation(psil, iterations=max(1, int(2.5 * k)))] = 1
        ring = ndi.binary_dilation(fm, iterations=max(1, int(7 * k))) & ~fm
        cov[ring] = 0
        if bg_img is not None:
            bg_img[ring, 3] = 0
        # Tonwerte der Figur fuer sich normieren
        tf = _tone(dict(out, mask=fm))
        t = tf ** (1.0 / tone) if tone != 1.0 else tf
    if face_raster:
        # 0.46.4: eigenes Raster je Flaechenrichtung, damit Kanten auch bei dunklem Stein sichtbar bleiben
        n = out["nrm"]
        ax, ay, az = np.abs(n[..., 0]), np.abs(n[..., 1]), np.abs(n[..., 2])
        top = fm & (ay >= ax) & (ay >= az)
        side = fm & ~top & (ax > az)
        front = fm & ~top & ~side
        cov[top & (t < 0.7) & _wobble_lines(H, W, 0, per * 1.2, wid * 0.9, seed)] = 0.85
        cov[front & (t < 0.75) & _wobble_lines(H, W, 60, per, wid, seed + 1)] = 0.9
        cov[front & (t < 0.38) & _wobble_lines(H, W, -30, per * 1.1, wid, seed + 2)] = 0.9
        cov[side & (t < 0.8) & _wobble_lines(H, W, 90, per * 0.8, wid * 1.1, seed + 3)] = 0.92
        cov[side & (t < 0.35) & _wobble_lines(H, W, 0, per * 0.9, wid, seed + 4)] = 0.92
    else:
        # Figur: Schraffur in drei Lagen (schraeg)
        cov[fm & (t < 0.62) & _wobble_lines(H, W, 52, per, wid, seed)] = 0.9
        cov[fm & (t < 0.42) & _wobble_lines(H, W, -38, per, wid, seed + 1)] = 0.92
        cov[fm & (t < 0.26) & _wobble_lines(H, W, 8, per, wid, seed + 2)] = 0.95
        cov[fm & (t < 0.13)] = 0.92
    # Linien: innen mittel, Umriss kraeftig
    cov[ndi.binary_dilation(e & fm, iterations=max(1, int(2 * k)))] = 1
    if not props.any():
        cov[ndi.binary_dilation(sil, iterations=max(1, int(4.5 * k)))] = 1
    else:
        fsil = fm ^ ndi.binary_erosion(fm)
        cov[ndi.binary_dilation(fsil, iterations=max(1, int(4.5 * k)))] = 1
    if detail:
        # Einzelheiten der Textur (Gesicht, Ruestung, Gewand) als feine Striche
        lum = out["albedo"] @ np.array([0.3, 0.55, 0.15])
        g = np.hypot(ndi.sobel(lum, 0), ndi.sobel(lum, 1))
        d = fm & (g > detail) & ~ndi.binary_dilation(fm ^ ndi.binary_erosion(fm), iterations=int(3 * k))
        cov[ndi.binary_dilation(d, iterations=max(1, int(1 * k)))] = np.maximum(cov[ndi.binary_dilation(d, iterations=max(1, int(1 * k)))], 0.9)
    img = _rgba(INK, np.zeros((H, W))) if bg_img is None else bg_img
    img = _over(img, INK, cov)
    if accent is not None:
        acc = ndi.binary_dilation(accent & m, iterations=max(1, int(1.2 * k)))
        img = _over(img, RED, acc * 0.95)
    if shadow and (ground or bg_img is not None):
        # Bodenlinie und Schatten unter den Fuessen (mit Hintergrund nur der Schatten)
        ys = np.where(m.any(1))[0]
        xs = np.where(m.any(0))[0]
        if len(ys):
            yb = ys.max()
            yy, xx = np.mgrid[0:H, 0:W]
            cx, rx = (xs.min() + xs.max()) / 2, (xs.max() - xs.min()) * 0.55
            ell = ((xx - cx) / rx) ** 2 + ((yy - yb) / (rx * 0.12)) ** 2 < 1
            sh = ell & ~m & _wobble_lines(H, W, 0, per * 0.9, wid, seed + 3)
            img = _over(img, INK, sh * 0.8)
            for i, (dx0, dx1, dy) in enumerate(() if bg_img is not None else ((-1.25, 1.2, 0.0), (-0.95, 0.75, 0.035), (-0.5, 0.2, 0.07))):
                line = (np.abs(yy - (yb + dy * W + 4 * k)) < 2.4 * k) & (xx > cx + dx0 * rx) & (xx < cx + dx1 * rx) & ~m
                img = _over(img, INK, line * 0.85)
    if background:
        # Rahmen zuletzt (0.46): alles ausserhalb abschneiden, Doppellinie obenauf
        yy, xx = np.mgrid[0:H, 0:W]
        outside = (xx < 20 * k) | (xx >= W - 20 * k) | (yy < 20 * k) | (yy >= H - 20 * k)
        img[outside, 3] = 0
        fr = _rect(H, W, 6 * k, 6 * k, W - 6 * k, H - 6 * k, 6 * k) | _rect(H, W, 17 * k, 17 * k, W - 17 * k, H - 17 * k, 3 * k)
        img = _over(img, INK, fr.astype(float))
    return _down(img, size)


# ====================================================================== Holzschnitt
def holzschnitt(out, size, background="rays", seed=2, center=None):
    """Schwarz-weisser Holzschnitt mit Rahmen. Hintergrund: 'rays' (Strahlenkranz) oder 'flames' (Hoellenfeuer)."""
    H, W = out["mask"].shape
    k = H / 830.0
    m = out["mask"]
    e, sil = _edges(out)
    t = _tone(out)
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    black = np.zeros((H, W), bool)

    # Figur: Linienbreite waechst mit der Dunkelheit; Richtung je Flaechenausrichtung
    n = out["nrm"]
    ang = np.where(np.abs(n[..., 0]) > 0.55, 70.0, np.where(np.abs(n[..., 1]) > 0.55, 0.0, 20.0))
    per = 21.0 * k
    for a in (70.0, 0.0, 20.0):
        aa = math.radians(a)
        p = xx * math.cos(aa) + yy * math.sin(aa)
        f = np.abs(np.mod(p, per) - per / 2) / (per / 2)      # 0 Mitte der Linie .. 1 Rand
        d = 1 - t
        lines = f < np.clip(d * 1.25 - 0.08, 0, 1)
        black |= m & (ang == a) & lines
    black |= m & (t < 0.16)
    black &= ~(m & (t > 0.9))
    black |= ndi.binary_dilation(e, iterations=max(1, int(2.5 * k)))
    black |= ndi.binary_dilation(sil, iterations=max(1, int(5 * k)))

    # Hintergrund
    bg = np.zeros((H, W), bool)
    if center is None:
        ys = np.where(m.any(1))[0]; xs = np.where(m.any(0))[0]
        center = ((xs.min() + xs.max()) / 2, ys.min() + (ys.max() - ys.min()) * 0.18)
    cx, cy = center
    if background == "rays":
        r = np.hypot(xx - cx, yy - cy)
        th = np.arctan2(yy - cy, xx - cx)
        nray = 44
        wedge = np.abs(np.mod(th * nray / (2 * math.pi), 1) - 0.5) < 0.5 * np.clip(r / (H * 1.4), 0.04, 0.36)
        bg |= wedge & (r > H * 0.09)
        bg |= (np.abs(r - H * 0.075) < 4 * k)                 # Nimbus
        ground = yy > H * 0.9
        bg = np.where(ground, _wobble_lines(H, W, 0, 16 * k, 6 * k, seed), bg)
    elif background == "flames":
        rng = np.random.default_rng(seed)
        fl = np.zeros((H, W), bool)
        for i in range(17):
            x0 = rng.uniform(-0.05, 1.05) * W; hgt = rng.uniform(0.25, 0.62) * H; wid = rng.uniform(0.05, 0.09) * W
            ph = rng.uniform(0, 6.28)
            yrel = (H - yy) / hgt                                # 0 unten .. 1 Spitze
            xc = x0 + np.sin(yrel * 4.2 + ph) * wid * 0.55 * yrel
            half = wid * np.clip(1 - yrel, 0, 1) ** 0.8
            fl |= (yrel > 0) & (yrel < 1) & (np.abs(xx - xc) < half)
        sky = ~fl
        # Himmel schwarz mit weissen Schnittlinien (Rauch), Flammen weiss mit schwarzen Linien
        smoke = _wobble_lines(H, W, 0, 30 * k, 4 * k, seed + 1, amp=9) & (yy < H * 0.55)
        bg = sky & ~smoke
        fl_edge = fl ^ ndi.binary_erosion(fl, iterations=max(1, int(4 * k)))
        bg |= fl_edge | (fl & _wobble_lines(H, W, 90, 18 * k, 4 * k, seed + 2, amp=6) & (yy > H * 0.8))
    # Figur freistellen (weisser Rand um den Umriss)
    halo = ndi.binary_dilation(m, iterations=max(1, int(9 * k)))
    bg &= ~halo
    black |= bg

    # Rahmen: dicke Leiste aussen, feine Linie innen
    b1, b2, b3 = int(14 * k), int(22 * k), int(26 * k)
    frame = (xx < b1) | (xx >= W - b1) | (yy < b1) | (yy >= H - b1)
    inner = ((xx >= b2) & (xx < b3)) | ((xx >= W - b3) & (xx < W - b2)) | ((yy >= b2) & (yy < b3)) | ((yy >= H - b3) & (yy < H - b2))
    inner &= (xx >= b2) & (xx < W - b2) & (yy >= b2) & (yy < H - b2)
    gap = ~frame & ((xx < b3) | (xx >= W - b3) | (yy < b3) | (yy >= H - b3))
    black &= ~gap
    black |= frame | inner

    # leichte Unregelmaessigkeit des Drucks
    rng = np.random.default_rng(seed + 9)
    speck = ndi.gaussian_filter(rng.random((H, W)), 2.5 * k) > 0.62
    cov = black.astype(float) * np.where(speck & ~frame, 0.82, 1.0)
    img = _rgba(BLACK, cov)
    return _down(img, size)


# ====================================================================== Pixelart
def _bg_pixel(kind, W, H, seed=3):
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W]
    img = np.zeros((H, W, 3))
    if kind == "kloster":
        # Klosterwand aus Kalkstein-Quadern, Spitzbogenfenster mit Licht, Fliesenboden
        wall = np.array((112, 108, 100), float)
        img[:] = wall + rng.normal(0, 5, (H, W, 1))
        brick = ((yy % 8 == 0) | (((xx + (yy // 8) % 2 * 6) % 12) == 0))
        img[brick] -= 18
        for wx in (0.2, 0.8):
            cx = W * wx; top = H * 0.16; bot = H * 0.56; hw = W * 0.085
            arch = (yy > top + hw) | (np.hypot((xx - cx) / hw, (yy - (top + hw)) / hw) < 1) & (yy <= top + hw)
            win = (np.abs(xx - cx) < hw) & (yy > top) & (yy < bot) & (arch | (yy > top + hw))
            g = np.clip((yy - top) / (bot - top), 0, 1)[..., None]
            light = np.array((236, 220, 160)) * (1 - g) + np.array((150, 182, 214)) * g
            img = np.where(win[..., None], light, img)
            frame = ndi.binary_dilation(win, iterations=1) & ~win
            img[frame] = (74, 70, 66)
            img[win & (np.abs(xx - cx) < 0.6)] = (90, 86, 80)   # Mittelpfosten
        floor = yy > H * 0.8
        tile = ((xx // 8 + yy // 4) % 2 == 0)
        img[floor] = np.where(tile[floor][:, None], (96, 84, 72), (122, 112, 98))
        img[(yy >= int(H * 0.8)) & (yy < int(H * 0.8) + 1)] = (70, 64, 58)
        # Lichtschein aufs Bild
        for wx in (0.2, 0.8):
            d = np.hypot(xx - W * wx, (yy - H * 0.36) * 0.8)
            img += (np.clip(1 - d / (W * 0.4), 0, 1) ** 2)[..., None] * np.array((40, 34, 14))
    elif kind == "nether":
        g = (yy / H)[..., None]
        img[:] = np.array((40, 8, 10)) * (1 - g) + np.array((112, 22, 18)) * g
        img += rng.normal(0, 4, (H, W, 1))
        # Basaltsaeulen im Hintergrund
        for cx, w, top in ((0.08, 7, 0.25), (0.92, 8, 0.15), (0.78, 5, 0.45), (0.2, 5, 0.5)):
            col = (np.abs(xx - W * cx) < w / 2) & (yy > H * top)
            img[col] = np.array((38, 34, 40)) + rng.normal(0, 4, (col.sum(), 1))
            img[col & (np.abs(xx - W * cx) < 1)] += 10
        # Lavasee
        lava = yy > H * 0.82
        wave = np.sin(xx / 3.0 + yy) > 0.3
        img[lava] = np.where(wave[lava][:, None], (240, 132, 30), (206, 72, 18))
        img[(yy >= int(H * 0.82)) & (yy < int(H * 0.82) + 1)] = (255, 196, 70)
        # Glut-Funken
        sp = rng.random((H, W)) < 0.01
        img[sp & (yy < H * 0.8)] = (255, 160, 60)
        glow = np.clip((yy - H * 0.55) / (H * 0.3), 0, 1)[..., None]
        img += glow * np.array((50, 14, 0))
    elif kind == "nacht":
        g = (yy / H)[..., None]
        img[:] = np.array((18, 22, 48)) * (1 - g) + np.array((52, 58, 96)) * g
        sp = rng.random((H, W)) < 0.012
        img[sp & (yy < H * 0.6)] = (230, 230, 210)
        moon = np.hypot(xx - W * 0.8, yy - H * 0.2) < W * 0.07
        img[moon] = (236, 232, 200)
    elif kind == "himmel":
        g = (yy / H)[..., None]
        img[:] = np.array((120, 168, 222)) * (1 - g) + np.array((250, 236, 196)) * g
        # Wolkenbaender (Bloecke wie in Minecraft, 4er-Raster)
        for cy, amp, ph, col in ((0.18, 3, 0.0, (246, 248, 252)), (0.34, 4, 1.7, (236, 238, 246)), (0.88, 5, 3.1, (250, 250, 252))):
            top = H * cy + amp * np.sin(xx / 7.0 + ph) + 2 * np.sin(xx / 3.1 + ph * 2)
            top = (np.round(top / 2) * 2)
            band = (yy > top) & (yy < top + H * 0.07 + 3 * np.sin(xx / 5.0 + ph))
            img[band] = col
            img[band & (yy > top + H * 0.045)] = np.array(col) - 18
        # Lichtstrahlen
        d = np.abs(np.arctan2(xx - W / 2, (yy + H * 0.6)))
        rays = (np.mod(d * 14, 1) < 0.35) & (yy < H * 0.75)
        img[rays] = img[rays] * 0.85 + np.array((255, 240, 180)) * 0.15
    elif kind == "hoelle":
        g = (yy / H)[..., None]
        img[:] = np.array((26, 6, 8)) * (1 - g) + np.array((120, 26, 14)) * g
        img += rng.normal(0, 3, (H, W, 1))
        # Rauchschwaden
        for cy, ph in ((0.12, 0.4), (0.27, 2.2)):
            band = np.abs(yy - (H * cy + 3 * np.sin(xx / 8.0 + ph))) < 2.5
            img[band] = img[band] * 0.6 + np.array((60, 40, 40)) * 0.4
        # riesige Randmauern links und rechts
        for side in (0, 1):
            wall = (xx < W * 0.07 + 2 * np.sin(yy / 6.0)) if side == 0 else (xx > W * 0.93 + 2 * np.sin(yy / 5.0))
            img[wall] = np.array((30, 26, 32)) + rng.normal(0, 4, (wall.sum(), 1))
        lava = yy > H * 0.86
        wave = np.sin(xx / 2.6 + yy * 1.3) > 0.25
        img[lava] = np.where(wave[lava][:, None], (246, 140, 32), (210, 70, 16))
        sp = rng.random((H, W)) < 0.012
        img[sp & (yy < H * 0.84)] = (255, 170, 70)
    return np.clip(img, 0, 255)


def pixelart(out, size, background="kloster", colors=40, seed=3, frame=(58, 40, 26), brighten=1.08, frame_px=2):
    """Pixelart im Minecraft-Look: Figur aus dem Render gemittelt und auf wenige Farben gebracht, 1 Pixel Umriss,
    Hintergrund handgemalt, Holzrahmen. size = Zielgroesse in Pixeln (1 Pixel = 1 GUI-Pixel im Buch)."""
    W, H = size
    Hs, Ws = out["mask"].shape
    f = Hs // H
    m = out["mask"][:H * f, :W * f].reshape(H, f, W, f).mean((1, 3))
    rgb = out["rgb"][:H * f, :W * f].reshape(H, f, W, f, 3)
    mm = out["mask"][:H * f, :W * f].reshape(H, f, W, f)[..., None]
    col = (rgb * mm).sum((1, 3)) / np.maximum(mm.sum((1, 3)), 1)
    fig = m > 0.45
    e, _ = _edges(out)
    ed = e[:H * f, :W * f].reshape(H, f, W, f).mean((1, 3))
    sh = out["shade"][:H * f, :W * f].reshape(H, f, W, f).mean((1, 3))
    col = col * (0.75 + 0.5 * (sh / max(sh[fig].mean() if fig.any() else 1, 1e-3) - 1))[..., None].clip(0.5, 1.4)
    col = col * np.where(ed > 0.18, 0.72, 1.0)[..., None]
    col = col * 255 * brighten
    # Farbreduktion nur fuer die Figur
    q = Image.fromarray(np.clip(col, 0, 255).astype(np.uint8)).quantize(colors=colors, method=Image.MEDIANCUT, dither=Image.NONE)
    col = np.array(q.convert("RGB")).astype(float)
    bg = _bg_pixel(background, W, H, seed)
    img = np.where(fig[..., None], col, bg)
    # Umriss: Hintergrundpixel neben der Figur
    ring = ndi.binary_dilation(fig) & ~fig
    img[ring] = img[ring] * 0.25 + np.array((16, 12, 12)) * 0.75
    # Rahmen
    if frame_px > 0:
        fp = frame_px
        fr = np.zeros((H, W), bool)
        fr[:fp, :] = fr[-fp:, :] = fr[:, :fp] = fr[:, -fp:] = True
        img[fr] = frame
        img[0, :] = img[-1, :] = img[:, 0] = img[:, -1] = np.array(frame) * 0.6
    o = np.zeros((H, W, 4), np.uint8)
    o[..., :3] = np.clip(img, 0, 255)
    o[..., 3] = 255
    return o
