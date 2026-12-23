package de.patrick.forgottenruins.item;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueKind;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Wirkung der eigenen Gegenstaende und Verzauberungen:
 * Engelsschwert, Teufelsaxt, Heilige Glocke, Trophaee als Totem, Blutsauger. Dazu der Schutz davor,
 * dass die Gegenstaende in Amboss, Werkbank, Schleifstein oder beim Handel zu Vanilla-Items werden.
 */
public final class ItemListener implements Listener {

    private static final Key BLOODSUCKER = Key.key("forgotten_ruins", "bloodsucker");

    private final JavaPlugin plugin;
    private final CustomItems items;
    private final Balance balance;
    private final NamespacedKey keyBellUntil, keyAngelUntil, keyDevilUntil;
    private final Map<UUID, BossBar> bellBars = new HashMap<>();
    private Enchantment bloodsucker;
    private boolean bloodsuckerLooked;
    private int age;

    public ItemListener(JavaPlugin plugin, CustomItems items, Balance balance) {
        this.plugin = plugin;
        this.items = items;
        this.balance = balance;
        this.keyBellUntil = new NamespacedKey(plugin, "holy_bell_until");
        this.keyAngelUntil = new NamespacedKey(plugin, "angel_totem_until");
        this.keyDevilUntil = new NamespacedKey(plugin, "devil_totem_until");
    }

    /** Jeden Tick aus der Hauptschleife. */
    public void tick() {
        if (++this.age % 10 != 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            // Teufelsaxt in der Haupthand: Feuerresistenz
            if (this.items.is(p.getInventory().getItemInMainHand(), CustomItems.Type.DEVIL_AXE)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 40, 0, true, false, true));
            }
            updateBellBar(p);
        }
    }

    // =====================================================================
    // Engelsschwert und Teufelsaxt
    // =====================================================================

    private static boolean isHostileOrPlayer(Entity e) {
        return e instanceof Player || e instanceof Enemy;
    }

    /**
     * I1: Stumpfes Schwert des Engels. Gegen feindliche Mobs 200 %, gegen friedliche (Tiere, Dorfbewohner, Golems) 50 %
     * des Grundschadens, gegen Spieler normal. Laeuft vor dem Statuen-Schaden (HIGH).
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onWeaponHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause != EntityDamageEvent.DamageCause.ENTITY_ATTACK && cause != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!this.items.is(hand, CustomItems.Type.ANGEL_SWORD)) return;
        Entity target = event.getEntity();
        if (target instanceof Player || !(target instanceof LivingEntity)) return;
        double factor = target instanceof Enemy ? this.balance.angelSwordHostileFactor : this.balance.angelSwordPeacefulFactor;
        event.setDamage(event.getDamage() * factor);
    }

    /** Nach dem Treffer: Teufelsaxt setzt in Brand, Blutsauger heilt. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitDone(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause != EntityDamageEvent.DamageCause.ENTITY_ATTACK && cause != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK && this.items.is(hand, CustomItems.Type.DEVIL_AXE)) {
            target.setFireTicks(Math.max(target.getFireTicks(), this.balance.devilAxeFireTicks));
        }
        if (target instanceof Player) return;                      // Blutsauger nur gegen Mobs
        Enchantment bs = bloodsucker();
        if (bs == null) return;
        int level = hand.getEnchantmentLevel(bs);
        if (level <= 0) return;
        double heal = event.getFinalDamage() * this.balance.bloodsuckerFraction(level);
        if (heal <= 0) return;
        var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double cap = max == null ? 20.0 : max.getValue();
        p.setHealth(Math.min(cap, p.getHealth() + heal));
        p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, target.getHeight() * 0.6, 0),
                Math.max(1, (int) Math.round(heal)), 0.2, 0.2, 0.2, 0.05);
    }

    private Enchantment bloodsucker() {
        if (!this.bloodsuckerLooked) {
            this.bloodsuckerLooked = true;
            this.bloodsucker = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(BLOODSUCKER);
            if (this.bloodsucker == null) this.plugin.getLogger().warning("Verzauberung forgotten_ruins:bloodsucker fehlt – Datapack aktiv?");
        }
        return this.bloodsucker;
    }

    // =====================================================================
    // Heilige Glocke
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack stack = event.getItem();
        if (!this.items.is(stack, CustomItems.Type.HOLY_BELL)) return;
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (bellTicksLeft(p) > 0) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.holy_bell.active"));
            return;
        }
        if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) stack.subtract();
        long until = System.currentTimeMillis() + this.balance.holyBellTicks * 50L;
        p.getPersistentDataContainer().set(this.keyBellUntil, PersistentDataType.LONG, until);
        Location at = p.getLocation().add(0, 1, 0);
        p.getWorld().playSound(at, "minecraft:block.bell.use", SoundCategory.PLAYERS, 1.5f, 1.4f);
        p.getWorld().playSound(at, "minecraft:block.bell.resonate", SoundCategory.PLAYERS, 1.0f, 1.2f);
        p.getWorld().spawnParticle(Particle.END_ROD, at, 30, 0.6, 0.8, 0.6, 0.03);
        updateBellBar(p);
    }

    private int bellTicksLeft(Player p) {
        long until = p.getPersistentDataContainer().getOrDefault(this.keyBellUntil, PersistentDataType.LONG, 0L);
        return (int) Math.max(0, (until - System.currentTimeMillis()) / 50L);
    }

    private void updateBellBar(Player p) {
        int left = bellTicksLeft(p);
        BossBar bar = this.bellBars.get(p.getUniqueId());
        if (left <= 0) {
            if (bar != null) {
                p.hideBossBar(bar);
                this.bellBars.remove(p.getUniqueId());
                p.playSound(p.getLocation(), "minecraft:block.bell.resonate", SoundCategory.PLAYERS, 0.6f, 0.7f);
            }
            return;
        }
        float progress = Math.min(1f, left / (float) Math.max(1, this.balance.holyBellTicks));
        int sec = left / 20;
        Component name = Component.translatable("message.forgotten_ruins.holy_bell.bar",
                Component.text(String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60))).color(NamedTextColor.GOLD);
        if (bar == null) {
            bar = BossBar.bossBar(name, progress, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
            this.bellBars.put(p.getUniqueId(), bar);
            p.showBossBar(bar);
        } else {
            bar.name(name);
            bar.progress(progress);
        }
    }

    /** Solange die Glocke wirkt, sinkt das Leben nicht unter 1 – auch nicht bei der Beruehrung einer Statue. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        EntityDamageEvent.DamageCause c = event.getCause();
        if (c == EntityDamageEvent.DamageCause.KILL || c == EntityDamageEvent.DamageCause.VOID
                || c == EntityDamageEvent.DamageCause.WORLD_BORDER || c == EntityDamageEvent.DamageCause.SUICIDE) return;
        if (bellTicksLeft(p) <= 0) return;
        if (event.getFinalDamage() < p.getHealth() + p.getAbsorptionAmount()) return;   // nicht toedlich
        event.setCancelled(true);
        p.setAbsorptionAmount(0);
        p.setHealth(Math.min(p.getHealth(), 1.0));
        p.playHurtAnimation(0);
        p.getWorld().playSound(p.getLocation(), "minecraft:entity.player.hurt", SoundCategory.PLAYERS, 1.0f, 1.0f);
        p.getWorld().playSound(p.getLocation(), "minecraft:block.bell.use", SoundCategory.PLAYERS, 1.0f, 1.8f);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0.02);
    }

    // =====================================================================
    // Totems: Trophaee in einer der beiden Haende, je 3 Ladungen
    // =====================================================================

    /** Totem in einer Hand (zuerst Haupthand). Null, wenn keins dieser Figur gehalten wird. */
    /** Feuer und Lava (per Name, damit fehlende Ursachen in aelteren Versionen nichts kaputt machen). */
    private static final java.util.Set<String> FIRE_CAUSES = java.util.Set.of("FIRE", "FIRE_TICK", "LAVA", "HOT_FLOOR", "CAMPFIRE");

    private record HeldTotem(EquipmentSlot hand, ItemStack stack, CustomItems.TrophyData data) {}

    private HeldTotem heldTotem(Player p, StatueKind kind) {
        for (EquipmentSlot hand : new EquipmentSlot[] {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
            ItemStack s = p.getInventory().getItem(hand);
            CustomItems.TrophyData d = this.items.trophyData(s);
            if (d != null && d.kind() == kind && d.uses() > 0) return new HeldTotem(hand, s, d);
        }
        return null;
    }

    /**
     * Engelstotem: toedlicher bzw. spuerbarer Fallschaden faellt ganz weg (eine Ladung, 3 min Abklingzeit).
     * Waehrend der Abklingzeit (oder bei kleinen Stuerzen) nur 30 % weniger.
     * Teufelstotem: bei Feuer- oder Lavaschaden 30 s Feuerresistenz (eine Ladung, 4 min Abklingzeit),
     * waehrend der Abklingzeit 25 % weniger Feuerschaden.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTotemDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (p.getGameMode() == org.bukkit.GameMode.CREATIVE || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;
        EntityDamageEvent.DamageCause c = event.getCause();
        if (c == EntityDamageEvent.DamageCause.FALL) {
            HeldTotem t = heldTotem(p, StatueKind.ENGEL);
            if (t == null) return;
            boolean ready = totemCooldownTicks(p, StatueKind.ENGEL) <= 0;
            if (ready && event.getDamage() >= this.balance.angelTotemMinDamage) {
                event.setCancelled(true);
                useTotem(p, t, this.balance.angelTotemCooldownTicks);
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 0.2, 0), 25, 0.5, 0.1, 0.5, 0.05);
                p.getWorld().playSound(p.getLocation(), "minecraft:block.amethyst_block.resonate", SoundCategory.PLAYERS, 1.0f, 1.4f);
                p.getWorld().playSound(p.getLocation(), "minecraft:item.elytra.flying", SoundCategory.PLAYERS, 0.3f, 1.8f);
            } else {
                event.setDamage(event.getDamage() * (1.0 - this.balance.angelTotemFallReduction));
            }
            return;
        }
        if (!FIRE_CAUSES.contains(c.name())) return;
        HeldTotem t = heldTotem(p, StatueKind.TEUFEL);
        if (t == null) return;
        if (totemCooldownTicks(p, StatueKind.TEUFEL) <= 0) {
            event.setCancelled(true);
            p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, this.balance.devilTotemFireResTicks, 0));
            p.setFireTicks(0);
            useTotem(p, t, this.balance.devilTotemCooldownTicks);
            p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, p.getLocation().add(0, 1, 0), 30, 0.4, 0.7, 0.4, 0.03);
            p.getWorld().playSound(p.getLocation(), "minecraft:entity.blaze.shoot", SoundCategory.PLAYERS, 0.8f, 0.6f);
            p.getWorld().playSound(p.getLocation(), "minecraft:block.respawn_anchor.charge", SoundCategory.PLAYERS, 0.8f, 0.8f);
        } else {
            event.setDamage(event.getDamage() * (1.0 - this.balance.devilTotemFireReduction));
        }
    }

    /** Eine Ladung verbrauchen, Abklingzeit setzen; bei 0 Ladungen zerbricht das Totem. */
    private void useTotem(Player p, HeldTotem t, int cooldownTicks) {
        StatueKind kind = t.data().kind();
        long until = System.currentTimeMillis() + cooldownTicks * 50L;
        p.getPersistentDataContainer().set(totemKey(kind), PersistentDataType.LONG, until);
        p.setCooldown(CustomItems.totemGroup(kind), cooldownTicks);
        int left = t.data().uses() - 1;
        if (left <= 0) {
            p.getInventory().setItem(t.hand(), null);
            p.getWorld().playSound(p.getLocation(), "minecraft:item.totem.use", SoundCategory.PLAYERS, 0.7f, 1.3f);
            p.getWorld().playSound(p.getLocation(), "minecraft:block.stone.break", SoundCategory.PLAYERS, 1.0f, 0.8f);
            p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 30, 0.3, 0.4, 0.3, 0,
                    Material.STONE.createBlockData());
            p.sendActionBar(Component.translatable("message.forgotten_ruins.totem.broken"));
        } else {
            CustomItems.TrophyData d = t.data();
            p.getInventory().setItem(t.hand(), this.items.trophy(d.kind(), d.variant(), d.weathered(), left));
            p.sendActionBar(Component.translatable("message.forgotten_ruins.totem.used",
                    Component.text(left), Component.text(this.balance.totemUses)));
        }
    }

    private NamespacedKey totemKey(StatueKind kind) {
        return kind == StatueKind.TEUFEL ? this.keyDevilUntil : this.keyAngelUntil;
    }

    private int totemCooldownTicks(Player p, StatueKind kind) {
        long until = p.getPersistentDataContainer().getOrDefault(totemKey(kind), PersistentDataType.LONG, 0L);
        return (int) Math.max(0, (until - System.currentTimeMillis()) / 50L);
    }

    /** Nach dem Einloggen: Abklingzeiten der Totems wieder anzeigen, alte Waffen aktualisieren. */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        Player p = event.getPlayer();
        for (StatueKind k : StatueKind.values()) {
            int left = totemCooldownTicks(p, k);
            if (left > 0) p.setCooldown(CustomItems.totemGroup(k), left);
        }
        upgradeInventory(p);
    }

    /** Eigene Gegenstaende aus aelteren Versionen auf den neuen Stand bringen (Werte, keine Erklaertexte mehr). */
    private void upgradeInventory(Player p) {
        refreshAll(p.getInventory());
    }

    private void refreshAll(Inventory inv) {
        ItemStack[] contents = inv.getContents();
        boolean changed = false;
        for (ItemStack s : contents) {
            if (s != null && this.items.refresh(s)) changed = true;
        }
        if (changed) inv.setContents(contents);
    }

    /** Truhen und andere Behaelter: alte Gegenstaende beim Oeffnen umstellen (G4). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(org.bukkit.event.inventory.InventoryOpenEvent event) {
        refreshAll(event.getInventory());
        if (event.getPlayer() instanceof Player p) refreshAll(p.getInventory());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        BossBar bar = this.bellBars.remove(event.getPlayer().getUniqueId());
        if (bar != null) event.getPlayer().hideBossBar(bar);
    }

    // =====================================================================
    // Schutz: nicht verzauberbar, nicht verbastelbar, nicht verkaufbar
    // =====================================================================

    /**
     * Amboss: eigene Items nie als Opfer, ausser einer Trophaee zum Reparieren von Schwert und Axt (voll repariert).
     * Schwert und Axt duerfen verzaubert werden, aber nie mit den gesperrten Verzauberungen (Reparatur usw.).
     * Glocke, Trank und Trophaee nur umbenennen. Blutsauger und Daemonenschlaechter nur auf Nahkampfwaffen.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack a = event.getInventory().getFirstItem(), b = event.getInventory().getSecondItem();
        CustomItems.Type ta = this.items.typeOf(a), tb = this.items.typeOf(b);
        if (this.items.isSkinnedReward(a) && tb == null) return;          // BL9: Elytra/Helm mit Skin wie das normale Item
        boolean weapon = this.items.isEnchantableWeapon(a);
        if (weapon) this.items.upgradeWeapon(a);
        // I2: Schwert und Axt lassen sich nur mit einer Statue (Trophaee) reparieren, nicht mit Eisen oder einer zweiten Waffe.
        if ((ta == CustomItems.Type.ANGEL_SWORD || ta == CustomItems.Type.DEVIL_AXE) && this.balance.repairOnlyWithStatues
                && b != null && !b.isEmpty() && tb != CustomItems.Type.TROPHY && b.getType() != Material.ENCHANTED_BOOK) {
            event.setResult(null);
            return;
        }
        if (weapon && tb == CustomItems.Type.TROPHY) {                 // Reparatur mit einem Totem
            if (!(a.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable dm) || dm.getDamage() <= 0) {
                event.setResult(null);
                return;
            }
            ItemStack result = a.clone();
            result.editMeta(org.bukkit.inventory.meta.Damageable.class, m -> m.setDamage(0));
            event.setResult(result);
            event.getView().setRepairItemCountCost(1);
            event.getView().setRepairCost(Math.max(1, event.getView().getRepairCost()) + 2);
            return;
        }
        if (tb != null) {
            event.setResult(null);
            return;
        }
        if (ta != null && b != null && !b.isEmpty() && !weapon) {
            event.setResult(null);
            return;
        }
        ItemStack result = event.getResult();
        if (result == null || result.isEmpty()) return;
        if (weapon && hasBlocked(result)) {
            event.setResult(null);
            return;
        }
        if (!isMelee(result.getType()) && (result.getType() != Material.ENCHANTED_BOOK) && hasMeleeOnly(result)) {
            event.setResult(null);
        }
    }

    /** Zaubertisch: gesperrte Verzauberungen fallen bei Schwert und Axt weg. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnchantTable(org.bukkit.event.enchantment.EnchantItemEvent event) {
        if (this.items.isSkinnedReward(event.getItem())) return;
        CustomItems.Type t = this.items.typeOf(event.getItem());
        if (!this.items.isEnchantableWeapon(event.getItem())) {
            if (t != null) event.setCancelled(true);
            return;
        }
        event.getEnchantsToAdd().keySet().removeIf(this::isBlocked);
        if (event.getEnchantsToAdd().isEmpty()) event.setCancelled(true);
    }

    /** Zaubertisch: Glocke, Trophaee und Trank gar nicht erst anbieten (Schwert und Axt schon). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnchantPrepare(org.bukkit.event.enchantment.PrepareItemEnchantEvent event) {
        if (this.items.isSkinnedReward(event.getItem())) return;
        CustomItems.Type t = this.items.typeOf(event.getItem());
        if (this.items.isEnchantableWeapon(event.getItem())) this.items.upgradeWeapon(event.getItem());
        else if (t != null) event.setCancelled(true);
    }

    private boolean isBlocked(Enchantment e) {
        return this.balance.blockedEnchantments.contains(e.getKey().asString());
    }

    private boolean hasBlocked(ItemStack s) {
        for (Enchantment e : s.getEnchantments().keySet()) if (isBlocked(e)) return true;
        return false;
    }

    /** Traegt das Item Blutsauger oder Daemonenschlaechter? */
    private static boolean hasMeleeOnly(ItemStack s) {
        for (Enchantment e : s.getEnchantments().keySet()) {
            String k = e.getKey().asString();
            if (k.equals("forgotten_ruins:bloodsucker") || k.equals("forgotten_ruins:demon_slayer")) return true;
        }
        return false;
    }

    /** Nahkampfwaffen: Schwerter, Aexte, Streitkolben, Speere, Dreizack. Kein Bogen, keine Armbrust. */
    static boolean isMelee(Material m) {
        String n = m.name();
        return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR") || m == Material.MACE || m == Material.TRIDENT;
    }

    /** Schleifstein, Kartentisch, Schmiedetisch: nichts mit eigenen Items. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareResult(PrepareResultEvent event) {
        if (event instanceof PrepareAnvilEvent) return;
        if (containsCustom(event.getInventory())) event.setResult(null);
    }

    /** Werkbank: Trophaee und Glocke sind technisch Papier, Schwert und Axt Eisenwerkzeug. Nichts davon verbasteln. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack s : event.getInventory().getMatrix()) {
            if (this.items.typeOf(s) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Dorfbewohner kaufen Papier und Eisen – die eigenen Items aber nicht. */
    @EventHandler(ignoreCancelled = true)
    public void onMerchantClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getType() != InventoryType.MERCHANT) return;
        boolean intoTop = event.getClickedInventory() == event.getView().getTopInventory();
        if (intoTop && this.items.typeOf(event.getCursor()) != null) event.setCancelled(true);
        if (intoTop && event.getHotbarButton() >= 0
                && this.items.typeOf(event.getWhoClicked().getInventory().getItem(event.getHotbarButton())) != null) {
            event.setCancelled(true);
        }
        if (!intoTop && event.isShiftClick() && this.items.typeOf(event.getCurrentItem()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMerchantDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getType() != InventoryType.MERCHANT) return;
        if (this.items.typeOf(event.getOldCursor()) == null) return;
        int topSize = event.getView().getTopInventory().getSize();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private boolean containsCustom(Inventory inv) {
        for (ItemStack s : inv.getContents()) if (this.items.typeOf(s) != null) return true;
        return false;
    }

    /** Fuer /fr info. */
    public String describe(Player p) {
        return "Glocke: " + bellTicksLeft(p) / 20 + " s, Engelstotem: " + totemCooldownTicks(p, StatueKind.ENGEL) / 20
                + " s, Teufelstotem: " + totemCooldownTicks(p, StatueKind.TEUFEL) / 20 + " s";
    }

    /** Fuer Tests: Abklingzeiten zuruecksetzen. */
    public void resetCooldowns(Player p) {
        p.getPersistentDataContainer().remove(this.keyBellUntil);
        p.getPersistentDataContainer().remove(this.keyAngelUntil);
        p.getPersistentDataContainer().remove(this.keyDevilUntil);
        for (StatueKind k : StatueKind.values()) p.setCooldown(CustomItems.totemGroup(k), 0);
    }

    /** Hand, mit der ein Ereignis ausgeloest wurde, ist die Haupthand? */
    static boolean mainHand(EquipmentSlot slot) {
        return slot == null || slot == EquipmentSlot.HAND;
    }
}
