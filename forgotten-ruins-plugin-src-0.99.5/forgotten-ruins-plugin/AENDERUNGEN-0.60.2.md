# Forgotten Ruins 0.60.2 – Chor klingt wie ein Chor

Stand 02.12.2026 · baut auf 0.60.1 auf · Kompiliert gegen Paper 26.3, **im Spiel noch nicht getestet**.
Nur Code und `balance.yml` geändert, Ressourcenpaket und Kathedrale unverändert. Neue Welt nicht nötig, schadet aber nicht.

## Deine Punkte

1. **In der ganzen Kathedrale hörbar, leiser mit dem Abstand, nicht zu laut direkt daneben.**
   Bisher kam der Chor als normaler Weltklang mit hoher Lautstärke. Minecraft macht einen Klang damit nur weiter hörbar,
   in der Nähe aber nicht leiser, sodass er direkt neben der Empore immer voll laut war. Jetzt wird der Klang für
   **jeden Spieler einzeln** abgespielt:
   - Er kommt aus Richtung der Empore.
   - Die Lautstärke richtet sich nach dem Abstand: direkt daneben höchstens 0,6, ganz hinten in der Kathedrale noch
     0,15, ab 110 Blöcken nichts mehr. Auf den ersten Metern wird es schnell leiser, danach gleichmäßig.
2. **Klang wie ein Chor statt wie einer.** Statt eines einzelnen Tons spielt der Chor jetzt einen **Akkord aus bis zu
   vier Stimmen**:
   - **Melodie:** Trompete.
   - **Oberstimme:** Flöte, eine Oktave höher.
   - **Harmonie:** Trompete, beim Heil-Lied eine große Terz darunter, beim Schadens-Lied eine kleine Terz darunter
     (klingt düsterer).
   - **Bass:** bei jedem zweiten Ton, Bass beim Heil-Lied, Didgeridoo beim Schadens-Lied.

   Die Sänger werden von links nach rechts auf die Stimmen verteilt, und jede Stimme kommt aus ihrem Teil der Empore.
   So klingt es breit statt aus einem Punkt. Die Stimmen setzen bis zu einen Tick versetzt ein, wie bei echten Sängern.
   Je mehr Engel singen, desto mehr Stimmen: ab 3 Sängern 2 Stimmen, ab 6 drei, ab 9 alle vier.

## Einstellen (balance.yml, `bosses.ophaniel.posts.choir-songs`)

- `hear-range` (110), `near-volume` (0.6), `far-volume` (0.15).
- `voices` (4, auf 1 gestellt klingt es wieder wie bisher).
- `spread-ticks` (1, auf 0 gestellt setzen alle Stimmen genau gleichzeitig ein).
- Der alte Wert `volume` entfällt.

## Testen

1. `/fr test boss`, `/fr boss phase 3` (16 Sänger), warten, bis der Chor singt.
2. Direkt an der Empore, in der Vierung und ganz vorn an der Apsis hören: überall hörbar, nach vorn leiser, an der
   Empore nicht zu laut?
3. Klingt es jetzt nach mehreren Stimmen? Falls die Flöte oder die Harmonie stört, melde dich, dann tausche ich das
   Instrument.

## Technik

`servant/Choir`: `chord()` (Stimmen), `partCenter()` (Herkunft je Stimme), `hear()` (Klang je Spieler, Quelle 5 Blöcke
vor dem Spieler in Richtung der Stimme, Lautstärke nach Abstand), `later()`/`tickPending()` (versetzte Einsätze).
