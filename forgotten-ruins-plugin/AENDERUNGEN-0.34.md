# Forgotten Ruins 0.34.0 – Nether-Orte über die Weltgenerierung

Stand 29.10.2026 · baut auf 0.33.1 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig.** Roadmap und Erweiterungen pausieren, bis die neue Generierung steht (siehe `PLAN-Weltgenerierung.md`).

| Schritt | Inhalt | Stand |
|---|---|---|
| **1 · Grundgerüst, Nether-Altar, `/fr nether tp`** | **dieser Stand** | |
| **2 · Nether-Kirche (Felssockel)** | **dieser Stand** | |
| **3 · Nether-Kloster** | **dieser Stand** | |
| 4 · Oberwelt umstellen | später | |
| 5 · altes System entfernen | später | |

Die Schritte 1 bis 3 hängen am selben Grundgerüst, deshalb kommen sie zusammen. Die Oberwelt läuft unverändert wie in 0.33.1.

## Wie es jetzt funktioniert (wie bei Dörfern)

1. **Plan ohne Chunks.** Aus Welt-Seed, Strukturraster des Datapacks und Biom steht für jede Rasterzelle fest, ob dort ein Ort entsteht. Dann wählt das Plugin Stelle, Höhe und Drehung aus dem **Gelände-Rauschen des Weltgenerators**, ohne einen Chunk zu laden. Gleicher Seed ergibt immer denselben Plan. Die Eckdaten werden gespeichert (`plugins/ForgottenRuins/nether_plans_<welt>.json`), ein halb erzeugter Ort bleibt also auch nach Neustart oder geänderter Einstellung gleich.
2. **Bau je Chunk.** Jeder neue Nether-Chunk setzt beim Erzeugen seinen 16 × 16-Ausschnitt aller Orte, die ihn berühren. Jede Regel arbeitet Säule für Säule und schaut nie in Nachbar-Chunks. Deshalb passen die Chunks nahtlos zusammen, egal in welcher Reihenfolge sie entstehen.
3. **Anmelden.** Sobald ein Chunk eines Ortes entstanden ist, erzeugt das Plugin die übrigen Chunks des Ortes im Hintergrund, räumt hineingewachsene Pilze, Ranken, Glowstone und Lava aus dem Gebäude und legt den Ort an (Teufel auf den Sockeln, Truhen, Countdown wie bisher). Im Log: „Neuer Ort: … (Nether) …“.

Weggefallen sind im Nether: Vorlauf, Erkundung bei der Ortssuche, Chunk-Tickets über Minuten, Bauaufträge über viele Ticks, verworfene Pläne.

**Chunks, die schon vor dem Plugin erzeugt wurden** (z. B. am Nether-Spawn beim ersten Serverstart), baut das Plugin beim Anmelden in der geladenen Welt nach. Im Log steht dann „davon n nachgebaut“.

## Platzwahl

- Kandidaten im Umkreis der Rasterzelle (Altar 12, Kirche 24, Kloster 32 Blöcke), je vier Drehungen, Bodenhöhen aus den echten Höhlenböden.
- Bewertet wird, wie viel Fels über dem Ort weg muss, wie viel unter ihm fehlt (Lava zählt extra), wie offen die Umgebung ist und der Abstand zur Rasterzelle. Nähe zu Festungen und Bastionen kostet Punkte.
- **Es wird immer gebaut.** Passt nichts gut, gewinnt die am wenigsten schlechte Stelle; der Bau höhlt aus und füllt auf.
- **Sichtbarkeit:** Ist die Umgebung fast überall Fels (weniger als 4 von 24 Messpunkten offen), führt ein **Gang** (etwa 9 breit, gewölbt) zur nächsten offenen Höhle.
- Überschneidungen: Kloster vor Kirche vor Altar. Ein Ort, der einen wichtigeren berührt, entfällt.

## Grundgestein und Höhe (harte Regel)

Jeder Ort hat ein **Höhenfenster**, das vor dem Bau feststeht:
- Boden nie unter y 33 (Lavasee), tiefster Keller samt Felssockel über y 6.
- Gebäude samt Gewölbe bleibt unter y 121, also mit sechs Blöcken Abstand zur Grundgestein-Decke. Das Gewölbe wird auch beim Aushöhlen nie höher.
- Zusätzlich prüft jede einzelne Blockänderung die Schutzzone und lässt Grundgestein in Ruhe (doppelt gesichert).
- Fenster: Altar 33–109, Kirche 33–92, Kloster 40–84 (Boden).

## Fehler 1 behoben: kein Block mehr unter der Nether-Kirche

**Ursache:** Die Vorlage ist unter dem Boden ein voller Quader (Erdmantel und Außenhaut um die Keller). 0.33 setzte ihn ganz, verkleidete ihn außen mit Netherrack und füllte darunter noch Höhlen und Lava bis 12 Blöcke tief senkrecht auf. Über einer Höhle oder einem Lavasee stand so ein riesiger Quader mit geraden Kanten.

**Jetzt:** Alles unter dem Boden, was man von keinem Keller aus sieht, ist **Füllung**, kein Mauerwerk. Es reicht nur so weit wie der **Felssockel** des Ortes:
- in der Mitte am tiefsten (Kiel, bis unter den tiefsten Keller), zum Rand hin flach, mit verrauschter Unterkante;
- um die Keller immer mindestens zwei Blöcke Fels, auch seitlich (drei Säulen);
- unter dem Vorplatz läuft er schräg nach außen aus (umgedrehter Kegel), statt senkrecht unter dem Rand aufzuhören;
- darunter bleibt das Gelände, wie es ist (Höhle, Lavasee).

Die Keller sind also weiter rundum in Fels gebettet, aber in einer natürlichen Form. Vorschau: `docs/nether_0_34_kirche_schwebend.png` und `docs/nether_0_34_kloster_schwebend.png` (schlimmster Fall: ohne Geländewissen über einer offenen Höhle).

## Fehler 2 behoben: Kloster im Nether

Das Kloster entsteht jetzt wie Altar und Kirche mit den Chunks. Es gibt keine Suche nach 110 × 112 freien Blöcken mehr, die im Nether fast immer scheiterte. Die Stelle steht vorab fest, der Bau höhlt aus und füllt auf.

## Gewölbe, Vorplatz, Lava

- **Gewölbe:** So hoch wie das Gebäude in der Nähe plus Kopffreiheit, weich gerundet (kein Kasten, keine Schächte am Turm), über dem Hof mindestens 10 Blöcke. Nach außen fällt es ab. Gebautes (Festungsbrücken) bleibt stehen.
- **Vorplatz und Böschung:** Auf Ortshöhe eingeebnet, mindestens bis zum Ankunftspunkt. Weiter außen weich zum Gelände hinauf oder als Böschung hinab. Über einem Abgrund endet er als Kante.
- **Lava:** Natürliche Lava über dem Boden rund um den Hohlraum wird Basalt, damit nichts hineinläuft. Ein Lavasee unter dem Ort bleibt, wie er ist, ohne Basaltring.
- Bewuchs nach Biom, Turmschutt mit Glocke, Labyrinth, Lavabrunnen und Materialsatz wie in 0.32/0.33.

## Neue und geänderte Befehle

| Befehl | Was |
|---|---|
| `/fr nether tp <shrine\|church\|monastery>` | **neu:** direkt vor den Eingang des nächsten Ortes, auch aus der Oberwelt (Stelle x/8, z/8). Noch nicht erzeugte Orte entstehen beim Ankommen. |
| `/fr nether locate <typ>` | sofort, mit Höhe, aus dem Plan (keine Erkundung mehr) |
| `/fr nether plan` | Orte in der Nähe: Boden, Stand (geplant, entsteht, angelegt), Platzwahl |
| `/fr nether plan <typ>` | hier einen Ort planen und in der geladenen Welt bauen lassen (Test) |
| `/fr nether status` | Stand der Weltgenerierung |
| `/locate structure forgotten_ruins:nether_…`, `/fr locate` im Nether | mit genauer Höhe aus dem Plan |

## Einstellung

`config.yml`, `structures.nether-worldgen: true`. Mit `false` läuft der Nether wie in 0.33.1.

## Technik

- Neu: `NetherPlanner` (Plan, Platzwahl, Speichern), `NetherPlan`, `NetherBuilder` (Bau je Säule), `NetherOverlay` (Labyrinth und Turmschutt vorab berechnet), `NetherSites` (Populator, Anmelden, Teleport, Ortssuche), `TemplateIndex` (Vorlage nach Säulen), `BlockCanvas` (dieselben Regeln im Weltgenerator, in der geladenen Welt und in der Vorschau), `NetherTerrain`/`NoiseNetherTerrain`.
- **Gelände-Rauschen ohne paperweight:** `NoiseNetherTerrain` ruft `ChunkGenerator.getBaseColumn` (wie Minecraft für Dörfer) über Reflexion auf. Am Build ändert sich nichts. Klappt das nach einem Minecraft-Update nicht mehr, steht beim Start einmal „Nether-Gelände aus dem Weltgenerator nicht verfügbar“ im Log, und die Orte werden ohne Geländewissen geplant (feste Höhe, Gewölbe wird ausgehöhlt).
- `MazeCarver` und `RubblePlacer` arbeiten auf einer `BlockCanvas` statt direkt auf der Welt.
- `SitePlanner`, `SitePrebuilder` und die Erkundung (`NetherScout`) lassen den Nether aus, solange die Weltgenerierung an ist.

## Geprüft

- **Gegen die echte Paper-API 26.3 (Build 227) übersetzt**, ohne Fehler. Die API kam aus deinem Gradle-Cache.
- **Vorschau ohne Server** (`tools/vorschau_0_34/`): Der echte Planer und Baucode liefen in einem künstlichen Nether (Höhlen, Lavasee, Grundgestein) für Altar, Kirche und Kloster, je in normalem Gelände, über einer offenen Höhle und im massiven Fels mit Gang.
  - Kein Chunk schreibt außerhalb seiner eigenen Säulen.
  - Grundgestein und Schutzzone bleiben in allen Fällen unberührt.
  - Zwei verschiedene Chunk-Reihenfolgen ergeben dieselbe Form, also keine Nähte. Ausnahme ist das Seelensandtal, wo der Materialsatz Laub zufällig weglässt. Das ist nur Aussehen, keine Naht.
  - Bauzeit etwa 10–14 ms je Chunk, Platzwahl 0,1 s (Altar) bis 0,5 s (Kloster), einmal je Ort.
- **Nicht im Spiel getestet.** Das Gelände-Rauschen konnte ich hier nur nachbilden, nicht gegen den echten Server aufrufen.

## Bitte prüfen

1. **Neue Welt.** Im Log beim Start: „Nether-Orte werden mit der Weltgenerierung gebaut (…), Gelände: aus dem Weltgenerator (…)“. Steht dort „ohne (feste Höhe)“ oder „nicht verfügbar“: die Zeile schicken.
2. `/fr nether tp shrine`, dann `church`, dann `monastery` (aus der Oberwelt). Steht der Ort beim Ankommen? Hakt der Server dabei?
3. Kirche und Kloster von unten ansehen (Zuschauermodus): Felssockel statt Quader? Keller rundum im Fels, keine Löcher, keine Lava drin?
4. Decke heil, Gewölbe schön rund, keine Lava läuft in den Hohlraum?
5. Nahtstellen: gerade Kanten oder Versätze an Chunkgrenzen (alle 16 Blöcke)?
6. Statuen, Truhen, Labyrinth und Turmschutt wie in 0.33?
7. `/fr nether plan` in der Nähe eines Klosters: die Zeile mit „Boden …, offen …/24“ schicken, wenn dir etwas komisch vorkommt.
