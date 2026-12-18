package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Setzt eine Vorlage Block fuer Block (Roadmap S1/S4), verteilt auf mehrere Ticks.
 * <p>
 * Regeln fuer Baeume (S4): Mauerwerk der Vorlage gewinnt immer. Luft der Vorlage ueber der Bodenhoehe laesst Staemme
 * und Laub stehen, ausser im Kern (bei der Kirche das Gebaeude ueber den Kellern). Wird ein Stamm ueber der Bodenhoehe
 * von Mauerwerk ersetzt, ist der Baum zerschnitten: {@link TreeCleaner} entfernt ihn dann ganz. Stammstuecke auf oder
 * unter der Bodenhoehe ebenso (0.12.0-f): Wird irgendein Holz eines Baums entfernt, verschwindet der ganze Baum.
 */
final class TemplatePlacer {

    private static final int CELLS_PER_TICK = 6000;

    private final StructureTemplate template;
    private final Placement placement;
    private int cursor;
    /** Stammbloecke, die von Mauerwerk ersetzt oder im Kern geraeumt wurden: deren Baum wird ganz entfernt. */
    final List<Block> treeSeeds = new ArrayList<>();
    /** 0.24.1: wildes Laub, das die Vorlage geraeumt oder ueberbaut hat (der Baum dazu verliert seine Krone). */
    final List<Block> clearedLeaves = new ArrayList<>();
    /** Weltpositionen von Holz und Laub der Vorlage (gehoeren zum Bau, nicht zu einem Baum). */
    final Set<Long> templateWood;

    /** 0.30 (NE1): Nether-Materialsatz oder null. */
    private final NetherPalette palette;

    TemplatePlacer(StructureTemplate template, Placement placement, Set<Long> templateWood) {
        this(template, placement, templateWood, null);
    }

    TemplatePlacer(StructureTemplate template, Placement placement, Set<Long> templateWood, NetherPalette palette) {
        this.palette = palette;
        this.template = template;
        this.placement = placement;
        this.templateWood = templateWood;
    }

    /** True = fertig. */
    boolean step(World w) {
        int end = Math.min(this.template.cells.length, this.cursor + CELLS_PER_TICK);
        int floor = this.template.floorBlockY;
        for (; this.cursor < end; this.cursor++) {
            StructureTemplate.Cell c = this.template.cells[this.cursor];
            Block b = this.placement.block(w, new Layout.Vec(c.x(), c.y(), c.z()));
            if (Ground.isProtected(b)) continue;                          // 0.32.1: nie ans Grundgestein
            Material now = b.getType();
            if (c.data() == null) {                                       // Luft der Vorlage
                if (now.isAir()) continue;
                // 0.31: im Nether ueber dem Bau (hoechster Block der Saeule + 1) bleibt der Fels: Hoehlendecke,
                // Ueberhaenge. Sonst schnitte der Luftquader der Vorlage einen Kasten in die Decke.
                if (this.palette != null && c.y() > this.template.top(c.x(), c.z()) + 1 && c.y() > floor + 1
                        && now.isSolid() && !Ground.isLog(now) && !Ground.isLeaves(now) && !Ground.isHugeMushroom(now)) continue;
                boolean wildLeaf = Ground.isLeaves(now) && Ground.isWildLeaves(b);
                boolean tree = Ground.isLog(now) || wildLeaf || Ground.isHugeMushroom(now);
                if (tree && c.y() > floor && !this.template.inCore(c.x(), c.z())) continue;   // Baum darf bleiben
                if ((Ground.isLog(now) || Ground.isHugeMushroom(now)) && !this.templateWood.contains(key(b))) {
                    this.treeSeeds.add(b);                                // Holz weg: ganzer Baum weg
                }
                if (wildLeaf) this.clearedLeaves.add(b);                  // 0.24.1: Krone angeschnitten
                b.setType(Material.AIR, false);
                continue;
            }
            if ((Ground.isLog(now) || Ground.isHugeMushroom(now)) && !this.templateWood.contains(key(b))) {
                this.treeSeeds.add(b);                                    // Stamm (auch der Stumpf) ersetzt: ganzer Baum weg
            } else if (Ground.isLeaves(now) && Ground.isWildLeaves(b)) {
                this.clearedLeaves.add(b);                                // 0.24.1: Laub ueberbaut
            }
            BlockData d = this.template.decayed(c.data());
            // 0.30: Nether-Materialsatz; 0.31: unter dem Boden der Vorlage (Erdmantel um die Keller) wie Gelaende
            if (this.palette != null) {
                boolean under = c.y() < floor;
                // 0.32: Aussenhaut unter dem Boden (Rand des Quaders, Unterseite) wie Fels
                boolean skin = under && (c.y() == 0 || c.x() == 0 || c.z() == 0 || c.x() == this.template.sizeX - 1
                        || c.z() == this.template.sizeZ - 1);
                // 0.33: sichtbare Kellerwand (grenzt an Luft der Vorlage) wie Mauerwerk, nicht wie Erdmantel (Kloster)
                boolean mantle = under && !(this.palette.keepsWalls() && this.template.exposed(c.x(), c.y(), c.z()));
                d = skin ? this.palette.skin(d) : this.palette.apply(d, mantle);
            }
            if (d == null) {
                b.setType(Material.AIR, false);
                continue;
            }
            d = d.clone();
            d.rotate(this.placement.rotation());
            b.setBlockData(d, false);
            Material m = d.getMaterial();
            if (Ground.isLog(m) || Ground.isLeaves(m)) this.templateWood.add(key(b));
        }
        return this.cursor >= this.template.cells.length;
    }

    /** Fortschritt 0..1 (fuer Meldungen). */
    double progress() {
        return this.template.cells.length == 0 ? 1 : this.cursor / (double) this.template.cells.length;
    }

    /** Holz und Laub einer schon stehenden Vorlage (fuer alte Orte), ohne etwas zu setzen. */
    static Set<Long> woodOf(World w, StructureTemplate t, Placement p) {
        Set<Long> out = new HashSet<>();
        for (StructureTemplate.Cell c : t.cells) {
            if (c.data() == null) continue;
            Material m = c.data().getMaterial();
            if (Ground.isLog(m) || Ground.isLeaves(m)) out.add(key(p.block(w, new Layout.Vec(c.x(), c.y(), c.z()))));
        }
        return out;
    }

    static long key(Block b) {
        return key(b.getX(), b.getY(), b.getZ());
    }

    static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) | (((long) z & 0x3FFFFFFL) << 26) | (((long) y & 0xFFFL) << 52);
    }
}
