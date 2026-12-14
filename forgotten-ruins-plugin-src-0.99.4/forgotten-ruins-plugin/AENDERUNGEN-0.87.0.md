# Forgotten Ruins 0.87.0 – Ring des Ophaniel: kreisender Ring

Stand 09.12.2026 · baut auf 0.86.0 auf · Paket C (TP6 Boss-Loot), zweites Item · **nur Java-Code und
`balance.yml`**, das Ressourcenpaket ist unverändert (nutzt Ophaniels vorhandenes Ringmodell).

## Neu: Der Ring kreist um den Träger

Solange der Ring des Ophaniel in der **zweiten Hand** steckt, kreist einer von **Ophaniels inneren Ringen** um den
Spieler:

- **Modell:** der zweitgrößte Ring Ophaniels (`ring2`) mit offenen Augen, voll leuchtend
- **Größe:** 1,6 Blöcke Durchmesser, auf eine Minecraft-Figur angepasst; sitzt um die Körpermitte und reicht nicht
  bis auf Augenhöhe
- **Bewegung:** um 30° schräg gekippt, dreht sich um sich selbst (die Augen rollen mit), und die gekippte Achse wandert
  langsam um den Spieler, wie bei Ophaniel
- folgt dem Körper beim Hocken, Schwimmen und Gleiten und hängt beim Rennen und Fliegen nicht hinterher
- verschwindet, sobald der Ring aus der zweiten Hand genommen wird, bei Unsichtbarkeit, im Zuschauermodus und beim Tod
- Licht, Ablenken von Geschossen und kürzere schädliche Effekte bleiben wie bisher

Werte (`balance.yml`, `items.rewards.ring.halo`):

| Wert | Standard | Bedeutung |
|---|---|---|
| `enabled` | true | Ring anzeigen |
| `diameter` | 1.6 | Durchmesser in Blöcken |
| `tilt-degrees` | 30 | Schräglage |
| `spin-speed` | 4 | Eigendrehung (Grad je Tick) |
| `wobble-speed` | 1.5 | Wandern der Achse (Grad je Tick) |
| `self-visible` | true | false = nur andere Spieler sehen den eigenen Ring |

## Bitte prüfen

1. `/fr give reward ring`, in die zweite Hand: Erscheint der Ring? Größe und Schräglage passend? Auch in F5 ansehen.
2. Hocken, Sprinten, Schwimmen, mit Elytra fliegen: bleibt er am Körper?
3. Ring in die Haupthand oder ins Inventar: verschwindet er?
4. Stört er in der Ich-Perspektive? Sonst `self-visible: false`.

---

*Für Claude:* neue Klasse `reward/RingHalo` (ein nicht gespeichertes `ItemDisplay` je Träger, Modell
`forgotten_ruins:boss/ophaniel/ring2_open`, Helligkeit 15). `RewardRing.tick()` ruft jeden Tick `halo.update(p, on)`.
Position = Mitte der Trefferbox plus Bewegung des letzten Ticks (Vorausrechnung, `teleportDuration` 1).
Drehung `rotateY(axis)·rotateX(tilt)·rotateY(spin)`, Skalierung `diameter / 2` (Ringmodell bei Größe 1 = 2 Blöcke).
Bewusst kein Passagier am Spieler (Teleport und Portale mit Passagieren schlagen fehl). Werte in `RewardConfig`
(`ringHalo*`).
