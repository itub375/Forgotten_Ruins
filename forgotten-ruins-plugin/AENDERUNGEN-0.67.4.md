# Forgotten Ruins 0.67.4 – Fix: Schutt verschwand nach 1 s

Stand 04.12.2026 · baut auf 0.67.3 auf · **Ressourcenpaket unverändert.**

## Fehler

Der Schutthaufen fiel herab, lag etwa eine Sekunde und war dann weg. Zwei Ursachen:

1. **Echter Sieg:** Beim Sieg vergisst die Kathedrale, welche Blöcke Geröll sind (damit die Schäden bleiben). Die
   späteren Nachfüll-Durchgänge hielten den frisch gelegten Schutt danach für Deko und räumten ihn wieder ab.
   → Nachfüllen zerstört jetzt nie etwas, es füllt nur Mulden auf. Deko wird nur einmal zerstört, bevor der Haufen fällt.
2. **Testkampf:** Am Ende eines Testkampfs wurde die Kathedrale sofort repariert – genau dann, wenn der Ring steckt.
   → Nach Ophaniels Tod bleibt die Zerstörung auch im Testkampf zum Ansehen stehen. Wiederherstellen mit
   `/fr boss reparieren` (oder durch eine Niederlage). Nach der Reparatur legen noch geplante Nachfüll-Schritte keinen
   neuen Schutt mehr.

Auf dem Testserver geprüft: Schutt liegt nach 15, 21 und 46 Sekunden noch.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.3) bitte selbst löschen.

*Für Claude:* `CathedralDamage.placePile(fillOnly)` ruft kein `forceBreak` mehr; `generation` (erhöht in `restore()`)
macht geplante Schritte ungültig. `BossFight.win`: `forget()` nur ohne Test, Testkampf mit `remnantAt` behält `saved`.
`forget()` leert auch `rubble` (`resetStatics`) – nach einem Sieg gilt nichts mehr als Geröll.
