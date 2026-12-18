package de.patrick.forgottenruins.site;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;

/**
 * Wasser-Biome erkennen, ohne Chunks zu laden: fuer die Platzwahl der Oberwelt-Orte ({@link OverworldPlanner}) und
 * fuer die Tore (S3). Bis 0.35 hielt diese Klasse ausserdem die Datapack-Strukturen vom Wasser fern, solange der
 * Weltgenerator sie noch selbst bauen durfte (alter Stand: {@code archiv/alter-planer-0.35/}).
 */
public final class WaterFilter {

    private WaterFilter() {
    }

    /** Wasser-Biom: Meer, Fluss, Strand, Kueste, Sumpf (auch Mangroven). */
    public static boolean isWet(Biome b) {
        String k = b.getKey().getKey();
        return k.contains("ocean") || k.contains("river") || k.contains("beach") || k.contains("shore") || k.contains("swamp");
    }

    /** S3 fuer die Tore: liegt im Umkreis (Bloecke) um x/z ein Wasser-Biom? Laedt keine Chunks. */
    public static boolean nearWater(org.bukkit.World w, int cx, int cz, int radius) {
        BiomeProvider biomes = w.vanillaBiomeProvider();
        for (int x = cx - radius; x <= cx + radius; x += 8) {
            for (int z = cz - radius; z <= cz + radius; z += 8) {
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > radius * radius) continue;
                for (int y : new int[] {56, 63, 70}) if (isWet(biomes.getBiome(w, x, y, z))) return true;
            }
        }
        return false;
    }
}
