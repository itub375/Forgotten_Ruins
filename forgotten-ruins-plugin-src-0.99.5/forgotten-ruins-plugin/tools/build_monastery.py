"""Klosterruine fuer das Paper-Plugin (Roadmap Vision, Phase 3). Nur Vanilla-Bloecke.

Aufruf:  python tools/build_monastery.py      (aus dem Projektordner)

2. Fassung (0.22.2, Schritt 1 von 4: der Oberbau). Vorbild ist Kloster Seeon (Luftbild): weiss verputzte Fluegel mit
orange-roten Walmdaechern und Gauben, eine Klosterkirche mit zwei Zwiebeltuermen, ein kleiner Kreuzgang mit grauen
Daechern zwischen Kirche und Konventbau und ein grosser Garten-Innenhof mit vier Rasenbeeten und rundem Brunnen.

  * Konventbau 67 x 67, vier Fluegel mit je 2 Geschossen (13 tief: Zimmer 7, Flur 3 zum Hof hin), darueber
    Walmdach mit Gauben. Innen ein Flurring um den Hof, Zimmer nach aussen.
  * Klosterkirche (49 x 21, 18 hoch) mit Doppelturmfassade, Vorhalle, Orgelempore, Kanzel, Seitenaltaeren und
    barockem Hochaltar in der Apsis.
  * Kleiner Kreuzgang, Sakristeifluegel (Kirche <-> Konvent), Westbau mit Pforte.
  * Wirtschaftsfluegel (Stall, Brauerei, Backstube und Schmiede) mit Kraeuter- und Gemuesegarten.
  * Keller (0.22.4, Schritt 2): Abgang im NO-Eckzimmer -> Vorkammer (Gruft) -> Labyrinth Ebene 1 -> Labyrinth Ebene 2
    -> Gang auf die Empore der Bosshalle. Beide Labyrinthe (14 x 14 Zellen, Gaenge 3 breit, 5 hoch mit Gewoelbe) sind
    fest in die Vorlage gebaut, also auch mit /place begehbar. Der Bauplan nennt die offenen Waende ("baked"), das
    Plugin bricht nichts mehr aus. Die Vorlage wird am Ende nach oben geschoben (YSH), weil der Keller unter y = 0 liegt.

Natuerlich entsteht das Kloster vorerst nicht (kein structure_set). Zum Ansehen (Nordwest-Ecke, Fuesse auf dem Boden):
    /place template forgotten_ruins:forgotten_monastery ~ ~-32 ~
"""
import json, os, random, math
import nbtlib
from nbtlib import tag

random.seed(2410)
NS, NAME = "forgotten_ruins", "forgotten_monastery"
NATURAL = True           # seit Schritt 4 (0.24) entsteht das Kloster von selbst
DATA_VERSION = 3465
OX, OZ = 38, 6           # Versatz Bauplan -> Vorlage
G = 4                    # Boden Erdgeschoss (Block); darunter nur Fundament (Keller folgen in Schritt 2)
U = G + 6                # Boden Obergeschoss
EAVE = G + 12            # Traufe / Dachboden der Fluegel
grid = {}
NONSOLID = {"air", "vine", "cobweb", "moss_carpet", "candle", "white_candle", "short_grass", "fern", "chain",
            "lantern", "soul_lantern", "skeleton_skull", "dead_bush", "white_carpet", "red_carpet", "gray_carpet",
            "light_gray_carpet", "iron_bars", "glass_pane", "spruce_fence", "oak_fence", "dark_oak_fence",
            "rose_bush", "lilac", "peony", "azalea", "flowering_azalea", "lectern", "torch", "wall_torch",
            "bell", "campfire", "flower_pot", "water", "wheat", "carrots", "beetroots", "potatoes", "poppy",
            "dandelion", "cornflower", "allium", "oxeye_daisy", "lily_of_the_valley", "brewing_stand", "lightning_rod",
            "iron_door", "oak_door", "spruce_door", "ladder", "spruce_fence_gate", "potted_fern", "potted_red_tulip", "potted_azure_bluet"}


def P(x, y, z, name, props=None, nbt=None):
    grid[(x + OX, y, z + OZ)] = ((name if ":" in name else "minecraft:" + name), dict(props or {}), nbt)
def Pget(x, y, z): return grid.get((x + OX, y, z + OZ))
def name_at(x, y, z):
    b = Pget(x, y, z)
    return b[0].split(":")[1] if b else None
def Pair(x, y, z, name, props=None, nbt=None):
    b = Pget(x, y, z)
    if b is None or b[0] == "minecraft:air": P(x, y, z, name, props, nbt)
def is_air(b): return b is not None and b[0] == "minecraft:air"
def solid(b): return b is not None and b[0].split(":")[1] not in NONSOLID and not b[0].endswith("_leaves") \
    and "pane" not in b[0] and not b[0].endswith("_wall") and not b[0].endswith("_fence")
def fill(x0, x1, y0, y1, z0, z1, fn):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                r = fn(x, y, z) if callable(fn) else fn
                if r is None: continue
                if isinstance(r, tuple): P(x, y, z, *r)
                else: P(x, y, z, r)
def air(x0, x1, y0, y1, z0, z1): fill(x0, x1, y0, y1, z0, z1, "air")

def st(facing, half="bottom", shape="straight"): return {"facing": facing, "half": half, "shape": shape, "waterlogged": "false"}
SLAB_T = {"type": "top", "waterlogged": "false"}
SLAB_B = {"type": "bottom", "waterlogged": "false"}
LEAF = {"persistent": "true", "distance": "7", "waterlogged": "false"}
WALLP = {"up": "true", "north": "none", "south": "none", "east": "none", "west": "none", "waterlogged": "false"}
PANE_X = {"north": "false", "south": "false", "east": "true", "west": "true", "waterlogged": "false"}
PANE_Z = {"north": "true", "south": "true", "east": "false", "west": "false", "waterlogged": "false"}
FENCE_X = {"north": "false", "south": "false", "east": "true", "west": "true", "waterlogged": "false"}
FENCE_Z = {"north": "true", "south": "true", "east": "false", "west": "false", "waterlogged": "false"}
FENCE_0 = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}
DIRS = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
def candle(n=None, lit=False, white=True):
    return ("white_candle" if white else "candle"), {"candles": str(n or random.randint(1, 4)), "lit": "true" if lit else "false", "waterlogged": "false"}
def chest(table, facing="north"):
    return ("chest", {"facing": facing, "type": "single", "waterlogged": "false"},
            {"id": "minecraft:chest", "LootTable": f"{NS}:chests/{table}"})
def pick(table):
    r, acc = random.random(), 0
    for n, w in table:
        acc += w
        if r < acc: return n
    return table[-1][0]

# ---------------------------------------------------------------- Materialien (hell wie die Kirche)
def plaster():    # weisser Putz; hier und da abgeplatzt (Ziegel darunter) oder vermoost
    return pick([("calcite", .50), ("smooth_quartz", .22), ("white_terracotta", .10), ("diorite", .04),
                 ("bricks", .05), ("mossy_stone_bricks", .05), ("stone_bricks", .04)])
def church_plaster():
    return pick([("calcite", .45), ("smooth_quartz", .35), ("white_terracotta", .08), ("bricks", .04),
                 ("diorite", .04), ("mossy_stone_bricks", .04)])
def plinth(): return pick([("stone_bricks", .45), ("polished_andesite", .25), ("mossy_stone_bricks", .15), ("cracked_stone_bricks", .15)])
def quoin(): return pick([("smooth_sandstone", .55), ("cut_sandstone", .30), ("sandstone", .15)])
def roof_stair(): return pick([("brick_stairs", .44), ("granite_stairs", .32), ("smooth_red_sandstone_stairs", .14), ("mud_brick_stairs", .10)])
def roof_block(): return pick([("bricks", .45), ("granite", .35), ("smooth_red_sandstone", .20)])
def gray_stair(): return pick([("polished_andesite_stairs", .55), ("stone_stairs", .25), ("andesite_stairs", .20)])
def gray_block(): return pick([("polished_andesite", .6), ("stone", .4)])
def copper(): return pick([("weathered_cut_copper", .55), ("oxidized_cut_copper", .25), ("exposed_cut_copper", .20)])
def corridor_floor(x, z): return "polished_diorite" if (x + z) % 2 else "polished_andesite"
def room_floor(): return pick([("spruce_planks", .55), ("oak_planks", .30), ("dark_oak_planks", .15)])
def upper_floor(): return pick([("oak_planks", .6), ("spruce_planks", .3), ("birch_planks", .1)])
def stone_floor(): return pick([("stone_bricks", .4), ("polished_andesite", .3), ("smooth_stone", .2), ("cracked_stone_bricks", .1)])

# ======================================================================= MASSE (Bauplan, Norden = -z)
QX0, QX1, QZ0, QZ1 = 0, 66, 34, 100        # Konventbau aussen
D = 13                                     # Fluegeltiefe (mit Mauern)
CX0, CX1, CZ0, CZ1 = 6, 54, 0, 20          # Kirchenschiff
CTOP = G + 18
AP_CX, AP_CZ, AP_R = 54, 10, 8
TW = [(2, 3), (2, 17)]                     # Mitten der beiden Tuerme (je 7 x 7)
SC = (11, 40, 21, 33)                      # kleiner Kreuzgang x0, x1, z0, z1
SAK = (41, 55, 21, 33)                     # Sakristeifluegel
WB = (0, 10, 21, 33)                       # Westbau mit Pforte
WI = (-32, -1, 70, 82)                     # Wirtschaftsfluegel
COURT = (QX0 + D, QX1 - D, QZ0 + D, QZ1 - D)   # Garten-Innenhof 13..53 / 47..87
HOF_C = ((COURT[0] + COURT[1]) // 2, (COURT[2] + COURT[3]) // 2)

# ======================================================================= GELAENDE UND FUNDAMENT
BX0, BX1, BZ0, BZ1 = -37, 71, -5, 105
for x in range(BX0, BX1 + 1):
    for z in range(BZ0, BZ1 + 1):
        for y in range(0, G):
            P(x, y, z, "stone" if y < G - 2 else "dirt")
        P(x, G, z, "grass_block", {"snowy": "false"})

# ======================================================================= DACHFLAECHEN (Hoehenfeld)
ROOF = {}      # (x, z) -> Hoehe der Dachhaut
def roof_hip(x0, x1, z0, z1, eave, hip_x=True, hip_z=True, over=1, east_open=False, north_open=False):
    """Walmdach (oder Satteldach, wenn eine Richtung ohne Walm) ueber einem Rechteck; Ueberstand 'over'.
    0.99.2: east_open = Ostende ohne Walm (der First laeuft bis an die Mauer des Nachbarbaus, keine Luecke)."""
    a0, a1, b0, b1 = x0 - over, x1 + over, z0 - over, z1 + over
    for x in range(a0, (x1 if east_open else a1) + 1):
        for z in range(z0 if north_open else b0, b1 + 1):
            dz = min(z - b0, b1 - z) if not north_open else b1 - z     # 0.99.2: Nordende laeuft an die Kirchenmauer
            dx = min(x - a0, a1 - x) if not east_open else x - a0
            d = min(dx if hip_x else 999, dz if hip_z else 999)
            if not hip_x and not hip_z: d = 0
            h = eave + d
            ROOF[(x, z)] = max(ROOF.get((x, z), -1), h)

def place_roofs(stair_fn, block_fn, keys=None):
    for (x, z), h in ROOF.items():
        if keys is not None and (x, z) not in keys: continue
        b = Pget(x, h, z)
        if b is not None and b[0] != "minecraft:air": continue        # Mauer eines Nachbarbaus: nicht durchloechern
        higher = [f for f, (dx, dz) in DIRS.items() if ROOF.get((x + dx, z + dz), -9) > h]
        if len(higher) == 1:
            P(x, h, z, stair_fn(), st(higher[0]))
        elif len(higher) == 2 and set(higher) not in ({"east", "west"}, {"north", "south"}):
            P(x, h, z, block_fn())                         # Kehle / Grat
        else:
            P(x, h, z, block_fn())
        # Unterseite schliessen, wo die Dachhaut ueber Luft im Gebaeude haengt (Dachboden bleibt hohl)

# ======================================================================= BAUSTEINE
def walls(x0, x1, z0, z1, y0, y1, fn=plaster, skip=None):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)): continue
            for y in range(y0, y1 + 1):
                if skip and skip(x, y, z): continue
                P(x, y, z, fn())
def corners(x0, x1, z0, z1, y0, y1):
    """Eckquader aus Sandstein (Lisenen)."""
    for (x, z) in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
        for y in range(y0, y1 + 1): P(x, y, z, quoin())
def window(x, z, y0, h, axis, glass="glass_pane"):
    """Fenster in einer Aussenmauer: axis 'x' = Mauer verlaeuft entlang x. Sohlbank und Sturz aus Sandstein."""
    props = PANE_X if axis == "x" else PANE_Z
    for y in range(y0, y0 + h):
        r = random.random()
        P(x, y, z, "air" if r < .12 else glass, props)
    P(x, y0 - 1, z, "smooth_sandstone")
    P(x, y0 + h, z, "smooth_sandstone")
def threshold(x, z):
    """0.98: Unter Mauern liegt noch das Gras des Gelaendes. Wird die Mauer im EG geoeffnet, bekommt die Luecke Steinboden."""
    if name_at(x, G, z) in ("grass_block", "podzol", "dirt", "coarse_dirt", None):
        P(x, G, z, stone_floor())
def door(x, z, y0, axis, w=1, h=3):
    for k in range(w):
        for y in range(y0, y0 + h):
            if axis == "x": P(x + k, y, z, "air")
            else: P(x, y, z + k, "air")
        if y0 == G + 1: threshold(x + k, z) if axis == "x" else threshold(x, z + k)

def wing(x0, x1, z0, z1, floors=2):
    """Zweigeschossiger Fluegel: Sockel, Putz, Gesims, Boeden. Dach kommt aus dem Hoehenfeld."""
    top = G + 6 * floors
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            for y in range(G + 1, top + 1):
                P(x, y, z, (plinth() if y == G + 1 else plaster()) if edge else "air")
            if not edge:
                P(x, G, z, room_floor())
                for f in range(1, floors): P(x, G + 6 * f, z, upper_floor())
                P(x, top, z, "spruce_planks")              # Dachboden
    for x in range(x0, x1 + 1):                            # Gesims zwischen den Geschossen
        for z in (z0, z1):
            for f in range(1, floors): P(x, G + 6 * f, z, "smooth_sandstone")
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            for f in range(1, floors): P(x, G + 6 * f, z, "smooth_sandstone")
    corners(x0, x1, z0, z1, G + 2, top)

def facade_windows(x0, x1, z0, z1, floors=2, step=3, skip=lambda x, z: False):
    for f in range(floors):
        y0 = G + 2 + 6 * f
        for x in range(x0 + 2, x1 - 1, step):
            for z in (z0, z1):
                if not skip(x, z): window(x, z, y0, 3 if f else 2, "x")
        for z in range(z0 + 2, z1 - 1, step):
            for x in (x0, x1):
                if not skip(x, z): window(x, z, y0, 3 if f else 2, "z")

# ======================================================================= KONVENTBAU (vier Fluegel)
wing(QX0, QX1, QZ0, QZ0 + D - 1)          # Nord  z 34..46
wing(QX0, QX1, QZ1 - D + 1, QZ1)          # Sued  z 88..100
wing(QX0, QX0 + D - 1, QZ0, QZ1)          # West  x 0..12
wing(QX1 - D + 1, QX1, QZ0, QZ1)          # Ost   x 54..66
# Innenhof frei machen (die Fluegel-Rechtecke ueberlappen nur an den Ecken)
for x in range(COURT[0], COURT[1] + 1):
    for z in range(COURT[2], COURT[3] + 1):
        for y in range(G, EAVE + 1): P(x, y, z, "air")
        P(x, G, z, "grass_block", {"snowy": "false"})
# Ueberlappende Innenmauern an den Ecken wieder oeffnen (Flurring) und neu ordnen:
#   Flurring: x 9..57 / z 43..91 (3 breit), Zimmer aussen 7 tief, Hofmauer innen
RING = (9, 57, 43, 91)
def in_ring(x, z):
    x0, x1, z0, z1 = RING
    return (x0 <= x <= x1 and z0 <= z <= z1) and not (x0 + 3 <= x <= x1 - 3 and z0 + 3 <= z <= z1 - 3)
for x in range(QX0 + 1, QX1):
    for z in range(QZ0 + 1, QZ1):
        if COURT[0] <= x <= COURT[1] and COURT[2] <= z <= COURT[3]: continue
        on_court_wall = (x in (COURT[0] - 1, COURT[1] + 1) and COURT[2] - 1 <= z <= COURT[3] + 1) or \
                        (z in (COURT[2] - 1, COURT[3] + 1) and COURT[0] - 1 <= x <= COURT[1] + 1)
        for f in range(2):
            ya, yb = G + 1 + 6 * f, G + 5 + 6 * f
            for y in range(ya, yb + 1):
                if on_court_wall: P(x, y, z, plaster())
                else: P(x, y, z, "air")
        if on_court_wall:
            P(x, U, z, "smooth_sandstone"); P(x, EAVE, z, plaster())
        else:
            if in_ring(x, z):
                P(x, G, z, corridor_floor(x, z)); P(x, U, z, corridor_floor(x, z))
            else:
                P(x, G, z, room_floor()); P(x, U, z, upper_floor())
            P(x, EAVE, z, "spruce_planks")
# Flurwand zwischen Ring und Zimmern
for x in range(QX0 + 1, QX1):
    for z in range(QZ0 + 1, QZ1):
        x0, x1, z0, z1 = RING
        inner = (x0 - 1 <= x <= x1 + 1 and z0 - 1 <= z <= z1 + 1)
        border = inner and (x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1))
        if border:
            for f in range(2):
                for y in range(G + 1 + 6 * f, G + 6 + 6 * f): P(x, y, z, "calcite" if random.random() < .7 else "smooth_quartz")
roof_hip(QX0, QX1, QZ0, QZ0 + D - 1, EAVE)
roof_hip(QX0, QX1, QZ1 - D + 1, QZ1, EAVE)
roof_hip(QX0, QX0 + D - 1, QZ0, QZ1, EAVE)
roof_hip(QX1 - D + 1, QX1, QZ0, QZ1, EAVE)
facade_windows(QX0, QX1, QZ0, QZ1, skip=lambda x, z: False)
# Hoffenster und Hoftueren (Mitte jeder Seite 3 breit, mit Bogen)
for f in range(2):
    y0 = G + 2 + 6 * f
    for x in range(COURT[0] + 1, COURT[1], 3):
        for z in (COURT[2] - 1, COURT[3] + 1): window(x, z, y0, 3 if f else 2, "x")
    for z in range(COURT[2] + 1, COURT[3], 3):
        for x in (COURT[0] - 1, COURT[1] + 1): window(x, z, y0, 3 if f else 2, "z")
hx, hz = HOF_C
for k in (-1, 0, 1):
    for y in range(G + 1, G + 5):
        P(hx + k, y, COURT[2] - 1, "air"); P(hx + k, y, COURT[3] + 1, "air")
        P(COURT[0] - 1, y, hz + k, "air"); P(COURT[1] + 1, y, hz + k, "air")
for (x, z, f) in ((hx - 1, COURT[2] - 1, "west"), (hx + 1, COURT[2] - 1, "east"), (hx - 1, COURT[3] + 1, "west"), (hx + 1, COURT[3] + 1, "east")):
    P(x, G + 5, z, "smooth_sandstone_stairs", st(OPP[f], "top"))
for (x, z, f) in ((COURT[0] - 1, hz - 1, "north"), (COURT[0] - 1, hz + 1, "south"), (COURT[1] + 1, hz - 1, "north"), (COURT[1] + 1, hz + 1, "south")):
    P(x, G + 5, z, "smooth_sandstone_stairs", st(OPP[f], "top"))

# ---- Zimmer: Trennwaende (beide Geschosse) und Tueren zum Flur
def partition_x(x, z0, z1, floors=(0, 1)):          # Wand entlang z bei festem x
    for f in floors:
        for z in range(z0, z1 + 1):
            for y in range(G + 1 + 6 * f, G + 6 + 6 * f): P(x, y, z, "calcite")
def partition_z(z, x0, x1, floors=(0, 1)):
    for f in floors:
        for x in range(x0, x1 + 1):
            for y in range(G + 1 + 6 * f, G + 6 + 6 * f): P(x, y, z, "calcite")
def ring_door(x, z, f, axis):
    door(x, z, G + 1 + 6 * f, axis)
# Nordfluegel: Zimmer z 35..41, Flurwand z 42
ROOMS = []
def rooms_north(cuts, f):
    for a, b in zip(cuts[:-1], cuts[1:]):
        if a > cuts[0]: partition_x(a, QZ0 + 1, RING[2] - 2, (f,))
        ring_door((a + b) // 2, RING[2] - 1, f, "x")
def rooms_south(cuts, f):
    for a, b in zip(cuts[:-1], cuts[1:]):
        if a > cuts[0]: partition_x(a, RING[3] + 2, QZ1 - 1, (f,))
        ring_door((a + b) // 2, RING[3] + 1, f, "x")
def rooms_west(cuts, f):
    for a, b in zip(cuts[:-1], cuts[1:]):
        if a > cuts[0]: partition_z(a, QX0 + 1, RING[0] - 2, (f,))
        ring_door(RING[0] - 1, (a + b) // 2, f, "z")
def rooms_east(cuts, f):
    for a, b in zip(cuts[:-1], cuts[1:]):
        if a > cuts[0]: partition_z(a, RING[1] + 2, QX1 - 1, (f,))
        ring_door(RING[1] + 1, (a + b) // 2, f, "z")
# Eckzimmer abtrennen (Treppen, Kellerabgang, Kapelle)
for f in (0, 1):
    partition_x(RING[0] - 1, QZ0 + 1, RING[2] - 2, (f,)); partition_z(RING[2] - 1, QX0 + 1, RING[0] - 1, (f,))
    partition_x(RING[1] + 1, QZ0 + 1, RING[2] - 2, (f,)); partition_z(RING[2] - 1, RING[1] + 1, QX1 - 1, (f,))
    partition_x(RING[0] - 1, RING[3] + 2, QZ1 - 1, (f,)); partition_z(RING[3] + 1, QX0 + 1, RING[0] - 1, (f,))
    partition_x(RING[1] + 1, RING[3] + 2, QZ1 - 1, (f,)); partition_z(RING[3] + 1, RING[1] + 1, QX1 - 1, (f,))
# Erdgeschoss
rooms_north([RING[0], 21, 46, RING[1] + 1], 0)           # Parlatorium | Kapitelsaal | Schatzkammer-Vorraum
rooms_south([RING[0], 21, 46, RING[1] + 1], 0)           # Kueche | Refektorium | Backstube/Vorrat
rooms_west([RING[2], 61, 74, RING[3] + 1], 0)            # Cellarium | Pforte | Gaestesaal
rooms_east([RING[2], 59, 71, RING[3] + 1], 0)            # Infirmarie | Apotheke | Waermestube
# Obergeschoss
rooms_north([RING[0], 34, RING[1] + 1], 1)               # Bibliothek | Scriptorium
rooms_south([RING[0], 21, 34, 40, 46, 52, RING[1] + 1], 1)   # Abtswohnung (2) | Zellen
rooms_west([RING[2], 49, 55, 61, 67, 73, 79, 85, RING[3] + 1], 1)  # Gaestezimmer
rooms_east([RING[2], 49, 55, 61, 67, 73, 79, 85, RING[3] + 1], 1)  # Zellen (Dormitorium)
# Eckzimmer: Tueren zum Flur
for (x, z, ax) in ((RING[0] - 1, RING[2] - 3, "z"), (RING[1] + 1, RING[2] - 3, "z"),
                   (RING[0] - 1, RING[3] + 2, "z"), (RING[1] + 1, RING[3] + 2, "z")):
    door(x, z, G + 1, ax); door(x, z, U + 1, ax)

# ---- Treppen ins Obergeschoss: NW- und SO-Eckzimmer, L-foermig mit Podest. Antritt und Austritt haben immer
#      freien Platz davor (keine Treppe beginnt oder endet direkt an einer Wand).
def stair_L(x_a, z_a, sx, sz):
    """Lauf 1: 3 Stufen entlang z (Richtung sz) ab (x_a, z_a), 2 breit nach sx. Podest 2 x 2.
    Lauf 2: 3 Stufen entlang x (Richtung sx) auf U. Deckenloch nur ueber Lauf 2."""
    f1 = "south" if sz > 0 else "north"
    f2 = "east" if sx > 0 else "west"
    xs = (x_a, x_a + sx)
    for k in range(3):                                   # Lauf 1: G+1 .. G+3
        z = z_a + sz * k
        for x in xs:
            P(x, G + 1 + k, z, "spruce_stairs", st(f1))
            for y in range(G + 1, G + 1 + k): P(x, y, z, "spruce_planks")
    zl = (z_a + sz * 3, z_a + sz * 4)                    # Podest auf G+3 (Laufhoehe G+4)
    for x in xs:
        for z in zl:
            for y in range(G + 1, G + 4): P(x, y, z, "spruce_planks")
    x2 = x_a + sx * 2
    for k in range(3):                                   # Lauf 2: G+4 .. G+6 (= U)
        x = x2 + sx * k
        for z in zl:
            P(x, G + 4 + k, z, "spruce_stairs", st(f2))
            for y in range(G + 1, G + 4 + k): P(x, y, z, "spruce_planks")
            P(x, U, z, "air") if k < 2 else None
            for y in range(G + 5 + k, U + 1):
                if k < 2: P(x, y, z, "air")
    for z in zl: P(x2 - sx, U, z, "air")                # Kopffreiheit auch ueber dem Podestrand
    for k in range(-1, 2):                               # Gelaender oben um das Deckenloch
        x = x2 + sx * k
        P(x, U + 1, zl[0] - sz, "spruce_fence", FENCE_X); P(x, U + 1, zl[1] + sz, "spruce_fence", FENCE_X)
    P(x2 - 2 * sx, U + 1, zl[0], "spruce_fence", FENCE_Z); P(x2 - 2 * sx, U + 1, zl[1], "spruce_fence", FENCE_Z)
stair_L(1, 36, 1, 1)          # NW-Eckzimmer (x 1..7, z 35..41): hinauf nach Sueden, dann nach Osten (Austritt x 6..7)
stair_L(65, 98, -1, -1)       # SO-Eckzimmer (x 59..65, z 93..99): hinauf nach Norden, dann nach Westen (Austritt x 59..60)
# ---- Kellerabgang (NO-Eckzimmer): gebaut im Abschnitt KELLER weiter unten (Schritt 2)
CELLAR_ENTRY = (64, G + 1, 36)

# ======================================================================= EINRICHTUNG KONVENT
def bench_row(x0, x1, z, face):
    for x in range(x0, x1 + 1):
        if random.random() < .85: P(x, G + 1, z, "spruce_stairs", st(face))
def table_row(x0, x1, z, y=G + 1):
    for x in range(x0, x1 + 1):
        if random.random() < .9: P(x, y, z, "spruce_slab", SLAB_T)
def shelf_wall(x0, x1, z, y0, h=3):
    for x in range(x0, x1 + 1):
        for y in range(y0, y0 + h):
            if random.random() < .82: P(x, y, z, "bookshelf")
def shelf_wall_z(x, z0, z1, y0, h=3):
    for z in range(z0, z1 + 1):
        for y in range(y0, y0 + h):
            if random.random() < .82: P(x, y, z, "bookshelf")
def cot(x, y, z, axis="x"):           # Strohlager statt Bett (Bett-Regel)
    P(x, y, z, "hay_block", {"axis": axis})
    P(x + (1 if axis == "x" else 0), y, z + (1 if axis == "z" else 0), "white_wool")
    P(x + (1 if axis == "x" else 0), y + 1, z + (1 if axis == "z" else 0), "white_carpet")

# Kapitelsaal (Nord, x 21..45, z 35..41): Steinbaenke ringsum, Abtsstuhl, Pult
for x in range(22, 45):
    P(x, G + 1, 35, "stone_brick_stairs", st("north"))
for z in range(36, 41):
    P(22, G + 1, z, "stone_brick_stairs", st("west")); P(44, G + 1, z, "stone_brick_stairs", st("east"))
P(33, G + 1, 35, "polished_andesite_stairs", st("north")); P(33, G + 2, 35, "air")
P(33, G + 1, 38, "lectern", {"facing": "north", "has_book": "false", "powered": "false"})
for x in range(25, 42): P(x, G, 38, "red_terracotta") if x % 2 else None
for x in (26, 40): P(x, G + 4, 36, "lantern", {"hanging": "false", "waterlogged": "false"}) if False else None
# Parlatorium (Nord, x 9..20): Bank und Tisch
bench_row(11, 18, 36, "north"); table_row(11, 18, 37)
# Schatzkammer-Vorraum (Nord, x 46..57): Durchgang zur Sakristei, Truhen
door(50, QZ0, G + 1, "x", 2)
P(55, G + 1, 36, "barrel", {"facing": "up", "open": "false"})
# Bibliothek (Nord oben, x 9..33)
shelf_wall(10, 33, 35, U + 1); shelf_wall(10, 33, 41, U + 1) if False else None
for x in range(11, 33, 4):
    for z in (37, 38, 39):
        for y in (U + 1, U + 2): P(x, y, z, "bookshelf") if random.random() < .9 else None
P(20, U + 1, 40, "lectern", {"facing": "south", "has_book": "false", "powered": "false"})
P(29, U + 1, 40, "lectern", {"facing": "south", "has_book": "false", "powered": "false"})
# Scriptorium (Nord oben, x 34..57): zwei Reihen Schreibpulte
LECTERNS = []
for x in range(36, 57, 3):
    for z in (36, 39):
        P(x, U + 1, z, "lectern", {"facing": "south", "has_book": "false", "powered": "false"})   # Leser sitzt suedlich
        LECTERNS.append((x, U + 1, z))
        if random.random() < .6: P(x, U + 1, z + 1, "spruce_stairs", st("south"))
for x in range(35, 57, 5): P(x, U + 1, 35, *candle(3))
# Kueche (Sued, x 9..20, z 93..99): Herd mit Rauchfang, Raeucherofen, Kessel, Arbeitsplatte
for z in (95, 96, 97):
    P(QX0 + 1, G + 1, z, "bricks"); P(QX0 + 1, G + 4, z, "bricks")
P(QX0 + 2, G + 1, 96, "campfire", {"lit": "false", "facing": "east", "signal_fire": "false", "waterlogged": "false"})
for z in (95, 96, 97): P(QX0 + 2, G + 4, z, "brick_slab", SLAB_T)
P(12, G + 1, 99, "smoker", {"facing": "north", "lit": "false"}); P(13, G + 1, 99, "furnace", {"facing": "north", "lit": "false"})
P(14, G + 1, 99, "crafting_table"); P(15, G + 1, 99, "barrel", {"facing": "up", "open": "false"})
P(17, G + 1, 99, "cauldron"); table_row(10, 18, 96)
# Refektorium (Sued, x 21..45): zwei lange Tafeln, Lesekanzel
for z in (95, 97):
    table_row(23, 43, z)
    bench_row(23, 43, z - 1 if z == 95 else z + 1, "north" if z == 95 else "south")
P(33, G + 1, 99, "polished_andesite"); P(33, G + 2, 99, "lectern", {"facing": "north", "has_book": "false", "powered": "false"})
for x in (22, 44): P(x, G + 1, 93, "flower_pot") if False else None
# Backstube / Vorrat (Sued, x 46..57)
P(48, G + 1, 99, "furnace", {"facing": "north", "lit": "false"}); P(49, G + 1, 99, "furnace", {"facing": "north", "lit": "false"})
for x in range(51, 57):
    if random.random() < .7: P(x, G + 1, 99, "barrel", {"facing": "up", "open": "false"})
    if random.random() < .4: P(x, G + 1, 98, "hay_block", {"axis": "y"})
# Abtswohnung (Sued oben, x 9..33): Teppich, Schreibtisch, Regale
for x in range(10, 33):
    for z in range(93, 100): P(x, U + 1, z, "red_carpet") if (x + z) % 7 and random.random() < .7 else None
shelf_wall(10, 20, 99, U + 1, 2); P(15, U + 1, 95, "spruce_stairs", st("north")); P(15, U + 1, 94, "spruce_slab", SLAB_T)
P(28, U + 1, 99, "lectern", {"facing": "north", "has_book": "false", "powered": "false"})
# Zellen (Ost oben, West oben, Sued oben rechts): Strohlager, Kerze, Pult
def cell_furnish(x0, x1, z0, z1, side):
    if side == "east":
        cot(x1 - 1, U + 1, z0 + 1, "z") if False else None
        P(x1, U + 1, z0 + 1, "hay_block", {"axis": "z"}); P(x1, U + 1, z0 + 2, "white_wool")
        P(x1, U + 1, z1 - 1, *candle())
    elif side == "west":
        P(x0, U + 1, z0 + 1, "hay_block", {"axis": "z"}); P(x0, U + 1, z0 + 2, "white_wool")
        P(x0, U + 1, z1 - 1, *candle())
    else:
        P(x0 + 1, U + 1, z1, "hay_block", {"axis": "x"}); P(x0 + 2, U + 1, z1, "white_wool")
        P(x1 - 1, U + 1, z1, *candle())
for a, b in zip([RING[2], 49, 55, 61, 67, 73, 79, 85], [49, 55, 61, 67, 73, 79, 85, RING[3] + 1]):
    cell_furnish(RING[1] + 2, QX1 - 1, a, b - 1, "east")
    cell_furnish(QX0 + 1, RING[0] - 2, a, b - 1, "west")
for a, b in zip([34, 40, 46, 52], [40, 46, 52, RING[1] + 1]):
    cell_furnish(a, b - 1, RING[3] + 2, QZ1 - 1, "south")
# Pforte (West, z 61..73): Durchgang von aussen in den Flur, Pfortenstube
for z in (66, 67, 68):
    for y in range(G + 1, G + 5): P(QX0, y, z, "air")
P(QX0, G + 5, 66, "smooth_sandstone_stairs", st("north", "top")); P(QX0, G + 5, 68, "smooth_sandstone_stairs", st("south", "top"))
door(RING[0] - 1, 66, G + 1, "z", 3)
for x in range(QX0 + 1, RING[0] - 1):
    for z in (66, 67, 68): P(x, G, z, "polished_andesite" if (x + z) % 2 else "stone_bricks")
P(3, G + 1, 62, "spruce_stairs", st("north")); table_row(2, 5, 63)
# Cellarium (West, z 43..60): Faesser und Kisten
for z in range(44, 60):
    for x in (1, 2, 6):
        if random.random() < .55:
            P(x, G + 1, z, "barrel", {"facing": random.choice(["up", "north", "east"]), "open": "false"})
            if random.random() < .35: P(x, G + 2, z, "barrel", {"facing": "up", "open": "false"})
# Gaestesaal (West, z 74..91): Tische
for z in range(76, 90, 4): table_row(2, 6, z); bench_row(2, 6, z - 1, "north")
door(QX0, 76, G + 1, "z", 2)                         # zum Wirtschaftsfluegel
# Infirmarie (Ost, z 43..58): Krankenlager in Reihe
for z in range(44, 58, 3): P(65, G + 1, z, "white_wool"); P(64, G + 1, z, "white_carpet")
# Apotheke (Ost, z 59..70): Braustaende, Topfpflanzen, Regale
for z in range(60, 70, 2):
    P(65, G + 1, z, "spruce_slab", SLAB_T); P(65, G + 2, z, "brewing_stand" if z % 4 == 0 else "flower_pot")
shelf_wall_z(65, 61, 69, G + 3, 1)
# Waermestube (Ost, z 71..91): Kamin
for z in (80, 81, 82):
    P(QX1 - 1, G + 1, z, "campfire" if z == 81 else "bricks", {"lit": "false", "facing": "west", "signal_fire": "false", "waterlogged": "false"} if z == 81 else None)
    P(QX1 - 1, G + 3, z, "brick_stairs", st("west", "top")); P(QX1 - 1, G + 4, z, "bricks")
bench_row(61, 61, 0, "east") if False else None
for z in range(76, 87, 2): P(60, G + 1, z, "spruce_stairs", st("west"))
# Kapelle (SW-Ecke unten) und Truhenkammer (SW oben)
P(4, G + 1, 98, "chiseled_quartz_block"); P(4, G + 2, 98, *candle(3)); P(5, G + 1, 98, "chiseled_quartz_block")
for x in range(2, 7): P(x, G + 1, 94, "spruce_stairs", st("north")) if x != 4 else None
# Flurlampen (Laternen haengen unter der Decke)
for x in range(RING[0] + 2, RING[1] - 1, 8):
    for z in (RING[2] + 1, RING[3] - 1):
        P(x, G + 5, z, "lantern", {"hanging": "true", "waterlogged": "false"}) if random.random() < .6 else None
for z in range(RING[2] + 6, RING[3] - 1, 8):
    for x in (RING[0] + 1, RING[1] - 1):
        P(x, G + 5, z, "lantern", {"hanging": "true", "waterlogged": "false"}) if random.random() < .6 else None

# ======================================================================= GARTEN-INNENHOF
c0, c1, d0, d1 = COURT
for x in range(c0, c1 + 1):
    for z in range(d0, d1 + 1):
        ring = x < c0 + 4 or x > c1 - 4 or z < d0 + 4 or z > d1 - 4
        cross = abs(x - hx) <= 1 or abs(z - hz) <= 1
        r = math.hypot(x - hx, z - hz)
        if ring or cross or r <= 7.5:
            P(x, G, z, pick([("gravel", .45), ("smooth_stone", .2), ("cobblestone", .15), ("coarse_dirt", .2)]))
        else:
            P(x, G, z, "grass_block", {"snowy": "false"})
# Beete: Buchsbaumhecken (Laub) als Rand, innen Rasen mit Blumen
for (qx0, qx1, qz0, qz1) in ((c0 + 5, hx - 3, d0 + 5, hz - 3), (hx + 3, c1 - 5, d0 + 5, hz - 3),
                             (c0 + 5, hx - 3, hz + 3, d1 - 5), (hx + 3, c1 - 5, hz + 3, d1 - 5)):
    for x in range(qx0, qx1 + 1):
        for z in range(qz0, qz1 + 1):
            if math.hypot(x - hx, z - hz) <= 9: continue
            edge = x in (qx0, qx1) or z in (qz0, qz1)
            if edge:
                if random.random() < .9: P(x, G + 1, z, "azalea_leaves" if random.random() < .25 else "oak_leaves", LEAF)
            else:
                r = random.random()
                if r < .10: P(x, G + 1, z, random.choice(["poppy", "dandelion", "cornflower", "allium", "oxeye_daisy", "lily_of_the_valley"]))
                elif r < .30: P(x, G + 1, z, "short_grass")
    for (x, z) in ((qx0 + 2, qz0 + 2), (qx1 - 2, qz1 - 2), (qx0 + 2, qz1 - 2), (qx1 - 2, qz0 + 2)):
        if math.hypot(x - hx, z - hz) > 10: P(x, G + 1, z, "flowering_azalea")
# Runder Brunnen in der Mitte
for x in range(hx - 5, hx + 6):
    for z in range(hz - 5, hz + 6):
        r = math.hypot(x - hx, z - hz)
        if r <= 4.5 and r > 3.5:
            P(x, G + 1, z, "polished_andesite"); P(x, G, z, "stone_bricks")
        elif r <= 3.5:
            P(x, G, z, "stone_bricks"); P(x, G - 1, z, "stone_bricks")
            P(x, G, z, "water", {"level": "0"}) if r > 1 else None
            if r <= 1:
                for y in range(G, G + 3): P(x, y, z, "chiseled_stone_bricks" if y == G + 2 else "stone_brick_wall",
                                           (dict(WALLP, waterlogged="true") if y == G else dict(WALLP)) if y < G + 2 else None)   # 0.99.2: im Wasser geflutet
P(hx, G + 3, hz, "stone_brick_slab", SLAB_B)
for (x, z) in ((c0 + 1, d0 + 1), (c1 - 1, d0 + 1), (c0 + 1, d1 - 1), (c1 - 1, d1 - 1)):
    P(x, G + 1, z, "spruce_slab", SLAB_B) if False else P(x, G + 1, z, "stone_brick_wall", dict(WALLP)); P(x, G + 2, z, "lantern", {"hanging": "false", "waterlogged": "false"})

# ======================================================================= KLOSTERKIRCHE
for x in range(CX0, CX1 + 1):
    for z in range(CZ0, CZ1 + 1):
        edge = x in (CX0, CX1) or z in (CZ0, CZ1)
        P(x, G, z, "polished_diorite" if (x + z) % 2 else "smooth_quartz")
        for y in range(G + 1, CTOP + 1):
            P(x, y, z, (plinth() if y == G + 1 else church_plaster()) if edge else "air")
corners(CX0, CX1, CZ0, CZ1, G + 2, CTOP)
for x in range(CX0, CX1 + 1):                            # Gesimse
    for z in (CZ0, CZ1): P(x, CTOP, z, "smooth_sandstone"); P(x, G + 9, z, "smooth_sandstone")
for z in range(CZ0, CZ1 + 1): P(CX0, CTOP, z, "smooth_sandstone")
for z in range(CZ0 + 2, CZ1 - 1):                       # Chorbogen zur Apsis
    for y in range(G + 1, G + 15): P(CX1, y, z, "air")
# Pfeiler mit Stuck (Quarz) und Gurtboegen
for px in range(11, CX1 - 1, 5):
    for pz in (6, 14):
        for y in range(G + 1, CTOP + 1):
            P(px, y, pz, "chiseled_quartz_block" if y in (G + 1, CTOP - 1) else ("smooth_quartz" if y == CTOP else "quartz_pillar"),
              {"axis": "y"} if y not in (G + 1, CTOP - 1, CTOP) else None)
        P(px, CTOP - 2, pz, "gold_block") if random.random() < .5 else None
for pz in (6, 14):
    for x in range(11, CX1 - 1):
        if (x - 11) % 5 == 0: continue
        m = (x - 11) % 5
        if m in (1, 4): P(x, CTOP - 2, pz, "smooth_quartz_stairs", st("west" if m == 1 else "east", "top"))
        P(x, CTOP - 1, pz, "smooth_quartz"); P(x, CTOP, pz, "smooth_quartz")
# Flachgewoelbe-Ansatz an den Laengswaenden (Stuckkehle)
for x in range(CX0 + 1, CX1):
    P(x, CTOP, CZ0 + 1, "smooth_quartz_stairs", st("south", "top")); P(x, CTOP, CZ1 - 1, "smooth_quartz_stairs", st("north", "top"))
# Hohe Rundbogenfenster mit Buntglas: Nordwand zweistufig, Suedwand oben (darunter der Kreuzgang)
GLASS = ["light_blue_stained_glass_pane", "yellow_stained_glass_pane", "white_stained_glass_pane", "glass_pane",
         "orange_stained_glass_pane", "cyan_stained_glass_pane"]
for wx in range(13, CX1 - 1, 5):
    col = random.choice(GLASS)
    for (wz, ys) in ((CZ0, range(G + 3, G + 8)), (CZ0, range(G + 11, G + 16)), (CZ1, range(G + 11, G + 16))):
        for y in ys:
            r = random.random()
            P(wx, y, wz, "air" if r < .12 else (col if (y + wx) % 3 else random.choice(GLASS)), PANE_X)
        P(wx, max(ys) + 1, wz, "smooth_sandstone"); P(wx, min(ys) - 1, wz, "smooth_sandstone")
# Satteldach (First entlang x); Westseite an den Tuermen, Ostseite ueber dem Chorbogen
CHURCH_ROOF = set()
for x in range(CX0 - 1, CX1 + 2):
    for z in range(CZ0 - 1, CZ1 + 2):
        d = min(z - (CZ0 - 1), (CZ1 + 1) - z)
        ROOF[(x, z)] = max(ROOF.get((x, z), -1), CTOP + d)
        CHURCH_ROOF.add((x, z))
for d in range(0, 12):                                  # Giebel
    y = CTOP + d
    for x in (CX0, CX1):
        for z in range(CZ0 + d, CZ1 - d + 1):
            if y > CTOP: P(x, y, z, church_plaster())
for (dz, dy) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):  # Rundfenster im Ostgiebel
    P(CX1, CTOP + 4 + dy, 10 + dz, "yellow_stained_glass_pane", PANE_Z)
# Flachdecke der Kirche auf CTOP+1: Rippen aus Quarz ueber den Pfeilerachsen, Goldrosetten an den Kreuzungen,
# im Mittelschiff himmelblaue Felder (Fresken), in den Seitenschiffen helle Felder
for x in range(CX0 + 1, CX1):
    for z in range(CZ0 + 1, CZ1):
        rib_x = (x - 11) % 5 == 0 and x >= 11
        rib_z = z in (6, 14)
        if rib_x and rib_z: b = "gold_block"
        elif rib_x or rib_z: b = "smooth_quartz"
        elif 7 <= z <= 13: b = "light_blue_terracotta" if random.random() < .9 else "yellow_terracotta"
        else: b = "calcite"
        P(x, CTOP + 1, z, b)
# Apsis mit gestuftem Halbkuppeldach
for x in range(CX1, CX1 + AP_R + 2):
    for z in range(AP_CZ - AP_R - 1, AP_CZ + AP_R + 2):
        d = math.hypot(x - AP_CX, z - AP_CZ)
        if d > AP_R + .5: continue
        P(x, G, z, "smooth_quartz" if (x + z) % 2 else "polished_diorite")
        wall = d > AP_R - .5
        for y in range(G + 1, G + 16): P(x, y, z, church_plaster() if wall else "air")
        if wall and x > CX1 + 1 and (z - AP_CZ) % 3 == 0:
            pane = PANE_Z if abs(x - AP_CX) > abs(z - AP_CZ) else PANE_X     # 0.98: Scheibe laeuft mit der Rundung
            for y in range(G + 4, G + 12): P(x, y, z, random.choice(GLASS) if random.random() > .1 else "air", pane)
# 0.99.2: Die beiden Fenster an den Schraegen der Apsis sassen als einzelne Scheibe in einer Ecke der Rundung und
# hingen frei. Jetzt zwei Spalten volles Buntglas ueber die ganze Stufe (Fensterblock und der Mauerblock daneben),
# unten und oben ein gelber Rand (Wunschbild).
FULL_GLASS = ["light_blue_stained_glass", "glass", "white_stained_glass", "cyan_stained_glass", "light_gray_stained_glass"]
for zz in (AP_CZ - 6, AP_CZ + 6):
    xs = [x for x in range(CX1 + 2, CX1 + AP_R + 2) if (Pget(x, G + 6, zz) or ("",))[0].endswith("glass_pane")
          or (is_air(Pget(x, G + 6, zz)) and math.hypot(x - AP_CX, zz - AP_CZ) > AP_R - .5)]
    if not xs: continue
    wx = xs[0]
    cols = random.sample(FULL_GLASS[:2], 2)
    for k, cx in enumerate((wx, wx + 1)):
        for y in range(G + 4, G + 12):
            P(cx, y, zz, "yellow_stained_glass" if y in (G + 4, G + 11) else cols[k])
for h in range(0, 9):
    rr = AP_R + .5 - h
    for x in range(CX1, CX1 + AP_R + 2):
        for z in range(AP_CZ - AP_R - 1, AP_CZ + AP_R + 2):
            d = math.hypot(x - AP_CX, z - AP_CZ)
            if (rr - 1.2 < d <= rr or (h == 8 and d <= rr)) and x >= CX1: P(x, G + 16 + h, z, roof_block())
# Hochaltar (barock), frei vor der Apsiswand: drei Stufen, Altartisch mit goldener Front, Tabernakel, Retabel mit
# zwei Saeulenpaaren, Altarbild (Himmel mit goldenem Kreuz), Gebaelk, gesprengter Giebel und Strahlenkranz.
AX = CX1                                                  # erste Stufe (im Chorbogen)
for z in range(AP_CZ - 5, AP_CZ + 6):
    P(AX, G + 1, z, "smooth_quartz_slab", SLAB_B)                       # Stufe 1 (halb)
    P(AX + 1, G + 1, z, "smooth_quartz_stairs", st("east"))             # Stufe 2
for x in range(AX + 2, AX + 7):                                         # Podest (Laufhoehe G+2)
    for z in range(AP_CZ - 5, AP_CZ + 6):
        if math.hypot(x - AP_CX, z - AP_CZ) <= AP_R - .6: P(x, G + 1, z, "polished_diorite" if (x + z) % 2 else "smooth_quartz")
for z in range(AP_CZ - 1, AP_CZ + 2): P(AX + 1, G + 1, z, "red_carpet") if False else None
for x in range(AX, AX + 3): P(x, G + 2, AP_CZ, "red_carpet") if x > AX + 1 else None
ALT = AX + 3                                                            # Altartisch
for z in range(AP_CZ - 2, AP_CZ + 3):
    P(ALT, G + 2, z, "gold_block" if abs(z - AP_CZ) <= 1 else "chiseled_quartz_block")
    P(ALT, G + 3, z, "smooth_quartz_slab", SLAB_B)
    P(ALT - 1, G + 2, z, "smooth_quartz_stairs", st("east", "top")) if abs(z - AP_CZ) == 2 else None
P(ALT + 1, G + 2, AP_CZ, "chiseled_quartz_block"); P(ALT + 1, G + 3, AP_CZ, "gold_block")      # Tabernakel
P(ALT + 1, G + 4, AP_CZ, "smooth_quartz_slab", SLAB_B)
for dz in (-2, -1, 1, 2): P(ALT + 1, G + 2, AP_CZ + dz, "smooth_quartz"); P(ALT + 1, G + 3, AP_CZ + dz, *candle(3 if abs(dz) == 1 else 4, lit=False))
for dz in (-4, 4):
    P(ALT, G + 2, AP_CZ + dz, "flower_pot") if False else P(ALT, G + 2, AP_CZ + dz, "potted_red_tulip")
RX = ALT + 2                                                            # Retabel (Rueckwand x = RX + 1)
for z in range(AP_CZ - 4, AP_CZ + 5):
    for y in range(G + 2, G + 15):
        P(RX + 1, y, z, "smooth_quartz")
for dz in (-4, -3, 3, 4):                                               # Saeulenpaare
    z = AP_CZ + dz
    P(RX, G + 2, z, "chiseled_quartz_block")
    for y in range(G + 3, G + 10): P(RX, y, z, "quartz_pillar", {"axis": "y"})
    P(RX, G + 10, z, "gold_block")
for z in range(AP_CZ - 2, AP_CZ + 3):                                   # Altarbild: Himmel, goldenes Kreuz, Rahmen
    for y in range(G + 3, G + 10):
        edge = abs(z - AP_CZ) == 2 or y in (G + 3, G + 9)
        if edge: P(RX + 1, y, z, "gold_block" if (y + z) % 2 == 0 else "smooth_quartz")
        else: P(RX + 1, y, z, "light_blue_concrete" if y > G + 6 else "blue_concrete")
for y in range(G + 4, G + 9): P(RX + 1, y, AP_CZ, "gold_block")
P(RX + 1, G + 7, AP_CZ - 1, "gold_block"); P(RX + 1, G + 7, AP_CZ + 1, "gold_block")
for z in range(AP_CZ - 5, AP_CZ + 6):                                   # Gebaelk
    P(RX, G + 11, z, "smooth_quartz_stairs", st("west", "top"))
    P(RX, G + 12, z, "gold_block" if z % 2 == 0 else "smooth_quartz")
    P(RX + 1, G + 11, z, "smooth_quartz"); P(RX + 1, G + 12, z, "smooth_quartz")
for (dz, f) in ((-5, "south"), (-4, "south"), (4, "north"), (5, "north")):      # gesprengter Giebel
    P(RX, G + 13, AP_CZ + dz, "smooth_quartz_stairs", st(f))
P(RX, G + 14, AP_CZ - 3, "smooth_quartz_stairs", st("south")); P(RX, G + 14, AP_CZ + 3, "smooth_quartz_stairs", st("north"))
GLO = (RX, G + 14, AP_CZ)                                               # Strahlenkranz: Goldblock mit Endstaeben
P(*GLO, "gold_block")
for (dy, dz, f) in ((1, 0, "up"), (-1, 0, "down"), (0, 1, "south"), (0, -1, "north"), (2, 0, "up")):
    P(GLO[0], GLO[1] + dy, GLO[2] + dz, "end_rod", {"facing": f})
for (dy, dz) in ((1, 1), (1, -1), (-1, 1), (-1, -1)): P(GLO[0], GLO[1] + dy, GLO[2] + dz, "yellow_stained_glass")
for dz in (-2, 2): P(RX, G + 13, AP_CZ + dz, "gold_block")
for dz in (-6, 6):                                                      # Kandelaber neben dem Altar
    P(ALT, G + 2, AP_CZ + dz, "gold_block") if math.hypot(ALT - AP_CX, dz) < AP_R - .5 else None
    P(ALT, G + 3, AP_CZ + dz, "end_rod", {"facing": "up"}) if math.hypot(ALT - AP_CX, dz) < AP_R - .5 else None
# Seitenaltaere in den Seitenschiffen (Ostende): Mensa, Bild, Kerzen
for (z, f) in ((3, "south"), (17, "north")):
    zz = z - 2 if z < 10 else z + 2                                     # an der Aussenmauer
    for dx in (-1, 0, 1):
        P(CX1 - 3 + dx, G + 1, zz, "chiseled_quartz_block" if dx else "gold_block")
        P(CX1 - 3 + dx, G + 2, zz, "smooth_quartz_slab", SLAB_T)    # 0.98: obere Stufe, sonst schweben die Kerzen
    for y in range(G + 3, G + 7):
        P(CX1 - 3, y, zz + (-1 if z < 10 else 1), "gold_block" if y in (G + 3, G + 6) else "light_blue_concrete") if False else None
    P(CX1 - 4, G + 3, zz, *candle(2)); P(CX1 - 2, G + 3, zz, *candle(2))
# Bankreihen (Platz um die Kanzel frei), roter Laeufer
PX, PZ = 31, 6                                                          # Kanzelpfeiler
for x in range(14, 46, 2):
    for z in list(range(7, 10)) + list(range(11, 14)):
        if PX - 3 <= x <= PX + 6 and z <= 9: continue
        if random.random() < .85: P(x, G + 1, z, "dark_oak_stairs", st("west"))
for x in range(CX0 + 1, AX): P(x, G + 1, 10, "red_carpet")
# Kanzel am Pfeiler (wie im Foto): Fuss aus Stein, Korb aus Dunkeleiche mit Gold, Treppe aussen herum, Schalldeckel
#   Korb: Boden x 30..32, z 7..8 auf G+4, Bruestung aus offenen Falltueren, Treppe von Osten (x 36 -> 33)
P(PX, G + 1, PZ + 1, "chiseled_stone_bricks"); P(PX, G + 2, PZ + 1, "stone_brick_wall", dict(WALLP))
P(PX, G + 3, PZ + 1, "dark_oak_planks")
for (dx, dz, f) in ((-1, 1, "east"), (1, 1, "west"), (0, 2, "north"), (-1, 2, "east"), (1, 2, "west")):
    P(PX + dx, G + 3, PZ + dz, "dark_oak_stairs", st(f, "top"))       # Kragsteine unter dem Korb
for dx in (-1, 0, 1):
    for dz in (1, 2): P(PX + dx, G + 4, PZ + dz, "dark_oak_planks")
for dx in (-1, 0, 1):                                                   # Bruestung
    P(PX + dx, G + 5, PZ + 2, "dark_oak_trapdoor", {"facing": "north", "half": "bottom", "open": "true", "powered": "false", "waterlogged": "false"})
P(PX - 1, G + 5, PZ + 1, "dark_oak_trapdoor", {"facing": "east", "half": "bottom", "open": "true", "powered": "false", "waterlogged": "false"})
P(PX - 1, G + 4, PZ + 2, "gold_block"); P(PX + 1, G + 4, PZ + 2, "gold_block")
for k in range(4):                                                      # Treppe (Antritt x 36 mit Platz davor)
    x = PX + 5 - k
    P(x, G + 1 + k, PZ + 1, "dark_oak_stairs", st("west"))
    for y in range(G + 1, G + 1 + k): P(x, y, PZ + 1, "dark_oak_planks")
    P(x, G + 2 + k, PZ + 2, "dark_oak_fence", FENCE_X)
for y in range(G + 5, G + 8): P(PX, y, PZ, "dark_oak_planks")         # Rueckwand am Pfeiler
for dx in (-2, -1, 0, 1, 2):                                            # Schalldeckel mit goldener Spitze
    for dz in (1, 2):
        P(PX + dx, G + 8, PZ + dz, "dark_oak_slab", SLAB_B if abs(dx) == 2 else SLAB_T)
for dx in (-1, 0, 1): P(PX + dx, G + 9, PZ + 1, "dark_oak_stairs", st("north")) if dx else None
P(PX, G + 9, PZ + 1, "gold_block"); P(PX, G + 10, PZ + 1, "dark_oak_fence", FENCE_0); P(PX, G + 11, PZ + 1, "gold_block")
P(PX, G + 12, PZ + 1, "end_rod", {"facing": "up"})
for dx in (-2, 2): P(PX + dx, G + 7, PZ + 2, "chain", {"axis": "y", "waterlogged": "false"}) if False else None
# Orgelempore im Westen (x 7..12) mit Pfeifen
for x in range(CX0 + 1, CX0 + 7):
    for z in range(CZ0 + 1, CZ1):
        P(x, G + 7, z, "dark_oak_planks")
for z in range(CZ0 + 1, CZ1): P(CX0 + 7, G + 8, z, "dark_oak_fence", FENCE_Z)
for z in range(CZ0 + 3, CZ1 - 2):
    h = 3 + abs(z - 10) % 4
    for y in range(G + 8, G + 8 + h): P(CX0 + 1, y, z, "iron_bars", PANE_Z) if z % 2 else P(CX0 + 1, y, z, "dark_oak_planks" if y == G + 8 else "chain", {"axis": "y", "waterlogged": "false"} if y > G + 8 else None)
# Seitentueren in den kleinen Kreuzgang
for dx in (16, 34):
    door(dx, CZ1, G + 1, "x", 1, 3)
# ---- Doppeltuerme mit Zwiebelhauben, Vorhalle dazwischen
TTOP = G + 31
for (tx, tz) in TW:
    x0, x1, z0, z1 = tx - 3, tx + 3, tz - 3, tz + 3
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            P(x, G, z, "polished_andesite")
            for y in range(G + 1, TTOP + 1):
                P(x, y, z, (plinth() if y == G + 1 else church_plaster()) if edge else "air")
    corners(x0, x1, z0, z1, G + 2, TTOP)
    for y in (G + 9, CTOP):
        for x in range(x0, x1 + 1):
            for z in (z0, z1): P(x, y, z, "smooth_sandstone")
        for z in range(z0, z1 + 1):
            for x in (x0, x1): P(x, y, z, "smooth_sandstone")
    # Fenster und Schallarkaden
    for y in (G + 4, G + 5, G + 12, G + 13):
        P(x0, y, tz, "glass_pane", PANE_Z)
    for y in range(G + 25, G + 29):
        for k in (-1, 0, 1):
            P(x0, y, tz + k, "air"); P(x1, y, tz + k, "air") if y > CTOP else None
            P(tx + k, y, z0, "air"); P(tx + k, y, z1, "air")
    # Uhr (Westseite)
    for (dz, dy) in ((-1, 0), (1, 0), (0, 1), (0, -1), (0, 0)):
        P(x0, G + 20 + dy, tz + dz, "smooth_quartz" if (dz or dy) else "gold_block")
    P(x0 - 1, G + 20, tz, "stone_button", {"face": "wall", "facing": "west", "powered": "false"})
    # Glockenboden mit Glocke (nur im Nordturm)
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1): P(x, G + 24, z, "spruce_planks")
    # achteckiger Tambour und Zwiebelhaube aus Kupfer
    for dy, rr in enumerate([3.3, 3.3, 3.3]):
        for x in range(tx - 4, tx + 5):
            for z in range(tz - 4, tz + 5):
                if max(abs(x - tx), abs(z - tz)) <= 3 and abs(x - tx) + abs(z - tz) <= 5:
                    edge = max(abs(x - tx), abs(z - tz)) == 3 or abs(x - tx) + abs(z - tz) == 5
                    P(x, TTOP + 1 + dy, z, church_plaster() if edge else "air")
    for (dx, dz) in ((3, 0), (-3, 0), (0, 3), (0, -3)):
        P(tx + dx, TTOP + 2, tz + dz, "glass_pane", PANE_Z if dx else PANE_X)
    prof = [3.9, 4.3, 4.3, 3.9, 3.3, 2.5, 1.7, 1.1, .7]
    base = TTOP + 4
    for dy, rr in enumerate(prof):
        for x in range(tx - 5, tx + 6):
            for z in range(tz - 5, tz + 6):
                if math.hypot(x - tx, z - tz) <= rr: P(x, base + dy, z, copper())
    P(tx, base + len(prof), tz, "gold_block")
    P(tx, base + len(prof) + 1, tz, "lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
BELL = (TW[0][0], G + 26, TW[0][1])
P(BELL[0], BELL[1] + 1, BELL[2], "spruce_planks") if False else None
for x in range(TW[0][0] - 2, TW[0][0] + 3): P(x, BELL[1] + 3, BELL[2], "stripped_spruce_log", {"axis": "x"})
for y in (BELL[1] + 1, BELL[1] + 2): P(BELL[0], y, BELL[2], "chain", {"axis": "y", "waterlogged": "false"})
P(*BELL, "bell", {"attachment": "ceiling", "facing": "north", "powered": "false"})
air(TW[0][0] - 2, TW[0][0] + 2, G + 25, G + 29, TW[0][1] - 2, TW[0][1] + 2)
for x in range(TW[0][0] - 2, TW[0][0] + 3): P(x, BELL[1] + 3, BELL[2], "stripped_spruce_log", {"axis": "x"})
for y in (BELL[1] + 1, BELL[1] + 2): P(BELL[0], y, BELL[2], "chain", {"axis": "y", "waterlogged": "false"})
P(*BELL, "bell", {"attachment": "ceiling", "facing": "north", "powered": "false"})
# Vorhalle zwischen den Tuermen (x -1..5, z 7..13) mit Portal in die Kirche
for x in range(-1, 6):
    for z in range(7, 14):
        P(x, G, z, "polished_andesite" if (x + z) % 2 else "smooth_stone")
        edge = z in (7, 13)
        for y in range(G + 1, G + 10): P(x, y, z, church_plaster() if edge else "air")
for z in range(7, 14):
    for y in range(G + 10, G + 12): P(-1, y, z, church_plaster())
    P(-1, G + 9, z, "smooth_sandstone")
for z in range(8, 13):
    for y in range(G + 1, G + 7): P(-1, y, z, "air")
P(-1, G + 7, 8, "smooth_sandstone_stairs", st("north", "top")); P(-1, G + 7, 12, "smooth_sandstone_stairs", st("south", "top"))
for x in range(-1, 6):
    for z in range(7, 14): P(x, G + 10, z, "smooth_stone_slab", SLAB_B) if x > -1 else None
for z in (9, 10, 11):
    for y in range(G + 1, G + 6): P(CX0, y, z, "air")
P(CX0, G + 6, 9, "smooth_sandstone_stairs", st("north", "top")); P(CX0, G + 6, 11, "smooth_sandstone_stairs", st("south", "top"))
for (x, z) in ((-2, 7), (-2, 13)):
    for y in range(G + 1, G + 9): P(x, y, z, quoin())
P(-2, G + 9, 7, "smooth_sandstone_slab", SLAB_B); P(-2, G + 9, 13, "smooth_sandstone_slab", SLAB_B)

# ======================================================================= KLEINER KREUZGANG (graue Daecher)
sx0, sx1, sz0, sz1 = SC
for x in range(sx0, sx1 + 1):
    for z in range(sz0, sz1 + 1):
        walk = x < sx0 + 3 or x > sx1 - 3 or z < sz0 + 3 or z > sz1 - 3
        P(x, G, z, ("smooth_stone" if (x + z) % 3 else "stone_bricks") if walk else "grass_block", {"snowy": "false"} if not walk else None)
        for y in range(G + 1, G + 6): P(x, y, z, "air")
ga0, ga1, gb0, gb1 = sx0 + 3, sx1 - 3, sz0 + 3, sz1 - 3     # Arkadenlinie
for x in range(ga0, ga1 + 1):
    for z in range(gb0, gb1 + 1):
        on = (x in (ga0, ga1)) or (z in (gb0, gb1))
        if not on: continue
        corner = x in (ga0, ga1) and z in (gb0, gb1)
        k = (x + z)
        if corner or k % 2 == 0:
            for y in range(G + 1, G + 5): P(x, y, z, "chiseled_stone_bricks" if corner else "polished_andesite")
        else:
            P(x, G + 1, z, "stone_brick_wall", dict(WALLP))
            P(x, G + 4, z, "smooth_stone_slab", SLAB_T)
        P(x, G + 5, z, "smooth_sandstone")
for z in range(gb0 + 1, gb1):
    pass
for x in range(ga0 + (ga1 - ga0) // 2 - 1, ga0 + (ga1 - ga0) // 2 + 2):    # Durchgaenge in den Garten (3 breit)
    for y in range(G + 1, G + 4): P(x, y, gb0, "air"); P(x, y, gb1, "air")
# Graue Pultdaecher
for x in range(sx0, sx1 + 1):
    for (z, dy, f) in ((gb0, 0, "north"), (gb0 - 1, 1, "north"), (gb0 - 2, 1, "north"), (gb0 - 3, 2, None),
                       (gb1, 0, "south"), (gb1 + 1, 1, "south"), (gb1 + 2, 1, "south"), (gb1 + 3, 2, None)):
        if f: P(x, G + 6 + dy, z, gray_stair(), st(f))
        else: P(x, G + 6 + dy, z, gray_block())
for z in range(sz0, sz1 + 1):
    for (x, dy, f) in ((ga0, 0, "west"), (ga0 - 1, 1, "west"), (ga0 - 2, 1, "west"), (ga0 - 3, 2, None),
                       (ga1, 0, "east"), (ga1 + 1, 1, "east"), (ga1 + 2, 1, "east"), (ga1 + 3, 2, None)):
        if f: Pair(x, G + 6 + dy, z, gray_stair(), st(f))
        else: Pair(x, G + 6 + dy, z, gray_block())
# Garten im kleinen Kreuzgang: Kreuzweg, Buchs, ein Steinkreuz (Klosterfriedhof)
for x in range(ga0 + 1, ga1):
    for z in range(gb0 + 1, gb1):
        if z == (gb0 + gb1) // 2: P(x, G, z, "gravel")
        elif random.random() < .2: P(x, G + 1, z, "short_grass")
for x in range(ga0 + 2, ga1 - 1, 4):
    if abs(x - (ga0 + (ga1 - ga0) // 2)) <= 2: continue
    for z in (gb0 + 1, gb1 - 1):
        P(x, G + 1, z, "cobblestone_wall", dict(WALLP)); P(x, G + 2, z, "cobblestone_wall", dict(WALLP))
        P(x, G + 2, z, "stone_brick_wall", dict(WALLP))
        if random.random() < .6: P(x - 1, G + 2, z, "stone_button", {"face": "wall", "facing": "west", "powered": "false"})

# ======================================================================= SAKRISTEIFLUEGEL UND WESTBAU
wing(SAK[0], SAK[1], SAK[2], SAK[3])
roof_hip(SAK[0], SAK[1], SAK[2], SAK[3], EAVE)
door(SAK[0], 27, G + 1, "z", 1)                          # vom Kreuzgang
door(48, SAK[2], G + 1, "x", 2); door(48, CZ1, G + 1, "x", 2)   # in die Kirche (zwei Mauern)
door(50, SAK[3], G + 1, "x", 2)                          # zum Konvent (Nordfluegel)
for z in range(SAK[2] + 1, SAK[3]):                      # Sakristei: Paramentenschraenke
    if z % 2: P(SAK[1] - 1, G + 1, z, "dark_oak_planks"); P(SAK[1] - 1, G + 2, z, "dark_oak_trapdoor", {"facing": "west", "half": "bottom", "open": "true", "powered": "false", "waterlogged": "false"})
P(48, G + 1, 27, "lectern", {"facing": "west", "has_book": "false", "powered": "false"})
facade_windows(SAK[0], SAK[1], SAK[2], SAK[3], skip=lambda x, z: z in (SAK[2],) or x == SAK[0])
for k in range(1, 7):                                    # Treppe hinauf (Schatzkammer): Antritt z 31, Austritt z 25
    z = SAK[3] - 1 - k
    for x in (SAK[1] - 3, SAK[1] - 2):
        P(x, G + k, z, "dark_oak_stairs", st("north"))
        for y in range(G + 1, G + k): P(x, y, z, "dark_oak_planks")
        for y in range(G + k + 1, U + 1):
            if k >= 3: P(x, y, z, "air")
# 0.98: kein Gelaender mehr ums Deckenloch (Wunsch: der Zaun an der Treppe soll weg)
wing(WB[0], WB[1], WB[2], WB[3])
roof_hip(WB[0], WB[1], WB[2], WB[3], EAVE, north_open=True)   # 0.99.2: ohne Kehle an der Kirchenmauer
facade_windows(WB[0], WB[1], WB[2], WB[3], skip=lambda x, z: z == WB[2] or x == WB[1])
for z in (26, 27, 28):                                    # Durchgang von aussen in den kleinen Kreuzgang
    for y in range(G + 1, G + 5): P(WB[0], y, z, "air"); P(WB[1], y, z, "air")
door(5, WB[3], G + 1, "x", 2); door(5, QZ0, G + 1, "x", 2)   # in den Westfluegel des Konvents (zwei Mauern)
P(WB[0], G + 5, 26, "smooth_sandstone_stairs", st("north", "top")); P(WB[0], G + 5, 28, "smooth_sandstone_stairs", st("south", "top"))

# ======================================================================= WIRTSCHAFTSFLUEGEL
wx0, wx1, wz0, wz1 = WI
for x in range(wx0, wx1 + 1):
    for z in range(wz0, wz1 + 1):
        edge = x in (wx0, wx1) or z in (wz0, wz1)
        P(x, G, z, stone_floor() if not edge else plinth())
        for y in range(G + 1, G + 8): P(x, y, z, (plinth() if y == G + 1 else plaster()) if edge else "air")
corners(wx0, wx1, wz0, wz1, G + 2, G + 7)
for x in range(wx0 + 1, wx1):                             # Decke (Bild 6/7: sonst sieht man ins offene Dach)
    for z in range(wz0 + 1, wz1): P(x, G + 7, z, "spruce_planks")
roof_hip(wx0, wx1, wz0, wz1, G + 7, east_open=True)   # 0.99.2: Anschluss an den Westfluegel
for x in range(wx0 + 3, wx1 - 1, 4):
    window(x, wz0, G + 3, 2, "x"); window(x, wz1, G + 3, 2, "x")
for x in (wx0 + 11, wx0 + 21):                           # Trennwaende
    for z in range(wz0 + 1, wz1):
        for y in range(G + 1, G + 8): P(x, y, z, "calcite")
    door(x, wz0 + 6, G + 1, "z", 1)
for (x, w) in ((wx0 + 5, 3), (wx0 + 15, 2), (wx0 + 25, 2)):    # Tore nach Sueden
    door(x, wz1, G + 1, "x", w, 4)
door(wx1, 76, G + 1, "z", 2)
# Stall (Westteil): Boxen mit Zaun, Heu
for x in range(wx0 + 1, wx0 + 11):
    for z in (wz0 + 4,):
        P(x, G + 1, z, "spruce_fence", FENCE_X)
for x in range(wx0 + 1, wx0 + 11, 3):
    for z in range(wz0 + 1, wz0 + 4): P(x, G + 1, z, "spruce_fence", FENCE_Z)
    P(x + 1, G + 1, wz0 + 1, "hay_block", {"axis": "y"})
for x in range(wx0 + 1, wx0 + 11):
    if random.random() < .5: P(x, G + 1, wz1 - 1, "hay_block", {"axis": "x"})
# Brauerei (Mitte): Braukessel, Faesser
for x in range(wx0 + 13, wx0 + 20, 2):
    P(x, G + 1, wz0 + 2, "cauldron"); P(x, G + 1, wz0 + 3, "campfire", {"lit": "false", "facing": "south", "signal_fire": "false", "waterlogged": "false"}) if False else None
for x in range(wx0 + 12, wx0 + 21):
    if random.random() < .6: P(x, G + 1, wz1 - 1, "barrel", {"facing": "east", "open": "false"}); P(x, G + 2, wz1 - 1, "barrel", {"facing": "up", "open": "false"}) if random.random() < .3 else None
# Backstube und Schmiede (Ostteil)
P(wx1 - 2, G + 1, wz0 + 1, "blast_furnace", {"facing": "south", "lit": "false"}); P(wx1 - 4, G + 1, wz0 + 2, "anvil", {"facing": "east"})
P(wx1 - 5, G + 1, wz0 + 1, "smithing_table"); P(wx1 - 7, G + 1, wz0 + 1, "grindstone", {"face": "floor", "facing": "south"})
for x in (wx0 + 23, wx0 + 24, wx0 + 25):
    for y in (G + 1, G + 2, G + 3): P(x, y, wz0 + 1, "bricks")
P(wx0 + 24, G + 1, wz0 + 2, "furnace", {"facing": "south", "lit": "false"})
for y in range(G + 8, G + 15): P(wx0 + 24, y, wz0 + 1, "bricks")
# Gemuese- und Kraeutergarten suedlich davon
for x in range(wx0, wx1 + 1):
    for z in range(wz1 + 4, wz1 + 15):
        edge = x in (wx0, wx1) or z in (wz1 + 4, wz1 + 14)
        if edge:
            P(x, G + 1, z, "spruce_fence", FENCE_X if z in (wz1 + 4, wz1 + 14) else FENCE_Z)
            continue
        row = (z - wz1) % 3
        if row == 0: P(x, G, z, "coarse_dirt")
        else:
            P(x, G, z, "farmland", {"moisture": "7"})
            P(x, G + 1, z, random.choice(["wheat", "carrots", "beetroots", "potatoes"]), {"age": str(random.randint(1, 7)) if True else "0"})
for x in (wx0 + 8, wx0 + 16, wx0 + 24):                   # Gartentore (0.99.2: echte Zauntore statt Luecken)
    P(x, G + 1, wz1 + 4, "spruce_fence_gate", {"facing": "south", "in_wall": "false", "open": "false", "powered": "false"})
for k, (n, p, nb) in list(grid.items()):                  # Altersstufen gueltig halten
    nn = n.split(":")[1]
    if nn in ("beetroots",) and int(p.get("age", "0")) > 3: grid[k] = (n, {"age": "3"}, nb)

# ======================================================================= DAECHER SETZEN
place_roofs(roof_stair, roof_block, keys={k for k in ROOF if k not in CHURCH_ROOF})
place_roofs(roof_stair, roof_block, keys=CHURCH_ROOF)
# 0.99.5: Spalt zwischen Wirtschaftsfluegel und Konvent schliessen. Ueber der Ostmauer des Wirtschaftsfluegels (x = -1)
# lag kein Dach: dort gilt die hoehere Traufe des Konvents, darunter blieb ein 1 Block breiter Schlitz bis zur Mauer.
# Jetzt laeuft das Dach des Wirtschaftsfluegels bis an die Konventmauer, die Stelle darunter wird Mauerwerk, und
# zwischen Dach und Konvent-Traufe wird die Fuge mit Putz geschlossen.
_wx = WI[1]
_rs = random.getstate()                                   # Zufallsfolge danach unveraendert lassen
for z in range(WI[2], WI[3] + 1):
    hw = G + 7 + min(z - (WI[2] - 1), (WI[3] + 1) - z)        # Hoehe des Walmdachs ohne Ostwalm
    he = ROOF.get((_wx, z), hw)                                # Konvent-Traufe (oder der eigene First)
    for y in range(G + 8, hw): P(_wx, y, z, plaster())
    nb = Pget(_wx - 1, hw, z)                                  # Dachhaut wie der westliche Nachbar
    if nb is not None and nb[0] != "minecraft:air": P(_wx, hw, z, nb[0], dict(nb[1]))
    else: P(_wx, hw, z, roof_block())
    for y in range(hw + 1, he):
        if is_air(Pget(_wx, y, z)) or Pget(_wx, y, z) is None: P(_wx, y, z, plaster())
random.setstate(_rs)
# Gauben auf den Konventdaechern (Hof- und Aussenseite), Kamine
def dormer(x, z, f):
    """Gaube 3 breit auf der Dachseite, die nach f zeigt (Fenster schaut nach f)."""
    dx, dz = DIRS[f]
    h = ROOF.get((x, z))
    if h is None: return
    ax = "x" if dz else "z"
    for k in (-1, 0, 1):
        xx, zz = (x + k, z) if dz else (x, z + k)
        for y in (h, h + 1): P(xx, y, zz, "calcite" if k else ("glass_pane" if y == h + 1 else "calcite"),
                               (PANE_X if dz else PANE_Z) if (k == 0 and y == h + 1) else None)
        P(xx, h + 2, zz, roof_block() if k == 0 else roof_stair(), None if k == 0 else st("west" if (dz and k > 0) else "east" if dz else ("north" if k > 0 else "south")))
        # hinter der Gaube Dach auffuellen
        bx, bz = xx - dx, zz - dz
        for y in range(h, h + 2):
            if ROOF.get((bx, bz), 0) < h + 2: P(bx, y, bz, "calcite")
for x in range(QX0 + 6, QX1 - 5, 6):
    dormer(x, QZ0 + 1, "north"); dormer(x, QZ1 - 1, "south")
    if COURT[0] + 2 <= x <= COURT[1] - 2: dormer(x, COURT[2] - 2, "south"); dormer(x, COURT[3] + 2, "north")
for z in range(QZ0 + 12, QZ1 - 11, 6):
    dormer(QX0 + 1, z, "west"); dormer(QX1 - 1, z, "east")
    if COURT[2] + 2 <= z <= COURT[3] - 2: dormer(COURT[0] - 2, z, "east"); dormer(COURT[1] + 2, z, "west")
CHIMNEYS = [(15, 40), (51, 40), (12, 95), (40, 95), (6, 60), (60, 80), (48, 27), (5, 27)]
for (x, z) in CHIMNEYS:
    h = ROOF.get((x, z), EAVE) + 2
    for y in range(EAVE + 1, h + 1): P(x, y, z, "calcite")
    P(x, h + 1, z, "bricks"); P(x, h + 2, z, "brick_slab", SLAB_B)

# ======================================================================= AUSSENANLAGEN
def in_footprint(x, z):
    if QX0 <= x <= QX1 and QZ0 <= z <= QZ1: return True
    if CX0 - 1 <= x <= CX1 and CZ0 - 1 <= z <= CZ1: return True
    if math.hypot(x - AP_CX, z - AP_CZ) <= AP_R + .5 and x >= CX1: return True
    for (tx, tz) in TW:
        if abs(x - tx) <= 4 and abs(z - tz) <= 4: return True
    if -2 <= x <= 5 and 7 <= z <= 13: return True
    for (a0, a1, b0, b1) in (SC, SAK, WB, WI):
        if a0 <= x <= a1 and b0 <= z <= b1: return True
    if WI[0] <= x <= WI[1] and WI[3] + 4 <= z <= WI[3] + 14: return True
    return False
for x in range(BX0, BX1 + 1):
    for z in range(BZ0, BZ1 + 1):
        if in_footprint(x, z): continue
        b = Pget(x, G, z)
        if b and b[0] != "minecraft:grass_block": continue
        P(x, G, z, pick([("grass_block", .70), ("podzol", .06), ("coarse_dirt", .08), ("moss_block", .06), ("gravel", .04), ("rooted_dirt", .06)]))
        edge = x < BX0 + 3 or x > BX1 - 3 or z < BZ0 + 3 or z > BZ1 - 3
        r = random.random()
        if r < (.35 if edge else .03):
            for y in range(1, random.randint(1, 3 if edge else 2) + 1):
                Pair(x, G + y, z, random.choice(["oak_leaves", "dark_oak_leaves", "azalea_leaves", "birch_leaves"]), LEAF)
        elif r < .30:
            Pair(x, G + 1, z, random.choice(["short_grass", "short_grass", "fern", "dandelion", "poppy"]))
# Wege: zum Kirchenportal, zur Pforte, zum Westbau, um den Konvent
def path(x0, x1, z0, z1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if in_footprint(x, z): continue
            P(x, G, z, pick([("gravel", .5), ("coarse_dirt", .25), ("cobblestone", .25)]))
            b = Pget(x, G + 1, z)
            if b and (b[0].endswith("leaves") or b[0].split(":")[1] in ("short_grass", "fern", "dandelion", "poppy")): P(x, G + 1, z, "air")
path(BX0, -2, 9, 11); path(BX0, -1, 66, 68); path(BX0, -1, 26, 28)
path(-4, QX1 + 3, QZ1 + 1, QZ1 + 3); path(QX1 + 1, QX1 + 3, CZ0, QZ1 + 3); path(-4, -2, 0, QZ1 + 3)
for k, (n, p, nb) in list(grid.items()):
    if n.endswith("_leaves") and not p: grid[k] = (n, dict(LEAF), nb)
    if n in ("minecraft:grass_block", "minecraft:podzol") and not p: grid[k] = (n, {"snowy": "false"}, nb)

# ======================================================================= 0.99.2: MEHR EINRICHTUNG
# Zellen, Gaestezimmer, Truhenkammer, Kleiderkammer und Schatzkammer-Vorraum waren fast leer. Dazu kommen Tische
# (Zaun + Druckplatte), Hocker (Treppe), Truhen mit Alltagskram ("_room") und Faesser. Keine Betten (Bett-Regel).
ROOM_CHESTS = []
def deco_free(x, y, z):
    return is_air(Pget(x, y, z)) and solid(Pget(x, y - 1, z)) and is_air(Pget(x, y + 1, z))
def deco(x, y, z, name, props=None, nbt=None):
    if not deco_free(x, y, z): return False
    P(x, y, z, name, props, nbt); return True
def desk(x, y, z, chair=None, face=None):
    if deco(x, y, z, "spruce_fence", dict(FENCE_0)):
        P(x, y + 1, z, "spruce_pressure_plate", {"powered": "false"})
        if chair: deco(*chair, "spruce_stairs", st(face))
def room_chest(x, y, z, f):
    if deco(x, y, z, *chest(NAME + "_room", f)): ROOM_CHESTS.append((x, y, z, NAME + "_room", f))
def deco_barrel(x, y, z, stack=False):
    if deco(x, y, z, "barrel", {"facing": "up", "open": "false"}) and stack and is_air(Pget(x, y + 1, z)):
        P(x, y + 1, z, "barrel", {"facing": "up", "open": "false"})
_cuts = [RING[2], 49, 55, 61, 67, 73, 79, 85, RING[3] + 1]
for i, (a, b) in enumerate(zip(_cuts[:-1], _cuts[1:])):
    z1 = b - 1
    desk(62, U + 1, z1, (62, U + 1, z1 - 1), "north")                        # Ost: Zellen (Dormitorium)
    room_chest(65, U + 1, z1, "west") if i % 2 == 0 else deco_barrel(65, U + 1, z1)
    desk(4, U + 1, z1, (4, U + 1, z1 - 1), "north")                          # West: Gaestezimmer
    room_chest(1, U + 1, z1, "east") if i % 2 == 1 else deco_barrel(1, U + 1, z1)
    deco(3, U + 1, a + 2, "white_carpet"); deco(63, U + 1, a + 2, "white_carpet")
for i, (a, b) in enumerate(zip([34, 40, 46, 52], [40, 46, 52, RING[1] + 1])):  # Sued oben: Zellen
    x1 = b - 1
    desk(x1, U + 1, 95, (x1 - 1, U + 1, 95), "west")
    room_chest(x1, U + 1, 97, "west") if i % 2 == 0 else deco_barrel(x1, U + 1, 97)
# Truhenkammer (SW-Eckzimmer oben, x 1..7, z 93..99)
room_chest(1, U + 1, 95, "east"); room_chest(1, U + 1, 97, "east")
for (x, z) in ((1, 99), (2, 99), (3, 99), (1, 93)): deco_barrel(x, U + 1, z, stack=(x + z) % 2 == 0)
desk(5, U + 1, 97)
# Kleiderkammer (NO-Eckzimmer oben, x 59..65, z 35..41)
for (x, z) in ((65, 35), (64, 35), (65, 36)): deco_barrel(x, U + 1, z, stack=x == 65)
room_chest(61, U + 1, 35, "south")
for (x, z) in ((60, 37), (61, 37), (62, 37)): deco(x, U + 1, z, "white_wool")
deco(60, U + 1, 38, "white_carpet"); deco(61, U + 1, 38, "gray_carpet")
# Schatzkammer-Vorraum (EG, x 47..57, z 35..41)
room_chest(54, G + 1, 35, "south"); room_chest(56, G + 1, 35, "south")
desk(48, G + 1, 38, (48, G + 1, 39), "south"); desk(48, G + 1, 37)
deco_barrel(57, G + 1, 41, stack=True); deco_barrel(56, G + 1, 41)
print("0.99.2 Einrichtung: Truhen", len(ROOM_CHESTS))

# ======================================================================= TRUHEN
CHESTS = [  # (x, y, z, Beute, Blickrichtung)
    (SAK[1] - 1, G + 1, SAK[2] + 2, NAME, "west"),        # Sakristei
    (1, G + 1, 44, NAME, "east"),                          # Cellarium
    (18, G + 1, 99, NAME, "north"),                        # Kueche
    (32, U + 1, 35, NAME, "south"),                        # Bibliothek
    (32, U + 1, 99, NAME, "north"),                        # Abtswohnung
    (65, G + 1, 58, NAME, "west"),                         # Infirmarie
    (1, G + 1, 89, NAME, "east"),                          # Gaestesaal
    (WI[1] - 2, G + 1, WI[3] - 1, NAME, "north"),          # Schmiede
    (SAK[0] + 2, U + 1, SAK[2] + 2, NAME, "east"),         # Schatzkammer (Sakristei oben)
]
CHESTS += ROOM_CHESTS                                     # 0.99.2: einfache Truhen in den Zimmern
for (x, y, z, table, f) in CHESTS:
    P(x, y, z, *chest(table, f))
    b = Pget(x, y + 1, z)
    if b and b[0].endswith("cobweb"): P(x, y + 1, z, "air")

HEART = (33, G - 1, 38)                                    # unter dem Kapitelsaal
P(*HEART, "reinforced_deepslate")

# ======================================================================= VERFALL, EINSTURZ, VERWILDERUNG
PROTECT = set()
for (x, y, z, *_r) in CHESTS: PROTECT |= {(x, y, z), (x, y - 1, z)}
ROOF_MATS = ("brick", "granite", "red_sandstone", "mud_brick", "andesite", "stone_stairs")
def is_roof(b): return b is not None and any(k in b[0] for k in ROOF_MATS) and ("stairs" in b[0] or b[0].split(":")[1] in ("bricks", "granite", "smooth_red_sandstone"))
def in_box(x, z, bx): return bx[0] <= x <= bx[1] and bx[2] <= z <= bx[3]
CZONE = (QX1 - D, QX1 + 1, 74, 86)                         # Einsturz: Ostfluegel suedlich
OVZ = (38, BX1, 70, BZ1)                                   # Verwilderung: Suedostecke
# 1) einzelne Loecher in den Daechern (nicht ueber dem Wirtschaftsfluegel)
for _ in range(10):
    cx, cz = random.choice(list(ROOF.keys()))
    if in_box(cx, cz, (WI[0] - 1, WI[1] + 1, WI[2] - 1, WI[3] + 1)): continue
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 1):
            h = ROOF.get((x, z))
            if h is not None and is_roof(Pget(x, h, z)) and random.random() < .8: P(x, h, z, "air")
# 2) Einsturz: Dach, Gauben, Kamin, Dachboden und Obergeschoss weg; Schutt unten; Mauerkrone abgebrochen
for x in range(CZONE[0], CZONE[1] + 1):
    for z in range(CZONE[2], CZONE[3] + 1):
        top = ROOF.get((x, z), EAVE) + 5
        for y in range(EAVE + 1, top + 1):
            if Pget(x, y, z) is not None and random.random() < .96: P(x, y, z, "air")
        room = RING[1] + 1 < x < QX1
        if room:
            if random.random() < .97: P(x, EAVE, z, "air")
            if random.random() < .82: P(x, U, z, "air")
            for y in range(U + 1, EAVE):                   # Zwischenwaende oben ohne Boden: abgebrochen
                if name_at(x, y, z) in ("calcite", "smooth_quartz") and random.random() < .85: P(x, y, z, "air")
            hh = 0 if x == RING[1] + 2 else min(2, max(0, int(2.4 - abs(z - 80) * .3 + random.random())))
            for y in range(G + 1, G + 1 + hh):
                if is_air(Pget(x, y, z)): P(x, y, z, random.choice(["cobblestone", "gravel", "bricks", "calcite", "stripped_spruce_log", "granite"]))
        elif RING[1] - 2 <= x <= RING[1] and random.random() < .5:
            P(x, EAVE, z, "air")                              # ueber dem Flur faellt die Decke stellenweise
for z in range(CZONE[2] + 1, CZONE[3]):
    for y in range(EAVE - random.randint(1, 4), EAVE + 1): P(QX1, y, z, "air")
# 3) Loecher in den Holzboeden oben, kaputte Steinboeden unten
WOOD_FLOOR = ("spruce_planks", "oak_planks", "dark_oak_planks", "birch_planks", "polished_diorite", "polished_andesite")
def stairs_near(x, z): return (x <= 8 and z <= 42) or (x >= 58 and z >= 92) or in_box(x, z, (SAK[0], SAK[1], SAK[2], SAK[3])) or (x >= 58 and z <= 42)
for _ in range(70):
    x, z = random.randint(QX0 + 1, QX1 - 1), random.randint(QZ0 + 1, QZ1 - 1)
    if in_box(x, z, COURT) or stairs_near(x, z): continue
    if in_ring(x, z):                                      # Flur: hoechstens Einzelloecher am Rand, der Weg bleibt frei
        lanes = (RING[2] + 1, RING[3] - 1)
        mid = z in lanes or x in (RING[0] + 1, RING[1] - 1)
        edge_lane = z in (RING[2], RING[2] + 2, RING[3], RING[3] - 2) or x in (RING[0], RING[0] + 2, RING[1], RING[1] - 2)
        if mid or not edge_lane or random.random() < .5: continue
        cells = ((0, 0),)
    else:
        cells = ((0, 0), (1, 0), (0, 1))[:random.randint(1, 3)]
    for (dx, dz) in cells:
        b = name_at(x + dx, U, z + dz)
        if b in WOOD_FLOOR and (x + dx, U, z + dz) not in PROTECT: P(x + dx, U, z + dz, "air")
for _ in range(420):
    x, z = random.randint(WI[0], QX1 - 1), random.randint(CZ0 + 1, QZ1 - 1)
    b = name_at(x, G, z)
    if b in WOOD_FLOOR + ("stone_bricks", "smooth_stone", "smooth_quartz", "polished_diorite") and is_air(Pget(x, G + 1, z)) and (x, G, z) not in PROTECT:
        P(x, G, z, random.choice(["coarse_dirt", "gravel", "moss_block", "cobblestone", "cracked_stone_bricks", "rooted_dirt"]))
# 4) Loecher in Mauern: Trennwaende (1 x 2) und Aussenmauern (bis 2 x 2), mit Schutt davor
PLASTER = ("calcite", "smooth_quartz", "white_terracotta", "diorite")
for _ in range(400):
    x, z = random.randint(WI[0], QX1), random.randint(CZ0, QZ1)
    y = random.choice([G + 1, U + 1])
    b = name_at(x, y, z)
    if b not in PLASTER or name_at(x, y + 1, z) not in PLASTER: continue
    ew = is_air(Pget(x - 1, y, z)) and is_air(Pget(x + 1, y, z))
    ns = is_air(Pget(x, y, z - 1)) and is_air(Pget(x, y, z + 1))
    if not (ew or ns) or random.random() > .12: continue
    P(x, y, z, "air"); P(x, y + 1, z, "air")
    if y == G + 1: threshold(x, z)                        # 0.98: kein Gras im Mauerloch
    if random.random() < .5:
        k = random.choice([-1, 1])
        rx, rz = (x + k, z) if ew else (x, z + k)
        if is_air(Pget(rx, y, rz)) and solid(Pget(rx, y - 1, rz)): P(rx, y, rz, random.choice(["cobblestone", "gravel", "calcite"]))
for _ in range(18):                                        # Aussenmauern des Konvents
    side = random.choice(["n", "s", "w", "e"])
    if side in ("n", "s"):
        x, z = random.randint(QX0 + 3, QX1 - 3), QZ0 if side == "n" else QZ1
    else:
        x, z = QX0 if side == "w" else QX1, random.randint(QZ0 + 3, QZ1 - 3)
    y0 = random.choice([G + 2, U + 2])
    w = random.randint(1, 2)
    for k in range(w):
        xx, zz = (x + k, z) if side in ("n", "s") else (x, z + k)
        for y in (y0, y0 + 1):
            if name_at(xx, y, zz) in PLASTER + ("bricks", "mossy_stone_bricks", "stone_bricks"): P(xx, y, zz, "air")
def free(b): return b is None or b[0] == "minecraft:air"
# 5) Verwilderung der Suedostecke: Buesche, Farn, Moos, Ranken, Laub auf den Daechern
for x in range(OVZ[0], OVZ[1] + 1):
    for z in range(OVZ[2], OVZ[3] + 1):
        fade = min(1.0, (x - OVZ[0]) / 8.0, (z - OVZ[2]) / 8.0)      # weicher Rand
        if random.random() > fade: continue
        for y0 in (G, U):
            fl = Pget(x, y0, z)
            if not solid(fl) or not free(Pget(x, y0 + 1, z)) or (x, y0 + 1, z) in PROTECT: continue
            open_sky = all(Pget(x, y, z) is None or free(Pget(x, y, z)) for y in range(y0 + 1, 50))
            if y0 == G and fl[0].split(":")[1] in ("grass_block", "gravel", "coarse_dirt", "smooth_stone", "cobblestone", "podzol") or random.random() < .3:
                if y0 == G: P(x, y0, z, random.choice(["moss_block", "grass_block", "rooted_dirt", "moss_block"]), {"snowy": "false"} if False else None)
                if name_at(x, y0, z) == "grass_block": P(x, y0, z, "grass_block", {"snowy": "false"})
            r = random.random()
            if r < (.58 if open_sky else .30):
                hmax = 3 if open_sky else 2
                for dy in range(1, random.randint(1, hmax) + 1):
                    if free(Pget(x, y0 + dy, z)) and free(Pget(x, y0 + dy + 1, z)) or dy == 1:
                        if free(Pget(x, y0 + dy, z)):
                            P(x, y0 + dy, z, random.choice(["oak_leaves", "azalea_leaves", "flowering_azalea_leaves", "dark_oak_leaves", "birch_leaves", "oak_leaves"]), LEAF)
            elif r < .75:
                P(x, y0 + 1, z, random.choice(["fern", "short_grass", "moss_carpet", "short_grass", "flowering_azalea", "azalea"]))
        h = ROOF.get((x, z))                                  # Laub auf den Ziegeln
        if h is not None and is_roof(Pget(x, h, z)) and free(Pget(x, h + 1, z)) and random.random() < .22 * fade:
            P(x, h + 1, z, random.choice(["oak_leaves", "azalea_leaves", "moss_carpet"]), LEAF if random.random() < .7 else None)
SIDE = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
def vine_at(x, y, z, side):
    here = Pget(x, y, z)
    if here is not None and not is_air(here): return
    dx, dz = SIDE[side]
    nb = Pget(x + dx, y, z + dz)
    if not solid(nb) or nb[0].endswith("_leaves"): return
    p = {"up": "false", "north": "false", "south": "false", "east": "false", "west": "false"}; p[side] = "true"
    P(x, y, z, "vine", p)
for x in range(OVZ[0], OVZ[1] + 1):                        # Ranken in der Ecke, innen und aussen
    for z in range(OVZ[2], OVZ[3] + 1):
        for side in SIDE:
            if random.random() < .12:
                top = G + random.randint(4, 14)
                for y in range(top, G, -1): vine_at(x, y, z, side)
for x in range(QX0 - 1, QX1 + 2):                          # Efeu an den uebrigen Aussenmauern
    for (z, side) in ((QZ1 + 1, "north"), (CZ0 - 1, "south"), (QZ0 - 1, "south")):
        if random.random() < .18:
            for y in range(G + random.randint(4, 11), G, -1): vine_at(x, y, z, side)
for z in range(CZ0, QZ1 + 1):
    for (x, side) in ((QX1 + 1, "west"), (QX0 - 1, "east")):
        if random.random() < .18:
            for y in range(G + random.randint(4, 11), G, -1): vine_at(x, y, z, side)
# 6) Spinnweben (viele, vor allem in Ecken und unter Decken), Moos
CEIL = [G + 5, U - 1 + 0, U + 5, EAVE - 1, CTOP, G + 6]
for _ in range(2600):
    x, z = random.randint(WI[0], QX1 + 9), random.randint(CZ0, QZ1)
    y = random.choice(CEIL + [G + 1, U + 1])
    if not is_air(Pget(x, y, z)): continue
    walls_n = sum(1 for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)) if solid(Pget(x + dx, y, z + dz)))
    above = solid(Pget(x, y + 1, z))
    if (above and walls_n >= 1 and random.random() < .55) or (walls_n >= 2 and random.random() < .35) or (above and random.random() < .12):
        P(x, y, z, "cobweb")
for _ in range(500):
    x, z = random.randint(QX0, QX1), random.randint(CZ0, QZ1)
    for y in (G + 1, U + 1):
        if is_air(Pget(x, y, z)) and solid(Pget(x, y - 1, z)) and random.random() < .35: P(x, y, z, "moss_carpet")
# 7) Einrichtung ohne Boden darunter faellt weg (z. B. Strohlager ueber eingestuerzten Boeden)
FURN = ("hay_block", "white_wool", "white_carpet", "red_carpet", "gray_carpet", "candle", "white_candle", "lectern", "barrel",
        "bookshelf", "chiseled_bookshelf", "moss_carpet", "flower_pot", "potted_red_tulip", "brewing_stand", "cauldron",
        "crafting_table", "smoker", "furnace", "short_grass", "fern", "azalea", "flowering_azalea", "spruce_fence", "dark_oak_fence")
for k in sorted([k for k in grid], key=lambda t: t[1]):
    n, p_, nb = grid[k]
    nn = n.split(":")[1]
    below = grid.get((k[0], k[1] - 1, k[2]))
    furniture = nn in FURN or nn.endswith("_leaves") or (nn.endswith(("_stairs", "_slab")) and k[1] in (G + 1, U + 1) and ("spruce" in nn or "dark_oak" in nn))
    if furniture and (below is None or below[0] == "minecraft:air") and k[1] > G:
        grid[k] = ("minecraft:air", {}, None)
# 8) Fenster, hinter denen eine Mauer steht, werden zugemauert (Bild 1)
for k, (n, p_, nb) in list(grid.items()):
    if "pane" not in n or k[1] > EAVE - 1: continue
    x, y, z = k
    nbs = [(x, y, z - 1), (x, y, z + 1)] if p_.get("east") == "true" else [(x - 1, y, z), (x + 1, y, z)]
    if any(solid(grid.get(q)) and not grid.get(q)[0].endswith("_leaves") for q in nbs):
        grid[k] = ("minecraft:" + plaster(), {}, None)

# ======================================================================= KELLER (Schritt 2)
# Drei Ebenen unter dem Konventbau. Das Labyrinth steckt fertig ausgebrochen in der Vorlage (auch mit /place begehbar).
#   Kellerabgang (NO-Eckzimmer) -> Vorkammer (Gruft mit Countdown-Kerzen)
#   -> Ebene 1: Labyrinth 14 x 14 Zellen, Eingang Norden, Ausgang Westen (Treppe nach unten)
#   -> Ebene 2: Labyrinth 14 x 14 Zellen, Eingang Westen, Ausgang Norden (Treppe nach unten)
#   -> Gang auf die Empore der Bosshalle, Freitreppe hinab, Michaels Sockel im Sueden, Hallentruhe dahinter.
# Gaenge 3 breit, 5 hoch (Gewoelbe: oben an den Waenden umgedrehte Stufen, darunter 4 frei).
Y0 = G - 31                      # Kellerhoehen werden als "Plan-Hoehe" angegeben (Erdgeschossboden = 31)
def Y(v): return v + Y0
L1F, L2F, HF = Y(23), Y(15), Y(1)          # Boeden (Block)
MH = 5                                      # Luft in Labyrinth und Vorkammer
HTOP = Y(12)                                # oberste Luftschicht der Halle
MX0, MZ0, MN, MP = 5, 44, 14, 4             # Labyrinth: Ecke (Wandlinie), Zellen je Seite, Raster (3 Gang + 1 Wand)
def cellX(i): return MX0 + MP * i + 1
def cellZ(j): return MZ0 + MP * j + 1
VK = (31, 56, 35, 43)                       # Vorkammer innen x0, x1, z0, z1
HALL = (17, 49, 52, 84)                     # Bosshalle innen
GAL = (52, 56)                              # Empore z0, z1 (Boden Y(8))
crand = random.Random(2420)
CAIR = set()
def cair(x0, x1, y0, y1, z0, z1):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for z in range(min(z0, z1), max(z0, z1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1): CAIR.add((x, y, z))
def cpick(table):
    r, acc = crand.random(), 0
    for n, w in table:
        acc += w
        if r < acc: return n
    return table[-1][0]

def level_of(y):
    if y >= L1F - 2: return 1
    if y >= L2F: return 2
    return 3
def cmat(kind, y):
    lv = level_of(y)
    if lv == 1:
        if kind == "floor":
            return cpick([("polished_andesite", .2), ("stone_bricks", .25), ("cobblestone", .14), ("cracked_stone_bricks", .12),
                          ("mossy_cobblestone", .1), ("gravel", .06), ("coarse_dirt", .05), ("tuff", .08)])
        return cpick([("stone_bricks", .38), ("mossy_stone_bricks", .2), ("cracked_stone_bricks", .16), ("tuff_bricks", .1),
                      ("cobblestone", .07), ("andesite", .05), ("chiseled_stone_bricks", .04)])
    if lv == 2:
        if kind == "floor":
            return cpick([("deepslate_tiles", .28), ("cobbled_deepslate", .22), ("cracked_deepslate_tiles", .16), ("tuff", .12),
                          ("gravel", .08), ("polished_deepslate", .14)])
        return cpick([("deepslate_bricks", .34), ("cracked_deepslate_bricks", .2), ("tuff_bricks", .18), ("cobbled_deepslate", .14),
                      ("polished_tuff", .06), ("deepslate_tiles", .08)])
    if kind == "floor":
        return cpick([("polished_deepslate", .55), ("deepslate_tiles", .3), ("cracked_deepslate_tiles", .15)])
    return cpick([("deepslate_bricks", .4), ("polished_deepslate", .3), ("deepslate_tiles", .15), ("cracked_deepslate_bricks", .1),
                  ("chiseled_deepslate", .05)])
def vault_stair(y):
    lv = level_of(y)
    if lv == 1: return cpick([("stone_brick_stairs", .7), ("mossy_stone_brick_stairs", .3)])
    if lv == 2: return cpick([("deepslate_brick_stairs", .6), ("tuff_brick_stairs", .4)])
    return "polished_deepslate_stairs"

# ---- Labyrinth-Generator (wie MazeGenerator.java: Tiefensuche, gern geradeaus, ein paar Rundwege)
DXZ = [(1, 0), (0, 1), (-1, 0), (0, -1)]   # 0 Ost, 1 Sued, 2 West, 3 Nord
class Maze:
    def __init__(self, n, seed, entry, loops):
        self.n = n
        self.east = [[False] * n for _ in range(n)]
        self.south = [[False] * n for _ in range(n)]
        r = random.Random(seed)
        seen = [[False] * n for _ in range(n)]
        stack = [(entry[0], entry[1], -1)]
        seen[entry[0]][entry[1]] = True
        while stack:
            i, j, last = stack[-1]
            dirs = [0, 1, 2, 3]; r.shuffle(dirs)
            if last >= 0 and r.random() < .25:
                dirs.remove(last); dirs.insert(0, last)
            for d in dirs:
                ni, nj = i + DXZ[d][0], j + DXZ[d][1]
                if 0 <= ni < n and 0 <= nj < n and not seen[ni][nj]:
                    self.open(i, j, d); seen[ni][nj] = True; stack.append((ni, nj, d)); break
            else:
                stack.pop()
        extra = round(loops * n * n)
        while extra > 0:
            i, j, d = r.randrange(n), r.randrange(n), r.randrange(2)
            if d == 0 and i < n - 1 and not self.east[i][j]: self.east[i][j] = True; extra -= 1
            elif d == 1 and j < n - 1 and not self.south[i][j]: self.south[i][j] = True; extra -= 1
    def open(self, i, j, d):
        ni, nj = i + DXZ[d][0], j + DXZ[d][1]
        if not (0 <= ni < self.n and 0 <= nj < self.n): return
        if d == 0: self.east[i][j] = True
        elif d == 1: self.south[i][j] = True
        elif d == 2: self.east[ni][j] = True
        else: self.south[i][nj] = True
    def is_open(self, i, j, d):
        ni, nj = i + DXZ[d][0], j + DXZ[d][1]
        if not (0 <= ni < self.n and 0 <= nj < self.n): return False
        return [self.east[i][j] if d == 0 else None, self.south[i][j] if d == 1 else None,
                self.east[ni][j] if d == 2 else None, self.south[i][nj] if d == 3 else None][d]
    def degree(self, i, j): return sum(self.is_open(i, j, d) for d in range(4))
    def dist(self, start):
        D = {start: 0}; q = [start]
        for c in q:
            for d in range(4):
                if self.is_open(c[0], c[1], d):
                    nb = (c[0] + DXZ[d][0], c[1] + DXZ[d][1])
                    if nb not in D: D[nb] = D[c] + 1; q.append(nb)
        return D
    def bits(self):    # fuer den Plugin-Bauplan: erst east (i * n + j), dann south
        n = self.n
        return "".join("1" if self.east[i][j] else "0" for i in range(n) for j in range(n)) + \
               "".join("1" if self.south[i][j] else "0" for i in range(n) for j in range(n))

# Ebenen: Eingang, Ausgang (Zelle, Seite), Kammern (2 x 2 Zellen, linke obere Zelle)
LEVELS = [
    {"floor": L1F, "seed": 24221, "entry": ((11, 0), 3), "exit": ((0, 13), 2), "rooms": [(3, 4), (8, 9)], "kind": ["ossuary", "ossuary"]},
    {"floor": L2F, "seed": 24227, "entry": ((0, 12), 2), "exit": ((9, 0), 3), "rooms": [(9, 6), (2, 7)], "kind": ["crypt", "crypt"]},
]
MAZE_LOOPS = .08
MAZE_CHESTS = []      # (x, y, z, facing)
MAZES = []
for L in LEVELS:
    m = Maze(MN, L["seed"], L["entry"][0], MAZE_LOOPS)
    for (i, j) in L["rooms"]:
        m.east[i][j] = m.east[i][j + 1] = m.south[i][j] = m.south[i + 1][j] = True
    MAZES.append(m)
    F = L["floor"]
    for i in range(MN):
        for j in range(MN):
            cair(cellX(i), cellX(i) + 2, F + 1, F + MH, cellZ(j), cellZ(j) + 2)
            if i < MN - 1 and m.east[i][j]: cair(MX0 + MP * (i + 1), MX0 + MP * (i + 1), F + 1, F + MH, cellZ(j), cellZ(j) + 2)
            if j < MN - 1 and m.south[i][j]: cair(cellX(i), cellX(i) + 2, F + 1, F + MH, MZ0 + MP * (j + 1), MZ0 + MP * (j + 1))
    for (i, j) in L["rooms"]:          # Kammer: auch der Pfeiler in der Mitte faellt
        cair(MX0 + MP * (i + 1), MX0 + MP * (i + 1), F + 1, F + MH, MZ0 + MP * (j + 1), MZ0 + MP * (j + 1))
    for (c, side) in (L["entry"], L["exit"]):
        i, j = c
        if side == 3: cair(cellX(i), cellX(i) + 2, F + 1, F + MH, MZ0, MZ0)
        elif side == 2: cair(MX0, MX0, F + 1, F + MH, cellZ(j), cellZ(j) + 2)
        elif side == 1: cair(cellX(i), cellX(i) + 2, F + 1, F + MH, MZ0 + MP * MN, MZ0 + MP * MN)
        else: cair(MX0 + MP * MN, MX0 + MP * MN, F + 1, F + MH, cellZ(j), cellZ(j) + 2)

# ---- Vorkammer (Gruft) und Kellerabgang aus dem NO-Eckzimmer (hinab nach Westen)
cair(VK[0], VK[1], L1F + 1, L1F + MH, VK[2], VK[3])
STEPS = []     # (x, y, z, Blickrichtung beim Hinaufgehen)
for k in range(1, 8):
    x = 64 - k
    for z in (35, 36, 37):
        STEPS.append((x, G - k, z, "east"))
        top = G + 5 if x >= 59 else G + 1 - k + 3
        cair(x, x, G + 1 - k, top, z, z)
cair(64, 65, G + 1, G + 3, 35, 37)              # Antritt
# ---- Ebene 1 -> Ebene 2 (Westen, ausserhalb des Konvents)
for k in range(1, 8):
    x = MX0 - k
    for z in (97, 98, 99):
        STEPS.append((x, L1F - k, z, "east"))
        cair(x, x, L1F + 1 - k, L1F + 4 - k, z, z)
cair(-6, -3, L2F + 1, L2F + MH, 93, 99)          # Podest
cair(-2, MX0 - 1, L2F + 1, L2F + MH, 93, 95)     # Gang zum Eingang von Ebene 2
# ---- Ebene 2 -> Empore der Bosshalle (Norden hinab, dann Gang nach Sueden)
for k in range(1, 7):
    z = MZ0 - k
    for x in (42, 43, 44):
        STEPS.append((x, L2F - k, z, "south"))
        cair(x, x, L2F + 1 - k, L2F + 4 - k, z, z)
cair(38, 44, Y(9), Y(12), 34, 37)               # Podest
cair(38, 40, Y(9), Y(12), 38, HALL[2] - 1)      # Gang bis in die Halle
# ---- Bosshalle
cair(HALL[0], HALL[1], HF + 1, HTOP, HALL[2], HALL[3])

# ---- Schale: alles im Abstand 2 um die Luft wird Mauerwerk (nur wo noch Erde/Fundament ist)
GROUND = {None, "minecraft:stone", "minecraft:dirt", "minecraft:grass_block"}
shell = set()
for (x, y, z) in CAIR:
    for dx in (-2, -1, 0, 1, 2):
        for dy in (-2, -1, 0, 1, 2):
            for dz in (-2, -1, 0, 1, 2):
                q = (x + dx, y + dy, z + dz)
                if q not in CAIR and q[1] < G: shell.add(q)
for (x, y, z) in sorted(shell):
    b = Pget(x, y, z)
    if (b[0] if b else None) not in GROUND: continue
    kind = "floor" if (x, y + 1, z) in CAIR else "ceil" if (x, y - 1, z) in CAIR else "wall"
    P(x, y, z, cmat(kind, y))
for (x, y, z) in CAIR: P(x, y, z, "air")
for (x, y, z, f) in STEPS:
    lv = level_of(y)
    P(x, y, z, "stone_brick_stairs" if lv == 1 else "deepslate_brick_stairs" if lv == 2 else "polished_deepslate_stairs", st(f))
# Bruestung am Deckenloch im Eckzimmer (Antritt im Osten bleibt frei)
for x in range(59, 64):
    P(x, G + 1, 38, "stone_brick_wall", {"up": "false" if 59 < x < 63 else "true", "east": "low", "west": "low",
                                        "north": "none", "south": "none", "waterlogged": "false"})
for x in range(59, 66):
    for z in range(38 if x >= 64 else 39, 42):
        for y in (G + 1, G + 2):
            b = Pget(x, y, z)
            if b and b[0] != "minecraft:stone_brick_wall": P(x, y, z, "air")
P(64, G + 1, 38, "air"); P(65, G + 1, 38, "air")

# ---- Gewoelbe: oberste Luftschicht an den Waenden umgedrehte Stufen (4 Bloecke darunter frei)
for (x, y, z) in sorted(CAIR):
    if y >= G or any((x, y - k, z) not in CAIR for k in range(1, 5)): continue
    if (x, y + 1, z) in CAIR: continue
    walls_ = [d for d, (dx, dz) in (("east", (1, 0)), ("west", (-1, 0)), ("south", (0, 1)), ("north", (0, -1)))
              if (x + dx, y, z + dz) not in CAIR]
    if not walls_ or (len(walls_) == 2 and OPP[walls_[0]] == walls_[1]) or len(walls_) > 2: continue
    P(x, y, z, vault_stair(y), st(walls_[0], "top"))

# ---- Labyrinth einrichten: Truhen in Sackgassen, Schmuck, Laternen, Spinnweben, Kammern
def back_block(i, j, d):          # mittlerer Block an der Rueckwand einer Sackgasse mit Ausgang d
    cx, cz = cellX(i) + 1, cellZ(j) + 1
    return cx - DXZ[d][0], cz - DXZ[d][1]
for L, m in zip(LEVELS, MAZES):
    F = L["floor"]
    room_cells = {(i + a, j + b) for (i, j) in L["rooms"] for a in (0, 1) for b in (0, 1)}
    reserved = room_cells | {L["entry"][0], L["exit"][0]}
    D = m.dist(L["entry"][0])
    ends = []
    for i in range(MN):
        for j in range(MN):
            if (i, j) in reserved or m.degree(i, j) != 1: continue
            d = [k for k in range(4) if m.is_open(i, j, k)][0]
            ends.append((D[(i, j)], i, j, d))
    ends.sort(reverse=True)
    chosen = []
    for (dist_, i, j, d) in ends:
        if len(chosen) >= 3: break
        if dist_ < MN: continue
        if all(abs(i - a) + abs(j - b) >= 5 for (_, a, b, _) in chosen): chosen.append((dist_, i, j, d))
    assert len(chosen) == 3, chosen
    for (_, i, j, d) in chosen:
        x, z = back_block(i, j, d)
        f = {0: "east", 1: "south", 2: "west", 3: "north"}[d]
        P(x, F + 1, z, *chest(NAME + "_maze", f))
        MAZE_CHESTS.append((x, F + 1, z, f))
        P(x, F + 2, z, *candle(crand.randint(1, 3)))
    used = {(i, j) for (_, i, j, _) in chosen}
    for (_, i, j, d) in ends:                            # uebrige Sackgassen: Gebeine, erloschene Kerzen
        if (i, j) in used or crand.random() < .3: continue
        x, z = back_block(i, j, d)
        r = crand.random()
        if r < .35: P(x, F + 1, z, "skeleton_skull", {"powered": "false", "rotation": str(crand.randrange(16))})
        elif r < .65:
            P(x, F + 1, z, "bone_block", {"axis": crand.choice("xz")})
            P(x, F + 2, z, "skeleton_skull", {"powered": "false", "rotation": str(crand.randrange(16))})
        else: P(x, F + 1, z, *candle(crand.randint(1, 3)))
        for k in (-1, 1):                                    # Spinnweben in den oberen Ecken
            ex, ez = x + DXZ[(d + 1) % 4][0] * k, z + DXZ[(d + 1) % 4][1] * k
            if crand.random() < .6 and Pget(ex, F + 4, ez) and Pget(ex, F + 4, ez)[0] == "minecraft:air": P(ex, F + 4, ez, "cobweb")
    for i in range(MN):
        for j in range(MN):
            cx, cz = cellX(i) + 1, cellZ(j) + 1
            r = crand.random()
            if (i, j) in room_cells: continue
            if r < .09: P(cx, F + MH, cz, "soul_lantern", {"hanging": "true", "waterlogged": "false"})
            elif r < .30: P(cx, F + MH, cz, "cobweb")
            elif r < .40:                                   # Kies- und Moosflecken
                for _ in range(3):
                    fx, fz = cellX(i) + crand.randrange(3), cellZ(j) + crand.randrange(3)
                    if Pget(fx, F + 1, fz)[0] == "minecraft:air": P(fx, F, fz, crand.choice(["gravel", "moss_block", "coarse_dirt"]))
    for (i, j), kind in zip(L["rooms"], L["kind"]):          # Kammern 7 x 7 (Plaetze fuer die Statuen in Schritt 3)
        x0, z0 = cellX(i), cellZ(j)
        cx, cz = x0 + 3, z0 + 3
        P(cx, F + MH, cz, "chain", {"axis": "y", "waterlogged": "false"})
        P(cx, F + MH - 1, cz, "soul_lantern" if F == L2F else "lantern", {"hanging": "true", "waterlogged": "false"})
        for (ax, az) in ((x0, z0), (x0 + 6, z0), (x0, z0 + 6), (x0 + 6, z0 + 6)):
            if Pget(ax, F + 1, az)[0] != "minecraft:air": continue
            if kind == "ossuary":
                P(ax, F + 1, az, "bone_block", {"axis": "y"})
                P(ax, F + 2, az, "skeleton_skull", {"powered": "false", "rotation": str(crand.randrange(16))})
            else:
                P(ax, F + 1, az, "chiseled_tuff")
                P(ax, F + 2, az, *candle(crand.randint(2, 4)))
        for x in range(x0, x0 + 7):                           # Boden der Kammer: Mosaik
            for z in range(z0, z0 + 7):
                if Pget(x, F + 1, z)[0] in ("minecraft:air",) or Pget(x, F + 1, z)[0].endswith(("bone_block", "chiseled_tuff")):
                    ring = max(abs(x - cx), abs(z - cz))
                    if F == L1F: P(x, F, z, "chiseled_stone_bricks" if ring == 0 else "polished_andesite" if ring == 1 else "stone_bricks")
                    else: P(x, F, z, "chiseled_deepslate" if ring == 0 else "polished_tuff" if ring == 1 else "deepslate_tiles")

# ---- Vorkammer einrichten: Pfeiler, Sarkophage, Kerzentisch (Countdown)
VK_CANDLES = []
for x in (36, 41, 46, 51):
    for z in (37, 41):
        for y in range(L1F + 1, L1F + MH + 1): P(x, y, z, "chiseled_stone_bricks" if y in (L1F + 1, L1F + MH) else "stone_bricks")
def sarcophagus(x0, z0):
    for x in (x0, x0 + 1):
        P(x, L1F + 1, z0, "polished_andesite")
        P(x, L1F + 2, z0, "smooth_stone_slab", SLAB_B)
for x in (33, 38, 43, 48):
    sarcophagus(x, 35)
for x in (33, 38):
    sarcophagus(x, 42)
for x in range(42, 46):                                       # Kerzentisch mitten im Raum
    P(x, L1F + 1, 39, "chiseled_stone_bricks")
    P(x, L1F + 2, 39, *candle(3, lit=True))
    VK_CANDLES.append((x, L1F + 2, 39))
for (x, z) in ((36, 38), (41, 38), (46, 38), (51, 38), (36, 40), (41, 40), (46, 40), (51, 40)):   # Kerzen am Pfeilerfuss
    P(x, L1F + 1, z, *candle(crand.randint(1, 3), lit=True))
    VK_CANDLES.append((x, L1F + 1, z))
for x in (49, 53):                                             # Bogen ueber dem Labyrintheingang
    P(x, L1F + 1, 43, "chiseled_stone_bricks"); P(x, L1F + 2, 43, "stone_brick_wall", dict(WALLP))
for (x, z) in ((32, 36), (55, 43), (31, 43), (56, 38)):
    P(x, L1F + MH, z, "cobweb")

# ---- Gang und Empore
for z in range(34, HALL[2]):
    if z % 4 == 2 and Pget(39, Y(12), z)[0] == "minecraft:air":
        P(39, Y(12), z, "soul_lantern", {"hanging": "true", "waterlogged": "false"})
# ---- Bosshalle einrichten
hx0, hx1, hz0, hz1 = HALL
for x in range(hx0, hx1 + 1):                                  # Boden: Rautenmuster, Mittelgang aus Kalzit
    for z in range(hz0, hz1 + 1):
        P(x, HF, z, "polished_deepslate" if (x + z) % 2 else "deepslate_tiles")
for z in range(GAL[1] + 7, hz1 - 1):
    for x in (32, 33, 34): P(x, HF, z, "calcite")
    P(31, HF, z, "gold_block" if z % 6 == 0 else "polished_blackstone"); P(35, HF, z, "gold_block" if z % 6 == 0 else "polished_blackstone")
for x in range(hx0, hx1 + 1):                                  # Empore (Boden Y(8)) mit Bruestung
    for z in range(GAL[0], GAL[1] + 1): P(x, Y(8), z, "polished_deepslate")
    if not 31 <= x <= 35: P(x, Y(9), GAL[1], "deepslate_brick_wall", {"up": "true", "east": "low", "west": "low", "north": "none", "south": "none", "waterlogged": "false"})
for x in (19, 23, 27, 39, 43, 47):                             # Stuetzen unter der Empore
    for y in range(HF + 1, Y(8)): P(x, y, GAL[1], "quartz_pillar", {"axis": "y"})
for k in range(1, 7):                                          # Freitreppe hinab nach Sueden
    z = GAL[1] + k
    for x in range(31, 36):
        P(x, Y(8) - k, z, "polished_deepslate_stairs", st("north"))
        for y in range(HF + 1, Y(8) - k): P(x, y, z, "polished_deepslate")
    for x in (30, 36):                                         # Treppenwangen
        for y in range(HF + 1, Y(8) - k + 1): P(x, y, z, "polished_deepslate_bricks" if False else "deepslate_bricks")
        P(x, Y(8) - k + 1, z, "deepslate_brick_wall", dict(WALLP))
for x in (21, 27, 39, 45):                                     # Saeulen
    for z in (61, 67, 73, 79):
        P(x, HF + 1, z, "chiseled_deepslate")
        for y in range(HF + 2, HTOP): P(x, y, z, "quartz_pillar", {"axis": "y"})
        P(x, HTOP, z, "chiseled_quartz_block")
        for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            P(x + dx, HF + 1, z + dz, *candle(crand.randint(1, 3), lit=True)) if crand.random() < .35 else None
# Michaels Sockel (2 hoch) im Sueden, Blick nach Norden zur Treppe
for x in range(30, 37):
    for z in range(75, 82): P(x, HF + 1, z, "chiseled_deepslate" if x in (30, 36) or z in (75, 81) else "polished_deepslate")
for x in range(31, 36):
    for z in range(76, 81): P(x, HF + 2, z, "gold_block" if (x, z) in ((31, 76), (35, 76), (31, 80), (35, 80)) else "calcite")
BOSS_SOCKET = (33, HF + 2, 78)
for (x, z) in ((30, 75), (36, 75), (30, 81), (36, 81)): P(x, HF + 2, z, *candle(4, lit=True))
HALL_CHEST = (33, HF + 1, 83)
P(*HALL_CHEST, *chest(NAME + "_treasure", "north"))
for x in (31, 35): P(x, HF + 1, 83, "chiseled_quartz_block"); P(x, HF + 2, 83, *candle(3, lit=True))
for y in range(HF + 3, HF + 11):                               # Kreuz an der Suedwand
    P(33, y, hz1 + 1, "gold_block" if y in (HF + 7,) else "calcite")
for x in (31, 32, 34, 35): P(x, HF + 7, hz1 + 1, "calcite")
P(33, HF + 7, hz1 + 1, "gold_block")
for z in (64, 70):                                             # Laternen ueber dem Mittelgang
    P(33, HTOP, z, "chain", {"axis": "y", "waterlogged": "false"}); P(33, HTOP - 1, z, "lantern", {"hanging": "true", "waterlogged": "false"})
for _ in range(40):                                            # Spinnweben unter der Decke
    x, z = crand.randint(hx0, hx1), crand.randint(hz0, hz1)
    if Pget(x, HTOP, z)[0] == "minecraft:air": P(x, HTOP, z, "cobweb")

# ======================================================================= SCHWEBENDE BLOECKE
NEIGH = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if 0 < abs(a) + abs(b) + abs(c) <= 2]   # Flaechen und Kanten
def remove_floating():
    filled = {k for k, v in grid.items() if v[0] != "minecraft:air"}
    seen = {k for k in filled if k[1] <= G}
    stack = list(seen)
    while stack:
        x, y, z = stack.pop()
        for d in NEIGH:
            n = (x + d[0], y + d[1], z + d[2])
            if n in filled and n not in seen:
                seen.add(n); stack.append(n)
    gone = filled - seen
    if os.environ.get("FLOATDBG"):
        from collections import Counter
        print(Counter(grid[k][0] for k in gone).most_common(12))
        print(sorted(set((k[0] - OX, k[1] - G, k[2] - OZ) for k in gone))[:40])
    for k in gone: del grid[k]
    return len(gone)
# ======================================================================= STATUEN-SOCKEL (Schritt 3, 0.23.0)
# 2 oben (Klosterkirche vor dem Hochaltar, Garten-Innenhof am Brunnen), 3 im Keller (Ebene 1: beide Beinhaeuser,
# Ebene 2: die oestliche Krypta). Bauplan: "block" ist der Sockel unter den Fuessen.
SOCKETS = []
def plinth_at(x, y, z, top, stair, facing, variant):
    """Sockel (1 hoch) mit Stufen ringsum; die Statue schaut nach `facing`. `variant`: feste Figur (3 Raphael, 4 Gabriel, 5 Camael)."""
    P(x, y, z, top)
    for (dx, dz, f) in ((-1, 0, "east"), (1, 0, "west"), (0, -1, "south"), (0, 1, "north")):
        b = Pget(x + dx, y, z + dz)
        if b is None or b[0].split(":")[1] in NONSOLID or b[0].endswith("_carpet"):
            P(x + dx, y, z + dz, stair, st(f))
    for yy in range(y + 1, y + 5):                          # Kopffreiheit ueber dem Sockel
        if Pget(x, yy, z) and not is_air(Pget(x, yy, z)): P(x, yy, z, "air")
    SOCKETS.append(((x, y, z), facing, variant))
# oben: Kirche, Mittelgang vor den Altarstufen, Blick nach Westen zum Portal – Gabriel (V4)
plinth_at(CX1 - 3, G + 1, AP_CZ, "chiseled_quartz_block", "smooth_quartz_stairs", "west", 4)
# oben: Innenhof, auf der Brunnensaeule (0.23.1) statt der Steinstufe obendrauf, Blick nach Osten – Raphael (V3)
P(hx, G + 3, hz, "air")
for yy in range(G + 4, G + 8): P(hx, yy, hz, "air")
SOCKETS.append(((hx, G + 2, hz), "east", 3))
# Keller: Kammermitte (dort steht kein Pfeiler), Haengelaterne weg, dafuer zwei Laternen am Rand
for lv, rooms, facing, figs in ((0, [(3, 4), (8, 9)], ["north", "north"], [3, 5]), (1, [(9, 6)], ["west"], [5])):
    F = LEVELS[lv]["floor"]
    for (i, j), f, fig in zip(rooms, facing, figs):
        x0, z0 = cellX(i), cellZ(j)
        cx, cz = x0 + 3, z0 + 3
        for y in (F + MH - 1, F + MH): P(cx, y, cz, "air")
        lan = "lantern" if lv == 0 else "soul_lantern"
        for (lx, lz) in ((x0 + 1, z0 + 1), (x0 + 5, z0 + 5)):
            if is_air(Pget(lx, F + MH, lz)): P(lx, F + MH, lz, lan, {"hanging": "true", "waterlogged": "false"})
        if lv == 0: plinth_at(cx, F + 1, cz, "chiseled_stone_bricks", "polished_andesite_stairs", f, fig)
        else: plinth_at(cx, F + 1, cz, "chiseled_tuff_bricks", "polished_tuff_stairs", f, fig)
# Erster Sockel = Erkennungsmarke des Klosters (SiteType: CHISELED_TUFF_BRICKS): die Krypta auf Ebene 2 nach vorn
SOCKETS.insert(0, SOCKETS.pop())

print("schwebende Bloecke entfernt:", remove_floating())

# ======================================================================= 0.98: RESTE IM EINGESTUERZTEN TEIL
# Im Einsturzbereich blieben Brettstuecke, Putzbloecke und Laub stehen, die nur noch ueber eine Kante an etwas hingen
# und in der Luft zu schweben schienen. Hier zaehlt nur Halt ueber Flaechen: Was im Bereich nicht ueber volle
# Nachbarflaechen mit dem Boden oder dem stehenden Bau ausserhalb verbunden ist, faellt weg; Laub, Ranken und
# Spinnweben bleiben nur direkt an etwas Festem (Laub hoechstens 2 Bloecke weit).
import fix_shapes as fs
def clear_ruin_leftovers(box, margin=2):
    x0, x1, z0, z1 = box[0] - margin + OX, box[1] + margin + OX, box[2] - margin + OZ, box[3] + margin + OZ
    inside = lambda k: x0 <= k[0] <= x1 and z0 <= k[2] <= z1 and k[1] > G
    SOFT = ("leaves", "vine", "cobweb", "carpet", "candle", "short_grass", "fern", "azalea", "lantern", "chain", "torch")
    soft = lambda b: any(t in b[0] for t in SOFT)
    filled = {k for k, v in grid.items() if v[0] != "minecraft:air"}
    region = {k for k in filled if inside(k)}
    struct = {k for k in region if not soft(grid[k])}
    held = set()
    stack = []
    for k in struct:
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (k[0] + d[0], k[1] + d[1], k[2] + d[2])
            if n in filled and not inside(n) and not soft(grid[n]):
                held.add(k); stack.append(k); break
    while stack:
        x, y, z = stack.pop()
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + d[0], y + d[1], z + d[2])
            if n in struct and n not in held:
                held.add(n); stack.append(n)
    gone = struct - held
    for k in gone: grid[k] = ("minecraft:air", {}, None)
    anchor = lambda n: n in grid and grid[n][0] != "minecraft:air" and not soft(grid[n]) and (n in held or not inside(n))
    keep, frontier = set(), []
    for k in region - struct:
        if any(anchor((k[0] + d[0], k[1] + d[1], k[2] + d[2])) for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
            keep.add(k); frontier.append((k, 0))
    while frontier:
        (x, y, z), dd = frontier.pop()
        if dd >= 2: continue
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + d[0], y + d[1], z + d[2])
            if n in region and n not in struct and n not in keep and "leaves" in grid[n][0]:
                keep.add(n); frontier.append((n, dd + 1))
    soft_gone = (region - struct) - keep
    for k in soft_gone: grid[k] = ("minecraft:air", {}, None)
    return len(gone), len(soft_gone)
print("Einsturz-Reste entfernt (fest, lose):", clear_ruin_leftovers(CZONE))
fs.fix(grid)
fs.fix_stairs(grid)                                       # 0.99.2: fehlende erste/letzte Stufen

# ======================================================================= 0.99.5: TRUHEN FALLEN AUF DEN BODEN
# Im Einsturz (Ostfluegel) brach der Boden des Obergeschosses unter einer Zimmertruhe weg, die Truhe schwebte.
# Jede Truhe ohne festen Block darunter faellt jetzt bis auf den naechsten festen Block (Boden, Schutt).
_dropped = 0
for i, (x, y, z, t, f) in enumerate(CHESTS):
    gx, gz = x + OX, z + OZ
    if solid(grid.get((gx, y - 1, gz))): continue
    chest_state = grid.get((gx, y, gz))
    grid[(gx, y, gz)] = ("minecraft:air", {}, None)
    ny = y - 1
    while ny > G + 1 and not solid(grid.get((gx, ny - 1, gz))): ny -= 1
    grid[(gx, ny, gz)] = chest_state
    CHESTS[i] = (x, ny, z, t, f)
    _dropped += 1
    print("  Truhe gefallen:", (x, y, z), "->", ny)
print("0.99.5 Truhen auf den Boden gefallen:", _dropped)

# ======================================================================= LUECKEN FUELLEN
_xs, _ys, _zs = zip(*grid.keys())
_filled = 0
for x in range(0, max(_xs) + 1):
    for z in range(0, max(_zs) + 1):
        for y in range(0, max(_ys) + 1):
            if (x, y, z) in grid: continue
            if y > G: n, p = "air", None
            elif y == G: n, p = "grass_block", {"snowy": "false"}
            elif y >= G - 2: n, p = "dirt", None
            else: n, p = "stone", None
            grid[(x, y, z)] = ("minecraft:" + n, dict(p or {}), None)
            _filled += 1
print("Luecken gefuellt:", _filled)

# ======================================================================= NACH OBEN SCHIEBEN (Keller unter y = 0)
YSH = max(0, -min(k[1] for k in grid))
grid = {(x, y + YSH, z): v for (x, y, z), v in grid.items()}
print("Vorlage um", YSH, "nach oben geschoben (Keller)")

# ======================================================================= SPEICHERN
for _k, (_n, _p, _nb) in grid.items():
    assert _n != "minecraft:lava", _k
    assert not _n.endswith("_bed"), _k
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
    "terrain_adaptation": "none",
    "start_pool": f"{NS}:nether_marker/start", "size": 1,   # 0.48.1: nur Markierung (sonst baut Vanilla vor dem Plugin-Start roh an den Spawn)
    "start_height": {"absolute": -(G + YSH)}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
    "max_distance_from_center": 116, "use_expansion_hack": False})
wj(f"data/{NS}/worldgen/template_pool/{NAME}/start.json", {"fallback": "minecraft:empty", "elements": [
    {"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{NAME}",
                              "projection": "rigid", "processors": f"{NS}:{NAME}_decay",
                              "override_liquid_settings": "ignore_waterlogging"}}]})
def rule(src, dst, prob):
    return {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": f"minecraft:{src}", "probability": prob},
            "location_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": f"minecraft:{dst}"}
wj(f"data/{NS}/worldgen/processor_list/{NAME}_decay.json", {"processors": [{"processor_type": "minecraft:rule", "rules": [
    rule("stone_bricks", "mossy_stone_bricks", .20), rule("stone_bricks", "cracked_stone_bricks", .12),
    rule("cobblestone", "mossy_cobblestone", .30)]}]})
ss = f"{dp}/data/{NS}/worldgen/structure_set/{NAME}.json"
if NATURAL:
    # Werte wie im Datapack seit 0.24 (Schritt 4)
    wj(f"data/{NS}/worldgen/structure_set/{NAME}.json", {"structures": [{"structure": f"{NS}:{NAME}", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 64, "separation": 40, "salt": 905173361,
                      "exclusion_zone": {"other_set": f"{NS}:ruined_chapel", "chunk_count": 10}}})
elif os.path.exists(ss):
    os.remove(ss)

# 0.33 (Phase 5, Schritt 3, NE3): Nether-Kloster am Boden. Gleiche Vorlage, eigenes Raster (~580 Bloecke, mind. 20 Chunks
# Abstand, nicht naeher als 8 Chunks an einer Nether-Kirche), Nether-Biome ohne Basaltdeltas. Die Hoehe ist egal: das
# Plugin sucht den Boden selbst.
wj(f"data/{NS}/worldgen/structure/nether_monastery.json", {
    "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/nether_monastery", "step": "surface_structures",
    "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}}, "terrain_adaptation": "none",
    "start_pool": f"{NS}:nether_marker/start", "size": 1, "start_height": {"absolute": 64},   # 0.33.1: nur Markierung, das Plugin baut selbst
    "max_distance_from_center": 116, "use_expansion_hack": False})
wj(f"data/{NS}/worldgen/structure_set/nether_monastery.json", {"structures": [{"structure": f"{NS}:nether_monastery", "weight": 1}],
    "placement": {"type": "minecraft:random_spread", "spacing": 36, "separation": 20, "salt": 905211487,
                  "exclusion_zone": {"other_set": f"{NS}:nether_chapel", "chunk_count": 8}}})
wj(f"data/{NS}/tags/worldgen/biome/has_structure/nether_monastery.json", {"values": [
    "minecraft:nether_wastes", "minecraft:crimson_forest", "minecraft:warped_forest", "minecraft:soul_sand_valley"]})
wj(f"data/{NS}/tags/worldgen/biome/has_structure/{NAME}.json", {"replace": False, "values": [
    "#minecraft:is_forest", "#minecraft:is_taiga",
    {"id": "minecraft:windswept_forest", "required": False}, {"id": "minecraft:pale_garden", "required": False},
    "minecraft:meadow", "minecraft:plains", "minecraft:sunflower_plains"]})

def tp(x, y, z): return [x + OX, y + YSH, z + OZ]
def face(f): return {"north": [0, -1], "south": [0, 1], "east": [1, 0], "west": [-1, 0]}[f]
layout = {
    "size": list(size),
    "heart": tp(*HEART),
    "sockets": [{"block": tp(*b), "facing": face(f), "kind": "engel", "variant": v} for (b, f, v) in SOCKETS],   # 2 oben, 3 im Keller
    "candles": [tp(*c) for c in VK_CANDLES],
    "smalls": [],
    "chests": [{"pos": tp(x, y, z), "loot": f"{NS}:chests/{t}", "facing": face(f)} for (x, y, z, t, f) in CHESTS]
              + [{"pos": tp(x, y, z), "loot": f"{NS}:chests/{NAME}_maze", "facing": face(f)} for (x, y, z, f) in MAZE_CHESTS]
              + [{"pos": tp(*HALL_CHEST), "loot": f"{NS}:chests/{NAME}_treasure", "facing": face("north")}],
    "bell": tp(*BELL),
    "torches": [],
    "cellar_entry": tp(*CELLAR_ENTRY),  # Antritt des Kellerabgangs (NO-Eckzimmer)
    "maze": {"x0": MX0 + OX, "z0": MZ0 + OZ, "cells": MN, "pitch": MP, "height": MH,
             "floors": [L["floor"] + YSH for L in LEVELS],
             "openings": [{"level": lv, "cell": list(L[role][0]), "side": ["east", "south", "west", "north"][L[role][1]], "role": role}
                          for lv, L in enumerate(LEVELS) for role in ("entry", "exit")],
             "loot": f"{NS}:chests/{NAME}_maze",
             "baked": [m.bits() for m in MAZES],           # Labyrinth der Vorlage (mit /place begehbar)
             "rooms": [[list(r) for r in L["rooms"]] for L in LEVELS]},   # Kammern bleiben; der Rest wird je Ort neu gewuerfelt
    "maze_area": {"x0": -6 + OX, "x1": 63 + OX, "z0": 34 + OZ, "z1": MZ0 + MP * MN + OZ,
                  "y0": L2F + 1 + YSH, "y1": L1F + MH + YSH},
    "boss": {"block": tp(*BOSS_SOCKET), "facing": [0, -1]},
    "hall": {"x0": HALL[0] + OX, "x1": HALL[1] + OX, "z0": HALL[2] + OZ, "z1": HALL[3] + OZ, "y0": HF + 1 + YSH, "y1": HTOP + YSH},
    # 0.26 (MB1): ab der ersten Stufe der Freitreppe beginnt der Kampf; das Fallgitter schliesst die Gangmuendung zur Empore
    "arena": {"x0": HALL[0] + OX, "x1": HALL[1] + OX, "z0": GAL[1] + 1 + OZ, "z1": HALL[3] + OZ, "y0": HF + 1 + YSH, "y1": HTOP + YSH},
    "gate": [tp(x, y, HALL[2] - 1) for x in (38, 39, 40) for y in range(Y(9), Y(12) + 1)],
    "lecterns": [tp(*l) for l in LECTERNS],
    "terrain": {"floor_y": G + 1 + YSH, "clear": 30, "fill": 4},
    "upper_area": {"y0": G + 1 + YSH},             # 0.23: Fuesse ab dieser Hoehe = "oben im Kloster"
    # 0.48: Garten-Innenhof; das Plugin pflanzt auf dem Gelaende zusaetzliche Baeume, aber nicht hier
    "courtyard": {"x0": COURT[0] + OX, "x1": COURT[1] + OX, "z0": COURT[2] + OZ, "z1": COURT[3] + OZ, "y0": G + 1 + YSH, "y1": EAVE + YSH},
}
with open(dd(os.path.join(PROJECT, "src", "main", "resources", "layouts", "monastery.json")), "w") as f:
    json.dump(layout, f, indent=1)
print("Kloster:", size, "Bloecke:", len(blocks), "Palette:", len(palette))
