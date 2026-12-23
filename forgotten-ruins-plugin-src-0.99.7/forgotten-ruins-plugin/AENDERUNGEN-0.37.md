# Forgotten Ruins 0.37.0 – Höllentor im Nether

Stand 29.10.2026 · baut auf 0.36.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt empfohlen.**

Phase 5, Schritt 4 (vorgezogen vor Behemoth): Das Höllentor zieht aus der Oberwelt in den Nether und wird zum
Gegenstück der Himmelsinsel.

## Aussehen
- **Schwebende Felsinsel** in einer Höhle, so groß wie die Himmelsinsel. Oben Netherrack mit Karmesin-Nyzel und
  Seelenerde, Wurzeln, Pilze, ein paar Felsbrocken am Rand; unten eine zerklüftete Spitze aus Schwarzstein, Basalt und
  etwas Magma, mit Trauerranken und Basaltzapfen. An beiden Flanken läuft ein Lavafall über die Kante.
- **Keine Treppe.** Wie man hinaufkommt, finden die Spieler selbst heraus.
- **Felsstiel:** Ist unter der Spitze kaum Platz (Boden oder Lava höchstens 12 Blöcke darunter), steht die Insel auf
  einem gedrehten Stiel aus Basalt und Schwarzstein, sonst schwebt sie frei.
- **Platz** aus Schwarzsteinziegeln, Ring aus roten Netherziegeln unter dem Halbkreis, weinender Obsidian um Behemoth.
  Weg vom Südrand mit Seelenlaternen.
- **Portal** am Nordende: dunkler Rundbogen (5 breit, 8 hoch) mit glutendem Rand, Schlussstein aus weinendem Obsidian,
  Hörner oben, links und rechts Basaltpfeiler. Innen schwarz mit Glutring, offen mit Flammen und Rauch wie bisher.
- Bilder: `docs/hoellentor_platz.png`, `docs/hoellentor_draufsicht.png`, `docs/hoellentor_felsstiel.png`,
  `docs/hoellentor_hoehle.png` (Schnitt durch eine Höhle).

## Sockel und Ritual
- **7 Sockel** an denselben Stellen wie beim Himmelstor: Asmoday, Aym, Amon, Focalor, Morax, Malphas im Halbkreis,
  Behemoth in der Mitte. Jeder Sockel hat ein rot leuchtendes Namensschild und eine Feuerschale (Behemoths zwei auf den
  Pfeilern). Jede Figur gehört auf ihren Sockel.
- **Öffnet erst mit allen 7.** Behemoths Statue gibt es, bis er fertig ist, nur per `/fr give behemoth` (oder
  `/fr give totemset teufel`). Sie sieht vorerst aus wie Morax.
- **Ritual:** Mit der siebten Statue beginnt tief unten ein Grollen in Wellen. Der Boden bebt, Spieler in der Nähe
  werden leicht gestoßen und Staub steigt auf. Glutfäden ziehen von den Schalen zum Portal, dann schießen
  Lavafontänen aus allen Feuerschalen. Zum Öffnen kommt ein Ghast-Schrei mit Explosion, danach ein Nachbeben.

## Lage
- Das Tor entsteht mit der **ersten Karte** (wie das Himmelstor). Bis Behemoth sie bringt, liegt sie zu 10 % in den
  Truhen der **Nether-Klöster**; Klöster in der Oberwelt geben keine Höllentor-Karte mehr.
- **Entfernung:** Spawn-Stelle im Nether (x/8, z/8), 250 bis 625 Blöcke (= `gates.min-distance`/`max-distance` durch 8).
- **Höhe:** Beim Bau wählt das Plugin die Laufhöhe zwischen y 54 und 103, bei der am wenigsten Fels und Lava weg muss
  (Luft unter der Spitze zählt positiv). Über der Insel wird Platz geschaffen, Lava am Rand des Freiraums wird Basalt.
  **Grundgestein und alles über y 121 bleiben unberührt.**
- Gebaut wird beim ersten Laden des Chunks oder sofort mit `/fr gate tp hell` (danach noch einmal eingeben).
- In einer bestehenden Welt zieht das Tor um, das alte in der Oberwelt bleibt als Ruine.

## Befehle
- `/fr give behemoth` – Statue des Behemoth (Platzhalter).
- `/fr gate build hell` – nur im Nether: Insel nördlich von dir.
- `/fr gate tp hell` – vor das Portal; ist es noch nicht gebaut, wird es jetzt gebaut.
- `/fr gate hell` – Lage und Zustand.

## Technik
- `HellIsland` (neu): Insel, Lagewahl in der geladenen Welt, Freiraum, Felsstiel, Podeste, Namensschilder.
- `GateBuilder`: Hoellentor nutzt den Grundriss des Himmelstors (7 Sockel, Feuerschalen, Schutz); alte Halle, Treppe
  und Schlund entfernt. Rückkehrportal in der Hölle mit dem größeren Rundbogen (wird neu gebaut).
- `GateManager`: beide Tore über die erste Karte, Höllentor-Welt = erster Nether, Ritual je Tor (`heavenRitual`,
  `hellRitual`), `requestBuild` für `/fr gate tp`.
- Vorschau ohne Server: `tools/vorschau_0_37/` (echter Bau-Code, künstliche Nether-Höhle mit Prüfungen).

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) übersetzt, ohne Fehler.
- Vorschau in einer großen und einer niedrigen künstlichen Höhle: Grundgestein und alles über y 121 unverändert, keine
  Lava auf dem Platz; große Höhle schwebend, niedrige mit Stiel bzw. knapp schwebend.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, `/fr give map hell`, dann `/fr gate tp hell` (zweimal): Sitzt die Insel gut in der Höhle?
2. Ist um die Insel genug Platz, läuft keine Lava auf den Platz?
3. `/fr give totemset teufel`, alle 7 Statuen aufstellen: Ritual (Grollen, Beben, Lavafontänen, Ghast-Schrei), Portal
   öffnet, Reise in die Hölle und zurück.
4. Ein Nether-Kloster: kommt die Höllentor-Karte in den Truhen vor (10 %)?
