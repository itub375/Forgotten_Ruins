# Forgotten Ruins 0.39.0 – Behemoth, Schritt 2: der Kampf

Stand 30.10.2026 · baut auf 0.38.1 auf. **Ressourcenpaket unverändert** (0.28.1). Bestehende Welt geht.

| Schritt | Inhalt | Version |
|---|---|---|
| 1 · Aussehen | Modell, Statue auf dem Sockel, Haltungen | 0.38.0 / 0.38.1 |
| **2 · Kampf** | Erwachen auf der Treppe, Gitter, Axtschlag, Feuerspucken, Bodenstampfer mit Magma-Rissen, Reset bei Niederlage | **0.39.0** |
| 3 · Belohnung | Karte zum Höllentor, Teufelsaxt, eigene Statue (ersetzt den Morax-Platzhalter), Bonusloot | – |

## Entscheidungen (30.10.2026)

- **Feuerspucken:** Flammenkegel vor ihm, der langsam mitdreht.
- **Bodenstampfer:** **echte Magma-Risse**, die nach ein paar Sekunden wieder zum alten Boden werden.
- Sonst wie bei Michael: erwacht, wenn ein Spieler die Treppe in die Arena betritt, der Eingang schließt sich; bewegt
  sich frei (auch beim Hinsehen), kein Teleport, bleibt in der Halle, keine Phasen, verwundbar nur unter Trank des
  Zerfalls; sterben alle Kämpfer oder verlassen die Halle, öffnet das Gitter und Behemoth samt Klosterstatuen setzt
  sich zurück.

## Ablauf

**Erwachen:** Behemoth richtet sich auf, brüllt (Verwüster und Drache), Schwarzsteinsplitter und Lava spritzen, die
Augen glühen. 2,5 s lang greift er nicht an und ist unverwundbar. Bossleiste rot (weiß, solange der Zerfall wirkt).

**Bewegung:** schwer und langsam (0,18 statt 0,23 wie Michael), dreht sich träge, stapft mit dumpfen Schritten und
Staub. Die Axt führt er nur in der Rechten.

## Angriffe

| Angriff | Ablauf | Ausweichen |
|---|---|---|
| **Axtschlag** | holt einhändig über die rechte Schulter aus (0,7 s), Hieb nach vorn unten; trifft im Bogen von gut 100° bis 4,5 Blöcke, stößt weg. 10 Schaden, alle 1,8 s | zur Seite oder hinter ihn |
| **Feuerspucken** | Luftholen (1 s, Funken ziehen ins Maul, Rauch aus den Nüstern), dann 2 s Flammenkegel (7 Blöcke, 50° Öffnung), dreht langsam mit (2,5°/Tick). Alle 0,25 s 3 Schaden und Brennen. Abklingzeit 9 s | seitlich aus dem Kegel oder hinter ihn |
| **Bodenstampfer** | geht in die Knie (0,6 s), springt und landet schwer: 8 Schaden und Rückstoß bis 3,5 Blöcke. Vom Landepunkt laufen **7 Magma-Risse** je 8 Blöcke sternförmig nach außen (ein Block pro Tick, leicht geschlängelt). Wer auf einem aufreißenden Block steht, nimmt 6 Schaden und brennt; danach wirkt das Magma selbst. Nach 5–6,5 s wird jeder Block wieder zum alten Boden. Abklingzeit 12 s | weg vom Landepunkt, nicht auf den Rissen stehen (Schleichen schützt vor Magma) |

Wann er was tut: Stehen mehrere Spieler nah bei ihm, stampft er (sonst ab und zu). Ist das Ziel in Reichweite der
Axt, schlägt er. Bleibt es auf Abstand (2,5–8 Blöcke), speit er Feuer.

**Magma-Risse** verändern nur feste, volle Bodenblöcke mit freiem Raum darüber und nur in der Halle: keine Truhen,
kein Gitter, nicht der Sockel. Solange ein Riss liegt, kann man ihn nicht abbauen. Alle Risse kommen sofort zurück bei
Sieg, Niederlage, `/fr behemoth reset` und beim normalen Abschalten des Servers. (Nur ein Absturz mitten in den
wenigen Sekunden würde Magma liegen lassen.)

**Sieg:** Behemoth zerbricht in Schwarzstein, Lava und Rauch, das Gitter öffnet sich, er erscheint nie wieder. Die
Belohnungstruhe kommt mit Schritt 3.

## Testbefehle

- `/fr behemoth` – Zustand (Leben, verwundbar, besiegt)
- `/fr behemoth start` – Kampf beginnen (wie Betreten der Treppe)
- `/fr behemoth attack axtschlag | feuer | stampfer` – Angriff sofort auslösen
- `/fr behemoth zerfall` – 60 s verwundbar
- `/fr behemoth reset` – abbrechen wie eine Niederlage
- `/fr behemoth unlock` – Sieg zurücknehmen, steht wieder auf dem Sockel
- `/fr behemoth pose <name>` / `posen` – nur, solange er auf dem Sockel steht

`/fr michael start` und `attack` im Nether-Kloster verweisen jetzt auf `/fr behemoth`.

## Werte

`balance.yml`, Abschnitt `behemoth` (vorläufig, Feinabstimmung machst du): `hitbox-scale` 2.0, `health` 250,
`speed` 0.18, `axe-damage` 10, `axe-reach` 4.5, `axe-cooldown` 1.8, `fire-damage` 3, `fire-range` 7, `fire-angle` 50,
`fire-seconds` 2, `fire-cooldown` 9, `stomp-damage` 8, `stomp-radius` 3.5, `crack-damage` 6, `crack-count` 7,
`crack-length` 8, `crack-seconds` 5, `stomp-cooldown` 12, `awaken-seconds` 2.5, `fail-seconds` 3. Fehlt ein Wert in
deiner `balance.yml`, gilt der Standard.

## Technisches

- Neu `boss/MiniBoss` (Schnittstelle für die Kloster-Bosse), `MichaelBoss` setzt sie um (unverändert im Verhalten).
- Neu `boss/BehemothBoss`: Körper wie bei Michael (unsichtbarer, vergrößerter Zombie ohne KI, feuerfest), die Figur
  folgt ihm. Risse wachsen über eine Warteliste und werden mit dem alten Blockzustand zurückgesetzt.
- `Site`: Michael und Behemoth teilen sich den Ablauf (Sockel, Treppe, Gitter, Niederlage, Sieg); welcher Boss
  erscheint, hängt am Nether bzw. an der Oberwelt. Die getrennte Behemoth-Statue aus 0.38 ist darin aufgegangen.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Erwacht er auf der Treppe, schließt das Gitter, folgt die Figur dem Körper sauber (auch beim Sprung)?
2. Flammenkegel: Sieht man ihn gut, trifft er da, wo die Flammen sind?
3. Magma-Risse: richtige Länge und Menge, kommen alle zurück (auch nach `/fr behemoth reset`)?
4. Tempo und Schaden fürs Erste ok?
