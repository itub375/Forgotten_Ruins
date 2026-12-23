# Forgotten Ruins 0.58.0 – Operation „SATANs Hell“, Paket 1K: Items

Stand 24.11.2026 · baut auf 0.57.0 auf · gegen Paper 26.3 (Build 193) übersetzt, **im Spiel noch nicht getestet**.
Neue Welt wie immer. Das Ressourcenpaket hat nur eine geänderte Zeile Text (Beschreibung des Herzens).

## SH30 · Statue des Satans: Feinde anlocken, Friedliche verscheuchen

Die aufgestellte Statue erschreckt nicht mehr alle Mobs gleich, sondern unterscheidet:

- **Feindliche Mobs** (Zombies, Skelette, Creeper, Spinnen, Piglins, Endermen, Ghasts …) aus **24 Blöcken** laufen
  zur Statue und **bleiben vor ihr stehen**, schauen sie an und **ignorieren Spieler** (und alle anderen Ziele).
  Ihre Angriffe, Pfeile und Feuerbälle verpuffen, Creeper zünden nicht. Wer sie schlägt, bekommt keine Gegenwehr.
- Jeder Mob hat einen festen Platz **vor** der Statue (in ihrer Blickrichtung, bis 70° zu beiden Seiten, ab 3 Blöcken
  Abstand in bis zu drei Reihen), damit sie sich nicht alle auf einen Punkt drängen.
- **Friedliche Mobs** (Tiere, Dorfbewohner, Eisen- und Schneegolems) rennen wie bisher aus dem Umkreis von
  **12 Blöcken** hinaus. Der Rauchring am Boden zeigt diesen Umkreis.
- **Jagende Engel- und Teufelsstatuen** werden weiterhin aus den 12 Blöcken vertrieben (Entscheidung 24.11.).
- Wie bisher unberührt: Bosse, Warden, Wesen des Plugins (Diener, Statuen), gezähmte und angeleinte Tiere, Reittiere.

Werte: `items.rewards.satan-statue.flee-radius` (12), `.lure-radius` (24), `.stand-distance` (3).

## SH31 · Teufelstrophäen erweitern den Effekt

Steht eine **aufgestellte Teufelstrophäe** (jede Teufelsfigur, auch Behemoth) im Umkreis von 12 Blöcken um die
Statue des Satans, wirkt der Effekt auch in **6 Blöcken um die Trophäe**:

- Friedliche Mobs und jagende Statuen fliehen auch aus diesem Umkreis.
- Feindliche Mobs in diesem Umkreis werden ebenfalls zur Statue gelockt.
- Ein kleiner Rauchring zeigt den Umkreis der Trophäe.

Die festen Statuen im Portalrahmen zählen nicht. Die Trophäen werden jede Sekunde neu gesucht (eine neu aufgestellte
wirkt also nach höchstens 1 Sekunde).

Wert: `items.rewards.satan-statue.trophy-radius` (6).

## SH32 · Herz des Satans nach Level

Das Herz wirkt nur noch auf Mobs, für die dein **aktuelles XP-Level** reicht. Nur diese fliehen vor dir und greifen
dich nicht an, alle anderen verhalten sich normal.

| Level | Mobs |
|---|---|
| 0 | Dorfbewohner, Händler, alle friedlichen Tiere |
| 1 | Spinnen, Höhlenspinnen, Silberfischchen, Endermilben |
| 3 | Schleime, Magmawürfel |
| 5 | Creeper |
| 10 | Zombies (auch Wüsten-, Dorf-, Ertrunkene und zombifizierte Piglins) |
| 15 | Piglins, Hoglins, Zoglins |
| 20 | Skelette (auch Eiswanderer, Sumpfskelett), Phantome |
| 25 | Hexen, Plünderer, Diener (Vindicator), Endermen |
| 30 | Ghasts, Lohen, Wächter, Böen |
| 40 | Verwüster, Magier, Plagegeister, Illusionisten |
| 50 | Eisengolems, Schneegolems |
| 75 | Piglin-Barbaren, Shulker |
| 100 | Witherskelette |
| 150 | Warden (vorher immer furchtlos) |

Immer furchtlos bleiben Wither, Enderdrache und Großer Wächter. Feindliche Mobs, die nicht in der Tabelle stehen,
gelten ab Level 50, alle anderen ab 0. Unverändert: Teufelsstatuen greifen den Träger nicht an, Engelsstatuen
erwachen schneller.

Werte: `items.rewards.heart.levels` (Level: Liste der Mobs, Namen wie bei `/summon`), `.default-hostile-level`,
`.default-peaceful-level`. Unbekannte Namen stehen als Warnung im Server-Log.

## Technik

- `RewardManager`: Abschnitt „BL2, SH30, SH31“ neu (`SatanZone`, `refreshSatanZones` jede Sekunde, `dreadAt`,
  `dreadRadius`, `lureAt`, `lure`, Ereignisse `onDreadTarget`, `onDreadHit`, `onDreadExplode`). Feindlich =
  `org.bukkit.entity.Enemy`. Herz: `heartLevelFor`, `scaredByHeart`; Warden nicht mehr in `fearless`.
- `BossStatues`: merkt sich die Blickrichtung (`Standing.yaw`, `spotsOf`).
- `StatueManager.setRepelRadiusOf` / `repelRadius(center)`: jagende Statuen fliehen je nach Zonenmitte 12 bzw. 6
  Blöcke weit (`Statue.fleeFrom`).
- `RewardConfig`: neue Werte, Standardtabelle für das Herz im Code (gilt, wenn die balance.yml etwas nicht enthält).
- `balance.yml` Stand 16; ältere Dateien werden ergänzt.
- Lore `lore.forgotten_ruins.reward.heart.1` (de/en) erwähnt das Level.

## Hinweis Ⓟ

Die Codex-Reime zur Statue des Satans („alles flieht fort“) und zum Herzen („flieht, was dich fand“) passen nicht mehr
ganz zur neuen Wirkung. Die Texte sind deine, ich habe sie nicht angefasst.

## Bitte prüfen

1. Statue des Satans aufstellen, nachts warten (oder `/summon` Zombies, Skelette, Creeper in 15–20 Blöcken): kommen
   sie zur Statue, stellen sich davor auf und lassen dich in Ruhe? Auch wenn du sie schlägst?
2. Kühe, Schafe, Dorfbewohner in der Nähe: laufen sie aus dem Rauchring hinaus?
3. Teufelstrophäe 10 Blöcke neben die Statue stellen: erscheint der kleine Rauchring um sie, fliehen Tiere auch dort?
4. Herz in die Hand, `/xp set @s 0 levels`: nur Tiere und Dorfbewohner fliehen, Zombies greifen an.
   Dann `/xp set @s 10 levels`: Zombies fliehen, Skelette schießen noch. `/xp set @s 150 levels`: auch der Warden.
