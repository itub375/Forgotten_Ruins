"""Paket 2E (AR14): Heuschrecke fuer Ophaniels Heuschreckenplage.

Echte Wanderheuschrecke, gruen-braun, etwa einen halben Block lang: Kopf mit Facettenaugen und Fuehlern, Halsschild,
langer Hinterleib, braune Deckfluegel mit dunklen Flecken, blassgelbe Hinterfluegel (nur im Flug sichtbar), sechs
Beine mit grossen Sprungbeinen (gestreifte Schenkel, roetliche Schienen mit Dornen).

Jede Haltung wird zu EINEM Item-Modell gebacken (wie die Zuschauer, gen_crowd.bake), damit eine Heuschrecke nur ein
Item-Display braucht:
  models|items/heuschrecke/sitzen      am Boden
  models|items/heuschrecke/flug_a      Fluegel oben (Flug, Bild 1)
  models|items/heuschrecke/flug_b      Fluegel unten (Flug, Bild 2)
  textures/block/statue/heuschrecke.png

Modellraum: Mitte C ueber dem Boden, verkleinert um K. Das Plugin zeigt sie mit translate(C) * scale(1 / K)
(LocustSwarm.MODEL_CENTER / MODEL_SCALE).

Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y = 24, Vorderseite = -z, rechts = -x.
Aufruf:  python tools/gen_heuschrecke.py [--preview]
"""
import os, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
from gen_models import Part

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
POSES = ["sitzen", "flug_a", "flug_b"]
K = 0.4                       # gebaut ist sie 1,25 Bloecke lang; im Spiel 0,5 Bloecke
C = np.array([0.0, 0.35, 0.0])

PAL = {"body": (116, 138, 62), "pronotum": (100, 122, 52), "abdomen": (132, 142, 74), "head": (122, 144, 66),
       "eye": (78, 58, 44), "antenna": (96, 86, 52), "mouth": (84, 76, 44), "wing": (138, 118, 74),
       "hindwing": (222, 210, 160), "leg": (110, 132, 56), "femur": (122, 140, 64), "tibia": (156, 96, 62),
       "tarsus": (96, 76, 48)}


def locust(v, pose):
    flying = pose > 0
    up = pose == 1
    # ---- Kopf: senkrechtes Gesicht, Facettenaugen seitlich, Fuehler nach vorn oben
    head = v.child(Part("head", pivot=(0, 16.5, -6.6), rot=(0.25 if flying else 0.1, 0, 0), style="head"))
    head.box(-2.1, -2.6, -4.2, 4.2, 5.4, 4.2)
    head.box(-1.6, 2.6, -4.4, 3.2, 1.2, 1.6, "mouth")               # Mundwerkzeuge
    head.box(-2.6, -2.0, -3.4, 0.7, 2.0, 2.0, "eye")
    head.box(1.9, -2.0, -3.4, 0.7, 2.0, 2.0, "eye")
    for side, sx in (("right", -1), ("left", 1)):
        ant = head.child(Part(f"{side}_antenna", pivot=(sx * 0.9, -2.3, -3.8),
                              rot=(0.55 if not flying else 0.25, sx * 0.25, 0), style="antenna"))
        ant.box(-0.25, -0.25, -7.5, 0.5, 0.5, 7.5)
    # ---- Halsschild (Sattel) und Brust
    v.child(Part("pronotum", style="pronotum")).box(-2.7, 13.6, -6.8, 5.4, 5.8, 5.4)
    v.child(Part("thorax", style="body")).box(-2.3, 15.0, -1.6, 4.6, 4.4, 3.2)
    # ---- Hinterleib, im Flug leicht nach unten
    ab = v.child(Part("abdomen", pivot=(0, 17.2, 1.4), rot=(-0.12 if flying else 0.0, 0, 0), style="abdomen"))
    ab.box(-2.1, -1.9, 0, 4.2, 3.8, 6.0)
    ab.box(-1.8, -1.6, 6.0, 3.6, 3.2, 3.6)
    ab.box(-1.3, -1.1, 9.6, 2.6, 2.3, 2.0)
    # ---- Fluegel: Deckfluegel (braun, gefleckt) und Hinterfluegel (blassgelb, nur im Flug offen)
    for side, sx in (("right", -1), ("left", 1)):
        if not flying:                                         # in Ruhe: dachfoermig ueber dem Ruecken, Hinterfluegel darunter
            fw = v.child(Part(f"{side}_wing", pivot=(sx * 1.2, 14.4, -3.6), rot=(-0.06, 0, -sx * 0.42), style="wing"))
            hw = v.child(Part(f"{side}_hindwing", pivot=(sx * 0.9, 14.9, -3.0), rot=(-0.05, 0, -sx * 0.3), style="hindwing"))
        else:
            lift = 0.55 if up else -0.3                        # Fluegelschlag: oben bzw. unten
            fw = v.child(Part(f"{side}_wing", pivot=(sx * 1.6, 14.2, -4.2), rot=(0.0, sx * 1.4, -sx * lift), style="wing"))
            hw = v.child(Part(f"{side}_hindwing", pivot=(sx * 1.6, 14.6, -1.6), rot=(0.0, sx * 1.95, -sx * lift * 1.15),
                              style="hindwing"))
        fw.box(-1.15, -0.25, 0, 2.3, 0.5, 15.0)
        hw.box(-1.0, -0.2, 0, 2.0, 0.4, 13.0) if not flying else None
        if flying: hw.box(-1.0, -0.2, 0, 2.0, 0.4, 13.0)
    # ---- Beine: vorn und Mitte klein, hinten die grossen Sprungbeine
    for side, sx in (("right", -1), ("left", 1)):
        for i, (z, spread) in enumerate(((-5.4, -0.35), (-1.0, 0.1))):
            leg = v.child(Part(f"{side}_leg{i}", pivot=(sx * 2.2, 18.6, z),
                               rot=((0.6 if flying else 0.15) + spread * 0.3, 0, sx * (0.9 if not flying else 0.3)), style="leg"))
            leg.box(-0.35, 0, -0.35, 0.7, 3.6, 0.7)
            foot = leg.child(Part(f"{side}_foot{i}", pivot=(0, 3.4, 0), rot=(0, 0, -sx * 0.9), style="tarsus"))
            foot.box(-0.3, 0, -0.3, 0.6, 2.4, 0.6)
        # Schenkel: vom Brustende nach hinten oben, Schiene zurueck nach vorn unten bis zum Boden
        femur = v.child(Part(f"{side}_femur", pivot=(sx * 2.6, 17.8, 0.2),
                             rot=(0.5 if not flying else 0.12, sx * 0.14, 0), style="femur"))
        femur.box(-0.9, -1.4, 0, 1.8, 2.6, 10.5)
        tibia = femur.child(Part(f"{side}_tibia", pivot=(0, 0.6, 10.2),
                                 rot=(-2.6 if not flying else -0.35, 0, 0), style="tibia"))
        tibia.box(-0.4, -0.4, 0, 0.8, 0.8, 9.6)
        tarsus = tibia.child(Part(f"{side}_tarsus", pivot=(0, 0, 9.4), rot=(1.2 if not flying else 0.2, 0, 0), style="tarsus"))
        tarsus.box(-0.35, -0.3, 0, 0.7, 0.6, 3.0)


def build(pose):
    root = Part("root")
    root.tex = 128
    locust(root.child(Part("v0")), pose)
    return root


def paint(img, root, seed=5):
    rng = np.random.default_rng(seed)
    for part, b in gm.boxes_of(root):
        style = b["style"]
        base = np.array(PAL.get(style, PAL["body"]), float)
        for fname, (u, v, fw, fh) in gm.face_rects(b).items():
            if fw <= 0 or fh <= 0: continue
            px = base + rng.normal(0, 4.0, (fh, fw, 1)) + rng.normal(0, 2.0, (fh, fw, 3))
            yy, xx = np.mgrid[0:fh, 0:fw]
            if fname == "top": px += 10
            if fname == "bottom": px -= 18
            if style == "wing":                                      # dunkle Flecken auf den Deckfluegeln
                spots = rng.random((fh, fw)) < 0.16
                px[spots] -= 46
                if fname in ("top", "bottom"): px[:, :1] += 18      # helle Vorderkante
            if style == "hindwing":
                px[(xx % 2 == 0)] -= 10                              # Adern
                px[yy >= fh - 2] -= 30                               # dunkler Saum
            if style == "femur" and fname in ("east", "west", "top"):
                px[((xx + yy) % 3 == 0)] -= 28                       # Fischgraetmuster der Sprungschenkel
            if style == "tibia":
                px[(yy % 2 == 0)] += 14                              # Dornen
            if style == "abdomen" and fname in ("east", "west", "top", "bottom"):
                px[(yy % 3 == 0)] -= 20                              # Ringe
            if style == "pronotum" and fname == "top":
                px[:, fw // 2] += 22                                 # Mittelkiel
                px[:, :1] -= 20
                px[:, -1:] -= 20
            if style == "eye":
                px[(xx + yy) % 2 == 0] -= 18                         # Facetten
            x0, y0 = int(round(u)), int(round(v))
            img[y0:y0 + fh, x0:x0 + fw, :3] = np.clip(px, 0, 255).astype(np.uint8)
            img[y0:y0 + fh, x0:x0 + fw, 3] = 255


def models():
    """Je Haltung ein gebackenes Modell (dict mid -> model) und die Textur."""
    import gen_pack as gp
    import gen_crowd as gc
    out = {}
    tex = f"{gp.NS}:block/statue/heuschrecke"
    img = None
    for pi, name in enumerate(POSES):
        root = build(pi)
        gm.pack(root)
        if img is None:                                              # gleiche Boxen je Haltung -> gleiche Textur
            img = np.zeros((root.tex, root.tex, 4), np.uint8)
            paint(img, root)
        var = root.children[0]
        entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
        parts = []
        for e in entries:
            if not e["part"].boxes: continue
            model, off = gp.part_model(e["part"], tex, root.tex)
            parts.append((model, gp.model_to_world(e["m"], off)))
        k0, c0 = gc.K, gc.C
        gc.K, gc.C = K, C
        try:
            model, err = gc.bake(parts, tex)
        finally:
            gc.K, gc.C = k0, c0
        out[f"heuschrecke/{name}"] = (model, err, parts)
    return out, img


def main(preview=False):
    import gen_pack as gp
    import gen_crowd as gc
    out, img = models()
    tex_dir = os.path.join(gp.ASSETS, "textures", "block", "statue")
    os.makedirs(tex_dir, exist_ok=True)
    Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, "heuschrecke.png"))
    for mid, (model, err, _) in out.items():
        gc.write(mid, model)
    print("Heuschrecke:", ", ".join(f"{m} {len(v[0]['elements'])} Elemente" for m, v in out.items()),
          "| groesste Abweichung %.4f Pixel" % max(v[1] for v in out.values()))
    if preview:
        print(render(out, img))


def render(out, img, path=None):
    """Vorschau: jede Haltung aus drei Blickwinkeln (Seite, schraeg vorn, schraeg oben)."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    import gen_pack as gp
    tex = img.astype(float) / 255
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    views = [(0, 6, "Seite"), (-50, 24, "schräg vorn"), (140, 55, "von hinten oben")]
    fig = plt.figure(figsize=(3.4 * len(views), 3.0 * len(out)), facecolor="#c9c2b2")
    for row, (mid, (model, err, parts)) in enumerate(out.items()):
        polys, cols = [], []
        for pm, M in parts:
            for el in pm["elements"]:
                f, t = el["from"], el["to"]
                for face, spec in el["faces"].items():
                    u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                    cs = np.array(corners[face](f, t), float)
                    nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                    for j in range(nv):
                        for i in range(nu):
                            a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                            P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                            q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                            w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3] * (0.5 / 1.25)
                            tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                            tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                            nn = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(nn)
                            sh = 0.5 + 0.5 * max(0, np.dot(nn / nl, light)) if nl > 0 else 0.7
                            polys.append(np.stack([-w[:, 0], w[:, 2], w[:, 1]], axis=1))
                            cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
        for ci, (azim, elev, label) in enumerate(views):
            ax = fig.add_subplot(len(out), len(views), row * len(views) + ci + 1, projection="3d")
            ax.set_facecolor("#c9c2b2")
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            lim = 0.34
            ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_zlim(0, 2 * lim)
            ax.set_box_aspect((1, 1, 1)); ax.view_init(elev, azim); ax.axis("off")
            ax.set_title(f"{mid.split('/')[1]} – {label}", fontsize=10)
    plt.tight_layout()
    path = path or os.path.join(ROOT, "docs", "heuschrecke_vorschau.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    plt.savefig(path, dpi=90, facecolor="#c9c2b2")
    plt.close(fig)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        out, img = models()
        print(render(out, img))
    else:
        main()
