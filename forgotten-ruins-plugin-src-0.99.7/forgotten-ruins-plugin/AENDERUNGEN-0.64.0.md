# Forgotten Ruins 0.64.0 – Paket 2F: Kampfauftakt

Stand 03.12.2026 · Operation 2 „Angelsrevolution“ · baut auf 0.63.4 auf · kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
**Ressourcenpaket unverändert** (gleiche Prüfsumme), Spieler laden nichts neu.

## Ablauf

1. **AR17 · Gebet.** Sobald ein Spieler in die Nähe der Kathedrale kommt (96 Blöcke um die Arena-Mitte), kniet Ophaniel in Menschengestalt **direkt vor dem Altar** und betet, mit dem Rücken zum Langhaus. In den vorderen Bankreihen beten **8 Diener-Engel** (gemischt wie die Wellen, ohne Uriel/Gabriel), leicht nach vorn geneigt, Blick zum Altar. Leises Licht und Klang. Es gibt **keinen Countdown mehr**, die Tore bleiben offen. Die betenden Engel sind unverwundbar und greifen nicht an.
2. **AR18 · Umdrehen und Rede.** Kommt ein Spieler auf **5 Blöcke** an Ophaniel heran, **schließen sich die Tore**. Ophaniel steht auf, dreht sich zum Spieler und spricht in goldener Schrift (wie Satans Intro, Satz für Satz):
   „Ihr seid ein Sündiger der höchsten Form.“ · „Schlachtet Tier, Villager und Mobs allerlei.“ · „Nun wagt Ihr es, diesen heiligen Raum mit eurer Anwesenheit zu beschmutzen.“ · „Ich, Ophaniel, Thronwächter des Herrn, werde euch von hier bereinigen und euch für eure Sünden bestrafen.“
   Die langen Sätze sind auf zwei Einblendungen verteilt, damit sie auf den Schirm passen. Bei „Ich, Ophaniel …“ breitet er die Arme aus.
3. **AR19 · Befehl.** Ophaniel **erhebt die Hand**, die Engel in den Bänken **stehen auf und drehen sich zum Spieler**: „**Beseitigt diesen Schandfleck!**“ Danach greifen die Bank-Engel an, die Posten-Engel erscheinen mit einem Lichtblitz auf den Balkonen (Chor-Empore laut AR5 erst ab Welle 1), und **Phase 1 beginnt sofort** mit Ophaniel in Menschengestalt an derselben Stelle (ohne erneute Lichtsäule). Danach wie bisher: Phasen, Wellen, Gestaltwechsel.

**Abbruch:** Gehen alle vor dem Umdrehen weg, verschwindet die Szene. Sterben bzw. verschwinden alle nach dem Umdrehen, gehen die Tore wieder auf, ohne Strafe (kein Schließen der Kathedralentore wie nach einer Niederlage).
Die Bank-Engel zählen **nicht zur Welle 1**; sie kämpfen weiter mit, bis sie besiegt sind, und Ophaniel kann sie heilen.

## Testen

- `/fr test auftakt` – Testmodus an, Teleport in den Mittelgang hinter die Bänke, Gebet beginnt. Zum Altar laufen. Ein Sieg zählt nicht. Geht auch, wenn Ophaniel schon besiegt ist.
- `/fr boss start` überspringt den Auftakt (auch mittendrin). `/fr test boss ophaniel` startet wie bisher direkt den Kampf.
- `/fr boss` zeigt „Auftakt: Gebet (8 Engel)“, „Auftakt: Rede“ usw.

## Werte (balance.yml, `bosses.ophaniel.intro`)

`enabled` (false = altes Verhalten mit Countdown) · `spawn-range` 96 · `altar-z` −57 · `angels` 8 · `bow-degrees` 22 · `trigger-distance` 5 · `turn-seconds` 1.6 · `turn-speed` 9 · `lines` / `line-seconds` · `command` / `command-seconds` 2.5.
Fehlt der Abschnitt in einer alten balance.yml, gelten diese Standardwerte.

*Für Claude:* `boss/OphanielPrelude` (Stufen GEBET → UMDREHEN → REDE → BEFEHL; Figur über `OphanielForm.figure`, Engel in Gruppe `auftakt:heaven`, Plätze auf ungeraden z ab `CathedralBuilder.pewFirstZ()+1`, |x| ≈ 5). `BossFight`: Zustand `INTRO` auch im Himmel (`startPrelude`, `tickPrelude`, `nearby`, `altarSpot`, `removePrelude`), `begin()` übernimmt Ort und Blickrichtung aus dem Auftakt (`quietSpawn` → `OphanielForm.create(..., quiet)`), `speakLine()` gemeinsam mit Satans Intro, `groundFigures()` gemeinsam mit den Wellen, `postFlash()`. `Servant.pray/standAndWatch/release` (`devotion`: kein Angriff, verankert, unverwundbar, Neigung über `pitch`). Befehl `/fr test auftakt` in `FrCommand.testPrelude`.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins` – alte JAR (0.63.4) bitte selbst löschen; neue Welt wie immer.
