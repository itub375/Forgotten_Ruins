# Forgotten Ruins 0.98.0 – Bugfixes: Kirche, Kloster, Statuen, Kreuzritter, Codex-Name

Stand 13.12.2026 · baut auf 0.97.0 auf · **Ressourcenpaket geändert** (Statuen-Modelle, Kreuzritter, Texte) ·
**Datapack geändert** (Kirche und Kloster neu gebaut) · **neue Welt nötig**, damit Kirche und Kloster neu entstehen.

## Kirche

1. **Schwebende Seelenfackeln:** Zwei Wandfackeln an der Wendeltreppe hingen an Stellen, an denen die Wand für die
   Ausgänge (Gruft, Katakomben) weggeschnitten war. Sie hängen jetzt an der Wand daneben. Beim täglichen Auffüllen setzt
   das Plugin heruntergefallene Fackeln nur noch dort, wo dahinter eine Wand ist.
2. **Falsch platzierte Treppen:** Das Plugin setzt Blöcke ohne Nachbar-Updates. Treppen blieben deshalb immer gerade,
   auch an den Ecken (Turmdach: an den Kanten sah man die Seiten der Stufen). Die Ecken haben jetzt die richtige Form
   (außen/innen), wie Minecraft sie selbst setzen würde.

## Figuren (Z-Fighting)

Viele Statuenteile bestehen aus mehreren Quadern, deren Außenflächen genau in derselben Ebene lagen (Haare und Kopf,
Flügel und Federlage, Rock und Oberkörper …). Dort flackerten beide Texturen. Die kleinere der beiden Flächen sitzt
jetzt 0,03 Pixel weiter außen. Texturen und Posen bleiben gleich.
Vorher 1658 solcher Stellen in 437 Modellen, jetzt 48 in 4 Modellen (nur Flügelfedern von Ophaniels Löwe).
Betrifft alle Engel, Teufel, kleinen Statuen, Diener, Michael, Behemoth, Satan und die Zuschauer.

## Kloster

1. **Schwebende Lianen nach der Generierung:** Wurden angeschnittene Bäume entfernt, blieben Lianen, die seitlich am
   Laub hingen, frei in der Luft. Jetzt fallen Lianen, hängende Wurzeln und hängendes Moos ohne Halt mit weg.
2. **Zaun an der Treppe:** Das Geländer um das Treppenloch in der Sakristei (Treppe zur Schatzkammer) ist weg.
3. **Glas hinten im Gebetsraum:** Die Fenster in der runden Apsis waren alle in Nord-Süd-Richtung gesetzt, auch wo die
   Mauer anders verläuft. Sie folgen jetzt der Rundung. Allgemein verbinden sich Scheiben jetzt mit Nachbarscheiben.
4. **Kerzen am kleinen Altar:** Die Seitenaltäre hatten eine untere Stufe als Platte, die Kerzen schwebten einen
   halben Block darüber. Die Platte ist jetzt eine obere Stufe.
5. **Gras als Boden im Durchgang:** Unter den Mauern lag noch das Gras des Geländes. In Türen und Mauerlöchern im
   Erdgeschoss liegt jetzt Steinboden.
6. **Schwebende Blöcke im eingestürzten Teil:** Bretter, Putzblöcke und Laub, die nur noch über eine Kante an etwas
   hingen, sind weg (12 feste, 9 lose Blöcke).

Außerdem: Zäune, Mauern und Treppenecken im ganzen Kloster haben die richtigen Verbindungen und Formen.

## Kreuzritter

1. **Aussehen näher am Dorfbewohner:** verschränkte Arme wie beim Dorfbewohner, der Codex steht aufrecht davor.
   Der hohe Stehkragen (die Seitenteile ragten bis über die Ohren und sahen aus wie erhobene Arme) ist jetzt ein
   niedriger Kragen um den Hals. Das rote Kreuz sitzt zusätzlich vorn auf dem Rock, weil der Codex die Brust verdeckt.
   Satanisten sind unverändert.
2. **Buchstand im Bücherhaus:** Der Stand sucht im ganzen Dorf ein Lesepult und steht daneben, mit derselben
   Blickrichtung. Die Kreuzritter erscheinen im Haus. Das Lesepult bleibt stehen (der Bibliothekar behält seine
   Arbeit). Gibt es im Dorf kein Bücherhaus, steht der Stand wie bisher am Dorfplatz. Das Plugin wartet dafür, bis alle
   Chunks des Dorfes geladen sind.

## Codex

Heißt jetzt **„Codex Fidei Oblitae“**: Gegenstand, Titelseite und Erfolge-Reiter.

## Bitte prüfen

1. Kirche: Fackeln an der Wendeltreppe (Ausgänge UG1 und UG2), Turmdach von außen. `/fr tp church`
2. Kloster: Apsis-Fenster, Seitenaltäre, Sakristei oben, Türen im EG, eingestürzter Ostflügel. `/fr tp monastery`
3. Statuen aus der Nähe: flackert noch etwas?
4. Kreuzritter: `/fr anhaenger kreuzritter` für das Aussehen. Für den Stand im Bücherhaus ein neues Dorf suchen
   (Chance 20 %). Im Log steht dann „… im Bücherhaus …“.
5. Codex: Name im Inventar und auf der Titelseite.

## Hinweise

- Den Codex-Editor habe ich nicht angefasst. Exportiert er die Titelseite (`title.1`), schreib dort „Codex Fidei
  Oblitae“, sonst kommt „Codex“ zurück.
- Ophaniels Löwenflügel haben noch 4 Modelle mit deckungsgleichen Federflächen (andere Bauweise). Bei Bedarf als
  Nächstes.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.97.0) bitte selbst löschen. Ressourcenpaket neu laden,
neue Welt.

---

*Für Claude:* neu `tools/fix_shapes.py` (Treppenformen, Scheiben/Zäune/Mauern, Wandfackeln, Stufen unter Kerzen),
aufgerufen am Ende von `build_church.py` und `build_monastery.py`. Kloster: `threshold()`,
`clear_ruin_leftovers(CZONE)`. `gen_pack.separate_coplanar()` in `part_model` (Offset `off` unverändert, deshalb ist
statues.json gleich; die Datei aus 0.97 bleibt, sie hat Michaels Wunden). Ressourcenpaket = Paket aus 0.97 plus
alles, was `gen_pack.py` neu schreibt (gen_pack allein erzeugt nicht alles). Nach den Bauskripten
`datapack/.../tags` und `.../worldgen` per git zurücksetzen (die Skripte überschreiben dort neuere Handänderungen).
`TreeCleaner` Phase 3 `dropHanging`. `Followers`: Dorf-Aufträge mit 11 Feldern, `tryLibrary`/`settleLibrary`.
Gebaut mit JDK 25 (Temurin) gegen paper-api 26.3.build.193.
