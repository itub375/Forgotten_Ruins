"""Item-Texturen und -Modelle fuer Phase 2 ins Ressourcenpaket schreiben.

Aufruf:  python tools/gen_items.py      (aus dem Projektordner; gen_pack.py ruft es am Ende selbst auf)

  - Engelsschwert, Teufelsaxt, Heilige Glocke: 16x16-Pixelbilder aus den ASCII-Vorlagen unten
  - Trophaeen: je Figur, Variante und Zustand (normal / verwahrlost) ein 16x16-Bild im Stil des Totems
  - --preview: zusaetzlich docs/items_vorschau.png (alle Bilder 8-fach vergroessert)

Braucht src/main/resources/statues.json (Anzahl der Varianten).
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


def save_png(img, rel):
    path = os.path.join(ASSETS, "textures", "item", rel + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(img, "RGBA").save(path)


def item_model(name, texture, handheld):
    """Modell + Item-Definition, damit item_model "forgotten_ruins:<name>" funktioniert."""
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {
        "parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated",
        "textures": {"layer0": f"{NS}:item/{texture}"}})
    write_json(os.path.join(ASSETS, "items", name + ".json"),
               {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}})


def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def from_ascii(rows, palette):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    img = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img[y, x] = hexrgb(palette[ch])
    return img


# ====================================================================== Pixelbilder
# Stumpfes Schwert des Engels (I6, 0.15): sichtbar abgenutzt. Matte, fleckige Klinge mit Scharten, Rost,
# abgestumpfte und ausgebrochene Spitze, angelaufenes Gold, abgegriffener Griff.
SWORD = [
    "................",
    "...........ooo..",
    "..........oWWlo.",
    ".........oWrWlo.",
    "........oWWWl...",
    ".......oWWWlo...",
    "......oWrWlo....",
    ".....oWWWl......",
    "..o.oWWWlo......",
    "..oGoWnlo.......",
    "...oGgWlo.......",
    "....ogGo........",
    "...ohgoGo.......",
    "..ohho.oGo......",
    ".oPho...oo......",
    ".ooo............",
]
SWORD_PAL = {"o": "#4f4d58", "W": "#cfccc2", "l": "#9d9b92", "r": "#8b5a36", "n": "#5c5a52", "G": "#c9a54a",
             "g": "#8f7230", "h": "#bdb4a0", "P": "#b8963e"}

# Leichte Axt des Teufels: schwarzer Kopf mit rot gluehender Schneide, dunkelroter Stiel.
AXE = [
    "................",
    "......kkk.......",
    ".....kRKKk......",
    "....kRKKKKk.....",
    "....kRKKKKKk....",
    "....kRKKKkhhk...",
    ".....kRKkhHk....",
    "......kkhHk.....",
    "......khHk......",
    ".....khHk.......",
    "....khHk........",
    "...khHk.........",
    "..khHk..........",
    ".khHk...........",
    ".kHk............",
    "..k.............",
]
AXE_PAL = {"k": "#09080b", "K": "#1f1c24", "R": "#c4271b", "H": "#5a2323", "h": "#341515"}

# Heilige Glocke: weisse Glocke mit goldenem Rand, Henkel und Kloeppel.
BELL = [
    "................",
    "......oggo......",
    "......g..g......",
    ".....oggggo.....",
    ".....oWWWwo.....",
    "....oWWWWwwo....",
    "....oWWWWwwo....",
    "....oWWWWwwo....",
    "...oWWWWWwwwo...",
    "...oWWWWWwwwo...",
    "..oWWWWWWwwwwo..",
    "..oGGGGGGGGgGo..",
    "..oggggggggggo..",
    "...oooo.ooooo...",
    ".......oG.......",
    "........o.......",
]
BELL_PAL = {"o": "#6b4e12", "W": "#fffdf5", "w": "#e7dcc0", "G": "#f6d65c", "g": "#c79a26"}


# Codex (Phase 6.1): Buch in Ochsenblut-Leder mit dunklem Ruecken, goldenen Ecken und einem goldenen Kreuz,
# rechts und unten schauen die Seiten heraus.
CODEX = [
    "................",
    "..kkkkkkkkkkkk..",
    ".kdgRRRRRRRRgkp.",
    ".kdRrrrrgrrrrkp.",
    ".kdrrrrgGgrrrkp.",
    ".kdrrrrrgrrrrkp.",
    ".kdrrgggggggrkp.",
    ".kdrrrrrgrrrrkp.",
    ".kdrrrrrgrrrrkp.",
    ".kdrrrrrgrrrrkp.",
    ".kdrrrrgggrrrkp.",
    ".kdRrrrrrrrrrkp.",
    ".kdgrrrrrrrrgkP.",
    ".kkkkkkkkkkkkkP.",
    "..PPPPPPPPPPPP..",
    "................",
]
CODEX_PAL = {"k": "#1a0e0c", "d": "#3a0f0f", "r": "#5a1a1a", "R": "#7a2a24", "g": "#c9a227", "G": "#f2d36b",
             "p": "#e8dcc0", "P": "#b8a682"}


# Lichtball des Engels: leuchtende Kugel, wird im Spiel als Item-Display mit voller Helligkeit gezeigt.
LIGHT_BALL = [
    "................",
    "................",
    "......yyyy......",
    "....yyYYYYyy....",
    "...yYYWWWWYYy...",
    "...yYWWWWWWYy...",
    "..yYWWWWWWWWYy..",
    "..yYWWWWWWWWYy..",
    "..yYWWWWWWWWYy..",
    "..yYWWWWWWWWYy..",
    "...yYWWWWWWYy...",
    "...yYYWWWWYYy...",
    "....yyYYYYyy....",
    "......yyyy......",
    "................",
    "................",
]
LIGHT_PAL = {"y": "#f3d97a", "Y": "#fff1b8", "W": "#ffffff"}

# ====================================================================== Trophaeen (Pixelbilder)
# Kleine Steinfiguren im Stil des Totems der Unsterblichkeit. Pro Figur eine Grundform, pro Variante
# das, was sie im Spiel unterscheidet. "verwahrlost": Moos, Risse und das abgebrochene Teil fehlt.
#  o Kontur   S Stein hell   s Stein   d Stein dunkel   E Augen   X Fluegel/Horn, das verwahrlost abbricht
ENGEL = {
    0: [   # Haende vors Gesicht, Fluegel hoch
        "..o..........o..",
        ".oSo...oo...oSo.",
        ".oSSo.oSSo.oSSo.",
        ".oSso.oSSo.osSo.",
        ".oSso.oddo.osSo.",
        ".oSsoosSSsoosSo.",
        "..XSoSSddSSosSo.",
        "..XXoSdSSdSosdo.",
        "..oXoSSSSSSodo..",
        "...ooSSssSSoo...",
        "....oSSssSso....",
        "....oSsssSso....",
        "....oSsssdso....",
        "...oSSssssdso...",
        "...oddddddddo...",
        "...oooooooooo...",
    ],
    1: [   # Kapuze, Haende in den Aermeln, Fluegel tief
        "......oooo......",
        ".....oSSSSo.....",
        "....oSddddSo....",
        "....oSdEEdSo....",
        "....oSddddSo....",
        "..ooSSSSSSSSoo..",
        ".oSsoSssssSosSo.",
        ".oSsoSSddSSosSo.",
        ".oSsooSSSSoosSo.",
        ".oSsdoSssSodsSo.",
        ".XXsdoSssSodsSo.",
        "..XXdoSssSodso..",
        "...ooSssssSoo...",
        "...oSSssssdSo...",
        "...oddddddddo...",
        "...oooooooooo...",
    ],
    2: [   # Schwert vor sich, Spitze nach unten, Fluegel hoch
        ".oo..........oo.",
        ".oSo...oo...oXo.",
        ".oSSo.oSSo.oXXo.",
        ".oSso.oEEo.osXo.",
        ".oSso.oSSo.osSo.",
        ".oSsoosSSsoosSo.",
        "..oSoSSllSSoSo..",
        "..oSoSSllSSoSo..",
        "...ooSSllSSoo...",
        "....oSSllSSo....",
        "....oSsllsSo....",
        "....oSsXXsSo....",
        "....oSsXXsso....",
        "...oSSssssdso...",
        "...oddddddddo...",
        "...oooooooooo...",
    ],
    3: [   # Phase 2: Pilger-Engel mit Stab, Hand zum Segen
        "..oo............",
        ".oXXo..oo.....o.",
        ".oXXo.oSSo...oSo",
        "..oo..oSSo...oSo",
        "..oS..oEEo..oSo.",
        "..oSooSSSSoooSo.",
        "..oSoSSssSSoSo..",
        "..oSoSSssSSoo...",
        "..oSooSSSSso....",
        "..oS.oSssSso....",
        "..oS.oSsssSo....",
        "..oS.oSsssSso...",
        "..oSoSSssssso...",
        "..oSoSSsssddo...",
        "..oSoddddddddo..",
        "..oooooooooooo..",
    ],
    4: [   # Phase 2: Posaunenengel
        "............ooo.",
        "...........oXXo.",
        "..........oSSo..",
        ".oo..oo..oSo..oo",
        "oSo.oSSooSo..oSo",
        "oSo.oEEoSo...oSo",
        ".oSooddSo...oSo.",
        ".oSoSSSSSoooSo..",
        "..oSSssSSSSSo...",
        "...oSSssSSoo....",
        "....oSssSo......",
        "....oSssSo......",
        "....oSsssSo.....",
        "...oSSssssdo....",
        "...oddddddddo...",
        "...oooooooooo...",
    ],
    5: [   # Phase 2: Kriegerengel mit Hellebarde
        "..o.............",
        ".oSo.........oo.",
        "oXXSo..oo...oSSo",
        "oXXo..oSSo.oSSso",
        ".oSo..oEEo.oSsso",
        "..oSooSSSSoosSo.",
        "..oSoSlllSSosSo.",
        "..oSoSlllSSoSo..",
        "..oSooSllSoo....",
        "..oS.oSssSo.....",
        "..oS.oSssSo.....",
        "..oS.oSsssSo....",
        "..oSoSSsssso....",
        "..oSoSSsssddo...",
        "..oSoddddddddo..",
        "..ooooooooooo...",
    ],
}
TEUFEL = {
    0: [   # Widderhoerner, Hufe
        "................",
        ".ooo........ooo.",
        "oSSSoo....ooXXXo",
        "oSooSSo..oXXooXo",
        "oSo.ooSddSoo.oXo",
        ".o...odEEdo...o.",
        "....ooddddoo....",
        "...osddddddso...",
        "..osdoddddodso..",
        "..osdoddddodso..",
        "..oddoddddoddo..",
        "...oooddddooo...",
        ".....oddddo.....",
        ".....odoodo.....",
        "....oddo.oddo...",
        "....oooo.oooo...",
    ],
    1: [   # spitze Hoerner, Fledermausfluegel, Schwanz
        "....o......o....",
        "...oSo....oXo...",
        "...oSo....oXo...",
        "....oSooooSo....",
        ".o...oSddSo...o.",
        "oSo..odEEdo..oXo",
        "oSdooddddddooXXo",
        "oSddoddddddodXXo",
        "osd.oddddddo.dXo",
        "od..oddddddo..do",
        "o...ooddddoo...o",
        ".....oddddo.....",
        ".....odoodo..oo.",
        "....oddo.oddoSo.",
        "....oddo.oddo...",
        "....oooo.oooo...",
    ],
    2: [   # Lendentuch, grosse Fluegel, kurze Hoerner
        "................",
        ".oo.oSo..oXo.oo.",
        "oSdo.oSooXo.odXo",
        "oSddooSddSoodXXo",
        "oSddddodEEodddXo",
        "oSdddoddddddoddo",
        "oSddoddddddddodo",
        "osdo.oddddddo.do",
        "od...oddddddo..o",
        "o....oSSSSSSo...",
        ".....oSssssSo...",
        ".....oSsssssSo..",
        ".....oddo.oddo..",
        ".....oddo.oddo..",
        ".....oddo.oddo..",
        ".....oooo.oooo..",
    ],
    3: [   # Phase 2: Meeresdaemon mit Dreizack
        "o.o.o...........",
        "oSoSo..oo..oo...",
        "oSSSo.oXXooSSo..",
        ".oSo..ooddddoo..",
        ".oSo.oodEEdooo..",
        ".oSooddddddddo..",
        ".oSodsddddddsdo.",
        ".oSodsddddddsdo.",
        ".oSoddoddddoddo.",
        ".oSoo.oddddo.oo.",
        ".oSo..oSSSSo....",
        ".oSo..oSssSo....",
        ".oSo..oddoddo...",
        ".oSo..oddoodo...",
        ".oSo.oddo.oddo..",
        ".ooo.oooo.oooo..",
    ],
    4: [   # Phase 2: Stierdaemon mit Keule
        "................",
        "oo...........oo.",
        "oXo.oooooo..oSo.",
        ".oXoddddddooSo..",
        "..oddEddEddddo..",
        ".oodddssssdddoo.",
        "oddoddddddddoddo",
        "oddodddddddddodo",
        "oddoddsssddddodo",
        "oddoddsssddddodo",
        "oSSoddddddddoddo",
        "oSSo.oddddddo.o.",
        "oSSo.oddoodddo..",
        ".oo..oddo.oddo..",
        "....oddo..oddo..",
        "....oooo..oooo..",
    ],
    5: [   # Phase 2: kleiner Kraehendaemon mit Trank
        "................",
        "....oXo.........",
        "....oXo.........",
        "....oSo..oooo...",
        "o...oSo.oddEdooo",
        "oSo..oSoddddoSSo",
        "oSdo.oddddddoo..",
        "oSddoddddddddo.o",
        "oSdddoddddddodSo",
        ".oSddoddddddoddo",
        "..oddoSSSSSSoddo",
        "...oooSsSsSSoSo.",
        ".....oddoodo.o..",
        ".....odo..odo...",
        "....oddo..oddo..",
        "....oooo..oooo..",
    ],
}
STONE = {   # Farben: Engel grau-gruener Stein, Teufel fast schwarzer Stein
    "engel": {"o": "#2c2f36", "S": "#b4b8ad", "s": "#8e9388", "d": "#62675f", "E": "#454a46", "X": "#b4b8ad",
              "l": "#d9dbd3"},
    "teufel": {"o": "#121014", "S": "#6a6470", "s": "#4b4651", "d": "#2f2b34", "E": "#c4271b", "X": "#6a6470",
               "l": "#6a6470"},
}
MOSS = ("#4f6b2e", "#6b8a3a")
NETHER_GROWTH = ("#7a1618", "#1e6a62")      # Karmesin- und Wirrnyzel (Phase 2, MO7)


# MB3 (0.27): Statue des Michael (Trophaee Engel v10): Ritter mit Stirnreif, Kreuz auf der Brust, gesenktes
# Schwert vor sich, Schild an der Seite, grosse Fluegel. Goldene Akzente (G) heben ihn von den Trophaeen ab.
MICHAEL = [
    "oo....oooo....oo",
    "oSo..oGGGGo..oSo",
    "oSso.oSddSo.osSo",
    "oSso.oSSSSo.osSo",
    "oSSsooossooosSSo",
    ".oSsoSSSSSSosSo.",
    ".oSoSSSGGSSSoSo.",
    ".oSoSSGGGGSSoSo.",
    ".oSooSSGGSSooSo.",
    "..ooloSSSSoSSoo.",
    "....loSssSoSGSo.",
    "....loSssSoSSSo.",
    "....loSoSSooSo..",
    "....loSoSSo.o...",
    "...oGoddodo.....",
    "...ooooooooo....",
]
MICHAEL_PAL = {"o": "#2c2f36", "S": "#c2c6bb", "s": "#979c90", "d": "#646a61", "l": "#e2e5dc", "G": "#d8b440"}


# MB5 (0.40): Statue des Behemoth (Trophaee Teufel v10): birnenfoermiger Drache aus Schwarzstein, Hoerner, gluehende
# Augen, dunkelroter Bauch, Axt mit Goldrand in der Rechten (im Bild links).
BEHEMOTH = [
    "..ooo......o..o.",
    ".oGIIo....oHooHo",
    "oGIIIo...oHo..oH",
    "oGIIIoo.ooSSSSo.",
    "oGIIoWo.oSEssEo.",
    ".ooooWo.oSsSSso.",
    "....oWoooSSddSo.",
    "...oSWSoSSSSSSoo",
    "...oSWSSSRRRSSSo",
    "...ooWoSSRRRRSSo",
    ".....WoSRRRRRRSo",
    ".....WoSSRRRRSSo",
    ".....WoSSSSSSSSo",
    ".....ooSsoooosSo",
    "......oSso..oSso",
    "......oooo..oooo",
]
BEHEMOTH_PAL = {"o": "#120f13", "S": "#4b4552", "s": "#2f2a33", "d": "#1d191f", "E": "#ff6a1c", "R": "#7a2c1e",
                "H": "#8c7c6c", "G": "#d8a836", "I": "#9a9aa4", "W": "#5c3f2c"}


def trophy_image(kind, variant, weathered):
    rows = (ENGEL if kind == "engel" else TEUFEL)[variant]
    pal = dict(STONE[kind])
    if weathered:
        rows = [r.replace("X", ".") for r in rows]          # abgebrochenes Teil fehlt
        rows = [r.replace("E", "d") for r in rows]          # Augen erloschen
    img = from_ascii(rows, pal)
    # verwahrloste Figuren haengen nach der Kontur noch einmal nach: lose Konturpixel entfernen
    if weathered:
        solid = img[..., 3] > 0
        inner = np.zeros_like(solid)
        for y in range(16):
            for x in range(16):
                if not solid[y, x] or rows[y][x] != "o":
                    continue
                n = sum(1 for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1))
                        if 0 <= y + dy < 16 and 0 <= x + dx < 16 and rows[y + dy][x + dx] not in ".o")
                inner[y, x] = n > 0
        img[solid & ~inner & np.array([[c == "o" for c in r] for r in rows])] = 0
        # Moos und Risse, immer an denselben Stellen (fester Zufall pro Figur/Variante)
        rng = np.random.default_rng(1000 + variant * 7 + (0 if kind == "engel" else 50))
        stone = np.array([[c in "Ssdl" for c in r] for r in rows])
        ys, xs = np.nonzero(stone)
        growth = MOSS if kind == "engel" else NETHER_GROWTH
        for i in rng.choice(len(ys), size=max(3, len(ys) // 7), replace=False):
            img[ys[i], xs[i]] = hexrgb(growth[int(rng.integers(2))])
        for i in rng.choice(len(ys), size=max(2, len(ys) // 12), replace=False):
            img[ys[i], xs[i]] = hexrgb(pal["o"])
    return img


def fly_model():
    """I5: eine Fliege (Beelzebubs Fliegen). Schwarzer Leib, Kopf mit roten Augen, zwei graue Fluegel."""
    img = np.zeros((16, 16, 4), np.uint8)
    img[0:8, 0:8] = (22, 22, 20, 255)                        # Leib
    img[0:8, 0:8:3] = (40, 42, 34, 255)                      # Streifen
    img[0:8, 8:16] = (150, 156, 160, 170)                    # Fluegel (durchscheinend)
    img[8:16, 0:8] = (170, 20, 16, 255)                      # Augen
    img[8:16, 8:16] = (34, 34, 30, 255)                      # Beine
    save_png(img, "fly")
    body = [0, 0, 8, 8]; wing = [8, 0, 16, 8]; eye = [0, 8, 8, 16]; leg = [8, 8, 16, 16]
    def el(f, t, uv, rot=None):
        e = {"from": f, "to": t, "faces": {k: {"uv": uv, "texture": "#0"} for k in ("north", "south", "east", "west", "up", "down")}}
        if rot: e["rotation"] = rot
        return e
    elements = [
        el([6, 6, 5], [10, 9, 11], body),                   # Hinterleib
        el([6.5, 6.5, 3.5], [9.5, 9.5, 5.5], body),         # Kopf
        el([6, 7.5, 3.2], [7, 8.7, 3.6], eye), el([9, 7.5, 3.2], [10, 8.7, 3.6], eye),
        el([1.5, 9, 5], [6.5, 9.2, 10], wing, {"origin": [6, 9, 7], "axis": "z", "angle": 22.5}),
        el([9.5, 9, 5], [14.5, 9.2, 10], wing, {"origin": [10, 9, 7], "axis": "z", "angle": -22.5}),
        el([6.5, 4.5, 5.5], [7, 6, 6], leg), el([9, 4.5, 5.5], [9.5, 6, 6], leg),
        el([6.5, 4.5, 8.5], [7, 6, 9], leg), el([9, 4.5, 8.5], [9.5, 6, 9], leg),
    ]
    write_json(os.path.join(ASSETS, "models", "item", "fly.json"),
               {"textures": {"0": f"{NS}:item/fly", "particle": f"{NS}:item/fly"}, "elements": elements})
    write_json(os.path.join(ASSETS, "items", "fly.json"), {"model": {"type": "minecraft:model", "model": f"{NS}:item/fly"}})


def main(preview=False):
    statues = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    images = {}
    for name, rows, pal, handheld in (("angel_sword", SWORD, SWORD_PAL, True), ("devil_axe", AXE, AXE_PAL, True),
                                      ("holy_bell", BELL, BELL_PAL, False), ("light_ball", LIGHT_BALL, LIGHT_PAL, False),
                                      ("codex", CODEX, CODEX_PAL, False)):
        img = from_ascii(rows, pal)
        save_png(img, name)
        item_model(name, name, handheld)
        images[name] = img
    for kind in ("engel", "teufel"):
        for vi in range(len(statues[kind])):
            for weathered in (False, True):
                name = f"{kind}_v{vi}{'_w' if weathered else ''}"
                img = trophy_image(kind, vi, weathered)
                save_png(img, "trophy/" + name)
                item_model("trophy/" + name, "trophy/" + name, False)
                images["trophy/" + name] = img
    # MB3 (0.27): Statue des Michael (nur unverwahrlost)
    img = from_ascii(MICHAEL, MICHAEL_PAL)
    save_png(img, "trophy/engel_v10")
    item_model("trophy/engel_v10", "trophy/engel_v10", False)
    images["trophy/engel_v10"] = img
    # MB5 (0.40): Statue des Behemoth (nur unverwahrlost)
    img = from_ascii(BEHEMOTH, BEHEMOTH_PAL)
    save_png(img, "trophy/teufel_v10")
    item_model("trophy/teufel_v10", "trophy/teufel_v10", False)
    images["trophy/teufel_v10"] = img
    fly_model()
    print("Item-Texturen:", len(images))
    if preview:
        names = list(images)
        sheet = Image.new("RGBA", (len(names) * 136, 136), (198, 198, 198, 255))
        for i, n in enumerate(names):
            big = Image.fromarray(images[n], "RGBA").resize((128, 128), Image.NEAREST)
            sheet.alpha_composite(big, (i * 136 + 4, 4))
        os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
        sheet.save(os.path.join(ROOT, "docs", "items_vorschau.png"))


if __name__ == "__main__":
    main("--preview" in sys.argv)
