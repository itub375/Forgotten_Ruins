package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Roadmap S4: keine halben Baeume, kein schwebendes Laub.
 * <ol>
 *   <li>Baeume aus der Liste (zerschnitten, auf abgetragenem Boden, im Kern geraeumt) werden ganz entfernt.</li>
 *   <li>Im ganzen Bereich: Baeume ohne Halt (kein Stamm steht mehr auf festem Boden) werden ganz entfernt.</li>
 *   <li>0.24.1: Baeume (auch Riesenpilze), deren Krone die Vorlage oder die Gelaendeformung angeschnitten hat,
 *       werden ganz entfernt. Erkannt an geraeumtem wildem Laub in Reichweite der Krone.</li>
 *   <li>Laub, das danach keinen Stamm mehr in Reichweite hat (wie in Minecraft: 6 Bloecke durch Laub), verschwindet,
 *       mit Lianen und haengendem Moos darunter und Schnee darauf.</li>
 * </ol>
 * Holz und Laub der Vorlage selbst ({@code templateWood}) gehoeren zum Bau und werden nie angefasst.
 */
final class TreeCleaner {

    private static final int COLUMNS_PER_TICK = 96;
    private static final int LEAVES_PER_TICK = 400;
    private static final int MAX_TREE = 3000;

    private final List<Block> seeds;
    /** 0.24.1: geraeumtes wildes Laub je Saeule (x, z): tiefster und hoechster Block. */
    private final java.util.Map<Long, int[]> cut = new java.util.HashMap<>();
    private final List<Block> clearedLeaves;
    /** So weit (waagrecht) reicht eine Krone um ihr Holz. */
    private static final int CROWN = 5;
    private final Set<Long> templateWood;
    private final int x0, z0, x1, z1, yMin, yMax;
    private final Set<Long> visited = new HashSet<>();
    /** Weltpositionen entfernter Staemme: von hier aus wird das Laub geprueft. */
    private final List<Block> removedLogs = new ArrayList<>();
    private List<Block> leafCandidates;
    private int phase, cursor;
    private int trees, leaves;

    TreeCleaner(List<Block> seeds, Set<Long> templateWood, int[] area, int yMin, int yMax) {
        this(seeds, List.of(), templateWood, area, yMin, yMax);
    }

    TreeCleaner(List<Block> seeds, List<Block> clearedLeaves, Set<Long> templateWood, int[] area, int yMin, int yMax) {
        this.seeds = seeds;
        this.clearedLeaves = clearedLeaves;
        this.templateWood = templateWood;
        this.x0 = area[0];
        this.z0 = area[1];
        this.x1 = area[2];
        this.z1 = area[3];
        this.yMin = yMin;
        this.yMax = yMax;
    }

    int trees() {
        return this.trees;
    }

    int leaves() {
        return this.leaves;
    }

    /** True = fertig. */
    boolean step(World w) {
        switch (this.phase) {
            case 0 -> {                                                    // 1. Baeume aus der Liste
                for (Block s : this.seeds) {
                    if (wood(s)) {
                        removeTree(w, s);
                    } else {
                        this.removedLogs.add(s);                           // schon geraeumt: Reste des Baums suchen
                        for (Block n : neighbours26(w, s)) if (wood(n)) removeTree(w, n);
                    }
                }
                for (Block c : this.clearedLeaves) {                       // 0.24.1: angeschnittene Kronen
                    long k = ((long) c.getX() << 32) ^ (c.getZ() & 0xFFFFFFFFL);
                    int[] r = this.cut.computeIfAbsent(k, kk -> new int[] {Integer.MAX_VALUE, Integer.MIN_VALUE});
                    r[0] = Math.min(r[0], c.getY());
                    r[1] = Math.max(r[1], c.getY());
                    this.removedLogs.add(c);                               // Laubreste von hier aus suchen
                    this.gone.add(c);                                      // 0.98: Lianen daran pruefen
                }
                this.phase = 1;
            }
            case 1 -> {                                                    // 2. schwebende Baeume
                int width = this.x1 - this.x0 + 1;
                int total = width * (this.z1 - this.z0 + 1);
                int end = Math.min(total, this.cursor + COLUMNS_PER_TICK);
                for (; this.cursor < end; this.cursor++) {
                    int x = this.x0 + this.cursor % width, z = this.z0 + this.cursor / width;
                    if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                    for (int y = this.yMin; y <= this.yMax; y++) {
                        Block b = w.getBlockAt(x, y, z);
                        if (!wood(b) || this.visited.contains(TreeCleaner.key(b))) continue;
                        List<Block> tree = collect(w, b);
                        if (!supported(w, tree) || damaged(tree)) remove(tree);
                    }
                }
                if (this.cursor >= total) {
                    this.phase = 2;
                    this.cursor = 0;
                }
            }
            case 2 -> {                                                    // 3. Laub ohne Stamm
                if (this.leafCandidates == null) this.leafCandidates = leafCandidates(w);
                int end = Math.min(this.leafCandidates.size(), this.cursor + LEAVES_PER_TICK);
                for (; this.cursor < end; this.cursor++) {
                    Block b = this.leafCandidates.get(this.cursor);
                    if (!Ground.isLeaves(b.getType()) || !Ground.isWildLeaves(b) || isTemplate(b)) continue;
                    if (reachesLog(w, b)) continue;
                    removeLeaf(w, b);
                }
                if (this.cursor >= this.leafCandidates.size()) this.phase = 3;
            }
            case 3 -> {                                                    // 0.98: Lianen ohne Halt
                dropHanging(w);
                this.phase = 4;
            }
            default -> {
                return true;
            }
        }
        return this.phase >= 4;
    }

    /** 0.98: Stellen, an denen Holz oder Laub entfernt wurde (dort koennen Lianen ihren Halt verloren haben). */
    private final List<Block> gone = new ArrayList<>();
    private int hanging;

    int hanging() {
        return this.hanging;
    }

    /**
     * 0.98: Lianen, haengende Wurzeln und haengendes Moos neben und unter entfernten Baeumen, die keinen Halt mehr
     * haben, fallen weg (vorher blieben Lianen, die seitlich am Laub hingen, frei in der Luft stehen).
     */
    private void dropHanging(World w) {
        ArrayDeque<Block> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        for (Block b : this.gone) {
            for (Block n : neighbours6(b)) if (isHanging(n.getType()) && seen.add(key(n))) queue.add(n);
        }
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 20000) {
            Block b = queue.poll();
            if (!isHanging(b.getType()) || held(b)) continue;
            b.setType(Material.AIR, false);
            this.hanging++;
            for (Block n : neighbours6(b)) if (isHanging(n.getType()) && seen.add(key(n))) queue.add(n);
        }
    }

    private static boolean isHanging(Material m) {
        return m == Material.VINE || m == Material.HANGING_ROOTS || m == Material.PALE_HANGING_MOSS
                || m == Material.CAVE_VINES || m == Material.CAVE_VINES_PLANT || m == Material.WEEPING_VINES
                || m == Material.WEEPING_VINES_PLANT || m == Material.GLOW_LICHEN;
    }

    /** Haelt sich der Block noch? Lianen: an einer belegten Seite ein fester Block oder eine Liane darueber. */
    private static boolean held(Block b) {
        Block above = b.getRelative(0, 1, 0);
        if (b.getBlockData() instanceof org.bukkit.block.data.MultipleFacing mf) {
            for (org.bukkit.block.BlockFace f : mf.getFaces()) {
                Block n = b.getRelative(f);
                if (n.getType().isSolid() || Ground.isLeaves(n.getType())) return true;
            }
            return b.getType() == Material.VINE && above.getType() == Material.VINE;
        }
        Material a = above.getType();
        return a.isSolid() || Ground.isLeaves(a) || a == b.getType()
                || (b.getType() == Material.CAVE_VINES && a == Material.CAVE_VINES_PLANT)
                || (b.getType() == Material.WEEPING_VINES && a == Material.WEEPING_VINES_PLANT);
    }

    private boolean isTemplate(Block b) {
        return this.templateWood.contains(TreeCleaner.key(b));
    }

    /**
     * Baeume an Statuen und Altaeren (0.12.0-f): Steht Holz oder Laub eines Baums im Kasten um einen Punkt
     * (waagrecht {@code r}, von 1 unter bis {@code up} ueber dem Punkt), wird der ganze Baum entfernt.
     * Laeuft sofort durch (kleine Flaeche).
     */
    static int clearAround(World w, List<Block> points, int r, int up, Set<Long> templateWood) {
        if (points.isEmpty()) return 0;
        List<Block> seeds = new ArrayList<>();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        int y0 = Integer.MAX_VALUE, y1 = Integer.MIN_VALUE;
        for (Block p : points) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (!w.isChunkLoaded((p.getX() + dx) >> 4, (p.getZ() + dz) >> 4)) continue;
                    for (int dy = -1; dy <= up; dy++) {
                        Block b = p.getRelative(dx, dy, dz);
                        if (templateWood.contains(TreeCleaner.key(b))) continue;
                        Material m = b.getType();
                        if (Ground.isLog(m)) seeds.add(b);
                        else if (Ground.isLeaves(m) && Ground.isWildLeaves(b)) {
                            Block log = logOf(b);
                            if (log != null && !templateWood.contains(TreeCleaner.key(log))) seeds.add(log);
                        }
                    }
                }
            }
            x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX());
            z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
            y0 = Math.min(y0, p.getY()); y1 = Math.max(y1, p.getY());
        }
        if (seeds.isEmpty()) return 0;
        TreeCleaner c = new TreeCleaner(seeds, templateWood, new int[] {x0 - r - 2, z0 - r - 2, x1 + r + 2, z1 + r + 2},
                y0 - 4, y1 + up + 24);
        for (int guard = 0; guard < 10000 && !c.step(w); guard++) { }
        return c.trees();
    }

    /** Naechster Stamm zu einem Laubblock (durch Laub, hoechstens 6 Schritte), sonst null. */
    private static Block logOf(Block start) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depth = new ArrayDeque<>();
        queue.add(start);
        depth.add(0);
        seen.add(TreeCleaner.key(start));
        while (!queue.isEmpty()) {
            Block b = queue.poll();
            int d = depth.poll();
            for (Block n : neighbours6(b)) {
                Material m = n.getType();
                if (Ground.isLog(m)) return n;
                if (d + 1 >= 7 || !Ground.isLeaves(m) || !seen.add(TreeCleaner.key(n))) continue;
                queue.add(n);
                depth.add(d + 1);
            }
        }
        return null;
    }

    /** Gewachsenes Holz (kein Holz der Vorlage), 0.24.1 auch Riesenpilze. */
    private boolean wood(Block b) {
        Material m = b.getType();
        return (Ground.isLog(m) || Ground.isHugeMushroom(m)) && !isTemplate(b);
    }

    private void removeTree(World w, Block start) {
        if (this.visited.contains(TreeCleaner.key(start))) return;
        remove(collect(w, start));
    }

    /** Zusammenhaengendes Holz (auch schraeg verbunden), hoechstens MAX_TREE Bloecke. */
    private List<Block> collect(World w, Block start) {
        List<Block> out = new ArrayList<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        this.visited.add(TreeCleaner.key(start));
        while (!queue.isEmpty() && out.size() < MAX_TREE) {
            Block b = queue.poll();
            out.add(b);
            for (Block n : neighbours26(w, b)) {
                if (!wood(n) || !this.visited.add(TreeCleaner.key(n))) continue;
                queue.add(n);
            }
        }
        return out;
    }

    /** 0.24.1: Wurde in Reichweite der Krone dieses Baums wildes Laub geraeumt? Dann ist er angeschnitten. */
    private boolean damaged(List<Block> tree) {
        if (this.cut.isEmpty() || tree.isEmpty()) return false;
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        for (Block b : tree) {
            x0 = Math.min(x0, b.getX()); x1 = Math.max(x1, b.getX());
            z0 = Math.min(z0, b.getZ()); z1 = Math.max(z1, b.getZ());
            y0 = Math.min(y0, b.getY()); y1 = Math.max(y1, b.getY());
        }
        for (int x = x0 - CROWN; x <= x1 + CROWN; x++) {
            for (int z = z0 - CROWN; z <= z1 + CROWN; z++) {
                int[] r = this.cut.get(((long) x << 32) ^ (z & 0xFFFFFFFFL));
                if (r != null && r[0] <= y1 + 5 && r[1] >= y0 - 1) return true;
            }
        }
        return false;
    }

    /** Steht irgendein Stammblock auf festem Boden (nicht Holz, nicht Laub, nicht Luft)? */
    private static boolean supported(World w, List<Block> tree) {
        for (Block b : tree) {
            Block below = b.getRelative(0, -1, 0);
            Material m = below.getType();
            if (Ground.isLog(m) || Ground.isHugeMushroom(m)) continue;
            if (Ground.isFirm(below) && !Ground.isPlant(below)) return true;
        }
        return false;
    }

    private void remove(List<Block> tree) {
        if (tree.isEmpty()) return;
        tree.sort((a, b) -> b.getY() - a.getY());                          // von oben nach unten
        for (Block b : tree) {
            // Stammstueck im Boden (zugeschuettet): Erde statt Loch
            Material above = b.getRelative(0, 1, 0).getType();
            b.setType(Ground.isSoil(above) && above != Material.SNOW_BLOCK ? Material.DIRT : Material.AIR, false);
            this.removedLogs.add(b);
            this.gone.add(b);
            for (Block n : neighbours6(b)) {                               // Bienennest, Kakao, Lianen am Stamm
                Material m = n.getType();
                if (m == Material.BEE_NEST || m == Material.COCOA || m == Material.VINE) n.setType(Material.AIR, false);
            }
        }
        this.trees++;
    }

    /** Laub bis 7 Bloecke (durch Laub) um entfernte Staemme. */
    private List<Block> leafCandidates(World w) {
        List<Block> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depth = new ArrayDeque<>();
        for (Block b : this.removedLogs) {
            for (Block n : neighbours6(b)) {
                if (Ground.isLeaves(n.getType()) && seen.add(TreeCleaner.key(n))) {
                    queue.add(n);
                    depth.add(1);
                }
            }
        }
        while (!queue.isEmpty()) {
            Block b = queue.poll();
            int d = depth.poll();
            if (!w.isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) continue;
            out.add(b);
            if (d >= 7) continue;
            for (Block n : neighbours6(b)) {
                if (Ground.isLeaves(n.getType()) && seen.add(TreeCleaner.key(n))) {
                    queue.add(n);
                    depth.add(d + 1);
                }
            }
        }
        return out;
    }

    /** Wie die Laubreichweite in Minecraft: innerhalb von 6 Schritten durch Laub ein Stamm? */
    private static boolean reachesLog(World w, Block start) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depth = new ArrayDeque<>();
        queue.add(start);
        depth.add(0);
        seen.add(TreeCleaner.key(start));
        while (!queue.isEmpty()) {
            Block b = queue.poll();
            int d = depth.poll();
            for (Block n : neighbours6(b)) {
                Material m = n.getType();
                if (Ground.isLog(m)) return true;
                if (d + 1 >= 6 || !Ground.isLeaves(m) || !seen.add(TreeCleaner.key(n))) continue;
                queue.add(n);
                depth.add(d + 1);
            }
        }
        return false;
    }

    private void removeLeaf(World w, Block b) {
        b.setType(Material.AIR, false);
        this.leaves++;
        this.gone.add(b);
        Block above = b.getRelative(0, 1, 0);
        if (above.getType() == Material.SNOW) above.setType(Material.AIR, false);
        for (Block below = b.getRelative(0, -1, 0); ; below = below.getRelative(0, -1, 0)) {
            Material m = below.getType();
            if (m != Material.VINE && m != Material.PALE_HANGING_MOSS && m != Material.CAVE_VINES
                    && m != Material.CAVE_VINES_PLANT && m != Material.WEEPING_VINES && m != Material.WEEPING_VINES_PLANT) break;
            below.setType(Material.AIR, false);
        }
    }

    /** Nachbarn in geladenen Chunks (ein Blick in einen fehlenden Chunk wuerde ihn im Hauptthread laden). */
    private static List<Block> neighbours6(Block b) {
        List<Block> out = new ArrayList<>(6);
        World w = b.getWorld();
        for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
            int x = b.getX() + d[0], z = b.getZ() + d[2];
            if (w.isChunkLoaded(x >> 4, z >> 4)) out.add(b.getRelative(d[0], d[1], d[2]));
        }
        return out;
    }

    private static List<Block> neighbours26(World w, Block b) {
        List<Block> out = new ArrayList<>(26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    int x = b.getX() + dx, z = b.getZ() + dz;
                    if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                    out.add(b.getRelative(dx, dy, dz));
                }
            }
        }
        return out;
    }

    // 0.36: aus TemplatePlacer (alter Planer) hierher

    /** Holz und Laub einer stehenden Vorlage (diese Bloecke gehoeren zum Ort, kein Baum), ohne etwas zu setzen. */
    static Set<Long> woodOf(World w, StructureTemplate t, Placement p) {
        Set<Long> out = new java.util.HashSet<>();
        for (StructureTemplate.Cell c : t.cells) {
            if (c.data() == null) continue;
            org.bukkit.Material m = c.data().getMaterial();
            if (Ground.isLog(m) || Ground.isLeaves(m)) out.add(key(p.block(w, new Layout.Vec(c.x(), c.y(), c.z()))));
        }
        return out;
    }

    static long key(Block b) {
        return key(b.getX(), b.getY(), b.getZ());
    }

    /** Block als Zahl (x, z je 26 Bit, y 12 Bit). */
    static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) | (((long) z & 0x3FFFFFFL) << 26) | (((long) y & 0xFFFL) << 52);
    }
}
