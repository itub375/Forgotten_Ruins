package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Vorschau 0.35 ohne Server: plant einen Oberwelt-Ort in kuenstlichem Gelaende (Huegel, Meer, Hoehlen, Baeume) mit dem
 * echten {@link OverworldPlanner#placeIn}, baut ihn Chunk fuer Chunk in zufaelliger Reihenfolge mit dem echten
 * {@link OverworldBuilder} und prueft:
 * <ul>
 *   <li>kein Chunk schreibt ausserhalb seiner eigenen Saeulen,</li>
 *   <li>eine zweite, andere Reihenfolge ergibt dieselbe Welt (Verfall der Vorlage ausgenommen): keine Naehte,</li>
 *   <li>wie viele Baumreste fuer den Baum-Aufraeumer gemerkt wurden.</li>
 * </ul>
 * Aufruf: java ... OverworldHarness <res-Ordner> <shrine|graveyard|church|monastery> <Gelaende-Seed> <Ausgabe.vol> [flach|huegel|kueste]
 */
public final class OverworldHarness {

    static final int MIN_Y = -64, H = 264, SEA = 63;

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        SiteType type = SiteType.valueOf(args[1].toUpperCase());
        long terrainSeed = Long.parseLong(args[2]);
        Path out = Path.of(args[3]);
        String mode = args.length > 4 ? args[4] : "";

        Field cacheF = StructureTemplate.class.getDeclaredField("CACHE");
        cacheF.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String, StructureTemplate> cache = (Map<String, StructureTemplate>) cacheF.get(null);
        Layout[] graves = new Layout[5];
        for (int v = 0; v < 5; v++) {
            graves[v] = layout(res, "graveyard_" + v);
            String n = "forgotten_graveyard_" + v;
            cache.put(n, NetherHarness.loadTemplate(res.resolve("datapack/data/forgotten_ruins/structure/" + n + ".nbt"), n,
                    SiteType.GRAVEYARD, graves[v]));
        }
        Layout main = switch (type) {
            case CHURCH -> layout(res, "church");
            case SHRINE -> layout(res, "shrine");
            case MONASTERY -> layout(res, "monastery");
            case GRAVEYARD -> graves[0];
        };
        if (type != SiteType.GRAVEYARD) {
            String n = switch (type) {
                case CHURCH -> "ruined_chapel";
                case SHRINE -> "forgotten_shrine";
                default -> "forgotten_monastery";
            };
            cache.put(n, NetherHarness.loadTemplate(res.resolve("datapack/data/forgotten_ruins/structure/" + n + ".nbt"), n, type, main));
        }

        // Standardwerte wie in SiteConfig (config.yml)
        SiteConfig.Search set = switch (type) {
            case CHURCH -> new SiteConfig.Search(24, 4, 12, 0.5, 3, 0, 0.35, 16);
            case GRAVEYARD -> new SiteConfig.Search(24, 4, 10, 0.5, 3);
            case SHRINE -> new SiteConfig.Search(20, 4, 8, 0.3, 3);
            case MONASTERY -> new SiteConfig.Search(40, 4, 16, 0.75, 3, 1, 0.35, 24);
        };
        int[] m = switch (type) {
            case CHURCH -> new int[] {5, 20};
            case GRAVEYARD -> new int[] {4, 14};
            case SHRINE -> new int[] {3, 10};
            case MONASTERY -> new int[] {6, 24};
        };
        boolean under = type == SiteType.MONASTERY || type == SiteType.CHURCH;
        int[] shape = {m[0], m[1], under ? 5 : 0, under ? 10 : 0, under ? 12 : 0, under ? 1 : 0, SEA, MIN_Y, under ? 1 : 0};

        Land land = new Land(terrainSeed, mode);
        long seed = RasterPlanner.mix(terrainSeed, type.ordinal(), 3, 5);
        int bx = 8, bz = 8;
        if (mode.contains("kueste")) bx = land.coastX - 10;               // Rasterzelle knapp am Ufer
        long t0 = System.nanoTime();
        WorldgenPlan.Data d = OverworldPlanner.placeIn(land, type, "test_" + type.id(), 0, 0, bx, bz, seed, set, shape, SEA, main,
                v -> graves[v], "w");
        long t1 = System.nanoTime();
        if (d == null) {
            System.out.printf("Keine passende Stelle (%.0f ms)%n", (t1 - t0) / 1e6);
            System.exit(3);
        }
        Layout ml = type == SiteType.GRAVEYARD ? graves[d.variant] : main;
        StructureTemplate tm = StructureTemplate.cached(type, d.variant);
        StructureTemplate ta = d.annexVariant >= 0 ? StructureTemplate.cached(SiteType.GRAVEYARD, d.annexVariant) : null;
        Placement pa = ta == null ? null : Placement.annex(new Placement(d.ox, d.oy, d.oz, d.rot, tm.sizeX, tm.sizeZ), ml,
                graves[d.annexVariant], d.floor);
        WorldgenPlan plan = new WorldgenPlan(d, tm, ml, OverworldPlanner.margin(shape), 0, 0, ta, ta == null ? null : graves[d.annexVariant], pa);
        System.out.printf("Plan %s: Variante %d, Friedhof %d, Boden %d, Drehung %d, Ecke %d/%d/%d, %s%n", d.id, d.variant, d.annexVariant,
                d.floor, d.rot * 90, d.ox, d.oy, d.oz, d.note);
        System.out.printf("  Platzwahl %.0f ms (%d Höhenabfragen), Fläche %d..%d / %d..%d, Ankunft %s%n", (t1 - t0) / 1e6, land.queries,
                plan.bounds[0], plan.bounds[2], plan.bounds[1], plan.bounds[3], java.util.Arrays.toString(d.entry));

        int x0 = (plan.chunkX0() - 1) << 4, z0 = (plan.chunkZ0() - 1) << 4;
        int x1 = ((plan.chunkX1() + 2) << 4) - 1, z1 = ((plan.chunkZ1() + 2) << 4) - 1;
        Grid a = new Grid(x0, z0, x1, z1, land);
        long t2 = System.nanoTime();
        int placed = buildAll(plan, a, new Random(1));
        long t3 = System.nanoTime();
        int seeds = plan.treeSeeds.size(), leaves = plan.clearedLeaves.size();
        WorldgenPlan plan2 = new WorldgenPlan(d, tm, ml, OverworldPlanner.margin(shape), 0, 0, ta, ta == null ? null : graves[d.annexVariant], pa);
        Grid b = new Grid(x0, z0, x1, z1, land);
        buildAll(plan2, b, new Random(99));
        int chunks = (plan.chunkX1() - plan.chunkX0() + 1) * (plan.chunkZ1() - plan.chunkZ0() + 1);
        System.out.printf("  Bau: %d Blöcke in %d Chunks, %.1f ms je Chunk%n", placed, chunks, (t3 - t2) / 1e6 / chunks);
        System.out.println("  Schreiben außerhalb des eigenen Chunks: " + a.foreign);
        int diff = a.diff(b);
        System.out.println("  Andere Reihenfolge, abweichende Blöcke (ohne Verfall): " + diff
                + "; Baumreste gemerkt: " + seeds + " Stämme, " + leaves + " Laub (zweiter Lauf " + plan2.treeSeeds.size() + "/" + plan2.clearedLeaves.size() + ")");
        a.write(out, plan);
        if (a.foreign > 0 || diff > 0) System.exit(2);
    }

    static Layout layout(Path res, String name) throws IOException {
        try (InputStream in = Files.newInputStream(res.resolve("layouts/" + name + ".json"))) {
            return Layout.load(in);
        }
    }

    private static int buildAll(WorldgenPlan plan, Grid g, Random r) {
        List<int[]> order = new ArrayList<>();
        for (int cx = plan.chunkX0(); cx <= plan.chunkX1(); cx++) {
            for (int cz = plan.chunkZ0(); cz <= plan.chunkZ1(); cz++) order.add(new int[] {cx, cz});
        }
        Collections.shuffle(order, r);
        int n = 0;
        for (int[] c : order) {
            g.chunkX = c[0];
            g.chunkZ = c[1];
            n += OverworldBuilder.build(plan, g, c[0], c[1], List.of());
        }
        return n;
    }

    // =====================================================================
    // Kuenstliche Oberwelt
    // =====================================================================

    static final class Land implements NetherTerrain {
        final long seed;
        final String mode;
        final int coastX = 60;
        int queries;

        Land(long seed, String mode) {
            this.seed = seed;
            this.mode = mode;
        }

        double h2(int x, int z) {
            long v = this.seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
            v ^= v >>> 33; v *= 0xFF51AFD7ED558CCDL; v ^= v >>> 33;
            return ((v >>> 11) * 0x1.0p-53) * 2 - 1;
        }

        double vn(double x, double z) {
            int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
            double fx = s(x - xi), fz = s(z - zi);
            return (1 - fx) * ((1 - fz) * h2(xi, zi) + fz * h2(xi, zi + 1)) + fx * ((1 - fz) * h2(xi + 1, zi) + fz * h2(xi + 1, zi + 1));
        }

        static double s(double t) {
            return t * t * (3 - 2 * t);
        }

        int height(int x, int z) {
            double amp = this.mode.contains("huegel") ? 2.6 : this.mode.contains("flach") ? 0.3 : 1;
            double h = 74 + amp * (9 * vn(x / 70.0, z / 70.0) + 4 * vn(x / 23.0 + 50, z / 23.0) + 1.5 * vn(x / 7.0, z / 7.0 + 9));
            if (this.mode.contains("kueste")) h -= Math.max(0, (x - this.coastX) * 0.35);   // Osten faellt ins Meer
            return (int) Math.round(h);
        }

        boolean cave(int x, int y, int z) {
            long v = this.seed * 31 ^ (x >> 3) * 0x9E3779B97F4A7C15L ^ (y >> 2) * 0x632BE59BD9B4E019L ^ (z >> 3) * 0xC2B2AE3D27D4EB4FL;
            v ^= v >>> 29; v *= 0xBF58476D1CE4E5B9L; v ^= v >>> 32;
            return (v & 31) == 0;
        }

        boolean tree(int x, int z) {
            long v = this.seed * 7 ^ x * 0x9E3779B97F4A7C15L ^ z * 0x632BE59BD9B4E019L;
            v ^= v >>> 31; v *= 0x94D049BB133111EBL; v ^= v >>> 29;
            return Math.floorMod(v, 70) == 0;
        }

        @Override
        public int[] surface(int x, int z) {
            this.queries++;
            int h = height(x, z);
            return new int[] {h, Math.max(h, h < SEA ? SEA : h)};
        }

        @Override
        public Column column(int x, int z) {
            return new Column(0, new boolean[0], new boolean[0]);
        }

        @Override
        public String describe() {
            return "kuenstlich";
        }
    }

    /** Welt als Feld (y -64..199). Schreibt nur im aktuellen Chunk (sonst gezaehlt). */
    static final class Grid implements BlockCanvas {
        final int x0, z0, sx, sz;
        final Material[] mat;
        final BlockData[] data;
        int chunkX, chunkZ, foreign;

        Grid(int x0, int z0, int x1, int z1, Land t) {
            this.x0 = x0;
            this.z0 = z0;
            this.sx = x1 - x0 + 1;
            this.sz = z1 - z0 + 1;
            this.mat = new Material[this.sx * H * this.sz];
            this.data = new BlockData[this.mat.length];
            java.util.Arrays.fill(this.mat, Material.AIR);
            for (int x = 0; x < this.sx; x++) {
                for (int z = 0; z < this.sz; z++) {
                    int wx = x + x0, wz = z + z0, h = t.height(wx, wz);
                    boolean wet = h < SEA;
                    for (int y = MIN_Y; y <= Math.max(h, SEA); y++) {
                        Material m;
                        if (y == MIN_Y) m = Material.BEDROCK;
                        else if (y > h) m = Material.WATER;
                        else if (y == h) m = wet || h <= SEA + 1 ? Material.SAND : Material.GRASS_BLOCK;
                        else if (y > h - 4) m = wet ? Material.SAND : Material.DIRT;
                        else if (y < 0) m = Material.DEEPSLATE;
                        else m = t.cave(wx, y, wz) && y < h - 8 ? Material.CAVE_AIR : Material.STONE;
                        this.mat[i(x, y - MIN_Y, z)] = m;
                    }
                    if (!wet && h > SEA + 1 && t.height(wx, wz) == h) {
                        if (t.tree(wx, wz) && x > 2 && z > 2 && x < this.sx - 3 && z < this.sz - 3) {
                            for (int y = h + 1; y <= h + 5; y++) this.mat[i(x, y - MIN_Y, z)] = Material.OAK_LOG;
                            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 3; dy <= 6; dy++) {
                                if (dx * dx + dz * dz + (dy - 5) * (dy - 5) > 6) continue;
                                int k = i(x + dx, h + dy - MIN_Y, z + dz);
                                if (this.mat[k] == Material.AIR) this.mat[k] = Material.OAK_LEAVES;
                            }
                        } else if (((wx * 31 + wz * 17) & 7) == 0 && this.mat[i(x, h + 1 - MIN_Y, z)] == Material.AIR) {
                            this.mat[i(x, h + 1 - MIN_Y, z)] = Material.SHORT_GRASS;
                        }
                    }
                }
            }
        }

        int i(int lx, int ly, int lz) {
            return (lx * H + ly) * this.sz + lz;
        }

        boolean in(int x, int y, int z) {
            return x >= this.x0 && z >= this.z0 && x < this.x0 + this.sx && z < this.z0 + this.sz && y >= MIN_Y && y < MIN_Y + H;
        }

        @Override
        public Material type(int x, int y, int z) {
            if (y >= MIN_Y + H) return Material.AIR;
            return in(x, y, z) ? this.mat[i(x - this.x0, y - MIN_Y, z - this.z0)] : Material.BEDROCK;
        }

        @Override
        public BlockData data(int x, int y, int z) {
            if (!in(x, y, z)) return type(x, y, z).createBlockData();
            BlockData d = this.data[i(x - this.x0, y - MIN_Y, z - this.z0)];
            return d != null ? d : this.mat[i(x - this.x0, y - MIN_Y, z - this.z0)].createBlockData();
        }

        @Override
        public int highest(int x, int z) {
            for (int y = MIN_Y + H - 1; y > MIN_Y; y--) if (!type(x, y, z).isAir()) return y;
            return MIN_Y;
        }

        @Override
        public void set(int x, int y, int z, BlockData d) {
            if ((x >> 4) != this.chunkX || (z >> 4) != this.chunkZ) {
                this.foreign++;
                return;
            }
            if (!in(x, y, z)) return;
            int k = i(x - this.x0, y - MIN_Y, z - this.z0);
            this.mat[k] = d == null ? Material.AIR : d.getMaterial();
            this.data[k] = d;
        }

        private static String norm(Material m) {
            String n = m.name().replace("MOSSY_", "").replace("CRACKED_", "");
            return n;
        }

        /** Abweichungen ohne den zufaelligen Verfall der Vorlage (moosig, rissig) und ohne zufaellige Fuellsteine. */
        int diff(Grid o) {
            int n = 0;
            for (int k = 0; k < this.mat.length; k++) {
                Material p = this.mat[k], q = o.mat[k];
                if (p == q) continue;
                if (norm(p).equals(norm(q))) continue;
                n++;
            }
            return n;
        }

        void write(Path p, WorldgenPlan plan) throws IOException {
            Map<Material, Integer> ids = new LinkedHashMap<>();
            for (Material m : this.mat) ids.putIfAbsent(m, ids.size());
            try (DataOutputStream o = new DataOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(p.toFile())))) {
                o.writeInt(this.x0); o.writeInt(this.z0); o.writeInt(this.sx); o.writeInt(this.sz); o.writeInt(MIN_Y); o.writeInt(H);
                o.writeInt(plan.floor);
                int[] r = plan.rect, a = plan.annexRect == null ? plan.rect : plan.annexRect;
                for (int v : r) o.writeInt(v);
                for (int v : a) o.writeInt(v);
                o.writeInt(ids.size());
                for (Material m : ids.keySet()) o.writeUTF(m.name().toLowerCase());
                for (Material m : this.mat) o.writeShort(ids.get(m));
            }
        }
    }
}
