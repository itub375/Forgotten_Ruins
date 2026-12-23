package de.patrick.forgottenruins.site;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Candle;
import org.bukkit.loot.LootTable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Roadmap KO3: bricht die Gaenge des Labyrinths in die Klostervorlage. In der Vorlage stehen alle Waende des Rasters;
 * hier werden die Waende zwischen verbundenen Zellen zu Luft, Statuen-Zellen werden Kreuzungen, in Sackgassen kommen
 * Truhen und etwas Schmuck (Schaedel, Knochen, Spinnweben, erloschene Kerzen).
 * <p>
 * Laeuft als eine Stufe im Bauauftrag (nach dem Setzen der Vorlage), fuer alle Ebenen auf einmal (einige tausend
 * Bloecke). Der Startwert haengt am Ort, jedes Kloster hat also sein eigenes Labyrinth.
 */
final class MazeCarver {

    private final Layout layout;
    private final Placement placement;
    private final long seed;
    private final int chestsPerLevel;
    private final double loops;
    /** Ergebnis: gesetzte Truhen (Bauplan-Koordinaten). */
    final List<SiteData.ChestData> chests = new ArrayList<>();
    int opened;

    MazeCarver(Layout layout, Placement placement, long seed, int chestsPerLevel, double loops) {
        this.layout = layout;
        this.placement = placement;
        this.seed = seed;
        this.chestsPerLevel = chestsPerLevel;
        this.loops = loops;
    }

    long seed() {
        return this.seed;
    }

    /** 0.33 (NE3): Nether-Materialsatz fuer Waende, Gewoelbe und Schmuck (oder null). */
    private NetherPalette palette;

    MazeCarver palette(NetherPalette p) {
        this.palette = p;
        return this;
    }

    /** 0.34: Weltposition einer Bauplan-Zelle. */
    private int[] at(int x, int y, int z) {
        int[] w = this.placement.world(x, z);
        return new int[] {w[0], this.placement.oy() + y, w[1]};
    }

    private int[] at(Layout.Vec v) {
        return at(v.x(), v.y(), v.z());
    }

    /** Block setzen, im Nether umgesetzt (Steinziegel -> Schwarzsteinziegel usw.). */
    private void put(BlockCanvas c, int[] b, Material m) {
        if (this.palette == null) {
            c.setType(b[0], b[1], b[2], m);
            return;
        }
        c.set(b[0], b[1], b[2], this.palette.apply(m.createBlockData()));
    }

    private static Material type(BlockCanvas c, int[] b) {
        return c.type(b[0], b[1], b[2]);
    }

    private static void air(BlockCanvas c, int[] b) {
        c.set(b[0], b[1], b[2], null);
    }

    double loops() {
        return this.loops;
    }

    /** Statuen-Zellen einer Ebene (aus den Sockeln des Bauplans). */
    static List<int[]> plazas(Layout l, int level) {
        Layout.Maze m = l.maze;
        List<int[]> out = new ArrayList<>();
        for (Layout.Socket s : l.sockets) {
            if (m.levelAt(s.block().y() + 1) != level) continue;
            int i = (s.block().x() - m.x0() - 1) / m.pitch(), j = (s.block().z() - m.z0() - 1) / m.pitch();
            if (m.inRoom(level, i, j)) continue;                   // 0.23: Sockel in einer Kammer, die ist schon offen
            out.add(new int[] {i, j});
        }
        return out;
    }

    /**
     * Labyrinth einer Ebene, wie es dieser Ort hat (fuer Bau und /fr site maze). Startwert 0 bei einem festen Labyrinth
     * (mit /place gesetzt oder nie neu gewuerfelt) = das aus der Vorlage.
     */
    static MazeGenerator generate(Layout l, long seed, int level, double loops) {
        Layout.Maze m = l.maze;
        Layout.Opening entry = m.opening(level, "entry");
        int[] start = entry == null ? new int[] {0, 0} : new int[] {entry.i(), entry.j()};
        if (m.isBaked() && seed == 0 && level < m.baked().length) return MazeGenerator.fromBits(m.cells(), m.baked()[level], start);
        return MazeGenerator.generate(m.cells(), seed * 31 + level, start, loops, plazas(l, level)).withRooms(m.roomsOf(level));
    }

    /** Zellen, in denen keine Truhe stehen darf: Ein- und Ausgaenge, Statuen, Kammern. */
    static Set<Integer> reserved(Layout l, int level) {
        Set<Integer> out = new HashSet<>();
        for (Layout.Opening o : l.maze.openings()) if (o.level() == level) out.add(MazeGenerator.key(o.i(), o.j()));
        for (int[] p : plazas(l, level)) out.add(MazeGenerator.key(p[0], p[1]));
        for (int[] r : l.maze.roomsOf(level)) {
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) out.add(MazeGenerator.key(r[0] + a, r[1] + b));
        }
        return out;
    }

    private int nextLevel;

    /**
     * Eine Ebene je Aufruf setzen. True = fertig (der Aufrufer wiederholt, bis alle Ebenen stehen).
     * <p>
     * Festes Labyrinth (0.22.4): Die Vorlage hat schon ein begehbares Labyrinth. Fuer ein eigenes Labyrinth je Ort wird
     * jede Ebene innen neu aufgebaut: Waende zu oder offen, Gewoelbe, Truhen, Schmuck. Rand, Ein- und Ausgaenge und die
     * Kammern bleiben, wie sie sind.
     */
    boolean carve(World w) {
        return carve(new BlockCanvas.InWorld(w));
    }

    /** 0.34: wie oben, auf beliebiger Flaeche (im Nether vorab auf der Vorschau, siehe {@link PlanOverlay}). */
    boolean carve(BlockCanvas w) {
        Layout.Maze m = this.layout.maze;
        if (m == null || this.nextLevel >= m.floors().length) return true;
        int level = this.nextLevel++;
        Random r = new Random(this.seed ^ 0x9E3779B97F4A7C15L ^ (level * 7919L));
        int floor = m.floors()[level];
        MazeGenerator g = generate(this.layout, this.seed, level, this.loops);
        if (m.isBaked()) {
            rebuild(w, m, level, floor, g, r);
        } else {
            for (int i = 0; i < m.cells(); i++) {
                for (int j = 0; j < m.cells(); j++) {
                    if (i < m.cells() - 1 && g.east[i][j]) openWall(w, m, floor, m.x0() + m.pitch() * (i + 1), m.cellZ(j), true);
                    if (j < m.cells() - 1 && g.south[i][j]) openWall(w, m, floor, m.cellX(i), m.z0() + m.pitch() * (j + 1), false);
                }
            }
        }
        Set<Integer> skip = reserved(this.layout, level);
        List<MazeGenerator.DeadEnd> spots = g.chestSpots(skip, this.chestsPerLevel, this.seed + level);
        Set<Integer> used = new HashSet<>(skip);
        for (MazeGenerator.DeadEnd d : spots) {
            placeChest(w, m, floor, d);
            used.add(MazeGenerator.key(d.i(), d.j()));
        }
        for (MazeGenerator.DeadEnd d : g.deadEnds(used)) decorate(w, m, floor, d, r);   // die uebrigen Sackgassen
        for (int k = 0; k < m.cells() * 2; k++) cobweb(w, m, floor, r.nextInt(m.cells()), r.nextInt(m.cells()), r);
        if (m.isBaked()) {                                                                // Seelenlaternen
            for (int i = 0; i < m.cells(); i++) {
                for (int j = 0; j < m.cells(); j++) {
                    if (m.inRoom(level, i, j) || r.nextDouble() >= 0.09) continue;
                    int[] b = at(m.cellX(i) + 1, floor + m.height(), m.cellZ(j) + 1);
                    if (!type(w, b).isAir() && type(w, b) != Material.COBWEB) continue;
                    org.bukkit.block.data.BlockData lan = Material.SOUL_LANTERN.createBlockData();
                    if (lan instanceof org.bukkit.block.data.type.Lantern l) l.setHanging(true);
                    w.set(b[0], b[1], b[2], lan);
                }
            }
        }
        return this.nextLevel >= m.floors().length;
    }

    // ------------------------------------------------------------------ festes Labyrinth neu aufbauen

    /** Ist (x, z) auf dieser Ebene Gang (Luft) – nach dem neuen Labyrinth? Rand nur an Ein- und Ausgaengen. */
    private static boolean space(Layout.Maze m, int level, MazeGenerator g, int x, int z) {
        int rx = x - m.x0(), rz = z - m.z0(), span = m.pitch() * m.cells();
        if (rx < 0 || rz < 0 || rx > span || rz > span) return false;
        if (rx == 0 || rz == 0 || rx == span || rz == span) return opening(m, level, x, z);
        int ix = rx % m.pitch(), iz = rz % m.pitch(), i = rx / m.pitch(), j = rz / m.pitch();
        if (ix != 0 && iz != 0) return true;
        if (ix == 0 && iz != 0) return g.east[i - 1][j];
        if (iz == 0 && ix != 0) return g.south[i][j - 1];
        for (int[] room : m.roomsOf(level)) if (room[0] == i - 1 && room[1] == j - 1) return true;   // Kammermitte
        return false;
    }

    private static boolean opening(Layout.Maze m, int level, int x, int z) {
        int span = m.pitch() * m.cells();
        for (Layout.Opening o : m.openings()) {
            if (o.level() != level) continue;
            int cx = m.cellX(o.i()), cz = m.cellZ(o.j()), w = m.pitch() - 1;
            boolean ok = switch (o.side()) {
                case "north" -> z == m.z0() && x >= cx && x < cx + w;
                case "south" -> z == m.z0() + span && x >= cx && x < cx + w;
                case "west" -> x == m.x0() && z >= cz && z < cz + w;
                default -> x == m.x0() + span && z >= cz && z < cz + w;
            };
            if (ok) return true;
        }
        return false;
    }

    /** Gehoert (x, z) ganz zu einer Kammer (Inneres, Innenwand oder Mitte)? Dann bleibt es unberuehrt. */
    private static boolean roomPart(Layout.Maze m, int level, int x, int z) {
        for (int[] room : m.roomsOf(level)) {
            int x0 = m.cellX(room[0]), z0 = m.cellZ(room[1]), size = 2 * m.pitch() - 1;
            if (x >= x0 && x < x0 + size && z >= z0 && z < z0 + size) return true;
        }
        return false;
    }

    private void rebuild(BlockCanvas w, Layout.Maze m, int level, int floor, MazeGenerator g, Random r) {
        int span = m.pitch() * m.cells(), top = floor + m.height();
        for (int x = m.x0() + 1; x < m.x0() + span; x++) {
            for (int z = m.z0() + 1; z < m.z0() + span; z++) {
                if (roomPart(m, level, x, z)) continue;
                int ix = (x - m.x0()) % m.pitch(), iz = (z - m.z0()) % m.pitch();
                if (ix == 0 && iz == 0) continue;                          // Pfeiler bleiben
                boolean air = space(m, level, g, x, z);
                for (int y = floor + 1; y < top; y++) {
                    int[] b = at(x, y, z);
                    if (air) {
                        if (!type(w, b).isAir()) { air(w, b); this.opened++; }
                    } else {
                        put(w, b, wall(level, r));
                    }
                }
                int[] t = at(x, top, z);
                if (!air) {
                    put(w, t, wall(level, r));
                    continue;
                }
                int[] wallDir = null;
                int walls = 0;
                for (int d = 0; d < 4; d++) {
                    if (!space(m, level, g, x + MazeGenerator.DX[d], z + MazeGenerator.DZ[d])) {
                        walls++;
                        if (wallDir == null) wallDir = new int[] {MazeGenerator.DX[d], MazeGenerator.DZ[d]};
                    }
                }
                if (walls == 1 || (walls == 2 && !opposite(m, level, g, x, z))) {    // Gewoelbe: umgedrehte Stufe zur Wand
                    put(w, t, vault(level, r));
                    if (w.data(t[0], t[1], t[2]).clone() instanceof org.bukkit.block.data.type.Stairs st) {
                        int[] f = this.placement.direction(wallDir[0], wallDir[1]);
                        st.setFacing(face(f[0], f[1]));
                        st.setHalf(org.bukkit.block.data.Bisected.Half.TOP);
                        w.set(t[0], t[1], t[2], st);
                    }
                } else {
                    air(w, t);
                }
            }
        }
    }

    /** Zwei Waende genau gegenueber (1 breiter Durchgang)? Dann kein Gewoelbe. */
    private static boolean opposite(Layout.Maze m, int level, MazeGenerator g, int x, int z) {
        return (!space(m, level, g, x + 1, z) && !space(m, level, g, x - 1, z))
                || (!space(m, level, g, x, z + 1) && !space(m, level, g, x, z - 1));
    }

    private static Material wall(int level, Random r) {
        double x = r.nextDouble();
        if (level == 0) {
            return x < .38 ? Material.STONE_BRICKS : x < .58 ? Material.MOSSY_STONE_BRICKS : x < .74 ? Material.CRACKED_STONE_BRICKS
                    : x < .84 ? Material.TUFF_BRICKS : x < .91 ? Material.COBBLESTONE : x < .96 ? Material.ANDESITE : Material.CHISELED_STONE_BRICKS;
        }
        return x < .34 ? Material.DEEPSLATE_BRICKS : x < .54 ? Material.CRACKED_DEEPSLATE_BRICKS : x < .72 ? Material.TUFF_BRICKS
                : x < .86 ? Material.COBBLED_DEEPSLATE : x < .92 ? Material.POLISHED_TUFF : Material.DEEPSLATE_TILES;
    }

    private static Material vault(int level, Random r) {
        if (level == 0) return r.nextDouble() < .7 ? Material.STONE_BRICK_STAIRS : Material.MOSSY_STONE_BRICK_STAIRS;
        return r.nextDouble() < .6 ? Material.DEEPSLATE_BRICK_STAIRS : Material.TUFF_BRICK_STAIRS;
    }

    /** Wandstueck zwischen zwei Zellen (pitch - 1 breit, ganze Ganghoehe). {@code alongZ}: Wand quer zur x-Achse. */
    private void openWall(BlockCanvas w, Layout.Maze m, int floor, int x, int z, boolean alongZ) {
        for (int k = 0; k < m.pitch() - 1; k++) {
            for (int y = floor + 1; y <= floor + m.height(); y++) {
                int[] b = at(alongZ ? x : x + k, y, alongZ ? z + k : z);
                if (!type(w, b).isAir()) {
                    air(w, b);
                    this.opened++;
                }
            }
        }
    }

    /** Truhe an die Rueckwand der Sackgasse, Blick zum Ausgang. */
    private void placeChest(BlockCanvas w, Layout.Maze m, int floor, MazeGenerator.DeadEnd d) {
        int[] spot = backBlock(m, d);
        int[] b = at(spot[0], floor + 1, spot[1]);
        org.bukkit.block.data.BlockData chestData = Material.CHEST.createBlockData();
        int[] f = this.placement.direction(MazeGenerator.DX[d.dir()], MazeGenerator.DZ[d.dir()]);
        if (chestData instanceof Directional dir) dir.setFacing(face(f[0], f[1]));
        w.set(b[0], b[1], b[2], chestData);
        if (this.layout.maze.loot() != null) w.loot(b[0], b[1], b[2], this.layout.maze.loot(), this.seed * 7 + spot[0] * 31L + spot[1]);
        int[] above = at(spot[0], floor + 2, spot[1]);
        if (type(w, above).isAir()) {
            org.bukkit.block.data.BlockData cd = Material.CANDLE.createBlockData();
            if (cd instanceof Candle c) {
                c.setCandles(2);
                c.setLit(false);
            }
            w.set(above[0], above[1], above[2], cd);
        }
        SiteData.ChestData c = new SiteData.ChestData();
        c.x = spot[0];
        c.y = floor + 1;
        c.z = spot[1];
        c.fx = MazeGenerator.DX[d.dir()];
        c.fz = MazeGenerator.DZ[d.dir()];
        c.loot = this.layout.maze.loot();
        this.chests.add(c);
    }

    /** Block an der Rueckwand einer Sackgasse (Bauplan x, z), gegenueber dem Ausgang, in der Mitte der Wand. */
    private static int[] backBlock(Layout.Maze m, MazeGenerator.DeadEnd d) {
        int x0 = m.cellX(d.i()), z0 = m.cellZ(d.j()), last = m.pitch() - 2, mid = last / 2;
        return switch (d.dir()) {
            case 0 -> new int[] {x0, z0 + mid};           // Ausgang Osten: Truhe im Westen
            case 1 -> new int[] {x0 + mid, z0};           // Ausgang Sueden: Truhe im Norden
            case 2 -> new int[] {x0 + last, z0 + mid};    // Ausgang Westen: Truhe im Osten
            default -> new int[] {x0 + mid, z0 + last};   // Ausgang Norden: Truhe im Sueden
        };
    }

    /** Uebrige Sackgassen: ab und zu Schaedel, Knochen oder erloschene Kerzen an der Rueckwand. */
    private void decorate(BlockCanvas w, Layout.Maze m, int floor, MazeGenerator.DeadEnd d, Random r) {
        if (r.nextDouble() < 0.35) return;
        int[] spot = backBlock(m, d);
        int[] b = at(spot[0], floor + 1, spot[1]);
        if (!type(w, b).isAir()) return;
        double x = r.nextDouble();
        if (x < 0.35) {
            put(w, b, Material.SKELETON_SKULL);                           // 0.33: im Nether manchmal Witherskelett
        } else if (x < 0.6) {
            w.setType(b[0], b[1], b[2], Material.BONE_BLOCK);
        } else {
            org.bukkit.block.data.BlockData cd = Material.CANDLE.createBlockData();
            if (cd instanceof Candle c) {
                c.setCandles(1 + r.nextInt(3));
                c.setLit(false);
            } else if (cd instanceof Lightable l) {
                l.setLit(false);
            }
            w.set(b[0], b[1], b[2], cd);
        }
    }

    /** Spinnweben unter der Decke einer Zelle. */
    private void cobweb(BlockCanvas w, Layout.Maze m, int floor, int i, int j, Random r) {
        int[] b = at(m.cellX(i) + r.nextInt(m.pitch() - 1), floor + m.height(), m.cellZ(j) + r.nextInt(m.pitch() - 1));
        if (type(w, b).isAir()) w.setType(b[0], b[1], b[2], Material.COBWEB);
    }

    private static BlockFace face(int dx, int dz) {
        if (dx > 0) return BlockFace.EAST;
        if (dx < 0) return BlockFace.WEST;
        if (dz > 0) return BlockFace.SOUTH;
        return BlockFace.NORTH;
    }
}
