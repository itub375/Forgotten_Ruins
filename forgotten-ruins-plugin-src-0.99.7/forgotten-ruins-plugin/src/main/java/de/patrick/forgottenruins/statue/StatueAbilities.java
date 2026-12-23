package de.patrick.forgottenruins.statue;

import de.patrick.forgottenruins.Balance;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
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
 * Phase 3: Faehigkeiten der mittleren Statuen.
 * <ul>
 *   <li>Abbaulaehmung fuer das Ziel einer wachen Statue.</li>
 *   <li>Teufel: ruft Skelette in die Naehe des Ziels, solange niemand hinsieht.</li>
 *   <li>Engel: schiesst Lichtbaelle aufs Ziel, solange niemand hinsieht.</li>
 *   <li>Praesenz: Engel leuchtet mit hellen Funken, Teufel wird schwarz mit Rauch und Asche.</li>
 * </ul>
 * Lichtbaelle sind eigene Geschosse aus einem leuchtenden Item-Display (Vanilla-Geschosse waeren im Dunkeln dunkel).
 */
public final class StatueAbilities implements Listener {

    public static final Key LIGHT_BALL_MODEL = Key.key("forgotten_ruins", "light_ball");
    public static final Key LIGHT_BALL_DAMAGE = Key.key("forgotten_ruins", "light_ball");
    /** So lange lebt ein Lichtball mindestens (Ticks); sonst so lange, wie er fuer seine Reichweite braucht. */
    public static final int LIGHT_BALL_LIFE = 80;
    /** Ein beschworenes Skelett zerfaellt, wenn es so weit von seinem Teufel weg ist oder die Jagd vorbei ist. */
    public static final double SKELETON_LEASH = 64.0;
    private static final Particle.DustOptions BLACK_DUST = new Particle.DustOptions(Color.fromRGB(12, 10, 14), 1.6f);

    private final JavaPlugin plugin;
    private final StatueManager statues;
    private final Balance balance;
    final NamespacedKey keySummoner;
    private final Map<UUID, int[]> cooldowns = new HashMap<>();        // [0] Skelette, [1] Lichtball
    private final List<LightBall> balls = new ArrayList<>();
    private int age;

    private int lightBallLife() {
        return Math.max(LIGHT_BALL_LIFE, (int) Math.ceil(this.balance.lightBallRange / Math.max(0.01, this.balance.lightBallSpeed)) + 20);
    }

    private static final class LightBall {
        final ItemDisplay display;
        final UUID owner;
        double damage = 4;                                                 // 0.99.6: je Ort
        final Location pos;
        final Vector velocity;
        int life;
        boolean deflected;

        LightBall(ItemDisplay display, UUID owner, Location pos, Vector velocity) {
            this.display = display;
            this.owner = owner;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    StatueAbilities(JavaPlugin plugin, StatueManager statues, Balance balance) {
        this.plugin = plugin;
        this.statues = statues;
        this.balance = balance;
        this.keySummoner = new NamespacedKey(plugin, "summoned_by");
    }

    // =====================================================================
    // Aus Statue.tick
    // =====================================================================

    /** Jeden Tick fuer eine wache Statue (jagt, kein Tageslicht). */
    void tickAwake(Statue s, Player target, boolean seen) {
        int[] cd = this.cooldowns.computeIfAbsent(s.body().getUniqueId(), k -> new int[] {firstSkeletonDelay(), firstBallDelay()});
        double distance = s.body().getLocation().distance(target.getLocation());

        if (this.balance.fatigueEnabled && (s.age() + s.body().getEntityId()) % 20 == 0 && distance <= this.balance.fatigueRadius) {
            fatigue(target);
        }
        if (seen) return;                                            // Faehigkeiten nur, wenn niemand hinsieht
        if (s.kind() == StatueKind.TEUFEL && this.balance.skeletonsEnabled && --cd[0] <= 0) {
            cd[0] = between(this.balance.skeletonMinTicks, this.balance.skeletonMaxTicks);
            summonSkeletons(s, target);
        }
        if (s.kind() == StatueKind.ENGEL && this.balance.lightBallsEnabled && --cd[1] <= 0) {
            if (distance <= this.balance.lightBallRange && hasLineOfSight(s, target)) {
                cd[1] = between(this.balance.lightBallMinTicks, this.balance.lightBallMaxTicks);
                shootLightBall(s, target);
            } else {
                cd[1] = 10;                                          // gleich noch einmal versuchen
            }
        }
    }

    /** Abbaulaehmung, sichtbar als Symbol, ohne Partikel. Kurz, damit sie nach der Jagd schnell endet. */
    public void fatigue(Player p) {
        PotionEffect current = p.getPotionEffect(PotionEffectType.MINING_FATIGUE);
        if (current != null && (current.getAmplifier() > this.balance.fatigueAmplifier || current.getDuration() > 60)) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 50, this.balance.fatigueAmplifier, true, false, true));
    }

    private int firstSkeletonDelay() {
        return between(this.balance.skeletonMinTicks / 2, this.balance.skeletonMaxTicks / 2);
    }

    private int firstBallDelay() {
        return between(this.balance.lightBallMinTicks / 2, this.balance.lightBallMaxTicks);
    }

    private static int between(int min, int max) {
        return min + ThreadLocalRandom.current().nextInt(Math.max(1, max - min + 1));
    }

    void forget(UUID statue) {
        this.cooldowns.remove(statue);
    }

    // =====================================================================
    // Praesenz
    // =====================================================================

    /** Partikel um eine wache Statue. Die Helligkeit der Teile setzt die Statue selbst. */
    void presenceParticles(Statue s) {
        if (!this.balance.presenceEnabled) return;
        int t = s.age();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (s.isSmall() && r.nextBoolean()) return;                 // kleine: halb so viele Partikel
        double h = s.isSmall() ? 0.55 : 1.0;                         // Hoehe und Breite der Figur
        Location base = s.body().getLocation();
        World w = base.getWorld();
        if (s.kind() == StatueKind.ENGEL) {
            if (t % 4 == 0) {
                Location at = base.clone().add(r.nextDouble(-0.7, 0.7) * h, r.nextDouble(0.3, 2.4) * h, r.nextDouble(-0.7, 0.7) * h);
                w.spawnParticle(Particle.END_ROD, at, 1, 0, 0, 0, 0.01);
            }
            if (t % 3 == 0) w.spawnParticle(Particle.WHITE_ASH, base.clone().add(0, 1.4 * h, 0), 3, 0.5 * h, 0.8 * h, 0.5 * h, 0);
        } else {
            if (t % 3 == 0) w.spawnParticle(Particle.LARGE_SMOKE, base.clone().add(0, 0.8 * h, 0), 1, 0.35 * h, 0.6 * h, 0.35 * h, 0.005);
            if (t % 2 == 0) w.spawnParticle(Particle.DUST, base.clone().add(0, 1.2 * h, 0), 2, 0.45 * h, 0.8 * h, 0.45 * h, 0, BLACK_DUST);
            if (t % 3 == 0) w.spawnParticle(Particle.ASH, base.clone().add(0, 1.4 * h, 0), 6, 0.6 * h, 0.9 * h, 0.6 * h, 0);
            if (t % 20 == 0) w.spawnParticle(Particle.SQUID_INK, base.clone().add(0, 0.2, 0), 2, 0.3 * h, 0.05, 0.3 * h, 0.01);
        }
    }

    // =====================================================================
    // Teufel: Skelette
    // =====================================================================

    private void summonSkeletons(Statue s, Player target) {
        String owner = s.body().getUniqueId().toString();
        int alive = 0;
        for (Skeleton sk : target.getWorld().getEntitiesByClass(Skeleton.class)) {
            if (owner.equals(sk.getPersistentDataContainer().get(this.keySummoner, PersistentDataType.STRING))) alive++;
        }
        int count = Math.min(this.balance.skeletonMaxAlive - alive, 1 + ThreadLocalRandom.current().nextInt(this.balance.skeletonMaxPerCall));
        for (int i = 0; i < count; i++) {
            Location at = spawnSpot(target, 5, 9);
            if (at == null) return;
            World w = at.getWorld();
            Skeleton sk = w.spawn(at, Skeleton.class, e -> {
                e.getPersistentDataContainer().set(this.keySummoner, PersistentDataType.STRING, owner);
                e.setPersistent(false);
                e.setRemoveWhenFarAway(true);
                e.setCanPickupItems(false);
                e.getEquipment().setItemInMainHandDropChance(0f);
                e.getEquipment().setHelmetDropChance(0f);
                e.getEquipment().setChestplateDropChance(0f);
                e.getEquipment().setLeggingsDropChance(0f);
                e.getEquipment().setBootsDropChance(0f);
            });
            sk.setTarget(target);
            w.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0, 0.2, 0), 20, 0.3, 0.1, 0.3, 0.03);
            w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.0, 0), 10, 0.3, 0.6, 0.3, 0.01);
            w.playSound(at, "minecraft:block.soul_sand.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
            w.playSound(at, "minecraft:entity.skeleton.ambient", SoundCategory.HOSTILE, 1.0f, 0.7f);
        }
    }

    /** Stelle im Ring um das Ziel, auf der man stehen kann und die gerade niemand sieht. */
    private Location spawnSpot(Player target, int minR, int maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = target.getWorld();
        for (int attempt = 0; attempt < 32; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2.0;
            double radius = minR + r.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(target.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(target.getZ() + Math.sin(angle) * radius);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy = 3; dy >= -4; dy--) {
                Block feet = w.getBlockAt(x, (int) Math.floor(target.getY()) + dy, z);
                if (!Statue.canStand(feet)) continue;
                Location pos = feet.getLocation().add(0.5, 0, 0.5);
                BoundingBox box = BoundingBox.of(pos.clone().add(-0.3, 0, -0.3), pos.clone().add(0.3, 1.99, 0.3));
                if (Sight.isObserved(w, box, this.statues.blinks())) break;
                return pos;
            }
        }
        return null;
    }

    /** Beschworene Skelette: keine Beute, keine Erfahrung. */
    @EventHandler
    public void onSkeletonDeath(EntityDeathEvent event) {
        if (!isSummoned(event.getEntity())) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    /** Beschworene Skelette greifen keine Statuen an (z. B. nach einem Fehlschuss). */
    @EventHandler(ignoreCancelled = true)
    public void onSkeletonTarget(EntityTargetEvent event) {
        if (!isSummoned(event.getEntity()) || event.getTarget() == null) return;
        if (this.statues.get(event.getTarget().getUniqueId()) != null) event.setCancelled(true);
    }

    /** Nach einem Neustart geladene Skelette ohne Teufel zerfallen. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) if (isSummoned(e)) crumble((LivingEntity) e);
    }

    /** 0.99.6: Statue, die dieses Skelett gerufen hat (oder null). */
    Statue summonerOf(Entity e) {
        if (e == null || !isSummoned(e)) return null;
        return this.statues.get(UUID.fromString(e.getPersistentDataContainer().get(this.keySummoner, PersistentDataType.STRING)));
    }

    private boolean isSummoned(Entity e) {
        return e instanceof Skeleton && e.getPersistentDataContainer().has(this.keySummoner, PersistentDataType.STRING);
    }

    private static void crumble(LivingEntity e) {
        Location at = e.getLocation().add(0, 1, 0);
        e.getWorld().spawnParticle(Particle.LARGE_SMOKE, at, 12, 0.3, 0.6, 0.3, 0.01);
        e.getWorld().playSound(at, "minecraft:entity.skeleton.death", SoundCategory.HOSTILE, 0.6f, 0.6f);
        e.remove();
    }

    // =====================================================================
    // Engel: Lichtbaelle
    // =====================================================================

    private static Location eye(Statue s) {
        return s.body().getLocation().add(0, 1.9, 0);
    }

    private static boolean hasLineOfSight(Statue s, Player target) {
        Location from = eye(s);
        Vector to = target.getEyeLocation().toVector().subtract(from.toVector());
        double len = to.length();
        if (len < 0.5) return true;
        RayTraceResult hit = from.getWorld().rayTraceBlocks(from, to.normalize(), len, FluidCollisionMode.NEVER, true);
        return hit == null || hit.getHitBlock() == null;
    }

    private void shootLightBall(Statue s, Player target) {
        Location from = eye(s);
        // etwas vorhalten: dorthin, wo das Ziel in Kuerze sein wird
        double flight = from.distance(target.getEyeLocation()) / this.balance.lightBallSpeed;
        Vector aim = target.getEyeLocation().toVector().subtract(new Vector(0, 0.3, 0))
                .add(target.getVelocity().clone().setY(0).multiply(Math.min(flight, 20) * 0.5));
        Vector dir = aim.subtract(from.toVector()).normalize();
        from.add(dir.clone().multiply(0.8));
        ItemStack model = ItemStack.of(Material.PAPER);
        model.setData(DataComponentTypes.ITEM_MODEL, LIGHT_BALL_MODEL);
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
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.55f), new AxisAngle4f()));
        });
        LightBall ball = new LightBall(d, s.body().getUniqueId(), from, dir.multiply(this.balance.lightBallSpeed));
        ball.damage = s.val("light-ball-damage", this.balance.lightBallDamage);
        this.balls.add(ball);
        World w = from.getWorld();
        w.playSound(from, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 1.4f, 1.6f);
        w.playSound(from, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 0.5f, 2.0f);
        w.spawnParticle(Particle.END_ROD, from, 8, 0.15, 0.15, 0.15, 0.05);
    }

    /** Jeden Tick: Lichtbaelle fliegen, treffen oder verloeschen. */
    public void tick() {
        this.age++;
        if (this.age % 100 == 0) cleanupSkeletons();
        if (this.balls.isEmpty()) return;
        Iterator<LightBall> it = this.balls.iterator();
        while (it.hasNext()) {
            LightBall b = it.next();
            if (!b.display.isValid() || ++b.life > lightBallLife() || !b.pos.isChunkLoaded()) {
                fizzle(b, false);
                it.remove();
                continue;
            }
            if (step(b)) it.remove();
        }
    }

    /** Ein Schritt. True = Ball ist verbraucht. */
    private boolean step(LightBall b) {
        World w = b.pos.getWorld();
        if (!b.deflected) {                                                // BL10: Ring des Ophaniel
            Vector nv = de.patrick.forgottenruins.Deflection.check(b.pos, b.velocity);
            if (nv != null) {
                b.velocity.copy(nv);
                b.deflected = true;
            }
        }
        double len = b.velocity.length();
        Vector dir = b.velocity.clone().normalize();
        RayTraceResult hit = w.rayTrace(b.pos, dir, len, FluidCollisionMode.NEVER, true, 0.25,
                e -> e instanceof LivingEntity le && !le.isDead() && !(e instanceof Player p && !Sight.canObserve(p))
                        && this.statues.get(e.getUniqueId()) == null && !isSummoned(e));
        if (hit != null) {
            if (hit.getHitEntity() instanceof LivingEntity victim) {
                strike(b, victim);
                fizzle(b, true);
                return true;
            }
            if (hit.getHitBlock() != null) {
                b.pos.setX(hit.getHitPosition().getX());
                b.pos.setY(hit.getHitPosition().getY());
                b.pos.setZ(hit.getHitPosition().getZ());
                fizzle(b, true);
                return true;
            }
        }
        b.pos.add(b.velocity);
        Location to = b.pos.clone();
        to.setYaw(0);
        to.setPitch(0);
        b.display.teleport(to);
        w.spawnParticle(Particle.END_ROD, b.pos, 1, 0.03, 0.03, 0.03, 0.005);
        if (b.life % 2 == 0) w.spawnParticle(Particle.WAX_OFF, b.pos, 1, 0.1, 0.1, 0.1, 0);
        return false;
    }

    private void strike(LightBall b, LivingEntity victim) {
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(LIGHT_BALL_DAMAGE);
        if (type == null) type = DamageType.MAGIC;
        Entity owner = this.plugin.getServer().getEntity(b.owner);
        DamageSource.Builder src = DamageSource.builder(type);
        if (owner != null) src.withCausingEntity(owner).withDirectEntity(owner);
        else src.withDamageLocation(b.pos.clone());
        victim.damage(b.damage, src.build());
        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, true, true));
        victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, false, false, true));
    }

    private static void fizzle(LightBall b, boolean loud) {
        World w = b.pos.getWorld();
        if (loud) {
            w.spawnParticle(Particle.END_ROD, b.pos, 16, 0.2, 0.2, 0.2, 0.08);
            w.spawnParticle(Particle.FLASH, b.pos, 1, 0, 0, 0, 0, Color.WHITE);
            w.playSound(b.pos, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.0f, 1.5f);
        }
        b.display.remove();
    }

    /** Skelette, deren Teufel nicht mehr jagt (tot, ruht, weit weg), zerfallen. */
    private void cleanupSkeletons() {
        for (World w : this.plugin.getServer().getWorlds()) {
            for (Skeleton sk : w.getEntitiesByClass(Skeleton.class)) {
                String owner = sk.getPersistentDataContainer().get(this.keySummoner, PersistentDataType.STRING);
                if (owner == null) continue;
                Statue s = this.statues.get(UUID.fromString(owner));
                boolean keep = s != null && s.body().isValid() && s.target() != null
                        && s.body().getWorld() == w && s.body().getLocation().distance(sk.getLocation()) <= SKELETON_LEASH;
                if (!keep) crumble(sk);
            }
        }
    }

    /** Beim Abschalten: Lichtbaelle weg. Skelette sind nicht persistent. */
    void shutdown() {
        for (LightBall b : this.balls) b.display.remove();
        this.balls.clear();
    }

    /** Fuer /fr info. */
    public int activeLightBalls() {
        return this.balls.size();
    }

    /** Fuer Tests: Faehigkeit der Statue sofort ausloesen. */
    public void trigger(Statue s, Player target) {
        if (s.kind() == StatueKind.TEUFEL) summonSkeletons(s, target);
        else shootLightBall(s, target);
    }
}
