# Forgotten Ruins 0.99.6 – Statuen-Werte und Beute je Ort

Stand 23.12.2026 · baut auf 0.99.5 auf · **Ressourcenpaket unverändert** · Datapack geändert (Beutetabellen) · balance.yml Stand 25 ·
neue Welt nicht nötig (Anhänger-Spawnrate wirkt nur in neuen Chunks, neue Beute in ungeöffneten Truhen).

Auf einem Testserver in der Arbeitsumgebung geprüft (Paper 26.3 Build 193, mit künstlichem Spieler): Auslöser, Countdown und
Reichweite an Altar, Friedhof, Kirche, Kloster (oben, Labyrinth) und Festung, Schaden, Teleport, Todestruhe und Karte am Altar,
Grabschändung, Lesepult, Beute je 60-mal gewürfelt, Umstellung der alten balance.yml.
**Nicht geprüft:** Aussehen und Spielgefühl mit echtem Client, mehrere Spieler gleichzeitig, Tod durch Teufel/kleine Statuen/Skelette.

## Statuen

| Ort | Auslöser | Countdown | Jagt bis |
|---|---|---|---|
| Altar | 10 s im 10-Block-Radius | 60 s (Truhe: 5 s) | 1000 |
| Friedhof | 5 s auf dem Gelände | 30 s, Grabschändung: sofort | 250 |
| Kirche | unterster Keller | 120 s | 500 |
| Kloster oben | 10 s | 30 s | 100 ab Außenkante |
| Labyrinth | 5 s je Ebene | 10 s | nur im Labyrinth |
| Festung | 5 s je Ebene | 20 s | 100 ab Außenkante |

- Kleine Statuen: nach 5 s wach (im Umkreis von 12), jagen nur auf ihrem Gelände, 50 % Zerfallstrank.
- Mittlere: Spitzhacke immer (0,5 × Schaden + Effizienz), unter Zerfall wie bisher (1,5 ×) und andere Waffen 25 %. Treffer weckt.
  90 % Zerfallstrank.
- Engel laufen im Tageslicht nicht mehr rückwärts weg, sie teleportieren sich sofort. Der Ausweich-Teleport landet mindestens etwa
  4 Blöcke neben dem Angreifer (vorher 2, dabei konnte die Statue ihn sofort berühren und töten).
- Außer Reichweite: Statuen an Altar, Friedhof und Kirche zerfallen dort und stehen wieder auf dem Sockel (volle HP).
- Alle Statuen (auch über Lichtball und gerufene Skelette): Items in eine Truhe am Sockel, Karte beim Respawn.
- Michael und Behemoth unverändert (nur mit Zerfall).

## Beute

- Diamanten, goldene Äpfel und Bücher überall häufiger, Obergrenzen (`loot.caps`) angehoben. Netherit-Vorlage und Barren je 20 % in
  guten Truhen (Labyrinth, Festung) und Schatztruhen.
- Zerfallstrank je Truhe: Altar 50 %, Friedhof 30 % (max. 2), Kirche 40 % (max. 4), Kloster/Festung 50 % (max. 8).
- Codex-Seiten: Altar bis 1, Friedhof bis 2, Kirche 1–3, Kloster/Festung 3–8 (Anzahl je Ort ausgewürfelt).
- Gemälde 3/3/4/5/5 %, Karte zum nächsten Ort 75 %.

Gemessen im Schnitt je Ort: Kloster 19 Diamanten, 1,4 Barren, 1,4 Vorlagen; Festung 24 / 1,8 / 2,1; Kirche 12 Diamanten.

## Anhänger

- Kreuzritter 60 % je Dorf, Satanisten 80 % je kaputtem Portal.
- Dorfbewohner nimmt ein Lesepult als Arbeitsplatz: 7,5 % Kreuzritter oder Satanist (halb/halb), das Pult wird zum Stand. Einmal je
  gesetztem Pult gewürfelt; neu setzen = neu würfeln. Liegt ein Buch auf dem Pult, wird nicht gewürfelt.
- Selbst gebaute Stände bekehren weiter zu 100 %.

## Einspielen

`FR-einspielen.bat` starten (beendet den Server, tauscht die JAR, leert die Plugin-Daten bis auf Ressourcenpaket und balance.yml,
archiviert die Welt als world_N und startet neu). **Neu:** Liegt im FR-Ordner eine balance.yml, wird sie eingespielt, sonst bleibt die
vorhandene.

*Für Claude (0.99.6):* `Statue.val(key)` liest `sites.<ort>.statue|small`, sonst `statues.medium|small`. `Site`: `basePath`, `placePath`,
`lootPath`, `stayed` (Verweildauer), `mayHunt`, `rangeTick` (von SiteManager, auch ungeladen), `wakeStatue`, `onDesecrated`; Kloster/Festung
komplett über `mazeTick` → `zoneTick`/`syncZones` (je Zone Verweildauer, Countdown, erwacht). `BalanceFile.upgradePlaces` (Stand 25).
Standardwerte der balance.yml = Patricks Datei vom 23.12. `RuinLoot.mapTo`, `DevilStatues.lootMap`. `gen_loot.py`: `share()`,
`NETHERITE`; nach dem Lauf `tags/entity_type/hostile.json` zurücksetzen (Frostbite von Hand). Test mit künstlichem Spieler:
`tools/testspieler/` (T.java, run.sh).
