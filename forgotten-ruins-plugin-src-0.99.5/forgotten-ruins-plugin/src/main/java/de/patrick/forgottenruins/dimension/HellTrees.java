package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.dimension.terrain.HellShape;
import org.bukkit.Material;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/**
 * TP5 (0.75): verbrannte Riesenbaeume in der Hoelle (Entwurf 06.12., „mehr Feuer“). 14–22 Bloecke hoch, unten 2 × 2,
 * leicht geneigt, 3–5 aufsteigende Aeste mit Verzweigung, verkohltes Holz (dunkle Eiche, Kohle, Schwarzstein) mit
 * Glutstellen (Magma). Brennende Stellen: Netherrack mit Feuer darauf (brennt ewig) – an allen Astenden, der Spitze,
 * vielen Stellen oben auf den Aesten und im Ascheboden. Holz verbrennt in der Hoelle nicht ({@link DimensionManager}).
 */
final class HellTrees extends BlockPopulator {

    private final HellGenerator gen;

    HellTrees(HellGenerator gen) {
        this.gen = gen;
    }

    @Override
    public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
        HellShape s = this.gen.shape(info.getSeed());
        int cell = HellShape.cell();
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        // Baeume, deren Stamm in diesem Chunk steht
        for (int cx = Math.floorDiv(x0, cell); cx <= Math.floorDiv(x0 + 15, cell); cx++) {
            for (int cz = Math.floorDiv(z0, cell); cz <= Math.floorDiv(z0 + 15, cell); cz++) {
                int[] t = s.tree(cx, cz);
                if (t == null || t[0] < x0 || t[0] > x0 + 15 || t[1] < z0 || t[1] > z0 + 15) continue;
                grow(region, s, t[0], t[1], new Random(t[2]));
            }
        }
    }

    private static void set(LimitedRegion r, int x, int y, int z, Material m) {
        if (r.isInRegion(x, y, z)) r.setType(x, y, z, m);
    }

    private static Material type(LimitedRegion r, int x, int y, int z) {
        return r.isInRegion(x, y, z) ? r.getType(x, y, z) : Material.STONE;
    }

    private static Material wood(int x, int y, int z, int salt, boolean low) {
        int h = Math.floorMod(x * 73 + y * 31 + z * 17 + salt, 11);
        if (h == 0) return low ? Material.MAGMA_BLOCK : Material.COAL_BLOCK;
        if (h < 3) return Material.BLACKSTONE;
        if (h < 5) return Material.COAL_BLOCK;
        return Material.DARK_OAK_WOOD;
    }

    /** Brennende Stelle: Netherrack mit Feuer darauf, wenn darueber Luft ist. */
    private static void burn(LimitedRegion r, int x, int y, int z) {
        if (!r.isInRegion(x, y + 1, z) || !type(r, x, y + 1, z).isAir()) return;
        set(r, x, y, z, Material.NETHERRACK);
        set(r, x, y + 1, z, Material.FIRE);
    }

    private void grow(LimitedRegion r, HellShape s, int bx, int bz, Random rnd) {
        int ground = s.ground(bx, bz);
        int baseY = ground + 1;
        int height = 14 + rnd.nextInt(9);
        int salt = rnd.nextInt(1000);
        // Ascheboden mit Glut und kleinen Feuern
        for (int dx = -4; dx <= 5; dx++) {
            for (int dz = -4; dz <= 5; dz++) {
                double d = Math.hypot(dx - 0.5, dz - 0.5);
                if (d > 3.8 + rnd.nextDouble() * 0.8) continue;
                int x = bx + dx, z = bz + dz;
                if (s.lava(x, z) != 0 || s.pillar(x, z) > 0) continue;
                int gy = s.ground(x, z);
                double p = rnd.nextDouble();
                set(r, x, gy, z, p < 0.14 ? Material.MAGMA_BLOCK : p < 0.55 ? Material.BLACKSTONE : Material.SMOOTH_BASALT);
                if (rnd.nextDouble() < 0.16) burn(r, x, gy, z);
            }
        }
        // Stamm: unten 2 x 2, ab 40 % 1 x 1, leicht geneigt
        double ox = 0, oz = 0;
        double lx = (rnd.nextDouble() - 0.5) * 0.5, lz = (rnd.nextDouble() - 0.5) * 0.5;
        int[] cxAt = new int[height], czAt = new int[height];
        for (int i = 0; i < height; i++) {
            ox += lx * i / height;
            oz += lz * i / height;
            int cx = bx + (int) Math.round(ox), cz = bz + (int) Math.round(oz);
            cxAt[i] = cx;
            czAt[i] = cz;
            int w = i < height * 0.4 ? 2 : 1;
            for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++)
                set(r, cx + dx, baseY + i, cz + dz, wood(cx + dx, baseY + i, cz + dz, salt, i < height * 0.6));
            if (i > 0 && (cx != cxAt[i - 1] || cz != czAt[i - 1]))                     // Knick verbinden
                set(r, cxAt[i - 1], baseY + i, czAt[i - 1], wood(cxAt[i - 1], baseY + i, czAt[i - 1], salt, false));
        }
        burn(r, cxAt[height - 1], baseY + height - 1, czAt[height - 1]);                // Spitze brennt
        // Wurzeln
        int roots = 3 + rnd.nextInt(3);
        for (int k = 0; k < roots; k++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            int len = 2 + rnd.nextInt(3);
            for (int i = 1; i <= len; i++) {
                int x = bx + (int) Math.round(0.5 + Math.cos(a) * (i + 0.6));
                int z = bz + (int) Math.round(0.5 + Math.sin(a) * (i + 0.6));
                int y = s.ground(x, z) + 1;
                if (s.lava(x, z) != 0) break;
                set(r, x, y, z, i % 2 == 0 ? Material.BLACKSTONE : Material.DARK_OAK_WOOD);
                if (i == 1) set(r, x, y + 1, z, Material.DARK_OAK_WOOD);
            }
        }
        // Aeste
        int branches = 3 + rnd.nextInt(3);
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int k = 0; k < branches; k++) {
            int i = (int) (height * (0.45 + rnd.nextDouble() * 0.4));
            double a = a0 + k * Math.PI * 2 / branches + (rnd.nextDouble() - 0.5) * 0.6;
            int len = 3 + rnd.nextInt(4);
            double rise = 0.35 + rnd.nextDouble() * 0.45;
            int[] end = branch(r, cxAt[i], baseY + i, czAt[i], a, len, rise, salt, rnd);
            if (rnd.nextDouble() < 0.8) {
                int[] e2 = branch(r, end[0], end[1], end[2], a + (rnd.nextDouble() - 0.5) * 1.8, Math.max(2, len / 2),
                        rise + 0.2, salt, rnd);
                burn(r, e2[0], e2[1], e2[2]);
            }
            burn(r, end[0], end[1], end[2]);
        }
    }

    /** Ast als lueckenlose Linie (Schritte nur entlang einer Achse); oben brennt er an vielen Stellen. */
    private static int[] branch(LimitedRegion r, int x, int y, int z, double a, int len, double rise, int salt, Random rnd) {
        double fx = x, fy = y, fz = z;
        int px = x, py = y, pz = z;
        for (int i = 0; i < len; i++) {
            fx += Math.cos(a);
            fz += Math.sin(a);
            fy += rise;
            int nx = (int) Math.round(fx), ny = (int) Math.round(fy), nz = (int) Math.round(fz);
            // in Einzelschritten hinlaufen, damit keine Diagonallucken entstehen
            while (px != nx || py != ny || pz != nz) {
                if (px != nx) px += Integer.signum(nx - px);
                else if (pz != nz) pz += Integer.signum(nz - pz);
                else py += Integer.signum(ny - py);
                set(r, px, py, pz, wood(px, py, pz, salt, false));
            }
            if (i > 0 && rnd.nextDouble() < 0.4) burn(r, px, py, pz);                 // „mehr Feuer“
        }
        return new int[]{px, py, pz};
    }
}
