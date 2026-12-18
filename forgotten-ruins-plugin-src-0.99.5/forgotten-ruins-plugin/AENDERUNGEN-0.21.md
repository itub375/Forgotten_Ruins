# Forgotten Ruins 0.21.1 – Nachbesserung

Stand 23.10.2026 · nach deinem Test von 0.21.0

- **Augen mittig:** Die Augen waren für eine feste Kopfbreite gezeichnet. Bei Morax (breiterer Kopf) saßen sie links, bei Malphas (kleiner Kopf) rechts, bei Focalor leicht links. Jetzt werden sie nach der echten Kopfbreite mittig gesetzt, sowohl die gemalten Augen als auch die leuchtenden Augen davor. Statue und Diener. Dadurch sitzen auch die Augen von Gabriel und der Putten jetzt genau mittig (vorher einen halben bzw. ganzen Pixel daneben). Alle anderen Figuren bleiben unverändert.
- **Größere Keule für Morax:** Kopf etwa 1,5-mal so breit (7 statt 5 Pixel) und länger, mit zwei Eisenbändern, Dornen an vier Seiten, dickerem Griff und Knauf. Der Kopf hängt jetzt knapp über dem Boden.
- **Ressourcenpaket ändert sich** (bei `mode: url` neu hochladen). Plugin-Code und `balance.yml` sind unverändert.

---

# Forgotten Ruins 0.21.0 – Änderungen

Paper 26.3 · Stand 23.10.2026 · baut auf **0.20.0** auf
Umgesetzt: **Roadmap „Vision“, Phase 2** – neue Figuren V3–V5 (MO1–MO8). Übersicht aller 24 Modelle: `docs/figuren_v3_v5.png`.

## Beim Update beachten

- **Das Ressourcenpaket ändert sich stark** (neue Modelle, größere Texturen). Bei `mode: url` die neue `forgotten_ruins_resourcepack.zip` hochladen.
- `balance.yml`: neue Trefferboxen je Variante unter `hitboxes.statues.<figur>.v3` … `v5` und `hitboxes.servants.<figur>.v3` … `v5`. Fehlen sie in deiner Datei, gelten die Standardwerte.
- Neue Welt wie immer, keine Migration.

## Wo erscheinen die neuen Figuren?

**Im Überlebensmodus noch nirgends.** Laut `sites.figures` gehören V3–V5 ins Kloster (Phase 3); Altar, Friedhof und Kirche bleiben bei v0–v2. Zum Ansehen:

| Befehl | zeigt |
|---|---|
| `/fr summon engel 3` … `5` (`true` am Ende = verwahrlost) | Statue, Fassung ① bzw. ② |
| `/fr summon diener engel 3` … `5`, ebenso `teufel` | Diener, Fassung ④ |
| `/fr give trophy teufel 4` | Trophäe zum Aufstellen |
| `/fr set sites.figures.church [0, 1, 2, 3, 4, 5]` | neue Figuren schon in Kirchen (neue Welt) |

Fassung ③ (heil) liegt fertig im Paket. Im Spiel nutzen sie bisher nur die Statuen der Kathedralen, und die bleiben wie entschieden bei v0–v2. Ansehen kannst du sie in `docs/figuren_v3_v5.png`.

## Die sechs neuen Figuren

Je Figur vier Fassungen: ① Statue · ② Statue mit Bewuchs · ③ heile Statue (Himmel bzw. Hölle) · ④ Diener (lebendig, eigene Farben).

| | Figur | Name | Aussehen | Größe |
|---|---|---|---|---|
| **MO1** | Engel V3 | Raphael | Pilger mit hohem **Stab** (Kugel an der Spitze), Reisemantel, Pilgertasche mit Muschel, die Linke zum Segen erhoben | normal |
| **MO2** | Engel V4 | Gabriel | **Posaunenengel**: bläst eine lange Fanfare mit Fahne schräg nach oben, Lockenkopf, Flügel hoch erhoben | etwas kleiner (90 %) |
| **MO3** | Engel V5 | Camael | Kriegerengel in Rüstung mit Lederstreifen, **Hellebarde mit Quaste** (Axtblatt, Stoßspitze, Haken), Faust in die Hüfte gestemmt | etwas größer (108 %) |
| **MO4** | Teufel V3 | Focalor | Meeresdämon mit **Dreizack** und großen **Greifenflügeln**, Tangbart, Flossenohren, Hörner nach hinten, Flossenschwanz | normal |
| **MO5** | Teufel V4 | Morax | **Stierdämon**, fett und klobig, Stiernacken, Nasenring, schwere **beschlagene Eisenkeule** | größer (112 %), etwa 3 Blöcke |
| **MO6** | Teufel V5 | Malphas | kleiner **Krähendämon** mit Schnabel, Fledermausflügeln und **Trankgürtel**, eine Flasche wurfbereit über dem Kopf | klein (82 %) |

Diener-Farben: Raphael grüner Mantel und Holzstab, Gabriel weiß-blau mit goldener Fanfare, Camael Stahl mit Rot; Focalor türkis mit Bronze-Dreizack, Morax rotbraun mit Eisenkeule, Malphas blauschwarz mit violetten Tränken.

**Verwahrlost (②) bricht ab:** Raphaels Stabkugel, Gabriels Schalltrichter, Camaels Hellebardenkopf, eine Dreizackzinke, Morax' Keulenspitze und ein Horn, Malphas' Flasche (dazu je eine Flügelspitze).

### Haltungen

- **Statuen:** vier Posen wie bisher (Grundhaltung, Abwehr, Greifen, Lauern). Die Waffe bleibt dabei in der Hand.
- **Diener:** sieben Haltungen, schon vorbereitet für Phase 4: bereit, zwei Schritte, Ausholen, Zuschlagen und je zwei Sonderhaltungen:

| Figur | Sonderhaltungen (für Phase 4) |
|---|---|
| Raphael | Schild wirken · Teleport |
| Gabriel | Heil-Lied (Fanfare zum Himmel) · Schadens-Lied (Fanfare nach vorn) |
| Camael | Wirbel A · Wirbel B |
| Focalor | Sturz anfliegen · Sturz |
| Morax | Wurf ausholen · Keulenwurf |
| Malphas | Schweben auf · Schweben ab |

**Fähigkeiten** haben die neuen Diener noch nicht eigene: Bis Phase 4 kämpfen sie wie v0–v2 (V3 wie v0, V4 wie v1, V5 wie v2), nur mit ihrer eigenen Gestalt.

## MO7 · Nether-Bewuchs für alle Teufel

Teufel stehen nur noch im Nether. Ihre Fassung ② (verwahrlost) zeigt deshalb statt Moos und Flechten jetzt **Karmesin-Nyzel und Netherwarzen**, in Flecken **Wirr-Nyzel**, herabhängende **Trauerranken** und vereinzelt Pilzlicht. Gilt für v0–v5, auch für die verwahrlosten Teufelstrophäen. Engel behalten das Moos.

## MO8 · Trefferboxen je Variante

| Variante | Statue (B × H) | Diener (B × H, mal Dienergröße) |
|---|---|---|
| Engel V3 Raphael | 1,5 × 2,8 | 1,3 × 2,3 |
| Engel V4 Gabriel | 1,5 × 2,6 | 1,3 × 2,1 |
| Engel V5 Camael | 1,8 × 2,85 | 1,5 × 2,3 |
| Teufel V3 Focalor | 1,5 × 2,6 | 1,3 × 2,1 |
| Teufel V4 Morax | 2,3 × 3,0 | 1,9 × 2,5 |
| Teufel V5 Malphas | 1,2 × 2,0 | 1,0 × 1,6 |

Gemessen an den Modellen (Körper ohne Flügel, Waffen zählen nicht mit). Mit `/fr hitbox` prüfen, mit `/fr set hitboxes.statues.teufel.v4.width 2.0` anpassen. Der echte Körper (Wegfindung, Türen) bleibt bei allen gleich groß.

## Technisches

- Engel- und Teufel-Texturen sind jetzt **512 × 512** (sechs Varianten passen nicht mehr auf 256). Putten, Kobolde und Beelzebub bleiben bei 256.
- **Fix:** Bei Quadern mit krummen Maßen lag der Texturausschnitt bisher um Bruchteile eines Pixels neben der bemalten Fläche (bei den neuen, skalierten Figuren als schwarze Ecken sichtbar). Jetzt beginnt jede Fläche genau dort, wo sie bemalt ist. Bei Beelzebub, Putten und Kobolden ändern sich dadurch einzelne Randpixel minimal.
- Werkzeuge: Die neuen Figuren stehen in `tools/gen_models.py` (`engel_stab`, `engel_posaune`, `engel_hellebarde`, `teufel_dreizack`, `teufel_keule`, `teufel_trank`), Diener-Farben und Haltungen in `tools/gen_servants.py`, Trophäen-Bilder in `tools/gen_items.py`. `python tools/gen_pack.py --vision` erzeugt die Vorschauen `docs/diener_vision.png` und `docs/fassungen_vision.png`.
- `tools/static/` war nicht mehr auf dem Stand des Pakets (Intro-Klänge, Texte zu Ring, Schädel und Intro fehlten); ein neuer Lauf von `gen_pack.py` hätte sie gelöscht. Jetzt abgeglichen, und `gen_intro_sounds.py` schreibt in beide Ordner.

## Geprüft

Alle Modelle von `gen_pack.py` erzeugt und auf gültige Koordinaten geprüft, alle 1 411 Modellverweise in `statues.json` vorhanden, `statues.json` mit dem Plugin-Code geladen (6 Varianten je Figur, 4 Posen, 7 Diener-Haltungen). Plugin kompiliert. Nicht im Spiel getestet. Bitte prüfen:

1. `/fr summon engel 3` bis `5` und `teufel 3` bis `5`, jeweils auch mit `true`: Sehen Statue und verwahrloste Fassung aus wie in `docs/figuren_v3_v5.png`? Bewegen sie sich sauber (Posenwechsel)?
2. `/fr summon diener engel 4` und `/fr summon diener teufel 4`: Laufen, Ausholen, Zuschlagen.
3. `/fr hitbox` an Morax und Malphas: passen die gelben Boxen?
4. `/fr give trophy engel 5` aufstellen und Haltung wechseln.
