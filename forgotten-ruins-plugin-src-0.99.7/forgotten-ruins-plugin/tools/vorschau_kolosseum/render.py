"""Isometrische Vorschau der Blockliste (x y z block)."""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

COL = {
    'blackstone': (46, 40, 46), 'polished_blackstone': (58, 54, 63), 'polished_blackstone_bricks': (52, 47, 55),
    'cracked_polished_blackstone_bricks': (47, 41, 47), 'chiseled_polished_blackstone': (62, 57, 66),
    'gilded_blackstone': (120, 88, 40), 'deepslate': (80, 80, 84), 'deepslate_bricks': (74, 74, 75),
    'cracked_deepslate_bricks': (66, 66, 68), 'deepslate_tiles': (58, 58, 60), 'cracked_deepslate_tiles': (54, 54, 56),
    'cobbled_deepslate': (82, 82, 86), 'polished_deepslate': (78, 79, 80), 'chiseled_deepslate': (58, 58, 58),
    'smooth_basalt': (76, 76, 83), 'basalt': (84, 84, 90), 'polished_basalt': (108, 108, 112),
    'nether_bricks': (52, 26, 31), 'cracked_nether_bricks': (46, 23, 27), 'chiseled_nether_bricks': (56, 28, 33),
    'red_nether_bricks': (96, 12, 14), 'netherrack': (104, 42, 42), 'soul_soil': (82, 63, 51), 'soul_sand': (84, 64, 52),
    'gravel': (128, 123, 122), 'magma_block': (190, 84, 30), 'lava': (240, 120, 24), 'fire': (255, 190, 60),
    'bone_block': (214, 209, 182), 'nether_wart_block': (130, 8, 6), 'red_concrete': (160, 38, 36),
    'redstone_block': (235, 30, 10), 'blackstone_wall': (46, 40, 46), 'soul_lantern': (90, 220, 230),
    'polished_blackstone_brick_slab': (52, 47, 55), 'polished_blackstone_slab': (66, 62, 72),
    'cobbled_deepslate_slab': (82, 82, 86), 'blackstone_slab': (46, 40, 46), 'lava_cauldron': (230, 110, 30),
    'black_concrete': (12, 12, 16), 'iron_bars': (136, 139, 135),
    'fr:statue': (150, 70, 60), 'fr:satan': (150, 150, 155), 'fr:satanhead': (175, 60, 55), 'fr:horn': (225, 220, 195),
    'fr:player': (60, 200, 255),
}
GLOW = {'lava': 1.0, 'fire': 1.0, 'magma_block': 0.45, 'soul_lantern': 0.9, 'redstone_block': 0.8, 'lava_cauldron': 0.8}
THIN = {'blackstone_wall', 'fire', 'soul_lantern'}
SLAB_TOP = {'polished_blackstone_brick_slab', 'polished_blackstone_slab'}
SLAB_BOT = {'cobbled_deepslate_slab', 'blackstone_slab'}
GAIN = 1.45


def load(path):
    names, idx, rows = [], {}, []
    for line in open(path):
        x, y, z, b = line.split()
        b = b.split('[')[0].replace('minecraft:', '')
        if b not in idx:
            idx[b] = len(names)
            names.append(b)
        rows.append((int(x), int(y), int(z), idx[b]))
    return np.array(rows, dtype=np.int32), names


def render(rows, names, keep=None, view='SE', k=8, title=None, pad=20, ground_fade=True):
    """view: Blickrichtung der Kamera steht in SE/SW/NE/NW (Kamera dort, schaut zur Mitte)."""
    r = rows if keep is None else rows[keep(rows[:, 0], rows[:, 1], rows[:, 2])]
    x, y, z, b = r[:, 0].copy(), r[:, 1], r[:, 2].copy(), r[:, 3]
    # in ein Achsenkreuz drehen, in dem die Kamera bei +x, +z steht
    if view == 'SW':
        x, z = z.copy(), -x
    elif view == 'NW':
        x, z = -x, -z
    elif view == 'NE':
        x, z = -z, x.copy()
    x0, y0, z0 = x.min(), y.min(), z.min()
    X, Y, Z = x - x0 + 1, y - y0 + 1, z - z0 + 1
    occ = np.zeros((X.max() + 2, Y.max() + 2, Z.max() + 2), dtype=bool)
    full = np.array([n not in THIN and n not in SLAB_TOP and n not in SLAB_BOT for n in names])[b]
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
    img = Image.new('RGB', (int(Wd), int(Ht)), (24, 10, 10))
    glow = Image.new('RGB', img.size, (0, 0, 0))
    d, g = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    rng = np.random.default_rng(1)
    jit = rng.uniform(0.93, 1.07, len(x))
    for i in order:
        n = names[b[i]]
        c = np.array(COL.get(n, (255, 0, 255)), dtype=float) * jit[i]
        e = GLOW.get(n, 0)
        px, py = int(sx[i] + ox), int(sy[i] + oy)
        if n in THIN:
            w = max(1, hw // 3)
            col = tuple(int(min(255, v * (1 if e else GAIN))) for v in c)
            d.rectangle([px - w, py - bh + hh, px + w, py + hh], fill=col)
            if e:
                g.ellipse([px - hw, py - bh, px + hw, py + hh * 2], fill=tuple(int(v * e) for v in COL[n]))
            continue
        t0, h = 0, bh
        if n in SLAB_TOP:
            h = bh // 2
        elif n in SLAB_BOT:
            h, t0 = bh // 2, bh - bh // 2
        py += t0

        def shade(f):
            if e:
                return tuple(int(min(255, v * (0.75 + 0.25 * f))) for v in c)
            return tuple(int(min(255, v * f * GAIN)) for v in c)
        if top[i] or n in SLAB_BOT:
            d.polygon([(px, py), (px + hw, py + hh), (px, py + 2 * hh), (px - hw, py + hh)], fill=shade(1.0))
        if south[i] or h != bh:
            d.polygon([(px - hw, py + hh), (px, py + 2 * hh), (px, py + 2 * hh + h), (px - hw, py + hh + h)], fill=shade(0.60))
        if east[i] or h != bh:
            d.polygon([(px, py + 2 * hh), (px + hw, py + hh), (px + hw, py + hh + h), (px, py + 2 * hh + h)], fill=shade(0.80))
        g.polygon([(px, py), (px + hw, py + hh), (px + hw, py + hh + h), (px, py + 2 * hh + h), (px - hw, py + hh + h),
                   (px - hw, py + hh)], fill=tuple(int(v * e) for v in COL[n]) if e else (0, 0, 0))
    gl = glow.filter(ImageFilter.GaussianBlur(k * 1.3))
    img = Image.fromarray(np.clip(np.asarray(img).astype(float) + np.asarray(gl).astype(float) * 0.55, 0, 255).astype(np.uint8))
    if title:
        ImageDraw.Draw(img).text((pad, 12), title, fill=(235, 225, 215), font=font(22))
    return img


def font(size):
    for f in ('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf'):
        try:
            return ImageFont.truetype(f, size)
        except OSError:
            pass
    return ImageFont.load_default()


def section(rows, names, x_cut, zr, title, k=9):
    """Echter Schnitt bei x = x_cut, Blick nach Westen (links Norden mit Thron, rechts Sueden)."""
    r = rows[(rows[:, 0] == x_cut) & (rows[:, 2] >= zr[0]) & (rows[:, 2] <= zr[1])]
    y0, y1 = -8, 42
    img = Image.new('RGB', ((zr[1] - zr[0] + 1) * k + 40, (y1 - y0 + 1) * k + 60), (24, 10, 10))
    d = ImageDraw.Draw(img)
    for x, y, z, b in r:
        n = names[b]
        c = tuple(int(min(255, v * (1 if n in GLOW else GAIN))) for v in COL.get(n, (255, 0, 255)))
        px, py = 20 + (z - zr[0]) * k, 45 + (y1 - y) * k
        d.rectangle([px, py, px + k - 2, py + k - 2], fill=c)
    d.text((20, 10), title, fill=(235, 225, 215), font=font(20))
    return img


def plan(rows, names, k=5):
    """Draufsicht: hoechster Block je Saeule, nach Hoehe aufgehellt."""
    order = np.argsort(rows[:, 1], kind='stable')
    r = rows[order]
    x0, z0 = r[:, 0].min(), r[:, 2].min()
    w, h = r[:, 0].max() - x0 + 1, r[:, 2].max() - z0 + 1
    top = np.zeros((h, w, 3), dtype=float)
    for x, y, z, b in r:
        n = names[b]
        c = np.array(COL.get(n, (255, 0, 255)), dtype=float)
        top[z - z0, x - x0] = c if n in GLOW else np.minimum(255, c * GAIN * (0.75 + 0.02 * max(0, y)))
    img = Image.fromarray(top.astype(np.uint8)).resize((w * k, h * k), Image.NEAREST)
    return img


if __name__ == '__main__':
    rows, names = load(sys.argv[1])
    out = sys.argv[2]
    which = sys.argv[3:] or ['all']
    def want(n):
        return 'all' in which or n in which
    if want('gesamt'):
        render(rows, names, view='SE', k=6, title='Kolosseum, Blick von Suedosten (Thron hinten an der Nordseite)').save(f'{out}/1_gesamt.png')
    if want('schnitt'):
        render(rows, names, keep=lambda x, y, z: z <= 0, view='SE', k=7,
               title='Laengsschnitt durch die Mitte: Raenge, Gaenge, Thron, Lavaloch').save(f'{out}/2_schnitt.png')
    if want('thron'):
        render(rows, names, keep=lambda x, y, z: (np.abs(x) <= 30) & (z >= -54) & (z <= -8) & (y >= 0), view='SE', k=13,
               title='Thron Satans (grau = Platzhalter fuer den sitzenden Satan, blau = Spieler)').save(f'{out}/3_thron.png')
    if want('tor'):
        render(rows, names, keep=lambda x, y, z: (x >= -30) & (x <= 30) & (z >= 22) & (y >= 0), view='SE', k=11,
               title='Haupttor im Sueden mit Statuenweg (rot = Teufelsstatuen)').save(f'{out}/4_tor.png')
    if want('nordwest'):
        render(rows, names, view='NW', k=6, title='Blick von Nordwesten (Rueckseite des Throns, Westtor)').save(f'{out}/5_nordwest.png')
    if want('quer'):
        section(rows, names, 0, (-72, 96), 'Querschnitt bei x = 0: Thron (links, Norden), Lavaloch, Haupttor (rechts, Sueden)').save(f'{out}/6_querschnitt_mitte.png')
        section(rows, names, 22, (-72, 72), 'Querschnitt bei x = 22: normale Raenge ohne Thron und Tor').save(f'{out}/7_querschnitt_raenge.png')
    if want('plan'):
        plan(rows, names).save(f'{out}/8_draufsicht.png')
