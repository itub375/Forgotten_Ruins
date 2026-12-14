# Forgotten Ruins 0.77.1 – Anhänger finden

Stand 07.12.2026 · baut auf 0.77.0 auf · Ressourcenpaket unverändert. Keine neue Welt nötig.

## Prüfung (Log vom 07.12., 0.77.0)

Im Log sind 4 neue Dörfer besucht worden (Ebene, Wüste, Savanne, Schnee), aber keins hat einen Engelsstand bekommen.
Fehler stehen keine im Log. Bei **20 % je Dorf** gehen 4 Dörfer ohne Treffer in gut 40 % der Fälle aus – das ist
sehr wahrscheinlich nur Pech. Die Chance gilt **nur für neu erzeugte** Dörfer bzw. Portale.

**Zum Testen** die Chance hochdrehen (gilt dann für alle neu erkundeten Orte):
`/fr set anhaenger.kreuzritter.chance 1` und `/fr set anhaenger.satanist.chance 1` (später wieder 0.2).

## Neue Befehle

| Befehl | Wirkung |
|---|---|
| `/fr anhaenger orte` | Liste der Orte mit Anhängern in deiner Welt, die nächsten zuerst; **anklicken zum Hinporten**. Auch Orte, die ausgewürfelt sind, deren Mitte aber noch nicht geladen war („noch nicht gebaut“) |
| `/fr anhaenger tp [nummer]` | zum nächsten (bzw. n-nächsten) Ort; bei „noch nicht gebaut“ von oben mit langsamem Fallen, der Stand entsteht beim Laden |

Orte, die vor 0.77.1 entstanden sind, stehen nur in der Liste, solange ihr Chunk geladen ist (die Liste gibt es erst ab
jetzt). Neu entstehende Orte werden in der Welt gespeichert.

---

*Für Claude:* Welt-PDC `follower_sites_settled` (`art:x:y:z`), `Followers.sites()`, `FrCommand.followerTp`.
