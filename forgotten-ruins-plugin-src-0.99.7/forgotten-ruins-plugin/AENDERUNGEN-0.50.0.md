# Forgotten Ruins 0.50.0 – Operation „SATANs Hell“, Paket 1B: das Kolosseum

Paket 1B der Roadmap „Operationen“ (SH5–SH8). Kompiliert gegen Paper 26.3 (Build 252); **im Spiel noch nicht
getestet**. Der Bauplan wurde außerhalb des Spiels geprüft (siehe unten).

In der Mitte der Hölle steht statt Kathedrale und Garten jetzt das **Kolosseum**. Der Himmel ist unverändert.

## SH5 · Grundbau

- **Arena** innen oval **81 × 51** (lange Achse Ost–West), außen **135 × 105**, Mauerkrone **36** hoch (Dornenkrone bis 39).
- **Ränge:** Podium (Mauer 6 hoch, von der Arena aus nicht zu erklimmen), drei Ränge, oben eine Säulengalerie als vierter Rang.
- **Fassade:** drei Arkadengeschosse und Attika, 60 Bögen rundum. Stein je Geschoss: Schwarzstein, Tiefenschiefer,
  Basalt, oben Netherziegel; Bögen, Bänder und Treppenläufe aus roten Netherziegeln, Säulen aus poliertem Basalt.
- **Arkadengang** im Erdgeschoss rundum begehbar (Seelenlaternen). Die Ränge sind nicht erreichbar.
- **Drei Tore:** Haupttor im Süden (zur Ankunft, gegenüber dem Thron), dazu Osten und Westen. Jedes Tor ist ein Tunnel
  durch den ganzen Ring mit Torbau zur Arena und Portal mit Giebel außen.
- **Kampfspuren:** zwei Breschen in der Mauerkrone (Nordosten, Südwesten), ein Loch in der Fassade, eingestürztes
  Galeriedach, Einschläge in den Rängen, Brandflecken und Schutt. Thron und Tore sind heil.

## SH6 · Lavaloch

Oval **17 × 11** in der Mitte, Rand aus Magma, Lava drei Blöcke unter dem Boden (drei tief). Wer hineinfällt, liegt in Lava.

## SH7 · Thron Satans

Mittig an der Nordseite auf einer Bastion, die in die Arena ragt (Plattform 5 über dem Sand). Sitz 7 breit, Lehne 11
breit und bis 27 hoch, mit Schädel aus Knochen und roten Augen, Hörner bis 33. Vier Säulen mit **Feuerschalen**,
dazwischen rote Tücher, zwei große Feuerschalen vorn, vier Lavakessel, zwei Banner an der Rückwand. Kein Dach, damit
Satan später (SH15) frei springen kann. Satan sitzt dort erst ab Paket 1E.

## SH8 · Teufelsstatuen und Landschaft

- Die **18 Teufelsstatuen** stehen an den drei Toren: je ein gepflasterter Weg von 30 Blöcken, **3 Sockel links, 3 rechts**,
  Blick zum Weg, dazwischen Feuerschalen.
- Der Weg von der Ankunft führt (im bekannten Bogen) zum Statuenweg des Haupttors, mit Feuerschalen am Rand.
- Der alte Höllengarten (Hecken, Brunnen, Alleen) entfällt; rund ums Kolosseum liegt flacher Höllenboden.

## Kampf bis Paket 1E

Der Kampf läuft noch nach den alten Regeln, nur am neuen Ort:

- **Fallgitter in den drei Tunneln** (unter dem 2. Rang) sind zu, bis 5 Diener draußen besiegt sind; nach einer
  Niederlage schließen sie wieder. Wer bei geschlossenen Gittern drinnen steht, wird vor das Haupttor gesetzt.
- Beim Betreten der Arena schließen **Gitter direkt an der Arena** für die Dauer des Kampfes.
- Satan erscheint vor dem Thron; die Wellen stehen in zwei Reihen links und rechts des Lavalochs.
- Boss und Diener erscheinen nur auf dem Sand, nicht auf der Bastion und nicht im Lavaloch.
- Schutz (kein Abbauen, Bauen, Auskippen, keine Explosionsschäden) gilt für Kolosseum, Vorplatz und Statuenwege.
- Wilde Teufel und Skelette erscheinen nicht im Kolosseum und nicht auf den Statuenwegen.

## Texte und Befehle

- Aufgabe im Codex: „Begebe dich zum Kolosseum“ (erfüllt am Kolosseum oder auf einem der Statuenwege).
- Codex-Seite `kathedrale_hoelle` heißt „Kolosseum der Hölle“. **Text und Bild zeigen noch die Kathedrale** (deine Sache).
- Meldungen: „Das Kolosseum der Hölle erwartet dich“, „Die Tore des Kolosseums …“.
- `/fr cathedral hell …` gilt jetzt fürs Kolosseum (`tp` = vor das Haupttor, `arena` = vor den Thron, `rebuild`,
  `doors`, `gate`).

## Neue Werte in der balance.yml

| Pfad | Standard | Bedeutung |
|---|---|---|
| `bosses.satan.wave-lines.x` | 24 | Abstand der zwei Wellen-Reihen von der Mitte |
| `bosses.satan.wave-lines.z-from` / `z-to` | -14 / 14 | Ausdehnung der Reihen |

`dimensions.cathedral-doors.*` gilt wie bisher für beide Dimensionen.

## Geprüft (ohne Server)

- Bauplan: rund 115 000 Blöcke; Lavaloch dicht, alle Feuer stehen auf Netherrack, alle Laternen hängen an einer Decke.
- Die drei Tunnel sind von außen bis in die Arena frei; der Arkadengang ist rundum begehbar.
- Zu Fuß (Laufen, Springen) erreicht man weder Podium, Ränge, Thron noch Torbauten.

## Einspielen

Plugin und Ressourcenpaket (beides in der JAR, **Ressourcenpaket geändert**). Alte JAR löschen, **neue Welt**.

## Testen

1. Start: Im Log „Kolosseum in Hölle: … Blöcke, Bau beginnt …“ und später „Kolosseum in Hölle fertig: 18 Statuen, …
   Tore zu“. Keine Zeile „Unbekannter Block im Bauplan“.
2. `/fr dim hell`, dann `/fr cathedral hell tp`: du stehst auf dem Statuenweg vor dem Haupttor, 3 Statuen je Seite.
3. Außen herumgehen: Fassade, Breschen im Nordosten und Südwesten, Ost- und Westtor mit ihren Statuen.
4. Durch einen Bogen in den Arkadengang, einmal rundherum. Im Tunnel ist das Fallgitter zu.
5. `/fr cathedral hell doors open`: Gitter heben sich an allen drei Toren. Hinein in die Arena: Lavaloch, Thron.
6. `/fr cathedral hell arena`: du stehst vor dem Thron.
7. Überlebensmodus, Arena betreten: nach 5 s schließen die Gitter an der Arena, Satan erscheint vor dem Thron.
   Bei 2/3 Leben die Welle: zwei Reihen links und rechts des Lavalochs.
8. Niederlage (sterben): Gitter an der Arena auf, Tunnelgitter wieder zu.
9. Draußen: Teufel und Skelette erscheinen nur außerhalb von Kolosseum und Statuenwegen.
