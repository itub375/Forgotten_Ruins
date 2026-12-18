# Forgotten Ruins 0.45.4 – Tinten-Bilder für alle Engel und Teufel

Tinte ist der gewählte Stil. Jetzt haben alle **14 Figurenseiten** ein Bild:

| Engel (Klosterhalle) | Teufel (Netherhöhle) |
|---|---|
| Michael, Uriel, Azrael, Jophiel, Raphael, Gabriel, Camael | Behemoth, Asmoday, Aym, Amon, Focalor, Morax, Malphas |

- Gerendert aus den echten Statuenmodellen (v0–v5), Figur schräg, Hintergrund gerade und symmetrisch.
- Engel: Schraffur kräftiger, weil der helle Stein sonst fast ohne Schatten bleibt; etwas weniger schräg gedreht.
- Teufel: rote Akzente (Augen, Glut) in roter Tinte wie bei Behemoth.
- Holzschnitt und Pixelart bleiben nur als Proben für Michael und Behemoth.
- Keine Codeänderung: Jede Seite mit Bild bekommt automatisch ihre Bildseite (`codex_images.json` neu erzeugt).

## Testen

`/fr codex bilder tinte` zeigt alle 14 Bildseiten mit ihren Texten. Im echten Codex erscheint die Bildseite vor der
Figurenseite, sobald man sie gefunden hat.

Übersicht: `docs/codex_tinte_figuren.png`.

## Einspielen

Ressourcenpaket **und** Plugin neu bauen (die Liste `codex_images.json` liegt im Plugin-Jar).
