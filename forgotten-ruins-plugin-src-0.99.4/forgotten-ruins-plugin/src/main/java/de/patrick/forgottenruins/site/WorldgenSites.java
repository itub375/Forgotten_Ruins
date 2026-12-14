package de.patrick.forgottenruins.site;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 0.34: Orte entstehen mit der Weltgenerierung (0.34 Nether, 0.35 auch die Oberwelt).
 * <ul>
 *   <li><b>Plan</b> ({@link NetherPlanner}, {@link OverworldPlanner}): steht fest, bevor ein Block existiert.</li>
 *   <li><b>Bau je Chunk</b> ({@link Populator}): Jeder neue Chunk setzt seinen Ausschnitt aller Orte, die ihn
 *       beruehren ({@link NetherBuilder}, {@link OverworldBuilder}). Kein Vorlauf, kein Nachladen, keine Bauauftraege
 *       ueber viele Ticks.</li>
 *   <li><b>Anmelden</b> (hier, Hauptthread): Sobald ein Chunk eines Ortes entstanden ist, werden die uebrigen Chunks
 *       des Ortes erzeugt (im Hintergrund), dann wird der Ort angelegt (Statuen, Truhen, Countdown wie bisher).
 *       Chunks, die schon vor dem Plugin erzeugt waren, baut das Plugin dabei in der geladenen Welt nach. In der
 *       Oberwelt raeumt es vorher die angeschnittenen Baeume ganz weg.</li>
 * </ul>
 */
public final class WorldgenSites {

    private final JavaPlugin plugin;
    private final SiteManager sites;
    private final RasterPlanner planner;
    private final World world;
    private final Realm realm;
    private final boolean overworld;
    private final ConcurrentLinkedQueue<WorldgenPlan> touched = new ConcurrentLinkedQueue<>();
    private final Map<String, Job> jobs = new HashMap<>();
    private final Set<String> registered = new HashSet<>();
    /** Suchweite (Bloecke) fuer tp und locate. */
    private final int radius;
    private int age;
    private int lateSkipped;

    private WorldgenSites(JavaPlugin plugin, SiteManager sites, SiteLocator locator, World world, Realm realm, NetherTerrain terrain) {
        this.plugin = plugin;
        this.sites = sites;
        this.world = world;
        this.realm = realm;
        this.overworld = realm == Realm.OVERWORLD;
        this.radius = this.overworld ? SiteLocator.LOCATE_RADIUS : 2400;
        for (SiteType t : SiteType.values()) {                            // Vorlagen vorab laden (Hauptthread)
            if (!this.overworld && t == SiteType.GRAVEYARD) continue;
            if (!this.overworld && t == SiteType.MONASTERY) {               // 0.55 (SH21): im Nether die Festung
                StructureTemplate.of(plugin, t, SiteType.FORTRESS_VARIANT, sites.layout(t, SiteType.FORTRESS_VARIANT));
                continue;
            }
            for (int v = 0; v < (this.overworld ? t.variants : 1); v++) StructureTemplate.of(plugin, t, v, sites.layout(t, v));
        }
        if (this.overworld) {
            OverworldPlanner op = new OverworldPlanner(plugin, sites, locator, world, terrain, sites.config());
            this.planner = op;
            op.others(boxes());
        } else {
            this.planner = new NetherPlanner(plugin, sites, locator, world);
        }
        world.getPopulators().add(new Populator());
        for (WorldgenPlan p : this.planner.known()) if ("REGISTERED".equals(p.data.state)) this.registered.add(p.id());
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 1L);
    }

    /** Fuer den ersten Nether der Welt starten (oder null, wenn es keinen gibt oder es abgeschaltet ist). */
    public static WorldgenSites start(JavaPlugin plugin, SiteManager sites, SiteLocator locator) {
        if (!plugin.getConfig().getBoolean("structures.nether-worldgen", true)) return null;
        World w = NetherLookup.netherWorld();
        if (w == null) return null;
        try {
            return new WorldgenSites(plugin, sites, locator, w, Realm.NETHER, null);
        } catch (RuntimeException e) {
            plugin.getLogger().severe("Nether-Orte (Weltgenerierung) konnten nicht starten: " + e);
            return null;
        }
    }

    /**
     * 0.35: Fuer die Oberwelt (erste Welt des Servers) starten. Null, wenn abgeschaltet oder wenn das Gelaende des
     * Weltgenerators nicht lesbar ist; dann entstehen in der Oberwelt keine neuen Orte (0.36: kein Rueckfall mehr).
     */
    public static WorldgenSites startOverworld(JavaPlugin plugin, SiteManager sites, SiteLocator locator) {
        if (!plugin.getConfig().getBoolean("structures.overworld-worldgen", true)) return null;
        World w = null;
        for (World x : Bukkit.getWorlds()) {
            if (Realm.of(x) == Realm.OVERWORLD) {
                w = x;
                break;
            }
        }
        if (w == null || sites.config() == null) return null;
        NetherTerrain terrain = NetherTerrain.create(w, plugin.getLogger());
        if (terrain == null || terrain.surface(0, 0) == null) {
            plugin.getLogger().severe("Oberwelt-Gelände aus dem Weltgenerator nicht lesbar (Server-Update?): In der Oberwelt entstehen keine neuen Orte. Bitte melden.");
            return null;
        }
        try {
            return new WorldgenSites(plugin, sites, locator, w, Realm.OVERWORLD, terrain);
        } catch (RuntimeException e) {
            plugin.getLogger().severe("Oberwelt-Orte (Weltgenerierung) konnten nicht starten: " + e);
            return null;
        }
    }

    public World world() {
        return this.world;
    }

    public Realm realm() {
        return this.realm;
    }

    RasterPlanner planner() {
        return this.planner;
    }

    private String where() {
        return this.overworld ? "Oberwelt" : "Nether";
    }

    // =====================================================================
    // Weltgenerator
    // =====================================================================

    /** Baut beim Erzeugen eines Chunks dessen Ausschnitt aller Orte, die ihn beruehren. */
    private final class Populator extends BlockPopulator {
        @Override
        public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
            if (!info.getUID().equals(WorldgenSites.this.world.getUID())) return;
            List<WorldgenPlan> list;
            try {
                list = WorldgenSites.this.planner.touching(chunkX, chunkZ);
            } catch (RuntimeException e) {
                WorldgenSites.this.plugin.getLogger().warning(where() + "-Plan für Chunk " + chunkX + "/" + chunkZ + ": " + e);
                return;
            }
            for (WorldgenPlan p : list) {
                try {
                    WorldgenSites.this.planner.build(p, new BlockCanvas.Region(region, chunkX, chunkZ), chunkX, chunkZ);
                    p.builtChunks.add(WorldgenPlan.chunkKey(chunkX, chunkZ));
                    WorldgenSites.this.planner.markDirty();
                    WorldgenSites.this.touched.add(p);
                } catch (RuntimeException e) {
                    WorldgenSites.this.plugin.getLogger().warning(where() + "-Ort " + p.id() + ", Chunk " + chunkX + "/" + chunkZ
                            + " nicht gebaut: " + e);
                }
            }
        }
    }

    // =====================================================================
    // Anmelden (Hauptthread)
    // =====================================================================

    /** Fortschritt eines Ortes vom ersten Chunk bis zum angelegten Ort. */
    private final class Job {
        final WorldgenPlan plan;
        final Set<Long> tickets = new HashSet<>();
        final Set<Long> loading = new HashSet<>();
        final List<long[]> todo = new ArrayList<>();
        int stage;                  // 0 Chunks laden, 1 nachbauen, 2 aufraeumen, 3 Baeume, 4 anlegen
        int cursor, lateBuilt, lateSkipped, cleaned, trees, leaves;
        /** 0.99 (Nether): Fortschritt rund um den Ort, gefundene Riesenpilz-Bloecke, versiegelte Lava. */
        int surroundCursor, lava;
        List<Block> surround;
        TreeCleaner cleaner;
        Set<Long> wood;
        long started = System.currentTimeMillis();

        Job(WorldgenPlan plan) {
            this.plan = plan;
            // Oberwelt: Baeume reichen ueber den Rand. 0.99: im Nether auch (Riesenpilze, Lavaquellen der Nachbarchunks)
            int ring = 1;
            for (int x = plan.chunkX0() - ring; x <= plan.chunkX1() + ring; x++) {
                for (int z = plan.chunkZ0() - ring; z <= plan.chunkZ1() + ring; z++) this.todo.add(new long[] {x, z});
            }
        }
    }

    /** Arbeitszeit je Tick fuer das Anlegen (Nanosekunden). */
    private static final long BUDGET = 4_000_000L;

    private void tick() {
        this.age++;
        for (WorldgenPlan p; (p = this.touched.poll()) != null; ) {
            if (this.registered.contains(p.id()) || this.jobs.containsKey(p.id())) continue;
            if (this.sites.site(p.id()) != null) {
                this.registered.add(p.id());
                continue;
            }
            this.jobs.put(p.id(), new Job(p));
        }
        if (this.overworld && this.age % 100 == 0) ((OverworldPlanner) this.planner).others(boxes());
        // 0.42.1: Chunks laden alle Orte gleichzeitig (Stufe 0); weiter gebaut wird einer zur Zeit, der aelteste, dessen
        // Chunks schon da sind. Vorher wartete jeder Ort hinter dem aeltesten, auch wenn der nicht weiterkam.
        if (this.age % 10 == 0) {
            for (Job j : new ArrayList<>(this.jobs.values())) if (j.stage == 0) step(j);
        }
        if (this.age % 600 == 0) watchdog();
        if (this.age % 200 == 0) adoptStarted();
        Job job = null;
        for (Job j : this.jobs.values()) {
            if (j.stage > 0 && (job == null || j.started < job.started)) job = j;
        }
        if (job != null) {
            long t0 = System.nanoTime();
            int stage;
            do {
                stage = job.stage;
                step(job);
            } while (this.jobs.containsKey(job.plan.id()) && job.stage == stage && stage > 0 && System.nanoTime() - t0 < BUDGET);
        }
        if (this.age % 1200 == 0) this.planner.save();
    }

    /** Flaechen aller angelegten Orte dieser Welt, mit Id (fuer den Planer der Oberwelt). */
    private List<Map.Entry<String, int[]>> boxes() {
        List<Map.Entry<String, int[]>> out = new ArrayList<>();
        String id = this.world.getUID().toString();
        for (Site s : this.sites.sites()) {
            if (!id.equals(s.data.world)) continue;
            out.add(new AbstractMap.SimpleImmutableEntry<>(s.data.id, s.placement.rect()));
        }
        return out;
    }

    /**
     * 0.42.1: Sicherheitsnetz. Ein Ort, von dem schon Chunks gebaut sind, der aber weder angelegt noch vorgemerkt ist,
     * wird zum Anlegen vorgemerkt (sonst bliebe er ohne Statuen und Beute stehen).
     */
    private void adoptStarted() {
        for (WorldgenPlan p : this.planner.known()) {
            if (p.builtChunks.isEmpty() || this.registered.contains(p.id()) || this.jobs.containsKey(p.id())) continue;
            if (this.sites.site(p.id()) != null) {
                this.registered.add(p.id());
                continue;
            }
            if ("REGISTERED".equals(p.data.state)) continue;
            this.plugin.getLogger().info(where() + "-Ort " + p.id() + (p.flipped ? " (kopfüber)" : "")
                    + ": gebaut, aber nicht vorgemerkt – wird jetzt angelegt.");
            this.jobs.put(p.id(), new Job(p));
        }
    }

    /** 0.42.1: Orte, die seit ueber 30 s nicht angelegt sind, mit ihrer Stufe melden. */
    private void watchdog() {
        long now = System.currentTimeMillis();
        for (Job j : this.jobs.values()) {
            long secs = (now - j.started) / 1000;
            if (secs < 30) continue;
            int loaded = 0;
            for (long[] c : j.todo) if (this.world.isChunkLoaded((int) c[0], (int) c[1])) loaded++;
            String[] names = {"Chunks laden", "nachbauen", "aufräumen", "Bäume", "anlegen"};
            this.plugin.getLogger().warning(where() + "-Ort " + j.plan.id() + (j.plan.flipped ? " (kopfüber)" : "")
                    + " seit " + secs + " s nicht angelegt: Stufe " + j.stage + " (" + names[Math.min(j.stage, 4)] + "), Chunks "
                    + loaded + "/" + j.todo.size() + " geladen, " + j.loading.size() + " in Arbeit, Fortschritt " + j.cursor);
        }
    }

    private void step(Job j) {
        World w = this.world;
        switch (j.stage) {
            case 0 -> {                                                   // alle Chunks des Ortes laden (erzeugen)
                int budget = 6;
                boolean all = true;
                for (long[] c : j.todo) {
                    int cx = (int) c[0], cz = (int) c[1];
                    long k = WorldgenPlan.chunkKey(cx, cz);
                    if (w.isChunkLoaded(cx, cz)) {
                        if (j.tickets.add(k)) w.addPluginChunkTicket(cx, cz, this.plugin);
                        continue;
                    }
                    all = false;
                    if (budget <= 0 || !j.loading.add(k)) continue;
                    budget--;
                    // 0.42.1: den Chunk gleich beim Laden festhalten (sonst kann er vor der naechsten Pruefung wieder
                    // entladen werden); auch bei einem Fehler aus der Warteliste nehmen, sonst wartet der Ort ewig.
                    w.getChunkAtAsync(cx, cz, true).whenComplete((ch, ex) -> Bukkit.getScheduler().runTask(this.plugin, () -> {
                        j.loading.remove(k);
                        if (ex != null) {
                            this.plugin.getLogger().warning(where() + "-Ort " + j.plan.id() + ": Chunk " + cx + "/" + cz + " lädt nicht: " + ex);
                            return;
                        }
                        if (this.jobs.get(j.plan.id()) == j && j.tickets.add(k)) w.addPluginChunkTicket(cx, cz, this.plugin);
                    }));
                }
                if (all) j.stage = 1;
            }
            case 1 -> {                                                   // vor dem Plugin erzeugte Chunks nachbauen
                if (j.cursor < j.todo.size()) {
                    long[] c = j.todo.get(j.cursor++);
                    int cx = (int) c[0], cz = (int) c[1];
                    long k = WorldgenPlan.chunkKey(cx, cz);
                    if (!j.plan.builtChunks.contains(k) && j.plan.touches(cx, cz)) {
                        if (this.overworld && playerBuilt(j.plan, cx, cz)) {
                            j.lateSkipped++;
                            this.lateSkipped++;
                            this.plugin.getLogger().warning(where() + "-Ort " + j.plan.id() + ": Chunk " + cx + "/" + cz
                                    + " stand schon vorher und enthält Gebautes – dort wird nichts verändert.");
                        } else {
                            this.planner.build(j.plan, new BlockCanvas.InWorld(w), cx, cz);
                            j.lateBuilt++;
                        }
                        j.plan.builtChunks.add(k);
                    }
                }
                if (j.cursor >= j.todo.size()) {
                    j.stage = 2;
                    j.cursor = 0;
                    this.planner.markDirty();
                }
            }
            case 2 -> {                                                   // Features der Nachbarchunks im Bau entfernen
                if (clean(j) && (this.overworld || netherSurround(j))) {
                    j.stage = 3;
                    j.cursor = 0;
                }
            }
            case 3 -> {                                                   // angeschnittene Baeume (Nether: Riesenpilze) ganz weg
                if (this.overworld ? trees(j) : netherTrees(j)) j.stage = 4;
            }
            default -> {
                register(j);
                for (long k : j.tickets) w.removePluginChunkTicket((int) (k >> 32), (int) k, this.plugin);
                this.jobs.remove(j.plan.id());
            }
        }
    }

    /**
     * 0.35: Steht in diesem (vor dem Plugin erzeugten) Chunk etwas Gebautes im Bereich des Ortes, auf Ortshoehe? Dann
     * hat dort vermutlich ein Spieler gebaut, und der Chunk bleibt, wie er ist.
     */
    private boolean playerBuilt(WorldgenPlan p, int cx, int cz) {
        int n = 0;
        for (int x = cx << 4; x < (cx << 4) + 16; x++) {
            for (int z = cz << 4; z < (cz << 4) + 16; z++) {
                if (p.outside(x, z) > p.margin) continue;
                for (int y = p.floor - 3; y <= p.floor + 24; y++) {
                    if (Ground.isBuilt(this.world.getBlockAt(x, y, z).getType()) && ++n > 6) return true;
                }
            }
        }
        return false;
    }

    /** Was nach dem eigenen Chunk im Nether noch hineingewachsen sein kann (Pilze, Ranken, Glowstone, Feuer, Lava). */
    private static final Set<Material> FEATURES = EnumSet.of(Material.CRIMSON_STEM, Material.WARPED_STEM, Material.CRIMSON_HYPHAE,
            Material.WARPED_HYPHAE, Material.NETHER_WART_BLOCK, Material.WARPED_WART_BLOCK, Material.SHROOMLIGHT,
            Material.WEEPING_VINES, Material.WEEPING_VINES_PLANT, Material.TWISTING_VINES, Material.TWISTING_VINES_PLANT,
            Material.GLOWSTONE, Material.FIRE, Material.SOUL_FIRE, Material.LAVA, Material.MAGMA_BLOCK, Material.CRIMSON_FUNGUS,
            Material.WARPED_FUNGUS, Material.CRIMSON_ROOTS, Material.WARPED_ROOTS, Material.NETHER_SPROUTS);

    /** Luft der Vorlage, in der jetzt etwas Hineingewachsenes steht, wieder frei machen. In Scheiben, true = fertig. */
    private boolean clean(Job j) {
        WorldgenPlan p = j.plan;
        int mainCols = p.template.sizeX * p.template.sizeZ;
        int annexCols = p.annexTemplate == null ? 0 : p.annexTemplate.sizeX * p.annexTemplate.sizeZ;
        int budget = 64;                                                  // Saeulen je Schritt
        for (; j.cursor < mainCols + annexCols && budget > 0; j.cursor++, budget--) {
            boolean annex = j.cursor >= mainCols;
            StructureTemplate t = annex ? p.annexTemplate : p.template;
            Placement pl = annex ? p.annexPlacement : p.placement;
            TemplateIndex ix = annex ? p.annexIndex : p.index;
            int i = annex ? j.cursor - mainCols : j.cursor;
            int lx = i / t.sizeZ, lz = i % t.sizeZ;
            int[] xz = pl.world(lx, lz);
            for (int ly = 0; ly < t.sizeY; ly++) {
                StructureTemplate.Cell c = ix.at(lx, ly, lz);
                if (c == null || c.data() != null) continue;
                int y = annex ? pl.oy() + ly : p.realY(pl.oy() + ly);   // 0.41: kopfueber gespiegelt
                if (!this.overworld && Ground.isProtectedNether(y)) continue;
                Block b = this.world.getBlockAt(xz[0], y, xz[1]);
                Material m = b.getType();
                if (m.isAir()) continue;
                if (!this.overworld) {
                    if (FEATURES.contains(m)) {
                        b.setType(Material.AIR, false);
                        j.cleaned++;
                    }
                    continue;
                }
                boolean wildLeaf = Ground.isLeaves(m) && Ground.isWildLeaves(b);
                boolean tree = Ground.isLog(m) || Ground.isHugeMushroom(m) || wildLeaf;
                boolean liquid = m == Material.WATER || m == Material.LAVA || m == Material.BUBBLE_COLUMN;
                if (tree && ly > t.floorBlockY && !t.inCore(lx, lz)) continue;   // Baum neben dem Gebaeude darf bleiben
                if (!tree && !liquid) continue;
                if (wildLeaf) p.clearedLeaves.add(TreeCleaner.key(b));
                else if (tree) p.treeSeeds.add(TreeCleaner.key(b));
                b.setType(Material.AIR, false);
                j.cleaned++;
            }
        }
        return j.cursor >= mainCols + annexCols;
    }

    // ------------------------------------------------------------------ 0.99: Nether, rund um den Ort

    /** So weit (Bloecke) ueber die Flaeche des Ortes hinaus wird Lava gesucht (Nether-Lava fliesst bis 8 weit). */
    private static final int LAVA_RING = 10;

    /**
     * 0.99 (Nether): Saeule fuer Saeule ueber die ganze Flaeche des Ortes (samt Rand):
     * <ul>
     *   <li><b>Lava:</b> Quellen ueber Ortshoehe, die frei liegen (Luft oder fliessende Lava daneben), werden Gestein,
     *       fliessende Lava verschwindet. Lavaquellen und -faelle der Nachbarchunks entstehen erst nach dem eigenen Chunk
     *       und liefen sonst in die Festung. Lavaseen unter dem Ort bleiben.</li>
     *   <li><b>Riesenpilze:</b> Stiele und Hut-Bloecke im Bereich werden gemerkt; Stufe 3 entfernt die Pilze dann ganz
     *       (vorher standen angeschnittene Pilze am Rand).</li>
     * </ul>
     * In Scheiben, true = fertig.
     */
    private boolean netherSurround(Job j) {
        WorldgenPlan p = j.plan;
        int x0 = p.bounds[0] - LAVA_RING, z0 = p.bounds[1] - LAVA_RING, x1 = p.bounds[2] + LAVA_RING, z1 = p.bounds[3] + LAVA_RING;
        int width = x1 - x0 + 1, total = width * (z1 - z0 + 1);
        if (j.surround == null) {
            j.surround = new ArrayList<>();
            j.surroundCursor = 0;
        }
        // Lava ab hier aufwaerts: aufrecht ueber dem Boden, kopfueber ab knapp unter der untersten Spitze
        int lavaMin = p.flipped ? Math.max(33, p.realY(p.placement.oy() + p.template.sizeY - 1) - 12) : p.floor + 1;
        NetherPalette pal = p.palette();
        java.util.SplittableRandom r = new java.util.SplittableRandom(p.data.seed ^ 0x99L);
        int budget = 48;
        for (; j.surroundCursor < total && budget > 0; j.surroundCursor++, budget--) {
            int x = x0 + j.surroundCursor % width, z = z0 + j.surroundCursor / width;
            if (!this.world.isChunkLoaded(x >> 4, z >> 4)) continue;
            boolean inBounds = x >= p.bounds[0] && x <= p.bounds[2] && z >= p.bounds[1] && z <= p.bounds[3];
            for (int y = Math.max(Ground.NETHER_BOTTOM, 30); y <= Ground.NETHER_TOP; y++) {   // darunter: Lavasee
                Block b = this.world.getBlockAt(x, y, z);
                Material m = b.getType();
                if (m == Material.LAVA) {
                    if (y < lavaMin) continue;
                    if (b.getBlockData() instanceof org.bukkit.block.data.Levelled lv && lv.getLevel() > 0) {
                        b.setType(Material.AIR, false);                  // fliessend: Quelle wird gleich versiegelt
                        j.lava++;
                    } else if (exposed(b)) {
                        b.setType(pal.ground(r), false);
                        j.lava++;
                    }
                    continue;
                }
                if (inBounds && isFungus(m)) j.surround.add(b);
            }
        }
        return j.surroundCursor >= total;
    }

    /** Liegt die Lavaquelle frei (Luft oder fliessende Lava an einer Seite oder darunter)? */
    private boolean exposed(Block b) {
        for (BlockFace f : new BlockFace[] {BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block n = b.getRelative(f);
            if (!this.world.isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue;
            Material m = n.getType();
            if (m.isAir() || m == Material.FIRE || m == Material.SOUL_FIRE) return true;
            if (m == Material.LAVA && n.getBlockData() instanceof org.bukkit.block.data.Levelled lv && lv.getLevel() > 0) return true;
        }
        return false;
    }

    private static boolean isFungus(Material m) {
        return m == Material.CRIMSON_STEM || m == Material.WARPED_STEM || m == Material.CRIMSON_HYPHAE || m == Material.WARPED_HYPHAE
                || m == Material.NETHER_WART_BLOCK || m == Material.WARPED_WART_BLOCK || m == Material.SHROOMLIGHT;
    }

    /** 0.99 (Nether): Riesenpilze im Bereich des Ortes ganz entfernen (mit Hut und Ranken). True = fertig. */
    private boolean netherTrees(Job j) {
        WorldgenPlan p = j.plan;
        if (j.cleaner == null) {
            Placement pl = p.realPlacement();
            Set<Long> own = new HashSet<>();                              // Holz und Warzen der Vorlage gehoeren zum Bau
            for (StructureTemplate.Cell c : p.template.cells) {
                if (c.data() == null) continue;
                Material m = c.data().getMaterial();
                if (Ground.isLog(m) || Ground.isLeaves(m) || Ground.isHugeMushroom(m)) {
                    own.add(TreeCleaner.key(pl.block(this.world, new Layout.Vec(c.x(), c.y(), c.z()))));
                }
            }
            List<Block> seeds = new ArrayList<>();
            for (Block b : j.surround) if (!own.contains(TreeCleaner.key(b))) seeds.add(b);
            j.surround = null;
            j.wood = own;
            // Stufe 2 (Baeume ohne Halt im Bereich) nur ueber der Flaeche selbst
            j.cleaner = new TreeCleaner(seeds, own, p.bounds.clone(), 30, Ground.NETHER_TOP);
        }
        if (!j.cleaner.step(this.world)) return false;
        j.trees = j.cleaner.trees();
        return true;
    }

    /** Oberwelt: Baeume, die der Bau angeschnitten hat, ganz entfernen (und Laub ohne Stamm). True = fertig. */
    private boolean trees(Job j) {
        WorldgenPlan p = j.plan;
        if (j.cleaner == null) {
            j.wood = TreeCleaner.woodOf(this.world, p.template, p.placement);
            if (p.annexTemplate != null) j.wood.addAll(TreeCleaner.woodOf(this.world, p.annexTemplate, p.annexPlacement));
            List<Block> seeds = new ArrayList<>(), leaves = new ArrayList<>();
            for (long k : p.treeSeeds) seeds.add(block(k));
            for (long k : p.clearedLeaves) leaves.add(block(k));
            int fillDepth = p.type == SiteType.MONASTERY ? 26 : 8;
            j.cleaner = new TreeCleaner(seeds, leaves, j.wood, p.bounds.clone(), p.floor - fillDepth,
                    p.floor + (p.type == SiteType.MONASTERY ? 112 : 48));
        }
        if (!j.cleaner.step(this.world)) return false;
        j.trees = j.cleaner.trees();
        j.leaves = j.cleaner.leaves();
        return true;
    }

    private Block block(long k) {
        int x = (int) (((k & 0x3FFFFFFL) << 38) >> 38);
        int z = (int) ((((k >>> 26) & 0x3FFFFFFL) << 38) >> 38);
        int y = (int) ((((k >>> 52) & 0xFFFL) << 52) >> 52);
        return this.world.getBlockAt(x, y, z);
    }

    private Site newSite(String id, SiteType type, int variant, Placement pl, PlanOverlay o) {
        SiteData d = new SiteData();
        if (o != null && !o.mazeChests.isEmpty()) {
            d.mazeSeed = o.mazeSeed;
            d.mazeLoops = o.mazeLoops;
            d.mazeChests = new ArrayList<>(o.mazeChests);
        }
        if (o != null && !o.villageChests.isEmpty()) {                    // 0.54 (SH20): Truhen im Nether-Dorf
            if (d.mazeChests == null) d.mazeChests = new ArrayList<>();
            d.mazeChests.addAll(o.villageChests);
        }
        d.id = id;
        d.type = type.name();
        d.world = this.world.getUID().toString();
        d.ox = pl.ox();
        d.oy = pl.oy();
        d.oz = pl.oz();
        d.rot = pl.rot();
        d.flip = pl.flip();                                               // 0.41: kopfueber an der Decke
        d.variant = variant;
        d.layoutVersion = SiteManager.GRAVEYARD_LAYOUT_VERSION;
        d.lastRefill = this.world.getFullTime();
        d.terrainDone = true;
        d.drained = true;
        d.treesCleared = this.overworld;                                 // Baeume sind schon aufgeraeumt
        Site s = this.sites.newSite(type, d);
        s.refill(this.world);
        return s;
    }

    private void register(Job j) {
        WorldgenPlan p = j.plan;
        if (this.sites.site(p.id()) == null) {
            PlanOverlay o = p.type == SiteType.MONASTERY && p.layout != null && p.layout.maze != null || p.villageRect != null ? p.overlay() : null;
            Site s = newSite(p.id(), p.type, p.data.variant, p.realPlacement(), o);
            int statues = 0;
            Site g = null;
            if (p.annexTemplate != null) {
                s.data.annex = "graveyard_annex_" + p.id();
                g = this.sites.site(s.data.annex);
                if (g == null) g = newSite(s.data.annex, SiteType.GRAVEYARD, p.data.annexVariant, p.annexPlacement, null);
                this.sites.afterAnnex(s, g);
                this.sites.markDirty();
            }
            if (this.overworld) {
                Set<Long> wood = j.wood == null ? new HashSet<>() : j.wood;
                if (p.type == SiteType.CHURCH) statues += SiteConfig.clearInside(this.world, s, wood);
                statues += SiteConfig.clearStatues(this.world, s, wood);
                if (g != null) statues += SiteConfig.clearStatues(this.world, g, wood);
            }
            Block h = s.heart();
            this.plugin.getLogger().info("Neuer Ort: " + p.type.displayName() + (p.flipped ? " kopfüber" : "") + " (" + where() + ") bei " + h.getX() + " " + h.getY() + " " + h.getZ()
                    + " (Drehung " + p.placement.rot() * 90 + "°, " + p.data.note + ", " + p.builtChunks.size() + " Chunks"
                    + (j.lateBuilt > 0 ? ", davon " + j.lateBuilt + " nachgebaut" : "")
                    + (j.lateSkipped > 0 ? ", " + j.lateSkipped + " mit Gebautem ausgelassen" : "")
                    + (g != null ? ", Friedhof Variante " + p.data.annexVariant : "")
                    + (j.cleaned > 0 ? ", " + j.cleaned + " hineingewachsene Blöcke entfernt" : "")
                    + (j.lava > 0 ? ", " + j.lava + " Lavablöcke gesichert" : "")
                    + (j.trees + statues > 0 ? ", " + (j.trees + statues) + " Bäume" : "")
                    + ", " + Math.round((System.currentTimeMillis() - j.started) / 100.0) / 10.0 + " s)");
        }
        p.data.state = "REGISTERED";
        p.data.trees = null;                                             // Baumreste sind erledigt
        p.data.leaves = null;
        p.treeSeeds.clear();
        p.clearedLeaves.clear();
        this.registered.add(p.id());
        this.planner.markDirty();
        if (this.overworld) ((OverworldPlanner) this.planner).others(boxes());
    }

    public void shutdown() {
        for (Job j : this.jobs.values()) {
            for (long k : j.tickets) this.world.removePluginChunkTicket((int) (k >> 32), (int) k, this.plugin);
        }
        this.planner.save();
    }

    // =====================================================================
    // Ortssuche, Teleport, Befehle
    // =====================================================================

    /** Suchweite (Nether-Bloecke) im Nether. */
    public static final int RADIUS = 2400;

    /** Bezugspunkt in dieser Welt fuer einen Spieler irgendwo (Nether: x/8, Oberwelt: x*8), oder null. */
    public double[] origin(Location from) {
        Realm r = Realm.of(from.getWorld());
        if (r == this.realm) return new double[] {from.getX(), from.getZ()};
        if (this.overworld && r == Realm.NETHER) return new double[] {from.getX() * 8, from.getZ() * 8};
        if (!this.overworld && r == Realm.OVERWORLD) return new double[] {from.getX() / 8, from.getZ() / 8};
        return null;
    }

    /** Naechster Ort dieses Typs um (x, z). */
    WorldgenPlan nearest(SiteType t, double x, double z) {
        return this.planner.nearest(t, x, z, this.radius);
    }

    /** Herz des geplanten Ortes (Weltkoordinaten), auch wenn er noch nicht erzeugt ist. */
    static int[] heart(WorldgenPlan p) {
        Layout.Vec h = p.layout.heart;
        int[] xz = p.placement.world(h.x(), h.z());
        return new int[] {xz[0], p.realY(p.placement.oy() + h.y()), xz[1]};
    }

    /** Ankunftspunkt vor dem Eingang. */
    Location entry(WorldgenPlan p) {
        int[] e = p.data.entry;
        if (p.flipped) {                                                  // 0.41: unter der Tuer, an der Decke haengend
            int x = e == null ? p.centerX() : e[0], z = e == null ? p.centerZ() : e[2];
            return new Location(this.world, x + 0.5, p.realFloor() - 3, z + 0.5, e != null && e.length > 3 ? e[3] : 0, 0);
        }
        if (e == null) return new Location(this.world, p.centerX() + 0.5, p.floor + 1, p.centerZ() + 0.5);
        return new Location(this.world, e[0] + 0.5, e[1], e[2] + 0.5, e.length > 3 ? e[3] : 0, 0);
    }

    /**
     * 0.41: Unter einer Kopfueber-Kirche den Boden suchen (fester Block, zwei Bloecke Luft darueber, keine Lava), von der
     * Decke abwaerts, auch im Umkreis. Null, wenn darunter nur Lava oder Abgrund ist.
     */
    private Location groundBelow(Location from) {
        int top = from.getBlockY();
        for (int r = 0; r <= 12; r += 2) {
            for (int i = 0; i < Math.max(1, r * 4); i++) {
                double a = r == 0 ? 0 : i * Math.PI * 2 / (r * 4);
                int x = from.getBlockX() + (int) Math.round(Math.cos(a) * r), z = from.getBlockZ() + (int) Math.round(Math.sin(a) * r);
                for (int y = top; y > Ground.NETHER_BOTTOM; y--) {
                    Block b = this.world.getBlockAt(x, y, z);
                    Material m = b.getType();
                    if (m.isAir() || b.isPassable() && m != Material.LAVA) continue;
                    if (m == Material.LAVA || m == Material.MAGMA_BLOCK || m == Material.FIRE || m == Material.SOUL_FIRE) break;
                    if (!m.isSolid()) break;
                    if (!b.getRelative(0, 1, 0).isPassable() || !b.getRelative(0, 2, 0).isPassable()) break;
                    if (y >= top - 1) break;                               // Fels direkt unter der Decke: weiter suchen
                    return new Location(this.world, x + 0.5, y + 1, z + 0.5, from.getYaw(), 0);
                }
            }
        }
        return null;
    }

    /** Fuer SiteLocator: Treffer mit genauer Hoehe (aus dem Plan). */
    SiteLocator.Hit hit(SiteType t, double x, double z, int max) {
        WorldgenPlan p = this.planner.nearest(t, x, z, max);
        if (p == null) return null;
        Site s = this.sites.site(p.id());
        int[] h = heart(p);
        return new SiteLocator.Hit(t, h[0], h[1], h[2], s != null, s);
    }

    /** /fr nether tp <typ>, /fr tp <typ>: direkt vor den naechsten Ort dieser Welt. */
    public String teleport(Player pl, SiteType t) {
        return teleport(pl, t, null);
    }

    /** 0.41: {@code flip} true = naechste Kopfueber-Kirche, false = naechste am Boden, null = egal. */
    public String teleport(Player pl, SiteType t, Boolean flip) {
        double[] o = origin(pl.getLocation());
        if (o == null) return "Nur aus der Oberwelt oder dem Nether.";
        if (!this.planner.types().contains(t)) return t.displayName() + " entsteht hier (" + where() + ") nicht.";
        WorldgenPlan p = flip == null ? nearest(t, o[0], o[1])
                : this.planner.nearest(t, o[0], o[1], this.radius, q -> q.flipped == flip);
        if (p == null) return "Kein " + t.displayName() + (flip == null ? "" : flip ? " kopfüber" : " am Boden")
                + " im Umkreis von " + this.radius + " Blöcken (" + where() + ").";
        Location to = entry(p);
        boolean built = this.sites.site(p.id()) != null;
        this.world.getChunkAtAsync(to.getBlockX() >> 4, to.getBlockZ() >> 4, true).thenAccept(ch -> {
            if (p.flipped) {                                              // 0.41: Kirche haengt; auf den Boden darunter
                Location g = groundBelow(to);
                if (g != null) {
                    to.setX(g.getX());
                    to.setY(g.getY());
                    to.setZ(g.getZ());
                } else {
                    pl.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 400, 0));
                }
            }
            if (this.overworld) {                                         // Oberwelt: auf festen Boden, nicht in einen Baum
                int x = to.getBlockX(), z = to.getBlockZ(), y = to.getBlockY();
                boolean free = this.world.getBlockAt(x, y, z).isPassable() && this.world.getBlockAt(x, y + 1, z).isPassable()
                        && !this.world.getBlockAt(x, y - 1, z).isPassable();
                if (!free) to.setY(this.world.getHighestBlockYAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1);
            }
            pl.teleportAsync(to).thenAccept(ok -> {
                if (!ok) {
                    pl.sendMessage(Component.text("Teleport fehlgeschlagen.", NamedTextColor.RED));
                    return;
                }
                pl.sendMessage(Component.text(t.displayName() + " bei " + to.getBlockX() + " " + to.getBlockY() + " " + to.getBlockZ()
                        + (built ? "" : " – entsteht gerade mit den Chunks, Statuen und Truhen folgen in ein paar Sekunden."), NamedTextColor.GRAY));
            });
        });
        return null;
    }

    private String tpCommand() {
        return this.overworld ? "/fr tp " : "/fr nether tp ";
    }

    /** Zeile fuer locate und plan. */
    Component line(WorldgenPlan p, double fromX, double fromZ, boolean details) {
        int[] h = heart(p);
        Location e = entry(p);
        boolean built = this.sites.site(p.id()) != null;
        Job job = this.jobs.get(p.id());
        String state = built ? "angelegt" : p.builtChunks.isEmpty() ? "geplant" : "entsteht (" + p.builtChunks.size() + " Chunks"
                + (job != null ? ", Anlegen Stufe " + job.stage : ", noch nicht zum Anlegen vorgemerkt") + ")";
        String tp = "/execute in " + this.world.getKey().asString() + " run tp @s " + e.getBlockX() + " " + e.getBlockY() + " " + e.getBlockZ();
        String name = p.type.displayName() + (p.annexTemplate != null ? " mit Friedhof" : "");
        Component c = Component.text("- " + name + " ", NamedTextColor.GRAY)
                .append(Component.text("[" + h[0] + ", " + h[1] + ", " + h[2] + "]", NamedTextColor.GREEN)
                        .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand(tp))
                        .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Component.text("Klicken: Teleport vor den Eingang"))))
                .append(Component.text(" (" + Math.round(Math.hypot(h[0] - fromX, h[2] - fromZ)) + " Blöcke, "
                        + (p.flipped ? "kopfüber, Decke y " + p.realFloor() : "Boden y " + p.floor) + ", " + state + ")",
                        NamedTextColor.GRAY));
        if (details && p.data.note != null) c = c.append(Component.text(" – " + p.data.note, NamedTextColor.DARK_GRAY));
        return c;
    }

    /** Plaene im Umkreis (berechnet, naechste zuerst). */
    List<WorldgenPlan> around(double x, double z, int radius) {
        List<WorldgenPlan> out = new ArrayList<>();
        for (SiteType t : this.planner.types()) {
            WorldgenPlan p = this.planner.nearest(t, x, z, radius);
            if (p != null) out.add(p);
        }
        for (WorldgenPlan p : this.planner.known()) {
            if (out.contains(p)) continue;
            if (Math.hypot(p.centerX() - x, p.centerZ() - z) <= radius) out.add(p);
        }
        out.sort((a, b) -> Double.compare(Math.hypot(a.centerX() - x, a.centerZ() - z), Math.hypot(b.centerX() - x, b.centerZ() - z)));
        return out;
    }

    /** Plan hier anlegen und in der geladenen Welt bauen lassen (Test). */
    public String planHere(SiteType t, Location at) {
        return planHere(t, at, null);
    }

    /** 0.41: {@code flip} true = kopfueber erzwingen (an einer Decke in der Naehe), false = am Boden, null = wie gewuerfelt. */
    public String planHere(SiteType t, Location at, Boolean flip) {
        if (!this.planner.types().contains(t)) return t.displayName() + " entsteht hier (" + where() + ") nicht.";
        WorldgenPlan p = flip == null || !(this.planner instanceof NetherPlanner np) ? this.planner.manual(t, at.getBlockX(), at.getBlockZ())
                : np.manual(t, at.getBlockX(), at.getBlockZ(), flip);
        if (Boolean.TRUE.equals(flip) && p != null && !p.flipped) {
            return "Keine passende Höhlendecke in der Nähe (" + p.data.note + "). Geplant wurde nichts – woanders versuchen.";
        }
        if (p == null) return "Keine passende Stelle hier (zu steil oder im Wasser) – oder die Vorlage fehlt (Datapack aktiv?).";
        if (this.jobs.containsKey(p.id()) || this.sites.site(p.id()) != null) return "Steht schon oder entsteht gerade: " + p.id();
        this.jobs.put(p.id(), new Job(p));
        return t.displayName() + " geplant, " + (p.flipped ? "kopfüber an der Decke y " + p.realFloor() : "Boden y " + p.floor)
                + " (" + p.data.note + "). Wird jetzt gebaut; die Konsole meldet „Neuer Ort“.";
    }

    /** Naechster Ort mit Hoehe (sofort, aus dem Plan). */
    public Component locate(SiteType t, double x, double z) {
        if (!this.planner.types().contains(t)) return Component.text(t.displayName() + " entsteht hier (" + where() + ") nicht.", NamedTextColor.RED);
        WorldgenPlan p = nearest(t, x, z);
        if (p == null) return Component.text("Kein " + t.displayName() + " im Umkreis von " + this.radius + " Blöcken (" + where() + ").", NamedTextColor.RED);
        return line(p, x, z, false).append(Component.text("  Hinbringen: " + tpCommand() + t.id(), NamedTextColor.DARK_GRAY));
    }

    /** Zeilen fuer die Plaene im Umkreis. */
    public List<Component> planLines(double x, double z, int radius) {
        List<Component> out = new ArrayList<>();
        for (WorldgenPlan p : around(x, z, radius)) out.add(line(p, x, z, true));
        return out;
    }

    public String summary() {
        return where() + "-Orte über die Weltgenerierung: " + this.planner.known().size() + " Pläne berechnet, "
                + this.registered.size() + " angelegt, " + this.jobs.size() + " in Arbeit"
                + (this.lateSkipped > 0 ? ", " + this.lateSkipped + " alte Chunks mit Gebautem ausgelassen" : "")
                + ", Gelände " + (this.planner.terrainKnown() ? "aus dem Weltgenerator" : "unbekannt (feste Höhe)");
    }
}
