"""Testbilder fuer die Wandgemaelde (GE1/GE2, 0.45): Himmelstor und Hoellentor mit allen 7 Statuen.

Wird von build.py --test benutzt. Pixelart mit 32 Pixeln je Block.
"""
import json, math, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import render as R  # noqa: E402
import stile as S  # noqa: E402

PX_PER_BLOCK = 32
PAINTINGS = {
    # name: (Breite, Hoehe in Bloecken)
    "himmelstor": (9, 7),          # 0.48: 9 x 7 Bloecke, haengt mittig hinter dem Mini-Boss
    "hoellentor": (9, 7),
}


def _arch(sc, color, glow_color, pointed, seed):
    """Torbogen am hinteren Platzrand: zwei Pfeiler, Bogen als Ring aus Steinen, leuchtende Portalflaeche."""
    w_in, h_pillar, pw, z = 56, 104, 14, 74
    for sx in (-1, 1):
        sc.add_box(sx * (w_in / 2) + (0 if sx > 0 else -pw), -h_pillar, z, pw, h_pillar, 16, color, noise=6, seed=seed + sx)
    inner = w_in / 2

    def curve(t, r):
        """Halbe Bogenlinie: t 0 (Kaempfer) .. 1 (Scheitel) -> (x, Hoehe ueber den Pfeilern)."""
        if pointed:     # Spitzbogen aus zwei Kreisen mit Mittelpunkt am anderen Kaempfer
            a = t * math.acos(0.5)
            return r - 2 * r * (1 - math.cos(a)), 2 * r * math.sin(a)
        a = t * math.pi / 2
        return r * math.cos(a), r * math.sin(a)

    steps = 12
    for i in range(steps + 1):
        t = i / steps
        x, h = curve(t, inner + pw / 2)
        for sx in (-1, 1):
            sc.add_box(sx * x - pw / 2, -h_pillar - h - pw / 2, z, pw, pw, 16, color, noise=6, seed=seed + 10 + i * 2 + sx)
    # Portalflaeche: Streifen unter der Bogenlinie
    sc.add_box(-inner, -h_pillar, z + 6, 2 * inner, h_pillar, 3, glow_color, glow=0.85, noise=10, seed=seed + 40)
    n = 16
    for i in range(n):
        t = (i + 0.5) / n
        x, h = curve(t, inner)
        sc.add_box(-max(x, 0.5), -h_pillar - h, z + 6, 2 * max(x, 0.5), h - (curve((i - 0.5) / n, inner)[1] if i else 0) + 1,
                   3, glow_color, glow=0.85, noise=10, seed=seed + 50 + i)


def _sockets(sc, kind_small, kind_boss, socket_col, top_col, finish, boss_scale, seed, top_glow=0.0):
    """7 Sockel im Halbkreis vor dem Tor, der Boss in der Mitte erhoeht."""
    n = 6
    R0 = 98
    for i in range(n):
        th = math.radians(192 + i * (156 / (n - 1)))         # Bogen vor dem Tor
        x = R0 * math.cos(th)
        z = 58 + R0 * math.sin(th) * 0.42
        sc.add_box(x - 9, -14, z - 9, 18, 14, 18, socket_col, noise=5, seed=seed + i)
        sc.add_box(x - 10, -16, z - 10, 20, 2, 20, top_col, glow=top_glow, noise=5, seed=seed + 20 + i)
        sc.add_figure(kind_small, i, finish=finish, pos=(x, -16 - 24 * 0.85, z), yaw=-math.atan2(x, 120) * 0.6,
                      scale=0.85, seed=7 + i)
    # Mitte: Boss auf hohem Sockel
    sc.add_box(-13, -22, 18, 26, 22, 26, socket_col, noise=5, seed=seed + 60)
    sc.add_box(-14, -24, 17, 28, 2, 28, top_col, glow=top_glow, noise=5, seed=seed + 61)
    sc.add_figure(kind_boss, 0, finish=finish, pos=(0, -24 - 24 * boss_scale, 31), scale=boss_scale, seed=21)


def himmelstor():
    sc = R.Scene()
    sc.add_box(-130, 0, -20, 260, 10, 120, (92, 150, 62), noise=8, seed=1)      # Insel (Gras)
    sc.add_box(-120, 10, -12, 240, 14, 100, (120, 88, 60), noise=8, seed=2)    # Erde darunter
    sc.add_box(-100, -2, -20, 200, 2, 110, (222, 208, 160), noise=6, seed=3)   # Sandsteinplatz
    _arch(sc, (220, 204, 150), (255, 226, 120), pointed=True, seed=100)
    _sockets(sc, "engel", "michael", (214, 198, 146), (232, 184, 52), "heaven", 0.72, seed=200)
    return sc, "himmel"


def hoellentor():
    sc = R.Scene()
    sc.add_box(-130, 0, -20, 260, 10, 120, (44, 38, 46), noise=7, seed=11)     # Schwarzstein-Insel
    sc.add_box(-115, 10, -12, 230, 14, 100, (96, 30, 30), noise=10, seed=12)   # Netherrack darunter
    sc.add_box(-70, 24, 10, 140, 12, 60, (86, 26, 26), noise=10, seed=13)
    sc.add_box(-100, -2, -20, 200, 2, 110, (34, 30, 38), noise=5, seed=14)     # Platz aus poliertem Schwarzstein
    _arch(sc, (40, 34, 44), (232, 70, 24), pointed=False, seed=110)
    _sockets(sc, "teufel", "behemoth", (48, 42, 52), (214, 92, 30), "hell", 0.62, seed=210, top_glow=0.6)
    return sc, "hoelle"


def hoellentor_zu():
    """TP2 (0.73): das neue Hoellentor (SH26) geschlossen, schraeg von oben: runde Insel, Pentagramm im grossen Kreis,
    Pfade zu den 7 leeren Sockeln mit roten Kreisen, Seelenlaternen. Gebaut aus dem Voxel-Modell der Tor-Vorschau."""
    sys.path.insert(0, os.path.join(HERE, "..", "hoellentor"))
    import tor as T
    G = T.build("zu")
    G[G == T.I["STATUE"]] = 0                                   # vor dem Ritual: die Sockel warten noch
    B = 6.0                                                      # Szeneneinheiten je Block
    sc = R.Scene()
    nx, ny, nz = G.shape
    cols = {"blackstone": (70, 62, 72), "polished_blackstone_bricks": (96, 86, 98),
            "cracked_polished_blackstone_bricks": (84, 75, 87), "polished_blackstone": (112, 100, 116),
            "chiseled_polished_blackstone": (126, 112, 130), "red_nether_bricks": (205, 38, 22),
            "basalt": (82, 82, 88), "netherrack": (110, 40, 40), "soul_lantern": (90, 220, 230)}
    glows = {"red_nether_bricks": 0.75, "soul_lantern": 1.0}
    for x in range(nx):
        for z in range(nz):
            ys = np.nonzero(G[x, :, z])[0]
            if not len(ys):
                continue
            px, pz = (x - T.C) * B, (z - T.C) * B
            floor_top = min(T.FLOOR, ys.max())
            bottom = ys.min()
            # Inselkoerper unter dem Boden (eine Saeule), Farbe je Saeule gemischt
            if floor_top > bottom:
                body = "blackstone" if T.h(x, z, 5) > .35 else ("basalt" if T.h(x, z, 6) > .5 else "netherrack")
                depth = min(floor_top - bottom, 3 + int(T.h(x, z, 9) * 4))   # nur der obere, ausgefranste Rand
                sc.add_box(px, 0, pz, B, depth * B, B, cols[body], noise=6, seed=x * 97 + z)
            for y in ys[ys >= T.FLOOR]:
                n = T.PAL[G[x, y, z]]
                if n == "soul_lantern":
                    sc.add_box(px + B * .3, -(y - T.FLOOR + 1) * B - B * .55, pz + B * .3, B * .4, B * .55, B * .4,
                               cols[n], glow=glows[n], seed=x + z)
                    continue
                c = cols.get(n, (60, 50, 60))
                sc.add_box(px, -(y - T.FLOOR + 1) * B, pz, B, B, B, c, glow=glows.get(n, 0.0), noise=5,
                           seed=x * 31 + z * 7 + y)
    # TP2 (0.73, Wunsch 06.12.): die 7 Teufelsstatuen stehen auf den Sockeln, zur Mitte gewandt; Behemoth hinten
    top = -2 * B                                                 # Oberkante der Sockel (Boden + 1 Block)
    for k in range(7):
        t = 2 * math.pi * k / 7 - math.pi / 2
        px = round(math.cos(t) * T.R_SOCK) * B + B / 2
        pz = round(math.sin(t) * T.R_SOCK) * B + B / 2
        yaw = math.atan2(-px, -pz)
        if k == 0:
            sc.add_figure("behemoth", 0, finish="hell", pos=(px, 0, pz), yaw=yaw, scale=0.8, seed=21, ground=top)
        else:
            sc.add_figure("teufel", k - 1, finish="hell", pos=(px, 0, pz), yaw=yaw, scale=0.85, seed=7 + k, ground=top)
    return sc, "hoelle"


def make(name):
    bw, bh = PAINTINGS[name]
    W, H = bw * PX_PER_BLOCK, bh * PX_PER_BLOCK
    if name == "hoellentor":                                     # TP2 (0.73): neues Tor, schraeg von oben
        sc, bg = hoellentor_zu()
        out = R.render(sc, (W * 4, H * 4), yaw=0.42, pitch=0.78, margin=0.04, ambient=0.5)
        img = S.pixelart(out, (W, H), background=bg, colors=48, frame=(40, 30, 30), frame_px=2, brighten=1.15)
        return soften(img, frame_px=2, radius=HOELLENTOR_BLUR)
    sc, bg = himmelstor() if name == "himmelstor" else hoellentor()
    out = R.render(sc, (W * 4, H * 4), yaw=0.0, pitch=0.42, margin=0.03, ambient=0.45)
    frame = (176, 136, 52) if name == "himmelstor" else (40, 30, 30)
    img = S.pixelart(out, (W, H), background=bg, colors=48, frame=frame, frame_px=2, brighten=1.12)
    return soften(img, frame_px=2)


HOELLENTOR_BLUR = 1.35  # TP2 (06.12.): das neue Hoellentor etwas verschwommener
BLUR = 0.85          # Unschaerfe in Bildpixeln (0 = aus); weicher, eher wie die Minecraft-Gemaelde (0.45.3: staerker)


def soften(img, frame_px=2, radius=BLUR):
    """Leichte Unschaerfe auf dem Bild, der Rahmen bleibt scharf."""
    if radius <= 0:
        return img
    from PIL import ImageFilter
    soft = np.array(Image.fromarray(img, "RGBA").filter(ImageFilter.GaussianBlur(radius)))
    out = img.copy()
    f = frame_px
    out[f:-f, f:-f, :3] = soft[f:-f, f:-f, :3]
    return out


if __name__ == "__main__":
    print("Bitte tools/codex_art/build.py --test aufrufen.")
