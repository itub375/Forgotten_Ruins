"""SH11: Vorschau der Haltungen des neuen Satan (nach python tools/gen_pack.py).
Aufruf: python tools/vorschau_satan/posen.py [Bilddatei ...]"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
import gen_pack as gp

GRUPPEN = {
    "satan_posen_thron.png": ["sitzen", "sitzen_zucken", "greifen", "anschauen", "wurf_ausholen", "wurf", "aufstehen"],
    "satan_posen_laufen.png": ["bereit", "schritt_a", "schritt_b", "absprung", "sprung", "landung"],
    "satan_angriffe_1.png": ["oben_ausholen", "oben_schlag", "seite_ausholen", "seite_mitte", "seite_schlag"],
    "satan_angriffe_2.png": ["absprung", "flug_auf", "flug_ab", "fallen", "hocke", "stampfer_heben", "stampfer"],
    "satan_angriffe_3.png": ["feuerstrahl", "beschwoerung", "saugen", "heilen"],
    "satan_korrektur_thron.png": ["sitzen", "greifen", "aufstehen", "absprung"],
    "satan_statue_posen.png": ["bereit", "statue_schrei", "statue_stampf", "statue_flug"],
    "satan_079_schlaege.png": ["bereit", "oben_vorn", "oben_ausholen", "oben_schlag", "seite_vorn", "seite_ausholen", "seite_mitte"],
    "satan_079_verletzt.png": ["horn_bruellen", "horn_knie", "horn_knie2", "arm_halten", "arm_halten2", "keule_heben"],
    "satan_korrektur_angriffe.png": ["feuerstrahl", "saugen", "stampfer_heben", "stampfer", "heilen"],
}
THRON = set(GRUPPEN["satan_posen_thron.png"])

def kulisse(pname):
    """Boden; beim Thron ein Ausschnitt so, wie er fuer Satan passen soll: Sitz 2 Bloecke hoch, Armlehnen 4 Bloecke,
    schmale Rueckenlehne (die Fluegel liegen daneben)."""
    boden = [(-2.8, 2.8, -2.8, 2.8, -0.06, 0.0, (0.30, 0.16, 0.14))]
    if pname not in THRON:
        return boden
    f, b = -0.9, 2.1                                  # Sitzkante vor den Fuessen, Vorderseite der Lehne (Bloecke)
    rot, gold = (0.42, 0.14, 0.12), (0.80, 0.62, 0.20)
    # wie im Kolosseum (0.51): Sitz 3 breit bis an die Lehne, Armlehnen je 1 Block daneben, nur duenne Platten,
    # damit die Kulisse die Figur in der Vorschau nicht verdeckt
    k = [(-1.5, 1.5, f, b, 1.88, 2.0, rot), (-1.5, 1.5, f - 0.04, f, 1.8, 2.0, gold)]
    for sx in (-1, 1):
        x0, x1 = sorted((sx * 1.5, sx * 2.5))
        k += [(x0, x1, f, b, 3.88, 4.0, gold), (x0, x1, f, f + 0.12, 0.0, 3.88, rot), (x0, x1, b - 0.12, b, 0.0, 3.88, rot)]
    k += [(-2.5, 2.5, b, b + 0.1, 2.0, 6.2, rot)]
    return boden + k

if __name__ == "__main__":
    wahl = sys.argv[1:] or list(GRUPPEN)
    for out in wahl:
        gp.render_satan("satan", gp.SATAN_POSE_NAMES, out, "#7d6a66", views=(-55, 10), lim=2.8, top=8.8, dpi=90,
                        only=GRUPPEN[out], extra=kulisse)
