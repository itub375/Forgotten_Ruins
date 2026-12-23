"""Codex-Bilder und Wandgemaelde ins Ressourcenpaket und Datapack bringen (0.45).

Aufruf (aus dem Projektordner):
  python tools/codex_art/build.py            eigene Bilder uebernehmen, Schriften, Gemaelde und Liste schreiben
  python tools/codex_art/build.py --test     vorher die Testbilder (Michael, Behemoth, Himmels-/Hoellentor) neu rendern
  python tools/codex_art/build.py --preview  zusaetzlich Vorschaubilder nach docs/

Eigene (z. B. generierte) Bilder:
  tools/codex_art/eigene/<stil>/<seiten-id>.png     Codex, stil = tinte | holzschnitt | pixel,
                                                    seiten-id wie in CodexPages.java (michael, behemoth, uriel, ...)
  tools/codex_art/eigene/gemaelde/<name>.png        Gemaelde, name = himmelstor | hoellentor
Beliebige Groesse: das Skript schneidet mittig auf das Seitenverhaeltnis zu und skaliert
(Codex 112:104 -> 224x208 bzw. Pixelart 112x104, mehr geht nicht: Glyphen max. 256x256; Gemaelde 9:7 -> 288x224 bzw. bei grossen Bildern 1152x896).

Quelle aller Bilder ist tools/static/ (wird von gen_pack.py ins Ressourcenpaket kopiert); dieses Skript kopiert
zusaetzlich direkt nach resourcepack/, damit gen_pack.py nicht noetig ist.
"""
import json, os, shutil, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
NS = "forgotten_ruins"
STATIC = os.path.join(ROOT, "tools", "static", "assets", NS)
RP = os.path.join(ROOT, "resourcepack", "assets", NS)
DATAPACK = os.path.join(ROOT, "src", "main", "resources", "datapack", "data", NS)
LIST_JSON = os.path.join(ROOT, "src", "main", "resources", "codex_images.json")
OWN = os.path.join(HERE, "eigene")

STYLES = ("tinte", "holzschnitt", "pixel")
GUI_W, GUI_H = 112, 104          # Bild auf der Buchseite in GUI-Pixeln (Seite 114 breit, 14 Zeilen zu 9)
ASCENT = 7                       # Oberkante des Bildes = Oberkante der ersten Zeile
FIRST_CHAR = 0xE200              # private Zeichen; je Stil eigene Schrift, daher gleiche Zeichen erlaubt
PAINTINGS = {"himmelstor": (9, 7), "hoellentor": (9, 7)}   # 0.48: 9 x 7, mittig hinter dem Mini-Boss
TEXTS = {
    "painting.forgotten_ruins.himmelstor.title": ("Das Himmelstor", "The Gate of Heaven"),
    "painting.forgotten_ruins.himmelstor.author": ("Ein unbekannter Mönch", "An unknown monk"),
    "painting.forgotten_ruins.hoellentor.title": ("Das Höllentor", "The Gate of Hell"),
    "painting.forgotten_ruins.hoellentor.author": ("Ein namenloser Sektierer", "A nameless cultist"),
    "item.forgotten_ruins.painting.himmelstor": ("Gemälde: Das Himmelstor", "Painting: The Gate of Heaven"),
    "item.forgotten_ruins.painting.hoellentor": ("Gemälde: Das Höllentor", "Painting: The Gate of Hell"),
}


def fit(img, w, h, pixel=False):
    """Mittig auf w:h zuschneiden und auf w x h bringen."""
    img = img.convert("RGBA")
    W, H = img.size
    if W * h > H * w:
        nw = round(H * w / h); x0 = (W - nw) // 2; img = img.crop((x0, 0, x0 + nw, H))
    elif W * h < H * w:
        nh = round(W * h / w); y0 = (H - nh) // 2; img = img.crop((0, y0, W, y0 + nh))
    if img.size == (w, h):
        return img
    return img.resize((w, h), Image.BOX if pixel else Image.LANCZOS)


def codex_size(style):
    # Minecraft legt Schrift-Glyphen auf Seiten von hoechstens 256 x 256 Pixeln ab: groessere Bilder werden
    # stillschweigend verworfen. Daher Tinte/Holzschnitt doppelt (224 x 208), Pixelart 1:1.
    return (GUI_W, GUI_H) if style == "pixel" else (GUI_W * 2, GUI_H * 2)


def test_images():
    import gen_codex_art as G
    import gen_paintings as P
    for style in STYLES:
        d = os.path.join(STATIC, "textures", "codex", style)
        os.makedirs(d, exist_ok=True)
        for entry in G.entries(style):
            Image.fromarray(G.make(entry, style), "RGBA").save(os.path.join(d, entry + ".png"))
    d = os.path.join(STATIC, "textures", "painting")
    os.makedirs(d, exist_ok=True)
    for name in P.PAINTINGS:
        Image.fromarray(P.make(name), "RGBA").save(os.path.join(d, name + ".png"))
    print("Testbilder neu gerendert")


def own_images():
    n = 0
    for style in STYLES:
        src = os.path.join(OWN, style)
        if not os.path.isdir(src):
            continue
        dst = os.path.join(STATIC, "textures", "codex", style)
        os.makedirs(dst, exist_ok=True)
        for f in sorted(os.listdir(src)):
            if f.lower().endswith(".png"):
                fit(Image.open(os.path.join(src, f)), *codex_size(style), pixel=style == "pixel") \
                    .save(os.path.join(dst, f[:-4].lower() + ".png"))
                n += 1
    src = os.path.join(OWN, "gemaelde")
    if os.path.isdir(src):
        for f in sorted(os.listdir(src)):
            name = f[:-4].lower()
            if f.lower().endswith(".png") and name in PAINTINGS:
                bw, bh = PAINTINGS[name]
                im = Image.open(os.path.join(src, f))
                k = 128 if im.size[0] >= bw * 128 else 32               # grosse Vorlage -> 128 px je Block, sonst 32
                fit(im, bw * k, bh * k).save(os.path.join(STATIC, "textures", "painting", name + ".png"))
                n += 1
    if n:
        print("Eigene Bilder uebernommen:", n)


def fonts_and_list():
    listing = {"gui_width": GUI_W, "gui_height": GUI_H, "styles": {}}
    for style in STYLES:
        d = os.path.join(STATIC, "textures", "codex", style)
        names = sorted(f[:-4] for f in os.listdir(d) if f.endswith(".png")) if os.path.isdir(d) else []
        providers = [{"type": "space", "advances": {" ": 4}}]
        chars = {}
        for i, name in enumerate(names):
            w, h = Image.open(os.path.join(d, name + ".png")).size
            if w > 256 or h > 256:
                raise SystemExit(f"{style}/{name}.png ist {w}x{h}: Schrift-Bilder duerfen hoechstens 256x256 sein")
            ch = chr(FIRST_CHAR + i)
            chars[name] = ch
            providers.append({"type": "bitmap", "file": f"{NS}:codex/{style}/{name}.png",
                              "height": GUI_H, "ascent": ASCENT, "chars": [ch]})
        path = os.path.join(STATIC, "font", f"codex_{style}.json")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            json.dump({"providers": providers}, f, indent=1)
        listing["styles"][style] = chars
        print(f"Codex {style}: {len(names)} Bild(er)", ", ".join(names))
    with open(LIST_JSON, "w", encoding="utf-8") as f:
        json.dump(listing, f, indent=1, ensure_ascii=True)
        f.write("\n")


def paintings():
    var = os.path.join(DATAPACK, "painting_variant")
    os.makedirs(var, exist_ok=True)
    for name, (bw, bh) in PAINTINGS.items():
        with open(os.path.join(var, name + ".json"), "w", encoding="utf-8") as f:
            json.dump({"asset_id": f"{NS}:{name}", "width": bw, "height": bh,
                       "title": {"translate": f"painting.{NS}.{name}.title", "fallback": TEXTS[f"painting.{NS}.{name}.title"][0],
                                 "color": "yellow"},
                       "author": {"translate": f"painting.{NS}.{name}.author", "fallback": TEXTS[f"painting.{NS}.{name}.author"][0],
                                  "color": "gray"}}, f, ensure_ascii=False, indent=2)
            f.write("\n")


def texts():
    for base in (STATIC, RP):
        for name, idx in (("de_de.json", 0), ("en_us.json", 1)):
            path = os.path.join(base, "lang", name)
            if not os.path.isfile(path):
                continue
            data = json.load(open(path, encoding="utf-8"))
            data.update({k: v[idx] for k, v in TEXTS.items()})
            with open(path, "w", encoding="utf-8") as f:
                json.dump(data, f, indent=2, ensure_ascii=False)
                f.write("\n")


def copy_to_pack():
    if not os.path.isdir(RP):
        return
    for sub in ("textures/codex", "textures/painting"):
        dst = os.path.join(RP, sub)
        shutil.rmtree(dst, ignore_errors=True)
        shutil.copytree(os.path.join(STATIC, sub), dst)
    for style in STYLES:
        shutil.copy(os.path.join(STATIC, "font", f"codex_{style}.json"), os.path.join(RP, "font", f"codex_{style}.json"))


# ====================================================================== Vorschau
def _font(px, bold=False):
    f = "/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf" % ("-Bold" if bold else "")
    try:
        return ImageFont.truetype(f, px)
    except OSError:
        return ImageFont.load_default()


def book_mock(img_path, style, title, gui=3):
    """Nachgestellte Buchseite (kein Original-Spielbild). Wie im Spiel: Buch 192 breit, Seite ab x 20 (146 breit),
    Text ab (36, 30) mit 114 Pixeln Breite und 14 Zeilen zu 9 Pixeln."""
    W, H = 186 * gui, 186 * gui
    page = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(page)
    d.rounded_rectangle((16 * gui, 1 * gui, 170 * gui, 182 * gui), 4 * gui, fill=(92, 64, 42, 255))
    d.rectangle((22 * gui, 5 * gui, 164 * gui, 176 * gui), fill=(239, 228, 196, 255))
    for i in range(3):
        d.line((22 * gui, (6 + i) * gui, 164 * gui, (6 + i) * gui), fill=(226, 214, 180, 255))
    x0, y0 = 36 * gui, 30 * gui
    im = Image.open(img_path).convert("RGBA").resize((GUI_W * gui, GUI_H * gui), Image.NEAREST)
    page.alpha_composite(im, (x0, y0))
    f = _font(8 * gui, bold=True)
    tw = d.textlength(title, font=f)
    d.text((x0 + (114 * gui - tw) / 2, y0 + 12 * 9 * gui), title, fill=(107, 26, 26), font=f)
    f2 = _font(7 * gui)
    d.text((150 * gui - d.textlength("Seite 12 von 40", font=f2), 16 * gui), "Seite 12 von 40", fill=(40, 40, 40), font=f2)
    return page


def previews():
    docs = os.path.join(ROOT, "docs")
    os.makedirs(docs, exist_ok=True)
    gui = 3
    pw, ph = 186 * gui, 186 * gui
    rows = ("michael", "behemoth")
    sheet = Image.new("RGBA", (3 * pw + 4 * 20, 2 * ph + 3 * 20 + 30), (52, 46, 42, 255))
    d = ImageDraw.Draw(sheet)
    for i, style in enumerate(STYLES):
        d.text((20 + i * (pw + 20), 8), {"tinte": "Tinte (Federzeichnung)", "holzschnitt": "Holzschnitt",
                                         "pixel": "Pixelart"}[style], fill=(240, 230, 210), font=_font(20, True))
        for j, entry in enumerate(rows):
            p = os.path.join(STATIC, "textures", "codex", style, entry + ".png")
            if os.path.isfile(p):
                sheet.alpha_composite(book_mock(p, style, entry.capitalize(), gui), (20 + i * (pw + 20), 40 + j * (ph + 20)))
    sheet.save(os.path.join(docs, "codex_bilder_vorschau.png"))
    # Gemaelde
    ims = [Image.open(os.path.join(STATIC, "textures", "painting", n + ".png")).convert("RGBA") for n in PAINTINGS]
    ims = [im.resize((im.width * 4, im.height * 4), Image.NEAREST) for im in ims]
    gw, gh = ims[0].size
    g = Image.new("RGBA", (2 * gw + 60, gh + 40), (52, 46, 42, 255))
    for i, im in enumerate(ims):
        g.alpha_composite(im, (20 + i * (gw + 20), 20))
    g.save(os.path.join(docs, "gemaelde_vorschau.png"))
    print("Vorschau: docs/codex_bilder_vorschau.png, docs/gemaelde_vorschau.png")


def main(argv):
    sys.path.insert(0, HERE)
    if "--test" in argv:
        test_images()
    own_images()
    fonts_and_list()
    paintings()
    texts()
    copy_to_pack()
    if "--preview" in argv:
        previews()


if __name__ == "__main__":
    main(sys.argv[1:])
