# Forgotten Ruins 0.32.1 – Nie mehr durchs Grundgestein

Stand 28.10.2026 · baut auf 0.32.0 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig** (in der alten bleibt das Loch in der Decke).

## Fehler
Die erste Nether-Kirche durchbrach die Grundgestein-Decke.

**Ursache:** Beim zweiten Suchdurchgang (Aushöhlen, 0.32.0) reichten schon 4 Blöcke Luft über dem Boden, um eine Bodenebene zu finden, auch dicht unter der Decke (bis y 122). Die Kirche braucht samt Gewölbe aber gut 25 Blöcke nach oben. Gelände, Vorlage und Gewölbe haben dann alles darüber entfernt bzw. überschrieben, auch Grundgestein.

## Behoben, doppelt gesichert
1. **Platzsuche:** Im Nether wird eine Stelle verworfen, wenn der Ort samt Gewölbe (Kirche: höchster Block + 4) bis auf 6 Blöcke an die Decke (logische Höhe 128) heranreicht oder sein Keller bis auf 6 Blöcke an den Boden der Welt. Im Log: „zu nah am Grundgestein“.
2. **Schutz beim Bauen:** Grundgestein wird nie verändert, in keiner Welt. Im Nether bleibt außerdem alles ab y 122 aufwärts und bis y 5 abwärts unberührt. Das gilt für Geländeformung, Gewölbe, Vorlage und Turmschutt. Selbst wenn eine Rechnung danebenliegt, kommt nichts mehr an die Decke.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt: keine Fehler.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, Nether: Kirchen und Altäre bleiben unter der Decke, die Decke bleibt geschlossen (auch von oben auf dem Nether-Dach nachsehen).
2. `/fr nether plan`: Wie oft steht „zu nah am Grundgestein“?
