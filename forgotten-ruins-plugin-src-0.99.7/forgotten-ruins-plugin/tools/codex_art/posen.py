"""Posen, Blickrichtung und Hintergrund je Codex-Figur (0.45.5).

Jede Figur steht anders als im Spiel: andere Drehung (mal nach links, mal nach rechts), eigene Haltung und ein
eigener Hintergrund. Die Spielmodelle bleiben unveraendert; die Posen gelten nur fuer die Zeichnungen.

Format je Eintrag: (Modell, Variante, Drehung um die Hochachse, Hintergrund, Pose) – Pose siehe render.apply_pose.
Schulterpunkte der Engel: rechts (-6.2, -5, 0), links (6.2, -5, 0); Engel v3 (-6.2, -4.5, 0) / (6.2, -4.5, 0).
"""

R_SH = (-6.2, -5, 0)
L_SH = (6.2, -5, 0)

FIGURES = {
    # ------------------------------------------------------------------ Engel
    # Michael (0.46.3, nach Patricks Vorlage: Ritter): Schwert tief schraeg nach aussen gesenkt, Schild vor dem Koerper,
    # breiter Stand, Fluegel eng angelegt
    "michael": ("michael", 0, -0.3, "kloster", {
        "right_arm": (0.0, 0, 0.45), "right_forearm": (0.6, 0, 0), "sword": (2.0, 0, 0.3),
        "left_arm": (-0.3, 0, 0.1),
        "right_leg": (-0.15, 0, 0.14), "left_leg": (0.12, 0, -0.14),
        "right_wing": (0, 0.8, 0.15), "left_wing": (0, -0.8, -0.15)}),
    # Uriel (0.46.3): Haltung wie die Statue im Spiel (Bild aus 0.45.4)
    "uriel": ("engel", 0, -0.32, "kathedrale", {}),
    # Azrael: Kopf tief gesenkt, Fluegel um sich geschlungen, leicht vorgebeugt
    "azrael": ("engel", 1, -0.6, "friedhof", {
        "head": (0.55, 0, 0), "_root": (0.12, 0, 0),
        "right_wing": (0, -0.55, 0.1), "left_wing": (0, 0.55, -0.1)}),
    # Jophiel: Schwert nach vorn gesenkt, Fluegel ausgebreitet
    "jophiel": ("engel", 2, 0.35, "himmel", {
        "_group": [(("right_arm", "right_forearm", "sword"), R_SH, (-0.5, 0, 0))],
        "right_wing": (0, 0.45, -0.35), "left_wing": (0, -0.45, 0.35),
        "head": (-0.15, 0.3, 0)}),
    # Raphael (0.46.3): Haltung wie die Statue im Spiel (Bild aus 0.45.4)
    "raphael": ("engel", 3, -0.32, "kreuzgang", {}),
    # Gabriel: Posaune zum Himmel geblasen, Kopf weit zurueck
    "gabriel": ("engel", 4, 0.55, "glockenturm", {
        "_group": [(("head", "trumpet", "right_arm", "right_forearm", "left_arm", "left_forearm", "hands"),
                    (0, -5, 0), (-0.4, 0, 0))],
        "right_wing": (0.2, 0.45, -0.45), "left_wing": (0.2, -0.45, 0.45)}),
    # Camael: Hellebarde zum Stoss nach vorn, vorgebeugt
    "camael": ("engel", 5, -0.5, "altar", {
        "_group": [(("right_arm", "right_forearm"), R_SH, (-0.9, 0, 0))],
        "_root": (0.1, 0, 0), "head": (-0.15, 0, 0),
        "right_wing": (0, -0.25, 0.05), "left_wing": (0, 0.25, -0.05)}),

    # ------------------------------------------------------------------ Teufel
    # Behemoth (0.46.4, nach Patricks Vorlage): Axt ueber dem Kopf nach hinten ausgeholt, linker Arm haengt,
    # Maul offen, breiter Stand
    "behemoth": ("behemoth", 0, 0.6, "nether", {
        "right_arm": (-3.0, 0, 0), "right_forearm": (0.3, 0, 0), "axe": (0.8, -0.9, 0),
        "left_arm": (0.15, 0, -0.3), "left_forearm": (0.8, 0, 0),
        "jaw": (0.4, 0, 0), "head": (-0.15, 0, 0),
        "right_leg": (0, 0, 0.08), "left_leg": (0, 0, -0.08)}),
    # Asmoday: geduckt, Klauen weit gespreizt
    "asmoday": ("teufel", 0, -0.5, "lavasee", {
        "right_arm": (-0.6, 0, 0.9), "left_arm": (-0.6, 0, -0.9),
        "right_forearm": (-0.5, 0, 0), "left_forearm": (-0.5, 0, 0),
        "body": (0.25, 0, 0), "head": (-0.35, 0, 0),
        "right_leg": (-0.3, 0, 0.15), "left_leg": (-0.3, 0, -0.15),
        "right_shin": (0.45, 0, 0), "left_shin": (0.45, 0, 0)}),
    # Aym (0.46.3): Haltung wie die Statue im Spiel (Bild aus 0.45.4)
    "aym": ("teufel", 1, 0.5, "feuer", {}),
    # Amon: beide Arme zur Beschwoerung erhoben, Kopf zurueck
    "amon": ("teufel", 2, -0.3, "festung", {
        "right_arm": (-2.5, 0, 0.35), "left_arm": (-2.5, 0, -0.35),
        "right_forearm": (0.3, 0, 0), "left_forearm": (0.3, 0, 0),
        "head": (-0.45, 0, 0),
        "right_wing": (0, 0.4, -0.3), "left_wing": (0, -0.4, 0.3)}),
    # Focalor: Dreizack zum Stoss vorgestreckt, vorgebeugt
    "focalor": ("teufel", 3, 0.55, "seelensand", {
        "right_arm": (-1.1, 0, 0), "right_forearm": (0.5, 0, 0),
        "left_arm": (-0.4, 0, -0.5), "body": (0.2, 0, 0), "head": (-0.2, 0, 0),
        "right_wing": (0, 0.35, -0.25), "left_wing": (0, -0.35, 0.25)}),
    # Morax: Keule ueber dem Kopf zum Schlag
    "morax": ("teufel", 4, -0.55, "karmesinwald", {
        "right_arm": (-2.4, 0, 0.15), "right_forearm": (-0.5, 0, 0),
        "left_arm": (-0.9, 0, -0.4), "head": (-0.25, 0, 0),
        "right_leg": (-0.35, 0, 0), "right_shin": (0.35, 0, 0)}),
    # Malphas: Flasche zum Trinkspruch erhoben, Kopf schief
    "malphas": ("teufel", 5, 0.3, "hoellentor", {
        "right_arm": (-1.9, 0, 0.3), "right_forearm": (-0.2, 0, 0),
        "left_arm": (0.1, 0, -0.5), "head": (0, 0.3, 0.3),
        "right_wing": (0, 0.45, -0.25), "left_wing": (0, -0.45, 0.25)}),
}
