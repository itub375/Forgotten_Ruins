package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * AR7 (0.61): Codex nachbauen. Werkbank, eine Reihe: Engelsstatue · Buch · Teufelsstatue (gespiegelt geht auch).
 * <ul>
 *   <li>Statuen = Trophaeen (Engel- bzw. Teufelsfigur, egal welche, auch verwahrlost). Buch = normales Buch.</li>
 *   <li>Das neue Buch bekommt eine neue Kennung, das alte zerfaellt, wo immer es gerade ist.</li>
 *   <li>Alle Seiten sind weg (samt den Seiten-Erfolgen im Reiter „Codex“), erledigte Aufgaben bleiben.</li>
 * </ul>
 * Das Ergebnisfeld zeigt nur eine Vorschau; beim Herausnehmen werden die Zutaten von Hand verbraucht und das echte
 * Buch geht ins Inventar.
 */
public final class CodexRecipe implements Listener {

    private static final TextColor GOLD = TextColor.color(0xC9A227);

    private final CodexManager codex;
    private final CustomItems items;
    private final NamespacedKey key;

    public CodexRecipe(JavaPlugin plugin, CodexManager codex, CustomItems items) {
        this.codex = codex;
        this.items = items;
        this.key = new NamespacedKey(plugin, "codex_rebuild");
    }

    /** Rezept anmelden. Trophaeen sind technisch Papier; was wirklich passt, prueft {@link #onPrepare}. */
    public void register() {
        Bukkit.removeRecipe(this.key, false);
        ShapedRecipe r = new ShapedRecipe(this.key, preview(null));
        r.shape("ABC");
        r.setIngredient('A', Material.PAPER);
        r.setIngredient('B', Material.BOOK);
        r.setIngredient('C', Material.PAPER);
        Bukkit.addRecipe(r, true);
    }

    public void unregister() {
        Bukkit.removeRecipe(this.key, true);
    }

    private boolean ours(Recipe r) {
        return r instanceof Keyed k && k.getKey().equals(this.key);
    }

    /** Nach dem Item-Schutz (HIGH): bei passender Reihe Vorschau zeigen, sonst nichts. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent event) {
        if (!ours(event.getRecipe())) return;
        CraftingInventory inv = event.getInventory();
        Player p = event.getView().getPlayer() instanceof Player pl ? pl : null;
        inv.setResult(valid(inv.getMatrix()) && p != null ? preview(p) : null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(CraftItemEvent event) {
        if (!ours(event.getRecipe())) return;
        event.setCancelled(true);                                          // Ergebnis nie als Item herausgeben
        if (!(event.getWhoClicked() instanceof Player p)) return;
        CraftingInventory inv = event.getInventory();
        ItemStack[] matrix = inv.getMatrix();
        if (!valid(matrix)) {
            inv.setResult(null);
            return;
        }
        if (this.codex.store().failOpen()) return;                          // codex.json kaputt: nichts anfassen
        for (int i = 0; i < matrix.length; i++) {                           // je Feld eins verbrauchen (nur ein Buch)
            ItemStack s = matrix[i];
            if (s == null || s.isEmpty()) continue;
            s.setAmount(s.getAmount() - 1);
            matrix[i] = s.getAmount() <= 0 ? null : s;
        }
        inv.setMatrix(matrix);
        this.codex.rebuild(p);
        p.closeInventory();
        p.sendMessage(Component.translatable("message.forgotten_ruins.codex.rebuilt",
                "Ein neuer Codex ist entstanden. Der alte zerfällt, seine Seiten sind verloren. Deine Aufgaben bleiben.")
                .color(GOLD));
        p.playSound(p.getLocation(), "minecraft:block.enchantment_table.use", SoundCategory.PLAYERS, 0.8f, 0.6f);
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 0.8f);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 40, 0.4, 0.6, 0.4, 0.8);
    }

    /** Genau drei Felder in einer Reihe nebeneinander: Engel, Buch, Teufel (oder gespiegelt). */
    private boolean valid(ItemStack[] m) {
        if (m == null || m.length != 9) return false;
        int first = -1, count = 0;
        for (int i = 0; i < 9; i++) {
            if (m[i] == null || m[i].isEmpty()) continue;
            if (first < 0) first = i;
            count++;
        }
        if (count != 3 || first % 3 != 0) return false;                    // ganze Reihe, links beginnend
        ItemStack a = m[first], b = m[first + 1], c = m[first + 2];
        if (b == null || b.getType() != Material.BOOK || this.items.typeOf(b) != null) return false;
        StatueKind ka = kind(a), kc = kind(c);
        return ka != null && kc != null && ka != kc;
    }

    private StatueKind kind(ItemStack s) {
        CustomItems.TrophyData d = this.items.trophyData(s);
        return d == null ? null : d.kind();
    }

    /** Vorschau im Ergebnisfeld (ungueltige Kennung, kann nie herausgenommen werden). */
    private ItemStack preview(Player p) {
        UUID owner = p == null ? new UUID(0, 0) : p.getUniqueId();
        String name = p == null ? "?" : p.getName();
        return this.codex.book().create(owner, name, "preview");
    }
}
