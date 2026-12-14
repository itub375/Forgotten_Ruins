# Forgotten Ruins 0.55.2 – Festung, 3. Fassung (Feedback zum zweiten Test)

Baut auf 0.55.1 auf. Ressourcenpaket gleich, Java unverändert (nur neue Vorlage). **Neue Welt nötig.**

## Umgesetzt (Patricks 15 Punkte vom 22.11.2026)

1. **Wendeltreppen in den runden Türmen aus Stufen:** abwechselnd halbe Stufe und Block, dadurch eine flüssige Rampe
   statt lauter Treppenblöcke.
2. **Leere Turmräume eingerichtet:** jetzt auch die Treppentürme (Süd, Südost) und der Nordostturm oben. An den Wänden
   Fässer, Regale, Waffenständer, Banner und eine Truhe, in der Mitte Tische mit Stühlen und ein Teppich um die Säule,
   dazu Hängelaternen. Treppen und Türen bleiben frei.
3. **Truhen erreichbar:** Keine zwei Truhen mehr nebeneinander, vor jeder Truhe ist Platz, und sie zeigen in den Raum.
4. **Folterkammer frei:** Der Pranger steht jetzt im Raum statt im Durchgang, das Pult ebenfalls.
5. **Gerade Treppen** beginnen über dem Boden und enden bündig im oberen Stock. Das Loch oben ist nur noch so groß wie
   nötig und hat ein Geländer.
6. & 8. **Löcher in den Türmen geschlossen:** Beim Entfernen der inneren Zinnen wurden versehentlich Turmmauern in Höhe
   des Wehrgangs mit entfernt.
7. **Nordostturm oben** (Wehrgang läuft durch) eingerichtet.
9.–12. **Bergfried neu:** größer (22 × 22). Außen ein Treppenhaus mit vier geraden Läufen aus halben Stufen und
   Zwischenböden (Podesten) in den Ecken, mit Stützpfeilern und einem Geländer an der Öffnung oben. Innen ein breiterer
   Schacht (3 statt 2 breit) mit Wendeltreppe aus halben Stufen und Brüstung um die Luke. Oben auf der Plattform stehen
   Feuerschalen, Fässer, Schädel, Banner und das Pult.
13. **Galgen** steht jetzt weit weg von Behemoths Altar am Rand des Hofs (Platz wird automatisch gesucht, mindestens
    26 Blöcke Abstand).
14. **Schwebende Blöcke weg:** kein Vordach über der Schmiede mehr, Kettenpfähle mit Arm, Ketten reichen immer bis zur
    Decke (sonst entfernt), abgebrochene Zellwände ohne lose Teile, Banner nur an Wänden.
15. **Neuer Weg in den Hof:** Unten im Bergfried führt der Schacht nicht mehr direkt in den Hof, sondern ins **Verlies**.
    Der Weg geht durch den Nordflügel, den Nordostturm und den Ostflügel. Der Eingang zum Hof liegt im Südostflügel
    **gegenüber von Behemoth**: gerader Durchgang mit Rahmen und zwei Seelenfeuer-Schalen. Dort schließt beim Kampfbeginn
    das Gitter. Die Treppe vom Ostflügel ins Verlies ist weg, es gibt also keine Abkürzung.

## Geprüft

Die Wegsuche läuft so: Tor → Ebene 1 → Südturm → Ebene 2 → Südostturm → Wehrgang → Bergfried hoch → Schacht hinab →
Verlies → Hof. Ohne Südturm, Südostturm oder Bergfried sind der Hof und das Verlies nicht erreichbar. Alle Blocknamen sind
gegen die Paper-API geprüft, es gibt keine einzeln schwebenden Blöcke außer Spinnweben.

## Einspielen

Alte JAR (0.55.1) in `D:\MC-test\plugins` löschen, 0.55.2 liegt schon dort. Neue Welt, dann `/fr nether tp monastery`.
