# Forgotten Ruins 0.99.7 – Netherit und Bekehrung in der balance.yml

Stand 23.12.2026 · baut auf 0.99.6 auf · Ressourcenpaket unverändert · balance.yml Stand 26 (fehlende Werte werden ergänzt, eigene bleiben).
Auf dem Testserver in der Arbeitsumgebung geprüft (Beute im Kloster, Buchstand mit 0 % und 100 %).

| Pfad | Standard | Bedeutung |
|---|---|---|
| `loot.places.<ort>.netherite-ingot-chance` | Kloster, Festung 0.20, sonst 0 | Netheritbarren je Truhe |
| `loot.places.<ort>.netherite-upgrade-chance` | Kloster, Festung 0.20, sonst 0 | Netherit-Upgrade-Vorlage je Truhe |
| `anhaenger.lectern-chance` | 0.075 | Dorfbewohner nimmt ein Lesepult (gab es schon in 0.99.6) |
| `anhaenger.stand-chance` | 1.0 | arbeitsloser Dorfbewohner an einem gebauten Engels-/Teufelsstand |

`<ort>`: shrine, graveyard, church, monastery, fortress. In Kirche, Kloster und Festung gilt die Chance nur für gute Truhen (Katakomben,
Labyrinth, Schatztruhe). Am Buchstand wird einmal je Dorfbewohner und gesetztem Stand gewürfelt.

## Einspielen

`FR-einspielen.bat` starten (beendet den Server, tauscht die JAR, spielt die balance.yml aus FR99.7 ein, archiviert die Welt, startet neu).

*Für Claude:* Netherit-Pools aus den Beutetabellen entfernt, jetzt `RuinLoot.netherite()`. `BookStands.keyRefused` am Dorfbewohner.
