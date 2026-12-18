# Forgotten Ruins 0.50.2 – Paket 1C: Zuschauer im Kolosseum

Umsetzung von **SH9** (Zuschauer auf den Rängen) und **SH10** (Jubel und Buhrufe). Kompiliert gegen Paper 26.3
(Build 252); **im Spiel noch nicht getestet**. Plätze und Modelle sind außerhalb des Spiels geprüft.

## SH9 · Zuschauer auf den Rängen

Auf allen vier Rängen stehen Zuschauer. Sie sind reine Deko: Sie haben keine KI, lassen sich nicht angreifen, sind kein
Ziel für andere Mobs und werden nicht gespeichert. Sie erscheinen nach und nach, sobald ein Spieler in der Nähe des
Kolosseums ist (Umkreis etwa 175 Blöcke um die Mitte). Ist 10 Sekunden lang kein Spieler mehr da, verschwinden sie.

**Rangfolge** (bewusst nicht streng, damit die Reihen nicht eintönig wirken):

| Rang | überwiegend | dazwischen |
|---|---|---|
| 1 (unten) | große Teufel (die 6 Diener-Figuren) | kleine Teufel, Witherskelette, wenige Zombies; **Warden nur in den ersten beiden Reihen** |
| 2 | kleine Teufel | große Teufel, Witherskelette, wenige Zombies |
| 3 | Witherskelette | Zombies, kleine Teufel, selten große Teufel |
| 4 (Säulengalerie) | Zombies | Witherskelette, kleine Teufel |

**Kleine Teufel:** die drei neuen Figuren **Wicht** (rot, rundlich), **Langhorn** (grau-violett, dürr) und **Wanst**
(ockerbraun, dick), dazu die beiden Kobolde in neuen, lebendigen Farben.

**Plätze:** Der Bauplan liefert gut 4.100 Stehplätze. Zwei Zuschauer stehen nie direkt nebeneinander, voll besetzt sind
es dadurch etwa 1.650. Der Thron Satans bleibt frei. Alle schauen zur Arena, jeder etwas anders gedreht.

**Bewegung:** Laufend hüpfen einzelne Zuschauer oder heben kurz die Arme. Bei Zombies heißt das: Arme nach vorn. Die
Warden schütteln ihre Fühler.

**Technik:** Jeder Teufel ist **ein einziges Item-Display**. Je Figur und Haltung (steht, jubelt, buht) ist ein ganzes
Modell im Ressourcenpaket gebacken (`tools/gen_crowd.py`). Gedrehte Körperteile nutzen dafür die freie Drehung von
Modell-Elementen um x, y und z, die es seit Minecraft 1.21.11 gibt. Zombies, Witherskelette und Warden sind echte Mobs
ohne KI. Sie zählen nicht zur Mob-Obergrenze, brennen nicht und werden von den Dienern in einer Rauferei nicht angegriffen.

## SH10 · Reaktionen der Ränge

- **Jubel**, wenn ein Spieler in der Arena Schaden nimmt: Die Ränge heben die Arme und hüpfen ein- bis dreimal, leicht
  versetzt. Die Warden brüllen. Dazu kommt der Jubel-Klang in zwei Varianten aus deiner Datei. Pause danach: 6 Sekunden.
- **Buhrufe**, wenn ein Spieler im Kolosseum einen Teufel besiegt: Die Zuschauer beugen sich vor und ballen die Fäuste,
  die Mobs schlagen in die Luft. Dazu kommt der Buh-Klang aus deiner Datei. Pause danach: 4 Sekunden.
- Den Klang hört jeder Spieler im und am Kolosseum an seiner eigenen Stelle, egal wo auf den Rängen gerade gejubelt wird.
  Er läuft unter „Feindliche Kreaturen“ und hat Untertitel.

## Neue Werte in balance.yml (`spectators`)

`count` (Zahl der Zuschauer, Start 600) · `spawn-per-tick` · `view-range` · `brightness` (−1 = Licht der Welt; feste
Helligkeit, falls die Ränge zu dunkel sind) · `scale-big` · `scale-small` · `warden-chance` · `idle-moves-per-second` ·
`cheer.*` und `boo.*` (an/aus, Pause, Dauer, Lautstärke).

Zum Austesten der Dichte: `/fr set spectators.count 1600`. Nach spätestens 2 Sekunden werden die Ränge neu gefüllt.

## Neuer Befehl

`/fr crowd` zeigt den Stand (sichtbar, geplant je Art, Plätze) · `/fr crowd cheer` und `/fr crowd boo` lösen die
Reaktion aus · `/fr crowd respawn` setzt alle neu.

## Einspielen

Plugin und **Ressourcenpaket** haben sich geändert (neue Modelle, Textur und Klänge). Alte JAR löschen, **neue Welt**.

## Testen

1. `/fr dim hell`, `/fr cathedral hell tp`: Beim Näherkommen füllen sich die Ränge. Mit `/fr crowd` die Zahl prüfen.
2. Teufel-Modelle ansehen. Sind Körperteile verdreht oder sitzen sie an der falschen Stelle, liegt es an der freien
   Drehung der Modell-Elemente (Vorzeichen oder Reihenfolge). Dann bitte einen Screenshot schicken.
3. `/fr crowd cheer` und `/fr crowd boo`: Bewegung und Klang prüfen.
4. Im Überlebensmodus in die Arena, Schaden nehmen (Fallschaden reicht): Jubel. Einen Teufel im Kolosseum besiegen: Buhrufe.
5. Bildrate mit `/fr set spectators.count 300`, `600`, `1000`, `1600` vergleichen.
6. Weggehen (mehr als 175 Blöcke) oder die Hölle verlassen: Nach etwa 10 Sekunden sind die Zuschauer weg.
