# Forgotten Ruins 0.71.0 – TP10: Behemoths Tod

Stand 05.12.2026 · baut auf 0.70.0 auf · **Ressourcenpaket unverändert** (gleich wie 0.70.0), Spieler laden nichts neu.
Keine neue Welt nötig. Gebaut und gegen die Paper-API übersetzt; **im Spiel noch nicht getestet** (auch nicht auf dem
Testserver).

TP14 (Lavarisse, 0.70.0) von Patrick abgenommen („passt“). Haltungen und Ablauf als Vorschau abgenommen („sieht ok aus“).

## Ablauf (gut 11 s, dort wo er fällt)

1. **0 s** – die **Axt rutscht ihm aus der Klaue** und bleibt **schräg im Boden stecken** (Schneide im Boden, Stiel
   schräg nach oben, rechts vor ihm). Er **taumelt**, die Risse springen auf Stufe 4.
2. **1–4 s** – aus den Rissen tritt **Feuer**, erst wenig, dann immer mehr; Glut, Rauch, Lavatropfen, Zischen.
3. **4–8 s** – er **speit unkontrolliert**: links, oben, rechts, unten, rechts, links, oben (je 0,6 s). Wer im
   Flammenkegel steht, nimmt **leichten Schaden** und brennt kurz.
4. **8–10 s** – er **bäumt sich auf**, Feuer strömt aus dem ganzen Körper, der Boden bebt, Herzschlag-Grollen;
   kurz vor dem Ende **glüht er von innen**.
5. **10 s** – **Explosion**: Feuerball, Lavaklumpen, seine Teile fliegen weg und verglühen. Spieler im Umkreis
   werden **zurückgestoßen, ohne Schaden** (auch kein Fallschaden). Am Boden bleiben **Brandflecken**, die eine Weile
   rauchen und nach **30 s** vergehen. **Keine Blöcke** werden verändert.
6. **11 s** – nur die Axt steckt noch: **„Behemoths Vermächtnis“** (Rechtsklick = Beute, leer bleibt sie als Deko).
   Danach geht das Gitter auf, Titel und Erfolge kommen. Die alte Truhe entfällt.

Wird der Server mitten im Tod beendet, wird der Tod sofort abgeschlossen (Axt mit Beute steht, Gitter offen).

Neue Haltungen: `tod_taumeln`, `tod_speien_links`, `tod_speien_rechts`, `tod_speien_oben`, `tod_speien_unten`,
`tod_aufbaeumen`, `tod_axt` (ansehen mit `/fr behemoth pose <name>` bzw. `/fr behemoth posen`).

## Testbefehl

- **`/fr behemoth tod`** – läuft ein Kampf: echter Sieg mit Beute. Sonst stirbt Behemoth auf seinem Sockel
  **zum Ansehen**: Axt ohne Beute verschwindet nach 2 min, danach steht er wieder (sofort: `/fr behemoth unlock`).
  Achtung: das Speien macht auch im Test Schaden.

## Werte (balance.yml)

```yaml
behemoth:
  death-animation: true      # false = stirbt wie früher sofort mit Truhe
  death:
    spit-damage: 2           # je Treffer im Kegel (alle 0,2 s, je Richtung 2 Treffer), 0 = nur Feuer
    spit-fire-seconds: 2
    spit-range: 6.0
    spit-angle: 45
    knockback: 1.1           # Rückstoß der Explosion (ohne Schaden)
    knockback-radius: 7.0
    scorch-seconds: 30       # Brandflecken
```

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.70.0) bitte selbst löschen.

## Stand der Roadmap (05.12.)

- TP11 Michaels Tod: fertig (0.69.x) · TP14 Behemoths Risse: abgenommen (0.70.0) · **TP10 Behemoths Tod: diese
  Version, Test offen**. Offen in TP-A noch **TP8 Satans Tod** (0.68.x, Test?) – und TP-B: TP12 (Satan), TP13 (Michael).

---

*Für Claude:*
- `boss/BehemothDeath` (Zeiten `T_*`, Reihenfolge `SPITS`, Axt als eigenes Display: von `currentMatrix` in zwei
  Stufen auf `poseMatrix(POSE_AXE_STUCK, axe)`; Maul = Teil `jaw`, Speirichtung = Rumpfmitte → Maul; Explosion über
  `MichaelFigure.burst`; Brandflecken = flache BlockDisplays aus schwarzem Beton/Kohleblock, schrumpfen nach
  `scorch-seconds` weg). Neue Schnittstelle **`boss/MiniBossDeath`** (Michael und Behemoth), `MichaelDeath`
  implementiert sie. `MichaelFigure.poseMatrix(pose, index)`.
- `Site`: Feld `michaelDeath` vom Typ `MiniBossDeath`, `newDeath(test)`, `finishMichaelDeath` wählt Name und Beute
  (`behemothRewards`) nach `isBehemoth()`; `testMichaelDeath` gilt jetzt für beide. Befehl `/fr behemoth tod`.
- Haltungen 11–17 in `gen_pack.behemoth_living` (`AXE_EDGE`, `AXE_STUCK_AT`), in statues.json angehängt mit
  **`tools/behemoth_posen_update.py`** (wie bei Michael; alte 11 Haltungen exakt gleich, `--check`). Zum erneuten
  Anhängen statues.json vorher auf 11 Haltungen kürzen.
- Vorschau: `docs/behemoth_tod_haltungen.png`, `docs/behemoth_axt_im_boden.png`.
