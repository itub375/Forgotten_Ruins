# Forgotten Ruins 0.67.1 – Ophaniels Tod: Säulen, Dach und Krater

Stand 04.12.2026 · baut auf 0.67.0 auf · Wünsche nach 0.67.0. **Ressourcenpaket unverändert.** Auf dem Testserver
geprüft (Säulen, Turm und Boden weg, Ring steht im Krater, keine Fehler, keine Lag-Warnungen). Im Spiel noch nicht getestet.

## Was neu ist

1. **Chor und Schuss-Engel verschwinden sofort**, wenn Ophaniel auf 0 fällt (in Licht, statt nur zu verstummen).
2. **Der Sog verschlingt die Hauptsäulen:** die vier Vierungspfeiler samt Eckbalkonen und Balkontreppen werden
   abgerissen, ein Teil der Blöcke fliegt drehend und schrumpfend in den Kern. Nahes zuerst, dann immer schneller.
3. **Das Dach wird hineingezogen:** über den Säulen Gewölbe, Vierungsturm und Turmspitze im Umkreis von 14 Blöcken um
   die Vierung (darunter auch der Radleuchter). Danach steht die Vierung zum Himmel offen.
   Mit der Druckwelle **stürzt der Rand des Lochs ein** (Ring von 5 Blöcken, Höhe 30–62): Trümmer fallen herab und bleiben
   als Geröll liegen. **Kein Schaden an Spielern**, auch nicht durch Einstürze.
4. **Kleiner Krater**, wo der Ring einschlägt: Radius 3, in der Mitte 2 Blöcke tief, außen 1; Grund aus Kies, Bruchstein,
   Tuff, Kalzit; am Rand aufgeworfene Platten und rissige Steine. Der Ring steckt jetzt im Kratergrund.

Der Sog dauert dafür länger: **Wirbeln 4,5 s, Aufleuchten 3,5 s, Sog 4 s**, Fall 1,5 s, danach 2 s – insgesamt etwa
15,5 s. Die Chor-Empore mit Orgel bleibt unberührt.

Testkampf und Niederlage stellen alles wieder her (Säulen, Dach, Boden). Nach einem echten Sieg bleibt die Kathedrale
zerstört.

## Testen

`/fr test boss` → `/fr boss phase 3` → `/fr boss tod`. Danach `/fr boss reparieren`.

## Werte (balance.yml)

`bosses.ophaniel.death`: `crater-radius` 3 (0 = kein Krater), `crater-sink` 1.0 · `rip.enabled`, `rip.roof-from` 36
(ab hier Dach statt Säulen), `rip.roof-radius` 14, `rip.shown` 260 (sichtbar fliegende Blöcke), `rip.shown-share`,
`rip.collapse-width` 5, `rip.collapse-from` 30, `rip.collapse-to` 62, `rip.collapse-share` 0.55.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.0) bitte selbst löschen.

*Für Claude:* `CathedralDamage`: `forceBreak` (ohne Schutz, außer Boden/Empore/Behälter), `deathCells` (Pier-Zonen aus
`mainPier` bis `roof-from`, darüber Zylinder; etwa 12 000 Blöcke), `roofCollapse` (nutzt `collapse` mit
`quietCollapse`), `crater`, `quiet(boolean)`. `OphanielBoss`: `ripStep`/`flyIn` im Sog, Rest beim Knall,
`craterSink()` in `ringRestCenter` und `BossFight.placeRing` (Box-Fuß im Krater).
