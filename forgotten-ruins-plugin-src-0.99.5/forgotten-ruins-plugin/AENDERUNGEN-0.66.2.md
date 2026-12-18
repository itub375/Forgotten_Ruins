# Forgotten Ruins 0.66.2 – Ophaniel befreit sich

Stand 04.12.2026 · baut auf 0.66.1 auf · Ressourcenpaket unverändert · Rückmeldung: Ophaniel (Engelsgestalt) ließ sich zwischen Säulen einsperren.

- **Festsitzen erkennen:** Bewegt er sich 2 s lang kaum (unter 0,6 Blöcke) und ist dabei mindestens die Hälfte seiner Züge blockiert, gilt er als eingesperrt.
- **Freisprengen:** Er zerstört dann ringsum **alles Zerstörbare** in einer Kugel, die etwas größer ist als seine Ringe (Säulen, Bögen, Balkone, Deko, Geröll). Dazu gibt es einen Lichtblitz, Lichtfunken und einen Knall. Was danach keine Stütze mehr hat, stürzt wie gewohnt ein.
- **Notfalls Teleport:** Ist um ihn nichts Zerstörbares (nur Hauptsäulen, Außenwand, Empore, Gewölbe) oder sitzt er nach dem Freisprengen beim nächsten Mal noch fest, teleportiert er sich an eine freie Stelle.
- Auch hier gilt: Niederlage → alles wird repariert, Sieg → Schäden bleiben.

## Werte (balance.yml)

`bosses.ophaniel.flight.stuck-ticks` 40 (so lange beobachten), `flight.break-free-extra` 1.5 (Kugel = Ringe + so viel).

## Testen

Ophaniel in Phase 3 (`/fr boss phase 3`) zwischen Säulen locken, bis er hängen bleibt → nach etwa 2 s sprengt er sich frei.

*Für Claude:* `OphanielBoss.checkStuck()` (jeden Tick aus `tick()`, Fenster `stuck-ticks`, `blockedHits` zählt in `hoverTo`, wenn kein Zug, nur senkrecht oder die Höhe nicht geht) → `breakFree()` (`CathedralDamage.destroyable/breakBlock` in der Kugel) → sonst `teleport()`. Auf dem Testserver nur Start geprüft (kein Kampf ohne Spieler).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.66.1) bitte selbst löschen. Eine neue Welt ist nicht nötig, aber für die neuen Werte in der `balance.yml` `FR-einspielen.bat` starten (sonst gelten die Standardwerte).
