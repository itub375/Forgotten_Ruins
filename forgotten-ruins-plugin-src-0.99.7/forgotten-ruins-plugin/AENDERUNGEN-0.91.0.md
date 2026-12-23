# Forgotten Ruins 0.91.0 – Keule heißt Keule · Sockel für die Boss-Statuen · Symbole ohne schwarzen Rand

Stand 09.12.2026 · baut auf 0.90.0 auf · **Ressourcenpaket geändert** (Symbole, Sockel-Modelle, Namen) ·
`balance.yml` ergänzt.

## 1. Keule des Satans

Das Item heißt jetzt überall **„Keule des Satans“** (englisch „Club of Satan“): Name im Inventar, Codex-Erfolg,
Meldungen. Die interne Kennung bleibt `sword` (Befehle wie `/fr give reward sword` und die `balance.yml` unverändert).

Hinweis: Der Codex-Text der Seite (`schwert_satan`) spricht noch von „Klau' und Glut“ und dem Feuerschweif. Den Text
schreibst du ja selbst neu.

## 2. Sockel für die Statuen von Ophaniel und Satan

Die aufgestellten Statuen stehen jetzt auf einem eigenen Sockel, in der prachtvollen Bauart wie bei Michael und Behemoth
(Ecksäulen, Zierbänder, Name vorn im Feld), leuchtende Fassung:

- **Ophaniel:** weißer Marmor mit Gold, Name „Ophaniel“, 1,6 Blöcke hoch, gut 2,2 Blöcke breit
- **Satan:** Schwarzstein mit Glutadern und Orange, Name „Satan“, 1,8 Blöcke hoch, gut 2,5 Blöcke breit
- die Statue steht oben drauf (Ringe bzw. Figur entsprechend höher), der Name zeigt in Blickrichtung der Statue
- Schlag sammelt Statue und Sockel zusammen ein; beim Aufstellen braucht es entsprechend mehr Platz nach oben
- Vorschau: `docs/boss_sockel_vorschau.png`

Werte (`balance.yml`, `items.rewards.statue-sockel`): `ophaniel: 1.6`, `satan: 1.8` (Höhe in Blöcken, 0 = kein
Sockel). Der Sockel ist nur ein Modell: Man kann hineinlaufen.

## 3. Symbole ohne schwarzen Rand

Alle Item-Symbole mit schwarzem Umriss sind neu: Statt des schwarzen Rands hat der Randpixel jetzt die Farbe des
Inneren, etwas dunkler. Die Form bleibt gleich (dünne Teile wie Teufelsarme, Hörner und Stiele bleiben sichtbar).
Betroffen: alle 26 Trophäen (Engel und Teufel, auch verwahrlost), Satans Statue, Schädel, Keule, Herz, Codex und beide
Codex-Einbände/Skins, Engelsschwert, Teufelsaxt. Ophaniels goldene Ränder (Auge, Ring, Statue, Schwingen) und die
Glocke sind nicht schwarz und bleiben. Vorher/Nachher: `docs/symbole_ohne_umriss.png`.

## Bitte prüfen

1. Keule im Inventar: Name „Keule des Satans“?
2. `/fr give reward ophaniel_statue` und `satan_statue` aufstellen: Sockel da, Name vorn lesbar und zur Statue
   ausgerichtet, Statue sitzt oben drauf? Haltung wechseln, einsammeln (Sockel weg?).
3. Symbole im Inventar.

---

*Für Claude:* Symbole: `tools/strip_icon_outline.py` läuft als letzter Schritt in `gen_pack.main` (Umrissfarbe =
häufigste fast schwarze Randfarbe, Randpixel in dieser Farbe → Farbe des nächsten Innenpixels × 0,78; nicht
idempotent, nur nach dem Erzeugen laufen lassen). Sockel: `tools/sockel/gen_sockel.py` erzeugt zusätzlich
`sockel/himmel_ophaniel[_lit]` und `sockel/hoelle_satan[_lit]` (Bauart `big`). `BossStatues.ensureSockel()`
(Teil-Index 100, Display bei Fuß + h/2, `rotateY(π)·scale(h)`), Statue um `sockelHeight` angehoben (`ringCenter`,
`satanMatrix` mit `translate`), Höhen in `ophanielHeight`/`satanHeight`. Name: `RewardType`, Sprachdateien,
Codex-Erfolg `schwert_satan.json`.
