# Forgotten Ruins 0.33.1 – Keine Oberwelt-Bauten im Nether, kein Gras am Altar

Stand 28.10.2026 · baut auf 0.33.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig** (Datapack geändert, das falsche Kloster bleibt sonst stehen).

## Fehler 1: Oberwelt-Kloster im Nether, durch die Grundgestein-Decke
Am Nether-Spawn stand ein unverändertes Oberwelt-Kloster (helle Mauern, Gras, Wasser, Zwiebeltürme), schwebend auf y 64 bis über die Decke.

**Ursache:** Das war nicht das Plugin, sondern der Weltgenerator selbst. Er setzt die Vorlage auf die Starthöhe 64, wenn das Plugin seinen Vorschlag nicht abfängt. Wann genau das passiert, ließ sich hier nicht klären; am wahrscheinlichsten bei Chunks, die beim Serverstart erzeugt werden, bevor das Plugin läuft (das Kloster stand genau am Nether-Spawn). Das Kloster ist 77 hoch, also ging es durch die Decke.

**Behoben, grundsätzlich:** Die Nether-Strukturen (Altar, Kirche, Kloster) zeigen im Datapack nur noch auf eine **Markierung aus einem einzigen Block Strukturleere** (`nether_marker`). Der Weltgenerator kann im Nether also gar nichts mehr bauen, auch wenn das Plugin den Vorschlag verpasst. Gebaut wird nur noch vom Plugin, mit Platzsuche, Materialsatz und Schutz des Grundgesteins. In der Oberwelt bleibt alles wie bisher.

## Fehler 2: Nether-Kloster erscheint nicht
- **„Der Weltgenerator hat dort kein Kloster gesetzt“:** Der Plan des Klosters lag oft mehr als 48 Blöcke neben der Stelle, an der die Suche nachschaute (die Mitte des großen Bauplans lag bis zu 80 Blöcke daneben). Mit der Markierung liegt der Plan jetzt genau an der Rasterzelle. Für die Oberwelt rechnet die Suche mit der halben Diagonale des Bauplans (Kloster gut 80 Blöcke).
- **„Gegend schon früher erzeugt“:** Im Nether legt das Plugin den Plan jetzt **selbst an**, wenn der Weltgenerator nichts meldet (Ortssuche nach 5 Sekunden, Vorlauf nach 3 Sekunden). Biom und Abstand zur Kirche hat die Ortssuche vorher schon geprüft. Im Log: „Plan selbst angelegt“.
- **„keine passende Stelle im Umkreis von 20 Blöcken … keine Bodenebene“** bei Stelle 3 kam gar nicht vom Kloster, sondern von einem **Altar-Plan** in der Nähe: Die Suche schaute auf alle Pläne, egal welcher Art. Jetzt zählen nur Pläne desselben Ortstyps.

## Fehler 3: Gras am Nether-Altar
**Ursache (seit 0.30):** Im Materialsatz bekam der Boden (Gras, Moos, Podsol) ein doppeltes „minecraft:“ vor den Namen. Das ließ sich nicht umsetzen, und der Block blieb, was er war: Gras. Betroffen waren Altar, Kirche und Kloster, nur in der Netherödnis fiel es weniger auf.
**Behoben:** Gras wird im Karmesinwald Karmesin-Nyzel, im Wirrwald Wirr-Nyzel, im Seelensandtal Seelenerde, in der Ödnis Netherrack. Zusätzlich formt auch das nachträgliche Einbetten alter Orte im Nether das Gelände mit Nether-Blöcken.

## Nebenbei
- `tools/build_shrine.py` hatte einen Syntaxfehler (fehlendes Komma), behoben. Die drei Bauskripte schreiben die Nether-Strukturen jetzt mit der Markierung.

## Geprüft
- Alle Java-Dateien geparst und ohne Paper-API mit dem Stand davor verglichen: keine neuen Fehler im eigenen Code.
- **Nicht gegen die Paper-API übersetzt** (Paper-Repository hier nicht erreichbar), bitte `gradlew build`.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt. Im Nether am Spawn kein schwebendes Oberwelt-Kloster mehr, Decke heil.
2. `/fr nether locate monastery` → „Plan selbst angelegt“ oder „vorgeschlagen“, danach wird gebaut? Wie lange dauert es?
3. Nether-Altar: Boden Nyzel bzw. Seelenerde statt Gras.
4. Wenn ein Kloster verworfen wird: den Grund aus `/fr nether plan` schicken.
