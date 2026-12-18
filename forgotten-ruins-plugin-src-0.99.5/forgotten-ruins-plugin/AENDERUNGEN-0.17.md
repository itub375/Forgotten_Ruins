# Forgotten Ruins 0.17.0 – Änderungen

Paper 26.3 · Stand 23.10.2026 · baut auf **0.16.1** auf
Umgesetzt aus der Roadmap: **Paket H, zweiter Teil** (BL7–BL9, Skins am Amboss). Es fehlt noch BL10 (Ring des Ophaniel).

## Beim Update beachten

- **Das Ressourcenpaket ist dasselbe wie in 0.16.1.** Nichts neu hochladen.
- `balance.yml`: neue Werte `items.rewards.wings.glide-boost`, `…wings.max-speed` und `items.rewards.skin-cost-levels`. Fehlen sie, gelten die Standardwerte. Die alten Werte `wings.rescue-seconds` und `rescue-speed` werden nicht mehr gebraucht und können stehen bleiben.
- **Schwingen, die schon jemand trägt,** gelten als Elytra, auf der der Skin schon angebracht ist. Sie behalten Aussehen und Unzerbrechlichkeit und sind ab jetzt schneller. Beim Tod bleiben sie nicht mehr erhalten, und es gibt keinen Aufwind im Himmel mehr.
- **Ein Schädel aus 0.16.0** wird automatisch zum Skin. Sitzt er gerade auf dem Kopf, wandert er ins Inventar, oder auf den Boden, wenn das Inventar voll ist.
- `config.yml` und Welten bleiben unverändert.

## BL9 · Skins am Amboss

| links | rechts | Ergebnis |
|---|---|---|
| Elytra | Schwingen des Ophanim | Elytra mit dem Flugbild der Schwingen |
| beliebiger Helm (Leder bis Netherit, Schildkrötenpanzer) | Schädel des Beelzebub | Helm, der auf dem Kopf als gehörnter Schädel erscheint |

- Kostet **5 Erfahrungsstufen** (`items.rewards.skin-cost-levels`). Umbenennen im selben Schritt geht.
- **Der Skin wird verbraucht** und lässt sich **nicht wieder abnehmen**.
- **Weiter einzigartig:** Das Item mit Skin ist ab jetzt selbst die Belohnung, mit derselben Kennung und demselben Schutz vor Verlust und Vervielfältigung. Fällt es ins Nichts oder stirbt man durch einen Absturz aus dem Himmel, kehrt das **ganze Item** samt Verzauberungen in die Belohnungstruhe zurück.
- **Wie das normale Item:** Mit Skin lässt sich das Item am Amboss reparieren, verzaubern (Bücher) und umbenennen, und am Zaubertisch verzaubern. Schleifstein und Schmiedetisch bleiben gesperrt. Einen Diamanthelm also **vor** dem Schädel zu Netherit aufwerten.
- Der Skin passt nur auf normale Items, nicht auf eigene Gegenstände des Plugins oder auf ein Item, das schon einen Skin trägt.
- Im Inventar zeigt das Item das Bild der Belohnung.

## BL7 · Schwingen des Ophanim als Skin für Elytren

- Allein sind die Schwingen nur noch ein Skin, man kann sie nicht mehr anziehen.
- Die Elytra mit Skin bekommt:
  - **Aussehen:** das Flugbild der Schwingen (weiße Federn, goldene Spitzen, Augen)
  - **Unzerbrechlichkeit**
  - **Schnelleres Gleiten:** Beim Gleiten schiebt sie laufend leicht in Blickrichtung, bis 1,8 Blöcke pro Tick. Raketen funktionieren weiter. Ein leichter Lichtschweif zeigt den Schub.
- **Entfallen** auf deinen Wunsch: Behalten beim Tod und der Aufwind im Himmel.
- Werte: `items.rewards.wings.glide-boost` (Schub, 0 = aus) und `max-speed`.

## BL8 · Schädel des Beelzebub als Skin für Helme

- Allein ist der Schädel nur noch ein Skin, man kann ihn nicht mehr aufsetzen.
- Der Helm mit Skin zeigt auf dem Kopf den Schädel in der Größe aus 0.16.1. Er schützt wie vorher, behält seine Verzauberungen und nutzt sich weiter ab.
- **Zerbricht der Helm,** geht der Schädel nicht verloren: Er kehrt als Skin in die Belohnungstruhe des Beelzebub zurück. Der Träger bekommt eine Nachricht.

## Nicht im Spiel getestet

Kompiliert. Bitte prüfen:

1. Amboss: Elytra + Schwingen sowie Diamanthelm + Schädel. Erscheint das Ergebnis, kostet es 5 Stufen, und ist der Skin danach weg?
2. Elytra mit Skin: Flugbild, unzerbrechlich, spürbar schneller? Ist der Schub zu stark oder zu schwach, `glide-boost` ändern und `/fr reload`.
3. Helm mit Skin: Erscheint der Schädel auf dem Kopf, und stimmt die Rüstung im Inventar?
4. Danach Bücher auf Elytra und Helm mit Skin am Amboss.
