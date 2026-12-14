# Forgotten Ruins 0.63.4 – Löwenblitz klingt mächtiger

Stand 03.12.2026 · Paket 2E

- **Blitz-Klänge neu und lauter:** statt eines kleinen Lichtbogens jetzt **harter Knall mit Donnerrollen und tiefem Grollen** (`zap`), ein **schweres, tiefes Hochspannungsdröhnen** am Maul (`brummen`) und ein **heftiger Stromschlag** beim Getroffenen (`schlag`). Alle Dateien voll ausgesteuert (lauter).
- Beim Speien zusätzlich alle Sekunde ein Blitzeinschlag- und leiser Donner-Klang aus Minecraft; Einschläge seltener (alle 8 Ticks), damit sie nicht zu Matsch verschwimmen; Klänge reichen weiter.

*Für Claude:* Klänge synthetisch in `tools/static/.../sounds/boss/zap1-4`, `brummen1-2`, `schlag1-3` (Sättigung über tanh); Abspielen in `OphanielForm.tickBolt`/`zap`.
