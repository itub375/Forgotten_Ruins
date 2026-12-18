# Forgotten Ruins 0.30.1 – Nether-Befehle mit Höhe

Stand 28.10.2026 · baut auf 0.30.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Keine neue Welt nötig.**

## Warum der Nether-Altar schwer zu finden war
- `/locate` zeigte für noch nicht gebaute Orte nur `[x, ~, z]`. Im Nether ist das nutzlos: Mit `~` landet man in der eigenen Höhe, oft im Fels oder in einer anderen Höhlenebene.
- Gebaut wird ein Plan erst, wenn ein Spieler innerhalb von 192 Blöcken ist und die ganze Umgebung geladen ist. Erst dann steht auch fest, **ob** und **auf welcher Höhe** der Altar entsteht. Passt keine Stelle (zu uneben, Lava, Decke zu tief), entsteht gar nichts. Das stand nur in der Konsole.
- Die Ortssuche maß die Entfernung zu gebauten Orten mit Höhe 64; im Nether liegen Orte zwischen y 33 und über 100. Jetzt wird nur waagerecht gemessen.
- Kandidaten in schon erzeugten, aber gerade entladenen Chunks wurden als „noch nicht erzeugt“ gemeldet, obwohl dort nie etwas entsteht. Jetzt übersprungen.
- Biom-Prüfung im Nether jetzt auf y 64 (Starthöhe aus `nether_shrine.json`), wie der Weltgenerator.

## Neue Befehle `/fr nether …`
Alle Angaben **mit y**. Koordinaten sind anklickbar (Teleport auf einen freien Standplatz am Boden neben dem Altar).

| Befehl | Was er tut |
|---|---|
| `/fr nether` | Hilfe |
| `/fr nether locate shrine` | Nächster Nether-Altar. Ist er schon gebaut: sofort `[x, y, z]`. Sonst **erkundet** das Plugin die Stelle: lädt sie, baut den Altar auch ohne Spieler in der Nähe und meldet nach etwa 10–30 s die Stelle mit Höhe. Passt dort nichts, sagt es **warum** im Chat und nimmt den nächsten Kandidaten (höchstens 6). |
| `/fr nether locate stop` | Suche abbrechen |
| `/fr nether sites` | Alle gebauten Nether-Orte, nächste zuerst, mit `[x, y, z]`, Bodenhöhe, Herz, Entfernung, Zustand |
| `/fr nether plan` | Alle Pläne im Nether: wartet / wird gebaut / gebaut (mit `[x, y, z]`) / verworfen (mit Grund) |
| `/fr nether plan shrine` | An der eigenen Position im Nether einen Altar anlegen lassen |

- Geht auch **aus der Oberwelt**: gesucht wird an der passenden Nether-Stelle (x/8, z/8), der Klick teleportiert mit `/execute in minecraft:the_nether` hinüber.
- Suchweite 1600 Nether-Blöcke (= 12 800 in der Oberwelt).
- `/locate structure forgotten_ruins:nether_shrine` und `/fr locate shrine` **im Nether** laufen jetzt über dieselbe Suche (mit Höhe). In der Oberwelt bleibt alles wie bisher.
- Spätere Nether-Orte (Kirche, Kloster) erscheinen automatisch unter `/fr nether locate …`, sobald sie ein Nether-Raster haben.

## Technik
- Neue Klasse `site/NetherScout` (Suche, Erkunden, Standplatz).
- `SitePlanner`: Pläne können „angefordert“ werden (bauen ohne Spieler in der Nähe, lädt 12 statt 4 Chunks/s), dazu `noteNear`, `plansIn`.
- `SiteLocator`: `builtNear` (waagerecht), übersprungene Zellen, Weiterleitung von `/locate` im Nether.
- Bodensuche und Bau unverändert gegenüber 0.30.0.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt: keine Fehler.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Im Nether `/fr nether locate shrine` → Chat zeigt „Erkunde …“, danach „Gefunden: Altar im Nether bei [x, y, z]“ oder pro Stelle den Grund, warum dort nichts passt.
2. Auf die Koordinaten klicken → Teleport landet auf dem Boden neben dem Altar (nicht im Fels).
3. `/fr nether sites` und `/fr nether plan` zeigen den Altar mit Höhe.
4. Dasselbe aus der Oberwelt (Klick teleportiert in den Nether).
5. Kommen bei `/fr nether plan` sehr viele „verworfen“ mit „Decke oder Hang zu nah“ / „zu uneben“, ist die Bodensuche im Nether zu streng → Gründe notieren, dann lockern wir sie im nächsten Schritt.
