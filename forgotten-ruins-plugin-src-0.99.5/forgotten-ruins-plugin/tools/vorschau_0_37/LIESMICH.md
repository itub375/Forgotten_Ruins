# Vorschau Höllentor (0.37)

Läuft den **echten** Bau-Code (`GateBuilder`, `HellIsland`) ohne Server, mit der kleinen Bukkit-Nachbildung aus
`harness_src/` (Erweiterung der Nachbildung aus `vorschau_0_28`).

1. `GateBuilder.java` und `HellIsland.java` aus `src/main/java/.../gate/` nach `harness_src/de/patrick/forgottenruins/gate/` kopieren.
2. `javac -d out $(find harness_src -name "*.java")`
3. Nur die Insel: `java -cp out de.patrick.forgottenruins.gate.HellHarness insel.txt frei` (oder `stiel`), dann
   `python render.py insel.txt ../vorschau_0_12 . frei` (Bilder von Süden, Platz, Draufsicht mit Namen, Seite).
4. In einer künstlichen Nether-Höhle mit echter Lagewahl: `java -cp out de.patrick.forgottenruins.gate.HellCaveHarness hoehle.txt <Seed> [klein]`.
   Meldet die gewählte Laufhöhe und prüft: Grundgestein und alles über y 121 bleiben unverändert, keine Lava auf dem
   Platz. Schnitt: `python schnitt.py hoehle.txt ../vorschau_0_12 hoehle.png "Titel" 0`.
