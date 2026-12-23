"""Begehbarkeit prüfen: Weg vom Tor in den Hof, und dass es keine Abkürzung gibt."""
import json, numpy as np
from collections import deque
G = np.load("grid.npy"); M = json.load(open("meta.json")); PAL = M["pal"]; Y0 = M["y0"]
NX, NY, NZ = G.shape
PASS = {"air", "cobweb", "iron_chain", "soul_lantern", "wither_skeleton_skull", "skeleton_skull", "lava", "weeping_vines",
        "weeping_vines_plant", "red_wall_banner", "fire", "soul_fire", "candle"}
pas = np.isin(G, [i for i, n in enumerate(PAL) if n.split("@")[0] in PASS])
lava = G == PAL.index("lava")
solid = ~pas

def stand(x, y, z):   # y = Index
    return 1 <= y < NY - 2 and solid[x, y - 1, z] and not lava[x, y - 1, z] and pas[x, y, z] and pas[x, y + 1, z] \
        and not lava[x, y, z]

def bfs(start, block=None):
    sx, sy, sz = start; sy += Y0
    prev = {(sx, sy, sz): None}; q = deque([(sx, sy, sz)])
    while q:
        x, y, z = q.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = x + dx, z + dz
            if not (0 <= a < NX and 0 <= b < NZ): continue
            for dy in (1, 0, -1, -2, -3):
                c = y + dy
                if not stand(a, c, b): continue
                if dy == 1 and not pas[x, y + 2, z]: continue          # Kopffreiheit beim Hochsteigen
                if dy < 0 and not all(pas[a, c + k, b] for k in range(0, -dy + 2)): continue
                if block and block(a, c - Y0, b): break
                if (a, c, b) not in prev:
                    prev[(a, c, b)] = (x, y, z); q.append((a, c, b))
                break
    return prev

if __name__ == "__main__":
    st = tuple(M["start"]); hx, hz = M["hof"]
    prev = bfs(st)
    goal = None
    for (x, y, z) in prev:
        if abs(x - hx) < 3 and abs(z - hz - 6) < 2 and y - Y0 <= 2: goal = (x, y, z); break
    print("erreichbare Stehplätze:", len(prev), "Hof erreicht:", goal is not None)
    path = []
    n = goal
    while n: path.append((n[0], n[1] - Y0, n[2])); n = prev[n]
    path.reverse()
    json.dump(path, open("weg.json", "w"))
    print("Weglänge:", len(path))
    # Höhenprofil des Wegs
    ys = [p[1] for p in path]
    print("max y:", max(ys) if ys else None)
    seq = []
    for y in ys:
        if not seq or seq[-1] != y: seq.append(y)
    print("Höhenfolge (gekürzt):", seq[::max(1, len(seq) // 60)])
