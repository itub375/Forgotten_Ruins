# Forgotten Ruins 0.63.3 – Ophaniel nur durch Spieler verwundbar

Stand 03.12.2026 · Paket 2E

- **Ophaniel nimmt in allen Gestalten (Mensch, Löwe, Engel) nur noch Schaden von Spielern** – direkt, durch Geschosse des Spielers oder seine gezähmten Tiere. Schuss-Engel (Lichtkugeln, Pfeile), Chor, Wellen-Engel, Heuschrecken, Explosionen, Blöcke, Blitze und seine eigenen Angriffe verletzen ihn nicht.
- Gift und Verdorrung wirken weiter (setzen nur Spieler). Wurftränke und Trankwolken der Engel prallen auch an Mensch und Löwe ab; Tränke von Spielern wirken auf Mensch und Löwe wie bisher (die Engelsgestalt ist wie gehabt immun).

*Für Claude:* `BossManager.onDamage` → `fromPlayer()` (DamageSource-Verursacher, Schütze, Besitzer; ohne Verursacher nur POISON/WITHER/MAGIC/KILL/VOID), gilt für jeden Himmels-Kampf. `onSplash`/`onCloud` auch für `OphanielForm`, wenn kein Spieler wirft.
