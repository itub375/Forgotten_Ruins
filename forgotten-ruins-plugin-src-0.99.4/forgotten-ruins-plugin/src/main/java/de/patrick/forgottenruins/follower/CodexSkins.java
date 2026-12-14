package de.patrick.forgottenruins.follower;

import de.patrick.forgottenruins.codex.CodexManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * TP1b (0.77): Einbaende fuer den eigenen Codex im Stil der Anhaenger.
 * <ul>
 *   <li>Einband des Kreuzritters (weiss, rotes Kreuz) und Einband des Satanisten (schwarz, umgedrehtes rotes Kreuz).</li>
 *   <li>Zu haben auf Stufe 5 beim jeweiligen Anhaenger und in der Truhe des gegnerischen Mini-Bosses:
 *       Behemoth bringt den Einband des Kreuzritters, Michael den des Satanisten.</li>
 *   <li>Rechtsklick mit dem Einband: der eigene Codex traegt ihn ab jetzt (gilt fuer das Buch, wo es auch liegt).
 *       Ein neuer Einband ersetzt den alten.</li>
 * </ul>
 */
public final class CodexSkins implements Listener {

    private static NamespacedKey key;
    private final CodexManager codex;

    public CodexSkins(JavaPlugin plugin, CodexManager codex) {
        key = new NamespacedKey(plugin, "codex_skin");
        this.codex = codex;
    }

    /** Name des Einbands. */
    public static String name(FollowerKind k) {
        return k == FollowerKind.KREUZRITTER ? "Einband des Kreuzritters" : "Einband des Satanisten";
    }

    public static ItemStack item(FollowerKind k) {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", "codex_skin_" + k.id()));
        s.setData(DataComponentTypes.ITEM_NAME, Component.text(name(k)));
        s.setData(DataComponentTypes.RARITY, ItemRarity.EPIC);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        s.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("Rechtsklick: verziert deinen Codex.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Ein neuer Einband ersetzt den alten.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true))));
        if (key != null) s.editPersistentDataContainer(pdc -> pdc.set(key, PersistentDataType.STRING, k.id()));
        return s;
    }

    public static FollowerKind kindOf(ItemStack s) {
        if (key == null || s == null || s.isEmpty() || !s.hasItemMeta()) return null;
        return FollowerKind.byId(s.getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = event.getItem();
        FollowerKind k = kindOf(hand);
        if (k == null) return;
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (event.getHand() == EquipmentSlot.OFF_HAND && kindOf(p.getInventory().getItemInMainHand()) != null) return;
        if (this.codex == null || this.codex.store().failOpen()) return;
        if (!this.codex.hasCodex(p.getUniqueId())) {
            p.sendActionBar(Component.text("Du hast noch keinen Codex, den du verzieren könntest.", NamedTextColor.GRAY));
            return;
        }
        if (!this.codex.applySkin(p, k.id())) {
            p.sendActionBar(Component.text("Dein Codex trägt diesen Einband schon.", NamedTextColor.GRAY));
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        TextColor c = k == FollowerKind.KREUZRITTER ? TextColor.color(0xE6E3DA) : TextColor.color(0xC0161E);
        p.sendActionBar(Component.text("Dein Codex trägt jetzt den " + name(k) + ".", c));
        p.playSound(p.getLocation(), "minecraft:item.armor.equip_leather", SoundCategory.PLAYERS, 1f, 0.8f);
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1f, 0.9f);
        p.getWorld().spawnParticle(k == FollowerKind.KREUZRITTER ? Particle.END_ROD : Particle.SMALL_FLAME,
                p.getLocation().add(0, 1.2, 0), 20, 0.35, 0.5, 0.35, 0.02);
    }
}
