# Forgotten Ruins 0.93.0 – Trophäen: leuchtende Augen im Dunkeln

Stand 10.12.2026 · baut auf 0.92.0 auf · **nur Java-Code und `balance.yml`**, Ressourcenpaket unverändert.

## Leuchtende Augen wie beim Enderman

Aufgestellte Trophäen (Engel und Teufel als Deko, auch auf den Tor-Sockeln und in Kathedrale/Kolosseum) bekommen im
Dunkeln leuchtende Augen, unabhängig vom Licht ringsum voll hell wie beim Enderman. Es sind dieselben Augen, die die
jagenden Statuen in ihrer Wut zeigen.

- **dunkel** heißt: am Kopf der Figur höchstens Lichtstufe 7 durch Fackeln, Lampen usw., und zusätzlich Nacht oder kein
  Himmelslicht (Höhle, Innenraum). Im Nether und End zählt nur das Kunstlicht.
- tagsüber im Freien oder neben einer Fackel: normale Steinaugen
- geprüft alle 2 s für Trophäen im Umkreis von 64 Blöcken um Spieler; die Augen drehen beim Posenwechsel mit
- gilt für alle Figuren, auch die verwahrlosten und die Trophäen von Michael und Behemoth

Werte (`balance.yml`, `items.trophy`): `glowing-eyes: true` (aus = false), `eyes-max-light: 7`.

## Bitte prüfen

1. Trophäe in einer Höhle oder nachts aufstellen: Augen leuchten (spätestens nach 2 s)?
2. Fackel daneben stellen bzw. Tag werden lassen: Augen wieder normal?
3. Rechtsklick (andere Pose): sitzen die Augen noch richtig?

---

*Für Claude:* `DecoStatues.eyesTick()` (Timer 40 Ticks ab dem Konstruktor) → `updateEyes(anchor)`: Augen-Display
(Teil-Index 999, nicht gespeichert, Helligkeit 15) mit `v.eyesModel()` und `v.eyePoses()` nach Pose, über `parts()`
beim Einsammeln mit entfernt; `applyPose()` dreht es mit. `dark()` prüft Block- und Himmelslicht am Kopf.
