"""TP1 (Operation Toppings): Anhaenger – Entwurf der beiden Figuren.

  anhaenger v0 Kreuzritter  Dorfbewohner-Koerper, weisse Robe mit rotem Kreuz (vorn und hinten), hoher
                            Stehkragen, blaue Augen, Codex (braunes Leder, Goldkreuz) mit beiden Haenden vor der Brust
            v1 Satanist     Illager-Koerper, schwarz-rote Robe, Kapuze mit Schatten ueber dem Gesicht, nur rote
                            Augenpunkte, Codex (schwarz, umgedrehtes rotes Kreuz)

Aufruf:  python tools/gen_anhaenger.py <Ausgabeordner>   (schreibt anhaenger.png und anhaenger_vorschau.png)
Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24, Vorderseite = -z.
"""
import os, sys, math
import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
from gen_models import Part, solve_forearm


# ---------------------------------------------------------------- gemeinsam: Koerper wie Dorfbewohner/Illager
# Haltungen: 0 bereit, 1 Schritt A (rechtes Bein vor), 2 Schritt B (linkes Bein vor)
POSES = ["bereit", "schritt_a", "schritt_b"]
SWING = 0.38


def _legs(v, boot, pose=0):
    for sx in (-1, 1):
        sw = 0.0 if pose == 0 else (SWING if (pose == 1) == (sx < 0) else -SWING)
        leg = v.child(Part(f"{'right' if sx < 0 else 'left'}_leg", pivot=(sx * 2, 12, 0), rot=(-sw, 0, 0), style="pants"))
        leg.box(-2, 0, -2, 4, 12, 4)
        leg.box(-2.2, 9, -2.6, 4.4, 3, 4.8, boot)


def _arms_codex(v, sleeve, cuff, hand, book_y=7.0, book_z=-6.6, wide=False):
    """Oberarme leicht nach vorn, Unterarme zum Codex, Haende greifen ihn seitlich."""
    t = 4.6 if wide else 4.0
    for sx in (-1, 1):
        side = "right" if sx < 0 else "left"
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 6, 0.5, 0), rot=(-0.28 if book_y < 9 else -0.1, 0, -sx * 0.06), style=sleeve))
        arm.box(-t / 2, -1, -t / 2, t, 7, t)
        elbow = (sx * 6.3, 6.4, -1.6) if book_y < 9 else (sx * 6.2, 6.6, -0.6)
        hands = (sx * 3.9, book_y + 0.5, book_z + 0.4)
        rot, n = solve_forearm(elbow, hands)
        fa = v.child(Part(f"{side}_forearm", pivot=elbow, rot=rot, style=sleeve))
        L = int(round(n))
        fa.box(-t / 2 + 0.2, -0.5, -t / 2 + 0.2, t - 0.4, L - 1.5, t - 0.4)
        fa.box(-t / 2, L - 3, -t / 2, t, 1.5, t, cuff)                     # Aermelsaum
        fa.box(-1.3, L - 1.8, -1.3, 2.6, 3, 2.6, hand)                     # Hand


def _codex(v, y, z, tilt, cover, pages, spine):
    """Geschlossener Codex, aufrecht vor der Brust. Vorderdeckel = Stil cover_front (traegt das Symbol)."""
    c = v.child(Part("codex", pivot=(0, y, z), rot=(tilt, 0, 0), style=cover))
    c.box(-3.2, -4.2, -1.35, 6.4, 8.4, 0.5, cover + "_front")            # Vorderdeckel
    c.box(-3.2, -4.2, 0.85, 6.4, 8.4, 0.5, cover)                         # Rueckdeckel
    c.box(-3.6, -4.2, -1.35, 0.6, 8.4, 2.7, spine)                        # Ruecken (Buende)
    c.box(-3.0, -3.9, -0.85, 6.0, 7.8, 1.7, pages)                        # Seiten
    for cy in (-4.4, 3.9):                                                # Metallecken
        c.box(2.4, cy, -1.5, 1.0, 0.7, 0.8, "metal")


# ---------------------------------------------------------------- v0 Kreuzritter
def kreuzritter(v, pose=0):
    _legs(v, "boot", pose)
    body = v.child(Part("body", style="robe"))
    body.box(-4, 0, -3, 8, 12, 6, "tabard")                               # Oberkoerper mit Kreuz
    body.box(-4.5, 10, -3.5, 9, 12, 7, "robe")                            # Rock bis zu den Knoecheln
    body.box(-4.7, 9.6, -3.7, 9.4, 1.4, 7.4, "belt")                     # Guertel
    body.box(-1, 9.4, -3.9, 2, 1.8, 0.4, "metal")                         # Schnalle
    head = v.child(Part("head", pivot=(0, 0, 0), style="vface"))
    head.box(-4, -10, -4, 8, 10, 8, "vface")
    head.box(-1, -3, -6, 2, 4, 2, "nose")
    # hoher Stehkragen: hinten und seitlich, oben nach aussen gestellt, vorn offen
    col = v.child(Part("collar", style="collar"))
    col.child(Part("collar_back", pivot=(0, 0.5, 4.2), rot=(-0.22, 0, 0), style="collar")).box(-5, -6.5, 0, 10, 7, 1)
    for sx in (-1, 1):
        s = col.child(Part(f"collar_{'right' if sx < 0 else 'left'}", pivot=(sx * 4.3, 0.5, 0), rot=(0, 0, sx * 0.2), style="collar"))
        s.box(-0.5 if sx < 0 else -0.5, -6.5, -2.6, 1, 7, 7.2)
    col.box(-5, -0.5, -3.6, 10, 1.2, 8, "collar")                          # Kragensaum auf den Schultern
    _arms_codex(v, "robe", "cuff", "skin", book_y=11.2, book_z=-5.6)
    _codex(v, 11.2, -5.6, -0.1, "leather", "pages", "leather_d")       # tief vor dem Bauch: Kreuz bleibt sichtbar


# ---------------------------------------------------------------- v1 Satanist
def satanist(v, pose=0):
    _legs(v, "boot", pose)
    body = v.child(Part("body", style="robe"))
    body.box(-4, 0, -3, 8, 12, 6, "robe")
    body.box(-4.5, 10, -3.5, 9, 12, 7, "skirt")                           # Rock mit roter Mittelbahn
    body.box(-4.7, 9.6, -3.7, 9.4, 1.2, 7.4, "rope")                     # rote Kordel
    body.box(1.6, 10.6, -3.9, 0.8, 4.5, 0.8, "rope")                      # herabhaengendes Kordelende
    body.box(-5.2, -0.6, -3.8, 10.4, 3, 7.6, "mantle")                    # Schulterumhang der Kapuze
    head = v.child(Part("head", pivot=(0, 0, 0), style="sface"))
    head.box(-4, -10, -4, 8, 10, 8, "sface")
    head.box(-1, -3, -6, 2, 4, 2, "snose")
    # Kapuze: oben, seitlich, hinten; vorn 1,5 px Ueberstand -> das Gesicht liegt im Schatten
    hood = v.child(Part("hood", style="hood"))
    hood.box(-5, -11, -5.6, 10, 1, 10.1)                                  # Dach
    hood.box(-5, -10, -5.6, 10, 1.6, 1, "hood_rim")                       # Stirnrand vorn
    for sx in (-1, 1):
        hood.box(4 if sx > 0 else -5, -10, -5.6, 1, 10.5, 10.1, "hood_side")
    hood.box(-5, -10, 3.5, 10, 10.5, 1)                                   # Hinterkopf
    hood.child(Part("hood_tip", pivot=(0, -10.6, 2.2), rot=(-1.15, 0, 0), style="hood")).box(-2, -2.2, -1.6, 4, 2.6, 3.4)
    _arms_codex(v, "sleeve", "cuff", "gskin", book_y=7.6, book_z=-6.8, wide=True)
    _codex(v, 7.6, -6.8, -0.18, "black", "oldpages", "black_d")


FIGURES = [kreuzritter, satanist]
NAMES = ["Kreuzritter", "Satanist"]

PAL = [
    {"robe": (226, 224, 216), "tabard": (232, 230, 222), "cross": (172, 26, 30), "belt": (98, 64, 40), "boot": (74, 50, 34),
     "pants": (120, 98, 76), "metal": (212, 172, 66), "collar": (236, 234, 228), "gold": (214, 174, 66), "cuff": (172, 26, 30),
     "skin": (186, 134, 106), "vface": (186, 134, 106), "nose": (176, 124, 98), "brow": (88, 58, 42), "eye": (46, 108, 214),
     "leather": (112, 66, 38), "leather_front": (112, 66, 38), "leather_d": (80, 46, 26), "pages": (232, 220, 186)},
    {"robe": (30, 26, 30), "skirt": (30, 26, 30), "sleeve": (34, 30, 34), "mantle": (26, 22, 26), "red": (150, 20, 26),
     "rope": (140, 22, 26), "cuff": (140, 20, 24), "boot": (24, 20, 22), "pants": (44, 38, 42), "metal": (120, 110, 100),
     "hood": (28, 24, 28), "hood_rim": (28, 24, 28), "hood_side": (28, 24, 28), "sface": (20, 17, 19), "snose": (36, 33, 37),
     "gskin": (128, 136, 136), "eye": (255, 36, 24), "black": (22, 19, 21), "black_front": (22, 19, 21), "black_d": (44, 12, 14),
     "oldpages": (200, 180, 132)},
]


def paint(img, root, seed=7):
    rng = np.random.default_rng(seed)
    for vi, var in enumerate(root.children):
        pal = PAL[vi]
        vi = 0 if "cross" in pal else 1                                     # Figur (Kreuzritter/Satanist)
        for part, b in gm.boxes_of(var):
            style = b["style"]
            base = np.array(pal.get(style, (255, 0, 255)), float)
            for fname, (u, v, fw, fh) in gm.face_rects(b).items():
                if fw <= 0 or fh <= 0: continue
                px = base + rng.normal(0, 2.5, (fh, fw, 1)) + rng.normal(0, 1.2, (fh, fw, 3))
                yy, xx = np.mgrid[0:fh, 0:fw]
                side = fname in ("front", "back", "east", "west")
                if fname == "top": px += 6
                if fname == "bottom": px -= 14
                # --- Stoffe
                if style in ("robe", "tabard", "skirt", "sleeve", "mantle") and side:
                    px[(xx % 3 == 1)] -= 9 if vi == 0 else 5                     # Falten
                if style in ("robe", "skirt") and side and part.name == "body" and b["s"][1] >= 12 and b["o"][1] >= 10:
                    if vi == 0:
                        px[yy >= fh - 1] = pal["cross"]                         # roter Saum
                        px[yy == fh - 2] = pal["gold"]
                    else:
                        px[yy >= fh - 2] = pal["red"]                           # roter Saum
                        if fname == "front":
                            mid = fw // 2
                            px[:, mid - 1:mid + 1] = pal["red"]                 # rote Mittelbahn vorn
                            px[:, mid - 1] -= 20
                if style == "tabard" and fname in ("front", "back"):
                    c = np.array(pal["cross"])
                    px[1:11, 3:5] = c                                           # Kreuz: Laengsbalken
                    px[3:5, 1:7] = c                                            # Querbalken
                    px[1:11, 3] -= 18; px[3, 1:7] += 10
                if style == "mantle" and side:
                    px[yy == fh - 1] = pal["red"]                               # roter Rand am Umhang
                if style == "sleeve" and side:
                    px[yy == 0] -= 6
                if style in ("rope",):
                    px[((xx + yy) % 2 == 0)] -= 22
                if style == "belt" and side:
                    px[yy == 0] += 14
                if style == "collar":
                    px[yy == 0] = pal["gold"]                                   # Goldkante oben
                    if fname in ("front", "back", "east", "west") and fh > 3:
                        px[yy == 1] -= 10
                if style == "cuff":
                    px[yy == fh - 1] -= 20
                if style in ("hood", "hood_side", "hood_rim"):
                    px[((xx + yy) % 3 == 0)] -= 4
                if style == "hood_side" and fname in ("east", "west"):
                    px[:, :1 if fname == "east" else 0] = px[:, :1 if fname == "east" else 0]
                if style in ("hood_side", "hood_rim") and fname == "front":
                    px[:] = np.array(pal["red"]) * 0.5 + rng.normal(0, 2, (fh, fw, 1))                           # rotes Futter an der Kapuzenkante
                if style == "boot":
                    px[yy == 0] += 10
                # --- Gesichter
                if style == "vface" and fname == "front":
                    px[4, 1:7] = pal["brow"]                                    # durchgehende Braue wie Dorfbewohner
                    px[5, 1:3] = (244, 244, 240); px[5, 5:7] = (244, 244, 240)
                    px[5, 2] = pal["eye"]; px[5, 5] = pal["eye"]                # blaue Iris innen, direkt ueber der Nase
                    px[6:9, 1] -= 8; px[6:9, 6] -= 8
                if style == "sface":
                    # Schatten: oben fast schwarz, zum Kinn hin minimal heller
                    px += (yy[..., None] / max(fh - 1, 1)) * 22
                    if fname == "front":
                        e = np.array(pal["eye"])
                        px[5, 2] = e; px[5, 5] = e                              # nur rote Punkte als Augen
                        px[5, 1] = px[5, 1] * 0.55 + e * 0.25                   # schwaches Gluehen
                        px[5, 6] = px[5, 6] * 0.55 + e * 0.25
                if style == "snose":
                    px += (yy[..., None] / max(fh - 1, 1)) * 18                 # Nasenspitze ragt minimal ins Licht
                # --- Codex
                if style in ("pages", "oldpages"):
                    if fname in ("west", "top", "bottom"):
                        px[(yy % 2 == 0)] -= 16 if fname == "west" else 0
                        px[(xx % 2 == 0)] -= 0 if fname == "west" else 14
                    if style == "oldpages":
                        px[rng.random((fh, fw)) < 0.15] -= 22                   # Flecken
                if style == "leather_front" and fname == "front":
                    g = np.array(pal["gold"])
                    px[0, :] = g; px[-1, :] = g; px[:, 0] = g; px[:, -1] = g    # Goldrahmen
                    px[2:7, 3] = g; px[3, 2:5] = g                              # Goldkreuz
                    px[2:7, 2] = px[2:7, 2] * 0.6 + g * 0.4
                if style == "black_front" and fname == "front":
                    r = np.array(pal["red"])
                    px[0, :] = r * 0.7; px[-1, :] = r * 0.7; px[:, 0] = r * 0.7; px[:, -1] = r * 0.7
                    px[1:7, 3] = r; px[5, 2:5] = r                              # umgedrehtes Kreuz
                if style in ("leather", "black") and fname in ("back",):
                    px[(yy % 4 == 0)] -= 6
                if style in ("leather_d", "black_d") and fname in ("east",):
                    px[(yy % 3 == 0)] += 18                                     # Buende am Ruecken
                if style == "metal":
                    px[(xx + yy) % 2 == 0] += 18
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255


def build():
    root = Part("root")
    root.tex = 128
    for i, fn in enumerate(FIGURES):
        fn(root.child(Part(f"v{i}")))
    return root


def _draw(ax, quads, az, elev=8, zoom=None):
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    light = np.array([0.45, -0.7, 0.6]); light /= np.linalg.norm(light)
    polys, cols = [], []
    for quad, col in quads:
        pts = np.stack([quad[:, 0], quad[:, 2], -quad[:, 1]], axis=1)
        nrm = np.cross(pts[1] - pts[0], pts[3] - pts[0]); nl = np.linalg.norm(nrm)
        sh = 0.55 + 0.45 * abs(np.dot(nrm / nl, light)) if nl > 0 else 0.8
        polys.append(pts); cols.append(np.clip(col * sh, 0, 1))
    ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none", linewidths=0))
    if zoom:
        (x0, x1), (y0, y1), (z0, z1) = zoom
    else:
        (x0, x1), (y0, y1), (z0, z1) = (-8.5, 8.5), (-8.5, 8.5), (-24.5, 12.5)
    ax.set_xlim(x0, x1); ax.set_ylim(y0, y1); ax.set_zlim(z0, z1)
    ax.set_box_aspect((x1 - x0, y1 - y0, z1 - z0))
    ax.view_init(elev, az); ax.axis("off"); ax.set_facecolor("#8e8a92")


def preview(root, img, path):
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    views = [(-60, "schräg vorn"), (-90, "vorn"), (-15, "Seite"), (120, "hinten")]
    fig = plt.figure(figsize=(20, 13))
    for i, var in enumerate(root.children):
        quads = gm.collect_quads(var, img, False)
        for j, (az, label) in enumerate(views):
            ax = fig.add_subplot(2, 5, i * 5 + j + 1, projection="3d")
            _draw(ax, quads, az)
            ax.set_title(f"{NAMES[i]} – {label}", fontsize=14, color="white")
        ax = fig.add_subplot(2, 5, i * 5 + 5, projection="3d")
        _draw(ax, quads, -75, elev=4, zoom=((-7, 7), (-10, 4), (-5, 13)))
        ax.set_title(f"{NAMES[i]} – Gesicht", fontsize=14, color="white")
    plt.tight_layout(); plt.savefig(path, dpi=90, facecolor="#2b2a30")
    plt.close(fig)


if __name__ == "__main__":
    from PIL import Image
    out = sys.argv[1]
    root = build()
    used = gm.pack(root)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    paint(img, root)
    Image.fromarray(img, "RGBA").save(f"{out}/anhaenger.png")
    preview(root, img, f"{out}/anhaenger_vorschau.png")
    print("anhaenger ok, Textur genutzt bis Zeile", used)
