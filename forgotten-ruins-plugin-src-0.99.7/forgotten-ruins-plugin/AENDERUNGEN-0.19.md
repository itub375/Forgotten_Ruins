# Forgotten Ruins 0.19.0 – Änderungen

Paper 26.3 · Stand 23.10.2026 · baut auf **0.18.0** auf
Umgesetzt: **Ring lenkt auch Geschosse der Diener und Statuen ab** und aus Paket I **G7, Intro-Klang**. G6 (Gemälde) wartet auf deine neuen Ideen.

## Beim Update beachten

- **Das Ressourcenpaket ändert sich** (zwei neue Klänge, Untertitel). Bei `mode: url` die neue `forgotten_ruins_resourcepack.zip` hochladen.
- `balance.yml`: neue Werte `dimensions.intro-sound.enabled` und `volume`. Fehlen sie, gelten die Standardwerte.
- `config.yml` und Welten bleiben unverändert.

## Ring des Ophaniel: auch Geschosse des Plugins

Der Ring lenkt jetzt auch diese Geschosse ab, wieder einmal um 20°, sobald sie näher als 5 Blöcke kommen und auf den Träger zufliegen:

- Lichtbälle der Statuen
- Lichtbälle und Salven der Diener (Lichtengel)
- Lavabrocken des Vulkans (Wasserspeier)

**Nicht** abgelenkt wird alles, was von **Ophaniel und Beelzebub** selbst kommt (Leuchtkugeln, Feuerbälle, Lichtsäulen usw.). Von Bossen beschworene Diener zählen als Diener, ihre Geschosse lenkt der Ring also ab.
Druckwellen, Feuerkreise, Feuerspuren und der Feueratem sind keine Geschosse und bleiben unverändert.

## G7 · Intro-Klang für Himmel und Hölle

Wer Himmel oder Hölle betritt, hört einen eigenen Klang. Nur der Ankommende hört ihn, laufende Musik wird dafür angehalten. Er beginnt eine halbe Sekunde nach der Ankunft.

| Dimension | Klang (etwa 9 s) |
|---|---|
| **Himmel** | Ein Chor in D-Dur schwillt langsam an, darüber vier helle Glocken nacheinander und ein leises Funkeln, viel Hall |
| **Hölle** | Tiefes Grollen mit einem Tritonus, verzerrtes Brummen, ein dunkler Männerchor in Moll, Feuerknistern und ein fernes Heulen, das in die Tiefe stürzt |

- Untertitel: „Himmlischer Chor“ bzw. „Höllisches Grollen“.
- Kategorie **Umgebung**, die Lautstärke regelt also auch der Regler „Umgebung“ im Spiel.
- Werte: `dimensions.intro-sound.enabled` (aus- und einschalten) und `volume`.
- **Eigene Aufnahmen:** Die Klänge sind synthetische Platzhalter wie die Statuen-Geräusche. Ersetzen kannst du sie durch eigene Dateien unter `resourcepack/assets/forgotten_ruins/sounds/dimension/heaven_intro.ogg` bzw. `hell_intro.ogg` (Ogg Vorbis, am besten mono). Neu erzeugen lassen sie sich mit `python tools/gen_intro_sounds.py`.

## Nicht im Spiel getestet

Kompiliert, beide Klänge erzeugt und geprüft (Länge, Lautstärkeverlauf). Im Spiel bitte prüfen:

1. Durch das Himmels- und das Höllentor gehen: Kommt der Klang, und gefällt er dir?
2. Lichtengel oder Statue mit Lichtbällen, Ring in der zweiten Hand: Fliegen die Bälle vorbei?
3. Ophaniel mit Ring: Seine Leuchtkugeln sollen weiter normal treffen.
