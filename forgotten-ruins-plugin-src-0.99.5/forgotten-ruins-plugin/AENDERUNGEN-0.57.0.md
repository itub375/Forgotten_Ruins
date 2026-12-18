# Forgotten Ruins 0.57.0 – Operation „SATANs Hell“, Paket 1J: Teufelsstatuen

Stand 23.11.2026 · baut auf 0.56.0 auf · gegen Paper 26.3 (Build 193) übersetzt, **im Spiel noch nicht getestet**.
Neue Welt wie immer. Das Ressourcenpaket hat nur neue Texte bekommen (Spieler laden es einmal neu).

## SH27 · Portale gesperrt

Wer von einer Statue gejagt wird, kommt durch **kein Netherportal**. Das gilt für Engel und Teufel, auch wenn die
jagende Statue gerade in einem entladenen Chunk steht. Das Portal bleibt einfach still, in der Aktionsleiste steht
„Der Teufel lässt dich nicht entkommen“ (bzw. Engel/beide), dazu das Flüstern im Rücken (höchstens alle 5 Sekunden).
Endportale, Himmelstor und Höllenschlund sind nicht betroffen.

Schalter: `statues.hunted-portal-block` (balance.yml).

## SH28 · Loot-Klau

Tötet eine **Teufelsstatue** einen Spieler, liegt seine Beute nicht am Todesort, sondern in einer **großen Truhe
„Beute des Teufels“ neben dem Sockel** der Statue (Altar, Kirche, Festung; Statuen ohne Ort: neben ihrem Platz).

- Der **Codex** bleibt wie immer beim Spieler. Die **XP** fällt normal am Todesort.
- Der Spieler bekommt im Chat, wo die Truhe steht (x y z).
- Die Truhe steht auf festem Boden im Umkreis von 4 Blöcken um den Sockel, möglichst nah und auf seiner Höhe, mit der
  Vorderseite zum Sockel, nicht neben Lava. Bei kopfüber hängenden Sockeln (Nether-Kirche) steht sie auf dem Boden
  des Raums darunter (Suche 8 Blöcke nach oben und unten).
- Stirbt man noch einmal an derselben Statue, kommt die Beute zuerst in die vorhandene Truhe, wenn dort Platz ist.
- Findet sich kein Platz, fällt die Beute wie gewohnt. Mit `keepInventory` passiert nichts.

Werte: `statues.devil.loot-theft.enabled`, `.search-radius`.

## SH29 · Echter Teufel

Jeder Spieler hat einen eigenen Zähler für besiegte (mittlere) Teufelsstatuen; er wird im Spieler gespeichert.
Nach **jeder 5. Statue** (5., 10., 15. …) erscheint **2 Sekunden später hinter dem Spieler** ein Diener-Teufel der
**zuletzt besiegten Figur** (Glut und Rauch, Flüstern, Wither-Laut) und greift ihn an. Ist hinter ihm kein Platz,
erscheint er seitlich oder näher.

Werte: `statues.devil.real-devil.every` (0 = aus), `.delay-seconds`, `.distance`.

## Testbefehle

- `/fr teufel` – Zähler ansehen
- `/fr teufel zaehler <n>` – Zähler setzen (z. B. 4, dann eine Teufelsstatue besiegen)
- `/fr teufel echt [figur]` – echten Teufel sofort hinter sich erscheinen lassen

## Technik

- `statue/DevilStatues` (neu): SH28 (`PlayerDeathEvent`, HIGHEST, nach Codex) und SH29 (Zähler im PDC
  `forgotten_ruins:devil_statues_killed`, `ServantManager.spawn`). Beutetruhen tragen `forgotten_ruins:devil_loot`.
- `StatueManager`: `huntersOf(Player)`, `onPortal` (SH27), `statueOf(Entity)`, `setKillListener`.
- `balance.yml` Stand 15 (`statues.hunted-portal-block`, `statues.devil`); ältere Dateien werden ergänzt.
- Neue Texte in `tools/static/.../lang` (de/en).
- `tools/bauen/compile.sh` zeigt jetzt auf `/mnt/user-data/uploads/MC-test/libraries`.

## Bitte prüfen

1. Teufelsstatue (Nether-Altar oder -Kirche) wecken, dann ins Netherportal: kommt man nicht durch?
2. Sich von einer Teufelsstatue töten lassen: steht die große Truhe gut am Sockel, ist alles drin, fehlt der Codex
   darin (er ist nach dem Wiederbeleben wieder da)? Auch an einer kopfüber hängenden Kirche.
3. `/fr teufel zaehler 4`, dann eine Teufelsstatue besiegen: erscheint der echte Teufel hinter dir, und ist es die
   Figur der besiegten Statue?
