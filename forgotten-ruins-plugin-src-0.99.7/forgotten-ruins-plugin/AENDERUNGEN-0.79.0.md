# Forgotten Ruins 0.79.0 – Satan: Wellen-Fix, Verletzungs-Animationen, Schläge vorn herum, aggressivere Phasen

Stand 07.12.2026 · baut auf 0.78.0 auf · **Ressourcenpaket unverändert** (nur neue Haltungen in `statues.json`).

## 1. Wieder 6 Wellen? – behoben

Ursache: Die `balance.yml` auf dem Server stammte noch aus einer älteren Version und hatte die alten 6 Wellengrößen.
Die Datei wird jetzt beim Start automatisch angehoben (Stand 20): stehen dort noch die alten Werte
`[4, 5, 6, 7, 8, 10]`, werden sie zu `[8, 12, 16, 20]`. Selbst geänderte Werte bleiben.

## 2.–5. Animationen beim Phasenwechsel (unverwundbar vom Abbrechen bis zum Verlassen der Lava)

- **Horn (Ende Phase 1):** Das Horn bricht ab und fällt. Satan brüllt mit dem Kopf im Nacken und geht auf **ein Knie**
  (der Boden bebt). Mit der linken Hand fasst er an den **Hornstumpf** und keucht. Dann steht er auf und geht in die Lava.
  Dauer etwa 4,5 s.
- **Arm (Ende Phase 2):** Der linke Arm reißt ab. Satan **lässt die Keule fallen** und **presst die rechte Hand auf die
  Schulter**, krümmt sich und brüllt. Dann **hebt er die Keule wieder auf** und geht in die Lava. Dauer etwa 4,5 s.

## 6.–7. Schläge nicht mehr durch den Körper

- **Seitenschlag:** Er hebt den Arm zuerst **vor den Körper**. Ausgeholt wird mit **gebeugtem Arm vor der Brust**, die
  Faust vor der linken Schulter und die Keule nach links außen. Dann schwingt er im Halbkreis nach rechts.
- **Schlag von oben:** Er schwingt die Keule **vorn herum nach oben**, dann über den Kopf nach hinten und schlägt zu.
- Vorschaubilder: `docs/satan_079_schlaege.png`, `docs/satan_079_verletzt.png`.

## 8. Je Phase aggressiver, neue Angriffe sichtbar

- **Schaden:** Phase 1 ×1,0, Phase 2 ×1,2, Phase 3 ×1,4.
- **Tempo:** ×1,0 / ×1,15 / ×1,3. Er läuft schneller und hat kürzere Pausen und Abklingzeiten.
- **Phase 2 und 3 zeigen gleich, was neu ist:**
  - Der erste Angriff nach dem Wechsel ist der **Feuerstrahl** bzw. der **Drop**.
  - Danach werden die neuen Angriffe der Phase doppelt so oft gewählt.
- **Feuerstrahl** ab 2 Blöcken Abstand, **Ransaugen** ab 3,5. Vorher kamen sie nur, wenn man weiter weg stand, und wer
  an ihm klebte, sah nur Schläge.
- Einstellbar unter `bosses.satan.phases`: `damage`, `speed`, `new-attack-boost`.

## Testen

`/fr test endkampf`, dann `/fr boss phase 2` (Horn-Animation) bzw. in Phase 2 `/fr boss phase 3` (Arm-Animation).
Haltungen ansehen: `/fr satan figur`.

## Einspielen

Die neue JAR liegt in `D:\MC-test\plugins`. Die alten JARs (0.77.1/0.78.0) bitte selbst löschen.

---

*Für Claude:* neue Haltungen 38–45 (`oben_vorn`, `seite_vorn`, `horn_bruellen`, `horn_knie(2)`, `arm_halten(2)`,
`keule_heben`), Haltung 15 `seite_ausholen` neu (`gen_pack.satan_living`, `tools/satan_posen_update.py --ab=15`).
`SatanGiant`: Pseudo-Angriff `WECHSEL` → `tickTransition` → `start(HEAL)`. Außerdem `phaseFactor`, `applySpeed`,
`signature`. `BalanceFile` Stand 20. Für die Vorschau `resourcepack/` aus der JAR entpacken.
