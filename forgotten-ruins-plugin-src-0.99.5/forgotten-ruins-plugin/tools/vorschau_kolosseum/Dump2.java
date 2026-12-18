import de.patrick.forgottenruins.dimension.ColosseumBuilder;
import de.patrick.forgottenruins.dimension.terrain.HellShape;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Vorschau mit Hoellenlandschaft: Gelaende wie der Generator, Einebnen wie der Manager, Kolosseum, Wege. */
public final class Dump2 {
    public static void main(String[] a) throws Exception {
        long seed = a.length > 1 ? Long.parseLong(a[1]) : 4711L;
        HellShape h = new HellShape(seed, 300, 64, 120);
        int base = h.ground(0, 0);
        Map<Long, String> b = new HashMap<>(1 << 21);
        int X = 185, Z0 = -120, Z1 = 262;
        for (int x = -X; x <= X; x++) {
            for (int z = Z0; z <= Z1; z++) {
                int g = h.ground(x, z);
                boolean site = ColosseumBuilder.siteDistance(x, z) <= 1;
                String top = site ? "minecraft:netherrack" : switch (h.surface(x, z)) {
                    case NETHERRACK -> "minecraft:netherrack";
                    case BLACKSTONE -> "minecraft:blackstone";
                    case SOUL_SOIL -> "minecraft:soul_soil";
                    case MAGMA -> "minecraft:magma_block";
                    case BASALT -> "minecraft:basalt";
                };
                for (int y = g - 3; y < g; y++) b.put(key(x, y - base, z), "minecraft:netherrack");
                b.put(key(x, g - base, z), top);
                if (site) continue;
                if (h.lava(x, z) == 2) { b.put(key(x, g - base, z), "minecraft:lava"); continue; }
                int p = h.pillar(x, z);
                for (int y = 1; y <= p; y++) b.put(key(x, g + y - base, z), "minecraft:basalt");
                int f = p > 0 ? 0 : h.fire(x, z);
                if (f == 1) b.put(key(x, g + 1 - base, z), "minecraft:fire");
                if (f == 2) b.put(key(x, g + 1 - base, z), "minecraft:soul_lantern");
            }
        }
        ColosseumBuilder.Result r = ColosseumBuilder.build((x, y, z, m) -> put(b, x, y, z, m));
        ColosseumBuilder.outerPaths(h::ground, h.path::centerX, h.arrivalZ, (x, y, z, m) -> put(b, x, y - base, z, m));
        for (ColosseumBuilder.StatueSpot s : r.statues()) {
            for (int y = 3; y <= 5; y++) b.put(key((int) Math.floor(s.x()), y, (int) Math.floor(s.z())), "fr:statue");
        }
        for (int[] pl : new int[][]{{0, -16}, {0, 95}, {110, 0}, {13, 4}}) {
            int g = h.ground(pl[0], pl[1]) - base;
            if (pl[0] == 13) g = -2;
            b.put(key(pl[0], g + 1, pl[1]), "fr:player");
            b.put(key(pl[0], g + 2, pl[1]), "fr:player");
        }
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(a[0])))) {
            for (Map.Entry<Long, String> e : b.entrySet()) {
                long k = e.getKey();
                out.println(((int) (k >>> 40) - 512) + " " + ((int) ((k >>> 20) & 0xFFFFF) - 512) + " " + ((int) (k & 0xFFFFF) - 512) + " " + e.getValue());
            }
        }
        System.out.println(b.size() + " Bloecke, Ankunft z=" + h.arrivalZ + ", Boden " + base);
    }

    static void put(Map<Long, String> b, int x, int y, int z, String m) {
        if (m.equals("minecraft:air")) b.remove(key(x, y, z)); else b.put(key(x, y, z), m);
    }

    static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }
}
