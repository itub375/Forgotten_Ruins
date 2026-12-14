# Forgotten Ruins 0.52.1 – Testausrüstung

Baut auf 0.52.0 auf (Paket 1E). Nur ein neuer Befehl, sonst unverändert; Ressourcenpaket gleich. Kompiliert gegen
Paper 26.3 (Build 252), im Spiel noch nicht getestet. Bestehende Welt aus 0.52.0 geht.

## Neuer Befehl `/fr give equipment`

Gibt dem ausführenden Spieler eine volle Testausrüstung (was nicht ins Inventar passt, fällt auf den Boden):

| Teil | Verzauberungen |
|---|---|
| Netheritehelm | Schutz IV, Haltbarkeit III, Reparatur, Atmung III, Wasseraffinität |
| Netheritebrustpanzer | Schutz IV, Haltbarkeit III, Reparatur |
| Netheritehose | Schutz IV, Haltbarkeit III, Reparatur, Huschen III |
| Netheritestiefel | Schutz IV, Haltbarkeit III, Reparatur, Federfall IV, Wasserläufer III, Seelenläufer III |
| Netheriteschwert | Schärfe V, Haltbarkeit III, Reparatur, Verbrennung II, Plünderung III, Schwungkraft III |
| Schild | Haltbarkeit III, Reparatur, **Schutz Gabriels** |
| Bogen | Stärke V, Schlag II, Flamme, Unendlichkeit, Haltbarkeit III, **Beelzebubs Fliegen** |
| 1 Pfeil | für Unendlichkeit |

Bewusst weggelassen:
- **Reparatur am Bogen**, weil sie sich mit Unendlichkeit nicht verträgt.
- **Dornen**, weil sie die Rüstung abnutzen.
- **Rückstoß** am Schwert, weil er Gegner wegstößt.
- **Frostläufer**, weil er sich mit Wasserläufer nicht verträgt.
- Die eigenen Schwert-Verzauberungen **Blutsauger** und **Dämonenschlächter**. Sie schließen sich gegenseitig aus, und
  du hast nur die Vanilla-Bestwerte angefragt.

Fehlt das Datapack, gibt es die Ausrüstung trotzdem, aber ohne die beiden eigenen Verzauberungen, und eine Warnung
erscheint im Chat.

## Einspielen

Alte JAR (0.52.0) in `D:\MC-test\plugins` löschen, 0.52.1 liegt schon dort.
