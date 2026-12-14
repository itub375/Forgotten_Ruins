package de.patrick.forgottenruins.dimension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SH5-SH8 (Paket 1B): das Kolosseum in der Mitte der Hoelle. Ersetzt Kathedrale und Hoellengarten.
 *
 * <p>Grundriss (Weltmitte 0 / 0, Norden = -z): Arena innen oval 81 x 51 (lange Achse Ost-West), darum ein Ring von
 * 27 Bloecken nach dem Vorbild des Kolosseums in Rom. Der Thron Satans steht mittig an der noerdlichen Laengsseite,
 * das Haupttor gegenueber im Sueden (zur Ankunft), dazu je ein Tor an den Schmalseiten im Osten und Westen.
 *
 * <pre>
 *   Ring von innen (d = 0) nach aussen (d = 26), Hoehen ueber dem Arenaboden:
 *   d 0       Podiumsmauer 6
 *   d 1-2     Podium 5
 *   d 3-8     1. Rang 6..11          d 9 Umgang 11, d 10 Mauer 14
 *   d 11-15   2. Rang 15..19         d 16 Umgang 19, d 17 Mauer 22
 *   d 18-20   3. Rang 23, 25, 27 (steil)
 *   d 21-24   Arkadengaenge (0, 10, 20) und oben der 4. Rang als Saeulengalerie (Boden 29, Dach 35)
 *   d 25-26   Fassade: drei Arkadengeschosse (1-10, 11-20, 21-29) und Attika (30-36)
 * </pre>
 * Reine Rechnung ohne Paper: zeichnet in eine interne 3D-Karte und gibt die Bloecke als Blockdaten-Text an eine
 * {@link Sink} aus. y ist relativ zum Arenaboden (Bodenblock y = 0, darueber Luft ab y = 1).
 */
public final class ColosseumBuilder {

    public static final int VERSION = 5;                                   // 3: Thron (SH11, 0.51); 4: Saeulen in der Arena (0.68); 5: Saeulen hoeher (0.68.1)

    /** Halbachsen der Arena (Zellmitten): 81 x 51 Bloecke. */
    public static final double A = 40.5, B = 25.5;
    /** Breite des Rings. */
    public static final int RING = 27;
    /** Arkaden rundum (durch 4 teilbar, damit auf jeder Achse eine Oeffnung liegt). */
    public static final int BAYS = 60;
    /** Hoechster Punkt (Thronhoerner, Zinnen) ueber dem Arenaboden. */
    public static final int MAX_HEIGHT = 40;
    /** Lavaloch: 17 x 11. */
    public static final double PIT_A = 8.5, PIT_B = 5.5;
    /** Laenge der Statuenwege vor den Toren (ab Fassade). */
    public static final int PATH_LEN = 30;
    /** Ringzelle der Tore, die sich erst nach den besiegten Dienern oeffnen (im Tunnel unter dem 2. Rang). */
    public static final int DOOR_V = 12;
    /** Mitte fuer den Kampf: zwischen Lavaloch und Thron. */
    public static final int CENTER_Z = -10;
    /**
     * SH11 (0.51): Standpunkt der Figur Satans auf dem Thron (Fuesse auf dem Podest, Blick nach Sueden zur Arena).
     * y relativ zum Arenaboden. Die Haltung "sitzen" setzt das Becken 2 Bloecke hoeher auf den Sitz; die Sitzkante
     * liegt 0,9 Bloecke vor den Fuessen.
     */
    public static final double THRONE_X = 0.5, THRONE_Y = 7, THRONE_Z = -33.9;

    private static final int R = 112;                 // Rechenfeld
    private static final String AIR = "minecraft:air";

    public interface Sink {
        void set(int x, int y, int z, String blockData);
    }

    /** Sockel einer Teufelsstatue: Standpunkt (Fuesse), Blickrichtung, laufende Nummer 0..17. */
    public record StatueSpot(double x, double y, double z, float yaw, int index) {}

    /**
     * Ergebnis. Fallgitter (offen gebaut), je Zelle x, y, z und 1 = Gitter verbindet Ost/West (sonst Nord/Sued):
     * {@code gateCells} direkt an der Arena (schliessen im Kampf), {@code doorCells} im Tunnel (zu, bis genug Diener
     * besiegt sind). {@code throneSeat}: Mitte der Sitzflaeche.
     */
    public record Result(List<StatueSpot> statues, List<int[]> gateCells, List<int[]> doorCells, int[] throneSeat) {}

    /** |x|, an dem die Statuenwege im Osten und Westen enden; dort beginnt der schmale Weg in die Hoelle. */
    public static final int SIDE_START = 41 + 30 + PATH_LEN;
    /** Auf dieser Laenge verjuengt sich ein Weg hinter den Statuen von 9 auf 5 Bloecke. */
    public static final int TAPER = 12;
    /** Laenge der Seitenwege in die Hoelle (ab dem Ende der Statuen), am Ende ein runder Platz. */
    public static final int SIDE_LEN = 58;
    public static final int SIDE_END_R = 5;
    /** z, an dem der Statuenweg des Haupttors endet. */
    public static final int SOUTH_END = 26 + 30 + PATH_LEN;

    /** Mitte eines Seitenwegs bei x (leichter Bogen: der oestliche nach Sueden, der westliche nach Norden). */
    public static double sideCenterZ(int x) {
        double t = Math.min(SIDE_LEN, Math.abs(x) - SIDE_START);
        if (t <= 0) return 0;
        return Math.signum(x) * 7 * (1 - Math.cos(Math.PI * t / SIDE_LEN)) / 2;
    }

    /** Halbe Breite des Pflasters hinter den Statuen: 4 am Statuenweg, nach {@link #TAPER} Bloecken 2. */
    public static double taperHalfWidth(double t) {
        return t >= TAPER ? 2 : 4 - 2 * Math.max(0, t) / TAPER;
    }

    /** Abstand zur Mitte des naechsten Seitenwegs (gross, wenn die Stelle nicht neben einem liegt). */
    public static double sidePathDistance(int x, int z) {
        int ax = Math.abs(x);
        if (ax < SIDE_START - 2) return 999;
        int end = SIDE_START + SIDE_LEN;
        double cz = sideCenterZ(x);
        if (ax <= end) return Math.abs(z - cz);
        return Math.max(0, Math.hypot(ax - end, z - cz) - SIDE_END_R + 2);
    }

    /**
     * Abstand zum Baugrund des Kolosseums (0 = darauf): Ring mit Vorplatz und die drei Statuenwege. Hier ist der
     * Boden eben; ausserhalb reicht die Hoellenlandschaft (Huegel, Feuer, Lava, Saeulen) bis an den Bau heran.
     */
    public static double siteDistance(int x, int z) {
        double ring = Math.max(0, ringDistance(x, z) - (RING + 7));
        double south = Math.hypot(Math.max(0, Math.abs(x) - 11), Math.max(0, Math.max(-z, z - (SOUTH_END + 1))));
        double sides = Math.hypot(Math.max(0, Math.abs(z) - 11), Math.max(0, Math.abs(x) - (SIDE_START + 1)));
        return Math.min(ring, Math.min(south, sides));
    }

    /** Gehoert diese Spalte zum Kolosseum (Ring, Vorplatz, Statuenwege)? Fuer Schutz und Spawns. */
    public static boolean footprint(int x, int z) {
        if (ringDistance(x, z) <= RING + 7) return true;
        int reach = RING + 3 + PATH_LEN + 6;
        if (Math.abs(x) <= 11 && z > 0 && z <= B + reach) return true;
        return Math.abs(z) <= 11 && Math.abs(x) <= A + reach;
    }

    // ------------------------------------------------------------------ Grundriss

    private static final double[][] D = new double[2 * R + 1][2 * R + 1];
    private static final double[][] S = new double[2 * R + 1][2 * R + 1];
    private static final double[] CUM = new double[7201];

    static {
        double a = A + 26, b = B + 26, px = a, pz = 0;
        for (int i = 1; i <= 7200; i++) {
            double t = i * Math.PI * 2 / 7200;
            double x = a * Math.cos(t), z = b * Math.sin(t);
            CUM[i] = CUM[i - 1] + Math.hypot(x - px, z - pz);
            px = x;
            pz = z;
        }
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double lo = -25.4, hi = 120;
                for (int i = 0; i < 40; i++) {
                    double m = (lo + hi) / 2;
                    double f = sq(x / (A + m)) + sq(z / (B + m)) - 1;
                    if (f > 0) lo = m; else hi = m;
                }
                double d = (lo + hi) / 2;
                D[x + R][z + R] = d;
                double t = Math.atan2(z / (B + d), x / (A + d));
                if (t < 0) t += Math.PI * 2;
                S[x + R][z + R] = frac(t);
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double frac(double t) {
        double u = t / (Math.PI * 2) * 7200;
        int i = Math.min(7199, (int) u);
        return (CUM[i] + (CUM[i + 1] - CUM[i]) * (u - i)) / CUM[7200];
    }

    /** Abstand vom Arenarand nach aussen (negativ = in der Arena). */
    public static double ringDistance(int x, int z) {
        if (Math.abs(x) > R || Math.abs(z) > R) return Math.hypot(x, z) - 30;
        return D[x + R][z + R];
    }

    /** Liegt diese Stelle auf dem Arenaboden? */
    public static boolean inArena(double x, double z) {
        return sq(x / A) + sq(z / B) < 1;
    }

    /**
     * 0.81: Zaehlt eine Stelle noch zum Kampf? Wie {@link #inArena}, aber auch direkt an der Podiumsmauer (die Ellipse
     * schnitt in den Ecken ein Stueck des begehbaren Bodens ab) und in den Tormuendungen bis hinter die Fallgitter.
     */
    public static boolean inArenaLoose(double x, double z) {
        if (inArena(x, z)) return true;
        int bx = (int) Math.round(x), bz = (int) Math.round(z);
        if (Math.abs(bx) <= R && Math.abs(bz) <= R && ringDistance(bx, bz) < 0.75) return true;   // ganzer Boden bis an die Mauer
        // Tormuendungen: Sueden (Haupttor), Osten, Westen – Tunnelbreite |u| <= 4, bis 3 Bloecke hinter dem Gitter
        if (Math.abs(x) <= 4.5 && z >= B - 2 && z <= 26 + 3.5) return true;
        return Math.abs(z) <= 4.5 && Math.abs(x) >= A - 2 && Math.abs(x) <= 41 + 3.5;
    }

    /** Umlauf 0..1: 0 = Osten, 0.25 = Sueden, 0.5 = Westen, 0.75 = Norden (Thron). */
    private static double turn(int x, int z) {
        return S[x + R][z + R];
    }

    private static double perimeter(double d) {
        double a = A + d, b = B + d, h = sq((a - b) / (a + b));
        return Math.PI * (a + b) * (1 + 3 * h / (10 + Math.sqrt(4 - 3 * h)));
    }

    /** Punkt im Ring aus Umlauf und Abstand. */
    private static double[] ringPoint(double s, double d) {
        double target = s * CUM[7200];
        int lo = 0, hi = 7200;
        while (hi - lo > 1) {
            int m = (lo + hi) / 2;
            if (CUM[m] < target) lo = m; else hi = m;
        }
        double t = hi * Math.PI * 2 / 7200;
        return new double[]{(A + d) * Math.cos(t), (B + d) * Math.sin(t)};
    }

    /** Hoehe der Raenge je Ringzelle d = 0..20. */
    private static int cavea(int d) {
        if (d <= 0) return 6;
        if (d <= 2) return 5;
        if (d <= 8) return d + 3;
        if (d == 9) return 11;
        if (d == 10) return 14;
        if (d <= 15) return d + 4;
        if (d == 16) return 19;
        if (d == 17) return 22;
        return 23 + 2 * (d - 18);
    }

    /**
     * 0.50.1: Wege hinter den Statuen, auf dem gewachsenen Boden ({@code ground} = hoechster fester Block, y absolut).
     * Jeder verjuengt sich erst von 9 auf 5 Bloecke; der suedliche folgt dann dem Bogen zur Ankunft, die beiden anderen
     * laufen in die Hoelle und enden in einem runden Platz.
     */
    public static void outerPaths(java.util.function.IntBinaryOperator ground, java.util.function.DoubleUnaryOperator southCenterX,
                                  int arrivalZ, Sink sink) {
        int hwMin = 2;
        int lastBowl = SOUTH_END + 4, side = 1;
        for (int z = SOUTH_END + 1; z <= arrivalZ - 3; z++) {
            int t = z - SOUTH_END;
            int cx = (int) Math.round(southCenterX.applyAsDouble(z));
            int extra = Math.abs(southCenterX.applyAsDouble(z + 1) - southCenterX.applyAsDouble(z)) > 0.5 ? 1 : 0;
            int hw = (int) Math.round(taperHalfWidth(t));
            int fringe = t < TAPER + 4 ? 2 + (TAPER + 4 - t) / 3 : 0;
            for (int x = cx - hw - extra - fringe; x <= cx + hw + extra + fringe; x++) {
                pathCell(sink, ground, x, z, Math.abs(x - cx), hw + extra, fringe);
            }
            if (z - lastBowl >= 14 && z < arrivalZ - 10) {
                pathBowl(sink, ground, cx + side * (hw + 2), z);
                lastBowl = z;
                side = -side;
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            int end = SIDE_START + SIDE_LEN;
            lastBowl = SIDE_START + 4;
            for (int ax = SIDE_START + 1; ax <= end; ax++) {
                int x = sx * ax, t = ax - SIDE_START;
                int cz = (int) Math.round(sideCenterZ(x));
                int extra = Math.abs(sideCenterZ(sx * (ax + 1)) - sideCenterZ(x)) > 0.5 ? 1 : 0;
                int hw = (int) Math.round(taperHalfWidth(t));
                int fringe = t < TAPER + 4 ? 2 + (TAPER + 4 - t) / 3 : 0;
                for (int z = cz - hw - extra - fringe; z <= cz + hw + extra + fringe; z++) {
                    pathCell(sink, ground, x, z, Math.abs(z - cz), hw + extra, fringe);
                }
                if (ax - lastBowl >= 14 && ax < end - 6) {
                    pathBowl(sink, ground, x, cz + side * (hw + 2));
                    lastBowl = ax;
                    side = -side;
                }
            }
            // runder Platz am Ende mit einer Feuerschale in der Mitte
            int rad = SIDE_END_R;
            int px = sx * (end + rad - 1), pz = (int) Math.round(sideCenterZ(sx * end));
            for (int dx = -rad - 2; dx <= rad + 2; dx++) {
                for (int dz = -rad - 2; dz <= rad + 2; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d <= rad + 0.3) pathCell(sink, ground, px + dx, pz + dz, d > rad - 0.8 ? 1 : 0, 1, 0);
                    else if (d <= rad + 2.2) pathCell(sink, ground, px + dx, pz + dz, 9, 1, 3);
                }
            }
            pathBowl(sink, ground, px, pz);
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                sink.set(px + o[0], ground.applyAsInt(px, pz) + 2, pz + o[1], "minecraft:polished_blackstone_brick_slab[type=top]");
            }
        }
    }

    private static double cellHash(int x, int z, int salt) {
        long v = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        v ^= v >>> 29;
        v *= 0xBF58476D1CE4E5B9L;
        v ^= v >>> 32;
        return (v >>> 11) / (double) (1L << 53);
    }

    /**
     * Eine Zelle eines Wegs in der Hoelle: {@code off} = Abstand von der Mitte, {@code hw} = halbe Breite (Rand rot),
     * darueber hinaus bis {@code fringe} Bloecke loses Pflaster, das nach aussen duenner wird.
     */
    private static void pathCell(Sink sink, java.util.function.IntBinaryOperator ground, int x, int z, int off, int hw, int fringe) {
        String m;
        if (off > hw) {
            if (fringe <= 0 || cellHash(x, z, 1) > 0.85 - 0.8 * (off - hw - 1) / fringe) return;
            double r = cellHash(x, z, 2);
            m = r < 0.35 ? "minecraft:blackstone" : r < 0.6 ? "minecraft:polished_blackstone_bricks" : r < 0.75 ? "minecraft:cobbled_deepslate"
                    : r < 0.9 ? "minecraft:smooth_basalt" : "minecraft:nether_bricks";
        } else if (off == hw) {
            m = "minecraft:red_nether_bricks";
        } else {
            double r = cellHash(x, z, 3);
            m = off == 0 && Math.floorMod(x + z, 2) == 0 ? "minecraft:red_nether_bricks" : r < 0.18 ? "minecraft:cracked_polished_blackstone_bricks"
                    : r < 0.34 ? "minecraft:blackstone" : r < 0.5 ? "minecraft:nether_bricks" : "minecraft:polished_blackstone_bricks";
        }
        int y = ground.applyAsInt(x, z);
        sink.set(x, y, z, m);
        sink.set(x, y - 1, z, RACK);
        for (int dy = 1; dy <= 3; dy++) sink.set(x, y + dy, z, AIR);
    }

    /** Kleine Feuerschale am Wegrand. */
    private static void pathBowl(Sink sink, java.util.function.IntBinaryOperator ground, int x, int z) {
        int y = ground.applyAsInt(x, z);
        sink.set(x, y, z, "minecraft:blackstone");
        sink.set(x, y + 1, z, "minecraft:polished_blackstone");
        sink.set(x, y + 2, z, RACK);
        sink.set(x, y + 3, z, FIRE);
    }

    // ------------------------------------------------------------------ Karte

    private final Map<Long, String> grid = new HashMap<>(1 << 20);

    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }

    private void p(int x, int y, int z, String m) {
        this.grid.put(key(x, y, z), m);
    }

    private void del(int x, int y, int z) {
        if (y <= 0) this.grid.put(key(x, y, z), AIR);
        else this.grid.remove(key(x, y, z));
    }

    private String get(int x, int y, int z) {
        return this.grid.get(key(x, y, z));
    }

    private boolean solid(int x, int y, int z) {
        String s = get(x, y, z);
        return s != null && !s.equals(AIR);
    }

    private static double hash(int x, int y, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ salt * 0x27D4EB2F165667C5L;
        h ^= h >>> 31;
        h *= 0x7FB5D329728EA185L;
        h ^= h >>> 27;
        h *= 0x81DADEF4BC2DD44DL;
        h ^= h >>> 33;
        return (h >>> 11) / (double) (1L << 53);
    }

    private static double noise(double x, double z, int salt) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(x0, 0, z0, salt), b = hash(x0 + 1, 0, z0, salt), c = hash(x0, 0, z0 + 1, salt), d = hash(x0 + 1, 0, z0 + 1, salt);
        return a + (b - a) * fx + (c - a) * fz + (a - b - c + d) * fx * fz;
    }

    // ------------------------------------------------------------------ Steine

    private static String mc(String id) {
        return "minecraft:" + id;
    }

    private static final String PB = mc("polished_blackstone"), PBB = mc("polished_blackstone_bricks"),
            CPBB = mc("cracked_polished_blackstone_bricks"), BS = mc("blackstone"), CHPB = mc("chiseled_polished_blackstone"),
            GILD = mc("gilded_blackstone"), DB = mc("deepslate_bricks"), CDB = mc("cracked_deepslate_bricks"),
            DT = mc("deepslate_tiles"), CDT = mc("cracked_deepslate_tiles"), COB = mc("cobbled_deepslate"),
            PD = mc("polished_deepslate"), CHD = mc("chiseled_deepslate"), SB = mc("smooth_basalt"),
            BASALT = mc("basalt[axis=y]"), PBAS = mc("polished_basalt[axis=y]"), NB = mc("nether_bricks"),
            CNB = mc("cracked_nether_bricks"), CHNB = mc("chiseled_nether_bricks"), RNB = mc("red_nether_bricks"),
            RACK = mc("netherrack"), SOIL = mc("soul_soil"), MAGMA = mc("magma_block"), LAVA = mc("lava"),
            FIRE = mc("fire"), BONE = mc("bone_block[axis=y]"), WART = mc("nether_wart_block"),
            CLOTH = mc("red_concrete"), EYE = mc("redstone_block"), SPIKE = mc("blackstone_wall"),
            LANTERN = mc("soul_lantern[hanging=true]"), TOPSLAB = mc("polished_blackstone_brick_slab[type=top]"),
            CORNICE = mc("polished_blackstone_slab[type=top]"), CAULDRON = mc("lava_cauldron");

    private static String pick(double h, Object... weighted) {
        double total = 0;
        for (int i = 1; i < weighted.length; i += 2) total += (Integer) weighted[i];
        double v = h * total;
        for (int i = 0; i < weighted.length; i += 2) {
            v -= (Integer) weighted[i + 1];
            if (v < 0) return (String) weighted[i];
        }
        return (String) weighted[0];
    }

    /** Mauerwerk je Geschoss: unten Schwarzstein, dann Tiefenschiefer, Basalt, oben Netherziegel. */
    private static String ashlar(int story, int x, int y, int z) {
        double h = hash(x, y, z, 1);
        return switch (story) {
            case 0 -> pick(h, BS, 30, PBB, 38, CPBB, 12, PB, 10, COB, 5, DB, 5);
            case 1 -> pick(h, DB, 40, CDB, 12, DT, 18, COB, 12, PD, 8, PBB, 6, SB, 4);
            case 2 -> pick(h, SB, 44, mc("basalt[axis=y]"), 14, PD, 10, DT, 12, COB, 8, DB, 8, BS, 4);
            default -> pick(h, NB, 52, CNB, 14, RNB, 10, BS, 10, PBB, 8, DT, 6);
        };
    }

    private static String fill(int x, int y, int z) {
        return pick(hash(x, y, z, 2), BS, 60, COB, 14, SB, 12, mc("deepslate"), 14);
    }

    private static String paving(int x, int z) {
        return pick(hash(x, 0, z, 3), BS, 28, PBB, 22, CPBB, 10, COB, 14, SB, 12, DT, 8, NB, 6);
    }

    // ------------------------------------------------------------------ Bau

    public static Result build(Sink sink) {
        return build(sink, 0L);
    }

    /** 0.68: mit Saeulen in der Arena, verteilt nach {@code seed} (Weltseed). */
    public static Result build(Sink sink, long seed) {
        ColosseumBuilder b = new ColosseumBuilder();
        List<StatueSpot> statues = new ArrayList<>();
        List<int[]> doors = new ArrayList<>();
        List<int[]> gateCells = new ArrayList<>();
        b.ring();
        b.arenaFloor();
        b.pit();
        b.damage();
        b.arenaPillars(seed);
        int[] seat = b.throne();
        Frame[] gates = {
                new Frame(0, 26, 1, 0, 0, 1),         // Sueden (Haupttor, zur Ankunft)
                new Frame(41, 0, 0, 1, 1, 0),         // Osten
                new Frame(-41, 0, 0, 1, -1, 0)        // Westen
        };
        for (int i = 0; i < gates.length; i++) b.gate(gates[i], i, statues, gateCells, doors);
        b.grid.forEach((k, m) -> sink.set((int) (k >>> 40) - 512, (int) ((k >>> 20) & 0xFFFFF) - 512, (int) (k & 0xFFFFF) - 512, m));
        return new Result(statues, gateCells, doors, seat);
    }

    // ------------------------------------------------------------------ SH9 (0.50.2): Plaetze fuer Zuschauer

    /**
     * Stehplatz auf den Raengen. {@code y}: Hoehe der Fuesse ueber dem Arenaboden (wie {@link StatueSpot}), {@code rank}
     * 1..4 von unten nach oben, {@code row} 0 = vorderste Reihe des Rangs, {@code yaw} Blick zur Arena,
     * {@code headroom} freie Bloecke ueber dem Platz.
     */
    public record Seat(int x, int y, int z, int rank, int row, float yaw, int headroom) {}

    private static final String[] NOT_STANDABLE = {"air", "fire", "lantern", "wall", "bars", "lava", "banner", "chain", "torch",
            "candle", "campfire", "cauldron", "type=bottom", "button", "carpet", "sign", "head", "skull", "pointed", "rod",
            "fence", "pane"};

    /**
     * Alle Stehplaetze auf den vier Raengen: 1. Rang (Ringzelle 3-8), 2. Rang (11-15), 3. Rang (18-20, steil) und die
     * Saeulengalerie oben (21-24, Boden 29/30). Nur Stellen mit festem Block und mindestens zwei Bloecken Luft darueber,
     * nicht im Bereich des Throns. Reine Rechnung (baut das Kolosseum noch einmal in eine Karte).
     */
    public static List<Seat> spectatorSeats() {
        Map<Long, String> map = new HashMap<>(1 << 18);
        build((x, y, z, m) -> {
            if (m.equals(AIR)) map.remove(key(x, y, z)); else map.put(key(x, y, z), m);
        });
        List<Seat> seats = new ArrayList<>();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = ringDistance(x, z);
                if (d < 3 || d >= 25) continue;
                int di = (int) Math.floor(d);
                if (Math.abs(x) <= 18 && z < -20) continue;                  // Thron Satans und seine Saeulen
                int rank, row, yTop;
                if (di <= 8) { rank = 1; row = di - 3; yTop = cavea(di); }
                else if (di >= 11 && di <= 15) { rank = 2; row = di - 11; yTop = cavea(di); }
                else if (di >= 18 && di <= 20) { rank = 3; row = di - 18; yTop = cavea(di); }
                else if (di >= 21) {
                    rank = 4; row = di - 21; yTop = -1;
                    for (int y = 31; y >= 28; y--) {
                        if (standable(map.get(key(x, y, z)))) { yTop = y; break; }
                    }
                    if (yTop < 0) continue;
                } else continue;
                if (!standable(map.get(key(x, yTop, z)))) continue;
                int free = 0;
                while (free < 4 && map.get(key(x, yTop + 1 + free, z)) == null) free++;
                if (free < 2) continue;
                // Blick zur Laengsachse der Arena (an den Schmalseiten zur Mitte)
                double tx = Math.max(-24, Math.min(24, x)), dx = tx - x, dz = -z;
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                seats.add(new Seat(x, yTop + 1, z, rank, row, yaw, free));
            }
        }
        return seats;
    }

    private static boolean standable(String m) {
        if (m == null) return false;
        for (String n : NOT_STANDABLE) if (m.contains(n)) return false;
        return true;
    }

    /** Lokales Achsenkreuz fuer Thron und Tore: u quer, v nach aussen (v = 0 ist die erste Ringzelle). */
    private record Frame(int ox, int oz, int ux, int uz, int vx, int vz) {
        int x(int u, int v) {
            return this.ox + u * this.ux + v * this.vx;
        }

        int z(int u, int v) {
            return this.oz + u * this.uz + v * this.vz;
        }
    }

    private void lp(Frame f, int u, int y, int v, String m) {
        p(f.x(u, v), y, f.z(u, v), m);
    }

    private void ldel(Frame f, int u, int y, int v) {
        del(f.x(u, v), y, f.z(u, v));
    }

    // ------------------------------------------------------------------ Ring: Raenge, Gaenge, Fassade

    private void ring() {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = ringDistance(x, z);
                if (d < 0) continue;
                int di = (int) Math.floor(d);
                if (di > RING + 6) continue;
                double u = turn(x, z) * BAYS;
                int bay = Math.floorMod((int) Math.round(u), BAYS);
                double f = u - Math.round(u);                       // -0.5..0.5, 0 = Mitte der Arkade
                double w = Math.abs(f) * perimeter(d) / BAYS;       // Bloecke von der Arkadenmitte

                if (di >= RING) {                                    // Vorplatz und Gesimse
                    double edge = 5.2 + 1.6 * noise(x * 0.3, z * 0.3, 5);
                    if (di - RING < edge) p(x, 0, z, paving(x, z));
                    if (di == RING) {
                        for (int y : new int[]{10, 20, 29, 36}) p(x, y, z, CORNICE);
                    }
                    continue;
                }
                p(x, 0, z, di >= 21 ? paving(x, z) : fill(x, 0, z));
                if (di <= 20) cavea(x, z, di, bay, w);
                else if (di <= 24) corridors(x, z, di, bay, f, w);
                else facade(x, z, di, bay, f, w);
            }
        }
    }

    private void cavea(int x, int z, int di, int bay, double w) {
        int h = cavea(di);
        for (int y = 1; y < h; y++) p(x, y, z, fill(x, y, z));
        double hs = hash(x, h, z, 6);
        String top;
        if (di == 0) {
            // Podiumsmauer zur Arena: polierter Schwarzstein, rotes Band, Bruestung
            p(x, 1, z, PB);
            for (int y = 2; y <= 4; y++) p(x, y, z, hs < 0.15 ? CPBB : PBB);
            p(x, 3, z, bay % 2 == 0 && w < 1.2 ? GILD : CHPB);
            p(x, 5, z, RNB);
            top = NB;
            if (bay % 5 == 2 && w < 0.55) {                          // Feuerschalen auf der Bruestung
                p(x, 7, z, RACK);
                p(x, 8, z, FIRE);
            }
        } else if (di <= 2) {
            top = (di + bay) % 2 == 0 ? PB : PD;
        } else if (di == 9 || di == 16) {
            top = pick(hs, PBB, 60, CPBB, 15, DT, 25);               // Umgaenge
        } else if (di == 10 || di == 17) {
            // Guertelmauern mit Eingaengen (Vomitorien, nur Blenden)
            for (int y = h - 2; y < h; y++) p(x, y, z, di == 10 ? DB : SB);
            top = RNB;
        } else if (di <= 8) {
            top = pick(hs, PD, 62, DB, 20, CDB, 10, COB, 8);          // 1. Rang: Tiefenschiefer
        } else if (di <= 15) {
            top = pick(hs, DT, 55, CDT, 12, SB, 25, COB, 8);          // 2. Rang
        } else {
            top = pick(hs, SB, 55, mc("basalt[axis=y]"), 20, NB, 15, COB, 10);   // 3. Rang: Basalt
        }
        // Treppenlaeufe zwischen den Bloecken (rote Streifen)
        if (bay % 5 == 0 && w < 0.85 && di >= 3 && di != 10 && di != 17) top = RNB;
        p(x, h, z, top);
        if (di >= 18) p(x, h - 1, z, top);
    }

    private void vomitoria() {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = ringDistance(x, z);
                int di = (int) Math.floor(d);
                boolean lower = di >= 10 && di <= 12, upper = di >= 17 && di <= 18;
                if (d < 0 || (!lower && !upper)) continue;
                double u = turn(x, z) * BAYS;
                int bay = Math.floorMod((int) Math.round(u), BAYS);
                double w = Math.abs(u - Math.round(u)) * perimeter(d) / BAYS;
                if (bay % 6 != 3 || w >= 1.15) continue;
                int y0 = lower ? 12 : 20;
                if (di == 12 || di == 18) {
                    p(x, y0, z, mc("black_concrete"));
                    p(x, y0 + 1, z, mc("black_concrete"));
                } else {
                    del(x, y0, z);
                    del(x, y0 + 1, z);
                    if (di == 10 || di == 17) p(x, y0 + 2, z, RNB);
                }
            }
        }
    }

    private void corridors(int x, int z, int di, int bay, double f, double w) {
        boolean edge = di == 21 || di == 24;
        boolean rib = Math.abs(f) > 0.44;
        // Erdgeschoss 1..8/9, Obergeschosse 11..18/19 und 21..26/27, Galerie 30..34
        int[][] levels = {{1, 9, 0}, {11, 19, 1}, {21, 27, 2}};
        for (int y = 1; y <= 28; y++) p(x, y, z, ashlar(y <= 10 ? 0 : y <= 20 ? 1 : 2, x, y, z));
        for (int[] l : levels) {
            int top = l[1] - (edge ? 1 : 0) - (rib ? 1 : 0);
            for (int y = l[0]; y <= top; y++) del(x, y, z);
            if (rib) p(x, top + 1, z, RNB);
            p(x, l[0] - 1, z, l[2] == 0 ? paving(x, z) : l[2] == 1 ? DT : SB);
            if (!rib && !edge && di == 22 && Math.abs(f) < 0.09 && (l[2] == 1 || bay % 2 == 0)) p(x, top, z, LANTERN);
        }
        // 4. Rang: Galerie unter dem Saeulengang
        p(x, 29, z, di == 21 ? PB : pick(hash(x, 29, z, 7), NB, 60, CNB, 15, DT, 25));
        if (di >= 23) p(x, 30, z, NB);
        boolean column = di == 21 && Math.abs(f) > 0.40;
        boolean broken = hash(bay + (f > 0 ? 1 : 0), 0, 0, 8) < 0.10;
        if (column) {
            int top = broken ? 31 + (int) (hash(bay, 1, 0, 8) * 2) : 34;
            for (int y = 30; y <= top; y++) p(x, y, z, y == 30 ? PB : PBAS);
            if (!broken) p(x, 34, z, CHPB);
        }
        if (!(broken && Math.abs(f) > 0.25)) p(x, 35, z, di == 21 ? PB : pick(hash(x, 35, z, 9), DT, 70, CDT, 15, NB, 15));
    }

    private void facade(int x, int z, int di, int bay, double f, double w) {
        boolean outer = di == 26;
        double hw = 1.95;
        boolean pilaster = outer && Math.abs(f) > 0.43;
        int[][] stories = {{1, 6, 8}, {11, 16, 18}, {21, 25, 27}};      // unten, Kaempfer, Scheitel
        for (int y = 1; y <= 36; y++) {
            int story = y <= 10 ? 0 : y <= 20 ? 1 : y <= 29 ? 2 : 3;
            String m = ashlar(story, x, y, z);
            if (story < 3) {
                int[] s = stories[story];
                double open = y <= s[1] ? hw : hw - 0.65 * (y - s[1]) - (y == s[2] ? 0.2 : 0);
                if (y >= s[0] && y <= s[2] && w < open) {
                    // Bruestung in den Obergeschossen
                    if (story > 0 && y == s[0] && outer) m = CHNB; else continue;
                } else if (y > s[1] && y <= s[2] + 1 && w < hw + 0.95 - (y == s[2] + 1 ? 1.0 : 0)) {
                    m = RNB;                                              // roter Bogen
                } else if (y == s[2] + (story == 2 ? 1 : 1) + 1 && story < 2 || (story == 2 && y == 28)) {
                    m = PB;                                               // Gebaelk
                }
                if (y == 10 || y == 20 || y == 29) m = outer ? PBB : m;
                if (pilaster && y <= 29) m = (y == 9 || y == 19 || y == 28) ? CHPB : (y == 10 || y == 20 || y == 29) ? PB : PBAS;
            } else {
                // Attika: Wand mit Pilastern, kleine Fenster in jeder zweiten Achse
                if (bay % 2 == 0 && w < 0.85 && (y == 32 || y == 33)) continue;
                if (bay % 2 == 1 && outer && w < 1.3 && y >= 31 && y <= 34) m = RNB;   // rote Felder
                if (pilaster) m = y == 35 ? CHPB : PB;
                if (y == 36) m = outer ? PBB : PB;
                if (y == 30) m = PB;
            }
            p(x, y, z, m);
        }
        // Dornenkrone auf der Mauerkrone
        if (outer && Math.abs(f) > 0.455) {
            int n = 2 + (int) (hash(bay, 2, f > 0 ? 1 : 0, 10) * 2.99);
            for (int y = 37; y < 37 + n; y++) p(x, y, z, SPIKE);
        } else if (outer && bay % 2 == 0 && w < 0.5) {
            p(x, 37, z, PB);
        }
    }

    private void arenaFloor() {
        for (int x = -41; x <= 41; x++) {
            for (int z = -26; z <= 26; z++) {
                if (ringDistance(x, z) >= 0) continue;
                double n = noise(x * 0.16, z * 0.16, 11), h = hash(x, 0, z, 12);
                String m = n > 0.72 ? pick(h, SB, 60, BS, 40) : n < 0.24 ? pick(h, RACK, 55, SOIL, 45)
                        : pick(h, SOIL, 78, mc("soul_sand"), 0, RACK, 10, SB, 6, mc("gravel"), 6);
                p(x, 0, z, m);
            }
        }
    }

    /** Abstand vom Rand des Lavasees nach aussen (negativ = im See). */
    private static double pitDistance(int x, int z) {
        if (sq(x / PIT_A) + sq(z / PIT_B) < 1) return -1;
        double lo = 0, hi = 60;
        for (int i = 0; i < 30; i++) {
            double m = (lo + hi) / 2;
            if (sq(x / (PIT_A + m)) + sq(z / (PIT_B + m)) > 1) lo = m; else hi = m;
        }
        return (lo + hi) / 2;
    }

    /**
     * SH6: Lavaloch in der Mitte. Der See (17 x 11) liegt drei Bloecke unter dem Boden; darum drei Stufen, ueber die
     * man im Notfall wieder hinauskommt (0.50.1), oben ein Rand aus Magma.
     */
    private void pit() {
        for (int x = -20; x <= 20; x++) {
            for (int z = -17; z <= 17; z++) {
                double pd = pitDistance(x, z);
                double h = hash(x, 0, z, 13);
                if (pd < 0) {
                    for (int y = 0; y >= -2; y--) del(x, y, z);
                    for (int y = -3; y >= -5; y--) p(x, y, z, LAVA);
                    p(x, -6, z, h < 0.5 ? MAGMA : BS);
                    p(x, -7, z, BS);
                } else if (pd < 3.9) {
                    int top = pd < 1.3 ? -3 : pd < 2.6 ? -2 : -1;        // Stufen: je eine hoeher
                    for (int y = 0; y > top; y--) del(x, y, z);
                    for (int y = top; y >= -7; y--) {
                        p(x, y, z, y == top ? pick(hash(x, y, z, 13), BS, 46, SB, 26, BASALT, 14, MAGMA, 14)
                                : pick(hash(x, y, z, 13), BS, 60, SB, 25, MAGMA, 15));
                    }
                } else if (pd < 5.4) {
                    p(x, 0, z, pick(h, MAGMA, 50, BS, 28, SB, 22));       // Rand oben
                } else if (pd < 7.5 + 2 * noise(x * 0.4, z * 0.4, 14)) {
                    if (h < 0.7) p(x, 0, z, pick(hash(x, 1, z, 13), BS, 45, SB, 25, MAGMA, 10, RACK, 20));
                }
            }
        }
    }

    // ------------------------------------------------------------------ 0.68: Saeulen in der Arena

    /** Eine Basaltsaeule in der Arena: Mitte, Radius, Hoehe (Bloecke ueber dem Boden). */
    public record Pillar(int x, int z, double radius, int height) {}

    /**
     * 0.68 (Wunsch 04.12.2026): 6-8 Basaltsaeulen wie draussen in der Hoelle, aber klein (Radius 1,2-1,6) und niedrig
     * (7-10 Bloecke, 0.68.1), zufaellig nach dem Weltseed. Frei bleiben: der Streifen vom Haupttor bis zum Thron (Blick auf
     * Satan), das Lavaloch mit Rand, die Reihen der Wellen links und rechts, die Zugaenge der Seitentore und ein Rand
     * an der Podiumsmauer. Satan zerstoert sie mit seinen Angriffen (ausser Feuerstrahl und Beschwoerung), bei seinem
     * Tod zerbersten alle.
     */
    public static List<Pillar> arenaPillarPlan(long seed) {
        java.util.Random r = new java.util.Random(seed * 0x5DEECE66DL + 0x0F0E_68L);
        int count = 6 + r.nextInt(3);
        List<Pillar> out = new ArrayList<>();
        for (int attempt = 0; attempt < 4000 && out.size() < count; attempt++) {
            boolean east = (out.size() % 2 == 0) == (seed % 2 == 0);        // abwechselnd links und rechts
            int x = (east ? 1 : -1) * (9 + r.nextInt(28));
            int z = -22 + r.nextInt(45);
            if (!pillarSpotOk(x, z)) continue;
            boolean near = false;
            for (Pillar o : out) if (Math.hypot(o.x() - x, o.z() - z) < 11) near = true;
            if (near) continue;
            double radius = r.nextDouble() < 0.5 ? 1.2 : 1.6;
            out.add(new Pillar(x, z, radius, 7 + r.nextInt(4)));                // 0.68.1: hoeher (7-10)
        }
        return out;
    }

    private static boolean pillarSpotOk(int x, int z) {
        if (ringDistance(x, z) > -6) return false;                        // Abstand zur Podiumsmauer
        if (Math.abs(x) < 9) return false;                                // Blick vom Haupttor auf den Thron
        if (pitDistance(x, z) < 7) return false;                          // Lavaloch und Stufen
        if (Math.abs(Math.abs(x) - 24) < 3 && Math.abs(z) < 17) return false;   // Reihen der Wellen
        if (Math.abs(z) < 6 && Math.abs(x) > 28) return false;            // Zugang der Seitentore
        return true;
    }

    private void arenaPillars(long seed) {
        int n = 0;
        for (Pillar pl : arenaPillarPlan(seed)) {
            n++;
            int reach = (int) Math.ceil(pl.radius()) + 2;
            for (int x = pl.x() - reach; x <= pl.x() + reach; x++) {
                for (int z = pl.z() - reach; z <= pl.z() + reach; z++) {
                    double d = Math.hypot(x - pl.x(), z - pl.z());
                    if (d <= pl.radius()) {
                        double ragged = d / Math.max(0.5, pl.radius());
                        int h = Math.max(3, (int) Math.round(pl.height() * (1.0 - 0.35 * ragged * ragged) - hash(x, 5, z, 60 + n) * 2));
                        for (int y = 1; y <= h; y++) {
                            p(x, y, z, y == h ? PBAS : (y + x * 3 + z) % 9 == 0 ? BS : BASALT);
                        }
                    } else if (d <= pl.radius() + 1.8 && hash(x, 1, z, 70 + n) < 0.22) {
                        // ein paar Brocken am Fuss, nur eine Lage (man kommt ueberall heraus)
                        p(x, 1, z, pick(hash(x, 2, z, 71), mc("blackstone_slab"), 40, mc("cobbled_deepslate_slab"), 25, BASALT, 20, BS, 15));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Kampfspuren

    private boolean guarded(int x, int z) {
        // Thron und Tore bleiben heil
        if (Math.abs(x) <= 16 && z < -18 && z > -48) return true;
        if (Math.abs(x) <= 10 && z > 20) return true;
        return Math.abs(z) <= 10 && Math.abs(x) > 34;
    }

    private void damage() {
        vomitoria();
        // Umlauf, Ringabstand, Hoehe, Radius, Einsturz darueber
        double[][] big = {
                {0.885, 25.5, 31, 7.5, 1},      // Nordosten: Attika und Galerie weggerissen
                {0.370, 25.0, 22, 6.0, 1},      // Suedwesten: Bresche bis ins 2. Geschoss
                {0.620, 26.0, 14, 4.0, 0},      // Nordwesten: Loch in der Fassade
                {0.120, 13.0, 17, 4.5, 0},      // Suedosten: Keulenschlag im 2. Rang
                {0.560, 6.0, 9, 3.4, 0},        // Westen: Einschlag im 1. Rang
                {0.185, 23.0, 33, 5.0, 1},      // Suedosten: Galeriedach eingestuerzt
        };
        for (double[] c : big) crater(c[0], c[1], c[2], c[3], c[4] > 0, (int) (c[0] * 1000));
        for (int i = 0; i < 14; i++) {                                   // Feuerball-Narben
            double s = hash(i, 0, 0, 20), d = hash(i, 1, 0, 20) < 0.55 ? 26.4 : 4 + hash(i, 2, 0, 20) * 15;
            double y = d > 25 ? 4 + hash(i, 3, 0, 20) * 30 : cavea((int) d) + 0.5;
            crater(s, d, y, 1.5 + hash(i, 4, 0, 20) * 1.1, false, 100 + i);
        }
        int[][] floor = {{-22, 9}, {17, -12}, {27, 6}, {-9, -15}, {-30, -4}};
        for (int[] c : floor) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double r = Math.hypot(dx, dz);
                    int x = c[0] + dx, z = c[1] + dz;
                    if (r > 2.2 + hash(x, 0, z, 21) || !inArena(x, z)) continue;
                    p(x, 0, z, pick(hash(x, 2, z, 21), BS, 50, SB, 25, MAGMA, r < 1.2 ? 40 : 6, COB, 15));
                }
            }
        }
    }

    private void crater(double s, double d, double cy, double r, boolean collapse, int salt) {
        double[] c = ringPoint(s, d);
        int cx = (int) Math.round(c[0]), cz = (int) Math.round(c[1]);
        if (guarded(cx, cz)) return;
        int reach = (int) Math.ceil(r + 3);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                if (guarded(x, z) || Math.abs(x) > R || Math.abs(z) > R) continue;
                double hd = Math.hypot(x - c[0], z - c[1]);
                double rr = r * (0.8 + 0.45 * noise(x * 0.45 + salt, z * 0.45, 22));
                for (int y = 1; y <= 40; y++) {
                    if (!solid(x, y, z)) continue;
                    double dist = Math.sqrt(hd * hd + sq(y - cy));
                    double ry = rr * (0.85 + 0.3 * hash(x, y, z, 23));
                    boolean gone = dist < ry || (collapse && y > cy && hd < rr * 0.78 + 0.12 * (y - cy));
                    if (gone) {
                        del(x, y, z);
                    } else if (dist < ry + 1.7 || (collapse && y > cy && hd < rr * 0.78 + 0.12 * (y - cy) + 1.3)) {
                        double h = hash(x, y, z, 24);
                        if (h < 0.07) p(x, y, z, MAGMA);
                        else if (h < 0.34) p(x, y, z, CPBB);
                        else if (h < 0.58) p(x, y, z, BS);
                        else if (h < 0.72) p(x, y, z, COB);
                    }
                }
            }
        }
        // Schutt: faellt auf die naechste Flaeche darunter
        int n = (int) (r * r * 2.2);
        for (int i = 0; i < n; i++) {
            double a = hash(i, salt, 0, 25) * Math.PI * 2, rad = (r + 3.5) * Math.sqrt(hash(i, salt, 1, 25));
            int x = (int) Math.round(c[0] + Math.cos(a) * rad), z = (int) Math.round(c[1] + Math.sin(a) * rad);
            if (guarded(x, z)) continue;
            int y = (int) cy + 2;
            while (y > 0 && !solid(x, y, z)) y--;
            if (!solid(x, y, z) || y >= 38 || get(x, y, z).contains("lantern") || get(x, y, z).contains("fire")) continue;
            int pile = 1 + (int) (hash(i, salt, 2, 25) * (rad < r ? 2.6 : 1.4));
            for (int k = 1; k <= pile; k++) {
                if (solid(x, y + k, z)) break;
                String m = pick(hash(x, y + k, z, 26), COB, 30, BS, 30, CNB, 12, CDB, 14, SB, 14);
                if (k == pile && hash(x, y, z, 27) < 0.45) m = mc(hash(x, k, z, 27) < 0.5 ? "cobbled_deepslate_slab" : "blackstone_slab");
                p(x, y + k, z, m);
            }
        }
    }

    // ------------------------------------------------------------------ SH7: Thron Satans

    private static final int[][] SKULL = {
            {0, 1, 0, 1, 0, 1, 0},
            {1, 1, 1, 0, 1, 1, 1},
            {1, 2, 2, 1, 2, 2, 1},
            {1, 2, 2, 1, 2, 2, 1},
            {1, 1, 1, 1, 1, 1, 1},
            {0, 1, 1, 1, 1, 1, 0},
    };

    private int[] throne() {
        Frame f = new Frame(0, -26, 1, 0, 0, -1);
        // Platz schaffen: Raenge und Podium auf 27 Bloecken Breite herausnehmen
        for (int u = -13; u <= 13; u++) {
            for (int v = -4; v <= 16; v++) {
                for (int y = 1; y <= 44; y++) ldel(f, u, y, v);
            }
        }
        for (int u = -13; u <= 13; u++) {
            int au = Math.abs(u);
            for (int v = -4; v <= 16; v++) {
                if (au >= 12) {                                          // Wangenmauern, treppen mit den Raengen
                    if (v < 0) continue;
                    int h = cavea(Math.min(v, 20)) + 2;
                    for (int y = 1; y <= h; y++) lp(f, u, y, v, y == h ? RNB : hash(u, y, v, 30) < 0.15 ? CPBB : PBB);
                    if (v % 4 == 0 && au == 12) lp(f, u, h + 1, v, PB);
                    continue;
                }
                if (v >= 13) {                                           // Rueckwand
                    for (int y = 1; y <= 24; y++) {
                        String m = pick(hash(u, y, v, 31), PBB, 50, CPBB, 12, DB, 20, BS, 18);
                        if (v == 13 && (y == 8 || y == 24)) m = RNB;
                        lp(f, u, y, v, m);
                    }
                    if (v == 13 && u % 2 == 0) lp(f, u, 25, v, PB);
                    continue;
                }
                if (v < 0 && au > 11 + v) continue;                      // Bastion mit abgeschraegten Ecken
                boolean front = v == -4 || (v < 0 && au == 11 + v);
                for (int y = 1; y <= 5; y++) {
                    String m = front ? (y == 5 ? RNB : y == 3 ? (au % 2 == 0 ? GILD : CHPB) : PBB) : fill(u, y, v);
                    lp(f, u, y, v, m);
                }
                if (!front) lp(f, u, 5, v, au <= 1 && v <= 5 ? RNB : (u + v) % 2 == 0 ? PB : PD);
            }
        }
        // Stufenpodest
        for (int u = -8; u <= 8; u++) {
            for (int v = 3; v <= 12; v++) {
                lp(f, u, 6, v, Math.abs(u) == 8 || v == 3 ? NB : RNB);
                if (Math.abs(u) <= 7 && v >= 4) lp(f, u, 7, v, Math.abs(u) == 7 || v == 4 ? CHNB : NB);
            }
        }
        // Sitz (SH11, 0.51: auf Satans Mass): 3 breit, 3 tief bis an die Lehne, Hoehe 2 ueber dem Podest.
        // Satan sitzt zurueckgelehnt, die gefalteten Fluegel liegen zwischen Ruecken und Lehne.
        for (int u = -1; u <= 1; u++) {
            for (int v = 8; v <= 10; v++) {
                lp(f, u, 8, v, v == 8 ? GILD : PB);
                lp(f, u, 9, v, v == 8 ? PB : WART);
            }
        }
        // Armlehnen: je ein Block breit direkt neben dem Sitz, Oberkante 4 ueber dem Podest (dort liegen Satans Arme)
        for (int s = -1; s <= 1; s += 2) {
            for (int v = 8; v <= 10; v++) {
                for (int y = 8; y <= 11; y++) lp(f, s * 2, y, v, y == 11 ? CHPB : v == 8 ? PB : PBB);
            }
        }
        // Lehne: 11 breit, 2 dick, bis 26/27 hoch, mit Schaedel aus Knochen und roten Augen
        int[] rise = {3, 2, 0, 0, 2, 4};
        for (int u = -5; u <= 5; u++) {
            int au = Math.abs(u), top = 23 + rise[au];
            for (int v = 11; v <= 12; v++) {
                for (int y = 8; y <= top; y++) {
                    String m = au == 5 ? PBAS : au <= 1 ? RNB : hash(u, y, v, 32) < 0.12 ? CPBB : PB;
                    if (y == top) m = au == 5 || au == 0 ? GILD : CHPB;
                    lp(f, u, y, v, m);
                }
            }
            if (au <= 3) {
                for (int r = 0; r < 6; r++) {
                    int c = SKULL[r][u + 3];
                    if (c > 0) lp(f, u, 16 + r, 11, c == 2 ? EYE : BONE);
                    else lp(f, u, 16 + r, 11, PB);
                }
            }
        }
        // Hoerner aus Knochen
        int[][] horn = {{6, 24}, {6, 25}, {7, 26}, {7, 27}, {8, 28}, {8, 29}, {8, 30}, {7, 31}, {7, 32}, {6, 33}};
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < horn.length; i++) {
                lp(f, s * horn[i][0], horn[i][1], 12, BONE);
                if (i < 6) lp(f, s * horn[i][0], horn[i][1], 11, BONE);
                if (i < 3) lp(f, s * (horn[i][0] + 1), horn[i][1], 12, BONE);
            }
        }
        // vier Saeulen mit Feuerschalen, dazwischen rote Tuecher
        for (int s = -1; s <= 1; s += 2) {
            for (int cv : new int[]{1, 9}) {
                for (int du = -1; du <= 1; du++) {
                    for (int dv = -1; dv <= 1; dv++) {
                        lp(f, s * 10 + du, 6, cv + dv, PB);
                        for (int y = 7; y <= 19; y++) lp(f, s * 10 + du, y, cv + dv, y == 7 || y == 19 ? CHPB : PBAS);
                        lp(f, s * 10 + du, 20, cv + dv, PB);
                    }
                }
                for (int du = -2; du <= 2; du++) {
                    for (int dv = -2; dv <= 2; dv++) {
                        if (Math.max(Math.abs(du), Math.abs(dv)) == 2 && Math.abs(du) != Math.abs(dv)) lp(f, s * 10 + du, 20, cv + dv, TOPSLAB);
                    }
                }
                bowl(f, s * 10, 21, cv, true);
            }
            for (int v = 3; v <= 7; v++) {
                lp(f, s * 10, 19, v, NB);
                int len = 7 + (int) (hash(s, 0, v, 33) * 2.5);
                for (int y = 18; y > 18 - len; y--) lp(f, s * 10, y, v, y == 18 - len + 1 ? WART : CLOTH);
            }
            // grosse Feuerschalen vorn auf der Bastion, Lavakessel am Podest
            lp(f, s * 6, 6, -2, PB);
            bowl(f, s * 6, 7, -2, true);
            lp(f, s * 9, 6, 5, CAULDRON);
            lp(f, s * 2, 6, 1, CAULDRON);
            // Banner an der Rueckwand
            for (int u = 7; u <= 9; u++) {
                lp(f, s * u, 23, 12, NB);
                int len = 11 - (u == 8 ? 0 : 1);
                for (int y = 22; y > 22 - len; y--) lp(f, s * u, y, 12, y == 22 - len + 1 ? WART : u == 8 && y % 4 == 0 ? BONE : CLOTH);
            }
        }
        return new int[]{f.x(0, 9), 9, f.z(0, 9)};
    }

    /** Feuerschale: Netherrack mit Feuer, darum ein Kranz aus oberen Stufen. */
    private void bowl(Frame f, int u, int y, int v, boolean big) {
        lp(f, u, y, v, RACK);
        lp(f, u, y + 1, v, FIRE);
        if (!big) return;
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) lp(f, u + o[0], y, v + o[1], TOPSLAB);
    }

    // ------------------------------------------------------------------ Tore, Statuenwege (SH8)

    private static boolean tunnel(int au, int y) {
        return y >= 1 && ((au <= 3 && y <= 6) || (au <= 2 && y == 7) || (au <= 1 && y == 8));
    }

    private void gate(Frame f, int index, List<StatueSpot> statues, List<int[]> gateCells, List<int[]> doors) {
        // Torbau zur Arena: Block ueber Podium und 1. Rang, oben eine Plattform
        for (int u = -6; u <= 6; u++) {
            int au = Math.abs(u);
            for (int v = 0; v <= 9; v++) {
                for (int y = 1; y <= 44; y++) ldel(f, u, y, v);
                boolean rim = au == 6 || v == 0;
                for (int y = 1; y <= 11; y++) {
                    String m = rim ? (hash(u, y, v, 40) < 0.14 ? CPBB : PBB) : fill(u, y, v);
                    if (v == 0) {
                        if (au == 4 || au == 5) m = y == 9 ? CHPB : PBAS;
                        if (y == 10) m = au % 2 == 0 ? CHPB : GILD;
                        if (y == 11) m = RNB;
                    }
                    lp(f, u, y, v, m);
                }
                lp(f, u, 11, v, rim ? RNB : (u + v) % 2 == 0 ? PB : PD);
                if (rim && (u + v) % 2 == 0) lp(f, u, 12, v, NB);
            }
        }
        bowl(f, -5, 12, 1, false);
        bowl(f, 5, 12, 1, false);
        // Tunnel durch den ganzen Ring
        for (int v = -1; v <= 29; v++) {
            boolean crossing = v >= 21 && v <= 24;
            for (int u = -4; u <= 4; u++) {
                int au = Math.abs(u);
                for (int y = 1; y <= 9; y++) {
                    if (tunnel(au, y)) {
                        if (v >= 0) ldel(f, u, y, v);
                    } else if (v >= 0 && !crossing && (tunnel(au - 1, y) || tunnel(au, y - 1))) {
                        boolean arch = y >= 7 && (v % 4 == 0 || v == 0);
                        lp(f, u, y, v, arch || (v == 0 && y > 5) ? RNB : hash(u, y, v, 41) < 0.14 ? CPBB : PBB);
                    }
                }
                if (v >= 0 && au <= 3) lp(f, u, 0, v, u == 0 ? RNB : hash(u, 0, v, 42) < 0.2 ? CPBB : PBB);
            }
        }
        for (int u = -3; u <= 3; u++) {
            for (int y = 1; y <= 8; y++) {
                if (!tunnel(Math.abs(u), y)) continue;
                int along = f.ux() != 0 ? 1 : 0;
                gateCells.add(new int[]{f.x(u, 1), y, f.z(u, 1), along});
                doors.add(new int[]{f.x(u, DOOR_V), y, f.z(u, DOOR_V), along});
            }
        }
        // Portal aussen: Vorbau mit Giebel, Saeulen, Feuerschalen
        for (int v = 27; v <= 29; v++) {
            for (int u = -7; u <= 7; u++) {
                int au = Math.abs(u);
                for (int y = 1; y <= 17; y++) {
                    if (tunnel(au, y)) continue;
                    String m = null;
                    if (au <= 6 && y <= 11) {
                        m = au >= 4 ? (v == 29 && au == 5 ? (y == 11 ? CHPB : PBAS) : PBB) : (y == 9 && au == 0 ? GILD : y >= 7 && y <= 9 ? RNB : PBB);
                        if (au <= 3 && y <= 8 && !tunnel(au - 1, y) && !tunnel(au, y - 1) && y < 9) m = PBB;
                    } else if (y == 12) {
                        m = PB;
                    } else if (y >= 13 && au <= 7 - 2 * (y - 12) + 1) {
                        m = au >= 7 - 2 * (y - 12) ? PB : v == 29 ? RNB : NB;
                    }
                    if (m != null) lp(f, u, y, v, m);
                }
                lp(f, u, 0, v, paving(f.x(u, v), f.z(u, v)));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            lp(f, s * 9, 1, 30, PBB);
            lp(f, s * 9, 2, 30, CHPB);
            bowl(f, s * 9, 3, 30, true);
        }
        // Statuenweg: 3 Sockel links, 3 rechts
        for (int v = 30; v <= 30 + PATH_LEN; v++) {
            for (int u = -11; u <= 11; u++) {
                int au = Math.abs(u), x = f.x(u, v), z = f.z(u, v);
                if (au <= 3) lp(f, u, 0, v, u == 0 && v % 2 == 0 ? RNB : pick(hash(x, 0, z, 43), PBB, 50, CPBB, 18, BS, 16, NB, 16));
                else if (au == 4) lp(f, u, 0, v, RNB);
                else if (au <= 11 - Math.max(0, v - (22 + PATH_LEN)) * 0.5
                        && hash(x, 0, z, 44) < 0.9 - 0.09 * (au - 5)) lp(f, u, 0, v, paving(x, z));
            }
        }
        int n = 0;
        for (int v : new int[]{36, 46, 56}) {
            for (int s = -1; s <= 1; s += 2) {
                for (int du = -1; du <= 1; du++) {
                    for (int dv = -1; dv <= 1; dv++) {
                        lp(f, s * 8 + du, 1, v + dv, PBB);
                        lp(f, s * 8 + du, 2, v + dv, du == 0 && dv == 0 ? PB : du == 0 || dv == 0 ? CHPB : RNB);
                    }
                }
                int x = f.x(s * 8, v), z = f.z(s * 8, v);
                double dx = f.x(0, v) - x, dz = f.z(0, v) - z;
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                statues.add(new StatueSpot(x + 0.5, 3, z + 0.5, yaw, index * 6 + n++));
            }
        }
        for (int v : new int[]{41, 51}) {
            for (int s = -1; s <= 1; s += 2) {
                lp(f, s * 8, 1, v, PB);
                bowl(f, s * 8, 2, v, true);
            }
        }
    }
}
