"""TP13 (0.72): nur Michaels Riss-Fassungen (wunde1..4) ins vorhandene Ressourcenpaket schreiben – Texturen, Modelle,
Item-Definitionen – und die Schluessel wundeN_model in statues.json eintragen. Ab Stufe 2 ist der linke Fluegel nur
noch ein Stumpf (Modell left_wing_wundeN = erster Quader des Fluegels mit leuchtender Bruchstelle); der abgebrochene
Fluegel selbst ist das Modell left_wing_abgebrochen (ganzer Fluegel, Fassung wunde2, Bruchstelle leuchtet).
Aufruf: python tools/michael_wunden.py [--statues]   (--statues: Schluessel in statues.json eintragen)"""
import os, sys, json, copy
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from PIL import Image
import gen_models as gm, gen_pack as gp

kind = "michael"
k = gp.KINDS.index(kind)
FINS = [f"wunde{i}" for i in range(1, 5)]
STUMP_FROM = 2                                    # ab dieser Stufe fehlt der linke Fluegel

def build_all():
    root = gm.build(kind); gm.pack(root)
    tex_dir = os.path.join(gp.ASSETS, "textures", "block", "statue")
    os.makedirs(tex_dir, exist_ok=True)
    # Pruefung: die normale Textur muss der im Paket gleichen (sonst passen die UVs nicht)
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    gm.paint(img, kind, root, False, seed=7 + k)
    old = os.path.join(tex_dir, f"{kind}.png")
    if os.path.exists(old):
        same = np.array_equal(np.asarray(Image.open(old).convert("RGBA")), img)
        print("normale Textur gleich wie im Paket:", same)
        if not same and "--force" not in sys.argv: sys.exit("Abbruch: Textur weicht ab")
    else:
        Image.fromarray(img, "RGBA").save(old)
    for fin in FINS:
        img = np.zeros((root.tex, root.tex, 4), np.uint8)
        gm.paint(img, kind, root, False, seed=7 + k, finish=fin)
        Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, f"{kind}_{fin}.png"))
    n = 0
    for vi, var in enumerate(root.children):
        for e in gp.walk(var, np.eye(4), []):
            p = e["part"]
            if p is var or not p.boxes: continue
            base, _ = gp.part_model(p, f"{gp.NS}:block/statue/{kind}", root.tex)
            mid = f"statue/{kind}/v{vi}/{p.name}"
            bp = os.path.join(gp.ASSETS, "models", mid + ".json")
            if os.path.exists(bp):
                assert json.load(open(bp, encoding="utf-8")) == base, ("Modell weicht ab", mid)
            else:
                gp.write_json(bp, base)                                  # nur fuer die Vorschau ohne Paket
            for fin in FINS:
                model, _ = gp.part_model(p, f"{gp.NS}:block/statue/{kind}_{fin}", root.tex)
                if p.name == "left_wing" and int(fin[5:]) >= STUMP_FROM:
                    model["elements"] = model["elements"][:1]            # nur der Stumpf am Ruecken
                mid = f"statue/{kind}/v{vi}/{p.name}_{fin}"
                gp.write_json(os.path.join(gp.ASSETS, "models", mid + ".json"), model)
                gp.write_json(os.path.join(gp.ASSETS, "items", mid + ".json"),
                              {"model": {"type": "minecraft:model", "model": f"{gp.NS}:{mid}"}})
                n += 1
            if p.name == "left_wing":                                   # der abgebrochene Fluegel (liegt am Boden)
                model, _ = gp.part_model(p, f"{gp.NS}:block/statue/{kind}_wunde{STUMP_FROM}", root.tex)
                mid = f"statue/{kind}/v{vi}/left_wing_abgebrochen"
                gp.write_json(os.path.join(gp.ASSETS, "models", mid + ".json"), model)
                gp.write_json(os.path.join(gp.ASSETS, "items", mid + ".json"),
                              {"model": {"type": "minecraft:model", "model": f"{gp.NS}:{mid}"}})
                n += 1
    print("Michael-Riss-Modelle:", n)

def add_statue_keys():
    path = os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")
    data = json.load(open(path, encoding="utf-8"))
    for vi, var in enumerate(data[kind]):
        for pp in var["parts"]:
            for fin in FINS:
                pp[f"{fin}_model"] = f"{gp.NS}:statue/{kind}/v{vi}/{pp['name']}_{fin}"
            if pp["name"] == "left_wing":
                pp["broken_off_model"] = f"{gp.NS}:statue/{kind}/v{vi}/left_wing_abgebrochen"
    gp.write_json(path, data)
    print("statues.json: Schluessel eingetragen")

if __name__ == "__main__":
    build_all()
    if "--statues" in sys.argv: add_statue_keys()
