# Forgotten Ruins 0.40.0 – Behemoth, Schritt 3: die Belohnung

Stand 30.10.2026 · baut auf 0.39.0 auf. **Neues Ressourcenpaket** (0.29.0, nur das Bild der Behemoth-Statue kommt
dazu). Bestehende Welt geht.

Damit ist Behemoth fertig (Phase 5, Schritt 5; Roadmap MB5):

| Schritt | Inhalt | Version |
|---|---|---|
| 1 · Aussehen | Modell, Statue auf dem Sockel, Haltungen | 0.38.0 / 0.38.1 |
| 2 · Kampf | Erwachen, Axtschlag, Feuerspucken, Bodenstampfer mit Magma-Rissen | 0.39.0 |
| **3 · Belohnung** | Truhe mit Teufelsaxt, Statue, Karte zum Höllentor, Bonusbeute | **0.40.0** |

## Was sich ändert

**Belohnungstruhe.** Wo Behemoth zerbricht, erscheint die Truhe **„Behemoths Vermächtnis“** (wie bei Michael; steht
dort etwas, nimmt sie den nächsten freien Platz in der Halle). Sie erscheint mit Flammen, Lava und dem Laden eines
Seelenankers. Darin:

- **Teufelsaxt** (immer)
- **Statue des Behemoth**
- **Karte zum Höllentor**
- **Bonusbeute** der Mini-Bosse (`bosses.bonus-loot.mini`, wie bei Michael)

**Statue des Behemoth.** Epische Teufelstrophäe (Teufel, Variante 10) mit eigenem Inventarbild: birnenförmiger
Drache aus Schwarzstein, Hörner, glühende Augen, Axt mit Goldrand (Vorschau `docs/behemoth_trophaee.png`).

- Aufstellen mit Rechtsklick auf einen Block; sie braucht **4 Blöcke** Platz nach oben (Michael 3). Rechtsklick
  wechselt die Haltung (**wacht, bereit, erwachen, feuer**), ein Schlag sammelt sie wieder ein.
- In der Hand wirkt sie wie eine Teufelstrophäe (dieselben Ladungen und Abklingzeit).
- Sie gehört auf den **mittleren Sockel des Höllentors**. Der Morax-Platzhalter aus 0.37 ist weg; `/fr give behemoth`
  und `/fr give totemset teufel` geben jetzt die echte Statue.

**Karte zum Höllentor nur noch von Behemoth.** Die Truhen der Nether-Klöster geben keine Torkarte mehr (vorher 10 %).
Damit kommen beide Torkarten von den Mini-Bossen: Himmelstor von Michael, Höllentor von Behemoth. Nur in einer Welt
ohne Klöster bleibt die alte Kette Kirche → Tor (`loot.maps.gate-chance`).

## Testbefehle

- Belohnung ansehen: `/fr behemoth start`, `/fr behemoth zerfall`, besiegen, danach `/fr behemoth unlock` für den
  nächsten Versuch
- `/fr give behemoth` – Statue des Behemoth

## Technisches

- `StatueModels`: `variant(TEUFEL, 10)` liefert Behemoth mit vier Haltungen aus seinen Kampfhaltungen (wacht, bereit,
  erwachen, feuer). Dadurch funktionieren Aufstellen, Haltungen, Einsammeln, Totem und Torsockel wie bei jeder
  Trophäe.
- `RuinLoot.behemothRewards`, `Site.rewardChest` für beide Mini-Bosse. `DecoStatues`: Behemoth braucht 4 Blöcke
  Höhe, Trefferfläche 1,6 breit und 4 hoch.
- `tools/gen_items.py`: Bild `trophy/teufel_v10`.

## Geprüft

- Gegen die Paper-API übersetzt, Jar mit Datapack-Ordner geprüft.
- Ressourcenpaket: alle Dateien aus 0.27.0 unverändert, neu sind nur Behemoths Modelle (0.38) und das Bild der Statue.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Behemoth besiegen: Truhe an seiner Stelle mit Axt, Statue, Karte und Bonusbeute? Zeigt die Karte zum Höllentor?
2. Statue aufstellen: Größe, Haltungen, einsammeln, als Totem in der zweiten Hand?
3. Höllentor: Passt die Statue auf den mittleren Sockel, öffnet das Tor mit allen sieben?
4. Gefällt dir das Inventarbild?
