# Forgotten Ruins 0.32.2 – Nether-Kirchen sichtbar

Stand 28.10.2026 · baut auf 0.32.1 auf. **Ressourcenpaket unverändert** (0.27.0). **Neue Welt nötig.**

## Problem
Die erste gefundene Nether-Kirche steckte fast ganz im Fels: Mit dem Aushöhlen (0.32.0) passte sie zwar hin, aber das Gewölbe um sie herum war eine geschlossene Blase ohne Verbindung zu einer offenen Höhle. Spieler sehen sie nicht und kommen nicht hin.

## Neu: Mindestsichtbarkeit
1. **Offene Höhle in der Nähe ist Pflicht.** Das Plugin sammelt alle passenden Stellen, sortiert sie nach Wertung und nimmt die beste, von der aus man eine offene Höhle erreicht: Vom Rand der Kirche in 8 Richtungen auf Bodenhöhe nach außen muss innerhalb von **24 Blöcken** eine Stelle kommen, an der 3, 7 und 12 Blöcke über dem Boden Luft ist (drei Schritte am Stück, also eine echte Höhle, kein Spalt).
2. **Gang zur Höhle.** In die nächste dieser Richtungen höhlt das Plugin einen Gang vom Gewölbe bis in die Höhle aus: **11 Blöcke breit, in der Mitte 9 hoch, gewölbt**, der Boden auf Höhe des Kirchenbodens, begehbar. Von der Höhle aus sieht man durch den Gang auf die Kirche. Lava am Rand erstarrt zu Schwarzstein (wie beim Gewölbe).
3. Reihenfolge wie bisher: zuerst Stellen mit genug Luft, erst wenn keine davon sichtbar ist, Stellen zum Aushöhlen.
4. Stellen ganz im Fels werden verworfen. Im Log und bei `/fr nether locate` heißt das: „ganz im Fels (keine offene Höhle in 24 Blöcken)“. Bei gebauten Kirchen steht in der Meldung „offene Höhle nach N Blöcken“.

Gilt für die Nether-Kirche (und spätere hohe Nether-Orte wie das Kloster). Der Altar bleibt wie in 0.30, er braucht ohnehin nur wenig Platz.

## Geprüft
- Gegen die Paper-API 26.3 (Build 227) mit Java 25 übersetzt: keine Fehler.
- **Nicht im Spiel getestet.**

## Bitte prüfen
1. Neue Welt, Nether: Sieht man die Kirchen aus einer offenen Höhle? Führt ein breiter Gang hin, ohne Lava, die hineinläuft?
2. Wie oft taucht „ganz im Fels“ in `/fr nether plan` auf? Entstehen noch genug Kirchen?
