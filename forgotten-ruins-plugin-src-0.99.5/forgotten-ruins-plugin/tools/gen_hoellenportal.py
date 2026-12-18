"""Hoellenportal-Textur: animierter Lavastrudel (Patrick 09.12.2026).

Erzeugt zwei animierte Texturen (Streifen aus Einzelbildern + .mcmeta) und die Item-Modelle dazu:
  - portal/hoellenschlund : runde Scheibe fuer den offenen Schlund am Hoellentor (waagrecht, Blick von oben)
  - portal/hoellenbogen   : Rundbogen-Form fuer das Rueckkehrportal in der Hoelle (senkrecht)

Der Strudel ist nahtlos: Spiralarme und Rauschen laufen in einer Schleife einmal nach innen und drehen sich dabei.
Aufruf: python tools/gen_hoellenportal.py   (schreibt nach resourcepack/, Vorschau-GIF nach docs/)
"""
import json, math, os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "resourcepack", "assets", "forgotten_ruins")
FRAMES = 48           # Bilder je Schleife
FRAMETIME = 2         # Ticks je Bild -> 4,8 s je Umlauf

rng = np.random.default_rng(666)

# --- nahtloses Wertrauschen (periodisch in beiden Richtungen) ---------------------------------------------------------
def make_grid(px, py):
    return rng.random((py, px))

def value_noise(grid, X, Y):
    py, px = grid.shape
    x0 = np.floor(X).astype(int); y0 = np.floor(Y).astype(int)
    fx = X - x0; fy = Y - y0
    fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
    x0m = x0 % px; x1m = (x0 + 1) % px; y0m = y0 % py; y1m = (y0 + 1) % py
    a = grid[y0m, x0m]; b = grid[y0m, x1m]; c = grid[y1m, x0m]; d = grid[y1m, x1m]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy

OCT = [(make_grid(8 * 2 ** i, 6 * 2 ** i), 2 ** i, 0.5 ** i) for i in range(4)]

def fbm(X, Y):
    """X periodisch mit 8, Y periodisch mit 6 (in Grundeinheiten)."""
    s = 0; n = 0
    for grid, f, a in OCT:
        s = s + a * value_noise(grid, X * f, Y * f); n += a
    return s / n

# --- Farben (Lava, leicht abgestuft wie Minecraft-Texturen) -----------------------------------------------------------
STOPS = [(0.00, (18, 4, 3)), (0.22, (62, 9, 4)), (0.40, (130, 20, 6)), (0.56, (205, 52, 6)),
         (0.70, (247, 112, 12)), (0.84, (255, 178, 38)), (0.95, (255, 228, 120)), (1.00, (255, 248, 200))]
LEVELS = 14

def colorize(h):
    h = np.clip(h, 0, 1)
    h = np.round(h * (LEVELS - 1)) / (LEVELS - 1)          # posterisieren: Pixel-Look
    out = np.zeros(h.shape + (3,))
    for (t0, c0), (t1, c1) in zip(STOPS, STOPS[1:]):
        m = (h >= t0) & (h <= t1)
        k = ((h - t0) / (t1 - t0))[m][:, None]
        out[m] = np.array(c0) * (1 - k) + np.array(c1) * k
    return out

# --- Strudel ----------------------------------------------------------------------------------------------------------
def swirl(dx, dy, t, rim):
    """dx, dy: Abstand zur Mitte in Radien (Rand = 1); t: 0..1 Schleifenzeit; rim: 0..1 Naehe zum Rand."""
    r = np.hypot(dx, dy)
    th = np.arctan2(dy, dx)
    u = np.log(r + 0.04)                                     # logarithmische Spirale
    # Rauschen in (Winkel, log-Radius): nach innen gezogen und gedreht, nahtlos ueber die Schleife
    X = th / (2 * math.pi) * 8 + u * 2.2
    Y = u * 1.6 + t * 6
    n = fbm(X, Y)
    n2 = fbm(X * 1 + 3.1, Y * 1 + 1.7 + t * 0)               # zweite Lage fuer Krusten
    # Spiralarme (3 Stueck), Phase laeuft in der Schleife einmal ganz herum -> fliessen nach innen
    thw = th + (n - 0.5) * 0.9
    arms = 0.5 + 0.5 * np.cos(3 * thw + 7.5 * u + 2 * math.pi * t)
    arms = arms ** 1.6
    heat = 0.18 + 0.50 * arms + 0.42 * (n - 0.5) * 1.6
    # Kruste: dunkle Schollen auf den kuehlen Stellen
    crust = np.clip((n2 - 0.58) * 5, 0, 1) * (1 - arms)
    heat -= 0.35 * crust
    # heisser Kern (Licht aus der Tiefe) und kuehlerer Rand
    core = np.exp(-(r / 0.17) ** 2)
    heat += 0.75 * core
    heat -= 0.10 * np.clip((r - 0.65) / 0.35, 0, 1)
    # gluehender Saum direkt am Rand
    heat = np.maximum(heat, 0.62 * rim)
    return heat

def frame_disc(size, t):
    c = (size - 1) / 2
    y, x = np.mgrid[0:size, 0:size]
    dx = (x - c) / c; dy = (y - c) / c
    r = np.hypot(dx, dy)
    th = np.arctan2(dy, dx)
    edge = 0.975 + 0.015 * np.cos(th * 9)                       # leicht unruhiger Rand
    inside = r <= edge
    rim = np.clip(1 - (edge - r) / 0.06, 0, 1) * inside
    heat = swirl(dx, dy, t, rim)
    rgb = colorize(heat)
    a = np.where(inside, 255, 0)
    return np.dstack([rgb, a]).astype(np.uint8)

# Rundbogen wie GateBuilder.bigRoundArch(): dx -2..2, dy 0..6, oben dy 7 nur dx -1..1
ARCH = {(dx, dy) for dy in range(7) for dx in range(-2, 3)} | {(dx, 7) for dx in range(-1, 2)}
ARCH_BLOCKS = 9       # Flaeche 9 x 9 Bloecke: dx -4..4, dy 0..8
PPB = 16

def frame_arch(t):
    size = ARCH_BLOCKS * PPB
    y, x = np.mgrid[0:size, 0:size]
    bx = x // PPB - 4; by = (size - 1 - y) // PPB          # Bildzeile 0 = oben
    inside = np.zeros((size, size), bool)
    for (dx, dy) in ARCH:
        inside |= (bx == dx) & (by == dy)
    # Abstand zum Rand der Oeffnung in Pixeln (fuer den Glutsaum)
    dist = np.full((size, size), 99.0)
    ys, xs = np.nonzero(~inside)
    out_pts = np.stack([xs, ys], 1)
    pts = np.stack([x[inside], y[inside]], 1)
    for i in range(0, len(pts), 4000):
        p = pts[i:i + 4000]
        d = np.min(np.abs(p[:, None, 0] - out_pts[None, :, 0]) + np.abs(p[:, None, 1] - out_pts[None, :, 1]), 1)
        dist[p[:, 1], p[:, 0]] = d
    rim = np.clip(1 - (dist - 1) / 5, 0, 1) * inside
    # Mitte des Strudels: Mitte der Oeffnung (Pixel 72 | Hoehe 4 Bloecke)
    cx = 4.5 * PPB - 0.5; cy = size - 4.0 * PPB
    rad = 4.2 * PPB
    dx = (x - cx) / rad; dy = (y - cy) / rad
    heat = swirl(dx, dy, t, rim)
    rgb = colorize(heat)
    a = np.where(inside, 255, 0)
    return np.dstack([rgb, a]).astype(np.uint8)

def write(name, frames):
    tex_dir = os.path.join(PACK, "textures", "block", "portal")
    os.makedirs(tex_dir, exist_ok=True)
    strip = np.concatenate(frames, 0)
    Image.fromarray(strip, "RGBA").save(os.path.join(tex_dir, name + ".png"), optimize=True)
    with open(os.path.join(tex_dir, name + ".png.mcmeta"), "w") as f:
        json.dump({"animation": {"frametime": FRAMETIME, "interpolate": True}}, f, indent=1)
    # Modell: eine duenne Platte (Oberseite = Texturflaeche), Mitte bei 8|8|8
    model = {
        "textures": {"swirl": f"forgotten_ruins:block/portal/{name}", "particle": f"forgotten_ruins:block/portal/{name}"},
        "elements": [{
            "from": [0, 7.95, 0], "to": [16, 8.05, 16], "shade": False, "light_emission": 15,
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#swirl"},
                      "down": {"uv": [0, 16, 16, 0], "texture": "#swirl"}}
        }],
        "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}
    }
    mdir = os.path.join(PACK, "models", "block", "portal"); os.makedirs(mdir, exist_ok=True)
    with open(os.path.join(mdir, name + ".json"), "w") as f:
        json.dump(model, f, indent=1)
    idir = os.path.join(PACK, "items", "portal"); os.makedirs(idir, exist_ok=True)
    with open(os.path.join(idir, name + ".json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"forgotten_ruins:block/portal/{name}"}}, f)
    return strip

if __name__ == "__main__":
    disc = [frame_disc(160, i / FRAMES) for i in range(FRAMES)]
    arch = [frame_arch(i / FRAMES) for i in range(FRAMES)]
    write("hoellenschlund", disc)
    write("hoellenbogen", arch)
    # Vorschau-GIF (vergroessert, auf dunklem Grund)
    docs = os.path.join(ROOT, "docs"); os.makedirs(docs, exist_ok=True)
    for name, fr, scale in (("hoellenportal_schlund", disc, 3), ("hoellenportal_bogen", arch, 3)):
        imgs = []
        for a in fr:
            bg = Image.new("RGBA", (a.shape[1], a.shape[0]), (28, 22, 24, 255))
            bg.alpha_composite(Image.fromarray(a, "RGBA"))
            imgs.append(bg.convert("RGB").resize((a.shape[1] * scale, a.shape[0] * scale), Image.NEAREST))
        imgs[0].save(os.path.join(docs, name + ".gif"), save_all=True, append_images=imgs[1:],
                     duration=FRAMETIME * 50, loop=0)
    print("ok")
