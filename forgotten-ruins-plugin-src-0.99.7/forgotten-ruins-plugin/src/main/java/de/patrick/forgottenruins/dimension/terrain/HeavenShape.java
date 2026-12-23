package de.patrick.forgottenruins.dimension.terrain;

/**
 * Form des Himmels: eine grosse schwebende Insel um (0, 0), darunter endlose Tiefe.
 * <ul>
 *   <li>Oberseite: sanfte Huegel um {@code surfaceY}, flach unter der Kathedrale ({@link CathedralPlan}, Teil 6.2)
 *       und am Ankunftspunkt im Sueden, Teiche, zur Kante hin leicht abgerundet.</li>
 *   <li>Unterseite: umgedrehter Kegel, in der Mitte am tiefsten, mit herabhaengenden Felszapfen.</li>
 *   <li>Wolken aus weissen Bloecken in zwei Schichten: hoch ueber der Insel und tief unter ihr (dort kommt
 *       niemand lebend an, sie sind nur zum Hinuntersehen da).</li>
 * </ul>
 * Reine Rechnung ohne Paper, alle Werte haengen nur von Seed und Koordinate ab.
 */
public final class HeavenShape {

    /** Keine Insel an dieser Stelle. */
    public static final int NONE = Integer.MIN_VALUE;

    public enum Deco { NONE, GRASS, TALL_GRASS, FLOWER, PETALS, CHERRY, BIRCH, TALL_FLOWER }

    public final long seed;
    public final int radius;
    public final int surfaceY;
    public final int arrivalX;
    public final int arrivalZ;
    public final int upperCloudY;
    public final int lowerCloudY;
    /** H3: Weg von der Ankunft zur Kathedrale. */
    public final PathPlan path;

    private final Noise2D edge;
    private final Noise2D edgeFine;
    private final Noise2D hills;
    private final Noise2D depth;
    private final Noise2D spikes;
    private final Noise2D ponds;
    private final Noise2D clouds;
    private final Noise2D cloudsLow;
    private final Noise2D rock;
    private final Noise2D meadow;

    public HeavenShape(long seed, int radius, int surfaceY) {
        this.seed = seed;
        this.radius = radius;
        this.surfaceY = surfaceY;
        this.arrivalX = 0;
        // Ankunft im Sueden, deutlich hinter dem Garten; dazwischen fuehrt der Weg (H3)
        this.arrivalZ = Math.max(CathedralPlan.GARDEN_R + 30, radius - 40);
        this.path = new PathPlan(this.arrivalZ);
        this.upperCloudY = surfaceY + CathedralPlan.MAX_HEIGHT + 8;
        this.lowerCloudY = surfaceY - 74;
        this.edge = new Noise2D(seed, 11);
        this.edgeFine = new Noise2D(seed, 12);
        this.hills = new Noise2D(seed, 13);
        this.depth = new Noise2D(seed, 14);
        this.spikes = new Noise2D(seed, 15);
        this.ponds = new Noise2D(seed, 16);
        this.clouds = new Noise2D(seed, 17);
        this.cloudsLow = new Noise2D(seed, 18);
        this.rock = new Noise2D(seed, 19);
        this.meadow = new Noise2D(seed, 20);
    }

    /** Abstand zur Mitte relativ zum Inselrand: 1 in der Mitte, 0 am Rand, negativ ausserhalb. */
    public double mask(int x, int z) {
        double r = this.radius
                + 16.0 * this.edge.fbm(x * 0.010, z * 0.010, 3)
                + 5.0 * this.edgeFine.fbm(x * 0.055, z * 0.055, 2);
        return 1.0 - Math.sqrt((double) x * x + (double) z * z) / r;
    }

    /** 1 auf dem Grundriss der Kathedrale ({@link CathedralPlan}) und am Ankunftspunkt, 0 weiter weg. Dort ist der Boden flach. */
    public double flatness(int x, int z) {
        double da = Math.hypot(x - this.arrivalX, z - this.arrivalZ);
        double garden = Noise2D.falloff(CathedralPlan.gardenDistance(x, z), 1, 10);
        double f = Math.max(Math.max(CathedralPlan.flatness(x, z), garden), Noise2D.falloff(da, 7, 15));
        return Math.max(f, this.path.flatness(x, z));
    }

    /** Wie stark hier ein Teich ist (0 bis 1). Ab 1 liegt Wasser. */
    private double pondness(int x, int z, double mask, double flat) {
        double n = this.ponds.fbm(x * 0.022, z * 0.022, 2);
        return Noise2D.clamp01((n - 0.20) / 0.10) * Noise2D.clamp01((mask - 0.28) / 0.10) * (1.0 - flat);
    }

    /** Hoechster fester Block der Insel (Gras bzw. Teichgrund-Ebene), oder {@link #NONE}. */
    public int top(int x, int z) {
        double m = mask(x, z);
        if (m <= 0) return NONE;
        double flat = flatness(x, z);
        double p = pondness(x, z, m, flat);
        double hill = 4.5 * this.hills.fbm(x * 0.018, z * 0.018, 3) + 2.0;
        hill *= (1.0 - flat) * (1.0 - p);
        double rim = m < 0.10 ? -(0.10 - m) * 45.0 : 0.0;
        int y = this.surfaceY + (int) Math.round(hill + rim);
        // Ufer nie tiefer als der Wasserspiegel, sonst laeuft der Teich aus
        return p > 0 ? Math.max(y, this.surfaceY) : y;
    }

    /** Wassertiefe eines Teichs (0 = kein Teich). Die Wasseroberflaeche liegt auf {@code surfaceY}. */
    public int pondDepth(int x, int z) {
        double m = mask(x, z);
        if (m <= 0) return 0;
        double flat = flatness(x, z);
        if (pondness(x, z, m, flat) < 0.999) return 0;
        double n = this.ponds.fbm(x * 0.022, z * 0.022, 2);
        if (n < 0.30) return 0;
        return Math.min(4, 1 + (int) ((n - 0.30) * 25));
    }

    /** Unterster Block der Insel. */
    public int bottom(int x, int z) {
        double m = mask(x, z);
        if (m <= 0) return NONE;
        double base = 4.0 + 72.0 * Math.pow(m, 0.85) * (0.78 + 0.22 * this.depth.fbm(x * 0.03, z * 0.03, 2));
        double s = this.spikes.fbm(x * 0.09, z * 0.09, 2);
        double spike = s > 0.25 ? (s - 0.25) * 70.0 * Math.sqrt(m) : 0.0;
        return this.surfaceY - (int) Math.round(base + spike);
    }

    /** Fels unter der Erde: 0 Stein, 1 Kalzit, 2 Diorit, 3 Andesit. */
    public int rock(int x, int y, int z) {
        double n = this.rock.fbm(x * 0.06 + y * 0.03, z * 0.06 - y * 0.03, 2);
        if (n > 0.35) return 1;
        if (n < -0.40) return 2;
        if (Noise2D.hash(this.seed, x * 31 + y, z, 7) < 0.04) return 3;
        return 0;
    }

    /** Dicke der oberen Wolke an dieser Stelle (0 = keine). Sie liegt um {@link #upperCloudY}. */
    public int upperCloud(int x, int z) {
        if (CathedralPlan.distance(x, z) < 24) return 0;   // nicht durch Kuppel und Tuerme
        double n = this.clouds.fbm(x * 0.012, z * 0.020, 3);
        if (n < 0.30) return 0;
        return Math.min(4, 1 + (int) ((n - 0.30) * 14));
    }

    /** Dicke der unteren Wolke (0 = keine). Sie liegt um {@link #lowerCloudY} und nie in der Insel. */
    public int lowerCloud(int x, int z) {
        double n = this.cloudsLow.fbm(x * 0.010, z * 0.016, 3);
        if (n < 0.22) return 0;
        int t = Math.min(5, 1 + (int) ((n - 0.22) * 16));
        int b = bottom(x, z);
        if (b != NONE && b - 3 <= this.lowerCloudY + t) return 0;
        return t;
    }

    /** Bewuchs auf dem Gras. Keine Baeume auf dem Platz, am Ankunftspunkt und nah an der Kante. */
    public Deco deco(int x, int z) {
        double m = mask(x, z);
        if (m <= 0.02 || pondDepth(x, z) > 0) return Deco.NONE;
        // kein Bewuchs direkt am Teichufer, damit Gras nicht ueber dem Wasser schwebt
        if (pondDepth(x + 1, z) > 0 || pondDepth(x - 1, z) > 0 || pondDepth(x, z + 1) > 0 || pondDepth(x, z - 1) > 0) {
            return Deco.NONE;
        }
        double flat = flatness(x, z);
        double h = Noise2D.hash(this.seed, x, z, 1);
        if (flat < 0.05 && m > 0.12) {
            double grove = this.meadow.fbm(x * 0.02, z * 0.02, 2);
            double treeChance = grove > 0.15 ? 0.022 : 0.004;
            if (h < treeChance) return Noise2D.hash(this.seed, x, z, 2) < 0.8 ? Deco.CHERRY : Deco.BIRCH;
        }
        if (flat > 0.9) return h < 0.10 ? Deco.GRASS : Deco.NONE;
        // TP5 (0.75): deutlich mehr bunte Blumen (vorher 10 %), dazu hohe Blumen
        if (h < 0.24) return Deco.FLOWER;
        if (h < 0.27) return Deco.TALL_FLOWER;
        if (h < 0.30) return Deco.PETALS;
        if (h < 0.50) return Deco.GRASS;
        if (h < 0.53) return Deco.TALL_GRASS;
        return Deco.NONE;
    }

    /** Welche Blume (Index in eine Liste), fest pro Stelle, in Flecken gleicher Farbe. */
    public int flower(int x, int z, int count) {
        double n = this.meadow.fbm(x * 0.05 + 300, z * 0.05, 2);
        int base = (int) Math.floor((n + 1) * 0.5 * count);
        if (Noise2D.hash(this.seed, x, z, 3) < 0.25) base += 1;
        return Math.floorMod(base, count);
    }
}
