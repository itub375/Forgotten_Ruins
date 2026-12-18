# Forgotten Ruins 0.48.2 – Kloster-Bäume, zweiter Anlauf

## Bäume auf dem Klostergelände

Das Log aus dem Test von 0.48.1 zeigte, woran es lag (z. B. „519 kein Gras, 88 zu nah an Bauten, 170 Weg/Pflaster“):
Der Boden der Klosterwiese ist bunt gemischt (Gras, Kies, Grobe Erde, Bruchstein …). Die Prüfung verlangte rund um den
Stamm 13 Erdblöcke am Stück – das gab es fast nirgends.

- Unter dem **Stamm** reicht jetzt ein Erdblock (Gras, Erde, Grobe Erde, Podsol, Moos, Wurzelerde …). Kies und Pflaster
  ringsum stören nicht mehr.
- Abstand zu Mauern und Dächern **2 Blöcke** statt 3 (`monastery.trees.clearance: 2`), bis 8 Blöcke hoch.
- Mehr Versuche (900).
- Das Log nennt jetzt auch die häufigsten Hindernisse, z. B. `häufigste Hindernisse: gravel 120, calcite 40 …`.
  Kommen wieder 0 Bäume heraus, bitte diese Zeile schicken.
- Am bestehenden Kloster ohne neue Welt: `/fr site decor`.

## Obstgarten

Keine Änderung. Im Test standen drei Kirchen mit Friedhof (Varianten 0, 0, 2); bei 50 % ist das Pech (1 zu 8).
Zum gezielten Ansehen: `/fr graveyard 5`, oder zum Testen `sites.church.orchard-chance: 1.0` in der `balance.yml`
(gilt für Kirchen, die danach neu geplant werden, also neue Welt).

## Einspielen

Nur das Plugin. Die JAR heißt ab jetzt immer **`ForgottenRuins.jar`** (wird bei jeder Version ersetzt). Einmalig die
alte `forgotten_ruins-0.48.1.jar` aus `plugins` löschen.
