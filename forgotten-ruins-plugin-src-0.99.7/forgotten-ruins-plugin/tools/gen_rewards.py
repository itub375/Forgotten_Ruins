"""Texturen und Modelle der Boss-Belohnungen (Phase 6.7) ins Ressourcenpaket schreiben.

Aufruf:  python tools/gen_rewards.py [--preview]     (gen_pack.py ruft es am Ende selbst auf)

  - sieben Item-Bilder (16x16) aus den ASCII-Vorlagen unten: Statue des Ophaniel, Schwingen des Ophanim,
    Auge des Ophanim, Statue des Satans, Schwert des Satans, Herz des Satans, Schaedel des Satans
  - Schaedel des Satans (BL6): 3D-Modell fuer Kopf, Hand, Boden und Rahmen; im Inventar das flache Bild
  - Flugbild der Schwingen: Ausruestung "forgotten_ruins:ophanim_wings" mit eigener Elytra-Textur (64x32)
  - --preview: docs/belohnungen_vorschau.png
"""
import json, os, sys
import numpy as np
from PIL import Image

NS = "forgotten_ruins"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "resourcepack", "assets", NS)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, separators=(",", ":"), ensure_ascii=False)


def hexrgb(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def from_ascii(rows, palette):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    img = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img[y, x] = hexrgb(palette[ch])
    return img


# ====================================================================== Item-Bilder
# Statue des Ophaniel: zwei goldene Ringe ueber Kreuz, Augen auf der Felge, weisser Lichtkern, kleiner Sockel.
OPHANIEL = [
    ".....oooooo.....",
    "...ooGGEGGGoo...",
    "..oGgoooooogGo..",
    ".oGo.oGGGo..oGo.",
    ".oEo.GoWWoG.oEo.",
    "oGo.oGWWWWGo.oGo",
    "oGo.GWWYYWWG.oGo",
    "oEo.GWYYYYWG.oEo",
    "oGo.oGWWWWGo.oGo",
    ".oGo.GoWWoG.oGo.",
    ".oEo..oGGGo.oEo.",
    "..oGgoooooogGo..",
    "...ooGGEGGGoo...",
    ".....oooooo.....",
    "....ossssssso...",
    "...oSSSSSSSSSo..",
]
OPHANIEL_PAL = {"o": "#6b4e12", "G": "#f4cf5a", "g": "#c79a26", "E": "#3b6fd4", "W": "#fffdf2", "Y": "#fff1b8",
                "s": "#cfd2d6", "S": "#eceff1"}

# Schwingen des Ophanim: zwei weisse Fluegel mit goldenen Spitzen und je einem Auge.
WINGS = [
    "................",
    "..oo........oo..",
    ".oWWo......oWWo.",
    ".oWWWo....oWWWo.",
    "oWWWWWo..oWWWWWo",
    "oWWEWWWooWWWEWWo",
    "oWWWWWwooWWWWWWo",
    "oWWWWwwo.owWWWWo",
    "oWWWwwGo.oGwwWWo",
    ".oWwwGGo.oGGwwo.",
    ".oWwGgo...ogGwo.",
    "..owGgo...ogGo..",
    "..oGgo.....ogo..",
    "...oGo.....oGo..",
    "....o.......o...",
    "................",
]
WINGS_PAL = {"o": "#8a7440", "W": "#ffffff", "w": "#e8e2cf", "G": "#f4cf5a", "g": "#c79a26", "E": "#3b6fd4"}

# Auge des Ophanim: goldene Kugel mit einem offenen Auge, Strahlen.
EYE = [
    ".......y........",
    "...y...y...y....",
    "....y.ooo.y.....",
    "....oooGGooo....",
    "...oGGGGGGGGo...",
    ".yoGgWWWWWWgGoy.",
    "..oGWWBBBBWWGo..",
    "yyoGWBBkkBBWGoyy",
    "..oGWBBkkBBWGo..",
    ".yoGWWBBBBWWGoy.",
    "...oGgWWWWgGo...",
    "...ooGGGGGGoo...",
    "....y.oooo.y....",
    "...y...y...y....",
    ".......y........",
    "................",
]
EYE_PAL = {"o": "#6b4e12", "G": "#f4cf5a", "g": "#c79a26", "W": "#fffdf2", "B": "#3b6fd4", "k": "#0d1430",
           "y": "#fff1b8"}

# Statue des Satans: gebeugter Daemon mit Widderhoernern, gluehenden Augen, zerfetzten Fluegeln.
SATAN = [
    "..hh........hh..",
    ".hHho......ohHh.",
    ".hHhooo..oooHhh.",
    "..hoKKKooKKKoh..",
    "w..oKRKKKKRKo..w",
    "ww.oKKKttKKKo.ww",
    "wKw.oKKttKKo.wKw",
    "wKKwoKKKKKKowKKw",
    "wKwKoKkKKkKoKwKw",
    "w.wKoKKkkKKoKw.w",
    "...ocKKKKKKco...",
    "..ocC.oKKo.Cco..",
    ".....oKooKo.....",
    "....oKKooKKo....",
    "...oSSSSSSSSo...",
    "..oSSSSSSSSSSo..",
]
SATAN_PAL = {"o": "#0b090c", "K": "#2a2228", "k": "#5c1d14", "R": "#ff3c14", "t": "#b5192a", "h": "#8c7a60",
                 "H": "#c2462b", "w": "#1c171d", "c": "#c4271b", "C": "#ff5a2a", "S": "#3a3438"}

# Schwert des Satans: die Klinge ist eine schwarze Klaue mit rot gluehender Schneide.
SWORD = [
    "................",
    ".........oooo...",
    "........oRRRKoo.",
    ".......oRKKKKKKo",
    ".......oRKKooKKo",
    "......oRKKo..oKo",
    "......oRKKo...oo",
    ".....oRKKo......",
    ".....oRKKo......",
    "....oRKKo.......",
    "...ooRKo........",
    "..oCoCCoCo......",
    "...oCbboo.......",
    "...obbo.........",
    "..oBbo..........",
    "..ooo...........",
]
SWORD_PAL = {"o": "#09080b", "K": "#1f1a22", "R": "#ff3c14", "C": "#c4271b", "b": "#5a4636", "B": "#d9c8a6"}

# Herz des Satans: dunkles, verkohltes Herz mit gluehenden Rissen und kleinen Hoernern.
HEART = [
    "................",
    "...h........h...",
    "...hh..oo..hh...",
    "....oooKKooo....",
    "..ooKKKRKKKKoo..",
    ".oKKkKRRKKkKKKo.",
    ".oKkKKKRKKKkKKo.",
    "oKKKKKRKKKKKKKKo",
    "oKKkKKRRKKkKKKKo",
    "oKKKKKKRKKKKKKKo",
    ".oKKkKKRRKKKKKo.",
    "..oKKKKKRKKkKo..",
    "...oKKKKRKKKo...",
    "....ooKKKKoo....",
    "......oKKo......",
    ".......oo.......",
]
HEART_PAL = {"o": "#120708", "K": "#4a0d12", "k": "#7a1a1f", "R": "#ff5a2a", "h": "#8c7a60"}

# Schaedel des Satans (BL6): fahlgruener Schaedel mit Brauenwulst, gluehenden Schlitzaugen, Reisszaehnen und
# nach aussen geschwungenen Widderhoernern mit roten Spitzen.
SKULL = [
    "................",
    ".hh..........hh.",
    "hHHh.oooooo.hHHh",
    "hHhhoBBBBBBohhHh",
    "hhooBBbBBbBBoohh",
    "hhoBBBBBBBBBBohh",
    ".hokkkBBBBkkkoh.",
    ".hoRRkBbbBkRRoh.",
    ".toBkkBBBBkkBot.",
    ".rtoBBBkkBBBott.",
    "..r.oBBkkBBo.r..",
    "....oWBBBBWo....",
    "....oWbWWbWo....",
    ".....oBBBBo.....",
    "......oooo......",
    "................",
]
SKULL_PAL = {"o": "#1e2219", "B": "#a9b892", "b": "#7e8c69", "k": "#2c3324", "R": "#ff3c14", "W": "#e6e2c8",
             "h": "#3a3230", "H": "#5a4d47", "t": "#8a1c14", "r": "#d9301c"}

# Ring des Ophaniel (BL10): ein einzelner goldener Augenring wie die Ringe des Bosses, Augen ringsum.
RING = [
    "................",
    ".....oooooo.....",
    "...ooGGEGGGoo...",
    "..oGGooooooGGo..",
    ".oGoo......ooGo.",
    ".oEo........oEo.",
    "oGo..........oGo",
    "oGo....yy....oGo",
    "oEo....yy....oEo",
    "oGo..........oGo",
    ".oGo........oGo.",
    ".oEoo......ooEo.",
    "..oGGooooooGGo..",
    "...ooGGEGGGoo...",
    ".....oooooo.....",
    "................",
]
RING_PAL = {"o": "#6b4e12", "G": "#f4cf5a", "E": "#3b6fd4", "y": "#fff1b8"}

ITEMS = {  # name -> (Vorlage, Farben, in der Hand wie ein Werkzeug)
    "ophaniel_statue": (OPHANIEL, OPHANIEL_PAL, False),
    "wings": (WINGS, WINGS_PAL, False),
    "eye": (EYE, EYE_PAL, True),
    "satan_statue": (SATAN, SATAN_PAL, False),
    "sword": (SWORD, SWORD_PAL, True),
    "heart": (HEART, HEART_PAL, False),
    "skull": (SKULL, SKULL_PAL, False),
    "ring": (RING, RING_PAL, False),
}


# ====================================================================== Schaedel des Satans als 3D-Modell (BL6)
# Blockmodell-Koordinaten 0..16, Vorderseite = Norden (kleines z), wie ein geschnitzter Kuerbis auf dem Kopf.
# Jeder Quader: (von, bis, Stil, Drehung oder None). Drehung: (Achse, Winkel, Drehpunkt), nur 22,5-Grad-Schritte.
SKULL_STYLES = {
    "bone":  ("#a9b892", "#8e9c78", "#c4d0ab"),     # fahlgruener Knochen: Grund, Schatten, Licht
    "brow":  ("#8e9c78", "#748260", "#a9b892"),
    "jaw":   ("#9cab85", "#7f8d6a", "#b6c39e"),
    "tooth": ("#e6e2c8", "#c8c3a4", "#f6f3e0"),
    "horn":  ("#4a3f3b", "#2e2725", "#6a5b55"),      # dunkles Horn mit Ringen
    "horn2": ("#5a4d47", "#3a3230", "#7a6a62"),
    "tip":   ("#c4271b", "#8a1c14", "#ff5a2a"),      # rote Spitzen
}


def skull_boxes():
    b = []
    def add(f, t, style, rot=None):
        b.append((list(f), list(t), style, rot))
    add((1.5, 4, 2), (14.5, 15, 15), "bone")                 # Hirnschale
    add((3, 15, 4), (13, 16, 13), "bone")                    # Scheitel
    add((1, 10, 1), (15, 12, 3.5), "brow")                   # Brauenwulst
    add((1, 5, 1.5), (4, 7.5, 5), "bone")                    # Jochbeine
    add((12, 5, 1.5), (15, 7.5, 5), "bone")
    add((4, 3, -1), (12, 7.5, 3), "bone")                    # Oberkiefer, nach vorn
    add((4.5, 0.5, -0.5), (11.5, 2.5, 6), "jaw")             # Unterkiefer
    add((3.5, 0.5, 4), (4.5, 5, 10), "jaw")                  # Kiefergelenke
    add((11.5, 0.5, 4), (12.5, 5, 10), "jaw")
    add((4.6, 1.2, -1.3), (5.6, 3, -0.3), "tooth")           # Reisszaehne oben
    add((10.4, 1.2, -1.3), (11.4, 3, -0.3), "tooth")
    add((6.2, 2.5, -0.9), (7.0, 3.6, -0.1), "tooth")         # Reisszaehne unten
    add((9.0, 2.5, -0.9), (9.8, 3.6, -0.1), "tooth")
    # Widderhorn rechts (x > 16), gespiegelt links: von der Schlaefe nach oben, aussen herum, hinten hinunter, vorn auf
    horn = [
        ((14, 11, 6), (17.5, 14.5, 10), "horn", ("z", 22.5, (14, 12, 8))),
        ((16, 12.5, 8.5), (19.5, 16, 13), "horn2", ("x", 22.5, (17.5, 14, 10.5))),
        ((18, 8, 11), (21.5, 13.5, 14.5), "horn", None),
        ((18.3, 4, 7.5), (21.3, 8.5, 12), "horn2", ("x", -22.5, (19.5, 6, 10))),
        ((18, 3.2, 4), (20.8, 6.2, 8), "horn", None),
        ((17.6, 4.2, 1.2), (19.8, 6.2, 4.4), "tip", ("y", -22.5, (18.5, 5, 3))),
    ]
    for f, t, st, rot in horn:
        add(f, t, st, rot)
        mf, mt = (16 - t[0], f[1], f[2]), (16 - f[0], t[1], t[2])
        mrot = None
        if rot:
            axis, ang, (ox, oy, oz) = rot
            mrot = (axis, ang if axis == "x" else -ang, (16 - ox, oy, oz))
        add(mf, mt, st, mrot)
    return b


def _shade(rgb, k):
    return tuple(int(max(0, min(255, c * k))) for c in rgb[:3]) + (255,)


def skull_texture_and_model():
    """Box-Abwicklung je Quader in eine 128x128-Textur (1 Modelleinheit = 1 Pixel), bemalt nach Stil."""
    rng = np.random.default_rng(616)
    tex = np.zeros((128, 128, 4), np.uint8)
    boxes = skull_boxes()
    elements = []
    cx = cy = row_h = 0
    for f, t, style, rot in boxes:
        w = max(1, int(round(t[0] - f[0]))); h = max(1, int(round(t[1] - f[1]))); d = max(1, int(round(t[2] - f[2])))
        uw, uh = 2 * d + 2 * w, d + h
        if cx + uw > 128:
            cx, cy, row_h = 0, cy + row_h, 0
        assert cy + uh <= 128, "Textur zu klein"
        u0, v0 = cx, cy
        cx += uw
        row_h = max(row_h, uh)
        # Flaechen (Pixelrechtecke x0, y0, x1, y1) wie bei Wesen-Modellen
        rects = {
            "up":    (u0 + d, v0, u0 + d + w, v0 + d),
            "down":  (u0 + d + w, v0, u0 + d + 2 * w, v0 + d),
            "west":  (u0, v0 + d, u0 + d, v0 + d + h),
            "north": (u0 + d, v0 + d, u0 + d + w, v0 + d + h),
            "east":  (u0 + d + w, v0 + d, u0 + 2 * d + w, v0 + d + h),
            "south": (u0 + 2 * d + w, v0 + d, u0 + 2 * d + 2 * w, v0 + d + h),
        }
        base, dark, light = (hexrgb(c) for c in SKULL_STYLES[style])
        for face, (x0, y0, x1, y1) in rects.items():
            k = {"up": 1.08, "down": 0.72, "north": 1.0, "south": 0.86, "west": 0.92, "east": 0.92}[face]
            for yy in range(y0, y1):
                for xx in range(x0, x1):
                    r = rng.random()
                    col = light if r < 0.12 else dark if r < 0.26 else base
                    if style.startswith("horn") and face != "up" and face != "down" and (yy - y0) % 2 == 1:
                        col = dark                                        # Ringe im Horn
                    tex[yy, xx] = _shade(col, k)
        if style == "bone" and f == [1.5, 4, 2]:
            paint_skull_face(tex, rects["north"])
        if style == "bone" and f == [4, 3, -1]:
            x0, y0, x1, y1 = rects["north"]                               # Nasenloecher
            for xx in (x0 + 2, x0 + 5):
                tex[y0 + 1:y0 + 3, xx] = hexrgb("#2c3324")
        if style == "brow":
            x0, y0, x1, y1 = rects["north"]
            tex[y1 - 1, x0:x1] = _shade(hexrgb("#5f6b4c"), 1.0)          # Schatten unter dem Wulst
        uv = {k: [round(x0 * 16 / 128, 4), round(y0 * 16 / 128, 4), round(x1 * 16 / 128, 4), round(y1 * 16 / 128, 4)]
              for k, (x0, y0, x1, y1) in rects.items()}
        el = {"from": f, "to": t, "faces": {k: {"uv": v, "texture": "#0"} for k, v in uv.items()}}
        if rot:
            axis, ang, origin = rot
            el["rotation"] = {"angle": ang, "axis": axis, "origin": list(origin)}
        elements.append(el)
    model = {
        "texture_size": [128, 128],
        "textures": {"0": f"{NS}:item/reward/skull_model", "particle": f"{NS}:item/reward/skull_model"},
        "elements": elements,
        "display": {
            "head": {"translation": [0, -2.5, 0], "scale": [1.6, 1.6, 1.6]},   # groesser als der Spielerkopf, Hoerner seitlich
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.55, 0.55, 0.55]},
            "ground": {"translation": [0, 3, 0], "scale": [0.35, 0.35, 0.35]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.32, 0.32, 0.32]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.32, 0.32, 0.32]},
            "firstperson_righthand": {"rotation": [0, 225, 0], "translation": [0, 1, 0], "scale": [0.32, 0.32, 0.32]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 1, 0], "scale": [0.32, 0.32, 0.32]},
            "gui": {"rotation": [20, 205, 0], "scale": [0.42, 0.42, 0.42]},
        },
    }
    return tex, model


def paint_skull_face(tex, rect):
    """Gesicht auf der Vorderseite der Hirnschale (13x11): tiefe Augenhoehlen mit gluehenden Schlitzaugen, Risse."""
    x0, y0, x1, y1 = rect
    socket, deep, glow, glow2, crack = (hexrgb(c) for c in ("#2c3324", "#151a10", "#ff3c14", "#ffb02a", "#5f6b4c"))
    for (sx0, sx1) in ((1, 5), (8, 12)):
        for yy in range(4, 8):
            for xx in range(sx0, sx1):
                tex[y0 + yy, x0 + xx] = deep if 5 <= yy <= 6 else socket
        tex[y0 + 5, x0 + sx0 + 1:x0 + sx1 - 1] = glow                  # Schlitz
        tex[y0 + 5, x0 + (sx0 + sx1) // 2] = glow2
    for yy, xx in ((0, 6), (1, 6), (1, 7), (2, 7), (3, 6), (8, 2), (9, 3)):
        tex[y0 + yy, x0 + xx] = crack


def write_ring():
    """BL10: In Hand, Rahmen und am Boden der leuchtende Augenring des Bosses (aufrecht, klein), im Inventar das Bild."""
    write_json(os.path.join(ASSETS, "models", "item", "reward", "ring_3d.json"), {
        "parent": f"{NS}:boss/ophaniel/ring_lit",
        "display": {
            "thirdperson_righthand": {"rotation": [90, 0, 0], "translation": [0, 3, 1], "scale": [0.22, 0.22, 0.22]},
            "thirdperson_lefthand": {"rotation": [90, 0, 0], "translation": [0, 3, 1], "scale": [0.22, 0.22, 0.22]},
            "firstperson_righthand": {"rotation": [90, 20, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "firstperson_lefthand": {"rotation": [90, -20, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "ground": {"rotation": [90, 0, 0], "translation": [0, 2, 0], "scale": [0.15, 0.15, 0.15]},
            "fixed": {"rotation": [90, 0, 0], "scale": [0.3, 0.3, 0.3]},
            "head": {"rotation": [0, 0, 0], "translation": [0, 6, 0], "scale": [0.35, 0.35, 0.35]},
        }})
    write_json(os.path.join(ASSETS, "items", "reward", "ring.json"), {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"{NS}:item/reward/ring"}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/reward/ring_3d"}}})


def write_skull(preview=False):
    tex, model = skull_texture_and_model()
    path = os.path.join(ASSETS, "textures", "item", "reward", "skull_model.png")
    Image.fromarray(tex, "RGBA").save(path)
    write_json(os.path.join(ASSETS, "models", "item", "reward", "skull_3d.json"), model)
    # im Inventar das flache Bild, sonst (Kopf, Hand, Boden, Rahmen) das Modell
    write_json(os.path.join(ASSETS, "items", "reward", "skull.json"), {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"{NS}:item/reward/skull"}}],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/reward/skull_3d"}}})
    if preview:
        render_skull_preview(tex, model, os.path.join(ROOT, "docs", "schaedel_vorschau.png"))
    return model


def render_skull_preview(tex, model, out):
    """Einfache Vorschau ohne Spiel: drei Ansichten (vorn, schraeg, Seite), Flaechen mit gemittelter Texturfarbe."""
    from PIL import ImageDraw
    views = [(0, 0), (35, -20), (90, -10)]
    W = 300
    sheet = Image.new("RGBA", (W * len(views), W), (198, 198, 198, 255))
    for vi, (yaw, pitch) in enumerate(views):
        quads = []
        for el in model["elements"]:
            f, t = np.array(el["from"], float), np.array(el["to"], float)
            corners = {}
            for i in range(8):
                corners[i] = np.array([t[0] if i & 1 else f[0], t[1] if i & 2 else f[1], t[2] if i & 4 else f[2]])
            if "rotation" in el:
                r = el["rotation"]; o = np.array(r["origin"], float); a = np.radians(r["angle"])
                c, s_ = np.cos(a), np.sin(a)
                R = {"x": np.array([[1, 0, 0], [0, c, -s_], [0, s_, c]]), "y": np.array([[c, 0, s_], [0, 1, 0], [-s_, 0, c]]),
                     "z": np.array([[c, -s_, 0], [s_, c, 0], [0, 0, 1]])}[r["axis"]]
                corners = {k: R @ (v - o) + o for k, v in corners.items()}
            faces = {"north": (0, 1, 3, 2), "south": (4, 6, 7, 5), "west": (0, 2, 6, 4), "east": (1, 5, 7, 3),
                     "up": (2, 3, 7, 6), "down": (0, 4, 5, 1)}
            for name, idx in faces.items():
                uv = el["faces"][name]["uv"]
                x0, y0, x1, y1 = (int(round(v * 8)) for v in uv)
                c00, c10, c11, c01 = (corners[i] for i in idx)        # Ecken in Reihenfolge der Textur
                nu, nv = max(1, abs(x1 - x0)), max(1, abs(y1 - y0))
                for j in range(nv):
                    for i in range(nu):
                        px = tex[min(y0, y1) + j, min(x0, x1) + i] if nu and nv else np.array([255, 0, 255, 255])
                        if px[3] == 0:
                            continue
                        def at(a, b):
                            # bilinear: a nach rechts (u), b nach unten (v); Textur oben = obere Kante der Flaeche
                            top = c01 + (c11 - c01) * a
                            bot = c00 + (c10 - c00) * a
                            return top + (bot - top) * b
                        pts = [at(i / nu, j / nv), at((i + 1) / nu, j / nv), at((i + 1) / nu, (j + 1) / nv), at(i / nu, (j + 1) / nv)]
                        quads.append((pts, tuple(int(v) for v in px[:3])))
        cy_, sy = np.cos(np.radians(yaw)), np.sin(np.radians(yaw))
        cp, sp = np.cos(np.radians(pitch)), np.sin(np.radians(pitch))
        def proj(p):
            x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
            x, z = x * cy_ - z * sy, x * sy + z * cy_
            y, z = y * cp - z * sp, y * sp + z * cp
            return x, y, z
        img = Image.new("RGBA", (W, W), (198, 198, 198, 255))
        dr = ImageDraw.Draw(img)
        prepared = []
        for pts, col in quads:
            pp = [proj(p) for p in pts]
            depth = sum(p[2] for p in pp) / 4
            prepared.append((depth, pp, col))
        for depth, pp, col in sorted(prepared, key=lambda q: -q[0]):
            dr.polygon([(W / 2 + p[0] * 9, W / 2 - p[1] * 9) for p in pp], fill=col + (255,))
        sheet.alpha_composite(img, (vi * W, 0))
    sheet.save(out)


# ====================================================================== Flugbild der Schwingen
def wing_mask():
    """Umriss eines Fluegels im 10x20-Raster der grossen Flaeche. Spalte 0 = Aussenkante, 9 = Schulter/innen,
    Zeile 0 = oben. Oben ein gerundeter Bug, die Schwungfedern werden nach aussen laenger, unten gestufte,
    spitze Federenden, innen schraeg abgeschnitten."""
    m = np.zeros((20, 10), bool)
    top = [3, 1, 0, 0, 0, 0, 0, 0, 0, 1]
    bottom = [19, 19, 18, 17, 15, 14, 12, 11, 9, 7]
    for c in range(10):
        for r in range(top[c], bottom[c] + 1):
            m[r, c] = True
    # Federenden: jede zweite Spalte eine Stufe kuerzer -> gezackter Rand
    for c in range(1, 10, 2):
        m[bottom[c], c] = False
    return m


def wings_texture():
    """Elytra-Textur 64x32 (Quader 10x20x2 mit Ursprung 22,0): Vorderseite (24,2)-(34,22), Rueckseite (36,2)-(46,22),
    Aussenseite (22,2)-(24,22), Innenseite (34,2)-(36,22), oben (24,0)-(34,2). Das Spiel zeichnet die Elytra mit
    Alpha-Ausschnitt: Nur bemalte Pixel sind sichtbar, so bekommt der Quader die Form eines Fluegels.
    Vorder- und Rueckseite sind gespiegelt (u=24 und u=45 liegen an der Aussenkante)."""
    img = np.zeros((32, 64, 4), np.uint8)
    rng = np.random.default_rng(67)
    white, cream, shade = hexrgb("#ffffff"), hexrgb("#efe8d2"), hexrgb("#d9cfb2")
    gold, dgold, quill = hexrgb("#f4cf5a"), hexrgb("#c79a26"), hexrgb("#b8a46a")
    eye_w, eye_b, eye_k = hexrgb("#fffdf2"), hexrgb("#3b6fd4"), hexrgb("#0d1430")
    m = wing_mask()
    bottom = [max(r for r in range(20) if m[r, c]) for c in range(10)]
    face = np.zeros((20, 10, 4), np.uint8)
    for c in range(10):
        for r in range(20):
            if not m[r, c]:
                continue
            t = r / max(1, bottom[c])                      # 0 oben, 1 an der Federspitze
            if r < 5:                                      # Deckfedern: weiss mit Schuppenmuster
                col = shade if (r + c) % 3 == 0 and r > 1 else white
            elif t < 0.72:
                col = white if c % 2 == 0 else cream       # Schwungfedern, abwechselnd hell
            elif t < 0.9:
                col = gold
            else:
                col = dgold
            if r == bottom[c]:
                col = dgold
            if c % 2 == 1 and 5 <= r < bottom[c] - 1:
                col = quill if t < 0.72 else dgold         # Federkiele zwischen den Federn
            face[r, c] = col
    # Rand oben golden, zwei Augen der Ophanim
    for c in range(10):
        r0 = min(r for r in range(20) if m[r, c])
        face[r0, c] = gold
    for (c, r) in ((5, 3), (3, 8)):
        face[r, c - 1:c + 2] = eye_w
        face[r - 1, c] = eye_w
        face[r + 1, c] = eye_w
        face[r, c] = eye_b
    face[3, 5] = eye_k
    # leichte Federstruktur, nur auf bemalten Pixeln
    alpha = face[..., 3] > 0
    noise = rng.integers(-8, 5, size=(20, 10, 1))
    face[..., :3] = np.where(alpha[..., None], np.clip(face[..., :3].astype(int) + noise, 0, 255), 0).astype(np.uint8)

    img[2:22, 24:34] = face                               # Vorderseite: Spalte 0 (aussen) bei u=24
    img[2:22, 36:46] = face[:, ::-1]                      # Rueckseite: gespiegelt, aussen bei u=45
    # Seiten nur, wo der Fluegel die Kante beruehrt (sonst saehe man von der Seite einen Rahmen)
    for r in range(20):
        if m[r, 0]:
            img[2 + r, 22:24] = face[r, 0]                # Aussenseite
        if m[r, 9]:
            img[2 + r, 34:36] = face[r, 9]                # Innenseite (Schulter)
    for c in range(10):
        if m[0, c]:
            img[0:2, 24 + c] = gold                       # Oberseite
    return img


# ====================================================================== Schreiben
def main(preview=False):
    images = {}
    for name, (rows, pal, handheld) in ITEMS.items():
        img = from_ascii(rows, pal)
        path = os.path.join(ASSETS, "textures", "item", "reward", name + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray(img, "RGBA").save(path)
        write_json(os.path.join(ASSETS, "models", "item", "reward", name + ".json"), {
            "parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated",
            "textures": {"layer0": f"{NS}:item/reward/{name}"}})
        write_json(os.path.join(ASSETS, "items", "reward", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"{NS}:item/reward/{name}"}})
        images[name] = img
    # Flugbild: Ausruestungs-Asset mit Fluegel-Ebene, Textur unter textures/entity/equipment/wings/
    wings = wings_texture()
    wpath = os.path.join(ASSETS, "textures", "entity", "equipment", "wings", "ophanim_wings.png")
    os.makedirs(os.path.dirname(wpath), exist_ok=True)
    Image.fromarray(wings, "RGBA").save(wpath)
    write_json(os.path.join(ASSETS, "equipment", "ophanim_wings.json"),
               {"layers": {"wings": [{"texture": f"{NS}:ophanim_wings"}]}})
    write_skull(preview)
    write_ring()
    write_eye_anim()                         # 0.89: Auge blinzelt und schaut umher
    print("Belohnungen:", len(images), "Item-Bilder, Flugbild der Schwingen, Schädel-Modell")
    if preview:
        n = len(images)
        sheet = Image.new("RGBA", (n * 136 + 4 + 64 * 6 + 8, 200), (198, 198, 198, 255))
        for i, name in enumerate(images):
            big = Image.fromarray(images[name], "RGBA").resize((128, 128), Image.NEAREST)
            sheet.alpha_composite(big, (i * 136 + 4, 4))
        wbig = Image.fromarray(wings, "RGBA").resize((64 * 6, 32 * 6), Image.NEAREST)
        sheet.alpha_composite(wbig, (n * 136 + 8, 4))
        os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
        sheet.save(os.path.join(ROOT, "docs", "belohnungen_vorschau.png"))


if __name__ == "__main__":
    main("--preview" in sys.argv)


# ====================================================================== 0.89: Auge des Ophanim blinzelt und schaut umher
# Animierte Item-Textur (Streifen 16 x 16·n plus .mcmeta): laeuft ganz im Client, auch im Inventar.
EYE_ROWS = range(5, 11)                      # Zeilen mit Augenweiss/Iris
EYE_LID, EYE_SEAM = "G", "o"


def eye_frame(kind):
    rows = [list(r) for r in EYE]
    sclera = [(y, x) for y in EYE_ROWS for x in range(16) if rows[y][x] in "WBk"]
    corners = [(y, x) for y in EYE_ROWS for x in range(16) if rows[y][x] == "g"]   # dunkle Innenecken des Lids
    if kind in ("left", "right"):
        dx = -1 if kind == "left" else 1
        iris = {(y, x): rows[y][x] for (y, x) in sclera if rows[y][x] in "Bk"}
        for (y, x) in sclera:
            rows[y][x] = "W"
        for (y, x), ch in iris.items():
            if (y, x + dx) in set(sclera):
                rows[y][x + dx] = ch
    elif kind == "half":                      # Lid halb unten
        for (y, x) in sclera + corners:
            if y <= 7:
                rows[y][x] = EYE_LID
        for (y, x) in sclera:
            if y == 8:
                rows[y][x] = "g" if rows[y][x] == "W" else rows[y][x]
    elif kind == "closed":
        for (y, x) in corners:
            rows[y][x] = EYE_LID
        for (y, x) in sclera:
            rows[y][x] = EYE_SEAM if y == 8 else EYE_LID
    return from_ascii(["".join(r) for r in rows], EYE_PAL)


# (Bild, Ticks): etwa 20 s je Durchlauf, Blinzeln und Umherschauen in unregelmaessigen Abstaenden
EYE_TIMELINE = [
    ("open", 70), ("half", 1), ("closed", 2), ("half", 1),
    ("open", 50), ("left", 25), ("open", 10), ("right", 25),
    ("open", 60), ("half", 1), ("closed", 2), ("half", 1), ("open", 4), ("half", 1), ("closed", 2), ("half", 1),
    ("open", 80), ("right", 20), ("open", 8), ("left", 20),
    ("open", 40), ("half", 1), ("closed", 3), ("half", 1),
    ("open", 35),
]


def write_eye_anim():
    kinds = ["open", "left", "right", "half", "closed"]
    strip = np.concatenate([eye_frame(k) for k in kinds], axis=0)
    path = os.path.join(ASSETS, "textures", "item", "reward", "eye.png")
    Image.fromarray(strip, "RGBA").save(path)
    write_json(path + ".mcmeta", {"animation": {"frames": [
        {"index": kinds.index(k), "time": t} for k, t in EYE_TIMELINE]}})
    return strip
