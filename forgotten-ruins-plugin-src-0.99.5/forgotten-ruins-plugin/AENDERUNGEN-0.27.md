# Forgotten Ruins 0.27.0 – Michael, Schritt 3: die Belohnung

Stand 27.10.2026 · baut auf 0.26.0 auf. **Neues Ressourcenpaket** (Bild der Michael-Statue). Bestehende Welt geht.

## Was sich ändert

**Belohnungstruhe.** Wo Michael zerfällt, erscheint die Truhe **„Michaels Vermächtnis“**, wie bei Ophaniel und Beelzebub. Steht dort etwas, nimmt sie den nächsten freien Platz in der Halle. Darin:

- **Engelsschwert** (immer)
- **Statue des Michael**
- **Karte zum Himmelstor** (goldenes Banner)
- **Bonusbeute** der Mini-Bosse (`bosses.bonus-loot.mini`: 0–1 Netherit, 4–8 Diamanten, 6–12 Smaragde)

Die Schatztruhe hinter seinem Sockel bleibt wie bisher.

**Statue des Michael.** Eine besondere Trophäe (Engel, Variante 10), selten-lila („episch“) im Inventar, mit eigenem Bild:

- Aufstellen mit Rechtsklick auf einen Block (sie braucht 3 Blöcke Platz nach oben), Rechtsklick wechselt die Haltung (wacht, bereit, erwachen, aufladen), ein Schlag sammelt sie wieder ein. Vorschau: `docs/michael_trophaee.png`.
- In der Hand wirkt sie wie eine Engelstrophäe: einmal kein Fallschaden, dieselben Ladungen und Abklingzeit.
- Im Portalrahmen des Himmelstors zählt sie **nicht** als eine der drei Figuren (sie gehört später mittig vor das neue Tor, TO2).

**Statuen lassen keine Waffen mehr fallen (MB4).** Engelsschwert und Teufelsaxt gibt es nur noch von den Mini-Bossen. Getötete Statuen lassen jetzt unabhängig voneinander fallen:

- mit **50 %** ihre Trophäe (vorher 40 %),
- mit **75 %** einen Trank des Zerfalls.

Steht in deiner `balance.yml` noch der alte Standard 0.40, gilt automatisch 0.50.

**Karte zum Himmelstor nur noch von Michael.** In den Klostertruhen liegt nur noch die Karte zum Höllentor (10 %), bis Behemoth sie in Phase 5 bringt. Die Teufelsaxt gibt es bis dahin nur per Befehl.

**Trophäen V3–V5.** Die gab es schon (Bild, Drop, `/fr give trophy engel 3`). Neu: `/fr give totemset engel|teufel` gibt jetzt alle 6 Figuren statt nur v0–v2.

## Testbefehle

- `/fr give michael` – Statue des Michael
- `/fr give totemset engel` – alle 6 Engelstrophäen
- Belohnung ansehen: `/fr michael start`, `/fr michael zerfall`, besiegen, danach `/fr michael unlock` für den nächsten Versuch

## Einstellungen (balance.yml)

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `statues.medium.trophy-drop-chance` | 0.50 | Trophäe beim Töten einer Statue |
| `statues.medium.decay-potion-drop-chance` | 0.75 | Trank des Zerfalls beim Töten einer Statue (neu) |
| `names.engel.v10` | Michael | Name auf der Statue |

## Technisches

- `Figures.MINI_BOSS = 10`: Variante für die Statue des Mini-Bosses. `StatueModels.variant(ENGEL, 10)` liefert Michael mit vier Haltungen aus seinen Kampfhaltungen. Dadurch funktionieren Aufstellen, Haltungen, Einsammeln und Totem wie bei jeder Trophäe.
- `RuinLoot.michaelRewards`, `Site.rewardChest`. `StatueManager.rollDrops` (Trophäe und Trank getrennt gewürfelt).
- `GateManager`: Varianten ab 6 passen nicht in den Portalrahmen.
- `tools/gen_items.py`: Bild `trophy/engel_v10`.

## Geprüft

- Gegen die echte Paper-API übersetzt. `statues.json` unverändert, im Ressourcenpaket sind nur Bild und Modell der Michael-Statue dazugekommen.
- **Nicht im Spiel getestet.**

## Bitte prüfen

1. Michael besiegen: Erscheint die Truhe an seiner Stelle, mit Schwert, Statue, Karte und Bonusbeute? Zeigt die Karte zum Himmelstor?
2. Statue des Michael aufstellen: richtige Größe, Haltungen, einsammeln, als Totem in der zweiten Hand?
3. Normale Statuen: kein Schwert mehr, dafür oft ein Trank des Zerfalls?
4. Gefällt dir das Inventarbild?
