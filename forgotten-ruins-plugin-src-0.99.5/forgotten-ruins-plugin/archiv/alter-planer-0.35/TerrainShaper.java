package de.patrick.forgottenruins.site;

import de.patrick.forgottenruins.dimension.terrain.Noise2D;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roadmap S1: Gelaende um einen Ort natuerlich anpassen, Saeule fuer Saeule, verteilt auf mehrere Ticks.
 * <ul>
 *   <li><b>Zielhoehe:</b> direkt am Ort die Bodenhoehe des Ortes, nach aussen weich (Smoothstep) zur natuerlichen Hoehe.
 *       Die Breite des Uebergangs waechst mit dem Hoehenunterschied (flach: schmal, Hang: breit), der Rand ist leicht
 *       verrauscht, damit keine geraden Kanten entstehen.</li>
 *   <li><b>Auffuellen:</b> Oberflaeche wie vorher an dieser Stelle (Gras, Podsol, Moos, Sand ...), darunter Erde, tiefer
 *       Stein. Stammfuesse, die dabei im Boden verschwinden, bleiben stehen (der Baum waechst aus dem neuen Boden).</li>
 *   <li><b>Abtragen:</b> nur Boden und Bodenpflanzen. Steht ein Baum auf abgetragenem Boden, kommt er auf die Liste
 *       fuer {@link TreeCleaner}, der ihn ganz entfernt (keine halben Baeume).</li>
 *   <li><b>Im Ort:</b> Boden ueber der Bodenhoehe weg (die Vorlage setzt den Rest).</li>
 *   <li><b>Ufer:</b> Wasser knapp ausserhalb des angepassten Bereichs wird zu Erde, damit es nicht hineinlaeuft.</li>
 *   <li><b>0.24 Unterbau</b> ({@link #underfill}): liegt der Ort hoeher als das Gelaende, wird unter der Vorlage bis zu
 *       ihrer untersten Zelle mit Stein aufgefuellt (sonst schwebt die Bodenplatte, die Kellermauern stehen frei).</li>
 *   <li><b>0.24 Stuetzmauer</b> ({@link #walls}): faellt das Gelaende am Rand steil ab, entsteht direkt am Ort eine
 *       2 Bloecke dicke Mauer bis zur Bodenhoehe. Bis {@code wallMax} reicht sie bis zum Gelaende, darueber hinaus
 *       beginnt die Boeschung an ihrem Fuss. Am Meer wird so eine Kaimauer daraus.</li>
 *   <li><b>0.24 Kueste</b> ({@link #coast}): Boden auf oder unter Meereshoehe bekommt Sand statt Gras (Strand,
 *       Meeresgrund), Wasser darf in der Flaeche liegen und wird aufgefuellt.</li>
 * </ul>
 * Gebautes (alles, was weder Boden noch Pflanze ist) bleibt immer unberuehrt.
 */
final class TerrainShaper {

    private static final int COLUMNS_PER_TICK = 160;
    /** Uebergang = Hoehenunterschied * Faktor (Boeschung etwa 1 : 1,6). */
    private static final double SLOPE_FACTOR = 1.6;

    private final List<int[]> rects;
    private final List<int[]> others;
    private final int floor;
    private final int minMargin, maxMargin;
    private final boolean drainInside;
    private final int insideTop;
    private final Noise2D noise;
    private int bx0, bz0, bx1, bz1;
    private int cursor = -1;
    private int changed;
    /** 0.24: Unterbau unter der Vorlage (oder null). */
    private StructureTemplate underTemplate;
    private Placement underPlacement;
    /** 0.24: Stuetzmauer ab so viel Gefaelle am Rand (0 = aus), hoechstens so hoch. */
    private int wallMin, wallMax;
    private static final double WALL_THICK = 2.0;
    /** 0.24: Meereshoehe fuer Strand und Meeresgrund (Integer.MIN_VALUE = aus). */
    private int seaLevel = Integer.MIN_VALUE;
    private int underfilled, wallBlocks, cleared;
    /** Stammbloecke auf abgetragenem Boden: diese Baeume entfernt {@link TreeCleaner} ganz. */
    final List<Block> treeSeeds = new ArrayList<>();
    /** 0.24.1: wildes Laub, das zugeschuettet oder ueberbaut wurde. */
    final List<Block> clearedLeaves = new ArrayList<>();
    /** 0.24.1: Hoehlen unter dem Ort so tief unter seiner untersten Zelle fuellen (0 = nur Unterbau). */
    private int caveDepth;
    private int caveFilled;
    /** 0.30 (NE1): Nether. Boden wird ab {@code netherTop} nach unten gesucht, darueber bleibt der Fels (Decke). */
    private boolean nether;
    private int netherTop;

    /**
     * @param rects       Grundflaechen (x0, z0, x1, z1) der Orte, die zusammen angepasst werden
     * @param floor       Hoehe des Bodenblocks der Orte (darauf steht man)
     * @param others      Flaechen anderer Orte: dort nichts veraendern
     * @param drainInside alte, vom Weltgenerator gesetzte Orte: im Quader Wasser weg (bis {@code insideTop})
     */
    TerrainShaper(List<int[]> rects, int floor, int minMargin, int maxMargin, List<int[]> others, boolean drainInside,
                  int insideTop, long seed) {
        this.rects = rects;
        this.others = others;
        this.floor = floor;
        this.minMargin = Math.max(1, minMargin);
        this.maxMargin = Math.max(this.minMargin, maxMargin);
        this.drainInside = drainInside;
        this.insideTop = insideTop;
        this.noise = new Noise2D(seed, 4711);
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int[] r : rects) {
            x0 = Math.min(x0, r[0]);
            z0 = Math.min(z0, r[1]);
            x1 = Math.max(x1, r[2]);
            z1 = Math.max(z1, r[3]);
        }
        int pad = this.maxMargin + 2;
        this.bx0 = x0 - pad;
        this.bz0 = z0 - pad;
        this.bx1 = x1 + pad;
        this.bz1 = z1 + pad;
    }

    /** 0.24: unter dieser Vorlage auffuellen (Gelaende tiefer als ihre unterste Zelle). */
    TerrainShaper underfill(StructureTemplate t, Placement p, int caveDepth) {
        this.underTemplate = t;
        this.underPlacement = p;
        this.caveDepth = Math.max(0, caveDepth);
        return this;
    }

    int cleared() {
        return this.cleared;
    }

    /**
     * 0.30 (NE1): Nether-Gelaende. Gesucht und geraeumt wird nur bis {@code top} (Bodenhoehe + Kopffreiheit), nicht bis
     * zur Grundgestein-Decke. Aufgefuellt wird mit Netherrack, Lava am Rand wird zu Schwarzstein.
     */
    /** 0.31: hohe Vorlage im Nether: im Grundriss nur bis knapp ueber ihre Saeulen raeumen (Hoehlendecke bleibt). */
    private StructureTemplate tallT;
    private Placement tallP;

    TerrainShaper perColumn(StructureTemplate t, Placement p) {
        this.tallT = t;
        this.tallP = p;
        return this;
    }

    /**
     * 0.32: Gewoelbe ueber der Kirche im Nether. Hoehe ueber dem Boden je Spalte (Index wie die Arbeitsflaeche),
     * berechnet beim ersten Schritt: ueber jeder Saeule der Vorlage ihre Hoehe + 3, nach aussen um 1,3 je Block
     * abfallend (bis 14 Bloecke), leicht verrauscht. Was darin an Fels steht, wird ausgehoehlt, Lava am Rand erstarrt.
     */
    private boolean vault;
    private double[] vaultH;
    private int vaulted, sealed;
    private static final int VAULT_REACH = 14;
    private static final double VAULT_SLOPE = 1.3;

    /**
     * 0.32.2: Zugang vom Gewoelbe zur offenen Hoehle: ein Gang (11 breit, in der Mitte 9 hoch, gewoelbt) vom Rand der
     * Kirche in Richtung {@code dir} bis {@code len} Bloecke weit, Boden auf Bodenhoehe. Muss vor dem ersten Schritt
     * gesetzt werden (vergroessert die Arbeitsflaeche).
     */
    private double[] galleryH;
    private double[] gallery;   // mx, mz, dx, dz, t0, len

    TerrainShaper gallery(int[] rect, int[] dir, int len) {
        double dx = dir[0] / 1000.0, dz = dir[1] / 1000.0;
        double n = Math.hypot(dx, dz);
        dx /= n;
        dz /= n;
        double mx = (rect[0] + rect[2]) / 2.0, mz = (rect[1] + rect[3]) / 2.0;
        double hx = (rect[2] - rect[0]) / 2.0 + 1, hz = (rect[3] - rect[1]) / 2.0 + 1;
        double t0 = Math.min(Math.abs(dx) < 1e-6 ? Double.MAX_VALUE : hx / Math.abs(dx),
                Math.abs(dz) < 1e-6 ? Double.MAX_VALUE : hz / Math.abs(dz));
        double t1 = t0 + len + 4;
        this.gallery = new double[] {mx, mz, dx, dz, t0, t1};
        int ex = (int) Math.round(mx + dx * t1), ez = (int) Math.round(mz + dz * t1);
        int pad = GALLERY_HALF + 3;
        if (this.cursor < 0) {
            this.bx0 = Math.min(this.bx0, ex - pad);
            this.bz0 = Math.min(this.bz0, ez - pad);
            this.bx1 = Math.max(this.bx1, ex + pad);
            this.bz1 = Math.max(this.bz1, ez + pad);
        }
        return this;
    }

    private static final int GALLERY_HALF = 5;

    private void computeGallery() {
        int wd = width(), hd = this.bz1 - this.bz0 + 1;
        this.galleryH = new double[wd * hd];
        if (this.gallery == null) return;
        double mx = this.gallery[0], mz = this.gallery[1], dx = this.gallery[2], dz = this.gallery[3];
        for (double t = this.gallery[4] - 3; t <= this.gallery[5]; t += 0.5) {
            for (double sd = -GALLERY_HALF - 1; sd <= GALLERY_HALF + 1; sd += 0.5) {
                int x = (int) Math.round(mx + dx * t - dz * sd) - this.bx0, z = (int) Math.round(mz + dz * t + dx * sd) - this.bz0;
                if (x < 0 || z < 0 || x >= wd || z >= hd) continue;
                double e = sd / (GALLERY_HALF + 1);
                double h = 9 - 5 * e * e;                                  // gewoelbt: Mitte 9, Rand 4
                int i = z * wd + x;
                if (h > this.galleryH[i]) this.galleryH[i] = h;
            }
        }
    }

    TerrainShaper vault() {
        this.vault = true;
        return this;
    }

    int vaulted() {
        return this.vaulted;
    }

    private void computeVault() {
        int wd = width(), hd = this.bz1 - this.bz0 + 1;
        this.vaultH = new double[wd * hd];
        StructureTemplate t = this.tallT;
        for (int lx = 0; lx < t.sizeX; lx++) {
            for (int lz = 0; lz < t.sizeZ; lz++) {
                int top = t.top(lx, lz);
                if (top < 0) continue;
                double v = Math.max(2, top - t.floorBlockY) + 3;
                int[] wxz = this.tallP.world(lx, lz);
                for (int dx = -VAULT_REACH; dx <= VAULT_REACH; dx++) {
                    for (int dz = -VAULT_REACH; dz <= VAULT_REACH; dz++) {
                        int x = wxz[0] + dx - this.bx0, z = wxz[1] + dz - this.bz0;
                        if (x < 0 || z < 0 || x >= wd || z >= hd) continue;
                        double h = v - VAULT_SLOPE * Math.sqrt(dx * dx + dz * dz);
                        int i = z * wd + x;
                        if (h > this.vaultH[i]) this.vaultH[i] = h;
                    }
                }
            }
        }
    }

    /** 0.32: Fels im Gewoelbe ueber dieser Spalte aushoehlen (Boden darunter bleibt, am Rand steigt er an). */
    private void carveVault(World w, int x, int z, double d) {
        if (this.vaultH == null) computeVault();
        if (this.galleryH == null) computeGallery();
        int i = (z - this.bz0) * width() + (x - this.bx0);
        if (i < 0 || i >= this.vaultH.length) return;
        double g = this.galleryH[i];
        double v = this.vaultH[i];
        if (v <= 0 && g <= 0) return;
        double nz = this.noise.fbm(x / 7.0 + 11.3, z / 7.0 - 4.1, 2);
        int top = this.floor + (int) Math.round(Math.max(v + nz * 2.5, g + nz * 1.2));
        // 0.32.2: im Gang bleibt der Boden auf Bodenhoehe (begehbar), sonst steigt er nach aussen an
        int bottom = this.floor + 1 + (d <= 0 || g > 0 ? 0 : (int) Math.round(d * 0.9));
        for (int y = top; y >= bottom; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir()) continue;
            if (Ground.isBuilt(m)) continue;
            touch(b);
            set(b, Material.AIR);
            this.vaulted++;
        }
        // abdichten: Lava neben und ueber dem Hohlraum erstarrt, Kies darueber faellt nicht herunter
        for (int y = bottom; y <= top + 1; y++) {
            for (BlockFace f : SEAL) {
                if (y <= top && f == BlockFace.UP) continue;
                Block n = w.getBlockAt(x, y, z).getRelative(f);
                Material m = n.getType();
                if (m == Material.LAVA) {
                    set(n, Material.BLACKSTONE);
                    this.sealed++;
                } else if (f == BlockFace.UP && (m == Material.GRAVEL || m == Material.SAND || m == Material.RED_SAND)) {
                    set(n, Material.NETHERRACK);
                }
            }
        }
    }

    private static final BlockFace[] SEAL = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP};

    TerrainShaper nether(int top) {
        this.nether = true;
        this.netherTop = top;
        return this;
    }

    int caveFilled() {
        return this.caveFilled;
    }

    /** 0.24: Stuetzmauer, wo das Gelaende am Rand mindestens {@code min} Bloecke tiefer liegt (min 0 = aus). */
    TerrainShaper walls(int min, int max) {
        this.wallMin = Math.max(0, min);
        this.wallMax = Math.max(this.wallMin, max);
        if (this.wallMin > 0 && this.cursor < 0) {                     // Boeschung beginnt erst hinter der Mauer
            int g = (int) Math.ceil(WALL_THICK);
            this.bx0 -= g;
            this.bz0 -= g;
            this.bx1 += g;
            this.bz1 += g;
        }
        return this;
    }

    /** 0.24: Kueste erlaubt, Boden bis knapp ueber {@code seaLevel} wird Sand. */
    TerrainShaper coast(int seaLevel) {
        this.seaLevel = seaLevel;
        return this;
    }

    int underfilled() {
        return this.underfilled;
    }

    int wallBlocks() {
        return this.wallBlocks;
    }

    /** Alle Chunks, die angefasst werden (x0, z0, x1, z1 in Chunk-Koordinaten). */
    int[] chunkArea() {
        return new int[] {this.bx0 >> 4, this.bz0 >> 4, this.bx1 >> 4, this.bz1 >> 4};
    }

    private int width() {
        return this.bx1 - this.bx0 + 1;
    }

    private int total() {
        return width() * (this.bz1 - this.bz0 + 1);
    }

    /** Ein Arbeitsschritt. True = fertig. */
    boolean step(World w) {
        if (this.cursor < 0) {
            int[] c = chunkArea();
            for (int cx = c[0]; cx <= c[2]; cx++) {
                for (int cz = c[1]; cz <= c[3]; cz++) if (!w.isChunkLoaded(cx, cz)) return false;
            }
            this.cursor = 0;
        }
        int end = Math.min(total(), this.cursor + COLUMNS_PER_TICK);
        for (; this.cursor < end; this.cursor++) {
            int x = this.bx0 + this.cursor % width();
            int z = this.bz0 + this.cursor / width();
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return false;
            column(w, x, z);
        }
        return this.cursor >= total();
    }

    boolean started() {
        return this.cursor >= 0;
    }

    int changed() {
        return this.changed;
    }

    /** Abstand (rund, damit die Ecken weich auslaufen) zur naechsten Grundflaeche, 0 = darin. */
    private double distance(int x, int z) {
        double best = Double.MAX_VALUE;
        for (int[] r : this.rects) {
            int dx = Math.max(Math.max(r[0] - x, x - r[2]), 0), dz = Math.max(Math.max(r[1] - z, z - r[3]), 0);
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
        }
        return best;
    }

    private void column(World w, int x, int z) {
        double d = distance(x, z);
        for (int[] o : this.others) if (x >= o[0] && x <= o[2] && z >= o[1] && z <= o[3]) return;
        if (this.nether && this.vault && this.tallT != null) carveVault(w, x, z, d);   // 0.32: zuerst das Gewoelbe
        Ground.Column c = Ground.column(w, x, z, this.netherTop);
        if (d == 0) {
            if (this.drainInside) {
                drain(w, x, z);                                        // alter Ort: innen nur trockenlegen
                return;
            }
            // 0.24.1-b: alles Natuerliche ueber dem Boden bis ganz oben weg (sonst bleibt ueber der Vorlage eine
            // schwebende Insel), auch wenn die Saeule als "gebaut" gilt. Die Vorlage setzt danach ihren Teil.
            clearAbove(w, x, z, this.floor);
            underfill(w, x, z, c);                                     // 0.24: Unterbau, 0.24.1: auch Hoehlen
            // 0.32: Teil der Flaeche ohne Unterbau (angebauter Friedhof am Wasser): bis unter den Boden auffuellen
            if (this.seaLevel != Integer.MIN_VALUE && !coveredByUnder(x, z) && (c.water() || c.top() < this.floor - 1)) {
                fill(w, x, z, c, this.floor - 1);
            }
            return;
        }
        if (c.built() || c.roof()) return;                             // 0.30: Felswand im Nether bleibt stehen
        int diff = c.top() - this.floor;
        // 0.24: Stuetzmauer, wo das Gelaende steil abfaellt. Ihr Fuss ist die neue Ausgangshoehe der Boeschung.
        int wall = wallHeight(-diff, x, z);
        if (wall > 0 && d <= WALL_THICK) {
            wall(w, x, z, c, wall);
            fillBelow(w, x, z, c.top());
            return;
        }
        int base = this.floor - wall;
        double dd = wall > 0 ? d - WALL_THICK : d;                    // Boeschung beginnt am Mauerfuss
        int bdiff = c.top() - base;
        int margin = (int) Math.round(Math.max(this.minMargin, Math.min(this.maxMargin, Math.abs(bdiff) * SLOPE_FACTOR + 2)));
        if (dd > margin) {
            if (dd <= margin + 2) dam(w, x, z);
            fillBelow(w, x, z, c.top());                               // 0.24.1-b: auch hier keine Hoehlen unter dem Ort
            return;
        }
        double n = this.noise.fbm(x / 9.0, z / 9.0, 2);
        double u = Math.max(0, Math.min(1, (dd - 0.5 + n * 1.5) / margin));
        double s = u * u * (3 - 2 * u);
        int target = (int) Math.round(base + bdiff * s);
        if (target > c.top()) fill(w, x, z, c, target);
        else if (target < c.top()) cut(w, x, z, c, target);
        else if (c.water() && this.seaLevel == Integer.MIN_VALUE) dam(w, x, z);
        fillBelow(w, x, z, Math.min(target, c.top()));
    }

    /**
     * 0.24.1-b, im Grundriss: ueber {@code ground} alles Natuerliche bis zum hoechsten Block entfernen (Boden, Stein,
     * Erz, Wasser, Schnee, Pflanzen). Baeume und Riesenpilze werden vorgemerkt und spaeter ganz entfernt.
     * Gebautes bleibt (im Quader der Vorlage ueberschreibt sie es ohnehin).
     */
    private void clearAbove(World w, int x, int z, int ground) {
        int top = this.nether ? this.netherTop : w.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
        if (this.nether && this.tallT != null) {                       // 0.31: Kirche: je Saeule bis ueber ihr Dach
            int[] l = this.tallP.local(x, z);
            top = this.tallP.oy() + Math.max(this.tallT.top(l[0], l[1]), this.tallT.floorBlockY) + 1;
        }
        for (int y = top; y > ground; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir()) continue;
            if (Ground.isBuilt(m)) continue;
            touch(b);
            set(b, Material.AIR);
            this.cleared++;
        }
    }

    /**
     * 0.24.1-b, um den Grundriss: Hoehlen, Grundwasser und Lava unter dem Gelaende ({@code ground} = oberster Boden)
     * bis {@code caveDepth} unter den tiefsten Keller mit Stein fuellen. Wasser ueber dem Boden (Meer, See) bleibt.
     */
    private void fillBelow(World w, int x, int z, int ground) {
        if (this.underTemplate == null || this.caveDepth <= 0) return;
        int from = Math.max(w.getMinHeight() + 1, this.underPlacement.oy() - this.caveDepth);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int y = from; y < ground; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (!Ground.isFillable(b)) continue;
            touch(b);
            set(b, this.nether ? Ground.deepFill(true, r) : y < 0 ? (r.nextInt(10) < 8 ? Material.DEEPSLATE : Material.TUFF)
                    : (r.nextInt(10) < 8 ? Material.STONE : Material.ANDESITE));
            this.caveFilled++;
        }
    }

    /**
     * 0.24: Hoehe der Stuetzmauer an dieser Stelle (0 = keine). Ab {@code wallMin} Gefaelle, hoechstens {@code wallMax};
     * die Schwelle ist leicht verrauscht, damit die Mauer nicht wie mit dem Lineal gezogen an- und auslaeuft.
     */
    private int wallHeight(int drop, int x, int z) {
        if (this.wallMin <= 0 || this.drainInside) return 0;
        double n = this.noise.fbm(x / 13.0 + 31.7, z / 13.0 - 5.3, 2);
        if (drop + n * 1.5 < this.wallMin) return 0;
        return Math.min(drop, this.wallMax);
    }

    /** 0.24: Mauersaeule am Rand: Fundament bis zum Mauerfuss, darueber Mauerwerk bis zur Bodenhoehe. */
    private void wall(World w, int x, int z, Ground.Column c, int height) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int foot = this.floor - height;
        for (int y = c.top() + 1; y <= this.floor; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (!Ground.isFillable(b)) continue;
            touch(b);
            Material m;
            if (this.nether) {                                         // 0.32: Nether-Mauer aus Schwarzstein
                int k = r.nextInt(100);
                m = y <= foot ? (k < 70 ? Material.BLACKSTONE : Material.NETHERRACK)
                        : k < 62 ? Material.POLISHED_BLACKSTONE_BRICKS : k < 88 ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS
                        : Material.GILDED_BLACKSTONE;
            } else if (y <= foot) {
                m = r.nextInt(10) < 7 ? Material.COBBLESTONE : Material.STONE;   // Fundament
            } else {
                int k = r.nextInt(100);
                m = k < 55 ? Material.STONE_BRICKS : k < 78 ? Material.MOSSY_STONE_BRICKS
                        : k < 93 ? Material.CRACKED_STONE_BRICKS : Material.MOSSY_COBBLESTONE;
            }
            set(b, m);
            this.wallBlocks++;
        }
        // auf der Mauerkrone: was dort wuchs, ist weg; ab und zu etwas Moos
        Block above = w.getBlockAt(x, this.floor + 1, z);
        if (Ground.isPlant(above) && above.getType() != Material.WATER) set(above, Material.AIR);
        if (above.getType().isAir() && r.nextInt(100) < 12 && !this.nether) set(above, Material.MOSS_CARPET);
    }

    /** 0.32: Liegt die Spalte im Bauplan des Unterbaus? */
    private boolean coveredByUnder(int x, int z) {
        if (this.underTemplate == null) return false;
        int[] l = this.underPlacement.local(x, z);
        return l[0] >= 0 && l[1] >= 0 && l[0] < this.underTemplate.sizeX && l[1] < this.underTemplate.sizeZ;
    }

    /**
     * 0.24: Unterbau. Unter der untersten Zelle der Vorlage (Strukturleere) bis zum Gelaende mit Stein auffuellen,
     * auch Wasser. Laeuft vor dem Setzen der Vorlage; Saeulen ohne Vorlage-Angabe bleiben, wie sie sind.
     */
    private void underfill(World w, int x, int z, Ground.Column c) {
        if (this.underTemplate == null) return;
        int[] l = this.underPlacement.local(x, z);
        int gap = this.underTemplate.voidTopAt(l[0], l[1]);
        if (gap < 0) {                                                 // Saeule ab y 0 lueckenlos: nur unter der Vorlage
            if (this.caveDepth <= 0 || this.underTemplate.bottomAt(l[0], l[1]) < 0) return;
            gap = -1;
        }
        // bis zur obersten Leerstelle der Vorlage unter dem Hof (auch Luecken zwischen den Kellerebenen); was die
        // Vorlage selbst setzt, ueberschreibt sie danach wieder
        int top = this.underPlacement.oy() + gap;
        // 0.24.1: auch Hoehlen unter dem Ort fuellen, bis caveDepth unter den tiefsten Keller (sonst spawnen dort Monster)
        int from = this.caveDepth > 0 ? Math.max(w.getMinHeight() + 1, this.underPlacement.oy() - this.caveDepth) : c.top() + 1;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int y = from; y <= top; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (!Ground.isFillable(b)) continue;                       // gewachsener Stein, Erz, Gebautes bleibt
            touch(b);
            Material m;
            if (this.nether) {                                         // 0.32: Nether-Gestein
                m = Ground.deepFill(true, r);
                if (y > c.top()) this.underfilled++;
                else this.caveFilled++;
            } else if (y > c.top()) {                                  // ueber dem alten Gelaende: Unterbau
                m = y > top - 2 ? Material.DIRT : r.nextInt(10) < 7 ? Material.STONE : r.nextBoolean() ? Material.ANDESITE : Material.TUFF;
                this.underfilled++;
            } else {                                                   // Hoehle, Grundwasser, Lava
                m = y < 0 ? (r.nextInt(10) < 8 ? Material.DEEPSLATE : Material.TUFF)
                        : (r.nextInt(10) < 8 ? Material.STONE : Material.ANDESITE);
                this.caveFilled++;
            }
            set(b, m);
        }
    }

    /** Boden von oben bis {@code target} auffuellen. */
    private void fill(World w, int x, int z, Ground.Column c, int target) {
        Material surface = beach(target, c) != null ? beach(target, c) : Ground.surfaceFor(c.surface(), this.nether);
        Material sub = Ground.subsoilFor(surface);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int y = c.top() + 1; y <= target; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (!Ground.isFillable(b)) continue;                        // Gebautes bleibt
            touch(b);                                                   // Stamm/Laub zugeschuettet: ganzer Baum weg
            Material m = y == target ? surface : y > target - 4 ? sub : Ground.deepFill(this.nether, r);
            set(b, m);
        }
        Block below = w.getBlockAt(x, c.top(), z);                     // alte Oberflaeche unter der Fuellung: Erde
        if (below.getType() == Material.GRASS_BLOCK || below.getType() == Material.PODZOL || below.getType() == Material.MYCELIUM) {
            set(below, Material.DIRT);
        } else if (below.getType() == Material.CRIMSON_NYLIUM || below.getType() == Material.WARPED_NYLIUM) {
            set(below, Material.NETHERRACK);                           // 0.30: Nyzel braucht Licht von oben
        }
        decorate(w, x, z, target, surface, c.snow());
    }

    /** Boden oberhalb von {@code target} abtragen. Baeume darauf werden fuer den Baum-Aufraeumer gemerkt. */
    private void cut(World w, int x, int z, Ground.Column c, int target) {
        // was auf der alten Oberflaeche steht: Pflanzen weg, Staemme merken
        for (int y = c.top() + 1; y <= c.top() + 3; y++) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (Ground.isLog(m) || Ground.isHugeMushroom(m)) {
                this.treeSeeds.add(b);
                break;
            }
            if (m == Material.WATER || m == Material.LAVA) {
                set(b, Material.AIR);
                continue;
            }
            if (!Ground.isPlant(b)) break;
            set(b, Material.AIR);
        }
        for (int y = c.top(); y > target; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir()) continue;
            if (Ground.isBuilt(m)) break;                              // Gebautes: hier aufhoeren
            touch(b);                                                  // 0.24.1-b: alles Natuerliche weg, auch Erz,
            set(b, Material.AIR);                                      // Amethyst, Spinnennetz (vorher blieb es stehen)
        }
        Block top = w.getBlockAt(x, target, z);
        if (Ground.isSoil(top.getType())) {
            Material surface = beach(target, c) != null ? beach(target, c) : Ground.surfaceFor(c.surface(), this.nether);
            set(top, surface);
            decorate(w, x, z, target, surface, c.snow());
        }
    }

    /**
     * 0.24, Kueste: auf oder knapp ueber Meereshoehe Strand (Sand), darunter Meeresgrund (Sand, Kies oder Ton wie
     * vorher). Null = normale Oberflaeche.
     */
    private Material beach(int target, Ground.Column c) {
        if (this.nether) return null;                                  // 0.32: am Lavasee kein Sand
        if (this.seaLevel == Integer.MIN_VALUE || target > this.seaLevel + 1) return null;
        if (target < this.seaLevel - 1) {
            return switch (c.surface()) {
                case GRAVEL, CLAY, SAND, RED_SAND, MUD -> c.surface();
                default -> Material.SAND;
            };
        }
        return c.surface() == Material.RED_SAND ? Material.RED_SAND : Material.SAND;
    }

    /** Etwas Gras auf neuem Rasen, Schnee, wo vorher Schnee lag. */
    private void decorate(World w, int x, int z, int top, Material surface, boolean snow) {
        Block above = w.getBlockAt(x, top + 1, z);
        if (!above.getType().isAir()) return;
        int k = ThreadLocalRandom.current().nextInt(100);
        if (snow) {
            set(above, Material.SNOW);
        } else if (surface == Material.GRASS_BLOCK && k < 18) {
            set(above, Material.SHORT_GRASS);
        } else if (surface == Material.CRIMSON_NYLIUM && k < 18) {   // 0.30: Nether-Bewuchs
            set(above, k < 3 ? Material.CRIMSON_FUNGUS : Material.CRIMSON_ROOTS);
        } else if (surface == Material.WARPED_NYLIUM && k < 18) {
            set(above, k < 3 ? Material.WARPED_FUNGUS : k < 10 ? Material.NETHER_SPROUTS : Material.WARPED_ROOTS);
        }
    }

    /** Ufer: Wasser knapp ausserhalb wird zu Erde (oben Gras), damit es nicht in den Ort laeuft. */
    private void dam(World w, int x, int z) {
        if (this.nether) {                                             // 0.30: Lava am Rand erstarrt zu Schwarzstein
            for (int y = this.floor - 1; y <= this.floor + 3; y++) {
                Block b = w.getBlockAt(x, y, z);
                if (b.getType() == Material.LAVA) set(b, Material.BLACKSTONE);
            }
            return;
        }
        int topWater = Integer.MIN_VALUE;
        for (int y = this.floor - 1; y <= this.floor + 3; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (b.getType() == Material.WATER) {
                set(b, Material.DIRT);
                topWater = y;
            }
        }
        if (topWater != Integer.MIN_VALUE && w.getBlockAt(x, topWater + 1, z).getType().isAir()) {
            set(w.getBlockAt(x, topWater, z), Material.GRASS_BLOCK);
        }
    }

    /** Alte Orte (vom Weltgenerator gesetzt): im Quader Wasser und Lava weg, Wassergeflutetes trocken. */
    private void drain(World w, int x, int z) {
        for (int y = this.floor - 24; y <= this.insideTop; y++) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m == Material.WATER || m == Material.LAVA || m == Material.BUBBLE_COLUMN || m == Material.KELP
                    || m == Material.KELP_PLANT || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS) {
                set(b, Material.AIR);
            } else if (b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged()) {
                wl.setWaterlogged(false);
                b.setBlockData(wl, false);
                this.changed++;
            }
        }
    }

    /** 0.24.1: Was hier ueberschrieben wird, gehoert vielleicht zu einem Baum oder Riesenpilz: merken. */
    private void touch(Block b) {
        Material m = b.getType();
        if (Ground.isLog(m) || Ground.isHugeMushroom(m)) this.treeSeeds.add(b);
        else if (Ground.isLeaves(m) && Ground.isWildLeaves(b)) this.clearedLeaves.add(b);
    }

    private void set(Block b, Material m) {
        if (Ground.isProtected(b)) return;                             // 0.32.1: nie ans Grundgestein
        b.setType(m, false);
        this.changed++;
    }
}
