# Forgotten Ruins 0.45.0 – Prototyp: Bilder im Codex und Wandgemälde

Ein **Prototyp** mit Testbildern, um Technik, Größe und Stil im Spiel zu prüfen. Die Testbilder sind aus den
echten Modellen gerendert. Die endgültigen Bilder lässt Patrick generieren und tauscht sie später aus.

## 1 · Bildseiten im Codex (CO5)

- Hat eine Seite ein Bild, steht im Codex **vor der Textseite eine Bildseite**: Bild über die Zeilen 1–12, darunter
  `✠ Titel`. Man blättert vom Bild zum Text. (Das Buch zeigt immer nur eine Seite, eine echte Doppelseite gibt es nicht.)
- Seitenzahlen, Inhaltsverzeichnis und „zurück zum Kapitel“ zählen die Bildseiten mit.
- Technik: Jedes Bild ist ein Zeichen in einer eigenen Schrift im Ressourcenpaket
  (`font/codex_<stil>.json`, Glyphe 112 × 104 GUI-Pixel). Ohne Ressourcenpaket sieht man nur ein Kästchen.
- **Drei Stile**, umschaltbar:
  - `tinte`: Federzeichnung in brauner Tinte, rote Tinte für Glut (Behemoth); transparenter Grund, das Buchpapier scheint durch
  - `holzschnitt`: schwarz-weiß mit Rahmen, Strahlenkranz (Michael) bzw. Höllenfeuer (Behemoth)
  - `pixel`: Pixelart 1:1 in GUI-Pixeln, mit Hintergrund (Kloster bzw. Nether) und Rahmen
- Testbilder: **Michael** und **Behemoth** in allen drei Stilen.

## 2 · Wandgemälde als Portal-Hinweis (GE1, GE2)

- Zwei eigene Gemälde-Varianten aus dem Datapack, je **4 × 3 Blöcke**:
  `forgotten_ruins:himmelstor` (Spitzbogen, goldenes Portal, 6 Engel + Michael) und
  `forgotten_ruins:hoellentor` (Rundbogen, glutrotes Portal, 6 Teufel + Behemoth).
- Sie erscheinen **nie zufällig** (nicht im Tag `minecraft:placeable`).
- Titel und Autor beim Ansehen: „Das Himmelstor“ / „Ein unbekannter Mönch“, „Das Höllentor“ / „Ein namenloser Sektierer“.
- Aufhängen im Kloster (GE3) kommt, wenn die Bilder feststehen.

## Befehle

| Befehl | Wirkung |
|---|---|
| `/fr codex bilder [stil]` | Probebuch mit allen Bildseiten (Bild + Text), ohne dass man die Seiten besitzen muss |
| `/fr codex bildstil [stil\|config]` | Stil im echten Codex umschalten (bis zum Neustart); `config` = wieder aus `balance.yml` |
| `/fr gemaelde <himmelstor\|hoellentor>` | Gemälde-Item mit fester Variante zum Aufhängen |

`balance.yml`: `codex.images.style: tinte` (tinte | holzschnitt | pixel).

## Testen

1. Ressourcenpaket aktivieren, Server mit **neuer Welt** starten (Datapack mit den Gemälden).
2. `/fr codex bilder tinte`, dann `holzschnitt` und `pixel` – Größe, Lesbarkeit und Stil prüfen
   (auch mit anderer GUI-Skalierung, z. B. 2, 3 und 4).
3. `/fr codex add <ich> michael` und `/fr codex add <ich> behemoth`, Codex öffnen: Bildseite vor der Textseite,
   Inhaltsverzeichnis springt richtig. Mit `/fr codex bildstil pixel` umschalten.
4. `/fr gemaelde himmelstor` und `/fr gemaelde hoellentor`, an eine Wand mit 4 × 3 freien Blöcken hängen.

## Eigene Bilder einsetzen

```
tools/codex_art/eigene/<stil>/<seiten-id>.png     z. B. eigene/tinte/michael.png, eigene/pixel/uriel.png
tools/codex_art/eigene/gemaelde/<name>.png        himmelstor.png, hoellentor.png
python tools/codex_art/build.py --preview
```

Beliebige Größe: Das Skript schneidet mittig auf das Seitenverhältnis zu (Codex 112:104, Gemälde 4:3) und skaliert
(Codex 224 × 208, Pixelart 112 × 104; Gemälde 128 × 96 oder bei großen Vorlagen 512 × 384). Seiten-Ids wie in
`CodexPages.java`. Jede Seite mit Bild bekommt automatisch ihre Bildseite, ohne Codeänderung.

Für generierte Bilder: Motiv mittig mit etwas Rand, Seitenverhältnis etwa 1:1 (genau 112:104).
Für `tinte` am besten dunkle Linien auf hellem, möglichst **transparentem** Grund, sonst liegt ein Rechteck
auf dem Papier.

## Technik

- `CodexImages` (neu): liest `codex_images.json` (Seite → Zeichen je Stil), Stil aus `balance.yml` oder per Befehl.
- `CodexBook`: Bildseite vor der Textseite, Seitenzählung angepasst, `imagePreview(stil)`.
- `Paintings` (neu): Gemälde-Item über `DataComponentTypes.PAINTING_VARIANT`.
- `tools/codex_art/`: `render.py` (kleiner Renderer für die Modelle aus `gen_models.py`), `stile.py` (drei Stile),
  `gen_codex_art.py`, `gen_paintings.py` (Testbilder), `build.py` (Schriften, Liste, Datapack, Texte, Kopie ins Paket).
  Quelle der Bilder ist `tools/static/`, damit `gen_pack.py` sie nicht löscht.
- Vorschau: `docs/codex_bilder_vorschau.png` (Buchseite nachgestellt, GUI-Skalierung 3), `docs/gemaelde_vorschau.png`.
- Nur auf Syntax geprüft; die Paper-API war in dieser Sitzung nicht erreichbar.
