"""Paket nach 1K (24.11.2026): Schaedel und Schwert des Satans bekommen die Gestalt des neuen Satans (SH11).

Schaedel = Satans Kopf (Kopf, Kiefer, vier Hornglieder je Seite), Schwert = seine Flanschkeule (Stiel, Kopf, Flansche).
Die Teil-Modelle der Boss-Figur (statue/satan/v0/...) werden in der Grundhaltung zu je einem Item-Modell gebacken
(freie Drehung der Elemente um X, dann Y, dann Z, wie gen_crowd). Bezugssystem ist das Teil "head" bzw. "club":
der Kopf steht gerade, die Keule zeigt mit dem Kopf nach oben.

Aufruf (nach gen_pack.py, braucht statues.json und die Teil-Modelle):
    python tools/gen_satan_items.py [--preview <ordner>]
"""
import json, os, sys
import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import gen_pack as gp
from gen_crowd import euler, rot_xyz, corners

NS = gp.NS
HEAD_PARTS = ["head", "jaw"] + [f"{s}_horn{i}" for s in ("right", "left") for i in range(1, 5)]
CLUB_PARTS = ["club", "club_head", "club_head2"]
# 0.58.5: KEINE Drehung je Teil. Die Matrizen aus statues.json geben die Lage, wie sie im Spiel aussieht (das Plugin
# gleicht mit ITEM_FLIP nur die Drehung der Item-Displays aus). Mit Drehung sass der Unterkiefer hinter dem Kopf.
ITEM_FLIP = np.eye(4)
FIT = 46.0          # groesste Ausdehnung im Modellraum (erlaubt -16..32)


def rest_matrices():
    """Ruhelage des Modells (ohne Haltung): Kopf gerade, Kiefer geschlossen (0.58.4: in "bereit" war der Kiefer
    leicht offen und verschoben, das Kinn sah am Schaedel falsch aus). Gleiche Form wie living_poses in statues.json."""
    gm = gp.gm
    root = gm.build("satan"); gm.pack(root)
    var = root.children[0]
    entries = [e for e in gp.walk(var, np.eye(4), []) if e["part"] is not var]
    mats = gp.apply_pose(entries, [])
    out = {}
    for e in entries:
        p = e["part"]
        if p.boxes:
            out[p.name] = gp.model_to_world(mats[p.name], gp.part_model(p, "x:y", root.tex)[1])
    return out


def satan_parts(rest=True):
    data = json.load(open(os.path.join(gp.ROOT, "src", "main", "resources", "statues.json")))
    var = data["satan"][0]
    restm = rest_matrices() if rest else None
    out = {}
    for pp, mflat in zip(var["parts"], var["living_poses"][0]):
        name = pp["model"].split("/")[-1]
        base = restm[pp["name"]] if rest else np.array(mflat).reshape(4, 4).T
        M = base @ ITEM_FLIP                                     # wie im Plugin: Item-Displays drehen das Modell um 180 Grad
        model = json.load(open(os.path.join(gp.ASSETS, "models", pp["model"].split(":")[1] + ".json")))
        out[name] = (model, M)
    return out


def centroid(parts, name, idx=None):
    """Mittelpunkt (Welt, Grundhaltung) eines Teils bzw. eines seiner Quader."""
    model, M = parts[name]
    els = model["elements"] if idx is None else [model["elements"][idx]]
    pts = [(M @ np.r_[q / 16 - 0.5, 1.0])[:3] for el in els for q in corners(el["from"], el["to"])]
    return np.mean(pts, axis=0)


def align(v, target):
    """Drehung (3x3), die die Richtung v auf target legt (Rodrigues)."""
    a = v / np.linalg.norm(v); b = target / np.linalg.norm(target)
    c = np.cross(a, b); d = float(np.dot(a, b))
    if np.linalg.norm(c) < 1e-9:
        return np.eye(3) if d > 0 else np.diag([1.0, -1.0, -1.0])
    K = np.array([[0, -c[2], c[1]], [c[2], 0, -c[0]], [-c[1], c[0], 0]])
    return np.eye(3) + K + K @ K * (1 / (1 + d))


def frame(R):
    T = np.eye(4); T[:3, :3] = R
    return T


def head_frame(parts):
    """Kopf gerade, Gesicht nach Sueden (+z): so zeigt es auf dem Spielerkopf nach vorn (Test 0.58.1: nach Norden
    sass das Gesicht hinten). Blickrichtung aus Kopf -> Kiefer, waagrecht."""
    f = centroid(parts, "jaw") - centroid(parts, "head")
    f[1] = 0
    yaw = np.arctan2(f[0], f[2]) + np.pi                       # nur um die senkrechte Achse drehen: f -> -z
    # 0.58.6: im Spiel geprueft, Gesicht nach Norden (-z) = auf dem Spielerkopf vorn (+z zeigte nach hinten)
    c, si = np.cos(-yaw), np.sin(-yaw)
    return frame(np.array([[c, 0, si], [0, 1, 0], [-si, 0, c]]))


def club_frame(parts):
    """Keule senkrecht, Kopf oben: Achse vom Griff (Quader 2) zum Keulenkopf. Danach um die Achse so gedreht,
    dass ein Flansch nach vorn zeigt (sieht in der Hand und im Inventar am besten aus)."""
    a = centroid(parts, "club_head") - centroid(parts, "club", 2)
    return frame(align(a, np.array([0.0, 1.0, 0.0])))


# 0.58.4: Satans Unterkiefer steht knapp 4 Pixel vor dem Gesicht (Unterbiss des Riesen) und endet hinten frueh; am
# Schaedel sah das Kinn wie eine herausgezogene Schublade aus. Fuer das Item 3 Pixel nach hinten (im Kopf-Bezugssystem).
SKULL_SHIFT = {"jaw": (0.0, 0.0, -1.5)}   # 0.58.5: Unterbiss nur leicht gemildert (Kiefer sitzt jetzt vorn)


def bake_group(parts, names, T, k=None, anchor=None, shift=None):
    """Teile mit T (Welt -> Item) ausrichten und in den Modellraum setzen: ohne k auf FIT Einheiten eingepasst und
    mittig; mit k (Einheiten je Figurpixel) und anchor = (Punkt nach T in Bloecken, Zielpunkt im Modell) fest."""
    Rinv = T
    items = []
    pts = []
    for n in names:
        model, M = parts[n]
        L = Rinv @ M
        if shift and n in shift:                               # Verschiebung in Figurpixeln, nach T (Item-Lage)
            D = np.eye(4); D[:3, 3] = np.array(shift[n]) / 16.0
            L = D @ L
        items.append((model, L))
        for el in model["elements"]:
            for q in corners(el["from"], el["to"]):
                pts.append((L @ np.r_[q / 16 - 0.5, 1.0])[:3])
    pts = np.array(pts)
    lo, hi = pts.min(0), pts.max(0)
    span = (hi - lo).max()
    if k is None:
        k = FIT / (16 * span)                                # Modelleinheiten je Figurpixel
        ctr = (lo + hi) / 2
    else:
        a_w, a_m = anchor
        ctr = np.asarray(a_w) - (np.asarray(a_m) - 8) / (16 * k)
    els, err = [], 0.0
    for model, L in items:
        A = L[:3, :3]
        s = np.cbrt(np.linalg.det(A))
        R = A / s
        assert np.allclose(R @ R.T, np.eye(3), atol=1e-4)
        for el in model["elements"]:
            f, t = np.array(el["from"], float), np.array(el["to"], float)
            c, h = (f + t) / 2, (t - f) / 2
            w = L @ np.r_[c / 16 - 0.5, 1.0]
            cm = 8 + 16 * k * (w[:3] - ctr)
            hm = k * s * h
            a, b, g = euler(R)
            nf, nt = cm - hm, cm + hm
            assert nf.min() >= -16 - 1e-6 and nt.max() <= 32 + 1e-6, ("ausserhalb des Modellraums", nf, nt)
            e = {"from": [round(float(x), 4) for x in nf], "to": [round(float(x), 4) for x in nt], "faces": el["faces"]}
            if max(abs(a), abs(b), abs(g)) > 1e-3:
                e["rotation"] = {"x": round(a, 4), "y": round(b, 4), "z": round(g, 4), "origin": [round(float(x), 4) for x in cm]}
            els.append(e)
            ref_c = np.array([8 + 16 * k * ((L @ np.r_[q / 16 - 0.5, 1.0])[:3] - ctr) for q in corners(f, t)])
            Rr = rot_xyz(e["rotation"]["x"], e["rotation"]["y"], e["rotation"]["z"]) if "rotation" in e else np.eye(3)
            o = np.array(e["rotation"]["origin"]) if "rotation" in e else np.zeros(3)
            got = np.array([o + Rr @ (q - o) for q in corners(e["from"], e["to"])])
            err = max(err, float(np.abs(got - ref_c).max()))
    tex = items[0][0]["textures"]["0"]
    return {"textures": {"0": tex, "particle": tex}, "elements": els}, err, k, span, ctr


# ---------------------------------------------------------------------------------------------- Groessen (24.11.2026)
SKULL_WIDTH_PX = 12.0    # Schaedel (ohne Hoerner) 12 Pixel breit (Spielerkopf 8; 0.58.1 mit 8 war zu klein), Hoerner in voller Laenge
CLUB_BLOCKS = 1.5        # Keule in der Hand 1,5 Bloecke lang (Satans eigene: 4,2)
HAND_SCALE = 0.85        # Vanilla "item/handheld", dritte Person; damit liegt der Griff wie beim Schwert in der Hand
GRIP_AT = (3.5, 3.5, 8.0)  # dort haelt die Hand ein Vanilla-Schwert (Modellpunkt)
ICON = 32                # Inventarbilder 32 x 32


def head_display(skull):
    """Auf dem Kopf: Vanilla zeichnet Items dort 0,625-fach; Schaedelquader (erstes Element) mittig auf den Kopf."""
    e = skull["elements"][0]
    f, t = np.array(e["from"]), np.array(e["to"])
    sc = SKULL_WIDTH_PX / ((t[0] - f[0]) * 0.625)
    tr = [round(float(-(c - 8) * sc), 3) for c in (f + t) / 2]
    return {
        "head": {"translation": tr, "scale": [round(sc, 4)] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [0.34, 0.34, 0.34]},
        "ground": {"translation": [0, 3, 0], "scale": [0.22, 0.22, 0.22]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.2, 0.2, 0.2]},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.2, 0.2, 0.2]},
        "firstperson_righthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.22, 0.22, 0.22]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.22, 0.22, 0.22]},
        "gui": {"rotation": [20, 205, 0], "scale": [0.36, 0.36, 0.36]},
    }


CLUB_DISPLAY = {   # Werte von Vanilla "item/handheld" (das Modell liegt wie ein Schwert schraeg, Griff unten links)
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [HAND_SCALE] * 3},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [HAND_SCALE] * 3},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "scale": [0.6, 0.6, 0.6]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.6, 0.6, 0.6]},
}


def club_layout(parts):
    """Keule wie ein Vanilla-Schwert: schraeg von unten links (Knauf) nach oben rechts (Kopf), Griff bei GRIP_AT."""
    T = club_frame(parts)
    a = np.radians(-45)                                         # +y (Kopf oben) -> nach oben rechts
    Rz = np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]])
    T = frame(Rz) @ T
    model, M = parts["club"]
    pts = [(T @ M @ np.r_[q / 16 - 0.5, 1.0])[:3] for n in CLUB_PARTS for el in parts[n][0]["elements"]
           for q in corners(el["from"], el["to"]) for M in [parts[n][1]]]
    pts = np.array(pts)
    length = np.linalg.norm(pts.max(0) - pts.min(0)) / np.sqrt(2)   # grob; genauer: Ausdehnung entlang der Achse
    axis = np.array([np.sqrt(0.5), np.sqrt(0.5), 0])
    proj = pts @ axis
    length = proj.max() - proj.min()
    k = CLUB_BLOCKS * 16 / HAND_SCALE / (length * 16)          # Modelleinheiten je Figurpixel
    grip = (T @ np.r_[centroid(parts, "club", 2), 1.0])[:3]
    return T, k, (grip, GRIP_AT)


# ------------------------------------------------------------------------------------ Inventarbilder (Rasterizer)
def _face_corners(face, f, t):
    """Ecken einer Flaeche in der Reihenfolge (u1,v1), (u2,v1), (u2,v2), (u1,v2), von aussen gesehen."""
    x0, y0, z0 = f; x1, y1, z1 = t
    return {
        # 0.58.5: wie im Spiel geprueft (Gesicht des Schaedels): Nord/Sued und Ost/West um 180 Grad gedreht
        "south": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "north": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "east":  [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "west":  [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "up":    [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down":  [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


def model_faces(elements, M=np.eye(4)):
    """Alle Flaechen als (vier Punkte, vier UV) in Modelleinheiten; M bildet Modellpunkte (Einheiten) weiter ab."""
    out = []
    for el in elements:
        r = el.get("rotation")
        if r and "axis" in r:
            ax = {"x": 0, "y": 1, "z": 2}[r["axis"]]
            ang = [0.0, 0.0, 0.0]; ang[ax] = r["angle"]
            R = rot_xyz(*ang); o = np.array(r["origin"], float)
        elif r:
            R = rot_xyz(r["x"], r["y"], r["z"]); o = np.array(r["origin"], float)
        else:
            R = np.eye(3); o = np.zeros(3)
        for face, spec in el["faces"].items():
            q = np.array(_face_corners(face, el["from"], el["to"]), float)
            q = np.array([(M @ np.r_[o + R @ (p - o), 1.0])[:3] for p in q])
            u1, v1, u2, v2 = spec["uv"]
            out.append((q, [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]))
    return out


def rasterize(faces, tex, yaw, pitch, size=ICON, ss=8, light=(-0.45, 0.75, -0.5), gain=1.12, sat=1.15):
    """Orthografisch zeichnen: Kamera dreht yaw um y (0 = von Norden, also aufs Gesicht), pitch von oben."""
    a, b = np.radians(yaw), np.radians(pitch)
    d = np.array([np.sin(a) * np.cos(b), -np.sin(b), np.cos(a) * np.cos(b)])      # Blickrichtung
    up0 = np.array([0.0, 1.0, 0.0])
    right = np.cross(d, up0); right /= np.linalg.norm(right)
    up = np.cross(right, d)
    Lg = np.array(light, float); Lg /= np.linalg.norm(Lg)
    proj = lambda p: (p @ right, p @ up, -(p @ d))
    allp = np.array([proj(p) for q, _ in faces for p in q])
    lo, hi = allp[:, :2].min(0), allp[:, :2].max(0)
    N = size * ss
    sc = (N - 2 * ss) / (hi - lo).max()
    off = (np.array([N, N]) - (hi - lo) * sc) / 2
    img = np.zeros((N, N, 4)); zb = np.full((N, N), -1e9)
    th, tw = tex.shape[:2]
    for q, uv in faces:
        n = np.cross(q[1] - q[0], q[3] - q[0]); nl = np.linalg.norm(n)
        if nl < 1e-9: continue
        n /= nl
        if np.dot(n, d) >= 0: continue                                        # Rueckseite
        shade = 0.62 + 0.38 * max(0.0, float(np.dot(n, -Lg)))
        P = np.array([proj(p) for p in q])
        X = (P[:, 0] - lo[0]) * sc + off[0]; Y = N - ((P[:, 1] - lo[1]) * sc + off[1]); Z = P[:, 2]
        UV = np.array(uv, float)
        for tri in ((0, 1, 2), (0, 2, 3)):
            xs, ys, zs, uvs = X[list(tri)], Y[list(tri)], Z[list(tri)], UV[list(tri)]
            x0, x1 = int(max(0, np.floor(xs.min()))), int(min(N - 1, np.ceil(xs.max())))
            y0, y1 = int(max(0, np.floor(ys.min()))), int(min(N - 1, np.ceil(ys.max())))
            den = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(den) < 1e-12 or x1 < x0 or y1 < y0: continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            w0 = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / den
            w1 = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / den
            w2 = 1 - w0 - w1
            inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
            if not inside.any(): continue
            z = w0 * zs[0] + w1 * zs[1] + w2 * zs[2]
            u = w0 * uvs[0, 0] + w1 * uvs[1, 0] + w2 * uvs[2, 0]
            v = w0 * uvs[0, 1] + w1 * uvs[1, 1] + w2 * uvs[2, 1]
            tu = np.clip((u / 16 * tw).astype(int), 0, tw - 1); tv = np.clip((v / 16 * th).astype(int), 0, th - 1)
            col = tex[tv, tu]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            ok = inside & (z > sub) & (col[..., 3] > 0.5)
            sub[ok] = z[ok]
            im = img[y0:y1 + 1, x0:x1 + 1]
            im[ok, :3] = col[ok, :3] * shade
            im[ok, 3] = 1.0
    # verkleinern: Pixel gilt als bedeckt ab 35 %, Farbe = Mittel der bedeckten Teilpixel
    blk = img.reshape(size, ss, size, ss, 4)
    cov = blk[..., 3].mean(axis=(1, 3))
    rgb = (blk[..., :3] * blk[..., 3:4]).sum(axis=(1, 3)) / np.maximum(blk[..., 3].sum(axis=(1, 3)), 1e-9)[..., None]
    out = np.zeros((size, size, 4), np.uint8)
    on = cov >= 0.35
    # Farbe: Mittel aus dem inneren Viertel (scharf, kleine Details wie die Augen bleiben), sonst aller bedeckten
    q0, q1 = ss // 4, ss - ss // 4
    inner = blk[:, q0:q1, :, q0:q1, :]
    ia = inner[..., 3].sum(axis=(1, 3))
    irgb = (inner[..., :3] * inner[..., 3:4]).sum(axis=(1, 3)) / np.maximum(ia, 1e-9)[..., None]
    rgb = np.where((ia > 0)[..., None], irgb, rgb)
    rgb = np.clip(rgb * gain, 0, 1)
    if sat != 1.0:
        g = rgb.mean(-1, keepdims=True); rgb = np.clip(g + (rgb - g) * sat, 0, 1)
    out[on, :3] = (rgb[on] * 255).astype(np.uint8)
    out[on, 3] = 255
    # dunkle Umrandung wie bei Minecraft-Symbolen
    edge = np.zeros_like(on)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= np.roll(np.roll(on, dy, 0), dx, 1)
    edge &= ~on
    edge[0, :] &= on[1, :]; edge[-1, :] &= on[-2, :]; edge[:, 0] &= on[:, 1]; edge[:, -1] &= on[:, -2]
    out[edge] = (26, 12, 10, 255)
    return out


def write_icon(name, img):
    from PIL import Image
    path = os.path.join(gp.ASSETS, "textures", "item", "reward", name + ".png")
    Image.fromarray(img, "RGBA").save(path)
    return path


def load_tex(key):
    from PIL import Image
    return np.asarray(Image.open(os.path.join(gp.ASSETS, "textures", key.split(":")[1] + ".png")).convert("RGBA")).astype(float) / 255


def statue_faces(parts):
    """Ganze Figur in der Grundhaltung (ohne TNT), Modelleinheiten in Weltlage, Gesicht nach Norden gedreht."""
    T = head_frame(parts)
    faces = []
    for n, (model, M) in parts.items():
        if n == "tnt": continue
        A = T @ M
        S = np.diag([16, 16, 16, 1.0]) @ A @ np.array([[1 / 16, 0, 0, -0.5], [0, 1 / 16, 0, -0.5], [0, 0, 1 / 16, -0.5], [0, 0, 0, 1]])
        faces += model_faces(model["elements"], S)
    return faces


# ------------------------------------------------------------------------- Inventarbilder 16 x 16 (Pixelvorlagen)
# Wie die uebrigen Belohnungen (gen_rewards): Zeichen = Farbe, "." frei, "o" Umriss. Danach bekommt jeder Pixel, der an
# eine Farbe grenzt, automatisch den dunklen Umriss (Minecraft-Stil).
ICON_PAL = {
    "o": "#120c0e", "G": "#77737a", "g": "#4f4b52", "L": "#a19da4",          # Umriss, graue Haut
    "H": "#5b4a3d", "h": "#9c8a6c", "P": "#ddd0ae",                          # Horn dunkel, mittel, Spitze
    "R": "#ff3c14", "r": "#9b1c12", "W": "#ece4c6", "M": "#2a0d0c",          # Augen/Glut, Zaehne, Rachen
    "k": "#2a262e", "Y": "#e0b23a", "F": "#6b4a30", "f": "#4a3220",          # Fluegelknochen, Gold, Fell
    "S": "#3a3640", "s": "#76717e", "b": "#5a3d2a", "B": "#8a6446", "D": "#241c1c",   # Stahl, Flansch, Griff, Huf
}
ICON_SKULL = [      # Satans Kopf von vorn: Watussi-Hoerner, drei rote Augen, Unterbiss mit Hauern
    "oPo..........oPo",
    "ohPo........oPho",
    "ohho........ohho",
    "ohho........ohho",
    ".ohho......ohho.",
    ".ohHHo....oHHho.",
    "..ohHHooooHHho..",
    "...oHGGRRGGHo...",
    "...oLLLLLLLLo...",
    "...oGRrGGrRGo...",
    "...oGGgLLgGGo...",
    "...oWMMMMMMWo...",
    "..ogWWWWWWWWgo..",
    "..oggWggggWggo..",
    "...oggggggggo...",
    "....oooooooo....",
]
ICON_CLUB = [       # Flanschkeule schraeg wie ein Schwert: Kopf oben rechts, Griff unten links
    "...........s..s.",
    "..........sSsSSs",
    ".........sSRSSRS",
    "..........SSSRSs",
    ".........sSRSSSS",
    "........YsSSRSs.",
    ".......SSY.sSs..",
    "......SS.....s..",
    ".....YSS........",
    "....SSY.........",
    "...SS...........",
    "..BbY...........",
    ".bBb............",
    "bBb.............",
    "Sb..............",
    "s...............",
]
ICON_STATUE = [     # die ganze Figur von vorn: Hoerner, drei Augen, grauer Oberkoerper mit Pentagramm, Bockbeine, Keule
    "P..............P",
    "hP............Ph",
    ".hhH.GGRRGG.Hhh.",
    "..hHHGRGGRGHHh..",
    ".....WMMMMW.....",
    "....LLLLLLLL....",
    "...LLGGRRGGLL...",
    "...LGGRGGRGGL...",
    "..GYGGGGGGGGYG..",
    "..GG.FFFFFF.GG..",
    "..GG.FFffFF.GG..",
    ".sSs.FF..FF.....",
    ".SRS.FF..FF.....",
    ".sSs..F..F......",
    "......FF.FF.....",
    ".....DDD.DDD....",
]


def pixel_icon(rows):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    img = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".": continue
            h = ICON_PAL[ch].lstrip("#")
            img[y, x] = (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
    filled = img[..., 3] > 0
    ol = tuple(int(ICON_PAL["o"].lstrip("#")[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    for y in range(16):
        for x in range(16):
            if filled[y, x]: continue
            if any(0 <= y + dy < 16 and 0 <= x + dx < 16 and filled[y + dy, x + dx] and rows[y + dy][x + dx] != "o"
                   for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img[y, x] = ol
    return img


def main(preview=None):
    parts = satan_parts()
    skull, e1, k1, s1, _ = bake_group(parts, HEAD_PARTS, head_frame(parts), shift=SKULL_SHIFT)
    T, k, anchor = club_layout(parts)
    club, e2, k2, s2, _ = bake_group(parts, CLUB_PARTS, T, k, anchor)
    skull["display"] = head_display(skull)
    club["display"] = CLUB_DISPLAY
    gp.write_json(os.path.join(gp.ASSETS, "models", "item", "reward", "skull_3d.json"), skull)
    gp.write_json(os.path.join(gp.ASSETS, "models", "item", "reward", "sword_3d.json"), club)
    # Inventar: flache Bilder (item/reward/<name>, Modell "generated" bzw. "handheld"), sonst das 3D-Modell
    for name, mid in (("skull", "skull_3d"), ("sword", "sword_3d")):
        gp.write_json(os.path.join(gp.ASSETS, "items", "reward", name + ".json"), {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"{NS}:item/reward/{name}"}}],
            "fallback": {"type": "minecraft:model", "model": f"{NS}:item/reward/{mid}"}}})
    tex = load_tex(skull["textures"]["0"])
    icons = {"skull": pixel_icon(ICON_SKULL), "sword": pixel_icon(ICON_CLUB), "satan_statue": pixel_icon(ICON_STATUE)}
    for name, img in icons.items():
        write_icon(name, img)
    print("Schaedel: %d Elemente, Fehler %.4f, auf dem Kopf %s | Keule: %d Elemente, Fehler %.4f | Bilder: %s"
          % (len(skull["elements"]), e1, skull["display"]["head"], len(club["elements"]), e2, ", ".join(icons)))
    if preview:
        from PIL import Image
        row = np.concatenate([np.pad(np.kron(img, np.ones((16, 16, 1), np.uint8)), ((16, 16), (16, 16), (0, 0))) for img in icons.values()], 1)
        bg = np.zeros_like(row); bg[..., :3] = (139, 139, 139); bg[..., 3] = 255
        a = row[..., 3:4] / 255.0
        Image.fromarray((row[..., :3] * a + bg[..., :3] * (1 - a)).astype(np.uint8)).save(os.path.join(preview, "symbole.png"))


if __name__ == "__main__":
    main(sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None)
