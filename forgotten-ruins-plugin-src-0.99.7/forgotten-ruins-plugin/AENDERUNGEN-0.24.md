# Forgotten Ruins 0.24.2 – keine schwebenden Inseln, Höhlen auch ringsum gefüllt

Stand 24.10.2026 · baut auf 0.24.1 auf. Ressourcenpaket unverändert. Neue Welt.

## Was sich ändert

**Keine schwebende Insel mehr über dem Kloster.** Die Vorlage räumt nur ihren eigenen Quader (bis 45 Blöcke über dem Hof). Was darüber lag, sollte der Abtrag entfernen. Der gab aber auf, sobald eine Säule als „gebaut“ galt oder er auf einen Block traf, den er nicht als Boden kannte. Jetzt wird im Grundriss **alles Natürliche über dem Klosterboden bis zum höchsten Block** entfernt: Boden, Stein, Erz, Schnee, Wasser, Pflanzen. Bäume darauf werden ganz entfernt. Nur Gebautes bleibt.

Der Abtrag in der Böschung macht bei unbekannten natürlichen Blöcken (Erz, Amethyst, Spinnennetz …) nicht mehr halt. Das gilt auch für Kirche, Friedhof und Altar.

**Höhlen auch unter dem Gelände ringsum.** Bisher nur unter dem Grundriss. Jetzt im ganzen angepassten Bereich (Kloster plus bis 28 Blöcke drumherum): alle Höhlen, Grundwasser und Lava unter dem Boden werden mit Stein gefüllt, bis 12 Blöcke unter den Bossraum. Wasser über dem Boden (Meer, See, Fluss) bleibt. Im Grundriss wird jetzt auch unter Säulen gefüllt, die als „gebaut“ galten.

Konsole bei „Neuer Ort“: zusätzlich „darüber geräumt N“.

## Bitte prüfen

1. Kloster am Berg: bleibt über dem Kloster noch etwas hängen?
2. Unter Kloster und Böschung im Zuschauermodus: noch Höhlen bis hinunter zum Bossraum?
3. Fallen am Rand Überhänge auf, die jetzt als Steinklotz aufgefüllt sind (Höhle unter einem Überhang wird mitgefüllt)?

---

# Forgotten Ruins 0.24.1 – Höhlen füllen, Bäume ganz oder gar nicht

Stand 24.10.2026 · baut auf 0.24.0 auf. Ressourcenpaket unverändert. Neue Welt (oder `/fr plan monastery` an neuer Stelle).

## Was sich ändert

**Unter dem Kloster ist nichts mehr hohl.** Höhlen, Grundwasser und Lava unter dem ganzen Grundriss werden mit Stein gefüllt (unter y 0 Tiefenschiefer), bis 12 Blöcke unter den tiefsten Keller. Auch die Lücken zwischen den Kellerebenen, wo die Vorlage nichts setzt. Gewachsener Stein und Erze bleiben. Die Kellerräume selbst bleiben frei, weil die Vorlage danach darübergesetzt wird. Einstellung: `structures.monastery.cave-fill-depth` (Standard 12, 0 = wie 0.24.0).

**Bäume nur ganz oder gar nicht:**
- Räumt die Vorlage oder die Geländeformung wildes Laub weg (Krone hängt ins Kloster, Laub wird zugeschüttet oder überbaut), wird der Baum dazu ganz entfernt. Vorher blieb er mit abgeschnittener Krone stehen. Erkannt wird das an geräumtem Laub in Reichweite der Krone (5 Blöcke um das Holz).
- **Riesenpilze** zählen jetzt wie Bäume (Stiel und Hut zusammen). Vorher blieben Hutreste als Bogen stehen.
- Laubreste angeschnittener Kronen werden auch dann gefunden, wenn Stamm und Kronenmitte schon geräumt sind.

Bäume weiter weg vom Kloster bleiben wie bisher stehen. Direkt am Rand kann jetzt etwas mehr verschwinden als vorher.

## Technisches

- `StructureTemplate.voidTopAt(x, z)`: höchste leere Zelle unter dem Hof je Säule; `TerrainShaper.underfill` füllt von `oy − cave-fill-depth` bis dorthin, auch unter abgetragenen Säulen.
- `Ground.isHugeMushroom`; `TemplatePlacer` und `TerrainShaper` sammeln geräumtes wildes Laub (`clearedLeaves`) und Pilzblöcke als Baumkeime.
- `TreeCleaner`: Riesenpilze zählen als Holz; neuer Fall „angeschnitten“ neben „schwebt“; geräumtes Laub ist Startpunkt für die Laubreste-Suche.
- Konsolenmeldung „Neuer Ort“ nennt zusätzlich „Höhlen N“.

## Geprüft

- Kompiliert wie 0.24.0 gegen die API-Nachbildung; Gegenprobe mit den unveränderten 0.23.1-Quellen von Ground, TemplatePlacer, TreeCleaner und SiteBuilder ergibt identischen Bytecode.
- Vorlage ausgezählt: 218 Säulen haben Lücken zwischen den Ebenen (1080 Zellen), die jetzt mit gefüllt werden.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Unter dem Kloster graben oder mit Zuschauermodus durchfliegen: noch Höhlen unter dem Grundriss?
2. Bäume am Rand: Gibt es noch angeschnittene Kronen oder Pilzreste? Verschwinden jetzt zu viele?
3. Bleiben die Kellerräume und das Labyrinth unverändert begehbar?

---

# Forgotten Ruins 0.24.0 – Kloster, Schritt 4: die Generierung

Stand 24.10.2026 · baut auf 0.23.1 auf. Ressourcenpaket unverändert. **Neue Welt** anlegen (das Strukturset gilt nur für neue Chunks).

## Was sich ändert

**Das Kloster spawnt jetzt natürlich.** Neues Strukturset `forgotten_monastery` (Abstand 64 Chunks, mindestens 40, nicht näher als 10 Chunks an einer Kirche). Biome wie die Kirche, dazu **Strände**. Gebaut wird es wie Kirche und Friedhof vom Plugin, sobald ein Spieler in der Nähe ist (`/fr plan` zeigt den Stand).

**Höher platziert.** Die Bodenhöhe ist nicht mehr die Mitte des Geländes, sondern die Höhe, unter der 75 % des Landes liegen, plus 1 Block. Das Kloster sitzt also auf einem Sockel, statt sich in den Hang zu graben. Gemessen wird nur über trockenem Land.

**Ebenen verbinden.** Vom Klosterboden zur Umgebung:
- Normales Gefälle: weiche Böschung wie bisher.
- **Stützmauer (neu):** Fällt das Gelände am Rand 5 Blöcke oder mehr ab, steht direkt am Kloster eine 2 Blöcke dicke Mauer aus Steinziegeln (bemoost, rissig) bis zur Bodenhöhe. Bis 10 Blöcke reicht sie bis zum Gelände, bei mehr beginnt an ihrem Fuß wieder eine Böschung.

**Danach auffüllen (Unterbau, neu).** Die Vorlage hat unter dem Hof nur 4 Schichten (Gras, Erde). Liegt das Gelände tiefer, wird darunter bis zum Grund mit Stein aufgefüllt, auch Wasser. Vorher hätte die Bodenplatte über einem Hohlraum geschwebt.

**Küste (neu).** Das Kloster darf ans Meer, an Flüsse und Seen:
- Bis 35 % der Fläche dürfen im Wasser liegen, der Grund höchstens 24 Blöcke unter dem Klosterboden.
- Der Boden liegt immer mindestens 2 über dem Meeresspiegel.
- Am Wasser wird die Stützmauer zur **Kaimauer**, davor eine Böschung aus Sand unter Wasser. Aufgeschütteter Boden auf Meereshöhe bekommt Sand (Strand) statt Gras.

Schnitte (nachgerechnet, nicht im Spiel): `docs/kloster_gelaende.png`

## Einstellungen (config.yml, `structures.monastery`)

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `search-radius` | 40 | Suchradius um den Vorschlag des Weltgenerators (vorher 32) |
| `max-height-range` | 16 | größte Höhenspanne des Landes (vorher 14) |
| `floor-percentile` | 0.75 | 0.5 = Mitte wie bisher, höher = Kloster höher |
| `raise` | 1 | zusätzliche Blöcke Sockel |
| `coast` | true | false = wie bisher, kein Wasser in der Nähe |
| `max-water-share` | 0.35 | Anteil der Fläche im Wasser |
| `max-fill-depth` | 24 | so tief darf aufgefüllt werden |
| `retaining-wall-min` / `-max` | 5 / 10 | Stützmauer ab / bis (min 0 = aus) |

Neue Schlüssel ergänzt das Plugin beim Start selbst. Stehen noch die alten Standardwerte 32/14 drin, nimmt der Planer 40/16.

## Technisches

- `SiteSearch.Settings`: `raise`, `maxWaterShare`, `maxFillDepth`; Spanne und Bodenhöhe nur über trockenen Säulen; neuer Ablehnungsgrund „zu tief aufzufüllen“.
- `TerrainShaper`: `underfill(Vorlage, Platzierung)`, `walls(min, max)`, `coast(Meereshöhe)`. Für Kirche, Friedhof und Altar ändert sich nichts.
- `StructureTemplate.bottomAt(x, z)`: unterste Zelle der Vorlage je Säule.
- `SitePlanner`: Kloster überspringt die Wasserprüfung, wenn `coast` an ist; Konsolenmeldung „Neuer Ort“ nennt jetzt auch Unterbau- und Mauerblöcke.
- Datapack: `worldgen/structure_set/forgotten_monastery.json`, Biom-Tag um `#minecraft:is_beach` ergänzt.

## Geprüft

- Geänderte Klassen kompiliert und in die Jar übernommen. Gradle konnte hier nichts herunterladen, deshalb gegen eine API-Nachbildung aus den Aufrufen der 0.23.1-Jar übersetzt (Gegenprobe: die unveränderten 0.23.1-Quellen ergeben damit denselben Bytecode wie deine Jar). Bytecode Java 21, läuft auf Java 25. Bitte einmal regulär mit `gradlew build` bauen.
- Platzierung (Welt ↔ Bauplan) in allen vier Drehungen nachgerechnet.
- Höhe, Böschung, Mauer, Unterbau und Küste in Python nachgebaut (`tools/sim_kloster_gelaende.py`).
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Neue Welt, `/fr locate monastery` → hinfliegen. Konsole meldet „Neuer Ort: Kloster … Unterbau …, Mauer …“.
2. Zum Ausprobieren an bestimmten Stellen: `/fr plan monastery` (am Hang, an der Küste, im Flachen).
3. Sitzt es angenehm erhöht? Wenn zu hoch: `floor-percentile` auf 0.6 oder `raise` auf 0.
4. Stützmauer: wirkt sie wie eine alte Klostermauer, oder lieber nur Böschung (`retaining-wall-min: 0`)?
5. Küste: Kaimauer und Sand davor stimmig? Läuft irgendwo Wasser auf den Hof?
6. Schwebt irgendwo die Bodenplatte, oder sieht man Kellermauern von außen?
