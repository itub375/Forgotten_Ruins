package de.patrick.forgottenruins.site;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.loot.LootTable;

/**
 * 0.34: Wohin gebaut wird, in Weltkoordinaten. Dieselben Bauregeln laufen so
 * <ul>
 *   <li>im Weltgenerator ({@link Region}: ein Chunk, auf einem Generierungs-Thread),</li>
 *   <li>in der geladenen Welt ({@link InWorld}: Chunks, die schon vor dem Plugin erzeugt wurden, /fr-Befehle),</li>
 *   <li>auf einer Vorschau ohne Welt ({@link PlanOverlay}: Labyrinth und Turmschutt vorab berechnen).</li>
 * </ul>
 */
interface BlockCanvas {

    Material type(int x, int y, int z);

    BlockData data(int x, int y, int z);

    /** Block setzen, null = Luft. Ohne Nachbar-Updates. */
    void set(int x, int y, int z, BlockData d);

    default void setType(int x, int y, int z, Material m) {
        set(x, y, z, m == null || m.isAir() ? null : m.createBlockData());
    }

    /**
     * 0.35: Hoechster nicht leerer Block der Saeule (auch Baumkronen, Wasser). Ohne Hoehenkarte: von ganz oben gesucht.
     */
    default int highest(int x, int z) {
        for (int y = 319; y > -64; y--) if (!type(x, y, z).isAir()) return y;
        return -64;
    }

    /** Beute-Tabelle einer Truhe (nur wo es echte Bloecke gibt). */
    default void loot(int x, int y, int z, String table, long seed) {}

    // =====================================================================

    /** Ein Chunk im Weltgenerator. Schreiben nur in den eigenen 16 x 16 Saeulen. */
    final class Region implements BlockCanvas {
        private final LimitedRegion r;
        private final int x0, z0;

        Region(LimitedRegion r, int chunkX, int chunkZ) {
            this.r = r;
            this.x0 = chunkX << 4;
            this.z0 = chunkZ << 4;
        }

        private boolean own(int x, int z) {
            return x >= this.x0 && x < this.x0 + 16 && z >= this.z0 && z < this.z0 + 16;
        }

        @Override
        public Material type(int x, int y, int z) {
            return this.r.isInRegion(x, y, z) ? this.r.getType(x, y, z) : Material.AIR;
        }

        @Override
        public BlockData data(int x, int y, int z) {
            return this.r.isInRegion(x, y, z) ? this.r.getBlockData(x, y, z) : Material.AIR.createBlockData();
        }

        @Override
        public void set(int x, int y, int z, BlockData d) {
            if (!own(x, z) || !this.r.isInRegion(x, y, z)) return;
            this.r.setBlockData(x, y, z, d == null ? AIR : d);
        }

        private static final BlockData AIR = Material.AIR.createBlockData();

        /** Hoehenkarte des Weltgenerators (wird beim Erzeugen laufend nachgefuehrt), sonst von oben gesucht. */
        @Override
        public int highest(int x, int z) {
            try {
                int top = this.r.getHighestBlockYAt(x, z, org.bukkit.HeightMap.WORLD_SURFACE_WG);
                // je nach Version zeigt die Hoehenkarte auf den Block oder auf die Luft darueber
                for (int y = top + 2; y > top - 4; y--) if (!type(x, y, z).isAir()) return y;
                return top;
            } catch (RuntimeException e) {
                return BlockCanvas.super.highest(x, z);
            }
        }
    }

    /** Die geladene Welt (Hauptthread). */
    final class InWorld implements BlockCanvas {
        private final World w;

        InWorld(World w) {
            this.w = w;
        }

        @Override
        public Material type(int x, int y, int z) {
            return this.w.getBlockAt(x, y, z).getType();
        }

        @Override
        public BlockData data(int x, int y, int z) {
            return this.w.getBlockAt(x, y, z).getBlockData();
        }

        @Override
        public void set(int x, int y, int z, BlockData d) {
            Block b = this.w.getBlockAt(x, y, z);
            if (d == null) b.setType(Material.AIR, false);
            else b.setBlockData(d, false);
        }

        @Override
        public int highest(int x, int z) {
            return this.w.getHighestBlockYAt(x, z, org.bukkit.HeightMap.WORLD_SURFACE);
        }

        @Override
        public void loot(int x, int y, int z, String table, long seed) {
            if (table == null) return;
            BlockState s = this.w.getBlockAt(x, y, z).getState();
            if (!(s instanceof Chest chest)) return;
            LootTable t = Bukkit.getLootTable(NamespacedKey.fromString(table));
            chest.setLootTable(t, seed);
            chest.update(true, false);
        }
    }
}
