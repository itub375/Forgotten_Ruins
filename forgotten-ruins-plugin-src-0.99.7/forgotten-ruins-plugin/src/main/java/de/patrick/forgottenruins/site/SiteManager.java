package de.patrick.forgottenruins.site;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.patrick.forgottenruins.statue.Figures;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;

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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Findet Kirchen und Altaere in der Welt, speichert ihren Zustand (sites.json), tickt die geladenen
 * und schuetzt Herz und Sockel.
 */
public final class SiteManager implements Listener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final JavaPlugin plugin;
    private final StatueManager statues;
    private final Map<SiteType, Layout[]> layouts = new EnumMap<>(SiteType.class);
    /** Friedhoefe aus Phase 5 (23 x 23, layoutVersion 0) behalten ihren alten Bauplan. */
    private Layout[] legacyGraveyards;
    /** Aktueller Stand der Friedhof-Bauplaene. */
    public static final int GRAVEYARD_LAYOUT_VERSION = 1;
    private final Map<SiteType, Structure> structures = new EnumMap<>(SiteType.class);
    private final Map<String, Site> sites = new LinkedHashMap<>();
    /** Gefundene Strukturen, deren Herz noch nicht geprueft werden konnte (Chunk noch nicht geladen). */
    private final Map<String, Pending> pending = new HashMap<>();
    private final Set<String> rejected = new HashSet<>();
    /** Unzerstoerbare Bloecke (Herz, Sockel) und Altartruhen, je Welt nach Block-Schluessel. */
    private final Map<UUID, Set<Long>> protectedBlocks = new HashMap<>();
    /** 0.26: markiert den Koerper Michaels (Wert: Ort). */
    private NamespacedKey keyMichael;
    /** Truhen aller Orte (fuer die Altar-Falle und die zusaetzliche Beute). */
    private final Map<UUID, Map<Long, Site>> chests = new HashMap<>();
    private RuinLoot loot;
    /** 0.36: Einstellungen der Platzwahl, Sperre der Datapack-Strukturen. */
    private SiteConfig config;
    private final Path file;
    private boolean dirty;
    private int age;

    private record Pending(SiteType type, UUID world, int minX, int minY, int minZ, int widthX, int widthZ) {}

    public SiteManager(JavaPlugin plugin, StatueManager statues) throws IOException {
        this.plugin = plugin;
        this.statues = statues;
        this.file = plugin.getDataFolder().toPath().resolve("sites.json");
        this.keyMichael = new NamespacedKey(plugin, "michael");
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE);
        for (SiteType t : SiteType.values()) {
            Layout[] arr = new Layout[t.layoutCount()];                     // 0.55: Kloster + Festung
            for (int v = 0; v < arr.length; v++) arr[v] = Layout.load(plugin.getResource(t.layoutFile(v)));
            this.layouts.put(t, arr);
            if (t == SiteType.GRAVEYARD) {
                this.legacyGraveyards = new Layout[SiteType.GRAVE_VARIANTS];      // 0.48: der Obstgarten hat keinen alten Bauplan
                for (int v = 0; v < SiteType.GRAVE_VARIANTS; v++) {
                    this.legacyGraveyards[v] = Layout.load(plugin.getResource(String.format("layouts/graveyard_legacy_%d.json", v)));
                }
            }
            Structure s = registry.get(t.structure);
            if (s == null) {
                plugin.getLogger().warning("Struktur " + t.structure.asString() + " fehlt – ist das mitgebrachte Datapack aktiv?");
            } else {
                this.structures.put(t, s);
            }
        }
        load();
    }

    public JavaPlugin plugin() {
        return this.plugin;
    }

    public void setConfig(SiteConfig config) {
        this.config = config;
    }

    public SiteConfig config() {
        return this.config;
    }

    private SiteLocator locator;

    public void setLocator(SiteLocator locator) {
        this.locator = locator;
    }

    /** 0.34: Nether-Orte ueber die Weltgenerierung (oder null); 0.35: Oberwelt ebenso. */
    private WorldgenSites nether, overworld;

    public void setNether(WorldgenSites n) {
        this.nether = n;
    }

    public WorldgenSites nether() {
        return this.nether;
    }

    public void setOverworld(WorldgenSites o) {
        this.overworld = o;
    }

    /** 0.35: Oberwelt-Orte ueber die Weltgenerierung (oder null). */
    public WorldgenSites overworld() {
        return this.overworld;
    }

    /** 0.35: Weltgenerierung dieser Welt (Nether oder Oberwelt), oder null. */
    public WorldgenSites worldgenFor(World w) {
        if (w == null) return null;
        if (this.nether != null && w.getUID().equals(this.nether.world().getUID())) return this.nether;
        if (this.overworld != null && w.getUID().equals(this.overworld.world().getUID())) return this.overworld;
        return null;
    }

    /** 0.34: Werden die Orte dieser Welt mit der Weltgenerierung gebaut? (0.36: in anderen Welten entstehen keine) */
    boolean worldgen(World w) {
        return worldgenFor(w) != null;
    }

    /** Schnelle Ortssuche ohne Chunks (/locate, Karten). */
    public SiteLocator locator() {
        return this.locator;
    }

    /** Flaechen (x0, z0, x1, z1) aller Orte dieser Welt, ausser {@code exclude}. */
    List<int[]> boxes(World w, Site exclude) {
        List<int[]> out = new ArrayList<>();
        String id = w.getUID().toString();
        for (Site s : this.sites.values()) {
            if (s == exclude || !s.data.world.equals(id)) continue;
            out.add(new int[] {s.data.ox, s.data.oz, s.data.ox + s.placement.worldSizeX() - 1, s.data.oz + s.placement.worldSizeZ() - 1});
        }
        return out;
    }

    /** Nach dem Bau des angebauten Friedhofs: Seiteneingang in die Kirche (S5). */
    void afterAnnex(Site church, Site graveyard) {
        if (church.data.sideDoor) return;
        int n = SiteDecor.sideEntrance(church);
        church.data.sideDoor = true;
        markDirty();
        this.plugin.getLogger().info("Seiteneingang vom " + graveyard.displayName() + " in die Kirche " + church.data.id + " (" + n + " Blöcke)");
    }

    public StatueManager statues() {
        return this.statues;
    }

    public Layout layout(SiteType t) {
        return this.layouts.get(t)[0];
    }

    /** Bauplan eines gespeicherten Ortes (alte Friedhoefe: alter Bauplan). */
    public Layout layout(SiteType t, SiteData d) {
        if (t == SiteType.GRAVEYARD && d.layoutVersion < GRAVEYARD_LAYOUT_VERSION && this.legacyGraveyards != null) {
            return this.legacyGraveyards[Math.floorMod(d.variant, this.legacyGraveyards.length)];
        }
        return layout(t, d.variant);
    }

    public Layout layout(SiteType t, int variant) {
        Layout[] arr = this.layouts.get(t);
        return arr[Math.floorMod(variant, arr.length)];
    }

    public Site site(String id) {
        return id == null ? null : this.sites.get(id);
    }

    public Collection<Site> sites() {
        return this.sites.values();
    }

    /** CO3 (0.44): Michael bzw. Behemoth ist gefallen; die Spieler in der Halle bekommen den Erfolg. */
    public java.util.function.BiConsumer<Site, List<Player>> miniBossDefeated;

    public void markDirty() {
        this.dirty = true;
    }

    // =====================================================================
    // Speichern / Laden
    // =====================================================================

    private void load() throws IOException {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            List<SiteData> list = GSON.fromJson(r, new TypeToken<List<SiteData>>() {}.getType());
            if (list == null) return;
            for (SiteData d : list) register(new Site(this, SiteType.valueOf(d.type), d));
        }
        this.plugin.getLogger().info(this.sites.size() + " Orte geladen");
    }

    public void saveNow() {
        this.dirty = true;
        save();
    }

    public void save() {
        if (!this.dirty) return;
        List<SiteData> list = new ArrayList<>();
        for (Site s : this.sites.values()) list.add(s.data);
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("sites.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(list, w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        } catch (IOException e) {
            this.plugin.getLogger().warning("sites.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    private void register(Site site) {
        this.sites.put(site.data.id, site);
        World w = site.world();
        if (w == null) return;
        Set<Long> prot = this.protectedBlocks.computeIfAbsent(w.getUID(), k -> new HashSet<>());
        prot.add(key(site.heart()));
        for (int i = 0; i < site.layout().sockets.size(); i++) prot.add(key(site.socketBlock(i)));
        for (Layout.Socket small : site.layout().smalls) prot.add(key(site.placement.block(w, small.block())));
        Map<Long, Site> map = this.chests.computeIfAbsent(w.getUID(), k -> new HashMap<>());
        for (Layout.ChestSpot c : site.chestSpots()) map.put(key(site.chestBlock(w, c)), site);   // 0.99: kopfueber gefallen
    }

    // =====================================================================
    // Erkennen
    // =====================================================================

    public void scanLoadedChunks() {
        for (World w : this.plugin.getServer().getWorlds()) {
            for (Chunk c : w.getLoadedChunks()) detect(c);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        detect(event.getChunk());
    }

    private void detect(Chunk chunk) {
        for (Map.Entry<SiteType, Structure> e : this.structures.entrySet()) {
            for (GeneratedStructure gs : chunk.getStructures(e.getValue())) {
                Iterator<StructurePiece> it = gs.getPieces().iterator();
                if (!it.hasNext()) continue;
                BoundingBox box = it.next().getBoundingBox();
                int minX = (int) Math.floor(box.getMinX()), minY = (int) Math.floor(box.getMinY()), minZ = (int) Math.floor(box.getMinZ());
                String id = e.getKey().name().toLowerCase() + "_" + chunk.getWorld().getUID().toString().substring(0, 8)
                        + "_" + minX + "_" + minY + "_" + minZ;
                if (this.sites.containsKey(id) || this.pending.containsKey(id) || this.rejected.contains(id)) continue;
                this.pending.put(id, new Pending(e.getKey(), chunk.getWorld().getUID(), minX, minY, minZ,
                        (int) Math.round(box.getWidthX()), (int) Math.round(box.getWidthZ())));
            }
        }
    }

    /** Drehung bestimmen: bei welcher der vier Drehungen liegen Herz und erster Sockel an der richtigen Stelle? */
    private void resolvePending() {
        Iterator<Map.Entry<String, Pending>> it = this.pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Pending> e = it.next();
            Pending p = e.getValue();
            World w = this.plugin.getServer().getWorld(p.world());
            if (w == null) { it.remove(); continue; }
            Layout l = layout(p.type());                              // Herz und Sockel liegen in allen Varianten gleich
            boolean allChecked = true;
            int found = -1;
            for (int rot = 0; rot < 4; rot++) {
                Placement pl = new Placement(p.minX(), p.minY(), p.minZ(), rot, l.sizeX, l.sizeZ);
                if (Math.abs(pl.worldSizeX() - p.widthX()) > 1 || Math.abs(pl.worldSizeZ() - p.widthZ()) > 1) continue;
                Block heart = pl.block(w, l.heart);
                Block socket = pl.block(w, l.sockets.get(0).block());
                if (!w.isChunkLoaded(heart.getX() >> 4, heart.getZ() >> 4) || !w.isChunkLoaded(socket.getX() >> 4, socket.getZ() >> 4)) {
                    allChecked = false;
                    continue;
                }
                if (heart.getType() == SiteType.HEART && socket.getType() == p.type().socketMarker) {
                    found = rot;
                    break;
                }
            }
            if (found >= 0 && occupied(w, p, found)) {
                it.remove();                                               // steht schon als Ort (vom Plugin gebaut)
                this.rejected.add(e.getKey());
            } else if (found >= 0) {
                it.remove();
                create(e.getKey(), p, found, w);
            } else if (allChecked) {
                it.remove();
                this.rejected.add(e.getKey());
                this.plugin.getLogger().fine("Struktur " + e.getKey() + ": Herz nicht gefunden, wird ignoriert");
            }
        }
    }

    /** Liegt das Herz dieser Struktur schon in einem bekannten Ort desselben Typs? (verhindert doppelte Orte) */
    private boolean occupied(World w, Pending p, int rot) {
        Layout l = layout(p.type());
        Block heart = new Placement(p.minX(), p.minY(), p.minZ(), rot, l.sizeX, l.sizeZ).block(w, l.heart);
        for (Site s : this.sites.values()) {
            if (s.type != p.type() || !s.data.world.equals(w.getUID().toString())) continue;
            Block h = s.heart();
            if (h.getX() == heart.getX() && h.getY() == heart.getY() && h.getZ() == heart.getZ()) return true;
        }
        return false;
    }

    private void create(String id, Pending p, int rot, World w) {
        SiteData d = new SiteData();
        d.id = id;
        d.type = p.type().name();
        d.world = w.getUID().toString();
        d.ox = p.minX();
        d.oy = p.minY();
        d.oz = p.minZ();
        d.rot = rot;
        d.lastRefill = w.getFullTime();
        d.layoutVersion = GRAVEYARD_LAYOUT_VERSION;
        if (p.type() == SiteType.GRAVEYARD) d.variant = graveyardVariant(w, new Placement(d.ox, d.oy, d.oz, rot,
                layout(p.type()).sizeX, layout(p.type()).sizeZ));
        Site site = newSite(p.type(), d);
        Block h = site.heart();
        this.plugin.getLogger().info("Neuer Ort: " + p.type().name().toLowerCase() + " bei " + h.getX() + " " + h.getY() + " " + h.getZ()
                + " (" + w.getName() + ", Drehung " + rot * 90 + "°)");
    }

    /**
     * 0.23, /fr site adopt: Eine mit {@code /place template} gesetzte Vorlage (Drehung 0) als Ort anlegen, damit Statuen,
     * Countdown und Truhen laufen. Gesucht wird das Herz um die Stelle, an der es bei einem /place von {@code from} aus
     * liegen muesste ({@code dy} = Hoehenversatz des /place-Befehls).
     * @return der neue Ort, oder ein Text, warum nicht
     */
    public Object adoptPlaced(SiteType type, org.bukkit.Location from, int dy) {
        World w = from.getWorld();
        Layout l = layout(type);
        int bx = from.getBlockX(), by = from.getBlockY() + dy, bz = from.getBlockZ();
        for (int r = 0; r <= 8; r++) {
            for (int ddy = -4; ddy <= 4; ddy++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        int ox = bx + dx, oy = by + ddy, oz = bz + dz;
                        Placement pl = new Placement(ox, oy, oz, 0, l.sizeX, l.sizeZ);
                        if (pl.block(w, l.heart).getType() != SiteType.HEART) continue;
                        if (!l.sockets.isEmpty() && pl.block(w, l.sockets.get(0).block()).getType() != type.socketMarker) continue;
                        Block heart = pl.block(w, l.heart);
                        for (Site s : this.sites.values()) {
                            if (s.type != type || !s.data.world.equals(w.getUID().toString())) continue;
                            Block h = s.heart();
                            if (h.getX() == heart.getX() && h.getY() == heart.getY() && h.getZ() == heart.getZ()) {
                                return "Hier steht schon ein Ort (" + s.data.id + ").";
                            }
                        }
                        SiteData d = new SiteData();
                        d.id = type.id() + "_" + w.getUID().toString().substring(0, 8) + "_" + ox + "_" + oy + "_" + oz;
                        d.type = type.name();
                        d.world = w.getUID().toString();
                        d.ox = ox;
                        d.oy = oy;
                        d.oz = oz;
                        d.rot = 0;
                        d.layoutVersion = GRAVEYARD_LAYOUT_VERSION;
                        d.lastRefill = w.getFullTime();
                        d.terrainDone = true;                            // selbst gesetzt: Gelaende nicht anfassen
                        d.drained = true;
                        Site site = newSite(type, d);
                        site.refill(w);
                        this.plugin.getLogger().info("Ort uebernommen: " + type.id() + " bei " + heart.getX() + " " + heart.getY() + " " + heart.getZ());
                        return site;
                    }
                }
            }
        }
        return "Keine " + type.displayName() + "-Vorlage gefunden. Stell dich an dieselbe Stelle wie beim /place-Befehl.";
    }

    /** Neuer Ort: Sockel, Figur auswuerfeln, registrieren, speichern. */
    Site newSite(SiteType type, SiteData d) {
        Layout l = layout(type, d);
        for (int i = 0; i < l.sockets.size(); i++) d.sockets.add(new SiteData.SocketData());
        Realm realm = Realm.of(d.world == null ? null : Bukkit.getWorld(UUID.fromString(d.world)));
        d.realm = realm.id();                                              // GR3: Welt merken
        if (type.randomKind()) {
            StatueKind kind = Figures.randomFor(realm);                     // GR2: Oberwelt Engel, Nether Teufel
            d.shrineKind = kind.id();
            d.shrineVariant = Figures.pick(Site.figurePlace(type), kind, this.statues.models());   // GR1
        }
        Site site = new Site(this, type, d);
        register(site);
        markDirty();
        return site;
    }

    // =====================================================================
    // Friedhof neben der Kirche (Phase 5)
    // =====================================================================

    /** Friedhof-Bereich in Bauplan-Koordinaten der Kirche: westlich vom Quader, 1 Block Abstand, mittig. */
    public static final int ANNEX_GAP = 1;

    /**
     * Setzt einen zufaelligen Friedhof an die Westseite der Kirche, auf ihre Bodenhoehe (gleich gedreht) und legt
     * ihn als eigenen Ort an (nur Kirchen ohne Friedhof aus aelteren Versionen; neue bringen ihn mit).
     */
    void attachGraveyard(Site church) {
        World w = church.world();
        Layout cl = church.layout();
        Layout gl0 = layout(SiteType.GRAVEYARD);
        ThreadLocalRandom tr = ThreadLocalRandom.current();
        int variant = SiteType.annexVariant(tr.nextDouble(), tr.nextInt(SiteType.GRAVE_VARIANTS));   // 0.48: oder Obstgarten
        int floorY = cl.intIn("terrain", "floor_y", 1) - 1;                  // Bodenblock der Kirche
        int gFloor = gl0.intIn("terrain", "floor_y", 2) - 1;                  // Bodenblock des Friedhofs
        int ax = -gl0.sizeX - ANNEX_GAP, az = (cl.sizeZ - gl0.sizeZ) / 2;
        Block a = church.placement.block(w, new Layout.Vec(ax, 0, az));
        Block b = church.placement.block(w, new Layout.Vec(ax + gl0.sizeX - 1, 0, az + gl0.sizeZ - 1));
        church.data.annex = "graveyard_annex_" + church.data.id;              // auch bei Fehlschlag nicht endlos versuchen
        markDirty();
        Site site = placeGraveyard(w, church.data.annex, Math.min(a.getX(), b.getX()), church.data.oy + floorY - gFloor,
                Math.min(a.getZ(), b.getZ()), church.data.rot, variant);
        if (site != null) {
            Block h = site.heart();
            this.plugin.getLogger().info(site.displayName() + " (Variante " + variant + ") an Kirche " + church.data.id + " angebaut bei "
                    + h.getX() + " " + h.getY() + " " + h.getZ());
        }
    }

    /**
     * /fr graveyard: Friedhof sofort an diese Stelle bauen (ohne Gelaendeanpassung, zum Testen).
     * @return false, wenn der Bauplan fehlt
     */
    public boolean buildGraveyard(World w, String id, int ox, int oy, int oz, int rot, int variant) {
        return placeGraveyard(w, id, ox, oy, oz, rot, variant) != null;
    }

    /** Friedhof-Bauplan setzen (Ecke ox/oy/oz, gedreht) und als Ort anlegen. Null, wenn der Bauplan fehlt. */
    public Site placeGraveyard(World w, String id, int ox, int oy, int oz, int rot, int variant) {
        Layout gl = layout(SiteType.GRAVEYARD, variant);
        org.bukkit.structure.Structure template = this.plugin.getServer().getStructureManager()
                .loadStructure(new NamespacedKey("forgotten_ruins", "forgotten_graveyard_" + variant), false);
        if (template == null) {
            this.plugin.getLogger().warning("Friedhof-Bauplan forgotten_graveyard_" + variant + " fehlt – Datapack aktiv?");
            return null;
        }
        Placement pl = new Placement(ox, oy, oz, rot, gl.sizeX, gl.sizeZ);
        template.place(pl.templateOrigin(w), false, pl.rotation(), org.bukkit.block.structure.Mirror.NONE, 0, 1f,
                new java.util.Random());
        SiteData d = new SiteData();
        d.id = id;
        d.type = SiteType.GRAVEYARD.name();
        d.world = w.getUID().toString();
        d.ox = ox;
        d.oy = oy;
        d.oz = oz;
        d.rot = rot;
        d.variant = variant;
        d.layoutVersion = GRAVEYARD_LAYOUT_VERSION;
        d.lastRefill = w.getFullTime();
        return newSite(SiteType.GRAVEYARD, d);
    }

    /** Friedhof: Variante am Markerblock neben dem Herz ablesen. */
    private int graveyardVariant(World w, Placement pl) {
        Layout l = layout(SiteType.GRAVEYARD);
        if (l.variantMarker == null) return 0;
        Material m = pl.block(w, l.variantMarker).getType();
        for (int v = 0; v < SiteType.GRAVEYARD_MARKERS.length; v++) if (SiteType.GRAVEYARD_MARKERS[v] == m) return v;
        return 0;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /** 0.25: Figuren der Orte (Michael) entfernen, beim Abschalten des Plugins. */
    public void removeFigures() {
        for (Site s : this.sites.values()) s.removeFigures();
    }

    public void tick() {
        this.age++;
        if (this.age % 20 == 0 && !this.pending.isEmpty()) resolvePending();
        for (Site s : this.sites.values()) {
            if (s.isLoaded()) s.tick();
            if (this.age % 20 == 0) s.rangeTick();                          // 0.99.6: Reichweite der Jagd
        }
        if (this.age % 1200 == 0) save();
    }

    // =====================================================================
    // Ereignisse
    // =====================================================================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        UUID dead = event.getPlayer().getUniqueId();
        for (Site s : this.sites.values()) s.onPlayerDied(dead);
    }

    /** Von StatueManager: eine Statue mit Ortsbindung wurde getoetet. */
    public void onStatueKilled(String siteId, int socket, Location where) {
        Site s = site(siteId);
        if (s != null) s.onStatueKilled(socket, where);
    }

    /** Von StatueManager: eine kleine Statue mit Ortsbindung wurde getoetet. */
    public void onSmallKilled(String siteId, int slot) {
        Site s = site(siteId);
        if (s != null) s.onSmallKilled(slot);
    }

    /** Wird ein Spieler gerade von einer Statue eines Ortes gejagt? Liefert die Figuren. */
    public Set<StatueKind> huntersOf(UUID player) {
        Set<StatueKind> out = new HashSet<>();
        String id = player.toString();
        for (Site s : this.sites.values()) {
            for (int i = 0; i < s.data.sockets.size(); i++) {
                if (!id.equals(s.data.sockets.get(i).target)) continue;
                out.add(s.socketKind(s.layout().sockets.get(i)));
            }
        }
        return out;
    }

    /** Eindeutiger Schluessel fuer eine Blockposition innerhalb einer Welt. */
    private static long key(Block b) {
        return ((long) b.getX() & 0x3FFFFFFL) | (((long) b.getZ() & 0x3FFFFFFL) << 26) | (((long) b.getY() & 0xFFFL) << 52);
    }

    /** 0.26: Block (Fallgitter) schuetzen bzw. freigeben. */
    void protect(Block b, boolean on) {
        Set<Long> set = this.protectedBlocks.computeIfAbsent(b.getWorld().getUID(), k -> new HashSet<>());
        if (on) set.add(key(b));
        else set.remove(key(b));
    }

    NamespacedKey keyMichael() {
        return this.keyMichael;
    }

    /** Ort, zu dem dieser Michael-Koerper gehoert (sein Kampf laeuft), sonst null. */
    private Site michaelSite(org.bukkit.entity.Entity e) {
        String id = e.getPersistentDataContainer().get(this.keyMichael, org.bukkit.persistence.PersistentDataType.STRING);
        if (id == null) return null;
        Site s = this.sites.get(id);
        return s != null && s.michaelFight() != null && s.michaelFight().isBody(e.getUniqueId()) ? s : null;
    }

    /**
     * 0.26: Treffer auf Michael. Waffen prallen ab, ausser waehrend des Zerfalls (Schaden wie bei Statuen: Spitzhacke voll,
     * sonst ein Anteil). Der Schild blockt Treffer von vorn. Nur Spieler koennen ihm schaden; /kill und das Aus wirken immer.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMichaelDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(this.keyMichael)) return;
        var c = event.getCause();
        if (c == org.bukkit.event.entity.EntityDamageEvent.DamageCause.KILL || c == org.bukkit.event.entity.EntityDamageEvent.DamageCause.VOID) return;
        Site site = michaelSite(event.getEntity());
        if (site == null || !(event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ev)) {
            event.setCancelled(true);
            return;
        }
        Player attacker = ev.getDamager() instanceof Player p ? p
                : ev.getDamageSource().getCausingEntity() instanceof Player p ? p : null;
        if (attacker == null) {
            event.setCancelled(true);
            return;
        }
        var hit = site.michaelFight().onHit(ev.getDamager().getLocation());
        if (hit != de.patrick.forgottenruins.boss.MichaelBoss.Hit.DAMAGE) {
            event.setCancelled(true);
            return;
        }
        event.setDamage(this.statues.weaponDamage(attacker, ev));
        // 0.99.2: Mehrspieler-Skalierung erst nach dem Waffenschaden (vorher wurde sie hier ueberschrieben)
        de.patrick.forgottenruins.boss.PlayerScaling.scaleHit(event,
                event.getEntity().getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER ? "behemoth" : "michael");
    }

    @EventHandler
    public void onMichaelDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(this.keyMichael)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        Site site = michaelSite(event.getEntity());
        if (site != null) site.onMichaelDeath();
    }

    /** 0.26: Wurftrank des Zerfalls gelandet: macht Michael verwundbar, wenn er nah genug ist. Liefert, ob er getroffen wurde. */
    public boolean decaySplash(Location hit, int ticks) {
        boolean any = false;
        for (Site s : this.sites.values()) {
            if (s.michaelFight() != null && s.michaelFight().splash(hit, ticks)) any = true;
        }
        return any;
    }

    private boolean isProtected(Block b) {
        Set<Long> set = this.protectedBlocks.get(b.getWorld().getUID());
        return set != null && set.contains(key(b));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block b = event.getBlock();
        if (isProtected(b)) {
            event.setCancelled(true);
            return;
        }
        Site shrine = shrineChestAt(b);
        if (shrine != null) shrine.onShrineChestTouched(event.getPlayer());
        desecrate(b, event.getPlayer());
    }

    /** 0.99.6: Block auf einem Friedhof abgebaut (kein Gras, keine Blumen, keine Beutetruhe einer Statue). */
    private void desecrate(Block b, Player p) {
        if (b.isReplaceable() || org.bukkit.Tag.FLOWERS.isTagged(b.getType())) return;
        if (b.getState(false) instanceof Chest c && c.getPersistentDataContainer().has(new NamespacedKey(this.plugin, "devil_loot"))) return;
        for (Site s : List.copyOf(this.sites.values())) {
            if (s.type == SiteType.GRAVEYARD && s.inArea(b.getLocation())) s.onDesecrated(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getInventory().getHolder() instanceof Chest chest)) return;
        if (!(event.getPlayer() instanceof Player p)) return;
        Site shrine = shrineChestAt(chest.getBlock());
        if (shrine != null) shrine.onShrineChestTouched(p);
        Site grave = chestSite(chest.getBlock());
        if (grave != null && grave.type == SiteType.GRAVEYARD) grave.onDesecrated(p);   // 0.99.6: Grabschaendung
    }

    private Site shrineChestAt(Block b) {
        Site s = chestSite(b);
        return s != null && s.type == SiteType.SHRINE ? s : null;
    }

    /** Ort, zu dem diese Truhe gehoert, sonst null. */
    public Site chestSite(Block b) {
        Map<Long, Site> map = this.chests.get(b.getWorld().getUID());
        return map == null ? null : map.get(key(b));
    }

    /** TP11 (0.69): Ueberreste der Bosse (Michaels Schwert als Beutetruhe). */
    private de.patrick.forgottenruins.boss.BossRemnants remnants;

    public void setRemnants(de.patrick.forgottenruins.boss.BossRemnants remnants) {
        this.remnants = remnants;
    }

    public de.patrick.forgottenruins.boss.BossRemnants remnants() {
        return this.remnants;
    }

    public void setLoot(RuinLoot loot) {
        this.loot = loot;
    }

    public RuinLoot loot() {
        return this.loot;
    }

    /** Struktur eines Ortstyps (fuer Karten), null wenn das Datapack fehlt. */
    public Structure structure(SiteType t) {
        return this.structures.get(t);
    }

    /** Zusaetzliche Beute beim ersten Oeffnen einer Truhe: Zerfallstrank, Heilige Glocke, Karte. */
    @EventHandler(ignoreCancelled = true)
    public void onLootGenerate(org.bukkit.event.world.LootGenerateEvent event) {
        if (this.loot == null) return;
        Location at = event.getLootContext().getLocation();
        if (at == null || at.getWorld() == null) return;
        this.loot.onGenerate(event, at, chestSite(at.getBlock()));
    }

    /**
     * In Kirche und Kloster spawnen keine Monster (wie bisher ueber die Struktur des Datapacks; seit S1 baut das Plugin selbst,
     * deshalb hier). Die Statuen-Skelette des Teufels kommen nicht natuerlich und sind nicht betroffen.
     */
    @EventHandler(ignoreCancelled = true)
    public void onMonsterSpawn(org.bukkit.event.entity.CreatureSpawnEvent event) {
        if (event.getSpawnReason() != org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL) return;
        if (!(event.getEntity() instanceof org.bukkit.entity.Enemy)) return;
        Location l = event.getLocation();
        String world = l.getWorld().getUID().toString();
        boolean nether = Realm.of(l.getWorld()) == Realm.NETHER;
        for (Site s : this.sites.values()) {
            if (!s.data.world.equals(world)) continue;
            if (nether) {
                // 0.30 (NE5): im Nether an allen Orten keine fremden Monster (Ghasts, Piglins, Hoglins ...), auch
                // ringsum und weit darueber (Ghasts spawnen in der Luft)
                if (s.nearArea(l, NETHER_MARGIN, NETHER_ABOVE)) {
                    event.setCancelled(true);
                    return;
                }
                continue;
            }
            if (s.type != SiteType.CHURCH && s.type != SiteType.MONASTERY) continue;
            if (s.inArea(l)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** 0.30 (NE5): Schutzabstand um Nether-Orte (waagrecht) und nach oben. */
    private static final int NETHER_MARGIN = 16, NETHER_ABOVE = 32;

    /** Naechster Ort dieses Typs (fuer Karten), null wenn keiner im Umkreis. */
    public Site nearest(Location at, SiteType type, double maxDistance) {
        return nearest(at, type, maxDistance, null);
    }

    /** Wie oben, ohne {@code exclude} (KL3: der angebaute Friedhof zeigt nicht auf die eigene Kirche). */
    public Site nearest(Location at, SiteType type, double maxDistance, Site exclude) {
        Site best = null;
        double bestD = maxDistance * maxDistance;
        for (Site s : this.sites.values()) {
            if (s == exclude || s.type != type || s.world() != at.getWorld()) continue;
            double d = s.center().distanceSquared(at.toVector());
            if (d <= bestD) { bestD = d; best = s; }
        }
        return best;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isProtected);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isProtected);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) if (isProtected(b)) { event.setCancelled(true); return; }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) if (isProtected(b)) { event.setCancelled(true); return; }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (isProtected(event.getBlock())) event.setCancelled(true);   // Wither, Endermen
    }

    /** KL3: Kirche, an die dieser Friedhof angebaut ist, sonst null. */
    public Site churchOf(Site graveyard) {
        if (graveyard == null || graveyard.type != SiteType.GRAVEYARD) return null;
        for (Site s : this.sites.values()) {
            if (s.type == SiteType.CHURCH && graveyard.data.id.equals(s.data.annex)) return s;
        }
        return null;
    }

    /** Naechster Ort zu einer Position (fuer /fr site). */
    public Site nearest(Location at) {
        Site best = null;
        double bestD = Double.MAX_VALUE;
        for (Site s : this.sites.values()) {
            World w = s.world();
            if (w == null || w != at.getWorld()) continue;
            double d = s.center().distanceSquared(at.toVector());
            if (d < bestD) { bestD = d; best = s; }
        }
        return best;
    }

    public int pendingCount() {
        return this.pending.size();
    }
}
