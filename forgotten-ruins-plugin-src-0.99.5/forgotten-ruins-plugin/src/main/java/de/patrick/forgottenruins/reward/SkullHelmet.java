package de.patrick.forgottenruins.reward;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * TP6 (0.86): Helm mit dem Schaedel des Satans (Skin). Solange man ihn traegt:
 * <ul>
 *   <li><b>in Lava heilen statt brennen</b>: kein Lava- und Feuerschaden, kein Nachbrennen, stattdessen Heilung</li>
 *   <li><b>in Lava schwimmen</b>: Bewegung wie im Wasser (vorwaerts in Blickrichtung, Springen = hoch,
 *       Schleichen = runter, Sprinten = schneller), ohne Eingabe nur langsames Absinken</li>
 *   <li>klare Sicht in Lava (unsichtbare, kurze Feuerresistenz, solange man drin ist)</li>
 * </ul>
 * Nur der echte Schaedel wirkt (Kennung wie bei den anderen Belohnungen), und nur auf dem Kopf.
 */
final class SkullHelmet implements Listener {

    /** So lange nach dem Verlassen der Lava gilt man noch als "drin" (kein Nachbrennen, kein Feuerschaden). */
    private static final int GRACE_TICKS = 20;

    private final RewardManager manager;
    /** Spieler -> letzter Tick (Weltzeit), in dem er mit Schaedel in Lava war. */
    private final Map<UUID, Long> lastInLava = new HashMap<>();
    /** Spieler -> zuletzt gesetzte Schwimmgeschwindigkeit (fuer weiche Uebergaenge). */
    private final Map<UUID, Vector> swim = new HashMap<>();
    private int age;

    SkullHelmet(RewardManager manager) {
        this.manager = manager;
    }

    private RewardConfig cfg() {
        return this.manager.config();
    }

    /** Traegt der Spieler gerade einen Helm mit dem echten Schaedel des Satans? */
    boolean wearing(Player p) {
        ItemStack helmet = p.getInventory().getHelmet();
        if (helmet == null || helmet.isEmpty() || !helmet.getType().name().endsWith("_HELMET")) return false;
        RewardItems items = this.manager.items();
        return items.is(helmet, RewardType.SKULL) && this.manager.registry().isGenuine(RewardType.SKULL, items.idOf(helmet));
    }

    /** In Lava oder gerade erst herausgekommen (mit Schaedel)? */
    private boolean protectedNow(Player p) {
        Long t = this.lastInLava.get(p.getUniqueId());
        return t != null && p.getWorld().getGameTime() - t <= GRACE_TICKS && wearing(p);
    }

    // =====================================================================
    // Tick (jeden Tick, damit das Schwimmen fluessig ist)
    // =====================================================================

    void tick() {
        this.age++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
            if (!p.isInLava() || !wearing(p)) {
                this.swim.remove(p.getUniqueId());
                Long t = this.lastInLava.get(p.getUniqueId());
                if (t != null && p.getWorld().getGameTime() - t <= GRACE_TICKS && p.getFireTicks() > 0 && wearing(p)) {
                    p.setFireTicks(0);                                   // nicht nachbrennen, wenn man herauskommt
                }
                continue;
            }
            long now = p.getWorld().getGameTime();
            this.lastInLava.put(p.getUniqueId(), now);
            if (p.getFireTicks() > 0) p.setFireTicks(0);
            vision(p);
            heal(p, now);
            if (!p.isFlying()) swim(p);
        }
    }

    /** Klare Sicht: kurze Feuerresistenz ohne Partikel und ohne Symbol, laufend erneuert. */
    private void vision(Player p) {
        if (!cfg().skullLavaVision || this.age % 10 != 0) return;
        PotionEffect cur = p.getPotionEffect(PotionEffectType.FIRE_RESISTANCE);
        if (cur != null && (cur.getDuration() > 40 || cur.getDuration() == PotionEffect.INFINITE_DURATION)) return;   // eigener Trank laeuft
        p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 30, 0, true, false, false));
    }

    private void heal(Player p, long now) {
        RewardConfig c = cfg();
        if (c.skullHealAmount <= 0 || now % c.skullHealIntervalTicks != 0) return;
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        double cap = max == null ? 20 : max.getValue();
        if (p.getHealth() >= cap) return;
        EntityRegainHealthEvent ev = new EntityRegainHealthEvent(p, c.skullHealAmount, EntityRegainHealthEvent.RegainReason.CUSTOM);
        Bukkit.getPluginManager().callEvent(ev);
        if (ev.isCancelled() || ev.getAmount() <= 0) return;
        p.setHealth(Math.min(cap, p.getHealth() + ev.getAmount()));
        Location at = p.getLocation().add(0, 1.0, 0);
        p.getWorld().spawnParticle(Particle.LAVA, at, 3, 0.3, 0.4, 0.3, 0);
        p.getWorld().spawnParticle(Particle.FLAME, at, 6, 0.3, 0.5, 0.3, 0.02);
        p.playSound(p.getLocation(), "minecraft:block.lava.pop", SoundCategory.PLAYERS, 0.6f, 0.7f);
    }

    /**
     * Schwimmen wie im Wasser. Vorwaerts geht in Blickrichtung (auch schraeg nach oben/unten), Seitwaerts und
     * Rueckwaerts waagrecht, Springen hoch, Schleichen runter. Ragt der Kopf schon aus der Lava, hebt Springen
     * einen ueber den Rand.
     */
    private void swim(Player p) {
        RewardConfig c = cfg();
        Input in = p.getCurrentInput();
        Location loc = p.getLocation();
        double yaw = Math.toRadians(loc.getYaw());
        Vector flat = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vector dir = new Vector();
        if (in.isForward()) dir.add(loc.getDirection());
        if (in.isBackward()) dir.subtract(flat);
        if (in.isRight()) dir.add(right);
        if (in.isLeft()) dir.subtract(right);
        if (in.isJump()) dir.setY(dir.getY() + 1);
        if (in.isSneak()) dir.setY(dir.getY() - 1);

        UUID id = p.getUniqueId();
        Vector last = this.swim.getOrDefault(id, p.getVelocity());
        Vector target;
        if (dir.lengthSquared() < 1.0E-4) {
            // keine Eingabe: auslaufen lassen und langsam absinken
            target = last.clone().multiply(0.6);
            target.setY(Math.max(-c.skullSinkSpeed, target.getY() - 0.01));
        } else {
            double speed = (in.isSprint() || p.isSprinting()) ? c.skullSprintSpeed : c.skullSwimSpeed;
            target = dir.normalize().multiply(speed);
            Material eye = p.getEyeLocation().getBlock().getType();
            if (in.isJump() && eye != Material.LAVA) target.setY(Math.max(target.getY(), 0.34));   // ueber den Rand heben
        }
        Vector v = last.clone().add(target.clone().subtract(last).multiply(0.5));
        this.swim.put(id, v);
        p.setVelocity(v);
        p.setFallDistance(0);
        if (this.age % 8 == 0 && v.lengthSquared() > 0.005) {
            p.getWorld().spawnParticle(Particle.LAVA, loc.clone().add(0, 0.5, 0), 1, 0.2, 0.2, 0.2, 0);
        }
    }

    // =====================================================================
    // Kein Lava- und Feuerschaden, kein Entzuenden
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause != EntityDamageEvent.DamageCause.LAVA && cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK) return;
        boolean inLava = cause == EntityDamageEvent.DamageCause.LAVA || p.isInLava();
        if (!(inLava ? wearing(p) : protectedNow(p))) return;
        event.setCancelled(true);
        p.setFireTicks(0);
        this.lastInLava.put(p.getUniqueId(), p.getWorld().getGameTime());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (event instanceof org.bukkit.event.entity.EntityCombustByEntityEvent
                || event instanceof org.bukkit.event.entity.EntityCombustByBlockEvent byBlock && byBlock.getCombuster() != null
                && byBlock.getCombuster().getType() != Material.LAVA) return;   // Feuerangriffe zuenden weiter
        if (p.isInLava() ? wearing(p) : protectedNow(p)) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.lastInLava.remove(event.getPlayer().getUniqueId());
        this.swim.remove(event.getPlayer().getUniqueId());
    }

    void clear() {
        this.lastInLava.clear();
        this.swim.clear();
    }
}
