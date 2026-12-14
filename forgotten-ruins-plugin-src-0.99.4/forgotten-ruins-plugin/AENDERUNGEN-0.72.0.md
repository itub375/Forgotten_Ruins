# Forgotten Ruins 0.72.0 – TP13: Michaels Lichtrisse und Flügelbruch

Stand 06.12.2026 · baut auf 0.71.0 auf · **Ressourcenpaket geändert** (nur neue Dateien für Michael, alles andere
unverändert), Spieler laden es einmal neu. Keine neue Welt nötig. Gebaut und gegen die Paper-API übersetzt;
**im Spiel noch nicht getestet**.

Vorschau abgenommen (06.12.: „sieht gut aus“). Entscheidungen: goldenes Licht in den Rissen (Gegenstück zu Behemoths
Lava), 4 feste Stufen wie bei Behemoth, der Flügel bricht ab und bleibt liegen.

## Was neu ist

Michael bekommt mit sinkenden HP immer mehr **Risse, aus denen goldenes Licht dringt**, in 4 Stufen:

| Stufe | ab HP | wo |
|---|---|---|
| 1 | 75 % | Rumpf, Umhang, Schwertarm |
| 2 | 50 % | **der linke Flügel bricht ab**; dazu Becken, linker Arm, der andere Flügel |
| 3 | 25 % | dazu Beine, Kopf und Schild |
| 4 | 10 % | überall deutlich mehr Risse, Augen und Mund leuchten |

- Heller, fast weißer Kern, goldener Schein, warmer Rand. Risse einer Stufe bleiben in den nächsten erhalten und werden
  dort **länger**. Das Schwert bleibt heil.
- **Beim Erreichen einer Stufe:** Stein bricht, Splitter und Lichtfunken spritzen, Michael stöhnt (Stufe 4 zusätzlich
  ein erlöschender Leuchtfeuer-Klang).
- **Dauernd:** goldener Staub, Lichtfunken und feine Steinkrümel aus den Rissen, mehr je Stufe, ohne Pulsieren.
- **Flügelbruch (Stufe 2):** der linke Flügel (Schildseite) bricht mit Steinsplittern und Licht ab, kippt, fällt neben
  Michael flach zu Boden (Aufschlag mit Staubwolke) und **bleibt bis zum Kampfende liegen**; seine Bruchstelle leuchtet
  nach. Am Rücken bleibt ein **Stumpf mit leuchtender Bruchstelle**.
- **Sieg:** der Flügel liegt noch etwa 6 s und zerfällt dann wie Michael zu Staub. Die Risse bleiben im Tod sichtbar.
- **Niederlage / Reset:** Michael steht wieder **heil und mit beiden Flügeln** auf dem Sockel, der Flügel am Boden
  verschwindet.

## Testbefehl

- **`/fr michael wunde <0–4>`**: Läuft ein Kampf, werden seine HP knapp unter die Schwelle der Stufe gesetzt, und die
  Risse kommen wie im echten Kampf (ab 2 bricht der Flügel ab). Eine kleinere Zahl setzt Risse und Flügel zurück.
  Ohne Kampf zeigt die Figur auf dem Sockel die Stufe (mit Stumpf, aber ohne Flügel am Boden; bleibt, bis der Kampf
  beginnt oder `/fr michael wunde 0`).

## Werte (balance.yml)

```yaml
michael:
  wounds:
    enabled: true     # false = keine Risse, kein Flügelbruch
    stage-1: 0.75     # HP-Anteil je Stufe
    stage-2: 0.50
    stage-3: 0.25
    stage-4: 0.10
    wing-stage: 2     # ab dieser Stufe fehlt der Flügel (0 = er bricht nie ab)
```

Fehlt der Block in deiner balance.yml, gelten diese Standardwerte.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.71.0) bitte selbst löschen.

## Stand der Roadmap (06.12.)

- TP10 Behemoths Tod (0.71.0) und TP11 Michaels Tod: von Patrick als fertig gemeldet.
- **TP13 Michael: diese Version, Test offen.**
- Offen: **TP8 Satans Tod** (Feinschliff später) und **TP12 Satans Verletzungen** (Horn ab 2/3, Arm ab 1/3), danach
  TP1–TP7.

---

*Für Claude:*
- Malen: `gen_models.michael_wounds` (Zufall je Fläche fest aus UV, Zonen über `_michael_zone`: Rumpf/Umhang/Schwertarm
  = 1, Becken/Arme/Flügel = 2, Rest = 3, Schwert nie; Stufe 4 Gesicht). In `paint` nach Moos/Rissen der Grundfassung
  aufgerufen (`finish="wundeN"`), Bruchstelle = Rückseite des ersten Quaders von `left_wing`.
- Paket: **`tools/michael_wunden.py --statues`** schreibt 4 Texturen, 64 Riss-Modelle (+ `left_wing_abgebrochen`) samt
  Item-Definitionen ins vorhandene Ressourcenpaket (aus der 0.71.0-JAR entpackt) und trägt `wundeN_model` sowie
  `broken_off_model` (nur `left_wing`) in statues.json ein. Prüft, dass Grundtextur und Grundmodelle gleich bleiben.
  `left_wing_wunde2..4` = nur der erste Quader (Stumpf). In `gen_pack.py` ist Michael noch **nicht** eingetragen
  (bei einem kompletten Lauf danach `michael_wunden.py --statues` ausführen).
- Java: `StatueModels.Part.brokenOffModel`, `MichaelFigure.part(i)`. `MichaelBoss`: `woundStageFor`, `updateWounds`
  (jeden Tick nach `updateBar`, Stufen steigen nur), `woundBurst`, `woundLight`, `breakWing` (eigenes ItemDisplay aus
  `currentMatrix(left_wing)`), `tickWing` (Tick 2: flach kippen – Dickenachse x nach oben – und 0,9 Blöcke nach außen
  fallen, 12 Ticks), `crumbleWing` (nach dem Tod per Scheduler), `testWound`. `remove()` unterscheidet Tod (Körper tot)
  und Niederlage. Konstruktor setzt `Finish.NORMAL`. `Site.michaelWound`, Befehl `/fr michael wunde`.
- Vorschau: `docs/michael_lichtrisse_vorschau.png` (`tools/michael_wunden_vorschau.py`).
