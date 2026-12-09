# Forgotten Ruins 0.52.0 – Paket 1E: Kampfablauf und Satan auf dem Thron

Baut auf 0.51.2 auf. Kompiliert gegen Paper 26.3 (Build 252), **im Spiel noch nicht getestet**. Nur Plugin und
`balance.yml` geändert, Ressourcenpaket gleich wie 0.51.2. **Neue Welt** anlegen.

## SH13 · Neuer Kampfablauf in der Hölle

- **Arena von Anfang an offen:** Die Tore in den Tunneln gehen nicht mehr erst nach 5 besiegten Dienern auf
  (`dimensions.colosseum-doors.enabled: false`). Die Teufel draußen spawnen weiter wie gewohnt.
- **Fallgitter an der Arena:** offen. Wer die Arena betritt, startet den Countdown (5 s); danach **schließen sich die
  Gitter**. Scheitert der Kampf, gehen sie wieder auf. Ist Satan besiegt, bleiben sie für immer offen.
- **6 Wellen** aus zufällig gemischten Diener-Teufeln (alle 6 Figuren), in zwei Reihen links und rechts des Lavalochs.
  Startwerte: 4, 5, 6, 7, 8, 10 Teufel, je weiterem Spieler +1. Zwischen den Wellen 4 s Pause, vor Welle 1 3 s.
- Die **Bossleiste** zeigt Welle und übrige Teufel („Welle 3 / 6 – Teufel: 4 / 6“), nach dem Sprung Satans Leben.
- Nach Welle 6 **springt Satan vom Thron** in die Arena. Die alten Phasen (Wegteleportieren bei 2/3 und 1/3) sind weg.
- **Reset:** Ist niemand mehr in der Arena (2 s), ist der Kampf verloren: Satan, alle Teufel der Wellen und alle
  geworfenen Teufel verschwinden, Gitter auf. Beim nächsten Betreten beginnt alles neu mit vollem Leben.

## SH14 · Satan auf dem Thron

- Satan erscheint mit Flammen auf dem Thron, sobald der Countdown läuft, und sitzt dort während aller Wellen.
  **Nicht angreifbar** (nur Figur, keine Trefferbox). Er dreht sich leicht zum nächsten Spieler.
- Alle 3–7 s ein **Wurf** (Ablauf wie in der Vorführung: greifen, anschauen, ausholen, werfen; knapp 5 s):
  - **TNT** (40 %): 3 Blöcke verteilt um den Spieler, Sprengkraft 2,5.
  - **Feuerball** (40 %): großer Feuerball direkt auf den Spieler; glüht vorher in der Hand. Lässt sich wie beim Ghast
    zurückschlagen.
  - **Teufel** (20 %): ein zufälliger Diener-Teufel fliegt im Bogen und landet 3–7 Blöcke neben dem Spieler. Höchstens
    4 geworfene gleichzeitig; sie **zählen nicht zur Welle** und bleiben, bis man sie besiegt.
- TNT und Feuerbälle machen **nur Schaden**, zerstören keine Blöcke und zünden nichts an. Sie treffen auch Teufel; stirbt
  einer daran, jubeln die Ränge.
- **Jubel und Buhrufe:** Jubeln die Ränge, lacht Satan mit (zweimal nach vorn zucken, Klang). Buhen sie, brüllt er und
  schnaubt Rauch. Mitten im Wurf nur der Klang.

## SH15 · Sprung

Aufstehen, Keule greifen, Absprung, Bogen von gut 6 Blöcken Höhe, Landung auf dem Sand zwischen Thron und Lavaloch
mit **Beben** (4 Schaden und Rückstoß im Umkreis von 8 Blöcken). Teufel, die gerade fliegen, landen sofort.

## Satan in der Arena (vorläufig bis Paket 1F)

Lebensleiste (400), angreifbar, läuft auf den nächsten Spieler zu. Einziger Angriff: **Schlag von oben** (ausholen,
Schlag, Einschlag 3,5 Blöcke vor ihm mit 3 Blöcken Radius, 12 Schaden, Rückstoß, Beben-Effekt), danach 2,5 s Pause.
Immun gegen Feuer, Lava und Fallschaden. Sieg wie bisher: Truhe, Tor für immer offen.

## Startwerte (`balance.yml`, Abschnitt `bosses.satan`)

| Schlüssel | Bedeutung |
|---|---|
| `waves.sizes`, `waves.per-extra-player`, `waves.figures` | Teufel je Welle, Zuschlag je Spieler, welche Figuren |
| `waves.first-delay-seconds`, `waves.pause-seconds` | Wartezeit vor Welle 1 und zwischen den Wellen |
| `throne.throw-pause-seconds.min/max`, `throne.weights.*` | Pause zwischen Würfen, Anteile TNT/Feuerball/Teufel |
| `throne.tnt-count`, `tnt-spread`, `tnt-power` | TNT je Wurf, Streuung, Sprengkraft |
| `throne.fireball-speed`, `fireball-power` | Feuerball |
| `throne.devil-max-alive` | geworfene Teufel gleichzeitig |
| `arena.landing-*` | Beben bei der Landung |
| `arena.speed`, `arena.club-*` | Tempo und Schlag von oben |

`health` und `experience` gelten weiter. Die alten Werte für Klauen, Zunge, Fliegen usw. werden nicht mehr benutzt.

## Neue Testbefehle (in der Hölle)

- `/fr test boss satan` – wie bisher: in die Arena, Testmodus an, Kampf beginnt sofort (Satan auf dem Thron, Welle 1).
- `/fr boss welle <1-6>` – direkt zu dieser Welle springen.
- `/fr boss wave` – laufende Welle sofort beenden (nächste kommt).
- `/fr boss sprung` – Wellen überspringen, Satan springt sofort.
- `/fr boss attack oben`, `/fr boss hp <n>`, `/fr boss reset` – wie gewohnt.
- `/fr crowd cheer` bzw. `boo` – Satan sollte auf dem Thron mitmachen.

## Technik

- Neu `boss/SatanThrone` (Figur auf dem Thron, Würfe, Flugbahn geworfener Teufel, Jubel/Buh, Sprung) und
  `boss/SatanGiant` (Satan in der Arena mit Zombie-Körper als Trefferbox, übernimmt die Figur nach der Landung).
- `BossFight`: neue Zustände `BREAK` (Pause zwischen Wellen) und `JUMP`; die Hölle läuft über `tickHell`, der Himmel
  unverändert. `SpectatorManager.reactionHook` meldet Jubel und Buhrufe an den Kampf.
- Geworfenes TNT und Feuerbälle tragen die Boss-Markierung `satan_throw`; `BossManager.onExplode` leert dann die
  Blockliste.
- Der alte Satan (`SatanBoss`, Codex-Gigas-Figur) springt nur noch ein, wenn das neue Modell fehlt.

## Einspielen

Alte JAR (0.51.2) in `D:\MC-test\plugins` löschen, 0.52.0 liegt schon dort. Neue Welt anlegen.
