"""Erzeugt aus den Statuen-Modellen (gen_models.py) das Server-Ressourcenpaket und die Posen-Daten fuer das Plugin.

Aufruf:  python tools/gen_pack.py            (aus dem Projektordner)
         python tools/gen_pack.py --preview  (zusaetzlich Vorschaubilder aller Posen nach docs/)

Ergebnis:
  resourcepack/assets/forgotten_ruins/...   Item-Modelle (ein Modell pro Koerperteil), Texturen, Blinzel-Schrift
  src/main/resources/statues.json            pro Figur, Variante und Pose: eine 4x4-Matrix pro Teil

Jedes Koerperteil wird im Spiel ein eigenes Item-Display. Die Matrix bildet den Modellraum des Items
(Blockeinheiten, zentriert) auf die Welt ab (Fuesse der Statue = Ursprung, Blick nach +z bei Gierwinkel 0).
Das Plugin rechnet nur noch die Drehung um die Hochachse davor.

Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24, Vorderseite = -z.
"""
import json, math, os, shutil, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RP = os.path.join(ROOT, "resourcepack")
NS = "forgotten_ruins"
ASSETS = os.path.join(RP, "assets", NS)
PACK_FORMAT = (97, 1)          # Minecraft 26.3 (Ressourcenpaket)

# ====================================================================== Matrizen
def rot(rx, ry, rz):
    m = np.eye(4); m[:3, :3] = gm.rotm(rx, ry, rz); return m

def trans(x, y, z):
    m = np.eye(4); m[:3, 3] = (x, y, z); return m

def scale(s):
    m = np.eye(4); m[0, 0] = m[1, 1] = m[2, 2] = s; return m

# Entitaetsraum (Pixel) -> Welt (Bloecke): wie LivingEntityRenderer (scale -1,-1,1 und 1.501 nach oben)
ENTITY_TO_WORLD = np.array([[-1 / 16, 0, 0, 0], [0, -1 / 16, 0, 1.501], [0, 0, 1 / 16, 0], [0, 0, 0, 1]])

def walk(part, parent_m, out, parent_name=None):
    m = parent_m @ trans(*part.pivot) @ rot(*part.rot)
    out.append({"part": part, "m": m, "parent": parent_name})
    for c in part.children:
        walk(c, m, out, part.name)
    return out

def descendants(entries, name):
    """Name des Teils und aller Nachfahren."""
    names, changed = {name}, True
    while changed:
        changed = False
        for e in entries:
            if e["parent"] in names and e["part"].name not in names:
                names.add(e["part"].name); changed = True
    return names

# ====================================================================== Posen
# Eine Pose ist eine Folge von Drehungen im Raum der Figur. Jede Drehung wirkt um den aktuellen Drehpunkt
# eines Teils ("@teil") und bewegt die genannten Teile samt Nachfahren.
# Vorzeichen (y nach unten, Gesicht nach -z): rx > 0 neigt Kopf/Oberkoerper nach vorn, rx < 0 hebt Arme nach vorn.
# ry dreht um die Hochachse, rz kippt seitlich. Bei Seitenpaaren steht S fuer -1 (rechts) bzw. +1 (links).

def sides(fn):
    return [op for sx, side in ((-1, "right"), (1, "left")) for op in fn(sx, side)]

ENGEL_ARMS = {   # Arm-Kette pro Seite, gemeinsame Teile (Haende, Schwert) bewegen sich mit beiden Armen
    0: ({"right": ["right_arm", "right_forearm"], "left": ["left_arm", "left_forearm"]}, ["hands"], True),
    1: ({"right": ["right_arm"], "left": ["left_arm"]}, ["sleeves"], False),
    2: ({"right": ["right_arm", "right_forearm"], "left": ["left_arm", "left_forearm"]}, ["sword"], True),
}

def new_pose(side, variant, pose, names):
    """Phase 2: die vier Statuen-Posen der Figuren V3–V5 (0 Grundhaltung, 1 Abwehr, 2 Greifen, 3 Lauern).
    Die Waffenhand bleibt weitgehend ruhig, damit Stab, Hellebarde, Dreizack und Keule nicht durch den Koerper fahren."""
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))]
    wings = lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))]) \
        if "left_wing" in names else []
    if pose == 0:
        return []
    if side == "engel":
        R = lambda rx, ry=0, rz=0: [(["right_arm", "right_forearm"], "@right_arm", (rx, ry, rz))]
        L = lambda rx, ry=0, rz=0: [(["left_arm", "left_forearm"], "@left_arm", (rx, ry, rz))]
        if variant == 4:
            G = lambda a, ry=0, rz=0: head(a, ry, rz) + [(["right_arm", "right_forearm", "left_arm", "left_forearm", "hands",
                                                           "trumpet"], "@head", (a, ry, rz))]
            if pose == 1: return G(0.6) + wings(-0.1, -0.05)
            if pose == 2: return G(-0.25) + wings(0.45, 0.3)
            return G(0.1, 0.3, 0.3) + wings(0.2, 0.1)
        if variant == 3:
            if pose == 1: return head(0.5) + L(0.9) + R(-0.25) + wings(-0.15, -0.05)
            if pose == 2: return head(-0.4) + L(-0.6) + R(-0.5) + wings(0.5, 0.25)
            return head(0.2, 0.25, 0.4) + R(-0.35) + L(0.4) + wings(0.2, 0.1)
        if pose == 1: return head(0.45) + L(-1.4) + R(-0.2) + wings(-0.1, -0.05)
        if pose == 2: return head(-0.35) + R(-0.9) + L(-0.9) + wings(0.6, 0.3)
        return head(0.15, -0.3, -0.4) + R(-0.4, 0, 0.2) + wings(0.25, 0.15)
    arm = lambda s, rx, ry=0, rz=0: [([f"{s}_arm"], f"@{s}_arm", (rx, ry, rz))]
    fore = lambda s, rx: [([f"{s}_forearm"], f"@{s}_forearm", (rx, 0, 0))] if f"{s}_forearm" in names else []
    if variant == 3:
        if pose == 1: return head(0.35) + arm("left", -1.45, 0, 0.25) + fore("left", -1.05) + arm("right", -0.2) + wings(-0.1, -0.05)
        if pose == 2: return head(-0.35) + arm("right", -0.7) + arm("left", -1.05) + fore("left", 0.45) + wings(0.55, 0.3)
        return head(0.1, -0.2, -0.45) + arm("right", -1.6, 0, -0.2) + wings(0.25, 0.15)
    if variant == 4:
        if pose == 1: return head(0.4) + arm("left", -1.3, 0, 0.3) + fore("left", -0.9) + arm("right", -0.2)
        if pose == 2: return head(-0.3) + [(["body"], "@body", (0.1, 0, 0))] + arm("right", -0.6) + arm("left", -1.0)
        return head(0.15, -0.3, -0.3) + arm("right", -1.9, 0, -0.3) + arm("left", -0.3)
    if pose == 1: return head(0.4) + arm("left", -1.2, 0, 0.3) + arm("right", 0.6) + wings(-0.15, -0.1)
    if pose == 2: return head(-0.3) + arm("right", -0.4) + arm("left", -0.9) + wings(0.6, 0.35)
    return head(0.15, -0.35, -0.4) + arm("left", -0.4) + wings(0.3, 0.2)

def engel_pose(variant, pose):
    chains, shared, has_fore = ENGEL_ARMS[variant]
    allarm = chains["right"] + chains["left"] + shared
    fore = ["right_forearm", "left_forearm"] + shared
    wings = lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])
    if pose == 1:      # Haende vors Gesicht, Kopf gesenkt
        ops = [(["head"], "@head", (0.5, 0, 0)), (allarm, "@right_arm", (-1.35, 0, 0))]
        if has_fore: ops.append((fore, "@right_forearm", (-1.0, 0, 0)))
        return ops + wings(-0.15, -0.05)
    if pose == 2:      # Greifen: Arme nach vorn, Kopf erhoben, Fluegel gespreizt
        ops = [(["head"], "@head", (-0.45, 0, 0)), (allarm, "@right_arm", (-1.25, 0, 0))]
        if has_fore: ops.append((fore, "@right_forearm", (0.55, 0, 0)))
        return ops + wings(0.55, 0.25)
    if pose == 3:      # Lauern: Kopf schief, Arme halb erhoben
        ops = [(["head"], "@head", (0.2, 0.25, 0.4)), (allarm, "@right_arm", (-0.65, 0, 0))]
        if has_fore: ops.append((fore, "@right_forearm", (-0.35, 0, 0)))
        return ops + wings(0.2, 0.1)
    return []

def teufel_pose(variant, pose, names):
    wings = (lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])) \
        if "left_wing" in names else (lambda ry, rz: [])
    if pose == 1:      # Klauen vors Gesicht
        return [(["head"], "@head", (0.35, 0, 0))] + sides(lambda sx, s: [
            ([f"{s}_arm"], f"@{s}_arm", (-1.45, 0, sx * 0.25)),
            ([f"{s}_forearm"], f"@{s}_forearm", (-1.05, 0, 0))]) + wings(-0.1, -0.05)
    if pose == 2:      # Klauen nach vorn, Fluegel gespreizt
        return [(["head"], "@head", (-0.35, 0, 0))] + sides(lambda sx, s: [
            ([f"{s}_arm"], f"@{s}_arm", (-1.05, 0, -sx * 0.1)),
            ([f"{s}_forearm"], f"@{s}_forearm", (0.45, 0, 0)),
            ([f"{s}_hand"], f"@{s}_hand", (-0.4, 0, 0))]) + wings(0.55, 0.3)
    if pose == 3:      # Kopf schief, eine Klaue hoch erhoben
        return [(["head"], "@head", (0.1, -0.2, -0.45)),
                (["right_arm"], "@right_arm", (-2.5, 0, -0.35)),
                (["right_forearm"], "@right_forearm", (-0.6, 0, 0)),
                (["left_arm"], "@left_arm", (-0.35, 0, 0.1))] + wings(0.25, 0.15)
    return []

def klein_engel_pose(variant, pose):
    arms = ["right_arm", "left_arm", "hands", "trumpet"]
    wings = lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])
    if pose == 1:      # Kopf gesenkt, Haende vors Gesicht
        return [(["head"], "@head", (0.45, 0, 0)), (arms, "@right_arm", (-0.45, 0, 0))] + wings(-0.2, -0.1)
    if pose == 2:      # Arme nach vorn, Fluegel weit
        return [(["head"], "@head", (-0.3, 0, 0)), (arms, "@right_arm", (-0.35, 0, 0))] + wings(0.6, 0.35)
    if pose == 3:      # Kopf schief, lauernd
        return [(["head"], "@head", (0.15, 0.35, 0.45)), (arms, "@right_arm", (0.25, 0, 0))] + wings(0.25, 0.15)
    return []

def klein_teufel_pose(variant, pose, names):
    wings = (lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])) \
        if "left_wing" in names else (lambda ry, rz: [])
    if pose == 1:      # Klauen vors Gesicht
        return [(["head"], "@head", (0.3, 0, 0))] + sides(lambda sx, s: [
            ([f"{s}_arm"], f"@{s}_arm", (-0.9, 0, sx * 0.25))]) + wings(-0.15, -0.1)
    if pose == 2:      # Klauen nach vorn, Fluegel gespreizt
        return [(["head"], "@head", (-0.3, 0, 0))] + sides(lambda sx, s: [
            ([f"{s}_arm"], f"@{s}_arm", (-0.6, 0, -sx * 0.15))]) + wings(0.55, 0.3)
    if pose == 3:      # Kopf schief, Grinsen zur Seite
        return [(["head"], "@head", (0.1, -0.4, -0.4)),
                (["left_arm"], "@left_arm", (-1.2, 0, 0.2))] + wings(0.25, 0.15)
    return []

POSES = {"engel": lambda vi, p, names: new_pose("engel", vi, p, names) if vi >= 3 else engel_pose(vi, p),
         "teufel": lambda vi, p, names: new_pose("teufel", vi, p, names) if vi >= 3 else teufel_pose(vi, p, names),
         "klein_engel": lambda vi, p, names: klein_engel_pose(vi, p), "klein_teufel": klein_teufel_pose,
         "satan": lambda vi, p, names: [],
         "michael": lambda vi, p, names: michael_pose(vi, p, names),
         "behemoth": lambda vi, p, names: behemoth_pose(vi, p, names)}
KINDS = ("engel", "teufel", "klein_engel", "klein_teufel", "satan", "diener_engel", "diener_teufel", "michael", "behemoth",
         "ophaniel_mensch", "ophaniel_loewe")                    # Paket 2D (AR10/AR11): Ophaniels Gestalten
import gen_ophaniel_gestalten as go
# Paket G (D9): eigene Figuren der Diener (tools/gen_servants.py). Die Statuen oben bleiben unveraendert.
import gen_servants as gs

# ====================================================================== Lebendige Posen (Diener, Phase 6.3)
# Die Diener nutzen die mittleren Figuren, aber nicht als starre Statuen: eigene Haltungen fuer
# Ruhe, Laufen (zwei Schritte im Wechsel), Ausholen und Zuschlagen. Das Plugin blendet zwischen ihnen
# ueber die Interpolation der Item-Displays weich um.
LIVING_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen"]
FEET = (0, 24, 0)                         # Drehpunkt fuer die ganze Figur (Boden unter den Fuessen)

def _all(names):
    return sorted(names)

def engel_living(variant, pose, names):
    if variant >= 3:
        return gs.new_living("engel", variant, pose, names, FEET)
    chains, shared, has_fore = ENGEL_ARMS[variant]
    allarm = chains["right"] + chains["left"] + shared
    fore = ["right_forearm", "left_forearm"] + shared
    wings = lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])
    lean = lambda a: [(_all(names), FEET, (a, 0, 0))]
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))]
    arms = lambda rx: [(allarm, "@right_arm", (rx, 0, 0))]
    forearms = lambda rx: [(fore, "@right_forearm", (rx, 0, 0))] if has_fore else []
    # Grundhaltung: Kopf erhoben, Fluegel halb offen. v2 haelt das Schwert schraeg vor sich.
    base = {0: arms(-0.25), 1: arms(-0.2), 2: arms(-0.55) + forearms(-0.45)}[variant]
    if pose == 0:
        return head(-0.25) + base + wings(0.25, 0.1)
    if pose in (1, 2):    # Schweben: Fluegelschlag, leicht vorgeneigt
        up = pose == 1
        return lean(0.12) + head(-0.3) + base + wings(0.55 if up else 0.05, 0.35 if up else -0.05)
    if variant == 0:      # Lichtball: Haende zum Himmel, dann nach vorn stossen
        if pose == 3:
            return head(-0.55) + arms(-2.55) + forearms(0.35) + wings(0.6, 0.35)
        return lean(0.1) + head(-0.15) + arms(-1.45) + forearms(0.75) + wings(0.45, 0.2)
    if variant == 1:      # Druckwelle: Arme weit hoch, dann auf den Boden schlagen
        if pose == 3:
            return head(-0.6) + arms(-2.7) + wings(0.9, 0.45)
        return lean(0.2) + head(0.45) + arms(-0.15) + wings(1.0, 0.5)
    if pose == 3:         # Schwert: hoch ueber den Kopf ...
        return head(-0.2) + arms(-2.75) + forearms(-0.25) + wings(0.5, 0.25)
    return lean(0.22) + head(0.1) + arms(-1.0) + forearms(0.35) + wings(0.6, 0.3)   # ... und nach vorn-unten

def teufel_living(variant, pose, names):
    if variant >= 3:
        return gs.new_living("teufel", variant, pose, names, FEET)
    has_wings = "left_wing" in names
    wings = (lambda ry, rz: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (0, sx * ry, sx * rz))])) \
        if has_wings else (lambda ry, rz: [])
    legs = lambda a: [(["right_leg"], "@right_leg", (-a, 0, 0)), (["left_leg"], "@left_leg", (a, 0, 0))] \
        if variant != 1 else []
    swing = lambda a: [(["right_arm"], "@right_arm", (a, 0, 0)), (["left_arm"], "@left_arm", (-a, 0, 0))]
    head = lambda rx, ry=0, rz=0: [(["head"], "@head", (rx, ry, rz))]
    body = lambda rx: [(["body"], "@body", (rx, 0, 0))]
    claws = lambda rx: sides(lambda sx, s: [([f"{s}_arm"], f"@{s}_arm", (rx, 0, -sx * 0.15))])
    lean = lambda a: [(_all(names), FEET, (a, 0, 0))]
    if pose == 0:         # sprungbereit: Klauen leicht erhoben, Kopf hoch
        return head(-0.25) + claws(-0.35) + wings(0.2, 0.1)
    if pose in (1, 2):    # Laufen: Beine und Arme im Wechsel (der Wasserspeier hoppelt geduckt)
        a = 0.55 if pose == 1 else -0.55
        if variant == 1:
            return lean(0.12 if pose == 1 else 0.0) + head(-0.35) + swing(a * 0.6) + wings(0.35 if pose == 1 else 0.1, 0.2)
        return body(0.12) + head(-0.25) + legs(a) + swing(a * 0.8) + wings(0.25, 0.1)
    if variant == 0:      # Klauen: rechte Klaue weit zurueck, dann quer nach vorn
        if pose == 3:
            return body(-0.1) + head(-0.3) + legs(0.3) + [
                (["right_arm"], "@right_arm", (-2.7, 0, 0.35)), (["left_arm"], "@left_arm", (-0.9, 0, -0.1))]
        return body(0.35) + head(-0.1) + legs(-0.35) + [
            (["right_arm"], "@right_arm", (-1.25, 0.5, 0)), (["left_arm"], "@left_arm", (-0.2, 0, 0))]
    if variant == 1:      # Feuerkreis: Fluegel weit auf, Kopf in den Nacken, dann Klauen auf den Boden
        if pose == 3:
            return head(-0.75) + claws(-1.9) + wings(0.8, 0.7)
        return lean(0.15) + head(0.25) + claws(0.55) + wings(0.9, 0.75)
    if pose == 3:         # Feuerschweif: tief geduckt zum Sprint ...
        return body(0.45) + head(-0.55) + legs(0.4) + claws(0.75) + wings(0.7, 0.35)
    return body(0.6) + head(-0.7) + legs(-0.6) + claws(1.1) + wings(0.15, 0.05)   # ... und los, Arme nach hinten

# Satan (SH11, 0.51): Haltungen des neuen Modells (Reihenfolge = spaetere SatanBoss.POSE_*).
# Thron (Entscheidungen 18.11.2026): zurueckgelehnt, Arme auf den Armlehnen, Keule links am Thron angelehnt; Wurf mit
# seitlichem Ausholen (mehrere TNT auf einmal moeglich), beim Wurf nach vorn gelehnt; beim Aufstehen greift er die Keule.
# Angriffe 1-8 nach Patricks Beschreibung (Effekte wie Beben, Magma, Feuer, Lava folgen im Kampfpaket).
SATAN_POSE_NAMES = ["bereit", "schritt_a", "schritt_b",
                    "sitzen", "sitzen_zucken", "greifen", "anschauen", "wurf_ausholen", "wurf",
                    "aufstehen", "absprung", "sprung", "landung",
                    "oben_ausholen", "oben_schlag",                         # 1 Keulenschlag von oben
                    "seite_ausholen", "seite_mitte", "seite_schlag",        # 2 Keulenschlag von der Seite (Halbkreis)
                    "flug_auf", "flug_ab", "fallen", "hocke",               # 3 Drop (Start: absprung)
                    "feuerstrahl",                                          # 4 Feuerstrahl aus der Handflaeche
                    "beschwoerung",                                         # 5 Beschwoerung
                    "saugen",                                               # 6 Ransaugen
                    "stampfer_heben", "stampfer",                           # 7 Stampfer
                    "heilen",                                               # 8 Lava-Heilung
                    "statue_schrei", "statue_flug", "statue_stampf",       # Statue des Satans (24.11.2026)
                    "tod_taumeln", "tod_knie", "tod_aufbaeumen",            # TP8 (0.68): Satans Tod
                    "tod_knie2", "tod_vier", "tod_vier2", "tod_aufbaeumen2",  # 0.68.2: atmen/keuchen, auf allen vieren
                    "oben_vorn", "seite_vorn",                              # 0.79: Arm vorn herum zum Ausholen
                    "horn_bruellen", "horn_knie", "horn_knie2",             # 0.79: Horn bricht ab
                    "arm_halten", "arm_halten2", "keule_heben"]             # 0.79: Arm reisst ab
# Statue: aufgespannte Fluegel (spread_wings): Oberarm, Unterarm (aussen, hoch), Finger 1-4 (aussen, runter)
_WING_SCHREI = ((0.8, 0.55), (0.7, 0.7), ((1.0, -0.45), (1.0, 0.05), (0.75, 0.5), (0.4, 0.9)))
_WING_FLUG = ((0.9, 0.3), (0.9, 0.35), ((1.0, -0.2), (0.95, 0.2), (0.7, 0.6), (0.35, 0.95)))
SATAN_SEAT = 32.0             # Sitzflaeche 2 Bloecke ueber dem Podest
SATAN_BACKREST = 11.5         # Vorderseite der Lehne (z, Pixel hinter der Mitte), dort liegt der Ruecken an
SATAN_ARMREST = (30.0, -40.0) # Armlehnen (x, Block 1,5-2,5 neben der Mitte) und ihre Oberkante (y; 4 Bloecke ueber dem Podest)
SATAN_CLUB_REST = (-45.0, -34.0, 2.0)   # Griff der angelehnten Keule (rechts aussen an der Armlehne)
SATAN_GRIP = (0, 23.2, 1.0)   # Griffpunkt der Keule in der Faust (Unterarm-Koordinaten)
SATAN_TNT = (0, 28.0, 1.0)    # Mitte des TNT in der Hand
KNEE = (0.35, 0.75, 0.2)   # TP8: linkes Bein beim Knien (Oberschenkel, Schienbein, Sprunggelenk)
_SATAN = {}

def _satan_entries():
    if "entries" not in _SATAN:
        root = gm.build("satan")
        var = root.children[0]
        _SATAN["entries"] = [e for e in walk(var, np.eye(4), []) if e["part"] is not var]
    return _SATAN["entries"]

def _corners(entries, name):
    part = next(e["part"] for e in entries if e["part"].name == name)
    return [(x, y, z) for b in part.boxes for x in (b["o"][0], b["o"][0] + b["s"][0])
            for y in (b["o"][1], b["o"][1] + b["s"][1]) for z in (b["o"][2], b["o"][2] + b["s"][2])]

def _low(entries, mats, names, axis=1, fn=max):
    """Aeusserster Punkt der genannten Teile (Standard: tiefster = groesstes y)."""
    return fn(float((mats[n] @ np.array([*c, 1.0]))[axis]) for n in names for c in _corners(entries, n))

def satan_living(variant, pose, names):
    key = ("pose", pose)
    if key in _SATAN: return _SATAN[key]
    E = _satan_entries()
    allp = _all(names)
    body = lambda rx, ry=0.0, rz=0.0: [(["body"], "@body", (rx, ry, rz))]
    head = lambda rx, ry=0.0, rz=0.0: [(["head"], "@head", (rx, ry, rz))]
    jaw = lambda rx: [(["jaw"], "@jaw", (rx, 0, 0))]
    move = lambda d: [(allp, "+", tuple(float(c) for c in d))]
    sh = lambda side, d: (lambda m: _pt(m, f"{side}_arm", (0, 0, 0)) + np.array(d, float))   # Ziel relativ zur Schulter

    def leg(s, thigh, shin=0.0, hock=0.0, spread=0.0, flat=True):
        sx = -1 if s == "right" else 1
        ops = [([f"{s}_leg"], f"@{s}_leg", (thigh, 0, -sx * spread)), ([f"{s}_shin"], f"@{s}_shin", (shin, 0, 0)),
               ([f"{s}_hock"], f"@{s}_hock", (hock, 0, 0))]
        if flat: ops.append(([f"{s}_hoof"], f"@{s}_hoof", (-(thigh + shin + hock), 0, 0)))   # Huf bleibt waagrecht
        return ops

    def wing(s, out=0.0, lift=0.0, fan=0.0, elbow=0.0):
        """out: ganzer Fluegel nach aussen; lift: > 0 nach vorn, < 0 nach hinten; elbow: Unterarm weiter auf;
        fan: Fingerknochen spreizen (aeusserer am meisten)."""
        sx = -1 if s == "right" else 1
        ops = [([f"{s}_wing"], f"@{s}_wing", (lift, 0, sx * out))]
        if elbow: ops.append(([f"{s}_wing_fore"], f"@{s}_wing_fore", (0, 0, sx * elbow)))
        if fan:
            for k, f in enumerate((1.0, 0.72, 0.45, 0.2)):
                ops.append(([f"{s}_finger{k + 1}"], f"@{s}_finger{k + 1}", (0, 0, -sx * fan * f)))
        return ops

    def spread_wings(ops, arm, fore, fingers, back=0.25):
        """Fluegel richtig aufspannen (Statue 24.11.2026): jeder Knochen zeigt in eine feste Richtung (Welt, y nach
        unten, x fuer links gespiegelt). arm/fore: (aussen, hoch); fingers: je (aussen, runter) fuer Finger 1-4, das
        zweite Glied knickt leicht nach unten. back: alles etwas nach hinten."""
        def d(o, y, z=back):
            v = np.array([o, y, z], float)
            return v / np.linalg.norm(v)
        for side, sx in (("right", -1), ("left", 1)):
            seq = [(f"{side}_wing", d(sx * arm[0], -arm[1])), (f"{side}_wing_fore", d(sx * fore[0], -fore[1]))]
            for k, (o, dn) in enumerate(fingers):
                seq.append((f"{side}_finger{k + 1}", d(sx * o, dn, back * 0.6)))
                seq.append((f"{side}_finger{k + 1}b", d(sx * o * 0.9, dn + 0.2, back * 0.6)))
            for name, v in seq:
                ops = ops + [([name], "=", gm.solve_forearm((0, 0, 0), tuple(v))[0])]
        return ops

    def wings(out=0.0, lift=0.0, fan=0.0, elbow=0.0, l=None):
        return wing("right", out, lift, fan, elbow) + wing("left", *(l or (out, lift, fan, elbow)))

    def reach(ops, side, target, guess):
        return _reach(E, ops, side, target, guess, hand=SATAN_GRIP)

    def hand(ops, side, curl=0.25, tip=None, spread=0.0, thumb=0.25):
        """Finger beugen (curl > 0 zur Handflaeche, < 0 nach hinten durchgestreckt), spreizen, Daumen anlegen."""
        sx = -1 if side == "right" else 1
        tip = curl if tip is None else tip
        Rf = apply_pose(E, ops)[f"{side}_forearm"][:3, :3]
        for k, sp in enumerate((1.0, 0.0, -1.0)):
            R = Rf @ gm.rotm(curl, 0, sp * spread)
            ops = ops + [([f"{side}_hand{k + 1}"], "=", gm.euler_of(R)),
                         ([f"{side}_hand{k + 1}t"], "=", gm.euler_of(R @ gm.rotm(tip, 0, 0)))]
        return ops + [([f"{side}_thumb"], "=", gm.euler_of(Rf @ gm.rotm(0.35 * max(curl, 0), 0, -sx * thumb)))]

    fist = lambda ops, side: hand(ops, side, 1.25, 1.45, 0.0, 0.9)
    relaxed = lambda ops, side: hand(ops, side, 0.3, 0.35, 0.05, 0.2)
    spread = lambda ops, side: hand(ops, side, -0.25, 0.05, 0.42, -0.45)
    on_rest = lambda ops, side: hand(ops, side, 0.9, 0.9, 0.12, 0.5)            # Finger umfassen die Armlehnenkante

    def club_at(ops, H, d):
        """Keule: Griff an H (Welt), Kopf zeigt in Richtung d."""
        d = np.array(d, float); d /= np.linalg.norm(d)
        rot_d, _ = gm.solve_forearm((0, 0, 0), tuple(d))
        ops = ops + [(["club"], "=", tuple(rot_d))]
        P = apply_pose(E, ops)["club"][:3, 3]
        return ops + [(["club"], "+", tuple(float(c) for c in np.array(H) - P))]

    def club_ground(ops, H, horiz, floor=24.0):
        """Keule vom Griff H schraeg in Richtung {horiz} neigen, bis der Kopf genau auf dem Boden liegt."""
        h = np.array(horiz, float); h /= np.linalg.norm(h)
        lo, hi = 0.0, 1.55
        for _ in range(30):
            phi = (lo + hi) / 2
            test = club_at(ops, H, (h[0] * math.sin(phi), math.cos(phi), h[2] * math.sin(phi)))
            if _low(E, apply_pose(E, test), ("club", "club_head", "club_head2")) > floor: lo = phi
            else: hi = phi
        phi = (lo + hi) / 2
        return club_at(ops, H, (h[0] * math.sin(phi), math.cos(phi), h[2] * math.sin(phi)))

    def club_in(ops, side, d):
        """Keule in der Faust {side}, Kopf in Richtung d."""
        return club_at(ops, _pt(apply_pose(E, ops), f"{side}_forearm", SATAN_GRIP), d)

    def club_in_ground(ops, side, horiz):
        return club_ground(ops, _pt(apply_pose(E, ops), f"{side}_forearm", SATAN_GRIP), horiz)

    def club_pt(local):
        return lambda m: _pt(m, "club", local)

    def tnt_hand(ops):
        mats = apply_pose(E, ops)
        ops = ops + [(["tnt"], "=", gm.euler_of(mats["right_forearm"][:3, :3]))]
        mats = apply_pose(E, ops)
        t = _pt(mats, "right_forearm", SATAN_TNT) - mats["tnt"][:3, 3]
        return ops + [(["tnt"], "+", tuple(float(c) for c in t))]

    def tnt_away(ops):
        """TNT unsichtbar im Brustkorb (das Plugin blendet es ausserhalb des Wurfs ohnehin aus)."""
        mats = apply_pose(E, ops)
        ops = ops + [(["tnt"], "=", gm.euler_of(mats["body"][:3, :3]))]
        mats = apply_pose(E, ops)
        t = _pt(mats, "body", (0, -24.0, 0.5)) - mats["tnt"][:3, 3]
        return ops + [(["tnt"], "+", tuple(float(c) for c in t))]

    def ground(ops):
        low = _low(E, apply_pose(E, ops), ("right_hoof", "left_hoof"))
        return ops + move((0, FEET[1] - low, 0))

    def sit_base(lean=-0.42, extra=()):
        """Sitzt zurueckgelehnt: Becken auf dem Sitz und an der Lehne, Oberschenkel so geneigt, dass die Hufe auf
        dem Podest stehen. {extra}: weitere Rumpf-/Kopf-Ops (vor dem Absetzen, damit der Ruecken an der Lehne bleibt)."""
        def build(th):
            shn = 0.12 - 0.65 - th
            hk = -0.05 + 0.15 - th - shn
            ops = leg("right", th, shn, hk, 0.14) + leg("left", th, shn, hk, 0.14) + body(lean) + head(-lean * 0.8) + list(extra)
            m = apply_pose(E, ops)
            dy = FEET[1] - SATAN_SEAT - _low(E, m, ("pelvis",))
            dz = SATAN_BACKREST - _low(E, m, ("pelvis",), axis=2)
            return ops + move((0, dy, dz))
        lo, hi = -1.3, -0.2
        for _ in range(25):
            th = (lo + hi) / 2
            if _low(E, apply_pose(E, build(th)), ("right_hoof", "left_hoof")) < FEET[1]: lo = th
            else: hi = th
        return build((lo + hi) / 2)

    def club_resting(ops):
        """Keule lehnt rechts am Thron: Griff an der Armlehne, Kopf schraeg vorn auf dem Podest. Die Keule gehoert
        immer in die rechte Hand (Regel 19.11.2026), deshalb steht sie auf dieser Seite."""
        return club_ground(ops, SATAN_CLUB_REST, (-0.45, 0, -0.6))

    def club_upright(ops, x, z):
        """Keule senkrecht abgestellt (Kopf unten auf dem Boden, Griff oben) bei x/z."""
        test = club_at(ops, (x, 0.0, z), (0, 1, 0))
        low = _low(E, apply_pose(E, test), ("club", "club_head", "club_head2"))
        return club_at(ops, (x, FEET[1] - low, z), (0, 1, 0))

    def arm_on_rest(ops, side):
        sx = -1 if side == "right" else 1
        ops = reach(ops, side, (sx * SATAN_ARMREST[0], SATAN_ARMREST[1] - 4.0, -15.0), (0.35, 0.0, -sx * 0.1, -1.45, 0.0))
        return on_rest(ops, side)

    if pose == 0:      # bereit: aufrecht, Keule in der Rechten, Kopf vorn am Boden
        ops = club_in_ground([], "right", (-0.2, 0, -1.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (1, 2):  # laufen: Bockbeine im Wechsel, Keule schleift hinten rechts, Fluegel zucken
        a = 1.0 if pose == 1 else -1.0
        ops = leg("right", -0.38 * a, 0.25 if a < 0 else 0.0, 0.3 if a < 0 else 0.1) \
            + leg("left", 0.38 * a, 0.25 if a > 0 else 0.0, 0.3 if a > 0 else 0.1)
        ops += body(0.22, 0.08 * a, -0.04 * a) + head(-0.08, -0.05 * a) + jaw(0.05)
        ops += wings(0.04, -0.05, 0.1) + wing("left" if a > 0 else "right", 0.1, 0.0, 0.25)
        ops = ground(ops)
        ops = reach(ops, "right", (-25.0, -26.0, 2.0 + 5 * a), (0.15, 0.0, -0.2, -0.35, 0.0))
        ops = club_in_ground(ops, "right", (-0.3, 0, 1.0))
        ops = reach(ops, "left", (25.0, -28.0, -6.0 - 8 * a), (-0.2 * a, 0.0, 0.2, -0.4, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (3, 4):  # sitzen: zurueckgelehnt, Arme auf den Lehnen; Variante: Fluegel zucken, Kopf dreht sich
        ops = sit_base() if pose == 3 else sit_base(extra=head(0.05, 0.2) + jaw(0.15))
        # Fluegel seitlich neben der (schmalen) Rueckenlehne
        ops += wings(0.4, 0.05, 0.1) if pose == 3 else wings(0.4, 0.05, 0.1, l=(0.6, -0.05, 0.5, 0.15))
        ops = club_resting(ops)
        ops = arm_on_rest(arm_on_rest(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 5:    # greifen: dreht sich nach rechts und greift neben den Thron, schaut hin
        ops = sit_base(-0.3, body(0.1, 0.32, -0.1) + head(0.35, 0.45)) + wings(0.4, 0.05, 0.1) + wing("right", 0.2, -0.1, 0.3)
        ops = club_resting(ops)
        ops = reach(ops, "right", (-32.0, -22.0, 17.0), (0.5, 0.0, -0.8, -0.3, 0.0))   # hinter die rechte Armlehne
        ops = arm_on_rest(ops, "left")
        ops = tnt_hand(hand(ops, "right", 1.0, 0.9, 0.1, 0.6))
    elif pose == 6:    # anschauen: haelt den TNT-Block vor sich und betrachtet ihn, grinst
        ops = sit_base(-0.2, body(0.0, 0.15) + head(0.2, 0.3, -0.1) + jaw(0.22)) \
            + wings(0.45, 0.05, 0.2, l=(0.55, 0.0, 0.4, 0.1))
        ops = club_resting(ops)
        ops = reach(ops, "right", lambda m: _pt(m, "head", (-6.0, 8.0, -26.0)), (-1.3, 0.0, 0.15, -1.1, 0.0))
        ops = arm_on_rest(ops, "left")
        ops = tnt_hand(hand(ops, "right", 1.0, 0.9, 0.1, 0.6))
    elif pose == 7:    # wurf_ausholen: Arm seitlich weit nach rechts aussen, Oberkoerper dreht mit, Fluegel heben sich
        ops = sit_base(-0.15, body(0.05, 0.4, -0.12) + head(0.0, -0.3) + jaw(0.1)) \
            + wings(0.45, 0.0, 0.35, l=(0.55, 0.0, 0.5, 0.15)) + wing("right", 0.25, -0.2, 0.5)
        ops = club_resting(ops)
        ops = reach(ops, "right", sh("right", (-34.0, 2.0, 10.0)), (-0.3, 0.0, -1.4, -0.2, 0.0))
        ops = arm_on_rest(ops, "left")
        ops = tnt_hand(hand(ops, "right", 1.0, 0.9, 0.1, 0.6))
    elif pose == 8:    # wurf: schwingt den Arm seitlich nach vorn, lehnt sich weit vor, Fluegel spreizen, Maul auf
        ops = sit_base(0.0, body(0.5, -0.35, 0.02) + head(-0.3, 0.15) + jaw(0.45)) + wings(0.6, 0.1, 0.75, 0.15)
        ops = club_resting(ops)
        ops = reach(ops, "right", sh("right", (14.0, 6.0, -34.0)), (-1.4, 0.0, 0.4, -0.15, 0.0))
        ops = arm_on_rest(ops, "left")
        ops = tnt_hand(hand(ops, "right", 0.2, 0.2, 0.3, 0.0))
    elif pose == 9:    # aufstehen: stemmt sich hoch, greift mit der Linken die angelehnte Keule, Fluegel oeffnen sich
        ops = leg("right", -0.7, 0.6, 0.5, 0.14) + leg("left", -0.7, 0.6, 0.5, 0.14) + body(0.55) + head(-0.3)
        ops = ground(ops) + move((0, 0, 6.0))
        ops += wings(0.3, -0.1, 0.55, 0.15) + jaw(0.15)
        ops = club_resting(ops)
        ops = reach(ops, "right", club_pt((0, 0, 0)), (-0.6, 0.0, -0.5, -0.5, 0.0))
        ops = reach(ops, "left", (SATAN_ARMREST[0], SATAN_ARMREST[1] - 4.0, -10.0), (-0.2, 0.0, -0.1, -1.0, 0.0))
        ops = on_rest(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 10:   # absprung: tief in den Knien, Keule (rechts) hinter der Schulter, Fluegel hoch
        ops = leg("right", -0.75, 0.6, 0.55, 0.1) + leg("left", -0.6, 0.55, 0.5, 0.1) + body(0.5) + head(-0.45) + jaw(0.3)
        ops += wings(0.45, -0.3, 0.9, 0.3)
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (-16.0, 8.0, -14.0)), (-0.9, 0.0, -0.6, -0.5, 0.0))
        ops = club_in(ops, "right", (-0.55, -0.7, -0.45))          # seitlich vorn nach oben, weg vom Fluegel
        ops = reach(ops, "left", sh("left", (10.0, 8.0, -26.0)), (-1.0, 0.0, 0.3, -0.3, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 11:   # sprung: in der Luft, Beine angezogen, Fluegel weit gespannt, Keule ueber dem Kopf
        ops = leg("right", -1.0, 1.1, 0.5, 0.12) + leg("left", -0.7, 0.95, 0.6, 0.12) + body(0.1) + head(-0.25) + jaw(0.5)
        ops += wings(0.75, -0.15, 1.35, 0.45)
        ops = reach(ops, "right", sh("right", (-4.0, -26.0, 4.0)), (-2.6, 0.0, -0.2, -0.9, 0.0))
        ops = club_in(ops, "right", (0.05, -0.7, 0.7))
        ops = reach(ops, "left", sh("left", (20.0, -12.0, -10.0)), (-1.2, 0.0, 1.0, -0.3, 0.0))
        ops = spread(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (12, 21):  # landung / hocke (Drop): tief in den Knien, Fluegel gespreizt; Landung mit Keule im Boden
        ops = leg("right", -0.95, 0.75, 0.55, 0.22) + leg("left", -0.95, 0.75, 0.55, 0.22) + body(0.65) + head(-0.6) + jaw(0.6)
        ops += wings(0.6, 0.25, 1.0, 0.3) if pose == 12 else wings(0.75, 0.15, 1.3, 0.4)
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (-4.0, 30.0, -22.0)), (-0.9, 0.0, -0.1, -0.2, 0.0))
        ops = club_in_ground(ops, "right", (-0.1, 0, -1.0) if pose == 12 else (-1.0, 0, -0.3))
        ops = reach(ops, "left", (20.0, 2.0, -18.0), (-0.9, 0.0, 0.2, -0.2, 0.0))
        ops = hand(fist(ops, "right"), "left", -0.5, 0.0, 0.35, -0.3)      # linke Hand flach auf dem Boden
        ops = tnt_away(ops)
    elif pose in (13, 14):  # 1 Keulenschlag von oben: hoch ueber den Kopf ausholen, dann gerade nach unten
        if pose == 13:
            ops = leg("right", 0.1, 0.1, 0.0, 0.18) + leg("left", -0.25, 0.15, 0.1, 0.18) + body(-0.25) + head(-0.25) + jaw(0.3)
            ops += wings(0.3, -0.25, 0.6, 0.15)
            ops = ground(ops)
            ops = reach(ops, "right", sh("right", (8.0, -30.0, 6.0)), (-2.8, 0.0, 0.2, -0.8, 0.0))
            ops = club_in(ops, "right", (0.0, -0.45, 0.9))
        else:
            ops = leg("right", 0.3, 0.2, 0.1, 0.2) + leg("left", -0.7, 0.55, 0.45, 0.2) + body(0.75) + head(-0.7) + jaw(0.65)
            ops += wings(0.4, 0.3, 0.8, 0.2)
            ops = ground(ops)
            ops = reach(ops, "right", sh("right", (6.0, 16.0, -26.0)), (-1.4, 0.0, 0.2, -0.3, 0.0))
            ops = club_in_ground(ops, "right", (0.05, 0, -1.0))
        ops = reach(ops, "left", club_pt((0, -5.5, 0)), (-1.6, 0.0, 0.4, -0.8, 0.0))   # beidhaendig
        ops = fist(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (15, 16, 17):  # 2 Keulenschlag von der Seite: links weit ausholen, Halbkreis nach rechts, Kopf am Boden
        k = pose - 15
        ry = (-0.6, 0.0, 0.55)[k]
        ops = leg("right", (0.2, -0.2, -0.45)[k], 0.25, 0.25, 0.22) + leg("left", (-0.45, -0.2, 0.2)[k], 0.25, 0.25, 0.22)
        ops += body(0.35 + 0.1 * (k == 1), ry, (0.05, 0.0, -0.05)[k]) + head(-0.35, -ry * 0.6) + jaw((0.2, 0.5, 0.4)[k])
        ops += wings(0.25, 0.0, 0.5, 0.1) + wing(("left", "right", "right")[k], 0.45, 0.0, 0.8)
        ops = ground(ops)
        if k == 0:   # 0.79: Arm gebeugt vor der Brust, Faust vor der linken Schulter, Keule zeigt nach links aussen
            ops = reach(ops, "right", lambda m: _pt(m, "left_arm", (-2.0, 6.0, -22.0)), (-1.3, 0.0, 1.0, -1.6, 0.0))
            ops = club_in(ops, "right", (0.9, -0.15, 0.4))
        elif k == 1:
            ops = reach(ops, "right", (-2.0, -22.0, -30.0), (-1.2, 0.0, 0.3, -0.2, 0.0))
            ops = club_in_ground(ops, "right", (0.0, 0, -1.0))
        else:
            ops = reach(ops, "right", (-30.0, -24.0, -12.0), (-0.9, 0.0, -1.0, -0.2, 0.0))
            ops = club_in_ground(ops, "right", (-1.0, 0, -0.15))
        ops = reach(ops, "left", sh("left", ((-2.0, 14.0, 18.0)[k], 16.0, (-14.0, -10.0, 4.0)[k])), (-0.6, 0.0, 0.5, -0.4, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (18, 19, 20):  # 3 Drop: aufwaerts fliegen (Fluegelschlag hoch/runter), dann fallen lassen
        k = pose - 18
        ops = leg("right", (-0.2, -0.35, 0.15)[k], 0.4, 0.3, 0.1) + leg("left", (-0.35, -0.2, 0.1)[k], 0.4, 0.3, 0.1)
        ops += body((0.15, 0.1, -0.05)[k]) + head((-0.2, -0.1, 0.3)[k]) + jaw((0.3, 0.2, 0.55)[k])
        ops += (wings(0.85, -0.45, 1.4, 0.5), wings(0.55, 0.45, 1.1, 0.3), wings(0.15, -0.6, 0.2, 0.05))[k]
        if k < 2:
            ops = reach(ops, "right", sh("right", (-10.0, 30.0, -6.0)), (-0.3, 0.0, -0.4, -0.3, 0.0))
            ops = club_in(ops, "right", (-0.3, 0.9, -0.2))
            ops = reach(ops, "left", sh("left", (12.0, 28.0, -6.0)), (-0.3, 0.0, 0.4, -0.3, 0.0))
        else:
            ops = reach(ops, "right", sh("right", (-6.0, -30.0, 4.0)), (-2.8, 0.0, -0.2, -0.6, 0.0))
            ops = club_in(ops, "right", (0.0, -0.75, 0.65))
            ops = reach(ops, "left", sh("left", (18.0, -16.0, -6.0)), (-1.5, 0.0, 1.0, -0.3, 0.0))
        ops = spread(fist(ops, "right"), "left") if k == 2 else relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 22:   # 4 Feuerstrahl: Ausfallschritt, Rechte stuetzt sich auf die senkrechte Keule, Linke gestreckt, offen
        ops = leg("right", -0.75, 0.6, 0.35, 0.12) + leg("left", 0.55, 0.15, 0.1, 0.12) + body(0.3, -0.12) + head(-0.3, 0.1) + jaw(0.55)
        ops += wings(0.3, -0.05, 0.55, 0.15)
        ops = ground(ops)
        ops = club_upright(ops, -20.0, -26.0)
        ops = reach(ops, "right", club_pt((0, 0, 0)), (-0.9, 0.0, -0.3, -0.4, 0.0))
        ops = reach(ops, "left", sh("left", (2.0, 2.0, -38.0)), (-1.55, 0.0, -0.05, -0.05, 0.0))
        ops = hand(fist(ops, "right"), "left", -1.35, -0.15, 0.5, -0.7)      # Handflaeche nach vorn, Finger gespreizt
        ops = tnt_away(ops)
    elif pose == 23:   # 5 Beschwoerung: steht still, Keule abgestellt (Rechte drauf), Linke zum Himmel, Fluegel weit
        ops = leg("right", 0.0, 0.0, 0.0, 0.12) + leg("left", 0.0, 0.0, 0.0, 0.12) + body(-0.05) + head(-0.45) + jaw(0.35)
        ops += wings(0.55, -0.2, 1.05, 0.3)
        ops = ground(ops)
        ops = club_upright(ops, -20.0, -20.0)
        ops = reach(ops, "right", club_pt((0, 0, 0)), (-0.9, 0.0, -0.2, -0.4, 0.0))
        ops = reach(ops, "left", sh("left", (6.0, -38.0, -4.0)), (-3.0, 0.0, 0.2, -0.1, 0.0))
        ops = spread(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 24:   # 6 Ransaugen: vorgebeugt, Rechte auf der senkrecht seitlich stehenden Keule, Linke nach hinten
        ops = leg("right", -0.2, 0.3, 0.25, 0.22) + leg("left", -0.35, 0.35, 0.3, 0.22) + body(0.6) + head(-0.75) + jaw(1.0)
        ops += wings(0.35, 0.1, 0.7, 0.2)
        ops = ground(ops)
        ops = club_upright(ops, -30.0, -16.0)
        ops = reach(ops, "right", club_pt((0, 0, 0)), (-0.8, 0.0, -0.4, -0.4, 0.0))
        ops = reach(ops, "left", sh("left", (8.0, 22.0, 28.0)), (0.9, 0.0, 0.3, -0.1, 0.0))
        ops = spread(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose in (25, 26):  # 7 Stampfer: rechtes Bein hoch, dann vor sich aufstampfen; Blick nach unten, linker Arm haengt locker
        if pose == 25:
            ops = leg("right", -1.6, 1.45, 0.15, 0.1) + leg("left", -0.15, 0.15, 0.05, 0.1) + body(-0.1, 0.0, 0.08) + head(0.4) + jaw(0.25)
            ops += wings(0.35, -0.1, 0.6, 0.2)
        else:
            ops = leg("right", -0.7, 0.35, 0.3, 0.15) + leg("left", -0.4, 0.45, 0.35, 0.1) + body(0.4) + head(0.3) + jaw(0.55)
            ops += wings(0.45, 0.15, 0.8, 0.25)
        ops = ground(ops)
        ops = reach(ops, "right", (-25.0, -24.0, 4.0), (0.15, 0.0, -0.2, -0.35, 0.0))
        ops = club_in_ground(ops, "right", (-0.3, 0, 1.0))         # schleift hinten rechts ueber den Boden
        ops = reach(ops, "left", sh("left", (5.0, 35.0, 1.0)), (-0.1, 0.0, 0.15, -0.3, 0.0))   # haengt locker neben ihm
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 27:   # 8 Lava-Heilung: Keule neben sich abgestellt, beide Arme zum Himmel
        ops = leg("right", 0.0, 0.0, 0.0, 0.14) + leg("left", 0.0, 0.0, 0.0, 0.14) + body(-0.15) + head(-0.55) + jaw(0.45)
        ops += wings(0.6, -0.25, 1.1, 0.35)
        ops = ground(ops)
        ops = club_upright(ops, -34.0, -6.0)                       # kurz neben sich abgestellt
        ops = reach(ops, "right", sh("right", (-6.0, -38.0, 2.0)), (-3.0, 0.0, -0.2, -0.1, 0.0))
        ops = reach(ops, "left", sh("left", (6.0, -38.0, 2.0)), (-3.0, 0.0, 0.2, -0.1, 0.0))
        ops = spread(spread(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 28:   # Statue: Schrei. Keule senkrecht nach oben gestreckt, Fluegel weit, Maul ganz offen, Blick hoch
        ops = leg("right", 0.12, 0.1, 0.0, 0.24) + leg("left", -0.2, 0.15, 0.1, 0.24) + body(-0.22) + head(-0.6) + jaw(1.0)
        ops = spread_wings(ops, *_WING_SCHREI)                     # weit aufgespannt, Handgelenke ueber dem Kopf
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (-3.0, -40.0, 1.0)), (-3.0, 0.0, -0.15, -0.05, 0.0))
        ops = club_in(ops, "right", (-0.05, -1.0, 0.08))           # Keulenkopf zeigt in den Himmel
        ops = reach(ops, "left", sh("left", (30.0, -14.0, -6.0)), (-1.2, 0.0, 1.2, -0.25, 0.0))   # Linke offen zur Seite
        ops = spread(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 29:   # Statue: Flug. Schwebt knapp ueber dem Boden, Fluegel ausgebreitet, Keule und Beine haengen leicht
        # angewinkelt, Blick nach unten (Glutrisse wie bei der Lava-Heilung kommen ueber die Fassung "hell")
        ops = leg("right", -0.25, 0.45, 0.3, 0.12, flat=False) + leg("left", -0.4, 0.55, 0.3, 0.12, flat=False)
        ops += body(0.12) + head(0.55) + jaw(0.25)
        ops = spread_wings(ops, *_WING_FLUG)                       # aufgespannt wie im Gleitflug
        ops = ground(ops) + move((0, -18.0, 0))                    # gut einen Block ueber dem Boden (Massstab 1)
        ops = reach(ops, "right", sh("right", (-12.0, 30.0, -8.0)), (-0.35, 0.0, -0.4, -0.45, 0.0))
        ops = club_in(ops, "right", (-0.2, 1.0, -0.25))            # haengt schraeg nach unten vorn
        ops = reach(ops, "left", sh("left", (14.0, 28.0, -10.0)), (-0.35, 0.0, 0.4, -0.45, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 30:   # Statue: Stampfattacke. Steht aufrecht, rechtes Knie hoch gerissen, Blick direkt vor sich nach unten
        ops = leg("right", -1.65, 1.45, 0.15, 0.1) + leg("left", -0.1, 0.12, 0.04, 0.1) + body(0.0) + head(0.7) + jaw(0.35)
        ops += wings(0.35, -0.1, 0.6, 0.2)
        ops = ground(ops)
        ops = reach(ops, "right", (-25.0, -24.0, 4.0), (0.15, 0.0, -0.2, -0.35, 0.0))
        ops = club_in_ground(ops, "right", (-0.3, 0, 1.0))
        ops = reach(ops, "left", sh("left", (6.0, 34.0, -2.0)), (-0.1, 0.0, 0.15, -0.3, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 31:   # TP8 Tod: taumelt zurueck, Kopf in den Nacken, die Rechte oeffnet sich (Keule rutscht heraus)
        ops = leg("right", 0.25, 0.15, 0.05, 0.2) + leg("left", -0.35, 0.3, 0.2, 0.2) + body(-0.32, 0.12, 0.06) + head(-0.6, 0.15) + jaw(0.9)
        ops += wings(0.35, 0.2, 0.5, 0.15, l=(0.5, 0.25, 0.7, 0.2))
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (-14.0, 34.0, -6.0)), (-0.3, 0.0, -0.5, -0.3, 0.0))
        ops = club_in_ground(ops, "right", (-0.6, 0, -0.8))
        ops = reach(ops, "left", lambda m: _pt(m, "body", (6.0, -26.0, -10.0)), (-1.3, 0.0, 0.6, -1.6, 0.0))   # greift sich an die Brust
        ops = spread(hand(ops, "right", -0.35, 0.0, 0.3, -0.4), "left")
        ops = tnt_away(ops)
    elif pose in (32, 33, 34, 37):  # TP8 Tod: linkes Knie (rechter Fuss vorn); 33/37: baeumt sich auf; 34: Knie, Kopf hebt sich
        TH, SH, HK = KNEE
        ops = leg("right", -1.25, 1.8, -1.0, 0.22) + leg("left", TH, SH, HK, 0.12, flat=False)
        if pose == 32:
            ops += body(0.32, -0.1) + head(0.3, 0.1) + jaw(0.35)
            ops += wings(0.3, 0.12, 0.25, 0.05, l=(0.35, 0.1, 0.3, 0.05))
        elif pose == 34:   # keucht: Oberkoerper hebt sich, Kopf halb hoch, Maul offen
            ops += body(0.18, 0.08, -0.05) + head(-0.15, -0.2) + jaw(0.75)
            ops += wings(0.4, 0.2, 0.35, 0.1, l=(0.45, 0.2, 0.4, 0.1))
        elif pose == 33:
            ops += body(-0.38) + head(-0.85) + jaw(1.0)
            ops = spread_wings(ops, *_WING_SCHREI)
        else:              # 37: zweite Haltung beim Aufbaeumen (zuckt, Kopf zur Seite, Arme hoeher)
            ops += body(-0.3, 0.12, 0.08) + head(-0.7, 0.35, 0.15) + jaw(0.85)
            ops = spread_wings(ops, *_WING_SCHREI)
        m = apply_pose(E, ops)
        low = max(_low(E, m, ("left_shin",)), _low(E, m, ("right_hoof",)))
        ops = ops + move((0, FEET[1] - low, 0))
        if pose == 32:
            ops = reach(ops, "right", lambda m: _pt(m, "right_shin", (0.0, -2.0, -6.0)), (-0.9, 0.0, -0.3, -0.5, 0.0))   # stuetzt sich aufs Knie
            ops = reach(ops, "left", (24.0, FEET[1] - 4.0, -24.0), (-0.9, 0.0, 0.3, -0.3, 0.0))     # Linke auf dem Boden
            ops = hand(relaxed(ops, "right"), "left", -0.5, 0.0, 0.35, -0.3)
        elif pose == 34:
            ops = reach(ops, "right", lambda m: _pt(m, "right_shin", (0.0, -4.0, -6.0)), (-0.9, 0.0, -0.3, -0.5, 0.0))
            ops = reach(ops, "left", (26.0, FEET[1] - 3.0, -20.0), (-0.9, 0.0, 0.3, -0.3, 0.0))
            ops = hand(hand(ops, "right", 0.6), "left", -0.4, 0.0, 0.35, -0.3)
        elif pose == 33:
            ops = reach(ops, "right", sh("right", (-30.0, -24.0, 6.0)), (-2.2, 0.0, -1.2, -0.3, 0.0))
            ops = reach(ops, "left", sh("left", (30.0, -24.0, 6.0)), (-2.2, 0.0, 1.2, -0.3, 0.0))
            ops = spread(spread(ops, "right"), "left")
        else:
            ops = reach(ops, "right", sh("right", (-24.0, -32.0, 2.0)), (-2.4, 0.0, -1.0, -0.3, 0.0))
            ops = reach(ops, "left", sh("left", (34.0, -16.0, 10.0)), (-2.0, 0.0, 1.3, -0.3, 0.0))
            ops = spread(hand(ops, "right", 0.7), "left")
        ops = club_ground(ops, (-36.0, 0.0, -30.0), (-0.3, 0, -1.0))          # liegt schon (im Spiel ausgeblendet)
        ops = tnt_away(ops)
    elif pose in (35, 36):  # 0.68.2: auf allen vieren – beide Knie am Boden, Haende vorn aufgestuetzt; 36: keucht, Kopf hoch
        TH, SH, HK = KNEE
        ops = leg("right", TH, SH, HK, 0.2, flat=False) + leg("left", TH, SH, HK, 0.2, flat=False)
        if pose == 35:
            ops += body(1.05) + head(0.55) + jaw(0.4)
            ops += wings(0.55, 0.35, 0.3, 0.1, l=(0.6, 0.35, 0.35, 0.1))
        else:
            ops += body(0.9, 0.0, 0.06) + head(-0.45, 0.0, -0.1) + jaw(0.95)
            ops += wings(0.75, 0.5, 0.45, 0.15, l=(0.8, 0.5, 0.5, 0.15))
        m = apply_pose(E, ops)
        low = max(_low(E, m, ("left_shin",)), _low(E, m, ("right_shin",)))
        ops = ops + move((0, FEET[1] - low, 0))
        ops = reach(ops, "right", (-20.0, FEET[1] - 2.0, -36.0), (-0.9, 0.0, -0.3, -0.3, 0.0))
        ops = reach(ops, "left", (20.0, FEET[1] - 2.0, -34.0), (-0.9, 0.0, 0.3, -0.3, 0.0))
        ops = hand(hand(ops, "right", -0.4, 0.0, 0.35, -0.3), "left", -0.4, 0.0, 0.35, -0.3)
        ops = club_ground(ops, (-36.0, 0.0, -30.0), (-0.3, 0, -1.0))
        ops = tnt_away(ops)
    elif pose == 38:   # 0.79 oben_vorn: Arm vorn herum hoch, Keule steil nach oben vor dem Koerper (vor oben_ausholen)
        ops = leg("right", 0.05, 0.1, 0.0, 0.18) + leg("left", -0.15, 0.12, 0.05, 0.18) + body(-0.1) + head(-0.15) + jaw(0.2)
        ops += wings(0.3, -0.15, 0.5, 0.15)
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (4.0, -14.0, -30.0)), (-2.0, 0.0, 0.2, -0.5, 0.0))
        ops = club_in(ops, "right", (0.05, -0.9, -0.4))
        ops = reach(ops, "left", sh("left", (4.0, 30.0, -10.0)), (-0.3, 0.0, 0.2, -0.3, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 39:   # 0.79 seite_vorn: Arm vor dem Koerper angehoben, Keule schraeg hoch nach vorn (vor seite_ausholen)
        ops = leg("right", 0.1, 0.25, 0.25, 0.22) + leg("left", -0.3, 0.25, 0.25, 0.22)
        ops += body(0.3, -0.3, 0.03) + head(-0.3, 0.18) + jaw(0.2) + wings(0.25, 0.0, 0.5, 0.1)
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (8.0, -4.0, -30.0)), (-1.6, 0.0, 0.6, -0.9, 0.0))
        ops = club_in(ops, "right", (0.5, -0.75, -0.45))
        ops = reach(ops, "left", sh("left", (-2.0, 16.0, -14.0)), (-0.6, 0.0, 0.5, -0.4, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    elif pose == 40:   # 0.79 horn_bruellen: Kopf in den Nacken, Maul weit auf, Fluegel auf; Linke faehrt zum Kopf
        ops = leg("right", 0.15, 0.1, 0.0, 0.22) + leg("left", -0.25, 0.2, 0.1, 0.22) + body(-0.3, 0.1) + head(-0.75, -0.2, 0.15) + jaw(1.0)
        ops = spread_wings(ops, *_WING_SCHREI)
        ops = ground(ops)
        ops = reach(ops, "right", sh("right", (-12.0, 34.0, -8.0)), (-0.3, 0.0, -0.4, -0.3, 0.0))
        ops = club_in_ground(ops, "right", (-0.4, 0, -0.9))
        ops = reach(ops, "left", lambda m: _pt(m, "head", (2.0, -4.0, -12.0)), (-2.3, 0.0, 0.6, -1.4, 0.0))
        ops = hand(fist(ops, "right"), "left", 0.5, 0.5, 0.2, 0.3)
        ops = tnt_away(ops)
    elif pose in (41, 42):   # 0.79 horn_knie: linkes Knie am Boden, Kopf gesenkt, Linke fasst an den Hornstumpf
        TH, SH, HK = KNEE
        ops = leg("right", -1.25, 1.8, -1.0, 0.22) + leg("left", TH, SH, HK, 0.12, flat=False)
        if pose == 41:
            ops += body(0.35, 0.05) + head(0.45, 0.2, 0.15) + jaw(0.55)
            ops += wings(0.35, 0.15, 0.4, 0.1, l=(0.4, 0.15, 0.45, 0.1))
        else:              # keucht: Kopf ein Stueck hoeher, Maul weiter auf
            ops += body(0.25, 0.1) + head(0.15, 0.3, 0.2) + jaw(0.85)
            ops += wings(0.45, 0.2, 0.5, 0.15, l=(0.5, 0.2, 0.55, 0.15))
        m = apply_pose(E, ops)
        low = max(_low(E, m, ("left_shin",)), _low(E, m, ("right_hoof",)))
        ops = ops + move((0, FEET[1] - low, 0))
        ops = reach(ops, "right", lambda m: _pt(m, "right_shin", (0.0, -3.0, -6.0)), (-0.9, 0.0, -0.3, -0.5, 0.0))   # stuetzt sich aufs Knie
        ops = club_in_ground(ops, "right", (-0.5, 0, -0.85))
        ops = reach(ops, "left", lambda m: _pt(m, "right_horn1", (0.0, 0.0, 0.0)), (-2.6, 0.0, 0.9, -1.6, 0.0))
        ops = hand(fist(ops, "right"), "left", 0.7, 0.8, 0.15, 0.5)      # umfasst den Stumpf
        ops = tnt_away(ops)
    elif pose in (43, 44):   # 0.79 arm_halten: Keule liegt am Boden, die Rechte presst sich auf die linke Schulter
        if pose == 43:
            ops = leg("right", 0.1, 0.2, 0.15, 0.22) + leg("left", -0.3, 0.3, 0.2, 0.22) + body(0.35, -0.25, 0.12) + head(-0.4, -0.3, 0.1) + jaw(0.95)
            ops += wings(0.4, 0.15, 0.6, 0.15, l=(0.55, 0.3, 0.8, 0.25))
        else:              # kruemmt sich weiter, Kopf nach unten
            ops = leg("right", -0.2, 0.4, 0.3, 0.22) + leg("left", -0.4, 0.45, 0.3, 0.22) + body(0.6, -0.15, 0.15) + head(0.2, -0.2, 0.1) + jaw(0.6)
            ops += wings(0.35, 0.2, 0.45, 0.1, l=(0.5, 0.35, 0.7, 0.2))
        ops = ground(ops)
        ops = reach(ops, "right", lambda m: _pt(m, "left_arm", (-1.0, 4.0, -8.0)), (-1.3, 0.0, 1.1, -1.7, 0.0))
        ops = hand(ops, "right", 0.6, 0.7, 0.2, 0.4)
        ops = reach(ops, "left", sh("left", (4.0, 30.0, -6.0)), (-0.3, 0.0, 0.2, -0.3, 0.0))   # (im Spiel ausgeblendet)
        ops = club_ground(ops, (-30.0, 12.0, -30.0), (-0.35, 0, -1.0))   # liegt vorn rechts am Boden
        ops = relaxed(ops, "left")
        ops = tnt_away(ops)
    elif pose == 45:   # 0.79 keule_heben: tief gebeugt, die Rechte greift die liegende Keule
        ops = leg("right", -0.75, 0.75, 0.45, 0.22) + leg("left", -0.55, 0.6, 0.4, 0.22) + body(0.9, 0.2) + head(-0.2, 0.2) + jaw(0.4)
        ops += wings(0.35, 0.25, 0.5, 0.15)
        ops = ground(ops)
        ops = club_ground(ops, (-30.0, 12.0, -30.0), (-0.35, 0, -1.0))
        ops = reach(ops, "right", club_pt((0, 0, 0)), (-1.2, 0.0, -0.3, -0.4, 0.0))
        ops = reach(ops, "left", sh("left", (4.0, 30.0, -6.0)), (-0.3, 0.0, 0.2, -0.3, 0.0))
        ops = relaxed(fist(ops, "right"), "left")
        ops = tnt_away(ops)
    else:
        ops = tnt_away([])
    _SATAN[key] = ops
    return ops

# Michael (MB2, 0.25): eigene Haltungen, Reihenfolge = MichaelBoss.POSE_*
MICHAEL_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen", "schild", "aufladen", "druckwelle",
                      "erwachen", "wacht", "tod_knie", "tod_keuchen", "tod_zusammen"]   # TP11 (0.69): Michaels Tod

def michael_pose(variant, pose, names):
    """Statuenhaltung auf dem Sockel (alle vier Statuen-Posen gleich): "wacht"."""
    return michael_living(variant, 9, names)

def michael_living(variant, pose, names):
    lean = lambda rx, ry=0.0: [(_all(names), FEET, (rx, ry, 0))]
    body = lambda rx, ry=0.0, rz=0.0: [(["body"], "@body", (rx, ry, rz))]
    head = lambda rx, ry=0.0, rz=0.0: [(["head"], "@head", (rx, ry, rz))]
    leg = lambda s, rx, knee=0.0: [([f"{s}_leg"], f"@{s}_leg", (rx, 0, 0))] + ([([f"{s}_shin"], f"@{s}_shin", (knee, 0, 0))] if knee else [])
    arm = lambda s, rx, ry=0.0, rz=0.0: [([f"{s}_arm"], f"@{s}_arm", (rx, ry, rz))]
    fore = lambda s, rx, ry=0.0, rz=0.0: [([f"{s}_forearm"], f"@{s}_forearm", (rx, ry, rz))]
    sword = lambda rx, ry=0.0, rz=0.0: [(["sword"], "@sword", (rx, ry, rz))]
    shield = lambda rx, ry=0.0, rz=0.0: [(["shield"], "@shield", (rx, ry, rz))]
    wings = lambda ry, rz, rx=0.0: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (rx, sx * ry, sx * rz))])
    cape = lambda rx: [(["cape"], "@cape", (rx, 0, 0))]
    if pose == 0:      # bereit: Grundhaltung, Fluegel halb offen
        return head(0.05)
    if pose in (1, 2):  # schreiten: Beine im Wechsel, hinteres Knie gebeugt, Umhang weht
        a = 0.42 if pose == 1 else -0.42
        rk, lk = (0.0, 0.55) if pose == 1 else (0.55, 0.0)
        return leg("right", -a, rk) + leg("left", a, lk) + body(0.06, a * 0.12) + arm("left", -a * 0.25) \
            + cape(0.25) + wings(-0.05, -0.05)
    if pose == 3:      # ausholen: Schwert hoch ueber die rechte Schulter, Oberkoerper dreht auf, Fluegel hoch
        return leg("right", 0.25) + leg("left", -0.3, 0.25) + body(-0.12, 0.35) + arm("right", -2.4, 0, -0.35) \
            + fore("right", 0.6) + sword(0.5) + head(-0.15) + wings(0.25, 0.25) + cape(0.15)
    if pose == 4:      # zuschlagen: Hieb schraeg nach vorn unten, tief vorgebeugt, Ausfallschritt
        return leg("right", -0.55, 0.35) + leg("left", 0.35, 0.3) + body(0.35, -0.35) \
            + arm("right", -0.9, 0, 0.45) + fore("right", 0.35) + sword(1.2, 0, 1.25) + head(-0.2) + wings(0.15, 0.1) + cape(0.35)
    if pose == 5:      # Schildblock: Schild hoch vor Brust und Gesicht, geduckt, Schwert zurueck
        return lean(0.08) + leg("right", 0.35, 0.55) + leg("left", -0.35, 0.3) + arm("left", -0.9, 0.7, 0.0) \
            + fore("left", -0.2) + shield(1.1, -0.15) + arm("right", 0.35, 0, 0.1) + fore("right", 0.7) + head(0.3) \
            + wings(-0.25, -0.1)
    if pose == 6:      # aufladen: Schwert senkrecht zum Himmel, Fluegel weit nach oben, Blick hinauf
        return arm("right", -2.75, 0, -0.1) + fore("right", 1.2) + sword(0.15) + head(-0.45) + wings(0.5, -0.2, -0.1) \
            + body(-0.08) + leg("left", -0.15)
    if pose == 7:      # Heilige Druckwelle: kniet, rammt das Schwert mit der Spitze in den Boden, Fluegel nach vorn
        return [(_all(names), "+", (0, 10.5, 0))] + leg("right", -1.45, 1.45) + leg("left", 0.15, 1.5) \
            + body(0.3) + arm("right", -0.9) + fore("right", 0.9) + sword(2.75) + head(0.15) + wings(0.3, 0.15, 0.3)
    if pose == 8:      # erwachen: richtet sich auf, Arme und Fluegel weit, Kopf hoch
        return body(-0.15) + head(-0.4) + arm("right", -0.4, 0, -0.9) + arm("left", -0.4, 0, 0.9) + fore("right", 0.6) \
            + fore("left", 0.6) + wings(0.5, -0.15, -0.1) + cape(0.1)
    kneel = lambda: [(_all(names), "+", (0, 10.5, 0))] + leg("right", -1.45, 1.45) + leg("left", 0.15, 1.5)
    if pose == 10:     # TP11 tod_knie: kniet wie bei der Druckwelle, stuetzt sich schwer auf das senkrecht steckende Schwert
        return kneel() + body(0.42, 0.08) + arm("right", -0.62, 0, 0.12) + fore("right", 0.55) + sword(2.6, 0, -0.1) \
            + head(0.55) + arm("left", 0.25, 0, 0.22) + fore("left", 0.25) + shield(-0.35, 0.2, 0.25) \
            + wings(-0.15, 0.35, -0.95) + cape(0.05)
    if pose == 11:     # TP11 tod_keuchen: hebt Kopf und Schultern, ringt nach Luft
        return kneel() + body(0.34, 0.07) + arm("right", -0.55, 0, 0.12) + fore("right", 0.55) + sword(2.6, 0, -0.1) \
            + head(0.22) + arm("left", 0.21, 0, 0.25) + fore("left", 0.23) + shield(-0.35, 0.2, 0.25) \
            + wings(-0.13, 0.28, -0.85) + cape(0.08)   # 0.69.1: dezenter (Kopf/Schultern nur leicht hoch)
    if pose == 12:     # TP11 tod_zusammen: klappt nach vorn zusammen, Arme haengen, Fluegel sinken (Schwert/Schild sind abgeloest)
        return kneel() + body(0.95, -0.12, 0.1) + head(0.6, 0.15) + arm("right", 0.55, 0, 0.15) + fore("right", 0.15) \
            + arm("left", 0.6, 0, -0.1) + fore("left", 0.1) + wings(-0.1, 0.7, -0.9) + cape(-0.2)
    if pose == 9:      # wacht (Statue auf dem Sockel): Schwert mit der Spitze vor sich auf dem Boden, Kopf gesenkt, Fluegel angelegt
        return head(0.35) + arm("right", 0.0, 0, 0.3) + fore("right", 0.9) + sword(1.9, 0, 0.3) + arm("left", 0.2, -0.2, 0.1) \
            + fore("left", 0.9) + shield(-1.15, 0.25) + wings(-0.35, -0.2)
    return []

# Behemoth (MB5, Phase 5 Schritt 5): eigene Haltungen, Reihenfolge = BehemothFigure.POSE_*
BEHEMOTH_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen", "luftholen", "feuer", "ducken",
                       "stampfen", "erwachen", "wacht",
                       # TP10 (0.71): Tod – taumeln, unkontrolliert speien in vier Richtungen, aufbaeumen; Axt im Boden
                       "tod_taumeln", "tod_speien_links", "tod_speien_rechts", "tod_speien_oben", "tod_speien_unten",
                       "tod_aufbaeumen", "tod_axt"]
_BEHEMOTH = {}

def _behemoth_entries():
    """Teile der Figur in Grundhaltung (fuer die Griffrechnung)."""
    if "entries" not in _BEHEMOTH:
        root = gm.build("behemoth")
        var = root.children[0]
        _BEHEMOTH["entries"] = [e for e in walk(var, np.eye(4), []) if e["part"] is not var]
    return _BEHEMOTH["entries"]

HAND = (0, 11.5, 0)                       # Mitte der Klaue im Unterarm
AXE_EDGE = (0, -23, -12.6)                # TP10: Mitte der Schneide (lokal; +y zeigt zum Knauf, Schneide bei -z)
AXE_STUCK_AT = (-22, 29, -16)             # TP10: dort steckt die Schneide (FEET y = 24 = Boden, also 5 px tief)

def _pt(mats, part, local):
    return (mats[part] @ np.array([*local, 1.0]))[:3]

def _reach(entries, ops, side, target, guess, hand=None):
    """Arm so drehen, dass die Klaue {target} erreicht (Punkt oder Funktion der Matrizen). Oberarm (rx, ry, rz) und
    Unterarm (rx, ry); kleine Abweichung von der Schaetzung {guess} wird bevorzugt, damit das Gelenk natuerlich bleibt."""
    from scipy.optimize import minimize
    def ops_for(q):
        return ops + [([f"{side}_arm"], f"@{side}_arm", (q[0], q[1], q[2])),
                      ([f"{side}_forearm"], f"@{side}_forearm", (q[3], q[4], 0.0))]
    def cost(q):
        mats = apply_pose(entries, ops_for(q))
        t = target(mats) if callable(target) else np.array(target, float)
        d = _pt(mats, f"{side}_forearm", hand or HAND) - t
        return float(d @ d) + 0.08 * float(np.sum((np.array(q) - np.array(guess)) ** 2)) + 40.0 * max(0.0, q[3]) ** 2
    best = None
    for start in (guess, [g * 0.5 for g in guess], [0, 0, 0, 0, 0]):
        r = minimize(cost, start, method="Nelder-Mead", options={"xatol": 1e-4, "fatol": 1e-6, "maxiter": 4000})
        if best is None or r.fun < best.fun: best = r
    q = best.x
    mats = apply_pose(entries, ops_for(q))
    t = target(mats) if callable(target) else np.array(target, float)
    _BEHEMOTH.setdefault("miss", []).append((side, float(np.linalg.norm(_pt(mats, f"{side}_forearm", hand or HAND) - t))))
    return ops_for(q)

def behemoth_pose(variant, pose, names):
    """Statuenhaltung auf dem Sockel und als Trophaee: "wacht"."""
    return behemoth_living(variant, 10, names)

def behemoth_living(variant, pose, names):
    key = ("pose", pose)
    if key in _BEHEMOTH: return _BEHEMOTH[key]
    entries = _behemoth_entries()
    allp = _all(names)
    body = lambda rx, ry=0.0, rz=0.0: [(["body"], "@body", (rx, ry, rz))]
    head = lambda rx, ry=0.0, rz=0.0: [(["head"], "@head", (rx, ry, rz))]
    jaw = lambda rx: [(["jaw"], "@jaw", (rx, 0, 0))]
    leg = lambda s, rx, knee=0.0, rz=0.0: [([f"{s}_leg"], f"@{s}_leg", (rx, 0, rz))] + ([([f"{s}_shin"], f"@{s}_shin", (knee, 0, 0))] if knee else [])
    tail = lambda rx, ry=0.0: [(["tail"], "@tail", (rx, ry, 0)), (["tail_mid"], "@tail_mid", (rx * 0.5, ry, 0))]
    wings = lambda ry, rz, rx=0.0: sides(lambda sx, s: [([f"{s}_wing"], f"@{s}_wing", (rx, sx * ry, sx * rz))])
    axe = lambda rx, ry=0.0, rz=0.0: [(["axe"], "=", (rx, ry, rz))]          # Axt absolut in der Welt
    sink = lambda dy: [(allp, "+", (0, dy, 0))]
    def aim(d, edge=(0, 0, -1)):
        """Axt so drehen, dass das Blatt in Richtung {d} zeigt und die Schneide moeglichst nach {edge}."""
        y = -np.array(d, float); y /= np.linalg.norm(y)                    # lokal +y zeigt zum Knauf
        e = np.array(edge, float); e -= y * (e @ y); e /= np.linalg.norm(e)
        z = -e                                                              # Schneide liegt bei lokal -z
        x = np.cross(y, z)
        return axe(*gm.euler_of(np.column_stack([x, y, z])))
    def swing(ops, right, rguess, d, edge=(0, 0, -1), left=None, lguess=(-0.6, 0.0, 0.3, -0.7, 0.0)):
        """0.38.1: Axt nur in der Rechten. Rechte Klaue an {right} (Weltpunkt), Blatt in Richtung {d},
        linke Klaue frei an {left} (Weltpunkt, None = haengt locker)."""
        ops = _reach(entries, ops, "right", right, rguess) + aim(d, edge)
        return _reach(entries, ops, "left", left, lguess) if left is not None else ops
    if pose == 0:      # bereit: Axt in der Rechten vor der Huefte, Blatt schraeg nach vorn oben, linke Klaue offen
        ops = head(0.05) + wings(-0.05, 0.0)
        ops = swing(ops, (-14, -4, -14), (-0.8, 0, -0.1, -0.9, 0), (0.15, -0.8, -0.55), left=(14, -4, -13))
    elif pose in (1, 2):  # stapfen: kurze Beine im Wechsel, Rumpf schaukelt, Schwanz pendelt, Arme gegenlaeufig
        a = 0.38 if pose == 1 else -0.38
        rk, lk = (0.0, 0.45) if pose == 1 else (0.45, 0.0)
        ops = leg("right", -a, rk) + leg("left", a, lk) + body(0.04, a * 0.18, -a * 0.12) + tail(0.0, -a * 0.6) + head(0.05)
        ops = swing(ops, (-14, -4, -14 + a * 5), (-0.8, 0, -0.1, -0.9, 0), (0.15, -0.8, -0.55),
                    left=(14, -3, -12 - a * 6))
    elif pose == 3:    # ausholen: Axt hoch ueber die rechte Schulter, Blatt hinten; linke Klaue nach vorn zum Ausgleich
        ops = leg("right", 0.2) + leg("left", -0.3, 0.2) + body(-0.12, 0.4) + head(-0.15, -0.2) + wings(0.2, 0.15) + tail(0.1, 0.4)
        ops = swing(ops, (-13, -33, 0), (-2.6, 0, -0.3, -0.6, 0), (0.1, -0.5, 0.85), (0, -0.5, 1),
                    left=(10, -14, -19), lguess=(-1.3, 0, 0.2, -0.5, 0))
    elif pose == 4:    # zuschlagen: einhaendiger Hieb nach vorn unten, tief vorgebeugt, Ausfallschritt, linker Arm nach hinten
        ops = leg("right", -0.45, 0.3) + leg("left", 0.3, 0.25) + body(0.4, -0.2) + head(-0.1) + wings(0.1, 0.05) + tail(-0.1, -0.3)
        ops = swing(ops, (-7, -3, -25), (-1.3, 0, 0.3, -0.3, 0), (0.05, 0.55, -0.85), (0, 1, -0.4),
                    left=(17, -8, 6), lguess=(0.5, 0, 0.4, -0.3, 0))
    elif pose == 5:    # luftholen: zuruecklehnen, Kopf hoch, Brust blaeht sich, Arme auseinander
        ops = body(-0.28) + head(-0.55) + jaw(0.15) + wings(0.45, -0.1, -0.1) + tail(0.2) + leg("left", -0.15)
        ops = _reach(entries, ops, "right", (-21, -6, -4), (-0.3, 0, -0.6, -0.6, 0)) + axe(0.1, 0, -0.35)
        ops = _reach(entries, ops, "left", (21, -8, -6), (-0.5, 0, 0.6, -0.6, 0))
    elif pose == 6:    # Feuerspucken: Kopf weit vorgestreckt, Maul offen, linke Klaue stuetzt
        ops = body(0.32) + head(0.2) + jaw(0.85) + wings(0.35, 0.2) + tail(-0.15) + leg("right", 0.15) + leg("left", -0.25, 0.2)
        ops = _reach(entries, ops, "right", (-18, 0, -8), (-0.4, 0, -0.3, -0.7, 0)) + axe(0.3, 0, -0.5)
        ops = _reach(entries, ops, "left", (15, -12, -18), (-1.4, 0, 0.3, -0.5, 0))
    elif pose == 7:    # ducken: geht in die Knie, Arme und Axt hoch (Absprung zum Stampfen)
        ops = leg("right", -0.55, 0.85) + leg("left", -0.55, 0.85) + body(0.2) + head(-0.25) + wings(0.5, -0.2, -0.15) + tail(0.25)
        ops = swing(ops, (-11, -35, -6), (-2.8, 0, -0.1, -0.4, 0), (0.2, -0.95, 0.2), (0, 0, -1),
                    left=(11, -35, -6), lguess=(-2.8, 0, 0.3, -0.4, 0))
    elif pose == 8:    # stampfen: schwere Landung, breitbeinig, Klauen weit nach unten, Bruellen
        ops = leg("right", -0.5, 0.9, -0.25) + leg("left", -0.5, 0.9, 0.25) + body(0.4) + head(-0.35) + jaw(0.75) \
            + wings(0.55, 0.35) + tail(-0.2)
        ops = _reach(entries, ops, "right", (-20, 4, -12), (-0.6, 0, -0.5, -0.4, 0)) + axe(1.2, 0, -0.6)
        ops = _reach(entries, ops, "left", (20, 4, -12), (-0.6, 0, 0.5, -0.4, 0))
    elif pose == 9:    # erwachen: richtet sich auf, Arme weit, Fluegel auf, Bruellen
        ops = body(-0.22) + head(-0.45) + jaw(0.7) + wings(0.55, -0.2, -0.15) + tail(0.25, 0.2)
        ops = _reach(entries, ops, "right", (-22, -26, -6), (-1.8, 0, -0.6, -0.3, 0)) + axe(-0.25, 0, -0.5)
        ops = _reach(entries, ops, "left", (22, -24, -6), (-1.8, 0, 0.6, -0.3, 0))
    elif pose == 10:   # wacht (Statue): Axt mit dem Blatt nach unten vor sich auf dem Boden, beide Klauen auf dem Knauf
        ops = head(0.35) + jaw(0.0) + wings(-0.35, -0.2) + tail(0.0, 0.25)
        # Ruhehaltung, kein Schwung: beide Klauen liegen auf dem Knauf (linke obenauf)
        ops = _reach(entries, ops, "right", (-3, -7, -19), (-1.0, 0, 0.4, -1.0, 0)) + aim((0, 1, 0))
        ops = _reach(entries, ops, "left", lambda m: _pt(m, "axe", (0, 8, 0)) + np.array([0.0, -2.0, 0.0]),
                     (-1.0, 0, -0.4, -1.0, 0))
    elif pose == 11:   # tod_taumeln: Axt ist weg, sackt vornueber, Arme haengen schlaff, Kopf schief, Fluegel haengen
        ops = body(0.3, 0.0, 0.12) + head(0.35, 0.2, 0.12) + jaw(0.3) + wings(-0.3, -0.3) + tail(-0.1, 0.25) \
            + leg("right", -0.1, 0.15) + leg("left", 0.15)
        ops = _reach(entries, ops, "right", (-17, 6, -8), (-0.3, 0, -0.2, -0.2, 0))
        ops = _reach(entries, ops, "left", (15, 8, -10), (-0.3, 0, 0.2, -0.2, 0))
    elif pose in (12, 13):  # tod_speien_links/rechts: Ruck zur Seite, Kopf weit herum, Maul weit auf, Arme schlagen um sich
        sx = 1 if pose == 12 else -1
        ops = body(0.05, sx * 0.45, sx * 0.1) + head(-0.1, sx * 0.55) + jaw(1.0) + wings(0.35, 0.15) + tail(0.1, -sx * 0.6) \
            + leg("right" if sx > 0 else "left", -0.2) + leg("left" if sx > 0 else "right", 0.2, 0.2)
        ops = _reach(entries, ops, "right", (-24 + 6 * sx, -22, 2 * sx), (-1.6, 0, -0.6, -0.3, 0))
        ops = _reach(entries, ops, "left", (22 + 4 * sx, -2, -12 * sx), (-0.6, 0, 0.6, -0.4, 0))
    elif pose == 14:   # tod_speien_oben: reisst sich nach hinten, speit in die Hoehe, Arme weit auseinander
        ops = body(-0.32) + head(-0.9) + jaw(1.0) + wings(0.55, -0.2, -0.15) + tail(0.3) + leg("left", -0.2)
        ops = _reach(entries, ops, "right", (-24, -24, -2), (-2.0, 0, -0.6, -0.3, 0))
        ops = _reach(entries, ops, "left", (24, -20, -6), (-1.8, 0, 0.6, -0.3, 0))
    elif pose == 15:   # tod_speien_unten: kruemmt sich nach vorn, speit auf den Boden, Klauen am Bauch
        ops = body(0.5) + head(0.5) + jaw(0.95) + wings(0.25, 0.3) + tail(-0.2) + leg("right", -0.25, 0.3) + leg("left", -0.25, 0.3)
        ops = _reach(entries, ops, "right", (-7, -6, -15), (-1.0, 0, 0.3, -1.0, 0))
        ops = _reach(entries, ops, "left", (7, -4, -15), (-1.0, 0, -0.3, -1.0, 0))
    elif pose == 16:   # tod_aufbaeumen: kurz vor der Explosion – Rücken durchgebogen, Arme und Fluegel weit, Maul offen
        ops = body(-0.38) + head(-0.75) + jaw(1.05) + wings(0.75, -0.25, -0.2) + tail(0.35, 0.2) + leg("right", -0.1) + leg("left", -0.1)
        ops = _reach(entries, ops, "right", (-27, -16, 2), (-1.5, 0, -0.9, -0.2, 0))
        ops = _reach(entries, ops, "left", (27, -16, 2), (-1.5, 0, 0.9, -0.2, 0))
    elif pose == 17:   # tod_axt: nur fuer die Lage der Axt – Blatt schraeg im Boden rechts vor ihm, Stiel schraeg nach oben
        ops = aim((0.75, 0.5, -0.55), (0, 1, 0))                         # Kopf unten, Schneide zeigt in den Boden
        mats = apply_pose(entries, ops)
        tip = _pt(mats, "axe", AXE_EDGE)
        ops = ops + [(["axe"], "+", tuple(np.array(AXE_STUCK_AT, float) - tip))]
    else:
        ops = []
    if pose in (7, 8):                        # gebeugte Knie: Figur so absenken bzw. anheben, dass die Fuesse auf dem Boden stehen
        mats = apply_pose(entries, ops)
        low = max(float((mats[f"{sd}_shin"] @ np.array([x, y, z, 1.0]))[1])
                  for sd in ("right", "left") for bx in next(e["part"] for e in entries if e["part"].name == f"{sd}_shin").boxes
                  for x in (bx["o"][0], bx["o"][0] + bx["s"][0]) for y in (bx["o"][1], bx["o"][1] + bx["s"][1])
                  for z in (bx["o"][2], bx["o"][2] + bx["s"][2]))
        ops = ops + sink(FEET[1] - low)
    _BEHEMOTH[key] = ops
    return ops

LIVING = {"engel": engel_living, "teufel": teufel_living, "satan": satan_living, "michael": michael_living,
          "behemoth": behemoth_living,
          "diener_engel": lambda vi, p, names: gs.engel_living(vi, p, names, FEET),
          "diener_teufel": lambda vi, p, names: gs.teufel_living(vi, p, names, FEET, teufel_living)}
LIVING_NAMES = {"engel": LIVING_POSE_NAMES, "teufel": LIVING_POSE_NAMES, "satan": SATAN_POSE_NAMES,
                "michael": MICHAEL_POSE_NAMES, "behemoth": BEHEMOTH_POSE_NAMES,
                "diener_engel": gs.LIVING_POSE_NAMES, "diener_teufel": gs.LIVING_POSE_NAMES}
# Paket 2D: Ophaniel als Mensch und Loewe (tools/gen_ophaniel_gestalten.py)
LIVING["ophaniel_mensch"] = go.mensch_living
LIVING["ophaniel_loewe"] = go.loewe_living
LIVING_NAMES["ophaniel_mensch"] = go.MENSCH_POSE_NAMES
LIVING_NAMES["ophaniel_loewe"] = go.LOEWE_POSE_NAMES
POSES["ophaniel_mensch"] = lambda vi, p, names: []
POSES["ophaniel_loewe"] = lambda vi, p, names: []
POSES["diener_engel"] = lambda vi, p, names: gs.engel_living(vi, 0, names, FEET)
POSES["diener_teufel"] = lambda vi, p, names: gs.teufel_living(vi, 0, names, FEET, teufel_living)
AZIM = -70

def apply_pose(entries, ops):
    mats = {e["part"].name: e["m"].copy() for e in entries}
    for names, pivot_ref, (rx, ry, rz) in ops:
        moved = set()
        for n in names:
            if n in mats: moved |= descendants(entries, n)
        if not moved: continue
        if pivot_ref == "=":                 # MB5: Teil absolut in der Welt ausrichten (Axt des Behemoth)
            n0 = names[0]
            p = mats[n0][:3, 3]
            d = np.eye(4); d[:3, :3] = gm.rotm(rx, ry, rz) @ mats[n0][:3, :3].T
            d = trans(*p) @ d @ trans(*(-p))
            for n in moved:
                mats[n] = d @ mats[n]
            continue
        if pivot_ref == "+":                 # 0.25: Verschiebung statt Drehung (Michael kniet)
            d = trans(rx, ry, rz)
            for n in moved:
                mats[n] = d @ mats[n]
            continue
        if isinstance(pivot_ref, tuple): p = np.array(pivot_ref, float)
        else: p = mats[pivot_ref[1:]][:3, 3] if pivot_ref[1:] in mats else np.zeros(3)
        d = trans(*p) @ rot(rx, ry, rz) @ trans(*(-p))
        for n in moved:
            mats[n] = d @ mats[n]
    return mats

# ====================================================================== Skelett (0.25.1)
# Der Client blendet jedes Item-Display fuer sich ueber (Drehung um die Item-Mitte, Verschiebung geradlinig) und
# zerlegt die Matrix dabei selbst in zwei Drehungen. Dadurch loesen sich gehaltene Dinge (Schwert, Schild) beim
# Haltungswechsel von der Hand und drehen sich manchmal durch den Koerper. Mit dem Skelett rechnet das Plugin die
# Zwischenhaltungen selbst: jedes Gelenk dreht relativ zu seinem Elternteil (Slerp), die Kette wird neu verknuepft.
RIGGED = {"michael", "behemoth", "diener_engel", "diener_teufel", "satan", "ophaniel_mensch", "ophaniel_loewe"}   # MB5: auch Behemoth   # 0.29.2: auch die Diener

def _quat(R):
    """Einheitsquaternion (x, y, z, w) einer Drehmatrix."""
    from scipy.spatial.transform import Rotation
    return [round(float(c), 7) for c in Rotation.from_matrix(R).as_quat()]

def rig(kind, vi, entries, names, parts, offs, eyes):
    index = {pp["name"]: i for i, pp in enumerate(parts)}
    parent_of = {e["part"].name: e["parent"] for e in entries}
    parents = []
    for pp in parts:
        par = parent_of[pp["name"]]
        while par is not None and par not in index and par in parent_of:   # Teile ohne Quader ueberspringen
            par = parent_of[par]
        parents.append(index.get(par, -1))
        assert parents[-1] < len(parents) - 1, ("Elternteil muss vor dem Kind stehen", pp["name"])
    item_to_model_px = trans(8, 8, 8) @ scale(16)
    suffix = [trans(*(-offs[pp["name"]])) @ item_to_model_px for pp in parts]
    flat = lambda m: [round(float(x), 6) for x in m.T.flatten()]
    poses = []
    for pose in range(len(LIVING_NAMES[kind])):
        mats = apply_pose(entries, LIVING[kind](vi, pose, names))
        locs = []
        for i, pp in enumerate(parts):
            g = mats[pp["name"]]
            l = g if parents[i] < 0 else np.linalg.inv(mats[parts[parents[i]]["name"]]) @ g
            R = l[:3, :3]
            assert abs(np.linalg.det(R) - 1) < 1e-6, (pp["name"], np.linalg.det(R))
            locs.append({"q": _quat(R), "t": [round(float(x), 5) for x in l[:3, 3]]})
            # Gegenprobe: Kette ergibt dieselbe Weltmatrix wie living_poses
        poses.append(locs)
    out = {"parents": parents, "prefix": flat(ENTITY_TO_WORLD), "suffix": [flat(m) for m in suffix], "poses": poses}
    if eyes:
        out["eye_part"] = index[eyes["part"]]
        out["eye_suffix"] = flat(trans(*(-eyes["off"])) @ item_to_model_px)
    return out

# ====================================================================== Item-Modelle
def face_uv(b, size=256):
    """UV (in 1/16 der Textur) pro Blockmodell-Flaeche, so dass die Entitaets-Textur unveraendert passt.
    Die Elemente liegen ungespiegelt in Entitaetskoordinaten: Entitaet -z = north, Entitaet -y (oben) = down.
    size: Kantenlaenge der Textur in Pixeln (256, ab Phase 2 fuer Engel und Teufel 512)."""
    u, v = b["uv"]; w, h, d = b["s"]
    # Phase 2: Flaechen beginnen dort, wo gen_models.face_rects sie bemalt (auf ganze Pixel aufgerundet). Bei ganzzahligen
    # Massen ist das dasselbe wie vorher; bei krummen Massen (skalierte Figuren) zeigt keine Flaeche mehr ungemalte Ecken.
    W, D = math.ceil(w), math.ceil(d)
    k = size / 16
    t = lambda *c: [round(x / k, 5) for x in c]
    return {
        "north": t(u + D + w, v + D + h, u + D, v + D),             # Vorderseite
        "south": t(u + 2 * D + W + w, v + D + h, u + 2 * D + W, v + D),  # Rueckseite
        "west": t(u + d, v + D + h, u, v + D),                      # Entitaet "east"-Rechteck (x min)
        "east": t(u + D + W + d, v + D + h, u + D + W, v + D),      # Entitaet "west"-Rechteck (x max)
        "down": t(u + D, v, u + D + w, v + d),                      # Oberseite der Figur
        "up": t(u + D + W, v, u + D + W + w, v + d),                # Unterseite der Figur
    }

def part_model(part, texture, size=256):
    lo = np.min([b["o"] for b in part.boxes], axis=0)
    hi = np.max([np.add(b["o"], b["s"]) for b in part.boxes], axis=0)
    off = np.round(8 - (lo + hi) / 2, 3)                          # Teil um die Mitte des Modellraums legen
    assert np.all(hi - lo <= 48), (part.name, hi - lo)
    elements = []
    for b in part.boxes:
        f = np.add(b["o"], off); t = np.add(f, b["s"])
        assert f.min() >= -16 and t.max() <= 32, (part.name, f, t)
        elements.append({"from": [round(x, 4) for x in f], "to": [round(x, 4) for x in t],
                         "faces": {k: {"uv": uv, "texture": "#0"} for k, uv in face_uv(b, size).items()}})
    separate_coplanar(elements)
    model = {"textures": {"0": texture, "particle": texture}, "elements": elements}
    return model, off

ZFIGHT_EPS = 0.03     # 0.98: so weit tritt die kleinere von zwei deckungsgleichen Flaechen nach aussen (Pixel)

def separate_coplanar(elements, eps=ZFIGHT_EPS):
    """0.98: Z-Fighting beheben. Liegen zwei gleich ausgerichtete Flaechen zweier Quader in derselben Ebene und
    ueberdecken sich, flackern sie im Spiel. Die kleinere Flaeche (meist das Detail: Haare, Saum, Feder) rueckt um eps
    nach aussen. Nur die Geometrie aendert sich, Textur und UV bleiben gleich."""
    for _ in range(4):
        changed = False
        for i in range(len(elements)):
            for j in range(i + 1, len(elements)):
                a, b = elements[i], elements[j]
                for ax in range(3):
                    o1, o2 = [k for k in range(3) if k != ax]
                    w = min(a["to"][o1], b["to"][o1]) - max(a["from"][o1], b["from"][o1])
                    h = min(a["to"][o2], b["to"][o2]) - max(a["from"][o2], b["from"][o2])
                    if w <= 1e-3 or h <= 1e-3: continue
                    for side in ("from", "to"):
                        if abs(a[side][ax] - b[side][ax]) > 1e-4: continue
                        area_a = (a["to"][o1] - a["from"][o1]) * (a["to"][o2] - a["from"][o2])
                        area_b = (b["to"][o1] - b["from"][o1]) * (b["to"][o2] - b["from"][o2])
                        e = b if area_b <= area_a else a
                        e[side][ax] = round(e[side][ax] + (eps if side == "to" else -eps), 4)
                        changed = True
        if not changed: break

def model_to_world(m_part, off):
    """Item-Modellraum (Bloecke, zentriert) -> Welt bei Gierwinkel 0."""
    item_to_model_px = trans(8, 8, 8) @ scale(16)                 # p_d -> Modellpixel
    return ENTITY_TO_WORLD @ m_part @ trans(*(-off)) @ item_to_model_px

def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(obj, fh, indent=1 if path.endswith(("mcmeta", "blink.json")) else None, separators=None if path.endswith(("mcmeta", "blink.json")) else (",", ":"), ensure_ascii=False)

# ====================================================================== Leuchtende Augen (Wut)
# Augen-Pixel auf der Vorderseite des Gesichts-Quaders: (Zeile, Spalte, Breite), wie in gen_models.paint
EYES = {"dface": [(2, 1, 2), (2, 8, 2)], "bface": [(3, 1, 2), (3, 6, 2)], "face": [(3, 1, 2), (3, 5, 2)], "hoodface": [(3, 2, 2), (3, 5, 2)], "goat": [(3, 0, 2), (3, 5, 2)],
        "gface": [(2, 1, 2), (2, 5, 2)], "face2": [(3, 1, 1), (3, 4, 1)]}
EYE_COLOR = {"diener_engel": gs.EYE_COLOR["diener_engel"], "diener_teufel": gs.EYE_COLOR["diener_teufel"], "satan": (255, 60, 20), "engel": (235, 245, 255), "teufel": (255, 70, 20), "klein_engel": (235, 245, 255), "klein_teufel": (255, 150, 40), "michael": (255, 238, 170), "behemoth": (255, 96, 28), "ophaniel_loewe": (255, 226, 96)}

def eye_model(kind, vi, entries):
    """Duenne Plaettchen vor den Augen-Pixeln des Kopfes. Als eigenes Display mit voller Helligkeit gezeigt."""
    head = next((e["part"] for e in entries if e["part"].name == "head"), None)
    if head is None: return None
    tex = f"{NS}:block/statue/eyes_{kind}"
    elements = []
    full = lambda f, t: {"from": f, "to": t, "faces": {k: {"uv": [0, 0, 16, 16], "texture": "#0"}
                                                       for k in ("north", "south", "east", "west", "up", "down")}}
    gold_eyes = [b for b in head.boxes if b["style"] == "eye"] if kind == "ophaniel_loewe" else []
    if gold_eyes:                                    # 2E: Loewe, eigene Augen-Quader (leuchten beim Sturzflug/Blitze)
        for b in gold_eyes:
            (x0, y0, z0), (w, h, d) = b["o"], b["s"]
            elements.append(full([x0 - 0.05, y0 - 0.05, z0 - 0.12], [x0 + w + 0.05, y0 + h + 0.05, z0 - 0.02]))
    else:
        box = next((b for b in head.boxes if b["style"] in EYES), None)
        if box is None: return None
        x0, y0, z0 = box["o"]
        for (r, c, w, xm) in gm.eye_layout(box["style"], box["s"][0]):   # Phase 2: mittig auch bei anderer Kopfbreite
            elements.append(full([x0 + xm, y0 + r, z0 - 0.06], [x0 + xm + w, y0 + r + 1, z0 - 0.01]))
    lo = np.min([e["from"] for e in elements], axis=0); hi = np.max([e["to"] for e in elements], axis=0)
    off = np.round(8 - (lo + hi) / 2, 3)
    for e in elements:
        e["from"] = [round(float(a + o), 4) for a, o in zip(e["from"], off)]
        e["to"] = [round(float(a + o), 4) for a, o in zip(e["to"], off)]
    mid = f"statue/{kind}/v{vi}/eyes"
    write_json(os.path.join(ASSETS, "models", mid + ".json"), {"textures": {"0": tex, "particle": tex}, "elements": elements})
    write_json(os.path.join(ASSETS, "items", mid + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
    png = os.path.join(ASSETS, "textures", "block", "statue", f"eyes_{kind}.png")
    if not os.path.exists(png):
        img = np.zeros((16, 16, 4), np.uint8); img[..., :3] = EYE_COLOR[kind]; img[..., 3] = 255
        Image.fromarray(img, "RGBA").save(png)
    return {"part": "head", "off": off, "model": f"{NS}:{mid}"}

# ====================================================================== Blinzeln
def blink_font():
    os.makedirs(os.path.join(ASSETS, "textures", "font"), exist_ok=True)
    size = 64
    img = np.zeros((size, size, 4), np.uint8); img[..., 3] = 255
    Image.fromarray(img, "RGBA").save(os.path.join(ASSETS, "textures", "font", "blink.png"))
    # 256 GUI-Pixel hoch, im Titel 4-fach skaliert: deckt den Bildschirm bei jeder ueblichen GUI-Groesse ab.
    write_json(os.path.join(ASSETS, "font", "blink.json"), {"providers": [
        {"type": "bitmap", "file": f"{NS}:font/blink.png", "height": 256, "ascent": 131, "chars": [""]}]})

# ====================================================================== Hauptprogramm
def main(preview):
    if os.path.isdir(RP): shutil.rmtree(RP)
    os.makedirs(ASSETS)
    write_json(os.path.join(RP, "pack.mcmeta"), {"pack": {
        "description": "Forgotten Ruins – Statuen, Geräusche, Blinzeln",
        "min_format": list(PACK_FORMAT), "max_format": [120, 0]}})
    data = {}
    for k, kind in enumerate(KINDS):
        own = kind in go.VARIANTS                               # Paket 2D: eigene Figuren mit eigener Bemalung
        servant = kind in gs.VARIANTS or own
        root = go.build(kind) if own else gs.build(kind) if kind in gs.VARIANTS else gm.build(kind)
        gm.pack(root)
        # Item-Modelle holen ihre Texturen aus dem Block-Atlas (alles unter textures/block/)
        tex_dir = os.path.join(ASSETS, "textures", "block", "statue")
        os.makedirs(tex_dir, exist_ok=True)
        weathers = (False,) if kind in ("satan", "michael", "behemoth") or servant else (False, True)
        for weathered in weathers:
            img = np.zeros((root.tex, root.tex, 4), np.uint8)
            if own: go.paint(img, kind, root, seed=7 + k)
            elif servant: gs.paint(img, kind, root, seed=7 + k)
            else: gm.paint(img, kind, root, weathered, seed=7 + k)
            Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, f"{kind}{'_weathered' if weathered else ''}.png"))
        # Phase 6.2: makellose Fassungen fuer die Kathedralen (nur die mittleren Figuren)
        finishes = [] if kind.startswith("klein") or kind == "satan" or servant else ["heaven", "hell"]
        if kind == "satan":
            finishes = ["heaven", "hell"]    # SH16 (0.53): "heaven" = Beschwoerung (Pentagramm/Augen gluehen), "hell" = Glutrisse (Lava-Heilung)
        if kind == "michael":
            finishes = ["heaven"]            # MB2: Himmelsfassung fuer Tor-Sockel und Trophaee (spaeter)
        if kind == "behemoth":
            finishes = ["hell", "wunde1", "wunde2", "wunde3", "wunde4"]   # MB5 Hoellenfassung; TP14 (0.70): Lavarisse je HP-Stufe
        for fin in finishes:
            img = np.zeros((root.tex, root.tex, 4), np.uint8)
            gm.paint(img, kind, root, False, seed=7 + k, finish=fin)
            Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, f"{kind}_{fin}.png"))
        data[kind] = []
        for vi, var in enumerate(root.children):
            entries = [e for e in walk(var, np.eye(4), []) if e["part"] is not var]
            names = {e["part"].name for e in entries}
            broken = set()
            for e in entries:
                if e["part"].broken: broken |= descendants(entries, e["part"].name)
            parts, offs = [], {}
            for e in entries:
                p = e["part"]
                if not p.boxes: continue
                for weathered in weathers:
                    tex = f"{NS}:block/statue/{kind}{'_weathered' if weathered else ''}"
                    model, off = part_model(p, tex, root.tex)
                    mid = f"statue/{kind}/v{vi}/{p.name}{'_w' if weathered else ''}"
                    write_json(os.path.join(ASSETS, "models", mid + ".json"), model)
                    write_json(os.path.join(ASSETS, "items", mid + ".json"),
                               {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
                for fin in finishes:
                    model, _ = part_model(p, f"{NS}:block/statue/{kind}_{fin}", root.tex)
                    mid = f"statue/{kind}/v{vi}/{p.name}_{fin}"
                    write_json(os.path.join(ASSETS, "models", mid + ".json"), model)
                    write_json(os.path.join(ASSETS, "items", mid + ".json"),
                               {"model": {"type": "minecraft:model", "model": f"{NS}:{mid}"}})
                offs[p.name] = off
                entry_part = {"name": p.name, "broken": p.name in broken,
                              "model": f"{NS}:statue/{kind}/v{vi}/{p.name}",
                              "weathered_model": f"{NS}:statue/{kind}/v{vi}/{p.name}{'_w' if True in weathers else ''}"}
                for fin in finishes:
                    entry_part[f"{fin}_model"] = f"{NS}:statue/{kind}/v{vi}/{p.name}_{fin}"
                parts.append(entry_part)
            eyes = eye_model(kind, vi, entries)
            poses = []
            eye_poses = []
            for pose in range(4):
                ops = POSES[kind](vi, pose, names)
                mats = apply_pose(entries, ops)
                poses.append([[round(float(x), 6) for x in model_to_world(mats[pp["name"]], offs[pp["name"]]).T.flatten()]
                              for pp in parts])            # spaltenweise wie JOML Matrix4f(float[])
                if eyes:
                    eye_poses.append([round(float(x), 6) for x in model_to_world(mats[eyes["part"]], eyes["off"]).T.flatten()])
            entry = {"parts": parts, "poses": poses}
            if eyes:
                entry["eyes"] = {"model": eyes["model"], "poses": eye_poses}
            if kind in RIGGED:                   # 0.25.1: Skelett fuer Ueberblendungen im Plugin
                entry["rig"] = rig(kind, vi, entries, names, parts, offs, eyes)
            if kind in LIVING:                   # Phase 6.3: Haltungen der Diener
                living, living_eyes = [], []
                for pose in range(len(LIVING_NAMES[kind])):
                    mats = apply_pose(entries, LIVING[kind](vi, pose, names))
                    living.append([[round(float(x), 6) for x in model_to_world(mats[pp["name"]], offs[pp["name"]]).T.flatten()]
                                   for pp in parts])
                    if eyes:
                        living_eyes.append([round(float(x), 6) for x in model_to_world(mats[eyes["part"]], eyes["off"]).T.flatten()])
                entry["living_poses"] = living
                if eyes:
                    entry["eyes"]["living_poses"] = living_eyes
            data[kind].append(entry)
            if preview:
                render_preview(kind, vi, root, var, entries, parts, offs, data[kind][-1]["poses"])
        print(kind, "Teile pro Variante:", [len(v["parts"]) for v in data[kind]])
    write_json(os.path.join(ROOT, "src", "main", "resources", "statues.json"), data)
    blink_font()
    copy_static()
    import gen_items                         # Item-Texturen (Phase 2)
    gen_items.main(preview)
    import gen_codex_skins                   # TP1b (0.77): Codex-Einbaende der Anhaenger
    gen_codex_skins.main()
    import gen_anhaenger_pack                # TP1 (0.76): Anhaenger und Buchstaende
    gen_anhaenger_pack.main()
    import gen_ophaniel                      # Ringe des Ophaniel (Phase 6.5)
    gen_ophaniel.main(preview)
    import gen_rewards                       # Belohnungen der Bosse, Flugbild der Schwingen (Phase 6.7)
    gen_rewards.main(preview)
    import gen_crowd                         # Paket 1C (SH9): Zuschauer im Kolosseum, je Figur und Haltung ein Modell
    gen_crowd.main()
    import gen_satan_items                   # 0.58.1: Schaedel/Schwert als Satans Kopf und Keule, neue Inventarbilder
    gen_satan_items.main()
    import gen_heuschrecke                   # Paket 2E (AR14): Heuschrecken der Plage
    gen_heuschrecke.main()
    import gen_codex                         # 0.97: Bilder der Codex-Seiten (fehlten seit gen_pack sie nicht mehr erzeugte -> lila-schwarz)
    gen_codex.images()
    import strip_icon_outline                # 0.91: schwarze Umrisse der Item-Symbole entfernen (immer zuletzt)
    strip_icon_outline.run(os.path.join(ASSETS, "textures", "item"))
    check_models()
    print("Ressourcenpaket:", RP)

def check_models():
    """Minecraft verwirft ein Modell ganz (lila-schwarzer Wuerfel), wenn Koordinaten oder UV ausserhalb liegen."""
    bad = []
    for dirpath, _, files in os.walk(os.path.join(ASSETS, "models")):
        for f in files:
            m = json.load(open(os.path.join(dirpath, f), encoding="utf-8"))
            for e in m.get("elements", []):
                if any(c < -16 or c > 32 for k in ("from", "to") for c in e[k]) or any(
                        u < 0 or u > 16 for fc in e["faces"].values() for u in fc.get("uv", [])):
                    bad.append(os.path.relpath(os.path.join(dirpath, f), ASSETS)); break
    if bad:
        raise SystemExit("Ungueltige Modelle (Koordinaten -16..32, UV 0..16): " + ", ".join(bad))
    print("Modelle geprueft: alle gueltig")

def copy_static():
    """Geraeusche und Texte aus static/ uebernehmen."""
    src = os.path.join(ROOT, "tools", "static")
    if os.path.isdir(src):
        shutil.copytree(src, RP, dirs_exist_ok=True)

# ====================================================================== Vorschau (prueft Modelle + Matrizen)
def render_preview(kind, vi, root, var, entries, parts, offs, poses):
    """Zeichnet die Statue aus den erzeugten Item-Modellen und Matrizen - also genau so, wie das Plugin sie zusammensetzt."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", f"{kind}.png")).convert("RGBA")).astype(float) / 255
    corners = {  # Flaeche -> 4 Ecken (Modellpixel) in UV-Reihenfolge (u1,v1),(u2,v1),(u2,v2),(u1,v2)
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    fig = plt.figure(figsize=(20, 7))
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    for pi in range(4):
        ax = fig.add_subplot(1, 4, pi + 1, projection="3d")
        polys, cols = [], []
        for pp, mflat in zip(parts, poses[pi]):
            if pp["broken"] and False: continue
            M = np.array(mflat).reshape(4, 4).T
            model = json.load(open(os.path.join(ASSETS, "models", pp["model"].split(":")[1] + ".json")))
            for el in model["elements"]:
                f, t = el["from"], el["to"]
                for face, spec in el["faces"].items():
                    u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                    cs = np.array(corners[face](f, t), float)
                    # Flaeche in Texel unterteilen (grob), damit Gesicht/Augen sichtbar sind
                    nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                    for j in range(nv):
                        for i in range(nu):
                            a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                            P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                            q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                            qd = q / 16 - 0.5
                            w = (M @ np.c_[qd, np.ones(4)].T).T[:, :3]
                            tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                            tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                            col = tex[tv, tu, :3]
                            n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                            sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                            polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(col * sh, 0, 1))
        ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
        ax.set_xlim(-1.2, 1.2); ax.set_ylim(-1.2, 1.2); ax.set_zlim(0, 3)
        ax.set_box_aspect((2.4, 2.4, 3)); ax.view_init(12, -115); ax.axis("off")
        ax.set_title(f"{kind} v{vi} – Pose {pi}", fontsize=10)
    os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
    plt.tight_layout(); plt.savefig(os.path.join(ROOT, "docs", f"posen_{kind}_v{vi}.png"), dpi=70, facecolor="#dcdcdc")
    plt.close(fig)

def render_finishes(variants=range(3), out_name="fassungen_vorschau.png"):
    """Vorschau der Kathedralen-Fassungen: Engel in Himmelsfassung, Teufel in Hoellenfassung, je Variante."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    data = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    variants = list(variants)
    fig = plt.figure(figsize=(4 * len(variants), 16))
    for col_i, (kind, fin) in enumerate([("engel", "heaven"), ("teufel", "hell")]):
        tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", f"{kind}_{fin}.png")).convert("RGBA")).astype(float) / 255
        for ci, vi in enumerate(variants):
            var = data[kind][vi]
            ax = fig.add_subplot(2, len(variants), col_i * len(variants) + ci + 1, projection="3d")
            polys, cols = [], []
            for pp, mflat in zip(var["parts"], var["poses"][0]):
                M = np.array(mflat).reshape(4, 4).T
                model = json.load(open(os.path.join(ASSETS, "models", pp[fin + "_model"].split(":")[1] + ".json")))
                for el in model["elements"]:
                    f, t = el["from"], el["to"]
                    for face, spec in el["faces"].items():
                        u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                        cs = np.array(corners[face](f, t), float)
                        nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                        for j in range(nv):
                            for i in range(nu):
                                a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                                P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                                q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                                w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3]
                                tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                                tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                                n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                                sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                                polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(-1.2, 1.2); ax.set_ylim(-1.2, 1.2); ax.set_zlim(0, 3)
            ax.set_box_aspect((2.4, 2.4, 3)); ax.view_init(12, -115); ax.axis("off")
            ax.set_title(f"{kind} v{vi} – {'Himmel' if fin == 'heaven' else 'Hölle'}", fontsize=12)
    plt.tight_layout(); plt.savefig(os.path.join(ROOT, "docs", out_name), dpi=70, facecolor="#9aa0a6")
    plt.close(fig)

def render_living():
    """Vorschau der Diener (Phase 6.3): je Figur und Variante die fuenf lebendigen Haltungen, in Himmels- bzw.
    Hoellenfassung und um 20 % verkleinert wie im Spiel (servants.scale)."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    data = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    rows = [("engel", "heaven", vi) for vi in range(3)] + [("teufel", "hell", vi) for vi in range(3)]
    names = {"engel": ["Lichtbälle", "Druckwelle", "Schwert"], "teufel": ["Klauen", "Feuerkreis", "Feuerschweif"]}
    fig = plt.figure(figsize=(20, 26))
    S = 0.8
    for ri, (kind, fin, vi) in enumerate(rows):
        tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", f"{kind}_{fin}.png")).convert("RGBA")).astype(float) / 255
        var = data[kind][vi]
        for pi, pname in enumerate(LIVING_POSE_NAMES):
            ax = fig.add_subplot(len(rows), len(LIVING_POSE_NAMES), ri * len(LIVING_POSE_NAMES) + pi + 1, projection="3d")
            polys, cols = [], []
            for pp, mflat in zip(var["parts"], var["living_poses"][pi]):
                M = np.diag([S, S, S, 1.0]) @ np.array(mflat).reshape(4, 4).T
                model = json.load(open(os.path.join(ASSETS, "models", pp[fin + "_model"].split(":")[1] + ".json")))
                for el in model["elements"]:
                    f, t = el["from"], el["to"]
                    for face, spec in el["faces"].items():
                        u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                        cs = np.array(corners[face](f, t), float)
                        nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                        for j in range(nv):
                            for i in range(nu):
                                a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                                P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                                q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                                w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3]
                                tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                                tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                                n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                                sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                                polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(-1.2, 1.2); ax.set_ylim(-1.2, 1.2); ax.set_zlim(0, 2.6)
            ax.set_box_aspect((2.4, 2.4, 2.6)); ax.view_init(10, AZIM); ax.axis("off")
            ax.set_title(f"{kind} v{vi} ({names[kind][vi]}) – {pname}", fontsize=10)
    plt.tight_layout(); plt.savefig(os.path.join(ROOT, "docs", "diener_posen.png"), dpi=55, facecolor="#9aa0a6")
    plt.close(fig)

def render_servants(kind_filter=None, out_name="diener_paket_g.png", variants=range(3)):
    """Vorschau der Diener (Phase 6.3): je Figur und Variante die fuenf lebendigen Haltungen, in Himmels- bzw.
    Hoellenfassung und um 20 % verkleinert wie im Spiel (servants.scale)."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    data = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    data_n = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    rows = [(k, None, vi) for k in ("diener_engel", "diener_teufel") for vi in range(len(data_n[k]))
            if kind_filter in (None, k) and vi in variants]
    names = {"diener_engel": ["Lichtengel", "Wellenengel", "Schwertengel", "Raphael", "Gabriel", "Camael"],
             "diener_teufel": ["Bockteufel", "Wasserspeier", "Gefallener", "Focalor", "Morax", "Malphas"]}
    fig = plt.figure(figsize=(26, 4.2 * len(rows)))
    S = 0.8
    for ri, (kind, fin, vi) in enumerate(rows):
        tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", f"{kind}.png")).convert("RGBA")).astype(float) / 255
        var = data[kind][vi]
        pnames = gs.LIVING_POSE_NAMES[:5] + list(gs.SPECIAL_NAMES[kind][vi])
        for pi, pname in enumerate(pnames):
            ax = fig.add_subplot(len(rows), len(pnames), ri * len(pnames) + pi + 1, projection="3d")
            polys, cols = [], []
            for pp, mflat in zip(var["parts"], var["living_poses"][pi]):
                M = np.diag([S, S, S, 1.0]) @ np.array(mflat).reshape(4, 4).T
                model = json.load(open(os.path.join(ASSETS, "models", pp["model"].split(":")[1] + ".json")))
                for el in model["elements"]:
                    f, t = el["from"], el["to"]
                    for face, spec in el["faces"].items():
                        u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                        cs = np.array(corners[face](f, t), float)
                        nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                        for j in range(nv):
                            for i in range(nu):
                                a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                                P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                                q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                                w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3]
                                tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                                tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                                n = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(n)
                                sh = 0.45 + 0.55 * max(0, np.dot(n / nl, light)) if nl > 0 else 0.7
                                polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(-1.2, 1.2); ax.set_ylim(-1.2, 1.2); ax.set_zlim(0, 2.6)
            ax.set_box_aspect((2.4, 2.4, 2.6)); ax.view_init(10, AZIM); ax.axis("off")
            ax.set_title(f"{kind} v{vi} ({names[kind][vi]}) – {pname}", fontsize=10)
    plt.tight_layout(); plt.savefig(os.path.join(ROOT, "docs", out_name), dpi=55, facecolor="#9aa0a6")
    plt.close(fig)

def render_satan(kind="satan", pose_names=None, out_name="satan_vorschau.png", bg="#8a6f66", tex_name=None,
                     views=(-60, -10), lim=1.9, top=3.8, dpi=55, only=None, zlo=0.0, center=(0.0, 0.0), elev=8, extra=None):
    """Vorschau aller Haltungen eines Bosses (Satan; ab 0.25 auch Michael ueber --michael)."""
    """Vorschau Satan (Phase 6.6): alle Haltungen von vorn (oben) und von der Seite (unten)."""
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    data = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    var = data[kind][0]
    pose_names = pose_names or SATAN_POSE_NAMES
    tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", f"{tex_name or kind}.png")).convert("RGBA")).astype(float) / 255
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    sel = [i for i, pn in enumerate(pose_names) if only is None or pn in only]
    n = len(sel)
    fig = plt.figure(figsize=(3.2 * n, 3.5 * len(views)), facecolor=bg)
    for row, azim in enumerate(views):
        for col, pi in enumerate(sel):
            pname = pose_names[pi]
            ax = fig.add_subplot(len(views), n, row * n + col + 1, projection="3d")
            ax.set_facecolor(bg)
            polys, cols = [], []
            for pp, mflat in zip(var["parts"], var["living_poses"][pi]):
                M = np.array(mflat).reshape(4, 4).T
                mkey = "model" if not tex_name or tex_name == kind else tex_name.replace(kind + "_", "") + "_model"
                model = json.load(open(os.path.join(ASSETS, "models", pp[mkey].split(":")[1] + ".json")))
                for el in model["elements"]:
                    f, t = el["from"], el["to"]
                    for face, spec in el["faces"].items():
                        u1, v1, u2, v2 = [c * tex.shape[0] / 16 for c in spec["uv"]]
                        cs = np.array(corners[face](f, t), float)
                        nu, nv = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                        for j in range(nv):
                            for i in range(nu):
                                a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                                P = lambda a, b: cs[0] + (cs[1] - cs[0]) * a + (cs[3] - cs[0]) * b
                                q = np.array([P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)])
                                w = (M @ np.c_[q / 16 - 0.5, np.ones(4)].T).T[:, :3]
                                tu = int(min(tex.shape[1] - 1, max(0, u1 + (u2 - u1) * (i + 0.5) / nu)))
                                tv = int(min(tex.shape[0] - 1, max(0, v1 + (v2 - v1) * (j + 0.5) / nv)))
                                nn = np.cross(w[1] - w[0], w[3] - w[0]); nl = np.linalg.norm(nn)
                                sh = 0.45 + 0.55 * max(0, np.dot(nn / nl, light)) if nl > 0 else 0.7
                                polys.append(np.stack([w[:, 0], w[:, 2], w[:, 1]], axis=1)); cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
            for (x0, x1, y0, y1, z0, z1, col) in (extra(pname) if extra else []):   # SH11: Kulisse (z. B. Thronsitz)
                for q, nrm in (([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], (0, 1, 0)),
                               ([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, 0, -1)),
                               ([(x0, y0, z0), (x0, y1, z0), (x0, y1, z1), (x0, y0, z1)], (1, 0, 0)),
                               ([(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)], (-1, 0, 0))):
                    sh = 0.5 + 0.5 * max(0.0, float(np.dot(np.array(nrm, float), light)))
                    q = np.array(q, float); nsub = 10                # fein unterteilt, damit die Tiefensortierung stimmt
                    for i in range(nsub):
                        for j in range(nsub):
                            P = lambda a, b: q[0] + (q[1] - q[0]) * a + (q[3] - q[0]) * b
                            polys.append(np.array([P(i / nsub, j / nsub), P((i + 1) / nsub, j / nsub),
                                                   P((i + 1) / nsub, (j + 1) / nsub), P(i / nsub, (j + 1) / nsub)]))
                            cols.append(np.clip(np.array(col) * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(center[0] - lim, center[0] + lim); ax.set_ylim(center[1] - lim, center[1] + lim); ax.set_zlim(zlo, top)
            ax.set_box_aspect((1, 1, (top - zlo) / (2 * lim))); ax.view_init(elev, azim); ax.axis("off")
            if row == 0 and zlo == 0.0: ax.set_title(pname, fontsize=11)
    plt.tight_layout(); plt.savefig(os.path.join(ROOT, "docs", out_name), dpi=dpi, facecolor=bg)
    plt.close(fig)

if __name__ == "__main__":
    if "--satan" in sys.argv:
        render_satan()
    elif "--michael" in sys.argv:             # MB2 (0.25): Michaels Haltungen von vorn, schraeg und von hinten
        render_satan("michael", MICHAEL_POSE_NAMES, "michael_posen.png", "#8e9296", views=(-115, -40, 65), lim=2.0, top=4.2)
    elif "--behemoth" in sys.argv:            # MB5: Behemoths Haltungen von vorn, schraeg und von hinten
        render_satan("behemoth", BEHEMOTH_POSE_NAMES, "behemoth_posen.png", "#7d6a66", views=(-115, -40, 65), lim=2.3, top=4.6)
    elif "--servants" in sys.argv:
        render_servants()
    elif "--vision" in sys.argv:              # Phase 2: Vorschau der Figuren V3–V5
        render_servants(out_name="diener_vision.png", variants=range(3, 6))
        render_finishes(range(3, 6), "fassungen_vision.png")
    elif "--living" in sys.argv:
        render_living()
    elif "--finishes" in sys.argv:
        render_finishes()
    else:
        main("--preview" in sys.argv)
