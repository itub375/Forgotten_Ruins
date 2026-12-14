package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.dimension.terrain.HeavenShape;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/**
 * Erzeugt den Himmel: eine schwebende Insel ueber endloser Tiefe (Form in {@link HeavenShape}).
 * Alle Vanilla-Schritte (Rauschen, Oberflaeche, Hoehlen, Dekoration, Mobs, Strukturen) sind aus.
 * Baeume setzt ein {@link BlockPopulator}, weil sie ueber Chunkgrenzen ragen.
 */
public final class HeavenGenerator extends ChunkGenerator {

    private static final Material[] FLOWERS = {
            Material.DANDELION, Material.OXEYE_DAISY, Material.AZURE_BLUET, Material.CORNFLOWER,
            Material.LILY_OF_THE_VALLEY, Material.ALLIUM, Material.PINK_TULIP, Material.WHITE_TULIP,
            Material.POPPY, Material.BLUE_ORCHID,
            Material.RED_TULIP, Material.ORANGE_TULIP, Material.CORNFLOWER, Material.ALLIUM   // TP5 (0.75): bunter
    };
    /** TP5 (0.75): hohe Blumen (zwei Bloecke). */
    private static final Material[] TALL_FLOWERS = {Material.LILAC, Material.PEONY, Material.ROSE_BUSH};
    private static final Material[] ROCK = {Material.STONE, Material.CALCITE, Material.DIORITE, Material.ANDESITE};

    private final int radius;
    private final int surfaceY;
    private final Biome biome;
    private volatile HeavenShape shape;

    public HeavenGenerator(int radius, int surfaceY, Biome biome) {
        this.radius = radius;
        this.surfaceY = surfaceY;
        this.biome = biome;
    }

    /** Die Form fuer diesen Seed (einmal erzeugt, danach geteilt; Chunks entstehen parallel). */
    public HeavenShape shape(long seed) {
        HeavenShape s = this.shape;
        if (s == null || s.seed != seed) {
            synchronized (this) {
                s = this.shape;
                if (s == null || s.seed != seed) {
                    s = new HeavenShape(seed, this.radius, this.surfaceY);
                    this.shape = s;
                }
            }
        }
        return s;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        HeavenShape s = shape(info.getSeed());
        int minY = data.getMinHeight();
        int maxY = data.getMaxHeight() - 1;
        BlockData tallGrassLower = tallGrass(Bisected.Half.BOTTOM);
        BlockData tallGrassUpper = tallGrass(Bisected.Half.TOP);
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = (chunkX << 4) + lx;
                int z = (chunkZ << 4) + lz;

                int up = s.upperCloud(x, z);
                if (up > 0) fillCloud(data, lx, lz, s.upperCloudY, up, minY, maxY);
                int low = s.lowerCloud(x, z);
                if (low > 0) fillCloud(data, lx, lz, s.lowerCloudY, low, minY, maxY);

                int top = s.top(x, z);
                if (top == HeavenShape.NONE) continue;
                int bottom = Math.max(minY, s.bottom(x, z));
                int pond = s.pondDepth(x, z);
                int ground = pond > 0 ? s.surfaceY - pond : top;
                for (int y = bottom; y <= ground && y <= maxY; y++) {
                    Material m;
                    if (y == ground) m = pond > 0 ? (pond > 2 ? Material.CLAY : Material.SAND) : Material.GRASS_BLOCK;
                    else if (y >= ground - 3) m = pond > 0 ? Material.SAND : Material.DIRT;
                    else if (y <= bottom + 1 && (x * 31 + z) % 5 == 0) m = Material.MOSS_BLOCK;
                    else m = ROCK[s.rock(x, y, z)];
                    data.setBlock(lx, y, lz, m);
                }
                if (pond > 0) {
                    for (int y = ground + 1; y <= s.surfaceY; y++) data.setBlock(lx, y, lz, Material.WATER);
                    continue;
                }
                if (top + 2 > maxY) continue;
                switch (s.deco(x, z)) {
                    case GRASS -> data.setBlock(lx, top + 1, lz, Material.SHORT_GRASS);
                    case TALL_GRASS -> {
                        data.setBlock(lx, top + 1, lz, tallGrassLower);
                        data.setBlock(lx, top + 2, lz, tallGrassUpper);
                    }
                    case FLOWER -> data.setBlock(lx, top + 1, lz, FLOWERS[s.flower(x, z, FLOWERS.length)]);
                    case PETALS -> data.setBlock(lx, top + 1, lz, Material.PINK_PETALS);
                    case TALL_FLOWER -> {
                        Material m = TALL_FLOWERS[s.flower(x, z, TALL_FLOWERS.length)];
                        data.setBlock(lx, top + 1, lz, half(m, Bisected.Half.BOTTOM));
                        data.setBlock(lx, top + 2, lz, half(m, Bisected.Half.TOP));
                    }
                    default -> { }
                }
            }
        }
    }

    private static void fillCloud(ChunkData data, int lx, int lz, int centerY, int thickness, int minY, int maxY) {
        int from = centerY - thickness / 2;
        for (int y = from; y < from + thickness; y++) {
            if (y >= minY && y <= maxY) data.setBlock(lx, y, lz, Material.WHITE_WOOL);
        }
    }

    private static BlockData half(Material m, Bisected.Half half) {
        BlockData d = m.createBlockData();
        if (d instanceof Bisected b) b.setHalf(half);
        return d;
    }

    private static BlockData tallGrass(Bisected.Half half) {
        BlockData d = Material.TALL_GRASS.createBlockData();
        if (d instanceof Bisected b) b.setHalf(half);
        return d;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new TreePopulator());
    }

    /** Kirsch- und Birkenbaeume an den Stellen, die {@link HeavenShape#deco} vorsieht. */
    private final class TreePopulator extends BlockPopulator {
        @Override
        public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
            HeavenShape s = shape(info.getSeed());
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int x = (chunkX << 4) + lx;
                    int z = (chunkZ << 4) + lz;
                    HeavenShape.Deco d = s.deco(x, z);
                    if (d != HeavenShape.Deco.CHERRY && d != HeavenShape.Deco.BIRCH) continue;
                    int top = s.top(x, z);
                    if (top == HeavenShape.NONE || !region.isInRegion(x, top + 1, z)) continue;
                    TreeType type = d == HeavenShape.Deco.CHERRY ? TreeType.CHERRY : TreeType.BIRCH;
                    region.generateTree(new Location(null, x, top + 1, z), random, type);
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new FixedBiome(this.biome);
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        HeavenShape s = shape(world.getSeed());
        return new Location(world, s.arrivalX + 0.5, s.top(s.arrivalX, s.arrivalZ) + 1, s.arrivalZ + 0.5);
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return false; }
    @Override public boolean shouldGenerateDecorations() { return false; }
    @Override public boolean shouldGenerateMobs() { return false; }
    @Override public boolean shouldGenerateStructures() { return false; }

    /** Ueberall dasselbe Biom. */
    static final class FixedBiome extends BiomeProvider {
        private final Biome biome;

        FixedBiome(Biome biome) {
            this.biome = biome;
        }

        @Override
        public Biome getBiome(WorldInfo info, int x, int y, int z) {
            return this.biome;
        }

        @Override
        public List<Biome> getBiomes(WorldInfo info) {
            return List.of(this.biome);
        }
    }
}
