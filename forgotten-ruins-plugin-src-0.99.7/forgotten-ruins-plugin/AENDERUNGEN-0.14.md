# Forgotten Ruins 0.14.0 – Änderungen

Paper 26.3 · Stand 22.10.2026 · baut auf **0.13.0** auf
Umgesetzt aus der Roadmap: **Paket F** (B1, Ophaniel: Flughöhen-System).

## Beim Update beachten

- Nur das Plugin-Jar tauschen. Welten, `config.yml` und Ressourcenpaket bleiben unverändert.
- Neue Werte unter `bosses.ophaniel.flight` in der `balance.yml`. Fehlen sie in einer bestehenden Datei, gelten die Standardwerte.
- Ein laufender Ophaniel übernimmt die neue Steuerung beim nächsten Erscheinen (nach einer Welle oder einem Neustart des Kampfs).

## B1 · Ophaniel fliegt

### In der Luft

- Ophaniel schwebt normal **9,5 Blöcke** hoch (Ringmitte). Die Ringe reichen bis 6,9 Blöcke herab. Mit dem Schwert kommt man auch im Sprung nicht heran, mit Bogen, Armbrust und Dreizack schon.
- In der Luft bleibt er über dem Mittelschiff, damit die Ringe nicht in die Pfeiler ragen.
- **Aus der Luft:** Leuchtkugeln, Lichtsäulen, Schutzwirbel und **Blick des Wächters**. Beim Blick sinkt er nicht mehr ab. Der Strahl ist so geneigt, dass er das Ziel auf Brusthöhe trifft, und streicht dann in dieser Entfernung im Bogen über den Boden. Wer näher herangeht oder weiter weg bleibt, ist sicher.
- Die regelmäßigen Teleports landen immer in der Luft.

### Am Boden

**Heilige Druckwelle:**

1. Kurzes Leuchten in der Luft.
2. Teleport genau **über das Ziel**.
3. Er hängt 0,8 s dort. Ein goldener Kreis am Boden zeigt, wo er einschlagen wird.
4. Er **stürzt** schnell herab.
5. Wer direkt darunter steht, nimmt Aufprallschaden (3 Herzen) und wird weggestoßen. Aus dem Aufprall läuft die bekannte Welle (überspringen oder Abstand halten).
6. Er bleibt **1,5 s unten**. In dieser Zeit ist er mit dem Schwert erreichbar.
7. Danach steigt er wieder auf.

**Das Rad löst sich:** Er sinkt zum Boden, wirft das Rad, wartet, bis es zurück ist, bleibt kurz unten und steigt dann wieder auf.

### Alle Augen öffnen sich (Phase 3)

- Ablauf wie bisher: Vorwarnung, dann leuchten alle Augen. Wer hinsieht, nimmt Schaden und wird geblendet.
- **Neu:** Während niemand hinsehen darf, sinkt er zu einem zufälligen Spieler hinab. Am Ende setzt er von dort **sofort** einen Bodenangriff ein, zufällig die Druckwelle (direkt aus dem Stand) oder das Rad.
- Wer weggesehen hat, merkt erst beim Hinsehen, dass er schon neben ihm steht.

### Nach 5 Herzen weg

- Hat er seit dem letzten Ausweichen **10 Leben (5 Herzen)** Schaden genommen, teleportiert er sich im nächsten Tick weg, hinauf in die Luft. Ein laufender Bodenangriff wird dabei abgebrochen, ein fliegendes Rad kehrt zu ihm zurück.
- Ein Bodenangriff ist damit ein Fenster für höchstens 5 Herzen Nahkampfschaden.
- Leuchtkugeln und Lichtsäulen laufen dabei weiter.

## Werte (balance.yml → bosses.ophaniel)

| Wert | Standard | Bedeutung |
|---|---|---|
| `hover-height` | 2.8 | Ringmitte bei Bodenangriffen |
| `flight.air-height` | 9.5 | Ringmitte in der Luft. Unter etwa 8.5 erreicht man ihn im Sprung mit dem Schwert |
| `flight.air-half-width` | 6 | Luftraum über dem Mittelschiff |
| `flight.climb-speed` | 0.22 | Steigen und Sinken je Tick |
| `flight.fall-speed` | 1.1 | Sturz bei der Druckwelle je Tick |
| `flight.wave-warn-ticks` | 16 | Hängen über dem Ziel vor dem Sturz |
| `flight.impact-damage` | 6 | Schaden direkt unter dem Aufprall |
| `flight.ground-seconds` | 1.5 | unten nach der Druckwelle (beim Rad die Hälfte) |
| `flight.evade-damage` | 10 | Schaden bis zum Wegteleportieren |

Test: `/fr test boss ophaniel`, dann `/fr boss attack druckwelle | rad | augen | blick`.

## Nicht im Spiel getestet

Kompiliert gegen die Paper-API-Quellen. Geprüft ohne Server: Der Luftraum über dem Mittelschiff ist in den Höhen 4–16 frei (die Pfeiler stehen erst bei |x| = 10). Im Spiel bitte prüfen:

1. In der Luft ist er mit dem Schwert nicht erreichbar, mit dem Bogen schon.
2. Druckwelle: Schatten, Sturz, Welle, kurzes Fenster am Boden.
3. „Alle Augen“ endet mit einem Bodenangriff direkt neben einem Spieler.
4. Nach 5 Herzen Treffern verschwindet er nach oben.
5. Der Blick des Wächters trifft aus der Luft.
