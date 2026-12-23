# Forgotten Ruins 0.50.1 – Kolosseum: Anpassungen nach dem ersten Test

Vier Anpassungen zu Paket 1B (0.50.0). Kompiliert gegen Paper 26.3 (Build 252); **im Spiel noch nicht getestet**,
Bauplan und Landschaft außerhalb des Spiels geprüft.

## 1 · Lavaloch mit Stufen

Der Lavasee ist unverändert **17 × 11** und liegt drei Blöcke unter dem Boden. Statt einer senkrechten Wand führen
jetzt **drei Stufen** rundherum nach oben (je einen Block hoch), oben wie bisher ein Rand aus Magma. Wer hineinfällt,
kann an jeder Stelle des Ufers hinaussteigen. Das Loch ist dadurch oben etwa 25 × 19 groß. Auf den Stufen liegt nur
wenig Magma (etwa jeder siebte Block).

## 2 · Hölle bis an die Mauer

Der alte Gartenkreis (Radius 100) war noch eben und leer. Jetzt ist nur noch der **Baugrund** eben: Ring mit Vorplatz
(7 Blöcke) und die drei Statuenwege. Direkt dahinter beginnt die normale Hölle mit Hügeln, Feuer, Seelenfeuer,
Flecken aus Schwarzstein und Seelenerde, Basaltsäulen und Lavarinnen. Abstände: Lava 12 Blöcke vom Baugrund und
10–14 von den Wegen, Säulen 10–12.

## 3 · Übergang am Haupttor

Der Statuenweg (9 breit) **verjüngt sich über 12 Blöcke** auf den Weg zur Ankunft (5 breit); das lose Pflaster am
Rand läuft dabei schmaler aus und reicht noch ein Stück am schmalen Weg entlang. Beide Wege haben jetzt dasselbe
Pflaster (rote Ränder, rote Mittellinie).

## 4 · Wege im Osten und Westen

Hinter den Statuen verjüngen sich auch diese Wege und laufen dann **58 Blöcke in die Hölle** hinein, in einem leichten
Bogen (der östliche nach Süden, der westliche nach Norden), mit Feuerschalen am Rand. Am Ende liegt ein **runder
Platz** (Durchmesser 11) mit einer Feuerschale in der Mitte. Die Wege folgen dem Gelände; daneben ist der Boden
geglättet, Lava und Säulen halten Abstand.

## Geprüft (ohne Server)

- See 17 × 11, Lava dicht; von allen 56 Zellen der untersten Stufe führt ein Weg nach oben, jede Randzelle des Sees
  grenzt an eine Stufe.
- Vorschau mit echter Höllenlandschaft (Draufsicht und Ansichten in `tools/vorschau_kolosseum`).

## Einspielen

Nur das Plugin hat sich geändert (Ressourcenpaket wie 0.50.0). Alte JAR löschen, **neue Welt** (die Landschaft der
Hölle entsteht beim Erzeugen der Welt).

## Testen

1. `/fr dim hell`, `/fr cathedral hell tp`: rund um Kolosseum und Wege liegt normale Hölle, kein leerer Ring mehr.
2. Vom Haupttor nach Süden gehen: der Weg wird gleichmäßig schmaler und führt im Bogen zur Ankunft.
3. Ost- und Westtor: Weg hinter den Statuen wird schmaler, führt in die Hölle und endet in einem runden Platz.
4. `/fr cathedral hell doors open`, in die Arena, ins Lavaloch springen (Feuerschutz oder Kreativ zum Ansehen):
   über die Stufen kommt man überall wieder hinaus.
