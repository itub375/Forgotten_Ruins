"""TP10 (0.71): Behemoths neue Haltungen in statues.json anhaengen (Ressourcenpaket bleibt gleich)."""
import json, os, sys
sys.path.insert(0, '/home/claude/src/forgotten-ruins-plugin/tools')
import numpy as np, gen_pack as gp
PATH = os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")
data = json.load(open(PATH, encoding="utf-8"))
root = gp.gm.build("behemoth"); gp.gm.pack(root)
var = root.children[0]
entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
names = {e["part"].name for e in entries}
offs = {e["part"].name: gp.part_model(e["part"], "x", root.tex)[1] for e in entries if e["part"].boxes}
e = data["behemoth"][0]
parts = [pp["name"] for pp in e["parts"]]
eyes = gp.eye_model("behemoth", 0, entries)
start = 11
living, rigp, leyes = e["living_poses"][:start], e["rig"]["poses"][:start], e["eyes"]["living_poses"][:start]
check = "--check" in sys.argv
for pose in range(0 if check else start, len(gp.BEHEMOTH_POSE_NAMES)):
    mats = gp.apply_pose(entries, gp.behemoth_living(0, pose, names))
    lp = [[round(float(x), 6) for x in gp.model_to_world(mats[n], offs[n]).T.flatten()] for n in parts]
    ep = [round(float(x), 6) for x in gp.model_to_world(mats[eyes["part"]], eyes["off"]).T.flatten()]
    locs = []
    for i, n in enumerate(parts):
        g = mats[n]; par = e["rig"]["parents"][i]
        l = g if par < 0 else np.linalg.inv(mats[parts[par]]) @ g
        locs.append({"q": gp._quat(l[:3, :3]), "t": [round(float(x), 5) for x in l[:3, 3]]})
    if check and pose < start:
        d = max(abs(a - b) for m1, m2 in zip(lp, e["living_poses"][pose]) for a, b in zip(m1, m2))
        print(pose, "Abweichung", d); continue
    living.append(lp); rigp.append(locs); leyes.append(ep)
if not check:
    e["living_poses"], e["rig"]["poses"], e["eyes"]["living_poses"] = living, rigp, leyes
    gp.write_json(PATH, data)
    print("Behemoth:", len(living), "Haltungen")
