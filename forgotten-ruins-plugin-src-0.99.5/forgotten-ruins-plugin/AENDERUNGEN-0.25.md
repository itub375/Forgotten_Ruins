# Forgotten Ruins 0.25.1 – Schwert bleibt in der Hand

Stand 27.10.2026 · baut auf 0.25.0 auf. Ressourcenpaket **unverändert** (das von 0.25.0 bleibt). Bestehende Welt geht.

## Was sich ändert

**Beim Haltungswechsel bleiben Schwert und Schild fest in der Hand.** Vorher löste sich der Griff von der Faust, und das Schwert drehte sich manchmal durch den Körper.

Ursache: Jedes Körperteil ist ein eigenes Item-Display. Der Client blendet jedes davon für sich über, dreht dabei um die Mitte des Teils und schiebt geradlinig. Er weiß nicht, dass das Schwert an der Hand hängt und die Hand am Arm. Außerdem zerlegt er jede Matrix selbst in zwei Drehungen, und diese Zerlegung ist nicht eindeutig. Springt sie zwischen zwei Haltungen, nimmt die Überblendung einen Umweg, und das Teil dreht sich durch den Körper. Nachgerechnet: bis zu **0,7 Blöcke** Abstand zwischen Griff und Faust mitten im Wechsel (z. B. ausholen → zuschlagen).

Jetzt rechnet das Plugin die Überblendung selbst **über das Skelett**: Jedes Gelenk (Schulter, Ellbogen, Handgelenk mit Schwert) dreht relativ zu seinem Elternteil, die Kette wird jeden Tick neu verknüpft. Gesendet wird pro Tick ein kleiner Schritt, mit fertig zerlegter Drehung, sodass der Client nichts mehr raten muss. Die Bewegung fährt sanft an und bremst sanft ab. Ein Wechsel dauert beim Testbefehl 10 Ticks (0,5 s).

## Technisches

- `tools/gen_pack.py`: neuer Abschnitt `rig` in `statues.json` für Michael: Elternteil je Teil, je Haltung Drehung (Quaternion) und Versatz relativ zum Elternteil, dazu fester Vor- und Nachsatz je Teil. Gegenprobe beim Erzeugen: die Kette ergibt genau die bisherigen Haltungsmatrizen.
- Neu `statue/Rig` (liest das Skelett). `StatueModels.rig("michael")`.
- `MichaelFigure`: Überblendung im Plugin (`tick()` jeden Tick, Slerp je Gelenk, Smoothstep), Senden als `Transformation` (Verschiebung, Drehung, Größe) statt Matrix, Vorzeichen der Drehung stetig. Ohne `rig` (alte `statues.json`) wie 0.25.0.
- `Site` ruft die Figur jeden Tick auf.

## Geprüft

- Abstand Griff ↔ Faust in allen 90 Haltungswechseln: vorher bis 0,7 Blöcke, jetzt höchstens **0,006 Blöcke** (mit dem echten JOML gerechnet, wie im Plugin). Mit der Restüberblendung des Clients zwischen zwei Ticks höchstens 0,05 Blöcke (unter einem Pixel).
- Java-Zerlegung ergibt dieselben Matrizen wie die Haltungen aus 0.25.0 (Abweichung 0,000001).
- Gegen die echte Paper-API übersetzt. Geändert: MichaelFigure, Site, StatueModels, neu Rig.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. `/fr michael posen`: Bleiben Schwert und Schild jetzt bei jedem Wechsel in der Hand?
2. Wirkt die Bewegung flüssig, oder ruckelt sie (je Tick ein Schritt)?
3. Sind 0,5 s pro Wechsel angenehm, oder lieber schneller/langsamer? Im Kampf bekommt jeder Angriff ohnehin eigene Zeiten.

---

# Forgotten Ruins 0.25.0 – Michael, Schritt 1: Modell und Haltungen

Stand 27.10.2026 · baut auf 0.24.2 auf. **Neues Ressourcenpaket.** Neue Welt (oder selbst gesetztes Kloster mit `/fr site adopt`).

Michael kommt wie das Kloster Schritt für Schritt:

| Schritt | Inhalt | Version |
|---|---|---|
| **1 · Aussehen** | Modell, Statue auf dem Sockel, alle Kampfhaltungen zum Ansehen | **0.25.0** |
| 2 · Kampf | Erwachen beim Betreten der Treppe, Eingang schließt sich, Schwertschlag, Heilige Druckwelle, Schildblock, Reset bei Niederlage | – |
| 3 · Belohnung | Karte zum Himmelstor, Engelsschwert, eigene Statue, Bonusloot; Schwert nicht mehr von normalen Statuen | – |

## Kampfregeln (entschieden 24.10.2026, für Schritt 2)

- Betritt ein Spieler die **Treppe in die Arena**, schließt sich der Eingang und Michael erwacht.
- **Keine Phasen:** gleichbleibendes Tempo über den ganzen Kampf.
- Angriffe: **Schwertschlag**, **Heilige Druckwelle**, **Schildblock** (blockt Treffer von vorn, man muss um ihn herum).
- Wie in der Roadmap: bewegt sich frei (auch beim Hinsehen), kein Teleport, bleibt in der Halle, verwundbar nur unter Trank des Zerfalls, volle Heilung und zurück auf den Sockel, wenn niemand mehr in der Arena ist.

## Was sich ändert

**Michael steht auf seinem Sockel in der Bosshalle.** Steinerner Engelsritter in Plattenrüstung: Lockenkopf mit Stirnreif, Kreuz auf der Brust, Umhang, Panzerrock, große Federflügel, Langschwert rechts, Dreieckschild mit Kreuz links. Gut 3,3 Blöcke bis zum Scheitel, mit Flügeln knapp 4 (`michael.scale` in `balance.yml`).

Als Statue hält er Wache: Schwert mit der Spitze vor sich am Boden, Schild an der Seite, Kopf gesenkt, Flügel angelegt. Er tut noch nichts und hat keine Trefferbox.

**Zehn Haltungen** für den Kampf (Vorschau `docs/michael_posen.png`, Statue `docs/michael_statue.png`):

| Haltung | wofür |
|---|---|
| bereit | Grundhaltung im Kampf |
| schritt_a / schritt_b | Laufen |
| ausholen / zuschlagen | Schwertschlag (Hieb schräg von oben) |
| schild | Schildblock: Schild hoch vor Brust und Gesicht, geduckt |
| aufladen / druckwelle | Heilige Druckwelle: Schwert zum Himmel, dann kniend in den Boden gerammt |
| erwachen | Aufrichten mit weit geöffneten Armen und Flügeln |
| wacht | Statue auf dem Sockel |

Dazu leuchtende Augen (gold-weiß) und eine **Himmelsfassung** (weißer Marmor, Gold) für Tor-Sockel und Trophäe später.

## Testbefehle

- `/fr michael` – Michael im nächsten Kloster (300 Blöcke)
- `/fr michael pose <name>` – eine Haltung zeigen (Tab ergänzt die Namen), weich überblendet, Augen leuchten (außer bei `wacht`)
- `/fr michael posen` – alle Haltungen nacheinander, alle 2 s, Name in der Aktionsleiste; beenden mit `/fr michael pose wacht`

## Technisches

- `tools/gen_models.py`: Figur `michael` (eigene Textur 256², Palette, Federn mit Kielen, Schildrand). `tools/gen_pack.py`: `MICHAEL_POSE_NAMES`, `michael_living`, Statuenpose = `wacht`, Himmelsfassung, Verschiebe-Schritt `"+"` in `apply_pose` (Knien), `--michael` rendert die Posen.
- Neu `boss/MichaelFigure`: Item-Displays je Körperteil, Haltungen aus `statues.json`, Augen ein/aus.
- `Site`: Kloster stellt Michael auf den Sockel `boss` (aus `layouts/monastery.json`) und ersetzt ihn, wenn die Displays mit dem Chunk verschwinden; beim Abschalten werden sie entfernt.
- `StatueModels` liest `michael` wie `beelzebub`. `balance.yml`: neuer Abschnitt `michael`.

## Geprüft

- **Diesmal gegen die echte Paper-API übersetzt** (Quellen von GitHub, JDK 25), nicht mehr gegen eine Nachbildung. Gegenprobe: die unveränderten 0.24.2-Quellen ergeben denselben Code wie deine 0.24.2-Jar (nur Lambda-Nummern anders). Geändert sind nur ForgottenRuinsPlugin, FrCommand, Site, SiteManager, StatueModels, neu MichaelFigure.
- Ressourcenpaket: gegenüber 0.24.2 nur Michael dazu (69 Dateien), alles andere bitgleich; alle Modelle gültig. `statues.json`: alte Figuren unverändert.
- Höhe: höchste Haltung (Schwert erhoben) reicht vom Sockel (y 3) bis etwa y 8,4, die Halle ist bis y 12 frei.
- Vorschaubilder aus den erzeugten Item-Modellen und Matrizen gerendert, also so, wie das Plugin sie zusammensetzt.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Neues Ressourcenpaket laden, Kloster setzen (`/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~`, `/fr site adopt`), in die Bosshalle: steht Michael auf dem Sockel, richtig herum (Blick in die Halle)?
2. Gefällt dir das Aussehen (Rüstung, Flügel, Schild, Größe)? Größe zum Ausprobieren: `/fr set michael.scale 1.15`, dann Server neu starten (oder Halle verlassen, bis der Chunk entladen ist).
3. `/fr michael posen`: Sehen die Haltungen gut aus, fährt etwas durch den Körper (Schwert, Schild, Flügel)?
4. Steht die Statue zu hoch/tief auf dem Sockel?
