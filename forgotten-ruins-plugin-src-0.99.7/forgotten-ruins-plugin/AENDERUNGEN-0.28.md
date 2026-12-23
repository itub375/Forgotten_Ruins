# Forgotten Ruins 0.28.0 – Die Tore (TO1–TO3): das neue Himmelstor

Stand 28.10.2026 · baut auf 0.27.0 auf. **Ressourcenpaket unverändert** (0.27.0 weiter benutzen). Neue Welt empfohlen.

## Was sich ändert

**Das Himmelstor entsteht erst mit der ersten Karte (TO1).** Beim Serverstart wird für das Himmelstor keine Stelle mehr ausgewürfelt. Erst wenn die erste Karte zum Himmelstor entsteht (Michaels Truhe oder `/fr give map heaven`), legt das Plugin die Stelle fest:

- wie bisher 2000–5000 Blöcke vom Weltspawn, mindestens 1500 vom Höllentor, kein Wasser in der Nähe,
- neu: mindestens **500 Blöcke von jedem Bett** eines Spielers (Wiedereinstiegspunkt, auch von Spielern, die gerade nicht online sind). Dort wohnen und bauen die Spieler, da soll keine Insel über ihnen auftauchen.

Gebaut wird die Insel wie bisher, sobald ihr Chunk zum ersten Mal geladen wird. Jede weitere Karte zeigt auf dasselbe Tor.

**Sieben Sockel im Halbkreis (TO2).** Die Insel ist breiter geworden. Vor dem Portal liegt ein runder Platz aus Sandstein mit Quarzmitte:

- In der Mitte steht **Michaels Sockel** auf einem runden Podest, die Statue blickt nach Süden, weg vom Portal.
- Im Halbkreis darum, vom Portal links bis zum Portal rechts: **Uriel (v0), Azrael (v1), Jophiel (v2)**, dann **Raphael (v3), Gabriel (v4), Camael (v5)**. Alle blicken zur Mitte. Im Süden ist eine Lücke für den Weg von der Treppe.
- Jede Figur hat ihren **festen Sockel**. An der Seite zur Mitte hängt ein gewachstes, leuchtendes Schild mit Namen und Variante (bei Michael „Engelsritter“). Die Namen kommen aus `balance.yml` (`names.engel.v0` …).
- Hält man die falsche Figur an einen Sockel, steht in der Aktionsleiste „Hier gehört Uriel hin.“

Vorschau: `docs/himmelstor_draufsicht.png` (Grundriss mit Namen), `docs/himmelstor_halbkreis.png` (alle sieben gesetzt, Statuen nur angedeutet).

**Das Ritual (TO3).** Hinter jedem Sockel steht eine **Feuerschale** (Sandsteinpfosten mit Lagerfeuer), Michaels zwei Schalen stehen oben auf den Strebepfeilern neben dem Portal. Jede eingesetzte Statue entzündet ihre Schale. Ab der vierten Statue steigen Lichtfunken im Rahmen auf, ab der sechsten flackert die Portalfläche.

Mit der siebten Statue beginnt das Ritual (gut 10 Sekunden):

1. Für alle Spieler in der Nähe (96 Blöcke) wird der Himmel in 3 Sekunden zur Mitternacht dunkel, Lichtfäden ziehen von den Schalen zum Portal.
2. Drei tiefe Glockenschläge.
3. Ein Blitz über dem Bogen, das Portal öffnet sich.
4. Danach hellt der Himmel wieder auf (nur bei den Spielern, die echte Tageszeit bleibt unberührt).

Während des Rituals nimmt kein Sockel etwas an. Die Feuerschalen lassen sich nicht von Hand löschen oder anzünden, gelöschte Schalen gehen nach 2 Sekunden von selbst wieder an.

**Höllentor unverändert.** Es behält seine 3 Sockel und entsteht wie bisher beim ersten Start. Das 7er-Höllentor kommt mit Behemoth im Nether (Phase 5, NE6).

**`/fr give totemset engel`** gibt jetzt auch die Statue des Michael dazu (alle 7 fürs Tor).

## Testbefehle

- `/fr gate heaven` – Zustand: „noch nicht festgelegt“, bis eine Karte entsteht
- `/fr give map heaven` – erste Karte: legt das Tor fest (in der Konsole steht wo)
- `/fr gate tp heaven` – hin (die Insel baut sich beim Ankommen)
- `/fr give totemset engel` – alle 7 Statuen
- `/fr gate build heaven` – Tor nördlich von dir bauen (ohne Bettenprüfung)
- `/fr gate reset heaven` – zu, Sockel leer, Schalen aus

## Einstellungen (config.yml)

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `gates.bed-distance` | 500 | Himmelstor mindestens so weit von jedem Bett (0 = egal) |

## Technisches

- `GateData.placed`: Lage festgelegt. `GateManager.ensurePlaced` wird von `map()` aufgerufen. Ältere `gates.json` mit gebautem Tor gelten als festgelegt.
- `GateBuilder`: Himmelstor Bauplan 6, Insel 16 × 17 (vorher 12 × 16), `HEAVEN_PEDESTALS` (7), `HEAVEN_BOWLS`, `slotVariant`, `pedestalYaw`, `heavenPedestals` (Sockelplatten, Schilder, Feuerschalen), `plazaFloor`. Schilder und Schalen sind geschützt.
- `GateManager`: Sockelzahl je Tor statt fest 3, feste Figur je Sockel, Feuerschalen (`updateBowls`), Ritual (`startRitual`, `tickRituals`, `setPlayerTime`). Wird der Server mitten im Ritual beendet, öffnet das Tor beim nächsten Abschluss trotzdem.

## Geprüft

- Gegen die echte Paper-API übersetzt (die unveränderten 0.27-Quellen ergeben dabei byte-gleich deine 0.27-Jar).
- Die Insel wurde mit dem echten `GateBuilder`-Code in einer nachgebauten Welt erzeugt und als Bild geprüft: alle 7 Sockel, Schilder und Schalen stehen, der Weg führt durch die Lücke.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Steht das Himmelstor vor der ersten Karte nirgends, und taucht es nach `/fr give map heaven` weit weg von deinem Bett auf?
2. Gefällt dir der Halbkreis, sind die Schilder lesbar, blicken die Statuen zur Mitte?
3. Lehnt ein Sockel die falsche Figur ab? Gehen die Schalen an?
4. Ritual: Wird es dunkel, läuten die Glocken, öffnet sich das Portal, wird es wieder hell?

## Offen (bitte entscheiden)

- **Niederlage bei Ophaniel:** Bisher zerfallen dann alle Statuen im Tor. Das wären jetzt sieben, darunter Michael, den es nur einmal pro Kloster gibt. Bleibt das so (nächstes Kloster suchen), oder soll z. B. Michaels Statue stehen bleiben?
