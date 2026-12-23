# Forgotten Ruins 0.95.0 – Buchstand mit/ohne Buch und Partikeln · Intro-Zeilen · Sounds V3 · Vorgeschichte im Codex

Stand 10.12.2026 · baut auf 0.94.0 auf · **Ressourcenpaket geändert** (Buchstand-Modelle, Klänge, Musik) ·
`balance.yml` wird auf Stand 24 angehoben.

## 1. Buchstand: Buch nur, wenn ein Codex darauf liegt

Bisher zeigte jeder Buchstand ein aufgeschlagenes Buch. Jetzt gibt es je Stand zwei Modelle:

- **leer** (kein Codex abgelegt): nur das Pult, kein Buch
- **belegt**: aufgeschlagenes Buch wie bisher, leuchtend

Beim Ablegen und Nehmen wechselt das Modell sofort. Bestehende Stände stellen sich beim Laden selbst um.

## 2. Buchstand: Partikel, solange ein Codex darauf liegt

- **Engelsstand:** drei Lichter kreisen um den Stand und steigen auf und ab, dazu Lichtfunken über dem Buch, ab und zu
  ein Leuchten und Zauberzeichen
- **Teufelsstand:** Flammenkreis am Boden, der sich dreht, kleine Flammen und Rauch über dem Buch, ab und zu ein
  Lavatropfen und Zauberzeichen
- nur sichtbar, wenn ein Spieler in der Nähe ist (32 Blöcke)

Werte (`balance.yml`, `anhaenger.stand-particles`): `enabled: true`, `radius: 0.9`, `view-distance: 32`.

## 3. Rezept des Buchstands

Das Rezept gab es schon, es stand aber nicht im Rezeptbuch. Jetzt wird es für alle Spieler freigeschaltet.

```
Statue · Holzstufe · Statue
  –    · Bücherregal ·   –
  –    · Holzstufe  ·   –
```

- **Statue** = Trophäe einer Engelsfigur (zwei Engel → Engelsstand) bzw. Teufelsfigur (zwei Teufel → Teufelsstand),
  egal welche Figur und ob verwahrlost. Beide Statuen müssen von derselben Seite sein.
- Im Rezeptbuch steht an den Statuen-Plätzen „Papier“, weil Trophäen technisch Papier sind. Gemeint sind Trophäen.

## 4. Intro-Texte: Zeilen nur für unten

„Möget ihr geschlachtet werden!“ steht im Editor in der **unteren, kleinen Zeile**. Beim Übertragen ging die Angabe
„nur unten“ verloren, deshalb zeigte das Spiel den Satz als großen Titel. Er war dadurch zu groß und lief über den Rand.

- Eine Zeile nur für unten schreibt sich jetzt `"|Möget ihr geschlachtet werden!"` (Strich vorn).
- Deine `balance.yml` wird beim Start entsprechend angepasst.
- Der **Intro-Editor** ist ebenfalls korrigiert und speichert solche Zeilen künftig richtig.

Falls noch andere Zeilen nicht passen (z. B. vor dem Sprung „Aber jetzt“ / „Spiel ICH mit“): im Intro-Editor
**Speichern** drücken und die Datei nach `D:\XboxGames\Mods\FR` legen, dann übernehme ich deinen aktuellen Stand komplett.

## 5. Sounds V3

Aus `D:\XboxGames\Mods\FR\Sounds\V3` eingebaut (gleiche Zuordnung wie in 0.66.3):

| Datei | wird zu |
|---|---|
| Buh 1–4 | `crowd/boo2`–`boo5` |
| Jubel 2–4 | `crowd/cheer3`–`cheer5` |
| Jubel 5 | `crowd/cheer6` (0–7,5 s), `cheer7` (7,8–15,8 s) |
| Random 1–3 | `crowd/shout1`–`shout3` |
| Random 4 | `crowd/murmur1`–`murmur5` (je 20 s) |
| Random 6 | `crowd/murmur6` (20 s) |
| Ophaniel Phase 1 | `music/ophaniel_phase1` (10:17 min, Stille am Ende weg) |
| Ophaniel Phase 3 | `music/ophaniel_phase3` (12:07 min, Stille am Ende weg) |

Lautstärke wie von dir eingestellt (nichts angehoben). Phase 2 ist unverändert. Die neuen Längen stehen in
`bosses.ophaniel.music.length-seconds: [617.0, 814.58, 727.0]` (wird beim Start angepasst, wenn dort noch der alte
Standard steht).

## 6. Codex: Vorgeschichte

Neu im **Codex-Editor**: Abschnitt **Vorgeschichte** in der Seitenleiste mit „+ Seite der Vorgeschichte“.

- beliebig viele Seiten, direkt nach der Titelseite und vor den Aufgaben
- je Seite eine Überschrift (optional) und der Text, 14 Zeilen wie überall; läuft der Text über, einfach eine neue Seite
  anlegen
- Seiten verschieben (▲/▼) und entfernen
- wird mit **Speichern** in `codex-texte.json` mitgegeben

Im Plugin ist alles vorbereitet: Sobald die Texte im Ressourcenpaket stehen, erscheinen die Seiten im Codex, und
Inhaltsverzeichnis und „‹ zurück“ springen weiter richtig. Solange es keine Texte gibt, ändert sich im Buch nichts.

## Bitte prüfen

1. Buchstand ohne Codex: kein Buch? Codex ablegen: Buch erscheint, Partikel (Engel Licht, Teufel Feuer)?
2. Rezeptbuch: Buchstand zu finden? Mit zwei Engels- bzw. zwei Teufelstrophäen herstellen.
3. Satan-Intro: „Möget ihr geschlachtet werden!“ klein in der unteren Zeile?
4. Kolosseum: neue Jubel/Buh/Gemurmel; Ophaniel: neue Musik in Phase 1 und 3.
5. TP5 Biome: Im Himmel bzw. in der Hölle **F3** drücken. Links steht „Biome: forgotten_ruins:himmel“ bzw.
   „forgotten_ruins:hoelle“. Alternativ dort `/locate biome forgotten_ruins:himmel`.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.94.0) bitte selbst löschen. Neue Welt wie immer.
Die beiden Editoren in `D:\XboxGames\Mods\FR` sind ersetzt, deine im Browser gespeicherten Texte bleiben erhalten.

---

*Für Claude:* Buchstand: `tools/gen_anhaenger_pack.py` backt zusätzlich `anhaenger/buchstand_<engel|teufel>_leer`
(Teil `codex` aus `desk` entfernt); `BookStands.modelOf()`, `placeDisplay()` tauscht das Item, wenn sich das Modell
ändert; `particleTick()` aus `Followers.tick()` alle 4 Ticks; Rezept per `discoverRecipe` (Join + nach dem Anmelden).
Vorgeschichte: `CodexBook.loadPrologue()` zählt `codex.forgotten_ruins.prologue.<n>.text` (+ optional `.title`) in
`lang/de_de.json` des eingebetteten Ressourcenpakets; Seiten nach dem Titel, `next` um die Anzahl verschoben. Intro:
`tools/intro_editor_to_yaml.py` baut `top|bottom` aus `top`/`bottom` statt aus `ymlLine`. `BalanceFile` Stand 24.
`tools/static/.../lang` mit „Keule des Satans“ aus dem 0.91-Paket nachgezogen (war nur im Paket geändert).
Neu, noch nicht eingebunden: `tools/gen_himmelsportal.py` (Himmelsportal-Textur, wartet auf Patricks Abnahme);
Einbau später in `PortalSurface` (Himmel: Item-Display wie beim Höllenbogen, 11 × 11, Mitte `base + 5.5`,
`toward < 0` = Rückkehrportal → `himmelsabstieg`) und Aufruf in `gen_pack.py`.
