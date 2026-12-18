package de.patrick.forgottenruins.gate;

import de.patrick.forgottenruins.dimension.DimensionKind;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Baut die Portal-Tempel und die Rueckkehrportale per Code (Stand 2, nach den Vorlagebildern).
 *
 * <h2>Himmelstor (seit 0.12, Roadmap S7)</h2>
 * Eine kleine schwebende Insel ueber dem Wald: oben Wiese mit Blumen und ein Weg aus Sandsteinplatten, unten ein
 * zerklueftetes Felsstueck mit haengenden Wurzeln und Sporenbluten. Am Nordende steht frei das Portal: ein hoher
 * Spitzbogen mit zwei gestuften Laibungen in einem rechteckigen Rahmen, mit Strebepfeilern. Offen zeigt er blauen
 * Himmel mit ziehenden Wolken. Eine schwebende Sandsteintreppe mit Gelaender und Laternen fuehrt nach Sueden zum Boden.
 *
 * <h2>Hoellentor (seit 0.37, Phase 5)</h2>
 * Eine schwebende Felsinsel im Nether ({@link HellIsland}), Gegenstueck zur Himmelsinsel, ohne Treppe. Gleicher
 * Grundriss: 7 Sockel im Halbkreis (Asmoday bis Malphas, Behemoth in der Mitte), am Nordende ein dunkler Rundbogen.
 *
 * <p>Alles ist nach Norden ausgerichtet: Torstelle (gx, gz) = Suedrand des Platzes, Portal an der Nordseite.
 * F = Hoehe, auf der man auf dem Platz steht.
 */
public final class GateBuilder {

    /** Stand des Bauplans (Hoellentor und Rueckkehrportale). Aeltere werden neu gebaut. */
    public static final int LAYOUT_VERSION = 4;
    /** Stand des Himmelstors: 4 = schwebende Insel mit Treppe (Roadmap S7), 6 = groessere Insel mit 7 Sockeln im
     * Halbkreis und Feuerschalen (TO2/TO3, 0.28), 7 = gestufte Podeste, Kessel-Feuerschalen, noch groessere Insel (0.28.1). */
    public static final int HEAVEN_LAYOUT_VERSION = 7;
    /** Stand des Hoellentors: 4 = Halle unter der Oberwelt (bis 0.36), 5 = Insel im Nether mit 7 Sockeln (0.37),
     * 6 = Schlund mit Pentagramm, 7 Sockel im Kreis (SH26, 0.56). */
    public static final int HELL_LAYOUT_VERSION = 6;

    /** Aktueller Bauplan-Stand je Tor. */
    public static int layoutVersion(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? HEAVEN_LAYOUT_VERSION : HELL_LAYOUT_VERSION;
    }
    private GateBuilder() {}

    // =====================================================================
    // Grundriss je Stil
    // =====================================================================

    /**
     * Masse eines Tors.
     * @param halfWidth   Aussenmauer bei gx +- halfWidth
     * @param length      Nordmauer bei gz - length
     * @param height      Huelle bis F + height
     * @param planeDz     Ebene der Portaloeffnung (z relativ zu gz)
     * @param baseDy      Hoehe, auf der man in der Portaloeffnung steht (relativ zu F)
     * @param opening     Zellen der Oeffnung (dx, dy) relativ zu (gx, F + baseDy)
     * @param pedestals   Sockel (dx, dy, dz): Sockelblock bei (gx+dx, F+dy, gz+dz)
     */
    public record Layout(int halfWidth, int length, int height, int planeDz, int baseDy,
                         Set<Long> opening, int openingTop, int[][] pedestals) {

        public boolean inOpening(int dx, int dy) {
            return this.opening.contains(cell(dx, dy));
        }
    }

    static long cell(int dx, int dy) {
        return ((long) dx << 32) ^ (dy & 0xFFFFFFFFL);
    }

    // ---------------------------------------------------------------- Halbkreis (TO2, 0.28; Hoellentor seit 0.37)

    /** Mitte des Halbkreises (z relativ zur Torstelle), dort steht Michael bzw. Behemoth; Radius des Halbkreises. */
    public static final int PLAZA_DZ = -16, PLAZA_R = 11;
    /** Sockel des Mini-Bosses (Index in {@link Layout#pedestals()}). */
    public static final int MINI_BOSS_SLOT = 6;

    /**
     * Sockel 0–5 im Halbkreis um die Mitte (Winkel 180, 150, 120, 60, 30, 0 Grad; 180 = Westen am Tor, 0 = Osten am
     * Tor), nach Sueden offen fuer den Weg von der Treppe. Sockel 6 mittig vor dem Portal fuer Michael.
     * 0.28.1: Der Sockelblock (der, auf den man die Statue setzt) liegt oben auf einem gestuften Podest, 2 ueber dem Boden.
     */
    private static final int[][] HEAVEN_PEDESTALS = {
            {-11, 2, -16}, {-10, 2, -10}, {-6, 2, -6}, {6, 2, -6}, {10, 2, -10}, {11, 2, -16}, {0, 3, PLAZA_DZ}};
    /** TO3: Feuerschale je Sockel (Fuss bei dy 0, Kessel darauf bei dy 1); Michael: zwei auf den Strebepfeilern. */
    private static final int[][][] HEAVEN_BOWLS = {
            {{-15, 0, -16}}, {{-13, 0, -9}}, {{-7, 0, -3}}, {{7, 0, -3}}, {{13, 0, -9}}, {{15, 0, -16}},
            {{-6, 8, -22}, {6, 8, -22}}};

    private static final Layout HEAVEN = new Layout(7, 25, 14, -22, 0, pointedArch(), 9, HEAVEN_PEDESTALS);
    /**
     * SH26 (0.56): Hoellentor-Sockel im Kreis (Radius {@link HellIsland#R_SOCK}) um die Mitte des Schlunds, spiegelgleich
     * zur Nord-Sued-Achse: Behemoth (Sockel 6) genau im Norden, v0–v5 im Uhrzeigersinn ab Nordost. Alle schauen zur Mitte.
     */
    private static final int[][] HELL_PEDESTALS = hellPedestals();
    /** Feuerschale je Sockel, aussen hinter dem Sockel; Behemoth: zwei, links und rechts dahinter. */
    private static final int[][][] HELL_BOWLS = hellBowls();

    /** Winkel des Sockels k (0 = Norden) im Kreis, Bogenmass, x = cos, z = sin. */
    static double hellAngle(int slot) {
        int k = slot == MINI_BOSS_SLOT ? 0 : slot + 1;
        return 2 * Math.PI * k / 7 - Math.PI / 2;
    }

    private static int[][] hellPedestals() {
        int[][] out = new int[7][];
        for (int i = 0; i < 7; i++) {
            double t = hellAngle(i);
            out[i] = new int[]{(int) Math.round(Math.cos(t) * HellIsland.R_SOCK), i == MINI_BOSS_SLOT ? 3 : 2,
                    PLAZA_DZ + (int) Math.round(Math.sin(t) * HellIsland.R_SOCK)};
        }
        return out;
    }

    private static int[][][] hellBowls() {
        int[][][] out = new int[7][][];
        for (int i = 0; i < 7; i++) {
            double t = hellAngle(i);
            if (i == MINI_BOSS_SLOT) {
                int z = PLAZA_DZ + (int) Math.round(Math.sin(t) * (HellIsland.R_SOCK + 2));
                out[i] = new int[][]{{-4, 0, z}, {4, 0, z}};
            } else {
                double r = HellIsland.R_SOCK + 3.5;
                out[i] = new int[][]{{(int) Math.round(Math.cos(t) * r), 0, PLAZA_DZ + (int) Math.round(Math.sin(t) * r)}};
            }
        }
        return out;
    }

    private static final Layout HELL = new Layout(7, 25, 14, -22, 0, bigRoundArch(), 7, HELL_PEDESTALS);

    public static Layout layout(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? HEAVEN : HELL;
    }

    /** Anzahl Sockel (beide Tore 7). */
    public static int slots(DimensionKind kind) {
        return layout(kind).pedestals().length;
    }

    /** TO2: Welche Figur auf diesen Sockel gehoert: v0–v5 und der Mini-Boss (Michael bzw. Behemoth). */
    public static int slotVariant(DimensionKind kind, int slot) {
        return slot == MINI_BOSS_SLOT ? de.patrick.forgottenruins.statue.Figures.MINI_BOSS : slot;
    }

    /** Blickrichtung der Statue auf dem Sockel: zur Mitte des Halbkreises, der Mini-Boss nach Sueden. */
    public static float pedestalYaw(DimensionKind kind, int slot) {
        if (slot == MINI_BOSS_SLOT && kind == DimensionKind.HEAVEN) return 0f;
        int[] p = layout(kind).pedestals()[slot];
        double dx = 0 - p[0], dz = PLAZA_DZ - p[2];
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** TO3: Feuerschalen eines Sockels (dx, dy des Pfostens, dz relativ zu Torstelle und F), bei beiden Toren gleich. */
    public static int[][] bowls(DimensionKind kind, int slot) {
        return kind == DimensionKind.HELL ? HELL_BOWLS[slot] : HEAVEN_BOWLS[slot];
    }

    /** Seite des Sockels, die zur Mitte zeigt (dort haengt das Namensschild). */
    static org.bukkit.block.BlockFace innerFace(int slot) {
        return innerFace(DimensionKind.HEAVEN, slot);
    }

    static org.bukkit.block.BlockFace innerFace(DimensionKind kind, int slot) {
        if (slot == MINI_BOSS_SLOT) return org.bukkit.block.BlockFace.SOUTH;
        int[] p = layout(kind).pedestals()[slot];
        int dx = -p[0], dz = PLAZA_DZ - p[2];
        if (Math.abs(dx) >= Math.abs(dz)) return dx > 0 ? org.bukkit.block.BlockFace.EAST : org.bukkit.block.BlockFace.WEST;
        return dz > 0 ? org.bukkit.block.BlockFace.SOUTH : org.bukkit.block.BlockFace.NORTH;
    }

    /** Gotischer Spitzbogen: 5 breit, gerade bis Reihe 6, dann 3, 3, 1. Hoehe 10. */
    private static Set<Long> pointedArch() {
        Set<Long> s = new HashSet<>();
        for (int dy = 0; dy <= 6; dy++) for (int dx = -2; dx <= 2; dx++) s.add(cell(dx, dy));
        for (int dy = 7; dy <= 8; dy++) for (int dx = -1; dx <= 1; dx++) s.add(cell(dx, dy));
        s.add(cell(0, 9));
        return s;
    }

    /** 0.37: Rundbogen des Hoellentors: 5 breit, gerade bis Reihe 6, oben 3 breit. Hoehe 8. */
    private static Set<Long> bigRoundArch() {
        Set<Long> s = new HashSet<>();
        for (int dy = 0; dy <= 6; dy++) for (int dx = -2; dx <= 2; dx++) s.add(cell(dx, dy));
        for (int dx = -1; dx <= 1; dx++) s.add(cell(dx, 7));
        return s;
    }

    /** Abstand einer Zelle von der Oeffnung (0 = drin, 1 = direkt daneben, auch diagonal, ...). */
    static int ringDistance(Layout l, int dx, int dy) {
        if (l.inOpening(dx, dy)) return 0;
        for (int r = 1; r <= 4; r++) {
            for (int ox = -r; ox <= r; ox++) {
                for (int oy = -r; oy <= r; oy++) {
                    if (l.inOpening(dx + ox, dy + oy)) return r;
                }
            }
        }
        return 99;
    }

    // =====================================================================
    // Baustoffe
    // =====================================================================

    /** Erstes vorhandenes Material aus einer Liste von Namen (Namen aendern sich zwischen Versionen). */
    static Material mat(Material fallback, String... names) {
        for (String n : names) {
            Material m = Material.matchMaterial(n);
            if (m != null) return m;
        }
        return fallback;
    }

    static BlockData data(String s, Material fallback) {
        try {
            return Bukkit.createBlockData(s);
        } catch (IllegalArgumentException e) {
            return fallback.createBlockData();
        }
    }

    /** Fester Pseudozufall pro Block. */
    static double hash(int x, int y, int z, int salt) {
        long h = x * 0x632BE59BD9B4E019L ^ y * 0x9E3779B97F4A7C15L ^ z * 0x8CB92BA72F3D8DD7L ^ salt * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    // =====================================================================
    // Hilfen
    // =====================================================================

    static int surface(World w, int x, int z) {
        return w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    }

    static void set(World w, int x, int y, int z, Material m) {
        if (y < w.getMinHeight() || y >= w.getMaxHeight()) return;
        Block b = w.getBlockAt(x, y, z);
        if (b.getType() != m) b.setType(m, false);
    }

    static void setData(World w, int x, int y, int z, BlockData d) {
        if (y < w.getMinHeight() || y >= w.getMaxHeight()) return;
        w.getBlockAt(x, y, z).setBlockData(d, false);
    }

    // =====================================================================
    // Tempel
    // =====================================================================

    /** Ergebnis eines Baus: Laufhoehe und Rauchpunkt (Hoellentor: ueber dem Portal). */
    public record Built(int f, int smokeX, int smokeY, int smokeZ) {}

    /** Ganzes Tor bauen: Himmelstor als schwebende Insel ueber dem Wald, Hoellentor als Insel in einer Nether-Hoehle. */
    static Built buildTemple(World w, DimensionKind kind, int gx, int gz, int keepF) {
        if (kind == DimensionKind.HEAVEN) return heavenIsland(w, gx, gz, keepF);
        return HellIsland.place(w, gx, gz, keepF);
    }

    // ---------------------------------------------------------------- Himmel

    // ---------------------------------------------------------------- Himmel: schwebende Insel (S7)

    /** Halbachsen der Insel (Ost-West, Nord-Sued); Laufhoehe so weit ueber den Baumkronen, dass auch die Spitze darunter frei ist. */
    private static final int ISLAND_RX = 23, ISLAND_RZ = 21, ISLAND_CLEARANCE = 15, ISLAND_LIFT = 18;

    /** Mitte der Insel: zwischen Portal (Norden) und Torstelle (Sueden). */
    private static int islandCenterZ(int gz) {
        return gz - 13;
    }

    /** Halbe Breite (Ost-West) der Insel plus Rand, fuer Chunk-Laden und Monster-Sperre. */
    public static int islandHalfWidth() {
        return ISLAND_RX + 3;
    }

    /** Wie weit ein Punkt vom Rand liegt: 0 = Mitte, 1 = Rand (mit unregelmaessigem Umriss), groesser = draussen. */
    private static double islandRadius(int gx, int gz, int x, int z) {
        double nx = (x - gx) / (double) ISLAND_RX, nz = (z - islandCenterZ(gz)) / (double) ISLAND_RZ;
        double a = Math.atan2(nz, nx);
        double wobble = 1 + 0.10 * Math.sin(a * 5 + 1.3) + 0.06 * Math.cos(a * 3 - 0.4) + 0.04 * Math.sin(a * 9 + 2.0);
        return Math.sqrt(nx * nx + nz * nz) / wobble;
    }

    /**
     * Schwebende Insel mit Portal, Sockeln und Treppe (Roadmap S7). Gleicher Grundriss wie der alte Tempel (Torstelle,
     * Portalebene, Sockel, F = Laufhoehe), damit Portal, Schutz und Statuen unveraendert funktionieren.
     * Die Insel schwebt {@link #ISLAND_CLEARANCE} Bloecke ueber dem hoechsten Hindernis (auch Baumkronen) und mindestens
     * {@link #ISLAND_LIFT} ueber dem Boden; darueber wird freigeraeumt.
     */
    private static Built heavenIsland(World w, int gx, int gz, int keepF) {
        Layout l = HEAVEN;
        int cz = islandCenterZ(gz);
        int x0 = gx - ISLAND_RX - 3, x1 = gx + ISLAND_RX + 3, z0 = cz - ISLAND_RZ - 3, z1 = cz + ISLAND_RZ + 3;
        int obstacle = Integer.MIN_VALUE, groundSum = 0, n = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                obstacle = Math.max(obstacle, w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING));
                groundSum += surface(w, x, z);
                n++;
            }
        }
        int ground = groundSum / Math.max(1, n);
        int f = Math.max(obstacle + ISLAND_CLEARANCE, ground + ISLAND_LIFT) + 1;
        f = Math.min(f, w.getMaxHeight() - l.openingTop() - 12);
        if (keepF > 0) f = keepF;                                            // Neubau an Ort und Stelle: gleiche Hoehe
        int plane = gz + l.planeDz();

        // Insel: oben Wiese, darunter Erde, dann ein nach unten spitz zulaufender Fels
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double r = islandRadius(gx, gz, x, z);
                if (r > 1.0) continue;
                for (int y = f; y <= f + l.openingTop() + 6; y++) {              // Luft darueber frei
                    if (!w.getBlockAt(x, y, z).getType().isAir()) set(w, x, y, z, Material.AIR);
                }
                set(w, x, f - 1, z, r > 0.93 && hash(x, 0, z, 21) < 0.5 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK);
                int depth = (int) Math.round((1 - Math.pow(r, 1.6)) * 11 + (hash(x, 0, z, 22) - 0.5) * 3);
                depth = Math.max(1, depth);
                int bottom = f - 1 - depth;
                for (int y = f - 2; y >= bottom; y--) {
                    Material m;
                    if (y >= f - 3) m = hash(x, y, z, 23) < 0.2 ? Material.ROOTED_DIRT : Material.DIRT;
                    else {
                        double h = hash(x, y, z, 24);
                        m = h < 0.45 ? Material.STONE : h < 0.65 ? Material.CALCITE : h < 0.8 ? Material.DIORITE : h < 0.92 ? Material.ANDESITE : Material.TUFF;
                    }
                    set(w, x, y, z, m);
                }
                // Unterseite: haengende Wurzeln, Tropfstein, Sporenblueten
                double h = hash(x, 1, z, 25);
                if (h < 0.18) hang(w, x, bottom - 1, z, "minecraft:hanging_roots");
                else if (h < 0.24 && depth >= 5) hang(w, x, bottom - 1, z, "minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]");
                else if (h < 0.27) hang(w, x, bottom - 1, z, "minecraft:spore_blossom");
                // Blumen auf der Wiese (nicht auf Weg und Platz)
                double fl = hash(x, 2, z, 26);
                if (Math.abs(x - gx) > 2 && fl < 0.14) {
                    String flower = fl < 0.04 ? "minecraft:oxeye_daisy" : fl < 0.07 ? "minecraft:lily_of_the_valley"
                            : fl < 0.10 ? "minecraft:azure_bluet" : fl < 0.12 ? "minecraft:white_tulip" : "minecraft:short_grass";
                    hang(w, x, f, z, flower);
                }
            }
        }
        // ein paar bluehende Azaleen am Rand (ausserhalb des Platzes)
        for (int[] b : new int[][]{{-18, -5}, {17, -3}, {-15, -28}, {16, -26}, {-6, 4}, {19, -14}}) {
            int x = gx + b[0], z = gz + b[1];
            if (islandRadius(gx, gz, x, z) < 0.95) hang(w, x, f, z, "minecraft:flowering_azalea");
        }

        // TO2 (0.28): runder Platz vor dem Portal, Michael in der Mitte, die sechs Sockel im Halbkreis darum.
        // Weg vom Suedrand durch die Luecke im Halbkreis bis zum Platz.
        int south = gz;
        while (islandRadius(gx, gz, gx, south + 1) <= 1.0) south++;
        int pcz = gz + PLAZA_DZ;
        for (int z = pcz; z <= south; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(w, gx + dx, f - 1, z, heavenFloor(gx + dx, z, dx, gz));
                set(w, gx + dx, f, z, Material.AIR);
            }
        }
        for (int x = gx - PLAZA_R - 5; x <= gx + PLAZA_R + 5; x++) {
            for (int z = plane + 1; z <= pcz + PLAZA_R + 5; z++) {
                double r = Math.hypot(x - gx, z - pcz);
                if (r > PLAZA_R + 4.5 || islandRadius(gx, gz, x, z) > 0.95) continue;    // 0.28.1: Schalen stehen am Rand des Platzes
                set(w, x, f - 1, z, plazaFloor(x, z, r));
                set(w, x, f, z, Material.AIR);
                set(w, x, f + 1, z, Material.AIR);
            }
        }

        // Portal frei stehend: Wandscheibe, Spitzbogen, Strebepfeiler
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = 0; dy <= l.openingTop() + 2; dy++) {
                if (!l.inOpening(dx, dy)) set(w, gx + dx, f + dy, plane, Material.SMOOTH_SANDSTONE);
            }
        }
        heavenPortal(w, gx, f, plane, +1);
        for (int side = -1; side <= 1; side += 2) {
            for (int dy = 0; dy <= 8; dy++) set(w, gx + side * 6, f + dy, plane, dy == 8 ? Material.CHISELED_SANDSTONE : Material.CUT_SANDSTONE);
            for (int dy = 0; dy <= 4; dy++) set(w, gx + side * 6, f + dy, plane - 1, Material.CUT_SANDSTONE);
            // auf den Strebepfeilern stehen Michaels Feuerschalen (TO3), siehe heavenPedestals
        }

        // Podeste, Schilder und Feuerschalen: heavenPedestals (ueber gateAltars)
        // Laternenpfosten am Weg vor dem Halbkreis
        for (int z : new int[]{gz + 1, gz + 5}) {
            for (int side = -1; side <= 1; side += 2) {
                if (islandRadius(gx, gz, gx + side * 3, z) > 0.93) continue;
                set(w, gx + side * 3, f, z, Material.SANDSTONE_WALL);
                hang(w, gx + side * 3, f + 1, z, "minecraft:lantern[hanging=false]");
            }
        }

        gateAltars(w, DimensionKind.HEAVEN, gx, gz, f);
        heavenStairs(w, gx, gz, f);
        return new Built(f, gx, f + 12, cz);
    }

    /**
     * Schwebende Treppe vom Suedrand der Insel hinunter zum Boden: 3 breit, Sandstein-Stufen auf einer Platte,
     * Gelaender mit Laternen, darueber freigeraeumt. Endet, sobald sie den Boden erreicht.
     */
    private static void heavenStairs(World w, int gx, int gz, int f) {
        // 0.12.0-f: erst dort beginnen, wo alle fuenf Spalten (Treppe und Gelaender) ausserhalb der Insel liegen.
        // Vorher lag die erste Stufe am gewellten Rand noch auf der Insel, die Treppe "kam sofort unten an" und
        // wurde nie gebaut.
        // Beginn direkt am Ende des Inselwegs (0.12.0-g; in -f begann sie weiter suedlich, dazwischen klaffte eine Luecke).
        // Die Insel zaehlt dabei nicht als Boden (siehe unten), die Stufen schneiden sich in den Inselrand.
        int south = gz;
        while (islandRadius(gx, gz, gx, south + 1) <= 1.0) south++;
        clearOldStairs(w, gx, south, f);
        BlockData stair = data("minecraft:smooth_sandstone_stairs[facing=north]", Material.SMOOTH_SANDSTONE);
        BlockData slab = data("minecraft:smooth_sandstone_slab[type=top]", Material.SMOOTH_SANDSTONE);
        for (int k = 1; k <= 80; k++) {
            // 0.99.3: Stufe 1 liegt auf Hoehe des Wegs (Oberkante f wie der Weg); vorher lag die ganze Treppe einen
            // Block zu tief und oben musste man auf den Inselweg springen.
            int z = south + k, y = f - k;
            int ground = Integer.MIN_VALUE;
            for (int dx = -1; dx <= 1; dx++) {
                int g = soil(w, gx + dx, z);
                if (g < f - 3) ground = Math.max(ground, g);                     // nicht die Insel selbst
            }
            if (ground == Integer.MIN_VALUE) ground = w.getMinHeight();
            if (y <= ground) {
                // unten angekommen: kurzer Weg auf dem Boden
                for (int j = 0; j < 3; j++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int gy = soil(w, gx + dx, z + j);
                        set(w, gx + dx, gy, z + j, hash(gx + dx, gy, z + j, 27) < 0.5 ? Material.SMOOTH_STONE : Material.STONE_BRICKS);
                        for (int a = 1; a <= 3; a++) set(w, gx + dx, gy + a, z + j, Material.AIR);
                    }
                }
                return;
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int a = -1; a <= 4; a++) {                                    // Kopffreiheit (auch durch Laub)
                    Block b = w.getBlockAt(gx + dx, y + a, z);
                    if (org.bukkit.Tag.LOGS.isTagged(b.getType())) removeTree(w, b);   // keine halben Baeume (S4)
                    if (a >= 1) set(w, gx + dx, y + a, z, Material.AIR);
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                setData(w, gx + dx, y, z, stair);
                setData(w, gx + dx, y - 1, z, slab);
            }
            for (int side = -1; side <= 1; side += 2) {
                set(w, gx + side * 2, y, z, Material.SMOOTH_SANDSTONE);
                set(w, gx + side * 2, y + 1, z, Material.SANDSTONE_WALL);
                if (k % 5 == 0) hang(w, gx + side * 2, y + 2, z, "minecraft:lantern[hanging=false]");
            }
        }
    }

    /** Reste einer frueheren Treppe (andere Lage) entfernen: nur Treppenbloecke in den fuenf Spalten. */
    private static void clearOldStairs(World w, int gx, int south, int f) {
        for (int z = south + 1; z <= south + 90; z++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int y = f - 1; y >= Math.max(w.getMinHeight(), f - 100); y--) {
                    Block b = w.getBlockAt(gx + dx, y, z);
                    Material m = b.getType();
                    if (m == Material.SMOOTH_SANDSTONE_STAIRS || m == Material.SMOOTH_SANDSTONE_SLAB || m == Material.SMOOTH_SANDSTONE
                            || m == Material.SANDSTONE_WALL || m == Material.LANTERN) b.setType(Material.AIR, false);
                }
            }
        }
    }

    /** Oberster Bodenblock (Baeume, Laub und Pflanzen zaehlen nicht). */
    private static int soil(World w, int x, int z) {
        int y = surface(w, x, z);
        for (int i = 0; i < 40; i++, y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir() || org.bukkit.Tag.LOGS.isTagged(m) || org.bukkit.Tag.LEAVES.isTagged(m) || b.isPassable()) continue;
            return y;
        }
        return surface(w, x, z);
    }

    /** Ganzen Baum entfernen (zusammenhaengende Staemme und das Laub darum), damit kein halber Baum bleibt. */
    private static void removeTree(World w, Block start) {
        java.util.ArrayDeque<Block> queue = new java.util.ArrayDeque<>();
        java.util.Set<Long> seen = new HashSet<>();
        List<Block> logs = new ArrayList<>();
        queue.add(start);
        seen.add(blockKey(start));
        while (!queue.isEmpty() && logs.size() < 600) {
            Block b = queue.poll();
            logs.add(b);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                Block n = b.getRelative(dx, dy, dz);
                if (org.bukkit.Tag.LOGS.isTagged(n.getType()) && seen.add(blockKey(n))) queue.add(n);
            }
        }
        for (Block b : logs) {
            b.setType(Material.AIR, false);
            for (int dx = -4; dx <= 4; dx++) for (int dy = -2; dy <= 4; dy++) for (int dz = -4; dz <= 4; dz++) {
                Block n = b.getRelative(dx, dy, dz);
                if (n.getBlockData() instanceof org.bukkit.block.data.type.Leaves l && !l.isPersistent()) n.setType(Material.AIR, false);
            }
        }
    }

    private static long blockKey(Block b) {
        return ((long) b.getX() & 0x3FFFFFFL) | (((long) b.getZ() & 0x3FFFFFFL) << 26) | (((long) b.getY() & 0xFFFL) << 52);
    }

    private static Material heavenFloor(int x, int z, int dx, int gz) {
        if (Math.abs(dx) <= 1) return Math.floorMod(z - gz, 4) == 0 ? Material.CHISELED_SANDSTONE : Material.SMOOTH_SANDSTONE;
        double h = hash(x, 0, z, 2);
        if (h < 0.45) return Material.STONE_BRICKS;
        if (h < 0.65) return Material.SMOOTH_STONE;
        if (h < 0.80) return Material.CRACKED_STONE_BRICKS;
        if (h < 0.92) return Material.MOSSY_STONE_BRICKS;
        return Material.CUT_SANDSTONE;
    }

    /**
     * Spitzbogen-Portal: innere Laibung (gemeisselt) in der Ebene, aeussere Laibung einen Block vorgezogen, darum ein
     * rechteckiger Rahmen wie auf dem Vorlagebild. {@code toward}: +1 = Betrachter im Sueden, -1 = im Norden.
     */
    private static void heavenPortal(World w, int cx, int base, int plane, int toward) {
        Layout l = HEAVEN;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -1; dy <= l.openingTop() + 3; dy++) {
                int r = ringDistance(l, dx, dy);
                int x = cx + dx, y = base + dy;
                if (r == 0) {
                    set(w, x, y, plane, Material.AIR);
                    set(w, x, y, plane - toward, Material.SMOOTH_SANDSTONE);   // Rueckwand (dunkel, solange zu)
                    continue;
                }
                if (dy == -1) {
                    if (Math.abs(dx) <= 2) set(w, x, y, plane, Material.SMOOTH_QUARTZ);   // Schwelle in der Oeffnung
                    continue;
                }
                if (r == 1) set(w, x, y, plane, dy >= 6 ? Material.CHISELED_SANDSTONE : Material.CUT_SANDSTONE);
                else if (r == 2) set(w, x, y, plane + toward, Material.CUT_SANDSTONE);
                // Rechteckiger Rahmen (x = +-5, oben dy = openingTop + 3)
                boolean rect = (Math.abs(dx) == 5 && dy <= l.openingTop() + 3) || (dy == l.openingTop() + 3 && Math.abs(dx) <= 5);
                if (rect) set(w, x, y, plane + toward, (Math.abs(dx) == 5 && (dy == l.openingTop() + 3 || dy == 0))
                        ? Material.CHISELED_SANDSTONE : Material.SMOOTH_SANDSTONE);
            }
        }
        // Schlussstein mit Gold
        set(w, cx, base + l.openingTop() + 1, plane, Material.GOLD_BLOCK);
    }

    // ---------------------------------------------------------------- Hoelle (Rueckkehrportal)

    private static Material hellFloor(int x, int z, int dx) {
        if (Math.abs(dx) <= 1) return Material.POLISHED_BLACKSTONE_BRICKS;
        double h = hash(x, 0, z, 5);
        // Magma-Risse: schmale Linien
        if (Math.floorMod(x * 3 + z * 2, 11) == 0 && h < 0.7) return Material.MAGMA_BLOCK;
        if (h < 0.35) return Material.POLISHED_BLACKSTONE;
        if (h < 0.60) return Material.CRACKED_POLISHED_BLACKSTONE_BRICKS;
        if (h < 0.75) return Material.BLACKSTONE;
        if (h < 0.88) return Material.SOUL_SOIL;
        return Material.BASALT;
    }

    private static Material hellWall(int x, int y, int z) {
        double h = hash(x, y, z, 6);
        if (h < 0.35) return Material.BLACKSTONE;
        if (h < 0.55) return Material.CRACKED_POLISHED_BLACKSTONE_BRICKS;
        if (h < 0.75) return Material.POLISHED_BLACKSTONE_BRICKS;
        if (h < 0.90) return Material.CRACKED_DEEPSLATE_BRICKS;
        return Material.DEEPSLATE_BRICKS;
    }

    /**
     * Rundbogen-Portal: Bogensteine aus Ziegeln mit glutendem Magma, darum rauer Tiefenschiefer.
     * {@code toward}: +1 = Betrachter im Sueden, -1 = im Norden.
     */
    private static void hellPortal(World w, int cx, int base, int plane, int toward) {
        Layout l = HELL;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -1; dy <= l.openingTop() + 3; dy++) {
                int r = ringDistance(l, dx, dy);
                int x = cx + dx, y = base + dy;
                if (r == 0) {
                    set(w, x, y, plane, Material.AIR);
                    set(w, x, y, plane - toward, Material.BLACKSTONE);
                    continue;
                }
                if (dy == -1) {
                    if (Math.abs(dx) <= 2) set(w, x, y, plane, Material.MAGMA_BLOCK);    // gluehende Schwelle
                    continue;
                }
                if (r == 1) set(w, x, y, plane, hash(x, y, plane, 8) < 0.3 ? Material.MAGMA_BLOCK : Material.POLISHED_BLACKSTONE_BRICKS);
                else if (r == 2) set(w, x, y, plane, hash(x, y, plane, 9) < 0.5 ? Material.CRACKED_DEEPSLATE_BRICKS : Material.DEEPSLATE_BRICKS);
                else if (r == 3 && dy >= 2) set(w, x, y, plane + toward, hash(x, y, plane, 10) < 0.5 ? Material.BLACKSTONE : Material.AIR);
            }
        }
        set(w, cx, base + l.openingTop() + 1, plane, Material.CRYING_OBSIDIAN);    // Schlussstein
    }

    // =====================================================================
    // Rueckkehrportal in der Dimension
    // =====================================================================

    /**
     * Freistehendes Portal am Ankunftspunkt, Blick nach Norden (zur Ankunft). Der Bogen ist derselbe wie im Tempel,
     * auf einer Plattform; im Himmel mit Strebepfeilern, in der Hoelle mit brennenden Sockeln.
     */
    static void returnPortal(World w, DimensionKind kind, int cx, int base, int plane) {
        Layout l = layout(kind);
        boolean heaven = kind == DimensionKind.HEAVEN;
        // Platz freiraeumen und Plattform legen
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = plane - 4; z <= plane + 3; z++) {
                for (int y = base; y <= base + l.openingTop() + 5; y++) set(w, x, y, z, Material.AIR);
                Material floor = heaven ? heavenFloor(x, z, x - cx, plane) : hellFloor(x, z, x - cx);
                set(w, x, base - 1, z, floor);
            }
        }
        // Rueckwand-Block und Wandscheibe, in die der Bogen eingelassen ist
        int toward = -1;
        int span = heaven ? 5 : 5;
        for (int dx = -span; dx <= span; dx++) {
            for (int dy = 0; dy <= l.openingTop() + 2; dy++) {
                if (!l.inOpening(dx, dy)) set(w, cx + dx, base + dy, plane, heaven ? Material.SMOOTH_SANDSTONE : hellWall(cx + dx, base + dy, plane));
            }
        }
        if (heaven) {
            heavenPortal(w, cx, base, plane, toward);
            for (int side = -1; side <= 1; side += 2) {        // Strebepfeiler
                for (int dy = 0; dy <= 8; dy++) set(w, cx + side * 6, base + dy, plane, dy == 8 ? Material.CHISELED_SANDSTONE : Material.CUT_SANDSTONE);
                for (int dy = 0; dy <= 4; dy++) set(w, cx + side * 6, base + dy, plane - 1, Material.CUT_SANDSTONE);
                hang(w, cx + side * 6, base + 9, plane, "minecraft:lantern[hanging=false]");
            }
        } else {
            hellPortal(w, cx, base, plane, toward);
            for (int side = -1; side <= 1; side += 2) {
                set(w, cx + side * 4, base, plane - 2, Material.NETHERRACK);
                set(w, cx + side * 4, base + 1, plane - 2, Material.FIRE);
                fireBasket(w, cx + side * 6, base, plane - 1, true);
            }
        }
        // Rueckseite: dieselbe Wand, die Oeffnung ist von hinten zu
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= l.openingTop(); dy++) {
                if (l.inOpening(dx, dy)) set(w, cx + dx, base + dy, plane + 1, heaven ? Material.SMOOTH_SANDSTONE : Material.BLACKSTONE);
            }
        }
    }

    // =====================================================================
    // S6: Statuenplaetze an den Toren als kleine Altaere
    // =====================================================================

    /** Stand der Podeste und der Himmelstreppe; aeltere Tore werden nachgeruestet. */
    public static final int DECOR_VERSION = 2;

    /** TO2/TO3: Podeste mit Namensschildern und Feuerschalen (Himmel: Sandstein und Quarz, Hoelle: {@link HellIsland}). */
    static void gateAltars(World w, DimensionKind kind, int gx, int gz, int f) {
        if (kind == DimensionKind.HEAVEN) heavenPedestals(w, gx, gz, f);
        else HellIsland.pedestals(w, gx, gz, f);
    }

    /**
     * TO2/TO3 (0.28): Die sieben Sockel des Himmelstors. Jeder steht auf einer kleinen Platte aus gemeisseltem Sandstein,
     * an der Seite zur Mitte haengt ein gewachstes Schild mit dem Namen der Figur, die dort hingehoert. Hinter jedem
     * Sockel des Halbkreises steht eine Feuerschale (Sandsteinmauer, darauf ein Lagerfeuer, anfangs aus); Michaels zwei
     * Feuerschalen stehen oben auf den Strebepfeilern neben dem Portal.
     */
    private static void heavenPedestals(World w, int gx, int gz, int f) {
        Layout l = HEAVEN;
        for (int i = 0; i < l.pedestals().length; i++) {
            int[] p = l.pedestals()[i];
            int px = gx + p[0], pz = gz + p[2];
            if (i == MINI_BOSS_SLOT) michaelPodium(w, px, f, pz);
            else anglePodium(w, px, f, pz);
            set(w, px, f + p[1], pz, pedestal(DimensionKind.HEAVEN, false));
            // TP7 (0.74): kein Namensschild mehr, der Name steht im Sockel
            for (int[] b : bowls(DimensionKind.HEAVEN, i)) bowl(w, gx + b[0], f + b[1], gz + b[2], i != MINI_BOSS_SLOT);
        }
    }

    /**
     * 0.28.1: Podest eines Engels, 3 hoch: unten ein voller 3 × 3-Sockel aus geschnittenem Sandstein (Ecken gemeisselt),
     * darauf ein Ring aus glatten Sandsteinstufen, die zur Mitte ansteigen, in der Mitte eine Quarzsaeule, oben der
     * Sockelblock (Quarz, mit Statue Gold). Das Namensschild haengt unten vorne am Sockel.
     */
    private static void anglePodium(World w, int px, int f, int pz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            set(w, px + dx, f - 1, pz + dz, Material.CUT_SANDSTONE);                    // Fundament
            set(w, px + dx, f, pz + dz, dx != 0 && dz != 0 ? Material.CHISELED_SANDSTONE : Material.CUT_SANDSTONE);
            if (dx != 0 || dz != 0) for (int dy = 2; dy <= 4; dy++) if (free(w, px + dx, f + dy, pz + dz)) set(w, px + dx, f + dy, pz + dz, Material.AIR);
        }
        stairRing(w, px, f + 1, pz, "smooth_sandstone");
        setData(w, px, f + 1, pz, data("minecraft:quartz_pillar[axis=y]", Material.QUARTZ_BLOCK));
    }

    /**
     * 0.28.1: Michaels Podest, 4 hoch: unten eine volle runde Stufe (5 × 5 ohne Ecken), darauf dieselbe Rundung als
     * Stufenring mit Quarz in der Mitte, darueber ein 3 × 3-Ring aus Quarzstufen um eine Quarzsaeule, oben der Sockelblock.
     * Das Namensschild haengt unten vorne (Sueden) an der ersten Stufe.
     */
    private static void michaelPodium(World w, int px, int f, int pz) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz > 5) continue;
            boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
            set(w, px + dx, f - 1, pz + dz, Material.CUT_SANDSTONE);
            set(w, px + dx, f, pz + dz, edge && (dx == 0 || dz == 0) ? Material.CHISELED_SANDSTONE : Material.CUT_SANDSTONE);
            for (int dy = 2; dy <= 5; dy++) if (free(w, px + dx, f + dy, pz + dz)) set(w, px + dx, f + dy, pz + dz, Material.AIR);
            if (edge) {
                String face = Math.abs(dx) == 2 ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                hang(w, px + dx, f + 1, pz + dz, "minecraft:smooth_sandstone_stairs[facing=" + face + ",half=bottom]");
            } else {
                set(w, px + dx, f + 1, pz + dz, Material.SMOOTH_QUARTZ);
            }
        }
        stairRing(w, px, f + 2, pz, "smooth_quartz");
        setData(w, px, f + 1, pz, data("minecraft:quartz_pillar[axis=y]", Material.QUARTZ_BLOCK));
        setData(w, px, f + 2, pz, data("minecraft:quartz_pillar[axis=y]", Material.QUARTZ_BLOCK));
    }

    /** Ring aus Stufen um (px, pz) im Abstand 1, Stufen steigen zur Mitte an, Ecken als Aussenecken. */
    static void stairRing(World w, int px, int y, int pz, String mat) {
        int r = 1;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx == 0 && dz == 0) continue;
            String state;
            if (dx != 0 && dz != 0) {
                // Ecke: hoher Viertelteil zur Mitte hin
                String facing = dz > 0 ? "north" : "south";
                boolean leftHigh = dz > 0 ? dx > 0 : dx < 0;   // north: links = Westen; south: links = Osten
                state = "facing=" + facing + ",half=bottom,shape=" + (leftHigh ? "outer_left" : "outer_right");
            } else {
                String facing = dx > 0 ? "west" : dx < 0 ? "east" : dz > 0 ? "north" : "south";
                state = "facing=" + facing + ",half=bottom,shape=straight";
            }
            setData(w, px + dx, y, pz + dz, data("minecraft:" + mat + "_stairs[" + state + "]", Material.SMOOTH_SANDSTONE));
        }
    }

    /**
     * 0.28.1: Feuerschale. Ein Kessel auf einem Fuss aus gemeisseltem Sandstein; brennt sie, ist er mit Lava gefuellt
     * (leuchtet, Flammen kommen als Partikel vom GateManager). Auf den Strebepfeilern steht der Kessel direkt oben.
     */
    private static void bowl(World w, int x, int y, int z, boolean withFoot) {
        if (withFoot) {
            set(w, x, y - 1, z, Material.CUT_SANDSTONE);
            set(w, x, y, z, Material.CHISELED_SANDSTONE);
        }
        set(w, x, y + 1, z, Material.CAULDRON);
    }

    /** Gewachstes Schild mit dem Namen der Figur (seit 0.28.1 nur der Name), unterhalb des Sockelblocks. */
    private static void nameSign(World w, int gx, int gz, int f, int slot) {
        int[] at = signAt(gx, gz, f, slot);
        org.bukkit.block.BlockFace face = innerFace(slot);
        Block b = w.getBlockAt(at[0], at[1], at[2]);
        if (!b.getType().isAir() && !b.getType().name().contains("SIGN")) return;
        setData(w, at[0], at[1], at[2], data("minecraft:birch_wall_sign[facing=" + face.name().toLowerCase(java.util.Locale.ROOT) + "]", Material.AIR));
        if (!(b.getState() instanceof org.bukkit.block.Sign sign)) return;
        int v = slotVariant(DimensionKind.HEAVEN, slot);
        String name = de.patrick.forgottenruins.statue.Figures.name(de.patrick.forgottenruins.statue.StatueKind.ENGEL, v);
        org.bukkit.block.sign.SignSide side = sign.getSide(org.bukkit.block.sign.Side.FRONT);
        side.line(0, net.kyori.adventure.text.Component.empty());
        side.line(1, net.kyori.adventure.text.Component.text(name));
        side.line(2, net.kyori.adventure.text.Component.empty());
        side.line(3, net.kyori.adventure.text.Component.empty());
        side.setColor(org.bukkit.DyeColor.YELLOW);
        side.setGlowingText(true);
        sign.setWaxed(true);
        sign.update(true, false);
    }

    /**
     * Lage des Namensschilds: unten am Sockelfuss, an der Seite zur Mitte (Engel 2 vor der Mitte, Michael 3), auf
     * Bodenhoehe. Nie am Sockelblock selbst, damit das Schild das Aufstellen nicht stoert.
     */
    static int[] signAt(int gx, int gz, int f, int slot) {
        return signAt(DimensionKind.HEAVEN, gx, gz, f, slot);
    }

    static int[] signAt(DimensionKind kind, int gx, int gz, int f, int slot) {
        int[] p = layout(kind).pedestals()[slot];
        org.bukkit.block.BlockFace face = innerFace(kind, slot);
        int dist = slot == MINI_BOSS_SLOT ? 3 : 2;
        return new int[]{gx + p[0] + face.getModX() * dist, f, gz + p[2] + face.getModZ() * dist};
    }

    /** Bloecke eines Podests, die geschuetzt werden und als Klick auf den Sockel zaehlen (Saeule). */
    static List<int[]> podiumCore(int gx, int gz, int f, int slot) {
        return podiumCore(DimensionKind.HEAVEN, gx, gz, f, slot);
    }

    static List<int[]> podiumCore(DimensionKind kind, int gx, int gz, int f, int slot) {
        int[] p = layout(kind).pedestals()[slot];
        List<int[]> out = new ArrayList<>();
        for (int dy = 0; dy < p[1]; dy++) out.add(new int[]{gx + p[0], f + dy, gz + p[2]});
        return out;
    }

    /** Boden des Platzes: Ring aus Quarz um Michael, Sandsteinring unter den Sockeln, dazwischen glatter Sandstein. */
    private static Material plazaFloor(int x, int z, double r) {
        if (r <= 1.5) return Material.CHISELED_QUARTZ_BLOCK;
        if (r <= 3.5) return Math.floorMod(x + z, 2) == 0 ? Material.SMOOTH_QUARTZ : Material.QUARTZ_BRICKS;
        if (Math.abs(r - PLAZA_R) <= 0.8) return Material.CUT_SANDSTONE;
        if (Math.abs(r - 7) <= 0.5) return Material.CHISELED_SANDSTONE;
        return hash(x, 3, z, 31) < 0.12 ? Material.SANDSTONE : Material.SMOOTH_SANDSTONE;
    }

    static boolean free(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        Material m = b.getType();
        return m.isAir() || (b.isPassable() && !m.name().contains("CANDLE") && !m.name().contains("CARPET")
                && m != Material.FIRE && m != Material.SOUL_FIRE && !m.name().contains("LANTERN") && m != Material.LAVA
                && m != Material.WATER && !m.name().contains("PORTAL") && m != Material.END_GATEWAY);
    }

    private static boolean floorReplaceable(Material m) {
        if (!m.isSolid()) return false;
        return switch (m) {
            case OBSIDIAN, CRYING_OBSIDIAN, BEDROCK, REINFORCED_DEEPSLATE, GOLD_BLOCK, CHISELED_QUARTZ_BLOCK,
                 CHISELED_POLISHED_BLACKSTONE, MAGMA_BLOCK, CHEST, BARREL, LODESTONE -> false;
            default -> true;
        };
    }

    /** Aeltere Tore nachruesten: Altaere an den Sockeln, beim Himmel die Treppe (falls sie fehlt). */
    static void retrofit(World w, DimensionKind kind, int gx, int gz, int f) {
        gateAltars(w, kind, gx, gz, f);
        if (kind == DimensionKind.HEAVEN) heavenStairs(w, gx, gz, f);
    }

    // =====================================================================
    // Schutz und Sockel
    // =====================================================================

    /** TP7 (0.74): der Sockelblock ist eine Barriere; sichtbar ist der Buesten-Sockel aus {@link GateSockets}. */
    static Material pedestal(DimensionKind kind, boolean lit) {
        return Material.BARRIER;
    }

    /** Rahmenbloecke (Ringe 1 und 2 in und vor bzw. hinter der Ebene) und Sockel, die nie abgebaut werden duerfen. */
    static List<int[]> protectedBlocks(DimensionKind kind, int cx, int base, int plane, int f, int gx, int gz, boolean withPedestals) {
        Layout l = layout(kind);
        List<int[]> out = new ArrayList<>();
        if (kind == DimensionKind.HELL && withPedestals) {
            // SH26: kein Rahmen mehr; geschuetzt sind Kreis, Pentagramm und der Deckel des Schlunds (nicht hineingraben)
            out.addAll(HellIsland.protectedFloor(gx, gz, f));
        } else for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -1; dy <= l.openingTop() + 3; dy++) {
                int r = ringDistance(l, dx, dy);
                if (r == 0 || r > 3) continue;
                for (int dz = -1; dz <= 1; dz++) out.add(new int[]{cx + dx, base + dy, plane + dz});
            }
        }
        if (withPedestals) for (int[] p : l.pedestals()) out.add(new int[]{gx + p[0], f + p[1], gz + p[2]});
        if (withPedestals) {                                                 // TO2/TO3: Schilder und Feuerschalen
            for (int i = 0; i < l.pedestals().length; i++) {
                out.add(signAt(kind, gx, gz, f, i));
                out.addAll(podiumCore(kind, gx, gz, f, i));
                for (int[] b : bowls(kind, i)) {
                    out.add(new int[]{gx + b[0], f + b[1], gz + b[2]});
                    out.add(new int[]{gx + b[0], f + b[1] + 1, gz + b[2]});
                }
            }
        }
        return out;
    }

    /**
     * Feuerkorb: Pfosten aus Schwarzstein-Mauer, darauf brennender Netherrack (bzw. Seelenerde mit Seelenfeuer).
     * Ersetzt die Lagerfeuer, Rauch kommt als Partikel vom GateManager.
     */
    private static void fireBasket(World w, int x, int f, int z, boolean soul) {
        set(w, x, f, z, Material.POLISHED_BLACKSTONE_BRICK_WALL);
        set(w, x, f + 1, z, soul ? Material.SOUL_SOIL : Material.NETHERRACK);
        set(w, x, f + 2, z, soul ? Material.SOUL_FIRE : Material.FIRE);
    }

    static void hang(World w, int x, int y, int z, String blockData) {
        setData(w, x, y, z, data(blockData, Material.AIR));
    }
}
