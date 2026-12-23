package de.patrick.forgottenruins.site;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import org.bukkit.block.data.type.Bell;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Slab;

/**
 * 0.41 (NE8/NE9): Kopfueber bauen. Die Bauregeln des Nethers ({@link NetherBuilder}) laufen unveraendert, sehen die Welt
 * aber an der Waagrechten gespiegelt: y wird zu {@link #MIRROR} − y. Aus der Hoehlendecke wird ein Boden, aus dem Raum
 * darunter ein Gewoelbe, aus dem Fels darueber der Sockel. Die Kirche entsteht so an der Unterseite des Felsens, ihre
 * Keller gehen nach oben in den Fels.
 * <p>
 * Die Spiegelachse liegt genau zwischen Grundgestein-Boden und -Decke ({@link Ground#NETHER_BOTTOM} +
 * {@link Ground#NETHER_TOP}): Die Schutzzone des Grundgesteins ist gespiegelt dieselbe, also schuetzt jede Pruefung im
 * Bau auch hier genau die richtigen Bloecke.
 * <p>
 * Blockzustaende werden mitgespiegelt (Treppen, Stufen, Falltueren, Laternen, Glocke, Knoepfe …). Was kopfueber nicht
 * halten wuerde oder komisch aussaehe, wird ersetzt: Tueren, Kerzen, Teppiche und Bodenpflanzen fallen weg (Pflanzen
 * werden teils zu Trauerranken), Stehfackeln werden haengende Seelenlaternen, Kies und Sand werden Fels.
 */
final class MirrorCanvas implements BlockCanvas {

    /** Summe aus Spiegel-y und Welt-y: 127. */
    static final int MIRROR = Ground.NETHER_TOP + Ground.NETHER_BOTTOM;

    private final BlockCanvas c;

    MirrorCanvas(BlockCanvas c) {
        this.c = c;
    }

    static int y(int y) {
        return MIRROR - y;
    }

    @Override
    public Material type(int x, int y, int z) {
        return this.c.type(x, y(y), z);
    }

    @Override
    public BlockData data(int x, int y, int z) {
        return this.c.data(x, y(y), z);                               // nur gelesen (Zustand wie in der Welt)
    }

    @Override
    public void set(int x, int y, int z, BlockData d) {
        this.c.set(x, y(y), z, d == null ? null : flip(d, x, y, z));
    }

    /** 0.42.1: Beute-Tabelle an der gespiegelten Stelle (fehlte, die Truhe blieb dann leer). */
    @Override
    public void loot(int x, int y, int z, String table, long seed) {
        this.c.loot(x, y(y), z, table, seed);
    }

    @Override
    public void setType(int x, int y, int z, Material m) {
        set(x, y, z, m == null || m.isAir() ? null : m.createBlockData());
    }

    // =====================================================================
    // Blockzustaende spiegeln
    // =====================================================================

    /** Kopfueber-Fassung eines Blocks (null = Luft). Gleiches Ergebnis fuer gleiche Stelle. */
    static BlockData flip(BlockData src, int x, int y, int z) {
        Material m = src.getMaterial();
        Material swap = swapped(m);
        if (swap != null) return swap.isAir() ? null : swap.createBlockData();
        if (m == Material.AIR || m == Material.CAVE_AIR || m == Material.VOID_AIR) return src;
        if (src instanceof Door || m.name().endsWith("_DOOR") && !Tag.TRAPDOORS.isTagged(m) || Tag.CANDLES.isTagged(m) || Tag.WOOL_CARPETS.isTagged(m) || m == Material.MOSS_CARPET
                || m == Material.PALE_MOSS_CARPET || m == Material.SNOW || Tag.RAILS.isTagged(m) || Tag.PRESSURE_PLATES.isTagged(m)) {
            return null;                                                  // haelt kopfueber nicht
        }
        if (m == Material.TORCH || m == Material.SOUL_TORCH || m == Material.REDSTONE_TORCH || m == Material.COPPER_TORCH) {
            Lantern l = (Lantern) Material.SOUL_LANTERN.createBlockData();   // Stehfackel -> haengende Seelenlaterne
            l.setHanging(true);
            return l;
        }
        if (isFloorPlant(m)) {                                            // Bodenpflanzen: weg, ein Teil haengt als Ranke
            return hash(x, y, z) < 0.35 ? Material.WEEPING_VINES.createBlockData() : null;
        }
        BlockData d = src.clone();
        if (d instanceof Slab s) {
            if (s.getType() == Slab.Type.TOP) s.setType(Slab.Type.BOTTOM);
            else if (s.getType() == Slab.Type.BOTTOM) s.setType(Slab.Type.TOP);
        }
        if (d instanceof Bisected b) {                                    // Treppen, Falltueren (Tueren s. oben)
            if (b instanceof Door) return null;
            if (Tag.STAIRS.isTagged(m) || Tag.TRAPDOORS.isTagged(m)) {
                b.setHalf(b.getHalf() == Bisected.Half.TOP ? Bisected.Half.BOTTOM : Bisected.Half.TOP);
            } else {
                return null;                                             // hohe Pflanzen und Aehnliches
            }
        }
        if (d instanceof Lantern l) l.setHanging(!l.isHanging());
        if (d instanceof Bell bell) {
            if (bell.getAttachment() == Bell.Attachment.FLOOR) bell.setAttachment(Bell.Attachment.CEILING);
            else if (bell.getAttachment() == Bell.Attachment.CEILING) bell.setAttachment(Bell.Attachment.FLOOR);
        }
        if (d instanceof FaceAttachable f) {
            if (f.getAttachedFace() == FaceAttachable.AttachedFace.FLOOR) f.setAttachedFace(FaceAttachable.AttachedFace.CEILING);
            else if (f.getAttachedFace() == FaceAttachable.AttachedFace.CEILING) f.setAttachedFace(FaceAttachable.AttachedFace.FLOOR);
        }
        if (d instanceof Directional dir) {
            BlockFace f = dir.getFacing();
            if (f == BlockFace.UP && dir.getFaces().contains(BlockFace.DOWN)) dir.setFacing(BlockFace.DOWN);
            else if (f == BlockFace.DOWN && dir.getFaces().contains(BlockFace.UP)) dir.setFacing(BlockFace.UP);
        }
        return d;
    }

    /** Bloecke, die kopfueber ein anderes Material werden (null = bleibt). Luft = entfaellt. */
    private static Material swapped(Material m) {
        return switch (m) {
            case WEEPING_VINES -> Material.TWISTING_VINES;
            case WEEPING_VINES_PLANT -> Material.TWISTING_VINES_PLANT;
            case TWISTING_VINES -> Material.WEEPING_VINES;
            case TWISTING_VINES_PLANT -> Material.WEEPING_VINES_PLANT;
            case GRAVEL, SUSPICIOUS_GRAVEL -> Material.NETHERRACK;          // faellt sonst herunter
            case SAND, RED_SAND, SUSPICIOUS_SAND -> Material.SOUL_SOIL;
            case FIRE, SOUL_FIRE -> Material.AIR;                           // Feuer braucht Boden
            default -> m.name().endsWith("_CONCRETE_POWDER") ? Material.SOUL_SOIL : null;
        };
    }

    /** Pflanzen, die auf dem Boden wachsen (brauchen Halt von unten). */
    private static boolean isFloorPlant(Material m) {
        return switch (m) {
            case CRIMSON_ROOTS, WARPED_ROOTS, NETHER_SPROUTS, CRIMSON_FUNGUS, WARPED_FUNGUS, WITHER_ROSE, DEAD_BUSH, SHORT_GRASS,
                 FERN, TALL_GRASS, LARGE_FERN, NETHER_WART, BUSH, SHORT_DRY_GRASS, TALL_DRY_GRASS, LEAF_LITTER, BROWN_MUSHROOM,
                 RED_MUSHROOM, SWEET_BERRY_BUSH, SUGAR_CANE, CACTUS, AZALEA, FLOWERING_AZALEA -> true;
            default -> Tag.FLOWERS.isTagged(m) && m != Material.FLOWERING_AZALEA_LEAVES && !Tag.LEAVES.isTagged(m)
                    || Tag.SAPLINGS.isTagged(m);
        };
    }

    private static double hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }
}
