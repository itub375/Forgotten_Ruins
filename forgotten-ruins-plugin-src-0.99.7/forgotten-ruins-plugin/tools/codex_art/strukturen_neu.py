"""Codex-Bilder der neuen Orte (0.96): Nether-Altar mit Dorf, Nether-Kirche, Festung, Himmelskathedrale, Kolosseum.

Gleiche Federzeichnung wie die Oberwelt-Orte (strukturen.py), aber die Bloecke kommen aus dem Bau-Code:
  - Kolosseum   tools/vorschau_kolosseum/Dump2.java  -> kol.txt  (mit Hoellenlandschaft)
  - Kathedrale  tools/vorschau_kathedrale/Dump.java  -> kat.txt
  - Nether-Dorf tools/vorschau_nether_dorf/Dump.java -> dorf.txt (+ Altar aus dem Datapack, preview_nether_altar)
  - Festung     Datapack forgotten_fortress.nbt
  - Nether-Kirche Datapack ruined_chapel.nbt mit Nether-Materialsatz (preview_nether_church), kopfueber

Blickwinkel nach Patrick (10.12.2026): Kolosseum schraeg von oben · Dorf von vorn durch die Strasse auf den Altar ·
Kathedrale von vorn leicht von unten, ganz im Bild · Festung von oben, leicht schraeg seitlich (Innenhof erahnbar) ·
Nether-Kirche seitlich von unten.

Aufruf: python tools/codex_art/strukturen_neu.py <dump-ordner> [eintrag ...]   (schreibt nach tools/static/.../codex/tinte)
"""
import math, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLS = os.path.dirname(HERE)
ROOT = os.path.dirname(TOOLS)
sys.path.insert(0, HERE)
sys.path.insert(0, TOOLS)
import strukturen as ST  # noqa: E402

OUT = os.path.join(ROOT, "tools", "static", "assets", "forgotten_ruins", "textures", "codex", "tinte")
SIZE = (224, 208)


def load_txt(path, dy=0):
    out = {}
    for line in open(path):
        x, y, z, b = line.split(maxsplit=3)
        b = b.strip()
        name = b.split("[")[0].replace("minecraft:", "")
        if name in ("air", "light") or name.startswith("fr:"):
            continue
        props = {}
        if "[" in b:
            for kv in b[b.index("[") + 1:b.rindex("]")].split(","):
                if "=" in kv:
                    k, v = kv.split("=", 1)
                    props[k] = v
        if name in ST.SKIP or any(s in name for s in ST.FLOWERISH):
            continue
        out[(int(x), int(y) + dy, int(z))] = (name, props)
    return out


# ------------------------------------------------------------------------------------------------- Bauten
def kathedrale(dump):
    b = load_txt(os.path.join(dump, "kat.txt"))
    # nur Bau und etwas Boden davor
    return {k: v for k, v in b.items() if abs(k[0]) <= 58 and -95 <= k[2] <= 75 and k[1] >= 1}


def kolosseum(dump):
    # nur der Bau (Dump.java ohne Landschaft) auf ebenem Boden; die Hoellenlandschaft wird als Zeichnung zu unruhig
    b = load_txt(os.path.join(dump, "kol0.txt"))
    return {k: v for k, v in b.items() if k[1] >= 0 and v[0] not in ("fire", "soul_fire")}


def dorf(dump):
    import preview_nether_altar as pa
    grid, size = pa.build("CRIMSON", 7)
    for x in range(-10, 27):
        for z in range(-4, 54):
            if not (0 <= x < size[0] and 0 <= z < size[2]):
                grid.setdefault((x, 1, z), ("netherrack", {}))
    for k, v in load_txt(os.path.join(dump, "dorf.txt")).items():
        grid[k] = v
    return {k: (n.replace("minecraft:", ""), p) for k, (n, p) in grid.items()
            if n not in ST.SKIP and not any(s in n for s in ST.FLOWERISH)}


def festung():
    b, _ = ST.load("forgotten_fortress")
    # Felssockel weg, nur Graben (Lava) und Bau
    return {k: v for k, v in b.items() if k[1] >= 6 or (k[1] == 5 and v[0] == "lava")}


def nether_kirche():
    import preview_nether_church as pc
    cells, size = pc.load()
    grid = pc.build(cells, "CRIMSON", 40, pc.G)
    G = pc.G
    out = {}
    sx, _, sz = size
    for (x, y, z), (n, p) in grid.items():
        if y < G or n in ST.SKIP or any(s in n for s in ST.FLOWERISH):
            continue
        q = dict(p)
        if q.get("half") in ("top", "bottom"):
            q["half"] = "bottom" if q["half"] == "top" else "top"
        if q.get("type") in ("top", "bottom"):
            q["type"] = "bottom" if q["type"] == "top" else "top"
        out[(x, -(y - G), z)] = (n, q)                    # kopfueber: Boden oben, Turm haengt nach unten
    # Felsdecke, an der die Kirche haengt (unregelmaessig, darueber nur angedeutet)
    rng = np.random.default_rng(3)
    for x in range(-5, sx + 5):
        for z in range(-5, sz + 5):
            edge = min(x + 5, sx + 4 - x, z + 5, sz + 4 - z)
            th = 1 + int(rng.integers(0, 2))
            for y in range(1, th + 1):
                out.setdefault((x, y, z), ("netherrack", {}))
            if edge > 3 and rng.random() < 0.05:                        # herabhaengende Zapfen
                for y in range(0, -int(rng.integers(1, 4)), -1):
                    out.setdefault((x, y, z), ("netherrack", {}))
    return out, size


# ------------------------------------------------------------------------------------------------- Farben
# Nether-Stein ist fast schwarz; mit den echten Farben plus Zufallsrauschen wird die Schraffur zu einer dunklen Masse.
# Daher fuer die Zeichnung wenige, klar getrennte Tonwerte je Materialgruppe.
_orig_color = ST.color


def nether_color(n):
    if n in ("lava", "magma_block", "fire", "soul_fire", "lantern", "soul_lantern", "shroomlight", "glowstone"):
        return (250, 236, 200)
    if "bars" in n or "chain" in n or "skull" in n:
        return (70, 66, 70)
    if any(k in n for k in ("crimson", "warped", "stem", "hyphae", "planks", "nether_wart", "wart_block")):
        return (150, 118, 104)
    if n in ("netherrack", "crimson_nylium", "warped_nylium", "soul_soil", "soul_sand", "gravel", "basalt"):
        return (186, 160, 146)
    if "polished_blackstone" == n or n.startswith("polished_deepslate") or "tiles" in n or n.endswith("_slab"):
        return (176, 170, 168)
    if "blackstone" in n or "deepslate" in n or "nether_brick" in n or "basalt" in n:
        return (136, 128, 130)
    return _orig_color(n)


# ------------------------------------------------------------------------------------------------- Ansichten
def views(dump):
    return {
        # Kolosseum: schraeg von oben, vom Haupttor (Sueden) etwas seitlich, Thron im Norden im Blick
        "kathedrale_hoelle": dict(blocks=lambda: kolosseum(dump), eye=(70, 92, 150), look=(0, 4, -8), fov=0.74, tone=1.3, pale=0.25, edge=20),
        # Nether-Dorf: in der Strasse stehend, Blick nach Norden auf den Altar
        "altaere_nether": dict(blocks=lambda: dorf(dump), eye=(12.5, 7, 44), look=(8.5, 4, 7), fov=0.62, tone=1.1, pale=0.25, edge=6),
        # Kathedrale: von vorn (Sueden), leicht von unten, ganz im Bild
        "kathedrale_himmel": dict(blocks=lambda: kathedrale(dump), eye=(0, 2.0, 200), look=(0, 50, 0), fov=0.80, tone=1.05, edge=10),
        # Festung: von oben, leicht schraeg von der Seite, Innenhof erahnbar
        "kloster_nether": dict(blocks=festung, eye=None, look=None, fov=0.92, tone=1.05, pale=0.2, edge=14),
        # Nether-Kirche: kopfueber, seitlich von unten
        "kirchen_nether": dict(blocks=None, eye=None, look=None, fov=1.0, tone=1.1, pale=0.25, edge=8),
    }


def bbox(b):
    a = np.array(list(b.keys()))
    return a.min(0), a.max(0)


def render(entry, dump):
    v = views(dump)[entry]
    if entry == "kirchen_nether":
        b, size = nether_kirche()
        sx, _, sz = size
        lo, hi = bbox(b)
        eye = (sx / 2 - 6, lo[1] - 6, sz + 52)                    # seitlich von unten (Suedseite)
        look = (sx / 2, lo[1] * 0.1, sz / 2)
    elif entry == "kloster_nether":
        b = v["blocks"]()
        lo, hi = bbox(b)
        c = (lo + hi) / 2
        eye = (c[0] + 34, hi[1] + 62, c[2] + 88)
        look = (c[0], lo[1] + 18, c[2] - 4)
    else:
        b = v["blocks"]()
        eye, look = v["eye"], v["look"]
    cam = ST.Camera(np.array(eye, float), np.array(look, float), 1.0)
    ST.color = nether_color if entry != "kathedrale_himmel" else _orig_color
    try:
        sc = ST.build_scene(b, is_fig=True, pale=v.get("pale", 0.5))
    finally:
        ST.color = _orig_color
    out = ST.render_persp(sc, cam, ambient=0.6, fov=v["fov"])
    import stile as S
    # Aus der Ferne liegen auf einer schraegen Flaeche zwischen Nachbarpixeln mehrere Bloecke Tiefe: ohne hoehere
    # Schwelle wird jede Blockgrenze zur Kante und das Bild zur dunklen Masse
    orig_edges = S._edges
    S._edges = lambda o, depth_thr=1.5: orig_edges(o, depth_thr=v.get("edge", 1.5))
    try:
        img = S.tinte(out, SIZE, background=None, tone=v["tone"], shadow=False, ground=False)
    finally:
        S._edges = orig_edges
    return ST.frame(img)


if __name__ == "__main__":
    dump = sys.argv[1]
    entries = sys.argv[2:] or list(views(dump))
    os.makedirs(OUT, exist_ok=True)
    for e in entries:
        import time
        t = time.time()
        img = render(e, dump)
        Image.fromarray(img, "RGBA").save(os.path.join(OUT, e + ".png"))
        print(e, img.shape, f"{time.time() - t:.0f}s")
