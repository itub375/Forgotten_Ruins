# Forgotten Ruins 0.44.1 – Boss-Seiten für alle

## Änderung

Die Codex-Seiten zu **Ophaniels** Belohnungen (Auge, Ring, Schwingen, Statue) und **Beelzebubs** Belohnungen
(Schädel, Herz, Schwert, Statue) liegen **nicht mehr als Items in der Boss-Truhe**. Jeder Spieler bekommt sie
direkt in seinen Codex:

- mit dem Sieg-Erfolg **„Feind Gottes“** bzw. **„Gottes bester Krieger“**, also sofort beim Sieg, wenn man in
  Reichweite der Bossleiste ist, oder
- beim **Betreten der Arena**, nachdem der Boss besiegt ist (auch Spieler, die beim Kampf nicht dabei waren).

Eingetragen werden alle 4 Seiten auf einmal, mit einer Meldung „4 neue Seiten im Codex“, Klang und Funken. Die
Fortschritte je Seite (z. B. „Auge des Ophanim“) kommen wie beim Rechtsklick. Wer noch keinen Codex hat, bekommt
ihn dabei.

Damit kann jeder Spieler den **vollständigen Codex** erreichen.

Unverändert: Michaels und Behemoths Truhen enthalten weiter die Seite zum Schwert bzw. zur Axt (es gibt mehrere
Klöster). Die Seiten „Ophaniel“ und „Beelzebub“ selbst liegen weiter nach dem Sieg über Michael bzw. Behemoth in
den Truhen der Orte.

## Testen

1. Ophaniel besiegen: Meldung „4 neue Seiten im Codex“, Truhe ohne Seiten.
2. Zweiter Spieler, der nicht dabei war: Himmel betreten, in die Arena gehen → bekommt die 4 Seiten.
3. Gleiches für Beelzebub in der Hölle.

## Technik

- `CodexManager.addGate(player, gate)`: trägt alle Seiten einer Fundregel ein.
- `CodexTasks.bossPages(player)`: jede Sekunde im Takt und direkt in `onBossWin`; prüft Erfolg oder
  `BossManager.isDefeated` + `CathedralManager.inArena`.
- `RewardManager.setExtra` wird nicht mehr verdrahtet (Methode bleibt).
- Neuer Text `message.forgotten_ruins.codex.pages_added` (de, en) über `tools/gen_codex.py`.
- Nur auf Syntax geprüft; die Paper-API war in dieser Sitzung wieder nicht erreichbar.
