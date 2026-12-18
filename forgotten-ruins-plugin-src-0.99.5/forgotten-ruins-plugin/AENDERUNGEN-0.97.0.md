# Forgotten Ruins 0.97.0 – Codex: Seiten-Symbole repariert · Latein-Titel · neue und korrigierte Reime

Stand 13.12.2026 · baut auf 0.96.0 auf · **Ressourcenpaket geändert** (Texte, Seitenbilder) · Datapack-Titel geändert ·
eine Java-Klasse geändert (`CodexPages`). Enthält deinen Editor-Export vom 13.12. (18:16).

## 1. Codex-Seiten als Item: kein lila-schwarzes Schachbrett mehr

Ursache: Die drei Bilder der Seiten (`codex_page`, `codex_page_heaven`, `codex_page_hell`) erzeugte nur
`gen_codex.py`. `gen_pack.py` löscht beim Neubau das ganze Ressourcenpaket und hat dieses Skript nie aufgerufen.
Seitdem fehlten Bild, Modell und Item-Definition. Betroffen waren auch die Symbole im Erfolge-Reiter „Codex“.

- Die drei Bilder sind wieder im Paket: Pergament mit rotem Siegel (Kapitel 1), hell mit Goldsiegel (2–4),
  angekohlt mit Blutsiegel (5–7).
- `gen_pack.py` ruft jetzt `gen_codex.images()` auf, damit sie beim nächsten Neubau nicht wieder verschwinden.

## 2. Alle Seitentitel auf Latein

| Seite | Titel | Seite | Titel |
|---|---|---|---|
| Ruinen | Ruinae | Altäre des Nether | Arae Mundi Inferi |
| Karten | Chartae | Kirchen des Nether | Ecclesiae Mundi Inferi |
| Statuen | Statuae | Klöster des Nether | Monasteria Mundi Inferi |
| Wurftrank des Zerfalls | Potio Corruptionis | Kleine Teufelsstatuen | Statuae Diabolorum Parvae |
| Totems | Simulacra | Mittlere Teufelsstatuen | Statuae Diabolorum Mediae |
| Heilige Glocke | Campana Sacra | Teufelstotems | Simulacra Diabolorum |
| Altäre der Oberwelt | Arae Mundi Superi | Blutsauger | Sanguisuga |
| Friedhöfe der Oberwelt | Coemeteria Mundi Superi | Beelzebubs Fliegen | Muscae Beelzebub |
| Kirchen der Oberwelt | Ecclesiae Mundi Superi | Leichte Axt des Teufels | Securis Diaboli Levis |
| Klöster der Oberwelt | Monasteria Mundi Superi | Die Hölle | Infernum |
| Kleine Engelsstatuen | Statuae Angelorum Parvae | Kolosseum der Hölle | Colosseum Inferni |
| Mittlere Engelsstatuen | Statuae Angelorum Mediae | Teufel | Diaboli |
| Engelstotems | Simulacra Angelorum | Herrscher der Unterwelt | Dominus Inferorum |
| Dämonenschlächter | Interfector Daemonum | Schädel des Satans | Calvaria Satanae |
| Schutz Gabriels | Tutela Gabrielis | Herz des Satans | Cor Satanae |
| Stumpfes Schwert des Engels | Gladius Angeli Hebes | Keule des Satans | Clava Satanae |
| Der Himmel | Caelum | Statue des Satans | Statua Satanae |
| Kathedrale des Himmels | Basilica Caeli | | |
| Engel | Angeli | | |
| Der Thronwächter | Custos Throni | | |
| Auge des Ophanim | Oculus Ophanim | | |
| Ring des Ophaniel | Anulus Ophanielis | | |
| Schwingen des Ophanim | Alae Ophanim | | |
| Statue des Ophaniel | Statua Ophanielis | | |

- **Figurenseiten** (Michael, die Engel, Behemoth, die Teufel) behalten ihre Namen, die sind schon die
  lateinischen Formen.
- **Die Items selbst heißen im Spiel weiter deutsch.** Item-Seiten zeigen bisher den Spielnamen des Items als Titel.
  Jetzt hat jede Item-Seite einen eigenen Titel (`codex.forgotten_ruins.page.<id>.title`).
- Gilt auch für die Erfolge im Reiter „Codex“ und den Namen des Seiten-Items („Codex-Seite: Cor Satanae“).
- Kapitelüberschriften bleiben deutsch.

## 3. Leere Seiten haben Reime

Altäre, Kirchen und Klöster des Nether sowie kleine und mittlere Teufelsstatuen. Gleiche Form wie die Gegenstücke
der Oberwelt (vier lange Zeilen, Paarreim). Inhalt: Satanistendorf und Beuteklau, Kirche kopfüber ohne Aufstieg,
Kerker mit Wächter, Kobolde an der Decke, die zurückkehren, Statuen mit Portalsperre, Beuteklau und echtem Teufel.
„Herrscher der Unterwelt“ ist weiter leer.

## 4. Item-Seiten an die Änderungen angepasst

| Seite | Was neu im Reim steckt |
|---|---|
| Stumpfes Schwert des Engels | Tiere und Dorfbewohner bekommen weniger Schaden, aber nicht gar keinen |
| Auge des Ophanim | Druckwelle (Rechtsklick), Teufelsstatuen erwachen schneller |
| Ring des Ophaniel | zweite Hand, kreist um den Träger, lenkt nur manche Geschosse ab, stärker mit dem Auge |
| Schwingen des Ophanim | Skin, am Amboss auf die Elytra gelegt |
| Schädel des Satans | Lava heilt, Schwimmen in Lava |
| Herz des Satans | wirkt je nach Erfahrungslevel |
| Keule des Satans | Magma-Riss, Sprungschlag mit Krater, stärker mit dem Herzen (statt Feuerschweif) |
| Statue des Satans | lockt Feinde an, die stehen bleiben; Tiere fliehen; Teufelstrophäen verstärken |

Die übrigen Item-Seiten (Zerfallstrank, Glocke, Dämonenschlächter, Schutz Gabriels, Blutsauger, Beelzebubs Fliegen,
Teufelsaxt, Statue des Ophaniel) passen noch und sind unverändert. Alle geänderten Reime passen auf eine Seite.

## 5. Titelseite

Dein Export hat nur zwei Vers-Zeilen (Latein). Die alten deutschen Zeilen 3 und 4 („wird Blatt für Blatt“,
„hier aufgemacht.“) standen noch in der Sprachdatei und wären darunter erschienen. Sie sind jetzt leer.

## 6. Codex-Editor

- Grundstand ist jetzt 0.97.0: alle Texte von oben, deine Vorgeschichte, Latein-Titel.
- **Titel von Item-Seiten sind im Editor änderbar** und werden exportiert. Figurennamen bleiben gesperrt.
- Export schreibt immer alle vier Vers-Zeilen (fehlende leer).
- Neuer Speicherplatz im Browser. Vom alten Stand übernimmt er nur Seiten, die du **nach** dem Export vom 13.12.
  noch geändert hast. Alles andere kommt aus dem neuen Grundstand.
- **Achtung:** Den alten Export (`codex-texte.json` vom 13.12.) nicht noch einmal öffnen. Sonst kommen die deutschen
  Titel und die alten Item-Reime zurück.
- Alte Fassung: `Archiv\Codex-Editor-0.96.html`.

## Hinweis Ⓟ

Fünf Figurenseiten sind laut Editor-Messung eine Zeile zu lang, die letzte Zeile wird abgeschnitten: Behemoth, Aym,
Amon, Focalor, Morax. Das sind deine Texte, ich habe sie nicht gekürzt. Bei „Teufel“ endet der Text mitten im Satz
(„Früher vertriebeen“).

## Bitte prüfen

1. Codex-Seite im Inventar und im Erfolge-Reiter „Codex“: Pergament statt lila-schwarz? Testseiten: `/fr codex page ruinen`,
   `/fr codex page auge`, `/fr codex page herz` (je eine Farbe)
2. Im Codex: Latein-Titel auf allen Seiten, Item-Namen im Inventar weiter deutsch?
3. Titelseite: nur die zwei lateinischen Zeilen?
4. Codex-Editor öffnen: neue Texte da, Titel der Item-Seiten änderbar?

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.96.0) bitte selbst löschen. Ressourcenpaket neu laden.

---

*Für Claude:* `CodexPages.item()` nutzt `page.<id>.title` statt `nameKey`. `gen_codex.py`: Item-Titel im Erfolg
= Seitentitel, Seitenzahl 55. Codex-Texte liegen in `tools/static/.../lang/de_de.json` (en_us: nur Titel). Editor:
`DATA.migrate` (alte Basis + Export je Seite) für den Übergang von `fr-codex-editor-v1`, `DATA.prologue` neu.
Kompiliert mit JDK 25 gegen paper-api 26.3 (nur `CodexPages`, Rest aus 0.96.0).
