package de.patrick.forgottenruins.site;

import de.patrick.forgottenruins.statue.StatueKind;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Slab;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Nachtraeglicher Schmuck an Orten, auch an schon gebauten:
 * <ul>
 *   <li><b>S5 – Seiteneingang:</b> Durchbruch in der Westwand der Kirche und Luecke in der Friedhofshecke, dazwischen
 *       ein Pfad. So kommt man direkt vom Friedhof in die Kirche.</li>
 *   <li><b>S6 – Statuenplaetze als kleine Altaere:</b> Stufen rund um den Sockel, ein Aufsatz dahinter, ein Laeufer
 *       davor, beim Friedhof dazu Bodenmuster und Eckpfosten mit Kerzen. Engel hell (Kalzit, weisse Kerzen und
 *       Teppich), Teufel dunkel (Schwarzstein, Witherskelettschaedel, roter Teppich).</li>
 * </ul>
 * Gesetzt wird nur in Luft oder Pflanzen (beim Bodenmuster nur auf Stein): Sockel, Countdown-Kerzen, Truhen und alles,
 * was Spieler gebaut haben, bleiben unberuehrt.
 */
final class SiteDecor {

    private SiteDecor() {}

    /** Bloecke, die ein Durchbruch nie entfernt. */
    private static final Set<Material> KEEP = Set.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL,
            Material.REINFORCED_DEEPSLATE, Material.BEDROCK, Material.CHISELED_POLISHED_BLACKSTONE, Material.CHISELED_TUFF,
            Material.CHISELED_DEEPSLATE, Material.SPAWNER);

    // =====================================================================
    // S5: Seiteneingang vom Friedhof in die Kirche
    // =====================================================================

    /** Westwand der Kirche (Bauplan x), Tuer bei z = DOOR_Z - 1 .. DOOR_Z + 1, Friedhofshecke bei x = -2. */
    static final int WALL_X = 5, HEDGE_X = -2, DOOR_Z = 19;

    /**
     * Durchbruch und Pfad. Bauplan-Koordinaten der Kirche, der Friedhof liegt westlich (x &lt; 0) auf derselben Hoehe.
     * @return Anzahl veraenderter Bloecke
     */
    static int sideEntrance(Site church) {
        World w = church.world();
        Layout l = church.layout();
        int floor = l.intIn("terrain", "floor_y", 1) - 1;                 // Bodenblock (Bauplan y)
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = 0;
        for (int x = HEDGE_X - 1; x <= WALL_X; x++) {
            for (int z = DOOR_Z - 1; z <= DOOR_Z + 1; z++) {
                boolean edge = z != DOOR_Z;
                for (int y = floor + 1; y <= floor + 3; y++) {
                    if (y == floor + 3 && edge && x == WALL_X) continue;    // Bogen: obere Ecken bleiben
                    if (x == HEDGE_X - 1 && y > floor + 2) continue;         // im Friedhof nur Pflanzen weg
                    Block b = church.placement.block(w, new Layout.Vec(x, y, z));
                    Material m = b.getType();
                    if (m.isAir() || KEEP.contains(m)) continue;
                    if (x == HEDGE_X - 1 && !Ground.isPlant(b)) continue;
                    b.setType(Material.AIR, false);
                    n++;
                }
                if (x == HEDGE_X - 1) continue;
                Block ground = church.placement.block(w, new Layout.Vec(x, floor, z));
                if (KEEP.contains(ground.getType())) continue;
                Material path = switch (r.nextInt(6)) {
                    case 0 -> Material.GRAVEL;
                    case 1, 2 -> Material.COARSE_DIRT;
                    case 3 -> Material.MOSSY_COBBLESTONE;
                    default -> x >= WALL_X - 1 ? Material.COBBLESTONE : Material.DIRT_PATH;
                };
                ground.setType(path, false);
                Block under = ground.getRelative(0, -1, 0);                 // Luecke zwischen Friedhof und Kirche
                if (!under.getType().isSolid()) under.setType(Material.DIRT, false);
                n++;
            }
        }
        // ein paar herausgebrochene Steine neben dem Durchbruch
        place(church, new Layout.Vec(WALL_X - 1, floor + 1, DOOR_Z - 2), Material.MOSSY_COBBLESTONE.createBlockData());
        place(church, new Layout.Vec(WALL_X - 1, floor + 1, DOOR_Z + 2), slab(Material.COBBLESTONE_SLAB));
        place(church, new Layout.Vec(WALL_X - 2, floor + 1, DOOR_Z + 2), slab(Material.MOSSY_COBBLESTONE_SLAB));
        return n;
    }

    // =====================================================================
    // S6: Statuenplaetze als kleine Altaere
    // =====================================================================

    /** Alle Sockel des Ortes schmuecken (Kirche: Engel und Teufel; Friedhof: die eine Statue). */
    static int altars(Site site) {
        // 0.12.0-f: nur noch am Friedhof. Die Kirche bleibt ohne (S6 meinte die Sockel an den Dimensionstoren).
        if (site.type != SiteType.GRAVEYARD) return 0;
        int n = 0;
        Layout l = site.layout();
        for (int i = 0; i < l.sockets.size(); i++) {
            Layout.Socket s = l.sockets.get(i);
            StatueKind kind = site.socketKind(s);                         // GR2: passend zur Figur, die dort steht
            n += site.type == SiteType.CHURCH ? churchAltar(site, s, kind) : graveyardAltar(site, s, kind);
        }
        return n;
    }

    /** Rueckbau der Kirchen-Altaere aus 0.12.0-b bis -e: entfernt nur Bloecke, die genau so gesetzt wurden. */
    static int removeChurchAltars(Site site) {
        if (site.type != SiteType.CHURCH) return 0;
        undo = true;
        try {
            int n = 0;
            for (Layout.Socket s : site.layout().sockets) n += churchAltar(site, s, StatueKind.byId(s.kind() == null ? "engel" : s.kind()));
            return n;
        } finally {
            undo = false;
        }
    }

    private static boolean undo;

    /**
     * Kirche (Keller): Sockel auf einem 3x3-Podest. Ringsum Stufen hinauf, hinten ein Aufsatz, vorne ein Laeufer.
     * Die Kerzen in der Mitte jeder Seite gehoeren zum Countdown und bleiben.
     */
    private static int churchAltar(Site site, Layout.Socket s, StatueKind kind) {
        int n = 0;
        int sx = s.block().x(), sy = s.block().y(), sz = s.block().z();
        int step = sy - 1;                                                  // Hoehe des Podests
        boolean angel = kind == StatueKind.ENGEL;
        Material stairs = angel ? Material.POLISHED_DIORITE_STAIRS : Material.POLISHED_BLACKSTONE_BRICK_STAIRS;
        Material slab = angel ? Material.POLISHED_DIORITE_SLAB : Material.POLISHED_BLACKSTONE_BRICK_SLAB;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                if (dx == 0 || dz == 0) continue;                           // Countdown-Kerzen
                Layout.Vec v = new Layout.Vec(sx + dx, step, sz + dz);
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    n += place(site, v, slab(slab));
                } else {
                    BlockFace toCenter = Math.abs(dx) == 2 ? (dx > 0 ? BlockFace.WEST : BlockFace.EAST)
                            : (dz > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
                    n += place(site, v, facing(stairs, toCenter));
                }
            }
        }
        n += backpiece(site, s, kind, step, 3);
        n += runner(site, s, kind, step - 1, 3, 3);                         // Teppich auf dem Kellerboden
        return n;
    }

    /**
     * Friedhof: Sockel flach im Boden, ringsum die Countdown-Kerzen. Dazu Bodenmuster, ein Rand aus Platten, Eckpfosten
     * mit Kerzen, hinten ein Aufsatz, vorne ein Laeufer.
     */
    private static int graveyardAltar(Site site, Layout.Socket s, StatueKind kind) {
        int n = 0;
        int sx = s.block().x(), sy = s.block().y(), sz = s.block().z();
        boolean angel = kind == StatueKind.ENGEL;
        World w = site.world();
        // Bodenmuster: innen poliert, Rand aus Fliesen (nur auf Steinboden)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Block b = site.placement.block(w, new Layout.Vec(sx + dx, sy - 1, sz + dz));
                if (!isStoneFloor(b.getType())) continue;
                boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
                Material m = angel ? (ring ? Material.POLISHED_DIORITE : Material.CALCITE)
                        : (ring ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE);
                b.setType(m, false);
                n++;
            }
        }
        Material post = angel ? Material.DIORITE_WALL : Material.DEEPSLATE_BRICK_WALL;
        Material edge = angel ? Material.POLISHED_DIORITE_SLAB : Material.DEEPSLATE_TILE_SLAB;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                Layout.Vec v = new Layout.Vec(sx + dx, sy, sz + dz);
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    n += place(site, v, post.createBlockData());
                    n += place(site, new Layout.Vec(sx + dx, sy + 1, sz + dz), candle(angel, 1));
                } else if (dz > 0 && dx == 0) {
                    continue;                                               // vorne in der Mitte: Zugang
                } else {
                    n += place(site, v, slab(edge));
                }
            }
        }
        n += backpiece(site, s, kind, sy, 3);
        n += runner(site, s, kind, sy - 1, 2, 3);
        return n;
    }

    /** Aufsatz hinter dem Sockel (gegen die Blickrichtung): Sockel aus drei Bloecken, Pfeiler, oben Kerzen bzw. Schaedel. */
    private static int backpiece(Site site, Layout.Socket s, StatueKind kind, int baseY, int dist) {
        int n = 0;
        boolean angel = kind == StatueKind.ENGEL;
        int bx = s.block().x() - s.fx() * dist, bz = s.block().z() - s.fz() * dist;
        int rx = -s.fz(), rz = s.fx();                                      // quer zur Blickrichtung
        Material base = angel ? Material.CALCITE : Material.POLISHED_BLACKSTONE_BRICKS;
        Material pillar = angel ? Material.DIORITE_WALL : Material.POLISHED_BLACKSTONE_BRICK_WALL;
        for (int k = -1; k <= 1; k++) n += place(site, new Layout.Vec(bx + rx * k, baseY, bz + rz * k), base.createBlockData());
        n += place(site, new Layout.Vec(bx - rx, baseY + 1, bz - rz), pillar.createBlockData());
        n += place(site, new Layout.Vec(bx + rx, baseY + 1, bz + rz), pillar.createBlockData());
        n += place(site, new Layout.Vec(bx, baseY + 1, bz), (angel ? Material.CHISELED_QUARTZ_BLOCK : Material.POLISHED_BLACKSTONE).createBlockData());
        if (angel) {
            n += place(site, new Layout.Vec(bx, baseY + 2, bz), candle(true, 3));
            n += place(site, new Layout.Vec(bx - rx, baseY + 2, bz - rz), candle(true, 1));
            n += place(site, new Layout.Vec(bx + rx, baseY + 2, bz + rz), candle(true, 1));
        } else {
            BlockData skull = Material.SKELETON_SKULL.createBlockData();     // 0.99: keine Witherschaedel als Deko
            if (skull instanceof Rotatable rot) rot.setRotation(blueprintFace(s.fx(), s.fz()));
            n += place(site, new Layout.Vec(bx, baseY + 2, bz), skull);
            n += place(site, new Layout.Vec(bx - rx, baseY + 2, bz - rz), candle(false, 1));
            n += place(site, new Layout.Vec(bx + rx, baseY + 2, bz + rz), candle(false, 1));
        }
        return n;
    }

    /** Laeufer vor dem Sockel: Teppich auf dem Boden, ab {@code from} Bloecken Abstand, {@code len} lang. */
    private static int runner(Site site, Layout.Socket s, StatueKind kind, int floorY, int from, int len) {
        int n = 0;
        Material carpet = kind == StatueKind.ENGEL ? Material.WHITE_CARPET : Material.RED_CARPET;
        for (int k = from; k < from + len; k++) {
            Layout.Vec v = new Layout.Vec(s.block().x() + s.fx() * k, floorY + 1, s.block().z() + s.fz() * k);
            Block below = site.placement.block(site.world(), new Layout.Vec(v.x(), v.y() - 1, v.z()));
            if (!below.getType().isSolid() && !undo) break;
            n += place(site, v, carpet.createBlockData());
        }
        return n;
    }

    // =====================================================================

    /** Nur in Luft oder Pflanzen setzen, Bauplan-Zustand wird gedreht. */
    private static int place(Site site, Layout.Vec v, BlockData data) {
        Block b = site.placement.block(site.world(), v);
        if (undo) {
            if (b.getType() != data.getMaterial()) return 0;
            b.setType(Material.AIR, false);
            return 1;
        }
        if (!b.getType().isAir() && !Ground.isPlant(b)) return 0;
        BlockData d = data.clone();
        d.rotate(site.placement.rotation());
        b.setBlockData(d, false);
        return 1;
    }

    private static boolean isStoneFloor(Material m) {
        String n = m.name();
        return n.contains("STONE_BRICKS") || n.contains("COBBLESTONE") || n.equals("STONE") || n.equals("ANDESITE")
                || n.contains("DEEPSLATE") && !n.startsWith("CHISELED") && m != Material.REINFORCED_DEEPSLATE;
    }

    private static BlockData slab(Material m) {
        BlockData d = m.createBlockData();
        if (d instanceof Slab s) s.setType(Slab.Type.BOTTOM);
        return d;
    }

    private static BlockData facing(Material m, BlockFace f) {
        BlockData d = m.createBlockData();
        if (d instanceof Directional dir) dir.setFacing(f);
        return d;
    }

    private static BlockData candle(boolean angel, int count) {
        BlockData d = (angel ? Material.WHITE_CANDLE : Material.RED_CANDLE).createBlockData();
        if (d instanceof Candle c) c.setCandles(Math.max(1, Math.min(4, count)));
        if (d instanceof Lightable l) l.setLit(true);
        return d;
    }

    /** Blickrichtung im Bauplan als Himmelsrichtung (z+ = Sueden). */
    private static BlockFace blueprintFace(int fx, int fz) {
        if (fx > 0) return BlockFace.EAST;
        if (fx < 0) return BlockFace.WEST;
        return fz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }
}
