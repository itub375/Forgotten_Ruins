# Forgotten Ruins 0.68.0 – TP8: Satans Tod, Säulen in der Arena

Stand 04.12.2026 · baut auf 0.67.5 auf · **Ressourcenpaket unverändert** (gleiche SHA-1 wie 0.67.5), Spieler laden nichts neu.
Auf dem Testserver geprüft: Tod läuft durch, Keule liegt als Beutebox, Krater gestuft mit Lava, alle Säulen zerborsten,
Geröll liegt in einer Lage, **keine eingeschlossene Stelle** (jede Stelle der Arena nachgerechnet), `/fr boss reparieren`
stellt alles exakt wieder her, keine Fehler im Log. Im Spiel mit Spieler noch nicht getestet.

**Neue Welt nötig** (bzw. das Kolosseum wird neu gebaut, Bauplan-Version 4), sonst fehlen die Säulen.

## Säulen in der Arena

- 6–8 kleine Basaltsäulen wie draußen in der Hölle (Radius 1,2 oder 1,6, 4–7 Blöcke hoch, oben ausgefranst), ein paar
  Brocken am Fuß. Zufällig verteilt nach dem Weltseed, abwechselnd links und rechts.
- Frei bleiben: Streifen vom Haupttor bis zum Thron (Blick auf Satan), Lavaloch mit Stufen, die Reihen der Wellen, die
  Zugänge der Seitentore, Rand an der Podiumsmauer.
- **Satan zerstört sie** mit Keulenschlag von oben (auch entlang des Risses), Seitenschlag (die Keule schleudert die
  Brocken nach rechts), Drop, Stampfer, Ransaugen (reißt Brocken heraus und saugt sie ins Maul) und beim Gang in die Lava
  (walzt sie nieder). **Nicht** durch Feuerstrahl und Beschwörung – dafür geben die Säulen jetzt **Deckung vor dem
  Feuerstrahl**.
- Brocken fliegen und bleiben als **Geröll** liegen: immer nur **eine Lage** direkt auf dem Sand, nie gestapelt, nie
  am Lavaloch, nie wo ein Spieler steht → man kommt überall heraus.
- Thron-Bastion und Tore sind nie betroffen.

## Satans Tod (etwa 12,5 s, dort wo er stirbt)

Der tödliche Treffer tötet nicht mehr sofort, Satan ist ab dann unverwundbar, beschworene Teufel vergehen in Flammen,
die Ränge verstummen, die Leiste zeigt „Satan vergeht …“.

1. **0 s** – taumelt zurück, greift sich an die Brust, brüllt. Die **Keule rutscht aus der Hand** und kippt zur Seite
   (Aufschlag mit Staub).
2. **1,1 s** – geht auf das **linke Knie** (Beben beim Aufsetzen).
3. **2,3 s** – **verglüht**: Glutrisse am ganzen Körper, Lava tropft, Rauch. Vom Knie aus ziehen sich **7 Lavaspuren**
   über den Boden. Er **schießt Lavaklumpen** wie Asmoday, erst einzeln, dann immer schneller (zerstören Säulen, kein
   Schaden). Er zittert immer stärker, die Arena bebt.
4. **5,9 s** – bäumt sich auf: Arme und Flügel weit, Kopf in den Nacken, Gebrüll.
5. **10 s – Explosion**: die Figur zerbirst in glühende Stücke, **Krater** (Radius 4,5: außen 1, dann 2, Mitte 3 Blöcke
   tief, **Lava am Grund**, versengter Rand), **alle Säulen zerbrechen und fliegen von Satan weg** und bleiben als Geröll
   liegen, Brocken aus dem Krater, 18 Lavaklumpen, Spieler werden weggeschleudert (**kein Schaden, kein Fallschaden**).
   Die Keule wird aus dem Krater geschleudert und landet flach daneben.
6. **12,5 s** – Sieg. Die Lavaspuren erkalten zu Schwarzstein/Basalt (ein paar glühen weiter).
   **Die Keule ist die Truhe**: Rechtsklick öffnet „Beute des Satans“ (Belohnungen + Bonusbeute), leer bleibt sie als Deko.

Liegt Satan beim Tod zu nah am Lavaloch, an der Mauer oder an der Thron-Bastion (oder in der Luft/Lava), gleitet er
in der ersten halben Sekunde zur nächsten Stelle, an der der Krater ganz in die Arena passt.

Nach einem echten Sieg bleibt die Arena zerstört. Testkampf: Keule ohne Beute (verschwindet nach 2 min), Zerstörung
bleibt zum Ansehen bis `/fr boss reparieren`. Niederlage und neuer Kampf stellen alles wieder her.

Neue Haltungen: `tod_taumeln`, `tod_knie`, `tod_aufbaeumen` (ansehen: `/fr satan figur`, `/fr satan ablauf tod`).

## Testbefehle

- **`/fr test endkampf`** – von überall (auch Oberwelt) ins Kolosseum, Testmodus an, Gitter zu, Satan steht sofort in der
  Arena (keine Wellen, keine Rede). Ein Sieg zählt nicht.
- **`/fr boss tod`** – startet Satans Tod (geht jetzt auch in der Hölle).
- `/fr boss reparieren` – Säulen, Geröll und Krater zurück. (`/fr boss endkampf` = wie test endkampf, aber ohne Teleport.)

## Werte (balance.yml)

`bosses.satan.death`: `enabled`, `crater-radius` 4.5, `traces` 7, `blast-radius` 30, `blast-distance` 12,
`blast-max-speed` 2.6, `blast-lift` 0.85, `blast-clumps` 18, `ejecta` 40, `scatter-speed` 1.1 ·
`bosses.satan.pillars`: `debris-per-hit` 36, `max-debris` 220, `rubble-share` 0.6.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.67.5) bitte selbst löschen. Neue Welt.

*Für Claude:* `boss/ArenaWreck` (Säulen nur in den Spalten aus `ColosseumBuilder.arenaPillarPlan(seed)`, `guarded`
für Bastion/Tore; `hit`/`hitLater`/`tear`/`scatterAll`, Geröll `placeRubble` eine Lage, `crater`, `scorch`/`cool`,
alles mit `saved` → `restore`/`forget`). `boss/SatanDeath` (Ablauf, Zeiten `T_*`, Keule als 3 Displays aus
`MichaelFigure.currentMatrix`, `burst` zerlegt die Figur). `BossFight`: `wreck()`, `startSatanDeath`, `satanDied`,
`placeClub`, `startFinal`. `BossRemnants.spawn` mit mehreren Modellen. Haltungen nur in statues.json ergänzt mit
`tools/satan_posen_update.py` (Ressourcenpaket bleibt gleich). Prüfskripte im Arbeitsbereich: `/home/claude/arena_map.py`,
`/home/claude/escape.py`; Testserver unter `/home/claude/server` (FIFO, `fr boss endkampf` + `fr boss tod` per Konsole
mit `execute in minecraft:forgotten_ruins_hell2 positioned 0.5 49 -9.5 run …`, vorher `forceload`).
