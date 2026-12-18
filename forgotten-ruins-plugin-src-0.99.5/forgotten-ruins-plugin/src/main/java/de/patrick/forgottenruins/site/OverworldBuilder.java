package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * 0.35: Baut einen Oberwelt-Ort Saeule fuer Saeule, ein Chunk nach dem anderen (im Weltgenerator) oder nachtraeglich in
 * der geladenen Welt. Dieselben Regeln wie der alte Planer bis 0.35 (Gelaende formen, dann Vorlage), nur dass jede
 * Entscheidung allein vom Plan und von der eigenen Saeule abhaengt. Die Chunks passen so nahtlos zusammen, egal in
 * welcher Reihenfolge sie entstehen.
 * <ul>
 *   <li><b>Im Grundriss:</b> alles Natuerliche ueber dem Boden weg, Unterbau und Hoehlen unter dem Ort fuellen
 *       (Kloster, Kirche an der Kueste), dann die Vorlage.</li>
 *   <li><b>Um den Grundriss:</b> Stuetzmauer, wo das Gelaende steil abfaellt; sonst weich (Smoothstep) vom Boden des
 *       Ortes zum Gelaende, die Breite waechst mit dem Hoehenunterschied. Ufer werden abgedichtet, an der Kueste Sand.</li>
 *   <li><b>Baeume:</b> Holz und Laub, das dabei weggenommen oder ueberbaut wird, merkt sich der Plan. Beim Anlegen des
 *       Ortes entfernt {@link TreeCleaner} diese Baeume ganz (keine halben Baeume).</li>
 * </ul>
 * Gebautes (Doerfer, Spielerbauten, alte Orte) bleibt ausserhalb des Grundrisses unberuehrt.
 */
final class OverworldBuilder {

    private static final double SLOPE_FACTOR = 1.6, WALL_THICK = 2.0;

    private final WorldgenPlan p;
    private final BlockCanvas c;
    private final List<Map.Entry<String, int[]>> others;
    private final int floor, minMargin, maxMargin, wallMin, wallMax, caveDepth, sea, minY;
    private final boolean under, coast;
    private final PlanOverlay overlay;
    private final String annexId;
    private int placed;

    private OverworldBuilder(WorldgenPlan p, BlockCanvas c, List<Map.Entry<String, int[]>> others) {
        this.p = p;
        this.c = c;
        this.others = others;
        int[] s = p.data.shape != null ? p.data.shape : new int[] {3, 10, 0, 0, 0, 0, 63, -64, 0};
        this.floor = p.floor;
        this.minMargin = Math.max(1, s[0]);
        this.maxMargin = Math.max(this.minMargin, s[1]);
        this.wallMin = Math.max(0, s[2]);
        this.wallMax = Math.max(this.wallMin, s[3]);
        this.caveDepth = Math.max(0, s[4]);
        this.coast = s[5] != 0;
        this.sea = this.coast ? s[6] : Integer.MIN_VALUE;
        this.minY = s[7];
        this.under = s[8] != 0;
        this.overlay = p.type == SiteType.MONASTERY && p.layout != null && p.layout.maze != null ? p.overlay() : null;
        this.annexId = "graveyard_annex_" + p.id();
    }

    /** Den Ausschnitt dieses Chunks bauen. Rueckgabe: gesetzte Bloecke. */
    static int build(WorldgenPlan p, BlockCanvas c, int chunkX, int chunkZ, List<Map.Entry<String, int[]>> others) {
        OverworldBuilder b = new OverworldBuilder(p, c, others);
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) b.column(x, z);
        }
        return b.placed;
    }

    // =====================================================================

    /** Boden einer Saeule (wie {@link Ground.Column}), aus dem eigenen Chunk gelesen. */
    private record Col(int top, boolean water, Material surface, boolean snow, boolean built) {}

    private void column(int x, int z) {
        for (Map.Entry<String, int[]> o : this.others) {
            if (o.getKey().equals(this.p.id()) || o.getKey().equals(this.annexId)) continue;
            int[] r = o.getValue();
            if (x >= r[0] && x <= r[2] && z >= r[1] && z <= r[3]) return;     // anderer Ort: nichts anfassen
        }
        int[] lm = this.p.placement.local(x, z);
        boolean inMain = this.p.index.inside(lm[0], lm[1]);
        int[] la = this.p.annexPlacement == null ? null : this.p.annexPlacement.local(x, z);
        boolean inAnnex = la != null && this.p.annexIndex.inside(la[0], la[1]);
        double d = inMain || inAnnex ? 0 : this.p.outside(x, z);
        double reach = this.maxMargin + 2 + (this.wallMin > 0 ? WALL_THICK : 0) + 1;
        if (d > reach) return;
        SplittableRandom r = new SplittableRandom(this.p.data.seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
        int high = this.c.highest(x, z);
        Col g = ground(x, z, high);
        if (d == 0) {
            clearAbove(x, z, Math.max(high, this.floor + 1));
            if (inMain) underfill(x, z, lm, g, r);
            boolean covered = inMain && this.under;                       // im Bauplan des Unterbaus
            if (this.coast && !covered && (g.water() || g.top() < this.floor - 1)) fill(x, z, g, this.floor - 1, r);
            if (inMain) template(x, z, lm, this.p.template, this.p.placement, this.p.index);
            if (inAnnex) template(x, z, la, this.p.annexTemplate, this.p.annexPlacement, this.p.annexIndex);
            if (inMain && this.overlay != null) applyOverlay(x, z);
            return;
        }
        if (g.built()) return;                                            // Dorf, Spielerbau: bleibt
        int diff = g.top() - this.floor;
        int wall = wallHeight(-diff, x, z);
        if (wall > 0 && d <= WALL_THICK) {
            wall(x, z, g, wall, r);
            fillBelow(x, z, g.top(), r);
            return;
        }
        int base = this.floor - wall;
        double dd = wall > 0 ? d - WALL_THICK : d;
        int bdiff = g.top() - base;
        int margin = (int) Math.round(Math.max(this.minMargin, Math.min(this.maxMargin, Math.abs(bdiff) * SLOPE_FACTOR + 2)));
        if (dd > margin) {
            if (dd <= margin + 2) dam(x, z);
            fillBelow(x, z, g.top(), r);
            return;
        }
        double n = this.p.noise.fbm(x / 9.0, z / 9.0, 2);
        double u = Math.max(0, Math.min(1, (dd - 0.5 + n * 1.5) / margin));
        double s = u * u * (3 - 2 * u);
        int target = (int) Math.round(base + bdiff * s);
        if (target > g.top()) fill(x, z, g, target, r);
        else if (target < g.top()) cut(x, z, g, target, r);
        else if (g.water() && !this.coast) dam(x, z);
        fillBelow(x, z, Math.min(target, g.top()), r);
    }

    /** Oberster gewachsener Boden (Baeume, Pflanzen, Schnee zaehlen nicht), Wasser darueber wird gemerkt. */
    private Col ground(int x, int z, int high) {
        int y = high;
        int min = Math.max(this.minY, y - 96);
        boolean water = false, snow = false;
        for (; y > min; y--) {
            Material m = this.c.type(x, y, z);
            if (m == Material.WATER || m == Material.BUBBLE_COLUMN || m == Material.KELP || m == Material.KELP_PLANT
                    || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS || m == Material.ICE || m == Material.FROSTED_ICE) {
                water = true;
                continue;
            }
            if (m == Material.SNOW) {
                snow = true;
                continue;
            }
            if (Ground.isSoil(m)) return new Col(y, water, m, snow, false);
            if (Ground.isBuilt(m)) return new Col(y, water, m, snow, true);
            if (m.isAir() || Ground.isLog(m) || Ground.isLeaves(m) || Ground.isPlantType(m)) continue;
            if (m.isSolid()) return new Col(y, water, m, snow, false);
        }
        return new Col(y, water, Material.GRASS_BLOCK, snow, false);
    }

    // ------------------------------------------------------------------ im Grundriss

    /** Ueber dem Boden alles Natuerliche weg (Gebautes bleibt, die Vorlage ueberschreibt es ohnehin). */
    private void clearAbove(int x, int z, int top) {
        for (int y = top; y > this.floor; y--) {
            Material m = this.c.type(x, y, z);
            if (m.isAir() || Ground.isBuilt(m)) continue;
            touch(x, y, z, m);
            put(x, y, z, null);
        }
    }

    /** Unterbau und Hoehlen unter dem Kloster und der Kirche an der Kueste (wie im alten Planer bis 0.35). */
    private void underfill(int x, int z, int[] l, Col g, SplittableRandom r) {
        if (!this.under) return;
        StructureTemplate t = this.p.template;
        int oy = this.p.placement.oy();
        int gap = t.voidTopAt(l[0], l[1]);
        if (gap < 0) {
            if (this.caveDepth <= 0 || t.bottomAt(l[0], l[1]) < 0) return;
            gap = -1;
        }
        int top = oy + gap;
        int from = this.caveDepth > 0 ? Math.max(this.minY + 1, oy - this.caveDepth) : g.top() + 1;
        for (int y = from; y <= top; y++) {
            Material now = this.c.type(x, y, z);
            if (!fillable(x, y, z, now)) continue;
            touch(x, y, z, now);
            Material m;
            if (y > g.top()) {
                int k = r.nextInt(10);
                m = y > top - 2 ? Material.DIRT : k < 7 ? Material.STONE : r.nextBoolean() ? Material.ANDESITE : Material.TUFF;
            } else {
                m = deep(y, r);
            }
            put(x, y, z, m);
        }
    }

    /** Eine Saeule der Vorlage setzen (Regeln fuer Baeume wie im alten Planer bis 0.35). */
    private void template(int x, int z, int[] l, StructureTemplate t, Placement pl, TemplateIndex ix) {
        int oy = pl.oy();
        for (int i = ix.from(l[0], l[1]); i < ix.to(l[0], l[1]); i++) {
            StructureTemplate.Cell cell = ix.cell(i);
            int y = oy + cell.y();
            Material now = this.c.type(x, y, z);
            if (cell.data() == null) {                                     // Luft der Vorlage
                if (now.isAir()) continue;
                boolean wildLeaf = Ground.isLeaves(now) && wild(x, y, z);
                boolean tree = Ground.isLog(now) || wildLeaf || Ground.isHugeMushroom(now);
                if (tree && cell.y() > t.floorBlockY && !t.inCore(cell.x(), cell.z())) continue;   // Baum darf bleiben
                touch(x, y, z, now);
                put(x, y, z, null);
                continue;
            }
            touch(x, y, z, now);
            BlockData d = t.decayed(cell.data());
            if (d == null) {
                put(x, y, z, null);
                continue;
            }
            d = d.clone();
            d.rotate(pl.rotation());
            this.c.set(x, y, z, d);
            this.placed++;
        }
    }

    /** Labyrinth des Klosters (vorab berechnet, {@link PlanOverlay}). */
    private void applyOverlay(int x, int z) {
        int[] ys = this.overlay.ys(x, z);
        if (ys == null) return;
        BlockData[] ds = this.overlay.blocks(x, z);
        for (int i = 0; i < ys.length; i++) {
            if (ys[i] - this.p.placement.oy() >= this.p.template.floorBlockY) continue;   // nur unter dem Boden
            this.c.set(x, ys[i], z, ds[i]);
            this.placed++;
        }
    }

    // ------------------------------------------------------------------ um den Grundriss

    private int wallHeight(int drop, int x, int z) {
        if (this.wallMin <= 0) return 0;
        double n = this.p.noise.fbm(x / 13.0 + 31.7, z / 13.0 - 5.3, 2);
        if (drop + n * 1.5 < this.wallMin) return 0;
        return Math.min(drop, this.wallMax);
    }

    private void wall(int x, int z, Col g, int height, SplittableRandom r) {
        int foot = this.floor - height;
        for (int y = g.top() + 1; y <= this.floor; y++) {
            Material now = this.c.type(x, y, z);
            if (!fillable(x, y, z, now)) continue;
            touch(x, y, z, now);
            Material m;
            if (y <= foot) {
                m = r.nextInt(10) < 7 ? Material.COBBLESTONE : Material.STONE;
            } else {
                int k = r.nextInt(100);
                m = k < 55 ? Material.STONE_BRICKS : k < 78 ? Material.MOSSY_STONE_BRICKS
                        : k < 93 ? Material.CRACKED_STONE_BRICKS : Material.MOSSY_COBBLESTONE;
            }
            put(x, y, z, m);
        }
        Material above = this.c.type(x, this.floor + 1, z);
        if (Ground.isPlantType(above) && above != Material.WATER) {
            put(x, this.floor + 1, z, null);
            above = Material.AIR;
        }
        if (above.isAir() && r.nextInt(100) < 12) put(x, this.floor + 1, z, Material.MOSS_CARPET);
    }

    /** Hoehlen, Grundwasser und Lava unter dem Gelaende fuellen (nur Kloster und Kirche an der Kueste). */
    private void fillBelow(int x, int z, int ground, SplittableRandom r) {
        if (!this.under || this.caveDepth <= 0) return;
        int from = Math.max(this.minY + 1, this.p.placement.oy() - this.caveDepth);
        for (int y = from; y < ground; y++) {
            Material now = this.c.type(x, y, z);
            if (!fillable(x, y, z, now)) continue;
            touch(x, y, z, now);
            put(x, y, z, deep(y, r));
        }
    }

    private void fill(int x, int z, Col g, int target, SplittableRandom r) {
        Material beach = beach(target, g);
        Material surface = beach != null ? beach : Ground.surfaceFor(g.surface());
        Material sub = Ground.subsoilFor(surface);
        for (int y = g.top() + 1; y <= target; y++) {
            Material now = this.c.type(x, y, z);
            if (!fillable(x, y, z, now)) continue;
            touch(x, y, z, now);
            put(x, y, z, y == target ? surface : y > target - 4 ? sub : r.nextInt(10) < 8 ? Material.STONE : Material.ANDESITE);
        }
        Material below = this.c.type(x, g.top(), z);
        if (below == Material.GRASS_BLOCK || below == Material.PODZOL || below == Material.MYCELIUM) put(x, g.top(), z, Material.DIRT);
        decorate(x, z, target, surface, g.snow(), r);
    }

    private void cut(int x, int z, Col g, int target, SplittableRandom r) {
        for (int y = g.top() + 1; y <= g.top() + 3; y++) {               // was auf der alten Oberflaeche steht
            Material m = this.c.type(x, y, z);
            if (Ground.isLog(m) || Ground.isHugeMushroom(m)) {
                this.p.treeSeeds.add(TreeCleaner.key(x, y, z));
                break;
            }
            if (m == Material.WATER || m == Material.LAVA) {
                put(x, y, z, null);
                continue;
            }
            if (!Ground.isPlantType(m)) break;
            put(x, y, z, null);
        }
        for (int y = g.top(); y > target; y--) {
            Material m = this.c.type(x, y, z);
            if (m.isAir()) continue;
            if (Ground.isBuilt(m)) break;
            touch(x, y, z, m);
            put(x, y, z, null);
        }
        if (Ground.isSoil(this.c.type(x, target, z))) {
            Material beach = beach(target, g);
            Material surface = beach != null ? beach : Ground.surfaceFor(g.surface());
            put(x, target, z, surface);
            decorate(x, z, target, surface, g.snow(), r);
        }
    }

    private Material beach(int target, Col g) {
        if (this.sea == Integer.MIN_VALUE || target > this.sea + 1) return null;
        if (target < this.sea - 1) {
            return switch (g.surface()) {
                case GRAVEL, CLAY, SAND, RED_SAND, MUD -> g.surface();
                default -> Material.SAND;
            };
        }
        return g.surface() == Material.RED_SAND ? Material.RED_SAND : Material.SAND;
    }

    private void decorate(int x, int z, int top, Material surface, boolean snow, SplittableRandom r) {
        if (!this.c.type(x, top + 1, z).isAir()) return;
        if (snow) put(x, top + 1, z, Material.SNOW);
        else if (surface == Material.GRASS_BLOCK && r.nextInt(100) < 18) put(x, top + 1, z, Material.SHORT_GRASS);
    }

    /** Ufer: Wasser knapp ausserhalb wird zu Erde (oben Gras), damit es nicht in den Ort laeuft. */
    private void dam(int x, int z) {
        int topWater = Integer.MIN_VALUE;
        for (int y = this.floor - 1; y <= this.floor + 3; y++) {
            if (this.c.type(x, y, z) == Material.WATER) {
                put(x, y, z, Material.DIRT);
                topWater = y;
            }
        }
        if (topWater != Integer.MIN_VALUE && this.c.type(x, topWater + 1, z).isAir()) put(x, topWater, z, Material.GRASS_BLOCK);
    }

    // ------------------------------------------------------------------ Bausteine

    private static Material deep(int y, SplittableRandom r) {
        return y < 0 ? (r.nextInt(10) < 8 ? Material.DEEPSLATE : Material.TUFF) : (r.nextInt(10) < 8 ? Material.STONE : Material.ANDESITE);
    }

    /** Darf aufgefuellt werden: Luft, Pflanzen, Fluessigkeiten, Laub, Staemme (der Baum wird ganz entfernt). */
    private boolean fillable(int x, int y, int z, Material m) {
        return m.isAir() || Ground.isPlantType(m) || Ground.isLeaves(m) || Ground.isLog(m);
    }

    private boolean wild(int x, int y, int z) {
        BlockData d = this.c.data(x, y, z);
        return d instanceof Leaves l && !l.isPersistent();
    }

    /** Wird hier Holz oder wildes Laub ueberschrieben, gehoert es zu einem Baum: merken (der Baum wird ganz entfernt). */
    private void touch(int x, int y, int z, Material m) {
        if (Ground.isLog(m) || Ground.isHugeMushroom(m)) this.p.treeSeeds.add(TreeCleaner.key(x, y, z));
        else if (Ground.isLeaves(m) && wild(x, y, z)) this.p.clearedLeaves.add(TreeCleaner.key(x, y, z));
    }

    private void put(int x, int y, int z, Material m) {
        if (y <= this.minY || this.c.type(x, y, z) == Material.BEDROCK) return;
        this.c.setType(x, y, z, m);
        this.placed++;
    }
}
