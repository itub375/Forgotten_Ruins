# Forgotten Ruins 0.29.5 – Raphael und Gabriel

Stand 28.10.2026 · Nachbesserung zu 0.29.4. **Ressourcenpaket unverändert** (0.27.0). `balance.yml` wird auf Stand 7 gehoben (nur Werte, die noch auf dem alten Standard stehen).

## Was sich ändert

1. **Raphael (V3) schwebt langsam hin und her.** Er bleibt in 5 Blöcken Höhe, sucht sich aber alle 2,5–5 s ein neues Ziel 2–5 Blöcke weiter und gleitet langsam dorthin (0,06 Blöcke je Tick). Die Ziele liegen im Wunschabstand zum Spieler (8–15 Blöcke) und so, dass er ihn sieht. Ist er zu nah oder zu weit weg, driftet er in die passende Richtung. Der Teleport (10 s Abklingzeit) bleibt für den Notfall.
2. **Raphaels Schild geht an den Engel, der zuletzt Schaden genommen hat** (in Reichweite und Sicht, noch ohne Schild). Hat noch keiner Schaden genommen, an den, der am nächsten am Spieler ist.
3. **Gabriels Heil-Lied (V4) erreicht alle Engel im Kampf.** Es heilte schon bisher alle verletzten Engel gleichzeitig, aber nur im Umkreis von 10 Blöcken. Jetzt **24 Blöcke**, das deckt die Arena praktisch ganz ab. Jeder Puls heilt jeden verletzten Engel darin (Herzen über jedem). Das Schadens-Lied bleibt bei 10 Blöcken.

## Werte (`balance.yml`)

| Pfad | neu |
|---|---|
| `servants.angel.teleport.drift-speed` / `drift-min` / `drift-range` | 0.06 / 2 / 3 |
| `servants.angel.heal-song.radius` | 24 (vorher 10) |

## Geprüft

- Gegen die echte Paper-API übersetzt.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. `/fr summon diener engel 3` → Raphael gleitet in der Luft langsam hin und her, bleibt auf Abstand.
2. `/fr diener wave engel 6`, einen Engel schlagen → kurz darauf bekommt genau der den Schild (sofern Raphael bereit ist).
3. Mehrere Engel verletzen (auch weiter auseinander) → beim Heil-Lied bekommen alle gleichzeitig Herzen.
