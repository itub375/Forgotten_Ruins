# Forgotten Ruins 0.48.3 – Codex-Bild Ophaniel

- Neues Codex-Bild **Ophaniel** im Tinten-Stil, ohne Hintergrund (wie die Figuren): die drei Augenringe aus dem Spiel
  ineinander gedreht wie ein Kreiselkompass (großer Ring fast frontal, mittlerer senkrecht quer, kleiner waagrecht),
  die Augen kräftig gezeichnet (dunkle Iris, weißer Augapfel), in der Mitte der Lichtkern mit feinen Strahlen,
  die zwischen den Ringen hindurch nach außen laufen.
- Technik: `gen_codex_art.py` → `ophaniel_scene()` (Ringtextur aus `tools/gen_ophaniel.py`, Augen für die Tinte
  kontrastreicher), `ophaniel_rays()`; Kippung der Ringe in `OPHANIEL_RINGS`. Vorschau `docs/ophaniel_tinte.png`.
- Beelzebub bekommt vorerst **kein** Bild (Patrick plant dafür etwas Eigenes). Offen bleiben damit 5 Bilder
  (Beelzebub und die Strukturen).

## Einspielen

Nur das Ressourcenpaket hat sich geändert (steckt in der JAR). Alte JAR aus `plugins` löschen. Keine neue Welt nötig: Seite „Ophaniel“ im Codex öffnen
oder `/fr codex bilder tinte`.
