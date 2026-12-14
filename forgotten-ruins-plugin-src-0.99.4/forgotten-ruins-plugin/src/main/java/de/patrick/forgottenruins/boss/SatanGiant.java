package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * SH15-SH18 (0.52/0.53): Satan nach dem Sprung in der Arena.
 * <p>
 * <b>Paket 1F (0.53):</b> die acht abgenommenen Angriffe mit den Haltungen aus {@link SatanTest}:
 * <ol>
 *   <li><b>oben</b> – Keulenschlag von oben: Beben, gerader Magma-Riss nach vorn.</li>
 *   <li><b>seite</b> – Seitenschlag von links nach rechts im Halbkreis, danach Magma-Spur im Halbkreis.</li>
 *   <li><b>drop</b> – Flügel aus, hoch hinauf, über dem Spieler fallen lassen, Hocke; Magma-Stern mit Krater, die
 *       ganze Arena bebt; beim Aufstehen zieht er die Flügel ein.</li>
 *   <li><b>feuerstrahl</b> – Ausfallschritt, Feuerstrahl aus der offenen Hand, dreht sich mit dem Spieler.</li>
 *   <li><b>beschwoerung</b> – Augen und Pentagramm glühen rot, die Arena bebt, Lavasäulen, 2 zufällige Teufel.</li>
 *   <li><b>saugen</b> – vorgebeugt, Maul auf: saugt Spieler vor ihm an und beißt zu, wer ankommt.</li>
 *   <li><b>stampfer</b> – Bein heben, aufstampfen: kleiner Flächenschaden.</li>
 *   <li><b>heilen</b> – läuft in die Lavagrube, Arme zum Himmel, Glutrisse am Körper, heilt sich, läuft wieder raus.</li>
 * </ol>
 * SH18: 10 % Lebensraub auf jeden Schaden, den Satan in der Arena macht ({@code bosses.satan.attacks.lifesteal}).
 * <p>
 * <b>Paket A (0.78): drei Phasen</b> ({@code bosses.satan.phases}). Wechsel bei 2/3 und 1/3 des Lebens: der Treffer
 * endet genau an der Grenze, ihm bricht ein Horn (Ende Phase 1) bzw. der linke Arm (Ende Phase 2) ab, er geht
 * unverwundbar in die Lava und heilt sich um 1/6 seines Lebens; danach beginnt die naechste Phase. Phase 1 nur
 * Schlagangriffe (oben, Seite, Stampfer), Phase 2 dazu Feuerstrahl und Ransaugen, Phase 3 ohne Feuerstrahl (der Arm
 * fehlt), dafuer Drop und Beschwoerung. Die Lava-Heilung gibt es nur noch beim Phasenwechsel.
 * <p>
 * Koerper: unsichtbarer, vergroesserter Zombie ohne eigene KI (Trefferbox, Leben, Wegfindung); die Figur aus dem
 * Thron-Teil ({@link SatanThrone}) folgt ihm. Beim Drop und auf dem Weg in die Lava fuehrt der Kampf ihn selbst
 * (ohne Schwerkraft). Immun gegen Feuer, Lava und Fallschaden (siehe {@code BossManager}).
 */
final class SatanGiant implements ArenaBoss {

    /** 0.79: Animation beim Phasenwechsel (kein waehlbarer Angriff). */
    static final String WECHSEL = "wechsel";
    static final String OBEN = "oben", SEITE = "seite", DROP = "drop", FIRE = "feuerstrahl", SUMMON = "beschwoerung",
            SUCK = "saugen", STOMP = "stampfer", HEAL = "heilen";
    private static final List<String> ATTACKS = List.of(OBEN, SEITE, DROP, FIRE, SUMMON, SUCK, STOMP, HEAL);
    private static final String CFG = "bosses.satan.attacks.";

    /**
     * Punkte am Modell bei Groesse 1 und Blick nach vorn: (links, hoch, vorn) in Bloecken ab den Fuessen. Aus den
     * Haltungen in {@code tools/gen_pack.py} gemessen.
     */
    private static final double[] CLUB_DOWN = {-0.6, 0.0, 4.8}, FIRE_HAND = {1.36, 5.0, 3.13}, MOUTH = {0.0, 4.55, 3.12},
            STOMP_FOOT = {-0.9, 0.0, 1.6}, PENTAGRAM = {0.0, 4.9, 0.85}, EYES = {0.0, 6.6, 1.75}, RAISED_HAND = {1.39, 8.04, 0.43};

    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(230, 20, 10), 1.3f);
    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(255, 110, 20), 1.6f);
    /** Fassungen der Figur: Pentagramm und Augen glühen (Beschwörung), Glutrisse am Körper (Lava-Heilung). */
    private static final StatueModels.Finish GLOW_SUMMON = StatueModels.Finish.HEAVEN, GLOW_HEAL = StatueModels.Finish.HELL;

    private final BossFight fight;
    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final Zombie body;
    private final World world;
    private final Location home;
    private final double modelScale;
    private final int floor;
    private final SatanCracks cracks;

    private int age;
    private float yaw;
    private Player target;
    private String attack, lastAttack = OBEN;
    private int attackTicks;
    private int pause;
    private final Map<Kind, Integer> cooldowns = new EnumMap<>(Kind.class);
    private Location lastPos;
    private double stepDist;
    private int stillTicks;
    private boolean stepToggle;

    // Ablauf einzelner Angriffe
    /** Gesteuerte Bewegung (Drop, Lava): Schwerkraft aus, der Kampf setzt den Koerper jeden Tick. */
    private boolean scripted;
    /** Laeuft er gerade gesteuert (Lava-Heilung)? Dann Schritte wie beim normalen Laufen. */
    private boolean scriptedWalk;
    private Location from, aim;
    private int phaseStart;
    private int subPhase;
    private final List<Location> pillars = new ArrayList<>();
    private final Set<UUID> hitOnce = new HashSet<>();
    private double healPerTick;
    /** TP8 (0.68): laufender Todesablauf, sonst null. */
    private SatanDeath death;
    /** Paket A (0.78): Phase 1-3, Wechsel laeuft (in die Lava, heilen, wieder heraus; unverwundbar). */
    private int phase;
    private boolean transforming;
    /** 0.79: erster Angriff nach dem Wechsel = der neue der Phase (Feuerstrahl bzw. Drop). */
    private Kind signature;
    private final SatanWounds wounds;

    private enum Kind { OBEN, SEITE, DROP, FIRE, SUMMON, SUCK, STOMP, HEAL }

    SatanGiant(BossFight fight, MichaelFigure figure, boolean itemFlip, Location at, float yaw, double maxHealth, double health,
               NamespacedKey key) {
        this.fight = fight;
        this.figure = figure;
        this.itemFlip = itemFlip;
        this.world = at.getWorld();
        this.home = at.clone();
        this.yaw = yaw;
        this.modelScale = BalanceFile.d("bosses.satan.model-scale", 1.0);
        Location c = fight.center();
        this.floor = c != null ? c.getBlockY() : at.getBlockY();
        double hitbox = BalanceFile.d("bosses.satan.scale", 1.35) * BalanceFile.d("hitboxes.satan.body-factor", 2.7);
        Location spawn = at.clone();
        spawn.setYaw(yaw);
        this.body = this.world.spawn(spawn, Zombie.class, z -> {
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
            z.customName(Component.text("Satan"));
            z.setCustomNameVisible(false);
            z.getPersistentDataContainer().set(key, PersistentDataType.STRING, "hell");
            set(z, Attribute.SCALE, Math.max(0.5, Math.min(16, hitbox)));
            set(z, Attribute.MAX_HEALTH, maxHealth);
            z.setHealth(Math.max(1, Math.min(maxHealth, health)));
            set(z, Attribute.MOVEMENT_SPEED, BalanceFile.d("bosses.satan.arena.speed", 0.32));
            set(z, Attribute.FOLLOW_RANGE, 96);
            set(z, Attribute.ARMOR, 0);
            set(z, Attribute.KNOCKBACK_RESISTANCE, 1.0);
            set(z, Attribute.SPAWN_REINFORCEMENTS, 0);
            set(z, Attribute.STEP_HEIGHT, 1.6);
        });
        Bukkit.getMobGoals().removeAllGoals(this.body);
        this.lastPos = this.body.getLocation();
        this.pause = 30;
        this.cracks = new SatanCracks(this.world, this.floor, fight::contains, this::crackHit);
        this.phase = Math.max(1, Math.min(3, fight.phase()));
        this.wounds = new SatanWounds(figure, this.world, this.floor);
        this.wounds.hideFor(this.phase);                                    // erscheint er neu in Phase 2/3: Horn/Arm fehlen
        firstCooldowns();
        applySpeed();
        this.figure.pose(SatanFigure.pose("bereit"), 14, itemFlip);
        glow(StatueModels.Finish.NORMAL);
        this.figure.eyes(true);
    }

    private static void set(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /**
     * Beben bei der Landung (0.52.2: im Moment des Aufsetzens, aus {@link SatanThrone}): die ganze Arena ruckelt
     * (jeder Spieler am Boden wird kurz angehoben, Kamera wackelt), dazu Schaden und Rueckstoss in der Naehe.
     */
    static void landingQuake(Location at, List<Player> players, org.bukkit.entity.Entity source) {
        World world = at.getWorld();
        double radius = BalanceFile.d("bosses.satan.arena.landing-radius", 8);
        double damage = BalanceFile.d("bosses.satan.arena.landing-damage", 4);
        world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 4.0f, 0.4f);
        world.playSound(at, "minecraft:item.mace.smash_ground_heavy", SoundCategory.HOSTILE, 4.0f, 0.5f);
        world.playSound(at, "minecraft:entity.warden.sonic_boom", SoundCategory.HOSTILE, 1.5f, 0.4f);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, at.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.3, 0), 10, 3.0, 0.3, 3.0, 0);
        world.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), 220, 5.0, 0.3, 5.0, 0, Material.NETHERRACK.createBlockData());
        world.spawnParticle(Particle.LAVA, at.clone().add(0, 0.3, 0), 30, 4.0, 0.2, 4.0, 0);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at.clone().add(0, 0.3, 0), 50, 4.0, 0.4, 4.0, 0.03);
        double jolt = BalanceFile.d("bosses.satan.arena.landing-jolt", 0.35);
        for (Player p : players) {
            if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, jolt, 0)));        // ganze Arena bebt
            p.playSound(p.getLocation(), "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.0f, 0.4f);
            Vector to = p.getLocation().toVector().subtract(at.toVector());
            double dy = to.getY();
            to.setY(0);
            if (to.length() > radius || Math.abs(dy) > 3) continue;
            if (damage > 0) {
                if (source != null) p.damage(damage, source);
                else p.damage(damage);
            }
            Vector push = to.lengthSquared() < 0.01 ? new Vector(0, 0, 1) : to.normalize();
            p.setVelocity(push.multiply(0.8).setY(0.55));
        }
    }

    // =====================================================================
    // ArenaBoss
    // =====================================================================

    @Override
    public LivingEntity body() {
        return this.body;
    }

    @Override
    public void setPhase(int phase, int pauseTicks, double speed) {
        // keine Phasen
    }

    @Override
    public void tick(List<Player> participants) {
        this.cracks.tick();
        if (this.death == null) this.wounds.tick();
        if (!this.body.isValid()) return;
        if (this.death != null) {                                           // TP8: der Tod laeuft, sonst nichts
            this.death.tick(participants);
            if (this.death.done()) {
                SatanDeath d = this.death;
                this.fight.satanDied(d.spot(), d.takeClub());
            }
            return;
        }
        this.age++;
        if (!this.scripted) keepInArena();
        this.target = nearest(participants);
        if (this.pause > 0) this.pause--;
        for (Map.Entry<Kind, Integer> e : this.cooldowns.entrySet()) if (e.getValue() > 0) e.setValue(e.getValue() - 1);

        if (this.attack != null) {
            this.attackTicks++;
            if (!this.scripted) this.body.getPathfinder().stopPathfinding();
            tickAttack(participants);
        } else if (this.target != null) {
            double d = horizontal(this.target.getLocation(), this.body.getLocation());
            if (this.pause > 0 || !choose(participants, d)) walk(d);
        } else {
            this.body.getPathfinder().stopPathfinding();
        }
        if (this.attack == null && this.target != null) faceTowards(this.target.getLocation(), 12f);
        follow();
    }

    @Override
    public void slam(double radiusFactor) {
        // keine Rueckkehr nach Wellen
    }

    @Override
    public void vanish() {
        remove();
    }

    @Override
    public void remove() {
        if (this.death != null) this.death.remove();
        this.wounds.remove();
        this.cracks.restoreAll();
        if (this.body.isValid()) this.body.remove();
        this.figure.remove();
    }

    @Override
    public boolean attacking() {
        return this.attack != null;
    }

    @Override
    public String currentAttack() {
        return this.attack != null ? this.attack : this.lastAttack;
    }

    @Override
    public List<String> attackNames() {
        return ATTACKS;
    }

    @Override
    public boolean forceAttack(String name) {
        if (this.death != null || this.transforming) return false;
        if (name.equals(FIRE) && this.wounds.armGone()) return false;       // ohne Arm kein Feuerstrahl
        if (!ATTACKS.contains(name) || this.target == null && this.fight.participants().isEmpty()) return false;
        if (this.target == null) this.target = this.fight.participants().getFirst();
        abort();
        start(name);
        return true;
    }

    // =====================================================================
    // TP8 (0.68): Tod
    // =====================================================================

    boolean dying() {
        return this.death != null;
    }

    /** Paket B (0.80): aktuelle Kampfphase (1–3). */
    int giantPhase() {
        return this.phase;
    }

    /** Paket B (0.80): laeuft gerade der Phasenwechsel (Verletzung, Lava-Heilung)? */
    boolean transitioning() {
        return WECHSEL.equals(this.attack) || HEAL.equals(this.attack);
    }

    /** Letzter Treffer: Angriff abbrechen, unverwundbar, Todesablauf beginnt. */
    boolean startDeath(List<Player> players) {
        if (this.death != null || !this.body.isValid()) return false;
        abort();
        stopScript();
        this.scripted = true;
        this.body.setGravity(false);
        this.body.setInvulnerable(true);
        this.body.getPathfinder().stopPathfinding();
        this.body.setHealth(Math.max(1, Math.min(this.body.getHealth(), 1)));
        ArenaWreck wreck = this.fight.wreck();
        if (wreck == null) return false;
        this.death = new SatanDeath(this, wreck);
        this.death.begin(players);
        return true;
    }

    // Zugriffe fuer den Todesablauf
    MichaelFigure figure() {
        return this.figure;
    }

    int floor() {
        return this.floor;
    }

    double scale() {
        return this.modelScale;
    }

    float yaw() {
        return this.yaw;
    }

    Vector fwd() {
        return forward();
    }

    Vector leftVec() {
        return left();
    }

    // =====================================================================
    // 0.68: Saeulen in der Arena
    // =====================================================================

    /** Saeulen im Umkreis treffen (alle Angriffe ausser Feuerstrahl und Beschwoerung). */
    private void smash(Location c, double radius, Vector push, double power) {
        ArenaWreck w = this.fight.wreck();
        if (w != null) w.hit(c, radius, push, power);
    }

    /** Entlang eines Risses: jeder Schritt bricht die Saeulen, an denen er vorbeikommt, sobald er dort ankommt. */
    private void smashLine(Location from, Vector dir, int length) {
        ArenaWreck w = this.fight.wreck();
        if (w == null) return;
        Vector d = dir.clone().setY(0).normalize();
        for (int step = 1; step <= length; step++) {
            w.hitLater(from.clone().add(d.clone().multiply(step)), 1.6, d.clone().multiply(0.35), 1.0, step);
        }
    }

    // =====================================================================
    // Paket A (0.78): Phasen
    // =====================================================================

    private static final String PH = "bosses.satan.phases.";
    private static final double[] SHARE = {2.0 / 3, 1.0 / 3};

    /** Grenze nach Phase {@code p} (1 oder 2) als Anteil des vollen Lebens. */
    static double threshold(int p) {
        List<Double> t = BalanceFile.root().getDoubleList(PH + "thresholds");
        int i = Math.max(0, Math.min(1, p - 1));
        return i < t.size() ? t.get(i) : SHARE[i];
    }

    /** Leben zu Beginn von Phase {@code p} als Anteil (Test: Endkampf direkt in Phase 2/3). */
    static double phaseStartShare(int p) {
        return p <= 1 ? 1.0 : threshold(p - 1);
    }

    int satanPhase() {
        return this.phase;
    }

    boolean transforming() {
        return this.transforming;
    }

    /** Darf er diesen Angriff in der laufenden Phase? Liste je Phase in {@code bosses.satan.phases.attacks}. */
    private boolean allowed(Kind k) {
        if (k == Kind.HEAL) return false;
        if (k == Kind.FIRE && this.wounds.armGone()) return false;
        List<String> list = BalanceFile.root().getStringList(PH + "attacks." + this.phase);
        if (list.isEmpty()) {
            list = switch (this.phase) {
                case 1 -> List.of(OBEN, SEITE, STOMP);
                case 2 -> List.of(OBEN, SEITE, STOMP, FIRE, SUCK);
                default -> List.of(OBEN, SEITE, STOMP, SUCK, DROP, SUMMON);
            };
        }
        return list.contains(key(k));
    }

    /** Neu freigeschaltete Angriffe nicht sofort: {@code first-seconds} ab Beginn der Phase. */
    private void firstCooldowns() {
        this.cooldowns.put(Kind.DROP, BalanceFile.ticks(CFG + "drop.first-seconds", 6));
        this.cooldowns.put(Kind.SUMMON, BalanceFile.ticks(CFG + "beschwoerung.first-seconds", 10));
        this.cooldowns.put(Kind.SUCK, BalanceFile.ticks(CFG + "saugen.first-seconds", 5));
        this.cooldowns.put(Kind.FIRE, BalanceFile.ticks(CFG + "feuerstrahl.first-seconds", 4));
    }

    /**
     * Treffer an Satan (vor dem Schaden). True = abfangen: waehrend des Wechsels ist er unverwundbar; reicht der Treffer
     * bis zur Grenze der Phase, bleibt er genau dort stehen und der Wechsel beginnt.
     */
    boolean onHit(double damage) {
        if (this.death != null) return false;
        if (this.transforming) {
            if (this.age % 10 == 0 || ThreadLocalRandom.current().nextFloat() < 0.3f) {
                sound(this.body.getLocation(), "minecraft:block.anvil.land", 0.8f, 1.6f);
            }
            this.world.spawnParticle(Particle.FLAME, this.body.getLocation().add(0, 3 * this.modelScale, 0), 6, 0.8, 1.5, 0.8, 0.02);
            return true;
        }
        if (this.phase >= 3) return false;
        double limit = maxHealth() * threshold(this.phase);
        if (this.body.getHealth() - damage > limit) return false;
        this.body.setHealth(Math.max(1, limit));
        beginTransition();
        return true;
    }

    /** Ende der Phase: Verletzung, Bruellen, dann in die Lava (Heilung um 1/6, unverwundbar). */
    private void beginTransition() {
        abort();
        stopScript();
        this.transforming = true;
        this.body.getPathfinder().stopPathfinding();
        Location at = this.body.getLocation();
        if (this.phase == 1) this.wounds.breakHorn();
        else this.wounds.breakArm();
        sound(at, "minecraft:entity.ravager.roar", 3.0f, 0.4f);
        sound(at, "minecraft:entity.wither.hurt", 2.5f, 0.4f);
        shakeArena(this.fight.participants(), 0.15, null, 0);
        de.patrick.forgottenruins.dimension.SpectatorManager.cheerNow();
        for (Player p : this.fight.participants()) {
            p.showTitle(net.kyori.adventure.title.Title.title(Component.empty(),
                    Component.text(this.phase == 1 ? "Satans Horn bricht ab!" : "Satan verliert seinen Arm!", NamedTextColor.RED),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(200),
                            java.time.Duration.ofMillis(1800), java.time.Duration.ofMillis(500))));
        }
        // 0.79: erst die kurze Animation (Horn: bruellen, Knie, Hand am Stumpf; Arm: Keule faellt, Hand auf die
        // Schulter, Keule aufheben), dann in die Lava
        this.attack = WECHSEL;
        this.attackTicks = 0;
        pose(this.phase == 1 ? "horn_bruellen" : "arm_halten", 6);
    }

    private static final int HORN_KNEEL = 18, HORN_UP = 74, ARM_PICK = 54, ARM_UP = 72, TRANS_END = 92;

    private void tickTransition(List<Player> players, int t) {
        Location at = this.body.getLocation();
        if (this.phase == 1) {
            if (t == 4) sound(at, "minecraft:entity.ender_dragon.growl", 3.0f, 0.5f);
            if (t == HORN_KNEEL) {
                pose("horn_knie", 16);
                sound(at, "minecraft:entity.ravager.stunned", 2.5f, 0.45f);
            }
            if (t == HORN_KNEEL + 16) {                                    // Knie schlaegt auf
                Location k = at.clone();
                k.setY(this.floor);
                quake(k, 0.6f);
                shakeArena(players, 0.1, k, 14);
            }
            if (t > HORN_KNEEL + 16 && t < HORN_UP && (t - HORN_KNEEL) % 14 == 0) {
                pose(((t - HORN_KNEEL) / 14) % 2 == 0 ? "horn_knie2" : "horn_knie", 12);
                sound(at, "minecraft:entity.ravager.ambient", 2.0f, 0.4f);
            }
            if (t == HORN_UP) pose("bereit", 18);
        } else {
            if (t == 6) {                                                  // die Keule schlaegt auf
                Location c = point(CLUB_DOWN);
                c.setY(this.floor);
                sound(c, "minecraft:block.anvil.land", 2.0f, 0.5f);
                sound(c, "minecraft:item.mace.smash_ground", 2.0f, 0.5f);
                this.world.spawnParticle(Particle.BLOCK, c.clone().add(0, 0.2, 0), 50, 1.0, 0.2, 1.0, 0, Material.NETHERRACK.createBlockData());
            }
            if (t > 6 && t < ARM_PICK && t % 12 == 0) {
                pose((t / 12) % 2 == 0 ? "arm_halten2" : "arm_halten", 10);
                if (t % 24 == 0) sound(at, "minecraft:entity.ravager.hurt", 2.0f, 0.4f);
            }
            if (t == ARM_PICK) pose("keule_heben", 14);
            if (t == ARM_PICK + 14) sound(at, "minecraft:block.chain.place", 2.0f, 0.5f);
            if (t == ARM_UP) pose("bereit", 16);
        }
        if (t >= TRANS_END) start(HEAL);
    }

    /** Aus der Lava zurueck: naechste Phase beginnt. */
    private void finishTransition() {
        this.transforming = false;
        this.phase = Math.min(3, this.phase + 1);
        firstCooldowns();
        applySpeed();
        this.signature = this.phase == 2 ? Kind.FIRE : Kind.DROP;           // zeigt gleich, was neu ist
        this.pause = 10;
        this.fight.satanPhase(this.phase);
        sound(this.body.getLocation(), "minecraft:entity.ravager.roar", 3.0f, 0.5f);
        for (Player p : this.fight.participants()) {
            p.showTitle(net.kyori.adventure.title.Title.title(Component.empty(),
                    Component.text("Phase " + this.phase, NamedTextColor.RED),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(200),
                            java.time.Duration.ofMillis(1600), java.time.Duration.ofMillis(500))));
            p.playSound(p.getLocation(), "minecraft:entity.ghast.warn", SoundCategory.HOSTILE, 0.8f, 0.5f);
        }
    }

    /**
     * Test ({@code /fr boss phase <n>}): eine Phase weiter = echter Wechsel (Verletzung und Lava-Heilung); sonst sofort
     * in Phase n mit deren Startleben (Horn/Arm fehlen dann ohne Fall; zurueck geht nicht).
     */
    void testPhase(int p) {
        p = Math.max(1, Math.min(3, p));
        if (this.transforming) return;
        if (p == this.phase + 1) {
            this.body.setHealth(Math.max(1, maxHealth() * threshold(this.phase)));
            beginTransition();
            return;
        }
        abort();
        stopScript();
        this.phase = Math.max(this.phase, p);
        this.wounds.hideFor(this.phase);
        this.body.setHealth(Math.max(1, Math.min(maxHealth(), maxHealth() * phaseStartShare(this.phase))));
        firstCooldowns();
        applySpeed();
        this.fight.satanPhase(this.phase);
    }

    // =====================================================================
    // Auswahl
    // =====================================================================

    private int cd(Kind k) {
        return this.cooldowns.getOrDefault(k, 0);
    }

    private static String key(Kind k) {
        return ATTACKS.get(k.ordinal());
    }

    private double w(Kind k, double def) {
        return cd(k) > 0 ? 0 : Math.max(0, BalanceFile.d(CFG + key(k) + ".weight", def));
    }

    /** Naechsten Angriff waehlen; false, wenn keiner passt (dann laeuft er weiter auf das Ziel zu). */
    private boolean choose(List<Player> players, double d) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return false;                 // 0.84 Labor: greift nur auf Befehl an
        // Paket A (0.78): keine Lava-Heilung mehr zwischendurch, nur beim Phasenwechsel (onHit)
        if (this.signature != null && cd(this.signature) == 0 && allowed(this.signature)
                && (this.signature != Kind.FIRE || d <= BalanceFile.d(CFG + "feuerstrahl.range", 13))) {
            Kind k = this.signature;
            this.signature = null;
            start(key(k));
            return true;
        }
        Location me = this.body.getLocation();
        int near = 0;
        for (Player p : players) if (horizontal(p.getLocation(), me) <= 6.5) near++;
        double melee = BalanceFile.d(CFG + "oben.reach", 6.0);
        Map<Kind, Double> pool = new EnumMap<>(Kind.class);
        if (d <= BalanceFile.d(CFG + "stampfer.reach", 3.5)) pool.put(Kind.STOMP, w(Kind.STOMP, 35));
        if (d <= melee) pool.put(Kind.OBEN, w(Kind.OBEN, 30));
        if (d <= BalanceFile.d(CFG + "seite.reach", 6.0)) pool.put(Kind.SEITE, w(Kind.SEITE, 30) * (near >= 2 ? 2 : 1));
        // 0.79: Feuerstrahl und Ransaugen auch aus der Naehe (sonst sieht man sie kaum, wenn man an ihm klebt)
        if (d >= BalanceFile.d(CFG + "feuerstrahl.min-distance", 2) && d <= BalanceFile.d(CFG + "feuerstrahl.range", 13)) {
            pool.put(Kind.FIRE, w(Kind.FIRE, 20));
        }
        if (d >= BalanceFile.d(CFG + "saugen.min-distance", 3.5) && d <= BalanceFile.d(CFG + "saugen.range", 18) * 0.9) {
            pool.put(Kind.SUCK, w(Kind.SUCK, 15));
        }
        if (d >= BalanceFile.d(CFG + "drop.min-distance", 7)) pool.put(Kind.DROP, w(Kind.DROP, 15));
        if (this.fight.manager().servants().count(SatanThrone.EXTRA_GROUP) < BalanceFile.i(CFG + "beschwoerung.max-alive", 4)) {
            pool.put(Kind.SUMMON, w(Kind.SUMMON, 10));
        }
        pool.keySet().removeIf(k -> !allowed(k));                           // Paket A: Angriffe je Phase
        double boost = BalanceFile.d(PH + "new-attack-boost", 2.0);         // 0.79: die neuen Angriffe der Phase oefter
        for (Map.Entry<Kind, Double> e : pool.entrySet()) {
            boolean fresh = this.phase == 2 && (e.getKey() == Kind.FIRE || e.getKey() == Kind.SUCK)
                    || this.phase == 3 && (e.getKey() == Kind.DROP || e.getKey() == Kind.SUMMON);
            if (fresh) e.setValue(e.getValue() * boost);
        }
        double sum = 0;
        for (double v : pool.values()) sum += v;
        if (sum <= 0) return false;
        // auf Abstand: nicht jeden Tick einen Fernangriff, sondern ab und zu (sonst laeuft er nie)
        if (d > melee && ThreadLocalRandom.current().nextFloat() > 0.06f) return false;
        double r = ThreadLocalRandom.current().nextDouble() * sum;
        for (Map.Entry<Kind, Double> e : pool.entrySet()) {
            r -= e.getValue();
            if (r <= 0 && e.getValue() > 0) {
                start(key(e.getKey()));
                return true;
            }
        }
        return false;
    }

    private void start(String name) {
        this.attack = name;
        this.lastAttack = name;
        this.attackTicks = 0;
        this.subPhase = 0;
        this.phaseStart = 0;
        this.hitOnce.clear();
        this.pillars.clear();
        this.body.getPathfinder().stopPathfinding();
        Location at = this.body.getLocation();
        switch (name) {
            case OBEN -> {
                pose("oben_vorn", 8);                                       // 0.79: vorn herum hoch, nicht durch den Koerper
                sound(at, "minecraft:entity.ravager.attack", 2.0f, 0.5f);
            }
            case SEITE -> {
                pose("seite_vorn", 8);                                      // 0.79: Arm erst vor den Koerper
                sound(at, "minecraft:entity.ravager.attack", 2.0f, 0.55f);
            }
            case DROP -> {
                pose("absprung", 10);
                sound(at, "minecraft:entity.ravager.roar", 2.0f, 0.6f);
            }
            case FIRE -> {
                pose("feuerstrahl", 10);
                sound(at, "minecraft:entity.blaze.ambient", 2.0f, 0.5f);
            }
            case SUMMON -> {
                pose("beschwoerung", 14);
                sound(at, "minecraft:entity.evoker.prepare_summon", 3.0f, 0.5f);
                sound(at, "minecraft:entity.wither.ambient", 2.0f, 0.5f);
            }
            case SUCK -> {
                pose("saugen", 12);
                sound(at, "minecraft:entity.warden.sonic_charge", 2.0f, 0.6f);
            }
            case STOMP -> {
                pose("stampfer_heben", 10);
                sound(at, "minecraft:entity.ravager.step", 2.0f, 0.5f);
            }
            case HEAL -> startHeal();
            default -> { }
        }
    }

    private void end(Kind k, String cooldownKey, double defSeconds) {
        double sp = speedFactor();                                          // 0.79: schnellere Phasen, kuerzere Pausen
        this.cooldowns.put(k, (int) Math.round(BalanceFile.ticks(CFG + cooldownKey + ".cooldown-seconds", defSeconds) / sp));
        this.pause = (int) Math.round(BalanceFile.ticks(CFG + "pause-seconds", 0.8) / sp);
        this.attack = null;
        this.attackTicks = 0;
        stopScript();
    }

    /** Laufenden Angriff sofort abbrechen (Testbefehl). */
    private void abort() {
        if (this.attack == null) return;
        this.attack = null;
        stopScript();
        glow(StatueModels.Finish.NORMAL);
    }

    private void stopScript() {
        if (!this.scripted) return;
        this.scripted = false;
        this.scriptedWalk = false;
        this.body.setGravity(true);
        this.body.setVelocity(new Vector());
    }

    private void tickAttack(List<Player> players) {
        int t = this.attackTicks;
        switch (this.attack) {
            case OBEN -> tickOben(players, t);
            case SEITE -> tickSeite(players, t);
            case DROP -> tickDrop(players, t);
            case FIRE -> tickFire(players, t);
            case SUMMON -> tickSummon(players, t);
            case SUCK -> tickSuck(players, t);
            case STOMP -> tickStomp(players, t);
            case HEAL -> tickHeal(players, t);
            case WECHSEL -> tickTransition(players, t);
            default -> this.attack = null;
        }
    }

    // =====================================================================
    // 1 Keulenschlag von oben
    // =====================================================================

    private void tickOben(List<Player> players, int t) {
        if (t < 16 && this.target != null) faceTowards(this.target.getLocation(), 6f);
        if (t == 8) pose("oben_ausholen", 10);
        if (t == 22) pose("oben_schlag", 4);
        if (t == 26) {
            Location c = point(CLUB_DOWN);
            c.setY(this.floor);
            double radius = BalanceFile.d(CFG + "oben.radius", 3.0);
            double damage = dmg(CFG + "oben.damage", 12);
            de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, radius + 0.4, 100, String.format(java.util.Locale.GERMANY, "%.1f", damage));   // 0.84 Labor
            quake(c, 1.2f);
            shakeArena(players, 0.18, c, 22);
            for (Player p : players) {
                Vector to = flat(p.getLocation(), c);
                double dy = p.getLocation().getY() - c.getY();
                if (to.length() > radius + 0.4 || dy < -2 || dy > 3) continue;
                hurt(p, damage);
                Vector push = to.lengthSquared() < 0.01 ? forward() : to.normalize();
                p.setVelocity(push.multiply(0.9).setY(0.5));
            }
            this.cracks.line(c, forward(), BalanceFile.i(CFG + "oben.crack-length", 14), 0);
            smash(c, radius + 0.6, forward().multiply(0.45), 1.0);
            smashLine(c, forward(), BalanceFile.i(CFG + "oben.crack-length", 14));
        }
        if (t == 48) pose("bereit", 12);
        if (t >= 60) end(Kind.OBEN, "oben", 3);
    }

    // =====================================================================
    // 2 Seitenschlag
    // =====================================================================

    private void tickSeite(List<Player> players, int t) {
        if (t < 16 && this.target != null) faceTowards(this.target.getLocation(), 6f);
        if (t == 8) pose("seite_ausholen", 10);
        if (t == 22) {
            pose("seite_mitte", 4);
            sound(this.body.getLocation(), "minecraft:entity.player.attack.sweep", 2.0f, 0.5f);
        }
        if (t == 26) pose("seite_schlag", 4);
        if (t >= 22 && t <= 30) {
            // Schwung von links ueber vorn nach rechts: getroffen wird, was gerade im Bogen liegt
            double from = Math.PI / 2 - Math.PI * (t - 22) / 8.0, to = Math.PI / 2 - Math.PI * (t - 21) / 8.0;
            double radius = BalanceFile.d(CFG + "seite.radius", 5.5);
            Location me = this.body.getLocation();
            Vector fwd = forward(), left = left();
            Location tip = me.clone().add(fwd.clone().multiply(Math.cos(to) * radius * 0.8)).add(left.clone().multiply(Math.sin(to) * radius * 0.8));
            this.world.spawnParticle(Particle.SWEEP_ATTACK, tip.clone().add(0, 1.0, 0), 2, 0.4, 0.3, 0.4, 0);
            Vector swing = left.clone().multiply(-0.55);                       // die Keule schleudert nach rechts
            for (double f : new double[] {0.55, 0.8, 1.05}) {
                Location blade = me.clone().add(fwd.clone().multiply(Math.cos(to) * radius * f)).add(left.clone().multiply(Math.sin(to) * radius * f));
                smash(blade, 1.4, swing, 0.8);
            }
            {   // 0.84 Labor: Schwungbereich (Halbkreis von „from“ bis „to“)
                double mid = (from + to) / 2;
                Vector d = fwd.clone().multiply(Math.cos(mid)).add(left.clone().multiply(Math.sin(mid)));
                de.patrick.forgottenruins.lab.LabZones.cone(this.body, me, d, radius + 0.6, Math.toDegrees(Math.abs(from - to) / 2 + 0.35), 100,
                        String.format(java.util.Locale.GERMANY, "%.1f", dmg(CFG + "seite.damage", 10)));
                de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, 1.5);
            }
            for (Player p : players) {
                if (this.hitOnce.contains(p.getUniqueId())) continue;
                Vector v = flat(p.getLocation(), me);
                double dy = p.getLocation().getY() - me.getY();
                double dist = v.length();
                if (dist > radius + 0.6 || dy < -1.5 || dy > 4.5) continue;
                double ang = Math.atan2(v.dot(left), v.dot(fwd));               // +90 links, 0 vorn, -90 rechts
                if (dist > 1.5 && (ang > from + 0.35 || ang < to - 0.35)) continue;
                this.hitOnce.add(p.getUniqueId());
                hurt(p, dmg(CFG + "seite.damage", 10));
                Vector push = left.clone().multiply(-1).add(v.lengthSquared() < 0.01 ? new Vector() : v.normalize()).normalize();
                p.setVelocity(push.multiply(1.1).setY(0.45));                  // mit dem Schwung nach rechts weg
                sound(p.getLocation(), "minecraft:entity.iron_golem.attack", 1.2f, 0.6f);
            }
        }
        if (t == 27) {
            sound(this.body.getLocation(), "minecraft:item.mace.smash_ground", 1.6f, 0.6f);
            Location c = this.body.getLocation();
            c.setY(this.floor);
            this.cracks.arc(c, BalanceFile.d(CFG + "seite.crack-radius", 4.5), forward(), left(), 0, 8);
            smash(c, BalanceFile.d(CFG + "seite.crack-radius", 4.5) + 0.8, null, 1.0);
        }
        if (t == 50) pose("bereit", 12);
        if (t >= 62) end(Kind.SEITE, "seite", 4);
    }

    // =====================================================================
    // 3 Drop
    // =====================================================================

    private static final int DROP_TAKEOFF = 18, DROP_RISE = 36, DROP_HOVER = 14, DROP_FALL = 10;

    private void tickDrop(List<Player> players, int t) {
        double height = BalanceFile.d(CFG + "drop.height", 16);
        if (t < DROP_TAKEOFF) {
            if (this.target != null) faceTowards(this.target.getLocation(), 8f);
            return;
        }
        if (t == DROP_TAKEOFF) {
            this.scripted = true;
            this.body.setGravity(false);
            this.from = this.body.getLocation();
            this.aim = dropSpot(this.target != null ? de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()) : this.from);
            pose("flug_auf", 6);
            sound(this.from, "minecraft:entity.ender_dragon.flap", 3.0f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, this.from.clone().add(0, 0.2, 0), 60, 1.5, 0.2, 1.5, 0,
                    Material.NETHERRACK.createBlockData());
            this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, this.from.clone().add(0, 0.3, 0), 20, 1.5, 0.2, 1.5, 0.05);
        }
        int rise = t - DROP_TAKEOFF;
        if (rise <= DROP_RISE) {
            // Ziel folgt dem Spieler, bis er oben ist
            if (this.target != null && rise < DROP_RISE - 4) this.aim = dropSpot(de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()));
            double x = (double) rise / DROP_RISE, s = x * x * (3 - 2 * x);
            Location l = this.from.clone().add(this.aim.clone().subtract(this.from).toVector().setY(0).multiply(s));
            l.setY(this.from.getY() + height * (1 - (1 - x) * (1 - x)));
            moveBody(l);
            if (this.target != null) faceTowards(this.target.getLocation(), 8f);
            if (rise > 0 && rise % 6 == 0) {
                pose(rise % 12 == 0 ? "flug_auf" : "flug_ab", 6);
                sound(l, "minecraft:entity.ender_dragon.flap", 2.5f, 0.55f);
            }
            if (rise > DROP_RISE - 12) warnCircle(this.aim, BalanceFile.d(CFG + "drop.radius", 6));
            return;
        }
        int hover = rise - DROP_RISE;
        if (hover <= DROP_HOVER) {
            Location l = this.aim.clone();
            l.setY(this.from.getY() + height);
            moveBody(l);
            warnCircle(this.aim, BalanceFile.d(CFG + "drop.radius", 6));
            if (hover == 0) pose("flug_auf", 6);
            if (hover == 6) {
                pose("fallen", 8);
                sound(l, "minecraft:entity.phantom.swoop", 3.0f, 0.5f);
            }
            return;
        }
        int fall = hover - DROP_HOVER;
        if (fall == 1) smash(this.aim, 2.5, new Vector(), 1.0);                // landet nicht in einer Saeule
        if (fall <= DROP_FALL) {
            double x = (double) fall / DROP_FALL;
            Location l = this.aim.clone();
            l.setY(this.aim.getY() + height * (1 - x * x) + (this.from.getY() - this.aim.getY()) * (1 - x * x));
            moveBody(l);
            if (fall == DROP_FALL) dropImpact(players);
            return;
        }
        int after = fall - DROP_FALL;
        if (after == 1) stopScript();
        if (after == 24) pose("bereit", 16);                                // steht auf, Fluegel wieder eingezogen
        if (after == 28) sound(this.body.getLocation(), "minecraft:entity.ender_dragon.flap", 1.5f, 0.7f);
        if (after >= 40) end(Kind.DROP, "drop", 18);
    }

    private void dropImpact(List<Player> players) {
        Location c = this.aim.clone();
        moveBody(c);
        pose("hocke", 3);
        double radius = BalanceFile.d(CFG + "drop.radius", 6);
        double damage = dmg(CFG + "drop.damage", 16);
        de.patrick.forgottenruins.lab.LabZones.annulus(this.body, c, radius / 2, radius, 60, String.format(java.util.Locale.GERMANY, "%.1f", damage * 0.6) + " (60 %)");   // 0.84.2 Labor
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, radius / 2, 100, String.format(java.util.Locale.GERMANY, "%.1f", damage) + " (100 %)");
        landingQuake(c, List.of(), null);                                   // Knall, Rauch, Funken (ohne Schaden)
        shakeArena(players, BalanceFile.d(CFG + "drop.jolt", 0.45), null, 0);
        for (Player p : players) {
            Vector to = flat(p.getLocation(), c);
            double dy = p.getLocation().getY() - c.getY();
            double dist = to.length();
            if (dist > radius || dy < -2 || dy > 4) continue;
            hurt(p, damage * (dist < radius / 2 ? 1.0 : 0.6));
            Vector push = to.lengthSquared() < 0.01 ? forward() : to.normalize();
            p.setVelocity(push.multiply(1.1).setY(0.6));
        }
        this.cracks.star(c, BalanceFile.i(CFG + "drop.rays", 8), BalanceFile.i(CFG + "drop.crack-length", 12),
                BalanceFile.d(CFG + "drop.crater-radius", 2.5));
        smash(c, radius + 1.0, null, 1.0);
        this.subPhase = 1;
    }

    /** Landestelle: Boden unter dem Spieler, in der Arena und nicht im Lavaloch. */
    private Location dropSpot(Location want) {
        double x = want.getX(), z = want.getZ();
        if (SatanCracks.nearPit(x, z)) {                                    // an den Rand des Lochs schieben
            double a = de.patrick.forgottenruins.dimension.ColosseumBuilder.PIT_A + 5,
                    b = de.patrick.forgottenruins.dimension.ColosseumBuilder.PIT_B + 5;
            double k = 1 / Math.sqrt((x / a) * (x / a) + (z / b) * (z / b) + 1e-6);
            x *= k;
            z *= k;
        }
        Location l = new Location(this.world, x, groundY(x, z), z);
        if (!this.fight.contains(l)) {
            Location me = this.body.getLocation();
            return new Location(this.world, me.getX(), groundY(me.getX(), me.getZ()), me.getZ());
        }
        return l;
    }

    // =====================================================================
    // 4 Feuerstrahl
    // =====================================================================

    private void tickFire(List<Player> players, int t) {
        int stream = BalanceFile.ticks(CFG + "feuerstrahl.seconds", 3);
        if (this.target != null) faceTowards(this.target.getLocation(), t < 10 ? 6f : (float) BalanceFile.d(CFG + "feuerstrahl.turn", 2.5));
        if (t < 10) {
            if (t % 2 == 0) {
                Location h = point(FIRE_HAND);
                this.world.spawnParticle(Particle.SMALL_FLAME, h, 4, 0.2, 0.2, 0.2, 0.02);
            }
            return;
        }
        if (t < 10 + stream) flames(players, t - 10);
        if (t == 10 + stream) pose("bereit", 12);
        if (t >= 24 + stream) end(Kind.FIRE, "feuerstrahl", 10);
    }

    private void flames(List<Player> players, int k) {
        Location hand = point(FIRE_HAND);
        Vector fwd = forward();
        double pitch = -0.2;
        if (this.target != null) {
            double h = horizontal(de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()), hand);
            double dy = this.target.getLocation().getY() + 1.0 - hand.getY();
            if (h > 0.5) pitch = Math.max(-0.8, Math.min(0.35, Math.atan2(dy, h)));
        }
        Vector dir = fwd.multiply(Math.cos(pitch)).setY(Math.sin(pitch)).normalize();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double half = Math.toRadians(BalanceFile.d(CFG + "feuerstrahl.angle", 26) / 2);
        double range = BalanceFile.d(CFG + "feuerstrahl.range", 13);
        for (int i = 0; i < 18; i++) {
            Vector v = jitter(dir, half * 0.9, r);
            this.world.spawnParticle(Particle.FLAME, hand, 0, v.getX(), v.getY(), v.getZ(), 0.5 + r.nextDouble() * 0.25);
        }
        for (int i = 0; i < 3; i++) {
            Vector v = jitter(dir, half * 0.6, r);
            this.world.spawnParticle(Particle.LARGE_SMOKE, hand, 0, v.getX(), v.getY() + 0.1, v.getZ(), 0.2);
        }
        if (k % 3 == 0) {
            double d = 1.5 + r.nextDouble() * (range - 1.5);
            this.world.spawnParticle(Particle.DUST, hand.clone().add(jitter(dir, half * 0.8, r).multiply(d)), 3, 0.3, 0.3, 0.3, 0, EMBER);
        }
        if (k % 8 == 0) {
            sound(hand, "minecraft:entity.blaze.shoot", 2.0f, 0.5f);
            sound(hand, "minecraft:item.firecharge.use", 1.6f, 0.6f);
        }
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, hand.clone().subtract(0, 0.9, 0), dir, range + 0.5, Math.toDegrees(half + 0.12));   // 0.84 Labor
        if (k % 5 != 0) return;
        for (Player p : players) {
            Vector to = p.getLocation().add(0, 0.9, 0).toVector().subtract(hand.toVector());
            double dist = to.length();
            if (dist > range + 0.5) continue;
            if (dist > 0.8 && to.angle(dir) > half + 0.12) continue;
            if (dist > 1.5 && this.world.rayTraceBlocks(hand, to.clone().normalize(), dist - 0.6,
                    org.bukkit.FluidCollisionMode.NEVER, true) != null) continue;  // 0.68: Saeulen geben Deckung
            hurt(p, dmg(CFG + "feuerstrahl.damage", 3));
            p.setFireTicks(Math.max(p.getFireTicks(), BalanceFile.ticks(CFG + "feuerstrahl.fire-seconds", 4)));
        }
    }

    private static Vector jitter(Vector dir, double maxAngle, ThreadLocalRandom r) {
        Vector up = Math.abs(dir.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector a = dir.clone().crossProduct(up).normalize();
        Vector b = dir.clone().crossProduct(a).normalize();
        double ang = Math.sqrt(r.nextDouble()) * maxAngle, rot = r.nextDouble() * Math.PI * 2;
        return dir.clone().multiply(Math.cos(ang))
                .add(a.multiply(Math.sin(ang) * Math.cos(rot))).add(b.multiply(Math.sin(ang) * Math.sin(rot) * 0.6)).normalize();
    }

    // =====================================================================
    // 5 Beschwoerung
    // =====================================================================

    private static final int SUMMON_GLOW = 10, SUMMON_WARN = 16, SUMMON_ERUPT = 36, SUMMON_DEVILS = 44, SUMMON_PILLAR = 34,
            SUMMON_END_GLOW = 76;

    private void tickSummon(List<Player> players, int t) {
        if (t == SUMMON_GLOW) {
            glow(GLOW_SUMMON);                                              // Pentagramm und Augen gluehen rot
            sound(this.body.getLocation(), "minecraft:entity.wither.spawn", 1.0f, 0.6f);
        }
        if (t >= SUMMON_GLOW && t < SUMMON_END_GLOW) {
            if (t % 2 == 0) pentagram();
            if (t % 10 == 0) shakeArena(players, 0.12, null, 0);           // die Arena bebt
        }
        if (t == SUMMON_WARN) planPillars(players);
        if (t > SUMMON_WARN && t < SUMMON_ERUPT) {
            for (Location l : this.pillars) {
                if (t % 3 == 0) this.world.spawnParticle(Particle.DUST, l.clone().add(0, 0.1, 0), 8, 0.6, 0.02, 0.6, 0, RED);
                if (t % 4 == 0) this.world.spawnParticle(Particle.LAVA, l.clone().add(0, 0.1, 0), 2, 0.4, 0.0, 0.4, 0);
                if (t % 10 == 0) sound(l, "minecraft:block.lava.ambient", 1.6f, 0.6f);
            }
        }
        if (t == SUMMON_ERUPT) {
            for (Location l : this.pillars) {
                sound(l, "minecraft:block.lava.extinguish", 2.0f, 0.5f);
                sound(l, "minecraft:entity.generic.explode", 1.2f, 0.6f);
            }
        }
        if (t >= SUMMON_ERUPT && t < SUMMON_ERUPT + SUMMON_PILLAR) {
            for (Location l : this.pillars) {
                double hgt = Math.min(7, (t - SUMMON_ERUPT + 1) * 0.9);
                for (double y = 0.2; y < hgt; y += 0.6) {
                    this.world.spawnParticle(Particle.FLAME, l.clone().add(0, y, 0), 2, 0.35, 0.15, 0.35, 0.01);
                    if (y < 4) this.world.spawnParticle(Particle.LAVA, l.clone().add(0, y, 0), 1, 0.3, 0.1, 0.3, 0);
                }
                this.world.spawnParticle(Particle.DRIPPING_LAVA, l.clone().add(0, hgt, 0), 6, 0.6, 0.2, 0.6, 0);
                this.world.spawnParticle(Particle.DUST, l.clone().add(0, hgt * 0.5, 0), 6, 0.4, hgt * 0.4, 0.4, 0, EMBER);
                de.patrick.forgottenruins.lab.LabZones.circle(this.body, l, 1.4);                         // 0.84 Labor: Lavasaeule
                if ((t - SUMMON_ERUPT) % 8 == 0) {
                    for (Player p : players) {
                        if (flat(p.getLocation(), l).length() > 1.4) continue;
                        double dy = p.getLocation().getY() - l.getY();
                        if (dy < -1 || dy > 7) continue;
                        hurt(p, dmg(CFG + "beschwoerung.pillar-damage", 6));
                        p.setFireTicks(Math.max(p.getFireTicks(), 80));
                        p.setVelocity(p.getVelocity().add(new Vector(0, 0.6, 0)));
                    }
                }
            }
        }
        if (t == SUMMON_DEVILS) summonDevils(players);
        if (t == SUMMON_END_GLOW) {
            glow(StatueModels.Finish.NORMAL);
            pose("bereit", 14);
        }
        if (t >= SUMMON_END_GLOW + 16) end(Kind.SUMMON, "beschwoerung", 30);
    }

    /** Lavasaeulen: eine bei jedem Spieler (knapp daneben), der Rest irgendwo in der Arena. */
    private void planPillars(List<Player> players) {
        int n = Math.max(BalanceFile.i(CFG + "beschwoerung.pillars", 5), BalanceFile.i(CFG + "beschwoerung.devils", 2));
        for (Player p : players) {
            if (this.pillars.size() >= n) break;
            Location l = this.fight.spotNear(p, 1.0, 3.0);
            if (l != null && !SatanCracks.nearPit(l.getX(), l.getZ())) this.pillars.add(l);
        }
        for (int i = 0; i < 30 && this.pillars.size() < n; i++) {
            Location l = this.fight.wanderSpot();
            if (l != null && !SatanCracks.nearPit(l.getX(), l.getZ())) this.pillars.add(l);
        }
    }

    /** 2 zufaellige Teufel steigen aus den Saeulen, die am weitesten von den Spielern weg sind. */
    private void summonDevils(List<Player> players) {
        int max = BalanceFile.i(CFG + "beschwoerung.max-alive", 4);
        int alive = this.fight.manager().servants().count(SatanThrone.EXTRA_GROUP);
        int n = Math.min(BalanceFile.i(CFG + "beschwoerung.devils", 2), Math.max(0, max - alive));
        List<Location> spots = new ArrayList<>(this.pillars);
        spots.sort((a, b) -> Double.compare(minDist(b, players), minDist(a, players)));
        var sm = this.fight.manager().servants();   // 0.82: Mischung mit alive-max
        List<Integer> figs = sm.mixFigures(BossFight.MIX_HELL, "bosses.satan.waves.figures", StatueKind.TEUFEL,
                Math.max(0, n), 0, sm.aliveByVariant(SatanThrone.EXTRA_GROUP));
        for (int i = 0; i < n && i < spots.size(); i++) {
            Location at = spots.get(i);
            Player tgt = players.isEmpty() ? null : players.get(i % players.size());
            int v = figs.get(i);
            this.fight.manager().servants().spawn(at, StatueKind.TEUFEL, v, tgt, SatanThrone.EXTRA_GROUP);
            this.world.spawnParticle(Particle.LAVA, at.clone().add(0, 0.5, 0), 20, 0.5, 0.5, 0.5, 0);
            this.world.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), 40, 0.6, 0.2, 0.6, 0, Material.NETHERRACK.createBlockData());
            sound(at, "minecraft:entity.zombie_villager.converted", 1.5f, 0.5f);
        }
    }

    private static double minDist(Location l, List<Player> players) {
        double m = Double.MAX_VALUE;
        for (Player p : players) m = Math.min(m, p.getLocation().distanceSquared(l));
        return m;
    }

    /** Rotes Pentagramm auf der Brust und gluehende Augen (Partikel zusaetzlich zur gluehenden Fassung). */
    private void pentagram() {
        Location c = point(PENTAGRAM);
        Vector left = left(), fwd = forward();
        double rad = 0.55 * this.modelScale;
        double rot = this.attackTicks * 0.05;
        for (int k = 0; k < 5; k++) {
            double a1 = rot + 2 * Math.PI * k / 5, a2 = rot + 2 * Math.PI * ((k + 2) % 5) / 5;
            for (double s = 0; s <= 1.0; s += 0.25) {
                double a = Math.sin(a1) * (1 - s) + Math.sin(a2) * s, b = -Math.cos(a1) * (1 - s) - Math.cos(a2) * s;
                Location p = c.clone().add(left.clone().multiply(a * rad)).add(0, b * rad, 0).add(fwd.clone().multiply(0.15));
                this.world.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, RED);
            }
        }
        Location e = point(EYES).add(fwd.clone().multiply(0.2));
        this.world.spawnParticle(Particle.DUST, e, 3, 0.25, 0.08, 0.05, 0, RED);
        if (this.attackTicks % 6 == 0 && !this.wounds.armGone()) {        // Paket A: ohne Arm keine erhobene Hand
            Location h = point(RAISED_HAND);
            this.world.spawnParticle(Particle.FLAME, h, 6, 0.2, 0.3, 0.2, 0.03);
            this.world.spawnParticle(Particle.DUST, h.add(0, 0.6, 0), 6, 0.3, 0.5, 0.3, 0, RED);
        }
    }

    // =====================================================================
    // 6 Ransaugen
    // =====================================================================

    private void tickSuck(List<Player> players, int t) {
        int sucking = BalanceFile.ticks(CFG + "saugen.seconds", 2.5);
        if (this.target != null) faceTowards(this.target.getLocation(), t < 12 ? 6f : 3f);
        if (this.subPhase == 0 && t >= 12 && t < 12 + sucking) {
            if ((t - 12) % 12 == 0) sound(this.body.getLocation(), "minecraft:entity.breeze.inhale", 2.5f, 0.5f);
            if (suck(players)) {                                            // jemand ist im Maul angekommen
                this.subPhase = 1;
                this.phaseStart = t;
            }
        }
        if (this.subPhase == 0 && t == 12 + sucking) {
            this.subPhase = 2;
            this.phaseStart = t;
        }
        if (this.subPhase > 0 && t == this.phaseStart + 4) pose("bereit", 10);
        if (this.subPhase > 0 && t >= this.phaseStart + 18) end(Kind.SUCK, "saugen", 14);
    }

    /** Ein Tick Sog; true, wenn jemand angekommen ist und gebissen wurde. */
    private boolean suck(List<Player> players) {
        Location mouth = point(MOUTH);
        Location me = this.body.getLocation();
        Vector fwd = forward();
        double range = BalanceFile.d(CFG + "saugen.range", 18);
        double half = Math.toRadians(BalanceFile.d(CFG + "saugen.angle", 50) / 2);
        double pull = BalanceFile.d(CFG + "saugen.pull", 0.14);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        // Luftstrom zum Maul
        for (int i = 0; i < 6; i++) {
            Vector v = jitter(fwd.clone().setY(-0.15).normalize(), half, r).multiply(3 + r.nextDouble() * (range - 3));
            Location s = mouth.clone().add(v);
            Vector back = mouth.toVector().subtract(s.toVector()).multiply(0.08);
            this.world.spawnParticle(i % 3 == 0 ? Particle.ASH : Particle.CLOUD, s, 0, back.getX(), back.getY(), back.getZ(), 1.0);
        }
        if (this.attackTicks % 5 == 0) {                                     // 0.68: reisst Brocken aus den Saeulen
            ArenaWreck w = this.fight.wreck();
            if (w != null) w.tear(mouth, me, fwd, range, half);
        }
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, me, fwd, range, Math.toDegrees(half));     // 0.84 Labor: Sog
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, mouth, 1.8);                         // ... Biss am Maul
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, 2.5);                            // ... und direkt vor ihm
        boolean bit = false;
        for (Player p : players) {
            Vector to = flat(p.getLocation(), me);
            double dist = to.length();
            if (dist > range) continue;
            if (dist > 1.5 && Math.abs(Math.atan2(to.dot(left()), to.dot(fwd))) > half) continue;
            double atMouth = flat(p.getLocation(), mouth).length();
            if (atMouth < 1.8 || dist < 2.5) {
                if (bit) continue;
                hurt(p, dmg(CFG + "saugen.bite-damage", 8));
                p.setVelocity(fwd.clone().multiply(0.9).setY(0.45));
                sound(mouth, "minecraft:entity.evoker_fangs.attack", 2.0f, 0.5f);
                sound(mouth, "minecraft:entity.ravager.attack", 1.6f, 0.6f);
                this.world.spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.1);
                bit = true;
                continue;
            }
            Vector in = mouth.toVector().subtract(p.getLocation().toVector()).setY(0).normalize().multiply(pull);
            Vector v = p.getVelocity().add(in);
            double hs = Math.hypot(v.getX(), v.getZ()), cap = 0.7;
            if (hs > cap) v = new Vector(v.getX() / hs * cap, v.getY(), v.getZ() / hs * cap);
            p.setVelocity(v);
        }
        return bit;
    }

    // =====================================================================
    // 7 Stampfer
    // =====================================================================

    private void tickStomp(List<Player> players, int t) {
        if (t < 12 && this.target != null) faceTowards(this.target.getLocation(), 6f);
        if (t == 20) pose("stampfer", 4);
        if (t == 23) {
            Location c = point(STOMP_FOOT);
            c.setY(this.floor);
            double radius = BalanceFile.d(CFG + "stampfer.radius", 3.5);
            de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, radius, 100, String.format(java.util.Locale.GERMANY, "%.1f", dmg(CFG + "stampfer.damage", 7)));   // 0.84 Labor
            quake(c, 0.8f);
            this.world.spawnParticle(Particle.BLOCK, c.clone().add(0, 0.2, 0), 80, radius * 0.5, 0.2, radius * 0.5, 0,
                    Material.BLACKSTONE.createBlockData());
            smash(c, radius + 0.5, forward().multiply(0.3), 1.0);
            for (Player p : players) {
                Vector to = flat(p.getLocation(), c);
                double dy = p.getLocation().getY() - c.getY();
                if (to.length() > radius || dy < -1.5 || dy > 2.5) continue;
                hurt(p, dmg(CFG + "stampfer.damage", 7));
                Vector push = to.lengthSquared() < 0.01 ? forward() : to.normalize();
                p.setVelocity(push.multiply(0.6).setY(0.6));
            }
        }
        if (t == 36) pose("bereit", 12);
        if (t >= 48) end(Kind.STOMP, "stampfer", 3);
    }

    // =====================================================================
    // 8 Lava-Heilung
    // =====================================================================

    private static final double WALK_SPEED = 0.2;

    private void startHeal() {
        this.scripted = true;
        this.scriptedWalk = true;
        this.body.setGravity(false);
        this.from = this.body.getLocation();
        Location c = this.fight.center();
        // Mitte des Lavalochs (Kolosseum bei 0/0), auf dem Grund: Lava bis zu den Hueften
        this.aim = new Location(this.world, 0.5, this.floor - 5, 0.5);
        if (c == null) this.aim = this.from.clone();
        this.subPhase = 0;
        this.phaseStart = 0;
        double max = maxHealth();
        this.healPerTick = max * BalanceFile.d("bosses.satan.phases.heal", 1.0 / 6) / Math.max(1, BalanceFile.ticks(CFG + "heilen.seconds", 4));
        sound(this.from, "minecraft:entity.ravager.roar", 2.0f, 0.5f);
        for (Player p : this.fight.participants()) {
            p.sendActionBar(Component.text("Satan steigt in die Lava, um sich zu heilen – unverwundbar!", NamedTextColor.GOLD));
        }
    }

    private void tickHeal(List<Player> players, int t) {
        switch (this.subPhase) {
            case 0 -> {                                                    // hinein
                if (walkTo(this.aim)) {
                    this.subPhase = 1;
                    this.phaseStart = t;
                    this.scriptedWalk = false;
                    pose("heilen", 16);
                    glow(GLOW_HEAL);                                       // Glutrisse am Koerper
                    sound(this.body.getLocation(), "minecraft:block.lava.ambient", 3.0f, 0.5f);
                    sound(this.body.getLocation(), "minecraft:entity.blaze.ambient", 2.0f, 0.4f);
                }
            }
            case 1 -> {                                                    // in der Lava, Arme zum Himmel
                moveBody(this.aim);
                int k = t - this.phaseStart;
                int dur = BalanceFile.ticks(CFG + "heilen.seconds", 4);
                if (k >= 14 && k < 14 + dur) {
                    double max = maxHealth();
                    this.body.setHealth(Math.min(max, this.body.getHealth() + this.healPerTick));
                    Location b = this.body.getLocation();
                    this.world.spawnParticle(Particle.LAVA, b.clone().add(0, 3, 0), 3, 1.5, 1.5, 1.5, 0);
                    this.world.spawnParticle(Particle.DUST, b.clone().add(0, 5 * this.modelScale, 0), 6, 0.9, 2.0, 0.9, 0, EMBER);
                    if (k % 4 == 0) {
                        if (!this.wounds.armGone()) this.world.spawnParticle(Particle.FLAME, point(RAISED_HAND), 6, 0.3, 0.3, 0.3, 0.04);
                        Location other = point(new double[] {-RAISED_HAND[0], RAISED_HAND[1], RAISED_HAND[2]});
                        this.world.spawnParticle(Particle.FLAME, other, 6, 0.3, 0.3, 0.3, 0.04);
                        this.world.spawnParticle(Particle.HEART, b.clone().add(0, 6 * this.modelScale, 0), 1, 0.6, 0.4, 0.6, 0);
                    }
                    if (k % 12 == 0) sound(b, "minecraft:block.lava.pop", 2.5f, 0.5f);
                }
                if (k == 14 + dur) pose("bereit", 16);
                if (k >= 14 + dur + 14) {
                    this.subPhase = 2;
                    this.scriptedWalk = true;
                    glow(StatueModels.Finish.NORMAL);
                    this.aim = healExit();
                    sound(this.body.getLocation(), "minecraft:block.lava.extinguish", 2.0f, 0.5f);
                }
            }
            case 2 -> {                                                    // wieder hinaus, Richtung Spieler
                if (walkTo(this.aim) || t > 600) endHeal();
            }
            default -> endHeal();
        }
    }

    private void endHeal() {
        end(Kind.HEAL, "heilen", 45);
        if (this.transforming) finishTransition();
    }

    /** Ausstieg: am Rand des Lochs auf der Seite des Ziels. */
    private Location healExit() {
        Location to = this.target != null ? this.target.getLocation() : this.home;
        double dx = to.getX() - 0.5, dz = to.getZ() - 0.5;
        double len = Math.hypot(dx, dz);
        if (len < 0.1) {
            dx = 0;
            dz = -1;
            len = 1;
        }
        dx /= len;
        dz /= len;
        double a = de.patrick.forgottenruins.dimension.ColosseumBuilder.PIT_A + 5.5,
                b = de.patrick.forgottenruins.dimension.ColosseumBuilder.PIT_B + 5.5;
        double r = 1 / Math.sqrt((dx / a) * (dx / a) + (dz / b) * (dz / b));
        double x = 0.5 + dx * r, z = 0.5 + dz * r;
        Location l = new Location(this.world, x, groundY(x, z), z);
        return this.fight.contains(l) ? l : this.home.clone();
    }

    /** Ein Schritt in Richtung {@code to} (waagrecht mit WALK_SPEED, Hoehe folgt dem Boden). True, wenn angekommen. */
    private boolean walkTo(Location to) {
        Location me = this.body.getLocation();
        if (this.attackTicks % 4 == 0) smash(me, 2.2, flat(to, me).normalize().multiply(0.3), 1.0);   // 0.68: walzt Saeulen nieder
        Vector d = flat(to, me);
        double dist = d.length();
        if (dist < 0.25 && Math.abs(me.getY() - to.getY()) < 0.3) {
            moveBody(to);
            return true;
        }
        Vector step = dist < 1e-3 ? new Vector() : d.multiply(Math.min(WALK_SPEED, dist) / dist);
        double nx = me.getX() + step.getX(), nz = me.getZ() + step.getZ();
        double gy = dist < 1.0 ? to.getY() : groundY(nx, nz);
        double ny = me.getY() + Math.max(-0.25, Math.min(0.25, gy - me.getY()));       // Stufen weich hinab/hinauf
        moveBody(new Location(this.world, nx, ny, nz));
        if (dist > 0.3) faceTowards(to, 10f);
        return false;
    }

    // =====================================================================
    // Schaden, Lebensraub (SH18)
    // =====================================================================

    /** Schaden an einem Spieler; Satan heilt sich um {@code lifesteal} des tatsaechlich verursachten Schadens. */
    private void hurt(Player p, double damage) {
        if (damage <= 0 || p.isDead()) return;
        double before = p.getHealth() + p.getAbsorptionAmount();
        p.damage(damage, this.body);
        double after = p.isDead() ? 0 : p.getHealth() + p.getAbsorptionAmount();
        double dealt = Math.max(0, before - after);
        double steal = BalanceFile.d(CFG + "lifesteal", 0.10);
        if (dealt > 0 && steal > 0 && this.body.isValid() && !this.body.isDead()) {
            this.body.setHealth(Math.min(maxHealth(), this.body.getHealth() + dealt * steal));
            this.world.spawnParticle(Particle.DUST, this.body.getLocation().add(0, 4 * this.modelScale, 0), 6, 0.6, 1.2, 0.6, 0, RED);
        }
    }

    private double dmg(String path, double def) {
        return BalanceFile.d(path, def) * this.fight.manager().config().side(this.fight.kind()).damageMultiplier()
                * phaseFactor("damage", new double[] {1.0, 1.2, 1.4});
    }

    /** 0.79: je Phase aggressiver (Schaden, Tempo) – {@code bosses.satan.phases.<name>}, eine Zahl je Phase. */
    private double phaseFactor(String name, double[] def) {
        List<Double> l = BalanceFile.root().getDoubleList(PH + name);
        int i = Math.max(0, Math.min(2, this.phase - 1));
        return i < l.size() ? l.get(i) : def[i];
    }

    private double speedFactor() {
        return phaseFactor("speed", new double[] {1.0, 1.15, 1.3});
    }

    /** Lauftempo der aktuellen Phase setzen. */
    private void applySpeed() {
        set(this.body, Attribute.MOVEMENT_SPEED, BalanceFile.d("bosses.satan.arena.speed", 0.32) * speedFactor());
    }

    /** Wer auf einem frisch aufreissenden Magma-Block steht, nimmt Schaden und brennt. */
    private void crackHit(Location top) {
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, top, 0.8);                           // 0.84 Labor: Magma-Riss
        for (Player p : this.fight.participants()) {
            Location l = p.getLocation();
            double dx = l.getX() - top.getX(), dz = l.getZ() - top.getZ(), dy = l.getY() - top.getY();
            if (dx * dx + dz * dz > 0.8 * 0.8 || dy < -0.3 || dy > 1.6) continue;
            hurt(p, dmg(CFG + "crack-damage", 4));
            p.setFireTicks(Math.max(p.getFireTicks(), 80));
        }
    }

    private double maxHealth() {
        AttributeInstance a = this.body.getAttribute(Attribute.MAX_HEALTH);
        return a != null ? a.getValue() : this.body.getHealth();
    }

    // =====================================================================
    // Effekte
    // =====================================================================

    private void quake(Location at, float strength) {
        this.world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.5f * strength, 0.5f);
        this.world.playSound(at, "minecraft:item.mace.smash_ground_heavy", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.3, 0), (int) (3 * strength) + 1, 1.0, 0.2, 1.0, 0);
        this.world.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), (int) (60 * strength), 1.8, 0.2, 1.8, 0,
                Material.NETHERRACK.createBlockData());
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at.clone().add(0, 0.3, 0), (int) (16 * strength), 2.0, 0.3, 2.0, 0.02);
    }

    /**
     * Beben: Spieler am Boden werden kurz angehoben (die Kamera ruckelt), dazu Grollen. Mit {@code near} nur bis
     * {@code radius} Bloecke um diesen Punkt, sonst die ganze Arena.
     */
    private void shakeArena(List<Player> players, double jolt, Location near, double radius) {
        for (Player p : players) {
            if (near != null && p.getLocation().distanceSquared(near) > radius * radius) continue;
            if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, jolt, 0)));
            p.playSound(p.getLocation(), "minecraft:entity.warden.dig", SoundCategory.HOSTILE, 0.9f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, p.getLocation().add(0, 0.1, 0), 12, 1.2, 0.05, 1.2, 0,
                    Material.NETHERRACK.createBlockData());
        }
    }

    /** Roter Kreis am Boden: hier schlaegt er gleich ein. */
    private void warnCircle(Location c, double radius) {
        if (this.attackTicks % 2 != 0) return;
        int n = (int) Math.max(12, radius * 6);
        double off = this.attackTicks * 0.07;
        for (int i = 0; i < n; i++) {
            double a = off + 2 * Math.PI * i / n;
            this.world.spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius), 1, 0, 0, 0, 0, RED);
        }
        this.world.spawnParticle(Particle.DUST, c.clone().add(0, 0.15, 0), 6, radius * 0.3, 0, radius * 0.3, 0, RED);
    }

    /** Fassung wechseln; gluehende Fassungen auf Wunsch voll beleuchtet ({@code attacks.glow-fullbright}). */
    void glow(StatueModels.Finish f) {
        this.figure.finish(f);
        this.figure.fullbright(f != StatueModels.Finish.NORMAL && BalanceFile.b(CFG + "glow-fullbright", true));
    }

    private void sound(Location at, String key, float volume, float pitch) {
        this.world.playSound(at, key, SoundCategory.HOSTILE, volume, pitch);
    }

    void pose(String name, int blend) {
        this.figure.pose(SatanFigure.pose(name), blend, this.itemFlip);
    }

    // =====================================================================
    // Bewegung und Aussehen
    // =====================================================================

    private void walk(double d) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        if (d <= BalanceFile.d(CFG + "stampfer.reach", 3.5) - 0.5) this.body.getPathfinder().stopPathfinding();
        else if (this.age % 8 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(this.target, 1.0);
    }

    /** Gesteuert setzen (ohne Schwerkraft); die Figur folgt in {@link #follow()}. */
    void moveBody(Location l) {
        Location t = l.clone();
        t.setYaw(this.yaw);
        t.setPitch(0);
        this.body.teleport(t);
        this.body.setVelocity(new Vector());
        this.body.setFallDistance(0);
    }

    /** Oberkante des Bodens an (x, z): erster feste Block von 2 ueber bis 7 unter dem Arenaboden. */
    private double groundY(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        for (int y = this.floor + 2; y >= this.floor - 8; y--) {
            Block b = this.world.getBlockAt(bx, y, bz);
            if (b.getType().isSolid() && !b.getRelative(0, 1, 0).getType().isSolid()) return y + 1;
        }
        return this.floor;
    }

    /** Verlaesst er die Arena (sollte nicht vorkommen), zurueck zur Landestelle. */
    private void keepInArena() {
        if (this.age % 10 != 0 || this.fight.contains(this.body.getLocation())) return;
        this.body.teleport(this.home);
        this.body.getPathfinder().stopPathfinding();
    }

    private Player nearest(List<Player> players) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        Location me = this.body.getLocation();
        for (Player p : players) {
            double d = p.getLocation().distanceSquared(me);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private void faceTowards(Location l, float maxStep) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        Vector d = l.toVector().subtract(this.body.getLocation().toVector());
        if (d.getX() * d.getX() + d.getZ() * d.getZ() < 0.01) return;
        float want = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
        float diff = ((want - this.yaw) % 360f + 540f) % 360f - 180f;
        this.yaw += Math.max(-maxStep, Math.min(maxStep, diff));
    }

    /**
     * Figur zum Koerper: Ort, Blickrichtung, Laufhaltung. 0.52.2: Schritte haengen an der gelaufenen Strecke
     * ({@code bosses.satan.arena.stride}, Bloecke je Schritt), nicht an der Zeit; damit passen Beine und Tempo zusammen.
     */
    private void follow() {
        Location now = this.body.getLocation();
        double dx = now.getX() - this.lastPos.getX(), dz = now.getZ() - this.lastPos.getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        boolean moving = moved > 0.02;
        int a = SatanFigure.pose("schritt_a"), b = SatanFigure.pose("schritt_b");
        if (this.attack == null || this.scriptedWalk) {
            if (moving) {
                this.stillTicks = 0;
                double stride = BalanceFile.d("bosses.satan.arena.stride", 2.2);
                boolean walkingPose = this.figure.pose() == a || this.figure.pose() == b;
                this.stepDist += moved;
                if (!walkingPose || this.stepDist >= stride) {
                    this.stepDist = 0;
                    this.stepToggle = !this.stepToggle;
                    int blend = (int) Math.max(8, Math.min(24, Math.round(stride / Math.max(0.05, moved))));
                    this.figure.pose(this.stepToggle ? a : b, blend, this.itemFlip);
                    if (walkingPose) {
                        boolean lava = now.getBlock().getType() == Material.LAVA;
                        this.world.playSound(now, lava ? "minecraft:block.lava.pop" : "minecraft:entity.ravager.step",
                                SoundCategory.HOSTILE, 1.4f, 0.5f);
                    }
                }
            } else if (this.attack == null && (this.figure.pose() == a || this.figure.pose() == b) && ++this.stillTicks >= 4) {
                this.figure.pose(SatanFigure.pose("bereit"), 10, this.itemFlip);
                this.stepDist = 0;
            }
        }
        this.body.setRotation(this.yaw, 0);
        this.figure.place(now, this.yaw);
        this.figure.tick();
        this.lastPos = now;
    }

    private Vector forward() {
        double r = Math.toRadians(this.yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    /** Satans linke Seite (die freie Hand; die Keule ist rechts). */
    private Vector left() {
        double r = Math.toRadians(this.yaw);
        return new Vector(Math.cos(r), 0, Math.sin(r));
    }

    /** Punkt am Modell: (links, hoch, vorn) bei Groesse 1, mit der Modellgroesse skaliert. */
    Location point(double[] lhf) {
        double s = this.modelScale;
        return this.body.getLocation().add(left().multiply(lhf[0] * s)).add(0, lhf[1] * s, 0).add(forward().multiply(lhf[2] * s));
    }

    private static Vector flat(Location a, Location b) {
        return new Vector(a.getX() - b.getX(), 0, a.getZ() - b.getZ());
    }

    private static double horizontal(Location a, Location b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
