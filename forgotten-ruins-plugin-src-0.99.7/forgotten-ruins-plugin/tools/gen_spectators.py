"""Paket 1C (SH9): Zuschauer-Teufel fuer die Raenge des Kolosseums.

Drei neue kleine Teufel, nur Deko (keine KI). Jede Figur gibt es in drei Haltungen, die das Plugin als ganze
Modelle wechselt: 0 steht, 1 jubelt (Arme hoch), 2 buht (vorgebeugt, Faeuste nach unten).

  zuschauer v0 Wicht      rundlich, rote Haut, grosser Kopf, Stummelhoerner, Stummelfluegel, Pfeilschwanz
            v1 Langhorn   duerr, aschgrau-violett, lange gebogene Hoerner, grosse Ohren
            v2 Wanst      dick, ockerbraun, Hauer, ein Horn abgebrochen, Lendenschurz

Aufruf:  python tools/gen_spectators.py <Ausgabeordner>     (schreibt zuschauer_vorschau.png)
Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24, Vorderseite = -z.
"""
import os, sys
import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
import gen_servants as gs
from gen_models import Part

POSES = ["steht", "jubelt", "buht"]

# Armhaltung je Pose: (Oberarm rx, rz nach aussen), Unterarm rx, Kopf rx, Rumpf rx
ARMS = {0: ((-0.15, 0.12), -0.25, 0.0, 0.0),
        1: ((-2.75, -0.55), -0.15, -0.35, -0.08),
        2: ((-1.0, 0.25), 1.1, 0.3, 0.3)}


def _arms(body, pose, x, y, length, thick, style="skin", claw="claw"):
    (rx, rz), fx, _, _ = ARMS[pose]
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * x, y, 0), rot=(rx, 0, -sx * rz), style=style))
        arm.box(-thick / 2, -0.5, -thick / 2, thick, length, thick)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, length - 0.5, 0), rot=(fx, 0, 0), style=style))
        fore.box(-thick / 2 + 0.15, 0, -thick / 2 + 0.15, thick - 0.3, length - 0.5, thick - 0.3)
        fore.box(-thick / 2 - 0.25, length - 1, -thick / 2 - 0.25, thick + 0.5, 1.8, thick + 0.5)     # Faust
        if pose == 1:                                                                               # gespreizte Krallen
            for cx in (-0.9, 0, 0.9):
                fore.box(cx - 0.3, length + 0.6, -0.3, 0.6, 1.4, 0.6, claw)


def _tail(pelvis, y, z, n=6):
    tail = pelvis.child(Part("tail", pivot=(0, y, z), rot=(0.9, 0, 0), style="skin"))
    tail.box(-0.5, 0, -0.5, 1, 1, n)
    tail.box(-1.4, -0.5, n - 0.5, 2.8, 2, 2.2, "horn")


def wicht(v, pose=0):
    """v0: Wicht. Rundlich, rote Haut, grosser Kopf, Stummelhoerner, Stummelfluegel, Pfeilschwanz."""
    _, _, hx, bx = ARMS[pose]
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2, 17, 0), style="skin"))
        leg.box(-1.5, 0, -1.5, 3, 5.5, 3)
        leg.box(-1.75, 5, -3, 3.5, 2, 4.5, "hoof")
    pelvis = v.child(Part("pelvis", style="skin"))
    pelvis.box(-3.5, 14.5, -2.5, 7, 3.5, 5)
    _tail(pelvis, 16, 2.2)
    body = v.child(Part("body", pivot=(0, 15, 0), rot=(bx, 0, 0), style="skin"))
    body.box(-4, -7, -3, 8, 7.5, 6)
    body.box(-3, -4.5, -3.6, 6, 4.5, 1, "rib")                       # heller Bauch
    head = body.child(Part("head", pivot=(0, -7, 0), rot=(hx, 0, 0), style="gface"))
    head.box(-4.5, -8, -4.5, 9, 8, 9, "gface")
    head.box(-3, -2.4, -5.1, 6, 1.4, 1, "snout")                     # breites Grinsen
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 4.5, -4.5, 0), rot=(0, sx * -0.3, sx * -0.3), style="skin"))
        ear.box(min(0, sx * 4), -1, -0.5, 4, 2, 1)
        horn = head.child(Part(f"{side}_horn", pivot=(sx * 2.8, -7.5, -1.5), rot=(-0.25, 0, sx * 0.3), style="horn"))
        horn.box(-0.9, -2.6, -0.9, 1.8, 3, 1.8)
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 2.5, -5.5, 3), rot=(-0.2, sx * 0.6, sx * (0.9 if pose == 1 else 0.5)), style="horn"))
        wing.box(-0.5, -4.5, -0.5, 1, 5, 1.2)
        wing.box(-0.25, -4, 0.7, 0.5, 5.5, 3.5, "membrane")
    _arms(body, pose, 4.6, -6, 4.5, 2.2)


def langhorn(v, pose=0):
    """v1: Langhorn. Duerr, aschgrau-violett, lange gebogene Hoerner, grosse Ohren."""
    _, _, hx, bx = ARMS[pose]
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 1.6, 14, 0), style="skin"))
        leg.box(-1, 0, -1, 2, 8.5, 2)
        leg.box(-1.25, 8, -2.6, 2.5, 2, 3.8, "hoof")
    pelvis = v.child(Part("pelvis", style="cloth"))
    pelvis.box(-3, 11.5, -2, 6, 3.5, 4)
    pelvis.box(-2, 14.5, -2.2, 4, 3, 0.8, "cloth")                   # Fetzen vorn
    _tail(pelvis, 13, 1.7, 8)
    body = v.child(Part("body", pivot=(0, 12, 0), rot=(bx + 0.08, 0, 0), style="skin"))
    body.box(-3, -8, -2, 6, 8.5, 4)
    body.box(-2.5, -6.5, -2.5, 5, 4, 0.8, "rib")
    head = body.child(Part("head", pivot=(0, -8, 0), rot=(hx - 0.05, 0, 0), style="face2"))
    head.box(-3, -7, -3.5, 6, 7, 6.5, "face2")
    head.box(-1.5, -1.2, -4.3, 3, 2.2, 1.2, "snout")                 # spitzes Kinn
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 3, -4.5, 0), rot=(0, sx * -0.25, sx * -0.6), style="skin"))
        ear.box(min(0, sx * 6), -1, -0.5, 6, 2, 1)
        h1 = head.child(Part(f"{side}_horn", pivot=(sx * 2, -6.5, -0.5), rot=(0.25, 0, sx * 0.4), style="horn"))
        h1.box(-0.8, -5, -0.8, 1.6, 5.5, 1.6)
        h2 = h1.child(Part(f"{side}_horn2", pivot=(0, -5, 0), rot=(-0.7, 0, sx * -0.35), style="horn"))
        h2.box(-0.6, -5, -0.6, 1.2, 5.3, 1.2)
        h2.box(-0.35, -7, -0.35, 0.7, 2.2, 0.7)
    _arms(body, pose, 3.6, -7, 6.5, 1.6)


def wanst(v, pose=0):
    """v2: Wanst. Dick, ockerbraun, Hauer, ein Horn abgebrochen, Lendenschurz."""
    _, _, hx, bx = ARMS[pose]
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 3, 18, 0), style="skin"))
        leg.box(-2, 0, -2, 4, 4.5, 4)
        leg.box(-2.25, 4, -3.5, 4.5, 2, 5.5, "hoof")
    pelvis = v.child(Part("pelvis", style="cloth"))
    pelvis.box(-5.5, 14.5, -3.5, 11, 4, 7)
    pelvis.box(-3, 18, -3.8, 6, 3, 0.8, "cloth")
    _tail(pelvis, 16, 3.2, 5)
    body = v.child(Part("body", pivot=(0, 15, 0), rot=(bx * 0.7, 0, 0), style="skin"))
    body.box(-5.5, -8, -3.5, 11, 8.5, 7)
    body.box(-4.5, -6, -5, 9, 6.5, 2, "rib")                         # Wampe
    head = body.child(Part("head", pivot=(0, -8, -0.5), rot=(hx, 0, 0), style="goat"))
    head.box(-3.5, -6.5, -3.5, 7, 6.5, 7, "goat")
    head.box(-3, -2.5, -5, 6, 2.5, 1.6, "snout")                     # Schnauze
    head.box(-3.1, -4, -4.6, 0.9, 2, 0.9, "horn")                    # Hauer
    head.box(2.2, -4, -4.6, 0.9, 2, 0.9, "horn")
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 3.5, -3.5, 0.5), rot=(0, 0, sx * 0.45), style="skin"))
        ear.box(min(0, sx * 3.5), -1, -0.5, 3.5, 2.2, 1)
        horn = head.child(Part(f"{side}_horn", pivot=(sx * 2.4, -6, 0), rot=(0, 0, sx * 0.75), style="horn"))
        horn.box(-1, -3, -1, 2, 3.5, 2)
        if sx > 0:                                                    # nur das linke Horn ist ganz
            horn.child(Part("horn_tip", pivot=(0, -3, 0), rot=(0, 0, -0.9), style="horn")).box(-0.75, -3.5, -0.75, 1.5, 3.8, 1.5)
    _arms(body, pose, 6.2, -7, 5, 2.8)


FIGURES = [wicht, langhorn, wanst]
PAL = [
    {"skin": (168, 44, 36), "stone": (168, 44, 36), "gface": (176, 50, 40), "rib": (206, 96, 70), "snout": (70, 18, 18),
     "horn": (228, 214, 180), "hoof": (40, 24, 22), "claw": (236, 224, 196), "membrane": (104, 22, 26), "cloth": (60, 30, 26),
     "dark": (40, 10, 10), "eye": (255, 220, 60)},
    {"skin": (104, 92, 116), "stone": (104, 92, 116), "face2": (112, 100, 124), "rib": (88, 76, 100), "snout": (84, 72, 96),
     "horn": (30, 26, 32), "hoof": (26, 22, 28), "claw": (30, 26, 32), "membrane": (70, 40, 80), "cloth": (96, 26, 30),
     "dark": (20, 14, 24), "eye": (120, 255, 120)},
    {"skin": (160, 108, 52), "stone": (160, 108, 52), "goat": (166, 114, 56), "rib": (190, 146, 86), "snout": (120, 76, 40),
     "horn": (222, 212, 184), "hoof": (44, 32, 22), "claw": (60, 44, 30), "membrane": (110, 60, 30), "cloth": (70, 20, 22),
     "dark": (36, 22, 12), "eye": (255, 80, 30)},
]


def build():
    """Wurzel mit 9 Kindern: je Figur drei Haltungen (v{figur}_{pose})."""
    root = Part("root")
    root.tex = 256
    for i, fn in enumerate(FIGURES):
        for p in range(len(POSES)):
            var = root.child(Part(f"v{i}_{p}"))
            fn(var, p)
    return root


def paint(img, root, seed=31):
    gs.PAL["zuschauer"] = [PAL[i // len(POSES)] for i in range(len(root.children))]
    gs.paint(img, "zuschauer", root, seed)


def preview(root, img, path):
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    names = ["Wicht", "Langhorn", "Wanst"]
    fig = plt.figure(figsize=(15, 13.5))
    light = np.array([0.5, -0.6, 0.65]); light /= np.linalg.norm(light)
    for i, var in enumerate(root.children):
        quads = gm.collect_quads(var, img, False)
        ax = fig.add_subplot(3, 3, i + 1, projection="3d")
        polys, cols = [], []
        for quad, col in quads:
            pts = np.stack([quad[:, 0], quad[:, 2], -quad[:, 1]], axis=1)
            nrm = np.cross(pts[1] - pts[0], pts[3] - pts[0]); nl = np.linalg.norm(nrm)
            sh = 0.55 + 0.45 * abs(np.dot(nrm / nl, light)) if nl > 0 else 0.8
            polys.append(pts); cols.append(np.clip(col * sh, 0, 1))
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none", linewidths=0))
        ax.set_xlim(-12, 12); ax.set_ylim(-12, 12); ax.set_zlim(-24, 12)
        ax.set_box_aspect((24, 24, 36)); ax.view_init(8, -62); ax.axis("off"); ax.set_facecolor("#cfc4bb")
        ax.set_title(f"{names[i // 3]} – {POSES[i % 3]}", fontsize=15, color="white")
    plt.tight_layout(); plt.savefig(path, dpi=70, facecolor="#3a2622")
    plt.close(fig)


if __name__ == "__main__":
    from PIL import Image
    out = sys.argv[1]
    root = build()
    used = gm.pack(root)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    paint(img, root)
    Image.fromarray(img, "RGBA").save(f"{out}/zuschauer.png")
    preview(root, img, f"{out}/zuschauer_vorschau.png")
    print("zuschauer ok, Textur genutzt bis Zeile", used, "Teile:", [len(list(gm.boxes_of(c))) for c in root.children[::3]])
