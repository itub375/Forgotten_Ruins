# Forgotten Ruins 0.96.0 – Himmelsportal mit Treppe · Codex-Bilder der neuen Orte · Rezeptbuch zeigt Statuen

Stand 10.12.2026 · baut auf 0.95.0 auf · **Ressourcenpaket geändert** (Portal-Texturen, Codex-Bilder) ·
`balance.yml` ergänzt (`dimensions.heaven-portal-texture`).

## 1. Himmelsportal: Treppe ins Licht (Pixel-Art)

Die Öffnung des Himmelstors zeigt jetzt ein Bild im Minecraft-Stil (16 Pixel je Block, feste Farben):

- **Himmelstor (Oberwelt):** Hinter dem Tor führt eine weiße Treppe aus den Wolken hinauf zur eckigen Sonne, links und
  rechts Wolkenbänke aus Blöcken wie die Minecraft-Wolken.
- **Rückkehrportal im Himmel:** Die Treppe führt nach unten, tief unten liegt die Welt mit Wiesen, Feldern und einem Fluss.
- **Was sich bewegt:** Die Sonnenstrahlen wechseln zwischen lang und kurz, kleine Wolkenstreifen ziehen durch, ein paar
  Lichtpunkte funkeln. Die Treppe steht still.
- Die alten blauen Flächen mit den drei Wolken sind weg. Wer sie zurück will: `dimensions.heaven-portal-texture: false`.

Vorschau: `Bilder/Himmelsportal-Vorschau/himmelsportal_vorschau.png`.

## 2. Codex-Bilder der neuen Orte (Tinte)

Fünf Seiten haben jetzt ein Bild, mit deinen Blickwinkeln:

| Seite | Bild |
|---|---|
| Nether-Altäre | Blick von vorn durch die Dorfstraße auf den Altar |
| Nether-Kirchen | die Kirche kopfüber an der Felsdecke, seitlich von unten |
| Nether-Klöster (Festung) | von oben, leicht schräg von der Seite, der Innenhof ist zu sehen |
| Himmelskathedrale | von vorn, leicht von unten, ganz im Bild |
| Kolosseum (Seite `kathedrale_hoelle`) | schräg von oben, mit dem Statuenweg zum Haupttor |

Damit zeigt die Kolosseum-Seite nicht mehr die alte Kathedrale. Übersicht: `Bilder/codex_bilder_neu.png`.

## 3. Rezeptbuch: Statuen statt Papier

Trophäen sind technisch Papier mit eigenem Aussehen. Deshalb stand im Rezeptbuch bisher „Papier“. Jetzt gibt es zwei
Rezepte, und das Rezeptbuch zeigt echte Statuen:

- **Engelsstand:** zwei Engelsstatuen (im Buch als Uriel gezeigt)
- **Teufelsstand:** zwei Teufelsstatuen (im Buch als Asmoday gezeigt)

Angenommen wird weiterhin jede Trophäe der passenden Seite, auch verwahrlost. Beide Statuen müssen von derselben Seite sein.

## Bitte prüfen

1. Himmelstor öffnen: Treppe nach oben im Tor? Im Himmel am Rückkehrportal: Treppe nach unten?
2. Codex: Bilder auf den fünf Seiten (Nether-Altäre, -Kirchen, -Klöster, Himmelskathedrale, Kolosseum).
3. Rezeptbuch: Engels- und Teufelsstand mit Statuen statt Papier; herstellen mit zwei Trophäen.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.95.0) bitte selbst löschen. Neue Welt wie immer.
0.96.0 ist hier auf einem Testserver gestartet (ohne Spieler): lädt ohne Fehler, Rezepte angelegt.

---

*Für Claude:* Portal: `tools/gen_himmelsportal.py` (`frame_px`, Pixel-Art 11 × 11 Blöcke, 16 px, 40 Bilder, ohne
Interpolation; schreibt nach `resourcepack/`); `PortalSurface.texturedHeaven()`, Modelle `portal/himmelstor` und
`portal/himmelsabstieg` (`toward < 0` = Rückkehrportal), Item-Display 11 × 11, Mitte `base + 5.5`. Wie
`gen_hoellenportal.py` nicht in `gen_pack.py`: nach einem kompletten `gen_pack` beide Skripte laufen lassen.
Codex-Bilder: `tools/codex_art/strukturen_neu.py <dump-ordner>` (Blocklisten aus `vorschau_kolosseum/Dump.java` → `kol0.txt`,
`vorschau_kathedrale/Dump.java` → `kat.txt`, `vorschau_nether_dorf/Dump.java 7 CRIMSON` → `dorf.txt`; Festung und Kirche aus
dem Datapack); Nether-Farben gruppiert (`nether_color`), Kantenschwelle je Bild (`edge`), danach `tools/codex_art/build.py`.
Rezept: `BookStands.addRecipe()` mit `RecipeChoice.predicateChoice` (Beispiel `trophy(..., 0, false)`), Schlüssel
`book_stand` und `book_stand_devil`.
