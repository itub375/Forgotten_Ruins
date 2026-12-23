"""0.91: Entfernt den dunklen (schwarzen) Umriss der Item-Symbole.

Laeuft als letzter Schritt von gen_pack ueber textures/item/**. Ein Pixel gilt als Umriss, wenn er am Rand der
Silhouette liegt (grenzt an Transparenz oder den Bildrand) und die Umrissfarbe des Bildes hat (haeufigste, fast schwarze Randfarbe).
Solche Pixel bekommen die Farbe des naechsten inneren Pixels, etwas abgedunkelt (Form bleibt, kein schwarzer Rand). Bunte Raender (z. B. Gold bei Ophaniels Items) bleiben.
Animierte Streifen (16 x 16*n) werden Bild fuer Bild behandelt.
"""
import glob
import os
import sys

import numpy as np
from PIL import Image

DARK = 90
LINE = 0.62                                                # innere Linien
SHADE = 0.78                                               # Randpixel = Nachbarfarbe, etwas dunkler
SKIP = {"fly.png", "skull_model.png"}                      # keine Symbole (Modell-Texturen)


def strip(a):
    op = a[..., 3] > 0
    pad = np.pad(op, 1)
    inner = pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:]
    edge = op & ~inner
    rgb = a[..., :3].astype(int)
    # Umrissfarbe = haeufigste Farbe am Rand; nur wenn sie fast schwarz ist. Nur Pixel in (fast) dieser Farbe gehen
    # weg, dunkle Koerper (z. B. Teufel) bleiben stehen.
    cols, counts = np.unique(rgb[edge].reshape(-1, 3), axis=0, return_counts=True)
    if len(cols) == 0:
        return a, 0
    ink = cols[counts.argmax()]
    if ink.max() > DARK:
        return a, 0
    is_ink = (np.abs(rgb - ink).max(axis=2) <= 14) & op
    # 0.92: ALLE Pixel in Umrissfarbe werden umgefaerbt, auch innere Linien. Randpixel: Nachbarfarbe x SHADE,
    # innere Linien: Nachbarfarbe x LINE (dunklere Schattierung in der Farbe des Symbols statt Schwarz).
    kill = is_ink
    out = a.copy()
    src = op & ~is_ink
    if not src.any():
        return a, 0
    h, w = op.shape
    color = np.full((h, w, 3), -1.0)
    color[src] = rgb[src]
    # zuerst: Mittel der direkt angrenzenden Nicht-Umriss-Pixel
    for y, x in zip(*np.nonzero(kill)):
        acc = []
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                yy, xx = y + dy, x + dx
                if (dy or dx) and 0 <= yy < h and 0 <= xx < w and src[yy, xx]:
                    acc.append(rgb[yy, xx])
        if acc:
            color[y, x] = np.mean(acc, axis=0)
    # dann: Rest von innen nach aussen auffuellen (duenne Teile, die nur aus Umriss bestehen)
    known = color[..., 0] >= 0
    frontier = list(zip(*np.nonzero(known & kill)))
    while frontier:
        nxt = []
        for y, x in frontier:
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                yy, xx = y + dy, x + dx
                if 0 <= yy < h and 0 <= xx < w and kill[yy, xx] and not known[yy, xx]:
                    known[yy, xx] = True
                    color[yy, xx] = color[y, x]
                    nxt.append((yy, xx))
        frontier = nxt
    fill = kill & known
    factor = np.where(edge, SHADE, LINE)[..., None]
    out[fill, :3] = (color * factor)[fill].clip(0, 255).astype(np.uint8)
    out[kill & ~known] = 0
    return out, int(kill.sum())
    h, w = op.shape
    color = np.full((h, w, 3), -1, int)
    color[src] = rgb[src]
    frontier = list(zip(*np.nonzero(src)))
    seen = src.copy()
    while frontier:
        nxt = []
        for y, x in frontier:
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                yy, xx = y + dy, x + dx
                if 0 <= yy < h and 0 <= xx < w and op[yy, xx] and not seen[yy, xx]:
                    seen[yy, xx] = True
                    color[yy, xx] = color[y, x]
                    nxt.append((yy, xx))
        frontier = nxt
    fill = kill & (color[..., 0] >= 0)
    out[fill, :3] = (color[fill] * SHADE).clip(0, 255).astype(np.uint8)
    out[kill & ~fill] = 0
    return out, int(kill.sum())


def run(item_dir, out_dir=None):
    total = 0
    for f in sorted(glob.glob(os.path.join(item_dir, "**", "*.png"), recursive=True)):
        if os.path.basename(f) in SKIP:
            continue
        a = np.array(Image.open(f).convert("RGBA"))
        w = a.shape[1]
        frames = [a[i:i + w] for i in range(0, a.shape[0], w)] if a.shape[0] % w == 0 else [a]
        res = [strip(fr) for fr in frames]
        n = sum(r[1] for r in res)
        if n == 0:
            continue
        b = np.concatenate([r[0] for r in res], axis=0)
        dest = f if out_dir is None else os.path.join(out_dir, os.path.relpath(f, item_dir))
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        Image.fromarray(b, "RGBA").save(dest)
        total += 1
    print("Umriss entfernt:", total, "Symbole")


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    run(os.path.join(here, "..", "resourcepack", "assets", "forgotten_ruins", "textures", "item"),
        sys.argv[1] if len(sys.argv) > 1 else None)
