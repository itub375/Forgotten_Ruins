# Forgotten Ruins 0.99.4 – Himmelstor bei Nacht, gereinigte Torstatuen

Stand 14.12.2026 · baut auf 0.99.3 auf · **Ressourcenpaket unverändert** · **Datapack unverändert** ·
**keine neue Welt nötig** (gilt sofort für alle Tore).

## Himmelstor-Ritual bei Nacht

Bisher wechselte der Himmel beim Öffnen immer zur Mitternacht – nachts sah man davon nichts. Jetzt gilt:
ist es **Tag**, verdunkelt sich der Himmel wie bisher zur Mitternacht; ist es **Nacht** (Zeit 12500–23500), läuft die Zeit
stattdessen vorwärts bis **Mittag**, der Himmel wird hell und danach wieder dunkel. Die Meldung lautet dann
„Alle sieben stehen. Der Himmel erstrahlt …“. Wie bisher nur für Spieler in der Nähe (eigene Spielerzeit, die
Weltzeit ändert sich nicht).

## Statuen auf den Torsockeln werden gereinigt

1 s nach dem Aufstellen wechselt die Statue langsam in die makellose Fassung, wie die Statuen in Himmel und Hölle
(Himmelstor: weiße Himmelsfassung, Höllentor: Höllenfassung, auch Michael und Behemoth). Die Teile wechseln von unten
nach oben über 3 s, dabei steigt ein goldener (Himmel) bzw. glühender (Hölle) Lichtring an der Figur hoch, am Ende
ein heller Klang. Abgebrochene Teile einer verwahrlosten Trophäe wachsen dabei wieder an.
Wird ein Tor nach neuem Bauplan neu gebaut, stehen die Statuen gleich gereinigt da.

Einstellbar in `balance.yml` → `gates.restore-delay-ticks` (20) und `gates.restore-ticks` (60).

## Bitte prüfen

1. Nachts alle sieben Statuen ans Himmelstor stellen: Himmel wird hell, danach wieder Nacht.
2. Tagsüber: wie bisher Verdunkelung.
3. Statue auf einen Sockel stellen: nach 1 s wechselt sie langsam von unten nach oben in die saubere Fassung.

*Für Claude (0.99.4):* `GateManager.heavenRitual()` mit `isNight()` → Ziel `NOON` statt `MIDNIGHT`;
`DecoStatues.restore(anchor, finish, delay, duration)`; `GateManager.gateFinish()`. Gebaut aus der 0.99.3-JAR:
nur `GateManager*.class`, `DecoStatues.class`, `balance.yml` und `paper-plugin.yml` ersetzt (javac 25.0.1, Temurin).
