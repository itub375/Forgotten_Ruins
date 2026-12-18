package de.patrick.forgottenruins.boss;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import de.patrick.forgottenruins.statue.StatueModels;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mini-Boss Behemoth im Kampf (Roadmap MB5, Phase 5 Schritt 5.2, 0.39).
 * <p>
 * Wie Michael: Koerper ist ein unsichtbarer, vergroesserter Zombie ohne eigene KI, die Figur folgt ihm. Bewegt sich
 * frei, auch wenn man hinsieht, teleportiert sich nicht und bleibt in der Halle. Verwundbar nur unter dem Trank des
 * Zerfalls. Keine Phasen. Langsamer als Michael, schlaegt aber haerter.
 * <p>
 * Angriffe (Entscheidungen 30.10.2026):
 * <ul>
 *   <li><b>Axtschlag</b>: einhaendig ausholen, Hieb nach vorn unten, trifft im Bogen vor ihm.</li>
 *   <li><b>Feuerspucken</b>: Luftholen, dann ein Flammenkegel vor ihm, der langsam mitdreht; wer drinsteht, brennt.
 *       Ausweichen: seitlich hinaus oder hinter ihn.</li>
 *   <li><b>Bodenstampfer</b>: geht in die Knie, springt, landet schwer. Wer nah steht, wird getroffen und weggestossen;
 *       sternfoermig laufen <b>echte Magma-Risse</b> ueber den Boden, die nach ein paar Sekunden wieder zum alten Boden
 *       werden (auch bei Niederlage, Sieg oder Abschalten).</li>
 * </ul>
 */
public final class BehemothBoss implements MiniBoss {

    /** Werte aus balance.yml, Abschnitt {@code behemoth}. Zeiten in Ticks. */
    public record Config(double scale, double hitboxScale, double health, double speed,
                         double axeDamage, double axeReach, int axeCooldown,
                         double fireDamage, double fireRange, double fireAngle, int fireTicks, int fireCooldown,
                         double stompDamage, double stompRadius, double crackDamage, int crackCount, int crackLength,
                         int crackTicks, int stompCooldown, int awakenTicks) {
        public static Config load() {
            return new Config(
                    d("scale", 1.0), d("hitbox-scale", 2.0), d("health", 250), d("speed", 0.18),
                    d("axe-damage", 10), d("axe-reach", 4.5), t("axe-cooldown", 1.8),
                    d("fire-damage", 3), d("fire-range", 7.0), d("fire-angle", 50), t("fire-seconds", 2), t("fire-cooldown", 9),
                    d("stomp-damage", 8), d("stomp-radius", 3.5), d("crack-damage", 6),
                    (int) d("crack-count", 7), (int) d("crack-length", 8), t("crack-seconds", 5), t("stomp-cooldown", 12),
                    t("awaken-seconds", 2.5));
        }

        private static double d(String k, double def) {
            return de.patrick.forgottenruins.BalanceFile.d("behemoth." + k, def);
        }

        private static int t(String k, double def) {
            return de.patrick.forgottenruins.BalanceFile.ticks("behemoth." + k, def);
        }
    }

    static final String AXE = "axtschlag", FIRE = "feuer", STOMP = "stampfer";
    public static final List<String> ATTACKS = List.of(AXE, FIRE, STOMP);

    // Ablauf der Angriffe (Ticks ab Beginn)
    private static final int AXE_STRIKE_POSE = 14, AXE_HIT = 18, AXE_IDLE = 26, AXE_END = 34;
    private static final int FIRE_SPIT_POSE = 20, FIRE_START = 24;
    private static final int STOMP_JUMP = 12, STOMP_LAND_LATEST = 40;
    /** Flammen treffen alle so viele Ticks. */
    private static final int FIRE_HIT_EVERY = 5;

    private static final TextColor TEXT = TextColor.color(0xE0502C);
    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(255, 110, 30), 1.3f);

    private final MiniBoss.Arena arena;
    private final MichaelFigure figure;
    private final Config cfg;
    private final boolean itemFlip;
    private final Zombie body;
    private final World world;
    private final BossBar bar;
    private final Set<UUID> barViewers = new HashSet<>();

    private int age;
    private int awaken;
    private String attack;
    private int attackTicks;
    private int axeCd, fireCd = 80, stompCd = 120;
    private long decayUntil;
    private float yaw;
    private Player target;
    private Location lastPos;
    private int stepTicks;
    private boolean stepToggle;
    /** Bodenstampfer: in der Luft seit dem Absprung, Tick der Landung (-1 = noch nicht gelandet). */
    private boolean airborne;
    private int landedAt = -1;
    private final Set<UUID> stompHit = new HashSet<>();
    /** TP14 (0.70): aktuelle Riss-Stufe 0..4 (75/50/25/10 % HP); beim Ende ohne Tod zurueck auf 0. */
    private int woundStage;
    private boolean dying;

    /** Magma-Risse: Block -> alter Zustand und Tick (Spielzeit), zu dem er zurueckkommt. */
    private final Map<Block, Crack> cracks = new LinkedHashMap<>();
    /** Risse, die noch wachsen: Block wird zu Magma im Tick {@code at} (Spielzeit). */
    private final List<PendingCrack> pending = new ArrayList<>();

    private record Crack(BlockData old, long restoreAt) {
    }

    private record PendingCrack(Block block, long at) {
    }

    public BehemothBoss(MiniBoss.Arena arena, MichaelFigure figure, Config cfg, boolean itemFlip, NamespacedKey key, String siteId) {
        this.arena = arena;
        this.figure = figure;
        this.cfg = cfg;
        this.itemFlip = itemFlip;
        Location home = arena.home();
        this.world = home.getWorld();
        this.yaw = home.getYaw();
        this.body = this.world.spawn(home, Zombie.class, z -> {
            z.setAdult();
            z.setSilent(true);
            z.setPersistent(false);
            z.setRemoveWhenFarAway(false);
            z.setCanPickupItems(false);
            z.setShouldBurnInDay(false);
            z.setInvisible(true);
            z.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
            z.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
            z.getEquipment().clear();
            z.customName(Component.text("Behemoth"));
            z.setCustomNameVisible(false);
            z.getPersistentDataContainer().set(key, PersistentDataType.STRING, siteId);
            set(z, Attribute.SCALE, cfg.hitboxScale());
            set(z, Attribute.MAX_HEALTH, cfg.health());
            z.setHealth(cfg.health());
            set(z, Attribute.MOVEMENT_SPEED, cfg.speed());
            set(z, Attribute.FOLLOW_RANGE, 64);
            set(z, Attribute.ARMOR, 0);
            set(z, Attribute.KNOCKBACK_RESISTANCE, 1.0);
            set(z, Attribute.SPAWN_REINFORCEMENTS, 0);
            set(z, Attribute.STEP_HEIGHT, 1.2);
        });
        Bukkit.getMobGoals().removeAllGoals(this.body);
        this.lastPos = this.body.getLocation();
        this.bar = BossBar.bossBar(Component.text("Behemoth", TEXT), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        // Erwachen: richtet sich auf, bruellt, Augen gluehen
        this.awaken = Math.max(10, cfg.awakenTicks());
        this.figure.finish(StatueModels.Finish.NORMAL);                   // TP14: startet heil (Test-Fassung weg)
        this.figure.pose(BehemothFigure.POSE_AWAKEN, Math.min(20, this.awaken), itemFlip);
        this.figure.eyes(true);
        Location at = home.clone().add(0, 2, 0);
        this.world.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 2.5f, 0.55f);
        this.world.playSound(at, "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 1.5f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, at, 70, 0.8, 1.4, 0.8, 0, Material.BLACKSTONE.createBlockData());
        this.world.spawnParticle(Particle.LAVA, at.clone().add(0, 1, 0), 20, 0.8, 1.0, 0.8, 0);
    }

    private static void set(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    @Override
    public LivingEntity body() {
        return this.body;
    }

    @Override
    public boolean isBody(UUID id) {
        return this.body.getUniqueId().equals(id);
    }

    @Override
    public String currentAttack() {
        return this.attack;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    @Override
    public void tick() {
        tickCracks();
        if (!this.body.isValid()) return;
        this.age++;
        List<Player> fighters = this.arena.fighters();
        updateBar();
        updateWounds();
        keepInHall();
        if (this.axeCd > 0) this.axeCd--;
        if (this.fireCd > 0) this.fireCd--;
        if (this.stompCd > 0) this.stompCd--;
        decayEffects();

        if (this.awaken > 0) {
            if (--this.awaken == 0) this.figure.pose(BehemothFigure.POSE_IDLE, 12, this.itemFlip);
            follow();
            return;
        }
        this.target = nearest(fighters);

        if (this.attack != null) tickAttack(fighters);
        else if (this.target != null) choose(fighters);
        if (this.attack == null) walk();
        else if (!STOMP.equals(this.attack) || !this.airborne) this.body.getPathfinder().stopPathfinding();
        if (this.target != null && turnable()) faceTowards(this.target.getLocation(), turnSpeed());
        follow();
    }

    private Player nearest(List<Player> fighters) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        Location me = this.body.getLocation();
        for (Player p : fighters) {
            double d = p.getLocation().distanceSquared(me);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    /** Waehrend des Hiebs und der Landung dreht er sich nicht nach; beim Feuerspucken nur langsam. */
    private boolean turnable() {
        if (AXE.equals(this.attack)) return this.attackTicks < AXE_STRIKE_POSE - 2;
        if (STOMP.equals(this.attack)) return this.attackTicks < STOMP_JUMP;
        return true;
    }

    private float turnSpeed() {
        if (FIRE.equals(this.attack)) return this.attackTicks < FIRE_START ? 6f : 2.5f;   // Flammen drehen langsam mit
        return this.attack == null ? 12f : 6f;                                             // schwer, dreht traege
    }

    private void choose(List<Player> fighters) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;                       // 0.84 Labor: greift nur auf Befehl an
        Location me = this.body.getLocation();
        double d = horizontal(this.target.getLocation(), me);
        int near = 0;
        for (Player p : fighters) if (horizontal(p.getLocation(), me) <= this.cfg.stompRadius() + 2.5) near++;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        // Bodenstampfer: wenn mehrere nah sind, oder ab und zu
        if (this.stompCd == 0 && near > 0 && (near >= 2 || r.nextFloat() < 0.03f)) {
            start(STOMP);
            return;
        }
        if (this.axeCd == 0 && d <= this.cfg.axeReach()) {
            start(AXE);
            return;
        }
        // Feuerspucken: auf mittlere Entfernung, oder wenn jemand ausserhalb der Axt bleibt
        if (this.fireCd == 0 && d > 2.5 && d <= this.cfg.fireRange() + 1 && (d > this.cfg.axeReach() || r.nextFloat() < 0.05f)) {
            start(FIRE);
        }
    }

    private void start(String name) {
        this.attack = name;
        this.attackTicks = 0;
        Location at = this.body.getLocation();
        switch (name) {
            case AXE -> {
                this.figure.pose(BehemothFigure.POSE_WINDUP, 12, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.ravager.attack", SoundCategory.HOSTILE, 1.2f, 0.6f);
            }
            case FIRE -> {
                this.figure.pose(BehemothFigure.POSE_INHALE, 14, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.blaze.ambient", SoundCategory.HOSTILE, 1.8f, 0.5f);
            }
            case STOMP -> {
                this.figure.pose(BehemothFigure.POSE_CROUCH, 10, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.ravager.step", SoundCategory.HOSTILE, 2.0f, 0.5f);
                this.airborne = false;
                this.landedAt = -1;
                this.stompHit.clear();
            }
            default -> { }
        }
    }

    private void tickAttack(List<Player> fighters) {
        this.attackTicks++;
        int t = this.attackTicks;
        switch (this.attack) {
            case AXE -> {
                if (t == AXE_STRIKE_POSE) this.figure.pose(BehemothFigure.POSE_STRIKE, 4, this.itemFlip);
                if (t == AXE_HIT) axeHit(fighters);
                if (t == AXE_IDLE) this.figure.pose(BehemothFigure.POSE_IDLE, 10, this.itemFlip);
                if (t >= AXE_END) end();
            }
            case FIRE -> {
                int stop = FIRE_START + this.cfg.fireTicks();
                if (t < FIRE_SPIT_POSE) inhaleEffect();
                if (t == FIRE_SPIT_POSE) this.figure.pose(BehemothFigure.POSE_FIRE, 5, this.itemFlip);
                if (t >= FIRE_START && t < stop) flames(fighters, t - FIRE_START);
                if (t == stop) this.figure.pose(BehemothFigure.POSE_IDLE, 12, this.itemFlip);
                if (t >= stop + 10) end();
            }
            case STOMP -> tickStomp(fighters, t);
            default -> end();
        }
    }

    private void end() {
        switch (this.attack) {
            case AXE -> this.axeCd = this.cfg.axeCooldown();
            case FIRE -> this.fireCd = this.cfg.fireCooldown();
            case STOMP -> this.stompCd = this.cfg.stompCooldown();
            default -> { }
        }
        this.attack = null;
        this.attackTicks = 0;
        this.airborne = false;
        this.landedAt = -1;
    }

    // ---- Axtschlag

    private void axeHit(List<Player> fighters) {
        Location me = this.body.getLocation();
        Vector fwd = forward();
        this.world.playSound(me, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 1.5f, 0.5f);
        this.world.playSound(me, "minecraft:item.mace.smash_ground", SoundCategory.HOSTILE, 1.2f, 0.7f);
        Location sweep = me.clone().add(fwd.clone().multiply(2.4)).add(0, 1.0, 0);
        this.world.spawnParticle(Particle.SWEEP_ATTACK, sweep, 3, 0.9, 0.3, 0.9, 0);
        this.world.spawnParticle(Particle.BLOCK, me.clone().add(fwd.clone().multiply(3.5)), 20, 0.5, 0.1, 0.5, 0,
                Material.BLACKSTONE.createBlockData());
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, me, fwd, this.cfg.axeReach() + 0.7, 55, 100, String.format(java.util.Locale.GERMANY, "%.1f", this.cfg.axeDamage()));     // 0.84 Labor
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, 0.9);
        for (Player p : fighters) {
            Vector to = p.getLocation().toVector().subtract(me.toVector());
            double dy = to.getY();
            to.setY(0);
            double dist = to.length();
            if (dist > this.cfg.axeReach() + 0.7 || dy < -1.5 || dy > 3.5) continue;
            if (dist > 0.9 && angle(fwd, to) > 55) continue;                 // Bogen von gut 100 Grad vor ihm
            p.damage(this.cfg.axeDamage(), this.body);
            p.setVelocity(to.normalize().multiply(0.9).setY(0.4));
            this.world.playSound(p.getLocation(), "minecraft:entity.iron_golem.attack", SoundCategory.HOSTILE, 1.0f, 0.6f);
        }
    }

    // ---- Feuerspucken

    /** Maul: vor und ueber der Mitte (Kopf ragt nach vorn). */
    private Location mouth() {
        return this.body.getLocation().add(forward().multiply(1.5 * this.cfg.scale())).add(0, 2.9 * this.cfg.scale(), 0);
    }

    private void inhaleEffect() {
        if (this.attackTicks % 2 != 0) return;
        Location m = mouth();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 3; i++) {
            Vector off = new Vector(r.nextDouble(-1, 1), r.nextDouble(-0.6, 0.6), r.nextDouble(-1, 1)).normalize().multiply(1.6);
            this.world.spawnParticle(Particle.SMALL_FLAME, m.clone().add(off), 0, -off.getX(), -off.getY(), -off.getZ(), 0.07);
        }
        this.world.spawnParticle(Particle.SMOKE, m, 3, 0.15, 0.1, 0.15, 0.01);
        if (this.attackTicks % 8 == 0) this.world.playSound(m, "minecraft:block.fire.ambient", SoundCategory.HOSTILE, 1.5f, 0.6f);
    }

    /** Richtung des Strahls: Blickrichtung, leicht zum Boden bzw. zum Ziel geneigt. */
    private Vector fireDirection() {
        Vector fwd = forward();
        double pitch = -0.25;                                             // leicht nach unten
        if (this.target != null) {
            Location m = mouth();
            double h = horizontal(de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()), m);
            double dy = this.target.getLocation().getY() + 1.0 - m.getY();
            if (h > 0.5) pitch = Math.max(-0.7, Math.min(0.3, Math.atan2(dy, h)));
        }
        return fwd.multiply(Math.cos(pitch)).setY(Math.sin(pitch)).normalize();
    }

    private void flames(List<Player> fighters, int k) {
        Location m = mouth();
        Vector dir = fireDirection();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double half = Math.toRadians(this.cfg.fireAngle() / 2);
        double range = this.cfg.fireRange();
        for (int i = 0; i < 14; i++) {
            Vector v = jitter(dir, half * 0.9, r);
            this.world.spawnParticle(Particle.FLAME, m, 0, v.getX(), v.getY(), v.getZ(), 0.45 + r.nextDouble() * 0.2);
        }
        for (int i = 0; i < 3; i++) {
            Vector v = jitter(dir, half * 0.7, r);
            this.world.spawnParticle(Particle.LARGE_SMOKE, m, 0, v.getX(), v.getY() + 0.1, v.getZ(), 0.18);
        }
        if (k % 3 == 0) {
            double d = 1.5 + r.nextDouble() * (range - 1.5);
            Location l = m.clone().add(jitter(dir, half * 0.8, r).multiply(d));
            this.world.spawnParticle(Particle.DUST, l, 3, 0.3, 0.3, 0.3, 0, EMBER);
        }
        if (k % 8 == 0) {
            this.world.playSound(m, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.6f, 0.5f);
            this.world.playSound(m, "minecraft:item.firecharge.use", SoundCategory.HOSTILE, 1.2f, 0.6f);
        }
        if (k % FIRE_HIT_EVERY != 0) return;
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, m.clone().subtract(0, 0.9, 0), dir, range + 0.5,
                Math.toDegrees(half + 0.12));                               // 0.84 Labor
        for (Player p : fighters) {
            Location c = p.getLocation().add(0, 0.9, 0);
            Vector to = c.toVector().subtract(m.toVector());
            double dist = to.length();
            if (dist > range + 0.5) continue;
            if (dist > 0.8 && to.angle(dir) > half + 0.12) continue;   // etwas Spielraum fuer die Trefferbox
            p.damage(this.cfg.fireDamage(), this.body);
            p.setFireTicks(Math.max(p.getFireTicks(), 70));
        }
    }

    /** Zufaellige Richtung innerhalb des Kegels um {@code dir}. */
    private static Vector jitter(Vector dir, double maxAngle, ThreadLocalRandom r) {
        Vector up = Math.abs(dir.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector a = dir.clone().crossProduct(up).normalize();
        Vector b = dir.clone().crossProduct(a).normalize();
        double ang = Math.sqrt(r.nextDouble()) * maxAngle, rot = r.nextDouble() * Math.PI * 2;
        return dir.clone().multiply(Math.cos(ang))
                .add(a.multiply(Math.sin(ang) * Math.cos(rot))).add(b.multiply(Math.sin(ang) * Math.sin(rot) * 0.6)).normalize();
    }

    // ---- Bodenstampfer mit Magma-Rissen

    private void tickStomp(List<Player> fighters, int t) {
        if (t == STOMP_JUMP) {
            Vector push = new Vector();
            if (this.target != null) {
                push = this.target.getLocation().toVector().subtract(this.body.getLocation().toVector()).setY(0);
                double len = push.length();
                push = len < 0.5 ? new Vector() : push.multiply(Math.min(0.45, len * 0.08) / len);
            }
            this.body.setVelocity(push.setY(0.72));
            this.airborne = true;
            this.world.playSound(this.body.getLocation(), "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 1.6f, 0.75f);
            this.world.spawnParticle(Particle.BLOCK, this.body.getLocation(), 30, 0.8, 0.1, 0.8, 0, Material.BLACKSTONE.createBlockData());
        }
        if (this.landedAt < 0 && this.airborne && t > STOMP_JUMP + 4 && (this.body.isOnGround() || t >= STOMP_LAND_LATEST)) {
            this.landedAt = t;
            land(fighters);
        }
        if (this.landedAt > 0) {
            if (t == this.landedAt + 18) this.figure.pose(BehemothFigure.POSE_IDLE, 14, this.itemFlip);
            if (t >= this.landedAt + 30) end();
        } else if (t > STOMP_LAND_LATEST + 5) {
            end();
        }
    }

    private void land(List<Player> fighters) {
        this.airborne = false;
        this.figure.pose(BehemothFigure.POSE_STOMP, 3, this.itemFlip);
        Location c = this.body.getLocation();
        this.world.playSound(c, "minecraft:item.mace.smash_ground_heavy", SoundCategory.HOSTILE, 2.5f, 0.5f);
        this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.2f, 0.6f);
        this.world.playSound(c, "minecraft:block.lava.extinguish", SoundCategory.HOSTILE, 1.5f, 0.5f);
        this.world.spawnParticle(Particle.EXPLOSION, c.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0);
        this.world.spawnParticle(Particle.BLOCK, c.clone().add(0, 0.2, 0), 80, 2.0, 0.2, 2.0, 0, Material.BLACKSTONE.createBlockData());
        this.world.spawnParticle(Particle.LAVA, c.clone().add(0, 0.3, 0), 15, 1.5, 0.2, 1.5, 0);
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, this.cfg.stompRadius(), 100, String.format(java.util.Locale.GERMANY, "%.1f", this.cfg.stompDamage()));            // 0.84 Labor
        for (Player p : fighters) {
            Vector to = p.getLocation().toVector().subtract(c.toVector());
            double dy = to.getY();
            to.setY(0);
            if (to.length() > this.cfg.stompRadius() || dy > 2.0 || dy < -1.5) continue;
            if (!this.stompHit.add(p.getUniqueId())) continue;
            p.damage(this.cfg.stompDamage(), this.body);
            Vector push = to.lengthSquared() < 0.01 ? forward() : to.normalize();
            p.setVelocity(push.multiply(1.0).setY(0.55));
        }
        planCracks(c);
    }

    /**
     * Sternfoermige Risse vom Landepunkt aus. Jeder Riss waechst einen Block pro Tick nach aussen und schlaengelt sich
     * ein wenig. Nur feste, volle Bodenbloecke mit freiem Raum darueber werden zu Magma, keine Truhen, kein Gitter,
     * nichts ausserhalb der Halle und nicht der Sockel.
     */
    private void planCracks(Location c) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Block ground = groundBelow(c);
        if (ground == null) return;
        int y = ground.getY();
        long now = this.world.getGameTime();
        int n = Math.max(1, this.cfg.crackCount());
        double base = r.nextDouble() * Math.PI * 2;
        Location home = this.arena.home();
        Set<Block> planned = new HashSet<>();
        for (int i = 0; i < n; i++) {
            double a = base + i * 2 * Math.PI / n + r.nextDouble(-0.25, 0.25);
            double x = c.getX(), z = c.getZ(), side = 0;
            for (int step = 1; step <= this.cfg.crackLength(); step++) {
                side = Math.max(-1.2, Math.min(1.2, side + r.nextDouble(-0.45, 0.45)));
                double px = x + Math.cos(a) * step - Math.sin(a) * side;
                double pz = z + Math.sin(a) * step + Math.cos(a) * side;
                Block b = floorNear(px, y, pz);
                if (b == null || !planned.add(b)) continue;
                if (b.getLocation().add(0.5, 1, 0.5).distanceSquared(home) < 2.5 * 2.5) continue;   // Sockel bleibt
                this.pending.add(new PendingCrack(b, now + 1 + step));
            }
        }
        // die Mitte unter ihm reisst sofort
        if (eligible(ground) && ground.getLocation().add(0.5, 1, 0.5).distanceSquared(home) >= 2.5 * 2.5) {
            this.pending.add(new PendingCrack(ground, now));
        }
    }

    private Block groundBelow(Location l) {
        Block b = l.getBlock();
        for (int i = 0; i < 4; i++) {
            if (b.getType().isSolid()) return b;
            b = b.getRelative(0, -1, 0);
        }
        return null;
    }

    /** Bodenblock nahe der Hoehe {@code y}: eine Stufe hoeher oder bis zwei tiefer, freier Raum darueber. */
    private Block floorNear(double x, int y, double z) {
        for (int dy = 1; dy >= -2; dy--) {
            Block b = this.world.getBlockAt((int) Math.floor(x), y + dy, (int) Math.floor(z));
            if (eligible(b)) return b;
        }
        return null;
    }

    private boolean eligible(Block b) {
        if (this.cracks.containsKey(b)) return false;
        Material m = b.getType();
        if (!m.isSolid() || !m.isOccluding() || m == Material.MAGMA_BLOCK || m == Material.BEDROCK) return false;
        if (b.getState() instanceof TileState) return false;
        Block above = b.getRelative(0, 1, 0);
        if (!above.isPassable() || above.isLiquid()) return false;
        return this.arena.inHall(above.getLocation().add(0.5, 0.1, 0.5));
    }

    /** Jeden Tick (auch nach dem Kampf noch, bis alles zurueck ist): Risse wachsen lassen und zuruecksetzen. */
    private void tickCracks() {
        if (this.pending.isEmpty() && this.cracks.isEmpty()) return;
        long now = this.world.getGameTime();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Iterator<PendingCrack> it = this.pending.iterator(); it.hasNext(); ) {
            PendingCrack pc = it.next();
            if (pc.at() > now) continue;
            it.remove();
            Block b = pc.block();
            if (!eligible(b)) continue;
            this.cracks.put(b, new Crack(b.getBlockData(), now + this.cfg.crackTicks() + r.nextInt(0, 30)));
            b.setType(Material.MAGMA_BLOCK, false);
            this.arena.protect(b, true);
            Location top = b.getLocation().add(0.5, 1.05, 0.5);
            this.world.spawnParticle(Particle.LAVA, top, 2, 0.25, 0.05, 0.25, 0);
            this.world.spawnParticle(Particle.FLAME, top, 3, 0.3, 0.05, 0.3, 0.01);
            this.world.spawnParticle(Particle.BLOCK, top, 6, 0.3, 0.05, 0.3, 0, Material.BLACKSTONE.createBlockData());
            if (r.nextFloat() < 0.3f) this.world.playSound(top, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
            crackHit(top);
        }
        for (Iterator<Map.Entry<Block, Crack>> it = this.cracks.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, Crack> e = it.next();
            Block b = e.getKey();
            if (e.getValue().restoreAt() > now) {
                if (r.nextFloat() < 0.04f) this.world.spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 1, 0.2, 0, 0.2, 0.01);
                continue;
            }
            restore(b, e.getValue());
            it.remove();
        }
    }

    private void restore(Block b, Crack c) {
        if (b.getType() == Material.MAGMA_BLOCK) b.setBlockData(c.old(), false);
        this.arena.protect(b, false);
        this.world.spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1.05, 0.5), 3, 0.25, 0.05, 0.25, 0.01);
    }

    /** Wer auf einem frisch aufreissenden Block steht, nimmt Schaden und brennt (danach wirkt das Magma selbst). */
    private void crackHit(Location top) {
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, top, 0.8);                             // 0.84 Labor: Magma-Riss
        for (Player p : this.arena.fighters()) {
            Location l = p.getLocation();
            double dx = l.getX() - top.getX(), dz = l.getZ() - top.getZ(), dy = l.getY() - top.getY();
            if (dx * dx + dz * dz > 0.8 * 0.8 || dy < -0.3 || dy > 1.6) continue;
            p.damage(this.cfg.crackDamage(), this.body);
            p.setFireTicks(Math.max(p.getFireTicks(), 80));
        }
    }

    /** Alle Risse sofort zurueck (Niederlage, Sieg, Abschalten). */
    private void restoreAll() {
        this.pending.clear();
        for (Map.Entry<Block, Crack> e : this.cracks.entrySet()) restore(e.getKey(), e.getValue());
        this.cracks.clear();
    }

    /** Liegen noch Risse? Dann muss der Ort {@link #tick()} weiter aufrufen, bis sie zurueck sind. */
    public boolean hasCracks() {
        return !this.cracks.isEmpty() || !this.pending.isEmpty();
    }

    // =====================================================================
    // Schaden
    // =====================================================================

    @Override
    public Hit onHit(Location source) {
        if (this.awaken > 0) return Hit.IMMUNE;
        if (!isDecayed()) {
            this.world.playSound(this.body.getLocation().add(0, 1.5, 0), "forgotten_ruins:statue.immune", SoundCategory.HOSTILE, 1.0f,
                    0.45f + ThreadLocalRandom.current().nextFloat() * 0.1f);
            return Hit.IMMUNE;
        }
        this.world.playSound(this.body.getLocation().add(0, 1.5, 0), "minecraft:block.basalt.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
        return Hit.DAMAGE;
    }

    @Override
    public boolean splash(Location hit, int ticks) {
        if (hit.getWorld() != this.world) return false;
        if (!this.body.getBoundingBox().expand(4.0, 2.0, 4.0).contains(hit.toVector())) return false;
        this.decayUntil = Math.max(this.decayUntil, this.world.getGameTime() + ticks);
        Location at = this.body.getLocation().add(0, 1.8, 0);
        this.world.spawnParticle(Particle.BLOCK, at, 50, 0.8, 1.4, 0.8, 0, Material.GRAVEL.createBlockData());
        this.world.playSound(at, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 1.5f, 0.5f);
        return true;
    }

    @Override
    public boolean isDecayed() {
        return this.world.getGameTime() < this.decayUntil;
    }

    private void decayEffects() {
        if (!isDecayed() || this.age % 5 != 0) return;
        Location at = this.body.getLocation().add(0, 2.2, 0);
        this.world.spawnParticle(Particle.FALLING_DUST, at, 5, 0.7, 1.1, 0.7, 0, Material.GRAVEL.createBlockData());
    }

    // =====================================================================
    // Bewegung und Aussehen
    // =====================================================================

    private void walk() {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        if (this.target == null) {
            this.body.getPathfinder().stopPathfinding();
            return;
        }
        double d = horizontal(this.target.getLocation(), this.body.getLocation());
        if (d <= this.cfg.axeReach() - 1.2) this.body.getPathfinder().stopPathfinding();
        else if (this.age % 8 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(this.target, 1.0);
    }

    private void keepInHall() {
        if (this.age % 10 != 0 || this.arena.inHall(this.body.getLocation())) return;
        this.body.teleport(this.arena.home());
        this.body.getPathfinder().stopPathfinding();
    }

    private void faceTowards(Location l, float maxStep) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        Vector d = l.toVector().subtract(this.body.getLocation().toVector());
        if (d.getX() * d.getX() + d.getZ() * d.getZ() < 0.01) return;
        float want = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
        float diff = wrap(want - this.yaw);
        this.yaw = wrap(this.yaw + Math.max(-maxStep, Math.min(maxStep, diff)));
    }

    /** Figur zum Koerper: Ort, Blickrichtung, schwere Schritte. */
    private void follow() {
        Location now = this.body.getLocation();
        double dx = now.getX() - this.lastPos.getX(), dz = now.getZ() - this.lastPos.getZ();
        boolean moving = dx * dx + dz * dz > 0.02 * 0.02;
        if (this.attack == null && this.awaken == 0) {
            if (moving) {
                if (++this.stepTicks >= 9) {
                    this.stepTicks = 0;
                    this.stepToggle = !this.stepToggle;
                    this.figure.pose(this.stepToggle ? BehemothFigure.POSE_STEP_A : BehemothFigure.POSE_STEP_B, 9, this.itemFlip);
                    this.world.playSound(now, "minecraft:entity.ravager.step", SoundCategory.HOSTILE, 1.2f, 0.55f);
                    this.world.spawnParticle(Particle.BLOCK, now, 6, 0.6, 0.05, 0.6, 0, Material.BLACKSTONE.createBlockData());
                }
            } else if (this.figure.pose() == BehemothFigure.POSE_STEP_A || this.figure.pose() == BehemothFigure.POSE_STEP_B) {
                this.figure.pose(BehemothFigure.POSE_IDLE, 10, this.itemFlip);
                this.stepTicks = 0;
            }
        }
        this.body.setRotation(this.yaw, 0);
        this.figure.place(now, this.yaw);
        this.lastPos = now;
    }

    private Vector forward() {
        double r = Math.toRadians(this.yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    private static double angle(Vector a, Vector b) {
        double la = Math.sqrt(a.getX() * a.getX() + a.getZ() * a.getZ()), lb = Math.sqrt(b.getX() * b.getX() + b.getZ() * b.getZ());
        if (la < 1e-6 || lb < 1e-6) return 0;
        double c = (a.getX() * b.getX() + a.getZ() * b.getZ()) / (la * lb);
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c))));
    }

    private static double horizontal(Location a, Location b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static float wrap(float a) {
        a %= 360f;
        if (a >= 180f) a -= 360f;
        if (a < -180f) a += 360f;
        return a;
    }

    private void updateBar() {
        if (this.age % 5 != 0) return;
        double max = this.cfg.health();
        this.bar.progress((float) Math.max(0, Math.min(1, this.body.getHealth() / max)));
        this.bar.color(isDecayed() ? BossBar.Color.WHITE : BossBar.Color.RED);
        this.bar.name(Component.text("Behemoth" + PlayerScaling.barSuffix(this.body, "behemoth"), TEXT));   // 0.99.2: Mehrspieler sichtbar
        Set<UUID> now = new HashSet<>();
        for (Player p : this.world.getPlayers()) if (this.arena.inHall(p.getLocation())) now.add(p.getUniqueId());
        for (UUID id : now) if (this.barViewers.add(id)) { Player p = Bukkit.getPlayer(id); if (p != null) p.showBossBar(this.bar); }
        this.barViewers.removeIf(id -> {
            if (now.contains(id)) return false;
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(this.bar);
            return true;
        });
    }

    // =====================================================================
    // TP14 (0.70): Lavarisse je HP-Stufe
    // =====================================================================

    private static final double[] WOUND_DEFAULTS = {0.75, 0.50, 0.25, 0.10};

    /** Riss-Stufe fuer diesen HP-Anteil (0 = heil). Schwellen in balance.yml {@code behemoth.wounds.stage-1..4}. */
    public static int woundStageFor(double ratio) {
        int stage = 0;
        for (int i = 0; i < 4; i++)
            if (ratio <= de.patrick.forgottenruins.BalanceFile.d("behemoth.wounds.stage-" + (i + 1), WOUND_DEFAULTS[i])) stage = i + 1;
        return stage;
    }

    private void updateWounds() {
        if (!de.patrick.forgottenruins.BalanceFile.b("behemoth.wounds.enabled", true)) return;
        int stage = woundStageFor(this.body.getHealth() / this.cfg.health());
        if (stage != this.woundStage) {
            boolean worse = stage > this.woundStage;
            this.woundStage = stage;
            this.figure.finish(StatueModels.Finish.wound(stage));
            if (worse) woundBurst(stage);
        }
        woundEmbers();
    }

    /** Neue Risse brechen auf: Glut spritzt, Stein bricht, Zischen. */
    private void woundBurst(int stage) {
        Location at = this.body.getLocation().add(0, 2.0, 0);
        this.world.playSound(at, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(at, "minecraft:block.lava.pop", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.playSound(at, "minecraft:entity.ravager.hurt", SoundCategory.HOSTILE, 1.6f, 0.5f);
        if (stage >= 4) this.world.playSound(at, "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 1.4f, 0.5f);
        this.world.spawnParticle(Particle.LAVA, at, 10 + stage * 6, 0.8, 1.2, 0.8, 0);
        this.world.spawnParticle(Particle.DUST, at, 40 + stage * 15, 0.9, 1.4, 0.9, 0, EMBER);
        this.world.spawnParticle(Particle.BLOCK, at, 40, 0.9, 1.4, 0.9, 0, Material.BLACKSTONE.createBlockData());
    }

    /** Glut und Rauch aus den Rissen, mehr je Stufe (gleichmaessig, kein Pulsieren). */
    private void woundEmbers() {
        if (this.woundStage == 0 || this.age % 4 != 0) return;
        Location at = this.body.getLocation().add(0, 1.9, 0);
        int s = this.woundStage;
        this.world.spawnParticle(Particle.DUST, at, s * 2, 0.75, 1.1, 0.75, 0, EMBER);
        this.world.spawnParticle(Particle.DRIPPING_LAVA, at, s, 0.7, 1.0, 0.7, 0);
        if (this.age % 8 == 0) this.world.spawnParticle(Particle.SMOKE, at.clone().add(0, 0.6, 0), s * 2, 0.6, 0.9, 0.6, 0.01);
        if (s >= 3 && this.age % 12 == 0) this.world.spawnParticle(Particle.LAVA, at, 1, 0.6, 0.9, 0.6, 0);
    }

    @Override
    public void die() {
        this.dying = true;
        Location at = this.body.getLocation().add(0, 2.0, 0);
        this.world.playSound(at, "minecraft:entity.ravager.death", SoundCategory.HOSTILE, 2.0f, 0.45f);
        this.world.playSound(at, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(at, "minecraft:block.lava.extinguish", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, at, 200, 1.0, 1.8, 1.0, 0, Material.BLACKSTONE.createBlockData());
        this.world.spawnParticle(Particle.LAVA, at, 40, 1.0, 1.6, 1.0, 0);
        this.world.spawnParticle(Particle.LARGE_SMOKE, at, 40, 0.8, 1.6, 0.8, 0.03);
        remove();
    }

    @Override
    public void remove() {
        restoreAll();
        if (!this.dying && this.woundStage != 0) {                       // TP14: Reset/Niederlage = heil
            this.woundStage = 0;
            this.figure.finish(StatueModels.Finish.NORMAL);
        }
        for (UUID id : this.barViewers) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(this.bar);
        }
        this.barViewers.clear();
        if (this.body.isValid()) this.body.remove();
    }

    @Override
    public boolean force(String name) {
        if (!ATTACKS.contains(name)) return false;
        if (this.awaken > 0) this.awaken = 1;
        if (this.attack != null) {
            this.attack = null;
            this.airborne = false;
            this.landedAt = -1;
        }
        start(name);
        return true;
    }

    /** TP14-Test: HP knapp unter die Schwelle der Stufe setzen (0 = volle HP). */
    public void testWound(int stage) {
        double ratio = stage <= 0 ? 1.0 : Math.max(0.01,
                de.patrick.forgottenruins.BalanceFile.d("behemoth.wounds.stage-" + stage, WOUND_DEFAULTS[stage - 1]) - 0.01);
        this.body.setHealth(Math.max(1, Math.min(this.cfg.health(), this.cfg.health() * ratio)));
    }

    @Override
    public void decay(int ticks) {
        this.decayUntil = this.world.getGameTime() + ticks;
    }
}
