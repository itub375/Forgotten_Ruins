package de.patrick.forgottenruins.item;

import de.patrick.forgottenruins.Balance;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Die beiden heiligen/unheiligen Verzauberungen (je Stufe I, nur aus Truhen):
 * <ul>
 *   <li><b>Schutz Gabriels</b> (Schild, in einer der beiden Haende): schaedliche Traenke wirken nur halb so lange bzw.
 *       halb so stark, und ausserhalb des Kampfes kommt alle 2 s ein Herz zurueck.</li>
 *   <li><b>Beelzebubs Fliegen</b> (Bogen): ein Treffer ruft 4 schwarze Fliegen, die das getroffene Wesen 10 s lang
 *       umschwirren und stechen (je 0,5 Schaden, kein Gift). Der Getroffene hoert ihr Summen.</li>
 * </ul>
 * Die Verzauberungen im Datapack sind nur Traeger, die Wirkung rechnet das Plugin.
 */
public final class HolyEnchantments implements Listener {

    public static final Key GABRIEL = Key.key("forgotten_ruins", "gabriels_protection");
    public static final Key BEELZEBUB = Key.key("forgotten_ruins", "beelzebubs_flies");
    /** Schaedliche Effekte (Vanilla-Kategorie "harmful"). */
    private static final java.util.Set<String> HARMFUL = java.util.Set.of("slowness", "mining_fatigue", "instant_damage", "nausea",
            "blindness", "hunger", "weakness", "poison", "wither", "levitation", "unluck", "darkness", "wind_charged", "weaving",
            "oozing", "infested");
    private static final Particle.DustOptions FLY_DUST = new Particle.DustOptions(Color.fromRGB(20, 22, 16), 0.6f);

    private final JavaPlugin plugin;
    private final Balance balance;
    private final NamespacedKey keyFlies;
    /** I5: Markierung der Fliegen (Bienen) aus Beelzebubs Fliegen. */
    private final NamespacedKey keyFlyBee;
    /** Wesen, die gerade von einer Fliege gestochen wurden (gegen das Bienengift), in Ticks. */
    private final Map<UUID, Integer> stungRecently = new HashMap<>();
    /** Letzter Kampf (Schaden genommen oder ausgeteilt) je Spieler, in Server-Ticks. */
    private final Map<UUID, Integer> lastCombat = new HashMap<>();
    /** Laufende Fliegen-Plagen: Ziel -> [restliche Ticks, Ticks bis zum naechsten Schaden], Verursacher. */
    private final Map<UUID, Plague> plagues = new HashMap<>();
    private Enchantment gabriel, beelzebub;
    private boolean looked;
    private boolean applying;
    private int age;

    private static final class Plague {
        final LivingEntity target;
        final UUID shooter;
        final java.util.List<org.bukkit.entity.Bee> flies = new java.util.ArrayList<>();
        int ticksLeft;

        Plague(LivingEntity target, UUID shooter) {
            this.target = target;
            this.shooter = shooter;
        }
    }

    public HolyEnchantments(JavaPlugin plugin, Balance balance) {
        this.plugin = plugin;
        this.balance = balance;
        this.keyFlies = new NamespacedKey(plugin, "beelzebubs_flies");
        this.keyFlyBee = new NamespacedKey(plugin, "beelzebub_fly");
    }

    private void lookUp() {
        if (this.looked) return;
        this.looked = true;
        var reg = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        this.gabriel = reg.get(GABRIEL);
        this.beelzebub = reg.get(BEELZEBUB);
        if (this.gabriel == null || this.beelzebub == null) {
            this.plugin.getLogger().warning("Verzauberungen Schutz Gabriels / Beelzebubs Fliegen fehlen – Datapack aktiv?");
        }
    }

    public Enchantment gabriel() {
        lookUp();
        return this.gabriel;
    }

    public Enchantment beelzebub() {
        lookUp();
        return this.beelzebub;
    }

    // =====================================================================
    // Schutz Gabriels
    // =====================================================================

    /** Schild mit Schutz Gabriels in einer der beiden Haende? */
    private boolean hasGabriel(LivingEntity e) {
        Enchantment g = gabriel();
        if (g == null || e.getEquipment() == null) return false;
        ItemStack main = e.getEquipment().getItemInMainHand(), off = e.getEquipment().getItemInOffHand();
        return (main.getType() == Material.SHIELD && main.getEnchantmentLevel(g) > 0)
                || (off.getType() == Material.SHIELD && off.getEnchantmentLevel(g) > 0);
    }

    /** Schaedliche Trankwirkungen (Trinken, Wurf, Wolke, Pfeil): halbe Dauer. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (this.applying) return;
        if (!(event.getEntity() instanceof LivingEntity e)) return;
        EntityPotionEffectEvent.Cause cause = event.getCause();
        if (cause != EntityPotionEffectEvent.Cause.POTION_DRINK && cause != EntityPotionEffectEvent.Cause.POTION_SPLASH
                && cause != EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD && cause != EntityPotionEffectEvent.Cause.ARROW) return;
        EntityPotionEffectEvent.Action action = event.getAction();
        if (action != EntityPotionEffectEvent.Action.ADDED && action != EntityPotionEffectEvent.Action.CHANGED) return;
        PotionEffect effect = event.getNewEffect();
        if (effect == null || !HARMFUL.contains(effect.getType().getKey().getKey())) return;
        if (effect.getDuration() <= 1 || effect.isInfinite() || !hasGabriel(e)) return;
        int duration = Math.max(1, (int) Math.round(effect.getDuration() * this.balance.gabrielPotionFactor));
        event.setCancelled(true);
        this.applying = true;
        try {
            e.addPotionEffect(new PotionEffect(effect.getType(), duration, effect.getAmplifier(), effect.isAmbient(),
                    effect.hasParticles(), effect.hasIcon()));
        } finally {
            this.applying = false;
        }
        e.getWorld().spawnParticle(Particle.END_ROD, e.getLocation().add(0, 1, 0), 6, 0.3, 0.5, 0.3, 0.02);
    }

    /** Sofortschaden aus Wurftraenken und Wolken: halb so stark. Kampf merken (fuer die Regeneration). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p) markCombat(p);
        if (event.getCause() == EntityDamageEvent.DamageCause.MAGIC && event instanceof EntityDamageByEntityEvent ev
                && (ev.getDamager() instanceof ThrownPotion || ev.getDamager() instanceof AreaEffectCloud)
                && event.getEntity() instanceof LivingEntity e && hasGabriel(e)) {
            event.setDamage(event.getDamage() * this.balance.gabrielPotionFactor);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDealDamage(EntityDamageByEntityEvent event) {
        Entity d = event.getDamager();
        if (d instanceof Player p) markCombat(p);
        else if (d instanceof Projectile proj && proj.getShooter() instanceof Player p) markCombat(p);
    }

    private void markCombat(Player p) {
        this.lastCombat.put(p.getUniqueId(), this.age);
    }

    // =====================================================================
    // Beelzebubs Fliegen
    // =====================================================================

    /** Pfeil aus einem Bogen mit Beelzebubs Fliegen markieren. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        Enchantment b = beelzebub();
        ItemStack bow = event.getBow();
        if (b == null || bow == null || bow.getType() != Material.BOW || bow.getEnchantmentLevel(b) <= 0) return;
        if (event.getProjectile() instanceof AbstractArrow arrow) {
            arrow.getPersistentDataContainer().set(this.keyFlies, PersistentDataType.BOOLEAN, true);
        }
    }

    /**
     * I5: Treffer mit einem markierten Pfeil ruft {@code flies} schwarze Fliegen (Bienen mit eigenem Modell). Sie
     * umschwirren das getroffene Wesen, stechen mit wenig Schaden und verschwinden nach {@code seconds}. Ein weiterer
     * Treffer frischt die Zeit auf.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArrowHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof AbstractArrow arrow)) return;
        if (!arrow.getPersistentDataContainer().getOrDefault(this.keyFlies, PersistentDataType.BOOLEAN, false)) return;
        if (!(event.getEntity() instanceof LivingEntity target) || target.isDead()) return;
        if (target.getPersistentDataContainer().has(this.keyFlyBee, PersistentDataType.BOOLEAN)) return;
        Plague pl = this.plagues.get(target.getUniqueId());
        if (pl == null) {
            pl = new Plague(target, arrow.getShooter() instanceof Entity s ? s.getUniqueId() : null);
            this.plagues.put(target.getUniqueId(), pl);
            for (int i = 0; i < this.balance.beelzebubFlies; i++) pl.flies.add(spawnFly(target, i));
        }
        pl.ticksLeft = this.balance.beelzebubTicks;
        buzz(target, 1.0f);
    }

    private static final Key FLY_MODEL = Key.key("forgotten_ruins", "fly");

    /** Eine Fliege: unsichtbare, kleine, wuetende Biene mit dem Fliegen-Modell als Mitfahrer. */
    private org.bukkit.entity.Bee spawnFly(LivingEntity target, int i) {
        double a = Math.PI * 2 * i / Math.max(1, this.balance.beelzebubFlies);
        Location at = target.getLocation().add(Math.cos(a) * 1.2, target.getHeight() * 0.8, Math.sin(a) * 1.2);
        org.bukkit.entity.Bee bee = target.getWorld().spawn(at, org.bukkit.entity.Bee.class,
                org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, b -> {
                    b.setPersistent(false);
                    b.setRemoveWhenFarAway(true);
                    b.setInvisible(true);
                    b.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
                    b.getPersistentDataContainer().set(this.keyFlyBee, PersistentDataType.BOOLEAN, true);
                    b.setCannotEnterHiveTicks(Integer.MAX_VALUE);
                    b.setAnger(Integer.MAX_VALUE / 2);
                    b.setTarget(target);
                    AttributeInstance sc = b.getAttribute(Attribute.SCALE);
                    if (sc != null) sc.setBaseValue(0.6);
                    AttributeInstance hp = b.getAttribute(Attribute.MAX_HEALTH);
                    if (hp != null) hp.setBaseValue(4.0);
                    b.setHealth(4.0);
                });
        ItemStack model = ItemStack.of(Material.PAPER);
        model.setData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL, FLY_MODEL);
        org.bukkit.entity.ItemDisplay d = target.getWorld().spawn(at, org.bukkit.entity.ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(model);
            e.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
            e.setViewRange(0.6f);
            e.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0, 0.15f, 0), new org.joml.AxisAngle4f(),
                    new org.joml.Vector3f(0.45f), new org.joml.AxisAngle4f()));
        });
        bee.addPassenger(d);
        return bee;
    }

    /** Summen beim Getroffenen (nur er hoert es laut). */
    private static void buzz(LivingEntity target, float volume) {
        if (target instanceof Player p) {
            p.playSound(p.getLocation(), "minecraft:entity.bee.loop_aggressive", SoundCategory.HOSTILE, volume, 0.55f);
        } else {
            target.getWorld().playSound(target.getLocation(), "minecraft:entity.bee.loop_aggressive", SoundCategory.HOSTILE, volume * 0.6f, 0.55f);
        }
    }

    /** Ein Stich einer Fliege: wenig Schaden, kein Gift, die Fliege stirbt nicht daran. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSting(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof org.bukkit.entity.Bee bee)) return;
        if (!bee.getPersistentDataContainer().has(this.keyFlyBee, PersistentDataType.BOOLEAN)) return;
        Plague pl = this.plagues.get(event.getEntity().getUniqueId());
        if (pl == null) {                                         // nur das getroffene Wesen wird gestochen
            event.setCancelled(true);
            return;
        }
        event.setDamage(this.balance.beelzebubDamage);
        this.stungRecently.put(event.getEntity().getUniqueId(), this.age);
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (bee.isValid()) {
                bee.setHasStung(false);
                bee.setTarget(pl.target);
            }
        });
    }

    /** Fliegen vergiften nicht (Bienenstich). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStingPoison(EntityPotionEffectEvent event) {
        if (event.getCause() != EntityPotionEffectEvent.Cause.ATTACK || event.getNewEffect() == null) return;
        if (event.getNewEffect().getType() != PotionEffectType.POISON) return;
        Integer at = this.stungRecently.get(event.getEntity().getUniqueId());
        if (at != null && this.age - at <= 1) event.setCancelled(true);
    }

    /** Fliegen lassen nichts fallen und geben keine Erfahrung. */
    @EventHandler
    public void onFlyDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(this.keyFlyBee, PersistentDataType.BOOLEAN)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        for (Entity p : event.getEntity().getPassengers()) p.remove();
    }

    /** Uebrig gebliebene Fliegen (z. B. nach einem Neustart) entfernen. */
    @EventHandler
    public void onFlyLoad(org.bukkit.event.world.EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (e.getPersistentDataContainer().has(this.keyFlyBee, PersistentDataType.BOOLEAN)) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    for (Entity p : e.getPassengers()) p.remove();
                    e.remove();
                });
            }
        }
    }

    /** Jeden Tick aus der Hauptschleife. */
    public void tick() {
        this.age++;
        tickPlagues();
        if (this.age % this.balance.gabrielHealIntervalTicks == 0) tickGabriel();
    }

    private void tickPlagues() {
        Iterator<Plague> it = this.plagues.values().iterator();
        while (it.hasNext()) {
            Plague pl = it.next();
            LivingEntity t = pl.target;
            pl.flies.removeIf(b -> !b.isValid() || b.isDead());
            if (!t.isValid() || t.isDead() || --pl.ticksLeft <= 0 || pl.flies.isEmpty()) {
                for (org.bukkit.entity.Bee b : pl.flies) {
                    t.getWorld().spawnParticle(Particle.SMOKE, b.getLocation(), 3, 0.1, 0.1, 0.1, 0.01);
                    for (Entity p : b.getPassengers()) p.remove();
                    b.remove();
                }
                it.remove();
                continue;
            }
            if (this.age % 10 == 0) {
                for (org.bukkit.entity.Bee b : pl.flies) {
                    b.setHasStung(false);
                    b.setAnger(Integer.MAX_VALUE / 2);
                    if (b.getTarget() != t) b.setTarget(t);
                    if (b.getLocation().distanceSquared(t.getLocation()) > 24 * 24 || b.getWorld() != t.getWorld()) {
                        b.teleport(t.getLocation().add(0, t.getHeight(), 0));
                    }
                }
            }
            if (this.age % 40 == 0) buzz(t, 0.8f);
            if (this.age % 4 == 0) {
                for (org.bukkit.entity.Bee b : pl.flies) {
                    t.getWorld().spawnParticle(Particle.DUST, b.getLocation().add(0, 0.2, 0), 1, 0.08, 0.08, 0.08, 0, FLY_DUST);
                }
            }
        }
    }

    /** Ausserhalb des Kampfes: Schild mit Schutz Gabriels heilt alle 2 s ein Herz. */
    private void tickGabriel() {
        if (gabriel() == null) return;
        for (Player p : this.plugin.getServer().getOnlinePlayers()) {
            if (p.isDead() || !hasGabriel(p)) continue;
            Integer last = this.lastCombat.get(p.getUniqueId());
            if (last != null && this.age - last < this.balance.gabrielCombatTicks) continue;
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            double cap = max == null ? 20.0 : max.getValue();
            if (p.getHealth() >= cap) continue;
            p.setHealth(Math.min(cap, p.getHealth() + this.balance.gabrielHealAmount));
            p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2.1, 0), 1, 0.2, 0.1, 0.2, 0);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.lastCombat.remove(event.getPlayer().getUniqueId());
    }
}
