# Forgotten Ruins 0.42.1 – Kopfüber-Kirchen werden angelegt

Stand 01.11.2026 · baut auf **0.41.1** (hängende Statuen schauen in den Raum) und 0.42.0 (Kartenkette im Nether) auf.
0.42.0 fehlte der Fix aus 0.41.1, der ist jetzt drin. **Ressourcenpaket unverändert** (0.29.0). **Neue Welt** zum Testen
empfohlen; in einer bestehenden Welt werden schon gebaute, aber nicht angelegte Kirchen nachträglich angelegt.

## Fehler

In Kopfüber-Kirchen waren die Truhen leer, es erschienen keine Statuen und damit auch keine Karten. Kirchen am Boden,
Altäre und Klöster liefen normal.

**Ursache laut Log:** Die Kopfüber-Kirche wurde gebaut, aber nie als Ort angelegt (keine Zeile „Neuer Ort: Kirche
kopfüber“). Erst beim Anlegen bekommen die Truhen ihre Beute, und nur angelegte Orte setzen Statuen auf die Sockel.

Woran es genau hing, verrät das Log nicht, es gab keine Fehlermeldung. Im Code gab es aber drei Schwachstellen, die
genau so wirken. Alle drei sind behoben:

1. **Einer zur Zeit, der älteste zuerst:** Orte wurden nacheinander angelegt. Kam der älteste nicht weiter (z. B. weil
   ein Chunk nie fertig geladen wurde), warteten alle anderen für immer, auch die Kirche, vor der man stand.
   Jetzt laden alle Orte ihre Chunks gleichzeitig. Weitergebaut wird der älteste, dessen Chunks schon da sind.
2. **Chunks wieder entladen:** Ein Chunk wurde erst bei der nächsten Prüfung festgehalten (alle 10 Ticks). Wurde er
   vorher wieder entladen, ging das Laden von vorn los. Jetzt wird er sofort beim Laden festgehalten. Schlägt das Laden
   fehl, steht das im Log, statt dass der Ort ewig wartet.
3. **Kein Sicherheitsnetz:** Ein Ort, von dem schon Chunks stehen, der aber nie zum Anlegen vorgemerkt wurde, blieb so.
   Jetzt prüft das Plugin alle 10 s und legt ihn nachträglich an (Log: „gebaut, aber nicht vorgemerkt – wird jetzt
   angelegt“).

Dazu: Der Kopfüber-Baustein reichte Beute-Tabellen der Truhen nicht weiter. Bisher fiel das nicht auf, weil die Truhen
ihre Beute beim Anlegen bekommen; jetzt ist es trotzdem richtig.

## Neu im Log und in `/fr nether plan`

- Hängt ein Ort länger als 30 s, meldet das Log jede halbe Minute Stufe, geladene Chunks und Fortschritt, z. B.
  „Nether-Ort nether_church_3_-2 (kopfüber) seit 45 s nicht angelegt: Stufe 0 (Chunks laden), Chunks 22/25 geladen,
  3 in Arbeit“.
- `/fr nether plan church` zeigt bei Orten, die gerade entstehen, die Stufe des Anlegens oder „noch nicht zum Anlegen
  vorgemerkt“.

## Testen

1. Neue Welt, `/fr nether tp church kopfueber`, etwa 10 s warten.
2. Im Log muss „Neuer Ort: Kirche (Nether) kopfüber …“ stehen. Dann: Statuen hängen unter den Sockeln, Truhen haben
   Beute, in jeder zweiten Kirche liegt eine Karte zum Kloster.
3. Fehlt die Zeile, bitte das Log schicken. Die neuen Meldungen zeigen dann, wo es hängt.

## Technik

- `WorldgenSites`: Stufe 0 läuft für alle Jobs, Stufen 1–4 für den ältesten bereiten; Chunk-Ticket im Lade-Callback
  (`whenComplete`, auf dem Hauptthread); `watchdog()` alle 30 s; `adoptStarted()` alle 10 s; Planzeile mit Stufe.
- `MirrorCanvas.loot()` reicht an die gespiegelte Stelle weiter.
- `Statue`: Fix aus 0.41.1 übernommen.
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt, ohne Fehler; Jar mit denselben Dateien wie 0.41.1.
