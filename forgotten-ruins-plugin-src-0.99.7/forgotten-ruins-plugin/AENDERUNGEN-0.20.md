# Forgotten Ruins 0.20.0 – Änderungen

Paper 26.3 · Stand 23.10.2026 · baut auf **0.19.0** auf
Umgesetzt: **Roadmap „Vision“, Phase 1** (Fundament und schnelle Gewinne): GR1, GR2, GR3, KL1, KL2, KL3, KL4, NA1.

## Beim Update beachten

- **Neue Welt** wie immer, keine Migration.
- `balance.yml` wird beim Start auf **Stand 4** gehoben: Trophäenchance 0.30 → 0.40 (nur wenn dort noch der alte Standard steht), die drei alten Kartenchancen (`shrine-to-church`, `treasure-to-shrine`, `graveyard-to-church`) werden entfernt. Neue Abschnitte (`sites.world-rule`, `sites.figures`, `names`, `bosses.bonus-loot`, `loot.maps.chain-chance`) gelten mit ihren Standardwerten, auch wenn sie in deiner Datei fehlen.
- **Ressourcenpaket:** nur neue Texte (Friedhofskarte, Fortschritte). Alles hat einen deutschen Rückfalltext, das alte Paket funktioniert also weiter. Bei `mode: url` trotzdem die neue Zip hochladen, wenn du die englischen Texte willst.
- `config.yml` bleibt unverändert.

## ⚠ Folge der Welt-Regel bis Phase 5

In der Oberwelt stehen jetzt **nur noch Engel** (auch die kleinen Statuen in der Kirche sind alle Putten). Teufel gibt es erst wieder, wenn Phase 5 die Nether-Orte baut. Bis dahin bekommt man im Überlebensmodus **keine Teufelstrophäen** und damit kein Höllentor auf. Zum Testen:

- `/fr give totemset teufel` bzw. `/fr summon teufel`, oder
- `/fr set sites.world-rule false` (alte Mischung, gilt für neu erscheinende Statuen).

## GR1 · Figurensystem mit 6 Varianten

- Jede Figur kann jetzt **v0–v5** haben. Welche an welchem Ort erscheinen, steht in `balance.yml`:

  ```yaml
  sites:
    figures:
      shrine: [0, 1, 2]
      graveyard: [0, 1, 2]
      church: [0, 1, 2]
      monastery: [3, 4, 5]   # Kloster, Phase 3
  ```
- Varianten ohne Modell werden übersprungen. Bleibt keine übrig (Kloster, bevor Phase 2 die Modelle liefert), erscheinen alle vorhandenen; das steht dann einmal im Log.
- Kirchen würfeln die Variante jetzt über dieselbe Liste (vorher: alle Modelle), Altar und Friedhof beim Anlegen.
- Testbefehle nehmen Varianten 0–5: `/fr summon`, `/fr test statue`, `/fr summon diener`, `/fr test diener`, `/fr give trophy`. Für v3–v5 kommt bis Phase 2 die Meldung „hat noch kein Modell“.

## GR2 · Oberwelt nur Engel, Nether nur Teufel

- Gilt für **alle Orte**: Altar, Friedhof, beide Sockel der Kirche und ihre kleinen Statuen. Auch der Altarschmuck am Friedhof folgt der Figur.
- Ältere Orte werden beim nächsten Erscheinen einer Statue angepasst (die Variante wird dann neu gewürfelt).
- **Nicht** betroffen: Himmel und Hölle, Bosse, Diener, Testbefehle.
- Schalter: `sites.world-rule` (Standard `true`).

## GR3 · Orte merken sich ihre Welt

- Jeder neue Ort speichert `realm` (`overworld` oder `nether`) in `sites.json`. Alte Einträge ohne Wert lesen ihn aus der Welt.
- Ortssuche, `/locate structure forgotten_ruins:…`, `/fr locate` und alle Karten suchen **nur in der Welt, in der man steht** bzw. in der die Truhe steht. Im Nether findet die Suche bis Phase 5 nichts und sagt das auch.
- `/fr site` und `/fr sites` zeigen die Welt an, `/fr site` zusätzlich Name und Variante der Figur.

## KL1 · Fortschritte „Stairway to Heaven“ und „Highway to Hell“

- Wer zum ersten Mal **durch das Himmels- bzw. Höllentor** geht, bekommt den Fortschritt (Rahmen „Herausforderung“, mit Meldung im Chat).
- Versteckt, bis man ihn hat. Er hängt im Reiter **Abenteuer**, ein eigener Reiter entfällt (Aufgaben kommen später ins Codex-Buch).
- Nur das Tor zählt, `/fr dim heaven|hell` nicht.
- Dateien: `datapack/data/forgotten_ruins/advancement/stairway_to_heaven.json`, `highway_to_hell.json`.

## KL2 · Bonusbeute der Bosse

Bei **jedem Sieg** liegt in der Belohnungstruhe zusätzlich (auch wenn die Belohnungen schon vergeben sind):

| | Netheritbarren | Diamanten | Smaragde |
|---|---|---|---|
| **Große Bosse** (Ophaniel, Beelzebub) | 2–4 | 12–20 | 16–32 |
| **Mini-Bosse** (Michael, Behemoth, ab Phase 3/5) | 0–1 | 4–8 | 6–12 |

Werte unter `bosses.bonus-loot.big` bzw. `.mini`, je `[min, max]`. Testsiege (`/fr test boss`) geben weiterhin nichts.

## KL3 · Kartenkette, Teil 1: Altar → Friedhof → Kirche

- Jeder Ort hat **50 %** Chance auf eine Karte, gewürfelt **einmal je Ort** (und Nachfüllen) beim ersten Öffnen einer Truhe; die Karte liegt dann in dieser Truhe.
- Die Karte zeigt **immer zum nächstgrößeren Ort**: Altar → nächster Friedhof, Friedhof → nächste Kirche. Ein an eine Kirche angebauter Friedhof zeigt nie auf die eigene Kirche.
- **Weggefallen:** Karte aus der guten Kirchentruhe zum Altar (zeigte rückwärts).
- **Bis zum Kloster (Phase 3)** bleibt die alte Torkarte: jede Kirchentruhe 10 % zum Himmels- oder Höllentor. Mit KL5 wird daraus Kirche → Kloster → Tor.
- Neuer Kartenname „Karte zum vergessenen Friedhof“, Testbefehl `/fr give map graveyard`.
- Werte: `loot.maps.chain-chance` (0.50), `loot.maps.max-per-site` (1), `loot.maps.gate-chance` (0.10).

## KL4 · Trophäenchance 40 %

`statues.medium.trophy-drop-chance` steht jetzt auf **0.40** (vorher 0.30), für alle Statuen.

## NA1 · Namen für alle Figuren

| Variante | Engel | Teufel |
|---|---|---|
| v0 | Uriel | **Asmoday** (Platzhalter, siehe unten) |
| v1 | Azrael | Aym |
| v2 | Jophiel | Amon |
| v3 | Raphael | Focalor |
| v4 | Gabriel | Morax |
| v5 | Camael | Malphas |

- Zu sehen an **Trophäen** („Engelsstatue Uriel“, „Teufelsstatue Aym“), an **Dienern** (Todesmeldung „… wurde von Uriel gerichtet“) und in den Testbefehlen (`/fr info`, `/fr site`, `/fr hitbox info`).
- Änderbar ohne neues Ressourcenpaket: `/fr set names.teufel.v0 <Name>`.
- **Teufel v0** war in der Roadmap offen. Platzhalter ist **Asmoday** (König mit Stier-, Menschen- und Widderkopf, passt zum Ziegenteufel). Die übrigen Dämonen stehen so in der *Pseudomonarchia Daemonum*: Aym (Feuerbrand), Amon (speit Feuer), Focalor (Greifenflügel, Meere), Morax (Stiergestalt), Malphas (Krähe).

## Geprüft

Kompiliert gegen die Paper-API 26.3. Fortschritt-JSONs geprüft. Nicht im Spiel getestet. Bitte prüfen:

1. Neue Welt: Altar, Friedhof und Kirche haben nur Engel, auch die kleinen Statuen.
2. `/fr site` an einem Altar: Welt „Oberwelt“ und Figur mit Name.
3. Altartruhe öffnen (ggf. mehrere Altäre): Friedhofskarte zeigt auf den nächsten Friedhof.
4. Durch Himmels- und Höllentor gehen: Fortschritt erscheint (Toast und Chat).
5. Boss besiegen: Netherit, Diamanten und Smaragde in der Truhe.
6. Trophäe aufheben: Name „Engelsstatue …“.
