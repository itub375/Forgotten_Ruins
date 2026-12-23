# Forgotten Ruins 0.13.0 – Änderungen

Paper 26.3 · Stand 22.10.2026 · baut auf **0.12.0-g** auf
Umgesetzt aus der Roadmap: **Paket D** (M6) und **Paket E** (H1–H8).
Vorschau: `docs/dimensionen_0_13_vorschau.png`, `docs/kathedralentore_vorschau.png`

## Beim Update beachten

- **Himmel und Hölle entstehen neu.** Die Form der Welten ändert sich (600 × 600, größere Insel, Weg). Deshalb legt das Plugin beim ersten Start zwei neue Welten an: `forgotten_ruins_heaven2` und `forgotten_ruins_hell2`. Kathedralen, Gärten und Rückkehrportale werden dort neu gebaut (Konsole: „Kathedrale in … fertig“, dauert etwa eine Minute).
- **Was bleibt:** Besiegte Bosse bleiben besiegt (ihre Kathedralentore sind offen), Tore in der Oberwelt mit ihren Statuen und „offen“ bleiben, Belohnungen bleiben.
- **Was verloren geht:** alles, was in den alten Dimensionen gebaut oder liegen gelassen wurde, auch eine noch nicht geleerte Belohnungstruhe. Am besten vor dem Update alle Spieler aus Himmel und Hölle holen: Wer in einer alten Dimension ausgeloggt hat, landet beim nächsten Login nicht dort, sondern (je nach Server) am Weltspawn.
- Die alten Welten werden nicht mehr geladen. Ihre Daten liegen weiter im Spielstand und können gelöscht werden.
- Wer die alten Welten behalten will: vor dem Start in der `config.yml` `world-name` auf den alten Namen setzen. Das Umstellen passiert nur, wo noch der alte Standardname steht (`config-version` 14).
- Neuer Abschnitt `dimensions` in der `balance.yml` (fehlt er in einer bestehenden Datei, gelten die Standardwerte).
- Das **Ressourcenpaket ist unverändert**, Spieler laden nichts neu.

## Paket D – Statuen-KI

### M6 · Engel im Tageslicht

- Ein Engel unter Zerfall, der **im Tageslicht** getroffen wird, weicht **1,5 s** rückwärts zurück (den Angreifer im Blick) und teleportiert sich dann **16–28 Blöcke** vom Angreifer weg, an eine Stelle, die gerade niemand sieht. Gibt es keine, irgendwohin in diesem Abstand.
- Danach **4 s** Pause. Trifft man ihn in dieser Zeit erneut, gilt wieder M5 (Sprung im 7-Block-Umkreis nach 2 Herzen).
- Nachts, im Dunkeln und bei Teufeln bleibt alles wie in 0.12.
- Werte: `statues.medium.daylight-flee` (enabled, retreat-seconds, speed, min-distance, max-distance, cooldown-seconds).

## Paket E – Himmel & Hölle

| ID | Änderung |
|---|---|
| H1 | Beide Dimensionen **600 × 600** (vorher 320 bzw. 300). Höllenmauern sitzen wieder an der Weltgrenze |
| H2 | Himmelsinsel mit **Radius 270** statt 135. Ankunft bei z = 230 (Himmel) bzw. 250 (Hölle), dahinter noch Platz bis zur Kante |
| H3 | **Weg** von der Ankunft zur Kathedrale: 5 breit, im weichen S-Bogen, mit Laternen alle 14 Blöcke (abwechselnd links und rechts). Das Gelände ist am Weg flach. Keine Teiche, Bäume, Lavarinnen oder Basaltsäulen am Weg |
| H4 | Kathedralen bleiben gleich groß |
| H5 | **Kathedralentore:** Gitter in allen Eingängen (die beiden Türen des Hauptportals, die beiden Turmportale, die beiden Querhausportale). Himmel weißes Glas, Hölle Eisengitter, wie beim Lettner |
| H6 | Die Tore öffnen sich, wenn **5 Diener** draußen besiegt sind, **gemeinsam für alle Spieler**. Jeder Sieg zeigt „Engel besiegt: 3 / 5“, beim fünften ein Titel und die Gitter heben sich Reihe für Reihe |
| H7 | **Diener draußen:** Sie erscheinen 18–34 Blöcke von Spielern entfernt (nicht in der Kathedrale, nicht am Rückkehrportal, nicht in Wasser oder Lava). Höchstens 6 je Dimension und 3 im Umkreis eines Spielers. Weiter als 80 Blöcke von allen Spielern verschwinden sie |
| H8 | Himmel: **Schafe** (meist weiß, auch rosa, hellgrau, hellblau) und **Bienen**. Hölle: **Skelette** und **Witherskelette**. Obergrenzen je Dimension: 12 Schafe, 6 Bienen, 6 Skelette, 4 Witherskelette |

### Regeln der Kathedralentore

- **Zu**, solange der Boss nicht besiegt ist. **Nach dem Sieg für immer offen.**
- **Niederlage** (das Portal in der Oberwelt erlischt): Die Tore schließen sich wieder, die Zählung beginnt bei 0.
- Bei geschlossenen Toren wird, wer im Inneren steht (Überleben/Abenteuer), vor das Hauptportal gesetzt. So kommt niemand über Fenster oder Enderperlen hinein. Ausgenommen: Testmodus (`/fr god`) und ein laufender Kampf.
- Kreativ- und Zuschauermodus werden nie hinausgesetzt.
- Werte: `dimensions.cathedral-doors` (enabled, kills-needed), `dimensions.wild-servants`, `dimensions.creatures` in der `balance.yml`.

## Neue Befehle

| Befehl | Wirkung |
|---|---|
| `/fr cathedral <heaven\|hell> doors` | Zustand der Tore und Zählung |
| `/fr cathedral <heaven\|hell> doors open\|close` | Tore öffnen bzw. schließen (schließen setzt die Zählung auf 0) |
| `/fr cathedral <heaven\|hell> kills <n>` | Zählung setzen (ab 5 öffnen sich die Tore) |
| `/fr dim info` | zeigt jetzt auch Tore, Diener draußen und Tiere bzw. Monster |

## Nicht im Spiel getestet

Kompiliert gegen die Paper-API-Quellen. Geprüft ohne Server: Gelände beider Welten (Weg ohne Höhensprünge, ohne Teiche, Lava und Säulen), Kathedralentore (Flutfüllung: mit den Gittern ist das Innere bis über Kopfhöhe dicht). Im Spiel bitte prüfen:

1. Erster Start: Konsole meldet neue Welten und „Kathedrale … fertig: … Torzellen, Tore zu“.
2. Weg und Laternen von der Ankunft bis zum Garten.
3. Diener draußen erscheinen, 5 besiegen, Tore öffnen sich.
4. Bosskampf verlieren: Tore gehen zu, Zählung 0.
5. Engel mit Trank des Zerfalls am Tag schlagen: weicht zurück, verschwindet.
