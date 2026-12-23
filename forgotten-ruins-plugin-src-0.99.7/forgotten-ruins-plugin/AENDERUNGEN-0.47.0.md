# Forgotten Ruins 0.47.0 – Wandgemälde hinter den Mini-Bossen (GE3)

## Gemälde in der Bosshalle

- **Kloster (Oberwelt):** Gemälde **Himmelstor** hinter **Michael**.
- **Nether-Kloster:** Gemälde **Höllentor** hinter **Behemoth**.
- Platz: Rückwand der Bosshalle, mittig hinter dem Sockel, Unterkante 5 Blöcke über dem Sockelblock
  (knapp über dem Kopf, reicht bis unter die Decke). Es überdeckt den oberen Teil des Kreuzes in der Wand;
  der Stamm bleibt hinter der Figur sichtbar.
- Wird **einmal** aufgehängt, sobald der Ort geladen ist (auch in bestehenden Klöstern). Im Überlebensmodus nicht
  abschlagbar; im Kreativmodus entfernbar (kommt dann nicht wieder).
- Findet sich keine passende freie Wand (5 × 4), wird nichts gehängt; das Log nennt den Grund.
- Einstellbar in `balance.yml`: `monastery.painting.above-socket: 5`.

## Gemälde jetzt 5 × 4 Blöcke (statt 4 × 3)

- Ungerade Breite, damit das Bild genau mittig über dem Sockel hängt (bei 4 Blöcken wäre es einen halben Block versetzt).
- Bilder neu gerendert (160 × 128, gleiche Motive und Unschärfe); `/fr gemaelde` gibt weiterhin beide zum Ausprobieren.

## Technik

- `Site.hangBossPainting`: Rückwand hinter dem Sockel suchen, Platz prüfen (Wand fest, davor Luft), Gemälde-Entität
  mit fester Variante setzen; `SiteData.bossPainting` merkt sich, dass es erledigt ist.
- Roadmap: GE1–GE3 abgehakt.
- Nur auf Syntax geprüft; die Paper-API war in dieser Sitzung nicht erreichbar.

## Einspielen

Ressourcenpaket **und** Plugin (Java geändert, Datapack mit neuer Gemäldegröße). Am besten mit neuer Welt testen:
`/fr` zum Kloster, in die Bosshalle – das Gemälde hängt hinter Michael; im Nether hinter Behemoth.
