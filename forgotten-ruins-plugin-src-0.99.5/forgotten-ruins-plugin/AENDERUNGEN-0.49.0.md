# Forgotten Ruins 0.49.0 – Operation „SATANs Hell“, Paket 1A: Satan und die Diener

Erstes Paket der Roadmap „Operationen“ (SH1–SH4). Alles kompiliert gegen Paper 26.3 (Build 252); **im Spiel noch
nicht getestet**.

## SH1 · Beelzebub → Satan

Der Boss der Hölle heißt jetzt überall **Satan**, Titel **„Herrscher der Unterwelt“** (vorher „Herr der Fliegen“).

| Bereich | neu |
|---|---|
| Boss | Name „Satan“, Bossleiste und Titel, Meldungen im Kampf |
| Gegenstände | Schwert des Satans, Herz des Satans, Schädel des Satans, Statue des Satans |
| Codex | Seiten `satan`, `schwert_satan`, `statue_satan`; Titel „Satan, Herrscher der Unterwelt“; Aufgabe „Besiege Satan“ |
| Erfolge | `ruins/kill_satan` („Besiege Satan“) und die drei Seiten-Erfolge |
| Befehle | `/fr test boss satan`, `/fr boss unlock satan`, `/fr give reward satan_statue` |
| balance.yml | `bosses.satan`, `items.rewards.satan-statue`, `items.rewards.statue-scale.satan` |
| Intern | Klasse `SatanBoss`, Modell- und Texturpfade `statue/satan/…` im Ressourcenpaket |

**Ausnahme wie gewünscht:** Das Zauberbuch **„Beelzebubs Fliegen“** behält Namen, Codex-Seite
(`beelzebubs_fliegen`), Einstellungen (`enchantments.beelzebub`) und Befehl (`/fr give book beelzebub`).

Deine eigenen Werte gehen nicht verloren: Die `balance.yml` wird beim Start auf **Stand 9** gehoben, dabei ziehen
alle Werte unter `bosses.beelzebub` usw. an den neuen Platz um. Alte Einträge in `codex.json` und `rewards.json`
werden ebenfalls umbenannt.

Das Aussehen ist noch das alte (neues Modell kommt mit SH11), ebenso die Angriffe mit den Fliegenschwärmen (SH16/17).

## SH2 · Diener-Teufel

- **5 % Lebensraub:** Ein Teufel heilt sich um 5 % des Schadens, den er austeilt (an Spielern, Mobs und anderen
  Teufeln). Kleine dunkelrote Funken zeigen es. Satan selbst ist ausgenommen (bekommt mit SH18 eigene 10 %).
- **Feuerimmun:** waren sie schon (Feuer, Lava, Magma); geprüft, unverändert.
- **25 % Schaden an anderen Teufeln:** Bisher konnten sich Diener gar nicht verletzen. Jetzt kommt bei Teufel gegen
  Teufel ein Viertel an. Engel untereinander und Bosse bleiben unverletzbar für Diener.

## SH3 · Rauferei

Teufel greifen **Mobs und andere Teufel im Umkreis von 8 Blöcken** an, solange **kein Spieler näher ist als der
nächste Mob**. Kommt ein Spieler näher, lassen sie sofort ab (Prüfung alle 5 Ticks) und greifen ihn mit ihren
normalen Fähigkeiten an.

- Gegen Mobs benutzen sie einen einfachen **Schlag** (ausholen, zuschlagen; 6 Schaden, alle 1,5–2,5 s), nicht ihre
  Sonderfähigkeiten. Fliegende Teufel (Focalor, Malphas) fliegen dafür an den Gegner heran.
- Nicht angegriffen werden: Bosse, Statuen, Engel, die Fliegen des Zauberbuchs.
- Getroffene Mobs wehren sich ganz normal.
- Spieler im Kreativ- oder Zuschauermodus zählen nicht als „näher“. So lässt es sich gut beobachten.
- `/fr diener` zeigt bei einem raufenden Teufel „prügelt sich mit …“.

**Bitte beim Testen beachten:** Das gilt laut Vorgabe für alle Teufel, also **auch für die Wellen in der Arena**.
Dort stehen die Teufel dicht beieinander und prügeln sich, bis du näher herankommst als ihr Nachbar. Wenn dir das den
jetzigen Kampf zu leicht macht: `/fr set servants.devil.brawl.in-arena false` (dann raufen nur die Teufel draußen).

## SH4 · Spawn in der Hölle

Teufel draußen erscheinen nicht mehr im Ring um einen Spieler, sondern **wie normale Mobs irgendwo in den geladenen
Chunks** der Hölle: mindestens 24 Blöcke von jedem Spieler entfernt, nicht in der Arena, nicht am Rückkehrportal,
nicht auf der Randmauer. Höchstens 10 gleichzeitig; weiter als 128 Blöcke von allen Spielern verschwinden sie.

Dazu: Teufel ohne Ziel **schlendern** jetzt ab und zu ein paar Blöcke weiter, statt starr zu stehen.

Der Himmel ist unverändert (Engel erscheinen wie bisher beim Spieler).

## Neue Werte in der balance.yml

| Pfad | Standard | Bedeutung |
|---|---|---|
| `servants.devil.lifesteal` | 0.05 | Lebensraub der Teufel |
| `servants.devil.damage-to-devils` | 0.25 | Anteil des Schadens an anderen Teufeln |
| `servants.devil.stroll` | true | Schlendern ohne Ziel |
| `servants.devil.brawl.enabled` | true | Rauferei an/aus |
| `servants.devil.brawl.in-arena` | true | auch in den Wellen der Arena |
| `servants.devil.brawl.radius` | 8 | Suchradius für Mobs und Teufel |
| `servants.devil.brawl.damage` | 6 | Schaden je Schlag |
| `servants.devil.brawl.reach` | 2.4 | Reichweite |
| `servants.devil.brawl.min-seconds` / `max-seconds` | 1.5 / 2.5 | Pause zwischen Schlägen |
| `dimensions.wild-servants.hell.natural-spawn` | true | false = altes Verhalten (Ring um den Spieler) |
| `dimensions.wild-servants.hell.max` | 10 | Obergrenze draußen in der Hölle |
| `dimensions.wild-servants.hell.min-player-distance` | 24 | Mindestabstand zu Spielern |
| `dimensions.wild-servants.hell.despawn-distance` | 128 | Entfernung, ab der sie verschwinden |

## Einspielen

Plugin und Ressourcenpaket (beides in der JAR, **Ressourcenpaket geändert**). Alte JAR löschen, **neue Welt**
(Erfolge im Datapack umbenannt).

## Testen

1. Start: Im Log steht „balance.yml auf Stand 9 gebracht (Beelzebub heißt jetzt Satan …)“, keine Fehler.
2. `/fr give reward satan_statue`, `sword`, `heart`, `skull`: Namen mit „Satans“. `/fr give book beelzebub`: Buch heißt
   weiter „Beelzebubs Fliegen“.
3. `/fr test boss satan`: Bossleiste „Satan“, Titel „Herrscher der Unterwelt“, Modell und Kampf wie bisher.
4. `/fr codex add <du> all`: Kapitel 7 zeigt „Satan, Herrscher der Unterwelt“, „Schwert des Satans“ usw.; Bilder da.
5. Rauferei (Kreativmodus): zweimal `/fr summon diener teufel 0` nebeneinander. Sie prügeln sich, verlieren aber nur
   langsam Leben. Dann einen Zombie daneben spawnen: wird angegriffen und stirbt deutlich schneller.
6. In den Überlebensmodus wechseln und näher herangehen als der Gegner: Der Teufel lässt ab und greift dich an.
7. Lebensraub: Lass dich von einem angeschlagenen Teufel treffen, `/fr diener` zeigt danach etwas mehr Leben.
8. `/fr dim hell`: Teufel stehen verstreut in der Landschaft (nicht alle um dich herum), schlendern, raufen mit
   Skeletten. `/fr diener` listet bis zu 10 mit „Gruppe wild:hell“.
9. Flieger: `/fr summon diener teufel 3` und `5` neben einem Zombie: fliegen heran und schlagen zu.
