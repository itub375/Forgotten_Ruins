package de.patrick.forgottenruins.site;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.Tag;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.35: Gemeinsamer Teil der Planer fuer Nether und Oberwelt. Die Orte haengen am Strukturraster des Datapacks
 * (random_spread, wie im Weltgenerator aus dem Welt-Seed berechnet). Je Rasterzelle wird der Plan einmal berechnet
 * (threadsicher, auch auf Generierungs-Threads), gespeichert und danach nur noch nachgeschlagen.
 * <p>
 * Was je Welt anders ist (Platzwahl, Reichweite, Biome, Wichtigkeit bei Ueberschneidungen), legen die Unterklassen
 * fest: {@link NetherPlanner}, {@link OverworldPlanner}.
 */
abstract class RasterPlanner implements WorldgenPlanner {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    protected final JavaPlugin plugin;
    protected final SiteManager sites;
    final World world;
    protected final long seed;
    protected final BiomeProvider biomes;
    protected final Map<SiteType, SiteLocator.SpreadSet> sets = new EnumMap<>(SiteType.class);
    protected final Map<SiteType, Tag<Biome>> tags = new EnumMap<>(SiteType.class);
    protected final Map<SiteType, Layout> layouts = new EnumMap<>(SiteType.class);
    private final Map<Long, CompletableFuture<WorldgenPlan>> plans = new ConcurrentHashMap<>();
    /** Gespeicherte Eckdaten je Plan-Id (aus der Datei oder neu berechnet). */
    protected final Map<String, WorldgenPlan.Data> stored = new ConcurrentHashMap<>();
    /** Von Hand angelegte Plaene (Befehl), Id -> Plan. */
    protected final Map<String, WorldgenPlan> manual = new ConcurrentHashMap<>();
    private final Path file;
    protected final String prefix;
    protected volatile boolean dirty;

    RasterPlanner(JavaPlugin plugin, SiteManager sites, World world, String prefix) {
        this.plugin = plugin;
        this.sites = sites;
        this.world = world;
        this.seed = world.getSeed();
        this.biomes = world.vanillaBiomeProvider();
        this.prefix = prefix;
        this.file = plugin.getDataFolder().toPath().resolve(prefix + "_plans_" + world.getUID().toString().substring(0, 8) + ".json");
    }

    // =====================================================================
    // Was die Unterklassen festlegen
    // =====================================================================

    /** So weit (Chunks) kann ein Ort dieses Typs von seiner Rasterzelle aus reichen. */
    abstract int reachChunks(SiteType t);

    /** So weit (Bloecke) liegt die Mitte eines Plans hoechstens neben der Mitte seiner Rasterzelle. */
    abstract int searchRadius(SiteType t);

    /** Wichtigkeit bei Ueberschneidungen (groesser gewinnt). */
    abstract int rank(SiteType t);

    /** Darf an der Mitte dieser Rasterzelle ueberhaupt ein Ort entstehen (Biom, Wasser)? */
    abstract boolean siteOk(SiteType t, int bx, int bz);

    /** Stelle, Hoehe und Drehung waehlen (Eckdaten), oder null (keine passende Stelle). */
    abstract WorldgenPlan.Data place(SiteType t, String id, int rx, int rz, int bx, int bz, long seed);

    /** Plan aus gespeicherten Eckdaten aufbauen. Null, wenn die Vorlage fehlt. */
    abstract WorldgenPlan make(WorldgenPlan.Data d);

    /** 0.35: Darf dieser (noch nicht begonnene) Plan nicht entstehen, z. B. weil dort schon ein alter Ort steht? */
    boolean blocked(WorldgenPlan p) {
        return false;
    }

    /** Mindestabstand zwischen den Flaechen zweier Orte. */
    int gap() {
        return 8;
    }

    /** Nach dem Konstruktor der Unterklasse: gespeicherte Plaene einlesen. */
    protected void init() {
        load();
    }

    // =====================================================================
    // Abfragen
    // =====================================================================

    @Override
    public Collection<SiteType> types() {
        return this.sets.keySet();
    }

    @Override
    public List<WorldgenPlan> touching(int chunkX, int chunkZ) {
        List<WorldgenPlan> out = new ArrayList<>(2);
        for (Map.Entry<SiteType, SiteLocator.SpreadSet> e : this.sets.entrySet()) {
            SiteType t = e.getKey();
            SiteLocator.SpreadSet s = e.getValue();
            int rc = reachChunks(t);
            int rx0 = Math.floorDiv(chunkX - rc, s.spacing()), rx1 = Math.floorDiv(chunkX + rc, s.spacing());
            int rz0 = Math.floorDiv(chunkZ - rc, s.spacing()), rz1 = Math.floorDiv(chunkZ + rc, s.spacing());
            for (int rx = rx0; rx <= rx1; rx++) {
                for (int rz = rz0; rz <= rz1; rz++) {
                    int[] c = SiteLocator.chunkFor(this.seed, rx, rz, s);
                    if (Math.abs(c[0] - chunkX) > rc || Math.abs(c[1] - chunkZ) > rc) continue;
                    WorldgenPlan p = plan(t, rx, rz);
                    if (p != null && p.touches(chunkX, chunkZ)) out.add(p);
                }
            }
        }
        for (WorldgenPlan p : this.manual.values()) if (p.touches(chunkX, chunkZ)) out.add(p);
        return out;
    }

    /** Plan einer Rasterzelle, oder null (falsches Biom, Ausschlusszone, keine Stelle, Ueberschneidung). */
    WorldgenPlan plan(SiteType t, int rx, int rz) {
        long key = ((long) t.ordinal() << 58) | (((long) rx & 0x1FFFFFFFL) << 29) | ((long) rz & 0x1FFFFFFFL);
        CompletableFuture<WorldgenPlan> f = this.plans.get(key);
        if (f == null) {
            CompletableFuture<WorldgenPlan> mine = new CompletableFuture<>();
            f = this.plans.putIfAbsent(key, mine);
            if (f == null) {
                try {
                    mine.complete(compute(t, rx, rz));
                } catch (Throwable e) {
                    this.plugin.getLogger().warning("Plan " + t.id() + " " + rx + "/" + rz + " (" + this.prefix + ") fehlgeschlagen: " + e);
                    mine.complete(null);
                }
                return mine.join();
            }
        }
        return f.join();
    }

    @Override
    public WorldgenPlan nearest(SiteType t, double x, double z, int max) {
        return nearest(t, x, z, max, null);
    }

    /** 0.41: wie oben, nur Plaene, die {@code filter} erfuellen (null = alle). */
    public WorldgenPlan nearest(SiteType t, double x, double z, int max, java.util.function.Predicate<WorldgenPlan> filter) {
        SiteLocator.SpreadSet s = this.sets.get(t);
        WorldgenPlan best = null;
        double bestD = max;
        for (WorldgenPlan p : this.manual.values()) {
            if (p.type != t || filter != null && !filter.test(p)) continue;
            double d = Math.hypot(p.centerX() - x, p.centerZ() - z);
            if (d < bestD) { bestD = d; best = p; }
        }
        if (s == null) return best;
        int span = s.spacing() * 16;
        int r = (int) Math.ceil(max / (double) span) + 1;
        int rx0 = Math.floorDiv((int) Math.floor(x) >> 4, s.spacing()), rz0 = Math.floorDiv((int) Math.floor(z) >> 4, s.spacing());
        List<int[]> cells = new ArrayList<>();
        for (int i = rx0 - r; i <= rx0 + r; i++) {
            for (int j = rz0 - r; j <= rz0 + r; j++) {
                int[] c = SiteLocator.chunkFor(this.seed, i, j, s);
                double d = Math.hypot((c[0] << 4) + 8 - x, (c[1] << 4) + 8 - z);
                if (d <= max + 40) cells.add(new int[] {i, j, (int) d});
            }
        }
        cells.sort((a, b) -> Integer.compare(a[2], b[2]));
        for (int[] c : cells) {
            if (c[2] - searchRadius(t) - 2 > bestD) break;                    // Plan liegt hoechstens so weit neben der Zelle
            WorldgenPlan p = plan(t, c[0], c[1]);
            if (p == null || filter != null && !filter.test(p)) continue;
            double d = Math.hypot(p.centerX() - x, p.centerZ() - z);
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    @Override
    public List<WorldgenPlan> known() {
        List<WorldgenPlan> out = new ArrayList<>();
        for (CompletableFuture<WorldgenPlan> f : this.plans.values()) {
            WorldgenPlan p = f.getNow(null);
            if (p != null) out.add(p);
        }
        out.addAll(this.manual.values());
        return out;
    }

    @Override
    public WorldgenPlan manual(SiteType t, int x, int z) {
        String id = this.prefix + "_" + t.id() + "_hier_" + x + "_" + z;
        WorldgenPlan.Data d = this.stored.get(id);
        if (d == null) {
            d = place(t, id, x >> 4, z >> 4, x, z, mix(this.seed, t.ordinal() + 17, x, z));
            if (d == null) return null;
            this.stored.put(id, d);
            this.dirty = true;
        }
        WorldgenPlan p = make(d);
        if (p != null) this.manual.put(id, p);
        return p;
    }

    // =====================================================================
    // Berechnen
    // =====================================================================

    private WorldgenPlan compute(SiteType t, int rx, int rz) {
        SiteLocator.SpreadSet s = this.sets.get(t);
        int[] ch = SiteLocator.chunkFor(this.seed, rx, rz, s);
        if (s.exclusion() != null) {
            SiteLocator.SpreadSet other = this.sets.get(s.exclusion());
            if (other != null && SiteLocator.hasCandidateInRange(this.seed, other, ch[0], ch[1], s.exclusionChunks())) return null;
        }
        int bx = (ch[0] << 4) + 8, bz = (ch[1] << 4) + 8;
        if (!siteOk(t, bx, bz)) return null;
        String id = this.prefix + "_" + t.id() + "_" + rx + "_" + rz;
        WorldgenPlan.Data d = this.stored.get(id);
        if (d == null) {
            d = place(t, id, rx, rz, bx, bz, mix(this.seed, t.ordinal(), rx, rz));
            if (d == null) {                                                  // keine Stelle: merken, nicht neu suchen
                d = new WorldgenPlan.Data();
                d.id = id;
                d.type = t.name();
                d.state = "NONE";
            }
            this.stored.put(id, d);
            this.dirty = true;
        }
        if ("NONE".equals(d.state)) return null;
        WorldgenPlan p = make(d);
        if (p == null) return null;
        if (p.builtChunks.isEmpty() && blocked(p)) return null;               // 0.35: steht dort schon ein Ort
        // 0.99: von Hand angelegte Orte (Testbefehl) zaehlen auch. Vorher konnte ein Altar mitten in einer so angelegten
        // Festung entstehen.
        if (p.builtChunks.isEmpty()) {
            for (WorldgenPlan o : this.manual.values()) {
                if (o.overlaps(p, gap())) return null;
            }
        }
        // wichtigere Orte in der Naehe: beruehrt dieser sie, entfaellt er
        for (SiteType h : this.sets.keySet()) {
            if (rank(h) <= rank(t)) continue;
            SiteLocator.SpreadSet hs = this.sets.get(h);
            int rc = reachChunks(h) + reachChunks(t);
            int cx = (p.centerX() >> 4), cz = (p.centerZ() >> 4);
            for (int i = Math.floorDiv(cx - rc, hs.spacing()); i <= Math.floorDiv(cx + rc, hs.spacing()); i++) {
                for (int j = Math.floorDiv(cz - rc, hs.spacing()); j <= Math.floorDiv(cz + rc, hs.spacing()); j++) {
                    WorldgenPlan o = plan(h, i, j);
                    if (o != null && p.overlaps(o, gap())) return null;
                }
            }
        }
        return p;
    }

    /** Biom der Rasterzelle passt zum Ortstyp (Tag aus dem Datapack, auf Hoehe {@code y})? */
    protected boolean biomeOk(SiteType t, int x, int z, int... ys) {
        Tag<Biome> tag = this.tags.get(t);
        if (tag == null) return true;
        for (int y : ys) {
            Biome b = this.biomes.getBiome(this.world, x, y, z);
            if (b != null && tag.contains(TypedKey.create(RegistryKey.BIOME, b.getKey()))) return true;
        }
        return false;
    }

    static long mix(long seed, int a, int b, int c) {
        long h = seed * 0x9E3779B97F4A7C15L + a * 0xBF58476D1CE4E5B9L + b * 0x94D049BB133111EBL + c * 0xD6E8FEB86659FD93L;
        h ^= h >>> 31;
        h *= 0x7FB5D329728EA185L;
        h ^= h >>> 27;
        return h == 0 ? 1 : h;
    }

    // =====================================================================
    // Speichern
    // =====================================================================

    private void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            List<WorldgenPlan.Data> list = GSON.fromJson(r, new TypeToken<List<WorldgenPlan.Data>>() {}.getType());
            if (list == null) return;
            for (WorldgenPlan.Data d : list) {
                if (d.id == null) continue;
                this.stored.put(d.id, d);
                if (d.id.contains("_hier_") && !"NONE".equals(d.state)) {
                    WorldgenPlan p = make(d);
                    if (p != null) this.manual.put(d.id, p);
                }
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning(this.file.getFileName() + " konnte nicht gelesen werden: " + e.getMessage());
        }
    }

    @Override
    public void markDirty() {
        this.dirty = true;
    }

    /** Gebaute Chunks und Baumreste in die Eckdaten uebernehmen und speichern (Hauptthread). */
    @Override
    public void save() {
        for (WorldgenPlan p : known()) {
            long[] now = p.builtChunks.stream().mapToLong(Long::longValue).toArray();
            if (p.data.built == null || p.data.built.length != now.length) {
                p.data.built = now;
                this.dirty = true;
            }
            if (p.overworld && !"REGISTERED".equals(p.data.state)) {
                long[] t = p.treeSeeds.stream().mapToLong(Long::longValue).toArray();
                long[] l = p.clearedLeaves.stream().mapToLong(Long::longValue).toArray();
                if (p.data.trees == null || p.data.trees.length != t.length || p.data.leaves == null || p.data.leaves.length != l.length) {
                    p.data.trees = t;
                    p.data.leaves = l;
                    this.dirty = true;
                }
            }
        }
        if (!this.dirty) return;
        this.dirty = false;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling(this.file.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(new ArrayList<>(this.stored.values()), w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            this.dirty = true;
            this.plugin.getLogger().warning(this.file.getFileName() + " konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
