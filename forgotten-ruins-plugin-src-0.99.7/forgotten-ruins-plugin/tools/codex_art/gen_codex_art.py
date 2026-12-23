"""Bilder fuer die Codex-Bildseiten aus den echten Modellen: Tinte fuer alle Figuren (0.45.4), Holzschnitt und
Pixelart nur Michael und Behemoth als Proben.

Wird von build.py --test benutzt. Bildgroesse auf der Buchseite: 112 x 104 GUI-Pixel.
Tinte und Holzschnitt liegen doppelt vor (224 x 208, mehr erlaubt Minecraft fuer Glyphen nicht), Pixelart 1:1 (112 x 104).
"""
import os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import render as R  # noqa: E402
import stile as S  # noqa: E402
import szenen as SZ  # noqa: E402

GUI_W, GUI_H = 112, 104
STYLES = ("tinte", "holzschnitt", "pixel")
from posen import FIGURES  # noqa: E402  Seiten-Id -> (Modell, Variante, Drehung, Hintergrund, Pose)
ENTRIES = ("michael", "behemoth")                  # Holzschnitt und Pixelart: nur die Proben (0.45.4)
ENTRIES_TINTE = tuple(FIGURES)                     # Tinte ist der gewaehlte Stil: alle Figuren
ONLY_FIGURE = True                                 # 0.46.2: Entscheidung – nur Engel/Teufel, ohne Hintergrund
POSE_ONLY = {"michael", "uriel", "raphael"}        # 0.46.3: Pose aus posen.py statt aus der Szene
FACE_RASTER = {"behemoth"}                         # 0.46.4: eigenes Raster je Flaechenrichtung (Kanten sichtbar)


def scene(entry):
    kind, variant, yaw, bg, pose = FIGURES[entry]
    # Pose und Drehung gelten fuer alle Stile
    return R.Scene().add_figure(kind, variant, pose=pose), dict(yaw=yaw, pitch=0.08 if kind != "behemoth" else 0.06)


# 0.48.3: Ophaniel – drei ineinander gedrehte Augenringe (wie im Spiel, tools/gen_ophaniel.py) um einen Lichtkern.
# Ringe: (Durchmesser in Bloecken, Kippung um x, y, z); kein Bodenschatten, er schwebt.
OPHANIEL_RINGS = ((5.2, 1.45, 0.2, 0.0), (3.8, 1.45, 1.57, 0.0), (2.6, 0.45, 0.0, 0.0))


def ophaniel_scene():
    import math
    import gen_ophaniel as GO
    sc = R.Scene()
    tex = GO.paint("open")
    x0, y0, x1, y1 = GO.GOLD_PATCH
    tex[y0:y1, x0:x1, 3] = 0                                   # Goldflaeche der Raender gehoert nicht ins Bild
    # fuer die Federzeichnung: Augen kraeftig (dunkle Iris, weisses Augapfel), Gold heller -> weniger Schraffur
    rgb = tex[..., :3].astype(int)
    iris = (np.abs(rgb - [70, 120, 190]).sum(-1) < 30) | (np.abs(rgb - [12, 12, 20]).sum(-1) < 30)
    sclera = np.abs(rgb - [238, 232, 214]).sum(-1) < 30
    gold = (tex[..., 3] > 0) & ~iris & ~sclera & (rgb.sum(-1) > 300)
    tex[gold, :3] = np.clip(rgb[gold] * 1.15 + 20, 0, 255).astype(np.uint8)
    tex[iris, :3] = (20, 16, 12)
    tex[sclera, :3] = (255, 252, 240)
    T = tex.shape[0]
    for diam, rx, ry, rz in OPHANIEL_RINGS:
        Rx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
        Ry = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
        Rz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
        M = Rz @ Ry @ Rx
        r = diam / 2 * 16                                       # in Modelleinheiten (16 je Block, wie die Figuren)
        th = r * (GO.Y1 - GO.Y0) / GO.R_OUT / 2                 # halbe Dicke des Rings
        for side in (-1, 1):                                    # Ober- und Unterseite
            o = M @ np.array([-r, side * th, -r])
            du = M @ np.array([2 * r, 0, 0])
            dv = M @ np.array([0, 0, 2 * r])
            sc.faces.append((o, du, dv, tex, (0, 0, T, T), 0.0))
            sc.fit.append(True)
            sc.is_fig.append(True)
    # Lichtkern: kleiner leuchtender Stern aus drei Quadern
    for w, h, d in ((7, 3, 3), (3, 7, 3), (3, 3, 7)):
        sc.add_box(-w / 2, -h / 2, -d / 2, w, h, d, (255, 246, 200), glow=1.0, fit=False)
    return sc


def ophaniel_rays(img, n=32, seed=4):
    """Lichtkern: Strahlen aus feinen Tintenstrichen von der Mitte nach aussen, nur dort, wo kein Ring liegt."""
    import math
    rng = np.random.default_rng(seed)
    H, W = img.shape[:2]
    cx, cy = W / 2, H / 2
    out = img.copy()
    occ = img[..., 3] > 40
    ink = np.array([52, 34, 18])
    for k in range(n):
        a = 2 * math.pi * k / n + rng.normal(0, 0.03)
        r0 = 9 + rng.random() * 3
        r1 = (66 if k % 2 == 0 else 46) + rng.random() * 8
        for t in np.linspace(r0, r1, int((r1 - r0) * 3)):
            x = int(round(cx + t * math.cos(a))); y = int(round(cy + t * math.sin(a)))
            if 0 <= x < W and 0 <= y < H and not occ[y, x]:
                fade = 1 - (t - r0) / (r1 - r0) * 0.6
                out[y, x, :3] = ink
                out[y, x, 3] = max(out[y, x, 3], int(230 * fade))
    # Kern: kleiner Kreis
    yy, xx = np.mgrid[0:H, 0:W]
    d = np.hypot(xx - cx, yy - cy)
    ringm = (np.abs(d - 6) < 0.8) & ~occ
    out[ringm, :3] = ink
    out[ringm, 3] = 230
    return out


def entries(style):
    if style == "tinte":
        import strukturen as ST
        return ENTRIES_TINTE + ("ophaniel",) + tuple(ST.VIEWS)
    if style == "pixel":                         # 0.46.1: Pixel-Szenen fuer die Engel zum Vergleich im Spiel
        return tuple(dict.fromkeys(list(ENTRIES) + list(SZ.SCENES)))
    return ENTRIES


def make(entry, style):
    import strukturen as ST
    if entry in ST.VIEWS:                                     # 0.48.4: Orte als Federzeichnung
        if style != "tinte":
            raise ValueError("Orte gibt es nur in Tinte")
        return ST.view_image(entry, (GUI_W * 2, GUI_H * 2))
    if entry == "ophaniel":
        if style != "tinte":
            raise ValueError("Ophaniel gibt es nur in Tinte")
        out = R.render(ophaniel_scene(), (896, 832), yaw=-0.35, pitch=0.18, margin=0.06)
        img = S.tinte(out, (GUI_W * 2, GUI_H * 2), accent=None, background=None, tone=0.6, shadow=False, ground=False)
        return ophaniel_rays(img)
    sc, cam = scene(entry)
    if style == "tinte" and entry in SZ.SCENES and not ONLY_FIGURE and entry not in POSE_ONLY:
        # 0.46: Szene mit Requisiten aus Bloecken (szenen.py)
        pl = SZ.SCENES[entry]()
        out = R.render(pl.scene, (896, 832), yaw=pl.yaw, pitch=pl.pitch, margin=pl.margin, shift=pl.shift)
        acc = out["glow"] > 0.05
        if FIGURES[entry][0] in ("teufel", "behemoth"):
            a = out["albedo"]
            acc |= out["figmask"] & (a[..., 0] > 0.5) & (a[..., 0] > 2.0 * a[..., 1])
        return S.tinte(out, (GUI_W * 2, GUI_H * 2), accent=acc, background=pl.bg, tone=pl.tone, shadow=False,
                       detail=pl.detail)
    if style == "tinte" and entry in SZ.SCENES and entry not in POSE_ONLY:
        # 0.46.2: nur die Figur aus der Szene (gleiche Pose und Ansicht), ohne Hintergrund, mit Bodenschatten
        pl = SZ.SCENES[entry]()
        out = R.render(SZ.figure_only(pl.scene), (896, 832), yaw=pl.yaw, pitch=pl.pitch, margin=0.1)
        acc = out["glow"] > 0.05
        return S.tinte(out, (GUI_W * 2, GUI_H * 2), accent=acc, background=None, tone=pl.tone, detail=pl.detail)
    if style == "pixel" and entry in SZ.SCENES:
        pl = SZ.SCENES[entry]()
        out = R.render(pl.scene, (GUI_W * 4, GUI_H * 4), yaw=pl.yaw, pitch=pl.pitch, margin=pl.margin, shift=pl.shift)
        return S.pixelart(out, (GUI_W, GUI_H), background=pl.pix_bg, brighten=1.1)
    if style == "tinte":
        out = R.render(sc, (896, 832), margin=0.1, **cam)
        acc = None
        bg = FIGURES[entry][3]
        if FIGURES[entry][0] in ("teufel", "behemoth"):                       # Glut, Augen usw. in roter Tinte
            a = out["albedo"]
            acc = (a[..., 0] > 0.5) & (a[..., 0] > 2.0 * a[..., 1])
        return S.tinte(out, (GUI_W * 2, GUI_H * 2), accent=acc, background=None if ONLY_FIGURE else bg,
                       tone={"engel": 0.55, "michael": 0.75}.get(FIGURES[entry][0], 1.0),
                       face_raster=entry in FACE_RASTER)
    if style == "holzschnitt":
        out = R.render(sc, (896, 832), margin=0.12, **cam)
        return S.holzschnitt(out, (GUI_W * 2, GUI_H * 2), background="rays" if entry == "michael" else "flames")
    if style == "pixel":
        out = R.render(sc, (GUI_W * 4, GUI_H * 4), margin=0.07, **cam)
        return S.pixelart(out, (GUI_W, GUI_H), background="kloster" if entry == "michael" else "nether",
                          brighten=1.3 if entry == "michael" else 1.08)
    raise ValueError(style)


if __name__ == "__main__":
    print("Bitte tools/codex_art/build.py --test aufrufen.")
