# Forgotten Ruins 0.99.2 – Bugliste vom 13.12.: Kirche, Kloster, Friedhof, Bosse, Anhänger, Festung

Stand 14.12.2026 · baut auf 0.99.1 auf · Ressourcenpaket unverändert · **Datapack geändert** (neue Vorlagen für Kirche,
Kloster, Friedhof und Festung, zwei neue Beutetabellen) · **neue Welt nötig**.

## Kirche

- **Schwebende Skelettköpfe:** In den Wandnischen von UG1 lagen Köpfe auf Köpfen oder auf Kerzen (beides ist nur halb so
  hoch, der obere Kopf schwebte). Allgemeine Regel beim Bauen: Kopf oder Kerze auf einem Kopf, einer Kerze, Spinnennetz,
  Teppich, Kette oder Laterne fliegt raus. In der Kirche waren es 8 Köpfe, im Kloster keine.

## Kloster

1. **Gartentore:** In den drei Lücken des Gartenzauns vor dem Wirtschaftsflügel stehen jetzt Fichtenholz-Zauntore.
2. **Anschluss Seitenhaus → Hauptbau:** Zwei Dächer fielen zur Mauer des Nachbarbaus hin ab, dadurch entstand eine
   schmale Rinne bzw. ein Spalt (der „Gang“ auf dem Bild):
   - Westbau an der Kirchenmauer: Das Dach läuft jetzt mit dem First bis an die Kirche (kein Walm mehr auf der Nordseite).
   - Wirtschaftsflügel am Westflügel des Konvents: dasselbe am Ostende.
3. **Brunnen:** Die Mauerpfeiler in der Mitte stehen im Wasser und sind jetzt geflutet (waterlogged).
4. **Mehr Einrichtung:** Zellen (Ost oben), Gästezimmer (West oben) und die Zellen im Süden bekommen je einen Tisch
   (Zaun + Druckplatte) mit Hocker und abwechselnd eine Truhe oder ein Fass. Dazu eingerichtet: Truhenkammer (SW-Ecke oben,
   2 Truhen, Fässer, Tisch), Kleiderkammer (NO-Ecke oben, Fässer, Truhe, Wollballen) und der Schatzkammer-Vorraum (2 Truhen,
   2 Tische, Fässer). Insgesamt 15 neue Truhen. **Keine echten Betten** – ein Bett im Ort schaltet nach der Bett-Regel das
   Wiedererscheinen der Statuen ab. Die Schlafplätze bleiben die Strohbetten (Heu + Wolle).
5. **Fässer und einfache Truhen gefüllt:** Fässer im Kloster bekommen `forgotten_monastery_barrel` (Kerzen, Weizen, Brot,
   Kartoffeln, Papier, Faden …), die neuen Zimmertruhen `forgotten_monastery_room` (Kerzen, Papier, Bücher, Federn, Brot,
   Wolle …). Beide ohne Extras (keine Karten, Codex-Seiten, Tränke). Beim Nachfüllen neu.
6. **Mehr Codex-Seiten:** Das Kloster legt jetzt auch Seiten in Truhen (bis zu 3 je Kloster, oben und im Labyrinth),
   dazu im Scriptorium 2–4 statt 1–3. Einstellbar in `balance.yml` unter `codex.pages.max-per-site.monastery` und
   `codex.pages.scriptorium`.
7. **Fenster der Apsis (Gebetsraum):** Die beiden Fenster an den Schrägen der Rundung waren einzelne Scheiben in einer Ecke.
   Jetzt wie auf deinem Bild: zwei Spalten volles Glas über die ganze Stufe (hellblau und klar), unten und oben gelbes
   Buntglas.

## Friedhof (Pestgrube)

1. **Holzkreuze:** Die Falltür hing seitlich neben dem Pfosten. Jetzt sind die Kreuze ganz aus Zaun: Pfosten 4 hoch,
   Querbalken links und rechts. Abstand der Reihe deshalb 3 statt 2.
2. **Fliegende Blätter:** Die Laubreste am toten Baum saßen schräg neben den Ästen. Jetzt nur direkt auf den Astenden.
3. **Käfig:** Die Eisengitter verbinden sich nur noch untereinander (vorher standen nach außen Stummel ab).

## Treppen allgemein (Kirche, Kloster)

Beim Bauen wird jetzt jeder begehbare Treppenlauf geprüft: Endet die letzte Stufe vor einem Block, auf den man springen
müsste, wird dort die fehlende Stufe gesetzt; beginnt ein Lauf einen ganzen Block über dem Boden, kommt unten eine
Stufe dazu. Dächer und Schutt sind ausgenommen. Im Kloster waren es 14 Stellen (Keller, Labyrinth, Ostflügel), in der
Kirche keine. Die Treppen in Kathedrale, Kolosseum und Festung entstehen anders; dort hilft mir ein Ort mit Koordinaten.

## Bosse

1. **Mehrspieler-Skalierung:** Bei Michael und Behemoth wurde der Waffenschaden nach der Skalierung neu gesetzt, damit
   war sie wirkungslos. Jetzt rechnen alle vier Bosse die Skalierung als letzten Schritt (Satan und Ophaniel in der
   Phasenprüfung, Michael/Behemoth nach dem Waffenschaden). Neu: Die Lebensleiste zeigt bei mehreren Spielern z. B.
   „– 2 Spieler: Leben ×1,5“ (Mini-Bosse ×1,25). Gezählt werden Spieler im Überleben- oder Abenteuermodus.
2. **Ophaniels Diener:** Die Anzahl ist im Code nach Spielerzahl gerechnet (Wellen und betende Engel); beim Test bitte
   auf Leiste/Titel achten: Steht dort die richtige Spielerzahl, aber zu wenige Engel, bitte melden.
3. **Diener von draußen bleiben draußen:** Diener, die im Himmel außerhalb erscheinen, jagen keine Spieler in der
   Kathedrale. Läuft trotzdem einer hinein, steht er sofort wieder an seiner letzten Stelle draußen.
4. **Michael-Kampf:** Kein Text „Zerfall: … Statue(n) verwundbar“ mehr, wenn der Trank Michael bzw. Behemoth trifft.

## Anhänger

- **Kreuzritter** sind jetzt genau so groß wie Dorfbewohner (Minecraft zeichnet Dorfbewohner mit 0,9375; die Figur
  hatte Maßstab 1). Kopf und Körper haben schon die Maße des Dorfbewohners. Es bleibt ein Dorfbewohner mit Beruf. Nur das
  Aussehen ist eine eigene Figur, weil Minecraft keine neuen Berufe mit eigener Textur zulässt (ein Berufs-Skin im
  Ressourcenpaket würde alle Dorfbewohner dieses Berufs umfärben). Satanisten unverändert.

## Festung (Bastion)

- Die Truhe auf der Wendeltreppe (Zelle in Turm C) ist weg. Allgemein: Truhen auf oder direkt neben einer Stufe der
  Wendeltreppen werden nicht mehr gesetzt (26 statt 27 Truhen).

## Bitte prüfen

1. Kirche UG1: keine schwebenden Köpfe in den Nischen.
2. Kloster: Tore im Gartenzaun, Dach Westbau/Kirche und Wirtschaftsflügel/Konvent ohne Spalt, Brunnenpfeiler, Zimmer,
   Fässer gefüllt, Apsis-Fenster – entspricht es deinem Bild? Treppen in den Kellern ohne Sprung.
3. Friedhof (Pestgrube): Kreuze, Laub am toten Baum, Käfig.
4. Zu zweit: Lebensleiste zeigt „2 Spieler“, Michael/Ophaniel halten spürbar länger, Wellen größer.
5. Himmel: Diener von draußen folgen nicht in die Kathedrale.
6. Kreuzritter neben einem Dorfbewohner gleich groß.

## Einspielen

`FR-einspielen.bat` starten. Die neue JAR liegt schon in `D:\MC-test\plugins`; die alte 0.99.1 dort bitte löschen
(oder das Skript machen lassen).

*Für Claude (0.99.2):* `fix_shapes.fix_stairs()` (ROOF_STAIRS ausgenommen) und `_no_support()` für Köpfe/Kerzen;
`roof_hip(..., east_open, north_open)`; Skalierung über `PlayerScaling.scaleHit()` (nicht mehr als eigener HIGH-Listener);
`Servant.OFF_LIMITS` + `DimensionLife.keepWildOutside()`; `Followers.size(kind)`; `package.py` übernimmt mit `PACK_ZIP` das
Ressourcenpaket byte-gleich.
