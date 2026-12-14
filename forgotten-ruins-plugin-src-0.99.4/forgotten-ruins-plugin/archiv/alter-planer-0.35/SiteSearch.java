package de.patrick.forgottenruins.site;

import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Roadmap S1: die flachste Stelle fuer einen Ort suchen. Der Weltgenerator liefert nur den ungefaehren Ort; geprueft
 * werden Kandidaten im Raster um diesen Punkt, jeweils in allen vier Drehungen. Bei der Kirche zaehlt der angebaute
 * Friedhof mit, beide liegen auf derselben Bodenhoehe.
 * <p>
 * Bewertung je Kandidat: mittlere Abweichung vom Boden (= Erdbewegung) plus ein Teil der Hoehenspanne, ein kleiner
 * Aufschlag fuer die Entfernung vom Vorschlag. Ausgeschlossen: Wasser im oder am Ort, Gebautes, andere Orte, zu steil.
 */
final class SiteSearch {

    /** Gefundener Platz: Hauptort, bei der Kirche der Friedhof, Bodenhoehe (Block, auf dem man steht). */
    record Result(Placement main, Placement annex, int floor, double score, double range, int tested) {
        List<int[]> rects() {
            List<int[]> out = new ArrayList<>();
            out.add(rect(this.main));
            if (this.annex != null) out.add(rect(this.annex));
            return out;
        }
    }

    /**
     * Einstellungen je Ortstyp.
     * @param raise         0.24: so viele Bloecke hoeher als das Perzentil (Ort sitzt auf einem Sockel)
     * @param maxWaterShare 0.24: hoechstens dieser Anteil der Flaeche darf unter Wasser liegen (0 = kein Wasser)
     * @param maxFillDepth  0.24: tiefer darf der Grund (auch im Wasser) nicht unter der Bodenhoehe liegen
     */
    record Settings(int radius, int step, double maxRange, double percentile, int ring, int raise, double maxWaterShare,
                    int maxFillDepth) {
        Settings(int radius, int step, double maxRange, double percentile, int ring) {
            this(radius, step, maxRange, percentile, ring, 0, 0, Integer.MAX_VALUE);
        }

        boolean coast() {
            return this.maxWaterShare > 0;
        }
    }

    private final World world;
    private final List<int[]> others;
    private final int seaLevel;
    private final Map<Long, Ground.Column> cache = new HashMap<>();
    private int tested;
    /** Warum Kandidaten verworfen wurden: andere Orte, Wasser, Gebautes, zu steil, zu tief, kleinste Spanne. */
    private int nearSite, water, built, steep, low, deep, roof, bedrock;
    /** 0.30 (NE1): Nether-Welt: Boden unter der Decke suchen, je Bodenebene getrennt. */
    private final boolean nether;
    /** 0.30: Nether, Suche ab dieser Hoehe nach unten (Bodenebene + Kopffreiheit). */
    private int netherStart;
    /** 0.31: Nether, gerade gepruefte Bodenebene. */
    private int netherLevel;
    /**
     * 0.31: hohe Vorlage (Kirche): Kopffreiheit je Saeule aus dem Bauplan statt einer festen Hoehe fuer die ganze
     * Flaeche. Ueber dem Hof reichen ein paar Bloecke, ueber dem Turm muessen es fast 40 sein.
     */
    private StructureTemplate tall;
    /**
     * 0.32: zweiter Durchgang im Nether: Passt nirgends genug Luft ueber die Kirche, zaehlt nur noch der Boden.
     * Fels darueber hoehlt das Plugin danach zu einem Gewoelbe aus ({@link TerrainShaper#vault}).
     */
    private boolean carve;

    /** 0.32: Wurde fuer das Ergebnis ausgehoehlt (zweiter Durchgang)? */
    boolean carved() {
        return this.carve;
    }

    /** 0.31: so viel Luft ueber der Bodenebene wird mindestens geprueft (Gelaende darf so weit ansteigen). */
    static final int MIN_NEED = 10;
    /** 0.31: Zuschlag ueber dem hoechsten Block der Saeule (der Boden kann etwas ueber der Ebene liegen). */
    static final int NEED_SLACK = 6;
    private double minRange = Double.MAX_VALUE;
    private final Map<org.bukkit.Material, Integer> builtSeen = new HashMap<>();

    /** Kurzer Grund, warum nichts gepasst hat (fuer das Log). */
    String why() {
        List<String> out = new ArrayList<>();
        if (this.steep > 0) out.add(this.steep + "× zu uneben" + (this.minRange < Double.MAX_VALUE
                ? String.format(java.util.Locale.ROOT, " (beste Spanne %.0f)", this.minRange) : ""));
        if (this.water > 0) out.add(this.water + "× Wasser");
        if (this.built > 0) {
            String what = this.builtSeen.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3)
                    .map(e -> e.getKey().name().toLowerCase()).collect(java.util.stream.Collectors.joining(", "));
            out.add(this.built + "× Gebautes (" + what + ")");
        }
        if (this.low > 0) out.add(this.low + "× auf Meereshöhe");
        if (this.deep > 0) out.add(this.deep + "× zu tief aufzufüllen");
        if (this.nearSite > 0) out.add(this.nearSite + "× zu nah an einem Ort");
        if (this.roof > 0) out.add(this.roof + "× Decke oder Hang zu nah");
        if (this.bedrock > 0) out.add(this.bedrock + "× zu nah am Grundgestein");
        if (this.closed > 0) out.add(this.closed + "× ganz im Fels (keine offene Höhle in " + MAX_OPEN + " Blöcken)");
        if (this.nether && this.levels == 0) out.add("keine Bodenebene mit genug Platz darüber");
        return this.tested + " Stellen geprüft: " + String.join(", ", out);
    }

    SiteSearch(World world, List<int[]> others) {
        this.world = world;
        this.others = others;
        this.seaLevel = world.getSeaLevel();
        this.nether = world.getEnvironment() == World.Environment.NETHER;
    }

    /** 0.30: Zahl der geprueften Nether-Bodenebenen (fuer das Log). */
    private int levels;

    /** 0.31: Kopffreiheit je Saeule nach diesem Bauplan pruefen (nur im Nether wirksam). */
    SiteSearch perColumn(StructureTemplate t) {
        this.tall = t;
        return this;
    }

    /** 0.31: Luft, die an dieser Weltstelle ueber der Bodenebene frei sein muss (nach dem Bauplan unter ihr). */
    private int need(Placement pm, int x, int z) {
        int[] l = pm.local(x, z);
        int t = this.tall.top(l[0], l[1]);
        if (t < 0) return MIN_NEED;
        return Math.max(MIN_NEED, t - this.tall.floorBlockY + NEED_SLACK);
    }

    /** Grundflaeche (x0, z0, x1, z1) einer Platzierung. */
    static int[] rect(Placement p) {
        return new int[] {p.ox(), p.oz(), p.ox() + p.worldSizeX() - 1, p.oz() + p.worldSizeZ() - 1};
    }

    /**
     * Beste Stelle um (cx, cz) oder null.
     * @param main      Bauplan des Ortes
     * @param annex     Bauplan des angebauten Friedhofs (nur Kirche) oder null
     */
    Result find(int cx, int cz, Layout main, Layout annex, Settings s) {
        int floorOff = main.intIn("terrain", "floor_y", 1) - 1;
        if (!this.nether) return finish(scan(cx, cz, main, annex, floorOff, s, null));
        // 0.30 (NE1): Im Nether liegen mehrere Boeden uebereinander (Hoehlen). Jede Ebene mit genug Platz darueber
        // wird fuer sich durchsucht, gewertet wird wie in der Oberwelt.
        int head = headroom(main);
        // 0.31: hohe Vorlage: Ebenen schon ab 12 Bloecken Luft, die Saeulen pruefen dann einzeln
        int levelHead = this.tall == null ? head : Math.min(head, 12);
        Result best = null;
        List<Integer> levels = netherLevels(cx, cz, s.radius() / 2, levelHead);
        if (this.tall != null) return finish(findVisible(cx, cz, main, annex, floorOff, s, levels));   // 0.32.2
        for (int level : levels) {
            this.levels++;
            this.netherLevel = level;
            this.netherStart = level + head;
            this.cache.clear();
            best = scan(cx, cz, main, annex, floorOff, s, best);
        }
        return finish(best);
    }

    /**
     * 0.32.2 (hohe Vorlage im Nether): alle passenden Stellen sammeln, nach Wertung sortieren und die beste nehmen,
     * von der aus man eine offene Nether-Hoehle erreicht ({@link #opening}). Erst ohne Aushoehlen, dann mit.
     * So steht keine Kirche mehr ganz eingeschlossen im Fels.
     */
    private Result findVisible(int cx, int cz, Layout main, Layout annex, int floorOff, Settings s, List<Integer> levels) {
        for (int pass = 0; pass < 2; pass++) {
            this.carve = pass == 1;
            // 0.32: enge Hoehlen: beim Aushoehlen reicht ein Boden mit 4 Bloecken Luft darueber
            List<Integer> lv = pass == 0 ? levels : netherLevels(cx, cz, s.radius() / 2, 4);
            List<Result> pool = new ArrayList<>();
            for (int level : lv) {
                this.levels++;
                this.netherLevel = level;
                this.netherStart = level + MIN_NEED;
                this.cache.clear();
                scanAll(cx, cz, main, annex, floorOff, s, pool);
            }
            pool.sort(java.util.Comparator.comparingDouble(Result::score));
            int checked = 0;
            for (Result r : pool) {
                int[] o = opening(r);
                if (o != null) {
                    this.opening = o;
                    return r;
                }
                this.closed++;
                if (++checked >= 400) break;                              // Rechenzeit begrenzen
            }
        }
        this.carve = false;
        return null;
    }

    /** 0.32.2: alle passenden Stellen eines Durchgangs. */
    private void scanAll(int cx, int cz, Layout main, Layout annex, int floorOff, Settings s, List<Result> out) {
        for (int dx = -s.radius(); dx <= s.radius(); dx += s.step()) {
            for (int dz = -s.radius(); dz <= s.radius(); dz += s.step()) {
                if (dx * dx + dz * dz > s.radius() * s.radius()) continue;
                for (int rot = 0; rot < 4; rot++) {
                    Result r = evaluate(cx + dx, cz + dz, rot, main, annex, floorOff, s, Math.hypot(dx, dz));
                    if (r != null) out.add(r);
                }
            }
        }
    }

    /** 0.32.2: so weit darf die offene Hoehle hoechstens vom Rand der Kirche weg sein (Bloecke). */
    static final int MAX_OPEN = 24;
    /** 0.32.2: Zugang der gewaehlten Stelle: {Richtung x*1000, Richtung z*1000, Abstand} oder null. */
    private int[] opening;
    /** 0.32.2: so viele gute Stellen lagen ganz im Fels. */
    private int closed;

    int[] opening() {
        return this.opening;
    }

    /**
     * 0.32.2: Sichtbarkeit. Vom Rand der Kirche aus in 8 Richtungen auf Bodenhoehe nach aussen: Wo liegt die naechste
     * offene Stelle, an der 3, 7 und 12 Bloecke ueber dem Boden Luft ist (drei Schritte am Stueck, also eine echte
     * Hoehle, kein Spalt)? Rueckgabe {dx*1000, dz*1000, Abstand} der naechsten, null, wenn keine innerhalb
     * {@link #MAX_OPEN} liegt.
     */
    private int[] opening(Result r) {
        int[] rect = rect(r.main());
        int floor = r.floor();
        double mx = (rect[0] + rect[2]) / 2.0, mz = (rect[1] + rect[3]) / 2.0;
        double hx = (rect[2] - rect[0]) / 2.0 + 1, hz = (rect[3] - rect[1]) / 2.0 + 1;
        int[] best = null;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4, dx = Math.cos(a), dz = Math.sin(a);
            double t0 = Math.min(Math.abs(dx) < 1e-6 ? Double.MAX_VALUE : hx / Math.abs(dx),
                    Math.abs(dz) < 1e-6 ? Double.MAX_VALUE : hz / Math.abs(dz));
            int run = 0;
            for (int step = 1; step <= MAX_OPEN; step++) {
                if (best != null && step >= best[2]) break;
                int x = (int) Math.round(mx + dx * (t0 + step)), z = (int) Math.round(mz + dz * (t0 + step));
                if (!this.world.isChunkLoaded(x >> 4, z >> 4)) break;
                if (open(x, floor + 3, z) && open(x, floor + 7, z) && open(x, floor + 12, z)) {
                    if (++run >= 3) {
                        best = new int[] {(int) Math.round(dx * 1000), (int) Math.round(dz * 1000), step};
                        break;
                    }
                } else {
                    run = 0;
                }
            }
        }
        return best;
    }

    private boolean open(int x, int y, int z) {
        Block b = this.world.getBlockAt(x, y, z);
        org.bukkit.Material m = b.getType();
        return m.isAir() || m == org.bukkit.Material.FIRE || m == org.bukkit.Material.SOUL_FIRE || Ground.isPlant(b) && !b.isLiquid();
    }

    /** 0.30: Luft, die ueber dem Boden frei sein muss (Hoehe der Vorlage ueber dem Bodenblock, mindestens 5). */
    static int headroom(Layout main) {
        int floorOff = main.intIn("terrain", "floor_y", 1) - 1;
        return Math.max(5, main.sizeY - floorOff);
    }

    private Result finish(Result best) {
        return best == null ? null : new Result(best.main(), best.annex(), best.floor(), best.score(), best.range(), this.tested);
    }

    /**
     * 0.30: Bodenebenen im Nether um (cx, cz): Bodenbloecke ueber dem Lavameer mit mindestens {@code head} Bloecken
     * Luft darueber, an der Mitte und vier Punkten im Abstand {@code r}. Ebenen naeher als 6 Bloecke zaehlen als eine.
     */
    private List<Integer> netherLevels(int cx, int cz, int r, int head) {
        java.util.TreeSet<Integer> found = new java.util.TreeSet<>();
        int top = Math.min(this.world.getMaxHeight(), this.world.getLogicalHeight()) - head - 2;
        for (int[] o : new int[][] {{0, 0}, {r, 0}, {-r, 0}, {0, r}, {0, -r}}) {
            int x = cx + o[0], z = cz + o[1];
            if (!this.world.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int y = this.seaLevel + 1; y <= top; y++) {
                if (!Ground.isSoil(this.world.getBlockAt(x, y, z).getType())) continue;
                boolean free = true;
                for (int k = 1; k <= head && free; k++) {
                    Block b = this.world.getBlockAt(x, y + k, z);
                    free = b.getType().isAir() || Ground.isPlant(b) && !b.isLiquid();
                }
                if (!free) continue;
                Integer near = found.floor(y + 5);
                if (near == null || y - near > 5) found.add(y);
            }
        }
        return new ArrayList<>(found);
    }

    private Result scan(int cx, int cz, Layout main, Layout annex, int floorOff, Settings s, Result best) {
        for (int dx = -s.radius(); dx <= s.radius(); dx += s.step()) {
            for (int dz = -s.radius(); dz <= s.radius(); dz += s.step()) {
                if (dx * dx + dz * dz > s.radius() * s.radius()) continue;
                for (int rot = 0; rot < 4; rot++) {
                    Result r = evaluate(cx + dx, cz + dz, rot, main, annex, floorOff, s, Math.hypot(dx, dz));
                    if (r != null && (best == null || r.score() < best.score())) best = r;
                }
            }
        }
        return best;
    }

    private Result evaluate(int cx, int cz, int rot, Layout main, Layout annexLayout, int floorOff, Settings s, double dist) {
        this.tested++;
        Placement probe = new Placement(0, 0, 0, rot, main.sizeX, main.sizeZ);
        int ox = cx - probe.worldSizeX() / 2, oz = cz - probe.worldSizeZ() / 2;
        Placement pm = new Placement(ox, 0, oz, rot, main.sizeX, main.sizeZ);
        Placement pa = annexLayout == null ? null : annexPlacement(pm, main, annexLayout, 0);
        List<int[]> rects = new ArrayList<>();
        rects.add(rect(pm));
        if (pa != null) rects.add(rect(pa));
        for (int[] r : rects) {
            for (int[] o : this.others) {
                if (r[0] - 8 <= o[2] && r[2] + 8 >= o[0] && r[1] - 8 <= o[3] && r[3] + 8 >= o[1]) { this.nearSite++; return null; }   // zu nah an einem Ort
            }
        }
        int builtHere = 0;
        boolean coast = s.coast();
        List<Integer> inner = new ArrayList<>();
        List<Integer> dry = new ArrayList<>();                         // 0.24: nur trockenes Land bestimmt die Hoehe
        int wet = 0;
        List<Integer> ring = new ArrayList<>();
        for (int[] r : rects) {
            for (int x = r[0]; x <= r[2]; x += 3) {
                for (int z = r[1]; z <= r[3]; z += 3) {
                    boolean perCol = this.nether && this.tall != null;
                    Ground.Column c = perCol ? column(x, z, this.netherLevel + (this.carve ? MIN_NEED : need(pm, x, z))) : column(x, z);
                    if (c == null || (c.water() && !coast)) { this.water++; return null; }
                    // 0.32: beim Aushoehlen ist Fels ueber der Ebene ein Huegel (wird abgetragen), keine Decke
                    if (c.roof() && !this.carve) { this.roof++; return null; }   // 0.30: Nether-Decke im Weg
                    // 0.31: "Boden" weit ueber der Ebene ist eine Decke oder ein Ueberhang ueber dem Ort
                    if (perCol && !this.carve && c.top() > this.netherLevel + s.maxRange()) { this.roof++; return null; }
                    if (c.built()) {                                   // einzelne Bloecke (Fund, Spur) duerfen sein
                        this.builtSeen.merge(c.surface(), 1, Integer::sum);
                        if (++builtHere > 2) { this.built++; return null; }
                        continue;
                    }
                    inner.add(c.top());
                    if (c.water()) wet++;
                    else dry.add(c.top());
                }
            }
            int g = s.ring();
            for (int x = r[0] - g; x <= r[2] + g; x += 3) {
                for (int z : new int[] {r[1] - g, r[3] + g}) {
                    Ground.Column c = column(x, z);
                    if (c == null || (c.water() && !coast)) { this.water++; return null; }
                    if (!c.roof() || this.carve) ring.add(c.top());          // 0.30: Fels am Rand wird nicht abgetragen
                }
            }
            for (int z = r[1] - g; z <= r[3] + g; z += 3) {
                for (int x : new int[] {r[0] - g, r[2] + g}) {
                    Ground.Column c = column(x, z);
                    if (c == null || (c.water() && !coast)) { this.water++; return null; }
                    if (!c.roof() || this.carve) ring.add(c.top());          // 0.30: Fels am Rand wird nicht abgetragen
                }
            }
        }
        if (inner.isEmpty() || dry.isEmpty()) { this.water++; return null; }
        if (wet > s.maxWaterShare() * inner.size()) { this.water++; return null; }   // 0.24: zu viel im Wasser
        int[] sorted = dry.stream().mapToInt(Integer::intValue).sorted().toArray();
        double range = pct(sorted, 0.95) - pct(sorted, 0.05);
        this.minRange = Math.min(this.minRange, range);
        if (range > s.maxRange()) { this.steep++; return null; }
        int floor = (int) Math.round(pct(sorted, s.percentile())) + s.raise();
        if (coast) floor = Math.max(floor, this.seaLevel + 2);        // 0.24: an der Kueste trocken ueber dem Meer
        else if (floor <= this.seaLevel) { this.low++; return null; } // Ufer oder Senke am Meer
        // 0.32.1: im Nether nie bis ans Grundgestein: Ort samt Gewoelbe muss unter der Decke bleiben, Keller ueber dem Boden
        if (this.nether) {
            int height = this.tall != null ? this.tall.maxTop() - this.tall.floorBlockY + 4 : headroom(main) + 1;
            int roofLimit = this.world.getLogicalHeight() - Ground.BEDROCK_GUARD;
            int bottom = floor - floorOff;
            if (floor + height >= roofLimit || bottom <= this.world.getMinHeight() + Ground.BEDROCK_GUARD) { this.bedrock++; return null; }
        }
        int lowest = inner.stream().mapToInt(Integer::intValue).min().orElse(floor);
        if (floor - lowest > s.maxFillDepth()) { this.deep++; return null; }
        double sum = 0, wsum = 0;
        for (int h : inner) { sum += Math.abs(h - floor); wsum += 1; }
        for (int h : ring) { sum += 0.5 * Math.abs(h - floor); wsum += 0.5; }
        double score = sum / wsum + 0.3 * range + 0.02 * dist;
        int oy = floor - floorOff;
        Placement fm = new Placement(ox, oy, oz, rot, main.sizeX, main.sizeZ);
        Placement fa = annexLayout == null ? null : annexPlacement(fm, main, annexLayout, floor);
        return new Result(fm, fa, floor, score, range, 0);
    }

    /**
     * Friedhof an der Westseite der Kirche (Bauplan), 1 Block Abstand, mittig, gleich gedreht, auf derselben Bodenhoehe.
     * Gleiche Rechnung wie {@link SiteManager#attachGraveyard}.
     */
    static Placement annexPlacement(Placement church, Layout cl, Layout gl, int floor) {
        int ax = -gl.sizeX - SiteManager.ANNEX_GAP, az = (cl.sizeZ - gl.sizeZ) / 2;
        int[] a = cornerOf(church, ax, az), b = cornerOf(church, ax + gl.sizeX - 1, az + gl.sizeZ - 1);
        int gFloor = gl.intIn("terrain", "floor_y", 2) - 1;
        return new Placement(Math.min(a[0], b[0]), floor - gFloor, Math.min(a[1], b[1]), church.rot(), gl.sizeX, gl.sizeZ);
    }

    /** Bauplan-x/z einer Platzierung in Weltkoordinaten (ohne Welt, nur Rechnung). */
    private static int[] cornerOf(Placement p, int x, int z) {
        int[] t = switch (Math.floorMod(p.rot(), 4)) {
            case 1 -> new int[] {-z, x};
            case 2 -> new int[] {-x, -z};
            case 3 -> new int[] {z, -x};
            default -> new int[] {x, z};
        };
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (int[] c : new int[][] {{0, 0}, {p.sizeX() - 1, 0}, {0, p.sizeZ() - 1}, {p.sizeX() - 1, p.sizeZ() - 1}}) {
            int[] u = switch (Math.floorMod(p.rot(), 4)) {
                case 1 -> new int[] {-c[1], c[0]};
                case 2 -> new int[] {-c[0], -c[1]};
                case 3 -> new int[] {c[1], -c[0]};
                default -> new int[] {c[0], c[1]};
            };
            minX = Math.min(minX, u[0]);
            minZ = Math.min(minZ, u[1]);
        }
        return new int[] {p.ox() + t[0] - minX, p.oz() + t[1] - minZ};
    }

    private Ground.Column column(int x, int z) {
        return column(x, z, this.netherStart);
    }

    /** 0.31: Nether-Saeule ab {@code start} nach unten (Schluessel mit Starthoehe, sie haengt vom Bauplan ab). */
    private Ground.Column column(int x, int z, int start) {
        if (!this.world.isChunkLoaded(x >> 4, z >> 4)) return null;
        long k = this.nether ? (((long) x & 0x3FFFFFFL) | (((long) z & 0x3FFFFFFL) << 26) | (((long) start & 0xFFFL) << 52))
                : ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        Ground.Column c = this.cache.get(k);
        if (c == null) {
            c = this.nether ? Ground.netherColumn(this.world, x, z, start) : Ground.column(this.world, x, z);
            this.cache.put(k, c);
        }
        return c;
    }

    private static double pct(int[] sorted, double p) {
        if (sorted.length == 1) return sorted[0];
        double idx = p * (sorted.length - 1);
        int lo = (int) Math.floor(idx), hi = (int) Math.ceil(idx);
        return sorted[lo] + (sorted[hi] - sorted[lo]) * (idx - lo);
    }

    /** Fuer Tests: Bodenhoehen eines Rechtecks. */
    int[] heights(int[] r) {
        List<Integer> out = new ArrayList<>();
        for (int x = r[0]; x <= r[2]; x += 3) for (int z = r[1]; z <= r[3]; z += 3) {
            Ground.Column c = column(x, z);
            if (c != null) out.add(c.top());
        }
        int[] a = out.stream().mapToInt(Integer::intValue).toArray();
        Arrays.sort(a);
        return a;
    }

    /** Der Block unter der Mitte (fuer Meldungen). */
    static Block center(World w, Placement p) {
        int[] r = rect(p);
        return w.getBlockAt((r[0] + r[2]) / 2, p.oy(), (r[1] + r[3]) / 2);
    }
}
