# Forgotten Ruins 0.67.5 – Ophaniels Tod: Schutt fällt bis zum Boden, stärkerer Rückstoß

Stand 04.12.2026 · baut auf 0.67.4 auf · Rückmeldung mit Bild (schwebende Brocken, Stellen zum Steckenbleiben).
**Ressourcenpaket unverändert.**

## Was neu ist

1. **Geröll fällt bis zum Boden:** Wird Deko unter liegendem Geröll zerstört (z. B. Bänke, auf denen Trümmer vom
   eingestürzten Rand lagen), rutscht das Geröll in seiner Spalte nach unten, bis es auf dem Boden oder anderem Geröll
   liegt. Das passiert vor dem Haufen und bei jedem Nachfüllen – keine schwebenden Brocken mehr.
2. **Keine Stellen mehr zum Steckenbleiben:**
   - Platten im Geröll werden zu vollen Blöcken; obendrauf gibt es Platten nur noch, wo kein Nachbar höher ist
     (vorher konnten 1,5-Block-Stufen entstehen, die man nicht hochspringen kann). Treppen gibt es im Schutt nicht mehr.
   - Prüfung auf dem Testserver jetzt genauer: mit halben Blöcken und Kopffreiheit (2 Blöcke Luft), für jede Stehstelle
     im Umkreis von 23 Blöcken – keine eingeschlossene Stelle, kein schwebendes Geröll.
3. **Stärkerer Rückstoß:** Die Druckwelle schleudert jetzt deutlich weiter und höher (bis 8 Blöcke hinter den
   Schuttrand, Tempo bis 5,0, Schwung nach oben 1,2). Das Versetzen an den Rand bleibt nur noch als Sicherheit für den
   Fall, dass jemand an einer Wand hängen bleibt. Weiterhin kein Schaden, kein Fallschaden.

## Werte (balance.yml, `bosses.ophaniel.death`)

`blast-max-speed` 5.0 (vorher 3.2), neu `blast-overshoot` 8, `blast-lift` 1.2.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.4) bitte selbst löschen.

*Für Claude:* `CathedralDamage.settle(x, z, cap)` (Geröll einer Spalte neu von unten stapeln, Platten/Stufen → volle
Blöcke), `higherNeighbour` für Platten obendrauf. Prüfskript `/home/claude/check.py` im Arbeitsbereich: Stehstellen
mit Halbblöcken und Kopffreiheit, Rückwärtssuche von außen (Aufstieg ≤ 1 Block).
