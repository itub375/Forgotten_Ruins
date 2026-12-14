# Forgotten Ruins 0.51.0 – Operation „SATANs Hell“, Paket 1D: Satan, das neue Modell

Paket 1D der Roadmap „Operationen“ (SH11). Kompiliert gegen Paper 26.3 (Build 252), **im Spiel noch nicht getestet**.
Modell und Haltungen wurden vorher als Vorschau abgestimmt (18./19.11.2026).

## SH11 · Satan, Herrscher der Unterwelt

**Gestalt:** Riese, Scheitel 7,5 Blöcke, Hornspitzen gut 9.

- **Unterkörper:** Ziegenbock mit braunem Fell, Bockbeinen und großen gespaltenen Hufen.
- **Oberkörper:** grau, kräftig und lang wie bei einem Zyklopen, mit rotem, umgedrehtem Pentagramm auf der Brust.
- **Kopf:**
  - breiter Schädel mit Wangen, die zum Unterkiefer reichen
  - Oger-Maul mit Unterbiss und großen Hauern
  - drei feuerrote Augen, das dritte auf der Stirn
  - lange Watussi-Hörner
- **Arme und Hände:** goldene Armreife, goldene Schellen mit abgerissenen Ketten an den Handgelenken, Menschenschädel auf den Schultern. Jede Hand hat drei Finger mit zwei Gliedern und einen Daumen, alle beweglich: Faust, locker oder gespreizt.
- **Flügel:** nur schwarze Knochen, zusammengefaltet, die Fingerknochen reichen bis zur Hüfte.
- **Keule:** Flanschkeule aus dunklem Eisen mit acht Klingen, Feuerzier und roten Rissen.

**Keule nur rechts.** Satan hält die Keule immer in der rechten Hand. Auf dem Thron lehnt sie rechts an der Armlehne.

**TNT** ist ein eigenes Teil der Figur und nur beim Wurf zu sehen (greifen bis wurf).

**Technik:** wie Michael und Behemoth als Item-Displays mit Skelett. Die Figur hat 69 Teile, die Textur ist 512 × 512.

### 28 Haltungen

| Gruppe | Haltungen |
|---|---|
| Stehen, Laufen | bereit, schritt_a, schritt_b |
| Thron | sitzen, sitzen_zucken, greifen, anschauen, wurf_ausholen, wurf, aufstehen |
| Sprung in die Arena | absprung, sprung, landung |
| 1 Schlag von oben | oben_ausholen, oben_schlag |
| 2 Seitenschlag | seite_ausholen, seite_mitte, seite_schlag |
| 3 Drop | (absprung,) flug_auf, flug_ab, fallen, hocke |
| 4 Feuerstrahl | feuerstrahl: Ausfallschritt, rechts auf die senkrechte Keule gestützt, links offen und gespreizt |
| 5 Beschwörung | beschwoerung: Keule senkrecht, rechte Hand darauf, linke zum Himmel |
| 6 Ransaugen | saugen: vorgebeugt, rechts auf der senkrechten Keule, linke Hand nach hinten, Maul weit auf |
| 7 Stampfer | stampfer_heben, stampfer: Blick nach unten, linker Arm hängt, die Keule schleift hinten |
| 8 Lava-Heilung | heilen: Keule neben sich abgestellt, beide Hände zum Himmel |

Die Flügel bewegen sich in den Haltungen mit (Zucken auf dem Thron und beim Laufen, Spreizen bei Angriffen und Sprüngen).
**Effekte** wie Beben, Magma-Risse, Feuerstrahl, Lavasäulen, Ansaugen, Leuchten von Augen und Pentagramm sowie die
Lava-Risse beim Heilen kommen mit den Kampfpaketen 1E/1F.

## Thron auf Satans Maß

| Teil | Vorher | Jetzt |
|---|---|---|
| Sitz | 7 breit, 5 tief | 3 breit, 3 tief bis an die Lehne, weiter 2 hoch über dem Podest |
| Armlehnen | 4–5 Blöcke neben der Mitte | je 1 Block direkt neben dem Sitz, Oberkante 4 über dem Podest |

Satan sitzt zurückgelehnt, die gefalteten Flügel liegen zwischen Rücken und Lehne. Rückenlehne, Säulen, Schalen,
Banner und Hörner bleiben wie bisher.

## Der Kampf bis Paket 1E

Der Kampf ist noch der alte. Er benutzt aber schon die neue Figur, und seine Haltungen sind auf neue abgebildet:

| Alte Haltung | Neue Haltung |
|---|---|
| Ausholen / Schlag | oben_ausholen / oben_schlag |
| Werfen | feuerstrahl |
| Ansturm | absprung |
| Betäubt | hocke |
| Brüllen | beschwoerung |

## Testbefehle (ohne Kampf)

| Befehl | Wirkung |
|---|---|
| `/fr satan figur` | Testfigur 7 Blöcke vor dir, schaut dich an |
| `/fr satan thron` | Testfigur sitzt auf dem Thron im Kolosseum (Hinweg: `/fr cathedral hell arena`) |
| `/fr satan pose <name>` | eine Haltung (Tab ergänzt die 28 Namen) |
| `/fr satan posen` | alle Haltungen nacheinander, je 2 s, Name in der Aktionsleiste |
| `/fr satan ablauf <name>` | Bewegungsablauf mit den Überblendzeiten des Kampfes |
| `/fr satan weg` | Testfigur entfernen |

Es gibt immer nur eine Testfigur. Ein neuer `figur`- oder `thron`-Befehl ersetzt die alte.

**Abläufe:**

| Ablauf | Haltungen |
|---|---|
| `zucken` | sitzen, Flügel zucken |
| `wurf` | sitzen → greifen → anschauen → wurf_ausholen → wurf → sitzen (TNT nur dazwischen sichtbar) |
| `aufstehen` | sitzen → aufstehen → absprung → sprung (hebt sich 3 Blöcke) → landung → bereit |
| `laufen` | 8 Schritte auf der Stelle |
| `oben` | Schlag von oben |
| `seite` | Seitenschlag |
| `drop` | absprung, fünf Flügelschläge bis 10 Blöcke hoch, fallen, Hocke, aufrichten |
| `feuerstrahl`, `beschwoerung`, `saugen`, `stampfer`, `heilen` | der jeweilige Angriff |
| `alle` | alle Abläufe hintereinander |

## Neue und geänderte Werte (balance.yml, Stand 10)

| Pfad | Neu | Bedeutung |
|---|---|---|
| `bosses.satan.model-scale` | 1.0 | Größe der Figur (1,0 = Scheitel 7,5 Blöcke) |
| `hitboxes.satan.body-factor` | 2.7 (vorher 1.5) | Trefferbox etwa 7 Blöcke hoch |
| `hitboxes.satan.model.height` | 7.6 (vorher 4.4) | |
| `items.rewards.statue-scale.satan` | 1.0 (vorher 1.35) | Satan-Statue (Belohnung) in Originalgröße, braucht gut 9 Blöcke Platz nach oben |

Eine vorhandene balance.yml wird angepasst, wo noch der alte Standard steht.

## Geprüft (ohne Server)

- Skelett gegen die Haltungsmatrizen in Java nachgerechnet (alle 28 Haltungen, 69 Teile): Abweichung höchstens 0,000003.
- In allen Haltungen erreichen die Hände ihre Ziele (Keulengriff, Armlehne, TNT). Die Hufe stehen auf dem Boden bzw.
  Podest, außer in der Luft (sprung, Flug).
- Alle Teilmodelle liegen innerhalb der Minecraft-Grenzen.

## Einspielen

Plugin und **Ressourcenpaket** haben sich geändert (beides in der JAR). Alte JAR löschen, **neue Welt** (der Thron wird
neu gebaut).

## Testen

1. `/fr satan figur`, dann `/fr satan posen`: Sind alle Haltungen in Ordnung?
2. `/fr satan ablauf alle` oder einzelne Abläufe ansehen: Passen die Übergänge und Zeiten?
3. `/fr dim hell`, `/fr cathedral hell arena`, `/fr satan thron`, `/fr satan ablauf wurf`: Sitzt er richtig auf dem
   neuen Thron (Arme auf den Lehnen, Hufe auf dem Podest, Keule rechts angelehnt)?
4. Optional den alten Kampf starten: Satan erscheint als Riese.
