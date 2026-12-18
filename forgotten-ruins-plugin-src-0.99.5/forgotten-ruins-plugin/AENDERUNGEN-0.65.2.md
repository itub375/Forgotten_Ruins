# Forgotten Ruins 0.65.2 – Ringe in der richtigen Reihenfolge

Stand 03.12.2026 · baut auf 0.65.1 auf · kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**. Ressourcenpaket unverändert.

- **Aufbau zu Phase 3:** Die Ringe kommen jetzt **vom kleinsten zum größten**: zuerst der innerste (aus Norden), dann die nächstgrößeren (Osten, Süden), zuletzt der große äußere Ring (Westen). Abstand und Flugzeit wie bisher (alle 2 s einer, je 3 s Flug, insgesamt 15 s).
- Das Wachsen im Flug aus 0.65.1 ist wieder aus (Ringe fliegen in voller Größe heran). Wer es doch möchte: `bosses.ophaniel.phase3-entrance.ring-start-scale` z. B. auf 0.1.

*Für Claude:* `OphanielBoss.arrivalRank(i)` (Rang nach `diameters`, aufsteigend) bestimmt Startzeit und Richtung (`FROM[rank]`).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.65.1) bitte selbst löschen.
