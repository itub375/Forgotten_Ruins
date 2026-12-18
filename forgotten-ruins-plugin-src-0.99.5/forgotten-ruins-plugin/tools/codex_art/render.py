"""Kleiner Software-Renderer fuer die Figuren aus gen_models.py (Codex-Bilder und Gemaelde, 0.45).

Rendert eine oder mehrere Figuren orthografisch mit Z-Puffer und liefert neben dem Farbbild auch Tiefe, Licht,
Flaechen-Kennung und Maske. Die Stile (stile.py) machen daraus Tinte, Holzschnitt oder Pixelart.

Koordinaten wie in gen_models: Pixel, y nach unten, Vorderseite = -z.
"""
import math, os, sys
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import gen_models as gm  # noqa: E402


def figure(kind, variant=0, finish=None, weathered=False, seed=11, pose=None):
    """Baut eine Figur samt Textur. Rueckgabe (Teil der Variante, Texturbild RGBA).
    kind: Statue aus gen_models (engel, teufel, michael, behemoth) oder Diener aus gen_servants (diener_engel ...).
    pose: siehe apply_pose (nur fuer die Codex-Bilder, das Spielmodell bleibt unveraendert)."""
    if kind.startswith("diener_"):
        import gen_servants as gs
        root = gs.build(kind)
        gm.pack(root)
        img = np.zeros((root.tex, root.tex, 4), np.uint8)
        gs.paint(img, kind, root, seed)
    else:
        root = gm.build(kind)
        gm.pack(root)
        img = np.zeros((root.tex, root.tex, 4), np.uint8)
        gm.paint(img, kind, root, weathered, seed=seed, finish=finish)
    v = root.children[variant]
    if pose:
        apply_pose(v, pose)
    return v, img


def _parent(part, name):
    for c in part.children:
        if c.name == name:
            return part
        r = _parent(c, name)
        if r is not None:
            return r
    return None


def split_limb(v, name, at, new_name):
    """Teilt ein Glied ohne Gelenk (z. B. Bein der Diener) bei lokaler Hoehe at in zwei Teile: der untere wird
    Kind new_name mit Drehpunkt (0, at, 0). Nur fuer die Zeichnungen (Textur wird mitgenommen, nicht neu verteilt)."""
    p = _find(v, name)
    lower = gm.Part(new_name, pivot=(0, at, 0), style=p.style)
    keep = []
    for b in p.boxes:
        (x, y, z), (w, h, d) = b["o"], b["s"]
        if y + h <= at:
            keep.append(b)
        elif y >= at:
            nb = dict(b); nb["o"] = (x, y - at, z); lower.boxes.append(nb)
        else:
            top = dict(b); top["s"] = (w, at - y, d); keep.append(top)
            bot = dict(b); bot["o"] = (x, 0, z); bot["s"] = (w, y + h - at, d); lower.boxes.append(bot)
    p.boxes = keep
    p.children.append(lower)
    return lower


def remove_part(v, name):
    par = _parent(v, name)
    if par is not None:
        par.children = [c for c in par.children if c.name != name]


def _find(part, name):
    if part.name == name:
        return part
    for c in part.children:
        r = _find(c, name)
        if r is not None:
            return r
    return None


def apply_pose(v, pose):
    for rm in pose.get("_remove", ()):
        remove_part(v, rm)
    for name, at, new in pose.get("_split", ()):
        split_limb(v, name, at, new)
    _apply(v, pose)


def _apply(v, pose):
    """Pose fuer ein Codex-Bild.
    pose = {"teilname": (drx, dry, drz), ...}         Drehung zusaetzlich zur Modellpose (Bogenmass, lokale Achsen)
           "_group": [((namen...), (px, py, pz), (drx, dry, drz)), ...]
                                                        Geschwister gemeinsam um einen Punkt drehen (z. B. Oberarm
                                                        und Unterarm der Engel, die nicht verschachtelt sind)
           "_root": (drx, dry, drz)                     ganze Figur neigen (um die Huefte)"""
    for name, d in pose.items():
        if name.startswith("_"):
            continue
        p = _find(v, name)
        if p is None:
            raise KeyError(f"Teil {name} fehlt")
        p.rot = tuple(a + b for a, b in zip(p.rot, d))
    for names, pivot, d in pose.get("_group", ()):
        Rd = gm.rotm(*d)
        for n in names:
            p = _find(v, n)
            if p is None:
                raise KeyError(f"Teil {n} fehlt")
            p.pre = (np.array(pivot, float), Rd)
    if "_root" in pose:
        v.rot = tuple(a + b for a, b in zip(v.rot, pose["_root"]))


def boxes_world(part, M=np.eye(3), T=np.zeros(3), weathered=False, out=None):
    """Alle Quader mit ihrer Weltlage: (Box, Rotationsmatrix, Verschiebung)."""
    out = [] if out is None else out
    if weathered and part.broken:
        return out
    R = gm.rotm(*part.rot)
    pre = getattr(part, "pre", None)          # Posen (0.45.5): Drehung einer Gruppe um einen gemeinsamen Punkt
    if pre is not None:
        P, Rd = pre
        M2 = M @ Rd @ R
        T2 = T + M @ (P + Rd @ (np.array(part.pivot, float) - P))
    else:
        M2 = M @ R
        T2 = T + M @ np.array(part.pivot, float)
    for b in part.boxes:
        out.append((b, M2, T2))
    for ch in part.children:
        boxes_world(ch, M2, T2, weathered, out)
    return out


class Scene:
    """Sammelt Flaechen: (Ecke o, Kante du, Kante dv, Textur oder Farbe, Texturrechteck, Glanz)."""

    def __init__(self):
        self.faces = []
        self.fit = []          # je Flaeche: zaehlt sie fuer den Bildausschnitt?
        self.is_fig = []       # je Flaeche: gehoert sie zu einer Figur?

    def add_figure(self, kind, variant=0, finish=None, weathered=False, pos=(0, 0, 0), yaw=0.0, scale=1.0, seed=11,
                   pose=None, fit=True, ground=None):
        """ground: Figur senkrecht so verschieben, dass ihr tiefster Punkt auf dieser Hoehe steht (z. B. 24)."""
        part, img = figure(kind, variant, finish, weathered, seed, pose)
        start = len(self.faces)
        Ry = gm.rotm(0, yaw, 0) * scale
        P = np.array(pos, float)
        for b, M, T in boxes_world(part, weathered=weathered):
            for (u, v, fw, fh), o, du, dv in gm.face_frames(b):
                if fw <= 0 or fh <= 0:
                    continue
                o = Ry @ (M @ np.array(o, float) + T) + P
                du = Ry @ (M @ np.array(du, float))
                dv = Ry @ (M @ np.array(dv, float))
                self.faces.append((o, du, dv, img, (u, v, fw, fh), 0.0))
                self.fit.append(fit)
                self.is_fig.append(True)
        if ground is not None:
            ymax = max(max(o[1], (o + du)[1], (o + dv)[1], (o + du + dv)[1]) for o, du, dv, *_ in self.faces[start:])
            dy = ground - ymax
            for i in range(start, len(self.faces)):
                o, du, dv, *rest = self.faces[i]
                self.faces[i] = (o + np.array([0, dy, 0]), du, dv, *rest)
        return self

    def add_box(self, x, y, z, w, h, d, color, glow=0.0, noise=0.0, seed=0, texel=1.0, fit=True):
        """Einfarbiger Quader (Sockel, Bogen, Boden ...). glow = selbstleuchtend (0..1)."""
        rng = np.random.default_rng(abs(int(seed)))
        x0, y0, z0 = x, y, z
        x1, y1, z1 = x + w, y + h, z + d
        quads = [((x0, y0, z0), (w, 0, 0), (0, h, 0)), ((x1, y0, z1), (-w, 0, 0), (0, h, 0)),
                 ((x0, y0, z1), (0, 0, -d), (0, h, 0)), ((x1, y0, z0), (0, 0, d), (0, h, 0)),
                 ((x0, y0, z1), (w, 0, 0), (0, 0, -d)), ((x0, y1, z0), (w, 0, 0), (0, 0, d))]
        for o, du, dv in quads:
            lu = np.linalg.norm(du); lv = np.linalg.norm(dv)
            fw = max(1, int(round(lu / texel))); fh = max(1, int(round(lv / texel)))
            tex = np.empty((fh, fw, 4), np.uint8)
            c = np.array(color, float) + rng.normal(0, noise, (fh, fw, 1)) + rng.normal(0, noise * 0.4, (fh, fw, 3))
            tex[..., :3] = np.clip(c, 0, 255)
            tex[..., 3] = 255
            self.faces.append((np.array(o, float), np.array(du, float), np.array(dv, float), tex, (0, 0, fw, fh), glow))
            self.fit.append(fit)
            self.is_fig.append(False)
        return self


def render(scene, size=(800, 800), yaw=-0.35, pitch=0.12, light=(-0.55, -0.75, -0.6), margin=0.06, fit=None,
           ambient=0.38, shift=(0.0, 0.0)):
    """Rendert die Szene. Rueckgabe dict mit rgb (float 0..1), albedo, shade, depth, face, mask, glow, normal_z.

    fit: (xmin, xmax, ymin, ymax) in Kameraraum fest vorgeben, sonst aus der Szene.
    """
    W, H = size
    V = gm.rotm(pitch, 0, 0) @ gm.rotm(0, yaw, 0)
    L = np.array(light, float); L /= np.linalg.norm(L)

    # Kamerakoordinaten aller Ecken fuer die Einpassung
    if fit is None:
        pts = []
        use = getattr(scene, "fit", None)
        for i, (o, du, dv, *_) in enumerate(scene.faces):
            if use and not use[i]:
                continue
            for c in (o, o + du, o + dv, o + du + dv):
                pts.append(V @ c)
        pts = np.array(pts)
        xmin, ymin = pts[:, 0].min(), pts[:, 1].min()
        xmax, ymax = pts[:, 0].max(), pts[:, 1].max()
    else:
        xmin, xmax, ymin, ymax = fit
    sx = (W * (1 - 2 * margin)) / (xmax - xmin)
    sy = (H * (1 - 2 * margin)) / (ymax - ymin)
    s = min(sx, sy)
    ox = W / 2 - s * (xmin + xmax) / 2 + shift[0] * W        # shift: Figur im Bild verschieben (Anteil)
    oy = H / 2 - s * (ymin + ymax) / 2 + shift[1] * H

    zbuf = np.full((H, W), np.inf)
    albedo = np.zeros((H, W, 3))
    shade = np.zeros((H, W))
    face = np.full((H, W), -1, np.int32)
    glow = np.zeros((H, W))
    nz = np.zeros((H, W))
    nrm = np.zeros((H, W, 3))

    for fi, (o, du, dv, tex, (u, v, fw, fh), gl) in enumerate(scene.faces):
        co, cu, cv = V @ o, V @ du, V @ dv
        n = np.cross(cu, cv)
        nl = np.linalg.norm(n)
        if nl < 1e-9:
            continue
        n /= nl
        # nach vorn zur Kamera (-z) zeigen lassen; beidseitig zeichnen
        if n[2] > 0:
            n = -n
        lam = max(0.0, float(n @ (V @ L)))   # L zeigt zur Lichtquelle
        sh = ambient + (1 - ambient) * lam
        # Bildschirm-Affinabbildung: Texel (a,b) in [0,fw]x[0,fh] -> Pixel
        A = np.array([[cu[0] / fw, cv[0] / fh], [cu[1] / fw, cv[1] / fh]]) * s
        det = np.linalg.det(A)
        if abs(det) < 1e-9:
            continue
        b0 = np.array([co[0] * s + ox, co[1] * s + oy])
        corners = np.array([b0, b0 + A @ [fw, 0], b0 + A @ [0, fh], b0 + A @ [fw, fh]])
        x0 = max(0, int(math.floor(corners[:, 0].min()))); x1 = min(W - 1, int(math.ceil(corners[:, 0].max())))
        y0 = max(0, int(math.floor(corners[:, 1].min()))); y1 = min(H - 1, int(math.ceil(corners[:, 1].max())))
        if x1 < x0 or y1 < y0:
            continue
        yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
        Ai = np.linalg.inv(A)
        px = xx + 0.5 - b0[0]; py = yy + 0.5 - b0[1]
        a = Ai[0, 0] * px + Ai[0, 1] * py
        bb = Ai[1, 0] * px + Ai[1, 1] * py
        inside = (a >= 0) & (a < fw) & (bb >= 0) & (bb < fh)
        if not inside.any():
            continue
        z = co[2] + cu[2] * (a / fw) + cv[2] * (bb / fh)
        sub = zbuf[y0:y1 + 1, x0:x1 + 1]
        win = inside & (z < sub - 1e-6)
        if not win.any():
            continue
        ti = np.clip(bb.astype(int), 0, fh - 1) + v
        tj = np.clip(a.astype(int), 0, fw - 1) + u
        col = tex[ti, tj, :3] / 255.0
        alpha = tex[ti, tj, 3]
        win &= alpha > 8
        sub[win] = z[win]
        albedo[y0:y1 + 1, x0:x1 + 1][win] = col[win]
        shade[y0:y1 + 1, x0:x1 + 1][win] = sh
        face[y0:y1 + 1, x0:x1 + 1][win] = fi
        glow[y0:y1 + 1, x0:x1 + 1][win] = gl
        nz[y0:y1 + 1, x0:x1 + 1][win] = -n[2]
        nrm[y0:y1 + 1, x0:x1 + 1][win] = n

    mask = face >= 0
    isf = np.array(getattr(scene, "is_fig", []) or [True] * len(scene.faces), bool)
    figmask = mask & isf[np.clip(face, 0, None)]
    rgb = albedo * (shade[..., None] * (1 - glow[..., None]) + glow[..., None])
    depth = np.where(mask, zbuf, np.nan)
    return {"rgb": np.clip(rgb, 0, 1), "albedo": albedo, "shade": shade, "depth": depth, "face": face,
            "mask": mask, "figmask": figmask, "glow": glow, "nz": nz, "nrm": nrm, "scale": s, "offset": (ox, oy), "view": V}
