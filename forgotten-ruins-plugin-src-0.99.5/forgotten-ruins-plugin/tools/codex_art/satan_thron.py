"""SH12: Codex-Bild Satan – sitzt auf seinem Thron, frontal gesehen (Tinte, ohne Hintergrund).

Figur aus dem fertigen Spielmodell (statues.json + Item-Modelle, Haltung "sitzen"), Thron nach dem Bauplan in
ColosseumBuilder.throne() (Sitz, Armlehnen, Lehne mit Knochenschaedel, Hoerner, Podest).
Vorher: python tools/gen_pack.py (erzeugt resourcepack/ und statues.json).

Aufruf: python tools/codex_art/satan_thron.py [--vorschau]   -> eigene/tinte/satan.png
"""
import json, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
import render as R  # noqa: E402
import stile as S  # noqa: E402

ASSETS = os.path.join(ROOT, "resourcepack", "assets", "forgotten_ruins")
GUI_W, GUI_H = 112, 104
PX = 16.0                                   # Szene in Modellpixeln (16 je Block), y nach unten, vorn = -z

# Ecken je Flaeche wie in gen_pack.render_satan (gleiche UV-Zuordnung)
CORNERS = {
    "north": lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
    "south": lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
    "west": lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
    "east": lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
    "down": lambda f, t: [(f[0], f[1], t[2]), (t[0], f[1], t[2]), (t[0], f[1], f[2]), (f[0], f[1], f[2])],
    "up": lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
}

# Blockfarben (Minecraft-Mittelwerte) fuer den Thron
# Fuer die Tinte aufgehellt (nur die Abstufung zaehlt): der Thron bleibt hinter der Figur zurueck.
PB = (62, 58, 66)          # polierter Schwarzstein
PBB = (58, 52, 60)         # polierte Schwarzsteinziegel
CHPB = (96, 90, 100)       # gemeisselter polierter Schwarzstein
GILD = (225, 200, 140)     # vergoldeter Schwarzstein
RNB = (52, 30, 32)         # rote Netherziegel
NB = (78, 64, 68)          # Netherziegel
CHNB = (96, 82, 86)
WART = (34, 16, 16)        # Netherwarzenblock (Polster)
BONE = (250, 248, 240)     # Knochenblock
EYE = (14, 8, 8)           # Augenhoehlen des Schaedels (das Rot bleibt Satan vorbehalten)
PBAS = (110, 110, 116)     # polierter Basalt


# Nur fuers Codex-Bild (Wunsch 19.11.2026): Oberschenkel weiter gespreizt, Unterschenkel nach vorn, damit sie vor
# dem Sitz zu sehen sind (im Spiel stehen die Hufe unter der Sitzkante). Bogenmass: (Spreizen, Schienbein, Sprunggelenk)
LEGS = (0.3, 0.5, 0.25)


def pose_matrices(pose="sitzen", legs=LEGS):
    """Weltmatrizen je Teil wie living_poses in statues.json, optional mit geaenderten Beinen."""
    import gen_pack as gp
    import gen_models as gm
    root = gm.build("satan")
    gm.pack(root)
    var = root.children[0]
    E = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
    names = {e["part"].name for e in E}
    ops = list(gp.satan_living(0, gp.SATAN_POSE_NAMES.index(pose), names))
    if legs:
        sp, fw, hk = legs
        for side, sx in (("right", -1), ("left", 1)):
            ops += [([f"{side}_leg"], f"@{side}_leg", (0, -sp * sx, 0)),       # Knie nach aussen
                    ([f"{side}_shin"], f"@{side}_shin", (-fw, 0, 0)),          # Unterschenkel nach vorn
                    ([f"{side}_hock"], f"@{side}_hock", (hk, 0, 0)),
                    ([f"{side}_hoof"], f"@{side}_hoof", (fw - hk, 0, 0))]       # Huf bleibt waagrecht
    mats = gp.apply_pose(E, ops)
    out = {}
    for e in E:
        part = e["part"]
        if not part.boxes:
            continue
        _, off = gp.part_model(part, "x", root.tex)
        out[part.name] = gp.model_to_world(mats[part.name], off)
    return out


def add_satan(sc, pose="sitzen", legs=LEGS):
    tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", "block", "statue", "satan.png")).convert("RGBA"))
    T = tex.shape[0]
    data = json.load(open(os.path.join(ROOT, "src", "main", "resources", "statues.json")))
    mats = pose_matrices(pose, legs)
    for pp in data["satan"][0]["parts"]:
        if pp["name"] == "tnt":
            continue
        M = mats[pp["name"]]
        model = json.load(open(os.path.join(ASSETS, "models", pp["model"].split(":")[1] + ".json")))
        for el in model["elements"]:
            f, t = el["from"], el["to"]
            for face, spec in el["faces"].items():
                u1, v1, u2, v2 = [c * T / 16 for c in spec["uv"]]
                fw, fh = max(1, int(round(abs(u2 - u1)))), max(1, int(round(abs(v2 - v1))))
                ii = (u1 + (u2 - u1) * (np.arange(fw) + 0.5) / fw).astype(int).clip(0, T - 1)
                jj = (v1 + (v2 - v1) * (np.arange(fh) + 0.5) / fh).astype(int).clip(0, T - 1)
                sub = np.ascontiguousarray(tex[jj][:, ii])
                cs = np.array(CORNERS[face](f, t), float)
                w = (M @ np.c_[cs / 16 - 0.5, np.ones(4)].T).T[:, :3]
                w = w * np.array([-PX, -PX, PX])                # Bloecke (rechts = +x, y oben) -> Pixel (rechts = -x, y unten)
                o, du, dv = w[0], w[1] - w[0], w[3] - w[0]
                if np.linalg.norm(np.cross(du, dv)) < 1e-6:
                    continue
                sc.faces.append((o, du, dv, sub, (0, 0, fw, fh), 0.0))
                sc.fit.append(True)
                sc.is_fig.append(True)
    return sc


def blk(sc, x0, x1, y0, y1, z0, z1, color, glow=0.0, seed=0, fit=True, noise=6):
    """Quader in Bloecken (x quer, y Hoehe ueber dem Podest, z: + = nach hinten)."""
    sc.add_box(x0 * PX, -y1 * PX, z0 * PX, (x1 - x0) * PX, (y1 - y0) * PX, (z1 - z0) * PX, color, glow=glow,
               noise=noise, seed=seed, texel=PX / 4, fit=fit)


# Bauplan (ColosseumBuilder.throne): u = x, v waechst nach hinten; Sitz v 8..10 -> z hier ab F = Sitzkante.
# Figur: Ursprung = Hufe auf dem Podest, Sitzkante bei z -0,9 (Kulisse aus vorschau_satan/posen.py).
F = -0.9


def zv(v):                           # Bauplan-v -> z in Bloecken (Vorderkante der Zelle)
    return F + (v - 8)


def add_throne(sc, full=True, horns=False):
    # Podest: oberste Stufe (y 7 im Bauplan) ist Boden 0; Stufe davor eine Ebene tiefer
    for u in range(-7, 8):
        for v in range(4, 13):
            c = CHNB if abs(u) == 7 or v == 4 else NB
            blk(sc, u - .5, u + .5, -1, 0, zv(v), zv(v + 1), c, seed=u * 31 + v, fit=False)
    for u in range(-8, 9):
        for v in range(3, 13):
            if abs(u) <= 7 and v >= 4:
                continue
            blk(sc, u - .5, u + .5, -2, -1, zv(v), zv(v + 1), NB if abs(u) == 8 or v == 3 else RNB,
                seed=u * 17 + v, fit=False)
    # Sitz: 3 breit, 2 hoch, vorn Gold, oben Polster
    for u in (-1, 0, 1):
        for v in (8, 9, 10):
            blk(sc, u - .5, u + .5, 0, 1, zv(v), zv(v + 1), GILD if v == 8 else PB, seed=u + 7 * v)
            blk(sc, u - .5, u + .5, 1, 2, zv(v), zv(v + 1), PB if v == 8 else WART, seed=u + 9 * v)
    # Armlehnen: je 1 Block neben dem Sitz, 4 hoch
    for s in (-1, 1):
        for v in (8, 9, 10):
            for y in range(4):
                c = CHPB if y == 3 else PB if v == 8 else PBB
                blk(sc, s * 2 - .5, s * 2 + .5, y, y + 1, zv(v), zv(v + 1), c, seed=s * 5 + v * 3 + y)
    # Lehne: 11 breit, 2 dick, mit Schaedel aus Knochen und roten Augen
    rise = (3, 2, 0, 0, 2, 4)
    skull = ((0, 1, 0, 1, 0, 1, 0), (1, 1, 1, 0, 1, 1, 1), (1, 2, 2, 1, 2, 2, 1), (1, 2, 2, 1, 2, 2, 1),
             (1, 1, 1, 1, 1, 1, 1), (0, 1, 1, 1, 1, 1, 0))
    for u in range(-5, 6):
        au = abs(u)
        # kompakt: Lehne endet ueber dem Schaedel (Abschluss in Zeile 22 + leichter Bogen)
        top = 23 + rise[au] if full else (21, 21, 21, 21, 22, 23)[au]   # Schaedel bildet die Krone
        for y in range(8, top + 1):
            c = PBAS if au == 5 else RNB if au <= 1 else PB
            if y == top:
                c = GILD if au in (0, 5) else CHPB
            if au <= 3 and 16 <= y <= 21:
                k = skull[y - 16][u + 3]
                c = EYE if k == 2 else BONE if k == 1 else PB
            blk(sc, u - .5, u + .5, y - 8, y - 7, zv(11), zv(13), c, 
                seed=u * 13 + y)
    if not full and horns:                                   # kurze Knochenhoerner an den oberen Ecken
        for s in (-1, 1):
            for i, (hu, hy) in enumerate(((6, 23), (6, 24), (7, 25), (7, 26), (7, 27), (6, 28))):
                blk(sc, s * hu - .5, s * hu + .5, hy - 8, hy - 7, zv(12), zv(13), BONE, seed=s * 3 + i)
    # Hoerner aus Knochen
    if full:
        horn = ((6, 24), (6, 25), (7, 26), (7, 27), (8, 28), (8, 29), (8, 30), (7, 31), (7, 32), (6, 33))
        for s in (-1, 1):
            for i, (hu, hy) in enumerate(horn):
                blk(sc, s * hu - .5, s * hu + .5, hy - 8, hy - 7, zv(11) if i < 6 else zv(12), zv(13), BONE,
                    seed=s * 3 + i)
                if i < 3:
                    hu2 = s * (hu + 1)
                    blk(sc, hu2 - .5, hu2 + .5, hy - 8, hy - 7, zv(12), zv(13), BONE, seed=s * 7 + i)
    return sc


def make(full=False, horns=False, pitch=0.45, yaw=0.0, crop=True, top_pad=1.2, fade=(0.5, 0.9), legs=LEGS):
    """crop: Ausschnitt auf Satan samt Sitz und Armlehnen (Podest unten mit drin); die Lehne laeuft nach oben aus.
    top_pad: Bloecke ueber den Hornspitzen; fade: Thron blendet zwischen diesen Radien der ovalen Vignette aus."""
    sc = R.Scene()
    add_satan(sc, legs=legs)
    nfig = len(sc.faces)
    add_throne(sc, full=full, horns=horns)
    size = (896, 832)
    kw = dict(yaw=yaw, pitch=pitch, light=(-0.45, -0.8, -0.65))
    if crop:
        V = R.gm.rotm(pitch, 0, 0) @ R.gm.rotm(0, yaw, 0)
        P = np.array([V @ c for o, du, dv, *_ in sc.faces[:nfig] for c in (o, o + du, o + dv, o + du + dv)])
        ybot = (V @ np.array([0.0, 1.0 * PX, F * PX]))[1]          # Vorderkante der unteren Podeststufe
        ytop = P[:, 1].min() - top_pad * PX
        h = ybot - ytop
        w = h * size[0] / size[1]
        cx = 0.0
        out = R.render(sc, size, fit=(cx - w / 2, cx + w / 2, ytop, ybot), margin=0.0, **kw)
    else:
        out = R.render(sc, size, margin=0.05, **kw)
    a = out["albedo"]
    acc = (out["glow"] > 0.05) | (out["figmask"] & (a[..., 0] > 0.5) & (a[..., 0] > 2.0 * a[..., 1]))
    img = S.tinte(out, (GUI_W * 2, GUI_H * 2), accent=acc, background=None, tone=1.0, shadow=False, ground=False)
    if crop and fade:
        # Lehne und alles Nicht-Figur oben weich ausblenden (die Figur bleibt voll)
        Hs, Ws = img.shape[:2]
        fm = np.asarray(Image.fromarray((out["figmask"] * 255).astype(np.uint8)).resize((Ws, Hs), Image.BOX)) > 0
        fm = R.np.asarray(fm)
        import scipy.ndimage as ndi
        keep = ndi.binary_dilation(fm, iterations=2)
        # ovale Vignette um die Figur: innen voll, nach aussen laeuft der Thron aus (fade = innen, aussen)
        yy, xx = np.mgrid[0:Hs, 0:Ws]
        ys, xs = np.where(fm)
        cy, cx = (ys.min() + ys.max()) / 2 + 0.06 * Hs, Ws / 2
        r = np.hypot((xx - cx) / (0.5 * Ws), (yy - cy) / (0.56 * Hs))
        g = np.clip((fade[1] - r) / max(fade[1] - fade[0], 1e-6), 0, 1)
        g = g * g * (3 - 2 * g)
        alpha = img[..., 3].astype(float)
        img[..., 3] = np.where(keep, alpha, alpha * g).astype(np.uint8)
    return img


if __name__ == "__main__":
    img = make(horns="--hoerner" in sys.argv)
    d = os.path.join(HERE, "eigene", "tinte")
    Image.fromarray(img, "RGBA").save(os.path.join(d, "satan.png"))
    print("eigene/tinte/satan.png geschrieben")
