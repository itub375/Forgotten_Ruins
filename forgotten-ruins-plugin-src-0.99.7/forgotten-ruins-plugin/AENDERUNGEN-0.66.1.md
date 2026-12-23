# Forgotten Ruins 0.66.1 – Einsturz repariert

Stand 03.12.2026 · baut auf 0.66.0 auf · Ressourcenpaket unverändert.

- **Fehler:** In 0.66.0 fiel nach `/fr boss einsturz` (und nach Treffern) nichts herunter. Ursache: Beim Einlesen der Statik zählte jeder Block, der auf einem anderen zerstörbaren Block lag, selbst als Stütze. Damit galt fast alles als getragen (15 480 von 18 252 Blöcken).
- **Jetzt:** Stützen sind nur noch Blöcke, die auf Kirchenboden, Hauptsäule, Empore o. Ä. stehen (1 320 Stück). Säulen tragen wie vorgesehen über die Verbindung nach unten.
- **Geprüft auf einem Testserver** mit deinem Paper 26.3 und einer frischen Welt:
  - `/fr boss einsturz` am östlichen Nordbalkon → 365 Blöcke stürzen ein, der Streifen an der Wand bleibt, unten liegt Geröll.
  - Westlicher Südbalkon → 174 Blöcke stürzen ein; das Stück an der Wendeltreppe bleibt stehen (die Treppe trägt).
  - Keine Fehlermeldungen im Log.

*Für Claude:* `CathedralDamage.ensureModel()`: nach einem Bauteil `belowSolid = false` (vorher `true`). Testserver in der Arbeitsumgebung: `D:\MC-test\paper.jar`, `cache\mojang_26.3.jar`, `versions\26.3\paper-26.3.jar` und alle `libraries` stagen, `eula=true`, `online-mode=false`, mit JDK 25 starten (Konsole über eine FIFO: `execute in minecraft:forgotten_ruins_heaven2 positioned x y z run fr …`), danach `save-all flush` und die Regionsdateien mit `tools/welt_lesen/anvil.py` lesen. Beim Beenden repariert das Plugin die Kathedrale, also vorher sichern.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.66.0) bitte selbst löschen. Eine neue Welt ist nicht nötig.
