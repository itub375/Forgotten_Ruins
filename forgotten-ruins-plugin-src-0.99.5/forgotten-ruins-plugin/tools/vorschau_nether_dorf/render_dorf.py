"""Vorschau SH20 (0.54): Nether-Altar mit zerstoertem Dorf. Aufruf: python render_dorf.py <ausgabe.png> <thema:seed:blockliste> ...
Altar aus dem Datapack (vereinfachte Nether-Umwandlung aus tools/preview_nether_altar.py), Dorf aus Dump.java."""
import os, sys, random
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
import preview_nether_altar as pa
from PIL import Image, ImageDraw, ImageFilter, ImageFont

COL = dict(pa.COL)
COL.update({
    'crimson_planks': (101, 48, 70), 'warped_planks': (43, 104, 99), 'crimson_stairs': (101, 48, 70), 'warped_stairs': (43, 104, 99),
    'crimson_slab': (101, 48, 70), 'warped_slab': (43, 104, 99), 'stripped_crimson_stem': (137, 57, 90), 'stripped_warped_stem': (57, 150, 147),
    'crimson_fence': (101, 48, 70), 'warped_fence': (43, 104, 99), 'lava': (240, 120, 24), 'fire': (255, 170, 40), 'soul_fire': (80, 220, 230),
    'soul_lantern': (90, 220, 230), 'chain': (60, 64, 75), 'barrel': (120, 85, 50), 'crafting_table': (140, 100, 60), 'cauldron': (60, 60, 64),
    'flower_pot': (120, 64, 50), 'polished_blackstone_wall': (54, 48, 58), 'blackstone_slab': (40, 34, 42),
    'polished_blackstone_brick_slab': (48, 42, 50), 'wither_skeleton_skull': (40, 40, 40), 'fr:statue': (170, 60, 50),
})
GLOW = {'lava': 1.0, 'fire': 1.0, 'soul_fire': 1.0, 'soul_lantern': .9, 'candle': .5}
THIN = {'chain', 'soul_lantern', 'fire', 'soul_fire', 'polished_blackstone_wall', 'blackstone_wall', 'crimson_fence', 'warped_fence',
        'flower_pot', 'candle', 'skeleton_skull', 'wither_skeleton_skull'}


def load_village(path):
    out = {}
    for line in open(path):
        x, y, z, b = line.split()
        name = b.split('[')[0].replace('minecraft:', '')
        props = {}
        if '[' in b:
            for kv in b[b.index('[') + 1:-1].split(','):
                k, v = kv.split('=')
                props[k] = v
        out[(int(x), int(y), int(z))] = (name, props)
    return out


def scene(theme, seed, vpath):
    grid, size = pa.build(theme, seed)
    random.seed(seed)
    soil = pa.SOIL[theme]
    for x in range(-12, 29):
        for z in range(-6, 57):
            inside = 0 <= x < size[0] and 0 <= z < size[2]
            if inside: continue
            grid[(x, 1, z)] = (soil if random.random() < .8 else 'netherrack', {})
            grid[(x, 0, z)] = ('netherrack', {})
            if random.random() < .06:
                p = pa.plant(theme, random.random() < .3)
                if p: grid[(x, 2, z)] = (p, {})
    for k, v in load_village(vpath).items():
        if v[0] == 'air':
            grid.pop(k, None)
        else:
            grid[k] = v
            if v[0] not in pa.PLANTS and (k[0], k[1] + 1, k[2]) in grid and grid[(k[0], k[1] + 1, k[2])][0] in pa.PLANTS:
                grid.pop((k[0], k[1] + 1, k[2]))
    grid[(8, 3, 4)] = ('fr:statue', {})          # Platzhalter: Teufelsstatue auf dem Sockel
    grid[(8, 4, 4)] = ('fr:statue', {})
    return grid


def color(n):
    if n in COL: return COL[n]
    return pa.color(n)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def render(grid, scale=14, view='SE', title=''):
    pts = list(grid.items())
    if view == 'SW':      # Kamera im Suedwesten: x spiegeln
        pts = [((-x, y, z), v) for (x, y, z), v in pts]
    xs = [p[0][0] for p in pts]; zs = [p[0][2] for p in pts]; ys = [p[0][1] for p in pts]
    x0, z0 = min(xs), min(zs)
    W = int((max(xs) - x0 + max(zs) - z0 + 4) * scale) + 40
    H = int(((max(xs) - x0 + max(zs) - z0) * .5 + (max(ys) + 3) * 1.25) * scale) + 80
    img = Image.new('RGB', (W, H), (34, 12, 12))
    glow = Image.new('RGB', img.size, (0, 0, 0))
    d, g = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    ox, oy = (max(zs) - z0 + 2) * scale + 20, int((max(ys) + 3) * 1.25 * scale) + 50

    def proj(x, y, z):
        return (ox + ((x - x0) - (z - z0)) * scale, oy + ((x - x0) + (z - z0)) * scale * .5 - y * scale * 1.25)

    for (x, y, z), (n, p) in sorted(pts, key=lambda t: (t[0][0] + t[0][2], t[0][1])):
        c = color(n)
        e = GLOW.get(n, 0)
        h, inset, yy = 1.0, 0.0, y
        if n.endswith('_slab'):
            h = .5
            if p.get('type') == 'top': yy += .5
        elif n.endswith('_stairs'):
            h = .75
        elif n in THIN:
            inset, h = .36, (.6 if n in ('flower_pot', 'candle', 'soul_lantern') else 1.0)
        elif n in pa.PLANTS:
            px, py = proj(x + .5, y, z + .5)
            d.line([px, py, px, py - scale * .8], fill=c, width=max(2, scale // 3))
            continue
        xa, xb, za, zb = x + inset, x + 1 - inset, z + inset, z + 1 - inset
        d.polygon([proj(xa, yy, zb), proj(xb, yy, zb), proj(xb, yy + h, zb), proj(xa, yy + h, zb)], fill=shade(c, .66 if not e else .95))
        d.polygon([proj(xb, yy, za), proj(xb, yy, zb), proj(xb, yy + h, zb), proj(xb, yy + h, za)], fill=shade(c, .82 if not e else 1))
        d.polygon([proj(xa, yy + h, za), proj(xb, yy + h, za), proj(xb, yy + h, zb), proj(xa, yy + h, zb)], fill=shade(c, 1.15 if not e else 1.1))
        if e:
            px, py = proj(x + .5, yy + .5, z + .5)
            r = scale * 1.6
            g.ellipse([px - r, py - r, px + r, py + r], fill=tuple(int(v * e) for v in c))
    gl = glow.filter(ImageFilter.GaussianBlur(scale * 1.2))
    from PIL import ImageChops
    img = ImageChops.add(img, gl.point(lambda v: int(v * .55)))
    if title:
        try:
            f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 20)
        except OSError:
            f = ImageFont.load_default()
        ImageDraw.Draw(img).text((16, 12), title, fill=(240, 225, 210), font=f)
    return img


def plan(grid, k=12, title=''):
    top = {}
    for (x, y, z), (n, p) in grid.items():
        if (x, z) not in top or y >= top[(x, z)][0]: top[(x, z)] = (y, n)
    xs = [a for a, b in top]; zs = [b for a, b in top]
    x0, z0 = min(xs), min(zs)
    img = Image.new('RGB', ((max(xs) - x0 + 1) * k, (max(zs) - z0 + 1) * k + 36), (34, 12, 12))
    d = ImageDraw.Draw(img)
    for (x, z), (y, n) in top.items():
        c = shade(color(n), 0.75 + 0.08 * max(0, y - 1))
        d.rectangle([(x - x0) * k, 36 + (z - z0) * k, (x - x0 + 1) * k - 1, 36 + (z - z0 + 1) * k - 1], fill=c)
    try:
        f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 16)
    except OSError:
        f = ImageFont.load_default()
    d.text((8, 8), title, fill=(240, 225, 210), font=f)
    return img


if __name__ == '__main__':
    out = sys.argv[1]
    for spec in sys.argv[2:]:
        theme, seed, path = spec.split(':', 2)
        gr = scene(theme, int(seed), path)
        name = f'{out}_{theme.lower()}_{seed}'
        render(gr, title=f'Nether-Altar mit Dorf ({pa.TITLE[theme]}), Blick von Suedosten').save(name + '_se.png')
        render(gr, view='SW', title=f'Nether-Altar mit Dorf ({pa.TITLE[theme]}), Blick von Suedwesten').save(name + '_sw.png')
        plan(gr, title='Draufsicht (Altar oben)').save(name + '_plan.png')
        print(name)
