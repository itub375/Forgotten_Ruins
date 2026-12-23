# Forgotten Ruins 0.70.0 – TP14: Behemoths Lavarisse

Stand 05.12.2026 · baut auf 0.69.1 auf · **Ressourcenpaket geändert** (nur neue Dateien für Behemoth, alles andere
unverändert) – Spieler laden es einmal neu. Keine neue Welt nötig. Gebaut und gegen die Paper-API übersetzt,
Modell-Laden geprüft; **im Spiel noch nicht getestet**.

Vorschau abgenommen (05.12.: „sieht gut aus“), Vorlage war Patricks Bild eines Magma-Golems.

## Was neu ist

Behemoth bekommt mit sinkenden HP immer mehr **lavafarben leuchtende Risse und Stellen** – in 4 Stufen:

| Stufe | ab HP | wo |
|---|---|---|
| 1 | 75 % | Bauch und Brust |
| 2 | 50 % | dazu Becken, Schwanz, Arme; erste glühende Stellen am Rumpf |
| 3 | 25 % | dazu Beine und Kopf |
| 4 | 10 % | überall deutlich mehr Risse, der Rachen glüht |

- Risse sind gezackt und verzweigt, mit hellem Kern und dunkelrotem Rand. Risse einer Stufe bleiben in den
  nächsten erhalten und werden dort **länger**.
- **Beim Erreichen einer Stufe:** Glut und Steinsplitter spritzen, Gestein bricht, Lava blubbert, Behemoth stöhnt
  (in Stufe 4 zusätzlich ein Grollen).
- **Dauernd:** Glut, Lavatropfen und Rauch aus den Rissen, mehr je Stufe – gleichmäßig, **ohne Pulsieren**.
- **Niederlage / Reset** (volle Heilung): Behemoth steht wieder **ohne Risse** auf dem Sockel. Beim Tod bleiben sie
  (für TP10).

## Testbefehl

- **`/fr behemoth wunde <0–4>`** – läuft ein Kampf: seine HP werden knapp unter die Schwelle der Stufe gesetzt
  (0 = volle HP), die Risse kommen wie im echten Kampf. Ohne Kampf zeigt die Figur auf dem Sockel die Stufe
  (bleibt, bis der Kampf beginnt oder `/fr behemoth wunde 0`).

## Werte (balance.yml)

```yaml
behemoth:
  wounds:
    enabled: true     # false = keine Risse
    stage-1: 0.75     # HP-Anteil je Stufe
    stage-2: 0.50
    stage-3: 0.25
    stage-4: 0.10
```

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.69.1) bitte selbst löschen.

## Stand der Roadmap (05.12.)

- **TP11 Michaels Tod** von Patrick als fertig gemeldet (0.69.0/0.69.1).
- **TP14** (diese Version) vor TP10 vorgezogen (Patricks Wahl). Entscheidungen: 4 feste Stufen (75/50/25/10 %),
  alle Körperstellen, Partikel ohne Pulsieren, Vorlage Magma-Golem.
- **TP10 Behemoths Tod**, schon entschieden: Feuer tritt aus den Rissen (TP14) · das unkontrollierte Feuerspeien
  macht **leichten Schaden** · Explosion **ohne Blockänderung, nur Brandspuren** (verschwinden wieder) · Axt fällt aus
  der Hand und **steckt schräg im Boden** (Klinge unten, Griff schräg nach oben) = Beutetruhe.

---

*Für Claude:*
- Malen: `gen_models.behemoth_wounds` (Zufall je Fläche fest aus UV, Stufe je Riss, Zonen über `_wound_zone`:
  `body` = 1, Becken/Schwanz/Arme = 2, Rest = 3; Stufe 4 = mehr überall, Rachen `jaw/top`). Aufruf über
  `paint(..., finish="wundeN")`.
- `gen_pack.py`: Behemoth hat jetzt die Fassungen `hell, wunde1..4` (für einen kompletten Lauf). **Für diese
  Version kein kompletter Lauf übernommen:** `statues.json` = die aus 0.69.1 plus Schlüssel `wunde1_model`…
  `wunde4_model` an Behemoths Teilen (sonst identisch geprüft); Ressourcenpaket = das aus der 0.69.1-JAR plus die
  Ausgabe von **`tools/behemoth_wunden.py`** (4 Texturen, 96 Modelle, 96 Item-Definitionen).
- Java: `StatueModels.Finish.WOUND1..4` + `Finish.wound(stage)`, `Part.woundModels` (fehlt der Schlüssel, normales
  Modell). `BehemothBoss`: `woundStageFor`, `updateWounds` (jeden Tick nach `updateBar`), `woundBurst`,
  `woundEmbers`, `testWound`; Konstruktor setzt `Finish.NORMAL`, `remove()` ohne Tod (`dying`) setzt zurück.
  `Site.behemothWound`, Befehl `/fr behemoth wunde` in `FrCommand`.
- Vorschau: `docs/behemoth_lavarisse_vorschau.png` (über `gen_pack.render_satan("behemoth", …, tex_name="behemoth_wundeN")`).
