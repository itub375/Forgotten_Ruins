package de.patrick.forgottenruins.reward;

import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.dimension.terrain.HeavenShape;
import de.patrick.forgottenruins.statue.StatueAbilities;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Was die Belohnungen sichtbar tun: Leuchtball des Auges, Feuerschweif des Schwerts, Aufwind der Schwingen.
 * Alles lebt nur im Speicher (keine gespeicherten Wesen) und wird jeden Tick aus {@link RewardManager} bewegt.
 */
final class RewardEffects {

    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 214, 110), 1.2f);

    private final RewardManager manager;
    private final List<Ball> balls = new ArrayList<>();
    private final List<TrailRun> runs = new ArrayList<>();
    private final List<Flame> flames = new ArrayList<>();
    private final Map<UUID, Lift> lifts = new HashMap<>();
    private final List<Wave> waves = new ArrayList<>();
    private int age;

    RewardEffects(RewardManager manager) {
        this.manager = manager;
    }

    private RewardConfig cfg() {
        return this.manager.config();
    }

    /**
     * Jede Wirkung ist einzeln abgesichert: Wirft eine einen Fehler, wird nur sie entfernt (und der erste Fehler
     * gemeldet). Vorher hielt ein einziger Fehler alle Leuchtbaelle, Flammen, Aufwinde und den Rest des Ticks an.
     */
    void tick() {
        this.age++;
        for (Iterator<Ball> it = this.balls.iterator(); it.hasNext(); ) {
            Ball b = it.next();
            if (safe("Leuchtball", () -> stepBall(b))) {
                b.display.remove();
                it.remove();
            }
        }
        for (Iterator<TrailRun> it = this.runs.iterator(); it.hasNext(); ) {
            TrailRun r = it.next();
            if (safe("Feuerschweif", () -> stepRun(r))) it.remove();
        }
        for (Iterator<Flame> it = this.flames.iterator(); it.hasNext(); ) {
            Flame f = it.next();
            if (safe("Flamme", () -> stepFlame(f))) {
                f.remove();
                if (f.block != null) this.trailFire.remove(f.block);
                it.remove();
            }
        }
        for (Iterator<Lift> it = this.lifts.values().iterator(); it.hasNext(); ) {
            Lift l = it.next();
            if (safe("Aufwind", () -> stepLift(l))) it.remove();
        }
        for (Iterator<Wave> it = this.waves.iterator(); it.hasNext(); ) {
            Wave wv = it.next();
            if (safe("Druckwelle", () -> stepWave(wv))) it.remove();
        }
    }

    private final java.util.Set<String> reported = new java.util.HashSet<>();

    /** Schritt ausfuehren; bei einem Fehler true (= Wirkung beenden). */
    private boolean safe(String what, java.util.function.BooleanSupplier step) {
        try {
            return step.getAsBoolean();
        } catch (RuntimeException e) {
            if (this.reported.add(what)) {
                this.manager.plugin().getLogger().log(java.util.logging.Level.WARNING, "Fehler bei " + what + " (wird entfernt): " + e, e);
            }
            return true;
        }
    }

    void clear() {
        for (Ball b : this.balls) b.display.remove();
        for (Flame f : this.flames) f.remove();
        this.trailFire.clear();
        this.balls.clear();
        this.runs.clear();
        this.flames.clear();
        this.lifts.clear();
        this.waves.clear();
    }

    /** Wen darf eine Belohnung treffen? Keine Spieler, nicht der Schuetze, keine eigenen Tiere, keine Ruestungsstaender. */
    private static boolean hittable(Entity e, Player owner) {
        if (!(e instanceof LivingEntity le) || !le.isValid() || le.isDead()) return false;
        if (e instanceof Player || e instanceof ArmorStand) return false;
        if (e.getUniqueId().equals(owner.getUniqueId())) return false;
        if (e instanceof Tameable t && t.isTamed() && t.getOwner() != null && t.getOwner().getUniqueId().equals(owner.getUniqueId())) {
            return false;
        }
        return !e.getPassengers().contains(owner) && !owner.getPassengers().contains(e);
    }

    // =====================================================================
    // Auge des Ophanim: Leuchtball, gerade und etwas langsam, Flaechenschaden beim Aufprall
    // =====================================================================

    private static final class Ball {
        final Player shooter;
        final Location pos;
        final Vector velocity;
        final ItemDisplay display;
        double travelled;

        Ball(Player shooter, Location pos, Vector velocity, ItemDisplay display) {
            this.shooter = shooter;
            this.pos = pos;
            this.velocity = velocity;
            this.display = display;
        }
    }

    void shootEye(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location start = eye.clone().add(dir.clone().multiply(0.8)).subtract(0, 0.15, 0);
        start.setYaw(0);
        start.setPitch(0);
        ItemStack model = ItemStack.of(Material.PAPER);
        model.setData(DataComponentTypes.ITEM_MODEL, StatueAbilities.LIGHT_BALL_MODEL);
        ItemDisplay d = start.getWorld().spawn(start, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(model);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.CENTER);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(1);
            e.setViewRange(2.0f);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.55f), new AxisAngle4f()));
        });
        this.balls.add(new Ball(p, start, dir.multiply(cfg().eyeSpeed), d));
        World w = p.getWorld();
        w.playSound(start, "minecraft:block.amethyst_block.resonate", SoundCategory.PLAYERS, 1.0f, 1.6f);
        w.playSound(start, "minecraft:entity.illusioner.cast_spell", SoundCategory.PLAYERS, 0.6f, 1.6f);
        w.spawnParticle(Particle.END_ROD, start, 8, 0.15, 0.15, 0.15, 0.04);
    }

    /** @return true, wenn der Ball fertig ist */
    private boolean stepBall(Ball b) {
        if (!b.display.isValid() || !b.shooter.isOnline() || b.shooter.getWorld() != b.pos.getWorld() || !b.pos.isChunkLoaded()) return true;
        World w = b.pos.getWorld();
        double step = b.velocity.length();
        Vector dir = b.velocity.clone().normalize();
        RayTraceResult block = w.rayTraceBlocks(b.pos, dir, step, FluidCollisionMode.NEVER, true);
        RayTraceResult hit = w.rayTraceEntities(b.pos, dir, step, 0.35, e -> hittable(e, b.shooter));
        Vector at = null;
        if (hit != null) at = hit.getHitPosition();
        if (block != null && (at == null || block.getHitPosition().distanceSquared(b.pos.toVector()) < at.distanceSquared(b.pos.toVector()))) {
            at = block.getHitPosition();
        }
        if (at != null) {
            burst(b.shooter, at.toLocation(w));
            return true;
        }
        b.pos.add(b.velocity);
        b.travelled += step;
        b.display.teleport(b.pos);
        w.spawnParticle(Particle.DUST, b.pos, 2, 0.08, 0.08, 0.08, 0, GOLD);
        if (this.age % 2 == 0) w.spawnParticle(Particle.END_ROD, b.pos, 1, 0.05, 0.05, 0.05, 0.01);
        if (b.travelled >= cfg().eyeRange) {
            w.spawnParticle(Particle.END_ROD, b.pos, 12, 0.2, 0.2, 0.2, 0.05);
            w.playSound(b.pos, "minecraft:block.amethyst_block.break", SoundCategory.PLAYERS, 0.6f, 1.6f);
            return true;
        }
        return false;
    }

    /** 0.89: Auge + Ring in beiden Haenden: mehr Schaden. */
    private double pairFactor(Player p) {
        return this.manager.holyPair(p) ? cfg().pairEyeDamageFactor : 1.0;
    }

    private void burst(Player shooter, Location at) {
        World w = at.getWorld();
        double r = cfg().eyeRadius;
        w.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        w.spawnParticle(Particle.END_ROD, at, 40, r * 0.35, r * 0.35, r * 0.35, 0.12);
        w.spawnParticle(Particle.DUST, at, 30, r * 0.4, r * 0.4, r * 0.4, 0, GOLD);
        w.playSound(at, "minecraft:entity.firework_rocket.blast", SoundCategory.PLAYERS, 1.0f, 1.3f);
        w.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.PLAYERS, 0.7f, 1.8f);
        DamageSource src = DamageSource.builder(DamageType.INDIRECT_MAGIC).withCausingEntity(shooter).withDirectEntity(shooter)
                .withDamageLocation(at).build();       // Paper verlangt ein direktes Wesen, sobald ein Verursacher gesetzt ist
        for (LivingEntity e : w.getNearbyLivingEntities(at, r)) {
            if (!hittable(e, shooter)) continue;
            e.damage(cfg().eyeDamage * pairFactor(shooter), src);
        }
    }

    // =====================================================================
    // BL4 Auge des Ophanim, Rechtsklick: heilige Druckwelle
    // =====================================================================

    /** Ein Lichtring, der vom Spieler aus waechst und jedes Wesen einmal trifft. */
    private static final class Wave {
        final Player owner;
        final Location center;
        final java.util.Set<UUID> hit = new java.util.HashSet<>();
        double radius = 0.5;

        Wave(Player owner, Location center) {
            this.owner = owner;
            this.center = center;
        }
    }

    void holyWave(Player p) {
        Location c = p.getLocation();
        c.setPitch(0);
        this.waves.add(new Wave(p, c));
        World w = c.getWorld();
        w.playSound(c, "minecraft:block.beacon.deactivate", SoundCategory.PLAYERS, 1.2f, 1.6f);
        w.playSound(c, "minecraft:entity.evoker.cast_spell", SoundCategory.PLAYERS, 1.0f, 1.3f);
        w.playSound(c, "minecraft:block.amethyst_block.resonate", SoundCategory.PLAYERS, 1.0f, 0.8f);
        w.spawnParticle(Particle.FLASH, c.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        w.spawnParticle(Particle.END_ROD, c.clone().add(0, 0.8, 0), 25, 0.4, 0.5, 0.4, 0.08);
    }

    /** @return true, wenn die Welle ausgelaufen ist */
    private boolean stepWave(Wave wv) {
        if (!wv.owner.isOnline() || wv.owner.getWorld() != wv.center.getWorld()) return true;
        RewardConfig cfg = cfg();
        double before = wv.radius;
        wv.radius = Math.min(cfg.waveRadius, wv.radius + cfg.waveSpeed);
        World w = wv.center.getWorld();
        int n = (int) Math.max(12, wv.radius * 9);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Location l = wv.center.clone().add(Math.cos(a) * wv.radius, 0.15, Math.sin(a) * wv.radius);
            if (i % 3 == 0) w.spawnParticle(Particle.END_ROD, l, 1, 0, 0.05, 0, 0);
            else w.spawnParticle(Particle.DUST, l, 1, 0, 0.05, 0, 0, GOLD);
        }
        DamageSource src = DamageSource.builder(DamageType.INDIRECT_MAGIC).withCausingEntity(wv.owner).withDirectEntity(wv.owner)
                .withDamageLocation(wv.center).build();
        for (LivingEntity e : w.getNearbyLivingEntities(wv.center, wv.radius + 0.8, 3.0)) {
            if (!hittable(e, wv.owner) || wv.hit.contains(e.getUniqueId())) continue;
            Location el = e.getLocation();
            double dy = el.getY() - wv.center.getY();
            if (dy < -1.5 || dy > 2.5) continue;
            double dx = el.getX() - wv.center.getX(), dz = el.getZ() - wv.center.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < before - 0.8 || d > wv.radius + 0.8) continue;
            wv.hit.add(e.getUniqueId());
            e.damage(cfg.waveDamage * pairFactor(wv.owner), src);
            Vector push = d < 0.1 ? new Vector(1, 0, 0) : new Vector(dx, 0, dz).normalize();
            e.setVelocity(push.multiply(cfg.waveKnockback).setY(0.45));
            w.spawnParticle(Particle.END_ROD, el.clone().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.05);
        }
        return wv.radius >= cfg.waveRadius;
    }

    // =====================================================================
    // Schwert des Satans: Feuerschweif
    // =====================================================================

    /** Ein Feuerschweif, der Stueck fuer Stueck nach vorn waechst. */
    private static final class TrailRun {
        final Player owner;
        final Vector dir;
        Location next;
        int placed;

        TrailRun(Player owner, Vector dir, Location next) {
            this.owner = owner;
            this.dir = dir;
            this.next = next;
        }
    }

    /**
     * Ein Stueck des Feuerschweifs. I4: echtes Feuer (Block) wie angezuendeter Boden; nur wo der Platz nicht frei ist,
     * bleibt es beim Feuer-Display. Das Feuer breitet sich nicht aus, verbrennt nichts und erlischt nach trail-seconds.
     */
    private static final class Flame {
        final UUID owner;
        final Location at;
        final BlockDisplay display;
        final Block block;
        int life;

        Flame(UUID owner, Location at, BlockDisplay display, Block block) {
            this.owner = owner;
            this.at = at;
            this.display = display;
            this.block = block;
        }

        boolean valid() {
            return this.block != null ? this.block.getType() == Material.FIRE : this.display != null && this.display.isValid();
        }

        void remove() {
            if (this.display != null) this.display.remove();
            if (this.block != null && this.block.getType() == Material.FIRE) this.block.setType(Material.AIR, false);
        }
    }

    /** Bloecke mit Feuer aus einem Schweif, und wem es gehoert (fuer Ausbreitungsschutz und Schutz des Traegers). */
    private final Map<Block, UUID> trailFire = new HashMap<>();

    /** Gehoert dieser Feuerblock zu einem Feuerschweif? Dann der Besitzer, sonst null. */
    UUID trailFireOwner(Block b) {
        return this.trailFire.get(b);
    }

    void fireTrail(Player p) {
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) dir = new Vector(0, 0, 1);
        dir.normalize();
        Location start = p.getLocation().add(dir.clone().multiply(1.5));
        start.setY(p.getLocation().getBlockY());
        this.runs.add(new TrailRun(p, dir, start));
        World w = p.getWorld();
        w.playSound(p.getLocation(), "minecraft:entity.blaze.shoot", SoundCategory.PLAYERS, 1.0f, 0.7f);
        w.playSound(p.getLocation(), "minecraft:item.firecharge.use", SoundCategory.PLAYERS, 0.8f, 0.8f);
        w.spawnParticle(Particle.FLAME, p.getLocation().add(dir.clone().multiply(0.8)).add(0, 1.0, 0), 15, 0.2, 0.2, 0.2, 0.05);
    }

    /** @return true, wenn der Schweif fertig ist */
    private boolean stepRun(TrailRun run) {
        if (!run.owner.isOnline() || run.placed >= cfg().trailLength || run.next.getWorld() != run.owner.getWorld()) return true;
        Location ground = groundAt(run.next);
        if (ground == null) return true;                                   // Wand oder Abgrund: hier endet die Spur
        Location l = ground.clone();
        l.setYaw(0);
        l.setPitch(0);
        Block feet = l.getBlock();
        if (feet.getType().isAir() && feet.getRelative(0, -1, 0).getType().isSolid()) {
            feet.setType(Material.FIRE, false);                            // echtes Feuer wie vom Feuerzeug
            this.trailFire.put(feet, run.owner.getUniqueId());
            this.flames.add(new Flame(run.owner.getUniqueId(), l, null, feet));
        } else {
            this.flames.add(new Flame(run.owner.getUniqueId(), l, fireDisplay(l), null));
        }
        if (run.placed % 3 == 0) l.getWorld().playSound(l, "minecraft:block.fire.ambient", SoundCategory.PLAYERS, 0.6f, 1.2f);
        run.placed++;
        run.next = ground.clone().add(run.dir);
        return false;
    }

    /** Begehbare Stelle in der Naehe (eine Stufe hoch oder bis zwei runter), null bei Wand oder Abgrund. */
    private static Location groundAt(Location l) {
        World w = l.getWorld();
        int x = l.getBlockX(), z = l.getBlockZ(), y = l.getBlockY();
        for (int dy : new int[] {0, 1, -1, -2, -3, -4}) {
            Block feet = w.getBlockAt(x, y + dy, z);
            if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                    && feet.getRelative(0, -1, 0).getType().isSolid()) {
                return new Location(w, l.getX(), y + dy, l.getZ());
            }
        }
        return null;
    }

    private static BlockDisplay fireDisplay(Location at) {
        return at.getWorld().spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(Material.FIRE.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(-0.5f, 0f, -0.5f), new AxisAngle4f(),
                    new Vector3f(1f, 1.1f, 1f), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(1.0f);
        });
    }

    /** @return true, wenn die Flamme erloschen ist */
    private boolean stepFlame(Flame f) {
        World w = f.at.getWorld();
        if (!f.valid() || ++f.life >= cfg().trailTicks) {
            w.spawnParticle(Particle.LARGE_SMOKE, f.at.clone().add(0, 0.3, 0), 2, 0.2, 0.1, 0.2, 0.01);
            return true;
        }
        if (f.block == null && f.life % 6 == 0) w.spawnParticle(Particle.FLAME, f.at.clone().add(0, 0.3, 0), 1, 0.25, 0.1, 0.25, 0.01);
        if (f.life % 10 != 0) return false;                                // Schaden alle halbe Sekunde
        Player owner = org.bukkit.Bukkit.getPlayer(f.owner);
        if (owner == null) return false;
        DamageSource src = DamageSource.builder(DamageType.IN_FIRE).withCausingEntity(owner).withDirectEntity(owner)
                .withDamageLocation(f.at).build();
        for (LivingEntity e : w.getNearbyLivingEntities(f.at.clone().add(0, 0.5, 0), 1.0, 1.0, 1.0)) {
            if (!hittable(e, owner)) continue;
            Location el = e.getLocation();
            if (Math.abs(el.getX() - f.at.getX()) > 0.9 || Math.abs(el.getZ() - f.at.getZ()) > 0.9) continue;
            e.damage(cfg().trailDamage, src);
            e.setFireTicks(Math.max(e.getFireTicks(), 60));
        }
        return false;
    }

    // =====================================================================
    // Schwingen des Ophanim: Aufwind im Himmel
    // =====================================================================

    private static final class Lift {
        final UUID player;
        final Location target;
        int ticks;

        Lift(UUID player, Location target) {
            this.player = player;
            this.target = target;
        }
    }

    boolean lifting(Player p) {
        return this.lifts.containsKey(p.getUniqueId());
    }

    /** Aufwind starten: traegt den Spieler zur naechsten Inselkante. */
    void startLift(Player p, DimensionManager dims) {
        if (lifting(p)) return;
        Location target = landingSpot(p, dims);
        this.lifts.put(p.getUniqueId(), new Lift(p.getUniqueId(), target));
        p.setGliding(false);
        p.setFallDistance(0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, cfg().wingsRescueTicks + 100, 0, false, false, true));
        World w = p.getWorld();
        w.playSound(p.getLocation(), "minecraft:entity.breeze.wind_burst", SoundCategory.PLAYERS, 1.5f, 0.7f);
        w.playSound(p.getLocation(), "minecraft:block.beacon.activate", SoundCategory.PLAYERS, 1.0f, 1.6f);
        w.spawnParticle(Particle.CLOUD, p.getLocation(), 40, 0.8, 0.3, 0.8, 0.08);
        p.sendActionBar(Component.translatable("message.forgotten_ruins.reward.wings.updraft").color(net.kyori.adventure.text.format.TextColor.color(0xFFD86E)));
    }

    /** Naechster sicherer Punkt auf der Insel, vom Spieler aus Richtung Mitte gesucht. */
    private static Location landingSpot(Player p, DimensionManager dims) {
        World w = p.getWorld();
        HeavenShape shape = dims.heavenShape();
        if (shape != null) {
            double x = p.getX(), z = p.getZ();
            double len = Math.hypot(x, z);
            double dx = len < 1 ? 0 : -x / len, dz = len < 1 ? 0 : -z / len;
            for (double d = 0; d <= len + 1; d += 1.0) {
                int bx = (int) Math.floor(x + dx * d), bz = (int) Math.floor(z + dz * d);
                if (shape.mask(bx, bz) < 0.14) continue;
                int top = w.getHighestBlockYAt(bx, bz);
                if (top < shape.surfaceY - 20) continue;
                return new Location(w, bx + 0.5, top + 1.0, bz + 0.5, p.getYaw(), 0);
            }
        }
        Location a = dims.arrival(DimensionKind.HEAVEN);
        return a != null ? a : w.getSpawnLocation();
    }

    /** @return true, wenn der Aufwind vorbei ist */
    private boolean stepLift(Lift lift) {
        Player p = org.bukkit.Bukkit.getPlayer(lift.player);
        if (p == null || p.isDead() || p.getWorld() != lift.target.getWorld()) return true;
        lift.ticks++;
        p.setFallDistance(0);
        p.setGliding(false);
        Location aim = lift.target.clone().add(0, 1.5, 0);
        Vector to = aim.toVector().subtract(p.getLocation().toVector());
        double dist = to.length();
        if (dist < 1.6 || lift.ticks > cfg().wingsRescueTicks) {
            if (dist >= 1.6) p.teleport(lift.target);
            p.setVelocity(new Vector(0, 0.1, 0));
            p.setFallDistance(0);
            p.getWorld().spawnParticle(Particle.CLOUD, lift.target, 25, 0.6, 0.2, 0.6, 0.03);
            p.getWorld().playSound(lift.target, "minecraft:item.elytra.flying", SoundCategory.PLAYERS, 0.4f, 1.8f);
            return true;
        }
        double speed = Math.min(cfg().wingsRescueSpeed, Math.max(0.35, dist * 0.25));
        // erst hoch ueber die Kante, dann hinueber: so streift man den Inselrand nicht
        if (p.getY() < lift.target.getY() + 1 && dist > 4) to = new Vector(to.getX() * 0.25, Math.abs(to.getY()) + 2, to.getZ() * 0.25);
        p.setVelocity(to.normalize().multiply(speed));
        Location l = p.getLocation();
        World w = p.getWorld();
        w.spawnParticle(Particle.CLOUD, l.clone().subtract(0, 0.2, 0), 4, 0.4, 0.1, 0.4, 0.02);
        if (this.age % 2 == 0) w.spawnParticle(Particle.END_ROD, l.clone().add(0, 1, 0), 2, 0.5, 0.6, 0.5, 0.02);
        if (lift.ticks % 15 == 1) w.playSound(l, "minecraft:item.elytra.flying", SoundCategory.PLAYERS, 0.25f, 1.6f);
        if (ThreadLocalRandom.current().nextInt(6) == 0) w.spawnParticle(Particle.DUST, l.clone().add(0, 1.2, 0), 3, 0.6, 0.6, 0.6, 0, GOLD);
        return false;
    }

    String summary() {
        return this.balls.size() + " Leuchtbälle, " + this.waves.size() + " Druckwellen, " + this.flames.size() + " Flammen, "
                + this.lifts.size() + " Aufwinde";
    }
}
