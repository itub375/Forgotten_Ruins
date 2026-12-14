# Forgotten Ruins 0.48.5 – Orte im Codex mit Hintergrund

Nach Patricks Rückmeldung (Kloster passt):

- **Altar** steht mitten im **Wald**: rund 60 Bäume (Eiche, Fichte, Birke) rundherum, eine kleine Lichtung um den Altar,
  der Blick von vorn bleibt frei.
- **Kirche** steht auf einer **Wiese**: Horizontlinie, Grasstriche, ein paar Bäume in der Ferne.
- **Friedhof** auf einer **Wiese mit kleinen Häusern** dahinter (Fachwerk, Satteldach, Schornstein) und ein paar Bäumen.
- Alle drei jetzt mit Rahmen wie das Kloster.
- **Der Ort selbst bleibt hervorgehoben:** Bauwerk und Statuen sind kräftig schraffiert mit starkem Umriss; der
  Hintergrund ist hell, schlicht und durch einen freien Rand vom Ort getrennt. Den Boden zeichnet das Bild nur mit
  Federstrichen (Horizont, Gras), nicht als Fläche.

Technik: `strukturen.background()` (Bäume, Häuser als Requisiten), `ground_strokes()`; Ansichten in `VIEWS`
(`bg="wald" | "wiese" | "dorf"`). Vorschau `docs/codex_orte_tinte.png`.

## Einspielen

Nur das Ressourcenpaket (steckt in der JAR). Ältere JARs aus `plugins` löschen. Ansehen: `/fr codex bilder tinte`.
