"""TP1: Arbeitsstation der Anhaenger – der Buchstand in zwei Formen (Entwurf).

  buchstand v0 Engelsstand   Quarz und Gold, kannelierte Saeule, zwei Federfluegel umfassen die Saeule
                             und tragen das schraege Pult (Kreuzritter)
            v1 Teufelsstand  Schwarzstein mit Glutrissen, Wirbelsaeulen-Saeule, Klauenfuesse greifen den Sockel,
                             zwei Klauenhaende halten das Pult seitlich fest (Satanisten)

Form wie das normale Lesepult: Sockelplatte, Saeule, schraeges Pult, darauf ein aufgeschlagener Codex.
Aufruf:  python tools/gen_buchstand.py <Ausgabeordner>
Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24 (Block: y 8..24), Vorderseite = -z.
"""
import os, sys
import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
from gen_models import Part
import gen_anhaenger as ga

TILT = 0.42                                                            # Pult vorn tiefer (wie beim Lesepult)


def _open_codex(desk, cover, page):
    book = desk.child(Part("codex", pivot=(0, -2.2, -0.5), rot=(0, 0, 0), style=cover))
    for sx in (-1, 1):
        half = book.child(Part(f"page_{sx}", pivot=(0, 0, 0), rot=(0, 0, sx * 0.12), style=page))
        x0 = 0 if sx > 0 else -6
        half.box(x0, -0.6, -4, 6, 0.6, 8, page)                         # Seiten
        half.box(x0 - 0.2 * sx if sx > 0 else x0 - 0.2, 0, -4.3, 6.2, 0.4, 8.6, cover)   # Deckel


def engelsstand(v):
    base = v.child(Part("base", style="quartz"))
    base.box(-8, 22, -8, 16, 2, 16, "plinth")                           # Sockelplatte mit Goldkante
    base.box(-5, 20.5, -5, 10, 1.5, 10, "quartz")                       # Stufe
    post = v.child(Part("post", style="column"))
    post.box(-3, 9, -3, 6, 11.5, 6, "column")                           # kannelierte Saeule
    post.box(-3.6, 18.6, -3.6, 7.2, 1.4, 7.2, "goldring")
    post.box(-3.6, 9.2, -3.6, 7.2, 1.4, 7.2, "goldring")
    desk = v.child(Part("desk", pivot=(0, 9, 0), rot=(TILT, 0, 0), style="quartz"))
    desk.box(-8, -2.2, -6.5, 16, 2.2, 13, "desk")                       # Pultplatte
    desk.box(-8, -2.6, -6.9, 16, 1.0, 0.8, "gold")                      # Buchleiste vorn
    _open_codex(desk, "leather", "pages")
    # zwei Federfluegel: wachsen seitlich aus der Saeule, steigen nach aussen an und tragen die Pultkanten
    for sx in (-1, 1):
        X = lambda x, w: x if sx > 0 else -x - w                         # Spiegeln fuer die rechte Seite
        w = v.child(Part(f"wing_{sx}", pivot=(sx * 2.8, 17.0, 1.2), rot=(0, -sx * 0.3, -sx * 0.85), style="feather"))
        w.box(X(0, 8), -1.6, -0.8, 8, 1.6, 1.6, "wingbone")              # Fluegelbogen
        w.box(X(0, 3), -2.4, -0.7, 3, 1, 1.4, "wingbone")                # Schulterwulst
        for i, (x0, ln) in enumerate([(0, 3.5), (1.6, 4.5), (3.2, 5.5), (4.8, 6.5), (6.4, 7.5)]):
            w.box(X(x0, 1.8), 0, -0.5 + 0.1 * i, 1.8, ln, 1.0, "feather")  # Schwungfedern, aussen laenger
        w.box(X(7.2, 1.6), -2.6, -0.6, 1.6, 1.4, 1.2, "feather")          # Spitze nach oben


def teufelsstand(v):
    base = v.child(Part("base", style="bstone"))
    base.box(-8, 22, -8, 16, 2, 16, "bplinth")
    base.box(-5, 20.5, -5, 10, 1.5, 10, "bstone")
    post = v.child(Part("post", style="spine"))
    for i, y in enumerate(range(9, 21, 2)):                             # Wirbel und Bandscheiben
        post.box(-2.5, y, -2.5, 5, 1.4, 5, "spine")
        post.box(-3.2, y + 1.4, -3.2, 6.4, 0.6, 6.4, "bone")
        post.box(-0.5, y + 0.2, 2.5, 1, 1, 1.6, "bone")                  # Dornfortsatz hinten
    desk = v.child(Part("desk", pivot=(0, 9, 0), rot=(TILT, 0, 0), style="bdesk"))
    desk.box(-8, -2.2, -6.5, 16, 2.2, 13, "bdesk")
    desk.box(-8, -2.6, -6.9, 16, 1.0, 0.8, "red")
    for sx in (-1, 1):                                                  # kleine Hoerner an den hinteren Ecken
        h = desk.child(Part(f"horn_{sx}", pivot=(sx * 6.8, -2.2, 5.6), rot=(0.5, 0, sx * 0.35), style="horn"))
        h.box(-0.7, -2.2, -0.7, 1.4, 2.4, 1.4)
        h.child(Part("tip", pivot=(0, -2.2, 0), rot=(0.55, 0, 0), style="horn")).box(-0.45, -2, -0.45, 0.9, 2.1, 0.9)
    _open_codex(desk, "black", "oldpages")
    # Klauenfuesse: vier Zehen greifen ueber den Sockelrand
    for ang in (0.785, 2.356, 3.927, 5.498):
        foot = v.child(Part(f"foot_{ang:.1f}", pivot=(0, 19.4, 0), rot=(0, ang, 0), style="claw"))
        toe = foot.child(Part("toe", pivot=(0, 0, -2.2), rot=(-1.42, 0, 0), style="scale"))
        toe.box(-1.1, 0, -1.1, 2.2, 6.8, 2.2, "scale")
        toe.box(-1.3, 2.5, -1.3, 2.6, 1.0, 2.6, "knuckle")
        toe.child(Part("talon", pivot=(0, 6.6, 0), rot=(1.45, 0, 0), style="claw")).box(-0.8, -0.4, -0.8, 1.6, 3.2, 1.6)
    # zwei Klauenhaende kommen aus der Saeule und greifen die Pultkanten seitlich
    for sx in (-1, 1):
        arm = v.child(Part(f"arm_{sx}", pivot=(sx * 2.2, 15.5, 0.5), rot=(0.05, 0, sx * 0.78), style="scale"))
        arm.box(-1.1, -7.2, -1.1, 2.2, 7.6, 2.2, "scale")
        arm.box(-1.3, -4.2, -1.3, 2.6, 1.0, 2.6, "knuckle")
        hand = arm.child(Part("hand", pivot=(0, -7.2, 0), rot=(0, 0, -sx * 0.78), style="scale"))
        hand.box(-1.4, -2.2, -2, 2.8, 2.4, 4, "scale")
        for fz in (-1.4, 0, 1.4):                                         # drei Krallen ueber die Pultkante
            f = hand.child(Part("finger", pivot=(0, -2.2, fz), rot=(0, 0, -sx * 0.5), style="scale"))
            f.box(-0.5, -2.6, -0.5, 1.0, 2.7, 1.0, "scale")
            f.child(Part("talon", pivot=(0, -2.6, 0), rot=(0, 0, -sx * 1.3), style="claw")).box(-0.4, -2.0, -0.4, 0.8, 2.1, 0.8)

FIGURES = [engelsstand, teufelsstand]
NAMES = ["Engelsstand (Kreuzritter)", "Teufelsstand (Satanisten)"]
PAL = [
    {"quartz": (232, 228, 218), "plinth": (226, 222, 212), "column": (236, 232, 222), "goldring": (214, 172, 64),
     "gold": (214, 172, 64), "desk": (238, 234, 226), "leather": (112, 66, 38), "pages": (236, 226, 194),
     "feather": (244, 242, 236), "wingbone": (236, 232, 224)},
    {"bstone": (44, 40, 46), "bplinth": (40, 36, 42), "spine": (60, 54, 56), "bone": (196, 184, 156), "bdesk": (52, 30, 32),
     "red": (150, 20, 26), "horn": (30, 26, 30), "black": (22, 19, 21), "oldpages": (200, 180, 132),
     "scale": (92, 38, 34), "knuckle": (70, 26, 24), "claw": (204, 190, 156)},
]


def paint(img, root, seed=11):
    rng = np.random.default_rng(seed)
    for vi, var in enumerate(root.children):
        pal = PAL[vi]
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
                if style == "plinth":
                    if side: px[yy == 0] = pal["gold"]
                    if fname == "top": px[(yy == 0) | (yy == fh - 1) | (xx == 0) | (xx == fw - 1)] = pal["gold"]
                if style == "column" and side:
                    px[(xx % 2 == 1)] -= 18                                      # Kanneluren
                if style in ("goldring", "gold"):
                    px[(xx + yy) % 3 == 0] += 18
                if style == "desk" and fname == "top":
                    px[(yy == 0) | (yy == fh - 1) | (xx == 0) | (xx == fw - 1)] = pal["gold"]
                    px[(yy == 1) | (yy == fh - 2) | (xx == 1) | (xx == fw - 2)] -= 10
                if style == "desk" and side:
                    px[yy == fh - 1] = pal["gold"]
                if style == "feather":
                    px[(yy % 3 == 2)] -= 16                                      # Federreihen
                    px[(xx % 2 == 1) & (yy % 3 != 2)] -= 6
                    if side: px[yy >= fh - 1] = np.array(pal["gold"]) * 0.9      # goldene Federspitzen
                if style == "wingbone" and side:
                    px[(yy % 2 == 0)] -= 10
                # --- Teufel
                if style in ("bstone", "bplinth", "bdesk"):
                    px[((xx * 3 + yy * 5) % 7 == 0)] -= 10
                    n = max(1, fw * fh // 40)
                    for _ in range(n):                                          # Glutrisse
                        cx, cy = rng.integers(0, fw), rng.integers(0, fh)
                        for _ in range(rng.integers(2, 6)):
                            if 0 <= cy < fh and 0 <= cx < fw:
                                px[cy, cx] = np.array((230, 70, 20)) + rng.normal(0, 10, 3)
                            cx += rng.integers(-1, 2); cy += rng.integers(0, 2)
                if style == "bdesk" and fname == "top":
                    px[(yy == 0) | (yy == fh - 1) | (xx == 0) | (xx == fw - 1)] = pal["red"]
                if style == "bplinth" and side:
                    px[yy == 0] = np.array(pal["red"]) * 0.8
                if style == "spine":
                    px[(yy == 0)] += 10
                if style == "bone":
                    px[(xx % 3 == 0)] -= 14
                if style == "scale":
                    px[((xx + (yy // 2) % 2) % 2 == 0)] -= 10
                if style in ("claw", "horn"):
                    px[(yy % 2 == 0)] += 12
                # --- Codex (aufgeschlagen)
                if style in ("pages", "oldpages") and fname == "top":
                    ink = (60, 40, 30) if style == "pages" else (150, 20, 26)
                    for r in range(1, fh - 1, 2):                                # Textzeilen
                        px[r, 1:fw - 1][rng.random(fw - 2) < 0.7] = ink
                    if style == "oldpages":
                        px[rng.random((fh, fw)) < 0.12] -= 22
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255


def build():
    root = Part("root")
    root.tex = 256
    for i, fn in enumerate(FIGURES):
        fn(root.child(Part(f"v{i}")))
    return root


def preview(root, img, path):
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    views = [(-55, 22, "schräg vorn"), (-90, 10, "vorn"), (0, 10, "Seite"), (125, 22, "hinten"), (-70, 55, "von oben")]
    fig = plt.figure(figsize=(21, 9))
    lim = ((-12, 12), (-12, 12), (-24.5, -2))
    for i, var in enumerate(root.children):
        quads = gm.collect_quads(var, img, False)
        for j, (az, el, label) in enumerate(views):
            ax = fig.add_subplot(2, 5, i * 5 + j + 1, projection="3d")
            ga._draw(ax, quads, az, elev=el, zoom=lim)
            ax.set_title(f"{NAMES[i]} – {label}", fontsize=13, color="white")
    plt.tight_layout(); plt.savefig(path, dpi=90, facecolor="#2b2a30")
    plt.close(fig)


if __name__ == "__main__":
    from PIL import Image
    out = sys.argv[1]
    root = build()
    used = gm.pack(root)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    paint(img, root)
    Image.fromarray(img, "RGBA").save(f"{out}/buchstand.png")
    preview(root, img, f"{out}/buchstand_vorschau.png")
    print("buchstand ok, Textur genutzt bis Zeile", used)
