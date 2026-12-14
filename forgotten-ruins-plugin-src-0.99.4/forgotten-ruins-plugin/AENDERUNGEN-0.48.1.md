# Forgotten Ruins 0.48.1 – Kloster-Bäume, Schnee, keine rohen Kirchen am Spawn

Nach dem Test von 0.48.0 (15.11.2026).

## Bäume auf dem Klostergelände (Fehler aus 0.48.0)

- Im Test kamen **0 Bäume** heraus. Die Bäume baut das Plugin jetzt **selbst aus Blöcken** (Stamm und Krone, Laub
  verrottet nicht) statt über den Baumgenerator von Minecraft: Eiche, Birke, Fichte (Kegel), Azalee (mit Wurzelerde), Kirsche.
- Etwas großzügiger: Pflaster und Wege direkt am Stamm stören nur noch, wenn sie im Umkreis von 2 Blöcken liegen; Moos zählt als Boden.
- Das Log nennt jetzt die Gründe, falls Stellen ausgelassen werden:
  `Kloster …: N Bäume auf dem Gelände gepflanzt (ausgelassen: a kein Gras, b zu nah an Bauten, c Weg/Pflaster, d Bau gescheitert; Boden y …)`.
  Falls wieder 0 herauskommt, bitte diese Zeile schicken.
- Ohne neue Welt testbar: beim Kloster `/fr site decor` → Bäume (und Schnee) werden erneut gesetzt, nur in freie Stellen.

## Schnee in kalten Biomen

- Steht ein Ort ganz oder teilweise in einem **kalten Biom** (dort, wo es schneit), legt das Plugin wie der Weltgenerator
  eine **Schneeschicht** auf alles, was oben frei liegt: Boden, Laub, Mauerkronen. Gras darunter wird verschneit.
- Gilt für alle Orte in der Oberwelt (Kloster, Kirche, Friedhof/Obstgarten, Altar), auch für die Böschung ringsum
  (`sites.snow-margin: 12` in `balance.yml`). Beim Kloster erst nach den Bäumen, damit auch die Kronen Schnee bekommen.

## Abgehackte Kirche am Spawn

- **Ursache:** Die Chunks rund um den Spawn erzeugt der Server, *bevor* das Plugin startet. In genau diesen Chunks durfte
  Minecraft die Kirche noch selbst aus dem Datapack setzen – roh, ohne Geländeanpassung. Das Plugin hat sie danach als
  alten Ort erkannt und den Obstgarten nachträglich angebaut (Log: „Neuer Ort: church bei 45 57 115“).
- **Fix:** Die Datapack-Strukturen der Oberwelt (Kirche, Friedhof, Altar, Kloster) setzen nur noch eine unsichtbare
  Markierung, wie im Nether schon seit 0.33.1. `/locate` funktioniert weiter. Gebaut wird nur noch vom Plugin.
- Folge: Ein Ort, der *ganz* in den Spawn-Chunks läge, entsteht dort gar nicht mehr (statt roh). Orte, die nur teilweise
  hineinragen, baut das Plugin wie bisher nach.

## Einspielen

Plugin **und** Datapack sind geändert (steckt beides in der JAR). **Neue Welt** anlegen. Die alte
`forgotten_ruins-0.48.0.jar` aus `plugins` löschen.
