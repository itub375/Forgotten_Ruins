# Forgotten Ruins 0.92.0 – Symbole ohne schwarze Linien · Sockel mit Blocktextur

Stand 10.12.2026 · baut auf 0.91.0 auf · **nur das Ressourcenpaket ist neu**, Java-Code und `balance.yml` unverändert.

## 1. Symbole: auch innere schwarze Linien weg

In 0.91 war nur der äußere Rand umgefärbt, innere Linien und Ecken (z. B. Codex-Ecken, Linien zwischen Flügeln und
Körper der Engel, Konturen der Teufel) blieben schwarz. Jetzt wird **jeder** Pixel in der Umrissfarbe umgefärbt:

- Randpixel: Farbe der direkten Nachbarn, etwas dunkler (×0,78)
- innere Linien: Farbe der Nachbarn, deutlich dunkler (×0,62), also eine Schattierung in der Farbe des Symbols
- dünne Teile, die nur aus Umriss bestanden (Arme, Hörner, Stiele), bekommen die Farbe des angrenzenden Körpers

Vorher/Nachher: `docs/symbole_ohne_umriss.png`. Der Satanisten-Codex bleibt schwarz, weil sein Einband schwarz ist.

## 2. + 3. Sockel: keine orangen Flecken, keine gestreckte Textur

- **Gleichmäßige Texelgröße wie bei normalen Blöcken:** Bisher wurde je Fläche immer dieselbe 16 × 16-Kachel
  aufgezogen, egal wie groß die Fläche war: große Platten wirkten grob, schmale Bänder gestaucht. Jetzt richtet sich die
  Textur nach Lage und Größe der Fläche: 16 Texel je Block (bei den Boss-Sockeln auf ihre Größe 1,6 bzw. 1,8
  abgestimmt), Nachbarflächen laufen nahtlos weiter.
- **Keine Glutadern mehr:** Die zufälligen Adern wurden auf großen Flächen zu orangen Flecken. Höllenstein ist jetzt wie
  Schwarzstein mit hellen Körnern, Himmelsstein Marmor mit feinen Adern. Orange bzw. Gold bleibt nur bei den
  Zierbändern und Ecksäulen.
- gilt auch für die 14 Tor-Sockel (Michael, Behemoth und alle Figuren)

Vorschau: `docs/boss_sockel_vorschau.png`, `docs/tor_sockel_vorschau.png`.

Hinweis: Die Boss-Sockel sind auf die Standardgröße (`statue-sockel` 1,6 / 1,8) abgestimmt. Änderst du die Größe stark,
werden die Texel entsprechend größer oder kleiner.

---

*Für Claude:* `strip_icon_outline.py`: alle Pixel in Umrissfarbe (`is_ink`), Farbe = Mittel der Nachbarn (8er) sonst
Auffüllen von innen, Faktor `SHADE` (Rand) bzw. `LINE` (innen). Basis sind die Original-Symbole (aus dem 0.85-Paket
wiederhergestellt, `eye.png` aus 0.89 behalten). `gen_sockel.py`: `TILE` 48 je Bereich, `face_uv()` (Koordinaten + 3,
× Anzeigegröße), `BOSS_SCALE`; `vorschau_modelle.py` kann nicht-quadratische Texturen.
