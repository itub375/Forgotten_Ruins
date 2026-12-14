# Forgotten Ruins 0.63.0 – Paket 2E: Ophaniels Angriffe

Stand 03.12.2026 · Operation 2 „Angelsrevolution“ · Test im Spiel offen

## Menschengestalt (AR14)
- **Heiliges Kreuz** (`kreuze`): 3 Kreuze + 1 je Spieler in der Arena fallen aus der Decke, eines genau auf jeden Spieler, die übrigen daneben. Vorher Lichtkreis mit Kreuz am Boden.
  - Trifft ein Kreuz einen **Seitenbalkon** (Querhaus-Plattform) oder Deko, reißt es ein **Loch** hinein und fällt weiter.
  - Am Kirchenboden bleibt es **schräg stecken**, die **Bodensteine ringsum wackeln** kurz. Nach **5 s** löst es sich in Licht auf.
- **Heilen** (`heilen`): Arme ausgebreitet, alle verbündeten Engel (Welle und Balkon-/Empore-Posten) werden geheilt, um jeden steht kurz eine **helle Lichtsäule**. Nur wenn jemand verletzt ist.
- **Heuschreckenplage** (`plage`): **50 Heuschrecken** brechen aus dem Boden, springen und fliegen auf die Spieler zu. **Jede zirpt einzeln** (eigener Klang `boss.locust.chirp`). Leben 30 s; neue Plage erst, wenn weniger als 10 übrig sind.
  - Neues Modell: echte Wanderheuschrecke, grün-braun, ½ Block, Flügelschlag aus zwei Bildern.
- Das **Heilige Licht** aus 2D bleibt als vierter Angriff.

## Löwengestalt (AR15)
- **Heilige Blitze** (`blitze`): Der Löwe **duckt sich**, die **Augen leuchten**, ein gerader Blitz auf Körperhöhe (trifft auch beim Springen); er **dreht sich beim Speien langsam mit**.
- **Biss** (`biss`): Maul weit auf, kurzer Satz nach vorn, zuschnappen. Neue Haltungen `biss_auf`, `biss_zu`.
- **Tatzenschlag** (`tatze`) wie bisher.
- **Sturzflug** (`sturzflug`): Flügel aus, **sehr hoch hinauf** (bis unters Gewölbe, ~24 Blöcke), zielt über dem Spieler, **stürzt sich auf ihn** (neue Haltung `sturz`, Augen leuchten). Beim Aufprall **schlagen Blitze ein**, der **Boden bebt**, **Deko und Säulen gehen teils zu Bruch** (die Hauptsäulen der Schuss-Engel nie). Durch Seitenbalkone kracht er hindurch.
- Augen leuchten nur bei Blitzen und Sturzflug (neues Augen-Modell).

## Engelsgestalt (AR16)
- **Ringwurf** (`ringe`, ersetzt „Das Rad löst sich“): Ophaniel wirft **drei seiner Ringe in drei Richtungen**, jeder zufällig **senkrecht, waagrecht oder schräg**. Sie fliegen bis zu 22 Blöcke weit, schneiden durch Bänke, Deko und Säulen und werden **nur von den Hauptsäulen oder der Außenwand** aufgehalten. Danach **fliegen sie zurück** (treffen auch auf dem Rückweg).
- **Free Fall** (`freier_fall`): Lichtkreis unter 2 Spielern, dann werden sie 13 Blöcke hochgerissen und fallen. Die **Druckwelle (Drop) entfällt**.
- **Lichtsäulen** brennen sich durch die Einrichtung, **Leuchtkugeln** sprengen beim Aufprall ein kleines Loch.

## Zerstörung der Kathedrale (Teil von AR21)
- Zerstörbar: alles im Innenraum vom Boden bis 18 Blöcke hoch (Bänke, Deko, Leuchter, Säulen, Seitenbalkone).
- Geschützt: Fußboden, Außenwände, die **Vierungspfeiler mit Uriel-Balkonen und Treppen**, Chor-Empore mit Orgel und Wendeltreppen, Truhen.
- **Niederlage → alles wird repariert. Sieg → Schäden bleiben.** Beim Abschalten des Servers wird ebenfalls repariert.
- Testbefehl `/fr boss reparieren`.

## Testbefehle
- `/fr boss phase 1|2|3`, dann `/fr boss attack <kreuze|heilen|plage|licht>` (Mensch), `<tatze|biss|blitze|sturzflug>` (Löwe), `<ringe|freier_fall|…>` (Engel)
- `/fr ophaniel pose biss_auf|biss_zu|sturz|blitz_speien`

## Werte (balance.yml, Startwerte)
`bosses.ophaniel.forms.mensch.{heal-*, crosses.*, plague.*}`, `bosses.ophaniel.forms.loewe.{bite-*, bolt-*, dive-*, ranged-chance}`, `bosses.ophaniel.rings.*`, `bosses.ophaniel.free-fall.*`, `bosses.ophaniel.damage.*`. balance-version unverändert 19 (fehlende Werte = Standard).

## Technik (für Claude)
- Neu: `boss/CathedralDamage` (zerstörbar/geschützt, Kugel/Säule/Ringscheibe, Wackeln, Wiederherstellen per BlockState), `boss/HolyCrosses`, `boss/LocustSwarm` (unsichtbare Endermilben + ein Item-Display je Heuschrecke). `BossFight.damage()`, `restoreDamage()` (in `fail` und `shutdown`), `allies()`.
- `OphanielForm`: Angriffe Mensch/Löwe (`choose`, `tickBolt`, `tickBite`, `tickDive` mit Schwerkraft aus im Flug).
- `OphanielBoss`: `WHEEL = "ringe"` mit Liste `thrown` und `away[]`, `FREE_FALL`.
- Modelle: `tools/gen_heuschrecke.py` (in `gen_pack` eingebunden, gebacken wie die Zuschauer), Löwen-Haltungen 11–13 in `gen_ophaniel_gestalten.py` (`blitz_speien` jetzt geduckt, `CROUCH`), Löwenaugen in `gen_pack.eye_model` (Quader mit Stil `eye`). Zirpen synthetisch erzeugt: `tools/static/.../sounds/boss/zirpen1-4.ogg`.
