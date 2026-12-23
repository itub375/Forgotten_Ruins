package de.patrick.forgottenruins.site;

import io.papermc.paper.registry.tag.Tag;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * 0.35: Plant die Orte der Oberwelt, bevor es sie gibt (wie {@link NetherPlanner} im Nether). Grundlage sind das
 * Strukturraster des Datapacks, die Biome und die Gelaendehoehen aus dem Rauschen des Weltgenerators
 * ({@link NetherTerrain#surface}): oberster fester Block und Wasserspiegel, ohne einen einzigen Chunk.
 * <p>
 * <b>Platzwahl</b> wie beim alten Planer bis 0.35: Kandidaten im Umkreis der Rasterzelle, je vier Drehungen. Gewertet
 * wird die Erdbewegung (mittlere Abweichung vom Boden, Rand halb), die Hoehenspanne und der Abstand zur Zelle. Zu
 * steil, im Wasser (ausser Kueste) oder auf Meereshoehe: dort entsteht nichts. Bei der Kirche zaehlt der angebaute
 * Friedhof mit (gleiche Bodenhoehe, gleiche Drehung).
 * <p>
 * <b>Nicht neben Doerfern:</b> Liegt ein moegliches Dorf (Vanilla-Raster, Dorf-Biom am Startpunkt) in Reichweite,
 * entfaellt der Ort. Ebenso, wenn dort schon ein Ort aus einer aelteren Version steht.
 * <p>
 * <b>Ueberschneidungen:</b> Kloster vor Kirche vor Friedhof vor Altar.
 */
final class OverworldPlanner extends RasterPlanner {

    /** Vanilla-Doerfer (structure_set villages): spacing 34, separation 8, salt 10387312. */
    static final SiteLocator.SpreadSet VILLAGES = new SiteLocator.SpreadSet(34, 8, 10387312, null, 0);
    /** Biome mit Doerfern (has_structure/village_*). */
    private static final Set<String> VILLAGE_BIOMES = Set.of("plains", "meadow", "desert", "savanna", "snowy_plains", "taiga");
    /** So weit reicht ein Dorf hoechstens um seinen Startpunkt (Jigsaw, max_distance_from_center). */
    private static final int VILLAGE_REACH = 80;

    /** Probenraster je Ortstyp (Bloecke). */
    static int sample(SiteType t) {
        return switch (t) {
            case MONASTERY -> 5;
            case CHURCH -> 4;
            default -> 3;
        };
    }

    private final NetherTerrain terrain;
    private final SiteConfig cfg;
    private final int sea, minY;
    private final int waterChurch, waterOther;
    /** Flaechen schon stehender Orte dieser Welt: {Id, Rechteck}. Vom Hauptthread aktualisiert. */
    private volatile List<Map.Entry<String, int[]>> others = List.of();

    OverworldPlanner(JavaPlugin plugin, SiteManager sites, SiteLocator locator, World world, NetherTerrain terrain, SiteConfig cfg) {
        super(plugin, sites, world, "overworld");
        this.terrain = terrain;
        this.cfg = cfg;
        this.sea = world.getSeaLevel();
        this.minY = world.getMinHeight();
        this.waterChurch = plugin.getConfig().getInt("structures.water-margin-church", 24);
        this.waterOther = plugin.getConfig().getInt("structures.water-margin-other", 16);
        for (SiteType t : SiteType.values()) {
            SiteLocator.SpreadSet s = locator.overworldSet(t);
            if (s == null) continue;
            this.sets.put(t, s);
            Tag<Biome> tag = locator.overworldTag(t);
            if (tag != null) this.tags.put(t, tag);
            this.layouts.put(t, sites.layout(t));
        }
        init();
        plugin.getLogger().info("Oberwelt-Orte werden mit der Weltgenerierung gebaut (" + this.sets.keySet().stream()
                .map(SiteType::id).reduce((a, b) -> a + ", " + b).orElse("keine") + "), Gelände " + terrain.describe());
    }

    /** Vom Hauptthread: Flaechen der angelegten Orte dieser Welt. */
    void others(List<Map.Entry<String, int[]>> boxes) {
        this.others = List.copyOf(boxes);
    }

    List<Map.Entry<String, int[]>> others() {
        return this.others;
    }

    @Override
    public int build(WorldgenPlan p, BlockCanvas c, int chunkX, int chunkZ) {
        return OverworldBuilder.build(p, c, chunkX, chunkZ, this.others);
    }

    @Override
    public boolean terrainKnown() {
        return true;
    }

    @Override
    int rank(SiteType t) {
        return switch (t) {
            case MONASTERY -> 4;
            case CHURCH -> 3;
            case GRAVEYARD -> 2;
            case SHRINE -> 1;
        };
    }

    /** Halbe Ausdehnung des Ortes um seine Mitte (Kirche samt Friedhof). */
    private int extent(SiteType t) {
        Layout l = this.sites.layout(t);
        double e = Math.hypot(l.sizeX, l.sizeZ) / 2;
        if (t == SiteType.CHURCH) e += this.sites.layout(SiteType.GRAVEYARD).sizeX + SiteManager.ANNEX_GAP;
        return (int) Math.ceil(e);
    }

    @Override
    int reachChunks(SiteType t) {
        int[] m = this.cfg.margins(t);
        return (searchRadius(t) + extent(t) + m[1] + 10) / 16 + 2;
    }

    @Override
    int searchRadius(SiteType t) {
        return this.cfg.search(t).radius();
    }

    @Override
    boolean siteOk(SiteType t, int bx, int bz) {
        int[] s = this.terrain.surface(bx, bz);
        if (s == null) return false;
        if (!biomeOk(t, bx, bz, s[0], s[0] + 8)) return false;
        SiteConfig.Search set = this.cfg.search(t);
        if (!set.coast()) {
            Layout l = this.sites.layout(t);
            int dry = t == SiteType.CHURCH || t == SiteType.MONASTERY ? this.waterChurch : this.waterOther;
            if (nearWater(bx, bz, Math.max(l.sizeX, l.sizeZ) / 2 + dry)) return false;
        }
        return !nearVillage(bx, bz, extent(t) + searchRadius(t) + this.cfg.margins(t)[1] + VILLAGE_REACH);
    }

    /** Wasser-Biom (Meer, Fluss, Strand, Sumpf) im Umkreis, wie {@link WaterFilter#nearWater}, ohne Welt-Zugriff. */
    private boolean nearWater(int cx, int cz, int radius) {
        for (int x = cx - radius; x <= cx + radius; x += 8) {
            for (int z = cz - radius; z <= cz + radius; z += 8) {
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > radius * radius) continue;
                for (int y : new int[] {56, 63, 70}) if (WaterFilter.isWet(this.biomes.getBiome(this.world, x, y, z))) return true;
            }
        }
        return false;
    }

    /** Moeglicher Dorf-Startpunkt in Reichweite (Raster der Doerfer, Dorf-Biom an der Oberflaeche)? */
    private boolean nearVillage(int bx, int bz, int radius) {
        int c0x = (bx - radius) >> 4, c1x = (bx + radius) >> 4, c0z = (bz - radius) >> 4, c1z = (bz + radius) >> 4;
        for (int i = Math.floorDiv(c0x, VILLAGES.spacing()); i <= Math.floorDiv(c1x, VILLAGES.spacing()); i++) {
            for (int j = Math.floorDiv(c0z, VILLAGES.spacing()); j <= Math.floorDiv(c1z, VILLAGES.spacing()); j++) {
                int[] c = SiteLocator.chunkFor(this.seed, i, j, VILLAGES);
                int vx = (c[0] << 4) + 8, vz = (c[1] << 4) + 8;
                if (Math.hypot(vx - bx, vz - bz) > radius) continue;
                int[] s = this.terrain.surface(vx, vz);
                int y = s == null ? this.sea + 6 : s[1];
                Biome b = this.biomes.getBiome(this.world, vx, y, vz);
                if (b != null && VILLAGE_BIOMES.contains(b.getKey().getKey())) return true;
            }
        }
        return false;
    }

    @Override
    boolean blocked(WorldgenPlan p) {
        String annex = "graveyard_annex_" + p.id();
        for (Map.Entry<String, int[]> o : this.others) {
            if (o.getKey().equals(p.id()) || o.getKey().equals(annex)) continue;
            int[] r = o.getValue();
            for (int[] own : p.annexRect == null ? new int[][] {p.rect} : new int[][] {p.rect, p.annexRect}) {
                if (own[0] - gap() <= r[2] && own[2] + gap() >= r[0] && own[1] - gap() <= r[3] && own[3] + gap() >= r[1]) return true;
            }
        }
        return false;
    }

    @Override
    WorldgenPlan make(WorldgenPlan.Data d) {
        SiteType t = SiteType.valueOf(d.type);
        StructureTemplate tm = StructureTemplate.cached(t, d.variant);
        if (tm == null) return null;
        Layout l = this.sites.layout(t, d.variant);
        StructureTemplate ta = null;
        Layout gl = null;
        Placement pa = null;
        if (d.annexVariant >= 0) {
            ta = StructureTemplate.cached(SiteType.GRAVEYARD, d.annexVariant);
            gl = this.sites.layout(SiteType.GRAVEYARD, d.annexVariant);
            if (ta == null) return null;
            Placement pm = new Placement(d.ox, d.oy, d.oz, d.rot, tm.sizeX, tm.sizeZ);
            pa = Placement.annex(pm, l, gl, d.floor);
        }
        return new WorldgenPlan(d, tm, l, margin(d.shape), 0, 0, ta, gl, pa);
    }

    /** Reichweite der Gelaendeformung um den Grundriss (Boeschung, Mauer, Ufer). */
    static int margin(int[] shape) {
        return shape == null ? 12 : shape[1] + (shape[2] > 0 ? 2 : 0) + 2;
    }

    @Override
    WorldgenPlan.Data place(SiteType t, String id, int rx, int rz, int bx, int bz, long seed) {
        return placeIn(this.terrain, t, id, rx, rz, bx, bz, seed, this.cfg.search(t), shape(t), this.sea,
                this.sites.layout(t), v -> this.sites.layout(SiteType.GRAVEYARD, v), this.world.getUID().toString());
    }

    /** Gelaendeformung je Ortstyp aus den Einstellungen (siehe {@link WorldgenPlan.Data#shape}). */
    int[] shape(SiteType t) {
        int[] m = this.cfg.margins(t);
        SiteConfig.Search s = this.cfg.search(t);
        boolean under = t == SiteType.MONASTERY || t == SiteType.CHURCH && s.coast();
        return new int[] {m[0], m[1], under ? this.cfg.wallMin() : 0, under ? this.cfg.wallMax() : 0, under ? this.cfg.caveDepth() : 0,
                under && s.coast() ? 1 : 0, this.sea, this.minY, under ? 1 : 0};
    }

    // =====================================================================
    // Platzwahl (auch ohne Server, fuer die Vorschau)
    // =====================================================================

    /**
     * Stelle, Hoehe und Drehung waehlen, oder null (keine passende Stelle). {@code graves} liefert den Bauplan einer
     * Friedhof-Variante (fuer den Friedhof selbst und den angebauten der Kirche).
     */
    static WorldgenPlan.Data placeIn(NetherTerrain terrain, SiteType t, String id, int rx, int rz, int bx, int bz, long seed,
                                     SiteConfig.Search set, int[] shape, int sea, Layout mainLayout, IntFunction<Layout> graves,
                                     String worldId) {
        int variant = t == SiteType.GRAVEYARD ? (int) Math.floorMod(seed >>> 11, (long) SiteType.GRAVE_VARIANTS) : 0;
        // 0.48: neben der Kirche zu 50 % ein Obstgarten statt des Friedhofs (eigenstaendige Friedhoefe nie)
        int annexVariant = t == SiteType.CHURCH
                ? SiteType.annexVariant(((seed >>> 29) & 0xFFFF) / 65536.0, (int) Math.floorMod(seed >>> 17, (long) SiteType.GRAVE_VARIANTS)) : -1;
        StructureTemplate tm = StructureTemplate.cached(t, variant);
        // fehlende Vorlage: nicht als "keine Stelle" merken (sonst entstuende hier nie wieder ein Ort)
        if (tm == null) throw new IllegalStateException("Vorlage " + t.id() + " " + variant + " fehlt (Datapack aktiv?)");
        Layout ml = t == SiteType.GRAVEYARD ? graves.apply(variant) : mainLayout;
        Layout gl = annexVariant >= 0 ? graves.apply(annexVariant) : null;
        if (annexVariant >= 0 && StructureTemplate.cached(SiteType.GRAVEYARD, annexVariant) == null) {
            throw new IllegalStateException("Vorlage graveyard " + annexVariant + " fehlt (Datapack aktiv?)");
        }
        Search s = new Search(terrain, tm, ml, gl, set, sea, sample(t));
        s.run(bx, bz);
        if (s.best == null) return null;
        WorldgenPlan.Data d = new WorldgenPlan.Data();
        d.id = id;
        d.type = t.name();
        d.world = worldId;
        d.realm = "overworld";
        d.cellX = rx;
        d.cellZ = rz;
        d.seed = seed;
        d.variant = variant;
        d.annexVariant = annexVariant;
        d.shape = shape;
        d.terrain = true;
        Placement pl = NetherPlanner.placement(tm, s.best[0], s.best[1], s.best[2], s.best[3]);
        d.ox = pl.ox();
        d.oy = pl.oy();
        d.oz = pl.oz();
        d.rot = pl.rot();
        d.floor = s.best[3];
        d.entry = NetherPlanner.entry(tm, pl, d.floor);
        d.note = String.format(Locale.ROOT, "Boden %d, Spanne %.0f, Erdbewegung %.1f, %d Stellen geprüft%s", d.floor, s.bestRange,
                s.bestMove, s.tested, s.wetShare > 0 ? String.format(Locale.ROOT, ", %.0f %% im Wasser", s.wetShare * 100) : "");
        return d;
    }

    /** Suche wie wie im alten Planer (bis 0.35), auf den Hoehen aus dem Rauschen (festes Probenraster, zwischengespeichert). */
    static final class Search {
        final NetherTerrain terrain;
        final StructureTemplate tm;
        final Layout ml, gl;
        final SiteConfig.Search set;
        final int sea, g;
        final Map<Long, int[]> cache = new HashMap<>();
        /** cx, cz, Drehung, Boden. */
        int[] best;
        double bestScore = Double.MAX_VALUE, bestRange, bestMove, wetShare;
        int tested;
        private static final int[] MISSING = new int[0];

        Search(NetherTerrain terrain, StructureTemplate tm, Layout ml, Layout gl, SiteConfig.Search set, int sea, int g) {
            this.terrain = terrain;
            this.tm = tm;
            this.ml = ml;
            this.gl = gl;
            this.set = set;
            this.sea = sea;
            this.g = g;
        }

        int[] surf(int x, int z) {
            int[] s = this.cache.computeIfAbsent(WorldgenPlan.chunkKey(x, z), k -> {
                int[] v = this.terrain.surface(x, z);
                return v == null ? MISSING : v;
            });
            return s.length == 0 ? null : s;
        }

        void run(int bx, int bz) {
            int r = this.set.radius(), st = this.set.step();
            for (int dx = -r; dx <= r; dx += st) {
                for (int dz = -r; dz <= r; dz += st) {
                    if (dx * dx + dz * dz > r * r) continue;
                    for (int rot = 0; rot < 4; rot++) evaluate(bx + dx, bz + dz, rot, Math.hypot(dx, dz));
                }
            }
        }

        private int snap(int v) {
            return Math.floorDiv(v, this.g) * this.g;
        }

        private void evaluate(int cx, int cz, int rot, double dist) {
            this.tested++;
            Placement pm = NetherPlanner.placement(this.tm, cx, cz, rot, 0);
            List<int[]> rects = new ArrayList<>(2);
            rects.add(pm.rect());
            if (this.gl != null) rects.add(Placement.annex(pm, this.ml, this.gl, 0).rect());
            boolean coast = this.set.coast();
            List<Integer> inner = new ArrayList<>(), dry = new ArrayList<>(), ring = new ArrayList<>();
            int wet = 0;
            int gr = this.set.ring();
            for (int[] r : rects) {
                for (int x = snap(r[0] + this.g - 1); x <= r[2]; x += this.g) {
                    for (int z = snap(r[1] + this.g - 1); z <= r[3]; z += this.g) {
                        int[] s = surf(x, z);
                        if (s == null) return;
                        boolean water = s[1] > s[0];
                        if (water && !coast) return;
                        inner.add(s[0]);
                        if (water) wet++;
                        else dry.add(s[0]);
                    }
                }
                for (int x = snap(r[0] - gr); x <= r[2] + gr; x += this.g) {
                    for (int z : new int[] {snap(r[1] - gr), snap(r[3] + gr + this.g - 1)}) {
                        if (!ringSample(x, z, coast, ring)) return;
                    }
                }
                for (int z = snap(r[1] - gr); z <= r[3] + gr; z += this.g) {
                    for (int x : new int[] {snap(r[0] - gr), snap(r[2] + gr + this.g - 1)}) {
                        if (!ringSample(x, z, coast, ring)) return;
                    }
                }
            }
            if (inner.isEmpty() || dry.isEmpty()) return;
            if (wet > this.set.maxWaterShare() * inner.size()) return;
            int[] sorted = dry.stream().mapToInt(Integer::intValue).sorted().toArray();
            double range = pct(sorted, 0.95) - pct(sorted, 0.05);
            if (range > this.set.maxRange()) return;
            int floor = (int) Math.round(pct(sorted, this.set.percentile())) + this.set.raise();
            if (coast) floor = Math.max(floor, this.sea + 2);
            else if (floor <= this.sea) return;
            int lowest = inner.stream().mapToInt(Integer::intValue).min().orElse(floor);
            if (floor - lowest > this.set.maxFillDepth()) return;
            double sum = 0, wsum = 0;
            for (int h : inner) { sum += Math.abs(h - floor); wsum += 1; }
            for (int h : ring) { sum += 0.5 * Math.abs(h - floor); wsum += 0.5; }
            double score = sum / wsum + 0.3 * range + 0.02 * dist;
            if (score < this.bestScore) {
                this.bestScore = score;
                this.best = new int[] {cx, cz, rot, floor};
                this.bestRange = range;
                this.bestMove = sum / wsum;
                this.wetShare = wet / (double) inner.size();
            }
        }

        private boolean ringSample(int x, int z, boolean coast, List<Integer> ring) {
            int[] s = surf(x, z);
            if (s == null || s[1] > s[0] && !coast) return false;
            ring.add(s[0]);
            return true;
        }

        private static double pct(int[] sorted, double p) {
            if (sorted.length == 1) return sorted[0];
            double idx = p * (sorted.length - 1);
            int lo = (int) Math.floor(idx), hi = (int) Math.ceil(idx);
            return sorted[lo] + (sorted[hi] - sorted[lo]) * (idx - lo);
        }
    }
}
