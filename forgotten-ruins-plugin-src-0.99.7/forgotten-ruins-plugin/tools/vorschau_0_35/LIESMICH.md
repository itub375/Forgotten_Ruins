# Vorschau Oberwelt-Orte (0.35)

Läuft den **echten** Planer und Baucode (`OverworldPlanner.placeIn`, `OverworldBuilder`, `PlanOverlay`) ohne Server, in
einem künstlichen Gelände (Hügel, Seen, Höhlen, Eichen). Baut den Ort Chunk für Chunk in zufälliger Reihenfolge und prüft:

- kein Chunk schreibt außerhalb seiner eigenen 16 × 16 Säulen,
- eine zweite Reihenfolge ergibt dieselbe Welt (ohne den zufälligen Verfall moosig/rissig): keine Nähte,
- wie viele Baumreste für den Baum-Aufräumer gemerkt wurden (im Spiel räumt er sie beim Anlegen des Ortes weg).

Braucht die Stubs und `NetherHarness` aus `../vorschau_0_34/` (Vorlagen aus den .nbt-Dateien lesen).

## Aufruf

1. Plugin übersetzen (Klassen nach `out/`), Paper-API und Bibliotheken nach `libs/`.
2. `javac -cp "libs/*" -d hstub $(find ../vorschau_0_34/stub -name "*.java")`
3. `javac -cp "hstub:out:libs/*" -d hout $(find ../vorschau_0_34/src src -name "*.java")`
4. `java -cp "hstub:hout:out:libs/*" de.patrick.forgottenruins.site.OverworldHarness ../../src/main/resources <shrine|graveyard|church|monastery> <Seed> ort.vol [flach|huegel|kueste]`
5. `python render.py ort.vol ort.png "Titel"`: oben Draufsicht (rot: Grundriss, bei der Kirche auch der Friedhof), unten zwei Schnitte durch die Mitte.
