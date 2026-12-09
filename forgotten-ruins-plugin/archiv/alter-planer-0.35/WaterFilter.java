package de.patrick.forgottenruins.site;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.AsyncStructureSpawnEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.util.BoundingBox;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keine Kirche und kein Altar am Wasser: Liegt in der Naehe (Strukturflaeche plus Rand) ein Fluss, Meer, Strand oder
 * Sumpf, wird der Ort nicht gebaut. Minecraft setzt solche Strukturen sonst auf die Wasseroberflaeche oder halb in
 * einen See.
 * <p>
 * Das Ereignis kommt einmal pro Chunk, den die Struktur beruehrt, und auf einem Weltgenerierungs-Thread. Die
 * Entscheidung haengt nur von den Biomen ab (aus dem Weltgenerator, nicht aus geladenen Chunks) und ist deshalb fuer
 * alle Chunks derselben Struktur gleich: Entweder entsteht der ganze Ort oder gar nichts.
 */
public final class WaterFilter implements Listener {

    private static final Key CHURCH = SiteType.CHURCH.structure, SHRINE = SiteType.SHRINE.structure,
            GRAVEYARD = SiteType.GRAVEYARD.structure, MONASTERY = SiteType.MONASTERY.structure;
    private static final int STEP = 4;

    /** Bereits entschiedene Strukturen (Schluessel: Welt + Bounding-Box). */
    private final Map<String, Boolean> decided = new ConcurrentHashMap<>();
    /** S3: Abstand zum Wasser um die Strukturflaeche (config.yml, structures.water-margin-*). */
    private final int churchMargin, otherMargin;

    public WaterFilter() {
        this(24, 16);
    }

    public WaterFilter(int churchMargin, int otherMargin) {
        this.churchMargin = Math.max(0, churchMargin);
        this.otherMargin = Math.max(0, otherMargin);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(AsyncStructureSpawnEvent event) {
        NamespacedKey key = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getKey(event.getStructure());
        if (key == null) return;
        int margin;
        if (key.equals(CHURCH) || key.equals(MONASTERY)) margin = this.churchMargin;
        else if (key.equals(SHRINE) || key.equals(GRAVEYARD)) margin = this.otherMargin;
        else return;
        BoundingBox box = event.getBoundingBox();
        String id = event.getWorld().getUID() + ":" + box;
        boolean wet = this.decided.computeIfAbsent(id, k -> nearWater(event.getWorld().vanillaBiomeProvider(), event.getWorld(), box, margin));
        if (this.decided.size() > 4096) this.decided.clear();
        if (wet) event.setCancelled(true);
    }

    private static boolean nearWater(BiomeProvider biomes, org.bukkit.generator.WorldInfo world, BoundingBox box, int margin) {
        for (int x = (int) box.getMinX() - margin; x <= (int) box.getMaxX() + margin; x += STEP) {
            for (int z = (int) box.getMinZ() - margin; z <= (int) box.getMaxZ() + margin; z += STEP) {
                // Biome sind dreidimensional: knapp unter, auf und ueber Meereshoehe pruefen
                for (int y : new int[] {56, 63, 70}) if (isWet(biomes.getBiome(world, x, y, z))) return true;
            }
        }
        return false;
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
