# Forgotten Ruins 0.45.5 – Tinte: eigene Hintergründe und Posen je Figur

## Eigene Hintergründe (gerade, symmetrisch)

| Engel | Hintergrund | Teufel | Hintergrund |
|---|---|---|---|
| Michael | Klosterhalle mit Arkade | Behemoth | Netherhöhle |
| Uriel | Kathedrale mit Rosenfenster | Asmoday | Lavasee mit zwei Lavafällen |
| Azrael | Friedhof bei Vollmond | Aym | Flammenwand mit Feuerschalen |
| Jophiel | Himmel mit Lichtstrahlen und Wolken | Amon | Netherfestung mit Zinnen und Brücke |
| Raphael | Kreuzgang mit drei Bögen | Focalor | Seelensandtal mit Rippenbögen und Schädeln |
| Gabriel | Glockenturm mit zwei Glocken | Morax | Karmesinwald mit Riesenpilzen |
| Camael | Altar mit Kreuz, Kerzen und Bannern | Malphas | Höllentor (gestufter Rundbogen) |

Weil jede Figur in einer anderen Umgebung steht, fällt nicht mehr auf, dass alle das Bild gleich hoch füllen.

## Posen und Blickrichtung

Eigene Haltungen, die es im Spiel nicht gibt; Blickrichtung wechselt zwischen links und rechts:

- **Michael** Schwert senkrecht über dem Kopf · **Uriel** Blick zum Himmel, Flügel hoch gespannt ·
  **Azrael** Kopf gesenkt, Flügel um sich geschlungen · **Jophiel** Schwert nach vorn gesenkt ·
  **Raphael** Kopf zur Seite, ein Flügel hoch, einer tief · **Gabriel** Posaune nach oben geblasen ·
  **Camael** Hellebarde zum Stoß, vorgebeugt
- **Behemoth** Axt über dem Kopf, Maul offen · **Asmoday** geduckt, Klauen gespreizt · **Aym** zeigt nach vorn ·
  **Amon** beide Arme zur Beschwörung erhoben · **Focalor** Dreizack vorgestreckt · **Morax** Keule zum Schlag
  erhoben · **Malphas** Flasche zum Trinkspruch erhoben

Die Posen gelten nur für die Zeichnungen, die Spielmodelle bleiben unverändert.

## Technik

- `tools/codex_art/posen.py`: Modell, Variante, Drehung, Hintergrund und Pose je Seite – hier lässt sich alles anpassen.
- `tools/codex_art/ink_bg.py`: die zwölf neuen Hintergründe.
- `render.py`: Posen (Teile zusätzlich drehen, Gruppen um einen gemeinsamen Punkt drehen, ganze Figur neigen).

## Einspielen

Ressourcenpaket einspielen; das Plugin muss nur neu gebaut werden, wenn 0.45.4 noch nicht drauf ist.
