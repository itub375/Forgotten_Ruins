package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.SplittableRandom;

/**
 * 0.34: Baut einen Nether-Ort Saeule fuer Saeule, ein Chunk nach dem anderen (im Weltgenerator) oder nachtraeglich in
 * der geladenen Welt. Jede Entscheidung haengt nur vom Plan und von der eigenen Saeule ab, nie von Nachbar-Chunks. So
 * passen die Chunks nahtlos zusammen, egal in welcher Reihenfolge sie entstehen.
 * <p>
 * Je Saeule, von aussen nach innen:
 * <ol>
 *   <li><b>Lava sichern:</b> natuerliche Lava rund um den Hohlraum wird Basalt (sonst laeuft sie hinein).</li>
 *   <li><b>Gewoelbe:</b> ueber dem Ort alles Natuerliche bis zur Gewoelbehoehe weg. Die Hoehe folgt dem Gebaeude (Turm
 *       hoch, Hof niedrig), weich gerundet und leicht verrauscht, nach aussen faellt sie ab. Gebautes (Festungen) bleibt.
 *       Nie hoeher als {@link Ground#NETHER_TOP}: die Grundgestein-Decke bleibt unberuehrt.</li>
 *   <li><b>Vorplatz und Boeschung</b> (um den Grundriss): auf Ortshoehe eingeebnet, weiter aussen weich zum Gelaende,
 *       nach unten als Felskegel aufgefuellt, nicht als senkrechte Wand.</li>
 *   <li><b>Felssockel</b> (im Grundriss): Die Vorlage setzt ihr Mauerwerk, Keller und Raeume wie immer. Ihr Erdmantel
 *       (der Quader um die Keller) ist aber nur Fuellung: Er reicht so tief wie der Sockel des Ortes, und der ist in der
 *       Mitte am tiefsten, zum Rand hin flach, mit verrauschtem Unterrand, und umschliesst die Keller mit mindestens zwei
 *       Bloecken Fels. Darunter bleibt das Gelaende, wie es ist (Hoehle, Lavasee). Kein Quader mehr unter dem Ort.</li>
 *   <li><b>Gang</b> zur offenen Hoehle, wenn der Planer einen angelegt hat (Sichtbarkeit).</li>
 *   <li><b>Labyrinth und Turmschutt</b> aus dem vorab berechneten {@link PlanOverlay}.</li>
 * </ol>
 */
final class NetherBuilder {

    private static final int TOP = Ground.NETHER_TOP, BOTTOM = Ground.NETHER_BOTTOM;

    private final WorldgenPlan p;
    private final BlockCanvas c;
    private final NetherPalette palette;
    private final PlanOverlay overlay;
    private final int oy, fbY, floor;
    private int placed;

    private NetherBuilder(WorldgenPlan p, BlockCanvas c) {
        this.p = p;
        this.c = c;
        this.palette = p.palette();
        boolean needs = p.type == SiteType.MONASTERY && p.layout != null && p.layout.maze != null || !p.template.towers.isEmpty()
                || p.villageRect != null;                                  // 0.54 (SH20): Dorf am Nether-Altar
        this.overlay = needs ? p.overlay() : null;
        this.oy = p.placement.oy();
        this.fbY = p.template.floorBlockY;
        this.floor = p.floor;
        // Kiel des Felssockels: mindestens so tief wie die Sockeltiefe, und unter den tiefsten Keller hinab
        this.keel = Math.max(p.rootDepth, this.fbY - p.index.minShell() + 4);
        this.fortress = p.template.name.startsWith("forgotten_fortress");
    }

    private final int keel;
    /** 0.55.1: Nether-Festung: tiefer, zerklüfteter Felssockel und viel Luft darüber. */
    private final boolean fortress;

    /** Den Ausschnitt dieses Chunks bauen. Rueckgabe: gesetzte Bloecke. */
    static int build(WorldgenPlan p, BlockCanvas c, int chunkX, int chunkZ) {
        NetherBuilder b = new NetherBuilder(p, c);
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) b.column(x, z);
        }
        return b.placed;
    }

    // =====================================================================

    private void column(int x, int z) {
        int[] l = this.p.placement.local(x, z);
        boolean in = this.p.index.inside(l[0], l[1]);
        double d = in ? 0 : this.p.outside(x, z);
        double n = this.p.noise.fbm(x / 11.0, z / 11.0, 2);
        double reach = this.p.margin + 1.5 + n * 1.5;
        double[] gal = in ? null : galleryAt(x, z, n);
        if (!in && d > reach + 2.5 && gal == null) return;
        SplittableRandom r = new SplittableRandom(this.p.data.seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
        if (in) inside(x, z, l, n, r);
        else if (d <= reach + 2.5) around(x, z, l, d, reach, n, r);
        if (gal != null) gallery(x, z, gal, n, r);
        if (this.overlay != null) applyOverlay(x, z, l, in);
    }

    // ------------------------------------------------------------------ im Grundriss

    private void inside(int x, int z, int[] l, double n, SplittableRandom r) {
        TemplateIndex ix = this.p.index;
        java.util.List<Object[]> fallen = null;                           // 0.99: Truhen kopfueber (y, Block)
        int roof = Math.min(TOP, this.floor + dome(l[0], l[1]) + (int) Math.round(1.5 + 1.5 * n));
        skin(x, z, this.floor + 1, roof + 2);
        for (int y = this.floor + 1; y <= roof; y++) carve(x, y, z);
        int b = bottom(l[0], l[1], x, z, n);
        int top = Math.min(TOP, this.oy + ix.t.sizeY - 1);
        int clearTop = this.fbY + ix.clearance(l[0], l[1]) + 1;
        for (int y = b + 1; y <= top; y++) {
            int ly = y - this.oy;
            StructureTemplate.Cell cell = ix.at(l[0], ly, l[1]);
            if (cell == null) {                                       // ausserhalb der Vorlage: Sockel bis zum Boden
                if (y <= this.floor && fillable(this.c.type(x, y, z))) put(x, y, z, this.palette.ground(r));
                continue;
            }
            if (cell.data() == null) {                                // Luft der Vorlage: Keller, Raeume, Hof
                if (ly < this.fbY || ly <= clearTop) air(x, y, z);
                continue;
            }
            if (ly < this.fbY && ix.softAt(l[0], ly, l[1])) {         // Erdmantel: nur Fuellung
                if (fillable(this.c.type(x, y, z))) put(x, y, z, this.palette.ground(r));
                continue;
            }
            BlockData data = this.palette.apply(this.p.template.decayed(cell.data()), false);
            if (data == null) {
                air(x, y, z);
                continue;
            }
            data = data.clone();
            if (data instanceof org.bukkit.block.data.type.Chest ch) {
                String type = ix.chestType(l[0], ly, l[1], ch.getFacing());     // 0.99: Truhen nebeneinander = grosse Truhe
                if (type != null) ch.setType(type.equals("left") ? org.bukkit.block.data.type.Chest.Type.LEFT
                        : org.bukkit.block.data.type.Chest.Type.RIGHT);
                if (this.p.flipped) {                                     // 0.99: kopfueber "heruntergefallen"
                    int land = ix.landing(l[0], ly, l[1]);
                    if (land != ly) {
                        ch.setType(org.bukkit.block.data.type.Chest.Type.SINGLE);
                        ch.rotate(this.p.placement.rotation());
                        if (fallen == null) fallen = new java.util.ArrayList<>(2);
                        fallen.add(new Object[] {y + (land - ly), ch});
                        air(x, y, z);
                        continue;
                    }
                }
            }
            data.rotate(this.p.placement.rotation());
            this.c.set(x, y, z, data);
            this.placed++;
        }
        if (fallen != null) {                                             // erst jetzt: darunter (Bauplan: darueber) ist gebaut
            for (Object[] f : fallen) {
                this.c.set(x, (int) f[0], z, (BlockData) f[1]);
                this.placed++;
            }
        }
    }

    /**
     * Unterkante des Felssockels unter dieser Bauplan-Saeule (Weltkoordinate y): in der Mitte am tiefsten (Kiel), zum
     * Rand hin flach, immer mindestens zwei Bloecke unter den Kellern samt drei Saeulen seitlich.
     */
    private int bottom(int lx, int lz, int x, int z, double n) {
        TemplateIndex ix = this.p.index;
        double ex = (lx + 0.5 - ix.t.sizeX / 2.0) / (ix.t.sizeX / 2.0), ez = (lz + 0.5 - ix.t.sizeZ / 2.0) / (ix.t.sizeZ / 2.0);
        double e = Math.pow(Math.pow(Math.abs(ex), 4) + Math.pow(Math.abs(ez), 4), 0.25);
        int taper = (int) Math.round(2 + (this.keel - 2) * Math.sqrt(Math.max(0, 1 - e * e)) + 1.5 * n);
        if (this.fortress) {
            // 0.55.1: kein flacher Teller, sondern ein zerkluefteter Felskegel: zur Mitte hin tief, mit Zapfen und Rippen
            double e2 = Math.hypot(ex, ez) / Math.sqrt(2) * 1.25;
            double rough = this.p.noise.fbm(x / 6.0 + 31, z / 6.0 - 17, 3);           // -1..1
            double spikes = Math.max(0, this.p.noise.fbm(x / 2.7 - 5, z / 2.7 + 9, 2)) * 9;
            double core = Math.pow(Math.max(0, 1 - e2), 0.55);
            taper = (int) Math.round(4 + (this.keel - 4) * core + 5 * rough + spikes * (0.4 + core));
        }
        int b = this.floor - Math.max(1, taper);
        int shell = ix.shellBottom(lx, lz);
        if (shell < this.fbY) b = Math.min(b, this.oy + shell - 2 - (int) (this.p.hash(x, z, 7) * 3));
        return Math.max(b, BOTTOM - 1);
    }

    /**
     * Gewoelbehoehe ueber dem Boden an dieser Bauplan-Saeule: so hoch wie das Gebaeude in der Naehe (weich: je Block
     * Abstand etwas niedriger), plus Kopffreiheit.
     */
    private int dome(int lx, int lz) {
        TemplateIndex ix = this.p.index;
        double best = ix.clearance(clampX(lx), clampZ(lz));
        for (int[] o : DOME) {
            int cl = ix.clearance(clampX(lx + o[0]), clampZ(lz + o[1]));
            best = Math.max(best, cl - o[2] * 0.7);
        }
        // auch ueber dem Hof ein richtiges Gewoelbe. 0.54: aufrecht mehr Luft darueber (nicht zugebaut); kopfueber wie
        // bisher, weil darunter der Lavasee liegt.
        if (this.fortress) return Math.max(26, (int) Math.round(best) + 16);    // 0.55.1: Festung frei, nicht zugebaut
        return this.p.flipped ? Math.max(10, (int) Math.round(best) + 5) : Math.max(12, (int) Math.round(best) + 7);
    }

    private static final int[][] DOME = ring();

    private static int[][] ring() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int rad : new int[] {1, 2, 4, 6, 9, 12}) {
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                int dx = d[0] * rad, dz = d[1] * rad;
                out.add(new int[] {dx, dz, (int) Math.round(Math.hypot(dx, dz))});
            }
        }
        return out.toArray(new int[0][]);
    }

    private int clampX(int lx) {
        return Math.max(0, Math.min(this.p.index.t.sizeX - 1, lx));
    }

    private int clampZ(int lz) {
        return Math.max(0, Math.min(this.p.index.t.sizeZ - 1, lz));
    }

    // ------------------------------------------------------------------ um den Grundriss

    private void around(int x, int z, int[] l, double d, double reach, double n, SplittableRandom r) {
        int f = this.floor;
        if (d > reach) {                                              // nur Lava am Rand des Hohlraums sichern
            skin(x, z, f + 1, f + dome(l[0], l[1]) + 2);              // Lava ueber dem Boden laeuft sonst hinein
            return;
        }
        int nat = surface(x, z);
        double apronW = Math.max(3.5, this.p.apron + 1 + n);           // mind. bis zum Ankunftspunkt (3 vor der Tuer)
        boolean rubble = this.overlay != null && this.overlay.rubbleAt(x, z);
        // Schuerze: Der Felssockel laeuft nach aussen schraeg nach oben aus (umgedrehter Kegel), statt senkrecht
        // unter dem Rand des Grundrisses aufzuhoeren.
        int edgeDepth = f - bottom(clampX(l[0]), clampZ(l[1]), x, z, n);
        double skirt = edgeDepth - d * 1.3 + n * 2;
        int t;
        int depth;
        boolean up = false;
        if (nat >= f && d > apronW && !rubble) {                      // Gelaende hoeher: weich hinauf
            // 0.99: Abstand verrauscht. Der Abstand zum rechteckigen Grundriss ist entlang der Seiten gleich, so entstanden
            // lange gerade Stufenreihen im Hang.
            double dn = d + 2.5 * this.p.noise.fbm(x / 7.0 + 53, z / 7.0 - 41, 2);
            double u = Math.max(0, Math.min(1, (dn - apronW) / Math.max(1, reach - apronW)));
            t = (int) Math.round(f + (nat - f) * u * u * (3 - 2 * u));
            depth = 0;
            up = true;
        } else if (d <= apronW || rubble || skirt >= 1) {             // Vorplatz auf Ortshoehe, darunter die Schuerze
            t = f;
            depth = (int) Math.round(Math.max(Math.max(2, 4 + n - d * 0.5), skirt));
        } else if (nat >= f - 6) {                                    // etwas tiefer: Boeschung hinab
            t = Math.max(nat, f - (int) Math.round((d - apronW) * 1.1));
            depth = (int) Math.round(Math.max(2, 4 + n - d * 0.5));
        } else {                                                      // Abgrund, Lavasee: hier kein Boden mehr
            t = nat;
            depth = -1;
        }
        t = Math.max(BOTTOM, Math.min(TOP - 3, t));
        int edge = dome(l[0], l[1]);
        double fu = Math.max(0, Math.min(1, d / reach));
        double fall = 1 - fu * fu * (3 - 2 * fu);
        int roof = Math.min(TOP, f + (int) Math.round(3 + (edge - 3) * fall + 1.5 + 1.5 * n));
        roof = Math.max(roof, t);
        skin(x, z, Math.max(t, f) + 1, roof + 2);                        // 0.34.1: Lavasee darunter bleibt Lava
        // 0.34.1: nie unter Ortshoehe aushoehlen (sonst Schneisen in Lavaseen und Gruben neben dem Ort)
        for (int y = Math.max(t, f) + 1; y <= roof; y++) carve(x, y, z);
        if (up) {
            // 0.99: weich hinauf nur, wo darunter bald gewachsener Boden kommt. Sonst (Hoehle, Ueberhang) entstand eine
            // Reihe einzelner Bloecke frei in der Luft.
            depth = -1;
            for (int y = t; y >= Math.max(BOTTOM, t - 4); y--) {
                if (!fillable(this.c.type(x, y, z))) {
                    depth = t - y;
                    break;
                }
            }
        }
        // Boeschung: vom Vorplatz nach unten auffuellen, zum Rand hin weniger tief (Felskegel statt Wand)
        for (int y = t; y >= Math.max(BOTTOM, t - depth); y--) {
            Material m = this.c.type(x, y, z);
            if (!fillable(m)) break;                                  // gewachsener Boden erreicht
            put(x, y, z, y == t ? this.palette.surface() : this.palette.ground(r));
        }
        if (this.c.type(x, t + 1, z).isAir() && this.c.type(x, t, z) == Material.NETHERRACK && this.palette.surface() != Material.NETHERRACK) {
            put(x, t, z, this.palette.surface());                     // Nyzel/Seelenerde auch auf altem Boden
        }
    }

    /** Oberster gewachsener Boden nahe der Ortshoehe (aus der eigenen Saeule). */
    private int surface(int x, int z) {
        int hi = Math.min(TOP, this.floor + 18), lo = Math.max(BOTTOM, this.floor - 30);
        // 0.99: Felswand nur, wenn der Fels von oben bis auf Ortshoehe durchgeht. Vorher galt schon eine Hoehlendecke auf
        // dieser Hoehe als Wand: Dann wurde bis dort "hinauf" gebaut, mitten in die Luft.
        boolean wall = true;
        for (int y = hi; y > this.floor && wall; y--) wall = solid(this.c.type(x, y, z));
        if (wall) return hi;
        for (int y = hi - 1; y >= lo; y--) {                           // oberster Boden: Fels mit Luft darueber
            if (solid(this.c.type(x, y, z)) && !solid(this.c.type(x, y + 1, z))) return y;
        }
        return lo - 1;                                                 // Abgrund oder Lavasee
    }

    // ------------------------------------------------------------------ Gang zur offenen Hoehle

    /** {Abstand zur Mittellinie, Bodenhoehe, halbe Breite} oder null, wenn die Saeule weit weg ist. */
    private double[] galleryAt(int x, int z, double n) {
        int[] g = this.p.data.gallery;
        if (g == null) return null;
        double vx = g[3] - g[0], vz = g[4] - g[1];
        double len2 = vx * vx + vz * vz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - g[0]) * vx + (z - g[1]) * vz) / len2));
        double px = g[0] + vx * t, pz = g[1] + vz * t;
        double dist = Math.hypot(x - px, z - pz);
        double hw = 4.0 + 0.8 * n;
        if (dist > hw + 2.5) return null;
        return new double[] {dist, Math.round(g[2] + (g[5] - g[2]) * t), hw};
    }

    private void gallery(int x, int z, double[] g, double n, SplittableRandom r) {
        double dist = g[0], hw = g[2];
        int gy = (int) g[1];
        if (dist > hw) {
            skin(x, z, gy + 1, gy + 9);
            return;
        }
        int h = (int) Math.round(4 + 2.5 * Math.sqrt(Math.max(0, 1 - (dist / hw) * (dist / hw))) + 0.7 * n);
        int top = Math.min(TOP, gy + h);
        skin(x, z, gy + 1, top + 2);
        for (int y = gy + 1; y <= top; y++) carve(x, y, z);
        for (int y = gy + 1; y <= Math.min(top, this.floor); y++) {       // 0.34.1: Lava im Gang wird Weg, keine Schneise
            if (this.c.type(x, y, z) == Material.LAVA) put(x, y, z, this.palette.ground(r));
        }
        for (int y = gy; y >= gy - 1 && y >= BOTTOM; y--) {           // Weg: Luecken und Lava ueberbruecken
            if (fillable(this.c.type(x, y, z))) put(x, y, z, y == gy ? this.palette.surface() : this.palette.ground(r));
        }
    }

    // ------------------------------------------------------------------ Labyrinth und Schutt

    private void applyOverlay(int x, int z, int[] l, boolean in) {
        int[] ys = this.overlay.ys(x, z);
        if (ys == null) return;
        BlockData[] ds = this.overlay.blocks(x, z);
        if (this.overlay.villageAt(x, z)) {                               // 0.54: Dorf wie gebaut setzen
            for (int i = 0; i < ys.length; i++) {
                int y = ys[i];
                if (Ground.isProtectedNether(y) || this.c.type(x, y, z) == Material.BEDROCK) continue;
                this.c.set(x, y, z, ds[i]);
                this.placed++;
            }
            return;
        }
        for (int i = 0; i < ys.length; i++) {
            int y = ys[i];
            if (Ground.isProtectedNether(y)) continue;
            boolean maze = in && y - this.oy < this.fbY;
            if (!maze) {                                              // Schutt: nur auf festem Grund, nur in Luft
                Material now = this.c.type(x, y, z);
                if (!(now.isAir() || now == Material.FIRE || now == Material.SOUL_FIRE || Ground.isPlantType(now) && now != Material.LAVA)) continue;
                Material below = this.c.type(x, y - 1, z);
                if (!below.isSolid()) continue;
            }
            this.c.set(x, y, z, ds[i]);
            this.placed++;
        }
    }

    // ------------------------------------------------------------------ Bausteine

    /** Natuerliches entfernen (Fels, Lava, Pflanzen). Grundgestein, Gebautes und die Decke bleiben. */
    private void carve(int x, int y, int z) {
        if (Ground.isProtectedNether(y)) return;
        Material m = this.c.type(x, y, z);
        if (m.isAir() || m == Material.BEDROCK || Ground.isBuilt(m) || m == Material.SPAWNER) return;
        if (m == Material.LAVA && y <= this.floor) return;                // 0.34.1: Lavaseen unter Ortshoehe bleiben ganz
        this.c.set(x, y, z, null);
        this.placed++;
    }

    private void air(int x, int y, int z) {
        if (Ground.isProtectedNether(y)) return;
        Material m = this.c.type(x, y, z);
        if (m.isAir() || m == Material.BEDROCK) return;
        this.c.set(x, y, z, null);
        this.placed++;
    }

    private void put(int x, int y, int z, Material m) {
        if (Ground.isProtectedNether(y) || this.c.type(x, y, z) == Material.BEDROCK) return;
        this.c.setType(x, y, z, m);
        this.placed++;
    }

    /**
     * Natuerliche Lava in diesem Hoehenbereich wird Basalt (laeuft sonst in den Hohlraum). Nur ueber dem Boden der
     * Saeule: Ein Lavasee unter dem Ort bleibt, wie er ist (kein Basaltring).
     */
    private void skin(int x, int z, int y0, int y1) {
        if (this.fortress) y1 += 8;   // 0.55.3: hohes Gewoelbe der Festung, Lava daneben floss sonst in den Hof
        for (int y = Math.max(BOTTOM, y0); y <= Math.min(TOP, y1); y++) {
            if (this.c.type(x, y, z) == Material.LAVA) {
                this.c.setType(x, y, z, Material.BASALT);
                this.placed++;
            }
        }
    }

    /** Darf aufgefuellt werden: Luft, Lava, Feuer, Pflanzen. */
    static boolean fillable(Material m) {
        return m.isAir() || m == Material.LAVA || m == Material.WATER || m == Material.FIRE || m == Material.SOUL_FIRE
                || Ground.isPlantType(m);
    }

    private static boolean solid(Material m) {
        return m.isSolid() && !Ground.isPlantType(m);
    }
}
