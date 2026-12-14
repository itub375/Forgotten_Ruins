# Forgotten Ruins 0.28.1 – Himmelstor: Podeste, Feuerschalen, Schilder

Stand 28.10.2026 · Nachbesserung zu 0.28.0 nach deinem Test. **Ressourcenpaket unverändert** (0.27.0). Neue Welt nötig bzw. `/fr gate build heaven`, sonst steht noch die alte Insel.

## Was sich ändert

1. **Schilder nur mit Namen.** „Engel v0“ bzw. „Engelsritter“ ist weg, auf dem Schild steht nur noch Uriel, Azrael … Michael.
2. **Schilder stören nicht mehr.** Sie hängen jetzt als Tafel unten am Fuß des Podests (Bodenhöhe, Seite zur Mitte), nicht mehr am Sockelblock. Klickt man trotzdem auf Schild oder Säule, zählt das wie ein Klick auf den Sockel.
3. **Podeste der Engel** (`docs/himmelstor_podest_engel.png`), 3 Blöcke hoch:
   - unten ein voller 3 × 3-Sockel aus Sandstein mit gemeißelten Ecken,
   - darauf ein Ring aus glatten Sandsteinstufen, die zur Mitte ansteigen, in der Mitte eine Quarzsäule,
   - oben der Sockelblock (Quarz, mit Statue Gold).
4. **Michaels Podest** (`docs/himmelstor_podest_michael.png`), 4 Blöcke hoch:
   - unten eine volle runde Stufe (5 × 5 ohne Ecken),
   - darauf dieselbe Rundung als Stufenring mit Quarz in der Mitte,
   - darüber ein Ring aus Quarzstufen um eine Quarzsäule,
   - oben der Sockelblock.
5. **Feuerschalen statt Lagerfeuer.** Ein Kessel auf einem gemeißelten Sandsteinfuß. Aus: leerer Kessel. An: Lavakessel, der leuchtet, mit kleinen Flammen und Lichtfunken darüber, ohne Rauchwolken. Michaels zwei Schalen stehen weiter oben auf den Pfeilern neben dem Portal. Lava kann man nicht herausschöpfen.
6. **Insel größer** (Halbachsen 23 × 21 statt 16 × 17), Halbkreis weiter (Radius 11 statt 9), die Schalen stehen am Rand des Platzes.

Vorschau: `docs/himmelstor_halbkreis.png`, `docs/himmelstor_draufsicht.png`.

## Technisches

- `GateBuilder`: Bauplan 7, Sockelblock der Engel 2, Michaels 3 über dem Boden (`HEAVEN_PEDESTALS`), `anglePodium`, `michaelPodium`, `stairRing`, `bowl`, `signAt` (Bodenhöhe), `podiumCore` (Säule, geschützt und klickbar).
- `GateManager`: Schalen als `CAULDRON`/`LAVA_CAULDRON`, Flammen-Partikel (`bowlFlames`), Klick auf Schild/Säule führt zum Sockel, Kessel gegen Eimer geschützt.

## Geprüft

- Gegen die echte Paper-API übersetzt.
- Insel mit dem echten Baucode in einer nachgebauten Welt erzeugt, Podeste mit echten Stufenformen gerendert.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Gefallen dir die Podeste? Stehen die Stufen richtig (steigen zur Mitte an, Ecken rund)?
2. Sind die Namenstafeln unten gut lesbar?
3. Gefallen dir die Feuerschalen?
4. Passt die Größe der Insel?
