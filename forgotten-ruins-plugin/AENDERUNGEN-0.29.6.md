# Forgotten Ruins 0.29.6 – Wellen im Bosskampf

Stand 28.10.2026 · baut auf 0.29.5 auf. **Ressourcenpaket unverändert** (0.27.0). `balance.yml` wird auf Stand 8 gehoben (nur Werte, die noch auf dem alten Standard stehen).

## Was sich ändert

- **Welle 1: 6 Diener, von jeder Art einer** (v0–v5). **Welle 2: 12 Diener, von jeder Art zwei.** Gilt für Ophaniel (Engel) und Beelzebub (Teufel). Die Größe hängt nicht mehr von der Spielerzahl ab (`per-extra-player: 0`; stellt man es höher, kommen weitere Diener dazu, die Arten bleiben gleichmäßig gemischt).
- **Aufstellung in zwei Reihen** links und rechts entlang der Haupthalle des Chors, 6 Blöcke neben der Mittellinie (zwischen dem Bodenband und dem Chorgestühl), von vorn an der Apsis (z −52) bis zur Vierung (z −28), gleichmäßig verteilt:
  - Welle 1: je Seite 3 Diener, gut 12 Blöcke Abstand.
  - Welle 2: je Seite 6 Diener, knapp 5 Blöcke Abstand.
  - Die Arten sind zufällig auf die Plätze verteilt, alle blicken zur Mitte der Halle.
  - Ist ein Platz verstellt, nimmt der Diener den nächsten freien Block daneben.

## Werte (`balance.yml`)

| Pfad | neu |
|---|---|
| `bosses.wave-1.base` / `per-extra-player` | 6 / 0 (vorher 3 / 1) |
| `bosses.wave-2.base` / `per-extra-player` | 12 / 0 (vorher 6 / 2) |
| `bosses.wave-lines.x` / `z-from` / `z-to` | 6 / −52 / −28 |

## Geprüft

- Gegen die echte Paper-API übersetzt. Plätze gegen den Bauplan der Kathedrale geprüft (frei von Chorgestühl und Pfeilern).
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. `/fr test boss ophaniel`, dann `/fr boss wave` → 6 Engel, je einer jeder Art, in zwei Reihen links und rechts im Chor.
2. Welle besiegen, Boss auf 1/3 bringen (oder `/fr boss wave` erneut) → 12 Engel, je zwei, in denselben Reihen enger gestellt.
3. Dasselbe in der Hölle mit `/fr test boss beelzebub`.
4. Passen die Reihen zu deinen roten Linien (Abstand zur Mitte, Anfang und Ende)? Sonst `bosses.wave-lines` anpassen.
