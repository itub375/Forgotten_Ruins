# Forgotten Ruins 0.84.1 – Labor: Figuren stehen fest, Angriffe gerade nach vorn, kein Brennen

Stand 09.12.2026 · baut auf 0.84.0 auf · Ressourcenpaket und `balance.yml` unverändert.

## 1. Figuren bleiben in der Mitte und drehen sich nicht

- Im Labor **läuft keine Figur mehr** auf dich zu und **dreht sich nicht** nach dir um. Michael, Behemoth und die Diener
  stehen in der Mitte und schauen nach **Süden** (grüne Achse), also zu deinem Startplatz.
- Angriffe mit Bewegung (Sprung, Sturzflug, Sprint, Stoß, Wirbel, Satans Drop …) laufen ganz normal ab. Danach steht die
  Figur sofort wieder auf ihrem Platz.
- In der Arena gilt das auch für **Satan**: Er bleibt an seiner Landestelle und schaut dorthin, wo du beim Start standest.
  **Ophaniel** teleportiert, weicht aus und läuft nicht mehr. Im Flug bleibt er auf seiner Höhe.

## 2. Angriffe gehen gerade nach vorn

Alles, was sonst auf dich zielt, trifft jetzt eine Stelle **gerade vor der Figur**, im selben Abstand, in dem du gerade
stehst. Stehst du 8 Blöcke entfernt, landet Satans Drop 8 Blöcke vor ihm, auch wenn du seitlich stehst. So kannst du
Reichweiten testen, indem du dich weiter weg oder näher hinstellst.

Das gilt für:

- **Satan:** Drop, Feuerstrahl
- **Behemoth:** Feuerspeien
- **Ophaniel:** Lichtsäule, Sturzflug des Löwen, Ringe, Lichtbälle, Blick
- **Diener:** Lichtbälle, Stoß, Feuerschweif, Sturzflug, Sprung, Feueratem, Wirbel, Sturzangriff, Keulen- und Trankwurf

Ob du getroffen wirst, hängt weiter davon ab, wo du wirklich stehst. Stellst du dich neben die Zone, kommt nichts an.

## 3. Michael und Behemoth brennen nicht mehr

Ursache: Die Laborwelt stand fest auf Mittag, und die unsichtbaren Körper sind Zombies. Jetzt ist dort immer **Nacht**.
Unsichtbare Lichtquellen über der Plattform halten sie trotzdem taghell. Zur Sicherheit wird jede Laborfigur außerdem
sofort gelöscht, falls sie doch Feuer fängt.

Die bestehende Laborwelt wird beim nächsten `/fr labor` automatisch umgestellt.

---

*Für Claude:* `LabZones.setAnchor/anchor/aim()`. Puppet-Sperren in `faceTowards()`/`walk()` (Satan, Michael, Behemoth,
OphanielForm), `move()/teleport()/evade()` (OphanielBoss), `face()` (Servant). `aim()` an den Zielstellen (Drop,
Feuerstrahl, Feuerspeien, Lichtsäule, Löwen-Sturzflug, Ringe, Lichtbälle, Blick, Diener-Fähigkeiten,
`ServantEffects.lightBall`). `ArenaBoss.attacking()`, `Servant.busy()`, `DamageLab.snapBack()`; Laborwelt Zeit 18000 +
`LIGHT`-Blöcke auf Y+5.
