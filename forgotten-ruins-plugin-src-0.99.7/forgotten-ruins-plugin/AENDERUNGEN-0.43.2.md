# Forgotten Ruins 0.43.2 – Codex: große Kapitelseiten und Reime

Stand 01.11.2026 · baut auf **0.43.1** auf. **Ressourcenpaket geändert** (Texte und eine neue Schrift).
**Keine neue Welt nötig.**

## Kapitelseiten

Auf einer Kapitelseite steht jetzt **nur noch der Titel, groß und mittig**: „Kapitel 3“, solange das Kapitel
verdeckt ist, sonst der echte Titel („Gottes Welt“). Keine Liste und keine ??? mehr. Die Einträge folgen direkt
dahinter, jeder auf eigener Seite.

Die große Schrift ist die normale Minecraft-Schrift in 1,5-facher Größe (`font/title.json`, nutzt die Schriftgrafik
des Spiels, nichts kopiert). Lange Titel stehen auf zwei Zeilen mit Abstand („Verzweiflung / des Teufels“), damit
sich die großen Buchstaben nicht überlappen.

## Texte in Reimen

36 der 54 Einträge haben jetzt Verse, deutsch und englisch:

- **Figuren (14):** Engel und Teufel als kleine Gedichte, die deine Aussagen erzählen statt aufzählen. Die Teufel
  tragen je eine Todsünde, Behemoth die Völlerei.
- **Gegenstände und Verzauberungen (18, mit Engels- und Teufelstotems):** Die Verse deuten nur an, was das Item kann, ohne Zahlen. Beispiel
  Zerfallstrank: *„Wo Stein nicht weicht, / kein Hieb ihn reicht, / da wirf mich hin: / Der Stein wird dünn.“*
- **Allgemeines (4):** Ruinen, Karten, Statuen und Totems erklären das Grundprinzip, auch in Reimen.

**Kurze Zeilen:** Eine Buchzeile ist nur 114 Pixel breit (etwa 19 Zeichen). Längere Verse würden mitten im Vers
umbrechen und Seiten über 14 Zeilen hinausschieben. Deshalb sind alle Verse kurz und liedhaft, jede Zeile passt
rechnerisch in eine Buchzeile. Die längste Eintragsseite hat 13 von 14 Zeilen. Auch der Vers auf der Titelseite ist
gekürzt.

**Noch unbeschrieben (18):** die Lore-Seiten zu Strukturen, Statuen und Dimensionen (Altäre, Kirchen, Klöster je
Oberwelt und Nether, kleine und mittlere Statuen, Engel, Teufel, Himmel, Hölle, beide Kathedralen, Ophaniel,
Beelzebub). Dafür legen wir erst die Geschichte fest.

## Testen

1. Jar und Ressourcenpaket tauschen.
2. `/fr codex add <du> all`, Codex öffnen: Kapitelseiten zeigen nur den großen Titel, die Einträge haben Verse.
3. Bitte auf die **Umlaute** in den großen Titeln achten („Oberster Wächter“, „Welt der Sünder“, „Der böse Herr“).
   Sie kommen aus der Schriftgrafik des Spiels; falls dort ein falscher Buchstabe erscheint, sag Bescheid.
4. Prüfen, ob eine Verszeile doch umbricht (die Breite ist nachgerechnet, nicht im Spiel gemessen).

## Technik

- `CodexBook`: Kapitelseite = Titel in der Schrift `forgotten_ruins:title`; Übersichtslisten entfernt; Leerzeile vor
  „zurück“ entfernt.
- Neue Schrift `assets/forgotten_ruins/font/title.json` (auch in `tools/static`): Leerzeichen-Vorschub plus
  `minecraft:font/ascii.png` mit Höhe 12.
- Texte `codex.forgotten_ruins.chapter.big.*` mit festen Umbrüchen und Einrückung zum Zentrieren;
  `codex.forgotten_ruins.page.*.text` für 36 Einträge; `chapter.locked` entfällt.
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt, ohne Fehler; Jar mit allen Einträgen von 0.42.1.
