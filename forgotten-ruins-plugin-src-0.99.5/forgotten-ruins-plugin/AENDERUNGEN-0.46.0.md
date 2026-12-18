# Forgotten Ruins 0.46.0 – Codex-Zeichnungen als Szenen (Runde 1: Engel)

Nach Patricks Ideen bekommt jede Figur eine eigene **Szene**: Pose plus Requisiten aus Blöcken, gemeinsam gerendert
und als Federzeichnung umgesetzt. Dadurch passen Perspektive und Schrägen von Figur und Umgebung zusammen.

## Engel

| Figur | Szene |
|---|---|
| Michael | frontal vor einem Tor, Schwert mit der Spitze nach unten, Schild nach vorn |
| Uriel | betend in der Kirche: Kerzenständer, Bankreihen und Fenster hinter ihm |
| Azrael | auf dem First eines Hauses bei Nacht (Mond, Sterne), Dächer des Dorfes als Ausschnitt |
| Jophiel | von der Seite, **einbeinig kniend** vor dem Altar, das Schwert vor sich als Stütze (Gestalt des Schwert-Dieners mit Beinen; die Beine werden für die Zeichnung am Knie geteilt) |
| Raphael | schwebt seitlich durch einen Garten (Hecken, Brunnen, Baum), Schatten am Boden |
| Gabriel | bläst die Posaune auf den Stufen, davor ein Chor aus vier Engeln (Raphael-Gestalt ohne Stab) |
| Camael | als Scharfrichter schräg von vorn, Hellebarde zum Richtblock geneigt, Holzbühne |

Die Teufel folgen in Runde 2 und haben bis dahin noch die Bilder aus 0.45.5.

## Technik

- `tools/codex_art/szenen.py` (neu): je Engel eine Szene (Requisiten, Pose, Kamera, Ausschnitt).
- `render.py`: Diener-Modelle (`diener_engel`/`diener_teufel`) nutzbar; Glieder ohne Gelenk für die Zeichnung
  teilen (`_split`); Teile weglassen (`_remove`); Figur automatisch auf den Boden setzen; Ausschnitt richtet sich nur
  nach den Figuren, Requisiten werden am Rahmen abgeschnitten.
- Tinte: Requisiten etwas heller schraffiert als die Figur; Rahmen wird zuletzt gezeichnet.
- Spielmodelle bleiben unverändert.

## Einspielen

Nur das Ressourcenpaket.
