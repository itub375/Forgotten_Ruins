package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.34: Was ein Nether-Ort zusaetzlich zur Vorlage setzt (Labyrinth des Klosters, Schutt der eingestuerzten Tuerme),
 * einmal je Plan vorab berechnet, ohne Welt. {@link MazeCarver} und {@link RubblePlacer} laufen dafuer auf dieser
 * Flaeche: Gelesen wird die Vorlage (ausserhalb des Grundrisses: Boden auf Ortshoehe, darueber Luft), geschrieben
 * wird in eine Liste. Beim Bau setzt jeder Chunk die Eintraege seiner Saeulen.
 * <p>
 * So entsteht dasselbe Labyrinth und derselbe Schuttkegel, egal in welcher Reihenfolge die Chunks erzeugt werden.
 */
final class PlanOverlay implements BlockCanvas {

    private static final BlockData AIR = Material.AIR.createBlockData();

    private final WorldgenPlan plan;
    private final Map<Long, BlockData> writes = new HashMap<>();
    /** Saeulen mit Schutt ausserhalb des Grundrisses: dort bleibt der Boden auf Ortshoehe (Schutt liegt darauf). */
    private final Set<Long> rubbleColumns = new HashSet<>();
    private boolean rubbleMode;
    /** Eintraege je Saeule: y und Block (null = Luft), aufsteigend nach y. */
    private Map<Long, int[]> colYs;
    private Map<Long, BlockData[]> colData;
    /** Truhen im Labyrinth (Bauplan-Koordinaten, wie {@link MazeCarver#chests}). */
    final List<SiteData.ChestData> mazeChests = new ArrayList<>();
    /** 0.54 (SH20): Truhen in den Haeusern des Nether-Dorfes (Bauplan-Koordinaten). */
    final List<SiteData.ChestData> villageChests = new ArrayList<>();
    private final Set<Long> villageColumns = new HashSet<>();
    long mazeSeed;
    double mazeLoops;
    int rubble;

    private PlanOverlay(WorldgenPlan plan) {
        this.plan = plan;
    }

    static PlanOverlay compute(WorldgenPlan p) {
        PlanOverlay o = new PlanOverlay(p);
        Layout l = p.layout;
        if (p.type == SiteType.MONASTERY && l != null && l.maze != null) {
            o.mazeSeed = p.data.seed == 0 ? 1 : p.data.seed;
            o.mazeLoops = SiteConfig.mazeLoops();
            MazeCarver c = new MazeCarver(l, p.placement, o.mazeSeed, SiteConfig.mazeChests(), o.mazeLoops).palette(p.overworld ? null : p.palette());
            for (int guard = 0; guard < 16 && !c.carve(o); guard++) { }
            o.mazeChests.addAll(c.chests);
        }
        if (!p.template.towers.isEmpty()) {
            o.rubbleMode = true;
            RubblePlacer r = new RubblePlacer(p.template, p.placement, p.overworld ? null : p.palette(), p.data.seed);
            r.step(o);
            o.rubble = r.placed();
            o.rubbleMode = false;
        }
        if (p.villageRect != null) {
            try {
                o.village(p);
            } catch (RuntimeException e) {                                 // 0.54.1: ein Fehler im Dorf darf den Altar nicht verhindern
                org.bukkit.Bukkit.getLogger().warning("[ForgottenRuins] Nether-Dorf an " + p.id() + " übersprungen: " + e);
            }
        }
        o.index();
        return o;
    }

    /** 0.54 (SH20): zerstoertes Dorf vor dem Nether-Altar. */
    private void village(WorldgenPlan p) {
        org.bukkit.block.structure.StructureRotation rot = p.placement.rotation();
        Map<String, BlockData> cache = new HashMap<>();
        Map<Long, BlockData> pending = new HashMap<>();                     // erst sammeln, dann alles auf einmal
        Set<Long> cols = new HashSet<>();
        List<NetherVillage.Chest> chests = NetherVillage.build(p.data.seed, p.theme.name(), (lx, ly, lz, b) -> {
            int[] w = p.placement.world(lx, lz);
            int y = p.floor + ly;
            if (Ground.isProtectedNether(y)) return;
            BlockData d = cache.computeIfAbsent(b, q -> {
                BlockData n = org.bukkit.Bukkit.createBlockData(q);
                n.rotate(rot);
                return n;
            });
            pending.put(key(w[0], y, w[1]), d.getMaterial().isAir() ? AIR : d);
            cols.add(WorldgenPlan.chunkKey(w[0], w[1]));
        });
        this.writes.putAll(pending);
        this.villageColumns.addAll(cols);
        for (NetherVillage.Chest c : chests) {
            SiteData.ChestData cd = new SiteData.ChestData();
            cd.x = c.lx();
            cd.y = p.template.floorBlockY + c.ly();
            cd.z = c.lz();
            cd.fx = c.fx();
            cd.fz = c.fz();
            cd.loot = NetherVillage.LOOT;
            this.villageChests.add(cd);
        }
    }

    /** 0.54: Saeule mit Dorf-Bloecken (werden ohne die Schutt-Regeln gesetzt). */
    boolean villageAt(int x, int z) {
        return this.villageColumns.contains(WorldgenPlan.chunkKey(x, z));
    }

    private void index() {
        Map<Long, List<long[]>> tmp = new HashMap<>();
        for (Map.Entry<Long, BlockData> e : this.writes.entrySet()) {
            long k = e.getKey();
            int x = (int) (k >> 38), y = (int) ((k >> 26) & 0xFFF) - 2048, z = (int) (k << 38 >> 38);
            tmp.computeIfAbsent(WorldgenPlan.chunkKey(x, z), q -> new ArrayList<>()).add(new long[] {y, k});
        }
        this.colYs = new HashMap<>();
        this.colData = new HashMap<>();
        for (Map.Entry<Long, List<long[]>> e : tmp.entrySet()) {
            List<long[]> list = e.getValue();
            list.sort((a, b) -> Long.compare(a[0], b[0]));
            int[] ys = new int[list.size()];
            BlockData[] ds = new BlockData[list.size()];
            for (int i = 0; i < ys.length; i++) {
                ys[i] = (int) list.get(i)[0];
                BlockData d = this.writes.get(list.get(i)[1]);
                ds[i] = d == AIR ? null : d;
            }
            this.colYs.put(e.getKey(), ys);
            this.colData.put(e.getKey(), ds);
        }
    }

    /** Eintraege der Saeule (x, z): y-Werte (aufsteigend), oder null. Schluessel wie {@link WorldgenPlan#chunkKey}. */
    int[] ys(int x, int z) {
        return this.colYs.get(WorldgenPlan.chunkKey(x, z));
    }

    BlockData[] blocks(int x, int z) {
        return this.colData.get(WorldgenPlan.chunkKey(x, z));
    }

    boolean rubbleAt(int x, int z) {
        return this.rubbleColumns.contains(WorldgenPlan.chunkKey(x, z));
    }

    // =====================================================================
    // Flaeche fuer MazeCarver und RubblePlacer
    // =====================================================================

    private static long key(int x, int y, int z) {
        return ((long) x << 38) | (((long) (y + 2048) & 0xFFF) << 26) | ((long) z & 0x3FFFFFFL);
    }

    @Override
    public Material type(int x, int y, int z) {
        BlockData d = data(x, y, z);
        return d == null ? Material.AIR : d.getMaterial();
    }

    @Override
    public BlockData data(int x, int y, int z) {
        BlockData w = this.writes.get(key(x, y, z));
        if (w != null) return w;
        int[] l = this.plan.placement.local(x, z);
        if (this.plan.index.inside(l[0], l[1])) {
            StructureTemplate.Cell c = this.plan.index.at(l[0], y - this.plan.placement.oy(), l[1]);
            return c == null || c.data() == null ? AIR : c.data();
        }
        return y <= this.plan.floor ? (this.plan.overworld ? STONE : NETHERRACK) : AIR;   // aussen: Vorplatz auf Ortshoehe
    }

    private static final BlockData NETHERRACK = Material.NETHERRACK.createBlockData(), STONE = Material.STONE.createBlockData();

    @Override
    public void set(int x, int y, int z, BlockData d) {
        if (!this.plan.overworld && Ground.isProtectedNether(y)) return;
        this.writes.put(key(x, y, z), d == null ? AIR : d);
        if (this.rubbleMode && this.plan.outside(x, z) > 0) this.rubbleColumns.add(WorldgenPlan.chunkKey(x, z));
    }
}
