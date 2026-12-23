# Forgotten Ruins 0.26.0 – Michael, Schritt 2: der Kampf

Stand 27.10.2026 · baut auf 0.25.1 auf. Ressourcenpaket **unverändert** (das von 0.25.0 bleibt). Neue Welt oder ein neu gesetztes Kloster (der Bauplan kennt jetzt Kampfzone und Fallgitter).

## Was sich ändert

**Michael kämpft.** Sobald ein Spieler (Überleben oder Abenteuer) die **erste Stufe der Freitreppe** in die Halle betritt:

1. Vor der Empore fällt ein **Fallgitter** aus Eisenstangen und schließt den Gang zum Labyrinth. Abbauen, Sprengen und Kolben gehen nicht.
2. Michael **erwacht** (2 s): richtet sich mit weit geöffneten Flügeln auf, die Augen glühen, Titel „Michael erwacht“.
3. Er steigt vom Sockel und geht auf den nächsten Spieler los. Er bewegt sich frei (auch wenn man hinsieht), teleportiert sich nicht und bleibt in der Halle. Keine Phasen.

**Verwundbar nur unter dem Trank des Zerfalls**, sonst prallen alle Waffen ab. Der Zerfall hält so lange wie bei den Statuen (`decay-seconds`), der Schaden folgt denselben Regeln: Spitzhacke voll, andere Waffen ein Anteil. Solange er verwundbar ist, rieselt Kies von ihm und die Bossleiste wird weiß.

**Angriffe:**

| Angriff | Ablauf | Schaden |
|---|---|---|
| **Schwertschlag** | holt über die rechte Schulter aus (0,6 s), Hieb schräg nach vorn, trifft im Bogen vor ihm (4 Blöcke), stößt zurück | 8 |
| **Heilige Druckwelle** | Schwert zum Himmel (1,5 s, Licht sammelt sich an der Klinge), kniet und rammt es in den Boden; ein Lichtring wächst in 0,4 s auf 6 Blöcke, stößt nach außen. Über den Ring springen geht | 10 |
| **Schildblock** | hält den Schild vor sich: **4 s** lang wird jeder Treffer von vorn (120°) geblockt, danach **8 s** Pause. Er hebt ihn, wenn man ihn unter Zerfall von vorn trifft, und ab und zu von sich aus. Von hinten und von der Seite trifft man | – |

Die Druckwelle nutzt er, wenn mehrere nah sind oder jemand außer Schwertreichweite steht (alle 10 s höchstens), sonst schlägt er zu (alle 1,5 s).

**Leben:** 200 (Bossleiste für alle in der Halle).

**Sieg:** Michael zerfällt zu Staub, „Michael ist besiegt“, das Gitter geht auf. Er erscheint **nie wieder** (Belohnungen kommen in Schritt 3).

**Niederlage:** Ist 3 s lang kein lebender Kämpfer mehr in der Halle (alle gestorben oder offline), geht das Gitter auf. Michael steht wieder unversehrt in Wachhaltung auf dem Sockel, und **alle Statuen des Klosters setzen sich zurück**: auch getötete stehen wieder auf ihren Sockeln, der Countdown beginnt von vorn, die Kerzen brennen wieder.

Startet der Server mitten im Kampf neu, geht das Gitter beim Laden auf und Michael steht wieder auf dem Sockel.

## Testbefehle

| Befehl | was |
|---|---|
| `/fr michael` | Stand: wacht, kämpft (Leben, verwundbar?) oder besiegt |
| `/fr michael start` | Kampf beginnen, ohne die Treppe zu betreten |
| `/fr michael zerfall` | 60 s verwundbar, als hätte ein Trank getroffen |
| `/fr michael attack <schwertschlag/druckwelle/schildblock>` | Angriff sofort auslösen |
| `/fr michael reset` | abbrechen wie bei einer Niederlage (Statuen werden zurückgesetzt) |
| `/fr michael unlock` | Sieg zurücknehmen, Michael steht wieder |

## Einstellungen (balance.yml, `michael`)

`health` 200 · `sword-damage` 8 · `wave-damage` 10 · `shield-seconds` 4 · `shield-cooldown` 8 · dazu `speed`, `sword-reach`, `sword-cooldown`, `wave-radius`, `wave-cooldown`, `shield-angle`, `awaken-seconds`, `fail-seconds`, `hitbox-scale`. Alle Werte sind vorläufig.

## Technisches

- Neu `boss/MichaelBoss`: Körper ist ein unsichtbarer, vergrößerter Zombie ohne KI (wie bei Beelzebub), Wegfindung zum nächsten Kämpfer, Angriffe, Schild, Zerfall, Bossleiste. Die Figur folgt über `MichaelFigure.place` (Ort und Blickrichtung).
- `Site`: Kampfzone, Fallgitter (Eisenstangen, solange zu im Blockschutz), Start/Sieg/Niederlage, Zurücksetzen der Statuen. `SiteData`: `michaelDefeated`, `gateClosed`.
- Bauplan `layouts/monastery.json` (und `tools/build_monastery.py`): `arena` (Halle ab der ersten Treppenstufe) und `gate` (12 Blöcke an der Gangmündung). Die Vorlage selbst ist unverändert, dort ist alles frei.
- `SiteManager`: Treffer und Tod von Michael, Trank des Zerfalls. `StatueManager`: Waffenregel für Michael geteilt, Trank meldet Treffer auf Michael.

## Geprüft

- Gegen die echte Paper-API übersetzt.
- Kampfzone, Gitter und Sockel in allen vier Drehungen des Klosters nachgerechnet: Hin- und Rückrechnung stimmt, das Gitter steht quer zum Gang. In der Vorlage sind alle 12 Gitterblöcke Luft.
- Ressourcenpaket gegenüber 0.25.0 unverändert.
- **Nicht im Spiel getestet.** Besonders offen: ob die Wegfindung mit der großen Trefferbox um die Säulen und die Treppe hinauf gut klappt.

## Bitte prüfen

1. Neues Kloster setzen (`/place template forgotten_ruins:forgotten_monastery ~ ~-32 ~`, `/fr site adopt`), durchs Labyrinth oder direkt zur Empore: Fällt das Gitter beim Betreten der Treppe, und erwacht er?
2. Läuft er sauber vom Sockel, um die Säulen herum und die Treppe hinauf zur Empore?
3. Passen Schwertschlag und Druckwelle zur Animation (Treffer im richtigen Moment)? Ist die Druckwelle gut zu sehen und zu überspringen?
4. Schild: Blockt er von vorn und lässt Treffer von hinten durch? Fühlen sich 4 s / 8 s gut an?
5. Niederlage: Alle sterben, dann Gitter auf, Michael wieder auf dem Sockel, Statuen wieder auf ihren Sockeln?
6. Sieg (`/fr michael zerfall` hilft): zerfällt er, geht das Gitter auf, und bleibt er weg (auch nach Neustart)?
