# Forgotten Ruins 0.46.2 – Codex-Zeichnungen nur mit der Figur

Entscheidung: Die Tinten-Zeichnungen bleiben, aber **ohne Hintergrund** – nur der Engel bzw. Teufel.

- Alle 14 Figurenseiten: Figur in ihrer Pose und Ansicht, darunter Bodenlinie mit Schatten, sonst nur das Buchpapier.
  - Engel: Pose und Blickwinkel aus den Szenen (0.46.1), Requisiten und Gabriels Chor entfallen.
  - Teufel: Posen aus 0.45.5, Hintergrund entfällt; Augen und Glut weiter in roter Tinte.
- Szenen und Hintergründe bleiben im Werkzeug erhalten: `ONLY_FIGURE = False` in
  `tools/codex_art/gen_codex_art.py` schaltet sie wieder ein.
- `szenen.py`: Nebenfiguren mit `fit=False` (Gabriels Chor) zählen nicht mehr als Hauptfigur.

Übersicht: `docs/codex_tinte_figuren.png`.

## Einspielen

Nur das Ressourcenpaket (die Bildliste im Jar ist unverändert).
