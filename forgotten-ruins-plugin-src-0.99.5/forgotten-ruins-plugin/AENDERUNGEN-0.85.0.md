# Forgotten Ruins 0.85.0 – Höllenportal: animierter Lavastrudel

Stand 09.12.2026 · baut auf 0.84.2 auf · **Ressourcenpaket geändert** (neue Texturen und Modelle unter `portal/`) ·
`balance.yml` unverändert.

## 1. Der offene Schlund am Höllentor

Bisher sah der geöffnete Schlund wie ein bloßes Loch aus. Jetzt liegt **4 Blöcke unter dem Platz** eine runde,
leuchtende Portalfläche (Ø gut 15 Blöcke) mit einem **sich drehenden Lavastrudel**:

- drei Spiralarme aus glühender Lava, die sich langsam nach innen drehen und in einen hellgelben Kern münden
- dunkle Krustenschollen treiben mit, am Rand ein glühender Saum, der in der Trichterwand verschwindet
- nahtlose Schleife von knapp 5 Sekunden, weich überblendet, im Dunkeln voll leuchtend
- Die Fläche liegt genau auf der Höhe, ab der der Sprung in die Hölle auslöst. Wer hineinspringt, taucht also in den
  Strudel ein.
- Sie erscheint, sobald der Deckel eingebrochen ist, und verschwindet, wenn sich das Tor wieder schließt.
  Rauch, Flammen und Lavafunken steigen wie bisher aus dem Schlund.

## 2. Rückkehrportal in der Hölle

Der Rundbogen des Rückkehrportals war innen schwarz mit Magmarand. Er zeigt jetzt **denselben Strudel**, genau in der Form
der Öffnung, mit glühendem Rand.

## Vorschau

`docs/hoellenportal_schlund.gif` und `docs/hoellenportal_bogen.gif` (dreifach vergrößert).

## Testen (im Nether)

- `/fr gate build hell`, dann `/fr gate open hell` (bricht sofort ein) oder alle 7 Statuen aufstellen.
- `/fr gate tp hell`, in den Schlund schauen und hineinspringen. In der Hölle das Rückkehrportal ansehen.
- `/fr gate reset hell`: Deckel zu, der Strudel verschwindet.

Falls der Strudel im Rückkehrportal auf dem Kopf steht (Stufe des Bogens unten), kurz Bescheid geben, das ist eine
Zeile.

## Einspielen

`FR-einspielen.bat` starten (beendet den Server, tauscht die JAR, leert die Plugin-Daten bis aufs Ressourcenpaket,
archiviert die Welt als world_N und startet neu). Das Ressourcenpaket kommt aus der JAR; beim Betreten fragt Minecraft
nach dem neuen Paket.

---

*Für Claude:* `PortalSurface` Hölle: statt Block-Displays ein `ItemDisplay` mit Item-Modell
`forgotten_ruins:portal/hoellenbogen` (9 × 9, aufgestellt per `rotateY(toward)·rotateX(90°)`, rechte Drehung `rotateY(π)`
gegen die interne 180°-Drehung von Item-Displays) bzw. `portal/hoellenschlund` über `PortalSurface.pit(w, gx, y, cz)`
(waagrecht, Radius `PIT_SWIRL_R` 7,7). `GateManager.tickPit()` hält die Schlundfläche in `surfaces[HELL]` bei `d.y - 4`,
entfernt sie bei geschlossenem Tor (`close()` entfernt sie ohnehin). Texturen + Modelle erzeugt
`tools/gen_hoellenportal.py` (48 Bilder, frametime 2, interpolate). `resourcepack/` fehlt wie bisher in der Quell-Zip:
aus der JAR entpacken (`forgotten_ruins_resourcepack.zip`), dann das Skript laufen lassen.
