# Forgotten Ruins 0.82.2 – Satan-Spawnpunkte gleichmäßig um das Lavaloch

Stand 08.12.2026 · baut auf 0.82.1 auf · Ressourcenpaket und `balance.yml` unverändert.

## Spawnpunkte lagen „hinten“ – behoben

Ursache: Die Ellipsen wurden um die gespeicherte „Arenamitte“ gelegt. In der Hölle ist das aber der Platz **vor Satans
Thron** (10 Blöcke nördlich), nicht die Mitte des Bodens. Dadurch war alles Richtung Thron verschoben, und vorn am
Haupttor kam kaum etwas an.

- **Wellen:** Beide Ellipsen (27 × 16 und 18 × 11) liegen jetzt um das **Lavaloch**, also die echte Mitte der Arena.
  Damit sind die Teufel rundherum gleichmäßig verteilt, auch vorn zum Haupttor hin.
- **Nachschub in Satans Phasen:** Die Zufallsstellen hatten denselben Fehler. Den südlichen Streifen zum Haupttor
  erreichten sie nie. Jetzt geht die ganze Arena.

Satans Landeplatz und seine Angriffe benutzen weiter den Platz vor dem Thron, daran ändert sich nichts.

## Testen

`/fr test spawnpunkte` in der Hölle: W1–W4 sollten rundum um das Lavaloch stehen.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.82.1) bitte selbst löschen.

---

*Für Claude:* `CathedralManager.arenaCenter(HELL)` = (0.5, floor, CENTER_Z = -10) ist der Platz vor dem Thron.
Neu `BossFight.floorCenter()` (Hölle: 0.5/0.5 = Lavaloch); genutzt in `ellipseSpots()` und `wanderSpot()`.
