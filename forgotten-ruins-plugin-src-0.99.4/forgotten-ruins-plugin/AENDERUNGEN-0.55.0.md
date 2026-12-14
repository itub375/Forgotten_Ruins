# Forgotten Ruins 0.55.0 – Paket 1H: Nether-Festung statt Nether-Kloster

Baut auf 0.54.1 auf. Ressourcenpaket gleich. **Neue Welt nötig.**

Im Nether entsteht statt des Klosters jetzt eine **Festung** nach dem Vorbild der Bastille (Roadmap SH21–SH25). Das Kloster
in der Oberwelt bleibt unverändert.

## SH21 · Grundbau

- **Fünfeck**, ca. 80 × 80 (mit Graben 108 × 106), unsymmetrisch, eckig. Schwarzstein, Tiefenschiefer, Netherziegel,
  Eisengitter, kein Gold. Geböschter Fuß, Zinnen, vergitterte Schießscharten.
- **Türme:** 4 runde Ecktürme (verschieden groß), 4 Halbtürme an den Mauern, Torhaus mit zwei kleinen Türmen und
  Fallgitter, im Nordwesten der eckige **Bergfried** (höchster Turm).
- **Lavagraben** rundum, **Zugbrücke** aus Karmesinholz mit Ketten vor dem Torhaus (Westseite).
- **Gefängnis:** Zellenreihen mit Gittern (manche offen oder kaputt, Ketten, Knochen, Schädel), Kerkersaal mit Pfeilern
  und Ketten, **Folterkammer** (Streckbank, Amboss, Schleifstein, Lavakessel, Käfig, „Blut“), Wachstube, Waffenkammer,
  Verlies. Im Hof hängen 7 **Käfige** an Ketten, dazu ein **Galgen** und Seelenfeuer-Schalen.
- **Weg Ebene für Ebene, kein Keller:**
  1. **Ebene 1:** Tor → Wachstube und Zellen (West), Zellen Südwest → Südturm, Wendeltreppe hoch.
  2. **Ebene 2:** Folterkammer (Südost) → Südostturm, Zellen Ost → Nordostturm, Kerker Nord. Treppe hinab ins Verlies
     (Ost, Südost, Nord unten). Im Südostturm geht es aufs Dach.
  3. **Ebene 3:** Wehrgang über Ost- und Nordmauer (durch den Nordostturm) bis zum Bergfried. Zum Hof hin ist die
     Brüstung 3 Blöcke hoch.
  4. **Ebene 4:** Im Bergfried außen hoch bis zur Plattform, dann im Schacht in der Mitte ganz hinunter in den **Innenhof**.
- Den Weg habe ich mit einer Wegsuche geprüft: Der Hof ist nur über alle vier Ebenen erreichbar. Ohne Südturm,
  Südostturm oder Bergfried kommt man nicht hinein.

## SH22 · Behemoth im Innenhof

- Behemoths Sockel steht im Hof vor der Nordmauer, Blick nach Süden. **Das Höllentor-Gemälde hängt an der Hofmauer hinter
  ihm** (gleiche Regel wie bisher: Wand hinter dem Boss).
- Der Kampf beginnt, sobald jemand den Hof betritt. Dann schließt sich das **Gitter am Schachtausgang**. Es öffnet sich
  wieder, wenn Behemoth tot ist oder alle Spieler gestorben sind (Reset wie bisher).
- **Schatztruhe** hinter Behemoth; seine Belohnungstruhe und die Karte zum Höllentor wie gehabt.

## SH23 · Statuen, Truhen, Pulte

- **5 Teufelsstatuen** (V3–V5, je Sockel zufällig): Ebene 1: 1 (Zellengang SW), Ebene 2: 2 (Gang hinter der Folterkammer,
  Zellengang O), Ebene 3: 2 (Wehrgang O und N), Ebene 4: keine.
- Wie im Kloster: **Countdown** startet, sobald jemand das Festungsgelände betritt (Kerzen auf dem Tisch der Wachstube).
  Danach erwacht eine Statue erst, wenn ein Spieler auf **ihre Ebene** kommt, und jagt ihn nur dort. Verlässt er die Ebene
  länger als `sites.monastery.leash-seconds`, kehrt sie zum Sockel zurück. Im Hof jagt keine Statue.
- **14 Truhen** (Wachstube, Waffenkammer, Folterkammer, einzelne Zellen, Schatz im Hof) mit den Beutetabellen des Klosters,
  **5 Pulte** für Codex-Seiten (Waffenkammer, Kerker, Folterkammer, Verlies, Bergfried oben). Kartenkette unverändert
  (Kirche → Festung → Höllentor über Behemoth).

## SH24 · Abbaulähmung

- Auf dem ganzen Festungsgelände (innerhalb des Grabens, ohne Hof) gibt es **Abbaulähmung** wie im Labyrinth
  (`sites.monastery.maze-mining-fatigue`, Standard Stufe III).

## SH25 · Generierung

- Läuft über die bestehende Weltgenerierung des Nether-Klosters (gleiches Raster, Platzsuche, natürlicher Unterbau,
  Grundgestein-Decke tabu, Sichtbarkeit). Rand ringsum von 10 auf **12 Blöcke** erhöht.
- `/fr nether tp monastery` führt zur Festung (Ankunft am Ende der Zugbrücke).

## Für Claude (Technik)

- Festung = **Variante 1 des Klosters** (`SiteType.FORTRESS_VARIANT`): Vorlage `forgotten_fortress.nbt`, Bauplan
  `layouts/fortress.json`. Im Nether setzt `NetherPlanner` die Variante, die Vorlage wird nicht eingestürzt.
- Erzeugt mit `tools/festung/build_fortress.py` (Bauplan in `festung.py`, Wegprüfung `pruefen.py`, Bilder `render.py`).
- Neu im Layout: `levels` (Ebenen als Zonen der Jagd), `area_mask` (Säulen des Geländes), `hall_mask` (Säulen des Hofs).
  `Site.mazeLevel/socketLevel` nutzen `levels`, wenn es kein Labyrinth gibt.
- `Site.displayName()` heißt im Nether „Festung“.

## Einspielen

Alte JAR (0.54.1) in `D:\MC-test\plugins` löschen, 0.55.0 liegt schon dort. Neue Welt anlegen, dann
`/fr nether tp monastery`.
