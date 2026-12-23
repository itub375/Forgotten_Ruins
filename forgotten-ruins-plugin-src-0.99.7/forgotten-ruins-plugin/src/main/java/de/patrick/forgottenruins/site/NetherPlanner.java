package de.patrick.forgottenruins.site;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.patrick.forgottenruins.dimension.terrain.Noise2D;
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
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.34: Plant die Nether-Orte, bevor es sie gibt. Deterministisch aus Welt-Seed, Strukturraster des Datapacks, Biomen
 * und (wenn verfuegbar) dem Gelaende-Rauschen ({@link NetherTerrain}). Jeder Chunk fragt hier, welche Orte ihn
 * beruehren, und bekommt dieselben Plaene, egal wann und auf welchem Thread er entsteht.
 * <p>
 * <b>Platzwahl mit Gelaende:</b> Kandidaten im Umkreis der Rasterzelle, je vier Drehungen, Bodenhoehen aus den echten
 * Hoehlenboeden. Bewertet wird, wie viel Fels ueber dem Ort weg muss (Gewoelbe), wie viel unter ihm fehlt (Sockel,
 * Lava), wie offen die Umgebung ist (man soll den Ort sehen) und der Abstand zur Rasterzelle. Gebaut wird immer: Passt
 * nichts gut, gewinnt die am wenigsten schlechte Stelle, und der Bau hoehlt aus und fuellt auf. Liegt der Ort ganz im
 * Fels, fuehrt ein Gang zur naechsten offenen Hoehle.
 * <p>
 * <b>Hoehenfenster:</b> Boden nie unter dem Lavasee (y 33), tiefster Keller samt Sockel mit Abstand ueber dem
 * Grundgestein-Boden, Gebaeude samt Gewoelbe mit Abstand unter der Grundgestein-Decke ({@link Ground#NETHER_TOP}).
 * <p>
 * <b>Ueberschneidungen:</b> Kloster vor Kirche vor Altar. Ein Ort, der einen wichtigeren beruehrt, entfaellt.
 */
public final class NetherPlanner extends RasterPlanner {

    /** Einstellungen je Ortstyp: Suchradius, Kandidatenraster, Probenraster, Rand, Vorplatz, Sockeltiefe, Gang. */
    record Cfg(int searchR, int step, int sample, int margin, int apron, int rootDepth, int galleryMax) {}

    static final Map<SiteType, Cfg> CFG = new EnumMap<>(SiteType.class);
    static {
        // 0.54 (Paket 1G): mehr Rand (Freiraum), damit Altar und Kirche nicht zugebaut wirken
        CFG.put(SiteType.SHRINE, new Cfg(16, 4, 3, 8, 3, 5, 24));
        CFG.put(SiteType.CHURCH, new Cfg(24, 6, 4, 11, 3, 13, 36));
        CFG.put(SiteType.MONASTERY, new Cfg(40, 8, 6, 12, 4, 30, 44));    // 0.55.1: Festung, mehr Rand, tiefer Felssockel, weiter suchen
    }

    /** Wichtigkeit bei Ueberschneidungen (groesser gewinnt). */
    @Override
    int rank(SiteType t) {
        return switch (t) {
            case MONASTERY -> 3;
            case CHURCH -> 2;
            case SHRINE -> 1;
            default -> 0;
        };
    }

    /**
     * 0.99: Im Nether mehr Abstand zwischen zwei Orten (vorher 8 Bloecke zwischen den Flaechen): ein Altar mit Dorf
     * stand sonst fast an der Mauer der Festung.
     */
    @Override
    int gap() {
        return 32;
    }

    /** Nether-Festungen und Bastionen (Vanilla-Raster nether_complexes): Orte halten etwas Abstand. */
    private static final SiteLocator.SpreadSet COMPLEXES = new SiteLocator.SpreadSet(27, 4, 30084232, null, 0);

    private final NetherTerrain terrain;

    NetherPlanner(JavaPlugin plugin, SiteManager sites, SiteLocator locator, World world) {
        super(plugin, sites, world, "nether");
        this.terrain = NetherTerrain.create(world, plugin.getLogger());
        for (SiteType t : CFG.keySet()) {
            SiteLocator.SpreadSet s = locator.netherSet(t);
            if (s == null) continue;
            this.sets.put(t, s);
            Tag<Biome> tag = locator.netherTag(t);
            if (tag != null) this.tags.put(t, tag);
            this.layouts.put(t, t == SiteType.MONASTERY ? sites.layout(t, SiteType.FORTRESS_VARIANT) : sites.layout(t));   // 0.55
        }
        init();
        plugin.getLogger().info("Nether-Orte werden mit der Weltgenerierung gebaut (" + this.sets.keySet().stream()
                .map(t -> t.id()).reduce((a, b) -> a + ", " + b).orElse("keine") + "), Gelände: "
                + (this.terrain == null ? "ohne (feste Höhe)" : this.terrain.describe()));
    }

    @Override
    public int build(WorldgenPlan p, BlockCanvas c, int chunkX, int chunkZ) {
        return NetherBuilder.build(p, p.flipped ? new MirrorCanvas(c) : c, chunkX, chunkZ);   // 0.41: kopfueber gespiegelt
    }

    @Override
    public boolean terrainKnown() {
        return this.terrain != null;
    }

    @Override
    int reachChunks(SiteType t) {
        Cfg c = CFG.get(t);
        Layout l = this.layouts.get(t);
        int half = l == null ? 64 : (int) Math.ceil(Math.hypot(l.sizeX, l.sizeZ) / 2);
        if (t == SiteType.SHRINE) half += NetherVillage.REACH;              // 0.54 (SH20): Dorf am Weg vor dem Altar
        return (c.searchR() + half + c.margin() + 6 + c.galleryMax() + 8) / 16 + 2;
    }

    @Override
    int searchRadius(SiteType t) {
        return CFG.get(t).searchR();
    }

    @Override
    boolean siteOk(SiteType t, int bx, int bz) {
        return biomeOk(t, bx, bz, 64);
    }

    /** Plan aus gespeicherten Eckdaten aufbauen (Vorlage, Index). Null, wenn die Vorlage fehlt. */
    @Override
    WorldgenPlan make(WorldgenPlan.Data d) {
        SiteType t = SiteType.valueOf(d.type);
        StructureTemplate tm = template(t, d.seed, d.flip);
        if (tm == null) return null;
        Cfg c = CFG.get(t);
        return new WorldgenPlan(d, tm, this.layouts.get(t), c.margin(), c.apron(), c.rootDepth());
    }

    /** Vorlage wie im Nether: Kirche mit eingestuerztem Turm, Kloster ohne Zwiebeltuerme (zwei Varianten je Typ). */
    static StructureTemplate template(SiteType t, long seed) {
        return template(t, seed, false);
    }

    /** 0.41: Kopfueber steht der Turm noch (er haengt nach unten), also die unveraenderte Vorlage. */
    static StructureTemplate template(SiteType t, long seed, boolean flip) {
        if (t == SiteType.MONASTERY) return StructureTemplate.cached(t, SiteType.FORTRESS_VARIANT);   // 0.55: Festung, nichts eingestuerzt
        StructureTemplate base = StructureTemplate.cached(t);
        if (base == null) return null;
        if (flip || t != SiteType.CHURCH && t != SiteType.MONASTERY) return base;
        StructureTemplate r = base.ruined(t, 0x5EED0000L + (seed & 1));
        return r != null ? r : base;
    }

    /**
     * 0.41 (Test): Ort hier planen, Kopfueber erzwungen ({@code flip} true) oder abgeschaltet (false). Klappt kopfueber
     * nicht, kommt ein Plan ohne {@code flip} zurueck, der nicht gemerkt wird.
     */
    WorldgenPlan manual(SiteType t, int x, int z, boolean flip) {
        String id = this.prefix + "_" + t.id() + "_hier_" + x + "_" + z + (flip ? "_kopf" : "_boden");
        WorldgenPlan.Data d = this.stored.get(id);
        if (d == null) {
            String theme = NetherPalette.themeOf(this.biomes.getBiome(this.world, x, 64, z)).name();
            long seed = mix(this.seed, t.ordinal() + 17, x, z);
            String wid = this.world.getUID().toString();
            d = placeIn(this.terrain, this.seed, t, id, x >> 4, z >> 4, x, z, seed, theme, wid, flip ? 1.0 : 0.0);
            if (d == null) return null;
            if (flip && !d.flip) return make(d);                          // nur zur Meldung, wird nicht gebaut
            this.stored.put(id, d);
            this.dirty = true;
        }
        WorldgenPlan p = make(d);
        if (p != null) this.manual.put(id, p);
        return p;
    }

    /** Stelle, Hoehe und Drehung waehlen (Eckdaten). */
    @Override
    WorldgenPlan.Data place(SiteType t, String id, int rx, int rz, int bx, int bz, long seed) {
        String theme = NetherPalette.themeOf(this.biomes.getBiome(this.world, bx, 64, bz)).name();
        return placeIn(this.terrain, this.seed, t, id, rx, rz, bx, bz, seed, theme, this.world.getUID().toString());
    }

    /**
     * Platzwahl ohne Welt (auch fuer die Vorschau ausserhalb des Servers): Gelaende {@code terrain} (oder null),
     * Welt-Seed fuer das Festungsraster, Rasterzelle, Mitte der Zelle, Seed des Ortes, Bewuchs.
     */
    static WorldgenPlan.Data placeIn(NetherTerrain terrain, long worldSeed, SiteType t, String id, int rx, int rz, int bx, int bz,
                                   long seed, String theme, String worldId) {
        return placeIn(terrain, worldSeed, t, id, rx, rz, bx, bz, seed, theme, worldId, flipChance());
    }

    /** 0.41 (NE10): Anteil der Nether-Kirchen, die kopfueber an einer Hoehlendecke haengen (balance.yml). */
    static double flipChance() {
        return de.patrick.forgottenruins.BalanceFile.d("sites.church.nether-upside-down", 1.0);
    }

    /**
     * Wie oben, mit dem Anteil der Kopfueber-Kirchen {@code flipChance} (1 = immer versuchen, 0 = nie). Findet sich
     * keine passende Hoehlendecke, steht die Kirche am Boden.
     */
    static WorldgenPlan.Data placeIn(NetherTerrain terrain, long worldSeed, SiteType t, String id, int rx, int rz, int bx, int bz,
                                   long seed, String theme, String worldId, double flipChance) {
        String flipNote = null;
        if (t == SiteType.CHURCH && terrain != null && Noise2D.hash(seed, 41, 7, 3) < flipChance) {
            WorldgenPlan.Data f = placeFlipped(terrain, worldSeed, t, id, rx, rz, bx, bz, seed, theme, worldId);
            if (f.flip) return f;
            flipNote = f.note;
            if (flipChance >= 1.0) {
                // 0.54 (SH19): nur noch kopfueber. Keine passende Decke hier: in der Naehe weitersuchen, sonst keine Kirche.
                int step = 2 * CFG.get(t).searchR() + 8;
                int[][] tries = {{step, 0}, {-step, 0}, {0, step}, {0, -step}};
                for (int i = 0; i < tries.length; i++) {
                    int[] o = tries[(int) Math.floorMod(seed + i, (long) tries.length)];
                    WorldgenPlan.Data g = placeFlipped(terrain, worldSeed, t, id, rx, rz, bx + o[0], bz + o[1], seed, theme, worldId);
                    if (g.flip) {
                        g.note = g.note + "; daneben gesucht (" + o[0] + ", " + o[1] + ")";
                        return g;
                    }
                }
                return null;
            }
        }
        WorldgenPlan.Data d = placeUpright(terrain, worldSeed, t, id, rx, rz, bx, bz, seed, theme, worldId);
        if (d != null && flipNote != null) d.note = d.note + "; " + flipNote;
        return d;
    }

    // ---------------------------------------------------------------- 0.41: kopfueber

    /** Hoechstens so viel Fels darf im Schnitt unter der Decke im Weg haengen (Bloecke je Messpunkt). */
    static final double FLIP_MAX_CARVE = 7.0;
    /** Hoechstens so viele Luecken im Fels ueber der Decke (Bloecke je Messpunkt, bis 12 tief). */
    static final double FLIP_MAX_FILL = 3.0;
    /** Mindestens so viele der 24 Messpunkte rund um die Kirche muessen frei sein (man soll sie haengen sehen). */
    static final int FLIP_MIN_OPEN = 14;               // 0.54: mehr Freiraum (vorher 10)
    /** Unterste Spitze (Turm samt Gewoelbe) mindestens hier: ueber dem Lavasee. */
    static final int FLIP_LOWEST = 36;

    /**
     * Kopfueber an der Unterseite einer Hoehlendecke. Gesucht wird mit derselben Platzsuche wie am Boden, nur im
     * gespiegelten Gelaende ({@link MirrorTerrain}). Rueckgabe mit {@code flip = true}, oder (keine passende Decke) mit
     * {@code flip = false} und dem Grund in {@code note}.
     */
    static WorldgenPlan.Data placeFlipped(NetherTerrain terrain, long worldSeed, SiteType t, String id, int rx, int rz, int bx, int bz,
                                          long seed, String theme, String worldId) {
        WorldgenPlan.Data d = new WorldgenPlan.Data();
        StructureTemplate tm = template(t, seed, true);
        if (tm == null) {
            d.note = "kopfüber: Vorlage fehlt";
            return d;
        }
        Cfg cfg = CFG.get(t);
        TemplateIndex ix = TemplateIndex.of(tm, false);
        int fbY = tm.floorBlockY;
        // Gespiegelte Hoehen: Keller samt Fels bleiben unter der Grundgestein-Decke (wie am Boden ueber dem Grundgestein),
        // die Turmspitze samt Gewoelbe bleibt ueber dem Lavasee.
        int fMin = fbY + Ground.NETHER_BOTTOM + 3;
        int fMax = MirrorCanvas.y(FLIP_LOWEST) - ix.maxClearance() - 8;
        if (fMax < fMin) {
            d.note = "kopfüber: zu hoch für den Nether";
            return d;
        }
        NetherTerrain mt = new MirrorTerrain(terrain);
        Search s = new Search(mt, worldSeed, tm, ix, cfg, fMin, fMax, bx, bz);
        s.run();
        int ceil = MirrorCanvas.y(s.bestF);
        // Ohne Decke waere alles darueber Luecke (bis 12 je Messpunkt): das faengt FLIP_MAX_FILL ab.
        if (s.bestCarve > FLIP_MAX_CARVE || s.bestFill > FLIP_MAX_FILL || s.open < FLIP_MIN_OPEN) {
            d.note = String.format(Locale.ROOT, "kopfüber verworfen (Decke %d, Fels darunter %.1f, Lücken darüber %.1f, offen %d/24)",
                    ceil, s.bestCarve, s.bestFill, s.open);
            return d;
        }
        d.id = id;
        d.type = t.name();
        d.world = worldId;
        d.cellX = rx;
        d.cellZ = rz;
        d.seed = seed;
        d.theme = theme;
        d.terrain = true;
        d.flip = true;
        Placement pl = placement(tm, s.bestX, s.bestZ, s.bestRot, s.bestF);
        d.ox = pl.ox();
        d.oy = pl.oy();
        d.oz = pl.oz();
        d.rot = s.bestRot;
        d.floor = s.bestF;
        d.entry = entry(tm, pl, s.bestF);                                 // gespiegelt; die Welt-Hoehe sucht /fr nether tp
        d.note = String.format(Locale.ROOT, "kopfüber an der Decke y %d (Fenster %d–%d), %d Stellen geprüft, Fels darunter %.1f, Lücken darüber %.1f, offen %d/24",
                ceil, MirrorCanvas.y(fMax), MirrorCanvas.y(fMin), s.tested, s.bestCarve, s.bestFill, s.open);
        return d;
    }

    // ---------------------------------------------------------------- am Boden

    static WorldgenPlan.Data placeUpright(NetherTerrain terrain, long worldSeed, SiteType t, String id, int rx, int rz, int bx, int bz,
                                          long seed, String theme, String worldId) {
        StructureTemplate tm = template(t, seed);
        if (tm == null) return null;
        Cfg cfg = CFG.get(t);
        TemplateIndex ix = TemplateIndex.of(tm, t == SiteType.MONASTERY);
        int fbY = tm.floorBlockY;
        int fMin = Math.max(33, fbY + Ground.NETHER_BOTTOM + 3);
        int fMax = Math.max(fMin, Ground.NETHER_TOP - ix.maxClearance() - 8
                - (tm.name.startsWith("forgotten_fortress") ? 12 : 0));   // 0.55.1: Platz fuer das hohe Gewoelbe
        WorldgenPlan.Data d = new WorldgenPlan.Data();
        d.id = id;
        d.type = t.name();
        d.world = worldId;
        d.cellX = rx;
        d.cellZ = rz;
        d.seed = seed;
        d.theme = theme;
        if (t == SiteType.MONASTERY) d.variant = SiteType.FORTRESS_VARIANT;   // 0.55 (SH21): Nether-Kloster ist die Festung
        int cx = bx, cz = bz, rot = (int) Math.floorMod(seed >>> 7, 4), floor;
        if (terrain == null) {
            int hi = Math.min(fMax, fMin + 32);
            floor = fMin + (int) (Noise2D.hash(seed, 1, 2, 3) * (hi - fMin + 1));
            d.note = "ohne Gelände geplant, Boden " + floor;
        } else {
            Search s = new Search(terrain, worldSeed, tm, ix, cfg, fMin, fMax, bx, bz);
            s.village = t == SiteType.SHRINE;                              // 0.54 (SH20): Dorf mit einplanen
            s.run();
            cx = s.bestX;
            cz = s.bestZ;
            rot = s.bestRot;
            floor = s.bestF;
            d.terrain = true;
            Placement pl = placement(tm, cx, cz, rot, floor);
            d.gallery = s.open >= 4 ? null : s.gallery(pl);
            d.note = String.format(Locale.ROOT, "Boden %d (Fenster %d–%d), %d Stellen geprüft, Aushöhlen %.1f, Auffüllen %.1f, offen %d/24%s",
                    floor, fMin, fMax, s.tested, s.bestCarve, s.bestFill, s.open,
                    d.gallery == null ? "" : ", Gang " + Math.round(Math.hypot(d.gallery[3] - d.gallery[0], d.gallery[4] - d.gallery[1])) + " Blöcke");
        }
        Placement pl = placement(tm, cx, cz, rot, floor);
        d.ox = pl.ox();
        d.oy = pl.oy();
        d.oz = pl.oz();
        d.rot = rot;
        d.floor = floor;
        d.entry = entry(tm, pl, floor);
        return d;
    }

    static Placement placement(StructureTemplate tm, int cx, int cz, int rot, int floor) {
        int wsx = (rot & 1) == 0 ? tm.sizeX : tm.sizeZ, wsz = (rot & 1) == 0 ? tm.sizeZ : tm.sizeX;
        return new Placement(cx - wsx / 2, floor - tm.floorBlockY, cz - wsz / 2, rot, tm.sizeX, tm.sizeZ);
    }

    /**
     * Ankunftspunkt fuer /fr nether tp: vor der Tuer der Vorlage (Tuer, die am naechsten am Rand liegt), drei Bloecke
     * ausserhalb des Grundrisses auf dem Vorplatz, mit Blick zum Gebaeude. Ohne Tuer: Mitte der Suedseite.
     */
    static int[] entry(StructureTemplate tm, Placement pl, int floor) {
        int bx = -1, bz = -1, bestEdge = Integer.MAX_VALUE;
        for (StructureTemplate.Cell c : tm.cells) {
            if (c.data() == null || c.y() != tm.floorBlockY + 1) continue;
            if (!c.data().getMaterial().name().endsWith("_DOOR")) continue;
            int edge = Math.min(Math.min(c.x(), tm.sizeX - 1 - c.x()), Math.min(c.z(), tm.sizeZ - 1 - c.z()));
            if (edge < bestEdge) { bestEdge = edge; bx = c.x(); bz = c.z(); }
        }
        int lx, lz, fx, fz;
        if (bx < 0) {
            lx = tm.sizeX / 2; lz = tm.sizeZ + 2; fx = 0; fz = -1;
        } else {
            int w = bx, e = tm.sizeX - 1 - bx, n = bz, s = tm.sizeZ - 1 - bz;
            int m = Math.min(Math.min(w, e), Math.min(n, s));
            if (m == w) { lx = -3; lz = bz; fx = 1; fz = 0; }
            else if (m == e) { lx = tm.sizeX + 2; lz = bz; fx = -1; fz = 0; }
            else if (m == n) { lx = bx; lz = -3; fx = 0; fz = 1; }
            else { lx = bx; lz = tm.sizeZ + 2; fx = 0; fz = -1; }
        }
        int[] wxz = pl.world(lx, lz);
        int[] dir = pl.direction(fx, fz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dir[0], dir[1]));
        return new int[] {wxz[0], floor + 1, wxz[1], Math.round(yaw)};
    }

    // =====================================================================
    // Platzsuche im Gelaende-Rauschen
    // =====================================================================

    static final class Search {
        final NetherTerrain terrain;
        final long worldSeed;
        final StructureTemplate tm;
        final TemplateIndex ix;
        final Cfg cfg;
        final int fMin, fMax, bx, bz;
        final Map<Long, NetherTerrain.Column> cols = new java.util.HashMap<>();
        int bestX, bestZ, bestRot, bestF, tested, open;
        /** 0.54 (SH20): Altar mit Dorf: dessen Flaeche zaehlt bei Aushoehlen, Auffuellen und Freiraum mit. */
        boolean village;
        double bestCost = Double.MAX_VALUE, bestCarve, bestFill;

        /** 0.55.1: so viel Luft ueber dem Gebaeude soll schon frei sein (Festung: viel, damit sie nicht zugebaut wirkt). */
        final int extraClear;

        Search(NetherTerrain terrain, long worldSeed, StructureTemplate tm, TemplateIndex ix, Cfg cfg, int fMin, int fMax, int bx, int bz) {
            this.extraClear = tm.name.startsWith("forgotten_fortress") ? 14 : 3;
            this.terrain = terrain;
            this.worldSeed = worldSeed;
            this.tm = tm;
            this.ix = ix;
            this.cfg = cfg;
            this.fMin = fMin;
            this.fMax = fMax;
            this.bx = bx;
            this.bz = bz;
            this.bestX = bx;
            this.bestZ = bz;
            this.bestF = Math.min(fMax, Math.max(fMin, 64));
        }

        NetherTerrain.Column col(int x, int z) {
            return this.cols.computeIfAbsent(WorldgenPlan.chunkKey(x, z), k -> {
                NetherTerrain.Column c = this.terrain.column(x, z);
                return c != null ? c : new NetherTerrain.Column(0, new boolean[0], new boolean[0]);
            });
        }

        void run() {
            int k = this.cfg.searchR() / this.cfg.step();
            int g = this.cfg.sample();
            for (int i = -k; i <= k; i++) {
                for (int j = -k; j <= k; j++) {
                    int cx = this.bx + i * this.cfg.step(), cz = this.bz + j * this.cfg.step();
                    for (int rot = 0; rot < 4; rot++) {
                        Placement pl = placement(this.tm, cx, cz, rot, 0);
                        List<int[]> samples = new ArrayList<>();               // x, z, Kopffreiheit
                        int x0 = pl.ox(), z0 = pl.oz(), x1 = x0 + pl.worldSizeX() - 1, z1 = z0 + pl.worldSizeZ() - 1;
                        for (int x = Math.floorDiv(x0 + g - 1, g) * g; x <= x1; x += g) {
                            for (int z = Math.floorDiv(z0 + g - 1, g) * g; z <= z1; z += g) {
                                int[] l = pl.local(x, z);
                                samples.add(new int[] {x, z, this.ix.clearance(l[0], l[1]) + this.extraClear});
                            }
                        }
                        int[] vr = this.village ? WorldgenPlan.villageRect(pl) : null;
                        if (vr != null) {
                            for (int x = Math.floorDiv(vr[0] + g - 1, g) * g; x <= vr[2]; x += g) {
                                for (int z = Math.floorDiv(vr[1] + g - 1, g) * g; z <= vr[3]; z += g) {
                                    if (x >= x0 && x <= x1 && z >= z0 && z <= z1) continue;
                                    samples.add(new int[] {x, z, NetherVillage.CLEARANCE + 3});
                                }
                            }
                            x0 = Math.min(x0, vr[0]);
                            z0 = Math.min(z0, vr[1]);
                            x1 = Math.max(x1, vr[2]);
                            z1 = Math.max(z1, vr[3]);
                        }
                        if (samples.isEmpty()) continue;
                        for (int f : floors(cx, cz, x0, z0, x1, z1)) {
                            evaluate(cx, cz, rot, f, samples, x0, z0, x1, z1, Math.hypot(cx - this.bx, cz - this.bz));
                        }
                    }
                }
            }
            this.open = openness(this.bestX, this.bestZ, this.bestRot, this.bestF);
        }

        /** Hoehlenboeden (Fels, darueber zwei Luft) in der Mitte und in den Vierteln, im Fenster. */
        private java.util.Set<Integer> floors(int cx, int cz, int x0, int z0, int x1, int z1) {
            java.util.Set<Integer> out = new java.util.TreeSet<>();
            int[][] pts = {{cx, cz}, {(x0 + cx) / 2, (z0 + cz) / 2}, {(x1 + cx) / 2, (z0 + cz) / 2}, {(x0 + cx) / 2, (z1 + cz) / 2},
                    {(x1 + cx) / 2, (z1 + cz) / 2}};
            for (int[] p : pts) {
                NetherTerrain.Column c = col(p[0], p[1]);
                for (int y = this.fMin; y <= this.fMax; y++) {
                    if (c.solid(y) && c.air(y + 1) && c.air(y + 2)) out.add(y);
                }
            }
            if (out.isEmpty()) out.add(this.bestF);                            // alles Fels oder alles Luft
            return out;
        }

        private void evaluate(int cx, int cz, int rot, int f, List<int[]> samples, int x0, int z0, int x1, int z1, double dist) {
            this.tested++;
            double carve = 0, fill = 0, lava = 0;
            for (int[] s : samples) {
                NetherTerrain.Column c = col(s[0], s[1]);
                int top = Math.min(Ground.NETHER_TOP, f + s[2]);
                for (int y = f + 1; y <= top; y++) if (c.solid(y)) carve++;
                for (int y = f; y > f - 12; y--) {
                    if (c.solid(y)) break;
                    fill++;
                    if (c.lava(y)) lava++;
                }
            }
            double n = samples.size();
            int open = openness(cx, cz, rot, f);
            double cost = carve / n + 1.5 * fill / n + 0.8 * lava / n - 10.0 * open / 24.0 + 0.04 * dist
                    + (nearComplex(x0, z0, x1, z1) ? 20 : 0);
            if (cost < this.bestCost) {
                this.bestCost = cost;
                this.bestX = cx;
                this.bestZ = cz;
                this.bestRot = rot;
                this.bestF = f;
                this.bestCarve = carve / n;
                this.bestFill = fill / n;
            }
        }

        /** Wie offen ist die Umgebung? 24 Punkte rund um den Grundriss (hinter dem Rand): Luft in Kopfhoehe. */
        int openness(int cx, int cz, int rot, int f) {
            Placement pl = placement(this.tm, cx, cz, rot, 0);
            double hx = pl.worldSizeX() / 2.0 + this.cfg.margin() + 3, hz = pl.worldSizeZ() / 2.0 + this.cfg.margin() + 3;
            if (this.village) {                                            // 0.54: Ring um Altar samt Dorf
                int[] vr = WorldgenPlan.villageRect(pl);
                int x0 = Math.min(pl.ox(), vr[0]), z0 = Math.min(pl.oz(), vr[1]);
                int x1 = Math.max(pl.ox() + pl.worldSizeX() - 1, vr[2]), z1 = Math.max(pl.oz() + pl.worldSizeZ() - 1, vr[3]);
                cx = (x0 + x1) / 2;
                cz = (z0 + z1) / 2;
                hx = (x1 - x0 + 1) / 2.0 + this.cfg.margin() + 3;
                hz = (z1 - z0 + 1) / 2.0 + this.cfg.margin() + 3;
            }
            int open = 0;
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                int x = (int) Math.round(cx + Math.cos(a) * hx), z = (int) Math.round(cz + Math.sin(a) * hz);
                NetherTerrain.Column c = col(x, z);
                boolean air = true;
                for (int y = f + 1; y <= f + 4 && air; y++) air = c.air(y);
                if (air) open++;
            }
            return open;
        }

        private boolean nearComplex(int x0, int z0, int x1, int z1) {
            int pad = 48;
            int c0x = (x0 - pad) >> 4, c1x = (x1 + pad) >> 4, c0z = (z0 - pad) >> 4, c1z = (z1 + pad) >> 4;
            for (int i = Math.floorDiv(c0x, COMPLEXES.spacing()); i <= Math.floorDiv(c1x, COMPLEXES.spacing()); i++) {
                for (int j = Math.floorDiv(c0z, COMPLEXES.spacing()); j <= Math.floorDiv(c1z, COMPLEXES.spacing()); j++) {
                    int[] c = SiteLocator.chunkFor(this.worldSeed, i, j, COMPLEXES);
                    if (c[0] >= c0x && c[0] <= c1x && c[1] >= c0z && c[1] <= c1z) return true;
                }
            }
            return false;
        }

        /**
         * Gang zur naechsten offenen Hoehle: in 16 Richtungen von der Mitte nach aussen, ab dem Rand des Hohlraums bis
         * {@link Cfg#galleryMax} weiter. Offen = sechs Bloecke Luft uebereinander auf einem Boden nahe der Ortshoehe.
         * Rueckgabe x0, z0, y0 (Rand des Grundrisses, Ortshoehe), x1, z1, y1 (in der Hoehle) oder null.
         */
        int[] gallery(Placement pl) {
            int cx = pl.ox() + pl.worldSizeX() / 2, cz = pl.oz() + pl.worldSizeZ() / 2, f = this.bestF;
            int[] best = null;
            double bestS = Double.MAX_VALUE;
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8, dx = Math.cos(a), dz = Math.sin(a);
                double tx = dx == 0 ? Double.MAX_VALUE : (pl.worldSizeX() / 2.0) / Math.abs(dx);
                double tz = dz == 0 ? Double.MAX_VALUE : (pl.worldSizeZ() / 2.0) / Math.abs(dz);
                double edge = Math.min(tx, tz);
                for (double s = edge + this.cfg.margin() - 2; s <= edge + this.cfg.margin() + this.cfg.galleryMax(); s += 2) {
                    int x = (int) Math.round(cx + dx * s), z = (int) Math.round(cz + dz * s);
                    NetherTerrain.Column c = col(x, z);
                    int gy = Integer.MIN_VALUE;
                    for (int y = Math.min(Ground.NETHER_TOP - 6, f + 10); y >= Math.max(Ground.NETHER_BOTTOM + 1, f - 1); y--) {
                        boolean run = c.solid(y);
                        for (int k = 1; k <= 6 && run; k++) run = c.air(y + k);
                        if (run) { gy = y; break; }
                    }
                    if (gy == Integer.MIN_VALUE) continue;
                    if (s < bestS) {
                        bestS = s;
                        int ex = (int) Math.round(cx + dx * (edge - 1)), ez = (int) Math.round(cz + dz * (edge - 1));
                        int fx = (int) Math.round(cx + dx * (s + 3)), fz = (int) Math.round(cz + dz * (s + 3));
                        best = new int[] {ex, ez, f, fx, fz, gy};
                    }
                    break;
                }
            }
            return best;
        }
    }
}
