# Forgotten Ruins 0.51.1 – Testkampf mit Satan (Vorführung)

Baut auf 0.51.0 auf. Kompiliert gegen Paper 26.3 (Build 252), **im Spiel noch nicht getestet**. Nur Plugin geändert,
Ressourcenpaket gleich wie 0.51.0.

## Neuer Befehl `/fr satan testkampf`

1. Testmodus an (kein Schaden, kein Hunger), Überlebensmodus.
2. Du stehst in der Arena südlich vom Lavaloch, mit Blick zum Thron.
3. Satan sitzt auf dem Thron und wirft **dreimal TNT**. Jeder Wurf läuft so ab: greifen neben den Thron, TNT anschauen, seitlich ausholen, werfen. Bei jedem Wurf fliegen drei echte TNT-Blöcke verteilt um dich herum. Sie zerstören keine Blöcke, das Kolosseum ist geschützt.
4. Er **steht auf**, greift die Keule und **springt in die Arena** (Bogen, Landung mit kleinem Beben).
5. Er zeigt **jeden der acht Angriffe zweimal**, mit Pausen dazwischen (2,5 s bzw. 4 s vor dem nächsten Angriff):

   | Angriff | Ablauf |
   |---|---|
   | Schlag von oben | |
   | Seitenschlag | |
   | Drop | fliegt mit fünf Flügelschlägen 10 Blöcke hoch und lässt sich fallen |
   | Feuerstrahl | dreht sich dabei mit dir |
   | Beschwörung | |
   | Ransaugen | |
   | Stampfer | |
   | Lava-Heilung | läuft in das Lavaloch und wieder heraus |

   Vor jedem Angriff dreht er sich zu dir.
6. Was gerade passiert, steht in der Aktionsleiste. Am Ende bleibt die Figur stehen.

Die ganze Vorführung dauert etwa zweieinhalb Minuten. **Abbrechen oder aufräumen:** `/fr satan weg`.

## Was die Vorführung nicht ist

- Satan hat **keine Trefferbox**, macht **keinen Schaden** (außer dem TNT, das der Testmodus abfängt) und hat keine
  Lebensleiste. Beben, Magma, Feuer und Lava sind nur durch Klänge, Partikel und einen kleinen Ruck angedeutet. Die echten Effekte
  und der Kampf kommen mit Paket 1E/1F.
- Solange die Vorführung läuft (bis `/fr satan weg`), **startet der normale Kampf in der Hölle nicht**. Nach `/fr satan weg`
  würde er wie gewohnt beginnen, wenn du noch in der Arena stehst.

## Technik

- Neu `boss/SatanShow` (Drehbuch mit Haltungen, Bewegungen im Bogen oder Gehen, Drehen zum Spieler, TNT mit
  berechneter Flugbahn). `BossFight` startet in der Hölle nicht, solange `SatanShow.active()`.
- `/fr satan figur` bzw. `thron` beenden eine laufende Vorführung und umgekehrt.

## Einspielen

Alte JAR (0.51.0) löschen, 0.51.1 liegt schon in `D:\MC-test\plugins`. Bestehende Welt aus 0.51.0 geht.
