import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE); sys.path.insert(0, os.path.join(HERE, "..", "codex_art")); sys.path.insert(0, os.path.join(HERE, ".."))
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import render as R
import sockel as S

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"

def text_tex(name, kind, w=11, h=13, scale=8):
    """Feld mit eingemeisseltem Namen (senkrecht gesetzt, hohe Aufloesung)."""
    pal = S.PAL[kind]
    W, Hh = w * scale, h * scale
    img = Image.new("RGBA", (W, Hh), pal["panel"] + (255,))
    d = ImageDraw.Draw(img)
    fs = 22
    while True:
        F = ImageFont.truetype(FONT, fs)
        bb = d.textbbox((0, 0), name, font=F)
        if bb[2] - bb[0] <= W * 0.66 or fs <= 6: break
        fs -= 1
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    x, y = (W - tw) / 2 - bb[0], (Hh - th) / 2 - bb[1]
    shadow = tuple(int(c * 0.55) for c in pal["panel"])
    d.text((x + 1, y + 1), name, font=F, fill=shadow + (255,))      # eingemeisselt: dunkle Kante
    d.text((x, y), name, font=F, fill=pal["text"] + (255,))
    return np.array(img)

def plinth(sc, kind, name, ox, oz, seed=1):
    pal = S.PAL[kind]
    rng = np.random.default_rng(seed)
    for (x0, y0, z0, x1, y1, z1, role) in S.boxes():
        c = pal[role]
        g = pal["glow"].get(role, 0.0)
        # Szene: y nach unten, Boden bei 0
        n0 = len(sc.faces)
        sc.add_box(ox + x0, -y1, oz + z0, x1 - x0, y1 - y0, z1 - z0, c, glow=g, noise=4 if role != "accent" else 6,
                   seed=int(rng.integers(1 << 30)), texel=0.5)
        if kind == "hoelle" and role in ("stone", "stone2", "frame"):
            for fi in range(n0, len(sc.faces)):
                cracks(sc, fi, rng)
    # Glutadern in der Hoelle: duenne Risse auf dem Schaft
    if kind == "hoelle":
        for (zf, sgn) in ((2.5 - 0.01, -1),):
            pass
    # Name vorn (Feldseite z = 2.5, nach -z zeigend)
    tex = text_tex(name, kind)
    o = np.array([ox + 2.5 + 0.0, -22.0, oz + 2.5 - 0.02]); du = np.array([11.0, 0, 0]); dv = np.array([0, 13.0, 0])
    sc.faces.append((o, du, dv, tex, (0, 0, tex.shape[1], tex.shape[0]), pal["glow"].get("text", 0.0) * 0.6))
    sc.fit.append(True); sc.is_fig.append(False)

def cracks(sc, fi, rng):
    """Glutadern: kantige, leuchtende Risse in die Steinflaeche gemalt (Licht = eigene Leuchtkraft ueber glow-Maske)."""
    o, du, dv, tex, rect, gl = sc.faces[fi]
    tex = tex.copy(); h, w = tex.shape[:2]
    if h < 3 or w < 3: return
    n = max(0, int(w * h / 90 * rng.uniform(0.3, 1.0)))
    for _ in range(n):
        x, y = int(rng.integers(0, w)), int(rng.integers(0, h))
        dx = rng.choice((-1, 1))
        for _ in range(int(rng.integers(3, 9))):
            if not (0 <= x < w and 0 <= y < h): break
            tex[y, x, :3] = (255, 128, 40) if rng.random() < 0.6 else (220, 60, 20)
            if rng.random() < 0.5: x += dx
            else: y += rng.choice((-1, 1))
    sc.faces[fi] = (o, du, dv, tex, rect, max(gl, 0.0))

def veins(sc, ox, oz, seed=3):
    """Hoelle: duenne leuchtende Risse an Fuss und Kapitell (vorn und seitlich)."""
    rng = np.random.default_rng(seed)
    for (y, w) in ((4, 16), (27, 16), (1.5, 18)):
        a = 8 - w / 2
        x = a + rng.uniform(2, w - 4)
        for k in range(3):
            sc.add_box(ox + x, -(y + 0.6), oz + a - 0.05, 0.5, 1.2, 0.1, (255, 110, 30), glow=1.0)
            x += rng.uniform(-1, 1.5)
            y += rng.uniform(-0.8, 0.8)

def main():
    sc = R.Scene()
    plinth(sc, "himmel", "Uriel", 0, 0)
    plinth(sc, "hoelle", "Asmoday", 30, 0)
    out = R.render(sc, (1400, 900), yaw=-0.5, pitch=0.22, margin=0.06, ambient=0.5)
    rgb = (np.clip(out["rgb"], 0, 1) * 255).astype(np.uint8)
    m = out["mask"] > 0.5
    bg = np.zeros_like(rgb); bg[:] = (46, 48, 54)
    img = np.where(m[..., None], rgb, bg)
    Image.fromarray(img).save(os.path.join(HERE, "..", "..", "docs", "tp7_sockel_vorschau.png"))

if __name__ == "__main__":
    main()
