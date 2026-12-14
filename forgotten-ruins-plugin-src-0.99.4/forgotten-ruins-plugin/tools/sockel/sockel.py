"""TP7: Sockel-Bloecke wie Buesten-Sockel (Vorlage: Gartenbueste auf Sockel). 2 Bloecke hoch, Fuss, Schaft mit
vertieftem Feld (dort steht der Name), Kapitell. Himmel: weiss mit Gold, Hoelle: schwarz/grau mit roten/orangen
Glutadern. Masse in Modellpixeln (16 = 1 Block), Mitte bei x = z = 8."""
import numpy as np

H = 32
# (x0, y0, z0, x1, y1, z1, Rolle) - Rollen: stone, stone2 (Absatz), accent (Gold/Glut), panel (Feld), frame
def boxes():
    B = []
    def sq(w, y0, y1, role):
        a = 8 - w / 2
        B.append((a, y0, a, a + w, y1, a + w, role))
    sq(18, 0, 3, "stone2")          # Fussplatte
    sq(16, 3, 5, "stone")           # Fuss
    sq(15, 5, 6, "accent")          # Zierband
    sq(14, 6, 8, "stone")           # Hohlkehle
    sq(11, 8, 23, "panel")          # Schaft (vertieftes Feld)
    # Rahmen ums Feld auf allen vier Seiten: Pfeilerkanten
    for cx in (2.5, 13.5):
        for cz in (2.5, 13.5):
            B.append((cx - 1, 8, cz - 1, cx + 1, 23, cz + 1, "frame"))
    for y0, y1 in ((8, 9), (22, 23)):                       # Querleisten oben/unten
        B.append((2.5, y0, 2.5, 13.5, y1, 13.5, "frame"))
    sq(13, 23, 24, "accent")        # Zierband unter dem Kapitell
    sq(14, 24, 26, "stone")         # Kapitell unten
    sq(16, 26, 28, "stone2")        # Kapitell Mitte
    sq(17, 28, 30, "stone")         # Deckplatte
    sq(16, 30, 32, "stone2")        # Auflage
    return B

PAL = {
    "himmel": {"stone": (236, 232, 222), "stone2": (220, 214, 202), "accent": (226, 182, 62), "panel": (206, 200, 188),
               "frame": (240, 236, 228), "text": (214, 168, 48), "glow": {"accent": 0.25, "text": 0.4}},
    "hoelle": {"stone": (52, 48, 56), "stone2": (40, 37, 44), "accent": (232, 96, 26), "panel": (66, 62, 70),
               "frame": (78, 72, 82), "text": (255, 120, 36), "glow": {"accent": 0.85, "text": 0.95, "vein": 0.9}},
}
