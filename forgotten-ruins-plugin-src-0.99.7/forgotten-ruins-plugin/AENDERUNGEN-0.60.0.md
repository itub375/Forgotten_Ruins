# Forgotten Ruins 0.60.0 – Paket 2B: Kampf (Engel auf Balkonen und Empore)

Stand 02.12.2026 · baut auf 0.59.9 auf · Kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
Ressourcenpaket unverändert (wie 0.59.3). Neue Welt nötig. balance.yml Stand 18.

## Was neu ist

**AR3 – Engel nur noch auf ihren Posten.** Im Kampf gegen Ophaniel erscheinen Uriel (Schuss-Engel) und Gabriel
(Chor-Engel) **nicht mehr am Boden**. Uriel steht nur noch auf den vier Balkonen an der Vierung, Gabriel nur auf der
Chor-Empore. Dort sind sie **unbeweglich**: Sie laufen, teleportieren und fliegen nicht und drehen sich nur zum Ziel.
Nach einem Rückstoß stehen sie sofort wieder an ihrem Platz. Gabriel springt nach einem Treffer auch nicht mehr weg.
Die Wellen am Boden bestehen jetzt nur noch aus Azrael, Jophiel, Raphael und Camael.

**AR4 – kein Dauerfeuer von den Balkonen.**
- Jeder Balkon-Engel schießt nur alle **5–8 s** (normale Engel alle 2,5–4 s).
- Alle Balkon-Engel zusammen schießen **nacheinander**, höchstens einer alle **0,8 s**.
- Die **Salve** (10 schnelle Lichtkugeln, wenn man nah herankommt) ist auf den Balkonen **aus**.
- Die Reichweite vom Balkon beträgt **40 Blöcke** (normal 22). Vorher reichten die Engel kaum bis ins Langhaus.

**Chor-Engel auf der Empore:** Die Empore liegt 12 Blöcke hoch, deshalb reichen die Lieder weiter: das Schadens-Lied
**30** Blöcke (normal 10) und das Heil-Lied für die Engel **40** Blöcke (normal 24).

**AR5 – Anzahl je Abschnitt.** Zu Beginn jedes Abschnitts wird aufgefüllt:

| Abschnitt | Phase 1 | Welle 1 | Phase 2 | Welle 2 | Phase 3 |
|---|---|---|---|---|---|
| Chor (Gabriel) | 0 | 3 | 5 | 7 | 9 → **8** |
| Balkone (Uriel) | 2 | 4 | 6 | 8 | 10 |

Wer noch lebt, bleibt stehen. Besiegte werden erst zu Beginn des nächsten Abschnitts ersetzt. Die Posten-Engel zählen
**nicht** zur Welle, sodass eine Welle endet, sobald alle Diener am Boden besiegt sind. Bei Sieg, Niederlage oder Reset
verschwinden alle Posten.

⚠ **Die Empore hat nur 8 Plätze, in Phase 3 sind aber 9 Chor-Engel geplant.** Vorerst bleibt es bei 8 (mit Hinweis im
Serverprotokoll). Siehe Frage unten.

## Einstellen (balance.yml)

Alles unter `bosses.ophaniel.posts`:
`balcony` / `choir` (Listen je Abschnitt), `refill` (1 = Besiegte ersetzen, 0 = nur der Zuwachs kommt neu),
`light-balls.range` / `min-seconds` / `max-seconds` / `group-gap-seconds` / `salvo`, `choir-songs.harm-radius` /
`heal-radius`, `balcony-figure` / `choir-figure`, `follow-range`. Ändern mit `/fr set …`, z. B.
`/fr set bosses.ophaniel.posts.light-balls.group-gap-seconds 1.5`.

## Testen

1. `/fr give equipment`, dann zur Kathedrale. Im Kampf (oder mit `/fr test boss`) müssen in Phase 1 zwei Uriel auf
   zwei verschiedenen Balkonen stehen und keiner auf der Empore.
2. `/fr boss` zeigt jetzt zusätzlich „Balkone x/y, Empore x/y“.
3. `/fr boss wave` → Welle 1: 4 Balkon- und 3 Chor-Engel, am Boden kein Uriel oder Gabriel.
4. `/fr boss phase 2` bzw. `3` springt direkt in die späteren Abschnitte.
5. Prüfen: Fühlt sich das Feuer von den Balkonen richtig an? Trifft man die Engel oben? Reichen die Lieder von der
   Empore zu weit oder nicht weit genug?

## Technik

- `Servant.anchor(Location, String post)` mit Posten `balcony`/`choir`; `lightBallReach()`, `songRadius()`;
  `blinkAway` ist für verankerte Diener gesperrt. Lichtkugeln merken sich ihre eigene Höchstweite.
- `ServantManager.postShotReady/postShot` (gemeinsame Schusssperre je Gruppe), `posted(group, post)`.
- `BossFight.fillPosts(section)` (Gruppe `posten:heaven`, Plätze aus `CathedralManager.State.balconySpots/choirSpots`),
  `clearPosts()`. Aufgerufen in `begin`, `startWave`, `returnBoss` und `jumpToPhase`.
- `BalanceFile`: Stand 18 setzt `bosses.wave-figures` von `[0..5]` auf `[1, 2, 3, 5]` (nur wo noch der alte Standard steht).
