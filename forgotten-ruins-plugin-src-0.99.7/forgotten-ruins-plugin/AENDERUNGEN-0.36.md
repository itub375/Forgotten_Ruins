# Forgotten Ruins 0.36.0 – altes Generierungssystem entfernt

Stand 29.10.2026 · baut auf 0.35.0 auf. **Ressourcenpaket unverändert** (0.27.0). Für die Orte ändert sich nichts:
Plan und Bau sind derselbe Code wie in 0.35 (im Spiel bestätigt).

Letzter Schritt der Neugestaltung (Plan Weltgenerierung, Schritt 5): Orte entstehen nur noch über die
Weltgenerierung. Der alte Weg aus 0.12–0.33 ist aus dem Plugin genommen.

## Entfernt
- **Alter Planer:** Datapack-Struktur abfangen, Plan merken, warten bis ein Spieler kommt, Umgebung laden, Stelle in der
  geladenen Welt suchen, über viele Ticks bauen. Dazu `plans.json`.
- **Vorlauf** (0.32): Chunks kommender Orte im Hintergrund erzeugen.
- **Nether-Erkundung** (0.30.1): `/fr nether locate` hat einen Kandidaten erkundet und bauen lassen.
- **Rückfall** auf den alten Planer, wenn das Gelände-Rauschen nach einem Server-Update nicht lesbar ist. Dann
  entstehen in der Oberwelt keine neuen Orte, und das Log meldet einen Fehler (bitte melden). Der Nether plant wie
  bisher ohne Gelände weiter (feste Höhe, Gewölbe wird ausgehöhlt).
- **Wasserfilter für Datapack-Strukturen** (nur nötig, wenn der Weltgenerator selbst baute).
- **Nachbesserung alter Orte** (Gelände nachträglich anpassen, Bäume nachträglich räumen). Orte aus älteren Versionen
  bleiben, wie sie sind.

Der Code liegt unbenutzt in `archiv/alter-planer-0.35/` (wird nicht übersetzt), mit einer Übersicht in `LIESMICH.md`.

## Was sich spürbar ändert
- **Nur Oberwelt und erster Nether.** In weiteren Welten (zusätzliche Oberwelten, Ende) entstehen keine Orte mehr; der
  Weltgenerator darf sie in keiner Welt selbst bauen.
- **Befehle:** `/fr site terrain` und `/fr nether locate stop` entfallen. `/fr nether locate <typ>` antwortet sofort aus
  dem Plan (wie seit 0.34). `/fr plan` außerhalb von Oberwelt und Nether meldet, dass dort nichts entsteht.
- **/fr graveyard** setzt den Friedhof sofort (ohne Geländeanpassung), nur zum Testen.
- **Kirchen ohne Friedhof aus älteren Versionen** bekommen ihn weiter, aber ohne Geländeanpassung.
- `/locate` und Karten zeigen außerhalb der Weltgenerierung nur noch angelegte Orte, keine vermuteten.

## Einstellungen (`config.yml`)
Entfallen und beim Start entfernt (Stand 15): `structures.plugin-placement`, `player-range`, `prebuild`,
`prebuild-radius`, `prebuild-radius-nether`, `monastery.nether-search-radius`, `monastery.nether-search-step`.
Bleiben: `nether-worldgen`, `overworld-worldgen` (false = in dieser Welt entstehen keine neuen Orte), Wasserabstand und
die Werte je Ort.

## Technik
- `SiteConfig` (neu): Einstellungen der Platzwahl, Sperre der Datapack-Strukturen, Labyrinth-Helfer, Bäume an
  Statuen. `SiteConfig.Search` ersetzt `SiteSearch.Settings`.
- `Placement.rect()` und `Placement.annex(...)` ersetzen `SiteSearch.rect` und `annexPlacement`.
- `TreeCleaner.key`/`woodOf` (vorher `TemplatePlacer`), `NetherLookup` (Nether-Welt, Nether-Stelle, Ortszeile; vorher
  `NetherScout`).
- Entfernt: `SitePlanner`, `SitePrebuilder`, `NetherScout`, `SiteBuilder`, `SiteSearch`, `TerrainShaper`,
  `TemplatePlacer`; `WaterFilter` nur noch mit den Biom-Helfern. Rund 2 750 Zeilen weniger.
- Vorschau `tools/vorschau_0_35/` auf die neuen Namen umgestellt.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) übersetzt, ohne Fehler.
- Vorschau ohne Server mit altem (0.35) und neuem Code: Altar, Friedhof, Kirche (Hügel, Küste) und Kloster (Hügel) in
  der Oberwelt ergeben dieselben Blöcke. Altar, Kirche und Kloster im Nether ebenso, bis auf den zufälligen Bewuchs und
  Schmuck (Wurzeln, vergoldeter Schwarzstein, Schädel), der auch zwischen zwei Läufen mit demselben Code wechselt.

## Bitte prüfen
1. Server starten: keine Fehler im Log, `config.yml` ohne die entfallenen Schalter.
2. Neue Welt, `/fr tp church`, `/fr tp monastery`, `/fr nether tp shrine`: Orte wie in 0.35.
3. `/fr nether locate church` und `/locate structure forgotten_ruins:forgotten_church`: Antwort mit Höhe.
