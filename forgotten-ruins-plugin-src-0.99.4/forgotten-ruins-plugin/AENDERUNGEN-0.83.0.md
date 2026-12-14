# Forgotten Ruins 0.83.0 – Mehrspieler-Skalierung nach Patricks Tabelle

Stand 09.12.2026 · baut auf 0.82.2 auf · Ressourcenpaket unverändert · `balance.yml` wird auf Stand 23 angehoben.

Alle Werte stammen aus `Mehrspieler_Skalierung.xlsx`. Gerechnet wird wie in der Tabelle:
**Grundwert × (1 + Faktor × (Spieler − 1))**. Dienerzahlen werden kaufmännisch gerundet.

## 1. Leben der Bosse

| | Grundleben (1 Spieler) | je weiterem Spieler | 2 / 4 / 12 Spieler |
|---|---|---|---|
| **Satan** | **700** (vorher 400) | +50 % | 1050 / 1750 / 4550 |
| **Ophaniel** | 700 (100 + 250 + 350) | +50 % | 1050 / 1750 / 4550 |
| **Michael** | **400** (vorher 200) | +25 % | 500 / 700 / 1500 |
| **Behemoth** | **400** (vorher 250) | +25 % | 500 / 700 / 1500 |

Bei **Ophaniel** wachsen Mensch, Löwe und Engel im selben Verhältnis. Bei 2 Spielern sind das 150 / 375 / 525.

So funktioniert es: Treffer auf den Boss werden durch den Faktor geteilt. Das wirkt genau wie mehr Leben, und die
Lebensleiste zeigt den richtigen Anteil. Gezählt werden die Spieler im Überleben- oder Abenteuermodus im Umkreis von
64 Blöcken. Stirbt einer oder geht weg, wird der Boss ab dem nächsten Treffer entsprechend leichter.

Einstellbar unter `bosses.player-scaling`: `boss-health-per-extra-player` (0.5) und
`mini-boss-health-per-extra-player` (0.25). Das Grundleben steht wie bisher in `bosses.satan.health`,
`bosses.ophaniel.phase-health`, `michael.health` und `behemoth.health`.
Den **Schaden** der Bosse hast du noch nicht festgelegt. Er bleibt bei ×1,0 (`bosses.player-scaling.<boss>.damage`).

## 2. Anzahl der Diener

| | 1 Spieler | je weiterem Spieler | 2 / 4 Spieler |
|---|---|---|---|
| Ophaniel – betende Engel (Phase 1) | 6 | +1/3 | 8 / 12 |
| Ophaniel – Welle 1 | 8 (vorher 6) | +25 % | 10 / 14 |
| Ophaniel – Welle 2 | 12 | +25 % | 15 / 21 |
| Satan – Wellen 1–4 | 8 / 12 / 16 / 20 | +25 % (vorher 20 %) | 10/15/20/25 · 14/21/28/35 |

Einstellbar unter `bosses.ophaniel.intro.angels` + `angels-per-extra-player-factor`,
`bosses.wave-1/wave-2.base` + `per-extra-player-factor` und `bosses.satan.waves.sizes` + `per-extra-player-factor`.

## 3. Aufteilung nach Anteil

Die Wellen werden jetzt **fest nach deinen Prozenten** zusammengestellt, nicht mehr ausgewürfelt. Jede Figur bekommt
Anteil × Anzahl, gerundet. Die Summe stimmt immer genau: Wer den größten Rest hat, bekommt den übrigen Platz.

- **Satan** (`bosses.satan.mix`): Asmoday 30 %, Aym 15 %, Amon 20 %, Focalor 10 %, Morax 15 %, Malphas 10 %.
  Welle 1 (8): 2 Asmoday, 1 Aym, 2 Amon, 1 Focalor, 1 Morax, 1 Malphas. Welle 4 (20): 6 / 3 / 4 / 2 / 3 / 2.
- **Ophaniel** (`bosses.wave-mix`): Azrael 1/6, Jophiel 1/2, Raphael 1/6, Camael 1/6.
  Gebet (6): 1 / 3 / 1 / 1. Welle 2 (12): 2 / 6 / 2 / 2.
  Bei 8 ist ein Platz übrig, den Azrael, Raphael und Camael gleich verdienen. Er wird ausgelost.

Die Obergrenzen je Welle aus 0.82 fallen weg, die Anteile ersetzen sie. Für Nachschub, Thronwürfe und Beschwörung wird
nach denselben Anteilen gewürfelt. Dort gilt weiter: höchstens **1** Focalor, Malphas und Morax gleichzeitig (`alive-max`).

## Testen

`/fr test spawnpunkte 4` zeigt die Wellengrößen für 4 Spieler. Zum HP-Test einfach mit zwei Spielern kämpfen: Der Boss
sollte spürbar länger halten.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.82.2) bitte selbst löschen. Hast du selbst Werte in der
`balance.yml` geändert, bleiben sie erhalten. Nur die alten Standardwerte werden ersetzt. Aufteilung und Skalierung werden
komplett neu geschrieben.

---

*Für Claude:* `PlayerScaling.scaled()` (Rundung), `factor("health")` aus `*-health-per-extra-player`.
`BossFight.heavenWaveSize()`, `OphanielPrelude.angelsFor()` per Formel. `ServantManager.mixFigures()`: `share` =
feste Aufteilung (größte Reste) bei `alive == null`, sonst Gewicht. `BalanceFile` Stand 23.
