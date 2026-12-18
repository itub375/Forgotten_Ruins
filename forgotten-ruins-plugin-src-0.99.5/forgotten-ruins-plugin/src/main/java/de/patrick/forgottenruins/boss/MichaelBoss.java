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
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.inventory.ItemStack;
import de.patrick.forgottenruins.statue.StatueModels;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mini-Boss Michael im Kampf (Roadmap MB1/MB2, 0.26 Schritt 2).
 * <p>
 * Koerper: unsichtbarer, vergroesserter Zombie ohne eigene KI (Trefferbox, Leben, Wegfindung), die Figur
 * ({@link MichaelFigure}) folgt ihm. Bewegt sich frei, auch wenn man hinsieht, teleportiert sich nicht und bleibt in
 * der Halle. Verwundbar nur, solange der Trank des Zerfalls wirkt. Keine Phasen.
 * <p>
 * Angriffe:
 * <ul>
 *   <li><b>Schwertschlag</b>: ausholen, Hieb schraeg nach vorn, trifft im Bogen vor ihm.</li>
 *   <li><b>Heilige Druckwelle</b>: Schwert zum Himmel, dann kniend in den Boden; Ring aus Licht trifft alle im Umkreis.</li>
 *   <li><b>Schildblock</b>: haelt den Schild vor sich und blockt alle Treffer von vorn; danach Pause.</li>
 * </ul>
 * Ablauf (Erwachen, Sieg, Scheitern) steuert der Ort ueber {@link Arena}.
 */
public final class MichaelBoss implements MiniBoss {

    /** Was der Kampf vom Ort braucht (0.39: gemeinsam mit Behemoth, siehe {@link MiniBoss.Arena}). */
    public interface Arena extends MiniBoss.Arena {
    }

    /** Werte aus balance.yml, Abschnitt {@code michael}. Zeiten in Ticks. */
    public record Config(double scale, double hitboxScale, double health, double speed, double swordDamage, double swordReach,
                         int swordCooldown, double waveDamage, double waveRadius, int waveCooldown, int shieldTicks,
                         int shieldCooldown, double shieldAngle, int awakenTicks) {
        public static Config load() {
            return new Config(
                    de.patrick.forgottenruins.BalanceFile.d("michael.scale", 1.0),
                    de.patrick.forgottenruins.BalanceFile.d("michael.hitbox-scale", 1.7),
                    de.patrick.forgottenruins.BalanceFile.d("michael.health", 200),
                    de.patrick.forgottenruins.BalanceFile.d("michael.speed", 0.23),
                    de.patrick.forgottenruins.BalanceFile.d("michael.sword-damage", 8),
                    de.patrick.forgottenruins.BalanceFile.d("michael.sword-reach", 4.0),
                    de.patrick.forgottenruins.BalanceFile.ticks("michael.sword-cooldown", 1.5),
                    de.patrick.forgottenruins.BalanceFile.d("michael.wave-damage", 10),
                    de.patrick.forgottenruins.BalanceFile.d("michael.wave-radius", 6.0),
                    de.patrick.forgottenruins.BalanceFile.ticks("michael.wave-cooldown", 10),
                    de.patrick.forgottenruins.BalanceFile.ticks("michael.shield-seconds", 4),
                    de.patrick.forgottenruins.BalanceFile.ticks("michael.shield-cooldown", 8),
                    de.patrick.forgottenruins.BalanceFile.d("michael.shield-angle", 120),
                    de.patrick.forgottenruins.BalanceFile.ticks("michael.awaken-seconds", 2));
        }
    }

    static final String SWORD = "schwertschlag", WAVE = "druckwelle", SHIELD = "schildblock";
    public static final List<String> ATTACKS = List.of(SWORD, WAVE, SHIELD);

    // Ablauf der Angriffe (Ticks ab Beginn)
    private static final int SWORD_HIT = 12, SWORD_END = 26;
    private static final int WAVE_KNEEL = 30, WAVE_HIT = 35, WAVE_END = 58;
    /** Wie lange der Ring der Druckwelle waechst. */
    private static final int WAVE_RING_TICKS = 8;

    private static final TextColor TEXT = TextColor.color(0xF2E6B0);
    private static final Particle.DustOptions HOLY = new Particle.DustOptions(Color.fromRGB(255, 236, 150), 1.4f);
    private static final Particle.DustOptions HOLY_SMALL = new Particle.DustOptions(Color.fromRGB(255, 248, 210), 0.9f);

    private final Arena arena;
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
    private int swordCd, waveCd = 60, shieldCd;
    private int shieldLeft;
    private long decayUntil;
    private float yaw;
    private Player target;
    private Location lastPos;
    private int stepTicks;
    private boolean stepToggle;
    private Location waveCenter;
    private final Set<UUID> waveHit = new HashSet<>();
    private int woundStage;                 // TP13 (0.72): 0 heil ... 4
    private ItemDisplay fallenWing;         // TP13: der abgebrochene Fluegel am Boden
    private int wingFall = -1;              // Ticks seit dem Abbrechen (-1 = nicht gebrochen)

    public MichaelBoss(Arena arena, MichaelFigure figure, Config cfg, boolean itemFlip, NamespacedKey key, String siteId) {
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
            z.getEquipment().clear();
            z.customName(Component.text("Michael"));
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
        this.bar = BossBar.bossBar(Component.text("Michael", TEXT), 1f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);
        // Erwachen: richtet sich auf, Augen gluehen
        this.awaken = Math.max(10, cfg.awakenTicks());
        this.figure.finish(StatueModels.Finish.NORMAL);                  // TP13: Test-Stufe vom Sockel vergessen
        this.figure.pose(MichaelFigure.POSE_AWAKEN, Math.min(20, this.awaken), itemFlip);
        this.figure.eyes(true);
        Location at = home.clone().add(0, 2, 0);
        this.world.playSound(at, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 1.2f, 0.5f);
        this.world.playSound(at, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, at, 60, 0.6, 1.2, 0.6, 0, Material.CALCITE.createBlockData());
        this.world.spawnParticle(Particle.END_ROD, at.clone().add(0, 1, 0), 30, 0.8, 1.0, 0.8, 0.02);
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
        return this.shieldLeft > 0 ? SHIELD : this.attack;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /** Jeden Tick, solange der Kampf laeuft. */
    @Override
    public void tick() {
        if (!this.body.isValid()) return;
        this.age++;
        List<Player> fighters = this.arena.fighters();
        updateBar();
        updateWounds();
        keepInHall();
        if (this.swordCd > 0) this.swordCd--;
        if (this.waveCd > 0) this.waveCd--;
        if (this.shieldCd > 0) this.shieldCd--;
        decayEffects();

        if (this.awaken > 0) {
            if (--this.awaken == 0) this.figure.pose(MichaelFigure.POSE_IDLE, 10, this.itemFlip);
            follow();
            return;
        }
        this.target = nearest(fighters);

        if (this.shieldLeft > 0) {
            tickShield();
        } else if (this.attack != null) {
            tickAttack(fighters);
        } else if (this.target != null) {
            choose(fighters);
        }
        if (this.attack == null && this.shieldLeft == 0) walk();
        else this.body.getPathfinder().stopPathfinding();
        if (this.target != null && turnable()) faceTowards(this.target.getLocation(), this.attack == null ? 18f : 8f);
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

    /** Waehrend der Hieb faellt bzw. er kniet, dreht er sich nicht mehr nach. */
    private boolean turnable() {
        if (SWORD.equals(this.attack)) return this.attackTicks < SWORD_HIT - 3;
        if (WAVE.equals(this.attack)) return this.attackTicks < WAVE_KNEEL;
        return true;
    }

    private void choose(List<Player> fighters) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;                       // 0.84 Labor: greift nur auf Befehl an
        double d = horizontal(this.target.getLocation(), this.body.getLocation());
        int near = 0;
        for (Player p : fighters) if (horizontal(p.getLocation(), this.body.getLocation()) <= this.cfg.waveRadius() - 0.5) near++;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        // Druckwelle: wenn mehrere nah sind, oder einer ausserhalb der Schwertreichweite in Reichweite der Welle steht
        if (this.waveCd == 0 && near > 0 && (near >= 2 || d > this.cfg.swordReach() || r.nextFloat() < 0.04f)) {
            start(WAVE);
            return;
        }
        if (this.swordCd == 0 && d <= this.cfg.swordReach()) {
            start(SWORD);
            return;
        }
        // ab und zu von sich aus den Schild heben, wenn jemand nah ist
        if (this.shieldCd == 0 && d <= 5 && this.age % 20 == 0 && r.nextFloat() < 0.2f) raiseShield();
    }

    private void start(String name) {
        this.attack = name;
        this.attackTicks = 0;
        Location at = this.body.getLocation();
        if (SWORD.equals(name)) {
            this.figure.pose(MichaelFigure.POSE_WINDUP, 10, this.itemFlip);
            this.world.playSound(at, "minecraft:item.armor.equip_iron", SoundCategory.HOSTILE, 1.2f, 0.6f);
        } else if (WAVE.equals(name)) {
            this.figure.pose(MichaelFigure.POSE_CHARGE, 12, this.itemFlip);
            this.world.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 2.0f, 0.7f);
            this.waveHit.clear();
        }
    }

    private void tickAttack(List<Player> fighters) {
        this.attackTicks++;
        if (SWORD.equals(this.attack)) {
            if (this.attackTicks == SWORD_HIT - 4) this.figure.pose(MichaelFigure.POSE_STRIKE, 4, this.itemFlip);
            if (this.attackTicks == SWORD_HIT) swordHit(fighters);
            if (this.attackTicks == SWORD_HIT + 6) this.figure.pose(MichaelFigure.POSE_IDLE, 10, this.itemFlip);
            if (this.attackTicks >= SWORD_END) end(true);
        } else if (WAVE.equals(this.attack)) {
            if (this.attackTicks < WAVE_KNEEL) waveChargeEffect();
            if (this.attackTicks == WAVE_KNEEL) this.figure.pose(MichaelFigure.POSE_WAVE, 5, this.itemFlip);
            if (this.attackTicks == WAVE_HIT) {
                this.waveCenter = this.body.getLocation();
                this.world.playSound(this.waveCenter, "minecraft:item.mace.smash_ground_heavy", SoundCategory.HOSTILE, 2.0f, 0.7f);
                this.world.playSound(this.waveCenter, "minecraft:block.bell.resonate", SoundCategory.HOSTILE, 2.0f, 0.8f);
                this.world.spawnParticle(Particle.EXPLOSION, this.waveCenter.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0);
            }
            if (this.attackTicks >= WAVE_HIT && this.attackTicks < WAVE_HIT + WAVE_RING_TICKS) waveRing(fighters);
            if (this.attackTicks == WAVE_END - 12) this.figure.pose(MichaelFigure.POSE_IDLE, 12, this.itemFlip);
            if (this.attackTicks >= WAVE_END) end(false);
        }
    }

    private void end(boolean sword) {
        if (sword) this.swordCd = this.cfg.swordCooldown();
        else this.waveCd = this.cfg.waveCooldown();
        this.attack = null;
        this.attackTicks = 0;
    }

    // ---- Schwertschlag

    private void swordHit(List<Player> fighters) {
        Location me = this.body.getLocation();
        Vector fwd = forward();
        this.world.playSound(me, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 1.5f, 0.6f);
        Location sweep = me.clone().add(fwd.clone().multiply(2.2)).add(0, 1.4, 0);
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, me, fwd, this.cfg.swordReach() + 0.6, 55, 100, String.format(java.util.Locale.GERMANY, "%.1f", this.cfg.swordDamage()));   // 0.84 Labor
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, 0.8);
        this.world.spawnParticle(Particle.SWEEP_ATTACK, sweep, 3, 0.8, 0.3, 0.8, 0);
        for (Player p : fighters) {
            Vector to = p.getLocation().toVector().subtract(me.toVector());
            double dy = to.getY();
            to.setY(0);
            double dist = to.length();
            if (dist > this.cfg.swordReach() + 0.6 || dy < -1.5 || dy > 3.5) continue;
            if (dist > 0.8 && angle(fwd, to) > 55) continue;                // Bogen von gut 100 Grad vor ihm
            p.damage(this.cfg.swordDamage(), this.body);
            p.setVelocity(to.normalize().multiply(0.7).setY(0.35));
            this.world.playSound(p.getLocation(), "minecraft:entity.iron_golem.attack", SoundCategory.HOSTILE, 1.0f, 0.8f);
        }
    }

    // ---- Heilige Druckwelle

    private void waveChargeEffect() {
        if (this.attackTicks % 2 != 0) return;
        Location c = this.body.getLocation().add(0, 3.3 * this.cfg.scale(), 0);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 4; i++) {
            Vector off = new Vector(r.nextDouble(-1, 1), r.nextDouble(-0.5, 1), r.nextDouble(-1, 1)).normalize().multiply(2.0);
            this.world.spawnParticle(Particle.END_ROD, c.clone().add(off), 0, -off.getX(), -off.getY(), -off.getZ(), 0.08);
        }
        if (this.attackTicks % 10 == 0) this.world.playSound(c, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 1.5f, 1.4f);
    }

    private void waveRing(List<Player> fighters) {
        int k = this.attackTicks - WAVE_HIT + 1;
        double radius = this.cfg.waveRadius() * k / WAVE_RING_TICKS;
        Location c = this.waveCenter;
        int n = (int) Math.max(12, radius * 10);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            Location l = c.clone().add(Math.cos(a) * radius, 0.25, Math.sin(a) * radius);
            this.world.spawnParticle(Particle.DUST, l, 1, 0.05, 0.05, 0.05, 0, HOLY);
            if (i % 3 == 0) this.world.spawnParticle(Particle.END_ROD, l.add(0, 0.2, 0), 0, 0, 0.12, 0, 1);
        }
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, radius + 0.6, 100, null);                      // 0.84 Labor: laufende Druckwelle
        for (Player p : fighters) {
            if (this.waveHit.contains(p.getUniqueId())) continue;
            Vector to = p.getLocation().toVector().subtract(c.toVector());
            double dy = to.getY();
            to.setY(0);
            if (to.length() > radius + 0.6 || dy > 2.5 || dy < -2.0) continue;      // ueber den Ring springen geht
            this.waveHit.add(p.getUniqueId());
            p.damage(this.cfg.waveDamage(), this.body);
            Vector push = to.lengthSquared() < 0.01 ? new Vector(0, 0, 1) : to.normalize();
            p.setVelocity(push.multiply(1.1).setY(0.5));
        }
    }

    // ---- Schildblock

    /** Schild hoch: haelt {@code shield-seconds}, danach {@code shield-cooldown} Pause. */
    private void raiseShield() {
        this.shieldLeft = this.cfg.shieldTicks();
        this.figure.pose(MichaelFigure.POSE_SHIELD, 6, this.itemFlip);
        this.world.playSound(this.body.getLocation(), "minecraft:item.armor.equip_netherite", SoundCategory.HOSTILE, 1.5f, 0.7f);
    }

    private void tickShield() {
        if (--this.shieldLeft > 0) return;
        this.shieldCd = this.cfg.shieldCooldown();
        this.figure.pose(MichaelFigure.POSE_IDLE, 8, this.itemFlip);
    }

    /** Kommt der Treffer von vorn (innerhalb des Schildwinkels)? */
    private boolean fromFront(Location source) {
        Vector to = source.toVector().subtract(this.body.getLocation().toVector()).setY(0);
        if (to.lengthSquared() < 1e-4) return true;
        return angle(forward(), to) <= this.cfg.shieldAngle() / 2;
    }

    // =====================================================================
    // Schaden
    // =====================================================================

    /**
     * Ein Spieler trifft Michael. {@code source}: Spieler bzw. Geschoss (fuer die Richtung).
     * Liefert, was passiert: abgeprallt (kein Zerfall), vom Schild geblockt, oder Schaden.
     */
    @Override
    public Hit onHit(Location source) {
        if (this.awaken > 0) return Hit.IMMUNE;
        boolean front = fromFront(source);
        if (front && this.shieldLeft == 0 && this.shieldCd == 0 && this.attack == null && isDecayed()) raiseShield();
        if (front && this.shieldLeft > 0) {
            Location at = this.body.getLocation().add(forward().multiply(0.8)).add(0, 1.6, 0);
            this.world.playSound(at, "minecraft:item.shield.block", SoundCategory.HOSTILE, 1.5f, 0.8f);
            this.world.spawnParticle(Particle.DUST, at, 12, 0.4, 0.5, 0.4, 0, HOLY_SMALL);
            return Hit.BLOCKED;
        }
        if (!isDecayed()) {
            this.world.playSound(this.body.getLocation().add(0, 1.5, 0), "forgotten_ruins:statue.immune", SoundCategory.HOSTILE, 1.0f,
                    0.5f + ThreadLocalRandom.current().nextFloat() * 0.15f);
            return Hit.IMMUNE;
        }
        this.world.playSound(this.body.getLocation().add(0, 1.5, 0), "minecraft:block.stone.break", SoundCategory.HOSTILE, 1.0f, 0.7f);
        return Hit.DAMAGE;
    }

    /** Wurftrank des Zerfalls in der Naehe gelandet? Dann wird er verwundbar. */
    @Override
    public boolean splash(Location hit, int ticks) {
        if (hit.getWorld() != this.world) return false;
        if (!this.body.getBoundingBox().expand(4.0, 2.0, 4.0).contains(hit.toVector())) return false;
        this.decayUntil = Math.max(this.decayUntil, this.world.getGameTime() + ticks);
        Location at = this.body.getLocation().add(0, 1.6, 0);
        this.world.spawnParticle(Particle.BLOCK, at, 50, 0.6, 1.2, 0.6, 0, Material.GRAVEL.createBlockData());
        this.world.playSound(at, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 1.5f, 0.6f);
        return true;
    }

    @Override
    public boolean isDecayed() {
        return this.world.getGameTime() < this.decayUntil;
    }

    private void decayEffects() {
        if (!isDecayed() || this.age % 5 != 0) return;
        Location at = this.body.getLocation().add(0, 2.0, 0);
        this.world.spawnParticle(Particle.FALLING_DUST, at, 4, 0.5, 1.0, 0.5, 0, Material.GRAVEL.createBlockData());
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
        if (d <= this.cfg.swordReach() - 1.0) this.body.getPathfinder().stopPathfinding();
        else if (this.age % 8 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(this.target, 1.0);
    }

    /** Darf die Halle nicht verlassen (sollte durch das Gitter nicht vorkommen); sonst zurueck vor den Sockel. */
    private void keepInHall() {
        if (this.age % 10 != 0 || this.arena.inHall(this.body.getLocation())) return;
        Location home = this.arena.home();
        this.body.teleport(home);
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

    /** Figur zum Koerper: Ort, Blickrichtung, Laufhaltung. */
    private void follow() {
        Location now = this.body.getLocation();
        double dx = now.getX() - this.lastPos.getX(), dz = now.getZ() - this.lastPos.getZ();
        boolean moving = dx * dx + dz * dz > 0.02 * 0.02;
        if (this.attack == null && this.shieldLeft == 0 && this.awaken == 0) {
            if (moving) {
                if (++this.stepTicks >= 7) {
                    this.stepTicks = 0;
                    this.stepToggle = !this.stepToggle;
                    this.figure.pose(this.stepToggle ? MichaelFigure.POSE_STEP_A : MichaelFigure.POSE_STEP_B, 7, this.itemFlip);
                    if (this.stepToggle) this.world.playSound(now, "minecraft:block.stone.step", SoundCategory.HOSTILE, 1.0f, 0.5f);
                }
            } else if (this.figure.pose() == MichaelFigure.POSE_STEP_A || this.figure.pose() == MichaelFigure.POSE_STEP_B) {
                this.figure.pose(MichaelFigure.POSE_IDLE, 8, this.itemFlip);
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

    // =====================================================================
    // TP13 (0.72): Lichtrisse je HP-Stufe, Fluegel bricht ab
    // =====================================================================

    private static final double[] WOUND_DEFAULTS = {0.75, 0.50, 0.25, 0.10};
    private static final Particle.DustOptions WOUND_LIGHT = new Particle.DustOptions(Color.fromRGB(255, 214, 104), 1.1f);
    /** So lange faellt der Fluegel zu Boden (Ticks). */
    private static final int WING_FALL = 12;
    /** Beim Tod: so lange nach dem Tod liegt der Fluegel noch, dann zerfaellt er (etwa wie Michael selbst). */
    private static final int WING_CRUMBLE_DELAY = 120;

    /** Riss-Stufe fuer diesen HP-Anteil (0 = heil). Schwellen in balance.yml {@code michael.wounds.stage-1..4}. */
    public static int woundStageFor(double ratio) {
        int stage = 0;
        for (int i = 0; i < 4; i++)
            if (ratio <= de.patrick.forgottenruins.BalanceFile.d("michael.wounds.stage-" + (i + 1), WOUND_DEFAULTS[i])) stage = i + 1;
        return stage;
    }

    private static int wingStage() {
        return (int) de.patrick.forgottenruins.BalanceFile.d("michael.wounds.wing-stage", 2);
    }

    private void updateWounds() {
        if (this.wingFall >= 0) tickWing();
        if (!de.patrick.forgottenruins.BalanceFile.b("michael.wounds.enabled", true)) return;
        int stage = woundStageFor(this.body.getHealth() / this.cfg.health());
        if (stage > this.woundStage) {                                   // Risse heilen nicht (Heilung gibt es nicht)
            int ws = wingStage();
            boolean breakWing = ws > 0 && stage >= ws && this.woundStage < ws;
            if (breakWing) breakWing();                                  // vor dem Fassungswechsel: Lage des ganzen Fluegels
            this.woundStage = stage;
            this.figure.finish(StatueModels.Finish.wound(stage));
            woundBurst(stage);
        }
        woundLight();
    }

    /** Neue Risse springen auf: Stein bricht, Licht dringt heraus. */
    private void woundBurst(int stage) {
        Location at = this.body.getLocation().add(0, 2.0, 0);
        this.world.playSound(at, "minecraft:block.deepslate.break", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.playSound(at, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.6f, 0.7f);
        this.world.playSound(at, "minecraft:entity.iron_golem.hurt", SoundCategory.HOSTILE, 1.6f, 0.5f);
        if (stage >= 4) this.world.playSound(at, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, at, 40 + stage * 10, 0.7, 1.3, 0.7, 0, Material.CALCITE.createBlockData());
        this.world.spawnParticle(Particle.DUST, at, 30 + stage * 12, 0.7, 1.3, 0.7, 0, WOUND_LIGHT);
        this.world.spawnParticle(Particle.END_ROD, at, 8 + stage * 6, 0.6, 1.2, 0.6, 0.06);
    }

    /** Licht und Staub aus den Rissen, mehr je Stufe (gleichmaessig, kein Pulsieren). */
    private void woundLight() {
        if (this.woundStage == 0 || this.age % 4 != 0) return;
        Location at = this.body.getLocation().add(0, 1.9, 0);
        int s = this.woundStage;
        this.world.spawnParticle(Particle.DUST, at, s * 2, 0.6, 1.0, 0.6, 0, WOUND_LIGHT);
        if (this.age % 8 == 0) this.world.spawnParticle(Particle.END_ROD, at, s, 0.5, 0.9, 0.5, 0.01);
        if (this.age % 12 == 0) this.world.spawnParticle(Particle.BLOCK, at, s * 2, 0.5, 1.0, 0.5, 0,
                Material.CALCITE.createBlockData());
    }

    /** Der linke Fluegel bricht ab: eigenes Display an seiner Stelle, faellt neben Michael und bleibt liegen. */
    private void breakWing() {
        if (this.fallenWing != null) return;
        int idx = this.figure.partIndex("left_wing");
        Location base = this.figure.at();
        StatueModels.Part part = idx < 0 ? null : this.figure.part(idx);
        if (idx < 0 || base == null || part == null || part.brokenOffModel() == null) return;
        Transformation t = MichaelFigure.decompose(this.figure.currentMatrix(idx));
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, part.brokenOffModel());
        this.fallenWing = this.world.spawn(base, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(3.0f);
            e.setTransformation(t);
        });
        this.wingFall = 0;
        Location at = base.clone().add(t.getTranslation().x, t.getTranslation().y, t.getTranslation().z);
        this.world.playSound(at, "minecraft:block.stone.break", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(at, "minecraft:entity.iron_golem.damage", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(at, "minecraft:entity.iron_golem.hurt", SoundCategory.HOSTILE, 1.8f, 0.4f);
        this.world.spawnParticle(Particle.BLOCK, at, 80, 0.4, 0.6, 0.4, 0, Material.CALCITE.createBlockData());
        this.world.spawnParticle(Particle.END_ROD, at, 30, 0.3, 0.4, 0.3, 0.08);
        this.world.spawnParticle(Particle.DUST, at, 40, 0.3, 0.4, 0.3, 0, WOUND_LIGHT);
    }

    /** Fall des Fluegels: einen Tick nach dem Erscheinen kippt er flach und faellt neben Michael zu Boden. */
    private void tickWing() {
        if (this.fallenWing == null || !this.fallenWing.isValid()) { this.wingFall = -1; return; }
        this.wingFall++;
        if (this.wingFall == 2) {
            Transformation t = this.fallenWing.getTransformation();
            Vector3f pos = new Vector3f(t.getTranslation());
            Vector3f out = new Vector3f(pos.x, 0, pos.z);
            if (out.lengthSquared() < 1e-4f) out.set(1, 0, 0);
            out.normalize();
            // Lokale x-Achse des Fluegels (seine Dicke) nach oben drehen: dann liegt er flach
            Quaternionf q = new Quaternionf(t.getLeftRotation());
            Vector3f thick = q.transform(new Vector3f(1, 0, 0)).normalize();
            Quaternionf flat = new Quaternionf().rotationTo(thick, new Vector3f(0, 1, 0)).mul(q);
            float s = t.getScale().x;
            Vector3f land = new Vector3f(pos.x + out.x * 0.9f, 0.12f * s, pos.z + out.z * 0.9f);
            this.fallenWing.setInterpolationDelay(0);
            this.fallenWing.setInterpolationDuration(WING_FALL);
            this.fallenWing.setTransformation(new Transformation(land, flat, t.getScale(), new Quaternionf()));
        } else if (this.wingFall == 2 + WING_FALL) {
            Location base = this.fallenWing.getLocation();
            Vector3f p = this.fallenWing.getTransformation().getTranslation();
            Location at = base.clone().add(p.x, 0.2, p.z);
            this.world.playSound(at, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 1.4f, 0.5f);
            this.world.playSound(at, "minecraft:block.deepslate.break", SoundCategory.HOSTILE, 2.0f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, at, 70, 0.9, 0.15, 0.9, 0, Material.CALCITE.createBlockData());
            this.world.spawnParticle(Particle.CLOUD, at, 12, 0.8, 0.1, 0.8, 0.02);
        } else if (this.wingFall > 2 + WING_FALL && this.age % 10 == 0) {   // Bruchstelle leuchtet nach
            Location base = this.fallenWing.getLocation();
            Vector3f p = this.fallenWing.getTransformation().getTranslation();
            this.world.spawnParticle(Particle.DUST, base.clone().add(p.x, 0.3, p.z), 2, 0.6, 0.1, 0.6, 0, WOUND_LIGHT);
        }
    }

    /** Michael ist tot: der Fluegel liegt noch kurz und zerfaellt dann zu Staub (wie er). */
    private void crumbleWing(int delay) {
        ItemDisplay wing = this.fallenWing;
        org.bukkit.plugin.Plugin plugin = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(MichaelBoss.class);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!wing.isValid()) return;
            Transformation t = wing.getTransformation();
            Vector3f pos = new Vector3f(t.getTranslation()).add(0, -0.15f, 0);
            float s = t.getScale().x * 0.1f;
            wing.setInterpolationDelay(0);
            wing.setInterpolationDuration(40);
            wing.setTransformation(new Transformation(pos, t.getLeftRotation(), new Vector3f(s, s, s), new Quaternionf()));
            Location at = wing.getLocation().add(t.getTranslation().x, 0.3, t.getTranslation().z);
            wing.getWorld().spawnParticle(Particle.BLOCK, at, 90, 0.8, 0.2, 0.8, 0, Material.CALCITE.createBlockData());
            wing.getWorld().spawnParticle(Particle.WHITE_ASH, at, 60, 0.8, 0.3, 0.8, 0.01);
            wing.getWorld().playSound(at, "minecraft:block.sand.break", SoundCategory.HOSTILE, 1.6f, 0.6f);
            Bukkit.getScheduler().runTaskLater(plugin, wing::remove, 42);
        }, delay);
    }

    /** TP13-Test: HP knapp unter die Schwelle der Stufe setzen (0 = volle HP). Eine niedrigere Stufe setzt Risse
     *  und Fluegel zurueck (im echten Kampf heilt Michael nie). */
    public void testWound(int stage) {
        if (stage < this.woundStage) {
            this.woundStage = stage;
            this.figure.finish(StatueModels.Finish.wound(stage));
            int ws = wingStage();
            if (this.fallenWing != null && (ws <= 0 || stage < ws)) {
                this.fallenWing.remove();
                this.fallenWing = null;
                this.wingFall = -1;
            }
        }
        double ratio = stage <= 0 ? 1.0 : Math.max(0.01,
                de.patrick.forgottenruins.BalanceFile.d("michael.wounds.stage-" + stage, WOUND_DEFAULTS[stage - 1]) - 0.01);
        this.body.setHealth(Math.max(1, Math.min(this.cfg.health(), this.cfg.health() * ratio)));
    }

    // ---- Bossleiste: alle Spieler in der Halle (auch Zuschauer)

    private void updateBar() {
        if (this.age % 5 != 0) return;
        double max = this.cfg.health();
        this.bar.progress((float) Math.max(0, Math.min(1, this.body.getHealth() / max)));
        this.bar.color(isDecayed() ? BossBar.Color.WHITE : BossBar.Color.YELLOW);
        this.bar.name(Component.text("Michael" + PlayerScaling.barSuffix(this.body, "michael"), TEXT));   // 0.99.2: Mehrspieler sichtbar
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

    /** Sieg: zerfaellt zu Staub. Die Figur entfernt der Ort. */
    @Override
    public void die() {
        Location at = this.body.getLocation().add(0, 1.8, 0);
        this.world.playSound(at, "minecraft:entity.iron_golem.death", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(at, "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, at, 160, 0.8, 1.6, 0.8, 0, Material.CALCITE.createBlockData());
        this.world.spawnParticle(Particle.END_ROD, at, 60, 0.8, 1.6, 0.8, 0.05);
        remove();
    }

    /** Still entfernen (Scheitern, Abschalten). Beim Tod (Koerper tot) zerfaellt der abgebrochene Fluegel mit ihm. */
    @Override
    public void remove() {
        boolean died = this.body.isDead() || this.body.getHealth() <= 0;
        if (this.fallenWing != null) {
            if (died) crumbleWing(WING_CRUMBLE_DELAY);
            else this.fallenWing.remove();
            this.fallenWing = null;
        }
        for (UUID id : this.barViewers) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(this.bar);
        }
        this.barViewers.clear();
        if (this.body.isValid()) this.body.remove();
    }

    /** Fuer Tests: diesen Angriff sofort beginnen. */
    @Override
    public boolean force(String name) {
        if (this.awaken > 0) this.awaken = 1;
        this.attack = null;
        this.shieldLeft = 0;
        if (SHIELD.equals(name)) {
            this.shieldCd = 0;
            raiseShield();
            return true;
        }
        if (!SWORD.equals(name) && !WAVE.equals(name)) return false;
        start(name);
        return true;
    }

    /** Fuer Tests: verwundbar machen, als haette ein Trank getroffen. */
    @Override
    public void decay(int ticks) {
        this.decayUntil = this.world.getGameTime() + ticks;
    }
}
