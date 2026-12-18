# Forgotten Ruins 0.55.1 – Festung, 2. Fassung (Feedback zum ersten Test)

Baut auf 0.55.0 auf. Ressourcenpaket gleich. **Neue Welt nötig.**

## Umgesetzt (Patricks 16 Punkte vom 21.11.2026)

1. **Schräge Käfige weg:** Hängende Käfige nur noch an den geraden Mauern (Nord, Ost, West), 5 statt 7.
2. **Käfigboden bündig:** Boden als obere Stufe, die Gitter sitzen direkt darauf.
3. **Feuerschalen statt kleiner Lagerfeuer:** 4 große Schalen um Behemoth (Sockel, Säule, Schale mit ewigem Feuer), 2 mit
   Seelenfeuer am Schachtausgang. Behemoth steht auf einem zweistufigen Sockel.
4. **Hof wie ein Gefängnishof:** Wege aus Ziegeln, Sammelkäfig, Pranger, Schmiede (Amboss, Schleifstein, Lavakessel,
   Schmelzofen, Schmiedetisch), Kistenstapel, Kettenpfähle mit Schädeln, Laternenpfähle, Barrikade, Knochen und Blut.
5. **Galgen auf Holzpodest:** 3 Blöcke hoch am Hofrand (Westseite), Stützen unter dem Podest, Geländer, Falltür,
   Treppe zur Hofmitte.
6. **Statuen auf richtigen Sockeln** (3 × 3, Laternen und Schädel an den Ecken) in großen Räumen: Ebene 1 Turm SW,
   Ebene 2 Turm NO und Kerkersaal, Ebene 3 Turm SO (oben) und Wehrgang Nord vor dem Bergfried.
7. **Kein flacher Teller mehr:** Unter der Festung ein tiefer, zerklüfteter Felskegel mit Zapfen und Rippen.
8. **Mehr Luft darüber:** Gewölbe mindestens 26 Blöcke, 16 über dem höchsten Teil; die Platzsuche bevorzugt hohe Höhlen
   (sucht weiter, Grundgestein-Decke bleibt tabu).
9. **Mauern mit Details:** vorkragende Wehrerker auf Konsolen rundum (Mauern und Türme), Strebepfeiler, Flecken aus
   Netherziegeln und Tiefenschiefer, große vergitterte Fenster, rote Banner, weinende Ranken, Ecktürmchen auf dem Bergfried.
10. **Große Brücke:** Steindamm (7 breit) mit Geländer, Laternen und Pfeilern in der Lava, Zugbrücke aus Karmesin mit
    Ketten, Brückenkopf mit zwei Feuer-Obelisken und Wachhäuschen.
11. **Breites Tor:** 5 breit, Rundbogen bis 7 hoch, ohne Tür und ohne Gitter, Bogenrahmen mit Schlussstein, Laternen und
    Banner. Dahinter eine offene Torhalle.
12. **Zellen geschlossen:** Trennwände und Gitter an den schrägen Mauern ohne Lücken. Kaputte Zellen (ca. 17 %) haben
    jetzt Schutt am Boden und abgebrochene Wände.
13. **Keine Statuen mehr in den Gängen.**
14. **Breitere Gänge:** Flügel tiefer (12,5 statt 10,5), Gang 4 breit; die Ecktürme sind entsprechend größer.
15. wie 13.
16. **Leere Räume gefüllt:** Turmräume mit Fässern, Regalen, Truhen, Tischen, Knochen, Hängelaternen; Waffenkammer mit
    Ambossen, Schleifsteinen, Ständern; Kerkersaal mit zwei Pfeilerreihen.

Weg wie bisher (Ebene 1 → 2 → 3 → Bergfried → Hof) und wieder per Wegsuche geprüft: ohne Südturm, Südostturm oder
Bergfried ist der Hof nicht erreichbar. Statt der Tür am Tor hat das Wachhäuschen am Brückenkopf eine Tür (dort landet
`/fr nether tp monastery`).

## Für Claude (Technik)

- `tools/festung/festung.py`: Flügelquerschnitt als Konstanten (`OWE, CELL, FRONT, CORR, IW`), Statuen über `pedestal()`
  in `SOCKETS`, Hofausstattung als eigene Funktionen (`brazier`, `gallows`, `holding_cage`, `stocks`, `crates`, `forge`,
  `post`, `barricade`) mit Positionsprüfung (`chk`). Blockzustände mit `name@wert` (Stufe/Achse/Richtung).
- `NetherBuilder`: `fortress` (Vorlage `forgotten_fortress`): eigener Sockel in `bottom()`, Gewölbe +16 in `dome()`.
  `NetherPlanner`: Festung `Cfg(40, 8, 6, 12, 4, 30, 44)`, Platzsuche mit 14 Blöcken Kopffreiheit, Höhenfenster 12 tiefer.

## Einspielen

Alte JAR (0.55.0) in `D:\MC-test\plugins` löschen, 0.55.1 liegt schon dort. Neue Welt, dann `/fr nether tp monastery`.
