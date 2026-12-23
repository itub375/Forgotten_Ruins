# Forgotten Ruins 0.29.2 – Camael und Focalor, Skelett für alle Diener

Stand 28.10.2026 · Nachbesserung zu 0.29.1 nach deinem Test. **Ressourcenpaket unverändert** (0.27.0), geändert haben sich Haltungen und Skelettdaten in `statues.json` im Plugin. `balance.yml` unverändert.

## Was sich ändert

1. **Focalor: die dritte Zacke reißt nicht mehr ab.** Ursache: Dreizack und Zacke sind zwei Teile mit verschiedenem Mittelpunkt. Der Client blendet jedes Teil für sich über (geradlinig verschoben, um die eigene Mitte gedreht). Bei großen Drehungen liefen sie auseinander, die Zacke drehte sich in die andere Richtung.
   - **Alle Diener haben jetzt ein Skelett** wie Michael (seit 0.25.1): Das Plugin rechnet die Zwischenhaltungen selbst, jedes Gelenk dreht für sich, die Kette wird jeden Tick neu verknüpft. Gehaltenes bleibt fest an der Hand und in einem Stück: Dreizack, Hellebarde, Stab, Fanfare, Keule, Schwerter.
   - Focalor fliegt jetzt mit eigenen **Flughaltungen**: Dreizack schräg nach vorn, nur die Flügel schlagen. Vorher wechselte er im Flug zwischen Ruhe- und Anflughaltung, der Dreizack drehte sich dabei jedes Mal fast ganz herum.
2. **Camael – Grundangriff:** Er packt die Hellebarde **am Schaftende mit beiden Händen**, holt weit über den Kopf aus (Klinge tief hinter dem Rücken) und schlägt sie in einem Bogen nieder. Die Klinge trifft gut 3 Blöcke vor ihm auf den Boden, die Schneide nach unten.
3. **Camael – Wirbel:** Hellebarde mit beiden Händen **waagerecht quer vor dem Bauch**, die Klinge zeigt nach vorn von ihm weg. So dreht er sich im Kreis.

Vorschau der Haltungen: `docs/diener_vision.png`.

## Technisches

- `gen_pack.py`: Skelett (`rig`) auch für `diener_engel` und `diener_teufel`. Gegenprobe: Die Kette ergibt in jeder Haltung bis auf 0,000001 die bisherigen Matrizen. In Zwischenhaltungen bleibt die Lage von Zacke zu Dreizack und Klinge zu Schaft exakt gleich.
- `gen_servants.py`: Camael Haltungen 3–6 (Hellebarde gleitet im Griff ans Schaftende, beide Hände), Focalor Haltungen 1/2 als Flughaltungen.
- `StatueModels`: liest die Skelette der Diener. `Servant`: Überblendung im Plugin (Slerp je Gelenk, sanft anfahren und abbremsen), jedes Teil als fertige Zerlegung gesendet. Die geworfene Keule wird weiter ausgeblendet.

## Geprüft

- Gegen die echte Paper-API übersetzt, Haltungen gerendert und nachgerechnet.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. **Focalor:** `/fr summon diener teufel 3` → beim Fliegen, Anfliegen und Sturz bleibt der Dreizack ein Stück, Spitzen voraus.
2. **Camael:** `/fr summon diener engel 5` → packt am Schaftende, holt weit aus, schlägt nieder. Nah ran → Wirbel mit der Hellebarde quer vor dem Bauch, Klinge nach vorn.
3. **Alle Diener** (`/fr diener wave engel 6`, `teufel 6`): Bewegungen weich wie bisher, nichts löst sich mehr von der Hand. Ruckelt etwas oder flackert?
