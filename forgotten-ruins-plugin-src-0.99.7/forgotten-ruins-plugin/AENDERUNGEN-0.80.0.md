# Forgotten Ruins 0.80.0 – Paket B: Funkeln, Himmels-Spawnpunkte, Arena-Teufel, Skalierung (Gerüst)

Stand 07.12.2026 · baut auf 0.79.0 auf · **Ressourcenpaket unverändert** · `balance.yml` wird automatisch auf Stand 21 angehoben.

## 1. Sparkles an den Todes-Truhen

Alle vier Überreste funkeln, solange noch Beute drin liegt. Jeder Boss hat eigene Partikel:

- **Satans Keule:** Glut und Flämmchen
- **Ophaniels Ring:** helles Licht
- **Michaels Schwert:** goldener Glanz
- **Behemoths Axt:** Flammen und Asche

Etwa alle 2 s blitzt ein heller Funke auf, damit man den Überrest auch aus der Ferne sieht. Ist er leer, hört das Funkeln
auf und er bleibt still als Deko liegen.
Einstellbar unter `bosses.remnant.sparkle`: `amount` (Menge), `range`, und `empty: true`, wenn auch leere Überreste funkeln sollen.

## 2. Himmels-Diener erscheinen im Kreis um das goldene Viereck

Die Wellen im Ophaniel-Kampf stehen nicht mehr in zwei Reihen vorn im Chor. Sie erscheinen gleichmäßig verteilt auf dem
äußeren Ring der Windrose (Radius 9) um das goldene Viereck und schauen zur Mitte. Passen nicht alle auf einen Ring,
kommt ein zweiter 3 Blöcke weiter außen dazu. Bei jeder Welle ist der Kreis etwas gedreht.
Einstellbar unter `bosses.wave-ring` (`radius`, `ring-step`, `spacing`; `enabled: false` = altes Verhalten).

## 3. Arena-Teufel: mehr und aufmerksamer

- **Zielwahl:** Ein Teufel nimmt jetzt jeden Spieler im Umkreis von **40** Blöcken ins Visier (vorher 12) und lässt erst
  ab **60** Blöcken ab (vorher 20). Untereinander raufen sie nur noch, wenn kein Spieler in der Nähe ist. Vorher
  prügelten sie sich lieber gegenseitig und fielen deshalb kaum auf.
- **Nachschub in Satans Phasen:** Damit die Arena im Kampf gegen Satan nicht leer ist, steigen alle 8 s Teufel mit
  Lavafontäne und Grollen aus dem Sand, bis mindestens **3 / 4 / 6** (Phase 1 / 2 / 3) unterwegs sind. Es kommen höchstens
  2 auf einmal, mit mindestens 10 Blöcken Abstand zu den Spielern. Je weiterem Spieler sind es +20 %.
  Während der Verletzungs-Animation, der Lava-Heilung und des Todes kommen keine nach.
- **Beschwörung (Phase 3):** 3 statt 2 Teufel. Die Obergrenze steigt von 4 auf 10, weil der Nachschub mitzählt.
- Einstellbar unter `bosses.satan.reinforcements` und `servants.devil.arena`.

## 4. Mehrspieler-Skalierung – Gerüst, wartet auf deine Tabelle

Für Satan, Ophaniel, Michael und Behemoth gibt es unter `bosses.player-scaling` je eine Liste für Leben und Schaden.
Der erste Wert gilt für 1 Spieler, der zweite für 2 und so weiter. Bei mehr Spielern gilt der letzte Wert.
**Vorläufig stehen alle Werte auf 1.0, es ändert sich also noch nichts.** Sobald deine Tabelle da ist, trage ich sie ein.

So wirkt es: Treffer **auf** den Boss werden durch den Lebens-Faktor geteilt (wirkt wie mehr Leben, die Lebensleiste bleibt
richtig). Treffer **vom** Boss werden mit dem Schadens-Faktor malgenommen. Gezählt werden Spieler im Überleben- oder
Abenteuermodus im Umkreis von 64 Blöcken.

## 5. Höllenportal-Textur – offen

Dafür fehlt noch dein Referenzbild bzw. deine Beschreibung.

## Testen

- **Funkeln:** `/fr test endkampf`, Satan besiegen. Die Keule funkelt, der Testüberrest auch ohne Beute.
- **Himmel:** Ophaniel-Testkampf, dann `/fr boss wave`.
- **Arena-Teufel:** `/fr test endkampf`. Nach kurzer Zeit tauchen Teufel auf, mit `/fr boss phase 2|3` mehr.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.79.0) bitte selbst löschen.

---

*Für Claude:* `BossRemnants.startSparkles()` (Titel → Partikel), `BossFight.ringSpots()` und `reinforce()`/`farSpot()`,
`SatanGiant.giantPhase()`/`transitioning()`, neue Klasse `boss/PlayerScaling` (Listener HIGH, vor der Phasenprüfung in
`BossManager.onDamage` HIGHEST), `BossManager.fightOfEntity()`. `BalanceFile` Stand 21.
