import de.patrick.forgottenruins.dimension.ColosseumBuilder;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Vorschau: baut das Kolosseum, legt Hoellenboden und Platzhalter (Satan, Spieler, Statuen) dazu, schreibt Bloecke. */
public final class Dump {
    public static void main(String[] args) throws IOException {
        Map<Long, String> blocks = new HashMap<>(1 << 20);
        // Hoellenboden
        for (int x = -112; x <= 112; x++) {
            for (int z = -112; z <= 112; z++) {
                int h = (int) ((x * 73856093L ^ z * 19349663L) >>> 3 & 31);
                blocks.put(key(x, 0, z), h == 0 ? "minecraft:magma_block" : h < 4 ? "minecraft:blackstone" : h < 7 ? "minecraft:soul_soil" : "minecraft:netherrack");
            }
        }
        ColosseumBuilder.Result r = ColosseumBuilder.build((x, y, z, m) -> {
            if (m.equals("minecraft:air")) blocks.remove(key(x, y, z)); else blocks.put(key(x, y, z), m);
        });
        // Boden unter dem Lavaloch nicht noetig; Platzhalter:
        for (ColosseumBuilder.StatueSpot s : r.statues()) {
            int x = (int) Math.floor(s.x()), z = (int) Math.floor(s.z());
            for (int y = 3; y <= 5; y++) blocks.put(key(x, y, z), "fr:statue");
        }
        int sx = r.throneSeat()[0], sy = r.throneSeat()[1], sz = r.throneSeat()[2];   // Sitzmitte, Arena liegt in +z
        // sitzender Satan (7-8 Bloecke stehend): Unterschenkel vor dem Sitz, Oberschenkel, Rumpf, Kopf, Hoerner
        for (int s = -1; s <= 1; s += 2) {
            blocks.put(key(sx + s, sy - 1, sz + 3), "fr:satan");
            blocks.put(key(sx + s, sy, sz + 3), "fr:satan");
            for (int dz = 0; dz <= 3; dz++) blocks.put(key(sx + s, sy + 1, sz + dz), "fr:satan");
            for (int dz = -1; dz <= 2; dz++) blocks.put(key(sx + 3 * s, sy + 3, sz + dz), "fr:satan");
            blocks.put(key(sx + 2 * s, sy + 4, sz - 1), "fr:satan");
            blocks.put(key(sx + s, sy + 7, sz - 1), "fr:horn");
            blocks.put(key(sx + 2 * s, sy + 6, sz - 1), "fr:horn");
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = sy + 1; y <= sy + 4; y++) blocks.put(key(sx + dx, y, sz - 1), "fr:satan");
            for (int y = sy + 5; y <= sy + 6; y++) blocks.put(key(sx + dx, y, sz - 1), "fr:satanhead");
        }
        // Spieler als Massstab
        int[][] players = {{0, -12}, {6, 14}, {0, 60}, {22, 47}};
        for (int[] pl : players) {
            blocks.put(key(pl[0], 1, pl[1]), "fr:player");
            blocks.put(key(pl[0], 2, pl[1]), "fr:player");
        }
        Map<String, Integer> count = new TreeMap<>();
        try (BufferedWriter w = Files.newBufferedWriter(Path.of(args[0])); PrintWriter out = new PrintWriter(w)) {
            for (Map.Entry<Long, String> e : blocks.entrySet()) {
                long k = e.getKey();
                out.println(((int) (k >>> 40) - 512) + " " + ((int) ((k >>> 20) & 0xFFFFF) - 512) + " " + ((int) (k & 0xFFFFF) - 512) + " " + e.getValue());
                count.merge(e.getValue().replaceAll("\\[.*", ""), 1, Integer::sum);
            }
        }
        System.out.println(blocks.size() + " Bloecke, " + r.statues().size() + " Statuen, " + r.gateCells().size() + " Torzellen");
        count.forEach((k, v) -> System.out.println("  " + k + " " + v));
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }
}
