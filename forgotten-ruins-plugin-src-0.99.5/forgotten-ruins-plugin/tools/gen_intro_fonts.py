"""0.82.1: Schriften fuer die Boss-Reden (Intro-Editor): skalierte Minecraft-Schrift je Hoehe 5..20 px
(8 = normal) plus Varianten _u/_d (1 px hoeher/tiefer, fuers Zittern) und eine Abstands-Schrift fuer dx."""
import json, os, sys
root = sys.argv[1] if len(sys.argv) > 1 else "resourcepack"
d = os.path.join(root, "assets", "forgotten_ruins", "font")
os.makedirs(d, exist_ok=True)
Z = "\u0000" * 16
CHARS = [Z, Z, " !\"#$%&'()*+,-./", "0123456789:;<=>?", "@ABCDEFGHIJKLMNO", "PQRSTUVWXYZ[\\]^_",
         "`abcdefghijklmno", "pqrstuvwxyz{|}~\u0000", "ÇüéâäàåçêëèïîìÄÅ", "ÉæÆôöòûùÿÖÜø£Ø×ƒ"] + [Z] * 6
n = 0
for h in range(5, 21):
    base = (7 * h) // 8
    for suffix, asc in (("", base), ("_u", base + 1), ("_d", base - 1)):
        asc = max(1, min(h, asc))
        font = {"providers": [
            {"type": "space", "advances": {" ": max(2, round(4 * h / 8))}},
            {"type": "bitmap", "file": "minecraft:font/ascii.png", "height": h, "ascent": asc, "chars": CHARS},
            {"type": "reference", "id": "minecraft:include/default"},
            {"type": "reference", "id": "minecraft:include/unifont"}]}
        with open(os.path.join(d, f"intro_{h}{suffix}.json"), "w", encoding="utf-8") as f:
            json.dump(font, f, ensure_ascii=False, indent=1)
        n += 1
# Abstand:  + k  ->  k - 32 Pixel (-32..+32)
adv = {chr(0xE000 + k): k - 32 for k in range(65) if k != 32}
with open(os.path.join(d, "intro_space.json"), "w", encoding="utf-8") as f:
    json.dump({"providers": [{"type": "space", "advances": adv}]}, f, ensure_ascii=False, indent=1)
print(n + 1, "Schriften in", d)
