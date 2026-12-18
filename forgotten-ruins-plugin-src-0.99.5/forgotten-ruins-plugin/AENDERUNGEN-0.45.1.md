# Forgotten Ruins 0.45.1 – Codex-Bilder Tinte und Holzschnitt sichtbar

## Fehler

Im Probebuch (`/fr codex bilder`) erschienen nur die Pixelart-Bilder, Tinte und Holzschnitt blieben leer.

**Ursache:** Minecraft legt Schrift-Glyphen auf Texturseiten von höchstens **256 × 256 Pixeln** ab. Größere Bilder
werden ohne Meldung verworfen. Tinte und Holzschnitt waren 448 × 416 groß, Pixelart nur 112 × 104.

## Änderung

- Tinte und Holzschnitt jetzt **224 × 208** (doppelte Auflösung der 112 × 104 GUI-Pixel). Linien und Schraffur
  entsprechend kräftiger gezeichnet.
- `tools/codex_art/build.py` skaliert eigene Bilder auf diese Größe und bricht ab, falls ein Bild über 256 Pixel liegt.
- Nur das Ressourcenpaket und die Werkzeuge haben sich geändert, am Java-Code nichts. Neues Paket einspielen genügt.

## Testen

`/fr codex bilder tinte` und `/fr codex bilder holzschnitt`: Bild erscheint über den Zeilen 1–12.
