# Forgotten Ruins 0.88.0 – Ring des Ophaniel: pendelnde Neigung und Abwehr-Reaktion

Stand 09.12.2026 · baut auf 0.87.0 auf · **nur Java-Code und `balance.yml`**, Ressourcenpaket unverändert.

## Neigung bewegt sich

Der kreisende Ring hat keine feste Schräglage mehr: Seine Neigung pendelt weich zwischen **15° und 45°** hin und her
(ein volles Pendeln dauert 6 s). Zusammen mit der Eigendrehung und der wandernden Achse wirkt er lebendiger. Auch bei
45° bleibt er unter Augenhöhe.

## Reaktion beim Abwehren

Lenkt der Ring ein Geschoss ab (Pfeil, Feuerball, Lichtball, Lavabrocken …):

- **dreht er sich schlagartig schnell** (6-fach), das läuft in 1,5 s weich wieder aus
- **die Augen leuchten** (Ophaniels leuchtendes Ringmodell), so lange wie die schnelle Drehung
- Mehrere Abwehren hintereinander verlängern das einfach

Werte (`balance.yml`, `items.rewards.ring.halo`):

| Wert | Standard | Bedeutung |
|---|---|---|
| `tilt-min` / `tilt-max` | 15 / 45 | Bereich der Neigung (Grad), `tilt-degrees` entfällt |
| `tilt-period-seconds` | 6 | Dauer eines vollen Pendelns |
| `deflect-spin-factor` | 6 | so viel schneller dreht er beim Abwehren |
| `deflect-seconds` | 1.5 | so lange dreht er schnell und leuchten die Augen |

## Bitte prüfen

1. Ring in die zweite Hand: pendelt die Neigung sichtbar, aber ruhig?
2. Von einem Skelett beschießen lassen (Ablenkchance 50 %): schnelle Drehung und leuchtende Augen bei jedem
   abgelenkten Pfeil?

---

*Für Claude:* `RingHalo`: `sway` (Phase, Kosinus zwischen `ringHaloTiltMin/Max`), `flare(Player)` setzt `flare`-Ticks;
Drehfaktor `1 + (factor-1)·min(1, 1,5·rest/dauer)`, Modellwechsel `ring2_open` ↔ `ring2_lit` über `setLit`.
`RewardRing` ruft `halo.flare(p)` in `deflect()` (Vanilla-Geschosse) und `deflectCustom()` (Plugin-Geschosse).
