# Forgotten Ruins 0.74.0 – TP7: eigene Sockel-Blöcke an den Toren

Stand 06.12.2026 · baut auf 0.73.0 auf · **Ressourcenpaket geändert** (neu: `sockel/…`), Spieler laden es einmal neu.
**Neue Welt empfohlen** (alte Tore rüsten sich zwar selbst um, behalten aber ihre Namensschilder). Gebaut und gegen die
Paper-API übersetzt; **im Spiel noch nicht getestet**. TP2 (0.73.0) von Patrick abgenommen.

Design abgenommen (06.12.: „passt“), Vorlage: Büste auf Gartensockel.

## Was neu ist

Der oberste Sockelblock der 7 Podeste an **Himmelstor und Höllentor** ist jetzt ein eigener **Büsten-Sockel**
(1 Block hoch; Fuß, Stufenring und Säule darunter bleiben):

- Fußplatte, Zierband, Schaft mit **vertieftem Feld** zwischen Pfeilerkanten, Kapitell, Deckplatte.
- **Name der Figur eingemeißelt** im Feld auf der Seite zur Mitte. Die Namensschilder entfallen.
- **Himmel:** weißer Marmor mit feinen Adern, Zierbänder und Schrift in **Gold**.
- **Hölle:** schwarz-grauer Stein mit **Glutadern**, Zierbänder und Schrift in **Glut-Orange**.
- **Michael und Behemoth:** breiterer, prachtvollerer Sockel (ragt etwas über den Block), vier Ecksäulen in Gold
  bzw. Glut, zusätzliches Zierband.
- **Statue aufgestellt:** Gold bzw. Glut werden heller, der Sockel leuchtet voll, dazu Partikel (Himmel Lichtfunken
  und Goldstaub, Hölle Flammen und Lavatropfen). Bei offenem Tor leuchten alle. Bei einem Reset (Niederlage gegen den
  Boss mit alter Einstellung) erlöschen sie wieder.

Technisch: der echte Block ist eine **Barriere** (fest, anklickbar, unsichtbar), sichtbar ist ein Item-Display. Fehlende
oder falsche Displays werden alle 2 s nachgesetzt (beim Laden des Chunks also automatisch).

**Hinweis:** Die Namen sind fest ins Bild gemalt. Wer in der `balance.yml` unter `names` einen Namen ändert, sieht auf
dem Sockel weiter den Standardnamen.

## Testen

`/fr gate` bzw. die bisherigen Tor-Befehle wie gewohnt; die Sockel erscheinen, sobald das Tor gebaut und geladen ist.
Bitte besonders prüfen: **zeigt der Name zur Mitte** (zur Blickrichtung der Statue)? Falls er nach außen zeigt, ist es
ein Dreher um 180° (eine Zeile in `GateSockets`).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.73.0) bitte selbst löschen.

## Stand der Roadmap (06.12.)

- TP2 abgenommen · **TP7: diese Version, Test offen**.
- Offen: TP1 Anhänger, TP5 Biome, TP6 Flüche, TP8 + TP12 Satan (später zusammen); TP3/TP4 Patrick.

---

*Für Claude:* Modelle/Texturen: **`tools/sockel/gen_sockel.py`** (Geometrie `geometry(big)`, Körpertextur mit 6
Bereichen à 16 px, Namensfeld als eigene Platte vorn (+z) mit Textur `sockel/name/<art>_<Sockel>[_lit]`, 128 px),
Vorschau `tools/sockel/vorschau_modelle.py` → `docs/tp7_sockel_vorschau.png`. Java: `gate/GateSockets` (sync/place,
PDC `forgotten_ruins:gate_socket` = Modell-ID, Drehung π um y gegen den Item-Flip), `GateBuilder.pedestal()` = BARRIER,
Namensschilder nicht mehr gesetzt (`nameSign` ungenutzt), `GateManager.updateBowls` ruft `GateSockets.sync`,
`onPedestalClick` setzt die leuchtende Fassung plus Partikel.
