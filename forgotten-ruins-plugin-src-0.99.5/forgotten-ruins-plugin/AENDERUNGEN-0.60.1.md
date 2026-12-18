# Forgotten Ruins 0.60.1 – Mehr Engel, gemeinsamer Chor, schnellere Balkonschüsse

Stand 02.12.2026 · baut auf 0.60.0 auf (Paket 2B) · Kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
Ressourcenpaket unverändert. **Neue Welt nötig** (die Empore bekommt neue Plätze, Kathedrale `VERSION` 18).
balance.yml Stand 19.

## Deine Punkte

1. **Neue Anzahl je Abschnitt** (Phase 1 → Welle 1 → Phase 2 → Welle 2 → Phase 3):

   | | Phase 1 | Welle 1 | Phase 2 | Welle 2 | Phase 3 |
   |---|---|---|---|---|---|
   | Uriel (Balkone) | 4 | 4 | 8 | 12 | 12 |
   | Gabriel (Empore) | 0 | 4 | 8 | 12 | 16 |

2. **16 Plätze auf der Chor-Empore:** zwei Reihen zu je 8, wie von dir gewählt. Die Reihen stehen versetzt: vorn auf
   x −7…7 (ungerade), hinten auf x −8…8 (gerade). In der Mitte der hinteren Reihe bleibt dein Orgeltisch frei. Die Plätze
   werden von der Mitte nach außen belegt, erst vorn, dann hinten: 4 Engel stehen also mittig in der ersten Reihe,
   8 füllen die erste Reihe.
3. **Der Chor singt synchron:** Alle Gabriel-Engel spielen **gleichzeitig dasselbe Lied** im selben Takt. Ein Dirigent
   wählt das Heil-Lied, wenn ein Engel unter 75 % Leben hat, sonst das Schadens-Lied. Jeder Ton erklingt einmal und wird
   lauter, je mehr Engel mitsingen. Alle Engel nehmen gleichzeitig die Lied-Haltung ein und zeigen Noten.
   - Die Wirkung kommt **einmal je Puls** und wächst mit dem Chor: +25 % je weiterem Sänger
     (Schaden 2 bei einem Engel, 9,5 bei 16 Engeln).
   - Ein Treffer bricht das Lied nicht mehr ab. Kommen neue Engel dazu, singen sie sofort mit.
4. **Uriel schießt öfter, die Lichtkugeln fliegen schneller:**
   - Pause je Engel 3–5 s statt 5–8 s.
   - Gemeinsamer Mindestabstand 0,5 s statt 0,8 s.
   - Kugeltempo 0,7 statt 0,4.

## Einstellen (balance.yml, `bosses.ophaniel.posts`)

- `balcony`, `choir`: Anzahl je Abschnitt.
- `light-balls.speed` / `damage` / `min-seconds` / `max-seconds` / `group-gap-seconds`.
- `choir-songs.*`: Radien, `damage`, `heal`, `per-extra-singer`, Pulse, Liedlänge, Pausen, Takt, `volume`.

Hast du noch die balance.yml aus 0.60.0, werden die alten Standardwerte automatisch auf die neuen gesetzt.

## Testen

1. `/fr test boss`, dann `/fr boss phase 3`: 12 Uriel auf den Balkonen, 16 Gabriel auf der Empore.
2. Klingt der Chor wie **ein** Lied? Ist er zu laut oder zu leise (`choir-songs.volume`)?
3. Ist der Schaden mit 16 Sängern zu hoch (`per-extra-singer`)?
4. Trifft man mit schnelleren Kugeln noch gut auszuweichen?

## Technik

- Neu `servant/Choir.java`: ein Dirigent je Gruppe mit Chor-Engeln, getickt in `ServantManager.tickChoirs()`.
- `Servant.choirSing/choirStop/choirNote`: Chor-Engel wählen nie selbst ein Lied, `song()` übernimmt für sie nur die
  Haltung.
- Balkon-Lichtkugeln mit eigenem Tempo und Schaden.
- `CathedralBuilder.choirLoft`: 16 Plätze.
