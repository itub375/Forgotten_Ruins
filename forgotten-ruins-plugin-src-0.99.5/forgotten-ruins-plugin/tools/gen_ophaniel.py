"""Ophaniel (Phase 6.5): Ring-Modelle und Texturen fuer das Ressourcenpaket.

Aufruf: python tools/gen_ophaniel.py [--preview]   (gen_pack.py ruft es selbst auf)

Ein Ring ist ein flacher Kreisring aus Wuerfeln (Zeile fuer Zeile zusammengefasst), Mitte im Modellpunkt (8, 8, 8),
Aussenradius 16 Einheiten = 1 Block. Ober- und Unterseite zeigen ein Bild des Rings mit Augen rundum (Hesekiel:
"ihre Felgen waren voller Augen"); die Raender sind Gold. Drei Fassungen:
  ring_closed  Augen geschlossen (Lider)
  ring_open    Augen offen
  ring_lit     Augen leuchten (Angriff), das Plugin zeigt diese Fassung mit voller Helligkeit
Im Spiel ist jeder der drei Ringe ein Item-Display mit eigener Groesse und Drehung.
"""
import json, math, os, sys
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NS = "forgotten_ruins"
ASSETS = os.path.join(ROOT, "resourcepack", "assets", NS)

TEX = 128                 # Pixel der Ringtextur (32 Modelleinheiten -> 4 px je Einheit)
R_OUT, R_IN = 16.0, 12.0  # Modelleinheiten
STEP = 0.5                # Zeilenhoehe der Wuerfel
Y0, Y1 = 7.0, 9.0         # Dicke des Rings
EYES = 12
GOLD_PATCH = (0, 0, 6, 6)  # Pixel ausserhalb des Rings: einfarbiges Gold fuer die Raender

GOLD_DARK = np.array([120, 82, 18]); GOLD = np.array([214, 168, 58]); GOLD_LIGHT = np.array([255, 226, 130])

# AR12 (Paket 2D): vier Ringe statt drei. Der aeussere bleibt wie er war, die inneren bekommen eigene Merkmale.
# name: (Innenradius, Augen, Verzierung zwischen den Augen, Irisfarbe offen)
RINGS = {
    "ring":  (12.0, 12, None, (70, 120, 190)),       # aussen, unveraendert
    "ring2": (12.6, 10, "wave", (70, 120, 190)),      # zweiter: schmaler, gewellte Gravur
    "ring3": (12.2, 8, "flame", (60, 150, 140)),      # dritter: kleine Flammenzeichen zwischen den Augen, tuerkise Iris
    "ring4": (11.0, 6, "rays", (214, 160, 50)),       # innerster: breiter, Strahlen, goldene Iris
}
RING_ORDER = ("ring", "ring2", "ring3", "ring4")
RING_SCALE = (1.0, 0.8, 0.61, 0.43)                   # Durchmesser relativ zum aeusseren Ring (ringDiameter)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(obj, fh, separators=(",", ":"))


def paint(state, name="ring"):
    """state: closed / open / lit"""
    R_IN, EYES, deco, iris_col = RINGS[name]
    img = np.zeros((TEX, TEX, 4), np.uint8)
    c = TEX / 2
    yy, xx = np.mgrid[0:TEX, 0:TEX] + 0.5
    r = np.hypot(xx - c, yy - c) / (TEX / 2) * R_OUT              # in Modelleinheiten
    ang = np.arctan2(yy - c, xx - c)
    ring = (r <= R_OUT) & (r >= R_IN)
    mid = (R_OUT + R_IN) / 2
    # Gold mit Wulst: zur Mitte des Rands hell, an den Kanten dunkel, dazu zwei gravierte Linien
    t = 1 - np.abs(r - mid) / ((R_OUT - R_IN) / 2)
    col = GOLD_DARK[None, None, :] * (1 - t[..., None]) + GOLD_LIGHT[None, None, :] * t[..., None]
    col = col * 0.55 + GOLD[None, None, :] * 0.45
    groove = (np.abs(r - (R_IN + 0.45)) < 0.22) | (np.abs(r - (R_OUT - 0.45)) < 0.22)
    col[groove] = GOLD_DARK
    rng = np.random.default_rng(5)
    col = col * (0.93 + 0.07 * rng.random((TEX, TEX, 1)))
    img[..., :3] = np.clip(col, 0, 255).astype(np.uint8)
    img[..., 3] = np.where(ring, 255, 0)
    span = R_OUT - R_IN
    if deco == "wave":                                   # gewellte Gravur entlang der Mitte
        wave = ring & (np.abs(r - (mid + 0.9 * np.sin(ang * EYES * 2))) < 0.2)
        img[wave, :3] = GOLD_DARK
    if deco == "rays":                                   # feine Strahlen quer zum Ring
        rays = ring & (np.abs(np.sin(ang * 36)) > 0.93) & (np.abs(r - mid) < span * 0.42)
        img[rays, :3] = GOLD_DARK
    if deco == "flame":                                  # Flammenzeichen zwischen den Augen
        for k in range(EYES):
            a0 = -math.pi + k * 2 * math.pi / EYES
            da = np.angle(np.exp(1j * (ang - a0)))
            u = da / 0.09; v = (r - mid) / (span * 0.4)
            fl = ring & (np.abs(u) < (1 - (v + 1) / 2) * 1.1) & (np.abs(v) < 1)
            img[fl, :3] = (232, 120, 40)
            core = fl & (np.abs(u) < (1 - (v + 1) / 2) * 0.5)
            img[core, :3] = (255, 220, 120)
    # Augen: Mandelform, quer zum Ring (entlang des Umfangs)
    half_w = 0.20                       # halbe Breite in Bogenmass
    half_h = (R_OUT - R_IN) * 0.36      # halbe Hoehe in Einheiten
    half_w = half_w * 12 / EYES * (0.8 if EYES < 12 else 1.0)
    for k in range(EYES):
        a0 = -math.pi + (k + 0.5) * 2 * math.pi / EYES
        da = np.angle(np.exp(1j * (ang - a0)))                    # Abstand im Winkel
        u = da / half_w                                           # -1..1 entlang des Auges
        v = (r - mid) / half_h                                    # -1..1 quer
        shape = 1 - u ** 2                                        # Mandel: Hoehe faellt zu den Winkeln
        inside = ring & (np.abs(u) < 1) & (np.abs(v) < shape)
        outline = ring & (np.abs(u) < 1.12) & (np.abs(v) < shape + 0.28) & ~inside
        img[outline, :3] = (60, 36, 6)
        if state == "closed":
            img[inside, :3] = (178, 128, 40)                       # Lid
            lid = inside & (np.abs(v) < 0.18)
            img[lid, :3] = (60, 36, 6)                             # Lidspalt
            lash = inside & (v > 0.18) & (np.abs(np.sin(u * 9)) > 0.85)
            img[lash, :3] = (90, 56, 12)
            continue
        iris_r = 0.55
        d_iris = np.hypot(u * 1.15, v)
        sclera = inside & (d_iris >= iris_r)
        iris = inside & (d_iris < iris_r)
        pupil = inside & (d_iris < iris_r * 0.45)
        if state == "lit":
            img[sclera, :3] = (255, 250, 215)
            img[iris, :3] = (255, 214, 90)
            img[pupil, :3] = (255, 255, 255)
        else:
            img[sclera, :3] = (238, 232, 214)
            img[iris, :3] = iris_col
            img[pupil, :3] = (12, 12, 20)
            glint = inside & (np.hypot(u * 1.15 + 0.22, v + 0.22) < 0.13)
            img[glint, :3] = (255, 255, 255)
    # Goldflaeche fuer die Raender (ausserhalb des Rings, oben links)
    x0, y0, x1, y1 = GOLD_PATCH
    img[y0:y1, x0:x1, :3] = GOLD
    img[y0:y1, x0:x1, 3] = 255
    return img


def ring_elements(R_IN=12.0):
    """Kreisring aus Quadern, Zeile fuer Zeile (z). UV der Ober-/Unterseite: Position im Bild des Rings."""
    els = []
    uv = lambda x, z: [round((x + R_OUT) / (2 * R_OUT) * 16, 4), round((z + R_OUT) / (2 * R_OUT) * 16, 4)]   # Ringbild fuellt die ganze Textur
    gx0, gy0, gx1, gy1 = GOLD_PATCH
    gold = [gx0 / TEX * 16 + 0.1, gy0 / TEX * 16 + 0.1, gx1 / TEX * 16 - 0.1, gy1 / TEX * 16 - 0.1]
    gold = [round(v, 4) for v in gold]
    n = int(round(2 * R_OUT / STEP))
    for i in range(n):
        z0 = -R_OUT + i * STEP
        z1 = z0 + STEP
        zc = (z0 + z1) / 2
        if abs(zc) >= R_OUT: continue
        xo = math.sqrt(R_OUT ** 2 - zc ** 2)
        spans = [(-xo, xo)] if abs(zc) >= R_IN else [(-xo, -math.sqrt(R_IN ** 2 - zc ** 2)), (math.sqrt(R_IN ** 2 - zc ** 2), xo)]
        for xa, xb in spans:
            xa = round(xa * 4) / 4; xb = round(xb * 4) / 4
            if xb - xa < 0.25: continue
            f = [8 + xa, Y0, 8 + z0]; t = [8 + xb, Y1, 8 + z1]
            u0, v0 = uv(xa, z0); u1, v1 = uv(xb, z1)
            faces = {"up": {"uv": [u0, v0, u1, v1], "texture": "#ring"},
                     "down": {"uv": [u0, v1, u1, v0], "texture": "#ring"}}
            for side in ("north", "south", "east", "west"):
                faces[side] = {"uv": gold, "texture": "#ring"}
            els.append({"from": [round(c, 4) for c in f], "to": [round(c, 4) for c in t], "faces": faces})
    return els


def main(preview=False):
    tex_dir = os.path.join(ASSETS, "textures", "block", "ophaniel")
    os.makedirs(tex_dir, exist_ok=True)
    for name in RING_ORDER:
        els = ring_elements(RINGS[name][0])
        for state in ("closed", "open", "lit"):
            img = paint(state, name)
            Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, f"{name}_{state}.png"))
            tex = f"{NS}:block/ophaniel/{name}_{state}"
            mid = f"boss/ophaniel/{name}_{state}"
            write_json(os.path.join(ASSETS, "models", mid + ".json"),
                       {"textures": {"ring": tex, "particle": tex}, "elements": els})
            write_json(os.path.join(ASSETS, "items", mid + ".json"),
                       {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
    print("Ophaniel: 4 Ringe x 3 Fassungen")
    if preview:
        render_preview()


def render_preview():
    """Zeichnet die drei Ringe ineinander wie im Spiel (Durchmesser 5,2 / 3,8 / 2,6 Bloecke, verschieden gekippt)."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    fig = plt.figure(figsize=(18, 6))
    for col, state in enumerate(("closed", "open", "lit")):
        img = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "ophaniel", f"ring_{state}.png")).convert("RGBA")).astype(float) / 255
        ax = fig.add_subplot(1, 3, col + 1, projection="3d")
        polys, cols = [], []
        for diam, tilt in ((5.2, (0.35, 0.0, 0.0)), (3.8, (1.2, 0.6, 0.0)), (2.6, (0.4, 1.4, 0.9))):
            s = diam / 2
            rx, ry, rz = tilt
            Rx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
            Ry = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
            Rz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
            M = Rz @ Ry @ Rx * s
            # Oberseite als Gitter aus Texeln zeichnen (nur Ringpixel)
            N = 64
            for j in range(N):
                for i in range(N):
                    px = int((i + 0.5) / N * TEX); py = int((j + 0.5) / N * TEX)
                    if img[py, px, 3] < 0.5 or math.hypot(i + 0.5 - N / 2, j + 0.5 - N / 2) > N / 2: continue
                    x0 = -1 + 2 * i / N; x1 = x0 + 2 / N; z0 = -1 + 2 * j / N; z1 = z0 + 2 / N
                    q = np.array([[x0, 0, z0], [x1, 0, z0], [x1, 0, z1], [x0, 0, z1]]) @ M.T
                    polys.append(q[:, [0, 2, 1]]); cols.append(img[py, px, :3])
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
        ax.set_xlim(-2.8, 2.8); ax.set_ylim(-2.8, 2.8); ax.set_zlim(-2.8, 2.8)
        ax.set_box_aspect((1, 1, 1)); ax.view_init(8, -80); ax.axis("off")
        ax.set_title({"closed": "Augen zu", "open": "Augen offen", "lit": "Augen leuchten"}[state])
    plt.tight_layout()
    os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
    plt.savefig(os.path.join(ROOT, "docs", "ophaniel_vorschau.png"), dpi=60, facecolor="#cfd8e3")
    plt.close(fig)


if __name__ == "__main__":
    main("--preview" in sys.argv)


# AR12: Drehachsen wie im Plugin (OphanielBoss): Achse, feste Kippung, Geschwindigkeit der Achse und der Eigendrehung.
# Keine zwei Ringe drehen um dieselbe Achse: x, z, y und die Raumdiagonale.
RING_AXES = ((1, 0, 0), (0, 0, 1), (0, 1, 0), (0.577, 0.577, 0.577))
RING_TILTS = ((0.35, 0, 0), (0.6, 0, 1.2), (0.4, 1.4, 0.9), (1.0, 0.3, 0.0))     # (x, y, z) in Bogenmass
RING_AXIS_SPEED = (3.0, -4.0, 5.0, -6.0)                                           # Grad je Tick
RING_SPIN_SPEED = (2.0, -3.0, 4.5, 6.0)


def _rot(axis, ang):
    a = np.array(axis, float); a /= np.linalg.norm(a)
    K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + math.sin(ang) * K + (1 - math.cos(ang)) * K @ K


def ring_matrix(i, tick):
    tx, ty, tz = RING_TILTS[i]
    tilt = _rot((1, 0, 0), tx) if i == 0 else (_rot((0, 0, 1), tz) @ _rot((0, 1, 0), ty) if i == 1 else
                                               _rot((1, 0, 0), tx) @ _rot((0, 1, 0), ty) @ _rot((0, 0, 1), tz))
    return _rot(RING_AXES[i], math.radians(RING_AXIS_SPEED[i] * tick)) @ tilt @ _rot((0, 1, 0), math.radians(RING_SPIN_SPEED[i] * tick))


def render_preview4(diam=5.2, ticks=(0, 20, 45, 80), state="open", out="ophaniel_ringe_ar12.png"):
    """Vier Ringe ineinander zu mehreren Zeitpunkten, darunter die Ringbilder einzeln."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    imgs = {n: paint(state, n).astype(float) / 255 for n in RING_ORDER}
    fig = plt.figure(figsize=(4.2 * len(ticks), 8.4), facecolor="#cfd8e3")
    light = np.array([0.3, 0.8, -0.5]); light /= np.linalg.norm(light)
    for col, tick in enumerate(ticks):
        ax = fig.add_subplot(2, len(ticks), col + 1, projection="3d")
        polys, cols = [], []
        for i, name in enumerate(RING_ORDER):
            img = imgs[name]; R = ring_matrix(i, tick) * (diam * RING_SCALE[i] / 2)
            N = 72
            for j in range(N):
                for k in range(N):
                    px = int((k + 0.5) / N * TEX); py = int((j + 0.5) / N * TEX)
                    if img[py, px, 3] < 0.5: continue
                    x0 = -1 + 2 * k / N; x1 = x0 + 2 / N; z0 = -1 + 2 * j / N; z1 = z0 + 2 / N
                    q = np.array([[x0, 0, z0], [x1, 0, z0], [x1, 0, z1], [x0, 0, z1]]) @ R.T
                    n = R @ np.array([0, 1, 0.0]); n /= np.linalg.norm(n)
                    sh = 0.6 + 0.4 * abs(np.dot(n, light))
                    polys.append(q[:, [0, 2, 1]]); cols.append(np.clip(img[py, px, :3] * sh, 0, 1))
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
        core = plt.Circle((0, 0), 0.0)
        ax.scatter([0], [0], [0], s=900, c=[[1, 0.97, 0.8]], alpha=0.9)
        ax.set_facecolor("#cfd8e3")
        ax.set_xlim(-2.0, 2.0); ax.set_ylim(-2.0, 2.0); ax.set_zlim(-2.0, 2.0)
        ax.set_box_aspect((1, 1, 1)); ax.view_init(10, -80); ax.axis("off")
        ax.set_title(f"nach {tick / 20:.1f} s", fontsize=12)
    for col, name in enumerate(RING_ORDER):
        ax = fig.add_subplot(2, len(RING_ORDER), len(RING_ORDER) + col + 1)
        ax.imshow(imgs[name]); ax.axis("off")
        ax.set_title({"ring": "Ring 1 (aussen, wie bisher)", "ring2": "Ring 2: 10 Augen, Wellengravur",
                      "ring3": "Ring 3: 8 Augen, Flammen", "ring4": "Ring 4 (innen): 6 Augen, Strahlen"}[name], fontsize=11)
    plt.tight_layout()
    os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
    plt.savefig(os.path.join(ROOT, "docs", out), dpi=70, facecolor="#cfd8e3")
    plt.close(fig)
