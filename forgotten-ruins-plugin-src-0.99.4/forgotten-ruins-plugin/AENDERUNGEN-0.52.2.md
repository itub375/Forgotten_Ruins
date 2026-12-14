# Forgotten Ruins 0.52.2 – Arena-Teufel, Satans Gang, Beben, Intro

Baut auf 0.52.1 auf. Nur Plugin und `balance.yml` geändert, Ressourcenpaket gleich. Kompiliert gegen Paper 26.3
(Build 252), im Spiel noch nicht getestet. Bestehende Welt aus 0.52.x geht.

## Teufel in der Arena priorisieren Spieler

Gilt für die Teufel der Wellen und die von Satan geworfenen. Draußen bleibt alles wie bisher.

- Ein Spieler **näher als 12 Blöcke** wird sofort zum Ziel, auch mitten in einer Rauferei.
- Sie **verfolgen** ihn, bis er **weiter als 20 Blöcke** weg ist.
- Ohne Spieler-Ziel greifen sie andere Teufel oder Mobs an, die **näher als 4 Blöcke** sind, und verfolgen sie **bis 8 Blöcke**.
- Ist niemand in der Nähe, **laufen sie zufällig in der Arena herum**, mit mindestens 6 Blöcken Abstand zum Rand.
- Werte in `servants.devil.arena` (`player-lock`, `player-lose`, `devil-lock`, `devil-lose`, `wander-margin`).

## Satans Gang

- Die Schritte hängen jetzt an der **gelaufenen Strecke**, nicht mehr an der Zeit: alle 2,2 Blöcke ein Schritt
  (`bosses.satan.arena.stride`). Der Übergang zur nächsten Beinhaltung dauert so lange wie der Schritt. Die Beine
  bewegen sich dadurch langsamer und passen zum Tempo.
- Er läuft etwas schneller: `bosses.satan.arena.speed` 0.32 (vorher 0.26).
- Größerer `stride` = langsamere Beine.

## Beben bei der Landung

Bisher kam das Beben erst 2 s nach dem Aufsetzen und nur im Umkreis von 8 Blöcken. Jetzt passiert es **genau beim
Aufsetzen**:
- großer Explosionseffekt, Netherrack-Splitter, Lava-Spritzer, Rauch, tiefer Knall;
- **jeder Spieler am Boden wird kurz angehoben** (ganze Arena bebt, `landing-jolt`);
- dazu wie bisher 4 Schaden und Rückstoß im Umkreis von 8 Blöcken.

## Vor dem Kampf: Intro

1. Die Ränge sind lauter (Gemurmel und Zwischenrufe 1.0 statt 0.6/0.7). In den Gängen und auf den Wegen vor dem
   Kolosseum hört man sie noch, leiser werdend bis 45 Blöcke außerhalb der Mauer (`spectators.sound-reach`).
2. Betritt ein Spieler die Arena (durchs Tor), erscheint Satan auf dem Thron und **die Ränge jubeln** (3,5 s).
3. Dann **verstummen** sie (Gemurmel aus, 1,5 s Stille).
4. Satans Worte groß in **roter Schrift**, jeweils mit Grollen bzw. Lachen auf dem Thron:
   „Willkommen in meiner Arena, törichte Narren!“ · „HA HA HA HA HA!“ · „Möget ihr geschlachtet werden!“
5. Erst dann kommt der **Countdown (5 s)**, und die **Ränge jubeln wieder**. Danach schließen sich die Gitter.

Verlässt man die Arena während des Intros, bricht es ab; beim nächsten Betreten beginnt es neu.
`/fr test boss satan` überspringt Intro und Countdown wie bisher.
Sätze und Zeiten in `bosses.satan.intro` (`lines`, `line-seconds`, `cheer-seconds`, `silence-seconds`, `enabled`).
Eine Zeile nur aus „HA“ lässt Satan lachen.

## Einspielen

Alte JAR (0.52.1) in `D:\MC-test\plugins` löschen, 0.52.2 liegt schon dort.
