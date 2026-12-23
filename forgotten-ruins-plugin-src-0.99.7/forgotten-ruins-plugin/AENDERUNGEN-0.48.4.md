# Forgotten Ruins 0.48.4 – Codex-Bilder der Orte (Oberwelt), erster Entwurf

Vier neue Federzeichnungen, direkt aus den Bauplänen gerendert (Vorschau `docs/codex_orte_tinte.png`):

| Seite | Ort | Ansicht |
|---|---|---|
| `altaere_oberwelt` | Altar | gerade von vorn, leicht erhöht; Engel (Uriel) auf dem Sockel in der Mitte, die Ruine hell und schlicht, damit die Statue heraussticht |
| `kirchen_oberwelt` | Kirche | von der Ecke am Turm, Blick nach oben (Fluchtpunkt) |
| `ruinen` | Friedhof | von vorn oben aus der Ecke am Tor: Hecke, Bäume, Gruft, Grabsteine, Statue hinten, zwei Putten; mit Rahmen |
| `kloster_oberwelt` | Kloster | aus dem Garten-Innenhof zu den Zwiebeltürmen, Brunnen mit Raphael links; mit Rahmen |

- Der Friedhof hat keine eigene Codex-Seite; sein Bild steht vorerst auf der Seite **„Ruinen“** (Kapitel 1).
- Technik: `tools/codex_art/strukturen.py` liest die Strukturdateien (`*.nbt`), baut jeden Block als Quader
  (Platten halb, Treppen gestuft, Mauern/Zäune als Pfosten, Pflanzen weg, verdeckte Flächen fallen weg), setzt die
  Statuen dazu und rendert mit echter Perspektive (`render_persp`, Fluchtpunkt-Kamera). Ansichten in `VIEWS`
  (Augpunkt, Blickziel, Bildwinkel, Stil). `gen_codex_art.make()` kennt die Orte.
- Noch offen: Nether-Orte (falls gewünscht), Beelzebub.

## Einspielen

Nur das Ressourcenpaket (steckt in der JAR). Alte JAR löschen. Ansehen: `/fr codex bilder tinte`.
