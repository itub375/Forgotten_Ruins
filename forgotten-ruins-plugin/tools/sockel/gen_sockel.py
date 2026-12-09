"""TP7 (0.74): Sockel-Bloecke wie Buesten-Sockel (Vorlage Gartenbueste). Ersetzen nur den obersten Sockelblock der
Tore: 1 Block hoch, Fuss, Schaft mit vertieftem Feld (vorn der Name der Figur), Kapitell. Himmel weiss mit Gold, Hoelle
schwarz/grau mit roten/orangen Glutadern. Mini-Boss (Michael/Behemoth): breiter und prachtvoller (Ecksaeulen, zwei
Zierbaender). Je Sockel zwei Fassungen: ruhend und leuchtend (Statue steht drauf).

Schreibt ins Ressourcenpaket: textures/block/sockel/*.png, models/sockel/*.json, items/sockel/*.json.
Aufruf: python tools/sockel/gen_sockel.py [--vorschau]"""
import os, sys, json
import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "resourcepack", "assets", "forgotten_ruins")
NS = "forgotten_ruins"
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"
NAMES = {"himmel": ["Uriel", "Azrael", "Jophiel", "Raphael", "Gabriel", "Camael", "Michael"],
         "hoelle": ["Asmoday", "Aym", "Amon", "Focalor", "Morax", "Malphas", "Behemoth"]}
ROLES = ["stone", "stone2", "accent", "panel", "frame", "trim"]          # Bereiche der Koerpertextur (je 16 x 16 px)
PAL = {
    "himmel": {"stone": (236, 232, 222), "stone2": (218, 212, 200), "accent": (222, 176, 56), "panel": (204, 198, 186),
               "frame": (242, 238, 230), "trim": (232, 190, 70), "text": (196, 150, 40)},
    "hoelle": {"stone": (54, 50, 58), "stone2": (40, 37, 44), "accent": (226, 92, 24), "panel": (66, 62, 70),
               "frame": (80, 74, 84), "trim": (200, 54, 20), "text": (240, 104, 30)},
}
LIT = {"himmel": {"accent": (255, 222, 110), "trim": (255, 230, 130), "text": (255, 206, 70)},
       "hoelle": {"accent": (255, 150, 40), "trim": (255, 96, 30), "text": (255, 170, 60)}}


def geometry(big):
    """Quader (x0, y0, z0, x1, y1, z1, Rolle) in Modellpixeln, Mitte bei 8, Hoehe 16."""
    B = []
    def sq(w, y0, y1, role):
        a = 8 - w / 2
        B.append((a, y0, a, a + w, y1, a + w, role))
    if not big:
        sq(16, 0, 1.5, "stone2")       # Fussplatte
        sq(14, 1.5, 3, "stone")        # Fuss
        sq(13, 3, 3.5, "accent")       # Zierband
        sq(12, 3.5, 4.5, "stone")      # Kehle
        sq(9, 4.5, 12, "panel")        # Schaft mit vertieftem Feld
        for cx in (3.5, 12.5):         # Pfeilerkanten
            for cz in (3.5, 12.5):
                B.append((cx - 0.8, 4.5, cz - 0.8, cx + 0.8, 12, cz + 0.8, "frame"))
        for y0, y1 in ((4.5, 5.1), (11.4, 12)):
            sq(10.6, y0, y1, "frame")
        sq(11, 12, 12.5, "accent")     # Zierband unter dem Kapitell
        sq(12, 12.5, 13.5, "stone")
        sq(14, 13.5, 14.5, "stone2")
        sq(15, 14.5, 16, "stone")      # Deckplatte
        panel_w, panel_y = 7.4, (5.1, 11.4)
    else:                              # Mini-Boss: 22 px breit (ragt 3 px ueber), Ecksaeulen, zwei Zierbaender
        sq(22, 0, 1.5, "stone2")
        sq(20, 1.5, 2.5, "accent")
        sq(19, 2.5, 3.5, "stone")
        sq(17, 3.5, 4.5, "stone2")
        sq(12, 4.5, 12, "panel")
        for cx in (2.6, 13.4):         # Ecksaeulen (Zierfarbe)
            for cz in (2.6, 13.4):
                B.append((cx - 1.3, 4.5, cz - 1.3, cx + 1.3, 12, cz + 1.3, "trim"))
                B.append((cx - 1.6, 4.5, cz - 1.6, cx + 1.6, 5.2, cz + 1.6, "frame"))
                B.append((cx - 1.6, 11.3, cz - 1.6, cx + 1.6, 12, cz + 1.6, "frame"))
        for y0, y1 in ((4.5, 5.1), (11.4, 12)):
            sq(13.6, y0, y1, "frame")
        sq(16, 12, 12.6, "accent")
        sq(18, 12.6, 13.6, "stone")
        sq(20, 13.6, 14.6, "stone2")
        sq(21, 14.6, 15.4, "accent")
        sq(20, 15.4, 16, "stone")
        panel_w, panel_y = 9.6, (5.1, 11.4)
    return B, panel_w, panel_y


def body_texture(kind, lit, seed=5):
    rng = np.random.default_rng(seed + (1 if kind == "hoelle" else 0))
    img = np.zeros((16, 16 * len(ROLES), 4), np.uint8)
    pal = dict(PAL[kind]); pal.update(LIT[kind] if lit else {})
    for i, role in enumerate(ROLES):
        c = np.array(pal[role], float)
        n = 5 if role not in ("accent", "trim") else 7
        reg = c + rng.normal(0, n, (16, 16, 1)) + rng.normal(0, n * 0.35, (16, 16, 3))
        if kind == "himmel" and role in ("stone", "stone2", "frame", "panel"):    # feine Marmoradern
            for _ in range(2):
                x, y = rng.integers(0, 16), rng.integers(0, 16)
                for _ in range(10):
                    if 0 <= x < 16 and 0 <= y < 16: reg[y, x] -= 14
                    x += rng.choice((-1, 0, 1)); y += 1
        if kind == "hoelle" and role in ("stone", "stone2", "frame"):             # Glutadern
            for _ in range(2 if role != "frame" else 1):
                x, y = rng.integers(0, 16), rng.integers(0, 16)
                dx = rng.choice((-1, 1))
                for _ in range(int(rng.integers(4, 9))):
                    if 0 <= x < 16 and 0 <= y < 16:
                        reg[y, x] = (255, 150, 50) if lit else (214, 74, 22)
                    if rng.random() < 0.5: x += dx
                    else: y += rng.choice((-1, 1))
        img[:, i * 16:(i + 1) * 16, :3] = np.clip(reg, 0, 255)
        img[:, i * 16:(i + 1) * 16, 3] = 255
    return img


def name_texture(kind, name, lit, panel_w, panel_h, res=16):
    """Feld mit eingemeisseltem Namen (hohe Aufloesung, damit die Schrift lesbar bleibt)."""
    pal = dict(PAL[kind]); pal.update(LIT[kind] if lit else {})
    W, H = 128, int(128 * panel_h / panel_w)          # oben im quadratischen Bild, der Rest bleibt leer
    rng = np.random.default_rng(len(name) * 7 + (3 if lit else 0))
    base = np.array(pal["panel"], float) + rng.normal(0, 4, (H // 8 + 1, W // 8 + 1, 1))
    base = np.repeat(np.repeat(base, 8, 0), 8, 1)[:H, :W]
    img = Image.fromarray(np.clip(np.dstack([base, np.full((H, W, 1), 255)]), 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(img)
    fs = 40
    while True:
        F = ImageFont.truetype(FONT, fs)
        bb = d.textbbox((0, 0), name, font=F)
        if bb[2] - bb[0] <= W * 0.86 or fs <= 10: break
        fs -= 1
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    x, y = (W - tw) / 2 - bb[0], (H - th) / 2 - bb[1]
    dark = tuple(int(c * 0.5) for c in pal["panel"]) + (255,)
    d.text((x + 2, y + 2), name, font=F, fill=dark)
    d.text((x, y), name, font=F, fill=tuple(pal["text"]) + (255,))
    sq = np.zeros((128, 128, 4), np.uint8)
    sq[:H] = np.array(img)[:128]
    return sq


# 0.91: Sockel fuer die aufgestellten Boss-Statuen (Belohnungen), Bauart wie Michael/Behemoth, im Plugin vergroessert
BOSS = {"himmel": ("ophaniel", "Ophaniel"), "hoelle": ("satan", "Satan")}


def model(kind, slot, lit):
    big = slot == 6 or isinstance(slot, str)
    boxes, panel_w, (py0, py1) = geometry(big)
    tag = f"{kind}{'_lit' if lit else ''}"
    els = []
    for (x0, y0, z0, x1, y1, z1, role) in boxes:
        i = ROLES.index(role)
        uv = [i * 16 / len(ROLES) * 1.0, 0, (i + 1) * 16 / len(ROLES), 16]
        faces = {f: {"uv": uv, "texture": "#body"} for f in ("north", "south", "east", "west", "up", "down")}
        els.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces})
    # Namensfeld vorn (Sueden, +z): flache Platte knapp vor dem Schaft, zwischen den Pfeilerkanten
    pz = 8 + (9 if not big else 12) / 2
    els.append({"from": [8 - panel_w / 2, py0, pz], "to": [8 + panel_w / 2, py1, pz + 0.02],
                "faces": {"south": {"uv": [0, 0, 16, round(16 * (py1 - py0) / panel_w, 3)], "texture": "#name"}}})
    return {"textures": {"body": f"{NS}:block/sockel/{tag}", "name": f"{NS}:block/sockel/name/{kind}_{slot}{'_lit' if lit else ''}",
                         "particle": f"{NS}:block/sockel/{tag}"},
            "elements": els,
            "display": {"fixed": {"scale": [1, 1, 1]}, "head": {"scale": [1, 1, 1]}}}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=1)


def build():
    n = 0
    for kind in ("himmel", "hoelle"):
        for lit in (False, True):
            p = os.path.join(ASSETS, "textures", "block", "sockel", f"{kind}{'_lit' if lit else ''}.png")
            os.makedirs(os.path.dirname(p), exist_ok=True)
            Image.fromarray(body_texture(kind, lit), "RGBA").save(p)
            for slot in range(7):
                _, pw, (py0, py1) = geometry(slot == 6)
                tp = os.path.join(ASSETS, "textures", "block", "sockel", "name", f"{kind}_{slot}{'_lit' if lit else ''}.png")
                os.makedirs(os.path.dirname(tp), exist_ok=True)
                Image.fromarray(name_texture(kind, NAMES[kind][slot], lit, pw, py1 - py0), "RGBA").save(tp)
                mid = f"sockel/{kind}_{slot}{'_lit' if lit else ''}"
                write_json(os.path.join(ASSETS, "models", mid + ".json"), model(kind, slot, lit))
                write_json(os.path.join(ASSETS, "items", mid + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
                n += 1
            # 0.91: Boss-Statuen (Ophaniel im Himmel-Stil, Satan im Hoellen-Stil)
            slot, name = BOSS[kind]
            _, pw, (py0, py1) = geometry(True)
            tp = os.path.join(ASSETS, "textures", "block", "sockel", "name", f"{kind}_{slot}{'_lit' if lit else ''}.png")
            Image.fromarray(name_texture(kind, name, lit, pw, py1 - py0), "RGBA").save(tp)
            mid = f"sockel/{kind}_{slot}{'_lit' if lit else ''}"
            write_json(os.path.join(ASSETS, "models", mid + ".json"), model(kind, slot, lit))
            write_json(os.path.join(ASSETS, "items", mid + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
            n += 1
    print("Sockel-Modelle:", n)


if __name__ == "__main__":
    build()
