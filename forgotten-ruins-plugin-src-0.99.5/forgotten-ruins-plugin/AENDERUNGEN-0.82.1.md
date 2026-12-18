# Forgotten Ruins 0.82.1 – Satan-Spawnpunkte verteilt, neue Intro-Schrift aus dem Editor

Stand 08.12.2026 · baut auf 0.82.0 auf · **Ressourcenpaket geändert** (neue Schriften) · `balance.yml` wird auf Stand 22 angehoben.

## 1. Satan-Spawnpunkte: über die Arena verteilt und weiter innen

In 0.82 war ein Fehler in der Verteilung: Sobald die Punkte um die Ellipse herum „überliefen“, rutschten alle übrigen an
dieselbe Stelle. Deshalb standen fast alle auf einer Seite. Das ist behoben.

Außerdem gibt es jetzt **zwei Ellipsen weiter innen** statt einer am Rand:

- außen 27 × 16 Blöcke von der Mitte (vorher 32 × 18)
- innen 18 × 11 Blöcke

Die Teufel werden nach Umfang auf beide verteilt, auf jeder gleichmäßig und bei jeder Welle anders gedreht. Lavaloch und
Säulen bleiben frei.
Einstellbar unter `bosses.satan.wave-ellipse.rings`: Liste von `[Ost-West, Nord-Süd]`. Es dürfen auch drei Ellipsen sein,
z. B. `[[28, 17], [21, 12], [14, 9]]`.
Ansehen mit `/fr test spawnpunkte`.

## 2. Neue Intro-Schrift (aus `FR-Intro-Schrift_2026-12-04`)

Alle drei Reden haben die neuen Texte und Zeiten aus deinem Editor-Stand übernommen:

- **Satan – Intro:** „Willkommen in meiner Arena, | ihr törichten Narren!“, „HA HA HA HA HA!“, „Möget ihr geschlachtet werden!“
- **Satan – vor dem Sprung:** „Ihr konntet | meine Gladiatoren besiegen“, „Aber jetzt“, „Spiel ICH mit“
- **Ophaniel:** die sechs Sätze. Der Befehl ist jetzt **„Bereinigt diesen | Schandfleck“** (1,5 s).

**Der Stil wird jetzt im Spiel umgesetzt.** Neu sind diese Einträge je Rede:

- `style`: Grundstil für oben und unten, dazu Ein- und Ausblendzeit.
- `line-styles`: die Abweichungen je Zeile.
- `command-style`: der Stil des Befehls bei Ophaniel.

Damit funktionieren:

- **Größe** (z. B. 80 %, 140 %, 200 %). Dafür gibt es neue, skalierte Minecraft-Schriften im Ressourcenpaket, in Schritten
  von 12,5 %. Möglich sind etwa 60–250 %.
- **Farbe, fett, kursiv, unterstrichen, Schatten, dx** (dx nur grob).
- **Zittern:** Die Zeile „HA HA HA HA HA!“ zittert, wie in der Editor-Notiz gewünscht. Sie springt alle 2 Ticks 1 Pixel
  hoch, runter und zur Seite. Für andere Zeilen in `line-styles` einfach `shake: true` eintragen.

Noch **nicht** möglich: andere Schriftarten als „Minecraft Standard“, Farbverlauf (`color2`), `dy` und `spacing`.
In deinem aktuellen Stand nutzt du davon nichts.

Die Migration ersetzt beim ersten Start die alten Reden in deiner `balance.yml` durch die neuen. Für spätere Editor-Stände
gibt es `tools/intro_editor_to_yaml.py`: Es wandelt die Editor-Datei in diese Einträge um. Du kannst sie mir aber auch
einfach wieder schicken.

## Testen

- Satan: `/fr test endkampf` zeigt nur den Kampf. Für das Intro einen normalen Kampf starten (Arena betreten); für die Rede
  vor dem Sprung `/fr boss welle 4` und die Welle beenden.
- Ophaniel: Auftakt in der Kathedrale.
- Das Ressourcenpaket hat sich geändert, beim Betreten wird es neu geladen.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.82.0) bitte selbst löschen.

---

*Für Claude:* `BossFight.ellipseSpots()` mit Binärsuche und `rings`. Neue Klasse `boss/SpeechStyle` (Part/Line, `of()`,
`render()`), `BossFight.speakLine(text, len, strong, path, lineKey, index)`, `showStyled()`, `tickShake()` (aus `tick()`).
Schriften: `tools/gen_intro_fonts.py` → `forgotten_ruins:intro_<5..20>[_u|_d]`, `intro_space` (U+E000+32±n).
`BalanceFile` Stand 22.
