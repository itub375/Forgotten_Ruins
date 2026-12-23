"""Vorschau TP13: Michael in Stufe 0-4 (vorn schraeg und hinten)."""
import os, sys, json
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from PIL import Image
import gen_pack as gp
import matplotlib; matplotlib.use("Agg")
import matplotlib.pyplot as plt
from mpl_toolkits.mplot3d.art3d import Poly3DCollection

data = json.load(open(os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")))
var = data["michael"][0]
corners = {
    "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
    "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
    "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
    "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
    "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
    "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
}
light = np.array([-0.3, 0.7, -0.6]); light /= np.linalg.norm(light)
stages = [0, 1, 2, 3, 4]
titles = ["volle HP", "Stufe 1 · 75 %", "Stufe 2 · 50 %\n(Flügel bricht ab)", "Stufe 3 · 25 %", "Stufe 4 · 10 %"]
views = (-110, 70)
pose = int(sys.argv[1]) if len(sys.argv) > 1 else 0
bg = "#5e6266"
fig = plt.figure(figsize=(3.4 * len(stages), 3.9 * len(views)), facecolor=bg)
for row, azim in enumerate(views):
    for col, st in enumerate(stages):
        tex = np.asarray(Image.open(os.path.join(gp.ASSETS, "textures", "block", "statue",
                         "michael.png" if st == 0 else f"michael_wunde{st}.png")).convert("RGBA")).astype(float) / 255
        ax = fig.add_subplot(len(views), len(stages), row * len(stages) + col + 1, projection="3d")
        ax.set_facecolor(bg)
        polys, cols = [], []
        for pp, mflat in zip(var["parts"], var["living_poses"][pose]):
            M = np.array(mflat).reshape(4, 4).T
            name = pp["model"].split(":")[1] + ("" if st == 0 else f"_wunde{st}")
            model = json.load(open(os.path.join(gp.ASSETS, "models", name + ".json")))
            for el in model["elements"]:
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
                            w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3]
                            tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                            tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                            c = tex[tv, tu, :3]
                            nn = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(nn)
                            sh = 0.45 + 0.55 * max(0, np.dot(nn / nl, light)) if nl > 0 else 0.7
                            if c.min() > 0.6 and c[0] > 0.95 and c[2] < 0.9: sh = 1.0   # Licht leuchtet (keine Schattierung)
                            polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(c * sh, 0, 1))
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
        lim, top = 1.75, 4.1
        ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_zlim(0, top)
        ax.set_box_aspect((1, 1, top / (2 * lim))); ax.view_init(8, azim); ax.axis("off")
        if row == 0: ax.set_title(titles[col], fontsize=12, color="white")
plt.tight_layout()
out = os.path.join(gp.ROOT, "docs", "michael_lichtrisse_vorschau.png")
os.makedirs(os.path.dirname(out), exist_ok=True)
plt.savefig(out, dpi=85, facecolor=bg); print(out)
