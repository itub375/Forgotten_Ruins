"""Codex (0.44, CO2/CO3): Erfolge im Datapack, Texte und Seiten-Bilder ins Ressourcenpaket schreiben.

Aufruf:  python tools/gen_codex.py      (aus dem Projektordner)

  - Reiter "Forgotten Ruins": Erfolge nach Patricks Liste (02.11.2026): Funde, Mini-Bosse, Bosse, Statuen
  - Reiter "Codex": je Kapitel einer, je Seite einer, einer fuer den vollstaendigen Codex
    (Seiten und Kapitel aus CodexPages.java, Titel aus den Sprachdateien)
  - Texte (de_de, en_us): Erfolge, Aufgaben, Meldungen, Seiten-Item
  - Bilder codex_page, codex_page_heaven, codex_page_hell (16x16) mit Modell und Item-Definition

Alle Erfolge haben das Kriterium minecraft:impossible; das Plugin vergibt sie.
"""
import json, os, re, shutil, sys
import numpy as np
from PIL import Image

NS = "forgotten_ruins"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "resourcepack", "assets", NS)
ADV = os.path.join(ROOT, "src", "main", "resources", "datapack", "data", NS, "advancement")
PAGES_JAVA = os.path.join(ROOT, "src", "main", "java", "de", "patrick", "forgottenruins", "codex", "CodexPages.java")
LANG = os.path.join(ASSETS, "lang")

ANGELS = ["uriel", "azrael", "jophiel", "raphael", "gabriel", "camael"]
DEVILS = ["asmoday", "aym", "amon", "focalor", "morax", "malphas"]
NAMES = {"uriel": "Uriel", "azrael": "Azrael", "jophiel": "Jophiel", "raphael": "Raphael", "gabriel": "Gabriel",
         "camael": "Camael", "asmoday": "Asmoday", "aym": "Aym", "amon": "Amon", "focalor": "Focalor", "morax": "Morax",
         "malphas": "Malphas", "michael": "Michael", "behemoth": "Behemoth"}
CHAPTER_KEYS = ["ruins", "faith", "gods_world", "highest_guardian", "devils_despair", "sinners_world", "evil_lord"]

DE, EN = {}, {}


def write_json(path, obj, pretty=False):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        if pretty:
            json.dump(obj, f, indent=2, ensure_ascii=False)
            f.write("\n")
        else:
            json.dump(obj, f, separators=(",", ":"), ensure_ascii=False)


def icon(item, model=None):
    i = {"id": "minecraft:" + item}
    if model:
        i["components"] = {"minecraft:item_model": f"{NS}:{model}"}
    return i


def adv(path, parent, ic, title, desc, title_en, desc_en, frame="task", hidden=False, toast=True, chat=True,
        background=None, title_json=None):
    """Erfolg schreiben und seine Texte merken. title_json ersetzt den uebersetzbaren Titel (z. B. Seitentitel)."""
    key = "advancement." + NS + "." + path.replace("/", ".")
    display = {
        "icon": ic,
        "title": title_json if title_json is not None else {"translate": key + ".title", "fallback": title},
        "description": {"translate": key + ".desc", "fallback": desc},
        "frame": frame,
        "show_toast": toast,
        "announce_to_chat": chat,
        "hidden": hidden,
    }
    if background:
        display["background"] = background
    obj = {}
    if parent:
        obj["parent"] = f"{NS}:{parent}"
    obj["display"] = display
    obj["criteria"] = {"granted": {"trigger": "minecraft:impossible"}}
    write_json(os.path.join(ADV, path + ".json"), obj, pretty=True)
    if title_json is None:
        DE[key + ".title"] = title
        EN[key + ".title"] = title_en
    DE[key + ".desc"] = desc
    EN[key + ".desc"] = desc_en


# ====================================================================== Reiter "Forgotten Ruins"
def ruins():
    adv("ruins/root", None, icon("mossy_stone_bricks"), "Forgotten Ruins", "Vergessene Orte voller Statuen",
        "Forgotten Ruins", "Forgotten places full of statues", toast=False, chat=False,
        background="minecraft:block/mossy_stone_bricks")
    # Funde Oberwelt (Kette wie die Aufgaben)
    adv("ruins/find_shrine", "ruins/root", icon("candle"), "Auf den Spuren eines Glaubens", "Finde einen Altar",
        "On the Trail of a Faith", "Find a shrine")
    adv("ruins/find_graveyard", "ruins/find_shrine", icon("skeleton_skull"), "Totengräber", "Finde einen Friedhof",
        "Gravedigger", "Find a graveyard")
    adv("ruins/find_church", "ruins/find_graveyard", icon("bell"), "Beichtstuhl", "Finde eine Kirche",
        "Confessional", "Find a church")
    adv("ruins/find_monastery", "ruins/find_church", icon("lectern"), "Gläubiger", "Finde ein Kloster",
        "Believer", "Find a monastery")
    adv("ruins/kill_michael", "ruins/find_monastery", icon("iron_sword", "angel_sword"), "Flügelstutzer",
        "Besiege Michael", "Wing Clipper", "Defeat Michael", frame="goal", hidden=True)
    adv("ruins/kill_ophaniel", "ruins/kill_michael", icon("nether_star"), "Feind Gottes", "Besiege Ophaniel",
        "Enemy of God", "Defeat Ophaniel", frame="challenge", hidden=True)
    # Engelsstatuen
    adv("ruins/angels", "ruins/root", icon("paper", "trophy/engel_v0"), "Gottesfürchtiger",
        "Sammle die Statuen aller Engel", "God-Fearing", "Collect the statues of all angels", frame="goal")
    for i, a in enumerate(ANGELS):
        adv(f"ruins/angel/{a}", "ruins/angels", icon("paper", f"trophy/engel_v{i}"), NAMES[a],
            f"Sammle die Statue von {NAMES[a]}", NAMES[a], f"Collect the statue of {NAMES[a]}", hidden=True, chat=False)
    # Nether (alles verborgen, bis man es erreicht)
    adv("ruins/find_nether_shrine", "ruins/root", icon("soul_lantern"), "Reste des Bösen", "Finde einen Nether-Altar",
        "Remnants of Evil", "Find a Nether shrine", hidden=True)
    adv("ruins/find_nether_church", "ruins/find_nether_shrine", icon("crying_obsidian"), "Teufelsanhänger",
        "Finde eine Nether-Kirche", "Devil Worshipper", "Find a Nether church", hidden=True)
    adv("ruins/find_nether_monastery", "ruins/find_nether_church", icon("gilded_blackstone"), "Sündiger",
        "Finde ein Nether-Kloster", "Sinner", "Find a Nether monastery", hidden=True)
    adv("ruins/kill_behemoth", "ruins/find_nether_monastery", icon("iron_axe", "devil_axe"), "Drachentöter",
        "Besiege Behemoth", "Dragon Slayer", "Defeat Behemoth", frame="goal", hidden=True)
    adv("ruins/kill_satan", "ruins/kill_behemoth", icon("wither_skeleton_skull"), "Gottes bester Krieger",
        "Besiege Satan", "God's Finest Warrior", "Defeat Satan", frame="challenge", hidden=True)
    adv("ruins/devils", "ruins/root", icon("paper", "trophy/teufel_v0"), "Mitglied der Sekte",
        "Sammle die Statuen aller Teufel", "Member of the Cult", "Collect the statues of all devils", frame="goal",
        hidden=True)
    for i, d in enumerate(DEVILS):
        adv(f"ruins/devil/{d}", "ruins/devils", icon("paper", f"trophy/teufel_v{i}"), NAMES[d],
            f"Sammle die Statue von {NAMES[d]}", NAMES[d], f"Collect the statue of {NAMES[d]}", hidden=True, chat=False)


# ====================================================================== Reiter "Codex"
def parse_pages():
    """(id, kapitel, art, schluessel) aus CodexPages.java; Figuren-Schleifen ausgeschrieben."""
    src = open(PAGES_JAVA, encoding="utf-8").read()
    out = []
    for m in re.finditer(r'^\s*(own|item|figure)\("([a-z_]+)", c(\d)(?:, Gate\.\w+)(?:, "([^"]+)")?', src, re.M):
        out.append((m.group(2), int(m.group(3)), m.group(1), m.group(4)))
        if m.group(2) == "engel":
            out += [(a, 3, "figure", None) for a in ANGELS]
        if m.group(2) == "teufel":
            out += [(d, 6, "figure", None) for d in DEVILS]
    assert len(out) == 55, len(out)   # 0.48.6: Friedhoefe der Oberwelt
    return out


def codex(de_lang, en_lang):
    adv("codex/root", None, icon("paper", "codex"), "Codex Fidei Oblitae", "Trage gefundene Seiten in deinen Codex ein",
        "Codex Fidei Oblitae", "Add the pages you find to your Codex", toast=False, chat=False,
        background="minecraft:block/dark_oak_planks")
    adv("codex/complete", "codex/root", icon("paper", "codex"), "Vollständiger Codex", "Trage alle 54 Seiten ein",
        "Complete Codex", "Add all 54 pages", frame="challenge")
    for n, ck in enumerate(CHAPTER_KEYS, 1):
        adv(f"codex/chapter{n}", "codex/root", icon("paper", "codex_page" + model_suffix(n)), None,
            f"Kapitel {n}", None, f"Chapter {n}", hidden=True, chat=False,
            title_json={"translate": f"codex.{NS}.chapter.{ck}", "fallback": de_lang.get(f"codex.{NS}.chapter.{ck}", ck)})
    for pid, ch, kind, key in parse_pages():
        if kind in ("own", "item"):          # 0.97: auch Item-Seiten haben einen eigenen (lateinischen) Seitentitel
            k = f"codex.{NS}.page.{pid}.title"
            title = {"translate": k, "fallback": de_lang.get(k, pid)}
        else:
            title = {"text": NAMES[pid]}
        adv(f"codex/page/{pid}", f"codex/chapter{ch}", icon("paper", "codex_page" + model_suffix(ch)), None,
            f"Seite im Codex, Kapitel {ch}", None, f"Codex page, chapter {ch}", hidden=True, chat=False,
            title_json=title)


def model_suffix(chapter):
    return "_hell" if chapter >= 5 else "_heaven" if chapter >= 2 else ""


# ====================================================================== Texte
TASKS = [
    ("ow_shrine", "Finde einen Altar", "Find a shrine"),
    ("ow_graveyard", "Finde einen Friedhof", "Find a graveyard"),
    ("ow_church", "Finde eine Kirche", "Find a church"),
    ("ow_monastery", "Finde ein Kloster", "Find a monastery"),
    ("ow_angels", "Sammle alle Statuen der Engel (%s/%s)", "Collect all angel statues (%s/%s)"),
    ("ow_michael", "Besiege Michael", "Defeat Michael"),
    ("ow_stairs", "Finde die Treppe zum Himmel", "Find the stairway to heaven"),
    ("ow_gate", "Schließe die Tore des Himmels auf (%s/%s)", "Unlock the gates of heaven (%s/%s)"),
    ("ow_cathedral", "Begebe dich zur Kathedrale", "Go to the cathedral"),
    ("ow_servants", "Besiege die Engel (%s/%s)", "Defeat the angels (%s/%s)"),
    ("ow_ophaniel", "Besiege Ophaniel", "Defeat Ophaniel"),
    ("ne_shrine", "Finde einen Nether-Altar", "Find a Nether shrine"),
    ("ne_church", "Finde eine Nether-Kirche", "Find a Nether church"),
    ("ne_monastery", "Finde ein Nether-Kloster", "Find a Nether monastery"),
    ("ne_devils", "Sammle alle Statuen der Teufel (%s/%s)", "Collect all devil statues (%s/%s)"),
    ("ne_behemoth", "Besiege Behemoth", "Defeat Behemoth"),
    ("ne_maw", "Finde den Höllenschlund", "Find the maw of hell"),
    ("ne_gate", "Öffne den Schlund der Hölle (%s/%s)", "Open the maw of hell (%s/%s)"),
    ("ne_cathedral", "Begebe dich zur Kathedrale", "Go to the cathedral"),
    ("ne_servants", "Besiege die Teufel (%s/%s)", "Defeat the devils (%s/%s)"),
    ("ne_satan", "Besiege Satan", "Defeat Satan"),
]


def texts():
    for tid, de, en in TASKS:
        DE[f"codex.{NS}.task.{tid}"] = de
        EN[f"codex.{NS}.task.{tid}"] = en
    pairs = {
        f"codex.{NS}.tasks.overworld": ("Oberwelt", "Overworld"),
        f"codex.{NS}.tasks.nether": ("Nether", "Nether"),
        f"item.{NS}.codex_page": ("Codex-Seite: %s", "Codex Page: %s"),
        f"item.{NS}.codex_page.unknown": ("Codex-Seite", "Codex Page"),
        f"message.{NS}.codex.page_added": ("„%s“ steht jetzt in deinem Codex", "“%s” is now in your Codex"),
        f"message.{NS}.codex.page_known": ("„%s“ steht schon in deinem Codex", "“%s” is already in your Codex"),
        f"message.{NS}.codex.new_task": ("Neue Aufgabe im Codex", "New task in your Codex"),
        f"message.{NS}.codex.pages_added": ("%s neue Seiten im Codex", "%s new pages in your Codex"),
        f"message.{NS}.codex.task_done": ("Aufgabe erfüllt: %s (+%s XP)", "Task complete: %s (+%s XP)"),
    }
    for k, (de, en) in pairs.items():
        DE[k] = de
        EN[k] = en


def merge_lang():
    for name, new in (("de_de.json", DE), ("en_us.json", EN)):
        path = os.path.join(LANG, name)
        data = json.load(open(path, encoding="utf-8"))
        data.update(new)
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2, ensure_ascii=False)
            f.write("\n")


# ====================================================================== Bilder
PAGE = [
    "................",
    "..pppppppppF....",
    "..pppppppppPF...",
    "..pllllllppPPF..",
    "..ppppppppppppp.",
    "..pllllllllllpp.",
    "..ppppppppppppp.",
    "..plllllllllppp.",
    "..ppppppppppppp.",
    "..pllllllllllpp.",
    "..ppppppppppppp.",
    "..plllllppSSppp.",
    "..pppppppSwSSpp.",
    "..ppppppppSSppp.",
    "..sssssssssssss.",
    "................",
]
PALETTES = {
    # neutral: vergilbtes Pergament, rotes Wachssiegel
    "codex_page": {"p": "#e8dcc0", "P": "#c9b892", "F": "#8a7a5a", "l": "#8a7a62", "s": "#9c8a66",
                   "S": "#8a1f1f", "w": "#c0443a"},
    # Himmel: helles Pergament, goldenes Siegel
    "codex_page_heaven": {"p": "#f6efda", "P": "#ddd0a8", "F": "#a8945e", "l": "#9a8c6c", "s": "#b8a67a",
                          "S": "#c9a227", "w": "#f2d36b"},
    # Hoelle: angekohltes Pergament, dunkles Blutsiegel
    "codex_page_hell": {"p": "#b8946a", "P": "#8a6a46", "F": "#3a2414", "l": "#5a3a22", "s": "#2a1810",
                        "S": "#5a0e0e", "w": "#a8231a"},
}


def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def images():
    assert len(PAGE) == 16 and all(len(r) == 16 for r in PAGE), [len(r) for r in PAGE]
    out = {}
    for name, pal in PALETTES.items():
        img = np.zeros((16, 16, 4), np.uint8)
        for y, row in enumerate(PAGE):
            for x, ch in enumerate(row):
                if ch != ".":
                    img[y, x] = hexrgb(pal[ch])
        if name == "codex_page_hell":                                     # verbrannte Raender
            for (x, y) in ((2, 1), (3, 1), (14, 6), (14, 7), (2, 9), (2, 10), (13, 4), (8, 14), (9, 14)):
                img[y, x] = (0, 0, 0, 0)
        path = os.path.join(ASSETS, "textures", "item", name + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray(img, "RGBA").save(path)
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}})
        out[name] = img
    return out


def main(preview=False):
    for sub in ("ruins", "codex"):
        shutil.rmtree(os.path.join(ADV, sub), ignore_errors=True)
    de_lang = json.load(open(os.path.join(LANG, "de_de.json"), encoding="utf-8"))
    ruins()
    codex(de_lang, None)
    texts()
    merge_lang()
    imgs = images()
    n = sum(len(f) for _, _, f in os.walk(os.path.join(ADV, "ruins"))) + sum(len(f) for _, _, f in os.walk(os.path.join(ADV, "codex")))
    print("Erfolge:", n, "· Texte:", len(DE), "· Bilder:", len(imgs))
    if preview:
        sheet = Image.new("RGBA", (len(imgs) * 136, 136), (198, 198, 198, 255))
        for i, im in enumerate(imgs.values()):
            sheet.alpha_composite(Image.fromarray(im, "RGBA").resize((128, 128), Image.NEAREST), (i * 136 + 4, 4))
        sheet.save(os.path.join(ROOT, "docs", "codex_seiten_vorschau.png"))


if __name__ == "__main__":
    main("--preview" in sys.argv)
