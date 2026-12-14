# Forgotten Ruins 0.32.0 – Vorlauf, Kirche am Wasser, Nether-Kirche überarbeitet

Stand 28.10.2026 · baut auf 0.31.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt empfohlen** (Raster unverändert, aber die Kirchen werden anders gebaut).

Anlass: Im Test fand `/fr nether locate church` an 6 Stellen keinen Platz (über 1000 × „Decke oder Hang zu nah“, dazu Lava).

## 1 · Vorlauf: Orte entstehen, bevor Spieler kommen
Bisher baute das Plugin einen Ort erst, wenn ein Spieler in 192 Blöcken Nähe war.
Jetzt läuft das **automatisch und vorher**:
- **Sofort bauen:** Sobald der Weltgenerator einen Ort vorschlägt, baut das Plugin ihn, auch wenn niemand dort ist.
- **Vorlauf:** Alle 5 Sekunden rechnet das Plugin aus dem Strukturraster aus, wo als Nächstes Orte entstehen werden: um jeden Spieler (Oberwelt 512, Nether 256 Blöcke) und um den Spawn. Genau diese Chunks lässt es im Hintergrund erzeugen. Dabei entsteht der Plan, und der Ort wird gebaut.
- Beim **ersten Start einer neuen Welt** entstehen so nach und nach alle Orte rund um den Spawn, in Oberwelt und Nether, ohne dass jemand spielt.
- Immer nur **ein Ort zur Zeit**: Solange gebaut wird oder ein Plan wartet, fordert der Vorlauf nichts Neues an (schont den Server).
- Stand: `/fr plan` zeigt oben „Vorlauf: an … N Stellen angefordert“.
- Abschalten in `config.yml`: `structures.prebuild: false` (dann wieder erst bei Spielern in der Nähe). Weiten: `prebuild-radius`, `prebuild-radius-nether`.

> Warum nicht direkt im Weltgenerator? Er sieht beim Erzeugen nur den einen Chunk. Platzsuche, Geländeanpassung und Aushöhlen brauchen aber rund 7 × 7 fertige Chunks. Deshalb erzeugt der Vorlauf die Chunks vorher und baut dann.

## 2 · Kirche am Wasser und an der Lava (wie das Kloster)
- Bis zu **35 %** der Fläche dürfen im Wasser (im Nether: Lava) liegen, aufgefüllt wird bis **16** Blöcke tief.
- Kein pauschales Verwerfen mehr wegen Meer/Fluss/Strand in der Nähe.
- Wie beim Kloster: **Unterbau** unter der Kirche (Höhlen und Lava darunter gefüllt), **Stützmauer** am steilen Rand, an der Küste Strand.
- Im Nether alles mit Netherblöcken: Unterbau Netherrack/Schwarzstein, Stützmauer aus polierten Schwarzsteinziegeln (rissig, ab und zu vergoldet), kein Sand am Lavasee.
- Gilt in **Oberwelt und Nether**. Abschalten: `structures.church.coast: false`.

## 3 · Nether: Gewölbe aushöhlen, wenn kein Platz ist
- **Erst** sucht das Plugin wie bisher eine Stelle, über der genug Luft ist (Kopffreiheit je Spalte).
- **Findet es keine,** folgt ein zweiter Durchgang: Dann zählt nur der Boden (eben genug, nicht zu viel Lava). Was darüber im Weg ist, wird **zu einem Gewölbe ausgehöhlt**: über jeder Spalte der Kirche ihre Höhe + 3, nach außen abfallend (1,3 je Block, bis 14 Blöcke weit), leicht verrauscht. So entsteht eine Höhle um die Kirche, kein gerader Kasten.
- Lava am Rand des Gewölbes erstarrt zu **Schwarzstein**, Kies an der Decke wird Netherrack (fällt nicht herunter).
- Das Gewölbe wird auch bei Stellen mit genug Platz angelegt, damit keine Überhänge in das Dach ragen.
- Log: „Gewölbe ausgehöhlt N“ in der Meldung „Neuer Ort“.

## 4 · Eingestürzter Turm (Nether-Kirche)
- Alles, was höher ist als das Schiff (Glockenstube, Turmspitze), ist **eingestürzt**. Die Bruchkante ist gezackt (je Spalte 0–4 Blöcke tiefer), knapp darunter fehlen einzelne Steine. Jede Kirche bricht etwas anders.
- Die Turmreste liegen als **Schuttkegel** in Fallrichtung neben der Kirche: am Turmfuß gut 4 Blöcke hoch, nach außen flacher und breiter (etwa 19 Blöcke lang). Obenauf Treppen und Stufen kreuz und quer, mittendrin die **umgestürzte Glocke**.
- Ein paar Brocken liegen **auf dem Dach** neben dem Turm.
- Die Wendeltreppe in die Keller liegt im unteren Turm und bleibt erhalten.
- Damit braucht die Kirche nur noch etwa 25 statt 44 Blöcke Luft.
- In der Oberwelt bleibt der Turm stehen.

## 5 · Keller verkleidet
- Die **Außenhaut** der Kirche unter dem Boden (Seitenwände und Unterseite des Kellerquaders) wird im Nether zu Netherrack mit etwas Schwarzstein, Basalt und Erz (im Seelensandtal mit Seelenerde), auch dort, wo vorher Tiefenschiefer-Mauern der Katakomben bis an den Rand reichten. Liegt der Keller frei, sieht er aus wie Fels.
- Darunter füllt der Unterbau (Punkt 2) Höhlen und Lava auf, ringsum gleicht die Böschung aus.

Vorschau: `docs/nether_kirche_vorschau.png` (Werkzeug `tools/preview_nether_church.py`).

## Technik
- Neu: `site/SitePrebuilder` (Vorlauf), `site/RubblePlacer` (Turmschutt).
- `StructureTemplate.collapsed()`: Turm über Schiffhöhe kappen, Fallrichtung, Schuttliste.
- `SiteSearch`: zweiter Durchgang mit Aushöhlen (`carved()`).
- `TerrainShaper`: Gewölbe (`vault`), Nether-Materialien für Unterbau, Stützmauer, Höhlenfüllung; Teile ohne Unterbau (Friedhof am Wasser) werden aufgefüllt.
- `NetherPalette.skin()`: Außenhaut unter dem Boden.
- `SitePlanner`: Kirche mit Küsten-Einstellungen, Vorlauf baut ohne Spieler; `SiteLocator.ungenerated()` für den Vorlauf.
- `config.yml`: `structures.prebuild*`, `structures.church.coast/max-water-share/max-fill-depth`.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt: keine Fehler.
- Vorschau gerendert (Turmstumpf, Schutt, Schnitt mit Außenhaut).
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. **Neue Welt** anlegen, Server starten, ohne gleich zu spielen: Die Konsole meldet nach und nach „Neuer Ort: …“ rund um den Spawn (Oberwelt und Nether). `/fr plan` zeigt den Vorlauf.
2. Beim Erkunden: Stehen Orte schon, bevor man sie sieht? Hakt der Server dabei spürbar?
3. Oberwelt: Kirchen auch an Flüssen und am Meer, mit Unterbau/Stützmauer statt halb im Wasser?
4. Nether: `/fr nether locate church` → wird jetzt gebaut? Turmstumpf, Schutt mit Glocke, Gewölbe statt Kasten, keine Lava, die hineinläuft?
5. Wo der Keller am Hang oder über Lava freiliegt: sieht er wie Fels aus?
