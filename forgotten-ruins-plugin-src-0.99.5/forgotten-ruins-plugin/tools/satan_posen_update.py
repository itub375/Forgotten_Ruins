"""TP8 (0.68): nur Satans Haltungen in statues.json ergaenzen (ohne das Ressourcenpaket neu zu bauen).
Die Item-Modelle der Teile bleiben gleich; neue Haltungen (ab der ersten, die statues.json noch nicht kennt) werden
angehaengt, die alten bleiben unveraendert. Mit --alle werden alle Haltungen neu gerechnet.
Aufruf: python tools/satan_posen_update.py [--alle] [--check]"""
import json, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import gen_pack as gp

PATH = os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")

def variants(kind="satan"):
    root = gp.gm.build(kind)
    gp.gm.pack(root)
    for vi, var in enumerate(root.children):
        entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
        names = {e["part"].name for e in entries}
        offs = {}
        for e in entries:
            if e["part"].boxes:
                offs[e["part"].name] = gp.part_model(e["part"], "x", root.tex)[1]
        yield vi, entries, names, offs

def rig_pose(mats, parts, parents):
    locs = []
    for i, n in enumerate(parts):
        g = mats[n]
        l = g if parents[i] < 0 else np.linalg.inv(mats[parts[parents[i]]]) @ g
        locs.append({"q": gp._quat(l[:3, :3]), "t": [round(float(x), 5) for x in l[:3, 3]]})
    return locs

def main(all_poses, check, only=None):
    data = json.load(open(PATH, encoding="utf-8"))
    for vi, entries, names, offs in variants():
        e = data["satan"][vi]
        parts = [pp["name"] for pp in e["parts"]]
        start = 0 if all_poses else len(e["living_poses"])
        if only is not None: start = only
        living, rigp = e["living_poses"][:start], e["rig"]["poses"][:start]
        for pose in range(start, len(gp.SATAN_POSE_NAMES)):
            mats = gp.apply_pose(entries, gp.satan_living(vi, pose, names))
            living.append([[round(float(x), 6) for x in gp.model_to_world(mats[n], offs[n]).T.flatten()] for n in parts])
            rigp.append(rig_pose(mats, parts, e["rig"]["parents"]))
        if check:
            n = min(len(living), len(e["living_poses"]))
            d = max(abs(a - b) for p1, p2 in zip(living[:n], e["living_poses"]) for m1, m2 in zip(p1, p2) for a, b in zip(m1, m2))
            print("Abweichung:", d)
            continue
        e["living_poses"] = living
        e["rig"]["poses"] = rigp
    if not check:
        gp.write_json(PATH, data)
        print("statues.json: Satan mit", len(gp.SATAN_POSE_NAMES), "Haltungen")

if __name__ == "__main__":
    only = next((int(a.split("=")[1]) for a in sys.argv if a.startswith("--ab=")), None)
    main("--alle" in sys.argv, "--check" in sys.argv, only)
