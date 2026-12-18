# Forgotten Ruins 0.16.0 – Änderungen

Paper 26.3 · Stand 22.10.2026 · baut auf **0.15.1** auf
Umgesetzt aus der Roadmap: **Paket H, erster Teil** (BL1–BL6). Skin-System (BL7–BL9) und Ring des Ophaniel (BL10) folgen.
Vorschau: `docs/schaedel_vorschau.png` (Schädel von vorn, schräg, seitlich), `docs/belohnungen_vorschau.png` (alle Item-Bilder)

## Beim Update beachten

- **Das Ressourcenpaket ändert sich** (neuer Schädel, Sprachdateien). Spieler laden es beim nächsten Einloggen neu. Bei `mode: url` die neue `forgotten_ruins_resourcepack.zip` hochladen. Alle bisherigen Dateien sind unverändert.
- `balance.yml` wird auf **Stand 3** gebracht. Angepasst wird nur, was noch auf dem alten Standard steht: `items.rewards.statue-scale.ophaniel` 0.4 → **1.0**, `…beelzebub` 0.75 → **1.35**.
- Neue Werte (fehlen sie in der Datei, gelten die Standardwerte): `items.rewards.eye.wave.*`, `items.rewards.eye.devil-countdown-factor`, `items.rewards.ophaniel-statue.peace-radius`, `items.rewards.beelzebub-statue.flee-radius`.
- **Schon aufgestellte Boss-Statuen wachsen** beim Laden auf die neue Größe. Steht eine zu niedrig, ragt sie in die Decke. Einfach einsammeln (Schlag) und neu aufstellen.
- **Wurde Beelzebub schon besiegt,** legt das Plugin den Schädel 5 s nach dem Start in seine Belohnungstruhe am Todesort. Wo genau, steht im Log („Schädel des Beelzebub ist zurückgekehrt: …“). Fehlt die Truhe, entsteht dort eine neue.
- `config.yml` und Welten bleiben unverändert.

## BL1 · Statue des Ophaniel: Frieden

Aufgestellt macht sie alle Mobs im Umkreis von **12 Blöcken** friedlich:

- Mobs in diesem Umkreis nehmen nichts ins Visier und lassen ihr Ziel los. Ebenso Mobs von außerhalb, deren Ziel darin steht.
- Angriffe von Mobs (auch Pfeile und Feuerbälle) verpuffen. Creeper zünden nicht.
- Nicht betroffen: Bosse (Wither, Wärter, Enderdrache, Großer Wächter, Ophaniel, Beelzebub), Statuen, Diener und gezähmte Tiere.
- Alle 2 s schimmert ein goldener Kreis am Rand des Umkreises, solange ein Spieler in der Nähe ist.
- Wert: `items.rewards.ophaniel-statue.peace-radius`.

## BL2 · Statue des Beelzebub: Statuen fliehen

Aufgestellt vertreibt sie die Statuen aus ihrem Umkreis von **12 Blöcken**:

- Eine jagende Statue in diesem Umkreis flieht hinaus. Sie bleibt dabei eine Statue: Solange sie jemand sieht, ist sie Stein. Ungesehen verschwindet sie an eine Stelle 2–7 Blöcke außerhalb, bevorzugt hinter sich und nur dorthin, wo niemand hinsieht. Gelingt das nicht, läuft sie weg.
- Steht ihr Ziel im Umkreis, kommt sie nicht herein. Sie wartet draußen regungslos. Wer bei der Statue steht, ist also vor allen Statuen sicher.
- Statuen auf ihren Sockeln bleiben stehen. Es geht nur um wache Statuen, große wie kleine, Engel wie Teufel.
- Wert: `items.rewards.beelzebub-statue.flee-radius`.

## BL3 · Originalgröße

| Statue | vorher | jetzt |
|---|---|---|
| Ophaniel | Ringe 2,1 Blöcke | Ringe **5,2 Blöcke** wie beim Boss, Lichtkern in 2,95 Blöcken Höhe |
| Beelzebub | etwa 2,3 Blöcke hoch | etwa **4,2 Blöcke** wie der Boss (Maßstab 1,35) |

- Zum Aufstellen muss über dem Block eine Säule frei sein: **6 Blöcke** für Ophaniel, **5** für Beelzebub. In die Breite darf die Figur in Wände ragen.
- Die Klickfläche wächst mit.
- Werte: `items.rewards.statue-scale.ophaniel | beelzebub`. Nach `/fr reload` passen sich alle geladenen Statuen an.

## BL4 · Auge des Ophanim: zwei Angriffe

| Klick | Wirkung | Abklingzeit |
|---|---|---|
| **Linksklick** (in die Luft, auf einen Block oder ein Wesen) | Leuchtball wie bisher: gerade, etwas langsam, 6 Schaden im Umkreis von 2,5 Blöcken | 3 s |
| **Rechtsklick** | **Heilige Druckwelle:** ein goldener Lichtring läuft vom Träger aus bis 6 Blöcke. Jedes Wesen, über das er läuft, bekommt einmal 5 Schaden und wird weggestoßen | 10 s |

- Spieler, eigene Tiere und Rüstungsständer trifft beides nicht.
- Mit dem Auge in der Hand baut man nichts mehr ab und schlägt nicht zu. Der Linksklick ist der Leuchtball. Aufgestellte Boss-Statuen sammelt der Schlag weiter ein.
- Die Anzeige der Abklingzeit am Gegenstand gilt der Druckwelle. Der Leuchtball hat seine Abklingzeit ohne Anzeige.
- Werte: `items.rewards.eye.*` (Leuchtball) und `items.rewards.eye.wave.damage | radius | knockback | speed | cooldown-seconds`.

## BL5 · Auge des Ophanim: Teufelsstatuen erwachen schneller

Hält einer der Spieler das Auge **in einer Hand**, wenn der Countdown an einem Ort mit Teufelsstatue beginnt (Kirche, Friedhof, Altar), läuft er nur **halb so lange**. Das ist das Gegenstück zum Herz des Beelzebub, das Engelsstatuen schneller weckt. Treffen beide zu, gilt der kürzere Countdown.
Wert: `items.rewards.eye.devil-countdown-factor` (0,5).

## BL6 · Schädel des Beelzebub

- Neue, vierte Belohnung des Beelzebub. Wie alle Belohnungen gibt es ihn **nur einmal pro Server**, mit demselben Schutz vor Verlust und Vervielfältigung.
- **Tragen:** Rechtsklick oder in den Helmplatz legen. Auf dem Kopf sitzt das 3D-Modell: fahlgrüner Schädel mit Brauenwulst, glühenden roten Schlitzaugen, Reißzähnen und nach außen geschwungenen Widderhörnern mit roten Spitzen. In der Hand, am Boden und im Rahmen ebenfalls als Modell, im Inventar als flaches Bild.
- Nur Aussehen, kein Rüstungsschutz. Mit BL8 wird er später zum Skin für Helme.
- Spender legen ihn niemandem an, damit ihn kein Mob bekommt.
- Ein neuer Sieg über Beelzebub legt ihn mit in die Truhe. Ist Beelzebub schon besiegt, siehe oben unter „Beim Update“.
- Befehle wie bei den anderen: `/fr give reward skull`, `/fr reward restore skull`, `/fr reward revoke skull`.

## Technik

- Neue Teile: `reward/BossStatues` (Zonen, Größe, Platzprüfung), `reward/RewardManager` (Frieden, Auge, Nachlieferung), `reward/RewardEffects` (Druckwelle), `statue/Statue` (Flucht), `site/Site` (Countdown), `tools/gen_rewards.py` (Schädel-Modell, Bild, Vorschau).
- Gebaut mit JDK 25 gegen die Paper-API-Quellen (Stand `main`, 26.3). Zur Kontrolle wurde 0.15.1 mit derselben Umgebung neu gebaut: alle 152 Klassen sind Byte für Byte gleich mit dem gelieferten Jar.

## Nicht im Spiel getestet

Kompiliert, Ressourcenpaket geprüft (alle bisherigen Dateien gleich, Schädel-Modell gültig: 25 Quader, nur erlaubte Drehungen), Vorschau gerendert. Im Spiel bitte prüfen:

1. **Schädel auf dem Kopf:** Sitzt er richtig (Höhe, Gesicht vorn)? Die Lage auf dem Kopf habe ich nur geschätzt. Falls er zu hoch oder zu tief sitzt, ist das ein Wert im Modell.
2. **Statuen aufstellen:** Beide in voller Größe, Ringe drehen sich. Eine schon aufgestellte Statue aus 0.15 wächst beim Laden mit.
3. **Frieden:** Zombie oder Skelett neben der Ophaniel-Statue greift nicht an, Creeper zündet nicht. Ein Stück weiter weg greifen sie wieder an.
4. **Flucht:** Eine Statue mit `/fr summon <engel|teufel>` (jagt im Überlebensmodus den nächsten Spieler) oder in einer Kirche wecken, zur Beelzebub-Statue laufen, wegschauen. Die Statue ist weg und wartet draußen.
5. **Auge:** Linksklick Leuchtball (auch auf ein Wesen), Rechtsklick Druckwelle. Abbauen mit dem Auge in der Hand geht nicht mehr. `/fr cooldowns` setzt beide Abklingzeiten zurück.
6. **Countdown:** Mit dem Auge in der Hand in eine Kirche mit Teufelsstatue: 60 s statt 2 min.

---

# 0.16.1 – Anpassungen nach dem ersten Test

**Schädel größer:** Auf dem Kopf ist der Schädel jetzt 1,6-mal so groß und sitzt etwas tiefer. Er umschließt den Spielerkopf, die Hörner stehen seitlich ab, der Kiefer reicht unter das Kinn. Hand, Boden, Rahmen und Inventar bleiben wie gehabt. Das Ressourcenpaket ändert sich (bei `mode: url` hochladen).

**Statue des Beelzebub erschreckt alle Mobs:** Nicht nur Statuen, sondern alle Mobs im Umkreis von 12 Blöcken (Monster wie Tiere) lassen ihr Ziel los und rennen hinaus. Drinnen nehmen sie nichts ins Visier, Creeper zünden nicht. Am Rand steigen alle 2 s Rauch und kleine Flammen auf. Nicht betroffen: Bosse, Diener, gezähmte, angeleinte und gerittene Tiere. Statuen fliehen wie in 0.16.0. Unterschied zur Ophaniel-Statue: Dort bleiben die Mobs friedlich stehen, hier fliehen sie.

**Auge des Ophanim, Linksklick über die Ladeanzeige:** Die Abklingzeit des Leuchtballs ist jetzt das Schwert-Symbol unter dem Fadenkreuz, wie bei jeder Waffe. Das Auge hat dafür eine Angriffsgeschwindigkeit von 0,33 (= 3 s). Ein Ball fliegt nur, wenn die Anzeige voll ist. Jeder Linksklick lädt sie neu, auch ein zu früher. Wer zu früh klickt, muss also wieder die ganzen 3 s warten, genau wie bei einem Schwert. Vorhandene Augen werden innerhalb einer Sekunde automatisch angepasst. Auch nach einer Änderung von `items.rewards.eye.cooldown-seconds` und `/fr reload`. Die Anzeige am Gegenstand selbst (Rechtsklick, Druckwelle) bleibt.
