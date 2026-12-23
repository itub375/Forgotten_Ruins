# Forgotten Ruins 0.73.0 – TP2: Gemälde als Fund, neues Höllentor-Gemälde

Stand 06.12.2026 · baut auf 0.72.0 auf · **Ressourcenpaket geändert** (nur das Bild `textures/painting/hoellentor.png`),
Spieler laden es einmal neu. Keine neue Welt nötig. Gebaut und gegen die Paper-API übersetzt; **im Spiel noch nicht
getestet**. TP13 (0.72.0) von Patrick abgenommen („gut“).

## Neues Höllentor-Gemälde (abgenommen 06.12.: „passt“)

Zeigt jetzt das **neue Höllentor** statt des alten Rundbogens auf der Treppe: die runde Schwarzstein-Insel über dem
Lavasee, **schräg von oben**, geschlossen – Pentagramm im großen Kreis, leuchtende Pfade zu den 7 Sockeln mit roten
Kreisen, Seelenlaternen. Auf den Sockeln stehen die **7 Teufelsstatuen** (Behemoth mit Axt und die sechs Teufel), zur
Mitte gewandt. Stärker verschwommen als das Himmelstor. Das hängende Bild in der Bosshalle des Nether-Klosters zeigt
automatisch das neue Motiv (gleiche Gemälde-Variante).

## Gemälde als Fund

- In den Truhen **aller Orte** (Altar, Kirche, Friedhof, Obstgarten, Kloster, Nether-Festung) liegt mit **3 %** je
  Truhe ein Gemälde: **Himmelstor in der Oberwelt, Höllentor im Nether**. Die Truhen der Nether-Dörfer bleiben ohne.
- Aufhängen wie ein normales Gemälde (9 × 7 Blöcke Platz nötig). Es erscheint nie zufällig beim Aufhängen eines
  normalen Gemäldes.
- Zum Testen: `/fr gemaelde himmelstor` bzw. `/fr gemaelde hoellentor` (wie bisher).

## Wert (balance.yml)

```yaml
paintings:
  chance-per-chest: 0.03   # 0 = nie
```

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.72.0) bitte selbst löschen.

## Stand der Roadmap (06.12.)

- TP13 Michael: abgenommen · **TP2: diese Version, Test offen**.
- Offen: TP8 Satans Tod (Feinschliff) + TP12 Satans Verletzungen (zusammen, später), TP1 Anhänger, TP5 Biome,
  TP6 Flüche, TP7 Sockel-Blöcke; TP3/TP4 schreibt Patrick.

---

*Für Claude:* Bild: `tools/codex_art/gen_paintings.py` → `hoellentor_zu()` (Voxel aus `tools/hoellentor/tor.py`
`build("zu")`, Statuen per `add_figure(..., finish="hell", ground=Sockeloberkante)`, k=0 Behemoth), `make("hoellentor")`
mit yaw 0.42, pitch 0.78, `HOELLENTOR_BLUR = 1.35`; ins Paket geschrieben nach
`resourcepack/assets/forgotten_ruins/textures/painting/hoellentor.png`. Loot: `RuinLoot.painting()` nach
`codex.onChest`. Vorschau: `docs/hoellentor_gemaelde_vorschau.png`.
