# Forgotten Ruins 0.78.0 – Paket A: Satan-Kampf neu

Stand 07.12.2026 · baut auf 0.77.1 auf · **Ressourcenpaket unverändert**. Neue Welt empfohlen (Zuschauer werden beim
Bau des Kolosseums verteilt).

## Wellen

- **4 Wellen** statt 6: **8 / 12 / 16 / 20** Teufel bei einem Spieler.
- Je weiterem Spieler **+20 %, aufgerundet** (2 Spieler: 10 / 15 / 20 / 24 · 3 Spieler: 12 / 17 / 23 / 28).
- Einstellbar in `balance.yml` unter `bosses.satan.waves` (`sizes`: so viele Einträge, so viele Wellen;
  `per-extra-player-factor`).

## Satan in der Arena: 3 Phasen

| Phase | Leben | Angriffe |
|---|---|---|
| 1 | 100 % → 2/3 | nur Schläge: von oben, Seitenschlag, Stampfer |
| 2 | → 1/3 | dazu Feuerstrahl aus der Hand und Ransaugen |
| 3 | → 0 | ohne Feuerstrahl (der Arm fehlt), dafür Sprungangriff (Drop) und Beschwörung |

- **Phasenwechsel:** Der Treffer, der die Grenze erreicht, endet genau dort. Satan brüllt, die Ränge jubeln, und ihm
  **bricht etwas ab**:
  - Ende Phase 1: das **rechte Horn** bricht ab, kippt und fällt neben ihn (an der Bruchstelle steigt Rauch auf).
  - Ende Phase 2: der **linke Arm** (der ohne Keule) reißt an der Schulter ab, samt Kette und Schulterschädel, und fällt
    neben ihn (an der Schulter glimmt Glut, Lava tropft).
  - Die abgebrochenen Teile bleiben bis zum Ende des Kampfes liegen.
- Danach geht er **in die Lava** und heilt sich um **1/6 seines Lebens**. Dabei ist er **unverwundbar** (Treffer prallen
  mit Klirren ab, die Bossleiste zeigt „heilt sich in der Lava (unverwundbar)“). Kommt er heraus: Titel „Phase 2“ bzw.
  „Phase 3“.
- Die Lava-Heilung gibt es **nur noch beim Phasenwechsel**, nicht mehr zwischendurch.
- Neue Angriffe einer Phase kommen nicht sofort, sondern ein paar Sekunden nach ihrem Beginn.
- Einstellbar unter `bosses.satan.phases` (Grenzen, Heilmenge, Angriffe je Phase).

## Satans Tod

- Die Risse erscheinen jetzt **ohne zu leuchten** – Teil für Teil, nur Rauch und wenig Glut.
- Sobald **alle Risse da sind**, beginnt er **orange zu glühen**: sanft und immer stärker bis zur Explosion (jedes Teil
  wird zu einem eigenen Zeitpunkt heller, dazu wachsender Glutschein und Flammen). Der Rest des Ablaufs ist gleich.

## Zuschauer

- **Keine Zombies mehr** in den Rängen. Ihre Plätze teilen sich Witherskelette und kleine Teufel.

## Testbefehle

| Befehl | Wirkung |
|---|---|
| `/fr test endkampf` | wie bisher: Satan steht in Phase 1 in der Arena |
| `/fr boss phase 2` bzw. `3` (Satan in der Arena) | **eine Phase weiter:** echter Wechsel mit Abbrechen und Lava-Heilung; zwei weiter: sofort, Horn/Arm fehlen dann gleich |
| `/fr boss phase 2` bzw. `3` (ohne Satan in der Arena) | Endkampf direkt in dieser Phase |
| `/fr boss phase 1` | Wellen von vorn |
| `/fr boss welle <n>` | Welle n (jetzt 1–4) |

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.77.1) bitte selbst löschen.

---

*Für Claude:* `SatanGiant` – `phase`, `transforming`, `onHit` (aus `BossManager.onDamage` vor der Todesprüfung),
`beginTransition`/`finishTransition`, `allowed(Kind)` aus `bosses.satan.phases.attacks.<n>`, `testPhase`.
`SatanWounds` (neu): kopiert Teile als ItemDisplays (`currentMatrix`), blendet die Originale aus, Kippen um die
Bruchstelle (`rigid`), Fall bis `floor`. `BossFight`: `hellWaves()` aus `waves.sizes`, `land(int)`,
`startFinal(int)`, `satanPhase(int)`, `onBossDamage` in der Hölle aus. `SatanDeath.glowRamp` +
`MichaelFigure.partBrightness`. Ohne Gradle gebaut (`tools/bauen/compile.sh`), Ressourcenpaket aus der 0.77.1-JAR.
