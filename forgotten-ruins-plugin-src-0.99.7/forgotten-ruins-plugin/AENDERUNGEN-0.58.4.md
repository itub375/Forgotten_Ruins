# Forgotten Ruins 0.58.4 – Schädel-Kinn und Sprungschlag

Stand 24.11.2026 · baut auf 0.58.3 auf (Paket 1K weiter im Test) · gegen Paper 26.3 (Build 193) übersetzt,
**im Spiel noch nicht getestet**. Ressourcenpaket neu laden. Neue Welt wie immer.

## Schädel des Satans: Kinn

- Satans Unterkiefer steht im Boss-Modell knapp 4 Pixel vor dem Gesicht (Unterbiss des Riesen) und endet hinten
  früher als der Schädel. Auf dem Kopf sah das Kinn deshalb aus wie eine herausgezogene Schublade.
- Für den Schädel sitzt der Unterkiefer jetzt **3 Pixel weiter hinten**: Er schließt seitlich bündig an den Schädel
  an, vorn bleibt nur ein leichter Unterbiss. Hauer, Zähne und Größe bleiben gleich.
- Der Kopf wird jetzt aus der Ruhelage des Modells gebacken (Kopf gerade, Kiefer geschlossen), nicht mehr aus der
  Kampfhaltung „bereit“.
- Satan selbst (Boss und Statue) ist unverändert.

## Keule: Sprungschlag

- Beim Rechtsklick springt man ab, **ohne** den Arm zu schwingen. Der **Schlag mit dem Arm kommt erst beim
  Aufkommen**, zusammen mit Krater, Magma-Rissen und Schaden.

## Technik

- `tools/gen_satan_items.py`: `rest_matrices()` (Ruhelage aus `gen_models`/`gen_pack`), `SKULL_SHIFT` (Kiefer
  3 Pixel nach hinten, im Bezugssystem des Kopfs), `bake_group(..., shift=...)`.
- `RewardManager`: `startSlam(p, hand)` merkt sich die Hand (`slamHands`), `slam()` schwingt sie erst beim Aufkommen.

## Bitte prüfen

1. Schädel aufsetzen (und auf einen Rüstungsständer): Sitzt das Kinn jetzt richtig?
2. Keule, Rechtsklick: kein Armschwung beim Absprung, Schlag erst bei der Landung.
