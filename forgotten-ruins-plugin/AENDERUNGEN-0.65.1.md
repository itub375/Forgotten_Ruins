# Forgotten Ruins 0.65.1 – Ringe wachsen, Kapellen und Tornischen, stummer Chor

Stand 03.12.2026 · baut auf 0.65.0 auf · kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
**Ressourcenpaket unverändert** gegenüber 0.65.0.

1. **Aufbau zu Phase 3:** Die Ringe kommen **klein** (10 %) aus den vier Richtungen und **wachsen beim Heranfliegen** auf volle Größe. Wert: `bosses.ophaniel.phase3-entrance.ring-start-scale`.
2. **Kampf bricht nicht mehr ab** in den **runden Kapellen im Norden** (Kapellenkranz hinter dem Chorumgang) und **direkt an den Toren**, also in den Tornischen bis 1,5 Blöcke neben dem Innenraum. Wer dort steht, zählt weiter als Teilnehmer: Er hört die Musik, der Kampf läuft weiter und er wird nicht zurückgesetzt. Die Arena selbst (Laufbereich von Ophaniel, Erscheinungsorte, zerstörbare Einrichtung) bleibt unverändert.
3. **Chor stumm:** Die Gabriel-Engel auf der Empore machen **keine Geräusche** mehr. Beim Spielen steigen nur noch **Notensymbole** aus ihren Händen und über ihren Köpfen auf, im Takt des Lieds. Die Wirkung (Heilen bzw. Schaden) bleibt. Mit `bosses.ophaniel.posts.choir-songs.sounds: true` klingt es wieder wie vorher.

*Für Claude:* `CathedralPlan.inChapel` / `CHAPEL_ANGLES`, `CathedralManager.inArenaLoose` (nur für `BossFight.participants`), `Choir.hear` (stumm bei `sounds: false`), `Servant.choirNote` (zwei Noten), `OphanielBoss.tickAssembly` (Skalierung mit `ring-start-scale`).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.65.0) bitte selbst löschen.
