"""Vorschau der Himmelskathedrale 0.59 (AR1, AR2, AR8, AR9)."""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

COL = {
 'smooth_quartz': (232, 226, 218), 'calcite': (222, 224, 220), 'quartz_bricks': (226, 220, 212), 'quartz_pillar': (236, 230, 222),
 'chiseled_quartz_block': (214, 208, 196), 'gold_block': (246, 200, 60), 'light_blue_concrete': (70, 160, 205),
 'glowstone': (255, 220, 130), 'white_glazed_terracotta': (190, 205, 210), 'light_blue_stained_glass': (110, 170, 220),
 'magenta_stained_glass': (190, 90, 190), 'yellow_stained_glass': (230, 210, 80), 'white_stained_glass': (240, 240, 240),
 'quartz_slab': (232, 226, 218), 'quartz_stairs': (232, 226, 218), 'smooth_quartz_stairs': (228, 222, 214),
 'diorite_wall': (200, 200, 200), 'resin_brick_wall': (246, 200, 60), 'mud_brick_wall': (236, 230, 222), 'birch_stairs': (200, 175, 120), 'white_carpet': (245, 245, 245), 'yellow_carpet': (240, 200, 50),
 'lantern': (255, 190, 90), 'white_candle': (255, 240, 200), 'iron_chain': (90, 95, 100), 'end_rod': (255, 250, 230),
 'oxidized_cut_copper': (82, 160, 130), 'oxidized_cut_copper_stairs': (82, 160, 130), 'lectern': (160, 120, 80),
 'dirt': (130, 95, 65), 'grass_block': (100, 160, 70), 'stripped_birch_log': (200, 185, 140),
 'fr:uriel': (255, 150, 40), 'fr:gabriel': (40, 120, 255), 'fr:player': (230, 40, 40),
}
GLOW = {'glowstone': 0.4, 'lantern': 0.5, 'white_candle': 0.35, 'end_rod': 0.3}
THIN = {'diorite_wall', 'resin_brick_wall', 'mud_brick_wall', 'lantern', 'white_candle', 'iron_chain', 'end_rod'}
SLAB = {'quartz_slab'}
CARPET = {'white_carpet', 'yellow_carpet'}
GAIN = 1.0
FLOOR = 3


def load(path):
    names, idx, rows = [], {}, []
    for line in open(path):
        x, y, z, b = line.split()
        st = ''
        if '[' in b:
            st = b[b.index('['):]
        b = b.split('[')[0].replace('minecraft:', '')
        if b in SLAB and 'type=top' in st:
            b = b + '#top'
        if b not in idx:
            idx[b] = len(names)
            names.append(b)
        rows.append((int(x), int(y), int(z), idx[b]))
    return np.array(rows, dtype=np.int32), names


def base(n):
    return n.split('#')[0]


def figures(path):
    rows = []
    for line in open(path):
        p = line.split()
        if p[0] in ('B', 'C'):
            x, y, z = float(p[1]), float(p[2]), float(p[3])
            for dy in (0, 1):
                rows.append((int(np.floor(x)), int(y) + dy, int(np.floor(z)), 'fr:uriel' if p[0] == 'B' else 'fr:gabriel'))
    return rows


def add(rows, names, extra):
    out = [rows]
    for x, y, z, n in extra:
        if n not in names:
            names.append(n)
        out.append(np.array([[x, y, z, names.index(n)]], dtype=np.int32))
    return np.concatenate(out), names


def render(rows, names, keep=None, view='SE', k=8, title=None, pad=20, bg=(18, 22, 34)):
    r = rows if keep is None else rows[keep(rows[:, 0], rows[:, 1], rows[:, 2])]
    x, y, z, b = r[:, 0].copy(), r[:, 1], r[:, 2].copy(), r[:, 3]
    if view == 'SW':
        x, z = z.copy(), -x
    elif view == 'NW':
        x, z = -x, -z
    elif view == 'NE':
        x, z = -z, x.copy()
    x0, y0, z0 = x.min(), y.min(), z.min()
    X, Y, Z = x - x0 + 1, y - y0 + 1, z - z0 + 1
    occ = np.zeros((X.max() + 2, Y.max() + 2, Z.max() + 2), dtype=bool)
    full = np.array([base(n) not in THIN and base(n) not in SLAB and n not in CARPET for n in names])[b]
    occ[X[full], Y[full], Z[full]] = True
    top = ~occ[X, Y + 1, Z]
    east = ~occ[X + 1, Y, Z]
    south = ~occ[X, Y, Z + 1]
    vis = top | east | south | ~full
    order = np.argsort((x + z) * 4 + y * 2, kind='stable')
    order = order[vis[order]]
    hw, hh, bh = k, k // 2, int(round(k * 1.12))
    sx = (x - z) * hw
    sy = (x + z) * hh - y * bh
    ox, oy = -sx.min() + hw + pad, -sy.min() + bh + pad + (40 if title else 0)
    Wd, Ht = sx.max() + ox + hw + pad, sy.max() + oy + hh * 2 + pad
    img = Image.new('RGB', (int(Wd), int(Ht)), bg)
    glow = Image.new('RGB', img.size, (0, 0, 0))
    d, g = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    rng = np.random.default_rng(1)
    jit = rng.uniform(0.95, 1.05, len(x))
    for i in order:
        n = names[b[i]]
        bn = base(n)
        c = np.array(COL.get(bn, (255, 0, 255)), dtype=float) * jit[i]
        e = GLOW.get(bn, 0)
        px, py = int(sx[i] + ox), int(sy[i] + oy)
        if bn in THIN:
            w = max(1, hw // 3)
            col = tuple(int(min(255, v)) for v in c)
            d.rectangle([px - w, py - bh + hh, px + w, py + hh], fill=col)
            if e:
                g.ellipse([px - hw, py - bh, px + hw, py + hh * 2], fill=tuple(int(v * e) for v in COL[bn]))
            continue
        t0, h = 0, bh
        if bn in SLAB:
            h = bh // 2
            if not n.endswith('#top'):
                t0 = bh - bh // 2
        if n in CARPET:
            h, t0 = max(1, bh // 8), bh - max(1, bh // 8)
        py += t0

        def shade(f):
            return tuple(int(min(255, v * f)) for v in c)
        if top[i] or h != bh:
            d.polygon([(px, py), (px + hw, py + hh), (px, py + 2 * hh), (px - hw, py + hh)], fill=shade(1.0))
        if south[i] or h != bh:
            d.polygon([(px - hw, py + hh), (px, py + 2 * hh), (px, py + 2 * hh + h), (px - hw, py + hh + h)], fill=shade(0.62))
        if east[i] or h != bh:
            d.polygon([(px, py + 2 * hh), (px + hw, py + hh), (px + hw, py + hh + h), (px, py + 2 * hh + h)], fill=shade(0.80))
        if e:
            g.polygon([(px, py), (px + hw, py + hh), (px + hw, py + hh + h), (px, py + 2 * hh + h), (px - hw, py + hh + h),
                       (px - hw, py + hh)], fill=tuple(int(v * e) for v in COL[bn]))
    gl = glow.filter(ImageFilter.GaussianBlur(k * 1.2))
    img = Image.fromarray(np.clip(np.asarray(img).astype(float) + np.asarray(gl).astype(float) * 0.5, 0, 255).astype(np.uint8))
    if title:
        ImageDraw.Draw(img).text((pad, 12), title, fill=(235, 235, 245), font=font(22))
    return img


def font(size):
    for f in ('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf'):
        try:
            return ImageFont.truetype(f, size)
        except OSError:
            pass
    return ImageFont.load_default()


def section_x(rows, names, xc, zr, yr, title, k=8):
    """Laengsschnitt bei x = xc, Blick nach Westen: links Norden (Altar), rechts Sueden (Portal)."""
    r = rows[(rows[:, 0] == xc) & (rows[:, 2] >= zr[0]) & (rows[:, 2] <= zr[1]) & (rows[:, 1] >= yr[0]) & (rows[:, 1] <= yr[1])]
    behind = rows[(rows[:, 0] < xc) & (rows[:, 0] >= xc - 6) & (rows[:, 2] >= zr[0]) & (rows[:, 2] <= zr[1]) & (rows[:, 1] >= yr[0]) & (rows[:, 1] <= yr[1])]
    W, H = (zr[1] - zr[0] + 1) * k + 40, (yr[1] - yr[0] + 1) * k + 60
    img = Image.new('RGB', (W, H), (18, 22, 34))
    d = ImageDraw.Draw(img)
    # Hintergrund (bis 6 Bloecke dahinter), abgedunkelt, naeher = heller
    order = np.argsort(behind[:, 0])
    for xx, y, z, b in behind[order]:
        n = base(names[b])
        f = 0.25 + 0.06 * (6 - (xc - xx))
        c = tuple(int(v * f) for v in COL.get(n, (255, 0, 255)))
        px, py = 20 + (z - zr[0]) * k, 45 + (yr[1] - y) * k
        d.rectangle([px, py, px + k - 1, py + k - 1], fill=c)
    for xx, y, z, b in r:
        n = base(names[b])
        c = COL.get(n, (255, 0, 255))
        px, py = 20 + (z - zr[0]) * k, 45 + (yr[1] - y) * k
        if n in THIN:
            d.rectangle([px + k // 3, py, px + k - k // 3, py + k - 1], fill=c)
        elif n in SLAB:
            top = names[b].endswith('#top')
            d.rectangle([px, py + (0 if top else k // 2), px + k - 1, py + (k // 2 if top else k) - 1], fill=c)
        else:
            d.rectangle([px, py, px + k - 1, py + k - 1], fill=c)
    d.text((20, 10), title, fill=(235, 235, 245), font=font(20))
    return img


def plan(rows, names, ymax, xr, zr, k=6, title=None):
    sel = rows[(rows[:, 1] <= ymax) & (rows[:, 0] >= xr[0]) & (rows[:, 0] <= xr[1]) & (rows[:, 2] >= zr[0]) & (rows[:, 2] <= zr[1])]
    order = np.argsort(sel[:, 1], kind='stable')
    w, h = xr[1] - xr[0] + 1, zr[1] - zr[0] + 1
    top = np.zeros((h, w, 3), dtype=float)
    top[:] = (18, 22, 34)
    for x, y, z, b in sel[order]:
        c = np.array(COL.get(base(names[b]), (255, 0, 255)), dtype=float)
        top[z - zr[0], x - xr[0]] = np.minimum(255, c * (0.62 + 0.016 * max(0, y - FLOOR)))
    img = Image.fromarray(top.astype(np.uint8)).resize((w * k, h * k), Image.NEAREST)
    if title:
        out = Image.new('RGB', (img.width, img.height + 40), (18, 22, 34))
        out.paste(img, (0, 40))
        ImageDraw.Draw(out).text((10, 10), title, fill=(235, 235, 245), font=font(18))
        return out
    return img
