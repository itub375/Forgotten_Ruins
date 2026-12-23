package de.patrick.forgottenruins.site;

/**
 * 0.41 (NE8): Gelaende an der Waagrechten gespiegelt (wie {@link MirrorCanvas}). Damit findet die Platzsuche des Nethers
 * ({@link NetherPlanner.Search}) ohne eigene Regeln Hoehlendecken statt Hoehlenboeden: Ein „Boden“ ist dann ein
 * Felsblock mit Luft darunter, „Aushoehlen“ ist Fels, der unter der Decke im Weg haengt, und „Auffuellen“ sind Luecken
 * im Fels ueber der Decke, in den die Keller kommen.
 */
final class MirrorTerrain implements NetherTerrain {

    private final NetherTerrain t;

    MirrorTerrain(NetherTerrain t) {
        this.t = t;
    }

    @Override
    public Column column(int x, int z) {
        Column c = this.t.column(x, z);
        if (c == null) return null;
        int n = c.solid().length;
        boolean[] solid = new boolean[n], lava = new boolean[n];
        for (int i = 0; i < n; i++) {
            solid[i] = c.solid()[n - 1 - i];
            lava[i] = i < c.lava().length && n - 1 - i < c.lava().length && c.lava()[n - 1 - i];
        }
        return new Column(MirrorCanvas.y(c.minY() + n - 1), solid, lava);
    }

    @Override
    public String describe() {
        return this.t.describe() + " (gespiegelt)";
    }
}
