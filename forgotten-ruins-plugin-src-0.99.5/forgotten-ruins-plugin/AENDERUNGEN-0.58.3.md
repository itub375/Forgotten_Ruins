# Forgotten Ruins 0.58.3 – Statue des Satans: neue Posen

Stand 24.11.2026 · baut auf 0.58.2 auf (Paket 1K weiter im Test) · gegen Paper 26.3 (Build 193) übersetzt,
**im Spiel noch nicht getestet**. Das Ressourcenpaket ist unverändert. Neue Welt wie immer.

## Vier Posen (Rechtsklick wechselt der Reihe nach)

Vorher wechselte die Statue durch Boss-Haltungen vom Thron (sitzen, greifen, TNT anschauen, werfen), die zu einer
stehenden Statue nicht passten. Jetzt (Vorschau abgenommen am 24.11.):

1. **Default:** die Grundhaltung aus dem Kampf, Keule in der Rechten, Kopf vorn am Boden.
2. **Schrei:** Keule senkrecht in den Himmel gestreckt, Flügel weit aufgespannt, Maul ganz offen, Blick nach oben,
   die Linke offen zur Seite. **Augen und Pentagramm leuchten** (Fassung der Beschwörung, voll beleuchtet).
3. **Stampfen:** steht aufrecht, reißt das rechte Knie hoch und schaut direkt vor sich nach unten. Keule hinten rechts
   am Boden, linker Arm hängt locker.
4. **Flug:** schwebt gut einen Block über dem Boden (bei Größe 1), Flügel aufgespannt wie im Gleitflug, Keule und
   Beine hängen leicht angewinkelt, Blick nach unten. **Lavarisse am ganzen Körper** wie bei der Lava-Heilung
   (Fassung der Heilung, voll beleuchtet).

Die Flügel werden in Schrei und Flug Knochen für Knochen aufgespannt: Arm schräg nach oben außen, die vier Finger
fächerförmig von waagrecht bis fast senkrecht nach unten. Die Spannweite ist dadurch groß (bei Größe 1 gut
12 Blöcke); die Größe der Statue steht wie bisher unter `items.rewards.statue-scale.satan`.

Bereits aufgestellte Statuen behalten ihre Nummer; wer vorher auf Haltung 5 stand, landet bei der Grundhaltung.

## Technik

- `tools/gen_pack.py`: neue Satan-Haltungen 28 `statue_schrei`, 29 `statue_flug`, 30 `statue_stampf`, neue Hilfe
  `spread_wings` (jeder Flügelknochen absolut ausgerichtet; Werte `_WING_SCHREI`, `_WING_FLUG`). Die 28 alten
  Haltungen sind unverändert. `statues.json` enthält damit 31 Haltungen.
- `SatanFigure.POSE_NAMES` um die drei Namen ergänzt.
- `BossStatues`: Posen über Namen (`BZ_POSE_NAMES`), Fassung je Pose (`BZ_FINISH`: Schrei HEAVEN, Flug HELL), beim
  Wechsel tauscht jedes Teil sein Item-Modell und leuchtet voll in den glühenden Posen.
- Vorschau: `tools/vorschau_satan/posen.py satan_statue_posen.png`.

## Bitte prüfen

1. Statue des Satans aufstellen und viermal rechtsklicken: Default, Schrei, Stampfen, Flug.
2. Schrei: leuchten Augen und Pentagramm (auch nachts)? Flug: sind die Lavarisse zu sehen?
3. Passen die Flügel, und stört die Spannweite in Räumen?
