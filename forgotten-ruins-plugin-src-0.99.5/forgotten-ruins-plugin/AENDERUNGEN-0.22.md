# Forgotten Ruins 0.22.5 – Kloster: zufälliges Labyrinth

Stand 24.10.2026 · baut auf 0.22.4 auf. Vorlage, Oberbau und Ressourcenpaket unverändert (nur der Bauplan kennt jetzt die Kammern).

## Was sich ändert

- **Jedes Kloster, das das Plugin baut, hat sein eigenes Labyrinth.** Der Startwert hängt an Welt und Ort. Nach dem Setzen der Vorlage baut das Plugin beide Ebenen innen neu auf (eine Ebene je Tick): Wände zu oder offen nach dem neuen Labyrinth, Gewölbestufen passend dazu, neue Truhen in den Sackgassen (3 je Ebene, weit weg vom Eingang), Schädel, Knochen, Kerzen, Spinnweben und Seelenlaternen neu verteilt.
- **Was gleich bleibt:** Außenwände, Ein- und Ausgänge, die Pfeiler im Raster und die **Kammern** (Beinhaus und Krypta, je 2 je Ebene). Die Kammern sollen in Schritt 3 die Statuen tragen, deshalb bleiben sie an ihrem Platz. Der Weg dorthin ändert sich aber jedes Mal.
- Truhen: Die festen Labyrinth-Truhen aus der Vorlage zählen bei einem neu gewürfelten Kloster nicht mehr, nachgefüllt werden die neuen.

## Wichtig zum Testen

`/place template` setzt nur die Vorlage, ohne Plugin. Damit kommt **immer das Labyrinth aus der Vorlage** (wie in 0.22.4). Zufällig wird es nur, wenn das Plugin den Ort baut:

- `/fr plan monastery` an einer halbwegs flachen Stelle: Das Plugin baut ein Kloster mit eigenem Labyrinth (Konsole: „Neuer Ort: Kloster …“).
- `/fr site maze neu` am gebauten Kloster: würfelt das Labyrinth neu, setzt die Truhen und befüllt sie. Nur, wenn gerade keine Jagd und kein Countdown läuft.
- `/fr site maze` zeigt den aktuellen Plan beider Ebenen, `/fr site` den Startwert.

Später bei der Generierung (Schritt 4) gilt dasselbe: Jedes natürlich entstandene Kloster bekommt sein eigenes Labyrinth.

## Technisches

- Bauplan: `maze.rooms` (Kammern je Ebene). `MazeGenerator.withRooms` öffnet die Kammern im erzeugten Labyrinth.
- `MazeCarver` baut ein festes Labyrinth jetzt um statt nur Wände herauszubrechen; Truhen stehen mittig an der Rückwand der Sackgasse.
- `Site.remaze` und der Befehl `/fr site maze neu`.

## Geprüft

- Plugin kompiliert gegen die Paper-API 26.3, alle Baupläne laden.
- 8 Startwerte mit dem Plugin-Generator erzeugt und den Umbau auf die Vorlage nachgerechnet: jedes Mal alle 392 Zellen beider Ebenen, alle 6 Truhen und Michaels Sockel vom Kellerabgang aus zu Fuß erreichbar.
- Nicht im Spiel getestet.

## Bitte prüfen

1. `/fr plan monastery`: Ist das Labyrinth anders als bei `/place`? Gewölbe und Wände sauber, keine Lücken?
2. Zwei Klöster an verschiedenen Stellen: unterschiedliche Labyrinthe?
3. `/fr site maze neu` ein paar Mal: Baut es schnell genug um, sind die alten Truhen weg und die neuen gefüllt?

---

# Forgotten Ruins 0.22.4 – Kloster, Schritt 2: der Keller neu

Stand 24.10.2026 · baut auf 0.22.3 auf. Oberbau unverändert, Ressourcenpaket unverändert.

## Platzieren (neuer Wert!)

Der Keller reicht 31 Blöcke unter den Boden, deshalb ist die Vorlage jetzt 77 statt 50 hoch. Stell dich an die **Nordwest-Ecke** auf den Boden:

```
/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~
```

Danach liegt der Klosterboden auf deiner Bodenhöhe. Unter dir sollten noch gut 35 Blöcke Platz bis zur Weltuntergrenze sein (bei normaler Oberfläche um y 64–70 kein Problem).

## Das Labyrinth ist jetzt fest gebaut

In 0.22.0 standen in der Vorlage alle Wände des Rasters, und das Plugin sollte die Gänge erst beim Bau herausbrechen. Mit `/place` lief dieser Schritt nie, deshalb waren es nur abgetrennte Kammern. Jetzt sind beide Labyrinthe **fertig in der Vorlage** und mit `/place` sofort begehbar. Das Plugin bricht nichts mehr aus (der Bauplan nennt die offenen Wände, `/fr site maze` zeigt sie).

Folge: Vorerst haben alle Klöster dasselbe Labyrinth (dafür gedreht, je nach Lage). Ob jedes Kloster wieder ein eigenes bekommt, klären wir in Schritt 4 (Generierung).

## Der Weg nach unten

| Abschnitt | Was | Maße |
|---|---|---|
| **Kellerabgang** | im NO-Eckzimmer des Erdgeschosses: Treppe 3 breit hinab nach Westen, Brüstung am Deckenloch, Antritt im Osten frei | 7 Stufen |
| **Vorkammer** | Gruft unter dem Nordflügel: zwei Pfeilerreihen, Gewölbe, 6 Sarkophage, Kerzentisch mit den Countdown-Kerzen (12 Kerzen, brennen) | 26 × 9 |
| **Ebene 1** | Labyrinth aus Stein- und Tuffziegeln, Moos, Kies. Eingang im Norden (Bogen aus der Vorkammer), Ausgang ganz im Südwesten | 14 × 14 Zellen |
| Treppe | vom Ausgang hinab nach Westen, Podest, Gang zurück zum Eingang von Ebene 2 | 7 Stufen |
| **Ebene 2** | Labyrinth aus Tiefenschiefer und Tuff, dunkler. Eingang im Westen, Ausgang im Norden | 14 × 14 Zellen |
| Treppe und Gang | vom Ausgang hinab nach Norden, Podest, Gang mit Seelenlaternen nach Süden | 6 Stufen |
| **Bosshalle** | Eingang oben auf der **Empore** (mit Brüstung), **Freitreppe** hinab, Säulen aus Quarz, Mittelgang aus Kalzit mit Goldfugen, **Michaels Sockel** (2 hoch, Gold an den Ecken) im Süden mit Blick zur Treppe, Hallentruhe dahinter, Kreuz aus Kalzit und Gold an der Südwand | 33 × 33, 11 hoch |

**Gänge:** 3 breit, 5 hoch. Oben an den Wänden sitzen umgedrehte Stufen als Gewölbe, darunter sind 4 Blöcke frei (Platz für die Statuen in Schritt 3).

**In jedem Labyrinth:**
- 2 **Kammern** (2 × 2 Zellen, 7 × 7 Blöcke) mit Mosaikboden und Hängelaterne: Ebene 1 Beinhaus (Knochen und Schädel in den Ecken), Ebene 2 Krypta (Kerzen auf Tuffsockeln). Das sind meine Vorschläge für die Statuenplätze in Schritt 3.
- **3 Truhen** in Sackgassen weit weg vom Eingang (Beute `forgotten_monastery_maze`), je mit einer Kerze darauf.
- Die übrigen Sackgassen: Schädel, Knochen oder erloschene Kerzen, Spinnweben in den oberen Ecken.
- Rundwege (etwa jede zwölfte Zelle eine zusätzliche Öffnung), damit man ausweichen kann.
- Wenige Seelenlaternen, Spinnweben nur oben im Gewölbe (man läuft nicht hinein).

Vorschau: `docs/kloster_keller.png` (alle drei Ebenen von oben, orange = Truhen), `docs/kloster_keller_schnitt.png` (Schnitt Nord–Süd durch die Halle).

## Plugin

- Bauplan: `maze` mit `baked` (offene Wände je Ebene), `maze_area` (Bann-Bereich: Vorkammer, beide Ebenen, Treppen), `boss` (Michaels Sockel), `hall`, Kerzen der Vorkammer und die 7 Kellertruhen in `chests` (werden wie die anderen nachgefüllt).
- `MazeCarver` bricht bei `baked` nichts aus, `MazeGenerator.fromBits` liest das Labyrinth aus dem Bauplan. `/fr site maze` und `/fr site info` funktionieren damit auch für das feste Labyrinth.
- Statuen-Sockel bleiben leer (Schritt 3).

## Geprüft

- **Laufwege** (Flutfüllung für einen Spieler, 2 hoch, Stufen 1 hoch): vom Flur vor dem Eckzimmer sind die Vorkammer, **alle 196 Zellen beider Ebenen**, alle 7 Kellertruhen, die Empore, der Hallenboden und Michaels Sockel erreichbar.
- **Reihenfolge erzwungen:** Mauert man den Ausgang von Ebene 1 testweise zu, ist keine Zelle von Ebene 2 und nicht die Halle erreichbar. Es gibt keine Abkürzung.
- **Dicht:** Der Kellerluftraum hat nur eine Öffnung nach oben (das Deckenloch über der Treppe) und keine Lücke zum Gelände ringsum.
- Bauplan stimmt mit der Vorlage überein (alle Wände beider Ebenen verglichen). Alle 13 Baupläne laden mit dem Plugin-Code.
- Plugin kompiliert gegen die Paper-API 26.3. Nicht im Spiel getestet.

## Bitte prüfen

1. Mit `/place … ~ ~-32 ~` platzieren: Sitzt der Boden des Klosters auf Bodenhöhe?
2. Kellerabgang im NO-Eckzimmer: Treppe gut zu finden und zu gehen?
3. Vorkammer und beide Labyrinthe: Sieht es nach Labyrinth aus, sind die Gänge breit und hoch genug? Zu leicht oder zu schwer?
4. Truhen in den Sackgassen und Hallentruhe öffnen (Beute kommt aus den Beutetabellen).
5. Bosshalle: Empore, Freitreppe, Sockel. Passt die Größe für Michael (3–4 Blöcke)?
6. Hinweis: Mit `/place` entsteht kein Ort, das Plugin hält deshalb keine Monster fern. Im dunklen Keller können Zombies oder Skelette spawnen. Zum Ansehen am besten `/difficulty peaceful`.

---

# Forgotten Ruins 0.22.3 – Kloster, Schritt 1: Nachbesserung nach deinem Rundgang

Stand 24.10.2026 · Platzieren wie in 0.22.2 (`/place template forgotten_ruins:forgotten_monastery ~ ~-5 ~`).

| Bild | Problem | Behoben |
|---|---|---|
| 1 | Fenster vor einer Mauer | Jedes Fenster, hinter dem eine Mauer oder ein Möbelstück steht, wird zugemauert (Westbau, Sakristei, Wirtschaftsflügel, Zwischenwände) |
| 2 | Altar zu schlicht | Neuer barocker **Hochaltar** frei vor der Apsis: drei Stufen, Altartisch mit goldener Front, Tabernakel mit Kerzen, Retabel mit zwei Säulenpaaren, Altarbild (blauer Himmel, goldenes Kreuz, Goldrahmen), Gebälk, gesprengter Giebel, **Strahlenkranz** aus Gold und Endstäben, Leuchter, Blumen. Seitenaltäre an den Außenmauern |
| 3/4 | Kanzel misslungen | Neue **Kanzel am Pfeiler** nach deinem Foto: Steinfuß, Kragsteine, Korb aus Dunkeleiche mit Gold, Brüstung, Treppe mit Geländer (begehbar), Rückwand, **Schalldeckel** mit goldener Spitze. Die Bänke daneben sind weg |
| 5/9 | Schwebende Gauben, Strohlager, Kerzen | Der Einsturz im Ostflügel kommt jetzt ganz zum Schluss und räumt alles darüber ab (Dach, Gauben, Kamin, Dachboden, Zwischenwände oben). Dazu werden Einrichtungsteile ohne Boden darunter überall entfernt |
| 6/7 | Offener Dachraum, Lücke im Dach | Wirtschaftsflügel und Kirche haben eine **Decke** (Kirche: Flachdecke mit Stuckrippen, Goldrosetten und himmelblauen Feldern). Die Lücken kamen von den Dachüberständen der Anbauten, die Blöcke aus der Nachbarmauer ersetzt haben. Dächer überschreiben jetzt keine Mauern mehr |
| 8 | Treppe beginnt/endet an der Wand | Beide Haupttreppen sind jetzt **L-förmig mit Podest**: Antritt mit freiem Platz davor, Austritt mit 2 Feldern bis zur Wand, Geländer ums Deckenloch. Sakristei-Treppe ebenso, Kellerabgang ohne Sperre am Antritt |
| 10 | Lesepulte falsch herum | Die Pulte im Scriptorium schauen jetzt zur Sitzbank |

**Verwilderte Ecke:** Die ganze Südostecke (eingestürzter Ostflügel, Südostflügel, Ecke des Innenhofs und Garten davor) ist überwuchert: dichte Büsche bis 3 Blöcke hoch, auch in den Räumen, Moos statt Boden, Farn, Azaleen, viele Ranken an allen Wänden, Laub auf den Ziegeln. Zum Rand hin läuft es weich aus.

**Mehr Verfall überall:**
- **Spinnweben:** etwa achtmal so viele, vor allem in Ecken und unter Decken.
- **Böden und Wände:** Löcher in den Holzböden oben (die Flure bleiben begehbar), kaputte Steinböden unten (Erde, Kies, Moos), Durchbrüche in Zwischenwänden mit Schutt davor, Löcher in den Außenmauern.
- **Dach:** weniger Dachlöcher als vorher, dafür der große Einsturz.

Geprüft: Laufwege erneut nachgerechnet, alle Räume beider Geschosse, die Kirche samt Altarpodest, beide Höfe, Wirtschaftsflügel, Schatzkammer und Kellertür sind erreichbar. Plugin kompiliert. Nicht im Spiel getestet.

---

# Forgotten Ruins 0.22.2 – Kloster, Schritt 1: der Oberbau neu

Stand 24.10.2026 · nach deinem Test von 0.22.1. Phase 3 läuft jetzt in vier Schritten: **1. Oberbau** (diese Version) · 2. Keller · 3. Statuen (2 oben, 3 unten) · 4. Generierung.

## Kloster entsteht vorerst nicht von selbst

- Das Strukturraster ist entfernt: Bis Schritt 4 spawnt kein Kloster in der Welt.
- Kirchentruhen geben deshalb vorerst **keine Klosterkarte**, und die **Torkarte (10 %) liegt wieder in der Kirche** wie vor 0.22.
- Zum Ansehen selbst platzieren. Stell dich dafür an die **Nordwest-Ecke** der Stelle; das Kloster wächst nach Osten und Süden:

  ```
  /place template forgotten_ruins:forgotten_monastery ~ ~-5 ~
  ```

  `~-5`, weil unter dem Erdgeschoss 4 Schichten Fundament liegen. Danach steht der Boden des Klosters auf deiner Bodenhöhe. Platzbedarf etwa 110 × 112 Blöcke, 50 hoch.

## Der neue Oberbau (nach Kloster Seeon)

Größer (rund 100 × 100 statt 61 × 49), hell verputzt mit Sandstein-Ecken und -Gesimsen, orange-rote Walmdächer mit Gauben und Kaminen.

- **Konventbau 67 × 67** mit vier zweigeschossigen Flügeln um den **Garten-Innenhof**: vier Rasenbeete mit Buchshecken und Blumen, Kieswege, runder Brunnen in der Mitte (mit Wasser). Innen läuft auf beiden Geschossen ein **Flurring** um den Hof, die Zimmer liegen außen.
  - **Erdgeschoss:** Parlatorium, Kapitelsaal, Vorraum zur Schatzkammer (Nord) · Küche, Refektorium mit zwei Tafeln, Backstube (Süd) · Cellarium, Pforte, Gästesaal (West) · Infirmarie, Apotheke, Wärmestube (Ost) · Hauskapelle in der SW-Ecke.
  - **Obergeschoss:** Bibliothek und Scriptorium mit 14 Pulten (Nord) · Abtswohnung und Zellen (Süd) · 8 Gästezimmer (West) · 8 Mönchszellen (Ost). Treppen in der NW- und SO-Ecke.
  - **Kellerabgang** in der NO-Ecke: endet bis Schritt 2 an einer verschlossenen Eisentür.
- **Klosterkirche** (49 × 21, 18 hoch) mit **zwei Zwiebeltürmen** aus Kupfer (Uhr, Glocke im Nordturm), Vorhalle dazwischen, Pfeilern und Stuck aus Quarz, bunten Fenstern, Bankreihen, rotem Läufer, Kanzel, Orgelempore, zwei Seitenaltären und einem barocken **Hochaltar mit Gold** in der Apsis.
- **Kleiner Kreuzgang** mit grauen Dächern zwischen Kirche und Konvent, im Garten ein paar Grabkreuze.
- **Sakristeiflügel** (Sakristei, oben Schatzkammer) verbindet Kirche und Konvent, der **Westbau** mit Durchgang führt von außen in den kleinen Kreuzgang.
- **Wirtschaftsflügel** mit Stall, Brauerei, Backofen und Schmiede, dahinter ein **Gemüsegarten**.
- **Verfall:** Löcher in den Dächern, im Ostflügel ist ein Stück Dach samt Obergeschoss eingestürzt, abgeplatzter Putz, Efeu, Moos, Spinnweben.
- 9 Truhen (Sakristei, Schatzkammer, Cellarium, Küche, Bibliothek, Abtswohnung, Infirmarie, Gästesaal, Schmiede).

Vorschau: `docs/kloster_vorschau.png`, `docs/kloster_innen.png`, `docs/kloster_grundrisse.png`.

## Geprüft

Laufwege nachgerechnet (Flutfüllung für einen Spieler vom Weg vor der Kirche): alle Räume beider Geschosse, Kirche, Altar, beide Höfe, Wirtschaftsflügel, Schatzkammer und die Eisentür am Kellerabgang sind erreichbar. Keine schwebenden Blöcke. Plugin kompiliert. Nicht im Spiel getestet.

---

# Forgotten Ruins 0.22.1 – Nachbesserung

Stand 24.10.2026 · nach deinem ersten Start von 0.22.0

- **Absturz beim Start behoben:** 0.22.0 startete nicht (`NullPointerException` in `Layout`). Der Bauplan des Altars hat schon einen Abschnitt `trigger` (Auslöse-Radius), und der neue Code hielt ihn für den Labyrinth-Bereich des Klosters. Der Kloster-Bereich heißt jetzt `maze_area`. Alle 13 Baupläne laden wieder fehlerfrei.
- Sonst unverändert. Ressourcenpaket wie 0.22.0.

---

# Forgotten Ruins 0.22.0 – Änderungen

Paper 26.3 · Stand 24.10.2026 · baut auf **0.21.1** auf
Umgesetzt: **Roadmap „Vision“, Phase 3, Teil 1 – der Bau des Klosters** (KO1–KO5), dazu der Raum für KO6 und der erste Teil von KL5. Michael (MB1–MB4) und das 7er-Tor (TO1–TO3) folgen in den nächsten Versionen.

Vorschau: `docs/kloster_vorschau.png` (außen) und `docs/kloster_grundrisse.png` (Erdgeschoss, Obergeschoss, beide Labyrinth-Ebenen, Bosshalle).

## Beim Update beachten

- **Neue Welt** wie immer, keine Migration.
- `balance.yml`: neuer Abschnitt `sites.monastery` und zwei neue Obergrenzen unter `loot.caps`. Fehlen sie in deiner Datei, gelten die Standardwerte.
- `config.yml`: neuer Abschnitt `structures.monastery` (Platzsuche). Fehlt er, gelten die Standardwerte.
- **Ressourcenpaket:** nur ein neuer Text (Name der Klosterkarte). Er hat einen deutschen Rückfalltext, das alte Paket geht also weiter. Bei `mode: url` für den englischen Text die neue Zip hochladen.

## KO4 · Wo stehen Klöster?

- **Selten:** Rasterabstand 56 Chunks (rund 900 Blöcke), mindestens 24 Chunks, nie näher als 6 Chunks an einem Kirchen-Rasterpunkt.
- **Biome:** alle Wälder und Taigas, Zerklüfteter Wald, Blasser Garten, Wiese, Ebene und Sonnenblumenebene. Nicht am Wasser (gleicher Abstand wie die Kirche).
- **Platzsuche wie bei der Kirche:** Das Plugin sucht im Umkreis von 32 Blöcken die flachste trockene Stelle (Höhenspanne höchstens 14), gleicht das Gelände weich an (Übergang 6–24 Blöcke) und räumt Bäume auf. Werte in `config.yml` unter `structures.monastery`.
- **Finden:** Jede Kirche hat zu 50 % eine **Karte zum vergessenen Kloster** in einer ihrer Truhen (Kartenkette, siehe KL5). Dazu `/fr locate monastery`, `/locate structure forgotten_ruins:forgotten_monastery` und `/fr give map monastery`.
- **Schnell zum Testen:** `/fr plan monastery` an einer halbwegs flachen Stelle. Die Konsole meldet „Neuer Ort: Kloster …“ oder den Grund, warum nicht.

## KO1 · Die Anlage (61 × 49 Blöcke)

Das Luftbild aus der Roadmap hatte ich in dieser Sitzung nicht. Gebaut ist deshalb der klassische Plan eines Benediktinerklosters: Die Kirche liegt im Norden, die Klausur südlich daran. Bitte mit deinem Bild vergleichen, die Aufteilung lässt sich leicht ändern.

- **Klosterkirche = Gebetssaal über beide Ebenen:** Hallenkirche ohne Zwischendecke, Mauern 15 Blöcke hoch, zwei Pfeilerreihen mit Spitzbögen, Lanzettfenster (teils zerbrochen), Bankreihen, Chorgestühl, Altar mit Pult in einer halbrunden Apsis. Im Dach klafft ein Loch, darunter liegt Schutt.
- **Westturm** mit Portal, Glockenstuhl samt **Glocke** und Pyramidendach. Während einer Jagd läutet um Mitternacht die Glocke, wie bei der Kirche.
- **Drei Flügel mit je zwei Geschossen** um den Kreuzgang. Die Kirche bildet den Nordflügel.
  - **West:** Pforte (Eingang von außen), Cellarium mit Fässern. Oben die Bibliothek.
  - **Ost:** Kapitelsaal mit Steinbänken und Pult (dreiteiliger Eingang vom Kreuzgang). Oben das Dormitorium mit Strohlagern. Es gibt **keine Betten**, sonst würde die Bett-Regel greifen.
  - **Süd:** Küche mit Herd und Schornstein, Refektorium mit langer Tafel und Lesekanzel, Wärmestube. Oben Bibliothek und **Scriptorium** mit zwei Reihen Schreibpulten (KO6, siehe unten).
  - Treppen ins Obergeschoss in West- und Ostflügel. Die Südostecke ist eingestürzt (Obergeschoss und Dach fehlen, Schutt).
- **Kreuzgang:** 3 Blöcke breit, Arkaden mit Säulen und Bögen, Pultdächer. In der Mitte jeder Seite ein Durchgang in den **Innenhof** mit Kreuzweg aus Kies, trockenem Brunnen, Rosen und Flieder.
- **Treppenhaus** an der Ostseite: von dort geht es hinunter in den Keller.
- Verfall wie bei der Kirche: Löcher in Dächern und Decken, Spinnweben, Moos, Ranken. Garten mit Büschen ringsum.

## KO2 · Der Keller (3 Ebenen)

| Ebene | Was | Höhe |
|---|---|---|
| 1 | **Labyrinth**, 12 × 12 Zellen. Eingang im Südosten (Vorkammer mit den Countdown-Kerzen), Ausgang im Nordwesten | Gänge 2 breit, 4 hoch |
| 2 | **Labyrinth**, Eingang im Westen, Ausgang im Südosten | ebenso |
| 3 | **Bosshalle** (27 × 27): Säulenreihen, Mittelgang aus Kalzit, Empore mit Freitreppe, im Westen der **große Sockel für Michael**, dahinter die beste Truhe des Klosters | 11 Blöcke Luft |

Die Wege sind vorgegeben: Wer in die Halle will, muss durch **beide** Labyrinthe.

## KO3 · Das Labyrinth

- **Jedes Kloster hat sein eigenes Labyrinth.** In der Vorlage stehen alle Wände des Rasters, das Plugin bricht beim Bau die Gänge heraus. Der Startwert hängt an Welt und Ort.
- Erzeugt mit einer Tiefensuche (lange, verwinkelte Gänge, jede Zelle erreichbar), dazu rund 8 % zusätzlich geöffnete Wände. So gibt es **Rundwege**: Man kann einer Statue ausweichen, sie kann einem aber auch den Weg abschneiden.
- Plätze der Statuen sind **Kreuzungen** (alle vier Seiten offen).
- **Truhen in Sackgassen:** 3 je Ebene, eher weit weg vom Eingang, nie direkt nebeneinander. Die übrigen Sackgassen haben manchmal Schädel, Knochen oder erloschene Kerzen. Unter der Decke hängen Spinnweben.
- **Bann:** Wer im Labyrinth steht (auch in Vorkammer und Treppenschacht), hat **Abbaulähmung III**. So gräbt man sich nicht einfach durch die Wände. Einstellbar: `sites.monastery.maze-mining-fatigue` (0 = aus).
- `/fr site maze` zeigt den Plan beider Ebenen des nächsten Klosters im Chat: Truhen, Statuen, Ein- und Ausgänge (Plan im Bauplan ausgerichtet, die Drehung steht darunter).

## KO5 · Statuen V3–V5 und Katz und Maus

- **5 Statuen im Labyrinth:** 2 auf Ebene 1, 3 auf Ebene 2. Es sind Engel V3–V5 (Raphael, Gabriel, Camael), zufällig je Sockel (`sites.figures.monastery`).
- **Countdown:** Betritt jemand das Labyrinth (oder die Vorkammer), grollt es, und in der Vorkammer gehen nach und nach die Kerzen aus. Standard 60 s (`sites.monastery.countdown-seconds`).
- **Katz und Maus:** Nach dem Countdown erwacht eine Statue erst, wenn ein Spieler **ihre Ebene** betritt, und jagt den nächsten. Sie bewegt sich wie immer nur, wenn niemand hinsieht.
- **Leine:** Verlässt das Ziel die Ebene der Statue (andere Ebene, hinauf ins Kloster) länger als 15 s, lässt sie ab und schleicht ungesehen zurück auf ihren Sockel (`sites.monastery.leash-seconds`). Wer auf Ebene 2 flieht, hat dort die nächsten Statuen am Hals.
- **Kein Überfall aus dem Nichts:** Muss eine Labyrinth-Statue teleportieren (weit weg oder festgefahren), taucht sie 6–12 Blöcke entfernt ungesehen hinter einer Ecke auf, statt direkt neben dem Ziel. In Wut (unter 30 % Leben) springt sie wie gewohnt 5–8 Blöcke ums Ziel.
- Ist niemand mehr im Labyrinth und jagt keine Statue mehr, ruht das Kloster wieder, die Kerzen brennen.
- Sonst wie bei der Kirche: getötete Statuen kommen nach einem Tag wieder, Bett-Regel, Zerfallstrank weckt sofort, keine fremden Monster in der Anlage.
- **4 Putten** (kleine Statuen) stehen in der Kirche am Chorbogen und an zwei Ecken des Innenhofs.

## Beute

| Truhen | Wo | Inhalt |
|---|---|---|
| `forgotten_monastery` (5) | Sakristei, Cellarium, Küche, Scriptorium, Dormitorium | Vorräte, Papier, Tinte, Federn, Bücher, etwas Gold, Erfahrungsfläschchen. Zusammen höchstens 1 goldener Apfel und 2 Diamanten |
| `forgotten_monastery_maze` (6) | Sackgassen im Labyrinth | Gold, Eisen, Smaragde, Diamanten, Erfahrung, selten Rüstung oder Diamantspitzhacke. Zusammen höchstens 2 Äpfel und 4 Diamanten |
| `forgotten_monastery_treasure` (1) | Bosshalle hinter Michaels Sockel | wie die gute Kirchentruhe, dazu Erfahrung, selten Netheritplatten oder ein Totem der Unsterblichkeit |

Zerfallstrank in den oberen und den Labyrinth-Truhen wie in der Kirche (20 %, höchstens 2 je Ort), Heilige Glocke 5 % in der Hallentruhe, Bücher mit Schutz Gabriels oder Beelzebubs Fliegen wie überall.

## KL5 (Teil 1) · Kartenkette Kirche → Kloster

- **Kirche → Kloster:** 50 % je Kirche auf eine Klosterkarte (einmal je Ort gewürfelt, wie Altar → Friedhof → Kirche). Klöster sind selten, deshalb sucht die Karte im doppelten Umkreis (2048 Blöcke).
- **Torkarte verlegt:** Die Karte zum Himmels- oder Höllentor (10 %) liegt jetzt in den **Klostertruhen** (oben und im Labyrinth) statt in der Kirche. So läuft die Kette schon richtig herum: Kirche → Kloster → Tor. Mit Michael (MB3) kommt die Torkarte dann von ihm.
- Weiter gilt: höchstens eine Karte je Ort.

## KO6 · Scriptorium (Raum fertig)

Der Schreibsaal mit 10 Pulten steht. Die Plätze sind im Bauplan vermerkt (`lecterns`). Die Kloster-Seiten kommen mit dem Codex (CO2).

## Noch nicht drin

- **Michael** (MB1–MB4): Sockel, Halle und Kerzen sind vorbereitet (`boss` und `hall` im Bauplan). Bis dahin ist die Halle leer, die Truhe dort aber schon zu holen.
- **Tore** (TO1–TO3, KL5 Teil 2).

## Technisches

- Neuer Ortstyp `MONASTERY` (`SiteType`), Struktur `forgotten_ruins:forgotten_monastery`. Bauplan und Weltgenerierung erzeugt `tools/build_monastery.py`, die Beute `tools/gen_loot.py`.
- `MazeGenerator` (reine Rechnung, ohne Welt testbar) und `MazeCarver` (bricht die Gänge als eigene Stufe im Bauauftrag heraus und setzt die Truhen). Die Truhen im Labyrinth stehen in `sites.json` (`mazeChests`) und werden wie die anderen nachgefüllt.
- `Layout` kennt jetzt `maze`, `trigger` und `boss`, `Placement` die Umkehrung Welt → Bauplan.
- Statuen mit Sockelbindung (`spawnForSite(…, homeBound)`) kehren nach der Jagd zurück.
- Build ohne Gradle-Zugang: kompiliert gegen die Quellen der Paper-API 26.3 von GitHub.

## Geprüft

- Plugin kompiliert gegen die Paper-API 26.3.
- Bauplan mit dem Plugin-Code geladen (5 Sockel auf den richtigen Zellen und Ebenen, Ein- und Ausgänge, Bereich, Bosssockel), Umrechnung Welt ↔ Bauplan für alle vier Drehungen.
- Labyrinth: 2000 Startwerte, jedes Mal alle Zellen erreichbar, im Schnitt 10–11 Sackgassen je Ebene.
- **Laufwege mit eingerechnetem Labyrinth** (Flutfüllung für einen Spieler, 6 verschiedene Labyrinthe): vom Westportal erreichbar sind Kirche, Innenhof, beide Obergeschosse, Scriptorium, Vorkammer, alle 5 Sockel, alle Labyrinth-Truhen, alle oberen Truhen, Michaels Sockel und die Hallentruhe.
- Keine schwebenden Blöcke (Prüfung auch über Kanten, wegen der Dachstufen), keine Flüssigkeiten, keine Betten in der Vorlage.

Nicht im Spiel getestet. Bitte prüfen:

1. `/fr plan monastery` auf einer flachen Wiese: Wird das Kloster gebaut, und sitzt es sauber im Gelände? Wie lange dauert der Bau (Konsole)?
2. Rundgang oben: Kirche, Turm, Kreuzgang, beide Obergeschosse, Treppen. Gefällt die Aufteilung, oder soll sie näher an dein Luftbild?
3. Im Überlebensmodus ins Treppenhaus und in die Vorkammer: Grollen, Kerzen gehen aus, nach 60 s (oder `/fr site skip`) erwachen die Statuen von Ebene 1, wenn du dort bist.
4. Auf Ebene 2 fliehen: Lässt die Statue von Ebene 1 nach etwa 15 s ab und kehrt zurück? Erwachen die Statuen von Ebene 2?
5. `/fr site maze`: Stimmen Truhen und Statuen mit dem Labyrinth überein? Ist das Labyrinth zu leicht oder zu schwer (Wert `sites.monastery.maze-loops`)?
6. Kommen die Statuen mit ihren Modellen gut durch die 2 breiten, 4 hohen Gänge?
7. Kirchentruhen öffnen (`/fr site refill` an einer Kirche): taucht die Klosterkarte auf?
