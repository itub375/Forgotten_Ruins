# Forgotten Ruins 0.54.1 – Fix: Nether-Altar fehlte

Baut auf 0.54.0 auf. Ressourcenpaket gleich. **Neue Welt nötig.**

## Fehler

In 0.54.0 entstand im Nether **kein Altar**: `/fr nether tp shrine` führte an eine leere Stelle.

**Ursache:** Das Dorf benutzte den Blocknamen `minecraft:chain` (Brunnen und Laterne am Firstbalken). In MC 26.x heißt
der Block `minecraft:iron_chain`. Der ungültige Name warf beim Bauen einen Fehler, und damit fiel der ganze Altar samt Dorf aus.
Die Kirche war nicht betroffen.

## Behoben

- Kette heißt jetzt `iron_chain`.
- Alle 48 Blockvarianten des Dorfs gegen die Paper-API geprüft (alle vorhanden).
- **Absicherung:** Scheitert das Dorf künftig aus irgendeinem Grund, wird es übersprungen (Warnung im Server-Log), der Altar
  selbst entsteht trotzdem.

## Einspielen

Alte JAR (0.54.0) in `D:\MC-test\plugins` löschen, 0.54.1 liegt schon dort. Neue Welt anlegen, dann `/fr nether tp shrine`.
