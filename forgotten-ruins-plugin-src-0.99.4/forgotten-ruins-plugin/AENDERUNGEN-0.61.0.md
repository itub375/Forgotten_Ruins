# Forgotten Ruins 0.61.0 – Operation „Angelsrevolution“, Paket 2C: Items

Stand 02.12.2026 · baut auf 0.60.2 auf · Paket 2C der Roadmap „Operationen“ (AR6, AR7). Kompiliert gegen
Paper 26.3, **im Spiel noch nicht getestet**. **Ressourcenpaket unverändert** (gleiche Prüfsumme), Spieler laden nichts neu.

## AR6 · Ring des Ophaniel lenkt nur noch zu 50 % ab

- Jedes Geschoss, das auf den Träger zufliegt, wird **einmal ausgewürfelt**: mit 50 % abgelenkt, sonst fliegt es
  normal weiter und trifft. Wer daneben steht, sieht es am Funkenregen und Glockenklang: nur bei Ablenkung.
- Gilt für Pfeile und andere Vanilla-Geschosse genauso wie für Lichtbälle der Statuen und Diener und für Lavabrocken.
- Geschosse der Bosse lenkt der Ring weiterhin nicht ab (wie bisher).
- Einstellbar: `items.rewards.ring.deflect-chance` (0.5) in der `balance.yml`. 1.0 = wie bisher, 0 = nie.

## AR7 · Codex nachbauen

**Rezept (Werkbank, eine Reihe):** Engelsstatue · Buch · Teufelsstatue

- **Engelsstatue / Teufelsstatue** = eine Trophäe einer Engel- bzw. Teufelsfigur, egal welche, auch verwahrlost.
  Gespiegelt (Teufel links, Engel rechts) geht auch, wie bei Vanilla-Rezepten.
- **Buch** = normales Buch.
- Die Reihe darf oben, in der Mitte oder unten liegen. Sonst darf nichts im Raster liegen.
- Im Ergebnisfeld steht eine Vorschau des Codex. Beim Herausnehmen werden die drei Zutaten verbraucht (je eine, auch
  mit Shift-Klick nur ein Buch), die Werkbank schließt sich und der neue Codex kommt ins Inventar.

**Was passiert:**
- Das **alte Buch zerfällt**, egal wo es liegt (Inventar, Truhe, Boden, Endertruhe), sobald es auftaucht.
- Das **neue Buch ist leer**: alle Seiten sind weg, auch die Seiten-Erfolge im Reiter „Codex“ (Thema, Kapitel,
  vollständig). Findet man die Seiten wieder, gibt es die Erfolge erneut.
- **Erledigte Aufgaben bleiben** samt Erfolgen im Reiter „Forgotten Ruins“ und den Fundmerkern.
- Hatte der Spieler noch gar keinen Codex, bekommt er einfach einen.

## Testen

1. **Ring:** Ring in die zweite Hand und von Skeletten oder einer Statue mit Lichtbällen beschießen lassen.
   Etwa jedes zweite Geschoss sollte abprallen.
2. **Codex:** `/fr codex add <du> kapitel1` (ein paar Seiten), dann je eine Engel- und eine Teufelstrophäe und ein Buch
   in eine Reihe der Werkbank legen, Codex herausnehmen. Das alte Buch zerfällt, das neue ist leer,
   `/fr codex tasks <du>` zeigt die Aufgaben unverändert.
3. Gegenprobe: zwei Engelstrophäen + Buch oder Codex-Seiten statt Buch ergeben nichts.

## Technik

- `reward/RewardRing`: Würfeln einmal je Geschoss (`deflected` merkt sich auch Fehlwürfe). Bei den eigenen Geschossen
  gibt `deflectCustom` bei Fehlwurf die unveränderte Geschwindigkeit zurück, damit der Aufrufer nicht jeden Tick neu
  fragt. Wert `RewardConfig.ringDeflectChance`.
- `codex/CodexRecipe` (neu): geformtes Rezept `forgotten_ruins:codex_rebuild` (Papier · Buch · Papier), die echte
  Prüfung in `PrepareItemCraftEvent` (HIGHEST, nach dem Item-Schutz in `ItemListener`). `CraftItemEvent` wird
  abgebrochen, Zutaten von Hand verbraucht, dann `CodexManager.rebuild()` (= `reset()`, neue Kennung, Seiten weg).
