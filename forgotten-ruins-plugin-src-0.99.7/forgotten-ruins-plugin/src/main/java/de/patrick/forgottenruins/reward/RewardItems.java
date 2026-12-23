package de.patrick.forgottenruins.reward;

import de.patrick.forgottenruins.item.CustomItems;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Enchantable;
import io.papermc.paper.datacomponent.item.Equippable;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.UseCooldown;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/**
 * Erzeugt und erkennt die sechs Belohnungen. Alle tragen die Markierung {@code item = reward}, die Art
 * ({@code item_reward}) und ihre Kennung ({@code item_id}), an der das Register Echtheit und Kopien erkennt.
 */
public final class RewardItems {

    /** Flugbild der Schwingen ({@code assets/forgotten_ruins/equipment/ophanim_wings.json}). */
    public static final Key WINGS_ASSET = Key.key("forgotten_ruins", "ophanim_wings");
    public static final Key EYE_GROUP = Key.key("forgotten_ruins", "ophanim_eye");
    public static final Key SWORD_GROUP = Key.key("forgotten_ruins", "satan_sword");

    private static final TextColor GOLD = TextColor.color(0xFFD86E);
    private static final TextColor EMBER = TextColor.color(0xE0452B);

    private final CustomItems items;
    private final RewardConfig cfg;
    private final NamespacedKey keyDamage, keySpeed;

    public RewardItems(CustomItems items, RewardConfig cfg) {
        this.items = items;
        this.cfg = cfg;
        this.keyDamage = NamespacedKey.minecraft("base_attack_damage");
        this.keySpeed = NamespacedKey.minecraft("base_attack_speed");
    }

    public CustomItems items() {
        return this.items;
    }

    // =====================================================================
    // Erkennen
    // =====================================================================

    /** Art der Belohnung, null wenn es keine ist. */
    public RewardType typeOf(ItemStack s) {
        if (!this.items.is(s, CustomItems.Type.REWARD)) return null;
        return RewardType.byId(s.getPersistentDataContainer().get(this.items.keyReward, PersistentDataType.STRING));
    }

    public boolean is(ItemStack s, RewardType type) {
        return typeOf(s) == type;
    }

    /** Kennung des Exemplars (null bei Items ohne). */
    public String idOf(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        return s.getPersistentDataContainer().get(this.items.keyId, PersistentDataType.STRING);
    }

    // =====================================================================
    // Erzeugen
    // =====================================================================

    /** Exemplar mit dieser Kennung (die Kennung vergibt das Register). */
    public ItemStack create(RewardType type, String id) {
        ItemStack s = switch (type) {
            case SWORD -> sword();
            default -> ItemStack.of(Material.PAPER);                      // Statuen, Auge, Herz, Skins (BL7/BL8)
        };
        s.setData(DataComponentTypes.ITEM_MODEL, type.model());
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable(type.nameKey())
                .color(type.side() == de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN ? GOLD : EMBER));
        s.setData(DataComponentTypes.RARITY, ItemRarity.EPIC);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        if (type == RewardType.EYE) {
            s.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(Math.max(1, this.cfg.waveCooldownTicks / 20f))
                    .cooldownGroup(EYE_GROUP).build());
            eyeAttributes(s);
        }
        lore(s, type);
        this.items.mark(s, CustomItems.Type.REWARD);
        s.editPersistentDataContainer(pdc -> {
            pdc.set(this.items.keyReward, PersistentDataType.STRING, type.id());
            pdc.set(this.items.keyId, PersistentDataType.STRING, id);
        });
        return s;
    }

    // =====================================================================
    // Skins (BL7-BL9)
    // =====================================================================

    /** Ist das ein noch nicht angebrachter Skin (Papier)? */
    public boolean isLooseSkin(ItemStack s) {
        RewardType t = typeOf(s);
        return t != null && t.isSkin() && s.getType() == Material.PAPER;
    }

    /** Passt der Skin auf dieses Item? Schwingen auf eine Elytra, Schaedel auf einen Helm. Nur auf normale Items. */
    public boolean fits(RewardType skin, ItemStack base) {
        if (base == null || base.isEmpty() || base.getAmount() != 1 || this.items.typeOf(base) != null) return false;
        Material m = base.getType();
        if (skin == RewardType.WINGS) return m == Material.ELYTRA;
        if (skin == RewardType.SKULL) return m.name().endsWith("_HELMET");
        return false;
    }

    /**
     * Skin anbringen: Das Ergebnis ist das Item mit allen Verzauberungen, Haltbarkeit und Namen, sieht aus wie die
     * Belohnung und ist ab jetzt selbst die einzigartige Belohnung (gleiche Kennung). Schwingen: eigenes Flugbild,
     * unzerbrechlich (schneller fliegen regelt RewardManager). Schaedel: das Schaedel-Modell auf dem Kopf.
     */
    public ItemStack applySkin(RewardType skin, String id, ItemStack base) {
        ItemStack s = base.clone();
        if (skin == RewardType.WINGS) {
            s.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.CHEST)
                    .assetId(WINGS_ASSET)
                    .equipSound(Key.key("minecraft", "item.armor.equip_elytra"))
                    .damageOnHurt(false)
                    .build());
            s.editMeta(m -> m.setUnbreakable(true));
        } else {
            // ohne Ausruestungsbild zeichnet das Spiel das Item-Modell auf dem Kopf (wie einen geschnitzten Kuerbis)
            s.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD)
                    .equipSound(Key.key("minecraft", "item.armor.equip_generic"))
                    .build());
        }
        s.setData(DataComponentTypes.ITEM_MODEL, skin.model());
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable(skin.nameKey())
                .color(skin.side() == de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN ? GOLD : EMBER));
        s.setData(DataComponentTypes.RARITY, ItemRarity.EPIC);
        this.items.mark(s, CustomItems.Type.REWARD);
        s.editPersistentDataContainer(pdc -> {
            pdc.set(this.items.keyReward, PersistentDataType.STRING, skin.id());
            pdc.set(this.items.keyId, PersistentDataType.STRING, id);
        });
        return s;
    }

    /** Schaedel aus 0.16.0 (Papier, auf dem Kopf tragbar): wird zum reinen Skin. True, wenn etwas geaendert wurde. */
    public boolean stripOldSkull(ItemStack s) {
        if (typeOf(s) != RewardType.SKULL || s.getType() != Material.PAPER || !s.hasData(DataComponentTypes.EQUIPPABLE)) return false;
        s.resetData(DataComponentTypes.EQUIPPABLE);
        return true;
    }

    /**
     * Auge des Ophanim: Die Angriffsgeschwindigkeit ist so eingestellt, dass sich das Schwert-Symbol unter dem
     * Fadenkreuz genau in der Abklingzeit des Leuchtballs fuellt (3 s = 0,33 Schlaege pro Sekunde).
     */
    public void eyeAttributes(ItemStack s) {
        s.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes()
                .addModifier(Attribute.ATTACK_SPEED, new AttributeModifier(this.keySpeed, eyeAttackSpeed() - 4.0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                .build());
    }

    private double eyeAttackSpeed() {
        return 20.0 / Math.max(1, this.cfg.eyeCooldownTicks);
    }

    /** Passt die Ladeanzeige des Auges noch zur eingestellten Abklingzeit? (alte Exemplare, nach /fr reload) */
    public boolean eyeAttributesCurrent(ItemStack s) {
        ItemAttributeModifiers mods = s.getData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (mods == null) return false;
        for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
            if (e.attribute() == Attribute.ATTACK_SPEED && Math.abs(e.modifier().getAmount() - (eyeAttackSpeed() - 4.0)) < 1.0E-4) return true;
        }
        return false;
    }

    /** Klaue als Klinge: Netheritschwert-Grundlage (brennt nicht in Lava), unzerbrechlich, verzauberbar. */
    private ItemStack sword() {
        ItemStack s = ItemStack.of(Material.NETHERITE_SWORD);
        s.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes()
                .addModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(this.keyDamage, this.cfg.swordDamage - 1.0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                .addModifier(Attribute.ATTACK_SPEED, new AttributeModifier(this.keySpeed, this.cfg.swordAttackSpeed - 4.0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND))
                .build());
        s.setData(DataComponentTypes.ENCHANTABLE, Enchantable.enchantable(15));
        s.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(Math.max(1, this.cfg.swordCooldownTicks / 20f))
                .cooldownGroup(SWORD_GROUP).build());
        s.editMeta(m -> m.setUnbreakable(true));
        return s;
    }

    /** G4: keine Erklaertexte an den Belohnungen. */
    private void lore(ItemStack s, RewardType type) {
        CustomItems.clearLore(s);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.GERMANY, "%.1f", v);
    }
}
