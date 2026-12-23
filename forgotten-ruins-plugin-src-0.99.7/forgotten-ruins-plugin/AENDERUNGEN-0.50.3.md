# Forgotten Ruins 0.50.3 – Zuschauer: Anpassungen nach dem ersten Test

Anpassungen zu Paket 1C (0.50.2). Kompiliert gegen Paper 26.3 (Build 252), **im Spiel noch nicht getestet**.

## 1 · Wann gejubelt wird

- **Viel Schaden in kurzer Zeit:** Die Ränge jubeln erst, wenn ein Spieler in der Arena innerhalb von **3 Sekunden
  mindestens 8 Schaden (4 Herzen)** abbekommt. Einzelne kleine Treffer lösen nichts mehr aus.
- **Ein Teufel stirbt, aber nicht durch einen Spieler**, sondern z. B. durch einen anderen Teufel oder in der Lava: Jubel.
- Besiegt ein Spieler einen Teufel, buhen die Ränge wie bisher.
- Hinweis: Hat ein Spieler den Teufel in den letzten 5 Sekunden vor seinem Tod getroffen, zählt Minecraft ihn als Töter.
  Dann buhen die Ränge.

## 2 · Jubel-Bewegung

Beim Jubel springen **alle** Zuschauer fast gleichzeitig zweimal hoch und reißen die Arme nach oben. Vorher standen
manche still, und die Sprünge kamen verteilt.

## 3 · Geräuschkulisse

Solange die Ränge besetzt sind, läuft ein **durchgehendes Gemurmel**: sechs Stücke von je 20 Sekunden, nahtlos
hintereinander, aus deinen Dateien `Random_4` und `Random_6`. Dazu kommt alle **6–15 Sekunden ein einzelner
Zwischenruf** aus `Random_1`–`Random_3`. Verlässt du das Kolosseum, endet das Gemurmel.

## 4 · Mehr Abwechslung, Lautstärke

- **Jubel:** 7 Varianten (die beiden alten Ausschnitte, Jubel_2–4 und zwei Ausschnitte aus Jubel_5).
- **Buhrufe:** 5 Varianten (der alte, Buh_1–4).
- Minecraft wählt jedes Mal zufällig eine Variante.
- Stille am Anfang und Ende ist weggeschnitten. Buh_3, Jubel_5 und Random_6 hatten über eine Minute Stille am Ende.
- **Lautstärke:** Jubel und Buhrufe sind deutlich lauter als in 0.50.2 (etwa +5 dB). Das Gemurmel liegt rund 13 dB
  darunter, die Zwischenrufe dazwischen.

## Neue Werte in balance.yml (`spectators`)

- `cheer.damage-threshold` (8.0) und `cheer.damage-window-seconds` (3.0)
- `cheer.on-devil-death` (true)
- `cheer.hops` (2)
- `ambience.enabled`, `ambience.murmur-volume` (0.6), `ambience.shout-volume` (0.7), `ambience.shout-min-seconds` (6),
  `ambience.shout-max-seconds` (15)

Die Lautstärken gehen bis 1.0. Lauter als die Datei selbst geht in Minecraft nicht, deshalb sind Jubel und Buhrufe schon in
den Dateien lauter gemacht.

## Einspielen

Plugin und **Ressourcenpaket** haben sich geändert (neue Klänge). Alte JAR löschen, neue Welt.

## Testen

1. Zum Kolosseum: Das Gemurmel setzt ein, ab und zu ein Zwischenruf. Ist es zu laut oder zu leise, `murmur-volume` anpassen.
2. In der Arena mehrere Treffer kurz hintereinander einstecken: Alle springen und jubeln. Ein einzelner leichter Treffer
   löst nichts aus.
3. Zwei Teufel gegeneinander kämpfen lassen, ohne selbst zuzuschlagen: Stirbt einer, wird gejubelt.
4. Selbst einen Teufel besiegen: Buhrufe.
5. Mehrmals `/fr crowd cheer` und `/fr crowd boo`: Die Klänge wechseln.
