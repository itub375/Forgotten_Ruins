package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roadmap KL2: Bonusbeute fuer alle vier Bosse, zusaetzlich zu den einmaligen Belohnungen. Liegt bei jedem Sieg in der
 * Belohnungstruhe (auch wenn die Belohnungen schon vergeben sind). Grosse Bosse (Ophaniel, Satan) bekommen
 * deutlich mehr als die Mini-Bosse (Michael, Behemoth, ab Phase 3 bzw. 5). Werte: {@code bosses.bonus-loot}.
 */
public final class BonusLoot {

    public enum Tier {
        BIG, MINI;

        String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    private record Entry(Material material, String key, int min, int max) {}

    private static final List<Entry> BIG = List.of(
            new Entry(Material.NETHERITE_INGOT, "netherite-ingots", 2, 4),
            new Entry(Material.DIAMOND, "diamonds", 12, 20),
            new Entry(Material.EMERALD, "emeralds", 16, 32));
    private static final List<Entry> MINI = List.of(
            new Entry(Material.NETHERITE_INGOT, "netherite-ingots", 0, 1),
            new Entry(Material.DIAMOND, "diamonds", 4, 8),
            new Entry(Material.EMERALD, "emeralds", 6, 12));

    private BonusLoot() {}

    /** Bonusbeute in die Truhe legen; was nicht hineinpasst, faellt daneben. */
    public static void fill(Tier tier, Inventory inv) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Entry e : tier == Tier.BIG ? BIG : MINI) {
            int[] range = range("bosses.bonus-loot." + tier.key() + "." + e.key(), e.min(), e.max());
            int n = range[0] + (range[1] > range[0] ? r.nextInt(range[1] - range[0] + 1) : 0);
            while (n > 0) {
                int take = Math.min(n, e.material().getMaxStackSize());
                n -= take;
                for (ItemStack rest : inv.addItem(ItemStack.of(e.material(), take)).values()) drop(inv, rest);
            }
        }
    }

    private static void drop(Inventory inv, ItemStack rest) {
        Location l = inv.getLocation();
        if (l != null && l.getWorld() != null) l.getWorld().dropItemNaturally(l.clone().add(0.5, 1, 0.5), rest);
    }

    /** [min, max] aus einer Liste mit zwei Zahlen, eine einzelne Zahl gilt fuer beide. */
    private static int[] range(String path, int defMin, int defMax) {
        var c = BalanceFile.root();
        if (c.isList(path)) {
            List<?> l = c.getList(path);
            if (l != null && !l.isEmpty()) {
                int a = num(l.get(0), defMin), b = l.size() > 1 ? num(l.get(1), a) : a;
                return new int[] {Math.max(0, Math.min(a, b)), Math.max(0, Math.max(a, b))};
            }
        } else if (c.isInt(path)) {
            int v = Math.max(0, c.getInt(path, defMin));
            return new int[] {v, v};
        }
        return new int[] {defMin, defMax};
    }

    private static int num(Object o, int def) {
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
