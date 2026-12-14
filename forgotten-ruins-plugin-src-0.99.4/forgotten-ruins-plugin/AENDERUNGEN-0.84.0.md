# Forgotten Ruins 0.84.0 – Schadens-Labor

Stand 09.12.2026 · baut auf 0.83.0 auf · Ressourcenpaket und `balance.yml` unverändert (neue Labor-Welt `fr_labor`).

Mit dem Labor stellst du einen Boss oder Diener auf, löst einzelne Angriffe aus und siehst **wo** und **wie viel** Schaden
ankommt. Damit soll sich der Schaden balancieren lassen.

## Los geht's

| Befehl | Was passiert |
|---|---|
| `/fr labor` | in die Labor-Welt (leere Welt mit Testplattform) |
| `/fr labor figur michael` / `behemoth` | Mini-Boss in die Mitte der Plattform |
| `/fr labor figur engel <name>` / `teufel <name>` | Diener, z. B. `engel camael`, `teufel morax` (Namen werden vorgeschlagen, `0`–`5` geht auch) |
| `/fr labor arena satan [phase]` / `arena ophaniel [phase]` | Satan bzw. Ophaniel **in ihrer eigenen Arena** |
| `/fr labor angriff <name>` | Angriff auslösen (Namen werden vorgeschlagen) |
| `/fr labor wert` | alle Schadens-, Radius- und Reichweitenwerte der Figur anzeigen |
| `/fr labor wert <pfad> <wert>` | Wert ändern, in der `balance.yml` speichern, sofort neu auslösen |
| `/fr labor leeren` | Markierungen und Zonen entfernen |
| `/fr labor verlassen` | zurück: Leben, Spielmodus und Ort wiederhergestellt |

**Warum Satan und Ophaniel in ihrer Arena:** Ihr Kampf hängt an Kolosseum und Kathedrale (Säulen, Lavaloch, Balkone,
Flughöhe). Dort läuft das Labor genauso: keine Wellen, kein Nachschub, keine Schuss-Engel und kein Chor. Der Boss greift
nur auf Befehl an.

## Die Testplattform

49 × 49 Blöcke mit Raster alle 5 Blöcke und weißen Ringen bei 5, 10, 15 und 20 Blöcken um die goldene Mitte.
Farbige Achsen: Nord gelb, Süd grün, Ost rot, West blau. Die Figur steht in der Mitte, du 6 Blöcke südlich mit Blick zu ihr.

## Was angezeigt wird

- **Trefferzone (gelb-orange Partikel):** Jeder Angriff zeichnet beim Zuschlagen die Fläche, die er **wirklich** prüft:
  Kreis, Kegel, Streifen, Kugel, Druckwelle als laufender Ring, Ophaniels geworfene Ringe als schräge Scheibe, sein
  Blick als Strahl, Lichtbälle als Flugbahn. Die Zone kommt direkt aus der Trefferprüfung im Code, ist also keine
  Nachbildung. Sie bleibt etwa 3 s stehen.
- **Treffer-Protokoll im Chat:** z. B.
  `Satan · seite: 10,0 roh → 6,4 nach Rüstung (3,2 ♥) · 4,1 Blöcke seitlich 62°`. „Roh“ ist der Wert aus der
  `balance.yml`, dahinter steht, was bei deiner Rüstung ankommt. Dazu kommen Abstand und Richtung vom Angreifer aus
  (vorn / seitlich / hinten, in Grad) und der Höhenunterschied.
- **Summe je Angriff:** Bei Angriffen mit mehreren Treffern (Feuerstrahl, Wirbel, Lied …) kommt 1,5 s nach dem letzten
  Treffer eine Zeile `Σ … : 5 Treffer, 15,0 roh → 9,8 nach Rüstung`.
- **Markierung am Trefferort:** roter Partikelstoß und eine schwebende Zahl `−6,4 (10,0)`, 20 s lang.
- **Vorschau je Spielerzahl:** Bei Bossen steht darunter, was der Angriff bei 1 / 2 / 3 / 4 Spielern roh machen würde
  (`bosses.player-scaling.<boss>.damage`; im Moment noch überall ×1,0).
- **Unverwundbar:** Im Labor hast du 1024 Leben und wirst jeden Tick voll geheilt. Treffer zählen trotzdem wie im echten
  Kampf, also auch mit der kurzen Schutzzeit nach einem Treffer. Darum zeigt das Protokoll bei Dauerangriffen die echte
  Trefferzahl.

## Werte im Test ändern

`/fr labor wert` listet z. B. für Satan `bosses.satan.attacks.oben.damage = 12` usw.
`/fr labor wert bosses.satan.attacks.oben.damage 15` speichert den Wert sofort in der `balance.yml`.

- Michael, Behemoth und Diener werden danach automatisch neu aufgestellt, damit der neue Wert gilt.
- Ophaniel startet in derselben Phase neu.
- Satan liest seine Werte bei jedem Angriff neu.

## Hinweise

- Das Labor schaltet dich auf Überleben (Angriffe treffen nur Spieler im Überlebens- oder Abenteuermodus). Beim
  Verlassen bekommst du deinen alten Modus zurück.
- Hast du den Testmodus (`/fr test`) an, fängt der die Treffer ab. Das Protokoll zeigt sie dann mit dem Zusatz
  „abgefangen“.
- Satans Magma-Risse und brennender Boden zählen als eigene Einträge („Magma“, „Nachbrennen“).

---

*Für Claude:* neues Paket `lab`: `LabZones` (watch/puppet-Sets, Formen CIRCLE/LINE/CONE/SPHERE/BOX/DISC/BEAM, Aufrufe
direkt an den Trefferprüfungen in Servant, ServantEffects, Choir, SatanGiant, MichaelBoss, BehemothBoss, OphanielBoss,
OphanielForm, HolyCrosses) und `DamageLab` (Welt `fr_labor`, Sessions, Protokoll MONITOR, Befehl `/fr labor`).
Passiv: `choose()` in Satan/Michael/Behemoth/OphanielForm, `pick()` in OphanielBoss, `chase()` im Diener fragen
`LabZones.puppet(body)`. `BossFight.startLab()/endLab()/lab()` (keine Posts, kein Nachschub). `PlayerScaling` public,
erkennt Labor-Mini-Bosse über `DamageLab.miniBossOf()`. `Servant.abilityName()`, `Servant.configPath()`.
