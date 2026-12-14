"""TP1 (0.76): Modelle der Anhaenger und ihrer Buchstaende fuer das Ressourcenpaket.

Jede Figur ist EIN Item-Display (wie die Zuschauer, gen_crowd.py): alle Teile einer Haltung werden zu einem Modell
gebacken. Raum der Modelle wie bei den Zuschauern: Weltmitte C = (0, 1.25, 0) ueber den Fuessen, verkleinert um K = 0.5,
das Plugin zeigt sie mit translate(C) * scale(1 / K) (Followers.MODEL_CENTER_Y / MODEL_SCALE).

Ergebnis (im Ressourcenpaket):
  textures/block/anhaenger/anhaenger.png, buchstand.png
  models|items/anhaenger/kreuzritter_{0,1,2}      bereit, Schritt A, Schritt B
  models|items/anhaenger/satanist_{0,1,2}
  models|items/anhaenger/buchstand_{engel,teufel} der Block in der Welt (Barriere + Display)
  models|items/anhaenger/buchstand_{engel,teufel}_item  dasselbe als Gegenstand (Massstab 1, Anzeige wie ein Block)

Aufruf:  python tools/gen_anhaenger_pack.py [--preview <ordner>]
"""
import os, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
import gen_pack as gp
import gen_crowd as gc
import gen_anhaenger as ga
import gen_buchstand as gb

NS = gp.NS


def _bake_var(var, tex, size):
    entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
    parts = []
    for e in entries:
        if not e["part"].boxes: continue
        model, off = gp.part_model(e["part"], tex, size)
        parts.append((model, gp.model_to_world(e["m"], off)))
    return gc.bake(parts, tex)


def main(preview=None):
    tex_dir = os.path.join(gp.ASSETS, "textures", "block", "anhaenger")
    os.makedirs(tex_dir, exist_ok=True)
    out, worst = {}, 0.0

    # --- Figuren: je Figur drei Haltungen, eine gemeinsame Textur (wie in gen_anhaenger gemalt)
    root = gm.Part("root"); root.tex = 256
    for fn in ga.FIGURES:
        for p in range(len(ga.POSES)):
            fn(root.child(gm.Part(f"{fn.__name__}_{p}")), p)
    gm.pack(root)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    # gen_anhaenger.paint malt je Kind mit PAL[index]: Kinder sind hier Figur*3 + Haltung
    saved = ga.PAL
    ga.PAL = [saved[i // len(ga.POSES)] for i in range(len(root.children))]
    ga.paint(img, root)
    ga.PAL = saved
    Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, "anhaenger.png"))
    tex = f"{NS}:block/anhaenger/anhaenger"
    for var in root.children:
        model, err = _bake_var(var, tex, root.tex)
        worst = max(worst, err)
        mid = "anhaenger/" + var.name
        gc.write(mid, model)
        out[mid] = len(model["elements"])

    # --- Buchstaende
    sroot = gb.build()
    gm.pack(sroot)
    simg = np.zeros((sroot.tex, sroot.tex, 4), np.uint8)
    gb.paint(simg, sroot)
    Image.fromarray(simg, "RGBA").save(os.path.join(tex_dir, "buchstand.png"))
    stex = f"{NS}:block/anhaenger/buchstand"
    for name, var in zip(("engel", "teufel"), sroot.children):
        model, err = _bake_var(var, stex, sroot.tex)
        worst = max(worst, err)
        gc.write(f"anhaenger/buchstand_{name}", model)
        out[f"anhaenger/buchstand_{name}"] = len(model["elements"])
        # Gegenstand: Massstab 1 (K = 1), Block-Raum 0..16 wie ein normaler Block, Anzeige von minecraft:block/block
        k0, c0 = gc.K, gc.C
        gc.K, gc.C = 1.0, np.array([0.0, 0.5, 0.0])
        try:
            imodel, err = _bake_var(var, stex, sroot.tex)
        finally:
            gc.K, gc.C = k0, c0
        imodel = {"parent": "minecraft:block/block", **imodel}
        gc.write(f"anhaenger/buchstand_{name}_item", imodel)
        out[f"anhaenger/buchstand_{name}_item"] = len(imodel["elements"])
        # 0.95: dasselbe Pult ohne aufgeschlagenes Buch (Stand ohne abgelegten Codex)
        desk = next(c for c in var.children if c.name == "desk")
        book = next(c for c in desk.children if c.name == "codex")
        desk.children.remove(book)
        try:
            lmodel, err = _bake_var(var, stex, sroot.tex)
        finally:
            desk.children.append(book)
        worst = max(worst, err)
        gc.write(f"anhaenger/buchstand_{name}_leer", lmodel)
        out[f"anhaenger/buchstand_{name}_leer"] = len(lmodel["elements"])
    print("Anhaenger-Modelle:", len(out), {k: v for k, v in out.items()}, "| groesste Abweichung %.4f Pixel" % worst)
    if preview:
        render(preview)


def render(folder):
    """Vorschau der gebackenen Modelle (Drehregel X, dann Y, dann Z) zur Kontrolle."""
    import json
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    face_idx = {"north": [(1, 0, 0), (0, 0, 0), (0, 1, 0), (1, 1, 0)], "south": [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)],
                "west": [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)], "east": [(1, 0, 1), (1, 0, 0), (1, 1, 0), (1, 1, 1)],
                "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]}
    mids = [f"anhaenger/{f}_{p}" for f in ("kreuzritter", "satanist") for p in range(3)] + \
           ["anhaenger/buchstand_engel", "anhaenger/buchstand_teufel", "anhaenger/buchstand_engel_item", "anhaenger/buchstand_teufel_item"]
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    fig = plt.figure(figsize=(16, 9), facecolor="#2b2a30")
    texs = {}
    for i, mid in enumerate(mids):
        model = json.load(open(os.path.join(gp.ASSETS, "models", mid + ".json")))
        item = mid.endswith("_item")
        K, C = (1.0, np.array([0, 0.5, 0])) if item else (gc.K, gc.C)
        tname = model["textures"]["0"].split(":")[1]
        if tname not in texs:
            texs[tname] = np.asarray(Image.open(os.path.join(gp.ASSETS, "textures", tname + ".png")).convert("RGBA")).astype(float) / 255
        tx = texs[tname]
        ax = fig.add_subplot(2, 5, i + 1, projection="3d"); ax.set_facecolor("#8e8a92")
        polys, cols = [], []
        for el in model["elements"]:
            f, t = np.array(el["from"]), np.array(el["to"])
            rr = el.get("rotation")
            Rm = gc.rot_xyz(rr["x"], rr["y"], rr["z"]) if rr else np.eye(3)
            o = np.array(rr["origin"]) if rr else np.zeros(3)
            for face, spec in el["faces"].items():
                q = np.array([[(f, t)[a][0], (f, t)[b][1], (f, t)[c][2]] for a, b, c in face_idx[face]], float)
                w = np.array([C + (o + Rm @ (p - o) - 8) / (16 * K) for p in q])
                u1, v1, u2, v2 = [x * tx.shape[0] / 16 for x in spec["uv"]]
                tu = int(min(tx.shape[1] - 1, (u1 + u2) / 2)); tv = int(min(tx.shape[0] - 1, (v1 + v2) / 2))
                n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tx[tv, tu, :3] * sh, 0, 1))
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
        if "buchstand" in mid:
            ax.set_xlim(-0.8, 0.8); ax.set_ylim(-0.8, 0.8); ax.set_zlim(0, 1.6)
        else:
            ax.set_xlim(-1.1, 1.1); ax.set_ylim(-1.1, 1.1); ax.set_zlim(0, 2.2)
        ax.set_box_aspect((1, 1, 1)); ax.view_init(12, -70); ax.axis("off")
        ax.set_title(mid.split("/")[1], fontsize=11, color="white")
    plt.tight_layout(); plt.savefig(os.path.join(folder, "anhaenger_modelle.png"), dpi=70, facecolor="#2b2a30")
    plt.close(fig)


if __name__ == "__main__":
    main(sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None)
