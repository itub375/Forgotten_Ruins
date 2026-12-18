package de.patrick.forgottenruins.gate;

import de.patrick.forgottenruins.dimension.DimensionKind;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * TP7 (0.74): eigene Sockel-Bloecke an beiden Toren, wie Buesten-Sockel, Name direkt im Feld (statt Schild).
 * <p>
 * Der echte Block ist eine Barriere (fest, anklickbar, unsichtbar); sichtbar ist ein Item-Display mit dem Modell
 * {@code forgotten_ruins:sockel/<himmel|hoelle>_<Sockel>[_lit]} aus dem Ressourcenpaket. Steht eine Statue darauf (oder
 * ist das Tor offen), zeigt er die leuchtende Fassung und leuchtet voll. Die Displays sind dauerhaft (markiert per PDC)
 * und werden von {@link #sync} alle 2 s geprueft: fehlt eins, wird es gesetzt, falsche Fassung wird getauscht.
 */
final class GateSockets {

    static final NamespacedKey KEY = new NamespacedKey("forgotten_ruins", "gate_socket");

    private GateSockets() {
    }

    static String modelId(DimensionKind kind, int slot, boolean lit) {
        return "sockel/" + (kind == DimensionKind.HEAVEN ? "himmel" : "hoelle") + "_" + slot + (lit ? "_lit" : "");
    }

    /** Alle Sockel eines gebauten Tors passend halten (nur geladene Chunks). */
    static void sync(DimensionKind kind, World w, GateData d) {
        if (w == null || !d.built || d.slots == null) return;
        int[][] peds = GateBuilder.layout(kind).pedestals();
        for (int i = 0; i < peds.length && i < d.slots.length; i++) {
            int x = d.x + peds[i][0], y = d.y + peds[i][1], z = d.z + peds[i][2];
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = w.getBlockAt(x, y, z);
            if (b.getType() != Material.BARRIER) b.setType(Material.BARRIER, false);     // alte Sockelbloecke ersetzen
            boolean lit = d.open || d.slots[i] >= 0;
            place(kind, w, x, y, z, i, lit);
        }
    }

    /** Display eines Sockels setzen oder auf die richtige Fassung bringen. */
    static void place(DimensionKind kind, World w, int x, int y, int z, int slot, boolean lit) {
        Location at = new Location(w, x + 0.5, y + 0.5, z + 0.5);
        String want = modelId(kind, slot, lit);
        ItemDisplay found = null;
        for (ItemDisplay e : w.getNearbyEntitiesByType(ItemDisplay.class, at, 0.4)) {
            String tag = e.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
            if (tag == null) continue;
            if (found == null) found = e;
            else e.remove();                                                    // doppelt: weg
        }
        if (found != null) {
            if (want.equals(found.getPersistentDataContainer().get(KEY, PersistentDataType.STRING))) return;
            found.setItemStack(stack(want));
            found.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, want);
            found.setBrightness(lit ? new Display.Brightness(15, 15) : null);
            return;
        }
        at.setYaw(GateBuilder.pedestalYaw(kind, slot));
        at.setPitch(0);
        w.spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(true);
            e.setItemStack(stack(want));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(2.0f);
            // Der Item-Display-Renderer dreht Items um 180 Grad um die Hochachse: zurueckdrehen, damit der Name zur
            // Blickrichtung der Statue (zur Mitte) zeigt.
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.PI),
                    new Vector3f(1.0f, 1.0f, 1.0f), new Quaternionf()));
            if (lit) e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, want);
        });
    }

    private static ItemStack stack(String model) {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", model));
        return s;
    }

    /** Displays eines Tors entfernen (z. B. beim Neubau an anderer Stelle). */
    static void removeAround(World w, int x, int y, int z) {
        Location at = new Location(w, x + 0.5, y + 0.5, z + 0.5);
        for (ItemDisplay e : w.getNearbyEntitiesByType(ItemDisplay.class, at, 0.4)) {
            if (e.getPersistentDataContainer().has(KEY, PersistentDataType.STRING)) e.remove();
        }
    }
}
