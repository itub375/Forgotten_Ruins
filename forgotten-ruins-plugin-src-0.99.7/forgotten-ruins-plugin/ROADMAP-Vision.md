# Forgotten Ruins – Roadmap „Vision“ (nach 0.19)

Stand 15.11.2026, 12. Fassung · baut auf **0.19.0** auf · Phase 1 in **0.20.0**, Phase 2 in **0.21.0**, Phase 3 in **0.22–0.28**, Phase 4 in **0.29.0**, Phase 5 in **0.30–0.42**, Phase 6 in **0.43–0.47** (offen nur noch CO5: Texte und 6 Bilder), Abschluss-Paket in **0.48.0** · Abhaken: `[ ]` → `[x]`

> **Stand auf einen Blick:** Alles außer **CO5** (18 Lore-Texte und 6 Bilder im Codex) ist umgesetzt. Getestet und abgenommen (15.11.): Michael mit Belohnung, Strukturgenerierung (Oberwelt und Nether), Gemälde, Prüfpunkte aus 0.19. Ideen für danach stehen in `IDEEN-nach-Vision.md` und kommen in die nächste Roadmap.

---

## Legende

| Spalte | Werte |
|---|---|
| **Aufwand** | 🟢 leicht · 🟡 mittel (neue Mechanik, mehrere Klassen) · 🔴 schwer (Modelle, Weltgenerierung, viel Testen) |
| **Prio** | **A** Kern der Vision bzw. blockiert andere Punkte · **B** wichtig · **C** Feinschliff |
| **braucht** | Punkte, die vorher fertig sein müssen |

**Vorher:** ~~Die drei Prüfpunkte aus 0.19 (Intro-Klang, Ring gegen Diener-Geschosse, Ring gegen Ophaniel) im Spiel testen.~~ *(geprüft, 15.11.)*

**Keine Migration nötig:** Getestet wird lokal, jede Version startet mit einer neuen Welt. Alte Tore, Statuen und Orte müssen nicht umgebaut werden.

---

## Reihenfolge auf einen Blick

```
Phase 1  Fundament + Kleinkram ──┐
Phase 2  Modelle V3–V5 ──────────┼──► Phase 3  Kloster (Oberwelt) + Michael + 7er-Tor
                                 │                    │
                                 └──► Phase 4  Diener V3–V5 im Himmel/Hölle
                                                      │
                                      Phase 5  Nether ◄┘
                                                      │
                                      Phase 6  Codex-Buch, Aufgaben, Gemälde
```

Codex-**Mechanik** (CO1–CO3) kann ab Phase 3 parallel mit Platzhalterseiten laufen. Die **Texte** kommen zuletzt.

---

## Phase 1 · Fundament und schnelle Gewinne (0.20.0 ✓)

| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **GR1** | Figurensystem auf **6 Varianten** (v0–v5) erweitern; je Ort festlegbar, welche erscheinen: alte Orte v0–v2, Kloster v3–v5 | A | 🟡 | – |
| [x] | **GR2** | Welt-Regel: **Oberwelt nur Engel, Nether nur Teufel** (in allen Orten) | A | 🟢 | – |
| [x] | **GR3** | Orte merken sich ihre Welt (Oberwelt/Nether); Ortssuche und Karten je Welt | A | 🟡 | – |
| [x] | **KL1** | Fortschritte **„Stairway to Heaven“** und **„Highway to Hell“** beim Durchschreiten der Portale | B | 🟢 | – |
| [x] | **KL2** | **Boss-Bonusloot** (Netherit, Diamanten, Smaragde) für alle 4 Bosse, große Bosse deutlich mehr als Mini-Bosse | B | 🟢 | – |
| [x] | **KL3** | **Kartenkette**: 50 % Chance pro Ort, Karte zeigt immer zum nächstgrößeren Ort. Teil 1: **Altar → Friedhof → Kirche** | B | 🟢 | GR3 |
| [x] | **KL4** | **Trophäenchance** für alle Statuen auf **40 %** (seit 0.27: **50 %**, dazu 75 % Trank des Zerfalls) | B | 🟢 | – |
| [x] | **NA1** | **Namen** für alle Figuren statt „v0“ (Teufel nach der *Pseudomonarchia Daemonum*, Engel offen), siehe Vorschläge unten | C | 🟢 | – |

**Umgesetzt in 0.20.0** (Einzelheiten in `AENDERUNGEN-0.20.md`). Name für **Teufel v0**: bleibt **Asmoday** (Entscheidung 15.11.). Bis Phase 5 gibt es durch GR2 keine Teufel in der Oberwelt, das Höllentor geht nur mit Testbefehlen oder `sites.world-rule: false` auf. Die Torkarte (10 %) liegt in der Kirche, bis das Kloster in Schritt 4 von selbst entsteht.

## Phase 2 · Neue Modelle V3–V5 (0.21.0 ✓)

Je Figur **4 Designs**: ① Statue (verwittert) · ② Statue mit Bewuchs · ③ heile Statue (Himmel/Hölle) · ④ Diener (lebendig). Macht **24 Modelle**.

| ✓ | ID | Figur | Design | Prio | Aufwand |
|---|---|---|---|---|---|
| [x] | **MO1** | Engel V3 | mit **Stab** | A | 🔴 |
| [x] | **MO2** | Engel V4 | mit **Trompete**, etwas kleiner (Vorlage: Posaunenengel) | A | 🔴 |
| [x] | **MO3** | Engel V5 | mit **Hellebarde**, etwas größer (Vorlage: Hellebarde mit Quaste) | A | 🔴 |
| [x] | **MO4** | Teufel V3 | mit **Dreizack** und Flügeln | A | 🔴 |
| [x] | **MO5** | Teufel V4 | **etwas größer und fetter**, klobig, mit schwerer **Keule** (Vorlage: beschlagene Eisenkeule) | A | 🔴 |
| [x] | **MO6** | Teufel V5 | klein, mit Flügeln, Trankgürtel | A | 🔴 |
| [x] | **MO7** | alle Teufel | Design ② mit **Nether-Bewuchs** (Karmesin-/Wirrpilz, Trauerranken, Netherwarzen) statt Moos, da Teufel nur noch im Nether stehen | C | 🟡 |
| [x] | **MO8** | alle neuen | Trefferboxen in `balance.yml` | B | 🟢 |

Engel (MO1–3) zuerst, die brauchen wir für das Oberwelt-Kloster. Teufel (MO4–6) erst vor Phase 5.

**Umgesetzt in 0.21.0** (alle sechs Figuren auf einmal, Übersicht `docs/figuren_v3_v5.png`, Einzelheiten in `AENDERUNGEN-0.21.md`). Diener-Haltungen für Phase 4 sind schon angelegt (Schild, Lieder, Wirbel, Sturz, Keulenwurf, Schweben). Bis Phase 4 kämpfen die neuen Diener mit den Fähigkeiten von v0–v2.

## Phase 3 · Kloster in der Oberwelt (0.22–0.28 ✓, Scriptorium 0.44.0 ✓)

### Bau in vier Schritten (Entscheidung 24.10.2026)

Der erste Wurf (0.22.0/0.22.1: kleines Kloster, Labyrinth als geschlossene 2×2-Kammern, keine Statuen beim Selberplatzieren) ist verworfen. Jetzt langsam, Schritt für Schritt, jeweils mit Test im Spiel:

| ✓ | Schritt | Inhalt | Version |
|---|---|---|---|
| [x] | **1 · Oberbau** | Neu nach Kloster Seeon (Luftbild), rund 100 × 100: Konventbau 67 × 67 mit Garten-Innenhof (4 Beete, Brunnen) und Flurring, über 30 Räume auf 2 Geschossen, Klosterkirche mit 2 Zwiebeltürmen, Flachdecke, barockem Hochaltar und Kanzel am Pfeiler, kleiner Kreuzgang, Sakristei mit Schatzkammer, Westbau, Wirtschaftsflügel mit Gemüsegarten. Hell (Kalzit/Quarz, Sandstein, rote Ziegel). Verfall: Einsturz im Ostflügel, verwilderte Südostecke, viele Spinnweben, kaputte Böden und Wände | 0.22.2, Nachbesserung 0.22.3 ✓ |
| [x] | **2 · Keller** | Kellerabgang im NO-Eckzimmer, Vorkammer mit Countdown-Kerzen, Ebene 1 und 2 **echtes Labyrinth** (14 × 14 Zellen, Gänge 3 breit, 5 hoch), je 2 Kammern und 3 Truhen in Sackgassen, Ebene 3 Bosshalle 33 × 33 mit Empore und Michaels Sockel. Mit `/place` das Labyrinth aus der Vorlage, vom Plugin gebaut je Kloster ein eigenes (`/fr site maze neu`) | 0.22.4, zufällig 0.22.5 ✓ |
| [x] | **3 · Statuen** | 5 Engel mit fester Figur: Gabriel in der Klosterkirche vor dem Hochaltar, Raphael auf der Brunnensäule im Innenhof, Ebene 1 Raphael und Camael in den Beinhäusern, Ebene 2 Camael in der östlichen Krypta. Keller: erwachen nach dem Countdown, wenn man ihre Ebene betritt. Oben: erwachen nach dem Countdown, wenn man wieder hochkommt (Rückweg). Leine 15 s je Bereich. `/fr site adopt` macht ein mit `/place` gesetztes Kloster zum Ort | 0.23.0, Nachbesserung 0.23.1 ✓ |
| [x] | **4 · Generierung** | Spawnt natürlich (Strukturset, Abstand 64 Chunks), Biome wie die Kirche plus Strände, erhöht auf einem Sockel (75-%-Höhe + 1), Böschung bzw. Stützmauer/Kaimauer, Küste bis 35 % Wasser, Unterbau aufgefüllt, Bäume ganz oder gar nicht, Höhlen unter Kloster und Böschung bis unter den Bossraum gefüllt, nichts schwebt darüber | 0.24.0, Nachbesserung 0.24.1, 0.24.2 ✓ |

Die Punkte KO1–KO6 werden in diesen Schritten erledigt:

| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **KO1** | Klosteranlage: Vierflügelbau um einen **Innenhof** mit Kreuzgang, Klosterkirche, **2 Ebenen** überirdisch, **Gebetssaal über beide Ebenen** (Vorlage: Luftbild) – *Schritt 1* | A | 🔴 | – |
| [x] | **KO2** | Keller über **3 Ebenen**: Ebene 1 und 2 **Labyrinth**, Ebene 3 hohe **Bosshalle** (Platz für eine 3–4 Blöcke große Statue) – *Schritt 2* | A | 🔴 | KO1 |
| [x] | **KO3** | Labyrinth-Generator (jedes Kloster anders, Sackgassen mit Beute). Statuen jagen im Labyrinth: **Katz-und-Maus-Spiel** – *Schritt 2/3* | A | 🟡 | KO2 |
| [x] | **KO4** | Gelände, Biome, Mindestabstand, Einbindung (wie Kirche) – *Schritt 4* | A | 🟡 | KO1 |
| [x] | **KO5** | Statuen **V3–V5** im Kloster (2 oben, 3 unten), Aktivierung und Countdown – *Schritt 3* | A | 🟡 | GR1, MO1–3 |
| [x] | **KO6** | **Scriptorium**: Schreibsaal mit Pulten (14 Pulte stehen seit 0.22.2), dort liegen die Kloster-Seiten (bis zu 3) *(0.44.0)* | B | 🟡 | KO1, CO2 |

### Mini-Boss Michael (in drei Schritten, Entscheidung 24.10.2026)

| ✓ | Schritt | Inhalt | Version |
|---|---|---|---|
| [x] | **1 · Aussehen** | Engelsritter (Plattenrüstung, Federflügel, Langschwert, Dreieckschild, Umhang), gut 3,3 Blöcke, steht als Statue („wacht“) auf dem Sockel. 10 Haltungen: bereit, 2 Schritte, ausholen, zuschlagen, schild, aufladen, druckwelle, erwachen, wacht. Leuchtende Augen, Himmelsfassung. Test: `/fr michael pose <name>`, `/fr michael posen` | 0.25.0, Überblendung 0.25.1 ✓ |
| [x] | **2 · Kampf** | Erste Treppenstufe → Fallgitter fällt, Michael erwacht. **Keine Phasen**, 200 Leben, nur unter Zerfall verwundbar. Schwertschlag 8, Heilige Druckwelle 10 (Ring, 6 Blöcke), **Schildblock** 4 s von vorn, 8 s Pause. Sieg: Gitter auf, nie wieder. Niederlage (alle tot/weg): Gitter auf, Michael und alle Klosterstatuen zurückgesetzt. Test: `/fr michael start/zerfall/attack/reset/unlock` | 0.26.0 ✓ (getestet 15.11.) |
| [x] | **3 · Belohnung** | Truhe „Michaels Vermächtnis“ am Todesort: Engelsschwert, **Statue des Michael** (Trophäe Engel v10: aufstellbar, 4 Haltungen, Totem wie eine Engelstrophäe), Karte zum Himmelstor, Bonusbeute (Mini-Boss). Statuen lassen keine Waffen mehr fallen: 50 % Trophäe und 75 % Trank des Zerfalls. `/fr give totemset` gibt alle 6 Figuren, `/fr give michael` | 0.27.0 ✓ (getestet 15.11.) |

| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **MB1** | Grundmechanik Mini-Boss: **Statue, 3–4 Blöcke groß**, bewegt sich **frei** (auch wenn man hinsieht), **teleportiert sich nicht**, verlässt die Arena nicht. Schaden **nur unter Trank des Zerfalls**. Ist kein Spieler mehr in der Arena: volle Heilung, geht zu seinem Sockel zurück und wartet. Nach dem Sieg nie wieder – *Schritt 2, 0.26.0* | A | 🔴 | KO2 ✓ |
| [x] | **MB2** | **Michael** (Engelsritter): Flügel, Schwert, Schild · Schwertschlag · Heilige Druckwelle · Schildblock – *Modell 0.25, Angriffe 0.26.0* | A | 🔴 | MB1 |
| [x] | **MB3** | Drops: **Karte zum Himmelstor**, **Engelsschwert** (immer), **eigene Statue**, Bonusloot – *Schritt 3, 0.27.0* | A | 🟢 | MB2, KL2 |
| [x] | **MB4** | Schwert und Axt **nicht mehr** von normalen Statuen – *Schritt 3, 0.27.0* (Teufelsaxt bis Behemoth nur per Befehl) | A | 🟢 | MB3 (sonst gibt es sie gar nicht) |

Vorbereitet: Sockel (`boss`), Arena (`hall`) und Kerzen stehen im Bauplan des Klosters (Halle 33 × 33, 11 hoch, seit 0.22.4).

### Tore

| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **TO1** | Tor wird **erst gebaut, wenn die erste Kloster-Karte entsteht**; weitere Karten zeigen auf dasselbe Tor. *0.28: Himmelstor; Lage wie bisher 2000–5000 vom Spawn, dazu mind. 500 Blöcke von jedem Bett (`gates.bed-distance`)* | A | 🟡 | MB3 |
| [x] | **TO2** | **7 Sockel**: je eine Statue v0–v5 seitlich mit Blick zur Mitte, Mini-Boss-Statue mittig vor dem Tor. *0.28: Halbkreis um einen Platz, Michael in der Mitte, fester Sockel je Figur mit Namensschild, Insel breiter* | A | 🟡 | GR1 |
| [x] | **TO3** | **Ritual**: Jede eingesetzte Statue entzündet eine Feuerschale; die 7. löst eine kurze Sequenz aus (Himmel verdunkelt sich, Glocken bzw. Grollen). *0.28: Himmel wird für Spieler in der Nähe Mitternacht, drei Glockenschläge, Blitz, Portal öffnet; Grollen kommt mit dem Höllentor (NE6)* | C | 🟡 | TO2 |
| [x] | **KL5** | Kartenkette Teil 2: **Kirche → Kloster → Tor**. *Kirche → Kloster seit 0.22.0 (50 %), Michael bringt die Karte zum Himmelstor (0.27), das Tor entsteht mit ihr (0.28). Im Nether: NE7* | B | 🟢 | KO1 ✓, TO1 ✓, Schritt 4 ✓ |

**Umgesetzt in 0.28.0**, Nachbesserung **0.28.1** (gestufte Podeste, Kessel als Feuerschalen, Schilder nur mit Namen am Podestfuß, größere Insel). Einzelheiten in `AENDERUNGEN-0.28.md` und `AENDERUNGEN-0.28.1.md`, Vorschau `docs/himmelstor_*.png`. Das Höllentor bleibt bis Phase 5 beim alten Tempel mit 3 Sockeln.

## Phase 4 · Diener V3–V5 in Himmel und Hölle (0.29.0 ✓)

| ✓ | ID | Diener | Fähigkeit | Prio | Aufwand | braucht |
|---|---|---|---|---|---|---|
| [x] | **DI1** | Engel V3 (Stab) | schwebt stationär (leichtes Auf und Ab), teleportiert sich, gibt Verbündeten einen **Schild als Sphäre**: blockt Treffer **von vorne (120°)** mit **50 %**, hält **10 s**, Abklingzeit **10 s**, nicht auf sich selbst | B | 🟡 | MO1 |
| [x] | **DI2** | Engel V4 (Trompete) | **Heil-Lied** und **Schadens-Lied**, je max. 20 s, danach **mind. 20 s Pause**; langsam, hält Abstand; **ein Treffer bricht das Lied ab**, er teleportiert sich weg | B | 🔴 | MO2 |
| [x] | **DI3** | Engel V5 (Hellebarde) | **Wirbelangriff**, langsam | B | 🟡 | MO3 |
| [x] | **DI4** | Teufel V3 (Dreizack) | fliegt dauerhaft, **Sturzangriff** durch den Spieler | B | 🟡 | MO4 |
| [x] | **DI5** | Teufel V4 (Keule) | langsam, **Flächenschlag**; **Keulenwurf** mit Flächenschaden beim Aufprall, muss sie danach selbst wieder aufheben (Spieler kann sie nicht nehmen) | B | 🔴 | MO5 |
| [x] | **DI6** | Teufel V5 (klein) | fliegt, wirft Tränke des **Schadens** oder **Gifts** | B | 🟡 | MO6 |
| [x] | **DI7** | Wellen und Außen-Spawns in Himmel/Hölle auf 6 Diener-Arten erweitern | B | 🟢 | DI1–6 |

Neue Klänge: zwei Trompetenlieder, Wirbel, Keulenaufschlag, Flügelschlag beim Sturz.

**Umgesetzt in 0.29.0** (Vanilla-Klänge, Ressourcenpaket unverändert). Schild = halber Schaden von vorne; Abklingzeit zählt ab Ende des Schilds. Einzelheiten in `AENDERUNGEN-0.29.md`.

## Phase 5 · Nether (0.30–0.42 ✓)

Im Nether gibt es **Altar, Kirche, Kloster und Höllentor**, aber **keine Friedhöfe**. **Altar, Kloster und Höllentor** stehen immer **auf dem Netherboden**. **Kirchen** hängen zu **70 % kopfüber** an einer Höhlendecke (Keller gehen dann nach oben in den Fels, der Turm hängt nach unten), zu 30 % stehen sie am Boden (Turm eingestürzt).

### Vorgehen in sechs Schritten (Entscheidung 28.10.2026)

| ✓ | Schritt | Inhalt | Version |
|---|---|---|---|
| [x] | **1 · Nether-Altar** | Bodenebenen unter der Decke, Lava wie Wasser, Nether-Boden/-Pflanzen/-Riesenpilze, Materialsatz **Schwarzstein** mit **Bewuchs nach Biom**, Raster 20 Chunks (~320 Blöcke), keine fremden Monster, `/fr nether …` mit Höhe | 0.30.0, 0.30.1 ✓ |
| [x] | **2 · Nether-Kirche am Boden** | Kirche mit Materialsatz, ohne Friedhof; Vorlauf (Orte entstehen vorab), Kirche auch am Wasser/an der Lava, Gewölbe aushöhlen, Turm eingestürzt, nie durchs Grundgestein, Mindestsichtbarkeit mit Gang zur offenen Höhle | 0.31.0–0.32.2 ✓ |
| [x] | **3 · Nether-Kloster am Boden** | Raster 36 Chunks (~580 Blöcke), gleiche Platzsuche wie die Kirche (Gewölbe, Sichtbarkeit, Grundgestein), beide Zwiebeltürme eingestürzt, Lavabrunnen, Netherwarzen-Garten, Labyrinth in Schwarzstein, Teufel V3–V5; Bosshalle leer bis Behemoth | 0.33.0 ✓ |
| [x] | **4 · Höllentor** (vorgezogen, Entscheidung 29.10.) | Schwebende Felsinsel im Nether wie die Himmelsinsel, ohne Treppe (Spieler finden selbst einen Weg), bei wenig Platz auf einem Felsstiel; 7 Sockel (Asmoday … Malphas, Behemoth in der Mitte), öffnet erst mit allen 7; Ritual mit Grollen, Beben, Lavafontänen, Ghast-Schrei; Karte aus den Nether-Klöstern (10 %) | 0.37.0 |
| [x] | **5 · Behemoth** | Aussehen → Kampf → Belohnung (wie Michael); bringt danach die Karte zum Höllentor, seine Statue ersetzt den Platzhalter. *Entschieden 30.10.: aufrechter, fetter Drache mit kurzen Beinen (Rumpf macht den Großteil aus), ca. 4 Blöcke, birnenförmig (unten am breitesten), Schwarzstein mit Glutadern, Axt einhändig in der Rechten; Angriffe Axtschlag, Feuerspucken, Bodenstampfer mit Lavarissen. 5.1 Aussehen in 0.38.0/0.38.1, 5.2 Kampf in 0.39.0 (Flammenkegel, echte Magma-Risse), 5.3 Belohnung in 0.40.0* | 0.38.0–0.40.0 ✓ |
| [x] | **5b · Kartenkette** | Altar → Kirche → Kloster → Tor im Nether. *Altar → Kirche neu, Kirche → Kloster in der Welt der Truhe, Kloster → Tor über Behemoth; Nether-Karten nennen die Höhe y* | 0.42.0 ✓ |
| [x] | **6 · Kopfüber-Kirchen** | Höhlendecken in der Weltgenerierung, Spiegelung, Absprung der Statuen. *Entschieden 30.10.: Platzsuche über die Weltgenerierung; kein Aufstieg (Spieler suchen sich selbst einen Weg); 70 % kopfüber in `balance.yml`; Turm steht und hängt nach unten; Statuen hängen, drehen sich beim Erwachen und landen auf festem Boden* | 0.41.0 ✓ |

| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **NE1** | Platzierung auf dem Netherboden + **düsterer Materialsatz** für alle Strukturen – *0.30 Altar, 0.31 Kirche, 0.33 Kloster* | A | 🟡 | GR3 |
| [x] | **NE2** | Nether-**Altar** und Nether-**Kirche** am Boden – *0.30–0.32.2* | A | 🟡 | NE1 |
| [x] | **NE3** | Nether-**Kloster** am Boden (Keller und Labyrinth nach unten) – *0.33.0* | A | 🔴 | NE1, KO1–3 |
| [x] | **NE4** | Statuen im Nether **immer aktiv** (kein Tag/Nacht) – *war schon so (Tageslicht nur in der Oberwelt); 0.30: kein Landeplatz mehr auf dem Nether-Dach* | A | 🟢 | NE2 |
| [x] | **NE5** | Keine fremden Monster (Ghasts, Piglins …) in und an den Strukturen – *0.30: alle Nether-Orte, 16 Blöcke ringsum, 32 darüber* | B | 🟢 | NE2 |
| [x] | **MB5** | **Behemoth** (Teufelsdrache): fett, drachenartig, Axt · Feuerspucken · Axtschlag · Bodenstampfer mit Lavarissen · Mechanik wie MB1 · Drops: Karte zum Höllentor, **Teufelsaxt**, eigene Statue, Bonusloot – *Modell und Haltungen 0.38.0, Kampf 0.39.0, Belohnung 0.40.0* | A | 🔴 | MB1, NE3 |
| [x] | **NE6** | **Höllentor im Nether**, gebaut beim ersten Fund der Karte (7 Sockel, Ritual) – *0.37.0: Insel ohne Treppe, Karte bis Behemoth aus den Nether-Klöstern, Behemoth-Statue als Platzhalter (Morax)* | A | 🟡 | TO1–3, MB5 |
| [x] | **NE7** | Kartenkette im Nether (**Altar → Kirche → Kloster → Höllentor**, ohne Friedhof) – *0.42.0: Altar → Kirche (50 %), Kirche → Nether-Kloster, Behemoth → Höllentor; Höhe y auf der Karte* | B | 🟢 | NE2, NE3, NE6 |
| [x] | **NE8** | **Kopfüber**: Höhlendecken finden (genug Fels oben, genug Luft unten), Kirche kopfüber setzen – *0.41.0: dieselbe Platzsuche und derselbe Bau wie am Boden, nur in der gespiegelten Welt; findet sich keine Decke, steht sie am Boden* | B | 🔴 | NE2 |
| [x] | **NE9** | Block-Spiegelung (Treppen, Stufen, Falltüren, Laternen …), Ersatz für Türen, Fackeln, Kerzen, Sand/Kies – *0.41.0; Aufstieg entfällt (Entscheidung 30.10.: Spieler finden selbst einen Weg)* | B | 🔴 | NE8 |
| [x] | **NE10** | Nether-Kirche zu **70 % kopfüber**, sonst am Boden (Wert in `balance.yml`) – *0.41.0: `sites.church.nether-upside-down`* | B | 🟡 | NE9 |
| [x] | **NE11** | Statuen **hängen kopfüber**, drehen sich beim Aktivieren und **landen auf dem Boden** (nicht in Lava, sonst nächster feste Boden) – *0.41.0, auch die kleinen Statuen* | B | 🟡 | NE10 |

## Phase 6 · Codex, Aufgaben und Gemälde (0.43–0.47 · offen: CO5)

### Entscheidungen (01.11.2026)

- **Seiten als Gegenstand:** Seiten liegen als Item in den Truhen der Orte, nicht pro Spieler. Man kann sie **doppelt finden und tauschen**. Rechtsklick (bzw. Hinzufügen) trägt sie ins eigene Buch ein.
- **Welt-Regel für Seiten:** Seiten über Himmelsstatuen und Himmelswesen nur in der **Oberwelt**, Seiten über Höllenwesen nur im **Nether**.
- **Fortschritte statt Meldungen:** Erst beim Hinzufügen kommt ein Klang und ein **Fortschritt**, benannt nach dem Thema der Seite (z. B. „Focalor“, „Teufelsstatue“), dazu einer für den **vollständigen Codex**.
- **Buch:** frei ablegbar, aber **jeder Spieler hat genau eines**; nur der Besitzer kann es öffnen und erweitern. Unzerstörbar: fällt es in Lava oder aus der Welt, erscheint es wieder im Inventar des Besitzers.
- **Bilder:** zuerst nur Text. Später soll jedes Thema beim Öffnen eine **Doppelseite** sein: links Bild, rechts Text.
- **Reihenfolge:** NE7 vor dem Codex (erledigt in 0.42.0).

### Vorgehen in fünf Schritten

| ✓ | Schritt | Inhalt | Roadmap |
|---|---|---|---|
| [x] | **1 · Buch** | Codex-Item beim ersten Betreten, gebunden an den Besitzer, unzerstörbar mit Rückkehr ins Inventar, Speicher je Spieler, Platzhalterseiten *(0.43.0)* | CO1 |
| [x] | **2 · Seiten** | Seiten-Items, ~~Seitenliste~~ *(fertig, 0.43.1)*, Fundorte mit Welt-Regel, Höchstzahl je Ort, Hinzufügen mit Klang und Fortschritt; Scriptorium *(0.44.0)* | CO2, CO4, KO6 |
| [x] | **3 · Aufgaben** | Aufgaben mit Erfolgen, zwei Listen (Oberwelt, Nether) mit XP *(0.44.0)* | CO3 |
| [x] | **4 · Gemälde** | Himmelstor und Höllentor, im Kloster aufgehängt – *0.47.0: hinter dem Mini-Boss (Michael bzw. Behemoth); 0.48.0: 9 × 7 Blöcke, Unterkante 2 über dem Boden, Laternen daneben* | GE1–GE3 |
| [ ] | **5 · Texte, dann Bilder** | Rätsel, Reime, Geschichten; danach Doppelseiten mit Bild – *0.45.0: Bildseiten-Prototyp; 0.46: Tinten-Zeichnungen ohne Hintergrund für alle 14 Figuren (Engel, Teufel, Michael, Behemoth) fertig (13.11.). **Offen: 18 Lore-Texte (Patrick schreibt sie selbst) und 6 Bilder** (Bosse und Strukturen, kommen später)* | CO5 |


| ✓ | ID | Punkt | Prio | Aufwand | braucht |
|---|---|---|---|---|---|
| [x] | **CO1** | **Buch** beim ersten Betreten des Servers, Seiten anfangs leer. Bleibt beim Tod erhalten, **unzerstörbar durch Feuer und Lava** | B | 🟡 | – |
| [x] | **CO2** | **Seiten als Item** in den Truhen, zufällig bis zum Maximum: Altar 1, Friedhof 1, Kirche bis 2, Kloster bis 3; passend zum Fundort und zur Welt (Himmel Oberwelt, Hölle Nether); doppelt möglich und tauschbar; Hinzufügen mit Klang und Fortschritt je Thema *(geändert 01.11.: nicht mehr pro Spieler; 0.44.0)* | B | 🟡 | CO1 |
| [x] | **CO3** | **Aufgaben** im Codex, abgehakt über **Erfolge**: Startaufgabe, Liste Oberwelt, Liste Nether (erst nach der ersten Nether-Ruine); XP je Aufgabe *(02.11., 0.44.0, Liste unten)* | B | 🟡 | CO1 |
| [x] | **CO4** | Seitenliste final: **54 Einträge in 7 Kapiteln** mit Fundregeln (unten) *(01.11., im Buch seit 0.43.1)* | B | 🟢 | NA1 |
| [ ] | **CO5** | **Texte** als Rätsel und Reime; Figuren bekommen eigene kleine Geschichten. *Stand 15.11.: 36 Texte, 14 Figurenbilder, Ophaniel (0.48.3) und die Orte der Oberwelt – Altar, Kirche, Friedhof (Seite „Ruinen“), Kloster (0.48.4, Hintergrund 0.48.5) – fertig; offen 18 Texte und Beelzebub (Patrick plant etwas Eigenes)* | B | 🟡 | alles andere |
| [x] | **GE1** | Gemälde **Himmelstor**: offenes Portal, 7 Engelsstatuen auf den Sockeln | C | 🟡 | TO2, MO1–3 |
| [x] | **GE2** | Gemälde **Höllentor**: offenes Portal, 7 Teufelsstatuen | C | 🟡 | TO2, MO4–6 |
| [x] | **GE3** | Gemälde im Kloster aufhängen (Himmelstor oben, Höllentor im Nether) – *0.47: an der Rückwand der Bosshalle hinter dem Mini-Boss; 0.48: 9 × 7, tiefer, links und rechts Laternen an Wandhaltern (Nether: Seelenlaternen)* | C | 🟢 | GE1, GE2, KO1 ✓ |

---

## Abschluss-Paket (Entscheidungen 15.11.2026, 0.48.0)

Aus den Tests und den letzten offenen Fragen. Test im Spiel steht noch aus.

| ✓ | ID | Punkt | Version |
|---|---|---|---|
| [x] | **AB1** | **Kloster verwildert:** zusätzliche Bäume auf dem Klostergelände (bis 12, nach Biom), nicht im Garten-Innenhof; Abstand zu Mauern und Wegen, nichts wird angeschnitten (`monastery.trees` in `balance.yml`) | 0.48.0 |
| [x] | **AB2** | **Gemälde größer und tiefer:** 9 × 7 Blöcke, Unterkante 2 Blöcke über dem Hallenboden; links und rechts eine Laterne an einem Wandhalter, im Nether Seelenlaternen | 0.48.0 |
| [x] | **AB3** | **Torstatuen zerfallen nicht mehr:** nach einer Niederlage gegen Ophaniel oder Beelzebub bleiben Statuen und Portal; nur die Kathedralentore schließen sich wieder (`gates.crumble-on-defeat` in `config.yml` stellt das alte Verhalten her) | 0.48.0 |
| [x] | **AB4** | **Obstgarten statt Friedhof (50/50)** neben der Kirche: verfallene Hütte mit Truhe, Obstbaumreihen mit Blütenlaub, 4 alte Bäume mitten drauf, Holzzaun mit Lücken, Beerensträucher, Erntelager mit Truhe, **3 kleine Statuen** (keine mittlere). Zählt nicht als Friedhof (Erfolg, Aufgabe, Karten). `sites.church.orchard-chance` | 0.48.0 |
| [x] | **AB5** | Balancing der Bosse und Mini-Bosse macht Patrick selbst (`balance.yml`) | – |
| [x] | **AB6** | Teufel v0 heißt endgültig **Asmoday** | – |
| [x] | **AB7** | Nachbesserung nach Test: Kloster-Bäume selbst gebaut (0.48.0 pflanzte 0), **Schnee** auf Orten in kalten Biomen, Datapack-Strukturen der Oberwelt nur noch Markierung (keine rohen Kirchen mehr in den Spawn-Chunks) | 0.48.1–0.48.2 |

---

## Aufgaben und Erfolge (CO3, festgelegt 02.11.2026, seit 0.44.0)

Erfüllt zählt sofort, auch bevor die Aufgabe im Buch steht; XP gibt es, sobald sie sichtbar und erfüllt ist
(`codex.tasks.xp` × `xp-factor`^(Rang−1): Rang 1 = 50, 2 = 100, 3 = 200, 4 = 400, 5 = 800). „Fund“ = bis 12 Blöcke an die Struktur.

**Erfolge** (Reiter „Forgotten Ruins“): Auf den Spuren eines Glaubens (Altar) · Totengräber (Friedhof) · Beichtstuhl (Kirche) · Gläubiger (Kloster) · Reste des Bösen (Nether-Altar) · Teufelsanhänger (Nether-Kirche) · Sündiger (Nether-Kloster) · Flügelstutzer (Michael) · Drachentöter (Behemoth) · Feind Gottes (Ophaniel) · Gottes bester Krieger (Beelzebub) · Gottesfürchtiger (alle Engelsstatuen) + je Engel einer · Mitglied der Sekte (alle Teufelsstatuen) + je Teufel einer. Dazu Reiter „Codex“: je Kapitel, je Seite, vollständiger Codex.

**Startaufgabe:** Finde eine Ruine (erster Fund-Erfolg, Oberwelt oder Nether).

| Liste | Aufgabe | erscheint | Rang |
|---|---|---|---|
| Oberwelt | Finde einen Altar | nach der Startaufgabe | 1 |
| | Finde einen Friedhof | nach dem Altar, oder sofort, wenn der Friedhof der erste Fund war | 1 |
| | Finde eine Kirche | nach dem Friedhof, oder wenn die Kirche der erste Fund war | 1 |
| | Finde ein Kloster | nach der Kirche, oder wenn das Kloster der erste Fund war | 1 |
| | Sammle alle Statuen der Engel (0/6) | nach der ersten Engelsstatue (Trophäe) | 2 |
| | Besiege Michael | nach dem Fund eines Klosters | 2 |
| | Finde die Treppe zum Himmel | nach dem Sieg über Michael | 3 |
| | Schließe die Tore des Himmels auf (0/7) | nach dem Fund des Himmelstors | 3 |
| | Begebe dich zur Kathedrale | nach dem Betreten des Himmels | 4 |
| | Besiege die Engel (0/5) | an der Kathedrale (oder schon erfüllt) | 4 |
| | Besiege Ophaniel | wenn die Kathedrale offen ist | 5 |
| Nether (erst nach der ersten Nether-Ruine) | Finde einen Nether-Altar · Nether-Kirche · Nether-Kloster | Kette wie oben | 1 |
| | Sammle alle Statuen der Teufel (0/6) | nach der ersten Teufelsstatue | 2 |
| | Besiege Behemoth | nach dem Fund eines Nether-Klosters | 2 |
| | Finde den Höllenschlund | nach dem Sieg über Behemoth | 3 |
| | Öffne den Schlund der Hölle (0/7) | nach dem Fund des Höllentors | 3 |
| | Begebe dich zur Kathedrale | nach dem Betreten der Hölle | 4 |
| | Besiege die Teufel (0/5) | an der Kathedrale | 4 |
| | Besiege Beelzebub | wenn die Kathedrale offen ist | 5 |

## Seitenliste für den Codex (CO4, festgelegt 01.11.2026)

54 Einträge in 7 Kapiteln. Kapiteltitel bleiben im Buch verdeckt („Kapitel 3“), bis man mindestens einen Eintrag daraus hat. Begriffe wie „Engel“ oder „Teufel“ sind eigene Einträge, keine Überschriften. Im Buch seit **0.43.1**.

| Kapitel | Einträge | Fundregel |
|---|---|---|
| **1 · Die Ruinen** | Ruinen · Karten · Statuen · Wurftrank des Zerfalls · Totems · Heilige Glocke | überall (Oberwelt und Nether, alle Strukturen) |
| **2 · Glauben Gottes** | Altäre, Kirchen, Klöster der Oberwelt · Kleine Engelsstatuen · Mittlere Engelsstatuen · Engelstotems · Dämonenschlächter · Schutz Gabriels · **Michael** · **Stumpfes Schwert des Engels** | Oberwelt; Michael nur im Kloster; Schwert nur in Michaels Truhe |
| **3 · Gottes Welt** | Der Himmel · Kathedrale des Himmels · Engel · Uriel · Azrael · Jophiel · Raphael · Gabriel · Camael | Oberwelt, erst nach dem Sieg über Michael |
| **4 · Oberster Wächter** | **Ophaniel, Wächter des Thronwagens** · Auge des Ophanim · Ring des Ophaniel · Schwingen des Ophanim · Statue des Ophaniel | Ophaniel: Oberwelt nach Michael; Rest für jeden nach dem Sieg über Ophaniel (0.44.1) |
| **5 · Verzweiflung des Teufels** | Altäre, Kirchen, Klöster des Nether · Kleine Teufelsstatuen · Mittlere Teufelsstatuen · Teufelstotems · Blutsauger · Beelzebubs Fliegen · **Behemoth** · **Leichte Axt des Teufels** | Nether; Behemoth nur im Nether-Kloster; Axt nur in Behemoths Truhe |
| **6 · Welt der Sünder** | Die Hölle · Kathedrale der Hölle · Teufel · Asmoday · Aym · Amon · Focalor · Morax · Malphas | Nether, erst nach dem Sieg über Behemoth |
| **7 · Der böse Herr** | **Beelzebub, Herr der Fliegen** · Schädel, Herz, Schwert und Statue des Beelzebub | Beelzebub: Nether nach Behemoth; Rest für jeden nach dem Sieg über Beelzebub (0.44.1) |

### Stand der Texte (0.43.2)

- **Kapitelseiten:** nur der Titel, groß und mittig („Kapitel 3“ bzw. der echte Titel).
- **In Reimen fertig (36):** 14 Figuren, 18 Gegenstände/Verzauberungen (nur angedeutet, keine Zahlen), 4 allgemeine Seiten. Kurze Verszeilen, damit nichts umbricht.
- **Offen (18), Lore festlegen:** Altäre, Kirchen, Klöster (Oberwelt und Nether), kleine und mittlere Statuen (Engel und Teufel), Engel, Teufel, Himmel, Hölle, beide Kathedralen, Ophaniel, Beelzebub.

### Figurentexte (Patrick, 01.11.)

| Figur | Text |
|---|---|
| Michael | Wächter des Himmelstors, vertrautester Engel, führt die Engel auf Erden gegen das Böse |
| Uriel | der Gläubigste, predigt Gott und verkündet seine Lehren unter den Menschen |
| Azrael | stummer Denker, predigt nicht, erscheint aber in großer Not zur Hilfe |
| Jophiel | Michaels gelehrigster Schüler, begnadeter Schwertkämpfer |
| Raphael | schützende rechte Hand Gottes |
| Gabriel | Musiker Gottes, spielt nur die fröhlichsten Lieder und bringt Menschen Freude |
| Camael | Wächter der Unschuldigen und Richter der Sündigen |
| Behemoth | der verfressene Drache, verwüstet Städte und verschlingt Menschen *(Völlerei)* |
| Asmoday | die wollüstige Ziege, verführt Menschen, sät Zwietracht, vernebelt den Verstand *(Wollust)* |
| Aym | der neidische Gremlin, füllt Köpfe mit dem erfüllten Leben anderer, zerstört Beziehungen, stürzt in Schwermut bis zum Tod *(Neid)* |
| Amon | der zornige Jungspund, wütend auf Götter und Menschen, sie sollen für ihre Sünden brennen *(Zorn)* |
| Focalor | der hochmütige Greis, hält sich für den Besten, tötet Menschen, weil sie kein Recht haben, in seiner Welt zu leben *(Hochmut)* |
| Morax | der träge Stier, lässt Menschen in der Nähe einschlafen und erschlägt sie mit der Keule *(Trägheit)* |
| Malphas | der habgierige Rabe, bestiehlt Menschen um Geld, Essen und ihre Seelen *(Habgier)* |

---

## Namen (NA1, umgesetzt in 0.20.0)

| Figur | Merkmal | Engel | Teufel (Pseudomonarchia Daemonum) |
|---|---|---|---|
| v0 | Engel: Leuchtkugeln · Teufel: Ziegenteufel, Sprung | Uriel („Licht Gottes“) | **Asmoday** (Widderkopf) ✓ |
| v1 | Engel: Sturz, Sog · Teufel: Wasserspeier, Vulkan | Azrael | Aym (Feuerbrand, setzt Städte in Brand) |
| v2 | Engel: Schwertstoß · Teufel: Feueratem | Jophiel (Flammenschwert vor Eden) | Amon (speit Feuer) |
| V3 | Engel: Stab, Schild · Teufel: Dreizack, Flügel | Raphael (Pilgerstab) | Focalor (Greifenflügel, Herr der Meere) |
| V4 | Engel: Trompete · Teufel: fett, Keule | Gabriel (Posaune) | Morax (Stiergestalt) |
| V5 | Engel: Hellebarde · Teufel: klein, Flügel, Tränke | Camael (Kriegerengel) | Malphas (Krähe) |
| Mini-Boss | | **Michael** ✓ | **Behemoth** ✓ |

Alle Namen lassen sich in `balance.yml` unter `names` ändern (`/fr set names.teufel.v0 <Name>`), ohne neues Ressourcenpaket.

---

## Technische Risiken

| Punkt | Risiko | Plan |
|---|---|---|
| **NE8/NE9** Kopfüber-Kirche | Gespiegelte Gebäude sind nicht von selbst begehbar: Treppen haben keine Kopffreiheit, Türen, Fackeln, Kerzen und Sand funktionieren an der Decke nicht | Eigene Spiegel-Tabelle je Blockart, Zwirbelranken als Aufstieg; erst mit einer Kirche testen. Klappt es nicht, stehen die Nether-Kirchen am Boden, die Vision fällt dabei nicht weg |
| **NE11** Absprung | Unter der Struktur kann ein Lavasee liegen | Statue landet auf dem nächsten festen Boden in der Nähe |
| **NE3** Nether-Kloster | Braucht eine große, halbwegs ebene Fläche auf dem Netherboden | Plugin ebnet die Fläche wie in der Oberwelt (TerrainShaper) |
| **MB1** Bossgröße | 3–4 Blöcke große Modelle brauchen große Trefferboxen und Platz in Halle und Labyrinth | Bosshalle hoch genug planen; der Boss bleibt in der Halle (Halle 11 Blöcke hoch). Geprüft in 0.25.0: höchste Haltung reicht bis etwa 4,4 Blöcke über den Sockel |
| **GR2** Teufel bis Phase 5 | Ohne Nether-Orte gibt es im Überlebensmodus keine Teufelstrophäen, das Höllentor bleibt zu | Zum Testen `sites.world-rule: false` oder Testbefehle; mit Phase 5 erledigt |
| **KO4** Klosterfläche | Rund 110 × 112 Blöcke brauchen eine weite, halbwegs ebene Fläche | Erledigt in 0.24: Sockel, Stützmauer, Küste, Auffüllen (`config.yml`, `structures.monastery`) |

---

## Entscheidungen (23.10.2026)

| # | Thema | Entscheidung |
|---|---|---|
| 1 | Kloster | 2 Ebenen überirdisch |
| 2 | Mini-Boss | bewegt sich frei, auch wenn man hinsieht; kein Teleport; bleibt in der Arena; verwundbar nur unter Trank des Zerfalls |
| 3 | Mini-Boss Reset | Bei Niederlage volle Heilung, zurück zum Sockel, wartet. Nach Sieg nie wieder |
| 4 | Größe | Nur die Mini-Bosse sind größer: 3–4 Blöcke |
| 5 | Tor | je eine Statue v0–v5 + Mini-Boss-Statue; Trophäenchance allgemein 40 % |
| 6 | Bonusloot | alle 4 Bosse, große mehr als Mini-Bosse |
| 7 | Karten | 50 % pro Ort, immer zum nächstgrößeren Ort |
| 8 | Seiten | zufällig bis Maximum, ~~pro Spieler~~ seit 01.11. als tauschbares Item, Welt-Regel Oberwelt/Nether |
| 9 | Buch | bleibt beim Tod, unzerstörbar durch Feuer/Lava |
| 10 | Figurenseiten | getrennt Statue/Diener, 24 Seiten mit eigenen Geschichten |
| 11 | Nether-Statuen | immer aktiv |
| 12 | Nether-Lage | Kloster und Tor am Boden (Feinschliff siehe Nr. 19) |
| 13 | Migration | keine, jede Version startet mit neuer Welt |
| 14 | Engel V3 | Schild blockt Treffer von vorne (120°) mit 50 % |
| 15 | Engel V4 | Treffer bricht Lied ab, mind. 20 s Pause |
| 16 | Teufel V4 | etwas größer und fetter, Keule nicht klaubar, Aufprall macht Flächenschaden |
| 17 | Teufel V5 | Tränke des Schadens oder Gifts |
| 18 | Ideen | Scriptorium ✓, Labyrinth als Katz-und-Maus ✓, Engel V4 unterbrechen ✓, Zwirbelranken ✓, Ritual ✓, Aufgaben im Buch statt eigenem Tab ✓, Michael/Behemoth ✓ |
| 19 | Nether-Orte | keine Friedhöfe; Altäre nur am Boden; Kirchen zu 70 % kopfüber |
| 20 | Engel V3 Schild | hält 10 s, Abklingzeit 10 s |
| 21 | Aufgaben | Belohnung XP, steigend mit der Stufe |
| 22 | Mini-Boss | verwundbar, solange der Zerfall wirkt |
| 23 | Kloster-Labyrinth (24.10.) | je Kloster zufällig, Kammern und Ein-/Ausgänge bleiben fest (0.22.5) |
| 24 | Kloster-Statuen (24.10.) | oben Kirche (Gabriel) + Brunnensäule im Innenhof (Raphael), erwachen beim Rückweg nach dem Countdown; Keller Ebene 1: Raphael + Camael, Ebene 2: Camael (0.23.1) |
| 25 | Michael Vorgehen (24.10.) | Schritt für Schritt: Aussehen → Kampf → Belohnung |
| 26 | Michael Erwachen (24.10.) | sobald ein Spieler die Treppe in die Arena betritt, schließt sich der Eingang und Michael erwacht |
| 27 | Michael Kampf (24.10.) | keine Phasen; Angriffe Schwertschlag, Heilige Druckwelle und Schildblock |
| 28 | Michael Eingang (27.10.) | geht wieder auf, wenn Michael tot ist oder alle Spieler gestorben sind; im zweiten Fall setzen sich Michael und die anderen Statuen des Klosters zurück |
| 29 | Michael Schild (27.10.) | 4 s Block, 8 s Pause |
| 30 | Michael Werte (27.10.) | vorläufig 200 Leben, Angriffe 8 und 10 Schaden; Feinabstimmung später |
| 31 | Michael Belohnung (27.10.) | Truhe am Todesort, wie bei Ophaniel und Beelzebub |
| 32 | Statuen-Drops (27.10.) | Waffe weg; unabhängig 50 % Trophäe und 75 % Trank des Zerfalls |
| 33 | Statue des Michael (27.10.) | wirkt auch als Totem, vorerst mit denselben Werten wie eine Engelstrophäe |
| 34 | Himmelstor Lage (28.10.) | wie bisher 2000–5000 vom Spawn, aber erst mit der ersten Karte und weit weg von den Betten der Spieler |
| 35 | Himmelstor Sockel (28.10.) | Halbkreis, Michael mittig; fester Sockel je Figur mit Namensschild |
| 36 | Höllentor (28.10.) | bleibt bis Phase 5 beim alten Tempel mit 3 Sockeln |
| 37 | Phase 5 Vorgehen (28.10.) | sechs Schritte, jeder mit Test: Altar → Kirche → Kloster → Behemoth → Höllentor/Karten → kopfüber |
| 38 | Nether-Material (28.10.) | Schwarzstein (polierte Schwarzsteinziegel, vergoldeter Schwarzstein, Seelenlicht) |
| 39 | Nether-Bewuchs (28.10.) | nach Biom: Karmesin, Wirr, Seelensand, Ödnis |
| 40 | Nether-Altäre (28.10.) | Raster ca. 300 Blöcke (20 Chunks, mind. 12 Abstand), nicht in Basaltdeltas |
| 41 | Kopfüber-Kirchen (30.10.) | Platzsuche über die Weltgenerierung; kein Aufstieg, Spieler suchen sich selbst einen Weg; 70 % kopfüber (`balance.yml`); Turm steht und hängt nach unten; Statuen hängen, drehen sich beim Erwachen und landen auf festem Boden |
| 42 | Codex (01.11.) | Seiten als tauschbare Items in den Truhen (doppelt möglich), Himmelsseiten nur Oberwelt, Höllenseiten nur Nether; beim Hinzufügen Klang und Fortschritt je Thema plus einer für den vollen Codex; Buch frei ablegbar, eines je Spieler, nur der Besitzer öffnet und erweitert, kehrt aus Lava/Leere ins Inventar zurück; erst Text, später Doppelseite Bild + Text |
| 43 | NE7 (01.11.) | Kartenkette im Nether vor dem Codex umsetzen (0.42.0) |
| 45 | Codex-Texte (01.11.) | Kapitelseiten nur großer Titel; Figuren als poetische Reime nach Patricks Aussagen; Gegenstände in Reimen, nur andeutend, keine Zahlen; Allgemeines erklärend; Lore für Strukturen, Statuen und Dimensionen wird gemeinsam entwickelt |
| 44 | Codex-Aufbau (01.11.) | Name „Codex“; Aufgaben ab „Finde eine Ruine“; Inhalt ohne Himmel/Hölle; 7 Kapitel, Titel verdeckt bis zum ersten Eintrag; 54 Einträge mit Fundregeln (Kapitel 1 überall, 2–4 Oberwelt, 5–7 Nether; Bosse und Belohnungen schalten frei); Figurentexte nach den Todsünden |
| 46 | Abschluss (15.11.) | Torstatuen bleiben nach einer Niederlage (Portal bleibt offen); Balancing macht Patrick; Asmoday bleibt; Obstgarten an der Kirche 50/50 mit Friedhof (Hütte, 3 kleine Statuen, 3–4 Bäume mitten drauf); Kloster bekommt Bäume aufs Gelände (nicht im Innenhof); Gemälde 9 × 7, Unterkante 2 über dem Boden, mit Laternen (Nether: Seelenlaternen) |

## Noch offen

- **CO5:** 18 Lore-Texte (Patrick schreibt sie selbst) und das Bild von Beelzebub (Patrick plant etwas Eigenes). Ophaniel 0.48.3, Orte der Oberwelt 0.48.4–0.48.5 (Kloster abgenommen, Altar/Kirche/Friedhof mit Hintergrund).
- **0.48.2 testen:** Kloster-Bäume, Schnee in kalten Biomen, Torstatuen nach Niederlage.

Erledigt am 15.11.: Teufel v0 bleibt Asmoday · Balancing macht Patrick selbst · Torstatuen zerfallen nicht mehr · Obstgarten (50/50 mit dem Friedhof) an der Kirche. Die Wiese westlich der Klosterkirche steht in `IDEEN-nach-Vision.md`.

Details (Schadenswerte, Abklingzeiten) landen beim Umsetzen in `balance.yml`.
