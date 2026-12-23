package de.patrick.forgottenruins.gate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.item.DecoStatues;
import de.patrick.forgottenruins.statue.StatueKind;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.MapDecorations;
import io.papermc.paper.datacomponent.item.MapId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapView;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Phase 6.1: Himmelstor und Hoellentor.
 * <p><b>Seit 0.28 (TO1–TO3)</b> bekommt ein Tor seine Lage erst, wenn die erste Karte zu ihm entsteht. Weitere Karten
 * zeigen auf dasselbe Tor. Es hat 7 Sockel: die sechs Figuren (v0–v5) im Halbkreis, der Mini-Boss in der Mitte, jede
 * Figur auf ihrem eigenen Sockel mit Namensschild. Jede Statue entzuendet eine Feuerschale; mit der siebten beginnt das
 * Ritual, danach oeffnet sich das Portal.
 * <ul>
 *   <li><b>Himmelstor:</b> schwebende Insel in der Oberwelt, 2000 bis 5000 Bloecke vom Spawn, weit genug weg von den
 *       Betten der Spielern. Ritual: der Himmel verdunkelt sich, Glocken laeuten, Blitz.</li>
 *   <li><b>Hoellentor (seit 0.37, Phase 5):</b> schwebende Felsinsel in einer Hoehle des Nethers ({@link HellIsland}),
 *       250 bis 625 Nether-Bloecke von der Spawn-Stelle (x/8, z/8), keine Treppe. Ritual: Grollen, Beben,
 *       Lavafontaenen aus den Feuerschalen, ein Ghast-Schrei.</li>
 *   <li>Der Bau folgt, sobald der Chunk zum ersten Mal geladen wird ({@link GateBuilder}); Zustand in gates.json.</li>
 *   <li>Durchs offene Portal geht es an den Ankunftspunkt der Dimension, dort fuehrt ein immer offenes
 *       Rueckkehrportal wieder vor das Tor.</li>
 *   <li>Schliessen (Kampf gescheitert, Teil 6.4): Portal erlischt, Statuen zerfallen. Besiegt: bleibt offen.</li>
 * </ul>
 */
public final class GateManager implements Listener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** So lange kann man nach einer Portalreise kein Portal benutzen (Ticks). */
    private static final int PORTAL_COOLDOWN = 60;

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final CustomItems items;
    private final DecoStatues decos;
    private final Path file;
    private final Map<DimensionKind, GateData> gates = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, PortalSurface> surfaces = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, PortalSurface> returnSurfaces = new EnumMap<>(DimensionKind.class);
    private final Map<UUID, Integer> cooldown = new HashMap<>();
    /** Geschuetzte Bloecke (Rahmen, Sockel) je Welt. */
    private final Map<UUID, Set<Long>> protectedBlocks = new HashMap<>();
    private final Set<DimensionKind> buildScheduled = new HashSet<>();

    private final int minDistance;
    private final int maxDistance;
    private final int separation;
    private final double mapChance;
    private boolean dirty;
    private int tick;

    public GateManager(JavaPlugin plugin, DimensionManager dims, CustomItems items, DecoStatues decos) {
        this.plugin = plugin;
        this.dims = dims;
        this.items = items;
        this.decos = decos;
        this.file = plugin.getDataFolder().toPath().resolve("gates.json");
        FileConfiguration cfg = plugin.getConfig();
        this.minDistance = cfg.getInt("gates.min-distance", 2000);
        this.maxDistance = Math.max(this.minDistance, cfg.getInt("gates.max-distance", 5000));
        this.separation = cfg.getInt("gates.separation", 1500);
        this.mapChance = cfg.getDouble("gates.map-chance", 0.10);
        this.dryRadius = Math.max(0, cfg.getInt("gates.dry-radius", 48));
        this.bedDistance = Math.max(0, cfg.getInt("gates.bed-distance", 500));
    }

    /** TO1: so weit muss das Himmelstor von jedem Bett (Wiedereinstiegspunkt) eines Spielers entfernt sein. */
    private final int bedDistance;

    /** Welt eines Tors: Himmelstor in der Hauptwelt, Hoellentor im ersten Nether (null, wenn es keinen gibt). */
    private World worldFor(DimensionKind kind) {
        if (kind == DimensionKind.HELL) return de.patrick.forgottenruins.site.NetherLookup.netherWorld();
        return this.plugin.getServer().getWorlds().getFirst();
    }

    /** S3: im Umkreis des Tors kein Meer, Fluss, Strand oder Sumpf. */
    private final int dryRadius;

    // =====================================================================
    // Start, Speichern
    // =====================================================================

    public void start() {
        load();
        for (DimensionKind kind : DimensionKind.values()) {
            World main = worldFor(kind);
            if (main == null) {
                this.plugin.getLogger().warning(gateName(kind) + ": keine passende Welt (kein Nether?), das Tor entsteht nicht.");
                continue;
            }
            GateData d = this.gates.get(kind);
            if (d != null && kind == DimensionKind.HELL && !main.getName().equals(d.world)) {
                // 0.37: Das Hoellentor stand bis 0.36 in der Oberwelt, jetzt im Nether. Das alte bleibt als Ruine.
                this.plugin.getLogger().info(gateName(kind) + ": zieht in den Nether (" + main.getName() + "), das alte Tor bleibt als Ruine.");
                d = null;
            }
            if (d == null) {
                d = freshGate(kind, main);
                this.gates.put(kind, d);
                this.dirty = true;
            }
            if (kind == DimensionKind.HEAVEN && d.placed && !d.built && this.dryRadius > 0 && world(d) != null
                    && de.patrick.forgottenruins.site.WaterFilter.nearWater(world(d), d.x, d.z, this.dryRadius)) {
                // S3: noch nicht gebautes Tor am oder im Wasser -> trockene Stelle suchen
                int[] xz = chooseLocation(world(d), kind);
                this.plugin.getLogger().info(gateName(kind) + " lag am Wasser (" + d.x + " / " + d.z + "), neu festgelegt bei "
                        + xz[0] + " / " + xz[1] + ".");
                d.x = xz[0];
                d.z = xz[1];
                this.dirty = true;
            }
            if (staleWorld(kind, d, main)) {
                d = freshGate(kind, main);
                this.gates.put(kind, d);
                this.dirty = true;
                this.plugin.getLogger().info(gateName(kind) + ": Die Welt ist neu (gates.json stammt aus einer alten Welt). "
                        + "Neu festgelegt bei " + d.x + " / " + d.z + ".");
            }
            if (d.built && d.layout < GateBuilder.layoutVersion(kind)) {
                // aelterer Bauplan: an derselben Stelle neu bauen, sobald der Chunk geladen wird
                // Statuen und "offen" bleiben erhalten: nach dem Neubau stehen dieselben Figuren wieder auf den Sockeln
                if (kind == DimensionKind.HEAVEN && d.layout < 4) {
                    // S7: Der alte Tempel liegt unter der Erde, seine Kapelle steht dort, wo die neue Treppe landen
                    // wuerde. Die Insel entsteht 45 Bloecke weiter noerdlich, der Tempel bleibt als Ruine.
                    d.z -= 45;
                    this.plugin.getLogger().info(gateName(kind) + ": wird zur schwebenden Insel, 45 Blöcke nördlich des alten Tempels.");
                }
                for (String id : d.statues) if (id != null) d.pendingCrumble.add(id);
                d.statues = new String[GateBuilder.slots(kind)];
                d.keepOnRebuild = true;
                d.built = false;
                this.dirty = true;
                this.plugin.getLogger().info(gateName(kind) + ": neuer Bauplan, wird an derselben Stelle neu gebaut.");
            }
            rebuildProtection(kind);
            buildReturnPortal(kind);
            World w = world(d);
            if (needsWork(d) && w != null && w.isChunkLoaded(d.x >> 4, d.z >> 4)) scheduleBuild(kind);
        }
        save();
    }

    /**
     * Stammt der gespeicherte Zustand aus einer anderen (alten) Hauptwelt? Mit gespeicherter UID ein Vergleich;
     * bei aelteren gates.json ohne UID ein Blick auf den mittleren Sockel des Tempels (laedt den Chunk).
     */
    private boolean staleWorld(DimensionKind kind, GateData d, World main) {
        World w = world(d);
        if (w == null) return d.built;
        if (d.worldUid != null) return !d.worldUid.equals(w.getUID().toString());
        if (!d.built) return false;
        int[] ped = GateBuilder.layout(kind).pedestals()[1];
        Material m = w.getBlockAt(d.x + ped[0], d.y + ped[1], d.z + ped[2]).getType();
        boolean ok = m == GateBuilder.pedestal(kind, true) || m == GateBuilder.pedestal(kind, false);
        if (ok) {
            d.worldUid = w.getUID().toString();
            this.dirty = true;
        }
        return !ok;
    }

    private GateData freshGate(DimensionKind kind, World main) {
        GateData d = new GateData();
        d.kind = kind.id();
        d.world = main.getName();
        d.slots = emptySlots(kind);
        d.statues = new String[GateBuilder.slots(kind)];
        this.gates.remove(kind);
        // TO1: Lage erst mit der ersten Karte (Michael bzw. bis Behemoth die Nether-Kloester)
        this.plugin.getLogger().info(gateName(kind) + ": entsteht erst mit der ersten Karte ("
                + (kind == DimensionKind.HEAVEN ? "Michael" : "Nether-Kloster, später Behemoth") + ").");
        return d;
    }

    private static int[] emptySlots(DimensionKind kind) {
        int[] a = new int[GateBuilder.slots(kind)];
        java.util.Arrays.fill(a, -1);
        return a;
    }

    /**
     * TO1: Lage des Tors festlegen, falls noch nicht geschehen (erste Karte). Der Bau folgt, sobald der Chunk geladen
     * wird. Liefert false, wenn die Hauptwelt fehlt.
     */
    public boolean ensurePlaced(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (d == null) return false;
        if (d.placed) return true;
        World w = world(d);
        if (w == null) return false;
        int[] xz = chooseLocation(w, kind);
        if (xz == null) return false;
        d.x = xz[0];
        d.z = xz[1];
        d.placed = true;
        d.worldUid = w.getUID().toString();
        this.dirty = true;
        save();
        this.plugin.getLogger().info(gateName(kind) + " mit der ersten Karte festgelegt bei " + d.x + " / " + d.z
                + " (" + w.getName() + "), entsteht, sobald der Chunk geladen wird.");
        if (w.isChunkLoaded(d.x >> 4, d.z >> 4)) scheduleBuild(kind);
        return true;
    }

    /** TO1: Betten (Wiedereinstiegspunkte) aller Spieler in dieser Welt, als (x, z). */
    private List<int[]> beds(World w) {
        List<int[]> out = new ArrayList<>();
        if (this.bedDistance <= 0) return out;
        Set<UUID> seen = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            seen.add(p.getUniqueId());
            addBed(out, w, p.getRespawnLocation(false));   // ohne Chunk zu laden
        }
        for (org.bukkit.OfflinePlayer op : Bukkit.getOfflinePlayers()) {
            if (seen.contains(op.getUniqueId())) continue;
            try {
                addBed(out, w, op.getRespawnLocation(false));
            } catch (RuntimeException ignored) {
                // Spielerdatei nicht lesbar: ueberspringen
            }
        }
        return out;
    }

    private static void addBed(List<int[]> out, World w, Location l) {
        if (l != null && l.getWorld() != null && l.getWorld().getUID().equals(w.getUID())) out.add(new int[]{l.getBlockX(), l.getBlockZ()});
    }

    private int[] chooseLocation(World w, DimensionKind kind) {
        if (kind == DimensionKind.HELL) return chooseNetherLocation();
        Location spawn = w.getSpawnLocation();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        GateData other = this.gates.get(kind == DimensionKind.HEAVEN ? DimensionKind.HELL : DimensionKind.HEAVEN);
        if (other != null && (!other.placed || !w.getName().equals(other.world))) other = null;   // 0.37: Hoellentor im Nether
        List<int[]> beds = beds(w);
        int[] best = null;
        double bestBed = -1;
        for (int attempt = 0; attempt < 300; attempt++) {
            double angle = r.nextDouble(Math.PI * 2);
            double dist = r.nextDouble(this.minDistance, this.maxDistance + 1.0);
            int x = (int) Math.round(spawn.getX() + Math.cos(angle) * dist);
            int z = (int) Math.round(spawn.getZ() + Math.sin(angle) * dist);
            boolean farEnough = other == null || Math.hypot(x - other.x, z - other.z) >= this.separation;
            if (!farEnough) {
                if (best == null) best = new int[]{x, z};
                continue;
            }
            // TO1: weit genug weg von den Betten der Spieler (dort wohnen sie, dort stehen ihre Bauten)
            double nearestBed = Double.MAX_VALUE;
            for (int[] b : beds) nearestBed = Math.min(nearestBed, Math.hypot(x - b[0], z - b[1]));
            if (nearestBed < this.bedDistance) {
                if (nearestBed > bestBed) {
                    bestBed = nearestBed;
                    best = new int[]{x, z};
                }
                continue;
            }
            // S3: nur auf trockenem Land (kein Meer, Fluss, Strand oder Sumpf in der Naehe)
            if (this.dryRadius > 0 && de.patrick.forgottenruins.site.WaterFilter.nearWater(w, x, z, this.dryRadius)) {
                if (best == null) best = new int[]{x, z};
                continue;
            }
            return new int[]{x, z};
        }
        return best;
    }

    /**
     * 0.37: Hoellentor im Nether, gleiche Entfernung wie das Himmelstor im Massstab des Nethers (Spawn x/8, z/8,
     * Abstand {@code gates.min-distance} bis {@code max-distance} durch 8). Die Hoehe waehlt der Bau ({@link HellIsland}).
     */
    private int[] chooseNetherLocation() {
        Location spawn = this.plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double angle = r.nextDouble(Math.PI * 2);
        double dist = r.nextDouble(this.minDistance / 8.0, this.maxDistance / 8.0 + 1.0);
        return new int[]{(int) Math.round(spawn.getX() / 8 + Math.cos(angle) * dist), (int) Math.round(spawn.getZ() / 8 + Math.sin(angle) * dist)};
    }

    private void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            List<GateData> list = GSON.fromJson(r, new TypeToken<List<GateData>>() {}.getType());
            if (list == null) return;
            for (GateData d : list) {
                try {
                    DimensionKind k = DimensionKind.byId(d.kind);
                    int n = GateBuilder.slots(k);
                    if (d.slots == null || d.slots.length != n) d.slots = emptySlots(k);
                    if (d.statues == null || d.statues.length != n) d.statues = new String[n];
                    if (d.pendingCrumble == null) d.pendingCrumble = new ArrayList<>();
                    if (d.built) d.placed = true;                               // aeltere gates.json: Lage stand fest
                    this.gates.put(k, d);
                } catch (IllegalArgumentException ignored) {
                    // unbekannte Art: ueberspringen
                }
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("gates.json konnte nicht gelesen werden: " + e.getMessage());
        }
    }

    public void save() {
        if (!this.dirty) return;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("gates.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(new ArrayList<>(this.gates.values()), w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        } catch (IOException e) {
            this.plugin.getLogger().warning("gates.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    public void shutdown() {
        for (Ritual r : this.rituals.values()) {
            for (UUID id : r.players) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.resetPlayerTime();
            }
        }
        for (PortalSurface p : this.surfaces.values()) p.remove();
        for (PortalSurface p : this.returnSurfaces.values()) p.remove();
        this.dirty = true;
        save();
    }

    // =====================================================================
    // Abfragen
    // =====================================================================

    public GateData gate(DimensionKind kind) {
        return this.gates.get(kind);
    }

    public static String gateName(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? "Himmelstor" : "Höllentor";
    }

    /** Welche Statuen-Figur dieses Tor oeffnet. */
    public static StatueKind keyKind(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? StatueKind.ENGEL : StatueKind.TEUFEL;
    }

    private World world(GateData d) {
        return d == null ? null : Bukkit.getWorld(d.world);
    }

    /** Stelle vor dem Portal (Blick vom Portal weg), dorthin kehrt man aus der Dimension zurueck. */
    public Location front(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        World w = world(d);
        if (w == null || !d.placed) return null;
        if (!d.built) {
            if (kind == DimensionKind.HELL) return null;                      // im Nether gibt es kein "oben" (Decke)
            int y = w.getHighestBlockYAt(d.x, d.z) + 1;
            return new Location(w, d.x + 0.5, y, d.z + 0.5);
        }
        if (kind == DimensionKind.HELL) {                                    // SH26: suedlich vor dem Kreis, Blick nach Sueden
            return new Location(w, d.x + 0.5, d.y, HellIsland.centerZ(d.z) + HellIsland.PIT_R + 3.5, 0f, 0f);
        }
        GateBuilder.Layout l = GateBuilder.layout(kind);
        return new Location(w, d.x + 0.5, d.y + l.baseDy(), d.z + l.planeDz() + 2.5, 0f, 0f);
    }

    /** Wie viele Kirchentruhen eine Torkarte bekommen (0 bis 1). */
    public double mapChance() {
        return this.mapChance;
    }

    // =====================================================================
    // Bauen
    // =====================================================================

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (DimensionKind kind : DimensionKind.values()) {
            GateData d = this.gates.get(kind);
            if (d == null || !needsWork(d) || !event.getWorld().getName().equals(d.world)) continue;
            if (event.getChunk().getX() == d.x >> 4 && event.getChunk().getZ() == d.z >> 4) scheduleBuild(kind);
        }
    }

    /** Chunks, die fuer einen anstehenden Torbau festgehalten werden. */
    private final List<long[]> gateTickets = new ArrayList<>();

    /** Noch zu bauen oder nachzuruesten? */
    private static boolean needsWork(GateData d) {
        return d.placed && (!d.built || d.decor < GateBuilder.DECOR_VERSION);
    }

    private void scheduleBuild(DimensionKind kind) {
        if (!this.buildScheduled.add(kind)) return;
        // kurz warten, bis die Umgebung fertig generiert ist
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.buildScheduled.remove(kind);
            GateData d = this.gates.get(kind);
            World w = world(d);
            if (d == null || !needsWork(d) || w == null) return;
            // Erst bauen, wenn die ganze Umgebung (Insel, beim Himmel auch die Treppe) geladen ist. Fehlende Chunks im
            // Hintergrund laden; ein Blick in einen fehlenden Chunk wuerde ihn sonst im Hauptthread erzeugen.
            int missing = 0;
            boolean heaven = kind == DimensionKind.HEAVEN;
            int half = heaven ? GateBuilder.islandHalfWidth() + 2 : HellIsland.RX + 12;
            for (int cx = (d.x - half) >> 4; cx <= (d.x + half) >> 4; cx++) {
                for (int cz = (d.z - (heaven ? 36 : 54)) >> 4; cz <= (d.z + (heaven ? 100 : 22)) >> 4; cz++) {
                    if (w.isChunkLoaded(cx, cz)) continue;
                    missing++;
                    final int fx = cx, fz = cz;
                    w.getChunkAtAsync(cx, cz, true, false).thenAccept(ch -> {   // festhalten bis zum Bau
                        if (ch != null && w.addPluginChunkTicket(fx, fz, this.plugin)) this.gateTickets.add(new long[]{fx, fz});
                    });
                }
            }
            if (missing > 0) {
                scheduleBuild(kind);                                       // gleich noch einmal pruefen
                return;
            }
            if (d.built) {                                                  // nur nachruesten (Altaere, Treppe)
                GateBuilder.retrofit(w, kind, d.x, d.z, d.y);
                d.decor = GateBuilder.DECOR_VERSION;
                this.dirty = true;
                save();
                this.plugin.getLogger().info(gateName(kind) + ": Podeste an den Sockeln" + (kind == DimensionKind.HEAVEN ? " und Treppe" : "") + " nachgerüstet.");
            } else {
                build(kind, w, d.x, d.z);
            }
            for (long[] t : this.gateTickets) w.removePluginChunkTicket((int) t[0], (int) t[1], this.plugin);
            this.gateTickets.clear();
        }, 40L);
    }

    /**
     * 0.37: Bau jetzt anstossen, auch ohne Spieler in der Naehe (/fr gate tp vor dem Bau). Laedt den Chunk der Torstelle
     * im Hintergrund, der Rest laeuft wie beim ersten Laden. False, wenn es nichts zu bauen gibt.
     */
    public boolean requestBuild(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        World w = world(d);
        if (d == null || w == null || !needsWork(d)) return false;
        w.getChunkAtAsync(d.x >> 4, d.z >> 4, true).thenRun(() -> scheduleBuild(kind));
        return true;
    }

    /** Tempel an dieser Stelle bauen (auch fuer /fr gate build). Ein vorhandener Zustand wird zurueckgesetzt. */
    public void build(DimensionKind kind, World w, int gx, int gz) {
        GateData d = this.gates.get(kind);
        boolean keep = d.keepOnRebuild;
        int[] keptSlots = keep && d.slots.length == GateBuilder.slots(kind) ? d.slots.clone() : emptySlots(kind);
        boolean keptOpen = keep && d.open;
        // Neubau einer schon schwebenden Insel an derselben Stelle: gleiche Hoehe (sonst laege die neue ueber der alten)
        int keepF = keep && d.layout >= GateBuilder.layoutVersion(kind) - (kind == DimensionKind.HEAVEN ? 3 : 0) && d.x == gx && d.z == gz ? d.y : 0;
        if (d.built) close(kind, true, true);
        d.world = w.getName();
        d.x = gx;
        d.z = gz;
        d.placed = true;
        GateBuilder.Built built = GateBuilder.buildTemple(w, kind, gx, gz, keepF);
        d.y = built.f();
        d.sx = built.smokeX();
        d.sy = built.smokeY();
        d.sz = built.smokeZ();
        d.built = true;
        d.worldUid = w.getUID().toString();
        d.layout = GateBuilder.layoutVersion(kind);
        d.decor = GateBuilder.DECOR_VERSION;
        d.open = false;
        d.slots = emptySlots(kind);
        d.statues = new String[GateBuilder.slots(kind)];
        d.keepOnRebuild = false;
        // Nach einem Neubau wegen neuem Bauplan: dieselben Statuen wieder aufstellen, offen bleibt offen
        int[][] peds = GateBuilder.layout(kind).pedestals();
        for (int i = 0; i < peds.length; i++) {
            if (keptSlots[i] < 0) continue;
            Location at = new Location(w, gx + peds[i][0] + 0.5, d.y + peds[i][1] + 1, gz + peds[i][2] + 0.5);
            Interaction a = this.decos.placeFinished(at, keyKind(kind), keptSlots[i], gateFinish(kind),
                    GateBuilder.pedestalYaw(kind, i), 0);                        // 0.99.4: schon gereinigt
            d.slots[i] = keptSlots[i];
            d.statues[i] = a.getUniqueId().toString();
            GateBuilder.set(w, gx + peds[i][0], d.y + peds[i][1], gz + peds[i][2], GateBuilder.pedestal(kind, true));
        }
        d.open = keptOpen || d.conquered || d.filled() == peds.length;
        if (kind == DimensionKind.HELL && d.open) HellIsland.openPit(w, gx, gz, d.y);   // SH26: Schlund offen
        this.dirty = true;
        rebuildProtection(kind);
        updateBowls(kind, w, d);
        save();
        this.plugin.getLogger().info(gateName(kind) + " gebaut bei " + gx + " " + d.y + " " + gz + "."
                + (keep ? " Statuen: " + d.filled() + " / " + peds.length + ", " + (d.open ? "offen." : "zu.") : ""));
    }

    private void buildReturnPortal(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (d == null || !this.dims.enabled()) return;
        Location a = this.dims.arrival(kind);
        if (a == null) return;
        int rx = a.getBlockX(), ry = a.getBlockY(), rz = a.getBlockZ() + 3;
        String dimUid = a.getWorld().getUID().toString();
        if (!d.returnBuilt || d.rx != rx || d.ry != ry || d.rz != rz || d.returnLayout < GateBuilder.LAYOUT_VERSION
                || !dimUid.equals(d.returnWorldUid)) {
            GateBuilder.returnPortal(a.getWorld(), kind, rx, ry, rz);
            d.returnBuilt = true;
            d.returnWorldUid = dimUid;
            d.returnLayout = GateBuilder.LAYOUT_VERSION;
            d.rx = rx;
            d.ry = ry;
            d.rz = rz;
            this.dirty = true;
            this.plugin.getLogger().info("Rückkehrportal in " + kind.displayName() + " bei " + rx + " " + ry + " " + rz + ".");
        }
        rebuildProtection(kind);
    }

    private void rebuildProtection(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (d == null) return;
        World w = world(d);
        if (w != null && d.built) {
            Set<Long> set = this.protectedBlocks.computeIfAbsent(w.getUID(), k -> new HashSet<>());
            GateBuilder.Layout l = GateBuilder.layout(kind);
            for (int[] b : GateBuilder.protectedBlocks(kind, d.x, d.y + l.baseDy(), d.z + l.planeDz(), d.y, d.x, d.z, true)) {
                set.add(key(b[0], b[1], b[2]));
            }
        }
        World dw = this.dims.world(kind);
        if (dw != null && d.returnBuilt) {
            Set<Long> set = this.protectedBlocks.computeIfAbsent(dw.getUID(), k -> new HashSet<>());
            for (int[] b : GateBuilder.protectedBlocks(kind, d.rx, d.ry, d.rz, 0, 0, 0, false)) set.add(key(b[0], b[1], b[2]));
        }
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private boolean isProtected(Block b) {
        Set<Long> set = this.protectedBlocks.get(b.getWorld().getUID());
        return set != null && set.contains(key(b.getX(), b.getY(), b.getZ()));
    }

    // =====================================================================
    // Statuen aufstellen
    // =====================================================================

    /**
     * Welcher Sockel eines gebauten Tors ist dieser Block? Null, wenn keiner. Saeule und Namensschild des Podests zaehlen
     * mit (0.28.1), damit ein Klick daneben nicht ins Leere geht.
     */
    private int[] pedestalAt(Block b) {
        for (DimensionKind kind : DimensionKind.values()) {
            GateData d = this.gates.get(kind);
            if (d == null || !d.built || !b.getWorld().getName().equals(d.world)) continue;
            int[][] peds = GateBuilder.layout(kind).pedestals();
            for (int i = 0; i < peds.length; i++) {
                if (b.getX() == d.x + peds[i][0] && b.getY() == d.y + peds[i][1] && b.getZ() == d.z + peds[i][2]) {
                    return new int[]{kind.ordinal(), i};
                }
                int[] sign = GateBuilder.signAt(kind, d.x, d.z, d.y, i);
                if (b.getX() == sign[0] && b.getY() == sign[1] && b.getZ() == sign[2]) return new int[]{kind.ordinal(), i};
                for (int[] c : GateBuilder.podiumCore(kind, d.x, d.z, d.y, i)) {
                    if (b.getX() == c[0] && b.getY() == c[1] && b.getZ() == c[2]) return new int[]{kind.ordinal(), i};
                }
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPedestalClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        int[] hit = pedestalAt(event.getClickedBlock());
        if (hit == null) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        if (event.getHand() != EquipmentSlot.HAND) return;
        DimensionKind kind = DimensionKind.values()[hit[0]];
        int slot = hit[1];
        GateData d = this.gates.get(kind);
        Player p = event.getPlayer();
        StatueKind need = keyKind(kind);

        if (d.conquered || d.open) {
            p.sendActionBar(Component.text("Das Tor steht offen.", NamedTextColor.GRAY));
            return;
        }
        if (d.slots[slot] >= 0) {
            p.sendActionBar(Component.text("Auf diesem Sockel steht schon eine Statue.", NamedTextColor.GRAY));
            return;
        }
        ItemStack stack = event.getItem();
        CustomItems.TrophyData t = this.items.trophyData(stack);
        int want = GateBuilder.slotVariant(kind, slot);
        if (this.rituals.containsKey(kind)) {
            p.sendActionBar(Component.text("Das Ritual hat begonnen …", color(kind)));
            return;
        }
        // TO2: fester Sockel je Figur
        String name = de.patrick.forgottenruins.statue.Figures.name(need, want);
        if (t == null || t.kind() != need || t.variant() != want) {
            p.sendActionBar(Component.text("Hier gehört " + name + " hin.", NamedTextColor.GRAY));
            return;
        }
        int[] pp = GateBuilder.layout(kind).pedestals()[slot];
        Block ped = event.getClickedBlock().getWorld().getBlockAt(d.x + pp[0], d.y + pp[1], d.z + pp[2]);   // auch bei Klick auf Saeule/Schild
        Location at = ped.getLocation().add(0.5, 1, 0.5);
        Interaction anchor = this.decos.place(at, t, GateBuilder.pedestalYaw(kind, slot), true);
        if (p.getGameMode() != GameMode.CREATIVE) stack.subtract();
        d.slots[slot] = t.variant();
        d.statues[slot] = anchor.getUniqueId().toString();
        this.dirty = true;
        int n = d.filled();
        int total = d.slots.length;
        World w = ped.getWorld();
        w.playSound(at, "minecraft:block.stone.place", SoundCategory.BLOCKS, 1.0f, 0.7f);
        ped.setType(GateBuilder.pedestal(kind, true), false);
        GateSockets.place(kind, w, ped.getX(), ped.getY(), ped.getZ(), slot, true);   // TP7: Sockel leuchtet auf
        w.spawnParticle(kind == DimensionKind.HEAVEN ? Particle.END_ROD : Particle.FLAME, ped.getLocation().add(0.5, 0.6, 0.5),
                30, 0.45, 0.35, 0.45, 0.03);
        if (kind == DimensionKind.HEAVEN) w.spawnParticle(Particle.DUST, ped.getLocation().add(0.5, 0.6, 0.5), 30, 0.45, 0.35, 0.45, 0,
                new Particle.DustOptions(Color.fromRGB(255, 214, 90), 1.0f));
        else w.spawnParticle(Particle.LAVA, ped.getLocation().add(0.5, 0.9, 0.5), 8, 0.35, 0.2, 0.35, 0);
        lightBowls(kind, w, d, slot);
        // 0.99.4: 1 s nach dem Aufstellen wird die Statue langsam zur makellosen Fassung (wie in Himmel und Hoelle)
        this.decos.restore(anchor.getUniqueId(), gateFinish(kind),
                de.patrick.forgottenruins.BalanceFile.i("gates.restore-delay-ticks", 20),
                de.patrick.forgottenruins.BalanceFile.i("gates.restore-ticks", 60));
        if (n < total) {
            w.playSound(frameCenter(kind), kind == DimensionKind.HEAVEN ? "minecraft:block.beacon.ambient" : "minecraft:block.respawn_anchor.charge",
                    SoundCategory.BLOCKS, 1.5f, 0.5f + 0.1f * n);
            p.sendActionBar(Component.text(de.patrick.forgottenruins.statue.Figures.name(need, t.variant())
                    + " steht. Eine Feuerschale brennt … (" + n + " / " + total + ")", color(kind)));
        } else {
            startRitual(kind);
        }
        save();
    }

    /** Feuerschalen und Kerzenlicht duerfen nicht von Hand geloescht oder entzuendet werden. */
    @EventHandler(priority = EventPriority.LOW)
    public void onProtectedClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        Block b = event.getClickedBlock();
        if (!isProtected(b) || pedestalAt(b) != null) return;
        String n = b.getType().name();
        if (!(b.getBlockData() instanceof org.bukkit.block.data.Lightable) && !n.contains("CAULDRON")) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
    }

    // =====================================================================
    // TO3: Feuerschalen und Ritual
    // =====================================================================

    /** Feuerschale(n) eines Sockels an- bzw. ausmachen: leerer Kessel bzw. Lavakessel (0.28.1). */
    private void setBowls(DimensionKind kind, World w, GateData d, int slot, boolean lit) {
        for (int[] b : GateBuilder.bowls(kind, slot)) {
            Block bowl = w.getBlockAt(d.x + b[0], d.y + b[1] + 1, d.z + b[2]);
            Material want = lit ? Material.LAVA_CAULDRON : Material.CAULDRON;
            Material m = bowl.getType();
            if (m != want && (m == Material.CAULDRON || m == Material.LAVA_CAULDRON || m == Material.WATER_CAULDRON
                    || m == Material.POWDER_SNOW_CAULDRON || m.isAir())) bowl.setType(want, false);
        }
    }

    /** Flammen ueber brennenden Feuerschalen (Partikel, der Lavakessel selbst leuchtet nur). */
    private void bowlFlames(DimensionKind kind, World w, GateData d) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < d.slots.length; i++) {
            if (!d.open && d.slots[i] < 0) continue;
            for (int[] b : GateBuilder.bowls(kind, i)) {
                double x = d.x + b[0] + 0.5, y = d.y + b[1] + 2.0, z = d.z + b[2] + 0.5;
                w.spawnParticle(Particle.FLAME, x, y, z, 2, 0.18, 0.05, 0.18, 0.01);
                w.spawnParticle(Particle.SMALL_FLAME, x, y + 0.2, z, 2, 0.15, 0.15, 0.15, 0.01);
                if (r.nextInt(4) == 0) {
                    if (kind == DimensionKind.HEAVEN) w.spawnParticle(Particle.END_ROD, x, y + 0.4, z, 1, 0.1, 0.2, 0.1, 0.02);
                    else w.spawnParticle(Particle.LARGE_SMOKE, x, y + 0.4, z, 1, 0.1, 0.2, 0.1, 0.01);
                }
            }
        }
    }

    private void lightBowls(DimensionKind kind, World w, GateData d, int slot) {
        setBowls(kind, w, d, slot, true);
        for (int[] b : GateBuilder.bowls(kind, slot)) {
            Location l = new Location(w, d.x + b[0] + 0.5, d.y + b[1] + 1.4, d.z + b[2] + 0.5);
            w.spawnParticle(Particle.FLAME, l, 25, 0.25, 0.3, 0.25, 0.04);
            w.spawnParticle(kind == DimensionKind.HEAVEN ? Particle.END_ROD : Particle.LAVA, l, 10, 0.2, 0.5, 0.2, 0.05);
            w.playSound(l, "minecraft:item.firecharge.use", SoundCategory.BLOCKS, 1.0f, 0.8f);
        }
    }

    /** Alle Feuerschalen passend zu den Sockeln (offen: alle an). Heilt auch geloeschte Schalen. */
    private void updateBowls(DimensionKind kind, World w, GateData d) {
        if (w == null || !d.built) return;
        for (int i = 0; i < d.slots.length; i++) setBowls(kind, w, d, i, d.open || d.slots[i] >= 0);
        GateSockets.sync(kind, w, d);                                       // TP7 (0.74): Buesten-Sockel
    }

    /** Laufendes Ritual (TO3) eines Tors: Ticks seit Beginn, betroffene Spieler (Himmel verdunkelt, Boden bebt). */
    private static final class Ritual {
        int t;
        final Set<UUID> players = new HashSet<>();
        final Map<UUID, Long> startTime = new HashMap<>();
    }

    private final Map<DimensionKind, Ritual> rituals = new EnumMap<>(DimensionKind.class);
    /** Laenge des Rituals in Ticks. Himmel: verdunkeln, Glocken, Blitz und Oeffnen, aufhellen. Hoelle: Grollen, Beben,
     * Lavafontaenen, Ghast-Schrei und Oeffnen, Nachbeben. */
    private static final int RITUAL_DARK = 60, RITUAL_OPEN = 130, RITUAL_END = 200;
    private static final long MIDNIGHT = 18000L, NOON = 6000L;

    /** 0.99.4: Nacht (Monde sichtbar) – dann wechselt das Himmelstor-Ritual zum Tag statt zur Mitternacht. */
    private static boolean isNight(long time) {
        long t = Math.floorMod(time, 24000L);
        return t >= 12500L && t <= 23500L;
    }

    private void startRitual(DimensionKind kind) {
        this.rituals.put(kind, new Ritual());
        Location c = frameCenter(kind);
        c.getWorld().playSound(c, "minecraft:block.beacon.power_select", SoundCategory.BLOCKS, 2.0f, 0.5f);
        for (Player p : c.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(c) < 64 * 64) {
                p.sendActionBar(Component.text(kind == DimensionKind.HEAVEN ? (isNight(p.getPlayerTime())
                        ? "Alle sieben stehen. Der Himmel erstrahlt …" : "Alle sieben stehen. Der Himmel verdunkelt sich …")
                        : "Alle sieben stehen. Tief unten beginnt es zu grollen …", color(kind)));
            }
        }
    }

    /** Ein Schritt des Rituals (jeden Tick). */
    private void tickRituals() {
        if (this.rituals.isEmpty()) return;
        for (DimensionKind kind : List.copyOf(this.rituals.keySet())) {
            Ritual r = this.rituals.get(kind);
            GateData d = this.gates.get(kind);
            World w = world(d);
            if (w == null || !d.built) {
                endRitual(kind, r);
                continue;
            }
            r.t++;
            Location c = frameCenter(kind);
            if (kind == DimensionKind.HEAVEN) heavenRitual(r, d, w, c);
            else hellRitual(r, d, w, c);
            if (r.t == RITUAL_OPEN) open(kind);
            if (r.t >= RITUAL_END) endRitual(kind, r);
        }
    }

    /** Himmel: fuer Spieler in der Naehe wird es Mitternacht, Lichtfaeden zum Portal, drei Glockenschlaege, Blitz. */
    private void heavenRitual(Ritual r, GateData d, World w, Location c) {
        // Spieler in der Naehe: Himmel zur Mitternacht hin verdunkeln, danach wieder aufhellen
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(c) > 96 * 96) continue;
            if (r.players.add(p.getUniqueId())) r.startTime.put(p.getUniqueId(), w.getTime());
            long from = r.startTime.get(p.getUniqueId());
            double k;
            if (r.t <= RITUAL_DARK) k = r.t / (double) RITUAL_DARK;
            else if (r.t <= RITUAL_OPEN + 20) k = 1.0;
            else k = Math.max(0.0, 1.0 - (r.t - RITUAL_OPEN - 20) / (double) (RITUAL_END - RITUAL_OPEN - 20));
            // vorwaerts bis Mitternacht; ist es schon Nacht, vorwaerts bis Mittag (0.99.4), damit man den Wechsel sieht
            long goal = isNight(from) ? NOON : MIDNIGHT;
            long target = from + Math.floorMod(goal - from, 24000L);
            p.setPlayerTime(Math.round(from + (target - from) * k), false);
        }
        // Lichtfaeden von den Feuerschalen zum Portal
        if (r.t <= RITUAL_OPEN && r.t % 3 == 0) {
            for (int i = 0; i < d.slots.length; i++) {
                for (int[] b : GateBuilder.bowls(DimensionKind.HEAVEN, i)) {
                    double bx = d.x + b[0] + 0.5, by = d.y + b[1] + 1.6, bz = d.z + b[2] + 0.5;
                    double f = ThreadLocalRandom.current().nextDouble();
                    w.spawnParticle(Particle.END_ROD, bx + (c.getX() - bx) * f, by + (c.getY() - by) * f,
                            bz + (c.getZ() - bz) * f, 1, 0.05, 0.05, 0.05, 0.0);
                }
            }
        }
        if (r.t == RITUAL_DARK || r.t == RITUAL_DARK + 25 || r.t == RITUAL_DARK + 50) {
            // drei Glockenschlaege, tief und weit hoerbar
            w.playSound(c, "minecraft:block.bell.use", SoundCategory.BLOCKS, 4.0f, 0.5f);
            w.playSound(c, "minecraft:block.bell.resonate", SoundCategory.BLOCKS, 2.0f, 0.6f);
            w.spawnParticle(Particle.END_ROD, c, 40, 2.5, 3.0, 0.4, 0.03);
        }
        if (r.t == RITUAL_OPEN) {
            w.strikeLightningEffect(new Location(w, d.x + 0.5, d.y + GateBuilder.layout(DimensionKind.HEAVEN).openingTop() + 3, c.getZ()));
        }
    }

    /**
     * Hoelle (0.37): tiefes Grollen in Wellen, der Boden bebt (Stoesse und Staub unter den Fuessen der Spieler in der
     * Naehe), Glutfaeden zum Portal, aus den Feuerschalen schiessen Lavafontaenen, zum Oeffnen ein Ghast-Schrei.
     */
    private void hellRitual(Ritual r, GateData d, World w, Location c) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (r.t == 1 || r.t == RITUAL_DARK - 20 || r.t == RITUAL_DARK + 20 || r.t == RITUAL_OPEN - 25) {
            w.playSound(c, "minecraft:ambient.basalt_deltas.mood", SoundCategory.AMBIENT, 4.0f, 0.5f);
            w.playSound(c, "minecraft:entity.warden.roar", SoundCategory.HOSTILE, 2.5f, 0.5f);
            w.playSound(c, "minecraft:block.respawn_anchor.deplete", SoundCategory.BLOCKS, 2.0f, 0.5f);
        }
        // Beben: staerker, je naeher das Oeffnen kommt; danach Nachbeben
        int strength = r.t < RITUAL_OPEN ? 1 + r.t * 3 / RITUAL_OPEN : r.t < RITUAL_OPEN + 30 ? 2 : 0;
        if (strength > 0 && r.t % 5 == 0) {
            org.bukkit.block.data.BlockData dust = Material.BLACKSTONE.createBlockData();
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(c) > 48 * 48) continue;
                if (r.players.add(p.getUniqueId())) r.startTime.put(p.getUniqueId(), 0L);
                if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new org.bukkit.util.Vector(
                        rnd.nextDouble(-0.06, 0.06) * strength, 0.08 * strength, rnd.nextDouble(-0.06, 0.06) * strength)));
                w.spawnParticle(Particle.BLOCK, p.getLocation(), 12 * strength, 0.8, 0.1, 0.8, 0.0, dust);
            }
            w.spawnParticle(Particle.BLOCK, c.clone().add(0, 4, 0), 20 * strength, 3.0, 2.0, 0.5, 0.0, dust);
        }
        // Glutfaeden von den Feuerschalen zum Portal
        if (r.t <= RITUAL_OPEN && r.t % 3 == 0) {
            for (int i = 0; i < d.slots.length; i++) {
                for (int[] b : GateBuilder.bowls(DimensionKind.HELL, i)) {
                    double bx = d.x + b[0] + 0.5, by = d.y + b[1] + 1.6, bz = d.z + b[2] + 0.5;
                    double f = rnd.nextDouble();
                    w.spawnParticle(Particle.FLAME, bx + (c.getX() - bx) * f, by + (c.getY() - by) * f, bz + (c.getZ() - bz) * f, 1, 0.05, 0.05, 0.05, 0.0);
                }
            }
        }
        // Lavafontaenen aus den Feuerschalen
        if (r.t >= RITUAL_DARK && r.t <= RITUAL_OPEN + 20 && r.t % 4 == 0) {
            for (int i = 0; i < d.slots.length; i++) {
                for (int[] b : GateBuilder.bowls(DimensionKind.HELL, i)) {
                    Location l = new Location(w, d.x + b[0] + 0.5, d.y + b[1] + 2.0, d.z + b[2] + 0.5);
                    w.spawnParticle(Particle.LAVA, l, 6, 0.15, 0.1, 0.15, 0.0);
                    w.spawnParticle(Particle.FALLING_LAVA, l.clone().add(0, 1.5, 0), 4, 0.4, 0.6, 0.4, 0.0);
                    w.spawnParticle(Particle.FLAME, l, 6, 0.1, 0.8, 0.1, 0.08);
                    if (rnd.nextInt(3) == 0) w.playSound(l, "minecraft:block.lava.pop", SoundCategory.BLOCKS, 1.2f, 0.6f + rnd.nextFloat() * 0.4f);
                }
            }
        }
        // SH26: die Linien gluehen von den Sockeln nach innen auf, dann reisst die Flaeche im Kreis
        if (r.t >= 10 && r.t <= RITUAL_DARK + 10 && r.t % 2 == 0) {
            double minR = 20.0 * (1.0 - (r.t - 10) / (double) RITUAL_DARK);
            HellIsland.paintLines(w, d.x, d.z, d.y, Material.SHROOMLIGHT, minR);
            if (r.t % 10 == 0) w.playSound(c, "minecraft:block.fire.ambient", SoundCategory.BLOCKS, 2.0f, 0.5f);
        }
        if (r.t > RITUAL_DARK + 10 && r.t < RITUAL_OPEN && r.t % 3 == 0) {
            List<int[]> cells = HellIsland.pitCells(d.x, d.z);
            for (int k = 0; k < 4; k++) {
                int[] cell = cells.get(rnd.nextInt(cells.size()));
                Block b = w.getBlockAt(cell[0], d.y - 1, cell[1]);
                if (b.getType() != Material.SHROOMLIGHT && b.getType() != Material.RED_NETHER_BRICKS) b.setType(Material.MAGMA_BLOCK, false);
                w.spawnParticle(Particle.LAVA, cell[0] + 0.5, d.y + 0.1, cell[1] + 0.5, 2, 0.2, 0.0, 0.2, 0.0);
            }
            if (r.t % 9 == 0) w.playSound(c, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 2.5f, 0.5f);
        }
        if (r.t == RITUAL_OPEN) {
            w.playSound(c, "minecraft:entity.ghast.scream", SoundCategory.HOSTILE, 4.0f, 0.6f);
            w.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 2.0f, 0.5f);
            w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
            w.spawnParticle(Particle.LAVA, c, 60, 2.5, 3.0, 0.5, 0.0);
        }
    }

    private void endRitual(DimensionKind kind, Ritual r) {
        this.rituals.remove(kind);
        for (UUID id : r.players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.resetPlayerTime();
        }
        GateData d = this.gates.get(kind);
        if (d != null && d.built && !d.open && d.filled() == d.slots.length) open(kind);   // abgebrochen: trotzdem oeffnen
        if (kind == DimensionKind.HELL && d != null && d.built) {                        // SH26: Linien wieder rot
            World w = world(d);
            if (w != null) HellIsland.paintLines(w, d.x, d.z, d.y, Material.RED_NETHER_BRICKS, 0);
        }
    }

    /** 0.99.4: Fassung der Statuen auf den Torsockeln (gereinigt wie in Himmel bzw. Hoelle). */
    private static de.patrick.forgottenruins.statue.StatueModels.Finish gateFinish(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? de.patrick.forgottenruins.statue.StatueModels.Finish.HEAVEN
                : de.patrick.forgottenruins.statue.StatueModels.Finish.HELL;
    }

    private static NamedTextColor color(DimensionKind kind) {
        return kind == DimensionKind.HEAVEN ? NamedTextColor.GOLD : NamedTextColor.RED;
    }

    // =====================================================================
    // Oeffnen, Schliessen, Besiegt
    // =====================================================================

    /** Portal oeffnen (dritte Statue oder /fr gate open). */
    public void open(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (d == null || !d.built) return;
        d.open = true;
        this.dirty = true;
        Location c = frameCenter(kind);
        World w = c.getWorld();
        if (kind == DimensionKind.HEAVEN) {
            w.playSound(c, "minecraft:block.bell.use", SoundCategory.BLOCKS, 3.0f, 0.7f);
            w.playSound(c, "minecraft:block.beacon.activate", SoundCategory.BLOCKS, 2.0f, 0.8f);
            w.spawnParticle(Particle.END_ROD, c, 120, 2.0, 2.0, 0.3, 0.08);
        } else {
            collapsePit(w, d);
            w.playSound(c, "minecraft:entity.wither.ambient", SoundCategory.HOSTILE, 2.0f, 0.4f);
            w.playSound(c, "minecraft:block.respawn_anchor.charge", SoundCategory.BLOCKS, 2.0f, 0.5f);
            w.spawnParticle(Particle.FLAME, c, 120, 2.0, 2.0, 0.3, 0.05);
            w.spawnParticle(Particle.LARGE_SMOKE, c, 40, 2.0, 2.0, 0.3, 0.02);
        }
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(c) < 40 * 40) {
                p.sendActionBar(Component.text(gateName(kind) + " ist offen.", color(kind)));
            }
        }
        save();
    }

    /** Markierung der herabstuerzenden Bruchstuecke (setzen sich nirgends ab). */
    private final org.bukkit.NamespacedKey debrisKey = new org.bukkit.NamespacedKey("forgotten_ruins", "pit_debris");

    /**
     * SH26: Alles innerhalb des Kreises bricht ein. Die oberste Lage stuerzt als fallende Bloecke in den Schlund (sie
     * setzen sich nirgends ab und verschwinden), die Lage darunter verschwindet sofort.
     */
    private void collapsePit(World w, GateData d) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        List<org.bukkit.entity.FallingBlock> debris = new ArrayList<>();
        for (int[] c : HellIsland.pitCells(d.x, d.z)) {
            Block top = w.getBlockAt(c[0], d.y - 1, c[1]);
            org.bukkit.block.data.BlockData bd = top.getBlockData();
            boolean solid = !top.getType().isAir();
            top.setType(Material.AIR, false);
            w.getBlockAt(c[0], d.y - 2, c[1]).setType(Material.AIR, false);
            if (!solid) continue;
            org.bukkit.entity.FallingBlock fb = w.spawn(new Location(w, c[0] + 0.5, d.y - 1, c[1] + 0.5), org.bukkit.entity.FallingBlock.class, e -> {
                e.setBlockData(bd);
                e.setDropItem(false);
                e.setCancelDrop(true);
                e.setHurtEntities(false);
                e.setPersistent(false);
                e.getPersistentDataContainer().set(this.debrisKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            });
            fb.setVelocity(new org.bukkit.util.Vector(rnd.nextDouble(-0.04, 0.04), -rnd.nextDouble(0.0, 0.25), rnd.nextDouble(-0.04, 0.04)));
            debris.add(fb);
        }
        Location c = frameCenter(DimensionKind.HELL);
        w.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 3.0f, 0.4f);
        w.playSound(c, "minecraft:block.basalt.break", SoundCategory.BLOCKS, 3.0f, 0.5f);
        w.spawnParticle(Particle.BLOCK, c, 200, 4.0, 0.5, 4.0, 0.0, Material.BLACKSTONE.createBlockData());
        w.spawnParticle(Particle.LARGE_SMOKE, c, 80, 4.0, 1.0, 4.0, 0.03);
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for (org.bukkit.entity.FallingBlock fb : debris) if (fb.isValid()) fb.remove();
        }, 100L);
    }

    /**
     * Portal schliessen: erlischt, die Statuen zerfallen zu Staub (Kampf gescheitert, Teil 6.4).
     * Ein besiegtes Tor bleibt offen, ausser {@code force}.
     */
    public boolean close(DimensionKind kind, boolean crumble, boolean force) {
        GateData d = this.gates.get(kind);
        if (d == null || (d.conquered && !force)) return false;
        d.open = false;
        if (force) d.conquered = false;
        Ritual running = this.rituals.remove(kind);
        if (running != null) for (UUID id : running.players) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null) pl.resetPlayerTime();
        }
        World w = world(d);
        for (int i = 0; i < d.slots.length; i++) {
            String id = d.statues[i];
            if (id != null && crumble) {
                boolean done = false;
                try {
                    done = this.decos.crumble(UUID.fromString(id), true);
                } catch (IllegalArgumentException ignored) {
                    done = true;
                }
                if (!done) d.pendingCrumble.add(id);
            }
            d.slots[i] = -1;
            d.statues[i] = null;
            if (w != null && d.built) {
                int[] p = GateBuilder.layout(kind).pedestals()[i];
                GateBuilder.set(w, d.x + p[0], d.y + p[1], d.z + p[2], GateBuilder.pedestal(kind, false));
            }
        }
        PortalSurface s = this.surfaces.remove(kind);
        if (s != null) s.remove();
        if (kind == DimensionKind.HELL && w != null && d.built) HellIsland.sealPit(w, d.x, d.z, d.y);   // SH26: Deckel wieder zu
        updateBowls(kind, w, d);                                             // TO3: Feuerschalen erloeschen
        if (w != null && d.built) w.playSound(frameCenter(kind), "minecraft:block.beacon.deactivate", SoundCategory.BLOCKS, 2.0f, 0.6f);
        this.dirty = true;
        save();
        return true;
    }

    /** Boss besiegt (Teil 6.4): Portal bleibt fuer immer offen, Statuen bleiben als Deko. */
    public void conquer(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (d == null) return;
        d.conquered = true;
        d.open = true;
        this.dirty = true;
        save();
    }

    /** Zerfall nachholen, wenn die Statuen beim Schliessen nicht geladen waren. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (GateData d : this.gates.values()) {
            if (d.pendingCrumble.isEmpty() || !event.getWorld().getName().equals(d.world)) continue;
            for (Entity e : event.getEntities()) {
                if (d.pendingCrumble.remove(e.getUniqueId().toString())) {
                    e.remove();      // die Koerperteile raeumt DecoStatues als Waisen weg
                    this.dirty = true;
                }
            }
        }
    }

    // =====================================================================
    // Tick: Leuchten, Portalflaeche, Reisen
    // =====================================================================

    public void tick() {
        this.tick++;
        try {
            tickRituals();
        } catch (RuntimeException e) {
            logOnce("Ritual", e);
        }
        if (this.tick % 2 != 0) return;
        this.cooldown.entrySet().removeIf(e -> e.getValue() <= this.tick);
        for (DimensionKind kind : DimensionKind.values()) {
            GateData d = this.gates.get(kind);
            if (d == null) continue;
            try {
                tickGate(kind, d);
            } catch (RuntimeException e) {
                logOnce("Tor " + kind.id(), e);
            }
            try {
                tickReturn(kind, d);
            } catch (RuntimeException e) {
                logOnce("Rueckkehrportal " + kind.id(), e);
            }
        }
        if (this.tick % 200 == 0) save();
    }

    private final Set<String> loggedErrors = new HashSet<>();

    /** Einen Fehler pro Stelle einmal mit Stacktrace melden (sonst wuerde das Log jeden Tick volllaufen). */
    private void logOnce(String where, RuntimeException e) {
        if (this.loggedErrors.add(where)) {
            this.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Fehler bei " + where + ": " + e, e);
        }
    }

    private Location frameCenter(DimensionKind kind) {
        GateData d = this.gates.get(kind);
        if (kind == DimensionKind.HELL) return new Location(world(d), d.x + 0.5, d.y + 0.5, HellIsland.centerZ(d.z) + 0.5);   // SH26: Mitte des Sterns
        GateBuilder.Layout l = GateBuilder.layout(kind);
        return new Location(world(d), d.x + 0.5, d.y + l.baseDy() + l.openingTop() / 2.0, d.z + l.planeDz() + 0.5);
    }

    private void tickGate(DimensionKind kind, GateData d) {
        if (kind == DimensionKind.HELL) {
            tickPit(d);
            return;
        }
        World w = world(d);
        GateBuilder.Layout l = GateBuilder.layout(kind);
        int plane = d.z + l.planeDz(), base = d.y + l.baseDy();
        if (w == null || !d.built || !w.isChunkLoaded(d.x >> 4, plane >> 4)) return;
        Location c = frameCenter(kind);
        // Stufen: glimmt ab der ersten Statue, Partikel steigen ab 4, die Flaeche flackert ab 6 und waehrend des
        // Rituals; offen steht sie.
        int total = d.slots.length;
        int filled = d.filled();
        int n;
        if (d.open) n = 3;
        else if (filled == 0) n = 0;
        else n = filled >= total - 1 || this.rituals.containsKey(kind) ? 2 : 1;
        boolean rising = d.open || filled >= 4;
        if (this.tick % 40 == 0) updateBowls(kind, w, d);                   // TO3: Feuerschalen passend halten
        if (this.tick % 6 == 0) bowlFlames(kind, w, d);
        if (n >= 1 && this.tick % 10 == 0) {
            Color col = kind == DimensionKind.HEAVEN ? Color.fromRGB(0xFF, 0xD7, 0x5A) : Color.fromRGB(0xD0, 0x30, 0x18);
            Particle.DustOptions dust = new Particle.DustOptions(col, 1.2f);
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 8; i++) {
                double side = r.nextBoolean() ? -3 : 3;
                double y = base + r.nextDouble() * (l.openingTop() + 1);
                w.spawnParticle(Particle.DUST, d.x + 0.5 + side, y, plane + 1.0, 1, 0.1, 0.1, 0.1, 0, dust);
            }
            if (this.tick % 60 == 0) w.playSound(c, "minecraft:block.beacon.ambient", SoundCategory.BLOCKS, 0.6f, 0.5f);
        }
        if (rising && this.tick % 4 == 0) {
            Particle rise = kind == DimensionKind.HEAVEN ? Particle.END_ROD : Particle.FLAME;
            w.spawnParticle(rise, d.x + 0.5, base + 0.2, plane + 1.0, 3, 1.8, 0.1, 0.2, 0.02);
        }
        // Hoellentor: Rauchsaeule ueber dem Portal, weithin sichtbar
        if (kind == DimensionKind.HELL && this.tick % 6 == 0 && w.isChunkLoaded(d.sx >> 4, d.sz >> 4)) {
            w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, d.sx + 0.5, d.sy + 0.8, d.sz + 0.5, 0, 0, 0.07, 0, 1);
        }
        PortalSurface s = this.surfaces.get(kind);
        if (s == null || !s.matches(w, d.x, base, plane)) {
            if (s != null) s.remove();
            s = new PortalSurface(kind, w, d.x, base, plane, +1);
            this.surfaces.put(kind, s);
        }
        s.tick(n >= 3 ? PortalSurface.Mode.ON : n == 2 ? PortalSurface.Mode.FLICKER : PortalSurface.Mode.OFF);
        if (!d.open) return;
        if (this.tick % 4 == 0) ambient(kind, w, d.x, base, plane, +1);
        for (Player p : w.getPlayers()) {
            if (inPortal(kind, p.getLocation(), d.x, base, plane) && !this.cooldown.containsKey(p.getUniqueId())) {
                enter(p, kind);
            }
        }
    }

    /**
     * SH26: Hoellentor ohne Portalflaeche. Zu: Glut steigt ueber dem Kreis auf (ab der ersten Statue, ab der vierten
     * mehr). Offen: Rauch, Flammen und Lava steigen aus dem Schlund; wer tiefer als 4 Bloecke hineinfaellt, kommt in die
     * Hoelle.
     */
    private void tickPit(GateData d) {
        World w = world(d);
        int cz = HellIsland.centerZ(d.z);
        if (w == null || !d.built || !w.isChunkLoaded(d.x >> 4, cz >> 4)) return;
        if (this.tick % 40 == 0) updateBowls(DimensionKind.HELL, w, d);
        if (this.tick % 6 == 0) bowlFlames(DimensionKind.HELL, w, d);
        if (this.tick % 6 == 0 && w.isChunkLoaded(d.sx >> 4, d.sz >> 4)) {
            w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, d.sx + 0.5, d.sy + 0.8, d.sz + 0.5, 0, 0, 0.07, 0, 1);
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int filled = d.filled();
        if (!d.open) {
            if (filled > 0 && this.tick % 10 == 0) {
                Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(0xD0, 0x30, 0x18), 1.2f);
                int n = filled >= 4 ? 10 : 4;
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble(Math.PI * 2), rad = HellIsland.PIT_R + 0.5;
                    w.spawnParticle(Particle.DUST, d.x + 0.5 + Math.cos(a) * rad, d.y + 0.2 + r.nextDouble(1.5), cz + 0.5 + Math.sin(a) * rad, 1, 0, 0, 0, 0, dust);
                }
            }
            PortalSurface closed = this.surfaces.remove(DimensionKind.HELL);
            if (closed != null) closed.remove();
            return;
        }
        // Lavastrudel als Portalflaeche, auf der Hoehe, ab der der Sprung in die Hoelle ausloest
        PortalSurface s = this.surfaces.get(DimensionKind.HELL);
        if (s == null || !s.matches(w, d.x, d.y - 4, cz)) {
            if (s != null) s.remove();
            s = PortalSurface.pit(w, d.x, d.y - 4, cz);
            this.surfaces.put(DimensionKind.HELL, s);
        }
        s.tick(PortalSurface.Mode.ON);
        if (this.tick % 4 == 0) {
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble(Math.PI * 2), rad = r.nextDouble(HellIsland.PIT_R - 1);
                double x = d.x + 0.5 + Math.cos(a) * rad, z = cz + 0.5 + Math.sin(a) * rad;
                w.spawnParticle(Particle.FLAME, x, d.y - 3, z, 0, 0, 0.5, 0, 0.12);
            }
            w.spawnParticle(Particle.LARGE_SMOKE, d.x + 0.5, d.y - 2, cz + 0.5, 3, 2.5, 0.5, 2.5, 0.03);
            if (r.nextInt(4) == 0) w.spawnParticle(Particle.LAVA, d.x + 0.5, d.y - 1, cz + 0.5, 1, 2.0, 0.3, 2.0, 0);
        }
        if (this.tick % 80 == 0) w.playSound(new Location(w, d.x + 0.5, d.y - 6, cz + 0.5), "minecraft:block.lava.ambient", SoundCategory.BLOCKS, 2.0f, 0.5f);
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            if (l.getY() > d.y - 4 || l.getY() < d.y - HellIsland.LAVA_DOWN - 2) continue;
            if (!HellIsland.inPit(d.x, d.z, l.getX(), l.getZ()) || this.cooldown.containsKey(p.getUniqueId())) continue;
            p.setFallDistance(0f);
            enter(p, DimensionKind.HELL);
        }
    }

    private void tickReturn(DimensionKind kind, GateData d) {
        if (!d.returnBuilt) return;
        World w = this.dims.world(kind);
        if (w == null || !w.isChunkLoaded(d.rx >> 4, d.rz >> 4)) return;
        PortalSurface s = this.returnSurfaces.get(kind);
        if (s == null || !s.matches(w, d.rx, d.ry, d.rz)) {
            if (s != null) s.remove();
            s = new PortalSurface(kind, w, d.rx, d.ry, d.rz, -1);
            this.returnSurfaces.put(kind, s);
        }
        s.tick(PortalSurface.Mode.ON);
        if (this.tick % 4 == 0) ambient(kind, w, d.rx, d.ry, d.rz, -1);
        for (Player p : w.getPlayers()) {
            if (inPortal(kind, p.getLocation(), d.rx, d.ry, d.rz) && !this.cooldown.containsKey(p.getUniqueId())) leave(p, kind);
        }
    }

    /**
     * Stimmung am offenen Portal. Himmel: Lichtstrahlen fallen aus dem Bogen in den Raum. Hoelle: Flammen am Rand,
     * Rauch und Glut ziehen heraus. {@code toward}: Richtung zum Betrachter (+1 Sueden, -1 Norden).
     */
    private static void ambient(DimensionKind kind, World w, int cx, int base, int plane, int toward) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        GateBuilder.Layout l = GateBuilder.layout(kind);
        double z = plane + 0.5 + toward * 0.6;
        if (kind == DimensionKind.HEAVEN) {
            for (int i = 0; i < 3; i++) {
                double x = cx + 0.5 + r.nextDouble(-2.2, 2.2);
                double y = base + r.nextDouble(1.0, l.openingTop());
                // Strahl: schraeg nach unten aus dem Bogen heraus
                w.spawnParticle(Particle.END_ROD, x, y, z, 0, 0, -0.25, toward * 1.0, 0.12);
            }
            w.spawnParticle(Particle.WHITE_ASH, cx + 0.5, base + 3, z + toward, 6, 2.0, 2.5, 1.0, 0);
        } else {
            for (int i = 0; i < 4; i++) {
                // Flammen auf dem Rand des Bogens
                double a = r.nextDouble(Math.PI);
                double x = cx + 0.5 + Math.cos(a) * 2.6;
                double y = base + Math.max(0.0, Math.sin(a) * 2.0) + (a > 0.4 && a < Math.PI - 0.4 ? 3.0 : r.nextDouble(0.0, 4.0));
                w.spawnParticle(Particle.FLAME, x, y, z, 0, 0, 0.6, toward * 0.15, 0.05);
            }
            w.spawnParticle(Particle.LARGE_SMOKE, cx + 0.5, base + l.openingTop(), z, 0, 0, 0.4, toward * 0.3, 0.06);
            if (r.nextInt(3) == 0) w.spawnParticle(Particle.LAVA, cx + 0.5, base + 1, z, 1, 1.2, 1.0, 0.1, 0);
        }
    }

    /** Steht der Spieler in der Portaloeffnung (Bogenform des Layouts) in der Ebene {@code plane}? */
    private static boolean inPortal(DimensionKind kind, Location l, int cx, int base, int plane) {
        if (Math.abs(l.getZ() - (plane + 0.5)) >= 0.6) return false;
        GateBuilder.Layout layout = GateBuilder.layout(kind);
        int dx = (int) Math.floor(l.getX()) - cx;
        int dy = (int) Math.floor(l.getY() + 0.01) - base;
        return layout.inOpening(dx, dy) || layout.inOpening(dx, dy + 1);
    }

    private void enter(Player p, DimensionKind kind) {
        if (!this.dims.enabled() || this.dims.world(kind) == null) {
            p.sendActionBar(Component.text("Dahinter ist nichts … (Dimension nicht geladen)", NamedTextColor.GRAY));
            this.cooldown.put(p.getUniqueId(), this.tick + PORTAL_COOLDOWN);
            return;
        }
        this.cooldown.put(p.getUniqueId(), this.tick + PORTAL_COOLDOWN);
        p.getWorld().playSound(p.getLocation(), "minecraft:block.portal.travel", SoundCategory.PLAYERS, 0.4f, 1.4f);
        if (this.dims.sendWithReturn(p, kind, front(kind))) awardPortal(p, kind);
    }

    /** KL1: Fortschritt „Stairway to Heaven“ bzw. „Highway to Hell“ beim ersten Durchschreiten des Tors. */
    private void awardPortal(Player p, DimensionKind kind) {
        String id = kind == DimensionKind.HEAVEN ? "stairway_to_heaven" : "highway_to_hell";
        org.bukkit.advancement.Advancement adv = this.plugin.getServer().getAdvancement(new org.bukkit.NamespacedKey("forgotten_ruins", id));
        if (adv == null) {
            if (this.missingAdvancement.add(id)) this.plugin.getLogger().warning("Fortschritt forgotten_ruins:" + id + " fehlt – Datapack aktiv?");
            return;
        }
        org.bukkit.advancement.AdvancementProgress progress = p.getAdvancementProgress(adv);
        if (!progress.isDone()) for (String c : progress.getRemainingCriteria()) progress.awardCriteria(c);
    }

    private final java.util.Set<String> missingAdvancement = new java.util.HashSet<>();

    private void leave(Player p, DimensionKind kind) {
        this.cooldown.put(p.getUniqueId(), this.tick + PORTAL_COOLDOWN);
        Location back = this.dims.storedReturn(p);
        if (back == null) back = front(kind);
        if (back == null) back = this.plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        p.teleportAsync(back);
    }

    // =====================================================================
    // Karten
    // =====================================================================

    /**
     * Karte zum Tor: Massstab 1:2 wie Erkundungskarten, Banner-Markierung in Gold (Himmelstor) bzw. Rot (Hoellentor).
     */
    public ItemStack map(DimensionKind kind) {
        if (!ensurePlaced(kind)) return null;                              // TO1: die erste Karte legt das Tor fest
        GateData d = this.gates.get(kind);
        World w = world(d);
        if (w == null) return null;
        int size = 256;
        MapView view = Bukkit.createMap(w);
        view.setScale(MapView.Scale.CLOSE);
        view.setCenterX(Math.floorDiv(d.x + 64, size) * size + size / 2 - 64);
        view.setCenterZ(Math.floorDiv(d.z + 64, size) * size + size / 2 - 64);
        view.setTrackingPosition(true);
        view.setUnlimitedTracking(true);
        ItemStack map = ItemStack.of(Material.FILLED_MAP);
        map.setData(DataComponentTypes.MAP_ID, MapId.mapId(view.getId()));
        MapCursor.Type marker = kind == DimensionKind.HEAVEN ? MapCursor.Type.BANNER_YELLOW : MapCursor.Type.BANNER_RED;
        map.setData(DataComponentTypes.MAP_DECORATIONS, MapDecorations.mapDecorations(Map.of("gate",
                MapDecorations.decorationEntry(marker, d.x + 0.5, d.z + 0.5, 180f))));
        map.setData(DataComponentTypes.ITEM_NAME, Component.translatable(kind == DimensionKind.HEAVEN
                ? "item.forgotten_ruins.heaven_gate_map" : "item.forgotten_ruins.hell_gate_map"));
        return map;
    }

    /** Karte zu einem zufaelligen der beiden Tore (fuer Kirchentruhen). */
    public ItemStack randomMap() {
        return map(ThreadLocalRandom.current().nextBoolean() ? DimensionKind.HEAVEN : DimensionKind.HELL);
    }

    // =====================================================================
    // Schutz
    // =====================================================================

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isProtected(event.getBlock())) event.setCancelled(true);
    }

    /** Nichts in die Portaloeffnungen bauen. */
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Location l = event.getBlock().getLocation().add(0.5, 0.0, 0.5);
        for (DimensionKind kind : DimensionKind.values()) {
            GateData d = this.gates.get(kind);
            if (d == null) continue;
            GateBuilder.Layout lay = GateBuilder.layout(kind);
            if (kind == DimensionKind.HELL && d.built && d.open && l.getWorld().getName().equals(d.world)
                    && HellIsland.inPit(d.x, d.z, l.getX(), l.getZ()) && l.getY() < d.y && l.getY() > d.y - HellIsland.LAVA_DOWN - 2) {
                event.setCancelled(true);                                      // SH26: Schlund nicht zubauen
                return;
            }
            if (kind != DimensionKind.HELL && d.built && l.getWorld().getName().equals(d.world) && inPortal(kind, l, d.x, d.y + lay.baseDy(), d.z + lay.planeDz())) {
                event.setCancelled(true);
                return;
            }
            World dw = this.dims.world(kind);
            if (d.returnBuilt && dw != null && l.getWorld().getUID().equals(dw.getUID()) && inPortal(kind, l, d.rx, d.ry, d.rz)) {
                event.setCancelled(true);
                return;
            }
        }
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
        if (event.getEntity().getPersistentDataContainer().has(this.debrisKey)) {   // SH26: Bruchstuecke verschwinden
            event.setCancelled(true);
            event.getEntity().remove();
            return;
        }
        if (isProtected(event.getBlock())) event.setCancelled(true);
    }

    /** Keine Monster auf den Inseln der Tore. */
    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        Location l = event.getLocation();
        for (Map.Entry<DimensionKind, GateData> e : this.gates.entrySet()) {
            GateData d = e.getValue();
            if (!d.built || !l.getWorld().getName().equals(d.world)) continue;
            GateBuilder.Layout lay = GateBuilder.layout(e.getKey());
            if (e.getKey() == DimensionKind.HELL) {                          // SH26: runde Insel samt Schlund
                if (Math.hypot(l.getX() - d.x, l.getZ() - HellIsland.centerZ(d.z)) <= HellIsland.RX + 2
                        && l.getY() >= d.y - HellIsland.LAVA_DOWN - 3 && l.getY() <= d.y + 16) {
                    event.setCancelled(true);
                    return;
                }
                continue;
            }
            int half = GateBuilder.islandHalfWidth() + 1;                    // beide Inseln gleich gross
            if (Math.abs(l.getX() - d.x) <= half && l.getZ() <= d.z + 10
                    && l.getZ() >= d.z - lay.length() - 6 && l.getY() >= d.y - 2 && l.getY() <= d.y + lay.height() + 2) {
                event.setCancelled(true);
                return;
            }
        }
    }
}
