# Forgotten Ruins 0.23.1 – Brunnen und feste Figuren

Stand 24.10.2026 · baut auf 0.23.0 auf. Ressourcenpaket unverändert. Platzieren und Übernehmen wie in 0.23.0 (`/place … ~ ~-32 ~`, dann `/fr site adopt`).

## Was sich ändert

- **Innenhof:** Die Statue steht jetzt **oben auf der Brunnensäule** (die Steinstufe obendrauf ist weg), Blick nach Osten. Der Sockel auf dem Kiesplatz ist entfernt.
- **Feste Figuren** statt Würfeln:

| Platz | Figur |
|---|---|
| Klosterkirche, vor dem Hochaltar | **Gabriel** (V4) |
| Brunnen im Innenhof | **Raphael** (V3) |
| Ebene 1, westliches Beinhaus | **Raphael** (V3) |
| Ebene 1, östliches Beinhaus | **Camael** (V5) |
| Ebene 2, Krypta | **Camael** (V5) |

  Die Figur steht im Bauplan je Sockel (`variant`). Fehlt sie, wird wie bisher aus `sites.figures.monastery` gewürfelt.
- **Heimweg auf hohe Sockel:** Eine Statue, die zurückkehrt, darf den letzten Schritt jetzt auch bis zu 4 Blöcke hinauf ungesehen machen. Sonst käme Raphael aus dem Brunnenbecken nicht mehr auf die Säule (er würde erst nach 30 s dorthin springen).

## Labyrinth-Zufall und Statuenplätze

Die vier Kammern (Beinhaus, Krypta) gehören fest zur Vorlage. Beim Neuwürfeln baut das Plugin nur die Gänge drumherum um, Kammern samt Sockel, Statue und Laternen bleiben unberührt. Es ändert sich nur, wo und wie viele Türen in eine Kammer führen.

Nachgerechnet mit dem Plugin-Generator, 2000 Startwerte je Ebene: jedes Mal ist jede Zelle erreichbar, also auch jede Kammer. Eine Kammer hat 1 bis 8 Türen, im Schnitt gut 4.

## Geprüft

- Plugin kompiliert, Vorlage neu erzeugt: gegenüber 0.23.0 ändern sich nur Brunnenspitze und der alte Hofsockel.
- Nicht im Spiel getestet.

## Bitte prüfen

1. Steht Raphael sauber auf der Brunnensäule? Springt er beim Erwachen herunter, und steht er nach der Jagd wieder oben?
2. Gabriel in der Kirche, Raphael und Camael auf Ebene 1, Camael auf Ebene 2?

---

# Forgotten Ruins 0.23.0 – Kloster, Schritt 3: die Statuen

Stand 24.10.2026 · baut auf 0.22.5 auf. Ressourcenpaket unverändert. Neue Welt wie immer.

## Die fünf Plätze

Vorschau: `docs/kloster_statuen.png` (Kreise = Statuen, Strich = Blickrichtung).

| Nr. | Wo | Sockel | Blick |
|---|---|---|---|
| S1 | **Klosterkirche**, Mittelgang vor den Altarstufen | Quarz, Stufen ringsum | nach Westen, zum Portal |
| S2 | **Innenhof**, Kiesplatz nordöstlich des Brunnens | Steinziegel | nach Osten, Richtung Kellerabgang |
| S3, S4 | **Ebene 1**, beide Beinhaus-Kammern, mitten in der Kammer | Steinziegel | nach Norden |
| S0 | **Ebene 2**, östliche Krypta (die westliche bleibt leer) | Tuffziegel | nach Westen, zum Eingang |

- Figuren: Engel V3–V5 (Raphael, Gabriel, Camael), **jeder Sockel würfelt neu**, doppelte sind möglich (`sites.figures.monastery`).
- In den Kammern mit Statue ist die Hängelaterne in der Mitte weg (dort steht jetzt der Sockel), dafür hängen zwei Laternen am Rand. Über dem Sockel sind 4 Blöcke frei.
- Die Kammern bleiben beim Neuwürfeln des Labyrinths unverändert, die Sockel also auch.

## So läuft die Jagd

1. **Countdown:** Wer die Vorkammer oder ein Labyrinth betritt, startet ihn (Grollen, die Kerzen auf dem Tisch gehen nach und nach aus, Standard 60 s).
2. **Keller:** Danach erwacht eine Statue, sobald jemand **ihre Ebene** betritt, und jagt den Nächsten. Auf Ebene 1 sind es jetzt zwei.
3. **Oben (neu):** Die Statuen in Kirche und Innenhof schlafen, bis der Countdown durch ist. Kommt danach jemand **wieder ins Kloster hinauf**, erwachen sie und jagen ihn. Der Rückweg wird so gefährlich. Das gilt auch, wenn man noch während des Countdowns wieder hochläuft.
4. **Leine:** Jede Statue jagt nur in ihrem Bereich (Ebene 1, Ebene 2 oder oben, also die ganze Anlage samt Gärten). Ist ihr Ziel länger als 15 s woanders, lässt sie ab und schleicht ungesehen auf ihren Sockel zurück. Flieht man aus dem Kloster, kehren die oberen zurück, flieht man in den Keller, ebenso.
5. **Ende:** Jagt keine Statue mehr und ist niemand im Keller, ruht das Kloster wieder, die Kerzen brennen.

Sonst wie bisher: Statuen bewegen sich nur ungesehen, Zerfallstrank weckt sofort, getötete kommen nach einem Tag wieder (Bett-Regel), Abbaulähmung im Labyrinth.

## Neu: ein selbst gesetztes Kloster übernehmen

Mit `/place` entsteht kein Ort, deshalb gab es bisher keine Statuen. Jetzt:

1. An die Nordwest-Ecke stellen und wie gewohnt `/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~`
2. **An derselben Stelle** `/fr site adopt` eingeben.

Das Plugin sucht das Herz der Vorlage (bis 8 Blöcke daneben ist ok), legt den Ort an, befüllt die Truhen, und nach ein paar Sekunden stehen die fünf Statuen auf ihren Sockeln. Das Gelände bleibt, wie es ist. Das Labyrinth ist das aus der Vorlage (`/fr site maze neu` würfelt es neu). Monster hält das Plugin ab dann auch fern.

Alternativ wie in 0.22.5: `/fr plan monastery` (Plugin baut, eigenes Labyrinth).

## Technisches

- Bauplan: 5 Sockel, `upper_area` (ab welcher Höhe man „oben“ ist). Der erste Sockel (Krypta, gemeißelte Tuffziegel) ist die Erkennungsmarke für die spätere natürliche Generierung (Schritt 4).
- `Site`: Zonen je Sockel und Spieler (`socketZone`, `zoneOf`, `inUpper`); die Labyrinth-Logik (`mazeTick`) gilt jetzt für alle drei Zonen.
- `MazeCarver.plazas`: Sockel in Kammern zählen nicht als Kreuzung, sonst würden beim Neuwürfeln zusätzliche Löcher in die Kammerwände gebrochen. `/fr site maze` zeigt die Kammern mit Statue hellblau.
- `SiteManager.adoptPlaced` und `/fr site adopt`.

## Geprüft

- Plugin kompiliert gegen die Paper-API 26.3, alle Baupläne laden.
- Vorlage neu erzeugt und mit 0.22.5 verglichen: Es ändern sich nur die 37 Blöcke an den fünf Sockeln (Sockel, Stufen, Laternen).
- Zonen nachgerechnet: S0 Ebene 2, S3/S4 Ebene 1 (je in einer Kammer), S1/S2 oben.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. `/place … ~ ~-32 ~`, dann `/fr site adopt`: Erscheinen alle 5 Statuen auf den Sockeln, schauen sie in die richtige Richtung?
2. Passen die Plätze? Vor allem Kirche (Mittelgang vor dem Altar) und Innenhof.
3. Im Überlebensmodus in die Vorkammer, Countdown abwarten (oder `/fr site skip`): Erwachen auf Ebene 1 beide Statuen, auf Ebene 2 die eine?
4. Nach dem Countdown wieder nach oben: Erwachen die Statuen in Kirche und Innenhof? Lassen sie nach 15 s ab, wenn du in den Keller oder aus dem Kloster fliehst?
5. Kommen die Statuen gut von ihren Sockeln herunter und wieder hinauf (Stufen ringsum)? Stößt eine Figur in der Kammer an die Decke?
