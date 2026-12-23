# Forgotten Ruins 0.58.5 – Schädel des Satans: Kiefer vorn

Stand 24.11.2026 · baut auf 0.58.4 auf (Paket 1K weiter im Test) · **nur das Ressourcenpaket ist neu** (plus
Versionsnummer). Ressourcenpaket neu laden. Neue Welt wie immer.

## Ursache

Seit 0.58.2 wurde jedes Teil von Satans Kopf beim Backen zusätzlich um 180° gedreht (wie das Plugin es bei den
Item-Displays der Boss-Figur ausgleicht). Für das Item war das falsch: Schädel und Kiefer lagen dadurch gegenläufig,
**der Unterkiefer ragte hinten aus dem Kopf**. In der Vorschau fiel das nicht auf, weil sie die Texturen ebenfalls
um 180° verdreht zeigte.

## Behoben

- Der Schädel wird ohne diese Drehung gebacken: **Augen, Zähne, Hauer und Unterkiefer liegen vorn**, das Gesicht
  zeigt auf dem Kopf nach vorn.
- Der Unterbiss ist leicht gemildert (Kiefer 1,5 Pixel zurück statt Satans volle Länge).
- Größe unverändert (12 Pixel breit), Hörner in voller Länge.
- Die **Keule** wird ebenfalls ohne die Drehung gebacken (Flansche und Griff jetzt genau wie bei Satan).
- Die Vorschau zeigt die Texturen jetzt richtig herum.

## Technik

- `tools/gen_satan_items.py`: `ITEM_FLIP = np.eye(4)`, `SKULL_SHIFT` Kiefer −1,5 px, `_face_corners` der Vorschau
  korrigiert (Nord/Süd und Ost/West getauscht).

## Bitte prüfen

1. Schädel aufsetzen und auf einen Rüstungsständer: Gesicht vorn, Kiefer unter dem Mund, nichts ragt hinten heraus?
2. Keule in der Hand: sieht sie aus wie vorher (oder besser)?
