package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.dimension.terrain.HellShape;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/**
 * Erzeugt die Hoelle: einen Kessel mit Lavarinnen, Basaltsaeulen und Feuer, umgeben von riesigen schwarzen Mauern
 * (Form in {@link HellShape}). Die Welt laeuft als Nether-Umgebung: rot, neblig, kein Himmel, Wasser verdampft,
 * Betten explodieren.
 */
public final class HellGenerator extends ChunkGenerator {

    private static final Material[] WALL = {
            Material.BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS, Material.BASALT, Material.DEEPSLATE
    };

    private final int half;
    private final int floorY;
    private final int wallY;
    private final Biome biome;
    private volatile HellShape shape;

    public HellGenerator(int half, int floorY, int wallY, Biome biome) {
        this.half = half;
        this.floorY = floorY;
        this.wallY = wallY;
        this.biome = biome;
    }

    public HellShape shape(long seed) {
        HellShape s = this.shape;
        if (s == null || s.seed != seed) {
            synchronized (this) {
                s = this.shape;
                if (s == null || s.seed != seed) {
                    s = new HellShape(seed, this.half, this.floorY, this.wallY);
                    this.shape = s;
                }
            }
        }
        return s;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        HellShape s = shape(info.getSeed());
        int minY = data.getMinHeight();
        int maxY = data.getMaxHeight() - 1;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = (chunkX << 4) + lx;
                int z = (chunkZ << 4) + lz;
                data.setBlock(lx, minY, lz, Material.BEDROCK);

                if (s.isWall(x, z)) {
                    int top = Math.min(maxY, s.wallTop(x, z));
                    for (int y = minY + 1; y <= top; y++) data.setBlock(lx, y, lz, WALL[s.wallBlock(x, y, z)]);
                    continue;
                }

                int ground = Math.min(maxY - 1, s.ground(x, z));
                for (int y = minY + 1; y < ground - 3; y++) {
                    data.setBlock(lx, y, lz, (y + x + z) % 7 == 0 ? Material.BLACKSTONE : Material.NETHERRACK);
                }
                for (int y = Math.max(minY + 1, ground - 3); y < ground; y++) data.setBlock(lx, y, lz, Material.NETHERRACK);

                int lava = s.lava(x, z);
                if (lava == 2) {
                    // Rinne: zwei Bloecke tief, Lava eine Ebene unter dem Boden
                    data.setBlock(lx, ground - 3, lz, Material.MAGMA_BLOCK);
                    data.setBlock(lx, ground - 2, lz, Material.LAVA);
                    data.setBlock(lx, ground - 1, lz, crust(info.getSeed(), x, z));
                    continue;
                }

                data.setBlock(lx, ground, lz, surface(s.surface(x, z)));

                int pillar = s.pillar(x, z);
                if (pillar > 0) {
                    int top = Math.min(maxY, ground + pillar);
                    for (int y = ground + 1; y <= top; y++) {
                        data.setBlock(lx, y, lz, y == top ? Material.POLISHED_BASALT
                                : ((y + x * 3 + z) % 9 == 0 ? Material.BLACKSTONE : Material.BASALT));
                    }
                    continue;
                }

                switch (s.fire(x, z)) {
                    case 1 -> data.setBlock(lx, ground + 1, lz, Material.FIRE);
                    case 2 -> data.setBlock(lx, ground + 1, lz, Material.SOUL_FIRE);
                    default -> { }
                }
            }
        }
    }

    /**
     * TP5 (0.75): Lava mit Kruste. Die Oberflaeche der Rinnen ist in Schollen aufgebrochen: Flecken aus Magma und
     * Schwarzstein, dazwischen fliessende Lava (Schollen in Flecken, nicht als Rauschen).
     */
    private static Material crust(long seed, int x, int z) {
        double n = de.patrick.forgottenruins.dimension.terrain.Noise2D.hash(seed, Math.floorDiv(x, 2), Math.floorDiv(z, 2), 70);
        double f = de.patrick.forgottenruins.dimension.terrain.Noise2D.hash(seed, x, z, 71);
        if (n < 0.30) return f < 0.75 ? Material.MAGMA_BLOCK : Material.BLACKSTONE;
        if (n < 0.40) return f < 0.5 ? Material.BLACKSTONE : Material.LAVA;
        return Material.LAVA;
    }

    @Override
    public java.util.List<org.bukkit.generator.BlockPopulator> getDefaultPopulators(org.bukkit.World world) {
        return java.util.List.of(new HellTrees(this));                     // TP5 (0.75): verbrannte Riesenbaeume
    }

    private static Material surface(HellShape.Surface s) {
        return switch (s) {
            case BLACKSTONE -> Material.BLACKSTONE;
            case SOUL_SOIL -> Material.SOUL_SOIL;
            case MAGMA -> Material.MAGMA_BLOCK;
            case BASALT -> Material.SMOOTH_BASALT;
            default -> Material.NETHERRACK;
        };
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new HeavenGenerator.FixedBiome(this.biome);
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        HellShape s = shape(world.getSeed());
        return new Location(world, s.arrivalX + 0.5, s.ground(s.arrivalX, s.arrivalZ) + 1, s.arrivalZ + 0.5);
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return false; }
    @Override public boolean shouldGenerateDecorations() { return false; }
    @Override public boolean shouldGenerateMobs() { return false; }
    @Override public boolean shouldGenerateStructures() { return false; }
}
