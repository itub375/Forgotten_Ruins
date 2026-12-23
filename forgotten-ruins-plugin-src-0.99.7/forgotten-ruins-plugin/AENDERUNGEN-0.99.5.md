# Forgotten Ruins 0.99.5 – Kloster: Spalt zum Wirtschaftsflügel zu, Truhe fällt auf den Boden

Stand 16.12.2026 · baut auf 0.99.4 auf · **Ressourcenpaket unverändert** · **neue Welt nötig** (der Klosterbauplan hat
sich geändert, bestehende Klöster bleiben wie sie sind).

## 1. Spalt zwischen Wirtschaftsflügel (Schmiede) und Konvent

Über der Ostmauer des Wirtschaftsflügels lag kein Dach: dort gilt die höhere Traufe des Konvents, darunter blieb ein
1 Block breiter Schlitz entlang der ganzen Hauswand. Jetzt läuft das Walmdach des Wirtschaftsflügels bis an die
Konventmauer, darunter ist Mauerwerk, und die Fuge zwischen Dach und Konvent-Traufe ist mit Putz geschlossen.
Der Durchgang zwischen beiden Häusern (Tür im Erdgeschoss) bleibt offen.

## 2. Schwebende Truhe im Kloster

Im eingestürzten Teil des Ostflügels brach der Holzboden des Obergeschosses unter einer Zimmertruhe weg. Neu: jede
Truhe ohne festen Block darunter fällt beim Bau des Bauplans bis auf den nächsten festen Block (Boden oder Schutt).
Betroffen war genau eine Truhe; sie liegt jetzt unten auf dem Schutthaufen im Einsturz.

## 3. Vorbereitung auf Minecraft 26.4

- Die Frostbite (neuer Eiszombie aus 26.4) zählt für die Verzauberung „Dämonenjäger“ als Monster
  (`tags/entity_type/hostile.json`, mit `"required": false`, damit der Tag auf 26.3 weiter lädt).
- Sonst nichts geändert – Details zum Stand von 26.4 siehe Chat vom 16.12.

## Bitte prüfen

1. Neue Welt, Kloster suchen: Zwischen Schmiede-Haus und Konvent darf von oben und von der Seite kein Schlitz mehr sein.
2. Ostflügel, eingestürzter Teil: Die Truhe liegt auf dem Schutt statt in der Luft.

*Für Claude (0.99.5):* `tools/build_monastery.py` – nach `place_roofs` Block „0.99.5: Spalt …“ (x = `WI[1]`, eigener
Zufallszustand, damit der restliche Bau gleich bleibt), vor „LUECKEN FUELLEN“ Block „TRUHEN FALLEN“ (passt `CHESTS`
an, damit `layouts/monastery.json` stimmt). Vorlage gegen 0.99.4: 111 Blöcke anders. Gebaut aus der 0.99.4-JAR:
`forgotten_monastery.nbt`, `layouts/monastery.json`, `hostile.json`, `paper-plugin.yml` ersetzt, keine Java-Änderung.
