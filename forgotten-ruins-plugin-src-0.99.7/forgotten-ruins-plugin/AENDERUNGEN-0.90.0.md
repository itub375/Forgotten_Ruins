# Forgotten Ruins 0.90.0 – Keule + Herz des Satans · kürzere Sprungschlag-Risse

Stand 09.12.2026 · baut auf 0.89.0 auf · **nur Java-Code und `balance.yml`**, Ressourcenpaket unverändert.

## Keule und Herz zusammen

Wie bei Auge und Ring: **Keule des Satans in der Haupthand** und **Herz des Satans in der zweiten Hand** (beide echt):

- **Keule +50 % Schaden**: normaler Schlag, Magma-Riss (Linksklick) und Sprungschlag (Rechtsklick).
  Beispiel: Schlag 9 → 13,5, Sprungschlag 8 → 12, Riss 3 → 4,5.
- **Herz: 25 % weniger Erfahrungslevel** zum Einschüchtern (gerundet). Beispiele aus der Level-Tabelle:
  Creeper 5 → 4, Zombie 10 → 8, Skelett 20 → 15, Hexe 25 → 19, Ghast 30 → 23, Eisengolem 50 → 38,
  Witherskelett 100 → 75, Warden 150 → 113.

Werte (`balance.yml`, `items.rewards.club-and-heart`): `club-damage-factor: 1.5`, `heart-level-factor: 0.75`.

Hinweis: Das Herz wirkt allein weiterhin in jeder Hand. Als Paar zählt nur Keule in der Haupthand + Herz in der
zweiten Hand.

## Sprungschlag: kürzere Magma-Risse

Die fünf Risse des Sprungschlags reichen nur noch **5 statt 8 Blöcke** weit (`items.rewards.sword.slam.length`).
Krater, Schlagradius und Schaden bleiben gleich. Der lange Riss des Hauptangriffs (14 Blöcke) bleibt unverändert.

## Bitte prüfen

1. Keule + Herz halten: spürbar mehr Schaden (Zombie stirbt schneller), auch beim Sprungschlag?
2. Mit Level 15 und dem Paar: fliehen Skelette (vorher erst ab 20)?
3. Sprungschlag: passen die kürzeren Risse? Sonst `slam.length` anpassen, `/fr reload`.

---

*Für Claude:* `RewardManager.satanPair(p)` (Keule `SWORD` Haupthand + `HEART` zweite Hand, echt), `clubFactor(p)`
in `slam()`, `clubCrackOpened()`; Nahkampf über `onClubPairHit` (HIGH, `ENTITY_ATTACK`), `pairDamageDone` verhindert
doppeltes Verstärken beim Sprungschlag (PLAYER_ATTACK-Quelle). `scaredByHeart` rechnet das Level mit
`pairHeartLevelFactor`. Standard `slam.length` jetzt 5.
