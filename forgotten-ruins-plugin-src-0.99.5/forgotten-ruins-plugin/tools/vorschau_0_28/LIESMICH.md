# Vorschau Himmelstor (0.28)

`harness_src/` enthält eine kleine Nachbildung der Bukkit-Klassen (Welt, Block, Material …), mit der der echte
`GateBuilder` ohne Server laufen kann. Vorher `GateBuilder.java` aus `src/main/java/.../gate/` nach
`harness_src/de/patrick/forgottenruins/gate/` kopieren, dann:

    javac -d out $(find harness_src -name "*.java")
    java -cp out de.patrick.forgottenruins.gate.Harness insel.txt
    python render.py insel.txt ../vorschau_0_12 .
