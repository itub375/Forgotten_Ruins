# Forgotten Ruins 0.43.1 – Codex: Kapitel und Seitenliste

Stand 01.11.2026 · baut auf **0.43.0** auf. **Ressourcenpaket geändert** (Texte), der Server schickt es neu.
**Keine neue Welt nötig.** Bestehende Codex-Bücher heißen sofort „Codex“ und zeigen den neuen Aufbau.

## Änderungen am Buch

- **Name:** nur noch **„Codex“** (Item, Buchtitel, Titelseite).
- **Seite 2 · Aufgaben:** die erste Aufgabe steht da: **○ Finde eine Ruine**. Abhaken und weitere Aufgaben kommen
  mit Schritt 3.
- **Seite 3 · Inhalt:** nichts mehr über Himmel und Hölle. Es steht nur da, wie viele der 54 Seiten man hat, dazu die
  sieben Kapitel. Ein Kapitel heißt **„Kapitel 3“**, bis man mindestens einen Eintrag daraus hat; dann steht der echte
  Titel da („3. Gottes Welt“). Jede Zeile ist anklickbar und springt zum Kapitel.

## Kapitel im Buch

Hinter dem Inhalt folgt jedes Kapitel mit einer eigenen Seite:

- **Verdeckt:** „Kapitel 5 – Noch ist hier nichts verzeichnet.“
- **Offen:** Kapitelnummer, Titel und die Liste der Einträge. Gefundene stehen mit Namen da und sind anklickbar,
  fehlende als **???**. Kapitel mit mehr als 6 Einträgen bekommen eine zweite Übersichtsseite.
- Dahinter die gefundenen Einträge, je einer pro Seite, mit „‹ zurück zu Kapitel N“.

Mit allen 54 Einträgen hat das Buch 68 Seiten (Grenze: 100). Keine Seite läuft über die 14 Zeilen hinaus, offline
geprüft.

## Die Seitenliste (CO4, festgelegt)

| Kapitel | Einträge |
|---|---|
| **1 · Die Ruinen** | Ruinen · Karten · Statuen · Wurftrank des Zerfalls · Totems · Heilige Glocke |
| **2 · Glauben Gottes** | Altäre, Kirchen, Klöster der Oberwelt · Kleine und Mittlere Engelsstatuen · Engelstotems · Dämonenschlächter · Schutz Gabriels · Michael · Stumpfes Schwert des Engels |
| **3 · Gottes Welt** | Der Himmel · Kathedrale des Himmels · Engel · Uriel · Azrael · Jophiel · Raphael · Gabriel · Camael |
| **4 · Oberster Wächter** | Ophaniel, Wächter des Thronwagens · Auge des Ophanim · Ring des Ophaniel · Schwingen des Ophanim · Statue des Ophaniel |
| **5 · Verzweiflung des Teufels** | Altäre, Kirchen, Klöster des Nether · Kleine und Mittlere Teufelsstatuen · Teufelstotems · Blutsauger · Beelzebubs Fliegen · Behemoth · Leichte Axt des Teufels |
| **6 · Welt der Sünder** | Die Hölle · Kathedrale der Hölle · Teufel · Asmoday · Aym · Amon · Focalor · Morax · Malphas |
| **7 · Der böse Herr** | Beelzebub, Herr der Fliegen · Schädel, Herz, Schwert und Statue des Beelzebub |

Namen von Gegenständen und Verzauberungen sind die aus dem Spiel (z. B. „Auge des Ophanim“, „Schutz Gabriels“). Die
Figurenseiten nehmen den Namen aus `balance.yml` (`names`): Wird Asmoday umbenannt, ändert sich auch die Seite.

**Texte:** Die Figuren haben ihre Texte aus deinen Beschreibungen (Engel mit ihren Aufgaben, Teufel mit den sieben
Todsünden: Wollust, Neid, Zorn, Hochmut, Trägheit, Habgier und Behemoth als Völlerei). Alle anderen Einträge zeigen
vorerst „Diese Seite ist noch unbeschrieben.“ (Schritt 5).

## Fundregeln (wirken ab Schritt 2)

Schon im Code hinterlegt, damit Schritt 2 sie nur noch anwenden muss:

| Regel | Einträge |
|---|---|
| überall (Oberwelt und Nether, alle Strukturen) | Kapitel 1 |
| nur Oberwelt | Kapitel 2–4 |
| nur Nether | Kapitel 5–7 |
| nur im Kloster | Michael |
| Truhe von Michael | Stumpfes Schwert des Engels |
| erst nach dem Sieg über Michael | Kapitel 3, Ophaniel |
| Truhe von Ophaniel | Rest von Kapitel 4 |
| nur im Nether-Kloster | Behemoth |
| Truhe von Behemoth | Leichte Axt des Teufels |
| erst nach dem Sieg über Behemoth | Kapitel 6, Beelzebub |
| Truhe von Beelzebub | Rest von Kapitel 7 |

## Neuer Testbefehl

`/fr codex add <spieler> <seite|kapitel1–7|all>` trägt Seiten direkt ein, bis Schritt 2 sie in die Truhen legt.
Beispiele: `/fr codex add Patrick kapitel1`, `/fr codex add Patrick uriel`, `/fr codex add Patrick all`.
Zurück auf leer mit `/fr codex reset <spieler>`.

## Testen

1. Jar und Ressourcenpaket tauschen, Server starten. Der Codex heißt „Codex“.
2. Öffnen: Seite 2 zeigt „Finde eine Ruine“, Seite 3 nur „0 von 54 Seiten“ und „Kapitel 1“ bis „Kapitel 7“.
3. `/fr codex add <du> kapitel1`: Im Inhalt steht jetzt „1. Die Ruinen“, Klick springt zum Kapitel, von dort zu den
   Einträgen und zurück.
4. `/fr codex add <du> all`: alle Kapitel offen, Figurenseiten mit Texten.

## Technik

- Neu `CodexPages`: 7 Kapitel, 54 Einträge mit Kapitel, Fundregel (`Gate`), Titel und Textschlüssel.
- `CodexBook.content()` baut in zwei Durchgängen (erst Seitenzahlen, dann Seiten), damit Klicks auf die richtige
  Seite springen (`ClickEvent.changePage`).
- `CodexStore.addPage()`, `CodexManager.addForTest()`, `/fr codex add`.
- Texte unter `codex.forgotten_ruins.*`, deutsch und englisch; drei alte Schlüssel entfernt (Himmel/Hölle im Inhalt).
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt, ohne Fehler; Jar mit allen Einträgen von 0.42.1 plus
  den Codex-Klassen (die Ordner-Einträge aus der 0.43.0-Korrektur sind drin).
