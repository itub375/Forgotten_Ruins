package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.item.CustomItems;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Codex-Seiten als Gegenstand (CO2, 0.44).
 * <p>
 * Eine Seite ist Papier mit eigenem Modell und gehoert niemandem: Man kann sie doppelt finden, tauschen und mit
 * Rechtsklick ins eigene Buch eintragen. Welche Seite es ist, steht in {@code codex_page}. Gleiche Seiten stapeln.
 * Dazu gibt es das Platzhalter-Buch fuer die Pulte im Scriptorium (KO6), das beim Nehmen zu einer Seite wird.
 */
public final class PageItems {

    private final CustomItems items;
    public final NamespacedKey keyPage;

    public PageItems(JavaPlugin plugin, CustomItems items) {
        this.items = items;
        this.keyPage = new NamespacedKey(plugin, "codex_page");
    }

    /** Seite als Item: Name „Codex-Seite: Titel“, darunter nur die Kapitelnummer. */
    public ItemStack create(CodexPages.Page page) {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", model(page)));
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.codex_page", page.title().get()));
        s.setData(DataComponentTypes.RARITY, ItemRarity.UNCOMMON);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 16);
        s.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.translatable("codex.forgotten_ruins.chapter.number", Component.text(page.chapter().number()))
                        .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))));
        this.items.mark(s, CustomItems.Type.CODEX_PAGE);
        s.editPersistentDataContainer(pdc -> pdc.set(this.keyPage, PersistentDataType.STRING, page.id()));
        return s;
    }

    /** Kapitel 1 neutral, 2–4 hell (Oberwelt), 5–7 verkohlt (Nether). */
    private static String model(CodexPages.Page page) {
        int c = page.chapter().number();
        if (c >= 5) return "codex_page_hell";
        if (c >= 2) return "codex_page_heaven";
        return "codex_page";
    }

    public boolean isPage(ItemStack s) {
        return this.items.is(s, CustomItems.Type.CODEX_PAGE);
    }

    /** Welche Seite dieses Item ist, sonst null. */
    public CodexPages.Page pageOf(ItemStack s) {
        if (!isPage(s)) return null;
        String id = s.getPersistentDataContainer().get(this.keyPage, PersistentDataType.STRING);
        return id == null ? null : CodexPages.byId(id);
    }

    /** KO6: Buch auf dem Pult. Welche Seite es wird, entscheidet sich erst beim Nehmen. */
    public ItemStack lecternBook() {
        ItemStack s = ItemStack.of(Material.WRITABLE_BOOK);
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.codex_page.unknown"));
        s.setData(DataComponentTypes.RARITY, ItemRarity.UNCOMMON);
        this.items.mark(s, CustomItems.Type.SCRIPTORIUM_PAGE);
        return s;
    }

    public boolean isLecternBook(ItemStack s) {
        return this.items.is(s, CustomItems.Type.SCRIPTORIUM_PAGE);
    }
}
