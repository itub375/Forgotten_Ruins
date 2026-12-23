# Forgotten Ruins 0.89.0 – Auge des Ophanim: blinzelt und schaut umher · Auge + Ring

Stand 09.12.2026 · baut auf 0.88.0 auf · **Ressourcenpaket geändert** (Auge-Textur animiert) · `balance.yml` ergänzt.

## Das Auge lebt

Das Auge des Ophanim blinzelt jetzt und schaut ab und zu nach links und rechts, in der Hand, im Inventar, im Rahmen
und am Boden:

- Bilder: offen · Blick links · Blick rechts · halb geschlossen · geschlossen (Vorschau `docs/auge_blinzeln.png`)
- ein Durchlauf dauert rund 20 s, mit Pausen unterschiedlicher Länge: einfaches Blinzeln, einmal doppeltes Blinzeln,
  zweimal ein kurzer Blick zur Seite (einmal links→rechts, einmal rechts→links)
- läuft ganz im Spiel selbst (animierte Textur), kostet den Server nichts

## Auge und Ring zusammen

Hält man das **Auge in der Haupthand** und den **Ring in der zweiten Hand** (beide echt):

- **Ablenkchance des Rings 75 %** statt 50 %
- **Schaden des Auges +50 %**: Leuchtball (Linksklick) und Druckwelle (Rechtsklick)

Werte (`balance.yml`, `items.rewards.eye-and-ring`): `deflect-chance: 0.75`, `eye-damage-factor: 1.5`.

Hinweis: Der Ring wirkt weiterhin nur in der zweiten Hand. Ring in der Haupthand und Auge in der zweiten Hand zählt
deshalb nicht als Paar.

## Bitte prüfen

1. `/fr give reward eye`: Blinzeln und Umherschauen in der Hand (erste und dritte Person) und im Inventar.
2. Auge + Ring halten, von Skeletten beschießen lassen: wird deutlich öfter abgelenkt?
3. Leuchtball und Druckwelle auf Zombies mit und ohne Ring: ohne 6 bzw. 5 Schaden, mit Ring 9 bzw. 7,5.

## Einspielen

Wie immer `FR-einspielen.bat`; Minecraft fragt beim Betreten nach dem neuen Ressourcenpaket.

---

*Für Claude:* `tools/gen_rewards.py`: `write_eye_anim()` (aus `main`) schreibt `eye.png` als Streifen 16 × 80 mit
`eye.png.mcmeta` (`EYE_TIMELINE`), Bilder aus `eye_frame(kind)` auf Basis von `EYE`. Java: `RewardManager.holyPair(p)`
(Auge Haupthand + Ring zweite Hand, echt); `RewardRing.deflectChance(p)`, `RewardEffects.pairFactor(p)` für Leuchtball
(`burst`) und Druckwelle (`stepWave`). Werte `RewardConfig.pairDeflectChance`, `pairEyeDamageFactor`.
