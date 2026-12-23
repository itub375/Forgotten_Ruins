# Forgotten Ruins 0.69.0 – TP11: Michaels Tod

Stand 05.12.2026 · baut auf 0.68.2 auf · **Ressourcenpaket unverändert** (gleiche SHA-1 3c1812e1…), Spieler laden nichts neu.
Auf dem Testserver durchgelaufen (Test-Tod, echter Sieg im Kampf, Abschalten mitten im Tod) – keine Fehler im Log.
Im Spiel mit Spieler noch nicht angesehen. Keine neue Welt nötig.

## Ablauf (gut 8 s, dort wo er fällt)

1. **0 s** – er sackt auf ein Knie und rammt das Schwert **senkrecht (leicht schräg)** in den Boden, stützt sich darauf
   (Aufschlag mit Staub und Steinbröseln).
2. **0,8 s** – das Schwert steckt fest und bewegt sich ab jetzt nicht mehr.
3. **1,1 s / 2,2 s** – er **keucht** zweimal: hebt Kopf und Schultern, Atemwolke, Steinbrösel rieseln.
4. **2,9 s** – die **Augen flackern und erlöschen**.
5. **3,6 s** – er **klappt nach vorn zusammen**, Arme und Flügel hängen. Der **Schild** rutscht vom Arm, kippt um und
   bleibt **flach links neben ihm liegen** (Kreuz nach oben) – als Deko, dauerhaft.
6. **4,6–8 s** – er **zerfällt von oben nach unten zu Staub**: Kopf und Flügel zuerst, die Beine zuletzt, jedes Teil
   sinkt und bröselt weg. Der Staub weht leicht in eine Richtung, darunter wächst ein **kleiner Staubhaufen**.
7. **8 s** – nur das Schwert steckt noch: **„Michaels Vermächtnis“** (Rechtsklick = Beute, leer bleibt es als Deko).
   Glocke, Lichtfunken am Schwert. Erst jetzt geht das **Gitter auf**, Titel und Erfolge kommen.
   Der Staubhaufen bleibt noch 2,5 s und verweht dann.

Keine Blöcke werden verändert, niemand nimmt Schaden. Die alte Truhe entfällt bei Michael.
**Behemoth** stirbt vorerst wie bisher (Truhe) – das kommt mit TP10.

Stürzt der Server mitten im Tod ab bzw. wird beendet, wird der Tod sofort abgeschlossen (Schwert mit Beute steht, Gitter
offen, Schild liegt).

Neue Haltungen: `tod_knie`, `tod_keuchen`, `tod_zusammen` (ansehen mit `/fr michael pose <name>` oder `/fr michael posen`).

## Testbefehl

- **`/fr michael tod`** – läuft ein Kampf: echter Sieg mit Beute. Sonst stirbt Michael auf seinem Sockel **zum Ansehen**:
  Schwert ohne Beute und Schild verschwinden nach 2 min, danach steht er wieder (sofort wieder: `/fr michael unlock`).

## Werte (balance.yml)

`michael.death-animation: true` – auf `false` stirbt er wie früher sofort mit Truhe.
Test-Überreste verschwinden nach `bosses.remnant.test-seconds` (120).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.68.2) bitte selbst löschen.

*Für Claude:* `boss/MichaelDeath` (Zeiten `T_*`, Schwert und Schild als eigene Displays aus `currentMatrix`, Schild flach
über `SHIELD_FLAT` aus gen_pack, Zerfall `MichaelFigure.crumble` nach Höhe sortiert, Staubhaufen aus 3 BlockDisplays).
`Site`: `michaelDeath`, `finishMichaelDeath`, `victory`, `testMichaelDeath`, `michaelHold`. `SiteManager.setRemnants`
(Plugin reicht `BossManager.remnants()` durch). Haltungen nur in statues.json angehängt (Skript wie
`satan_posen_update.py`, alte 10 Haltungen exakt gleich). Bauen ohne Gradle: `tools/bauen/compile.sh` gegen
`D:\MC-test\libraries` (paper-api, adventure, joml, guava, gson, brigadier …), `tools/bauen/package.py 0.69.0`.
Testserver: `paper.jar` + `cache/mojang_26.3.jar` + `versions/26.3/paper-26.3.jar` aus `D:\MC-test`, Kloster mit
`forceload add 0 0 159 159`, `place template forgotten_ruins:forgotten_monastery 0 30 0`,
`execute positioned 0 62 0 run fr site adopt`, Michael bei `execute positioned 71 37 80 run fr michael …`.
