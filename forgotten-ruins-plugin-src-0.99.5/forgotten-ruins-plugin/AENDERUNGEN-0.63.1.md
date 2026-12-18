# Forgotten Ruins 0.63.1 – Rückmeldung zu 2E

Stand 03.12.2026 · Paket 2E, Patricks Test von 0.63.0 · Test im Spiel offen

1. **Blitze des Löwen sind jetzt echte Blitze:** ein zuckender Zickzack-Blitz mit Ästen (leuchtend, blauweißer Schein), der alle 2 Ticks die Form wechselt, mit Donnergrollen. **Beim Blitzespeien und beim Sturzflug wird es dunkel** (Effekt Dunkelheit), danach hellt es wieder auf. Abschaltbar mit `dim-light: false`.
2. **Löwe hängt nicht mehr fest:** Steht der Spieler über ihm (z. B. auf einem Balkon), beißt oder schlägt er nicht mehr ins Leere, sondern macht nach 1 s den **Sturzflug** – auch auf den Balkon. Kommt er 2,5 s lang nicht näher und bewegt sich kaum, ebenfalls Sturzflug (auch wenn die Abklingzeit noch läuft).
3. **Ringwurf:** Geworfene Ringe sind am Körper jetzt **ganz ausgeblendet**, bis sie zurück sind (kein Pulsieren mehr).
4. **Ophaniel bricht Angriffe nicht mehr ab**, wenn er getroffen wird; der Ausweich-Teleport kommt erst danach.
5. **Engelsgestalt teleportiert sich öfter** (alle 3,5 s statt 6 s) und **bleibt nah am Spieler** (4–8 Blöcke waagrecht), auch über Seitenschiffen und Querhaus, sofern dort Platz für die Ringe ist.
6. **Heuschreckenplage:** frühestens **35 s** nach der letzten.
7. **Leben je Phase:** Mensch **100**, Löwe **250**, Engel **350** (zusammen 700). Die Lebensleiste zeigt jetzt das Leben der laufenden Phase.

## Werte (balance.yml)
`bosses.ophaniel.phase-health: [100, 250, 350]`, `teleport-seconds: [16, 12, 3.5]`, `flight.near-min/near-max`, `forms.mensch.plague.cooldown-seconds`, `forms.loewe.{bolt-thickness, dim-light, unreachable-height, unreachable-range, unreachable-ticks, stuck-ticks}`.

## Technik (für Claude)
- `boss/LightningBeam` (Pool aus 40 Block-Displays, `draw` je 2 Ticks). `OphanielForm.dim/undim`, `stuck()`, `plagueReady`; Sturzflug-Ziel auf Höhe des Spielers.
- `OphanielBoss`: `away[]`-Ringe werden in `updateRings`/`setRingModel` übersprungen, Item beim Wurf geleert, `ringBack()`; `evadePending` nur ohne laufenden Angriff; `nearSpot()`/`clear()` für Teleport und Schweben.
- `BossFight`: `phaseHealth`, `maxHealth`, `phaseStart`, `threshold(p) = phaseStart(p+1)`; Leiste je Phase.
