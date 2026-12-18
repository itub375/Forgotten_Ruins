# Forgotten Ruins 0.68.1 – Satans Tod spektakulärer, Keule steckt in der Lava, höhere Säulen

Stand 04.12.2026 · baut auf 0.68.0 auf · **Ressourcenpaket unverändert**. Auf dem Testserver durchgelaufen (keine Fehler,
Keule steckt in der Lava des Kraters, keine eingeschlossene Stelle). **Neue Welt nötig** (Kolosseum Bauplan-Version 5).

## Was neu ist

1. **Säulen höher:** 7–10 Blöcke statt 4–7 (oben weiter ausgefranst, Mindesthöhe 3).
2. **Satans Tod mit Steigerung, jetzt etwa 16,5 s:**
   - 0 s: taumelt, die Keule rutscht heraus und kippt um.
   - 1,5 s: sinkt **langsam** (2,5 s) auf das Knie, Beben beim Aufsetzen.
   - 4,4 s: **zuerst die Risse** – die Lavaspuren breiten sich langsam vom Knie aus über den Boden aus (ein Block je
     0,2 s, länger als vorher).
   - 8 s: **die Augen leuchten** – Augen und Pentagramm glühen rot, roter Schein mit kurzen Strahlen nach vorn, er
     beginnt zu zittern.
   - 9,3 s: bäumt sich auf und **brüllt** (lange, tiefe Schreie, Feuer aus dem Maul nach oben, Staubringe, die Arena
     wackelt). Danach glühen die Risse am ganzen Körper, die Lavaklumpen werden immer schneller.
   - 14 s: **Explosion** wie bisher (Krater, Säulen zerbersten, Spieler weg ohne Schaden).
3. **Keule in der Lava:** Beim Knall wird sie hochgeschleudert, dreht sich mit dem Kopf nach unten und rammt sich in die
   Lava am Grund des Kraters (Spritzer, Zischen). Sie steckt fast senkrecht, leicht schräg (12°), der Griff ragt heraus.
   Rechtsklick auf die Keule öffnet die Beute (vom Kraterrand aus erreichbar).

## Werte (balance.yml, `bosses.satan.death`)

Neu `club-tilt` 12 (Neigung in Grad), `club-sink` 0.5 (wie tief der Kopf in der Lava steckt).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.68.0) bitte selbst löschen. Neue Welt.

*Für Claude:* Zeiten in `SatanDeath` (`T_KNEEL_BLEND`, `T_EYES`, `T_ROAR`, `TRACE_STEP`); Augen = Fassung HEAVEN + Partikel
an `eyePoint()` (Kopfteil der Figur), danach HELL. Keule: `planClubFlight` (Quaternion `clubQ0` liegend → `clubQ1`
senkrecht, Kopf um `pivot`), `flyClub`, Klickbox 3,2 hoch auf dem Kratergrund.
