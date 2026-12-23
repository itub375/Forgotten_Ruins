package de.patrick.forgottenruins.site;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.AsyncStructureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roadmap S1: Das Plugin setzt Kirchen, Friedhoefe und Altaere selbst.
 * <p>
 * Der Weltgenerator entscheidet weiter, <i>ungefaehr wo</i> ein Ort entsteht (Abstaende, Biome, /locate und
 * Entdeckerkarten funktionieren wie bisher). Bauen darf er aber nicht mehr: Das Ereignis wird abgefangen und der Ort
 * als Plan gespeichert ({@code plans.json}). Ist ein Spieler in der Naehe, laedt das Plugin die Umgebung, sucht im
 * Umkreis die flachste Stelle ({@link SiteSearch}), formt das Gelaende ({@link TerrainShaper}), setzt die Vorlage
 * ({@link TemplatePlacer}) und raeumt Baeume auf ({@link TreeCleaner}). Findet sich keine passende Stelle (zu steil,
 * Wasser), entsteht dort nichts.
 * <p>
 * Ueber denselben Ablauf laufen auch angebaute Friedhoefe, {@code /fr graveyard} und die Nachbesserung alter Orte.
 */
public final class SitePlanner implements Listener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Ein abgefangener Ort des Weltgenerators. */
    static final class Plan {
        String id;
        String type;
        String world;
        int cx, cz;
        /** PENDING, BUILDING, BUILT, REJECTED */
        String state = "PENDING";
        String note;
        long created;
        transient long requestedAt;
        transient boolean loading;
        transient Set<Long> tickets;
        /** Chunks, deren Laden gerade laeuft. */
        transient Set<Long> requested;
        /** 0.30.1: von der Nether-Ortssuche angefordert, wird auch ohne Spieler in der Naehe gebaut. */
        transient boolean forced;
    }

    private record Spawn(SiteType type, UUID world, BoundingBox box) {}

    private final JavaPlugin plugin;
    private final SiteManager sites;
    private final Path file;
    private final Map<String, Plan> plans = new LinkedHashMap<>();
    private final ConcurrentLinkedQueue<Spawn> incoming = new ConcurrentLinkedQueue<>();
    private final ArrayDeque<SiteBuilder> jobs = new ArrayDeque<>();
    private final Set<String> queuedReshape = new HashSet<>();
    private SiteBuilder current;
    private boolean dirty;
    private int age;

    // Einstellungen (config.yml, structures)
    private final boolean enabled;
    private final int playerRange;
    /** 0.32: Orte sofort bauen, sobald der Weltgenerator sie vorschlaegt, nicht erst wenn ein Spieler da ist. */
    private final boolean prebuild;
    private final Map<SiteType, SiteSearch.Settings> search = new java.util.EnumMap<>(SiteType.class);
    /**
     * 0.33 (NE3): eigene Suche im Nether (nur Kloster). Jede Nether-Saeule kostet viel mehr als in der Oberwelt (Boden
     * unter der Decke suchen, je Hoehlenebene), bei 110 × 112 Bloecken also groeberes Raster und kleinerer Umkreis.
     */
    private final Map<SiteType, SiteSearch.Settings> netherSearch = new java.util.EnumMap<>(SiteType.class);
    private final Map<SiteType, int[]> margins = new java.util.EnumMap<>(SiteType.class);
    /** 0.24: Stuetzmauer am Kloster (ab so viel Gefaelle, hoechstens so hoch; min 0 = aus). */
    private int wallMin, wallMax;
    /** 0.24.1: Hoehlen unter dem Kloster bis so tief unter den tiefsten Keller fuellen. */
    private int caveDepth;

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public SitePlanner(JavaPlugin plugin, SiteManager sites) {
        this.plugin = plugin;
        this.sites = sites;
        this.file = plugin.getDataFolder().toPath().resolve("plans.json");
        FileConfiguration c = plugin.getConfig();
        this.enabled = c.getBoolean("structures.plugin-placement", true);
        this.playerRange = c.getInt("structures.player-range", 192);
        this.prebuild = c.getBoolean("structures.prebuild", true);
        for (SiteType t : SiteType.values()) {
            String k = "structures." + t.name().toLowerCase() + ".";
            int[] def = switch (t) {           // Suchradius, Spanne, Rand min, Rand max
                case CHURCH -> new int[] {24, 12, 5, 20};
                case GRAVEYARD -> new int[] {24, 10, 4, 14};
                case SHRINE -> new int[] {20, 8, 3, 10};
                case MONASTERY -> new int[] {32, 14, 6, 24};             // KO4: grosse, flache Flaeche
            };
            if (t == SiteType.MONASTERY) {
                // 0.24 (Schritt 4): Kloster hoeher auf einen Sockel, Kueste erlaubt, Wasser in der Flaeche wird aufgefuellt
                boolean coast = c.getBoolean(k + "coast", true);
                int radius = c.getInt(k + "search-radius", 40);
                double range = c.getDouble(k + "max-height-range", 16);
                if (radius == 32 && range == 14) {                     // noch die alten Standardwerte aus 0.22/0.23
                    radius = 40;
                    range = 16;
                }
                this.search.put(t, new SiteSearch.Settings(radius, 4, range, clamp(c.getDouble(k + "floor-percentile", 0.75), 0, 1), 3,
                        c.getInt(k + "raise", 1), coast ? clamp(c.getDouble(k + "max-water-share", 0.35), 0, 0.9) : 0,
                        c.getInt(k + "max-fill-depth", 24)));
                this.netherSearch.put(t, new SiteSearch.Settings(Math.max(8, c.getInt(k + "nether-search-radius", 36)),
                        Math.max(2, c.getInt(k + "nether-search-step", 6)), range, clamp(c.getDouble(k + "floor-percentile", 0.75), 0, 1), 3,
                        c.getInt(k + "raise", 1), coast ? clamp(c.getDouble(k + "max-water-share", 0.35), 0, 0.9) : 0,
                        c.getInt(k + "max-fill-depth", 24)));
                this.wallMin = c.getInt(k + "retaining-wall-min", 5);
                this.wallMax = c.getInt(k + "retaining-wall-max", 10);
                this.caveDepth = c.getInt(k + "cave-fill-depth", 12);
            } else if (t == SiteType.CHURCH && c.getBoolean(k + "coast", true)) {
                // 0.32: Kirche am Wasser (im Nether an der Lava) wie das Kloster: Anteil im Wasser erlaubt, aufgefuellt,
                // Unterbau und Stuetzmauer
                this.search.put(t, new SiteSearch.Settings(c.getInt(k + "search-radius", def[0]), 4,
                        c.getDouble(k + "max-height-range", def[1]), 0.5, 3, c.getInt(k + "raise", 0),
                        clamp(c.getDouble(k + "max-water-share", 0.35), 0, 0.9), c.getInt(k + "max-fill-depth", 16)));
            } else {
                this.search.put(t, new SiteSearch.Settings(c.getInt(k + "search-radius", def[0]), 4,
                        c.getDouble(k + "max-height-range", def[1]), t == SiteType.SHRINE ? 0.3 : 0.5, 3));
            }
            this.margins.put(t, new int[] {c.getInt(k + "terrain-margin-min", def[2]), c.getInt(k + "terrain-margin-max", def[3])});
        }
        load();
    }

    public boolean enabled() {
        return this.enabled;
    }

    /** 0.35: Einstellungen fuer die Oberwelt-Planung mit der Weltgenerierung ({@link OverworldPlanner}). */
    SiteSearch.Settings overworldSettings(SiteType type) {
        return this.search.get(type);
    }

    int[] margins(SiteType type) {
        return this.margins.get(type);
    }

    int wallMin() {
        return this.wallMin;
    }

    int wallMax() {
        return this.wallMax;
    }

    int caveDepth() {
        return this.caveDepth;
    }

    /** 0.33: Sucheinstellungen je Ortstyp und Welt (im Nether fuer das Kloster eigene). */
    private SiteSearch.Settings settings(SiteType type, boolean nether) {
        SiteSearch.Settings n = nether ? this.netherSearch.get(type) : null;
        return n != null ? n : this.search.get(type);
    }

    // =====================================================================
    // Weltgenerator abfangen (laeuft auf einem Generierungs-Thread)
    // =====================================================================

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStructure(AsyncStructureSpawnEvent event) {
        boolean worldgen = this.sites.worldgen(event.getWorld());          // 0.34/0.35: Orte entstehen mit den Chunks
        if (!this.enabled && !worldgen) return;
        NamespacedKey key = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getKey(event.getStructure());
        if (key == null) return;
        SiteType type = SiteType.byKey(key);                               // 0.30: auch die Nether-Raster
        if (type == null) return;
        event.setCancelled(true);                                          // nicht bauen: das macht das Plugin
        if (worldgen) return;
        this.incoming.add(new Spawn(type, event.getWorld().getUID(), event.getBoundingBox()));
    }

    // =====================================================================
    // Tick
    // =====================================================================

    public void tick() {
        this.age++;
        for (Spawn s; (s = this.incoming.poll()) != null; ) accept(s);
        if (this.current != null) {
            if (this.current.tick()) this.current = null;
        } else if (!this.jobs.isEmpty()) {
            this.current = this.jobs.poll();
        }
        if (this.age % 20 == 0) processPlans();
        if (this.age % 1200 == 0) save();
    }

    private void accept(Spawn s) {
        int minX = (int) Math.floor(s.box().getMinX()), minZ = (int) Math.floor(s.box().getMinZ());
        String id = s.type().name().toLowerCase() + "_" + s.world().toString().substring(0, 8) + "_" + minX + "_" + minZ;
        if (this.plans.containsKey(id)) return;
        Plan p = new Plan();
        p.id = id;
        p.type = s.type().name();
        p.world = s.world().toString();
        p.cx = (int) Math.floor(s.box().getCenterX());
        p.cz = (int) Math.floor(s.box().getCenterZ());
        p.created = System.currentTimeMillis();
        this.plans.put(id, p);
        this.dirty = true;
    }

    /** So viele fehlende Chunks werden hoechstens pro Sekunde nachgeladen (niedrige Prioritaet). */
    private static final int CHUNKS_PER_SECOND = 4;
    /** 0.30.1: fuer Plaene, die die Ortssuche angefordert hat (niemand steht dort, der Spieler wartet). */
    private static final int FORCED_CHUNKS_PER_SECOND = 12;

    /**
     * Wartende Plaene. Gebaut wird, sobald die ganze Umgebung geladen ist; meist ist sie das schon, weil ein Spieler
     * in der Naehe ist. Fehlen nur noch ein paar Chunks, laedt der Planer sie langsam nach (wenige pro Sekunde, nicht
     * dringend), damit das Laden der Welt um die Spieler nie ausgebremst wird.
     */
    private void processPlans() {
        Plan nearest = null;
        double nearestD = Double.MAX_VALUE;
        for (Plan p : this.plans.values()) {
            if (!"PENDING".equals(p.state)) continue;
            World w = Bukkit.getWorld(UUID.fromString(p.world));
            if (w == null || this.sites.worldgen(w)) continue;             // 0.35: dort baut die Weltgenerierung
            int[] area = chunkArea(p);
            if (allLoaded(w, area)) {
                if (this.current != null || !this.jobs.isEmpty()) return;  // erst den laufenden Bau fertig
                evaluate(p, w);
                return;                                                    // hoechstens eine Suche pro Sekunde
            }
            // 0.30.1: Ortssuche zieht vor; 0.32: im Vorlauf werden alle Plaene gebaut, ohne auf Spieler zu warten
            double d = p.forced ? 0 : this.prebuild ? 1 : playerDistance(w, p.cx, p.cz);
            if (d > this.playerRange) {
                // niemand mehr in der Naehe: festgehaltene Chunks nach 2 Minuten wieder freigeben
                if (p.tickets != null && System.currentTimeMillis() - p.requestedAt > 120_000) releaseTickets(p, w);
                continue;
            }
            if (d < nearestD) {
                nearestD = d;
                nearest = p;
            }
        }
        if (nearest != null) requestChunks(nearest, Bukkit.getWorld(UUID.fromString(nearest.world)), chunkArea(nearest));
    }

    private int[] chunkArea(Plan p) {
        SiteType t = SiteType.valueOf(p.type);
        Layout l = this.sites.layout(t);
        int half = Math.max(l.sizeX, l.sizeZ) / 2 + 1;
        if (t == SiteType.CHURCH) half += this.sites.layout(SiteType.GRAVEYARD).sizeX + SiteManager.ANNEX_GAP;
        int r = this.search.get(t).radius() + half + this.search.get(t).ring() + this.margins.get(t)[1] + 3
                + (t == SiteType.MONASTERY ? 2 : 0);                   // 0.24: Stuetzmauer vor der Boeschung
        return new int[] {(p.cx - r) >> 4, (p.cz - r) >> 4, (p.cx + r) >> 4, (p.cz + r) >> 4};
    }

    private static boolean allLoaded(World w, int[] a) {
        for (int x = a[0]; x <= a[2]; x++) for (int z = a[1]; z <= a[3]; z++) if (!w.isChunkLoaded(x, z)) return false;
        return true;
    }

    private static double playerDistance(World w, int x, int z) {
        double best = Double.MAX_VALUE;
        for (Player pl : w.getPlayers()) best = Math.min(best, Math.hypot(pl.getX() - x, pl.getZ() - z));
        return best;
    }

    /**
     * Geladene Chunks des Plans festhalten (Ticket nur auf schon geladene Chunks, das laedt nichts) und ein paar
     * fehlende im Hintergrund nachladen, nicht dringend.
     */
    private void requestChunks(Plan p, World w, int[] a) {
        if (w == null) return;
        p.loading = true;
        p.requestedAt = System.currentTimeMillis();
        if (p.tickets == null) p.tickets = new HashSet<>();
        if (p.requested == null) p.requested = new HashSet<>();
        int budget = p.forced || this.prebuild ? FORCED_CHUNKS_PER_SECOND : CHUNKS_PER_SECOND;
        for (int x = a[0]; x <= a[2]; x++) {
            for (int z = a[1]; z <= a[3]; z++) {
                final int cx = x, cz = z;
                long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
                if (w.isChunkLoaded(cx, cz)) {
                    if (p.tickets.add(k)) w.addPluginChunkTicket(cx, cz, this.plugin);   // geladen: nur festhalten
                    continue;
                }
                if (budget <= 0 || !p.requested.add(k)) continue;
                budget--;
                w.getChunkAtAsync(cx, cz, true, false).thenAccept(ch -> {
                    p.requested.remove(k);
                    if (ch == null || !"PENDING".equals(p.state) || p.tickets == null) return;
                    if (p.tickets.add(k)) w.addPluginChunkTicket(cx, cz, this.plugin);
                });
            }
        }
    }

    private void releaseTickets(Plan p, World w) {
        if (p.tickets == null || w == null) return;
        for (long k : p.tickets) w.removePluginChunkTicket((int) (k >> 32), (int) k, this.plugin);
        p.tickets = null;
        p.requested = null;
        p.loading = false;
    }

    // =====================================================================
    // Suchen und bauen
    // =====================================================================

    private void evaluate(Plan p, World w) {
        SiteType type = SiteType.valueOf(p.type);
        Layout main = this.sites.layout(type);
        boolean nether = Realm.of(w) == Realm.NETHER;
        // 0.31 (NE2): im Nether steht die Kirche ohne Friedhof
        Layout annex = type == SiteType.CHURCH && !nether ? this.sites.layout(SiteType.GRAVEYARD) : null;
        // Wasser-Biome im Umkreis: gleich verwerfen (S3)
        int dry = type == SiteType.CHURCH || type == SiteType.MONASTERY ? this.plugin.getConfig().getInt("structures.water-margin-church", 24)
                : this.plugin.getConfig().getInt("structures.water-margin-other", 16);
        int reach = Math.max(main.sizeX, main.sizeZ) / 2 + dry;
        SiteSearch.Settings set = settings(type, nether);              // 0.33: im Nether fuer das Kloster eigene
        boolean coast = set.coast();                                  // 0.24: Kloster darf ans Wasser
        if (!coast && WaterFilter.nearWater(w, p.cx, p.cz, reach)) {
            reject(p, w, "Wasser in der Nähe (Meer, Fluss, Strand oder Sumpf)");
            return;
        }
        SiteSearch s = new SiteSearch(w, this.sites.boxes(w, null));
        // 0.31: hohe Vorlagen im Nether: Kopffreiheit je Saeule nach dem Bauplan
        StructureTemplate tall = nether ? tallTemplate(type, 0) : null;
        if (tall != null) s.perColumn(tall);
        SiteSearch.Result r = s.find(p.cx, p.cz, main, annex, set);
        if (r == null) {
            reject(p, w, "keine passende Stelle im Umkreis von " + set.radius() + " Blöcken (" + s.why() + ")");
            return;
        }
        p.state = "BUILDING";
        this.dirty = true;
        int variant = type == SiteType.GRAVEYARD ? ThreadLocalRandom.current().nextInt(SiteType.GRAVEYARD.variants) : 0;
        int annexVariant = ThreadLocalRandom.current().nextInt(SiteType.GRAVEYARD.variants);
        Placement pm = r.main();
        Layout ml = this.sites.layout(type, variant);
        StructureTemplate tm = StructureTemplate.of(this.plugin, type, variant, ml);
        // 0.32: im Nether ist der Kirchturm eingestuerzt (je Ort eigene Bruchkante); 0.33: beim Kloster beide Zwiebeltuerme
        if (tm != null && tall != null && !tall.towers.isEmpty()) {
            StructureTemplate broken = tm.ruined(type, p.id.hashCode());
            if (broken != null) tm = broken;
        }
        StructureTemplate ta = annex == null ? null
                : StructureTemplate.of(this.plugin, SiteType.GRAVEYARD, annexVariant, this.sites.layout(SiteType.GRAVEYARD, annexVariant));
        if (tm == null || (annex != null && ta == null)) {
            reject(p, w, "Bauplan fehlt (Datapack aktiv?)");
            return;
        }
        List<int[]> rects = r.rects();
        int[] m = this.margins.get(type);
        TerrainShaper shaper = new TerrainShaper(rects, r.floor(), m[0], m[1], this.sites.boxes(w, null), false, 0,
                p.id.hashCode());
        if (nether && tall != null) {                                     // 0.31: Kirche: Rand bis 12 hoch, Grundriss je Saeule
            shaper.nether(r.floor() + 12).perColumn(tm, pm).vault();   // 0.32: Gewoelbe darueber aushoehlen
            // 0.32.2: Zugang zur offenen Hoehle, damit man die Kirche sieht und hinkommt
            if (s.opening() != null) shaper.gallery(SiteSearch.rect(pm), s.opening(), s.opening()[2]);
        } else if (nether) {
            shaper.nether(r.floor() + SiteSearch.headroom(main) + 1);   // 0.30 (NE1): nur bis unter die Decke
        }
        if (type == SiteType.MONASTERY || type == SiteType.CHURCH && coast) {
            // 0.24: Unterbau bis unter die Vorlage, Stuetzmauer am steilen Rand, Strand an der Kueste
            // 0.32: auch die Kirche (Oberwelt und Nether)
            shaper.underfill(tm, pm, this.caveDepth).walls(this.wallMin, this.wallMax);
            if (coast) shaper.coast(w.getSeaLevel());
        }
        // KO3: Labyrinth des Klosters (Startwert je Ort und Welt, also jedes Kloster anders)
        MazeCarver carver = type == SiteType.MONASTERY && ml.maze != null
                ? new MazeCarver(ml, pm, mazeSeed(w, p.id), mazeChests(), mazeLoops()) : null;
        int fillDepth = type == SiteType.MONASTERY ? Math.max(8, set.maxFillDepth() + 2) : 8;
        final RubblePlacer[] rubble = {null};                            // 0.32: Schutt des Turms (Nether-Kirche)
        SiteBuilder b = new SiteBuilder(describe(type) + " " + p.id, w, shaper, cleanArea(rects, m[1] + (type == SiteType.MONASTERY ? 4 : 2)),
                r.floor() - fillDepth, r.floor() + (type == SiteType.MONASTERY ? 112 : 48), world -> {
            releaseTickets(p, world);
            Site site = register(world, p.id, type, variant, pm, carver);
            if (site == null) return;
            if (r.annex() != null) {
                site.data.annex = "graveyard_annex_" + p.id;
                Site g = register(world, site.data.annex, SiteType.GRAVEYARD, annexVariant, r.annex());
                if (g != null) {
                    this.sites.afterAnnex(site, g);
                    clearStatues(world, g, this.current.templateWood);
                }
            }
            clearStatues(world, site, this.current.templateWood);
            p.state = "BUILT";
            p.note = String.format(java.util.Locale.ROOT, "Boden %d, Spanne %.0f, %d Stellen geprüft", r.floor(), r.range(), r.tested())
                    + (s.carved() ? ", Gewölbe ausgehöhlt " + shaper.vaulted() : "")
                    + (s.opening() != null ? ", offene Höhle nach " + s.opening()[2] + " Blöcken" : "")
                    + (rubble[0] != null ? ", Turmschutt " + rubble[0].placed() : "")
                    + (shaper.underfilled() > 0 ? ", Unterbau " + shaper.underfilled() : "")
                    + (shaper.wallBlocks() > 0 ? ", Mauer " + shaper.wallBlocks() : "")
                    + (shaper.caveFilled() > 0 ? ", Höhlen " + shaper.caveFilled() : "")
                    + (shaper.cleared() > 0 ? ", darüber geräumt " + shaper.cleared() : "");
            this.dirty = true;
            Block h = site.heart();
            this.plugin.getLogger().info("Neuer Ort: " + describe(type) + (nether ? " (Nether)" : "") + " bei " + h.getX() + " " + h.getY() + " " + h.getZ()
                    + " (" + world.getName() + ", Drehung " + pm.rot() * 90 + "°, " + p.note + ", " + this.current.summary() + ")");
        });
        if (nether) {                                                      // 0.30 (NE1): Schwarzstein, Bewuchs nach Biom
            Block mid = SiteSearch.center(w, pm);
            NetherPalette np = new NetherPalette(NetherPalette.themeAt(w, mid.getX(), r.floor() + 1, mid.getZ()), keepBlocks())
                    .groundBelow(type == SiteType.CHURCH || type == SiteType.MONASTERY)   // 0.31: Erdmantel, 0.33 auch Kloster
                    .marker(type.socketMarker);                                       // 0.31: keine falschen Sockel
            if (type == SiteType.MONASTERY) np.keepWalls(true).fountain(org.bukkit.Material.LAVA);   // 0.33: Kellerwaende, Lavabrunnen
            b.palette(np);
            if (carver != null) carver.palette(np);                           // 0.33: Labyrinth im Nether-Mauerwerk
            if (!tm.towers.isEmpty()) rubble[0] = new RubblePlacer(tm, pm, np, p.id.hashCode());
        }
        b.place(tm, pm);
        if (rubble[0] != null) b.stage("Turmschutt", rubble[0]::step);   // 0.32: eingestuerzter Turm
        if (carver != null) b.stage("Labyrinth", carver::carve);
        if (ta != null) b.place(ta, r.annex());
        b.cleanTrees();
        this.jobs.add(b);
    }

    /**
     * 0.31: Vorlage, deren Kopffreiheit im Nether je Saeule geprueft wird (hoeher als 12 ueber dem Boden), sonst null.
     */
    private StructureTemplate tallTemplate(SiteType type, long seed) {
        if (type == SiteType.GRAVEYARD) return null;
        StructureTemplate t = StructureTemplate.of(this.plugin, type, 0, this.sites.layout(type, 0));
        if (t == null || t.maxTop() - t.floorBlockY <= 12) return null;
        // 0.32: Kirche im Nether mit eingestuerztem Turm (nur noch so hoch wie das Schiff); 0.33: Kloster ohne Zwiebeltuerme
        StructureTemplate c = t.ruined(type, seed);
        return c != null ? c : t;
    }

    /** 0.30: Bloecke, an denen das Plugin Orte erkennt (Herz, Sockel): bleiben im Nether-Materialsatz unveraendert. */
    static java.util.Set<org.bukkit.Material> keepBlocks() {
        java.util.Set<org.bukkit.Material> keep = java.util.EnumSet.of(SiteType.HEART);
        for (SiteType t : SiteType.values()) keep.add(t.socketMarker);
        return keep;
    }

    /** KO3: Startwert des Labyrinths, aus Welt-Seed und Ort. */
    static long mazeSeed(World w, String id) {
        long s = w.getSeed() * 0x9E3779B97F4A7C15L + id.hashCode();
        return s == 0 ? 1 : s;
    }

    static int mazeChests() {
        return Math.max(0, de.patrick.forgottenruins.BalanceFile.root().getInt("sites.monastery.maze-chests-per-level", 3));
    }

    static double mazeLoops() {
        return Math.max(0, Math.min(0.5, de.patrick.forgottenruins.BalanceFile.d("sites.monastery.maze-loops", 0.08)));
    }

    /**
     * 0.12.0-f, einmal je Ort (auch bei aelteren): Baeume an Statuen und Altaeren und alle Baeume, deren Holz in der
     * Kirche steht, ganz entfernen. False, solange die Umgebung noch nicht geladen ist.
     */
    public boolean retrofitTrees(Site site) {
        World w = site.world();
        if (w == null) return false;
        int[] r = SiteSearch.rect(site.placement);
        for (int cx = (r[0] - 6) >> 4; cx <= (r[2] + 6) >> 4; cx++) {
            for (int cz = (r[1] - 6) >> 4; cz <= (r[3] + 6) >> 4; cz++) if (!w.isChunkLoaded(cx, cz)) return false;
        }
        StructureTemplate t = StructureTemplate.of(this.plugin, site.type, site.data.variant, site.layout());
        java.util.Set<Long> wood = t == null ? new HashSet<>() : TemplatePlacer.woodOf(w, t, site.placement);
        int n = 0;
        if (site.type == SiteType.CHURCH) n += clearInside(w, site, wood);
        n += clearStatues(w, site, wood);
        if (n > 0) this.plugin.getLogger().info("Bäume aufgeräumt: " + describe(site.type) + " " + site.data.id + " (" + n + ")");
        return true;
    }

    /** Alle Baeume, von denen Holz im Grundriss der Kirche steht (vom Keller bis ueber das Dach). */
    static int clearInside(World w, Site s, java.util.Set<Long> wood) {
        int[] r = SiteSearch.rect(s.placement);
        int y0 = s.data.oy, y1 = s.data.oy + s.layout().sizeY + 20;
        List<Block> seeds = new ArrayList<>();
        for (int x = r[0]; x <= r[2]; x++) {
            for (int z = r[1]; z <= r[3]; z++) {
                for (int y = y0; y <= y1; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (Ground.isLog(b.getType()) && !wood.contains(TemplatePlacer.key(b))) seeds.add(b);
                }
            }
        }
        if (seeds.isEmpty()) return 0;
        TreeCleaner c = new TreeCleaner(seeds, wood, new int[] {r[0] - 8, r[1] - 8, r[2] + 8, r[3] + 8}, y0, y1 + 10);
        for (int guard = 0; guard < 10000 && !c.step(w); guard++) { }
        return c.trees();
    }

    /** 0.12.0-f: Baeume, die in eine Statue oder ihren Altar ragen, ganz entfernen. */
    static int clearStatues(World w, Site s, java.util.Set<Long> templateWood) {
        List<Block> pts = new ArrayList<>();
        for (Layout.Socket so : s.layout().sockets) pts.add(s.placement.block(w, so.block()));
        int n = TreeCleaner.clearAround(w, pts, 3, 7, templateWood);
        pts.clear();
        for (Layout.Socket so : s.layout().smalls) pts.add(s.placement.block(w, so.block()));
        n += TreeCleaner.clearAround(w, pts, 1, 4, templateWood);
        return n;
    }

    private void reject(Plan p, World w, String why) {
        p.state = "REJECTED";
        p.note = why + " (0.12.0-e)";
        this.dirty = true;
        releaseTickets(p, w);
        this.plugin.getLogger().info("Ort nicht gebaut (" + describe(SiteType.valueOf(p.type)) + " bei " + p.cx + " / " + p.cz + "): " + why);
    }

    /** Ort anlegen (Sockel, Statuen, Beute) und Truhen fuellen. */
    private Site register(World w, String id, SiteType type, int variant, Placement pl) {
        return register(w, id, type, variant, pl, null);
    }

    private Site register(World w, String id, SiteType type, int variant, Placement pl, MazeCarver carver) {
        SiteData d = new SiteData();
        if (carver != null) {
            d.mazeSeed = carver.seed();
            d.mazeLoops = carver.loops();
            d.mazeChests = new ArrayList<>(carver.chests);
        }
        d.id = id;
        d.type = type.name();
        d.world = w.getUID().toString();
        d.ox = pl.ox();
        d.oy = pl.oy();
        d.oz = pl.oz();
        d.rot = pl.rot();
        d.variant = variant;
        d.layoutVersion = SiteManager.GRAVEYARD_LAYOUT_VERSION;
        d.lastRefill = w.getFullTime();
        d.terrainDone = true;
        d.drained = true;
        Site s = this.sites.newSite(type, d);
        s.refill(w);
        return s;
    }

    private static int[] cleanArea(List<int[]> rects, int pad) {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int[] r : rects) {
            x0 = Math.min(x0, r[0]);
            z0 = Math.min(z0, r[1]);
            x1 = Math.max(x1, r[2]);
            z1 = Math.max(z1, r[3]);
        }
        return new int[] {x0 - pad, z0 - pad, x1 + pad, z1 + pad};
    }

    static String describe(SiteType t) {
        return t.displayName();
    }

    // =====================================================================
    // Weitere Auftraege: angebauter Friedhof, Friedhof per Befehl, alte Orte einbetten
    // =====================================================================

    /** Friedhof an eine bestehende Kirche bauen (Kirchen aus aelteren Versionen). */
    void buildAnnex(Site church) {
        World w = church.world();
        Layout cl = church.layout();
        int variant = ThreadLocalRandom.current().nextInt(SiteType.GRAVEYARD.variants);
        Layout gl = this.sites.layout(SiteType.GRAVEYARD, variant);
        int floor = church.data.oy + cl.intIn("terrain", "floor_y", 1) - 1;
        Placement pa = SiteSearch.annexPlacement(church.placement, cl, gl, floor);
        church.data.annex = "graveyard_annex_" + church.data.id;              // auch bei Fehlschlag nicht endlos versuchen
        this.sites.markDirty();
        queueGraveyard(w, church.data.annex, pa, variant, church);
    }

    /** Friedhof an diese Stelle bauen (Ecke und Bodenhoehe vorgegeben), mit Gelaendeanpassung. */
    public boolean queueGraveyard(World w, String id, Placement pa, int variant, Site church) {
        Layout gl = this.sites.layout(SiteType.GRAVEYARD, variant);
        StructureTemplate t = StructureTemplate.of(this.plugin, SiteType.GRAVEYARD, variant, gl);
        if (t == null) {
            this.plugin.getLogger().warning("Friedhof-Bauplan forgotten_graveyard_" + variant + " fehlt – Datapack aktiv?");
            return false;
        }
        int floor = pa.oy() + gl.intIn("terrain", "floor_y", 2) - 1;
        List<int[]> rects = List.of(SiteSearch.rect(pa));
        int[] m = this.margins.get(SiteType.GRAVEYARD);
        TerrainShaper shaper = new TerrainShaper(rects, floor, m[0], m[1], this.sites.boxes(w, null), false, 0, id.hashCode());
        if (Realm.of(w) == Realm.NETHER) shaper.nether(floor + SiteSearch.headroom(gl) + 1);   // 0.33.1: kein Gras im Nether
        SiteBuilder b = new SiteBuilder("Friedhof " + id, w, shaper, cleanArea(rects, m[1] + 2), floor - 8, floor + 48, world -> {
            Site g = register(world, id, SiteType.GRAVEYARD, variant, pa);
            if (g == null) return;
            if (church != null) this.sites.afterAnnex(church, g);
            clearStatues(world, g, this.current.templateWood);
            Block h = g.heart();
            this.plugin.getLogger().info("Friedhof (Variante " + variant + ") gebaut bei " + h.getX() + " " + h.getY() + " " + h.getZ()
                    + (church != null ? " an Kirche " + church.data.id : ""));
        });
        b.place(t, pa).cleanTrees();
        this.jobs.add(b);
        return true;
    }

    /**
     * Alten Ort (vom Weltgenerator gesetzt) nachtraeglich einbetten: Gelaende formen, trockenlegen, Baeume aufraeumen.
     * Die Struktur selbst bleibt, wie sie ist.
     */
    void queueReshape(Site site) {
        if (!this.queuedReshape.add(site.data.id)) return;
        World w = site.world();
        Layout l = site.layout();
        int floor = site.data.oy + l.intIn("terrain", "floor_y", 1) - 1;
        List<int[]> rects = List.of(SiteSearch.rect(site.placement));
        int[] m = this.margins.get(site.type);
        TerrainShaper shaper = new TerrainShaper(rects, floor, m[0], m[1], this.sites.boxes(w, site), true,
                site.data.oy + l.sizeY + 12, site.data.id.hashCode());
        if (Realm.of(w) == Realm.NETHER) shaper.nether(floor + SiteSearch.headroom(l) + 1);    // 0.33.1: kein Gras im Nether
        SiteBuilder b = new SiteBuilder(describe(site.type) + " " + site.data.id + " (einbetten)", w, shaper,
                cleanArea(rects, m[1] + 2), floor - 8, floor + 48, world -> {
            this.queuedReshape.remove(site.data.id);
            clearStatues(world, site, this.current.templateWood);
            site.terrainDone();
            this.plugin.getLogger().info("Gelände angepasst: " + describe(site.type) + " " + site.data.id);
        });
        StructureTemplate t = StructureTemplate.of(this.plugin, site.type, site.data.variant, l);
        if (t != null) b.existing(w, t, site.placement);
        b.cleanTrees();
        this.jobs.add(b);
    }

    boolean reshapeQueued(Site site) {
        return this.queuedReshape.contains(site.data.id);
    }

    // =====================================================================
    // Abfragen, Testbefehle
    // =====================================================================

    /** Plan zu einem Strukturstart in der Naehe (fuer Karten): BUILT/REJECTED/PENDING oder null. */
    String stateNear(World w, int x, int z, int radius) {
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(w.getUID().toString())) continue;
            if (Math.abs(p.cx - x) <= radius && Math.abs(p.cz - z) <= radius) return p.state;
        }
        return null;
    }

    /** 0.32: Orte vorab bauen (Vorlauf)? */
    public boolean prebuild() {
        return this.prebuild;
    }

    /** 0.32: Wird gerade gebaut oder wartet ein Plan? (Der Vorlauf fordert dann nichts Neues an.) */
    boolean busy() {
        if (this.current != null || !this.jobs.isEmpty() || !this.incoming.isEmpty()) return true;
        for (Plan p : this.plans.values()) {
            if (!"PENDING".equals(p.state) && !"BUILDING".equals(p.state)) continue;
            if (Bukkit.getWorld(UUID.fromString(p.world)) != null) return true;
        }
        return false;
    }

    /**
     * 0.33.1: So weit darf ein Plan dieses Typs von der Rasterzelle (Chunkmitte) weg liegen. Im Nether setzt der
     * Weltgenerator nur noch eine 1-Block-Markierung an die Chunkecke (48 reichen), in der Oberwelt liegt die Mitte des
     * Bauplans bis zu seiner halben Diagonale daneben (Kloster gut 80 Bloecke).
     */
    int matchRadius(World w, SiteType type) {
        if (Realm.of(w) == Realm.NETHER) return 48;
        Layout l = this.sites.layout(type);
        return Math.max(48, (int) Math.ceil(Math.hypot(l.sizeX, l.sizeZ) / 2) + 8);
    }

    /** 0.33.1: Plan dieses Typs in der Naehe von (x, z), sonst null. Andere Ortstypen zaehlen nicht mehr mit. */
    private Plan planNear(World w, SiteType type, int x, int z) {
        int radius = matchRadius(w, type);
        String world = w.getUID().toString();
        Plan best = null;
        double bestD = Double.MAX_VALUE;
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(world) || !type.name().equals(p.type)) continue;
            if (Math.abs(p.cx - x) > radius || Math.abs(p.cz - z) > radius) continue;
            double d = Math.hypot(p.cx - x, p.cz - z);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** 0.33.1: Zustand des Plans dieses Typs in der Naehe (BUILT/REJECTED/PENDING/BUILDING) oder null. */
    String stateNear(World w, SiteType type, int x, int z) {
        Plan p = planNear(w, type, x, z);
        return p == null ? null : p.state;
    }

    /** 0.33.1: Notiz des Plans dieses Typs in der Naehe, sonst null. */
    String noteNear(World w, SiteType type, int x, int z) {
        Plan p = planNear(w, type, x, z);
        return p == null || p.note == null ? null : p.note.replace(" (0.12.0-e)", "");
    }

    /** 0.33.1: wartenden Plan dieses Typs in der Naehe bauen lassen, auch ohne Spieler. False, wenn es keinen gibt. */
    boolean force(World w, SiteType type, int x, int z) {
        Plan p = planNear(w, type, x, z);
        if (p == null) return false;
        if ("PENDING".equals(p.state)) p.forced = true;
        return true;
    }

    /**
     * 0.33.1 (Nether): Plan selbst anlegen, wenn der Weltgenerator dort keinen gemeldet hat (Gegend frueher erzeugt,
     * Ereignis verpasst). Die Rasterzelle hat die Ortssuche schon geprueft (Biom, Ausschlusszone). True = neu angelegt.
     */
    boolean ensurePlan(World w, SiteType type, int x, int z, boolean forced) {
        if (planNear(w, type, x, z) != null) return false;
        Plan p = new Plan();
        p.id = type.name().toLowerCase() + "_" + w.getUID().toString().substring(0, 8) + "_auto_" + x + "_" + z;
        if (this.plans.containsKey(p.id)) return false;
        p.type = type.name();
        p.world = w.getUID().toString();
        p.cx = x;
        p.cz = z;
        p.created = System.currentTimeMillis();
        p.forced = forced;
        this.plans.put(p.id, p);
        this.dirty = true;
        this.plugin.getLogger().info("Plan selbst angelegt: " + describe(type) + " bei " + x + " / " + z + " (" + w.getName() + ")");
        return true;
    }

    /** 0.30.1: Notiz des Plans in der Naehe (Grund bei REJECTED), sonst null. */
    String noteNear(World w, int x, int z, int radius) {
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(w.getUID().toString())) continue;
            if (Math.abs(p.cx - x) <= radius && Math.abs(p.cz - z) <= radius) {
                return p.note == null ? null : p.note.replace(" (0.12.0-e)", "");
            }
        }
        return null;
    }

    /**
     * 0.30.1: Wartende Plaene in der Naehe bauen, auch wenn kein Spieler dort ist (Nether-Ortssuche). Gibt zurueck, ob
     * es dort einen Plan gibt.
     */
    boolean force(World w, int x, int z, int radius) {
        boolean any = false;
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(w.getUID().toString())) continue;
            if (Math.abs(p.cx - x) <= radius && Math.abs(p.cz - z) <= radius) {
                any = true;
                if ("PENDING".equals(p.state)) p.forced = true;
            }
        }
        return any;
    }

    /** 0.30.1: Plaene einer Welt (fuer /fr nether plan), naechste zuerst. */
    public List<String[]> plansIn(World w, double x, double z, int radius) {
        List<Object[]> hits = new ArrayList<>();
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(w.getUID().toString())) continue;
            double d = Math.hypot(p.cx - x, p.cz - z);
            if (d <= radius) hits.add(new Object[] {d, p});
        }
        hits.sort((a, b) -> Double.compare((double) a[0], (double) b[0]));
        List<String[]> out = new ArrayList<>();
        for (Object[] h : hits) {
            Plan p = (Plan) h[1];
            out.add(new String[] {p.type, String.valueOf(p.cx), String.valueOf(p.cz), String.valueOf(Math.round((double) h[0])),
                    p.state, p.note == null ? "" : p.note.replace(" (0.12.0-e)", ""), p.forced ? "1" : ""});
        }
        return out;
    }

    /** /fr plan: Plaene in der Naehe, Bauauftraege. */
    public String describe(org.bukkit.Location at, int radius) {
        SitePrebuilder pre = this.sites.prebuilder();
        StringBuilder sb = new StringBuilder((pre == null ? "" : pre.describe() + "\n") + "Platzierung durch das Plugin: " + (this.enabled ? "an" : "aus")
                + ", Pläne: " + this.plans.size() + ", Aufträge: " + this.jobs.size() + (this.current != null ? " + 1 läuft" : ""));
        if (this.current != null) sb.append("\n  läuft: ").append(this.current.describe());
        int n = 0;
        for (Plan p : this.plans.values()) {
            if (!p.world.equals(at.getWorld().getUID().toString())) continue;
            double d = Math.hypot(p.cx - at.getX(), p.cz - at.getZ());
            if (d > radius) continue;
            sb.append(String.format(java.util.Locale.ROOT, "\n  %s %d / %d (%.0f Blöcke): %s%s", describe(SiteType.valueOf(p.type)),
                    p.cx, p.cz, d, p.state, p.note == null ? "" : " – " + p.note));
            if (++n >= 12) break;
        }
        return sb.toString();
    }

    /** /fr plan <typ> [build]: an dieser Stelle einen Plan anlegen (wie vom Weltgenerator) und sofort pruefen. */
    public String planHere(SiteType type, org.bukkit.Location at) {
        String id = type.name().toLowerCase() + "_cmd_" + at.getBlockX() + "_" + at.getBlockZ() + "_" + (System.currentTimeMillis() % 100000);
        Plan p = new Plan();
        p.id = id;
        p.type = type.name();
        p.world = at.getWorld().getUID().toString();
        p.cx = at.getBlockX();
        p.cz = at.getBlockZ();
        p.created = System.currentTimeMillis();
        this.plans.put(id, p);
        this.dirty = true;
        return "Plan angelegt: " + describe(type) + " um " + p.cx + " / " + p.cz + ". Die Umgebung wird geladen, dann sucht das Plugin "
                + "die beste Stelle und baut (Konsole meldet „Neuer Ort“ oder den Grund, warum nicht). Stand: /fr plan";
    }

    // =====================================================================
    // Speichern
    // =====================================================================

    private void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            List<Plan> list = GSON.fromJson(r, new TypeToken<List<Plan>>() {}.getType());
            if (list == null) return;
            for (Plan p : list) {
                if ("BUILDING".equals(p.state)) p.state = "PENDING";           // Neustart mitten im Bau: neu versuchen
                // 0.12.0-e: wegen der zu strengen Platzsuche (bis 0.12.0-d) verworfene Plaene noch einmal pruefen
                if ("REJECTED".equals(p.state) && p.note != null && !p.note.startsWith("Wasser")
                        && !p.note.contains("(0.12.0-e)")) {
                    p.state = "PENDING";
                    p.note = null;
                    this.dirty = true;
                }
                this.plans.put(p.id, p);
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("plans.json konnte nicht gelesen werden: " + e.getMessage());
        }
    }

    public void save() {
        if (!this.dirty) return;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("plans.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(new ArrayList<>(this.plans.values()), w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        } catch (IOException e) {
            this.plugin.getLogger().warning("plans.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    public void shutdown() {
        if (this.current != null) this.current.release();                 // halbfertiger Bau: beim naechsten Start neu
        for (Plan p : this.plans.values()) {
            if (p.tickets != null) releaseTickets(p, Bukkit.getWorld(UUID.fromString(p.world)));
        }
        this.dirty = true;
        save();
    }
}
