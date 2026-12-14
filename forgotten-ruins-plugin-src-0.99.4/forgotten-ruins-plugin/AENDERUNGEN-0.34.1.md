# Forgotten Ruins 0.34.1 – Keine Schneisen mehr in Lavaseen

Stand 29.10.2026 · baut auf 0.34.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt empfohlen** (alte Schneisen bleiben sonst stehen).

## Fehler: Schneisen und Gruben in der Lava neben den Orten
In der Lava unter und neben Kirche und Kloster entstanden schmale Gräben mit stehenden Lavawänden, dazu Gruben und ein Basaltring am Ufer.

**Ursache:** Am Rand des Ortes wurde das Gewölbe nicht ab der Ortshöhe ausgehöhlt, sondern ab dem Gelände der Spalte. Über einem Lavasee ist das der Seegrund. Dabei wurde auch die Lava entfernt (Graben), und die Lavasicherung machte aus der Seelava am Ufer Basalt (Ring). Der Gang zur offenen Höhle konnte außerdem unter die Ortshöhe abtauchen und schnitt dann durch Lavaseen.

**Behoben:**
- Ausgehöhlt wird nur noch **über der Ortshöhe**. Was darunter liegt, bleibt, wie es ist: Lavasee, Felsnadeln, Höhlenboden.
- Lava auf oder unter der Ortshöhe wird **nie entfernt**, auch nicht vom Gang.
- Die Lavasicherung (Lava wird Basalt) gilt nur noch über der Ortshöhe, dort wo sie in den Hohlraum laufen könnte. Kein Basaltring mehr am Ufer.
- Der Gang führt nur noch zu Höhlen, deren Boden höchstens einen Block unter der Ortshöhe liegt. Lava auf seinem Weg wird zu Boden (eine Art Damm), statt einen Graben zu hinterlassen.

## Gelände-Rauschen gegen den echten Server geprüft
Mit deinem `paper.jar` (Build für 26.3) und `mojang_26_3.jar` habe ich das Paper-Server-Jar hier erzeugt und nachgesehen. Alle Funktionen, die `NoiseNetherTerrain` über Reflexion aufruft, gibt es genau so: `CraftWorld.getHandle`, `ServerLevel.getChunkSource`, `ServerChunkCache.getGenerator` und `randomState`, `ChunkGenerator.getBaseColumn(x, z, Höhenzugriff, RandomState)`, `NoiseColumn.getBlock(y)`, `getMinY`, `getHeight`, `BlockState.isAir`, `getFluidState`, `FluidState.isEmpty` und `getType` (Lava: `LavaFluid`).

## Geprüft
- Gegen die Paper-API 26.3 übersetzt, ohne Fehler.
- Vorschau ohne Server (`tools/vorschau_0_34/`), Kirche am Lavasee: Der See reicht wieder bis an den Vorplatz, kein Graben, kein Basaltring. Alle übrigen Fälle wie in 0.34.0 (keine Nähte, Grundgestein unberührt).
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, Orte am Lavasee: Reicht die Lava sauber bis an den Ort heran?
2. Gänge zur Höhle: kein Graben mehr durch die Lava?
