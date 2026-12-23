package de.patrick.forgottenruins.codex;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Art;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Wandgemaelde als Portal-Hinweis (GE1/GE2, Prototyp 0.45).
 * <p>
 * Die Gemaelde sind eigene Gemaelde-Varianten aus dem mitgebrachten Datapack
 * ({@code data/forgotten_ruins/painting_variant/*.json}), das Bild kommt aus dem Ressourcenpaket
 * ({@code textures/painting/*.png}). Sie stehen nicht im Tag {@code minecraft:placeable}, erscheinen also nie
 * zufaellig beim Aufhaengen eines normalen Gemaeldes. Aufgehaengt im Kloster werden sie spaeter (GE3).
 */
public final class Paintings {

    public static final List<String> NAMES = List.of("himmelstor", "hoellentor");

    private Paintings() {
    }

    /** Gemaelde-Variante aus dem Datapack oder null, wenn es (noch) nicht geladen ist. */
    public static Art art(String name) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT).get(Key.key("forgotten_ruins", name));
    }

    /** Gemaelde-Item mit fester Variante; null, wenn es die Variante nicht gibt. */
    public static ItemStack item(String name) {
        Art art = art(name);
        if (art == null) return null;
        ItemStack s = ItemStack.of(Material.PAINTING);
        s.setData(DataComponentTypes.PAINTING_VARIANT, art);
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.painting." + name));
        return s;
    }
}
