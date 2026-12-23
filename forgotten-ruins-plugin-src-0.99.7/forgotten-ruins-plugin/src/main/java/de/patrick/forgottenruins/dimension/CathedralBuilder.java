package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;

import static de.patrick.forgottenruins.dimension.terrain.CathedralPlan.*;

/**
 * Plant die gotische Kathedrale in der Mitte einer Dimension auf dem Grundriss aus {@link CathedralPlan}
 * (lateinisches Kreuz nach Amiens, Chartres, Laon). Zeichnet zuerst in eine interne 3D-Karte, damit Fenster,
 * Portale und Nischen aus dem Mauerwerk geschnitten werden koennen, und gibt dann nur die festen Bloecke an eine
 * {@link Sink} aus. Das Gelaende ebnet der {@link CathedralManager} vorher ein.
 *
 * <p>Hoehen (ueber dem Fussboden F): Arkaden bis 15, Triforium 18-21, Obergaden-Fenster 23-34, Mauerkrone 36,
 * Gewoelbescheitel 40, Dachfirst 55, Vierungsturm 72, Westtuerme 70 plus Helm bzw. Dornenkrone bis rund 106.
 */
public final class CathedralBuilder {

    /** Stand des Bauplans. Aeltere Kathedralen werden beim Start neu gebaut. */
    public static final int VERSION = 18;         // 0.60.1: 16 Chorplaetze; 0.59.9: Orgel mit Bannern, Bannermuster und Gemaelde (extras.txt); 0.59.8: Saeulen rechts bis zum Boden, Gitter am Sarg, Altar, Plattform-Deko; 0.59.7: Altar, Sarg, Beichtstuhl, Teppiche, Querhaus-Saeulen mit Plattformen, Baenke Schwarzeiche; 0.59.6: Patricks Umbauten als Vorlage, Statuen in den Arkaden; 0.59.5: Treppe um den Pfeiler, geschlossene Wendeltreppen; 0.59.4: Treppen, Wendeltreppen, Radleuchter, weniger Leuchter; 0.59.3: Balkon-Varianten mit Gold-/Quarzmauern; 0.59.2: Balkone offen und tiefer; 0.59.1: Eckbalkone an der Vierung, hoehere Leuchter; 0.59: ein Innenraum ohne Lettner, Balkone, Chor-Empore, Baenke (AR1, AR2, AR8, AR9)
    /** Die Kathedrale steht auf einem Sockel: Fussboden so viele Bloecke ueber dem Gelaende. */
    public static final int PLINTH = 3;

    /** Ziel fuer die Bloecke. */
    public interface Sink {
        void set(int x, int y, int z, Material m);
        void data(int x, int y, int z, String blockData);
    }

    /** Eine Statue: Standpunkt (Fuesse), Blickrichtung, Variante, Pose. */
    public record StatueSpot(double x, double y, double z, float yaw, int variant, int pose) {}

    /** Wasser- bzw. Lavaquelle, die nach dem Bau gesetzt wird (damit sie fliesst). */
    public record Spring(int x, int y, int z, boolean lava) {}

    /**
     * H5: eine Zelle eines Kathedralentors. {@code alongX}: das Tor liegt quer zur z-Achse (Gitter verbindet Ost/West),
     * sonst quer zur x-Achse (Nord/Sued). {@code open}: Block, wenn das Tor offen ist (Luft oder Teppich).
     */
    public record DoorCell(int x, int y, int z, boolean alongX, String open) {}

    /**
     * Ergebnis: Fussbodenhoehe, Torzellen (seit 0.59 im Himmel leer: die Kathedralentore sind die Arenatore), Statuen,
     * Quellen, Kathedralentore. {@code balconies}/{@code choir}: Standplaetze fuer Uriel- bzw. Gabriel-Engel (AR1, AR2;
     * Fuesse, Blick zur Mitte bzw. zum Altar); im Kolosseum leer.
     */
    public record Result(int floor, List<int[]> gateCells, String gateBlock, List<StatueSpot> statues, List<Spring> springs,
                         List<DoorCell> doors, String doorEW, String doorNS, List<StatueSpot> balconies, List<StatueSpot> choir) {
        public Result(int floor, List<int[]> gateCells, String gateBlock, List<StatueSpot> statues, List<Spring> springs,
                      List<DoorCell> doors, String doorEW, String doorNS) {
            this(floor, gateCells, gateBlock, statues, springs, doors, doorEW, doorNS, List.of(), List.of());
        }
    }

    // =====================================================================
    // Stil
    // =====================================================================

    private static final class Style {
        boolean heaven;
        Material[] ashlar;        // Mauerwerk (gemischt)
        Material dressed, smooth, column, carved, roof, ridge, accent, vault, rib, boss, star, stripe, floor, floor2, floorLine, glow;
        Material[] glass;
        Material glassBg, glassRing, glassCenter, glassMid;     // Farben der Fenstermuster
        // Garten
        Material lawn, lawnAlt, path, pathEdge, pathInlay, fluid, rim, soil;
        Object hedge, hedgeAccent, flowerA, flowerB, flowerC, flowerD, bandA, bandB;
        String stairs, slab, wall, shaft, pew, carpet, carpetEdge, gate, bars, barsNS, lantern, standLantern, light, candle, chain,
                roofStairs, ribStairs;
    }

    private static Style style(DimensionKind kind) {
        Style s = new Style();
        s.chain = "minecraft:iron_chain[axis=y]";
        if (kind == DimensionKind.HEAVEN) {
            s.heaven = true;
            s.ashlar = new Material[]{Material.CALCITE, Material.CALCITE, Material.CALCITE, Material.QUARTZ_BRICKS, Material.SMOOTH_QUARTZ};
            s.dressed = Material.QUARTZ_BRICKS;
            s.smooth = Material.SMOOTH_QUARTZ;
            s.column = Material.QUARTZ_PILLAR;
            s.carved = Material.CHISELED_QUARTZ_BLOCK;
            s.roof = Material.OXIDIZED_CUT_COPPER;              // gruene Kupferdaecher wie bei echten Kathedralen
            s.roofStairs = "minecraft:oxidized_cut_copper_stairs";
            s.ridge = Material.GOLD_BLOCK;
            s.accent = Material.GOLD_BLOCK;
            s.vault = Material.LIGHT_BLUE_CONCRETE;             // Himmelsgewoelbe
            s.rib = Material.SMOOTH_QUARTZ;
            s.ribStairs = "minecraft:smooth_quartz_stairs";
            s.boss = Material.GOLD_BLOCK;
            s.star = Material.GLOWSTONE;                        // goldene Sterne, die leuchten
            s.stripe = null;
            s.floor = Material.SMOOTH_QUARTZ;
            s.floor2 = Material.CALCITE;
            s.floorLine = Material.WHITE_GLAZED_TERRACOTTA;
            s.glow = Material.GLOWSTONE;
            s.glass = new Material[]{Material.LIGHT_BLUE_STAINED_GLASS, Material.YELLOW_STAINED_GLASS, Material.WHITE_STAINED_GLASS, Material.MAGENTA_STAINED_GLASS};
            s.glassBg = Material.LIGHT_BLUE_STAINED_GLASS;
            s.glassRing = Material.YELLOW_STAINED_GLASS;
            s.glassCenter = Material.WHITE_STAINED_GLASS;
            s.glassMid = Material.MAGENTA_STAINED_GLASS;
            s.stairs = "minecraft:quartz_stairs";
            s.slab = "minecraft:quartz_slab[type=bottom]";
            s.wall = "minecraft:diorite_wall";
            s.shaft = "minecraft:diorite_wall[up=true]";
            s.pew = "minecraft:dark_oak_stairs";
            s.carpet = "minecraft:white_carpet";
            s.carpetEdge = "minecraft:yellow_carpet";
            s.gate = "minecraft:white_stained_glass_pane[east=true,west=true]";
            s.bars = "minecraft:white_stained_glass_pane[east=true,west=true]";
            s.barsNS = "minecraft:white_stained_glass_pane[north=true,south=true]";
            s.lantern = "minecraft:lantern[hanging=true]";
            s.standLantern = "minecraft:lantern[hanging=false]";
            s.light = "minecraft:light[level=15]";
            s.candle = "minecraft:white_candle";
            s.lawn = Material.GRASS_BLOCK;
            s.lawnAlt = Material.MOSS_BLOCK;
            s.soil = Material.DIRT;
            s.path = Material.CALCITE;
            s.pathEdge = Material.SMOOTH_QUARTZ;
            s.pathInlay = Material.QUARTZ_BRICKS;
            s.fluid = Material.WATER;
            s.rim = Material.QUARTZ_BRICKS;
            s.hedge = "minecraft:oak_leaves[persistent=true]";
            s.hedgeAccent = "minecraft:flowering_azalea_leaves[persistent=true]";
            s.flowerA = Material.WHITE_TULIP;
            s.flowerB = Material.PINK_TULIP;
            s.flowerC = Material.ALLIUM;
            s.flowerD = Material.CORNFLOWER;
            s.bandA = Material.PINK_TULIP;
            s.bandB = Material.LILY_OF_THE_VALLEY;
        } else {
            s.ashlar = new Material[]{Material.BLACKSTONE, Material.BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS,
                    Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, Material.DEEPSLATE_BRICKS};
            s.dressed = Material.DEEPSLATE_BRICKS;
            s.smooth = Material.POLISHED_BLACKSTONE;
            s.column = Material.POLISHED_BASALT;
            s.carved = Material.CHISELED_POLISHED_BLACKSTONE;
            s.roof = Material.DEEPSLATE_TILES;
            s.roofStairs = "minecraft:deepslate_tile_stairs";
            s.ridge = Material.CRYING_OBSIDIAN;
            s.accent = Material.CRYING_OBSIDIAN;
            s.vault = Material.BLACK_CONCRETE;
            s.rib = Material.RED_NETHER_BRICKS;                 // rote Gurtboegen und Rippen auf schwarzem Gewoelbe
            s.ribStairs = "minecraft:red_nether_brick_stairs";
            s.boss = Material.CRYING_OBSIDIAN;
            s.star = Material.SHROOMLIGHT;                      // Glutpunkte, die leuchten
            s.stripe = Material.RED_NETHER_BRICKS;              // gestreifte Pfeiler (wie in Siena)
            s.floor = Material.POLISHED_BLACKSTONE;
            s.floor2 = Material.BLACK_CONCRETE;
            s.floorLine = Material.RED_NETHER_BRICKS;
            s.glow = Material.SHROOMLIGHT;
            s.glass = new Material[]{Material.RED_STAINED_GLASS, Material.ORANGE_STAINED_GLASS, Material.RED_STAINED_GLASS, Material.BLACK_STAINED_GLASS};
            s.glassBg = Material.RED_STAINED_GLASS;
            s.glassRing = Material.ORANGE_STAINED_GLASS;
            s.glassCenter = Material.YELLOW_STAINED_GLASS;
            s.glassMid = Material.BLACK_STAINED_GLASS;
            s.stairs = "minecraft:polished_blackstone_brick_stairs";
            s.slab = "minecraft:polished_blackstone_brick_slab[type=bottom]";
            s.wall = "minecraft:polished_blackstone_brick_wall";
            s.shaft = "minecraft:polished_blackstone_wall[up=true]";
            s.pew = "minecraft:crimson_stairs";
            s.carpet = "minecraft:red_carpet";
            s.carpetEdge = "minecraft:black_carpet";
            s.gate = "minecraft:iron_bars[east=true,west=true]";
            s.bars = "minecraft:iron_bars[east=true,west=true]";
            s.barsNS = "minecraft:iron_bars[north=true,south=true]";
            s.lantern = "minecraft:soul_lantern[hanging=true]";
            s.standLantern = "minecraft:soul_lantern[hanging=false]";
            s.light = "minecraft:light[level=13]";
            s.candle = "minecraft:red_candle";
            s.lawn = Material.CRIMSON_NYLIUM;
            s.lawnAlt = Material.WARPED_NYLIUM;
            s.soil = Material.NETHERRACK;
            s.path = Material.POLISHED_BLACKSTONE;
            s.pathEdge = Material.POLISHED_BLACKSTONE_BRICKS;
            s.pathInlay = Material.RED_NETHER_BRICKS;
            s.fluid = Material.LAVA;
            s.rim = Material.POLISHED_BLACKSTONE_BRICKS;
            s.hedge = Material.NETHER_WART_BLOCK;
            s.hedgeAccent = Material.SHROOMLIGHT;
            s.flowerA = Material.CRIMSON_FUNGUS;
            s.flowerB = Material.CRIMSON_ROOTS;
            s.flowerC = Material.NETHER_SPROUTS;
            s.flowerD = Material.WARPED_ROOTS;
            s.bandA = Material.CRIMSON_ROOTS;
            s.bandB = Material.WARPED_FUNGUS;
        }
        return s;
    }

    // =====================================================================
    // 3D-Karte
    // =====================================================================

    private static final Object AIR = Material.AIR;

    private final Map<Long, Object> grid = new HashMap<>(1 << 20);
    private final Style st;
    private final int fl;

    private CathedralBuilder(Style st, int fl) {
        this.st = st;
        this.fl = fl;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 1024) << 42) | ((long) (z + 1024) << 21) | (y + 1024);
    }

    private void put(int x, int y, int z, Object m) {
        this.grid.put(key(x, y, z), m);
    }

    /** Hoehe relativ zum Fussboden. */
    private void p(int x, int dy, int z, Object m) {
        put(x, this.fl + dy, z, m);
    }

    private void mirror(int x, int dy, int z, Object m) {
        p(x, dy, z, m);
        p(-x, dy, z, m);
    }

    private Object get(int x, int dy, int z) {
        return this.grid.get(key(x, this.fl + dy, z));
    }

    private static double hash(int x, int y, int z, int salt) {
        long h = x * 0x632BE59BD9B4E019L ^ y * 0x9E3779B97F4A7C15L ^ z * 0x8CB92BA72F3D8DD7L ^ salt * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    private Material ashlar(int x, int y, int z) {
        return this.st.ashlar[(int) (hash(x, y, z, 1) * this.st.ashlar.length)];
    }

    /**
     * Bleiglasfenster mit festem Muster: uebereinander gereihte Medaillons (Raute mit Mitte, Ring und Aussenring),
     * dazwischen Grundfarbe. across = Abstand von der Fenstermitte, dy = Hoehe; so sind alle Fenster symmetrisch.
     */
    private Material windowGlass(int across, int dy) {
        int a = Math.abs(across);
        int row = Math.floorMod(dy, 6);
        int d = a + Math.abs(row - 3);
        if (d == 0) return this.st.glassCenter;
        if (d == 1) return this.st.glassRing;
        if (d == 2) return this.st.glassMid;
        return this.st.glassBg;
    }

    /** Rosettenglas: Ringe und Blaetter (abwechselnde Sektoren), symmetrisch um die Mitte. */
    private Material roseGlass(double r, double angleDeg, double step) {
        int ring = (int) Math.floor(r);
        int sector = (int) Math.floor((((angleDeg % 360) + 360) % 360 + step / 2) / step);
        if (r < 2.5) return this.st.glassCenter;
        if (ring % 3 == 0) return this.st.glassRing;
        return ((sector + ring / 3) % 2 == 0) ? this.st.glassBg : this.st.glassMid;
    }

    private static int phase(int c) {
        return Math.floorMod(c - 4, BAY);           // 0 auf den Jochlinien (Pfeiler), 3 in der Jochmitte
    }

    private static int bc(int c) {
        return Math.abs(phase(c) - 3);               // 3 auf der Jochlinie, 0 in der Jochmitte
    }

    /** Spitzbogen-Oeffnung: halbe Breite hw, gerade bis Hoehe h, darueber spitz zulaufend. */
    private static boolean pointed(int off, int dy, int hw, int h) {
        int a = Math.abs(off);
        if (dy < 0) return false;
        if (dy <= h) return a <= hw;
        return a <= hw - (dy - h) * 1.0 - 0.0 && a <= hw - (int) Math.ceil((dy - h) * 0.75);
    }

    // =====================================================================
    // Bau
    // =====================================================================

    /**
     * @param g        Hoehe, auf der man auf dem Gelaende in der Mitte steht (oberster Block + 1)
     * @param ground   Oberster Block des Gelaendes an (x, z), fuer den Weg zur Ankunft
     * @param arrivalZ Ankunftspunkt (x = 0), bis dorthin fuehrt der Weg
     */
    public static Result build(DimensionKind kind, int g, IntBinaryOperator ground, int arrivalZ, Sink s) {
        Style st = style(kind);
        CathedralBuilder b = new CathedralBuilder(st, g + PLINTH);
        List<int[]> gate = new ArrayList<>();
        List<StatueSpot> statues = new ArrayList<>();
        List<Spring> springs = new ArrayList<>();

        b.podium(g);
        b.basilica();
        b.crossing();
        b.transepts();
        b.chevet(statues);
        b.flyingButtresses();
        b.westwork(statues);
        b.interior(statues);
        // AR8 (0.59): kein Lettner und keine Chorschranken mehr, der ganze Innenraum ist Arena
        List<StatueSpot> balconies = new ArrayList<>(), choir = new ArrayList<>();
        b.balconies(balconies);
        b.choirLoft(choir);
        b.choirStairs();
        b.templates();
        b.forecourt(g, statues, springs);
        b.path(ground, arrivalZ);
        b.garden(g, springs, statues);
        b.lights();
        List<DoorCell> doors = b.doors();

        for (Map.Entry<Long, Object> e : b.grid.entrySet()) {
            long k = e.getKey();
            int x = (int) ((k >>> 42) & 0x1FFFFF) - 1024;
            int z = (int) ((k >>> 21) & 0x1FFFFF) - 1024;
            int y = (int) (k & 0x1FFFFF) - 1024;
            Object v = e.getValue();
            if (v instanceof Material m) s.set(x, y, z, m);
            else s.data(x, y, z, (String) v);
        }
        return new Result(b.fl, gate, st.gate, statues, springs, doors, st.bars, st.barsNS, balconies, choir);
    }

    // ---------------------------------------------------------------- H5: Tore der Kathedrale

    /**
     * Alle Eingaenge, durch die man zu Fuss hineinkommt: die beiden Tueren des Hauptportals (beiderseits des Trumeaus),
     * die Portale unter den Westtuermen und die beiden Querhausportale. Je Spalte zaehlt die Oeffnung vom Fussboden
     * bis unter den Bogen. (Geprueft per Flutfuellung: mit diesen Toren ist das Innere bis auf Hoehe der Fenster dicht.)
     */
    private List<DoorCell> doors() {
        List<DoorCell> out = new ArrayList<>();
        int mainZ = FACADE_Z - 5;
        for (int x = -3; x <= 3; x++) if (x != 0) doorColumn(out, x, mainZ, true);
        for (int side = -1; side <= 1; side += 2) {
            for (int x = 18; x <= 22; x++) doorColumn(out, side * x, FACADE_Z - 1, true);
            for (int z = AXIS_Z - 2; z <= AXIS_Z + 2; z++) doorColumn(out, side * (TRANSEPT_HALF - 1), z, false);
        }
        return out;
    }

    private void doorColumn(List<DoorCell> out, int x, int z, boolean alongX) {
        List<DoorCell> col = new ArrayList<>();
        for (int dy = 0; dy < 18; dy++) {
            Object o = get(x, dy, z);
            boolean open = o == null || o == AIR || (o instanceof String str && str.contains("carpet"));
            if (!open) {
                if (dy > 0) out.addAll(col);          // nur Spalten, die oben ein Bogen schliesst
                return;
            }
            col.add(new DoorCell(x, this.fl + dy, z, alongX, o instanceof String str ? str : "minecraft:air"));
        }
    }

    // ---------------------------------------------------------------- Sockel

    private void podium(int g) {
        for (int x = -TRANSEPT_HALF - 3; x <= TRANSEPT_HALF + 3; x++) {
            for (int z = APSE_Z - CHAPEL_RING - CHAPEL_R - 3; z <= FACADE_Z + 1; z++) {
                if (!onPodium(x, z)) continue;
                boolean edge = !onPodium(x + 1, z) || !onPodium(x - 1, z) || !onPodium(x, z + 1) || !onPodium(x, z - 1);
                for (int y = g - 4; y < this.fl; y++) {
                    Material m = y == this.fl - 1 ? (edge ? this.st.carved : this.st.floor)
                            : (edge && y == g - 1 ? this.st.dressed : this.st.smooth);
                    put(x, y, z, m);
                }
            }
        }
    }

    private static boolean onPodium(int x, int z) {
        int ax = Math.abs(x);
        if (ax <= BUTTRESS_HALF && z >= APSE_Z && z <= FACADE_Z + 1) return true;
        if (ax <= TRANSEPT_HALF + 2 && z >= CROSSING_Z0 - 6 && z <= CROSSING_Z1 + 5) return true;
        return z < APSE_Z && Math.hypot(x, z - APSE_Z) <= CHAPEL_RING + CHAPEL_R + 1.5;
    }

    // ---------------------------------------------------------------- Langhaus und Chor (Basilika)

    private boolean inBasilicaZ(int z) {
        return (z >= APSE_Z && z < CROSSING_Z0) || (z > CROSSING_Z1 && z < TOWER_Z0 + 8);
    }

    private void basilica() {
        for (int z = APSE_Z; z <= TOWER_Z0 + 7; z++) {
            if (!inBasilicaZ(z)) continue;
            boolean nave = z > CROSSING_Z1;
            for (int x = -BUTTRESS_HALF; x <= BUTTRESS_HALF; x++) {
                int ax = Math.abs(x);
                if (nave && z >= TOWER_Z0 && ax >= 13) continue;          // dort stehen die Tuerme
                column(x, z, ax, nave);
            }
        }
    }

    /** Eine Spalte des Querschnitts: Mittelschiff, Arkade/Obergaden, Seitenschiff, Aussenmauer, Strebepfeiler. */
    private void column(int x, int z, int ax, boolean nave) {
        int b = bc(z);
        double v = b / 3.0;
        if (ax <= 9) {
            mainVault(x, z, ax / 9.6, v);
            roofMain(x, z, ax);
            if (ax == 9 && b == 3) {
                // Dienst: schlanke Saeule vom Boden bis zum Gewoelbeansatz
                p(x, 0, z, this.st.carved);
                for (int dy = 1; dy <= 27; dy++) p(x, dy, z, dy == 13 || dy == 17 ? this.st.carved : this.st.shaft);
                p(x, 28, z, this.st.carved);
                p(x, 29, z, ribStair(x > 0 ? "east" : "west", true));
            }
        } else if (ax <= 12) {
            arcadeWall(x, z, ax, b);
            roofMain(x, z, ax);
        } else if (ax <= 19) {
            aisleVault(x, z, ax, v);
            aisleRoof(x, z, ax);
            if ((ax == 13 || ax == 19) && b == 3) aisleShaft(x, z, ax);
            if (ax == 13) clerestoryOutside(x, z, b, x > 0 ? 1 : -1);
        } else if (ax <= 21) {
            outerWall(x, z, ax, b);
        } else if (b >= 2) {
            buttress(x, z, ax, b);
        } else if (ax == 22) {
            windowOutside(x, z, b, x > 0 ? 1 : -1, "x");
        }
    }

    /**
     * Aussenseite des Obergadens (eine Spalte vor der Hochschiffwand, ueber dem Seitenschiffdach): Wandstreifen auf
     * den Jochlinien mit schlanker Fiale, Dienste neben den Fenstern und ein Wimperg ueber jedem Fenster, der die
     * Traufe durchbricht (wie am Koelner Dom).
     */
    private void clerestoryOutside(int x, int z, int b, int sgn) {
        if (b == 3) {
            for (int dy = 24; dy <= 33; dy++) p(x, dy, z, dy % 4 == 0 ? this.st.carved : this.st.dressed);
            slimPinnacle(x, 34, z, 6);
        } else if (b == 2) {
            for (int dy = 24; dy <= 32; dy++) p(x, dy, z, this.st.shaft);
            p(x, 33, z, this.st.carved);
        } else {
            gablet(x, z, b, 34, 4);
        }
    }

    /** Wimperg (Ziergiebel) ueber einem Fenster: Dreieck ab base, b = Abstand von der Fenstermitte, Kreuzblume oben. */
    private void gablet(int x, int z, int b, int base, int height) {
        for (int k = 0; k < height; k++) {
            int half = (height - 1 - k) * 2 / height + (k == 0 ? 1 : 0);
            if (b > half) continue;
            p(x, base + k, z, b == half ? this.st.carved : this.st.dressed);
        }
        if (b == 0) {
            p(x, base + height, z, this.st.carved);
            if (this.st.heaven) p(x, base + height + 1, z, "minecraft:end_rod[facing=up]");
            else p(x, base + height + 1, z, this.st.wall + "[up=true]");
        }
    }

    /** Vor einem Seitenschifffenster: vorspringender Sockel mit Wasserschlag, Wimperg ueber dem Fenster. */
    private void windowOutside(int x, int z, int b, int sgn, String axis) {
        for (int dy = 0; dy <= 3; dy++) p(x, dy, z, dy == 0 ? this.st.dressed : ashlar(x, dy, z));
        String toWall = axis.equals("x") ? (sgn > 0 ? "west" : "east") : (sgn > 0 ? "north" : "south");
        p(x, 4, z, stair(toWall, false));
        gablet(x, z, b, 16, 3);
    }

    private void aisleVault(int x, int z, int ax, double v) {
        vault(x, z, 10, 7, 6, Math.abs(ax - 16) / 3.6, v);
    }

    private void aisleShaft(int x, int z, int ax) {
        p(x, 0, z, this.st.carved);
        for (int dy = 1; dy <= 9; dy++) p(x, dy, z, this.st.shaft);
        p(x, 10, z, this.st.carved);
    }

    /** Spitzbogen-Profil: 1 in der Mitte, 0 am Kaempfer (zwei Kreisboegen mit dem Radius der Spannweite). */
    private static double arch(double t) {
        t = Math.min(1, Math.abs(t));
        return Math.sqrt(Math.max(0, 4 - (t + 1) * (t + 1))) / Math.sqrt(3);
    }

    /**
     * Kreuzrippengewoelbe als Verschneidung zweier spitzbogiger Tonnen: Laengstonne (Scheitel base+riseL, u = 0 in der
     * Mitte, 1 an der Wand) und Quertonne (Scheitel base+riseT, v = 0 in der Jochmitte, 1 auf der Jochlinie).
     * Auf den Jochlinien entstehen so spitze Gurtboegen (zwei Bloecke stark), an den Waenden Schildboegen, dazwischen
     * Diagonalrippen und eine Scheitelrippe mit Schlussstein. In den Kappen sitzen vereinzelt leuchtende Sterne.
     */
    private void vault(int x, int z, int base, int riseL, int riseT, double u, double v) {
        double h1 = base + riseL * arch(u), h2 = base + riseT * arch(v);
        double h = Math.max(h1, h2);
        int y0 = (int) Math.ceil(h - 0.15);
        boolean transverse = v >= 0.99;
        boolean diagonal = Math.abs(h1 - h2) < 0.85 && h > base + 1;
        boolean ridge = u < 0.06;
        boolean boss = ridge && v < 0.2;
        Object m;
        if (boss) m = this.st.boss;
        else if (transverse || diagonal || ridge) m = this.st.rib;
        else m = hash(x, y0, z, 7) < 0.035 ? this.st.star : this.st.vault;
        p(x, y0, z, m);
        if (transverse) p(x, y0 - 1, z, this.st.rib);
        for (int k = 1; k <= 3; k++) p(x, y0 + k, z, this.st.vault);
    }

    private void mainVault(int x, int z, double u, double v) {
        vault(x, z, 28, 12, 9, u, v);
    }

    private String ribStair(String facing, boolean top) {
        return this.st.ribStairs + "[facing=" + facing + ",half=" + (top ? "top" : "bottom") + "]";
    }

    private String stair(String facing, boolean top) {
        return this.st.stairs + "[facing=" + facing + ",half=" + (top ? "top" : "bottom") + "]";
    }

    /** Pfeilerschaft: in der Hoelle gestreift (Siena), im Himmel glatt mit Ringen. */
    private Object pierStone(int dy) {
        if (this.st.stripe != null && Math.floorMod(dy, 3) == 0) return this.st.stripe;
        return this.st.column;
    }

    /**
     * Arkadenwand zwischen Mittel- und Seitenschiff (|x| 10..12), von unten: Buendelpfeiler mit Kapitell und
     * spitzbogige Arkade, Gesims, Triforium (Laufgang mit Saeulchen und Bruestung), Obergaden mit Masswerkfenster.
     * b: 3 auf der Jochlinie (Pfeilerkern), 2 daneben (Dienste), 1 und 0 Jochmitte.
     */
    private void arcadeWall(int x, int z, int ax, int b) {
        String inward = x > 0 ? "east" : "west";        // Stufen mit dem Ruecken zur Wand, Ueberstand zum Mittelschiff
        for (int dy = 0; dy <= 36; dy++) {
            Object m;
            double bb = Math.min(1, b / 2.5);
            int archTop = 11 + (int) Math.round(5 * arch(bb));     // Scheitel der Arkade (16) bis zum Kapitell (12)
            if (dy == 0) m = this.st.carved;
            else if (b == 3) {
                // Pfeilerkern
                if (dy == 12) m = this.st.carved;
                else if (dy < 12) m = pierStone(dy);
                else m = (dy == 17 || dy == 22) ? this.st.dressed : ashlar(x, dy, z);
            } else if (dy < 12 && b == 2) {
                // Dienste am Pfeiler
                m = ax == 11 ? pierStone(dy) : this.st.shaft;
            } else if (dy == 12 && b == 2) {
                m = this.st.carved;
            } else if (dy <= archTop && dy >= 1) {
                m = AIR;                                      // Arkadenoeffnung
            } else if (dy == archTop + 1 && dy < 18) {
                m = this.st.rib;                              // Bogenlaibung
            } else if (dy == 17) {
                m = this.st.dressed;                          // Gesims unter dem Triforium
            } else if (dy >= 18 && dy <= 20) {
                // Triforium: aussen Saeulchen und Bruestung, dahinter ein Laufgang
                if (ax == 10) {
                    if (b == 0) m = this.st.shaft;
                    else if (dy == 18) m = this.st.wall + "[north=low,south=low,up=false]";
                    else m = AIR;
                } else if (ax == 11) m = AIR;
                else m = ashlar(x, dy, z);
            } else if (dy == 21) {
                m = ax == 10 ? (b == 0 ? this.st.carved : this.st.rib) : ashlar(x, dy, z);
            } else if (dy == 22) {
                m = this.st.dressed;
            } else if (dy >= 23 && dy <= 34 && dy <= 30 + (int) Math.round(4 * arch(b / 2.6))) {
                m = clerestory(x, dy, z, b, ax);
            } else m = ashlar(x, dy, z);
            p(x, dy, z, m);
        }
        // Konsole unter dem Triforium zum Mittelschiff hin
        if (ax == 10 && b != 3) p(x > 0 ? x - 1 : x + 1, 17, z, ribStair(inward, true));
    }

    /** Obergaden: zwei Lanzetten mit Mittelpfosten, darueber Masswerk (Y-Teilung); Glas in der Mitte der Mauer. */
    private Object clerestory(int x, int dy, int z, int b, int ax) {
        if (ax != 11) return AIR;                              // innen und aussen Laibung
        if (b == 0 && dy <= 29) return this.st.column;         // Mittelpfosten
        if (b == 1 && dy == 31) return this.st.column;         // Masswerk
        return windowGlass(b, dy);
    }

    /** Dachflaeche: oberster Block als Treppe zum First hin, wenn die Nachbarspalte nach aussen tiefer liegt. */
    private void roofCell(int x, int top, int z, int outerTop, String towardRidge, boolean ridge) {
        if (ridge) p(x, top, z, this.st.ridge);
        else if (outerTop < top) p(x, top, z, this.st.roofStairs + "[facing=" + towardRidge + ",half=bottom]");
        else p(x, top, z, this.st.roof);
        for (int k = 1; k <= 2; k++) p(x, top - k, z, this.st.roof);
    }

    private static int aisleRoofY(int ax) {
        return (int) Math.round(19 + (21 - ax) * 0.45);
    }

    private void aisleRoof(int x, int z, int ax) {
        roofCell(x, aisleRoofY(ax), z, aisleRoofY(ax + 1), x > 0 ? "west" : "east", false);
    }

    private static int mainRoofY(int ax) {
        return 37 + (int) Math.round((13 - ax) * 1.4);
    }

    private void roofMain(int x, int z, int ax) {
        if (ax > 13) return;
        int top = mainRoofY(ax);
        roofCell(x, top, z, ax == 13 ? 0 : mainRoofY(ax + 1), x > 0 ? "west" : "east", ax == 0);
        if (ax == 0 && Math.floorMod(z, 3) == 0) {          // Firstkamm
            if (this.st.heaven) p(0, top + 1, z, "minecraft:end_rod[facing=up]");
            else p(0, top + 1, z, this.st.wall + "[up=true]");
        }
    }

    private void outerWall(int x, int z, int ax, int b) {
        for (int dy = 0; dy <= 19; dy++) {
            Object m;
            if (dy == 0 || dy == 18) m = this.st.dressed;
            else if (dy == 3) m = this.st.carved;
            else if (dy >= 5 && dy <= 15 && b <= 1) {
                // Fensterpaar mit Mittelpfosten und Okulus, aussen Glas, innen Laibung
                boolean mullion = b == 0 && dy <= 12;
                boolean oculus = b == 0 && dy >= 13;
                boolean top = dy == 15 && b == 1;
                if (ax == 20) m = (mullion || top) ? this.st.column : AIR;
                else m = mullion ? this.st.column : (top ? this.st.dressed : (oculus || b == 1 ? windowGlass(b, dy) : AIR));
            } else m = ashlar(x, dy, z);
            p(x, dy, z, m);
        }
        // Fensterbank innen
        if (ax == 20 && b <= 1) p(x > 0 ? x - 1 : x + 1, 4, z, stair(x > 0 ? "east" : "west", true));
        // Bruestung auf der Mauerkrone: Masswerk-Gelaender, Pfosten auf den Jochlinien
        if (ax == 21) p(x, 20, z, b == 3 ? this.st.dressed : this.st.wall + "[north=low,south=low,up=false]");
        if (ax == 21 && b == 3) p(x, 21, z, this.st.standLantern);
    }

    private void buttress(int x, int z, int ax, int b) {
        int top = ax <= 22 ? 18 : ax <= 24 ? 34 : ax <= 25 ? 30 : 10;
        if (b == 2) top = Math.min(top, 30);
        for (int dy = 0; dy <= top; dy++) {
            Object m = (dy == top || dy % 8 == 7) ? this.st.dressed : ashlar(x, dy, z);
            p(x, dy, z, m);
        }
        // Wasserschlag: schraeg abgedeckte Absaetze
        if (b == 3 && (ax == 26 || ax == 27)) p(x, top + 1, z, stair(x > 0 ? "west" : "east", false));
        if (b == 3 && ax == 22) p(x, 19, z, stair(x > 0 ? "west" : "east", false));
        // Wasserspeier
        if (b == 3 && ax == 27) p(x > 0 ? x + 1 : x - 1, 28, z, this.st.wall + "[up=true]");
        if (ax == 24 && b == 3) pinnacle(x, 35, z, 9);
        // Statuennische mit Baldachin auf der Strebe
        if (ax == 27 && b == 3) {
            p(x, 12, z, AIR);
            p(x, 13, z, AIR);
            p(x, 11, z, this.st.carved);
            p(x, 14, z, stair(x > 0 ? "west" : "east", true));
        }
    }

    /** Fiale: kleiner Turm mit Spitze. */
    private void pinnacle(int x, int dy, int z, int height) {
        for (int h = 0; h < height; h++) {
            if (h < 3) {
                for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                    if (Math.abs(ox) + Math.abs(oz) == 2 && h == 2) continue;
                    p(x + ox, dy + h, z + oz, h == 2 ? this.st.carved : this.st.dressed);
                }
            } else p(x, dy + h, z, h == height - 1 ? this.st.carved : this.st.dressed);
        }
        if (this.st.heaven) p(x, dy + height, z, "minecraft:end_rod[facing=up]");
        else {
            p(x, dy + height, z, Material.NETHERRACK);
            p(x, dy + height + 1, z, Material.FIRE);
        }
    }

    /** Strebebogen: zwei Boegen vom Strebepfeiler zum Obergaden, ueber dem Seitenschiffdach. */
    private void flyingButtresses() {
        List<Integer> lines = new ArrayList<>();
        for (int z = APSE_Z + 6; z < CROSSING_Z0; z += BAY) lines.add(z);
        for (int z = CROSSING_Z1 + BAY; z < TOWER_Z0; z += BAY) lines.add(z);
        for (int z : lines) {
            for (int side = -1; side <= 1; side += 2) {
                for (int ax = 13; ax <= 23; ax++) {
                    int x = side * ax;
                    int upper = (int) Math.round(33 - (ax - 13) * 0.22);
                    p(x, upper, z, this.st.dressed);
                    p(x, upper - 1, z, ax == 13 || ax == 23 ? this.st.dressed : this.st.carved);
                    int lower = (int) Math.round(27 - (ax - 13) * 0.33);
                    p(x, lower, z, this.st.dressed);
                }
            }
        }
    }

    // ---------------------------------------------------------------- Vierung mit Vierungsturm

    /** Vierungsturm: quadratischer Sockel bis knapp ueber die Daecher, darauf ein achteckiger Laternenturm. */
    private static final int OCT_BASE = 56, OCT_TOP = 77;
    private static final double OCT_R = 10;

    private static double oct(int x, int dz) {
        int ax = Math.abs(x), az = Math.abs(dz);
        return Math.max(Math.max(ax, az), (ax + az) * 0.7071);
    }

    private void crossing() {
        int z0 = CROSSING_Z0, z1 = CROSSING_Z1;
        int cz = (z0 + z1) / 2;
        for (int x = -12; x <= 12; x++) {
            int ax = Math.abs(x);
            for (int z = z0; z <= z1; z++) {
                boolean edgeZ = z <= z0 + 1 || z >= z1 - 1;
                boolean edgeX = ax >= 11;
                boolean pier = ax >= 9 && (z <= z0 + 2 || z >= z1 - 2);
                boolean ring = edgeX || edgeZ;
                double o = oct(x, z - cz);
                if (pier) {
                    // Vierungspfeiler: Buendel aus Diensten um einen gestreiften Kern
                    boolean outerFace = ax == 9 || z == z0 + 2 || z == z1 - 2;
                    for (int dy = 0; dy <= 36; dy++) {
                        Object m;
                        if (dy == 0 || dy == 28) m = this.st.carved;
                        else if (dy > 28) m = ring ? ashlar(x, dy, z) : this.st.dressed;
                        else m = outerFace && Math.floorMod(x + z, 2) == 0 ? this.st.shaft : pierStone(dy);
                        p(x, dy, z, m);
                    }
                    if (ring) for (int dy = 37; dy <= OCT_BASE; dy++) p(x, dy, z, squareWall(x, dy, z));
                } else if (ring) {
                    // Vierungsboegen: spitz, nach allen vier Seiten offen; darueber der Turmsockel
                    int along = edgeX ? z - cz : x;
                    int top = 28 + (int) Math.round(12 * arch(along / (edgeX ? 10.0 : 9.0)));
                    for (int dy = top; dy <= OCT_BASE; dy++) p(x, dy, z, dy <= top + 1 ? this.st.rib : squareWall(x, dy, z));
                } else {
                    p(x, -1, z, crossingFloor(x, z));
                }
                // Sockeldach: zwischen Quadrat und Achteck (die Ecken innen sind Trompen)
                if (o > OCT_R - 1.5) p(x, OCT_BASE, z, this.st.smooth);
                if (o > OCT_R + 0.5 && (ax == 12 || z == z0 || z == z1)) {
                    p(x, OCT_BASE + 1, z, ax == 12 ? this.st.wall + "[north=low,south=low,up=false]" : this.st.wall + "[east=low,west=low,up=false]");
                }
                // Achteckiger Laternenturm
                if (o > OCT_R - 1.5 && o <= OCT_R) octWall(x, z, cz, o);
                else if (o <= OCT_R - 1.5) lanternVault(x, z, cz, o);
            }
        }
        for (int[] c : new int[][]{{-12, z0}, {12, z0}, {-12, z1}, {12, z1}}) pinnacle(c[0], OCT_BASE + 1, c[1], 12);
        // Fialen auf den acht Ecken des Achtecks
        double rc = OCT_R / Math.cos(Math.toRadians(22.5));
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + 45 * k);
            int px = (int) Math.round(Math.cos(a) * (rc - 0.6)), pz = cz + (int) Math.round(Math.sin(a) * (rc - 0.6));
            for (int dy = OCT_BASE + 1; dy <= OCT_TOP; dy++) p(px, dy, pz, dy % 6 == 0 ? this.st.carved : this.st.dressed);
            slimPinnacle(px, OCT_TOP + 1, pz, 7);
        }
        // Turmhelm bzw. Dornenkrone
        if (this.st.heaven) spire(0, OCT_TOP, cz, 7, 30);
        else crown(0, OCT_TOP, cz, 6);
    }

    /** Sockel des Vierungsturms: Werkstein mit Gesimsen und Blendbogen (wo er ueber die Daecher ragt). */
    private Object squareWall(int x, int dy, int z) {
        if (dy == OCT_BASE || dy % 10 == 2) return this.st.dressed;
        int along = Math.abs(x) >= 11 ? z - (CROSSING_Z0 + CROSSING_Z1) / 2 : x;
        if (dy >= 47 && dy <= 54 && Math.floorMod(along, 4) == 0) return this.st.column;   // Blendarkade
        return ashlar(x, dy, z);
    }

    /** Mauer des Achtecks: Lanzettfenster mit Mittelpfosten in jeder Seite, darueber Wimperge, oben Bruestung. */
    private void octWall(int x, int z, int cz, double o) {
        int dz = z - cz;
        double ang = Math.toDegrees(Math.atan2(dz, x));
        double face = Math.round(ang / 45.0) * 45.0;
        double along = Math.hypot(x, dz) * Math.sin(Math.toRadians(ang - face));
        double aa = Math.abs(along);
        boolean outer = o > OCT_R - 0.75;
        for (int dy = OCT_BASE + 1; dy <= OCT_TOP; dy++) {
            Object m = (dy % 6 == 0) ? this.st.dressed : ashlar(x, dy, z);
            int winTop = 70 + (aa < 0.8 ? 2 : aa < 1.6 ? 1 : 0);
            if (dy >= 60 && dy <= winTop && aa <= 1.6) {
                if (aa < 0.6 && dy <= 68) m = this.st.column;
                else m = outer ? windowGlass((int) Math.round(along), dy) : AIR;
            }
            // Wimperg ueber dem Fenster, steht vor der Bruestung
            if (outer && dy >= 72 && aa <= (OCT_TOP + 1 - dy) * 0.9) m = aa >= (OCT_TOP - dy) * 0.9 ? this.st.carved : this.st.dressed;
            p(x, dy, z, m);
        }
        if (outer) {
            if (aa <= 0.6) {
                p(x, OCT_TOP + 1, z, this.st.carved);
                p(x, OCT_TOP + 2, z, this.st.heaven ? "minecraft:end_rod[facing=up]" : this.st.accent);
            } else if (aa > 1.6) p(x, OCT_TOP + 1, z, this.st.slab);
        }
    }

    /** Gewoelbe im Achteck: flache Kuppel mit acht Rippen und Schlussstein, ueber den Fenstern. */
    private void lanternVault(int x, int z, int cz, double o) {
        double t = o / (OCT_R - 1.5);
        double h = OCT_TOP - 5 + 4 * arch(t);
        int y0 = (int) Math.ceil(h - 0.15);
        double ang = Math.toDegrees(Math.atan2(z - cz, x));
        boolean rib = angRib(ang + 360, 45, Math.hypot(x, z - cz), 0.5);
        Object m = o < 1.2 ? this.st.boss : rib ? this.st.rib : (hash(x, y0, z, 9) < 0.06 ? this.st.star : this.st.vault);
        p(x, y0, z, m);
        for (int k = 1; k <= OCT_TOP - y0; k++) p(x, y0 + k, z, y0 + k == OCT_TOP ? this.st.smooth : this.st.vault);
    }

    /** Schlanke Fiale aus Mauerbloecken (fuer enge Stellen). */
    private void slimPinnacle(int x, int dy, int z, int height) {
        for (int h = 0; h < height - 1; h++) p(x, dy + h, z, h == height - 2 ? this.st.carved : this.st.shaft);
        if (this.st.heaven) p(x, dy + height - 1, z, "minecraft:end_rod[facing=up]");
        else {
            p(x, dy + height - 1, z, Material.NETHERRACK);
            p(x, dy + height, z, Material.FIRE);
        }
    }

    private Object crossingFloor(int x, int z) {
        double d = Math.hypot(x, z - (CROSSING_Z0 + CROSSING_Z1) / 2.0);
        if (d < 1.5) return this.st.accent;
        if (Math.abs(d - 5) < 0.5 || Math.abs(d - 9) < 0.5) return this.st.floorLine;
        double a = Math.toDegrees(Math.atan2(z - (CROSSING_Z0 + CROSSING_Z1) / 2.0, x));
        if (d < 9 && Math.abs(((a % 45) + 45) % 45 - 22.5) > 20) return this.st.floorLine;   // Windrose
        return Math.floorMod(x + z, 2) == 0 ? this.st.floor : this.st.floor2;
    }

    /**
     * Spitzer Helm (Himmel): achteckig und schlank, Ringe aus Werkstein, durchbrochene Felder mit Glas,
     * Krabben auf den acht Graten, goldene Spitze.
     */
    private void spire(int cx, int dy0, int cz, int half, int height) {
        for (int h = 0; h < height; h++) {
            double r = half * (1 - h / (double) height) + 0.3;
            int ri = (int) Math.ceil(r);
            for (int x = -ri; x <= ri; x++) {
                for (int z = -ri; z <= ri; z++) {
                    double oct = Math.max(Math.max(Math.abs(x), Math.abs(z)), (Math.abs(x) + Math.abs(z)) / 1.414);
                    if (oct > r || oct <= r - 1.1) continue;
                    boolean ridge = Math.abs(x) == Math.abs(z) || x == 0 || z == 0;     // Grate (8 Kanten)
                    Object m;
                    if (h % 5 == 0) m = this.st.dressed;
                    else if (ridge) m = this.st.carved;
                    else if (h % 5 == 2 && r > 2.5 && Math.floorMod(x + z, 3) == 0) m = this.st.glassRing;
                    else m = this.st.roof;
                    p(cx + x, dy0 + h, cz + z, m);
                    if (ridge && h % 4 == 1 && r > 2 && (Math.abs(x) == ri || Math.abs(z) == ri)) {        // Krabben
                        p(cx + x + Integer.signum(x), dy0 + h, cz + z + Integer.signum(z), this.st.slab);
                    }
                }
            }
        }
        p(cx, dy0 + height, cz, this.st.accent);
        p(cx, dy0 + height + 1, cz, this.st.accent);
        p(cx, dy0 + height + 2, cz, "minecraft:end_rod[facing=up]");
    }

    /** Dornenkrone (Hoelle): vier gekruemmte Dornen an den Ecken, in der Mitte ein Feuer. */
    private void crown(int cx, int dy0, int cz, int half) {
        for (int h = 0; h < 22; h++) {
            int in = h / 4;
            int r = Math.max(1, 2 - h / 9);
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    int x = cx + sx * (half - in), z = cz + sz * (half - in);
                    for (int ox = 0; ox < r; ox++) for (int oz = 0; oz < r; oz++) {
                        p(x - sx * ox, dy0 + h, z - sz * oz, h > 17 ? this.st.accent : (h % 5 == 4 ? this.st.carved : this.st.dressed));
                    }
                }
            }
        }
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
            boolean rim = Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2;
            p(x, dy0, z, rim ? this.st.carved : Material.NETHERRACK);
            if (!rim) p(x, dy0 + 1, z, Material.FIRE);
        }
    }

    // ---------------------------------------------------------------- Querhaus

    private void transepts() {
        int z0 = CROSSING_Z0, z1 = CROSSING_Z1, cz = (z0 + z1) / 2;
        for (int side = -1; side <= 1; side += 2) {
            for (int ax = 13; ax <= TRANSEPT_HALF; ax++) {
                int x = side * ax;
                int b = Math.abs(Math.floorMod(ax - 22, BAY) - 3);   // Joche entlang x
                for (int z = z0 - 5; z <= z1 + 5; z++) {
                    int dz = Math.abs(z - cz);           // 0..12 innen, Mauern bei 11..12
                    if (ax >= TRANSEPT_HALF - 1) {
                        if (dz <= 12) transeptEnd(x, z, ax, dz);
                        continue;
                    }
                    if (dz <= 10) {
                        vault(x, z, 28, 12, 9, dz / 11.0, b / 3.0);
                        roofTransept(x, z, dz);
                        if (dz == 10 && b == 3 && ax >= 22) {
                            // Dienst an der Querhauswand
                            for (int dy = 1; dy <= 27; dy++) p(x, dy, z, this.st.shaft);
                            p(x, 0, z, this.st.carved);
                            p(x, 28, z, this.st.carved);
                        }
                    } else if (dz <= 12) {
                        if (ax <= 19) {
                            // Hier laufen die Seitenschiffe von Langhaus und Chor an der Vierung vorbei:
                            // unten Seitenschiffgewoelbe, darueber die Querhauswand bis unters Dach
                            int bz = bc(z);
                            aisleVault(x, z, ax, bz / 3.0);
                            if ((ax == 13 || ax == 19) && bz == 3) aisleShaft(x, z, ax);
                            for (int dy = 18; dy <= 36; dy++) p(x, dy, z, dy == 22 || dy == 36 ? this.st.dressed : ashlar(x, dy, z));
                            roofTransept(x, z, dz);
                        } else if (ax <= 21) {
                            // Eckpfeiler zwischen Seitenschiff und Querhaus
                            for (int dy = 0; dy <= 36; dy++) p(x, dy, z, dy == 0 || dy == 12 || dy == 22 ? this.st.dressed : ashlar(x, dy, z));
                            roofTransept(x, z, dz);
                        } else {
                            transeptWall(x, z, ax, b, dz);
                            roofTransept(x, z, dz);
                        }
                    } else if (dz == 13 && ax >= 22 && b <= 1) {
                        int sgn = z > cz ? 1 : -1;
                        windowOutside(x, z, b, sgn, "z");
                        gablet(x, z, b, 35, 4);
                    } else if (ax >= 22 && b >= 2 && ax % BAY == 4) {
                        // Strebepfeiler aussen an den Querhausmauern
                        int out = dz - 12;
                        int top = out <= 2 ? 30 : 12;
                        for (int dy = 0; dy <= top; dy++) p(x, dy, z, dy == top ? this.st.dressed : ashlar(x, dy, z));
                        if (out == 2) pinnacle(x, 31, z, 8);
                        if (out == 3) p(x, top + 1, z, stair(z > cz ? "north" : "south", false));
                    }
                }
            }
        }
    }

    private void transeptWall(int x, int z, int ax, int b, int dz) {
        for (int dy = 0; dy <= 36; dy++) {
            Object m = ashlar(x, dy, z);
            if (dy == 0 || dy == 17 || dy == 22) m = this.st.dressed;
            int lowTop = 12 + (int) Math.round(3 * arch(b / 2.0)), highTop = 30 + (int) Math.round(4 * arch(b / 2.0));
            boolean low = b <= 1 && dy >= 5 && dy <= lowTop;
            boolean high = b <= 1 && dy >= 23 && dy <= highTop;
            if (low || high) {
                boolean mullion = b == 0 && dy <= (high ? 30 : 12);
                m = mullion ? this.st.column : (dz == 12 ? windowGlass(b, dy) : AIR);
            }
            p(x, dy, z, m);
        }
        if (dz == 12) p(x, 37, z, this.st.wall + "[east=low,west=low,up=false]");
    }

    private static int transeptRoofY(int dz) {
        return 37 + (int) Math.round((13 - dz) * 1.4);
    }

    private void roofTransept(int x, int z, int dz) {
        int cz = (CROSSING_Z0 + CROSSING_Z1) / 2;
        roofCell(x, transeptRoofY(dz), z, dz >= 13 ? 0 : transeptRoofY(dz + 1), z > cz ? "north" : "south", dz == 0);
    }

    /** Querhausfassade: Portal, grosse Rosette, Giebel, zwei Ecktuermchen. */
    private void transeptEnd(int x, int z, int ax, int dz) {
        int cz = (CROSSING_Z0 + CROSSING_Z1) / 2;
        int off = z - cz;
        int gable = 37 + (int) Math.round((13 - dz) * 1.4);
        for (int dy = 0; dy <= gable; dy++) {
            Object m = ashlar(x, dy, z);
            if (dy == 0 || dy == 18 || dy == 36) m = this.st.dressed;
            // Portal mit gestufter Laibung
            if (pointed(off, dy, 2, 9)) m = AIR;
            else if (ax == TRANSEPT_HALF && pointed(off, dy, 3, 10)) m = this.st.carved;
            // Rosette
            double r = Math.hypot(off, dy - 25);
            if (r <= 8.5) m = rose(x, dy, z, off, dy - 25, r, ax == TRANSEPT_HALF);
            // Okulus und Blendlanzetten im Giebel
            double ro = Math.hypot(off, dy - 45);
            if (ro <= 3.2) m = ro > 2.4 ? this.st.carved : (ax == TRANSEPT_HALF ? roseGlass(ro * 2, Math.toDegrees(Math.atan2(dy - 45, off)), 45) : AIR);
            else if (ax == TRANSEPT_HALF && dy >= 38 && dy <= 41 && Math.abs(off) <= 7 && Math.floorMod(off, 2) == 0) m = this.st.column;
            p(x, dy, z, m);
        }
        if (ax == TRANSEPT_HALF) transeptPorch(x, z, off, dz);
        if (dz >= 11) {                                       // Ecktuermchen
            for (int dy = 0; dy <= 56; dy++) p(x, dy, z, dy % 8 == 0 ? this.st.dressed : ashlar(x, dy, z));
            if (ax == TRANSEPT_HALF && dz == 12) pinnacle(x, 57, z, 9);
        }
    }

    /**
     * Vorbau an der Querhausfassade (zwei Schichten vor der Mauer): gestufte Archivolten um das Portal, Wimperg,
     * Lisenen bis unter den Giebel, Balkon mit Bruestung unter der Rosette.
     */
    private void transeptPorch(int xWall, int z, int off, int dz) {
        int sgn = xWall > 0 ? 1 : -1;
        int a = Math.abs(off);
        for (int layer = 1; layer <= 2; layer++) {
            int x = xWall + sgn * layer;
            int hw = 2 + layer, h = 9 + layer;
            for (int dy = 0; dy <= h + 4; dy++) {
                if (pointed(off, dy, hw, h) && !pointed(off, dy, hw - 1, h - 1)) {
                    p(x, dy, z, (dy + layer) % 3 == 0 ? this.st.carved : this.st.column);
                }
            }
            // Gewaende-Sockel
            if (a == hw) p(x, 0, z, this.st.carved);
        }
        // Wimperg ueber dem Portal
        int x2 = xWall + sgn * 2;
        for (int dy = 13; dy <= 20; dy++) {
            int half = 20 - dy;
            if (a <= half) p(x2, dy, z, a == half ? this.st.carved : this.st.dressed);
        }
        if (a == 0) {
            p(x2, 21, z, this.st.carved);
            p(x2, 22, z, this.st.heaven ? "minecraft:end_rod[facing=up]" : this.st.accent);
        }
        // Lisenen
        int x1 = xWall + sgn;
        if (a == 6 || a == 10) {
            for (int dy = 1; dy <= 36; dy++) if (get(x1, dy, z) == null) p(x1, dy, z, dy % 12 == 0 ? this.st.carved : this.st.shaft);
            slimPinnacle(x1, 37, z, 5);
        }
        // Balkon unter der Rosette
        if (a <= 10 && a != 6 && a != 10) {
            p(x1, 15, z, this.st.slab.replace("type=bottom", "type=top"));
            p(x1, 16, z, this.st.wall + "[north=low,south=low,up=false]");
        }
    }

    /** Masswerk einer Rosette: Ringe, 16 Speichen, farbiges Glas, Mitte in Akzentfarbe. */
    private Object rose(int x, int dy, int z, int ox, int oy, double r, boolean outer) {
        if (r < 1.2) return this.st.accent;
        if (Math.abs(r - 4) < 0.45 || r > 7.8) return this.st.carved;
        double a = Math.toDegrees(Math.atan2(oy, ox));
        double sector = ((a % 22.5) + 22.5) % 22.5;
        if (sector < 2.2 || sector > 20.3) return this.st.column;
        return outer ? roseGlass(r, a, 22.5) : AIR;
    }

    // ---------------------------------------------------------------- Chorhaupt: Apsis, Chorumgang, Kapellenkranz

    private void chevet(List<StatueSpot> statues) {
        int r0 = CHAPEL_RING + CHAPEL_R + 2;
        double[] chapels = {198, 234, 270, 306, 342};
        double[] buttressAngles = {216, 252, 288, 324};
        for (int x = -r0; x <= r0; x++) {
            for (int z = APSE_Z - r0; z < APSE_Z; z++) {
                double r = Math.hypot(x, z - APSE_Z);
                double ang = Math.toDegrees(Math.atan2(z - APSE_Z, x));
                if (ang < 0) ang += 360;
                if (r <= 9.5) {
                    // Apsis: Halbkuppel mit Rippen
                    double u = r / 10.0;
                    double h = 28 + 12 * arch(u);
                    boolean rib = angRib(ang, 30, r, 0.5) && z <= APSE_Z - 1;
                    int y0 = (int) Math.ceil(h - 0.15);
                    Object m = r < 1.5 ? this.st.boss : rib ? this.st.rib : (hash(x, y0, z, 7) < 0.035 ? this.st.star : this.st.vault);
                    p(x, y0, z, m);
                    for (int k = 1; k <= 3; k++) p(x, y0 + k, z, this.st.vault);
                    roofCone(x, z, r);
                    p(x, -1, z, apseFloor(x, z, r));
                } else if (r <= 12.5) {
                    // Apsispfeiler alle 30 Grad, dazwischen Arkade und Obergaden
                    double arc = arcTo(ang, 30, r);
                    int b = arc < 1.0 ? 3 : arc < 2.0 ? 2 : arc < 3.0 ? 1 : 0;
                    int ax = r <= 10.5 ? 10 : r <= 11.5 ? 11 : 12;
                    arcadeWall(x, z, ax, b);
                    roofCone(x, z, r);
                } else if (r <= 19.5) {
                    // Chorumgang
                    double ua = Math.abs(r - 16) / 3.6;
                    double va = Math.min(1, arcTo(ang, 30, r) / 3.0);
                    vault(x, z, 10, 7, 6, ua, 1 - va);
                    int yr = (int) Math.round(19 + (21 - r) * 0.45);
                    for (int k = 0; k <= 2; k++) p(x, yr - k, z, this.st.roof);
                } else if (r <= 21.5) {
                    // Aussenmauer mit Oeffnungen zu den Kapellen
                    double toChapel = nearest(ang, chapels) * Math.PI / 180 * r;
                    int b = Math.min(3, (int) Math.round(arcTo(ang, 30, r)));
                    if (toChapel <= 3.2) {
                        for (int dy = 0; dy <= 19; dy++) p(x, dy, z, dy <= 10 ? AIR : (dy == 11 ? this.st.dressed : ashlar(x, dy, z)));
                    } else {
                        outerWall(x, z, r > 20.5 ? 21 : 20, Math.min(3, 3 - Math.min(3, b)));
                    }
                } else {
                    // Kapellen
                    boolean done = false;
                    for (double c : chapels) {
                        double cx = Math.cos(Math.toRadians(c)) * CHAPEL_RING, czz = APSE_Z + Math.sin(Math.toRadians(c)) * CHAPEL_RING;
                        double d = Math.hypot(x - cx, z - czz);
                        if (d <= CHAPEL_R + 0.5) {
                            chapel(x, z, d, Math.toDegrees(Math.atan2(z - czz, x - cx)), c);
                            done = true;
                            break;
                        }
                    }
                    // Strebepfeiler zwischen den Kapellen
                    if (!done && r <= 27.5) {
                        for (double a : buttressAngles) {
                            if (arcTo(ang, a, r) < 1.6) {
                                int top = r <= 24.5 ? 34 : 18;
                                for (int dy = 0; dy <= top; dy++) p(x, dy, z, dy == top ? this.st.dressed : ashlar(x, dy, z));
                                if (r > 23.5 && r <= 24.5 && arcTo(ang, a, r) < 0.6) pinnacle(x, 35, z, 9);
                            }
                        }
                    }
                }
            }
        }
        // radiale Strebeboegen zwischen den Kapellen
        for (double a : buttressAngles) {
            double rad = Math.toRadians(a);
            for (int r = 13; r <= 23; r++) {
                int x = (int) Math.round(Math.cos(rad) * r), z = APSE_Z + (int) Math.round(Math.sin(rad) * r);
                int upper = (int) Math.round(33 - (r - 13) * 0.22);
                p(x, upper, z, this.st.dressed);
                p(x, upper - 1, z, this.st.carved);
            }
        }
        // Statuen in den Kapellen, Blick zur Apsis
        for (int i = 0; i < chapels.length; i++) {
            double rad = Math.toRadians(chapels[i]);
            int x = (int) Math.round(Math.cos(rad) * (CHAPEL_RING + 2));
            int z = APSE_Z + (int) Math.round(Math.sin(rad) * (CHAPEL_RING + 2));
            p(x, 0, z, this.st.carved);
            statues.add(new StatueSpot(x + 0.5, this.fl + 1, z + 0.5, yawTo(x + 0.5, z + 0.5, 0.5, APSE_Z + 0.5), i % 3,
                    this.st.heaven ? 1 : 3));
        }
        altar();
    }

    private void chapel(int x, int z, double d, double localAng, double chapelAng) {
        if (d <= CHAPEL_R - 0.5) {
            double h = 9 + 6 * arch(d / CHAPEL_R);
            int y0 = (int) Math.ceil(h - 0.15);
            p(x, y0, z, d < 1.2 ? this.st.boss : angRib(localAng + 360, 45, d, 0.45) ? this.st.rib
                    : (hash(x, y0, z, 7) < 0.05 ? this.st.star : this.st.vault));
            for (int k = 1; k <= 4; k++) p(x, y0 + k, z, this.st.vault);
            p(x, -1, z, d < 1.5 ? this.st.accent : this.st.floor);
        } else {
            // Kapellenmauer mit drei Lanzettfenstern nach aussen
            double outward = Math.abs(((localAng - chapelAng) % 360 + 540) % 360 - 180);
            boolean window = outward < 70 && (Math.abs(outward) < 8 || Math.abs(outward - 45) < 8);
            for (int dy = 0; dy <= 16; dy++) {
                Object m = ashlar(x, dy, z);
                if (dy == 0 || dy == 15) m = this.st.dressed;
                if (window && dy >= 3 && dy <= 12) m = windowGlass((int) Math.round((outward < 22 ? outward : outward - 45) / 6.0), dy);
                p(x, dy, z, m);
            }
        }
        // Kegeldach
        double top = 17 + (CHAPEL_R + 1 - d) * 1.2;
        p(x, (int) Math.round(top), z, this.st.roof);
        p(x, (int) Math.round(top) - 1, z, this.st.roof);
    }

    private void roofCone(int x, int z, double r) {
        if (r > 13) return;
        int top = 37 + (int) Math.round((13 - r) * 1.4);
        p(x, top, z, this.st.roof);
        p(x, top - 1, z, this.st.roof);
    }

    private Object apseFloor(int x, int z, double r) {
        if (Math.abs(r - 7) < 0.5) return this.st.floorLine;
        return Math.floorMod(x + z, 2) == 0 ? this.st.floor : this.st.floor2;
    }

    private static boolean angRib(double ang, double step, double r, double width) {
        double off = ((ang % step) + step) % step;
        off = Math.min(off, step - off);
        return Math.toRadians(off) * r < width;
    }

    /** Bogenlaenge vom Winkel ang zur naechsten Rippe im Abstand step (bzw. zu einem festen Winkel). */
    private static double arcTo(double ang, double step, double r) {
        double off = ((ang % step) + step) % step;
        off = Math.min(off, step - off);
        return Math.toRadians(off) * r;
    }

    private static double nearest(double ang, double[] list) {
        double best = 999;
        for (double a : list) {
            double d = Math.abs(((ang - a) % 360 + 540) % 360 - 180);
            best = Math.min(best, d);
        }
        return best;
    }

    private static float yawTo(double x, double z, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    // ---------------------------------------------------------------- Westwerk

    private void westwork(List<StatueSpot> statues) {
        int f = FACADE_Z;
        // Tuerme
        for (int side = -1; side <= 1; side += 2) tower(side);
        // Mittelteil der Fassade: Mauer z 40..46, |x| <= 12, bis zum Giebel
        for (int x = -12; x <= 12; x++) {
            int ax = Math.abs(x);
            for (int z = f - 6; z <= f; z++) {
                int gableTop = 57 + (int) Math.round((12 - ax) * 1.2);
                for (int dy = 0; dy <= gableTop; dy++) {
                    Object m = ashlar(x, dy, z);
                    if (dy == 0 || dy == 26 || dy == 33 || dy == 51 || dy == 57) m = this.st.dressed;
                    p(x, dy, z, m);
                }
                if (z == f) p(x, gableTop + 1, z, this.st.carved);
            }
        }
        // Hauptportal: gestufte Laibungen (Archivolten), Tympanon, Trumeau
        for (int z = f - 6; z <= f; z++) {
            int k = z - (f - 4);                     // -2..4: davor Tuer, dann 5 Ringe nach aussen weiter
            int hw = 3 + Math.max(0, k), h = 9 + 2 * Math.max(0, k);
            for (int x = -9; x <= 9; x++) {
                for (int dy = 0; dy <= 22; dy++) {
                    boolean open = pointed(x, dy, hw, h);
                    boolean ring = !open && pointed(x, dy, hw + 1, h + 2) && k >= 0;
                    if (open) {
                        Object m = AIR;
                        if (k < 0 && z == f - 5 && dy >= 7) m = dy == 9 && Math.abs(x) <= 1 ? this.st.accent : this.st.carved;   // Tympanon
                        if (k < 0 && x == 0 && dy <= 6 && z == f - 5) m = this.st.column;                                   // Trumeau
                        p(x, dy, z, m);
                    } else if (ring) {
                        p(x, dy, z, (dy + k) % 3 == 0 ? this.st.carved : this.st.column);
                    }
                }
            }
        }
        // Wimperg ueber dem Hauptportal
        for (int dy = 20; dy <= 28; dy++) {
            int hw = 9 - (dy - 20);
            for (int x = -hw; x <= hw; x++) {
                boolean edge = Math.abs(x) >= hw - 1;
                p(x, dy, f + 1, edge ? this.st.carved : this.st.dressed);
            }
            if (hw >= 1) p(hw + 1, dy, f + 1, this.st.slab);
            if (hw >= 1) p(-hw - 1, dy, f + 1, this.st.slab);
        }
        p(0, 29, f + 1, this.st.carved);
        p(0, 30, f + 1, this.st.heaven ? "minecraft:end_rod[facing=up]" : this.st.accent);
        // Koenigsgalerie ueber die ganze Breite (mit den Tuermen): Nischen mit Figuren
        for (int x = -BUTTRESS_HALF; x <= BUTTRESS_HALF; x++) {
            for (int dy = 27; dy <= 32; dy++) {
                Object m;
                if (dy == 32) m = Math.floorMod(x, 2) == 0 ? this.st.carved : this.st.dressed;
                else if (Math.floorMod(x, 3) == 0) m = this.st.column;
                else m = AIR;
                p(x, dy, f, m);
                if (Math.floorMod(x, 3) != 0 && dy < 32) {
                    // Figur in der Nische
                    p(x, dy, f - 1, dy == 31 ? this.st.carved : (dy >= 28 ? this.st.column : this.st.dressed));
                }
            }
        }
        // Grosse Rosette
        int rc = 40;
        for (int x = -11; x <= 11; x++) {
            for (int dy = rc - 11; dy <= rc + 11; dy++) {
                double r = Math.hypot(x, dy - rc);
                if (r > 10.5) continue;
                if (r > 9.5) {
                    p(x, dy, f, this.st.carved);
                    continue;
                }
                for (int z = f - 3; z <= f; z++) p(x, dy, z, AIR);
                p(x, dy, f - 4, rose10(x, dy - rc, r));
                for (int z = f - 6; z <= f - 5; z++) p(x, dy, z, AIR);
            }
        }
        // Arkadengalerie ueber der Rosette
        for (int x = -12; x <= 12; x++) {
            for (int dy = 52; dy <= 56; dy++) {
                Object m = (Math.floorMod(x, 2) == 0 || dy == 56) ? this.st.column : AIR;
                if (dy == 56) m = this.st.dressed;
                p(x, dy, f, m);
                if (m == AIR) p(x, dy, f - 1, this.st.dressed);
            }
            p(x, 57, f + 1, Math.floorMod(x, 2) == 0 ? this.st.slab : this.st.wall);
        }
        for (int x = -12; x <= 12; x++) {                          // Gesimse der Mittelfassade
            p(x, 51, f + 1, Math.floorMod(x, 2) == 0 ? this.st.slab : this.st.carved);
            if (Math.abs(x) > 10) p(x, 26, f + 1, this.st.carved);
        }
        // Senkrechte Dienste (Lisenen) ueber die ganze Fassadenhoehe, wie in Koeln oder Kiel
        for (int x : new int[]{-11, -7, 7, 11}) {
            for (int dy = 1; dy <= 56; dy++) {
                if (dy >= 19 && dy <= 29 && Math.abs(x) <= 9) continue;        // Wimperg
                if (get(x, dy, f + 1) == null) p(x, dy, f + 1, dy % 12 == 0 ? this.st.carved : this.st.shaft);
            }
        }
        // Statuen: auf dem Trumeau und an den Gewaenden des Hauptportals, Blick nach Sueden
        p(0, 0, f - 3, this.st.carved);
        statues.add(new StatueSpot(0.5, this.fl + 1, f - 3 + 0.5, 0f, 1, 0));
        for (int i = 0; i < 2; i++) {
            for (int side = -1; side <= 1; side += 2) {
                int x = side * (5 + i), z = f - 1 + i;
                p(x, 0, z, this.st.carved);
                statues.add(new StatueSpot(x + 0.5, this.fl + 1, z + 0.5, 0f, i == 0 ? 0 : 2, 0));
            }
        }
    }

    private Object rose10(int ox, int oy, double r) {
        if (r < 1.5) return this.st.accent;
        if (Math.abs(r - 4.5) < 0.5 || Math.abs(r - 7.5) < 0.45) return this.st.carved;
        double a = Math.toDegrees(Math.atan2(oy, ox));
        double step = r < 4.5 ? 45 : 22.5;
        double s = ((a % step) + step) % step;
        if (s < step * 0.09 || s > step * 0.91) return this.st.column;
        return roseGlass(r, a, step);
    }

    /** Westturm: Schaft mit Eckpfeilern, Fenstern, Glockengeschoss, Zinnen, Fialen, Helm bzw. Dornenkrone. */
    private void tower(int side) {
        int x0 = 13, x1 = BUTTRESS_HALF, z0 = TOWER_Z0, z1 = FACADE_Z;
        int top = 70;
        int cxa = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        for (int ax = x0; ax <= x1; ax++) {
            int x = side * ax;
            for (int z = z0; z <= z1; z++) {
                boolean shell = ax <= x0 + 1 || ax >= x1 - 1 || z <= z0 + 1 || z >= z1 - 1;
                boolean corner = (ax <= x0 + 2 || ax >= x1 - 2) && (z <= z0 + 2 || z >= z1 - 2);
                if (!shell && !corner) {
                    if (Math.floorMod(ax + z, 7) == 0) p(x, -1, z, this.st.floorLine);
                    p(x, 24, z, this.st.smooth);                                    // Zwischenboden
                    p(x, 50, z, this.st.smooth);
                    p(x, top, z, this.st.smooth);                                   // Turmdach
                    continue;
                }
                int faceAlong = (ax <= x0 + 1 || ax >= x1 - 1) ? z - cz : ax - cxa;   // Position entlang der Wand
                boolean outer = ax >= x1 - 1 || z >= z1 - 1 || z <= z0 + 1 || ax <= x0 + 1;
                for (int dy = 0; dy <= top; dy++) {
                    Object m = ashlar(x, dy, z);
                    if (dy % 12 == 0) m = this.st.dressed;
                    if (corner) m = (dy % 12 == 0) ? this.st.carved : this.st.dressed;
                    else if (outer) {
                        int a = Math.abs(faceAlong);
                        // Seitenportal (Sueden) wie das Hauptportal, kleiner
                        if (z >= z1 - 1 && pointed(ax - cxa, dy, 2 + (z == z1 ? 1 : 0), 8 + (z == z1 ? 1 : 0))) {
                            m = (z == z1 && !pointed(ax - cxa, dy, 2, 8)) ? this.st.carved : AIR;
                        }
                        // Lanzettfenster ueber drei Geschosse
                        else if (a <= 2 && ((dy >= 13 && dy <= 21) || (dy >= 36 && dy <= 46))) {
                            boolean mullion = a == 0 && dy <= (dy < 30 ? 19 : 44);
                            m = mullion ? this.st.column : (a == 2 && (dy == 21 || dy == 46) ? this.st.dressed : windowGlass(a, dy));
                            if (!(ax >= x1 - 1 || z >= z1 - 1 || z <= z0 + 1) && !mullion) m = AIR;   // innen Laibung
                        }
                        // Glockengeschoss: hohe Schalloeffnungen
                        else if (a <= 3 && dy >= 53 && dy <= 66 && a != 0) {
                            m = (dy == 66 || (a == 3 && dy >= 64)) ? this.st.dressed : AIR;
                        }
                        // Durchgang vom Turm ins Seitenschiff
                        else if (z <= z0 + 1 && ax >= 15 && ax <= 19 && dy <= 9) m = AIR;
                    }
                    p(x, dy, z, m);
                }
                // Zinnen
                if (outer && !corner) p(x, top + 1, z, Math.floorMod(ax + z, 2) == 0 ? this.st.slab : this.st.dressed);
            }
        }
        // Strebepfeiler vor der Fassade, nach oben zurueckgestuft, mit Fialen
        for (int ax : new int[]{x0, x0 + 1, x1 - 1, x1}) {
            boolean outerPier = ax >= x1 - 1;
            int x = side * ax;
            for (int dy = outerPier ? -PLINTH : 0; dy <= 62; dy++) {
                p(x, dy, z1 + 1, dy % 12 == 0 ? this.st.carved : (dy % 12 == 11 ? this.st.slab : this.st.dressed));
                if (outerPier && dy <= 34) p(x, dy, z1 + 2, dy == 34 ? this.st.slab : (dy % 12 == 0 ? this.st.carved : this.st.dressed));
            }
            if (ax == x1 - 1 || ax == x0) pinnacle(side * (ax == x0 ? x0 : x1 - 1) + (ax == x0 ? 0 : 0), 63, z1 + 1, 6);
        }
        // Lisenen auf der Turmflanke (Ost- bzw. Westseite) neben den Fenstern
        for (int zz : new int[]{cz - 3, cz + 3}) {
            for (int dy = -PLINTH; dy <= 68; dy++) {
                if (get(side * (x1 + 1), dy, zz) == null) p(side * (x1 + 1), dy, zz, dy % 12 == 0 ? this.st.carved : this.st.shaft);
            }
            slimPinnacle(side * (x1 + 1), 69, zz, 5);
        }
        // Lisenen neben den Turmfenstern
        for (int ax : new int[]{cxa - 3, cxa + 3}) {
            for (int dy = 1; dy <= 68; dy++) {
                if (dy >= 9 && dy <= 18) continue;
                if (get(side * ax, dy, z1 + 1) == null) p(side * ax, dy, z1 + 1, dy % 12 == 0 ? this.st.carved : this.st.shaft);
            }
        }
        // Wimperg ueber dem Seitenportal
        for (int dy = 10; dy <= 17; dy++) {
            int hw = 5 - (dy - 10) * 5 / 7;
            for (int o = -hw; o <= hw; o++) {
                p(side * (cxa + o), dy, z1 + 1, Math.abs(o) >= hw - 1 ? this.st.carved : this.st.dressed);
            }
        }
        p(side * cxa, 18, z1 + 1, this.st.heaven ? "minecraft:end_rod[facing=up]" : this.st.accent);
        for (int dy = 2; dy <= 66; dy++) {
            if (dy % 12 != 0) continue;
            for (int ax = x0; ax <= x1; ax++) if (dy > 18 || Math.abs(ax - cxa) > 5) p(side * ax, dy, z1 + 1, Math.floorMod(ax, 2) == 0 ? this.st.slab : this.st.carved);   // Gesimse
        }
        // Eckfialen
        for (int[] c : new int[][]{{x0 + 1, z0 + 1}, {x1 - 1, z0 + 1}, {x0 + 1, z1 - 1}, {x1 - 1, z1 - 1}}) {
            pinnacle(side * c[0], top + 1, c[1], 12);
        }
        if (this.st.heaven) spire(side * cxa, top + 1, cz, 5, 30);
        else crown(side * cxa, top + 1, cz, 5);
    }

    // ---------------------------------------------------------------- Innenausstattung

    private void interior(List<StatueSpot> statues) {
        // Mittelschiff: Laeufer, Kirchenbaenke, Labyrinth (wie in Chartres)
        int labZ = TOWER_Z0 - 2;
        for (int z = CROSSING_Z1 + 1; z <= TOWER_Z0 + 7; z++) {
            for (int x = -9; x <= 9; x++) {
                int ax = Math.abs(x);
                double lr = Math.hypot(x, z - labZ);
                if (lr <= 9.5) p(x, -1, z, labyrinth(x, z - labZ, lr));
                else if (ax == 2 || ax == 9) p(x, -1, z, this.st.floorLine);
                else if (Math.floorMod(x + z, 2) == 0) p(x, -1, z, this.st.floor2);
                if (ax <= 1 && z < labZ - 10 && lr > 9.5) p(x, 0, z, ax == 1 ? this.st.carpetEdge : this.st.carpet);
                // AR9 (0.59): Baenke durch das ganze Mittelschiff, von der Vierung bis vor die Chor-Empore
                if (ax >= 3 && ax <= 8 && z >= PEW_Z0 && z <= PEW_Z1 && Math.floorMod(z, 2) == 0) {
                    // Bank: Sitz mit Lehne (Treppe), an den Enden Wangen aus Treppen quer
                    if (ax == 3 || ax == 8) p(x, 0, z, this.st.pew + "[facing=" + ((ax == 3) == (x > 0) ? "west" : "east") + ",half=bottom]");
                    else p(x, 0, z, this.st.pew + "[facing=south,half=bottom]");
                }
            }
            // 0.59.4: nur noch jeder zweite Leuchter (z = 7 und 19), keiner mehr vor den Turmhallen (z = 31)
            if (bc(z) == 0 && z <= LOFT_Z0 - 8 && Math.floorMod(z - 7, 12) == 0) {
                chandelier(0, z, NAVE_CHANDELIER_DY);
                chandelier(-16, z, 7);
                chandelier(16, z, 7);
            }
        }
        // Chor (Arena): Boden mit Laengsbaendern, Kronleuchter, Chorgestuehl
        for (int z = APSE_Z; z < CROSSING_Z0; z++) {
            for (int x = -9; x <= 9; x++) {
                Object m = (Math.abs(x) == 4 || Math.abs(x) == 8) ? this.st.floorLine : (Math.floorMod(x + z, 2) == 0 ? this.st.floor : this.st.floor2);
                p(x, -1, z, m);
            }
            if (bc(z) == 0 && Math.floorMod(z + 35, 12) == 0) {        // 0.59.4: nur jeder zweite (z = -35, -47)
                chandelier(0, z, 18);
                chandelier(-16, z, 7);
                chandelier(16, z, 7);
            }
            // Chorgestuehl an beiden Seiten, mit Luecken (Deckung im Kampf, aber kein Labyrinth)
            if (z >= APSE_Z + 2 && z <= CROSSING_Z0 - 2 && bc(z) <= 1) {
                for (int side = -1; side <= 1; side += 2) {
                    p(side * 8, 0, z, this.st.pew + "[facing=" + (side > 0 ? "east" : "west") + ",half=bottom]");
                    p(side * 9, 0, z, this.st.dressed);
                    p(side * 9, 1, z, this.st.wall + "[north=low,south=low,up=false]");
                }
            }
        }
        // Vierung und Querhaus
        int cz = (CROSSING_Z0 + CROSSING_Z1) / 2;
        crownChandelier(0, cz, CROWN_DY);                               // 0.59.4: grosser Radleuchter in der Vierung
        for (int x = 26; x <= 33; x += 7) {                              // 0.59.4: der an den Querhausportalen (x 40) entfaellt
            chandelier(x, cz, 14);
            chandelier(-x, cz, 14);
        }
        // Statuen in den Arkadenoeffnungen zwischen den Pfeilern (0.59.6, vorher in den Seitenschiffen), auf der
        // Bruestung der Arkade stehend, Blick zum Mittelschiff
        int[] lines = {7, 13, 19};
        for (int i = 0; i < lines.length; i++) {
            for (int side = -1; side <= 1; side += 2) {
                int x = side * 11, z = lines[i];
                p(x, 0, z, this.st.carved);
                statues.add(new StatueSpot(x + 0.5, this.fl + 1, z + 0.5, yawTo(x + 0.5, z + 0.5, 0.5, z + 0.5), i,
                        this.st.heaven ? 0 : 3));
            }
        }
    }

    /**
     * Kronleuchter: Kette vom Gewoelbe herab, unten ein Kreuz aus Platten mit Kerzen an den Enden und haengenden
     * Laternen darunter, in der Mitte eine Laterne. bottom = Hoehe der Platten ueber dem Boden.
     */
    /** Unterkante des grossen Radleuchters in der Vierung (ueber den Balkonen, unter den Bogen). */
    static final int CROWN_DY = 19;

    /**
     * 0.59.4: grosser Radleuchter in der Vierung (nach dem Vorbild der romanischen Radleuchter): ein goldener Reif mit
     * Radius 6 und acht Tuermchen, darueber ein zweiter Reif mit Radius 3, in der Mitte eine goldene Saeule mit Laterne;
     * vier Speichenketten und vier Haengeketten zu einem Kreuz oben, von dort die Kette zum Gewoelbe.
     */
    private void crownChandelier(int cx, int cz, int b) {
        String slabTop = this.st.slab.replace("type=bottom", "type=top");
        String chainX = "minecraft:iron_chain[axis=x]", chainZ = "minecraft:iron_chain[axis=z]";
        int hang = b + 8;                                                  // Hoehe des Kreuzes oben
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double r = Math.hypot(dx, dz);
                int x = cx + dx, z = cz + dz;
                // aeusserer Reif: Gold, darauf Kerzen, unten ein Rand aus Platten
                if (r >= 5.5 && r < 6.5) {
                    p(x, b, z, this.st.accent);
                    p(x, b - 1, z, slabTop);
                    p(x, b + 1, z, this.st.candle + "[candles=" + (Math.floorMod(dx + dz, 2) == 0 ? 4 : 2) + ",lit=true]");
                }
                // innerer Reif hoeher
                if (r >= 2.5 && r < 3.5) {
                    p(x, b + 4, z, this.st.accent);
                    p(x, b + 5, z, this.st.candle + "[candles=3,lit=true]");
                }
            }
        }
        // acht Tuermchen auf dem aeusseren Reif (alle 45 Grad), darunter je eine Laterne
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            int x = cx + (int) Math.round(6 * Math.sin(a)), z = cz + (int) Math.round(6 * Math.cos(a));
            p(x, b + 1, z, this.st.carved);
            p(x, b + 2, z, this.st.accent);
            p(x, b + 3, z, this.st.standLantern);
            p(x, b - 2, z, this.st.lantern);
        }
        // Mitte: goldene Saeule, unten Laterne, Speichen zum aeusseren Reif
        for (int dy = b - 1; dy <= b + 6; dy++) p(cx, dy, cz, dy == b + 6 ? this.st.carved : this.st.accent);
        p(cx, b - 2, cz, this.st.lantern);
        for (int k = 1; k <= 5; k++) {
            p(cx + k, b, cz, chainX);
            p(cx - k, b, cz, chainX);
            p(cx, b, cz + k, chainZ);
            p(cx, b, cz - k, chainZ);
        }
        // Haengeketten von den vier Achspunkten des Reifs nach oben, oben ein Kreuz aus Platten, darueber die Kette
        int[][] ax = {{6, 0}, {-6, 0}, {0, 6}, {0, -6}};
        for (int[] q : ax) {
            for (int dy = b + 4; dy < hang; dy++) p(cx + q[0], dy, cz + q[1], this.st.chain);
            for (int k = 1; k <= 6; k++) p(cx + Integer.signum(q[0]) * k, hang, cz + Integer.signum(q[1]) * k, k == 6 ? this.st.accent : slabTop);
        }
        p(cx, hang, cz, this.st.accent);
        for (int dy = b + 7; dy < hang; dy++) p(cx, dy, cz, this.st.accent);
        int top = hang + 1;
        while (top < 110 && get(cx, top, cz) == null) top++;
        if (top < 110) for (int dy = hang + 1; dy < top; dy++) p(cx, dy, cz, this.st.chain);
    }

    private void chandelier(int x, int z, int bottom) {
        int top = bottom + 1;
        while (top < 90 && get(x, top, z) == null) top++;
        if (top >= 90) return;
        for (int dy = bottom + 1; dy < top; dy++) p(x, dy, z, this.st.chain);
        String slabTop = this.st.slab.replace("type=bottom", "type=top");
        p(x, bottom, z, this.st.accent);
        p(x, bottom - 1, z, this.st.lantern);
        int[][] arms = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] a : arms) {
            for (int k = 1; k <= 2; k++) p(x + a[0] * k, bottom, z + a[1] * k, slabTop);
            p(x + a[0] * 2, bottom + 1, z + a[1] * 2, this.st.candle + "[candles=3,lit=true]");
            p(x + a[0] * 2, bottom - 1, z + a[1] * 2, this.st.lantern);
            p(x + a[0], bottom + 1, z + a[1], this.st.candle + "[candles=1,lit=true]");
        }
    }

    /**
     * Hochaltar in der Apsis: zwei Stufen, Altartisch mit Antependium, Kerzen und Kreuz (Himmel) bzw. Schaedeln und
     * Seelenlaterne (Hoelle), dahinter ein Retabel mit drei hinterleuchteten Glasfeldern, Fialen und Wimperg.
     */
    private void altar() {
        int a = APSE_Z;
        for (int x = -6; x <= 6; x++) {
            for (int z = a - 9; z <= a - 1; z++) {
                if (Math.hypot(x, z - a) > 9.2) continue;
                if (z == a - 1) p(x, 0, z, stair("north", false));
                else p(x, 0, z, Math.abs(x) == 6 ? this.st.carved : this.st.smooth);
                if (Math.abs(x) <= 4 && z <= a - 3) {
                    if (z == a - 3) p(x, 1, z, stair("north", false));
                    else p(x, 1, z, Math.abs(x) == 4 ? this.st.carved : this.st.smooth);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            p(x, 1, a - 2, this.st.carpet);
            p(x, 2, a - 4, this.st.carpet);
        }
        // Altartisch (Mensa)
        for (int x = -3; x <= 3; x++) {
            for (int z = a - 6; z <= a - 5; z++) {
                Object m = Math.abs(x) == 3 ? this.st.carved : (x == 0 && z == a - 5 ? this.st.accent : this.st.smooth);
                p(x, 2, z, m);
                p(x, 3, z, this.st.slab);
            }
        }
        p(-3, 4, a - 5, this.st.candle + "[candles=4,lit=true]");
        p(3, 4, a - 5, this.st.candle + "[candles=4,lit=true]");
        p(-2, 4, a - 6, this.st.candle + "[candles=2,lit=true]");
        p(2, 4, a - 6, this.st.candle + "[candles=2,lit=true]");
        if (this.st.heaven) {
            p(0, 4, a - 6, this.st.accent);
            for (int dy = 5; dy <= 8; dy++) p(0, dy, a - 6, "minecraft:end_rod[facing=up]");
            p(-1, 7, a - 6, "minecraft:end_rod[facing=west]");
            p(1, 7, a - 6, "minecraft:end_rod[facing=east]");
        } else {
            p(0, 4, a - 6, this.st.accent);
            p(0, 5, a - 6, this.st.standLantern);
            p(-1, 4, a - 5, "minecraft:wither_skeleton_skull[rotation=0]");
            p(1, 4, a - 5, "minecraft:wither_skeleton_skull[rotation=0]");
        }
        // Retabel
        int zf = a - 8, zb = a - 9;
        for (int x = -6; x <= 6; x++) {
            int ax = Math.abs(x);
            for (int dy = 2; dy <= 19; dy++) {
                boolean centre = ax <= 1 && dy >= 4 && pointed(x, dy - 4, 1, 7);
                boolean sideP = ax >= 3 && ax <= 5 && dy >= 4 && pointed(ax - 4, dy - 4, 1, 4);
                boolean panel = centre || sideP;
                boolean frame = !panel && (retPanel(x - 1, dy) || retPanel(x + 1, dy) || retPanel(x, dy - 1) || retPanel(x, dy + 1));
                Object front;
                if (panel) front = windowGlass(ax <= 1 ? x : ax - 4, dy);
                else if (frame) front = this.st.accent;
                else if (dy <= 3) front = dy == 2 ? this.st.carved : this.st.dressed;
                else if (ax == 2 || ax == 6) front = dy <= 12 ? this.st.shaft : (dy == 13 ? this.st.carved : null);
                else if (dy <= 12) front = this.st.smooth;
                else if (ax <= 15 - dy + 1 && dy <= 16) front = ax == 15 - dy + 1 ? stair(x > 0 ? "west" : "east", false) : this.st.carved;
                else front = null;
                if (front != null) p(x, dy, zf, front);
                if (dy <= 12 || (front != null && ax <= 2)) p(x, dy, zb, panel ? this.st.glow : this.st.smooth);
            }
            if (ax == 2 || ax == 6) {
                if (this.st.heaven) p(x, 14, zf, "minecraft:end_rod[facing=up]");
                else p(x, 14, zf, this.st.candle + "[candles=1,lit=true]");
            }
        }
        if (this.st.heaven) {
            p(0, 17, zf, this.st.accent);
            p(0, 18, zf, "minecraft:end_rod[facing=up]");
        } else {
            p(0, 17, zf, Material.NETHERRACK);
            p(0, 18, zf, Material.FIRE);
        }
        // Kandelaber vor den Stufen
        for (int side = -1; side <= 1; side += 2) {
            int x = side * 7, z = a + 1;
            p(x, 0, z, this.st.carved);
            p(x, 1, z, this.st.shaft);
            p(x, 2, z, this.st.shaft);
            p(x, 3, z, this.st.accent);
            p(x, 4, z, this.st.candle + "[candles=4,lit=true]");
            p(side * 4, 1, a - 2, "minecraft:lectern[facing=south]");
        }
    }

    private static boolean retPanel(int x, int dy) {
        int ax = Math.abs(x);
        return (ax <= 1 && dy >= 4 && pointed(x, dy - 4, 1, 7)) || (ax >= 3 && ax <= 5 && dy >= 4 && pointed(ax - 4, dy - 4, 1, 4));
    }

    private Object labyrinth(int ox, int oz, double r) {
        if (r < 1.5) return this.st.accent;
        int ring = (int) Math.round(r / 1.5);
        boolean onRing = Math.abs(r - ring * 1.5) < 0.38;
        double a = Math.toDegrees(Math.atan2(oz, ox));
        if (a < 0) a += 360;
        boolean gap = Math.abs(a - (ring % 2 == 0 ? 90 : 270)) < 14;   // Durchgaenge abwechselnd
        boolean spoke = Math.abs(ox) < 0.6 && oz < 0 && r > 2;          // Achse wie in Chartres
        if ((onRing && !gap) || spoke) return this.st.floorLine;
        return this.st.floor;
    }

    // ---------------------------------------------------------------- AR1: Balkone (Varianten zum Ausprobieren, 0.59.3)

    /** Eigene Mauern (Ressourcenpaket): Harzziegelmauer = Goldmauer, Schlammziegelmauer = Quarzmauer. Durchschiessbar. */
    public static final String GOLD_WALL = "minecraft:resin_brick_wall", QUARTZ_WALL = "minecraft:mud_brick_wall";
    /** Balkon-Varianten: a Kanzel, b Podest, c Pfeilernische, d klein plus 2 im Langhaus, e offen (0.59.2). */
    public static final List<String> BALCONY_VARIANTS = List.of("a", "b", "c", "d", "e");
    /** Standard, bis Patrick sich entschieden hat. */
    public static final String DEFAULT_BALCONY = "b";            // 0.59.4: von Patrick gewaehlt
    private static String balconyVariant = DEFAULT_BALCONY;
    private static String balconyRail = "";                   // "" = Standard der Variante, sonst "gold" oder "quarz"

    /** Variante und Mauer fuer den naechsten Bau setzen (vom CathedralManager vor jedem Bau). */
    public static void balconyStyle(String variant, String rail) {
        balconyVariant = variant != null && BALCONY_VARIANTS.contains(variant) ? variant : DEFAULT_BALCONY;
        balconyRail = rail == null ? "" : rail;
    }

    /** Bereiche um alle moeglichen Balkone (relativ: x0, x1, z0, z1, dy0, dy1), fuer den Umbau ohne Neubau. */
    public static List<int[]> balconyBoxes() {
        List<int[]> out = new ArrayList<>();
        for (int sx = -1; sx <= 1; sx += 2) {
            int vx = sx > 0 ? 9 : -8;
            out.add(new int[]{sx > 0 ? vx - 6 : vx - 13, sx > 0 ? vx + 13 : vx + 6, -10, 5, 0, 16});      // sued (bis z 5)
            out.add(new int[]{sx > 0 ? vx - 6 : vx - 13, sx > 0 ? vx + 13 : vx + 6, -33, -18, 0, 16});    // nord, gespiegelt
            out.add(new int[]{sx > 0 ? 3 : -13, sx > 0 ? 13 : -3, NAVE_BALCONY_Z - 5, NAVE_BALCONY_Z + 5, 2, 16});
        }
        return out;
    }

    /** Fussboden der Balkone ueber dem Kirchenboden. */
    public static final int BALCONY_DY = 8;
    /** Variante d: Jochlinie der zwei Zusatzbalkone im Langhaus. */
    static final int NAVE_BALCONY_Z = 16;
    /** Unterkante (Platten) der Kronleuchter im Mittelschiff; die Laternen haengen einen Block tiefer. */
    static final int NAVE_CHANDELIER_DY = 23;
    /** Baenke im Mittelschiff (jede zweite Reihe). */
    static final int PEW_Z0 = CROSSING_Z1 + 2, PEW_Z1 = 30;

    // ---------------- 0.65: Kronleuchter (fuer Zerstoerung durch Ophaniel) ----------------

    /** Kleine Leuchter: x, z, Unterkante (dy) – wie {@code chandelier(...)} im Bau (Langhaus, Chor, Querhaus). */
    private static final int[][] SMALL_CHANDELIERS = {
            {0, 7, CathedralBuilder.NAVE_CHANDELIER_DY}, {-16, 7, 7}, {16, 7, 7}, {0, 19, CathedralBuilder.NAVE_CHANDELIER_DY}, {-16, 19, 7}, {16, 19, 7},
            {0, -35, 18}, {-16, -35, 7}, {16, -35, 7}, {0, -47, 18}, {-16, -47, 7}, {16, -47, 7},
            {26, -14, 14}, {-26, -14, 14}, {33, -14, 14}, {-33, -14, 14}};

    /** Mitte der Vierung (z) = goldenes Viereck im Boden und Radleuchter darueber. */
    public static int crossingZ() {
        return (CROSSING_Z0 + CROSSING_Z1) / 2;
    }

    private static boolean chandelierMaterial(org.bukkit.Material m) {
        String n = m.name();
        return n.contains("CHAIN") || n.contains("LANTERN") || n.contains("CANDLE") || n.equals("QUARTZ_SLAB")
                || m == org.bukkit.Material.GOLD_BLOCK || m == org.bukkit.Material.CHISELED_QUARTZ_BLOCK;
    }

    /**
     * 0.65: Gehoert diese Zelle (Bauplan x, Hoehe ueber dem Boden dy, z) zu einem Kronleuchter? Liefert die Nummer des
     * Leuchters (0 = Radleuchter der Vierung, 1.. = kleine) oder -1. Ketten ueber dem Leuchter zaehlen mit.
     */
    public static int chandelierAt(int x, int dy, int z, org.bukkit.Material m) {
        if (!chandelierMaterial(m)) return -1;
        int cz = crossingZ();
        double r = Math.hypot(x, z - cz);
        if (r <= 7.2 && dy >= CROWN_DY - 2 && dy <= CROWN_DY + 8) return 0;
        boolean axis = (x == 0 && z == cz) || (Math.abs(x) == 6 && z == cz) || (x == 0 && Math.abs(z - cz) == 6);
        if (axis && dy > CROWN_DY + 8 && dy < CROWN_DY + 40 && m.name().contains("CHAIN")) return 0;
        for (int i = 0; i < SMALL_CHANDELIERS.length; i++) {
            int[] c = SMALL_CHANDELIERS[i];
            int ax = Math.abs(x - c[0]), az = Math.abs(z - c[1]);
            if (ax <= 2 && az <= 2 && dy >= c[2] - 1 && dy <= c[2] + 1 && (ax == 0 || az == 0)) return i + 1;
            if (ax == 0 && az == 0 && dy > c[2] + 1 && dy < c[2] + 50 && m.name().contains("CHAIN")) return i + 1;
        }
        return -1;
    }

    /** Kasten eines Leuchters: {x0, x1, dy0, dy1, z0, z1} (Ketten darueber bis zu 12 Bloecke). */
    public static int[] chandelierBox(int id) {
        if (id == 0) {
            int cz = crossingZ();
            return new int[]{-7, 7, CROWN_DY - 2, CROWN_DY + 8 + 12, cz - 7, cz + 7};
        }
        int[] c = SMALL_CHANDELIERS[id - 1];
        return new int[]{c[0] - 2, c[0] + 2, c[2] - 1, c[2] + 13, c[1] - 2, c[1] + 2};
    }

    /** AR17 (0.64): erste Bankreihe (z) im Mittelschiff – fuer die betenden Engel im Auftakt. */
    public static int pewFirstZ() {
        return PEW_Z0;
    }
    /** Chor-Empore ueber dem Hauptportal: Vorderkante, Boden, zweite (erhoehte) Reihe, Orgel. */
    public static final int LOFT_Z0 = 33, LOFT_DY = 12, LOFT_ROW2_Z = 36, ORGAN_Z = 38;

    /** Ein Balkon: Bezugspunkt (Pfeilerecke bzw. Pfeilerflaeche), Richtung in den Raum, Eck- oder Wandbalkon. */
    private record Balcony(double vx, double vz, int dx, int dz, boolean corner) {
        double u(int x) { return (x + 0.5 - vx) * dx; }
        double v(int z) { return (z + 0.5 - vz) * dz; }
        int x(double u) { return (int) Math.floor(vx + u * dx); }
        int z(double v) { return (int) Math.floor(vz + v * dz); }
        /** Liegt die Zelle im Pfeiler? Eckbalkon: Quadrant hinter der Ecke; Wandbalkon: hinter der Flaeche. */
        boolean pier(double u, double v) { return corner ? u < 0 && v < 0 : u < 0; }
        /** Abstand vom Bezugspunkt (Wandbalkon: v ist der Abstand entlang der Wand, ohne Vorzeichen). */
        double d(double u, double v) { return Math.hypot(u, corner ? v : Math.abs(v)); }
    }

    /** Form je Variante: Bodenradius, Mauer ab, Nische, Podest, Plaetze (u, v). */
    private record Shape(double r, double rail, boolean niche, boolean dais, double[][] spots) {}

    private static Shape shape(String variant, boolean corner) {
        return switch (variant) {
            case "b" -> new Shape(3.4, 2.75, false, true, new double[][]{{1.3, -0.7}, {0.95, 0.95}, {-0.7, 1.3}});
            case "c" -> new Shape(2.3, 1.4, true, false, new double[][]{{-0.9, -0.9}, {0.8, -0.6}, {-0.6, 0.8}});
            case "d" -> corner ? new Shape(2.6, 1.9, false, false, new double[][]{{1.2, -0.7}, {-0.7, 1.2}})
                               : new Shape(2.6, 1.9, false, false, new double[][]{{1.2, 0.0}});
            case "e" -> {
                double r = 3.0, w = 1.2, h = Math.sqrt(r * r - w * w), c = r / Math.sqrt(2);
                yield new Shape(3.6, 99, false, false, new double[][]{{h, -w}, {c, c}, {-w, h}});
            }
            default -> new Shape(3.0, 2.25, false, false, new double[][]{{1.55, -0.85}, {1.15, 1.15}, {-0.85, 1.55}});
        };
    }

    /**
     * AR1: Balkone fuer die Uriel-Engel. Vier Eckbalkone an den Innenecken der Vierungspfeiler (Blick ins Langhaus, ins
     * Querhaus und in den Chor), bei Variante d zusaetzlich zwei Wandbalkone im Langhaus. Die Bruestungen sind aus den
     * eigenen Gold- bzw. Quarzmauern; Lichtbaelle, Pfeile und die Sicht der Engel gehen durch sie hindurch (ShootThrough).
     * Plaetze werden so sortiert, dass erst jeder Balkon einen Engel bekommt.
     */
    private void balconies(List<StatueSpot> spots) {
        String v = balconyVariant;
        String railMat = switch (balconyRail) {
            case "gold" -> GOLD_WALL;
            case "quarz" -> QUARTZ_WALL;
            default -> v.equals("a") || v.equals("d") ? QUARTZ_WALL : GOLD_WALL;
        };
        String lipTop = this.st.slab.replace("type=bottom", "type=top");
        double cz = (CROSSING_Z0 + CROSSING_Z1 + 1) / 2.0;
        List<Balcony> list = new ArrayList<>();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                list.add(new Balcony(sx > 0 ? 9.0 : -8.0, sz > 0 ? CROSSING_Z1 - 2.0 : CROSSING_Z0 + 3.0, -sx, -sz, true));
            }
        }
        if (v.equals("d")) {
            for (int sx = -1; sx <= 1; sx += 2) list.add(new Balcony(sx > 0 ? 10.0 : -9.0, NAVE_BALCONY_Z + 0.5, -sx, 1, false));
        }
        List<List<StatueSpot>> per = new ArrayList<>();
        for (Balcony b : list) {
            Shape s = shape(v, b.corner());
            java.util.Set<Long> rails = new java.util.HashSet<>();
            int span = (int) Math.ceil(s.r()) + 2;
            int cx0 = b.x(0), cz0 = b.z(0);
            for (int x = cx0 - span; x <= cx0 + span; x++) {
                for (int z = cz0 - span; z <= cz0 + span; z++) {
                    double u = b.u(x), w = b.v(z), d = b.d(u, w);
                    boolean inPier = b.pier(u, w);
                    boolean nicheCell = s.niche() && inPier && u > -2 && w > -2;
                    if (inPier && !nicheCell) continue;
                    if (!nicheCell && d > s.r()) continue;
                    // 0.59.4: am Anschluss der Treppe (Pfeilerseite zum Querhaus) keine Mauer, dort geht es hinunter
                    boolean stairJoin = b.corner() && u < -1 && w > 0 && w < 2;
                    boolean rail = !inPier && d > s.rail() && !stairJoin;
                    boolean dais = s.dais() && d <= 2.0;
                    p(x, BALCONY_DY, z, rail && s.rail() < 99 ? this.st.carved : (d > s.r() - 0.75 && s.rail() >= 99 ? this.st.accent : this.st.smooth));
                    if (nicheCell) {
                        for (int dy = 1; dy <= 4; dy++) p(x, BALCONY_DY + dy, z, AIR);
                        p(x, BALCONY_DY + 5, z, this.st.accent);                          // goldener Sturz der Nische
                    }
                    if (dais) {
                        p(x, BALCONY_DY + 1, z, d <= 1.4 ? this.st.smooth : stair(towards(b, x, z), false));
                    }
                    if (rail) rails.add(cellKey(x, z));
                    // Konsole unter dem Balkon (nicht unter der Nische, die steht im Pfeiler)
                    if (inPier) continue;
                    if (d > s.r() - 0.6) p(x, BALCONY_DY - 1, z, lipTop);
                    else {
                        p(x, BALCONY_DY - 1, z, this.st.dressed);
                        if (d <= s.r() * 0.6) p(x, BALCONY_DY - 2, z, this.st.carved);
                        if (d <= s.r() * 0.38) p(x, BALCONY_DY - 3, z, this.st.accent);
                    }
                }
            }
            // Bruestung: Mauern mit Verbindungen zu Nachbarmauern und zum Pfeiler, Pfosten in Gold
            for (long key : rails) {
                int x = (int) (key >> 32), z = (int) key;
                boolean n = rails.contains(cellKey(x, z - 1)) || solid(b, s, b.u(x), b.v(z - 1));
                boolean sth = rails.contains(cellKey(x, z + 1)) || solid(b, s, b.u(x), b.v(z + 1));
                boolean e = rails.contains(cellKey(x + 1, z)) || solid(b, s, b.u(x + 1), b.v(z));
                boolean wst = rails.contains(cellKey(x - 1, z)) || solid(b, s, b.u(x - 1), b.v(z));
                double u = b.u(x), w = b.v(z);
                boolean straight = (n && sth && !e && !wst) || (e && wst && !n && !sth);
                boolean post = !straight || (b.corner() && Math.abs(u - w) < 0.6) || (!b.corner() && Math.abs(w) < 0.6);
                String mat = post && railMat.equals(QUARTZ_WALL) && !straight ? GOLD_WALL : railMat;
                if (b.corner() && Math.abs(u - w) < 0.6 || (!b.corner() && Math.abs(w) < 0.6)) mat = GOLD_WALL;
                p(x, BALCONY_DY + 1, z, mat + "[north=" + (n ? "low" : "none") + ",south=" + (sth ? "low" : "none")
                        + ",east=" + (e ? "low" : "none") + ",west=" + (wst ? "low" : "none") + ",up=" + post + ",waterlogged=false]");
                if (b.corner() ? Math.abs(u - w) < 0.6 : Math.abs(w) < 0.6) p(x, BALCONY_DY + 2, z, this.st.candle + "[candles=3,lit=true]");
            }
            if (b.corner()) balconyStair(b);
            // Laterne unter der Konsole
            p(b.x(b.corner() ? 0.5 : 1.5), BALCONY_DY - 4, b.z(b.corner() ? 0.5 : 0.0), this.st.lantern);
            if (s.rail() >= 99) p(b.x(0.5), BALCONY_DY + 1, b.z(0.5), this.st.candle + "[candles=4,lit=true]");
            // Plaetze
            List<StatueSpot> mine = new ArrayList<>();
            int up = s.dais() ? 2 : 1;
            for (double[] q : s.spots()) {
                double x = b.vx() + q[0] * b.dx(), z = b.vz() + q[1] * b.dz();
                double tz = b.corner() ? cz : z;
                mine.add(new StatueSpot(x, this.fl + BALCONY_DY + up, z, yawTo(x, z, 0.5, tz), 0, 0));
            }
            // Eckplatz zuerst (Variante a, b, e: Index 1), damit jeder Balkon zuerst seinen Eckengel bekommt
            if (mine.size() == 3 && !s.niche()) mine.add(0, mine.remove(1));
            per.add(mine);
        }
        for (int i = 0; ; i++) {
            boolean any = false;
            for (List<StatueSpot> m : per) {
                if (i < m.size()) {
                    spots.add(m.get(i));
                    any = true;
                }
            }
            if (!any) break;
        }
    }

    /**
     * 0.59.5: Treppe zum Eckbalkon, zwei Bloecke breit um den Vierungspfeiler herum: oben ein Absatz neben dem
     * Balkon (Pfeilerseite zur Vierung), dann um die aeussere Pfeilerecke, an der Querhausseite hinunter, um die
     * naechste Ecke und an der Rueckseite bis zum Boden. Neun Stufen, jede einen Block tiefer; der hohe Teil ist
     * unterlaufbar, aussen ein Gelaender aus Goldmauer.
     */
    private void balconyStair(Balcony b) {
        // Abschnitte in Balkon-Koordinaten (u, v): Zellen, Hoehe des Blocks, Aufstiegsrichtung (du, dv); Absatz = full
        record Part(double[] us, double[] vs, int h, int du, int dv, boolean full) {}
        double[] band = {-4.5, -5.5};
        List<Part> parts = List.of(
                new Part(new double[]{-3.5}, new double[]{0.5, 1.5}, BALCONY_DY, 0, 0, true),
                new Part(band, new double[]{0.5, 1.5}, BALCONY_DY, 1, 0, false),
                new Part(band, new double[]{-0.5}, BALCONY_DY - 1, 0, 1, false),
                new Part(band, new double[]{-1.5}, BALCONY_DY - 2, 0, 1, false),
                new Part(band, new double[]{-2.5}, BALCONY_DY - 3, 0, 1, false),
                new Part(band, new double[]{-3.5, -4.5}, BALCONY_DY - 4, 0, 1, false),
                new Part(new double[]{-3.5}, new double[]{-3.5, -4.5}, BALCONY_DY - 5, -1, 0, false),
                new Part(new double[]{-2.5}, new double[]{-3.5, -4.5}, BALCONY_DY - 6, -1, 0, false),
                new Part(new double[]{-1.5}, new double[]{-3.5, -4.5}, BALCONY_DY - 7, -1, 0, false),
                new Part(new double[]{-0.5}, new double[]{-3.5, -4.5}, BALCONY_DY - 8, -1, 0, false));
        java.util.Map<Long, Integer> path = new java.util.HashMap<>();
        for (Part pt : parts) {
            String facing = pt.du() != 0 ? ((pt.du() * b.dx()) > 0 ? "east" : "west") : ((pt.dv() * b.dz()) > 0 ? "south" : "north");
            for (double u : pt.us()) {
                for (double v : pt.vs()) {
                    int x = b.x(u), z = b.z(v), h = pt.h();
                    int from = h >= 4 ? h - 2 : 0;
                    for (int dy = from; dy < h; dy++) {
                        Object m = dy == from && from > 0 ? ribStair(facing, true) : (dy == h - 1 ? this.st.carved : this.st.dressed);
                        p(x, dy, z, m);
                    }
                    p(x, h, z, pt.full() ? this.st.smooth : stair(facing, false));
                    for (int dy = h + 1; dy <= h + 3; dy++) p(x, dy, z, AIR);
                    path.put(cellKey(x, z), h);
                }
            }
        }
        // Gelaender aussen: Zellen neben dem Lauf, die weder Lauf noch Pfeiler noch Balkon sind
        java.util.Map<Long, Integer> rails = new java.util.HashMap<>();
        for (var e : path.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
            if (e.getValue() < 2) continue;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                int rx = x + d[0], rz = z + d[1];
                long k = cellKey(rx, rz);
                double u = b.u(rx), v = b.v(rz);
                if (path.containsKey(k) || b.pier(u, v) || v > 0 && u > -3) continue;
                rails.merge(k, e.getValue() + 1, Math::max);
            }
        }
        for (var e : rails.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
            boolean n = rails.containsKey(cellKey(x, z - 1)), so = rails.containsKey(cellKey(x, z + 1));
            boolean ea = rails.containsKey(cellKey(x + 1, z)), we = rails.containsKey(cellKey(x - 1, z));
            boolean straight = (n && so && !ea && !we) || (ea && we && !n && !so);
            p(x, e.getValue(), z, GOLD_WALL + "[north=" + (n ? "low" : "none") + ",south=" + (so ? "low" : "none") + ",east="
                    + (ea ? "low" : "none") + ",west=" + (we ? "low" : "none") + ",up=" + !straight + ",waterlogged=false]");
        }
    }

    /** Steht dort Pfeiler (ohne die ausgehoehlte Nische)? */
    private static boolean solid(Balcony b, Shape s, double u, double v) {
        return b.pier(u, v) && !(s.niche() && u > -2 && v > -2);
    }

    private static long cellKey(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    /** Treppe am Podestrand: Rueckseite (hohe Seite) zeigt zur Pfeilerecke. */
    private static String towards(Balcony b, int x, int z) {
        double ddx = b.vx() - (x + 0.5), ddz = b.vz() - (z + 0.5);
        if (Math.abs(ddx) >= Math.abs(ddz)) return ddx > 0 ? "east" : "west";
        return ddz > 0 ? "south" : "north";
    }

    // ---------------------------------------------------------------- AR2: Chor-Empore mit Orgel

    /**
     * AR2 (0.59): Empore innen ueber dem Hauptportal (wie eine Orgelempore), ueber die ganze Breite des Mittelschiffs.
     * Vorn eine Bruestung mit goldenen Pfosten, zwei Reihen fuer je vier Gabriel-Engel (die hintere eine Stufe hoeher),
     * dahinter die Orgel mit Pfeifen unter der grossen Rosette. Getragen von einer Bogenreihe ueber dem Eingang.
     */
    private void choirLoft(List<StatueSpot> spots) {
        int f = FACADE_Z, back = f - 7;                                  // Innenseite der Fassade: z = 39
        String rail = this.st.wall + "[east=low,west=low,up=false]";
        for (int x = -9; x <= 9; x++) {
            int ax = Math.abs(x);
            // Boden und Unterzug
            for (int z = LOFT_Z0; z <= back; z++) p(x, LOFT_DY, z, z == LOFT_Z0 ? this.st.carved : this.st.smooth);
            p(x, LOFT_DY - 1, LOFT_Z0, this.st.dressed);
            p(x, LOFT_DY - 1, LOFT_Z0 + 1, ribStair("north", true));
            // Bruestung
            boolean post = ax % 3 == 0;
            p(x, LOFT_DY + 1, LOFT_Z0, post ? this.st.accent : rail);
            if (ax == 0 || ax == 6) p(x, LOFT_DY + 2, LOFT_Z0, this.st.candle + "[candles=3,lit=true]");
            // zweite Reihe eine Stufe hoeher
            for (int z = LOFT_ROW2_Z; z < ORGAN_Z; z++) p(x, LOFT_DY + 1, z, z == LOFT_ROW2_Z ? stair("north", false) : this.st.smooth);
            // Bogenreihe darunter: Saeulen bei |x| = 5 und an der Wand, Mittelbogen ueber dem Gang zum Portal
            if (ax == 5 || ax == 9) {
                p(x, 0, LOFT_Z0, this.st.carved);
                for (int dy = 1; dy < LOFT_DY - 2; dy++) p(x, dy, LOFT_Z0, ax == 9 ? this.st.shaft : this.st.column);
                p(x, LOFT_DY - 2, LOFT_Z0, this.st.carved);
            } else {
                double t = ax < 5 ? ax / 5.0 : (ax - 7) / 2.0;              // 0 in der Bogenmitte, 1 am Kaempfer
                int open = ax < 5 ? 7 + (int) Math.round(3 * arch(t)) : 6 + (int) Math.round(2 * arch(Math.abs(t)));
                for (int dy = open + 1; dy <= LOFT_DY - 2; dy++) p(x, dy, LOFT_Z0, dy == open + 1 ? this.st.rib : this.st.dressed);
            }
            // Orgel: Gehaeuse unten, Pfeifen davor, Rueckwand
            int top = organTop(ax);
            // Rueckwand in Gewoelbefarbe (die Pfeifen heben sich davon ab), oben ein Gesims
            for (int dy = LOFT_DY + 1; dy <= top + 2; dy++) {
                Object m = dy <= LOFT_DY + 3 ? this.st.carved : (dy >= top + 1 ? this.st.dressed : this.st.vault);
                p(x, dy, back, m);
            }
            p(x, top + 3, back, this.st.slab);
            for (int dy = LOFT_DY + 1; dy <= LOFT_DY + 3; dy++) p(x, dy, ORGAN_Z, dy == LOFT_DY + 3 ? this.st.carved : this.st.dressed);
            if (ax % 2 == 0 || ax == 9) {
                // Pfeife: Fuss, goldenes Labium, Koerper, Deckel; Tuerme (Mitte und aussen) mit Goldkrone
                int pipeTop = ax == 9 ? top - 3 : top;
                for (int dy = LOFT_DY + 4; dy <= pipeTop; dy++) {
                    Object m = dy == LOFT_DY + 5 ? this.st.accent : (dy == pipeTop ? this.st.carved : this.st.column);
                    p(x, dy, ORGAN_Z, m);
                }
                p(x, pipeTop + 1, ORGAN_Z, ax == 0 || ax == 8 ? this.st.accent : this.st.slab);
            }
        }
        // Plaetze (0.60.1): zwei Reihen zu je acht, versetzt (vorn ungerade x, hinten gerade x ohne die Mitte, dort steht
        // der Orgeltisch), Blick nach Norden zum Altar. Reihenfolge von der Mitte nach aussen, erst vorn, dann hinten,
        // damit wenige Engel mittig stehen.
        int[][] rows = {{-1, 1, -3, 3, -5, 5, -7, 7}, {-2, 2, -4, 4, -6, 6, -8, 8}};
        for (int i = 0; i < 2; i++) {
            double z = i == 0 ? LOFT_Z0 + 2.0 : LOFT_ROW2_Z + 1.0;
            int dy = i == 0 ? LOFT_DY + 1 : LOFT_DY + 2;
            for (int x : rows[i]) spots.add(new StatueSpot(x + 0.5, this.fl + dy, z, 180f, 1, 0));
        }
    }

    /** Wendeltreppen zur Chor-Empore: Schacht zwischen Empore und Turm (x = 10..12, z = 35..39), Mitte der Spindel. */
    static final int SPIRAL_AX = 11, SPIRAL_Z = 36;

    /**
     * 0.59.5: links und rechts eine geschlossene Wendeltreppe zur Chor-Empore, im schmalen Schacht zwischen Empore und
     * Turmwand (x = +-10..12, z = 35..39). Spindel aus Quarzsaeule, 13 Stufen rund um die Spindel, ringsum nur Waende,
     * kein Gelaender. Eingang unten von der Seite unter der Empore (Vorraum z = 38..39), oben tritt man bei z = 35
     * seitlich auf die Empore.
     */
    private void choirStairs() {
        // Ring um die Spindel (3 x 3) im Uhrzeigersinn von oben, so dass die letzte Stufe an der Empore liegt
        int[][] ring = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};
        int lastIdx = 0;                                                  // (-1, -1): x = 10, z = 35, neben der Empore
        int steps = LOFT_DY + 1;                                          // Stufen auf Hoehe 0 .. 12
        for (int side = -1; side <= 1; side += 2) {
            final int sd = side;
            java.util.function.IntUnaryOperator X = ax -> sd * ax;
            // Huelle: Waende des Schachts (Seite zur Kirche unter der Empore, Trennwand zum Vorraum oben, Dach)
            for (int z = 35; z <= 39; z++) {
                for (int dy = 0; dy <= LOFT_DY - 1; dy++) {
                    boolean door = z >= 38 && dy <= 2;                    // Eingang zum Vorraum
                    p(X.applyAsInt(9), dy, z, door ? AIR : (dy == 0 ? this.st.carved : this.st.dressed));
                }
            }
            for (int ax = 10; ax <= 12; ax++) {
                for (int dy = 3; dy <= LOFT_DY + 3; dy++) p(X.applyAsInt(ax), dy, 38, this.st.dressed);
                for (int z = 38; z <= 39; z++) {
                    for (int dy = 0; dy <= 2; dy++) p(X.applyAsInt(ax), dy, z, AIR);
                    p(X.applyAsInt(ax), 3, z, this.st.dressed);
                }
                for (int z = 35; z <= 37; z++) p(X.applyAsInt(ax), LOFT_DY + 4, z, this.st.dressed);
            }
            // oben neben dem Austritt: Wand zur Empore (z = 36..37), Austritt bei z = 35 offen
            for (int z = 36; z <= 37; z++) for (int dy = LOFT_DY + 1; dy <= LOFT_DY + 3; dy++) p(X.applyAsInt(9), dy, z, this.st.dressed);
            for (int dy = LOFT_DY + 1; dy <= LOFT_DY + 3; dy++) p(X.applyAsInt(9), dy, 35, AIR);
            p(X.applyAsInt(9), LOFT_DY + 4, 35, this.st.carved);
            // Spindel
            for (int dy = 0; dy <= LOFT_DY + 3; dy++) p(X.applyAsInt(SPIRAL_AX), dy, SPIRAL_Z, this.st.column);
            // Luft im Schacht, dann die Stufen
            for (int[] c : ring) for (int dy = 0; dy <= LOFT_DY + 3; dy++) p(X.applyAsInt(SPIRAL_AX + c[0]), dy, SPIRAL_Z + c[1], AIR);
            for (int i = 0; i < steps; i++) {
                int idx = Math.floorMod(lastIdx - (steps - 1) + i, ring.length);
                int[] c = ring[idx], up = ring[Math.floorMod(idx + 1, ring.length)];
                int ax = SPIRAL_AX + c[0], z = SPIRAL_Z + c[1];
                // Aufstieg zur naechsten Zelle; die oberste Stufe steigt zur Empore hin (Richtung Mitte)
                int ddx = i == steps - 1 ? -1 : up[0] - c[0], ddz = i == steps - 1 ? 0 : up[1] - c[1];
                int wx = sd * ddx;
                String facing = Math.abs(ddx) >= Math.abs(ddz) ? (wx > 0 ? "east" : "west") : (ddz > 0 ? "south" : "north");
                p(X.applyAsInt(ax), i, z, stair(facing, false));
                if (i >= 1) p(X.applyAsInt(ax), i - 1, z, ribStair(facing, true));
                if (i % 3 == 0 && i + 3 <= LOFT_DY + 3) p(X.applyAsInt(ax), i + 3, z, this.st.light);
            }
            p(X.applyAsInt(11), 2, 39, this.st.light);
        }
    }

    /**
     * 0.59.6: Patricks Umbauten aus der Testwelt (Datei {@code cathedral/vorlagen.txt} im Plugin): die beiden suedlichen
     * Balkontreppen und Pfeilerseiten, gespiegelt auch fuer die beiden noerdlichen (z' = -28 - z), und die beiden
     * Wendeltreppen zur Empore. Jede Zelle der Vorlage wird gesetzt, auch Luft. Balkone nur bei Variante b.
     */
    private void templates() {
        for (String[] t : TEMPLATES) {
            if (t[0].startsWith("balkon_") && !balconyVariant.equals("b")) continue;
            int x = Integer.parseInt(t[1]), dy = Integer.parseInt(t[2]), z = Integer.parseInt(t[3]);
            p(x, dy, z, t[4].equals("minecraft:air") ? AIR : t[4]);
        }
    }

    /** Vorlagen (Name, x, dy, z, Blockdaten), einmal aus der Plugin-Datei gelesen. */
    private static final List<String[]> TEMPLATES = loadTemplates();

    private static List<String[]> loadTemplates() {
        List<String[]> out = new ArrayList<>();
        try (var in = CathedralBuilder.class.getClassLoader().getResourceAsStream("cathedral/vorlagen.txt")) {
            if (in == null) return out;
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] t = line.trim().split(" ", 5);
                if (t.length == 5) out.add(t);
            }
        } catch (java.io.IOException e) {
            return out;
        }
        return out;
    }

    /** Hoehe der Orgelpfeifen (oberster Block) ueber dem Kirchenboden: Tuerme in der Mitte und aussen, Senken dazwischen. */
    private static int organTop(int ax) {
        int[] t = {27, 26, 24, 23, 22, 23, 24, 26, 28, 27};
        return t[Math.min(9, ax)];
    }

    /**
     * Lichtraster: unsichtbare Lichtbloecke ueberall im Innenraum (unter einem Dach, ueber dem Boden), damit die
     * Kathedrale hell ist und dort nichts spawnt. Sichtbare Lichter sind Kronleuchter, Sterne im Gewoelbe und Kerzen.
     */
    private void lights() {
        for (int x = -48; x <= 48; x += 4) {
            for (int z = APSE_Z - CHAPEL_RING - CHAPEL_R; z <= FACADE_Z; z += 4) {
                if (Math.floorMod(z, 4) != 1) continue;
                if (get(x, -1, z) == null) continue;               // kein Fussboden: aussen
                for (int dy : new int[]{2, 9, 18, 28}) {
                    if (get(x, dy, z) != null) continue;
                    boolean roofed = false;
                    for (int y = dy + 1; y <= dy + 70 && !roofed; y++) {
                        Object o = get(x, y, z);
                        if (o != null && o != AIR) roofed = true;
                    }
                    if (roofed) p(x, dy, z, this.st.light);
                }
            }
        }
    }

    // ---------------------------------------------------------------- Freitreppe und Vorplatz

    private void forecourt(int g, List<StatueSpot> statues, List<Spring> springs) {
        // Freitreppe: 3 Stufen von der Platzhoehe hinauf zum Portal
        for (int x = -16; x <= 16; x++) {
            for (int i = 0; i < PLINTH; i++) {
                int z = FACADE_Z + 1 + (PLINTH - 1 - i);
                int stepY = g + i;
                for (int y = g - 4; y < stepY; y++) put(x, y, z, this.st.smooth);
                if (Math.abs(x) == 16) put(x, stepY, z, this.st.dressed);
                else put(x, stepY, z, this.st.stairs + "[facing=north]");
            }
        }
        int hw = FORECOURT_HALF_WIDTH;
        for (int x = -hw; x <= hw; x++) {
            for (int z = STEPS_END_Z; z <= FORECOURT_END_Z; z++) {
                Object m;
                int ax = Math.abs(x);
                if (ax <= 2) m = this.st.floor;
                else if (ax == hw || z == FORECOURT_END_Z) m = this.st.dressed;
                else m = Math.floorMod(x / 3 + z / 3, 2) == 0 ? this.st.floor : this.st.floor2;
                for (int y = g - 4; y < g - 1; y++) put(x, y, z, this.st.smooth);
                put(x, g - 1, z, m);
                if (ax == hw && Math.floorMod(z, 3) == 0) {                   // Balustrade mit Pfosten
                    put(x, g, z, this.st.dressed);
                    put(x, g + 1, z, this.st.heaven ? this.st.lantern.replace("hanging=true", "hanging=false") : this.st.lantern.replace("hanging=true", "hanging=false"));
                } else if (ax == hw) put(x, g, z, this.st.wall);
            }
        }
        // Zwei Statuen auf hohen Sockeln, Blick nach Sueden
        for (int side = -1; side <= 1; side += 2) {
            int x = side * 9, z = 56;
            put(x, g, z, this.st.dressed);
            put(x, g + 1, z, this.st.carved);
            statues.add(new StatueSpot(x + 0.5, g + 2, z + 0.5, 0f, side < 0 ? 0 : 2, 0));
        }
        // Brunnen bzw. Lavabecken
        for (int side = -1; side <= 1; side += 2) {
            int cx = side * 16, cz = 59;
            for (int x = cx - 3; x <= cx + 3; x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    double d = Math.hypot(x - cx, z - cz);
                    if (d > 3.5) continue;
                    put(x, g - 2, z, this.st.dressed);
                    put(x, g - 1, z, d > 2.5 ? this.st.dressed : AIR);
                    if (d > 2.5) put(x, g, z, this.st.slab);
                }
            }
            if (this.st.heaven) {
                for (int y = g - 1; y <= g + 2; y++) put(cx, y, cz, this.st.column);
                put(cx, g + 3, cz, this.st.accent);
                springs.add(new Spring(cx, g + 4, cz, false));
            } else {
                springs.add(new Spring(cx + 1, g - 1, cz, true));
                for (int y = g - 1; y <= g + 2; y++) put(cx, y, cz, this.st.dressed);
                put(cx, g + 3, cz, Material.NETHERRACK);
                put(cx, g + 4, cz, Material.FIRE);
            }
        }
    }

    // ---------------------------------------------------------------- Garten (Himmel und Hoelle)

    private static final int FRONT_FOUNTAIN_Z = 81;
    private static final int AXIS_Z = (CROSSING_Z0 + CROSSING_Z1) / 2;       // Querachse durch die Querhausportale
    /** Brunnen: x, z, Radius des Beckens, Statue auf der Mittelsaeule. */
    private static final int[][] FOUNTAINS = {
            {0, FRONT_FOUNTAIN_Z, 7}, {50, 50, 6}, {-50, 50, 6}, {50, -52, 6}, {-50, -52, 6}, {76, AXIS_Z, 5}, {-76, AXIS_Z, 5}};

    /**
     * Grosser Garten um die Kathedrale, ein Kreis mit Radius {@link #GARDEN_R} um die Mitte (nach dem Vorbild der
     * Kieler Kathedrale aus Minecraft und barocker Schlossgaerten):
     * <ul>
     *   <li>Wege: rund um den Bau, eine Promenade am Aussenrand (mit Heckensaum), Alleen nach Sueden (Ankunft),
     *       Norden, Osten, Westen und auf den Diagonalen.</li>
     *   <li>Vorne ein Parterre mit Beeten (Heckenrahmen, Heckenraute, Blumenmuster) und dem grossen Brunnen.</li>
     *   <li>Sieben Brunnen mit Statuen, weitere Statuen an der Allee und an der Promenade.</li>
     *   <li>Seitlich Rasenflaechen mit Heckenboegen und Blumenbaendern, zwei Baumkreise aus grossen, eigens
     *       geformten Baeumen (keine Standardbaeume), Kegel bzw. Obelisken an den Alleen, Laternen und Baenke.</li>
     * </ul>
     * Himmel: Gras, weisse Wege, Hecken aus Laub, Blumen, Wasser. Hoelle: Karmesin-Nyzel, schwarze Wege, Hecken aus
     * Warzenblock, Wurzeln und Pilze, Lava.
     */
    private void garden(int g, List<Spring> springs, List<StatueSpot> statues) {
        int gy = g - 1;
        int R = GARDEN_R;
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double r = Math.hypot(x, z);
                if (r > R) continue;
                double dc = distance(x, z);
                if (dc <= 0.5) continue;                                     // Bau, Treppe, Vorplatz
                Object ground = this.st.lawn;
                Object top = null, top2 = null;
                int ax = Math.abs(x);
                double ang = Math.toDegrees(Math.atan2(z, x));
                if (dc <= 4.5) ground = dc > 3.6 ? this.st.pathEdge : this.st.path;              // Weg um den Bau
                else if (onAvenue(x, z, r)) ground = (ax == 0 && z > 0 && z % 2 == 0) ? this.st.pathInlay : this.st.path;
                else if (r > 96.5) {                                                            // Heckensaum
                    top = this.st.hedge;
                    if (r > 98.2) top2 = Math.floorMod(Math.round(ang), 9) == 0 ? this.st.hedgeAccent : this.st.hedge;
                } else if (r >= 92.5) ground = r < 93.3 || r > 95.8 ? this.st.pathEdge : this.st.path;   // Promenade
                else if (fountainPlaza(x, z) >= 0) ground = this.st.pathEdge;
                else if (z >= FORECOURT_END_Z + 1 && ax <= 64) {
                    Object[] gt = parterre(x, z);
                    ground = gt[0];
                    top = gt[1];
                } else {
                    // Rasen mit Heckenboegen und Blumenbaendern
                    if (Math.abs(r - 62) < 0.6 || Math.abs(r - 82) < 0.6) top = this.st.hedge;
                    else if (r > 63 && r < 64.4 || r > 83 && r < 84.4) {
                        top = ((int) Math.floor((ang + 360) / 6.0)) % 2 == 0 ? this.st.bandA : this.st.bandB;
                    } else if (((int) Math.floor(r / 4.0)) % 2 == 0 && r > 66 && r < 80) ground = this.st.lawnAlt;   // Rasenringe
                }
                put(x, gy, z, ground);
                put(x, gy - 1, z, this.st.soil);
                // darueber frei (auch Gras und Blumen der Weltgenerierung kommen weg)
                put(x, g, z, top != null ? top : AIR);
                put(x, g + 1, z, top2 != null ? top2 : AIR);
            }
        }
        // Brunnen mit Statuen
        for (int[] f : FOUNTAINS) fountain(f[0], f[1], f[2], g, springs, statues);
        // Statuen an der Hauptallee und an der Promenade (je an einer Allee)
        for (int zz : new int[]{70, 91}) {
            for (int side = -1; side <= 1; side += 2) {
                pedestalStatue(side * 6, zz, g, yawTo(side * 6 + 0.5, zz + 0.5, 0.5, zz + 0.5), statues, zz == 70 ? 2 : 0);   // Blick zur Allee
            }
        }
        for (int a : new int[]{0, 45, 135, 180, 225, 270, 315}) {
            double rad = Math.toRadians(a);
            double tx = -Math.sin(rad), tz = Math.cos(rad);                          // tangential versetzt neben die Allee
            int x = (int) Math.round(Math.cos(rad) * 90 + tx * 5), z = (int) Math.round(Math.sin(rad) * 90 + tz * 5);
            double ax0 = Math.cos(rad) * 90, az0 = Math.sin(rad) * 90;           // Punkt auf der Allee
            if (a == 0 || a == 180) {
                z = AXIS_Z + 5;
                az0 = AXIS_Z;
            }
            pedestalStatue(x, z, g, yawTo(x + 0.5, z + 0.5, ax0 + 0.5, az0 + 0.5), statues, a / 45 % 3);   // Blick zur Allee
        }
        // Laternen und Baenke an den Alleen
        for (int k = FORECOURT_END_Z + 4; k <= 90; k += 9) {
            if (Math.abs(k - FRONT_FOUNTAIN_Z) <= 10) continue;
            for (int side = -1; side <= 1; side += 2) {
                lamp(side * 5, k, g);
                for (int d = 2; d <= 3; d++) put(side * 5, g, k + d, bench(side > 0 ? "east" : "west"));
            }
        }
        for (int k = 56; k <= 90; k += 8) {
            if (Math.abs(k - 76) <= 7) continue;
            for (int side = -1; side <= 1; side += 2) {
                lamp(side * k, AXIS_Z - 3, g);
                lamp(side * k, AXIS_Z + 3, g);
            }
        }
        // Grosse Baeume: aeusserer Kreis abwechselnd, innerer Kreis, Kegel bzw. Obelisken an den Allee-Eingaengen
        for (int a = 0; a < 360; a += 9) {
            if (nearAvenueAngle(a, 7)) continue;
            double rad = Math.toRadians(a);
            int x = (int) Math.round(Math.cos(rad) * 88), z = (int) Math.round(Math.sin(rad) * 88);
            if (a / 9 % 2 == 0) bigRoundTree(x, g, z);
            else blossomTree(x, g, z);
        }
        for (int a = 7; a < 360; a += 15) {
            if (nearAvenueAngle(a, 8)) continue;
            double rad = Math.toRadians(a);
            int x = (int) Math.round(Math.cos(rad) * 72), z = (int) Math.round(Math.sin(rad) * 72);
            if (distance(x, z) < 12 || (z >= FORECOURT_END_Z - 4 && Math.abs(x) <= 66) || fountainPlaza(x, z) >= -3) continue;
            bigRoundTree(x, g, z);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int[] c : new int[][]{{7, FORECOURT_END_Z + 2}, {7, 94}, {57, AXIS_Z - 5}, {57, AXIS_Z + 5}, {4, APSE_Z - 37}}) {
                cypress(side * c[0], g, c[1]);
            }
        }
    }

    /** Liegt die Stelle auf einer der Alleen (Sueden, Norden, Osten/Westen, Diagonalen)? */
    private static boolean onAvenue(int x, int z, double r) {
        int ax = Math.abs(x), az = Math.abs(z);
        if (z > 0 && ax <= 3) return true;                                    // Hauptallee zur Ankunft
        if (z < APSE_Z && ax <= 2) return true;                               // hinter dem Chor
        if (Math.abs(z - AXIS_Z) <= 2 && ax >= 48) return true;               // Querachse
        return r >= 40 && Math.abs(ax - az) <= 1;                             // Diagonalen
    }

    private static boolean nearAvenueAngle(int a, int tol) {
        for (int c : new int[]{0, 45, 90, 135, 180, 225, 270, 315}) {
            int d = Math.abs(((a - c) % 360 + 540) % 360 - 180);
            if (d <= tol) return true;
        }
        return false;
    }

    /** Abstand zum Rand des naechsten Brunnenplatzes (negativ = darauf), Platz = Becken + 2. */
    private static double fountainPlaza(int x, int z) {
        double best = 99;
        for (int[] f : FOUNTAINS) best = Math.min(best, Math.hypot(x - f[0], z - f[1]) - (f[2] + 2));
        return -best;
    }

    /**
     * Beet im vorderen Parterre: vier Spalten (|x| 5..30 und 32..62) in zwei Reihen beiderseits des Brunnens.
     * Heckenrahmen, Heckenraute, darin Ringe aus zwei Blumen, Mitte, Ecken. Liefert {Boden, Bewuchs}.
     */
    private Object[] parterre(int x, int z) {
        int ax = Math.abs(x);
        if (ax == 31 || Math.abs(z - FRONT_FOUNTAIN_Z) <= 2) return new Object[]{this.st.path, null};
        double cx = ax < 31 ? 17.5 : 47, hu = ax < 31 ? 13 : 15.5;
        boolean front = z < FRONT_FOUNTAIN_Z;
        double cz = front ? (FORECOURT_END_Z + 1 + FRONT_FOUNTAIN_Z - 3) / 2.0 : (FRONT_FOUNTAIN_Z + 3 + 92) / 2.0;
        double hv = front ? (FRONT_FOUNTAIN_Z - 3 - (FORECOURT_END_Z + 1)) / 2.0 : (92 - (FRONT_FOUNTAIN_Z + 3)) / 2.0;
        double nu = (ax - cx) / hu, nv = (z - cz) / hv;
        if (Math.abs(nu) > 0.93 || Math.abs(nv) > 0.84) return new Object[]{this.st.lawn, this.st.hedge};
        double dd = Math.abs(nu) * 0.85 + Math.abs(nv);
        double rr = Math.hypot(nu * 1.3, nv);
        if (Math.abs(dd - 0.62) < 0.1) return new Object[]{this.st.lawn, this.st.hedge};
        if (rr < 0.18) return new Object[]{this.st.lawn, this.st.hedgeAccent};
        if (rr < 0.32) return new Object[]{this.st.lawn, this.st.flowerA};
        if (dd < 0.62) return new Object[]{this.st.lawn, ((int) (dd * 9)) % 2 == 0 ? this.st.flowerB : this.st.flowerC};
        if (Math.hypot(Math.abs(nu) - 0.93, Math.abs(nv) - 0.84) < 0.42) return new Object[]{this.st.lawnAlt, this.st.flowerD};
        return new Object[]{this.st.lawn, null};
    }

    /** Rundes Brunnenbecken mit Rand, Mittelsaeule mit Statue und vier Speiern (Wasser bzw. Lava). */
    private void fountain(int fx, int fz, int r, int g, List<Spring> springs, List<StatueSpot> statues) {
        int gy = g - 1;
        for (int x = fx - r - 3; x <= fx + r + 3; x++) {
            for (int z = fz - r - 3; z <= fz + r + 3; z++) {
                double d = Math.hypot(x - fx, z - fz);
                if (d > r + 2.5) continue;
                if (d > r + 0.5) {
                    put(x, gy, z, d > r + 1.5 ? this.st.pathEdge : this.st.path);              // Platz
                    continue;
                }
                put(x, gy - 1, z, this.st.rim);
                if (d > r - 0.5) {
                    put(x, gy, z, this.st.rim);
                    put(x, g, z, this.st.slab);
                } else put(x, gy, z, this.st.fluid);
            }
        }
        // Saeule mit Statue
        for (int y = gy; y <= g + 1; y++) put(fx, y, fz, this.st.column);
        put(fx, g + 2, fz, this.st.carved);
        statues.add(new StatueSpot(fx + 0.5, g + 3, fz + 0.5, fx == 0 && fz > 0 ? 0f : yawTo(fx + 0.5, fz + 0.5, 0.5, 0.5), Math.floorMod(fx + fz, 3), 0));
        // Speier: kleine Sockel, auf denen eine Quelle sitzt
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            put(fx + d[0], gy, fz + d[1], this.st.rim);
            put(fx + d[0], g, fz + d[1], this.st.carved);
            springs.add(new Spring(fx + d[0], g + 1, fz + d[1], this.st.fluid == Material.LAVA));
        }
        // Laternen am Platzrand
        for (int[] d : new int[][]{{r + 2, 0}, {-r - 2, 0}, {0, r + 2}, {0, -r - 2}}) {
            if (onAvenue(fx + d[0], fz + d[1], Math.hypot(fx + d[0], fz + d[1]))) continue;
            lamp(fx + d[0], fz + d[1], g);
        }
    }

    private void pedestalStatue(int x, int z, int g, float yaw, List<StatueSpot> statues, int variant) {
        put(x, g - 1, z, this.st.pathEdge);
        put(x, g, z, this.st.dressed);
        put(x, g + 1, z, this.st.carved);
        statues.add(new StatueSpot(x + 0.5, g + 2, z + 0.5, yaw, Math.floorMod(variant, 3), this.st.heaven ? 1 : 3));
    }

    private void lamp(int x, int z, int g) {
        put(x, g, z, this.st.carved);
        put(x, g + 1, z, this.st.shaft);
        put(x, g + 2, z, this.st.shaft);
        put(x, g + 3, z, this.st.standLantern);
    }

    private String bench(String facing) {
        return this.st.pew + "[facing=" + facing + ",half=bottom]";
    }

    /**
     * Grosser Kugelbaum (Himmel): Stamm aus 2x2 hellen Birkenstaemmen mit Aesten, grosse runde Krone aus Azaleenlaub
     * mit Blueten, zwei Nebenkronen. Hoelle: Riesenpilz aus Karmesinstielen mit Hut aus Warzenbloecken,
     * Pilzlichtern und herabhaengenden Ranken.
     */
    private void bigRoundTree(int x, int g, int z) {
        if (this.st.heaven) {
            for (int y = g; y <= g + 9; y++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++)
                put(x + dx, y, z + dz, "minecraft:stripped_birch_log[axis=y]");
            put(x - 1, g + 7, z, "minecraft:stripped_birch_log[axis=x]");
            put(x + 2, g + 8, z + 1, "minecraft:stripped_birch_log[axis=x]");
            leafBlob(x + 0.5, g + 13, z + 0.5, 6.2, 5.0, 0.22, LEAVES, LEAVES_FLOWER);
            leafBlob(x - 3.5, g + 9, z + 0.5, 3.0, 2.6, 0.22, LEAVES, LEAVES_FLOWER);
            leafBlob(x + 4.5, g + 10, z + 1.5, 3.0, 2.6, 0.22, LEAVES, LEAVES_FLOWER);
        } else {
            for (int y = g; y <= g + 10; y++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++)
                put(x + dx, y, z + dz, "minecraft:crimson_stem[axis=y]");
            double cx = x + 0.5, cz = z + 0.5;
            int cy = g + 11;
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    double d = Math.hypot(dx - 0.5 + 0.5, dz) / 6.8;
                    if (d > 1) continue;
                    int h = (int) Math.round(4 * Math.sqrt(1 - d * d));       // Hut: flache Kuppel
                    int bx = (int) Math.floor(cx + dx), bz = (int) Math.floor(cz + dz);
                    for (int k = 0; k <= h; k++) {
                        boolean shell = k == h || d > 0.85;
                        if (!shell && k > 0) continue;
                        put(bx, cy + k, bz, hash(bx, cy + k, bz, 13) < 0.08 ? Material.SHROOMLIGHT : Material.NETHER_WART_BLOCK);
                    }
                    if (d > 0.55 && hash(bx, cy, bz, 14) < 0.22) {
                        int len = 1 + (int) (hash(bx, cy, bz, 15) * 4);
                        for (int k = 1; k <= len; k++) {
                            put(bx, cy - k, bz, k == len ? "minecraft:weeping_vines[age=25]" : "minecraft:weeping_vines_plant");
                        }
                    }
                }
            }
        }
    }

    /** Bluetenbaum (Himmel: Kirsche mit drei rosa Kronen) bzw. Wirrpilz (Hoelle: tuerkiser Hut). */
    private void blossomTree(int x, int g, int z) {
        if (this.st.heaven) {
            for (int y = g; y <= g + 6; y++) put(x, y, z, "minecraft:cherry_log[axis=y]");
            int[][] arms = {{3, 0}, {-2, 2}, {-1, -3}};
            for (int[] a : arms) {
                put(x + a[0] / 2, g + 7, z + a[1] / 2, "minecraft:cherry_log[axis=y]");
                put(x + a[0], g + 8, z + a[1], "minecraft:cherry_log[axis=y]");
                leafBlob(x + a[0] + 0.5, g + 10, z + a[1] + 0.5, 3.6, 2.6, 0.0, LEAVES_CHERRY, LEAVES_CHERRY);
            }
            leafBlob(x + 0.5, g + 12, z + 0.5, 3.4, 2.6, 0.0, LEAVES_CHERRY, LEAVES_CHERRY);
        } else {
            for (int y = g; y <= g + 8; y++) put(x, y, z, "minecraft:warped_stem[axis=y]");
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double d = Math.hypot(dx, dz) / 4.8;
                    if (d > 1) continue;
                    int h = (int) Math.round(3 * Math.sqrt(1 - d * d));
                    put(x + dx, g + 9 + h, z + dz, hash(x + dx, g, z + dz, 16) < 0.1 ? Material.SHROOMLIGHT : Material.WARPED_WART_BLOCK);
                    if (d > 0.8) put(x + dx, g + 8 + h, z + dz, Material.WARPED_WART_BLOCK);
                }
            }
        }
    }

    private void leafBlob(double cx, int cy, double cz, double rh, double rv, double mix, String a, String b) {
        int r = (int) Math.ceil(rh) + 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -(int) Math.ceil(rv); dy <= (int) Math.ceil(rv); dy++) {
                    int bx = (int) Math.floor(cx) + dx, bz = (int) Math.floor(cz) + dz, by = cy + dy;
                    double ex = (bx + 0.5 - cx) / rh, ez = (bz + 0.5 - cz) / rh, ey = dy / rv;
                    double d = ex * ex + ez * ez + ey * ey;
                    if (d > 1.0) continue;
                    if (d > 0.75 && hash(bx, by, bz, 12) < 0.25) continue;           // lockerer Rand
                    put(bx, by, bz, hash(bx, by, bz, 11) < mix ? b : a);
                }
            }
        }
    }

    /** Saeulenzypresse (Himmel, schmal und hoch) bzw. Obelisk mit Seelenfeuer (Hoelle). */
    private void cypress(int x, int g, int z) {
        if (this.st.heaven) {
            for (int y = g; y <= g + 11; y++) {
                double rad = y <= g + 1 ? 0.8 : 1.6 * (1 - (y - g) / 13.0) + 0.5;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    if (Math.hypot(dx, dz) <= rad) put(x + dx, y, z + dz, y <= g + 1 && dx == 0 && dz == 0 ? "minecraft:stripped_birch_log[axis=y]" : HEDGE);
                }
            }
            put(x, g + 12, z, LEAVES_FLOWER);
        } else {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                put(x + dx, g, z + dz, Material.POLISHED_BLACKSTONE_BRICKS);
                put(x + dx, g + 1, z + dz, (dx == 0 || dz == 0) ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
            }
            for (int y = g + 2; y <= g + 10; y++) put(x, y, z, y % 3 == 0 ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE);
            put(x, g + 11, z, Material.SOUL_SOIL);
            put(x, g + 12, z, Material.SOUL_FIRE);
        }
    }

    private static final String LEAVES = "minecraft:azalea_leaves[persistent=true]";
    private static final String LEAVES_FLOWER = "minecraft:flowering_azalea_leaves[persistent=true]";
    private static final String LEAVES_CHERRY = "minecraft:cherry_leaves[persistent=true]";
    private static final String HEDGE = "minecraft:oak_leaves[persistent=true]";

    // ---------------------------------------------------------------- Weg zur Ankunft

    private void path(IntBinaryOperator ground, int arrivalZ) {
        de.patrick.forgottenruins.dimension.terrain.PathPlan plan = new de.patrick.forgottenruins.dimension.terrain.PathPlan(arrivalZ);
        int lastLampZ = Integer.MIN_VALUE;
        int lampSide = 1;
        for (int z = FORECOURT_END_Z + 1; z <= arrivalZ - 3; z++) {
            int cx = (int) Math.round(plan.centerX(z));
            // ein Block mehr Rand, wo der Bogen schraeg laeuft, damit das Pflaster keine Luecken hat
            int extra = Math.abs(plan.centerX(z + 1) - plan.centerX(z)) > 0.5 ? 1 : 0;
            for (int x = cx - PATH_HW - extra; x <= cx + PATH_HW + extra; x++) {
                int off = Math.abs(x - cx);
                int y = ground.applyAsInt(x, z);
                Object m = off >= PATH_HW ? this.st.dressed : (off == 1 ? this.st.floor2 : this.st.floor);
                if (off == 0 && z % 2 == 0 && z > GARDEN_R) m = this.st.pathInlay;
                put(x, y, z, m);
                put(x, y - 1, z, this.st.soil);
                put(x, y + 1, z, AIR);
                put(x, y + 2, z, AIR);
                put(x, y + 3, z, AIR);
            }
            // Laternen ausserhalb des Gartens, abwechselnd links und rechts
            if (z > GARDEN_R + 4 && z < arrivalZ - 10 && z - lastLampZ >= 14) {
                int lx = cx + lampSide * (PATH_HW + 2);
                lamp(lx, z, ground.applyAsInt(lx, z) + 1);
                lastLampZ = z;
                lampSide = -lampSide;
            }
        }
    }

    private static final int PATH_HW = de.patrick.forgottenruins.dimension.terrain.PathPlan.HALF_WIDTH;
}
