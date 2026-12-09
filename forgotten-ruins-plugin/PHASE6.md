# Forgotten Ruins – Phase 6: Himmel und Hölle

**Spezifikation** · Paper 26.3 · geplant als Version 0.10.0-phase6 · Stand 19.10.2026

**Umsetzungsstand:** 6.0 Dimensionen, 6.1 Tore und 6.2 Kathedralen und Landschaft umgesetzt (0.10.0-phase6.2e, Kathedralen in 6.2b als gotisches lateinisches Kreuz neu gestaltet, in 6.2c innen überarbeitet: Spitzbogen-Rippengewölbe, Licht, Lettner mit Empore, Hochaltar; in 6.2d achteckiger Vierungsturm, Wimperge und Vorbauten außen, Fenster mit Mustern; in 6.2e große runde Gärten (Radius 100) in beiden Dimensionen mit Brunnen, eigenen Riesenbäumen bzw. Riesenpilzen und 18 Statuen außen; 6.0 und 6.1 auf dem Server gebaut) 6.3 Diener (0.10.0-phase6.3) und 6.4 Kampfsystem (0.10.0-phase6.4) 6.5 Ophaniel (0.10.0-phase6.5b) und 6.6 Beelzebub (0.10.0-phase6.6b, Figur in 6.6b neu gestaltet) umgesetzt, 6.7 Belohnungen (0.10.0-phase6.7) umgesetzt. Damit ist Phase 6 vollständig; offen sind nur noch die Punkte in Abschnitt 12.

Wer alle drei Engels- oder alle drei Teufelsstatuen besiegt hat, kann mit ihren Totems ein Portal öffnen. Es führt in eine kleine eigene Dimension, den **Himmel** oder die **Hölle**. In deren Mitte steht eine Kathedrale, und darin wartet ein Boss: **Ophaniel, Wächter des Thronwagens** oder **Beelzebub, Herr der Fliegen**. Jeder Boss existiert pro Server nur einmal.

Mit *Vorschlag* markierte Werte sind Startwerte zum Ausprobieren und kommen in die `config.yml`.

---

## Inhalt

1. [Die Portale](#1-die-portale)
2. [Die Dimensionen](#2-die-dimensionen)
3. [Die Kathedralen](#3-die-kathedralen)
4. [Die Diener](#4-die-diener)
5. [Ophaniel, Wächter des Thronwagens](#5-ophaniel-wächter-des-thronwagens)
6. [Beelzebub, Herr der Fliegen](#6-beelzebub-herr-der-fliegen)
7. [Der Kampf: Ablauf und Phasen](#7-der-kampf-ablauf-und-phasen)
8. [Belohnungen](#8-belohnungen)
9. [Unterphasen (Umsetzungsplan)](#9-unterphasen-umsetzungsplan)
10. [Testbefehle](#10-testbefehle)
11. [Checkliste Phase 6](#11-checkliste-phase-6)
12. [Offene Punkte](#12-offene-punkte)

---

## 1. Die Portale

### Die Portal-Dungeons
Die Portale stehen **fertig gebaut** in zwei getrennten Dungeons. Man baut sie nicht selbst.

| | Himmelstor | Höllentor |
|---|---|---|
| **Anzahl** | **genau einer pro Welt** | **genau einer pro Welt** |
| **Lage** | vom Plugin einmalig festgelegt, *Vorschlag:* 2000–5000 Blöcke vom Spawn, in zufälliger Richtung | wie Himmelstor, mit Mindestabstand zum Himmelstor (*Vorschlag:* 1500 Blöcke) |
| **Bau** | Das Plugin baut den Dungeon, sobald der Chunk zum ersten Mal geladen wird (wie bei Kirche und Friedhof mit Geländeanpassung). | wie Himmelstor |
| **Aussehen** | **kleiner unterirdischer Tempel** im Himmelsstil: oben nur ein schlichter Eingang aus weißem Stein, darunter eine Treppe zu einer hellen Halle aus Kalzit, Quarz und Gold, Licht durch Glas in der Decke, das Portal an der Stirnseite | **kleiner unterirdischer Tempel** im Höllenstil: oben ein Eingang aus Schwarzstein, darunter eine Treppe zu einer düsteren Halle aus Schwarzstein und Tiefenschiefer, Seelenfeuer und Magma, das Portal an der Stirnseite |
| **Größe** | *Vorschlag:* ca. 15 × 20 Blöcke | *Vorschlag:* ca. 15 × 20 Blöcke |
| **Monster** | keine | keine |

**Karten:** Mit **10 % Wahrscheinlichkeit** liegt in einer Kirchentruhe eine Karte. Sie führt **zufällig zu einem der beiden Tore**: **„Karte zum Himmelstor“** oder **„Karte zum Höllentor“**. Das Ziel ist mit einem Symbol in der jeweiligen Farbe markiert (golden bzw. rot).

| | Himmelsportal | Höllenportal |
|---|---|---|
| **Rahmen** | Kalzit und Gold | Tiefenschiefer und weinender Obsidian |
| **Schlüssel** | Engelstotem **v0, v1 und v2** | Teufelstotem **v0, v1 und v2** |
| **Portalfläche** | goldenes Licht (Display-Entity mit eigener Textur), weiße Partikel | glutrotes Licht, Funken und Rauch |
| **Ziel** | Himmel | Hölle |

### Öffnen
- An drei markierten Stellen am Rahmen wird je ein Totem **als Statue aufgestellt** (Rechtsklick, wie beim Aufstellen einer Trophäe).
- Jede der drei Varianten muss genau einmal dabei sein. Die Zahl der Restladungen ist egal.
- **Jede Statue lässt das Portal ein Stück weiter aufleuchten:**
  - 1 Statue: Der Rahmen glimmt, leises Summen.
  - 2 Statuen: Partikel steigen auf, die Portalfläche flackert schwach.
  - 3 Statuen: Glockenklang (Himmel) bzw. Grollen (Hölle), das Portal öffnet sich.
- Die aufgestellten Statuen **sind verbraucht**. Man kann sie nicht wieder einsammeln.

### Schließen
- **Kampf gescheitert** (siehe [Abschnitt 7](#7-der-kampf-ablauf-und-phasen)): Das Portal erlischt, und die drei Statuen zerfallen zu Staub. Für einen neuen Versuch braucht man drei neue Totems.
- **Boss besiegt:** Das Portal bleibt **für immer offen**. Die Statuen bleiben als Deko im Rahmen stehen.

### Rückweg
In jeder Dimension steht am Ankunftspunkt ein **Rückkehrportal**. Es ist immer offen und führt zum Portal in der Oberwelt zurück.

---

## 2. Die Dimensionen

Beide sind eigene Welten mit eigenem Generator und eigenem Biom (über das mitgelieferte Datapack: Himmels- und Nebelfarbe, Partikel, Musik). Eine Weltgrenze hält sie klein.

| | Himmel | Hölle |
|---|---|---|
| **Größe** | ca. 300 × 300 Blöcke (*Vorschlag*) | ca. 300 × 300 Blöcke (*Vorschlag*) |
| **Gelände** | eine große schwebende Insel, darunter endlose Tiefe | geschlossener Kessel, am Rand riesige schwarze Mauern |
| **Aussehen** | paradiesisch: Blumenwiesen, Kirschbäume, Teiche, Wasserfälle über die Inselkante, Wolken aus weißen Blöcken | Lavaströme in Rinnen, Feuer und Seelenfeuer, Basaltsäulen, Magma, Netherrack |
| **Licht und Himmel** | hell, golden, ohne Nebel, immer Tag | rot, rauchig, dichter Nebel |
| **Grenze** | die Inselkante | die Mauern (gleichzeitig die Weltgrenze) |
| **Natürliche Monster** | keine | keine |

**Absturz im Himmel:** Wer von der Insel fällt, stirbt im Nichts und **verliert alles**. Ausnahme: Wer die **Schwingen des Ophanim** trägt, wird von einem Aufwind gerettet, siehe [Belohnungen](#8-belohnungen).

---

## 3. Die Kathedralen

| | Himmel | Hölle |
|---|---|---|
| **Lage** | Mitte der Insel | Mitte des Kessels |
| **Material** | nur weiße Blöcke: Kalzit, Quarz, weiße Keramik, weißer Beton, Akzente aus Gold | nur schwarze Blöcke: Schwarzstein, Tiefenschiefer, schwarzer Beton, rote Fenster |
| **Deko** | Engelsstatuen (alle drei Varianten) | Teufelsstatuen (alle drei Varianten) |
| **Fassung der Deko-Statuen** | **rein und makellos:** strahlend weißer Marmor, ohne Risse, Moos oder abgebrochene Teile, feine goldene Akzente | **makellos, an die Hölle angepasst:** tiefschwarzer, polierter Stein, ohne Risse oder Bruchstellen, glutrote Augen und Akzente |
| **Zugang** | immer offen, keine Glocke nötig | immer offen, keine Glocke nötig |

- Im Inneren liegt die **Bossarena** (*Vorschlag*: runde Halle, ca. 40 Blöcke Durchmesser, hohe Decke, Säulen als Deckung).
- **Grundriss (seit 6.2b, `CathedralPlan.java`):** gotische Kathedrale als lateinisches Kreuz nach Amiens/Chartres/Laon, Westfassade nach Süden: Westwerk mit zwei Türmen (z = 32 … 46), Langhaus mit Seitenschiffen (|x| ≤ 21, Strebepfeiler bis 27), Vierung z = −2 … −26 mit Vierungsturm, Querhaus bis |x| = 45, Chor bis z = −56, Apsis mit Chorumgang und 5 Kapellen, Freitreppe bis z = 50, Vorplatz bis z = 66, Höhe bis 111 Blöcke. **Arena = Chor hinter dem Lettner** (z = −3): Chor, Vierung, Apsis und Chorumgang, Mitte bei 0 / −36. Das Gelände ist darunter flach (vor dem Bau eingeebnet) und hält Bäume, Teiche, Lava, Säulen und Wolken fern. Die Ankunft liegt südlich davon.
- **Beginnt der Kampf**, schließt sich das Tor im Lettner hinter den Spielern (Seitendurchgänge sind immer vergittert). Wer in der Arena ist, gilt als Teilnehmer.
- Die Kathedralen werden per Code gebaut wie Kirche und Friedhof.
- Die Deko-Statuen sind die bestehenden Modelle mit **zwei neuen Texturen** (`_heaven` und `_hell`), neben der normalen und der verwahrlosten Fassung.

---

## 4. Die Diener

Neue, **lebendige** Mobs. Sie sind mittelgroß, haben die Gestalt der bekannten Statuen (je drei Varianten) und werden in der Haltung lebendiger angepasst. Sie bewegen sich richtig und kämpfen. Normale Waffen verwunden sie, Schwäche ist nicht nötig. Sie **erstarren nicht**, wenn man sie ansieht.

**Jeder Diener hat genau eine Fähigkeit:**

| Variante | Engel (Himmel) | Teufel (Hölle) |
|---|---|---|
| **v0** | betender Engel: **schießt Lichtbälle** | Bock-Dämon mit Krallen: **Nahkampf** (Klauen) |
| **v1** | verhüllte Gestalt: **heilige Druckwelle** (stößt Spieler im Umkreis weg, leichter Schaden) | Wasserspeier: **Feuerkreis**, der sich vom Diener aus ringförmig ausdehnt (überspringen oder rechtzeitig Abstand halten) |
| **v2** | Wächter-Engel: **Nahkampf** mit dem Schwert | gefallener Engel: **Feuerschweif** (zieht eine brennende Spur hinter sich her, auf Spieler zu) |

| Wert | |
|---|---|
| Leben | **50 (25 Herzen)** |
| Tempo | etwas schneller als ein Zombie |
| Erscheinen | nur in den Wellen des Bosskampfs, nicht natürlich |
| Beute | keine (oder etwas Erfahrung) |

Die Engel mischen Nah- und Fernkampf. Die Teufel drängen dagegen alle auf kurze Distanz: Klauen, Feuerkreis und Feuerschweif.

**Umsetzung (6.3, `servant/`):**
- **Modell:** die mittleren Figuren in Himmels- bzw. Höllenfassung, auf 80 % verkleinert (ca. 2 Blöcke), alle Teile (keine Bruchstellen), Augen leuchten dauerhaft. Fünf eigene Haltungen je Variante (`living_poses` in `statues.json`, erzeugt von `engel_living`/`teufel_living` in `tools/gen_pack.py`): bereit, Schritt A, Schritt B, Ausholen, Zuschlagen. Engel schweben 0,2 Blöcke über dem Boden und schlagen mit den Flügeln, Teufel laufen mit Bein- und Armschwung (der Wasserspeier hoppelt geduckt). Vorschau: `docs/diener_posen.png`.
- **Ablauf je Angriff:** Ausholen (0,25–0,8 s, Arm hebt sich weich, Partikel als Warnung) → Zuschlagen → kurz in der Schlagpose verharren → weiter verfolgen.
- **Verhalten:** Lichtball-Engel hält 6–12 Blöcke Abstand; Feuerschweif-Teufel weicht zurück, wenn man näher als 4 Blöcke ist, und sprintet dann bis zu 12 Blöcke in gerader Linie (stoppt an Wänden).
- **Feuer** (Feuerkreis, Feuerspur) besteht aus Block-Displays: kein echter Brand. Über den Feuerkreis kann man springen.
- **Schaden** mit eigenen Schadensarten (`servant_holy`, `servant_claw`, `servant_fire`); Schild und Rüstung wirken. Teufel immun gegen Feuer und Lava, Engel gegen Fallschaden.
- **Nicht gespeichert:** Chunk entladen oder Neustart → Diener weg (ein Kampf wird dann ohnehin zurückgesetzt).
- **Für 6.4:** `ServantManager.spawn(ort, seite, variante, ziel, gruppe)`, `count(gruppe)`, `removeGroup(gruppe)`, `onDeath(...)`.
- **Werte** in `config.yml`, Abschnitt `servants`.

---

## 5. Ophaniel, Wächter des Thronwagens

**Aussehen:** „Biblisch korrekter“ Engel. Mehrere ineinander verschachtelte goldene Ringe, die sich unabhängig voneinander drehen und voller Augen sind. Die Augen folgen den Spielern. In der Mitte ein heller Kern aus Licht. Umgesetzt mit Display-Entities und flüssiger Interpolation.

| | |
|---|---|
| **Bewegung** | schwebt langsam umher, teleportiert sich |
| **Fähigkeit** | beschwört Engel-Diener (in den Wellen) |
| **Passiv** | **immun gegen Wurftränke** |
| **Leben** | 400 (*Vorschlag*) |

### Angriffe

Die Angriffe werden **mit den Phasen freigeschaltet**. Die stärksten kommen erst in Phase 3. Was einmal freigeschaltet ist, bleibt.

| Ab Phase | Angriff | Ablauf | Gegenmittel |
|---|---|---|---|
| **1** | **Leuchtkugeln** | Die **Augen auf den Ringen leuchten kurz auf**, dann fliegt eine Kugel auf einen Spieler zu. | ausweichen, Deckung |
| **1** | **Heilige Druckwelle** | Ein Lichtring breitet sich am Boden aus, stößt weg und macht Schaden. | springen oder Abstand |
| **2** | **Das Rad löst sich** | Ein Ring löst sich, rollt bzw. fliegt wie ein Bumerang durch die Arena und kehrt zu ihm zurück. | aus der Bahn gehen, auch auf den Rückweg achten |
| **2** | **Lichtsäulen** | Auf dem Boden leuchten mehrere Kreise auf, nach ca. 1,5 s schlägt eine Lichtsäule von oben ein. | raus aus den Kreisen |
| **2** | **Schutzwirbel** | Die Ringe drehen sich einige Sekunden sehr schnell und **lenken Pfeile und Geschosse ab**. | in den Nahkampf gehen |
| **3** | **Blick des Wächters** | Die Augen eines Rings richten sich aus, ein Lichtstrahl fegt langsam durch die Arena. | hinter Säulen in Deckung |
| **3** | **Alle Augen öffnen sich** | Alle Augen öffnen sich für einige Sekunden. **Wer ihn ansieht**, wird geblendet und nimmt Schaden. Die Umkehrung der Statuen: Hier muss man wegsehen. | bewusst wegsehen |

**Umsetzung (6.5, `boss/OphanielBoss.java`):**
- **Modell:** Drei Ringe aus je einem Item-Display mit eigenem Ring-Modell (`tools/gen_ophaniel.py`: Kreisring aus 112 Quadern, Felge mit 12 Augen). Es gibt drei Fassungen: Augen zu, offen, leuchtend (volle Helligkeit). Die Durchmesser sind 5,2 / 3,8 / 2,6 Blöcke. Jeder Ring kippt um eine eigene Achse und dreht sich zusätzlich um sich selbst (alle 4 Ticks neue Drehung, weich interpoliert). Der Kern ist ein leuchtender Lichtball. Vorschau: `docs/ophaniel_vorschau.png`.
- **Körper:** unsichtbarer Ghast ohne KI und ohne Schwerkraft (Trefferbox 3,2 Blöcke), Ringmitte 2,8 Blöcke über dem Arenaboden.
- **Bewegung:** treibt zu Punkten 7–13 Blöcke vom nächsten Teilnehmer (0,06 / 0,09 / 0,12 Blöcke pro Tick), bleibt in der Arena und teleportiert sich alle 16 / 12 / 6 s.
- **Angriffe** einzeln nacheinander (Pause je Phase aus `bosses.attack-pause-seconds`), nie zweimal derselbe hintereinander:
  - Leuchtkugeln: Augen leuchten 0,6 s, dann 1 / 2 / 3 Kugeln reihum auf die Teilnehmer.
  - Druckwelle: Bodenring bis 9 Blöcke, Sprung weicht aus.
  - Rad: äußerer Ring als Bumerang, bis 18 Blöcke oder bis zur Wand.
  - Lichtsäulen: 1,5 s Warnkreis, dann Säule mit 1,6 Blöcken Radius.
  - Schutzwirbel: 5 s, Geschosse werden zurückgeworfen.
  - Blick: Strahl über 150° in 4 s, Säulen und Wände halten ihn auf, Treffer blenden und entzünden.
  - Augen: 1,2 s Warnung, dann 4 s; „ansehen“ heißt Blickrichtung innerhalb von etwa 35° und freie Sicht.
- **Immun gegen Wurftränke:** Spritz- und verweilende Tränke wirken nicht.
- **Augen folgen den Spielern:** Beim Blick und bei den Leuchtkugeln richtet sich der mittlere Ring auf das Ziel aus.
- **Werte** in `config.yml`, Abschnitt `bosses.ophaniel`.

---

## 6. Beelzebub, Herr der Fliegen

**Aussehen:** nach dem Teufel aus dem **Codex Gigas**: hockende Haltung, grünlicher Kopf mit Hörnern, gespaltene rote Zungen, Krallen an Händen und Füßen, Hermelin-Lendenschurz. Groß, im Stil der bestehenden Teufelsstatuen.

| | |
|---|---|
| **Bewegung** | schnell, läuft herum |
| **Fähigkeit** | beschwört Teufel-Diener (in den Wellen) |
| **Passiv** | **immun gegen Feuer** (Teufelsaxt und Feuerschaden wirken nicht) |
| **Leben** | 400 (*Vorschlag*) |

### Angriffe

Wie bei Ophaniel werden die Angriffe **mit den Phasen freigeschaltet**, die stärksten erst in Phase 3. Neue Angriffe (seit dem Entwurf) sind mit ✦ markiert.

| Ab Phase | Angriff | Ablauf | Gegenmittel |
|---|---|---|---|
| **1** | **Nahkampf** | Krallenhiebe, wenn ein Spieler nah ist | Abstand, Schild |
| **1** | **Feuerbälle** | wirft Feuerbälle auf Spieler | ausweichen, Deckung |
| **1** | ✦ **Zungenpeitsche** | Die gespaltenen roten Zungen (wie im Codex Gigas) schnellen auf mittlere Distanz vor, Schaden und kurz *Verlangsamung*. | aus der Reichweite gehen |
| **2** | **Fliegen** | Schwärme kleiner Fliegen schießen auf Spieler zu und machen Schaden. | wegrennen, Flächenschaden |
| **2** | **Feuerschweif** | zieht eine brennende Spur hinter sich her, auf Spieler zu | aus der Spur gehen |
| **2** | ✦ **Ansturm** | Er senkt den Kopf, scharrt kurz und rennt in gerader Linie los. Trifft er eine Wand oder Säule, ist er **ein paar Sekunden benommen**. | zur Seite springen, ihn gegen eine Säule laufen lassen und dann angreifen |
| **3** | ✦ **Lavageysire** | Der Boden reißt in Linien auf ihn zu bzw. von ihm weg auf, Lava- und Feuerfontänen schießen nacheinander hoch. | den Rissen ausweichen |
| **3** | ✦ **Höllenketten** | Ketten schießen aus dem Boden, packen einen Spieler und **ziehen ihn zu ihm**, direkt in den Nahkampf. | Sichtlinie brechen, Kette mit einem Treffer zerschlagen |
| **3** | ✦ **Fliegenwolke** | Eine Wolke aus Fliegen hüllt ihn ein. Er wird **unsichtbar**, Spieler in der Nähe bekommen *Blindheit* und hören nur das Summen. | Abstand, dem Summen folgen |

**Umsetzung (6.6, `boss/BeelzebubBoss.java`):**
- **Modell (6.6b):** Die erste Codex-Gigas-Figur (Hocke, runder grüner Kopf, weißer Schurz) wirkte wie ein Baby und wurde ersetzt.
  - Jetzt ein großer, gebeugter Dämon mit Bockbeinen, Hufkrallen, Rippen und Rückendornen sowie langen Armen mit Klauen.
  - Am Kopf: Brauenwulst, Schlitzaugen, Reißzähne, Widderhörner und zwei kurze gespaltene Zungen.
  - Dazu zerfetzte Flügel und ein Stachelschwanz. Die Haut ist fast schwarz mit Glutadern, vom Hermelin bleiben Lendenfetzen.
  - Technik: `tools/gen_models.py` `beelzebub`, 9 Haltungen in `beelzebub_living`. Leuchtende Augen als eigenes Display.
  - Größe 1,35-fach (gut 4 Blöcke), Trefferbox 1,3-mal so groß wie die Figur. Vorschau: `docs/beelzebub_nah.png`, `docs/beelzebub_vorschau.png`.
- **Körper:** unsichtbarer Zombie ohne KI, Trefferbox mit derselben Größe, Wegfindung zum nächsten Teilnehmer, Tempo 0,27 / 0,32 / 0,37.
- **Feuerimmun:** Feuer, Lava und heißer Boden wirken nicht, er brennt nie.
- **Angriffe** wie in der Tabelle, nie zweimal derselbe hintereinander. Im Nahkampf nimmt er meist die Klauen.
  - Feuerbälle: eigene Geschosse aus Magma-Displays, Explosion ohne Blockschaden.
  - Zungen: zwei rote Displays, die zum Ziel wachsen.
  - Fliegen: Partikelschwärme, zwei Schläge lösen einen auf.
  - Feuerschweif: Spur aus den Feuer-Displays der Diener.
  - Ansturm: Richtung steht 0,3 s vor dem Losrennen fest; eine Wand oder Säule in Körperhöhe macht ihn 3 s benommen (+50 % Schaden).
  - Lavageysire: Linien alle 1,6 Blöcke, Warnung 0,9 s, Magma-Säule 3 Blöcke hoch.
  - Ketten: Kettenglieder als Block-Displays; brechen durch fehlende Sichtlinie, einen Schlag auf die Kette oder nach 2,5 s; angekommen folgt sofort ein Klauenhieb.
  - Fliegenwolke: Figur ausgeblendet, Blindheit im Umkreis von 9 Blöcken.
- **Werte** in `config.yml`, Abschnitt `bosses.beelzebub`.

---

## 7. Der Kampf: Ablauf und Phasen

### Ablauf

```
 Spieler betritt die Arena  ──►  Lettner-Tor schließt sich, Bossleiste erscheint
           │
           ▼
 Phase 1 (100–67 %)  ──►  Boss träge
           │
           ▼  2/3 Leben erreicht
 Boss teleportiert sich weg (unverwundbar)  ──►  Welle 1: Diener erscheinen
           │                                     Bossleiste: „Diener: 4 / 4“
           ▼  alle Diener besiegt
 Rückkehr mit Wucht  ──►  Phase 2 (67–33 %): schneller, häufigere Angriffe
           │
           ▼  1/3 Leben erreicht
 Boss teleportiert sich weg  ──►  Welle 2: mehr Diener
           │
           ▼  alle Diener besiegt
 Rückkehr mit Wucht  ──►  Phase 3 (33–0 %): am schnellsten und aggressivsten
           │
           ▼
 Boss besiegt  ──►  Belohnungskiste erscheint, wo er stirbt
                   Portal bleibt offen, Boss erscheint nie wieder
```

### Phasen

| | Phase 1 | Welle 1 | Phase 2 | Welle 2 | Phase 3 |
|---|---|---|---|---|---|
| **Leben** | 100–67 % | – | 67–33 % | – | 33–0 % |
| **Boss** | träge | weg, unverwundbar | schneller, aktiver | weg, unverwundbar | am schnellsten; Ophaniel teleportiert viel häufiger, Beelzebub greift fast ununterbrochen an |
| **Neue Angriffe Ophaniel** | Leuchtkugeln, Druckwelle | – | + Rad, Lichtsäulen, Schutzwirbel | – | + Blick des Wächters, Alle Augen öffnen sich |
| **Neue Angriffe Beelzebub** | Nahkampf, Feuerbälle, Zungenpeitsche | – | + Fliegen, Feuerschweif, Ansturm | – | + Lavageysire, Höllenketten, Fliegenwolke |
| **Pause zwischen Angriffen** (*Vorschlag*) | ca. 4 s | – | ca. 2,5 s | – | ca. 1,5 s |
| **Diener** (*Vorschlag*) | – | 3 + 1 je weiterem Spieler | – | 6 + 2 je weiterem Spieler | – |

### Regeln
- **Rückkehr mit Wucht:** Kommt der Boss nach einer Welle zurück, löst er eine **heilige Druckwelle** (Ophaniel) bzw. einen **Feuerring** (Beelzebub) aus.
- **Bossleiste:** zeigt normalerweise das Leben des Bosses, während einer Welle die **verbleibenden Diener**.
- **Wellengröße** steigt mit der Zahl der Spieler in der Arena.
- **Keine Heilung während der Wellen:** Der Boss kehrt mit genau dem Leben zurück, mit dem er verschwunden ist.
- **Gescheitert:** Ist **kein Spieler mehr in der Arena** (alle tot oder geflohen):
  - Der Boss heilt sich voll (Reset auf Phase 1).
  - **Alle Diener verschwinden.**
  - Das Lettner-Tor öffnet sich wieder.
  - Das Portal in der Oberwelt erlischt, die drei Statuen zerfallen.
- **Einmalig:** Ist der Boss besiegt, wird das im Server gespeichert. Er erscheint nie wieder, die Dimension bleibt erreichbar.

**Umsetzung (6.4, `boss/`):**
- **Start:** Ein Spieler im Überleben oder Abenteuer betritt die Arena (`CathedralPlan.inArena`). Nach 5 s Countdown in der Aktionsleiste schließt sich das Lettner-Tor, und der Boss erscheint im Chor vor der Apsis. Verlässt man die Arena im Countdown, bricht er ab.
- **Phasengrenze:** Ein Treffer, der unter 2/3 bzw. 1/3 gehen würde, wird abgefangen. Das Leben steht dann genau auf der Grenze, der Boss verschwindet und die Welle beginnt.
- **Welle:** Diener der eigenen Seite in gemischten Varianten, zufällig in der Arena, nicht direkt neben Spielern. Ihre Ziele sind reihum auf die Teilnehmer verteilt. Die Bossleiste zeigt „Diener: x / y“.
- **Rückkehr** nach 2 s an einer zufälligen Stelle der Arena, mit großer Druckwelle bzw. großem Feuerring. Danach gelten die Fähigkeiten, Pausen und das Tempo der neuen Phase.
- **Gescheitert:** Die Arena ist 2 s leer (Puffer gegen Fehlmessungen).
- **Bossleiste** für alle Spieler bis 90 Blöcke um die Arena-Mitte.
- **Neustart mitten im Kampf:** Der Kampf wird zurückgesetzt (Lettner-Tor auf), das Portal bleibt.
- **Belohnungstruhe:** `BossManager.setRewardFiller(...)` ist der Haken für 6.7, bis dahin liegt ein Zettel darin.
- **Platzhalter-Boss bis 6.5/6.6:** eine 1,5-fache Figur (Engel v0 bzw. Teufel v0) mit Diener-Angriffen. Ophaniel hat Lichtbälle und Druckwelle, ab Phase 2 dazu das Schwert. Beelzebub hat Klauen, ab Phase 2 den Feuerschweif, ab Phase 3 den Feuerkreis. Beelzebub ist schon feuerimmun. Die Wurftrank-Immunität von Ophaniel kommt mit 6.5.
- **Werte** in `config.yml`, Abschnitt `bosses`.

---

## 8. Belohnungen

Wo der Boss stirbt, erscheint eine **Truhe** mit allen drei Belohnungen. Jedes Item gibt es **pro Server nur einmal**.

### Ophaniel

| Item | Wirkung |
|---|---|
| **Statue des Ophaniel** | Deko-Statue mit dem Ring-Modell, aufstellbar wie die Trophäen |
| **Schwingen des Ophanim** | wie eine Elytra, aber **ohne Abnutzung**. Eigenes Flügelmodell, das man im Flug sieht. **Bleiben beim Tod erhalten** (werden aus den Drops entfernt und beim Respawn zurückgegeben). **Rettung im Himmel:** Wer sie trägt und tief unter die Insel fällt (*Vorschlag:* 40 Blöcke unter dem Inselboden), wird von einem Aufwind nach oben getragen und landet an der nächsten Inselkante. |
| **Auge des Ophanim** | Waffe: Rechtsklick schießt einen **Leuchtball**, der **gerade und etwas langsam** fliegt und beim Aufprall **Flächenschaden** macht. **Abklingzeit 3 s**, keine Abnutzung. *Vorschlag:* 6 Schaden im Radius 2,5 Blöcke. |

### Beelzebub

| Item | Wirkung |
|---|---|
| **Statue des Beelzebub** | Deko-Statue nach dem Codex Gigas, aufstellbar wie die Trophäen |
| **Schwert des Beelzebub** | Die Klinge ist eine **Klaue Beelzebubs**. Macht **Feuerschaden**. **Statt zu blocken** schießt ein Rechtsklick einen **Feuerschweif** ab. *Vorschlag:* Abklingzeit 5 s. |
| **Herz des Beelzebub** | Totem für **Hand oder Nebenhand**, ohne Ladungen. **Alle Mobs** in der Nähe haben Angst und **laufen vor dem Träger weg** (*Vorschlag:* Radius 12 Blöcke). **Ausgenommen sind Bosse** (Wither, Wächter, Enderdrache, Ophaniel). **Teufelsstatuen** greifen den Träger **nicht** an. **Engelsstatuen** dagegen umso mehr: Ihr Countdown dauert **nur halb so lang** (30 statt 60 s). |

**Umsetzung (6.7, `reward/`):**
- **Truhe:** `RewardManager` füllt die Belohnungstruhe über `BossManager.setRewardFiller`. Nur was noch nie vergeben wurde, kommt hinein; sonst liegt ein Zettel darin. Der Ort der Truhe ist die „Heimat“ der drei Belohnungen.
- **Einmaligkeit:** Jedes Exemplar trägt eine Kennung (`item_id`). `rewards.json` speichert die gültige Kennung und den letzten Fundort (Spieler, Behälter, aufgestellte Statue, am Boden). Falsche Kennungen, doppelte Kennungen und Kopien, während das Original noch am gemerkten Ort liegt, zerfallen. Geprüft wird jede Sekunde bei allen Spielern (Inventar, Endertruhe, Cursor) und bei jedem Behälter beim Öffnen und Schließen. Fehlt die Datei, wird das erste auftauchende Exemplar übernommen; ist sie kaputt, gilt alles als echt.
- **Verlust:** Liegen gelassene Belohnungen sind unverwundbar, verschwinden nie und leuchten. Unter die Welt gefallen, beim Himmelsabsturz und auf `/fr reward restore` kehren sie in die Heimat-Truhe zurück.
- **Statuen:** Interaction-Anker + gespeicherte Item-Displays wie die Trophäen (`BossStatues`). Ophaniel: Ring-Modelle aus 6.5 auf 40 % (`rewards.statue-scale.ophaniel`), Drehung aus der Serverzeit, alle 4 Ticks interpoliert, nur mit Spieler in 48 Blöcken. Rechtsklick: Augen offen, geschlossen, leuchtend. Beelzebub: Figur aus 6.6b auf 0,75, fünf seiner lebendigen Haltungen.
- **Schwingen:** Elytra mit `equippable`-Asset `forgotten_ruins:ophanim_wings` (Flugbild aus `tools/gen_rewards.py`), unzerbrechlich. Beim Tod aus den Drops genommen, in den Spielerdaten gemerkt, nach dem Wiederbeleben angelegt. Aufwind: Der Absturz-Haken der Dimensionen (`setWingsRescue`) startet einen Aufwind zur nächsten Inselkante (Suche Richtung Inselmitte, `HeavenShape.mask` ≥ 0,14), höchstens 8 s, dann Teleport.
- **Auge:** eigener Leuchtball (Item-Display, Strahlprüfung gegen Blöcke und Wesen), 0,7 Blöcke pro Tick, 40 Blöcke weit, 6 Schaden im Radius 2,5 als indirekte Magie des Schützen, 3 s Abklingzeit.
- **Schwert:** Netheritschwert mit 9 Schaden und Tempo 1,6, verzauberbar, unzerbrechlich. Treffer setzen 6 s in Brand. Rechtsklick: Feuerschweif aus Feuer-Displays, folgt dem Boden, 3 s pro Stück, 3 Schaden alle 0,5 s.
- **Herz:** Mobs im Umkreis 12 bekommen alle 0,5 s ein Fluchtziel und verlieren den Träger als Ziel. Ausgenommen sind Wither, Wärter, Enderdrache, Großer Wächter, alle Wesen des Plugins, eigene Tiere und angeleinte Mobs. Statuen: `StatueManager.spares` (Teufelsstatuen verharren als Stein) und `heartAngelFactor` (Countdown der Orte mit Engelsstatue −50 %, einmal pro Countdown).
- **Spieler** werden von Auge und Feuerschweif nicht getroffen.
- **Werte** in `config.yml`, Abschnitt `rewards`.

---

## 9. Unterphasen (Umsetzungsplan)

| Teil | Inhalt | Abhängig von |
|---|---|---|
| **6.0 Dimensionen** ✔ | Zwei Welten mit Generator, Biome im Datapack, Weltgrenze, Absturz im Himmel, keine natürlichen Monster. *Umgesetzt in 0.10.0-phase6.0, Biome vorerst Vanilla (siehe Offene Punkte).* | – |
| **6.1 Portal-Dungeons und Portale** ✔ | Himmelstor und Höllentor (je einmal pro Welt, Lage festlegen, beim ersten Laden bauen), Karten in Kirchentruhen (10 %, zufällig zu einem der beiden), Statuen aufstellen, stufenweises Aufleuchten, Öffnen, Reisen, Rückkehrportal, Schließen | 6.0 |
| **6.2 Landschaft und Kathedralen** ✔ | Insel und Höllenkessel gestalten, beide Kathedralen (gotisch, 6.2b) mit Arena im Chor und Lettner-Tor, Deko-Statuen in der Himmels- und Höllenfassung | 6.0 |
| **6.3 Diener** ✔ | 6 lebendige Mobs (3 Engel, 3 Teufel), angepasste Modelle, je eine Fähigkeit. *Umgesetzt in 0.10.0-phase6.3.* | – |
| **6.4 Kampfsystem** ✔ | Arena, Teilnehmer, Phasen, Wellen, Bossleiste, Reset, einmaliger Sieg. *Umgesetzt in 0.10.0-phase6.4, Boss als Platzhalter.* | 6.2, 6.3 |
| **6.5 Ophaniel** ✔ | Ring-Modell mit drehenden Augenringen, Bewegung, 7 Angriffe mit Freischaltung je Phase. *Umgesetzt in 0.10.0-phase6.5.* | 6.4 |
| **6.6 Beelzebub** ✔ | Codex-Gigas-Modell, Bewegung, 9 Angriffe mit Freischaltung je Phase, Fliegenschwärme, Ketten. *Umgesetzt in 0.10.0-phase6.6.* | 6.4 |
| **6.7 Belohnungen** ✔ | Truhe, 6 Items mit Modellen, Schutz vor Verlust und Vervielfältigung. *Umgesetzt in 0.10.0-phase6.7.* | 6.5, 6.6 |

---

## 10. Testbefehle

| Befehl | Wirkung |
|---|---|
| `/fr gate heaven` / `/fr gate hell` | Koordinaten des Himmels- bzw. Höllentors anzeigen |
| `/fr gate build heaven` / `hell` | Tempel zum Testen vor dir aufbauen |
| `/fr give map heaven` / `hell` | Karte zum jeweiligen Tor |
| `/fr boss attack <name>` | einen bestimmten Angriff sofort auslösen (✔ seit 6.4 für die Platzhalter-Angriffe) |
| `/fr boss` | Zustand beider Kämpfe (✔ seit 6.4) |
| `/fr give totemset engel` / `teufel` | alle drei Totems einer Seite |
| `/fr dim heaven` / `/fr dim hell` | direkt in die Dimension (✔ seit 6.0, dazu `/fr dim back` und `/fr dim info`) |
| `/fr boss start` | Kampf in der aktuellen Arena starten (✔ seit 6.4) |
| `/fr boss phase <1–3>` | in eine Phase springen (✔ seit 6.4) |
| `/fr boss wave` | sofort die nächste Welle (✔ seit 6.4) |
| `/fr boss reset` | Kampf zurücksetzen (✔ seit 6.4) |
| `/fr boss unlock <ophaniel\|beelzebub>` | Sieg zurücknehmen, damit der Boss wieder erscheint (✔ seit 6.4) |
| `/fr summon diener <engel\|teufel> <0–2>` | einzelnen Diener erzeugen (✔ seit 6.3) |
| `/fr diener wave <engel\|teufel> <anzahl>` | Testwelle im Kreis um dich (✔ seit 6.3) |
| `/fr diener`, `/fr diener ability`, `/fr diener remove [all]` | Diener auflisten, Fähigkeit sofort auslösen, entfernen (✔ seit 6.3) |
| `/fr give reward <name>` | einzelne Belohnung, neu ausgegeben (✔ seit 6.7; ein altes Exemplar zerfällt) |
| `/fr reward`, `/fr reward restore <name>`, `/fr reward revoke <name\|all>` | Stand der Belohnungen, verlorene in die Truhe zurücklegen, als nie vergeben markieren (✔ seit 6.7) |

---

## 11. Checkliste Phase 6

1. **Portal öffnen:** Tor aufsuchen (`/fr gate heaven` bzw. `hell` oder Karte), nacheinander die drei Totems aufstellen. Nach jeder Statue leuchtet es stärker, bei der dritten öffnet es sich. Die Statuen lassen sich nicht wieder einsammeln.
2. **Falsche Statuen:** zwei gleiche Varianten → das Portal öffnet sich nicht.
3. **Dimension:** Ankunft am Rückkehrportal. Himmel hell, Hölle rot und neblig. Weltgrenze bzw. Mauern am Rand. Keine natürlichen Monster.
4. **Absturz im Himmel:** von der Kante springen → Tod, alles verloren. Mit angelegten Schwingen → Aufwind trägt dich zurück an die Kante.
5. **Karte:** Kirchentruhen mehrfach auffüllen (`/fr site refill`) → in etwa jeder zehnten Truhe eine Karte, mal zum Himmels-, mal zum Höllentor. Neue Welt → beide Tore liegen an festen Orten, es entstehen keine weiteren.
6. **Kampfbeginn:** Arena betreten → Lettner-Tor schließt sich, Bossleiste erscheint.
7. **Phase 1 → Welle 1:** Boss auf 2/3 bringen → er verschwindet, Diener erscheinen, Bossleiste zählt die Diener.
8. **Rückkehr:** alle Diener besiegen → Druckwelle bzw. Feuerring, der Boss ist sichtbar schneller.
9. **Welle 2:** bei 1/3 mehr Diener. Zu zweit testen → mehr Diener als allein.
10. **Ophaniel:** Augen leuchten vor jeder Leuchtkugel auf, Wurftränke wirken nicht. In Phase 1 nur Kugeln und Druckwelle, Rad/Lichtsäulen/Schutzwirbel erst ab Phase 2, Blick und „Alle Augen“ erst in Phase 3. Bei „Alle Augen“ wegsehen → kein Schaden.
11. **Beelzebub:** Feuer und Lava schaden ihm nicht. Freischaltung wie oben. Ansturm gegen eine Säule → benommen. Ketten ziehen dich zu ihm. In der Fliegenwolke ist er unsichtbar.
12. **Scheitern:** alle aus der Arena (Tod oder Flucht) → Boss voll geheilt, Diener weg, Portal in der Oberwelt aus, Statuen zerfallen.
13. **Sieg:** Truhe erscheint am Todesort mit drei Items. Portal bleibt offen. Erneuter Besuch → kein Boss.
14. **Schwingen:** fliegen ohne Haltbarkeitsverlust, nach dem Tod wieder im Inventar.
15. **Auge:** gerader, langsamer Leuchtball, Flächenschaden, 3 s Abklingzeit.
16. **Schwert:** Feuerschaden, Rechtsklick → Feuerschweif.
17. **Herz:** Zombies laufen weg, Wither nicht. Teufelsstatue jagt den Träger nicht. Engelsstatue erwacht nach 30 s.

---

## 12. Offene Punkte

- **Eigene Biome:** In 6.0 laufen Himmel und Hölle vorerst mit Vanilla-Biomen (Kirschhain, Karmesinwald). Eigene Biome mit goldenem Himmel und eigener Nebelfarbe brauchen das neue Biom-Format (Environment Attributes seit 1.21.11). Ein Fehler darin verhindert den Serverstart samt aller Kirchen. Kommt als eigener Schritt, sobald 6.0 auf dem Server läuft.
- **Portalflächen:** aus leuchtenden Block-Displays (Himmel mit ziehenden Wolken, Hölle mit Glutring), keine eigene Textur.
- **Kathedralen (6.2/6.2b):** gotisches lateinisches Kreuz (rund 100 × 150 Blöcke, ~170 000 Blöcke je Bau), Arena im Chor hinter dem Lettner mit Tor (`setGate`), je 18 Statuen in Himmels- bzw. Höllenfassung, Schutz im Überlebensmodus. Wasserfälle mit Wolkenbecken im Himmel, Lavafälle an den Höllenmauern.
- **Zahlen:** Leben der Bosse, Schaden, Radien, Lage der Tore und Größe der Tempel sind Startwerte und werden beim Testen angepasst.
