package de.patrick.forgottenruins.site;

import de.patrick.forgottenruins.dimension.terrain.Noise2D;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.34: Plan eines Nether-Ortes. Steht fest, bevor ein einziger Block erzeugt ist (siehe {@link NetherPlanner}), und
 * ist fuer alle Chunks derselbe. Jeder Chunk setzt daraus nur seinen eigenen Ausschnitt ({@link NetherBuilder}).
 * <p>
 * Gespeichert werden nur die Eckdaten ({@link Data}); Vorlage, Index und Rauschen werden daraus wieder aufgebaut. So
 * bleibt ein halb erzeugter Ort auch nach einem Neustart oder einer geaenderten Einstellung genau gleich.
 */
final class WorldgenPlan {

    /** Gespeicherte Eckdaten (nether_plans.json). */
    static final class Data {
        String id;
        String type;
        String world;
        int cellX, cellZ;
        int ox, oy, oz, rot;
        int floor;
        String theme;
        long seed;
        /** Gang zur offenen Hoehle: x0, z0, y0, x1, z1, y1 (oder null). */
        int[] gallery;
        /** Ankunftspunkt fuer /fr nether tp: x, y, z und Blickrichtung (Grad). */
        int[] entry;
        /** Geplant mit Gelaende aus dem Weltgenerator (sonst feste Hoehe). */
        boolean terrain;
        /** Notiz zur Platzwahl (fuer /fr nether plan). */
        String note;
        /** PLANNED (Chunks entstehen), REGISTERED (Ort angelegt). */
        String state = "PLANNED";
        /** Chunks, die der Weltgenerator mit diesem Ort erzeugt hat (Schluessel wie {@link #chunkKey}). */
        long[] built;
        /** 0.35: Welt ("nether" oder "overworld"); fehlt bei Plaenen aus 0.34 (Nether). */
        String realm;
        /** 0.35: Bauplan-Variante (Friedhof 0..4). */
        int variant;
        /** 0.35: angebauter Friedhof der Kirche (Variante), -1 = keiner. */
        int annexVariant = -1;
        /** 0.35: Baumreste, die beim Bau zerschnitten wurden (Weltpositionen), fuer den Baum-Aufraeumer beim Anmelden. */
        long[] trees, leaves;
        /**
         * 0.35 (Oberwelt): Gelaendeformung, beim Planen festgehalten (Einstellungen koennen sich spaeter aendern, ein
         * halb gebauter Ort aber nicht): Rand min, Rand max, Mauer ab, Mauer bis, Hoehlen fuellen, Kueste (0/1),
         * Meereshoehe, unterste Welthoehe, Unterbau (0/1).
         */
        int[] shape;
        /**
         * 0.41 (NE8): kopfueber an der Unterseite einer Hoehlendecke (nur Nether-Kirche). Alle Hoehen des Plans (oy,
         * floor, Gang, Ankunft) gelten dann gespiegelt ({@link MirrorCanvas}); {@link #realY} rechnet in die Welt um.
         */
        boolean flip;
    }

    final Data data;
    final SiteType type;
    final Placement placement;
    final int floor;
    final StructureTemplate template;
    final Layout layout;
    final TemplateIndex index;
    final NetherPalette.Theme theme;
    final int margin, apron, rootDepth;
    /** Grundriss in Weltkoordinaten: x0, z0, x1, z1 (einschliesslich). */
    final int[] rect;
    /** Alles, was der Ort veraendert: x0, z0, x1, z1 (Grundriss, Rand, Gang, Schutt). */
    final int[] bounds;
    final Noise2D noise;
    final Set<Long> builtChunks = ConcurrentHashMap.newKeySet();
    /** 0.35: Oberwelt (sonst Nether). */
    final boolean overworld;
    /** 0.41: kopfueber (Hoehen des Plans gespiegelt, siehe {@link MirrorCanvas}). */
    final boolean flipped;
    /** 0.35: angebauter Friedhof (nur Kirche in der Oberwelt), sonst null. */
    final StructureTemplate annexTemplate;
    final Layout annexLayout;
    final Placement annexPlacement;
    final TemplateIndex annexIndex;
    final int[] annexRect;
    /** 0.54 (SH20): Dorf vor dem Nether-Altar (Weltkoordinaten x0, z0, x1, z1), sonst null. */
    final int[] villageRect;
    /** 0.35: Staemme und Laub, die beim Bau zerschnitten wurden (Schluessel {@link TreeCleaner#key}). */
    final Set<Long> treeSeeds = ConcurrentHashMap.newKeySet();
    final Set<Long> clearedLeaves = ConcurrentHashMap.newKeySet();
    /** Labyrinth und Turmschutt, einmal vorab berechnet (siehe {@link PlanOverlay}); kann verworfen werden. */
    private volatile java.lang.ref.SoftReference<PlanOverlay> overlay;

    WorldgenPlan(Data data, StructureTemplate template, Layout layout, int margin, int apron, int rootDepth) {
        this(data, template, layout, margin, apron, rootDepth, null, null, null);
    }

    /** 0.35: mit angebautem Friedhof (Vorlage, Bauplan, Platzierung) oder ohne (alles null). */
    WorldgenPlan(Data data, StructureTemplate template, Layout layout, int margin, int apron, int rootDepth,
                 StructureTemplate annexTemplate, Layout annexLayout, Placement annexPlacement) {
        this.data = data;
        this.overworld = "overworld".equals(data.realm);
        this.flipped = data.flip;
        this.annexTemplate = annexTemplate;
        this.annexLayout = annexLayout;
        this.annexPlacement = annexPlacement;
        this.annexIndex = annexTemplate == null ? null : TemplateIndex.of(annexTemplate, false);
        this.annexRect = annexPlacement == null ? null : annexPlacement.rect();
        if (data.trees != null) for (long k : data.trees) this.treeSeeds.add(k);
        if (data.leaves != null) for (long k : data.leaves) this.clearedLeaves.add(k);
        this.layout = layout;
        this.type = SiteType.valueOf(data.type);
        this.template = template;
        this.placement = new Placement(data.ox, data.oy, data.oz, data.rot, template.sizeX, template.sizeZ);
        this.floor = data.floor;
        this.index = TemplateIndex.of(template, this.type == SiteType.MONASTERY);
        this.theme = data.theme == null ? NetherPalette.Theme.WASTES : NetherPalette.Theme.valueOf(data.theme);
        this.margin = margin;
        this.apron = apron;
        this.rootDepth = rootDepth;
        this.rect = new int[] {data.ox, data.oz, data.ox + this.placement.worldSizeX() - 1, data.oz + this.placement.worldSizeZ() - 1};
        // 0.54 (SH20): Nether-Altar mit zerstoertem Dorf am Weg (zaehlt beim Gelaende wie der Grundriss)
        this.villageRect = this.type == SiteType.SHRINE && !this.overworld && !this.flipped ? villageRect(this.placement) : null;
        int pad = margin + 4;
        int x0 = this.rect[0] - pad, z0 = this.rect[1] - pad, x1 = this.rect[2] + pad, z1 = this.rect[3] + pad;
        if (this.villageRect != null) {
            x0 = Math.min(x0, this.villageRect[0] - pad);
            z0 = Math.min(z0, this.villageRect[1] - pad);
            x1 = Math.max(x1, this.villageRect[2] + pad);
            z1 = Math.max(z1, this.villageRect[3] + pad);
        }
        if (this.annexRect != null) {
            x0 = Math.min(x0, this.annexRect[0] - pad);
            z0 = Math.min(z0, this.annexRect[1] - pad);
            x1 = Math.max(x1, this.annexRect[2] + pad);
            z1 = Math.max(z1, this.annexRect[3] + pad);
        }
        if (data.gallery != null) {
            int[] g = data.gallery;
            x0 = Math.min(x0, Math.min(g[0], g[3]) - 8);
            z0 = Math.min(z0, Math.min(g[1], g[4]) - 8);
            x1 = Math.max(x1, Math.max(g[0], g[3]) + 8);
            z1 = Math.max(z1, Math.max(g[1], g[4]) + 8);
        }
        this.bounds = new int[] {x0, z0, x1, z1};
        this.noise = new Noise2D(data.seed, 3407);
        if (data.built != null) for (long k : data.built) this.builtChunks.add(k);
    }

    String id() {
        return this.data.id;
    }

    /** 0.41: Welt-y zu einer Hoehe des Plans (kopfueber gespiegelt). */
    int realY(int y) {
        return this.flipped ? MirrorCanvas.y(y) : y;
    }

    /**
     * 0.41: Lage in der echten Welt (fuer den angelegten Ort). Kopfueber liegt Bauplan-y 0 oben; {@code oy} ist die
     * kleinste Welt-y.
     */
    Placement realPlacement() {
        if (!this.flipped) return this.placement;
        Placement p = this.placement;
        return new Placement(p.ox(), MirrorCanvas.y(p.oy() + this.template.sizeY - 1), p.oz(), p.rot(), p.sizeX(), p.sizeZ(),
                this.template.sizeY, true);
    }

    /** 0.41: Decke (kopfueber: Block, an dem die Kirche haengt) bzw. Boden in Welt-y. */
    int realFloor() {
        return realY(this.floor);
    }

    /** Waagrechter Abstand ausserhalb des Grundrisses (0 = darin; mit angebautem Friedhof bzw. Dorf: zum naeheren). */
    double outside(int x, int z) {
        double d = outside(this.rect, x, z);
        if (this.villageRect != null) d = Math.min(d, outside(this.villageRect, x, z));
        return this.annexRect == null ? d : Math.min(d, outside(this.annexRect, x, z));
    }

    /** 0.54 (SH20): Flaeche des Dorfes vor dem Nether-Altar in Weltkoordinaten (x0, z0, x1, z1). */
    static int[] villageRect(Placement pl) {
        int[] a = pl.world(NetherVillage.X0, NetherVillage.Z0), b = pl.world(NetherVillage.X1, NetherVillage.Z1);
        return new int[] {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1])};
    }

    static double outside(int[] r, int x, int z) {
        int dx = Math.max(Math.max(r[0] - x, x - r[2]), 0);
        int dz = Math.max(Math.max(r[1] - z, z - r[3]), 0);
        return Math.sqrt(dx * dx + dz * dz);
    }

    boolean touches(int chunkX, int chunkZ) {
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        return x0 + 15 >= this.bounds[0] && x0 <= this.bounds[2] && z0 + 15 >= this.bounds[1] && z0 <= this.bounds[3];
    }

    /** Ueberschneiden sich die Flaechen zweier Plaene (mit {@code gap} Bloecken Abstand)? */
    boolean overlaps(WorldgenPlan o, int gap) {
        return this.bounds[0] - gap <= o.bounds[2] && this.bounds[2] + gap >= o.bounds[0]
                && this.bounds[1] - gap <= o.bounds[3] && this.bounds[3] + gap >= o.bounds[1];
    }

    int chunkX0() { return this.bounds[0] >> 4; }
    int chunkZ0() { return this.bounds[1] >> 4; }
    int chunkX1() { return this.bounds[2] >> 4; }
    int chunkZ1() { return this.bounds[3] >> 4; }

    static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    /** Mitte des Grundrisses (Weltkoordinaten). */
    int centerX() {
        return (this.rect[0] + this.rect[2]) / 2;
    }

    int centerZ() {
        return (this.rect[1] + this.rect[3]) / 2;
    }

    PlanOverlay overlay() {
        java.lang.ref.SoftReference<PlanOverlay> ref = this.overlay;
        PlanOverlay o = ref == null ? null : ref.get();
        if (o != null) return o;
        synchronized (this) {
            ref = this.overlay;
            o = ref == null ? null : ref.get();
            if (o == null) {
                o = PlanOverlay.compute(this);
                this.overlay = new java.lang.ref.SoftReference<>(o);
            }
            return o;
        }
    }

    private volatile NetherPalette palette;

    /** Materialsatz dieses Ortes (einer je Plan, sein Zwischenspeicher ist threadsicher). */
    NetherPalette palette() {
        NetherPalette p = this.palette;
        if (p != null) return p;
        NetherPalette np = new NetherPalette(this.theme, SiteConfig.keepBlocks())
                .groundBelow(this.type == SiteType.CHURCH || this.type == SiteType.MONASTERY)
                .marker(this.type.socketMarker)
                .flipped(this.flipped);                                      // 0.99: kein Nyzel an der Decke
        if (this.type == SiteType.MONASTERY) np.keepWalls(true).fountain(org.bukkit.Material.LAVA);
        this.palette = np;
        return np;
    }

    /** Fester Pseudozufall je Spalte (0 bis 1). */
    double hash(int x, int z, int salt) {
        return Noise2D.hash(this.data.seed, x, z, salt);
    }
}
