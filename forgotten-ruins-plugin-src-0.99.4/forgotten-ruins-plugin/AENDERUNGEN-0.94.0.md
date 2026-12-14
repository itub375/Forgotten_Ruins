# Forgotten Ruins 0.94.0 – Mini-Boss-Augen · Ophaniel-Statue einsammeln · /fr give all

Stand 10.12.2026 · baut auf 0.93.0 auf · **nur Java-Code**, Ressourcenpaket und `balance.yml` unverändert.

## 1. Trophäen von Michael und Behemoth: Augen leuchten auch

Die Statuen der Mini-Bosse hatten kein Augenmodell. Jetzt bekommen sie Michaels bzw. Behemoths Augen in passender
Haltung (alle 4 Posen), und die leuchten wie bei den anderen Trophäen im Dunkeln.

## 2. Fehler behoben: Ophaniel-Statue blieb beim Einsammeln stehen

Seit dem Sockel (0.91) hängen Ophaniels Ringe höher, außerhalb des Suchradius von 4 Blöcken. Beim Einsammeln
verschwand deshalb nur der Sockel, Ringe und Lichtkern blieben stehen und drehten sich nicht mehr. Jetzt richtet sich
der Suchradius nach der Höhe der Statue, und die gemerkten Ringe werden zusätzlich direkt entfernt.

Schon stehengebliebene Ringe aus 0.91–0.93 verschwinden in einer neuen Welt von selbst (bzw. beim nächsten Laden als
verwaiste Teile).

## 3. Neuer Befehl `/fr give all`

Gibt alle Items außer den Codex-Seiten:

- **weiße Shulkerkiste „Trophäen“:** alle Engel und Teufel (v0–v5), je frisch und verwahrlost, dazu Michael und
  Behemoth (26 Stück)
- **rote Shulkerkiste „Items und Belohnungen“:** Zerfallstrank, Stumpfes Schwert des Engels, Teufelsaxt, Glocke, alle
  Boss-Belohnungen (Statuen, Schwingen, Auge, Ring, Keule, Herz), Netherithelm mit Schädel-Skin, Bücher „Gabriels
  Schutz“ und „Beelzebubs Fliegen“, beide Codex-Einbände und beide Buchstände (18 Stück)
- **Codex** direkt ins Inventar

Hinweise: Die Boss-Belohnungen werden neu ausgegeben, ältere Exemplare zerfallen (wie bei `/fr give reward`). Der
Schädel kommt nur als Helm mit Skin, weil es ihn nur einmal gibt. Ein neuer Codex ersetzt den alten, die gesammelten
Seiten bleiben erhalten. Karten sind nicht dabei, weil sie auf einen echten Ort in der Nähe zeigen (`/fr give map …`).

---

*Für Claude:* `StatueModels`: `michaelStatue`/`behemothStatue` mit `eyesModel` und Augenhaltungen aus
`eyeLivingPoses` (gleiche Indizes wie die Körperhaltungen). `BossStatues.parts()` Radius `max(4, Höhe + 2)`,
`remove()` entfernt zusätzlich `ophaniels`-Einträge und `collectOphaniel()`. `FrCommand.giveAll()` + `putShulker()`.
