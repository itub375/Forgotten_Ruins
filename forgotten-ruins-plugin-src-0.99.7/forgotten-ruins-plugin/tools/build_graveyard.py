"""Fuenf Friedhoefe fuer das Paper-Plugin (nur Vanilla-Bloecke), ab 0.9.1 groesser und naeher an echten alten Friedhoefen.

Aufruf:  python tools/build_graveyard.py [--plan]   (aus dem Projektordner)

Schreibt ins mitgebrachte Datapack:
  structure/forgotten_graveyard_<v>.nbt           die fuenf Varianten (35 x 18 x 35)
  worldgen/...                                    eigenstaendige Friedhoefe in Waeldern
und nach src/main/resources/layouts/graveyard_<v>.json die wichtigen Punkte.

Vorbild: alte Waldfriedhoefe mit bemoosten Stelen und Farn, Steinkreuze unter alten Baeumen, Parkfriedhoefe mit
Hecken, Grabbeeten und einem Engel auf dem Sockel. Jede Variante hat
  - eine geschlossene Buschmauer (Hecke) rundherum mit einem Steintor im Sueden,
  - Baeume (Eiche, alte Schwarzeiche mit Efeu, schlanke Fichten wie Eiben, abgestorbene Baeume),
  - verschiedene Graeber: Stelen, Steinkreuze, Grabplatten, bepflanzte Beete, Grabhuegel, offene Graeber,
  - einen Geraeteschuppen (mit Truhe), insgesamt 2 oder 3 Truhen,
  - die mittlere Statue auf ihrem Sockel im Norden mit acht Kerzen, kleine Statuen auf eigenen Sockeln.

Alle Varianten teilen Herz (17, 0, 17), Sockel der mittleren Statue (17, F+1, 5, Blick nach Sueden zum Tor)
und die acht Kerzen darum. So erkennt das Plugin die Drehung mit jeder Variante; welche es ist, verraet ein
Markerblock neben dem Herz (18, 0, 17). Das Tor liegt immer im Sueden (z = 34).
Friedhoefe aus Phase 5 (23 x 23) behalten im Plugin ihren alten Bauplan (layouts/graveyard_legacy_<v>.json).
"""
import json, os, random, sys
import nbtlib
from nbtlib import tag

NS = "forgotten_ruins"
DATA_VERSION = 3465       # wie Kirche und Altar: Minecraft aktualisiert die Bloecke beim Laden
S, H, F = 35, 18, 1       # Breite/Tiefe, Hoehe, Bodenebene (Boden liegt auf y = F, man steht auf y = F + 1)
C = S // 2                # Mitte (17)
HEART = (C, 0, C)
SOCKET = (C, F + 1, 5)
MARKERS = ["stone", "andesite", "diorite", "granite", "tuff", "packed_mud"]   # Variante 0..4, 5 = Obstgarten (0.48)
SMALL_COUNTS = [2, 3, 4, 5, 4, 3]
ORCHARD = 5               # 0.48: Variante 5 ist kein Friedhof, sondern ein verwahrloster Obstgarten (nur neben Kirchen,
                          # zu 50 % statt des Friedhofs): Holzzaun, Obstbaumreihen, 4 wilde Baeume, verfallene Huette,
                          # 3 kleine Statuen, keine mittlere Statue
# Plaetze der kleinen Statuen je Variante: (x, z, Blick in z-Richtung, Figur)
SMALLS = {
    0: [(C - 3, 31, -1, "engel"), (C + 3, 31, -1, "teufel")],
    1: [(C - 6, 8, 1, "engel"), (C + 6, 8, 1, "teufel"), (C - 2, 24, -1, "engel")],
    2: [(4, 4, 1, "engel"), (11, 22, 1, "teufel"), (22, 21, 1, "engel"), (30, 31, -1, "teufel")],
    3: [(4, 9, 1, "engel"), (30, 9, 1, "teufel"), (4, 32, -1, "teufel"), (14, 32, -1, "engel"), (C + 3, 13, 1, "engel")],
    4: [(C - 8, 21, 1, "teufel"), (C + 8, 21, 1, "teufel"), (C - 4, 11, 1, "engel"), (C + 4, 11, 1, "engel")],
    5: [(8, 17, 1, "engel"), (27, 9, 1, "teufel"), (25, 27, -1, "engel")],
}
LOOT = f"{NS}:chests/forgotten_graveyard"
GATE = range(C - 2, C + 3)  # Torbreite (x 15..19)

NAMES = ["Alter Waldfriedhof", "Gruftkapelle", "Verwildert", "Parkfriedhof", "Pestgrube", "Obstgarten"]

SNOWLESS = {"snowy": "false"}
NOWATER = {"waterlogged": "false"}
SIDES = ("north", "east", "south", "west")
DIR = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}


def build(variant):
    rnd = random.Random(9100 + variant * 31)
    grid = {}
    protected = set()           # (x, y, z): gehoert einem Sockel, nichts darf darueber wachsen oder gebaut werden
    reserved = set()            # (x, z): hier keine Deko/Vegetation (Wege, Sockel, Tor)

    def P(x, y, z, n, props=None, nbt=None, force=False):
        if (x, y, z) in protected and not force: return
        grid[(x, y, z)] = ("minecraft:" + n, dict(props or {}), nbt)

    def get(x, y, z):
        b = grid.get((x, y, z))
        return None if b is None else b[0].split(":")[1]

    def free(x, y, z):
        return (x, y, z) not in protected and get(x, y, z) in (None, "air")

    def inside(x, z, m=1):
        return m <= x < S - m and m <= z < S - m

    def pick(table):
        r = rnd.random() * sum(p for _, p in table); acc = 0
        for n, p in table:
            acc += p
            if r < acc: return n
        return table[-1][0]

    def wall(n, **sides):
        p = {"up": "true", "north": "none", "south": "none", "east": "none", "west": "none", **NOWATER}
        p.update(sides)
        return p

    def leaves(): return {"persistent": "true", "distance": "1", **NOWATER}
    def candle(n=1, lit=True): return {"candles": str(n), "lit": "true" if lit else "false", **NOWATER}
    def stairs(facing, half="bottom"): return {"facing": facing, "half": half, "shape": "straight", **NOWATER}
    def slab(t="bottom"): return {"type": t, **NOWATER}
    def skull(rot): return {"powered": "false", "rotation": str(rot % 16)}

    # ------------------------------------------------------------------ Boden
    for x in range(S):
        for z in range(S):
            P(x, 0, z, "dirt")
            n = pick([("grass_block", .48), ("moss_block", .16), ("podzol", .14), ("coarse_dirt", .1), ("rooted_dirt", .06),
                      ("mossy_cobblestone", .02)] if variant not in (4, ORCHARD) else
                     [("coarse_dirt", .3), ("podzol", .25), ("grass_block", .25), ("rooted_dirt", .1), ("soul_soil", .1)]
                     if variant == 4 else [("grass_block", .74), ("podzol", .08), ("coarse_dirt", .08), ("moss_block", .06),
                                           ("rooted_dirt", .04)])
            P(x, F, z, n, SNOWLESS if n in ("grass_block", "podzol") else None)
    P(*HEART, "reinforced_deepslate")
    P(HEART[0] + 1, 0, HEART[2], MARKERS[variant])

    # Sockel der kleinen Statuen zuerst: Platz darueber bleibt frei (Engel: gemeisselte Steinziegel, Teufel: Tiefenschiefer)
    smalls = SMALLS[variant]
    for (x, z, fz, kind) in smalls:
        P(x, F + 1, z, "chiseled_stone_bricks" if kind == "engel" else "polished_deepslate")
        P(x, F, z, "stone_bricks")
        protected.update({(x, F, z), (x, F + 1, z)})
        for y in range(F + 2, F + 5):
            P(x, y, z, "air"); protected.add((x, y, z))
        reserved.add((x, z))

    # ------------------------------------------------------------------ Buschmauer (Hecke) und Tor
    LEAF_MIX = [("spruce_leaves", .45), ("dark_oak_leaves", .3), ("azalea_leaves", .15), ("flowering_azalea_leaves", .04),
                ("oak_leaves", .06)]
    if variant == 2:
        LEAF_MIX = [("oak_leaves", .3), ("azalea_leaves", .3), ("dark_oak_leaves", .2), ("flowering_azalea_leaves", .1),
                    ("spruce_leaves", .1)]
    for i in range(S if variant != ORCHARD else 0):
        for (x, z) in ((i, 0), (i, S - 1), (0, i), (S - 1, i)):
            if z == S - 1 and x in GATE: continue
            h = 3 if variant != 2 else rnd.choice((2, 3, 3, 4))
            if variant != 2 and rnd.random() < .12: h = 4                       # einzelne hoehere Buesche
            for y in range(F + 1, F + 1 + h):
                P(x, y, z, pick(LEAF_MIX), leaves())
            reserved.add((x, z))
            if variant == 2 and rnd.random() < .25:                              # Efeu ueberwuchert die Hecke innen
                for (dx, dz, face) in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
                    vx, vz = x + dx, z + dz
                    if inside(vx, vz) and free(vx, F + 2, vz):
                        P(vx, F + 2, vz, "vine", {"north": "false", "south": "false", "east": "false", "west": "false", "up": "false",
                                                   face: "true"})
                        break
    # Innen vor der Hecke an manchen Stellen ein zweiter, niedriger Busch (dichter, wie gewachsen)
    for i in range(2, S - 2 if variant != ORCHARD else 2):
        for (x, z) in ((i, 1), (1, i), (S - 2, i)):
            if rnd.random() < (.18 if variant != 2 else .35):
                P(x, F + 1, z, pick(LEAF_MIX), leaves())
    # Tor: Pfeiler, Sturz aus Platten, oben ein Kreuz
    gate_stone = "mossy_stone_bricks" if variant != 4 else "cobbled_deepslate"
    for px in (GATE[0] - 1, GATE[-1] + 1) if variant != ORCHARD else ():
        for y in range(F + 1, F + 5):
            P(px, y, S - 1, pick([(gate_stone, .6), ("stone_bricks", .25), ("cracked_stone_bricks", .15)]))
        P(px, F + 5, S - 1, "stone_brick_slab", slab())
        P(px, F + 4, S - 2, "lantern", {"hanging": "false", **NOWATER}) if variant != 4 else \
            P(px, F + 5, S - 1, "skeleton_skull", skull(0))
    if variant != ORCHARD:
        for x in GATE:
            P(x, F + 4, S - 1, "stone_brick_slab", slab("top"))
            reserved.add((x, S - 1)); reserved.add((x, S - 2))
        P(C, F + 5, S - 1, "chiseled_stone_bricks")
        P(C, F + 6, S - 1, "stone_brick_wall", wall("stone_brick_wall"))
        P(C, F + 7, S - 1, "stone_brick_wall", wall("stone_brick_wall", east="low", west="low"))
        P(C - 1, F + 7, S - 1, "stone_brick_wall", wall("stone_brick_wall", east="low"))
        P(C + 1, F + 7, S - 1, "stone_brick_wall", wall("stone_brick_wall", west="low"))
        P(C, F + 8, S - 1, "stone_brick_wall", wall("stone_brick_wall"))

    # ------------------------------------------------------------------ Wege
    def path_cell(x, z, paved=False):
        if paved:
            P(x, F, z, pick([("stone_bricks", .35), ("mossy_stone_bricks", .3), ("cracked_stone_bricks", .15),
                             ("polished_andesite", .2)]))
        else:
            P(x, F, z, pick([("dirt_path", .35), ("gravel", .25), ("coarse_dirt", .2), ("cobblestone", .1),
                             ("mossy_cobblestone", .1)]))
        reserved.add((x, z))

    paved = variant == 3
    for z in range(10 if variant != ORCHARD else 2, S - 1):
        for x in (C - 1, C, C + 1):
            if variant in (2, ORCHARD) and rnd.random() < .25: continue      # zugewachsen
            path_cell(x, z, paved)
        for x in (C - 1, C, C + 1): reserved.add((x, z))
    if variant in (1, 3, 4):                                                 # Querweg
        for x in range(2, S - 2):
            for z in (19, 20, 21) if variant == 3 else (20,):
                path_cell(x, z, paved)

    # ------------------------------------------------------------------ Mittlere Statue: Plattform, Sockel, Kerzen
    candles = []
    if variant != ORCHARD:
        for x in range(C - 4, C + 5):
            for z in range(2, 10):
                P(x, F, z, pick([("mossy_stone_bricks", .45), ("cracked_stone_bricks", .25), ("stone_bricks", .3)]))
                reserved.add((x, z))
        for z in range(2, 10):                                                    # Einfassung mit Stufen
            P(C - 5, F + 1, z, "stone_brick_slab", slab()) if z % 2 == 0 else P(C - 5, F + 1, z, "mossy_stone_brick_slab", slab())
            P(C + 5, F + 1, z, "stone_brick_slab", slab()) if z % 2 == 1 else P(C + 5, F + 1, z, "mossy_stone_brick_slab", slab())
            reserved.add((C - 5, z)); reserved.add((C + 5, z))
        P(*SOCKET, "chiseled_deepslate")
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx == dz == 0: continue
                c = (SOCKET[0] + dx, F + 1, SOCKET[2] + dz)
                P(*c, "candle", candle(rnd.randint(1, 3)))
                candles.append(list(c))
        for y in range(F + 2, F + 6): P(SOCKET[0], y, SOCKET[2], "air")
        # Rueckwand hinter der Statue: niedrige Mauer mit zwei Pfeilern und Laternen
        for x in range(C - 3, C + 4):
            P(x, F + 1, 2, "mossy_stone_brick_wall", wall("mossy_stone_brick_wall", east="low" if x < C + 3 else "none",
                                                         west="low" if x > C - 3 else "none", up="true" if x in (C - 3, C + 3) else "false"))
        for px in (C - 3, C + 3):
            P(px, F + 2, 2, "mossy_stone_brick_wall", wall("mossy_stone_brick_wall"))
            P(px, F + 3, 2, "soul_lantern" if variant in (3, 4) else "lantern", {"hanging": "false", **NOWATER})

    # ------------------------------------------------------------------ Graeber
    STELE_WALLS = ["mossy_stone_brick_wall", "stone_brick_wall", "cobbled_deepslate_wall", "deepslate_tile_wall",
                   "tuff_brick_wall", "polished_tuff_wall", "andesite_wall", "mossy_cobblestone_wall"]
    STELE_BLOCKS = ["polished_andesite", "polished_deepslate", "tuff_bricks", "stone_bricks", "mossy_stone_bricks",
                    "polished_tuff", "deepslate_tiles", "chiseled_tuff"]
    FLOWERS = ["lily_of_the_valley", "azure_bluet", "oxeye_daisy", "allium", "white_tulip", "cornflower", "poppy", "fern",
               "fern", "wither_rose"]

    def can_grave(x, z, length, dz, dx=0):
        for k in range(0, length + 1):
            cx, cz = x + dx * k, z + dz * k
            if not inside(cx, cz, 2) or (cx, cz) in reserved: return False
            for y in range(F + 1, F + 5):
                if not free(cx, y, cz): return False
        return True

    def headstone(x, z, style, along_x):
        """Grabstein auf (x, F+1, z). along_x: Kreuzbalken laufen entlang x (Grab liegt in z-Richtung)."""
        if style == "stele":
            w = rnd.choice(STELE_WALLS)
            P(x, F + 1, z, w, wall(w))
            if rnd.random() < .45: P(x, F + 2, z, "moss_carpet")
        elif style == "tall":
            b = rnd.choice(STELE_BLOCKS)
            P(x, F + 1, z, b)
            w = rnd.choice(STELE_WALLS)
            P(x, F + 2, z, w, wall(w))
            if rnd.random() < .4: P(x, F + 3, z, "moss_carpet")
        elif style == "flat":
            b = rnd.choice(STELE_BLOCKS)
            P(x, F + 1, z, b)
            P(x, F + 2, z, rnd.choice(["stone_brick_slab", "mossy_stone_brick_slab", "polished_andesite_slab", "tuff_brick_slab"]),
              slab())
        elif style == "cross":
            P(x, F + 1, z, rnd.choice(["polished_andesite", "stone_bricks", "mossy_stone_bricks", "polished_tuff"]))
            w = rnd.choice(["mossy_stone_brick_wall", "stone_brick_wall", "andesite_wall", "polished_tuff_wall"])
            a, b = ("east", "west") if along_x else ("north", "south")
            P(x, F + 2, z, w, wall(w))
            P(x, F + 3, z, w, wall(w, **{a: "low", b: "low"}))
            P(x, F + 4, z, w, wall(w))
            dx, dz = (1, 0) if along_x else (0, 1)
            P(x + dx, F + 3, z + dz, w, wall(w, **{b: "low"}))
            P(x - dx, F + 3, z - dz, w, wall(w, **{a: "low"}))
            if rnd.random() < .5: P(x, F + 5, z, "moss_carpet")
        elif style == "wood":                                                # einfaches Holzkreuz (Pestgrube)
            # 0.99.2: Querbalken aus Zaun statt Falltuer (die Falltuer hing seitlich neben dem Pfosten)
            a, b = ("east", "west") if along_x else ("north", "south")
            dx, dz = (1, 0) if along_x else (0, 1)
            none = {"north": "false", "south": "false", "east": "false", "west": "false", **NOWATER}
            P(x, F + 1, z, "spruce_fence", dict(none))
            P(x, F + 2, z, "spruce_fence", dict(none))
            P(x, F + 3, z, "spruce_fence", {**none, a: "true", b: "true"})
            P(x, F + 4, z, "spruce_fence", dict(none))
            P(x + dx, F + 3, z + dz, "spruce_fence", {**none, b: "true"})
            P(x - dx, F + 3, z - dz, "spruce_fence", {**none, a: "true"})
        elif style == "fallen":
            P(x, F + 1, z, rnd.choice(["cracked_stone_bricks", "mossy_cobblestone_slab", "cracked_deepslate_tiles"]),
              slab() if "slab" in "mossy_cobblestone_slab" and rnd.random() < .5 and False else None)

    def bed(x, z, dx, dz, length, kind):
        """Grabbeet/Grabplatte vor dem Stein, length Bloecke lang."""
        cells = [(x + dx * k, z + dz * k) for k in range(1, length + 1)]
        if kind == "ledger":
            s = rnd.choice(["polished_andesite_slab", "smooth_stone_slab", "stone_brick_slab", "mossy_stone_brick_slab",
                            "polished_deepslate_slab", "tuff_brick_slab"])
            for (cx, cz) in cells:
                P(cx, F + 1, cz, s if rnd.random() > .15 else "mossy_cobblestone_slab", slab())
        elif kind == "planted":
            for (cx, cz) in cells:
                P(cx, F, cz, pick([("podzol", .5), ("moss_block", .3), ("rooted_dirt", .2)]), SNOWLESS)
                r = rnd.random()
                if r < .45: P(cx, F + 1, cz, rnd.choice(FLOWERS))
                elif r < .75: P(cx, F + 1, cz, "moss_carpet")
                elif r < .85: P(cx, F + 1, cz, "candle", candle(rnd.randint(1, 3), lit=False))
        elif kind == "border":                                               # Beet mit Steineinfassung
            for (cx, cz) in cells:
                P(cx, F, cz, "podzol", SNOWLESS)
                P(cx, F + 1, cz, rnd.choice(FLOWERS + ["moss_carpet", "short_grass"]))
        elif kind == "mound":
            for (cx, cz) in cells:
                P(cx, F, cz, pick([("coarse_dirt", .5), ("rooted_dirt", .3), ("podzol", .2)]), SNOWLESS)
            if rnd.random() < .4: P(*[cells[0][0], F + 1, cells[0][1]], rnd.choice(["dead_bush", "short_grass", "fern"]))
        elif kind == "open":                                                 # offenes Grab
            for (cx, cz) in cells:
                P(cx, F, cz, "air"); P(cx, 0, cz, "coarse_dirt")
            P(cells[-1][0], 0, cells[-1][1], "bone_block", {"axis": "y"})
            if rnd.random() < .5: P(cells[0][0], 0, cells[0][1], "skeleton_skull", skull(rnd.randint(0, 15))) if False else None
        for (cx, cz) in cells: reserved.add((cx, cz))

    def grave(x, z, facing="south", style=None, kind=None, length=2):
        dx, dz = DIR[facing]
        if not can_grave(x, z, length, dz, dx): return False
        along_x = dz != 0
        style = style or pick([("stele", .32), ("tall", .25), ("flat", .18), ("cross", .15), ("fallen", .1)])
        kind = kind or pick([("planted", .35), ("ledger", .25), ("mound", .3), ("border", .1)])
        headstone(x, z, style, along_x)
        reserved.add((x, z))
        bed(x, z, dx, dz, length, kind)
        if rnd.random() < .12:
            sx, sz = x + dx * (length + 1), z + dz * (length + 1)
            if inside(sx, sz, 2) and free(sx, F + 1, sz) and (sx, sz) not in reserved:
                P(sx, F + 1, sz, "candle", candle(rnd.randint(1, 2), lit=False))
        return True

    def grave_rows(x0, x1, z0, z1, step_x=2, step_z=4, facing="south", gap=.12, **kw):
        n = 0
        for z in range(z0, z1 + 1, step_z):
            for x in range(x0, x1 + 1, step_x):
                if rnd.random() < gap: continue
                n += grave(x + (rnd.random() < .15) * rnd.choice((-1, 1)) * 0, z, facing, **kw)
        return n

    # ------------------------------------------------------------------ Baeume
    def leaf_blob(cx, cy, cz, rx, ry, rz, mix, density=.92):
        for x in range(cx - rx, cx + rx + 1):
            for z in range(cz - rz, cz + rz + 1):
                for y in range(cy - ry, cy + ry + 1):
                    d = ((x - cx) / (rx + .5)) ** 2 + ((y - cy) / (ry + .5)) ** 2 + ((z - cz) / (rz + .5)) ** 2
                    if d > 1 or not (0 <= x < S and 0 <= z < S and 0 < y < H): continue
                    if rnd.random() > density and d > .5: continue
                    if free(x, y, z): P(x, y, z, pick(mix), leaves())

    def vine_at(x, y, z, face):
        if 0 < x < S - 1 and 0 < z < S - 1 and free(x, y, z):
            P(x, y, z, "vine", {"north": "false", "south": "false", "east": "false", "west": "false", "up": "false", face: "true"})

    def oak(x, z, h=6, r=3):
        for y in range(F + 1, F + 1 + h): P(x, y, z, "oak_log", {"axis": "y"})
        leaf_blob(x, F + h, z, r, 2, r, [("oak_leaves", .85), ("azalea_leaves", .15)])
        for (dx, dz, face) in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
            if rnd.random() < .6: vine_at(x + dx, F + 2 + rnd.randint(0, 2), z + dz, face)
        reserved.add((x, z))

    def ivy_tree(x, z, h=7, r=4):
        """Alte Schwarzeiche mit 2 x 2 Stamm, Efeu am Stamm (wie das Kreuz unter dem Baum)."""
        for (dx, dz) in ((0, 0), (1, 0), (0, 1), (1, 1)):
            for y in range(F + 1, F + 1 + h): P(x + dx, y, z + dz, "dark_oak_log", {"axis": "y"})
            reserved.add((x + dx, z + dz))
        for (ax, az) in ((-1, 0), (2, 1), (1, -1), (0, 2)):                     # Wurzeln/Aeste
            P(x + ax, F + 1, z + az, "dark_oak_wood", {"axis": "y"}) if rnd.random() < .6 else None
        leaf_blob(x, F + h, z, r, 2, r, [("dark_oak_leaves", .75), ("oak_leaves", .15), ("azalea_leaves", .1)])
        for y in range(F + 1, F + h):
            for (vx, vz, face) in ((-1, 0, "east"), (-1, 1, "east"), (2, 0, "west"), (2, 1, "west"),
                                   (0, -1, "south"), (1, -1, "south"), (0, 2, "north"), (1, 2, "north")):
                if rnd.random() < .45: vine_at(x + vx, y, z + vz, face)

    def cypress(x, z, h=8):
        """Schlanke Fichte, wie Eiben und Zypressen auf Friedhoefen."""
        for y in range(F + 1, F + h): P(x, y, z, "spruce_log", {"axis": "y"})
        for y in range(F + 2, F + h + 1):
            P(x, y, z, "spruce_leaves", leaves()) if y == F + h else None
            rr = 1 if y < F + h - 1 else 0
            for dx in range(-rr, rr + 1):
                for dz in range(-rr, rr + 1):
                    if (dx or dz) and (abs(dx) + abs(dz) < 2 or rnd.random() < .45) and free(x + dx, y, z + dz):
                        P(x + dx, y, z + dz, "spruce_leaves", leaves())
        P(x, F + h + 1, z, "spruce_leaves", leaves())
        reserved.add((x, z))

    def dead_tree(x, z, h=7):
        for y in range(F + 1, F + 1 + h): P(x, y, z, "dark_oak_log", {"axis": "y"})
        for (dx, dz, dy) in ((1, 0, h - 1), (-1, 0, h - 2), (0, 1, h - 3), (2, 0, h - 1), (-2, 0, h - 3), (0, -1, h - 4),
                             (0, -2, h - 4)):
            P(x + dx, F + dy, z + dz, "dark_oak_log", {"axis": "x" if dz == 0 else "z"})
        # 0.99.2: Laubreste nur noch direkt auf den Astenden (vorher schwebten sie schraeg neben den Aesten)
        for (dx, dz, dy) in ((2, 0, h), (-2, 0, h - 2), (0, -2, h - 3)):
            if rnd.random() < .6 and free(x + dx, F + dy, z + dz): P(x + dx, F + dy, z + dz, "dark_oak_leaves", leaves())
        reserved.add((x, z))

    # ------------------------------------------------------------------ Schuppen
    chests = []

    def shed(x0, z0, door="south", ruined=False):
        """Geraeteschuppen 5 x 4 (aussen), Tuer auf der Seite door, Truhe innen. Gibt die Truhe zurueck."""
        x1, z1 = x0 + 4, z0 + 3
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                reserved.add((x, z))
                for y in range(F + 1, F + 7):
                    P(x, y, z, "air")
                P(x, F, z, "spruce_planks")
                edge = x in (x0, x1) or z in (z0, z1)
                if not edge: continue
                corner = x in (x0, x1) and z in (z0, z1)
                for y in range(F + 1, F + 4):
                    if ruined and not corner and y == F + 3 and rnd.random() < .5: continue
                    P(x, y, z, "dark_oak_log" if corner else pick([("spruce_planks", .8), ("stripped_spruce_log", .2)]),
                      {"axis": "y"} if corner or False else None)
        # Fenster in den Seitenwaenden
        P(x0, F + 2, z0 + 1, "glass_pane", {"north": "true", "south": "true", "east": "false", "west": "false", **NOWATER})
        P(x1, F + 2, z0 + 2, "cobweb")
        # Dach: Giebel entlang x, Decke aus Brettern
        for x in range(x0 - (0 if ruined else 0), x1 + 1):
            if ruined and rnd.random() < .35: continue
            P(x, F + 4, z0, "spruce_stairs", stairs("south"))
            P(x, F + 4, z1, "spruce_stairs", stairs("north"))
            P(x, F + 4, z0 + 1, "spruce_planks")
            P(x, F + 4, z0 + 2, "spruce_planks")
            P(x, F + 5, z0 + 1, "spruce_stairs", stairs("south"))
            P(x, F + 5, z0 + 2, "spruce_stairs", stairs("north"))
        # Tuer
        if door == "south":
            dx_, dz_ = x0 + 2, z1
        elif door == "north":
            dx_, dz_ = x0 + 2, z0
        elif door == "west":
            dx_, dz_ = x0, z0 + 1
        else:
            dx_, dz_ = x1, z0 + 2
        if ruined:
            P(dx_, F + 1, dz_, "air"); P(dx_, F + 2, dz_, "air")
        else:
            facing = OPP[door]
            P(dx_, F + 1, dz_, "spruce_door", {"facing": facing, "half": "lower", "hinge": "left", "open": "false", "powered": "false"})
            P(dx_, F + 2, dz_, "spruce_door", {"facing": facing, "half": "upper", "hinge": "left", "open": "false", "powered": "false"})
        ox, oz = dx_ + DIR[door][0], dz_ + DIR[door][1]                     # Platz vor der Tuer
        if inside(ox, oz): P(ox, F, oz, "coarse_dirt"); reserved.add((ox, oz))
        # Einrichtung: Truhe hinten links, Fass und Komposter, Laterne unter der Decke
        inner = [(x, z) for x in range(x0 + 1, x1) for z in range(z0 + 1, z1)]
        door_in = (dx_ - DIR[door][0], dz_ - DIR[door][1])
        far = sorted(inner, key=lambda c: -((c[0] - door_in[0]) ** 2 + (c[1] - door_in[1]) ** 2))
        cx, cz = far[0]
        face = door if door in ("south", "north") else door
        P(cx, F + 1, cz, "chest", {"facing": face, "type": "single", **NOWATER}, {"id": "minecraft:chest", "LootTable": LOOT})
        bx, bz = far[1]
        if (bx, bz) != door_in:
            P(bx, F + 1, bz, "barrel", {"facing": "up", "open": "false"})
        third = [c for c in far[2:] if c != door_in and abs(c[0] - door_in[0]) + abs(c[1] - door_in[1]) > 1]
        if third: P(third[0][0], F + 1, third[0][1], "composter", {"level": str(rnd.randint(0, 4))})
        if not ruined: P(x0 + 2, F + 3, z0 + 1, "lantern", {"hanging": "true", **NOWATER})
        P(x0 + 1, F + 3, z1 - 1, "cobweb") if free(x0 + 1, F + 3, z1 - 1) else None
        return (cx, F + 1, cz, face)

    def grave_chest(x, z, facing="north"):
        """Truhe in einem Grab: im Boden, oben frei, Grabstein dahinter."""
        dx, dz = DIR[OPP[facing]]
        P(x, F, z, "chest", {"facing": facing, "type": "single", **NOWATER}, {"id": "minecraft:chest", "LootTable": LOOT})
        P(x, F + 1, z, "air"); P(x, 0, z, "dirt")
        hx, hz = x + dx, z + dz                                               # Grabstein am Kopfende
        if free(hx, F + 1, hz):
            w = rnd.choice(STELE_WALLS); P(hx, F + 1, hz, rnd.choice(STELE_BLOCKS)); P(hx, F + 2, hz, w, wall(w))
        reserved.update({(x, z), (hx, hz)})
        return (x, F, z, facing)

    # ------------------------------------------------------------------ Varianten
    if variant == 0:      # Alter Waldfriedhof: dichte Reihen bemooster Stelen, Farn, alte Efeu-Eiche, Eiben am Sockel
        cypress(C - 6, 3, 9); cypress(C + 6, 3, 9)
        ivy_tree(4, 12)
        oak(30, 13, 6, 3)
        oak(5, 29, 5, 3)
        chests.append(shed(26, 26, "west"))
        chests.append(grave_chest(9, 16, "north"))
        grave_rows(3, 13, 17, 30, 2, 4, "south", .1, kind=None)
        grave_rows(21, 31, 12, 22, 2, 4, "south", .1)
        grave_rows(21, 24, 26, 30, 2, 4, "south", .2)
    elif variant == 1:    # Gruftkapelle im Westen, Eibenallee am Weg, Graeber mit Platten und Beeten
        # Gruftkapelle 7 x 7 mit Eingang nach Osten, Truhe innen
        gx0, gz0 = 3, 22
        for x in range(gx0, gx0 + 7):
            for z in range(gz0, gz0 + 7):
                reserved.add((x, z))
                edge = x in (gx0, gx0 + 6) or z in (gz0, gz0 + 6)
                P(x, F, z, "polished_andesite" if not edge else "stone_bricks")
                for y in range(F + 1, F + 5):
                    if edge: P(x, y, z, pick([("stone_bricks", .45), ("mossy_stone_bricks", .35), ("cracked_stone_bricks", .2)]))
                    else: P(x, y, z, "air")
                P(x, F + 5, z, "stone_brick_slab", slab()) if edge else P(x, F + 5, z, "stone_bricks")
        for x in range(gx0 + 1, gx0 + 6):                                     # Satteldach
            for z in range(gz0 + 1, gz0 + 6):
                pass
        for z in range(gz0, gz0 + 7):
            P(gx0 + 3, F + 6, z, "chiseled_stone_bricks" if z == gz0 + 3 else "stone_brick_slab", None if z == gz0 + 3 else slab())
        P(gx0 + 3, F + 7, gz0 + 3, "stone_brick_wall", wall("stone_brick_wall"))
        P(gx0 + 3, F + 8, gz0 + 3, "stone_brick_wall", wall("stone_brick_wall", north="low", south="low"))
        P(gx0 + 3, F + 8, gz0 + 2, "stone_brick_wall", wall("stone_brick_wall", south="low"))
        P(gx0 + 3, F + 8, gz0 + 4, "stone_brick_wall", wall("stone_brick_wall", north="low"))
        P(gx0 + 3, F + 9, gz0 + 3, "stone_brick_wall", wall("stone_brick_wall"))
        ex = gx0 + 6
        for z in (gz0 + 2, gz0 + 3, gz0 + 4):                                  # Eingang mit Gitter
            for y in (F + 1, F + 2, F + 3):
                if z == gz0 + 3 and y < F + 3: P(ex, y, z, "air")
                elif z != gz0 + 3: P(ex, y, z, "iron_bars", {"north": "true", "south": "true", "east": "false", "west": "false", **NOWATER})
        P(ex, F + 3, gz0 + 3, "chiseled_stone_bricks")
        P(ex + 1, F, gz0 + 3, "stone_bricks"); reserved.add((ex + 1, gz0 + 3))
        for z in (gz0 + 1, gz0 + 5):                                          # Sarkophage
            P(gx0 + 2, F + 1, z, "polished_andesite"); P(gx0 + 3, F + 1, z, "polished_andesite")
            P(gx0 + 2, F + 2, z, "polished_andesite_slab", slab()); P(gx0 + 3, F + 2, z, "polished_andesite_slab", slab())
        P(gx0 + 1, F + 1, gz0 + 3, "chest", {"facing": "east", "type": "single", **NOWATER}, {"id": "minecraft:chest", "LootTable": LOOT})
        chests.append((gx0 + 1, F + 1, gz0 + 3, "east"))
        P(gx0 + 1, F + 2, gz0 + 2, "skeleton_skull", skull(4)); P(gx0 + 1, F + 1, gz0 + 4, "candle", candle(3, False))
        P(gx0 + 3, F + 4, gz0 + 3, "soul_lantern", {"hanging": "true", **NOWATER})
        for z in (13, 26, 32):                                                # Eiben am Hauptweg
            cypress(C - 3, z, rnd.randint(7, 9)); cypress(C + 3, z, rnd.randint(7, 9))
        chests.append(shed(26, 27, "north"))
        chests.append(grave_chest(24, 14, "north"))
        grave_rows(3, 12, 11, 17, 2, 3, "south", .1, kind="ledger")
        grave_rows(21, 31, 11, 17, 2, 3, "south", .1)
        grave_rows(21, 24, 23, 31, 2, 3, "south", .1, kind="planted")
        grave_rows(11, 13, 23, 31, 2, 3, "south", .1)
        grave_rows(4, 9, 30, 31, 2, 3, "north", .1, style="cross")
        ivy_tree(30, 22, 6, 3)
    elif variant == 2:    # Verwildert: hohes Gras, grosse Farne, offene Graeber, umgestuerzte Steine, eingefallener Schuppen
        dead_tree(6, 6, 8)
        oak(29, 9, 7, 4)
        ivy_tree(25, 22, 6, 3)
        oak(6, 30, 5, 3)
        chests.append(shed(4, 22, "east", ruined=True))
        chests.append(grave_chest(10, 13, "north"))
        for (x, z, f) in ((4, 11, "south"), (7, 11, "south"), (13, 12, "south"), (4, 16, "south"), (13, 17, "south"),
                          (21, 11, "south"), (24, 13, "south"), (27, 15, "south"), (21, 16, "south"), (31, 17, "north"),
                          (10, 26, "south"), (13, 28, "north"), (21, 28, "south"), (24, 30, "north"), (29, 28, "north"),
                          (10, 31, "north"), (16 - 13, 26, "south"), (27, 22, "south"), (29, 24, "south"), (14, 24, "north")):
            grave(x, z, f, kind=pick([("mound", .45), ("open", .25), ("planted", .2), ("ledger", .1)]),
                  style=pick([("stele", .3), ("fallen", .3), ("tall", .2), ("cross", .2)]))
    elif variant == 3:    # Parkfriedhof: gepflasterte Wege ueber Kreuz, Heckenbeete, Steinkreuze, Seelenlaternen
        def plot(x0, z0, w, d, graves_facing="south"):
            """Beet mit niedriger Buchs-Einfassung (eine Reihe Blaetter) und Graebern darin."""
            for x in range(x0, x0 + w):
                for z in range(z0, z0 + d):
                    if not inside(x, z, 2): continue
                    if x in (x0, x0 + w - 1) or z in (z0, z0 + d - 1):
                        if z == z0 + d - 1 and x == x0 + w // 2: continue      # Durchgang
                        P(x, F + 1, z, pick([("azalea_leaves", .6), ("oak_leaves", .25), ("flowering_azalea_leaves", .15)]),
                          leaves())
                        reserved.add((x, z))
            for x in range(x0 + 1, x0 + w - 1, 2):
                grave(x, z0 + 1, graves_facing, kind=rnd.choice(["planted", "border", "ledger"]),
                      style=rnd.choice(["cross", "tall", "flat", "stele"]))
        chests.append(grave_chest(9, 14, "north"))
        chests.append(grave_chest(25, 27, "north"))
        plot(3, 11, 11, 6); plot(21, 11, 11, 6)
        plot(3, 24, 11, 6); plot(21, 24, 11, 6)
        for (x, z) in ((C - 2, 18), (C + 2, 18), (C - 2, 22), (C + 2, 22)):      # Laternen an der Kreuzung
            P(x, F + 1, z, "stone_brick_wall", wall("stone_brick_wall")); P(x, F + 2, z, "stone_brick_wall", wall("stone_brick_wall"))
            P(x, F + 3, z, "soul_lantern", {"hanging": "false", **NOWATER}); reserved.add((x, z))
        for (x, z) in ((3, 3), (31, 3), (3, 31), (31, 31)):
            cypress(x, z, 8)
        oak(9, 5, 6, 3); oak(26, 5, 6, 3)
        chests.append(shed(26, 30, "west"))
    elif variant == ORCHARD:   # 0.48 Obstgarten: verwahrlost, Holzzaun, Obstbaumreihen, wilde Baeume, verfallene Huette
        # ---- Holzzaun rundherum: viele Latten fehlen, dort wuchern Buesche; Tor im Sueden mit offenem Gatter
        HEDGE = [("oak_leaves", .35), ("azalea_leaves", .3), ("dark_oak_leaves", .2), ("flowering_azalea_leaves", .15)]
        fence = set()
        for i in range(S):
            for (x, z) in ((i, 0), (i, S - 1), (0, i), (S - 1, i)):
                if z == S - 1 and GATE[0] - 1 <= x <= GATE[-1] + 1: continue
                reserved.add((x, z))
                r = rnd.random()
                if r < .62: fence.add((x, z))
                elif r < .9:                                                     # Luecke, zugewachsen
                    for y in range(F + 1, F + 1 + rnd.choice((1, 2, 2, 3))): P(x, y, z, pick(HEDGE), leaves())
        def fprops(x, z):
            p = {"north": "false", "south": "false", "east": "false", "west": "false", **NOWATER}
            for d, (dx, dz) in DIR.items():
                if (x + dx, z + dz) in fence: p[d] = "true"
            return p
        for (x, z) in fence:
            P(x, F + 1, z, "spruce_fence", fprops(x, z))
        for px in (GATE[0] - 1, GATE[-1] + 1):                                  # Torpfosten
            reserved.add((px, S - 1))
            for y in range(F + 1, F + 3): P(px, y, S - 1, "stripped_spruce_log", {"axis": "y"})
            P(px, F + 3, S - 1, "spruce_slab", slab())
        P(GATE[0], F + 1, S - 1, "spruce_fence_gate", {"facing": "south", "in_wall": "false", "open": "true", "powered": "false"})
        for x in GATE: reserved.add((x, S - 1)); reserved.add((x, S - 2))
        P(GATE[-1] - 1, F + 1, S - 2, "spruce_trapdoor", {"facing": "north", "half": "bottom", "open": "false",
                                                          "powered": "false", **NOWATER})       # abgefallene Gatterhaelfte
        # ---- Verfallene Huette im Nordwesten (7 x 6): Bruchsteinsockel, Balken, Bretterwaende mit Loechern, Dach halb eingestuerzt
        hx0, hz0, hx1, hz1 = 2, 2, 8, 7
        for x in range(hx0, hx1 + 1):
            for z in range(hz0, hz1 + 1):
                reserved.add((x, z))
                for y in range(F + 1, F + 8): P(x, y, z, "air")
                edge = x in (hx0, hx1) or z in (hz0, hz1)
                corner = x in (hx0, hx1) and z in (hz0, hz1)
                P(x, F, z, pick([("cobblestone", .5), ("mossy_cobblestone", .5)]) if edge else
                  pick([("spruce_planks", .5), ("oak_planks", .2), ("coarse_dirt", .3)]))
                if not edge: continue
                for y in range(F + 1, F + 4):
                    if corner: P(x, y, z, "dark_oak_log", {"axis": "y"}); continue
                    if y == F + 1: P(x, y, z, pick([("cobblestone", .55), ("mossy_cobblestone", .45)])); continue
                    if rnd.random() < .22: continue                              # Loch in der Wand
                    P(x, y, z, pick([("spruce_planks", .55), ("oak_planks", .2), ("stripped_spruce_log", .25)]),
                      {"axis": "y"} if False else None)
        for (wx, wz, n) in ((hx0, hz0 + 2, "west"), (hx1, hz0 + 3, "east"), (hx0 + 2, hz0, "north")):   # Fensterloecher
            P(wx, F + 2, wz, "air")
        P(hx0 + 4, F + 2, hz0, "glass_pane", {"north": "false", "south": "false", "east": "true", "west": "true", **NOWATER})
        dz_ = hz1                                                               # Tuer (nur noch die Oeffnung) im Sueden
        P(hx0 + 3, F + 1, dz_, "air"); P(hx0 + 3, F + 2, dz_, "air"); P(hx0 + 3, F + 3, dz_, "spruce_planks")
        P(hx0 + 3, F, dz_ + 1, "coarse_dirt"); reserved.add((hx0 + 3, dz_ + 1))
        # Satteldach (First entlang x), die Osthaelfte eingestuerzt: Bretter und Stufen liegen im Raum
        for x in range(hx0 - 1, hx1 + 2):
            broken = x >= hx0 + 4
            for (zz, yy, f) in ((hz0 - 1, F + 4, "south"), (hz0, F + 5, "south"), (hz0 + 1, F + 6, "south"),
                                (hz1 + 1, F + 4, "north"), (hz1, F + 5, "north"), (hz1 - 1, F + 6, "north")):
                if broken and rnd.random() < .7: continue
                if not broken and rnd.random() < .08: continue
                P(x, yy, zz, "dark_oak_stairs", stairs(f))
            for zz in (hz0 + 2, hz0 + 3):
                if broken and rnd.random() < .75: continue
                P(x, F + 7, zz, "dark_oak_slab", slab())
        for x in (hx0, hx1):                                                    # Giebel
            for (zz, yy) in ((hz0 + 1, F + 4), (hz0 + 2, F + 4), (hz0 + 3, F + 4), (hz0 + 4, F + 4), (hz0 + 2, F + 5), (hz0 + 3, F + 5)):
                if x == hx1 and rnd.random() < .5: continue
                P(x, yy, zz, "spruce_planks")
        for (x, z) in ((hx0 + 4, hz0 + 2), (hx0 + 5, hz0 + 3), (hx0 + 4, hz0 + 4)):   # Truemmer
            P(x, F + 1, z, rnd.choice(["dark_oak_slab", "spruce_slab"]), slab())
        P(hx0 + 5, F + 1, hz0 + 1, "dark_oak_stairs", stairs("west"))
        # Einrichtung: Truhe, Bett (nur noch das Gestell), Tisch, Fass, Kessel, Spinnweben
        P(hx0 + 1, F + 1, hz0 + 1, "chest", {"facing": "south", "type": "single", **NOWATER}, {"id": "minecraft:chest", "LootTable": LOOT})
        chests.append((hx0 + 1, F + 1, hz0 + 1, "south"))
        P(hx0 + 1, F + 1, hz1 - 1, "barrel", {"facing": "up", "open": "false"})
        P(hx0 + 1, F + 1, hz1 - 2, "red_carpet"); P(hx0 + 2, F + 1, hz1 - 2, "red_carpet")
        P(hx0 + 2, F + 1, hz0 + 1, "crafting_table")
        P(hx0 + 3, F + 1, hz0 + 1, "cauldron")
        P(hx0 + 5, F + 1, hz1 - 1, "spruce_fence", {"north": "false", "south": "false", "east": "false", "west": "false", **NOWATER})
        P(hx0 + 5, F + 2, hz1 - 1, "spruce_pressure_plate", {"powered": "false"})
        for (x, y, z) in ((hx0 + 1, F + 3, hz0 + 1), (hx0 + 5, F + 3, hz1 - 1), (hx0 + 2, F + 4, hz0 + 3), (hx1 - 1, F + 2, hz0 + 1)):
            if free(x, y, z): P(x, y, z, "cobweb")
        for (x, z, face) in ((hx0 - 1, hz0 + 1, "east"), (hx0 - 1, hz0 + 4, "east"), (hx1 + 1, hz0 + 2, "west"), (hx0 + 1, hz1 + 1, "north")):
            for y in range(F + 1, F + 4):
                if rnd.random() < .7: vine_at(x, y, z, face)
        # ---- 4 alte, wilde Baeume mitten auf der Wiese
        ivy_tree(9, 13, 7, 3)
        oak(24, 14, 7, 3)
        oak(10, 24, 6, 3)
        oak(25, 23, 6, 3)
        wild = [(9, 13), (10, 14), (24, 14), (10, 24), (25, 23)]
        # ---- Obstbaumreihen: kurzer Stamm, runde Krone mit Bluetenlaub; manche abgestorben, umgestuerzt oder nur noch Stumpf
        BLOSSOM = [("oak_leaves", .4), ("flowering_azalea_leaves", .45), ("azalea_leaves", .15)]
        def fruit_tree(x, z):
            r = rnd.random()
            if r < .1:                                                           # Stumpf
                P(x, F + 1, z, "oak_log", {"axis": "y"}); P(x, F + 2, z, "moss_carpet")
            elif r < .2:                                                         # umgestuerzt
                ax, ln = rnd.choice((("x", 4), ("z", 4)))
                for k in range(ln):
                    cx, cz = (x + k, z) if ax == "x" else (x, z + k)
                    if inside(cx, cz, 2) and free(cx, F + 1, cz): P(cx, F + 1, cz, "oak_log", {"axis": ax}); reserved.add((cx, cz))
                ex, ez = (x + ln, z) if ax == "x" else (x, z + ln)
                if inside(ex, ez, 2): leaf_blob(ex, F + 1, ez, 1, 0, 1, BLOSSOM, .7)
            elif r < .32:                                                        # abgestorben
                for y in range(F + 1, F + 4): P(x, y, z, "oak_log", {"axis": "y"})
                for (dx, dz) in ((1, 0), (-1, 0), (0, 1)):
                    if rnd.random() < .7 and free(x + dx, F + 4, z + dz): P(x + dx, F + 4, z + dz, "oak_log", {"axis": "x" if dz == 0 else "z"})
            else:
                h = rnd.choice((3, 3, 4))
                for y in range(F + 1, F + 1 + h): P(x, y, z, "oak_log", {"axis": "y"})
                leaf_blob(x, F + h + 1, z, 2, 1, 2, BLOSSOM, .82)
                if rnd.random() < .3 and free(x, F + h + 3, z): P(x, F + h + 3, z, "oak_leaves", leaves())
                if rnd.random() < .25: vine_at(x + 1, F + 2, z, "west")
            reserved.add((x, z))
        planted = 0
        for z in (10, 16, 22, 28):
            for x in (4, 13, 21, 30):
                if z <= 8 and x <= 9: continue
                if any(abs(x - a) <= 2 and abs(z - b) <= 2 for (a, b) in wild): continue
                if any(abs(x - a) <= 1 and abs(z - b) <= 1 for (a, b, _, _) in smalls): continue
                if rnd.random() < .08: continue                                  # Luecke in der Reihe
                fruit_tree(x, z)
                planted += 1
        print("  Obstgarten: Obstbaeume", planted + 2)
        for x in (21, 30):                                                       # kurze Reihe im Nordosten
            fruit_tree(x, 4)
        # ---- Erntelager im Suedosten: kleines Pultdach ueber Kisten, Heu und einer Truhe
        for x in range(27, 33):
            for z in range(29, 33):
                reserved.add((x, z))
        for (x, z) in ((27, 29), (32, 29), (27, 32), (32, 32)):
            for y in range(F + 1, F + 3): P(x, y, z, "spruce_fence", {"north": "false", "south": "false", "east": "false", "west": "false", **NOWATER})
        for x in range(27, 33):
            for z in range(29, 33):
                if rnd.random() < .3: continue
                P(x, F + 3, z, "spruce_slab", slab())
        P(30, F + 1, 31, "chest", {"facing": "north", "type": "single", **NOWATER}, {"id": "minecraft:chest", "LootTable": LOOT})
        chests.append((30, F + 1, 31, "north"))
        P(29, F + 1, 31, "barrel", {"facing": "up", "open": "false"}); P(31, F + 1, 31, "composter", {"level": "5"})
        P(28, F + 1, 30, "hay_block", {"axis": "y"}); P(28, F + 1, 31, "hay_block", {"axis": "x"}); P(28, F + 2, 31, "hay_block", {"axis": "y"})
        P(30, F + 1, 30, "spruce_trapdoor", {"facing": "north", "half": "bottom", "open": "false", "powered": "false", **NOWATER})
        # ---- Beerenstraeucher am Zaun, ein paar Kuerbisse
        for _ in range(26):
            a, b = rnd.randint(1, S - 2), rnd.choice((1, 2, S - 3, S - 2))
            x, z = (a, b) if rnd.random() < .5 else (b, a)                     # nahe am Zaun
            if (x, z) in reserved or not free(x, F + 1, z): continue
            P(x, F + 1, z, "sweet_berry_bush", {"age": str(rnd.randint(1, 3))}); P(x, F, z, "grass_block", SNOWLESS)
            reserved.add((x, z))
        for (x, z) in ((5, 14), (6, 15), (28, 26), (19, 30)):
            if (x, z) not in reserved and free(x, F + 1, z): P(x, F + 1, z, "pumpkin")
    else:                 # Pestgrube: Massengrab in der Mitte, Knochen, Kaefig, Holzkreuze, tote Baeume
        for x in range(C - 6, C + 7):
            for z in range(23, 31):
                reserved.add((x, z))
                edge = x in (C - 6, C + 6) or z in (23, 30)
                if edge:
                    P(x, F, z, pick([("coarse_dirt", .4), ("bone_block", .3), ("soul_soil", .3)]),
                      {"axis": "y"} if False else None)
                    if rnd.random() < .3: P(x, F + 1, z, "bone_block", {"axis": rnd.choice("xz")})
                    continue
                P(x, F, z, "air")
                P(x, 0, z, pick([("bone_block", .45), ("soul_soil", .35), ("coarse_dirt", .2)]),
                  {"axis": "y"} if False else None)
                if rnd.random() < .25: P(x, F, z, "skeleton_skull", skull(rnd.randint(0, 15)))
                elif rnd.random() < .15: P(x, F, z, "bone_block", {"axis": rnd.choice("xz")})
        for x in range(C - 6, C + 7):                                       # Weg um die Grube nicht ueberbauen
            for z in (22, 31): reserved.add((x, z))
        CAGE = ((27, 24), (28, 24), (27, 25), (28, 25))
        for (x, z) in CAGE:                                                  # Kaefig
            # 0.99.2: Gitter nur zu den Nachbarn im Kaefig verbinden (vorher standen Stummel nach aussen ab)
            bars = {d: "true" if (x + ddx, z + ddz) in CAGE else "false" for d, (ddx, ddz) in DIR.items()}
            for y in range(F + 1, F + 3):
                P(x, y, z, "iron_bars", {**bars, **NOWATER})
            reserved.add((x, z))
        for x in (27, 28):
            for z in (24, 25): P(x, F + 3, z, "dark_oak_slab", slab())
        dead_tree(5, 5, 8); dead_tree(30, 6, 7); dead_tree(29, 30, 6)
        cypress(6, 28, 7)
        chests.append(shed(3, 13, "east"))
        chests.append(grave_chest(26, 15, "north"))
        grave_rows(21, 31, 11, 18, 3, 3, "south", .1, style="wood", kind="mound")     # 0.99.2: Abstand 3 (Querbalken)
        grave_rows(9, 13, 11, 18, 2, 3, "south", .15, kind="mound")
    assert len(smalls) == SMALL_COUNTS[variant], (variant, len(smalls))
    assert 2 <= len(chests) <= 3, (variant, chests)

    for (cx, cy, cz, _) in chests:
        P(cx, cy + 1, cz, "air") if get(cx, cy + 1, cz) not in ("lantern",) else None

    # ------------------------------------------------------------------ Bewuchs: Farn, Gras, Moos, Blumen
    veg = [("fern", .30), ("short_grass", .30), ("moss_carpet", .2), ("lily_of_the_valley", .03), ("azure_bluet", .02),
           ("oxeye_daisy", .02), ("brown_mushroom", .02), ("dead_bush", .02 if variant != 4 else .2)]
    density = {0: .42, 1: .25, 2: .6, 3: .15, 4: .3, ORCHARD: .55}[variant]
    for x in range(1, S - 1):
        for z in range(1, S - 1):
            if (x, z) in reserved or not free(x, F + 1, z): continue
            ground = get(x, F, z)
            if ground not in ("grass_block", "moss_block", "podzol", "coarse_dirt", "rooted_dirt"): continue
            if rnd.random() > density: continue
            n = pick(veg)
            if variant in (2, ORCHARD) and rnd.random() < .25 and free(x, F + 2, z):   # hohes Gras und grosse Farne
                n2 = rnd.choice(["tall_grass", "large_fern"])
                P(x, F + 1, z, n2, {"half": "lower"}); P(x, F + 2, z, n2, {"half": "upper"})
                continue
            if n in ("fern", "short_grass", "dead_bush", "lily_of_the_valley", "azure_bluet", "oxeye_daisy", "brown_mushroom") \
                    and ground in ("coarse_dirt",) and n != "dead_bush":
                n = "moss_carpet" if rnd.random() < .5 else "short_grass"
            P(x, F + 1, z, n)

    # ------------------------------------------------------------------ Luecken fuellen (oben Luft)
    for x in range(S):
        for z in range(S):
            for y in range(H):
                if (x, y, z) not in grid: P(x, y, z, "air")

    face_vec = {"north": [0, -1], "south": [0, 1], "east": [1, 0], "west": [-1, 0]}
    layout = {
        "size": [S, H, S],
        "heart": list(HEART),
        "variant_marker": [HEART[0] + 1, 0, HEART[2]],
        "sockets": [{"block": list(SOCKET), "facing": [0, 1]}] if variant != ORCHARD else [],   # Obstgarten: keine mittlere Statue
        "candles": candles,
        "chests": [{"pos": [cx, cy, cz], "loot": LOOT, "facing": face_vec[cf]} for (cx, cy, cz, cf) in chests],
        "smalls": [{"block": [x, F + 1, z], "facing": [0, fz], "kind": k} for (x, z, fz, k) in smalls],
        "terrain": {"floor_y": F + 1, "clear": 12, "fill": 8},
    }
    return grid, layout


def save_nbt(grid, path):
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
    root = tag.Compound({"DataVersion": tag.Int(DATA_VERSION), "size": tag.List[tag.Int]([tag.Int(S), tag.Int(H), tag.Int(S)]),
                         "palette": tag.List[tag.Compound](palette), "blocks": tag.List[tag.Compound](blocks),
                         "entities": tag.List[tag.Compound]([])})
    os.makedirs(os.path.dirname(path), exist_ok=True)
    nbtlib.File(root).save(path, gzipped=True)


def main(plan):
    project = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    res = os.path.join(project, "src", "main", "resources")
    dp = os.path.join(res, "datapack", "data", NS)
    def wj(rel, obj):
        p = os.path.join(dp, rel); os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w", encoding="utf-8") as f: json.dump(obj, f, indent=2)
    for v in range(6):                                  # 0.48: 5 = Obstgarten (nicht im Jigsaw-Pool unten)
        grid, layout = build(v)
        save_nbt(grid, os.path.join(dp, "structure", f"forgotten_graveyard_{v}.nbt"))
        with open(os.path.join(res, "layouts", f"graveyard_{v}.json"), "w") as f: json.dump(layout, f, indent=1)
        print(f"Friedhof {v} ({NAMES[v]}): Bloecke {len(grid)}, Kleine {len(layout['smalls'])}, "
              f"Truhen {[c['pos'] for c in layout['chests']]}")
        if plan:
            sym = {"chest": "T", "chiseled_deepslate": "S", "candle": "i", "chiseled_stone_bricks": "E", "polished_deepslate": "D",
                   "iron_bars": "#", "skeleton_skull": "k", "soul_lantern": "L", "lantern": "L", "spruce_door": "/"}
            for z in range(S):
                row = ""
                for x in range(S):
                    ch = "."
                    for y in range(H - 1, 0, -1):
                        b = grid.get((x, y, z))
                        if b and b[0] != "minecraft:air":
                            n = b[0].split(":")[1]
                            ch = sym.get(n, "h" if n.endswith("leaves") else "B" if n.endswith("log") or n.endswith("wood")
                                         else "w" if "wall" in n or "fence" in n else ("o" if y > F else ","))
                            break
                    row += ch
                print("   " + row)
    # Eigenstaendige Friedhoefe
    NAME = "forgotten_graveyard"
    wj(f"worldgen/structure/{NAME}.json", {
        "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/{NAME}", "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "none",  # S1: Gelaende passt das Plugin an
        "start_pool": f"{NS}:nether_marker/start", "size": 1,   # 0.48.1: nur Markierung (sonst baut Vanilla vor dem Plugin-Start roh an den Spawn)
        "start_height": {"absolute": -2}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "max_distance_from_center": 80, "use_expansion_hack": False})
    wj(f"worldgen/template_pool/{NAME}/start.json", {"fallback": "minecraft:empty", "elements": [
        {"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{NAME}_{v}",
                                  "projection": "rigid", "processors": f"{NS}:{NAME}_decay",
                                  "override_liquid_settings": "ignore_waterlogging"}} for v in range(5)]})
    def rule(src, dst, prob):
        return {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": f"minecraft:{src}", "probability": prob},
                "location_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": f"minecraft:{dst}"}
    wj(f"worldgen/processor_list/{NAME}_decay.json", {"processors": [{"processor_type": "minecraft:rule", "rules": [
        rule("stone_bricks", "mossy_stone_bricks", .25), rule("stone_bricks", "cracked_stone_bricks", .15),
        rule("cobblestone", "mossy_cobblestone", .4)]}]})
    # Seltener als Altaere: im Schnitt einer pro 44 x 44 Chunks, nie naeher als 8 Chunks an einer Kirche
    wj(f"worldgen/structure_set/{NAME}.json", {"structures": [{"structure": f"{NS}:{NAME}", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 44, "separation": 28, "salt": 553917201,
                      "exclusion_zone": {"other_set": f"{NS}:ruined_chapel", "chunk_count": 8}}})
    wj(f"tags/worldgen/biome/has_structure/{NAME}.json", {"replace": False, "values": [
        "#minecraft:is_forest", "#minecraft:is_taiga", {"id": "minecraft:windswept_forest", "required": False},
        {"id": "minecraft:pale_garden", "required": False}, "minecraft:meadow"]})   # S2: keine Ebene mehr


if __name__ == "__main__":
    main("--plan" in sys.argv)
