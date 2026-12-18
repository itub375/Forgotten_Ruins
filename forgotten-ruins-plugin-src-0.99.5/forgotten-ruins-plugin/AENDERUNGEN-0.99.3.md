# Forgotten Ruins 0.99.3 – Kreuzritter-Gesicht, Treppen in Festung und am Himmelstor

Stand 14.12.2026 · baut auf 0.99.2 auf · **Ressourcenpaket geändert** (nur `anhaenger.png`) · **Datapack geändert**
(Vorlage der Festung) · **neue Welt nötig** (Festung und Himmelstor entstehen beim Bauen).

## Kreuzritter

1. **Gesicht wie beim Dorfbewohner:** Die Gesichtsseite ist jetzt Pixel für Pixel die des Dorfbewohners (Braue in
   Zeile 6, Augen in Zeile 7 direkt über der Nase, Wangen und Mund unten), nur mit blauer Iris. Vorher saßen Braue und
   Augen eine Zeile zu hoch und der Mund fehlte. Die Nase hat jetzt auch die Farben der Dorfbewohner-Nase.
2. **Flackern beim Laufen:** Die Figur hat drei Haltungen (bereit, Schritt A, Schritt B), jede mit eigenem Bereich in
   der Textur. Das leichte Pixelrauschen wurde für jede Haltung neu gewürfelt, deshalb wechselten die Pixel bei jedem
   Schritt. Jetzt ist das Rauschen je Fläche fest (Figur, Teil, Quader, Seite) und in allen Haltungen gleich. Das gilt
   auch für die Satanisten.

## Treppen

1. **Festung (Bastion):** Die gerade Treppe im Westflügel (Wachstube → Waffenkammer) endete eine Stufe unter dem
   oberen Boden. Beim Bauen der Vorlage werden gerade Treppenläufe jetzt wie bei Kirche und Kloster geprüft und die
   fehlende erste/letzte Stufe ergänzt (hier 2 Stufen, die Treppe ist 2 breit). Zusätzlich habe ich die ganze Festung
   mit einer Wegsuche geprüft (vom Tor aus, ohne Springen): Es gibt keine weitere Treppe mit Sprung. Wendeltreppen und
   Bergfried (halbe Stufen) waren schon in Ordnung.
2. **Himmelstor:** Die schwebende Treppe von der Insel nach unten lag komplett einen Block zu tief, oben musste man auf
   den Inselweg springen. Jetzt liegt die oberste Stufe auf Höhe des Wegs.

## Bitte prüfen

1. Kreuzritter neben einem Dorfbewohner: gleiches Gesicht (Mund, Augenhöhe), nur blaue Augen.
2. Kreuzritter laufen lassen: Gesicht und Robe bleiben ruhig, nichts flackert.
3. Festung: Treppe im Westflügel ohne Sprung nach oben.
4. Himmelstor: Treppe ohne Sprung auf die Insel.

## Einspielen

`FR-einspielen.bat` starten. Die neue JAR liegt schon in `D:\MC-test\plugins`; die alte 0.99.2 dort bitte löschen
(oder das Skript machen lassen).

*Für Claude (0.99.3):* `gen_anhaenger.paint()` mit `_face_rng()` je Fläche, `VILLAGER_FACE`/`VILLAGER_NOSE` aus der
Vanilla-Textur; `build_fortress.fix_stairs()` vor `save()`; `GateBuilder.heavenStairs()` mit `y = f - k`.
Gebaut aus der 0.99.2-JAR: nur `GateBuilder*.class`, Festungsvorlage, `paper-plugin.yml` und `anhaenger.png` im
Ressourcenpaket ersetzt (javac 25 gegen die Server-Bibliotheken).
