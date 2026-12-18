"""Perspektivische Innenansicht per Strahlverfolgung durch das Blockgitter."""
import numpy as np
from PIL import Image, ImageDraw
from render import COL, font, base

SKIP = {'iron_chain', 'white_candle', 'lantern', 'white_carpet', 'yellow_carpet', 'end_rod'}
HALF_BOT = {'birch_stairs', 'quartz_stairs', 'smooth_quartz_stairs'}  # grob


def grid(rows, names, x0=-50, x1=50, y0=0, y1=66, z0=-86, z1=48):
    G = np.zeros((x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1, 3), dtype=np.uint8)
    O = np.zeros(G.shape[:3], dtype=bool)
    sel = (rows[:, 0] >= x0) & (rows[:, 0] <= x1) & (rows[:, 1] >= y0) & (rows[:, 1] <= y1) & (rows[:, 2] >= z0) & (rows[:, 2] <= z1)
    for x, y, z, b in rows[sel]:
        n = base(names[b])
        if n in SKIP:
            continue
        G[x - x0, y - y0, z - z0] = COL.get(n, (255, 0, 255))
        O[x - x0, y - y0, z - z0] = True
    return G, O, (x0, y0, z0)


def view(G, O, org, eye, yaw, pitch, fov=80, W=900, H=560, title=None, maxd=140, step=0.06):
    """yaw: 0 = Blick nach Sueden (+z), 180 = Norden; pitch > 0 nach oben."""
    x0, y0, z0 = org
    f = np.tan(np.radians(fov) / 2)
    u = (np.arange(W) - W / 2 + 0.5) / (W / 2) * f
    v = -(np.arange(H) - H / 2 + 0.5) / (W / 2) * f
    U, V = np.meshgrid(u, v)
    yr, pr = np.radians(yaw), np.radians(pitch)
    fwd = np.array([-np.sin(yr) * np.cos(pr), np.sin(pr), np.cos(yr) * np.cos(pr)])
    right = np.array([-np.cos(yr), 0, -np.sin(yr)])

    up = np.cross(right, fwd)
    up = -up if up[1] < 0 else up
    D = fwd[None, None, :] + U[..., None] * right[None, None, :] + V[..., None] * up[None, None, :]
    D /= np.linalg.norm(D, axis=2, keepdims=True)
    D = D.reshape(-1, 3)
    P = np.tile(np.array(eye, dtype=float), (D.shape[0], 1))
    col = np.zeros((D.shape[0], 3))
    hit = np.zeros(D.shape[0], dtype=bool)
    prev = np.floor(P).astype(int)
    t = 0.0
    sh = np.array(O.shape)
    while t < maxd:
        idx = np.where(~hit)[0]
        if len(idx) == 0:
            break
        t += step
        Q = P[idx] + D[idx] * t
        c = np.floor(Q).astype(int)
        gi = c - np.array([x0, y0, z0])
        ok = np.all((gi >= 0) & (gi < sh), axis=1)
        h = np.zeros(len(idx), dtype=bool)
        h[ok] = O[gi[ok, 0], gi[ok, 1], gi[ok, 2]]
        if h.any():
            ii = idx[h]
            g = gi[h]
            base_c = G[g[:, 0], g[:, 1], g[:, 2]].astype(float)
            d = c[h] - prev[ii]
            # Flaechennormale: Achse, die gewechselt hat (Vorzeichen: Strahl kommt von dort)
            shade = np.full(len(ii), 0.8)
            shade[d[:, 1] < 0] = 1.0      # Oberseite
            shade[d[:, 1] > 0] = 0.5      # Unterseite
            shade[(d[:, 1] == 0) & (d[:, 0] != 0)] = np.where(d[(d[:, 1] == 0) & (d[:, 0] != 0), 0] > 0, 0.72, 0.86)
            shade[(d[:, 1] == 0) & (d[:, 0] == 0)] = np.where(d[(d[:, 1] == 0) & (d[:, 0] == 0), 2] > 0, 0.64, 0.92)
            # Kanten der Bloecke abdunkeln
            fr = Q[h] - np.floor(Q[h])
            ax = np.where(d[:, 1] != 0, 1, np.where(d[:, 0] != 0, 0, 2))
            m = np.ones(len(ii))
            for a in range(3):
                e = np.minimum(fr[:, a], 1 - fr[:, a])
                m = np.where((ax != a) & (e < 0.045), 0.72, m)
            fog = np.clip(1.0 - t / maxd * 0.6, 0.35, 1)
            col[ii] = base_c * (shade * m * fog)[:, None]
            hit[ii] = True
        prev[idx] = c
    col[~hit] = (18, 22, 34)
    img = Image.fromarray(np.clip(col.reshape(H, W, 3), 0, 255).astype(np.uint8))
    if title:
        d = ImageDraw.Draw(img)
        d.rectangle([0, 0, W, 34], fill=(18, 22, 34))
        d.text((12, 7), title, fill=(235, 235, 245), font=font(18))
    return img
