package de.patrick.forgottenruins.dimension.terrain;

import java.util.SplittableRandom;

/**
 * Kleines, fest geseedetes 2D-Gradientenrauschen (Perlin) mit Oktaven. Ohne Paper-Abhaengigkeit, damit sich das
 * Gelaende ausserhalb des Servers testen und als Vorschau zeichnen laesst. Unveraenderlich und damit threadsicher
 * (Chunks werden parallel erzeugt).
 */
public final class Noise2D {

    private final int[] perm = new int[512];
    private final double offX;
    private final double offZ;

    public Noise2D(long seed, int salt) {
        SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L);
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = p[i]; p[i] = p[j]; p[j] = t;
        }
        for (int i = 0; i < 512; i++) this.perm[i] = p[i & 255];
        this.offX = r.nextDouble() * 1000.0;
        this.offZ = r.nextDouble() * 1000.0;
    }

    /** Ein Rauschwert, etwa im Bereich -1 bis 1. */
    public double noise(double x, double z) {
        x += this.offX;
        z += this.offZ;
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = x - xi;
        double zf = z - zi;
        xi &= 255;
        zi &= 255;
        double u = fade(xf);
        double v = fade(zf);
        int aa = this.perm[this.perm[xi] + zi];
        int ab = this.perm[this.perm[xi] + zi + 1];
        int ba = this.perm[this.perm[xi + 1] + zi];
        int bb = this.perm[this.perm[xi + 1] + zi + 1];
        double x1 = lerp(grad(aa, xf, zf), grad(ba, xf - 1, zf), u);
        double x2 = lerp(grad(ab, xf, zf - 1), grad(bb, xf - 1, zf - 1), u);
        return lerp(x1, x2, v) * 1.41;
    }

    /** Mehrere Oktaven, normiert auf etwa -1 bis 1. */
    public double fbm(double x, double z, int octaves) {
        double sum = 0, amp = 1, norm = 0, f = 1;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x * f, z * f);
            norm += amp;
            amp *= 0.5;
            f *= 2.0;
        }
        return sum / norm;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double a, double b, double t) {
        return a + t * (b - a);
    }

    private static double grad(int hash, double x, double z) {
        return switch (hash & 7) {
            case 0 -> x + z;
            case 1 -> -x + z;
            case 2 -> x - z;
            case 3 -> -x - z;
            case 4 -> x;
            case 5 -> -x;
            case 6 -> z;
            default -> -z;
        };
    }

    /** Fester Pseudozufall pro Block (0 bis 1), unabhaengig von der Erzeugungsreihenfolge der Chunks. */
    public static double hash(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 0x632BE59BD9B4E019L) ^ (z * 0x8CB92BA72F3D8DD7L) ^ (salt * 0x9E3779B97F4A7C15L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    /** 1 bei {@code d <= inner}, 0 bei {@code d >= outer}, weich dazwischen. */
    public static double falloff(double d, double inner, double outer) {
        double t = clamp01((outer - d) / (outer - inner));
        return t * t * (3 - 2 * t);
    }
}
