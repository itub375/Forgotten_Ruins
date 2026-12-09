"""Codex-Bilder der Orte (0.48.4): Altar, Kirche, Friedhof, Kloster als Federzeichnung.

Die Bauten kommen direkt aus den Strukturdateien des Datapacks (src/main/resources/datapack/.../structure/*.nbt).
Jeder Block wird ein Quader (Platten halb, Mauern/Zaeune als Pfosten, Kleinkram klein, Pflanzen weg), verdeckte
Flaechen fallen weg. Statuen auf den Sockeln setzt das Bild selbst dazu (im Spiel sind es Wesen, keine Bloecke).

Kamera: entweder parallel (yaw/pitch wie bei den Figuren) oder mit Fluchtpunkt (eye/look in Bloecken), damit man
an der Kirche hochschauen kann. Koordinaten der Szene: 16 Einheiten je Block, y zeigt nach unten (wie die Figuren).
"""
import math, os, sys
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
import render as R  # noqa: E402

STRUCT = os.path.join(ROOT, "src", "main", "resources", "datapack", "data", "forgotten_ruins", "structure")
U = 16.0

SKIP = {"air", "cave_air", "structure_void", "jigsaw", "light", "barrier", "cobweb", "vine", "glow_lichen",
        "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "sweet_berry_bush", "moss_carpet",
        "brown_mushroom", "red_mushroom", "wither_rose", "lily_pad", "pointed_dripstone", "hanging_roots",
        "weeping_vines", "twisting_vines", "weeping_vines_plant", "twisting_vines_plant", "redstone_wire",
        "tripwire", "rail", "ladder", "lever"}
FLOWERISH = ("tulip", "poppy", "dandelion", "daisy", "bluet", "allium", "orchid", "cornflower", "lily_of_the_valley",
             "torchflower", "pink_petals", "leaf_litter", "wildflowers", "bush", "sapling", "button", "sign",
             "torch", "pressure_plate", "rose")


def load(name):
    import nbtlib
    f = nbtlib.load(os.path.join(STRUCT, name + ".nbt"))
    pal = [(str(p["Name"]).split(":")[1], {k: str(v) for k, v in p.get("Properties", {}).items()}) for p in f["palette"]]
    out = {}
    for b in f["blocks"]:
        x, y, z = (int(v) for v in b["pos"])
        n, props = pal[int(b["state"])]
        if n in SKIP or any(s in n for s in FLOWERISH):
            continue
        out[(x, y, z)] = (n, props)
    return out, [int(v) for v in f["size"]]


def color(n):
    import preview_structures as PS
    extra = {"calcite": (224, 225, 220), "quartz_block": (235, 230, 222), "smooth_quartz": (235, 230, 222),
             "sandstone": (216, 203, 155), "cut_sandstone": (218, 206, 158), "smooth_sandstone": (220, 208, 160),
             "chiseled_sandstone": (214, 200, 150), "bricks": (150, 97, 83), "mud_bricks": (137, 104, 79),
             "terracotta": (152, 94, 67), "white_terracotta": (210, 178, 161), "copper": (190, 110, 80),
             "oxidized_copper": (82, 162, 132), "weathered_copper": (108, 153, 110), "exposed_copper": (161, 125, 103),
             "water": (60, 90, 200), "glass": (200, 220, 230), "gold_block": (246, 208, 61), "bell": (230, 190, 60),
             "white_wool": (234, 236, 236), "red_wool": (160, 39, 34), "bookshelf": (117, 94, 59), "lectern": (160, 125, 80)}
    for k, v in extra.items():
        if n == k or n.startswith(k) or n.endswith(k):
            return v
    for key in ("oxidized_cut_copper", "weathered_cut_copper", "exposed_cut_copper", "cut_copper"):
        if n.startswith(key):
            return {"oxidized": (82, 162, 132), "weathered": (108, 153, 110), "exposed": (161, 125, 103)}.get(key.split("_")[0], (190, 110, 80))
    if "glass" in n:
        return (200, 215, 225)
    if "quartz" in n:
        return (232, 228, 220)
    if "calcite" in n:
        return (224, 225, 220)
    if "sandstone" in n:
        return (216, 203, 155)
    if "brick" in n and "stone" not in n and "deepslate" not in n and "mud" not in n and "nether" not in n and "tuff" not in n:
        return (150, 97, 83)
    c = PS.color(n)
    return c if c != (150, 60, 150) else (140, 135, 125)


def shape(n, p):
    """Quader innerhalb des Blocks: (x0, y0, z0, x1, y1, z1) in Blockanteilen, y nach oben; voll = deckt Nachbarn."""
    if n.endswith("_slab"):
        t = p.get("type", "bottom")
        return [(0, 0.5, 0, 1, 1, 1)] if t == "top" else [(0, 0, 0, 1, 1, 1)] if t == "double" else [(0, 0, 0, 1, 0.5, 1)], t == "double"
    if n.endswith("_stairs"):
        top = p.get("half") == "top"
        f = p.get("facing", "north")
        base = (0, 0.5, 0, 1, 1, 1) if top else (0, 0, 0, 1, 0.5, 1)
        hy = (0, 0.5) if top else (0.5, 1)
        step = {"north": (0, hy[0], 0, 1, hy[1], 0.5), "south": (0, hy[0], 0.5, 1, hy[1], 1),
                "west": (0, hy[0], 0, 0.5, hy[1], 1), "east": (0.5, hy[0], 0, 1, hy[1], 1)}[f]
        return [base, step], False
    if n.endswith("carpet") or n.endswith("_trapdoor") and p.get("open") != "true":
        return [(0, 0, 0, 1, 0.1, 1)], False
    if n.endswith("_wall") or n.endswith("fence") or n in ("iron_bars", "chain") or n.endswith("_pane"):
        return [(0.3, 0, 0.3, 0.7, 1, 0.7)], False
    if n in ("candle", "lantern", "soul_lantern", "skeleton_skull", "flower_pot", "end_rod") or n.endswith("_candle") \
            or n.endswith("_skull") or n.endswith("_head") or n.startswith("potted_"):
        return [(0.32, 0, 0.32, 0.68, 0.45, 0.68)], False
    if n in ("chest", "trapped_chest", "ender_chest"):
        return [(0.06, 0, 0.06, 0.94, 0.88, 0.94)], False
    if n.endswith("_door") or n.endswith("_fence_gate") or n.endswith("_trapdoor"):
        return [(0, 0, 0.4, 1, 1, 0.6)], False
    if n.endswith("_leaves"):
        return [(0, 0, 0, 1, 1, 1)], False                      # verdeckt nichts (luftig)
    if n in ("water", "lava"):
        return [(0, 0, 0, 1, 0.88, 1)], False
    return [(0, 0, 0, 1, 1, 1)], True


class Camera:
    """Fluchtpunkt-Kamera: Augpunkt und Blickziel in Bloecken (y nach oben), Brennweite als Bildanteil."""

    def __init__(self, eye, look, focal=1.0):
        self.E = np.array(eye, float) * U
        f = np.array(look, float) * U - self.E
        self.f = f / np.linalg.norm(f)
        r = np.cross(self.f, (0, 1, 0))
        self.r = r / np.linalg.norm(r)
        self.u = np.cross(self.r, self.f)
        self.focal = focal

    def proj(self, P):
        d = P - self.E
        Z = d @ self.f
        if Z < U * 0.5:
            return None
        X = d @ self.r
        Y = -(d @ self.u)
        k = self.focal * 1000.0 / Z
        return np.array([X * k, Y * k, Z])


def build_scene(blocks, keep=None, cam=None, seed=3, is_fig=False, pale=0.5):
    """Szene aus Bloecken. keep(x, y, z, name) -> bool. Welt-y nach oben, Szene-y nach unten."""
    sc = R.Scene()
    full = {pos for pos, (n, p) in blocks.items() if shape(n, p)[1] and not n.endswith("_leaves")
            and "glass" not in n}
    rng = np.random.default_rng(seed)
    for (x, y, z), (n, p) in blocks.items():
        if keep and not keep(x, y, z, n):
            continue
        boxes, _ = shape(n, p)
        c = np.array(color(n), float) * (1 - pale) + np.array([238, 232, 220]) * pale   # heller fuer die Tinte
        for (a0, b0, c0, a1, b1, c1) in boxes:
            X0, X1, Y0, Y1, Z0, Z1 = x + a0, x + a1, y + b0, y + b1, z + c0, z + c1
            quads = []
            whole = (a0, b0, c0, a1, b1, c1) == (0, 0, 0, 1, 1, 1)
            # (Ecke, Kante u, Kante v, Nachbar fuer das Weglassen)
            if not (whole and (x, y + 1, z) in full):
                quads.append(((X0, Y1, Z0), (X1 - X0, 0, 0), (0, 0, Z1 - Z0)))
            if not (whole and (x, y - 1, z) in full):
                quads.append(((X0, Y0, Z0), (X1 - X0, 0, 0), (0, 0, Z1 - Z0)))
            if not (whole and (x, y, z - 1) in full):
                quads.append(((X0, Y0, Z0), (X1 - X0, 0, 0), (0, Y1 - Y0, 0)))
            if not (whole and (x, y, z + 1) in full):
                quads.append(((X0, Y0, Z1), (X1 - X0, 0, 0), (0, Y1 - Y0, 0)))
            if not (whole and (x - 1, y, z) in full):
                quads.append(((X0, Y0, Z0), (0, 0, Z1 - Z0), (0, Y1 - Y0, 0)))
            if not (whole and (x + 1, y, z) in full):
                quads.append(((X1, Y0, Z0), (0, 0, Z1 - Z0), (0, Y1 - Y0, 0)))
            tex = np.empty((2, 2, 4), np.uint8)
            tex[..., :3] = np.clip(c + rng.normal(0, 6, 3), 0, 255)
            tex[..., 3] = 255
            for o, du, dv in quads:
                O = np.array([o[0], -o[1], o[2]]) * U
                DU = np.array([du[0], -du[1], du[2]]) * U
                DV = np.array([dv[0], -dv[1], dv[2]]) * U
                add_face(sc, O, DU, DV, tex, is_fig=is_fig)
    return sc


def add_face(sc, O, DU, DV, tex, cam=None, is_fig=True, glow=0.0):
    sc.faces.append((O, DU, DV, tex, (0, 0, tex.shape[1], tex.shape[0]), glow))
    sc.fit.append(True)
    sc.is_fig.append(is_fig)


def _w(P):
    """Szenenpunkt (y nach unten) -> Weltpunkt fuer die Kamera (y nach oben)."""
    return np.array([P[0], -P[1], P[2]])


def add_statue(sc, kind, variant, block, yaw, cam=None, weathered=True, finish=None):
    """Statue so auf den Block stellen, dass ihre Fuesse auf dessen Oberseite stehen."""
    tmp = R.Scene().add_figure(kind, variant, weathered=weathered, finish=finish, yaw=yaw)
    pts = np.array([c for o, du, dv, *_ in tmp.faces for c in (o, o + du, o + dv, o + du + dv)])
    ymax = pts[:, 1].max()
    cx, cz = (pts[:, 0].min() + pts[:, 0].max()) / 2, (pts[:, 2].min() + pts[:, 2].max()) / 2
    bx, by, bz = block
    shift = np.array([(bx + 0.5) * U - cx, -(by + 1) * U - ymax, (bz + 0.5) * U - cz])
    for (o, du, dv, img, rect, gl) in tmp.faces:
        O = o + shift
        sc.faces.append((O, du, dv, img, rect, gl))
        sc.fit.append(True)
        sc.is_fig.append(True)
    return sc


def render_persp(scene, cam, size=(896, 832), light=(-0.55, -0.75, -0.6), ambient=0.38, margin=0.05, fit=None, fov=None,
                 near=16.0):
    """Wie render.render, aber mit Fluchtpunkt: echte Tiefe und echte Flaechennormalen (Kanten bleiben sauber).
    Szene in Szenenkoordinaten (y nach unten, 16 je Block); cam = Camera (Bloecke, y nach oben)."""
    W, H = size
    L = np.array(light, float); L /= np.linalg.norm(L)
    E = cam.E * np.array([1, -1, 1])                       # Augpunkt in Szenenkoordinaten
    Rm = np.array([cam.r * [1, -1, 1], -cam.u * [1, -1, 1], cam.f * [1, -1, 1]])   # Szene -> Kamera (x rechts, y unten, z vor)
    F = cam.focal * 1000.0
    # Normalen fuer die Schraffur in einem waagrechten Kamerarahmen (nur Drehung um die Hochachse): Waende bleiben
    # Waende, Daecher Daecher, auch wenn die Kamera nach oben oder unten schaut
    fl = np.array([cam.f[0], 0.0, cam.f[2]]); fl /= np.linalg.norm(fl)
    rl = np.cross(fl, (0, 1, 0)); rl /= np.linalg.norm(rl)
    Rl = np.array([rl * [1, -1, 1], np.array([0.0, 1.0, 0.0]), fl * [1, -1, 1]])
    proj = []
    for (o, du, dv, tex, rect, gl) in scene.faces:
        P = np.array([o, o + du, o + du + dv, o + dv]) - E
        C = P @ Rm.T
        if (C[:, 2] < near).any():
            proj.append(None)
            continue
        proj.append(C)
    pts = np.array([[c[0] / c[2] * F, c[1] / c[2] * F] for C in proj if C is not None for c in C])
    if fov is not None:                                    # fester Bildausschnitt (Oeffnungswinkel waagrecht, Bogenmass)
        a = math.tan(fov / 2) * F
        fit = (-a, a, -a * H / W, a * H / W)
        margin = 0.0
    if fit is None:
        xmin, ymin = pts.min(0); xmax, ymax = pts.max(0)
    else:
        xmin, xmax, ymin, ymax = fit
    s = min(W * (1 - 2 * margin) / (xmax - xmin), H * (1 - 2 * margin) / (ymax - ymin))
    ox = W / 2 - s * (xmin + xmax) / 2; oy = H / 2 - s * (ymin + ymax) / 2
    zbuf = np.full((H, W), np.inf); albedo = np.zeros((H, W, 3)); shade = np.zeros((H, W))
    face = np.full((H, W), -1, np.int32); glow = np.zeros((H, W)); nrm = np.zeros((H, W, 3))
    for fi, ((o, du, dv, tex, (u, v, fw, fh), gl), C) in enumerate(zip(scene.faces, proj)):
        if C is None:
            continue
        n = np.cross(du, dv); nl = np.linalg.norm(n)
        if nl < 1e-9:
            continue
        n /= nl
        if n @ (E - o) < 0:
            n = -n
        lam = max(0.0, float(n @ L))
        sh = ambient + (1 - ambient) * lam
        nc = Rl @ n
        sx = C[:, 0] / C[:, 2] * F * s + ox; sy = C[:, 1] / C[:, 2] * F * s + oy
        iz = 1.0 / C[:, 2]
        uv = np.array([[0, 0], [fw, 0], [fw, fh], [0, fh]], float)
        for tri in ((0, 1, 2), (0, 2, 3)):
            xs, ys = sx[list(tri)], sy[list(tri)]
            x0 = max(0, int(math.floor(xs.min()))); x1 = min(W - 1, int(math.ceil(xs.max())))
            y0 = max(0, int(math.floor(ys.min()))); y1 = min(H - 1, int(math.ceil(ys.max())))
            if x1 < x0 or y1 < y0:
                continue
            den = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(den) < 1e-9:
                continue
            yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + 0.5
            w0 = ((ys[1] - ys[2]) * (xx - xs[2]) + (xs[2] - xs[1]) * (yy - ys[2])) / den
            w1 = ((ys[2] - ys[0]) * (xx - xs[2]) + (xs[0] - xs[2]) * (yy - ys[2])) / den
            w2 = 1 - w0 - w1
            inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
            if not inside.any():
                continue
            zi = w0 * iz[tri[0]] + w1 * iz[tri[1]] + w2 * iz[tri[2]]
            z = 1.0 / zi
            sub = zbuf[y0:y1 + 1, x0:x1 + 1]
            win = inside & (z < sub - 1e-6)
            if not win.any():
                continue
            a = (w0 * uv[tri[0], 0] * iz[tri[0]] + w1 * uv[tri[1], 0] * iz[tri[1]] + w2 * uv[tri[2], 0] * iz[tri[2]]) * z
            b = (w0 * uv[tri[0], 1] * iz[tri[0]] + w1 * uv[tri[1], 1] * iz[tri[1]] + w2 * uv[tri[2], 1] * iz[tri[2]]) * z
            ti = np.clip(b.astype(int), 0, fh - 1) + v
            tj = np.clip(a.astype(int), 0, fw - 1) + u
            col = tex[ti, tj, :3] / 255.0
            win &= tex[ti, tj, 3] > 8
            sub[win] = z[win]
            albedo[y0:y1 + 1, x0:x1 + 1][win] = col[win]
            shade[y0:y1 + 1, x0:x1 + 1][win] = sh
            face[y0:y1 + 1, x0:x1 + 1][win] = fi
            glow[y0:y1 + 1, x0:x1 + 1][win] = gl
            nrm[y0:y1 + 1, x0:x1 + 1][win] = nc
    mask = face >= 0
    isf = np.array(scene.is_fig, bool)
    figmask = mask & isf[np.clip(face, 0, None)]
    rgb = albedo * (shade[..., None] * (1 - glow[..., None]) + glow[..., None])
    # Tiefe in Szeneneinheiten skaliert wie im Parallelbild (Kantenschwelle 1.5)
    depth = np.where(mask, zbuf, np.nan)
    return {"rgb": np.clip(rgb, 0, 1), "albedo": albedo, "shade": shade, "depth": depth, "face": face,
            "mask": mask, "figmask": figmask, "glow": glow, "nz": -nrm[..., 2], "nrm": nrm, "scale": s, "offset": (ox, oy),
            "view": Rm}


# ---------------------------------------------------------------------- Ansichten fuer den Codex (0.48.4)
# Seiten-Id -> Einstellungen. eye/look in Bloecken der Strukturdatei, fov waagrecht (None = Bild einpassen).
# mode: "props" = Bauwerk hell und schlicht, die Statue hebt sich ab; "fig" = Bauwerk schraffiert wie eine Figur.
VIEWS = {
    # Altar: gerade von vorn, leicht erhoeht; Engel auf dem Sockel hinten in der Mitte
    "altaere_oberwelt": dict(nbt="forgotten_shrine", ymin=1, eye=(8.5, 10, 30), look=(8.5, 3.5, 6.5), fov=0.78,
                             mode="fig", tone=1.15, ground=(8, 8, 7.6), bg="wald", frame=True,
                             statues=[("engel", 0, (8, 2, 4), math.pi)]),
    # Kirche: von der Ecke am Turm, Blick nach oben
    "kirchen_oberwelt": dict(nbt="ruined_chapel", ymin=19, eye=(38, 21.5, 46), look=(24, 34, 24), fov=1.5,
                             mode="fig", tone=1.15, crop=True, noleaf=True, bg="wiese", frame=True, statues=[]),
    # Friedhof (eigene Seite seit 0.48.6): von vorn oben aus der Ecke am Tor
    "friedhoefe_oberwelt": dict(nbt="forgotten_graveyard_0", ymin=1, eye=(40, 17, 45), look=(16, 1, 13), fov=0.95,
                   mode="fig", tone=1.15, frame=True, bg="dorf", statues=[("engel", 0, (17, 2, 5), math.pi), ("klein_engel", 0, (14, 2, 31), 0.0),
                                                   ("klein_engel", 1, (20, 2, 31), 0.0)]),
    # Kloster: aus dem Garten-Innenhof zu den Zwiebeltuermen, Brunnen mit Raphael links im Bild
    "kloster_oberwelt": dict(nbt="forgotten_monastery", ymin=31, eye=(84, 38, 88), look=(46, 48, 20), fov=0.95,
                             mode="fig", tone=1.1, frame=True, statues=[("engel", 3, (71, 33, 73), -1.0)]),
}


def view_image(entry, size):
    import stile as S
    v = VIEWS[entry]
    b, _ = load(v["nbt"])
    ymin = v["ymin"]
    keep = lambda x, y, z, n: y >= ymin
    if v.get("ground"):
        gx, gz, r = v["ground"]
        k0 = keep
        keep = lambda x, y, z, n: k0(x, y, z, n) and (y > ymin or (x - gx) ** 2 + (z - gz) ** 2 <= r * r)
    if v.get("noleaf"):
        k1 = keep
        keep = lambda x, y, z, n: k1(x, y, z, n) and not n.endswith("leaves")
    if v.get("crop"):
        gy = ymin + 1
        cols = {(x, z) for (x, y, z), (n, _) in b.items() if y > gy + 1 and not n.endswith("leaves")}
        near = {(x + dx, z + dz) for (x, z) in cols for dx in range(-3, 4) for dz in range(-3, 4)}
        k2 = keep
        keep = lambda x, y, z, n: k2(x, y, z, n) and (y > gy or (x, z) in near)
    cam = Camera(v["eye"], v["look"], 1.0)
    sc = build_scene(b, keep=keep, is_fig=v["mode"] == "fig")
    for kind, var, blk, yaw in v["statues"]:
        add_statue(sc, kind, var, blk, yaw)
    if v.get("bg"):
        background(sc, v["bg"])
    out = render_persp(sc, cam, ambient=0.6, fov=v["fov"])
    img = S.tinte(out, size, background=None, tone=v["tone"], shadow=False, ground=False)
    if v.get("bg"):
        img = ground_strokes(img, out, cam, size, seed=len(entry))
    if v.get("frame"):
        img = frame(img)
    return img


def frame(img):
    """Doppelte Rahmenlinie in Tinte (fuer Bilder, die bis an den Rand gehen)."""
    out = img.copy()
    H, W = out.shape[:2]
    ink = (52, 34, 18)
    for (m, w) in ((1, 2), (5, 1)):
        for t in range(w):
            for (ys, xs) in ((slice(m + t, m + t + 1), slice(m, W - m)), (slice(H - m - t - 1, H - m - t), slice(m, W - m)),
                             (slice(m, H - m), slice(m + t, m + t + 1)), (slice(m, H - m), slice(W - m - t - 1, W - m - t))):
                out[ys, xs, :3] = ink
                out[ys, xs, 3] = 235
    # ausserhalb des inneren Rahmens nichts zeichnen
    inner = 6
    out[:1, :, 3] = 0; out[-1:, :, 3] = 0; out[:, :1, 3] = 0; out[:, -1:, 3] = 0
    return out


# ---------------------------------------------------------------------- Hintergrund (0.48.5)
# Alles im Hintergrund ist "Requisite" (is_fig=False): die Tinte zeichnet es heller und schlichter und laesst rund um
# den Ort einen freien Rand, so hebt sich das eigentliche Bauwerk klar ab.

def meadow(sc, cx, cz, top, radius, tile=6, hole=None):
    """Wiesenboden als Kacheln (flach, knapp unter der Oberkante des Ortes, damit dessen Boden vorn liegt)."""
    tex = np.empty((2, 2, 4), np.uint8); tex[..., :3] = (200, 212, 170); tex[..., 3] = 255
    y = -(top - 0.03) * U
    for gx in range(int(cx - radius), int(cx + radius), tile):
        for gz in range(int(cz - radius), int(cz + radius), tile):
            if (gx + tile / 2 - cx) ** 2 + (gz + tile / 2 - cz) ** 2 > radius ** 2:
                continue
            if hole and hole[0] <= gx and gx + tile <= hole[1] and hole[2] <= gz and gz + tile <= hole[3]:
                continue
            ov = 0.6                                              # Kacheln ueberlappen: keine Fugenlinien
            add_face(sc, np.array([(gx - ov) * U, y, (gz - ov) * U]), np.array([(tile + 2 * ov) * U, 0, 0]),
                     np.array([0, 0, (tile + 2 * ov) * U]), tex, is_fig=False)


def tree(bl, x, y, z, rng, kind="oak"):
    """Einfacher Baum aus Bloecken (fuer den Hintergrund). y = Bodenoberkante."""
    log, leaf = {"oak": ("oak_log", "oak_leaves"), "spruce": ("spruce_log", "spruce_leaves"),
                 "birch": ("birch_log", "birch_leaves")}[kind]
    h = int(rng.integers(5, 8)) if kind != "spruce" else int(rng.integers(7, 11))
    for k in range(h):
        bl[(x, y + k, z)] = (log, {})
    if kind == "spruce":
        for k in range(2, h + 1):
            r = max(0, min(3, (h - k + 1) // 2))
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if abs(dx) + abs(dz) <= r + 1 and (dx or dz or k >= h):
                        bl.setdefault((x + dx, y + k, z + dz), (leaf, {}))
        bl[(x, y + h, z)] = (leaf, {})
        return
    for k in range(h - 3, h + 1):
        r = 2 if k < h - 1 else 1
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if abs(dx) == r and abs(dz) == r and rng.random() < 0.6:
                    continue
                bl.setdefault((x + dx, y + k, z + dz), (leaf, {}))


def house(bl, x0, y, z0, w, d, rng):
    """Kleines Haus: Bruchsteinsockel, Fachwerk-Waende, Satteldach aus Treppen (First entlang x), Schornstein."""
    hw = 3
    for x in range(x0, x0 + w):
        for z in range(z0, z0 + d):
            edge = x in (x0, x0 + w - 1) or z in (z0, z0 + d - 1)
            if not edge:
                continue
            for k in range(hw):
                corner = x in (x0, x0 + w - 1) and z in (z0, z0 + d - 1)
                n = "cobblestone" if k == 0 else "dark_oak_log" if corner else "white_terracotta"
                bl[(x, y + k, z)] = (n, {})
    for k in range((d + 1) // 2):
        for x in range(x0 - 1, x0 + w + 1):
            bl[(x, y + hw + k, z0 + k)] = ("dark_oak_stairs", {"facing": "south", "half": "bottom"})
            bl[(x, y + hw + k, z0 + d - 1 - k)] = ("dark_oak_stairs", {"facing": "north", "half": "bottom"})
        for x in (x0, x0 + w - 1):                                   # Giebel
            for z in range(z0 + k + 1, z0 + d - 1 - k):
                bl[(x, y + hw + k, z)] = ("white_terracotta", {})
    if d % 2:
        for x in range(x0 - 1, x0 + w + 1):
            bl[(x, y + hw + d // 2, z0 + d // 2)] = ("dark_oak_slab", {"type": "bottom"})
    cx = x0 + w - 2
    for k in range(hw, hw + d // 2 + 2):
        bl[(cx, y + k, z0 + 1)] = ("bricks", {})


def tufts(sc, cx, cz, top, radius, n, rng, avoid=None):
    """Grasbueschel als kleine, schmale Quader (Requisite)."""
    for _ in range(n):
        a, r = rng.random() * 2 * math.pi, radius * math.sqrt(rng.random())
        x, z = cx + r * math.cos(a), cz + r * math.sin(a)
        if avoid and avoid[0] <= x <= avoid[1] and avoid[2] <= z <= avoid[3]:
            continue
        hgt = 0.25 + rng.random() * 0.35
        for dx in (-0.12, 0.0, 0.12):
            o = np.array([(x + dx) * U, -(top + hgt) * U, z * U])
            tex = np.empty((1, 1, 4), np.uint8); tex[..., :3] = (150, 175, 110); tex[..., 3] = 255
            add_face(sc, o, np.array([0.06 * U, 0, 0.06 * U]), np.array([0, hgt * U, 0]), tex, is_fig=False)


def background(sc, kind, seed=7):
    rng = np.random.default_rng(seed)
    bl = {}
    if kind == "wald":                    # Altar mitten im Wald: Baeume rundherum, vorn frei
        spots = []
        while len(spots) < 60:
            x, z = int(rng.integers(-30, 48)), int(rng.integers(-40, 24))
            if (x - 8) ** 2 + (z - 8) ** 2 < 11 ** 2:                    # Lichtung um den Altar
                continue
            if z > 10 and -4 < x < 21:                                   # Blick von vorn frei
                continue
            if any((x - a) ** 2 + (z - b) ** 2 < 13 for a, b in spots):
                continue
            spots.append((x, z))
        for x, z in spots:
            tree(bl, x, 2, z, rng, "oak" if rng.random() < 0.55 else "spruce" if rng.random() < 0.6 else "birch")
    elif kind == "wiese":                 # Kirche auf einer Wiese
        tufts(sc, 16, 21, 20, 45, 160, rng, avoid=(-2, 35, -2, 45))
        for x, z, t in ((-30, -25, "oak"), (-18, -34, "oak"), (52, -30, "birch"), (66, -12, "oak")):
            tree(bl, x, 20, z, rng, t)
    elif kind == "dorf":                  # Friedhof auf einer Wiese, kleine Haeuser dahinter
        tufts(sc, 17, 17, 2, 32, 120, rng, avoid=(-1, 36, -1, 36))
        for x, z, w, d in ((-30, -26, 7, 5), (-18, -34, 6, 5), (-5, -38, 8, 5), (10, -32, 6, 5), (24, -40, 7, 5),
                           (-34, -10, 6, 5)):
            house(bl, x, 2, z, w, d, rng)
        for x, z, t in ((-12, -22, "oak"), (3, -24, "oak"), (-26, -40, "spruce"), (32, -28, "oak")):
            tree(bl, x, 2, z, rng, t)
    if bl:
        bs = build_scene(bl, is_fig=False, pale=0.62, seed=seed)
        sc.faces += bs.faces; sc.fit += bs.fit; sc.is_fig += bs.is_fig
    return sc


def ground_strokes(img, out, cam, size, seed=1, n=170):
    """Boden als Federstriche statt Flaeche: Horizontlinie und kurze Grasstriche, nur wo nichts gezeichnet ist."""
    H0, W0 = out["mask"].shape
    H, W = img.shape[:2]
    k = W / W0
    F = cam.focal * 1000.0
    fl = np.array([cam.f[0], 0.0, cam.f[2]]); fl /= np.linalg.norm(fl)
    Y = -(fl @ cam.u); Z = fl @ cam.f
    ox, oy = out["offset"]
    yh = (oy + out["scale"] * F * Y / Z) * k                 # Horizont im fertigen Bild
    res = img.copy()
    occ = img[..., 3] > 30
    ink = np.array([52, 34, 18])
    rng = np.random.default_rng(seed)

    def dot(x, y, a=200):
        x, y = int(round(x)), int(round(y))
        if 7 <= x < W - 7 and 7 <= y < H - 7 and not occ[y, x]:
            res[y, x, :3] = ink
            res[y, x, 3] = max(res[y, x, 3], a)

    if 8 < yh < H - 8:
        x = 7.0
        while x < W - 7:                                     # Horizont: unterbrochene, leicht zitternde Linie
            ln = rng.integers(6, 18)
            for t in range(ln):
                dot(x + t, yh + math.sin((x + t) / 9.0) * 0.6, 170)
            x += ln + rng.integers(2, 6)
    for _ in range(n):                                       # Grasstriche: unten groesser, zum Horizont kleiner
        y = yh + 3 + (H - 8 - yh - 3) * rng.random() ** 0.7
        if y >= H - 8:
            continue
        x = 8 + (W - 16) * rng.random()
        f = (y - yh) / max(1.0, H - yh)
        ln = 1 + int(4 * f)
        for j in (-1, 0, 1):
            if f < 0.25 and j:
                continue
            for t in range(ln):
                dot(x + j * (1 + f * 1.5) + j * t * 0.4, y - t, 190)
    return res
