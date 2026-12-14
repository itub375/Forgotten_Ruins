"""Paket 2D (AR10-AR12): Ophaniels drei Gestalten.

AR10  ophaniel_mensch  Menschengestalt nach Leonardos Abendmahl: rotes Gewand, blauer Mantel ueber der linken Schulter,
                       langes braunes Haar mit Mittelscheitel, kurzer Bart. Normal gross (2 Bloecke), laeuft am Boden.

Aufruf:  python tools/gen_ophaniel_gestalten.py --preview   (Vorschau der Haltungen nach docs/)

Koordinaten wie in gen_models.py: Pixel, y nach unten, Boden bei y=24, Vorderseite = -z. Rechts = -x (sx = -1).
"""
import json, os, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import gen_models as gm
from gen_models import Part

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


# ====================================================================== AR10 Menschengestalt
def ophaniel_mensch(v):
    """Menschengestalt: rotes Gewand bis zu den Knoecheln, blauer Mantel ueber linker Schulter und Ruecken,
    langes Haar mit Mittelscheitel bis auf die Schultern, kurzer Vollbart, Sandalen."""
    # ---- Beine: Gewand je Bein geteilt, damit er schreiten und knien kann
    for side, sx in (("right", -1), ("left", 1)):
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 2.1, 12, 0), style="robe"))
        thigh.box(-2.35, 0, -2.4, 4.7, 6.2, 4.8)
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 6, 0), style="robe"))
        shin.box(-2.5, 0, -2.6, 5.0, 4.6, 5.2)                   # Gewand bis knapp ueber die Knoechel
        shin.box(-1.3, 4.4, -2.6, 2.6, 1.1, 3.6, "skin")          # Fuss
        shin.box(-1.4, 5.5, -2.8, 2.8, 0.5, 4.0, "leather")       # Sandalensohle (Unterkante = Boden)
        shin.box(-1.35, 4.7, -1.0, 2.7, 0.4, 0.4, "leather")      # Riemen
    # ---- Becken mit Guertel
    pelvis = v.child(Part("pelvis", style="robe"))
    pelvis.box(-4.6, 9, -2.7, 9.2, 4.2, 5.4)
    # ---- Rumpf (Drehpunkt in der Taille)
    body = v.child(Part("body", pivot=(0, 10, 0), style="robe"))
    body.box(-4.2, -10, -2.5, 8.4, 10.4, 5.0)
    body.box(-1.6, -10.2, -2.65, 3.2, 1.2, 0.4, "robe2")          # Halsausschnitt mit Saum
    body.box(-4.5, -1.0, -2.75, 9.0, 1.0, 5.5, "leather")         # schmaler Guertel
    # ---- Mantel: ueber die linke Schulter, quer ueber die Brust und den Ruecken hinab
    mantle = body.child(Part("mantle", pivot=(0, -10, 2.5), rot=(0.06, 0, 0), style="cape"))
    mantle.box(-4.6, 0, 0, 9.2, 19.5, 1.1)                       # Rueckenbahn bis ueber die Waden
    mantle.box(0.6, -0.4, -5.4, 4.2, 2.0, 5.6)                   # liegt auf der linken Schulter
    drape = body.child(Part("drape", pivot=(3.6, -9.6, -2.6), rot=(0, 0, 0.62), style="cape"))
    drape.box(-1.9, 0, -0.6, 3.8, 12.2, 0.8)                     # Bahn von der linken Schulter zur rechten Huefte
    sash = pelvis.child(Part("mantle_front", pivot=(2.2, 10, -2.8), rot=(0.04, 0, 0), style="cape"))
    sash.box(-2.8, 0, -0.5, 5.4, 9.5, 0.8)                       # Mantelende vorn links bis zum Knie
    # ---- Kopf: langes Haar mit Mittelscheitel, Bart
    head = body.child(Part("head", pivot=(0, -10.3, 0), rot=(0.04, 0, 0), style="skin"))
    head.box(-4, -8, -4, 8, 8, 8, "lface")
    head.box(-4.4, -8.7, -4.4, 8.8, 2.0, 8.8, "hair")            # Scheitel
    head.box(-4.4, -7.4, 0.6, 8.8, 10.0, 3.9, "hair")            # lang hinten bis auf die Schultern
    head.box(-4.7, -7.0, -3.4, 1.3, 9.6, 4.2, "hair")            # rechts vorn ueber die Schulter
    head.box(3.4, -7.0, -3.4, 1.3, 9.6, 4.2, "hair")             # links vorn
    head.box(-3.4, -2.3, -4.5, 6.8, 3.7, 0.9, "beard")           # Vollbart (Kinn unter dem Kopf)
    head.box(-2.4, -3.0, -4.45, 4.8, 0.7, 0.6, "beard")          # Schnurrbart
    head.box(-1.5, 0, -1.5, 3, 1.5, 3, "skin")                   # Hals

    # ---- Arme: weiter Aermel, Unterarm, Hand (rechts rot, links unter dem blauen Mantel)
    for side, sx in (("right", -1), ("left", 1)):
        sleeve = "robe" if sx < 0 else "cape"
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 5.6, -8.8, 0), rot=(0, 0, -sx * 0.06), style=sleeve))
        arm.box(-1.6, -1.2, -1.6, 3.2, 6.6, 3.2)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 5.2, 0), style=sleeve))
        fore.box(-1.85, 0, -1.85, 3.7, 3.4, 3.7)                 # weiter Aermel
        fore.box(-1.2, 3.2, -1.2, 2.4, 1.6, 2.4, "skin")         # Handgelenk
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 4.8, 0), style="skin"))
        hand.box(-1.15, 0, -1.35, 2.3, 2.6, 2.7)
        hand.box(-sx * 1.15 - 0.35, 0.2, -1.6, 0.7, 1.6, 0.9)    # Daumen (zur Koerpermitte)


VARIANTS = {"ophaniel_mensch": [ophaniel_mensch]}

PAL = {
    "ophaniel_mensch": {"skin": (224, 178, 140), "lface": (226, 180, 142), "hair": (116, 74, 42), "beard": (106, 66, 38),
                        "robe": (176, 64, 46), "robe2": (150, 50, 36), "cape": (60, 96, 152), "leather": (104, 70, 42),
                        "eye": (78, 52, 32), "lip": (156, 92, 78)},
}


TEX_SIZE = {"ophaniel_loewe": 512}


def build(kind):
    root = Part("root")
    root.tex = TEX_SIZE.get(kind, 256)
    for i, fn in enumerate(VARIANTS[kind]):
        fn(root.child(Part(f"v{i}")))
    return root


def paint(img, kind, root, seed=11):
    """Lebendige Fassung wie bei den Dienern: Stoff mit Falten, Haar mit Straehnen, Gesicht mit Augen."""
    rng = np.random.default_rng(seed)
    pal = PAL[kind]
    for part, b in gm.boxes_of(root):
        style = b["style"]
        base = np.array(pal.get(style, pal.get("skin")), float)
        for fname, (u, v, fw, fh) in gm.face_rects(b).items():
            if fw <= 0 or fh <= 0: continue
            px = base + rng.normal(0, 3.0, (fh, fw, 1)) + rng.normal(0, 1.5, (fh, fw, 3))
            yy, xx = np.mgrid[0:fh, 0:fw]
            if fname == "top": px += 8
            if fname == "bottom": px -= 12
            if style in ("robe", "cape") and fname in ("front", "back", "east", "west"):
                px[(xx % 3 == 0)] -= 14                                  # Falten
                px[(xx % 3 == 1)] += 6
                px[yy >= fh - 1] -= 12                                   # Saum
            if style == "cape" and part.name in ("mantle", "drape", "mantle_front") and fname in ("front", "back"):
                px[(yy == 0)] = np.array((206, 168, 70)) + rng.normal(0, 4, (int((yy == 0).sum()), 3))   # schmaler Goldrand
            if style == "hair":
                px[(xx % 2 == 0)] -= 14
                if part.name == "head" and fname == "top":
                    px[:, fw // 2] -= 28                                  # Mittelscheitel
                if fname == "front" and fh >= 8:
                    px[:, fw // 2] -= 24
            if style == "beard":
                px[(xx % 2 == 1)] -= 12
                if fname == "front" and fh >= 3:
                    c = fw // 2
                    px[1, max(0, c - 1):c + 1] = pal["lip"]               # Mund im Bart
            if style == "leather":
                px[(xx % 2 == 0)] -= 10
            if style == "lface" and fname == "front":
                hair = np.array(pal["hair"])
                px[2, 1:3] = hair; px[2, 5:7] = hair                       # Brauen
                px[3, 1:3] = (236, 232, 222); px[3, 5:7] = (236, 232, 222)
                px[3, 2] = pal["eye"]; px[3, 5] = pal["eye"]
                px[4, 3:5] = base - 18; px[5, 3:5] = base - 24              # Nase
                px[4, 1] = px[4, 1] * 0.7 + np.array((200, 130, 110)) * 0.3
                px[4, 6] = px[4, 6] * 0.7 + np.array((200, 130, 110)) * 0.3
            if style in ("fur", "paw", "jaw"):
                px += rng.normal(0, 2.5, (fh, fw, 1))
                px[((xx + yy // 3) % 5 == 0)] -= 6                       # feines Fell
                if fname == "bottom": px -= 10
            if style in ("mane", "mane_light", "mane_dark", "tuft"):
                streak = rng.normal(0, 10, (1, fw, 1))                   # senkrechte Straehnen
                px += streak
                px[(xx % 2 == 0)] -= 10
                px[((xx * 3 + yy) % 7 == 0)] -= 16
                px[((xx + yy * 2) % 9 == 0)] += 14
                if fname in ("front", "east", "west", "back"):
                    px[yy >= fh - 2] -= 18                               # dunklere Spitzen
            if style == "mane" and part.name == "head" and fname == "back":
                px -= 22                                                 # hinten dunkler wie beim echten Loewen
            if style == "snout" and fname == "front":
                for (r0, c0) in ((1, 1), (2, 2), (1, 3), (2, 4), (1, fw - 2), (2, fw - 3), (1, fw - 4), (2, fw - 5)):
                    if 0 <= r0 < fh and 0 <= c0 < fw: px[r0, c0] -= 40   # Schnurrhaarpunkte
                if fh >= 4:
                    c = fw // 2
                    px[1:fh - 2, c] = (120, 92, 86)                          # Nasenrinne
                    px[fh - 2, c - 1] = px[fh - 2, c] = (70, 52, 48)          # Lefzen, umgekehrtes Y
                    px[fh - 1, max(0, c - 3):c - 1] = (70, 52, 48); px[fh - 1, c + 1:c + 3] = (70, 52, 48)
            if style == "nose":
                px[:] = np.array(pal["nose"]) + rng.normal(0, 4, (fh, fw, 3))
                if fname == "front" and fh >= 2: px[fh - 1, :] -= 30
            if style == "eye" and fname == "front":
                gold, dark = np.array(pal["eye"]), np.array(pal["dark"])
                px[:] = gold + rng.normal(0, 4, (fh, fw, 3))
                px[0, :] = dark                                          # dunkle Lidlinie oben
                inner = 0 if part.boxes[-1] is b or b["o"][0] > 0 else fw - 1
                px[:, fw - 1 if b["o"][0] < 0 else 0] = dark              # dunkler Winkel zur Nase
                c = fw // 2
                px[fh - 1, c] = dark; px[max(0, fh - 2), c] = dark * 1.2  # Pupille
            if style in ("covert", "feather"):
                px += rng.normal(0, 6)                                    # jede Feder ein wenig anders
                if fname in ("east", "west"):
                    px[:, 0] -= 14; px[:, -1] -= 8                        # Federrand
            if style == "covert" and fname in ("east", "west", "front", "back"):
                px[yy >= fh - 1] -= 22                                    # geschuppter Rand jeder Deckfeder
                px[(yy == fh - 2) & ((xx % 4) == 0)] -= 10
            if style in ("wing", "feather"):
                px[(xx % 3 == 0)] -= 10                                   # Federkiele
                if style == "feather" and fname in ("east", "west", "front", "back"):
                    tipr = max(1, fh // 4)
                    px[yy >= fh - tipr] = np.array((214, 176, 86)) + rng.normal(0, 5, (int((yy >= fh - tipr).sum()), 3))   # goldene Spitzen
                    px[yy == fh - tipr - 1] -= 14
            if style == "claw":
                px[:] = np.array(pal["claw"]) + rng.normal(0, 3, (fh, fw, 3))
            if style == "ear":
                px[:] = np.array(pal["ear"]) + rng.normal(0, 4, (fh, fw, 3))
            img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
            img[v:v + fh, u:u + fw, 3] = 255


# ====================================================================== Haltungen AR10
MENSCH_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "beten", "ansehen", "hand_erheben", "kreuze", "heilen", "plage"]
FEET = (0, 24, 0)


def _all(names):
    return sorted(n for n in names)


def _sides(fn):
    return [op for sx, side in ((-1, "right"), (1, "left")) for op in fn(sx, side)]


_CACHE = {}
HAND_MID = (0, 6.2, 0)                    # Handmitte im Unterarm


def _entries():
    if "e" not in _CACHE:
        import gen_pack as gp
        var = build("ophaniel_mensch").children[0]
        _CACHE["e"] = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
    return _CACHE["e"]


def _fold_hands(ops, names):
    """Beide Haende treffen sich vor der Brust (Fingerspitzen nach oben)."""
    import gen_pack as gp
    key = ("fold", tuple(map(str, ops)))
    if key in _CACHE: return _CACHE[key]
    e = _entries()
    for sx, s in ((-1, "right"), (1, "left")):
        tgt = lambda mats, sx=sx: gp._pt(mats, "body", (sx * 1.25, -5.5, -6.2))
        ops = gp._reach(e, ops, s, tgt, [-1.2, 0.0, -sx * 0.4, -1.4, 0.0], hand=HAND_MID)
    ops = ops + _sides(lambda sx, s: [([f"{s}_hand"], f"@{s}_hand", (-0.3, 0, 0))])
    _CACHE[key] = ops
    return ops


def _reach_both(ops, target, guess):
    """Beide Haende an Punkte im Raum des Rumpfs fuehren (target/guess je Seite sx)."""
    import gen_pack as gp
    key = ("both", tuple(map(str, ops)), tuple(target(1)), tuple(guess(1)))
    if key in _CACHE: return _CACHE[key]
    for sx, s in ((-1, "right"), (1, "left")):
        tgt = lambda mats, sx=sx: gp._pt(mats, "body", target(sx))
        ops = gp._reach(_entries(), ops, s, tgt, guess(sx), hand=HAND_MID)
    _CACHE[key] = ops
    return ops


def mensch_living(variant, pose, names):
    body = lambda rx, ry=0.0, rz=0.0: [(["body"], "@body", (rx, ry, rz))]
    head = lambda rx, ry=0.0, rz=0.0: [(["head"], "@head", (rx, ry, rz))]
    leg = lambda s, rx, knee=0.0, rz=0.0: [([f"{s}_leg"], f"@{s}_leg", (rx, 0, rz))] + \
        ([([f"{s}_shin"], f"@{s}_shin", (knee, 0, 0))] if knee else [])
    arm = lambda s, rx, ry=0.0, rz=0.0: [([f"{s}_arm"], f"@{s}_arm", (rx, ry, rz))]
    fore = lambda s, rx, ry=0.0, rz=0.0: [([f"{s}_forearm"], f"@{s}_forearm", (rx, ry, rz))]
    hand = lambda s, rx, ry=0.0, rz=0.0: [([f"{s}_hand"], f"@{s}_hand", (rx, ry, rz))]
    mantle = lambda rx: [(["mantle"], "@mantle", (rx, 0, 0))]
    front = lambda rx: [(["mantle_front"], "@mantle_front", (rx, 0, 0))]
    if pose == 0:      # bereit: aufrecht, Arme locker, Blick geradeaus
        return head(0.05) + _sides(lambda sx, s: arm(s, 0.05, 0, -sx * 0.04) + fore(s, -0.15))
    if pose in (1, 2):  # schreiten: ruhiger Schritt, Arme pendeln gegengleich
        a = 0.38 if pose == 1 else -0.38
        rk, lk = (0.0, 0.45) if pose == 1 else (0.45, 0.0)
        return leg("right", -a, rk) + leg("left", a, lk) + arm("right", a * 0.6) + arm("left", -a * 0.6) \
            + fore("right", -0.2) + fore("left", -0.2) + mantle(0.12) + front(-a * 0.5) + head(0.05)
    if pose == 3:      # beten: kniet auf beiden Knien, Haende vor der Brust gefaltet, Kopf gesenkt
        ops = [(_all(names), "+", (0, 5.6, 0))] + leg("right", 0.05, 1.55) + leg("left", 0.05, 1.55) \
            + front(-0.6) + mantle(0.2) + body(0.1) + head(0.42)
        return _fold_hands(ops, names)
    if pose == 4:      # ansehen: steht nach dem Umdrehen, Blick zum Spieler, Kinn leicht erhoben
        return head(-0.12) + body(-0.03) + arm("right", 0.1, 0, 0.08) + arm("left", -0.25, 0, -0.05) \
            + fore("left", -0.7) + fore("right", -0.1)
    if pose == 5:      # Hand erheben: rechte Hand hoch, Handflaeche nach vorn (Segensgeste/Befehl)
        return head(-0.2) + arm("right", -2.75, 0, 0.18) + fore("right", 0.25) + hand("right", 0.1, 1.57, 0) \
            + arm("left", 0.05, 0, -0.06) + fore("left", -0.2) + body(-0.05)
    if pose == 6:      # Kreuze herabrufen: beide Arme zum Himmel, Blick nach oben
        return head(-0.55) + body(-0.12) + _sides(lambda sx, s: arm(s, -2.85, 0, sx * 0.38) + fore(s, 0.1)) \
            + leg("right", 0.12) + leg("left", -0.12)
    if pose == 7:      # heilen: Arme ausgebreitet, Handflaechen nach vorn
        return _reach_both(head(-0.1) + body(-0.04), lambda sx: (sx * 13.0, -4.5, -5.0), lambda sx: [-0.6, 0.0, sx * 1.0, -0.3, 0.0]) \
            + _sides(lambda sx, s: hand(s, -0.9, 0, 0))
    if pose == 8:      # Heuschreckenplage: beide Arme nach vorn gestreckt, leicht vorgebeugt
        return body(0.1) + head(-0.1) + _sides(lambda sx, s: arm(s, -1.55, 0, -sx * 0.12) + fore(s, -0.05)
                                                + hand(s, -0.2, 0, 0)) + leg("right", -0.2) + leg("left", 0.25, 0.2) + mantle(0.2)
    return []


# ====================================================================== AR11 Loewengestalt (2. Fassung: ein Kopf, natuerlich)
def rbox(part, x, y, z, w, h, d, r, style=None):
    """Quader mit abgeschraegten Kanten: drei sich kreuzende Quader statt einem, damit die Form rund wirkt."""
    r = min(r, w / 3, h / 3, d / 3)
    if r <= 0.05:
        return part.box(x, y, z, w, h, d, style)
    part.box(x, y + r, z + r, w, h - 2 * r, d - 2 * r, style)
    part.box(x + r, y, z + r, w - 2 * r, h, d - 2 * r, style)
    part.box(x + r, y + r, z, w - 2 * r, h - 2 * r, d, style)
    return part


def _paw(p, front=True):
    """Pfote: Ballen mit vier Zehen, leicht gespreizt."""
    rbox(p, -4.4, 0, -5.8, 8.8, 3.2, 8.6, 1.3, "paw")
    for i, x in enumerate((-4.0, -1.9, 0.2, 2.3)):
        p.box(x, 0.8, -7.2 + (0.5 if i in (0, 3) else 0.0), 1.7, 2.4, 2.2, "paw")
        p.box(x + 0.35, 2.6, -7.8 + (0.5 if i in (0, 3) else 0.0), 1.0, 0.6, 0.8, "claw")


def ophaniel_loewe(v):
    """Loewengestalt: grosser weisser Loewe nach echtem Vorbild, ein Kopf, goldbraune Maehne, goldene Augen.
    Gerundete Formen (abgeschraegte Kanten), Beine mit Schulter, Ellbogen, Handgelenk bzw. Knie und Sprunggelenk.
    Rund 3 Bloecke bis zur Maehne, gut 4 Bloecke lang (ohne Schwanz)."""
    P = (0, -4, -6)
    body = v.child(Part("body", pivot=P, style="fur"))
    A = lambda x, y, z: (x - P[0], y - P[1], z - P[2])            # Weltpunkt -> Rumpf
    rbox(body, *A(-10.5, -13, -30), 21, 21, 22, 4)               # Brust und Schultern, tief
    rbox(body, *A(-8.5, -15, -27), 17, 6, 13, 2.5)               # Schulterblaetter
    rbox(body, *A(-7.5, 2, -30), 15, 8, 14, 3)                   # Brustbein, tief zwischen den Vorderbeinen
    waist = body.child(Part("waist", style="fur"))              # eigenes Teil (Modell hoechstens 3 Bloecke je Achse)
    rbox(waist, *A(-9.5, -12.5, -16), 19, 17, 30, 4.5)               # Taille, hochgezogener Bauch
    rbox(waist, *A(-6, 2, -16), 12, 4, 18, 1.5, "mane_dark")     # Bauchmaehne
    rbox(body, *A(-9, -9, -34), 18, 15, 11, 3.5, "mane")         # Brustmaehne (03.12. kuerzer)
    H = (0, -4, 10)
    hips = body.child(Part("hips", pivot=(H[0] - P[0], H[1] - P[1], H[2] - P[2]), style="fur"))
    B = lambda x, y, z: (x - H[0], y - H[1], z - H[2])
    rbox(hips, *B(-10, -13.5, 4), 20, 20, 24, 4.5)                  # Hueften und Keulen
    rbox(hips, *B(-8.5, -11.5, 25), 17, 15, 6, 3)                 # Hinterteil
    # ---- Vorderbeine: Schulter -> Ellbogen -> Handgelenk -> Pfote (leicht gebeugt, nicht steif)
    for side, sx in (("right", -1), ("left", 1)):
        up = body.child(Part(f"{side}_front_leg", pivot=A(sx * 7.2, -8, -21), rot=(0.18, 0, 0), style="fur"))
        rbox(up, -5, -5, -6, 10, 18, 11, 3)                       # Oberarm mit Schultermuskel
        fore = up.child(Part(f"{side}_front_shin", pivot=(0, 12.5, -0.5), rot=(-0.24, 0, 0), style="fur"))
        rbox(fore, -3.8, 0, -3.9, 7.6, 14.2, 7.8, 2.2)             # Unterarm
        wrist = fore.child(Part(f"{side}_front_wrist", pivot=(0, 13.7, -0.6), rot=(-0.22, 0, 0), style="fur"))
        rbox(wrist, -3.3, 0, -3.3, 6.6, 3.4, 6.6, 1.4)           # Handgelenk, leicht nach vorn
        paw = wrist.child(Part(f"{side}_front_paw", pivot=(0, 3.0, -0.4), rot=(0.28, 0, 0), style="paw"))
        _paw(paw)
    # ---- Hinterbeine: Huefte -> Knie -> Sprunggelenk -> Pfote
    for side, sx in (("right", -1), ("left", 1)):
        th = hips.child(Part(f"{side}_hind_leg", pivot=B(sx * 7, -6, 19), rot=(-0.42, 0, 0), style="fur"))
        rbox(th, -5.4, -6, -7.5, 10.8, 19, 14, 3.5)                 # Oberschenkel, kraeftig
        shin = th.child(Part(f"{side}_hind_shin", pivot=(0, 12, -1), rot=(1.0, 0, 0), style="fur"))
        rbox(shin, -3.6, 0, -3.8, 7.2, 11.5, 7.6, 2)               # Unterschenkel nach hinten
        hock = shin.child(Part(f"{side}_hind_hock", pivot=(0, 11, 0), rot=(-0.62, 0, 0), style="fur"))
        rbox(hock, -3, -0.5, -3, 6, 8, 6, 1.5)           # Mittelfuss steil nach unten
        paw = hock.child(Part(f"{side}_hind_paw", pivot=(0, 7.05, -0.3), rot=(0.04, 0, 0), style="paw"))
        _paw(paw, front=False)
    # ---- Schwanz in drei Gliedern mit Quaste
    t1 = hips.child(Part("tail", pivot=B(0, -9, 30), rot=(0.95, 0, 0), style="fur"))   # 03.12.: haengt nach hinten, nicht eingezogen
    rbox(t1, -1.6, 0, -1.6, 3.2, 11, 3.2, 0.8)
    t2 = t1.child(Part("tail_mid", pivot=(0, 10.5, 0), rot=(-0.25, 0, 0), style="fur"))
    rbox(t2, -1.35, 0, -1.35, 2.7, 10, 2.7, 0.6)
    t3 = t2.child(Part("tail_tip", pivot=(0, 9.5, 0), rot=(0.6, 0, 0), style="fur"))      # Spitze schwingt nach hinten oben
    rbox(t3, -1.2, 0, -1.2, 2.4, 6, 2.4, 0.5)
    rbox(t3, -2.3, 5, -2.3, 4.6, 6.5, 4.6, 1.5, "tuft")
    # ---- drei Koepfe: Hauptkopf in der Mitte (etwas kleiner als zuvor), zwei kleinere links und rechts
    for suffix, sx in LION_HEADS:
        k = HEAD_SCALE[suffix]
        side = sx != 0
        neck = body.child(Part("neck" + suffix, pivot=A(sx * 8.5, -9 if side else -8, -24 if side else -26),
                               rot=(0.8 if side else 0.7, 0, NECK_ROLL * sx), style="mane"))
        rbox(neck, -10.5 * k, -16 * k, -9.5 * k, 21 * k, 21 * k, 19 * k, 5.5 * k)   # Halsmaehne
        head = neck.child(Part("head" + suffix, pivot=(0, -12.5 * k, -1.5 * k), style="fur"))
        head.rot = tuple(np.add(gm.upright(body, neck, yaw=HEAD_YAW * sx), (-0.05, 0, 0)))  # stolz erhoben
        _lion_face(head, suffix)
        _scale_tree(head, k, keep_pivot=True)
    # ---- Fluegel: weisse Federn, goldene Spitzen; in Ruhe angelegt an den Flanken
    for side, sx in (("right", -1), ("left", 1)):
        _lion_wing(body, side, sx, A)


# Fluegel: Neigung der Glieder in der Welt (0 = nach hinten waagrecht, + = nach oben). S-Bogen: erst schraeg nach
# hinten oben, dann steil nach oben und leicht nach vorn, oben Knick nach hinten, Spitze sinkt leicht.
WING_NET = (0.75, 2.1, 0.3, -0.25)
WING_LEN = (12, 15, 18, 17)        # 03.12.: kuerzere Spannweite, dafuer laengere Federn (breiter Fluegel)
WING_ROLL = 0.2


FEATHER_TILT = {}


def _along(d, tilt):
    """Ansatzpunkt einer um tilt gekippten Feder, die an der Fluegelkante im Abstand d sitzt."""
    return d * np.sin(tilt), d * np.cos(tilt)


def _feathers(seg, name, net, z0, n, gap, lengths, tilt, y0=1.0, width=1.6, depth=3.6, style="feather", xoff=0.0):
    """Gruppe von Federn an einem Fluegelglied. tilt = Richtung in der Welt (0 = gerade nach unten,
    pi/2 = gerade nach hinten). Die Ansaetze bleiben auf der Fluegelkante, nur die Federn drehen sich."""
    rel = tilt - net
    FEATHER_TILT[name.split("_", 1)[1]] = tilt                  # Ruhe-Neigung merken (zum Ausbreiten)
    grp = seg.child(Part(name, pivot=(xoff, y0, z0), rot=(rel, 0, 0), style=style))
    L = lambda i: lengths[min(i, len(lengths) - 1)] if isinstance(lengths, (list, tuple)) else lengths
    for i in range(n):                                           # obere Lage
        y, z = _along(i * gap, rel)
        grp.box(-width / 2 - 0.25, y, z, width, L(i), depth, style)
    for i in range(n - 1):                                       # untere Lage, versetzt: dichteres Federkleid
        y, z = _along((i + 0.5) * gap, rel)
        f = 1.0 if style == "feather" else 0.9                   # Schwungfedern gleich lang: goldene Spitzen in einer Linie
        grp.box(-width / 2 + 0.25, y, z, width, (L(i) + L(i + 1)) / 2 * f, depth * 0.85, style)
    return grp


REST_T = (1.3, 1.2)  # Ruhe: Federn an Schulter und Oberarm liegen nach hinten an (Weltneigung), statt abzustehen
FAN_GROUP = 3        # Federn je Teil im Faecher (weniger = feinere Drehung, aber mehr Teile)


RETILT = {}          # Federgruppe -> Drehung beim Ausbreiten (Ruhe: eingeklappt, offen: gerade nach hinten)


def _fan(seg, name, net, z0, z1, lens, tilts, y0=1.0, peak=None, gap=2.2, group=None, spread_a=None, xoff=0.0, spread_tilts=None):
    """Feiner Federfaecher: Gruppen zu FAN_GROUP Federn, Neigung und Laenge steigen gleichmaessig entlang der Kante.
    Kleine Schritte zwischen den Gruppen, damit auch ausgebreitet keine Luecken entstehen."""
    n = int((z1 - z0) / gap) + 1
    k = 0
    G = group or FAN_GROUP
    for i0 in range(0, n, G):
        ids = list(range(i0, min(n, i0 + G)))
        f = lambda i: i / max(1, n - 1)
        t = tilts[0] + (tilts[1] - tilts[0]) * f((ids[0] + ids[-1]) / 2)
        def L(i):
            x = f(i)
            if peak is None: return lens[0] + (lens[1] - lens[0]) * x
            return lens[0] + (peak - lens[0]) * (x / 0.6) if x < 0.6 else peak + (lens[1] - peak) * ((x - 0.6) / 0.4)
        _feathers(seg, f"{name}{k}", net, z0 + ids[0] * gap, len(ids), gap, [L(i) for i in ids] + [L(ids[-1])], t, y0=y0, xoff=xoff)
        if spread_tilts is not None:                             # Faecher erst beim Ausbreiten
            spread_a = spread_tilts[0] + (spread_tilts[1] - spread_tilts[0]) * f((ids[0] + ids[-1]) / 2)
        if spread_a is not None:
            RETILT[f"{name}{k}".split("_", 1)[1]] = spread_a - (t - net)
        k += 1


def _lion_wing(body, side, sx, A):
    """Fluegel nach Patricks Vorlage (Markusloewe): steigt im S-Bogen auf (schraeg nach hinten, dann steil hoch und
    leicht nach vorn, oben Knick nach hinten) und laeuft weit nach hinten aus. Die Federn drehen sich entlang des
    Fluegels: vorn/am Ansatz zeigen sie nach unten, nach hinten hin immer mehr nach hinten. Am Ansatz breiter."""
    n0, n1, n2, n3 = WING_NET
    L0, L1, L2, L3 = WING_LEN
    w0 = body.child(Part(f"{side}_wing", pivot=A(sx * 7.0, -13.5, -13), rot=(n0, 0, sx * WING_ROLL), style="wing"))
    rbox(w0, -1.8, -2.0, -1, 3.6, 4.0, L0 + 1, 1.0)              # Ansatz, kraeftig
    _fan(w0, f"{side}_wing_t", n0, -0.5, 11.5, (16, 22), (REST_T[0], REST_T[0]), y0=3.0, group=2, spread_a=0.08, xoff=-sx * 1.7)   # Schulterfedern: in Ruhe am Ruecken angelegt        # Schulterfedern (H): gleich lang, Spitzen in einer Linie
    w1 = w0.child(Part(f"{side}_wing_arm", pivot=(0, 0, L0), rot=(n1 - n0, 0, 0), style="wing"))
    rbox(w1, -1.7, -1.9, -1, 3.4, 3.8, L1 + 1, 0.9)              # Bogen nach oben, leicht nach vorn
    _fan(w1, f"{side}_wing_u", n1, -0.5, 14.0, (23.5, 28.5), (REST_T[1], REST_T[1]), y0=3.0, group=2, spread_a=0.08, xoff=-sx * 1.7)
    w2 = w1.child(Part(f"{side}_wing_mid", pivot=(0, 0, L1), rot=(n2 - n1, 0, 0), style="wing"))
    rbox(w2, -1.7, -2.0, -2, 3.4, 4.0, L2 + 2, 1.0)              # Knick oben, Vorderkante nach hinten
    _feathers(w2, f"{side}_wing_f2", n2, 0, 9, 2.3, [8 + i * 0.3 for i in range(9)], n2 + 0.15, y0=0.8, style="covert", width=2.6)
    _feathers(w2, f"{side}_wing_f2b", n2, 0.8, 8, 2.3, [14 + i * 0.4 for i in range(8)], n2 + 0.2, y0=3.0, style="covert", width=2.2)
    _fan(w2, f"{side}_wing_s", n2, -1.5, 20.5, (30, 30), (n2 + 0.85, n2 + 0.85), y0=3.0, spread_a=0.1)   # in Ruhe nach hinten angelegt   # Armschwingen (D): parallel, gleich lang
    w3 = w2.child(Part(f"{side}_wing_tip", pivot=(0, 0, L2), rot=(n3 - n2, 0, 0), style="wing"))
    rbox(w3, -1.4, -1.6, -1, 2.8, 3.2, L3 + 1, 0.8)              # Hand
    _feathers(w3, f"{side}_wing_f5", n3, 0, 8, 2.3, [7 - i * 0.3 for i in range(8)], n3 + 0.3, style="covert", width=2.4)
    _fan(w3, f"{side}_wing_p", n3, -1.0, 18.5, (30, 27), (n3 + 1.0, n3 + 1.2), y0=3.0, peak=34, gap=1.7, group=2,
         spread_tilts=(0.3, 1.4))   # Handschwingen: in Ruhe gebuendelt nach hinten, ausgebreitet gefaechert   # Handschwingen (A): Faecher zur Spitze

def _lion_face(head, suffix):
    rbox(head, -7, -9.5, -6, 14, 12, 12, 3.5)                    # Schaedel
    rbox(head, -6.2, -7.4, -7.2, 12.4, 2.2, 3, 0.8, "fur")       # Stirn und Brauenwulst (ueber den Augen)
    head.box(-4.9, -5.3, -7.45, 3.0, 2.0, 0.3, "eye").box(1.9, -5.3, -7.45, 3.0, 2.0, 0.3, "eye")
    rbox(head, -3.2, -3.9, -12.5, 6.4, 2.8, 7.5, 1.1, "snout")   # Nasenruecken
    rbox(head, -4.8, -1.6, -13.2, 9.6, 5, 8, 2, "snout")         # Schnauze mit Schnurrhaarpolstern
    head.box(-1.6, -3.6, -13.35, 3.2, 1.8, 1.0, "nose")          # Nasenspiegel
    rbox(head, -6.2, -3.5, -9, 12.4, 6.5, 5, 2, "fur")           # Wangen
    jaw = head.child(Part("jaw" + suffix, pivot=(0, 3.0, -6.5), style="jaw"))
    rbox(jaw, -3.8, 0, -6.2, 7.6, 2.8, 7, 1, "jaw")              # Unterkiefer mit Kinn
    rbox(head, -7.0, -11.8, -3.6, 3.4, 3.0, 1.8, 0.6, "fur"); rbox(head, 3.6, -11.8, -3.6, 3.4, 3.0, 1.8, 0.6, "fur")   # runde Ohren, halb in der Maehne
    head.box(-6.2, -11.2, -3.75, 1.8, 1.6, 0.2, "ear").box(4.4, -11.2, -3.75, 1.8, 1.6, 0.2, "ear")
    rbox(head, -10.5, -10, -4.5, 21, 13, 6, 4, "mane_light")     # Halskrause um das Gesicht
    rbox(head, -12, -14, -2.5, 24, 18, 15, 6, "mane")            # Maehne hinter dem Kopf (unten kuerzer)


def _scale_tree(part, k, keep_pivot=False):
    """Teil samt Kindern um k verkleinern (Boxen und Drehpunkte der Kinder; der eigene Drehpunkt bleibt)."""
    if not keep_pivot:
        part.pivot = tuple(c * k for c in part.pivot)
    for b in part.boxes:
        b["o"] = [c * k for c in b["o"]]; b["s"] = [c * k for c in b["s"]]
    for c in part.children:
        _scale_tree(c, k)


LION_HEADS = (("", 0),)                      # drei Koepfe verworfen (03.12.), stattdessen Fluegel
HEAD_SCALE = {"": 1.0}
NECK_ROLL = 0.72       # aeussere Haelse kippen nach aussen
HEAD_YAW = 0.32        # aeussere Koepfe schauen leicht nach aussen

VARIANTS["ophaniel_loewe"] = [gm.scaled(ophaniel_loewe, 1.25)]
PAL["ophaniel_loewe"] = {"fur": (238, 232, 218), "snout": (244, 240, 230), "jaw": (234, 228, 214), "paw": (230, 224, 210),
                         "claw": (58, 50, 46), "mane": (198, 152, 88), "mane_light": (226, 200, 146), "mane_dark": (150, 108, 62),
                         "tuft": (110, 76, 44), "wing": (246, 244, 238), "feather": (240, 238, 230), "covert": (244, 242, 236), "nose": (176, 120, 110), "ear": (206, 176, 166), "eye": (232, 178, 36),
                         "skin": (238, 232, 218), "dark": (52, 40, 36)}


LOEWE_POSE_NAMES = ["bereit", "schritt_a", "schritt_b", "tatze_ausholen", "tatze_schlag", "blitz_laden", "blitz_speien",
                    "bruellen", "fluegel_aus", "flug_oben", "flug_unten", "biss_auf", "biss_zu", "sturz"]
WING_SEGS = ("wing", "wing_arm", "wing_mid", "wing_tip")


def _wing_ops(s, sx, nets, yaw, roll, flat=0.0):
    """Fluegel umformen: neue Neigungen der vier Glieder (wie WING_NET), dann um die Hochachse nach aussen schwenken
    (yaw) und um die Laengsachse anheben (roll). Drehungen in Weltachsen, tiefstes Glied zuerst."""
    ops = []
    rel_new = [nets[0]] + [nets[k] - nets[k - 1] for k in range(1, 4)]
    rel_old = [WING_NET[0]] + [WING_NET[k] - WING_NET[k - 1] for k in range(1, 4)]
    for k in (3, 2, 1, 0):
        d = rel_new[k] - rel_old[k]
        if abs(d) > 1e-6:
            ops.append(([f"{s}_{WING_SEGS[k]}"], f"@{s}_{WING_SEGS[k]}", (d, 0, 0)))
    if flat:
        for g_, d_ in RETILT.items():                           # eingeklappte Federn aufrichten
            ops.append(([f"{s}_{g_}"], f"@{s}_{g_}", (d_, 0, 0)))
        ops.append(([f"{s}_wing"], f"@{s}_wing", (0, 0, sx * flat)))  # um die Vorderkante: Federn zur Mitte ...
    if yaw: ops.append(([f"{s}_wing"], f"@{s}_wing", (0, sx * yaw, 0)))    # ... nach dem Ausschwenken zeigen sie nach hinten
    if roll: ops.append(([f"{s}_wing"], f"@{s}_wing", (0, 0, -sx * roll)))
    return ops


def loewe_living(variant, pose, names):
    """Haltungen des Loewen. Drehungen in Weltachsen; Neigen/Anheben des ganzen Koerpers kommt immer zuletzt."""
    sides = (("right", -1), ("left", 1))
    each = lambda fn: [op for s, sx in sides for op in fn(s, sx)]
    J = lambda part, rx, ry=0.0, rz=0.0: [([part], f"@{part}", (rx, ry, rz))]
    fl = lambda s, up=0.0, sh=0.0, wr=0.0, paw=0.0: J(f"{s}_front_leg", up) + J(f"{s}_front_shin", sh) \
        + J(f"{s}_front_wrist", wr) + (J(f"{s}_front_paw", paw) if paw else [])
    hl = lambda s, th=0.0, sh=0.0, hk=0.0: J(f"{s}_hind_leg", th) + J(f"{s}_hind_shin", sh) + J(f"{s}_hind_hock", hk)
    head = lambda rx, ry=0.0: J("neck", rx * 0.4) + J("head", rx * 0.6, ry)
    jaw = lambda a: J("jaw", a)
    tail = lambda a, ry=0.0: J("tail", a, ry)
    lift = lambda dy: [(_all(names), "+", (0, dy, 0))]
    pitch = lambda a, piv=(0, -4, 4): [(_all(names), piv, (a, 0, 0))]
    # Ruecken biegen: Taille an der Brust, Hueften an der Taille (negativ = Hinterteil nach unten)
    bend = lambda a, b: [(["waist", "hips"], WAIST_JOINT, (a, 0, 0)), (["hips"], HIP_JOINT, (b, 0, 0))]
    wings = lambda nets, yaw, roll, flat=0.0: each(lambda s, sx: _wing_ops(s, sx, nets, yaw, roll, flat))
    # Ausgestreckte Pranke: die Pfote dreht mit, Zehen zeigen in Richtung des Unterarms (nicht mehr waagrecht)
    reach = lambda s, up, sh: fl(s, up, sh, 0.0, PAW_ALIGN * min(1.0, abs(up + sh) / 1.6))
    if pose == 0:      # bereit: stolz, Fluegel wie bei der Statue
        return tail(0.1, 0.15)
    if pose in (1, 2):  # schreiten: diagonaler Gang, Fluegel leicht wippend
        a = 0.32 if pose == 1 else -0.32
        return fl("right", -a, 0.0 if a > 0 else 0.35, 0.0) + fl("left", a, 0.35 if a > 0 else 0.0) \
            + hl("left", -a * 0.8) + hl("right", a * 0.8) + tail(0.15, a * 0.6) + head(0.04, a * 0.1) \
            + wings((0.75, 2.1 - abs(a) * 0.2, 0.3, -0.25), 0, 0)
    if pose == 3:      # Tatze ausholen: richtet sich vorn auf, rechte Pranke hoch und gestreckt
        return reach("right", -1.7, -0.3) + fl("left", 0.3, 0.1) + hl("right", 0.15) + hl("left", 0.2) \
            + head(0.2) + jaw(0.45) + wings((0.5, 1.5, 0.5, 0.2), 0.5, 0.3) + tail(-0.3) + pitch(-0.2, (0, 24, 22)) + lift(-1)
    if pose == 4:      # Tatzenschlag: Pranke gestreckt schraeg nach vorn unten, Krallen voraus
        return reach("right", -1.15, 0.05) + fl("left", 0.4, 0.2) + hl("right", -0.2) + hl("left", 0.15) \
            + head(0.25) + jaw(0.55) + wings((0.6, 1.7, 0.15, -0.5), 0.3, 0.1) + tail(0.4) + pitch(0.1, (0, 24, 22))
    if pose == 5:      # Blitze laden: Kopf zurueck und hoch, Fluegel weit offen
        return fl("right", -0.15) + fl("left", -0.15) + head(-0.5) + wings(SPREAD, SPREAD_YAW, 0.4, WING_FLAT) \
            + tail(-0.4) + pitch(-0.06, (0, 24, 22)) + lift(-1)
    if pose == 6:      # Blitze speien (2E): geduckt, Kopf waagrecht nach vorn, Maul weit auf, Fluegel offen
        return fl("right", -0.55, 1.05, -0.5) + fl("left", -0.55, 1.05, -0.5) + hl("right", -0.55, 0.9, -0.35) \
            + hl("left", -0.55, 0.9, -0.35) + head(0.32) + jaw(0.9) \
            + wings(SPREAD, SPREAD_YAW - 0.15, 0.05, WING_FLAT) + tail(0.3) + lift(CROUCH)
    if pose == 7:      # bruellen: Kopf hoch, Maul auf, Fluegel ausgebreitet (Gestaltwechsel, Auftakt)
        return head(-0.3) + jaw(0.75) + wings(SPREAD, SPREAD_YAW, 0.15, WING_FLAT) + tail(-0.3, 0.3)
    if pose == 8:      # Fluegel aus (am Boden, kurz vor dem Abheben)
        return fl("right", 0.15, 0.3) + fl("left", 0.15, 0.3) + hl("right", -0.25, 0.25) + hl("left", -0.25, 0.25) \
            + wings(SPREAD, SPREAD_YAW, 0.05, WING_FLAT) + head(-0.1) + lift(1.5)
    if pose in (9, 10):  # fliegen: Koerper biegt sich, Hinterteil haengt senkrecht, Kopf schaut nach unten
        up = pose == 9
        legs = fl("right", -0.5, -0.2, 0.0, 0.5) + fl("left", -0.2, 0.6, 0.2) \
            + hl("right", 0.75, -0.15, 0.25) + hl("left", 0.9, -0.3, 0.3) + tail(0.6)
        w = wings(SPREAD, SPREAD_YAW, 1.05, WING_FLAT) if up else wings(SPREAD, SPREAD_YAW, -0.45, WING_FLAT)
        return legs + w + bend(-0.35, -0.4) + head(1.25) + pitch(FLIGHT_PITCH, (0, -4, -6)) + lift(-16 if up else -14)
    if pose in (11, 12):  # Biss (2E): vorgestreckt, erst Maul weit auf, dann zu
        open_ = pose == 11
        return fl("right", -0.35 if open_ else -0.2, 0.45) + fl("left", 0.25, 0.2) + hl("right", -0.3, 0.3) \
            + hl("left", -0.2, 0.25) + head(0.45 if open_ else 0.55) + jaw(0.95 if open_ else 0.0) \
            + wings((0.6, 1.7, 0.15, -0.5), 0.3, 0.1) + tail(0.2) + pitch(0.12, (0, 24, 22)) + lift(2)
    if pose == 13:     # Sturzflug (2E): Kopf voraus nach unten, Fluegel angelegt nach hinten, Pranken vorgestreckt
        return reach("right", -1.5, 0.0) + reach("left", -1.5, 0.0) + hl("right", 1.1, -0.2) + hl("left", 1.1, -0.2) \
            + head(-0.2) + jaw(0.6) + wings((0.6, 1.2, 0.2, -0.2), 0.35, -0.35) + tail(0.9) \
            + pitch(1.1, (0, 4, 0))
    return []


CROUCH = 7.0                       # Blitze speien: so viele Pixel tiefer (geduckt)
SPREAD = (0.3, 0.2, 0.0, -0.12)    # ausgebreitet: leicht nach vorn gewoelbte Vorderkante, Hand fast gerade nach aussen
SPREAD_TILT = (1.05, 1.5)            # Federrichtung ausgebreitet: vorn schraeg, Spitze fast parallel zur Kante
SPREAD_YAW = 1.38                    # nach aussen schwenken (knapp 80 Grad)
WING_FLAT = 1.45                     # Fluegelebene beim Ausbreiten waagrecht drehen (Federn zeigen nach hinten)
WAIST_JOINT = (0, -11, -15)          # Biegestellen im Ruecken (Pixel, nach der Skalierung 1,25)
HIP_JOINT = (0, -11, 7.5)
FLIGHT_PITCH = -0.7                  # Flug: Koerper steil, Hinterteil haengt
PAW_ALIGN = 1.3                      # Pfote dreht beim Ausstrecken mit dem Bein mit

# ====================================================================== Vorschau
def preview(kind="ophaniel_mensch", pose_fn=mensch_living, pose_names=MENSCH_POSE_NAMES, out="ophaniel_mensch_posen.png",
            views=(-90, -35, 145), lim=0.8, top=2.1, bg="#b9b3a6", dpi=75, center=(0.0, 0.0), zlo=0.0, elev=8):
    import gen_pack as gp
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    root = build(kind)
    gm.pack(root)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    paint(img, kind, root)
    os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
    Image.fromarray(img, "RGBA").save(os.path.join(ROOT, "docs", f"{kind}_textur.png"))
    tex = img.astype(float) / 255
    var = root.children[0]
    entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
    names = {e["part"].name for e in entries}
    models = {}
    for e in entries:
        if e["part"].boxes:
            models[e["part"].name] = gp.part_model(e["part"], "x", root.tex)
    corners = {
        "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
        "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
        "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
        "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
        "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
        "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    }
    light = np.array([0.4, 0.7, -0.6]); light /= np.linalg.norm(light)
    n = len(pose_names)
    wide = n == 1                                                   # eine Haltung: Ansichten nebeneinander
    fig = plt.figure(figsize=((3.6 * len(views), 3.6) if wide else (2.6 * n, 3.4 * len(views))), facecolor=bg)
    for pi, pname in enumerate(pose_names):
        mats = gp.apply_pose(entries, pose_fn(0, pi, names))
        polys, cols = [], []
        for pname_part, (model, off) in models.items():
            M = gp.model_to_world(mats[pname_part], off)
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
                            sh = 0.5 + 0.5 * max(0, np.dot(nn / nl, light)) if nl > 0 else 0.7
                            polys.append(np.stack([-w[:, 0], w[:, 2], w[:, 1]], axis=1))   # x gespiegelt: Minecraft-Welt ist rechtshaendig mit y oben
                            cols.append(np.clip(tex[tv, tu, :3] * sh, 0, 1))
        for row, azim in enumerate(views):
            ax = fig.add_subplot(1, len(views), row + 1, projection="3d") if wide else \
                fig.add_subplot(len(views), n, row * n + pi + 1, projection="3d")
            ax.set_facecolor(bg)
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none"))
            ax.set_xlim(center[0] - lim, center[0] + lim); ax.set_ylim(center[1] - lim, center[1] + lim); ax.set_zlim(zlo, top)
            ax.set_box_aspect((1, 1, (top - zlo) / (2 * lim))); ax.view_init(elev, azim); ax.axis("off")
            if row == 0: ax.set_title(pname, fontsize=12)
    plt.tight_layout()
    path = os.path.join(ROOT, "docs", out)
    plt.savefig(path, dpi=dpi, facecolor=bg)
    plt.close(fig)
    return path


if __name__ == "__main__":
    print(preview())
    print(preview("ophaniel_loewe", loewe_living, LOEWE_POSE_NAMES, "ophaniel_loewe_posen.png",
                  views=(-90, -50, -2), lim=3.2, top=6.0, dpi=70, center=(0, 1.0)))
