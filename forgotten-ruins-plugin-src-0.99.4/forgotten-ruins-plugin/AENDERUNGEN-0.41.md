# Forgotten Ruins 0.41.1 – hängende Statuen schauen in den Raum

Stand 31.10.2026 · baut auf 0.41.0 auf. **Ressourcenpaket unverändert** (0.29.0). Bestehende Welt geht: Die Statuen
richten sich beim nächsten Laden richtig aus.

**Fehler:** In Kopfüber-Kirchen schauten die hängenden Statuen (große und kleine) zur Wand statt in den Raum.

**Ursache:** Die Figur wurde erst ausgerichtet und danach um die Nord-Süd-Achse der Welt auf den Kopf gedreht. Dabei
kehrt sich eine Blickrichtung nach Osten oder Westen um, nach Norden oder Süden nicht. Je nach Drehung der Kirche
schauten die Statuen deshalb zur Wand.

**Behoben:** Die Figur wird jetzt zuerst um ihre eigene Blickachse auf den Kopf gedreht und erst dann ausgerichtet.
Sie schaut also in dieselbe Richtung wie eine stehende Statue auf diesem Sockel (für alle vier Drehungen
nachgerechnet).

Hinweis: `sites.church.nether-upside-down` ist ein Anteil von 0 bis 1 (`1.0` = alle Kirchen kopfüber). Höhere Werte
wirken wie `1.0`.

---

# Forgotten Ruins 0.41.0 – Kopfüber-Kirchen im Nether

Stand 30.10.2026 · baut auf 0.40.0 auf. **Ressourcenpaket unverändert** (0.29.0). **Neue Welt** zum Testen: Schon
geplante Nether-Kirchen bleiben, wie sie sind.

Phase 5, Schritt 6 (Roadmap NE8–NE11).

## Entscheidungen (30.10.2026)

- **Platzsuche** über die Weltgenerierung (wie seit 0.34), nicht nachträglich.
- **Kein Aufstieg** (keine Zwirbelranken): Die Spieler müssen selbst einen Weg hinauf finden.
- **70 % kopfüber**, einstellbar in `balance.yml`.
- **Statuen** hängen kopfüber, drehen sich beim Erwachen und landen auf festem Boden.
- **Der Turm steht** und hängt nach unten (kein Einsturz wie bei der Kirche am Boden).

## Wie es aussieht

Die Kirche hängt an der **Unterseite einer Höhlendecke**. Was am Boden unten liegt, ist jetzt oben: Unterer Keller und
Krypta stecken im Fels über der Decke, darunter hängen Schiff, Dach und der ganze Turm mit Glocke in die Höhle. Der
Eingang liegt direkt unter der Decke. Ringsum ist die Decke glatt angeglichen; Fels, der unter der Decke im Weg hing,
ist weg (wie das Gewölbe bei der Kirche am Boden, nur nach unten). Vorschau: `docs/nether_0_41_kopfueber_hoehle.png`
(große Höhle) und `docs/nether_0_41_kopfueber_gelaende.png` (normales Gelände), links von der Seite, rechts Schnitte.

**Blöcke kopfüber:** Treppen, Stufen und Falltüren sind umgedreht, Laternen hängen bzw. stehen, die Glocke hängt an der
Decke, Knöpfe und Hebel wechseln Boden und Decke. Was kopfüber nicht hält, fällt weg oder wird ersetzt:

| vorher | kopfüber |
|---|---|
| Türen, Kerzen, Teppiche, Schnee, Schienen, Druckplatten | weg (Türöffnung bleibt offen) |
| Stehfackeln | hängende Seelenlaterne |
| Bodenpflanzen (Wurzeln, Pilze, Sprossen, Gras …) | weg, etwa jede dritte wird zu Trauerranken |
| Trauerranken / Zwirbelranken | tauschen |
| Kies, Sand, Trockenbeton | Netherrack bzw. Seelenerde (fällt nicht herunter) |
| Feuer | weg |

## Wann eine Kirche kopfüber hängt

Jede Nether-Kirche würfelt beim Planen (fest aus dem Seed). Bei **70 %** (`sites.church.nether-upside-down`) sucht der
Planer eine Höhlendecke, mit **derselben Platzsuche wie am Boden, nur in der gespiegelten Welt**: Aus der Decke wird
ein Boden, aus der Höhle darunter das Gewölbe. Gewertet wird, wie viel Fels unter der Decke weg muss, wie viele Lücken
im Fels darüber sind (dort kommen die Keller hin), wie offen die Höhle ringsum ist und der Abstand zur Rasterzelle.

Eine Decke wird genommen, wenn
- im Schnitt höchstens **7 Blöcke** Fels unter ihr im Weg hängen,
- im Fels darüber höchstens **3 Blöcke** Lücke sind (sonst gibt es dort keine Decke),
- mindestens **10 von 24** Messpunkten ringsum offen sind (man soll sie hängen sehen),
- die Decke zwischen **y 81 und 99** liegt (Keller bleiben unter dem Grundgestein, die Turmspitze samt Gewölbe über
  dem Lavasee, y 36).

Sonst steht die Kirche am Boden wie bisher (Turm eingestürzt). `/fr nether plan` zeigt dann den Grund, z. B.
„kopfüber verworfen (Decke 98, Fels darunter 1.9, Lücken darüber 4.3, offen 14/24)“.

**Grundgestein:** Die Spiegelachse liegt genau zwischen Grundgestein-Boden und -Decke (y 6 und 121). Die Schutzzone ist
gespiegelt also dieselbe; jede Prüfung im Bau schützt auch kopfüber die richtigen Blöcke.

## Statuen (NE11)

- Alle Statuen der Kirche (2 große, 6 kleine) **hängen kopfüber** unter ihren Sockeln, die Füße an der Unterseite.
- **Erwachen** sie (Countdown wie bisher), richten sie sich unter Steinknirschen auf (gut ½ s) und **springen ab**:
  Sie landen auf dem ersten festen Boden senkrecht darunter. Liegt dort Lava, Magma oder Feuer (oder ist nichts
  darunter), suchen sie den nächsten festen Boden im Umkreis von 16 Blöcken. Mit Staub und dumpfem Aufschlag.
- Danach jagen sie wie immer.
- **Kleine Statuen** kehren nach der Jagd zurück und hängen sich wieder auf (ungesehen, wie bisher beim Zurückkehren).

**Auslöser angepasst:** Kopfüber steht man auf der Decke eines Raumes, nicht auf seinem Boden.
- Countdown: im unteren Keller (jetzt ganz oben im Fels) zählt auch, wer auf seiner Decke steht.
- Kleine Statuen erwachen, wenn man im selben Raum unter ihnen steht (12 Blöcke waagrecht).
- Keine fremden Monster (NE5): kopfüber wird der Raum **unter** der Kirche geschützt statt darüber.

## Testbefehle

| Befehl | Was |
|---|---|
| `/fr nether tp church kopfueber` | zur nächsten Kopfüber-Kirche (auf den Boden darunter; ist dort nur Lava: Sanfter Fall) |
| `/fr nether tp church boden` | zur nächsten Kirche am Boden |
| `/fr nether plan church kopfueber` | hier eine Kopfüber-Kirche bauen lassen (an der besten Decke in der Nähe); gibt es keine, sagt es warum |
| `/fr nether plan church boden` | hier eine Kirche am Boden bauen lassen |
| `/fr nether plan` | Pläne in der Nähe, mit „kopfüber, Decke y …“ |

Die Konsole meldet „Neuer Ort: Kirche kopfüber (Nether) bei …“.

## Werte

```yaml
sites:
  church:
    nether-upside-down: 0.70   # Anteil der Nether-Kirchen, die kopfüber hängen (0 bis 1)
```

## Technisches

- Neu `site/MirrorCanvas`: spiegelt die Welt an y 63,5 (y → 127 − y) und dreht die Blockzustände. `NetherBuilder`
  läuft unverändert darauf. Neu `site/MirrorTerrain`: das Gelände-Rauschen gespiegelt, damit `NetherPlanner.Search`
  Decken statt Böden findet.
- `NetherPlanner.placeFlipped`, Vorlage ohne Einsturz (`template(t, seed, flip)`); Plan merkt sich `flip`
  (`nether_plans_*.json`). `WorldgenPlan.realY/realPlacement/realFloor` rechnen in die echte Welt um.
- `Placement` kennt jetzt `sizeY` und `flip`: Bauplan-y 0 liegt kopfüber oben. Alle Lagen eines Ortes (Herz, Sockel,
  Truhen, Glocke, Fackeln) laufen darüber, `SiteData.flip` merkt es sich.
- `Statue`: `hangFrom`, Absprung (`hangTick`, `land`, `landing`), Wiederaufhängen; neue Merker `hanging`, `hang_home`.
- `RasterPlanner.nearest` mit Filter, `NetherPlanner.manual(…, flip)`.
- Vorschau ohne Server: `tools/vorschau_0_41/` (siehe `LIESMICH.md`).

## Geprüft

- Gegen die Paper-API 26.3 (Build 227) aus deinem Gradle-Cache mit Java 25 übersetzt, ohne Fehler. Jar mit
  Ordner-Einträgen (`datapack/` wird gefunden).
- Vorschau ohne Server, je zwei Gelände (große Höhle, normales Gelände) und mehrere Seeds:
  - kein Chunk schreibt außerhalb seiner Säulen, Grundgestein und Schutzzone unberührt, andere Reihenfolge ergibt
    dieselbe Form;
  - Welt-Lage aus `Placement` stimmt Block für Block mit der Spiegelung überein;
  - alle Sockel an Ort und Stelle, darunter zwei Blöcke Luft für die hängende Statue; alle 10 Truhen da; Glocke hängt;
  - keine Türen, Kerzen, Teppiche, Kies oder Stehfackeln übrig.
- Kirche am Boden und Altar laufen über denselben Code wie in 0.40 (Vorschau ohne Fehler).
- **Nicht im Spiel getestet.** Wie oft eine echte Nether-Höhle eine passende Decke hat, sieht man erst im Spiel; die
  Vorschau hat nur ein künstliches Gelände.

## Bitte prüfen

1. Neue Welt, `/fr nether tp church kopfueber`. Hängt die Kirche schön an der Decke? Keller oben im Fels, Turm unten?
2. Sieht man Lücken, schwebende Felsbrocken oder Lava, die hineinläuft?
3. In den unteren Keller (oben) kommen: Startet der Countdown? Hängen die zwei großen Statuen und springen sie beim
   Erwachen ab, ohne in Lava zu landen?
4. Kleine Statuen: hängen sie, erwachen sie, hängen sie sich nach der Jagd wieder auf?
5. `/fr nether plan` an ein paar Stellen: Wie viele Kirchen hängen wirklich kopfüber? Wenn zu wenige, die Zeilen mit
   „kopfüber verworfen (…)“ schicken, dann passe ich die Grenzen an.
