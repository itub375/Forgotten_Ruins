package de.patrick.forgottenruins.item;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueKind;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Enchantable;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.PotionContents;
import io.papermc.paper.datacomponent.item.UseCooldown;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Die eigenen Gegenstaende. Alle sind Vanilla-Items mit eigenem Modell (Ressourcenpaket), Namen und einer
 * Markierung in den Item-Daten ({@code forgotten_ruins:item}), an der das Plugin sie erkennt.
 */
public final class CustomItems {

    public enum Type {
        DECAY_POTION, ANGEL_SWORD, DEVIL_AXE, HOLY_BELL, TROPHY,
        /** Belohnungen der Bosse (Phase 6.7); welche genau, steht in {@link #keyReward}. */
        REWARD,
        /** Codex (Phase 6.1): an einen Spieler gebunden, entsteht nur ueber {@code CodexBook}. */
        CODEX,
        /** CO2 (0.44): Seite fuer den Codex, welche genau, steht in {@code codex_page}. Tauschbar. */
        CODEX_PAGE,
        /** KO6 (0.44): Platzhalter-Buch auf einem Pult im Scriptorium; wird beim Nehmen zur Codex-Seite. */
        SCRIPTORIUM_PAGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Farbe des Zerfallstranks: aschiges Grau-Braun. */
    public static final Color DECAY_COLOR = Color.fromRGB(0x6E, 0x62, 0x55);
    /** Abklingzeit-Gruppen der Totems (graue Ueberblendung im Inventar), je Figur eigene. */
    public static final Key ANGEL_TOTEM_GROUP = Key.key("forgotten_ruins", "angel_totem");
    public static final Key DEVIL_TOTEM_GROUP = Key.key("forgotten_ruins", "devil_totem");
    /** Verzauberbarkeit wie Eisenwerkzeug. */
    public static final int WEAPON_ENCHANTABILITY = 14;

    public final NamespacedKey keyItem, keyKind, keyVariant, keyWeathered, keyUses, keyId, keyVersion, keyReward;
    private final NamespacedKey keyAxeDamage, keyAxeSpeed;
    private final Balance balance;

    public CustomItems(JavaPlugin plugin, Balance balance) {
        this.balance = balance;
        this.keyItem = new NamespacedKey(plugin, "item");
        this.keyKind = new NamespacedKey(plugin, "item_kind");
        this.keyVariant = new NamespacedKey(plugin, "item_variant");
        this.keyWeathered = new NamespacedKey(plugin, "item_weathered");
        this.keyUses = new NamespacedKey(plugin, "item_uses");
        this.keyId = new NamespacedKey(plugin, "item_id");
        this.keyVersion = new NamespacedKey(plugin, "item_version");
        this.keyReward = new NamespacedKey(plugin, "item_reward");
        // Vanilla-Schluessel: dann zeigt der Tooltip "9 Angriffsschaden" wie bei normalen Waffen
        this.keyAxeDamage = NamespacedKey.minecraft("base_attack_damage");
        this.keyAxeSpeed = NamespacedKey.minecraft("base_attack_speed");
    }

    // =====================================================================
    // Erkennen
    // =====================================================================

    public Type typeOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        PersistentDataContainerView pdc = stack.getPersistentDataContainer();
        String id = pdc.get(this.keyItem, PersistentDataType.STRING);
        if (id == null) return null;
        try {
            return Type.valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean is(ItemStack stack, Type type) {
        return typeOf(stack) == type;
    }

    /** Keule des Satans (Phase 6.7): darf wie Engelsschwert und Teufelsaxt verzaubert werden. */
    public boolean isRewardSword(ItemStack stack) {
        return is(stack, Type.REWARD) && "sword".equals(stack.getPersistentDataContainer().get(this.keyReward, PersistentDataType.STRING));
    }

    /**
     * BL7/BL8: Elytra oder Helm mit dem Skin einer Belohnung (Schwingen, Schaedel). Verhaelt sich am Amboss und am
     * Zaubertisch wie das normale Item, bleibt aber die einzigartige Belohnung. Ein Skin selbst ist Papier.
     */
    public boolean isSkinnedReward(ItemStack stack) {
        if (!is(stack, Type.REWARD) || stack.getType() == org.bukkit.Material.PAPER) return false;
        String r = stack.getPersistentDataContainer().get(this.keyReward, PersistentDataType.STRING);
        return "wings".equals(r) || "skull".equals(r);
    }

    /** Verzauberbare eigene Waffe: Engelsschwert, Teufelsaxt, Keule des Satans. */
    public boolean isEnchantableWeapon(ItemStack stack) {
        Type t = typeOf(stack);
        return t == Type.ANGEL_SWORD || t == Type.DEVIL_AXE || isRewardSword(stack);
    }

    /** Trophaee: Figur, Variante, verwahrlost, verbleibende Ladungen. Null, wenn es keine ist. */
    public record TrophyData(StatueKind kind, int variant, boolean weathered, int uses) {}

    /** Ladungen eines neuen Totems. */
    public int defaultUses() {
        return this.balance.totemUses;
    }

    public static Key totemGroup(StatueKind kind) {
        return kind == StatueKind.TEUFEL ? DEVIL_TOTEM_GROUP : ANGEL_TOTEM_GROUP;
    }

    public TrophyData trophyData(ItemStack stack) {
        if (!is(stack, Type.TROPHY)) return null;
        PersistentDataContainerView pdc = stack.getPersistentDataContainer();
        StatueKind kind;
        try {
            kind = StatueKind.byId(pdc.getOrDefault(this.keyKind, PersistentDataType.STRING, "engel"));
        } catch (IllegalArgumentException e) {
            kind = StatueKind.ENGEL;
        }
        return new TrophyData(kind, pdc.getOrDefault(this.keyVariant, PersistentDataType.INTEGER, 0),
                pdc.getOrDefault(this.keyWeathered, PersistentDataType.BOOLEAN, false),
                pdc.getOrDefault(this.keyUses, PersistentDataType.INTEGER, this.balance.totemUses));
    }

    // =====================================================================
    // Erzeugen
    // =====================================================================

    public ItemStack create(Type type) {
        return switch (type) {
            case DECAY_POTION -> decayPotion();
            case ANGEL_SWORD -> angelSword();
            case DEVIL_AXE -> devilAxe();
            case HOLY_BELL -> holyBell();
            case TROPHY -> trophy(StatueKind.ENGEL, 0, false);
            case REWARD -> throw new IllegalArgumentException("Belohnungen entstehen nur über RewardItems");
            case CODEX -> throw new IllegalArgumentException("Der Codex entsteht nur über CodexBook");
            case CODEX_PAGE, SCRIPTORIUM_PAGE -> throw new IllegalArgumentException("Codex-Seiten entstehen nur über PageItems");
        };
    }

    /** Wurftrank des Zerfalls: ein Vanilla-Wurftrank ohne Effekte, eigene Farbe. Die Wirkung macht das Plugin. */
    public ItemStack decayPotion() {
        ItemStack s = ItemStack.of(Material.SPLASH_POTION);
        s.setData(DataComponentTypes.POTION_CONTENTS, PotionContents.potionContents().customColor(DECAY_COLOR).build());
        // Traenke holen ihren Namen aus dem Trankinhalt; nur custom_name ueberschreibt das.
        s.setData(DataComponentTypes.CUSTOM_NAME, Component.translatable("item.forgotten_ruins.decay_potion")
                .color(TextColor.color(0xB7A58F)).decoration(TextDecoration.ITALIC, false));
        s.setData(DataComponentTypes.RARITY, ItemRarity.UNCOMMON);
        mark(s, Type.DECAY_POTION);
        return s;
    }

    /** Stumpfes Schwert des Engels: 7 Schaden, Angriffsgeschwindigkeit 1, doppelt gegen Monster, halb gegen friedliche Wesen. */
    public ItemStack angelSword() {
        ItemStack s = ItemStack.of(Material.IRON_SWORD);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", "angel_sword"));
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.angel_sword"));
        s.setData(DataComponentTypes.RARITY, ItemRarity.RARE);
        mark(s, Type.ANGEL_SWORD);
        upgradeWeapon(s);
        return s;
    }

    /** Leichte Axt des Teufels: 9 Schaden, etwas schneller als eine Eisenaxt, setzt in Brand. */
    public ItemStack devilAxe() {
        ItemStack s = ItemStack.of(Material.IRON_AXE);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", "devil_axe"));
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.devil_axe"));
        s.setData(DataComponentTypes.RARITY, ItemRarity.RARE);
        mark(s, Type.DEVIL_AXE);
        upgradeWeapon(s);
        return s;
    }

    /**
     * Werte, Verzauberbarkeit und Text von Schwert und Axt auf den aktuellen Stand bringen (auch fuer Exemplare
     * aus aelteren Versionen, die noch "nicht verzauberbar" waren). Verzauberungen und Haltbarkeit bleiben.
     * @return true, wenn sich etwas geaendert hat
     */
    public boolean upgradeWeapon(ItemStack s) {
        Type type = typeOf(s);
        if (type != Type.ANGEL_SWORD && type != Type.DEVIL_AXE) return false;
        int version = s.getPersistentDataContainer().getOrDefault(this.keyVersion, PersistentDataType.INTEGER, 0);
        if (version >= WEAPON_VERSION) return false;
        s.setData(DataComponentTypes.ENCHANTABLE, Enchantable.enchantable(WEAPON_ENCHANTABILITY));
        if (type == Type.ANGEL_SWORD) {
            s.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes()
                    .addModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(this.keyAxeDamage, this.balance.angelSwordDamage - 1.0,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                    .addModifier(Attribute.ATTACK_SPEED, new AttributeModifier(this.keyAxeSpeed, this.balance.angelSwordSpeed - 4.0,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                    .build());
        } else {
            s.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes()
                    .addModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(this.keyAxeDamage, 8.0,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                    .addModifier(Attribute.ATTACK_SPEED, new AttributeModifier(this.keyAxeSpeed, -3.0,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                    .build());
        }
        clearLore(s);                                               // G4: keine Erklaertexte mehr
        s.editPersistentDataContainer(pdc -> pdc.set(this.keyVersion, PersistentDataType.INTEGER, WEAPON_VERSION));
        return true;
    }

    /** Stand der Waffen-Werte (in keyVersion der Waffe gespeichert). Erhoehen, wenn sich Werte oder Text aendern. */
    private static final int WEAPON_VERSION = 3;

    /** Heilige Glocke: einmal benutzbar, eine Zeit lang sinkt das Leben nicht unter 1. */
    public ItemStack holyBell() {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", "holy_bell"));
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.holy_bell"));
        s.setData(DataComponentTypes.RARITY, ItemRarity.EPIC);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        s.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        mark(s, Type.HOLY_BELL);
        return s;
    }

    /** Statuen-Trophaee mit vollen Ladungen. */
    public ItemStack trophy(StatueKind kind, int variant, boolean weathered) {
        return trophy(kind, variant, weathered, this.balance.totemUses);
    }

    /**
     * Statuen-Trophaee: Deko zum Aufstellen und Totem in einer der beiden Haende.
     * Engel: einmal kein Fallschaden (danach Abklingzeit, solange nur weniger), Teufel: Feuerresistenz bei Feuer/Lava.
     */
    public ItemStack trophy(StatueKind kind, int variant, boolean weathered, int uses) {
        ItemStack s = ItemStack.of(Material.PAPER);
        int model = variant;                                              // 0.40: Behemoth hat sein eigenes Bild (teufel_v10)
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins",
                "trophy/" + kind.id() + "_v" + model + (weathered ? "_w" : "")));
        // NA1: „Engelsstatue Uriel“, „Teufelsstatue Aym“
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.trophy." + kind.id())
                .append(Component.text(" " + de.patrick.forgottenruins.statue.Figures.name(kind, variant))));
        s.setData(DataComponentTypes.RARITY, variant == de.patrick.forgottenruins.statue.Figures.MINI_BOSS ? ItemRarity.EPIC : ItemRarity.RARE);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        boolean devil = kind == StatueKind.TEUFEL;
        int cdTicks = devil ? this.balance.devilTotemCooldownTicks : this.balance.angelTotemCooldownTicks;
        s.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(Math.max(1, cdTicks / 20f))
                .cooldownGroup(totemGroup(kind)).build());
        // G4: keine Erklaertexte. Die verbleibenden Ladungen zeigt der Haltbarkeitsbalken (wie bei Werkzeugen).
        applyCharges(s, uses);
        mark(s, Type.TROPHY);
        s.editPersistentDataContainer(pdc -> {
            pdc.set(this.keyKind, PersistentDataType.STRING, kind.id());
            pdc.set(this.keyVariant, PersistentDataType.INTEGER, variant);
            pdc.set(this.keyWeathered, PersistentDataType.BOOLEAN, weathered);
            pdc.set(this.keyUses, PersistentDataType.INTEGER, uses);
            pdc.set(this.keyId, PersistentDataType.STRING, java.util.UUID.randomUUID().toString());
        });
        return s;
    }

    /** Markierung setzen (auch fuer die Belohnungen aus Phase 6.7). */
    public void mark(ItemStack s, Type type) {
        s.editPersistentDataContainer(pdc -> pdc.set(this.keyItem, PersistentDataType.STRING, type.id()));
    }

    /**
     * Frueher: graue Beschreibungszeilen. Seit Roadmap G4 gibt es keine Erklaertexte mehr an den Gegenstaenden
     * (Minecraft-typisch); der Aufruf entfernt nur noch eine vorhandene Beschreibung.
     */
    public static void lore(ItemStack s, Component... lines) {
        clearLore(s);
    }

    /** Beschreibung (Lore) entfernen. */
    public static boolean clearLore(ItemStack s) {
        if (s == null || !s.hasData(DataComponentTypes.LORE)) return false;
        s.resetData(DataComponentTypes.LORE);
        return true;
    }

    /** Ladungen einer Trophaee als Haltbarkeitsbalken (voll = kein Balken). */
    private void applyCharges(ItemStack s, int uses) {
        int max = Math.max(1, this.balance.totemUses);
        s.setData(DataComponentTypes.MAX_DAMAGE, max);
        s.setData(DataComponentTypes.DAMAGE, Math.max(0, Math.min(max - 1, max - uses)));
    }

    /**
     * Eigene Gegenstaende aus aelteren Versionen auf den aktuellen Stand bringen: Beschreibung weg (G4), Trophaeen mit
     * Ladungsbalken, Schwert und Axt mit aktuellen Werten. Belohnungen behalten ihre Werte, verlieren nur den Text.
     * @return true, wenn sich etwas geaendert hat
     */
    public boolean refresh(ItemStack s) {
        Type t = typeOf(s);
        if (t == null) return false;
        boolean changed = upgradeWeapon(s);
        if (clearLore(s)) changed = true;
        if (t == Type.TROPHY && !s.hasData(DataComponentTypes.MAX_DAMAGE)) {
            TrophyData d = trophyData(s);
            applyCharges(s, d.uses());
            changed = true;
        }
        return changed;
    }
}
