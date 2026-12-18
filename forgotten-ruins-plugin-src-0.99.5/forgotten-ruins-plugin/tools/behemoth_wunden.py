"""TP14 (0.70): nur Behemoths Riss-Fassungen (wunde1..4) ins vorhandene Ressourcenpaket schreiben – Texturen, Modelle,
Item-Definitionen. Alles andere bleibt unverändert (kein kompletter gen_pack-Lauf noetig).
Aufruf: python tools/behemoth_wunden.py   (statues.json traegt die Schluessel wundeN_model bereits)"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from PIL import Image
import gen_models as gm, gen_pack as gp

kind = "behemoth"
k = gp.KINDS.index(kind)
root = gm.build(kind); gm.pack(root)
tex_dir = os.path.join(gp.ASSETS, "textures", "block", "statue")
os.makedirs(tex_dir, exist_ok=True)
fins = [f"wunde{i}" for i in range(1, 5)]
for fin in fins:
    img = np.zeros((root.tex, root.tex, 4), np.uint8)
    gm.paint(img, kind, root, False, seed=7 + k, finish=fin)
    Image.fromarray(img, "RGBA").save(os.path.join(tex_dir, f"{kind}_{fin}.png"))
n = 0
for vi, var in enumerate(root.children):
    for e in gp.walk(var, np.eye(4), []):
        p = e["part"]
        if p is var or not p.boxes: continue
        for fin in fins:
            model, _ = gp.part_model(p, f"{gp.NS}:block/statue/{kind}_{fin}", root.tex)
            mid = f"statue/{kind}/v{vi}/{p.name}_{fin}"
            gp.write_json(os.path.join(gp.ASSETS, "models", mid + ".json"), model)
            gp.write_json(os.path.join(gp.ASSETS, "items", mid + ".json"),
                          {"model": {"type": "minecraft:model", "model": f"{gp.NS}:{mid}"}})
            n += 1
print("Behemoth-Riss-Modelle:", n)
