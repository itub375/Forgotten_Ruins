"""Erzeugt den verwahrlosten Waldaltar (forgotten_shrine.nbt) samt Weltgenerierung und Beute.

Aufruf:  python tools/build_shrine.py [--plan]     (aus dem Projektordner)

Schreibt ins mitgebrachte Datapack (src/main/resources/datapack) und die wichtigen Punkte
nach src/main/resources/layouts/shrine.json. Nur Vanilla-Bloecke: Sockel = gemeisselter Tuff,
Herz = verstaerkter Tiefenschiefer unter der Truhe.

Aufbau (Draufsicht, Norden oben, Mitte = Spalte/Zeile 8):
    - Norden: Mauerreste
    - z=4:    Sockel mit der Statue (Blick nach Sueden), vier Kerzen an den Ecken
    - z=8:    Altartisch aus drei Bloecken, darunter (im Boden) die Truhe, darunter das Altar-Herz
    - Sueden: Pflasterweg zum Altar
    - ringsum umgestuerzte und abgebrochene Saeulen, Moos, Farn, Knochen
Ebenen: y=0 Fundament (Herz), y=1 Bodenbelag (auf Gelaendehoehe), ab y=2 alles Sichtbare.
"""
import json, math, os, random, sys
import nbtlib
from nbtlib import tag

random.seed(2610)
NS, NAME = "forgotten_ruins", "forgotten_shrine"
DATA_VERSION = 3465          # wie die Kirche: aeltere Daten werden von Minecraft automatisch aktualisiert
SIZE = 17
C = 8                        # Mitte
F = 1                        # Bodenebene
grid = {}

def P(x, y, z, name, props=None, nbt=None):
    grid[(x, y, z)] = ((name if ":" in name else "minecraft:" + name), dict(props or {}), nbt)
def get(x, y, z): return grid.get((x, y, z))
def pick(table):
    r, acc = random.random(), 0
    for name, w in table:
        acc += w
        if r < acc: return name
    return table[-1][0]
def st(facing, half="bottom"): return {"facing": facing, "half": half, "shape": "straight", "waterlogged": "false"}
def candle(n, lit=True): return "candle", {"candles": str(n), "lit": "true" if lit else "false", "waterlogged": "false"}
def skull(): return "skeleton_skull", {"powered": "false", "rotation": str(random.randint(0, 15))}
WALLP = {"up": "true", "north": "none", "south": "none", "east": "none", "west": "none", "waterlogged": "false"}
SNOWLESS = {"snowy": "false"}
SOIL = {"grass_block", "moss_block", "coarse_dirt", "podzol", "dirt"}

def floor_tile(r):
    if r < 3.5:
        return pick([("mossy_stone_bricks", .30), ("cracked_stone_bricks", .25), ("stone_bricks", .25), ("mossy_cobblestone", .12), ("gravel", .08)])
    return pick([("mossy_stone_bricks", .22), ("cracked_stone_bricks", .14), ("stone_bricks", .10), ("mossy_cobblestone", .12),
                 ("cobblestone", .05), ("gravel", .05), ("coarse_dirt", .10), ("moss_block", .12), ("grass_block", .10)])
def pillar_stone(): return pick([("mossy_stone_bricks", .45), ("cracked_stone_bricks", .30), ("stone_bricks", .25)])

# ---------------------------------------------------------------- Fundament, Boden, Freiraum
for x in range(SIZE):
    for z in range(SIZE):
        r = math.hypot(x - C, z - C)
        if r > 8.2: continue
        if r <= 7.0:
            for y in range(2, 7):                  # Gelaendebuckel ueber dem Platz entfernen
                P(x, y, z, "air")
        if r <= 6.8:
            P(x, 0, z, pick([("dirt", .5), ("cobblestone", .3), ("stone", .2)]))
        on_path = 6 <= x <= 10 and z >= 9
        chance = 1.0 if r <= 4.6 else max(0.0, 1 - (r - 4.6) / 2.6)
        if on_path and r <= 8.2: chance = max(chance, 0.8)
        if random.random() < chance:
            n = floor_tile(r)
            P(x, F, z, n, SNOWLESS if n == "grass_block" else None)

# ---------------------------------------------------------------- Sockel mit Statue (Norden)
SOCKET = (C, 4)
for dx in (-1, 0, 1):
    for dz in (-1, 0, 1):
        P(SOCKET[0] + dx, F, SOCKET[1] + dz, pick([("mossy_stone_bricks", .6), ("cracked_stone_bricks", .4)]))
P(SOCKET[0], F + 1, SOCKET[1], "chiseled_tuff")                      # Sockel, hierauf steht die Statue
for dx, dz, f in ((0, -1, "south"), (0, 1, "north"), (-1, 0, "east"), (1, 0, "west")):
    P(SOCKET[0] + dx, F + 1, SOCKET[1] + dz, "mossy_stone_brick_stairs", st(f))
for dx, dz, n in ((-1, -1, 3), (1, -1, 2), (-1, 1, 4), (1, 1, 1)):
    P(SOCKET[0] + dx, F + 1, SOCKET[1] + dz, *candle(n))

# ---------------------------------------------------------------- Altar mit verborgener Truhe
ALTAR = (C, 8)
ax, az = ALTAR
P(ax, 0, az, "reinforced_deepslate")                                # Herz direkt unter der Truhe
P(ax, F, az, "chest", {"facing": "south", "type": "single", "waterlogged": "false"},
  {"id": "minecraft:chest", "LootTable": f"{NS}:chests/{NAME}"})    # Truhe auf Bodenhoehe, unter der Platte
P(ax, F + 1, az, "cracked_stone_bricks")                             # rissige Altarplatte (verdeckt die Truhe)
P(ax - 1, F + 1, az, "stone_brick_stairs", st("east", "top"))
P(ax + 1, F + 1, az, "stone_brick_stairs", st("west", "top"))
P(ax - 1, F + 2, az, *candle(2))
P(ax, F + 2, az, *candle(3))
P(ax + 1, F + 2, az, *candle(1))
for dx in (-1, 1):                                                  # Stufe vor dem Altar
    P(ax + dx, F, az + 1, "mossy_stone_bricks")
P(ax, F, az + 1, "cracked_stone_bricks")
P(ax - 2, F + 1, az + 1, *skull())
P(ax + 2, F + 1, az - 1, "bone_block", {"axis": "x"})

# ---------------------------------------------------------------- Mauerreste im Norden
for x in range(3, 14):
    if random.random() < 0.25: continue
    h = random.choice([1, 1, 2, 2, 3])
    for y in range(F + 1, F + 1 + h):
        P(x, y, 1, pick([("mossy_cobblestone", .4), ("mossy_stone_bricks", .35), ("cracked_stone_bricks", .25)]))
    if random.random() < 0.35:
        P(x, F + 1 + h, 1, "mossy_cobblestone_wall", WALLP)
    P(x, F, 1, "mossy_cobblestone")

# ---------------------------------------------------------------- Saeulen (abgebrochen) und eine umgestuerzte
PILLARS = [((3, 4), 4), ((13, 4), 2), ((2, 9), 1), ((14, 10), 3), ((4, 13), 0), ((12, 14), 2)]
for (px, pz), h in PILLARS:
    P(px, F, pz, "chiseled_stone_bricks")
    for y in range(F + 1, F + 1 + h):
        P(px, y, pz, pillar_stone())
    top = F + 1 + h
    r = random.random()
    if h >= 2 and r < 0.45:
        P(px, top, pz, *candle(random.randint(1, 3)))
    elif r < 0.7:
        P(px, top, pz, "moss_carpet")
    elif h >= 1:
        P(px, top, pz, "mossy_stone_brick_slab", {"type": "bottom", "waterlogged": "false"})
for x in range(10, 13):                                              # umgestuerzte Saeule
    P(x, F + 1, 12, pillar_stone() if x != 12 else "chiseled_stone_bricks")
P(13, F + 1, 12, "mossy_stone_brick_slab", {"type": "bottom", "waterlogged": "false"})

# ---------------------------------------------------------------- Bewuchs, Knochen, Spinnweben
for x in range(SIZE):
    for z in range(SIZE):
        below = get(x, F, z)
        here = get(x, F + 1, z)
        if below is None or (here is not None and here[0] != "minecraft:air"): continue
        floor = below[0].split(":")[1]
        r = random.random()
        if floor in SOIL and r < 0.45:
            P(x, F + 1, z, random.choice(["grass", "grass", "fern"]))
        elif floor not in SOIL and floor != "gravel" and r < 0.22:
            P(x, F + 1, z, "moss_carpet")
        elif r < 0.25:
            if random.random() < 0.5: P(x, F + 1, z, "bone_block", {"axis": random.choice("xyz")})
            else: P(x, F + 1, z, "cobweb")
for (x, y, z) in [(3, F + 5, 4), (13, F + 3, 5), (14, F + 4, 10)]:
    if get(x, y, z) is None or get(x, y, z)[0] == "minecraft:air":
        P(x, y, z, "cobweb")

# ---------------------------------------------------------------- Luecken fuellen
# Wie bei der Kirche: der ganze Quader wird festgelegt, damit kein Gelaende, Wasser oder Baum darin stehen bleibt.
_xs, _ys, _zs = zip(*grid.keys())
for x in range(0, max(_xs) + 1):
    for z in range(0, max(_zs) + 1):
        for y in range(0, max(_ys) + 1):
            if (x, y, z) in grid: continue
            if y > F: P(x, y, z, "air")
            elif y == F: P(x, y, z, "grass_block", {"snowy": "false"})
            else: P(x, y, z, "dirt")

# ---------------------------------------------------------------- Speichern
def save(res):
    layout = {"size": None, "heart": [ax, 0, az], "sockets": [{"block": [SOCKET[0], F + 1, SOCKET[1]], "facing": [0, 1]}],
              "candles": sorted([list(k) for k, v in grid.items() if v[0] == "minecraft:candle" and v[1].get("lit") == "true"]),
              "chests": [{"pos": [ax, F, az], "loot": f"{NS}:chests/{NAME}", "facing": [0, 1]}],
              "plate": [ax, F + 1, az], "trigger": {"radius": 20, "max_dy": 12},
              "terrain": {"floor_y": F + 1, "clear": 10, "fill": 8}}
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
    xs, ys, zs = zip(*grid.keys())
    size = (max(xs) + 1, max(ys) + 1, max(zs) + 1)
    layout["size"] = list(size)
    root = tag.Compound({"DataVersion": tag.Int(DATA_VERSION), "size": tag.List[tag.Int]([tag.Int(v) for v in size]),
                         "palette": tag.List[tag.Compound](palette), "blocks": tag.List[tag.Compound](blocks),
                         "entities": tag.List[tag.Compound]([])})
    def dd(p): os.makedirs(os.path.dirname(p), exist_ok=True); return p
    nbtlib.File(root).save(dd(f"{res}/data/{NS}/structure/{NAME}.nbt"), gzipped=True)
    def wj(path, obj):
        with open(dd(f"{res}/{path}"), "w") as f: json.dump(obj, f, indent=2)

    wj(f"data/{NS}/worldgen/structure/{NAME}.json", {
        "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/{NAME}", "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "none",  # S1: Gelaende passt das Plugin an
        "start_pool": f"{NS}:nether_marker/start", "size": 1,   # 0.48.1: nur Markierung (sonst baut Vanilla vor dem Plugin-Start roh an den Spawn)
        "start_height": {"absolute": -2}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "max_distance_from_center": 80, "use_expansion_hack": False})
    wj(f"data/{NS}/worldgen/template_pool/{NAME}/start.json", {"fallback": "minecraft:empty", "elements": [
        {"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{NAME}",
                                  "projection": "rigid", "processors": f"{NS}:{NAME}_decay",
                                  "override_liquid_settings": "ignore_waterlogging"}}]})
    def rule(src, dst, prob):
        return {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": f"minecraft:{src}", "probability": prob},
                "location_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": f"minecraft:{dst}"}   # 26.x: Blockzustand als Text (oder {"id": ...})
    wj(f"data/{NS}/worldgen/processor_list/{NAME}_decay.json", {"processors": [{"processor_type": "minecraft:rule", "rules": [
        rule("stone_bricks", "mossy_stone_bricks", .3), rule("stone_bricks", "cracked_stone_bricks", .2),
        rule("cobblestone", "mossy_cobblestone", .5)]}]})
    # Mindestens 32 Chunks (512 Bloecke) zwischen zwei Altaeren, im Schnitt einer pro 40 x 40 Chunks,
    # und keiner naeher als 10 Chunks an einer Kirche.
    wj(f"data/{NS}/worldgen/structure_set/{NAME}.json", {"structures": [{"structure": f"{NS}:{NAME}", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 40, "separation": 32, "salt": 284913577,
                      "exclusion_zone": {"other_set": f"{NS}:ruined_chapel", "chunk_count": 10}}})
    wj(f"data/{NS}/tags/worldgen/biome/has_structure/{NAME}.json", {"replace": False, "values": [
        "#minecraft:is_forest", "#minecraft:is_taiga",   # S2: nur Waelder, Taiga, Zerkluefteter Wald, Blasser Garten, Wiese
        {"id": "minecraft:windswept_forest", "required": False}, {"id": "minecraft:pale_garden", "required": False}, "minecraft:meadow"]})
    # 0.30 (Phase 5, NE2): Nether-Altar. Gleiche Vorlage, eigenes Raster (~320 Bloecke, mind. 12 Chunks Abstand) und
    # Nether-Biome ohne Basaltdeltas. Die Hoehe ist egal: das Plugin faengt den Ort ab und sucht den Boden selbst.
    wj(f"data/{NS}/worldgen/structure/nether_shrine.json", {
        "type": "minecraft:jigsaw", "biomes": f"#{NS}:has_structure/nether_shrine", "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "none", "start_pool": f"{NS}:nether_marker/start", "size": 1,   # 0.33.1: nur Markierung, das Plugin baut selbst
        "start_height": {"absolute": 64}, "max_distance_from_center": 80, "use_expansion_hack": False})
    wj(f"data/{NS}/worldgen/structure_set/nether_shrine.json", {"structures": [{"structure": f"{NS}:nether_shrine", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 20, "separation": 12, "salt": 731049286}})
    wj(f"data/{NS}/tags/worldgen/biome/has_structure/nether_shrine.json", {"values": [
        "minecraft:nether_wastes", "minecraft:crimson_forest", "minecraft:warped_forest", "minecraft:soul_sand_valley"]})
    # Beute, Karten und Verzauberungen: tools/gen_loot.py (Phase 2)
    print("Altar:", size, "Bloecke:", len(blocks), "Palette:", len(palette), "Kerzen:", len(layout["candles"]))
    lp = os.path.join(os.path.dirname(res), "layouts", "shrine.json")
    os.makedirs(os.path.dirname(lp), exist_ok=True)
    with open(lp, "w") as f: json.dump(layout, f, indent=1)

if __name__ == "__main__":
    project = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    save(os.path.join(project, "src", "main", "resources", "datapack"))
    # Draufsicht als Text (zum Pruefen)
    if "--plan" in sys.argv:
        sym = {"chest": "T", "weathered_statue_socket": "S", "shrine_heart": "H", "candle": "i", "cracked_stone_bricks": "#",
               "stone_brick_stairs": "=", "mossy_stone_brick_stairs": "-", "air": " "}
        for z in range(SIZE):
            row = ""
            for x in range(SIZE):
                ch = "."
                for y in range(6, -1, -1):
                    b = get(x, y, z)
                    if b and b[0] != "minecraft:air":
                        n = b[0].split(":")[1]
                        ch = sym.get(n, "o" if y > 1 else ",")
                        break
                row += ch
            print(row)
