# Forgotten Ruins 0.99.0 – Bugfixes Nether: Kirche, Festung (Bastion), Gelände, Schädel

Stand 13.12.2026 · baut auf 0.98.0 auf · Ressourcenpaket unverändert · **Datapack geändert** (neue Beute für
Fässer, Witherschädel aus der Schatztruhe der Kirche) · **neue Welt nötig**, damit die Nether-Orte neu entstehen.

## Nether allgemein

1. **Komische Reihen neben den Strukturen:** Am Rand wurde das Gelände „weich hinauf“ an den Ort angeglichen. Dabei
   galt auch eine Höhlendecke als Hang: Es wurde ein Block mitten in die Luft gesetzt, Spalte für Spalte, und weil der
   Abstand zum rechteckigen Grundriss entlang einer Seite überall gleich ist, ergab das lange gerade Reihen (auch frei
   schwebend). Jetzt:
   - Felswand nur, wenn der Fels wirklich bis auf Ortshöhe durchgeht.
   - Ein Block wird nur gesetzt, wenn darunter innerhalb von 4 Blöcken gewachsener Boden kommt.
   - Der Abstand für den Hang ist verrauscht, dadurch keine geraden Stufenreihen mehr.
2. **Keine Witherskelett-Schädel mehr als Deko:** Vorher wurden 30 % der Schädel zu Witherschädeln, dazu welche an den
   Teufels-Altären und in der Festung (Knochenregale). Alle Orte setzen jetzt normale Skelettschädel. Auch aus der
   Schatztruhe der Kirche ist der Witherschädel raus.
3. **Abstand zwischen Orten im Nether** von 8 auf 32 Blöcke, und von Hand angelegte Orte (Testbefehl) zählen beim
   Abstand mit. Vorher konnte ein Altar mit Dorf direkt an bzw. in einer Festung entstehen.

## Nether-Kirche (kopfüber)

1. **Halber Block Abstand zwischen kleinem Teufel und Sockel:** Direkt nach dem Spawnen meldet Minecraft die
   Körperhöhe noch ohne Größe (die kleinen Statuen sind 0,85 groß). Die Statue wurde deshalb zu tief aufgehängt. Die
   Höhe wird jetzt aus der Größe gerechnet.
2. **Truhen ließen sich nicht öffnen:** Sie hingen an der Decke (früher Boden). Jetzt sind sie beim Bau
   „heruntergefallen“ und liegen auf der Innenseite des Daches bzw. der Kellerdecke, mit Luft darüber. Beute,
   Nachfüllen und Truhen-Erkennung nutzen dieselbe Stelle.
3. **Karmesin-Nyzel an der Decke:** Kopfüber setzt die Kirche kein Nyzel mehr (Boden wird Netherrack, im
   Seelensandtal Seelenerde), und keine Pflanzen, die unter der Decke hängen würden.
4. **Statuen nicht gespawnt:** siehe „Bitte prüfen“ – den Grund konnte ich im Code nicht sicher finden.

## Festung (Bastion)

1. **Lava fällt hinein:** Lavaquellen der Nachbarchunks entstehen erst nach dem eigenen Chunk und liefen dann in die
   Festung. Beim Anlegen wird jetzt die ganze Fläche samt 10 Blöcken Rand abgesucht: frei liegende Lavaquellen über
   Ortshöhe werden Gestein, fließende Lava verschwindet. Lavaseen darunter bleiben. Dafür werden jetzt auch die
   Chunks direkt um den Ort mitgeladen. Die Konsole meldet „… Lavablöcke gesichert“.
2. **Fässer leer:** Fässer in Nether-Orten bekommen eigene Beute (`nether_barrel`): meist Knochen, verrottetes Fleisch,
   Faden, Stöcke, Kohle, ab und zu ein paar Nuggets, oft fast leer. Beim Nachfüllen wieder neu.
3. **Bäume angeschnitten:** Riesenpilze (Karmesin/Wirr), die in der Fläche des Ortes stehen oder hineinragen, werden
   ganz entfernt, mit Hut und Ranken. Holz und Warzenblöcke der Vorlage selbst bleiben.
4. **Truhen nebeneinander:** Zwei Truhen nebeneinander mit gleicher Blickrichtung werden zu einer großen Truhe (gilt
   für alle Nether-Orte).
5. **Treppe hat Löcher:** noch nicht behoben, siehe „Bitte prüfen“.
6. **Altar in der Festung / versteckte Truhe:** siehe Abstand unter „Nether allgemein“ (Punkt 3).

## Bitte prüfen

1. Neue Welt, `/fr nether tp church`: kleiner Teufel bündig am Sockel? Truhen auf dem Dach innen, lassen sie sich
   öffnen? Kein rotes Nyzel an Decken?
2. **Statuen der Kirche:** Die großen Statuen hängen im oberen Bereich (früher unterer Keller). Sind sie dort wirklich
   nicht? Dann bitte die Konsole nach Fehlern zur Kirche durchsehen.
3. `/fr nether tp monastery`: Lava, Fässer, Pilze am Rand, die große Truhe (Zellen Ostflügel).
4. **Treppe mit Löchern:** Bitte Koordinaten oder welche Treppe (Bergfried, Turm, Gang zur Waffenkammer). Im Bauplan
   habe ich keine Treppe mit Lücken gefunden.
5. Gelände rund um Altar/Dorf im Seelensandtal: keine Reihen und schwebenden Blöcke mehr?

## Einspielen

`FR-einspielen.bat` starten (beendet den Server, tauscht die JAR, leert die Plugin-Daten bis aufs Ressourcenpaket,
archiviert die Welt als world_N und startet neu). Die neue JAR liegt zusätzlich schon in `D:\MC-test\plugins`.

---

*Für Claude:* `NetherBuilder.around()/surface()` (Hang), `inside()` Truhen (`TemplateIndex.chestType/landing`),
`NetherPalette.flipped`, Schädel in `NetherPalette.apply` und `SiteDecor`, `festung.py` Schädellisten (Vorlage nicht neu
gebaut, gleiche Listenlänge). `WorldgenSites`: Ring 1 auch im Nether, `netherSurround` (Lava, Pilz-Samen),
`netherTrees` (TreeCleaner mit Vorlagenholz). `Site.chestBlock/chestPos/fillBarrels`, `BARREL_LOOT`, `RuinLoot`
ohne Extras für Fässer. `RasterPlanner.compute` prüft Handpläne, `NetherPlanner.gap() = 32`. `Statue.hangHeight()`.
Gebaut mit OpenJDK 25 gegen paper-api 26.3.build.193; JAR = Klassen + Ressourcen neu, Ressourcenpaket aus 0.98.
