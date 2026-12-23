# Forgotten Ruins 0.65.0 – Ophaniel: Auftritte, Musik und Feinschliff

Stand 03.12.2026 · Operation 2 „Angelsrevolution“ · baut auf 0.64.0 auf · kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
**Ressourcenpaket geändert** (drei Musikstücke, ~13 MB mehr): Spieler laden es beim nächsten Betreten neu.

## Auftakt (Phase 1)

1. **Ort:** Ophaniel betet jetzt **auf dem goldenen Viereck in der Mitte der Vierung** (Bauplan x 0, z −14), Blick zum Altar. Dort beginnt auch Phase 1.
2. **Nur der Mittelgang:** Bis der Kampf beginnt, kann man nur den Mittelgang entlang laufen, bis 4 Blöcke vor Ophaniel. Wer seitlich in die Bänke, Seitenschiffe, aufs Querhaus oder Treppen hoch will, wird in den Gang zurückgesetzt („Ophaniel betet. Bleib im Mittelgang.“).
3. **Zeitablauf:** **16 s nach dem Betreten** steht Ophaniel auf, die Tore schließen sich, dann folgt der **Monolog mit 17 s**: Aufstehen 1,5 s, sechs Einblendungen zusammen 13,5 s, „Beseitigt diesen Schandfleck!“ 2 s. Danach beginnt der Kampf.
4. **Musik Phase 1** beginnt, sobald man die Kathedrale betritt.

## Rückkehr zu Phase 2 (nach Welle 1)

Schuss-Engel und Chor halten **2 s** inne. Dann **wird es dunkel**, der **Chor beginnt zu spielen** und der **Löwe erscheint hoch über dem goldenen Viereck**. Er schwebt kurz mit ausgebreiteten Flügeln und **stürzt dann durch den großen Radleuchter** auf das goldene Viereck. Im Anflug ist er unverwundbar. **Mit der Landung** startet Phase 2: Die Musik von Phase 2 beginnt, die Schuss-Engel schießen wieder und es wird hell.

## Rückkehr zu Phase 3 (nach Welle 2)

Chor und Schuss-Engel **verstummen** (2 s), dann **wird es dunkel** und die **Musik von Phase 3** beginnt. Über dem goldenen Viereck **erscheint langsam eine helle Kugel** (5 s), die aufleuchtet. Danach **fliegen die vier Ringe einzeln heran**, je einer aus **Norden (Altar), Osten, Süden (Portal) und Westen**, im Abstand von 2 s und je 3 s Flug. Nach **15 s** steht Ophaniel. Während des Aufbaus ist er unverwundbar und greift nicht an. Danach singt und schießt der Chor wieder und es wird hell.

## Kampf

- **Menschengestalt geht langsam** (Tempo 55 %) **und hält Abstand**: Ist ein Spieler näher als 8 Blöcke, weicht er zurück. Ist er weiter als 14 Blöcke weg, kommt er etwas näher. Dazwischen geht er gemächlich im Bogen um den Spieler herum.
- **Treffer an Ophaniel → Engel stürmen:** Alle Engel am Boden (Bank-Engel, Wellen) werden **6 s lang 30 % schneller** und laufen direkt auf den Spieler zu, der getroffen hat. Sie halten dabei keinen Abstand. Jeder Treffer verlängert die Zeit. Balkon- und Empore-Engel bleiben, wo sie sind.
- **Heilen** hat eine eigene **Abklingzeit von 30 s**.
- **Kreuze:** Die Schadensfläche ist **größer** (Radius 3,0 statt 1,6), der Warnkreis passt sich an. **Wer direkt getroffen wird**, also im Fall oder genau unter dem Einschlag, ist **1 s betäubt** (kein Laufen, kein Springen, Einblendung „Betäubt!“).
- **Kronleuchter zerstörbar:** Alle Kronleuchter, auch die hohen und der große Radleuchter der Vierung, gehen kaputt. Ein Treffer lässt den **ganzen Leuchter herabstürzen** (Klirren, Trümmer). Der **Löwe fliegt beim Sturzflug durch die Leuchter hindurch** und reißt sie mit, beim Aufsteigen wie beim Sturz. Bei einer Niederlage wird alles repariert, nach einem Sieg bleiben die Schäden wie bisher.

## Musik

- Drei Stücke aus deinen Dateien „Ophaniel Phase 1/2/3.MP3“, je 13:35 min, als OGG im Ressourcenpaket.
- Ein Stück beginnt mit seiner Phase (Phase 1: Betreten, Phase 2: Landung des Löwen, Phase 3: sobald es dunkel ist) und läuft bis zum Start der nächsten Phase, auch durch die Welle hindurch. Ist die Phase länger, **beginnt es von vorn**. Bei Sieg, Niederlage oder Verlassen der Arena verstummt es.
- Die Musik läuft über den Lautstärkeregler **„Jukebox/Notenblöcke“**. Die normale Minecraft-Musik wird dabei angehalten.
- Wer mitten in einer Phase dazukommt, hört das Stück von vorn, weil Minecraft nicht mittendrin einsetzen kann.

## Testen

- `/fr test auftakt`: Teleport in den Mittelgang und Gebet. Nach 16 s beginnen Aufstehen und Monolog.
- `/fr boss auftritt 2` bzw. `/fr boss auftritt 3`: Rückkehr zu Phase 2 (Löwe stürzt) bzw. 3 (Kugel und Ringe) direkt ansehen.
- `/fr boss phase 1|2|3`: springt ohne Auftritt in die Phase, startet aber die passende Musik.

## Werte (balance.yml)

- `bosses.ophaniel.intro`: `stand-up-seconds` 16, `trigger-distance` 0, `aisle-only`, `aisle-half-width` 2.2, `aisle-stop` 4, `turn-seconds` 1.5, `line-seconds`, `command-seconds` 2.0.
- `bosses.ophaniel.rally`: `seconds` 6, `speed-bonus` 0.3.
- `bosses.ophaniel.entrances`: `enabled`, `silence-seconds` 2, `lion-height` 30, `phase3-seconds` 15. `bosses.ophaniel.phase3-entrance`: `core-seconds` 5, `ring-gap-seconds` 2, `ring-fly-seconds` 3, `ring-distance` 26.
- `bosses.ophaniel.music`: `enabled`, `volume`, `length-seconds`.
- `forms.mensch`: `keep-distance-min` 8, `keep-distance-max` 14, `walk-speed` 0.55, `stroll-seconds` 4, `heal-cooldown-seconds` 30. `forms.mensch.crosses`: `radius` 3.0, `direct-radius` 0.9, `stun-seconds` 1.0, `wobble-radius` 3.6.
- `forms.loewe`: `fly-break-radius` 2.4, `entrance-hover-ticks` 30. `bosses.ophaniel.damage.chandeliers` true.

*Für Claude:* Musik `boss/BossMusic` (Klänge `forgotten_ruins:music.ophaniel_phase1..3`, `stream: true`, Dateien in `tools/static/assets/forgotten_ruins/sounds/music`, aus den MP3s mit ffmpeg: 32 kHz Stereo, Vorbis q0). Auftritte in `BossFight` (`startEntrance`, `tickEntrance`, `finishEntrance`, `endShow`, `goldSpot`, `keepInAisle`, `rallyAngels`, `testEntrance`), Zustand `RETURNING` mit `entrance > 0`. Löwe `OphanielForm.entranceDive/entranceLanded` (fester Landepunkt `forcedGoal`), `crashThrough`, `stroll`. Aufbau `OphanielBoss(…, assembleTicks)` mit `tickAssembly` (Ringe über Verschiebung in der Transformation). Kronleuchter `CathedralBuilder.chandelierAt/chandelierBox/crossingZ`, `CathedralDamage.chandelier/dropChandelier`. Posten anhalten `ServantManager.holdPosts/choirStartNow`, `Choir.startNow`. Engel stürmen `Servant.rally`. Betäubung `HolyCrosses.stun` (vorübergehende Attribut-Modifikatoren).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.64.0) bitte selbst löschen, dann wie immer mit neuer Welt starten.
