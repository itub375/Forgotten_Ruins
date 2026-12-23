# Forgotten Ruins 0.33.0 – Phase 5, Schritt 3: Nether-Kloster

Stand 28.10.2026 · baut auf 0.32.2 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig** (neues Strukturraster im Datapack).

| Schritt | Inhalt | Stand |
|---|---|---|
| 1 · Nether-Altar | 0.30.0, 0.30.1 | ✓ |
| 2 · Nether-Kirche am Boden | 0.31.0–0.32.2 | ✓ |
| **3 · Nether-Kloster am Boden** | **dieser Stand** | |
| 4 · Behemoth | | |
| 5 · Höllentor im Nether + Kartenkette | | |
| 6 · Kopfüber-Kirchen | | |

## Klöster entstehen im Nether (NE3)
- Eigenes Strukturraster `forgotten_ruins:nether_monastery`: **Raster 36 Chunks, mind. 20 Chunks Abstand** (im Schnitt etwa ein Kloster alle 580 Blöcke), nicht näher als 8 Chunks an einer Nether-Kirche.
- Biome wie Altar und Kirche: Netherödnis, Karmesinwald, Wirrwald, Seelensandtal (keine Basaltdeltas).
- Gleiche Vorlage wie in der Oberwelt. Alle 5 Statuen sind **Teufel** (Welt-Regel GR2): Focalor, Morax, Malphas auf denselben Sockeln wie Raphael, Gabriel, Camael oben.
- Der Vorlauf (0.32) baut die Klöster automatisch vorab, wie Altar und Kirche.
- Suchen: `/fr nether locate monastery` (mit Höhe), `/locate structure forgotten_ruins:nether_monastery`, `/fr nether sites`, `/fr nether plan`. Testen an Ort und Stelle: `/fr nether plan monastery`.

## Platz finden (wie die Nether-Kirche)
Alles aus 0.32–0.32.2 gilt auch für das Kloster:
- erst Stellen mit genug Luft darüber (Kopffreiheit je Spalte), sonst **Gewölbe aushöhlen**;
- **Mindestsichtbarkeit**: eine offene Höhle in höchstens 24 Blöcken, dorthin ein 11 breiter **Gang**;
- **nie durchs Grundgestein** (Decke und Boden je 6 Blöcke Abstand, doppelt gesichert);
- am Lavasee erlaubt (bis 35 % der Fläche), **Unterbau**, **Stützmauer** aus Schwarzsteinziegeln, Höhlen und Lava unter dem Kloster bis 12 Blöcke unter die Bosshalle gefüllt.
- Neu: Im Nether sucht das Plugin für das Kloster gröber (Umkreis 36, Raster 6 statt 40 und 4), weil jede Bodenprüfung unter der Decke viel teurer ist als in der Oberwelt. Einstellbar in `config.yml` unter `structures.monastery.nether-search-radius` und `nether-search-step`.
- `/fr nether locate monastery` wartet je Stelle bis zu 6 Minuten (Altar und Kirche 2,5), das Kloster ist gut zwanzigmal so groß.

## Zwiebeltürme eingestürzt
Wie der Kirchturm in der Nether-Kirche, aber für **mehrere Türme**:
- Bruchkante etwa auf Höhe des Kirchendachs (25 Blöcke über dem Boden). Der **Dachfirst der Klosterkirche bleibt** stehen, nur kompakte Türme stürzen ein.
- Je Turm ein eigener **Schuttkegel**, er fällt in die Richtung mit dem meisten freien Platz (beim Kloster beide nach Westen auf den Vorplatz, nicht ins Kirchenschiff). Die **Glocke** liegt im Schutt des Turms, aus dem sie gefallen ist.
- Damit braucht das Kloster nur noch etwa 30 statt 45 Blöcke Luft.
- Die Nether-Kirche bleibt genau wie in 0.32.

## Materialsatz für das Kloster (NE1, erweitert)

| Oberwelt | Nether |
|---|---|
| Quarz (glatt, Block) | polierter Schwarzstein |
| Quarzsäule | polierter Basalt |
| gemeißelter Quarz | gemeißelte Netherziegel |
| Diorit / polierter Diorit | Basalt / glatter Basalt |
| roter Sandstein (glatt, geschnitten) | rote Netherziegel |
| Kupfer (Kuppeln, alle Patina-Stufen) | Netherziegel |
| hellblaue Terrakotta, Beton, Wolle | Glutfarben wie die Fenster (orange, rot, grau) |
| **Brunnen** (Wasser) | **Lavabrunnen** |
| Ackerland mit Weizen, Karotten, Kartoffeln, Roter Bete | **Seelensand mit Netherwarzen** |
| Azaleen, Blumentöpfe | Pilze bzw. Wither-Rosen, Töpfe mit Nether-Pflanzen |

- **Kellerwände bleiben Mauerwerk.** Bei der Kirche wird alles unter dem Boden aus Stein, Tuff, Andesit und Erde zu Netherrack (Erdmantel). Im Kloster sind Tuff und Andesit aber Wandsteine der Keller. Jetzt wird nur, was nicht an einen Raum grenzt, zu Netherrack; sichtbare Wände werden Schwarzstein.
- **Labyrinth:** Die Gänge, die das Plugin je Kloster neu baut, sind im Nether aus Schwarzstein (Ebene 1) bzw. Tiefenschiefer mit Schwarzstein (Ebene 2), die Schädel manchmal Witherskelett-Schädel. Gilt auch für `/fr site maze neu`.

Vorschau: `docs/nether_kloster_vorschau.png` (Werkzeug `tools/preview_nether_monastery.py`).

## Noch nicht drin
- **Behemoth** (Schritt 4): Die Bosshalle im Nether-Kloster ist leer. **Michael erscheint im Nether nicht** (Engel nur in der Oberwelt). Die Schatztruhe in der Halle ist deshalb frei zugänglich.
- Kartenkette (Schritt 5): Die Karte zum Kloster in Nether-Kirchen zeigt schon auf das nächste Nether-Kloster (die Ortssuche läuft je Welt). Die Karte zum Höllentor liegt bis Behemoth wie in der Oberwelt in den Klostertruhen.

## Technik
- `SiteType.MONASTERY` hat das Nether-Raster `nether_monastery` (Datapack auch in `tools/build_monastery.py`; dort `NATURAL = True` mit den Werten aus 0.24, sonst hätte das Skript das Oberwelt-Raster gelöscht).
- `StructureTemplate.towers()` (mehrere Türme), `ruined()` wählt je Ortstyp, `exposed()` (Zelle grenzt an Luft der Vorlage).
- `RubblePlacer`: je Turm ein Schuttkegel.
- `NetherPalette`: `keepWalls`, `fountain`, neue Umsetzungen. `TemplatePlacer`: sichtbare Kellerwände.
- `MazeCarver.palette()`, `Site`: kein Michael im Nether, Neuwürfeln des Labyrinths mit Nether-Satz.
- `SitePlanner`: eigene Sucheinstellungen im Nether für das Kloster. `NetherScout`: Wartezeit je Ortstyp.

## Geprüft
- Alle 85 Java-Dateien geparst, Übersetzung ohne Paper-API mit der von 0.32.2 verglichen: keine neuen Fehler im eigenen Code (nur die fehlenden API-Klassen, wie vorher auch).
- **Nicht gegen die Paper-API übersetzt**: Das Paper-Repository war aus der Arbeitsumgebung nicht erreichbar. Bitte selbst bauen (`gradlew build`).
- Vorschau gerendert (Turmschutt, Lavabrunnen, Schnitt durch Labyrinth und Bosshalle).
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, Nether: `/fr nether locate monastery` → wird gebaut? Wie lange dauert es, hakt der Server dabei?
2. Steht das Kloster am Boden, sichtbar aus einer offenen Höhle, mit Gang dorthin? Decke und Grundgestein unversehrt?
3. Zwiebeltürme eingestürzt, Schutt mit Glocke auf dem Vorplatz, Kirchendach heil?
4. Look: Mauern, Dächer, Lavabrunnen im Innenhof, Netherwarzen im Garten. Am besten je ein Kloster im Karmesinwald und im Seelensandtal.
5. Keller: Wände Schwarzstein (nicht Netherrack), Labyrinth begehbar, keine Lava drin, ringsum Fels.
6. Teufel auf den 5 Sockeln, Countdown und Erwachen wie in der Oberwelt? Kein Michael in der Bosshalle?
7. Wie oft steht in `/fr nether plan` beim Kloster „verworfen“, und mit welchem Grund?
