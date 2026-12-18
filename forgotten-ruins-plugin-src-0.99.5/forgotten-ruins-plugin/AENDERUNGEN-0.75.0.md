# Forgotten Ruins 0.75.0 – TP5: eigene Biome für Himmel und Hölle

Stand 06.12.2026 · baut auf 0.74.0 auf · Ressourcenpaket unverändert. **Neue Welt nötig** (Himmel und Hölle liegen in
der Welt und behalten sonst ihr altes Biom). **Auf einem Testserver in der Arbeitsumgebung geprüft:** Paper 26.3 startet
mit beiden Biomen (Datapack ohne Fehler), Himmel und Hölle entstehen mit `forgotten_ruins:himmel` bzw.
`forgotten_ruins:hoelle`, die Hölle wurde komplett erzeugt (97 verbrannte Bäume, Feuer bleibt stehen) –
Bild: `docs/tp5_hoelle_baeume_testserver.png`. Im Spiel mit Spieler noch nicht angesehen.

## Himmel (`forgotten_ruins:himmel`)

- **Himmel hellblau**, Horizont-Nebel mit **leichtem Goldschimmer**.
- **Türkis-klares Wasser**, sattgrünes Gras und Laub (kein goldenes Gras).
- In der Luft schweben ab und zu **kleine Lichtfunken**, sehr selten ein heller Lichtpunkt.
- Leises **Glockenspiel-Klingen** (Amethyst) als Umgebungsklang.
- **Viel mehr bunte Blumen**: Anteil gut verdoppelt, dazu rote und orange Tulpen und **hohe Blumen** (Flieder,
  Pfingstrose, Rosenstrauch).

## Hölle (`forgotten_ruins:hoelle`)

- **Tiefroter, glühender Nebel**.
- In der Luft treibt **Asche**, selten springt ein Lavafunke.
- Umgebungsklänge wie im Nether (Grollen, Basaltdelta-Geräusche).
- **Lava mit Kruste:** Die Oberfläche der Lavarinnen ist in Schollen aus Magma und Schwarzstein aufgebrochen,
  dazwischen fließt Lava. (Lava selbst sieht überall gleich aus – das lässt sich nicht nur für die Hölle ändern.)
- **Verbrannte Riesenbäume**, vereinzelt über die Ebene verteilt (nicht an Kolosseum, Wegen, Ankunft und Rand):
  14–22 hoch, verkohlter Stamm (dunkle Eiche, Kohle, Schwarzstein) mit Glutstellen, 3–5 Äste mit Verzweigung,
  **viel Feuer** (Spitze, alle Astenden und viele Stellen auf den Ästen), Ascheboden mit Glut und kleinen Feuern.
  Das Feuer brennt ewig, die Bäume verbrennen aber nicht, und Feuer breitet sich in der Hölle nicht aus.
- Wasser hätte eine dunkelrote Farbe (verdampft in der Hölle aber ohnehin).

Keine Hintergrundmusik in den Biomen, damit sie nicht mit der Boss-Musik kollidiert.

## Einstellungen

`config.yml` → `dimensions.heaven.biome` / `dimensions.hell.biome` (neu: `forgotten_ruins:himmel` /
`forgotten_ruins:hoelle`). Steht in einer alten config.yml noch `minecraft:cherry_grove` bzw. `minecraft:crimson_forest`,
wird automatisch das neue Biom genommen.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.74.0) bitte selbst löschen. Neue Welt.

## Stand der Roadmap (06.12.)

- TP7: Test offen (0.74.0) · **TP5: diese Version, Test offen**.
- Offen: TP1 Anhänger, TP6 Flüche, TP8 + TP12 Satan (später zusammen); TP3/TP4 Patrick.

---

*Für Claude:* Biome: `datapack/data/forgotten_ruins/worldgen/biome/{himmel,hoelle}.json` (Format 26.3 mit
`attributes` – Vorlage aus der Vanilla-Serverjar, geprüft durch Start eines Vanilla- und eines Paper-Servers; ein Fehler
im Biom verhindert den Serverstart!). Prüfen: `mojang_26.3.jar` aus `D:\MC-test\cache` stagen, Datapack in
`world/datapacks`, `java -jar mojang_26.3.jar --nogui`, Log auf „Registry loading errors“. Bäume: `dimension/HellTrees`
(Populator), Plätze `HellShape.tree(cx, cz)`; Kruste `HellGenerator.crust`; Brandschutz `DimensionManager.onHellBurn` /
`onHellFireSpread`; Blumen `HeavenShape.deco` (TALL_FLOWER) und `HeavenGenerator`.
