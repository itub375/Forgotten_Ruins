package de.patrick.forgottenruins.site;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * 0.54 (SH20): Zerstoertes Dorf am Nether-Altar. Ein alter Dorfweg fuehrt vom Altar nach Sueden, links und rechts davon
 * 3 oder 4 kleine Haeuser aus Schwarzstein mit Balken und Dachresten aus Karmesin- bzw. Wirrholz: eines steht noch fast
 * ganz (Dachreste), ein bis zwei sind halb eingestuerzt, eines ist nur noch Grundmauer. Auf halbem Weg ein verfallener
 * Brunnen mit Lava. In bis zu zwei Haeusern eine kleine Truhe ({@link #LOOT}), dazu kaputte Einrichtung.
 * <p>
 * Ohne Bukkit: Bloecke kommen als Text ("minecraft:...") in Bauplan-Koordinaten der Altar-Vorlage (ungedreht, Altar
 * blickt nach Sueden = +z), Hoehe {@code ly} relativ zum Boden (0 = Bodenblock auf Ortshoehe). {@link PlanOverlay}
 * dreht und setzt sie, die Vorschau schreibt sie in eine Liste. Gleicher Seed = gleiches Dorf.
 */
public final class NetherVillage {

    /** Ziel fuer die Bloecke (Bauplan x, Hoehe ueber dem Boden, Bauplan z, Block als Text). */
    public interface Sink {
        void put(int lx, int ly, int lz, String block);
    }

    /** Truhe in einem Haus: Bauplan x, Hoehe ueber dem Boden, Bauplan z, Blickrichtung (x, z). */
    public record Chest(int lx, int ly, int lz, int fx, int fz) {}

    public static final String LOOT = "forgotten_ruins:chests/nether_village";

    /** Flaeche des Dorfes in Bauplan-Koordinaten (einschliesslich), suedlich an die Altar-Vorlage (16 x 17) angesetzt. */
    public static final int X0 = -6, X1 = 22, Z0 = 17, Z1 = 50;
    /** So weit reicht das Dorf hoechstens ueber die Mitte der Altar-Vorlage hinaus (fuer die Chunk-Reichweite). */
    static final int REACH = 44;
    /** Kopffreiheit ueber dem Dorf (fuer die Platzsuche). */
    static final int CLEARANCE = 9;

    private enum State { INTACT, HALF, RUIN }

    /** Hausplatz: Ecken, Tuerseite (+1 = Tuer in der Ostwand, -1 = Westwand) und Tuer-z. */
    private record Slot(int x0, int z0, int x1, int z1, int door, int doorZ) {}

    private static final Slot[] SLOTS = {
            new Slot(-4, 20, 2, 26, 1, 23),     // West, vorn
            new Slot(14, 23, 19, 28, -1, 25),   // Ost, vorn
            new Slot(-3, 37, 2, 42, 1, 39),     // West, hinten
            new Slot(14, 38, 20, 44, -1, 41),   // Ost, hinten
    };

    private static final int ROAD_X = 8, WELL_Z = 32, ROAD_END = 48;

    private final Sink out;
    private final SplittableRandom r;
    private final String theme;
    private final List<Chest> chests = new ArrayList<>();

    private NetherVillage(Sink out, long seed, String theme) {
        this.out = out;
        this.r = new SplittableRandom(seed ^ 0x51DEB0A7L);
        this.theme = theme == null ? "WASTES" : theme;
        this.crimsonHouse = !this.theme.equals("WARPED");                  // Holz des Brunnens
    }

    /** Dorf bauen. {@code theme}: Nether-Bewuchs (CRIMSON, WARPED, SOUL, WASTES). Rueckgabe: die Truhen. */
    public static List<Chest> build(long seed, String theme, Sink out) {
        NetherVillage v = new NetherVillage(out, seed, theme);
        v.road();
        v.well();
        int n = v.r.nextDouble() < 0.5 ? 3 : 4;
        List<Integer> slots = new ArrayList<>(List.of(0, 1, 2, 3));
        if (n == 3) slots.remove(2 + v.r.nextInt(2));                  // vorn immer beide, hinten einer
        List<State> states = new ArrayList<>(n == 3 ? List.of(State.INTACT, State.HALF, State.RUIN)
                : List.of(State.INTACT, State.HALF, State.HALF, State.RUIN));
        Collections.shuffle(states, new java.util.Random(v.r.nextLong()));
        int chestsLeft = 2;
        for (int i = 0; i < n; i++) {
            State st = states.get(i);
            boolean chest = st != State.RUIN && chestsLeft > 0 && (st == State.INTACT || v.r.nextDouble() < 0.7);
            if (chest) chestsLeft--;
            v.house(SLOTS[slots.get(i)], st, chest);
        }
        return v.chests;
    }

    // =====================================================================
    // Weg und Brunnen
    // =====================================================================

    private void road() {
        for (int z = Z0; z <= ROAD_END; z++) {
            int hw = z <= 20 ? 2 : 1;                                     // schliesst an den Pflasterweg des Altars an
            if (Math.abs(z - WELL_Z) <= 4) hw = 4 - (Math.abs(z - WELL_Z) == 4 ? 1 : 0);   // Platz um den Brunnen
            if (z >= ROAD_END - 1) hw = 2;                                // rundes Ende
            for (int x = ROAD_X - hw; x <= ROAD_X + hw; x++) {
                boolean edge = Math.abs(x - ROAD_X) == hw;
                double gap = edge ? 0.35 : 0.12;
                if (z > ROAD_END - 3) gap += 0.25;
                if (this.r.nextDouble() < gap) continue;                  // Luecken: altes Gelaende schaut durch
                put(x, 0, z, pathTile());
            }
        }
    }

    /** Trampelpfad von der Tuer zum Weg. */
    private void doorPath(Slot s) {
        int from = s.door > 0 ? s.x1 + 1 : ROAD_X + 2, to = s.door > 0 ? ROAD_X - 2 : s.x0 - 1;
        for (int x = Math.min(from, to); x <= Math.max(from, to); x++) {
            if (this.r.nextDouble() < 0.3) continue;
            put(x, 0, s.doorZ, pathTile());
        }
    }

    private String pathTile() {
        double p = this.r.nextDouble();
        if (p < 0.30) return "minecraft:polished_blackstone_bricks";
        if (p < 0.55) return "minecraft:cracked_polished_blackstone_bricks";
        if (p < 0.75) return "minecraft:blackstone";
        if (p < 0.88) return "minecraft:polished_blackstone";
        return this.theme.equals("SOUL") ? "minecraft:soul_soil" : "minecraft:gravel";
    }

    /** Verfallener Brunnen mitten auf dem Platz: 5 x 5, innen Lava, zwei Pfosten, ein abgeknickter Balken mit Kette. */
    private void well() {
        int cx = ROAD_X, cz = WELL_Z;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx, z = cz + dz;
                boolean ring = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (ring) {
                    put(x, 0, z, "minecraft:polished_blackstone_bricks");
                    put(x, -1, z, "minecraft:blackstone");
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    if (corner || this.r.nextDouble() < 0.78) {           // ein paar Steine sind herausgebrochen
                        put(x, 1, z, this.r.nextDouble() < 0.35 ? "minecraft:cracked_polished_blackstone_bricks" : "minecraft:polished_blackstone_bricks");
                    } else {
                        put(x, 1, z, "minecraft:polished_blackstone_brick_slab[type=bottom]");
                    }
                } else {
                    put(x, -2, z, "minecraft:blackstone");
                    put(x, -1, z, "minecraft:lava");
                    put(x, 0, z, "minecraft:lava");
                    put(x, 1, z, "minecraft:air");
                }
            }
        }
        // Pfosten (Ost und West) und ein Balken, dessen Ostende abgebrochen ist
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 2; y <= (s < 0 ? 4 : 3); y++) put(cx + 2 * s, y, cz, "minecraft:polished_blackstone_wall[up=true]");
        }
        String log = strippedLog() + "[axis=x]";
        for (int x = cx - 2; x <= cx; x++) put(x, 5, cz, log);
        put(cx + 1, 5, cz, plankSlab() + "[type=top]");
        put(cx, 4, cz, "minecraft:iron_chain[axis=y]");
        put(cx, 3, cz, "minecraft:iron_chain[axis=y]");
        put(cx + 3, 1, cz + 1, strippedLog() + "[axis=z]");             // heruntergefallenes Balkenstueck
        put(cx + 3, 1, cz + 2, strippedLog() + "[axis=z]");
    }

    // =====================================================================
    // Haeuser
    // =====================================================================

    private boolean crimsonHouse;

    private void house(Slot s, State st, boolean chest) {
        this.crimsonHouse = switch (this.theme) {
            case "CRIMSON" -> true;
            case "WARPED" -> false;
            default -> this.r.nextBoolean();
        };
        int x0 = s.x0, x1 = s.x1, z0 = s.z0, z1 = s.z1;
        int wallH = st == State.INTACT ? 4 : 3 + this.r.nextInt(2);
        // Einsturz: eine Ecke ist am tiefsten, die Mauern fallen dorthin ab
        double ax = this.r.nextBoolean() ? 1 : -1, az = this.r.nextBoolean() ? 1 : -1;
        int doorX = s.door > 0 ? x1 : x0;
        doorPath(s);
        // ---------------------------------------------------------------- Boden
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                if (wall) {
                    put(x, 0, z, "minecraft:polished_blackstone_bricks");
                    put(x, -1, z, "minecraft:blackstone");
                    continue;
                }
                double hole = st == State.INTACT ? 0.12 : st == State.HALF ? 0.3 : 0.65;
                if (this.r.nextDouble() < hole) continue;               // Dielen fehlen: Boden darunter
                put(x, 0, z, this.r.nextDouble() < 0.85 ? planks() : "minecraft:blackstone");
            }
        }
        // ---------------------------------------------------------------- Mauern
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                if (!wall) continue;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                int h = wallHeight(st, wallH, x, z, s, ax, az, corner);
                boolean door = x == doorX && (z == s.doorZ);
                for (int y = 1; y <= h; y++) {
                    if (door && y <= 2) {
                        put(x, y, z, "minecraft:air");
                        continue;
                    }
                    if (door && y == 3) {
                        put(x, y, z, strippedLog() + (x == x0 || x == x1 ? "[axis=z]" : "[axis=x]"));
                        continue;
                    }
                    if (!corner && y >= 2 && y <= 3 && window(s, x, z) && st != State.RUIN) {
                        put(x, y, z, "minecraft:air");
                        continue;
                    }
                    put(x, y, z, corner ? strippedLog() + "[axis=y]" : wallStone(y, h));
                }
                if (h >= 1 && h < wallH && !corner && this.r.nextDouble() < 0.3) {
                    put(x, h + 1, z, this.r.nextBoolean() ? "minecraft:polished_blackstone_brick_slab[type=bottom]" : "minecraft:blackstone_slab[type=bottom]");
                }
            }
        }
        // ---------------------------------------------------------------- Dach bzw. Dachreste
        int ridge = -1;
        if (st == State.INTACT) ridge = roof(s, wallH, 0.22);
        else if (st == State.HALF) beams(s, wallH, ax, az);
        // ---------------------------------------------------------------- Innen: kaputte Einrichtung, Truhe
        interior(s, st, chest, ridge);
        // ---------------------------------------------------------------- Schutt um das Haus
        int rubble = st == State.INTACT ? 3 : st == State.HALF ? 8 : 6;
        for (int i = 0; i < rubble; i++) {
            int x = x0 - 2 + this.r.nextInt(x1 - x0 + 5), z = z0 - 2 + this.r.nextInt(z1 - z0 + 5);
            boolean inside = x > x0 && x < x1 && z > z0 && z < z1;
            boolean onWall = x >= x0 && x <= x1 && z >= z0 && z <= z1 && !inside;
            if (onWall) continue;
            if (Math.abs(x - ROAD_X) <= 1) continue;                       // Weg bleibt frei
            put(x, 1, z, rubbleBlock());
        }
    }

    private int wallHeight(State st, int wallH, int x, int z, Slot s, double ax, double az, boolean corner) {
        if (st == State.INTACT) {
            if (!corner && this.r.nextDouble() < 0.08) return wallH - 1;   // ein paar Steine oben fehlen
            return wallH;
        }
        double ux = (x - (s.x0 + s.x1) / 2.0) / Math.max(1, (s.x1 - s.x0) / 2.0);
        double uz = (z - (s.z0 + s.z1) / 2.0) / Math.max(1, (s.z1 - s.z0) / 2.0);
        double slope = 0.5 + 0.5 * (ux * ax + uz * az) / 2.0;                // 0 = eingestuerzte Ecke, 1 = hoechste
        if (st == State.HALF) {
            int h = (int) Math.round(wallH * Math.min(1, 0.15 + slope * 1.1) + (this.r.nextDouble() - 0.5) * 1.4);
            if (corner) h = Math.max(h, 1);
            return Math.max(0, Math.min(wallH + (corner ? 1 : 0), h));
        }
        int h = this.r.nextDouble() < 0.25 ? 0 : 1 + (this.r.nextDouble() < 0.3 ? 1 : 0);
        if (corner) h = 1 + this.r.nextInt(2);
        return h;
    }

    private boolean window(Slot s, int x, int z) {
        int mx = (s.x0 + s.x1) / 2, mz = (s.z0 + s.z1) / 2;
        if ((x == s.x0 || x == s.x1) && Math.abs(z - mz) <= 0 && z != s.doorZ) return true;
        if ((z == s.z0 || z == s.z1) && (x == mx - 1 || x == mx + 1)) return true;
        return false;
    }

    /**
     * Satteldach (First in Laengsrichtung z) mit Loechern; {@code holes}: Anteil fehlender Teile. Rueckgabe: Hoehe des
     * Firstbalkens (-1 = keiner).
     */
    private int roof(Slot s, int wallH, double holes) {
        int base = wallH + 1;
        int w = s.x1 - s.x0;                                               // Dach ueber die ganze Breite, 1 Ueberstand
        int half = (w + 2) / 2;
        int mid = (s.x0 + s.x1) / 2;
        boolean odd = (w % 2) == 0;                                        // ungerade Breite: First als Platte
        for (int z = s.z0 - 1; z <= s.z1 + 1; z++) {
            boolean gable = z == s.z0 || z == s.z1;
            for (int i = 0; i <= half; i++) {
                int y = base + i;
                int xl = s.x0 - 1 + i, xr = s.x1 + 1 - i;
                if (xl > xr) break;
                if (xl == xr) {
                    if (this.r.nextDouble() >= holes) put(xl, y, z, plankSlab() + "[type=bottom]");
                    break;
                }
                if (this.r.nextDouble() >= holes) put(xl, y, z, stairs() + "[facing=east,half=bottom,shape=straight]");
                if (this.r.nextDouble() >= holes) put(xr, y, z, stairs() + "[facing=west,half=bottom,shape=straight]");
                if (gable) {                                               // Giebel aus Stein bis unters Dach
                    for (int x = xl + 1; x < xr; x++) {
                        if (z < s.z0 || z > s.z1) continue;
                        if (this.r.nextDouble() < 0.15) continue;
                        put(x, y, z, wallStone(y, y));
                    }
                }
            }
        }
        if (!odd) return -1;
        int ridge = base + half - 1;                                       // Firstbalken unter dem First
        for (int z = s.z0; z <= s.z1; z++) {
            if (z != (s.z0 + s.z1) / 2 && this.r.nextDouble() < 0.2) continue;
            put(mid, ridge, z, strippedLog() + "[axis=z]");
        }
        return ridge;
    }

    /** Halb eingestuerzt: nur noch einzelne Querbalken und ein paar Dachstufen auf der hoeheren Seite. */
    private void beams(Slot s, int wallH, double ax, double az) {
        int y = wallH + 1;
        int zHigh = az > 0 ? s.z1 - 1 : s.z0 + 1;
        int[] zs = {zHigh, (s.z0 + s.z1) / 2};
        for (int k = 0; k < zs.length; k++) {
            int z = zs[k];
            int len = s.x1 - s.x0 + 1 - (k == 0 ? 0 : 2 + this.r.nextInt(2));
            int xs = ax > 0 ? s.x1 - len + 1 : s.x0;
            for (int x = xs; x < xs + len; x++) put(x, k == 0 ? y : y - 1, z, strippedLog() + "[axis=x]");
        }
        // Dachstufen nur ueber der hoeheren Haelfte
        int xFrom = ax > 0 ? (s.x0 + s.x1) / 2 : s.x0 - 1, xTo = ax > 0 ? s.x1 + 1 : (s.x0 + s.x1) / 2;
        for (int z = az > 0 ? (s.z0 + s.z1) / 2 : s.z0; z <= (az > 0 ? s.z1 : (s.z0 + s.z1) / 2); z++) {
            if (this.r.nextDouble() < 0.4) continue;
            int x = ax > 0 ? s.x1 + 1 : s.x0 - 1;
            if (x < xFrom - 1 || x > xTo + 1) continue;
            put(x, y, z, stairs() + (ax > 0 ? "[facing=west,half=bottom,shape=straight]" : "[facing=east,half=bottom,shape=straight]"));
        }
        // ein heruntergestuerzter Balken liegt schraeg im Haus
        int mz = (s.z0 + s.z1) / 2 + (az > 0 ? -1 : 1);
        put((s.x0 + s.x1) / 2, 1, mz, strippedLog() + "[axis=x]");
        put((s.x0 + s.x1) / 2 + 1, 2, mz, strippedLog() + "[axis=x]");
    }

    private void interior(Slot s, State st, boolean chest, int ridge) {
        int ix0 = s.x0 + 1, ix1 = s.x1 - 1, iz0 = s.z0 + 1, iz1 = s.z1 - 1;
        int back = s.door > 0 ? ix0 : ix1;                                // Wand gegenueber der Tuer
        int fx = s.door > 0 ? 1 : -1;
        List<int[]> free = new ArrayList<>();
        for (int x = ix0; x <= ix1; x++) {
            for (int z = iz0; z <= iz1; z++) {
                if (z == s.doorZ && Math.abs(x - (s.door > 0 ? ix1 : ix0)) <= 1) continue;   // Tuer frei
                free.add(new int[] {x, z});
            }
        }
        Collections.shuffle(free, new java.util.Random(this.r.nextLong()));
        int k = 0;
        if (chest) {
            int cz = iz0 + this.r.nextInt(iz1 - iz0 + 1);
            put(back, 0, cz, planks());
            put(back, 1, cz, "minecraft:chest[facing=" + (fx > 0 ? "east" : "west") + ",type=single]");
            this.chests.add(new Chest(back, 1, cz, fx, 0));
            free.removeIf(p -> p[0] == back && p[1] == cz);
        }
        if (st == State.RUIN) {                                           // Grundmauer: nur Reste am Boden
            for (int i = 0; i < 3 && k < free.size(); i++, k++) {
                int[] p = free.get(k);
                put(p[0], 1, p[1], this.r.nextBoolean() ? rubbleBlock() : "minecraft:cobweb");
            }
            if (k < free.size()) {
                int[] p = free.get(k++);
                put(p[0], 0, p[1], "minecraft:netherrack");
                put(p[0], 1, p[1], this.crimsonHouse ? "minecraft:fire" : "minecraft:soul_fire");   // glimmt noch
                if (!this.crimsonHouse) put(p[0], 0, p[1], "minecraft:soul_soil");
            }
            return;
        }
        String[] furniture = {
                "minecraft:barrel[facing=" + (this.r.nextBoolean() ? "north" : "east") + ",open=false]",   // umgekippt
                "minecraft:crafting_table",
                "minecraft:cauldron",
                plankSlab() + "[type=bottom]",                            // Tischplatte ohne Beine
                fence(),
                "minecraft:cobweb",
                "minecraft:cobweb",
                "minecraft:soul_lantern[hanging=false]",
                "minecraft:bone_block[axis=" + (this.r.nextBoolean() ? "x" : "z") + "]",
                "minecraft:flower_pot",
        };
        int n = st == State.INTACT ? 6 : 4;
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < furniture.length; i++) idx.add(i);
        Collections.shuffle(idx, new java.util.Random(this.r.nextLong()));
        for (int i = 0; i < n && k < free.size(); i++, k++) {
            int[] p = free.get(k);
            put(p[0], 0, p[1], planks());                                 // Moebel stehen auf Dielen
            put(p[0], 1, p[1], furniture[idx.get(i)]);
        }
        // umgestuerzter Stuhl (Treppe auf der Seite) und eine haengende Kette
        if (k < free.size()) {
            int[] p = free.get(k++);
            put(p[0], 0, p[1], planks());
            put(p[0], 1, p[1], stairs() + "[facing=south,half=top,shape=straight]");
        }
        if (ridge > 0) {                                                  // Laterne an einer Kette unter dem Firstbalken
            int mx = (s.x0 + s.x1) / 2, mz = (s.z0 + s.z1) / 2;
            for (int y = ridge - 1; y >= 4; y--) put(mx, y, mz, "minecraft:iron_chain[axis=y]");
            put(mx, 3, mz, "minecraft:soul_lantern[hanging=true]");
        }
    }

    // =====================================================================
    // Materialien
    // =====================================================================

    private String wood() {
        return this.crimsonHouse ? "crimson" : "warped";
    }

    private String planks() {
        return "minecraft:" + wood() + "_planks";
    }

    private String plankSlab() {
        return "minecraft:" + wood() + "_slab";
    }

    private String stairs() {
        return "minecraft:" + wood() + "_stairs";
    }

    private String fence() {
        return "minecraft:" + wood() + "_fence";
    }

    private String strippedLog() {
        return "minecraft:stripped_" + wood() + "_stem";
    }

    private String wallStone(int y, int h) {
        double p = this.r.nextDouble();
        if (y == 1 && p < 0.5) return "minecraft:polished_blackstone_bricks";
        if (p < 0.34) return "minecraft:blackstone";
        if (p < 0.62) return "minecraft:polished_blackstone_bricks";
        if (p < 0.88) return "minecraft:cracked_polished_blackstone_bricks";
        if (p < 0.97) return "minecraft:polished_blackstone";
        return "minecraft:gilded_blackstone";
    }

    private String rubbleBlock() {
        double p = this.r.nextDouble();
        if (p < 0.3) return "minecraft:blackstone";
        if (p < 0.5) return "minecraft:cracked_polished_blackstone_bricks";
        if (p < 0.7) return "minecraft:polished_blackstone_brick_slab[type=bottom]";
        if (p < 0.85) return "minecraft:blackstone_slab[type=bottom]";
        return strippedLog() + "[axis=" + (this.r.nextBoolean() ? "x" : "z") + "]";
    }

    private void put(int x, int y, int z, String b) {
        this.out.put(x, y, z, b);
    }
}
