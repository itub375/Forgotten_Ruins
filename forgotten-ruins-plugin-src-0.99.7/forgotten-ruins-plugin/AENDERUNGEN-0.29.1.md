# Forgotten Ruins 0.29.1 – Diener V3–V5 nachgebessert

Stand 28.10.2026 · Nachbesserung zu 0.29.0 nach deinem Test. **Ressourcenpaket unverändert** (0.27.0), geändert haben sich nur Haltungen (in `statues.json` im Plugin). `balance.yml` wird auf Stand 5 gehoben: Werte, die noch auf dem Standard von 0.29.0 stehen, bekommen die neuen Standards, eigene Werte bleiben.

## Was sich ändert

1. **Raphael schwebt hoch.** Sein Körper (auch die Trefferbox) hält sich **5 Blöcke über dem Boden**, außerhalb der Reichweite von Schwert und Axt. Er steigt und sinkt sanft mit dem Gelände, unter niedrigen Decken entsprechend tiefer. Nach einem Teleport erscheint er gleich in dieser Höhe. Über dem Abgrund (Rand der Himmelsinsel) bleibt er auf seiner Höhe.
   - **Teleport: 10 s Abklingzeit.** Ausgelöst, wenn ein Spieler waagerecht näher als 6 Blöcke ist (also auch, wenn du direkt unter ihm stehst), ihn nicht sieht oder weiter als 18 Blöcke weg ist.
   - Herunterholen: Bogen, Armbrust, Dreizack, Wurftränke.
2. **Gabriel teleportiert sich nach jedem Treffer weg** (8–13 Blöcke), nicht nur während eines Lieds. Höchstens alle halbe Sekunde. Holt er gerade aus, bricht das ab. Während eines Lieds gilt weiter: Lied bricht ab, Teleport, 20 s Pause.
3. **Camael:**
   - **Grundangriff neu:** Er nimmt die Hellebarde in beide Hände, holt über den Kopf aus (Klinge hinter dem Kopf) und schlägt sie vor sich auf den Boden. Getroffen wird, wer nahe der Einschlagstelle (ca. 3 Blöcke vor ihm) oder auf der Linie davor steht. Splitter, Schlagklang. Nicht mehr der Stoß mit dem Schaft.
   - **Wirbel neu:** Hellebarde waagerecht mit beiden Händen nach vorn gestreckt, die ganze Figur dreht sich gleichmäßig im Kreis (30° je Tick), kein Hin- und Herzucken mehr.
4. **Focalor:**
   - **Dreizack mit den Spitzen voraus.** Beim Anflug zeigen die Spitzen schräg nach vorn unten, im Sturz liegt er waagerecht wie ein Pfeil, Arm und Dreizack weit voraus.
   - **Sturzflug als ein fließender Bogen:** aus der Flughöhe hinab, durch dich hindurch (bzw. knapp vorbei, wenn du ausweichst) und auf der anderen Seite 6 Blöcke weiter wieder 4 Blöcke hoch. Die Figur neigt sich dabei mit der Flugbahn (vorn tief beim Sturz, vorn hoch beim Aufsteigen). Dauert knapp 1 s, danach kreist er gleich weiter. Am tiefsten Punkt hebt er sich knapp über den Boden, statt hängen zu bleiben.

Vorschau der Haltungen: `docs/diener_vision.png`.

## Werte (`balance.yml`)

| Pfad | neu |
|---|---|
| `servants.figures.engel.v3.hover-height` | 5 (Flughöhe Raphael) |
| `servants.angel.teleport.min-seconds` / `max-seconds` | 10 / 10 |
| `servants.angel.halberd` | `impact-radius: 1.6`, Ausholen 13 Ticks, Nachlauf 12 |
| `servants.angel.whirl.spin-degrees` | 30 |
| `servants.devil.plunge` | `aim-height`, `exit-distance: 6`, `exit-height: 4`, `speed: 0.9`, `recover-ticks: 2`; `overshoot` entfällt |

## Technisches

- `gen_servants.py`: Camael Haltungen 3–6 beidhändig mit eigenem Handgelenk der Hellebarde; Focalor 5–6 mit gedrehtem Dreizack und Kippen um die Hüfte. Die Statuen-Fassung von Camael übernimmt Ausholen/Zuschlagen mit.
- `Servant`: Raphael ohne Schwerkraft mit Höhenregelung (`hoverHold`), Sturzflug als quadratische Bézierkurve mit Neigung der Figur (`pitch` in der Grundmatrix), Hellebardenschlag `halberdChop`, Treffer-Teleport für Gabriel.
- `BalanceFile`: Stand 5.

## Geprüft

- Gegen die echte Paper-API übersetzt.
- Haltungen gerendert, Bogen des Sturzflugs nachgerechnet (geht durch die Brust des Spielers, 0,8 s).
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. **Raphael:** `/fr summon diener engel 3` → steigt auf ca. 5 Blöcke. Mit dem Schwert nicht erreichbar, auch nicht direkt darunter. Darunter stellen → Teleport, danach mind. 10 s keiner.
2. **Gabriel:** `/fr summon diener engel 4`, schlagen (auch ohne Lied) → er ist sofort weg.
3. **Camael:** `/fr summon diener engel 5` → beidhändiges Ausholen über den Kopf, Schlag auf den Boden vor ihm. Nah ran → Wirbel mit waagerecht ausgestreckter Hellebarde. Sieht das Ausholen gut aus?
4. **Focalor:** `/fr summon diener teufel 3` → Spitzen voraus, Sturz im Bogen durch dich und auf der anderen Seite wieder hoch, ohne Halt. Stimmt die Neigung (nicht rückwärts oder kopfüber)?
