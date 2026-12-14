# Forgotten Ruins 0.52.4 – erster Intro-Satz in zwei Zeilen, balance.yml angehoben

Baut auf 0.52.3 auf. Ressourcenpaket gleich, bestehende Welt geht.

## Intro

- Der erste Satz steht jetzt auf zwei Zeilen: oben groß „Willkommen in meiner Arena,“, darunter kleiner und fett
  „ihr törichten Narren!“.
- Minecraft-Titel kennen keinen echten Zeilenumbruch, nur Titel (groß) und Untertitel (klein). In `balance.yml` unter
  `bosses.satan.intro.lines` trennt ein `|` die beiden Zeilen: `"Willkommen in meiner Arena,|ihr törichten Narren!"`.
- Ist die obere Zeile bei sehr großer GUI-Skalierung noch zu breit, die GUI-Skalierung einen Schritt kleiner stellen
  oder die Zeile kürzen.

## balance.yml auf Stand 11

Die `balance.yml` im Plugin-Ordner bleibt zwischen den Versionen erhalten. Geänderte Standardwerte aus 0.52.2 kamen
deshalb nicht an. Beim Start wird die Datei jetzt angehoben, aber nur dort, wo noch der alte Standard steht:

| Schlüssel | alt | neu |
|---|---|---|
| `bosses.satan.arena.speed` | 0.26 | 0.32 |
| `spectators.ambience.murmur-volume` | 0.6 | 1.0 |
| `spectators.ambience.shout-volume` | 0.7 | 1.0 |
| `bosses.satan.intro.lines` (erster Satz) | einzeilig | `...Arena,\|ihr törichten Narren!` |

Im Server-Log steht dann „balance.yml auf Stand 11 gebracht“.

## Einspielen

Alte JAR (0.52.3) in `D:\MC-test\plugins` löschen, 0.52.4 liegt schon dort.
