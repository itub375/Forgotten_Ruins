# Forgotten Ruins 0.56.0 – Paket 1I: Höllentor neu (SH26)

Baut auf 0.55.4 auf. Ressourcenpaket gleich. **Neue Welt nötig.**

## Höllentor: Schlund statt Tor

Der Rundbogen ist weg. Das Höllentor ist jetzt eine **runde, schwebende Insel** (Ø etwa 50) in einer Nether-Höhle, wie bisher ohne Treppe.
Das Himmelstor bleibt unverändert, damit sich beide Tore klar unterscheiden.

- **Platz:** rund, aus Schwarzsteinziegeln. In der Mitte liegt ein **umgedrehtes Pentagramm** (Spitze nach Süden) in einem
  Kreis mit Ø 18, beides aus roten Netherziegeln.
- **7 Sockel im Kreis** (Radius 15,5) um das Pentagramm, **spiegelgleich zur Nord-Süd-Achse**. Behemoth steht im Norden,
  Asmoday bis Malphas im Uhrzeigersinn ab Nordost. **Alle Statuen schauen zur Mitte.**
- Von dem Kreis führt **je ein Pfad zu jeder Statue**, um jeden Sockel liegt ein **roter Kreis** (bei Behemoth etwas größer).
- **Feuerschalen** außen hinter den Sockeln (Behemoth: zwei), Namensschilder wie bisher zur Mitte.
- **Weg:** kurzer Weg vom Südrand auf den Platz, mit Seelenlaternen.
- Unter dem Kreis liegt verborgen der **Schlund**: ein Trichter (von Ø 17 auf Ø 9), der Schacht, zwei **Lavafälle** an der
  Wand und ganz unten ein breiter Kessel mit einem **Lavastrudel** (drei Magma-Spiralarme), 27 Blöcke unter dem Platz.
- Der Deckel (alles innerhalb des Kreises) ist geschützt. Man kann sich also nicht vorher hineingraben.

## Ritual (alle 7 Statuen stehen)

Wie bisher grollt es, der Boden bebt, Glutfäden ziehen zur Mitte und aus den Feuerschalen schießt Lava. Neu:

1. Die **Linien glühen auf**, von den Sockeln nach innen bis ins Pentagramm.
2. Die **Fläche im Kreis reißt**: glühende Magma-Risse, dazu Krachen und Lavaspritzer.
3. Beim Ghast-Schrei **bricht alles innerhalb des Kreises ein**. Die Bruchstücke stürzen als fallende Blöcke in den
   Schlund und verschwinden. Nur der Kreis selbst bleibt als roter Rand stehen.
4. Danach werden die Linien wieder rot.

## Durch den Schlund in die Hölle

- **Hineinspringen:** Wer im offenen Schlund mehr als 4 Blöcke tief fällt, kommt in die Hölle, ohne Fallschaden und lange
  bevor er die Lava erreicht.
- **Rückweg:** Man kommt südlich vor dem Kreis wieder heraus, mit dem Blick vom Schlund weg.
- Aus dem offenen Schlund steigen Rauch, Flammen und Lavafunken, dazu brodelt es. Die Rauchsäule steigt aus der Mitte des Sterns auf.
- In den offenen Schlund lässt sich nichts bauen.
- **Schließt sich das Tor** (verlorener Kampf gegen Satan), schließt sich auch der Deckel mit dem Pentagramm wieder.
- Vor dem Öffnen glimmt über dem Kreis rote Glut, ab der ersten Statue (ab der vierten stärker).

## Für Claude

- `gate/HellIsland`: neue Insel (`RX = RZ = 25`, Mitte = `centerZ(gz)` = gz − 16, `DEPTH` 30, `F_MIN` 68); `pit()` (Kern,
  Trichter, Schacht, Kessel, Lavafälle), `lineCells()` (Linien über Abstand zur Ideallinie gerastert, spiegelgleich),
  `pitCells()`, `sealPit()`, `openPit()`, `paintLines()`, `protectedFloor()`, `inPit()`. Alter Rundbogen gelöscht.
- `gate/GateBuilder`: eigene `HELL_PEDESTALS`/`HELL_BOWLS` im Kreis (`hellAngle`), `signAt`/`innerFace`/`podiumCore` mit
  `DimensionKind`; `HELL_LAYOUT_VERSION` 6. Die Rundbogen-Öffnung des Layouts gilt nur noch für das Rückkehrportal in der Hölle.
- `gate/GateManager`: `tickPit()` statt Portalfläche, `collapsePit()` beim Öffnen (fallende Blöcke mit Markierung
  `forgotten_ruins:pit_debris`, setzen sich nie ab), Ritual mit Linienglühen und Rissen, `close()` verschließt den Deckel,
  `frameCenter`/`front` für das Höllentor neu, Monster-Sperre rund.
- Vorschau-Skript: `tools/hoellentor/tor.py`.

## Einspielen

Alte JAR (0.55.4) in `D:\MC-test\plugins` löschen, 0.56.0 liegt schon dort. Neue Welt.

Zum Testen (im Nether):
- `/fr gate build hell`: baut das Tor nördlich von dir (Mitte des Schlunds 46 Blöcke nördlich).
- `/fr gate tp hell`: vor den Schlund.
- 7 Teufelsstatuen auf die Sockel stellen, dann startet das Ritual. Ohne Statuen: `/fr gate open hell` (bricht sofort ein).
- `/fr gate reset hell`: Deckel und Pentagramm wieder zu, Sockel leer.
