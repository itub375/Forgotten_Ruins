"""Erzeugt fuer Engel und Teufel je ein Java-Modell mit drei Varianten, zwei Texturen
(normal fuer die Kirche, verwahrlost fuer die Waldaltaere) und Vorschaubilder.

Aufruf:  python gen_models.py <ausgabeordner>

Koordinaten wie in Minecraft-Modellen: Pixel, y zeigt nach unten, Boden bei y=24, Vorderseite = -z.
Jede Variante haengt als eigene Gruppe ("v0", "v1", "v2") am Wurzelteil; das Modell blendet zur Laufzeit
die gewaehlte Variante ein. Teile mit broken=True fehlen bei verwahrlosten Statuen (abgebrochen).
"""
import math, sys, numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

TEX = 256
# Phase 2: Engel und Teufel haben sechs Varianten und brauchen mehr Platz (die anderen bleiben bei 256)
TEX_SIZE = {"engel": 512, "teufel": 512, "diener_engel": 512, "diener_teufel": 512}

def tex_size(kind):
    return TEX_SIZE.get(kind, TEX)

# Augen je Gesichtsstil: (Breite, fuer die sie gezeichnet wurden, Zeile, linke Spalte, Augenbreite).
# Bei anderer Kopfbreite (skalierte oder breitere Koepfe der Figuren V3–V5) werden sie mittig neu verteilt.
EYE_REF = {"dface": (11, 2, 1, 2), "goat": (7, 3, 0, 2), "gface": (8, 2, 1, 2), "face": (8, 3, 1, 2), "face2": (6, 3, 1, 1),
           "bface": (9, 3, 1, 2), "hoodface": (9, 3, 2, 2)}

def eye_layout(style, w):
    """Augen als [(zeile, spalte, breite)] in Texeln und dazu ihre x-Lage im Modell (Pixel ab Quaderrand).
    w: echte Breite der Vorderseite. Fuer die urspruengliche Breite bleibt alles wie bisher."""
    ref, row, left, ew = EYE_REF[style]
    gap0 = ref - 2 * left - 2 * ew
    if abs(w - ref) < 1e-6:
        return [(row, left, ew, float(left)), (row, ref - left - ew, ew, float(ref - left - ew))]
    fw = int(math.floor(w + 1e-6))
    gap = max(1, gap0 + (fw - 2 * ew - gap0) % 2)
    if fw - 2 * ew - gap < 0:
        gap = max(0, fw - 2 * ew)
    L = max(0, (fw - 2 * ew - gap) // 2)
    xl = (w - 2 * ew - gap) / 2                                   # Modell: genau mittig zur echten Breite
    return [(row, L, ew, xl), (row, L + ew + gap, ew, xl + ew + gap)]

class Part:
    def __init__(self, name, pivot=(0, 0, 0), rot=(0, 0, 0), style="stone", broken=False):
        self.name, self.pivot, self.rot, self.style, self.broken = name, pivot, rot, style, broken
        self.boxes, self.children = [], []
    def box(self, x, y, z, w, h, d, style=None):
        self.boxes.append({"o": (x, y, z), "s": (w, h, d), "style": style or self.style}); return self
    def child(self, p): self.children.append(p); return p

def solve_forearm(elbow, hands):
    """Rotation, die einen nach +y zeigenden Unterarm vom Ellbogen zu den Haenden ausrichtet."""
    d = [hands[i] - elbow[i] for i in range(3)]
    n = math.sqrt(sum(c * c for c in d)); d = [c / n for c in d]
    rx = math.acos(d[1]); sr = math.sin(rx)
    ry = math.atan2(d[0] / sr, d[2] / sr) if sr > 1e-6 else 0.0
    return (rx, ry, 0), n

# ====================================================================== ENGEL
def engel_betend(v):
    """Variante 0: betender Engel mit langen Haaren und erhobenen Fluegeln (Original)."""
    body = v.child(Part("body", style="robe"))
    body.box(-6, 12, -4, 12, 12, 8)            # Rock unten
    body.box(-7, 21, -5, 14, 3, 10)            # Saum
    body.box(-5, 4, -3, 10, 8, 6)              # Taille
    body.box(-5, -6, -3, 10, 10, 6)            # Brust
    body.box(-6, -6, -3, 12, 3, 7, "stone")    # Schultern
    body.box(-7, 14, 3, 14, 10, 2)             # Schleppe hinten
    head = v.child(Part("head", pivot=(0, -6, 0), rot=(0.32, 0, 0), style="stone"))
    head.box(-4, -8, -4, 8, 8, 8, "face")
    head.box(-4.5, -8.6, -4.5, 9, 3, 5, "hair")
    head.box(-4.5, -8.5, 0.5, 9, 13, 4, "hair")
    head.box(-5, -6, -3, 1, 9, 4, "hair")
    head.box(4, -6, -3, 1, 9, 4, "hair")
    head.box(-1.5, 0, -1.5, 3, 2, 3, "stone")
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 6.2, -5, 0), rot=(-0.2, 0, -sx * 0.1), style="robe"))
        arm.box(-1.5, -1, -1.5, 3, 7, 3)
        elbow, hands = (sx * 6.4, 1.2, -1.4), (sx * 1.2, 0.8, -5.5)
        rot, n = solve_forearm(elbow, hands)
        v.child(Part(f"{side}_forearm", pivot=elbow, rot=rot, style="robe")).box(-1.5, -0.5, -1.5, 3, int(round(n)) + 1, 3)
    hands = v.child(Part("hands", pivot=(0, 0.8, -5.5), rot=(-0.15, 0, 0), style="stone"))
    hands.box(-2, -5, -1, 2, 6, 2).box(0, -5, -1, 2, 6, 2)
    for side, sx in (("right", -1), ("left", 1)):
        wing = v.child(Part(f"{side}_wing", pivot=(sx * 2.5, -3, 3), rot=(0.12, sx * 0.75, sx * 0.22), style="wing"))
        wing.box(-1, -17, 1, 2, 7, 7)
        wing.box(-1, -11, 0, 2, 13, 13)
        wing.box(-1, 2, 2, 2, 10, 11)
        wing.box(-1.5, -4, -0.5, 3, 7, 3, "stone")
        tip = wing.child(Part(f"{side}_wing_tip", style="wing", broken=(side == "right")))
        tip.box(-1, 12, 4, 2, 7, 8)
        tip.box(-1, 18, 6, 2, 5, 4)

def engel_verhuellt(v):
    """Variante 1: verhuellte Gestalt mit Kapuze, Haende im Aermel gefaltet, Fluegel eng angelegt."""
    body = v.child(Part("body", style="robe"))
    body.box(-6, 10, -4, 12, 14, 8)            # Rock
    body.box(-6.5, 21, -4.5, 13, 3, 9)         # Saum
    body.box(-5, -4, -3.5, 10, 14, 7)          # Oberkoerper
    body.box(-6, -5, -4, 12, 4, 8)             # Umhang ueber den Schultern
    body.box(-5.5, 12, 3, 11, 12, 2)           # Faltenwurf hinten
    head = v.child(Part("head", pivot=(0, -5, -1), rot=(0.38, 0, 0), style="hood"))
    head.box(-4.5, -9, -4.5, 9, 9, 9, "hoodface")
    head.box(-3, -10, -1, 6, 2, 6, "hood")     # Kapuzenspitze
    head.box(-5, -7, -2, 1, 8, 7, "hood")      # Kapuzenrand seitlich
    head.box(4, -7, -2, 1, 8, 7, "hood")
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 5.6, -3, 0), rot=(-0.4, 0, -sx * 0.08), style="robe"))
        arm.box(-1.5, 0, -1.5, 3, 8, 3)
    sleeves = v.child(Part("sleeves", pivot=(0, 4, -4), rot=(-0.12, 0, 0), style="robe"))
    sleeves.box(-5, -2, -2, 10, 5, 4)
    sleeves.box(-1.5, -1.5, -2.8, 3, 3, 1, "stone")         # gefaltete Haende
    for side, sx in (("right", -1), ("left", 1)):
        wing = v.child(Part(f"{side}_wing", pivot=(sx * 2.5, -3, 3), rot=(0.08, sx * 0.28, sx * 0.06), style="wing"))
        wing.box(-1, -14, 0, 2, 10, 6)
        wing.box(-1, -4, 0, 2, 14, 7)
        wing.box(-1.5, -3, -0.5, 3, 5, 2, "stone")
        low = wing.child(Part(f"{side}_wing_low", style="wing", broken=(side == "right")))
        low.box(-1, 10, 1, 2, 9, 5)
        low.box(-1, 19, 2, 2, 4, 3)

def engel_schwert(v):
    """Variante 2: Waechter-Engel, Haende auf dem Knauf eines gesenkten Schwerts, Fluegel halb gespreizt."""
    body = v.child(Part("body", style="robe"))
    body.box(-5, 10, -3.5, 10, 14, 7)          # Rock
    body.box(-6, 21, -4.5, 12, 3, 9)           # Saum
    body.box(-5, -5, -3, 10, 15, 6)            # Oberkoerper
    body.box(-5.5, 5, -3.5, 11, 2, 7, "stone")  # Guertel
    body.box(-5.5, -5, -3.5, 11, 6, 1, "armor")  # Brustplatte
    body.box(-6.5, -6, -3.5, 4, 3, 7, "armor")  # Schulterstuecke
    body.box(2.5, -6, -3.5, 4, 3, 7, "armor")
    head = v.child(Part("head", pivot=(0, -6, 0), rot=(0.12, 0, 0), style="stone"))
    head.box(-4, -8, -4, 8, 8, 8, "face")
    head.box(-4.5, -8.6, -4.5, 9, 3, 9, "hair")  # kurzes Haar
    head.box(-4.5, -6, 1.5, 9, 6, 3, "hair")
    head.box(-1.5, 0, -1.5, 3, 2, 3, "stone")
    pommel = (0, 2.5, -6.5)
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 6.3, -5, 0), rot=(-0.35, 0, -sx * 0.12), style="robe"))
        arm.box(-1.5, -1, -1.5, 3, 7, 3)
        elbow = (sx * 6.6, 1.0, -2.4)
        rot, n = solve_forearm(elbow, (sx * 1.6, pommel[1], pommel[2]))
        v.child(Part(f"{side}_forearm", pivot=elbow, rot=rot, style="robe")).box(-1.5, -0.5, -1.5, 3, int(round(n)) + 1, 3)
    sword = v.child(Part("sword", pivot=pommel, style="blade"))
    sword.box(-1, -2.5, -1, 2, 1.5, 2, "stone")          # Knauf
    sword.box(-2.5, -1, -1.5, 5, 3, 3, "stone")          # Haende um den Griff
    sword.box(-4, 2, -0.5, 8, 1, 1, "stone")             # Parierstange
    sword.box(-1, 3, -0.5, 2, 9, 1)                      # Klinge oben
    sword.child(Part("blade_tip", style="blade", broken=True)).box(-1, 12, -0.5, 2, 9.5, 1)
    for side, sx in (("right", -1), ("left", 1)):
        wing = v.child(Part(f"{side}_wing", pivot=(sx * 2.5, -3, 2.5), rot=(0.18, sx * 1.1, sx * 0.42), style="wing"))
        wing.box(-1, -8, 0, 2, 12, 14)
        wing.box(-1, 4, 2, 2, 8, 12)
        wing.box(-1, 12, 4, 2, 6, 8)
        wing.box(-1.5, -4, -0.5, 3, 7, 3, "stone")
        top = wing.child(Part(f"{side}_wing_top", style="wing", broken=(side == "left")))
        top.box(-1, -16, 1, 2, 8, 9)

# ====================================================================== TEUFEL
def teufel_bock(v):
    """Variante 0: gehoernter Bock-Daemon mit Krallen (Original)."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 3, 8, 0), rot=(-0.35 if sx < 0 else -0.15, 0, 0), style="fur"))
        leg.box(-2.5, 0, -3, 5, 8, 6)
        shin = leg.child(Part(f"{side}_shin", pivot=(0, 7.5, 1), rot=(0.95 if sx < 0 else 0.75, 0, 0), style="stone"))
        shin.box(-1.5, 0, -1.5, 3, 7, 3)
        shin.child(Part(f"{side}_hoof", pivot=(0, 6.5, 0), rot=(-0.6, 0, 0), style="hoof")).box(-2, 0, -2.5, 4, 3, 4)
    pelvis = v.child(Part("pelvis", style="fur"))
    pelvis.box(-5, 3, -3, 10, 6, 6)
    tail = pelvis.child(Part("tail", pivot=(0, 6, 3), rot=(1.1, 0, 0), style="stone"))
    tail.box(-0.5, 0, 0, 1, 1, 8)
    tail.box(-1.5, -1, 7, 3, 2, 3, "horn")
    body = v.child(Part("body", pivot=(0, 5, 0), rot=(0.32, 0, 0), style="stone"))
    body.box(-6, -14, -3.5, 12, 15, 7)
    body.box(-5.5, -4, -4, 11, 5, 1, "rib")
    body.box(-6.5, -15, 0, 13, 6, 5, "fur")
    body.box(-10, -16, -3.5, 4, 3, 7, "horn")
    body.box(6, -16, -3.5, 4, 3, 7, "horn")
    head = body.child(Part("head", pivot=(0, -14, -2), rot=(-0.15, 0, 0), style="goat"))
    head.box(-3.5, -8, -4, 7, 8, 7, "goat")
    head.box(-2, -6, -9, 4, 5, 5, "snout")
    head.box(-1.5, -4, -10, 3, 3, 1, "snout")
    head.box(-1.5, -1, -8, 3, 6, 2, "fur")
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 3.5, -6, -1), rot=(0, 0, sx * 0.5), style="stone"))
        ear.box(min(0, sx * 4), -0.5, -1, 4, 1, 2)
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 2.5, -7.5, -1), rot=(0.35, 0, sx * 0.7), style="horn"))
        h1.box(-1.5, -4, -1.5, 3, 4, 3)
        h2 = h1.child(Part(f"{side}_horn2", pivot=(0, -3.5, 0), rot=(0.55, 0, sx * 0.75), style="horn"))
        h2.box(-1.5, -4, -1.5, 3, 4, 3)
        h3 = h2.child(Part(f"{side}_horn3", pivot=(0, -3.5, 0), rot=(0.7, 0, sx * 0.6), style="horn", broken=(side == "left")))
        h3.box(-1, -4, -1, 2, 4, 2)
        h3.child(Part(f"{side}_horn4", pivot=(0, -3.5, 0), rot=(0.9, 0, sx * 0.3), style="horn")).box(-0.5, -3, -0.5, 1, 3, 1)
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 7.5, -12, 0), rot=(-0.55, 0, -sx * 0.18), style="stone"))
        arm.box(-2, -1, -2, 4, 10, 4)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 8.5, 0), rot=(-0.55, 0, 0), style="stone"))
        fore.box(-1.5, 0, -1.5, 3, 9, 3)
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 8.5, 0), rot=(0.3, 0, 0), style="stone"))
        hand.box(-2, 0, -2, 4, 2, 4)
        for fx in (-1.6, -0.25, 1.1):
            hand.box(fx, 1.5, -2.2, 1, 4, 1, "claw")

def teufel_wasserspeier(v):
    """Variante 1: hockender Wasserspeier mit Fledermausfluegeln, Klauen auf dem Boden."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", style="skin"))
        leg.box(sx * 4.5 - 2, 21, -6.5, 4, 3, 6, "hoof")      # Fuss
        leg.box(sx * 4.5 - 1.5, 12, -4.5, 3, 10, 4)          # Schienbein
        leg.box(sx * 4.5 - 2, 9, -5.5, 4, 4, 11)             # Oberschenkel (nach hinten zur Huefte)
    pelvis = v.child(Part("pelvis", style="skin"))
    pelvis.box(-5, 8, 1, 10, 7, 7)
    tail = pelvis.child(Part("tail", pivot=(0, 13, 7), rot=(1.35, 0, 0), style="skin"))
    tail.box(-1, 0, -1, 2, 2, 9)
    tail.child(Part("tail_end", pivot=(0, 1, 8), rot=(-0.9, 0.6, 0), style="skin")).box(-0.5, 0, 0, 1, 1, 6).box(-1.5, -0.5, 5, 3, 2, 2, "horn")
    body = v.child(Part("body", pivot=(0, 10, 4), rot=(0.5, 0, 0), style="skin"))
    body.box(-6, -14, -4, 12, 14, 8)
    body.box(-5, -8, -4.5, 10, 7, 1, "rib")
    body.box(-1, -15, 3.5, 2, 13, 2, "horn")                  # Rueckenkamm
    head = body.child(Part("head", pivot=(0, -14, -2), rot=(-0.3, 0, 0), style="goat"))
    head.box(-4, -7, -6, 8, 7, 8, "gface")
    head.box(-3.5, -2, -7, 7, 3, 5, "snout")                  # Kiefer
    head.box(-3, 0.5, -6.8, 1, 2, 1, "claw").box(2, 0.5, -6.8, 1, 2, 1, "claw")   # Hauer
    for side, sx in (("right", -1), ("left", 1)):
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 3, -6.5, -2), rot=(-0.6, 0, sx * 0.35), style="horn"))
        h1.box(-1, -4, -1, 2, 4, 2)
        h1.child(Part(f"{side}_horn2", pivot=(0, -3.5, 0), rot=(-0.6, 0, 0), style="horn", broken=(side == "right"))).box(-0.5, -4, -0.5, 1, 4, 1)
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 4, -4, -1), rot=(0, sx * -0.4, sx * 0.6), style="skin"))
        ear.box(min(0, sx * 3), -0.5, -0.5, 3, 1, 2)
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 6.5, -12, -1), rot=(-0.75, 0, -sx * 0.15), style="skin"))
        arm.box(-2, -1, -2, 4, 10, 4)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 8.5, 0), rot=(0.75, 0, 0), style="skin"))
        fore.box(-1.5, 0, -1.5, 3, 8, 3)
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 7.5, 0), rot=(0.4, 0, 0), style="skin"))
        hand.box(-2, 0, -2, 4, 2, 4)
        for fx in (-1.6, -0.25, 1.1):
            hand.box(fx, 1.5, -2.6, 1, 3, 1, "claw")
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 4, -12, 3), rot=(-0.55, sx * 0.35, sx * 0.45), style="horn",
                               broken=(side == "left")))
        wing.box(-1, -9, -1, 2, 11, 2)                        # Fluegelknochen
        wing.box(-0.5, -8, 1, 1, 12, 6, "membrane")
        wing.box(-0.5, -6, 7, 1, 11, 4, "membrane")
        wing.box(-1, -10, 0, 2, 2, 11)                        # oberer Fluegelstrahl

def teufel_gefallen(v):
    """Variante 2: hagerer gefallener Engel mit geraden Hoernern und zerrissenen Fluegeln."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2.5, 11, 0), rot=(0, 0, sx * 0.04), style="skin"))
        leg.box(-1.5, 0, -1.5, 3, 11, 3)
        leg.box(-2, 11, -3.5, 4, 2, 5, "hoof")
        leg.box(-2, 11.5, -4.5, 1, 1.5, 1, "claw").box(1, 11.5, -4.5, 1, 1.5, 1, "claw")
    cloth = v.child(Part("cloth", style="cloth"))
    cloth.box(-4.5, 9, -3, 9, 5, 6)
    cloth.box(-4, 14, -3.2, 3, 4, 1).box(1.5, 14, -3.2, 2, 6, 1).box(-1, 14, 2.2, 3, 7, 1)   # Fetzen
    body = v.child(Part("body", pivot=(0, 10, 0), rot=(0.18, 0, 0), style="skin"))
    body.box(-4.5, -15, -2.5, 9, 15, 5)
    body.box(-4, -12, -3, 8, 7, 1, "rib")
    body.box(-5.5, -16, -2.5, 3, 3, 5, "horn").box(2.5, -16, -2.5, 3, 3, 5, "horn")   # knochige Schultern
    head = body.child(Part("head", pivot=(0, -15, -0.5), rot=(0.55, 0, 0), style="face2"))
    head.box(-3, -7, -3.5, 6, 7, 6, "face2")
    head.box(-2.5, -1, -3.8, 5, 2, 2, "face2")
    for side, sx in (("right", -1), ("left", 1)):
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 2, -6.5, -1), rot=(-0.55, 0, sx * 0.28), style="horn"))
        h1.box(-1, -5, -1, 2, 5, 2)
        h1.child(Part(f"{side}_horn2", pivot=(0, -4.5, 0), rot=(-0.25, 0, -sx * 0.1), style="horn",
                      broken=(side == "left"))).box(-0.5, -5, -0.5, 1, 5, 1)
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 5.5, -13, 0), rot=(-0.05, 0, -sx * 0.1), style="skin"))
        arm.box(-1.5, -1, -1.5, 3, 12, 3)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 10.5, 0), rot=(-0.25, 0, sx * 0.05), style="skin"))
        fore.box(-1.25, 0, -1.25, 2.5, 10, 2.5)
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 9.5, 0), style="skin"))
        hand.box(-1.5, 0, -1.5, 3, 2, 3)
        for fx in (-1.4, -0.25, 0.9):
            hand.box(fx, 1.5, -1.6, 0.6, 4, 0.6, "claw")
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 2, -12, 2), rot=(0.35, sx * 0.55, sx * 0.3), style="horn"))
        wing.box(-0.5, -14, 0, 1, 15, 2)                      # Fluegelknochen
        wing.box(-0.5, -14, 2, 1, 1, 6, "horn")              # oberer Strahl, innen
        wing.box(-0.25, -13, 1, 0.5, 14, 4, "membrane")
        wing.box(-0.25, -13, 5, 0.5, 19, 3, "membrane")
        wing.box(-0.25, -13, 8, 0.5, 11, 2, "membrane")      # Riss
        outer = wing.child(Part(f"{side}_wing_outer", style="membrane", broken=(side == "right")))
        outer.box(-0.5, -14, 8, 1, 1, 7, "horn")             # oberer Strahl, aussen
        outer.box(-0.25, -13, 10, 0.5, 22, 3)
        outer.box(-0.25, -13, 13, 0.5, 15, 2)

# ====================================================================== KLEINE STATUEN (Phase 4)
# Eigene, kleinere Figuren in Originalgroesse (ca. 1,5 Bloecke hoch). Sie werden nie verwahrlost.

def _putto_basis(v, head_rot):
    """Pausbaeckiger Kinderengel: kurze Beine, runder Bauch, grosser Lockenkopf, kleine Fluegel."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2, 18, 0), style="stone"))
        leg.box(-1.75, 0, -1.75, 3.5, 6, 3.5)
    body = v.child(Part("body", style="stone"))
    body.box(-4, 9, -3, 8, 8, 6)                   # Rumpf
    body.box(-3.5, 11, -3.6, 7, 5, 1)              # Bauch
    body.box(-4.5, 15, -3.5, 9, 3.5, 7, "robe")    # Tuch um die Huefte
    body.box(-1, 15, -4, 2, 6, 1, "robe")          # Tuchzipfel vorn
    head = v.child(Part("head", pivot=(0, 9, 0), rot=head_rot, style="stone"))
    head.box(-4.5, -9, -4.5, 9, 9, 9, "face")
    head.box(-5, -9.6, -5, 10, 3, 10, "curls")     # Locken oben
    head.box(-5, -7, 1.5, 10, 6, 4, "curls")       # Locken hinten
    head.box(-5.3, -6.5, -3, 1, 4, 4, "curls").box(4.3, -6.5, -3, 1, 4, 4, "curls")
    for side, sx in (("right", -1), ("left", 1)):
        wing = v.child(Part(f"{side}_wing", pivot=(sx * 2.5, 10.5, 3), rot=(0.3, sx * 0.65, sx * 0.4), style="wing"))
        wing.box(-0.75, -7, 0, 1.5, 7, 6)
        wing.box(-0.75, 0, 1, 1.5, 4, 5)
        wing.box(-1, -1.5, -0.5, 2, 3, 2, "stone")
    return head

def putto_betend(v):
    """Variante 0: betender Putto mit gefalteten Haenden."""
    _putto_basis(v, (0.25, 0, 0))
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 4.5, 10, 0), rot=(-1.0, 0, -sx * 0.45), style="stone"))
        arm.box(-1.5, -0.5, -1.5, 3, 6, 3)
    hands = v.child(Part("hands", pivot=(0, 12.5, -5), rot=(-0.2, 0, 0), style="stone"))
    hands.box(-1.5, -4, -1, 3, 5, 2)

def putto_posaune(v):
    """Variante 1: Putto mit Posaune, Kopf erhoben."""
    _putto_basis(v, (-0.3, 0, 0))
    for side, sx in (("right", -1), ("left", 1)):
        arm = v.child(Part(f"{side}_arm", pivot=(sx * 4.5, 10, 0), rot=(-1.5, 0, -sx * 0.5), style="stone"))
        arm.box(-1.5, -0.5, -1.5, 3, 6, 3)
    horn = v.child(Part("trumpet", pivot=(0, 5.5, -4), rot=(-0.35, 0, 0), style="blade"))
    horn.box(-0.75, -0.75, -9, 1.5, 1.5, 9)        # Rohr
    horn.box(-2, -2, -11, 4, 4, 2)                 # Schalltrichter
    horn.box(-1.5, -1, -4, 3, 2, 2, "stone")       # Haende am Rohr

def kobold_hockend(v):
    """Variante 0: hockender Kobold mit Spitzohren, kurzen Hoernern und Fledermausfluegeln."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", style="skin"))
        leg.box(sx * 3 - 1.75, 21.5, -5, 3.5, 2.5, 5, "hoof")     # Fuss
        leg.box(sx * 3 - 1.25, 15, -3.5, 2.5, 7, 3)               # Schienbein
        leg.box(sx * 3 - 1.75, 13, -4, 3.5, 3.5, 8)               # Oberschenkel
    pelvis = v.child(Part("pelvis", style="skin"))
    pelvis.box(-4, 12, 0, 8, 5, 6)
    tail = pelvis.child(Part("tail", pivot=(0, 15, 5.5), rot=(1.2, 0, 0), style="skin"))
    tail.box(-0.5, 0, -0.5, 1, 1, 7)
    tail.box(-1.5, -0.5, 6.5, 3, 2, 2.5, "horn")                  # Pfeilspitze
    body = v.child(Part("body", pivot=(0, 14, 2), rot=(0.45, 0, 0), style="skin"))
    body.box(-4, -9, -3, 8, 9, 6)
    body.box(-3.5, -5, -3.6, 7, 5, 1, "rib")                     # Bauch
    head = body.child(Part("head", pivot=(0, -9, -1), rot=(-0.4, 0, 0), style="gface"))
    head.box(-4, -7, -4.5, 8, 7, 8, "gface")
    head.box(-3, -2, -5.2, 6, 1.5, 1, "snout")                   # Grinsen
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 4, -4.5, -1), rot=(0.1, sx * -0.25, sx * -0.35), style="skin"))
        ear.box(min(0, sx * 5), -1, -0.5, 5, 2, 1)
        horn = head.child(Part(f"{side}_horn1", pivot=(sx * 2.5, -6.5, -2), rot=(-0.4, 0, sx * 0.35), style="horn"))
        horn.box(-0.75, -3, -0.75, 1.5, 3, 1.5)
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 4.5, -8, 0), rot=(-0.95, 0, -sx * 0.2), style="skin"))
        arm.box(-1.25, -0.5, -1.25, 2.5, 7, 2.5)
        hand = arm.child(Part(f"{side}_hand", pivot=(0, 6.5, 0), rot=(0.5, 0, 0), style="skin"))
        hand.box(-1.5, 0, -1.5, 3, 1.5, 3)
        for fx in (-1.3, -0.25, 0.8):
            hand.box(fx, 1, -1.8, 0.6, 2.5, 0.6, "claw")
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 2.5, -7.5, 2.5), rot=(-0.35, sx * 0.5, sx * 0.55), style="horn"))
        wing.box(-0.5, -6, -0.5, 1, 7, 1.5)
        wing.box(-0.25, -5, 1, 0.5, 8, 5, "membrane")
        wing.box(-0.5, -6.5, 0, 1, 1, 6)

def kobold_dreizack(v):
    """Variante 1: stehender Kobold mit Dreizack und gebogenen Hoernern."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2, 15, 0), style="skin"))
        leg.box(-1.5, 0, -1.5, 3, 7, 3)
        leg.box(-1.75, 7, -2.5, 3.5, 2, 4, "hoof")
    pelvis = v.child(Part("pelvis", style="cloth"))
    pelvis.box(-4, 12, -2.5, 8, 4, 5)
    tail = pelvis.child(Part("tail", pivot=(0, 14.5, 2.5), rot=(0.9, 0.3, 0), style="skin"))
    tail.box(-0.5, 0, -0.5, 1, 1, 8)
    tail.box(-1.5, -0.5, 7.5, 3, 2, 2.5, "horn")
    body = v.child(Part("body", pivot=(0, 13, 0), rot=(0.1, 0, 0), style="skin"))
    body.box(-4, -9, -2.5, 8, 9, 5)
    body.box(-3.5, -6, -3.4, 7, 6, 1, "rib")                     # Bauch
    head = body.child(Part("head", pivot=(0, -9, 0), rot=(0.05, 0, 0), style="goat"))
    head.box(-3.5, -7, -3.5, 7, 7, 7, "goat")
    head.box(-2, -2.5, -4.5, 4, 2, 1, "snout")
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 3.5, -4, 0), rot=(0, sx * -0.3, sx * -0.25), style="skin"))
        ear.box(min(0, sx * 4), -1, -0.5, 4, 2, 1)
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 2, -6.5, -1), rot=(-0.2, 0, sx * 0.5), style="horn"))
        h1.box(-0.75, -3, -0.75, 1.5, 3, 1.5)
        h1.child(Part(f"{side}_horn2", pivot=(0, -2.75, 0), rot=(-0.7, 0, -sx * 0.5), style="horn")).box(-0.5, -3, -0.5, 1, 3, 1)
    for side, sx in (("right", -1), ("left", 1)):
        rot = (-0.75, 0, 0.12) if sx < 0 else (-0.15, 0, -0.18)
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 4.5, -8, 0), rot=rot, style="skin"))
        arm.box(-1.25, -0.5, -1.25, 2.5, 8, 2.5)
        hand = arm.child(Part(f"{side}_hand", pivot=(0, 7.5, 0), style="skin"))
        hand.box(-1.5, 0, -1.5, 3, 1.5, 3)
        for fx in (-1.3, -0.25, 0.8):
            hand.box(fx, 1, -1.8, 0.6, 2.5, 0.6, "claw")
    fork = v.child(Part("fork", pivot=(-6, 9, -4.5), style="horn"))
    fork.box(-0.5, -12, -0.5, 1, 27, 1)                          # Stiel bis zum Boden
    fork.box(-2.5, -13, -0.5, 5, 1, 1)                            # Querstueck
    for fx in (-2.5, -0.5, 1.5):
        fork.box(fx, -16, -0.5, 1, 3, 1)                          # Zinken

# ====================================================================== SATAN (Phase 6.6)
def satan_alt(v):
    """Satan, Herrscher der Unterwelt: grosser, gebeugter Daemon. Lange Bockbeine mit Hufkrallen, hagerer Rumpf mit
    Rippen und Rueckendornen, lange Arme mit blutroten Klauen, Schaedel mit Widderhoernern, Brauenwulst, Schlitzaugen
    und Reisszaehnen, zerfetzte Fluegel, Stachelschwanz, Lendenfetzen. Haltung: lauernd vorgebeugt."""
    for side, sx in (("right", -1), ("left", 1)):
        # Bockbein (Knie nach vorn, Sprunggelenk nach hinten)
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 4, 4, 0), rot=(-0.5, 0, -sx * 0.08), style="bskin"))
        thigh.box(-2.5, 0, -2.5, 5, 9, 5)
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 8.5, 0), rot=(1.1, 0, 0), style="bskin"))
        shin.box(-1.75, 0, -1.75, 3.5, 8, 3.5)
        shin.box(-0.6, 1, 1.5, 1.2, 3, 1.5, "horn")             # Sporn
        hock = shin.child(Part(f"{side}_hock", pivot=(0, 7.5, 0), rot=(-0.75, 0, 0), style="bskin"))
        hock.box(-1.5, 0, -1.5, 3, 6, 3)
        foot = hock.child(Part(f"{side}_foot", pivot=(0, 5.6, 0), rot=(0.15, 0, 0), style="claw"))
        foot.box(-2, -0.6, -2.5, 4, 1.4, 3.5, "hoof")
        for fx in (-1.9, -0.5, 0.9):
            foot.box(fx, -0.4, -4.8, 1, 1.2, 2.5, "claw")
    pelvis = v.child(Part("pelvis", style="bskin"))
    pelvis.box(-5, 1, -3.5, 10, 5, 7)
    pelvis.box(-5.5, 2.5, -4, 11, 1.2, 8, "rags")                # Guertel
    pelvis.box(-2.5, 3.5, -4.3, 5, 8, 0.8, "rags")               # Lendenfetzen vorn, ungleich lang
    pelvis.box(2.6, 3.5, -4.2, 2, 5.5, 0.8, "rags")
    pelvis.box(-3.5, 3.5, 3.6, 7, 9, 0.8, "rags")                # hinten
    tail = pelvis.child(Part("tail", pivot=(0, 4.5, 3.5), rot=(1.25, 0, 0), style="bskin"))
    tail.box(-1.25, 0, -1.25, 2.5, 2.5, 9)
    tail2 = tail.child(Part("tail_end", pivot=(0, 1, 8.5), rot=(-0.6, 0.4, 0), style="bskin"))
    tail2.box(-0.75, -0.5, 0, 1.5, 1.5, 8)
    tail2.box(-1.5, -1, 7.5, 3, 2.5, 3.5, "hornr")               # Stachel
    body = v.child(Part("body", pivot=(0, 3, 0), rot=(0.45, 0, 0), style="bskin"))
    body.box(-5, -6, -3.5, 10, 6.5, 7)                           # schmale Taille
    body.box(-7.5, -16, -4.5, 15, 10.5, 9)                       # breiter Brustkorb
    body.box(-5.5, -13, -5, 11, 8, 1, "rib")                     # Rippen
    body.box(-4, -5.5, -4, 8, 4, 1, "rib")                       # Bauchmuskeln
    for i in range(5):                                           # Rueckendornen
        body.box(-0.75, -17 + i * 3, 4.2, 1.5, 1.5, 2.5 - i * 0.3, "horn")
    for sx in (-1, 1):
        body.box(sx * 7.5 - 1.25, -19, -1.5, 2.5, 3.5, 2.5, "hornr")   # Schulterdornen
    head = body.child(Part("head", pivot=(0, -16, -2.5), rot=(-0.5, 0, 0), style="bface"))
    head.box(-4.5, -8, -5.5, 9, 9, 9, "bface")                   # Schaedel
    head.box(-5, -6.5, -6.3, 10, 1.6, 1.6, "brow")              # Brauenwulst
    head.box(-3.5, 1, -6.2, 7, 2.5, 4.5, "mouth")                # Kiefer
    for fx in (-3, -1.3, 0.5, 2.2):
        head.box(fx, 2.8, -6.5, 0.8, 1.8 if fx in (-3, 2.2) else 1.1, 0.8, "fang")     # Reisszaehne
    head.box(-4.8, -8.4, -1, 9.6, 2, 6, "brow")                  # Hinterkopf
    for side, sx in (("right", -1), ("left", 1)):
        # Widderhoerner: weit nach oben, aussen und hinten geschwungen
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 3.5, -7.5, -1), rot=(-0.5, 0, sx * 1.15), style="horn"))
        h1.box(-2, -6, -2, 4, 6, 4)
        h2 = h1.child(Part(f"{side}_horn2", pivot=(0, -5.5, 0), rot=(-0.7, 0, -sx * 0.55), style="horn"))
        h2.box(-1.5, -6, -1.5, 3, 6, 3)
        h3 = h2.child(Part(f"{side}_horn3", pivot=(0, -5.5, 0), rot=(-0.9, 0, -sx * 0.6), style="hornr"))
        h3.box(-1, -5, -1, 2, 5, 2)
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 4.5, -4, -1), rot=(0.2, sx * -0.4, sx * -0.6), style="bface"))
        ear.box(min(0, sx * 4), -1, -0.5, 4, 2, 1)
        tongue = head.child(Part(f"{side}_tongue", pivot=(sx * 1.0, 2.5, -5.8), rot=(0.2, 0, -sx * 0.1), style="tongue"))
        tongue.box(-0.7, 0, -0.5, 1.4, 4.5, 1)
        tongue.box(-0.9, 4, -0.5, 0.8, 2, 1).box(0.1, 4, -0.5, 0.8, 2, 1)
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 8.5, -15, 0), rot=(-0.55, 0, -sx * 0.3), style="bskin"))
        arm.box(-2.5, -1.5, -2.5, 5, 11.5, 5)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 9.5, 0), rot=(-0.55, 0, sx * 0.15), style="bskin"))
        fore.box(-2, 0, -2, 4, 10, 4)
        fore.box(sx * 1.6 - 0.5, 2, 1.2, 1, 2.5, 1.5, "horn")      # Ellbogendorn
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 9.5, 0), rot=(0.3, 0, 0), style="bskin"))
        hand.box(-2.5, 0, -2.25, 5, 3, 4.5)
        for fx in (-2.4, -1.0, 0.4, 1.6):
            hand.box(fx, 2.5, -1.6, 0.9, 7, 0.9, "claw")         # lange Klauen
        hand.box(sx * 2.4 - 0.45, 1, -2.4, 0.9, 4.5, 0.9, "claw")    # Daumenkralle
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 3, -14, 4), rot=(0.2, sx * 0.85, sx * 0.4), style="horn"))
        wing.box(-1, -15, -1, 2, 16, 2)                          # Fluegelknochen
        wing.box(-1, -16, 0, 2, 2, 17)                           # oberer Strahl
        wing.box(-0.4, -14, 1, 0.8, 19, 5, "membrane")           # zerfetzte Haut
        wing.box(-0.4, -14, 6, 0.8, 15, 5, "membrane")
        wing.box(-0.4, -14, 11, 0.8, 10, 4, "membrane")
        wing.box(-0.4, -14, 15, 0.8, 6, 2, "membrane")
        wing.box(-0.7, -16.5, 16, 1.4, 3, 1.4, "hornr")          # Kralle an der Fluegelspitze

# ====================================================================== PHASE 2 (Roadmap MO1–MO6): Figuren V3–V5
# Gehaltene Waffen haengen als Kind am Unterarm und stehen in der Grundhaltung senkrecht in der Welt
# (upright), damit sie in den Posen mit dem Arm mitgehen.

GROUND = (0.0, 24.0, 0.0)

def _m(p):
    m = np.eye(4); m[:3, :3] = rotm(*p.rot); m[:3, 3] = p.pivot; return m

def chain_matrix(*parts):
    """Lage des letzten Teils im Raum der Variante (Kette von oben nach unten)."""
    m = np.eye(4)
    for p in parts: m = m @ _m(p)
    return m

def euler_of(R):
    """Winkel (rx, ry, rz) zu R = Rz @ Ry @ Rx (wie rotm)."""
    ry = math.asin(max(-1.0, min(1.0, -R[2, 0])))
    rx = math.atan2(R[2, 1], R[2, 2]); rz = math.atan2(R[1, 0], R[0, 0])
    return (rx, ry, rz)

def upright(*chain, yaw=0.0):
    """Drehung fuer ein Kind am Ende der Kette, die es in der Welt senkrecht stellt (optional um die Hochachse gedreht)."""
    R = chain_matrix(*chain)[:3, :3]
    return euler_of(R.T @ rotm(0, yaw, 0))

def to_local(chain, world_pt):
    """Weltpunkt (Raum der Variante) in Koordinaten des letzten Teils der Kette."""
    m = chain_matrix(*chain)
    return tuple((np.linalg.inv(m) @ np.array([*world_pt, 1.0]))[:3])

def end_of(part, local):
    return tuple((_m(part) @ np.array([*local, 1.0]))[:3])

def limb(v, name, start, end, style, thick=3.0, extra=1.0):
    """Gerades Glied von start nach end (Weltpunkte der Variante), wie die Unterarme der alten Engel."""
    rot, n = solve_forearm(start, end)
    p = v.child(Part(name, pivot=start, rot=rot, style=style))
    p.box(-thick / 2, -0.5, -thick / 2, thick, n + extra, thick)
    return p, n

def _scale_inner(p, s):
    for b in p.boxes:
        b["o"] = tuple(round(x * s, 4) for x in b["o"]); b["s"] = tuple(round(x * s, 4) for x in b["s"])
    for c in p.children:
        c.pivot = tuple(x * s for x in c.pivot); _scale_inner(c, s)

def scaled(fn, s):
    """Figur um den Boden unter den Fuessen skalieren (Phase 2: etwas kleiner bzw. groesser)."""
    def build(v):
        fn(v)
        for c in v.children:
            c.pivot = tuple((p - g) * s + g for p, g in zip(c.pivot, GROUND))
            _scale_inner(c, s)
    build.__doc__, build.__name__ = fn.__doc__, fn.__name__
    build.scale = s
    return build

def _feather_wings(v, pivot_y, pivot_z, rot, broken_side, big=True, style="wing", parent=None):
    """Federfluegel wie bei den alten Engeln, Spitze bricht bei verwahrlosten Statuen auf einer Seite ab."""
    host = parent or v
    for side, sx in (("right", -1), ("left", 1)):
        wing = host.child(Part(f"{side}_wing", pivot=(sx * 2.5, pivot_y, pivot_z),
                               rot=(rot[0], sx * rot[1], sx * rot[2]), style=style))
        wing.box(-1, -15, 1, 2, 7, 7)
        wing.box(-1, -9, 0, 2, 12, 13)
        wing.box(-1, 3, 2, 2, 9, 11)
        wing.box(-1.5, -4, -0.5, 3, 7, 3, "stone" if style == "wing" else "horn")
        tip = wing.child(Part(f"{side}_wing_tip", style=style, broken=(side == broken_side)))
        tip.box(-1, 12, 4, 2, 7 if big else 4, 8)
        if big: tip.box(-1, 18, 6, 2, 4, 4)

def _engel_head(v, pivot, rot, hair="long"):
    head = v.child(Part("head", pivot=pivot, rot=rot, style="stone"))
    head.box(-4, -8, -4, 8, 8, 8, "face")
    head.box(-4.5, -8.6, -4.5, 9, 2.5, 9, "hair")
    if hair == "long":
        head.box(-4.5, -8.5, 0.5, 9, 13, 4, "hair")
        head.box(-4.8, -7, -3, 0.8, 9, 4, "hair").box(4, -7, -3, 0.8, 9, 4, "hair")
    elif hair == "curls":
        head.box(-5, -9.2, -4.8, 10, 3, 10, "curls")
        head.box(-5, -7, 1.5, 10, 7, 4, "curls")
        head.box(-5.2, -7, -3, 1, 5, 4, "curls").box(4.2, -7, -3, 1, 5, 4, "curls")
    else:
        head.box(-4.5, -7, 1.5, 9, 6, 3, "hair")
        head.box(-4.8, -7, -2, 0.8, 3, 4, "hair").box(4, -7, -2, 0.8, 3, 4, "hair")
    head.box(-1.5, 0, -1.5, 3, 2, 3, "stone")
    return head

# ---------------------------------------------------------------------- Engel
def engel_stab(v):
    """Variante 3: Pilger-Engel (Raphael), hoher Stab in der Rechten, die Linke zum Segen erhoben, Reisemantel."""
    body = v.child(Part("body", style="robe"))
    body.box(-5.5, 10, -3.5, 11, 14, 7)                       # Rock
    body.box(-6.5, 21, -4.5, 13, 3, 9)                        # Saum
    body.box(-5, -5, -3, 10, 15, 6)                           # Oberkoerper
    body.box(-5.6, 4, -3.6, 11.2, 1.5, 7.2, "stone")          # Kordel
    body.box(-1.5, 5.5, -3.9, 1, 6, 1, "stone")               # Kordelende
    body.box(-6.5, -6, -4, 13, 3.5, 8, "hood")                # umgelegte Kapuze
    body.box(-6.5, -3, 2.8, 13, 26.5, 2, "hood")              # Reisemantel hinten
    body.box(3.4, 5.5, -4.6, 3.4, 4, 2.2, "stone")            # Pilgertasche
    body.box(4.6, 6, -5, 1, 1, 0.6, "orb")                    # Muschel auf der Tasche
    _engel_head(v, (0, -6, 0), (0.08, 0, 0), hair="short")
    # Rechte: haelt den Stab neben dem Koerper
    shoulder, elbow, grip = (-6.2, -4.5, 0), (-8.0, 1.5, -1.5), (-8.6, 2.8, -6.0)
    limb(v, "right_arm", shoulder, elbow, "robe")
    fore, n = limb(v, "right_forearm", elbow, grip, "robe")
    staff = fore.child(Part("staff", pivot=(0, n, 0), rot=upright(fore), style="staff"))
    staff.box(-0.75, -19, -0.75, 1.5, 40.2, 1.5)              # Schaft bis zum Boden
    staff.box(-1.6, -1.6, -1.6, 3.2, 3.2, 3.2, "stone")       # Faust
    staff.box(-1.1, -15, -1.1, 2.2, 1.2, 2.2, "orb")          # Ring
    top = staff.child(Part("staff_top", style="staff", broken=True))
    top.box(-2.0, -23.5, -2.0, 4, 4, 4, "orb")                # Kugel
    top.box(-3.2, -21.5, -0.5, 1.2, 2.5, 1, "staff").box(2.0, -21.5, -0.5, 1.2, 2.5, 1, "staff")   # Halter
    # Linke: segnend erhoben, Handflaeche nach vorn
    l_sh, l_el, l_hand = (6.2, -4.5, 0), (8.6, 0.5, -2.5), (7.4, -5.5, -5.5)
    limb(v, "left_arm", l_sh, l_el, "robe")
    lf, ln = limb(v, "left_forearm", l_el, l_hand, "robe")
    lf.box(-1.3, ln - 0.5, -0.7, 2.6, 4, 1.4, "stone")        # Hand, Finger nach oben
    _feather_wings(v, -3, 3, (0.1, 0.55, 0.18), "left")

def engel_posaune(v):
    """Variante 4: Posaunenengel (Gabriel), blaest eine lange Fanfare mit Fahne schraeg nach oben, Fluegel hoch."""
    body = v.child(Part("body", style="robe"))
    body.box(-5.5, 11, -3.5, 11, 13, 7)                       # Rock
    body.box(-6.5, 20.5, -4.5, 13, 3.5, 9)                    # Saum
    body.box(-6.5, 12, 3, 13, 12, 2.5)                        # wehende Schleppe
    body.box(-5, -5, -3, 10, 16, 6)                           # Oberkoerper
    body.box(-5.2, -1, -3.2, 10.4, 1.2, 6.4, "stone")         # Band unter der Brust
    body.box(-5.5, -5.5, -3.5, 11, 2.5, 7, "stone")           # Kragen
    head = _engel_head(v, (0, -5.5, 0), (-0.42, 0, 0), hair="curls")
    mouth = end_of(head, (0, -2.2, -4.2))
    tilt = -0.55                                               # Fanfare zeigt schraeg nach oben
    trumpet = v.child(Part("trumpet", pivot=mouth, rot=(tilt, 0, 0), style="blade"))
    trumpet.box(-0.5, -0.5, -2, 1, 1, 2)                      # Mundstueck
    trumpet.box(-0.65, -0.65, -17, 1.3, 1.3, 15)              # Rohr
    trumpet.box(-0.25, 0.65, -15, 0.5, 6.5, 7.5, "robe")      # Fahne
    bell = trumpet.child(Part("trumpet_bell", style="blade", broken=True))
    bell.box(-1.4, -1.4, -19, 2.8, 2.8, 2)
    bell.box(-2.3, -2.3, -20.5, 4.6, 4.6, 1.5)                # Schalltrichter
    d = rotm(tilt, 0, 0) @ np.array([0, 0, -1.0])             # Richtung des Rohrs (nach vorn oben)
    grip_r = tuple(np.array(mouth) + d * 5.5 + np.array([-0.2, 1.0, 0]))
    grip_l = tuple(np.array(mouth) + d * 10.5 + np.array([0.2, 1.0, 0]))
    for side, sx, grip, elbow in (("right", -1, grip_r, (-6.0, 1.0, -3.0)), ("left", 1, grip_l, (6.0, -0.5, -5.0))):
        limb(v, f"{side}_arm", (sx * 6.0, -4.5, 0), elbow, "robe")
        limb(v, f"{side}_forearm", elbow, grip, "robe")
    hands = v.child(Part("hands", style="stone"))
    for g in (grip_r, grip_l):
        hands.box(g[0] - 1.2, g[1] - 1.6, g[2] - 1.2, 2.4, 2.4, 2.4)
    _feather_wings(v, -5, 3, (0.05, 0.85, 0.28), "right")      # hoch erhoben

def engel_hellebarde(v):
    """Variante 5: Kriegerengel (Camael) in Ruestung, haelt eine Hellebarde mit Quaste aufrecht, Fluegel weit gespreizt."""
    body = v.child(Part("body", style="robe"))
    body.box(-5.5, 13, -3.5, 11, 11, 7)                       # Untergewand
    body.box(-6, 21, -4, 12, 3, 8)                            # Saum
    body.box(-6, 6.5, -4, 12, 7, 8, "strips")                 # Lederstreifen
    body.box(-5.5, -6, -3.5, 11, 12.5, 7, "armor")            # Kuerass
    body.box(-6, 5, -4, 12, 1.8, 8, "stone")                  # Guertel
    body.box(-8.5, -7.5, -4, 5, 3.5, 8, "armor").box(3.5, -7.5, -4, 5, 3.5, 8, "armor")   # Schulterstuecke
    body.box(-6, -6, 3.5, 12, 28, 1.8, "hood")                # Umhang
    head = _engel_head(v, (0, -6.5, 0), (0.0, 0, 0), hair="short")
    head.box(-4.6, -8.9, -4.6, 9.2, 1.2, 9.2, "armor")        # Stirnreif
    # Rechte: Hellebarde aufrecht neben dem Koerper
    shoulder, elbow, grip = (-7.0, -5.0, 0), (-9.0, 0.5, -1.0), (-9.6, 1.0, -5.5)
    limb(v, "right_arm", shoulder, elbow, "armor", thick=3.4)
    fore, n = limb(v, "right_forearm", elbow, grip, "armor", thick=3.2)
    hb = fore.child(Part("halberd", pivot=(0, n, 0), rot=upright(fore), style="staff"))
    hb.box(-0.8, -14, -0.8, 1.6, 37, 1.6)                     # Schaft bis zum Boden
    hb.box(-1.7, -1.7, -1.7, 3.4, 3.4, 3.4, "stone")          # Faust
    hb.box(-1.2, -13, -1.2, 2.4, 1, 2.4, "armor")             # Ring der Quaste
    hb.box(-1.0, -12, -1.0, 2.0, 5, 2.0, "tassel")            # Quaste
    head_hb = hb.child(Part("halberd_head", style="blade", broken=True))
    head_hb.box(-1.1, -17, -1.1, 2.2, 3, 2.2, "armor")        # Tuelle
    head_hb.box(-0.6, -26, -0.6, 1.2, 9, 1.2)                 # Stossspitze
    head_hb.box(-0.4, -23, -8.5, 0.8, 7, 7.5)                 # Axtblatt nach vorn
    head_hb.box(-0.4, -24, -9.2, 0.8, 9, 1.2)                 # Schneide
    head_hb.box(-0.4, -21.5, 1, 0.8, 1.6, 4)                  # Haken hinten
    head_hb.box(-0.4, -20.5, 4.2, 0.8, 2, 1)
    # Linke: Faust in die Huefte gestemmt
    l_sh, l_el, l_hand = (7.0, -5.0, 0), (10.0, 0.5, 1.5), (6.4, 4.0, -1.5)
    limb(v, "left_arm", l_sh, l_el, "armor", thick=3.4)
    lf, ln = limb(v, "left_forearm", l_el, l_hand, "armor", thick=3.2)
    lf.box(-1.5, ln - 0.8, -1.5, 3, 2.6, 3, "stone")          # Faust
    _feather_wings(v, -4, 3, (0.15, 1.05, 0.5), "left")

# ---------------------------------------------------------------------- Teufel
def teufel_dreizack(v):
    """Variante 3: Meeresdaemon (Focalor) mit Greifenfluegeln, stuetzt sich auf einen Dreizack, Tangbart, Hoerner nach hinten."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 2.7, 11, 0), rot=(0, 0, sx * 0.04), style="skin"))
        leg.box(-1.75, 0, -1.75, 3.5, 11, 3.5)
        leg.box(-2, 11, -3.5, 4, 2, 5, "hoof")
        leg.box(-2, 11.5, -4.6, 1, 1.5, 1.2, "claw").box(1, 11.5, -4.6, 1, 1.5, 1.2, "claw")
    cloth = v.child(Part("cloth", style="cloth"))
    cloth.box(-5, 8.5, -3.2, 10, 5, 6.4)
    cloth.box(-3.5, 13.5, -3.4, 3, 5, 1).box(1, 13.5, -3.4, 2.5, 7, 1).box(-2, 13.5, 2.4, 4, 6, 1)   # Fetzen
    tail = cloth.child(Part("tail", pivot=(0, 11, 3), rot=(1.15, 0, 0), style="skin"))
    tail.box(-0.75, 0, -0.75, 1.5, 1.5, 9)
    tail.box(-2.5, -0.25, 8, 5, 0.5, 3.5, "membrane")         # Flossenende
    body = v.child(Part("body", pivot=(0, 10, 0), rot=(0.08, 0, 0), style="skin"))
    body.box(-5, -15, -3, 10, 15, 6)
    body.box(-4.5, -12, -3.5, 9, 8, 1, "rib")                 # Schuppen der Brust
    body.box(-6.5, -16, -2.5, 3, 3, 5, "horn").box(3.5, -16, -2.5, 3, 3, 5, "horn")   # Schulterflossen
    head = body.child(Part("head", pivot=(0, -15, -0.5), rot=(0.12, 0, 0), style="face2"))
    head.box(-3.5, -7.5, -3.8, 7, 7.5, 6.6, "face2")
    head.box(-3, -1.5, -4.2, 6, 4.5, 2.5, "fur")              # Tangbart
    head.box(-2, 3, -3.9, 1.2, 2.5, 1, "fur").box(0.8, 3, -3.9, 1.2, 3.5, 1, "fur")
    for side, sx in (("right", -1), ("left", 1)):
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 2.5, -7, -0.5), rot=(0.95, 0, sx * 0.3), style="horn"))
        h1.box(-1, -4, -1, 2, 4, 2)
        h1.child(Part(f"{side}_horn2", pivot=(0, -3.5, 0), rot=(0.7, 0, 0), style="horn",
                      broken=(side == "left"))).box(-0.6, -4, -0.6, 1.2, 4, 1.2)
        fin = head.child(Part(f"{side}_ear", pivot=(sx * 3.5, -4.5, 0), rot=(0, sx * -0.5, 0), style="membrane"))
        fin.box(min(0, sx * 3.5), -1.5, -0.25, 3.5, 3, 0.5)
    # Rechte: Dreizack aufrecht
    arm = body.child(Part("right_arm", pivot=(-6, -13, 0), rot=(-0.35, 0, 0.12), style="skin"))
    arm.box(-1.75, -1, -1.75, 3.5, 10.5, 3.5)
    fore = arm.child(Part("right_forearm", pivot=(0, 9.5, 0), rot=(-0.85, 0, 0), style="skin"))
    fore.box(-1.5, 0, -1.5, 3, 8.5, 3)
    hand = fore.child(Part("right_hand", pivot=(0, 8.5, 0), style="skin"))
    hand.box(-2, -0.5, -2, 4, 3, 4)
    up = upright(body, arm, fore, hand)
    fork = hand.child(Part("trident", pivot=(0, 1, 0), rot=up, style="trident"))
    # Laenge bis zum Boden aus der Lage der Hand
    hy = chain_matrix(v, body, arm, fore, hand)[1, 3] + 1
    shaft_down = 24 - hy
    fork.box(-0.6, -18, -0.6, 1.2, 18 + shaft_down, 1.2)
    fork.box(-3.6, -19.2, -0.6, 7.2, 1.2, 1.2)               # Querstueck
    fork.box(-0.6, -25, -0.6, 1.2, 6, 1.2)                    # mittlere Zinke
    fork.box(-3.6, -23.5, -0.6, 1.2, 4.5, 1.2)                # linke Zinke
    fork.box(-1.1, -26, -1.1, 2.2, 1.2, 2.2, "hornr")         # Widerhaken mitte
    prong = fork.child(Part("trident_prong", style="trident", broken=True))
    prong.box(2.4, -23.5, -0.6, 1.2, 4.5, 1.2)                # rechte Zinke (bricht ab)
    larm = body.child(Part("left_arm", pivot=(6, -13, 0), rot=(-0.25, 0, -0.15), style="skin"))
    larm.box(-1.75, -1, -1.75, 3.5, 10.5, 3.5)
    lfore = larm.child(Part("left_forearm", pivot=(0, 9.5, 0), rot=(-0.45, 0, 0.05), style="skin"))
    lfore.box(-1.5, 0, -1.5, 3, 8.5, 3)
    lhand = lfore.child(Part("left_hand", pivot=(0, 8.5, 0), rot=(0.3, 0, 0), style="skin"))
    lhand.box(-2, 0, -2, 4, 2, 4)
    for fx in (-1.6, -0.25, 1.1):
        lhand.box(fx, 1.5, -2.2, 1, 3.5, 1, "claw")
    _feather_wings(v, -3, 3.5, (0.15, 0.75, 0.32), "left", style="feather")

def teufel_keule(v):
    """Variante 4: Stierdaemon (Morax), gross und fett, klobige Beine, schwere beschlagene Eisenkeule in der Rechten."""
    for side, sx in (("right", -1), ("left", 1)):
        leg = v.child(Part(f"{side}_leg", pivot=(sx * 4, 10, 0), rot=(0, 0, sx * 0.05), style="fur"))
        leg.box(-3, 0, -3, 6, 7, 6)
        shin = leg.child(Part(f"{side}_shin", pivot=(0, 6.5, 0), style="fur"))
        shin.box(-2.5, 0, -2.5, 5, 6, 5)
        shin.box(-2.9, 6, -3.4, 5.8, 1.5, 6.6, "hoof")
    pelvis = v.child(Part("pelvis", style="cloth"))
    pelvis.box(-7, 6, -4.5, 14, 6, 9)
    pelvis.box(-7.3, 6, -4.8, 14.6, 1.5, 9.6, "iron")         # Guertel
    for fx in (-5, -1.5, 2):
        pelvis.box(fx, 7.5, -4.9, 3, 6, 0.8, "cloth")          # Lendenschurz
    tail = pelvis.child(Part("tail", pivot=(0, 8, 4.5), rot=(0.55, 0, 0), style="fur"))
    tail.box(-0.6, 0, -0.6, 1.2, 9, 1.2)
    tail.box(-1.3, 8.5, -1.3, 2.6, 3, 2.6, "fur")             # Quaste
    body = v.child(Part("body", pivot=(0, 8, 0), rot=(0.1, 0, 0), style="skin"))
    body.box(-7.5, -9, -6, 15, 10, 11)                        # Bauch
    body.box(-6, -7, -6.6, 12, 7.5, 1, "rib")                 # Bauchwulst
    body.box(-8.5, -19, -4.5, 17, 10.5, 9)                    # Brustkorb
    body.box(-8.5, -21, -2, 17, 5, 7, "fur")                  # Stiernacken
    head = body.child(Part("head", pivot=(0, -18.5, -4), rot=(0.22, 0, 0), style="goat"))
    head.box(-4.5, -6, -6, 9, 8, 8, "goat")
    head.box(-3.5, -2, -9.5, 7, 5, 3.5, "snout")              # Maul
    head.box(-1.4, 2.6, -9.9, 2.8, 2.2, 0.8, "iron")          # Nasenring
    for side, sx in (("right", -1), ("left", 1)):
        ear = head.child(Part(f"{side}_ear", pivot=(sx * 4.5, -3.5, -2), rot=(0, 0, sx * 0.4), style="fur"))
        ear.box(min(0, sx * 3), -0.75, -1, 3, 1.5, 2)
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 4, -5, -2.5), rot=(0.2, 0, sx * 1.45), style="horn"))
        h1.box(-1.5, -5, -1.5, 3, 5, 3)
        h1.child(Part(f"{side}_horn2", pivot=(0, -4.5, 0), rot=(-0.55, 0, -sx * 1.05), style="horn",
                      broken=(side == "left"))).box(-1, -4.5, -1, 2, 4.5, 2)
    # Arme: dick, rechts mit Keule
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 9.5, -17, 0), rot=(-0.1, 0, -sx * 0.22), style="skin"))
        arm.box(-2.6, -1, -2.6, 5.2, 10, 5.2)
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 9, 0), rot=(-0.35 if sx < 0 else -0.15, 0, sx * 0.08), style="skin"))
        fore.box(-2.25, 0, -2.25, 4.5, 8.5, 4.5)
        fore.box(-2.6, 3, -2.6, 5.2, 1.5, 5.2, "iron")         # Armband
        hand = fore.child(Part(f"{side}_hand", pivot=(0, 8.5, 0), style="skin"))
        hand.box(-2.5, -0.5, -2.5, 5, 4, 5)
        if sx < 0:
            club = hand.child(Part("club", pivot=(0, 1.5, 0), rot=upright(body, arm, fore, hand), style="club"))
            reach = min(15.5, 24 - (chain_matrix(v, body, arm, fore, hand)[1, 3] + 1.5) - 1.0)   # haengt knapp ueber dem Boden
            top = reach - 13
            club.box(-1.4, -3.5, -1.4, 2.8, top + 3.5, 2.8)     # Griff
            club.box(-1.8, -4.5, -1.8, 3.6, 1.2, 3.6, "iron")   # Knauf
            chead = club.child(Part("club_head", style="iron"))
            chead.box(-2.4, top, -2.4, 4.8, 2, 4.8)             # Hals
            chead.box(-3.6, top + 2, -3.6, 7.2, 10, 7.2)        # schwerer Kopf, fast so breit wie das Bein
            chead.box(-2.8, top + 12, -2.8, 5.6, 1, 5.6)
            chead.box(-3.9, top + 2.5, -3.9, 7.8, 1, 7.8, "stud")    # Eisenbaender
            chead.box(-3.9, top + 10.5, -3.9, 7.8, 1, 7.8, "stud")
            for (sx2, sz2) in ((-4.8, -0.6), (3.6, -0.6), (-0.6, -4.8), (-0.6, 3.6)):
                for yy in (top + 4.5, top + 8):
                    chead.box(sx2, yy, sz2, 1.2, 1.6, 1.2, "stud")  # Dornen
            chead.child(Part("club_spike", style="stud", broken=True)).box(-1, top + 13, -1, 2, 1, 2)
        else:
            for fx in (-1.8, -0.4, 1.0):
                hand.box(fx, 3, -2.7, 1, 2, 1, "claw")

def teufel_trank(v):
    """Variante 5: kleiner Kraehendaemon (Malphas) mit Fledermausfluegeln, Schnabel und Trankguertel, eine Flasche wurfbereit."""
    for side, sx in (("right", -1), ("left", 1)):
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 2.5, 12, 1), rot=(-0.45, 0, -sx * 0.05), style="skin"))
        thigh.box(-1.75, 0, -1.75, 3.5, 6, 3.5)
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 5.5, 0), rot=(0.95, 0, 0), style="skin"))
        shin.box(-1, 0, -1, 2, 6.5, 2)
        foot = shin.child(Part(f"{side}_foot", pivot=(0, 6, 0), rot=(-0.5, 0, 0), style="claw"))
        foot.box(-1.6, -0.3, -2.5, 3.2, 1.2, 3.5)
        for fx in (-1.6, -0.5, 0.6):
            foot.box(fx, 0, -4, 1, 0.9, 2)
    pelvis = v.child(Part("pelvis", style="skin"))
    pelvis.box(-4, 7.5, -3, 8, 6, 6)
    pelvis.box(-4.5, 9, -3.5, 9, 1.5, 7, "cloth")             # Trankguertel
    for fx in (-3.4, -1.1, 1.2):
        pelvis.box(fx, 10.5, -4.7, 1.9, 2.8, 1.9, "potion")   # Flaschen am Guertel
        pelvis.box(fx + 0.5, 9.6, -4.3, 0.9, 0.9, 0.9, "potion")
    pelvis.box(3.5, 10, -1.5, 1.8, 3, 3, "cloth")             # Beutel
    tail = pelvis.child(Part("tail", pivot=(0, 12, 3), rot=(1.2, 0.2, 0), style="skin"))
    tail.box(-0.5, 0, -0.5, 1, 1, 8)
    tail.box(-1.5, -0.5, 7.5, 3, 2, 2.5, "horn")
    body = v.child(Part("body", pivot=(0, 9.5, 1), rot=(0.38, 0, 0), style="skin"))
    body.box(-4.5, -11, -3, 9, 11, 6)
    body.box(-5, -12, -1.5, 10, 4, 5.5, "feather")            # Federkragen
    body.box(-3.5, -8, -3.5, 7, 6, 1, "rib")
    head = body.child(Part("head", pivot=(0, -11, -1.5), rot=(-0.35, 0, 0), style="gface"))
    head.box(-3.5, -7, -4, 7, 7, 7, "gface")
    head.box(-1.25, -4.2, -8.2, 2.5, 2.4, 4.2, "horn")        # Schnabel
    head.box(-1, -1.9, -7, 2, 1, 3, "horn")                   # Unterschnabel
    head.box(-1, -9.5, -0.5, 2, 3, 4.5, "feather")            # Federschopf
    for side, sx in (("right", -1), ("left", 1)):
        h = head.child(Part(f"{side}_horn1", pivot=(sx * 2.4, -6.5, -1.5), rot=(-0.3, 0, sx * 0.45), style="horn"))
        h.box(-0.6, -2.5, -0.6, 1.2, 2.5, 1.2)
    # Rechte: Flasche wurfbereit ueber der Schulter
    arm = body.child(Part("right_arm", pivot=(-5, -9.5, 0), rot=(-3.6, 0, -0.35), style="skin"))  # nach oben und aussen
    arm.box(-1.25, -0.5, -1.25, 2.5, 6.5, 2.5)
    fore = arm.child(Part("right_forearm", pivot=(0, 6, 0), rot=(0.4, 0, 0), style="skin"))   # leicht geknickt
    fore.box(-1.1, 0, -1.1, 2.2, 5.5, 2.2)
    hand = fore.child(Part("right_hand", pivot=(0, 5.5, 0), style="skin"))
    hand.box(-1.5, 0, -1.5, 3, 1.5, 3)
    flask = hand.child(Part("flask", pivot=(0, 1.5, 0), rot=upright(body, arm, fore, hand), style="potion", broken=True))
    flask.box(-1.25, -3.5, -1.25, 2.5, 3.5, 2.5)
    flask.box(-0.5, -4.6, -0.5, 1, 1.1, 1)
    larm = body.child(Part("left_arm", pivot=(5, -9.5, 0), rot=(-0.5, 0, -0.2), style="skin"))
    larm.box(-1.25, -0.5, -1.25, 2.5, 6.5, 2.5)
    lhand = larm.child(Part("left_hand", pivot=(0, 6, 0), rot=(0.4, 0, 0), style="skin"))
    lhand.box(-1.5, 0, -1.5, 3, 1.5, 3)
    for fx in (-1.3, -0.25, 0.8):
        lhand.box(fx, 1, -1.8, 0.6, 2.5, 0.6, "claw")
    for side, sx in (("right", -1), ("left", 1)):
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 3, -9, 2.5), rot=(-0.3, sx * 0.55, sx * 0.55), style="horn"))
        wing.box(-1, -12, -1, 2, 13, 2)                       # Fluegelknochen
        wing.box(-0.5, -11, 1, 1, 15, 6, "membrane")
        wing.box(-1, -13, 0, 2, 2, 12)                        # oberer Strahl
        outer = wing.child(Part(f"{side}_wing_outer", style="membrane", broken=(side == "right")))
        outer.box(-0.5, -11, 7, 1, 12, 5)
        outer.box(-0.5, -11, 12, 1, 7, 2)
        outer.box(-1, -14, 11, 2, 2, 2, "horn")              # Kralle

# ====================================================================== MICHAEL (Roadmap MB2, 0.25)
def michael(v):
    """Michael, Engelsritter: Mini-Boss im Kloster. Steinerner Ritter in Plattenruestung mit Lockenkopf und Stirnreif,
    grosse Federfluegel, Umhang, Langschwert in der Rechten, Dreieckschild mit Kreuz an der Linken. Eigene Beine
    (er laeuft). Rund 3,3 Bloecke bis zum Scheitel, mit Fluegeln knapp 4.
    Grundhaltung = Kampfhaltung "bereit": Schwert aufrecht vor der rechten Huefte, Schild vor dem Leib."""
    # ---- Beine: Oberschenkel mit Kniebuckel, Unterschenkel mit Beinschiene und Eisenschuh
    for side, sx in (("right", -1), ("left", 1)):
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 3, -1, 0), rot=(0, 0, -sx * 0.03), style="armor"))
        thigh.box(-2.4, 0, -2.4, 4.8, 12.5, 4.8)
        thigh.box(-2.7, 10.5, -3.0, 5.4, 2.6, 3.6, "stone")      # Kniebuckel
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 12.5, 0), style="armor"))
        shin.box(-2.1, 0, -2.1, 4.2, 10.5, 4.2)
        shin.box(-2.4, 2, -2.6, 4.8, 6, 1, "stone")              # Schienbeinplatte
        shin.box(-2.3, 10, -4.6, 4.6, 2.5, 6.8, "stone")         # Eisenschuh (Unterkante = Boden)
    # ---- Becken mit Panzerrock (Lamellen) und Waffenrock vorn
    pelvis = v.child(Part("pelvis", style="armor"))
    pelvis.box(-5.6, -4, -3.6, 11.2, 4.5, 7.2)
    pelvis.box(-6.2, 0, -3.9, 12.4, 3.4, 7.8, "strips")          # Lamellen ueber den Hueften
    pelvis.box(-6.4, -4.2, -4.0, 12.8, 1.4, 8.0, "stone")         # Schwertguertel
    pelvis.box(-2.6, 0.5, -4.4, 5.2, 10, 0.8, "cloth")           # Waffenrock vorn
    pelvis.box(-2.6, 0.5, 3.6, 5.2, 9, 0.8, "cloth")             # ... und hinten
    # ---- Rumpf (Drehpunkt in der Taille)
    body = v.child(Part("body", pivot=(0, -4, 0), style="armor"))
    body.box(-5.4, -3.5, -3.4, 10.8, 4, 6.8)                     # Taille
    body.box(-6.6, -14.5, -4.0, 13.2, 11.2, 8.0)                 # Brustpanzer
    body.box(-0.8, -13.2, -4.6, 1.6, 8.5, 0.7, "stone")          # Kreuz auf der Brust
    body.box(-3.2, -11.2, -4.6, 6.4, 1.6, 0.7, "stone")
    body.box(-4.5, -15.6, -3.6, 9, 1.6, 7.2, "stone")            # Halsberge
    cape = body.child(Part("cape", pivot=(0, -14.5, 4.0), rot=(0.05, 0, 0), style="cloth"))
    cape.box(-6.4, 0, 0, 12.8, 31, 1.5)
    # ---- Kopf: Locken, Stirnreif, ernster Blick
    head = body.child(Part("head", pivot=(0, -15.5, 0), rot=(0.05, 0, 0), style="stone"))
    head.box(-4.5, -9.5, -4.5, 9, 9, 9, "face")
    head.box(-5, -10.4, -5, 10, 3.2, 10, "curls")                # Lockenkopf
    head.box(-5, -8, 1.6, 10, 7.5, 3.9, "curls")
    head.box(-5.2, -8, -3.2, 1, 5, 4.8, "curls").box(4.2, -8, -3.2, 1, 5, 4.8, "curls")
    head.box(-5.3, -8.6, -5.3, 10.6, 1.1, 10.6, "armor")         # Stirnreif
    head.box(-0.7, -9.8, -5.6, 1.4, 1.6, 0.6, "blade")           # Stein im Reif
    head.box(-2, -1, -2, 4, 2, 4, "stone")                       # Hals
    # ---- Arme: Oberarm mit Schulterplatte, Unterarm mit Panzerhandschuh
    def arm(side, sx, rot_up, rot_fore):
        a = body.child(Part(f"{side}_arm", pivot=(sx * 8.2, -12.5, 0), rot=rot_up, style="armor"))
        a.box(-2, -1.2, -2, 4, 9.2, 4)
        a.box(-3.3, -2.8, -3.2, 6.6, 4.6, 6.4, "stone")          # Schulterplatte
        f = a.child(Part(f"{side}_forearm", pivot=(0, 8, 0), rot=rot_fore, style="armor"))
        f.box(-1.9, 0, -1.9, 3.8, 6.5, 3.8)
        f.box(-2.3, 1.5, -2.3, 4.6, 2.2, 4.6, "stone")           # Stulpe
        f.box(-2.1, 6.5, -2.1, 4.2, 3.2, 4.2, "stone")           # Faust
        return a, f
    r_arm, r_fore = arm("right", -1, (-0.15, 0, 0.12), (-1.3, 0, 0))
    l_arm, l_fore = arm("left", 1, (-0.1, 0, -0.1), (-1.35, 0.55, 0))
    # ---- Schwert in der Rechten: aufrecht, Spitze leicht nach vorn
    sw_rot = euler_of(chain_matrix(body, r_arm, r_fore)[:3, :3].T @ rotm(0.25, 0, 0))
    sword = r_fore.child(Part("sword", pivot=(0, 8.1, 0), rot=sw_rot, style="blade"))
    sword.box(-0.8, -1.5, -0.8, 1.6, 4.5, 1.6, "strips")         # Griff (durch die Faust)
    sword.box(-1.2, 2.8, -1.2, 2.4, 1.8, 2.4, "stone")           # Knauf
    sword.box(-4.6, -3.0, -1.0, 9.2, 1.5, 2.0, "stone")          # Parierstange
    sword.box(-1.5, -22, -0.5, 3, 19, 1)                         # Klinge
    sword.box(-1, -24, -0.5, 2, 2, 1)                            # Spitze
    sword.box(-0.5, -25, -0.5, 1, 1, 1)
    # ---- Schild an der Linken: Dreieckschild, Kreuz, steht senkrecht vor dem Leib
    sh_rot = euler_of(chain_matrix(body, l_arm, l_fore)[:3, :3].T @ rotm(0, -0.35, 0))
    shield = l_fore.child(Part("shield", pivot=(0, 4.5, 0), rot=sh_rot, style="shield"))
    shield.box(-5.5, -8, -3.6, 11, 11, 1.4)                      # Schildflaeche
    shield.box(-4.5, 3, -3.6, 9, 2.5, 1.4).box(-3.3, 5.5, -3.6, 6.6, 2.2, 1.4).box(-1.8, 7.7, -3.6, 3.6, 1.8, 1.4)
    shield.box(-5.9, -8.4, -3.8, 11.8, 0.9, 1.8, "stone")        # Oberkante
    shield.box(-0.9, -6.5, -4.3, 1.8, 13, 0.8, "blade")          # Kreuz
    shield.box(-4.2, -3.6, -4.3, 8.4, 1.8, 0.8, "blade")
    shield.box(-1.6, -2.2, -2.2, 3.2, 3.2, 1.4, "strips")        # Riemen am Arm
    # ---- Fluegel: Bug als Bogen nach oben aussen, darunter gestufte Schwungfedern (aussen am laengsten).
    # Lokal: z = Spannweite (vom Ruecken nach aussen), y = Hoehe, x = Dicke. Die Drehung um die Hochachse spreizt sie.
    for side, sx in (("right", -1), ("left", 1)):
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 3, -12, 4), rot=(0.1, sx * 1.05, sx * 0.32), style="feathers"))
        wing.box(-1.4, -9, -1, 2.8, 5, 8, "stone")               # Bug am Ruecken
        wing.box(-1.2, -15, 6, 2.4, 4, 9, "stone")               # Bug, steigt nach aussen
        wing.box(-1.0, -19.5, 14, 2.0, 4.5, 8, "stone")          # Handschwinge oben
        wing.box(-1.0, -21.5, 20, 2.0, 3, 3, "stone")            # Spitze des Bugs
        x = (-0.5, 0.0, -0.5, 0.0, -0.5, 0.0, -0.5, 0.0)        # leicht versetzt, damit die Federn sich abheben
        rows = [(0, 3.5, -5, 2), (3, 3.5, -7, 5), (6, 3.5, -11, 8), (9, 3.5, -12, 11), (12, 3.5, -15, 14),
                (15, 3.5, -16, 17), (18, 3, -18, 20), (20.5, 2.5, -19, 22)]      # (z, Breite, oben, unten)
        for k, (z, w, top, bot) in enumerate(rows):
            wing.box(-0.8 + x[k], top, z, 1.6, bot - top, w)

# ====================================================================== BEHEMOTH (Roadmap MB5, Phase 5 Schritt 5)
def behemoth(v):
    """Behemoth, Teufelsdrache: Mini-Boss im Nether-Kloster. Fetter, aufrechter Drache aus Schwarzstein mit Glutadern:
    kurze, stämmige Beine (der Rumpf macht den Großteil der Figur aus), birnenförmiger Leib (unten am breitesten, 0.38.1) mit Bauchplatten,
    Buckel mit Rückendornen, Drachenkopf mit Schnauze, beweglichem Unterkiefer und geschwungenen Hörnern, kleine Hautflügel, dicker
    Schwanz. Große Axt (Eisen, Goldrand) in der rechten Klaue, einhändig geschwungen (0.38.1). Rund 4 Blöcke bis zu den Hornspitzen (Entscheidung 30.10.2026).
    Grundhaltung = "bereit": leicht vorgebeugt, Axt schräg vor dem Leib."""
    # ---- Beine: kurz und dick (Hüfte bei y 8, eine Blocklänge bis zum Boden), breite Krallenfüße
    for side, sx in (("right", -1), ("left", 1)):
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 6.5, 8, 0), rot=(0, 0, -sx * 0.06), style="scale"))
        thigh.box(-4.2, -1, -4.2, 8.4, 9, 8.4)
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 7.5, 0), style="scale"))
        shin.box(-3.2, 0, -3.2, 6.4, 6.5, 6.4)
        shin.box(-3.6, 6, -6.2, 7.2, 2.5, 8.6, "stone")            # Fuß (Unterkante = Boden)
        for fx in (-3.3, -0.6, 2.1):
            shin.box(fx, 6.6, -8.2, 1.2, 1.9, 2.2, "claw")         # Zehenkrallen
        shin.box(-0.6, 6.8, 2.2, 1.2, 1.7, 1.6, "claw")            # Sporn hinten
    # ---- Becken mit Hängebauch und Schwanz
    pelvis = v.child(Part("pelvis", style="scale"))
    pelvis.box(-12.5, -1, -9, 25, 10, 16.5)                       # breite Hüften (Birnenform)
    pelvis.box(-9.5, -1, -11, 19, 8.5, 2.2, "belly")              # Bauchplatten unten
    tail = pelvis.child(Part("tail", pivot=(0, 4.5, 7), rot=(-0.45, 0, 0), style="scale"))
    tail.box(-3.8, -3.8, 0, 7.6, 7.6, 10.5)
    tail.box(-0.8, -5.4, 1.5, 1.6, 1.8, 2.2, "horn").box(-0.8, -5.2, 6, 1.6, 1.6, 2, "horn")
    tail2 = tail.child(Part("tail_mid", pivot=(0, 0, 10), rot=(-0.3, 0, 0), style="scale"))
    tail2.box(-2.7, -2.7, 0, 5.4, 5.4, 9.5)
    tail2.box(-0.6, -4, 2, 1.2, 1.5, 1.8, "horn").box(-0.6, -3.8, 6, 1.2, 1.3, 1.6, "horn")
    tail3 = tail2.child(Part("tail_end", pivot=(0, 0, 9), rot=(0.45, 0.25, 0), style="scale"))
    tail3.box(-1.7, -1.7, 0, 3.4, 3.4, 8)
    tail3.box(-2.4, -1.2, 6.5, 4.8, 2.4, 3.5, "hornr")             # Keule aus Horn am Schwanzende
    # ---- Rumpf: birnenförmig, unten am breitesten, Buckel, Rückendornen (Drehpunkt in der Taille, vorgebeugt)
    body = v.child(Part("body", pivot=(0, 0, 0), rot=(0.16, 0, 0), style="scale"))
    body.box(-13, -11, -10.5, 26, 12, 18.5)                        # Wanst: breitester Teil (Birnenform)
    body.box(-10.5, -18, -8.5, 21, 8, 15)                          # Übergang
    body.box(-8.5, -23, -7, 17, 6, 13)                             # schmaler Brustkorb
    body.box(-9.5, -10, -12, 19, 10, 1.6, "belly")                # Bauchplatten am Wanst
    body.box(-7, -18, -9.8, 14, 8, 1.4, "belly")                  # Bauchplatten an der Brust
    body.box(-8.5, -25, -5, 17, 3, 10, "stone")                   # Buckel / Schultern
    for i in range(5):                                             # Rückendornen
        body.box(-1, -24 + i * 4.5, 6.5 - (i * 0.2), 2, 2.2, 3.2 - i * 0.35, "horn")
    body.box(-5.5, -27, -11, 11, 8, 8.5, "scale")                 # dicker Hals nach vorn und oben
    # ---- Kopf: Drachenschädel mit Brauenwulst, Schnauze, beweglichem Kiefer und Hörnern
    head = body.child(Part("head", pivot=(0, -25, -9.5), rot=(-0.22, 0, 0), style="scale"))
    head.box(-5.5, -9, -7.5, 11, 10, 9.5, "dface")                 # Schädel (Augen vorn, Zeile 2)
    head.box(-6, -9.6, -8.3, 12, 1.7, 1.8, "brow")                # Brauenwulst über den Augen
    head.box(-3.9, -4.6, -16.5, 7.8, 4.8, 9.2, "snout")            # Schnauze
    head.box(-4.2, -5.1, -13.5, 8.4, 1.2, 3.5, "brow")            # Nasenrücken
    head.box(-5.9, -3, -6.5, 1.2, 3.6, 4, "horn").box(4.7, -3, -6.5, 1.2, 3.6, 4, "horn")   # Wangendornen
    for fx in (-3.3, 2.5):
        head.box(fx, 0.2, -16, 0.8, 1.6, 0.8, "fang")              # obere Fangzähne
    jaw = head.child(Part("jaw", pivot=(0, 0.3, -6.5), style="jaw"))
    jaw.box(-3.7, 0, -9.6, 7.4, 2.8, 10)
    for fx in (-2.8, 2.0):
        jaw.box(fx, -1.2, -9.2, 0.8, 1.3, 0.8, "fang")             # untere Fangzähne
    for side, sx in (("right", -1), ("left", 1)):
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 4, -8.5, -2), rot=(-0.75, 0, sx * 0.55), style="horn"))
        h1.box(-2, -6, -2, 4, 6.5, 4)
        h2 = h1.child(Part(f"{side}_horn2", pivot=(0, -5.5, 0), rot=(-0.55, 0, -sx * 0.2), style="horn"))
        h2.box(-1.5, -5.5, -1.5, 3, 6, 3)
        h3 = h2.child(Part(f"{side}_horn3", pivot=(0, -5, 0), rot=(-0.5, 0, -sx * 0.25), style="hornr"))
        h3.box(-1, -4.5, -1, 2, 5, 2)
    # ---- Arme: dicke Oberarme mit Dornen, Unterarme, Klauen
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 11, -21, -1), rot=(-0.35, 0, -sx * 0.18), style="scale"))
        arm.box(-3.6, -2, -3.6, 7.2, 13, 7.2)
        arm.box(-4.6, -4, -4.4, 9.2, 4.6, 8.8, "stone")           # Schulterpanzer
        arm.box(sx * 1.2 - 0.9, -6.2, -1, 1.8, 2.6, 1.8, "horn")    # Schulterdorn
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 10.5, 0), rot=(-0.9, 0, 0), style="scale"))
        fore.box(-3.1, 0, -3.1, 6.2, 9.8, 6.2)
        fore.box(sx * 2.6 - 0.6, 1.5, 1.4, 1.2, 3, 1.6, "horn")      # Ellbogendorn
        fore.box(-3.5, 9.4, -3.5, 7, 4.2, 7, "stone")             # Klaue (Faust)
        for fx in (-3.2, -1.1, 1.0):
            fore.box(fx, 12.8, -3.9, 1.2, 1.8, 1.4, "claw")
    # ---- Axt in der Rechten (Drehpunkt in der Faust); in der Grundhaltung schräg nach oben vorn
    r_arm = next(c for c in body.children if c.name == "right_arm")
    r_fore = r_arm.children[0]
    ax_rot = euler_of(chain_matrix(body, r_arm, r_fore)[:3, :3].T @ rotm(0.35, 0, -0.55))
    axe = r_fore.child(Part("axe", pivot=(0, 11.5, 0), rot=ax_rot, style="haft"))
    axe.box(-1, -26, -1, 2, 36, 2)                                 # Stiel
    axe.box(-1.3, -2.2, -1.3, 2.6, 4.4, 2.6, "strips")            # Griffwicklung (rechte Klaue)
    axe.box(-1.6, 10, -1.6, 3.2, 2.2, 3.2, "iron")                # Knauf
    axe.box(-1.9, -26, -1.9, 3.8, 6.5, 3.8, "iron")               # Tülle
    axe.box(-0.9, -28, -11.5, 1.8, 10, 9.8, "axe")                # Blatt
    axe.box(-0.9, -19, -11.5, 1.8, 3.5, 4.5, "axe")               # Bart nach unten
    axe.box(-1.1, -28.6, -12.8, 2.2, 13.6, 1.4, "gold")           # Schneide mit Goldrand
    axe.box(-0.8, -24.5, 1.8, 1.6, 2.6, 5.5, "iron")              # Dorn hinten
    axe.box(-0.5, -24, 7.2, 1, 1.6, 2, "iron")
    axe.box(-0.8, -30, -0.8, 1.6, 4.2, 1.6, "iron")               # Spitze oben
    # ---- Kleine Hautflügel am Buckel (fett, kaum flugfähig)
    for side, sx in (("right", -1), ("left", 1)):
        wing = body.child(Part(f"{side}_wing", pivot=(sx * 5, -21, 5), rot=(0.25, sx * 0.85, sx * 0.4), style="horn"))
        wing.box(-1.2, -11, -1.2, 2.4, 12, 2.4)                    # Flügelknochen
        wing.box(-1, -12, 0, 2, 2, 13)                             # oberer Strahl
        wing.box(-0.4, -10, 1, 0.8, 13, 4.5, "membrane")
        wing.box(-0.4, -10, 5.5, 0.8, 10, 4, "membrane")
        wing.box(-0.4, -10, 9.5, 0.8, 6, 3, "membrane")
        wing.box(-0.7, -12.5, 12, 1.4, 2.4, 1.4, "hornr")          # Kralle an der Spitze

# ====================================================================== SATAN, der Riese (SH11, 0.51)
def _seg(parent, pm, name, a, b, thick, style, over=0.6):
    """Glied von a nach b (Punkte im Bezugsraum von pm) als Kind von parent. pm: Matrix des Elternteils im Bezugsraum.
    Gibt das Teil und seine Matrix im Bezugsraum zurueck."""
    rot, n = solve_forearm(a, b)
    rl = euler_of(pm[:3, :3].T @ rotm(*rot))
    pl = tuple(float(c) for c in (np.linalg.inv(pm) @ np.array([*a, 1.0]))[:3])
    p = parent.child(Part(name, pivot=pl, rot=rl, style=style))
    p.box(-thick / 2, -over, -thick / 2, thick, n + 2 * over, thick)
    p.length = n
    return p, pm @ _m(p)

def _world_boxes(v, parts=None):
    """Alle Quaderecken im Raum der Variante: {teilname: [punkte]}."""
    out = {}
    def walk(p, m):
        mm = m @ _m(p)
        if parts is None or p.name in parts:
            pts = []
            for b in p.boxes:
                (x, y, z), (w, h, d) = b["o"], b["s"]
                for cx in (x, x + w):
                    for cy in (y, y + h):
                        for cz in (z, z + d):
                            pts.append((mm @ np.array([cx, cy, cz, 1.0]))[:3])
            out[p.name] = pts
        for c in p.children: walk(c, mm)
    for c in v.children: walk(c, np.eye(4))
    return out

def satan_riese(v):
    """Satan, Herrscher der Unterwelt (SH11, Entscheidungen 18.11.2026): Riese von gut 7,5 Bloecken bis zu den Hornspitzen.
    Unterkoerper eines Ziegenbocks (braunes Fell, Bockbeine mit Fersengelenk nach hinten, grosse gespaltene Hufe),
    Oberkoerper grau, kraeftig und lang wie bei einem Zyklopen. Kopf mit Oger-Maul: vorstehender Unterkiefer (Unterbiss),
    grosse Hauer, drei feuerrote Augen (das dritte auf der Stirn), lange, weit ausladende Hoerner wie beim Watussi-Rind.
    Fluegel nur aus schwarzen Knochen ohne Haut. Goldene Armreife, goldene Schellen mit Ketten an den Handgelenken,
    Menschenschaedel auf den Schultern. Waffe: grosse Flanschkeule (knapp 4 Bloecke) aus dunklem Eisen mit Feuerzier und
    rot gluehenden Rissen. Grundhaltung "bereit": aufrecht, leicht vorgebeugt, Keule in der Rechten, Kopf am Boden."""
    HIP = -22.0
    # ---- Bockbeine: Oberschenkel nach vorn, Schienbein nach hinten, Fessel wieder nach vorn, Huf flach
    for side, sx in (("right", -1), ("left", 1)):
        thigh = v.child(Part(f"{side}_leg", pivot=(sx * 7.5, HIP, 1), rot=(-0.5, 0, -sx * 0.06), style="fur"))
        thigh.box(-5.5, -3, -6, 11, 22, 12)                          # Keule (Oberschenkel), zottig
        thigh.box(-4.5, 6, 6, 9, 11, 1.4, "furd")                     # Zotteln hinten
        thigh.box(5.0 if sx > 0 else -6.4, 2, -4, 1.4, 12, 8, "furd")   # Zotteln aussen
        shin = thigh.child(Part(f"{side}_shin", pivot=(0, 18, 0), rot=(1.15, 0, 0), style="fur"))
        shin.box(-3.75, -1, -3.75, 7.5, 19, 7.5)
        shin.box(-3, 1, -4.6, 6, 9, 1, "furd")                        # Fellstraehnen vorn
        hock = shin.child(Part(f"{side}_hock", pivot=(0, 17, 0), rot=(-0.8, 0, 0), style="fur"))
        hock.box(-2.75, -1, -2.75, 5.5, 15, 5.5)
        hock.box(-4, 9, -4, 8, 5.5, 8, "furd")                        # Fesselbehang ueber dem Huf
        hock.box(-2.6, 10.5, 3.6, 1.6, 2.5, 2, "hoof").box(1.0, 10.5, 3.6, 1.6, 2.5, 2, "hoof")   # Afterklauen
        hoof = hock.child(Part(f"{side}_hoof", pivot=(0, 13.5, 0), rot=(0.15, 0, 0), style="hoof"))
        hoof.box(-5.2, -0.5, -7.5, 4.9, 5.5, 10.5)                    # gespaltener Huf: zwei Klauen
        hoof.box(0.3, -0.5, -7.5, 4.9, 5.5, 10.5)
        hoof.box(-4.6, -1.3, -6, 9.2, 1.2, 8.5, "hoof")               # Kronrand
    # ---- Becken im Fell, zottiger Kranz an der Taille (Uebergang braun/grau), kurzer Bockschwanz
    pelvis = v.child(Part("pelvis", style="fur"))
    pelvis.box(-12, HIP - 8, -7.5, 24, 12, 15)
    pelvis.box(-13, HIP - 10.5, -8.5, 26, 4.5, 17, "furd")            # Fellkranz
    pelvis.box(-7, HIP + 2, -8.3, 14, 7, 1.2, "furd")                 # Zotteln vorn
    pelvis.box(-8, HIP + 1, 7.3, 16, 6, 1.2, "furd")                  # Zotteln hinten
    tail = pelvis.child(Part("tail", pivot=(0, HIP - 6, 7.5), rot=(-0.7, 0, 0), style="furd"))
    tail.box(-1.6, -1, -0.5, 3.2, 3, 6)
    # ---- Rumpf: lang und kraeftig (Zyklop), grau; Drehpunkt in der Taille, leicht vorgebeugt
    W = HIP - 7
    body = v.child(Part("body", pivot=(0, W, 0), rot=(0.18, 0, 0), style="skin"))
    body.box(-9.5, -15, -7, 19, 13.5, 14)                             # Bauch (unten im Fellkranz)
    body.box(-6, -14, -7.9, 12, 12, 1, "abs")                         # Bauchmuskeln
    body.box(-13.5, -35, -8.5, 27, 21, 16)                            # Brustkorb
    body.box(-12, -33, -9.6, 24, 9, 1.2, "pec")                       # Brustmuskeln
    body.box(-12.5, -24, -9.0, 25, 9, 0.6, "abs")                     # Saegemuskeln / Rippenbogen
    body.box(-15.5, -41, -7, 31, 7, 13)                               # Nacken- und Schultermasse
    body.box(-11, -36, 7.4, 22, 20, 1.2, "back")                      # Ruecken
    for i in range(6):
        body.box(-1, -38 + i * 5, 8.5, 2, 2, 1.4, "spine")            # Wirbel
    body.box(-7, -49, -11, 14, 10, 11)                                # Stiernacken
    # ---- Kopf: Oger-Maul mit Unterbiss und Hauern, drei Augen, Watussi-Hoerner
    head = body.child(Part("head", pivot=(0, -50, -9), rot=(-0.22, 0, 0), style="sface"))
    head.box(-9.5, -17, -9.5, 19, 14, 13, "sface")                    # Schaedel, breit (Augen vorn, s. paint_satan)
    head.box(-9.8, -4.2, -9.4, 19.6, 4.9, 11.5, "skin")               # Wangen/Kaumuskeln: verbinden Schaedel und Unterkiefer
    head.box(-10, -12.6, -10.9, 20, 2.6, 2.4, "brow")              # Brauenwulst
    head.box(-2, -9.8, -11.5, 4, 4, 2, "nose")                        # breite, flache Nase
    head.box(-6.8, -5.6, -11.1, 13.6, 3, 2.8, "skin")                 # Oberlippe
    head.box(-6, -2.6, -10.5, 12, 1.3, 0.8, "teeth")                  # obere Zaehne
    head.box(-6.6, -2.6, -9.7, 13.2, 3.4, 9, "maw")                   # Rachen
    for sx in (-1, 1):
        head.box(9.5 if sx > 0 else -11.5, -12.5, -4.5, 2, 5.5, 4, "skin")   # spitze, angelegte Ohren
    jaw = head.child(Part("jaw", pivot=(0, -0.6, -1), style="jaw"))
    jaw.box(-9.6, 0, -14.4, 19.2, 7, 14.4)                                # wuchtiger Unterkiefer, steht weit vor (Unterbiss)
    jaw.box(-7.6, -1.3, -14, 15.2, 1.4, 0.9, "teeth")                 # untere Zahnreihe
    for fx in (-8.1, 5.7):
        jaw.box(fx, -9, -14.6, 2.4, 9.2, 2.4, "fang")                 # grosse Hauer, ragen bis zur Nase
    jaw.box(-4.5, 6.8, -12.5, 9, 1.4, 8, "jaw")                       # Kinn
    for side, sx in (("right", -1), ("left", 1)):
        h1 = head.child(Part(f"{side}_horn1", pivot=(sx * 8.2, -14.5, -3.5), rot=(-0.12, 0, sx * 1.35), style="hornb"))
        h1.box(-3.2, -11.5, -3.2, 6.4, 12, 6.4)
        h2 = h1.child(Part(f"{side}_horn2", pivot=(0, -11, 0), rot=(-0.12, 0, -sx * 0.42), style="horn"))
        h2.box(-2.6, -11, -2.6, 5.2, 11.5, 5.2)
        h3 = h2.child(Part(f"{side}_horn3", pivot=(0, -10.5, 0), rot=(-0.12, 0, -sx * 0.48), style="horn"))
        h3.box(-2, -10.5, -2, 4, 11, 4)
        h4 = h3.child(Part(f"{side}_horn4", pivot=(0, -10, 0), rot=(0.08, 0, -sx * 0.45), style="hornt"))
        h4.box(-1.3, -9, -1.3, 2.6, 9.5, 2.6)
        h4.box(-0.7, -11, -0.7, 1.4, 2.2, 1.4)
    # ---- Arme: lang und muskuloes, Goldreif am Oberarm, goldene Schelle mit Kette am Handgelenk, Schaedel auf der Schulter
    arms = {}
    for side, sx in (("right", -1), ("left", 1)):
        arm = body.child(Part(f"{side}_arm", pivot=(sx * 16.5, -37, -0.5), rot=(-0.12, 0, -sx * 0.2), style="skin"))
        arm.box(-5.5, -4, -5.5, 11, 8, 11)                            # Schultermuskel
        arm.box(-4.75, 3, -4.75, 9.5, 16, 9.5)                        # Oberarm
        arm.box(-5.4, 10.5, -5.4, 10.8, 3.6, 10.8, "gold")            # goldener Armreif
        fore = arm.child(Part(f"{side}_forearm", pivot=(0, 18.5, 0), rot=(-0.3, 0, sx * 0.08), style="skin"))
        fore.box(-4.25, -1, -4.25, 8.5, 17, 8.5)
        fore.box(-5, 11, -5, 10, 4.6, 10, "gold")                     # Schelle am Handgelenk
        fore.box(-4.8, 15.4, -4.6, 9.6, 5.6, 9.2, "hand")             # Handteller, so breit wie die Schelle
        ins = -sx                                                     # Richtung Koerper (Innenseite der Hand)
        tx = 5.8 if ins > 0 else -5.8                                 # Daumen an der Innenseite
        # Beide Haende gleich: drei Finger mit je zwei Gliedern und ein Daumen, alle beweglich. Die Haltungen beugen
        # sie zur Faust (Keule), spreizen sie (Feuerstrahl, Beschwoerung) oder lassen sie locker haengen.
        # Handruecken nach vorn, Handflaeche nach hinten: Beugen = Drehung um die eigene x-Achse nach hinten (+z).
        for k, xc in enumerate((-3.15, 0.0, 3.15)):
            f1 = fore.child(Part(f"{side}_hand{k + 1}", pivot=(xc, 20.8, -1.0), style="finger"))
            f1.box(-1.5, -0.4, -1.8, 3.0, 5.4, 3.6, "finger")
            f2 = f1.child(Part(f"{side}_hand{k + 1}t", pivot=(0, 5.0, 0.1), style="finger"))
            f2.box(-1.4, -0.3, -1.6, 2.8, 4.5, 3.2, "finger")
            f2.box(-0.7, 4.0, -0.7, 1.4, 2.6, 1.4, "claw")
        th = fore.child(Part(f"{side}_thumb", pivot=(tx, 16.6, -2.4), style="finger"))
        th.box(-1.0, 0.0, -1.5, 2.0, 5.4, 3.0, "finger")
        th.box(-0.7, 5.2, -0.9, 1.4, 2.2, 1.4, "claw")
        arms[side] = (arm, fore)
        # Kette: haengt an der Aussenseite der Schelle senkrecht nach unten, das Ende ist abgerissen
        crot = upright(body, arm, fore)
        chain = fore.child(Part(f"{side}_chain", pivot=(sx * 5.2, 14.5, 0), rot=crot, style="chain"))
        chain.box(-1.2, -1.2, -1.2, 2.4, 2.4, 2.4, "gold")            # Oese
        for i in range(6):
            if i % 2 == 0: chain.box(-0.45, 0.6 + i * 2.1, -1.1, 0.9, 2.6, 2.2)
            else: chain.box(-1.1, 0.6 + i * 2.1, -0.45, 2.2, 2.6, 0.9)
        # Schaedel: einer obenauf (schaut nach vorn), zwei aussen an der Schulter (schauen zur Seite)
        sk = arm.child(Part(f"{side}_skull", pivot=(0, -4, -0.5), rot=(-0.1, 0, sx * 0.18), style="bone"))
        sk.box(-3.4, -1.2, -3.8, 6.8, 1.4, 7.6, "strap")              # Lederpolster
        sk.box(-3.8, -8.4, -4, 7.6, 7.2, 8, "skull")                  # Hirnschale mit Gesicht
        sk.box(-2.8, -1.2, -4.8, 5.6, 1.6, 4, "bone")                 # Kiefer
        sk2 = arm.child(Part(f"{side}_skulls", pivot=(sx * 5.6, 1.5, 0), rot=(0, -sx * math.pi / 2, sx * 0.25), style="bone"))
        for zz, s in ((-4.4, 5.4), (2.4, 4.8)):                       # zwei kleinere Schaedel, nebeneinander
            sk2.box(zz - s / 2, -s / 2, -s, s, s * 0.85, s, "skull")
            sk2.box(zz - s * 0.35, s * 0.35, -s - 0.4, s * 0.7, 1.2, s * 0.55, "bone")
        sk2.box(-7.8, -0.6, -0.5, 15, 1.2, 1.2, "chain")            # Kette, an der die Schaedel haengen
    # ---- Fluegel: nur Knochen, schwarz, zusammengefaltet (Oberarm, Unterarm, vier Finger in zwei Gliedern bis zur Huefte)
    for side, sx in (("right", -1), ("left", 1)):
        S, E, Wr = (sx * 6.5, -36, 7.5), (sx * 11.5, -53, 12.5), (sx * 17, -68, 15)
        hum, mh = _seg(body, np.eye(4), f"{side}_wing", S, E, 3.4, "wbone")
        hum.box(-2.4, -1.6, -2.4, 4.8, 3.2, 4.8, "wbone")             # Schultergelenk
        fw_, mf = _seg(hum, mh, f"{side}_wing_fore", E, Wr, 2.8, "wbone")
        fw_.box(-2.1, -1.4, -2.1, 4.2, 2.8, 4.2, "wbone")             # Ellbogen
        fw_.box(-1.9, fw_.length - 1.6, -1.9, 3.8, 3.2, 3.8, "wbone") # Handgelenk (hoechster Punkt)
        fw_.box(-0.8, fw_.length + 1.4, -0.8, 1.6, 3.6, 1.6, "wclaw") # Daumenkralle
        # zusammengefaltet: vier lange Fingerknochen in zwei Gliedern, eng nebeneinander hinter dem Ruecken bis zur Huefte
        for k, (mid, end, th) in enumerate((((sx * 27, -42, 22), (sx * 30, -6, 24), 2.2),
                                            ((sx * 24, -40, 21), (sx * 25, 1, 22.5), 2.0),
                                            ((sx * 21, -40, 19.5), (sx * 20, 4, 20.5), 1.9),
                                            ((sx * 18, -42, 17.5), (sx * 15, -1, 17.5), 1.7))):
            f1, m1 = _seg(fw_, mf, f"{side}_finger{k + 1}", Wr, mid, th, "wbone", over=0.0)
            f1.box(-th * 0.8, f1.length - 0.9, -th * 0.8, th * 1.6, 1.8, th * 1.6, "wbone")   # Fingergelenk
            f2, _ = _seg(f1, m1, f"{side}_finger{k + 1}b", mid, end, th * 0.85, "wbone", over=0.0)
            L = f2.length
            f2.box(-th * 0.6, L * 0.5, -th * 0.6, th * 1.2, 1.4, th * 1.2, "wbone")          # Knoechel
            f2.box(-th * 0.4, L, -th * 0.4, th * 0.8, 3.0, th * 0.8, "wclaw")                # Kralle an der Spitze
    # ---- Auf den Boden stellen: Hufe genau auf y = 24
    low = max(p[1] for n, pts in _world_boxes(v).items() if n.endswith("_hoof") for p in pts)
    for c in v.children:
        c.pivot = (c.pivot[0], c.pivot[1] + (24.0 - low), c.pivot[2])
    # ---- Keule in der Rechten: Kopf liegt vorn rechts am Boden, der Stiel steigt zur Faust
    arm, fore = arms["right"]
    hand_m = chain_matrix(body, arm, fore)
    H = (hand_m @ np.array([0, 19.5, 0, 1.0]))[:3]
    G = np.array([H[0] - 7, 14.0, H[2] - 30])
    for it in range(6):
        rot_w, _n = solve_forearm(tuple(H), tuple(G))
        # eigenes Teil (nicht am Unterarm), damit die Keule in den Haltungen die Hand wechseln kann
        club = v.child(Part("club", pivot=tuple(float(c) for c in H), rot=tuple(rot_w), style="steel"))
        club.box(-0.8, -9.5, -0.8, 1.6, 2.5, 1.6, "steel")            # Dorn am Knauf
        club.box(-2.3, -7.2, -2.3, 4.6, 3.2, 4.6, "steelr")           # Knauf
        club.box(-1.7, -4, -1.7, 3.4, 10, 3.4, "grip")                # Griff (Lederwicklung)
        club.box(-1.45, 6, -1.45, 2.9, 23, 2.9, "steel")              # Stiel
        for ry in (6, 13.5, 21):
            club.box(-2.1, ry, -2.1, 4.2, 1.6, 4.2, "steelr")         # Ringe mit Feuerzier
        club.box(-2.8, 28.5, -2.8, 5.6, 3.2, 5.6, "steelr")           # Kragen
        head_ = club.child(Part("club_head", pivot=(0, 31.5, 0), style="mace"))
        head_.box(-4, 0, -4, 8, 21, 8, "mace")                        # Kern
        head_.box(-1.6, 21, -1.6, 3.2, 5, 3.2, "steel")               # Spitze
        head2 = head_.child(Part("club_head2", pivot=(0, 0, 0), rot=(0, math.pi / 4, 0), style="flange"))
        # acht Flansche (Klingen), aussen zur Spitze hin gezackt; je vier pro Teil
        for hp in (head_, head2):
            for ax, sg in (("x", 1), ("x", -1), ("z", 1), ("z", -1)):
                for (r0, r1, y0, y1) in ((4.0, 7.5, 0.5, 20.5), (7.5, 10.0, 3.0, 20.0), (10.0, 12.0, 8.0, 19.5),
                                         (6.0, 9.0, 20.0, 25.0)):
                    a0, a1 = (r0, r1) if sg > 0 else (-r1, -r0)
                    if ax == "x": hp.box(a0, y0, -0.7, a1 - a0, y1 - y0, 1.4, "flange")
                    else: hp.box(-0.7, y0, a0, 1.4, y1 - y0, a1 - a0, "flange")
        pts = _world_boxes(v, {"club", "club_head", "club_head2"})
        lowc = max(p[1] for n in pts for p in pts[n])
        if abs(lowc - 24.0) < 0.05 or it == 5: break
        v.children.remove(club)
        G = G + np.array([0, 24.0 - lowc, 0])
    # ---- TNT fuer den Wurf (SH14): eigenes Teil, liegt in der Grundhaltung unsichtbar im Brustkorb; die Haltungen
    # "greifen" bis "werfen" legen es in die rechte Hand (das Plugin blendet es sonst aus)
    C = (chain_matrix(body) @ np.array([0, -24.0, 0.5, 1.0]))[:3]
    tnt = v.child(Part("tnt", pivot=tuple(float(c) for c in C), rot=body.rot, style="tnt"))
    tnt.box(-7, -7, -7, 14, 14, 14, "tnt")

VARIANTS = {
    "engel": [engel_betend, engel_verhuellt, engel_schwert,
              engel_stab, scaled(engel_posaune, 0.9), scaled(engel_hellebarde, 1.08)],          # Phase 2: V3–V5
    "teufel": [teufel_bock, teufel_wasserspeier, teufel_gefallen,
               teufel_dreizack, scaled(teufel_keule, 1.12), scaled(teufel_trank, 0.82)],     # Phase 2: V3–V5
    "klein_engel": [putto_betend, putto_posaune],
    "klein_teufel": [kobold_hockend, kobold_dreizack],
    "satan": [satan_riese],
    "michael": [michael],
    "behemoth": [behemoth],
}
TEX_SIZE["michael"] = 256
TEX_SIZE["behemoth"] = 512
TEX_SIZE["satan"] = 512                        # SH11: Riese, viele grosse Flaechen

def build(kind):
    root = Part("root")
    root.tex = tex_size(kind)
    for i, fn in enumerate(VARIANTS[kind]):
        fn(root.child(Part(f"v{i}")))
    return root

# ====================================================================== UV-Packing
def boxes_of(p):
    for b in p.boxes: yield p, b
    for c in p.children: yield from boxes_of(c)

def pack(root):
    size = getattr(root, "tex", TEX)
    items = list(boxes_of(root))
    items.sort(key=lambda pb: -(math.ceil(pb[1]["s"][1]) + math.ceil(pb[1]["s"][2])))
    x = y = rowh = 0
    for _, b in items:
        w, h, d = (int(math.ceil(v)) for v in b["s"])
        bw, bh = 2 * (d + w), d + h
        if x + bw > size:
            x, y, rowh = 0, y + rowh, 0
        b["uv"] = (x, y)
        x += bw; rowh = max(rowh, bh)
    assert y + rowh <= size, ("Textur zu klein", y + rowh)
    return y + rowh

# ====================================================================== Textur malen
PAL = {
    "engel": {"stone": (156, 166, 152), "robe": (148, 158, 144), "face": (164, 172, 160), "hair": (138, 148, 134),
              "wing": (150, 160, 148), "hood": (140, 150, 138), "hoodface": (140, 150, 138), "armor": (132, 142, 130),
              "blade": (170, 176, 168), "dark": (88, 98, 88), "moss": (96, 128, 88),
              # Phase 2: Stab, Kugel, Lederstreifen, Quaste, Locken
              "staff": (140, 146, 132), "orb": (176, 182, 170), "strips": (136, 146, 132), "tassel": (128, 138, 124),
              "curls": (140, 150, 136)},
    "teufel": {"stone": (72, 72, 78), "fur": (52, 50, 56), "goat": (78, 77, 83), "gface": (78, 77, 83), "snout": (70, 69, 75),
               "horn": (112, 108, 104), "hoof": (28, 26, 30), "claw": (40, 38, 42), "rib": (62, 62, 68), "skin": (68, 67, 74),
               "membrane": (58, 55, 62), "cloth": (50, 48, 54), "face2": (74, 73, 80), "dark": (30, 30, 34), "eye": (190, 30, 22),
               # Phase 2: Greifenfedern, Dreizack, Eisen der Keule, Beschlaege, Flaschen
               "feather": (66, 64, 72), "trident": (92, 90, 96), "iron": (54, 54, 60), "stud": (100, 98, 104),
               "club": (62, 58, 60), "potion": (82, 78, 94), "hornr": (112, 108, 104)},
    # Kleine: heller Marmor (Putto) bzw. rotbrauner Stein (Kobold), damit man sie von den mittleren unterscheidet
    "klein_engel": {"stone": (196, 198, 190), "robe": (184, 186, 178), "face": (204, 205, 198), "curls": (176, 178, 168),
                    "wing": (190, 192, 184), "blade": (178, 168, 132), "dark": (112, 116, 108), "moss": (120, 150, 104)},
    # Satan, der Riese (SH11): graue Haut, braunes Ziegenfell, cremefarbene Hoerner, schwarze Knochenfluegel, Gold, dunkles Eisen
    "satan": {"stone": (108, 108, 112), "skin": (112, 112, 116), "abs": (106, 106, 110), "pec": (110, 110, 114),
              "back": (102, 102, 106), "spine": (86, 86, 90), "sface": (114, 113, 116), "brow": (92, 92, 96),
              "nose": (104, 104, 108), "jaw": (106, 105, 108), "hand": (104, 104, 108), "finger": (110, 110, 114), "teeth": (206, 196, 164),
              "fang": (214, 202, 168), "maw": (58, 10, 8), "claw": (40, 34, 32), "fur": (104, 70, 44), "furd": (80, 52, 32),
              "hoof": (34, 30, 28), "hornb": (196, 176, 138), "horn": (214, 198, 160), "hornt": (222, 208, 172),
              "gold": (222, 176, 58), "chain": (70, 70, 76), "skull": (212, 202, 174), "bone": (196, 186, 158),
              "strap": (70, 46, 34), "wbone": (28, 26, 30), "wclaw": (40, 36, 38), "steel": (58, 56, 62),
              "steelr": (66, 62, 66), "mace": (50, 48, 54), "flange": (86, 84, 92), "grip": (60, 40, 30),
              "dark": (16, 14, 14), "eye": (255, 58, 12), "tnt": (196, 44, 32)},
    # Michael (MB2): heller, kuehler Kalkstein wie die Engel, Ruestung etwas dunkler, Klinge und Kreuze hell
    "michael": {"stone": (150, 156, 150), "armor": (128, 136, 132), "face": (164, 170, 162), "curls": (138, 146, 136),
                "cloth": (140, 146, 138), "strips": (118, 124, 116), "wing": (152, 160, 150), "feathers": (156, 162, 154), "blade": (176, 182, 176),
                "shield": (136, 142, 136), "dark": (84, 92, 86), "moss": (96, 128, 88)},
    # Behemoth (MB5): Schwarzstein mit Glutadern, dunkelrote Bauchplatten, Horn, Axt aus Eisen mit Goldrand
    "behemoth": {"stone": (44, 40, 46), "scale": (50, 46, 52), "belly": (82, 56, 50), "dface": (54, 50, 56),
                 "brow": (34, 31, 36), "snout": (50, 46, 52), "jaw": (46, 42, 48), "fang": (206, 192, 156),
                 "horn": (92, 82, 74), "hornr": (120, 40, 22), "claw": (30, 26, 28), "membrane": (66, 30, 28),
                 "haft": (74, 52, 38), "strips": (56, 40, 32), "iron": (82, 82, 90), "axe": (96, 96, 104),
                 "gold": (206, 160, 52), "dark": (18, 16, 20), "eye": (255, 90, 24)},
    "klein_teufel": {"stone": (96, 66, 60), "skin": (98, 66, 58), "gface": (104, 70, 62), "goat": (104, 70, 62),
                     "snout": (60, 36, 34), "horn": (140, 120, 104), "hoof": (40, 28, 26), "claw": (48, 34, 32),
                     "rib": (84, 56, 50), "membrane": (76, 50, 46), "cloth": (58, 44, 40), "dark": (34, 22, 20),
                     "eye": (230, 150, 40)},
}
MOSS = [(70, 104, 52), (84, 118, 60), (98, 128, 66), (60, 90, 46)]
LICHEN = [(176, 174, 120), (160, 150, 96), (168, 120, 70), (190, 188, 150)]
# Phase 2 (MO7): Teufel stehen nur noch im Nether. Statt Moos: Karmesin- und Wirrnyzel, Netherwarzen, Trauerranken
CRIMSON = [(118, 22, 24), (134, 28, 28), (100, 16, 18)]               # Karmesinnyzel, Netherwarzen
WARPED = [(22, 98, 92), (28, 116, 106)]                               # Wirrnyzel (seltener, in Flecken)
NETHER_SPECKS = [(255, 150, 60), (226, 104, 40)]                      # Pilzlicht, Glut
VINES = [(150, 30, 28), (128, 22, 22)]

def face_rects(b):
    u, v = b["uv"]; w, h, d = (int(math.ceil(x)) for x in b["s"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

EMBER_GLOW = np.array((236, 96, 30), float)

def paint_behemoth(px, base, fname, style, b, rng, pal, xx, yy, fw, fh):
    """Behemoth (MB5): Schwarzstein mit Schuppenmuster und hellen Glutadern, die aus den Fugen dringen."""
    if style in ("stone", "scale", "dface", "snout", "jaw", "brow"):
        # versetzte Schuppenreihen: dunkle Fugen unten an jeder Schuppe, helle Kante oben
        row = yy // 2
        joint = ((yy % 2 == 1) & ((xx + row * 2) % 4 != 0)) | (((xx + row * 2) % 4 == 0) & (yy % 2 == 0))
        px[joint] -= 9
        px[(yy % 2 == 0) & ((xx + row * 2) % 4 == 2)] += 7
        # Glutadern: wenige, aber leuchtende Risse, die nach unten laufen und sich verzweigen
        n = (1 if fw * fh >= 60 and rng.random() < 0.6 else 0) + fw * fh // 160
        for _ in range(n):
            cx, cy = rng.integers(0, fw), rng.integers(0, fh)
            for k in range(rng.integers(3, 8)):
                if 0 <= cy < fh and 0 <= cx < fw:
                    glow = EMBER_GLOW if k % 3 else EMBER_GLOW * 0.75
                    px[cy, cx] = glow + rng.normal(0, 10, 3)
                    if cx + 1 < fw and rng.random() < 0.25:
                        px[cy, cx + 1] = EMBER_DARK + rng.normal(0, 8, 3)       # Glutschimmer daneben
                cx += rng.integers(-1, 2); cy += 1
    if style == "belly" and fname in ("front", "east", "west", "back", "bottom"):
        px[(yy % 3 == 0)] -= 15                                             # quer liegende Bauchplatten
        px[(yy % 3 == 1)] += 6
        glow = (yy % 3 == 0) & (rng.random((fh, fw)) < 0.18)                 # Glut in den Fugen
        px[glow] = EMBER_DARK + rng.normal(0, 8, (glow.sum(), 3))
    if style in ("horn", "hornr"):
        px[(yy % 2 == 0)] += 12                                             # Rillen
        if style == "hornr" and fname != "top":
            tip = yy >= fh - max(1, fh // 2)
            px[tip] = EMBER_GLOW * 0.8 + rng.normal(0, 8, (tip.sum(), 3))   # glühende Spitzen
    if style == "claw":
        px[yy >= fh - 1] = EMBER_DARK + rng.normal(0, 6, (int((yy >= fh - 1).sum()), 3))
    if style == "membrane":
        px[(xx % 4 == 0)] = (96, 26, 16)                                    # Adern
        holes = rng.random((fh, fw)) < 0.04
        px[holes] = (20, 10, 10)
    if style == "haft":
        px[(yy % 3 == 0)] -= 10                                             # Maserung
    if style == "strips":
        px[((xx + yy) % 2 == 0)] -= 14                                     # Lederwicklung
    if style in ("iron", "axe"):
        px[(yy % 4 == 0)] += 10
        rust = rng.random((fh, fw)) < 0.04
        px[rust] = np.array((92, 50, 34)) + rng.normal(0, 6, (rust.sum(), 3))
    if style == "gold":
        px[(xx + yy) % 3 == 0] += 18
    if style == "dface" and fname == "front":
        for (ey, ex, ew, _) in eye_layout("dface", b["s"][0]):
            px[ey, ex:ex + ew] = pal["eye"]                                 # glühende Augen
            px[ey - 1 if ey > 0 else ey, max(0, ex - 1):ex + ew + 1] = pal["dark"]
    if style == "snout" and fname == "front":
        px[0:2, 1] = pal["dark"]; px[0:2, -2] = pal["dark"]                 # Nüstern
        px[1, 1] = EMBER_GLOW * 0.7; px[1, -2] = EMBER_GLOW * 0.7
    if style == "jaw" and fname == "top":
        px[:, :] = np.array((70, 14, 10)) + rng.normal(0, 6, (fh, fw, 3))   # Rachen (sieht man bei offenem Maul)
    if style == "snout" and fname == "bottom":
        px[:, :] = np.array((60, 12, 8)) + rng.normal(0, 6, (fh, fw, 3))
    return px

# ---------------------------------------------------------------- TP14 (0.70): Behemoths Lavarisse
# Vorlage: Patricks Bild (Magma-Golem): dunkler Stein, gezackte, verzweigte Risse mit hellem Kern und dunkelrotem Rand.
# Stufe 1 (75 % HP) Bauch und Brust, ab 2 (50 %) Becken, Schwanz, Arme, ab 3 (25 %) Beine und Kopf, Stufe 4 (10 %) überall
# dichter, Maul glüht. Risse einer Stufe bleiben in den höheren gleich und werden dort nur länger (Zufall je Fläche fest).
WOUND_CORE = np.array((255, 168, 56), float)
WOUND_LAVA = np.array((240, 92, 22), float)
WOUND_EDGE = np.array((138, 26, 12), float)
WOUND_STYLES = {"stone", "scale", "belly", "dface", "snout", "jaw", "brow"}

def _wound_zone(name):
    if name in ("body",): return 1
    if name.startswith(("pelvis", "tail")) or "arm" in name or "forearm" in name: return 2
    return 3                                                      # Beine, Kopf, Kiefer

def behemoth_wounds(px, name, fname, style, u, v, fw, fh, level):
    if style not in WOUND_STYLES or fw < 2 or fh < 2:
        if style == "jaw" and fname == "top" and level >= 4:      # Rachen glüht
            px[:, :] = px * 0.3 + WOUND_LAVA * 0.7
        return px
    rng = np.random.default_rng(u * 7919 + v * 31 + 11)          # gleich für alle Stufen
    zone = _wound_zone(name)
    area = fw * fh
    cracks = []
    for s in range(zone, 5):                                      # je Stufe neue Risse, Stufe 4 doppelt so viele
        n = area / (150 if s < 4 else 120) * (1.3 if zone == 1 else 1.0)
        n = int(n) + (1 if rng.random() < n - int(n) else 0)
        for _ in range(n):
            cracks.append((s, int(rng.integers(0, fw)), int(rng.integers(0, fh)), int(rng.integers(4, 9)),
                           int(rng.integers(0, 1 << 30))))
    glow = np.zeros((fh, fw), np.uint8)                           # 0 nichts, 1 Rand, 2 Lava, 3 heller Kern
    for s, cx, cy, ln, seed in cracks:
        if s > level: continue
        r = np.random.default_rng(seed)
        length = int(ln * (1 + 0.3 * (level - s)))               # Risse wachsen mit jeder Stufe
        heads = [(cx, cy, r.choice((-1, 1)))]
        steps = 0
        while heads and steps < length * 3:
            x, y, dx = heads.pop()
            for k in range(length):
                steps += 1
                if not (0 <= x < fw and 0 <= y < fh): break
                glow[y, x] = max(glow[y, x], 3 if (k % 4 == 1) else 2)
                if r.random() < 0.35:                             # gezackt: seitlicher Versatz
                    x += dx
                    if 0 <= x < fw and 0 <= y < fh: glow[y, x] = max(glow[y, x], 2)
                if r.random() < 0.15: dx = -dx
                if r.random() < 0.12 and len(heads) < 3:           # Verzweigung
                    heads.append((x, y, -dx))
                y += 1 if r.random() < 0.7 else 0
                x += 0 if r.random() < 0.6 else dx
    # glühende Stellen (kleine Flecken) ab Stufe 2 auf dem Rumpf, ab 3 auch sonst
    spots = int(area / 500) + (1 if rng.random() < 0.3 else 0)
    for i in range(spots):
        sx, sy, ss = int(rng.integers(0, fw)), int(rng.integers(0, fh)), 2 + i % 2
        if level >= (2 if zone == 1 else zone + 1):
            glow[max(0, sy - ss // 2):sy + ss // 2 + 1, max(0, sx - ss // 2):sx + ss // 2 + 1] = np.maximum(
                glow[max(0, sy - ss // 2):sy + ss // 2 + 1, max(0, sx - ss // 2):sx + ss // 2 + 1], 2)
            if 0 <= sy < fh and 0 <= sx < fw: glow[sy, sx] = 3
    lava = glow >= 2
    edge = (gaussian_filter(lava.astype(float), 0.7) > 0.18) & ~lava
    px[edge] = px[edge] * 0.45 + WOUND_EDGE * 0.55
    px[glow == 2] = WOUND_LAVA + rng.normal(0, 10, (int((glow == 2).sum()), 3))
    px[glow == 3] = WOUND_CORE + rng.normal(0, 8, (int((glow == 3).sum()), 3))
    return px

# ---------------------------------------------------------------- TP13 (0.72): Michaels Lichtrisse
# Gegenstück zu Behemoths Lava: der Stein springt, aus den Rissen dringt goldenes, heiliges Licht (heller Kern, goldener
# Schein, warmer Rand). Stufe 1 (75 % HP) Rumpf, Umhang, Schwertarm, ab 2 (50 %) Becken, übrige Arme und der verbleibende Flügel,
# ab 3 (25 %) Beine, Kopf und Schild, Stufe 4 (10 %) überall dichter, das Gesicht leuchtet. Das Schwert bleibt heil.
# Ab Stufe 2 fehlt der linke Flügel (bricht bei 50 % ab): am Stumpf leuchtet die Bruchstelle.
HOLY_CORE = np.array((255, 252, 228), float)
HOLY_LIGHT = np.array((255, 214, 104), float)
HOLY_EDGE = np.array((176, 138, 62), float)
MICHAEL_WOUND_STYLES = {"stone", "armor", "face", "curls", "cloth", "strips", "feathers", "shield"}

def _michael_zone(name):
    if name in ("body", "cape", "right_arm"): return 1           # Rumpf, Umhang, Schwertarm (sichtbar trotz Schild)
    if name.startswith("pelvis") or "arm" in name or "wing" in name: return 2
    if name == "sword": return 9                                  # nie
    return 3                                                      # Beine, Kopf, Schild

def michael_wounds(px, name, fname, style, u, v, fw, fh, level, box_index=-1):
    zone = _michael_zone(name)
    if name == "left_wing" and box_index == 0 and fname == "back" and level >= 2:   # Bruchstelle am Stumpf
        yy, xx = np.mgrid[0:fh, 0:fw]
        r = np.hypot((xx - (fw - 1) / 2) / max(1, fw / 2), (yy - (fh - 1) / 2) / max(1, fh / 2))
        px[:, :] = HOLY_LIGHT * 0.85 + px * 0.15
        px[r < 0.6] = HOLY_CORE
        return px
    if zone > 4 or style not in MICHAEL_WOUND_STYLES or fw < 2 or fh < 2:
        return px
    rng = np.random.default_rng(u * 7919 + v * 31 + 13)
    area = fw * fh
    cracks = []
    for s in range(zone, 5):
        n = area / (85 if s < 4 else 65) * (1.4 if zone == 1 else 1.0)
        n = int(n) + (1 if rng.random() < n - int(n) else 0)
        for _ in range(n):
            cracks.append((s, int(rng.integers(0, fw)), int(rng.integers(0, fh)), int(rng.integers(4, 9)),
                           int(rng.integers(0, 1 << 30))))
    glow = np.zeros((fh, fw), np.uint8)                           # 0 nichts, 2 Licht, 3 heller Kern
    for s, cx, cy, ln, seed in cracks:
        if s > level: continue
        r = np.random.default_rng(seed)
        length = int(ln * (1 + 0.3 * (level - s)))
        heads = [(cx, cy, r.choice((-1, 1)))]
        steps = 0
        while heads and steps < length * 3:
            x, y, dx = heads.pop()
            for k in range(length):
                steps += 1
                if not (0 <= x < fw and 0 <= y < fh): break
                glow[y, x] = max(glow[y, x], 3 if (k % 3 == 1) else 2)
                if r.random() < 0.4:                              # kantig wie gesprungener Stein
                    x += dx
                    if 0 <= x < fw and 0 <= y < fh: glow[y, x] = max(glow[y, x], 2)
                if r.random() < 0.15: dx = -dx
                if r.random() < 0.14 and len(heads) < 3:
                    heads.append((x, y, -dx))
                y += 1 if r.random() < 0.7 else 0
                x += 0 if r.random() < 0.6 else dx
    light = glow >= 2
    edge = (gaussian_filter(light.astype(float), 0.8) > 0.15) & ~light
    px[edge] = px[edge] * 0.5 + HOLY_EDGE * 0.5
    px[glow == 2] = HOLY_LIGHT + rng.normal(0, 8, (int((glow == 2).sum()), 3))
    px[glow == 3] = HOLY_CORE + rng.normal(0, 4, (int((glow == 3).sum()), 3))
    if level >= 4 and style == "face" and fname == "front":       # Stufe 4: Licht bricht aus dem Gesicht
        for (ey, ex, ew, _) in eye_layout("face", 9):
            px[ey, ex:ex + ew] = HOLY_CORE
        px[6, 3:6] = HOLY_LIGHT
    return px

FIRE = np.array((255, 58, 12), float)
FIRE_CORE = np.array((255, 178, 48), float)
CRACK = np.array((236, 34, 16), float)

def _crack_walk(px, rng, fw, fh, n, col, branch=0.25, length=(3, 9)):
    """Gluehende Risse: kleine Zufallspfade, die sich verzweigen."""
    for _ in range(n):
        cx, cy = rng.integers(0, fw), rng.integers(0, fh)
        dx = rng.choice((-1, 1))
        for k in range(rng.integers(*length)):
            if 0 <= cy < fh and 0 <= cx < fw:
                px[cy, cx] = col * (1.0 if k % 3 else 0.82) + rng.normal(0, 8, 3)
                if rng.random() < branch and cx + dx < fw and cx + dx >= 0:
                    px[cy, cx + dx] = col * 0.6 + rng.normal(0, 6, 3)
            if rng.random() < 0.55: cy += 1
            else: cx += dx
            if rng.random() < 0.2: dx = -dx

SATAN_GLOW_RED = np.array((255, 26, 16), float)
SATAN_GLOW_CORE = np.array((255, 150, 60), float)
SATAN_LAVA = np.array((255, 120, 20), float)
SATAN_LAVA_CORE = np.array((255, 214, 90), float)
SATAN_LAVA_DARK = np.array((170, 40, 10), float)

def satan_glow(px, fname, style, b, rng, xx, yy, fw, fh, finish):
    """SH16 (0.53): Fassungen fuer Satans Angriffe.
    "heaven" (Beschwoerung): Pentagramm und Augen gluehen hellrot mit Schein, sonst unveraendert.
    "hell" (Lava-Heilung): lavafarbene, verzweigte Risse ueber Haut, Fell und Haende; Pentagramm und Augen gelbglut."""
    red = (px[..., 0] > 150) & (px[..., 1] < 70) & (px[..., 2] < 70)        # Pentagramm (rot gemalt)
    fire = (px[..., 0] > 200) & (px[..., 1] > 40) & (px[..., 2] < 90) & ~red if style == "sface" else np.zeros_like(red)
    glowing = red | fire if style in ("pec", "abs", "sface") else np.zeros_like(red)
    if finish == "heaven":
        if glowing.any():
            ring = (gaussian_filter(glowing.astype(float), 0.6) > 0.22) & ~glowing
            px[ring] = px[ring] * 0.4 + np.array((215, 22, 12)) * 0.6            # schmaler roter Schein an den Linien
            px[glowing] = SATAN_GLOW_RED + rng.normal(0, 5, (int(glowing.sum()), 3))
        return px
    # "hell": Glutrisse
    if glowing.any():
        px[glowing] = SATAN_LAVA_CORE + rng.normal(0, 8, (int(glowing.sum()), 3))
        halo = (gaussian_filter(glowing.astype(float), 0.6) > 0.22) & ~glowing
        px[halo] = px[halo] * 0.55 + SATAN_LAVA_DARK * 0.45
    if style in ("skin", "abs", "pec", "back", "sface", "hand", "finger", "jaw", "brow", "fur", "furd"):
        n = max(1, fw * fh // 45)
        for _ in range(n):
            cx, cy = rng.integers(0, fw), rng.integers(0, fh)
            for k in range(rng.integers(4, 12)):
                if 0 <= cy < fh and 0 <= cx < fw and not glowing[cy, cx]:
                    px[cy, cx] = (SATAN_LAVA_CORE if k % 4 == 0 else SATAN_LAVA) + rng.normal(0, 10, 3)
                    for nx_ in (cx - 1, cx + 1):
                        if 0 <= nx_ < fw and rng.random() < 0.35 and not glowing[cy, nx_]:
                            px[cy, nx_] = px[cy, nx_] * 0.4 + SATAN_LAVA_DARK * 0.6   # Glutschimmer daneben
                cx += rng.integers(-1, 2); cy += rng.choice((1, 1, 0))
    return px

def paint_satan(px, base, fname, style, b, rng, pal, xx, yy, fw, fh):
    """Satan, der Riese (SH11): graue Haut, braunes Ziegenfell, Hoerner wie beim Watussi, schwarze Knochenfluegel,
    Gold, Ketten, Schaedel, Flanschkeule aus dunklem Eisen mit Feuerzier und rot gluehenden Rissen."""
    side = fname in ("front", "back", "east", "west")
    if style in ("skin", "abs", "pec", "back", "sface", "hand", "finger", "jaw", "nose", "brow"):
        # graue, ledrige Haut: feine Flecken, dunkle Falten, kaum sichtbare dunkle Adern
        blot = gaussian_filter(rng.normal(0, 1, (fh + 4, fw + 4)), 1.2)[2:-2, 2:-2]
        px += blot[..., None] * 14
        px[((xx * 5 + yy * 3) % 7 == 0) & (rng.random((fh, fw)) < 0.5)] -= 9
        for _ in range(fw * fh // 120):
            cx, cy = rng.integers(0, fw), rng.integers(0, fh)
            for _ in range(rng.integers(3, 7)):
                if 0 <= cy < fh and 0 <= cx < fw: px[cy, cx] -= 22
                cx += rng.integers(-1, 2); cy += 1
    if style == "abs" and fname == "front":
        px[(yy % 4 == 3)] -= 22                                     # Bauchmuskeln in Reihen
        px[:, fw // 2] -= 18
    if style == "pec" and fname == "front":
        px[:, fw // 2 - 1:fw // 2 + 1] -= 24                        # Brustbein
        px[fh - 1, :] -= 26                                         # Unterkante der Brustmuskeln
    if style in ("pec", "abs") and fname == "front":
        # rotes, umgedrehtes Pentagramm im Kreis auf der Brust (Mitte im Rumpf bei x 0, y -25, Radius 8,5)
        (ox, oy, _), (w, h, _) = b["o"], b["s"]
        lx = ox + (xx + 0.5) * w / fw
        ly = oy + (yy + 0.5) * h / fh
        cx, cy, R = 0.0, -25.0, 8.5
        if oy < -14:
            rr = np.hypot(lx - cx, ly - cy)
            m = np.abs(rr - R) < 0.62
            vx = [cx + R * math.sin(2 * math.pi * k / 5) for k in range(5)]
            vy = [cy + R * math.cos(2 * math.pi * k / 5) for k in range(5)]      # erste Spitze nach unten
            for k in range(5):
                ax_, ay_, bx_, by_ = vx[k], vy[k], vx[(k + 2) % 5], vy[(k + 2) % 5]
                dx, dy = bx_ - ax_, by_ - ay_
                t = np.clip(((lx - ax_) * dx + (ly - ay_) * dy) / (dx * dx + dy * dy), 0, 1)
                m |= np.hypot(lx - (ax_ + t * dx), ly - (ay_ + t * dy)) < 0.62
            red = np.array((196, 18, 14), float) + rng.normal(0, 10, (fh, fw, 3))
            px[m] = red[m]
    if style == "abs" and fname in ("east", "west"):
        px[(yy % 3 == 2)] -= 18
    if style == "back" and fname == "back":
        px[:, fw // 2] -= 20                                         # Rinne der Wirbelsaeule
        px[(np.abs(xx - fw // 2) + yy) % 9 == 0] -= 14
    if style == "finger":
        px[(yy == 0)] += 14                                         # Glanz oben
        px[(yy == fh - 1)] -= 30                                    # Fuge zum naechsten Glied
        if fname in ("front", "back") and fw >= 8:
            px[:, [fw // 3, 2 * fw // 3]] -= 26                     # Fugen zwischen den Fingern
    if style == "tnt":
        # TNT-Block: rote Stangen, weisses Band mit "TNT", oben grau mit Zuendschnur
        if side:
            px[:] = np.array((196, 44, 32)) + rng.normal(0, 7, (fh, fw, 3))
            px[(xx % 4 == 3)] -= 40                                  # Fugen zwischen den Stangen
            b0, b1 = fh // 2 - 2, fh // 2 + 2
            px[b0:b1, :] = np.array((228, 224, 214)) + rng.normal(0, 4, (b1 - b0, fw, 3))
            glyph = {"T": ["111", "010", "010"], "N": ["101", "111", "101"]}
            x0 = max(0, (fw - 11) // 2)
            for ci, ch in enumerate("TNT"):
                for gy, row in enumerate(glyph[ch]):
                    for gx, c in enumerate(row):
                        if c == "1" and 0 <= x0 + ci * 4 + gx < fw:
                            px[b0 + gy, x0 + ci * 4 + gx] = (24, 20, 20)
        elif fname == "top":
            px[:] = np.array((150, 146, 140)) + rng.normal(0, 6, (fh, fw, 3))
            px[(xx % 4 == 3) | (yy % 4 == 3)] -= 30
            c0, c1 = fw // 2 - 1, fw // 2 + 1
            px[fh // 2 - 1:fh // 2 + 1, c0:c1] = (40, 34, 30)        # Zuendschnur
        else:
            px[:] = np.array((120, 116, 110)) + rng.normal(0, 6, (fh, fw, 3))
    if style == "spine":
        px[(yy % 2 == 0)] -= 10
    if style == "brow":
        px[(xx % 3 == 0)] -= 10                                     # Runzeln
    if style == "nose" and fname == "front":
        px[fh - 1, :] = pal["dark"]; px[fh - 2, 0] = pal["dark"]; px[fh - 2, -1] = pal["dark"]   # Nasenloecher
    if style == "sface" and fname == "front":
        # drei feuerrote Augen: zwei unter dem Brauenwulst, das dritte senkrecht auf der Stirn
        px[0:1, :] -= 10
        ey = 8
        for ex in (fw // 2 - 6, fw // 2 + 3):
            px[ey - 1, ex - 1:ex + 4] = np.array(pal["dark"]) + 8        # tiefe Augenhoehle
            px[ey:ey + 2, ex - 1:ex + 4] = np.array(pal["dark"])
            px[ey + 2, ex - 1:ex + 4] = np.array(pal["dark"]) + 14
            px[ey:ey + 2, ex:ex + 3] = FIRE
            px[ey, ex + 1] = FIRE_CORE; px[ey + 1, ex + 1] = FIRE * 0.9 + FIRE_CORE * 0.1
        c = fw // 2
        px[0:5, c - 2:c + 2] = np.array(pal["dark"]) + 6                # Stirnauge (senkrecht)
        px[1:4, c - 1:c + 1] = FIRE
        px[2, c - 1:c + 1] = FIRE_CORE
        px[ey + 3:ey + 5, 1] -= 18; px[ey + 3:ey + 5, fw - 2] -= 18      # Falten neben der Nase
    if style == "jaw" and fname in ("front", "east", "west"):
        px[(yy == fh - 1)] -= 16
        px[((xx + yy) % 5 == 0)] -= 8                               # grobe Stoppeln
    if style in ("teeth", "fang"):
        px[(yy % 2 == 0)] += 6
        if style == "fang" and fname != "bottom":
            px[0:2, :] = np.array((236, 226, 196)) + rng.normal(0, 4, (min(2, fh), fw, 3))   # helle Spitzen
            px[fh - 2:, :] -= 30                                     # dunkler Ansatz im Kiefer
        if style == "teeth" and side:
            px[:, ::2] -= 30                                         # Luecken zwischen den Zaehnen
    if style == "maw":
        px[:, :] = np.array((58, 10, 8)) + rng.normal(0, 6, (fh, fw, 3))
    if style in ("fur", "furd"):
        # Ziegenfell: lange, senkrechte Straehnen, dunklere Spitzen unten, helle Einzelhaare
        strand = (xx + (yy // 3) * 2 + (xx // 3)) % 4
        px[strand == 0] -= 22
        px[strand == 2] += 8
        if side:
            px[yy >= fh - 2] -= 18
            tips = (yy == fh - 1) & (xx % 2 == 0)
            px[tips] -= 20
        hairs = rng.random((fh, fw)) < 0.05
        px[hairs] += 26
    if style == "hoof":
        px[(yy % 2 == 0)] += 8                                      # Wachstumsringe
        px[(yy == 0)] -= 10
    if style in ("hornb", "horn", "hornt"):
        # Watussi: Ansatz dunkelbraun, nach aussen heller werdend (creme), feine Querrillen
        px[(yy % 2 == 0)] -= 9
        if style == "hornb" and side:
            t = (yy.astype(float) / max(1, fh - 1))[..., None]          # unten (Ansatz) = 1
            px[:] = px * (1 - t) + (np.array((112, 78, 48)) + rng.normal(0, 5, (fh, fw, 3))) * t
        if style == "hornt" and side:
            px[0:2, :] = np.array((178, 160, 120)) + rng.normal(0, 4, (min(2, fh), fw, 3))   # abgegriffene Spitze
        streak = rng.random((fh, fw)) < 0.06
        px[streak] -= 24
    if style == "gold":
        px[(yy == 0) | (yy == fh - 1)] -= 34                         # Kanten
        px[(yy == 1)] += 26
        px[((xx + yy) % 4 == 0) & (yy > 0) & (yy < fh - 1)] += 16    # Glanz
        px[((xx * 3 + yy) % 7 == 0) & (yy == fh // 2)] -= 30         # Gravur
    if style == "chain":
        px[(yy % 2 == 0)] += 14
        rust = rng.random((fh, fw)) < 0.08
        px[rust] = np.array((96, 52, 36)) + rng.normal(0, 6, (rust.sum(), 3))
    if style == "skull":
        px[((xx + 2 * yy) % 5 == 0) & (rng.random((fh, fw)) < 0.4)] -= 18
        if fname == "front" and fw >= 4 and fh >= 4:
            d = np.array((34, 28, 24), float)
            ey = max(1, fh // 2 - 1)
            px[ey:ey + 2, max(0, fw // 2 - 2):fw // 2 - 0] = d       # Augenhoehlen
            px[ey:ey + 2, fw // 2 + (1 if fw % 2 else 0):fw // 2 + 2 + (1 if fw % 2 else 0)] = d
            px[min(fh - 1, ey + 2), fw // 2] = d                     # Nasenloch
            px[fh - 1, ::2] = d + 30                                 # Zahnreihe
        if fname == "top":
            px[:, fw // 2] -= 20                                     # Schaedelnaht
    if style == "bone":
        px[(xx % 2 == 0) & (yy == 0)] -= 30                          # Zaehne im Kiefer
    if style == "strap":
        px[(yy % 2 == 0)] -= 12
        px[(xx % 5 == 0)] += 10
    if style in ("wbone", "wclaw"):
        # schwarze, glatte Knochen mit fahlem Glanz an den Kanten
        px[(xx == 0) | (yy == 0)] += 14
        px[(rng.random((fh, fw)) < 0.07)] += 18
        if style == "wclaw" and side:
            px[fh - 2:, :] = np.array((120, 22, 14)) + rng.normal(0, 6, (min(2, fh), fw, 3))   # blutrote Spitzen
    if style == "claw" and side:
        px[fh - 1:, :] = np.array((90, 14, 10))
    if style in ("steel", "steelr", "mace", "flange", "grip"):
        # dunkles Eisen, geschmiedet; Feuerzier in Gold/Orange und rot gluehende Risse
        px[(yy % 5 == 0)] += 8
        if style == "grip":
            px[((xx + yy) % 3 == 0)] -= 14                           # Lederwicklung
            px[(yy % 3 == 1)] += 8
        if style == "steelr" and side:
            px[(yy == 0) | (yy == fh - 1)] -= 18
            fl = (np.sin(xx * 1.4) * 0.8 + 1.0 > (fh - 1 - yy) * 0.9)  # Flammenzungen am Ring
            px[fl] = np.array((214, 120, 34)) + rng.normal(0, 8, (fl.sum(), 3))
        if style == "mace" and side:
            # Flammen steigen vom Ansatz Richtung Spitze (lokal +y zeigt zur Spitze = Bildzeile nach unten)
            for x0 in range(0, fw, 3):
                hgt = rng.integers(fh // 3, fh - 2)
                for k in range(hgt):
                    xw = int(round(x0 + math.sin(k * 0.7 + x0) * 0.8))
                    if 0 <= xw < fw:
                        t = k / max(1, hgt)
                        px[k, xw] = (np.array((236, 170, 52)) * (1 - t) + np.array((200, 60, 20)) * t) + rng.normal(0, 6, 3)
            _crack_walk(px, rng, fw, fh, max(1, fw * fh // 30), CRACK, 0.35)
        if style == "flange":
            if side:
                px[(xx == 0) | (xx == fw - 1)] += 16                  # geschliffene Kanten
                px[(yy == fh - 1)] += 10
                if fname in ("front", "back") and fh >= 8:            # Flammenzier: Zungen aus Gold und Glut vom Ansatz her
                    ph = rng.random() * 6
                    hgt = fh * 0.42 * (0.55 + 0.45 * np.sin(xx * 1.6 + ph))
                    fl = (yy < hgt) & (yy >= hgt - 2.2)
                    t = (yy / np.maximum(hgt, 1))[fl][:, None]
                    px[fl] = np.array((226, 160, 48)) * (1 - t) + np.array((214, 54, 18)) * t + rng.normal(0, 6, (fl.sum(), 3))
            if fw * fh >= 40:                                            # nur wenige, klare Risse in den Klingen
                _crack_walk(px, rng, fw, fh, 1 + fw * fh // 160, CRACK, 0.2, (3, 7))
        if style == "steel" and side and fw >= 2:
            _crack_walk(px, rng, fw, fh, max(0, fw * fh // 60), CRACK * 0.9, 0.2, (2, 5))
    return px

def paint(img, kind, root, weathered, seed, finish=None):
    """finish: None (normal bzw. verwahrlost), "heaven" (weisser Marmor, Gold) oder "hell" (polierter Schwarzstein, Glut)."""
    rng = np.random.default_rng(seed)
    pal = PAL[kind]
    for part, b in boxes_of(root):
        style = b["style"]
        base = np.array(pal.get(style, pal["stone"]), float)
        for fname, (u, v, fw, fh) in face_rects(b).items():
            if fw <= 0 or fh <= 0: continue
            n = rng.normal(0, 4 if kind.startswith("klein") else (5 if kind == "michael" else 7), (fh, fw, 1)) + rng.normal(0, 3, (fh, fw, 3))
            px = base + n
            yy, xx = np.mgrid[0:fh, 0:fw]
            if style in ("robe", "cloth", "hood") and fname in ("front", "back", "east", "west"):
                px[(xx % 3 == 0)] -= 22
            if style in ("wing", "feather"):
                px[(yy % 3 == 2)] -= 20
                px[(xx % 4 == 3) & (yy % 3 != 2)] -= 8
            if style in ("strips", "tassel") and fname in ("front", "back", "east", "west"):
                px[(xx % 2 == 0)] -= 16
            if style in ("staff", "trident", "club"):
                px[(yy % 5 == 0)] -= 12                                # Ringe bzw. Maserung
            if style == "iron":
                px[(yy % 4 == 0)] += 10
            if style == "potion" and fname in ("front", "back", "east", "west"):
                px[(yy == 0)] -= 20                                     # Flaschenhals dunkel
            if style == "hair":
                px[(xx % 2 == 0)] -= 12
            if style == "curls":
                px[((xx // 2 + yy) % 2 == 0)] -= 16
            if style == "fur":
                px[((xx + yy // 2) % 3 == 0)] -= 16
            if style == "horn":
                px[(yy % 2 == 0)] += 14
            if style == "membrane":
                px[((xx + yy) % 4 == 0)] -= 10
            if style == "armor":
                px[(yy % 4 == 0)] += 12
            if style == "blade":
                px[:, fw // 2:fw // 2 + 1] -= 18
            if style == "feathers":
                px[(xx == 0)] -= 24                                     # Federkiele, Feder an Feder
                px[(xx == fw - 1)] += 10
                px[(yy >= fh - 2)] -= 10                                # dunklere Federspitzen
            if style == "shield" and fname in ("front", "back"):
                px[(xx == 0) | (xx == fw - 1)] -= 18                    # Rand des Schilds
            if style == "rib" and fname == "front":
                px[(yy % 2 == 0)] -= 14
            if style == "face" and fname == "front":
                for (ey, ex, ew, _) in eye_layout("face", b["s"][0]):
                    px[ey, ex:ex + ew] = pal["dark"]
                px[4:6, 3:5] -= 18
                px[6, 3:5] = np.array(pal["dark"]) + 20
            if style == "hoodface" and fname == "front":
                # Gesicht im Schatten der Kapuze: dunkles Inneres, nur Kinn und Nase angedeutet
                px[1:, 1:-1] = np.array(pal["dark"]) * 0.55 + rng.normal(0, 3, (fh - 1, fw - 2, 3))
                px[fh - 3:fh - 1, 3:6] = base - 30
                px[fh - 5, 4] = base - 40
            if style in ("goat", "gface") and fname == "front":
                for (ey, ex, ew, _) in eye_layout(style, b["s"][0]):
                    px[ey, ex:ex + ew] = pal["eye"]
                    px[ey - 1, ex:ex + ew] = pal["dark"]
            if style == "goat" and fname in ("east", "west"):
                px[3, 1:3] = pal["eye"]
            if style == "face2" and fname == "front" and fh >= 6:
                for (ey, ex, ew, _) in eye_layout("face2", b["s"][0]):
                    px[ey - 1, ex:ex + 2] = pal["dark"]; px[ey, ex:ex + ew] = pal["eye"]
                mc = int(math.floor(b["s"][0] + 1e-6)) // 2
                px[5, mc - 1:mc + 1] = pal["dark"]
            if style == "snout" and fname == "front":
                px[1:3, 1] = pal["dark"]; px[1:3, -2] = pal["dark"]
            if kind == "behemoth":
                px = paint_behemoth(px, base, fname, style, b, rng, pal, xx, yy, fw, fh)
                if finish and finish.startswith("wunde"):               # TP14 (0.70): Lavarisse je HP-Stufe
                    px = behemoth_wounds(px, part.name, fname, style, u, v, fw, fh, int(finish[5:]))
                elif finish:                                            # Höllenfassung (Tor-Sockel, Trophäe später)
                    px = finish_paint(px, base, fname, style, rng, kind, finish, pal)
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255
                continue
            if kind == "satan":                                         # SH11: eigene Malroutine
                px = paint_satan(px, base, fname, style, b, rng, pal, xx, yy, fw, fh)
                if finish:                                              # SH16 (0.53): gluehende Fassungen
                    px = satan_glow(px, fname, style, b, np.random.default_rng(u * 7919 + v * 31 + 5), xx, yy, fw, fh, finish)
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255
                continue
            if finish and not finish.startswith("wunde"):
                px = finish_paint(px, base, fname, style, rng, kind, finish, pal)
                img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
                img[v:v + fh, u:u + fw, 3] = 255
                continue
            # Risse
            crack_n = max(1, fw * fh // (14 if weathered else 40))
            if kind.startswith("klein") or kind == "michael":
                crack_n = fw * fh // 90                                 # kleine und Michael: sauberer, kaum Risse
            for _ in range(crack_n):
                cx, cy = rng.integers(0, fw), rng.integers(0, fh)
                for _ in range(rng.integers(2, 7 if weathered else 5)):
                    if 0 <= cy < fh and 0 <= cx < fw:
                        px[cy, cx] = np.array(pal["dark"]) * (0.7 if weathered else 1.0) + rng.normal(0, 4, 3)
                    cx += rng.integers(-1, 2); cy += 1
            if kind in ("engel", "michael") and not weathered and fname in ("top", "front", "east", "west"):
                moss = rng.random((fh, fw)) < ((0.10 if fname == "top" else 0.03) * (0.5 if kind == "michael" else 1.0))
                px[moss] = np.array(pal["moss"]) + rng.normal(0, 6, (moss.sum(), 3))
            if weathered:
                px = weather(px, fname, rng, kind)
            if kind == "michael" and finish and finish.startswith("wunde"):   # TP13 (0.72): Lichtrisse je HP-Stufe
                px = michael_wounds(px, part.name, fname, style, u, v, fw, fh, int(finish[5:]),
                                    next((i for i, bb in enumerate(part.boxes) if bb is b), -1))
            img[v:v + fh, u:u + fw, :3] = np.clip(px, 0, 255)
            img[v:v + fh, u:u + fw, 3] = 255

# Makellose Fassungen fuer die Kathedralen (Phase 6.2)
MARBLE = np.array((236, 232, 222), float)
GOLD = np.array((222, 178, 58), float)
GOLD_DARK = np.array((176, 132, 36), float)
OBSIDIAN = np.array((26, 23, 30), float)
EMBER = np.array((255, 64, 24), float)
EMBER_DARK = np.array((150, 22, 12), float)
GOLD_STYLES = {"hair", "curls", "armor", "blade", "horn"}

def finish_paint(px, base, fname, style, rng, kind, finish, pal):
    """Ohne Risse, Moos und Flechten. Helligkeitsverlauf und Muster der Grundfassung bleiben erhalten."""
    fh, fw = px.shape[:2]
    rel = (px.mean(axis=2, keepdims=True) - base.mean()) / 255.0          # Muster als Abweichung vom Grundton
    yy, xx = np.mgrid[0:fh, 0:fw]
    if finish == "heaven":
        out = MARBLE + rel * 160.0 + rng.normal(0, 2.0, (fh, fw, 1))
        # feine graue Marmoradern
        veins = ((xx * 2 + yy * 3 + rng.integers(0, 7)) % 17 == 0) & (rng.random((fh, fw)) < 0.5)
        out[veins] -= 26
        if style in ("hair", "curls") and fname != "bottom":
            band = (yy == fh // 2)                                              # ein Haarband
            out[band] = GOLD + rng.normal(0, 6, (band.sum(), 3))
        if style == "armor" and fname in ("front", "back", "east", "west"):
            trim = (yy == 0) | (yy == fh - 1)                                   # Ruestung: Kanten
            out[trim] = GOLD + rng.normal(0, 6, (trim.sum(), 3))
        if style == "blade" and fname in ("front", "back"):
            edge = (xx == fw // 2)                                               # Schneide
            out[edge] = GOLD + rng.normal(0, 5, (edge.sum(), 3))
        if style == "horn":
            tip = yy >= fh - 1
            out[tip] = GOLD + rng.normal(0, 6, (tip.sum(), 3))
        if style == "wing" and fname in ("front", "back"):
            rim = (yy == 0)                                                     # nur die Oberkante der Fluegel
            out[rim] = GOLD_DARK + rng.normal(0, 5, (rim.sum(), 3))
        if style in ("robe", "cloth", "hood") and fname in ("front", "back", "east", "west"):
            hem = yy >= fh - 1                                                  # goldener Saum
            out[hem] = GOLD + rng.normal(0, 5, (hem.sum(), 3))
        dark = px.mean(axis=2) < np.array(pal["dark"]).mean() + 12               # Augen, Mund: sanftes Grau statt Schwarz
        out[dark] = np.array((150, 146, 140)) + rng.normal(0, 4, (dark.sum(), 3))
        return out
    # Hoelle: polierter Schwarzstein, oben glaenzend, glutrote Augen und Akzente
    out = OBSIDIAN + rel * 90.0 + rng.normal(0, 2.5, (fh, fw, 1))
    if fname == "top":
        out += 14
    eye = np.all(np.abs(px - np.array(pal.get("eye", (999, 999, 999)))) < 30, axis=2)
    out[eye] = EMBER + rng.normal(0, 6, (eye.sum(), 3))
    if style in ("horn", "claw", "hoof"):
        tip = yy >= fh - max(1, fh // 3) if fname != "top" else np.zeros((fh, fw), bool)
        out[tip] = EMBER_DARK + rng.normal(0, 6, (tip.sum(), 3))
    if style == "membrane":
        vein = (xx % 6 == 0) & (fname in ("front", "back"))
        out[vein] = EMBER_DARK * 0.7 + rng.normal(0, 5, (vein.sum(), 3))
    # wenige gluehende Adern
    for _ in range(max(0, fw * fh // 260)):
        cx, cy = rng.integers(0, fw), rng.integers(0, fh)
        for _ in range(rng.integers(2, 5)):
            if 0 <= cy < fh and 0 <= cx < fw:
                out[cy, cx] = EMBER_DARK + rng.normal(0, 8, 3)
            cx += rng.integers(-1, 2); cy += 1
    return out

def weather(px, fname, rng, kind):
    """Verwahrlost: Schmutzschlieren, Moospolster (oben dicht), Flechten."""
    fh, fw = px.shape[:2]
    gray = px.mean(axis=2, keepdims=True)
    px = (px * 0.55 + gray * 0.45) * 0.86                       # entsaettigt, dunkler
    nether = kind == "teufel"
    if nether:
        px = px + np.array([8, 2, 0])                            # roetlicher Russ
    # Schmutzschlieren nach unten
    if fname in ("front", "back", "east", "west"):
        for _ in range(max(1, fw // 3)):
            x = rng.integers(0, fw); y0 = rng.integers(0, max(1, fh // 2)); ln = rng.integers(1, fh + 1)
            px[y0:y0 + ln, x] *= 0.78
    # Moos als organische Flecken; oben und an Oberkanten am dichtesten
    noise = gaussian_filter(rng.random((fh + 4, fw + 4)), 1.1)[2:-2, 2:-2]
    noise = (noise - noise.min()) / (np.ptp(noise) + 1e-6)
    yy = np.mgrid[0:fh, 0:fw][0] / max(fh - 1, 1)
    if fname == "top":
        dens = np.full((fh, fw), 0.50 if kind == "engel" else 0.40)
    elif fname == "bottom":
        dens = np.full((fh, fw), 0.05)
    else:
        dens = (0.05 + 0.35 * (1 - yy) ** 3 + 0.10 * (yy > 0.85)) * (1.0 if kind == "engel" else 0.75)   # oben viel, am Fuss etwas
    moss = noise > (1 - dens)
    if nether:
        # zusammenhaengende Polster: meist Karmesin, in manchen Flecken Wirrnyzel
        n2 = gaussian_filter(rng.random((fh + 6, fw + 6)), 2.0)[3:-3, 3:-3]
        n2 = (n2 - n2.min()) / (np.ptp(n2) + 1e-6)
        warped = n2 > 0.78
        for mask, pal_ in ((moss & ~warped, CRIMSON), (moss & warped, WARPED)):
            cols = np.array(pal_, float)[rng.integers(0, len(pal_), mask.sum())]
            px[mask] = cols + rng.normal(0, 4, (mask.sum(), 3))
        if fname in ("front", "back", "east", "west"):
            # Trauerranken haengen hier und da von den Oberkanten herab
            for _ in range(max(0, fw // 7)):
                x = rng.integers(0, fw); ln = min(fh, rng.integers(2, max(3, fh // 2 + 1)))
                col = np.array(VINES[rng.integers(0, len(VINES))], float)
                px[0:ln, x] = col + rng.normal(0, 5, (ln, 3))
    else:
        cols = np.array(MOSS, float)[rng.integers(0, len(MOSS), moss.sum())]
        px[moss] = cols + rng.normal(0, 5, (moss.sum(), 3))
    # Flechten (Oberwelt) bzw. Pilzlicht und Glut (Nether): kleine helle Punkte
    specks = NETHER_SPECKS if nether else LICHEN
    lich = (rng.random((fh, fw)) < ((0.008 if nether else 0.05) if fname != "bottom" else 0.01)) & ~moss
    cols = np.array(specks, float)[rng.integers(0, len(specks), lich.sum())]
    px[lich] = cols + rng.normal(0, 6, (lich.sum(), 3))
    return px

# ====================================================================== Java-Code
def jf(x):
    s = f"{x:.4f}".rstrip("0").rstrip(".")
    return (s if s not in ("-0", "") else "0") + "F"

def java_model(cls, kind, root):
    lines, broken = [], []
    def emit(p, parent_var, path, var):
        if p is not root:
            cubes = "CubeListBuilder.create()" + "".join(
                f"\n                .texOffs({b['uv'][0]}, {b['uv'][1]}).addBox({', '.join(jf(c) for c in b['o'] + b['s'])})"
                for b in p.boxes)
            pose = f"PartPose.offsetAndRotation({', '.join(jf(c) for c in p.pivot + p.rot)})"
            lines.append(f"        PartDefinition {var} = {parent_var}.addOrReplaceChild(\"{p.name}\", {cubes},\n                {pose});")
            if p.broken: broken.append(path)
        for c in p.children:
            emit(c, var, path + [c.name], f"{var}_{c.name}" if p is not root else c.name)
    emit(root, None, [], "root")
    body = "\n".join(lines)
    broken_java = ",\n                ".join("root" + "".join(f".getChild(\"{n}\")" for n in path) for path in broken)
    return f"""package de.patrick.forgottenruins.client;

import de.patrick.forgottenruins.ForgottenRuins;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Automatisch erzeugt (tools/gen_models.py) - Statue "{kind}" mit {len(VARIANTS[kind])} Varianten (v0..v{len(VARIANTS[kind]) - 1}).
 * Statuen haben keine Animation; setupAnim blendet nur die gewaehlte Variante ein und
 * versteckt bei verwahrlosten Statuen die abgebrochenen Teile.
 */
public class {cls} extends EntityModel<StatueRenderState> {{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ForgottenRuins.id("{kind}"), "main");

    private final ModelPart[] variants;
    private final ModelPart[] broken;

    public {cls}(ModelPart root) {{
        super(root);
        this.variants = new ModelPart[] {{{", ".join(f'root.getChild("v{i}")' for i in range(len(VARIANTS[kind])))}}};
        this.broken = new ModelPart[] {{
                {broken_java}}};
    }}

    @Override
    public void setupAnim(StatueRenderState state) {{
        super.setupAnim(state);
        for (int i = 0; i < this.variants.length; i++) this.variants[i].visible = i == state.variant;
        for (ModelPart part : this.broken) part.visible = !state.weathered;
    }}

    public static LayerDefinition createBodyLayer() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
{body}
        return LayerDefinition.create(mesh, {TEX}, {TEX});
    }}
}}
"""

# ====================================================================== Vorschau
def rotm(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx

def face_frames(b):
    """Je Flaeche: (Texturrechteck, Ursprung, u-Richtung, v-Richtung) im Modellraum - wie Minecraft die Box bemalt."""
    (x0, y0, z0), (w, h, d) = b["o"], b["s"]
    x1, y1, z1 = x0 + w, y0 + h, z0 + d
    fr = face_rects(b)
    return [
        (fr["front"], (x0, y0, z0), (w, 0, 0), (0, h, 0)),
        (fr["back"], (x1, y0, z1), (-w, 0, 0), (0, h, 0)),
        (fr["east"], (x0, y0, z1), (0, 0, -d), (0, h, 0)),
        (fr["west"], (x1, y0, z0), (0, 0, d), (0, h, 0)),
        (fr["top"], (x0, y0, z1), (w, 0, 0), (0, 0, -d)),
        (fr["bottom"], (x0, y1, z0), (w, 0, 0), (0, 0, d)),
    ]

def collect_quads(p, img, weathered, M=np.eye(3), T=np.zeros(3), out=None):
    """Zerlegt jede Flaeche in ihre Texel, damit die Vorschau die echte Textur zeigt."""
    out = [] if out is None else out
    if weathered and p.broken: return out
    R = rotm(*p.rot); M2 = M @ R; T2 = T + M @ np.array(p.pivot, float)
    for b in p.boxes:
        for (u, v, fw, fh), o, du, dv in face_frames(b):
            if fw <= 0 or fh <= 0: continue
            o, du, dv = np.array(o, float), np.array(du, float) / fw, np.array(dv, float) / fh
            for j in range(fh):
                for i in range(fw):
                    a = o + du * i + dv * j
                    q = np.array([a, a + du, a + du + dv, a + dv])
                    q = (M2 @ q.T).T + T2
                    out.append((q, img[v + j, u + i, :3] / 255.0))
    for ch in p.children: collect_quads(ch, img, weathered, M2, T2, out)
    return out

def preview(kind, root, imgs, path):
    import matplotlib; matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    n = len(root.children)
    fig = plt.figure(figsize=(16, 4.4 * n))
    light = np.array([0.5, -0.6, 0.65]); light /= np.linalg.norm(light)
    cols_spec = [(False, -55, "Kirche"), (False, 125, "Kirche, hinten"), (True, -55, "verwahrlost"), (True, 125, "verwahrlost, hinten")]
    for i, var in enumerate(root.children):
        cache = {}
        for j, (weathered, az, label) in enumerate(cols_spec):
            if weathered not in cache:
                cache[weathered] = collect_quads(var, imgs[weathered], weathered)
            quads = cache[weathered]
            ax = fig.add_subplot(n, 4, i * 4 + j + 1, projection="3d")
            polys, cols = [], []
            for quad, col in quads:
                pts = np.stack([quad[:, 0], quad[:, 2], -quad[:, 1]], axis=1)
                nrm = np.cross(pts[1] - pts[0], pts[3] - pts[0]); nl = np.linalg.norm(nrm)
                sh = 0.5 + 0.5 * abs(np.dot(nrm / nl, light)) if nl > 0 else 0.8
                polys.append(pts); cols.append(np.clip(col * sh, 0, 1))
            ax.add_collection3d(Poly3DCollection(polys, facecolors=cols, edgecolors="none", linewidths=0))
            ax.set_xlim(-15, 15); ax.set_ylim(-15, 15); ax.set_zlim(-24, 18)
            ax.set_box_aspect((30, 30, 42)); ax.view_init(10, az); ax.axis("off")
            title = VARIANTS[kind][i].__doc__.split(":")[1].split(",")[0].strip().rstrip(".")
            ax.set_title(f"v{i} {title}\n{label}" if j == 0 else label, fontsize=10)
    plt.tight_layout(); plt.savefig(path, dpi=70, facecolor="#dcdcdc")
    plt.close(fig)

if __name__ == "__main__":
    out = sys.argv[1]
    for k, (kind, cls) in enumerate((("engel", "EngelModel"), ("teufel", "TeufelModel"))):
        root = build(kind)
        used = pack(root)
        imgs = {}
        for weathered in (False, True):
            img = np.zeros((root.tex, root.tex, 4), np.uint8)
            paint(img, kind, root, weathered, seed=7 + k)    # gleiche Grundtextur, verwahrlost darueber
            imgs[weathered] = img
            Image.fromarray(img, "RGBA").save(f"{out}/{kind}{'_weathered' if weathered else ''}.png")
        open(f"{out}/{cls}.java", "w").write(java_model(cls, kind, root))
        preview(kind, root, imgs, f"{out}/{kind}_vorschau.png")
        print(kind, "ok, Textur genutzt bis Zeile", used)
