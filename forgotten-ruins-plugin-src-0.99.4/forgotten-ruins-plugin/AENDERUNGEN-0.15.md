# Forgotten Ruins 0.15.0 – Änderungen

Paper 26.3 · Stand 22.10.2026 · baut auf **0.14.0** auf
Umgesetzt aus der Roadmap: **Paket G** (D1–D10, I5, I6).
Vorschau: `docs/diener_paket_g.png` (alle Diener mit allen Haltungen), `docs/items_vorschau.png`

## Beim Update beachten

- **Das Ressourcenpaket ändert sich.** Spieler laden es beim nächsten Einloggen neu. Bei `mode: url` die neue `forgotten_ruins_resourcepack.zip` hochladen.
- **Statuen bleiben, wie sie sind.** Statuen in Kirchen, an Altären, auf Friedhöfen und in Himmel und Hölle nutzen ihre bisherigen Modelle und Texturen. Diese Dateien sind unverändert. Neu sind nur eigene Dateien für die Diener, die Fliege und das abgenutzte Schwert.
- `balance.yml` wird auf **Stand 2** gebracht. Nur Werte, die noch auf dem alten Standard stehen, werden angepasst:
  - Lichtengel halten 9–16 Blöcke Abstand (vorher 6–12).
  - Beelzebubs Fliegen machen 0,5 Schaden je Stich und leben 10 s (vorher 6 Schaden über 6 s).
- Neue Abschnitte für die Fähigkeiten unter `servants.angel` und `servants.devil`. Fehlen sie, gelten die Standardwerte.
- `config.yml` und Welten bleiben unverändert.

## D9 · Eigene Figuren für die Diener

Die Diener sehen jetzt lebendig aus, nicht mehr wie Statuen. Jede Variante hat eigene Kleidung, Haut- und Haarfarben, und der Unterkörper ist nicht mehr bei allen derselbe.

| Diener | Aussehen |
|---|---|
| Engel v0 – Lichtengel | helle Haut, langes blondes Haar mit goldenem Stirnreif, weißes Kleid mit goldener Schärpe, nackte Füße |
| Engel v1 – Wellenengel | braune Haut, schwarze Locken, hellblaue Tunika bis zum Knie, Ledergürtel, weißer Umhang, Sandalen |
| Engel v2 – Schwertengel | gebräunte Haut, rotbraunes Haar, silberner Brustpanzer, Lederstreifen, Beinschienen, roter Umhang |
| Teufel v0 – Bockteufel | **braunes Fell, graue Hörner**, rotbraune Haut, gelbe Augen |
| Teufel v1 – Wasserspeier | schiefergraue, leicht bläuliche Haut, knochenfarbene Hörner und Krallen, orange Augen |
| Teufel v2 – Gefallener | fahle Haut, schwarze Hörner, blutrote Flügel und Fetzen, rote Augen |

- Engel haben keine leuchtenden Augen mehr und sind normal beleuchtet. Die Augen der Teufel glühen weiter.
- Jede Figur hat zwei neue Haltungen für die neuen Fähigkeiten (siehe Vorschaubild).

## D10 · Schwertengel

- Das Schwert liegt **einhändig in der Rechten** und wird normal gehalten: im Stand zeigt die Klinge schräg nach vorn. Die linke Hand ist frei.
- **Angriff als Schlag:** Beim Ausholen geht das Schwert hoch hinter die Schulter, dann folgt der Schlag quer nach vorn unten.

## D1–D8 · Neue Fähigkeiten

Jeder Diener behält seine bisherige Fähigkeit und bekommt neue dazu. Die neuen Fähigkeiten haben eine **eigene Abklingzeit** und kommen nicht gleich nach dem Erscheinen. Ist eine bereit und passt die Lage, hat sie Vorrang.

| ID | Diener | Fähigkeit | Wann | Wirkung |
|---|---|---|---|---|
| D1 | Engel v0 | **Salve** | ein Spieler ist näher als 5 Blöcke | 10 kleine, schnelle Lichtkugeln im Abstand von 3 Ticks, leicht gestreut, je 1 Herz |
| D2 | Engel v0 | mehr Abstand | immer | hält 9–16 Blöcke Abstand (vorher 6–12) |
| D3 | Engel v1 | **Sturzflug** | Ziel 5–14 Blöcke entfernt, Platz nach oben | steigt 5 Blöcke auf, fliegt über das Ziel, hängt dort kurz (goldener Kreis am Boden), fällt. Aufprall: 3 Herzen direkt darunter, dazu eine kleinere Druckwelle |
| D4 | Engel v1 | **Sog** | Ziel 12–26 Blöcke entfernt, **kein Spieler näher als 5 Blöcke** | zieht das Ziel 1,5 s lang heran (Lichtfaden), endet bei 3 Blöcken Abstand oder ohne Sichtlinie |
| D5 | Engel v2 | **Stoß** | Ziel 4–10 Blöcke entfernt, gleiche Höhe | stürmt mit gestrecktem Schwert los, 4 Herzen und Rückstoß, bleibt nach dem Treffer stehen |
| D6 | Teufel v0 | **Sprungangriff** | Ziel 4–10 Blöcke entfernt | duckt sich, springt im Bogen zum Ziel (höchstens 10 Blöcke). Beim Aufprall 3,5 Herzen und Rückstoß im Umkreis von 2,4 Blöcken |
| D7 | Teufel v1 | **Vulkan** | Ziel bis 16 Blöcke entfernt | schleudert 8 Lavabrocken steil nach oben. Einer fällt beim Ziel, die anderen ringsum bis 9 Blöcke. Je 2 Herzen und 3 s Brennen. Setzt keine Blöcke in Brand |
| D8 | Teufel v2 | **Feueratem** | Ziel bis 7 Blöcke entfernt, in Sicht | holt Luft, speit dann 1,6 s lang Feuer in einem Kegel (±22°) und dreht langsam mit. Alle 5 Ticks 1 Herz und Brennen |

Alle Werte stehen in der `balance.yml`, je Fähigkeit mit Schaden, Reichweite, Abklingzeit (`min-seconds`/`max-seconds`), Ausholen und Nachlauf:
`servants.angel.salvo | dive | pull | thrust`, `servants.devil.leap | volcano | breath`.

## I5 · Beelzebubs Fliegen (Bogen)

- Statt Schaden über Zeit ruft ein Treffer **4 schwarze Fliegen**. Es sind unsichtbare Bienen mit eigenem Fliegen-Modell: schwarzer Leib, rote Augen, graue Flügel.
- Sie umschwirren **nur das getroffene Wesen** und stechen es, je **0,5 Schaden**, ohne Gift. Sie sterben nicht am Stich.
- Nach **10 s** verschwinden sie. Ein weiterer Treffer frischt die Zeit auf.
- Der Getroffene hört das aggressive Summen.
- Fliegen lassen nichts fallen und geben keine Erfahrung. Nach einem Neustart übrig gebliebene Fliegen werden entfernt.
- Werte: `enchantments.beelzebub.flies | damage | seconds`.

## I6 · Stumpfes Schwert des Engels

Neues, sichtbar abgenutztes Bild: matte, fleckige Klinge mit Scharten, Rostflecken, ausgebrochene Spitze, angelaufenes Gold und abgegriffener Griff.

## Neuer Testbefehl

| Befehl | Wirkung |
|---|---|
| `/fr diener ability <fähigkeit>` | Fähigkeit des nächsten Dieners sofort auslösen: `gatling`, `dive`, `pull`, `thrust`, `leap`, `volcano`, `breath` (und die alten) |

Zum Testen: `/fr test diener <engel|teufel> <0-2>`, dann `/fr diener ability …`.

## Nicht im Spiel getestet

Kompiliert gegen die Paper-API-Quellen. Geprüft ohne Server:

- Das Ressourcenpaket neu erzeugt und mit 0.14 verglichen: Alle Statuen-Dateien sind gleich, nur neue Dateien und das Schwertbild sind dazugekommen.
- Alle Modelle sind gültig.
- Die Haltungen sind gerendert (Vorschaubild).

Im Spiel bitte prüfen:

1. Aussehen der Diener in Himmel und Hölle. Die Statuen dort sehen unverändert aus.
2. Jede neue Fähigkeit einmal mit `/fr diener ability`.
3. Sturzflug und Sprung in engen Räumen: Sie brechen an Decken ab und landen sauber.
4. Bogen mit Beelzebubs Fliegen auf einen Mob und auf einen Spieler.

---

# 0.15.1 – Fehlerbehebung: Diener als lila-schwarze Würfel

**Fehler in 0.15.0:** Im Plugin-Jar steckte noch das Ressourcenpaket aus 0.14. Ihm fehlten die neuen Diener-Figuren, die Fliege und das neue Schwertbild. Deshalb zeigte das Spiel die Diener in Himmel und Hölle als lila-schwarze Würfel. Die separat gelieferte `forgotten_ruins_resourcepack.zip` war bereits richtig.

**Behoben:** Das Jar enthält jetzt das neue Paket. Spieler laden es beim nächsten Einloggen automatisch neu (neue Prüfsumme). Sonst keine Änderungen.
