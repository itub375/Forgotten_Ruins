# Forgotten Ruins 0.66.3 – neue Zuschauer-Klänge (Satan-Kolosseum)

Stand 04.12.2026 · baut auf 0.66.2 auf · **nur Ressourcenpaket geändert**, Plugin-Code unverändert.

## Was neu ist

Deine lautstärke-angepassten MP3s aus `D:\XboxGames\Mods\FR\Sounds` (die Dateien mit `(1)` im Namen) sind eingebaut:

| Datei | wird zu | Verwendung |
|---|---|---|
| Buh_1 … Buh_4 | `crowd/boo2` … `boo5` | Buhrufe |
| Jubel_2 … Jubel_4 | `crowd/cheer3` … `cheer5` | Jubel |
| Jubel_5 | `crowd/cheer6` (0–7,5 s), `cheer7` (7,8–15,8 s) | Jubel |
| Random_1 … Random_3 | `crowd/shout1` … `shout3` | Zwischenrufe |
| Random_4 | `crowd/murmur1` … `murmur5` (je 20 s) | Gemurmel |
| Random_6 | `crowd/murmur6` (20 s) | Gemurmel |

`boo1`, `cheer1` und `cheer2` (die ältesten Ausschnitte) sind unverändert.

## Bearbeitung

- **Lautstärke so übernommen, wie du sie eingestellt hast** – nichts normalisiert oder angehoben. Nur `cheer3` ist um 0,5 dB
  abgesenkt, weil sie genau bei 0 dB lag und sonst knacken könnte.
- Alle neuen MP3s waren **13:34 Minuten** lang (der Rest war Stille, wohl die ganze Projektlänge exportiert). Die Stille
  am Ende ist weggeschnitten, jede Datei bekommt eine kurze Ausblendung (Gemurmel 0,5 s ein/aus, damit die Stücke nahtlos
  ineinander laufen).

## Lautheit im Vergleich (LUFS, höher = lauter)

| | alt (0.66.2) | neu |
|---|---|---|
| Jubel / Buhrufe | −12 (alle gleich) | −10,6 bis −14,4 |
| Zwischenrufe | −20 | −21,7 bis −25,5 (leiser) |
| Gemurmel | −24 bis −27 | −20 bis −26 (murmur4 deutlich lauter) |

Sind Gemurmel oder Zwischenrufe im Ganzen zu laut/leise: `spectators.ambience.murmur-volume` bzw. `shout-volume` in der
`balance.yml` (max. 1.0 – lauter als die Datei geht nicht).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.66.2) bitte selbst löschen. Keine neue Welt nötig. Beim ersten
Join lädt der Client das geänderte Ressourcenpaket neu.

## Testen

`/fr crowd cheer` und `/fr crowd boo` mehrmals; zum Kolosseum gehen und Gemurmel/Zwischenrufe anhören.

*Für Claude:* JAR = 0.66.2-JAR mit ersetztem `forgotten_ruins_resourcepack.zip` (gleiche Reihenfolge/Zeitstempel) und
Version in `paper-plugin.yml`; in den Quellen `tools/static/assets/forgotten_ruins/sounds/crowd/*.ogg` und `build.gradle`
aktualisiert. Umwandlung: ffmpeg, Stille-Ende per silencedetect −55 dB, libvorbis q5, 44,1 kHz Stereo.
