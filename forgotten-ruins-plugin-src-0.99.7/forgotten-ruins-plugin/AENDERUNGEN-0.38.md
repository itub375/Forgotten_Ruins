# Forgotten Ruins 0.38.1 – Startfehler behoben, Axt einhändig, Birnenform

Stand 30.10.2026 · baut auf 0.38.0 auf. **Neues Ressourcenpaket** (0.28.1, ersetzt 0.28.0). Bestehende Welt geht.

## Startfehler

0.38.0 startete nicht: `Could not run 'datapack_discovery' lifecycle event handler` mit einer `NullPointerException` in
`ForgottenRuinsBootstrap`. Ursache war das Plugin-Jar selbst, nicht der Code: Es war ohne Ordner-Einträge gepackt, und
ohne den Eintrag `datapack/` findet das Plugin seinen mitgebrachten Datapack-Ordner nicht. Das Jar hat jetzt wieder
alle Ordner-Einträge wie bei Gradle (geprüft: `datapack` wird gefunden, ohne die Einträge nicht).

## Behemoth (Entscheidungen 30.10.2026)

- **Axt nur in der rechten Klaue.** Er schwingt sie einhändig; die linke Klaue ist frei: offen vor dem Leib (bereit),
  pendelt beim Stapfen gegenläufig, geht beim Ausholen zum Ausgleich nach vorn und beim Zuschlagen nach hinten.
  Die zweite Griffwicklung am Stiel ist weg. Nur als Statue (`wacht`) liegen beide Klauen auf dem Knauf, das ist
  Ruhe, kein Schwung.
- **Birnenform:** unten am breitesten. Hüften 25 Pixel breit (vorher 19), Wanst 26 breit und tiefer, darüber ein
  schmalerer Übergang, Brustkorb nur noch 17 breit (vorher 23), Buckel 17 (vorher 24). Die Schultern sitzen weiter
  innen, die Beine etwas weiter auseinander und dicker. Bauchplatten jetzt in zwei Teilen (Wanst und Brust).
- Vorschau neu: `docs/behemoth_statue.png`, `docs/behemoth_posen_1.png`, `docs/behemoth_posen_2.png`.

## Geprüft

- Skelett gegen Haltungsmatrizen in Java (JOML): Abweichung höchstens 0,000001.
- Klauen erreichen ihre Zielpunkte (unter 0,1 Pixel; beim Stampfen 1,4 Pixel).
- Alle Dateien des Ressourcenpakets 0.27.0 unverändert, nur `statue/behemoth/…` neu bzw. geändert.
- **Nicht im Spiel getestet.**

---

# Forgotten Ruins 0.38.0 – Behemoth, Schritt 1: Modell und Haltungen

Stand 30.10.2026 · baut auf 0.37.0 auf. **Neues Ressourcenpaket** (0.28.0). Bestehende Welt geht; Behemoth erscheint
in jedem Nether-Kloster, sobald dessen Bosshalle geladen ist.

Phase 5, Schritt 5. Behemoth kommt wie Michael Schritt für Schritt:

| Schritt | Inhalt | Version |
|---|---|---|
| **1 · Aussehen** | Modell, Statue auf dem Sockel, alle Kampfhaltungen zum Ansehen | **0.38.0** |
| 2 · Kampf | Erwachen beim Betreten der Treppe, Eingang schließt sich, Axtschlag, Feuerspucken, Bodenstampfer, Reset bei Niederlage | – |
| 3 · Belohnung | Karte zum Höllentor, Teufelsaxt, eigene Statue (ersetzt den Morax-Platzhalter), Bonusloot | – |

## Entscheidungen (30.10.2026)

- **Gestalt:** aufrechter Drache, aber mit **kurzen, stämmigen Beinen**; der Rumpf macht proportional den Großteil aus.
- **Größe:** ca. **4 Blöcke** (bis zu den Hornspitzen).
- **Material:** **Schwarzstein mit Glutadern**, Augen glühen rot; Axt aus Eisen mit Goldrand.
- **Dritter Angriff** (für Schritt 2): **Bodenstampfer mit Lavarissen** neben Axtschlag und Feuerspucken.

## Was sich ändert

**Behemoth steht auf seinem Sockel in der Bosshalle jedes Nether-Klosters.** Fetter Teufelsdrache aus Schwarzstein:
kurze, dicke Beine mit Krallenfüßen (eine Blocklänge), tonnenförmiger Leib mit dunkelroten Bauchplatten, Buckel mit
fünf Rückendornen, dicker Hals, Drachenkopf mit Brauenwulst, Schnauze, Wangendornen, Fangzähnen und einem
**beweglichen Unterkiefer**, zwei große, nach hinten geschwungene Hörner mit glühenden Spitzen, kleine Hautflügel,
dicker Schwanz in drei Gliedern mit einer Hornkeule am Ende. Durch die Schuppenfugen ziehen helle Glutadern.

Die **Axt** führt er mit **beiden Klauen**: langer Stiel mit zwei Lederwicklungen, Blatt mit Bart, goldene Schneide,
Dorn hinten und oben. Die linke Klaue sitzt je nach Haltung an der oberen oder unteren Wicklung. *(Seit 0.38.1
einhändig, siehe oben.)*

Als Statue hält er Wache: Axt mit dem Blatt nach unten vor sich auf dem Boden, beide Klauen auf dem Knauf, Kopf
gesenkt, Flügel angelegt. Er tut noch nichts und hat keine Trefferbox; die Augen leuchten erst beim Ansehen einer
Kampfhaltung.

**Elf Haltungen** für den Kampf (Vorschau `docs/behemoth_posen_1.png` und `_2.png`, Statue `docs/behemoth_statue.png`):

| Haltung | wofür |
|---|---|
| bereit | Grundhaltung im Kampf: leicht vorgebeugt, Axt schräg vor dem Leib |
| schritt_a / schritt_b | Stapfen: kurze Beine im Wechsel, Rumpf schaukelt, Schwanz pendelt |
| ausholen / zuschlagen | Axtschlag: Axt hoch über die rechte Schulter, dann Hieb nach vorn unten mit Ausfallschritt |
| luftholen / feuer | Feuerspucken: zurücklehnen, Kopf hoch, Brust bläht sich; dann Kopf weit vor, Maul auf |
| ducken / stampfen | Bodenstampfer: in die Knie, Arme und Axt hoch; dann schwere Landung, breitbeinig, brüllend |
| erwachen | richtet sich auf, Arme und Flügel weit, Axt hoch, brüllt |
| wacht | Statue auf dem Sockel |

Dazu **Höllenfassung** (polierter Schwarzstein mit Glut) für Tor-Sockel und Trophäe in Schritt 3. Die Statue des
Behemoth als Gegenstand (`/fr give behemoth`) bleibt bis dahin der Morax-Platzhalter.

## Testbefehle

- `/fr behemoth` – Behemoth im nächsten Nether-Kloster (300 Blöcke). Hinweg: `/fr nether tp monastery`
- `/fr behemoth pose <name>` – eine Haltung zeigen (Tab ergänzt die Namen), weich überblendet, Augen leuchten (außer bei `wacht`)
- `/fr behemoth posen` – alle Haltungen nacheinander, alle 2 s, Name in der Aktionsleiste; beenden mit `/fr behemoth pose wacht`

## Werte

`balance.yml`, neuer Abschnitt `behemoth` (fehlt er, gilt der Standard):

```yaml
behemoth:
  scale: 1.0     # Größe der Figur (1.0 = knapp 4 Blöcke bis zu den Hornspitzen)
```

Gemessen bei 1.0: Statue 4,0 Blöcke hoch, Grundhaltung 3,9, mit erhobener Axt bis 4,85; gut 2,5 Blöcke breit. Die
Bosshalle (33 × 33, 11 hoch) hat reichlich Platz.

## Technisches

- `tools/gen_models.py`: neue Figur `behemoth` (24 Teile, Textur 512 × 512), Palette, eigene Malroutine
  `paint_behemoth` (Schuppenreihen, Glutadern, Bauchplatten, Rachen innen rot), Augen-Stil `dface`.
- `tools/gen_pack.py`: Haltungen `BEHEMOTH_POSE_NAMES` mit Skelett (`rig`) wie Michael. Neu: **Griffrechnung** – für
  jede Haltung wird die rechte Klaue an einen Zielpunkt gelegt, die Axt in eine Richtung gedreht und der linke Arm so
  gerechnet, dass die Klaue am Stiel sitzt (Abweichung meist unter 0,1 Pixel, beim Ausholen/Zuschlagen 2–2,5 Pixel,
  die Klaue umfasst den Stiel trotzdem). Neue Pose-Op `"="` richtet ein Teil absolut aus. Gebeugte Knie (ducken,
  stampfen) werden automatisch auf den Boden gesetzt. `python tools/gen_pack.py --behemoth` rendert die Haltungen.
- Neu `boss/BehemothFigure` (Haltungen, Modell); die Anzeige nutzt `MichaelFigure` (Displays, Überblendung übers
  Skelett), die nur an Modell und Skelett hängt.
- `StatueModels` lädt `behemoth`, `Site` stellt ihn im Nether-Kloster auf (`ensureBehemoth`), Befehl `/fr behemoth`.
- Ressourcenpaket: nur neue Dateien (`statue/behemoth/…`, Texturen `behemoth.png`, `behemoth_hell.png`,
  `eyes_behemoth.png`); alle bisherigen Dateien sind pixelgleich (geprüft).

## Geprüft

- Skelett gegen Haltungsmatrizen in Java nachgerechnet (mit JOML wie im Plugin): Abweichung höchstens 0,000001.
- Alle Modelle innerhalb der Minecraft-Grenzen (Koordinaten −16..32, UV 0..16).
- Gegen die Paper-API 26.3 (Build 227) übersetzt. Hinweis: Der Build lief hier ohne Gradle (Paket-Server nicht
  erreichbar) mit `javac --release 21`; das Plugin läuft unverändert auf dem Java-25-Server. Mit `./gradlew build`
  entsteht bei dir wie gewohnt eine Java-25-Fassung.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Gefällt dir die Gestalt (Proportionen Beine/Rumpf, Kopf, Hörner, Flügelgröße)?
2. Glutadern: zu viele, zu wenige, zu hell?
3. `/fr behemoth posen`: Bleibt die Axt in beiden Klauen, wirken die Haltungen passend für die drei Angriffe?
4. Größe 4 Blöcke in der Halle passend, oder `behemoth.scale` anpassen?
