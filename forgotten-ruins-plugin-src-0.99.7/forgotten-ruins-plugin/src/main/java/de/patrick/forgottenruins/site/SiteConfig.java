package de.patrick.forgottenruins.site;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.AsyncStructureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.36: Was vom alten Planer (bis 0.35, {@code archiv/alter-planer-0.35/}) uebrig ist.
 * <ul>
 *   <li><b>Einstellungen</b> der Platzwahl je Ortstyp aus {@code config.yml} ({@code structures.<ort>}), fuer
 *       {@link OverworldPlanner}.</li>
 *   <li><b>Strukturen des Datapacks sperren:</b> Das Datapack liefert nur noch das Raster (Abstaende, Biome, /locate).
 *       Bauen darf der Weltgenerator die Orte nirgends; sie entstehen allein ueber {@link WorldgenSites}.</li>
 *   <li>Gemeinsame Helfer (Labyrinth, Erkennungsbloecke, Baeume an Statuen).</li>
 * </ul>
 */
public final class SiteConfig implements Listener {

    /**
     * Platzwahl je Ortstyp.
     * @param raise         0.24: so viele Bloecke hoeher als das Perzentil (Ort sitzt auf einem Sockel)
     * @param maxWaterShare 0.24: hoechstens dieser Anteil der Flaeche darf unter Wasser liegen (0 = kein Wasser)
     * @param maxFillDepth  0.24: tiefer darf der Grund (auch im Wasser) nicht unter der Bodenhoehe liegen
     */
    record Search(int radius, int step, double maxRange, double percentile, int ring, int raise, double maxWaterShare,
                  int maxFillDepth) {
        Search(int radius, int step, double maxRange, double percentile, int ring) {
            this(radius, step, maxRange, percentile, ring, 0, 0, Integer.MAX_VALUE);
        }

        boolean coast() {
            return this.maxWaterShare > 0;
        }
    }

    private final Map<SiteType, Search> search = new EnumMap<>(SiteType.class);
    private final Map<SiteType, int[]> margins = new EnumMap<>(SiteType.class);
    /** Stuetzmauer am Steilhang (Kloster, Kirche an der Kueste). */
    private int wallMin, wallMax;
    /** 0.24.1: Hoehlen unter dem Kloster bis so tief unter den tiefsten Keller fuellen. */
    private int caveDepth;

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public SiteConfig(JavaPlugin plugin) {
        FileConfiguration c = plugin.getConfig();
        for (SiteType t : SiteType.values()) {
            String k = "structures." + t.name().toLowerCase() + ".";
            int[] def = switch (t) {           // Suchradius, Spanne, Rand min, Rand max
                case CHURCH -> new int[] {24, 12, 5, 20};
                case GRAVEYARD -> new int[] {24, 10, 4, 14};
                case SHRINE -> new int[] {20, 8, 3, 10};
                case MONASTERY -> new int[] {40, 16, 6, 24};
            };
            if (t == SiteType.MONASTERY) {
                // 0.24 (Schritt 4): Kloster hoeher auf einen Sockel, Kueste erlaubt, Wasser in der Flaeche wird aufgefuellt
                boolean coast = c.getBoolean(k + "coast", true);
                this.search.put(t, new Search(c.getInt(k + "search-radius", def[0]), 4, c.getDouble(k + "max-height-range", def[1]),
                        clamp(c.getDouble(k + "floor-percentile", 0.75), 0, 1), 3, c.getInt(k + "raise", 1),
                        coast ? clamp(c.getDouble(k + "max-water-share", 0.35), 0, 0.9) : 0, c.getInt(k + "max-fill-depth", 24)));
                this.wallMin = c.getInt(k + "retaining-wall-min", 5);
                this.wallMax = c.getInt(k + "retaining-wall-max", 10);
                this.caveDepth = c.getInt(k + "cave-fill-depth", 12);
            } else if (t == SiteType.CHURCH && c.getBoolean(k + "coast", true)) {
                // 0.32: Kirche am Wasser wie das Kloster: Anteil im Wasser erlaubt, aufgefuellt, Unterbau und Stuetzmauer
                this.search.put(t, new Search(c.getInt(k + "search-radius", def[0]), 4,
                        c.getDouble(k + "max-height-range", def[1]), 0.5, 3, c.getInt(k + "raise", 0),
                        clamp(c.getDouble(k + "max-water-share", 0.35), 0, 0.9), c.getInt(k + "max-fill-depth", 16)));
            } else {
                this.search.put(t, new Search(c.getInt(k + "search-radius", def[0]), 4,
                        c.getDouble(k + "max-height-range", def[1]), t == SiteType.SHRINE ? 0.3 : 0.5, 3));
            }
            this.margins.put(t, new int[] {c.getInt(k + "terrain-margin-min", def[2]), c.getInt(k + "terrain-margin-max", def[3])});
        }
    }

    /** Platzwahl in der Oberwelt ({@link OverworldPlanner}). */
    Search search(SiteType type) {
        return this.search.get(type);
    }

    /** Breite des Uebergangs zum Gelaende {min, max}. */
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

    // =====================================================================
    // Datapack-Strukturen sperren (laeuft auf einem Generierungs-Thread)
    // =====================================================================

    /**
     * Der Weltgenerator schlaegt die Orte weiter vor (Raster aus dem Datapack), bauen darf er sie aber in keiner Welt:
     * In Oberwelt und Nether baut sie das Plugin mit den Chunks, in allen anderen Welten entstehen keine.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStructure(AsyncStructureSpawnEvent event) {
        NamespacedKey key = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getKey(event.getStructure());
        if (key != null && SiteType.byKey(key) != null) event.setCancelled(true);
    }

    // =====================================================================
    // Gemeinsame Helfer
    // =====================================================================

    /** 0.30: Bloecke, an denen das Plugin Orte erkennt (Herz, Sockel): bleiben im Nether-Materialsatz unveraendert. */
    static Set<Material> keepBlocks() {
        Set<Material> keep = EnumSet.of(SiteType.HEART);
        for (SiteType t : SiteType.values()) keep.add(t.socketMarker);
        return keep;
    }

    static int mazeChests() {
        return Math.max(0, de.patrick.forgottenruins.BalanceFile.root().getInt("sites.monastery.maze-chests-per-level", 3));
    }

    static double mazeLoops() {
        return Math.max(0, Math.min(0.5, de.patrick.forgottenruins.BalanceFile.d("sites.monastery.maze-loops", 0.08)));
    }

    /** Alle Baeume, von denen Holz im Grundriss der Kirche steht (vom Keller bis ueber das Dach). */
    static int clearInside(World w, Site s, Set<Long> wood) {
        int[] r = s.placement.rect();
        int y0 = s.data.oy, y1 = s.data.oy + s.layout().sizeY + 20;
        List<Block> seeds = new ArrayList<>();
        for (int x = r[0]; x <= r[2]; x++) {
            for (int z = r[1]; z <= r[3]; z++) {
                for (int y = y0; y <= y1; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (Ground.isLog(b.getType()) && !wood.contains(TreeCleaner.key(b))) seeds.add(b);
                }
            }
        }
        if (seeds.isEmpty()) return 0;
        TreeCleaner c = new TreeCleaner(seeds, wood, new int[] {r[0] - 8, r[1] - 8, r[2] + 8, r[3] + 8}, y0, y1 + 10);
        for (int guard = 0; guard < 10000 && !c.step(w); guard++) { }
        return c.trees();
    }

    /** 0.12.0-f: Baeume, die in eine Statue oder ihren Altar ragen, ganz entfernen. */
    static int clearStatues(World w, Site s, Set<Long> templateWood) {
        List<Block> pts = new ArrayList<>();
        for (Layout.Socket so : s.layout().sockets) pts.add(s.placement.block(w, so.block()));
        int n = TreeCleaner.clearAround(w, pts, 3, 7, templateWood);
        pts.clear();
        for (Layout.Socket so : s.layout().smalls) pts.add(s.placement.block(w, so.block()));
        n += TreeCleaner.clearAround(w, pts, 1, 4, templateWood);
        return n;
    }
}
