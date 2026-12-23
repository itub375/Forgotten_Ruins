# Forgotten Ruins 0.62.0 – Paket 2D: Ophaniels drei Gestalten

Stand 03.12.2026 · Operation 2 „Angelsrevolution“ · Test im Spiel offen

## Neu

### AR10 · Menschengestalt (Phase 1)
- Ophaniel als Mensch nach Leonardos *Abendmahl*: rotes Gewand, blauer Mantel über der linken Schulter, langes braunes Haar mit Mittelscheitel, kurzer Bart, Sandalen. So groß wie ein Spieler, läuft am Boden.
- 9 Haltungen: bereit, schritt_a, schritt_b, beten (kniend, Hände gefaltet), ansehen, hand_erheben, kreuze (beide Arme zum Himmel), heilen (Arme ausgebreitet), plage (Arme nach vorn).

### AR11 · Löwengestalt (Phase 2)
- Großer weißer Löwe mit goldbrauner Mähne und goldenen Augen (etwa 3 Blöcke hoch, 4,5 Blöcke lang), abgerundete Formen, Beine mit Gelenken und Zehen.
- **Die drei Köpfe sind verworfen (03.12.)**, stattdessen **Flügel** wie beim Markuslöwen: am Körper schmal, im S-Bogen nach oben, oben nach hinten; drei Federreihen (Deck-, Arm- und Handschwingen) mit goldenen Spitzen.
  - Eingeklappt liegen die Federn gebündelt an, ausgebreitet fächern die Handschwingen auf, die Goldspitzen bilden eine durchgehende Kante.
- 11 Haltungen: bereit, schritt_a, schritt_b, tatze_ausholen, tatze_schlag (die Pfote dreht beim Ausstrecken mit dem Bein mit), blitz_laden, blitz_speien, bruellen, fluegel_aus, flug_oben, flug_unten (im Flug hängt das Hinterteil, der Rücken biegt sich, der Kopf schaut nach unten).

### AR12 · Engelsgestalt (Phase 3): vier Ringe
- Der äußere Ring bleibt wie bisher (12 Augen). Neu bzw. umgestaltet: Ring 2 (80 %, 10 Augen, Wellengravur), Ring 3 (61 %, 8 Augen, türkise Iris, Flammenzeichen), Ring 4 (43 %, 6 Augen, goldene Iris, Strahlen).
- Keine zwei Ringe drehen um dieselbe Achse: x, z, y und die Raumdiagonale. Gesamtgröße unverändert.

### AR13 · Gestaltwechsel
- **Phase 1 Mensch → Welle → Phase 2 Löwe → Welle → Phase 3 Engel.** Ophaniel verschwindet zur Welle wie bisher und kehrt in der nächsten Gestalt zurück: Lichtsäule von oben, Blitz, Funken, Klang. Der Mensch erscheint mit Blick zum Spieler, der Löwe brüllt mit ausgebreiteten Flügeln (stößt nach der Welle Spieler zurück), die Ringe der Engelsgestalt wachsen aus dem Lichtkern.
- **Platzhalter bis Paket 2E:** Der Mensch hebt die Hand und ruft einen Lichtstrahl auf das Ziel herab (Lichtkreis am Boden als Warnung). Der Löwe holt mit der Pranke aus und schlägt im Halbkreis vor sich zu. Die Engelsgestalt hat in Phase 3 alle bisherigen Angriffe.
- `/fr boss phase 1|2|3` wechselt auch die Gestalt.

## Testbefehle
- `/fr ophaniel mensch` bzw. `/fr ophaniel loewe` – Testfigur 7 Blöcke vor dir
- `/fr ophaniel pose <name>`, `/fr ophaniel posen` (alle nacheinander, je 2 s), `/fr ophaniel weg`
- `/fr boss attack licht` (Mensch) bzw. `/fr boss attack tatze` (Löwe)

## Werte (balance.yml, Startwerte)
`bosses.ophaniel.forms.mensch.*` (model-scale, hitbox-scale, speed, light-damage, light-radius, light-warn-ticks, light-range, pause-seconds, keep-distance) und `bosses.ophaniel.forms.loewe.*` (model-scale, hitbox-scale, speed, paw-damage, paw-reach, paw-knockback, pause-seconds, roar-seconds, roar-radius, roar-damage). Modell-Trefferbox: `hitboxes.ophaniel.forms.mensch|loewe.width/height` (fehlender Wert = Standard). balance-version unverändert 19.

## Technik (für Claude)
- Modelle: `tools/gen_ophaniel_gestalten.py` (Mensch, Löwe, Haltungen, Vorschau), eingebunden in `gen_pack.py` (KINDS, LIVING, RIGGED). Der Löwe hat 73 Teile (Federgruppen), der Mensch 16.
- Ringe: `tools/gen_ophaniel.py` (RINGS, RING_ORDER, RING_SCALE; Modelle `boss/ophaniel/ring|ring2|ring3|ring4_<closed|open|lit>`).
- Java: `boss/OphanielForm` (Mensch/Löwe, unsichtbarer Zombie mit Figur), `boss/OphanielTest` (Testfigur), `OphanielBoss` mit vier Ringen und Wachsen beim Erscheinen, `BossFight.spawnBoss`/`jumpToPhase` wählen die Gestalt nach der Phase. `MichaelFigure` nimmt das Skelett jetzt, wenn es so viele Haltungen hat wie die Figur.
- Flügel: Federgruppen haben eine Ruhe-Neigung und beim Ausbreiten eine eigene (`RETILT`); ausgebreitet zuerst um die Vorderkante drehen, dann nach außen schwenken (`_wing_ops`).
