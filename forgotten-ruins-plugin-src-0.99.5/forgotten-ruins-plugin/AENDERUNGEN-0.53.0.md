# Forgotten Ruins 0.53.0 – Paket 1F: Satan in der Arena (SH16–SH18)

Baut auf 0.52.4 auf. **Neues Ressourcenpaket** (zwei glühende Fassungen für Satan). Neue Welt wie immer.

Nach dem Sprung vom Thron kämpft Satan jetzt mit den acht abgenommenen Angriffen. Die Haltungen sind genau die aus
`/fr satan …` (Test und Vorführung), Satan wechselt die Keule nie die Hand.

## Die acht Angriffe

| # | Name (`/fr boss attack …`) | Wann | Was passiert |
|---|---|---|---|
| 1 | `oben` | Ziel bis 6 Blöcke | holt nach oben aus, schlägt gerade runter: Beben in der Nähe, Flächenschaden am Einschlag (knapp 5 Blöcke vor ihm), **gerader Magma-Riss** nach vorn (14 Blöcke) |
| 2 | `seite` | Ziel bis 6 Blöcke, doppelt so oft bei 2+ Spielern in der Nähe | holt weit links aus, schwingt im Halbkreis nach rechts; getroffen wird, was gerade im Bogen liegt, und fliegt mit dem Schwung nach rechts weg; danach **Magma-Spur im Halbkreis** |
| 3 | `drop` | Ziel ab 7 Blöcke | Flügel auf, Absprung, fliegt 16 Blöcke hoch und folgt dabei dem Spieler; **roter Kreis am Boden** zeigt den Einschlag; lässt sich fallen, landet in der Hocke: Krater aus Magma, **Magma-Stern**, die **ganze Arena bebt**; beim Aufstehen zieht er die Flügel ein. Landet nie im Lavaloch |
| 4 | `feuerstrahl` | Ziel 4–13 Blöcke | Ausfallschritt, Keule senkrecht, Feuerstrahl aus der offenen Hand; dreht sich langsam mit dem Spieler mit; Schaden und Brennen |
| 5 | `beschwoerung` | jederzeit, wenn weniger als 4 Extra-Teufel leben | steht still, Keule abgestellt, Hand zum Himmel: **Pentagramm und Augen glühen rot**, die Arena bebt, rote Kreise warnen, dann brechen **5 Lavasäulen** aus dem Boden (eine bei jedem Spieler), **2 zufällige Teufel** steigen aus den Säulen, die am weitesten von den Spielern weg sind |
| 6 | `saugen` | Ziel 6–16 Blöcke | vorgebeugt auf die Keule gestützt, Maul auf: zieht alle vor ihm (Kegel) zu sich heran; wer am Maul ankommt, wird gebissen und weggeschleudert |
| 7 | `stampfer` | Ziel ganz nah (bis 3,5) | Bein heben, aufstampfen: kleiner Flächenschaden um den Fuß, Spieler werden hochgeworfen |
| 8 | `heilen` | sobald er unter 50 % Leben ist (dann alle 45 s möglich) | läuft in die Lavagrube (Lava bis zur Hüfte), Arme zum Himmel, **lavafarbene Risse am Körper**, heilt 15 % seines Lebens in 4 s, senkt die Arme und läuft auf der Seite des Spielers wieder raus. Angreifbar bleibt er (Bogen!) |

- **SH18 Lebensraub:** Jeder Schaden, den Satan in der Arena macht (auch Magma-Risse, Säulen, Biss), heilt ihn um
  10 % des wirklich angekommenen Schadens. Mit Schild geblockt = nichts. Rote Funken an Satan zeigen es.
- **Magma-Risse** wie beim Behemoth: echte Magmablöcke, wachsen Block für Block, wer auf einem frisch aufreißenden
  Block steht, nimmt Schaden und brennt. Nach ca. 6 s wird alles wieder zum alten Boden; bei Sieg oder Niederlage
  sofort. Die Stufen am Lavaloch reißen nie auf.
- Auf Abstand wählt er nicht jeden Tick einen Fernangriff, sondern läuft auch auf dich zu. Nach jedem Angriff
  0,8 s Pause, jeder Angriff hat seine eigene Abklingzeit. Drop, Beschwörung und Saugen kommen nicht gleich nach der
  Landung (12, 20 bzw. 8 s).

## Glühen (neues Ressourcenpaket)

Satan hat jetzt zwei zusätzliche Fassungen, die der Kampf zur Laufzeit tauscht:

- **Beschwörung:** Pentagramm und die drei Augen in hellem Rot mit schmalem Schein, dazu rote Partikel auf Brust,
  Augen und der erhobenen Hand.
- **Lava-Heilung:** verzweigte Glutrisse über Haut, Fell und Hände, Pentagramm und Augen gelb glühend.

Während des Glühens ist die Figur voll beleuchtet (`glow-fullbright: true`, sonst normal beleuchtet). In
`/fr satan pose beschwoerung` bzw. `heilen`, in den Testabläufen und in der Vorführung siehst du die Fassungen auch.

## Testen

- `/fr boss sprung` – Wellen überspringen, Satan springt sofort.
- `/fr boss attack <name>` – einen der acht Angriffe sofort auslösen (bricht den laufenden ab).
- `/fr give equipment` – Ausrüstung aus 0.52.

## balance.yml auf Stand 12

Neuer Abschnitt **`bosses.satan.attacks`** mit allen Werten je Angriff (Gewicht, Abklingzeit, Reichweite, Schaden,
Radien, Risslängen, Heilmenge, Lebensraub …). Beim Start wird er in deine `balance.yml` eingetragen (eigene Werte
bleiben). Die alten Werte des einfachen Schlags aus 1E (`bosses.satan.arena.club-*`) fallen weg. Im Server-Log steht
„balance.yml auf Stand 12 gebracht“.

Startwerte (zum Selbst-Balancen): Schlag oben 12, Seite 10, Drop 16 (außen 60 %), Feuerstrahl 3 alle 5 Ticks,
Säule 6, Biss 8, Stampfer 7, Riss 4, Lebensraub 0.10, Heilung 15 % unter 50 %.

## Aufgeräumt

- Der alte `SatanBoss` (Codex-Gigas-Figur aus Phase 6.6) ist entfernt. Fehlt das Modell im Jar, nimmt der Kampf den
  Platzhalter aus 6.4.
- Verschwindet Satans Körper (Chunk entladen), räumt der Kampf erst Figur und Risse auf, bevor er ihn neu aufstellt.

## Einspielen

Alte JAR (0.52.4) in `D:\MC-test\plugins` löschen, 0.53.0 liegt schon dort. Das Ressourcenpaket ist neu – beim
Betreten neu laden lassen.
