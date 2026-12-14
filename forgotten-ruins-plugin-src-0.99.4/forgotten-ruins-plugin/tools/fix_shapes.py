"""0.98: Nachbearbeitung der Bauplaene (Kirche, Kloster) – Formen wie im Spiel.

Das Plugin setzt die Bloecke ohne Nachbar-Updates (BlockCanvas). Was die Vorlage nicht schon richtig mitbringt, bleibt
so stehen: gerade Treppen an Ecken, Glasscheiben, die nicht zur Wand passen, Zaeune ohne Verbindung. Diese Stufe rechnet
die Zustaende so aus, wie Minecraft sie nach einem Nachbar-Update haette, und raeumt ein paar Bau-Fehler weg:

  * Treppen: Eck-Formen (inner/outer) nach den Regeln von StairBlock
  * Glasscheiben, Gitter, Zaeune, Mauern: Verbindungen zu Nachbarn
  * Wandfackeln ohne Halt: an eine Wand mit Halt drehen, sonst entfernen
  * Kerzen, Koepfe, Toepfe ueber einer unteren Stufe (halber Block): Stufe wird obere Stufe, sonst schweben sie
  * Kerzen/Fackeln/Teppiche ohne festen Block darunter: weg

grid: {(x, y, z): (name, props, nbt)} wie in build_church.py / build_monastery.py (Namen mit "minecraft:").
"""

DIRS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}
CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}

NOT_FULL = ("air", "vine", "cobweb", "carpet", "candle", "torch", "skull", "head", "lantern", "chain", "bars", "pane",
            "fern", "bush", "flower", "button", "ladder", "sign", "_slab", "_stairs", "_wall", "_fence", "door",
            "trapdoor", "pot", "lectern", "rod", "bell", "campfire", "brewing", "water", "lava", "rail", "plate",
            "sapling", "azalea", "roots", "moss_carpet", "dandelion", "poppy", "tulip", "orchid", "allium",
            "bluet", "daisy", "cornflower", "lily", "rose", "lilac", "peony", "wheat", "carrots", "potatoes",
            "beetroots", "cauldron", "anvil", "hopper", "chest", "barrel_", "glass_pane", "end_rod", "leaves",
            "structure_void", "bed", "banner", "frame", "dripleaf", "spore", "hanging", "pickle", "egg", "cake",
            "stonecutter", "grindstone", "composter", "enchanting", "scaffolding", "piston", "glow_lichen", "sculk_vein")


def short(b):
    return b[0].split(":", 1)[1] if b else None


def full(b):
    """Voller, fester Block (Flaeche traegt Fackeln, Scheiben verbinden sich)."""
    if b is None: return False
    n = short(b)
    if n in ("air", "cave_air", "water", "lava"): return False
    if n.endswith("_glass") or n == "glass" or n == "tinted_glass": return True
    if n in ("short_grass", "tall_grass", "grass", "snow", "seagrass", "tall_seagrass"): return False
    return not any(k in n for k in NOT_FULL)


def is_stairs(b): return b is not None and short(b).endswith("_stairs")
def is_pane(b): return b is not None and (short(b).endswith("glass_pane") or short(b) == "iron_bars")
def is_fence(b): return b is not None and short(b).endswith("_fence")
def is_gate(b): return b is not None and short(b).endswith("_fence_gate")
def is_wall(b): return b is not None and short(b).endswith("_wall") and "wall_" not in short(b) and short(b) != "wall"


def _stair_shape(grid, k, b):
    p = b[1]
    f, half = p.get("facing"), p.get("half", "bottom")
    if f not in DIRS: return None

    def at(d):
        dx, dy, dz = DIRS[d]
        return grid.get((k[0] + dx, k[1] + dy, k[2] + dz))

    def can_take(face):
        n = at(face)
        return not is_stairs(n) or n[1].get("facing") != f or n[1].get("half", "bottom") != half

    behind = at(f)
    if is_stairs(behind) and behind[1].get("half", "bottom") == half:
        d2 = behind[1].get("facing")
        if d2 in DIRS and (DIRS[d2][0] != 0) != (DIRS[f][0] != 0) and can_take(OPP[d2]):
            return "outer_left" if d2 == CCW[f] else "outer_right"
    front = at(OPP[f])
    if is_stairs(front) and front[1].get("half", "bottom") == half:
        d3 = front[1].get("facing")
        if d3 in DIRS and (DIRS[d3][0] != 0) != (DIRS[f][0] != 0) and can_take(d3):
            return "inner_left" if d3 == CCW[f] else "inner_right"
    return "straight"


def _fence_family(n):
    return "nether" if n.startswith("nether_brick") else "wood"


def _no_support(bn):
    """0.99.2: Bloecke, auf denen ein Kopf/eine Kerze sichtbar in der Luft steht (Kopf auf Kopf, Kopf auf Kerze ...)."""
    if not bn: return True
    return (bn.endswith("skeleton_skull") or bn.endswith("candle") or bn in ("cobweb", "vine", "chain", "short_grass",
            "fern", "dead_bush", "moss_carpet", "glow_lichen") or bn.endswith("_carpet") or bn.endswith("lantern"))


def fix(grid, log=print):
    stats = {"treppen": 0, "scheiben": 0, "zaeune": 0, "mauern": 0, "fackeln_gedreht": 0, "fackeln_weg": 0,
             "stufen_oben": 0, "deko_weg": 0, "schaedel_weg": 0}

    # --- Wandfackeln ohne Halt
    for k, b in list(grid.items()):
        n = short(b)
        if not n or not n.endswith("wall_torch"): continue
        f = b[1].get("facing")
        if f in DIRS:
            dx, _, dz = DIRS[f]
            if full(grid.get((k[0] - dx, k[1], k[2] - dz))): continue
        for g in ("north", "south", "east", "west"):
            dx, _, dz = DIRS[g]
            if full(grid.get((k[0] - dx, k[1], k[2] - dz))):
                p = dict(b[1]); p["facing"] = g
                grid[k] = (b[0], p, b[2]); stats["fackeln_gedreht"] += 1
                break
        else:
            grid[k] = ("minecraft:air", {}, None); stats["fackeln_weg"] += 1

    # --- Dinge, die auf einem Block stehen: halbe Stufe darunter -> obere Stufe; nichts darunter -> weg
    STAND = ("candle", "skeleton_skull", "wither_skeleton_skull", "flower_pot", "potted_")
    for k, b in list(grid.items()):
        n = short(b)
        if not n: continue
        if not (n.endswith("candle") or n.startswith("potted_") or n in ("flower_pot", "skeleton_skull", "wither_skeleton_skull")
                or (n.endswith("lantern") and b[1].get("hanging") == "false")):
            continue
        below = grid.get((k[0], k[1] - 1, k[2]))
        bn = short(below)
        if bn and bn.endswith("_slab") and below[1].get("type") == "bottom":
            p = dict(below[1]); p["type"] = "top"
            grid[(k[0], k[1] - 1, k[2])] = (below[0], p, below[2]); stats["stufen_oben"] += 1
        elif below is None or bn in ("air", "cave_air") or (bn and bn.endswith("_carpet")) or _no_support(bn):
            if n.endswith("candle") or n.startswith("potted_") or n == "flower_pot":
                grid[k] = ("minecraft:air", {}, None); stats["deko_weg"] += 1
            elif n.endswith("skeleton_skull"):                   # 0.99.2: schwebende Schaedel (auch auf Schaedel/Kerze)
                grid[k] = ("minecraft:air", {}, None); stats["schaedel_weg"] += 1

    # --- Treppen-Formen (erst alle berechnen, dann setzen: Formen haengen nur von facing/half ab)
    shapes = {}
    for k, b in grid.items():
        if is_stairs(b):
            s = _stair_shape(grid, k, b)
            if s and b[1].get("shape", "straight") != s: shapes[k] = s
    for k, s in shapes.items():
        b = grid[k]; p = dict(b[1]); p["shape"] = s
        grid[k] = (b[0], p, b[2]); stats["treppen"] += 1

    # --- Verbindungen
    def nb(k, d):
        dx, _, dz = DIRS[d]
        return grid.get((k[0] + dx, k[1], k[2] + dz))

    new = {}
    for k, b in grid.items():
        n = short(b)
        if not n: continue
        if is_pane(b):
            # Achse wie gebaut (Fenster liegen in der Mauer). Zur Mauer hin verbinden, quer dazu nur zu anderen
            # Scheiben. Hat die gebaute Achse auf keiner Seite Halt, die andere aber schon: Scheibe war falsch gedreht.
            sup = lambda d: is_pane(nb(k, d)) or full(nb(k, d)) or is_wall(nb(k, d))
            ax_ew = b[1].get("east") == "true" or b[1].get("west") == "true"
            ax_ns = b[1].get("north") == "true" or b[1].get("south") == "true"
            if ax_ew == ax_ns: continue                              # frei oder schon Ecke/Kreuz: lassen
            along, across = (("east", "west"), ("north", "south")) if ax_ew else (("north", "south"), ("east", "west"))
            if not any(sup(d) for d in along):
                if all(full(nb(k, d)) for d in across): along, across = across, along   # in einer Mauerluecke quer
                else: continue                                       # frei haengend (z. B. Orgelpfeifen): lassen
            con = {d: True for d in along}                           # entlang der Mauer durchgehend (keine Stummel)
            con.update({d: is_pane(nb(k, d)) for d in across})
            p = dict(b[1])
            for d, c in con.items(): p[d] = "true" if c else "false"
            if p != b[1]: new[k] = (b[0], p, b[2]); stats["scheiben"] += 1
        elif is_fence(b):
            fam = _fence_family(n)
            con = {}
            for d in DIRS:
                o = nb(k, d)
                con[d] = (is_fence(o) and _fence_family(short(o)) == fam) or full(o) or \
                         (is_gate(o) and (o[1].get("facing") in ("east", "west")) == (d in ("north", "south")))
            p = dict(b[1])
            for d, c in con.items(): p[d] = "true" if c else "false"
            if p != b[1]: new[k] = (b[0], p, b[2]); stats["zaeune"] += 1
        elif is_wall(b):
            con = {d: is_wall(nb(k, d)) or is_pane(nb(k, d)) or full(nb(k, d)) or is_gate(nb(k, d)) for d in DIRS}
            above = grid.get((k[0], k[1] + 1, k[2]))
            tall = full(above)
            p = dict(b[1])
            for d, c in con.items(): p[d] = ("tall" if tall else "low") if c else "none"
            straight = (con["north"] and con["south"] and not con["east"] and not con["west"]) or \
                       (con["east"] and con["west"] and not con["north"] and not con["south"])
            p["up"] = "false" if straight and not (above is not None and (is_wall(above) or short(above).endswith("torch")
                                                                       or short(above).endswith("lantern"))) else "true"
            if p != b[1]: new[k] = (b[0], p, b[2]); stats["mauern"] += 1
    grid.update(new)
    log("Formen: " + ", ".join(f"{k} {v}" for k, v in stats.items()))
    return stats


def report_floating_torches(grid):
    out = []
    for k, b in grid.items():
        n = short(b)
        if n and n.endswith("wall_torch"):
            dx, _, dz = DIRS[b[1]["facing"]]
            if not full(grid.get((k[0] - dx, k[1], k[2] - dz))): out.append(k)
    return out


# ---------------------------------------------------------------------------------------------------------------------
# 0.99.2: Treppenlaeufe, die gegen einen Block enden (letzte Stufe fehlt, man muss springen) oder einen ganzen Block
# ueber dem Boden beginnen. Gilt nur fuer begehbare Treppen (unten, gerade, Luft darueber), nicht fuer Daecher an Mauern.
def _air(b):
    return b is None or b[0].split(":")[-1] in ("air", "cave_air") or b[0].split(":")[-1].endswith("_carpet")


ROOF_STAIRS = {"brick_stairs", "granite_stairs", "mud_brick_stairs", "red_sandstone_stairs", "smooth_red_sandstone_stairs",
               "deepslate_tile_stairs", "nether_brick_stairs", "red_nether_brick_stairs"}


def fix_stairs(grid, log=print, max_pass=3):
    added_top = added_bottom = 0
    for _ in range(max_pass):
        changed = 0
        for (x, y, z), b in list(grid.items()):
            if b is None or not b[0].endswith("_stairs"): continue
            if b[0].split(":")[-1] in ROOF_STAIRS: continue                 # Daecher und Schutt
            p = b[1]
            if p.get("half", "bottom") != "bottom" or p.get("shape", "straight") != "straight": continue
            f = p.get("facing")
            if f not in DIRS: continue
            dx, _, dz = DIRS[f]
            if not _air(grid.get((x, y + 1, z))) or not _air(grid.get((x, y + 2, z))): continue
            # oben: Block hinter der letzten Stufe, darueber frei -> eine Stufe fehlt
            up = grid.get((x + dx, y + 1, z + dz))
            if (full(up) and _air(grid.get((x + dx, y + 2, z + dz))) and _air(grid.get((x + dx, y + 3, z + dz)))
                    and (full(grid.get((x + 2 * dx, y + 1, z + 2 * dz))) or grid.get((x + 2 * dx, y + 1, z + 2 * dz), ("",))[0].endswith("_slab"))
                    and _air(grid.get((x + 2 * dx, y + 2, z + 2 * dz)))):
                grid[(x + dx, y + 1, z + dz)] = (b[0], dict(p), None)
                added_top += 1; changed += 1
                continue
            # unten: vor der ersten Stufe liegt der Boden einen ganzen Block tiefer
            front, below = grid.get((x - dx, y, z - dz)), grid.get((x - dx, y - 1, z - dz))
            if (_air(front) and _air(below) and full(grid.get((x - dx, y - 2, z - dz)))
                    and _air(grid.get((x - dx, y + 1, z - dz))) and full(grid.get((x, y - 1, z)))):
                grid[(x - dx, y - 1, z - dz)] = (b[0], dict(p), None)
                added_bottom += 1; changed += 1
        if not changed: break
    log("  Treppen: %d letzte Stufen ergaenzt, %d erste Stufen ergaenzt" % (added_top, added_bottom))
    return added_top + added_bottom
