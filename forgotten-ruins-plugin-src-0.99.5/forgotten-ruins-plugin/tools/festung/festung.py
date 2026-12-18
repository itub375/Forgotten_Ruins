"""Forgotten Ruins – Nether-Festung (Paket 1H, 2. Fassung 0.55.1): Bauplan als Blockgitter.

Koordinaten: x Osten, z Süden, y oben. Fünfeck A(NW) B(NO) C(SO) D(S) E(SW); Flügel = Kanten:
0 N (A-B), 1 O (B-C), 2 SO (C-D), 3 SW (D-E), 4 W (E-A). Stockwerke: Boden y0, Decke y8, Dach y16 (Wehrgang, Stehhöhe 17).

Flügelquerschnitt (s = Abstand von der Außenkante): Außenmauer 0–2, Zellen 2–6, Gitterfront 6–7, Gang 7–11, Innenmauer 11–12.5.

Weg:
  Ebene 1  Tor (W) -> Torhalle, Wachstube, Zellen W -> Turm E (Statue) -> Zellen SW -> Turm D (Wendeltreppe hoch)
  Ebene 2  Turm D -> Folterkammer SO -> Turm C, Zellen O -> Turm B (Statue) -> Kerkersaal N (Statue);
           Treppe hinab ins Verlies (O/SO/N unten); Turm C Wendeltreppe aufs Dach
  Ebene 3  Turm C (Statue) -> Wehrgang O -> Turm B -> Wehrgang N (Statue) -> Bergfried A
  Ebene 4  Bergfried: außen hoch zur Plattform, im Schacht innen hinunter -> Innenhof (Behemoth)
"""
import math, random
# 0.99: keine Witherskelett-Schaedel mehr als Deko (die Vorlage von 0.55 hat noch welche; das Plugin setzt sie beim Bau
# als normale Skelettschaedel). Die Listen behalten ihre Laenge, damit der Zufall gleich bleibt.
import numpy as np
from collections import deque

SEED = 7
rnd = random.Random(SEED)

OFF = 28
NX = NZ = 156
Y0 = 6                         # Index-Verschiebung: y = -6 .. 41
NY = 48

PAL = ["air"]
IDX = {"air": 0}
def B(name):
    if name not in IDX:
        IDX[name] = len(PAL); PAL.append(name)
    return IDX[name]

G = np.zeros((NX, NY, NZ), dtype=np.int16)
TAG = {}                       # (x,y,z) -> Markierung
FACE = {}                      # (x,y,z) -> Blickrichtung
def card(dx, dz):
    return ("east" if dx > 0 else "west") if abs(dx) >= abs(dz) else ("south" if dz > 0 else "north")

def put(x, y, z, name):
    if 0 <= x < NX and 0 <= z < NZ and -Y0 <= y < NY - Y0:
        G[x, y + Y0, z] = B(name)
def get(x, y, z):
    if 0 <= x < NX and 0 <= z < NZ and -Y0 <= y < NY - Y0:
        return PAL[G[x, y + Y0, z]]
    return "air"
def base_name(n): return n.split("@")[0]

# ---------------------------------------------------------------- Grundriss
V = [(12, 12), (84, 12), (84, 58), (50, 86), (12, 68)]
V = [(x + OFF, z + OFF) for x, z in V]
NE = 5
xs = np.arange(NX) + 0.5
zs = np.arange(NZ) + 0.5
PX, PZ = np.meshgrid(xs, zs, indexing="ij")
S = np.zeros((NE, NX, NZ)); T = np.zeros((NE, NX, NZ)); L = []; DIAG = []
DIRS = []; NORMS = []
for i in range(NE):
    (ax, az), (bx, bz) = V[i], V[(i + 1) % NE]
    dx, dz = bx - ax, bz - az; ln = math.hypot(dx, dz); L.append(ln)
    dx, dz = dx / ln, dz / ln
    nx, nz = -dz, dx
    DIRS.append((dx, dz)); NORMS.append((nx, nz))
    DIAG.append(abs(dx) > 0.01 and abs(dz) > 0.01)
    S[i] = (PX - ax) * nx + (PZ - az) * nz
    T[i] = (PX - ax) * dx + (PZ - az) * dz
SMIN = S.min(axis=0)
SEG = S.argmin(axis=0)
INSIDE = SMIN >= 0

OWE, CELL, FRONT, CORR, IW = 2.0, 6.0, 7.0, 11.0, 12.5

def wpos(wi, t, s):
    (ax, az) = V[wi]; dx, dz = DIRS[wi]; nx, nz = NORMS[wi]
    return int(math.floor(ax + dx * t + nx * s)), int(math.floor(az + dz * t + nz * s))
def inward(wi): return card(*NORMS[wi])
def outward(wi): return card(-NORMS[wi][0], -NORMS[wi][1])
def along(wi, sign=1): return card(DIRS[wi][0] * sign, DIRS[wi][1] * sign)

# ---------------------------------------------------------------- Material
def h3(x, y, z, k=0):
    x, y, z, k = int(x), int(y), int(z), int(k)
    v = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (k * 2654435761)
    return ((v * 2654435761) & 0xFFFFFFFF) / 0xFFFFFFFF
def wall(x, y, z):
    if y in (8, 16): return "deepslate_tiles"
    if y <= 2: return rnd.choice(["deepslate_bricks"] * 5 + ["cracked_deepslate_bricks"] * 2 + ["deepslate_tiles"])
    p = h3(x // 3, y // 3, z // 3, 1)                      # Flecken anderer Steine (Ausbesserungen)
    if p < 0.07: return rnd.choice(["deepslate_tiles", "deepslate_bricks"])
    if p < 0.12: return rnd.choice(["nether_bricks", "cracked_nether_bricks"])
    if p < 0.15: return "blackstone"
    if y in (5, 13) and h3(x, y, z, 2) < 0.5: return "polished_blackstone"
    return rnd.choice(["polished_blackstone_bricks"] * 6 + ["cracked_polished_blackstone_bricks"] * 2 + ["blackstone"])
FLOOR = ["polished_deepslate", "polished_deepslate", "deepslate_tiles", "cracked_deepslate_tiles", "blackstone"]
def floor(): return rnd.choice(FLOOR)
RUBBLE = ["cobbled_deepslate", "blackstone", "polished_blackstone_brick_slab", "cracked_polished_blackstone_bricks",
          "cobbled_deepslate_slab", "deepslate_bricks"]

NONSOLID = {"air", "iron_bars", "iron_chain", "cobweb", "lava", "soul_lantern", "soul_torch", "wither_skeleton_skull",
            "skeleton_skull", "soul_fire", "fire", "weeping_vines", "weeping_vines_plant", "red_wall_banner", "candle",
            "crimson_trapdoor", "crimson_door"}
def solid(n):
    b = base_name(n)
    return b not in NONSOLID

# ---------------------------------------------------------------- Gelände
for x in range(NX):
    for z in range(NZ):
        for y in range(-6, 0):
            put(x, y, z, "netherrack" if y < -2 else rnd.choice(["netherrack", "netherrack", "blackstone", "soul_soil"]))
        put(x, 0, z, rnd.choice(["netherrack", "netherrack", "soul_soil", "blackstone", "basalt"]) if not INSIDE[x, z] else "blackstone")

# ---------------------------------------------------------------- Räume
ROOMS = {
    (4, 1): [(0, 12, "zellen"), (12, 24, "wache"), (24, 32, "tor"), (32, 80, "zellen")],
    (4, 2): [(0, 80, "waffen")],
    (3, 1): [(0, 80, "zellen")], (3, 2): [(0, 80, "zellen")],
    (2, 1): [(0, 80, "verlies")], (2, 2): [(0, 13, "zellen"), (13, 27, "folter"), (27, 80, "zellen")],
    (1, 1): [(0, 80, "verlies")], (1, 2): [(0, 80, "zellen")],
    (0, 1): [(0, 80, "verlies")], (0, 2): [(0, 30, "zellen"), (30, 51, "kerkersaal"), (51, 80, "zellen")],
}
def room(i, k, t):
    for a, b, typ in ROOMS[(i, k)]:
        if a <= t < b: return typ
    return "zellen"

BROKEN = set()
def cell_broken(i, k, ci):
    key = (i, k, ci)
    return h3(i, k, ci, 9) < 0.17

for x in range(NX):
    for z in range(NZ):
        if not INSIDE[x, z] or SMIN[x, z] >= IW: continue
        i = SEG[x, z]; s = S[i, x, z]; t = T[i, x, z]; ti = int(math.floor(t))
        dg = DIAG[i]
        for y in range(0, 17): put(x, y, z, "air")
        if s < OWE:                                          # Außenmauer
            for y in range(0, 17): put(x, y, z, wall(x, y, z))
            if s >= 1:
                if ti % 7 == 3:
                    for y in (3, 4, 11, 12): put(x, y, z, "iron_bars")
                if ti % 14 in (9, 10) and not dg:            # große vergitterte Fenster im 1. Stock
                    for y in (10, 11, 12): put(x, y, z, "iron_bars")
            put(x, 17, z, wall(x, 17, z))
            continue
        if s >= CORR:                                        # Innenmauer zum Hof (Brüstung oben 3 hoch)
            for y in range(0, 20): put(x, y, z, wall(x, y, z))
            if ti % 6 == 3:
                put(x, 11, z, "iron_bars"); put(x, 12, z, "iron_bars"); put(x, 18, z, "iron_bars")
            continue
        put(x, 0, z, floor()); put(x, 8, z, floor()); put(x, 16, z, "polished_blackstone")
        for k, base in ((1, 0), (2, 8)):
            typ = room(i, k, t)
            def P(y, n): put(x, base + y, z, n)
            if typ in ("zellen", "verlies"):
                P5 = 5.0; wpart = 1.45 if dg else 1.0; wfront = 1.45 if dg else 1.0
                ph = t % P5; ci = int(t // P5)
                broken = cell_broken(i, k, ci)
                if s < FRONT:
                    if ph < wpart:                           # Trennwand (kaputt: oben abgebrochen, ohne lose Teile)
                        hcut = 8 if not broken else 4 + int(h3(i, k, ci, 20) * 2) + int(h3(x, k, z, 21) * 2)
                        for y in range(1, min(8, hcut)):
                            P(y, wall(x, base + y, z))
                    elif s >= FRONT - wfront:                # Gitterfront mit Tür
                        door = 2.0 <= ph < 3.2
                        for y in range(1, 8):
                            if y >= 4: P(y, wall(x, base + y, z))
                            elif broken: pass
                            elif not door: P(y, "iron_bars")
                    else:                                    # in der Zelle
                        if s < 3 and 2.5 <= ph < 3.5 and h3(i, k, ci, 4) < 0.6:
                            P(5, "iron_chain"); P(6, "iron_chain"); P(7, "iron_chain")
                            if h3(i, k, ci, 5) < 0.6: P(1, rnd.choice(["bone_block", "skeleton_skull", "skeleton_skull"]))
                        elif s < 3 and 3.5 <= ph < 4.5 and h3(i, k, ci, 6) < 0.4: P(1, "soul_soil")
                        if typ == "verlies" and s < 2.8 and 1.5 <= ph < 2.5 and h3(i, k, ci, 7) < 0.5:
                            P(1, "bone_block")
                        if rnd.random() < 0.04: P(7, "cobweb")
                        if broken and rnd.random() < 0.25: P(1, rnd.choice(RUBBLE))
                else:                                        # Gang
                    if broken and s < FRONT + 1.2 and rnd.random() < 0.35:
                        P(1, rnd.choice(RUBBLE))             # aus der kaputten Front gefallen
                        if rnd.random() < 0.3: P(2, rnd.choice(RUBBLE[1:3]))
                    if ti % 10 == 6 and 8.8 <= s < 9.8: P(5, "iron_chain"); P(4, "soul_lantern")
                    if rnd.random() < 0.015: P(7, "cobweb")
                    if typ == "verlies" and rnd.random() < 0.02: P(1, rnd.choice(["bone_block", "skeleton_skull"]))
            elif typ == "wache":
                if 2 <= s < 3 and ti % 3 == 0: P(1, "barrel")
                if 5 <= s < 7 and 15 <= t < 20: P(1, "polished_blackstone_slab")       # Tisch (Countdown-Kerzen)
                if 2 <= s < 3 and ti == 22: P(1, "chest"); TAG[(x, base + 1, z)] = "truhe"; FACE[(x, base + 1, z)] = inward(i)
                if ti in (14, 21) and 8.5 <= s < 9.5: P(5, "iron_chain"); P(4, "soul_lantern")
                if 2 <= s < 3 and ti in (13, 19): P(1, "crimson_fence"); P(2, "crimson_fence")
            elif typ == "tor":
                if ti in (24, 31) and 3 <= s < 4: P(1, "polished_blackstone_wall"); P(2, "soul_lantern")
                if ti in (26, 29) and 6 <= s < 7: P(7, "iron_chain"); P(6, "soul_lantern")
            elif typ == "waffen":
                if 2 <= s < 3 and ti % 2 == 0: P(1, "barrel"); P(2, rnd.choice(["air", "barrel"]))
                if 2 <= s < 3 and ti % 9 == 4: P(1, "chest"); TAG[(x, base + 1, z)] = "truhe"; FACE[(x, base + 1, z)] = inward(i)
                if 2 <= s < 3 and ti % 4 == 1: P(3, "polished_blackstone_wall")
                if 5 <= s < 6 and ti % 7 == 2: P(1, "anvil")
                if 5 <= s < 6 and ti % 7 == 4: P(1, "grindstone")
                if 9.5 <= s < 10.5 and ti % 5 == 0: P(1, "crimson_fence"); P(2, "crimson_fence")
                if ti % 8 == 3 and 6 <= s < 7: P(7, "iron_chain"); P(6, "soul_lantern")
            elif typ == "folter":
                u = t - 13; ui = int(math.floor(u))
                if 3 <= s < 4 and ui in (2, 3, 4): P(1, "crimson_slab")                  # Streckbank
                if 3 <= s < 4 and ui in (2, 4): P(1, "crimson_fence"); P(2, "iron_chain")
                if 2 <= s < 3 and ui == 6: P(1, "anvil")
                if 2 <= s < 3 and ui == 7: P(1, "grindstone")
                if 2 <= s < 3 and ui == 9: P(1, "lava_cauldron")
                if 2 <= s < 3 and ui == 11: P(1, "blast_furnace")
                if 6 <= s < 7 and ui in (5, 9): [P(y, "iron_chain") for y in (4, 5, 6, 7)]
                if 4 <= s < 9 and 4 <= u < 11 and rnd.random() < 0.3: P(0, "nether_wart_block")
                if 2 <= s < 4 and 12 <= u < 14:                                           # Käfig (eiserne Jungfrau)
                    if s >= 3 or ui == 12: P(1, "iron_bars"); P(2, "iron_bars")
                if 4 <= s < 6 and ui == 8:                                                  # Pranger im Raum
                    P(1, "crimson_fence"); P(2, "crimson_slab")
                if 2 <= s < 3 and ui == 0: P(1, "chest"); TAG[(x, base + 1, z)] = "truhe"; FACE[(x, base + 1, z)] = inward(i)
                if ui in (3, 8) and 8 <= s < 9: P(7, "iron_chain"); P(6, "soul_lantern")
                if 9.5 <= s < 10.5 and ui in (10, 11): P(1, "bone_block")
            elif typ == "kerkersaal":
                if (3 <= s < 4 or 8 <= s < 9) and ti % 5 == 0:
                    for y in range(1, 8): P(y, "polished_basalt")
                if 5.5 <= s < 6.5 and ti % 5 == 2: [P(y, "iron_chain") for y in (5, 6, 7)]
                if 2 <= s < 3 and ti % 5 == 3: P(1, "soul_soil"); P(2, rnd.choice(["skeleton_skull", "bone_block", "air"]))
                if 9.5 <= s < 10.5 and ti % 5 == 2: P(5, "iron_chain"); P(4, "soul_lantern")
            if rnd.random() < 0.012 and get(x, base + 7, z) == "air": P(7, "cobweb")

# Torhalle-Durchgang: 5 breit, Bogen 5–7 hoch, durch die Außenmauer
GATE_T0, GATE_T1 = 25, 30
def arch_h(t):
    u = (t + 0.5 - (GATE_T0 + GATE_T1) / 2) / ((GATE_T1 - GATE_T0) / 2)
    return 5 + int(round(2 * math.sqrt(max(0.0, 1 - u * u))))
for x in range(NX):
    for z in range(NZ):
        s, t = S[4, x, z], T[4, x, z]
        if GATE_T0 <= t < GATE_T1 and -8 <= s < CORR and (SEG[x, z] == 4 or s < 0):
            for y in range(1, arch_h(int(t)) + 1): put(x, y, z, "air")
            put(x, 0, z, "polished_blackstone_bricks")

# ---------------------------------------------------------------- Treppen in Flügeln (Gang, innere Hälfte)
def wing_stair(i, t0, base, up=True):
    """Gerade Treppe im Gang (innere Hälfte): 8 Stufen von base+1 bis base+8 (= oberer Boden), Loch nur wo nötig."""
    for x in range(NX):
        for z in range(NZ):
            if not INSIDE[x, z] or SEG[x, z] != i: continue
            s, t = S[i, x, z], T[i, x, z]
            if not (9 <= s < CORR and t0 <= t < t0 + 8): continue
            k = math.floor(t - t0) if up else math.floor(t0 + 7 - t)
            if not 0 <= k <= 7: continue
            h = base + 1 + k
            for y in range(base + 1, h): put(x, y, z, "polished_blackstone_bricks")
            put(x, h, z, "polished_blackstone_brick_stairs"); TAG[(x, h, z)] = "treppe"
            FACE[(x, h, z)] = along(i, 1 if up else -1)
            for y in range(h + 1, h + 4):
                if y <= base + 8 or y <= h + 2: put(x, y, z, "air")
            for y in range(max(h + 1, base + 9), base + 12): put(x, y, z, "air")   # Möbel darüber weg
            if k >= 4:                                               # Geländer oben neben dem Treppenloch
                for xx, zz in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                    if INSIDE[xx, zz] and SEG[xx, zz] == i and 8 <= S[i, xx, zz] < 9 and get(xx, base + 9, zz) == "air":
                        put(xx, base + 9, zz, "polished_blackstone_wall")
wing_stair(4, 15, 0, up=False)        # Wachstube -> Waffenkammer (Verlies O ist nur noch über den Bergfried erreichbar)

# ---------------------------------------------------------------- Türme
def bis(i):
    a = np.array(V[(i - 1) % NE], float); v = np.array(V[i], float); b = np.array(V[(i + 1) % NE], float)
    u1 = (a - v) / np.linalg.norm(a - v); u2 = (b - v) / np.linalg.norm(b - v)
    d = u1 + u2; return d / np.linalg.norm(d)

TOWERS = {}
DOORANG = {}
def tower_round(name, vi, r, k, top, doors):
    cx, cz = np.array(V[vi], float) + bis(vi) * k
    TOWERS[name] = (cx, cz, r, top)
    for x in range(int(cx - r - 2), int(cx + r + 3)):
        for z in range(int(cz - r - 2), int(cz + r + 3)):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            a = math.atan2(z + 0.5 - cz, x + 0.5 - cx)
            if r <= d < r + 1.0:                                  # Wehrerker ringsum (vorkragend), nur außen
                if INSIDE[x, z]: continue
                if int((a + math.pi) * r / 1.5) % 2 == 0: put(x, top - 1, z, "deepslate_brick_slab@top")
                put(x, top, z, wall(x, top, z)); put(x, top + 1, z, wall(x, top + 1, z))
                if int((a + math.pi) * r / 1.2) % 2 == 0 and h3(x, top, z, 8) > 0.08: put(x, top + 2, z, wall(x, top + 2, z))
                continue
            if d >= r: continue
            for y in range(0, top + 1): put(x, y, z, "air")
            if d >= r - 2:
                for y in range(-2, top + 1): put(x, y, z, wall(x, y, z))
                if (int(math.degrees(a)) // 30) % 3 == 0 and d >= r - 1:
                    for y in (5, 13, 21):
                        if y < top - 2: put(x, y, z, "iron_bars")
                if d >= r - 1: put(x, top + 1, z, wall(x, top + 1, z))
            else:
                for y in (0, 8, 16, 24, 32):
                    if y <= top: put(x, y, z, floor() if y < top else "polished_blackstone")
                if d < 1.0:
                    for y in range(0, top): put(x, y, z, "polished_basalt")
    for (wi, k_) in doors: door(name, wi, k_)

def door(tname, wi, k):
    cx, cz, r, top = TOWERS[tname]
    base = {1: 0, 2: 8, 3: 16}[k]
    other = [j for j in range(NE) if j != wi]
    smin, smax = (8, CORR) if k < 3 else (5, 9)
    acc = []
    for x in range(int(cx - r - 1), int(cx + r + 2)):
        for z in range(int(cz - r - 1), int(cz + r + 2)):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            if not (r - 3 <= d < r): continue
            s = S[wi, x, z]; t = T[wi, x, z]
            if not (smin <= s < smax) or not (0 <= t <= L[wi]): continue
            if min(S[j, x, z] for j in other) < 6: continue
            for y in range(base + 1, base + 4): put(x, y, z, "air")
            TAG[(x, base + 1, z)] = "tuer"; acc.append((x + 0.5, z + 0.5))
    if acc:
        mx = sum(a for a, _ in acc) / len(acc); mz = sum(b for _, b in acc) / len(acc)
        DOORANG[(tname, wi, k)] = math.atan2(mz - cz, mx - cx)

STEPXZ = {}         # Turm -> Säulen mit Stufen (für die Einrichtung)
def spiral(cx, cz, rin, base, rise, a_start, arc, dirn=1, ring=None, key=None):
    """Wendeltreppe aus halben Stufen (Stufe, Block, Stufe, …): steigt von base auf base+rise über den Bogen arc."""
    n = 2 * rise
    turns = max(1, math.ceil(arc / (2 * math.pi) - 1e-9))
    for x in range(int(cx - rin - 2), int(cx + rin + 3)):
        for z in range(int(cz - rin - 2), int(cz + rin + 3)):
            if ring:
                if not ring(x, z): continue
            else:
                d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
                if 1.0 <= d < 2.0:                                   # 0.99: dickere Spindel statt steiler Innenstufen
                    for y in range(base + 1, base + rise): put(x, y, z, "polished_basalt")
                    continue
                if not (2.0 <= d < rin): continue
            a = math.atan2(z + 0.5 - cz, x + 0.5 - cx)
            off = ((a - a_start) * dirn) % (2 * math.pi)
            for turn in range(turns):
                o = off + turn * 2 * math.pi
                if o >= arc: continue
                j = min(n - 1, int(o / arc * n))
                surf2 = 2 * (base + 1) + (j + 1)                   # doppelte Oberkante
                if surf2 % 2 == 0:
                    y = surf2 // 2 - 1; put(x, y, z, "polished_blackstone_bricks")
                else:
                    y = surf2 // 2; put(x, y, z, "polished_blackstone_brick_slab")
                TAG[(x, y, z)] = "treppe"
                if key: STEPXZ.setdefault(key, set()).add((x, z))
                put(x, y + 1, z, "air"); put(x, y + 2, z, "air")
                if y + 3 <= base + rise: put(x, y + 3, z, "air")
                if y + 3 == base + rise and ring is not None: put(x, y + 3, z, "air")
                for k in (1, 2, 3):                                  # 0.99: Stufen mit Unterbau (sonst Loecher)
                    yy = y - k
                    if yy <= base or TAG.get((x, yy, z)) in ("tuer", "treppe"): break
                    if get(x, yy, z) == "air": put(x, yy, z, "polished_blackstone_bricks")

STAIRS = {}
def stair_between(tname, a_from, a_to, base, rise, margin=math.radians(28), minarc=math.radians(200)):
    cx, cz, r, top = TOWERS[tname]
    best = None
    for dirn in (1, -1):
        st = a_from + dirn * margin
        arc = ((a_to - dirn * margin - st) * dirn) % (2 * math.pi)
        if arc < minarc: arc += 2 * math.pi
        if best is None or arc < best[1]: best = (dirn, arc, st)
    dirn, arc, st = best
    STAIRS[tname] = (base, rise)
    spiral(cx, cz, r - 2, base, rise, st, arc, dirn, key=tname)

tower_round("B", 1, 12, 8, 24, [(0, 1), (1, 1), (0, 2), (1, 2), (0, 3), (1, 3)])
tower_round("C", 2, 10, 7, 26, [(1, 1), (2, 1), (1, 2), (2, 2), (1, 3)])
tower_round("D", 3, 10, 7, 24, [(3, 1), (2, 2)])
tower_round("E", 4, 10, 7, 28, [(3, 1), (4, 1), (3, 2), (4, 2)])
stair_between("D", DOORANG[("D", 3, 1)], DOORANG[("D", 2, 2)], 0, 8)
stair_between("C", DOORANG[("C", 2, 2)], DOORANG[("C", 1, 3)], 8, 8)

# ---------------------------------------------------------------- Bergfried A
# Querschnitt (Chebyshev-Abstand c zur Mitte): Außenmauer 9–11, Treppenhaus 5–9 (4 breit), Schachtwand 4–5,
# Schacht 1–4 (Wendeltreppe hinab), Mittelsäule < 1.
ACX, ACZ = V[0][0] + 4, V[0][1] + 4
AH = 11
ATOP = 32
def cheb(x, z): return max(abs(x + 0.5 - ACX), abs(z + 0.5 - ACZ))
for x in range(ACX - AH - 1, ACX + AH + 1):
    for z in range(ACZ - AH - 1, ACZ + AH + 1):
        c = cheb(x, z)
        if AH <= c < AH + 1:                                      # Wehrgang auf Konsolen (nur außen)
            if INSIDE[x, z]: continue
            if (x + z) % 2 == 0: put(x, ATOP - 1, z, "deepslate_brick_slab@top")
            put(x, ATOP, z, wall(x, ATOP, z)); put(x, ATOP + 1, z, wall(x, ATOP + 1, z))
            if (x + z) % 2 == 0 and h3(x, 0, z, 11) > 0.08: put(x, ATOP + 2, z, wall(x, ATOP + 2, z))
            continue
        if c >= AH: continue
        for y in range(-2, ATOP + 1): put(x, y, z, "air")
        if c >= AH - 2:
            for y in range(-2, ATOP + 1): put(x, y, z, wall(x, y, z))
            if (x + z) % 5 == 0 and c >= AH - 1:
                for y in (20, 21, 27, 28): put(x, y, z, "iron_bars")
            put(x, ATOP + 1, z, wall(x, ATOP + 1, z))
        elif c >= 5:                                              # Treppenhaus: unten massiv, Boden y16
            for y in range(-2, 17): put(x, y, z, wall(x, y, z))
            put(x, 16, z, "polished_deepslate"); put(x, ATOP, z, "polished_blackstone")
        elif c >= 4:                                              # Schachtwand
            for y in range(-2, ATOP): put(x, y, z, "deepslate_bricks")
            put(x, ATOP, z, "polished_blackstone")
        else:
            put(x, 0, z, floor()); put(x, ATOP, z, "polished_blackstone")
            if c < 1:
                for y in range(0, ATOP): put(x, y, z, "polished_basalt")
# Ecktürmchen auf der Plattform (Hofecke frei)
for sx in (-1, 1):
    for sz in (-1, 1):
        if sx == 1 and sz == 1: continue
        for x in range(ACX + (AH - 3 if sx > 0 else -AH), ACX + (AH if sx > 0 else -AH + 3)):
            for z in range(ACZ + (AH - 3 if sz > 0 else -AH), ACZ + (AH if sz > 0 else -AH + 3)):
                for y in range(ATOP + 1, ATOP + 5): put(x, y, z, wall(x, y, z))
                if (x + z) % 2 == 0: put(x, ATOP + 5, z, wall(x, ATOP + 5, z))
                put(x, ATOP + 2, z, "iron_bars") if (x + z) % 3 == 0 else None
# Tür vom N-Wehrgang (Ostwand)
for x in range(ACX + 5, ACX + AH):
    for z in range(ACZ, ACZ + AH):
        if 5 <= S[0, x, z] < 9:
            for y in (17, 18, 19): put(x, y, z, "air")
            TAG[(x, 17, z)] = "tuer"

def bf_put_step(x, z, surf2):
    """Stufe mit doppelter Oberkante surf2 setzen (gerade = Block, ungerade = untere Stufe), Kopffreiheit schaffen."""
    if surf2 % 2 == 0:
        y = surf2 // 2 - 1; put(x, y, z, "polished_blackstone_bricks")
    else:
        y = surf2 // 2; put(x, y, z, "polished_blackstone_brick_slab")
    TAG[(x, y, z)] = "treppe"
    put(x, y + 1, z, "air"); put(x, y + 2, z, "air")
    return y

# Treppenhaus: vier gerade Läufe mit Zwischenböden (Podesten) in den Ecken, je Lauf 4 Blöcke in halben Stufen.
# SO-Ecke = Boden 16 (Tür daneben) -> Lauf Süd (nach Westen) -> Podest SW 20 -> Lauf West (nach Norden) -> Podest NW 24
# -> Lauf Nord (nach Osten) -> Podest NO 28 -> Lauf Ost (nach Süden) -> oben 32 (Plattform)
OPEN = set()
for x in range(ACX - AH + 2, ACX + AH - 2):
    for z in range(ACZ - AH + 2, ACZ + AH - 2):
        c = cheb(x, z)
        if not (5 <= c < AH - 2): continue
        rx, rz = x + 0.5 - ACX, z + 0.5 - ACZ
        corner = abs(rx) >= 5 and abs(rz) >= 5
        if corner:
            if rx < 0 and rz > 0: lvl = 20
            elif rx < 0 and rz < 0: lvl = 24
            elif rx > 0 and rz < 0: lvl = 28
            else: continue                                          # SO-Ecke = Boden
            put(x, lvl, z, "polished_blackstone_bricks"); put(x, lvl + 1, z, "air"); put(x, lvl + 2, z, "air")
            if abs(rx) > 8 and abs(rz) > 8:                         # Stützpfeiler unter dem Podest
                for y in range(17, lvl): put(x, y, z, "polished_basalt")
            continue
        if rz >= 5:   start, p = 16, 4.5 - rx                      # Süd, nach Westen
        elif rx <= -5: start, p = 20, 4.5 - rz                     # West, nach Norden
        elif rz <= -5: start, p = 24, rx + 4.5                     # Nord, nach Osten
        else:          start, p = 28, rz + 4.5                     # Ost, nach Süden
        j = min(7, int(p * 0.8))
        y = bf_put_step(x, z, 2 * (start + 1) + j + 1)
        if y + 3 >= ATOP:
            OPEN.add((x, z))
            for yy in range(y + 1, ATOP + 1): put(x, yy, z, "air")
# Geländer um die Öffnung auf der Plattform (Ankunft im Süden offen)
for (x, z) in OPEN:
    for xx, zz in ((x + 1, z), (x - 1, z), (x, z - 1)):
        if (xx, zz) not in OPEN and solid(get(xx, ATOP, zz)) and cheb(xx, zz) < AH - 2 and get(xx, ATOP + 1, zz) == "air":
            put(xx, ATOP + 1, zz, "polished_blackstone_wall")

# Schacht: Wendeltreppe aus halben Stufen von oben (32) bis zum Boden, unten Ausgang nach Osten ins Verlies (Nordflügel)
TUN_Z = [z for z in range(ACZ, ACZ + AH) if 7 <= S[0, ACX, z] < 10][:3]
A_TUN = math.atan2(TUN_Z[0] + 0.5 - ACZ, 3.0)
# 0.99: Spindel dicker (Innenring 1-2 gehoert zur Saeule), sonst waren die inneren Stufen steil und lueckig
for x in range(ACX - 2, ACX + 2):
    for z in range(ACZ - 2, ACZ + 2):
        if 1 <= cheb(x, z) < 2:
            for y in range(1, ATOP): put(x, y, z, "polished_basalt")
spiral(ACX, ACZ, 4, 0, 32, A_TUN + math.radians(35), 2 * math.pi * 3.25, 1, ring=lambda x, z: 2 <= cheb(x, z) < 4, key="A")
TOP_A = A_TUN + math.radians(35) + 2 * math.pi * 3.25
for x in range(ACX - 5, ACX + 5):                                  # Brüstung um die Schachtluke, Zugang offen
    for z in range(ACZ - 5, ACZ + 5):
        if 4 <= cheb(x, z) < 5 and get(x, ATOP + 1, z) == "air":
            a = math.atan2(z + 0.5 - ACZ, x + 0.5 - ACX)
            if abs(math.atan2(math.sin(a - TOP_A), math.cos(a - TOP_A))) > math.radians(40):
                put(x, ATOP + 1, z, "polished_blackstone_wall")
for x in range(ACX + 1, ACX + AH + 2):                             # Gang vom Schacht ins Verlies
    for z in TUN_Z:
        if cheb(x, z) < 1: continue
        for y in (1, 2, 3): put(x, y, z, "air")
        put(x, 0, z, "polished_blackstone_bricks")
        TAG[(x, 1, z)] = "tuer"
    if cheb(x, TUN_Z[0]) >= AH - 2:
        put(x, 4, TUN_Z[1], "soul_lantern") if False else None

# ---------------------------------------------------------------- Halbtürme und Torhaus
def bulge(wi, t, r, top, cs=-2.5):
    (ax, az) = V[wi]; dx, dz = DIRS[wi]; nx, nz = NORMS[wi]
    cx, cz = ax + dx * t + nx * cs, az + dz * t + nz * cs
    for x in range(int(cx - r - 2), int(cx + r + 3)):
        for z in range(int(cz - r - 2), int(cz + r + 3)):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            if S[wi, x, z] >= OWE: continue
            a = math.atan2(z + 0.5 - cz, x + 0.5 - cx)
            if r <= d < r + 1 and S[wi, x, z] < 0:
                if int((a + math.pi) * r / 1.5) % 2 == 0: put(x, top - 1, z, "deepslate_brick_slab@top")
                put(x, top, z, wall(x, top, z)); put(x, top + 1, z, wall(x, top + 1, z))
                if int((a + math.pi) * r / 1.2) % 2 == 0: put(x, top + 2, z, wall(x, top + 2, z))
                continue
            if d >= r: continue
            for y in range(-2, top + 1): put(x, y, z, wall(x, y, z))
            if d >= r - 1 and int(math.degrees(a)) % 40 < 6:
                for y in (6, 14): put(x, y, z, "iron_bars")
    return cx, cz
bulge(0, 36, 5, 21)
bulge(0, 50, 4, 20)
bulge(1, 31, 5, 21)
bulge(3, 21, 5, 20)
G1 = bulge(4, GATE_T0 - 4.5, 4.5, 24, cs=-4)
G2 = bulge(4, GATE_T1 + 4.5, 4.5, 24, cs=-4)
# Torhaus zwischen den Tortürmen, Durchgang mit Bogen und Zierrahmen
for x in range(NX):
    for z in range(NZ):
        s, t = S[4, x, z], T[4, x, z]
        if -7 <= s < 0 and GATE_T0 - 4 <= t < GATE_T1 + 4:
            inside_gate = GATE_T0 <= t < GATE_T1
            for y in range(0, 20):
                if inside_gate and 1 <= y <= arch_h(int(t)): put(x, y, z, "air"); continue
                put(x, y, z, wall(x, y, z))
            if inside_gate: put(x, 0, z, "polished_blackstone_bricks")
            put(x, 20, z, wall(x, 20, z))
            if int(t) % 2 == 0: put(x, 21, z, wall(x, 21, z))
        if -8 <= s < -7 and GATE_T0 - 1 <= t < GATE_T1 + 1:                     # Bogenrahmen vor der Fassade
            ti = int(math.floor(t))
            if ti in (GATE_T0 - 1, GATE_T1):
                for y in range(0, arch_h(GATE_T0) + 1): put(x, y, z, "chiseled_polished_blackstone" if y % 3 == 0 else "polished_blackstone_bricks")
            else:
                hh = arch_h(ti)
                put(x, hh + 1, z, "chiseled_nether_bricks" if ti == (GATE_T0 + GATE_T1) // 2 else "polished_blackstone_bricks")
                put(x, hh + 2, z, "polished_blackstone_brick_slab")
        if -8 <= s < -7 and int(math.floor(t)) in (GATE_T0 - 3, GATE_T1 + 2):    # Laternen neben dem Tor
            put(x, 3, z, "polished_blackstone_wall"); put(x, 4, z, "soul_lantern")
        if -8 <= s < -7 and int(math.floor(t)) in (GATE_T0 - 2, GATE_T1 + 1):    # Banner über dem Tor
            put(x, 12, z, "red_wall_banner@" + outward(4))
        if -8 <= s < -7 and int(math.floor(t)) in (GATE_T0, GATE_T1 - 1):        # Ketten der Zugbrücke
            for y in range(1, 10): put(x, y, z, "iron_chain")
            put(x, 10, z, "polished_blackstone_bricks")

# ---------------------------------------------------------------- Mauerschmuck: Wehrerker, Strebepfeiler, Ranken, Banner
for x in range(NX):
    for z in range(NZ):
        if INSIDE[x, z]: continue
        i = int(np.argmin([abs(S[j, x, z] + 0.5) if 0 <= T[j, x, z] <= L[j] else 99 for j in range(NE)]))
        s, t = S[i, x, z], T[i, x, z]
        if not (-1 <= s < 0 and 0 <= t <= L[i]): continue
        if get(x, 5, z) != "air" or get(x, 16, z) != "air": continue    # Türme, Torhaus
        if get(x - 1, 16, z) == "air" and get(x + 1, 16, z) == "air" and get(x, 16, z - 1) == "air" and get(x, 16, z + 1) == "air":
            continue                                                    # keine Mauer daneben (Ecke)
        ti = int(math.floor(t))
        if ti % 2 == 0: put(x, 16, z, "deepslate_brick_slab@top")
        put(x, 17, z, wall(x, 17, z))
        if ti % 2 == 0 and h3(x, 18, z, 12) > 0.1: put(x, 18, z, wall(x, 18, z))
        if ti % 11 in (5, 6) and not DIAG[i]:
            for y in range(0, 15): put(x, y, z, "deepslate_bricks" if y % 4 else "deepslate_tiles")
            put(x, 15, z, "deepslate_brick_slab")
        elif ti % 2 == 0 and h3(x, 1, z, 13) < 0.14:                     # Weinende Ranken unter den Konsolen
            ln = 2 + int(h3(x, 2, z, 14) * 5)
            for k in range(ln):
                put(x, 15 - k, z, "weeping_vines" if k == ln - 1 else "weeping_vines_plant")
        elif ti % 19 == 9 and not DIAG[i]:
            put(x, 12, z, "red_wall_banner@" + outward(i))
# Außenmauer: Zinnen nur noch außen auf den Erkern
for x in range(NX):
    for z in range(NZ):
        if INSIDE[x, z] and SMIN[x, z] < OWE and get(x, 18, z) != "air" and get(x, 16, z) not in ("air",) \
                and get(x, 19, z) == "air" and get(x, 20, z) == "air":                  # nur Mauerkrone, nie Türme
            if SEG[x, z] != 4 or not (GATE_T0 - 5 <= T[4, x, z] < GATE_T1 + 5):
                put(x, 18, z, "air")

# ---------------------------------------------------------------- Hof
HOF = (SMIN >= IW)
def is_hof(x, z): return HOF[x, z] and cheb(x, z) >= AH and all(
    math.hypot(x + 0.5 - c[0], z + 0.5 - c[1]) >= c[2] for c in TOWERS.values())
cxs = [(x, z) for x in range(NX) for z in range(NZ) if is_hof(x, z)]
for x, z in cxs:
    for y in range(1, 20):
        if get(x, y, z) != "air" and y < 17: put(x, y, z, "air")
    put(x, 0, z, rnd.choice(["blackstone", "blackstone", "polished_blackstone", "soul_soil", "basalt", "gravel", "cobbled_deepslate"]))
hx = sum(p[0] for p in cxs) / len(cxs); hz = sum(p[1] for p in cxs) / len(cxs)
CX_, CZ_ = int(hx), int(hz)
HX, HZ = CX_, V[0][1] + int(IW) + 8

# Eingang in den Hof: aus dem Verlies (Südost-Flügel unten) gerade nach Norden durch die Innenmauer, gegenüber Behemoth
ex0, ez0 = wpos(2, 20, 9)
GATE = []
ENT = None
z = ez0
while z > ez0 - 12:
    row_hof = [is_hof(x, z) for x in (ex0 - 1, ex0, ex0 + 1)]
    if all(row_hof):
        ENT = (ex0, z); break
    for x in (ex0 - 1, ex0, ex0 + 1):
        if not is_hof(x, z):
            for y in (1, 2, 3): put(x, y, z, "air")
            put(x, 0, z, "polished_blackstone_bricks")
            put(x, 4, z, "chiseled_polished_blackstone" if x == ex0 else "polished_blackstone_bricks")
    if all(is_hof(x, z - 1) or True for x in (ex0 - 1, ex0, ex0 + 1)) and any(is_hof(x, z - 1) for x in (ex0 - 1, ex0, ex0 + 1)) and not GATE:
        GATE = [(x, y, z) for x in (ex0 - 1, ex0, ex0 + 1) for y in (1, 2, 3)]
    z -= 1
assert ENT and GATE, "Hofeingang nicht gefunden"
# Rahmen und Seelenfeuer-Schalen am Eingang (Hofseite)
gz_ = GATE[0][2]
for x in (ex0 - 2, ex0 + 2):
    for y in (1, 2, 3, 4): put(x, y, gz_ - 1, "chiseled_polished_blackstone" if y in (1, 4) else "polished_blackstone_bricks") if is_hof(x, gz_ - 1) else None
# Wege aus Ziegeln: vom Schacht diagonal zur Mitte, dazu ein Kreuz
for x, z in cxs:
    if abs((x - ACX) - (z - ACZ)) <= 1 and x < CX_ and z < CZ_: put(x, 0, z, "polished_blackstone_bricks")
    if (abs(x - CX_) <= 1 or abs(z - CZ_ - 2) <= 1) and rnd.random() < 0.85: put(x, 0, z, rnd.choice(["polished_blackstone_bricks", "cracked_polished_blackstone_bricks"]))
# Behemoth-Sockel mit Stufen
for x in range(HX - 5, HX + 6):
    for z in range(HZ - 5, HZ + 6):
        c = max(abs(x - HX), abs(z - HZ))
        if c <= 3: put(x, 1, z, "polished_blackstone"); put(x, 2, z, "polished_blackstone_bricks" if c == 3 else "polished_blackstone")
        elif c == 4: put(x, 1, z, "polished_blackstone_brick_slab")
put(HX, 3, HZ, "STATUE_BOSS"); TAG[(HX, 3, HZ)] = "behemoth"
for dx in (-3, 3):
    for dz in (-3, 3):
        put(HX + dx, 3, HZ + dz, "chiseled_polished_blackstone")

def brazier(x, z, fire="fire", base=0):
    """Große Feuerschale: Sockel 3x3, Säule, Schale mit ewigem Feuer."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(x + dx, base + 1, z + dz, "polished_blackstone_bricks")
            put(x + dx, base + 4, z + dz, "polished_blackstone_bricks" if (dx or dz) else ("netherrack" if fire == "fire" else "soul_soil"))
            if dx and dz: put(x + dx, base + 5, z + dz, "polished_blackstone_wall")
            elif dx or dz: put(x + dx, base + 5, z + dz, "polished_blackstone_brick_slab")
    put(x, base + 2, z, "chiseled_polished_blackstone"); put(x, base + 3, z, "polished_blackstone")
    put(x, base + 5, z, fire)
for (dx_, dz_) in ((-8, -2), (8, -2), (-8, 7), (8, 7)):
    brazier(HX + dx_, HZ + dz_, "soul_fire")


WARN = []
def chk(name, x, z):
    if not is_hof(x, z): WARN.append((name, x, z))
def free_box(x0, z0, x1, z1, yh=5):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not is_hof(x, z): return False
            for y in range(1, yh):
                if get(x, y, z) != "air": return False
    return True

def gallows_xz(x0, z0):
    """Galgen auf einem Holzpodest (3 hoch) am Hofrand, Treppe zur Hofmitte."""
    chk("galgen", x0, z0)
    for x in range(x0 - 2, x0 + 3):
        for z in range(z0 - 2, z0 + 3):
            put(x, 3, z, "crimson_planks")
            edge = abs(x - x0) == 2 or abs(z - z0) == 2
            if edge and (x - x0 + z - z0) % 2 == 0:                  # Stützen an Ecken und Seitenmitten
                for y in (1, 2): put(x, y, z, "stripped_crimson_stem")
            if edge and not (abs(x - x0) == 2 and abs(z - z0) == 2):
                put(x, 4, z, "crimson_fence")
    put(x0, 3, z0, "crimson_trapdoor")
    for (px, pz) in ((x0 - 1, z0), (x0 + 1, z0)):
        for y in range(4, 9): put(px, y, pz, "stripped_crimson_stem")
    for x in range(x0 - 1, x0 + 2): put(x, 9, z0, "stripped_crimson_stem@x")
    put(x0, 8, z0, "iron_chain"); put(x0, 7, z0, "iron_chain")
    # Treppe zur Hofmitte
    ddx, ddz = CX_ - x0, CZ_ - z0
    f = card(ddx, ddz)
    sx, sz = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[f]
    back = {"east": "west", "west": "east", "south": "north", "north": "south"}[f]
    for k in range(1, 4):                                           # 3 Stufen: y3, y2, y1
        for w in (-1, 0, 1):
            ex, ez = x0 + sx * (2 + k) + sz * w, z0 + sz * (2 + k) + sx * w
            for y in range(1, 4 - k): put(ex, y, ez, "crimson_planks")
            put(ex, 4 - k, ez, "crimson_stairs@" + back)
            FACE[(ex, 4 - k, ez)] = back
    for w in (-1, 0, 1):                                            # Geländer an der Treppe offen
        put(x0 + sx * 2 + sz * w, 4, z0 + sz * 2 + sx * w, "air")
def gallows_at(x0, z0):
    gallows_xz(x0, z0)
GALLOWS = None
def find_gallows():
    best = None
    for (x, z) in cxs:
        if math.hypot(x - HX, z - HZ) < 26 or math.hypot(x - ENT[0], z - ENT[1]) < 12: continue
        ok = all(is_hof(xx, zz) and get(xx, 1, zz) == "air" for xx in range(x - 5, x + 6) for zz in range(z - 5, z + 6))
        if not ok: continue
        wall_d = min(math.hypot(x - a, z - b) for a in range(x - 9, x + 10) for b in range(z - 9, z + 10)
                     if not is_hof(a, b)) if True else 0
        sc = -abs(wall_d - 7.5) + 0.05 * math.hypot(x - HX, z - HZ)
        if best is None or sc > best[0]: best = (sc, x, z)
    return best[1], best[2]
GALLOWS = find_gallows()
gallows_xz(*GALLOWS)


# Plattform des Bergfrieds: Feuerschalen, Vorräte, Waffenständer, Banner an den Ecktürmchen
for (bx_, bz_) in ((-7, 0), (0, -7)):
    brazier(ACX + bx_, ACZ + bz_, "fire", base=ATOP)
for (bx_, bz_) in ((-7, 6), (-6, 7), (-7, 7)):
    put(ACX + bx_, ATOP + 1, ACZ + bz_, "barrel"); put(ACX + bx_, ATOP + 2, ACZ + bz_, "barrel") if bx_ == -7 and bz_ == 7 else None
for k in range(-3, 4, 2):
    put(ACX + k, ATOP + 1, ACZ + 7, "polished_blackstone_wall") if get(ACX + k, ATOP + 1, ACZ + 7) == "air" else None
for (tx_, tz_, f) in ((-AH + 1, -AH + 3, "south"), (AH - 2, -AH + 3, "south"), (-AH + 3, AH - 2, "east")):
    if get(ACX + tx_, ATOP + 3, ACZ + tz_) == "air": put(ACX + tx_, ATOP + 3, ACZ + tz_, "red_wall_banner@" + f)
for (cx2, cz2) in ((-4, -4), (4, -4), (-4, 4)):
    if get(ACX + cx2, ATOP + 1, ACZ + cz2) == "air": put(ACX + cx2, ATOP + 1, ACZ + cz2, rnd.choice(["skeleton_skull", "bone_block"]))

def holding_cage(wi, t, s):
    x0, z0 = wpos(wi, t, s); chk("käfig", x0, z0)
    for x in range(x0 - 2, x0 + 3):
        for z in range(z0 - 2, z0 + 3):
            edge = abs(x - x0) == 2 or abs(z - z0) == 2
            for y in range(1, 5):
                if edge: put(x, y, z, "iron_bars")
            put(x, 5, z, "polished_blackstone_slab")
            if not edge and rnd.random() < 0.4: put(x, 1, z, rnd.choice(["bone_block", "skeleton_skull", "soul_soil"]))
    for (cx_, cz_) in ((x0 - 2, z0 - 2), (x0 + 2, z0 - 2), (x0 - 2, z0 + 2), (x0 + 2, z0 + 2)):
        for y in range(1, 5): put(cx_, y, cz_, "polished_blackstone_bricks")
holding_cage(1, 27, 18)

def stocks(x, z, alongx=True):
    chk("pranger", x, z)
    a = (1, 0) if alongx else (0, 1)
    put(x - a[0], 1, z - a[1], "crimson_fence"); put(x + a[0], 1, z + a[1], "crimson_fence")
    for k in (-1, 0, 1): put(x + a[0] * k, 2, z + a[1] * k, "crimson_slab")
for t in (19, 23):
    sx_, sz_ = wpos(4, t, 15); stocks(sx_, sz_, alongx=False)

def crates(wi, t, s):
    x0, z0 = wpos(wi, t, s); chk("kisten", x0, z0)
    for dx in range(-1, 2):
        for dz in range(0, 2):
            put(x0 + dx, 1, z0 + dz, rnd.choice(["barrel", "crimson_planks", "barrel"]))
            if rnd.random() < 0.5: put(x0 + dx, 2, z0 + dz, rnd.choice(["barrel", "crimson_planks"]))
crates(0, 48, 15)
crates(1, 18, 15)

def forge(wi, t, s):
    x0, z0 = wpos(wi, t, s); chk("schmiede", x0, z0)
    put(x0, 1, z0, "anvil"); put(x0 + 1, 1, z0, "lava_cauldron"); put(x0 + 2, 1, z0, "blast_furnace")
    put(x0 - 1, 1, z0, "grindstone"); put(x0 - 2, 1, z0, "smithing_table")
    put(x0 + 3, 1, z0, "polished_blackstone_bricks"); put(x0 + 3, 2, z0, "polished_blackstone_bricks"); put(x0 + 3, 3, z0, "polished_blackstone_brick_slab")
forge(0, 21, 14)

def post(x, z, kind="chain"):
    chk("pfosten", x, z)
    for y in (1, 2, 3): put(x, y, z, "polished_basalt")
    put(x, 4, z, "polished_blackstone_wall")
    if kind == "lamp": put(x, 5, z, "soul_lantern")
    else:                                                       # Arm mit Kette, darunter ein Schädel
        if get(x + 1, 4, z) == "air":
            put(x + 1, 4, z, "polished_blackstone_brick_slab@top"); put(x + 1, 3, z, "iron_chain"); put(x + 1, 2, z, "iron_chain")
        put(x + 1, 1, z, rnd.choice(["skeleton_skull", "skeleton_skull"])) if get(x + 1, 1, z) == "air" else None
for t in (15, 21):
    px_, pz_ = wpos(2, t, 15); post(px_, pz_, "chain")
for (wi, t) in ((0, 30), (0, 46), (1, 24), (2, 25), (3, 15), (4, 28), (3, 28)):
    px_, pz_ = wpos(wi, t, 13.5); post(px_, pz_, "lamp")

def barricade(x, z, n, alongx=True):
    chk("barrikade", x, z)
    for k in range(n):
        bx_, bz_ = (x + k, z) if alongx else (x, z + k)
        put(bx_, 1, bz_, "crimson_fence"); put(bx_, 2, bz_, "crimson_fence" if k % 2 == 0 else "air")
bx0, bz0 = wpos(1, 33, 15); barricade(bx0 - 3, bz0, 4)

# Knochen, Schädel, Blut verstreut (nicht in der Kampfmitte und nicht am Schachtausgang)
for x, z in cxs:
    if math.hypot(x - CX_, z - CZ_) < 8 or cheb(x, z) < AH + 4 or abs(x - HX) <= 5 and abs(z - HZ) <= 5: continue
    if get(x, 1, z) != "air": continue
    r_ = rnd.random()
    if r_ < 0.012: put(x, 1, z, rnd.choice(["bone_block", "skeleton_skull", "skeleton_skull"]))
    elif r_ < 0.03: put(x, 0, z, "nether_wart_block")

# Hängende Käfige nur an geraden Mauern (N, O, W), Boden bündig
def cage(wi, t):
    def P(s, tt, y, n):
        x, z = wpos(wi, tt, s); put(x, y, z, n)
    for s in (12.6, 13.6, 14.6, 15.6): P(s, t, 17, "polished_blackstone_bricks")
    for y in range(13, 17): P(15.6, t, y, "iron_chain")
    for ds in (-1, 0, 1):
        for dt in (-1, 0, 1):
            edge = ds != 0 or dt != 0
            P(16.6 + ds, t + dt, 9, "polished_blackstone_slab@top")
            P(16.6 + ds, t + dt, 12, "polished_blackstone_slab")
            for y in (10, 11): P(16.6 + ds, t + dt, y, "iron_bars" if edge else "air")
    if rnd.random() < 0.7: P(16.6, t, 10, rnd.choice(["skeleton_skull", "skeleton_skull", "bone_block"]))
_boss_t = HX - V[0][0]
for wi, t in ((0, 24), (0, 52), (1, 22), (4, 17), (4, 40)):
    if wi == 0 and abs(t - _boss_t) < 8: continue
    cage(wi, t)

# ---------------------------------------------------------------- Räume in den Türmen füllen, Statuen auf Sockeln
SOCKETS = []        # (x, y, z, Blick, Ebene)
def pedestal(x, z, base, look, lvl, marker="chiseled_polished_blackstone"):
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(x + dx, base + 1, z + dz, "polished_blackstone_bricks")
            for y in range(base + 2, base + 6):
                if get(x + dx, y, z + dz) not in ("air",) and (dx or dz): put(x + dx, y, z + dz, "air")
    put(x, base + 2, z, marker)
    for y in range(base + 3, base + 7): put(x, y, z, "air")
    for (dx, dz) in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        if h3(x + dx, base, z + dz, 15) < 0.5: put(x + dx, base + 2, z + dz, "soul_lantern")
        else: put(x + dx, base + 2, z + dz, rnd.choice(["skeleton_skull", "skeleton_skull"]))
    SOCKETS.append(((x, base + 2, z), look, lvl))

def chest_ok(x, y, z, facing):
    """Truhe nur, wenn keine andere Truhe in der Nähe steht und davor Platz ist."""
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if get(x + dx, y, z + dz) == "chest": return False
    fx, fz = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[facing]
    return get(x + fx, y, z + fz) == "air" and get(x + fx, y + 1, z + fz) == "air"

def tower_room(tname, base, avoid, statue=None, chest=True, tables=2):
    """Rundraum einrichten: an der Wand Fässer, Regale, Truhe, Waffenständer, Banner; in der Mitte Tische mit Stühlen,
    Teppich, Hängelaternen. Treppenstufen und Türen bleiben frei. Optional Statue auf Sockel."""
    cx, cz, r, top = TOWERS[tname]
    rin = r - 2
    steps = STEPXZ.get(tname, set())
    def near_steps(x, z):
        return any((x + dx, z + dz) in steps for dx in (-1, 0, 1) for dz in (-1, 0, 1))
    def free(x, z, h=4):
        return all(get(x, y, z) == "air" for y in range(base + 1, base + 1 + h)) and solid(get(x, base, z)) \
            and "slab" not in get(x, base, z) and not near_steps(x, z)
    def ok(a, w=32):
        return all(abs(math.atan2(math.sin(a - b), math.cos(a - b))) > math.radians(w) for b in avoid)
    if statue is not None:
        best = None
        for k in range(36):
            a = k * math.pi / 18
            if not ok(a): continue
            px = int(math.floor(cx + math.cos(a) * (rin - 2.6))); pz = int(math.floor(cz + math.sin(a) * (rin - 2.6)))
            if not all(free(px + dx, pz + dz, 5) for dx in (-1, 0, 1) for dz in (-1, 0, 1)): continue
            sc = min(abs(math.atan2(math.sin(a - b), math.cos(a - b))) for b in avoid) if avoid else 1
            if best is None or sc > best[0]: best = (sc, a, px, pz)
        _, a, px, pz = best
        pedestal(px, pz, base, card(cx - px, cz - pz), statue)
        avoid = avoid + [a]
    placed_chest = False
    for k in range(56):                                         # an der Wand
        a = k * 2 * math.pi / 56
        if not ok(a): continue
        x = int(math.floor(cx + math.cos(a) * (rin - 0.6))); z = int(math.floor(cz + math.sin(a) * (rin - 0.6)))
        if not free(x, z): continue
        face = card(cx - x, cz - z)
        v = h3(x, base, z, 16)
        if chest and not placed_chest and v < 0.3 and chest_ok(x, base + 1, z, face):
            put(x, base + 1, z, "chest"); TAG[(x, base + 1, z)] = "truhe"; FACE[(x, base + 1, z)] = face; placed_chest = True
        elif v < 0.42: put(x, base + 1, z, "barrel"); put(x, base + 2, z, "barrel") if v < 0.33 else None
        elif v < 0.54: put(x, base + 1, z, "bookshelf"); put(x, base + 2, z, "bookshelf"); put(x, base + 3, z, "bookshelf") if v < 0.48 else None
        elif v < 0.62: put(x, base + 1, z, "polished_blackstone_wall"); put(x, base + 2, z, "iron_chain"); put(x, base + 3, z, "iron_chain")
        elif v < 0.7: put(x, base + 1, z, rnd.choice(["bone_block", "skeleton_skull", "soul_soil", "skeleton_skull"]))
        elif v < 0.8: put(x, base + 1, z, "crimson_fence"); put(x, base + 2, z, "crimson_slab")
        bx_, bz_ = {"east": (-1, 0), "west": (1, 0), "south": (0, -1), "north": (0, 1)}[face]
        if v > 0.85 and get(x, base + 4, z) == "air" and solid(get(x + bx_, base + 4, z + bz_)):
            put(x, base + 4, z, "red_wall_banner@" + face)
    if chest and not placed_chest:                              # Truhe sicher unterbringen
        for k in range(56):
            a = k * 2 * math.pi / 56
            x = int(math.floor(cx + math.cos(a) * (rin - 0.6))); z = int(math.floor(cz + math.sin(a) * (rin - 0.6)))
            face = card(cx - x, cz - z)
            if ok(a) and free(x, z) and chest_ok(x, base + 1, z, face):
                put(x, base + 1, z, "chest"); TAG[(x, base + 1, z)] = "truhe"; FACE[(x, base + 1, z)] = face; break
    done = 0                                                    # Tische mit Stühlen
    for k in range(24):
        if done >= tables: break
        a = k * 2 * math.pi / 24 + 0.13
        if not ok(a, 45): continue
        x = int(math.floor(cx + math.cos(a) * (rin * 0.5))); z = int(math.floor(cz + math.sin(a) * (rin * 0.5)))
        cells = [(x, z), (x + 1, z), (x - 1, z), (x + 2, z), (x, z - 1), (x, z + 1), (x + 1, z - 1), (x + 1, z + 1)]
        if not all(free(cx_, cz_, 3) for cx_, cz_ in cells): continue
        put(x, base + 1, z, "crimson_fence"); put(x, base + 2, z, "crimson_slab")
        put(x + 1, base + 1, z, "crimson_fence"); put(x + 1, base + 2, z, "crimson_slab")
        put(x, base + 1, z - 1, "crimson_stairs@south"); put(x + 1, base + 1, z + 1, "crimson_stairs@north")
        if h3(x, base, z, 18) < 0.5: put(x + 1, base + 3, z, "candle")
        done += 1
    for k in range(6):                                          # Hängelaternen
        a = k * math.pi / 3 + 0.3
        x = int(math.floor(cx + math.cos(a) * (rin * 0.55))); z = int(math.floor(cz + math.sin(a) * (rin * 0.55)))
        if get(x, base + 7, z) == "air" and solid(get(x, base + 8, z)):
            put(x, base + 7, z, "iron_chain"); put(x, base + 6, z, "soul_lantern")
        elif get(x, base + 7, z) == "air" and rnd.random() < 0.5: put(x, base + 7, z, "cobweb")
    for x in range(int(cx - 2), int(cx + 3)):                    # Teppich um die Säule
        for z in range(int(cz - 2), int(cz + 3)):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            if 1.0 <= d < 2.6 and free(x, z, 3) and h3(x, base, z, 19) < 0.85: put(x, base + 1, z, "red_carpet")

D_ = DOORANG
tower_room("E", 0, [D_[("E", 3, 1)], D_[("E", 4, 1)]], statue=0)
tower_room("E", 8, [D_[("E", 3, 2)], D_[("E", 4, 2)]])
tower_room("B", 0, [D_[("B", 0, 1)], D_[("B", 1, 1)]])
tower_room("B", 8, [D_[("B", 0, 2)], D_[("B", 1, 2)]], statue=1)
tower_room("B", 16, [D_[("B", 0, 3)], D_[("B", 1, 3)]], tables=3)
tower_room("C", 0, [D_[("C", 1, 1)], D_[("C", 2, 1)]])
tower_room("C", 8, [D_[("C", 1, 2)], D_[("C", 2, 2)]], tables=1)
tower_room("D", 0, [D_[("D", 3, 1)]], tables=1)
tower_room("D", 8, [D_[("D", 2, 2)]], tables=1)
# C oben (Ankunft der Treppe, Tür zum Wehrgang): Statue gegenüber der Tür
cxC, czC, rC, _ = TOWERS["C"]
aC = D_[("C", 1, 3)] + math.pi
pxC = int(math.floor(cxC + math.cos(aC) * (rC - 2 - 2.6))); pzC = int(math.floor(czC + math.sin(aC) * (rC - 2 - 2.6)))
pedestal(pxC, pzC, 16, card(cxC - pxC, czC - pzC), 2)
tower_room("C", 16, [D_[("C", 1, 3)], aC], tables=1)
# Kerkersaal N (Ebene 2) an der Außenmauer, Blick zum Gang
kx, kz = wpos(0, 43.5, 3.5)
pedestal(kx, kz, 8, inward(0), 1)
# Wehrgang N vor dem Bergfried, außen an der Brüstung
nx_, nz_ = wpos(0, 30.5, 3.5)
pedestal(nx_, nz_, 16, inward(0), 2)

# ---------------------------------------------------------------- Ketten: bis zur Decke verlängern oder entfernen
for x in range(NX):
    for z in range(NZ):
        for y in range(-4, 40):
            if get(x, y, z) != "iron_chain" or get(x, y + 1, z) not in ("air", "cobweb"): continue
            top = None
            for k in range(1, 6):
                n = get(x, y + k, z)
                if n in ("air", "cobweb"): continue
                if solid(n): top = y + k
                break
            if top is not None:
                for yy in range(y + 1, top): put(x, yy, z, "iron_chain")
            else:                                                 # nichts darüber: Kette (und Laterne) weg
                yy = y
                while get(x, yy, z) == "iron_chain": put(x, yy, z, "air"); yy -= 1
                if get(x, yy, z) == "soul_lantern": put(x, yy, z, "air")

# ---------------------------------------------------------------- Graben
built = np.zeros((NX, NZ), bool)
for x in range(NX):
    for z in range(NZ):
        col = G[x, Y0 + 1:Y0 + 30, z]
        built[x, z] = INSIDE[x, z] or (col != 0).any()
dist = np.full((NX, NZ), 999, int); q = deque()
for x in range(NX):
    for z in range(NZ):
        if built[x, z]: dist[x, z] = 0; q.append((x, z))
while q:
    x, z = q.popleft()
    for ddx, ddz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
        a, b = x + ddx, z + ddz
        if 0 <= a < NX and 0 <= b < NZ and dist[a, b] > dist[x, z] + 1:
            dist[a, b] = dist[x, z] + 1; q.append((a, b))
for x in range(NX):
    for z in range(NZ):
        d = dist[x, z]
        if 1 <= d <= 3: put(x, 0, z, rnd.choice(["blackstone", "blackstone", "cobbled_deepslate"]))
        elif 4 <= d <= 10:
            put(x, 0, z, "air"); put(x, -1, z, "lava"); put(x, -2, z, "lava"); put(x, -3, z, "magma_block")
        elif d == 11:
            put(x, 0, z, "polished_blackstone_bricks"); put(x, 1, z, "polished_blackstone_brick_slab") if h3(x, 0, z, 17) < 0.7 else None

# ---------------------------------------------------------------- Brücke: Zugbrücke, Steindamm, Brückenkopf
BR_T0, BR_T1 = GATE_T0 - 1, GATE_T1 + 1          # Damm 7 breit
for x in range(NX):
    for z in range(NZ):
        s, t = S[4, x, z], T[4, x, z]
        ti = int(math.floor(t))
        if -15 <= s < -7 and GATE_T0 <= t < GATE_T1:                           # Zugbrücke (Karmesin, Randbalken)
            put(x, 0, z, "stripped_crimson_stem@x" if ti in (GATE_T0, GATE_T1 - 1) else "crimson_planks")
            put(x, -1, z, "crimson_slab@top")
            for y in range(1, 4): put(x, y, z, "air")
        elif -30 <= s < -15 and BR_T0 <= t < BR_T1:                            # Steindamm
            put(x, 0, z, "polished_blackstone_bricks" if ti not in (BR_T0, BR_T1 - 1) else "deepslate_tiles")
            put(x, -1, z, "polished_blackstone_bricks")
            for y in range(1, 4): put(x, y, z, "air")
            if ti in (BR_T0, BR_T1 - 1):
                put(x, 1, z, "polished_blackstone_wall")
                if int(-s) % 4 == 0: put(x, 2, z, "polished_blackstone_wall"); put(x, 3, z, "soul_lantern")
            if int(-s) % 6 == 0 and ti in (BR_T0, BR_T0 + 1, BR_T1 - 2, BR_T1 - 1):   # Pfeiler in die Lava
                for y in range(-5, -1): put(x, y, z, "blackstone")
        elif -38 <= s < -30 and BR_T0 - 7 <= t < BR_T1 + 7:                    # Brückenkopf (Platz)
            put(x, 0, z, rnd.choice(["polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks"]))
            for y in range(-3, 0): put(x, y, z, rnd.choice(["blackstone", "netherrack"]))
            for y in range(1, 6): put(x, y, z, "air")
# Obelisken mit Feuer am Brückenkopf
for tt in (BR_T0 - 4, BR_T1 + 3):
    ox, oz = wpos(4, tt + 0.5, -33.5)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1): put(ox + dx, 1, oz + dz, "polished_blackstone_bricks")
    for y in range(2, 9): put(ox, y, oz, "deepslate_tiles" if y % 3 else "chiseled_polished_blackstone")
    put(ox, 9, oz, "netherrack"); put(ox, 10, oz, "fire")
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): put(ox + dx, 2, oz + dz, "polished_blackstone_brick_slab")
# Wachhäuschen am Brückenkopf (Tür = Ankunft für /fr nether tp)
hx0, hz0 = wpos(4, BR_T1 + 3.5, -37.5)
DOOR = None
for x in range(hx0 - 2, hx0 + 3):
    for z in range(hz0 - 2, hz0 + 3):
        edge = abs(x - hx0) == 2 or abs(z - hz0) == 2
        put(x, 0, z, "polished_blackstone")
        for y in range(1, 5): put(x, y, z, ("polished_blackstone_bricks" if (abs(x - hx0) + abs(z - hz0)) != 4 else "polished_basalt") if edge else "air")
        put(x, 5, z, "polished_blackstone_brick_slab")
put(hx0, 3, hz0 - 2, "iron_bars"); put(hx0, 3, hz0 + 2, "iron_bars")
dx_out, dz_out = -NORMS[4][0], -NORMS[4][1]
dxi, dzi = int(round(dx_out)), int(round(dz_out))
put(hx0 + dxi * 2, 1, hz0 + dzi * 2, "crimson_door@lower"); put(hx0 + dxi * 2, 2, hz0 + dzi * 2, "crimson_door@upper")
DOOR = (hx0 + dxi * 2, hz0 + dzi * 2)
put(hx0 + 1, 1, hz0 + 1, "barrel"); put(hx0 - 1, 1, hz0 - 1, "crimson_slab"); put(hx0, 4, hz0, "soul_lantern")

FOOT = (dist <= 11)
for x in range(NX):
    for z in range(NZ):
        if -40 <= S[4, x, z] < -5 and BR_T0 - 9 <= T[4, x, z] < BR_T1 + 9: FOOT[x, z] = True

START = None
for x in range(NX):
    for z in range(NZ):
        if -36 <= S[4, x, z] < -35 and 27 <= T[4, x, z] < 28: START = (x, 1, z)

if __name__ == "__main__":
    print("Warnungen:", WARN)
    print("Blöcke:", len(PAL), "Start", START, "Hof-Mitte", CX_, CZ_, "Behemoth", HX, HZ, "Sockel", len(SOCKETS))
    np.save("grid.npy", G)
    import json
    json.dump({"pal": PAL, "tags": {f"{k[0]},{k[1]},{k[2]}": v for k, v in TAG.items()}, "y0": Y0,
               "start": START, "hof": [CX_, CZ_], "towers": {k: list(map(float, v)) for k, v in TOWERS.items()},
               "A": [ACX, ACZ]},
              open("meta.json", "w"))
