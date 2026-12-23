# Forgotten Ruins 0.54.0 – Paket 1G: Nether-Kirche und Nether-Altar

Baut auf 0.53.1 auf (Satan-Kampf unverändert, 1F-Test steht noch aus). Ressourcenpaket gleich. **Neue Welt nötig** (neue Nether-Pläne).

## SH19 · Nether-Kirche nur noch kopfüber

- `sites.church.nether-upside-down` steht jetzt auf **1.0** (vorher 0.70).
- Findet sich an der geplanten Stelle keine passende Höhlendecke, sucht der Planer an vier Stellen daneben weiter
  (je ca. 56 Blöcke versetzt). Klappt es nirgends, entsteht dort **keine** Kirche – nie mehr eine am Boden.
- Stellst du den Wert wieder unter 1, gilt das alte Verhalten (sonst am Boden).
- Der Testbefehl `/fr nether ... boden` (Kirche am Boden erzwingen) funktioniert weiterhin.

## SH20 · Nether-Altar mit zerstörtem Dorf

Vor jedem Nether-Altar führt ein alter Dorfweg (ca. 32 Blöcke) nach Süden:

- **3 oder 4 Häuser** links und rechts vom Weg, aus Schwarzstein mit Eckbalken, Dielen und Dachresten aus
  **Karmesinholz** (Karmesinwald) bzw. **Wirrholz** (Wirrwald), sonst gemischt.
- **Zustand gemischt:** ein Haus fast ganz mit löchrigem Satteldach und Laterne am Firstbalken, 1–2 halb eingestürzt
  (Mauern fallen zu einer Ecke ab, einzelne Balken, ein heruntergestürzter Balken), eines nur noch Grundmauern mit
  glimmendem Feuer.
- **Kaputte Einrichtung:** umgekipptes Fass, Werkbank, Kessel, Tischplatte, umgestürzter Stuhl, Spinnweben, Knochen.
- **Truhen** in bis zu 2 Häusern mit wenig Beute (neue Tabelle `chests/nether_village`: Nuggets, Knochen, Kohle,
  Quarz, Seelenfackeln …) – keine Codex-Seiten, Karten oder Tränke; die bleiben in der Altartruhe.
- **Brunnen mit Lava** auf einem kleinen Platz in der Mitte des Wegs, mit abgebrochenem Balken und Kette.
- Die Platzsuche bezieht das Dorf mit ein (Aushöhlen, Auffüllen, Freiraum ringsum).

## Mehr Freiraum um Nether-Strukturen

- Rand um Altar 5 → 8 Blöcke, um die Kirche 8 → 11 Blöcke.
- Über aufrechten Nether-Orten (Altar, Kloster) 2 Blöcke mehr Luft im Gewölbe (mind. 12).
- Kopfüber-Kirchen brauchen jetzt **14 statt 10** von 24 freien Messpunkten ringsum, sonst wird woanders gesucht.

## balance.yml auf Stand 14

Steht bei dir noch der alte Wert 0.70, wird er beim Start auf 1.0 gesetzt. Einen selbst geänderten Wert lässt das Plugin in Ruhe.

## Testen

- Neue Welt, in den Nether: `/fr nether tp shrine` bzw. `/fr nether tp church`.
- Vorschau-Bilder und Skripte: `tools/vorschau_nether_dorf` (`Dump.java`, `render_dorf.py`).

## Einspielen

Alte JAR (0.53.1) in `D:\MC-test\plugins` löschen, 0.54.0 liegt schon dort.
