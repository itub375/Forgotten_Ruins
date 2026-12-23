# Forgotten Ruins 0.86.0 – Schädel des Satans: Lava-Helm

Stand 09.12.2026 · baut auf 0.85.0 auf · Paket C (TP6 Boss-Loot), erstes Item · **nur Java-Code und `balance.yml`**,
das Ressourcenpaket ist unverändert.

## Helm mit Schädel des Satans

Wirkt nur, solange man einen **Helm mit dem Schädel-Skin** auf dem Kopf trägt (der lose Schädel allein tut nichts),
und nur mit dem echten Exemplar.

**In Lava heilen statt brennen**
- Kein Lava- und kein Feuerschaden in der Lava, man fängt nicht Feuer und brennt nach dem Herauskommen nicht nach
  (1 s Schonfrist).
- Stattdessen heilt die Lava: **1 Herz je Sekunde**, mit Lavafunken, Flammen und leisem Blubbern.
- Feuerangriffe außerhalb der Lava (Satans Feuerstrahl, Feuerbälle, Feuerschwert) wirken weiter normal.

**In Lava schwimmen**
- Bewegung wie im Wasser: **vorwärts in Blickrichtung** (auch schräg nach oben/unten), seitwärts und rückwärts
  waagrecht, **Springen = hoch, Schleichen = runter**, **Sprinten = schneller**.
- Ohne Eingabe gleitet man aus und sinkt langsam ab.
- Ragt der Kopf schon aus der Lava, hebt Springen einen über den Rand.
- **Klare Sicht:** Solange man in der Lava ist, gibt es eine unsichtbare Feuerresistenz ohne Symbol, dadurch sieht man
  weit statt nur die orange Wand. Ein eigener Feuerresistenz-Trank wird nicht überschrieben.

Werte (`balance.yml`, `items.rewards.skull`):

| Wert | Standard | Bedeutung |
|---|---|---|
| `lava-heal` | 2 | Lebenspunkte je Intervall (2 = 1 Herz), 0 = keine Heilung |
| `lava-heal-interval-seconds` | 1 | Intervall der Heilung |
| `swim-speed` | 0.16 | Schwimmtempo (Blöcke pro Tick) |
| `sprint-swim-speed` | 0.26 | beim Sprinten |
| `sink-speed` | 0.03 | Absinken ohne Eingabe (0 = schweben) |
| `lava-vision` | true | klare Sicht in Lava |

## Neuer Testbefehl

| Befehl | Wirkung |
|---|---|
| `/fr give skullhelmet` | Netherithelm mit Schädel-Skin, wie nach dem Amboss. Ein bisheriger Schädel zerfällt. |

## Bitte prüfen

1. `/fr give skullhelmet`, aufsetzen, in einen Lavasee springen: kein Schaden, kein Feuer, Heilung (vorher z. B.
   `/damage @s 10`)?
2. Schwimmen: vorwärts mit Blick nach unten/oben, Springen/Schleichen, Sprinten. Tempo passend? (`swim-speed`,
   `sprint-swim-speed` ändern, `/fr reload`)
3. Am Rand mit Springen herausklettern, danach nicht nachbrennen.
4. Sicht in der Lava.
5. Helm absetzen: Lava wirkt wieder normal.

## Hinweis

Die Schwimm-*Haltung* (liegend wie im Wasser) steuert bei Spielern der Client selbst; in Lava bleibt man aufrecht. Das
Tempo und die Richtung sind trotzdem wie beim Schwimmen.

---

*Für Claude:* neue Klasse `reward/SkullHelmet` (Listener, `tick()` jeden Tick über `RewardManager.tick`, Guard
„Schädel“). Schwimmen über `Player.getCurrentInput()`, Geschwindigkeit je Tick gesetzt und mit 0,5 geglättet
(`swim`-Map). Schutz: `EntityDamageEvent` LAVA/FIRE/FIRE_TICK und `EntityCombustEvent` (nur durch Lava-Block) bei
Lava oder innerhalb `GRACE_TICKS` = 20. Heilung über `EntityRegainHealthEvent` (CUSTOM). Werte in `RewardConfig`
(`skull*`). Testbefehl `RewardManager.reissueSkullHelmet()`. Gebaut mit `tools/bauen/compile.sh` + `package.py`
gegen die Bibliotheken aus `D:\MC-test\libraries` (JDK 25).
