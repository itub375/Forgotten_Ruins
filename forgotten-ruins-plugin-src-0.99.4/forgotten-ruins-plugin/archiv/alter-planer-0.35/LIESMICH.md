# Archiv: alter Planer (Stand 0.35.0)

Diese Dateien werden **nicht übersetzt und nicht benutzt**. Sie liegen nur hier, falls das alte Verfahren noch einmal
gebraucht wird (zum Nachlesen oder Zurückholen).

Bis 0.35 konnten Orte auf zwei Wegen entstehen. Seit 0.36 gibt es nur noch die Weltgenerierung (`WorldgenSites`,
Plan vorab, Bau je Chunk). Der alte Weg sah so aus:

1. Der Weltgenerator schlug über das Datapack einen Ort vor; `SitePlanner` fing das ab und merkte ihn als Plan
   (`plans.json`).
2. Kam ein Spieler in die Nähe (oder der **Vorlauf** `SitePrebuilder` forderte die Chunks an), lud der Planer die
   Umgebung, suchte mit `SiteSearch` die flachste Stelle in der geladenen Welt und baute über viele Ticks mit
   `SiteBuilder` (`TerrainShaper` → `TemplatePlacer` → Labyrinth → `TreeCleaner`).
3. Im Nether suchte `NetherScout` (`/fr nether locate`) den nächsten Kandidaten, ließ ihn bauen und meldete die Höhe.
4. Mit `structures.plugin-placement: false` baute der Weltgenerator selbst; `WaterFilter` hielt die Orte dann vom
   Wasser fern.

| Datei | Aufgabe bis 0.35 |
|---|---|
| `SitePlanner.java` | Strukturen abfangen, Pläne, Platzsuche in der Welt, Bauaufträge, angebaute Friedhöfe, alte Orte nachbessern |
| `SitePrebuilder.java` | Vorlauf: Chunks kommender Orte im Hintergrund erzeugen |
| `NetherScout.java` | Nether-Ortssuche mit Erkundung (`/fr nether locate`, `… stop`) |
| `SiteBuilder.java` | Bauauftrag in Stufen über mehrere Ticks |
| `SiteSearch.java` | flachste Stelle in der geladenen Welt (Oberwelt und Nether) |
| `TerrainShaper.java` | Gelände formen in der geladenen Welt (Böschung, Mauer, Unterbau, Gewölbe im Nether) |
| `TemplatePlacer.java` | Vorlage Block für Block setzen |
| `WaterFilter.java` | vollständige Fassung mit dem Filter für Datapack-Strukturen |

## Zurückholen

Die Klassen hängen am Stand 0.35.0 von `SiteManager`, `Site`, `SiteLocator`, `FrCommand`, `ForgottenRuinsPlugin`,
`WorldgenSites` und `OverworldPlanner`. Zum Zurückholen am einfachsten den Quellcode 0.35.0 nehmen
(`forgotten-ruins-plugin-src-0.35.0.zip`), nicht einzelne Dateien von hier zurückkopieren.

In 0.36 übernommen und weiter benutzt:
- Einstellungen der Platzwahl, Sperre der Datapack-Strukturen, Labyrinth-Helfer, Bäume an Statuen → `SiteConfig`
- `SiteSearch.Settings` → `SiteConfig.Search`; `SiteSearch.rect`/`annexPlacement` → `Placement.rect()`/`Placement.annex`
- `TemplatePlacer.key`/`woodOf` → `TreeCleaner`
- `NetherScout.netherWorld`/`netherOrigin`/`line` → `NetherLookup`
- `WaterFilter.isWet`/`nearWater` (Platzwahl, Tore) bleiben in `WaterFilter`
