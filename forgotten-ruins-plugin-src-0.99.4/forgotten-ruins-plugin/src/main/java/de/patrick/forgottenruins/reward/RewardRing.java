package de.patrick.forgottenruins.reward;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BL10: Ring des Ophaniel in der zweiten Hand.
 * <ul>
 *   <li>leuchtet die Umgebung hell aus: ein unsichtbarer Lichtblock wandert am Kopf des Traegers mit</li>
 *   <li>lenkt Pfeile und andere Geschosse, die auf den Traeger zufliegen, einmal leicht ab</li>
 *   <li>schaedliche Effekte auf den Traeger wirken nur halb so lange</li>
 * </ul>
 */
final class RewardRing implements Listener {

    private final RewardManager manager;
    private final NamespacedKey keyLight;
    /** Spieler -> Block, in dem gerade sein Licht steht (und ob dort vorher Wasser war). */
    private final Map<UUID, Lamp> lamps = new HashMap<>();
    /** schon abgelenkte Geschosse (jedes nur einmal) */
    private final Set<UUID> deflected = new HashSet<>();
    /** Gerade fuegt der Ring selbst einen gekuerzten Effekt hinzu (nicht noch einmal kuerzen). */
    private boolean applying;
    private int age;
    /** 0.87: sichtbarer Ring, der um den Traeger kreist. */
    private final RingHalo halo;

    private record Lamp(Block block, boolean water) {}

    RewardRing(RewardManager manager) {
        this.manager = manager;
        this.keyLight = new NamespacedKey(manager.plugin(), "ring_light");
        this.halo = new RingHalo(manager);
        de.patrick.forgottenruins.Deflection.setHandler(this::deflectCustom);
    }

    /**
     * Geschosse des Plugins (Lichtbaelle von Statuen und Dienern, Lavabrocken): Kommt eines einem Traeger naeher als
     * deflect-range und fliegt auf ihn zu, wird es mit deflect-chance um deflect-degrees abgelenkt. Bosse rufen das nicht auf.
     */
    private org.bukkit.util.Vector deflectCustom(Location pos, org.bukkit.util.Vector v) {
        double range = cfg().ringDeflectRange;
        if (range <= 0 || cfg().ringDeflectDegrees <= 0) return null;
        for (Player p : pos.getWorld().getPlayers()) {
            Location c = p.getLocation().add(0, 1.0, 0);
            if (c.distanceSquared(pos) > range * range || p.isDead() || !wears(p)) continue;
            Vector to = c.toVector().subtract(pos.toVector());
            if (to.dot(v) <= 0) continue;
            // AR6: einmal wuerfeln. Unveraenderte Geschwindigkeit zurueck = "entschieden, nicht abgelenkt",
            // damit der Aufrufer nicht in jedem Tick neu fragt.
            if (Math.random() >= deflectChance(p)) return v.clone();
            pos.getWorld().spawnParticle(Particle.END_ROD, pos, 6, 0.1, 0.1, 0.1, 0.03);
            pos.getWorld().playSound(pos, "minecraft:block.amethyst_block.chime", SoundCategory.PLAYERS, 0.8f, 1.6f);
            this.halo.flare(p);
            return de.patrick.forgottenruins.Deflection.turnAway(v, to, Math.toRadians(cfg().ringDeflectDegrees));
        }
        return null;
    }

    /** 0.89: mit dem Auge in der Haupthand hoehere Ablenkchance. */
    private double deflectChance(Player p) {
        return this.manager.holyPair(p) ? cfg().pairDeflectChance : cfg().ringDeflectChance;
    }

    private RewardConfig cfg() {
        return this.manager.config();
    }

    /** Traegt der Spieler den echten Ring in der zweiten Hand? */
    boolean wears(Player p) {
        ItemStack off = p.getInventory().getItemInOffHand();
        RewardItems items = this.manager.items();
        return items.is(off, RewardType.RING) && this.manager.registry().isGenuine(RewardType.RING, items.idOf(off));
    }

    void tick() {
        this.age++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean on = !p.isDead() && wears(p);
            if (this.age % 2 == 0) {
                if (on) light(p);
                else douse(p);
            }
            if (on) deflect(p);
            this.halo.update(p, on);
            if (on && this.age % 10 == 0) {
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1.0, 0), 1, 0.35, 0.4, 0.35, 0.005);
            }
        }
        if (this.age % 200 == 0) this.deflected.removeIf(id -> Bukkit.getEntity(id) == null);
    }

    void clear() {
        this.halo.clear();
        for (UUID id : new HashSet<>(this.lamps.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) douse(p);
            else removeLamp(this.lamps.remove(id));
        }
    }

    // =====================================================================
    // Licht
    // =====================================================================

    private void light(Player p) {
        Block target = lightSpot(p);
        Lamp cur = this.lamps.get(p.getUniqueId());
        if (cur != null && cur.block().equals(target)) return;
        if (cur != null) removeLamp(cur);
        if (target == null) {
            this.lamps.remove(p.getUniqueId());
            p.getPersistentDataContainer().remove(this.keyLight);
            return;
        }
        boolean water = target.getType() == Material.WATER;
        Light light = (Light) Material.LIGHT.createBlockData();
        light.setLevel(Math.max(1, Math.min(15, cfg().ringLightLevel)));
        light.setWaterlogged(water);
        target.setBlockData(light, false);
        this.lamps.put(p.getUniqueId(), new Lamp(target, water));
        Location l = target.getLocation();
        p.getPersistentDataContainer().set(this.keyLight, PersistentDataType.STRING,
                l.getWorld().getName() + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ() + ";" + water);
    }

    /** Freier Block am Kopf, sonst an den Fuessen (Luft oder stilles Wasser). */
    private static Block lightSpot(Player p) {
        Block head = p.getEyeLocation().getBlock();
        if (free(head)) return head;
        Block feet = p.getLocation().getBlock();
        return free(feet) ? feet : null;
    }

    private static boolean free(Block b) {
        Material m = b.getType();
        if (m == Material.AIR || m == Material.CAVE_AIR || m == Material.LIGHT) return true;
        return m == Material.WATER && b.getBlockData() instanceof Levelled lv && lv.getLevel() == 0;
    }

    private void douse(Player p) {
        Lamp cur = this.lamps.remove(p.getUniqueId());
        if (cur != null) removeLamp(cur);
        p.getPersistentDataContainer().remove(this.keyLight);
    }

    private static void removeLamp(Lamp lamp) {
        if (lamp == null || lamp.block().getType() != Material.LIGHT) return;
        lamp.block().setType(lamp.water() ? Material.WATER : Material.AIR, false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        douse(event.getPlayer());
        this.halo.remove(event.getPlayer().getUniqueId());
    }

    /** Nach einem Absturz des Servers: Licht vom letzten Mal entfernen. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        String s = p.getPersistentDataContainer().get(this.keyLight, PersistentDataType.STRING);
        if (s == null) return;
        p.getPersistentDataContainer().remove(this.keyLight);
        try {
            String[] a = s.split(";");
            World w = Bukkit.getWorld(a[0]);
            if (w == null) return;
            removeLamp(new Lamp(w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])), Boolean.parseBoolean(a[4])));
        } catch (RuntimeException ignored) {
            // kaputter Eintrag: nichts zu tun
        }
    }

    // =====================================================================
    // Geschosse ablenken
    // =====================================================================

    private void deflect(Player p) {
        double range = cfg().ringDeflectRange;
        if (range <= 0 || cfg().ringDeflectDegrees <= 0) return;
        Location center = p.getLocation().add(0, 1.0, 0);
        for (Projectile proj : p.getWorld().getNearbyEntitiesByType(Projectile.class, center, range)) {
            if (this.deflected.contains(proj.getUniqueId())) continue;
            if (proj.getShooter() instanceof Entity e && e.getUniqueId().equals(p.getUniqueId())) continue;
            Vector v = proj instanceof Fireball f ? f.getAcceleration() : proj.getVelocity();
            if (v.lengthSquared() < 1.0E-4) continue;
            Vector to = center.toVector().subtract(proj.getLocation().toVector());
            if (to.dot(v) <= 0) continue;                                  // fliegt weg
            this.deflected.add(proj.getUniqueId());                       // jedes Geschoss nur einmal wuerfeln
            if (Math.random() >= deflectChance(p)) continue;               // AR6: 50 %, mit Auge 75 % (0.89)
            double rad = Math.toRadians(cfg().ringDeflectDegrees);
            Vector turned = de.patrick.forgottenruins.Deflection.turnAway(v, to, rad);
            if (proj instanceof Fireball f) {
                f.setAcceleration(turned);
                f.setVelocity(de.patrick.forgottenruins.Deflection.turnAway(f.getVelocity(), to, rad));
            } else {
                proj.setVelocity(turned);
            }
            World w = proj.getWorld();
            w.spawnParticle(Particle.END_ROD, proj.getLocation(), 6, 0.1, 0.1, 0.1, 0.03);
            w.playSound(proj.getLocation(), "minecraft:block.amethyst_block.chime", SoundCategory.PLAYERS, 0.8f, 1.6f);
            this.halo.flare(p);                                            // 0.88: Ring dreht schnell, Augen leuchten
        }
    }

    // =====================================================================
    // Schaedliche Effekte halbieren
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        if (this.applying || !(event.getEntity() instanceof Player p)) return;
        if (event.getAction() != EntityPotionEffectEvent.Action.ADDED && event.getAction() != EntityPotionEffectEvent.Action.CHANGED) return;
        PotionEffect e = event.getNewEffect();
        if (e == null || e.getType().getCategory() != PotionEffectTypeCategory.HARMFUL || e.isInfinite()) return;
        if (!wears(p)) return;
        int duration = Math.max(1, (int) Math.round(e.getDuration() * cfg().ringDebuffFactor));
        if (duration >= e.getDuration()) return;
        PotionEffect old = event.getOldEffect();
        if (old != null && old.getAmplifier() == e.getAmplifier() && old.getDuration() >= duration) {
            event.setCancelled(true);                                      // laeuft schon laenger als die halbe neue Dauer
            return;
        }
        event.setCancelled(true);
        this.applying = true;
        try {
            p.addPotionEffect(e.withDuration(duration));
        } finally {
            this.applying = false;
        }
    }
}
