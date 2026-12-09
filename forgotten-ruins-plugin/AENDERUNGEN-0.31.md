# Forgotten Ruins 0.31.0 – Phase 5, Schritt 2: Nether-Kirche

Stand 28.10.2026 · baut auf 0.30.1 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig** (neues Strukturraster im Datapack).

| Schritt | Inhalt | Stand |
|---|---|---|
| 1 · Nether-Altar | 0.30.0, Befehle mit Höhe 0.30.1 | ✓ im Spiel geprüft |
| **2 · Nether-Kirche am Boden** | **dieser Stand** | |
| 3 · Nether-Kloster am Boden | | |
| 4 · Behemoth | | |
| 5 · Höllentor im Nether + Kartenkette | | |
| 6 · Kopfüber-Kirchen | | |

## Was sich ändert

### Kirchen entstehen im Nether (NE2)
- Eigenes Strukturraster `forgotten_ruins:nether_chapel`: **Raster 28 Chunks, mind. 16 Chunks Abstand** (im Schnitt etwa eine Kirche alle 450 Blöcke).
- Biome wie beim Altar: Netherödnis, Karmesinwald, Wirrwald, Seelensandtal (keine Basaltdeltas).
- Gleiche Vorlage wie in der Oberwelt, **ohne angebauten Friedhof** (und damit ohne Seiteneingang).
- Beide Sockel: **Teufel** (Welt-Regel GR2), die kleinen Statuen sind Kobolde.
- Suchen: `/fr nether locate church` (mit Höhe, erkundet und baut wie beim Altar), `/locate structure forgotten_ruins:nether_chapel`, `/fr nether sites`, `/fr nether plan`. Testen an Ort und Stelle: `/fr nether plan church`.

### Platz finden unter der Nether-Decke
Die Kirche ist 58 Blöcke hoch (Turm 38 über dem Boden, Schiff etwa 19, Hof 1–2) und hat 19 Blöcke Keller. Mit einer festen Kopffreiheit für die ganze Fläche wie beim Altar passte sie im Nether fast nirgends hin. Deshalb:
- **Kopffreiheit je Spalte** nach dem Bauplan: über dem Hof reichen 10 Blöcke Luft, über dem Schiff etwa 25, über dem Turm etwa 44.
- Liegt „Boden“ mehr als die erlaubte Höhenspanne (12) über der Ebene, ist es eine Decke oder ein Überhang → Stelle verworfen („Decke oder Hang zu nah“).
- **Die Höhlendecke bleibt stehen.** Geräumt wird im Grundriss nur bis knapp über die jeweilige Spalte der Kirche, am Rand höchstens 12 Blöcke über dem Boden. Vorher hätte der Luftquader der Vorlage einen 33 × 43 × 38 großen Kasten in die Decke geschnitten.
- Lava im Grundriss oder direkt daneben → dort nicht.
- Der Altar ist davon nicht betroffen (bleibt wie in 0.30).

### Materialsatz für die Kirche (NE1, erweitert)
Zusätzlich zu den Umsetzungen des Altars:

| Oberwelt | Nether |
|---|---|
| glatter Sandstein, Sandstein, Lehmziegel | polierte Schwarzsteinziegel |
| geschnittener Sandstein | polierter Schwarzstein |
| gemeißelter Sandstein, gemeißelte Steinziegel | gemeißelte Netherziegel |
| weiße Terrakotta, Granit (auch Treppen) | Netherziegel |
| Kalzit | glatter Basalt |
| Ziegel, Ziegeltreppen (Dach) | rote Netherziegel |
| Tuff | Schwarzstein |
| blaues / hellblaues / türkises / hellgrünes Glas | rot / orange / magenta / gelb |
| Tiefenschiefer (Gruft, Katakomben) | bleibt (schon dunkel) |
| Erdmantel um die Keller (Stein, Andesit, Tuff, Erde) | **Netherrack** mit etwas Schwarzstein, Basalt, Quarz- und Golderz; im Seelensandtal mit Seelenerde |

- Kein Block der Vorlage darf zur Sockelmarkierung (gemeißelter polierter Schwarzstein) werden; die gemeißelten Steinziegel der Kirche werden deshalb zu gemeißelten Netherziegeln.
- Laub wird wie beim Altar zu Warzenblöcken (Karmesin, Wirr) bzw. fällt im Seelensandtal meist weg.

Vorschau: `docs/nether_kirche_vorschau.png` (Werkzeug `tools/preview_nether_church.py`).

## Noch nicht drin
- Kartenkette im Nether (Altar → Kirche → Kloster → Höllentor): Schritt 5. Die Truhenkarte der Kirche zeigt wie bisher zum Kloster; im Nether gibt es noch keins, also entsteht dort keine Karte.
- Kopfüber-Kirchen: Schritt 6.

## Technik
- `SiteType.CHURCH` hat jetzt das Nether-Raster `nether_chapel` (Datapack auch in `tools/build_church.py`).
- `StructureTemplate.top()`: höchster Block je Spalte. Damit prüft `SiteSearch` die Kopffreiheit je Spalte, `TerrainShaper` räumt je Spalte, `TemplatePlacer` lässt Fels über dem Bau stehen.
- `NetherPalette`: Erdmantel unter dem Boden, Sockelschutz, neue Umsetzungen.
- `Site`: im Nether kein angebauter Friedhof.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt: keine Fehler.
- Umsetzung für alle 97 Blockarten der Kirche durchgesehen, Vorschau gerendert.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, in den Nether, `/fr nether locate church` → Koordinaten mit Höhe, draufklicken.
2. Steht die Kirche auf dem Boden, ist das Gelände ringsum angeglichen? Bleibt die Höhlendecke über der Kirche stehen (kein ausgeschnittener Kasten)?
3. Gefällt der Look (Mauern, rotes Dach, Fenster)? Am besten je eine Kirche im Karmesinwald und im Seelensandtal.
4. Keller: Wendeltreppe, Gruft, Katakomben begehbar, keine Lava drin, ringsum Netherrack?
5. Zwei Teufel auf den Sockeln, Countdown und Jagd wie in der Oberwelt? Kein Friedhof daneben?
6. Wenn `/fr nether plan` viele „verworfen“ zeigt: Gründe notieren (die Kirche ist groß, im Nether wird sie seltener passen als der Altar).
