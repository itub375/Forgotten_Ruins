package de.patrick.forgottenruins.dimension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import de.patrick.forgottenruins.dimension.terrain.HeavenShape;
import de.patrick.forgottenruins.dimension.terrain.HellShape;
import de.patrick.forgottenruins.item.DecoStatues;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueModels;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Phase 6.2: Kathedralen und Landschaft der Dimensionen.
 * <ul>
 *   <li>Baut beim Start (bzw. bei neuem Bauplan) die Kathedrale in der Mitte jeder Dimension, in Etappen ueber
 *       mehrere Ticks ({@link CathedralBuilder}), dann Statuen, Brunnen und Lavabecken.</li>
 *   <li>Landschaft: Wasserfaelle ueber die Inselkante (mit Wolkenbecken darunter), Lavafaelle an den Hoellenmauern.</li>
 *   <li>Schutz: In und an der Kathedrale kann im Ueberlebensmodus nichts abgebaut, gebaut oder ausgekippt werden.</li>
 *   <li>Arena: Torbogen schliessen und oeffnen (fuer den Bosskampf, Teil 6.4), Mitte, Teilnehmer-Pruefung.</li>
 * </ul>
 */
public final class CathedralManager implements Listener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** So viele Bloecke pro Tick beim Bauen. */
    private static final int OPS_PER_TICK = 8000;
    /** So viele Bodenspalten pro Tick beim Einebnen. */
    private static final int COLUMNS_PER_TICK = 96;
    /** Bis zu diesem Abstand vom Grundriss wird das Gelaende vor dem Bau eingeebnet. */
    private static final double LEVEL_MARGIN = CathedralPlan.FLAT_MARGIN + 2;

    /** Gespeicherter Zustand je Dimension (plugins/ForgottenRuins/cathedrals.json). */
    public static final class State {
        public String kind;
        public int version;
        public int floor;
        public boolean gateClosed;
        public List<int[]> gateCells = new ArrayList<>();
        public String gateBlock;
        public List<String> statues = new ArrayList<>();
        /** Statuen eines aelteren Baus, die beim naechsten Laden ihres Chunks entfernt werden. */
        public List<String> pendingRemove = new ArrayList<>();
        public boolean landscape;
        /** UID der Dimensionswelt beim Bau; passt sie nicht (Welt neu erzeugt), wird alles neu angelegt. */
        public String worldUid;
        /** H5: Zellen der Kathedralentore: x, y, z, 1 = Gitter Ost/West (sonst Nord/Sued). */
        public List<int[]> doorCells = new ArrayList<>();
        /** Block je Torzelle, wenn das Tor offen ist (meist Luft). */
        public List<String> doorOpen = new ArrayList<>();
        public String doorEW, doorNS;
        /** H5/H6: Tore zu, bis {@code doorKillsNeeded} Diener besiegt sind. */
        public boolean doorsClosed;
        public int doorKills;
        /** AR1/AR2 (0.59): Standplaetze auf den Balkonen (Uriel) und der Chor-Empore (Gabriel): x, y, z, Blickrichtung. */
        public List<double[]> balconySpots = new ArrayList<>();
        public List<double[]> choirSpots = new ArrayList<>();
        /** 0.59.3: gewaehlte Balkon-Variante (a–e) und Mauer ("", "gold", "quarz"); null = Standard. */
        public String balconyVariant;
        public String balconyRail;
    }

    private record Op(int x, int y, int z, Material material, String data) {}

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final DecoStatues decos;
    private final Path file;
    private final Map<DimensionKind, State> states = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, ArrayDeque<Op>> queues = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, CathedralBuilder.Result> pending = new EnumMap<>(DimensionKind.class);
    /** Bodenspalten, die vor dem Bau eingeebnet werden (alter Bau weg, Huegel ab, Loecher zu). */
    private final Map<DimensionKind, ArrayDeque<int[]>> leveling = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, Integer> groundY = new EnumMap<>(DimensionKind.class);
    private boolean dirty;

    public CathedralManager(JavaPlugin plugin, DimensionManager dims, DecoStatues decos) {
        this.plugin = plugin;
        this.dims = dims;
        this.decos = decos;
        this.file = plugin.getDataFolder().toPath().resolve("cathedrals.json");
    }

    // =====================================================================
    // Start, Speichern
    // =====================================================================

    public void start() {
        load();
        if (!this.dims.enabled()) return;
        for (DimensionKind kind : DimensionKind.values()) {
            if (this.dims.world(kind) == null) continue;
            State st = this.states.computeIfAbsent(kind, k -> {
                State s = new State();
                s.kind = k.id();
                return s;
            });
            String uid = this.dims.world(kind).getUID().toString();
            if (!uid.equals(st.worldUid)) {
                // neue (oder unbekannte) Dimensionswelt: Wasser-/Lavafaelle neu anlegen, alte Statuen gibt es dort nicht
                st.landscape = false;
                st.statues.clear();
                st.pendingRemove.clear();
                st.version = 0;
                st.worldUid = uid;
                this.dirty = true;
            }
            if (st.version < planVersion(kind)) plan(kind);
            else if (!st.doorCells.isEmpty()) placeDoors(kind, this.dims.world(kind), st, st.doorsClosed);   // Absturz mitten in einer Torbewegung
        }
    }

    /** Stand des Bauplans: im Himmel die Kathedrale, in der Hoelle das Kolosseum (SH5, 0.50.0). */
    private static int planVersion(DimensionKind kind) {
        return kind == DimensionKind.HELL ? 100 + ColosseumBuilder.VERSION : CathedralBuilder.VERSION;
    }

    /** "Kathedrale" bzw. "Kolosseum" fuer Meldungen. */
    public static String buildingName(DimensionKind kind) {
        return kind == DimensionKind.HELL ? "Kolosseum" : "Kathedrale";
    }

    /** SH5-SH8: Kolosseum in der Hoelle planen (Ring, Thron, Lavaloch, Tore, Statuenwege, Weg zur Ankunft). */
    private void planColosseum(World w) {
        DimensionKind kind = DimensionKind.HELL;
        HellShape h = this.dims.hellShape();
        int g = h.ground(0, 0) + 1;
        int base = g - 1;                                  // Arenaboden (Block), Fuesse stehen auf g
        ArrayDeque<Op> ops = new ArrayDeque<>();
        ColosseumBuilder.Result c = ColosseumBuilder.build((x, y, z, data) -> ops.add(new Op(x, base + y, z, null, data)), w.getSeed());
        // 0.50.1: Wege hinter den Statuen (zur Ankunft und in die Hoelle), auf dem gewachsenen Boden
        ColosseumBuilder.outerPaths(h::ground, h.path::centerX, h.arrivalZ, (x, y, z, data) -> ops.add(new Op(x, y, z, null, data)));
        List<CathedralBuilder.StatueSpot> statues = new ArrayList<>();
        for (ColosseumBuilder.StatueSpot s : c.statues()) {
            statues.add(new CathedralBuilder.StatueSpot(s.x(), base + s.y(), s.z(), s.yaw(), Math.floorMod(s.index(), 3), 3));
        }
        List<int[]> gate = new ArrayList<>();
        for (int[] cell : c.gateCells()) gate.add(new int[]{cell[0], base + cell[1], cell[2], cell[3]});
        List<CathedralBuilder.DoorCell> doors = new ArrayList<>();
        for (int[] cell : c.doorCells()) doors.add(new CathedralBuilder.DoorCell(cell[0], base + cell[1], cell[2], cell[3] == 1, "minecraft:air"));
        CathedralBuilder.Result r = new CathedralBuilder.Result(g, gate, "minecraft:iron_bars", statues, List.of(), doors,
                "minecraft:iron_bars[east=true,west=true]", "minecraft:iron_bars[north=true,south=true]");
        ArrayDeque<int[]> cols = new ArrayDeque<>();
        // 0.50.1: nur noch der Baugrund wird eingeebnet (Ring, Vorplatz, Statuenwege), nicht mehr der ganze alte Garten
        int rx = ColosseumBuilder.SIDE_START + 4, rz = ColosseumBuilder.SOUTH_END + 4;
        for (int x = -rx; x <= rx; x++) {
            for (int z = -rz; z <= rz; z++) {
                if (ColosseumBuilder.siteDistance(x, z) <= 1) cols.add(new int[]{x, z});
            }
        }
        this.leveling.put(kind, cols);
        this.groundY.put(kind, g);
        this.queues.put(kind, ops);
        this.pending.put(kind, r);
        this.plugin.getLogger().info("Kolosseum in " + kind.displayName() + ": " + ops.size() + " Blöcke, Bau beginnt …");
    }

    /**
     * 0.59.3: nur die Balkone umbauen (Testbefehl). Rechnet die ganze Kathedrale mit der neuen Variante durch, setzt
     * aber nur die Bloecke in den Bereichen um alle moeglichen Balkone (dort, wo der Bauplan nichts setzt: Luft).
     * Gibt die Zahl der neuen Plaetze zurueck oder -1, wenn die Kathedrale fehlt.
     */
    public int rebuildBalconies(DimensionKind kind, String variant, String rail) {
        World w = this.dims.world(kind);
        State st = this.states.get(kind);
        if (kind != DimensionKind.HEAVEN || w == null || st == null || st.version == 0) return -1;
        HeavenShape h = this.dims.heavenShape();
        int g = h.top(0, 0) + 1;
        java.util.function.IntBinaryOperator ground = (x, z) -> {
            int t = h.top(x, z);
            return t == HeavenShape.NONE ? h.surfaceY : t;
        };
        List<int[]> boxes = CathedralBuilder.balconyBoxes();
        java.util.Map<Long, Object> cells = new java.util.HashMap<>();
        CathedralBuilder.balconyStyle(variant, rail);
        int[] fl = {Integer.MIN_VALUE};
        CathedralBuilder.Result r = CathedralBuilder.build(kind, g, ground, h.arrivalZ, new CathedralBuilder.Sink() {
            @Override
            public void set(int x, int y, int z, Material m) {
                cells.put(key(x, y, z), m);
            }

            @Override
            public void data(int x, int y, int z, String blockData) {
                cells.put(key(x, y, z), blockData);
            }
        });
        int floor = r.floor();
        BlockData air = Material.AIR.createBlockData();
        for (int[] bx : boxes) {
            for (int x = bx[0]; x <= bx[1]; x++) {
                for (int z = bx[2]; z <= bx[3]; z++) {
                    for (int y = floor + bx[4]; y <= floor + bx[5]; y++) {
                        Object o = cells.get(key(x, y, z));
                        BlockData d = o == null ? air : o instanceof Material m ? m.createBlockData()
                                : this.parsed.computeIfAbsent((String) o, CathedralManager::parseOrWarn);
                        if (d != null) w.getBlockAt(x, y, z).setBlockData(d, false);
                    }
                }
            }
        }
        st.balconyVariant = CathedralBuilder.BALCONY_VARIANTS.contains(variant) ? variant : null;
        st.balconyRail = rail;
        st.balconySpots = new ArrayList<>();
        for (CathedralBuilder.StatueSpot sp : r.balconies()) st.balconySpots.add(new double[]{sp.x(), sp.y(), sp.z(), sp.yaw()});
        this.dirty = true;
        save();
        return st.balconySpots.size();
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /** Bau der Kathedrale (Hoelle: des Kolosseums) planen und in die Warteschlange stellen. */
    public void plan(DimensionKind kind) {
        World w = this.dims.world(kind);
        if (w == null) return;
        if (kind == DimensionKind.HELL) {
            planColosseum(w);
            return;
        }
        State known = this.states.get(kind);
        CathedralBuilder.balconyStyle(known == null ? null : known.balconyVariant, known == null ? null : known.balconyRail);
        int g;
        java.util.function.IntBinaryOperator ground;
        int arrivalZ;
        if (kind == DimensionKind.HEAVEN) {
            HeavenShape h = this.dims.heavenShape();
            g = h.top(0, 0) + 1;
            ground = (x, z) -> {
                int t = h.top(x, z);
                return t == HeavenShape.NONE ? h.surfaceY : t;
            };
            arrivalZ = h.arrivalZ;
        } else {
            HellShape h = this.dims.hellShape();
            g = h.ground(0, 0) + 1;
            ground = h::ground;
            arrivalZ = h.arrivalZ;
        }
        ArrayDeque<Op> ops = new ArrayDeque<>();
        CathedralBuilder.Result r = CathedralBuilder.build(kind, g, ground, arrivalZ, new CathedralBuilder.Sink() {
            @Override
            public void set(int x, int y, int z, Material m) {
                ops.add(new Op(x, y, z, m, null));
            }

            @Override
            public void data(int x, int y, int z, String blockData) {
                ops.add(new Op(x, y, z, null, blockData));
            }
        });
        ArrayDeque<int[]> cols = new ArrayDeque<>();
        int reach = (int) Math.ceil(LEVEL_MARGIN) + 1;
        // Kathedrale und Garten (Kreis um die Mitte) einebnen
        int rr = CathedralPlan.GARDEN_R + 2;
        for (int x = -rr; x <= rr; x++) {
            for (int z = -rr; z <= rr; z++) {
                if (CathedralPlan.distance(x, z) <= LEVEL_MARGIN || CathedralPlan.gardenDistance(x, z) <= 1) {
                    cols.add(new int[]{x, z});
                }
            }
        }
        this.leveling.put(kind, cols);
        this.groundY.put(kind, g);
        this.queues.put(kind, ops);
        this.pending.put(kind, r);
        this.plugin.getLogger().info("Kathedrale in " + kind.displayName() + ": " + ops.size() + " Blöcke, Bau beginnt …");
    }

    private void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            List<State> list = GSON.fromJson(r, new TypeToken<List<State>>() {}.getType());
            if (list == null) return;
            for (State s : list) {
                try {
                    if (s.gateCells == null) s.gateCells = new ArrayList<>();
                    if (s.statues == null) s.statues = new ArrayList<>();
                    if (s.pendingRemove == null) s.pendingRemove = new ArrayList<>();
                    if (s.doorCells == null) s.doorCells = new ArrayList<>();
                    if (s.doorOpen == null) s.doorOpen = new ArrayList<>();
                    if (s.balconySpots == null) s.balconySpots = new ArrayList<>();
                    if (s.choirSpots == null) s.choirSpots = new ArrayList<>();
                    this.states.put(DimensionKind.byId(s.kind), s);
                } catch (IllegalArgumentException ignored) {
                    // unbekannte Art
                }
            }
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("cathedrals.json konnte nicht gelesen werden: " + e.getMessage());
        }
    }

    public void save() {
        if (!this.dirty) return;
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("cathedrals.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(new ArrayList<>(this.states.values()), w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            this.dirty = false;
        } catch (IOException e) {
            this.plugin.getLogger().warning("cathedrals.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    // =====================================================================
    // Bauen in Etappen
    // =====================================================================

    private int tickCount;

    public void tick() {
        tickDoors();
        if (++this.tickCount % 20 == 0) {
            for (DimensionKind kind : DimensionKind.values()) guardInterior(kind);
        }
        for (DimensionKind kind : DimensionKind.values()) {
            ArrayDeque<Op> ops = this.queues.get(kind);
            if (ops == null) continue;
            World w = this.dims.world(kind);
            if (w == null) {
                this.queues.remove(kind);
                continue;
            }
            ArrayDeque<int[]> cols = this.leveling.get(kind);
            if (cols != null) {
                int g = this.groundY.getOrDefault(kind, 0);
                for (int i = 0; i < COLUMNS_PER_TICK && !cols.isEmpty(); i++) level(kind, w, cols.poll(), g);
                if (cols.isEmpty()) {
                    this.leveling.remove(kind);
                    this.plugin.getLogger().info(buildingName(kind) + " in " + kind.displayName() + ": Gelände eingeebnet, jetzt der Bau.");
                }
                continue;
            }
            for (int i = 0; i < OPS_PER_TICK && !ops.isEmpty(); i++) {
                Op op = ops.poll();
                if (op.y() < w.getMinHeight() || op.y() >= w.getMaxHeight()) continue;
                Block b = w.getBlockAt(op.x(), op.y(), op.z());
                if (op.material() != null) {
                    if (b.getType() != op.material()) b.setType(op.material(), false);
                } else {
                    BlockData d = this.parsed.computeIfAbsent(op.data(), CathedralManager::parseOrWarn);
                    if (d != null) b.setBlockData(d, false);
                }
            }
            if (ops.isEmpty()) {
                this.queues.remove(kind);
                finish(kind, w);
            }
        }
    }

    /** Eine Bodenspalte einebnen: alles ab g frei raeumen, darunter bis g-6 auffuellen. */
    private void level(DimensionKind kind, World w, int[] c, int g) {
        int x = c[0], z = c[1];
        int top = Math.min(g + CathedralPlan.MAX_HEIGHT, w.getMaxHeight() - 1);
        // WORLD_SURFACE: auch Gras, Blumen und Feuer (die zaehlen bei der Standard-Hoehenkarte nicht mit)
        top = Math.min(top, w.getHighestBlockYAt(x, z, org.bukkit.HeightMap.WORLD_SURFACE) + 1);
        for (int y = top; y >= g; y--) {
            Block b = w.getBlockAt(x, y, z);
            if (!b.getType().isAir()) b.setType(Material.AIR, false);
        }
        boolean heaven = kind == DimensionKind.HEAVEN;
        for (int y = g - 1; y >= g - 6 && y >= w.getMinHeight(); y--) {
            Block b = w.getBlockAt(x, y, z);
            Material want = heaven ? (y == g - 1 ? Material.GRASS_BLOCK : Material.DIRT) : Material.NETHERRACK;
            Material have = b.getType();
            if (y == g - 1 ? have != want : (have.isAir() || have == Material.WATER || have == Material.LAVA)) b.setType(want, false);
        }
    }

    /** Schon gelesene Blockdaten (das Kolosseum setzt alle Bloecke als Text). */
    private final Map<String, BlockData> parsed = new java.util.HashMap<>();

    private static BlockData parseOrWarn(String s) {
        BlockData d = parse(s);
        if (d == null) Bukkit.getLogger().warning("[ForgottenRuins] Unbekannter Block im Bauplan: " + s);
        return d == null ? Bukkit.createBlockData(Material.BLACKSTONE) : d;
    }

    private static BlockData parse(String s) {
        try {
            return Bukkit.createBlockData(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Nach den Bloecken: alte Statuen weg, neue aufstellen, Quellen setzen, Landschaft, Torbogen offen. */
    private void finish(DimensionKind kind, World w) {
        CathedralBuilder.Result r = this.pending.remove(kind);
        State st = this.states.get(kind);
        for (String id : st.statues) {
            boolean gone = false;
            try {
                gone = this.decos.crumble(UUID.fromString(id), false);
            } catch (IllegalArgumentException e) {
                gone = true;
            }
            if (!gone) st.pendingRemove.add(id);
        }
        st.statues.clear();
        StatueKind figure = kind == DimensionKind.HEAVEN ? StatueKind.ENGEL : StatueKind.TEUFEL;
        StatueModels.Finish finish = kind == DimensionKind.HEAVEN ? StatueModels.Finish.HEAVEN : StatueModels.Finish.HELL;
        for (CathedralBuilder.StatueSpot spot : r.statues()) {
            Interaction a = this.decos.placeFinished(new Location(w, spot.x(), spot.y(), spot.z()), figure,
                    spot.variant(), finish, spot.yaw(), spot.pose());
            st.statues.add(a.getUniqueId().toString());
        }
        for (CathedralBuilder.Spring sp : r.springs()) {
            w.getBlockAt(sp.x(), sp.y(), sp.z()).setType(sp.lava() ? Material.LAVA : Material.WATER, true);
        }
        if (kind == DimensionKind.HEAVEN) CathedralExtras.apply(w, r.floor(), this.plugin.getLogger());   // 0.59.9: Bannermuster, Gemaelde
        if (!st.landscape) {
            if (kind == DimensionKind.HEAVEN) waterfalls(w);
            else lavafalls(w);
            st.landscape = true;
        }
        st.version = planVersion(kind);
        st.floor = r.floor();
        st.gateCells = new ArrayList<>(r.gateCells());
        st.gateBlock = r.gateBlock();
        st.balconySpots = new ArrayList<>();
        for (CathedralBuilder.StatueSpot sp : r.balconies()) st.balconySpots.add(new double[]{sp.x(), sp.y(), sp.z(), sp.yaw()});
        st.choirSpots = new ArrayList<>();
        for (CathedralBuilder.StatueSpot sp : r.choir()) st.choirSpots.add(new double[]{sp.x(), sp.y(), sp.z(), sp.yaw()});
        st.gateClosed = false;
        // H5: Kathedralentore. Zu, solange der Boss nicht besiegt ist; die Zaehlung beginnt neu.
        st.doorCells = new ArrayList<>();
        st.doorOpen = new ArrayList<>();
        for (CathedralBuilder.DoorCell c : r.doors()) {
            st.doorCells.add(new int[]{c.x(), c.y(), c.z(), c.alongX() ? 1 : 0});
            st.doorOpen.add(c.open());
        }
        st.doorEW = r.doorEW();
        st.doorNS = r.doorNS();
        boolean closed = doorsEnabled(kind) && (this.conquered == null || !this.conquered.test(kind));
        st.doorKills = 0;
        st.doorsClosed = closed;
        placeDoors(kind, w, st, closed);
        this.dirty = true;
        save();
        this.plugin.getLogger().info(buildingName(kind) + " in " + kind.displayName() + " fertig: " + st.statues.size() + " Statuen, Arena-Boden auf "
                + st.floor + ", " + st.doorCells.size() + " Torzellen, Tore " + (closed ? "zu" : "offen") + ".");
    }

    // =====================================================================
    // Landschaft
    // =====================================================================

    /** Wasserfaelle: eine Quelle in der aeussersten Wiesenspalte, darunter ein Wolkenbecken, das das Wasser faengt. */
    private void waterfalls(World w) {
        HeavenShape h = this.dims.heavenShape();
        if (h == null) return;
        double[] angles = {20, 160, 235, 305};          // nicht im Sueden (Ankunft) und nicht am Weg
        int made = 0;
        for (double deg : angles) {
            double a = Math.toRadians(deg);
            double dx = Math.cos(a), dz = Math.sin(a);
            int lastX = 0, lastZ = 0;
            boolean found = false;
            for (int r = 60; r < h.radius + 40; r++) {
                int x = (int) Math.round(dx * r), z = (int) Math.round(dz * r);
                if (h.mask(x, z) <= 0.01) break;
                if (h.pondDepth(x, z) == 0) {
                    lastX = x;
                    lastZ = z;
                    found = true;
                }
            }
            if (!found) continue;
            int top = h.top(lastX, lastZ);
            if (top == HeavenShape.NONE) continue;
            w.getBlockAt(lastX, top + 1, lastZ).setType(Material.AIR, false);
            w.getBlockAt(lastX, top + 2, lastZ).setType(Material.AIR, false);
            // Becken unter der Fallstelle (eine Spalte weiter aussen)
            int fx = (int) Math.round(lastX + dx * 2), fz = (int) Math.round(lastZ + dz * 2);
            int by = h.lowerCloudY;
            for (int x = fx - 4; x <= fx + 4; x++) {
                for (int z = fz - 4; z <= fz + 4; z++) {
                    double d = Math.hypot(x - fx, z - fz);
                    if (d > 4.5) continue;
                    w.getBlockAt(x, by - 1, z).setType(Material.WHITE_WOOL, false);
                    if (d > 3.3) {
                        w.getBlockAt(x, by, z).setType(Material.WHITE_WOOL, false);
                        w.getBlockAt(x, by + 1, z).setType(Material.WHITE_WOOL, false);
                    } else {
                        w.getBlockAt(x, by, z).setType(Material.WATER, false);
                    }
                }
            }
            // Quelle zuletzt und mit Physik, damit sie fliesst
            w.getBlockAt(lastX, top, lastZ).setType(Material.WATER, true);
            made++;
        }
        this.plugin.getLogger().info("Himmel: " + made + " Wasserfälle angelegt.");
    }

    /** Lavafaelle an den Innenseiten der Hoellenmauern. */
    private void lavafalls(World w) {
        HellShape h = this.dims.hellShape();
        if (h == null) return;
        int inner = h.half - HellShape.WALL;             // erste Spalte innen
        int y = h.floorY + 70;
        // (x, z, Richtung nach innen)
        int[][] spots = {
                {-60, -(inner + 1), 0, 1}, {40, -(inner + 1), 0, 1},
                {inner + 1, -30, -1, 0}, {inner + 1, 70, -1, 0},
                {-(inner + 1), 20, 1, 0}, {-(inner + 1), -90, 1, 0}};
        int made = 0;
        for (int[] s : spots) {
            Block front = w.getBlockAt(s[0] + s[2], y, s[1] + s[3]);
            if (!front.getType().isAir()) continue;
            w.getBlockAt(s[0], y, s[1]).setType(Material.LAVA, true);
            made++;
        }
        this.plugin.getLogger().info("Hölle: " + made + " Lavafälle angelegt.");
    }

    // =====================================================================
    // Arena (fuer Teil 6.4)
    // =====================================================================

    public State state(DimensionKind kind) {
        return this.states.get(kind);
    }

    public boolean building(DimensionKind kind) {
        return this.queues.containsKey(kind) || this.leveling.containsKey(kind);
    }

    public int remaining(DimensionKind kind) {
        ArrayDeque<Op> q = this.queues.get(kind);
        ArrayDeque<int[]> c = this.leveling.get(kind);
        return (q == null ? 0 : q.size()) + (c == null ? 0 : c.size() * 60);
    }

    /** SH11: Standpunkt Satans auf dem Thron (Fuesse auf dem Podest, Blick zur Arena); null ohne Kolosseum. */
    public Location throneFeet() {
        World w = this.dims.world(DimensionKind.HELL);
        State st = this.states.get(DimensionKind.HELL);
        if (w == null || st == null || st.version == 0) return null;
        return new Location(w, ColosseumBuilder.THRONE_X, st.floor + ColosseumBuilder.THRONE_Y, ColosseumBuilder.THRONE_Z, 0f, 0f);
    }

    /** Mitte der Arena auf Bodenhoehe. */
    public Location arenaCenter(DimensionKind kind) {
        World w = this.dims.world(kind);
        State st = this.states.get(kind);
        if (w == null || st == null || st.version == 0) return null;
        if (kind == DimensionKind.HELL) return new Location(w, 0.5, st.floor, ColosseumBuilder.CENTER_Z + 0.5);
        return new Location(w, 0.5, st.floor, CathedralPlan.ARENA_Z + 0.5);
    }

    /** Liegt (x, z) im Grundriss der Arena dieser Dimension? */
    public static boolean arenaContains(DimensionKind kind, double x, double z) {
        return kind == DimensionKind.HELL ? ColosseumBuilder.inArena(x, z) : CathedralPlan.inArena(x, z);
    }

    /** So hoch ueber dem Arenaboden duerfen Bosse und Diener stehen (Hoelle: nur auf dem Sand, nicht auf der Bastion). */
    public static int arenaRise(DimensionKind kind) {
        return kind == DimensionKind.HELL ? 1 : 6;
    }

    /** Gehoert diese Spalte zum Bau (fuer Spawns draussen)? */
    public static boolean onFootprint(DimensionKind kind, int x, int z) {
        return kind == DimensionKind.HELL ? ColosseumBuilder.footprint(x, z) : CathedralPlan.distance(x, z) < 4;
    }

    /** Steht diese Stelle in der Arena (Kathedrale: seit 0.59 der ganze Innenraum, bis unters Gewoelbe)? */
    /**
     * 0.65.1: Zaehlt ein Spieler hier noch als im Kampf? Wie {@link #inArena}, aber auch in den runden Kapellen und in den
     * Nischen der Tore (bis 1,5 Bloecke neben dem Innenraum), damit der Kampf dort nicht abbricht.
     */
    public boolean inArenaLoose(Location l) {
        if (inArena(l)) return true;
        DimensionKind kind = this.dims.kindOf(l.getWorld());
        if (kind == DimensionKind.HELL) {
            // 0.81: an der Mauer und in den Tormuendungen fiel man sonst aus dem Kampf
            State hs = this.states.get(kind);
            return hs != null && hs.version != 0 && l.getY() >= hs.floor - 8
                    && l.getY() <= hs.floor + ColosseumBuilder.MAX_HEIGHT + 10
                    && ColosseumBuilder.inArenaLoose(l.getX() - 0.5, l.getZ() - 0.5);
        }
        if (kind != DimensionKind.HEAVEN) return false;
        State st = this.states.get(kind);
        if (st == null || st.version == 0 || l.getY() < st.floor - 1 || l.getY() > st.floor + 70) return false;
        double x = l.getX() - 0.5, z = l.getZ() - 0.5;
        if (CathedralPlan.inChapel(x, z)) return true;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            if (CathedralPlan.inArena(x + Math.cos(a) * 1.5, z + Math.sin(a) * 1.5)) return true;
        }
        return false;
    }

    public boolean inArena(Location l) {
        DimensionKind kind = this.dims.kindOf(l.getWorld());
        if (kind == null) return false;
        State st = this.states.get(kind);
        if (st == null || st.version == 0) return false;
        if (kind == DimensionKind.HELL) {
            return ColosseumBuilder.inArena(l.getX() - 0.5, l.getZ() - 0.5) && l.getY() >= st.floor - 8
                    && l.getY() <= st.floor + ColosseumBuilder.MAX_HEIGHT + 10;
        }
        return CathedralPlan.inArena(l.getX() - 0.5, l.getZ() - 0.5) && l.getY() >= st.floor - 1 && l.getY() <= st.floor + 70;
    }

    /**
     * Arenatore schliessen (Gitter) oder oeffnen. Kolosseum: Gitter direkt an der Arena. Kathedrale (seit 0.59, AR8):
     * die Kathedralentore selbst, weil der ganze Innenraum Arena ist; wer genau im Tor steht, wird nach innen gesetzt.
     * Beim Oeffnen bleiben die Tore zu, solange sie noch auf die Diener draussen warten (H5).
     */
    public void setGate(DimensionKind kind, boolean closed) {
        World w = this.dims.world(kind);
        State st = this.states.get(kind);
        if (w != null && st != null && kind == DimensionKind.HEAVEN && st.gateCells.isEmpty() && !st.doorCells.isEmpty()) {
            this.doorMotion.remove(kind);
            if (closed) pushInward(w, st);
            boolean shut = closed || st.doorsClosed;
            for (int i = 0; i < st.doorCells.size(); i++) setDoorCell(w, st, i, shut);
            for (Location l : doorSoundSpots(w, st)) {
                w.playSound(l, closed ? "minecraft:block.iron_door.close" : "minecraft:block.iron_door.open",
                        org.bukkit.SoundCategory.BLOCKS, 2.0f, 0.6f);
            }
            st.gateClosed = closed;
            this.dirty = true;
            save();
            return;
        }
        if (w == null || st == null || st.gateCells.isEmpty()) return;
        BlockData bars = st.gateBlock == null ? null : parse(st.gateBlock);
        BlockData barsEW = st.doorEW == null ? null : parse(st.doorEW), barsNS = st.doorNS == null ? null : parse(st.doorNS);
        for (int[] c : st.gateCells) {
            Block b = w.getBlockAt(c[0], c[1], c[2]);
            // Kolosseum: je Zelle steht dabei, wie das Gitter liegt (drei Tore in zwei Richtungen)
            BlockData use = c.length > 3 ? (c[3] == 1 ? barsEW : barsNS) : bars;
            if (closed && use != null) b.setBlockData(use, false);
            else b.setType(Material.AIR, false);
        }
        Location c = kind == DimensionKind.HELL ? new Location(w, 0.5, st.floor + 3, 0.5)
                : new Location(w, 0.5, st.floor + 3, CathedralPlan.SCREEN_Z - 0.5);
        w.playSound(c, closed ? "minecraft:block.iron_door.close" : "minecraft:block.iron_door.open",
                org.bukkit.SoundCategory.BLOCKS, 2.0f, 0.6f);
        st.gateClosed = closed;
        this.dirty = true;
        save();
    }

    // =====================================================================
    // H5/H6: Tore der Kathedrale
    // =====================================================================

    public JavaPlugin plugin() {
        return this.plugin;
    }

    /** Ist der Boss dieser Dimension besiegt? Dann bleiben die Tore offen (setzt der BossManager). */
    private java.util.function.Predicate<DimensionKind> conquered;
    /** Laufende Tor-Bewegungen: Reihe fuer Reihe (Gitter hebt bzw. senkt sich). */
    private final Map<DimensionKind, DoorMotion> doorMotion = new EnumMap<>(DimensionKind.class);

    private record DoorMotion(boolean closing, int fromY, int toY, int[] next) {}

    public void setConquered(java.util.function.Predicate<DimensionKind> p) {
        this.conquered = p;
    }

    public static boolean doorsEnabled() {
        return de.patrick.forgottenruins.BalanceFile.b("dimensions.cathedral-doors.enabled", true);
    }

    /**
     * SH13 (0.52): Im Kolosseum gibt es keine Tore mehr, die erst nach 5 Dienern aufgehen (Arena von Anfang an offen);
     * mit {@code dimensions.colosseum-doors.enabled: true} wieder wie in 0.50/0.51.
     */
    public static boolean doorsEnabled(DimensionKind kind) {
        if (kind == DimensionKind.HELL) return de.patrick.forgottenruins.BalanceFile.b("dimensions.colosseum-doors.enabled", false);
        return doorsEnabled();
    }

    /** So viele Diener muessen fallen, bis sich die Tore oeffnen. */
    public static int killsNeeded() {
        return Math.max(1, de.patrick.forgottenruins.BalanceFile.i("dimensions.cathedral-doors.kills-needed", 5));
    }

    public boolean doorsClosed(DimensionKind kind) {
        State st = this.states.get(kind);
        return st != null && st.version > 0 && st.doorsClosed && !st.doorCells.isEmpty();
    }

    /** Ein Diener draussen ist gefallen. Liefert den neuen Zaehlerstand (oder -1, wenn die Tore schon offen sind). */
    public int countKill(DimensionKind kind) {
        State st = this.states.get(kind);
        if (st == null || !doorsClosed(kind)) return -1;
        st.doorKills++;
        this.dirty = true;
        if (st.doorKills >= killsNeeded()) setDoors(kind, false, true);
        else save();
        return st.doorKills;
    }

    public void setKills(DimensionKind kind, int n) {
        State st = this.states.get(kind);
        if (st == null) return;
        st.doorKills = Math.max(0, n);
        this.dirty = true;
        if (st.doorsClosed && st.doorKills >= killsNeeded()) setDoors(kind, false, true);
        else save();
    }

    /** Tore oeffnen oder schliessen. {@code animate}: Gitter heben/senken sich Reihe fuer Reihe, mit Klang. */
    public void setDoors(DimensionKind kind, boolean closed, boolean animate) {
        World w = this.dims.world(kind);
        State st = this.states.get(kind);
        if (w == null || st == null || st.version == 0) return;
        if (closed) st.doorKills = 0;
        st.doorsClosed = closed;
        this.dirty = true;
        save();
        if (st.doorCells.isEmpty()) return;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int[] c : st.doorCells) {
            minY = Math.min(minY, c[1]);
            maxY = Math.max(maxY, c[1]);
        }
        if (!animate) {
            this.doorMotion.remove(kind);
            placeDoors(kind, w, st, closed);
            return;
        }
        // oeffnen: das Gitter hebt sich (unten zuerst frei); schliessen: es senkt sich (oben zuerst zu)
        this.doorMotion.put(kind, new DoorMotion(closed, closed ? maxY : minY, closed ? minY : maxY, new int[]{closed ? maxY : minY, 0}));
        for (Location l : doorSoundSpots(w, st)) {
            w.playSound(l, closed ? "minecraft:block.iron_door.close" : "minecraft:block.iron_door.open",
                    org.bukkit.SoundCategory.BLOCKS, 2.0f, 0.5f);
            w.playSound(l, "minecraft:block.chain.place", org.bukkit.SoundCategory.BLOCKS, 1.5f, 0.6f);
        }
    }

    private void tickDoors() {
        for (DimensionKind kind : DimensionKind.values()) {
            DoorMotion m = this.doorMotion.get(kind);
            if (m == null) continue;
            World w = this.dims.world(kind);
            State st = this.states.get(kind);
            if (w == null || st == null) {
                this.doorMotion.remove(kind);
                continue;
            }
            if (++m.next()[1] % 3 != 0) continue;
            int y = m.next()[0];
            for (int i = 0; i < st.doorCells.size(); i++) {
                int[] c = st.doorCells.get(i);
                if (c[1] == y) setDoorCell(w, st, i, m.closing());
            }
            if (y % 2 == 0) {
                for (Location l : doorSoundSpots(w, st)) w.playSound(l, "minecraft:block.chain.step", org.bukkit.SoundCategory.BLOCKS, 1.2f, 0.7f);
            }
            if (y == m.toY()) {
                this.doorMotion.remove(kind);
                for (Location l : doorSoundSpots(w, st)) {
                    w.playSound(l, m.closing() ? "minecraft:block.anvil.land" : "minecraft:block.iron_trapdoor.open",
                            org.bukkit.SoundCategory.BLOCKS, 0.8f, 0.5f);
                }
            } else {
                m.next()[0] = y + (m.closing() ? -1 : 1);
            }
        }
    }

    private void placeDoors(DimensionKind kind, World w, State st, boolean closed) {
        for (int i = 0; i < st.doorCells.size(); i++) setDoorCell(w, st, i, closed);
    }

    private void setDoorCell(World w, State st, int i, boolean closed) {
        int[] c = st.doorCells.get(i);
        String data = closed ? (c[3] == 1 ? st.doorEW : st.doorNS) : (i < st.doorOpen.size() ? st.doorOpen.get(i) : "minecraft:air");
        BlockData d = data == null ? null : parse(data);
        Block b = w.getBlockAt(c[0], c[1], c[2]);
        if (d != null) b.setBlockData(d, false);
        else b.setType(closed ? Material.IRON_BARS : Material.AIR, false);
    }

    /**
     * AR8: Spieler, die beim Schliessen in einer Torzelle stehen, zwei Bloecke nach innen setzen (Hauptportal und
     * Turmportale: nach Norden; Querhausportale: zur Mitte).
     */
    private void pushInward(World w, State st) {
        for (org.bukkit.entity.Player p : w.getPlayers()) {
            Location l = p.getLocation();
            for (int[] c : st.doorCells) {
                if (l.getBlockX() != c[0] || l.getBlockZ() != c[2] || Math.abs(l.getBlockY() - c[1]) > 1) continue;
                Location to = l.clone();
                if (c[3] == 1) to.add(0, 0, -2);
                else to.add(c[0] > 0 ? -2 : 2, 0, 0);
                p.teleport(to);
                break;
            }
        }
    }

    /** Eine Stelle je Tor (Mitte der untersten Reihe), fuer Klaenge und Partikel. */
    private static List<Location> doorSoundSpots(World w, State st) {
        Map<String, double[]> groups = new java.util.LinkedHashMap<>();
        for (int[] c : st.doorCells) {
            String k = (c[3] == 1 ? "z" + c[2] : "x" + c[0]) + (c[3] == 1 ? (c[0] < -8 ? "w" : c[0] > 8 ? "e" : "m") : "");
            double[] a = groups.computeIfAbsent(k, x -> new double[4]);
            a[0] += c[0];
            a[1] = a[1] == 0 ? c[1] : Math.min(a[1], c[1]);
            a[2] += c[2];
            a[3]++;
        }
        List<Location> out = new ArrayList<>();
        for (double[] a : groups.values()) out.add(new Location(w, a[0] / a[3] + 0.5, a[1] + 1, a[2] / a[3] + 0.5));
        return out;
    }

    /**
     * Steht diese Stelle im Inneren der Kathedrale (Langhaus, Querhaus, Vierung, Chor, Chorumgang), unterhalb der
     * Gewoelbe? Fuer den Schutz bei geschlossenen Toren (niemand gelangt ueber Fenster oder Enderperlen hinein).
     */
    public boolean inInterior(Location l) {
        DimensionKind kind = this.dims.kindOf(l.getWorld());
        if (kind == null) return false;
        State st = this.states.get(kind);
        if (st == null || st.version == 0) return false;
        double y = l.getY();
        if (kind == DimensionKind.HELL) {
            // Arena, Raenge und die Tunnel bis zu den Fallgittern
            return y >= st.floor - 8 && y <= st.floor + ColosseumBuilder.MAX_HEIGHT + 10
                    && ColosseumBuilder.ringDistance(l.getBlockX(), l.getBlockZ()) < ColosseumBuilder.DOOR_V;
        }
        if (y < st.floor - 1 || y > st.floor + 38) return false;
        double x = l.getX() - 0.5, z = l.getZ() - 0.5;
        double ax = Math.abs(x);
        if (ax <= CathedralPlan.AISLE_HALF - 1 && z >= CathedralPlan.APSE_Z && z <= CathedralPlan.FACADE_Z - 6) return true;
        if (ax <= CathedralPlan.TRANSEPT_HALF - 2 && z >= CathedralPlan.CROSSING_Z0 + 1 && z <= CathedralPlan.CROSSING_Z1 - 1) return true;
        return CathedralPlan.inArena(x, z);
    }

    /** Vor dem Hauptportal (fuer Spieler, die bei geschlossenen Toren drinnen stehen). */
    public Location outsideFront(DimensionKind kind) {
        World w = this.dims.world(kind);
        State st = this.states.get(kind);
        if (w == null || st == null || st.version == 0) return null;
        if (kind == DimensionKind.HELL) {
            // auf dem Statuenweg vor dem Haupttor, Blick zum Tor
            return new Location(w, 0.5, st.floor, ColosseumBuilder.B + ColosseumBuilder.RING + 12, 180f, 0f);
        }
        return new Location(w, 0.5, st.floor - CathedralBuilder.PLINTH, CathedralPlan.STEPS_END_Z + 3.5, 0f, 0f);
    }

    /** Wer bei geschlossenen Toren im Inneren steht (Ueberleben/Abenteuer), wird hinausgesetzt. Nicht im Testkampf. */
    private void guardInterior(DimensionKind kind) {
        if (!doorsClosed(kind)) return;
        World w = this.dims.world(kind);
        if (w == null) return;
        for (org.bukkit.entity.Player p : w.getPlayers()) {
            if (exempt(p) || !inInterior(p.getLocation())) continue;
            if (this.interiorExempt != null && this.interiorExempt.test(p)) continue;
            Location out = outsideFront(kind);
            if (out == null) continue;
            p.teleportAsync(out);
            p.sendActionBar(net.kyori.adventure.text.Component.text(kind == DimensionKind.HELL ? "Die Tore des Kolosseums sind verschlossen." : "Die Tore der Kathedrale sind verschlossen.",
                    kind == DimensionKind.HEAVEN ? net.kyori.adventure.text.format.NamedTextColor.GOLD
                            : net.kyori.adventure.text.format.NamedTextColor.DARK_RED));
        }
    }

    /** Spieler, die trotz geschlossener Tore drinnen sein duerfen (Testmodus, laufender Kampf). */
    private java.util.function.Predicate<org.bukkit.entity.Player> interiorExempt;

    public void setInteriorExempt(java.util.function.Predicate<org.bukkit.entity.Player> p) {
        this.interiorExempt = p;
    }

    // =====================================================================
    // Schutz
    // =====================================================================

    /** Gehoert diese Stelle zur Kathedrale (Grundriss plus 1 Block, vom Sockel bis zu den Turmspitzen)? */
    private boolean protects(Location l) {
        DimensionKind kind = this.dims.kindOf(l.getWorld());
        if (kind == null) return false;
        State st = this.states.get(kind);
        if (st == null || (st.version == 0 && !building(kind))) return false;
        int floor = st.version == 0 ? l.getBlockY() : st.floor;
        if (kind == DimensionKind.HELL) {
            return ColosseumBuilder.footprint(l.getBlockX(), l.getBlockZ())
                    && l.getY() >= floor - 10 && l.getY() <= floor + ColosseumBuilder.MAX_HEIGHT + 10;
        }
        return CathedralPlan.distance(l.getBlockX(), l.getBlockZ()) <= 1
                && l.getY() >= floor - 10 && l.getY() <= floor + CathedralPlan.MAX_HEIGHT;
    }

    private static boolean exempt(Player p) {
        return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!exempt(event.getPlayer()) && protects(event.getBlock().getLocation())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!exempt(event.getPlayer()) && protects(event.getBlock().getLocation())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent event) {
        if (!exempt(event.getPlayer()) && protects(event.getBlock().getLocation())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> protects(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> protects(b.getLocation()));
    }

    /** Statuen eines aelteren Baus entfernen, sobald ihr Chunk laedt. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        DimensionKind kind = this.dims.kindOf(event.getWorld());
        if (kind == null) return;
        State st = this.states.get(kind);
        if (st == null || st.pendingRemove.isEmpty()) return;
        for (Entity e : event.getEntities()) {
            if (st.pendingRemove.remove(e.getUniqueId().toString())) {
                e.remove();
                this.dirty = true;
            }
        }
    }
}
