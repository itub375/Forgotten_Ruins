# Forgotten Ruins 0.58.1 – Satans Trophäen im neuen Aussehen

Stand 24.11.2026 · baut auf 0.58.0 auf (enthält Paket 1K, dessen Test noch offen ist) · **nur das Ressourcenpaket
ist neu**, der Java-Code ist unverändert. Spieler laden das Paket einmal neu. Neue Welt wie immer.

## Schädel des Satans = Satans Kopf

- Das 3D-Modell ist jetzt **Satans eigener Kopf** aus dem Boss-Modell (SH11): Schädel, Unterkiefer mit Unterbiss und
  Hauern, drei rote Augen, Watussi-Hörner in **voller Länge**, mit Satans Textur.
- **Größe:** Der Schädel (ohne Hörner) ist auf dem Kopf **so breit wie der Spielerkopf** (8 Pixel), die Hörner
  ragen etwa 1,7 Blöcke weit auseinander. Der Kiefer reicht etwas unter das Kinn.
- Gilt auch für Helme mit Schädel-Skin. In Hand, Rahmen und am Boden das 3D-Modell, kleiner.

## Schwert des Satans = Satans Keule

- Das Schwert sieht jetzt aus wie **Satans Flanschkeule** (Knauf mit Dorn, Lederwicklung, Stiel mit Ringen,
  Flanschkopf mit acht Klingen), mit Satans Textur und Glutrissen.
- **Größe:** in der Hand **1,5 Blöcke** lang (Satans eigene ist 4,2). Sie liegt wie ein Vanilla-Schwert in der Hand:
  schräg, Griff unten, gleiche Haltung in erster und dritter Person.
- Werte und Verhalten des Schwerts (Schaden, Feuer, Feuerschweif) bleiben gleich.

## Inventar: neue flache Bilder (32 × 32)

- **Schädel:** Kopf von vorn mit roten Augen und Hörnern.
- **Schwert:** die Keule schräg, wie Schwerter im Inventar.
- **Statue des Satans:** die ganze Figur (Hörner, grauer Oberkörper, Bockbeine, Keule).

Die Bilder werden aus den 3D-Modellen mit Satans Textur gezeichnet, mit dunkler Umrandung.

## Technik

- `tools/gen_satan_items.py` (neu, wird von `gen_pack.py` nach `gen_crowd` aufgerufen): backt die Teile `head`, `jaw`,
  `*_horn1..4` bzw. `club`, `club_head`, `club_head2` aus `statues.json` (Grundhaltung, mit `ITEM_FLIP` wie im Plugin)
  zu `models/item/reward/skull_3d.json` und `sword_3d.json` (freie Elementdrehung X, Y, Z). Größen oben in der Datei
  (`SKULL_WIDTH_PX`, `CLUB_BLOCKS`). Enthält einen kleinen Rasterizer für die Inventarbilder
  (`textures/item/reward/skull.png`, `sword.png`, `satan_statue.png`).
- `items/reward/skull.json` und `sword.json`: im Inventar das flache Bild, sonst das 3D-Modell.
- Die alte Schädeltextur `skull_model.png` wird nicht mehr benutzt.

## Bitte prüfen

1. `/fr give` Schädel und Schwert (oder aus der Boss-Truhe): Wie sehen die Symbole im Inventar aus?
2. Schädel aufsetzen (bzw. Helm mit Skin): Sitzt der Kopf richtig auf dem Spielerkopf, Gesicht nach vorn? Passt die
   Größe? (Größe und Lage lassen sich leicht nachstellen.)
3. Schwert in die Hand, erste und dritte Person (F5): Liegt der Griff in der Hand, zeigt der Keulenkopf nach oben vorn?
4. In einen Rahmen hängen und auf den Boden werfen.
5. Statue des Satans im Inventar: neues Symbol.
