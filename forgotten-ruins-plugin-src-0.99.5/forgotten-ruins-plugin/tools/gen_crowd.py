"""Paket 1C (SH9): Zuschauer-Modelle fuer die Raenge des Kolosseums.

Jeder Zuschauer ist EIN Item-Display. Dafuer werden alle Koerperteile einer Figur in einer Haltung zu einem einzigen
Item-Modell zusammengefuehrt ("gebacken"). Gedrehte Teile nutzen die freie Drehung der Elemente um x, y und z
(seit 1.21.11: erst um X, dann Y, dann Z, Winkel in Grad).

Ergebnis (im Ressourcenpaket):
  textures/block/statue/zuschauer.png               Textur der neuen kleinen Teufel und Kobolde
  models|items/crowd/klein_v{0..2}_{0..2}           Wicht, Langhorn, Wanst je steht / jubelt / buht
  models|items/crowd/kobold_v{0,1}                  die beiden Kobolde (hocken bzw. Dreizack), nur eine Haltung
  models|items/crowd/gross_v{0..5}_{0..2}           die sechs Diener-Teufel je steht / jubelt / buht

Raum der Modelle: Weltmitte C = (0, 1.25, 0) ueber den Fuessen, verkleinert um K = 0.5. Das Plugin zeigt sie mit
translate(C) * scale(1 / K) (siehe SpectatorManager.MODEL_CENTER / MODEL_SCALE).

Aufruf (nach gen_pack.py, braucht statues.json und die Teil-Modelle der Diener):
    python tools/gen_crowd.py [--preview <ordner>]
"""
import json, os, sys
import numpy as np
from PIL import Image
from scipy.spatial.transform import Rotation

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
import gen_servants as gs
import gen_pack as gp
import gen_spectators as sp

K = 0.5
C = np.array([0.0, 1.25, 0.0])
NS = gp.NS
# Haltungen der grossen Teufel (Index in den lebendigen Haltungen): steht, jubelt, buht
GROSS_POSES = {0: (0, 6, 4), 1: (0, 5, 4), 2: (0, 6, 4), 3: (0, 3, 4), 4: (0, 3, 4), 5: (0, 5, 4)}
KOBOLD_PAL = [
    {"skin": (196, 92, 40), "stone": (196, 92, 40), "gface": (204, 100, 46), "rib": (226, 150, 96), "snout": (60, 20, 14),
     "horn": (240, 226, 190), "hoof": (40, 24, 20), "claw": (240, 226, 190), "membrane": (130, 40, 30), "trident": (90, 80, 76),
     "cloth": (60, 30, 26), "dark": (40, 12, 8), "eye": (255, 240, 120)},
    {"skin": (92, 56, 104), "stone": (92, 56, 104), "gface": (100, 62, 112), "rib": (130, 92, 140), "snout": (40, 20, 50),
     "horn": (226, 212, 176), "hoof": (30, 22, 34), "claw": (226, 212, 176), "membrane": (60, 30, 70), "trident": (170, 130, 60),
     "cloth": (50, 30, 40), "dark": (24, 10, 30), "eye": (255, 120, 220)},
]


def euler(R):
    """Winkel (Grad) mit R = Rz(z) * Ry(y) * Rx(x): erst um X, dann Y, dann Z gedreht."""
    a, b, c = Rotation.from_matrix(R).as_euler("xyz", degrees=True)
    return float(a), float(b), float(c)


def rot_xyz(a, b, c):
    return Rotation.from_euler("xyz", [a, b, c], degrees=True).as_matrix()


def corners(f, t):
    return np.array([[x, y, z] for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])], float)


def bake(parts, texture):
    """parts: Liste (Teil-Modell, Matrix Item-Raum -> Welt). Ergibt ein Modell und den groessten Fehler (Pixel)."""
    els, err = [], 0.0
    for model, M in parts:
        L = M[:3, :3]
        s = np.cbrt(np.linalg.det(L))
        R = L / s
        assert np.allclose(R @ R.T, np.eye(3), atol=1e-4), "Matrix ist keine Drehung"
        for el in model["elements"]:
            f, t = np.array(el["from"], float), np.array(el["to"], float)
            c, h = (f + t) / 2, (t - f) / 2
            w = M @ np.r_[c / 16 - 0.5, 1.0]
            cm = 8 + 16 * K * (w[:3] - C)
            hm = K * s * h
            a, b, g = euler(R)
            nf, nt = cm - hm, cm + hm
            assert nf.min() >= -16 - 1e-6 and nt.max() <= 32 + 1e-6, ("ausserhalb des Modellraums", nf, nt)
            e = {"from": [round(float(x), 4) for x in nf], "to": [round(float(x), 4) for x in nt], "faces": el["faces"]}
            if max(abs(a), abs(b), abs(g)) > 1e-3:
                e["rotation"] = {"x": round(a, 4), "y": round(b, 4), "z": round(g, 4),
                                 "origin": [round(float(x), 4) for x in cm]}
            els.append(e)
            # Gegenprobe: Ecken ueber das gebackene Element (gerundet) = Ecken ueber Teil-Modell und Matrix
            ref = np.array([(M @ np.r_[q / 16 - 0.5, 1.0])[:3] for q in corners(f, t)])
            Rr = rot_xyz(e["rotation"]["x"], e["rotation"]["y"], e["rotation"]["z"]) if "rotation" in e else np.eye(3)
            o = np.array(e["rotation"]["origin"]) if "rotation" in e else np.zeros(3)
            got = np.array([C + (o + Rr @ (q - o) - 8) / (16 * K) for q in corners(e["from"], e["to"])])
            err = max(err, float(np.abs(got - ref).max()) * 16)
    return {"textures": {"0": texture, "particle": texture}, "elements": els}, err


def write(mid, model):
    gp.write_json(os.path.join(gp.ASSETS, "models", mid + ".json"), model)
    gp.write_json(os.path.join(gp.ASSETS, "items", mid + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})


def small_root():
    root = gm.Part("root")
    root.tex = 256
    for i, fn in enumerate(sp.FIGURES):
        for p in range(3):
            fn(root.child(gm.Part(f"v{i}_{p}")), p)
    for fn in (gm.kobold_hockend, gm.kobold_dreizack):
        fn(root.child(gm.Part(f"kobold_{fn.__name__}")))
    return root


def main(preview=None):
    out = {}
    # --- neue kleine Teufel und Kobolde: eigene Textur
    root = small_root()
    gm.pack(root)
    gs.PAL["zuschauer"] = [sp.PAL[i // 3] for i in range(9)] + KOBOLD_PAL
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    gs.paint(img, "zuschauer", root, seed=31)
    tex_dir = os.path.join(gp.ASSETS, "textures", "block", "statue")
    os.makedirs(tex_dir, exist_ok=True)
    Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, "zuschauer.png"))
    tex = f"{NS}:block/statue/zuschauer"
    worst = 0.0
    for vi, var in enumerate(root.children):
        entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
        parts = []
        for e in entries:
            if not e["part"].boxes: continue
            model, off = gp.part_model(e["part"], tex, root.tex)
            parts.append((model, gp.model_to_world(e["m"], off)))
        model, err = bake(parts, tex)
        worst = max(worst, err)
        mid = f"crowd/klein_v{vi // 3}_{vi % 3}" if vi < 9 else f"crowd/kobold_v{vi - 9}"
        write(mid, model)
        out[mid] = len(model["elements"])
    # --- die sechs grossen Diener-Teufel aus statues.json und ihren Teil-Modellen
    data = json.load(open(os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")))
    for vi, var in enumerate(data["diener_teufel"]):
        for p, pose in enumerate(GROSS_POSES[vi]):
            parts = []
            for pp, mflat in zip(var["parts"], var["living_poses"][pose]):
                M = np.array(mflat).reshape(4, 4).T
                model = json.load(open(os.path.join(gp.ASSETS, "models", pp["model"].split(":")[1] + ".json")))
                parts.append((model, M))
            model, err = bake(parts, parts[0][0]["textures"]["0"])
            worst = max(worst, err)
            mid = f"crowd/gross_v{vi}_{p}"
            write(mid, model)
            out[mid] = len(model["elements"])
    print("Zuschauer-Modelle:", len(out), "Elemente je Modell:", min(out.values()), "bis", max(out.values()),
          "| groesste Abweichung %.4f Pixel" % worst)
    if preview:
        render(preview)


def render(folder):
    """Vorschau der gebackenen Modelle (mit der Drehregel X, dann Y, dann Z) zur Kontrolle."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    face_idx = {"north": [(1, 0, 0), (0, 0, 0), (0, 1, 0), (1, 1, 0)], "south": [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)],
                "west": [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)], "east": [(1, 0, 1), (1, 0, 0), (1, 1, 0), (1, 1, 1)],
                "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]}
    rows = [[f"crowd/gross_v{v}_{p}" for p in range(3)] for v in range(6)] + \
           [[f"crowd/klein_v{v}_{p}" for p in range(3)] for v in range(3)] + [["crowd/kobold_v0", "crowd/kobold_v1"]]
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    texs = {}
    fig = plt.figure(figsize=(9, 3.2 * len(rows)), facecolor="#3a2622")
    for r, row in enumerate(rows):
        for c, mid in enumerate(row):
            model = json.load(open(os.path.join(gp.ASSETS, "models", mid + ".json")))
            tname = model["textures"]["0"].split(":")[1]
            if tname not in texs:
                texs[tname] = np.asarray(Image.open(os.path.join(gp.ASSETS, "textures", tname + ".png")).convert("RGBA")).astype(float) / 255
            tx = texs[tname]
            ax = fig.add_subplot(len(rows), 3, r * 3 + c + 1, projection="3d")
            ax.set_facecolor("#cfc4bb")
            polys, cols = [], []
            for el in model["elements"]:
                f, t = np.array(el["from"]), np.array(el["to"])
                rr = el.get("rotation")
                Rm = rot_xyz(rr["x"], rr["y"], rr["z"]) if rr else np.eye(3)
                o = np.array(rr["origin"]) if rr else np.zeros(3)
                for face, spec in el["faces"].items():
                    q = np.array([[(f, t)[i][0], (f, t)[j][1], (f, t)[k][2]] for i, j, k in face_idx[face]], float)
                    w = np.array([C + (o + Rm @ (p - o) - 8) / (16 * K) for p in q])
                    u1, v1, u2, v2 = [x * tx.shape[0] / 16 for x in spec["uv"]]
                    tu = int(min(tx.shape[1] - 1, (u1 + u2) / 2)); tv = int(min(tx.shape[0] - 1, (v1 + v2) / 2))
                    n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                    sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                    polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tx[tv, tu, :3] * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(-1.3, 1.3); ax.set_ylim(-1.3, 1.3); ax.set_zlim(0, 2.6)
            ax.set_box_aspect((1, 1, 1)); ax.view_init(10, -70); ax.axis("off")
            ax.set_title(mid.split("/")[1], fontsize=9, color="white")
    plt.tight_layout(); plt.savefig(os.path.join(folder, "zuschauer_modelle.png"), dpi=60, facecolor="#3a2622")
    plt.close(fig)


if __name__ == "__main__":
    main(sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None)
