"""TP1b (0.77): Codex-Skins (Einbaende) im Stil der Anhaenger.

  codex_kreuzritter        Codex mit weissem Einband, rotem Kreuz und Goldecken (wie die Robe der Kreuzritter)
  codex_satanist           Codex mit schwarzem Einband, umgedrehtem roten Kreuz und roten Ecken (wie die Satanisten)
  codex_skin_kreuzritter   der lose Einband als Gegenstand (Rechtsklick: verziert den eigenen Codex)
  codex_skin_satanist

Aufruf: python tools/gen_codex_skins.py [--preview <ordner>]   (gen_pack.py ruft main() mit auf)
"""
import os, sys

sys.path.insert(0, os.path.dirname(__file__))
import gen_items as gi

# Codex: gleicher Umriss wie gen_items.CODEX (k Rand, d Ruecken, P/p Seiten), anderer Einband
KREUZRITTER = [
    "................",
    "..kkkkkkkkkkkk..",
    ".kdgWWWWWWWWgkp.",
    ".kdWwwwwrwwwwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdwwrrrrrrrwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdwwwwwrwwwwkp.",
    ".kdWwwwwwwwwwkp.",
    ".kdgwwwwwwwwgkP.",
    ".kkkkkkkkkkkkkP.",
    "..PPPPPPPPPPPP..",
    "................",
]
KREUZRITTER_PAL = {"k": "#2a2420", "d": "#b9b2a4", "w": "#e6e3da", "W": "#f6f4ee", "r": "#ac1a1e", "g": "#d6ae42",
                   "p": "#e8dcc0", "P": "#b8a682"}

SATANIST = [
    "................",
    "..kkkkkkkkkkkk..",
    ".kdcBBBBBBBBckp.",
    ".kdBbbbbbbbbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdbbbrrrrrbbkp.",
    ".kdbbbbbrbbbbkp.",
    ".kdBbbbbrbbbbkp.",
    ".kdcbbbbbbbbckP.",
    ".kkkkkkkkkkkkkP.",
    "..PPPPPPPPPPPP..",
    "................",
]
SATANIST_PAL = {"k": "#0c0809", "d": "#4a0c10", "b": "#1c1719", "B": "#2c2428", "r": "#c0161e", "c": "#8a1016",
                "p": "#c8b48a", "P": "#8f7d5c"}

# loser Einband: aufgeklappter Deckel mit Ruecken, ohne Seiten, Lesebaendchen unten
SKIN_KREUZRITTER = [
    "................",
    "................",
    ".kkkkkkkkkkkkkk.",
    ".kgWWWWdWWWWWgk.",
    ".kWwwwwdwwrwwwk.",
    ".kwwwwwdwrrrwwk.",
    ".kwwwwwdwwrwwwk.",
    ".kwwwwwdwwrwwwk.",
    ".kwwwwwdwwrwwwk.",
    ".kwwwwwdwwwwwwk.",
    ".kgwwwwdwwwwwgk.",
    ".kkkkkkkkkkkkkk.",
    "........rr......",
    "........rr......",
    ".........r......",
    "................",
]
SKIN_SATANIST = [
    "................",
    "................",
    ".kkkkkkkkkkkkkk.",
    ".kcBBBBdBBBBBck.",
    ".kBbbbbdbbrbbbk.",
    ".kbbbbbdbbrbbbk.",
    ".kbbbbbdbbrbbbk.",
    ".kbbbbbdbrrrbbk.",
    ".kbbbbbdbbrbbbk.",
    ".kbbbbbdbbbbbbk.",
    ".kcbbbbdbbbbbck.",
    ".kkkkkkkkkkkkkk.",
    "........rr......",
    "........rr......",
    ".........r......",
    "................",
]

ITEMS = [("codex_kreuzritter", KREUZRITTER, KREUZRITTER_PAL), ("codex_satanist", SATANIST, SATANIST_PAL),
         ("codex_skin_kreuzritter", SKIN_KREUZRITTER, KREUZRITTER_PAL), ("codex_skin_satanist", SKIN_SATANIST, SATANIST_PAL)]


def main(preview=None):
    imgs = {}
    for name, rows, pal in ITEMS:
        img = gi.from_ascii(rows, pal)
        gi.save_png(img, name)
        gi.item_model(name, name, False)
        imgs[name] = img
    print("Codex-Skins:", len(imgs))
    if preview:
        from PIL import Image
        base = gi.from_ascii(gi.CODEX, gi.CODEX_PAL)
        names = [("codex", base)] + list(imgs.items())
        sheet = Image.new("RGBA", (len(names) * 272, 272), (198, 198, 198, 255))
        for i, (n, arr) in enumerate(names):
            im = Image.fromarray(arr, "RGBA").resize((256, 256), Image.NEAREST)
            sheet.paste(im, (i * 272 + 8, 8), im)
        sheet.save(os.path.join(preview, "codex_skins.png"))


if __name__ == "__main__":
    main(sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None)
