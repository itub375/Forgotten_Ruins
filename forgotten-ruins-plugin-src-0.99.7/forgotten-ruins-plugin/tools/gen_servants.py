"""Paket G (D9/D10): eigene Figuren fuer die Diener, getrennt von den Statuen.

Die Statuen (Kirchen, Altaere, Kathedralen) behalten ihre Modelle und Texturen aus gen_models.py unveraendert.
Die Diener bekommen hier eigene, lebendige Figuren:
  diener_engel  v0 Lichtengel   (Lichtbaelle, Salve)        helle Haut, blondes Haar, weisses Kleid, Fuesse sichtbar
                v1 Wellenengel  (Druckwelle, Sturz, Sog)    braune Haut, schwarzes Haar, Tunika bis zum Knie, Sandalen
                v2 Schwertengel (Schwert, Stoss)            gebraeunte Haut, rotbraunes Haar, Ruestung, Beinschienen,
                                                            Schwert einhaendig in der rechten Hand (D10)
  diener_teufel v0 Bockteufel   braunes Fell, graue Hoerner (Form wie die Statue)
                v1 Wasserspeier schiefergraue Haut, knochenfarbene Hoerner
                v2 Gefallener   fahle Haut, schwarze Hoerner, blutrote Fluegel und Fetzen

Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24, Vorderseite = -z.
"""
import math
import numpy as np

import gen_models as gm
from gen_models import Part, solve_forearm


def _wings(v, rot_y, rot_z, big=True):
    for side, sx in (("right", -1), ("left", 1)):
        wing = v.child(Part(f"{side}_wing", pivot=(sx * 2.5, -3, 3), rot=(0.12, sx * rot_y, sx * rot_z), style="wing"))
        wing.box(-1, -15, 1, 2, 7, 7)
        wing.box(-1, -9, 0, 2, 12, 12)
        wing.box(-1, 3, 2, 2, 9, 10)
        wing.box(-1.5, -4, -0.5, 3, 6, 3, "wingbone")
        if big:
            wing.box(-1, 12, 4, 2, 6, 7)
            wing.box(-1, 18, 6, 2, 3, 4)


def _face(head, hair_long=False, hair_style="hair"):
    head.box(-4, -8, -4, 8, 8, 8, "lface")
    head.box(-4.5, -8.6, -4.5, 9, 2.5, 9, hair_style)          # Scheitel
    if hair_long:
        head.box(-4.5, -8.5, 0.5, 9, 13, 4, hair_style)          # langes Haar hinten
        head.box(-4.6, -7, -3, 1, 9, 4, hair_style)
        head.box(3.6, -7, -3, 1, 9, 4, hair_style)
    else:
        head.box(-4.5, -7, 1.5, 9, 6, 3, hair_style)
        head.box(-4.6, -7, -2, 1, 3, 4, hair_style)
        head.box(3.6, -7, -2, 1, 3, 4, hair_style)
    head.box(-1.5, 0, -1.5, 3, 2, 3, "skin")                  # Hals


# ====================================================================== ENGEL
def engel_licht(v):
    """v0: Lichtengel. Langes Kleid mit Schaerpe, nackte Fuesse darunter, Haende vor der Brust (Lichtbaelle)."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2, 12, 0), rot=(0.08, 0, 0), style="skin"))
        leg.box(-1.4, 0, -1.4, 2.8, 10, 2.8)
        leg.box(-1.5, 10, -2.8, 3, 1.5, 4.2, "skin")           # Fuss
    body = v.child(Part("body", style="robe"))
    body.box(-5, 7, -3.5, 10, 12, 7)                           # Rock
    body.box(-6, 16, -4, 12, 3, 8)                             # Saum, weit
    body.box(-4.5, -6, -2.5, 9, 13, 5)                         # Oberteil
    body.box(-5, 5, -3, 10, 2, 6, "sash")                      # Schaerpe
    body.box(-5.5, -6, -3, 11, 2, 6, "robe2")                  # Schulterkragen
    head = v.child(Part("head", pivot=(0, -6, 0), rot=(0.1, 0, 0), style="skin"))
    _face(head, hair_long=True)
    head.box(-4.8, -8.9, -4.8, 9.6, 1, 9.6, "gold")            # Stirnreif
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 5.8, -5, 0), rot=(-0.2, 0, -sx * 0.1), style="robe2"))
        arm.box(-1.5, -1, -1.5, 3, 7, 3)
        elbow, hands = (sx * 6.2, 1.2, -1.4), (sx * 1.2, 0.8, -5.5)
        rot, n = solve_forearm(elbow, hands)
        v.child(Part(f"{side}_forearm", pivot=elbow, rot=rot, style="skin")).box(-1.25, -0.5, -1.25, 2.5, int(round(n)) + 1, 2.5)
    hands = v.child(Part("hands", pivot=(0, 0.8, -5.5), rot=(-0.15, 0, 0), style="skin"))
    hands.box(-2, -4, -1, 2, 5, 2).box(0, -4, -1, 2, 5, 2)
    _wings(v, 0.75, 0.22)


def engel_welle(v):
    """v1: Wellenengel. Tunika bis zum Knie mit Guertel und Umhang, nackte Arme, Beine mit Sandalen."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2.2, 11, 0), rot=(0.05, 0, sx * 0.03), style="skin"))
        leg.box(-1.5, 0, -1.5, 3, 11, 3)
        leg.box(-1.8, 9, -1.8, 3.6, 1, 3.6, "leather")         # Riemen
        leg.box(-1.8, 11, -2.8, 3.6, 2, 4.6, "leather")        # Sandale
    body = v.child(Part("body", style="tunic"))
    body.box(-5, -6, -3, 10, 14, 6)                            # Tunika oben
    body.box(-5.5, 8, -3.5, 11, 7, 7)                          # Tunika unten, bis zum Knie
    body.box(-5.6, 6, -3.6, 11.2, 2, 7.2, "leather")           # Guertel
    body.box(-1, 6, -3.9, 2, 2, 1, "gold")                     # Schnalle
    body.box(-5, -6, 2.8, 10, 19, 1.5, "cape")                 # Umhang hinten
    head = v.child(Part("head", pivot=(0, -6, 0), rot=(0.05, 0, 0), style="skin"))
    _face(head, hair_long=False, hair_style="curls")
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 6, -5, 0), rot=(-0.15, 0, -sx * 0.12), style="skin"))
        arm.box(-1.5, -1, -1.5, 3, 7, 3)
        arm.box(-1.8, -1.5, -1.8, 3.6, 2.5, 3.6, "tunic")       # Aermelansatz
        fore = v.child(Part(f"{side}_forearm", pivot=(sx * 6.2, 1.5, -0.4), rot=(-0.35, 0, -sx * 0.05), style="skin"))
        fore.box(-1.25, -0.5, -1.25, 2.5, 6, 2.5)
        fore.box(-1.5, 2, -1.5, 3, 1, 3, "gold")               # Armreif
        fore.box(-1.3, 5.5, -1.6, 2.6, 2.5, 2.8, "skin")       # Hand
    _wings(v, 0.55, 0.15)


def engel_schwert(v):
    """v2: Schwertengel (D10). Ruestung, Lederstreifen, Beinschienen; Schwert einhaendig in der Rechten."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2.2, 11, 0), rot=(0.04, 0, sx * 0.03), style="skin"))
        leg.box(-1.5, 0, -1.5, 3, 11, 3)
        leg.box(-1.9, 4, -1.9, 3.8, 7, 3.8, "armor")           # Beinschiene
        leg.box(-1.9, 11, -2.9, 3.8, 2, 4.8, "leather")        # Stiefel
    body = v.child(Part("body", style="armor"))
    body.box(-5, -6, -3, 10, 11, 6)                            # Brustpanzer
    body.box(-5.5, 5, -3.5, 11, 2, 7, "gold")                  # Guertel
    body.box(-5.5, 7, -3.5, 11, 6, 7, "strips")                # Lederstreifen (Pteryges)
    body.box(-5, -6, 2.6, 10, 17, 1.5, "cape2")                # roter Umhang
    body.box(-7, -7, -3.5, 4, 3, 7, "armor")                   # Schulterstuecke
    body.box(3, -7, -3.5, 4, 3, 7, "armor")
    head = v.child(Part("head", pivot=(0, -6, 0), rot=(0.0, 0, 0), style="skin"))
    _face(head, hair_long=False)
    head.box(-4.5, -6, 1.5, 9, 9, 3, "hair")                   # Nackenhaar etwas laenger
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 6.3, -5, 0), rot=(-0.05 if sx > 0 else -0.25, 0, -sx * 0.1), style="skin"))
        arm.box(-1.5, -1, -1.5, 3, 7, 3)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 6, 0), rot=(-0.1 if sx > 0 else -0.55, 0, 0), style="skin"))
        fore.box(-1.25, -0.5, -1.25, 2.5, 6, 2.5)
        fore.box(-1.6, 0.5, -1.6, 3.2, 4, 3.2, "armor")         # Armschiene
        fore.box(-1.4, 5.5, -1.6, 2.8, 2.5, 3, "skin")          # Faust
        if sx < 0:
            # Schwert quer in der Faust, Klinge zeigt im Ruhestand nach vorn (D10: einhaendig, normal gehalten)
            sword = fore.child(Part("sword", pivot=(0, 6.8, 0), style="blade"))
            sword.box(-0.6, -0.6, -1.5, 1.2, 1.2, 4, "leather")  # Griff
            sword.box(-0.9, -0.9, 2.5, 1.8, 1.8, 1.2, "gold")    # Knauf
            sword.box(-2.6, -0.6, -2.5, 5.2, 1.2, 1, "gold")     # Parierstange
            sword.box(-0.6, -1.0, -15, 1.2, 2.0, 12.5)           # Klinge
    _wings(v, 0.95, 0.35)


# ====================================================================== TEUFEL (Form wie die Statuen, eigene Farben)
VARIANTS = {
    "diener_engel": [engel_licht, engel_welle, engel_schwert],
    "diener_teufel": [gm.teufel_bock, gm.teufel_wasserspeier, gm.teufel_gefallen],
}

# Farben je Variante: (Grundton je Stil)
PAL = {
    "diener_engel": [
        {"skin": (238, 204, 178), "lface": (240, 206, 180), "hair": (226, 186, 84), "robe": (238, 236, 228), "robe2": (226, 224, 216),
         "sash": (214, 168, 58), "gold": (222, 178, 58), "wing": (246, 244, 238), "wingbone": (236, 232, 222),
         "eye": (70, 120, 200), "lip": (196, 120, 110)},
        {"skin": (150, 100, 66), "lface": (152, 102, 68), "curls": (36, 28, 24), "hair": (36, 28, 24), "tunic": (168, 198, 226),
         "leather": (120, 82, 48), "gold": (222, 178, 58), "cape": (232, 232, 236), "wing": (240, 238, 232),
         "wingbone": (228, 224, 214), "eye": (80, 52, 30), "lip": (120, 70, 56)},
        {"skin": (214, 164, 126), "lface": (216, 166, 128), "hair": (152, 70, 34), "armor": (192, 198, 206), "gold": (218, 174, 56),
         "strips": (112, 76, 46), "leather": (98, 66, 40), "cape2": (150, 34, 36), "blade": (222, 228, 236), "wing": (234, 230, 220),
         "wingbone": (220, 214, 200), "eye": (70, 110, 70), "lip": (176, 104, 90)},
    ],
    "diener_teufel": [
        # v0 Bockteufel: braunes Fell, graue Hoerner (Roadmap D9)
        {"stone": (126, 58, 44), "fur": (108, 72, 42), "goat": (112, 76, 46), "gface": (112, 76, 46), "snout": (84, 56, 36),
         "horn": (150, 150, 152), "hoof": (40, 34, 30), "claw": (58, 50, 46), "rib": (110, 50, 38), "skin": (126, 58, 44),
         "membrane": (90, 40, 34), "cloth": (60, 40, 30), "face2": (112, 76, 46), "dark": (30, 22, 18), "eye": (255, 170, 40)},
        # v1 Wasserspeier: schiefergraue, leicht blaue Haut
        {"stone": (78, 94, 104), "skin": (78, 94, 104), "gface": (84, 100, 110), "goat": (84, 100, 110), "snout": (62, 76, 84),
         "horn": (198, 188, 160), "hoof": (40, 46, 50), "claw": (210, 200, 172), "rib": (68, 82, 92), "membrane": (50, 66, 76),
         "fur": (60, 72, 80), "cloth": (44, 52, 58), "face2": (84, 100, 110), "dark": (22, 26, 30), "eye": (255, 150, 30)},
        # v2 Gefallener: fahle Haut, schwarze Hoerner, blutrote Fluegel und Fetzen
        {"stone": (156, 136, 146), "skin": (156, 136, 146), "face2": (164, 144, 152), "gface": (164, 144, 152), "goat": (164, 144, 152),
         "snout": (130, 110, 120), "horn": (34, 30, 34), "hoof": (30, 26, 30), "claw": (40, 34, 38), "rib": (140, 120, 130),
         "membrane": (116, 24, 26), "cloth": (84, 18, 26), "fur": (70, 60, 66), "dark": (40, 20, 26), "eye": (255, 40, 30)},
    ],
}


def build(kind):
    root = Part("root")
    root.tex = gm.tex_size(kind)
    for i, fn in enumerate(VARIANTS[kind]):
        fn(root.child(Part(f"v{i}")))
    return root


def paint(img, kind, root, seed):
    """Lebendige Fassung: Farben statt Stein, kaum Rauschen, Gesichter mit Augen, Brauen und Mund."""
    rng = np.random.default_rng(seed)
    for vi, var in enumerate(root.children):
        pal = PAL[kind][vi]
        for part, b in gm.boxes_of(var):
            style = b["style"]
            base = np.array(pal.get(style, pal.get("skin", pal.get("stone"))), float)
            for fname, (u, v, fw, fh) in gm.face_rects(b).items():
                if fw <= 0 or fh <= 0: continue
                px = base + rng.normal(0, 3.0, (fh, fw, 1)) + rng.normal(0, 1.5, (fh, fw, 3))
                yy, xx = np.mgrid[0:fh, 0:fw]
                if fname == "top": px += 8
                if fname == "bottom": px -= 12
                if style in ("robe", "robe2", "tunic", "cape", "cape2") and fname in ("front", "back", "east", "west"):
                    px[(xx % 3 == 0)] -= 12                                    # Falten
                    px[yy >= fh - 1] -= 10
                if style in ("robe", "tunic") and fname in ("front", "back", "east", "west"):
                    hem = yy >= fh - 1
                    px[hem] = np.array(pal.get("gold", base)) + rng.normal(0, 4, (hem.sum(), 3))
                if style == "strips" and fname in ("front", "back", "east", "west"):
                    px[(xx % 2 == 0)] -= 18
                    px[yy == fh - 1] -= 20
                if style == "wing":
                    px[(yy % 3 == 2)] -= 14
                    px[(xx % 4 == 3) & (yy % 3 != 2)] -= 6
                    if fname in ("front", "back"):
                        px[yy >= fh - 2] -= 18                                 # dunklere Federspitzen
                if style in ("hair",):
                    px[(xx % 2 == 0)] -= 16
                if style in ("feather",):
                    px[(yy % 3 == 2)] -= 14
                if style in ("strips", "tassel") and fname in ("front", "back", "east", "west"):
                    px[(xx % 2 == 0)] -= 16
                if style in ("staff", "trident", "club"):
                    px[(yy % 5 == 0)] -= 12
                if style == "iron":
                    px[(yy % 4 == 0)] += 12
                if style == "curls":
                    px[((xx // 2 + yy) % 2 == 0)] -= 14
                if style == "fur":
                    px[((xx + yy // 2) % 3 == 0)] -= 16
                if style == "horn":
                    px[(yy % 2 == 0)] += 14
                if style == "membrane":
                    px[((xx + yy) % 4 == 0)] -= 12
                if style == "armor":
                    px[(yy % 4 == 0)] += 16
                    px[(yy == fh - 1)] = np.array(pal.get("gold", base))
                if style == "blade":
                    px[:, fw // 2:fw // 2 + 1] += 14
                if style == "rib" and fname == "front":
                    px[(yy % 2 == 0)] -= 14
                if style == "lface" and fname == "front" and fw >= 8 and fh >= 8:
                    hair = np.array(pal.get("hair", pal.get("curls")))
                    px[2, 1:3] = hair; px[2, 5:7] = hair                       # Brauen
                    px[3, 1:3] = (245, 245, 240); px[3, 5:7] = (245, 245, 240)  # Augenweiss
                    px[3, 2] = pal["eye"]; px[3, 5] = pal["eye"]               # Iris (innen)
                    px[5, 3:5] = base - 22                                      # Nase
                    px[6, 2:6] = pal["lip"]                                     # Mund
                    px[5, 1] = px[5, 1] * 0.6 + np.array((230, 140, 130)) * 0.4  # Wangen
                    px[5, 6] = px[5, 6] * 0.6 + np.array((230, 140, 130)) * 0.4
                if style in ("goat", "gface") and fname == "front":
                    for (ey, ex, ew, _) in gm.eye_layout(style, b["s"][0]):
                        px[ey, ex:ex + ew] = pal["eye"]
                        px[ey - 1, ex:ex + ew] = pal["dark"]
                if style == "goat" and fname in ("east", "west"):
                    px[3, 1:3] = pal["eye"]
                if style == "face2" and fname == "front" and fh >= 6:
                    for (ey, ex, ew, _) in gm.eye_layout("face2", b["s"][0]):
                        px[ey - 1, ex:ex + 2] = pal["dark"]; px[ey, ex:ex + ew] = pal["eye"]
                    mc = int(math.floor(b["s"][0] + 1e-6)) // 2
                    px[5, mc - 1:mc + 1] = pal["dark"]
                if style == "snout" and fname == "front":
                    px[1:3, 1] = pal["dark"]; px[1:3, -2] = pal["dark"]
                if kind == "diener_teufel" and style in ("skin", "stone", "rib") and vi != 0:
                    for _ in range(fw * fh // 180):                            # wenige glimmende Adern
                        cx, cy = rng.integers(0, fw), rng.integers(0, fh)
                        for _ in range(rng.integers(2, 5)):
                            if 0 <= cy < fh and 0 <= cx < fw:
                                px[cy, cx] = np.array((190, 60, 20)) + rng.normal(0, 8, 3)
                            cx += rng.integers(-1, 2); cy += 1
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255


# ====================================================================== Haltungen
# 0 bereit, 1 Schritt A, 2 Schritt B, 3 Ausholen, 4 Zuschlagen (wie bei den Statuen-Dienern bisher)
# 5 Spezial A, 6 Spezial B (Paket G): je Figur und Variante eigene Bedeutung, siehe ServantPoses im Plugin
LIVING_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen", "spezial_a", "spezial_b"]
SPECIAL_NAMES = {
    "diener_engel": [("Salve", "Ausholen"), ("Sog", "Sturzflug"), ("Stoß", "Stoß ausholen")],
    "diener_teufel": [("Sprung ducken", "Sprung in der Luft"), ("Vulkan", "Vulkan"), ("Feueratem", "Luft holen")],
}


def _sides(fn):
    return [op for sx, side in ((-1, "right"), (1, "left")) for op in fn(sx, side)]


def engel_living(variant, pose, names, feet):
    if variant >= 3:
        return new_living("engel", variant, pose, names, feet)
    lean = lambda a: [(sorted(names), feet, (a, 0, 0))]
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))]
    wings = lambda ry, rz: _sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])
    legs = lambda a, b=None: [(["right_leg"], "@right_leg", (a, 0, 0)), (["left_leg"], "@left_leg", (a if b is None else b, 0, 0))]
    if variant in (0, 1):
        both = (["right_arm", "right_forearm", "left_arm", "left_forearm"] + (["hands"] if variant == 0 else []))
        fore = ["right_forearm", "left_forearm"] + (["hands"] if variant == 0 else [])
        arms = lambda rx: [(both, "@right_arm", (rx, 0, 0))]
        forearms = lambda rx: [(fore, "@right_forearm", (rx, 0, 0))]
        spread = lambda rz: _sides(lambda sx, s: [([f"{s}_arm", f"{s}_forearm"], f"@{s}_arm", (0, 0, -sx * rz))])
        base = arms(-0.2)
        if pose == 0:
            return head(-0.15) + base + wings(0.25, 0.1) + legs(0.15)
        if pose in (1, 2):
            up = pose == 1
            return lean(0.1) + head(-0.2) + base + wings(0.55 if up else 0.05, 0.35 if up else -0.05) \
                + legs(0.25 if up else 0.1, 0.1 if up else 0.25)
        if variant == 0:
            if pose == 3:   # Lichtball: Haende zum Himmel
                return head(-0.5) + arms(-2.55) + forearms(0.35) + wings(0.6, 0.35) + legs(0.2)
            if pose == 4:   # ... nach vorn stossen
                return lean(0.1) + head(-0.1) + arms(-1.45) + forearms(0.75) + wings(0.45, 0.2) + legs(0.2)
            if pose == 5:   # Salve: Arme gestreckt nach vorn, Fluegel weit
                return lean(0.06) + head(-0.05) + arms(-1.55) + forearms(0.45) + wings(0.85, 0.45) + legs(0.3)
            return head(-0.5) + arms(-2.55) + forearms(0.35) + wings(0.6, 0.35) + legs(0.2)
        # variant 1
        if pose == 3:       # Druckwelle: Arme weit hoch
            return head(-0.55) + arms(-2.75) + forearms(0.1) + wings(0.9, 0.45) + legs(0.1)
        if pose == 4:       # ... auf den Boden schlagen
            return lean(0.2) + head(0.45) + arms(-0.2) + forearms(-0.2) + wings(1.0, 0.5) + legs(0.35)
        if pose == 5:       # Sog: beide Arme gerade nach vorn, Handflaechen zum Ziel
            return lean(-0.08) + head(-0.1) + arms(-1.55) + forearms(0.0) + spread(-0.15) + wings(0.95, 0.55) + legs(0.15)
        # Sturzflug: Fluegel hoch, Arme hoch, Beine nach hinten
        return lean(0.15) + head(-0.4) + arms(-2.9) + forearms(0.1) + wings(1.15, 0.65) + legs(0.55)
    # variant 2: Schwert in der Rechten (D10)
    ra = lambda rx, ry=0, rz=0: [(["right_arm"], "@right_arm", (rx, ry, rz))]
    rf = lambda rx, ry=0, rz=0: [(["right_forearm"], "@right_forearm", (rx, ry, rz))]
    la = lambda rx, rz=0: [(["left_arm"], "@left_arm", (rx, 0, rz))]
    if pose == 0:
        return head(-0.1) + wings(0.2, 0.1) + legs(0.12)
    if pose in (1, 2):
        up = pose == 1
        return lean(0.1) + head(-0.15) + ra(0.25 if up else -0.1) + la(-0.25 if up else 0.2) \
            + wings(0.5 if up else 0.05, 0.3 if up else -0.05) + legs(0.25 if up else 0.08, 0.08 if up else 0.25)
    if pose == 3:           # Ausholen: Schwertarm hoch hinter die Schulter
        return head(-0.2) + ra(-2.7, 0, 0.35) + rf(-0.9) + la(-0.6, 0.3) + wings(0.55, 0.3) + legs(0.15)
    if pose == 4:           # Schlag: quer nach vorn unten
        return lean(0.12) + head(0.1) + ra(-0.45, -0.3, 0.3) + rf(1.65) + la(0.35, 0.15) + wings(0.7, 0.35) + legs(0.25)
    if pose == 5:           # Stoss: Arm gestreckt, Klinge voraus
        return lean(0.22) + head(-0.05) + ra(-1.05, -0.3, 0) + rf(1.65) + la(0.55, 0.2) + wings(-0.15, -0.1) + legs(0.6)
    # Stoss ausholen: Schwertarm zurueckgezogen, Klinge nach vorn gerichtet
    return lean(-0.05) + head(-0.15) + ra(1.5, 0, 0) + rf(-0.9) + la(-0.5, 0.2) + wings(0.6, 0.3) + legs(0.15)


def teufel_living(variant, pose, names, feet, base_fn):
    """0-4 wie bisher (gen_pack.teufel_living), dazu zwei Sonderhaltungen."""
    if variant >= 3:
        return new_living("teufel", variant, pose, names, feet)
    if pose < 5:
        return base_fn(variant, pose, names)
    has_wings = "left_wing" in names
    wings = (lambda ry, rz: _sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])) \
        if has_wings else (lambda ry, rz: [])
    legs = lambda a: [(["right_leg"], "@right_leg", (-a, 0, 0)), (["left_leg"], "@left_leg", (-a, 0, 0))] \
        if variant != 1 else []
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))]
    body = lambda rx: [(["body"], "@body", (rx, 0, 0))]
    claws = lambda rx, rz=0.15: _sides(lambda sx, s: [([f"{s}_arm"], f"@{s}_arm", (rx, 0, -sx * rz))])
    lean = lambda a: [(sorted(names), feet, (a, 0, 0))]
    if variant == 0:
        if pose == 5:       # zum Sprung geduckt
            return body(0.6) + head(-0.6) + legs(-0.6) + claws(0.5) + wings(0.1, 0.05)
        return body(-0.2) + head(-0.4) + legs(0.7) + claws(-2.5, 0.35) + wings(0.6, 0.4)   # in der Luft, Klauen hoch
    if variant == 1:
        if pose == 5:       # Vulkan: Kopf in den Nacken, Arme und Fluegel weit
            return head(-0.8) + claws(-2.4, 0.5) + wings(1.0, 0.8)
        return lean(0.15) + head(0.25) + claws(0.55) + wings(0.9, 0.75)
    if pose == 5:           # Feueratem: Kopf vorgereckt, Arme zurueck
        return body(0.3) + head(0.35) + claws(0.7, 0.3) + wings(0.5, 0.3) + legs(0.15)
    return body(-0.4) + head(-0.75) + claws(-0.6, 0.3) + wings(0.85, 0.5)     # Luft holen


EYE_COLOR = {"diener_engel": (240, 248, 255), "diener_teufel": (255, 150, 40)}


# ====================================================================== Phase 2: Figuren V3–V5 (Statuen und Diener)
# Haltungen fuer Statue (lebendig) und Diener: 0 bereit, 1/2 Schweben bzw. Schritt, 3 Ausholen, 4 Zuschlagen,
# 5/6 Sonderhaltungen (Phase 4: Engel V3 Schild, V4 Heil-/Schadens-Lied, V5 Wirbel; Teufel V3 Sturz, V4 Keulenwurf,
# V5 Schweben mit Trank).
NEW_SPECIAL_NAMES = {
    "engel": [("Schild", "Teleport"), ("Heil-Lied", "Schadens-Lied"), ("Wirbel A", "Wirbel B")],
    "teufel": [("Sturz anfliegen", "Sturz"), ("Wurf ausholen", "Keulenwurf"), ("Schweben auf", "Schweben ab")],
}
SPECIAL_NAMES["diener_engel"] = SPECIAL_NAMES["diener_engel"] + NEW_SPECIAL_NAMES["engel"]
SPECIAL_NAMES["diener_teufel"] = SPECIAL_NAMES["diener_teufel"] + NEW_SPECIAL_NAMES["teufel"]


WHIRL_SQUARE = -0.25
WHIRL_TWIST = 0.0     # Drehung der Hellebarde um den eigenen Schaft im Wirbel (Klinge nach vorn)


def new_living(side, variant, pose, names, feet):
    """Lebendige Haltungen der Figuren V3–V5. side: "engel" oder "teufel"."""
    lean = lambda a: [(sorted(names), feet, (a, 0, 0))]
    turn = lambda a: [(sorted(names), feet, (0, a, 0))]
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))] if "head" in names else []
    wings = lambda ry, rz: _sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))]) \
        if "left_wing" in names else []
    if side == "engel":
        R = lambda rx, ry=0, rz=0: [(["right_arm", "right_forearm"], "@right_arm", (rx, ry, rz))]
        L = lambda rx, ry=0, rz=0: [(["left_arm", "left_forearm"], "@left_arm", (rx, ry, rz))]
        flap = lambda up: lean(0.1) + wings(0.6 if up else 0.05, 0.35 if up else -0.05)
        if variant == 3:                       # Stab
            if pose == 0: return head(-0.15) + R(-0.15) + wings(0.25, 0.1)
            if pose in (1, 2): return flap(pose == 1) + head(-0.2) + R(-0.15)
            if pose == 3: return head(-0.4) + R(-1.2) + L(-0.8) + wings(0.6, 0.35)
            if pose == 4: return lean(0.15) + R(-0.5) + L(0.3) + wings(0.45, 0.2)
            if pose == 5: return head(-0.2) + R(-1.0) + L(-0.9) + wings(0.8, 0.45)
            return head(-0.6) + R(-2.2) + L(-2.0) + wings(1.0, 0.55)
        if variant == 4:                       # Fanfare: Arme, Haende und Fanfare drehen mit dem Kopf
            G = lambda a: head(a) + [(["right_arm", "right_forearm", "left_arm", "left_forearm", "hands", "trumpet"],
                                      "@head", (a, 0, 0))]
            if pose == 0: return G(0.0) + wings(0.3, 0.15)
            if pose in (1, 2): return flap(pose == 1)
            if pose == 3: return lean(-0.1) + G(-0.15) + wings(0.6, 0.35)
            if pose == 4: return lean(0.12) + G(0.15) + wings(0.9, 0.5)
            if pose == 5: return G(-0.45) + wings(1.0, 0.6)
            return lean(0.15) + G(0.35) + wings(0.5, 0.25)
        # variant 5: Hellebarde (0.29.2). Die Hellebarde dreht im Handgelenk (H) und gleitet auf Wunsch entlang
        # ihres Schafts (grip), damit beide Haende am Schaftende liegen. Winkel um x: positiv = Klinge nach vorn.
        def H(rx, ry=0.0, rz=0.0, grip=0.0):
            ops = [(["halberd"], "@halberd", (rx, ry, rz))]
            if grip:
                d = gm.rotm(rx, ry, rz) @ np.array([0.0, -grip, 0.0])    # entlang des gedrehten Schafts nach "oben"
                ops.append((["halberd"], "+", tuple(float(c) for c in d)))
            return ops
        both = lambda rx, rz: R(rx, 0, -rz) + L(rx, 0, rz)              # beide Arme, Haende zur Mitte
        if pose == 0: return R(-0.2) + wings(0.3, 0.15)
        if pose in (1, 2): return flap(pose == 1) + R(-0.2)
        if pose == 3:                          # weit ausholen: am Schaftende gepackt, Klinge tief hinter dem Ruecken
            return H(1.0, grip=22.5) + lean(-0.22) + head(-0.35) + both(-2.95, 0.35) + wings(0.8, 0.45)
        if pose == 4:                          # Niederschlag: Klinge vor ihm auf dem Boden
            return H(2.75, grip=22.5) + lean(0.32) + head(0.35) + both(-0.85, 0.4) + wings(0.95, 0.5)
        # Wirbel: Schaft waagerecht quer vor dem Bauch, beide Haende in der Mitte, Klinge nach vorn gedreht
        SQ = [(["halberd"], "@halberd", (0, WHIRL_SQUARE, 0))]        # Schaft genau quer ausrichten
        if pose == 5:
            return H(0, WHIRL_TWIST, 1.5708 + 0.45, grip=22.5) + lean(-0.05) + both(-0.55, 0.45) + SQ + wings(0.75, 0.4)
        return H(0, WHIRL_TWIST, 1.5708 + 0.45, grip=22.5) + lean(-0.05) + both(-0.65, 0.45) + SQ + wings(0.5, 0.25)
    # Teufel
    arm = lambda s, rx, ry=0, rz=0: [([f"{s}_arm"], f"@{s}_arm", (rx, ry, rz))] if f"{s}_arm" in names else []
    body = lambda rx: [(["body"], "@body", (rx, 0, 0))]
    legs = lambda a: [(["right_leg"], "@right_leg", (-a, 0, 0)), (["left_leg"], "@left_leg", (a, 0, 0))]
    if pose == 0:
        return head(-0.2) + arm("left", -0.3) + wings(0.2, 0.1)
    if pose in (1, 2) and variant != 3:                 # Focalor fliegt, siehe unten
        a = 0.5 if pose == 1 else -0.5
        return body(0.1) + head(-0.2) + legs(a) + arm("left", -a * 0.8) + arm("right", a * 0.3) + wings(0.25, 0.1)
    if variant == 3:                           # Dreizack
        # 0.29.1: Spitzen voraus. Winkel des Dreizacks = Armwinkel + Handgelenk T (positiv = Spitzen nach vorn).
        T = lambda rx: [(["trident"], "@trident", (rx, 0, 0))]
        tilt = lambda a: [(sorted(names), "@body", (a, 0, 0))]       # um die Huefte kippen, nicht um die Fuesse
        if pose == 3: return body(-0.1) + head(-0.3) + arm("right", -2.6, 0, 0.2) + wings(0.5, 0.3)
        if pose == 4: return body(0.35) + head(0.1) + legs(-0.3) + arm("right", -1.2) + wings(0.3, 0.1)
        if pose in (1, 2):                     # 0.29.2: Fliegen (Focalor laeuft nie): Dreizack vorn, Fluegel schlagen
            up = pose == 1
            return tilt(0.35) + head(-0.4) + legs(0.35) + arm("right", -1.1) + T(2.7) \
                + wings(1.0 if up else 0.15, 0.65 if up else -0.05)
        if pose == 5:                          # Sturz anfliegen: vorgebeugt, Dreizack schraeg nach vorn unten
            return tilt(0.6) + head(-0.5) + legs(0.5) + arm("right", -1.3) + T(2.9) + wings(1.0, 0.65)
        # Sturz: waagerecht wie ein Pfeil, Arm und Dreizack weit voraus, Fluegel angelegt
        return tilt(1.5) + head(-1.1) + legs(0.4) + arm("right", -3.0) + T(3.14) + arm("left", 0.3) + wings(0.15, -0.05)
    if variant == 4:                           # Keule
        if pose == 3: return body(-0.15) + head(-0.3) + arm("right", -2.2, 0, -0.3) + arm("left", -0.4)
        if pose == 4: return body(0.45) + head(0.15) + legs(-0.3) + arm("right", -1.1) + arm("left", 0.3)
        if pose == 5: return body(-0.2) + head(-0.3) + arm("right", 1.0) + arm("left", -0.8)
        return body(0.3) + head(0.0) + legs(-0.3) + arm("right", -1.8) + arm("left", 0.4)
    # variant 5: Trank
    if pose == 3: return body(-0.15) + head(-0.25) + arm("right", 0.6) + wings(0.5, 0.3)
    if pose == 4: return body(0.3) + head(0.05) + arm("right", -1.0) + wings(0.6, 0.3)
    if pose == 5: return lean(0.1) + legs(-0.5) + wings(0.8, 0.6)
    return lean(0.1) + legs(-0.5) + wings(-0.1, -0.1)


def _restyle(part, mapping, skin_parts):
    for b in part.boxes:
        st = b["style"]
        if st == "stone":
            b["style"] = "skin" if any(k in part.name for k in skin_parts) else "trim"
        else:
            b["style"] = mapping.get(st, st)
    for c in part.children:
        _restyle(c, mapping, skin_parts)


def living_engel(fn):
    """Diener-Fassung einer Engelsstatue: gleiche Form, lebendige Farben, Gesicht mit Augen."""
    def build(v):
        fn(v)
        for c in v.children:
            _restyle(c, {"face": "lface", "hood": "cape"}, ("head", "hand", "forearm", "staff", "halberd"))
    build.__doc__, build.__name__ = fn.__doc__, fn.__name__
    return build


VARIANTS["diener_engel"] += [living_engel(f) for f in gm.VARIANTS["engel"][3:]]
VARIANTS["diener_teufel"] += list(gm.VARIANTS["teufel"][3:])

PAL["diener_engel"] += [
    # v3 Raphael: warme Haut, braunes Haar, helles Gewand, gruener Reisemantel, Holzstab mit Goldkugel
    {"skin": (226, 184, 150), "lface": (228, 186, 152), "hair": (112, 74, 42), "robe": (232, 226, 206), "cape": (78, 118, 70),
     "trim": (150, 112, 70), "staff": (128, 90, 54), "orb": (222, 178, 58), "wing": (244, 242, 236), "wingbone": (232, 228, 218),
     "eye": (80, 110, 70), "lip": (190, 118, 104)},
    # v4 Gabriel: helle Haut, goldene Locken, weiss-blaues Gewand, goldene Fanfare, Fahne
    {"skin": (242, 214, 190), "lface": (244, 216, 192), "curls": (232, 194, 104), "hair": (232, 194, 104), "robe": (214, 228, 244),
     "trim": (222, 178, 58), "blade": (226, 182, 64), "wing": (248, 246, 240), "wingbone": (236, 232, 222),
     "eye": (70, 120, 200), "lip": (200, 124, 116)},
    # v5 Camael: gebraeunte Haut, schwarzes Haar, Stahl mit roten Lederstreifen und Quaste
    {"skin": (198, 150, 112), "lface": (200, 152, 114), "hair": (40, 32, 30), "robe": (150, 40, 38), "armor": (184, 188, 196),
     "strips": (128, 36, 34), "trim": (216, 170, 56), "staff": (104, 72, 44), "blade": (220, 226, 234), "tassel": (176, 32, 30),
     "cape": (140, 30, 32), "wing": (236, 232, 222), "wingbone": (222, 216, 202), "eye": (90, 60, 40), "lip": (170, 100, 86)},
]
PAL["diener_teufel"] += [
    # v3 Focalor: tuerkisgruene Haut, braune Greifenfedern, Bronze-Dreizack, Tangbart
    {"skin": (58, 112, 112), "stone": (58, 112, 112), "face2": (64, 120, 118), "rib": (48, 98, 98), "fur": (52, 92, 58),
     "horn": (204, 196, 170), "hornr": (204, 196, 170), "hoof": (30, 40, 40), "claw": (210, 200, 170), "membrane": (40, 86, 92),
     "cloth": (40, 62, 70), "feather": (110, 82, 56), "trident": (182, 142, 72), "dark": (18, 30, 30), "eye": (255, 210, 60)},
    # v4 Morax: rotbraune Haut, dunkles Fell, Elfenbeinhoerner, Eisenkeule mit Beschlaegen
    {"skin": (142, 72, 52), "stone": (142, 72, 52), "goat": (120, 66, 48), "snout": (96, 52, 40), "rib": (126, 62, 46),
     "fur": (70, 46, 34), "horn": (220, 208, 180), "hoof": (36, 28, 24), "claw": (52, 40, 34), "cloth": (82, 56, 40),
     "iron": (84, 86, 92), "stud": (150, 150, 156), "club": (92, 64, 44), "dark": (30, 20, 16), "eye": (255, 90, 30)},
    # v5 Malphas: blauschwarze Haut, schwarze Federn, gelblicher Schnabel, violette Traenke
    {"skin": (44, 46, 62), "stone": (44, 46, 62), "gface": (50, 52, 70), "rib": (38, 40, 54), "feather": (28, 28, 38),
     "horn": (176, 156, 86), "claw": (40, 40, 48), "membrane": (60, 40, 70), "cloth": (70, 52, 40),
     "potion": (128, 62, 160), "dark": (14, 14, 20), "eye": (255, 60, 40)},
]


def _engel_living_new(variant, pose, names, feet):
    return new_living("engel", variant, pose, names, feet)

