package de.patrick.forgottenruins.site;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 0.34: Vorlage nach Saeulen sortiert, fuer den Bau je Chunk. Ein Chunk braucht nur die Zellen seiner 16 x 16 Saeulen;
 * ohne Index muesste jeder Chunk alle Zellen der Vorlage durchgehen (beim Kloster fast eine Million).
 * <p>
 * Ausserdem je Saeule:
 * <ul>
 *   <li><b>weich</b>: Erdmantel der Vorlage unter dem Boden (Stein, Erde, Tuff, die nicht an einen Raum grenzen). Der ist
 *       kein Mauerwerk, sondern Fuellung: Er wird nur gesetzt, wo der Felssockel des Ortes hinreicht. So entsteht kein
 *       Quader mehr unter dem Ort (Fehler aus 0.33.1).</li>
 *   <li>{@link #coreBottom}: tiefste Zelle der Saeule, die nicht weich ist (Keller, Gruft, Mauern).</li>
 *   <li>{@link #clearance}: so hoch steht die Vorlage ueber dem Boden (fuer die Hoehe des Gewoelbes).</li>
 * </ul>
 * Unveraenderlich nach dem Bau, also threadsicher.
 */
final class TemplateIndex {

    final StructureTemplate t;
    /** Zellen sortiert nach Saeule (x * sizeZ + z), darin nach y. */
    private final int[] order;
    /** Beginn je Saeule in {@link #order}, Laenge sizeX * sizeZ + 1. */
    private final int[] colStart;
    /** Zelle je Position ((x * sizeY + y) * sizeZ + z) + 1, 0 = keine. */
    private final int[] grid;
    /** Weiche Zelle (Erdmantel)? Je Zellindex. */
    private final boolean[] soft;
    /** Je Saeule: tiefste nicht weiche Zelle unter dem Boden (Bauplan y), floorBlockY wenn keine. */
    private final int[] coreBottom;
    /** Je Saeule: hoechster fester Block ueber dem Boden minus Boden (0 = nur Hof). */
    private final int[] clearance;
    /** Je Saeule: tiefste Kellerzelle im Umkreis von {@link #SHELL} Saeulen (Fels rund um die Keller, auch seitlich). */
    private final int[] shellBottom;
    /** So viele Saeulen reicht der Fels seitlich um die Keller. */
    static final int SHELL = 3;
    /** Herz und Sockel-Markierungen: nie weich. */
    private static final java.util.Set<Material> KEEP = SiteConfig.keepBlocks();

    private TemplateIndex(StructureTemplate t, boolean keepWalls) {
        this.t = t;
        int cols = t.sizeX * t.sizeZ;
        int[] count = new int[cols + 1];
        this.grid = new int[t.sizeX * t.sizeY * t.sizeZ];
        for (int i = 0; i < t.cells.length; i++) {
            StructureTemplate.Cell c = t.cells[i];
            if (!in(t, c.x(), c.y(), c.z())) continue;
            count[c.x() * t.sizeZ + c.z() + 1]++;
            this.grid[(c.x() * t.sizeY + c.y()) * t.sizeZ + c.z()] = i + 1;
        }
        for (int i = 1; i <= cols; i++) count[i] += count[i - 1];
        this.colStart = count.clone();
        int[] fill = count.clone();
        this.order = new int[count[cols]];
        for (int i = 0; i < t.cells.length; i++) {
            StructureTemplate.Cell c = t.cells[i];
            if (!in(t, c.x(), c.y(), c.z())) continue;
            this.order[fill[c.x() * t.sizeZ + c.z()]++] = i;
        }
        for (int col = 0; col < cols; col++) {                      // je Saeule nach y (Einfuegesortierung, kurz)
            int a = this.colStart[col], b = this.colStart[col + 1];
            for (int i = a + 1; i < b; i++) {
                int v = this.order[i], j = i - 1;
                while (j >= a && t.cells[this.order[j]].y() > t.cells[v].y()) {
                    this.order[j + 1] = this.order[j];
                    j--;
                }
                this.order[j + 1] = v;
            }
        }
        this.soft = new boolean[t.cells.length];
        this.coreBottom = new int[cols];
        Arrays.fill(this.coreBottom, t.floorBlockY);
        this.clearance = new int[cols];
        for (int i = 0; i < t.cells.length; i++) {
            StructureTemplate.Cell c = t.cells[i];
            if (!in(t, c.x(), c.y(), c.z())) continue;
            int col = c.x() * t.sizeZ + c.z();
            if (c.y() < t.floorBlockY) {
                // Weich ist alles unter dem Boden, was man von keinem Keller aus sieht (Erdmantel und Aussenhaut des
                // Quaders, egal aus welchem Stein). Sichtbare Kellerwaende und die Markierungen bleiben Mauerwerk.
                boolean s = c.data() != null && !t.exposed(c.x(), c.y(), c.z()) && !KEEP.contains(c.data().getMaterial());
                this.soft[i] = s;
                if (!s) this.coreBottom[col] = Math.min(this.coreBottom[col], c.y());
            } else if (c.data() != null && c.y() > t.floorBlockY) {
                Material m = c.data().getMaterial();
                if (m.isSolid() || m.isOccluding()) this.clearance[col] = Math.max(this.clearance[col], c.y() - t.floorBlockY);
            }
        }
        this.shellBottom = dilate(this.coreBottom, t.sizeX, t.sizeZ, SHELL);
    }

    private static int[] dilate(int[] v, int sx, int sz, int rad) {
        int[] tmp = new int[v.length], out = new int[v.length];
        for (int x = 0; x < sx; x++) {                              // erst entlang z, dann entlang x (Minimum)
            for (int z = 0; z < sz; z++) {
                int m = Integer.MAX_VALUE;
                for (int k = Math.max(0, z - rad); k <= Math.min(sz - 1, z + rad); k++) m = Math.min(m, v[x * sz + k]);
                tmp[x * sz + z] = m;
            }
        }
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                int m = Integer.MAX_VALUE;
                for (int k = Math.max(0, x - rad); k <= Math.min(sx - 1, x + rad); k++) m = Math.min(m, tmp[k * sz + z]);
                out[x * sz + z] = m;
            }
        }
        return out;
    }

    private static boolean in(StructureTemplate t, int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < t.sizeX && y < t.sizeY && z < t.sizeZ;
    }

    boolean inside(int lx, int lz) {
        return lx >= 0 && lz >= 0 && lx < this.t.sizeX && lz < this.t.sizeZ;
    }

    /** Zellindizes der Saeule (aufsteigend nach y): von {@link #from} bis ausschliesslich {@link #to}. */
    int from(int lx, int lz) {
        return this.colStart[lx * this.t.sizeZ + lz];
    }

    int to(int lx, int lz) {
        return this.colStart[lx * this.t.sizeZ + lz + 1];
    }

    StructureTemplate.Cell cell(int orderIndex) {
        return this.t.cells[this.order[orderIndex]];
    }

    boolean soft(int orderIndex) {
        return this.soft[this.order[orderIndex]];
    }

    /** Zelle an dieser Bauplan-Stelle, sonst null (Strukturleere). */
    StructureTemplate.Cell at(int lx, int ly, int lz) {
        if (!in(this.t, lx, ly, lz)) return null;
        int i = this.grid[(lx * this.t.sizeY + ly) * this.t.sizeZ + lz];
        return i == 0 ? null : this.t.cells[i - 1];
    }

    /** Erdmantel an dieser Bauplan-Stelle? */
    boolean softAt(int lx, int ly, int lz) {
        if (!in(this.t, lx, ly, lz)) return false;
        int i = this.grid[(lx * this.t.sizeY + ly) * this.t.sizeZ + lz];
        return i != 0 && this.soft[i - 1];
    }

    /** Tiefste Kellerzelle im Umkreis (Bauplan y), floorBlockY wenn keine. */
    int shellBottom(int lx, int lz) {
        return inside(lx, lz) ? this.shellBottom[lx * this.t.sizeZ + lz] : this.t.floorBlockY;
    }

    int coreBottom(int lx, int lz) {
        return inside(lx, lz) ? this.coreBottom[lx * this.t.sizeZ + lz] : this.t.floorBlockY;
    }

    int clearance(int lx, int lz) {
        if (!inside(lx, lz)) return 0;
        return this.clearance[lx * this.t.sizeZ + lz];
    }

    /** Tiefste Kellerzelle der ganzen Vorlage (Bauplan y), floorBlockY wenn es keine Keller gibt. */
    int minShell() {
        int m = this.t.floorBlockY;
        for (int v : this.coreBottom) m = Math.min(m, v);
        return m;
    }

    /** Hoechste Gebaeudehoehe ueber dem Boden in der ganzen Vorlage. */
    int maxClearance() {
        int m = 0;
        for (int c : this.clearance) m = Math.max(m, c);
        return m;
    }

    /**
     * 0.99 (Kopfueber-Kirche): Hoehe (Bauplan y), auf der eine Truhe liegt, die von {@code ly} zur Decke der Kirche
     * "gefallen" ist. Kopfueber zeigt der Bauplan nach oben dorthin, wo in der Welt unten ist: gesucht wird also nach
     * oben bis zum ersten festen Block der Vorlage (Laub zaehlt nicht), die Truhe liegt direkt davor. Nichts gefunden:
     * {@code ly}.
     */
    int landing(int lx, int ly, int lz) {
        for (int y = ly + 1; y < this.t.sizeY; y++) {
            StructureTemplate.Cell c = at(lx, y, lz);
            if (c == null || c.data() == null) continue;
            Material m = c.data().getMaterial();
            if (m.isSolid() && !Ground.isLeaves(m) && m != Material.CHEST) return y - 1;
        }
        return ly;
    }

    /**
     * 0.99: Zwei Truhen nebeneinander mit derselben Blickrichtung werden eine grosse Truhe. Das Plugin setzt Bloecke
     * ohne Nachbar-Updates, deshalb blieben sie zwei einzelne. Rueckgabe: "left", "right" oder null (einzeln).
     * In einer Reihe von mehr als zwei Truhen werden immer zwei zusammengelegt.
     */
    String chestType(int lx, int ly, int lz, org.bukkit.block.BlockFace facing) {
        int[] cw = switch (facing) {                                   // Minecraft: "left" verbindet im Uhrzeigersinn
            case NORTH -> new int[] {1, 0};
            case EAST -> new int[] {0, 1};
            case SOUTH -> new int[] {-1, 0};
            default -> new int[] {0, -1};
        };
        int back = 0;                                                  // Truhen gegen den Uhrzeigersinn davor
        while (back < 8 && sameChest(lx - cw[0] * (back + 1), ly, lz - cw[1] * (back + 1), facing)) back++;
        boolean next = sameChest(lx + cw[0], ly, lz + cw[1], facing);
        if (back % 2 == 0) return next ? "left" : null;
        return "right";
    }

    private boolean sameChest(int lx, int ly, int lz, org.bukkit.block.BlockFace facing) {
        StructureTemplate.Cell c = at(lx, ly, lz);
        return c != null && c.data() instanceof org.bukkit.block.data.type.Chest ch && ch.getFacing() == facing;
    }

    // =====================================================================

    private static final Map<StructureTemplate, TemplateIndex> CACHE = new WeakHashMap<>();

    static TemplateIndex of(StructureTemplate t, boolean keepWalls) {
        synchronized (CACHE) {
            TemplateIndex i = CACHE.get(t);
            if (i != null) return i;
        }
        TemplateIndex i = new TemplateIndex(t, keepWalls);         // ausserhalb der Sperre (dauert beim Kloster etwas)
        synchronized (CACHE) {
            TemplateIndex old = CACHE.putIfAbsent(t, i);
            return old != null ? old : i;
        }
    }
}
