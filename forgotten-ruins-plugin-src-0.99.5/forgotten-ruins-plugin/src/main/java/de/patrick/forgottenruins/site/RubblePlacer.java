package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bell;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 0.32: Schutt des eingestuerzten Turms (Nether-Kirche). Die Bloecke, die ueber der Bruchkante lagen
 * ({@link StructureTemplate#fallen}), liegen als langgezogener Schuttkegel in Fallrichtung neben der Kirche: am Turmfuss
 * am hoechsten, nach aussen flacher und breiter. Obenauf Treppen und Stufen, mittendrin die umgestuerzte Glocke.
 * Ein paar Brocken liegen auf dem Dach neben dem Turm. Gesetzt wird nur in Luft, Pflanzen und Feuer.
 * <p>
 * 0.33: auch mehrere Tuerme (Nether-Kloster, beide Zwiebeltuerme), je Turm ein Schuttkegel in seine Fallrichtung.
 * Die Glocke liegt im Schutt des Turms, aus dem sie gefallen ist.
 */
final class RubblePlacer {

    private final StructureTemplate t;
    private final Placement p;
    private final NetherPalette palette;
    private final Random r;
    private final List<BlockData> solids = new ArrayList<>();
    private final List<BlockData> tops = new ArrayList<>();
    private int placed;

    RubblePlacer(StructureTemplate t, Placement p, NetherPalette palette, long seed) {
        this.t = t;
        this.p = p;
        this.palette = palette;
        this.r = new Random(seed);
        for (StructureTemplate.Cell c : t.fallen) {
            BlockData d = c.data();
            if (d == null) continue;
            Material m = d.getMaterial();
            String n = m.name();
            if (m == Material.BELL || m == Material.LIGHTNING_ROD || !m.isSolid()) continue;
            if (n.endsWith("_STAIRS") || n.endsWith("_SLAB")) this.tops.add(d);
            else if (m.isOccluding()) this.solids.add(d);
        }
        if (this.solids.isEmpty()) this.solids.add(Material.POLISHED_BLACKSTONE_BRICKS.createBlockData());
    }

    int placed() {
        return this.placed;
    }

    /** Alles in einem Schritt (ein paar hundert Bloecke je Turm). 0.33: auch mehrere Tuerme (Kloster). */
    boolean step(World w) {
        return step(new BlockCanvas.InWorld(w));
    }

    /** 0.34: auf beliebiger Flaeche (im Nether vorab auf der Vorschau, siehe {@link PlanOverlay}). */
    boolean step(BlockCanvas w) {
        for (StructureTemplate.Tower tw : this.t.towers) tower(w, tw);
        return true;
    }

    private void tower(BlockCanvas w, StructureTemplate.Tower tower) {
        int[] tw = tower.box();
        int[] dir = tower.dir();
        if (tw == null || dir == null) return;
        boolean alongX = dir[0] != 0;
        int sign = alongX ? dir[0] : dir[1];
        int start = alongX ? (sign > 0 ? tw[2] + 1 : tw[0] - 1) : (sign > 0 ? tw[3] + 1 : tw[1] - 1);
        int a0 = alongX ? tw[1] : tw[0], a1 = alongX ? tw[3] : tw[2];
        int maxY = tower.cutY();
        boolean hasBell = this.t.towers.size() == 1;                      // Kirche: Glocke immer (wie 0.32)
        for (StructureTemplate.Cell c : tower.fallen()) {
            maxY = Math.max(maxY, c.y());
            if (c.data() != null && c.data().getMaterial() == Material.BELL) hasBell = true;   // 0.33: Turm mit Glocke
        }
        int len = Math.max(8, maxY - tower.cutY()) + 2;
        double mid = (a0 + a1) / 2.0, half0 = (a1 - a0) / 2.0 + 1;
        int floorW = this.p.oy() + this.t.floorBlockY;
        int bellAt = len / 2;
        boolean bellDone = !hasBell;
        for (int k = 0; k <= len; k++) {
            double frac = k / (double) len;
            double half = half0 + frac * 2.5;                                 // nach aussen breiter
            for (int s = (int) Math.floor(mid - half); s <= (int) Math.ceil(mid + half); s++) {
                double e = (s - mid) / half;
                double ef = 1 - e * e;
                if (ef <= 0) continue;
                int h = (int) Math.round((3.8 * (1 - frac) + 1.0) * ef + this.r.nextGaussian() * 0.6);
                if (h <= 0) continue;
                int lx = alongX ? start + sign * k : s, lz = alongX ? s : start + sign * k;
                int[] g = ground(w, lx, lz, floorW);
                if (g == null) continue;
                boolean bell = !bellDone && k == bellAt && Math.abs(s - mid) < 1;
                for (int i = 1; i <= h; i++) {
                    int[] b = {g[0], g[1] + i, g[2]};
                    if (!free(w, b)) break;
                    BlockData d = i == h && !this.tops.isEmpty() && this.r.nextInt(100) < 55 ? pick(this.tops) : pick(this.solids);
                    put(w, b, d);
                }
                if (bell) {
                    int[] b = {g[0], g[1] + h + 1, g[2]};
                    while (!free(w, b) && b[1] < floorW + 12) b[1]++;
                    if (free(w, b)) {                                      // free(): nie ans Grundgestein
                        Bell bd = (Bell) Material.BELL.createBlockData();
                        bd.setAttachment(Bell.Attachment.FLOOR);
                        bd.setFacing(this.r.nextBoolean() ? BlockFace.EAST : BlockFace.NORTH);
                        w.set(b[0], b[1], b[2], bd);
                        this.placed++;
                        bellDone = true;
                    }
                }
            }
        }
        // ein paar Brocken auf dem Dach neben dem Turm
        for (int i = 0; i < 40 && this.placed >= 0; i++) {
            int lx = tw[0] - 6 + this.r.nextInt(tw[2] - tw[0] + 13), lz = tw[1] - 6 + this.r.nextInt(tw[3] - tw[1] + 13);
            if (lx >= tw[0] && lx <= tw[2] && lz >= tw[1] && lz <= tw[3]) continue;
            int top = this.t.top(lx, lz);
            if (top < this.t.floorBlockY + 8) continue;                         // nur auf dem Gebaeude
            int[] xz = this.p.world(lx, lz);
            int[] b = {xz[0], this.p.oy() + top + 1, xz[1]};
            if (!free(w, b) || !w.type(b[0], b[1] - 1, b[2]).isSolid()) continue;
            put(w, b, this.r.nextInt(100) < 60 && !this.tops.isEmpty() ? pick(this.tops) : pick(this.solids));
        }
    }

    /** Oberster fester Boden der Spalte nahe der Bodenhoehe (kein Fluessiges, keine Pflanze), sonst null. */
    private int[] ground(BlockCanvas w, int lx, int lz, int floorW) {
        int[] xz = this.p.world(lx, lz);
        for (int y = floorW + 10; y >= floorW - 12; y--) {
            Material m = w.type(xz[0], y, xz[1]);
            if (m.isAir() || m == Material.LAVA || m == Material.WATER || Ground.isPlantType(m) || m == Material.FIRE
                    || m == Material.SOUL_FIRE) continue;
            if (!m.isSolid()) continue;
            int[] g = {xz[0], y, xz[1]};
            return free(w, new int[] {g[0], y + 1, g[2]}) ? g : null;
        }
        return null;
    }

    private static boolean free(BlockCanvas w, int[] b) {
        if (Ground.isProtectedNether(b[1])) return false;                   // 0.32.1: nie ans Grundgestein
        Material m = w.type(b[0], b[1], b[2]);
        return m.isAir() || m == Material.FIRE || m == Material.SOUL_FIRE || Ground.isPlantType(m) && m != Material.LAVA && m != Material.WATER;
    }

    private BlockData pick(List<BlockData> from) {
        return from.get(this.r.nextInt(from.size()));
    }

    private void put(BlockCanvas w, int[] b, BlockData d) {
        BlockData out = this.palette == null ? d : this.palette.apply(d);
        if (out == null) return;
        out = out.clone();
        if (out instanceof Directional dd) {                                   // kreuz und quer
            BlockFace[] faces = dd.getFaces().toArray(new BlockFace[0]);
            if (faces.length > 0) dd.setFacing(faces[this.r.nextInt(faces.length)]);
        }
        w.set(b[0], b[1], b[2], out);
        this.placed++;
    }
}
