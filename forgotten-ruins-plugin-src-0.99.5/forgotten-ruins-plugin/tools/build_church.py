"""Kirchenruine fuer das Paper-Plugin (nur Vanilla-Bloecke).

Aufruf:  python tools/build_church.py      (aus dem Projektordner)

Schreibt die Struktur, Weltgenerierung und Beute ins mitgebrachte Datapack (src/main/resources/datapack)
und die wichtigen Punkte (Herz, Sockel, Kerzen, Truhen, Glocke) nach src/main/resources/layouts/church.json.
Das Plugin findet eine generierte Kirche ueber die Struktur, erkennt ihre Drehung am Herz
(verstaerkter Tiefenschiefer unter dem Halleneingang der Katakomben) und rechnet alle Punkte in Weltkoordinaten um.

Erdgeschoss hell (Sandstein, Kalzit, Ziegeldach wie in der allerersten Kirche) mit bunten Fenstern,
Gruft (UG1) und Katakomben (UG2) dunkel, breite Wendeltreppe mit Seelenfackeln.
Katakomben gespiegelt: die grosse Halle mit den Statuen liegt im Norden, am anderen Ende als der Treppenausgang.
Die Statuen stehen mit dem Ruecken zur kurzen Nordwand. Die engen Gaenge liegen im Sueden beim Treppenausgang.
"""
import json, os, random, shutil, math
import nbtlib
from nbtlib import tag

random.seed(1410)
NS, NAME = "forgotten_ruins", "ruined_chapel"
DATA_VERSION = 3465       # 1.20.1 -> neuere Versionen aktualisieren die Bloecke automatisch
G, F1, F2 = 19, 10, 1     # EG-Boden, Boden UG1, Boden UG2
OFF = 5
grid = {}
NONSOLID = {"air", "vine", "cobweb", "moss_carpet", "candle", "black_candle", "grass", "fern", "water", "chain",
            "soul_lantern", "lantern", "skeleton_skull", "dead_bush", "red_carpet", "iron_bars"}

def P(x, y, z, name, props=None, nbt=None):
    grid[(x + OFF, y, z + OFF)] = ((name if ":" in name else "minecraft:" + name), dict(props or {}), nbt)
def Pget(x, y, z): return grid.get((x + OFF, y, z + OFF))
def Prm(x, y, z): grid.pop((x + OFF, y, z + OFF), None)
def g(x, y, z, name, props=None, nbt=None): P(x, y + G, z, name, props, nbt)
def gget(x, y, z): return Pget(x, y + G, z)
def grm(x, y, z): Prm(x, y + G, z)
def is_air(b): return b is not None and b[0] == "minecraft:air"
def solid(b): return b is not None and b[0].split(":")[1] not in NONSOLID and not b[0].endswith("_leaves")

def st(facing, half="bottom"): return {"facing": facing, "half": half, "shape": "straight", "waterlogged": "false"}
SLAB_T = {"type": "top", "waterlogged": "false"}
SLAB_B = {"type": "bottom", "waterlogged": "false"}
LEAF = {"persistent": "true", "distance": "7", "waterlogged": "false"}
WALLP = {"up": "true", "north": "none", "south": "none", "east": "none", "west": "none", "waterlogged": "false"}
def candle(n=None, black=True):
    return ("black_candle" if black else "candle"), {"candles": str(n or random.randint(1, 4)), "lit": "false", "waterlogged": "false"}
def skull(): return "skeleton_skull", {"powered": "false", "rotation": str(random.randint(0, 15))}
def chest(table, facing="north"):
    return ("chest", {"facing": facing, "type": "single", "waterlogged": "false"},
            {"id": "minecraft:chest", "LootTable": f"{NS}:chests/{table}"})

def pick(table):
    r, acc = random.random(), 0
    for name, w in table:
        acc += w
        if r < acc: return name
    return table[-1][0]
def wallstone():   # Mauern oben: hell wie in der allerersten Kirche (Sandstein-Putz, Kalzit, ein paar Ziegel)
    return pick([("smooth_sandstone", .50), ("white_terracotta", .22), ("calcite", .16), ("bricks", .12)])
def trim(): return pick([("cut_sandstone", .75), ("chiseled_sandstone", .10), ("smooth_sandstone", .15)])
def roof_tile(): return pick([("brick_stairs", .6), ("granite_stairs", .25), ("mud_brick_stairs", .15)])
def roof_block(): return pick([("bricks", .5), ("granite", .25), ("mud_bricks", .25)])
def cellar_stone(y):
    if y <= 9:
        return pick([("deepslate_bricks", .3), ("cobbled_deepslate", .25), ("deepslate_tiles", .15),
                     ("tuff", .15), ("cracked_deepslate_bricks", .1), ("blackstone", .05)])
    return pick([("stone_bricks", .35), ("cobblestone", .2), ("mossy_stone_bricks", .15), ("cracked_stone_bricks", .12),
                 ("andesite", .1), ("tuff", .08)])
def niche_content():
    r = random.random()
    if r < .30: return skull()
    if r < .52: return "bone_block", {"axis": random.choice("xz")}
    if r < .65: return candle()
    if r < .85: return "cobweb", {}
    return "air", {}
def carve(x0, x1, z0, z1, y0, y1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                P(x, y, z, "air")

W, L, WALL_TOP = 17, 29, 12
TX0, TZ0, TS = 17, 18, 7
AP_CX, AP_CZ, AP_R = 8, 28, 6
def in_apse(x, z, r=AP_R + .5): return z >= AP_CZ and math.hypot(x - AP_CX, z - AP_CZ) <= r

# ======================================================================= SCHALE
for x in range(-2, 27):
    for z in range(-5, 37):        # nach Norden bis z=-5: dort liegt die Statuenkammer
        for y in range(0, F1):
            P(x, y, z, cellar_stone(y))
for x in range(-1, 18):
    for z in range(-1, 36):
        if z <= L or in_apse(x, z, AP_R + 1.5):
            for y in range(F1, G):
                P(x, y, z, cellar_stone(y))
for x in range(TX0 - 1, TX0 + TS + 1):
    for z in range(TZ0 - 1, TZ0 + TS + 1):
        for y in range(F1, G):
            P(x, y, z, cellar_stone(y))

# ======================================================================= UG1: GRUFT
for x in range(2, 15):
    for z in range(2, 28):
        P(x, F1, z, pick([("polished_andesite", .25), ("stone_bricks", .35), ("cracked_stone_bricks", .2), ("mossy_stone_bricks", .2)]))
        for y in range(F1 + 1, G):
            P(x, y, z, "air")
for x in range(2, 15):          # Gruftkapelle unter der Apsis
    for z in range(28, 34):
        if in_apse(x, z, AP_R - .5):
            P(x, F1, z, "polished_deepslate")
            for y in range(F1 + 1, F1 + 7):
                P(x, y, z, "air")
# Saeulen + Gewoelbe
for px in (5, 11):
    for pz in (5, 9, 13, 17, 21, 25):
        for y in range(F1 + 1, G):
            P(px, y, pz, "chiseled_deepslate" if y in (F1 + 1, G - 1) else "deepslate_bricks")
        for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
            P(px + dx, G - 1, pz + dz, "deepslate_brick_stairs", st(f, "top"))
            P(px + dx, G - 2, pz + dz, "deepslate_brick_slab", SLAB_T) if random.random() < .3 else None
# Nischen in zwei Reihen
for z in range(3, 27, 2):
    for wx in (1, 15):
        for y in (F1 + 2, F1 + 3, F1 + 5, F1 + 6):
            n, p = niche_content(); P(wx, y, z, n, p)
        P(wx, F1 + 4, z, "stone_brick_slab", SLAB_T)
# Sarkophage
for z in (3, 7, 11, 15, 19, 23):
    for sx in (3, 13):
        broken = random.random() < .4
        for dz in (0, 1):
            P(sx, F1 + 1, z + dz, "polished_deepslate")
            P(sx, F1 + 2, z + dz, "bone_block" if broken and dz else "polished_deepslate_slab",
              {"axis": "z"} if broken and dz else SLAB_B)
        if random.random() < .5:
            P(sx, F1 + 3, z, *candle())
# Grab unter der Apsis + Truhe
for x in (7, 8, 9):
    for z in (30, 31):
        P(x, F1 + 1, z, "polished_blackstone_bricks")
        P(x, F1 + 2, z, "polished_blackstone_brick_slab", SLAB_B)
P(8, F1 + 3, 30, *skull())
for (cx, cz) in ((6, 29), (10, 29), (6, 32), (10, 32)):
    P(cx, F1 + 1, cz, *candle(3))
for (lx, lz) in ((5, 30), (11, 30)):
    P(lx, F1 + 6, lz, "soul_lantern", {"hanging": "true", "waterlogged": "false"})
# Schutt unter dem Loch im Kirchenboden
for x in range(4, 13):
    for z in range(10, 19):
        h = max(0, int(4.4 - math.hypot(x - 8, z - 14) + random.random()))
        for y in range(F1 + 1, F1 + 1 + h):
            P(x, y, z, random.choice(["cobblestone", "gravel", "cobbled_deepslate", "stone_bricks", "stripped_dark_oak_log", "tuff"]))
        if h and random.random() < .4:
            P(x, F1 + 1 + h, z, roof_tile(), st(random.choice(["north", "south", "east", "west"])))
for _ in range(110):
    x, z, y = random.randint(2, 14), random.randint(2, 27), random.randint(F1 + 2, G - 1)
    if is_air(Pget(x, y, z)) and (solid(Pget(x, y + 1, z)) or random.random() < .25):
        P(x, y, z, "cobweb")
for _ in range(60):
    x, z = random.randint(2, 14), random.randint(2, 27)
    if is_air(Pget(x, F1 + 1, z)):
        P(x, F1 + 1, z, "moss_carpet")

# ======================================================================= UG2: KATAKOMBEN
# Gespiegeltes altes Layout: oben (Norden) die grosse Halle mit den Statuen, unten (Sueden) die engen Gaenge,
# Beinhaus, Zellen und die ausgetrocknete Gruft. Dort kommt der Spieler aus der Wendeltreppe (Vorkammer im Osten).
Y0 = F2 + 1   # erste Luftschicht
def Z(z): return 33 - z            # alte Bauplan-z (enge Gaenge lagen im Norden) -> neue z (jetzt im Sueden)
FLIP = {"north": "south", "south": "north", "east": "east", "west": "west"}
# Hauptgang Nord-Sued mit Tonnengewoelbe (z 15..31)
carve(7, 9, Z(18), Z(2), Y0, Y0 + 3)
for z in range(Z(18), Z(2) + 1):
    P(8, Y0 + 4, z, "air")
    P(7, Y0 + 4, z, "deepslate_brick_stairs", st("west", "top"))
    P(9, Y0 + 4, z, "deepslate_brick_stairs", st("east", "top"))
# Quergaenge (2 breit) mit zweistoeckigen Grabnischen
for (z0, z1) in ((Z(14), Z(13)), (Z(7), Z(6))):
    carve(1, 15, z0, z1, Y0, Y0 + 2)
    for x in range(1, 16, 2):
        if 6 <= x <= 10: continue
        for wz in (z0 - 1, z1 + 1):
            for y in (Y0, Y0 + 2):
                n, p = niche_content(); P(x, y, wz, n, p)
# Einsturz am Westende des hallennahen Quergangs
for x in (1, 2, 3):
    for z in (Z(14), Z(13)):
        for y in range(Y0, Y0 + 3 - (x == 3)):
            P(x, y, z, random.choice(["gravel", "cobbled_deepslate", "tuff", "cobblestone"]))
# Beinhaus
carve(1, 5, Z(11), Z(9), Y0, Y0 + 3)
P(3, Y0, Z(8), "air"); P(3, Y0 + 1, Z(8), "air")
for z in range(Z(11), Z(9) + 1):
    for y in range(Y0, Y0 + 4):
        P(0, y, z, *(("bone_block", {"axis": "y"}) if (y + z) % 2 else skull()))
for x in range(1, 6):
    for y in range(Y0, Y0 + 4):
        P(x, y, Z(12), *(("bone_block", {"axis": "z"}) if (x + y) % 2 else skull()))
P(3, Y0, Z(11), *candle(3))
# Gefangenenzellen
carve(11, 15, Z(11), Z(9), Y0, Y0 + 2)
for x in (11, 12, 13, 14, 15):
    for y in range(Y0, Y0 + 3):
        if not (x == 14 and y < Y0 + 2):        # eine Tuer ist aufgebrochen
            P(x, y, Z(12), "iron_bars", {"north": "false", "south": "false", "east": "true", "west": "true", "waterlogged": "false"})
        else:
            P(x, y, Z(12), "air")
for y in range(Y0, Y0 + 3):
    for z in (Z(11), Z(10), Z(9)):
        P(13, y, z, "stone_bricks")
P(12, Y0, Z(9), *skull()); P(15, Y0, Z(10), "bone_block", {"axis": "x"})
for x in (11, 15):
    P(x, Y0 + 2, Z(9), "chain", {"axis": "y", "waterlogged": "false"})
# Ausgetrocknete Gruft am Suedende (frueher geflutet: Schlamm, Moos, keine Fluessigkeiten)
carve(11, 15, Z(4), Z(1), Y0, Y0 + 3)
for x in range(11, 16):
    for z in range(Z(4), Z(1) + 1):
        P(x, F2, z, random.choice(["mud", "packed_mud", "mud", "moss_block"]))
        if random.random() < .3:
            P(x, Y0, z, "moss_carpet")
P(13, Y0, Z(5), "cobbled_deepslate"); P(13, Y0 + 1, Z(5), "air"); P(13, Y0 + 2, Z(5), "air")
P(12, Y0, Z(2), "polished_deepslate"); P(12, Y0 + 1, Z(2), "polished_deepslate_slab", SLAB_B)

# ---- Grosse Halle im Norden mit den zwei Sockeln (z -1..14, Nordwand bei z=-2 ist die kurze Wand)
HX0, HX1, HZ0, HZ1, HTOP = 2, 15, -1, 14, F1 - 2
carve(HX0, HX1, HZ0, HZ1, Y0, HTOP)
for x in range(HX0, HX1 + 1):
    for z in range(HZ0, HZ1 + 1):
        P(x, F2, z, pick([("deepslate_tiles", .5), ("cracked_deepslate_tiles", .25), ("polished_deepslate", .25)]))
for px in (HX0 + 1, HX1 - 1):
    for pz in (6, 10):
        for y in range(Y0, HTOP + 1):
            P(px, y, pz, "chiseled_deepslate" if y in (Y0, HTOP) else "polished_deepslate")
        for dz, f in ((1, "north"), (-1, "south")):
            P(px, HTOP, pz + dz, "deepslate_brick_stairs", st(f, "top"))
for x in range(HX0, HX1 + 1):                                  # Gewoelbeansatz an der Nordwand
    P(x, HTOP, HZ0, "deepslate_brick_stairs", st("south", "top"))
# Weg aus Schwarzsteinziegeln: vom Treppenausgang durch den suedlichen Quergang und den Hauptgang bis vor die Statuen
for x in range(8, 18):
    P(x, F2, Z(7), "polished_blackstone_bricks")
for z in range(1, Z(7) + 1):
    P(8, F2, z, "polished_blackstone_bricks")
# Statuen mit dem Ruecken zur Nordwand, Blick nach Sueden zum Halleneingang.
# Index 0 = Engel (vom Eingang aus links = Westen), Index 1 = Teufel (rechts = Osten).
SOCKETS = [(4, 2), (12, 2)]
SOCKET_FACING = (0, 1)
HEART = (8, 0, 14)     # Herz der Kirche: verstaerkter Tiefenschiefer unter dem Halleneingang, mitten in den Katakomben
P(HEART[0], HEART[1], HEART[2], "reinforced_deepslate")
SOCKET_CANDLES = []
for (sx, sz) in SOCKETS:
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            P(sx + dx, Y0, sz + dz, "polished_blackstone_bricks")
            P(sx + dx, F2, sz + dz, "polished_blackstone")
    P(sx, Y0 + 1, sz, "chiseled_polished_blackstone")       # Sockel: hierauf steht die Statue
    for dx, dz, f in ((0, -1, "south"), (0, 1, "north"), (-1, 0, "east"), (1, 0, "west")):
        P(sx + dx, Y0 + 1, sz + dz, "polished_blackstone_brick_stairs", st(f))
    for dx in (-1, 1):
        for dz in (-1, 1):
            P(sx + dx, Y0 + 1, sz + dz, "candle", {"candles": "4", "lit": "true", "waterlogged": "false"})
            SOCKET_CANDLES.append((sx + dx, Y0 + 1, sz + dz))
            for y in range(Y0 + 4, HTOP + 1):
                P(sx + dx * 2, y, sz + dz * 2, "chain", {"axis": "y", "waterlogged": "false"})
    P(sx, HTOP, sz, "soul_lantern", {"hanging": "true", "waterlogged": "false"})
    for dx, dz in ((-2, 0), (2, 0), (0, -2), (0, 2)):                 # Kerzenkreis auf dem Boden
        P(sx + dx, Y0, sz + dz, "black_candle", {"candles": "3", "lit": "true", "waterlogged": "false"})
        SOCKET_CANDLES.append((sx + dx, Y0, sz + dz))
# Kaputtes Netherportal an der Nordwand, zwischen und hinter den Statuen
PZ = HZ0
for x in range(6, 11):
    for y in range(F2, Y0 + 5):
        edge = x in (6, 10) or y in (F2, Y0 + 4)
        P(x, y, PZ, ("crying_obsidian" if random.random() < .3 else "obsidian") if edge else "air")
for (x, y) in ((10, Y0 + 4), (9, Y0 + 4), (6, Y0 + 2)):              # herausgebrochene Stuecke
    P(x, y, PZ, "air")
P(6, Y0, PZ + 2, "obsidian"); P(10, Y0, PZ + 3, "crying_obsidian")    # Bruchstuecke am Boden
TREASURE = (8, Y0, PZ + 1)                                           # die gute Truhe, vor dem Portal
# Alter Altar an der Suedwand der Halle, oestlich vom Eingang + Truhe dahinter
for x in range(11, 15):
    P(x, Y0, 13, "polished_blackstone_bricks")
for x in (11, 14):
    P(x, Y0 + 1, 13, *candle(3))
P(12, Y0 + 1, 13, *skull()); P(13, Y0 + 1, 13, *skull())
for _ in range(25):
    x, z = random.randint(HX0, HX1), random.randint(HZ0, HZ1)
    top = random.randint(Y0 + 3, HTOP - 1)
    if all(is_air(Pget(x, y, z)) for y in range(top, HTOP + 1)):
        for y in range(top, HTOP + 1):
            P(x, y, z, "chain", {"axis": "y", "waterlogged": "false"})
# Vorkammer unter dem Turm + Verbindung zum suedlichen Quergang
carve(18, 24, 25, 31, Y0, Y0 + 4)
for (px, pz) in ((19, 27), (23, 27), (19, 30), (23, 30)):
    for y in range(Y0, Y0 + 5):
        P(px, y, pz, "deepslate_bricks")
carve(16, 17, Z(7), Z(6), Y0, Y0 + 2)            # Vorkammer -> suedlicher Quergang
for _ in range(14):
    x, z = random.randint(18, 24), random.randint(25, 31)
    if is_air(Pget(x, Y0, z)):
        P(x, Y0, z, random.choice(["bone_block", "moss_carpet", "cobweb", "gravel"]), {"axis": "y"} if False else None)
for k, v in list(grid.items()):
    if v[0] == "minecraft:bone_block" and not v[1]:
        grid[k] = (v[0], {"axis": "y"}, None)
# Spinnweben UG2
for _ in range(120):
    x, z, y = random.randint(0, 24), random.randint(0, 34), random.randint(Y0, HTOP)
    if is_air(Pget(x, y, z)) and solid(Pget(x, y + 1, z)) and random.random() < .7:
        P(x, y, z, "cobweb")

# ======================================================================= ERDGESCHOSS
for x in range(-1, W + 1):
    for z in range(-1, L + 1):
        edge = x in (-1, W) or z in (-1, L)
        g(x, 0, z, "deepslate_bricks" if edge else pick([("cobblestone", .2), ("mossy_cobblestone", .2), ("stone_bricks", .2),
                                                         ("cracked_stone_bricks", .15), ("moss_block", .1), ("tuff", .15)]))
for x in range(5, 12):
    g(x, 0, -2, "deepslate_brick_stairs", st("south"))
for x in range(1, W - 1):
    for z in range(1, L - 1):
        for y in range(1, 22):
            g(x, y, z, "air")
for y in range(1, WALL_TOP + 1):
    for z in range(0, L):
        g(0, y, z, wallstone()); g(W - 1, y, z, wallstone())
    for x in range(0, W):
        g(x, y, 1, wallstone()); g(x, y, L - 1, wallstone())
# Fassade
for x in range(0, W):
    g(x, 1, 0, trim()); g(x, WALL_TOP, 0, trim())
    if x not in (0, 4, 12, 16):
        g(x, WALL_TOP - 1, 0, "smooth_sandstone_slab", SLAB_T)
for px in (0, 4, 12, 16):
    for y in range(2, WALL_TOP):
        g(px, y, 0, "chiseled_sandstone" if y in (2, WALL_TOP - 1) else trim())
for x in range(0, W):
    if x not in (0, 4, 12, 16):
        for y in range(2, WALL_TOP - 1):
            g(x, y, 0, "air")
for x in range(6, 11):
    for y in range(1, 6):
        g(x, y, 0, "air"); g(x, y, 1, "air")
for x in range(7, 10):
    g(x, 6, 0, "air"); g(x, 6, 1, "air")
g(8, 7, 0, "air"); g(8, 7, 1, "air")
g(6, 6, 1, "sandstone_stairs", st("east", "top")); g(10, 6, 1, "sandstone_stairs", st("west", "top"))
g(7, 7, 1, "sandstone_stairs", st("east", "top")); g(9, 7, 1, "sandstone_stairs", st("west", "top"))
for x in (5, 11):
    for y in range(1, 9):
        g(x, y, 0, trim())
g(6, 1, 1, "dark_oak_door", {"facing": "south", "half": "lower", "hinge": "left", "open": "true", "powered": "false"})
g(6, 2, 1, "dark_oak_door", {"facing": "south", "half": "upper", "hinge": "left", "open": "true", "powered": "false"})
for nx in (2, 14):
    for y in (3, 4, 5, 6):
        g(nx, y, 1, "air")
    g(nx, 4, 1, *skull()) if nx == 2 else None
    g(nx, 7, 1, "smooth_sandstone_slab", SLAB_T)
    for y in (9, 10):
        g(nx, y, 0, "air"); g(nx, y, 1, "air")
# Seitenfenster mit Resten von schwarzem Glas
PANE_NS = {"north": "true", "south": "true", "east": "false", "west": "false", "waterlogged": "false"}
GLASS = ["red", "blue", "yellow", "purple", "light_blue", "orange", "lime", "magenta", "cyan"]
for wz in (4, 8, 12, 16, 20, 24):
    for wx in (0, W - 1):
        if wx == W - 1 and wz in (20, 24): continue
        a, b = random.sample(GLASS, 2)
        for y in range(4, 10):
            if random.random() < .15: g(wx, y, wz, "air")                    # zerbrochen
            else: g(wx, y, wz, f"{a if (y + wz) % 3 else b}_stained_glass_pane", PANE_NS)
        g(wx, 10, wz, "chiseled_stone_bricks")
# Giebel + Dach
RIDGE_K = 9
for k in range(0, RIDGE_K + 1):
    y = WALL_TOP + k
    lx, rx = k - 1, W - k
    if k >= 1:
        for x in range(k, W - k):
            g(x, y, 1, wallstone()); g(x, y, L - 1, wallstone())
            g(x, y, 0, trim() if x in (k, W - 1 - k) else wallstone())
    for z in range(-1, L + 1):
        if k < RIDGE_K:
            g(lx, y, z, roof_tile(), st("east")); g(rx, y, z, roof_tile(), st("west"))
        else:
            g(8, y, z, "mud_bricks")
for (x, y) in ((8, 14), (7, 15), (8, 15), (9, 15), (8, 16)):
    g(x, y, 0, "air"); g(x, y, 1, "air")
for (x, y, c) in ((8, 14, "red"), (7, 15, "blue"), (8, 15, "yellow"), (9, 15, "blue"), (8, 16, "red")):   # Rosette
    g(x, y, 1, f"{c}_stained_glass")
for y in (22, 23): g(8, y, 2, trim())
g(8, 24, 2, "mud_brick_wall", WALLP)
# Apsis
for x in range(AP_CX - AP_R - 1, AP_CX + AP_R + 2):
    for z in range(AP_CZ + 1, AP_CZ + AP_R + 2):
        d = math.hypot(x - AP_CX, z - AP_CZ)
        if d <= AP_R + .5:
            g(x, 0, z, pick([("deepslate_tiles", .5), ("polished_deepslate", .3), ("cracked_deepslate_tiles", .2)]))
            for y in range(1, 11):
                g(x, y, z, wallstone() if d >= AP_R - .5 else "air")
        for j in range(0, 6):
            if d <= AP_R + .7 - 1.25 * j:
                g(x, 11 + j, z, roof_block())
for ang in (30, 60, 90, 120, 150):
    wx = round(AP_CX + AP_R * math.cos(math.radians(ang))); wz = round(AP_CZ + AP_R * math.sin(math.radians(ang)))
    a, b = random.sample(GLASS, 2)
    for y in range(4, 8): g(wx, y, wz, f"{a if y % 2 else b}_stained_glass" if random.random() > .12 else "air")
for x in range(3, 14):
    for y in range(1, 9): g(x, y, L - 1, "air")
for x in range(4, 13): g(x, 9, L - 1, "air")
for x in range(5, 12): g(x, 10, L - 1, "air")
for x in (7, 8, 9): g(x, 1, 31, "polished_blackstone_bricks")
g(7, 2, 31, *candle(3)); g(9, 2, 31, *candle(2)); g(8, 2, 31, *skull())
# Arkaden
for ax in (4, 12):
    for z in range(5, 26):
        g(ax, 11, z, wallstone())
    for pz in (5, 9, 13, 17, 21, 25):
        broken = (ax, pz) in ((12, 13), (4, 17), (12, 21))
        top = random.randint(3, 6) if broken else 10
        for y in range(1, top + 1):
            g(ax, y, pz, "chiseled_sandstone" if y in (1, 10) else trim())
        if not broken:
            for dz, f in ((1, "north"), (-1, "south")):
                if 5 <= pz + dz <= 25:
                    g(ax, 10, pz + dz, "sandstone_stairs", st(f, "top"))
        else:
            for z in range(pz - 1, pz + 2): grm(ax, 11, z)
            g(ax + (1 if ax == 4 else -1), 1, pz + 1, trim())
# Baenke + zerfetzter roter Laeufer
for z in range(5, 24, 2):
    for x in (5, 6, 7, 9, 10, 11):
        r = random.random()
        if r < .6: g(x, 1, z, "dark_oak_stairs", st("north"))
        elif r < .75: g(x, 1, z, "dark_oak_slab", SLAB_B)
for z in range(3, 27):
    if random.random() < .55 and is_air(gget(8, 1, z)):
        g(8, 1, z, "red_carpet")
# Verfall
for z in range(9, 20):
    for k in range(1, RIDGE_K + 1):
        y = WALL_TOP + k
        if (k >= 3 and 10 <= z <= 18) or random.random() < .25: grm(W - k, y, z)
        if k >= 6 and 12 <= z <= 16 and random.random() < .7: grm(k - 1, y, z)
    if z % 2 == 0:
        for x in range(1, W - 1):
            if random.random() < .6: g(x, WALL_TOP + 1, z, "stripped_dark_oak_log", {"axis": "x"})
for z in range(10, 18): grm(8, WALL_TOP + RIDGE_K, z)
for z in range(10, 17):
    top = 6 + random.randint(0, 3)
    for y in range(top, WALL_TOP + 1): grm(W - 1, y, z)
for x in range(7, 10):
    for z in range(13, 16):
        for y in range(0, 3): g(x, y, z, "air")
for (x, z) in ((6, 14), (10, 14), (8, 12), (8, 16), (7, 12), (9, 16)):
    g(x, 0, z, "cracked_stone_bricks")
# Toter Baum im Schiff
for y in range(1, 11):
    g(14, y, 15, "dark_oak_log", {"axis": "y"})
for (x, y, z, ax) in ((13, 7, 15, "x"), (12, 8, 15, "x"), (14, 9, 14, "z"), (14, 10, 13, "z"), (15, 8, 16, "x")):
    g(x, y, z, "dark_oak_log", {"axis": ax})
for _ in range(10):
    x, y, z = random.randint(12, 15), random.randint(9, 12), random.randint(12, 17)
    if is_air(gget(x, y, z)) or gget(x, y, z) is None:
        g(x, y, z, "dark_oak_leaves", LEAF)
for _ in range(60):
    x, z = random.randint(5, 15), random.randint(9, 20)
    if is_air(gget(x, 1, z)):
        g(x, 1, z, random.choice(["cobblestone", "gravel", "cobbled_deepslate", "moss_carpet", "moss_carpet", "deepslate_tile_slab"]))
for k, v in list(grid.items()):
    if v[0] == "minecraft:deepslate_tile_slab" and not v[1]:
        grid[k] = (v[0], dict(SLAB_B), None)
for _ in range(70):
    x, y, z = random.randint(1, 15), random.randint(4, 12), random.randint(2, 27)
    if is_air(gget(x, y, z)) and (solid(gget(x, y + 1, z)) or solid(gget(x - 1, y, z)) or random.random() < .3):
        g(x, y, z, "cobweb")

# Glockenturm
for x in range(TX0 - 1, TX0 + TS + 1):
    for z in range(TZ0 - 1, TZ0 + TS + 1):
        g(x, 0, z, "deepslate_bricks")
for y in range(1, 31):
    for x in range(TX0, TX0 + TS):
        for z in range(TZ0, TZ0 + TS):
            edge = x in (TX0, TX0 + TS - 1) or z in (TZ0, TZ0 + TS - 1)
            corner = x in (TX0, TX0 + TS - 1) and z in (TZ0, TZ0 + TS - 1)
            if not edge: g(x, y, z, "air"); continue
            g(x, y, z, trim() if (y in (9, 17, 25) or corner) else wallstone())
for y in (26, 31):
    for x in range(TX0 - 1, TX0 + TS + 1):
        for z in range(TZ0 - 1, TZ0 + TS + 1):
            if x in (TX0 - 1, TX0 + TS) or z in (TZ0 - 1, TZ0 + TS):
                g(x, y, z, "smooth_sandstone_slab", SLAB_T)
for x in range(TX0, TX0 + TS):
    for z in range(TZ0, TZ0 + TS):
        g(x, 30, z, trim()); g(x, 31, z, trim())
for y in (27, 28, 29):
    for i in (1, 2, 4, 5):
        for (x, z) in ((TX0 + i, TZ0), (TX0 + i, TZ0 + TS - 1), (TX0, TZ0 + i), (TX0 + TS - 1, TZ0 + i)):
            g(x, y, z, "air")
g(TX0 + 3, 29, TZ0 + 3, "bell", {"attachment": "ceiling", "facing": "north", "powered": "false"})
for y in (12, 13, 20, 21):
    g(TX0 + 3, y, TZ0 + TS - 1, "air"); g(TX0 + TS - 1, y, TZ0 + 3, "air"); g(TX0 + 3, y, TZ0, "air")
for y in (1, 2, 3):
    g(W - 1, y, TZ0 + 3, "air"); g(TX0, y, TZ0 + 3, "air")
for j in range(0, 5):
    y = 32 + j
    lo, hi, zlo, zhi = TX0 - 1 + j, TX0 + TS - j, TZ0 - 1 + j, TZ0 + TS - j
    for x in range(lo, hi + 1):
        for z in range(zlo, zhi + 1):
            if lo == hi:       g(x, y, z, "bricks")
            elif z == zlo:     g(x, y, z, roof_tile(), st("south"))
            elif z == zhi:     g(x, y, z, roof_tile(), st("north"))
            elif x == lo:      g(x, y, z, roof_tile(), st("east"))
            elif x == hi:      g(x, y, z, roof_tile(), st("west"))
            else:              g(x, y, z, "bricks")
for (x, y, z) in ((TX0 + 1, 33, TZ0), (TX0 + 5, 33, TZ0 + 1), (TX0 + 2, 34, TZ0 + 1)): grm(x, y, z)
g(TX0 + 3, 37, TZ0 + 3, "brick_wall", WALLP)
g(TX0 + 3, 38, TZ0 + 3, "lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})

# Anbau-Ruine
for x in range(17, 23):
    for z in range(4, 13):
        g(x, 0, z, "cobbled_deepslate")
        edge = x == 22 or z in (4, 12)
        for y in range(1, 6):
            if edge:
                if y <= 2 or random.random() < .5: g(x, y, z, wallstone())
            else: g(x, y, z, "air")
for x in range(17, 22):
    for z in range(5, 12):
        if random.random() < .5:
            g(x, 1, z, random.choice(["dark_oak_leaves", "cobweb", "moss_carpet", "moss_carpet"]),
              LEAF if False else None)
for y in (1, 2, 3):
    for z in (7, 8): g(W - 1, y, z, "air")

# ======================================================================= WENDELTREPPE
# Turminneres 5x5 (x 18..22, z 19..23): Stufen laufen am Rand, Mitte 3x3 ist die Spindel.
IX, IZ = TX0 + 1, TZ0 + 1
def cell(i, j): return IX + i, IZ + j
RINGC = [(i, j) for i in range(5) for j in range(5) if i in (0, 4) or j in (0, 4)]
for (i, j) in RINGC:
    x, z = cell(i, j)
    for y in range(F2 + 1, G + 1):
        P(x, y, z, "air")
    P(x, F2, z, "polished_deepslate")
for i in range(1, 4):
    for j in range(1, 4):
        x, z = cell(i, j)
        for y in range(F2, G):        # endet unter dem EG-Boden (ragte frueher einen Block heraus)
            P(x, y, z, "chiseled_deepslate" if y % 6 == 0 else "deepslate_bricks")
for (lx, lz, ly) in ((cell(2, 1)[0], cell(2, 1)[1] - 0, 14), (cell(3, 2)[0], cell(3, 2)[1], 5)):
    pass
CORNERS = [(0, 0), (4, 0), (4, 4), (0, 4)]
FACE = {(1, 0): "west", (-1, 0): "east", (0, 1): "north", (0, -1): "south"}
h, cur, exits = G, 0, {}
while True:
    (i0, j0), (i1, j1) = CORNERS[cur % 4], CORNERS[(cur + 1) % 4]
    d = ((i1 > i0) - (i1 < i0), (j1 > j0) - (j1 < j0))
    for k in (1, 2, 3):
        x, z = cell(i0 + d[0] * k, j0 + d[1] * k)
        P(x, h - (k - 1), z, random.choice(["deepslate_brick_stairs", "stone_brick_stairs"]), st(FACE[d]))
    h -= 3
    x, z = cell(i1, j1)
    P(x, h, z, "polished_deepslate")
    cur += 1
    if h == F1: exits["ug1"] = (i1, j1)
    if h == F2: exits["ug2"] = (i1, j1); break
assert exits == {"ug1": (0, 4), "ug2": (4, 4)}, exits
# Boden im Turm-EG wieder schliessen, bis auf den Treppenabgang
# (4, 0) bleibt offen: darunter liegt der erste Absatz, von der dritten Stufe aus stiess man sonst mit dem Kopf an
for (i, j) in RINGC:
    if (i, j) not in ((1, 0), (2, 0), (3, 0), (4, 0)):
        x, z = cell(i, j)
        g(x, 0, z, "polished_deepslate")
for i in range(1, 4):
    for j in range(1, 4):
        x, z = cell(i, j); g(x, 0, z, "deepslate_bricks")
for i in range(1, 5):   # Brustwehr um den Abgang
    x, z = cell(i, 1)
    g(x, 1, z, "stone_brick_wall", WALLP)
for i in range(1, 4):   # ueber dem Rest der Spindel bleibt der Raum frei
    for j in (2, 3):
        x, z = cell(i, j)
        for y in range(1, 4): g(x, y, z, "air")
g(*cell(2, 2)[:1], 1, cell(2, 2)[1], *skull()) if False else None
# Seelenfackeln an jedem Treppenabsatz, an der Aussenwand (blaues Licht zeigt den Weg)
LANDINGS = []
hh, cc = G, 0
while hh > F2:
    hh -= 3; cc += 1
    LANDINGS.append((CORNERS[cc % 4], hh))
for (i, j), hh in LANDINGS:
    x, z = cell(i, j)
    if is_air(Pget(x, hh + 2, z)):
        P(x, hh + 2, z, "soul_wall_torch", {"facing": "east" if i == 0 else "west"})
for (x, z, f) in ((TX0 + 1, TZ0 + 1, "east"), (TX0 + TS - 2, TZ0 + TS - 2, "west")):
    g(x, 3, z, "soul_wall_torch", {"facing": f})
# Ausgaenge
ux, uz = cell(0, 4)
carve(15, ux - 1, uz, uz, F1 + 1, F1 + 3)
for x in range(15, ux): P(x, F1, uz, "stone_bricks")
bx, bz = cell(4, 4)
carve(bx, bx, bz + 1, 25, Y0, Y0 + 2)
for (x, y, z, f) in ((ux - 2, F1 + 2, uz - 1, "south"), (bx - 1, Y0 + 1, bz + 2, "east")):
    if is_air(Pget(x, y, z)): P(x, y, z, "soul_wall_torch", {"facing": f})
# Seelenlaternen an der Spindel (schwaches, kaltes Licht)
for (i, j, y) in ((2, 1, 15), (3, 2, 6)):
    x, z = cell(i, j)
for (x, y, z) in ((cell(1, 0)[0], G - 4, cell(1, 0)[1]),):
    pass

# ======================================================================= BEWUCHS
SIDE = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
def vine_at(x, y, z, side):
    here = gget(x, y, z)
    if here is not None and not is_air(here): return
    dx, dz = SIDE[side]
    if not solid(gget(x + dx, y, z + dz)): return
    p = {"up": "false", "north": "false", "south": "false", "east": "false", "west": "false"}; p[side] = "true"
    g(x, y, z, "vine", p)
for x in range(-1, W + 1):
    if random.random() < .6:
        top = WALL_TOP + random.randint(-1, 4)
        for y in range(top, top - random.randint(4, 12), -1):
            if y < 1: break
            vine_at(x, y, -1, "south"); vine_at(x, y, 0, "south")
for z in range(0, L + 6):
    for (xx, side) in ((-1, "east"), (W, "west")):
        if random.random() < .35:
            for y in range(random.randint(5, 11), 0, -1): vine_at(xx, y, z, side)
for y in range(2, 24):
    for z in range(TZ0, TZ0 + TS):
        if random.random() < .2: vine_at(TX0 + TS, y, z, "west")
    for x in range(TX0, TX0 + TS):
        if random.random() < .15: vine_at(x, y, TZ0 + TS, "north")
for k, b in list(grid.items()):
    if b[0].endswith("_stairs") and k[1] > G + 12 and random.random() < .1 and (k[0], k[1] + 1, k[2]) not in grid:
        grid[(k[0], k[1] + 1, k[2])] = ("minecraft:moss_carpet", {}, None)

def in_footprint(x, z):
    return ((-1 <= x <= W and -2 <= z <= L) or (TX0 - 1 <= x <= TX0 + TS and TZ0 - 1 <= z <= TZ0 + TS)
            or (17 <= x <= 22 and 4 <= z <= 12) or (z > AP_CZ and math.hypot(x - AP_CX, z - AP_CZ) <= AP_R + .5))
for x in range(-OFF, TX0 + TS + 4):
    for z in range(-OFF, AP_CZ + AP_R + 4):
        if in_footprint(x, z): continue
        g(x, 0, z, pick([("grass_block", .3), ("podzol", .25), ("coarse_dirt", .2), ("moss_block", .15), ("rooted_dirt", .1)]))
        front = z < 1
        r = random.random()
        if r < (.65 if front else .3):
            for y in range(1, random.randint(1, 4 if front else 2) + 1):
                g(x, y, z, random.choice(["dark_oak_leaves", "dark_oak_leaves", "oak_leaves", "azalea_leaves"]), LEAF)
        elif r < .8:
            g(x, 1, z, random.choice(["grass", "fern", "dead_bush", "dead_bush", "cobweb"]))
for k, (n, p, nb) in list(grid.items()):
    if n.endswith("_leaves") and not p: grid[k] = (n, dict(LEAF), nb)
    if n in ("minecraft:grass_block", "minecraft:podzol") and not p: grid[k] = (n, {"snowy": "false"}, nb)

# ======================================================================= TRUHEN (2 / 3 / 4 + 1)
CHESTS = [  # (x, y, z, Beute, Blickrichtung) in Bauplan-Koordinaten ohne OFF
    (8, G + 1, 32, NAME, "north"),                    # EG: Apsis hinter dem Altar
    (20, G + 1, 6, NAME, "west"),                     # EG: Anbau-Ruine
    (8, F1 + 1, 32, f"{NAME}_crypt", "north"),        # Gruft: Grabkapelle
    (14, F1 + 1, 3, f"{NAME}_crypt", "west"),         # Gruft: Nordostecke
    (2, F1 + 1, 26, f"{NAME}_crypt", "east"),         # Gruft: Suedwestecke
    (12, Y0, 14, f"{NAME}_catacombs", "north"),       # Katakomben: alter Altar in der Halle
    (1, Y0, Z(9), f"{NAME}_catacombs", "north"),      # Katakomben: Beinhaus
    (11, Y0, Z(11), f"{NAME}_catacombs", "south"),    # Katakomben: Zelle
    (14, Y0, Z(1), f"{NAME}_catacombs", "north"),     # Katakomben: ausgetrocknete Gruft
    (TREASURE[0], TREASURE[1], TREASURE[2], f"{NAME}_treasure", "south"),  # gute Truhe vor dem Portal, zwischen den Statuen
]
for (x, y, z, table, f) in CHESTS:
    P(x, y, z, *chest(table, f))
    if is_air(Pget(x, y + 1, z)) is False and Pget(x, y + 1, z) and Pget(x, y + 1, z)[0].endswith("cobweb"):
        P(x, y + 1, z, "air")

# ======================================================================= SCHWEBENDE BLOECKE
# Alles, was nicht ueber Nachbarn mit dem Boden (bis EG-Bodenhoehe) verbunden ist, faellt weg.
def remove_floating():
    filled = {k for k, v in grid.items() if v[0] != "minecraft:air"}
    seen = {k for k in filled if k[1] <= G}
    stack = list(seen)
    while stack:
        x, y, z = stack.pop()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + d[0], y + d[1], z + d[2])
            if n in filled and n not in seen:
                seen.add(n); stack.append(n)
    gone = filled - seen
    for k in gone:
        del grid[k]
    return len(gone)
print("schwebende Bloecke entfernt:", remove_floating())

# ======================================================================= SOCKEL DER KLEINEN STATUEN (Phase 4)
# Je ein kleiner Sockel (1 Block), darauf steht die Statue. Platz wird geprueft und freigeraeumt.
# EG: zwei Puttos links und rechts vom Apsis-Eingang, Blick ins Schiff.
# Gruft: zwei Puttos an der Nordwand, zwei Kobolde an der Suedwand, sie sehen sich ueber die Gruft hinweg an.
SMALLS = [  # (x, Fussboden-y, z, Blick z, Figur, Sockelblock) in Bauplan-Koordinaten ohne OFF
    (4, G + 1, 28, -1, "engel", "chiseled_stone_bricks"),
    (12, G + 1, 28, -1, "engel", "chiseled_stone_bricks"),
    (5, F1 + 1, 2, 1, "engel", "chiseled_stone_bricks"),     # Gruft spiegelgleich zur Achse x = 8 (Bauplan),
    (11, F1 + 1, 2, 1, "engel", "chiseled_stone_bricks"),    # also je 3 Bloecke links und rechts davon
    (5, F1 + 1, 27, -1, "teufel", "chiseled_deepslate"),
    (11, F1 + 1, 27, -1, "teufel", "chiseled_deepslate"),
]
LOOSE = {"minecraft:air", "minecraft:cobweb", "minecraft:moss_carpet", "minecraft:red_carpet", "minecraft:vine",
         "minecraft:skeleton_skull"}
for (x, y, z, fz, kind, block) in SMALLS:
    under = Pget(x, y - 1, z)
    assert under is not None and solid(under), ("kein fester Boden unter dem Sockel", x, y, z, under)
    for dy in range(0, 4):                               # Sockel + 3 Bloecke Luft darueber
        b = Pget(x, y + dy, z)
        assert b is None or b[0] in LOOSE, ("Platz belegt", x, y + dy, z, b)
        P(x, y + dy, z, "air")
    P(x, y, z, block)

# Symmetrie pruefen: jedes Sockelpaar liegt spiegelgleich zur Achse seines Stockwerks.
for (a, b, axis) in ((0, 1, 8), (2, 3, 8), (4, 5, 8)):
    assert SMALLS[a][0] + SMALLS[b][0] == 2 * axis and SMALLS[a][2] == SMALLS[b][2], ("Sockel nicht symmetrisch", a, b)

# ======================================================================= LUECKEN FUELLEN
# Stellen, die der Bauplan offen laesst, behaelt Minecraft als Gelaende (Erde, Stein, Baeume, Wasser in Hoehlen).
# Deshalb wird der ganze Quader festgelegt: ueber dem EG-Boden Luft, Bodenluecken im Gebaeude Pflaster,
# im Hof Gras, darunter Erde und Stein. So steht nichts Fremdes in der Kirche und kein Wasser im Keller.
_xs, _ys, _zs = zip(*grid.keys())
_filled = 0
for x in range(0, max(_xs) + 1):
    for z in range(0, max(_zs) + 1):
        inside = in_footprint(x - OFF, z - OFF)
        for y in range(0, max(_ys) + 1):
            if (x, y, z) in grid: continue
            if y > G: n, p = "air", None
            elif y == G: n, p = (pick([("cobblestone", .6), ("mossy_cobblestone", .4)]), None) if inside else ("grass_block", {"snowy": "false"})
            elif y >= G - 3 and not inside: n, p = "dirt", None
            else: n, p = pick([("stone", .8), ("andesite", .1), ("tuff", .1)]), None
            grid[(x, y, z)] = ("minecraft:" + n, dict(p or {}), None)
            _filled += 1
print("Luecken gefuellt:", _filled)

# ======================================================================= 0.98: FORMEN WIE IM SPIEL
# Treppenecken, Scheiben/Zaeune/Mauern, Wandfackeln ohne Halt (schwebten im Keller), Kerzen auf halben Stufen
import fix_shapes as fs
fs.fix(grid)
fs.fix_stairs(grid)                                       # 0.99.2: fehlende erste/letzte Stufen
assert not fs.report_floating_torches(grid), fs.report_floating_torches(grid)

# ======================================================================= SPEICHERN
for _k, (_n, _p, _nb) in grid.items():
    assert _n not in ("minecraft:water", "minecraft:lava"), _k
    assert _p.get("waterlogged", "false") == "false", _k
    assert ":" not in _n or _n.startswith("minecraft:"), _n
xs, ys, zs = zip(*grid.keys())
assert min(xs) >= 0 and min(ys) >= 0 and min(zs) >= 0, (min(xs), min(ys), min(zs))
size = (max(xs) + 1, max(ys) + 1, max(zs) + 1)
palette, pal_index, blocks = [], {}, []
for pos, (n, p, nb) in sorted(grid.items()):
    key = (n, tuple(sorted(p.items())))
    if key not in pal_index:
        pal_index[key] = len(palette)
        e = {"Name": tag.String(n)}
        if p: e["Properties"] = tag.Compound({a: tag.String(b) for a, b in p.items()})
        palette.append(tag.Compound(e))
    b = {"pos": tag.List[tag.Int]([tag.Int(v) for v in pos]), "state": tag.Int(pal_index[key])}
    if nb: b["nbt"] = tag.Compound({a: tag.String(v) for a, v in nb.items()})
    blocks.append(tag.Compound(b))
root = tag.Compound({"DataVersion": tag.Int(DATA_VERSION), "size": tag.List[tag.Int]([tag.Int(v) for v in size]),
                     "palette": tag.List[tag.Compound](palette), "blocks": tag.List[tag.Compound](blocks),
                     "entities": tag.List[tag.Compound]([])})

PROJECT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
dp = os.path.join(PROJECT, "src", "main", "resources", "datapack")
def dd(p): os.makedirs(os.path.dirname(p), exist_ok=True); return p
nbtlib.File(root).save(dd(f"{dp}/data/{NS}/structure/{NAME}.nbt"), gzipped=True)
def wj(path, obj):
    with open(dd(f"{dp}/{path}"), "w", encoding="utf-8") as f: json.dump(obj, f, indent=2, ensure_ascii=False)

wj(f"data/{NS}/worldgen/structure/{NAME}.json", {
    "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/{NAME}", "step": "surface_structures",
    "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}},
    "terrain_adaptation": "none",   # beard_thin grub um den Kellerquader herum Gelaende weg; das Plugin passt das Gelaende an
    "start_pool": f"{NS}:nether_marker/start", "size": 1,   # 0.48.1: nur Markierung (sonst baut Vanilla vor dem Plugin-Start roh an den Spawn)
    "start_height": {"absolute": -G}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
    "max_distance_from_center": 80, "use_expansion_hack": False})
wj(f"data/{NS}/worldgen/template_pool/{NAME}/start.json", {"fallback": "minecraft:empty", "elements": [
    {"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{NAME}",
                              "projection": "rigid", "processors": f"{NS}:{NAME}_decay",
                              "override_liquid_settings": "ignore_waterlogging"}}]})
def rule(src, dst, prob):
    return {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": f"minecraft:{src}", "probability": prob},
            "location_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": f"minecraft:{dst}"}   # 26.x: Blockzustand als Text (oder {"id": ...})
wj(f"data/{NS}/worldgen/processor_list/{NAME}_decay.json", {"processors": [{"processor_type": "minecraft:rule", "rules": [
    rule("stone_bricks", "mossy_stone_bricks", .25), rule("stone_bricks", "cracked_stone_bricks", .15),
    rule("deepslate_bricks", "cracked_deepslate_bricks", .2), rule("deepslate_tiles", "cracked_deepslate_tiles", .15),
    rule("cobblestone", "mossy_cobblestone", .3)]}]})
wj(f"data/{NS}/worldgen/structure_set/{NAME}.json", {"structures": [{"structure": f"{NS}:{NAME}", "weight": 1}],
    "placement": {"type": "minecraft:random_spread", "spacing": 32, "separation": 12, "salt": 718204931}})
wj(f"data/{NS}/tags/worldgen/biome/has_structure/{NAME}.json", {"replace": False, "values": [
    "#minecraft:is_forest", "#minecraft:is_taiga",   # S2: nur Waelder, Taiga, Zerkluefteter Wald, Blasser Garten, Wiese
    {"id": "minecraft:windswept_forest", "required": False}, {"id": "minecraft:pale_garden", "required": False},
    "minecraft:meadow"]})

# 0.31 (Phase 5, Schritt 2, NE2): Nether-Kirche am Boden. Gleiche Vorlage, eigenes Raster (~450 Bloecke, mind. 16 Chunks
# Abstand), Nether-Biome ohne Basaltdeltas, ohne Friedhof. Die Hoehe ist egal: das Plugin sucht den Boden selbst.
wj(f"data/{NS}/worldgen/structure/nether_chapel.json", {
    "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/nether_chapel", "step": "surface_structures",
    "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}}, "terrain_adaptation": "none",
    "start_pool": f"{NS}:nether_marker/start", "size": 1, "start_height": {"absolute": 64},   # 0.33.1: nur Markierung, das Plugin baut selbst
    "max_distance_from_center": 80, "use_expansion_hack": False})
wj(f"data/{NS}/worldgen/structure_set/nether_chapel.json", {"structures": [{"structure": f"{NS}:nether_chapel", "weight": 1}],
    "placement": {"type": "minecraft:random_spread", "spacing": 28, "separation": 16, "salt": 905117263}})
wj(f"data/{NS}/tags/worldgen/biome/has_structure/nether_chapel.json", {"values": [
    "minecraft:nether_wastes", "minecraft:crimson_forest", "minecraft:warped_forest", "minecraft:soul_sand_valley"]})

# Beute und Verzauberungen: tools/gen_loot.py (Phase 2)

def tp(x, y, z): return [x + OFF, y, z + OFF]
def chest_facing(f): return {"north": [0, -1], "south": [0, 1], "east": [1, 0], "west": [-1, 0]}[f]
layout = {
    "size": list(size),
    "heart": tp(*HEART),
    "sockets": [{"block": tp(sx, Y0 + 1, sz), "facing": list(SOCKET_FACING), "kind": ("engel", "teufel")[i]}
                for i, (sx, sz) in enumerate(SOCKETS)],
    "candles": [tp(*c) for c in SOCKET_CANDLES],
    # Phase 4: kleine Statuen, "block" = ihr Sockel (siehe SMALLS)
    "smalls": [{"block": tp(x, y, z), "facing": [0, fz], "kind": k} for (x, y, z, fz, k, _b) in SMALLS],
    "chests": [{"pos": tp(x, y, z), "loot": f"{NS}:chests/{t}", "facing": chest_facing(f)} for (x, y, z, t, f) in CHESTS],
    "bell": tp(TX0 + 3, G + 29, TZ0 + 3),
    "torches": [{"pos": list(k), "facing": chest_facing(v[1]["facing"])} for k, v in sorted(grid.items())
                if v[0] == "minecraft:soul_wall_torch"],
    "cellar": {"radius": 30, "min_dy": 1, "max_dy": 8},
    # Gelaendeanpassung durch das Plugin: Laufhoehe im EG, Hang abtragen (Bloecke), Erdsockel (Bloecke)
    "terrain": {"floor_y": G + 1, "clear": 24, "fill": 20},
}
with open(dd(os.path.join(PROJECT, "src", "main", "resources", "layouts", "church.json")), "w") as f:
    json.dump(layout, f, indent=1)
print("Kirche:", size, "Bloecke:", len(blocks), "Palette:", len(palette))
print("Herz", layout["heart"], "Sockel", [s["block"] for s in layout["sockets"]], "Truhen", len(CHESTS))
