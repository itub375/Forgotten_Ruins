# Vorschau Kopfüber-Kirche (0.41)

Wie `vorschau_0_34`, mit dem echten Planer und Baucode, aber für die Kopfüber-Kirche: `NetherPlanner.placeIn` mit
Anteil 1.0, Bau über `MirrorCanvas`. Zusätzlich geprüft: Placement in der echten Welt gleich der Spiegelung, Sockel,
kleine Sockel (darunter Luft für die hängende Statue), Truhen, Glocke, keine Türen/Kerzen/Teppiche/Kies übrig.

Modus (6. Argument): `kopf` (normales Gelände), `decke-kopf` (große Höhle mit Decke um y 88), ohne `kopf` wie 0.34.

    java -cp "hstub:hout:out:libs/*" de.patrick.forgottenruins.site.NetherHarness ../../src/main/resources church CRIMSON 7 k.vol decke-kopf
    python render_kopf.py k.vol k.png "Titel"

Hinweis: Das Kloster läuft in dieser Vorschau nicht mehr durch (seit 0.35 liest es Werte aus `balance.yml`, die
Vorschau hat kein SnakeYAML). Für die Kirche ist das egal.
