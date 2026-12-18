package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.MockBlockData;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.structure.Palette;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.GZIPInputStream;

/**
 * Vorschau 0.34 ohne Server: plant einen Nether-Ort in einem kuenstlichen Nether-Gelaende (3D-Rauschen mit Hoehlen,
 * Lavasee bei y 31, Grundgestein oben und unten), baut ihn Chunk fuer Chunk in zufaelliger Reihenfolge mit dem echten
 * {@link NetherBuilder} und prueft:
 * <ul>
 *   <li>kein Chunk schreibt ausserhalb seiner eigenen Saeulen,</li>
 *   <li>Grundgestein und die Schutzzone darunter/darueber bleiben unberuehrt,</li>
 *   <li>eine zweite, andere Reihenfolge ergibt dieselbe Form (fest/frei je Block): keine Naehte,</li>
 * </ul>
 * und schreibt das Ergebnis fuer {@code render.py}.
 *
 * Aufruf: java ... NetherHarness <res-Ordner> <shrine|church|monastery> <Thema> <Gelaende-Seed> <Ausgabe.vol>
 */
public final class NetherHarness {

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        SiteType type = SiteType.valueOf(args[1].toUpperCase());
        String theme = args[2].toUpperCase();
        long terrainSeed = Long.parseLong(args[3]);
        Path out = Path.of(args[4]);
        boolean flat = args.length > 5 && args[5].contains("ohne");
        boolean open = args.length > 5 && args[5].contains("offen");
        boolean kopf = args.length > 5 && args[5].contains("kopf");          // 0.41: kopfueber versuchen
        boolean decke = args.length > 5 && args[5].contains("decke");        // 0.41: grosse Hoehle mit Decke um y 90

        String file = switch (type) {
            case CHURCH -> "church";
            case SHRINE -> "shrine";
            case MONASTERY -> "monastery";
            default -> throw new IllegalArgumentException();
        };
        Layout layout;
        try (InputStream in = Files.newInputStream(res.resolve("layouts/" + file + ".json"))) {
            layout = Layout.load(in);
        }
        String nbt = switch (type) {
            case CHURCH -> "ruined_chapel";
            case SHRINE -> "forgotten_shrine";
            default -> "forgotten_monastery";
        };
        StructureTemplate base = loadTemplate(res.resolve("datapack/data/forgotten_ruins/structure/" + nbt + ".nbt"), nbt, type, layout);
        Field cache = StructureTemplate.class.getDeclaredField("CACHE");
        cache.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String, StructureTemplate> cm = (Map<String, StructureTemplate>) cache.get(null);
        cm.put(nbt, base);

        Synth terrain = new Synth(terrainSeed, open);
        terrain.ceiling = decke;
        terrain.rock = args.length > 5 && args[5].contains("fels");
        long seed = NetherPlanner.mix(terrainSeed, type.ordinal(), 3, 5);
        long t0 = System.nanoTime();
        WorldgenPlan.Data d = NetherPlanner.placeIn(flat ? null : terrain, terrainSeed, type, "test_" + file, 0, 0, 8, 8, seed, theme, "w",
                kopf ? 1.0 : 0.0);
        long t1 = System.nanoTime();
        NetherPlanner.Cfg cfg = NetherPlanner.CFG.get(type);
        WorldgenPlan plan = new WorldgenPlan(d, NetherPlanner.template(type, seed, d.flip), layout, cfg.margin(), cfg.apron(), cfg.rootDepth());
        if (plan.flipped) {
            Placement rp = plan.realPlacement();
            System.out.printf("KOPFUEBER: Decke y %d, Welt-Ecke %d/%d/%d, Hoehe %d (Welt y %d..%d)%n", plan.realFloor(), rp.ox(), rp.oy(), rp.oz(),
                    rp.sizeY(), rp.oy(), rp.oy() + rp.sizeY() - 1);
            for (Layout.Socket so : layout.sockets) {
                int[] xz = rp.world(so.block().x(), so.block().z());
                System.out.printf("  Sockel %s bei %d %d %d (Statue haengt darunter)%n", so.kind(), xz[0], rp.y(so.block().y()), xz[1]);
            }
            Layout.Vec h = layout.heart;
            int[] hx = rp.world(h.x(), h.z());
            System.out.printf("  Herz %d %d %d%n", hx[0], rp.y(h.y()), hx[1]);
        }
        System.out.printf("Plan %s: Boden %d, Drehung %d, Ecke %d/%d/%d, %s%n", d.id, d.floor, d.rot * 90, d.ox, d.oy, d.oz, d.note);
        System.out.printf("  Platzwahl %.0f ms, Flaeche %d..%d / %d..%d, Ankunft %s, Gang %s%n", (t1 - t0) / 1e6,
                plan.bounds[0], plan.bounds[2], plan.bounds[1], plan.bounds[3],
                java.util.Arrays.toString(d.entry), d.gallery == null ? "-" : java.util.Arrays.toString(d.gallery));

        int x0 = (plan.chunkX0() - 1) << 4, z0 = (plan.chunkZ0() - 1) << 4;
        int x1 = ((plan.chunkX1() + 2) << 4) - 1, z1 = ((plan.chunkZ1() + 2) << 4) - 1;
        Grid a = new Grid(x0, z0, x1, z1, terrain);
        Grid b = new Grid(x0, z0, x1, z1, terrain);
        long t2 = System.nanoTime();
        int placed = buildAll(plan, a, new Random(1));
        long t3 = System.nanoTime();
        buildAll(plan, b, new Random(99));
        int chunks = (plan.chunkX1() - plan.chunkX0() + 1) * (plan.chunkZ1() - plan.chunkZ0() + 1);
        System.out.printf("  Bau: %d Bloecke in %d Chunks, %.1f ms je Chunk%n", placed, chunks, (t3 - t2) / 1e6 / chunks);
        System.out.println("  Schreiben ausserhalb des eigenen Chunks: " + a.foreign);
        System.out.println("  Grundgestein/Schutzzone veraendert: " + a.guardHits);
        int diff = a.shapeDiff(b);
        System.out.println("  Andere Reihenfolge, abweichende Form: " + diff + " Bloecke");
        if (plan.flipped) {                                               // 0.41: Lage der Sockel, Truhen und Glocke pruefen
            Placement rp = plan.realPlacement();
            int bad = 0;
            for (int ly = 0; ly < rp.sizeY(); ly++) if (rp.y(ly) != MirrorCanvas.y(plan.placement.oy() + ly)) bad++;
            System.out.println("  Welt-y aus Placement und Spiegel verschieden: " + bad);
            for (Layout.Socket so : layout.sockets) {
                int[] xz = rp.world(so.block().x(), so.block().z());
                int y = rp.y(so.block().y());
                System.out.printf("  Sockel %s: %s, darunter %s / %s%n", so.kind(), a.type(xz[0], y, xz[1]), a.type(xz[0], y - 1, xz[1]),
                        a.type(xz[0], y - 2, xz[1]));
            }
            for (Layout.Socket so : layout.smalls) {
                int[] xz = rp.world(so.block().x(), so.block().z());
                int y = rp.y(so.block().y());
                System.out.printf("  kleiner Sockel %s: %s, darunter %s / %s%n", so.kind(), a.type(xz[0], y, xz[1]), a.type(xz[0], y - 1, xz[1]),
                        a.type(xz[0], y - 2, xz[1]));
            }
            int chests = 0;
            for (Layout.ChestSpot c : layout.chests) {
                int[] xz = rp.world(c.pos().x(), c.pos().z());
                if (a.type(xz[0], rp.y(c.pos().y()), xz[1]) == Material.CHEST) chests++;
            }
            System.out.println("  Truhen an ihrer Stelle: " + chests + " von " + layout.chests.size());
            if (layout.bell != null) {
                int[] xz = rp.world(layout.bell.x(), layout.bell.z());
                System.out.println("  Glocke: " + a.type(xz[0], rp.y(layout.bell.y()), xz[1]) + " bei y " + rp.y(layout.bell.y()));
            }
            java.util.Map<Material, Integer> odd = new java.util.TreeMap<>();
            for (Material m : a.mat) if (m.name().contains("CANDLE") || m.name().endsWith("_DOOR") || m.name().contains("CARPET")
                    || m == Material.GRAVEL || m == Material.SOUL_TORCH || m == Material.TORCH) odd.merge(m, 1, Integer::sum);
            System.out.println("  kopfueber ungeeignete Bloecke uebrig: " + odd);
        }
        a.write(out, plan);
        if (a.foreign > 0 || a.guardHits > 0 || diff > 0) System.exit(2);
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
            n += NetherBuilder.build(plan, plan.flipped ? new MirrorCanvas(g) : g, c[0], c[1]);
        }
        return n;
    }

    // =====================================================================
    // Kuenstlicher Nether
    // =====================================================================

    /** 3D-Wertrauschen: Hoehlen zwischen y 30 und 110, Lavasee bis y 31, Grundgestein 0–4 und 123–127. */
    static final class Synth implements NetherTerrain {
        final long seed;
        final boolean open;
        boolean rock;
        boolean ceiling;

        Synth(long seed, boolean open) {
            this.seed = seed;
            this.open = open;
        }

        double h(int x, int y, int z) {
            long v = this.seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
            v ^= v >>> 33; v *= 0xFF51AFD7ED558CCDL; v ^= v >>> 33;
            return ((v >>> 11) * 0x1.0p-53) * 2 - 1;
        }

        double vn(double x, double y, double z) {
            int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
            double fx = s(x - xi), fy = s(y - yi), fz = s(z - zi);
            double r = 0;
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++) {
                double w = (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
                r += w * h(xi + dx, yi + dy, zi + dz);
            }
            return r;
        }

        static double s(double t) {
            return t * t * (3 - 2 * t);
        }

        boolean solid(int x, int y, int z) {
            if (y <= 4 || y >= 123) return true;
            if (this.ceiling) {                                           // 0.41: grosse Hoehle, Decke um y 88, Boden/Lavasee tief
                double w = vn(x / 24.0, 0.5, z / 24.0), q = vn(x / 7.0, 1.5, z / 7.0);
                return y <= 28 + (int) (w * 4) || y >= 88 + (int) (w * 6 + q * 2) || vn(x / 9.0, y / 30.0, z / 9.0) > 0.66;
            }
            if (this.open) {                                              // riesige Hoehle: Boden bis 26, Decke ab 112
                double w = vn(x / 20.0, 0.5, z / 20.0);
                return y <= 26 + (int) (w * 4) || y >= 112 + (int) (w * 5) || vn(x / 9.0, y / 30.0, z / 9.0) > 0.62;
            }
            double d = vn(x / 42.0, y / 22.0, z / 42.0) * 0.8 + vn(x / 13.0, y / 9.0, z / 13.0) * 0.3;
            if (y < 34) d += (34 - y) * 0.03;
            if (y > 100) d += (y - 100) * 0.05;
            return d > (this.rock ? -0.55 : 0.05);
        }

        @Override
        public Column column(int x, int z) {
            boolean[] s = new boolean[128], l = new boolean[128];
            for (int y = 0; y < 128; y++) {
                s[y] = solid(x, y, z);
                l[y] = !s[y] && y <= 31;
            }
            return new Column(0, s, l);
        }

        @Override
        public String describe() {
            return "kuenstlich";
        }
    }

    /** Welt als Feld: Material je Block, gesetzte Zustaende. Schreibt nur im aktuellen Chunk (sonst gezaehlt). */
    static final class Grid implements BlockCanvas {
        final int x0, z0, sx, sz;
        final Material[] mat;
        final BlockData[] data;
        int chunkX, chunkZ, foreign, guardHits;

        Grid(int x0, int z0, int x1, int z1, Synth t) {
            this.x0 = x0;
            this.z0 = z0;
            this.sx = x1 - x0 + 1;
            this.sz = z1 - z0 + 1;
            this.mat = new Material[this.sx * 128 * this.sz];
            this.data = new BlockData[this.mat.length];
            Random r = new Random(t.seed);
            for (int x = 0; x < this.sx; x++) {
                for (int z = 0; z < this.sz; z++) {
                    for (int y = 0; y < 128; y++) {
                        boolean bed = y == 0 || y == 127 || y <= 4 && r.nextInt(5) >= y || y >= 123 && r.nextInt(5) >= 127 - y;
                        Material m = bed ? Material.BEDROCK : t.solid(x + x0, y, z + z0) ? (r.nextInt(40) == 0 ? Material.GLOWSTONE : Material.NETHERRACK)
                                : y <= 31 ? Material.LAVA : Material.AIR;
                        this.mat[i(x, y, z)] = m;
                    }
                }
            }
        }

        int i(int lx, int y, int lz) {
            return (lx * 128 + y) * this.sz + lz;
        }

        boolean in(int x, int y, int z) {
            return x >= this.x0 && z >= this.z0 && x < this.x0 + this.sx && z < this.z0 + this.sz && y >= 0 && y < 128;
        }

        @Override
        public Material type(int x, int y, int z) {
            return in(x, y, z) ? this.mat[i(x - this.x0, y, z - this.z0)] : Material.BEDROCK;
        }

        @Override
        public BlockData data(int x, int y, int z) {
            if (!in(x, y, z)) return Material.BEDROCK.createBlockData();
            BlockData d = this.data[i(x - this.x0, y, z - this.z0)];
            return d != null ? d : this.mat[i(x - this.x0, y, z - this.z0)].createBlockData();
        }

        @Override
        public void set(int x, int y, int z, BlockData d) {
            if ((x >> 4) != this.chunkX || (z >> 4) != this.chunkZ) {
                this.foreign++;
                return;
            }
            if (!in(x, y, z)) return;
            int k = i(x - this.x0, y, z - this.z0);
            if (this.mat[k] == Material.BEDROCK || y > Ground.NETHER_TOP || y < Ground.NETHER_BOTTOM) this.guardHits++;
            this.mat[k] = d == null ? Material.AIR : d.getMaterial();
            this.data[k] = d;
        }

        int shapeDiff(Grid o) {
            int n = 0;
            for (int k = 0; k < this.mat.length; k++) if (this.mat[k].isSolid() != o.mat[k].isSolid()) n++;
            return n;
        }

        /** Datei fuer render.py: Kopf, Materialnamen, dann je Block ein Index (short). */
        void write(Path p, WorldgenPlan plan) throws IOException {
            Map<Material, Integer> ids = new LinkedHashMap<>();
            for (Material m : this.mat) ids.putIfAbsent(m, ids.size());
            try (DataOutputStream o = new DataOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(p.toFile())))) {
                o.writeInt(this.x0); o.writeInt(this.z0); o.writeInt(this.sx); o.writeInt(this.sz);
                o.writeInt(plan.realFloor()); o.writeInt(plan.rect[0]); o.writeInt(plan.rect[1]); o.writeInt(plan.rect[2]); o.writeInt(plan.rect[3]);
                o.writeInt(ids.size());
                for (Material m : ids.keySet()) o.writeUTF(m.name().toLowerCase());
                for (Material m : this.mat) o.writeShort(ids.get(m));
            }
        }
    }

    // =====================================================================
    // Vorlage aus der .nbt-Datei
    // =====================================================================

    static StructureTemplate loadTemplate(Path nbt, String name, SiteType type, Layout layout) throws Exception {
        Map<String, Object> root;
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new FileInputStream(nbt.toFile())))) {
            int tag = in.readByte();
            in.readUTF();
            root = (Map<String, Object>) read(in, tag);
        }
        List<Object> size = (List<Object>) root.get("size");
        List<Object> pal = (List<Object>) root.get("palette");
        List<BlockData> states = new ArrayList<>();
        for (Object o : pal) {
            Map<String, Object> e = (Map<String, Object>) o;
            String n = (String) e.get("Name");
            Map<String, Object> props = (Map<String, Object>) e.get("Properties");
            StringBuilder sb = new StringBuilder(n);
            if (props != null && !props.isEmpty()) {
                sb.append('[');
                boolean first = true;
                for (Map.Entry<String, Object> p : props.entrySet()) {
                    if (!first) sb.append(',');
                    sb.append(p.getKey()).append('=').append(p.getValue());
                    first = false;
                }
                sb.append(']');
            }
            BlockData d;
            try {
                d = org.bukkit.Bukkit.createBlockData(sb.toString());
            } catch (IllegalArgumentException ex) {
                d = Material.STONE.createBlockData();
            }
            states.add(d);
        }
        List<BlockState> blocks = new ArrayList<>();
        int voids = 0;
        for (Object o : (List<Object>) root.get("blocks")) {
            Map<String, Object> e = (Map<String, Object>) o;
            List<Object> pos = (List<Object>) e.get("pos");
            BlockData d = states.get((Integer) e.get("state"));
            if (MockBlockData.material(d) == Material.STRUCTURE_VOID) { voids++; continue; }
            int x = (Integer) pos.get(0), y = (Integer) pos.get(1), z = (Integer) pos.get(2);
            blocks.add((BlockState) Proxy.newProxyInstance(NetherHarness.class.getClassLoader(), new Class<?>[] {BlockState.class},
                    (self, m, a) -> switch (m.getName()) {
                        case "getX" -> x;
                        case "getY" -> y;
                        case "getZ" -> z;
                        case "getBlockData" -> d;
                        case "getType" -> d.getMaterial();
                        default -> null;
                    }));
        }
        Palette palette = (Palette) Proxy.newProxyInstance(NetherHarness.class.getClassLoader(), new Class<?>[] {Palette.class},
                (self, m, a) -> m.getName().equals("getBlocks") ? blocks : m.getName().equals("getBlockCount") ? blocks.size() : null);
        BlockVector sz = new BlockVector((Integer) size.get(0), (Integer) size.get(1), (Integer) size.get(2));
        Structure st = (Structure) Proxy.newProxyInstance(NetherHarness.class.getClassLoader(), new Class<?>[] {Structure.class},
                (self, m, a) -> switch (m.getName()) {
                    case "getSize" -> sz;
                    case "getPalettes" -> List.of(palette);
                    case "getPaletteCount" -> 1;
                    default -> null;
                });
        Class<?> ruleClass = Class.forName("de.patrick.forgottenruins.site.StructureTemplate$Rule");
        Method rules = StructureTemplate.class.getDeclaredMethod("rules", SiteType.class);
        rules.setAccessible(true);
        Object ruleArr = rules.invoke(null, type);
        Constructor<StructureTemplate> c = StructureTemplate.class.getDeclaredConstructor(String.class, Structure.class, int.class,
                ruleArr.getClass(), boolean.class);
        c.setAccessible(true);
        int floor = layout.intIn("terrain", "floor_y", 1) - 1;
        System.out.printf("Vorlage %s: %d x %d x %d, %d Zellen (%d Strukturleere), Boden y %d%n", name, sz.getBlockX(), sz.getBlockY(),
                sz.getBlockZ(), blocks.size(), voids, floor);
        return c.newInstance(name, st, floor, ruleArr, type == SiteType.CHURCH || type == SiteType.MONASTERY);
    }

    @SuppressWarnings("unchecked")
    private static Object read(DataInputStream in, int tag) throws IOException {
        switch (tag) {
            case 1: return (int) in.readByte();
            case 2: return (int) in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: { int n = in.readInt(); byte[] b = new byte[n]; in.readFully(b); return b; }
            case 8: return in.readUTF();
            case 9: {
                int t = in.readByte(), n = in.readInt();
                List<Object> l = new ArrayList<>(n);
                for (int i = 0; i < n; i++) l.add(read(in, t));
                return l;
            }
            case 10: {
                Map<String, Object> m = new LinkedHashMap<>();
                while (true) {
                    int t = in.readByte();
                    if (t == 0) return m;
                    String k = in.readUTF();
                    m.put(k, read(in, t));
                }
            }
            case 11: { int n = in.readInt(); int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = in.readInt(); return a; }
            case 12: { int n = in.readInt(); long[] a = new long[n]; for (int i = 0; i < n; i++) a[i] = in.readLong(); return a; }
            default: throw new IOException("NBT-Typ " + tag);
        }
    }
}
