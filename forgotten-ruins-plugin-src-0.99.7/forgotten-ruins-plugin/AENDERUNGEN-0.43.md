# Forgotten Ruins 0.43.0 – Phase 6, Schritt 1: das Codex-Buch

Stand 01.11.2026 · baut auf **0.42.1** auf. **Ressourcenpaket geändert** (Bild des Codex und Texte), der Server schickt
es beim Betreten neu. **Keine neue Welt nötig.**

Erster Schritt des Codex (CO1): Jeder Spieler bekommt ein eigenes Buch. Seiten zum Finden kommen in Schritt 2, die
Aufgabenseite in Schritt 3.

> **Korrektur (01.11., 21 Uhr):** Das erste Jar von 0.43.0 startete nicht („Could not run 'datapack_discovery'“,
> NullPointerException im Bootstrap). Beim Packen fehlten die Ordner-Einträge, deshalb fand das Plugin seinen
> Ordner `datapack/` nicht. Das neue Jar hat dieselben Einträge wie 0.42.1, der Code ist unverändert.

## Das Buch

- **Beim ersten Betreten** des Servers liegt der *Codex der vergessenen Ruinen* im Inventar, mit Meldung und Klang.
  Wer schon einmal da war, bekommt ihn beim nächsten Betreten.
- **Rechtsklick** öffnet ihn. Auf Truhen, Türen usw. geht der Klick wie gewohnt an den Block; mit Schleichen öffnet
  sich das Buch auch dort.
- **Inhalt:** Titelseite mit Name des Besitzers und einem kleinen Vers, Seite „Aufgaben“ (noch verborgen) und Seite
  „Inhalt“ mit *0 von 54 Seiten* und dem Hinweis, wo Himmels- und Höllenseiten zu finden sind.
- Der Inhalt steht **auf dem Server** (`plugins/ForgottenRuins/codex.json`), nicht im Item. Das Item ist nur der
  Schlüssel zum eigenen Codex. Geht es verloren, ist nichts vom Inhalt weg.

## Genau eines je Spieler, nur für den Besitzer

- **Nur der Besitzer** kann es öffnen. Andere sehen „Die Seiten bleiben dir verschlossen“.
- **Frei ablegbar:** auf den Boden, in Truhen, in Rahmen. **Andere Spieler und Mobs können es nicht aufheben.**
- Nimmt jemand anderes es aus einer Truhe, **entgleitet es ihm** nach spätestens einer Sekunde und kehrt zum
  Besitzer zurück (Kreativ und Zuschauer ausgenommen, zum Prüfen).
- **Je Besitzer gilt eine Kennung.** Ein altes Exemplar (nach `/fr codex give`) oder eine Kopie (z. B. per
  Mittelklick im Kreativmodus) zerfällt zu Staub.

## Unzerstörbar

- **Liegend:** brennt nicht, explodiert nicht, verschwindet nicht.
- **Lava:** schwimmt oben wie Netherit und kehrt sofort ins Inventar des Besitzers zurück.
- **Leere** (Ende, Himmel, unter der Welt): kehrt ebenfalls zurück.
- **Tod:** Der Codex fällt nicht, auch nicht beim Absturz aus dem Himmel. Nach dem Wiederbeleben ist er wieder im
  Inventar. Stirbt jemand mit einem fremden Codex, geht der an seinen Besitzer.
- Ist der Besitzer offline, bekommt er das Buch beim nächsten Betreten.
- Werkbank, Amboss, Schmiede, Händler: nichts davon nimmt den Codex an.

## Befehle (Admin)

| Befehl | Wirkung |
|---|---|
| `/fr codex` | Stand aller Spieler, die gerade online sind |
| `/fr codex info <spieler>` | Seiten, ob das Buch auf Rückgabe wartet, Kennung |
| `/fr codex give <spieler>` | neues Buch mit neuer Kennung, die Seiten bleiben; das alte zerfällt |
| `/fr codex reset <spieler>` | Seiten löschen und neues Buch geben (zum Testen) |
| `/fr codex view <spieler>` | den Codex eines Spielers selbst ansehen |

## Testen

1. Plugin und Ressourcenpaket tauschen, Server starten, betreten: Nach ca. 2 s liegt der Codex im Inventar.
2. Rechtsklick: drei Seiten (Titel, Aufgaben, Inhalt).
3. Fallen lassen und von einem zweiten Spieler (im Überlebensmodus) aufheben lassen: geht nicht.
4. In Lava werfen, in die Leere werfen: kehrt zurück, Meldung in der Aktionsleiste.
5. Sterben (ohne `keepInventory`): Codex liegt nicht bei der Beute, ist nach dem Wiederbeleben da.
6. Im Kreativmodus per Mittelklick kopieren und in den Überlebensmodus wechseln: die Kopie zerfällt.

## Technik

- Neues Paket `codex`: `CodexStore` (codex.json, je Spieler Kennung, Name, Seitenliste, wartet-Flag),
  `CodexBook` (Item und Buchinhalt), `CodexManager` (Ereignisse, Takt, Befehle).
- Item ist **Papier** mit Modell `forgotten_ruins:codex`, Markierung `item=codex` (`CustomItems.Type.CODEX`), Besitzer
  in `codex_owner`, Kennung in `item_id`. Dadurch greifen die bestehenden Sperren für Werkbank, Schmiede und Händler.
  Papier statt Buch, damit es nicht in Bücherregale, Zaubertische oder Pulte passt.
- Feuerfest über die Komponente `damage_resistant` (`#minecraft:is_fire`); liegend unverwundbar und ohne Ablaufzeit.
- Inhalt mit übersetzbaren Texten (`codex.forgotten_ruins.*`), deutsch und englisch.
- Ist `codex.json` nicht lesbar, wird sie nicht überschrieben, kein Buch zerfällt und niemand bekommt ein neues.
- `tools/gen_items.py`: Bild `codex` (Ochsenblut-Leder, goldene Ecken und Kreuz).
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt, ohne Fehler. Im Jar kommen nur die sechs Codex-Klassen
  dazu, im Ressourcenpaket drei Dateien (Bild, Modell, Item-Definition) und die Texte.

## Als Nächstes: Schritt 2 · Seiten

Seiten als Items in den Truhen (Altar 1, Friedhof 1, Kirche bis 2, Kloster bis 3), Himmelsseiten nur in der Oberwelt,
Höllenseiten nur im Nether, Eintragen mit Klang und Fortschritt je Thema. Dafür brauche ich die **finale Seitenliste
(CO4)**: Der Entwurf mit 54 Seiten steht in `ROADMAP-Vision.md`.
