# Forgotten Ruins 0.44.0 – Codex: Seiten (CO2, KO6) und Aufgaben mit Erfolgen (CO3)

## Seiten als Gegenstand (CO2)

- **Codex-Seite** (Papier mit eigenem Bild): Name „Codex-Seite: *Titel*“, darunter nur „Kapitel N“. Drei Bilder:
  Kapitel 1 vergilbt mit rotem Siegel, Kapitel 2–4 hell mit Goldsiegel, Kapitel 5–7 angekohlt mit Blutsiegel.
- Gehört niemandem, stapelt (bis 16), lässt sich tauschen. Werkbank, Kartentisch und Händler nehmen sie nicht.
- **Rechtsklick** trägt sie ins eigene Buch ein: Klang, Funken, Meldung „„Focalor“ steht jetzt in deinem Codex“ und
  die Seite ist verbraucht. Steht sie schon drin, bleibt sie im Inventar (zum Weitergeben).

### Fundorte

| Ort | Seiten je Ort | wie |
|---|---|---|
| Altar | höchstens 1 | jede Truhe 50 %, solange das Maximum nicht erreicht ist |
| Friedhof | höchstens 1 | wie oben |
| Kirche | höchstens 2 | über alle Ebenen zusammen |
| Kloster | 1–3 | **auf den Pulten im Scriptorium** (KO6), nicht in den Truhen |
| Michael / Behemoth | Schwert- bzw. Axt-Seite | in der Belohnungstruhe |
| Ophaniel / Beelzebub | die 4 Seiten ihrer Belohnungen | in der Belohnungstruhe |

- Fundregeln wie festgelegt: Kapitel 1 überall, Himmelsseiten nur in der Oberwelt, Höllenseiten nur im Nether,
  Michael nur im Kloster, Behemoth nur im Nether-Kloster, Kapitel 3/4 bzw. 6/7 erst, wenn auf dem Server Michael
  bzw. Behemoth besiegt ist.
- Seiten, die der Öffnende noch nicht hat, kommen 3-mal so oft (`codex.pages.unknown-weight`). Die Seite selbst
  ist trotzdem für alle gleich.
- Alle Werte in `balance.yml` unter `codex.pages`. Ohne `sites.daily-refill` gelten die Höchstzahlen je Ort.

### Scriptorium (KO6)

Sobald ein Spieler zum ersten Mal in die Nähe eines Klosters kommt, liegen auf 1–3 der 14 Pulte im Schreibsaal
Bücher. Rechtsklick auf ein belegtes Pult: Die Seite wird erst jetzt ausgewürfelt (nach Michael also auch
Kapitel 3/4) und kommt ins Inventar, das Pult ist danach leer. Das Buch lässt sich nicht als Buch nehmen; wird das
Pult abgebaut oder gesprengt, fällt statt des Buchs eine echte Seite. Gilt auch für das Nether-Kloster.

### Erfolge für Seiten

Neuer Reiter **„Codex“**: je Kapitel ein Erfolg (Titel verborgen, bis man eine Seite daraus hat), je Seite einer
(benannt nach dem Thema, z. B. „Focalor“) und **„Vollständiger Codex“** für alle 54.

## Aufgaben mit Erfolgen (CO3, deine Liste vom 02.11.)

Neuer Reiter **„Forgotten Ruins“** mit deinen Erfolgen (Funde, Michael/Behemoth/Ophaniel/Beelzebub, Engels- und
Teufelsstatuen einzeln und komplett). Der Nether-Teil ist verborgen, bis man ihn erreicht.

Im Codex steht die Aufgabenliste: erst nur **„Finde eine Ruine“**, danach **Oberwelt**, und ab der ersten
Nether-Ruine eine eigene Seite **Nether**. Erledigte Aufgaben sind abgehakt und durchgestrichen, Zähler laufen mit
(„Sammle alle Statuen der Engel (2/6)“). Passt eine Liste nicht auf eine Seite, geht sie auf der nächsten weiter.

- **Wann eine Aufgabe erscheint**, genau nach deiner Liste (z. B. Friedhof nach dem Altar oder sofort, wenn der
  Friedhof der erste Fund war). Die Nether-Liste ist gleich aufgebaut.
- **Erfüllt zählt sofort**, auch bevor die Aufgabe im Buch steht. Erscheint sie, ist sie schon abgehakt.
- **XP** beim Abhaken (sichtbar und erfüllt), mit Meldung „Aufgabe erfüllt: … (+100 XP)“. Rang 1 Funde 50,
  Rang 2 Statuen sammeln und Mini-Bosse 100, Rang 3 Tor finden/öffnen 200, Rang 4 Kathedrale und Diener 400,
  Rang 5 große Bosse 800 (`codex.tasks.xp` und `xp-factor`).
- **Neue Aufgabe** im Buch: kurze Meldung in der Aktionsleiste mit Blätterklang.

### Woran die Aufgaben hängen

| Aufgabe | erfüllt, wenn |
|---|---|
| Finde Altar/Friedhof/Kirche/Kloster (auch Nether) | bis 12 Blöcke an die Struktur heran (Fund-Erfolg) |
| Sammle alle Statuen | jede der 6 Figuren einmal als Trophäe im Inventar (Michael/Behemoth zählen nicht) |
| Besiege Michael / Behemoth / Ophaniel / Beelzebub | beim Sieg in der Halle bzw. in Reichweite der Bossleiste |
| Finde die Treppe zum Himmel / den Höllenschlund | bis 24 Blöcke an das gebaute Tor heran |
| Schließe die Tore auf / Öffne den Schlund (n/7) | Tor offen; Zähler = besetzte Sockel |
| Begebe dich zur Kathedrale | auf Vorplatz, Treppe oder in der Kathedrale |
| Besiege die Engel / Teufel (n/5) | Kathedralentore offen; Zähler = gemeinsamer Zähler der Diener |

## Neue Befehle (Admin)

| Befehl | Wirkung |
|---|---|
| `/fr codex page <seite>` | Codex-Seite als Item geben |
| `/fr codex scriptorium` | Pulte im nächsten Kloster neu belegen |
| `/fr codex tasks <spieler>` | Stand aller Aufgaben, XP und Merker |
| `/fr codex tasks <spieler> reset` | Aufgaben, Merker und alle Ruinen-Erfolge zurücksetzen |
| `/fr codex reset <spieler>` | nimmt jetzt auch die Seiten-Erfolge zurück |

## Testen

1. Jar und Ressourcenpaket tauschen, neue Welt.
2. `/fr codex page focalor` → Rechtsklick: Meldung, Toast „Focalor“, Reiter „Codex“ zeigt Kapitel 6. Zweite
   gleiche Seite: bleibt im Inventar.
3. Altar suchen: Toast „Auf den Spuren eines Glaubens“, Codex zeigt „Finde eine Ruine“ abgehakt, darunter
   Oberwelt mit „Finde einen Altar“ abgehakt (+50 XP) und „Finde einen Friedhof“ offen.
4. Mit einer Kirche als erstem Fund (neuer Spieler oder `/fr codex tasks <du> reset`): Altar und Kirche stehen da,
   die Kirche abgehakt, danach erscheint das Kloster.
5. Altar-/Kirchentruhen öffnen: ab und zu eine Seite. Kloster: 1–3 Pulte mit Buch im Schreibsaal.
6. Nether-Altar: Nether-Seite im Codex erscheint, Erfolg „Reste des Bösen“.
7. Mit `/fr codex tasks <du>` lässt sich jederzeit nachsehen, was erfüllt und was noch verborgen ist.

## Technik

- Neu im Paket `codex`: `PageItems` (Seite, Pult-Buch), `CodexLoot` (Truhen, Boss-Truhen, Scriptorium),
  `CodexTasks` (Erkennung, Bedingungen, XP, Buchseiten), `Advancements` (vergeben/abfragen).
- `CustomItems.Type`: `CODEX_PAGE`, `SCRIPTORIUM_PAGE`. `SiteData`: `codexPages`, `scriptoriumStocked` (beim
  Nachfüllen zurückgesetzt). `Site.lecterns()` aus dem Bauplan.
- Haken: `RuinLoot.setCodex`, `RewardManager.setExtra`, `SiteManager.miniBossDefeated`, `BossManager.onWin`.
- `codex.json` je Spieler zusätzlich: `tasksDone`, `tasksPaid`, `tasksSeen`, `flags`, `firstOverworld`, `firstNether`.
- Erfolge im Datapack unter `advancement/ruins/` (26) und `advancement/codex/` (63), alle `minecraft:impossible`,
  erzeugt mit `tools/gen_codex.py` (dort auch Texte und Seiten-Bilder).
- **Nicht übersetzt:** In dieser Sitzung war die Paper-API nicht erreichbar. Syntax geprüft, aber noch nicht gegen
  die API gebaut.
