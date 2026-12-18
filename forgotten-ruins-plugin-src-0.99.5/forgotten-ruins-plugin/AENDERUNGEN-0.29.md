# Forgotten Ruins 0.29.0 – Roadmap „Vision“, Phase 4: die Diener V3–V5

Stand 28.10.2026 · baut auf 0.28.1 auf. **Ressourcenpaket unverändert** (0.27.0 weiter benutzen): Modelle und Sonderhaltungen der neuen Diener gibt es seit 0.21, alle Klänge sind Vanilla-Klänge. Keine neue Welt nötig, `balance.yml` wird nicht umgeschrieben (neue Werte kommen aus den Standardwerten im Jar).

## Was sich ändert

Die sechs Figuren aus Phase 2 kämpfen jetzt als Diener, jede mit eigener Bewegung und eigenen Fähigkeiten (DI1–DI6). In den Wellen und draußen in Himmel und Hölle erscheinen alle sechs Arten gemischt (DI7).

### Engel

**Raphael (V3, Stab) – DI1**
- **Schwebt auf der Stelle**, etwas höher als die anderen Engel, und hebt und senkt sich langsam. Er läuft nicht.
- **Teleport:** Kommt ein Spieler näher als 6 Blöcke, verliert er ihn aus der Sicht oder ist der Spieler weiter als 18 Blöcke weg, springt er an eine freie Stelle 9–14 Blöcke vom Spieler, von der aus er ihn sieht (Abklingzeit 4–6 s).
- **Schutzschild:** Er richtet den Stab auf einen Verbündeten in Sicht (bis 14 Blöcke, bevorzugt den, der am nächsten am Spieler ist) und legt eine **Lichtkugel** um ihn. Vorne leuchtet ein heller Schildbogen.
  - Treffer **von vorne (120°)** richten nur **halben Schaden** an (Lichtblitz, Schildklang). Von hinten wirkt der Schild nicht, ebenso nicht gegen Feuer oder Gift ohne Herkunft.
  - Hält **10 s**, danach **10 s Abklingzeit** (sie zählt ab dem Ende des Schilds, der Schild ist also höchstens die Hälfte der Zeit oben).
  - **Nie auf sich selbst.** Ist kein Verbündeter da, versucht er es alle 2–3 s neu.
- Raphael greift selbst nicht an. Allein ist er harmlos, in einer Welle macht er die anderen zäh.

**Gabriel (V4, Trompete) – DI2**
- Langsam (70 % Tempo), hält 7–12 Blöcke Abstand.
- **Heil-Lied:** Ist ein Verbündeter im Umkreis von 10 Blöcken (auch er selbst) unter 75 % Leben, spielt er eine helle Fanfare: jede Sekunde 2 Leben für alle Verbündeten im Umkreis (Herzen über ihnen, grüner Ring am Boden). Hat das Heil-Lied Vorrang.
- **Schadens-Lied:** sonst eine dunkle Moll-Melodie mit Didgeridoo: alle 1,5 s 2 Schaden für jeden Spieler im Umkreis, den er sieht (dunkelroter Ring).
- Jedes Lied dauert **höchstens 20 s** (früher Schluss, wenn 3 s lang niemand mehr zu heilen bzw. zu treffen ist). Danach machen **beide Lieder mind. 20 s Pause** (20–25 s).
- **Ein Treffer eines Spielers bricht das Lied ab:** schiefer Ton, dann teleportiert er sich 8–13 Blöcke weg. Auch dann beginnt die Pause.
- Musik: Ziegenhorn zum Auftakt, Melodie auf dem Notenblock-Instrument Trompete, Noten-Partikel an der Fanfare.

**Camael (V5, Hellebarde) – DI3**
- Langsam (75 % Tempo), 60 Leben.
- **Hellebarde:** Nahkampf mit etwas mehr Reichweite als das Schwert (3,4 Blöcke, 7 Schaden).
- **Wirbelangriff:** Kommt man ihm näher als 4,5 Blöcke, dreht er sich gut 2 s mit ausgestreckter Hellebarde und schiebt sich dabei langsam auf dich zu. Alle 0,4 s 4 Schaden für jeden im Umkreis von 3,2 Blöcken, der wird weggestoßen. Abklingzeit 7–10 s.

### Teufel

**Focalor (V3, Dreizack) – DI4**
- **Fliegt dauerhaft** (keine Schwerkraft, kein Fallschaden): kreist 5 Blöcke um dich, 3–5 Blöcke über dir. Unter niedrigen Decken fliegt er tiefer, an Hindernissen steigt er darüber oder kreist andersherum.
- **Sturzangriff:** holt mit den Flügeln aus und stürzt in gerader Linie **durch dich hindurch** und 4 Blöcke weiter, bis Boden oder Wand. Wer getroffen wird: 8 Schaden, wird mitgerissen. Danach bleibt er 1 s unten (Zeit zum Zuschlagen) und steigt wieder auf. Abklingzeit 4–6 s.

**Morax (V4, Keule) – DI5**
- Langsam (70 % Tempo), zäh (75 Leben).
- **Flächenschlag:** Bist du näher als 3 Blöcke, schlägt er die Keule auf den Boden: 8 Schaden im Umkreis von 3,5 Blöcken, stößt weg, Bodensplitter.
- **Keulenwurf:** Auf 6–16 Blöcke wirft er die Keule im Bogen dorthin, wo du gleich sein wirst. Sie dreht sich im Flug. Beim Aufprall 7 Schaden im Umkreis von 3 Blöcken.
  - Die Keule **bleibt liegen**, an der Figur ist sie solange weg. Morax läuft hin und hebt sie auf. **Bis dahin greift er nicht an.**
  - Spieler können die Keule nicht nehmen (sie ist kein Gegenstand).
  - Kommt er 12 s lang nicht hin, verglüht sie und ist wieder in seiner Hand.

**Malphas (V5, klein) – DI6**
- **Fliegt** in 7 Blöcken Abstand um dich, die Höhe schwankt langsam zwischen 2 und 4,5 Blöcken über dir (mal erreichbar, mal nicht). Schlägt dabei mit den Flügeln (Haltungen „Schweben auf/ab“).
- **Trankwurf:** alle 3–5 s ein Wurftrank im Bogen auf dich, zur Hälfte **Schaden**, zur Hälfte **Gift** (Stufe I, mit `strong: 1` Stufe II). Es sind echte Wurftränke: Schild, Rüstung und Effekte wie gewohnt; Diener selbst sind untot, Schaden heilt sie und Gift wirkt nicht.
- 35 Leben.

### Wellen und Diener draußen (DI7)

- **Bosswellen:** Die Diener werden aus allen sechs Arten gemischt gezogen (`bosses.wave-figures: [0, 1, 2, 3, 4, 5]`).
- **Draußen** in Himmel und Hölle ebenso (`dimensions.wild-servants.figures`).
- `/fr diener wave …` mischt jetzt auch alle sechs.
- In beiden Listen kann man Arten weglassen, z. B. `[3, 4, 5]` nur die neuen.

## Werte (`balance.yml`)

| Abschnitt | Inhalt |
|---|---|
| `servants.figures.engel.v3` … `teufel.v5` | Leben und Tempo je Figur (`health`, `speed-factor`) |
| `servants.angel.shield`, `.teleport` | Raphael: Reichweite, Dauer, Abklingzeit, Schildwinkel, Anteil (`block: 0.5`), Teleport-Abstände |
| `servants.angel.heal-song`, `.harm-song` | Gabriel: Radius, Heilung/Schaden je Puls, Pulstakt, max. Dauer, Pause, Melodietakt, Lautstärke, Abstand, Fluchtweite |
| `servants.angel.halberd`, `.whirl` | Camael: Reichweite, Schaden, Wirbeldauer, Radius, Drehung, Tempo |
| `servants.devil.plunge` | Focalor: Sturz (Tempo, Überflug, Schaden, Rückstoß), Flughöhe, Kreisradius, Fluggeschwindigkeit |
| `servants.devil.slam`, `.club-throw` | Morax: Flächenschlag, Wurf (Tempo, Drehung, Aufprall), Aufheben, Zeitlimit |
| `servants.devil.potion` | Malphas: Reichweite, Anteil Schadenstränke, Stufe, Flughöhe, Kreisradius |
| `bosses.wave-figures`, `dimensions.wild-servants.figures` | welche Arten erscheinen |

Alle Fähigkeiten haben wie bisher `windup-ticks` (Ausholen) und `recover-ticks` (Nachlauf).

## Technisches

- `Servant`: neue Fähigkeiten `SHIELD`, `BLINK`, `HEAL_SONG`, `HARM_SONG`, `HALBERD`, `WHIRL`, `PLUNGE`, `SLAM`, `CLUB_THROW`, `POTION`; neue Zustände `SONG`, `WHIRL`, `PLUNGE`; Fortbewegung `WALK`/`HOVER`/`FLY`; Schild-Sphäre, Flugsteuerung (Kreisbahn, Deckenhöhe, Hindernisse), geworfene Keule als eigene Displays aus den Keulenteilen der Figur (Flug mit Drehung, liegend um 90° gekippt), Keulenteile an der Figur solange auf Größe 0.
- Sonderhaltungen der Modelle aus 0.21 genutzt: Engel V3 Schild/Teleport, V4 Heil-/Schadens-Lied, V5 Wirbel A/B; Teufel V3 Sturz anfliegen/Sturz, V4 Wurf ausholen/Keulenwurf, V5 Schweben auf/ab.
- `ServantManager`: Schild verringert Schaden von vorne (Herkunft = Geschoss bzw. Angreifer), Flieger ohne Fallschaden, Treffer durch Spieler bricht das Lied ab (Auswertung im nächsten Tick), Tempo je Figur, `figurePool`/`pickFigure` für DI7.
- `BossFight`, `DimensionLife`, `FrCommand`: Diener-Arten aus den Listen statt fest v0–v2.

## Geprüft

- Gegen die echte Paper-API (26.3) übersetzt; die unveränderten 0.28.1-Quellen ergeben dabei byte-gleich deine 0.28.1-Klassen.
- Lage der geworfenen Keule nachgerechnet: Abwurf über dem Kopf vor der Figur, liegend flach auf dem Boden.
- **Nicht im Spiel getestet.**

## Bitte prüfen

Alle Tests im Überlebensmodus (`/gamemode survival`), die Diener mit `/fr summon diener engel 3` usw.

1. **Raphael:** `/fr summon diener engel 0` und daneben `engel 3`. Raphael schwebt, hebt und senkt sich. Nach kurzer Zeit richtet er den Stab auf den anderen, Lichtstrahl, Lichtkugel um ihn. Den Abgeschirmten von vorne schlagen → halber Schaden, Lichtblitz; von hinten → voller Schaden. Nach 10 s erlischt die Kugel, erst 10 s später kommt eine neue. Auf Raphael zulaufen → er teleportiert sich weg und sieht dich wieder an.
2. **Gabriel:** `/fr summon diener engel 4`. Nach einigen Sekunden Ziegenhorn, dann die Moll-Melodie, dunkelroter Ring, alle 1,5 s etwas Schaden. Ihn schlagen → schiefer Ton, er ist weg (8–13 Blöcke), mind. 20 s kein Lied. Einen anderen Diener mit `/fr diener hp 10` verletzen → Gabriel spielt das Heil-Lied, Herzen über dem Verletzten.
3. **Camael:** `/fr summon diener engel 5`. Langsam, Hellebardenschläge aus etwas mehr Abstand. Nah ran → er wirbelt gut 2 s, mehrere Treffer, du wirst weggestoßen.
4. **Focalor:** `/fr summon diener teufel 3`. Er steigt auf und kreist über dir. Sturz durch dich hindurch, Schaden, danach kurz am Boden, dann wieder hoch. Unter einem niedrigen Dach testen: bleibt er unter der Decke?
5. **Morax:** `/fr summon diener teufel 4`. Nah ran → Flächenschlag. Weggehen (8–12 Blöcke) → er wirft die Keule im Bogen, sie dreht sich, Aufprall mit Splittern. Die Keule fehlt an seiner Figur und liegt flach am Boden. Er holt sie, greift bis dahin nicht an. Keule hinter eine Mauer werfen lassen, die er nicht umgehen kann → nach 12 s verglüht sie und ist zurück.
6. **Malphas:** `/fr summon diener teufel 5`. Klein, fliegt mit Flügelschlag, wirft Schadens- und Gifttränke. Mit Bogen herunterholen, oder warten, bis er tief fliegt.
7. **Wellen:** `/fr diener wave engel 6` und `teufel 6` → gemischte Arten. Im Bosskampf (`/fr test boss ophaniel`, `/fr boss wave`) kommen auch die neuen.
8. **Draußen:** in Himmel und Hölle erscheinen alle sechs Arten.
9. **Testbefehl:** `/fr diener ability whirl` (bzw. `shield`, `blink`, `heal_song`, `harm_song`, `plunge`, `slam`, `club_throw`, `potion`) löst die Fähigkeit beim nächsten Diener aus.

Offene Fragen für dich:
- **Schild:** Ich habe „blockt mit 50 %“ als **halben Schaden** umgesetzt. Falls du **50 % Chance, den Treffer ganz zu blocken** meintest, sag Bescheid.
- **Raphael allein** greift nicht an (so steht es in der Roadmap). Soll er allein doch etwas tun, z. B. schwache Lichtbälle?
