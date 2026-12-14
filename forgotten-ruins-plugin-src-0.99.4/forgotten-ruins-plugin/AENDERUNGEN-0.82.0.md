# Forgotten Ruins 0.82.0 – Satan-Arena: Ellipse, Flug-Teufel auf Säulen, neue Gegnerwahl, ausgeglichene Mischung

Stand 08.12.2026 · baut auf 0.81.0 auf · **Ressourcenpaket unverändert** · neue Einstellungen kommen automatisch in die `balance.yml`.

## 1. Wellen auf einer Ellipse rund um die Arena

Die Boden-Teufel einer Welle stehen nicht mehr in zwei Reihen. Sie verteilen sich gleichmäßig auf einer Ellipse rund um die
Arena (32 × 18 Blöcke von der Mitte, die Arena selbst ist 40,5 × 25,5) und schauen zur Mitte. Der Startpunkt ist bei jeder
Welle anders. Säulen werden umgangen. Passen nicht alle drauf, kommt eine zweite Ellipse weiter innen dazu.
Einstellbar unter `bosses.satan.wave-ellipse`; `enabled: false` stellt die Reihen wieder her.

## 2. Flug-Teufel oben auf den Säulen

**Focalor** und **Malphas** erscheinen oben auf den Basaltsäulen der Arena. Das gilt für Wellen, Nachschub und Beschwörung.
Säulen, die Satan schon weggeschlagen hat (unter 4 Blöcke hoch), werden ausgelassen. Steht keine mehr, erscheinen sie am Boden.

## 3. Neue Gegnerwahl: der nächste Gegner, höchstens 8 s

Jeder Teufel geht auf den **nächsten Gegner** los. Das kann ein Spieler, ein anderer Teufel oder ein Mob sein (nicht die Zuschauer).

- Mit einem Gegner kämpft er **höchstens 8 s**, dann geht er zum nächsten. Den alten wählt er erst nach 5 s wieder.
- Erreicht er einen Gegner 12 s lang nicht, sucht er sich ebenfalls einen neuen.
- **Kommt ein Spieler auf 2 Blöcke heran oder greift ihn an, springt er sofort auf den Spieler um.**
- Gegen andere Teufel machen die Schläge nur 40 % Schaden.

Das Handgemenge aus 0.81 ist dadurch ersetzt.
Einstellbar unter `servants.devil.arena.foes`. Mit `player-preference: 0.5` werden Spieler bevorzugt, mit `devils: 0` gibt es
keine Kämpfe untereinander.

## 4. Ausgeglichene Mischung der Diener

Statt rein zufällig wird jetzt nach Gewicht und mit Obergrenzen gemischt.

**Satan** (`bosses.satan.mix`): gilt für Wellen, Nachschub, Thronwürfe und Beschwörung.

| Teufel | Gewicht | höchstens je Welle (1–4) | gleichzeitig (Nachschub usw.) |
|---|---|---|---|
| Asmoday, Aym, Amon | je 3 | – | – |
| Focalor (Flug) | 1 | 1 / 1 / 2 / 2 | 1 |
| Malphas (Flug) | 1 | 1 / 1 / 1 / 2 | 1 |
| Morax (Juggernaut) | 1 | 0 / 1 / 1 / 2 | 1 |

**Ophaniel** (`bosses.wave-mix`): gilt für die Wellen und die betenden Engel.

| Engel | Gewicht | höchstens je Welle (1 / 2) |
|---|---|---|
| Azrael, Jophiel | je 3 | – |
| Raphael | 2 | – |
| Camael (Juggernaut) | 1 | 1 / 2 |

Die Figuren können mit Namen oder v-Nummer angegeben werden. Die Obergrenzen wachsen nicht mit der Spielerzahl, mehr Spieler
bedeuten also vor allem mehr Asmoday, Aym und Amon.

## Testen

- `/fr test spawnpunkte` in der Hölle zeigt die Ellipse (W1–W4), die Säulen für die Flug-Teufel (**F**, lila) und den
  Nachschub (N). Im Chat steht je Welle z. B. `W4: 18/18 + 2 Flug`.
- `/fr test endkampf`: Teufel beobachten (wechseln sie nach etwa 8 s?) und auf 2 Blöcke herangehen bzw. einen anschlagen.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.81.0) bitte selbst löschen.

---

*Für Claude:* `ServantManager.mixFigures()/aliveByVariant()`, `BossFight.MIX_HELL/MIX_HEAVEN`, `flyer()`, `hellSpots()`,
`ellipseSpots()`, `pillarTops()`. `groundFigures()` nutzt `bosses.wave-mix`. `Servant`: Scuffle-Code entfernt, neu `foe`/
`foeFight`/`foeChase`/`foeRest`, `updateFoe()` (einmal je Tick), `setFoe()`, `nearestFoe()`; `arenaTarget()` und
`arenaBrawl()` lesen daraus. `struckByPlayer` → `setFoe(p)`.
