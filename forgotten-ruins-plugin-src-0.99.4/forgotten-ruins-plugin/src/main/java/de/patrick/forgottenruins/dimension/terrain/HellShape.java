package de.patrick.forgottenruins.dimension.terrain;

import de.patrick.forgottenruins.dimension.ColosseumBuilder;

/**
 * Form der Hoelle: ein geschlossener Kessel um (0, 0), am Rand riesige schwarze Mauern (zugleich die Weltgrenze).
 * <ul>
 *   <li>Boden um {@code floorY}, flach unter der Kathedrale ({@link CathedralPlan}, Teil 6.2) und am Ankunftspunkt im Sueden.</li>
 *   <li>Lavastroeme in Rinnen mit Magma am Ufer, Basaltsaeulen, Flecken aus Schwarzstein, Seelenerde und Magma.</li>
 *   <li>Vor den Mauern ein Geroellhang, damit die Mauer nicht wie eine glatte Wand aus dem Boden waechst.</li>
 * </ul>
 * Reine Rechnung ohne Paper.
 */
public final class HellShape {

    public enum Surface { NETHERRACK, BLACKSTONE, SOUL_SOIL, MAGMA, BASALT }

    public final long seed;
    /** Halbe Kantenlaenge: Die Innenseite der Mauer liegt bei |x| bzw. |z| = half - WALL. */
    public final int half;
    public final int floorY;
    public final int wallY;
    public final int arrivalX;
    public final int arrivalZ;
    /** H3: Weg von der Ankunft zur Kathedrale. */
    public final PathPlan path;

    /** Dicke der Randmauer. */
    public static final int WALL = 8;
    /** Breite des Geroellhangs vor der Mauer. */
    public static final int SCREE = 10;
    /** Rastergroesse fuer Basaltsaeulen. */
    private static final int CELL = 22;

    private final Noise2D floor;
    private final Noise2D river;
    private final Noise2D patches;
    private final Noise2D wallTop;
    private final Noise2D scree;

    public HellShape(long seed, int half, int floorY, int wallY) {
        this.seed = seed;
        this.half = half;
        this.floorY = floorY;
        this.wallY = wallY;
        this.arrivalX = 0;
        this.arrivalZ = Math.max(CathedralPlan.GARDEN_R + 30, half - WALL - SCREE - 32);
        this.path = new PathPlan(this.arrivalZ, ColosseumBuilder.SOUTH_END);
        this.floor = new Noise2D(seed, 31);
        this.river = new Noise2D(seed, 32);
        this.patches = new Noise2D(seed, 33);
        this.wallTop = new Noise2D(seed, 34);
        this.scree = new Noise2D(seed, 35);
    }

    /** Abstand zur Aussenkante (0 an der Weltgrenze, negativ ausserhalb). */
    public int edgeDistance(int x, int z) {
        return this.half - Math.max(Math.abs(x), Math.abs(z));
    }

    public boolean isWall(int x, int z) {
        return edgeDistance(x, z) < WALL;
    }

    public double flatness(int x, int z) {
        double da = Math.hypot(x - this.arrivalX, z - this.arrivalZ);
        // 0.50.1: eben nur noch auf dem Baugrund des Kolosseums; die Landschaft reicht bis an die Mauer heran
        double site = Noise2D.falloff(ColosseumBuilder.siteDistance(x, z), 1, 9);
        double side = Noise2D.falloff(ColosseumBuilder.sidePathDistance(x, z), PathPlan.FLAT + 1, PathPlan.BLEND + 1);
        double f = Math.max(Math.max(site, side), Noise2D.falloff(da, 8, 16));
        return Math.max(f, this.path.flatness(x, z));
    }

    /** Oberkante der Mauer (nur gueltig, wenn {@link #isWall}). Zinnen und Pfeiler sind eingerechnet. */
    public int wallTop(int x, int z) {
        int e = edgeDistance(x, z);
        double n = this.wallTop.fbm(x * 0.03, z * 0.03, 3);
        int top = this.wallY + (int) Math.round(10 * n);
        // Pfeiler alle 24 Bloecke entlang der Mauer, etwas hoeher und nach innen gezogen
        int along = Math.abs(x) > Math.abs(z) ? z : x;
        if (Math.floorMod(along, 24) < 4) top += 8;
        // Zinnen auf der Innenkante
        if (e == WALL - 1 && Math.floorMod(along, 4) < 2) top += 2;
        return top;
    }

    /** Hoechster fester Block des Bodens (ohne Saeulen und ohne Mauer). */
    public int ground(int x, int z) {
        double flat = flatness(x, z);
        double h = 3.0 * this.floor.fbm(x * 0.025, z * 0.025, 3);
        int y = this.floorY + (int) Math.round(h * (1.0 - flat));
        int e = edgeDistance(x, z);
        if (e < WALL + SCREE) {
            double t = (WALL + SCREE - e) / (double) SCREE;
            y += (int) Math.round(t * t * 14 + 3 * this.scree.fbm(x * 0.1, z * 0.1, 2) * t);
        }
        return y;
    }

    /** Lavarinne: 0 = keine, 1 = Ufer (Magma), 2 = Lava. */
    public int lava(int x, int z) {
        if (edgeDistance(x, z) < WALL + SCREE + 4) return 0;
        // Abstand zu Platz und Ankunft: dort nie Lava, die Rinnen laufen vorher aus
        double keep = Math.min(Math.min(ColosseumBuilder.siteDistance(x, z) - 12,
                Math.hypot(x - this.arrivalX, z - this.arrivalZ) - 26), this.path.distance(x, z) - 10);
        keep = Math.min(keep, ColosseumBuilder.sidePathDistance(x, z) - 14);
        if (keep < 0) return 0;
        double narrow = keep < 12 ? keep / 12.0 : 1.0;
        double r = Math.abs(this.river.fbm(x * 0.009, z * 0.009, 2));
        double r2 = Math.abs(this.river.fbm(x * 0.016 + 500, z * 0.016, 2)) + 0.012;
        double v = Math.min(r, r2);
        if (v < 0.018 * narrow) return 2;
        if (v < 0.030 * narrow) return 1;
        return 0;
    }

    /** Hoehe einer Basaltsaeule ueber dem Boden an dieser Stelle (0 = keine). */
    /**
     * TP5 (0.75): verbrannter Riesenbaum in dieser Zelle? Nur in Zellen ohne Basaltsaeule, vereinzelt (etwa so oft wie
     * die Saeulen), mit denselben Abstaenden zu Kolosseum, Wegen, Ankunft und Rand. Rueckgabe {x, z, Saat} oder null.
     */
    public int[] tree(int cx, int cz) {
        if (Noise2D.hash(this.seed, cx, cz, 40) <= 0.55) return null;               // hier steht eine Saeule
        if (Noise2D.hash(this.seed, cx, cz, 60) > 0.42) return null;
        int px = cx * CELL + 7 + (int) (Noise2D.hash(this.seed, cx, cz, 61) * (CELL - 14));
        int pz = cz * CELL + 7 + (int) (Noise2D.hash(this.seed, cx, cz, 62) * (CELL - 14));
        if (ColosseumBuilder.siteDistance(px, pz) < 16) return null;
        if (ColosseumBuilder.sidePathDistance(px, pz) < 16) return null;
        if (Math.hypot(px - this.arrivalX, pz - this.arrivalZ) < 24) return null;
        if (this.path.distance(px, pz) < 14) return null;
        if (edgeDistance(px, pz) < WALL + SCREE + 10) return null;
        for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) if (lava(px + dx, pz + dz) != 0) return null;
        return new int[]{px, pz, (int) (Noise2D.hash(this.seed, cx, cz, 63) * Integer.MAX_VALUE)};
    }

    public static int cell() {
        return CELL;
    }

    public int pillar(int x, int z) {
        int cx = Math.floorDiv(x, CELL);
        int cz = Math.floorDiv(z, CELL);
        if (Noise2D.hash(this.seed, cx, cz, 40) > 0.55) return 0;
        int px = cx * CELL + 5 + (int) (Noise2D.hash(this.seed, cx, cz, 41) * (CELL - 10));
        int pz = cz * CELL + 5 + (int) (Noise2D.hash(this.seed, cx, cz, 42) * (CELL - 10));
        if (ColosseumBuilder.siteDistance(px, pz) < 10) return 0;
        if (ColosseumBuilder.sidePathDistance(px, pz) < 12) return 0;
        if (Math.hypot(px - this.arrivalX, pz - this.arrivalZ) < 18) return 0;
        if (this.path.distance(px, pz) < 10) return 0;
        if (edgeDistance(px, pz) < WALL + SCREE + 2) return 0;
        if (lava(px, pz) != 0) return 0;
        double radius = 1.5 + Noise2D.hash(this.seed, cx, cz, 43) * 1.8;
        double d = Math.hypot(x - px, z - pz);
        if (d > radius) return 0;
        int height = 10 + (int) (Noise2D.hash(this.seed, cx, cz, 44) * 26);
        // zum Rand hin ausgefranst
        double ragged = d / radius;
        return Math.max(1, (int) Math.round(height * (1.0 - 0.45 * ragged * ragged)
                - Noise2D.hash(this.seed, x, z, 45) * 3));
    }

    public Surface surface(int x, int z) {
        if (lava(x, z) == 1) return Surface.MAGMA;
        double n = this.patches.fbm(x * 0.04, z * 0.04, 2);
        double m = this.patches.fbm(x * 0.07 + 200, z * 0.07, 2);
        if (n > 0.38) return Surface.SOUL_SOIL;
        if (n < -0.40) return Surface.BLACKSTONE;
        if (m > 0.45) return Surface.BASALT;
        if (Noise2D.hash(this.seed, x, z, 46) < 0.025) return Surface.MAGMA;
        return Surface.NETHERRACK;
    }

    /** Feuer auf dem Boden: 0 = keins, 1 = Feuer (auf Netherrack), 2 = Seelenfeuer (auf Seelenerde). */
    public int fire(int x, int z) {
        if (flatness(x, z) > 0.5 || lava(x, z) != 0 || pillar(x, z) > 0) return 0;
        Surface s = surface(x, z);
        double h = Noise2D.hash(this.seed, x, z, 47);
        if (s == Surface.NETHERRACK && h < 0.020) return 1;
        if (s == Surface.SOUL_SOIL && h < 0.035) return 2;
        return 0;
    }

    /** Mauerstein nach Hoehe und Lage: 0 Schwarzstein, 1 polierte Schwarzsteinziegel, 2 Basalt, 3 Tiefenschiefer. */
    public int wallBlock(int x, int y, int z) {
        if (Math.floorMod(y, 12) == 0) return 1;
        double h = Noise2D.hash(this.seed, x * 7 + y, z, 48);
        if (h < 0.12) return 2;
        if (h < 0.22) return 3;
        return 0;
    }
}
