# Forgotten Ruins 0.48.0 – Abschluss-Paket (Kloster-Bäume, Gemälde, Torstatuen, Obstgarten)

Entscheidungen vom 15.11.2026. Roadmap: Abschnitt „Abschluss-Paket“ (AB1–AB6).

## AB1 · Bäume auf dem Klostergelände

- Das Kloster in der Oberwelt bekommt bis zu **12 zusätzliche Bäume** auf dem Gelände, damit es verwahrloster aussieht.
- **Nicht im Garten-Innenhof** (neuer Bereich `courtyard` im Bauplan), nicht auf Wegen, Beeten und Pflaster.
- Gepflanzt wird nur auf Gras in Höhe des Klosterbodens, mit 3 Blöcken Abstand zu Mauern und Dächern: keine Krone schneidet
  etwas an. Auch bis 6 Blöcke außerhalb der Mauern, wenn der Boden dort auf derselben Höhe liegt.
- Baumart nach Biom: Taiga → Fichte, Birkenwald → Birke, Kirschhain → Kirsche, sonst Eiche, Birke und Azalee gemischt.
- Einmal je Kloster, sobald das ganze Gelände geladen ist. Im Log: „Kloster …: N Bäume auf dem Gelände gepflanzt“.
- Im Nether-Kloster keine Bäume.
- `balance.yml`: `monastery.trees.count | min-distance | clearance | margin` (`count: 0` schaltet es ab).

## AB2 · Gemälde größer, tiefer und mit Laternen

- Gemälde jetzt **9 × 7 Blöcke** (statt 5 × 4), Bilder neu gerendert (288 × 224, gleiche Motive und Unschärfe).
- Die **Unterkante liegt 2 Blöcke über dem Hallenboden** (`monastery.painting.above-floor: 2`, ersetzt `above-socket`).
- **Links und rechts eine Laterne** an einem Wandhalter (ein Block aus dem Stein der Rückwand, der in die Halle ragt,
  darunter hängt die Laterne) im oberen Drittel des Bildes. Im Nether **Seelenlaternen**.
- Der obere Stumpf des Wandkreuzes über dem Bild wird mit Wandstein verdeckt.
- `/fr gemaelde` gibt weiterhin beide Gemälde zum Ausprobieren (jetzt 9 × 7).

## AB3 · Torstatuen zerfallen nicht mehr

- Verlieren die Spieler gegen **Ophaniel oder Beelzebub**, bleiben die 7 Statuen auf den Sockeln und das **Portal bleibt offen**.
  Man kann es also gleich noch einmal versuchen.
- Wie bisher: Der Boss setzt sich mit voller Gesundheit zurück, die Kathedralentore schließen sich wieder, und die
  Zählung der Diener beginnt neu.
- Meldung: „Der Kampf gegen … ist verloren. Die Tore der Kathedrale haben sich wieder geschlossen.“
- Altes Verhalten (Portal erlischt, Statuen zerfallen): `gates.crumble-on-defeat: true` in der `config.yml`.

## AB4 · Obstgarten statt Friedhof (50/50)

Neben der Kirche (Oberwelt) entsteht jetzt zu **50 %** ein verwahrloster **Obstgarten** statt des Friedhofs
(`sites.church.orchard-chance` in `balance.yml`). Technisch ist er Friedhof-Variante 5 (`forgotten_graveyard_5`).

- **Holzzaun** aus Fichte rundherum, viele Latten fehlen, dort wuchern Büsche; Tor im Süden mit offenem Gatter.
- **Verfallene Hütte** im Nordwesten (7 × 6): Bruchsteinsockel, Balken, Bretterwände mit Löchern, das Dach zur Hälfte
  eingestürzt (Trümmer liegen im Raum), Truhe, Fass, Kessel, Werkbank, Bettreste, Spinnweben, Ranken außen.
- **Obstbaumreihen** (rund 18 Bäume) mit kurzem Stamm und rosa Blütenlaub; manche abgestorben, umgestürzt oder nur noch Stumpf.
- **4 alte Bäume mitten drauf** (eine Schwarzeiche mit Efeu, drei große Eichen).
- **3 kleine Statuen** auf eigenen Sockeln (erwachen wie auf dem Friedhof), **keine mittlere Statue**.
- Erntelager im Südosten (Pultdach, Heu, Fass, Komposter, zweite Truhe), Beerensträucher am Zaun, ein paar Kürbisse,
  hohes Gras und Farn, überwachsener Weg.
- Seiteneingang in die Kirche wie beim Friedhof.
- **Zählt nicht als Friedhof:** kein Erfolg „Totengräber“, keine Aufgabe „Finde einen Friedhof“, Karten zum Friedhof
  zeigen nie auf einen Obstgarten. Codex-Seiten liegen in seinen Truhen wie beim Friedhof (höchstens 1).
- Eigenständige Friedhöfe im Wald bleiben immer Friedhöfe (Varianten 0–4).
- Zum Ansehen: `/fr graveyard 5`. Vorschau: `docs/friedhoefe_vorschau.png` (Variante 5).

## Technik

- `Site.plantGroundTrees`, `treeSpot`, `treeType`; `Site.paintingLanterns`; `Site.isOrchard()`, `displayName()`.
- `Layout.courtyard`, `SiteData.groundTrees`; `layouts/monastery.json` hat den Bereich `courtyard` (auch in `build_monastery.py`).
- `SiteType.GRAVEYARD` hat 6 Varianten (Marker der Variante 5: gestampfter Lehm), `ORCHARD_VARIANT`, `GRAVE_VARIANTS`,
  `annexVariant`. Alte Friedhof-Baupläne (`graveyard_legacy_*`) gibt es weiter nur für 0–4.
- `BossFight.fail`: Portal schließen nur noch mit `gates.crumble-on-defeat`.
- `tools/build_graveyard.py`: Variante 5 „Obstgarten“; Varianten 0–4 bleiben Block für Block gleich (geprüft).
  Nebenbei einen Syntaxfehler im Skript behoben (fehlendes Komma hinter `terrain_adaptation`).
- **Kompiliert gegen Paper-API 26.3 Build 249** (aus deinem Gradle-Cache), ohne Fehler und ohne Warnungen in den neuen Stellen.

## Einspielen

Plugin **und** Ressourcenpaket (Gemälde-Bilder neu, Datapack mit neuer Gemäldegröße und neuem Bauplan). **Neue Welt** anlegen.

## Testen

1. Kloster (Oberwelt): Bäume rund um die Gebäude, keiner im Innenhof, keine halben Kronen in Dächern.
2. Bosshalle: Gemälde 9 × 7 hinter Michael, Unterkante 2 Blöcke über dem Boden, Laternen links und rechts; im Nether hinter
   Behemoth mit Seelenlaternen.
3. Gegen Ophaniel verlieren (`/fr gate …`, dann Arena verlassen): Torstatuen stehen noch, Portal offen.
4. Mehrere Kirchen ansehen (`/fr tp church`): etwa die Hälfte hat einen Obstgarten. `/fr site` zeigt „orchard“.
