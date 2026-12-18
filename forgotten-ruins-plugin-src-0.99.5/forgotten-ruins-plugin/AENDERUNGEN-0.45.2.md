# Forgotten Ruins 0.45.2 – Tinte mit Hintergrund, weichere Wandgemälde

Patrick hat sich für den Stil **Tinte** entschieden.

## Codex-Bilder (Tinte)

- Die Federzeichnungen haben jetzt einen **Hintergrund**, ebenfalls in Tinte und mit doppeltem Rahmen:
  - **Michael**: Klosterhalle mit Arkadenbogen auf zwei Säulen, Quadermauerwerk, zwei Lanzettfenster mit Lichtstrahlen,
    Fliesenboden in Perspektive
  - **Behemoth**: Netherhöhle mit zackiger Felsdecke und Tropfsteinen, Basaltsäulen links und rechts,
    Feuerzungen am Horizont, Lava und Glutfunken in roter Tinte
- Um die Figur bleibt ein schmaler freier Rand, damit sie sich vom Hintergrund abhebt.
- Das Papier scheint weiterhin durch, es liegt keine Fläche auf der Seite.
- In `balance.yml` bleibt `codex.images.style: tinte` die Vorgabe.

## Wandgemälde

- Leichte **Unschärfe** (Gauß, 0,55 Bildpixel) für einen weicheren, eher Minecraft-typischen Look; der Rahmen bleibt scharf.
- Stärke einstellbar in `tools/codex_art/gen_paintings.py` (`BLUR`, 0 = aus), danach `python tools/codex_art/build.py --test`.

## Einspielen

Nur das Ressourcenpaket hat sich geändert, kein Java-Code. Neues Paket einspielen genügt.
