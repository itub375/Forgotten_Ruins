# Forgotten Ruins 0.68.2 – Satans Tod: Glutrisse am Körper, auf allen vieren, nicht mehr starr

Stand 04.12.2026 · baut auf 0.68.1 auf · **Ressourcenpaket unverändert**. Auf dem Testserver durchgelaufen (keine Fehler,
keine eingeschlossene Stelle). Keine neue Welt nötig gegenüber 0.68.1.

## Ablauf jetzt (etwa 17,5 s)

- **Ab dem ersten Moment: Glutrisse am Körper.** Sie beginnen an der Brust und erfassen Teil für Teil den ganzen Körper
  (Arme, Becken, Beine, Flügel bis in die Fingerknochen, Hörner), jedes Teil glüht beim Erfassen auf und sprüht Funken;
  bis zum Aufbäumen ist er ganz durchzogen.
- 0 s: taumelt, die Keule rutscht heraus.
- 1,5 s: sinkt aufs **Knie**, keucht dort (hebt den Kopf, sinkt zurück).
- 6 s: kippt nach vorn **auf alle viere**, die Hände schlagen auf (Beben), unter ihm quillt Lava hervor (Lavaspuren am
  Boden). Er keucht auf allen vieren (Kopf hoch, Maul auf, wieder runter).
- 9,2 s: **die Augen leuchten** rot auf.
- 10,2 s: **bäumt sich nochmal auf** und **brüllt**, dabei zuckt er (wechselt ständig zwischen zwei Haltungen).
- 15 s: Explosion, die Keule rammt sich in die Lava des Kraters.

**Nicht mehr starr:** Er wechselt in jeder Phase zwischen zwei Haltungen (keuchen/zucken), schwankt beim Atmen leicht vor
und zurück und zittert ab dem Aufleuchten der Augen immer stärker.

Neue Haltungen: `tod_knie2`, `tod_vier`, `tod_vier2`, `tod_aufbaeumen2` (ansehen mit `/fr satan figur`).

## Einspielen

Neue JAR liegt in `D:\MC-test\plugins`. Die alte JAR (0.68.1) bitte selbst löschen.

*Für Claude:* `SatanDeath.cracks()` – Reihenfolge `planCracks` (Abstand zum Teil `body` + Zufall), je Teil
`MichaelFigure.partFinish(idx, HELL, leuchtend)`; Kopf bekommt bei `T_EYES` die Fassung HEAVEN (Augen). `breathe()`
wechselt Haltungen. Zeiten `T_*` oben in `SatanDeath`.
