# Forgotten Ruins 0.67.3 – Ophaniels Tod: Schutt ohne Fallen

Stand 04.12.2026 · baut auf 0.67.2 auf · Rückmeldung zu 0.67.2 (Bild: Bänke und Teppiche unter dem Schutt, Löcher, aus
denen man nicht herauskommt). **Ressourcenpaket unverändert.** Auf dem Testserver geprüft: Höhenkarte der Vierung aus der
Welt gelesen und für jede Stelle im Umkreis von 22 Blöcken nachgerechnet, ob man zu Fuß (Stufen höchstens 1 Block)
herauskommt – keine eingeschlossene Stelle mehr. Keine Fehler.

## Was neu ist

1. **Herabfallender Schutt zerstört die Deko am Boden:** im ganzen Schuttbereich (Radius 21) verschwinden Bänke, Teppiche,
   Kerzen und andere Einrichtung, bevor der Haufen liegt. Wände und hohe Säulen bleiben.
2. **Spieler fliegen über den Schutt hinaus:** die Druckwelle schleudert jeden so weit, dass er außerhalb des Haufens
   landet (bis etwa 24 Blöcke von der Mitte; höchstes Tempo `blast-max-speed`). Wer trotzdem noch im Schuttbereich steht,
   wird kurz bevor der Haufen fällt an einen freien Platz am Rand gesetzt (Lichtfunken). Kein Fallschaden.
3. **Keine Löcher mehr, aus denen man nicht herauskommt** (in der Kathedrale darf man weder abbauen noch bauen):
   - Der Haufen steigt jetzt von der freien Mitte aus an (Kamm etwa 4 Blöcke weiter außen) und fällt nach außen ab –
     benachbarte Stellen unterscheiden sich höchstens um einen Block, man kann überall hinauf- und hinuntergehen.
   - Mulden (auch zwischen dem Geröll vom eingestürzten Rand) werden aufgefüllt, bis jede Stelle höchstens einen Block
     unter ihrem höchsten Nachbarn liegt.
   - Später nachstürzende Teile werden mehrmals nachgefüllt (2, 5, 8, 12, 17 und 24 s nach dem Haufen).
   - Der Krater mit dem Ring ist gestuft (außen 1, Mitte 2 Blöcke tief), um ihn herum bleiben 4,5 Blöcke flach frei.
4. Der Haufen fällt jetzt 2,4 s nach dem Knall (nach dem Geröll vom Rand), die Brocken sind dazu passend in der Luft.

## Testen

`/fr test boss` → `/fr boss phase 3` → `/fr boss tod`. Danach `/fr boss reparieren`.

## Werte (balance.yml, `bosses.ophaniel.death`)

Neu: `blast-max-speed` 3.2, `rubble.delay-ticks` 48. Geändert: `rubble.scatter-radius` 21 (Bereich für Schutt,
Deko-Zerstörung und Hinausschleudern).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.2) bitte selbst löschen.

*Für Claude:* `CathedralDamage.rubblePile` → `placePile(…, fillOnly)`: Spalten erfassen (Wand = mehr als
`max-height + 2` durchgehend fest, zählt nicht), Deko per `forceBreak` weg (Geröll bleibt), Wunschprofil, dann
1-Lipschitz-Absenkung (freie Mitte und außen = Boden) und Mulden-Auffüllung (jede Spalte ≥ höchster Nachbar − 1),
setzen. `evacuate` setzt Spieler an den Rand. Prüfskript: Höhenkarte mit `tools/welt_lesen/anvil.py`, Breitensuche
„Stufe ≤ 1 nach außen“.
