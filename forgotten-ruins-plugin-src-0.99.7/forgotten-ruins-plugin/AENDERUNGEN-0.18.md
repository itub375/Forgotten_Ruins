# Forgotten Ruins 0.18.0 – Änderungen

Paper 26.3 · Stand 23.10.2026 · baut auf **0.17.0** auf
Umgesetzt aus der Roadmap: **BL10, Ring des Ophaniel.** Damit ist **Paket H fertig.**

## Beim Update beachten

- **Das Ressourcenpaket ändert sich** (Ring: Bild, Modell, Sprachdateien). Bei `mode: url` die neue `forgotten_ruins_resourcepack.zip` hochladen.
- `balance.yml`: neue Werte unter `items.rewards.ring`. Fehlen sie, gelten die Standardwerte.
- **Wurde Ophaniel schon besiegt,** legt das Plugin den Ring 5 s nach dem Start in seine Belohnungstruhe am Todesort. Der genaue Ort steht im Log. So lief es auch beim Schädel.
- `config.yml` und Welten bleiben unverändert.

## BL10 · Ring des Ophaniel

Vierte Belohnung des Ophaniel. Es gibt ihn nur einmal pro Server, mit demselben Schutz vor Verlust und Vervielfältigung wie die anderen Belohnungen.

**Aussehen:** ein einzelner leuchtender Augenring wie die Ringe des Bosses. Im Inventar ein goldener Ring mit blauen Augen. In der Hand, im Rahmen und am Boden das 3D-Modell, aufrecht und klein.

**Wirkung nur in der zweiten Hand:**

| Wirkung | Einzelheiten | Wert in `items.rewards.ring` |
|---|---|---|
| **Licht** | Ein unsichtbarer Lichtblock der Stufe 15 wandert am Kopf des Trägers mit. Im Wasser leuchtet er auch, Wasser bleibt Wasser. Ist am Kopf kein Platz, sitzt er an den Füßen. Ablegen, ausloggen oder sterben löscht das Licht. | `light-level` |
| **Geschosse ablenken** | Pfeile, Dreizacke, Feuerbälle, Schneebälle, Tränke und andere Geschosse, die näher als 5 Blöcke kommen und auf den Träger zufliegen, werden **einmal um 20°** zur Seite gelenkt (Lichtfunken, heller Klang). Treffer sind seltener, aber nicht ausgeschlossen. Eigene Geschosse des Trägers sind nicht betroffen. | `deflect-degrees`, `deflect-range` |
| **Schädliche Effekte halb so lange** | Gift, Wither, Schwäche, Langsamkeit, Blindheit, Dunkelheit (auch die der Statuen), Übelkeit und alle anderen schädlichen Effekte dauern nur halb so lange. Die Stärke bleibt. Unendliche Effekte und Sofortschaden sind nicht betroffen. | `debuff-factor` |

Nicht betroffen von der Ablenkung sind die Lichtkugeln, Feuerbälle und Lavabrocken der Diener und Bosse. Das Plugin baut sie selbst und nicht aus echten Geschossen. Sag Bescheid, wenn der Ring auch sie ablenken soll.

## Nicht im Spiel getestet

Kompiliert. Bitte prüfen:

1. Ring in die zweite Hand: Wird es nachts hell? Das Licht soll mitwandern und beim Ablegen verschwinden.
2. Skelett in der Nähe: Fliegen die Pfeile sichtbar am Ziel vorbei oder streifen sie es nur?
3. Spinne in der Höhle oder Wurftrank der Schwäche: Läuft der Effekt nur halb so lange?
4. Wie sitzt der Ring in der Hand (Größe, Lage)?
