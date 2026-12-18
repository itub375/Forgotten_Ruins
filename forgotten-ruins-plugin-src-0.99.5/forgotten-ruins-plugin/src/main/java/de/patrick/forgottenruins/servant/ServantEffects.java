package de.patrick.forgottenruins.servant;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueAbilities;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Geschosse und Flaecheneffekte der Diener (Phase 6.3): Lichtbaelle, heilige Druckwelle, Feuerkreis, Feuerspur.
 * Alles trifft nur Spieler im Ueberlebens- oder Abenteuermodus, nie andere Diener oder Statuen.
 * Das Feuer ist nur zu sehen (Block-Displays), es setzt keine echten Bloecke in Brand.
 */
public final class ServantEffects {

    public static final Key HOLY_DAMAGE = Key.key("forgotten_ruins", "servant_holy");
    public static final Key CLAW_DAMAGE = Key.key("forgotten_ruins", "servant_claw");
    public static final Key FIRE_DAMAGE = Key.key("forgotten_ruins", "servant_fire");

    /** Segmente des Feuerkreises (Block-Displays). */
    private static final int FIRE_RING_SEGMENTS = 40;
    /** Lichtbaelle verloeschen spaetestens nach so vielen Ticks. */
    private static final int LIGHT_BALL_MAX_LIFE = 120;
    private static final Particle.DustOptions GOLD_DUST = new Particle.DustOptions(Color.fromRGB(255, 214, 110), 1.3f);

    private final ServantManager manager;
    private final List<LightBall> balls = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();
    private final List<TrailSegment> trail = new ArrayList<>();
    private int age;
    /** Andere Verursacher (Satan, Phase 6.6) mit ihrem Schadensfaktor. */
    private final java.util.Map<UUID, Entity> foreignOwners = new java.util.HashMap<>();
    private final java.util.Map<UUID, Double> foreignMultiplier = new java.util.HashMap<>();

    ServantEffects(ServantManager manager) {
        this.manager = manager;
    }

    private Balance balance() {
        return this.manager.balance();
    }

    // =====================================================================
    // Schaden
    // =====================================================================

    /** Schaden mit eigener Schadensart (Todesmeldung), der Diener als Verursacher. Schild und Ruestung wirken. */
    void hurt(Player p, double amount, Key typeKey, Entity owner) {
        Servant from = owner == null ? null : this.manager.get(owner.getUniqueId());
        if (from != null) amount *= from.options().damageMultiplier();
        else if (owner != null) amount *= this.foreignMultiplier.getOrDefault(owner.getUniqueId(), 1.0);
        hurtRaw(p, amount, typeKey, owner);
    }

    /** Ohne Schadensfaktor (der Verursacher hat ihn schon eingerechnet). */
    private void hurtRaw(Player p, double amount, Key typeKey, Entity owner) {
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(typeKey);
        if (type == null) type = DamageType.MOB_ATTACK;
        DamageSource.Builder src = DamageSource.builder(type);
        if (owner != null && owner.isValid()) src.withCausingEntity(owner).withDirectEntity(owner);
        else src.withDamageLocation(p.getLocation());
        p.damage(amount, src.build());
    }

    private Entity owner(UUID id) {
        Servant s = this.manager.get(id);
        if (s != null) return s.body();
        Entity e = this.foreignOwners.get(id);
        return e != null && e.isValid() ? e : null;
    }

    private void register(Entity owner, double damageMultiplier) {
        this.foreignOwners.put(owner.getUniqueId(), owner);
        this.foreignMultiplier.put(owner.getUniqueId(), damageMultiplier);
    }

    /** Feuerkreis fuer einen anderen Verursacher (Satan). */
    public void fireRingFrom(Entity owner, Location center, double radiusFactor, double damageMultiplier) {
        register(owner, damageMultiplier);
        Balance b = balance();
        Location c = center.clone();
        Ring ring = new Ring(owner.getUniqueId(), c, true, b.fireRingRadius * radiusFactor, Math.max(0.05, b.fireRingSpeed), 1.0);
        for (int i = 0; i < FIRE_RING_SEGMENTS; i++) ring.segments.add(fireDisplay(segmentPos(c, i, ring.radius), 0.9f));
        this.rings.add(ring);
        World w = c.getWorld();
        w.playSound(c, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.8f, 0.5f);
        w.playSound(c, "minecraft:item.firecharge.use", SoundCategory.HOSTILE, 1.5f, 0.4f);
        w.spawnParticle(Particle.LAVA, c.clone().add(0, 0.3, 0), 16, 0.8, 0.1, 0.8, 0);
    }

    /** Ein Stueck brennende Spur fuer einen anderen Verursacher (Satan). */
    public void trailFrom(Entity owner, Location at, double damageMultiplier) {
        register(owner, damageMultiplier);
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        this.trail.add(new TrailSegment(owner.getUniqueId(), l, fireDisplay(l, 1.0f)));
    }

    /** Schaden durch einen anderen Verursacher, mit Todesmeldung der Diener (z. B. servant_fire). Betrag schon fertig. */
    public void hurtFrom(Player p, double amount, Key type, Entity owner) {
        hurtRaw(p, amount, type, owner);
    }

    // =====================================================================
    // Lichtball (Engel v0)
    // =====================================================================

    private static final class LightBall {
        final ItemDisplay display;
        final UUID owner;
        final Location pos;
        final Vector velocity;
        final double damage;
        final double maxDistance;
        int life;
        boolean deflected;

        LightBall(ItemDisplay display, UUID owner, Location pos, Vector velocity, double damage, double maxDistance) {
            this.maxDistance = maxDistance;
            this.display = display;
            this.owner = owner;
            this.pos = pos;
            this.velocity = velocity;
            this.damage = damage;
        }
    }

    void lightBall(Servant s, Location from, Player target) {
        Balance b = balance();
        lightBall(s, from, target, b.lightBallServantDamage, b.lightBallServantSpeed, 0.0, 0.45);
    }

    /**
     * Lichtball mit eigenen Werten (D1: Salve, kleiner, schneller, etwas gestreut).
     * @param spread zufaellige Abweichung der Richtung (0 = genau auf das Ziel)
     */
    void lightBall(Servant s, Location from, Player target, double damage, double speedValue, double spread, double size) {
        double speed = Math.max(0.05, speedValue);
        Location eye = de.patrick.forgottenruins.lab.LabZones.aim(s == null ? null : s.body(), target.getEyeLocation());   // 0.84.1 Labor: gerade nach vorn
        boolean lab = de.patrick.forgottenruins.lab.LabZones.puppet(s == null ? null : s.body());
        double flight = from.distance(eye) / speed;
        Vector aim = eye.toVector().subtract(new Vector(0, 0.4, 0))
                .add(lab ? new Vector() : target.getVelocity().clone().setY(0).multiply(Math.min(flight, 20) * 0.6));
        Vector dir = aim.subtract(from.toVector());
        if (dir.lengthSquared() < 1.0E-4) return;
        dir.normalize();
        if (spread > 0) {
            java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
            dir.add(new Vector(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).multiply(spread)).normalize();
        }
        ItemStack model = ItemStack.of(Material.PAPER);
        model.setData(DataComponentTypes.ITEM_MODEL, StatueAbilities.LIGHT_BALL_MODEL);
        Location spawnAt = from.clone();
        spawnAt.setYaw(0);
        spawnAt.setPitch(0);
        ItemDisplay d = from.getWorld().spawn(spawnAt, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(model);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.CENTER);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(1);
            e.setViewRange(1.0f);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f((float) (size * s.sizeFactor())), new AxisAngle4f()));
        });
        this.balls.add(new LightBall(d, s.body().getUniqueId(), from.clone(), dir.multiply(speed), damage, s.lightBallReach() + 4));
        World w = from.getWorld();
        w.playSound(from, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 1.4f, 1.7f);
        w.playSound(from, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 0.4f, 2.0f);
        w.spawnParticle(Particle.END_ROD, from, 8, 0.15, 0.15, 0.15, 0.05);
    }

    private boolean stepBall(LightBall ball) {
        World w = ball.pos.getWorld();
        if (!ball.deflected) {                                             // BL10: Ring des Ophaniel
            Vector nv = de.patrick.forgottenruins.Deflection.check(ball.pos, ball.velocity);
            if (nv != null) {
                ball.velocity.copy(nv);
                ball.deflected = true;
            }
        }
        double len = ball.velocity.length();
        Vector dir = ball.velocity.clone().normalize();
        de.patrick.forgottenruins.lab.LabZones.sphere(owner(ball.owner), ball.pos, 0.25);           // 0.84 Labor: Flugbahn (Trefferbreite)
        RayTraceResult hit = w.rayTrace(ball.pos, dir, len, FluidCollisionMode.NEVER, true, 0.25,
                e -> e instanceof Player p && Servant.isFair(p), de.patrick.forgottenruins.ShootThrough::collides);
        if (hit != null && (hit.getHitEntity() != null || hit.getHitBlock() != null)) {
            ball.pos.setX(hit.getHitPosition().getX());
            ball.pos.setY(hit.getHitPosition().getY());
            ball.pos.setZ(hit.getHitPosition().getZ());
            if (hit.getHitEntity() instanceof Player victim) {
                hurt(victim, ball.damage, HOLY_DAMAGE, owner(ball.owner));
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0, false, true, true));
            }
            w.spawnParticle(Particle.END_ROD, ball.pos, 14, 0.2, 0.2, 0.2, 0.08);
            w.spawnParticle(Particle.FLASH, ball.pos, 1, 0, 0, 0, 0, Color.WHITE);
            w.playSound(ball.pos, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.0f, 1.5f);
            return true;
        }
        ball.pos.add(ball.velocity);
        Location to = ball.pos.clone();
        to.setYaw(0);
        to.setPitch(0);
        ball.display.teleport(to);
        w.spawnParticle(Particle.END_ROD, ball.pos, 1, 0.03, 0.03, 0.03, 0.005);
        return false;
    }

    // =====================================================================
    // Ringe: heilige Druckwelle (Engel v1) und Feuerkreis (Teufel v1)
    // =====================================================================

    private static final class Ring {
        final UUID owner;
        final Location center;
        final boolean fire;
        final double max, speed;
        final Set<UUID> hit = new HashSet<>();
        final List<BlockDisplay> segments = new ArrayList<>();
        double radius;

        Ring(UUID owner, Location center, boolean fire, double max, double speed, double start) {
            this.owner = owner;
            this.center = center;
            this.fire = fire;
            this.max = max;
            this.speed = speed;
            this.radius = start;
        }
    }

    /** Heilige Druckwelle: ein Lichtring breitet sich schnell aus, stoesst weg und macht leichten Schaden. */
    void holyWave(Servant s, Location center, double radiusFactor) {
        Balance b = balance();
        Location c = center.clone();
        this.rings.add(new Ring(s.body().getUniqueId(), c, false, b.shockwaveRadius * radiusFactor, 0.55, 0.5));
        World w = c.getWorld();
        w.playSound(c, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 1.2f, 1.6f);
        w.playSound(c, "minecraft:entity.evoker.cast_spell", SoundCategory.HOSTILE, 1.0f, 1.3f);
        w.spawnParticle(Particle.FLASH, c.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
    }

    /** Feuerkreis: ein Ring aus Flammen waechst vom Diener aus. Darueber springen oder rechtzeitig Abstand halten. */
    void fireRing(Servant s, Location center, double radiusFactor) {
        Balance b = balance();
        Location c = center.clone();
        Ring ring = new Ring(s.body().getUniqueId(), c, true, b.fireRingRadius * radiusFactor, Math.max(0.05, b.fireRingSpeed), 1.0);
        World w = c.getWorld();
        for (int i = 0; i < FIRE_RING_SEGMENTS; i++) {
            ring.segments.add(fireDisplay(segmentPos(c, i, ring.radius), 0.9f));
        }
        this.rings.add(ring);
        w.playSound(c, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.4f, 0.6f);
        w.playSound(c, "minecraft:item.firecharge.use", SoundCategory.HOSTILE, 1.2f, 0.5f);
        w.spawnParticle(Particle.LAVA, c.clone().add(0, 0.3, 0), 10, 0.6, 0.1, 0.6, 0);
    }

    private static Location segmentPos(Location c, int i, double r) {
        double a = Math.PI * 2 * i / FIRE_RING_SEGMENTS;
        Location l = c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    /** Sichtbares Feuer, mittig auf der Stelle, ohne echten Feuerblock. */
    private static BlockDisplay fireDisplay(Location at, float size) {
        return at.getWorld().spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(Material.FIRE.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(-size / 2f, 0f, -size / 2f), new AxisAngle4f(),
                    new Vector3f(size, size * 1.1f, size), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(1);
            e.setViewRange(1.0f);
        });
    }

    private boolean stepRing(Ring ring) {
        double before = ring.radius;
        ring.radius = Math.min(ring.max, ring.radius + ring.speed);
        World w = ring.center.getWorld();
        Balance b = balance();
        // Bild
        if (ring.fire) {
            for (int i = 0; i < ring.segments.size(); i++) ring.segments.get(i).teleport(segmentPos(ring.center, i, ring.radius));
            if (this.age % 2 == 0) {
                double a = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
                w.spawnParticle(Particle.FLAME, ring.center.clone().add(Math.cos(a) * ring.radius, 0.3, Math.sin(a) * ring.radius),
                        3, 0.2, 0.2, 0.2, 0.01);
            }
        } else {
            int n = (int) Math.max(12, ring.radius * 9);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                Location l = ring.center.clone().add(Math.cos(a) * ring.radius, 0.15, Math.sin(a) * ring.radius);
                if (i % 3 == 0) w.spawnParticle(Particle.END_ROD, l, 1, 0, 0.05, 0, 0);
                else w.spawnParticle(Particle.DUST, l, 1, 0, 0.05, 0, 0, GOLD_DUST);
            }
        }
        // Treffer: alle, ueber die die Front in diesem Tick gelaufen ist
        Entity owner = owner(ring.owner);
        de.patrick.forgottenruins.lab.LabZones.ring(owner, ring.center, Math.max(0, before - 0.6), ring.radius + 0.6);   // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!Servant.isFair(p) || ring.hit.contains(p.getUniqueId())) continue;
            Location pl = p.getLocation();
            double dy = pl.getY() - ring.center.getY();
            if (dy < -1.5 || dy > 2.5) continue;
            double dx = pl.getX() - ring.center.getX(), dz = pl.getZ() - ring.center.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < before - 0.6 || d > ring.radius + 0.6) continue;
            if (ring.fire && !p.isOnGround() && dy > 0.45) continue;      // drueber gesprungen
            ring.hit.add(p.getUniqueId());
            if (ring.fire) {
                hurt(p, b.fireRingDamage, FIRE_DAMAGE, owner);
                p.setFireTicks(Math.max(p.getFireTicks(), b.fireRingFireTicks));
            } else {
                hurt(p, b.shockwaveDamage, HOLY_DAMAGE, owner);
                Vector push = d < 0.1 ? new Vector(1, 0, 0) : new Vector(dx, 0, dz).normalize();
                p.setVelocity(push.multiply(b.shockwaveKnockback).setY(0.45));
                w.spawnParticle(Particle.END_ROD, pl.clone().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.05);
            }
        }
        if (ring.radius >= ring.max) {
            for (BlockDisplay d : ring.segments) {
                w.spawnParticle(Particle.LARGE_SMOKE, d.getLocation().add(0, 0.4, 0), 1, 0.1, 0.1, 0.1, 0.01);
                d.remove();
            }
            ring.segments.clear();
            return true;
        }
        return false;
    }

    // =====================================================================
    // Feuerspur (Teufel v2)
    // =====================================================================

    private static final class TrailSegment {
        final UUID owner;
        final Location at;
        final BlockDisplay display;
        int life;

        TrailSegment(UUID owner, Location at, BlockDisplay display) {
            this.owner = owner;
            this.at = at;
            this.display = display;
        }
    }

    void trailSegment(Servant s, Location at) {
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        this.trail.add(new TrailSegment(s.body().getUniqueId(), l, fireDisplay(l, 1.0f)));
    }

    private boolean stepTrail(TrailSegment seg) {
        Balance b = balance();
        World w = seg.at.getWorld();
        if (++seg.life >= b.fireTrailTicks) {
            w.spawnParticle(Particle.LARGE_SMOKE, seg.at.clone().add(0, 0.3, 0), 2, 0.2, 0.1, 0.2, 0.01);
            seg.display.remove();
            return true;
        }
        if (seg.life % 6 == 0) w.spawnParticle(Particle.FLAME, seg.at.clone().add(0, 0.3, 0), 1, 0.25, 0.1, 0.25, 0.01);
        if (seg.life % 10 != 0) return false;                       // Schaden alle halbe Sekunde
        Entity owner = owner(seg.owner);
        de.patrick.forgottenruins.lab.LabZones.box(owner, seg.at, 0.8);                               // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!Servant.isFair(p)) continue;
            Location pl = p.getLocation();
            if (Math.abs(pl.getX() - seg.at.getX()) <= 0.8 && Math.abs(pl.getZ() - seg.at.getZ()) <= 0.8
                    && pl.getY() - seg.at.getY() > -0.6 && pl.getY() - seg.at.getY() < 1.0) {
                hurt(p, b.fireTrailDamage, FIRE_DAMAGE, owner);
                p.setFireTicks(Math.max(p.getFireTicks(), b.fireTrailFireTicks));
            }
        }
        return false;
    }

    // =====================================================================
    // D7: Vulkan (Teufel v1) – Lavabrocken fliegen hoch und fallen im Umkreis herab
    // =====================================================================

    private static final class Bomb {
        final BlockDisplay display;
        final UUID owner;
        final Location pos;
        final Vector velocity;
        final double damage, radius;
        final int burnTicks;
        int life;
        boolean deflected;

        Bomb(BlockDisplay display, UUID owner, Location pos, Vector velocity, double damage, double radius, int burnTicks) {
            this.display = display;
            this.owner = owner;
            this.pos = pos;
            this.velocity = velocity;
            this.damage = damage;
            this.radius = radius;
            this.burnTicks = burnTicks;
        }
    }

    private final List<Bomb> bombs = new ArrayList<>();
    private static final double BOMB_GRAVITY = 0.06;

    /**
     * Vulkan: {@code count} Lavabrocken steil nach oben, in alle Richtungen verteilt. Einer faellt immer in die Naehe
     * des Ziels, die anderen zufaellig im Umkreis {@code reach}.
     */
    void volcano(Servant s, Location from, Player target, int count, double reach, double damage, double radius, int burnTicks) {
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        World w = from.getWorld();
        Location start = from.clone().add(0, 1.6 * s.options().scale(), 0);
        for (int i = 0; i < count; i++) {
            double tx, tz;
            if (i == 0 && target != null) {
                tx = target.getX() + r.nextDouble(-1.2, 1.2);
                tz = target.getZ() + r.nextDouble(-1.2, 1.2);
            } else {
                double a = Math.PI * 2 * i / count + r.nextDouble(-0.3, 0.3);
                double d = 2.5 + r.nextDouble() * Math.max(0.5, reach - 2.5);
                tx = from.getX() + Math.cos(a) * d;
                tz = from.getZ() + Math.sin(a) * d;
            }
            // Flugzeit so, dass der Brocken hoch steigt (vy) und am Ziel auf Bodenhoehe ankommt
            double vy = 0.75 + r.nextDouble() * 0.2;
            double dy = from.getY() - start.getY();
            double tFlight = (vy + Math.sqrt(Math.max(0, vy * vy - 2 * BOMB_GRAVITY * dy))) / BOMB_GRAVITY;
            Vector v = new Vector((tx - start.getX()) / tFlight, vy, (tz - start.getZ()) / tFlight);
            Location at = start.clone();
            at.setYaw(0);
            at.setPitch(0);
            BlockDisplay d = w.spawn(at, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock(Material.MAGMA_BLOCK.createBlockData());
                e.setBrightness(new Display.Brightness(15, 15));
                e.setTeleportDuration(1);
                e.setViewRange(1.0f);
                e.setTransformation(new Transformation(new Vector3f(-0.22f, -0.22f, -0.22f), new AxisAngle4f(),
                        new Vector3f(0.44f), new AxisAngle4f()));
            });
            this.bombs.add(new Bomb(d, s.body().getUniqueId(), start.clone(), v, damage, radius, burnTicks));
        }
        w.playSound(from, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.5f, 0.5f);
        w.playSound(from, "minecraft:block.lava.extinguish", SoundCategory.HOSTILE, 1.2f, 0.6f);
        w.spawnParticle(Particle.LAVA, start, 16, 0.4, 0.3, 0.4, 0);
        w.spawnParticle(Particle.LARGE_SMOKE, start, 12, 0.4, 0.4, 0.4, 0.05);
    }

    /** True = eingeschlagen. */
    private boolean stepBomb(Bomb b) {
        World w = b.pos.getWorld();
        if (!b.deflected) {                                                // BL10: Ring des Ophaniel
            Vector nv = de.patrick.forgottenruins.Deflection.check(b.pos, b.velocity);
            if (nv != null) {
                b.velocity.copy(nv);
                b.deflected = true;
            }
        }
        b.velocity.setY(b.velocity.getY() - BOMB_GRAVITY);
        double len = b.velocity.length();
        RayTraceResult hit = w.rayTrace(b.pos, b.velocity.clone().normalize(), len, FluidCollisionMode.ALWAYS, true, 0.25,
                e -> e instanceof Player p && Servant.isFair(p));
        if (hit != null) {
            Location at = hit.getHitPosition().toLocation(w);
            de.patrick.forgottenruins.lab.LabZones.sphere(owner(b.owner), at, b.radius + 0.5);          // 0.84 Labor
            for (Player p : w.getPlayers()) {
                if (!Servant.isFair(p)) continue;
                if (p.getLocation().add(0, 0.9, 0).distanceSquared(at) <= (b.radius + 0.5) * (b.radius + 0.5)) {
                    hurt(p, b.damage, FIRE_DAMAGE, owner(b.owner));
                    p.setFireTicks(Math.max(p.getFireTicks(), b.burnTicks));
                }
            }
            w.spawnParticle(Particle.LAVA, at, 10, 0.4, 0.2, 0.4, 0);
            w.spawnParticle(Particle.FLAME, at, 20, 0.5, 0.3, 0.5, 0.05);
            w.spawnParticle(Particle.LARGE_SMOKE, at, 8, 0.4, 0.3, 0.4, 0.02);
            w.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.6f, 1.5f);
            return true;
        }
        b.pos.add(b.velocity);
        Location to = b.pos.clone();
        to.setYaw(0);
        to.setPitch(0);
        b.display.teleport(to);
        w.spawnParticle(Particle.FLAME, b.pos, 1, 0.05, 0.05, 0.05, 0.005);
        if (b.life % 3 == 0) w.spawnParticle(Particle.SMOKE, b.pos, 1, 0.05, 0.05, 0.05, 0.005);
        return false;
    }

    /**
     * D8: Feueratem (Teufel v2). Ein Kegel aus Flammen vor dem Diener, Schaden fuer alle Spieler darin.
     * @param hit true = in diesem Tick Schaden austeilen (sonst nur Flammen)
     */
    void breath(Servant s, Location mouth, Vector dir, double range, double halfAngleDeg, boolean hit, double damage, int burnTicks) {
        World w = mouth.getWorld();
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        Vector d = dir.clone().normalize();
        double spread = Math.tan(Math.toRadians(halfAngleDeg));
        for (int i = 0; i < 6; i++) {
            Vector v = d.clone().add(new Vector(r.nextGaussian(), r.nextGaussian() * 0.6, r.nextGaussian()).multiply(spread * 0.5))
                    .normalize().multiply(0.35 + r.nextDouble() * 0.35);
            w.spawnParticle(Particle.FLAME, mouth, 0, v.getX(), v.getY(), v.getZ(), 1.0);
        }
        if (r.nextInt(3) == 0) {
            Vector v = d.clone().multiply(0.25);
            w.spawnParticle(Particle.LARGE_SMOKE, mouth, 0, v.getX(), v.getY() + 0.05, v.getZ(), 1.0);
        }
        if (!hit) return;
        double cos = Math.cos(Math.toRadians(halfAngleDeg));
        de.patrick.forgottenruins.lab.LabZones.cone(s.body(), mouth.clone().subtract(0, 0.9, 0), d, range, halfAngleDeg);   // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!Servant.isFair(p)) continue;
            Vector to = p.getLocation().add(0, 0.9, 0).toVector().subtract(mouth.toVector());
            double dist = to.length();
            if (dist > range || dist < 0.1) continue;
            if (to.multiply(1.0 / dist).dot(d) < cos) continue;
            if (!s.body().hasLineOfSight(p)) continue;
            hurt(p, damage, FIRE_DAMAGE, s.body());
            p.setFireTicks(Math.max(p.getFireTicks(), burnTicks));
        }
    }

    // =====================================================================
    // Tick
    // =====================================================================

    void tick() {
        this.age++;
        for (Iterator<Bomb> it = this.bombs.iterator(); it.hasNext(); ) {
            Bomb b = it.next();
            if (!b.display.isValid() || ++b.life > 160 || !b.pos.isChunkLoaded() || stepBomb(b)) {
                b.display.remove();
                it.remove();
            }
        }
        for (Iterator<LightBall> it = this.balls.iterator(); it.hasNext(); ) {
            LightBall ball = it.next();
            boolean done = !ball.display.isValid() || ++ball.life > LIGHT_BALL_MAX_LIFE
                    || ball.life * ball.velocity.length() > ball.maxDistance || !ball.pos.isChunkLoaded();
            if (done || stepBall(ball)) {
                ball.display.remove();
                it.remove();
            }
        }
        for (Iterator<Ring> it = this.rings.iterator(); it.hasNext(); ) {
            Ring ring = it.next();
            if (!ring.center.isChunkLoaded() || stepRing(ring)) {
                for (BlockDisplay d : ring.segments) d.remove();
                it.remove();
            }
        }
        for (Iterator<TrailSegment> it = this.trail.iterator(); it.hasNext(); ) {
            TrailSegment seg = it.next();
            if (!seg.display.isValid() || stepTrail(seg)) {
                seg.display.remove();
                it.remove();
            }
        }
    }

    /** Alles entfernen (Abschalten, Reset eines Kampfes). */
    void clear() {
        for (LightBall b : this.balls) b.display.remove();
        for (Ring r : this.rings) for (BlockDisplay d : r.segments) d.remove();
        for (TrailSegment t : this.trail) t.display.remove();
        for (Bomb b : this.bombs) b.display.remove();
        this.bombs.clear();
        this.balls.clear();
        this.rings.clear();
        this.trail.clear();
    }

    /** Fuer /fr diener: laufende Effekte. */
    public String summary() {
        return this.balls.size() + " Lichtbälle, " + this.rings.size() + " Ringe, " + this.trail.size() + " Feuerspur-Stücke, "
                + this.bombs.size() + " Lavabrocken";
    }
}
