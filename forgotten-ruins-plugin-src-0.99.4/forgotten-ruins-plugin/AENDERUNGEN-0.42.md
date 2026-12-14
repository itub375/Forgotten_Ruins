# Forgotten Ruins 0.42.0 – Kartenkette im Nether

Stand 01.11.2026 · baut auf 0.41.0 auf. **Ressourcenpaket unverändert** (0.29.0). Eine **neue Welt** ist nicht nötig,
die Karten werden beim ersten Öffnen einer Truhe gewürfelt; Truhen, die schon offen waren, geben keine neue Karte.

Phase 5, Schritt 5b (Roadmap NE7). Damit ist **Phase 5 abgeschlossen**.

## Die Kette im Nether

Im Nether gibt es keine Friedhöfe, die Kette ist deshalb eine Stufe kürzer:

| Fundort | Karte zu | Chance |
|---|---|---|
| Nether-Altar | nächste **Nether-Kirche** | 50 % je Ort (`loot.maps.chain-chance`) |
| Nether-Kirche | nächstes **Nether-Kloster** | 50 % je Ort |
| Behemoth (Belohnungstruhe) | **Höllentor** | immer (seit 0.40) |

Bisher wollte der Nether-Altar eine Karte zum Friedhof erzeugen und fand im Nether keinen, es kam also nie eine Karte.
Die Kirche → Kloster prüfte, ob Klöster **in der Oberwelt** von selbst entstehen; jetzt zählt die Welt der Truhe.

Die Oberwelt bleibt unverändert: Altar → Friedhof → Kirche → Kloster, Michael → Himmelstor.

## Höhe auf der Karte

Eine Karte im Nether zeigt nur Fels und Lava. Jede Karte, die im Nether entsteht, trägt deshalb eine graue Zeile mit
der **Höhe des Ziels**, z. B. „Im Nether, etwa auf Höhe y 74“. Bei einer kopfüber hängenden Kirche ist das die Höhe der
Decke, an der sie hängt. Für noch nicht gebaute Orte kommt die Höhe aus dem Plan der Weltgenerierung.

## Testen

- Im Nether `/fr give map church` bzw. `/fr give map monastery`: Die Karte zeigt mit rotem X auf den nächsten Ort und
  nennt die Höhe.
- Einen Nether-Altar suchen (`/fr nether tp shrine`), Truhe öffnen: in etwa jedem zweiten Altar liegt eine Karte zur
  Kirche. Dasselbe in der Nether-Kirche mit der Karte zum Kloster.
- Zum sicheren Prüfen in `balance.yml` `loot.maps.chain-chance: 1.0` setzen (`/fr set loot.maps.chain-chance 1.0`).

## Technik

- `RuinLoot`: Altartruhe im Nether → Ziel `CHURCH` statt `GRAVEYARD`; Kirche → Kloster über
  `SiteLocator.natural(world, MONASTERY)`; `explorerMap` setzt im Nether eine Lore-Zeile mit `hit.y()`.
- Gegen die Paper-API 26.3 (Build 227) aus deinem Gradle-Cache mit Java 25 übersetzt, ohne Fehler. Jar mit denselben
  Dateien wie 0.41.0 geprüft.

## Ausblick: Phase 6 (Codex)

Entscheidungen vom 01.11.2026 stehen in `ROADMAP-Vision.md` (Phase 6 und Nr. 42). Nächster Schritt: **6.1 Buch**.
