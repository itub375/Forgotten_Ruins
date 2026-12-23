# Forgotten Ruins 0.67.0 – Operation „Toppings“, TP9: Ophaniels Tod

Stand 04.12.2026 · baut auf 0.66.3 auf · erster Punkt aus Paket TP-A (Todesanimationen). **Ressourcenpaket unverändert**
(gleiche Datei wie 0.66.3), Spieler laden nichts neu. Auf dem Testserver in der Arbeitsumgebung geprüft (Ablauf läuft
durch, Ring steht, Beute gespeichert, übersteht einen Neustart, keine Fehler im Log). Im Spiel mit Spieler noch nicht getestet.

## Ablauf (etwa 14 s)

Der letzte Treffer in Phase 3 tötet Ophaniel nicht mehr sofort:

1. **Teleport:** Lichtblitz, er erscheint über dem **goldenen Viereck** (7,5 Blöcke hoch). Ab jetzt unverwundbar.
   Die Kampfmusik bricht ab, Chor und Schuss-Engel verstummen, alle anderen Engel vergehen in Licht. Es wird dunkel.
   Die Bossleiste zeigt „Ophaniel vergeht …“.
2. **Wirbeln (5 s):** die vier Ringe drehen sich immer schneller, ihre Achsen kippen immer wilder; der Ton steigt.
3. **Heller und heller (4 s):** die Ringe leuchten auf, der Kern wächst zu einer großen Lichtkugel.
   Ab der Hälfte brechen **18 Sonnenstrahlen** (gold und weiß) aus ihm heraus und drehen sich langsam.
4. **Implosion (1,5 s):** Sog – Ringe, Strahlen und Kern schrumpfen in die Mitte, Licht strömt hinein, Spieler werden
   angezogen. Dann die **Druckwelle**: Blitz, Knall, die Dunkelheit verschwindet, Spieler fliegen weg
   (**kein Schaden, auch kein Fallschaden**), Einrichtung rund um das goldene Viereck wird zerstört, der Boden bebt.
5. **Der große äußere Ring** fällt leuchtend und sich drehend herab, schlägt ein und **bleibt senkrecht im goldenen
   Viereck stecken** (Ringfläche quer zum Mittelschiff, vom Hauptportal aus von vorn zu sehen). Beim Aufschlag schließen
   sich seine Augen. 2 s später: „Ophaniel ist besiegt“.

## Der Ring ist die Truhe

- **Rechtsklick auf den Ring** öffnet „Beute des Ophaniel“ (27 Plätze) mit derselben Beute wie bisher in der Truhe
  (Belohnungen + Bonusbeute).
- Gemeinsam für alle Spieler; der Inhalt bleibt auch nach einem Neustart erhalten.
- Leer bleibt der Ring als **Deko** stehen. Er lässt sich nicht zerstören.

## Testen

1. `/fr test boss` in der Kathedrale, dann `/fr boss phase 3` und warten, bis die Ringe da sind.
2. Ophaniel töten – oder **`/fr boss tod`** (neu) für den Ablauf sofort.
3. Im Testkampf steckt der Ring **ohne Beute** da und verschwindet nach 2 Minuten (`bosses.remnant.test-seconds`).
   Echte Beute gibt es nur bei einem echten Sieg.
4. Danach `/fr boss reparieren` für die Einrichtung, `/fr boss unlock ophaniel` für einen neuen Versuch.

## Werte (balance.yml, `bosses.ophaniel.death.*`)

`enabled` (false = wie früher sofort besiegt mit normaler Truhe) · Zeiten `spin-seconds` 5, `glow-seconds` 4,
`implode-seconds` 1.5, `fall-seconds` 1.5, `linger-seconds` 2 · `height` 7.5 · `spin-max`, `wild`, `core-max` ·
Strahlen `rays`, `ray-length`, `ray-width` · Sog `suck-radius`, `suck-strength` · Druckwelle `blast-radius`,
`blast-push`, `break-radius-core` 7, `break-radius-ground` 11, `wobble-radius` · Ring `fall-extra-height`,
`fall-turns`, `ring-sink` 0.7.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.66.3) bitte selbst löschen. Neue Welt wie immer.

*Für Claude:* Ablauf in `boss/OphanielBoss` (Abschnitt „TP9“: `startDeath`, `tickDeath`, `deathRings`, `spawnRays`/
`rayMatrix`, `suck`, `blast`, `land`; feste Ringlage `ringRestCenter`/`ringRestMatrix`). Auslöser in
`BossManager.onDamage` (tödlicher Treffer in Phase 3 → `BossFight.startDeath`, danach unverwundbar), Ende über
`BossFight.ophanielDied` → `win` → `placeRing`. Während des Todes scheitert der Kampf nicht an einer leeren Arena.
**Überreste allgemein in `boss/BossRemnants`** (Item-Display + Interaction-Box, Beute als Bytes im PDC der Box,
`spawn(modelAt, base, model, matrix, breite, höhe, titel, filler, test)`) – für Satans Keule, Michaels Schwert und
Behemoths Axt wiederverwenden. Testserver: wie in 0.66.1; `fr boss start`, `fr boss phase 3`, `fr boss tod` direkt
hintereinander per FIFO (ohne Spieler läuft der Tod trotzdem zu Ende).
