package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paket 2D (AR10, AR11, AR13, 0.62): Ophaniels Gestalten am Boden.
 * <ul>
 *   <li><b>Phase 1 – Mensch</b> (Modell {@code ophaniel_mensch}, nach Leonardos Abendmahl): laeuft am Boden.</li>
 *   <li><b>Phase 2 – Loewe</b> (Modell {@code ophaniel_loewe}, weisser Loewe mit Fluegeln wie der Markusloewe).</li>
 *   <li>Phase 3 ist die Engelsgestalt mit den Ringen ({@link OphanielBoss}).</li>
 * </ul>
 * Gestaltwechsel: Zwischen den Phasen verschwindet Ophaniel fuer die Welle (wie bisher) und kehrt in der naechsten
 * Gestalt zurueck – mit Lichtblitz und Lichtsaeule; der Loewe bruellt mit ausgebreiteten Fluegeln, die Ringe der
 * Engelsgestalt wachsen aus dem Lichtkern.
 * <p>
 * <b>Bis Paket 2E</b> hat jede Gestalt nur einen einfachen Platzhalter-Angriff (Werte unter
 * {@code bosses.ophaniel.forms}): der Mensch hebt die Hand und ruft einen Lichtstrahl auf das Ziel herab
 * ("licht"), der Loewe holt mit der Pranke aus und schlaegt zu ("tatze").
 * <p>
 * Koerper: unsichtbarer Zombie ohne eigene KI (Trefferbox, Leben, Wegfindung) wie bei Satan; die Figur folgt ihm.
 */
public final class OphanielForm implements ArenaBoss {

    public enum Shape {
        MENSCH("ophaniel_mensch", List.of("bereit", "schritt_a", "schritt_b", "beten", "ansehen", "hand_erheben", "kreuze",
                "heilen", "plage"), "licht", 1.15),
        LOEWE("ophaniel_loewe", List.of("bereit", "schritt_a", "schritt_b", "tatze_ausholen", "tatze_schlag", "blitz_laden",
                "blitz_speien", "bruellen", "fluegel_aus", "flug_oben", "flug_unten", "biss_auf", "biss_zu", "sturz"), "tatze", 2.0);

        /** Name in statues.json. */
        public final String id;
        /** Wie gen_ophaniel_gestalten.MENSCH_POSE_NAMES bzw. LOEWE_POSE_NAMES. */
        public final List<String> poses;
        final String attack;
        /** Bloecke je Schritt (Laufhaltungen passen zum Tempo). */
        final double stride;

        Shape(String id, List<String> poses, String attack, double stride) {
            this.id = id;
            this.poses = poses;
            this.attack = attack;
            this.stride = stride;
        }

        public int pose(String name) {
            return this.poses.indexOf(name);
        }

        String cfg(String key) {
            return "bosses.ophaniel.forms." + (this == MENSCH ? "mensch." : "loewe.") + key;
        }
    }

    /** Gestalt der Phase: 1 Mensch, 2 Loewe, 3 null (Ringe). */
    static Shape shapeFor(int phase) {
        return phase <= 1 ? Shape.MENSCH : phase == 2 ? Shape.LOEWE : null;
    }

    /** Passt der laufende Boss zur Phase? (Sonst muss er beim Springen in eine Phase neu erscheinen.) */
    static boolean matches(ArenaBoss boss, int phase) {
        Shape want = shapeFor(phase);
        if (want == null) return boss instanceof OphanielBoss;
        return boss instanceof OphanielForm f && f.shape == want;
    }

    /** Figur einer Gestalt, null wenn statues.json sie nicht enthaelt. */
    public static MichaelFigure figure(StatueModels models, Shape shape, double scale) {
        StatueModels.Variant v = models.boss(shape.id);
        if (v == null || v.livingPoses().size() < shape.poses.size()) return null;
        return new MichaelFigure(v, models.rig(shape.id), StatueModels.Finish.NORMAL, scale);
    }

    /** Neue Gestalt im Kampf, null ohne Modell (dann bleibt es bei den Ringen). */
    static OphanielForm create(BossFight fight, Shape shape, Location at, double maxHealth, double health, NamespacedKey key,
                               StatueModels models, boolean itemFlip, String nameKey) {
        return create(fight, shape, at, maxHealth, health, key, models, itemFlip, nameKey, false);
    }

    /** AR19 (0.64): {@code quiet} = Ophaniel steht schon da (Auftakt), ohne Lichtsaeule, Haltung "hand_erheben". */
    static OphanielForm create(BossFight fight, Shape shape, Location at, double maxHealth, double health, NamespacedKey key,
                               StatueModels models, boolean itemFlip, String nameKey, boolean quiet) {
        MichaelFigure fig = figure(models, shape, BalanceFile.d(shape.cfg("model-scale"), 1.0));
        if (fig == null) return null;
        return new OphanielForm(fight, shape, fig, itemFlip, at, maxHealth, health, key, nameKey, quiet);
    }

    private final BossFight fight;
    private final Shape shape;
    private final MichaelFigure figure;
    private final boolean itemFlip;
    private final Zombie body;
    private final World world;
    private final Location home;

    private int age;
    private float yaw;
    private Player target;
    private String attack, lastAttack;
    private int attackTicks;
    private int pause;
    private int roarTicks;
    private Location lastPos;
    private double stepDist;
    private boolean stepToggle;
    private int stillTicks;
    /** Ziel des Lichtstrahls (Mensch). */
    private Location lightAt;
    /** 2E: Abschnitt eines mehrteiligen Angriffs (Sturzflug) und Ticks darin. */
    private int stage, stageTicks;
    /** 2E: fallende Kreuze und Heuschrecken der Menschengestalt. */
    private final HolyCrosses crosses;
    private final LocustSwarm swarm;

    private OphanielForm(BossFight fight, Shape shape, MichaelFigure figure, boolean itemFlip, Location at, double maxHealth,
                         double health, NamespacedKey key, String nameKey, boolean quiet) {
        this.fight = fight;
        this.shape = shape;
        this.figure = figure;
        this.swarm = new LocustSwarm(fight);
        this.beam = new LightningBeam(at.getWorld());
        this.itemFlip = itemFlip;
        this.world = at.getWorld();
        this.home = at.clone();
        this.yaw = at.getYaw();
        Location spawn = at.clone();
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
            z.customName(Component.translatable(nameKey));
            z.setCustomNameVisible(false);
            z.getPersistentDataContainer().set(key, PersistentDataType.STRING, "heaven");
            set(z, Attribute.SCALE, Math.max(0.5, Math.min(8, BalanceFile.d(shape.cfg("hitbox-scale"), shape == Shape.MENSCH ? 1.0 : 1.6))));
            set(z, Attribute.MAX_HEALTH, maxHealth);
            z.setHealth(Math.max(1, Math.min(maxHealth, health)));
            set(z, Attribute.MOVEMENT_SPEED, BalanceFile.d(shape.cfg("speed"), shape == Shape.MENSCH ? 0.26 : 0.34));
            set(z, Attribute.FOLLOW_RANGE, 96);
            set(z, Attribute.ARMOR, 4);
            set(z, Attribute.KNOCKBACK_RESISTANCE, 1.0);
            set(z, Attribute.SPAWN_REINFORCEMENTS, 0);
            set(z, Attribute.STEP_HEIGHT, 1.1);
        });
        Bukkit.getMobGoals().removeAllGoals(this.body);
        this.crosses = new HolyCrosses(fight, this.body);
        this.lastPos = this.body.getLocation();
        // AR13: Erscheinen mit Lichtblitz; der Mensch sieht sich um, der Loewe bruellt mit ausgebreiteten Fluegeln
        String first = quiet && shape == Shape.MENSCH ? "hand_erheben" : shape == Shape.MENSCH ? "ansehen" : "bruellen";
        figure.spawn(at, this.yaw, shape.pose(first), itemFlip);
        figure.eyes(false);                                          // 2E: Loewenaugen leuchten nur bei Sturzflug und Blitzen
        if (!quiet) transformEffect(at);
        if (shape == Shape.LOEWE) {
            this.roarTicks = BalanceFile.ticks(shape.cfg("roar-seconds"), 1.8);
            roarSound(at);
        } else {
            this.roarTicks = 20;
        }
        this.pause = 30;
    }

    private static void set(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** AR13: sichtbarer Uebergang – Lichtsaeule von oben, Blitz, Funken. */
    static void transformEffect(Location at) {
        World w = at.getWorld();
        for (double y = 0; y < 14; y += 0.5) {
            w.spawnParticle(Particle.END_ROD, at.clone().add(0, y, 0), 3, 0.35, 0.1, 0.35, 0.01);
        }
        w.spawnParticle(Particle.FLASH, at.clone().add(0, 1.5, 0), 2, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        w.spawnParticle(Particle.END_ROD, at.clone().add(0, 1.2, 0), 120, 1.4, 1.2, 1.4, 0.12);
        w.spawnParticle(Particle.DUST, at.clone().add(0, 1.0, 0), 80, 1.6, 1.0, 1.6, 0,
                new Particle.DustOptions(Color.fromRGB(255, 214, 90), 1.6f));
        w.playSound(at, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 2.5f, 0.7f);
        w.playSound(at, "minecraft:item.totem.use", SoundCategory.HOSTILE, 1.2f, 0.8f);
        w.playSound(at, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 2.0f, 0.5f);
    }

    private void roarSound(Location at) {
        this.world.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 3.0f, 0.6f);
        this.world.playSound(at, "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 1.2f, 1.4f);
        this.world.playSound(at, "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 2.0f, 0.7f);
    }

    public Shape shape() {
        return this.shape;
    }

    /** Groesse fuer die Modell-Trefferbox (ModelHitboxes): Breite (x und z gleich) und Hoehe in Bloecken. */
    public double modelWidth() {
        return BalanceFile.d("hitboxes.ophaniel.forms." + this.shape.name().toLowerCase(java.util.Locale.ROOT) + ".width",
                this.shape == Shape.MENSCH ? 0.9 : 3.0);
    }

    public double modelHeight() {
        return BalanceFile.d("hitboxes.ophaniel.forms." + this.shape.name().toLowerCase(java.util.Locale.ROOT) + ".height",
                this.shape == Shape.MENSCH ? 2.1 : 3.3);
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
        // eine Gestalt je Phase; Werte unter bosses.ophaniel.forms
    }

    @Override
    public void tick(List<Player> participants) {
        if (!this.body.isValid()) return;
        this.age++;
        if (this.diveCooldown > 0) this.diveCooldown--;
        if (!"sturzflug".equals(this.attack)) keepInArena();
        this.target = nearest(participants);
        if (this.pause > 0) this.pause--;
        if (this.roarTicks > 0) {                                     // Gestaltwechsel: kurz stehen bleiben
            this.body.getPathfinder().stopPathfinding();
            if (--this.roarTicks == 0) this.figure.pose(this.shape.pose("bereit"), 14, this.itemFlip);
        } else if (this.attack != null) {
            this.attackTicks++;
            this.body.getPathfinder().stopPathfinding();
            tickAttack(participants);
        } else if (this.target != null) {
            double d = horizontal(this.target.getLocation(), this.body.getLocation());
            String next = this.pause <= 0 ? choose(d) : null;
            if (next == null && this.shape == Shape.LOEWE && stuck(d)) next = "sturzflug";   // 0.63.1: frei kommen
            if (next != null) startAttack(next);
            else walk(d);
        } else {
            this.body.getPathfinder().stopPathfinding();
        }
        boolean turnFree = this.attack == null || (this.attackTicks < 12 && !"blitze".equals(this.attack)
                && !"sturzflug".equals(this.attack));
        if (this.target != null && turnFree) faceTowards(this.target.getLocation(), 10f);
        follow();
        this.crosses.tick(participants);
        this.swarm.tick(participants);
        tickGlows();
        if (this.age % 6 == 0) {
            this.world.spawnParticle(Particle.END_ROD, this.body.getLocation().add(0, modelHeight() * 0.6, 0), 1,
                    modelWidth() * 0.4, modelHeight() * 0.3, modelWidth() * 0.4, 0.01);
        }
    }

    /** 0.63.1: Loewe kommt nicht an das Ziel heran (Spieler oben auf einem Balkon, Loewe haengt fest). */
    private int stuckTicks;
    private double stuckDist = -1;
    private Location stuckPos;

    private boolean stuck(double d) {
        double dy = this.target.getLocation().getY() - this.body.getLocation().getY();
        if (dy > c("unreachable-height", 2.5) && d < c("unreachable-range", 12)) {
            if (++this.stuckTicks >= c("unreachable-ticks", 20)) return resetStuck();
            return false;
        }
        if (d <= c("paw-reach", 4.0) + 0.5) {
            this.stuckTicks = 0;
            this.stuckDist = -1;
            return false;
        }
        Location now = this.body.getLocation();
        if (this.stuckDist < 0 || this.stuckPos == null || this.stuckPos.getWorld() != now.getWorld()) {
            this.stuckDist = d;
            this.stuckPos = now;
            this.stuckTicks = 0;
            return false;
        }
        if (++this.stuckTicks < c("stuck-ticks", 50)) return false;
        boolean noProgress = this.stuckDist - d < 1.0 && this.stuckPos.distanceSquared(now) < 1.0;
        this.stuckDist = d;
        this.stuckPos = now;
        this.stuckTicks = 0;
        return noProgress && resetStuck();
    }

    private boolean resetStuck() {
        this.stuckTicks = 0;
        this.stuckDist = -1;
        return true;
    }

    /** 0.65 (Wunsch 2): Ziel des gemaechlichen Umherwandelns der Menschengestalt. */
    private Location strollGoal;
    private int strollTicks;

    /**
     * 0.65: Der Mensch wandelt langsam durch die Arena und haelt Abstand: zu nah -> weicht zurueck, zu weit -> kommt
     * etwas naeher, dazwischen geht er gemaechlich im Bogen um den Spieler herum.
     */
    private void stroll(double d) {
        double min = c("keep-distance-min", 8), max = c("keep-distance-max", 14), speed = c("walk-speed", 0.55);
        Location me = this.body.getLocation(), them = this.target.getLocation();
        Vector away = me.toVector().subtract(them.toVector()).setY(0);
        if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
        away.normalize();
        Location goal = null;
        if (d < min) {
            goal = me.clone().add(away.clone().multiply(5));
            if (!this.fight.contains(goal)) goal = me.clone().add(away.clone().rotateAroundY(Math.PI / 2).multiply(5));
            this.strollGoal = null;
        } else if (d > max) {
            goal = them.clone().add(away.clone().multiply((min + max) / 2));
            this.strollGoal = null;
        } else {
            if (--this.strollTicks <= 0 || this.strollGoal == null || this.strollGoal.distanceSquared(me) < 2.0) {
                double turn = (ThreadLocalRandom.current().nextBoolean() ? 1 : -1) * Math.toRadians(30 + ThreadLocalRandom.current().nextDouble(40));
                Location g = them.clone().add(away.clone().rotateAroundY(turn).multiply((min + max) / 2));
                this.strollGoal = this.fight.contains(g) ? g : null;
                this.strollTicks = (int) Math.round(c("stroll-seconds", 4) * 20);
            }
            goal = this.strollGoal;
        }
        if (goal == null || !this.fight.contains(goal)) {
            this.body.getPathfinder().stopPathfinding();
            return;
        }
        if (this.age % 10 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(goal, speed);
    }

    private void walk(double d) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        if (this.shape == Shape.MENSCH) {
            stroll(d);
            return;
        }
        double stop = BalanceFile.d(this.shape.cfg("paw-reach"), 4.0) - 0.8;
        if (d <= stop) this.body.getPathfinder().stopPathfinding();
        else if (this.age % 8 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(this.target, 1.0);
    }

    /** Rueckkehr nach der Welle (nur der Loewe nach Welle 1): Bruellen stoesst Spieler zurueck. */
    @Override
    public void slam(double radiusFactor) {
        if (this.shape != Shape.LOEWE) return;
        double radius = BalanceFile.d(this.shape.cfg("roar-radius"), 7) * Math.max(0.5, radiusFactor);
        double damage = BalanceFile.d(this.shape.cfg("roar-damage"), 3);
        Location c = this.body.getLocation();
        this.world.spawnParticle(Particle.SONIC_BOOM, c.clone().add(0, 1.5, 0), 1, 0, 0, 0, 0);
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, radius);                            // 0.84 Labor: Bruellen
        for (Player p : this.fight.participants()) {
            Vector to = p.getLocation().toVector().subtract(c.toVector());
            if (Math.abs(to.getY()) > 4) continue;
            to.setY(0);
            if (to.length() > radius) continue;
            if (damage > 0) p.damage(damage, this.body);
            Vector push = to.lengthSquared() < 0.01 ? new Vector(0, 0, 1) : to.normalize();
            p.setVelocity(push.multiply(1.1).setY(0.45));
        }
    }

    @Override
    public void vanish() {
        Location c = this.body.getLocation().add(0, 1, 0);
        this.world.spawnParticle(Particle.END_ROD, c, 90, 1.2, 1.4, 1.2, 0.1);
        this.world.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        this.world.playSound(c, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 2.0f, 0.5f);
        remove();
    }

    @Override
    public void remove() {
        if (this.body.isValid()) this.body.remove();
        this.figure.remove();
        this.crosses.remove();
        this.swarm.remove();
        this.beam.remove();
        if (this.figure != null) undim(this.fight.participants(), 20);
        for (Glow g : this.glows) g.display.remove();
        this.glows.clear();
    }

    @Override
    public boolean attacking() {
        return this.attack != null;
    }

    @Override
    public String currentAttack() {
        String a = this.attack != null ? this.attack + " (läuft)" : this.lastAttack;
        String extra = this.swarm.alive() > 0 ? ", " + this.swarm.alive() + " Heuschrecken" : "";
        return (this.shape == Shape.MENSCH ? "Mensch: " : "Löwe: ") + (a == null ? "-" : a) + extra;
    }

    static final List<String> MENSCH_ATTACKS = List.of("kreuze", "heilen", "plage", "licht");
    static final List<String> LOEWE_ATTACKS = List.of("tatze", "biss", "blitze", "sturzflug");

    @Override
    public List<String> attackNames() {
        return this.shape == Shape.MENSCH ? MENSCH_ATTACKS : LOEWE_ATTACKS;
    }

    @Override
    public boolean forceAttack(String name) {
        if (!attackNames().contains(name)) return false;
        this.target = nearest(this.fight.participants());
        if (this.target == null) return false;
        if (this.attack != null) abort();
        this.roarTicks = 0;
        startAttack(name);
        return true;
    }

    // =====================================================================
    // Paket 2E (AR14, AR15): Angriffe
    // =====================================================================

    private double c(String key, double def) {
        return BalanceFile.d(this.shape.cfg(key), def);
    }

    /** Naechster Angriff oder null (dann weiterlaufen). */
    private String choose(double d) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return null;                  // 0.84 Labor: greift nur auf Befehl an
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<String> options = new java.util.ArrayList<>();
        if (this.shape == Shape.MENSCH) {
            if (d > c("light-range", 18)) return null;
            if (!this.crosses.active()) options.add("kreuze");
            if (this.swarm.alive() < c("plague.renew-below", 10) && this.age >= this.plagueReady) options.add("plage");
            if (hurtAllies() > 0 && this.age >= this.healReady) options.add("heilen");   // 0.65: eigene Abklingzeit
            options.add("licht");
        } else {
            double reach = c("paw-reach", 4.0) + 0.5;
            double dy = Math.abs(this.target.getLocation().getY() - this.body.getLocation().getY());
            if (this.target.getLocation().getY() - this.body.getLocation().getY() > c("unreachable-height", 2.5)) {
                return null;                                          // Ziel oben (Balkon): stuck() schickt ihn in den Sturzflug
            }
            if (d <= reach && dy <= c("unreachable-height", 2.5)) {
                options.add("tatze");
                options.add("biss");
            } else {
                if (d <= c("bolt-range", 16)) options.add("blitze");
                if (this.diveCooldown <= 0) options.add("sturzflug");
                if (options.isEmpty()) return null;
                if (r.nextDouble() > c("ranged-chance", 0.6)) return null;    // sonst lieber heranlaufen
            }
        }
        if (options.size() > 1) options.remove(this.lastAttack);
        return options.get(r.nextInt(options.size()));
    }

    private void startAttack(String name) {
        this.attack = name;
        this.lastAttack = name;
        this.attackTicks = 0;
        this.stage = 0;
        Location at = this.body.getLocation();
        switch (name) {
            case "licht" -> {
                this.figure.pose(this.shape.pose("hand_erheben"), 10, this.itemFlip);
                this.lightAt = de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()).clone();
                this.world.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 2.0f, 1.2f);
            }
            case "kreuze" -> {
                this.figure.pose(this.shape.pose("kreuze"), 10, this.itemFlip);
                this.world.playSound(at, "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.0f, 0.5f);
                this.world.playSound(at, "minecraft:entity.evoker.prepare_summon", SoundCategory.HOSTILE, 1.6f, 0.8f);
            }
            case "heilen" -> {
                this.figure.pose(this.shape.pose("heilen"), 10, this.itemFlip);
                this.world.playSound(at, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 1.6f, 1.4f);
            }
            case "plage" -> {
                this.figure.pose(this.shape.pose("plage"), 10, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.evoker.prepare_attack", SoundCategory.HOSTILE, 1.6f, 0.6f);
            }
            case "tatze" -> {
                this.figure.pose(this.shape.pose("tatze_ausholen"), 10, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 1.6f, 1.1f);
            }
            case "biss" -> {
                this.figure.pose(this.shape.pose("biss_auf"), 6, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 1.4f, 1.3f);
            }
            case "blitze" -> {
                this.figure.pose(this.shape.pose("blitz_laden"), 10, this.itemFlip);
                this.figure.eyes(true);
                this.boltHits.clear();
                dim(this.fight.participants(), 16 + (int) Math.round(c("bolt-seconds", 2.6) * 20) + 60);
                this.world.playSound(at, "minecraft:entity.ravager.stunned", SoundCategory.HOSTILE, 1.6f, 0.6f);
                this.world.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.6f, 0.6f);
            }
            case "sturzflug" -> {
                this.figure.pose(this.shape.pose("fluegel_aus"), 8, this.itemFlip);
                this.world.playSound(at, "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 2.0f, 0.7f);
            }
            default -> { }
        }
    }

    /** 0.63.1: Heuschreckenplage erst wieder ab diesem Tick. */
    private int plagueReady;
    /** 0.65: Heilen erst wieder ab diesem Tick. */
    private int healReady;

    private void endAttack(double pauseSeconds) {
        String was = this.attack;
        this.beam.hideAll();
        this.attack = null;
        this.figure.eyes(false);
        this.figure.pose(this.shape.pose("bereit"), 12, this.itemFlip);
        this.pause = (int) Math.round(c("pause-seconds", pauseSeconds) * 20);
        if ("sturzflug".equals(was)) this.diveCooldown = (int) Math.round(c("dive-cooldown-seconds", 10) * 20);
    }

    /** Laufenden Angriff sofort beenden (Testbefehl): Loewe landet. */
    private void abort() {
        if ("sturzflug".equals(this.attack)) land(this.body.getLocation());
        if ("blitze".equals(this.attack) || "sturzflug".equals(this.attack)) undim(this.fight.participants(), 20);
        this.beam.hideAll();
        this.attack = null;
        this.figure.eyes(false);
    }

    private void tickAttack(List<Player> participants) {
        switch (this.attack) {
            case "licht" -> tickLight(participants);
            case "kreuze" -> {
                if (this.attackTicks == 12) {
                    this.crosses.call(participants);
                    this.world.spawnParticle(Particle.END_ROD, this.body.getLocation().add(0, 2.4, 0), 30, 0.4, 0.8, 0.4, 0.08);
                }
                if (this.attackTicks >= 34) endAttack(3);
            }
            case "heilen" -> {
                if (this.attackTicks % 3 == 0) {
                    this.world.spawnParticle(Particle.END_ROD, this.body.getLocation().add(0, 1.3, 0), 4, 0.8, 0.4, 0.8, 0.03);
                }
                if (this.attackTicks == 14) {
                    heal();
                    this.healReady = this.age + (int) Math.round(c("heal-cooldown-seconds", 30) * 20);
                }
                if (this.attackTicks >= 40) endAttack(3);
            }
            case "plage" -> {
                if (this.attackTicks == 14) {
                    this.swarm.spawn(this.body.getLocation(), (int) Math.round(c("plague.count", 50)), this.body);
                    this.plagueReady = this.age + (int) Math.round(c("plague.cooldown-seconds", 35) * 20);
                }
                if (this.attackTicks >= 34) endAttack(3.5);
            }
            case "tatze" -> tickPaw(participants);
            case "biss" -> tickBite(participants);
            case "blitze" -> tickBolt(participants);
            case "sturzflug" -> tickDive(participants);
            default -> endAttack(2);
        }
    }

    // ----------------------------------------------------------------- Mensch: Heilen

    private record Glow(LivingEntity entity, BlockDisplay display, int[] ticks) {}

    private final List<Glow> glows = new java.util.ArrayList<>();

    private int hurtAllies() {
        int n = 0;
        for (de.patrick.forgottenruins.servant.Servant s : this.fight.allies()) {
            AttributeInstance max = s.body().getAttribute(Attribute.MAX_HEALTH);
            if (max != null && s.body().getHealth() < max.getValue() * 0.95) n++;
        }
        return n;
    }

    /** Heilt alle verbuendeten Engel; um jeden steht kurz eine helle Lichtsaeule. */
    private void heal() {
        double amount = c("heal-amount", 12);
        float w = (float) c("heal-pillar-width", 1.5), h = (float) c("heal-pillar-height", 5.5);
        int life = (int) Math.round(c("heal-pillar-seconds", 2.0) * 20);
        for (de.patrick.forgottenruins.servant.Servant s : this.fight.allies()) {
            LivingEntity e = s.body();
            AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
            if (max != null) e.setHealth(Math.min(max.getValue(), e.getHealth() + amount));
            Location at = e.getLocation();
            at.setYaw(0);
            at.setPitch(0);
            BlockDisplay d = this.world.spawn(at, BlockDisplay.class, b -> {
                b.setPersistent(false);
                b.setBlock(org.bukkit.Material.WHITE_STAINED_GLASS.createBlockData());
                b.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                b.setTeleportDuration(1);
                b.setViewRange(3f);
                b.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-0.05f, 0, -0.05f),
                        new org.joml.AxisAngle4f(), new org.joml.Vector3f(0.1f, h, 0.1f), new org.joml.AxisAngle4f()));
            });
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(5);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-w / 2, 0, -w / 2),
                    new org.joml.AxisAngle4f(), new org.joml.Vector3f(w, h, w), new org.joml.AxisAngle4f()));
            this.glows.add(new Glow(e, d, new int[]{life}));
            this.world.spawnParticle(Particle.END_ROD, at.clone().add(0, 1, 0), 25, 0.4, 1.2, 0.4, 0.05);
            this.world.spawnParticle(Particle.HEART, at.clone().add(0, 2.2, 0), 3, 0.4, 0.3, 0.4, 0);
            this.world.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.2f, 1.8f);
        }
        this.world.playSound(this.body.getLocation(), "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 2.0f, 1.2f);
    }

    private void tickGlows() {
        for (java.util.Iterator<Glow> it = this.glows.iterator(); it.hasNext(); ) {
            Glow g = it.next();
            int left = --g.ticks()[0];
            if (left <= 0 || !g.display().isValid()) {
                g.display().remove();
                it.remove();
                continue;
            }
            if (g.entity().isValid()) {
                Location at = g.entity().getLocation();
                at.setYaw(0);
                at.setPitch(0);
                g.display().teleport(at);
                if (left % 4 == 0) this.world.spawnParticle(Particle.END_ROD, at.clone().add(0, 0.5, 0), 2, 0.4, 1.5, 0.4, 0.02);
            }
            if (left == 6) {                                          // Saeule wird schmal und verschwindet
                float h = (float) c("heal-pillar-height", 5.5);
                g.display().setInterpolationDelay(0);
                g.display().setInterpolationDuration(6);
                g.display().setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0, 0, 0),
                        new org.joml.AxisAngle4f(), new org.joml.Vector3f(0.01f, h, 0.01f), new org.joml.AxisAngle4f()));
            }
        }
    }

    // ----------------------------------------------------------------- Mensch: Heiliges Licht (Platzhalter aus 2D)

    /** Heiliges Licht: Lichtkreis am Boden als Warnung, dann schlaegt ein Lichtstrahl ein. */
    private void tickLight(List<Player> participants) {
        int warn = Math.max(8, BalanceFile.i(this.shape.cfg("light-warn-ticks"), 24));
        double radius = c("light-radius", 2.2);
        if (this.lightAt == null) {
            endAttack(4);
            return;
        }
        if (this.attackTicks < warn) {
            if (this.attackTicks % 2 == 0) {
                Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 220, 110), 1.2f);
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI * 2 / 24 + this.attackTicks * 0.05;
                    this.world.spawnParticle(Particle.DUST, this.lightAt.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius),
                            1, 0, 0, 0, 0, gold);
                }
                this.world.spawnParticle(Particle.END_ROD, this.lightAt.clone().add(0, 0.2, 0), 2, radius * 0.4, 0.05, radius * 0.4, 0.02);
            }
            return;
        }
        if (this.attackTicks == warn) {
            for (double y = 0; y < 16; y += 0.4) {
                this.world.spawnParticle(Particle.END_ROD, this.lightAt.clone().add(0, y, 0), 2, 0.25, 0.05, 0.25, 0.0);
            }
            this.world.spawnParticle(Particle.FLASH, this.lightAt.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.fromRGB(255, 245, 210));
            this.world.playSound(this.lightAt, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 2.0f, 1.6f);
            this.world.playSound(this.lightAt, "minecraft:entity.evoker.cast_spell", SoundCategory.HOSTILE, 2.0f, 0.6f);
            double damage = c("light-damage", 7);
            de.patrick.forgottenruins.lab.LabZones.circle(this.body, this.lightAt, radius);             // 0.84 Labor: Lichtsaeule
            for (Player p : participants) {
                Vector to = p.getLocation().toVector().subtract(this.lightAt.toVector());
                if (Math.abs(to.getY()) > 3) continue;
                to.setY(0);
                if (to.length() <= radius) p.damage(damage, this.body);
            }
            return;
        }
        if (this.attackTicks >= warn + 12) endAttack(4);
    }

    // ----------------------------------------------------------------- Loewe: Tatze, Biss

    /** Tatzenschlag: ausholen, Schlag im Halbkreis vor ihm. */
    private void tickPaw(List<Player> participants) {
        if (this.attackTicks == 12) {
            this.figure.pose(this.shape.pose("tatze_schlag"), 4, this.itemFlip);
        } else if (this.attackTicks == 15) {
            Location c = this.body.getLocation();
            Vector fwd = forward();
            this.world.playSound(c, "minecraft:entity.ravager.attack", SoundCategory.HOSTILE, 2.0f, 0.7f);
            this.world.playSound(c, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 2.0f, 0.6f);
            this.world.spawnParticle(Particle.SWEEP_ATTACK, c.clone().add(fwd.clone().multiply(2.2)).add(0, 1.0, 0), 3, 0.8, 0.3, 0.8, 0);
            meleeHit(participants, c("paw-reach", 4.0), 0.1, c("paw-damage", 9), c("paw-knockback", 1.1));
        } else if (this.attackTicks >= 32) {
            endAttack(2.5);
        }
    }

    /** Biss: Maul weit auf, kurzer Satz nach vorn, zuschnappen. */
    private void tickBite(List<Player> participants) {
        if (this.attackTicks == 5) {
            this.body.setVelocity(forward().multiply(c("bite-lunge", 0.55)).setY(0.12));
        } else if (this.attackTicks == 10) {
            this.figure.pose(this.shape.pose("biss_zu"), 2, this.itemFlip);
            Location c = this.body.getLocation();
            this.world.playSound(c, "minecraft:entity.evoker_fangs.attack", SoundCategory.HOSTILE, 2.0f, 0.6f);
            this.world.playSound(c, "minecraft:entity.ravager.attack", SoundCategory.HOSTILE, 2.0f, 1.0f);
            this.world.spawnParticle(Particle.CRIT, c.clone().add(forward().multiply(2.6)).add(0, 1.4, 0), 14, 0.4, 0.3, 0.4, 0.2);
            meleeHit(participants, c("bite-reach", 3.8), 0.35, c("bite-damage", 10), 0.5);
        } else if (this.attackTicks >= 24) {
            endAttack(2.0);
        }
    }

    private void meleeHit(List<Player> participants, double reach, double cone, double damage, double kb) {
        Location c = this.body.getLocation();
        Vector fwd = forward();
        de.patrick.forgottenruins.lab.LabZones.cone(this.body, c, fwd, reach + 0.6, Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cone)))));   // 0.84 Labor
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, c, 0.5);
        for (Player p : participants) {
            Vector to = p.getLocation().toVector().subtract(c.toVector());
            if (Math.abs(to.getY()) > 3) continue;
            to.setY(0);
            double len = to.length();
            if (len > reach + 0.6) continue;
            if (len > 0.5 && to.clone().normalize().dot(fwd) < cone) continue;
            p.damage(damage, this.body);
            p.setVelocity(fwd.clone().multiply(kb).setY(0.4));
        }
    }

    // ----------------------------------------------------------------- Loewe: Heilige Blitze

    private final java.util.Map<java.util.UUID, Integer> boltHits = new java.util.HashMap<>();

    /** Geduckt, Augen leuchten, ein gerader Blitz auf Koerperhoehe (2 Bloecke), der Loewe dreht sich dabei langsam mit. */
    private void tickBolt(List<Player> participants) {
        int charge = 16, spew = (int) Math.round(c("bolt-seconds", 2.6) * 20);
        Vector fwd = forward();
        double scale = c("model-scale", 1.0);
        Location mouth = this.body.getLocation().add(fwd.clone().multiply(c("mouth-forward", 2.9) * scale))
                .add(0, c("bolt-height", 1.1), 0);
        if (this.attackTicks < charge) {
            if (this.attackTicks == 10) this.figure.pose(this.shape.pose("blitz_speien"), 6, this.itemFlip);
            if (this.attackTicks % 2 == 0) this.world.spawnParticle(Particle.ELECTRIC_SPARK, mouth, 10, 0.3, 0.3, 0.3, 0.2);
            if (this.attackTicks % 8 == 0) zap(mouth, 2.0f);                      // 0.63.1: Knistern beim Aufladen
            return;
        }
        if (this.attackTicks == charge) {
            this.world.playSound(mouth, "minecraft:entity.lightning_bolt.thunder", SoundCategory.HOSTILE, 1.2f, 1.4f);
            this.world.playSound(mouth, "minecraft:item.trident.thunder", SoundCategory.HOSTILE, 1.4f, 1.3f);
            this.world.playSound(mouth, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 1.8f, 0.8f);
        }
        if (this.attackTicks > charge + spew) {
            this.beam.hideAll();
            undim(participants, 30);
            endAttack(3);
            return;
        }
        if (this.target != null) faceTowards(this.target.getLocation(), (float) c("bolt-turn-deg", 2.5));   // langsam mitdrehen
        double range = c("bolt-range", 16) + 2;
        double width = c("bolt-width", 0.7);
        Vector dir = fwd.clone();
        Location p = mouth.clone();
        int interval = (int) Math.round(c("bolt-hit-interval-ticks", 10));
        double damage = c("bolt-damage", 4);
        java.util.Set<Player> hitNow = new java.util.HashSet<>();
        double length = range;
        for (double t = 0; t < range; t += 0.5) {
            p = mouth.clone().add(dir.clone().multiply(t));
            if (!p.getBlock().isPassable()) {
                length = t;
                if (this.attackTicks % 2 == 0) this.world.spawnParticle(Particle.ELECTRIC_SPARK, p, 8, 0.25, 0.25, 0.25, 0.4);
                break;
            }
            if (r(6) == 0) this.world.spawnParticle(Particle.ELECTRIC_SPARK, p, 1, 0.3, 0.3, 0.3, 0.05);
            de.patrick.forgottenruins.lab.LabZones.circle(this.body, p.clone().subtract(0, 1.0, 0), width);   // 0.84 Labor: Blitz
            for (Player pl : participants) {
                Location f = pl.getLocation();
                double dx = f.getX() - p.getX(), dz = f.getZ() - p.getZ();
                if (dx * dx + dz * dz > width * width) continue;
                if (p.getY() < f.getY() - 0.3 || p.getY() > f.getY() + 2.1) continue;
                hitNow.add(pl);
            }
        }
        for (Player pl : hitNow) {
            int last = this.boltHits.getOrDefault(pl.getUniqueId(), -1000);
            if (this.age - last < interval) continue;
            this.boltHits.put(pl.getUniqueId(), this.age);
            pl.damage(damage, this.body);
            this.world.spawnParticle(Particle.FLASH, pl.getLocation().add(0, 1, 0), 1, 0, 0, 0, 0, Color.fromRGB(220, 230, 255));
            this.world.spawnParticle(Particle.ELECTRIC_SPARK, pl.getLocation().add(0, 1, 0), 25, 0.35, 0.7, 0.35, 0.3);
            this.world.playSound(pl.getLocation(), "forgotten_ruins:boss.lightning.shock", SoundCategory.HOSTILE, 2.5f,
                    0.8f + ThreadLocalRandom.current().nextFloat() * 0.2f);   // 0.63.1: Stromschlag
        }
        // 0.63.1: echter Blitz (Zickzack mit Aesten), zuckt alle 2 Ticks in eine neue Form
        if (this.attackTicks % 2 == 0) this.beam.draw(mouth, dir, length, (float) c("bolt-thickness", 0.13));
        // 0.63.1: elektrische Klaenge – Brummen am Maul, Knistern entlang des Blitzes
        // 0.63.4: schwerer – tiefes Droehnen, maechtige Einschlaege, dazu Donner
        if ((this.attackTicks - charge) % 22 == 0) this.world.playSound(mouth, "forgotten_ruins:boss.lightning.buzz", SoundCategory.HOSTILE, 3.0f, 0.9f);
        if ((this.attackTicks - charge) % 8 == 0) zap(mouth.clone().add(dir.clone().multiply(ThreadLocalRandom.current().nextDouble() * length)), 3.0f);
        if ((this.attackTicks - charge) % 20 == 10) {
            this.world.playSound(mouth, "minecraft:entity.lightning_bolt.impact", SoundCategory.HOSTILE, 2.5f, 0.6f);
            this.world.playSound(mouth, "minecraft:entity.lightning_bolt.thunder", SoundCategory.HOSTILE, 0.8f, 1.3f);
        }

    }

    private final LightningBeam beam;

    private void zap(Location at, float volume) {
        this.world.playSound(at, "forgotten_ruins:boss.lightning.zap", SoundCategory.HOSTILE, volume,
                0.7f + ThreadLocalRandom.current().nextFloat() * 0.25f);
    }

    private static int r(int n) {
        return ThreadLocalRandom.current().nextInt(n);
    }

    /** 0.63.1: Licht wird gedimmt (Dunkelheit), damit Blitze und Sturzflug dramatischer wirken. */
    private void dim(List<Player> players, int ticks) {
        if (!BalanceFile.b(this.shape.cfg("dim-light"), true)) return;
        for (Player p : players) {
            p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS, ticks, 0, false, false, false));
        }
    }

    /** Dunkelheit klingt in {@code ticks} aus. */
    private void undim(List<Player> players, int ticks) {
        for (Player p : players) {
            var e = p.getPotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            if (e == null || e.getDuration() <= ticks) continue;
            p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS);
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS, ticks, 0, false, false, false));
        }
    }

    // ----------------------------------------------------------------- Loewe: Sturzflug

    private Vector diveDir;
    private double diveSpeed;
    private Location diveGoal;
    private int diveCooldown;
    /** 0.65: Auftritt in Phase 2 – fester Landepunkt (goldenes Viereck) statt Spieler. */
    private Location forcedGoal;
    private boolean entranceLanded;

    /**
     * 0.65 (Wunsch 9): Auftritt zu Phase 2. Der Loewe erscheint hoch ueber {@code goal}, schwebt kurz mit ausgebreiteten
     * Fluegeln und stuerzt dann auf das goldene Viereck (durch den Radleuchter hindurch).
     */
    void entranceDive(Location goal) {
        this.forcedGoal = goal.clone();
        this.entranceLanded = false;
        this.roarTicks = 0;
        this.body.setGravity(false);
        this.body.setVelocity(new Vector());
        this.body.setInvulnerable(true);                              // im Anflug nicht verwundbar
        this.attack = "sturzflug";
        this.lastAttack = "sturzflug";
        this.attackTicks = 13;
        this.stage = 2;
        this.stageTicks = 0;
        this.figure.eyes(true);
        this.figure.pose(this.shape.pose("flug_oben"), 6, this.itemFlip);
        this.world.playSound(this.body.getLocation(), "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 3.0f, 0.7f);
    }

    /** Ist der Loewe beim Auftritt gelandet? */
    boolean entranceLanded() {
        return this.entranceLanded;
    }

    /** Fuer den Auftritt: Spieler-Angriffe noch nicht auswerten (er ist unterwegs). */
    boolean entering() {
        return this.forcedGoal != null && !this.entranceLanded;
    }

    private void tickDive(List<Player> participants) {
        Location now = this.body.getLocation();
        if (this.attackTicks > 400) {                                // Sicherheitsnetz: zur Not landen
            land(now);
            endAttack(2);
            return;
        }
        switch (this.stage) {
            case 0 -> {                                               // Fluegel ausbreiten, abheben
                if (this.attackTicks == 6) this.world.playSound(now, "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 2.0f, 0.6f);
                if (this.attackTicks >= 12) {
                    this.body.setGravity(false);
                    this.figure.eyes(true);
                    dim(participants, 20 * 15);
                    this.stage = 1;
                    this.stageTicks = 0;
                }
            }
            case 1 -> {                                               // sehr hoch hinauf
                this.stageTicks++;
                double goalY = flightCeiling(now);
                Vector drift = towardsAbove(now, 0.22);
                double up = Math.max(0, Math.min(c("dive-climb", 0.55), goalY - now.getY()));
                // 0.66 (AR20): Kronleuchter, Balkone und Deko reisst er mit, an Waenden und Hauptsaeulen kommt er nicht vorbei
                Location next = now.clone().add(drift.getX(), up, drift.getZ());
                if (liftBlocked(next) && !liftBlocked(now)) {
                    Location vertical = now.clone().add(0, up, 0);
                    Location level = freeDrift(now, drift);
                    if (up > 0 && !liftBlocked(vertical)) next = vertical;
                    else {
                        next = level;
                        up = 0;                                               // nach oben geht es nicht weiter
                    }
                }
                this.body.teleport(next);
                crashThrough(now);                                    // 0.65: durch Kronleuchter hindurch
                flap();
                if (up <= 0.05 || this.stageTicks > 120) {
                    this.stage = 2;
                    this.stageTicks = 0;
                    this.world.playSound(now, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 3.0f, 0.6f);
                }
            }
            case 2 -> {                                               // ueber dem Ziel kreisen, zielen
                this.stageTicks++;
                Vector drift = towardsAbove(now, 0.35);
                if (this.forcedGoal == null) {
                    this.body.teleport(liftBlocked(now) ? now.clone().add(drift.getX(), 0, drift.getZ()) : freeDrift(now, drift));
                    crashThrough(now);
                }
                flap();
                if (this.forcedGoal != null) faceTowards(this.forcedGoal.clone().add(0, 0, 1), 12f);
                else if (this.target != null) faceTowards(this.target.getLocation(), 12f);
                if (this.stageTicks >= (this.forcedGoal != null ? c("entrance-hover-ticks", 30) : c("dive-aim-ticks", 16))) {
                    Player t = this.target;
                    Location goal = t != null ? de.patrick.forgottenruins.lab.LabZones.aim(this.body, t.getLocation().add(t.getVelocity().clone().setY(0).multiply(4))) : now.clone();
                    goal.setY(t != null ? t.getLocation().getY() : this.fight.center().getY());   // auch auf Balkone
                    if (!this.fight.contains(goal)) goal = t != null ? t.getLocation() : now.clone();
                    if (this.forcedGoal != null) goal = this.forcedGoal.clone();
                    this.diveGoal = goal;
                    this.diveDir = goal.toVector().subtract(now.toVector()).normalize();
                    this.diveSpeed = 0.8;
                    this.figure.pose(this.shape.pose("sturz"), 6, this.itemFlip);
                    this.world.playSound(now, "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 3.0f, 0.5f);
                    this.world.playSound(now, "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 2.0f, 1.0f);
                    this.stage = 3;
                    this.stageTicks = 0;
                }
            }
            case 3 -> {                                               // Sturz
                this.stageTicks++;
                this.diveSpeed = Math.min(c("dive-speed", 2.2), this.diveSpeed + 0.12);
                Vector h = this.diveDir.clone().setY(0);
                if (h.lengthSquared() > 1.0E-4) this.yaw = (float) Math.toDegrees(Math.atan2(-h.getX(), h.getZ()));
                Location next = now.clone().add(this.diveDir.clone().multiply(this.diveSpeed));
                CathedralDamage dmg = this.fight.damage();
                boolean ground = next.getY() <= this.diveGoal.getY() + 0.05;
                // Durch Seitenbalkone und Deko kracht er hindurch; Hauptsaeulen und Boden halten ihn auf
                for (int k = 0; k < 3 && !ground; k++) {
                    org.bukkit.block.Block b = next.clone().add(0, k * 0.9, 0).getBlock();
                    if (b.isPassable()) continue;
                    if (dmg != null && dmg.destroyable(b)) dmg.breakSphere(b.getLocation().add(0.5, 0.5, 0.5), 1.8, 0.6);
                    else ground = true;
                }
                crashThrough(now);
                if (this.stageTicks % 2 == 0) this.world.spawnParticle(Particle.END_ROD, now.clone().add(0, 1.5, 0), 4, 0.6, 0.6, 0.6, 0.02);
                if (ground || this.stageTicks > 80) {
                    Location hit = ground && next.getY() <= this.diveGoal.getY() + 0.05
                            ? new Location(this.world, next.getX(), this.diveGoal.getY(), next.getZ()) : now.clone();
                    if (!this.fight.contains(hit)) hit = now.clone();
                    diveImpact(hit, participants);
                    this.stage = 4;
                    this.stageTicks = 0;
                } else {
                    this.body.teleport(next);
                }
            }
            default -> {
                if (++this.stageTicks >= 22) endAttack(3);
            }
        }
    }

    /**
     * 0.66 (AR20): Stoesst der fliegende Loewe an etwas, das er nicht zerstoeren kann (Aussenwand, Hauptsaeulen,
     * Empore, Gewoelbe)? Zerstoerbares zaehlt nicht, das reisst er im Sturzflug mit.
     */
    private boolean liftBlocked(Location at) {
        CathedralDamage dmg = this.fight.damage();
        double hw = modelWidth() * 0.45, h = modelHeight();
        for (int x = (int) Math.floor(at.getX() - hw); x <= (int) Math.floor(at.getX() + hw); x++) {
            for (int z = (int) Math.floor(at.getZ() - hw); z <= (int) Math.floor(at.getZ() + hw); z++) {
                for (int y = (int) Math.floor(at.getY() + 0.1); y <= (int) Math.floor(at.getY() + h); y++) {
                    org.bukkit.block.Block b = this.world.getBlockAt(x, y, z);
                    if (b.isPassable()) continue;
                    if (dmg == null || dmg.barrier(b)) return true;
                }
            }
        }
        return false;
    }

    /** Waagrecht weiter, notfalls an der Wand entlang; geht gar nichts, bleibt er stehen. */
    private Location freeDrift(Location now, Vector drift) {
        Location[] tries = {now.clone().add(drift.getX(), 0, drift.getZ()), now.clone().add(drift.getX(), 0, 0),
                now.clone().add(0, 0, drift.getZ())};
        for (Location l : tries) if (!liftBlocked(l)) return l;
        return now.clone();
    }

    /** 0.65: Kronleuchter (und anderes Zerstoerbare) rund um den fliegenden Loewen gehen zu Bruch. */
    private void crashThrough(Location now) {
        CathedralDamage dmg = this.fight.damage();
        if (dmg == null || this.age % 2 != 0) return;
        dmg.breakSphere(now.clone().add(0, modelHeight() * 0.5, 0), c("fly-break-radius", 2.4), 0.8);
    }

    /** Hoehe, bis zu der er steigt: sehr hoch, aber unter dem Gewoelbe (Kronleuchter halten ihn nicht auf). */
    private double flightCeiling(Location at) {
        double want = this.fight.center().getY() + c("dive-height", 24);
        CathedralDamage dmg = this.fight.damage();
        for (int y = at.getBlockY() + 1; y <= (int) want + 4; y++) {
            org.bukkit.block.Block b = this.world.getBlockAt(at.getBlockX(), y, at.getBlockZ());
            if (!b.isPassable() && !(dmg != null && dmg.chandelier(b) >= 0)) {
                return Math.min(want, y - 4.5);
            }
        }
        return want;
    }

    private Vector towardsAbove(Location now, double max) {
        if (this.target == null) return new Vector();
        Vector d = de.patrick.forgottenruins.lab.LabZones.aim(this.body, this.target.getLocation()).toVector().subtract(now.toVector()).setY(0);
        double len = d.length();
        if (len < 0.1) return new Vector();
        Location next = now.clone().add(d.clone().multiply(Math.min(max, len) / len));
        if (!this.fight.contains(next)) return new Vector();
        return d.multiply(Math.min(max, len) / len);
    }

    private void flap() {
        int t = this.stageTicks + this.attackTicks;
        if (t % 7 == 0) {
            boolean up = (t / 7) % 2 == 0;
            this.figure.pose(this.shape.pose(up ? "flug_oben" : "flug_unten"), 6, this.itemFlip);
            if (up) this.world.playSound(this.body.getLocation(), "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 1.6f, 0.8f);
        }
    }

    /** Aufprall: Blitze schlagen ein, Boden bebt, Deko und Saeulen gehen teils zu Bruch, Schaden und Rueckstoss. */
    private void diveImpact(Location hit, List<Player> participants) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        land(hit);
        this.figure.pose(this.shape.pose("bruellen"), 4, this.itemFlip);
        double radius = c("dive-radius", 4.5);
        this.world.strikeLightningEffect(hit);
        int bolts = (int) Math.round(c("dive-bolts", 5));
        java.util.List<Location> strikes = new java.util.ArrayList<>();
        for (int i = 0; i < bolts; i++) {
            double a = Math.PI * 2 * i / bolts + r.nextDouble() * 0.6, d = 1.5 + r.nextDouble() * (radius - 1);
            Location l = hit.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            if (!this.fight.contains(l)) continue;
            strikes.add(l);
            this.world.strikeLightningEffect(l);
        }
        this.world.spawnParticle(Particle.EXPLOSION, hit.clone().add(0, 0.5, 0), 3, 1.2, 0.3, 1.2, 0);
        this.world.spawnParticle(Particle.BLOCK, hit.clone().add(0, 0.2, 0), 80, radius * 0.5, 0.2, radius * 0.5, 0,
                hit.clone().add(0, -0.5, 0).getBlock().getBlockData());
        this.world.playSound(hit, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 2.5f, 0.6f);
        this.world.playSound(hit, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 3.0f, 0.7f);
        for (Location st : strikes) zap(st, 3.0f);
        CathedralDamage dmg = this.fight.damage();
        if (dmg != null) {
            dmg.wobble(hit, c("dive-wobble-radius", 5.5), c("dive-wobble-height", 0.3));
            dmg.breakSphere(hit.clone().add(0, 1.5, 0), c("dive-break-radius", 4.5), 0.4);
        }
        double damage = c("dive-damage", 12), boltDamage = c("dive-bolt-damage", 4);
        de.patrick.forgottenruins.lab.LabZones.annulus(this.body, hit, radius * 0.45, radius, 60, String.format(java.util.Locale.GERMANY, "%.1f", damage * 0.6) + " (60 %)");   // 0.84.2 Labor
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, hit, radius * 0.45, 100, String.format(java.util.Locale.GERMANY, "%.1f", damage) + " (100 %)");
        for (Player p : participants) {
            Location l = p.getLocation();
            Vector to = l.toVector().subtract(hit.toVector());
            if (Math.abs(to.getY()) > 4) continue;
            to.setY(0);
            double len = to.length();
            if (len <= radius) {
                p.damage(damage * (len <= radius * 0.45 ? 1.0 : 0.6), this.body);
                Vector push = len < 0.1 ? new Vector(0.5, 0, 0) : to.normalize().multiply(1.2);
                p.setVelocity(push.setY(0.6));
            }
            for (Location s : strikes) {
                if (s.distanceSquared(l) <= 2.25) {
                    p.damage(boltDamage, this.body);
                    break;
                }
            }
        }
        this.figure.eyes(false);
        if (this.forcedGoal != null) {
            this.forcedGoal = null;
            this.entranceLanded = true;
            this.body.setInvulnerable(false);
            return;                                                   // Dunkelheit hebt der Auftritt selbst auf
        }
        undim(participants, 40);
    }

    /** Loewe wieder auf den Boden: Schwerkraft an, kein Fallschaden. */
    private void land(Location at) {
        Location l = at.clone();
        l.setYaw(this.yaw);
        this.body.teleport(l);
        this.body.setGravity(true);
        this.body.setFallDistance(0);
        this.body.setVelocity(new Vector());
    }

    // =====================================================================
    // Bewegung und Figur
    // =====================================================================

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

    /** Figur zum Koerper: Ort, Blickrichtung, Laufhaltung (Schritte haengen an der gelaufenen Strecke). */
    private void follow() {
        Location now = this.body.getLocation();
        double dx = now.getX() - this.lastPos.getX(), dz = now.getZ() - this.lastPos.getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        int a = this.shape.pose("schritt_a"), b = this.shape.pose("schritt_b");
        if (this.attack == null && this.roarTicks <= 0) {
            if (moved > 0.02) {
                this.stillTicks = 0;
                boolean walkingPose = this.figure.pose() == a || this.figure.pose() == b;
                this.stepDist += moved;
                if (!walkingPose || this.stepDist >= this.shape.stride) {
                    this.stepDist = 0;
                    this.stepToggle = !this.stepToggle;
                    int blend = (int) Math.max(6, Math.min(20, Math.round(this.shape.stride / Math.max(0.05, moved))));
                    this.figure.pose(this.stepToggle ? a : b, blend, this.itemFlip);
                    if (walkingPose && this.shape == Shape.LOEWE) {
                        this.world.playSound(now, "minecraft:entity.ravager.step", SoundCategory.HOSTILE, 0.8f, 1.1f);
                    }
                }
            } else if ((this.figure.pose() == a || this.figure.pose() == b) && ++this.stillTicks >= 4) {
                this.figure.pose(this.shape.pose("bereit"), 10, this.itemFlip);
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

    private static double horizontal(Location a, Location b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
