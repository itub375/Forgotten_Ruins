# Forgotten Ruins 0.12 – Änderungen

Paper 26.3 · Stand 22.10.2026 · baut auf **0.10.0-phase6.7b** auf (0.11.0 verworfen)
Umgesetzt aus der Roadmap: **Paket A** (G1, G2, G5), **Paket B** (S2, S3, G3, G4, L1, M1–M4, I1–I4) und **M5**.

## Beim Update beachten

- **Neue Datei `balance.yml`.** Beim ersten Start wird sie angelegt. Werte, die in der alten `config.yml` **selbst geändert** waren, werden übernommen; Standardwerte nicht (sonst würden neue Standards wie Trophäe 30 % nicht greifen). Die alte Datei wird als `config-10.bak.yml` gesichert. Die `config.yml` enthält danach nur noch Ressourcenpaket, Platzierung, Welten und Tore.
- Das **Ressourcenpaket ist unverändert** (gleiche Prüfsumme), Spieler laden nichts neu.
- Neue Biome und Wasserabstände gelten nur für **neu erzeugte** Chunks. Bestehende Orte bleiben.
- Ein **noch nicht gebautes** Tor, das am Wasser liegt, sucht sich beim Start eine trockene Stelle. Ein schon gebautes Tor im Meer verlegt man mit `/fr gate build <heaven|hell>` an den eigenen Standort.
- Gegenstände im Inventar und in Truhen werden beim Einloggen bzw. Öffnen umgestellt (Erklärtexte weg, neue Werte).

## Paket A – Werkzeuge

### G2 · balance.yml
- Eine geordnete Datei: `statues` (mittlere, kleine) · `sites` (Countdowns, Auslöser, Nachfüllen) · `servants` · `bosses` · `hitboxes` · `items` · `enchantments` · `loot`.
- Jede Diener-Fähigkeit hat jetzt auch `windup-ticks` (Ausholen) und `recover-ticks` (Nachlauf). Bei den Bossen sind die bisher festen Ausholzeiten einstellbar (`pillar-warn-ticks`, `gaze-windup-ticks`, `eyes-windup-ticks`, `tongue-windup-ticks`, `trail-windup-ticks`, `charge-windup-ticks`, `charge-lock-ticks`, `geyser-warn-ticks`, `chain-warn-ticks`, `flies-hits-to-kill`).
- `/fr reload` lädt neu, `/fr get <pfad>` zeigt Werte (auch ganze Abschnitte), `/fr set <pfad> <wert>` ändert, speichert und lädt neu. Tab vervollständigt die Pfade.
- Statuen, Orte, Gegenstände und Beute übernehmen neue Werte sofort. Bosse und Diener beim nächsten Erscheinen.

### G1 · Testbefehle
| Befehl | Wirkung |
|---|---|
| `/fr god [on\|off]` | Testmodus: bleibt im Überlebensmodus (wird angegriffen, zählt als Teilnehmer), nimmt aber keinen Schaden und bekommt keinen Hunger |
| `/fr test boss <ophaniel\|beelzebub>` | direkt in die Arena, Testmodus an, Kampf beginnt. Auch wenn der Boss schon besiegt ist. **Ein Sieg zählt nicht** (keine Truhe), eine Niederlage schließt **kein** Portal |
| `/fr test diener <engel\|teufel> <0-2>` · `/fr test statue <engel\|teufel> <0-2>` | Diener bzw. Statue vor dir, Testmodus an |
| `/fr boss info` | Leben, Phase, laufender Angriff, alle Angriffe, Position, Körpermaße |
| `/fr boss hp <leben>` | Leben des Bosses setzen |
| `/fr diener hp <leben>` | Leben des nächsten Dieners setzen |
| `/fr hitbox [sekunden\|off\|info]` | Trefferboxen als Partikelrahmen: weiß = Körper, gelb = Figur, rot = Boss. `info` zeigt die Maße der nächsten Figur |
| wie bisher | `/fr boss attack <angriff>`, `/fr boss phase <1-3>`, `/fr boss wave`, `/fr diener ability`, `/fr summon …`, `/fr health <n>` |

### G5 · Trefferboxen
- Der Körper bleibt ein unsichtbarer Zombie (bzw. Ghast) mit fester Form. **Mittlere Statuen bleiben bei 0,6 × 1,95**, sonst passen sie nicht mehr durch Türen und Kellergänge.
- **Neu: Figurbox für Nahkampf.** Wer die sichtbare Figur trifft (Flügel, Kopf, Hörner), aber am Körper vorbeischlägt, trifft trotzdem – mit Aufladung, Verzauberungen und allen Statuen-Regeln. Pfeile treffen weiterhin den Körper.
- Körper vergrößert, wo es geht: kleine Statuen 0,85 (≈ 1,66 hoch), Diener 1,1 (≈ 2,15 hoch), Ophaniel 1,1 (4,4-Würfel statt 3,2), Beelzebub Faktor 1,5 (≈ 3,9 hoch statt 3,4). Alles in `hitboxes` einstellbar.

## Paket B – schnelle Fixes

| ID | Änderung |
|---|---|
| S2 | Biome für alle drei Orte: Wälder, Taiga, Zerklüfteter Wald, Blasser Garten, Wiese (Dschungel und Ebene raus) |
| S3 | Abstand zu Meer, Fluss, Strand, Sumpf: Kirche 24, Friedhof/Altar 16 Blöcke (vorher 12/8), geprüft auf drei Höhen. Tore nur noch auf trockenem Land (48 Blöcke Umkreis) |
| G3 | Kein tägliches Nachfüllen von Kirchen und Friedhöfen (`sites.daily-refill: false`). Getötete Statuen kommen weiterhin nach einem Tag zurück (`sites.statue-respawn-days`). Altäre wie bisher |
| G4 | Keine Erklärtexte (Lore) mehr an allen Gegenständen. Trophäen zeigen ihre Ladungen als Haltbarkeitsbalken |
| L1 | Höchstens **eine Karte pro Ort**, egal welche (Kirche, Altar, Tor) |
| M1 | Kleine Statuen: nach einer Berührung **3 s** Pause für denselben Spieler, gemeinsam für alle kleinen Statuen |
| M2 | Kirche: Auslöser nur auf der untersten Ebene (**1–3 Blöcke** über dem Boden statt 1–8), Countdown **2 min** |
| M3 | Friedhof: Countdown **30 s** (Altar bleibt 60 s) |
| M4 | Wurftrank des Zerfalls auf eine ruhende Statue: **sofort wach**, kein Countdown. Der Werfer wird gejagt |
| I1 | Stumpfes Schwert: feindliche Mobs **200 %**, friedliche **50 %** (vorher +50 % bzw. gar nicht) |
| I2 | Schwert und Axt nur noch mit einer Trophäe reparierbar, nicht mit Eisen oder einer zweiten Waffe |
| I3 | Trophäe droppt mit **30 %** statt 85 % |
| I4 | Feuerschweif des Schwerts des Beelzebub aus **echtem Feuer** wie angezündeter Boden. Breitet sich nicht aus, verbrennt nichts, verletzt den Träger nicht, erlischt nach 3 s |

## Zusätzlich aus P1

| ID | Änderung |
|---|---|
| M5 | Verwundbare Statue unter Beschuss: nach je **2 Herzen** Schaden Teleport an eine zufällige Stelle im **7-Block-Umkreis** um den Angreifer |

---

# 0.12.0-b – Paket C: Strukturen (S1, S4, S5, S6, S7)

Stand 22.10.2026 · Vorschaubilder: `docs/gelaende_vorschau.png`, `docs/altaere_vorschau.png`, `docs/seiteneingang_vorschau.png`, `docs/himmelsinsel_vorschau.png`

## Beim Update beachten

- **Orte entstehen jetzt durch das Plugin.** Der Weltgenerator legt nur noch fest, *ungefähr wo* eine Kirche, ein Friedhof oder ein Altar hinkommt. Gebaut wird erst, wenn ein Spieler in der Nähe ist (192 Blöcke), dann sucht das Plugin den besten Platz. In der Konsole steht „Neuer Ort: …“ oder der Grund, warum dort nichts entsteht. `/fr plan` zeigt alle Pläne in der Nähe.
- Gilt nur für **neu erkundete** Gebiete. Bestehende Orte bleiben, wie sie sind. `/fr site terrain` bettet einen bestehenden Ort nachträglich mit dem neuen Verfahren ein.
- **Altäre (S6)** und der **Seiteneingang (S5)** werden auch an bestehenden Orten nachgerüstet, sobald man in die Nähe kommt. Gesetzt wird nur in Luft und Pflanzen.
- **Himmelstor:** Ein schon gebautes Himmelstor wird beim ersten Start zur **schwebenden Insel, 45 Blöcke nördlich** des alten Tempels. Statuen auf den Sockeln und „offen“ bleiben erhalten, der alte Tempel bleibt als Ruine. Das Höllentor ändert sich nicht.
- Zurück zum alten Verhalten: `structures.plugin-placement: false` in der config.yml.

## S1 – Gelände-Einbindung

- **Platzsuche:** Um den Vorschlag des Weltgenerators werden Kandidaten im Raster geprüft (Kirche 20, Friedhof 16, Altar 12 Blöcke Umkreis, Schritt 4), jeweils in allen vier Drehungen. Bei der Kirche zählt der angebaute Friedhof mit. Bewertet werden die nötige Erdbewegung und die Höhenspanne. Ausgeschlossen sind Wasser im oder am Ort, Bauwerke, andere Orte (8 Blöcke Abstand) und zu steile Flächen (Kirche 10, Friedhof 8, Altar 6 Blöcke Spanne).
- **Bodenhöhe:** Kirche und Friedhof sitzen auf dem Median der Fläche, der **Altar etwas tiefer** (30 %-Wert), er sinkt also leicht ins Gelände.
- **Gelände:** Im Umkreis wird das Gelände **weich** an die Bodenhöhe angeglichen. Der Übergang ist umso breiter, je größer der Höhenunterschied (Kirche 5–20, Friedhof 4–14, Altar 3–10 Blöcke). Die Ecken sind rund, der Rand ist leicht verrauscht. Zwischen zwei Nachbarsäulen liegt höchstens etwa 1 Block Unterschied.
- **Oberfläche wie vorher:** Gras, Podsol, Moos, Grobe Erde, Sand usw. bleiben je nach Stelle erhalten. Darunter Erde, tiefer Stein, oben etwas Gras, auf Schnee wieder Schnee. Bauwerke werden nie angefasst.
- Unter der Kirche liegt kein freistehender Steinblock mehr am Hang. Das Gelände läuft bis an die Mauern heran.
- Friedhof und Altar nutzen nicht mehr das Gelände-Glätten des Weltgenerators. Das hätte sonst an der ursprünglichen Stelle eine künstliche Delle hinterlassen.
- Monster spawnen weiterhin nicht in der Kirche. Entdeckerkarten zeigen auf den tatsächlich gebauten Ort.

## S4 – Bäume

- Das Plugin setzt die Vorlage selbst, Block für Block. **Luft in der Vorlage löscht keine Bäume mehr.** Nur Mauerwerk ersetzt, was im Weg ist.
- **Keine halben Bäume:** Wird ein Stamm von Mauerwerk durchschnitten oder steht er auf abgetragenem Boden, verschwindet der **ganze Baum**, mitsamt Bienennest, Kakao und Lianen. Ein Stamm, der beim Auffüllen im Boden verschwindet, bleibt stehen (der Baum wächst dann aus dem neuen Boden).
- **Kein schwebendes Laub:** Laub ohne Stamm in Reichweite (wie in Minecraft: 6 Blöcke) wird entfernt, mit Lianen und hängendem Moos darunter und Schnee darauf.
- In der Kirche selbst (über den Kellern) bleibt kein Baum stehen, damit Schiff und Treppe frei sind. Im Friedhof und am Altar dürfen Bäume stehen bleiben, wenn sie nicht im Weg sind.

## S5 – Seiteneingang vom Friedhof in die Kirche

- Durchbruch in der Westwand der Kirche (3 breit, mit Bogen), Lücke in der Friedhofshecke, dazwischen ein Pfad aus Kies, Grober Erde und Bruchstein, daneben ein paar herausgebrochene Steine.
- Gilt für neue Kirchen und wird an bestehenden Kirchen mit Friedhof nachgerüstet.

## S6 – Statuenplätze als kleine Altäre

- **Kirchenkeller:** Ringsum Stufen hinauf zum Podest, an den Ecken Platten, dahinter ein Aufsatz mit Pfeilern, davor ein Läufer.
- **Friedhof:** Bodenmuster unter dem Sockel, Rand aus Platten, vorne offen. Dazu Eckpfosten mit Kerzen, ein Aufsatz und ein Läufer.
- **Engel** hell (Kalzit, Diorit, gemeißelter Quarz, weiße Kerzen, weißer Teppich), **Teufel** dunkel (polierter Schwarzstein, Witherskelettschädel, rote Kerzen, roter Teppich).
- Sockel und Countdown-Kerzen bleiben, wo sie sind. Gesetzt wird nur in Luft und Pflanzen.
- `/fr site decor` setzt Altäre und Seiteneingang am nächsten Ort erneut.

## S7 – Himmelstor als schwebende Insel

- Kein unterirdischer Tempel mehr. Eine kleine **schwebende Insel** (etwa 25 × 33 Blöcke) mit Wiese, Blumen und Azaleen. Darunter hängt ein spitz zulaufender Fels aus Stein, Kalzit und Diorit mit Wurzeln, Tropfstein und Sporenblüten.
- Die Insel schwebt so hoch, dass auch ihre Spitze frei über den Baumkronen hängt (mindestens 18 Blöcke über dem Boden).
- Ein Sandsteinweg führt zum frei stehenden **Spitzbogen-Portal** mit Strebepfeilern und Laternen. Die drei Sockel liegen wie bisher (Mitte auf einem runden Podest, außen mit Kerzen).
- Eine **schwebende Treppe** (3 breit, Geländer, alle 5 Stufen Laternen) führt nach Süden hinunter zum Boden. Bäume im Weg werden ganz entfernt.
- Portal, Statuen, Öffnen und Schließen funktionieren wie bisher. Auf der Insel spawnen keine Monster.

## Neue Befehle

| Befehl | Wirkung |
|---|---|
| `/fr plan` | Pläne des Weltgenerators in der Nähe: wartet, wird gebaut, gebaut (Bodenhöhe, Spanne) oder abgelehnt (Grund), dazu der laufende Bauauftrag |
| `/fr plan <church\|graveyard\|shrine>` | hier einen Plan anlegen wie der Weltgenerator: Das Plugin sucht im Umkreis den besten Platz und baut |
| `/fr site terrain` | bestehenden Ort mit dem neuen Verfahren einbetten (Gelände, Bäume) |
| `/fr site decor` | Altäre und Seiteneingang am nächsten Ort erneut setzen |
| `/fr graveyard <0-4>` | baut jetzt ebenfalls mit Geländeanpassung und Baumregel |

## Neue Einstellungen (config.yml → structures)

`plugin-placement`, `player-range` und je Ort (`church`, `graveyard`, `shrine`): `search-radius`, `max-height-range`, `terrain-margin-min`, `terrain-margin-max`.

---

# 0.12.0-c – Fehlerbehebung: Welt lädt nicht fertig

Stand 22.10.2026

**Fehler in 0.12.0-b:** Für jeden Ort, den der Weltgenerator vorschlug, ließ der Planer sofort die ganze Umgebung erzeugen (bei einer Kirche rund 200 Chunks). Jeder neu erzeugte Chunk brachte weitere Vorschläge mit. Der Chunk-Generator war damit ausgelastet. Die Chunks um die Spieler luden nicht fertig, und `/locate` hing, bis der Server nach 10 s einen Thread-Dump schrieb. Dazu kam: Ein Chunk-Ticket auf einen nicht geladenen Chunk lädt ihn bei Paper sofort im Hauptthread.

**Behoben:**
- Der Planer baut, sobald die Umgebung geladen ist. Meist ist sie das schon, weil ein Spieler in der Nähe ist. Fehlende Chunks lädt er langsam nach, höchstens 4 pro Sekunde und mit niedriger Priorität, und nur für den einen Plan, der einem Spieler am nächsten ist.
- Tickets gibt es nur noch auf schon geladene Chunks. Ein Bauauftrag beginnt erst, wenn seine ganze Fläche geladen ist.
- Das Laub-Aufräumen schaut nicht mehr in fehlende Chunks.
- Das Himmels- und Höllentor wird erst gebaut, wenn Insel bzw. Halle und Treppe ganz geladen sind. Die fehlenden Chunks lädt das Plugin vorher im Hintergrund.

Hinweis: `/locate structure forgotten_ruins:forgotten_shrine` kann weiterhin ein paar Sekunden dauern, wenn in der Nähe kein Wald liegt. So arbeitet `/locate` in Minecraft selbst: Es sucht weit, und Altäre gibt es nur noch in Wäldern, Taiga, Zerklüftetem Wald, Blassem Garten und Wiese.

---

# 0.12.0-d – Fehlerbehebung: /locate hält den Server an

Stand 22.10.2026

**Fehler:** `/locate structure forgotten_ruins:…` hielt den Server 10–30 s an. Das Vanilla-`/locate` sucht im Hauptthread Ring um Ring. An jeder Kandidatenstelle liest es Chunkdaten von der Platte oder berechnet die Geländehöhe neu. Bei Orten, die es nur in bestimmten Biomen gibt, dauert das lange. Außerdem zeigte es auf den ursprünglichen Vorschlag des Weltgenerators, nicht auf die Stelle, an der das Plugin gebaut hat. Entdeckerkarten aus Truhen nutzten dieselbe Suche: Das Öffnen einer Truhe konnte den Server genauso anhalten.

**Behoben – eigene Ortssuche ohne Chunks:**
- Das Plugin berechnet die möglichen Stellen aus dem Welt-Seed, mit demselben Raster wie der Weltgenerator (spacing, separation und salt aus dem Datapack, mit Ausschlusszone um Kirchen).
- Das Biom prüft es über den Biom-Generator. Dafür wird kein Chunk geladen.
- Abgleich mit dem Planer: **Gebaut** → genaue Stelle mit Höhe. **Verworfen** → übersprungen. **Noch nicht erzeugt** → voraussichtliche Stelle, mit Hinweis.
- `/locate structure forgotten_ruins:ruined_chapel | forgotten_graveyard | forgotten_shrine` wird darauf umgeleitet. Die Antwort kommt in Millisekunden; ein Klick auf die Koordinaten schlägt `/tp` vor. Andere Strukturen laufen wie immer über Vanilla.
- Neu: `/fr locate <church|graveyard|shrine>` (dasselbe).
- Entdeckerkarten nutzen die neue Suche.

**Weniger verworfene Orte:**
- Größerer Suchradius und mehr erlaubte Höhenspanne:

  | Ort | Suchradius | Höhenspanne |
  |---|---|---|
  | Kirche | 20 → 24 | 10 → 12 |
  | Friedhof | 16 → 24 | 8 → 10 |
  | Altar | 12 → 20 | 6 → 8 |

  Bestehende config.yml-Werte werden nur angehoben, wenn noch der alte Standard drinsteht (config-version 13).
- Die Konsole nennt jetzt den Grund für eine Ablehnung, z. B. „84 Stellen geprüft: 60× zu uneben (beste Spanne 13), 24× Wasser“.

Hinweis: Eine Stelle, die noch nicht erzeugt ist, kann beim Erkunden noch verworfen werden (zu steil, Wasser). `/locate` zeigt danach den nächsten Ort.

---

# 0.12.0-e – Fehlerbehebung: Orte werden nicht gebaut

Stand 22.10.2026

**Fehler:** Jeder Vorschlag wurde verworfen, laut Log mit „452 Stellen geprüft: 452× Gebautes“. Die Platzsuche hielt jeden festen Block, den sie nicht ausdrücklich als Boden kannte, für ein Bauwerk. Ein einziger solcher Block auf der Fläche reichte, um eine Stelle zu verwerfen. Unbekannt waren zum Beispiel ein Felsbrocken, ein Kürbis oder ein Fossil.

**Behoben:**
- Umgekehrte Regel: Als **gebaut** gilt nur noch, was eindeutig von Menschen stammt, z. B. Bretter, Ziegel, Glas, Wolle, Treppen, Stufen, Zäune, Türen, Fackeln, Laternen, Truhen, Trampelpfad, Ackerboden, Bruchstein und Arbeitsblöcke. Alles andere Feste gilt als Boden.
- Bis zu 2 gebaute Blöcke auf einer Fläche werden geduldet (z. B. ein Rest einer Ruine).
- Boden, Stämme und Laub werden zusätzlich am Blocknamen erkannt, nicht nur über die Block-Tags.
- Bei einer Ablehnung wegen Bauwerken nennt das Log jetzt die häufigsten Blöcke, z. B. „Gebautes (oak_planks, cobblestone)“.
- Pläne, die bis 0.12.0-d verworfen wurden (außer wegen Wasser), prüft das Plugin beim nächsten Start noch einmal. Die alten Fundorte in der Testwelt werden also nachgebaut, sobald man in der Nähe ist.

---

# 0.12.0-f – Bäume, Altäre an den Toren, Himmelstreppe

Stand 22.10.2026

## Bäume (S4 nachgeschärft)

- **Kirche:** Kein Baum, dessen Holz im Grundriss der Kirche steht, bleibt stehen. Das gilt vom Keller bis über das Dach. Auch der abgestorbene Baum im Bauplan der Kirche (Stamm im Schiff und sein Laub) entfällt. Der Bewuchs an den Wänden und die Balken bleiben.
- **Statuen und Altäre:** Ragt Holz oder Laub eines Baums in eine Statue oder ihren Altar, wird der ganze Baum entfernt. Der Bereich ist 3 Blöcke um jeden Sockel und bis 7 Blöcke darüber, bei kleinen Statuen 1 Block und 4 darüber.
- **Friedhof und Umgebung:** Bäume, die schon vorher dort standen, dürfen bleiben. Wird aber **irgendein Holz** eines Baums entfernt, verschwindet der ganze Baum: ersetzt durch Mauerwerk, abgetragen, zugeschüttet oder der Stumpf unter dem Boden. Zugeschüttete Stammstücke werden zu Erde, damit keine Löcher im Boden bleiben.
- **Bestehende Orte** werden einmal automatisch aufgeräumt, sobald ihre Umgebung geladen ist (Konsole: „Bäume aufgeräumt …“).

## S6 richtig: Altäre an den Dimensionstoren

- Die Altäre aus 0.12.0-b in den **Kirchenkellern** sind wieder weg. In bestehenden Kirchen werden sie einmal zurückgebaut, nur Blöcke, die genau so gesetzt wurden. Konsole: „Altäre in der Kirche zurückgebaut …“.
- Der **Friedhof** behält sein Design.
- **Himmels- und Höllentor:** Die drei Sockel bekommen dasselbe Design wie im Friedhof: Bodenmuster, ein Rand aus Platten, Eckpfosten mit Kerzen (beim Teufel hinten Witherskelettschädel) und davor ein Läufer. Vorne ist der Altar offen, beim mittleren Sockel auch hinten, weil dort der Weg zum Portal verläuft. Himmel hell (Kalzit, Diorit, weiß), Hölle dunkel (Tiefenschiefer, Schwarzstein, rot). Der Magmaring in der Hölle bleibt. Gesetzt wird nur in Luft. Nichts hängt frei in der Luft, Sockel und Portal bleiben unberührt.
- Bestehende Tore werden nachgerüstet, sobald ihr Chunk geladen wird.

## Himmelstreppe

- **Fehler:** Die Treppe begann am gewellten Südrand der Insel, wo die äußeren Spalten noch auf der Insel lagen. Das Plugin hielt die Insel für den Boden, die Treppe war „sofort unten“ und wurde nie gebaut.
- **Behoben:** Die Treppe beginnt erst, wo alle fünf Spalten (Stufen und Geländer) außerhalb der Insel liegen. Die Insel selbst zählt nie als Boden. Das Gebiet für die Treppe wird vorher bis 100 Blöcke südlich geladen.
- Ein schon gebautes Himmelstor bekommt die Treppe nachträglich (zusammen mit den Altären).

---

# 0.12.0-g – Tore: Treppe, Sockel versetzt, neue Höllenaltäre

Stand 22.10.2026 · Vorschau: `docs/hoellenaltar_vorschau.png`

## Himmelstor

- **Treppe durchgehend:** Sie beginnt wieder direkt am Ende des Inselwegs und schneidet sich in den Inselrand. In 0.12.0-f begann sie weiter südlich, dazwischen fehlte ein Stück. Die Insel zählt weiterhin nicht als Boden. Reste der alten Treppe werden entfernt.
- **Äußere Sockel seitlich versetzt:** Sie stehen jetzt bei ±7 Blöcken neben dem Weg und 7 Blöcke vor dem Portal (vorher ±4, direkt davor). Platz und Portal bleiben ganz frei, der mittlere Sockel bleibt auf dem Weg. Zwei Azaleen sind deshalb umgezogen.
- Ein bestehendes Himmelstor wird **an derselben Stelle und in derselben Höhe** neu gebaut. Die Statuen auf den Sockeln und „offen“ bleiben erhalten.

## Höllentor

- **Sockel in der Halle:** Die äußeren Sockel standen auf dem schmalen Absatz direkt vor dem Portal. Jetzt stehen sie unten in der Halle, links und rechts am Fuß der Treppe (±5 Blöcke). Der mittlere Sockel ist näher zum Eingang gerückt. Die Treppe zum Portal ist frei.
- **Neues Altar-Design, damit es sich in der dunklen Halle abhebt:**
  - **Boden:** rote Netherziegel, vergoldeter Schwarzstein an den Ecken, außen Netherziegel und in der Mitte jeder Seite ein **Schroomlicht**, das leuchtet.
  - **Stufen:** ringsum rote Netherziegelstufen.
  - **Eckpfeiler:** zwei Blöcke hoch aus roten Netherziegeln, hinten mit Witherskelettschädeln, vorne mit roten Kerzen.
  - **Läufer:** vorne offen, davor ein roter Läufer.
  - Der Magmaring um den mittleren Sockel entfällt.
- Ein bestehendes Höllentor wird an derselben Stelle neu gebaut. Die Statuen und „offen“ bleiben erhalten.
