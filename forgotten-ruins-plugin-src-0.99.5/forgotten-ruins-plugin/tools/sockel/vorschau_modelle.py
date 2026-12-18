"""Vorschau der fertigen Sockel-Modelle aus dem Ressourcenpaket (TP7)."""
import os, sys, json
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "codex_art")); sys.path.insert(0, os.path.join(HERE, ".."))
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import render as R
A = os.path.abspath(os.path.join(HERE, "..", "..", "resourcepack", "assets", "forgotten_ruins"))

def tex(ref):
    return np.array(Image.open(os.path.join(A, "textures", ref.split(":")[1] + ".png")).convert("RGBA"))

QUAD = {"north": lambda f, t: ((t[0], t[1], f[2]), (f[0] - t[0], 0, 0), (0, f[1] - t[1], 0)),
        "south": lambda f, t: ((f[0], t[1], t[2]), (t[0] - f[0], 0, 0), (0, f[1] - t[1], 0)),
        "west": lambda f, t: ((f[0], t[1], f[2]), (0, 0, t[2] - f[2]), (0, f[1] - t[1], 0)),
        "east": lambda f, t: ((t[0], t[1], t[2]), (0, 0, f[2] - t[2]), (0, f[1] - t[1], 0)),
        "up": lambda f, t: ((f[0], t[1], f[2]), (t[0] - f[0], 0, 0), (0, 0, t[2] - f[2])),
        "down": lambda f, t: ((f[0], f[1], t[2]), (t[0] - f[0], 0, 0), (0, 0, f[2] - t[2]))}

def add(sc, mid, ox, glow):
    m = json.load(open(os.path.join(A, "models", mid + ".json")))
    T = {k: tex(v) for k, v in m["textures"].items()}
    for el in m["elements"]:
        f, t = el["from"], el["to"]
        for fn, fc in el["faces"].items():
            o, du, dv = QUAD[fn](f, t)
            im = T[fc["texture"][1:]]
            su, sv = im.shape[1] / 16, im.shape[0] / 16           # 0.92: auch nicht-quadratische Texturen
            u0, v0, u1, v1 = fc["uv"][0] * su, fc["uv"][1] * sv, fc["uv"][2] * su, fc["uv"][3] * sv
            crop = im[int(v0):max(int(v0) + 1, int(round(v1))), int(u0):max(int(u0) + 1, int(round(u1)))]
            # Szene: y nach unten -> Modell-y negieren; Blick von Sueden (+z zur Kamera)
            # y negieren spiegelt die Welt -> x ebenfalls negieren, damit die Schrift richtig herum steht
            O = np.array([-(o[0]) - ox, -o[1], o[2]], float); DU = np.array([-du[0], -du[1], du[2]], float); DV = np.array([-dv[0], -dv[1], dv[2]], float)
            sc.faces.append((O, DU, DV, crop, (0, 0, crop.shape[1], crop.shape[0]), glow)); sc.fit.append(True); sc.is_fig.append(False)

sc = R.Scene()
items = [("sockel/himmel_0", 0), ("sockel/himmel_6", 0), ("sockel/hoelle_0", 0), ("sockel/hoelle_6", 0),
         ("sockel/himmel_0_lit", .5), ("sockel/himmel_6_lit", .5), ("sockel/hoelle_0_lit", .6), ("sockel/hoelle_6_lit", .6)]
for i, (mid, g) in enumerate(items):
    add(sc, mid, -(i % 4) * 30, g) if i < 4 else None
for i, (mid, g) in enumerate(items[4:]):
    pass
out = R.render(sc, (1800, 700), yaw=3.14159 - 0.45, pitch=0.22, margin=0.05, ambient=0.5)
def shot(o):
    rgb = (np.clip(o["rgb"], 0, 1) * 255).astype(np.uint8)
    return Image.fromarray(np.where((o["mask"] > 0.5)[..., None], rgb, np.array((46, 48, 54), np.uint8)))
a = shot(out)
sc2 = R.Scene()
for i, (mid, g) in enumerate(items[4:]):
    add(sc2, mid, -i * 30, g)
b = shot(R.render(sc2, (1800, 700), yaw=3.14159 - 0.45, pitch=0.22, margin=0.05, ambient=0.5))
F = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
c = Image.new("RGB", (1800, 1500), (46, 48, 54)); c.paste(a, (0, 50)); c.paste(b, (0, 800))
d = ImageDraw.Draw(c); d.text((20, 10), "ruhend: Behemoth, Teufel (Asmoday), Michael, Engel (Uriel)", font=F, fill="white")
d.text((20, 760), "Statue steht drauf: Gold bzw. Glut leuchtet", font=F, fill="white")
c.save(os.path.join(HERE, "..", "..", "docs", "tp7_sockel_vorschau.png"))
