# Forgotten Ruins – Paper-Plugin

**Paper 26.3** · Version 0.50.1 (baut auf 0.10.0-phase6.7b auf, 0.11.0 verworfen; Änderungen je Version in `AENDERUNGEN-0.1x.md`)

Die Mod wird zum Plugin: Niemand muss etwas installieren, der Server verschickt ein Pflicht-Ressourcenpaket.
Dieser Stand ist **Phase 5** mit den Anpassungen aus 0.9.1 und den ersten Teilen von **Phase 6** (6.0: die Dimensionen, 6.1: die Tore, 6.2/6.2b: Kathedralen und Landschaft, 6.3: die Diener, 6.4: das Kampfsystem, 6.5: Ophaniel, 6.6: Beelzebub, 6.7: die Belohnungen). Die ganze Phase 6 steht in `PHASE6.md`.

## Neu in 0.50.1: Kolosseum, Anpassungen

Lavaloch mit drei Stufen zum Hinaussteigen (See weiter 17 × 11), die Höllenlandschaft reicht bis an die Mauer, der Statuenweg am Haupttor verjüngt sich weich auf den Weg zur Ankunft, und die Wege im Osten und Westen laufen schmaler werdend in die Hölle und enden in einem runden Platz. Einzelheiten in `AENDERUNGEN-0.50.1.md`.

## Neu in 0.50.0: Operation „SATANs Hell“, Paket 1B – das Kolosseum

In der Mitte der Hölle steht statt Kathedrale und Garten das **Kolosseum**: Arena oval 81 × 51, drei Ränge und Säulengalerie, Fassade mit 60 Arkaden, begehbarer Arkadengang, drei Tore mit Statuenwegen (18 Teufelsstatuen), **Lavaloch** in der Mitte und der **Thron Satans** an der Nordseite. Der Kampf läuft bis Paket 1E nach den alten Regeln am neuen Ort. **Neues Ressourcenpaket**, neue Welt. Einzelheiten in `AENDERUNGEN-0.50.0.md`.

## Neu in 0.49.0: Operation „SATANs Hell“, Paket 1A – Satan und die Diener

Beelzebub heißt jetzt überall **Satan, Herrscher der Unterwelt** (Boss, Schwert, Herz, Schädel, Statue, Codex, Erfolge, Befehle, `balance.yml`); nur das Zauberbuch „Beelzebubs Fliegen“ behält seinen Namen. Teufel-Diener haben **5 % Lebensraub**, **prügeln sich** mit Mobs und anderen Teufeln, solange kein Spieler näher ist (untereinander nur 25 % Schaden), und erscheinen in der Hölle **wie normale Mobs** statt gezielt beim Spieler. **Neues Ressourcenpaket**, neue Welt. Einzelheiten in `AENDERUNGEN-0.49.0.md`, Plan in `ROADMAP-Operationen.md`.

## Neu in 0.43.2: große Kapitelseiten und Reime

Kapitelseiten zeigen nur noch den Titel, groß und mittig (eigene Schrift `title`). 36 Einträge haben Verse: Figuren poetisch, Gegenstände nur andeutend und ohne Zahlen, Allgemeines erklärend. Die 18 Lore-Seiten zu Strukturen, Statuen und Dimensionen folgen. Einzelheiten in `AENDERUNGEN-0.43.2.md`.

## Neu in 0.43.1: Codex mit Kapiteln

Der Codex heißt nur noch „Codex“. Seite 2 zeigt die erste Aufgabe „Finde eine Ruine“, der Inhalt verrät nichts mehr über Himmel und Hölle. Dahinter 7 Kapitel mit 54 Einträgen (Seitenliste CO4); Kapiteltitel bleiben verdeckt, bis man einen Eintrag daraus hat, und alles ist anklickbar. Figurenseiten haben ihre Texte. Testbefehl `/fr codex add <spieler> <seite|kapitelN|all>`. Einzelheiten in `AENDERUNGEN-0.43.1.md`.

## Neu in 0.43.0: das Codex-Buch (Phase 6, Schritt 1)

Jeder Spieler bekommt beim ersten Betreten den **Codex der vergessenen Ruinen**. Nur der Besitzer kann ihn öffnen, andere Spieler und Mobs können ihn nicht aufheben, und aus fremden Händen kehrt er zurück. Er ist feuerfest, kehrt aus Lava und Leere ins Inventar zurück und bleibt beim Tod erhalten. Der Inhalt liegt auf dem Server (`codex.json`); vorerst Titelseite, Aufgaben (noch verborgen) und Inhalt mit 0 von 54 Seiten. Neu: `/fr codex [info|give|reset|view <spieler>]`. **Ressourcenpaket geändert**, keine neue Welt nötig. Einzelheiten in `AENDERUNGEN-0.43.md`.

## Neu in 0.42.1: Kopfüber-Kirchen werden angelegt

Kopfüber-Kirchen wurden gebaut, aber nicht als Ort angemeldet: keine Beute, keine Statuen, keine Karten. Orte laden ihre Chunks jetzt gleichzeitig, ein hängender Ort hält die anderen nicht mehr auf, gebaute, aber nicht vorgemerkte Orte werden nachträglich angelegt, und hängt einer länger als 30 s, steht das mit Stufe und Chunks im Log. Einzelheiten in `AENDERUNGEN-0.42.1.md`.

## Neu in 0.42.0: Kartenkette im Nether

Die Kartenkette läuft jetzt auch im Nether: **Nether-Altar → Nether-Kirche → Nether-Kloster**, je 50 % pro Ort, dann bringt Behemoth die Karte zum Höllentor. Weil Karten im Nether nur Fels zeigen, steht auf jeder Nether-Karte die **Höhe des Ziels** (y). Damit ist Phase 5 abgeschlossen. **Ressourcenpaket unverändert**, keine neue Welt nötig. Einzelheiten in `AENDERUNGEN-0.42.md`.

## Neu in 0.41.1: hängende Statuen schauen in den Raum

In Kopfüber-Kirchen schauten die hängenden Statuen je nach Drehung der Kirche zur Wand; jetzt schauen sie in den Raum wie stehende Statuen. Einzelheiten oben in `AENDERUNGEN-0.41.md`.

## Neu in 0.41.0: Kopfüber-Kirchen im Nether

Sieben von zehn Nether-Kirchen hängen jetzt **kopfüber an einer Höhlendecke**: Keller und Krypta stecken oben im Fels, Schiff und Turm hängen nach unten in die Höhle, der Turm ist nicht eingestürzt. Einen Weg hinauf gibt es nicht, den müssen die Spieler selbst finden. Die Statuen **hängen kopfüber** unter ihren Sockeln, drehen sich beim Erwachen und **landen auf festem Boden** (nie in Lava, sonst auf dem nächsten Boden in der Nähe). Findet sich keine passende Decke, steht die Kirche wie bisher am Boden. Anteil in `balance.yml` (`sites.church.nether-upside-down`, 0.70). Testbefehle `/fr nether tp church kopfueber` und `/fr nether plan church kopfueber`. **Ressourcenpaket unverändert** (0.29.0), **neue Welt** zum Testen. Einzelheiten in `AENDERUNGEN-0.41.md`.

## Neu in 0.40.0: Behemoth, Schritt 3 – die Belohnung

Wo Behemoth zerbricht, steht die Truhe **„Behemoths Vermächtnis“** mit der **Teufelsaxt**, der **Statue des Behemoth**, der **Karte zum Höllentor** und der Bonusbeute der Mini-Bosse. Die Statue ist eine epische Teufelstrophäe mit eigenem Inventarbild: aufstellen (braucht 4 Blöcke Platz nach oben), Haltung wechseln (wacht, bereit, erwachen, feuer), in der zweiten Hand wie eine Teufelstrophäe. Sie gehört auf den mittleren Sockel des Höllentors und ersetzt den Morax-Platzhalter. Nether-Klöster geben keine Höllentor-Karte mehr. **Neues Ressourcenpaket** (0.29.0). Einzelheiten in `AENDERUNGEN-0.40.md`.

## Neu in 0.39.0: Behemoth, Schritt 2 – der Kampf

Behemoth erwacht, wenn ein Spieler die Treppe in die Bosshalle des Nether-Klosters betritt, das Gitter schließt sich. Er stapft schwer und langsam, ist wie Michael nur unter dem Trank des Zerfalls verwundbar und hat drei Angriffe: **Axtschlag** (einhändig, Bogen vor ihm), **Feuerspucken** (2 s Flammenkegel, dreht langsam mit) und **Bodenstampfer** (Sprung, schwere Landung, sternförmige **echte Magma-Risse**, die nach ein paar Sekunden wieder zum alten Boden werden). Niederlage setzt alles zurück, Sieg öffnet das Gitter; die Belohnung kommt mit Schritt 3. Testbefehle `/fr behemoth start | attack | zerfall | reset | unlock`, Werte unter `behemoth` in `balance.yml`. Einzelheiten in `AENDERUNGEN-0.39.md`.

## Neu in 0.38.1: Startfehler behoben, Behemoth einhändig und birnenförmig

0.38.0 startete nicht (Jar ohne Ordner-Einträge, das Datapack wurde nicht gefunden); behoben. Behemoth schwingt die Axt jetzt nur mit der rechten Klaue, die linke ist frei. Sein Leib ist birnenförmig: unten am breitesten, oben schmaler. **Neues Ressourcenpaket** (0.28.1). Einzelheiten in `AENDERUNGEN-0.38.md`.

## Neu in 0.38.0: Behemoth, Schritt 1 – Aussehen

Im Nether-Kloster steht jetzt **Behemoth** auf dem Sockel der Bosshalle: ein fetter, aufrechter Teufelsdrache aus Schwarzstein mit Glutadern, knapp 4 Blöcke hoch. Kurze, stämmige Beine, tonnenförmiger Leib mit dunkelroten Bauchplatten, Buckel mit Rückendornen, Drachenkopf mit beweglichem Kiefer und geschwungenen Hörnern, kleine Hautflügel, dicker Schwanz mit Hornkeule, große Axt (Eisen mit Goldrand). Als Statue stützt er sich mit beiden Klauen auf die Axt, das Blatt am Boden. Er tut noch nichts: Kampf (Axtschlag, Feuerspucken, Bodenstampfer mit Lavarissen) und Belohnung folgen in Schritt 2 und 3. Zum Ansehen: `/fr behemoth pose <name>` und `/fr behemoth posen`. **Neues Ressourcenpaket.** Einzelheiten in `AENDERUNGEN-0.38.md`, Vorschau `docs/behemoth_*.png`.

## Neu in 0.37.0: Höllentor im Nether

Das Höllentor steht jetzt im Nether: eine schwebende Felsinsel in einer großen Höhle, Gegenstück zur Himmelsinsel, **ohne Treppe** (den Weg hinauf finden die Spieler selbst). Ist die Höhle zu niedrig, steht die Insel auf einem Felsstiel. Auf dem Platz stehen 7 Sockel im Halbkreis (Asmoday, Aym, Amon, Focalor, Morax, Malphas, Behemoth in der Mitte), am Nordende ein dunkler Rundbogen mit glutendem Rand. Mit der siebten Statue beginnt das Ritual: Grollen, der Boden bebt, Lavafontänen aus den Feuerschalen, ein Ghast-Schrei, dann öffnet das Portal. Das Tor entsteht mit der ersten Karte; bis es Behemoth gibt, liegt sie zu 10 % in den Truhen der Nether-Klöster. Behemoths Statue gibt es bis dahin nur per `/fr give behemoth` (Platzhalter mit dem Aussehen von Morax). Einzelheiten in `AENDERUNGEN-0.37.md`, Vorschau `docs/hoellentor_*.png`.

## Neu in 0.36.0: altes Generierungssystem entfernt

Orte entstehen nur noch über die Weltgenerierung (seit 0.34 im Nether, seit 0.35 in der Oberwelt). Der alte Planer, der Vorlauf und die Nether-Erkundung sind aus dem Plugin entfernt; ihr Code liegt unbenutzt in `archiv/alter-planer-0.35/`. In anderen Welten als Oberwelt und erstem Nether entstehen keine Orte mehr. Entfallen sind `/fr site terrain` und `/fr nether locate stop`. Einzelheiten in `AENDERUNGEN-0.36.md`.

## Neu in 0.35.0: Oberwelt-Orte entstehen mit der Weltgenerierung

Kirche (mit Friedhof), Friedhof, Altar und Kloster in der Oberwelt entstehen jetzt wie im Nether schon beim Erzeugen der Chunks: Der Plan steht vorab fest (flachste Stelle aus dem Gelände-Rauschen, kein Wasser, nicht neben Dörfern), jeder Chunk formt sein Gelände und setzt seinen Teil der Vorlage. Angeschnittene Bäume räumt das Plugin danach ganz weg. Neu: `/fr tp <typ>` bringt einen direkt vor den nächsten Ort; `/fr plan` zeigt die Pläne in der Nähe. Einzelheiten in `AENDERUNGEN-0.35.md`, Vorschau `docs/oberwelt_0_35_*.png`.

## Neu in 0.34.0: Nether-Orte entstehen mit der Weltgenerierung

Altar, Kirche und Kloster im Nether werden nicht mehr nachträglich gesucht und gebaut, sondern wie Dörfer: Der Plan (Stelle, Höhe, Drehung) steht fest, bevor es einen Block gibt, und jeder Chunk baut beim Erzeugen seinen eigenen Ausschnitt. Kein Vorlauf, kein Nachladen, keine verworfenen Orte mehr. Unter den Orten sitzt ein natürlicher Felssockel statt eines Quaders. Neu: `/fr nether tp <shrine|church|monastery>` bringt einen direkt vor den nächsten Ort, auch aus der Oberwelt. Einzelheiten in `AENDERUNGEN-0.34.md`, Vorschau `docs/nether_0_34_*.png`.

## Neu in 0.32.2: Nether-Kirchen sichtbar

Eine Nether-Kirche entsteht nur noch, wo man sie von einer offenen Höhle aus sieht: höchstens 24 Blöcke vom Rand liegt eine echte Höhle, dorthin führt ein breiter, gewölbter Gang. Einzelheiten in `AENDERUNGEN-0.32.2.md`.

## Neu in 0.32.1: Nie mehr durchs Grundgestein

Im Nether verändert das Plugin nie mehr Grundgestein und nichts in den obersten und untersten 6 Blöcken; Orte, die samt Gewölbe zu nah an die Decke reichen würden, werden nicht gebaut. Einzelheiten in `AENDERUNGEN-0.32.1.md`.

## Neu in 0.32.0: Vorlauf, Kirche am Wasser, eingestürzter Turm

Orte entstehen jetzt automatisch, bevor ein Spieler in die Nähe kommt (Vorlauf um Spieler und Spawn, Oberwelt und Nether). Kirchen dürfen wie das Kloster ans Wasser bzw. an die Lava. Im Nether ist der Kirchturm eingestürzt (Schutt mit Glocke daneben), fehlt Platz nach oben, höhlt das Plugin ein Gewölbe aus, der Keller ist außen mit Netherrack verkleidet. Einzelheiten in `AENDERUNGEN-0.32.md`.

## Neu in 0.31.0: Phase 5, Schritt 2 – Nether-Kirche

Kirchen entstehen jetzt auch im Nether, am Boden und ohne Friedhof: dunkles Mauerwerk aus Schwarzstein und Netherziegeln, Dach aus roten Netherziegeln, Fenster in Glutfarben, Keller in Netherrack eingebettet, auf beiden Sockeln Teufel. Die Höhlendecke bleibt stehen, geprüft wird die Kopffreiheit je Spalte. Suchen: `/fr nether locate church`. Einzelheiten in `AENDERUNGEN-0.31.md`, Vorschau `docs/nether_kirche_vorschau.png`.

## Neu in 0.30.1: Nether-Befehle mit Höhe

Eigene Befehle für die Nether-Orte, alle Angaben mit y-Koordinate: `/fr nether locate shrine` erkundet den nächsten Altar, baut ihn auch ohne Spieler in der Nähe und meldet einen anklickbaren Standplatz (x y z). Dazu `/fr nether sites` und `/fr nether plan`. Einzelheiten in `AENDERUNGEN-0.30.1.md`.

## Neu in 0.30.0: Phase 5, Schritt 1 – Nether-Altar

Altäre entstehen auch im Nether (Schwarzstein, Bewuchs nach Biom, immer ein Teufel). Einzelheiten in `AENDERUNGEN-0.30.md`.

## Neu in 0.29.6: Wellen im Bosskampf

Welle 1 bringt 6 Diener (von jeder Art einer), Welle 2 bringt 12 (von jeder Art zwei), aufgestellt in zwei Reihen links und rechts entlang der Haupthalle des Chors. Einzelheiten in `AENDERUNGEN-0.29.6.md`.

## Neu in 0.29.5: Raphael und Gabriel

Raphael schwebt langsam hin und her, sein Schild geht an den Engel, der zuletzt getroffen wurde. Gabriels Heil-Lied erreicht alle Engel im Umkreis von 24 Blöcken gleichzeitig. Einzelheiten in `AENDERUNGEN-0.29.5.md`.

## Neu in 0.29.4: Camaels Wirbel am Schaftende

Im Wirbel hält Camael die Hellebarde am Holzende, sie ragt waagerecht weit zur Seite. Einzelheiten in `AENDERUNGEN-0.29.4.md`.

## Neu in 0.29.3: Camael greift am Schaftende

Die Hellebarde geht beim Ausholen und Niederschlagen weiter nach außen. Einzelheiten in `AENDERUNGEN-0.29.3.md`.

## Neu in 0.29.2: Skelett für alle Diener

Gehaltenes (Dreizack, Hellebarde …) bleibt bei Haltungswechseln fest an der Hand und in einem Stück, Focalor fliegt mit dem Dreizack voraus. Camael packt die Hellebarde beidhändig am Schaftende, holt weit aus und schlägt nieder; im Wirbel hält er sie quer vor dem Bauch. Einzelheiten in `AENDERUNGEN-0.29.2.md`.

## Neu in 0.29.1: Diener nachgebessert

Raphael schwebt 5 Blöcke hoch (außer Schwertreichweite), Teleport alle 10 s. Gabriel teleportiert sich nach jedem Treffer weg. Camael schlägt die Hellebarde beidhändig auf den Boden und wirbelt mit ausgestreckter Hellebarde. Focalor fliegt mit dem Dreizack voraus in einem fließenden Bogen durch dich hindurch und wieder hoch. Einzelheiten in `AENDERUNGEN-0.29.1.md`.

## Neu in 0.29.0: Roadmap „Vision“, Phase 4 – die Diener V3–V5

Die sechs neuen Figuren kämpfen jetzt als Diener in Himmel und Hölle, jede mit eigener Art:

| | Engel (Himmel) | Teufel (Hölle) |
|---|---|---|
| **V3** | **Raphael** (Stab): schwebt 5 Blöcke hoch auf der Stelle, teleportiert sich weg, wenn man ihm nahe kommt. Gibt einem Verbündeten einen **Schild als Lichtkugel**: Treffer von vorne (120°) richten nur halben Schaden an, 10 s, Abklingzeit 10 s ab Ende, nie auf sich selbst | **Focalor** (Dreizack): **fliegt dauerhaft** und kreist über dir, **Sturzangriff** in gerader Linie durch dich hindurch |
| **V4** | **Gabriel** (Trompete): langsam, hält Abstand. **Heil-Lied** (heilt Verbündete) oder **Schadens-Lied** (schadet allen Spielern im Umkreis), je max. 20 s, danach mind. 20 s Pause. **Ein Treffer bricht das Lied ab**, er teleportiert sich weg | **Morax** (Keule): langsam und zäh. **Flächenschlag** um sich herum. **Keulenwurf** mit Flächenschaden beim Aufprall; danach muss er die Keule selbst holen und ist bis dahin harmlos (Spieler können sie nicht nehmen) |
| **V5** | **Camael** (Hellebarde): langsam, Hellebarde mit etwas mehr Reichweite, **Wirbelangriff** (dreht sich gut 2 s, trifft rundum, stößt weg) | **Malphas** (klein): **fliegt**, wirft **Tränke des Schadens oder Gifts** |

In den Wellen der Bosskämpfe und draußen in Himmel und Hölle erscheinen jetzt alle sechs Arten gemischt (`bosses.wave-figures`, `dimensions.wild-servants.figures`). Alle Werte in `balance.yml` unter `servants`. Einzelheiten und Testliste in `AENDERUNGEN-0.29.md`.

## Neu in 0.23.0: Kloster, Schritt 3 – die Statuen

Fünf Engelsstatuen (V3–V5, zufällig): zwei oben (Klosterkirche vor dem Hochaltar, Innenhof am Brunnen), zwei im Beinhaus auf Ebene 1, eine in der Krypta auf Ebene 2. Die oberen erwachen erst nach dem Countdown, wenn man wieder hinaufkommt. Ein mit `/place` gesetztes Kloster wird mit `/fr site adopt` zum Ort. Einzelheiten in `AENDERUNGEN-0.23.md`, Vorschau `docs/kloster_statuen.png`.

## Neu in 0.22.5: Zufälliges Labyrinth

Jedes Kloster, das das Plugin baut, bekommt ein eigenes Labyrinth (Kammern, Ein- und Ausgänge bleiben). `/fr site maze neu` würfelt es neu. Einzelheiten in `AENDERUNGEN-0.22.md`.

## Neu in 0.22.4: Kloster, Schritt 2 – der Keller

Vorkammer, zwei echte Labyrinthe (fest in der Vorlage, auch mit `/place` begehbar) und die Bosshalle mit Empore und Michaels Sockel. Platzieren jetzt mit `/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~`. Einzelheiten in `AENDERUNGEN-0.22.md`, Vorschau `docs/kloster_keller.png`.

## Neu in 0.22.0: Roadmap „Vision“, Phase 3 (Teil 1) – das Kloster

Eine neue, seltene Klosterruine: Klosterkirche mit Westturm und Apsis (ein hoher Gebetssaal über beide Geschosse), drei zweigeschossige Flügel um Kreuzgang und Innenhof, darunter drei Kelleretagen. Ebene 1 und 2 sind ein **Labyrinth, das in jedem Kloster anders ist**, mit Truhen in Sackgassen und den Statuen V3–V5 (Raphael, Gabriel, Camael). Sie erwachen erst, wenn man ihre Ebene betritt, und lassen ab, wenn man sie verlässt (Katz und Maus). Ganz unten wartet die Bosshalle auf Michael (kommt in 0.23). Kirchentruhen zeigen jetzt zum Kloster. Vorschau: `docs/kloster_vorschau.png`, `docs/kloster_grundrisse.png`, Einzelheiten in `AENDERUNGEN-0.22.md`.

## Neu in 0.21.0: Roadmap „Vision“, Phase 2 – neue Figuren V3–V5

Sechs neue Figuren mit je vier Fassungen (Statue, mit Bewuchs, heil, Diener): Raphael mit Stab, Gabriel mit Fanfare, Camael mit Hellebarde, Focalor mit Dreizack, Morax mit Keule, Malphas mit Tränken. Teufel tragen verwahrlost jetzt Nether-Bewuchs statt Moos, Trefferboxen gibt es je Variante. Übersicht: `docs/figuren_v3_v5.png`, Einzelheiten in `AENDERUNGEN-0.21.md`.

## Neu in 0.20.0: Roadmap „Vision“, Phase 1

Fundament für Kloster und Nether: Figuren haben jetzt bis zu sechs Varianten (v0–v5, je Ort einstellbar), in der Oberwelt stehen nur noch Engel (im Nether ab Phase 5 nur Teufel), Orte merken sich ihre Welt. Dazu die Fortschritte „Stairway to Heaven“ und „Highway to Hell“, Bonusbeute für die Bosse, die Kartenkette Altar → Friedhof → Kirche, 40 % Trophäenchance und Namen für alle Figuren. Einzelheiten und Testhinweise in `AENDERUNGEN-0.20.md`.

## Neu in 0.19.0: Intro-Klang (Roadmap G7), Ring lenkt mehr ab

Beim Betreten von Himmel oder Hölle erklingt ein eigener Klang (Chor und Glocken bzw. Grollen und dunkler Chor). Der Ring des Ophaniel lenkt jetzt auch Lichtbälle der Statuen und Diener sowie Lavabrocken ab, nicht aber Geschosse der Bosse. Einzelheiten in `AENDERUNGEN-0.19.md`.

## Neu in 0.18.0: Ring des Ophaniel (Roadmap Paket H, BL10)

Vierte Belohnung des Ophaniel. In der zweiten Hand: helles Licht, Geschosse werden leicht abgelenkt, schädliche Effekte wirken halb so lange. Einzelheiten in `AENDERUNGEN-0.18.md`. Damit ist Paket H fertig.

## Neu in 0.17.0: Skins am Amboss (Roadmap Paket H, BL7–BL9)

Alle Einzelheiten stehen in `AENDERUNGEN-0.17.md`. Kurz: Die **Schwingen des Ophanim** sind ein Skin für Elytren (Aussehen, unzerbrechlich, schneller), der **Schädel des Beelzebub** ein Skin für Helme. Anbringen am Amboss, einmalig und dauerhaft.

## Neu in 0.16.0: Boss-Loot (Roadmap Paket H, BL1–BL6)

Alle Einzelheiten stehen in `AENDERUNGEN-0.16.md`. Kurz:

- **BL1:** Eine aufgestellte **Statue des Ophaniel** macht Mobs im Umkreis von 12 Blöcken friedlich.
- **BL2:** Eine aufgestellte **Statue des Beelzebub** erschreckt alle Mobs und Statuen im Umkreis von 12 Blöcken: Sie fliehen hinaus. Wer darin steht, ist vor Statuen sicher (ab 0.16.1 alle Mobs).
- **BL3:** Beide Statuen haben die **Größe der Bosse** (vorhandene wachsen beim Laden mit).
- **BL4:** **Auge des Ophanim:** Linksklick Leuchtball, Rechtsklick heilige Druckwelle.
- **BL5:** Auge in der Hand: **Teufelsstatuen** erwachen nach der halben Zeit.
- **BL6:** Neu im Loot des Beelzebub: **Schädel des Beelzebub**, auf dem Kopf zu tragen (`docs/schaedel_vorschau.png`).

## Neu in 0.12.0-b: Strukturen (Roadmap Paket C)

Alle Einzelheiten stehen in `AENDERUNGEN-0.12.md`. Kurz:

- **S1:** Das Plugin baut Kirchen, Friedhöfe und Altäre selbst. Der Weltgenerator gibt nur den ungefähren Ort vor. Das Plugin sucht daneben die flachste trockene Stelle (alle vier Drehungen, Kirche samt Friedhof) und gleicht das Gelände weich an, mit runden Ecken und der Oberfläche, die vorher dort war. Vorschau: `docs/gelaende_vorschau.png`. `/fr plan` zeigt den Stand.
- **0.12.0-d:** `/locate structure forgotten_ruins:…` und Entdeckerkarten nutzen eine eigene Ortssuche aus dem Welt-Seed (ohne Chunks, in Millisekunden) und zeigen auf den tatsächlich gebauten Ort. `/fr locate <church|graveyard|shrine>` macht dasselbe.
- **S4:** Bäume bleiben stehen, wenn sie nicht im Weg sind. Wird irgendein Holz eines Baums entfernt (auch der Stumpf), verschwindet der ganze Baum, schwebendes Laub auch. In der Kirche steht kein Baum, an Statuen und Altären ragt keiner hinein.
- **S5:** Seiteneingang vom Friedhof in die Kirche (`docs/seiteneingang_vorschau.png`).
- **S6:** Die Sockel an Himmels- und Höllentor als kleine Altäre (Himmel hell, Hölle dunkel), dazu die Statuenplätze im Friedhof (`docs/altaere_vorschau.png`, rechts). Die Kirche bleibt ohne.
- **S7:** Das Himmelstor ist eine schwebende Insel mit Treppe (`docs/himmelsinsel_vorschau.png`).

## Neu in 0.12.0-a: Werkzeuge und schnelle Fixes (Roadmap Paket A und B)

Alle Einzelheiten stehen in `AENDERUNGEN-0.12.md`. Kurz:

- **`balance.yml`**: alle Spielwerte geordnet an einer Stelle (Statuen, Orte, Diener mit Ausholen/Nachlauf, Bosse, Trefferboxen, Gegenstände, Beute). `/fr reload`, `/fr get <pfad>`, `/fr set <pfad> <wert>`. Selbst geänderte Werte aus der alten `config.yml` werden beim ersten Start übernommen.
- **Testen**: `/fr god`, `/fr test boss <ophaniel|beelzebub>` (Sieg zählt nicht, Niederlage schließt kein Portal), `/fr boss info`, `/fr boss hp <n>`, `/fr diener hp <n>`, `/fr hitbox`.
- **Trefferboxen**: Nahkampf trifft die sichtbare Figur (Flügel, Kopf), nicht nur den schmalen Körper. Kleine Statuen, Diener und Bosse haben größere Körper.
- **Orte**: nur noch Wälder, Taiga, Zerklüfteter Wald, Blasser Garten, Wiese; mehr Abstand zum Wasser; Tore nur auf trockenem Land; kein tägliches Nachfüllen von Kirche und Friedhof; höchstens eine Karte pro Ort.
- **Statuen**: Kirche löst nur auf der untersten Ebene aus (2 min), Friedhof 30 s, Zerfallstrank weckt sofort, verwundbare Statuen springen nach 2 Herzen Schaden weg, kleine Statuen treffen einen Spieler höchstens alle 3 s.
- **Gegenstände**: keine Erklärtexte mehr (Ladungen der Trophäe als Haltbarkeitsbalken), Engelsschwert 200 %/50 %, Reparatur nur mit Statuen, Trophäe 30 %, Feuerschweif aus echtem Feuer.

## Neu in 0.10.0-phase6.7b: Belohnungen repariert

- **Ursache fast aller Fehler:** Der Leuchtball des Auges baute seine Schadensquelle ohne „direktes Wesen“. Paper lehnt das ab, das Plugin brach beim Aufprall ab. Deshalb blieb der Ball liegen und explodierte jeden Tick neu, andere Bälle blieben in der Luft stehen. Der Abbruch hielt außerdem den ganzen Tick der Belohnungen an: Feuerschweif, Drehung der Ophaniel-Statue und Herz liefen dann nicht mehr. Die Flammen des Feuerschweifs hatten denselben Fehler.
- Jetzt mit richtiger Schadensquelle. Jede Wirkung und jeder Teil des Ticks ist einzeln abgesichert: Ein Fehler entfernt nur den einen Ball bzw. die eine Flamme und steht einmal im Log.
- **Ophaniel-Statue:** Ringe werden über gespeicherte Kennungen gefunden statt über eine Umgebungssuche. Alle 5 s werden Statuen in Spielernähe nachgeholt, die noch nicht gedreht werden. Sie dreht sich jetzt, solange ein Spieler bis zu 96 Blöcke entfernt ist (vorher 48).
- **Feuerschweif:** findet den Boden auch aus einem Sprung heraus (bis 4 Blöcke tiefer).
- **Herz:** Mobs verlieren den Träger alle 0,25 s als Ziel und können ihn gar nicht mehr ins Visier nehmen. Als Sicherheitsnetz verpufft jeder Angriff eines Mobs auf den Träger, auch Pfeile, Feuerbälle und Creeper. Ausgenommen bleiben Bosse, Wesen des Plugins und eigene Tiere.
- **Schwingen:** Das Flugbild hat jetzt einen echten Flügelumriss (gerundeter Bug, gestufte, spitze Schwungfedern, innen schräg). Vorher waren beide Flächen und alle Seiten bemalt, von hinten sah man Rechtecke. Neues Ressourcenpaket; bei `mode: url` hochladen.

## Neu in 0.10.0-phase6.7: Die Belohnungen

Wo ein Boss stirbt, steht eine Truhe mit seinen Belohnungen (Ophaniel drei, Beelzebub ab 0.16.0 vier). **Jede gibt es pro Server genau einmal.** Wird ein Boss später noch einmal besiegt (`/fr boss unlock`), liegt nur ein Zettel darin. Vorschau der Bilder und des Flugbilds: `docs/belohnungen_vorschau.png`.

| Belohnung | Boss | Was sie kann |
|---|---|---|
| **Statue des Ophaniel** | Ophaniel | Rechtsklick auf einen Block stellt sie auf: drei Augenringe um einen Lichtkern, die sich langsam drehen, so groß wie der Boss (ab 0.16.0, braucht 6 Blöcke Höhe). Rechtsklick auf die Statue: Augen offen → geschlossen → leuchtend. Ein Schlag sammelt sie ein. **Aufgestellt:** Mobs im Umkreis von 12 Blöcken sind friedlich (ab 0.16.0). |
| **Schwingen des Ophanim** | Ophaniel | Ab 0.17.0 ein **Skin für Elytren** (Amboss: Elytra links, Schwingen rechts, 5 Stufen). Die Elytra bekommt das Flugbild (weiße Federn, goldene Spitzen, Augen), wird unzerbrechlich und gleitet schneller. Bleibt verzauberbar. Der Skin wird verbraucht und lässt sich nicht abnehmen; die Elytra ist dann die Belohnung. (Bis 0.16: eigene Elytra, beim Tod behalten, Aufwind im Himmel.) |
| **Auge des Ophanim** | Ophaniel | **Linksklick** (ab 0.16.0): Leuchtball, fliegt gerade und etwas langsam (0,7 Blöcke pro Tick, bis 40 Blöcke), beim Aufprall 6 Schaden im Umkreis von 2,5 Blöcken. Die Abklingzeit von 3 s ist die Ladeanzeige des Angriffs (Schwert-Symbol unter dem Fadenkreuz, ab 0.16.1). **Rechtsklick:** heilige Druckwelle, 5 Schaden und Rückstoß bis 6 Blöcke, 10 s Abklingzeit. In der Hand erwachen Teufelsstatuen nach der halben Zeit. Nutzt sich nicht ab. |
| **Ring des Ophaniel** | Ophaniel | Ab 0.18.0. Ein Augenring wie die des Bosses, **in der zweiten Hand** zu tragen: leuchtet die Umgebung hell aus (Lichtstufe 15, wandert mit), lenkt Pfeile, Feuerbälle und Würfe auf den Träger einmal um 20° ab, schädliche Effekte wirken nur halb so lange. |
| **Statue des Beelzebub** | Beelzebub | Der Boss in Stein, so groß wie der Boss (ab 0.16.0, etwa 4,2 Blöcke). Rechtsklick wechselt die Haltung: lauernd, ausholend, werfend, Ansturm, brüllend. **Aufgestellt:** Mobs und Statuen fliehen aus dem Umkreis von 12 Blöcken (Statuen ab 0.16.0, alle Mobs ab 0.16.1). |
| **Schädel des Beelzebub** | Beelzebub | Ab 0.16.0, seit 0.17.0 ein **Skin für Helme** (Amboss: Helm links, Schädel rechts, 5 Stufen). Der Helm zeigt auf dem Kopf den gehörnten Schädel und schützt weiter wie vorher. Zerbricht der Helm, kehrt der Schädel als Skin in die Belohnungstruhe zurück. |
| **Schwert des Beelzebub** | Beelzebub | Die Klinge ist eine Klaue: 9 Schaden, setzt jedes getroffene Ziel 6 s in Brand. **Rechtsklick statt Blocken:** Feuerschweif, der 14 Blöcke über den Boden läuft (5 s Abklingzeit). Unzerbrechlich, verzauberbar wie Engelsschwert und Teufelsaxt. |
| **Herz des Beelzebub** | Beelzebub | In einer der beiden Hände, ohne Ladungen: Mobs im Umkreis von 12 Blöcken fliehen und greifen nicht an (nicht: Wither, Wärter, Enderdrache, Großer Wächter, Statuen, Diener). **Teufelsstatuen** greifen den Träger nicht an und bleiben auf dem Sockel, wenn nur er da ist. **Engelsstatuen** erwachen dafür nach 30 statt 60 s. |

Spieler werden von Auge und Feuerschweif nie getroffen, eigene Tiere auch nicht.

**Schutz vor Verlust**
- Liegen gelassen leuchten Belohnungen, brennen nicht (Lava, Feuer), werden nicht gesprengt und verschwinden nie. Mobs heben sie nicht auf.
- Fällt eine ins Nichts, kehrt sie in die Belohnungstruhe ihres Bosses zurück (fehlt die Truhe, entsteht dort eine neue).
- Absturz aus dem Himmel: Alles andere ist verloren, die Belohnungen kehren in die Truhe zurück, die Schwingen bleiben beim Spieler.
- Schwert und Schwingen sind unzerbrechlich; das Schwert liegt auf einem Netheritschwert und schwimmt deshalb auch auf Lava.
- Sollte trotzdem eine verschwinden (`/kill`, `/clear`): `/fr reward restore <name>` legt ein neues Exemplar in die Truhe.

**Schutz vor Vervielfältigung**
- Jedes Exemplar trägt eine Kennung, `rewards.json` kennt die gültige und weiß, wo das echte Stück zuletzt war (Spieler, Behälter, aufgestellte Statue, am Boden).
- Einmal pro Sekunde werden Inventare, Endertruhen und Cursor aller Spieler geprüft, dazu jeder Behälter beim Öffnen und Schließen: Ein Exemplar mit falscher Kennung, ein zweites mit derselben Kennung, oder eines, während das echte noch am gemerkten Ort liegt, **zerfällt zu Staub**.
- Amboss (nur Umbenennen, beim Schwert auch Verzaubern), Werkbank, Schleifstein, Schmiedetisch und Handel sind gesperrt wie bei den anderen eigenen Gegenständen.
- Fehlt `rewards.json` ganz, wird das erste Exemplar jeder Belohnung, das auftaucht, als echtes übernommen. Ist die Datei kaputt, gilt alles als echt und sie wird nicht überschrieben (Meldung im Log). Lieber eine mögliche Kopie als ein zerstörtes Unikat.

**Technik:** `reward/` (siehe Projektaufbau). Werte in `config.yml`, Abschnitt `rewards` (Stand 10). Neue Bilder und das Flugbild erzeugt `tools/gen_rewards.py`; die Schwingen nutzen die Ausrüstung `forgotten_ruins:ophanim_wings`. Das Ressourcenpaket ändert sich: bei `mode: url` die neue Zip-Datei hochladen.

## Neu in 0.10.0-phase6.6b: Beelzebub neu gestaltet

Die erste Figur wirkte wie ein großes grünes Baby mit Windel: riesiger runder Kopf, gedrungene Hocke, weißer Schurz rundum. Jetzt ist er ein großer, gebeugter Raubtier-Dämon. Vorschau: `docs/beelzebub_nah.png` und `docs/beelzebub_vorschau.png`.

- **Gestalt:** hoch und hager mit langen Bockbeinen (Knie vorn, Sprunggelenk hinten) und Hufkrallen. Breiter Brustkorb mit Rippen und Dornen entlang des Rückens, Schulterdornen. Die langen Arme reichen bis zu den Knien, mit blutroten Klauen und Ellbogendornen.
- **Kopf:** kleinerer Schädel mit Brauenwulst, glühenden Schlitzaugen und einem Kiefer mit Reißzähnen. Dazu mächtige, nach hinten und außen geschwungene Widderhörner mit roten Spitzen und zwei kurze gespaltene Zungen.
- **Flügel und Schwanz:** große, zerfetzte Flügel mit Krallen an den Spitzen, ein Schwanz mit Stachel.
- **Farben:** fast schwarze Haut mit wenigen glimmenden Adern, fahlgrüner Schädel, dunkles Horn. Vom Hermelin bleiben nur zerlumpte Lendenfetzen.
- **Größe:** gut 4 Blöcke (Größe 1,35), Trefferbox etwa 3,4 Blöcke hoch.
- **Haltungen** neu: lauernd mit halb offenen Flügeln, schreitend mit pendelndem Schwanz, die Klaue über dem Kopf zum Ausholen, Ansturm mit gesenkten Hörnern, Brüllen mit weit gespreizten Flügeln.
- `config.yml` Stand 9: `bosses.beelzebub.scale` wird auf den neuen Standard 1,35 gesetzt.

## Neu in 0.10.0-phase6.6: Beelzebub, Herr der Fliegen

Vorschau aller Haltungen: `docs/beelzebub_vorschau.png`.

In der Hölle kämpft man jetzt gegen den echten Beelzebub statt gegen den Platzhalter.

- **Aussehen:** *ab 6.6b neu gestaltet, siehe oben.*
  - 25 Körperteile als Item-Displays.
  - 9 eigene Haltungen, weich überblendet: bereit, zwei Schritte, Ausholen, Zuschlagen, Werfen, Ansturm, benommen, Brüllen.
- **Bewegung:** läuft schnell hinter dem nächsten Spieler her, in jeder Phase schneller.
- **Passiv:** immun gegen Feuer und Lava. Die Teufelsaxt verletzt ihn, zündet ihn aber nicht an.
- **Angriffe:**

| Ab Phase | Angriff | Was passiert | Gegenmittel |
|---|---|---|---|
| 1 | **Klauen** | holt aus und schlägt nach vorn | Abstand, Schild |
| 1 | **Feuerbälle** | wirft 1 / 2 / 3 Feuerbälle (je Phase), Explosion ohne Blockschaden | ausweichen, Deckung |
| 1 | **Zungenpeitsche** | beide Zungen schnellen bis 10 Blöcke vor: Schaden und Langsamkeit | aus der Reichweite gehen |
| 2 | **Fliegen** | 2 / 3 / 4 Schwärme verfolgen die Spieler, etwas langsamer als Sprinten | wegrennen; zwei Schläge in einen Schwarm lösen ihn auf |
| 2 | **Feuerschweif** | sprintet bis 16 Blöcke auf dich zu und hinterlässt eine brennende Spur | aus der Spur gehen |
| 2 | **Ansturm** | senkt die Hörner, scharrt gut 1 s (die Richtung steht nach 0,8 s fest) und rennt in gerader Linie los | zur Seite springen; läuft er gegen eine Wand oder Säule, ist er **3 s benommen** und nimmt 50 % mehr Schaden |
| 3 | **Lavageysire** | Der Boden reißt in Linien von ihm weg auf (eine auf jeden Spieler), nacheinander schießen Magma-Fontänen hoch | den Rissen ausweichen |
| 3 | **Höllenketten** | Unter einem Spieler (bevorzugt dem fernsten) rasseln Ketten. Nach 0,7 s packt ihn eine Kette und zieht ihn heran, direkt in die Klauen. | Sichtlinie brechen; jeder kann die Kette mit einem Schlag zerschlagen |
| 3 | **Fliegenwolke** | Er löst sich in eine Fliegenwolke auf: 6 s unsichtbar, Blindheit im Umkreis von 9 Blöcken | Abstand, dem Summen folgen |

- **Rückkehr mit Wucht:** Nach einer Welle löst er einen großen Feuerring aus.
- **Werte** in `config.yml`, Abschnitt `bosses.beelzebub`. Die Zahlen sind jetzt direkt die Schadenswerte, der Faktor steht auf 1.

## Neu in 0.10.0-phase6.5b: Ringe des Ophaniel repariert

- Die Ringe erschienen als lila-schwarzer Würfel: Im Ring-Modell lagen Texturkoordinaten unter 0, deshalb hat Minecraft das ganze Modell verworfen. `tools/gen_ophaniel.py` rechnet sie jetzt richtig um; außerdem prüft der Build-Schritt unten alle Modelle auf gültige Werte.
- Nur das Ressourcenpaket ändert sich. Bei `mode: url` die neue Zip-Datei hochladen.

## Neu in 0.10.0-phase6.5: Ophaniel, Wächter des Thronwagens

Vorschau der Ringe: `docs/ophaniel_vorschau.png`.

Im Himmel kämpft man jetzt gegen den echten Ophaniel statt gegen den Platzhalter.

- **Aussehen:** drei ineinander verschachtelte goldene Ringe (5,2 / 3,8 / 2,6 Blöcke), deren Felgen voller Augen sind. Jeder Ring dreht sich unabhängig um eigene Achsen, in der Mitte leuchtet ein Kern aus Licht. Die Augen sind offen, schließen sich vor „Alle Augen“ und leuchten bei Angriffen auf.
- **Bewegung:** schwebt langsam umher, etwa 7–13 Blöcke von seinem Ziel entfernt. Er teleportiert sich alle 16 s, in Phase 2 alle 12 s, in Phase 3 alle 6 s.
- **Passiv:** immun gegen Wurf- und verweilende Tränke.
- **Angriffe:**

| Ab Phase | Angriff | Was passiert | Gegenmittel |
|---|---|---|---|
| 1 | **Leuchtkugeln** | Die Augen leuchten auf, dann fliegen 1 / 2 / 3 Kugeln (je Phase), verteilt auf die Spieler. | ausweichen, Deckung |
| 1 | **Heilige Druckwelle** | Er sinkt ab, dann läuft ein Lichtring über den Boden, stößt weg und macht Schaden. | im richtigen Moment springen oder Abstand |
| 2 | **Das Rad löst sich** | Der äußere Ring fliegt rollend auf dich zu (bis 18 Blöcke oder bis zur Wand) und kehrt zurück. Er trifft auf beiden Wegen. | aus der Bahn gehen, auch beim Rückweg |
| 2 | **Lichtsäulen** | Unter jedem Spieler und daneben leuchten Kreise auf (3 / 4 / 5). Nach 1,5 s schlägt dort eine Lichtsäule ein. | raus aus den Kreisen |
| 2 | **Schutzwirbel** | Die Ringe drehen sich 5 s lang sehr schnell, Pfeile und Geschosse prallen ab. | in den Nahkampf gehen |
| 3 | **Blick des Wächters** | Er sinkt tiefer, ein Ring richtet seine Augen aus, und ein Lichtstrahl fegt in 4 s über 150° durch die Arena. Der Strahl blendet und brennt. | hinter Säulen in Deckung |
| 3 | **Alle Augen öffnen sich** | Die Augen schließen sich, „Wende den Blick ab!“ erscheint, dann öffnen sich alle Augen für 4 s. Wer ihn ansieht, wird geblendet und nimmt Schaden. | bewusst wegsehen |

- **Rückkehr mit Wucht:** Nach einer Welle löst er eine große heilige Druckwelle aus.
- **Technik:** Der Körper ist ein unsichtbarer Ghast ohne KI (Trefferbox 3,2 × 3,2 × 3,2). Die Ringe sind Item-Displays mit eigenem Ring-Modell (`tools/gen_ophaniel.py`).
- **Werte** in `config.yml`, Abschnitt `bosses.ophaniel`. Beelzebub bleibt bis 6.6 der Platzhalter.

## Neu in 0.10.0-phase6.4: Das Kampfsystem

Der Ablauf der Bosskämpfe in beiden Kathedralen steht. **Der Boss selbst ist noch ein Platzhalter:** eine große Engels- bzw. Teufelsfigur (1,5-fach, Himmels- bzw. Höllenfassung) mit den Angriffen der Diener. Die echten Bosse Ophaniel (Ring-Modell) und Beelzebub (Codex Gigas) mit ihren eigenen Angriffen kommen in 6.5 und 6.6 und hängen sich in denselben Ablauf.

- **Start:** Betritt ein Spieler im Überleben oder Abenteuer die Arena (Chor, Vierung und Chorumgang hinter dem Lettner), zählt die Aktionsleiste 5 Sekunden herunter. Dann schließt sich das Tor im Lettner, der Boss erscheint vor der Apsis und die Bossleiste zeigt sein Leben.
- **Teilnehmer** ist, wer gerade in der Arena ist.
- **Phasen:** Bei 2/3 und 1/3 Leben verschwindet der Boss genau an der Grenze und ist unverwundbar. Es folgt eine Welle Diener seiner Seite:
  - Welle 1: 6 Diener, von jeder Art einer (ab 0.29.6).
  - Welle 2: 12 Diener, von jeder Art zwei (ab 0.29.6).
  - Die Bossleiste zählt dabei „Diener: x / y“.
- **Rückkehr:** Sind alle Diener besiegt, kehrt der Boss nach 2 s mit genau dem Leben zurück, mit dem er verschwunden ist. Er schlägt mit Wucht auf (große Druckwelle bzw. großer Feuerring) und wird schneller und aggressiver. Die Angriffspausen sind 4 s, 2,5 s und 1,5 s.
- **Platzhalter-Angriffe**, freigeschaltet je Phase:

| | Phase 1 | ab Phase 2 | Phase 3 |
|---|---|---|---|
| **Ophaniel** | Lichtbälle, Druckwelle | + Schwert | wie Phase 2, schneller |
| **Beelzebub** | Klauen | + Feuerschweif | + Feuerkreis |

- **Gescheitert:** Ist 2 s lang niemand mehr in der Arena (tot oder geflohen):
  - Boss und Diener verschwinden.
  - Das Lettner-Tor öffnet sich.
  - Das Portal in der Oberwelt erlischt, und die drei Statuen zerfallen.
  - Beim nächsten Versuch hat der Boss wieder volles Leben.
- **Sieg:**
  - Am Todesort erscheint eine Truhe. Bis 6.7 liegt darin nur ein Zettel, die Belohnungen kommen später.
  - Das Lettner-Tor öffnet sich, und das Portal in der Oberwelt bleibt für immer offen.
  - Der Boss erscheint nie wieder. Das wird in `plugins/ForgottenRuins/bosses.json` gespeichert.
- **Neustart mitten im Kampf:** Der Kampf ist danach zurückgesetzt, das Lettner-Tor offen. Das Portal bleibt, wie es war.
- **Werte** im neuen Abschnitt `bosses` der `config.yml` (Leben, Größe, Schaden, Pausen, Tempo, Wellengrößen).

## Neu in 0.10.0-phase6.3: Die Diener

Vorschau der Haltungen: `docs/diener_posen.png`.

Sechs neue, **lebendige** Gegner für die Wellen der Bosskämpfe (die Wellen selbst kommen mit 6.4). Sie haben die Gestalt der mittleren Statuen, sind aber kleiner (ca. 2 Blöcke), tragen die Himmels- bzw. Höllenfassung und haben dauerhaft leuchtende Augen. Engel schweben leicht über dem Boden und schlagen beim Fliegen mit den Flügeln, Teufel laufen mit Bein- und Armschwung. Vor jedem Angriff holen sie sichtbar aus.

- **Keine Statuen:** Sie erstarren nicht, wenn man sie ansieht, und normale Waffen verwunden sie (kein Zerfallstrank nötig). 50 Leben (25 Herzen), etwas schneller als ein Zombie. Getroffen leuchten sie kurz rot auf.
- **Je genau eine Fähigkeit:**

| | Engel (Himmel) | Teufel (Hölle) |
|---|---|---|
| **v0** | betender Engel: **Lichtbälle** (hält 6–12 Blöcke Abstand, weicht zurück) | Bock-Dämon: **Klauen** (Nahkampf) |
| **v1** | verhüllte Gestalt: **heilige Druckwelle** (Lichtring, stößt weg, leichter Schaden) | Wasserspeier: **Feuerkreis**, der sich vom Diener aus ausdehnt (darüber springen oder Abstand halten) |
| **v2** | Wächter-Engel: **Schwert** (Nahkampf) | gefallener Engel: **Feuerschweif** (sprintet auf dich zu und hinterlässt eine brennende Spur) |

- **Schild und Rüstung** wirken gegen alle Angriffe. Teufel sind gegen Feuer und Lava immun, Engel gegen Fallschaden.
- **Feuer nur zum Ansehen:** Feuerkreis und Feuerspur bestehen aus Block-Displays, es brennt kein Block wirklich (keine Waldbrände, Kathedralen bleiben heil).
- **Keine Beute,** nur 5 Erfahrung. Eigene Todesmeldungen („… wurde von Diener des Himmels gerichtet“, „… verbrannte in der Glut von Diener der Hölle“).
- **Nicht gespeichert:** Diener gehören immer zu einem laufenden Kampf. Wird ihr Chunk entladen oder der Server beendet, verschwinden sie.
- **Werte** im neuen Abschnitt `servants` der `config.yml` (Leben, Tempo, Größe, Schaden, Reichweiten, Abklingzeiten je Fähigkeit).

## Neu in 0.10.0-phase6.2f: Tore in neuen Welten, Garten-Korrekturen

- **Tore erscheinen wieder:** Wurde die Welt neu erzeugt, der Ordner `plugins/ForgottenRuins` aber behalten, hielt das Plugin die Tempel und Rückkehrportale für schon gebaut (die Daten in `gates.json` stammten aus der alten Welt). Jetzt merkt es sich die Welt-UID und prüft beim Start: Passt sie nicht (bei älteren `gates.json` ohne UID: steht am Tor kein Sockel), werden die Tore neu festgelegt und gebaut („… Neu festgelegt bei …“), die Rückkehrportale entstehen neu. Dasselbe für die Wasser- und Lavafälle der Dimensionen.
- **Statuen am Weg** schauen jetzt zur Allee hin statt von ihr weg (Hauptallee und Promenade).
- **Kein Gras mehr auf den Wegen:** Beim Einebnen zählten Gras, Blumen und Feuer der Weltgenerierung nicht als Block und blieben stehen. Jetzt wird alles darüber geräumt, und der Garten setzt über jedem Feld ausdrücklich Luft.
- **Eingänge offen:** Der Heckensaum am Gartenrand hat an allen Alleen eine Lücke, auch am Weg von der Ankunft.

## Neu in 0.10.0-phase6.2e: Große Gärten in Himmel und Hölle

Vorschau: `docs/kathedralen_vorschau.png` (beide Gärten von Südost, von oben und im Ausschnitt).

Um beide Kathedralen liegt jetzt ein **großer runder Garten** (Radius 100 um die Weltmitte). Er nimmt den größten Teil der Himmelsinsel bzw. des Höllenkessels ein; die Ankunft liegt knapp dahinter. Das Gelände wird beim Neubau eingeebnet, Lavarinnen und Basaltsäulen der Hölle halten Abstand.

| | Himmel (Barockgarten) | Hölle (Höllengarten) |
|---|---|---|
| **Wege** | weiße Wege um den Bau, Promenade am Außenrand mit Heckensaum, Alleen nach Süden (Ankunft), Norden, Osten/Westen und auf den Diagonalen | dasselbe aus poliertem Schwarzstein, Einlagen aus roten Netherziegeln |
| **Brunnen** | 7: großer Brunnen vor der Kathedrale, 4 auf den Diagonalen, 2 auf der Querachse; Becken mit Rand, Säule mit Statue, vier Wasserspeier, Laternen | 7 Lavabrunnen mit Teufelsstatuen |
| **Statuen außen** | 18 Engel: auf den 7 Brunnen, 4 an der Hauptallee, 7 an der Promenade | 18 Teufel an denselben Stellen |
| **Bäume** (keine Standardbäume) | große Kugelbäume (2×2-Birkenstamm, runde Azaleenkrone mit Blüten, Nebenkronen, ~19 hoch) und Kirschbäume mit drei rosa Kronen; Säulenzypressen an den Alleen | Riesen-Karmesinpilze (2×2-Stiel, flacher Warzenhut mit Pilzlichtern und Trauerranken) und Wirrpilze mit türkisem Hut; Obelisken mit Seelenfeuer |
| **Beete** | Parterre vor dem Brunnen: Heckenrahmen, Heckenraute, Tulpen, Lauch, Kornblumen, blühende Mitte | Warzenhecken, Karmesinpilze und -wurzeln, Netherkeime, Wirrwurzeln, leuchtende Mitte |
| **Rasen** | Gras mit Moosringen, zwei Heckenbögen, Blumenbänder | Karmesin-Nyzel mit Wirr-Nyzel-Ringen, Bänder aus Wurzeln und Pilzen |
| **Sonst** | Laternen und Bänke an den Alleen | Seelenlaternen, Bänke aus Karmesinholz |

Die Kathedralen werden beim Start automatisch neu gebaut (Bauplan 5); das Einebnen des Gartens dauert etwa 20 Sekunden. In bestehenden Welten bleibt am Gartenrand eine kleine Stufe zum alten Gelände; für einen sanften Übergang die Ordner `forgotten_ruins_heaven` und `forgotten_ruins_hell` vorher löschen.

## Neu in 0.10.0-phase6.2d: Außen mehr Tiefe, Himmelsgarten, Fenster mit Mustern

*Der Garten aus 6.2d ist durch den großen Garten aus 6.2e ersetzt.*

Vorschau: `docs/kathedralen_vorschau.png` (Himmel mit Garten, Hölle, Garten von oben, Vierungsturm, Westfassade).

- **Vierungsturm:** statt des großen Blocks ein quadratischer Sockel knapp über den Dächern (Brüstung, vier Eckfialen) und darauf eine **achteckige Laterne** mit hohen Maßwerkfenstern, Wimpergen über jedem Fenster, Fialen auf allen acht Ecken und dem Helm (Himmel) bzw. der Dornenkrone (Hölle). Innen ein Rippengewölbe über den Laternenfenstern.
- **Mehr Tiefe außen:** Über jedem Obergadenfenster ein Wimperg, der die Traufe durchbricht, dazwischen Wandstreifen mit schlanken Fialen und Dienste neben den Fenstern (wie am Kölner Dom). Vor den Seitenschiff- und Querhausfenstern ein vorspringender Sockel mit Wasserschlag und kleine Giebel. Die Querhausfassaden haben einen Portalvorbau mit gestuften Bögen, Wimperg, Balkon unter der Rosette, Lisenen mit Fialen und ein Okulus im Giebel. Auch die Turmflanken haben Lisenen.
- **Himmelsgarten** (nach der Kieler Kathedrale): Weg rund um den Bau; vorne ein Parterre mit Hauptallee, Querallee, Springbrunnen (Becken, Säule mit Schalen) und acht Beeten mit Heckenrahmen, Heckenrauten und Blumenmustern (rosa Tulpen, Lauch, weiße Tulpen, Kornblumen) und Kegelbüschen; Laternen und Bänke an der Allee; an den Seiten Promenaden mit Formbäumen (heller Birkenstamm, runde Azaleenkrone, teils blühend) und Hecken; hinter dem Chor ein Halbrund mit Heckenring, Blumenband, Ringweg und einem Kranz aus rosa Kirschbäumen. Das Gelände dafür wird automatisch eingeebnet. Alle Blätter sind dauerhaft (fallen nicht ab).
- **Glasfenster mit Mustern:** Statt zufälliger Farben hat jedes Fenster ein symmetrisches Medaillon-Muster (Rauten mit Mitte, Ring und Außenring übereinander, Grundfarbe dazwischen); Rosetten sind in Ringe und abwechselnde Blätter geteilt. Himmel: Hellblau, Gold, Weiß, Magenta. Hölle: Rot, Orange, Gelb, Schwarz.

Die Kathedralen werden beim ersten Start automatisch neu gebaut (Bauplan 4). In einer bestehenden Himmelswelt kann am Rand des eingeebneten Gartens eine kleine Kante zum alten Gelände bleiben; wer es ganz sauber möchte, löscht vorher den Ordner `forgotten_ruins_heaven` (die Insel entsteht dann neu mit sanftem Übergang).

## Neu in 0.10.0-phase6.2c: Kathedralen innen überarbeitet

Vorschau: `docs/kathedralen_vorschau.png` (außen Himmel/Hölle, Grundriss, Langhaus innen, Hochaltar, Lettner).

- **Statuen standen auf dem Kopf:** Die Drehung der Statuenteile wird jetzt schon beim Erscheinen gesetzt (vorher erst danach, und in Chunks ohne Spieler kam sie nicht an). Außerdem wird sie bei jedem Laden eines Chunks aufgefrischt – bereits verdrehte Statuen richten sich dabei von selbst.
- **Gewölbe mit echten Spitzbögen:** Jedes Joch ist ein Kreuzrippengewölbe aus zwei spitzen Tonnen: spitze Gurtbögen (zwei Blöcke stark) quer über das Schiff, Schildbögen an den Wänden, Diagonal- und Scheitelrippen mit Schlussstein. Die Vierungsbögen sind ebenfalls spitz, die Vierung hat ein Sterngewölbe. Himmel: himmelblaue Kappen, weiße Rippen, goldene Schlusssteine, leuchtende Glowstone-Sterne. Hölle: schwarze Kappen, rote Rippen, glühende Pilzlichter.
- **Hell genug:** unsichtbare Lichtblöcke im ganzen Innenraum (Himmel Stufe 15, Hölle 13), dazu Kronleuchter an Ketten (Kerzen, Laternen) in jedem Joch von Mittelschiff, Seitenschiffen, Chor und Querhaus, ein langer Leuchter unter dem Vierungsturm. Im Inneren spawnt dadurch nichts.
- **Löcher geschlossen:** An den vier Ecken der Vierung, wo die Seitenschiffe am Querhaus vorbeilaufen, fehlten Gewölbe und Dach. Dort laufen jetzt die Seitenschiffgewölbe durch, darüber steht die Querhauswand.
- **Lettner und Chorschranken statt dicker Mauern:** Der Lettner ist eine Schauwand mit spitzem Tor (das Kampftor), vergitterten Seitenbögen, Diensten, einer Empore mit Brüstung und Laternen und einer offenen Bogenreihe zum Chor. Die Chorschranken zum Querhaus sind durchbrochen: Gitterfelder zwischen Pfosten, Maßwerkband, Brüstung.
- **Hochaltar:** zwei Stufen, Altartisch mit goldenem Antependium, Kerzen, ein leuchtendes Kreuz (Himmel) bzw. Schädel und Seelenlaterne (Hölle), dahinter ein Retabel mit drei hinterleuchteten Glasfeldern in Goldrahmen, Fialen und Wimperg, Lesepulte und Kandelaber.
- **Mehr Details:** Bündelpfeiler mit Diensten (Mauerblöcke als runde Säulchen), in der Hölle rot gestreift wie in Siena; Triforium als Laufgang mit Säulchen und Brüstung; Obergadenfenster mit Laibungen und Maßwerk; Kirchenbänke aus Birken- bzw. Karmesinholz mit Wangen; Chorgestühl; Fensterbänke; Brüstungen und Laternen auf den Mauerkronen; Wasserspeier und Nischen an den Strebepfeilern; senkrechte Lisenen an Fassade und Türmen; Dächer aus Treppenblöcken – im Himmel grüne Kupferdächer (oxidiert, verändern sich nicht mehr), in der Hölle Tiefenschieferziegel.

Die Kathedralen werden beim ersten Start automatisch neu gebaut (Bauplan Version 3).

## Neu in 0.10.0-phase6.2b: Gotische Kathedralen und Tor-Reparatur

Vorschau: `docs/kathedralen_vorschau.png` (Südost-Ansicht Himmel und Hölle, Grundriss, Westfassade, Längsschnitt).

**Neue Kathedralen** nach echten Vorbildern (Amiens, Chartres, Laon, Reims): ein lateinisches Kreuz, rund 100 × 150 Blöcke groß und bis zu 111 Blöcke hoch, je etwa 170 000 Blöcke. Die alte Rotunde wird beim Start automatisch abgerissen, das Gelände eingeebnet und neu gebaut (Konsole: „Gelände eingeebnet“, dann „fertig: 18 Statuen“).

| Bauteil | Himmel | Hölle |
|---|---|---|
| **Westfassade** (Süden) | drei Portale mit gestuften Archivolten, Tympanon, Trumeau und Wimpergen, Königsgalerie mit Figurennischen, große Rosette (Ø 21), Arkadengalerie, Giebel, Strebepfeiler mit Fialen | dasselbe in Schwarzstein, rote/orange Rosette, Feuer auf den Fialen |
| **Westtürme** | zwei Türme (15 × 15, 70 hoch) mit Lanzettfenstern, Glockengeschoss mit Schallöffnungen, Zinnen, vier Eckfialen und achteckigem Helm mit Krabben und Goldspitze | Dornenkrone mit vier gekrümmten Dornen und Feuer |
| **Langhaus** | Mittelschiff (40 hoch) mit Kreuzrippengewölbe, Bündelpfeiler, Spitzbogenarkaden, Triforium, Obergaden mit Maßwerkfenstern; zwei Seitenschiffe; Strebebögen und Fialen außen; Labyrinth im Boden wie in Chartres, Bänke, Läufer | Seelenlaternen, roter Läufer |
| **Querhaus** | Arme bis 45 Blöcke nach Ost und West, Portale und Rosetten an beiden Enden, Ecktürmchen | |
| **Vierung** | Vierungsturm (Laterne mit Fenstern, Rippengewölbe auf 62–70) mit hohem Helm, Windrose im Boden | Dornenkrone auf dem Vierungsturm |
| **Chor und Arena** | Lettner mit Tor zwischen Langhaus und Chor; dahinter Chor, Vierung, Apsis mit Halbkuppel, Chorumgang und Kapellenkranz (5 Kapellen) – das ist die **Bossarena** | Gitter aus Eisenstäben, Seelenfeuer auf dem Hochaltar |
| **Außen** | Sockel, Freitreppe über die ganze Breite, Vorplatz mit Balustrade, Laternen, zwei Brunnen und zwei Statuen | Lavabecken mit Feuersäulen |

**Statuen:** je 18 – 5 am Hauptportal (Trumeau und Gewände), 6 in den Seitenschiffen, 5 in den Chorkapellen, 2 auf dem Vorplatz.

**Tore („Portale laden nicht mehr“):** Die Umstellung auf den neuen Tempel in 6.1 hat die Tore neu gebaut und dabei die eingesetzten Statuen und den Zustand „offen“ verworfen – das Portal blieb dunkel. Ab jetzt bleiben beim Neubau eingesetzte Statuen und der offene Zustand erhalten (die Statuen stehen danach auf den neuen Sockeln). Außerdem läuft jeder Teil des Plugins (Orte, Statuen, Dimensionen, Tore, Kathedralen) abgesichert: Ein Fehler in einem Teil hält die anderen nicht mehr an und steht einmal mit Stacktrace in der Konsole („Fehler in …“). Wer ein Tor schon verloren hat: `/fr gate open heaven` bzw. `/fr gate open hell`.

## Neu in 0.10.0-phase6.2: Kathedralen und Landschaft (Teil 6.2)

*Der Bauplan unten (Rotunde) ist durch 6.2b ersetzt; Landschaft, Schutz und Befehle gelten weiter.*

Vorschau: `docs/kathedralen_vorschau.png` (Gebäude) und `docs/fassungen_vorschau.png` (Statuen).

Beim Start baut das Plugin in jeder Dimension die Kathedrale auf den Grundriss aus 6.0, in Etappen (6000 Blöcke pro Tick, je Kathedrale rund 70 000 Blöcke, also wenige Sekunden). Die Konsole meldet „Kathedrale in Himmel: … Blöcke, Bau beginnt …“ und danach „… fertig“. Der Zustand steht in `plugins/ForgottenRuins/cathedrals.json`.

| | Himmel | Hölle |
|---|---|---|
| **Baustoffe** | nur weiß: Kalzit, Quarz, weißer Beton, weiße Keramik, Akzente aus Gold | nur schwarz: Schwarzstein, Tiefenschiefer, schwarzer Beton, schwarze Keramik, rote Fenster, weinender Obsidian |
| **Rotunde mit Arena** | runde Halle, innen 40 Blöcke Durchmesser, Mauer 22 hoch, 7 hohe Spitzbogenfenster, darüber eine Kuppel mit 8 goldenen Rippen und Oberlicht, oben eine Laterne mit Goldspitze | dasselbe in Schwarz, Kuppel mit Ziegelrippen, rotes Oberlicht, oben ein Feuer |
| **Arena** | Boden in Ringen und Strahlen, Goldmitte. 6 Säulen als Deckung (keine zwischen Tor und Mitte), Licht an den Kapitellen | Ringe aus Ziegeln, Mitte aus weinendem Obsidian, auf den Säulen brennt Feuer, gedämpftes Licht |
| **Torbogen** | Spitzbogen (7 breit, 11 hoch) zwischen Langhaus und Arena, mit Gitter aus weißen Glasscheiben, das sich im Kampf schließt (6.4) | Gitter aus Eisenstäben |
| **Langhaus** | Mittelschiff mit Spitztonne, Arkaden mit Spitzbögen, Seitenschiffe, Obergaden-Fenster, weißer Läufer mit Goldrand, Laternen | roter Läufer mit schwarzem Rand, Seelenlaternen |
| **Westwerk** | zwei Türme mit spitzem Helm und Goldspitze, Rosette, Spitzbogenportal mit gestufter Laibung | zwei Türme mit Dornenkrone und Feuer, rote Rosette |
| **Außen** | Sockel 3 Blöcke hoch, Freitreppe, Vorplatz mit zwei Statuen und zwei Brunnen, ein Weg zur Ankunft | Vorplatz mit zwei Statuen, zwei Lavabecken mit Feuerkörben, ein Weg zur Ankunft |

**Statuen in den Kathedralen:** je 14 (6 in der Arena zwischen den Fenstern, 6 in den Seitenschiffen, 2 auf dem Vorplatz), alle drei Varianten. Im Himmel Engel in der neuen **Himmelsfassung** (weißer Marmor ohne Risse, feine goldene Säume, Kanten und Haarbänder), in der Hölle Teufel in der neuen **Höllenfassung** (polierter Schwarzstein, glutrote Augen, Krallen und Hornspitzen, wenige glühende Adern). Sie sind Deko: Man kann sie nicht einsammeln (Rechtsklick wechselt die Pose). Dafür hat das Ressourcenpaket zwei neue Texturen und rund 400 neue Modelle (`*_heaven`, `*_hell`).

**Schutz:** In der Kathedrale und auf ihrem Sockel kann man im Überlebensmodus nichts abbauen, bauen oder auskippen, Explosionen lassen sie stehen. So bleibt die Arena für den Bosskampf, wie sie ist. Im Kreativmodus geht alles.

**Landschaft:**
- **Himmel:** 4 Wasserfälle stürzen über die Inselkante (nicht im Süden bei der Ankunft). Tief unten fängt sie je ein Wolkenbecken aus weißer Wolle auf, damit das Wasser nicht ins Nichts läuft.
- **Hölle:** 6 Lavafälle laufen an den Innenseiten der Mauern herunter (Norden, Osten, Westen, nicht an der Südmauer bei der Ankunft).
- Beides wird einmal angelegt, zusammen mit der ersten Kathedrale.

## Neu in 0.10.0-phase6.1: Himmelstor und Höllentor (Teil 6.1)

Je ein **Tor pro Server** in der Hauptwelt. Die Lage würfelt das Plugin beim ersten Start einmal aus (2000–5000 Blöcke vom Spawn, Höllentor mindestens 1500 vom Himmelstor) und speichert sie in `plugins/ForgottenRuins/gates.json`. Der Tempel entsteht, sobald sein Chunk zum ersten Mal geladen wird. Die Konsole meldet „Himmelstor festgelegt …“ und später „Himmelstor gebaut …“.

Gestaltet nach den Vorlagebildern (Vorschau: `docs/tore_vorschau.png`):

| | Himmelstor | Höllentor |
|---|---|---|
| **Oben** | kleine Sandsteinkapelle mit Giebel, gelbem Rosettenfenster und Endstab auf der Spitze. Eingang als Spitzbogen in einem vorgesetzten Rahmen, davor ein Weg aus Steinplatten, Moos und Kies mit zwei Laternenpfosten | rauer Schlund aus Schwarzstein und Tiefenschiefer mit zerklüfteter Oberkante. Rundbogen mit Magma in den Bogensteinen und weinendem Obsidian als Schlussstein, brennende Netherrack-Sockel links und rechts, eine Feuergrube auf dem Dach mit weithin sichtbarer Rauchsäule, Weg aus Seelenerde mit Seelenfeuer und toten Büschen |
| **Treppe** | 3 breit, Sandsteinstufen, Kerzennischen abwechselnd links und rechts | 3 breit, Schwarzsteinstufen, Feuernischen abwechselnd links und rechts |
| **Halle** | 15 × 25, 16 Blöcke tief. Rippengewölbe aus Sandstein mit Glas-Oberlicht und Froschlicht, Pfeiler mit Kapitellen, Gesims, hängende Laternen, Kerzen auf Pfeilersockeln. Boden aus gemischten Steinplatten (Steinziegel, glatter Stein, rissig, bemoost), Mittelweg aus Sandstein | 17 × 31, raue Gruft mit unregelmäßiger Decke und Tropfstein-Zapfen, Basaltsäulen mit Feuerkörben (brennender Netherrack auf Schwarzstein-Pfosten), Seelenlaternen an Ketten, Spinnweben. Boden aus Schwarzstein mit Magma-Rissen und Seelenerde |
| **Portal** | hoher gotischer Spitzbogen (5 breit, 10 hoch) mit gemeißelter innerer und vorgezogener äußerer Laibung in einem rechteckigen Rahmen, goldener Schlussstein. **Offen:** blauer Himmel, drei Wolken ziehen langsam durch, Lichtstrahlen fallen in die Halle | Rundbogen (5 breit, 6 hoch) **oben auf einer breiten Treppe**, deren Kanten brennen. Bogensteine mit glühendem Magma, glühende Schwelle. **Offen:** innen schwarz mit einem Ring aus Glut, Flammen laufen am Bogen entlang, Rauch und Funken quellen heraus |
| **Sockel** | zwei vor dem Portal, einer in der Hallenmitte auf einem runden Podest (gemeißelter Quarz, mit Statue Gold) | zwei auf dem Absatz links und rechts vom Bogen, einer in der Hallenmitte in einem Magma-Ring (gemeißelter Schwarzstein, mit Statue weinender Obsidian) |
| **Rückkehrportal** | derselbe Spitzbogen freistehend in einer Sandsteinwand mit Strebepfeilern und Laternen, Blick zur Ankunft | derselbe Rundbogen in einer rauen Wand, brennende Sockel und Seelenfeuer-Körbe davor |

**Unter der Erde:** Die Halle liegt so tief, dass über ihrem ganzen Grundriss mindestens 4 Blöcke Boden liegen (gemessen am tiefsten Punkt, Wasser zählt nicht). Sichtbar ist nur der Eingang: Das Eingangsgebäude reicht so weit nach hinten, dass es den Teil des Treppenschachts umschließt, der sonst aus dem Hang ragen würde, und bekommt ein Fundament bis zum Boden. Getestet in sechs Geländen (flach, Hang hoch/runter, Tal, Meer, hügelig). Im Meer liegt die Halle unter dem Meeresboden, der Eingang steht auf der Wasseroberfläche, die Treppe ist rundum dicht. In den Tempeln spawnen keine Monster.

**Öffnen:** Rechtsklick mit einer Trophäe (Totem) auf einen Sockel stellt sie dort als Statue auf, mit Blick zum Eingang. Himmelstor: Engelsstatuen, Höllentor: Teufelsstatuen. Jede Variante (v0, v1, v2) genau einmal, Ladungen und Verwahrlosung sind egal. Die Statue ist **verbraucht**: Schlagen sammelt sie nicht ein.
- 1 Statue: Der Rahmen glimmt (goldener bzw. roter Staub), leises Summen.
- 2 Statuen: Licht bzw. Flammen steigen auf, die Portalfläche flackert.
- 3 Statuen: Glocke (Himmel) bzw. Grollen (Hölle), das Portal steht offen.
- Falsche Figur, schon belegter Sockel oder doppelte Variante → Hinweis über der Schnellleiste, nichts passiert.

**Reisen:** Durch die offene Fläche gehen → Ankunftspunkt der Dimension. Dort steht direkt dahinter das **Rückkehrportal** (immer offen), es führt zurück vor das Tor. Nach jeder Reise 3 Sekunden Pause, damit man nicht hin und her springt. Rahmen und Sockel lassen sich nicht abbauen, sprengen oder verschieben, in die Portalöffnungen kann man nichts bauen.

**Schließen** (wird in 6.4 vom gescheiterten Kampf ausgelöst, jetzt schon mit `/fr gate close` testbar): Portal erlischt, die drei Statuen zerfallen zu Staub, die Sockel sind wieder frei. Ein **besiegtes** Tor (6.4) bleibt für immer offen, die Statuen bleiben stehen.

**Karten:** Jede Kirchentruhe hat **10 %** Chance auf eine „Karte zum Himmelstor“ (goldenes Banner) oder „Karte zum Höllentor“ (rotes Banner), zufällig eine der beiden.

**Portalfläche:** aus leuchtenden Block-Displays zusammengesetzt, in Bogenform. Himmel: hellblau mit ziehenden Wolken. Hölle: schwarz mit Magma-Rand.

**Ab 0.10.0-phase6.1c:** neuer Bauplan-Stand 3 (tiefer gelegte Halle, Eingang umschließt den Schacht, Feuer statt Lagerfeuer). Bereits gebaute Tore werden wie unten beschrieben neu gebaut.

**Ab 0.10.0-phase6.1b:** Tore, die mit 6.1 gebaut wurden, baut das Plugin beim nächsten Laden an derselben Stelle im neuen Stil neu (Statuen darauf zerfallen, Sockel sind wieder frei). Die Rückkehrportale werden beim Start neu gebaut.

## Neu in 0.10.0-phase6.0: Himmel und Hölle (Teil 6.0)

Zwei eigene Welten, die das Plugin beim Start anlegt bzw. lädt. Noch ohne Kathedralen und Bosse (folgen in 6.2 bis 6.7). Hinein kommt man durch die Tore (6.1) oder zum Testen mit `/fr dim heaven` bzw. `/fr dim hell`. Vorschau: `docs/dimensionen_vorschau.png`.

| | Himmel | Hölle |
|---|---|---|
| **Welt** | `forgotten_ruins_heaven` (Oberwelt-Umgebung) | `forgotten_ruins_hell` (Nether-Umgebung: kein Himmel, dichter Nebel, Wasser verdampft, Betten explodieren) |
| **Größe** | Weltgrenze 600 × 600 um 0 0 (bis 0.12: 320) | Weltgrenze 600 × 600 = Außenkante der Mauern (bis 0.12: 300) |
| **Gelände** | schwebende Insel (Radius ca. 270, bis 0.12: 135) auf Höhe 100: Blumenwiesen, Kirsch- und Birkenbäume, Teiche, zur Kante hin abgerundet. Unterseite als umgedrehter Kegel mit Felszapfen (Stein, Kalzit, Diorit, Moos). Wolken aus weißer Wolle hoch über und tief unter der Insel. | Kessel auf Höhe 48: Netherrack mit Flecken aus Schwarzstein, Seelenerde, Basalt und Magma, Lavarinnen mit Magma-Ufer, Basaltsäulen, Feuer und Seelenfeuer. Rundherum 8 Blöcke dicke Mauern aus Schwarzstein, Tiefenschiefer und Basalt (ca. 150 hoch, mit Pfeilern und Zinnen), davor ein Geröllhang. |
| **Mitte** | flache Fläche für die Kathedrale (siehe unten) | flache Fläche für die Kathedrale (siehe unten) |
| **Ankunft** | flache Stelle im Süden (0 / 105), Blick zur Mitte, dahinter das Rückkehrportal | flache Stelle im Süden (0 / 110), keine Lava und keine Säulen in der Nähe, dahinter das Rückkehrportal |
| **Licht** | immer Mittag (die Sonne steht still), kein Regen, kein Gewitter | rot und neblig (Biom Karmesinwald) |
| **Stimmung** | Lichtfunken und weiße Asche um die Spieler | Asche, Rauch, Glut |
| **Biom** | Kirschhain (`minecraft:cherry_grove`) | Karmesinwald (`minecraft:crimson_forest`) |

**Grundriss der Kathedralen** (`dimension/terrain/CathedralPlan.java`, gilt für beide Dimensionen): lateinisches Kreuz mit der Westfassade nach Süden. Langhaus |x| ≤ 21 (Strebepfeiler bis 27) von der Fassade (z = 46) bis zur Vierung (z = −2 … −26), Querhaus bis |x| = 45, Chor bis z = −56, dahinter Chorumgang und Kapellenkranz (bis Radius 33), Freitreppe bis z = 50, Vorplatz (49 × 16) bis z = 66. Unter dem Grundriss und 6 Blöcke drumherum ist der Boden flach, bis 18 Blöcke läuft er ins Gelände aus; dort keine Bäume, Teiche, Lavarinnen, Säulen oder Wolken. Die Arena ist der Chor hinter dem Lettner (z = −3): Chor, Vierung und Chorumgang.

**Für beide:** keine natürlichen Mobs (auch keine Tiere). Mobs aus dem Plugin, `/summon` und Spawn-Eier gehen. Nether- und Endportale führen weder hinein noch hinaus, Netherportale lassen sich dort nicht entzünden. Ein Bett oder Seelenanker setzt dort keinen Wiedereinstiegspunkt: Wer stirbt, erwacht in der Oberwelt.

**Absturz im Himmel:** Wer unter Höhe 60 fällt und keinen Block mehr unter sich hat, stirbt sofort („*Spieler* stürzte aus dem Himmel ins Nichts“) und **verliert alles**: Inventar, Rüstung und Erfahrung, auch mit `keepInventory`. Kein Totem, keine Heilige Glocke und kein normaler Elytra-Flug rettet. Wer in der Insel nach unten gräbt, steht auf Fels und ist sicher. Die Rettung durch die Schwingen des Ophanim kommt mit Teil 6.7.

**Eigene Biome** (goldener Himmel, eigene Nebelfarbe) sind bewusst noch nicht drin: Das Biom-Format hat sich mit 1.21.11 geändert („Environment Attributes“), und ein Fehler darin verhindert den Serverstart samt aller Kirchen. Das kommt, sobald 6.0 auf dem Server läuft, als eigener Schritt. Bis dahin sind die Biome in der `config.yml` wählbar (`dimensions.*.biome`).

## Neu in 0.9.1

| Bereich | Änderung |
|---|---|
| **Friedhöfe** | neu gebaut, 35 × 35 statt 23 × 23: geschlossene **Buschmauer** (Hecke) rundherum mit Steintor, **Bäume** (alte Efeu-Eiche, Eichen, schlanke Fichten wie Eiben, tote Bäume), **bessere Gräber** (bemooste Stelen, hohe Grabsteine, Steinkreuze, Grabplatten, bepflanzte Beete, Grabhügel, offene Gräber), Farn und Moos, ein **Geräteschuppen** mit Truhe, **2–3 Truhen** je Friedhof. Vorschau: `docs/friedhoefe_vorschau.png` (mit und ohne Baumkronen). |
| **Engel** | Lichtball fliegt **3 Blöcke pro Sekunde** (vorher 12). |
| **Teufel** | höchstens **2 Skelette** gleichzeitig. |
| **Kleine Statuen** | lösen **kein Blinzeln** mehr aus, haben eigene Stimmen (Putto: Posaunenstoß, Kobold: hässliches Kichern), kratzen leiser, **keine Täuschgeräusche**. Mit Zerfallstrank nehmen sie **doppelten** Schaden. |
| **Totems** | Trophäen wirken jetzt in der **linken oder rechten Hand** und haben **neue Wirkungen** (siehe unten), **3 Ladungen**, dann zerbrechen sie. Kein Rettungs-Totem mehr. |
| **Schwert des Engels** | 7 Angriffsschaden, Angriffsgeschwindigkeit 1. |
| **Schwert und Axt** | **verzauberbar** (außer Reparatur), im Amboss mit einer **Trophäe voll reparierbar** (Eisen geht weiter). |
| **Heilige Glocke** | 60 s, einmal benutzbar. |
| **Verzauberungen** | Blutsauger und Dämonenschlächter nur noch auf **Nahkampfwaffen** (Schwert, Axt, Streitkolben, Speer), nicht auf Bogen/Armbrust. Neu: **Schutz Gabriels** (Schild) und **Beelzebubs Fliegen** (Bogen). |
| **Beute** | Obergrenzen je Ebene für goldene Äpfel und Diamanten, **keine Echoscherben** mehr. |
| **config.yml** | wird beim Start automatisch auf Stand 2 gebracht (neue Standardwerte und Abschnitte). |

## Was drin ist

### Orte
| | |
|---|---|
| **Kirche** | als Datapack-Struktur (`/locate structure forgotten_ruins:ruined_chapel`). Mauern und Dach wieder hell wie in der allerersten Kirche (glatter Sandstein, weiße Keramik, Kalzit, Ziegeldach), bunte Kirchenfenster und Rosette, Keller bleiben dunkel. Seelenfackeln an jedem Treppenabsatz. Schwebende Blöcke entfernt, der Block über dem ersten Treppenabsatz (Kopfstoß beim Hinuntergehen) ist weg. |
| **Katakomben** | gegenüber dem alten Layout gespiegelt: Die **große Halle mit den Statuen** liegt jetzt im Norden, am anderen Ende als der Treppenausgang. Die Statuen stehen mit dem Rücken zur kurzen Nordwand und blicken zum Halleneingang, dahinter ein kaputtes Netherportal, dazwischen die gute Truhe. Je 8 brennende Kerzen um die Sockel, die während des Countdowns nach und nach erlöschen. Die **engen Gänge** (Quergänge mit Grabnischen, Beinhaus, Zellen, ausgetrocknete Gruft) liegen im Süden, wo man aus der Treppe kommt. Ein Weg aus Schwarzsteinziegeln führt vom Treppenausgang durch den Hauptgang bis vor die Statuen. |
| **Truhen** | 2 im Erdgeschoss, 3 in der Gruft, 4 in den Katakomben, dazu die gute Truhe vor dem Portal. Obergrenzen siehe „Beute“. |
| **Waldaltar** | als Datapack-Struktur, sonst wie bisher. |
| **Herz und Sockel** | Vanilla-Blöcke: Herz = verstärkter Tiefenschiefer unter dem Halleneingang der Katakomben bzw. unter der Altartruhe, Sockel = gemeißelter polierter Schwarzstein (Kirche) bzw. gemeißelter Tuff (Altar). Das Plugin verhindert Abbauen, Sprengen und Verschieben. |
| **Gelände** | Der Bauplan legt den ganzen Quader fest (oben Luft, Bodenlücken mit Pflaster, unten Erde und Stein). So bleiben keine Erde, kein Stein und keine Bäume in der Kirche, und es läuft kein Wasser in die Keller. Beim ersten Laden passt das Plugin das Gelände einmal an: **Erdsockel** mit Böschung unter überhängenden Teilen (keine freiliegenden Kellerwände), **Hang abtragen** mit Böschung, wo die Kirche im Berg steckt (bis 24 Blöcke weit, Altar 10), Wasser nur **innerhalb** der Struktur entfernen und außen ein **Ufer** setzen. Verändert werden nur natürliche Blöcke. Die Konsole meldet „Gelände angepasst …“. |
| **Nicht am Wasser** | Kirchen und Altäre entstehen nicht, wenn in der Nähe Fluss, Meer, Strand oder Sumpf liegt. Hinweis: `/locate` kann solche ausgelassenen Orte trotzdem anzeigen, dort steht dann nichts. Das nächste `/locate` mit größerem Abstand findet einen echten. |
| **Erkennung** | Das Plugin findet neue Kirchen und Altäre beim Laden ihrer Chunks, bestimmt die Drehung am Herz und speichert sie in `plugins/ForgottenRuins/sites.json`. |

### Abläufe
- **Kirche:** Betreten der Katakomben → Geräusch, 1-Minuten-Countdown, Kerzen gehen aus → Statuen erwachen (Engel jagt den 1., Teufel den 2. Spieler; allein jagen dich beide). Ziel tot → hilft der anderen oder zerfällt und steht neu auf dem Sockel. Mitternachtsglocke während einer Jagd.
- **Altar:** 20 Blöcke Annäherung → stiller Countdown, Kerzen erlöschen. Truhe geöffnet/abgebaut → noch 5 Sekunden. Statue getötet → Altar für immer erlöst.
- **Nachfüllen:** Truhen füllen sich nach 1 Minecraft-Tag neu (fehlende Truhen und heruntergeworfene Seelenfackeln werden ersetzt), Kerzen brennen wieder.
- **Respawn:** Eine getötete Kirchen-Statue kommt nach 1 Tag wieder.
- **Bett-Regel:** Steht im Bereich der Kirche bzw. des Altars ein Bett, wird weder nachgefüllt noch respawnt.
- **Nicht simulierte Chunks:** Gerät eine jagende Statue außerhalb der Simulationsdistanz, setzt das Plugin sie an den Rand des simulierten Bereichs, auf die Seite ihres Ziels. Statuen laden keine Chunks.

### Statuen (alle Mechaniken aus der Mod 0.3.0)
Sichtprüfung, Bewegung nur ungesehen, Blinzeln mit Satz, 4 Posen, Stille (laufende Musik, Wetter, Umgebung und Tiere werden gestoppt), Steinstaub, Tageslicht-Regel, Berührung = Tod mit eigener Todesmeldung, Teleport ab 50 Blöcken und bei „festgefahren“, Engel lockt, Teufel erschreckt und hinterlässt beim Teleport einen Feuerkreis, Wut unter 30 % (leuchtende Augen als eigenes Display, Sprünge ums Ziel, doppelt so schnelles Blinzeln), Kerzen löschen und Fackeln herunterwerfen, Dunkelheits-Stoß, kein Schlaf, Holztüren öffnen, wartet bei Offline/anderer Dimension.

### Friedhof (Phase 5, neu gebaut in 0.9.1)
Fünf Varianten, je **35 × 35 Blöcke**, das Tor liegt immer im Süden (Vorschau: `docs/friedhoefe_vorschau.png`,
ohne Baumkronen: `docs/friedhoefe_vorschau_ohne_kronen.png`). Alle haben eine geschlossene **Buschmauer** aus Fichten-,
Schwarzeichen- und Azaleenlaub (3 Blöcke hoch) mit einem Steintor, **Bäume**, Farn und Moos zwischen den Gräbern und
einen **Geräteschuppen** mit Truhe.

| Variante | Aussehen | Truhen | Kleine |
|---|---|---|---|
| 0 Alter Waldfriedhof | dichte Reihen bemooster Stelen, alte Schwarzeiche mit Efeu, zwei Eiben neben dem Sockel | 2 (Grab, Schuppen) | 2 |
| 1 Gruftkapelle | Gruftkapelle mit Gittertür und Sarkophagen, Eiben am Weg, Grabplatten und Beete | 3 (Gruft, Grab, Schuppen) | 3 |
| 2 Verwildert | ungleichmäßige Hecke mit Efeu, hohes Gras und große Farne, offene Gräber, umgestürzte Steine, eingefallener Schuppen | 2 | 4 |
| 3 Parkfriedhof | gepflasterte Wege über Kreuz, Heckenbeete mit Steinkreuzen und Blumen, Seelenlaternen an der Kreuzung | 3 (2 Gräber, Schuppen) | 5 |
| 4 Pestgrube | Massengrab aus Knochen, Käfig, Holzkreuze, tote Bäume | 2 | 4 |

Gräber sind gemischt: bemooste Stelen (Mauerblöcke mit Moosteppich), hohe Grabsteine, Steine mit Abdeckplatte,
Steinkreuze auf einem Sockel, umgestürzte Steine. Davor liegen Grabplatten, bepflanzte Beete (Blumen, Moos, Kerzen),
Grabhügel oder offene Gräber.

| | |
|---|---|
| **Wo** | **Neben jeder Kirche**: Nach der Geländeanpassung der Kirche setzt das Plugin einen zufälligen Friedhof an ihre Westseite, auf ihre Bodenhöhe. **Einzeln**: als eigene Struktur in Wäldern, Taigas, Wiesen und Ebenen (seltener als Altäre, nie näher als 8 Chunks an einer Kirche, nicht am Wasser). `/locate structure forgotten_ruins:forgotten_graveyard`. |
| **Mittlere Statue** | eine, Engel oder Teufel (ausgewürfelt, verwahrlost), auf dem Sockel im Norden mit 8 Kerzen. Wer das Gelände betritt, startet den **1-Minuten-Countdown**, die Kerzen erlöschen, dann jagt sie den ersten Spieler. Alles wie in der Kirche: Fähigkeiten, Respawn nach 1 Tag, Bett-Regel. |
| **Kleine Statuen** | 2–5 je nach Variante, auf eigenen Sockeln. Wach 10 s nach dem Betreten, wie in der Kirche. |
| **Truhen** | 2–3 (Grab, Schuppen, Gruft): Knochen, Kerzen, Gold, Eisen, etwas Smaragd, Bücher wie überall. Über alle Truhen eines Friedhofs zusammen höchstens **1 goldener Apfel und 1 Diamant**. Dazu 15 % Zerfallstrank und 30 % Karte zur nächsten Kirche je Truhe. Füllen sich täglich nach. |
| **Gelände** | wie beim Altar: Erdsockel, Hang abtragen, kein Wasser. Die Anpassung lässt benachbarte Orte (die Kirche) unberührt. |
| **Ältere Friedhöfe** | Friedhöfe, die mit 0.9.0 entstanden sind (23 × 23), bleiben wie sie sind und behalten ihren alten Bauplan. Neue entstehen nur in neuen Chunks bzw. an neu gefundenen Kirchen. |

### Kleine Statuen (neu in Phase 4)
Einstiegsgegner mit eigenen Figuren, etwa 1,5 Blöcke hoch:
- **kleiner Engel = Putto**, ein pausbäckiger Kinderengel aus hellem Marmor mit Lockenkopf und kleinen Flügeln. v0 betet, v1 hält eine Posaune.
- **kleiner Teufel = Kobold** aus rotbraunem Stein mit Spitzohren, kurzen Hörnern und orange Augen. v0 hockt, mit Fledermausflügeln, v1 steht mit Dreizack.

Vorschau: `docs/posen_klein_engel_v*.png`, `docs/posen_klein_teufel_v*.png`.

| | |
|---|---|
| **Wo** | Kirche und Friedhof, jede Statue auf einem **eigenen kleinen Sockel** (Puttos: gemeißelte Steinziegel, Kobolde: gemeißelter Tiefenschiefer). Erdgeschoss: 2 Puttos links und rechts vom Apsis-Eingang, Blick ins Schiff. Gruft: 2 Puttos an der Nordwand, 2 Kobolde an der Südwand, sie sehen sich über die Gruft hinweg an. Die Sockel sind wie die großen geschützt. |
| **Aktivierung** | Wer **10 s in der Kirche** ist, weckt kleine Statuen, denen er dann auf **12 Blöcke** nahe kommt (nur auf demselben Stockwerk). Keine Kerzen, kein Countdown, nur ein leises Geräusch. |
| **Leben** | 20 HP (10 Herzen). **Immer verwundbar**, kein Zerfallstrank nötig. Spitzhacke wie bei den mittleren, andere Waffen 50 %. Mit **Zerfallstrank doppelter Schaden**. |
| **Berührung** | kein Sofort-Tod: **3 HP** Schaden (Rüstung zählt), 0,5 Blöcke Reichweite, 3 s Abklingzeit. Nur, wenn gerade niemand hinsieht. |
| **Bewegung** | wie die mittleren: nur ungesehen, Posenwechsel, kleiner Satz, wenn ein Beobachter blinzelt (2 Blöcke). Öffnet Holztüren. Tageslicht-Regel gilt. |
| **Blinzeln** | Kleine Statuen anzustarren lässt **nicht** blinzeln. Nur mittlere Statuen tun das. |
| **Stimme** | Putto: kurzer, hoher Posaunenstoß (Ziegenhorn), Kobold: hässliches, hohes Kichern. Beim Erwachen und alle 5–13 s, solange sie jagen und es nicht Tag unter freiem Himmel ist. Keine Täuschgeräusche (kein Locken, kein Creeper-Zischen, kein Flüstern). |
| **Aufgeben** | Ist das Ziel mehr als **20 Blöcke** weg, tot oder offline, gibt sie auf und läuft (ungesehen) zurück auf ihren Sockel. Kommt sie dort 30 s nicht an, taucht sie dort auf, sobald niemand hinsieht. **Kein Teleport zum Ziel.** |
| **Nicht** | keine Skelette, keine Lichtbälle, keine Abbaulähmung, kein Spuk (Stille, Flüstern, Dunkelheit, Lichter löschen), **kein Leuchten und keine schwarze Aura**. Im Dunkeln sieht man sie nur mit Nachtsicht. |
| **Drop** | 25 % Wurftrank des Zerfalls, 5 Erfahrung. Nur wenn ein Spieler tötet. |
| **Respawn** | nach 1 Minecraft-Tag wieder auf ihrem Platz, wie die mittleren (Bett-Regel gilt). |

Alle Werte stehen in `config.yml` unter `small-statues`. `/fr site` zeigt, wie viele kleine Statuen stehen, jagen oder getötet sind.

### Fähigkeiten der mittleren Statuen (neu in Phase 3)
Alles gilt nur, solange eine Statue **wach** ist (sie jagt, und es ist für sie nicht Tag unter freiem Himmel).

| | |
|---|---|
| **Abbaulähmung** | Das Ziel hat Abbaulähmung I, solange die Statue höchstens 32 Blöcke entfernt ist. In der Kirche haben sie alle Spieler, solange dort eine Jagd läuft. Man gräbt sich also nicht einfach heraus. |
| **Teufel: Skelette** | Sieht ihn niemand an, ruft er alle 20–30 s 1–2 Skelette in 5–9 Blöcken Abstand zum Ziel, an eine Stelle, die gerade niemand sieht (Seelenfeuer, Rauch). Höchstens **2** gleichzeitig. Sie lassen nichts fallen und zerfallen, wenn die Jagd endet oder sie sich 64 Blöcke vom Teufel entfernen. |
| **Engel: Lichtbälle** | Sieht ihn niemand an und hat er freie Sicht, schießt er alle 5–8 s einen Lichtball (bis 24 Blöcke, hält leicht vor). Treffer: 2 Herzen, kurz Langsamkeit II, 5 s Leuchten. Der Ball fliegt **3 Blöcke pro Sekunde**, man kann gut ausweichen. Wände halten ihn auf. Todesmeldung: „wurde vom Licht des Engels getroffen“. |
| **Präsenz: Engel** | Er leuchtet aus sich selbst heraus, umgeben von hellen Funken und weißer Asche. **Deshalb sieht man einen wachen Engel auch im Dunkeln**, er kann sich dort also nicht mehr unbemerkt bewegen. |
| **Präsenz: Teufel** | Er wird fast schwarz und zieht Rauch, schwarzen Staub und Asche hinter sich her. Im Dunkeln bleibt er unsichtbar wie bisher. |

Gut zu wissen: Lichtbälle und Skelette kommen nur, wenn man wegsieht. Wer die Statue im Blick behält, wird nicht beschossen. Alle Werte stehen in `config.yml` unter `abilities`.

### Kampf (neu in Phase 2)
| | |
|---|---|
| **Verwundbar** | mittlere Statuen nur solange der **Wurftrank des Zerfalls** wirkt (2 min, Bröckeln und Staub zeigen es an). Sonst prallt alles ab. Schwäche wirkt nicht mehr. Kleine Statuen sind immer verwundbar, mit Zerfallstrank nehmen sie doppelten Schaden. |
| **Spitzhacke** | Schaden = 1,5 × Angriffsschaden der Spitzhacke + Effizienzstufe (Aufladung und Volltreffer zählen wie üblich). Diamant + Effizienz III: 10,5 pro Schlag, 8 Schläge für 80 Leben. |
| **Andere Waffen** | 25 % ihres normalen Schadens (auch Bögen, Armbrust, Dreizack). |
| **Rüstung** | Statuen haben keine Rüstung mehr (vorher 6), der Schaden ist komplett über die Formel geregelt. |
| **Drop** | nur wenn ein Spieler tötet: 85 % Trophäe (gleiche Figur, Variante, verwahrlost oder nicht), 15 % die Waffe der Figur. Dazu 30 Erfahrung. |
| **Gerettet** | Rettet ein echtes Totem der Unsterblichkeit oder die Heilige Glocke vor der Berührung, weicht die Statue 8–12 Blöcke zurück und ist 3 s harmlos. |

### Beute und Verzauberungen (neu in Phase 2)
| Truhe | zusätzlich zur bisherigen Beute |
|---|---|
| Erdgeschoss (2), Gruft (3) | goldene Äpfel, Diamanten, Wurftrank des Zerfalls (20 % je Truhe, höchstens 2 pro Kirche bis zum nächsten Nachfüllen) |
| Katakomben (4) | mehr goldene Äpfel und Diamanten |
| Gute Truhe | verzauberte goldene Äpfel, Witherskelett-Schädel, Karte zum nächsten Altar (50 %), Heilige Glocke (5 %) |
| Waldaltar | goldene Äpfel, Diamanten, Zerfallstrank (15 %), Karte zur nächsten Kirche (40 %) |
| Friedhof (2–3) | Zerfallstrank (15 %), Karte zur nächsten Kirche (30 %) |

**Obergrenzen je Ebene** (über alle Truhen dieser Ebene eines Ortes zusammen, bis zum nächsten Nachfüllen):

| Ebene | goldene Äpfel | Diamanten |
|---|---|---|
| Kirche, Katakomben (4 Truhen) | 2 | 5 |
| Kirche, Gruft (3 Truhen) | 1 | 2 |
| Kirche, Erdgeschoss (2 Truhen) | 1 | 1 |
| Friedhof (2–3 Truhen) | 1 | 1 |

**Echoscherben** gibt es in keiner Truhe mehr (auch alte, noch ungeöffnete Truhen verlieren sie beim Öffnen).
Die Grenzen stehen in `config.yml` unter `balance.loot.caps`.

Jede Truhe hat eine Chance auf **höchstens ein Buch** mit **Blutsauger** oder **Dämonenschlächter**, Stufe I (häufig) bis III (selten). IV und V gibt es nur, indem man am Amboss zwei gleiche Bücher kombiniert. Beide wirken nur gegen Mobs, schließen sich gegenseitig aus und gehen **nur auf Nahkampfwaffen** (Schwert, Axt, Streitkolben, Speer), nicht auf Bogen oder Armbrust. Nicht im Zaubertisch, nicht beim Händler.

| Stufe | I | II | III | IV | V |
|---|---|---|---|---|---|
| Blutsauger (Leben zurück, Anteil am Schaden) | 2,5 % | 5 % | 10 % | 15 % | 20 % |
| Dämonenschlächter (Bonus gegen feindliche Mobs) | 5 % | 10 % | 15 % | 20 % | 25 % |

**Schutz Gabriels** (Schild) und **Beelzebubs Fliegen** (Bogen), je nur Stufe I. Pro Ort (Kirche, Altar, Friedhof) und
Nachfüllen haben beide je **10 %** Chance, es liegt aber **höchstens ein** solches Buch am Ort (in der Truhe, die zuerst
geöffnet wird). Nicht im Zaubertisch, nicht beim Händler.

| Verzauberung | Wirkung |
|---|---|
| **Schutz Gabriels** (Schild, in der linken oder rechten Hand) | Schädliche Tränke (getrunken, geworfen, Wolke, Trankpfeil) wirken nur **halb so lange**, Sofortschaden aus Wurftränken halb so stark. Außerhalb des Kampfes (6 s weder Schaden genommen noch ausgeteilt) kommt **alle 2 s ein Herz** zurück. |
| **Beelzebubs Fliegen** (Bogen) | Ein getroffenes Wesen wird von Fliegen geplagt: **3 Herzen über 6 s** (ein halbes Herz pro Sekunde), dunkle Partikel und Summen. Ein neuer Treffer startet die Plage neu. |

### Gegenstände (neu in Phase 2)
| | |
|---|---|
| **Wurftrank des Zerfalls** | Wurftrank in Aschgrau. Alle Statuen im Umkreis von 4 Blöcken werden 2 min verwundbar. Wirkt auf nichts anderes, nicht braubar. |
| **Stumpfes Schwert des Engels** (weiß) | **7 Angriffsschaden, Angriffsgeschwindigkeit 1**, +50 % gegen feindliche Mobs. Trifft keine Tiere, Dorfbewohner, gezähmten Tiere und Golems, Spieler schon. |
| **Leichte Axt des Teufels** (schwarz) | 9 Schaden, etwas schneller als eine Eisenaxt, setzt 4 s in Brand. In der Haupthand: Feuerresistenz. |
| Schwert und Axt | **Verzauberbar** am Zaubertisch und im Amboss (auch Blutsauger, Dämonenschlächter), aber **nie mit Reparatur** (Liste in `config.yml` unter `balance.blocked-enchantments`, dort lassen sich weitere sperren). **Reparieren** im Amboss mit einer **Trophäe** (voll repariert, die Trophäe ist danach weg) oder wie üblich mit Eisenbarren. Schwerter und Äxte aus 0.9.0 werden beim Einloggen bzw. am Amboss/Zaubertisch automatisch umgestellt. |
| **Heilige Glocke** (weiß-gold) | Rechtsklick, einmal benutzbar: **60 s** lang sinkt das Leben nicht unter ein halbes Herz, auch nicht bei der Berührung einer Statue. Bossleiste zeigt die Restzeit. |
| **Trophäe / Totem** (Engels- bzw. Teufelsstatue) | Rechtsklick auf einen Block: stellt die Statue in Originalgröße auf, mit Blick zu dir. Rechtsklick auf die Statue = andere Pose, Schlag = einsammeln (die Ladungen bleiben). **Als Totem in der linken oder rechten Hand**, siehe unten. |

**Totems** (wirken in der linken *oder* rechten Hand, je **3 Ladungen**, danach zerbröckelt die Statue):

| | Wirkung | Abklingzeit | während der Abklingzeit |
|---|---|---|---|
| **Engelstotem** | einmal **kein Fallschaden** (ab 2 Herzen Fallschaden, kleinere Stürze kosten keine Ladung) | 3 min | 30 % weniger Fallschaden |
| **Teufelstotem** | bei Feuer- oder Lavaschaden **30 s Feuerresistenz**, damit man durch Lava schwimmen kann | 4 min | 25 % weniger Feuerschaden |

Die Abklingzeit sieht man als graue Überblendung auf dem Item, die Ladungen im Text des Items. Ein Totem rettet nicht
mehr vor dem Tod (dafür gibt es das echte Totem der Unsterblichkeit und die Heilige Glocke).

Die Items sind Vanilla-Items mit eigenem Modell und einer Markierung. Das Plugin verhindert, dass sie im Amboss, in der Werkbank, im Schleifstein oder beim Handel zu gewöhnlichen Items werden. Alle Zahlen lassen sich in `config.yml` unter `balance` ändern.

## Installation

1. Alte Plugin-Version entfernen, `forgotten_ruins-0.15.1.jar` in `plugins/` legen, Server starten.
   **Ab 0.15.0:** neue Diener-Figuren und -Fähigkeiten, Beelzebubs Fliegen, abgenutztes Schwert. Das Ressourcenpaket ändert sich (bei `mode: url` neu hochladen), `balance.yml` Stand 2. Statuen unverändert. Details in `AENDERUNGEN-0.15.md`.
   **Ab 0.14.0:** Ophaniel fliegt (Flughöhen-System), neue Werte unter `bosses.ophaniel.flight` in `balance.yml`. Welten, Ressourcenpaket und config.yml unverändert. Details in `AENDERUNGEN-0.14.md`.
   **Ab 0.13.0:** Himmel und Hölle entstehen neu (600 × 600, Welten `forgotten_ruins_heaven2` / `forgotten_ruins_hell2`), `config.yml` Stand 14, neuer Abschnitt `dimensions` in `balance.yml`. Ressourcenpaket unverändert. Details in `AENDERUNGEN-0.13.md`.
   **Ab 0.10.0-phase6.6b:** neues Beelzebub-Modell im Ressourcenpaket (bei `mode: url` neu hochladen), `config.yml` Stand 9.
   **Ab 0.10.0-phase6.6:** `config.yml` Stand 8 (neue Werte unter `bosses.beelzebub`, alter Faktor und alte Größe werden ersetzt). Das Ressourcenpaket ändert sich (Beelzebub-Modell); bei `mode: url` die neue Zip-Datei hochladen.
   **Ab 0.10.0-phase6.5:** `config.yml` Stand 7 (neue Werte unter `bosses.ophaniel`). Das Ressourcenpaket ändert sich (Ring-Modelle des Ophaniel); bei `mode: url` die neue Zip-Datei hochladen.
   **Ab 0.10.0-phase6.4:** `config.yml` bekommt den Abschnitt `bosses` (Stand 6). Das Ressourcenpaket ändert sich (Namen der Bosse); bei `mode: url` die neue Zip-Datei hochladen. Neue Datei `bosses.json` (besiegte Bosse).
   **Ab 0.10.0-phase6.3:** `config.yml` bekommt den Abschnitt `servants` (Stand 5). Das Ressourcenpaket ändert sich (neue Texte und Todesmeldungen); bei `mode: url` die neue Zip-Datei hochladen. Kathedralen und Welten bleiben, wie sie sind.
   **Ab 0.10.0-phase6.2f:** Kathedralen und Gärten werden noch einmal neu gebaut (Bauplan 6). Tore aus einer alten Welt werden automatisch neu festgelegt.
   **Ab 0.10.0-phase6.2e:** Kathedralen und Gärten werden neu gebaut (Bauplan 5). Optional beide Dimensions-Ordner löschen für sanfte Gartenränder. Ressourcenpaket unverändert.
   **Ab 0.10.0-phase6.2d:** Kathedralen werden neu gebaut (Bauplan 4), im Himmel kommt der Garten dazu (Einebnen dauert dort etwa eine halbe Minute länger). Optional `forgotten_ruins_heaven` löschen für einen sanften Gartenrand. Ressourcenpaket unverändert.
   **Ab 0.10.0-phase6.2c:** Die Kathedralen werden erneut automatisch neu gebaut (Bauplan 3). Ressourcenpaket unverändert.
   **Ab 0.10.0-phase6.2b:** Die Kathedralen werden beim ersten Start automatisch abgerissen und neu gebaut (Gelände wird eingeebnet, dauert rund eine halbe Minute). Welt-Ordner müssen nicht gelöscht werden; wer eine ganz saubere Landschaft rund um den größeren Grundriss möchte, löscht `forgotten_ruins_heaven` und `forgotten_ruins_hell` vorher. Ressourcenpaket unverändert.
   **Ab 0.10.0-phase6.2:** Die Kathedralen entstehen beim ersten Start in den bestehenden Dimensionen (die Welt-Ordner müssen nicht gelöscht werden, der Grundriss ist seit 6.1 flach). Das Ressourcenpaket ist größer geworden (neue Statuen-Fassungen); bei `mode: url` die neue Zip-Datei hochladen.
   **Ab 0.10.0-phase6.1:** Die Lage der beiden Tore wird beim ersten Start festgelegt (`gates.json`), die Rückkehrportale entstehen in den Dimensionen. `config.yml` bekommt den Abschnitt `gates` (Stand 4). Wer 6.0 schon getestet hat: Die Dimensionen haben jetzt den Kathedralen-Grundriss, dafür die Welt-Ordner `forgotten_ruins_heaven` und `forgotten_ruins_hell` löschen.
   **Ab 0.10.0:** Beim ersten Start legt das Plugin die Welten `forgotten_ruins_heaven` und `forgotten_ruins_hell` an (dauert einen Moment). Die `config.yml` bekommt den Abschnitt `dimensions` (Stand 3). Das Ressourcenpaket ändert sich (neue Todesmeldung).
   Eine vorhandene `config.yml` wird beim Start automatisch auf Stand 2 gebracht: Lichtball-Tempo, Skelett-Grenze und
   Glockendauer bekommen die neuen Werte, neue Abschnitte (`totems`, `enchantments`, `balance.loot.caps` usw.) werden ergänzt.
   Das neue Ressourcenpaket verschickt das Plugin selbst (bei `mode: url` die neue Zip-Datei hochladen und den Link aktualisieren).
2. `plugins/ForgottenRuins/config.yml`, Abschnitt `resource-pack`:
   - **`mode: self-host`** (Standard): Port **8164** muss erreichbar sein, `public-address` = eure Server-Adresse.
   - **`mode: url`**: `plugins/ForgottenRuins/forgotten_ruins_resourcepack.zip` mit Direktlink hochladen, Link bei `url` eintragen.
3. Kirchen und Altäre entstehen nur in **neu generierten Chunks**. In einer bestehenden Welt also weit rausfliegen.
   **Ab 0.8.2:** neuer Bauplan (Lücken gefüllt, Sockel der Gruft symmetrisch) und Geländeanpassung. Ältere Kirchen und Altäre bekommen die Geländeanpassung beim nächsten Laden auch, der neue Bauplan gilt nur für neue Chunks.
   **Ab 0.8.1:** Die Kirche hat jetzt Sockel für die kleinen Statuen. Kirchen aus älteren Versionen haben keine. Zum Testen neue Chunks nehmen.
   **Ab 0.6.0:** Die Beute-Tabellen, Blockersetzungen und Verzauberungen sind auf das Datenformat von 26.3 umgestellt (die Phase-1-Dateien nutzten noch das ältere Format). Statuen aus älteren Versionen verlieren beim Laden ihre Rüstung.
   **Ab 0.5.2:** Kirchen, die mit 0.5.1 oder früher entstanden sind, passen nicht mehr zum neuen Bauplan (Herz und Sockel liegen woanders). Zum Testen eine neue Welt oder neue Chunks nehmen und `plugins/ForgottenRuins/sites.json` löschen.

## Testen

Statuen ignorieren Kreativspieler als Ziel, also vorher `/gamemode survival`.

| Befehl | Wirkung |
|---|---|
| `/locate structure forgotten_ruins:ruined_chapel` | nächste Kirche |
| `/locate structure forgotten_ruins:forgotten_shrine` | nächster Altar |
| `/fr locate monastery` | nächstes Kloster (wie `/locate`, ohne Chunk-Suche) |
| `/fr plan monastery` | Kloster hier planen und sofort bauen lassen (Test; Konsole meldet „Neuer Ort: Kloster“) |
| `/fr site adopt` | mit `/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~` gesetztes Kloster als Ort übernehmen (an derselben Stelle eingeben): Statuen, Countdown, Truhen |
| `/fr site maze` | Plan beider Labyrinth-Ebenen des nächsten Klosters im Chat (Truhen, Statuen, Ein- und Ausgänge) |
| `/fr site maze neu` | Labyrinth des nächsten Klosters neu würfeln (Test; nur wenn keine Jagd läuft) |
| `/fr site` | Zustand des nächsten Ortes: Drehung, Countdown, Sockel, Ziele, nächstes Nachfüllen, Bett |
| `/fr site skip` | laufenden Countdown auf 3 s kürzen |
| `/fr site day` | einen Tag vorspulen (Nachfüllen und Respawn fällig) |
| `/fr site refill` | sofort nachfüllen |
| `/fr graveyard <0–4>` | Friedhof 20 Blöcke vor dir aufbauen, Tor zu dir |
| `/locate structure forgotten_ruins:forgotten_graveyard` | nächster einzelner Friedhof |
| `/fr site respawn` | getötete Statuen sofort zurück, Altar nicht mehr erlöst |
| `/fr sites` | alle bekannten Orte |
| `/fr summon engel` / `teufel [variante] [verwahrlost]` | Test-Statue ohne Ort (jagt den nächsten Überlebens-Spieler im Umkreis von 16) |
| `/fr pose 0`–`3`, `/fr calm`, `/fr hunt <spieler>`, `/fr blink`, `/fr info`, `/fr pack`, `/fr remove [all]` | wie in Phase 0 |
| `/fr give decay [anzahl]`, `/fr give sword`, `/fr give axe`, `/fr give bell` | Gegenstände holen |
| `/fr give trophy engel\|teufel [variante] [verwahrlost]` | Trophäe holen |
| `/fr give map church` / `shrine` / `graveyard` / `monastery` | Karte zum nächsten Ort |
| `/fr decay` | nächste Statue wie vom Zerfallstrank getroffen |
| `/fr health <1–80>` | Leben der nächsten Statue setzen (unter 24 = Wut) |
| `/fr cooldowns` | eigene Abklingzeiten zurücksetzen (Totems, Glocke) |
| `/fr give book gabriel` / `/fr give book beelzebub` | Buch mit Schutz Gabriels bzw. Beelzebubs Fliegen |
| `/fr small engel\|teufel [0\|1]` | Putto bzw. Kobold (jagt den nächsten Überlebens-Spieler, kehrt danach an diese Stelle zurück) |
| `/fr ability` | Fähigkeit der nächsten Statue sofort auslösen (Teufel: Skelette, Engel: Lichtball auf dich) |
| `/enchant @s forgotten_ruins:demon_slayer 5` | Verzauberungen direkt testen (Vanilla-Befehl) |
| `/time set 17900` | Mitternachtsglocke testen (während einer Jagd in der Kirche) |
| `/fr debug itemflip` | falls alle Körperteile um 180° verdreht aussehen |
| `/fr cathedral heaven` / `hell` | Zustand der Kathedrale (gebaut, Arena-Boden, Statuen, Lettner-Tor) bzw. Baufortschritt |
| `/fr cathedral heaven tp` / `hell tp` | auf den Vorplatz, Blick zum Portal |
| `/fr cathedral heaven arena` / `hell arena` | in die Mitte der Arena |
| `/fr cathedral heaven gate close` / `open` | Tor im Lettner zur Arena schließen bzw. öffnen (für den Kampf in 6.4) |
| `/fr cathedral heaven rebuild` / `hell rebuild` | Kathedrale neu bauen (Statuen werden ersetzt) |
| `/fr gate heaven` / `/fr gate hell` | Lage und Zustand des Tors (Koordinaten, gebaut, Statuen, offen, Rückkehrportal) |
| `/fr gate tp heaven` / `hell` | vor das Portal (Himmelstor noch nicht gebaut: über die Torstelle; Höllentor: wird erst gebaut, dann noch einmal eingeben) |
| `/fr gate build heaven` / `hell` | Tor hierher verlegen und die Insel nördlich von dir bauen (Höllentor nur im Nether; das alte bleibt als Ruine) |
| `/fr give behemoth` | Statue des Behemoth für den mittleren Sockel des Höllentors (Platzhalter, bis Behemoth fertig ist) |
| `/fr behemoth` | Behemoth im nächsten Nether-Kloster (300 Blöcke) |
| `/fr behemoth start` / `reset` / `unlock` | Kampf beginnen, abbrechen wie eine Niederlage, Sieg zurücknehmen |
| `/fr behemoth attack <axtschlag\|feuer\|stampfer>` / `zerfall` | Angriff sofort auslösen / 60 s verwundbar |
| `/fr behemoth pose <name>` / `posen` | eine Haltung zeigen (Tab ergänzt) bzw. alle nacheinander alle 2 s; beenden mit `/fr behemoth pose wacht` |
| `/fr gate open` / `close` / `reset` `heaven` / `hell` | öffnen ohne Statuen / schließen mit Zerfall / ganz zurücksetzen (auch „besiegt“) |
| `/fr give totemset engel` / `teufel` | alle drei Totems einer Seite |
| `/fr give map heaven` / `hell` | Karte zum jeweiligen Tor |
| `/fr dim heaven` / `/fr dim hell` | direkt an den Ankunftspunkt im Himmel bzw. in der Hölle (die Position in der Oberwelt wird gemerkt) |
| `/fr dim back` | zurück an die gemerkte Stelle (sonst Spawn der Hauptwelt) |
| `/fr dim info` | beide Welten: Name, Spieler, Grenze, Ankunft, Mitte |
| `/fr summon diener engel` / `teufel [0–5]` | Diener 3 Blöcke vor dir (greift den nächsten Spieler im Überlebensmodus an) |
| `/fr diener wave engel` / `teufel <anzahl>` | so viele Diener zufälliger Variante im Kreis um dich (Gruppe „test“) |
| `/fr diener` | alle Diener: Fähigkeit, Ort, Leben, Zustand, Abklingzeit, Ziel, laufende Effekte |
| `/fr diener ability [fähigkeit]` | nächster Diener holt sofort zu seiner (bzw. dieser) Fähigkeit aus, z. B. `shield`, `blink`, `heal_song`, `harm_song`, `whirl`, `plunge`, `slam`, `club_throw`, `potion` |
| `/fr diener remove [all]` | nächsten bzw. alle Diener entfernen |
| `/fr boss` | Zustand beider Kämpfe: Phase oder Welle, Leben, aktueller Angriff, Teilnehmer, besiegt |
| `/fr boss start` | Kampf in dieser Dimension sofort beginnen (ohne Countdown) |
| `/fr boss phase <1–3>` | in eine Phase springen (Leben auf den Anfang der Phase) |
| `/fr boss wave` | sofort die nächste Welle |
| `/fr boss reset` | Kampf zurücksetzen, ohne das Portal in der Oberwelt zu schließen |
| `/fr boss unlock ophaniel` / `beelzebub` | Sieg zurücknehmen, der Boss erscheint wieder (Portal mit `/fr gate reset …`) |
| `/fr boss attack <angriff>` | Boss beginnt sofort einen Angriff. Ophaniel: `leuchtkugeln`, `druckwelle`, `rad`, `lichtsaeulen`, `schutzwirbel`, `blick`, `augen` (auch vor der Freischaltung). Beelzebub: `klauen`, `feuerbaelle`, `zunge`, `fliegen`, `feuerschweif`, `ansturm`, `lavageysire`, `ketten`, `fliegenwolke` |
| `/fr give reward <name>` | Belohnung neu ausgeben: `ophaniel_statue`, `wings`, `eye`, `beelzebub_statue`, `sword`, `heart`. Ein bisheriges Exemplar zerfällt, sobald es auftaucht. |
| `/fr reward` | Stand aller Belohnungen: vergeben?, zuletzt gesehen wo und wann, Kennung; laufende Leuchtbälle, Flammen, Aufwinde |
| `/fr reward restore <name>` | verlorene Belohnung: neues Exemplar in die Belohnungstruhe (altes zerfällt) |
| `/fr reward revoke <name\|all>` | gilt wieder als nie vergeben; die nächste Belohnungstruhe enthält sie, alte Exemplare zerfallen |
| `/fr cooldowns` | setzt auch die Abklingzeiten von Auge und Schwert zurück |

### Checkliste
1. **Kirche finden** und hinfliegen. In der Konsole: „Neuer Ort: church bei …“. `/fr site` zeigt sie.
2. **Aussehen:** helle Mauern und Ziegeldach, bunte Fenster, blaue Fackeln die Treppe runter (ohne Kopfstoß), unten durch die engen Gänge und den Hauptgang bis in die Halle mit Portal und Statuen.
3. **Countdown:** in die Katakomben gehen → Geräusch, Kerzen gehen nacheinander aus, nach 1 min (oder `/fr site skip`) erwachen beide.
4. **Altar:** Truhe unter der rissigen Platte öffnen → 5 Sekunden.
5. **Tod und Rückkehr:** sterben lassen → Statue zerfällt, neue steht auf dem Sockel. Mit Zerfallstrank töten → Sockel bleibt einen Tag leer (`/fr site day`).
6. **Bett-Regel:** Bett in die Kirche stellen, `/fr site day` → `/fr site` zeigt „Bett blockiert“.

### Checkliste Phase 2
1. **Unverwundbar:** `/fr summon engel`, mit Schwert schlagen → Abprall-Geräusch, kein Schaden.
2. **Zerfallstrank:** `/fr give decay`, auf die Statue werfen → Aktionsleiste „1 Statue(n) verwundbar“, die Statue bröckelt. `/fr info` zeigt „Zerfall 120 s“.
3. **Spitzhacke:** Diamantspitzhacke mit Effizienz III (`/enchant @s efficiency 3`), voll aufgeladen schlagen → 8 Treffer. `/fr info` zeigt das Leben.
4. **Andere Waffe:** Diamantschwert → etwa 1,75 pro Treffer.
5. **Drop:** töten → Trophäe oder Waffe, 30 Erfahrung. Mit `/kill` getötet → nichts.
6. **Trophäe:** auf den Boden setzen, Rechtsklick (Pose), Schlag (einsammeln). In die zweite Hand nehmen, `/fr summon teufel`, berühren lassen → Totem-Animation, Statue weicht zurück, Trophäe bleibt, Abklingzeit ist sichtbar.
7. **Heilige Glocke:** `/fr give bell`, Rechtsklick → Bossleiste. Von einer Statue berühren lassen → überlebt mit einem halben Herz.
8. **Schwert/Axt:** Schwert schlägt kein Schaf, Axt zündet Zombies an und gibt in der Hand Feuerresistenz. Amboss mit Verzauberungsbuch → kein Ergebnis.
9. **Beute:** neue Kirche, Truhen öffnen. Zerfallstränke in höchstens zwei der oberen Truhen, Bücher mit Blutsauger/Dämonenschlächter. `/fr site refill`, erneut öffnen.
10. **Karten:** `/fr give map shrine` → rotes X über dem nächsten Altar.

### Checkliste 6.6 (Beelzebub)
1. **Aussehen:** `/fr dim hell`, `/gamemode survival`, `/fr cathedral hell arena`, `/fr boss start` → großer, gebeugter Dämon mit Widderhörnern, glühenden Schlitzaugen, Reißzähnen, zerfetzten Flügeln, Stachelschwanz und langen Klauen. Schreitet mit pendelndem Schwanz, stampft.
2. **Feuer:** mit Teufelsaxt oder Flammenbogen treffen → Schaden, aber er brennt nicht; in Lava stehen lassen → kein Schaden.
3. **Phase 1:** Klauen (nah, Schild blockt), Feuerbälle (Explosion ohne Blockschaden), Zungenpeitsche (zwei rote Zungen schnellen vor, Langsamkeit).
4. **Phase 2** (`/fr boss phase 2`): `/fr boss attack fliegen` → schwarze Schwärme verfolgen dich, zweimal hineinschlagen löst einen auf. `feuerschweif` → Sprint mit Feuerspur. `ansturm` → Kopf runter, scharren, losrennen; hinter eine Säule stellen → er rennt dagegen, „benommen“, Kopf schief, nimmt mehr Schaden.
5. **Phase 3** (`/fr boss phase 3`): `lavageysire` → Risslinien mit Rauch, dann nacheinander Magma-Fontänen. `ketten` → Ketten unter dir, dann zieht dich eine Kette zu ihm; hinter eine Säule gehen oder auf die Kette schlagen → sie zerbricht. `fliegenwolke` → er verschwindet in einer schwarzen Wolke, Blindheit, Summen, nach 6 s taucht er wieder auf.
6. **Freischaltung:** ohne `/fr boss attack` nur die Angriffe der jeweiligen Phase.
7. **Rückkehr:** nach Welle 1 großer Feuerring, danach schneller.
8. **Sieg:** Figur verschwindet, Truhe am Todesort, keine Zombie-Beute.

### Checkliste 6.5 (Ophaniel)
1. **Aussehen:** `/fr dim heaven`, `/gamemode survival`, in die Arena (oder `/fr cathedral heaven arena`, dann `/fr boss start`) → drei goldene Ringe voller Augen, die sich gegeneinander drehen, heller Kern. Bossleiste „Ophaniel, Wächter des Thronwagens – Phase 1“.
2. **Bewegung:** schwebt langsam, hält Abstand, teleportiert sich alle ~16 s mit Lichtblitz.
3. **Leuchtkugeln:** Ringe leuchten auf, dann kommt eine Kugel (Phase 2: zwei, Phase 3: drei).
4. **Druckwelle:** goldene Partikel am Boden, dann ein Lichtring. Springen → kein Schaden; stehen → Schaden und Rückstoß.
5. **Wurftränke:** Schwäche, Gift oder Schaden werfen → keine Wirkung auf ihn.
6. **Phase 2** (`/fr boss phase 2`): `/fr boss attack rad` → äußerer Ring fliegt rollend los und zurück, trifft auf beiden Wegen. `lichtsaeulen` → Kreise unter dir, nach 1,5 s Säule. `schutzwirbel` → Ringe rasen, Pfeile prallen ab, Schwert wirkt.
7. **Phase 3** (`/fr boss phase 3`): `blick` → er sinkt, ein Strahl fegt durch die Arena; hinter einer Säule kein Schaden. `augen` → „Wende den Blick ab!“, dann leuchten alle Augen; wer hinsieht, wird geblendet, wer wegsieht, nicht.
8. **Freischaltung:** in Phase 1 nur Kugeln und Druckwelle, Rad/Säulen/Wirbel erst ab Phase 2, Blick und Augen erst in Phase 3 (ohne `/fr boss attack`).
9. **Rückkehr:** nach Welle 1 große Druckwelle, dann sichtbar schneller.
10. **Sieg:** Ringe verschwinden, Truhe am Todesort, keine Ghast-Beute.

### Checkliste 6.4 (Kampfsystem)
1. **Vorbereitung:** `/gamemode survival`, `/fr give totemset engel`, Himmelstor mit den drei Statuen öffnen und durchgehen (oder `/fr gate open heaven` und `/fr dim heaven`).
2. **Start:** `/fr cathedral heaven tp`, durchs Langhaus in den Chor → 5-Sekunden-Countdown in der Aktionsleiste, dann Gitter im Lettner, Titel „Ophaniel“, Bossleiste in Gelb.
3. **Phase 1 → Welle 1:** Boss auf 2/3 bringen (oder `/fr boss wave`) → er verschwindet mit Partikeln, 3 Diener erscheinen, Bossleiste „Diener: 3 / 3“, zählt beim Besiegen herunter.
4. **Rückkehr:** letzten Diener besiegen → nach 2 s ist der Boss wieder da, mit 2/3 Leben, große Druckwelle, Titel „Phase 2“, spürbar häufigere Angriffe (jetzt auch Schwert).
5. **Welle 2:** bei 1/3 → 6 Diener. Zu zweit → 8.
6. **Kein Schaden während der Welle:** der Boss ist weg; Leben in `/fr boss` bleibt gleich.
7. **Scheitern:** in Phase 2 sterben (oder `/fr dim back`) → Boss und Diener weg, Gitter offen, Nachricht im Chat, in der Oberwelt ist das Portal aus und die Statuen sind zerfallen. Arena erneut betreten → Countdown, Boss mit vollem Leben.
8. **Sieg:** `/fr boss phase 3`, Boss besiegen → Titel „Ophaniel ist besiegt“, Truhe mit Zettel am Todesort, Gitter offen, `/fr gate heaven` zeigt „besiegt, für immer offen“. Arena erneut betreten → kein Countdown.
9. **Hölle:** dasselbe mit `/fr give totemset teufel` in der Hölle; Beelzebub verbrennt nicht in Lava, kommt mit Feuerring zurück.
10. **Neustart:** mitten im Kampf neu starten → kein Boss, Gitter offen, Portal unverändert.
11. **Nochmal:** `/fr boss unlock ophaniel` → der Kampf startet wieder beim Betreten der Arena.

### Checkliste 6.3 (Diener)
1. **Aussehen:** `/gamemode survival`, `/fr summon diener engel 0`, dann `1` und `2`, ebenso `teufel 0`–`2`. Engel weiß-golden und hell, schweben leicht und schlagen mit den Flügeln; Teufel schwarz mit roten Augen, Beine und Arme schwingen beim Laufen. Etwa 2 Blöcke groß.
2. **Kein Erstarren:** Diener ansehen → sie bewegen sich weiter, kein Blinzeln.
3. **Schaden:** mit einem normalen Schwert schlagen → roter Umriss, Treffer-Geräusch, nach einigen Treffern tot, 5 Erfahrung, keine Beute.
4. **Lichtbälle (Engel v0):** hält Abstand, weicht zurück, wenn man näher als 6 Blöcke kommt. Hebt die Hände, dann fliegt ein Lichtball; ausweichen geht.
5. **Druckwelle (Engel v1):** nah herangehen → Arme hoch, goldener Wirbel, dann ein Lichtring, der dich wegstößt (leichter Schaden).
6. **Schwert (Engel v2) / Klauen (Teufel v0):** holen aus und schlagen zu; mit erhobenem Schild kein Schaden.
7. **Feuerkreis (Teufel v1):** auf 5 Blöcke heran → Flammen sammeln sich, dann wächst ein Feuerring nach außen. Im richtigen Moment springen → kein Schaden; stehen bleiben → Schaden und Brennen. Danach kein echtes Feuer am Boden.
8. **Feuerschweif (Teufel v2):** 4–16 Blöcke Abstand → duckt sich, sprintet in gerader Linie los und hinterlässt Feuer, das nach 4 s erlischt. Wer getroffen wird, fliegt zur Seite und brennt. Ist man zu nah, weicht er zurück, um Anlauf zu nehmen.
9. **Immunität:** Teufel in Lava schubsen → kein Schaden. Engel von hoch oben fallen lassen → kein Fallschaden.
10. **Welle:** `/fr diener wave teufel 6` → sechs Teufel im Kreis; `/fr diener` listet sie; `/fr diener remove all` → alle weg.
11. **Neustart:** Server neu starten → keine Diener und keine übrig gebliebenen Körperteile.

### Checkliste 6.2e (Gärten)
1. **Start:** „Gelände eingeebnet“ und „fertig: 36 Statuen“ für beide Dimensionen.
2. **Himmel:** `/fr cathedral heaven tp`, umdrehen → großer Brunnen mit Engel, Parterre, Alleen mit Laternen und Bänken; am Rand Kugel- und Kirschbäume, Promenade mit Engeln, Heckensaum. Brunnen sprudeln.
3. **Hölle:** `/fr cathedral hell tp` → Lavabrunnen mit Teufeln, Riesenpilze mit Ranken, Obelisken mit Seelenfeuer, Nyzel-Rasen mit Mustern.
4. **Laub:** im Himmel fällt nichts ab (auch nach einiger Zeit).

### Checkliste 6.2d (Außen, Garten, Fenster)
1. **Vierungsturm:** von außen ein Achteck mit Fenstern, Wimpergen und Fialen auf einem niedrigen Sockel; innen von der Vierung nach oben → Laternenfenster und Gewölbe.
2. **Seiten:** Wimperge über den hohen Fenstern ragen über die Traufe, Fialen dazwischen; Querhausfassaden mit Portalvorbau und Balkon.
3. **Garten (Himmel):** `/fr cathedral heaven tp`, umdrehen → Brunnen, Beete mit Heckenrauten und Blumen, Allee mit Laternen und Bänken; an den Seiten Formbäume, hinter dem Chor Kirschbaumkranz. Laub fällt nicht ab.
4. **Fenster:** gleiche, symmetrische Muster in allen Fenstern, Rosetten in Ringen.

### Checkliste 6.2c (Kathedralen innen)
1. **Statuen:** alle stehen aufrecht (auch die in den Toren).
2. **Licht:** Langhaus, Chor, Querhaus und Kapellen sind hell, Kronleuchter brennen, im Gewölbe leuchten Sterne.
3. **Gewölbe:** nach oben schauen → spitze Gurtbögen und Rippen statt flacher Balken.
4. **Ecken der Vierung:** vom Seitenschiff Richtung Querhaus gehen und nach oben schauen → geschlossen.
5. **Lettner:** Schauwand mit Tor, Empore oben; `/fr cathedral heaven gate close` → Tor zu. Chorschranken zum Querhaus: Gitter statt Mauer.
6. **Altar:** Stufen, Altartisch, Retabel mit leuchtenden Glasfeldern.

### Checkliste 6.2b (Kathedralen und Landschaft)
1. **Start:** Konsole meldet für beide Dimensionen „Bau beginnt“, „Gelände eingeebnet“ und nach rund einer halben Minute „fertig: 18 Statuen“ (beim allerersten Bau dazu „4 Wasserfälle“ bzw. „6 Lavafälle“). Die alte Rotunde ist weg.
2. **Himmel:** `/fr cathedral heaven tp` → Vorplatz mit Brunnen, Freitreppe, Westfassade mit drei Portalen, Königsgalerie, Rosette, zwei Türmen mit Helm. Hinein: Labyrinth im Boden, Bänke, Arkaden, Triforium, Obergaden, Rippengewölbe, Engel in den Seitenschiffen. Vierung mit Windrose und Laternenturm, Querhaus mit Rosetten.
3. **Arena:** durch das Tor im Lettner → Chor, Apsis mit Hochaltar, Chorumgang, 5 Kapellen mit je einem Engel.
4. **Hölle:** `/fr cathedral hell tp` → dasselbe in Schwarz, rote Fenster, Feuer auf Fialen und Türmen, Dornenkronen.
5. **Lettner-Tor:** `/fr cathedral heaven gate close` → Glasgitter im Tor des Lettners, Arena abgeschlossen. `… gate open` → wieder frei. Hölle: Eisenstäbe. Die Seitendurchgänge in den Seitenschiffen sind immer vergittert.
6. **Statuen:** schlagen → bleiben stehen. Rechtsklick → andere Pose.
7. **Tore:** ein Tor, das vor dem Update offen war, ist offen; eingesetzte Statuen stehen auf den Sockeln. Sonst `/fr gate open heaven`.
8. **Schutz:** im Überlebensmodus Block in der Arena abbauen oder setzen, Wassereimer auskippen → geht nicht. Außerhalb der Kathedrale geht alles.
9. **Wasserfälle:** an die Inselkante (Norden, Osten, Westen) gehen → Wasser stürzt hinunter, tief unten Wolkenbecken.
10. **Lavafälle:** an die Höllenmauern im Norden, Osten und Westen → Lava läuft die Wand herunter.
11. **Weg:** von der Ankunft führt ein Weg bis zum Vorplatz.

### Checkliste 6.1 (Tore)
1. **Start:** Konsole meldet „Himmelstor festgelegt bei …“, „Höllentor festgelegt bei …“ und „Rückkehrportal in Himmel/Hölle bei …“. `/fr gate heaven` zeigt die Lage, Abstand zum Spawn 2000–5000, zwischen den Toren mindestens 1500.
2. **Bau:** `/fr gate tp heaven` → kurz warten, Konsole „Himmelstor gebaut …“. `/fr gate tp heaven` erneut → vor dem Portal in der Halle. Treppe hinauf zur Kapelle, Tür nach Süden. Dasselbe für `hell`: Man landet auf dem Absatz oben vor dem Bogen.
3. **Statuen:** `/fr give totemset engel`, im Überlebensmodus nacheinander auf die drei Sockel stellen → nach der ersten glimmt der Rahmen, nach der zweiten flackert die Fläche, nach der dritten Glocke und offenes Portal. Die Totems sind weg. Statue schlagen → bleibt stehen.
4. **Falsch:** Teufelstotem auf einen Sockel des Himmelstors → Hinweis. Zweimal dieselbe Variante → Hinweis „Es braucht alle drei verschiedenen“.
5. **Reise:** durchs Portal gehen → Himmel, Rückkehrportal direkt hinter dir. Hindurch → wieder vor dem Himmelstor, Blick zum Ausgang.
6. **Schließen:** `/fr gate close heaven` → Fläche aus, Statuen zerfallen zu Staub, Sockel wieder frei. Erneut mit drei Totems öffnen.
7. **Schutz:** Rahmen und Sockel abbauen oder sprengen → geht nicht. Block in die Öffnung setzen → geht nicht.
8. **Karte:** `/fr give map hell` → rotes Banner über dem Höllentor. Kirchentruhen nachfüllen (`/fr site refill`) und öffnen → in etwa jeder zehnten eine Torkarte.
9. **Verlegen:** `/fr gate build hell` auf freiem Feld → neuer Tempel nördlich von dir, `/fr gate hell` zeigt die neue Lage.

### Checkliste 6.0 (Dimensionen)
1. **Start:** Konsole meldet „Dimension Himmel bereit …“ und „Dimension Hölle bereit …“. `/fr dim info` zeigt beide mit Grenze, Ankunft und Mitte.
2. **Himmel:** `/fr dim heaven` → Ankunft auf einer flachen Wiese im Süden, Blick nach Norden. Blumen, Kirschbäume, Teiche, Wolken über dir. Zur Kante gehen und hinuntersehen: Felszapfen, tief unten Wolken, darunter nichts.
3. **Dauertag:** `/time set night` im Himmel → nach spätestens einer Sekunde wieder Mittag. Kein Regen (`/weather rain` bleibt wirkungslos).
4. **Absturz:** Überlebensmodus, ein paar Sachen ins Inventar, von der Kante springen → Tod unter Höhe 60, Meldung „stürzte aus dem Himmel ins Nichts“, nichts fällt herunter, Erfahrung weg. Respawn in der Oberwelt. Mit Totem der Unsterblichkeit in der Hand → rettet nicht.
5. **Graben:** im Himmel in der Mitte senkrecht nach unten graben (unter 60) → nichts passiert, solange Fels unter dir ist.
6. **Hölle:** `/fr dim hell` → Ankunft im Süden, roter Nebel, Asche. Lavarinnen, Basaltsäulen, Feuer. Zur Mauer laufen: Geröllhang, dann senkrechte schwarze Wand bis zur Weltgrenze.
7. **Keine Mobs:** in beiden Welten eine Weile warten → keine Monster, keine Tiere. `/summon zombie` geht trotzdem.
8. **Portale:** in der Hölle ein Netherportal bauen und entzünden → geht nicht. Bett im Himmel → „Hier findest du keine Ruhe.“
9. **Zurück:** `/fr dim back` → an die Stelle in der Oberwelt, von der man aufgebrochen ist.

### Checkliste 0.9.1
1. **Friedhof:** `/fr graveyard 0` … `4` auf einer großen freien Fläche (35 × 35). Hecke rundherum geschlossen, Tor im Süden, Bäume, Schuppen mit Truhe, 2–3 Truhen.
2. **Beute:** Truhen eines Friedhofs öffnen → zusammen höchstens 1 goldener Apfel und 1 Diamant. In einer Kirche (`/fr site refill`) Katakomben-Truhen öffnen → zusammen höchstens 2 Äpfel und 5 Diamanten. Keine Echoscherben.
3. **Lichtball:** `/fr summon engel`, wegdrehen → der Ball kommt langsam (3 Blöcke/s).
4. **Skelette:** `/fr summon teufel`, wegsehen, mehrmals `/fr ability` → nie mehr als 2.
5. **Kleine:** `/fr small engel 1` → Posaune, `/fr small teufel` → Kichern. Lange anstarren → kein Blinzeln. Zerfallstrank werfen → doppelter Schaden.
6. **Engelstotem:** `/fr give trophy engel`, in eine Hand, aus 10 Blöcken springen → kein Schaden, „noch 2 / 3 Ladungen“, Abklingzeit. Gleich noch einmal → 30 % weniger.
7. **Teufelstotem:** `/fr give trophy teufel`, in Lava springen → 30 s Feuerresistenz. Nach 3 Ladungen zerbröckelt es.
8. **Schwert:** `/fr give sword` → Tooltip 7 Schaden, Geschwindigkeit 1. Am Zaubertisch verzaubern, im Amboss mit Reparatur-Buch → kein Ergebnis, mit Schärfe → geht. Beschädigt + Trophäe im Amboss → voll repariert.
9. **Bücher:** `/fr give book gabriel` auf einen Schild, Schild halten, Gifttrank werfen → halbe Dauer. Ohne Kampf heilt alle 2 s ein Herz. `/fr give book beelzebub` auf einen Bogen, Zombie treffen → 6 s lang Schaden. Blutsauger-Buch auf Bogen im Amboss → kein Ergebnis.
10. **Glocke:** `/fr give bell`, Rechtsklick → 60 s, danach ist sie weg.

### Checkliste Phase 5
1. **Neue Kirche:** Konsole meldet „Gelände angepasst …“ und kurz danach „Friedhof (Variante n) an Kirche … angebaut“. Der Friedhof liegt an der langen Westseite, Boden auf gleicher Höhe.
2. **Einzeln:** `/locate structure forgotten_ruins:forgotten_graveyard`, hinfliegen, `/fr site` zeigt „graveyard“.
3. **Alle Varianten:** `/fr graveyard 0` … `4` auf freier Fläche. Statue im Norden, Kerzen, Kleine auf Sockeln, Truhe im Grab.
4. **Ablauf:** Gelände betreten → Geräusch, Kerzen gehen aus, nach 1 min (`/fr site skip`) jagt die mittlere Statue. Kleine werden nach 10 s wach.
5. **Truhe:** öffnen → Beute, manchmal Zerfallstrank oder Karte.

### Checkliste Gelände (0.8.2)
1. Mehrere neue Kirchen und Altäre anfliegen (`/locate`), auch am Hang. Konsole: „Gelände angepasst …“.
2. **Innen:** keine Erde, kein Stein, keine Birken im Schiff, kein Wasser in Gruft und Katakomben.
3. **Hang:** keine freiliegenden Kellerwände (Erdsockel mit Grasböschung), Kirche steckt nicht im Berg (Böschung, bei sehr steilen Hängen eine Kante weiter hinten).
4. **Wasser:** kein großes leeres Viereck mehr im See. Altäre stehen nicht im Wasser.

### Checkliste Phase 4
1. **Aussehen:** `/fr small engel 0`/`1`, `/fr small teufel 0`/`1` → Putto bzw. Kobold, richtige Blickrichtung, Posenwechsel beim Wegsehen, kein Leuchten, keine Aura.
2. **Kratzen:** ansehen → steht still. Wegdrehen → kommt, kratzt 3 HP alle 3 s. Mit Rüstung weniger.
3. **Schaden:** Schwert ohne Zerfallstrank → Schaden (halb). Diamantspitzhacke + Effizienz III → 2 Schläge. Drop: manchmal ein Zerfallstrank.
4. **Aufgeben:** 21 Blöcke weglaufen → sie dreht um und läuft (nur ungesehen) zurück an ihren Platz.
5. **Kirche:** neue Kirche betreten → alle 6 stehen auf Sockeln, keine steckt in einem Block, die Paare stehen spiegelgleich. Nach 10 s und auf 12 Blöcke werden sie wach. Weglaufen → sie kehren auf ihren Sockel zurück. `/fr site` zeigt „Kleine: …“. Getötete kommen nach `/fr site day` wieder.

### Checkliste Phase 3
1. **Abbaulähmung:** `/fr summon teufel`, nachts oder unter Dach → Symbol „Abbaulähmung“, Graben ist langsam. 33 Blöcke weggehen → endet nach etwa 2 s.
2. **Präsenz:** Engel leuchtet weiß mit Funken, Teufel ist schwarz mit Rauch. Tagsüber unter freiem Himmel sind beide wieder grauer Stein.
3. **Engel im Dunkeln:** Licht aus (`/time set midnight` in einer Höhle) → der Engel bleibt sichtbar und bewegt sich nicht, solange man hinsieht.
4. **Lichtball:** Vom Engel wegdrehen → nach einigen Sekunden Glockenspiel-Geräusch, Ball fliegt heran. Seitlich ausweichen. Hinter einer Wand stehen → kein Schuss. `/fr ability` schießt sofort.
5. **Skelette:** Vom Teufel wegsehen → Seelenfeuer, 1–2 Skelette. Mehr als 3 werden es nicht. `/fr calm` → nach höchstens 5 s zerfallen sie.
6. **Kirche:** Während einer Jagd in der Kirche hat jeder darin Abbaulähmung, auch wer nicht gejagt wird.

### Checkliste Phase 6.7 (Belohnungen)
1. **Truhe:** `/fr dim heaven`, `/gamemode survival`, `/fr boss start`, `/fr boss phase 3`, Ophaniel besiegen → Truhe mit Statue, Schwingen und Auge, Namen in Gold. Dasselbe in der Hölle mit Statue, Schwert und Herz in Glutrot. `/fr reward` → alle sechs „zuletzt: Belohnungstruhe“.
2. **Nur einmal:** `/fr boss unlock ophaniel`, Boss erneut besiegen → in der Truhe nur der Zettel „Die Belohnungen sind vergeben“.
3. **Statuen:** Statue des Ophaniel auf den Boden stellen → Ringe drehen sich. Rechtsklick → Augen zu, dann leuchtend. Schlagen → wieder im Inventar (auch im Kreativmodus). Beelzebub: fünf Haltungen per Rechtsklick.
4. **Schwingen:** anlegen, mit Feuerwerk fliegen → keine Haltbarkeit, eigenes Flugbild. Sterben (`/kill` im Überlebensmodus) → nach dem Wiederbeleben wieder angelegt, Aktionsleiste „… sind bei dir geblieben“.
5. **Aufwind:** im Himmel mit angelegten Schwingen von der Insel springen → unter der Insel packt dich ein Aufwind (Wolken, goldene Funken) und setzt dich an der Kante ab, kein Fallschaden. Ohne Schwingen → Tod wie bisher; Auge und Herz im Inventar liegen danach wieder in der Belohnungstruhe.
6. **Auge:** Rechtsklick → langsamer, gerader Leuchtball. Gegen eine Zombiegruppe → Lichtblitz, alle im Umkreis nehmen Schaden. Sofort noch einmal → nichts, Abklingzeit im Inventar sichtbar (3 s).
7. **Schwert:** Zombie schlagen → brennt. Rechtsklick → Feuerspur läuft 14 Blöcke über den Boden, endet an Wänden; Mobs darin brennen, du und andere Spieler nicht.
8. **Herz:** in die zweite Hand → Zombies und Kühe laufen weg, greifen nicht an. Wither nicht. `/fr summon teufel` → steht still, auch nachts. Waldaltar mit Teufel betreten → nichts regt sich. Kirche betreten → Countdown nur 30 s (`/fr site`), der Engel jagt dich, der Teufel einen anderen oder keinen.
9. **Verlust:** Auge in Lava werfen → schwimmt unversehrt. Ins Nichts werfen (Himmelskante) → „… ist in die Kathedrale zurückgekehrt“, liegt in der Truhe.
10. **Kopien:** im Kreativmodus das Auge per Mausrad kopieren → die Kopie zerfällt nach spätestens einer Sekunde. `/fr give reward eye` → das alte Auge (z. B. in einer Truhe) zerfällt beim Öffnen der Truhe.

## Selbst bauen

Voraussetzung: ein beliebiges JDK ab 17, damit `gradlew` startet. Übersetzt wird mit **Java 25** (die Paper-API gibt es seit Build 202 nur noch für Java 25). Ist kein JDK 25 installiert, lädt Gradle beim ersten Build selbst eines herunter.

```bat
gradlew.bat build        :: Windows
./gradlew build          :: macOS / Linux
```

Ergebnis: `build/libs/forgotten_ruins-0.12.0-g.jar`. `gradlew dist` legt Jar und Ressourcenpaket-Zip zusammen in `build/dist/`.

### Modelle, Strukturen und Ressourcenpaket neu erzeugen

```bash
pip install numpy pillow scipy matplotlib nbtlib
python tools/gen_pack.py            # resourcepack/ und src/main/resources/statues.json (inkl. Augen für die Wut)
python tools/gen_pack.py --preview  # zusätzlich docs/posen_<figur>_v<n>.png
python tools/gen_pack.py --finishes # nur docs/fassungen_vorschau.png (Himmels- und Höllenfassung)
python tools/gen_pack.py --living   # nur docs/diener_posen.png (Haltungen der Diener)
python tools/gen_pack.py --beelzebub  # nur docs/beelzebub_vorschau.png (alle Haltungen)
python tools/gen_ophaniel.py --preview  # nur die Ringe des Ophaniel (ruft gen_pack.py sonst selbst auf), Vorschau in docs/
python tools/build_church.py        # Kirche: .nbt (inkl. Sockel der Kleinen), Weltgenerierung, layouts/church.json
python tools/build_shrine.py --plan # Altar: dasselbe, plus Draufsicht als Text
python tools/build_graveyard.py --plan  # Friedhöfe: 5 Bauplaene (35 x 35), Layouts, Weltgenerierung, Draufsicht
python tools/preview_structures.py [--no-canopy]  # isometrische Vorschau der Friedhöfe in docs/
python tools/gen_loot.py            # Beute, Verzauberungen, Tags (Phase 2)
python tools/gen_items.py --preview # nur die Item-Texturen (ruft gen_pack.py sonst selbst auf), Vorschau in docs/
python tools/gen_rewards.py --preview  # nur die Belohnungen (Bilder, Flugbild der Schwingen), Vorschau in docs/
```

- Die Figuren stehen in `tools/gen_models.py`: Engel und Teufel aus der Mod, dazu Putto und Kobold (`putto_*`, `kobold_*`) für die kleinen Statuen.
- Die Posen stehen in `tools/gen_pack.py` (`engel_pose`, `teufel_pose`) als Drehungen von Kopf, Armen und Flügeln.
- Die Haltungen der Diener (bereit, zwei Schritte, Ausholen, Zuschlagen) stehen daneben in `engel_living` und `teufel_living`; sie landen als `living_poses` in `statues.json`.
- Geräusche und Texte liegen in `tools/static/` und werden ins Paket kopiert.

## Wie die Statue technisch aussieht

- **Körper:** Zombie, unsichtbar, stumm, ohne KI-Ziele, verbrennt nicht, wird nicht zum Drowned, verschwindet nicht auf „Friedlich“. Er trägt Figur, Variante, Pose und Ziel in seinen Daten und wird mit der Welt gespeichert.
- **Aussehen:** pro Körperteil ein Item-Display mit eigenem Item-Modell (`forgotten_ruins:statue/<figur>/v<n>/<teil>`). Die Displays werden nicht gespeichert, sondern beim Laden des Chunks neu aufgebaut.
- **Posen:** `statues.json` enthält pro Figur, Variante und Pose eine 4×4-Matrix pro Teil. Das Plugin setzt nur noch die Blickrichtung davor.
- **Teilezahl:** Engel 9–12, Teufel 19–26 Displays pro Statue.

## Projektaufbau

```
src/main/java/de/patrick/forgottenruins/
├── ForgottenRuinsBootstrap.java   meldet das mitgebrachte Datapack an
├── ForgottenRuinsPlugin.java      Start, Tick-Schleife, Befehle
├── FrCommand.java                 /fr
├── Balance.java                   Zahlen aus config.yml (balance)
├── boss/                          Phase 6.4: Bosskämpfe
│   ├── BossManager.java           beide Kämpfe, besiegte Bosse (bosses.json), Schaden an der Phasengrenze, Truhe
│   ├── BossFight.java             Ablauf: Countdown, Phasen, Wellen, Rückkehr, Bossleiste, Scheitern, Sieg
│   ├── ArenaBoss.java             Schnittstelle Boss ↔ Kampf (Phase, Angriffe, Verschwinden, Rückkehr)
│   ├── OphanielBoss.java          Phase 6.5: Ringe, Schweben, Teleport, 7 Angriffe
│   ├── BeelzebubBoss.java         Phase 6.6: Codex-Gigas-Figur, Laufen, 9 Angriffe, Schwärme, Ketten, Geysire
│   ├── ServantBoss.java           Platzhalter-Boss (großer Diener), nur noch falls das Beelzebub-Modell fehlt
│   └── BossConfig.java            Zahlen aus config.yml (bosses)
├── dimension/                     Phase 6.0 und 6.2: Himmel und Hölle
│   ├── CathedralBuilder.java      Plan der gotischen Kathedralen (Westwerk, Langhaus, Querhaus, Vierungsturm, Chor mit Kapellenkranz, Lettner)
│   ├── CathedralManager.java      Bau in Etappen, Statuen, Wasser- und Lavafälle, Schutz, Torbogen für den Kampf
│   ├── DimensionManager.java      Welten anlegen, Grenze, Dauertag, keine Mobs/Portale, Absturz, Stimmung, Reisen
│   ├── HeavenGenerator.java       Chunk-Generator der Insel (Bäume über einen Populator)
│   ├── HellGenerator.java         Chunk-Generator des Kessels
│   ├── DimensionKind.java         Himmel / Hölle
│   └── terrain/                   reine Geländeformen ohne Paper (Noise2D, HeavenShape, HellShape, CathedralPlan), außerhalb testbar
├── gate/                          Phase 6.1: Himmelstor und Höllentor
│   ├── GateManager.java           Lage, Bau beim ersten Laden, Statuen aufstellen, Öffnen, Reisen, Schließen, Karten, Schutz
│   ├── GateBuilder.java           Tempel (Halle, Treppe, Kapelle bzw. Schlund), Bögen, Sockel, Rückkehrportal
│   ├── PortalSurface.java         leuchtende Portalfläche (Himmel mit Wolken, Glutring)
│   └── GateData.java              gespeicherter Zustand (gates.json)
├── item/                          Phase 2: eigene Gegenstände
│   ├── CustomItems.java           Zerfallstrank, Schwert, Axt, Glocke, Trophäe erzeugen und erkennen
│   ├── ItemListener.java          ihre Wirkung, Totems, Blutsauger, Amboss (Reparatur mit Trophäe, gesperrte Verzauberungen)
│   ├── HolyEnchantments.java      Schutz Gabriels (Schild) und Beelzebubs Fliegen (Bogen)
│   └── DecoStatues.java           aufgestellte Trophäen
├── site/                          Orte: Plan, Bau mit der Weltgenerierung, Ablauf, Countdown, Nachfüllen, Schutz
│   ├── WorldgenSites.java         Bau je Chunk (Populator), Anlegen der Orte, tp, locate, plan (Oberwelt und Nether)
│   ├── RasterPlanner.java         Strukturraster, Pläne speichern, Überschneidungen; je Welt OverworldPlanner/NetherPlanner
│   ├── OverworldBuilder.java      Oberwelt: Gelände formen und Vorlage setzen, Säule für Säule
│   ├── NetherBuilder.java         Nether: Gewölbe, Felssockel, Materialsatz, Säule für Säule
│   ├── NetherTerrain.java         Gelände aus dem Rauschen des Weltgenerators (NoiseNetherTerrain, ohne Chunks)
│   ├── SiteConfig.java            Einstellungen der Platzwahl, sperrt die Datapack-Strukturen, gemeinsame Helfer
│   ├── SiteManager.java           speichert sites.json, Ereignisse (Abbauen, Truhe, Tod)
│   ├── Site.java                  Ablauf eines Ortes
│   ├── SiteLocator.java           /locate und Karten ohne Chunk-Suche
│   ├── RuinLoot.java              Beute, die das Datapack nicht kann (Zerfallstrank-Deckel, Glocke, Karten)
│   ├── TreeCleaner.java           angeschnittene Bäume ganz entfernen
│   ├── WaterFilter.java           Wasser-Biome erkennen (Platzwahl, Tore)
│   ├── Placement.java, Layout.java, SiteData.java, SiteType.java, StructureTemplate.java, MazeCarver.java …
├── pack/ResourcePackService.java  Paket kopieren, Prüfsumme, Webserver, Versand beim Beitritt
├── reward/                        Phase 6.7: Belohnungen der Bosse
│   ├── RewardManager.java         Truhe füllen, Wirkung (Auge, Schwert, Herz, Schwingen), Schutz vor Verlust und Kopien
│   ├── RewardRegistry.java        gültige Kennung und letzter Fundort je Belohnung (rewards.json), Heimat-Truhen
│   ├── RewardItems.java           die sechs Gegenstände erzeugen und erkennen
│   ├── RewardEffects.java         Leuchtball, Feuerschweif, Aufwind
│   ├── BossStatues.java           aufgestellte Statuen des Ophaniel (drehende Ringe) und des Beelzebub
│   ├── RewardType.java            die sechs Belohnungen
│   └── RewardConfig.java          Zahlen aus config.yml (rewards)
├── servant/                       Phase 6.3: Diener
│   ├── Servant.java               ein Diener: Displays, Haltungen, Verfolgen, Ausholen, Zuschlagen, Sprint;
│   │                              Phase 4: Schild, Teleport, Lieder, Wirbel, Fliegen, Sturz, Keulenwurf, Tränke
│   ├── ServantManager.java        Erzeugen, Gruppen für die Wellen (6.4), Tick, Schaden, Immunitäten, Tod
│   ├── ServantEffects.java        Lichtbälle, heilige Druckwelle, Feuerkreis, Feuerspur
│   └── ServantOptions.java        Größe, Leben, Fähigkeiten (auch für den Platzhalter-Boss)
└── statue/
    ├── StatueKind.java            Engel / Teufel
    ├── StatueModels.java          liest statues.json
    ├── Statue.java                eine Statue: Displays, Jagd, Satz, Posen, Berührung
    ├── StatueManager.java         alle Statuen, Sicht → Blinzeln → Bewegung, Laden/Entladen
    ├── StatueAbilities.java       Phase 3: Abbaulähmung, Skelette, Lichtbälle, Präsenz-Partikel
    ├── Sight.java                 Sichtprüfung
    └── BlinkTracker.java          Blinzeln pro Spieler
src/main/resources/
├── paper-plugin.yml, config.yml, statues.json
├── layouts/                       wichtige Punkte von Kirche und Altar (Herz, Sockel, Kerzen, Truhen, Glocke)
└── datapack/                      Strukturen, Weltgenerierung, Beute, Todesarten
resourcepack/                      erzeugt von tools/gen_pack.py
tools/                             gen_models.py, gen_pack.py, gen_items.py, gen_loot.py, build_church.py, build_shrine.py, pack_zip.py, static/
docs/                              Posen- und Item-Vorschau
```
