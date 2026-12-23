**Forgotten Ruins 0.99.7: Update für den Server**

**Einspielen**
1. Server stoppen, Welt und `plugins/ForgottenRuins` sichern.
2. Alte `forgotten_ruins-….jar` löschen, `forgotten_ruins-0.99.7.jar` nach `plugins` legen.
3. Die mitgelieferte `balance.yml` nach `plugins/ForgottenRuins` kopieren (alte ersetzen). Den Rest des Ordners nicht löschen, dort steht der Stand der Orte.
4. Server starten.

Gebaut für Paper 26.3 mit Java 25. Das Ressourcenpaket ist gleich geblieben. Eine neue Welt ist nicht nötig: Statuen-Regeln gelten sofort, neue Beute in allen noch nicht geöffneten Truhen. Mehr Kreuzritter und Satanisten gibt es nur in neu erzeugten Chunks.

**Was sich ändert**
- **Statuen:** Auslöser, Countdown und Jagd-Reichweite sind jetzt je Ort einstellbar. Außerhalb der Reichweite kehren sie zum Sockel zurück.
- **Friedhof:** Block abbauen oder Truhe öffnen weckt die Statue sofort.
- **Schaden:** Mittlere Statuen sind immer mit der Spitzhacke verwundbar (halber Grundschaden + Effizienz), andere Waffen nur mit Zerfallstrank. Ein Treffer weckt sie.
- **Tod durch Statuen:** Die Items landen in einer Truhe am Sockel, der Spieler bekommt beim Respawn eine Karte. Die Truhe ist nicht geschützt, andere Spieler können sie öffnen. Bei `keepInventory` passiert nichts.
- **Beute:** überall etwas besser, in Kloster und Nether-Festung deutlich (Netheritbarren und Netherit-Upgrade-Vorlage je 20 % pro guter Truhe). Mehr Zerfallstränke, Karten, Codex-Seiten und Gemälde.
- **Kreuzritter/Satanisten:** 60 % je Dorf bzw. 80 % je kaputtem Portal. Nimmt ein Dorfbewohner ein Lesepult als Arbeitsplatz, wird er mit 7,5 % einer von beiden, und das Pult wird zum Engels- bzw. Teufelsstand.

**Einstellen** (`balance.yml` oder im Spiel)
- `/fr get <pfad>`, `/fr set <pfad> <wert>`, `/fr reload`
- Statuen je Ort: `sites.shrine`, `graveyard`, `church`, `monastery.upper`, `monastery.maze`, `fortress`, jeweils mit `trigger-seconds`, `countdown-seconds`, `hunt-radius` und den Werten unter `statue`
- Beute je Ort: `loot.places.<ort>`, Obergrenzen: `loot.caps`
- Netherit: `loot.places.<ort>.netherite-ingot-chance` und `netherite-upgrade-chance` (0.20 = 20 %)
- Todestruhe: `statues.loot-theft`
- Anhänger: `anhaenger.kreuzritter.chance`, `anhaenger.satanist.chance`, `anhaenger.lectern-chance` (Lesepult), `anhaenger.stand-chance` (selbst gebauter Engels-/Teufelsstand)
