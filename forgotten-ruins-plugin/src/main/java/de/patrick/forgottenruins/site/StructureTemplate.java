package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.structure.Palette;
import org.bukkit.structure.Structure;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bauplan einer Struktur aus dem Datapack (.nbt), einmal eingelesen. Das Plugin setzt die Bloecke selbst (Roadmap S1/S4)
 * statt sie dem Weltgenerator zu ueberlassen: so entscheidet es pro Block, ob die Vorlage oder das Gelaende gewinnt.
 * <p>
 * Die Vorlagen fuellen ihren ganzen Quader, auch mit Luft. Unter der Bodenhoehe ist die Kirche ein massiver Block mit
 * den Kellern darin; darueber steht ueberall Luft, wo kein Mauerwerk ist.
 */
public final class StructureTemplate {

    /** Ein Block der Vorlage: Position im Bauplan und Zustand (ungedreht). Luft hat {@code data == null}. */
    public record Cell(int x, int y, int z, BlockData data) {}

    public final String name;
    public final int sizeX, sizeY, sizeZ;
    public final Cell[] cells;
    /** Bauplan-Hoehe des Bodenblocks (Laufhoehe - 1). */
    public final int floorBlockY;
    /**
     * Kern (Bauplan x0, z0, x1, z1) oder null: dort duerfen keine Baeume stehen bleiben (bei der Kirche das Gebaeude
     * ueber den Kellern, damit kein Stamm im Schiff oder vor der Treppe steht).
     */
    public final int[] core;
    private final Rule[] decay;
    /**
     * 0.24: tiefste Zelle (auch Luft) je Saeule des Bauplans, Index x * sizeZ + z. Darunter setzt die Vorlage nichts
     * (Strukturleere), dort fuellt der Unterbau auf, wenn der Ort hoeher liegt als das Gelaende.
     */
    private final int[] bottom;
    /**
     * 0.24.1: hoechste leere Zelle (Strukturleere) unter dem Bodenblock je Saeule, -1 = keine. Bis hierher fuellt der
     * Unterbau; Luecken zwischen den Kellerebenen eingeschlossen.
     */
    private final int[] voidTop;
    /** 0.31: hoechster fester Block je Saeule des Bauplans (Index x * sizeZ + z), -1 = nur Luft. */
    private final int[] top;

    /**
     * 0.32: eingestuerzter Turm (nur bei {@link #collapsed}): Bloecke, die ueber der Bruchkante lagen, Bruchkante
     * (Bauplan y), Turmflaeche (x0, z0, x1, z1) und Fallrichtung (dx, dz). Sonst leer bzw. null.
     */
    public final List<Cell> fallen;
    public final int cutY;
    public final int[] tower;
    public final int[] fallDir;

    /**
     * 0.33: ein eingestuerzter Turm. Flaeche (Bauplan x0, z0, x1, z1), Fallrichtung (dx, dz), Bruchkante (Bauplan y) und
     * die Bloecke, die ueber ihr lagen.
     */
    public record Tower(int[] box, int[] dir, int cutY, List<Cell> fallen) {}

    /** 0.33: alle eingestuerzten Tuerme (Kloster: beide Zwiebeltuerme). Leer, wenn nichts eingestuerzt ist. */
    public final List<Tower> towers;

    /** Verfall wie die processor_list des Datapacks: erste passende Regel gewinnt. */
    private record Rule(Material input, double chance, Material output) {}

    private StructureTemplate(String name, Structure s, int floorBlockY, Rule[] decay, boolean wholeCore) {
        this.name = name;
        this.sizeX = s.getSize().getBlockX();
        this.sizeY = s.getSize().getBlockY();
        this.sizeZ = s.getSize().getBlockZ();
        this.floorBlockY = floorBlockY;
        this.decay = decay;
        Palette p = s.getPalettes().getFirst();
        List<BlockState> blocks = p.getBlocks();
        Cell[] arr = new Cell[blocks.size()];
        this.bottom = new int[this.sizeX * this.sizeZ];
        java.util.Arrays.fill(this.bottom, this.sizeY);
        int cx0 = Integer.MAX_VALUE, cz0 = Integer.MAX_VALUE, cx1 = Integer.MIN_VALUE, cz1 = Integer.MIN_VALUE;
        for (int i = 0; i < arr.length; i++) {
            BlockState b = blocks.get(i);
            BlockData d = b.getBlockData();
            boolean air = d.getMaterial().isAir() || d.getMaterial() == Material.STRUCTURE_VOID;
            arr[i] = new Cell(b.getX(), b.getY(), b.getZ(), air ? null : d);
            int bi = b.getX() * this.sizeZ + b.getZ();
            if (bi >= 0 && bi < this.bottom.length) this.bottom[bi] = Math.min(this.bottom[bi], b.getY());
            if (air && b.getY() < floorBlockY - 1) {               // Luft unter dem Boden = Keller
                cx0 = Math.min(cx0, b.getX());
                cz0 = Math.min(cz0, b.getZ());
                cx1 = Math.max(cx1, b.getX());
                cz1 = Math.max(cz1, b.getZ());
            }
        }
        this.voidTop = new int[this.sizeX * this.sizeZ];
        boolean[] present = new boolean[this.sizeX * this.sizeZ * Math.max(1, floorBlockY)];
        for (Cell c : arr) {
            if (c.y() < 0 || c.y() >= floorBlockY || c.x() < 0 || c.z() < 0 || c.x() >= this.sizeX || c.z() >= this.sizeZ) continue;
            present[(c.x() * this.sizeZ + c.z()) * floorBlockY + c.y()] = true;
        }
        for (int i = 0; i < this.voidTop.length; i++) {
            this.voidTop[i] = -1;
            for (int y = floorBlockY - 1; y >= 0; y--) {
                if (!present[i * floorBlockY + y]) {
                    this.voidTop[i] = y;
                    break;
                }
            }
        }
        if (wholeCore) removeTemplateTree(arr);
        this.top = new int[this.sizeX * this.sizeZ];
        java.util.Arrays.fill(this.top, -1);
        for (Cell c : arr) {
            if (c.data() == null || c.x() < 0 || c.z() < 0 || c.x() >= this.sizeX || c.z() >= this.sizeZ) continue;
            int ti = c.x() * this.sizeZ + c.z();
            this.top[ti] = Math.max(this.top[ti], c.y());
        }
        this.cells = arr;
        this.fallen = List.of();
        this.cutY = -1;
        this.tower = null;
        this.fallDir = null;
        this.towers = List.of();
        // Kirche: der ganze Grundriss ist Kern (kein Baum, dessen Stamm in der Kirche steht, bleibt stehen)
        this.core = wholeCore ? new int[] {0, 0, this.sizeX - 1, this.sizeZ - 1}
                : cx0 == Integer.MAX_VALUE ? null : new int[] {cx0 - 1, cz0 - 1, cx1 + 1, cz1 + 1};
    }

    /**
     * 0.12.0-f: Der Baum, der im Bauplan der Kirche im Schiff waechst (Stamm und sein Laub), entfaellt. In der Kirche
     * soll kein Baum stehen. Bewuchs an den Waenden (Laub ohne Stamm in der Naehe) und Balken bleiben.
     */
    private static void removeTemplateTree(Cell[] arr) {
        List<Cell> trunks = new java.util.ArrayList<>();
        for (Cell c : arr) {
            if (c.data() == null) continue;
            Material m = c.data().getMaterial();
            if (Ground.isLog(m) && !m.name().startsWith("STRIPPED_")) trunks.add(c);
        }
        if (trunks.isEmpty()) return;
        for (int i = 0; i < arr.length; i++) {
            Cell c = arr[i];
            if (c.data() == null) continue;
            Material m = c.data().getMaterial();
            boolean trunk = Ground.isLog(m) && !m.name().startsWith("STRIPPED_");
            boolean crown = false;
            if (!trunk && Ground.isLeaves(m)) {
                for (Cell t : trunks) {
                    if (Math.abs(t.x() - c.x()) <= 4 && Math.abs(t.z() - c.z()) <= 4 && c.y() - t.y() >= -2 && c.y() - t.y() <= 4) {
                        crown = true;
                        break;
                    }
                }
            }
            if (trunk || crown) arr[i] = new Cell(c.x(), c.y(), c.z(), null);
        }
    }

    /** Block, den die Vorlage hier setzt, mit Verfall (null = Luft). */
    public BlockData decayed(BlockData d) {
        if (d == null || this.decay.length == 0) return d;
        Material m = d.getMaterial();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Rule rule : this.decay) {
            if (rule.input != m) continue;
            if (r.nextDouble() < rule.chance) return rule.output.createBlockData();
        }
        return d;
    }

    /** 0.24: tiefste Zelle der Vorlage in dieser Saeule (Bauplan), sizeY = Saeule ganz leer, -1 = ausserhalb. */
    public int bottomAt(int x, int z) {
        if (x < 0 || z < 0 || x >= this.sizeX || z >= this.sizeZ) return -1;
        return this.bottom[x * this.sizeZ + z];
    }

    /** 0.24.1: hoechste leere Zelle unter dem Bodenblock in dieser Saeule (Bauplan), -1 = keine/ausserhalb. */
    public int voidTopAt(int x, int z) {
        if (x < 0 || z < 0 || x >= this.sizeX || z >= this.sizeZ) return -1;
        return this.voidTop[x * this.sizeZ + z];
    }

    public boolean inCore(int x, int z) {
        return this.core != null && x >= this.core[0] && x <= this.core[2] && z >= this.core[1] && z <= this.core[3];
    }

    // =====================================================================
    // Laden (mit Zwischenspeicher)
    // =====================================================================

    private static final Map<String, StructureTemplate> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 0.34: schon geladene Vorlage (ohne Server-Zugriff, fuer Generierungs-Threads), sonst null. */
    static StructureTemplate cached(SiteType type) {
        return cached(type, 0);
    }

    /** 0.35: schon geladene Vorlage einer Variante (Friedhof 0..4), sonst null. */
    static StructureTemplate cached(SiteType type, int variant) {
        return CACHE.get(switch (type) {
            case CHURCH -> "ruined_chapel";
            case SHRINE -> "forgotten_shrine";
            case GRAVEYARD -> "forgotten_graveyard_" + Math.floorMod(variant, SiteType.GRAVEYARD.variants);
            case MONASTERY -> variant == SiteType.FORTRESS_VARIANT ? "forgotten_fortress" : "forgotten_monastery";
        });
    }

    /** Vorlage zu einem Ort. Null, wenn das Datapack fehlt. */
    public static StructureTemplate of(JavaPlugin plugin, SiteType type, int variant, Layout layout) {
        String name = switch (type) {
            case CHURCH -> "ruined_chapel";
            case SHRINE -> "forgotten_shrine";
            case GRAVEYARD -> "forgotten_graveyard_" + Math.floorMod(variant, SiteType.GRAVEYARD.variants);
            case MONASTERY -> variant == SiteType.FORTRESS_VARIANT ? "forgotten_fortress" : "forgotten_monastery";
        };
        StructureTemplate t = CACHE.get(name);
        if (t != null) return t;
        Structure s = plugin.getServer().getStructureManager().loadStructure(new NamespacedKey("forgotten_ruins", name), false);
        if (s == null || s.getPalettes().isEmpty()) return null;
        boolean fortress = type == SiteType.MONASTERY && variant == SiteType.FORTRESS_VARIANT;   // 0.55: Verfall steckt schon in der Vorlage
        t = new StructureTemplate(name, s, layout.intIn("terrain", "floor_y", 1) - 1, fortress ? new Rule[0] : rules(type),
                type == SiteType.CHURCH || type == SiteType.MONASTERY);
        CACHE.put(name, t);
        return t;
    }

    /** Wie die processor_lists im Datapack (ruined_chapel_decay, forgotten_shrine_decay, forgotten_graveyard_decay). */
    private static Rule[] rules(SiteType type) {
        return switch (type) {
            case CHURCH -> new Rule[] {
                    new Rule(Material.STONE_BRICKS, 0.25, Material.MOSSY_STONE_BRICKS),
                    new Rule(Material.STONE_BRICKS, 0.15, Material.CRACKED_STONE_BRICKS),
                    new Rule(Material.DEEPSLATE_BRICKS, 0.20, Material.CRACKED_DEEPSLATE_BRICKS),
                    new Rule(Material.DEEPSLATE_TILES, 0.15, Material.CRACKED_DEEPSLATE_TILES),
                    new Rule(Material.COBBLESTONE, 0.30, Material.MOSSY_COBBLESTONE)};
            case SHRINE -> new Rule[] {
                    new Rule(Material.STONE_BRICKS, 0.30, Material.MOSSY_STONE_BRICKS),
                    new Rule(Material.STONE_BRICKS, 0.20, Material.CRACKED_STONE_BRICKS),
                    new Rule(Material.COBBLESTONE, 0.50, Material.MOSSY_COBBLESTONE)};
            case GRAVEYARD -> new Rule[] {
                    new Rule(Material.STONE_BRICKS, 0.25, Material.MOSSY_STONE_BRICKS),
                    new Rule(Material.STONE_BRICKS, 0.15, Material.CRACKED_STONE_BRICKS),
                    new Rule(Material.COBBLESTONE, 0.40, Material.MOSSY_COBBLESTONE)};
            case MONASTERY -> new Rule[] {
                    new Rule(Material.STONE_BRICKS, 0.20, Material.MOSSY_STONE_BRICKS),
                    new Rule(Material.STONE_BRICKS, 0.12, Material.CRACKED_STONE_BRICKS),
                    new Rule(Material.DEEPSLATE_BRICKS, 0.15, Material.CRACKED_DEEPSLATE_BRICKS),
                    new Rule(Material.DEEPSLATE_TILES, 0.12, Material.CRACKED_DEEPSLATE_TILES),
                    new Rule(Material.COBBLESTONE, 0.30, Material.MOSSY_COBBLESTONE)};
        };
    }

    /**
     * 0.31: hoechster fester Block der Saeule (Bauplan x/z), -1 = nur Luft oder ausserhalb. Im Nether zeigt das, wie
     * viel Luft ueber dem Boden genau hier frei sein muss (Turm hoch, Hof niedrig).
     */
    public int top(int x, int z) {
        if (x < 0 || z < 0 || x >= this.sizeX || z >= this.sizeZ) return -1;
        return this.top[x * this.sizeZ + z];
    }

    /** 0.31: hoechster fester Block der ganzen Vorlage (Bauplan y). */
    public int maxTop() {
        int m = -1;
        for (int t : this.top) m = Math.max(m, t);
        return m;
    }

    // =====================================================================
    // 0.32: eingestuerzter Turm (Nether-Kirche)
    // =====================================================================

    /** Kopie mit anderen Zellen (Turm gekappt). Alles andere wie im Original. */
    private StructureTemplate(StructureTemplate src, Cell[] cells, List<Cell> fallen, int cutY, int[] tower, int[] fallDir) {
        this(src, cells, fallen, cutY, tower, fallDir, tower == null ? List.of() : List.of(new Tower(tower, fallDir, cutY, fallen)));
    }

    private StructureTemplate(StructureTemplate src, Cell[] cells, List<Cell> fallen, int cutY, int[] tower, int[] fallDir,
                              List<Tower> towers) {
        this.name = src.name + "_eingestuerzt";
        this.sizeX = src.sizeX;
        this.sizeY = src.sizeY;
        this.sizeZ = src.sizeZ;
        this.floorBlockY = src.floorBlockY;
        this.core = src.core;
        this.decay = src.decay;
        this.bottom = src.bottom;
        this.voidTop = src.voidTop;
        this.cells = cells;
        this.top = new int[this.sizeX * this.sizeZ];
        java.util.Arrays.fill(this.top, -1);
        for (Cell c : cells) {
            if (c.data() == null || c.x() < 0 || c.z() < 0 || c.x() >= this.sizeX || c.z() >= this.sizeZ) continue;
            int ti = c.x() * this.sizeZ + c.z();
            this.top[ti] = Math.max(this.top[ti], c.y());
        }
        this.fallen = fallen;
        this.cutY = cutY;
        this.tower = tower;
        this.fallDir = fallDir;
        this.towers = towers;
    }

    /**
     * 0.33: Vorlage, wie sie im Nether steht: Kirche mit eingestuerztem Turm ({@link #collapsed}), Kloster mit
     * eingestuerzten Zwiebeltuermen ({@link #towers}). Null, wenn es nichts einzustuerzen gibt.
     */
    public StructureTemplate ruined(SiteType type, long seed) {
        return switch (type) {
            case CHURCH -> collapsed(seed);
            case MONASTERY -> towers(seed);
            default -> null;
        };
    }

    // =====================================================================
    // 0.33: mehrere Tuerme (Nether-Kloster)
    // =====================================================================

    /** So viele Saeulen darf ein Turm hoechstens haben; groessere Flaechen sind Daecher, keine Tuerme. */
    private static final int MAX_TOWER_COLUMNS = 160;

    /**
     * 0.33: Das Kloster mit eingestuerzten Tuermen. Anders als bei der Kirche gibt es mehrere Tuerme, und das Dach der
     * Klosterkirche ist fast so hoch wie sie. Deshalb:
     * <ul>
     *   <li>Bruchkante wie bei der Kirche (87 % der Gebaeudesaeulen), aber so weit angehoben, bis jede zusammenhaengende
     *       Flaeche darueber hoechstens {@link #MAX_TOWER_COLUMNS} Saeulen hat.</li>
     *   <li>Turm = kompakte Flaeche (mind. 9 Saeulen, Seiten hoechstens 1 : 2,5). Langgezogene Flaechen (Dachfirst)
     *       bleiben stehen, ebenso einzelne Spitzen ausserhalb der Tuerme.</li>
     *   <li>Fallrichtung je Turm: die der vier Richtungen, in der am wenigsten Gebaeude im Weg steht (der Schutt
     *       landet auf freiem Boden, nicht im Kirchenschiff); bei Gleichstand vom Bauplan weg.</li>
     * </ul>
     * Gleiches Ergebnis fuer gleichen {@code seed}. Null, wenn es keinen Turm gibt.
     */
    public StructureTemplate towers(long seed) {
        String key = this.name + "#t" + seed;
        StructureTemplate c = COLLAPSED.get(key);
        if (c != null) return c;
        List<Integer> tops = new java.util.ArrayList<>();
        for (int t : this.top) if (t > this.floorBlockY + 3) tops.add(t);
        if (tops.isEmpty()) return null;
        java.util.Collections.sort(tops);
        int cut = tops.get((int) Math.floor(0.87 * (tops.size() - 1)));
        int highest = maxTop();
        List<List<int[]>> groups = groups(cut + 2);
        while (cut < highest && largest(groups) > MAX_TOWER_COLUMNS) {
            cut++;
            groups = groups(cut + 2);
        }
        List<int[]> boxes = new java.util.ArrayList<>();
        for (List<int[]> g : groups) {
            if (g.size() < 9) continue;
            int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            for (int[] p : g) {
                x0 = Math.min(x0, p[0]); z0 = Math.min(z0, p[1]); x1 = Math.max(x1, p[0]); z1 = Math.max(z1, p[1]);
            }
            int w = x1 - x0 + 1, d = z1 - z0 + 1;
            if (Math.max(w, d) > 2.5 * Math.min(w, d)) continue;              // Dachfirst, kein Turm
            boxes.add(new int[] {x0, z0, x1, z1});
        }
        if (boxes.isEmpty()) return null;
        java.util.Random r = new java.util.Random(seed);
        int[] jag = new int[this.sizeX * this.sizeZ];
        for (int i = 0; i < jag.length; i++) jag[i] = r.nextInt(5);
        Cell[] out = new Cell[this.cells.length];
        List<List<Cell>> fallen = new java.util.ArrayList<>();
        for (int k = 0; k < boxes.size(); k++) fallen.add(new java.util.ArrayList<>());
        List<Cell> all = new java.util.ArrayList<>();
        for (int i = 0; i < this.cells.length; i++) {
            Cell cell = this.cells[i];
            int k = boxOf(boxes, cell.x(), cell.z());
            if (k < 0 || cell.data() == null) {
                out[i] = cell;
                continue;
            }
            int edge = cut - jag[cell.x() * this.sizeZ + cell.z()];
            boolean gone = cell.y() > edge || cell.y() > edge - 3 && r.nextInt(100) < 25;
            if (gone) {
                fallen.get(k).add(cell);
                all.add(cell);
                out[i] = new Cell(cell.x(), cell.y(), cell.z(), null);
            } else {
                out[i] = cell;
            }
        }
        List<Tower> towers = new java.util.ArrayList<>();
        for (int k = 0; k < boxes.size(); k++) {
            if (fallen.get(k).isEmpty()) continue;
            int[] b = boxes.get(k);
            int maxY = cut;
            for (Cell f : fallen.get(k)) maxY = Math.max(maxY, f.y());
            towers.add(new Tower(b, fallDirection(b, Math.max(8, maxY - cut) + 2), cut, List.copyOf(fallen.get(k))));
        }
        if (towers.isEmpty()) return null;
        c = new StructureTemplate(this, out, List.copyOf(all), cut, null, null, List.copyOf(towers));
        if (COLLAPSED.size() > 6) COLLAPSED.clear();
        COLLAPSED.put(key, c);
        return c;
    }

    private static int boxOf(List<int[]> boxes, int x, int z) {
        for (int k = 0; k < boxes.size(); k++) {
            int[] b = boxes.get(k);
            if (x >= b[0] && x <= b[2] && z >= b[1] && z <= b[3]) return k;
        }
        return -1;
    }

    private static int largest(List<List<int[]>> groups) {
        int m = 0;
        for (List<int[]> g : groups) m = Math.max(m, g.size());
        return m;
    }

    /** Zusammenhaengende Flaechen (4er-Nachbarschaft) aller Saeulen, die hoeher als {@code above} reichen. */
    private List<List<int[]>> groups(int above) {
        boolean[] hi = new boolean[this.sizeX * this.sizeZ];
        for (int i = 0; i < hi.length; i++) hi[i] = this.top[i] > above;
        boolean[] seen = new boolean[hi.length];
        List<List<int[]>> out = new java.util.ArrayList<>();
        java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
        for (int x = 0; x < this.sizeX; x++) {
            for (int z = 0; z < this.sizeZ; z++) {
                int i = x * this.sizeZ + z;
                if (!hi[i] || seen[i]) continue;
                List<int[]> g = new java.util.ArrayList<>();
                seen[i] = true;
                stack.push(new int[] {x, z});
                while (!stack.isEmpty()) {
                    int[] p = stack.pop();
                    g.add(p);
                    for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int nx = p[0] + d[0], nz = p[1] + d[1];
                        if (nx < 0 || nz < 0 || nx >= this.sizeX || nz >= this.sizeZ) continue;
                        int ni = nx * this.sizeZ + nz;
                        if (!hi[ni] || seen[ni]) continue;
                        seen[ni] = true;
                        stack.push(new int[] {nx, nz});
                    }
                }
                out.add(g);
            }
        }
        return out;
    }

    /**
     * 0.33: Fallrichtung eines Turms: In jeder der vier Richtungen wird der Streifen gezaehlt, auf den der Schutt
     * fallen wuerde ({@code len} lang, so breit wie der Turm), und wie viele seiner Saeulen Gebaeude sind (hoeher als
     * der Boden). Gewinnt die Richtung mit den wenigsten; bei Gleichstand die, die weiter vom Bauplan weg zeigt.
     */
    private int[] fallDirection(int[] b, int len) {
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        double cx = (b[0] + b[2]) / 2.0 - (this.sizeX - 1) / 2.0, cz = (b[1] + b[3]) / 2.0 - (this.sizeZ - 1) / 2.0;
        int[] best = dirs[0];
        double bestScore = Double.MAX_VALUE;
        for (int[] d : dirs) {
            boolean alongX = d[0] != 0;
            int start = alongX ? (d[0] > 0 ? b[2] + 1 : b[0] - 1) : (d[1] > 0 ? b[3] + 1 : b[1] - 1);
            int a0 = alongX ? b[1] : b[0], a1 = alongX ? b[3] : b[2];
            int blocked = 0;
            for (int k = 0; k < len; k++) {
                for (int s = a0 - 1; s <= a1 + 1; s++) {
                    int lx = alongX ? start + (d[0] > 0 ? k : -k) : s, lz = alongX ? s : start + (d[1] > 0 ? k : -k);
                    if (top(lx, lz) > this.floorBlockY + 1) blocked++;   // ausserhalb des Bauplans: top = -1, frei
                }
            }
            double away = d[0] * cx + d[1] * cz;                              // groesser = weiter nach aussen
            double score = blocked - 0.001 * away;
            if (score < bestScore) {
                bestScore = score;
                best = d;
            }
        }
        return best.clone();
    }

    // =====================================================================
    // 0.33: sichtbare Zellen (Kellerwaende) unter dem Boden
    // =====================================================================

    /** 0.33: Luftzellen der Vorlage (Index (x * sizeY + y) * sizeZ + z), einmal berechnet. */
    private boolean[] airGrid;

    /**
     * 0.33: Grenzt diese Zelle an Luft der Vorlage (Keller, Gang, Raum)? Dann ist sie eine sichtbare Wand und kein
     * Erdmantel. Nachbarn ausserhalb des Bauplans zaehlen nicht.
     */
    public boolean exposed(int x, int y, int z) {
        boolean[] g = this.airGrid;
        if (g == null) {
            g = new boolean[this.sizeX * this.sizeY * this.sizeZ];
            for (Cell c : this.cells) {
                if (c.data() != null) continue;
                if (c.x() < 0 || c.y() < 0 || c.z() < 0 || c.x() >= this.sizeX || c.y() >= this.sizeY || c.z() >= this.sizeZ) continue;
                g[(c.x() * this.sizeY + c.y()) * this.sizeZ + c.z()] = true;
            }
            this.airGrid = g;
        }
        for (int[] d : NEIGHBOURS) {
            int nx = x + d[0], ny = y + d[1], nz = z + d[2];
            if (nx < 0 || ny < 0 || nz < 0 || nx >= this.sizeX || ny >= this.sizeY || nz >= this.sizeZ) continue;
            if (g[(nx * this.sizeY + ny) * this.sizeZ + nz]) return true;
        }
        return false;
    }

    private static final int[][] NEIGHBOURS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** 0.34: auch von Generierungs-Threads (Bau je Chunk). */
    private static final Map<String, StructureTemplate> COLLAPSED = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 0.32: Die Kirche mit eingestuerztem Turm. Alles, was hoeher als das Schiff ist (Turmspitze, Glockenstube), liegt
     * spaeter als Schutt neben der Kirche ({@link RubblePlacer}). Die Bruchkante ist gezackt (je Saeule 0–4 tiefer),
     * knapp darunter fehlen einzelne Steine. Gleiches Ergebnis fuer gleichen {@code seed}. Null, wenn es keinen Turm
     * gibt (kein Teil deutlich hoeher als der Rest).
     */
    public StructureTemplate collapsed(long seed) {
        String key = this.name + "#" + seed;
        StructureTemplate c = COLLAPSED.get(key);
        if (c != null) return c;
        // Hoehe des Schiffs: 87 % der Saeulen des Gebaeudes (hoeher als der Hof) sind hoechstens so hoch
        List<Integer> tops = new java.util.ArrayList<>();
        for (int t : this.top) if (t > this.floorBlockY + 3) tops.add(t);
        if (tops.isEmpty()) return null;
        java.util.Collections.sort(tops);
        int cut = tops.get((int) Math.floor(0.87 * (tops.size() - 1)));
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, n = 0;
        double sx = 0, sz = 0;
        for (int x = 0; x < this.sizeX; x++) {
            for (int z = 0; z < this.sizeZ; z++) {
                if (top(x, z) <= cut + 2) continue;                           // einzelne Zierspitzen zaehlen nicht
                x0 = Math.min(x0, x); z0 = Math.min(z0, z); x1 = Math.max(x1, x); z1 = Math.max(z1, z);
                sx += x; sz += z; n++;
            }
        }
        if (n < 9) return null;
        // Fallrichtung: von der Mitte des Bauplans zum Turm, auf eine Achse gerundet (er kippt nach aussen)
        double dx = sx / n - (this.sizeX - 1) / 2.0, dz = sz / n - (this.sizeZ - 1) / 2.0;
        int[] dir = Math.abs(dx) >= Math.abs(dz) ? new int[] {dx >= 0 ? 1 : -1, 0} : new int[] {0, dz >= 0 ? 1 : -1};
        int[] tower = {x0, z0, x1, z1};
        java.util.Random r = new java.util.Random(seed);
        int[] jag = new int[this.sizeX * this.sizeZ];
        for (int i = 0; i < jag.length; i++) jag[i] = r.nextInt(5);
        Cell[] out = new Cell[this.cells.length];
        List<Cell> fallen = new java.util.ArrayList<>();
        for (int i = 0; i < this.cells.length; i++) {
            Cell cell = this.cells[i];
            boolean inTower = cell.x() >= x0 && cell.x() <= x1 && cell.z() >= z0 && cell.z() <= z1;
            int edge = cut - (inTower ? jag[cell.x() * this.sizeZ + cell.z()] : 0);
            boolean gone = cell.y() > edge || inTower && cell.y() > edge - 3 && r.nextInt(100) < 25;
            if (cell.data() != null && gone) {
                fallen.add(cell);
                out[i] = new Cell(cell.x(), cell.y(), cell.z(), null);
            } else {
                out[i] = cell;
            }
        }
        c = new StructureTemplate(this, out, List.copyOf(fallen), cut, tower, dir);
        if (COLLAPSED.size() > 6) COLLAPSED.clear();                       // je Ort eine eigene Bruchkante: klein halten
        COLLAPSED.put(key, c);
        return c;
    }
}
