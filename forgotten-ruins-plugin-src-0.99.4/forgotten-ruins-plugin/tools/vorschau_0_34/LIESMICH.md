# Vorschau Nether-Orte (0.34)

Läuft den **echten** Planer und Baucode (`NetherPlanner.placeIn`, `NetherBuilder`, `NetherOverlay`) ohne Server, in
einem künstlichen Nether (3D-Rauschen mit Höhlen, Lavasee bis y 31, Grundgestein oben und unten). Baut den Ort Chunk
für Chunk in zufälliger Reihenfolge und prüft:

- kein Chunk schreibt außerhalb seiner eigenen 16 × 16 Säulen,
- Grundgestein und Schutzzone (y < 6, y > 121) bleiben unberührt,
- eine zweite Reihenfolge ergibt dieselbe Form (keine Nähte).

`stub/` ersetzt nur `Material`, `Tag` und `Bukkit` (Eigenschaften grob nach dem Namen, Blockzustände als Proxy). Alles
andere kommt aus der echten Paper-API.

## Aufruf

1. Plugin übersetzen (Klassen nach `out/`), Paper-API und Bibliotheken nach `libs/`.
2. `javac -cp "libs/*" -d hstub $(find stub -name "*.java")`
3. `javac -cp "hstub:out:libs/*" -d hout $(find src -name "*.java")`
4. `java -cp "hstub:hout:out:libs/*" de.patrick.forgottenruins.site.NetherHarness ../../src/main/resources <shrine|church|monastery> <CRIMSON|WARPED|SOUL|WASTES> <Seed> ort.vol [Modus]`
   - Modus leer: normales Gelände
   - `offen`: riesige Höhle (Boden bis y 26, Decke ab y 112)
   - `ohne`: Platzwahl ohne Geländewissen (wie wenn das Gelände-Rauschen fehlt)
   - `offen-ohne`: schlimmster Fall, Ort schwebt über einer offenen Höhle
   - `fels`: fast nur Fels, testet den Gang zur Höhle
5. `python render.py ort.vol ort.png "Titel"`: oben schräg von oben (Höhlendecke weggelassen), unten zwei Schnitte durch die Mitte.
