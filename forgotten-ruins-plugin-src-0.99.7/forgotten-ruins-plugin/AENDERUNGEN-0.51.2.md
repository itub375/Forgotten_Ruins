# Forgotten Ruins 0.51.2 – Codex-Bild Satan (SH12)

Baut auf 0.51.1 auf. Nur das Ressourcenpaket und die Bildliste `codex_images.json` haben sich geändert, am Java-Code
nichts. Die JAR wurde deshalb aus der 0.51.1 zusammengesetzt (Gradle war hier nicht erreichbar).

## SH12 · Satan auf seinem Thron

- Tinte wie die anderen Figuren, gerendert aus dem echten Spielmodell in der Haltung `sitzen`.
- **Blick von vorn und steiler von oben** (Neigung 0,45), auf ihn herab.
- **Nur fürs Bild geänderte Beine:** Die Oberschenkel sind weiter gespreizt, die Unterschenkel stehen nach vorn, damit sie
  vor dem Sitz zu sehen sind. Im Spiel bleibt die Haltung `sitzen` unverändert.
- **Thron nach dem Bauplan im Kolosseum:** Podest, Sitz, Armlehnen und die Lehne mit dem Knochenschädel. Er läuft oval um
  Satan herum aus, so bleibt das Bild freigestellt wie die anderen Figurenseiten.
- **Rot** sind nur seine drei Augen, das Pentagramm und die Risse an der Keule. Die Keule lehnt rechts von ihm.

## Technik

- Neu `tools/codex_art/satan_thron.py` → `tools/codex_art/eigene/tinte/satan.png`
  (vorher `python tools/gen_pack.py`, danach `python tools/codex_art/build.py`).
- Stellschrauben im Skript: `LEGS` (Spreizen, Unterschenkel nach vorn, Sprunggelenk), `make(pitch=…, fade=…)`.
- Kontrolle: Ohne Beinänderung ergeben die Matrizen genau `statues.json` (Abweichung 0,0000005).
- In `codex_images.json` kommt `satan` dazu; dadurch rücken die Zeichen danach eins weiter (`uriel` jetzt ``).
- `build.gradle`: Version 0.51.2.

## Einspielen

Alte JAR (0.51.1) aus `plugins` löschen, `forgotten_ruins-0.51.2.jar` hinein. **Ressourcenpaket geändert** (steckt in der
JAR). Bestehende Welt geht, keine neue Welt nötig.

## Testen

`/fr codex bilder tinte` zeigt alle Tinten-Bildseiten, darunter Satan. Im echten Codex steht das Bild vor der Seite
„Satan“ (Kapitel 7, erst nach dem Sieg über Behemoth zu finden).
