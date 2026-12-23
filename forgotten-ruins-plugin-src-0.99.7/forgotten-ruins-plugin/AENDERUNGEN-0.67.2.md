# Forgotten Ruins 0.67.2 – Ophaniels Tod: Lichtsäule und Schutthaufen

Stand 04.12.2026 · baut auf 0.67.1 auf · **Ressourcenpaket unverändert.** Auf dem Testserver geprüft (Schutt liegt rund
um den Krater bis 2–3 Blöcke hoch, keine Fehler). Im Spiel noch nicht getestet.

## Was neu ist

1. **Große Lichtsäule zur Druckwelle:** im Moment des Knalls schießt eine Säule aus Licht (weiß außen, gold innen,
   hell leuchtend) vom goldenen Viereck durch das offene Dach in den Himmel, Radius 4,5, 140 Blöcke hoch. Sie steht
   2,5 s in voller Breite, wird dann in 1,5 s schmal und erlischt. Dazu Funkenregen entlang der Säule und tiefer Klang.
2. **Schutthaufen in der Vierung:** etwa 1 s nach dem Knall regnen 120 Brocken aus der Höhe herab, danach liegt rund
   um den Krater (frei bis 4,5 Blöcke um die Mitte) ein großer Haufen aus Kalzit, Diorit, Quarz, Bruchstein, dazu
   Stufen und Platten obendrauf und vereinzelt vergoldete Reste: innen bis 5 Blöcke hoch, nach außen flacher bis
   Radius 14, vereinzelte Brocken bis 19. Wo ein Spieler steht, wird nichts gesetzt. Das Geröll bleibt zerstörbar.
   Zusätzlich liegt wie bisher das Geröll vom eingestürzten Rand.

Testkampf und Niederlage räumen alles wieder weg.

## Testen

`/fr test boss` → `/fr boss phase 3` → `/fr boss tod`. Danach `/fr boss reparieren`.

## Werte (balance.yml, `bosses.ophaniel.death`)

`pillar.enabled`, `pillar.radius` 4.5, `pillar.height` 140, `pillar.seconds` 2.5, `pillar.fade-seconds` 1.5 ·
`rubble.enabled`, `rubble.inner-radius` 4.5, `rubble.radius` 14, `rubble.max-height` 5, `rubble.scatter-radius` 19,
`rubble.falling` 120.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.1) bitte selbst löschen.

*Für Claude:* `CathedralDamage.rubblePile` (fallende Displays, dann Blöcke nach 24 Ticks, gemerkt in `saved`/`rubble`),
`OphanielBoss.lightPillar` (drei BlockDisplays, in `rays` geführt, damit `remove()` aufräumt).
