# Forgotten Ruins 0.81.0 – Arena-Grenze, Spawnpunkt-Test, betende Engel je Spieler, Handgemenge

Stand 08.12.2026 · baut auf 0.80.0 auf · **Ressourcenpaket unverändert** · neue Einstellungen kommen automatisch in die `balance.yml`.

## 1. Kein Rauswurf mehr aus dem Satan-Kampf an der Mauer und an den Toren

Bisher galt als „in der Arena“ nur eine Ellipse. Die schnitt in den Ecken ein Stück des begehbaren Bodens ab, und die
Tormündungen lagen ganz draußen. Ging man dorthin, hielt das Spiel einen für ausgestiegen.

- Jetzt zählt der **ganze Arenaboden bis an die Podiumsmauer**.
- Die **drei Tormündungen** zählen bis kurz hinter die Fallgitter mit.
- Dazu kommt eine **Gnadenfrist von 3 s**: Wer kurz draußen landet (Rückstoß, Sprung), bleibt Teilnehmer. Das gilt auch für den Himmel.

## 2. Testbefehl: Spawnpunkte ansehen

`/fr test spawnpunkte [spieler]` in der Hölle bzw. im Himmel. Alle Stellen sind **60 s** lang mit farbigen Partikelsäulen
und Beschriftung markiert. Ohne Angabe wird für die Zahl der Spieler in der Dimension gerechnet. Mit Zahl (z. B.
`/fr test spawnpunkte 3`) siehst du, wie es bei 3 Spielern aussieht.

- **Hölle:** `W1`–`W4` = die vier Wellen (rot, orange, gelb, pink). `N` = 16 Beispielstellen für den Nachschub in Satans
  Phasen (die echten Stellen sind zufällig, mindestens 10 Blöcke von den Spielern).
- **Himmel:** `W1`/`W2` = die Wellen (gold/weiß) im Kreis um das goldene Viereck. `G` = betende Engel in den Bänken.
  `B` = Balkone der Schuss-Engel. `C` = Chor-Empore.
- Im Chat steht dazu, wie viele Plätze je Welle gefunden wurden (z. B. `W4: 24/24`).

## 3. Betende Engel (Auftakt, Phase 1) je Spielerzahl

Neue Liste `bosses.ophaniel.intro.angels-by-players`: der 1. Wert gilt für 1 Spieler, der 2. für 2 und so weiter. Bei mehr
Spielern gilt der letzte Wert.
**Vorläufig `[8, 10, 12, 14]`**, du legst die Zahlen noch fest.

- Kommen während des Gebets weitere Spieler in die Nähe, knien in den hinteren Bänken zusätzliche Engel.
- Sind beim Kampfbeginn mehr Spieler da, springen die fehlenden Engel gleich kampfbereit mit auf.

## 4. Kleine Handgemenge zwischen den Teufeln

Seit 0.80 stürzten sich alle Teufel auf die Spieler. Jetzt geht ab und zu ein Teufel auf einen anderen in der Nähe los,
und die beiden raufen eine Weile miteinander. Das sieht man am Brüllen und an den wütenden Partikeln.

- Jeder Teufel würfelt **alle 5 s mit 15 %**, aber nur, wenn **kein Spieler näher als 6 Blöcke** ist und ein anderer Teufel
  höchstens 7 Blöcke entfernt steht.
- Sie raufen **6–12 s**, dann jagen sie wieder die Spieler.
- Höchstens **35 %** der Teufel raufen gleichzeitig. Die Schläge machen nur **40 %** Schaden, damit sie sich nicht gleich umbringen.
- **Kommt ein Spieler auf 3 Blöcke heran oder trifft einen der beiden, ist das Handgemenge sofort vorbei**, und er wird zum Ziel.
- Einstellbar unter `servants.devil.arena.scuffle`.

## Testen

- **Grenze:** `/fr test endkampf`, dann in die Ecken und zu den Toren laufen. Der Kampf muss weiterlaufen.
- **Spawnpunkte:** in der Hölle bzw. im Himmel `/fr test spawnpunkte` oder `/fr test spawnpunkte 4`.
- **Betende Engel:** `/fr test auftakt` (mit mehreren Spielern bzw. nach Änderung der Liste).
- **Handgemenge:** `/fr test endkampf` und Abstand zu den Teufeln halten.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.80.0) bitte selbst löschen.

---

*Für Claude:* `ColosseumBuilder.inArenaLoose()` (Boden ringDistance < 0.75 + Tormündungen), `CathedralManager.inArenaLoose`
für HELL, `BossFight.participants()` mit `lastSeen`/`GRACE_TICKS` (60). `BossFight.showSpawnPoints()` mit TextDisplays,
`FrCommand.showSpawns`. `OphanielPrelude.angelsFor()`/`benchSpots()`/`topUpAngels()`, `BossFight.nearbyCount()`.
`Servant`: `scuffleUntil`/`scufflePartner`, `tryStartScuffle()`, `joinScuffle()`, `endScuffle()`, Abbruch in
`arenaTarget()` und `struckByPlayer()`, Schaden ×`damage-factor` in `brawlHit()`.
