# Forgotten Ruins 0.76.0 – TP1: Anhänger (Kreuzritter und Satanisten) mit Buchständen

Stand 07.12.2026 · baut auf 0.75.0 auf · **Ressourcenpaket erweitert** (neue Modelle und Texturen). Neue Welt empfohlen
(die Anhänger erscheinen nur in Dörfern und an Portalen, die neu entstehen).

**Auf einem Testserver in der Arbeitsumgebung geprüft (Paper 26.3, ohne Spieler):** Plugin startet ohne Fehler. In einem
neu erzeugten Dorf entstand ein Engelsstand mit 3 Kreuzrittern, an einem kaputten Portal ein Teufelsstand mit einem
Satanisten. Die Angebote stimmen je Stufe, die Anzeigen folgen den Figuren, Zombie und Skelett greifen den Satanisten nicht
an, und ein arbeitsloser Dorfbewohner am freien Teufelsstand wurde zum Satanisten. **Nicht geprüft** (braucht einen
Spieler): wie Figuren und Stände im Spiel aussehen, Handeln, Setzen und Abbauen der Stände, 5 % Diener beim Schlagen,
Liegen im Bett.

## Die Anhänger

| | Kreuzritter | Satanist |
|---|---|---|
| Gestalt | Dorfbewohner, weiße Robe mit rotem Kreuz, Stehkragen, blaue Augen, Codex | Illager, schwarz-rote Robe, Kapuze mit Schatten, rote Augenpunkte, Codex |
| Arbeitsplatz | Engelsstand (Quarz/Gold, Federflügel) | Teufelsstand (Schwarzstein, Wirbelsäule, Krallen) |
| Erscheint | in neuen **Dörfern** (20 %), 1–3 Kreuzritter, Stand am Dorfplatz | an neuen **kaputten Portalen** in Oberwelt und Nether (20 %, nicht im Meer), 1–2 Satanisten |
| Besonderheit | – | wird von anderen Mobs nicht angegriffen, feuerfest |

- Beide greifen nie an. **Schlägt ein Spieler sie, erscheint mit 5 % ein Engel bzw. Teufel** (lebender Diener) und
  greift ihn an.
- Sie bleiben in der Nähe ihres Standes (Kreuzritter 24 Blöcke, Satanisten 10). Ein Kreuzritter wird nie zum
  Zombie-Dorfbewohner oder zur Hexe.
- Satanisten sind stumm wie ein Dorfbewohner, geben aber ab und zu Illager-Laute von sich.
- Im Bett liegen sie auf dem Rücken (ungetestet).

## Handel (Stufen wie bei Vanilla über die Handels-XP)

| Stufe | Angebot | Preis |
|---|---|---|
| 1 | **Unbeschriebener Codex** | 10 Smaragde + Buch |
| 2 | Trank des Zerfalls | 6 Smaragde |
| 2 | Karte zum Altar · Karte zum Friedhof | 8 bzw. 10 Smaragde + Kompass |
| 3 | Karte zur Kirche | 14 Smaragde + Kompass |
| 4 | Karte zum Kloster | 22 Smaragde + Kompass |
| 5 | **zwei verschiedene Totems** (Statuen der eigenen Seite, nie Michael oder Behemoth) | je 48 Smaragde |

- Karten zeigen auf den nächsten Ort **in der Welt des Anhängers** (ein Satanist im Nether verkauft Nether-Karten; dort
  gibt es keinen Friedhof, also keine Friedhofskarte). Liegt kein Ort im Suchradius, fehlt die Karte und wird beim
  nächsten Nachschub erneut gesucht.
- **Unbeschriebener Codex:** Jeder Spieler hat ja schon seinen Codex. Der gekaufte Codex ist darum ein Rohling: Erst
  **Schleichen + Rechtsklick** macht ihn zu deinem neuen Codex – wie beim Nachbauen an der Werkbank zerfällt dann der
  alte, seine Seiten gehen verloren, die Aufgaben bleiben. So kann man ihn kaufen, um den Händler aufzuleveln, ohne etwas
  zu verlieren.
- **Nachschub** alle 10 Minuten, wenn der Anhänger höchstens 16 Blöcke von seinem Stand entfernt ist.

## Buchstand

- **Rezept** wie das Lesepult, oben links und rechts je eine beliebige Statue derselben Seite:

  ```
  Statue  Holzstufe  Statue
          Bücherregal
          Holzstufe
  ```

  Zwei Engelsstatuen → Engelsstand, zwei Teufelsstatuen → Teufelsstand.
- **Setzen:** Rechtsklick (Vorderseite zeigt zu dir). **Abbauen:** drei Schläge (Kreativ: einer), der Stand fällt als
  Gegenstand. Schutzbereiche wie die Kathedrale gelten auch für den Stand.
- **Beruf annehmen:** Ein arbeitsloser Dorfbewohner (kein Beruf, erwachsen) im Umkreis von 8 Blöcken eines Buchstands
  ohne eigenen Anhänger nimmt den Beruf an – am Engelsstand Kreuzritter, am Teufelsstand Satanist.
- Wird der eigene Stand abgebaut, sucht sich der Anhänger einen anderen derselben Art im Umkreis von 32 Blöcken.

## Testbefehle

| Befehl | Wirkung |
|---|---|
| `/fr anhaenger` | wie viele Anhänger und Stände geladen sind |
| `/fr anhaenger kreuzritter [stufe]` | Engelsstand 3 Blöcke vor dir und 3 Kreuzritter (optional gleich auf Stufe 1–5) |
| `/fr anhaenger satanist [stufe]` | Teufelsstand und 2 Satanisten |
| `/fr anhaenger stufe <1–5>` | Stufe des nächsten Anhängers (8 Blöcke) setzen, neue Angebote kommen dazu |
| `/fr anhaenger staende` | Engelsstand und Teufelsstand ins Inventar |
| `/fr anhaenger codex` | Unbeschriebener Codex ins Inventar |

## Neue Werte (balance.yml, Abschnitt `anhaenger`)

`kreuzritter.chance` 0.2 · `kreuzritter.max` 3 · `kreuzritter.leash` 24 · `satanist.chance` 0.2 · `satanist.max` 2 ·
`satanist.leash` 10 · `servant-chance` 0.05 · `servant-figures.engel/teufel` · `convert-range` 8 · `restock-minutes` 10 ·
`restock-range` 16 · `relink-range` 32 · `stand-hits` 3 · `view-range` 1.0 · `trades.<angebot>.emeralds/max-uses/xp`.
Kommen in eine vorhandene balance.yml automatisch dazu.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.75.0) bitte selbst löschen. Neue Welt empfohlen.

## Stand der Roadmap (07.12.)

- TP7 und TP5: Test offen · **TP1: diese Version, Test offen**.
- Offen: TP6 Flüche, TP8 + TP12 Satan (später zusammen); TP3/TP4 Patrick.

---

*Für Claude:* Paket `follower`: `FollowerKind`, `BookStands` (Barriere + persistentes Item-Display wie TP7-Sockel,
Register im Chunk-PDC `book_stands`, Rezept `book_stand`, Abbauen über LEFT_CLICK_BLOCK mit Trefferzähler, eigene
BlockPlace-/BlockBreakEvents für Schutzbereiche), `Followers` (unsichtbarer Dorfbewohner, Beruf NITWIT, eigene Angebote
mit PDC `follower_trades`, Stufenprüfung alle 2 s, Display nicht persistent, jeden Tick nachgeführt; Erscheinen über
`ChunkLoadEvent.isNewChunk` + `Chunk.getStructures()` (liefert auch Verweise!) → Mitte des Startteils, erledigt/
ausstehend im Welt-PDC `follower_sites_done` / `follower_sites_pending`, Aufbau, sobald der Chunk der Mitte geladen ist).
Modelle: `tools/gen_anhaenger_pack.py` (backt `gen_anhaenger.py` und `gen_buchstand.py` wie `gen_crowd.py`; K = 0,5,
C = 1,25; Gegenstand mit K = 1 und Eltern-Modell `minecraft:block/block`). Ressourcenpaket = das aus 0.75.0 plus
`assets/forgotten_ruins/{models,items}/anhaenger/*` und `textures/block/anhaenger/*`.
