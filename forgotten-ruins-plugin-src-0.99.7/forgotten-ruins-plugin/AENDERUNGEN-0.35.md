# Forgotten Ruins 0.35.0 – Oberwelt-Orte entstehen mit der Weltgenerierung

Stand 29.10.2026 · baut auf 0.34.1 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt empfohlen** zum Testen; in
einer bestehenden Welt entstehen die neuen Orte nur in neu erzeugten Chunks.

Zweiter Schritt der Neugestaltung: Was im Nether seit 0.34 läuft, gilt jetzt auch für die Oberwelt. Kirche (mit
angebautem Friedhof), Friedhof, Altar und Kloster werden nicht mehr nachträglich gesucht und gebaut, sondern wie Dörfer
mit den Chunks.

## So entsteht ein Ort
1. **Plan vorab.** Für jede Zelle des Strukturrasters (wie bisher aus dem Datapack) steht der Plan fest, bevor es einen
   Block gibt: Biom, Wasser in der Nähe, Dörfer in der Nähe, dann die flachste Stelle im Umkreis in allen vier Drehungen.
   Die Höhen kommen direkt aus dem Rauschen des Weltgenerators (`ChunkGenerator.getBaseHeight`, oberster fester Block
   und Wasserspiegel), ohne einen Chunk zu laden.
2. **Bau je Chunk.** Jeder neue Chunk setzt seinen Ausschnitt: Im Grundriss wird alles Natürliche über dem Boden
   entfernt, unter Kloster und Kirche der Unterbau gesetzt und Höhlen gefüllt, dann die Vorlage. Um den Grundriss formt
   er das Gelände weich zum Ort hin (Böschung, Stützmauer am Steilhang, Ufer abdichten, Strand an der Küste). Jede
   Entscheidung hängt nur von der eigenen Spalte ab, daher keine Nähte, egal in welcher Reihenfolge die Chunks kommen.
3. **Anlegen.** Ist der erste Chunk eines Ortes entstanden, erzeugt das Plugin die übrigen im Hintergrund, entfernt, was
   aus Nachbarchunks noch in den Bau gewachsen ist (Bäume, Wasser), räumt alle angeschnittenen Bäume ganz weg (keine
   halben Bäume, kein schwebendes Laub) und legt dann den Ort an: Statuen, Truhen, Friedhof an der Kirche samt
   Seiteneingang.

## Platzwahl wie bisher
Dieselben Regeln und Einstellungen wie der bisherige Planer (`config.yml`, `structures.<ort>`): Suchradius, größte
Höhenspanne, Bodenhöhe als Perzentil, Kloster und Kirche dürfen ans Wasser (Anteil im Wasser begrenzt), sonst kein
Wasser in der Fläche und kein Wasser-Biom im Umkreis. Bewertet wird wie bisher die Erdbewegung, die Spanne und der
Abstand zur Rasterzelle. Passt nichts, entsteht dort kein Ort (wie bisher).

**Neu:** kein Ort neben einem Dorf. Liegt ein möglicher Dorf-Startpunkt (Vanilla-Raster, Dorf-Biom an der Oberfläche)
in Reichweite, entfällt der Ort. Überschneiden sich zwei geplante Orte, gewinnt Kloster vor Kirche vor Friedhof vor
Altar. Steht an der Stelle schon ein Ort aus einer älteren Version, entsteht dort kein neuer.

## Bestehende Welten
- Alte Orte bleiben, wie sie sind; Pläne des alten Planers in der Oberwelt werden nicht mehr gebaut.
- Chunks, die schon vor dem Update erzeugt waren, baut das Plugin nach, wenn ein neuer Ort hineinreicht. Steht darin
  auf Ortshöhe etwas Gebautes (vermutlich von einem Spieler), bleibt dieser Chunk unberührt und das Log meldet es.
- `structures.overworld-worldgen: false` schaltet zurück auf den Planer von 0.34. Ist das Gelände-Rauschen nach einem
  Server-Update nicht lesbar, passiert das von selbst (Warnung im Log).

## Befehle
- `/fr tp <church|graveyard|shrine|monastery>` – direkt vor den nächsten Ort in der Oberwelt (auch aus dem Nether).
  Ist der Ort noch nicht erzeugt, entsteht er beim Ankommen; Statuen und Truhen folgen nach ein paar Sekunden.
- `/fr plan` – in der Oberwelt: Stand der Weltgenerierung und die nächsten geplanten Orte mit Höhe und Platzwahl.
- `/fr plan <typ>` – hier einen Ort planen und sofort bauen lassen (Test).
- `/fr locate <typ>` und `/locate structure forgotten_ruins:…` – jetzt mit genauer Höhe.

## Technik
- `RasterPlanner` (neu): gemeinsamer Teil für Nether und Oberwelt (Raster, Pläne speichern, Überschneidungen).
  `NetherPlanner` und `OverworldPlanner` legen nur noch Platzwahl, Reichweite und Biome fest.
- `OverworldBuilder` (neu): Geländeformung und Vorlage Spalte für Spalte (Regeln aus `TerrainShaper` und
  `TemplatePlacer`).
- `WorldgenSites` gilt jetzt für beide Welten. Pläne der Oberwelt: `plugins/ForgottenRuins/overworld_plans_<welt>.json`.
- Die Geländeformung wird beim Planen mitgespeichert; geänderte Einstellungen gelten nur für neue Pläne.

## Geprüft
- Gegen die Paper-API 26.3 übersetzt, ohne Fehler.
- Vorschau ohne Server (`tools/vorschau_0_35/`): Altar, Friedhof, Kirche (Hügel und Küste), Kloster (Hügel und Küste).
  Kein Chunk schreibt außerhalb seiner Spalten, zwei verschiedene Reihenfolgen ergeben dieselbe Welt. Bilder:
  `docs/oberwelt_0_35_*.png`.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, ein Stück fliegen: Entstehen Orte, und sitzen sie natürlich im Gelände (Böschung, Mauer am Hang)?
2. `/fr tp church`: Kirche mit Friedhof, Seiteneingang, Statuen, Truhen?
3. Bäume am Rand: keine halben Bäume, kein schwebendes Laub?
4. Kloster: Labyrinth im Keller, Unterbau, keine Höhlen darunter?
5. Kommt ein Ort nah an ein Dorf? (Sollte nicht passieren.)
6. Spürbares Ruckeln beim Erkunden?
