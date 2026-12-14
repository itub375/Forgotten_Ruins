"""Forgotten Ruins 0.55 (Paket 1H, SH21–SH24): Nether-Festung als Vorlage fuer das Plugin.

Aufruf (aus dem Projektordner):   python tools/festung/build_fortress.py
Braucht nbtlib. Der Bauplan selbst steht in festung.py (gleicher Ordner); hier kommen Blockzustaende, Herz, Sockel,
Kerzen, Truhen, Pulte, Behemoth, Tor zum Hof, Bereiche und Ebenen dazu, dann wird gespeichert:
  src/main/resources/datapack/data/forgotten_ruins/structure/forgotten_fortress.nbt
  src/main/resources/layouts/fortress.json
"""
import json, math, os, random, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import festung as F
from festung import put, get, V, S, T, SMIN, INSIDE, IW, NE, L, card

rnd = random.Random(11)
NS = "forgotten_ruins"
YSH = F.Y0                                    # Vorlage beginnt bei y = -6 -> 0
FLOOR_FEET = 1 + YSH                          # Fuesse auf dem Boden (Bauplan-y)

def at_wing(wi, t, s):
    ax, az = V[wi]; bx, bz = V[(wi + 1) % NE]
    dx, dz = (bx - ax) / L[wi], (bz - az) / L[wi]; nx, nz = -dz, dx
    return int(ax + dx * t + nx * s), int(az + dz * t + nz * s)

def wing_dir(wi, sign=1):
    ax, az = V[wi]; bx, bz = V[(wi + 1) % NE]
    return card((bx - ax) * sign, (bz - az) * sign)

def inward(wi):
    ax, az = V[wi]; bx, bz = V[(wi + 1) % NE]
    return card(-(bz - az), bx - ax)

def free_near(x, y, z, r=3):
    """Freie Stelle (Luft, Boden darunter fest) nahe x/z auf Hoehe y."""
    best = None
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            a, b = x + dx, z + dz
            if get(a, y, b) == "air" and get(a, y + 1, b) == "air" and F.solid(get(a, y - 1, b)) and "stairs" not in get(a, y - 1, b):
                d = dx * dx + dz * dz
                if best is None or d < best[0]: best = (d, a, b)
    return (best[1], best[2]) if best else (x, z)

# ---------------------------------------------------------------- Herz (unter der Wachstube, im Fundament)
hx_, hz_ = F.wpos(4, 20, 5)
put(hx_, -1, hz_, "reinforced_deepslate")
HEART = (hx_, -1, hz_)

# ---------------------------------------------------------------- Countdown-Kerzen auf dem Tisch der Wachstube
CANDLES = []
for x in range(F.NX):
    for z in range(F.NZ):
        if get(x, 1, z) == "polished_blackstone_slab" and INSIDE[x, z] and F.SEG[x, z] == 4 and S[4, x, z] < F.CORR:
            put(x, 1, z, "polished_blackstone")
            put(x, 2, z, "candle"); CANDLES.append((x, 2, z))
for x in range(F.NX):
    for z in range(F.NZ):
        if get(x, 1, z) == "barrel" and INSIDE[x, z] and F.SEG[x, z] == 4 and 12 <= T[4, x, z] < 24 and get(x, 2, z) == "air":
            put(x, 2, z, "candle"); CANDLES.append((x, 2, z))

# ---------------------------------------------------------------- Truhen
CHESTS = []      # (x, y, z, loot, facing)
def on_stairs(x, y, z):
    """0.99.2: Truhe steht auf oder neben einer Stufe der Wendeltreppe (blockiert die Treppe)."""
    return any(F.TAG.get((x + dx, y + dy, z + dz)) == "treppe" for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (-1, 0, 1))
removed_stair_chests = 0
for (x, y, z), tg in list(F.TAG.items()):
    if tg == "truhe" and get(x, y, z) == "chest" and on_stairs(x, y, z):
        put(x, y, z, "air"); F.TAG.pop((x, y, z), None); removed_stair_chests += 1
for (x, y, z), tg in list(F.TAG.items()):
    if tg == "truhe" and get(x, y, z) == "chest":
        CHESTS.append((x, y, z, "forgotten_monastery", F.FACE.get((x, y, z), "north")))
# einzelne Zellen (wenig Beute, wie Sackgassen im Labyrinth): hinten in der Zelle
cell_spots = [(4, 37, 1), (4, 0, 1), (3, 18, 1), (3, 23, 1), (2, 6, 1), (2, 31, 9), (1, 18, 9), (1, 28, 1), (0, 22, 1),
              (0, 57, 9), (0, 52, 1), (3, 16, 9), (1, 23, 9), (0, 18, 9)]
for wi, t, k in cell_spots:
    base = 0 if k == 1 else 8
    t = math.floor(t / 5) * 5 + 3.5
    x, z = F.wpos(wi, t, 2.5)
    if get(x, base + 1, z) == "air" and F.solid(get(x, base, z)) and get(x, base + 2, z) == "air" \
            and F.chest_ok(x, base + 1, z, F.inward(wi)) and not on_stairs(x, base + 1, z):
        put(x, base + 1, z, "chest")
        CHESTS.append((x, base + 1, z, "forgotten_monastery_maze", F.inward(wi)))
print("0.99.2: Truhen an der Wendeltreppe entfernt:", removed_stair_chests)
# Schatztruhe hinter Behemoth
TX, TZ = F.HX + 6, F.HZ - 6
put(TX, 1, TZ, "chest"); CHESTS.append((TX, 1, TZ, "forgotten_monastery_treasure", "south"))

# ---------------------------------------------------------------- Pulte (Codex-Seiten)
LECTERNS = []
for (wi, t, s, base) in ((4, 30, 3.5, 8), (0, 47, 3.5, 8), (2, 23, 5, 8), (1, 30, 3.5, 0)):
    x, z = F.wpos(wi, t, s)
    x, z = free_near(x, base + 1, z, 3)
    put(x, base + 1, z, "lectern"); LECTERNS.append((x, base + 1, z, F.inward(wi)))
x, z = free_near(F.ACX - 5, F.ATOP + 1, F.ACZ - 2, 3)
put(x, F.ATOP + 1, z, "lectern"); LECTERNS.append((x, F.ATOP + 1, z, "south"))

# ---------------------------------------------------------------- Sockel
SOCKETS = sorted(F.SOCKETS, key=lambda s: s[2])                 # (Block, Blick, Ebene)
BOSS = None
for (x, y, z), tg in list(F.TAG.items()):
    if tg == "behemoth":
        BOSS = (x, y - 1, z)
        put(x, y, z, "air")
fx, fy, fz = SOCKETS[0][0]
put(fx, fy, fz, "chiseled_tuff_bricks")                            # Erkennungsmarke des Klosters

# ---------------------------------------------------------------- Tor zum Hof (Ausgang des Bergfried-Schachts)
GATE = list(F.GATE)                                               # Hofeingang gegenüber Behemoth

# ---------------------------------------------------------------- Bereiche
foot = F.FOOT
cols = [(x, z) for x in range(F.NX) for z in range(F.NZ) if foot[x, z]]
X0 = min(c[0] for c in cols); X1 = max(c[0] for c in cols)
Z0 = min(c[1] for c in cols); Z1 = max(c[1] for c in cols)
def tl(x, y, z): return [x - X0, y + YSH, z - Z0]

def spans(mask_fn):
    out = []
    for x in range(X0, X1 + 1):
        z = Z0
        while z <= Z1:
            if mask_fn(x, z):
                a = z
                while z + 1 <= Z1 and mask_fn(x, z + 1): z += 1
                out.append([x - X0, a - Z0, z - Z0])
            z += 1
    return out

HOF = lambda x, z: F.is_hof(x, z)
hof_cols = [(x, z) for x in range(X0, X1 + 1) for z in range(Z0, Z1 + 1) if HOF(x, z)]
HX0 = min(c[0] for c in hof_cols); HX1 = max(c[0] for c in hof_cols)
HZ0 = min(c[1] for c in hof_cols); HZ1 = max(c[1] for c in hof_cols)
AREA = lambda x, z: F.dist[x, z] <= 3 and not HOF(x, z)

# ---------------------------------------------------------------- Blockzustaende
CONNECT = {"iron_bars", "crimson_fence", "polished_blackstone_wall"}
NON = F.NONSOLID | {"chest", "lectern", "soul_campfire", "lava"}
def is_solid_name(n):
    b = n.split("@")[0]
    return b not in NON and not b.endswith("_slab") and "stairs" not in b and not b.endswith("_wall") and not b.endswith("_fence")
def props(x, y, z, n):
    p = {}
    if "@" in n:
        b, a = n.split("@", 1)
        if b.endswith("_slab"): return {"type": a, "waterlogged": "false"}
        if b in ("crimson_stem", "stripped_crimson_stem"): return {"axis": a}
        if b == "red_wall_banner": return {"facing": a}
        if b.endswith("_stairs"): return {"facing": a, "half": "bottom", "shape": "straight", "waterlogged": "false"}
        if b == "crimson_door": return {"half": a, "facing": "west", "hinge": "left", "open": "false", "powered": "false"}
    if n in CONNECT:
        for d, (dx, dz) in (("north", (0, -1)), ("south", (0, 1)), ("east", (1, 0)), ("west", (-1, 0))):
            m = get(x + dx, y, z + dz).split("@")[0]
            ok = m == n or m in CONNECT and n != "crimson_fence" or is_solid_name(m)
            if n == "polished_blackstone_wall": p[d] = "low" if ok else "none"
            else: p[d] = "true" if ok else "false"
        if n == "polished_blackstone_wall": p["up"] = "true"
        p["waterlogged"] = "false"
    elif "stairs" in n:
        p = {"facing": F.FACE.get((x, y, z), "north"), "half": "bottom", "shape": "straight", "waterlogged": "false"}
    elif n == "soul_lantern":
        p = {"hanging": "true" if is_solid_name(get(x, y + 1, z)) or get(x, y + 1, z) == "iron_chain" else "false", "waterlogged": "false"}
    elif n == "candle":
        p = {"candles": str(rnd.randint(1, 4)), "lit": "true", "waterlogged": "false"}
    elif n in ("chest", "barrel", "lectern", "anvil", "grindstone"):
        f = None
        for c in CHESTS:
            if (c[0], c[1], c[2]) == (x, y, z): f = c[4]
        for c in LECTERNS:
            if (c[0], c[1], c[2]) == (x, y, z): f = c[3]
        f = f or "north"
        if n == "chest": p = {"facing": f, "type": "single", "waterlogged": "false"}
        elif n == "barrel": p = {"facing": "up", "open": "false"}
        elif n == "lectern": p = {"facing": f, "has_book": "false", "powered": "false"}
        elif n == "grindstone": p = {"face": "floor", "facing": f}
        else: p = {"facing": f}
    elif n in ("crimson_stem", "stripped_crimson_stem"):
        p = {"axis": "y"}
    elif n == "blast_furnace":
        p = {"facing": "south", "lit": "false"}
    elif n == "crimson_trapdoor":
        p = {"facing": "north", "half": "top", "open": "false", "powered": "false", "waterlogged": "false"}
    elif n == "soul_campfire":
        p = {"lit": "true", "signal_fire": "false", "waterlogged": "false", "facing": "north"}
    elif n.endswith("_slab"):
        p = {"type": "bottom", "waterlogged": "false"}
    elif n in ("wither_skeleton_skull", "skeleton_skull"):
        p = {"rotation": str(rnd.randint(0, 15))}
    elif n == "iron_chain":
        p = {"axis": "y", "waterlogged": "false"}
    return p

def mc(n):
    if n == "STATUE" or n == "STATUE_BOSS": return "minecraft:air"
    return "minecraft:" + n.split("@")[0]

# ---------------------------------------------------------------- Speichern
def fix_stairs():
    """0.99.3: fehlende letzte bzw. erste Stufe gerader Treppenlaeufe ergaenzen (wie fix_shapes.fix_stairs bei Kirche und
    Kloster). Im Flügel W endete die Treppe Wachstube -> Waffenkammer eine Stufe unter dem oberen Boden (Sprung noetig)."""
    D = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
    air = lambda n: n.split("@")[0] in ("air",)
    top = bot = 0
    for _ in range(3):
        changed = 0
        idx = [i for i, n in enumerate(F.PAL) if "_stairs" in n]
        for (xi, yi, zi) in np.argwhere(np.isin(F.G, idx)):
            x, y, z = int(xi), int(yi) - F.Y0, int(zi)
            n = get(x, y, z)
            f = n.split("@", 1)[1] if "@" in n else F.FACE.get((x, y, z), "north")
            dx, dz = D[f]
            if not air(get(x, y + 1, z)) or not air(get(x, y + 2, z)): continue
            ahead = get(x + dx, y + 1, z + dz)
            if (is_solid_name(ahead) and air(get(x + dx, y + 2, z + dz)) and air(get(x + dx, y + 3, z + dz))
                    and (is_solid_name(get(x + 2 * dx, y + 1, z + 2 * dz)) or get(x + 2 * dx, y + 1, z + 2 * dz).split("@")[0].endswith("_slab"))
                    and air(get(x + 2 * dx, y + 2, z + 2 * dz))):
                put(x + dx, y + 1, z + dz, n); F.FACE[(x + dx, y + 1, z + dz)] = f; F.TAG[(x + dx, y + 1, z + dz)] = "treppe"
                top += 1; changed += 1
                continue
            if (air(get(x - dx, y, z - dz)) and air(get(x - dx, y - 1, z - dz)) and is_solid_name(get(x - dx, y - 2, z - dz))
                    and air(get(x - dx, y + 1, z - dz)) and is_solid_name(get(x, y - 1, z))):
                put(x - dx, y - 1, z - dz, n); F.FACE[(x - dx, y - 1, z - dz)] = f; F.TAG[(x - dx, y - 1, z - dz)] = "treppe"
                bot += 1; changed += 1
        if not changed: break
    print("0.99.3: Treppen: %d letzte, %d erste Stufen ergaenzt" % (top, bot))

def save(project):
    fix_stairs()
    import nbtlib
    from nbtlib import tag
    palette, pal_index, blocks = [], {}, []
    ny = F.NY
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if not foot[x, z]: continue
            for yi in range(ny):
                y = yi - F.Y0
                n = F.PAL[F.G[x, yi, z]]
                name = mc(n)
                p = props(x, y, z, n) if name != "minecraft:air" else {}
                key = (name, tuple(sorted(p.items())))
                if key not in pal_index:
                    pal_index[key] = len(palette)
                    e = {"Name": tag.String(name)}
                    if p: e["Properties"] = tag.Compound({a: tag.String(b) for a, b in p.items()})
                    palette.append(tag.Compound(e))
                blocks.append(tag.Compound({"pos": tag.List[tag.Int]([tag.Int(v) for v in tl(x, y, z)]),
                                            "state": tag.Int(pal_index[key])}))
    size = [X1 - X0 + 1, ny, Z1 - Z0 + 1]
    root = tag.Compound({"DataVersion": tag.Int(3465), "size": tag.List[tag.Int]([tag.Int(v) for v in size]),
                         "palette": tag.List[tag.Compound](palette), "blocks": tag.List[tag.Compound](blocks),
                         "entities": tag.List[tag.Compound]([])})
    res = os.path.join(project, "src", "main", "resources")
    out = os.path.join(res, "datapack", "data", NS, "structure", "forgotten_fortress.nbt")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    nbtlib.File(root).save(out, gzipped=True)
    fv = {"north": [0, -1], "south": [0, 1], "east": [1, 0], "west": [-1, 0]}
    Ftop = FLOOR_FEET
    layout = {
        "size": size,
        "heart": tl(*HEART),
        "sockets": [{"block": tl(*b), "facing": fv[f], "kind": "engel"} for (b, f, _) in SOCKETS],
        "candles": [tl(*c) for c in CANDLES],
        "smalls": [],
        "chests": [{"pos": tl(x, y, z), "loot": f"{NS}:chests/{lt}", "facing": fv[f]} for (x, y, z, lt, f) in CHESTS],
        "torches": [],
        "maze_area": {"x0": 0, "x1": X1 - X0, "z0": 0, "z1": Z1 - Z0, "y0": Ftop, "y1": ny - 1},
        "area_mask": spans(AREA),
        # Ebenen (Fuesse, Bauplan-y): Statuen jagen nur auf ihrer Ebene
        "levels": [[Ftop, Ftop + 7], [Ftop + 8, Ftop + 15], [Ftop + 16, Ftop + 23], [Ftop + 24, ny - 1]],
        "boss": {"block": tl(*BOSS), "facing": [0, 1]},
        "hall": {"x0": HX0 - X0, "x1": HX1 - X0, "z0": HZ0 - Z0, "z1": HZ1 - Z0, "y0": Ftop, "y1": Ftop + 30},
        "arena": {"x0": HX0 - X0, "x1": HX1 - X0, "z0": HZ0 - Z0, "z1": HZ1 - Z0, "y0": Ftop, "y1": Ftop + 30},
        "hall_mask": spans(HOF),
        "gate": [tl(*g) for g in GATE],
        "lecterns": [tl(x, y, z) for (x, y, z, _) in LECTERNS],
        "terrain": {"floor_y": Ftop, "clear": 30, "fill": 4},
        "courtyard": {"x0": HX0 - X0, "x1": HX1 - X0, "z0": HZ0 - Z0, "z1": HZ1 - Z0, "y0": Ftop, "y1": Ftop + 20},
    }
    with open(os.path.join(res, "layouts", "fortress.json"), "w", encoding="utf-8") as f:
        json.dump(layout, f, indent=1)
    print("Festung:", size, "Blöcke:", len(blocks), "Palette:", len(palette), "Sockel:", len(SOCKETS), "Truhen:", len(CHESTS),
          "Pulte:", len(LECTERNS), "Kerzen:", len(CANDLES))
    return layout

if __name__ == "__main__":
    proj = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    save(proj)
