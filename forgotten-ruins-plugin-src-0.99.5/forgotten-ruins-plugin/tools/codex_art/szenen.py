"""Szenen fuer die Codex-Zeichnungen (0.46): Figur in Pose plus Requisiten aus Bloecken, gemeinsam gerendert.

Jede Szene liefert: Scene, Kamera (yaw, pitch), 2D-Zusatz fuer die Tinte (ink_bg: 'rahmen', 'nachthimmel' ...),
Tonwert der Schraffur. Koordinaten wie in gen_models: Pixel (16 = 1 Block), y nach unten, Boden der Figur bei y=24,
Vorderseite der Figur = -z (zur Kamera bei yaw 0).

Farben steuern nur die Helligkeit der Schraffur: hell = wenig Striche, dunkel = dicht schraffiert.
"""
import math
import render as R

STONE = (205, 200, 190)
STONE_D = (150, 146, 140)
DARK = (60, 50, 44)
WOOD = (150, 112, 74)
WOOD_D = (92, 66, 44)
ROOF = (110, 78, 60)
LEAF = (96, 130, 80)
GRASS = (170, 190, 140)
RED = (200, 60, 30)


def figure_only(scene):
    """Kopie der Szene nur mit der Hauptfigur (ohne Requisiten und ohne Nebenfiguren mit fit=False wie Gabriels Chor)."""
    sc = R.Scene()
    for f, isf, ft in zip(scene.faces, scene.is_fig, scene.fit):
        if isf and ft:
            sc.faces.append(f); sc.fit.append(True); sc.is_fig.append(True)
    return sc


class Plan:
    """margin: Rand um die Figur(en) – groesser = mehr Umgebung im Bild. shift: Figur verschieben (Anteil der Bildbreite/-hoehe).
    Der Ausschnitt richtet sich nur nach den Figuren; Requisiten werden am Rahmen abgeschnitten."""

    def __init__(self, scene, yaw=0.0, pitch=0.1, bg="rahmen", tone=1.0, margin=0.2, shift=(0.0, 0.0), detail=0.6,
                 pix_bg="kloster"):
        self.scene, self.yaw, self.pitch, self.bg, self.tone, self.margin = scene, yaw, pitch, bg, tone, margin
        self.shift, self.detail, self.pix_bg = shift, detail, pix_bg
        scene.fit = [f and isf for f, isf in zip(scene.fit, scene.is_fig)]   # Nebenfiguren mit fit=False bleiben aussen vor


def floor(sc, y=24, x0=-160, x1=160, z0=-120, z1=160, color=STONE, tile=16, seed=1):
    """Boden aus Platten (Fugen durch abwechselnde Helligkeit), zaehlt nicht fuer den Ausschnitt."""
    i = 0
    for x in range(x0, x1, tile):
        for z in range(z0, z1, tile):
            c = color if (x // tile + z // tile) % 2 == 0 else tuple(int(v * 0.93) for v in color)
            sc.add_box(x, y, z, tile, 2, tile, c, fit=False, seed=seed + i)
            i += 1


# ====================================================================== Engel
def michael():
    """Vor einem Tor, frontal, Schwertspitze auf dem Boden, Schild nach vorn."""
    sc = R.Scene()
    floor(sc, color=STONE)
    # Tor: zwei Pfeiler, Treppenbogen, dunkles Tor aus Brettern
    z = 26
    rows = [(-84, 30), (-92, 24), (-100, 14), (-108, 0)]          # (Unterkante der Reihe, halbe Oeffnung)
    for sx in (-1, 1):
        sc.add_box(-44 if sx < 0 else 30, -84, z, 14, 108, 14, STONE_D, seed=sx)
    for i in range(1, len(rows)):
        y, half = rows[i]
        for sx in (-1, 1):
            x0, x1 = (-44, -half) if sx < 0 else (half, 44)
            sc.add_box(x0, y, z, x1 - x0, 8, 14, STONE_D, seed=10 + i * 2 + sx)
    sc.add_box(-44, -116, z - 2, 88, 8, 18, STONE)                  # Gesims
    # Torfluegel: Bretter bis unter den Bogen
    for i in range(6):
        x = -30 + i * 10
        top = -84
        for y, half in rows[1:]:
            if abs(x + 5) < half:
                top = y
        sc.add_box(x, top, z + 10, 10, 24 - top, 3, WOOD_D if i % 2 else DARK)
    for y in (-60, -10):
        sc.add_box(-30, y, z + 9, 60, 4, 1, (40, 36, 34))
    sc.add_figure("michael", 0, pose={
        # rechter Arm gestreckt nach unten, Schwert mit der Spitze auf den Boden
        "right_arm": (0.25, 0, 0.12), "right_forearm": (0.1, 0, 0),
        "left_arm": (-1.0, 0, -0.15), "left_forearm": (-0.3, 0, 0),
        "right_wing": (0, 0.25, -0.1), "left_wing": (0, -0.25, 0.1)}, pos=(0, 0, -6))
    return Plan(sc, yaw=0.0, pitch=0.12, tone=0.5, margin=0.1, shift=(0.0, 0.03), detail=0.6, pix_bg="himmel")


def uriel():
    """Betet in einer Kirche: Blick ueber seine Schulter zum Altar, dahinter ein grosses Kirchenfenster, Saeulen."""
    sc = R.Scene()
    floor(sc, color=STONE)
    wz = 80
    # Chorwand mit grossem Spitzbogenfenster (Treppenbogen, Masswerk)
    sc.add_box(-140, -170, wz, 280, 194, 10, STONE)
    rows = [(-150, 26), (-158, 20), (-164, 12), (-168, 4)]
    sc.add_box(-26, -150, wz - 1, 52, 120, 1, (70, 74, 96))
    for y, half in rows[1:]:
        sc.add_box(-half, y, wz - 1, 2 * half, 8, 1, (70, 74, 96))
    for x in (-10, 8):
        sc.add_box(x, -160, wz - 2, 2, 130, 1, STONE_D)                  # Fensterpfosten
    for y in (-120, -80):
        sc.add_box(-26, y, wz - 2, 52, 2, 1, STONE_D)
    # zwei Saeulen
    for sx in (-1, 1):
        x = sx * 64 - 8
        sc.add_box(x, -170, wz - 30, 16, 194, 16, STONE_D)
        sc.add_box(x - 4, -116, wz - 34, 24, 6, 24, STONE)
        sc.add_box(x - 4, 16, wz - 34, 24, 8, 24, STONE)
    # Altarstufen, Altar mit Tuch, Kreuz und Kerzen
    sc.add_box(-60, 18, 20, 120, 6, 60, STONE_D)
    sc.add_box(-50, 12, 30, 100, 6, 50, STONE)
    sc.add_box(-26, -14, 46, 52, 26, 20, STONE_D)
    sc.add_box(-28, -17, 44, 56, 3, 24, (236, 232, 222))
    sc.add_box(-26, -14, 43, 52, 14, 1, (150, 40, 40))                  # Antependium
    sc.add_box(-2, -56, 54, 4, 39, 4, (190, 150, 60))
    sc.add_box(-12, -46, 54, 24, 4, 4, (190, 150, 60))
    for x in (-18, 14):
        sc.add_box(x, -27, 54, 4, 10, 4, (236, 232, 222))
        sc.add_box(x + 0.5, -31, 54.5, 3, 4, 3, RED, glow=0.9)
    # vorderste Bank links im Bild
    sc.add_box(-110, 10, -40, 60, 4, 10, WOOD)
    sc.add_box(-110, 0, -32, 60, 14, 3, WOOD_D)
    sc.add_figure("engel", 0, pose={"head": (0.35, 0, 0)}, pos=(8, 0, -6), yaw=math.pi - 0.35, ground=24)
    return Plan(sc, yaw=0.5, pitch=0.12, tone=0.55, margin=0.27, shift=(0.22, 0.17))


def azrael():
    """Auf dem First eines Hauses, darunter Daecher des Dorfes (Ausschnitt), Nacht."""
    sc = R.Scene()

    def house(x, z, w, d, h, roof_steps, seed):
        sc.add_box(x, 24 - h, z, w, h, d, (210, 196, 170), seed=seed)
        for i in range(0, h, 12):
            sc.add_box(x - 0.5, 24 - h + i, z - 0.5, 1, 6, d + 1, WOOD_D) if i % 24 == 0 else None
        # Treppen-Satteldach entlang x
        for i in range(roof_steps):
            sc.add_box(x - 2 + i * 6, 24 - h - 6 * (i + 1), z - 3, w + 4 - i * 12, 6, d + 6, ROOF, seed=seed + i)
        # Fenster
        for fx in (x + w * 0.25, x + w * 0.65):
            sc.add_box(fx, 24 - h + h * 0.35, z - 1, 8, 10, 1, (40, 36, 34))
    # Haupthaus, auf dessen First Azrael steht
    house(-40, -10, 80, 40, 40, 6, 1)
    top = 24 - 40 - 6 * 6
    sc.add_box(22, top - 10, 10, 8, 26, 8, STONE_D)                    # Schornstein
    # Nachbarhaeuser tiefer und weiter hinten / vorn (Ausschnitt)
    house(-150, 50, 70, 40, 34, 5, 10)
    house(70, 60, 80, 40, 30, 6, 20)
    house(-140, -90, 60, 30, 26, 4, 30)
    house(90, -80, 60, 30, 24, 4, 40)
    sc.add_box(-170, 24, -130, 340, 2, 260, (120, 116, 100), fit=False)
    sc.add_figure("engel", 1, pose={"head": (0.3, -0.3, 0), "_root": (0.05, 0, 0),
                                    "right_wing": (0, 0.35, -0.2), "left_wing": (0, -0.35, 0.2)},
                  pos=(0, top - 24 + 1, 10), yaw=0.5)
    return Plan(sc, yaw=-0.45, pitch=0.3, bg="nachthimmel", tone=0.6, margin=0.28, shift=(0.06, -0.12), pix_bg="nacht")


def jophiel():
    """Von der Seite: kniet einbeinig vor einem Altar, das Schwert vor sich als Stuetze."""
    sc = R.Scene()
    floor(sc, color=STONE)
    # Altar links im Bild (Figur schaut nach links)
    ax = -40
    sc.add_box(ax - 11, -4, -14, 22, 28, 28, STONE_D)
    sc.add_box(ax - 13, -7, -16, 26, 3, 32, (232, 228, 218))
    sc.add_box(ax - 2, -36, -2, 4, 29, 4, WOOD_D)
    sc.add_box(ax - 8, -28, -2, 16, 4, 4, WOOD_D)
    for z in (-12, 10):
        sc.add_box(ax - 2, -14, z, 4, 7, 4, (236, 232, 222))                 # Kerzen
        sc.add_box(ax - 1.5, -18, z + 0.5, 3, 4, 3, RED, glow=0.9)
    # Stufe vor dem Altar
    sc.add_box(ax - 20, 20, -24, 40, 4, 48, STONE_D)
    pose = {
        "_split": [("right_leg", 6.5, "right_shin"), ("left_leg", 6.5, "left_shin")],
        # einbeinig kniend: linkes Bein vorn (Oberschenkel waagrecht), rechtes Knie am Boden
        "left_leg": (-1.5, 0, 0), "left_shin": (1.5, 0, 0),
        "right_leg": (0.0, 0, 0), "right_shin": (1.57, 0, 0),
        "head": (0.45, 0, 0),
        # beide Haende am Knauf, Klinge senkrecht auf den Boden gestellt
        "right_arm": (-0.9, 0, 0), "sword": (3.25, 0, 0),
        "left_arm": (-0.9, 0, -0.2),
        "right_wing": (0, -0.6, 0), "left_wing": (0, 0.6, 0)}
    sc.add_figure("diener_engel", 2, pose=pose, pos=(10, 0, 0), yaw=math.pi / 2, ground=24)
    return Plan(sc, yaw=-0.75, pitch=0.14, tone=0.8, margin=0.08, shift=(0.1, 0.03))


def raphael():
    """Schwebt durch einen Garten (leicht von vorn): Rosenbogen, Hecken mit Blueten, Brunnen, Baum, Beete, Zaun."""
    sc = R.Scene()
    sc.add_box(-200, 24, -160, 400, 2, 360, GRASS, fit=False)
    for i in range(-12, 12):                                              # Weg
        sc.add_box(-10, 23, i * 16, 20, 1, 15, STONE)
    # Rosenbogen hinter ihm ueber dem Weg
    for sx in (-1, 1):
        sc.add_box(sx * 44 - 3, -50, 130, 6, 74, 6, WOOD_D)
        for y in range(-46, 20, 10):
            sc.add_box(sx * 44 - 5, y, 129, 10, 5, 8, LEAF)
            sc.add_box(sx * 44 - 6 + (y % 3), y + 1, 128, 3, 3, 1, RED)     # Rosen
    sc.add_box(-47, -58, 129, 94, 8, 8, LEAF)
    for x in (-36, -18, 0, 18, 32):
        sc.add_box(x, -57, 128, 3, 3, 1, RED)
    # Hecken links/rechts mit Blueten
    for z in (80, 110):
        for i in range(-7, 7):
            if abs(i * 28 + 13) < 50:
                continue
            sc.add_box(i * 28, 0, z, 26, 24, 14, (130, 160, 110), seed=abs(i) + z)
            sc.add_box(i * 28 + 6, 2, z - 1, 3, 3, 1, (230, 220, 120))
            sc.add_box(i * 28 + 16, 8, z - 1, 3, 3, 1, (230, 120, 160))
    # Brunnen rechts, Baum links
    sc.add_box(60, 12, 10, 44, 12, 44, STONE_D)
    sc.add_box(64, 10, 14, 36, 2, 36, (110, 140, 190))
    sc.add_box(78, -16, 28, 8, 26, 8, STONE_D)
    sc.add_box(70, -20, 20, 24, 4, 24, STONE)
    sc.add_box(-80, -40, 30, 8, 64, 8, WOOD_D)
    sc.add_box(-104, -84, 14, 56, 46, 40, LEAF)
    # Beete vorn mit Blumen
    for sx in (-1, 1):
        x0 = 30 if sx > 0 else -90
        sc.add_box(x0, 20, -40, 60, 4, 24, (110, 80, 60))
        for j in range(5):
            sc.add_box(x0 + 4 + j * 12, 12, -32, 2, 8, 2, LEAF)
            sc.add_box(x0 + 3 + j * 12, 9, -33, 4, 4, 4, (230, 120, 160) if j % 2 else (230, 220, 120))
    # Schatten weit unter ihm (er schwebt)
    sc.add_box(-12, 22.5, -8, 24, 0.5, 16, (30, 36, 30))
    sc.add_figure("engel", 3, pose={"_root": (0.12, 0, 0), "head": (-0.2, 0, 0),
                                    "right_wing": (0.35, 0.3, -0.35), "left_wing": (0.35, -0.3, 0.35)},
                  pos=(0, -26, 0), yaw=math.pi / 2 - 0.6)
    return Plan(sc, yaw=0.45, pitch=0.25, tone=0.6, margin=0.24, shift=(0.0, -0.12), pix_bg="himmel")


def gabriel():
    """Gabriel vorn mit der Posaune, dahinter der Chor: weitere Gabriels, gleich gross, in Reihen auf Stufen."""
    sc = R.Scene()
    floor(sc, color=STONE)
    for i in range(3):                                                     # Chorstufen
        sc.add_box(-140, 24 - 14 * (i + 1), 20 + i * 26, 280, 14 * (i + 1), 26, STONE_D if i % 2 else STONE)
    sc.add_box(-140, -140, 100, 280, 164, 8, STONE, fit=False)
    for x in (-100, -40, 20, 80):                                          # Fenster der Rueckwand
        sc.add_box(x, -126, 99, 20, 46, 1, (70, 74, 96))
    blow = {"_group": [(("head", "trumpet", "right_arm", "right_forearm", "left_arm", "left_forearm", "hands"),
                        (0, -5, 0), (-0.35, 0, 0))]}
    for row in range(3):
        n = 3
        for j in range(n):
            x = (j - (n - 1) / 2) * 44 + (22 if row % 2 else 0) - 11
            pose = dict(blow)
            pose["right_wing"] = (0, -0.25, 0.05); pose["left_wing"] = (0, 0.25, -0.05)
            sc.add_figure("engel", 4, pose=pose, pos=(x, -14 * (row + 1), 33 + row * 26), yaw=-x * 0.004,
                          seed=40 + row * 5 + j, fit=False)
    sc.add_figure("engel", 4, pose={
        "_group": [(("head", "trumpet", "right_arm", "right_forearm", "left_arm", "left_forearm", "hands"),
                    (0, -5, 0), (-0.55, 0, 0))],
        "right_wing": (0.2, 0.5, -0.45), "left_wing": (0.2, -0.5, 0.45)}, pos=(0, 0, -16), scale=1.25, ground=24)
    return Plan(sc, yaw=0.25, pitch=0.3, tone=0.6, margin=0.12, shift=(0.0, 0.1))


def camael():
    """Als Scharfrichter auf dem Schafott: Richtblock, Galgen, Treppe, Haeuser des Marktplatzes dahinter."""
    sc = R.Scene()
    sc.add_box(-260, 56, -200, 520, 2, 420, (180, 176, 166), fit=False)      # Pflaster
    for i in range(-6, 6):                                                  # Buehne
        sc.add_box(i * 16, 24, -60, 16, 6, 140, (196, 170, 130) if i % 2 else (180, 150, 112))
    for x in (-96, -40, 40, 90):
        for z in (-60, 76):
            sc.add_box(x, 30, z, 6, 26, 4, WOOD_D)
    for i in range(4):                                                      # Treppe links
        sc.add_box(-112 - i * 8, 30 + i * 7, -20, 16, 7, 40, WOOD)
    sc.add_box(-46, 6, -26, 20, 18, 20, WOOD_D)                            # Richtblock
    sc.add_box(-44, 4, -24, 16, 2, 16, WOOD)
    sc.add_box(-40, 3, -26, 4, 2, 20, DARK)
    sc.add_box(-62, 14, -30, 10, 10, 14, (140, 120, 90))                   # Korb
    sc.add_box(40, -110, 50, 8, 134, 8, WOOD_D)                            # Galgen
    sc.add_box(-30, -110, 50, 78, 8, 8, WOOD_D)
    sc.add_box(20, -102, 52, 20, 4, 4, WOOD_D)
    sc.add_box(-26, -102, 52, 2, 26, 2, (90, 80, 60))
    sc.add_box(-30, -78, 50, 10, 6, 6, (90, 80, 60))
    # Haeuser hinter dem Platz
    for i, (x, h) in enumerate(((-230, 120), (-140, 150), (-50, 130), (40, 160), (130, 120), (220, 140))):
        z = 105
        sc.add_box(x, 56 - h, z, 86, h, 40, (214, 200, 176), seed=i)
        for r in range(5):
            sc.add_box(x - 2 + r * 8, 56 - h - 8 * (r + 1), z - 3, 90 - r * 16, 8, 46, ROOF)
        for fx in (x + 14, x + 54):
            for fy in (56 - h + 24, 56 - h + 64):
                sc.add_box(fx, fy, z - 1, 14, 18, 1, (50, 44, 40))
        sc.add_box(x, 56 - h, z - 1, 86, 4, 1, WOOD_D)
    sc.add_figure("engel", 5, pose={
        "_group": [(("right_arm", "right_forearm"), (-6.2, -5, 0), (-0.55, 0.6, 0.5))],
        "left_arm": (-0.6, 0, -0.5), "head": (0.2, 0, 0),
        "right_wing": (0, -0.15, 0.05), "left_wing": (0, 0.15, -0.05)},
        pos=(10, 0, 0), yaw=-0.2)
    return Plan(sc, yaw=0.5, pitch=0.1, tone=0.6, margin=0.22, shift=(0.04, 0.08), pix_bg="himmel")


ANGELS = {"michael": michael, "uriel": uriel, "azrael": azrael, "jophiel": jophiel,
          "raphael": raphael, "gabriel": gabriel, "camael": camael}
SCENES = dict(ANGELS)
