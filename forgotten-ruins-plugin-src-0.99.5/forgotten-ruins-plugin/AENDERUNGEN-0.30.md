# Forgotten Ruins 0.30.0 – Phase 5, Schritt 1: Nether-Altar

Stand 28.10.2026 · baut auf 0.29.6 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig** (neues Strukturraster im Datapack).

Phase 5 (Nether) läuft in sechs Schritten, je eine Version mit Test im Spiel:

| Schritt | Inhalt | Roadmap |
|---|---|---|
| **1 · Nether-Altar** | dieser Stand | NE1, NE2 (Altar), NE4, NE5 |
| 2 · Nether-Kirche am Boden | Kirche mit Materialsatz, ohne Friedhof | NE2 |
| 3 · Nether-Kloster am Boden | große Fläche ebnen, Keller/Labyrinth nach unten | NE3 |
| 4 · Behemoth | Aussehen → Kampf → Belohnung | MB5 |
| 5 · Höllentor im Nether + Kartenkette | 7 Sockel, Ritual mit Grollen | NE6, NE7 |
| 6 · Kopfüber-Kirchen | Inseldecken, Spiegelung, Absprung der Statuen | NE8–NE11 |

## Was sich ändert

### Altäre entstehen im Nether (NE2)
- Eigenes Strukturraster `forgotten_ruins:nether_shrine`: **Raster 20 Chunks, mind. 12 Chunks Abstand** (im Schnitt etwa ein Altar alle 320 Blöcke).
- Biome: Netherödnis, Karmesinwald, Wirrwald, Seelensandtal. **Nicht** in Basaltdeltas (zu zerklüftet, zu viel Lava).
- Gleiche Vorlage wie der Waldaltar; die Figur ist durch die Welt-Regel (GR2) immer ein **Teufel**.

### Bodensuche unter der Nether-Decke (NE1)
- Der Nether hat eine Grundgestein-Decke; die Höhenkarte zeigt dorthin. Das Plugin sucht deshalb **Bodenebenen**: Bodenblöcke über dem Lavameer mit mindestens so viel Luft darüber, wie der Altar hoch ist. Gibt es mehrere Ebenen übereinander (Höhlen), wird jede geprüft, die flachste Stelle gewinnt.
- **Lava zählt wie Wasser**: Lava im Altar oder direkt daneben → dort wird nicht gebaut.
- Hängt Fels zu tief über der Fläche (Decke, Überhang), wird die Stelle verworfen („Decke oder Hang zu nah“ im Log). Felswände am Rand bleiben stehen.
- Nether-Böden und -Pflanzen sind bekannt: Netherrack, Nyzel, Seelensand/-erde, Basalt, Schwarzstein, Magma; Wurzeln, Sprossen, Pilze, Ranken, Feuer.
- **Nether-Riesenpilze** werden wie Bäume nur ganz oder gar nicht entfernt (Stiel, Warzenblöcke, Schroomlicht).
- Gelände: aufgefüllt mit Netherrack (bzw. Seelenerde, Nyzel, wie vorher an der Stelle), Lava am Rand erstarrt zu Schwarzstein, auf neuem Nyzel wachsen Wurzeln und Pilze. Geräumt wird nur bis knapp über den Altar, nie bis zur Decke.

### Düsterer Materialsatz „Schwarzstein“ (NE1)
Beim Setzen im Nether wird jeder Block umgesetzt (Richtung, Hälfte, Form bleiben):

| Oberwelt | Nether |
|---|---|
| Steinziegel (auch Treppen, Stufen, Mauern) | polierte Schwarzsteinziegel, 15 % rissig |
| bemooste/rissige Steinziegel | rissige polierte Schwarzsteinziegel |
| gemeißelte Steinziegel | gemeißelter polierter Schwarzstein |
| Bruchstein, bemooster Bruchstein | Schwarzstein, 6 % vergoldet |
| Stein, glatter Stein, Andesit | polierter Schwarzstein, polierter Basalt |
| Holz | Karmesin (im Wirrwald Wirrholz) |
| Laterne, Fackel, Lagerfeuer | Seelenlaterne, Seelenfackel, Seelenlagerfeuer |
| Skelettschädel | 30 % Witherskelettschädel |

**Bewuchs nach Biom:**

| | Boden | Gras, Farn, Moos | Blumen | Laub |
|---|---|---|---|---|
| Karmesinwald | Karmesin-Nyzel | Karmesinwurzeln | Karmesinpilz | Netherwarzenblock |
| Wirrwald | Wirr-Nyzel | Wirrwurzeln, Nethersprossen | Wirrpilz | Wirrwarzenblock |
| Seelensandtal | Seelenerde | – | Wither-Rose | – |
| Netherödnis | Netherrack | vereinzelt Karmesinwurzeln | Wither-Rose oder Karmesinpilz | vereinzelt Netherwarzenblock |

Ranken, Wasser, Schnee und Seerosen fallen weg. **Herz und Sockel bleiben unverändert** (daran erkennt das Plugin den Ort). Beim Nachfüllen wird die Altarplatte im Nether als rissiger Schwarzsteinziegel ersetzt.

Vorschau: `docs/nether_altar_vorschau.png` (Werkzeug `tools/preview_nether_altar.py`).

### Statuen im Nether immer aktiv (NE4)
War schon so: Der Tageslicht-Stillstand greift nur in der Oberwelt. Neu: Sucht eine Statue einen Landeplatz neben dem Ziel und findet in ±10 Blöcken Höhe keinen, nimmt sie im Nether **nicht** mehr die „Oberfläche“ (das wäre das Nether-Dach).

### Keine fremden Monster an Nether-Orten (NE5)
Im Nether spawnen an **allen** Orten keine natürlichen Monster (Ghasts, Piglins, Hoglins, Magmawürfel, Skelette …): im Ort, 16 Blöcke ringsum und bis 32 Blöcke darüber. Die Teufel-Statue und ihre Helfer sind nicht betroffen.

### Ortssuche
- `/locate structure forgotten_ruins:nether_shrine` und `/fr locate shrine` funktionieren im Nether (schnelle Suche über das Raster, wie in der Oberwelt).
- `/fr plan shrine` legt auch im Nether einen Plan an der eigenen Position an.

## Noch nicht drin
- Kartenkette im Nether (NE7): Die Karte im Nether-Altar zeigt wie bisher zum Friedhof; im Nether gibt es keine, also entsteht dort keine Karte. Kommt mit Schritt 5 (Altar → Kirche).
- Nether-Kirche, Nether-Kloster, Behemoth, Höllentor im Nether: Schritte 2–5.

## Werte
Keine neuen Werte in `balance.yml`. Raster in `datapack/.../structure_set/nether_shrine.json` (auch in `tools/build_shrine.py`).

## Geprüft
- Vorschau gerendert, Umsetzungstabelle gegen alle Blöcke des Altars geprüft (dabei Fehler bei bemoosten Ziegeltreppen gefunden und behoben).
- **Noch nicht übersetzt** (Paper-API hier nicht erreichbar) und **nicht im Spiel getestet**.

## Bitte prüfen
1. Neue Welt, in den Nether, `/locate structure forgotten_ruins:nether_shrine` → Koordinaten, hinfliegen. Konsole meldet „Neuer Ort: Altar (Nether) …“ oder warum nicht („Ort nicht gebaut …“).
2. Steht der Altar auf dem Boden (nicht im Fels, nicht über Lava, nicht unter einer zu tiefen Decke)? Ist ringsum sauber angeglichen?
3. Passt der Schwarzstein-Look und der Bewuchs zum Biom (am besten je einen Altar im Karmesinwald, Wirrwald, Seelensandtal, in der Ödnis)?
4. Steht ein Teufel auf dem Sockel? Erwacht er beim Betreten des Umkreises, ohne Tag/Nacht-Pause?
5. Bleiben Ghasts und Piglins vom Altar fern?
6. Schneller Test ohne Suchen: im Nether an eine passende Stelle stellen, `/fr plan shrine`.
