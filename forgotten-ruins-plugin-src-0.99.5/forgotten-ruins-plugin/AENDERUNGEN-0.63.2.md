# Forgotten Ruins 0.63.2 – Ophaniel auf Balkonhöhe, Strom-Klänge

Stand 03.12.2026 · Paket 2E, Rückmeldung zu 0.63.1 · Test im Spiel offen

- **Ophaniel merkt, wenn du erhöht stehst** (Balkon, Seitenbalkon, ab 2,5 Blöcken über dem Kirchenboden): er fliegt dann so hoch, dass er etwa 4,5 Blöcke über dir schwebt statt unter dir (unter dem Gewölbe bleibt Platz für die Ringe). Sprünge zählen nicht.
- **Ringwurf auf deiner Höhe:** Er sinkt nicht mehr bis zum Boden, sondern auf deine Höhe, und die drei Ringe fliegen auf Höhe des Spielers (auch über einen Balkon).
- **Löwenblitz mit elektrischen Klängen:** Knistern beim Aufladen und entlang des Blitzes, Strombrummen am Maul, ein eigener **Stromschlag-Klang** (mit Funken) beim Getroffenen; Knistern auch bei den Blitzen des Sturzflugs. Klänge selbst erzeugt (`boss.lightning.zap`, `.buzz`, `.shock`), austauschbar.

## Werte
`bosses.ophaniel.flight.raised-min` (2.5), `flight.raised-above` (4.5).

## Technik (für Claude)
- `OphanielBoss.adaptHeight()` jeden Tick: `targetLift`, `airHeight`/`groundHeight` jetzt veränderlich (Grundwerte `baseAir`/`baseGround`), Deckenhöhe `ceilingAbove()` (über dem Spieler, wenn er erhöht steht); Ringe auf `floor + targetLift + rings.height`.
- `OphanielForm.zap()`; Klänge in `tools/static/.../sounds/boss/zap1-4`, `brummen1-2`, `schlag1-3` (synthetisch).
