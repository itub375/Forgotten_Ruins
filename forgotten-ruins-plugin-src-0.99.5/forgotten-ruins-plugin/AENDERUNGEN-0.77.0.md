# Forgotten Ruins 0.77.0 – TP1b: Codex nur bei den Anhängern, Seitenhandel, Buchstand als Ablage, Codex-Einbände

Stand 07.12.2026 · baut auf 0.76.0 auf · **Ressourcenpaket erweitert** (Codex-Einbände). Neue Welt empfohlen.

**Auf dem Testserver in der Arbeitsumgebung geprüft (ohne Spieler):** startet ohne Fehler; ein Kreuzritter aus 0.76 bekommt
auf Stufe 5 die neuen Angebote dazu (Seiten auf Stufe 2–5, Einband; die Seite der Stufe 5 war beim Test „ausverkauft“).
**Nicht geprüft** (braucht einen Spieler): Codex ablegen und nehmen, Anzeige beim Anschauen, Einband auftragen.

## 1 · Codex nur noch bei den Anhängern

- Beim ersten Betreten gibt es **keinen Codex** mehr, und er ist **nicht mehr herstellbar** (Rezept an der Werkbank entfernt).
- Den Codex gibt es nur bei **Kreuzrittern und Satanisten** (Stufe 1). Rechtsklick mit dem gekauften Codex bindet ihn an
  dich – **nur, wenn du noch keinen hast** („Du besitzt bereits einen Codex“). Man kann ihn also kaufen, um den Händler
  aufzuleveln, ohne etwas zu verlieren.
- Ohne Codex lassen sich gefundene Seiten nicht eintragen (Meldung, die Seite bleibt), und Boss-Seiten werden nicht
  eingetragen. Spieler, die schon einen Codex haben, behalten ihn.

## 2 · Codex-Seiten im Handel (Stufe 2–5)

Je Stufe eine Seite, bei **jedem Nachschub eine neue zufällige**. Kreuzritter verkaufen die Engel-Seite,
Satanisten die Teufel-Seite, Kapitel 1 haben beide.

| Stufe | Seiten | Preis |
|---|---|---|
| 2 | Strukturen und Allgemeines (Kapitel 1, Altäre/Friedhöfe/Kirchen/Klöster, Totems, Verzauberungen) | 6 Smaragde |
| 3 | Himmel bzw. Hölle (Welt und Kathedrale/Kolosseum) | 10 Smaragde |
| 4 | Diener (Engel bzw. Teufel, kleine/mittlere, die sechs Figuren) | 14 Smaragde |
| 5 | Mini-Boss und Boss (Michael/Ophaniel bzw. Behemoth/Satan) – **nur zu 30 %** nach einem Nachschub, sonst ausverkauft | 28 Smaragde |

## 3 · Buchstand als Ablage für den Codex

- **Rechtsklick mit dem eigenen Codex** auf einen Buchstand legt ihn sicher ab. Auf den Stand passen **nur Codexe**, und
  nur dein eigener.
- Liegt ein Codex darauf, **leuchtet** der Stand (Modell hell, Lichtblock darüber, Zauberzeichen und je nach Stand
  Lichtfunken bzw. kleine Flammen).
- **Wer den Stand anschaut, sieht, wem der Codex gehört** („Codex von …“).
- **Nur der Besitzer** nimmt ihn wieder: Rechtsklick mit leerer Hand.
- Solange ein Codex darauf liegt, lässt sich der Stand **nicht abbauen**. Verschwindet der Stand trotzdem (Befehl,
  überbaut), kehrt der Codex zum Besitzer zurück.

## 4 · Codex-Einbände

- **Einband des Kreuzritters** (weiß, rotes Kreuz, Goldecken) und **Einband des Satanisten** (schwarz, umgedrehtes
  rotes Kreuz, rote Ecken) – im Stil der Anhänger. Vorschau: `docs/tp1b_codex_einbaende.png`.
- **Rechtsklick mit dem Einband:** dein Codex trägt ihn ab jetzt (auch nach Tod, Rückgabe oder Ablage). Ein neuer
  Einband ersetzt den alten.
- Zu haben: **Stufe 5** beim jeweiligen Anhänger (40 Smaragde) und in der Truhe des **gegnerischen Mini-Bosses**:
  **Behemoth → Einband des Kreuzritters**, **Michael → Einband des Satanisten**.

## Testbefehle

Neu: `/fr anhaenger einbaende` (beide Einbände ins Inventar). Den gekauften Codex gibt `/fr anhaenger codex`,
einen Codex direkt weiterhin `/fr codex give <spieler>`.

## Neue Werte (balance.yml, Abschnitt `anhaenger`)

`stand-light` 12 · `skin-chest-chance` 1.0 · `trades.page_2..page_5.emeralds/max-uses/xp` · `trades.page_5.chance` 0.3 ·
`trades.skin.emeralds/max-uses/xp`.

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.76.0) bitte selbst löschen. Neue Welt empfohlen.

---

*Für Claude:* Codex: `CodexManager.onJoinLater` gibt nichts mehr aus; neu `hasCodex`, `giveFirst`, `bookFor`,
`returnHome`, `ownerName`, `applySkin`; `CodexStore.Entry.skin`; `CodexBook.create(..., skin)` und `CodexBook.model(skin)`;
Rezept über `CodexRecipe.unregister()` abgemeldet. Seiten: `Followers.pagePool`, `rerollPages` (Reihenfolge der
Angebote = Reihenfolge in `follower_trades`). Ablage: `BookStands.Stand.owner` (7. Feld im Chunk-PDC, „-“ = leer),
`useStand`, `setOwner`, `light`, `lookTick`; `onInteract` jetzt LOWEST (vor dem Öffnen des Codex). Einbände:
`follower/CodexSkins`, Texturen `tools/gen_codex_skins.py` (in `gen_pack.py` eingehängt, ebenso `gen_anhaenger_pack.py`).
