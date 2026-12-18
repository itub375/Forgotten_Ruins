# Forgotten Ruins 0.66.0 – Paket 2G: Ophaniel in der Kathedrale

Stand 03.12.2026 · baut auf 0.65.2 auf · Operation 2 „Angelsrevolution“ · kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**. Ressourcenpaket unverändert.

## AR20 · Kollision und Flughöhe

**Engelsgestalt (Ringe)**
- Ophaniel schwebt **nicht mehr durch Wände, Säulen, Balkone, Bänke und Decken**. Stößt er an, gleitet er an der Wand entlang, steigt oder sinkt nur senkrecht oder sucht sich ein neues Ziel.
- **Höhe wechselt:** Bei jedem neuen Ziel wählt er eine Reiseflughöhe zwischen **4 und 16 Blöcken** (Ringmitte über dem Boden). In etwa jedem dritten Fall **steigt oder sinkt er nur senkrecht**, statt sich woanders hin zu bewegen.
  - Unter etwa 8,5 Blöcken kommt man mit dem Schwert an ihn heran.
- Steht ein Spieler auf einem Balkon, fliegt er wie bisher über ihn (0.63.2).
- Teleports landen nur noch an freien Stellen.
- **Ausnahme:** Beim **Ringwurf** und beim Absinken zu den Bodenangriffen gleitet er wie bisher durch Zerstörbares. Hauptsäulen, Außenwände, Empore und Gewölbe halten ihn aber immer auf.
- Kronleuchter hängen frei, an ihnen gleiten die Ringe vorbei.

**Löwe**
- Am Boden läuft er wie bisher (er hatte schon Kollision).
- **Sturzflug** (der Angriff, mit dem er zerstört): Kronleuchter, Seitenbalkone und Deko reißt er weiter mit. An **Außenwänden, Hauptsäulen, Empore und Gewölbe** kommt er beim Aufsteigen und Kreisen nicht mehr vorbei; er weicht an ihnen entlang aus.

## AR21 · Einsturz und Geröll

- **Statik:** Was keine Stütze mehr hat, **stürzt ein**. Ein Block hält, wenn er über Säulen mit dem Boden (oder einer Hauptsäule) verbunden ist und höchstens **4 Blöcke seitlich** über die nächste Stütze hinausragt. Wände halten seitlich nichts.
  - Fallen die Säulen unter einem **Seitenbalkon**, bricht die **innere Hälfte zur Mitte hin** ein. Ein etwa 4 Blöcke breiter Streifen an der Außenwand bleibt stehen, weil ihn die Wandpfeiler tragen. Soll mehr einstürzen: `collapse-span` kleiner (2 = nur noch ein schmaler Rand).
  - Eine durchtrennte Säule nimmt den Bogen darüber mit.
  - Was schon vorher nur an der Wand hing (Laternen und Ähnliches), bleibt hängen.
- **Ablauf:** Kurz nach dem Treffer (0,4 s) gibt es nach, **Trümmer fallen sichtbar**, es kracht und staubt.
- **Spieler darunter** nehmen **6 Schaden** (3 Herzen). Wer **oben steht, fällt mit**; dazu kommt der normale Fallschaden, vom Seitenbalkon aus 14 Blöcken also viel.
- **Geröll:** Unten bleibt ein Schutthaufen liegen (bis 2 Blöcke hoch, aus Kalzit, Diorit, Quarz und Stufen, teils aus den eingestürzten Blöcken). Das **Geröll ist zerstörbar** und geht bei allen Angriffen kaputt, die die Einrichtung zerstören (Kreuze, Lichtsäulen, Leuchtkugeln, Ringe, Sturzflug).
  - Wo gerade jemand steht, landet kein Geröll (sonst würde er ersticken).
- **Niederlage:** Alles wird repariert, auch das Geröll verschwindet. **Sieg:** Schäden und Geröll bleiben (wie bisher).

## Neuer Testbefehl

- `/fr boss einsturz`: zerstört die Säulenreihe unter dem **nächsten Seitenbalkon** (Querhausseite und Nord/Süd danach, wo du stehst). Danach stürzt der Balkon ein. Zurück mit `/fr boss reparieren`.

## Werte (balance.yml)

- `bosses.ophaniel.flight`: `min-height` 4, `max-height` 16, `vertical-chance` 0.3, `collision` 1 (0 = aus), `collision-scale` 0.85.
- `bosses.ophaniel.damage`: `collapse` true, `collapse-span` 4, `collapse-delay-ticks` 8, `collapse-damage` 6, `collapse-show` 70, `rubble-height` 2, `rubble-share` 0.6.

## Testen

1. Im Querhaus unter einen Seitenbalkon stellen, `/fr boss einsturz` → Säulen brechen, der Balkon stürzt herunter, unten liegt Geröll. Mit einem zweiten Spieler oder auf dem Balkon stehend ausprobieren.
2. `/fr boss phase 3`, dann zusehen: Steigt und sinkt Ophaniel? Fliegt er noch durch Säulen oder Wände? Bleibt er irgendwo hängen?
3. `/fr boss attack ringe` über Geröll → das Geröll geht kaputt.
4. `/fr boss phase 2`, `/fr boss attack sturzflug` neben einer Hauptsäule → der Löwe fliegt nicht mehr durch sie hindurch.
5. Niederlage oder `/fr boss reparieren` → Balkon, Säulen und Bänke sind wieder da, das Geröll ist weg.

*Für Claude:* `CathedralDamage`: Statikmodell `model` (feste, zerstörbare Blöcke ohne Kronleuchter, beim ersten Schaden per `ChunkSnapshot` eingelesen), Stützen `anchorsAtStart` (Block auf festem, nicht zerstörbarem Grund), Abstand per 0-1-Breitensuche `distances()` (hoch 0, seitlich/runter 1). `removed()` → `checkSupport()` nach `collapse-delay-ticks`; fällt, wenn Abstand > max(`collapse-span`, Abstand im Ausgangszustand). `collapse()` zeigt Trümmer als `BlockDisplay`, legt Geröll ab (`rubble`, in `destroyable()` immer zerstörbar), `restore()`/`forget()` setzen die Statik zurück. Offline geprüft mit dem Bauplan (`tools/vorschau_kathedrale/Dump.java`): Säulenreihe Nord-West weg → 219 Blöcke stürzen (Balkon z −20..−16, der Streifen z −24..−21 an der Wand bleibt), Querschnitt durch eine Langhaus-Säule → nur der Bogen darüber (rund 20). `OphanielBoss`: `hoverTo` prüft `blockedAt()` (Kugel um die Ringmitte, `collision-scale`), Ausweichen waagrecht/senkrecht/entlang; `destroying()` (Ringwurf, Druckwelle, Alle Augen) nur gegen `barrier()`; `cruise` + `aloft()`/`vBlocked`. `OphanielForm`: `liftBlocked()`/`freeDrift()` im Sturzflug (Stufe 1 und 2). `/fr boss einsturz` → `CathedralDamage.testCollapse()`.

## Quellcode

Der Quellcode liegt diesmal in **zwei Zips**, weil eine Datei höchstens 25 MB groß sein darf: `forgotten-ruins-plugin-src-0.66.0.zip` (Code, Werkzeuge, Notizen) und `forgotten-ruins-plugin-docs-0.66.0.zip` (nur der Ordner `docs` mit den Vorschaubildern, unverändert). Beide in denselben Ordner entpacken ergibt den vollständigen Stand.

*Für Claude:* Gradle kommt hier nicht ins Netz. Gebaut mit `tools/bauen/compile.sh` (JDK 25 per `apt-get update && apt-get install openjdk-25-jdk-headless`, Bibliotheken aus `D:\MC-test\libraries` stagen, darunter auch gson). Der Ordner `resourcepack/` ist nicht im Zip: das Ressourcenpaket aus der vorigen JAR übernehmen (Prüfsumme fcb5b601…), sonst ist es leer.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.65.2) bitte selbst löschen oder `FR-einspielen.bat` starten (neue Welt).
