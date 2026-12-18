package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.servant.ServantEffects;
import de.patrick.forgottenruins.statue.StatueAbilities;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ophaniel, Waechter des Thronwagens (Phase 6.5).
 * <p>
 * Aussehen: vier (AR12, 0.62; vorher drei) ineinander verschachtelte goldene Ringe voller Augen, die sich unabhaengig
 * voneinander um vier verschiedene Achsen drehen, in der Mitte ein heller Kern aus Licht. Seit Paket 2D (AR13) ist das
 * die Engelsgestalt der Phase 3; in Phase 1 und 2 kaempft Ophaniel als Mensch bzw. Loewe ({@link OphanielForm}). Jeder Ring ist ein Item-Display mit dem Ring-Modell aus {@code tools/gen_ophaniel.py}
 * (Augen zu, offen, leuchtend); die Drehung laeuft ueber die Interpolation der Displays.
 * Koerper ist ein unsichtbarer Ghast ohne KI: wuerfelfoermige Trefferbox, schwebt ohne Schwerkraft.
 * <p>
 * Bewegung (B1, 0.13): Er fliegt hoch ueber der Arena, ausser Schwertreichweite, und haelt Abstand zu seinem Ziel.
 * Aus der Luft: Leuchtkugeln, Lichtsaeulen, Blick des Waechters, Schutzwirbel. Fuer die Bodenangriffe kommt er herunter:
 * Heilige Druckwelle (Teleport ueber das Ziel, Sturz, Welle aus dem Aufprall) und Das Rad loest sich. Danach steigt er
 * wieder auf. "Alle Augen oeffnen sich": Waehrend alle wegsehen muessen, sinkt er zu einem Spieler hinab und setzt am
 * Ende sofort einen Bodenangriff ein. Nach 5 Herzen erlittenem Schaden teleportiert er sich weg.
 * Passiv: immun gegen Wurftraenke (siehe {@link BossManager}).
 * <p>
 * Angriffe, mit den Phasen freigeschaltet:
 * <ol>
 *   <li>Leuchtkugeln, heilige Druckwelle</li>
 *   <li>+ Das Rad loest sich, Lichtsaeulen, Schutzwirbel</li>
 *   <li>+ Blick des Waechters, Alle Augen oeffnen sich</li>
 * </ol>
 */
public final class OphanielBoss implements ArenaBoss {

    // 2E (0.63): "druckwelle" (Drop) entfaellt, dafuer Free Fall; das Rad wird zum Ringwurf mit drei Ringen
    static final String LIGHT_BALLS = "leuchtkugeln", WAVE = "druckwelle", WHEEL = "ringe", PILLARS = "lichtsaeulen",
            SHIELD = "schutzwirbel", GAZE = "blick", EYES = "augen", FREE_FALL = "freier_fall";
    private static final List<String> ALL = List.of(LIGHT_BALLS, FREE_FALL, WHEEL, PILLARS, SHIELD, GAZE, EYES);
    private static final Map<String, String> DISPLAY_NAMES = Map.of(
            LIGHT_BALLS, "Leuchtkugeln", WAVE, "Heilige Druckwelle", WHEEL, "Ringwurf", PILLARS, "Lichtsäulen",
            SHIELD, "Schutzwirbel", GAZE, "Blick des Wächters", EYES, "Alle Augen öffnen sich", FREE_FALL, "Free Fall");

    /** Fassungen der Ringe (Augen zu, offen, leuchtend). */
    private static final String RING_CLOSED = "closed", RING_OPEN = "open", RING_LIT = "lit";
    /** AR12 (0.62): vier Ringe, jeder mit eigenem Modell (tools/gen_ophaniel.py, RINGS). Ring 0 ist der aeussere. */
    private static final String[] RING_NAMES = {"ring", "ring2", "ring3", "ring4"};
    private static final double[] RING_SCALE = {1.0, 0.8, 0.61, 0.43};
    /** So viele Ticks wachsen die Ringe beim Erscheinen aus dem Lichtkern (Gestaltwechsel, AR13). */
    private static final int GROW_TICKS = 24;

    private static Key ringKey(int ring, String state) {
        return Key.key("forgotten_ruins", "boss/ophaniel/" + RING_NAMES[ring] + "_" + state);
    }
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 214, 110), 1.4f);
    private static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(255, 252, 235), 1.2f);
    private static final TextColor TEXT = TextColor.color(0xFFD86E);
    /** Ghast-Trefferbox: 4 Bloecke * Faktor. */
    /** Standard, wenn balance.yml nichts sagt (hitboxes.ophaniel.body-scale). */
    private static final double HITBOX_SCALE = 1.1;
    /** Tatsaechliche Groesse des Koerpers (balance.yml, hitboxes.ophaniel.body-scale). */
    private final double hitboxScale;
    /** Alle so viele Ticks bekommen die Ringe eine neue Drehung (mit genau so langer Interpolation). */
    private static final int SPIN_INTERVAL = 4;

    private final BossFight fight;
    private final BossConfig.Ophaniel cfg;
    private final Ghast body;
    private final World world;
    private final double floor;

    // Aussehen
    private final ItemDisplay[] rings = new ItemDisplay[RING_NAMES.length];
    private ItemDisplay core;
    private final double[] diameters;
    /** AR12: keine zwei Ringe drehen um dieselbe Achse (x, z, y, Raumdiagonale). */
    private final Vector3f[] axes = {new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0),
            new Vector3f(1, 1, 1).normalize()};
    private final Quaternionf[] tilts = {new Quaternionf().rotateX(0.35f), new Quaternionf().rotateZ(1.2f).rotateY(0.6f),
            new Quaternionf().rotateX(0.4f).rotateY(1.4f).rotateZ(0.9f), new Quaternionf().rotateX(1.0f).rotateY(0.3f)};
    private final float[] axisDeg = {0, 0, 0, 0}, spinDeg = {0, 0, 0, 0};
    private final float[] axisSpeed = {3.0f, -4.0f, 5.0f, -6.0f}, spinSpeed = {2.0f, -3.0f, 4.5f, 6.0f};
    private String ringModel = RING_OPEN;
    /** AR13: Ringe wachsen beim Erscheinen aus dem Kern (0 .. GROW_TICKS). */
    private int grow;
    private boolean lit;
    /** Ring, der gerade eigene Wege geht (Rad) bzw. ausgerichtet ist (Blick), sonst -1. */
    private int aligned = -1;
    /** 2E: Ringe, die gerade geworfen sind (unsichtbar am Koerper). */
    private final boolean[] away = new boolean[RING_NAMES.length];
    private Vector alignDir;

    // Bewegung
    private Location wander;
    private int wanderTicks;
    private int teleportTicks;
    private double hover;

    // B1: Flughoehen (balance.yml, bosses.ophaniel.flight)
    /** Ringmitte ueber dem Boden in der Luft (ausser Schwertreichweite) bzw. am Boden (= hover-height). */
    /** 0.63.1: Grundhoehen; airHeight/groundHeight passen sich an, wenn das Ziel hoeher steht (Balkon). */
    private final double baseAir, baseGround;
    private double airHeight, groundHeight;
    /** Wie hoch das Ziel ueber dem Kirchenboden steht (0 = am Boden). */
    private double targetLift;
    /** 0.66 (AR20): gewaehlte Reiseflughoehe (Ringmitte) zwischen min-height und max-height. */
    private double cruise;
    /** 0.66 (AR20): Hoehe konnte zuletzt nicht erreicht werden (Hindernis darueber/darunter). */
    private boolean vBlocked;
    /** 0.66.2: Festsitzen erkennen (Ort zu Beginn des Fensters, Ticks im Fenster, blockierte Zuege, Befreiungsversuche). */
    private Location stuckRef;
    private int stuckWindow;
    private int blockedHits;
    private int freeTries;
    /** Steigen und Sinken je Tick, Sturz je Tick. */
    private final double climbRate, fallRate;
    /** So lange bleibt er nach einem Bodenangriff unten (verwundbar). */
    private final int groundLinger;
    /** Halbe Breite des Luftraums ueber dem Mittelschiff (dort stehen keine Pfeiler). */
    private final double airHalfWidth;
    /** Schaden seit dem letzten Ausweich-Teleport; ab {@link #evadeDamage} teleportiert er sich weg. */
    private double damageTaken;
    private final double evadeDamage, impactDamage;
    /** So lange haengt er ueber dem Ziel, bevor er faellt (Schatten am Boden als Warnung). */
    private final int waveWarn;
    private boolean evadePending;
    /** Ablauf eines Bodenangriffs (siehe {@link #tickWave}, {@link #tickWheel}). */
    private int stage, stageTicks;
    /** Bodenangriff direkt aus "Alle Augen" heraus (er ist schon unten). */
    private boolean fromEyes;
    private Location eyesGoal;

    // Kampf
    private int phase = 1;
    private int pauseTicks = 80;
    private int cooldown = 40;
    private String attack;
    private String lastAttack;
    private int attackTicks;
    private Player attackTarget;
    private int shieldTicks;
    private int age;
    private final List<LightBall> balls = new ArrayList<>();
    private final List<Wave> waves = new ArrayList<>();
    private final List<Pillar> pillars = new ArrayList<>();
    private final List<Wheel> thrown = new ArrayList<>();
    private Gaze gaze;
    private final Map<UUID, Integer> eyeHits = new HashMap<>();

    OphanielBoss(BossFight fight, BossConfig config, Location spot, double maxHealth, double health, String nameKey) {
        this(fight, config, spot, maxHealth, health, nameKey, 0);
    }

    /**
     * 0.65 (Wunsch 10): {@code assembleTicks} &gt; 0 = Ophaniel baut sich auf: erst erscheint langsam die helle Kugel
     * (der Kern), dann fliegen die vier Ringe aus den vier Richtungen der Kirche heran. Solange unverwundbar und ohne
     * Angriffe.
     */
    OphanielBoss(BossFight fight, BossConfig config, Location spot, double maxHealth, double health, String nameKey,
                 int assembleTicks) {
        this.fight = fight;
        this.assemble = Math.max(0, assembleTicks);
        this.assembleTotal = this.assemble;
        this.cfg = config.ophaniel;
        this.hitboxScale = Math.max(0.3, de.patrick.forgottenruins.BalanceFile.d("hitboxes.ophaniel.body-scale", HITBOX_SCALE));
        this.PILLAR_WARN = this.cfg.pillarWarnTicks();
        this.GAZE_WINDUP = this.cfg.gazeWindupTicks();
        this.EYES_WINDUP = this.cfg.eyesWindupTicks();
        this.world = spot.getWorld();
        this.floor = fight.center().getY();
        this.groundHeight = this.cfg.hoverHeight();
        this.airHeight = Math.max(this.groundHeight + 2, flight("air-height", 9.5));
        this.baseGround = this.groundHeight;
        this.baseAir = this.airHeight;
        this.climbRate = Math.max(0.02, flight("climb-speed", 0.22));
        this.fallRate = Math.max(0.1, flight("fall-speed", 1.1));
        this.groundLinger = (int) Math.round(flight("ground-seconds", 1.5) * 20);
        this.airHalfWidth = Math.max(0, flight("air-half-width", 6));
        this.evadeDamage = flight("evade-damage", 10);
        this.impactDamage = flight("impact-damage", 6);
        this.waveWarn = Math.max(4, (int) Math.round(flight("wave-warn-ticks", 16)));
        this.hover = this.airHeight;
        this.cruise = this.airHeight;
        double d = this.cfg.ringDiameter();
        this.diameters = new double[RING_NAMES.length];
        for (int i = 0; i < RING_NAMES.length; i++) this.diameters[i] = d * RING_SCALE[i];
        Location at = bodyLocation(spot.getX(), spot.getZ(), this.hover);
        this.body = this.world.spawn(at, Ghast.class, g -> {
            g.setSilent(true);
            g.setPersistent(false);
            g.setRemoveWhenFarAway(false);
            g.setInvisible(true);
            g.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
            g.setGravity(false);
            g.customName(Component.translatable(nameKey));
            g.setCustomNameVisible(false);
            g.getPersistentDataContainer().set(fight.manager().keyBoss, PersistentDataType.STRING, fight.kind().id());
            set(g, Attribute.SCALE, this.hitboxScale);
            set(g, Attribute.MAX_HEALTH, maxHealth);
            g.setHealth(Math.max(1, Math.min(maxHealth, health)));
            set(g, Attribute.ARMOR, 6.0);
            set(g, Attribute.KNOCKBACK_RESISTANCE, 1.0);
        });
        Bukkit.getMobGoals().removeAllGoals(this.body);
        this.teleportTicks = this.cfg.teleportTicks()[0];
        spawnVisuals();
        if (this.assemble > 0) {
            this.body.setInvulnerable(true);
            this.grow = GROW_TICKS;
            hideForAssembly();
        } else {
            appearEffect(center());
        }
    }

    // =====================================================================
    // 0.65: Aufbau zu Phase 3
    // =====================================================================

    private int assemble, assembleTotal;
    /** Richtungen, aus denen die Ringe kommen: Norden (Altar), Osten, Sueden (Portal), Westen. */
    private static final Vector[] FROM = {new Vector(0, 0, -1), new Vector(1, 0, 0), new Vector(0, 0, 1), new Vector(-1, 0, 0)};

    boolean assembling() {
        return this.assemble > 0;
    }

    private static double asm(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.phase3-entrance." + key, def);
    }

    private void hideForAssembly() {
        Matrix4f zero = new Matrix4f().scale(0.001f);
        for (ItemDisplay d : this.rings) if (d != null) d.setTransformationMatrix(zero);
        if (this.core != null) {
            this.core.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.001f), new AxisAngle4f()));
            this.core.setBrightness(new Display.Brightness(15, 15));
        }
    }

    /** 0.65.2: Platz des Rings in der Ankunftsreihenfolge (0 = kleinster Ring kommt zuerst). */
    private int arrivalRank(int i) {
        int r = 0;
        for (int j = 0; j < this.diameters.length; j++) {
            if (this.diameters[j] < this.diameters[i] || (this.diameters[j] == this.diameters[i] && j < i)) r++;
        }
        return r;
    }

    private static float ease(double f) {
        f = Math.max(0, Math.min(1, f));
        return (float) (f * f * (3 - 2 * f));
    }

    /** Ein Tick des Aufbaus: Kern waechst und leuchtet auf, dann fliegen die Ringe nacheinander heran. */
    private void tickAssembly() {
        int e = this.assembleTotal - this.assemble;
        int coreTicks = (int) Math.round(asm("core-seconds", 5) * 20);
        int gap = (int) Math.round(asm("ring-gap-seconds", 2) * 20);
        int fly = (int) Math.round(asm("ring-fly-seconds", 3) * 20);
        double dist = asm("ring-distance", 26);
        Location c = center();
        // Kern: langsam aus dem Nichts, pulsierend
        float cf = ease((double) e / Math.max(1, coreTicks));
        float pulse = 1f + 0.08f * (float) Math.sin(e * 0.25);
        if (this.core != null) {
            this.core.setInterpolationDelay(0);
            this.core.setInterpolationDuration(2);
            this.core.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.3f * cf * pulse), new AxisAngle4f()));
        }
        if (e % 3 == 0) {
            this.world.spawnParticle(Particle.END_ROD, c, (int) (2 + 6 * cf), 0.4 + cf, 0.4 + cf, 0.4 + cf, 0.01);
            this.world.spawnParticle(Particle.DUST, c, 4, 0.6, 0.6, 0.6, 0, GOLD);
        }
        if (e == 0) {
            this.world.playSound(c, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 3.0f, 0.5f);
            this.world.playSound(c, "minecraft:block.portal.ambient", SoundCategory.HOSTILE, 1.5f, 1.6f);
        }
        if (e == coreTicks) {
            this.world.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.fromRGB(255, 245, 215));
            this.world.playSound(c, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 3.0f, 0.6f);
        }
        // Ringe: drehen sich schon beim Anflug
        for (int i = 0; i < this.rings.length; i++) {
            this.axisDeg[i] += this.axisSpeed[i];
            this.spinDeg[i] += this.spinSpeed[i] * 2;
            ItemDisplay d = this.rings[i];
            if (d == null || !d.isValid()) continue;
            int rank = arrivalRank(i);                                 // 0.65.2: kleinster Ring zuerst, groesster zuletzt
            int start = coreTicks + rank * gap;
            if (e < start) continue;
            float f = ease((double) (e - start) / Math.max(1, fly));
            Vector off = FROM[rank].clone().multiply(dist * (1 - f));
            Location from = c.clone().add(off);
            if (e == start) {
                this.world.spawnParticle(Particle.FLASH, from, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
                this.world.spawnParticle(Particle.END_ROD, from, 30, 1.0, 1.0, 1.0, 0.05);
                this.world.playSound(from, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 3.0f, 1.1f - 0.2f * rank);
                this.world.playSound(from, "minecraft:entity.allay.ambient_without_item", SoundCategory.HOSTILE, 2.0f, 0.5f);
            }
            if (f < 1 && e % 2 == 0) this.world.spawnParticle(Particle.END_ROD, from, 3, 0.6, 0.6, 0.6, 0.01);
            if (e - start == fly) {
                this.world.spawnParticle(Particle.END_ROD, c, 40, 1.2, 1.2, 1.2, 0.08);
                this.world.playSound(c, "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.5f, 0.6f + 0.15f * i);
            }
            Quaternionf q = new Quaternionf().rotationAxis((float) Math.toRadians(this.axisDeg[i]), this.axes[i])
                    .mul(this.tilts[i]).rotateY((float) Math.toRadians(this.spinDeg[i]));
            // 0.65.1: von klein nach gross, waehrend sie heranfliegen
            float scale = (float) (this.diameters[i] / 2.0) * (float) (asm("ring-start-scale", 1.0) + (1 - asm("ring-start-scale", 1.0)) * f);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(1);
            d.setTransformationMatrix(new Matrix4f().translate((float) off.getX(), (float) off.getY(), (float) off.getZ()).rotate(q).scale(scale));
        }
        syncVisuals();
        if (--this.assemble <= 0) {
            this.body.setInvulnerable(false);
            this.core.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.3f), new AxisAngle4f()));
            appearEffect(c);
            this.world.playSound(c, "minecraft:item.totem.use", SoundCategory.HOSTILE, 1.5f, 0.7f);
            this.cooldown = Math.max(this.cooldown, 40);
            updateRings(2);
        }
    }

    private static double flight(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.flight." + key, def);
    }

    private static void set(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** Trefferbox so, dass die Ringmitte {@code height} ueber dem Boden schwebt. */
    private Location bodyLocation(double x, double z, double height) {
        double cube = 4.0 * this.hitboxScale;
        return new Location(this.world, x, this.floor + height - cube / 2, z);
    }

    /** Mitte der Ringe. */
    Location center() {
        return this.body.getLocation().add(0, 2.0 * this.hitboxScale, 0);
    }

    // =====================================================================
    // Aussehen
    // =====================================================================

    private void spawnVisuals() {
        Location c = displayLocation();
        for (int i = 0; i < this.rings.length; i++) this.rings[i] = itemDisplay(c, ringKey(i, RING_OPEN), false, Display.Billboard.FIXED);
        this.core = itemDisplay(c, StatueAbilities.LIGHT_BALL_MODEL, true, Display.Billboard.CENTER);
        this.core.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.3f), new AxisAngle4f()));
        updateRings(0);
    }

    private ItemDisplay itemDisplay(Location at, Key model, boolean bright, Display.Billboard billboard) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(billboard);
            e.setTeleportDuration(2);
            e.setViewRange(3.0f);
            if (bright) e.setBrightness(new Display.Brightness(15, 15));
        });
    }

    private Location displayLocation() {
        Location c = center();
        c.setYaw(0);
        c.setPitch(0);
        return c;
    }

    /** Ringe drehen: jede Achse und Eigendrehung mit eigener Geschwindigkeit (im Schutzwirbel viermal so schnell). */
    private void updateRings(int interp) {
        float speed = this.shieldTicks > 0 ? 4f : (this.attack != null && this.attack.equals(EYES) && this.attackTicks < 24 ? 2.5f : 1f);
        speed *= 1f + 0.2f * (this.phase - 1);
        float growth = this.grow >= GROW_TICKS ? 1f : (float) this.grow / GROW_TICKS;
        growth = growth * growth * (3 - 2 * growth);
        for (int i = 0; i < this.rings.length; i++) {
            this.axisDeg[i] += this.axisSpeed[i] * speed * SPIN_INTERVAL;
            this.spinDeg[i] += this.spinSpeed[i] * speed * SPIN_INTERVAL;
            ItemDisplay d = this.rings[i];
            if (d == null || !d.isValid() || this.away[i]) continue;   // 0.63.1: geworfene Ringe bleiben am Koerper unsichtbar
            float scale = (float) (this.diameters[i] / 2.0) * growth;
            Quaternionf q;
            if (i == this.aligned && this.alignDir != null) {
                // Ringflaeche (Normale = lokale y-Achse) zeigt in Blickrichtung, Augen rollen weiter
                q = new Quaternionf().rotationTo(0, 1, 0, (float) this.alignDir.getX(), (float) this.alignDir.getY(), (float) this.alignDir.getZ())
                        .rotateY((float) Math.toRadians(this.spinDeg[i]));
            } else {
                q = new Quaternionf().rotationAxis((float) Math.toRadians(this.axisDeg[i]), this.axes[i])
                        .mul(this.tilts[i]).rotateY((float) Math.toRadians(this.spinDeg[i]));
            }
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(interp);
            d.setTransformationMatrix(new Matrix4f().rotate(q).scale(scale));
        }
    }

    private void setRingModel(String state, boolean bright) {
        if (state.equals(this.ringModel) && bright == this.lit) return;
        this.ringModel = state;
        this.lit = bright;
        for (int i = 0; i < this.rings.length; i++) {
            ItemDisplay d = this.rings[i];
            if (d == null || this.away[i]) continue;
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, ringKey(i, state));
            d.setItemStack(stack);
            d.setBrightness(bright ? new Display.Brightness(15, 15) : null);
        }
    }

    /** Geworfener Ring ist zurueck: wieder am Koerper zeigen. */
    private void ringBack(int i) {
        this.away[i] = false;
        ItemDisplay d = this.rings[i];
        if (d == null || !d.isValid()) return;
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, ringKey(i, this.ringModel));
        d.setItemStack(stack);
        d.setBrightness(this.lit ? new Display.Brightness(15, 15) : null);
    }

    /**
     * 0.63.1: Steht das Ziel erhoeht (Balkon, Seitenbalkon), fliegt Ophaniel hoeher, damit er nicht unter dem Spieler
     * schwebt; die "Bodenhoehe" fuer den Ringwurf liegt dann auf Hoehe des Spielers. Unter dem Gewoelbe bleibt Platz.
     */
    private void adaptHeight(Player target) {
        if (target != null && (this.attack == null || this.age % 10 == 0)) {
            double lift = target.getLocation().getY() - this.floor;
            if (!((org.bukkit.entity.Entity) target).isOnGround()) lift = Math.min(lift, this.targetLift + 0.5);  // Spruenge ignorieren
            this.targetLift = lift > flight("raised-min", 2.5) ? lift : 0;
        }
        double ground = this.baseGround + this.targetLift;
        double air = Math.max(this.cruise, this.targetLift + flight("raised-above", 4.5));
        if (this.age % 10 == 0 || this.ceiling < 0) {
            // ueber einem erhoehten Ziel zaehlt der Platz ueber dem Spieler (sonst bliebe er unter einer Plattform haengen)
            this.ceiling = this.targetLift > 0 && target != null ? ceilingAbove(target.getLocation()) : ceilingAbove(center());
        }
        double room = this.ceiling - (this.diameters[0] / 2.0 + 1.0);
        this.airHeight = Math.max(flight("min-height", 4), Math.min(air, room));
        this.groundHeight = Math.min(ground, this.airHeight - 0.5);
    }

    private double ceiling = -1;

    /** Hoehe der Decke ueber Ophaniel (ueber dem Kirchenboden). */
    private double ceilingAbove(Location c) {
        for (int dy = 0; dy < 40; dy++) {
            int y = (int) Math.floor(this.floor) + 2 + dy;
            if (y <= c.getBlockY()) continue;
            if (!this.world.getBlockAt(c.getBlockX(), y, c.getBlockZ()).isPassable()) return y - this.floor;
        }
        return 40;
    }

    private void syncVisuals() {
        Location c = displayLocation();
        for (ItemDisplay d : this.rings) if (d != null) d.teleport(c);
        if (this.core != null) this.core.teleport(c);
    }

    private void appearEffect(Location at) {
        this.world.spawnParticle(Particle.END_ROD, at, 80, 1.5, 1.5, 1.5, 0.08);
        this.world.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        this.world.playSound(at, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 2.0f, 0.6f);
        this.world.playSound(at, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 2.0f, 0.5f);
    }

    // =====================================================================
    // TP9 (0.67): Ophaniels Tod
    // =====================================================================
    //
    // Ablauf (Patrick, 24.11./04.12.): nach dem letzten Treffer teleportiert er sich aufs goldene Viereck; 1. die Ringe
    // drehen sich immer schneller und wirbeln wild herum · 2. er wird heller und heller · 3. Sonnenstrahlen brechen aus
    // ihm heraus · 4. er leuchtet sehr hell und implodiert (Sog, dann Druckwelle: zerstoert Einrichtung, stoesst Spieler
    // weg, macht keinen Schaden) · 5. der grosse aeussere Ring faellt herab und bleibt senkrecht im Boden stecken – er ist
    // die Beutetruhe ({@link BossRemnants}). Dauer etwa 14 s (balance.yml bosses.ophaniel.death.*).

    /** 0 = lebt, sonst Ticks seit Beginn des Todes + 1. */
    private int dying;
    private Location deathSpot, deathBody;
    private final List<BlockDisplay> rays = new ArrayList<>();
    private final List<Vector> rayDirs = new ArrayList<>();
    private ItemDisplay fallingRing;
    private final Set<UUID> flung = new HashSet<>();
    /** 0.67.1: was der Sog noch verschlingt (Hauptsaeulen, Gewoelbe, Vierungsturm, Dach), Nahes zuerst. */
    private List<org.bukkit.block.Block> rip;
    private int ripIndex;
    private final List<BlockDisplay> sucked = new ArrayList<>();
    private int flingTicks;
    private int tSpin, tGlow, tRays, tImplode, tBlast, tLand, tEnd;
    private double fallFrom;

    private static double death(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.death." + key, def);
    }

    static boolean deathEnabled() {
        return de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.death.enabled", true);
    }

    boolean dying() {
        return this.dying > 0;
    }

    /** Lage des stehenden Rings (Mitte) – gleich fuer die Animation und die Beutetruhe. */
    static Location ringRestCenter(Location gold, double diameter) {
        double sink = death("ring-sink", 0.7) + craterSink();
        return gold.clone().add(0, diameter / 2.0 - sink, 0);
    }

    /** 0.67.1: so tief liegt der Kratergrund unter dem Kirchenboden (dort steckt der Ring). */
    static double craterSink() {
        return death("crater-radius", 3) > 0 ? death("crater-sink", 1.0) : 0;
    }

    /** Senkrechter Ring, Ringflaeche quer zum Mittelschiff (man sieht ihn vom Hauptportal aus von vorn). */
    static Matrix4f ringRestMatrix(double diameter, float extraYaw) {
        return new Matrix4f().rotateY(extraYaw).rotateX((float) (Math.PI / 2)).scale((float) (diameter / 2.0));
    }

    /** {@code lit}: leuchtend (im Fall), sonst mit geschlossenen Augen (steckt im Boden). */
    static Key bigRingModel(boolean lit) {
        return ringKey(0, lit ? RING_LIT : RING_CLOSED);
    }

    double bigRingDiameter() {
        return this.diameters[0];
    }

    /** Letzter Treffer: Angriffe abbrechen, unverwundbar, Teleport ueber das goldene Viereck, Ablauf starten. */
    void startDeath(Location gold, List<Player> players) {
        if (this.dying > 0) return;
        this.dying = 1;
        this.deathSpot = gold.clone();
        // laufende Angriffe und Effekte weg
        this.attack = null;
        this.attackTarget = null;
        this.shieldTicks = 0;
        this.aligned = -1;
        this.alignDir = null;
        this.evadePending = false;
        for (LightBall b : this.balls) b.display.remove();
        for (Pillar p : this.pillars) if (p.display != null) p.display.remove();
        for (Wheel w : this.thrown) w.display.remove();
        if (this.gaze != null && this.gaze.beam != null) this.gaze.beam.remove();
        this.balls.clear();
        this.pillars.clear();
        this.waves.clear();
        this.thrown.clear();
        this.gaze = null;
        for (int i = 0; i < this.away.length; i++) if (this.away[i]) ringBack(i);
        this.grow = GROW_TICKS;
        setRingModel(RING_OPEN, false);
        this.body.setInvulnerable(true);
        // Zeiten
        this.tSpin = Math.max(20, (int) Math.round(death("spin-seconds", 4.5) * 20));
        this.tGlow = this.tSpin + Math.max(20, (int) Math.round(death("glow-seconds", 3.5) * 20));
        this.tRays = this.tSpin + (this.tGlow - this.tSpin) / 2;
        this.tImplode = this.tGlow;
        this.tBlast = this.tImplode + Math.max(10, (int) Math.round(death("implode-seconds", 4) * 20));
        this.tLand = this.tBlast + Math.max(10, (int) Math.round(death("fall-seconds", 1.5) * 20));
        this.tEnd = this.tLand + Math.max(10, (int) Math.round(death("linger-seconds", 2) * 20));
        // Teleport: Lichtblitz am alten Ort, Erscheinen ueber dem goldenen Viereck
        Location old = center();
        this.world.spawnParticle(Particle.END_ROD, old, 90, 1.5, 1.5, 1.5, 0.12);
        this.world.spawnParticle(Particle.FLASH, old, 1, 0, 0, 0, 0, Color.WHITE);
        this.world.playSound(old, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 2.5f, 0.5f);
        this.deathBody = bodyLocation(gold.getX(), gold.getZ(), death("height", 7.5));
        this.body.teleport(this.deathBody);
        syncVisuals();
        appearEffect(center());
        this.world.playSound(center(), "minecraft:block.bell.resonate", SoundCategory.HOSTILE, 3.0f, 0.5f);
        darkenAll(players, this.tBlast + 10);
        CathedralDamage dmg = this.fight.damage();
        if (dmg != null) dmg.quiet(true);                                // Einstuerze waehrend des Todes ohne Schaden
    }

    private void darkenAll(List<Player> players, int ticks) {
        for (Player p : players) {
            p.removePotionEffect(PotionEffectType.DARKNESS);
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0, false, false, false));
        }
    }

    private static float smooth(double f) {
        f = Math.max(0, Math.min(1, f));
        return (float) (f * f * (3 - 2 * f));
    }

    private void tickDeath(List<Player> players) {
        int t = this.dying++;
        if (this.deathBody != null && this.body.getLocation().distanceSquared(this.deathBody) > 0.01) this.body.teleport(this.deathBody);
        Location c = center();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        tickFlung();

        if (t < this.tBlast) {
            // 1. Wirbeln: immer schneller, die Achsen kippen immer wilder
            double f = Math.min(1.0, (double) t / this.tImplode);
            float speed = (float) (1 + death("spin-max", 14) * f * f);
            float wild = (float) (death("wild", 0.35) * f);
            float shrink = t < this.tImplode ? 1f : 1f - smooth((double) (t - this.tImplode) / (this.tBlast - this.tImplode));
            if (t % 2 == 0) deathRings(speed, wild, shrink, r);
            // 2. heller und heller
            if (t == this.tSpin) {
                setRingModel(RING_LIT, true);
                this.world.playSound(c, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 3.0f, 0.6f);
            }
            if (this.core != null) {
                float cs = t < this.tSpin ? 1.3f
                        : t < this.tImplode ? 1.3f + (float) (death("core-max", 4.0) - 1.3) * smooth((double) (t - this.tSpin) / (this.tImplode - this.tSpin))
                        : (float) death("core-max", 4.0) * Math.max(0.05f, shrink);
                this.core.setInterpolationDelay(0);
                this.core.setInterpolationDuration(2);
                this.core.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(cs), new AxisAngle4f()));
            }
            // Partikel und Klang
            int amount = 2 + (int) (f * 14);
            this.world.spawnParticle(Particle.END_ROD, c, amount, this.diameters[0] / 3, this.diameters[0] / 3, this.diameters[0] / 3, 0.02 + f * 0.12);
            if (t % 3 == 0) this.world.spawnParticle(Particle.DUST, c, 4 + (int) (f * 10), this.diameters[0] / 2.5,
                    this.diameters[0] / 2.5, this.diameters[0] / 2.5, 0, GOLD);
            if (t < this.tImplode && t % 10 == 0) {
                float pitch = (float) (0.5 + 1.5 * f);
                this.world.playSound(c, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 3.0f, pitch);
                this.world.playSound(c, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 2.5f, pitch);
                if (t >= this.tSpin) this.world.playSound(c, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 2.5f, pitch);
            }
            // 3. Sonnenstrahlen
            if (t == this.tRays) spawnRays(c, r);
            if (!this.rays.isEmpty()) updateRays(c, t);
            // 4a. Sog
            if (t == this.tImplode) {
                this.world.playSound(c, "minecraft:entity.warden.sonic_charge", SoundCategory.HOSTILE, 4.0f, 0.8f);
                this.world.playSound(c, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 4.0f, 0.5f);
                this.world.playSound(c, "minecraft:block.portal.trigger", SoundCategory.HOSTILE, 2.0f, 1.6f);
                CathedralDamage dmg = this.fight.damage();
                if (dmg != null && CathedralDamage.enabled() && de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.death.rip.enabled", true)) {
                    this.rip = dmg.deathCells(c, this.deathSpot.getX(), this.deathSpot.getZ(), death("rip.roof-radius", 14),
                            (int) Math.round(death("rip.roof-from", 36)));
                    this.ripIndex = 0;
                }
            }
            if (t >= this.tImplode) ripStep(c, t, r);
            if (t >= this.tImplode) suck(c, players, r);
            return;
        }

        if (t == this.tBlast) blast(c, players);

        // 5. der grosse Ring faellt und bleibt stecken
        if (this.fallingRing != null && this.fallingRing.isValid() && t <= this.tLand) {
            double e = (double) (t - this.tBlast) / (this.tLand - this.tBlast);
            double d = this.diameters[0];
            Location rest = ringRestCenter(this.deathSpot, d);
            double y = this.fallFrom + (rest.getY() - this.fallFrom) * e * e;
            Location at = rest.clone();
            at.setY(y);
            at.setYaw(0);
            at.setPitch(0);
            this.fallingRing.teleport(at);
            float turn = (float) (Math.PI * 2 * death("fall-turns", 3) * (1 - e) * (1 - e));
            this.fallingRing.setInterpolationDelay(0);
            this.fallingRing.setInterpolationDuration(1);
            this.fallingRing.setTransformationMatrix(ringRestMatrix(d, turn));
            if (t % 2 == 0) this.world.spawnParticle(Particle.END_ROD, at, 6, d / 3, d / 3, d / 3, 0.02);
            if (t == this.tLand) land(rest);
        }
        if (t >= this.tEnd) {
            this.dying = 0;                                                   // fertig: BossFight setzt die Beutetruhe
            this.fight.ophanielDied(this.deathSpot);
        }
    }

    /**
     * 0.67.1: Sog verschlingt Hauptsaeulen, Gewoelbe, Vierungsturm und Dach – je Tick ein Teil, Nahes zuerst; ein Teil der
     * Bloecke fliegt sichtbar in den Kern.
     */
    private void ripStep(Location c, int t, ThreadLocalRandom r) {
        for (java.util.Iterator<BlockDisplay> it = this.sucked.iterator(); it.hasNext(); ) {
            BlockDisplay b = it.next();
            if (!b.isValid()) it.remove();
        }
        if (this.rip == null) return;
        CathedralDamage dmg = this.fight.damage();
        if (dmg == null) return;
        int left = Math.max(1, this.tBlast - t);
        int total = this.rip.size() - this.ripIndex;
        if (total <= 0) return;
        // erst langsam, dann immer schneller
        double f = (double) (t - this.tImplode) / Math.max(1, this.tBlast - this.tImplode);
        int n = (int) Math.ceil(total / (double) left * (0.4 + 1.6 * f));
        int maxShown = (int) death("rip.shown", 260);
        double showChance = Math.min(1.0, death("rip.shown-share", 0.12) * 3000.0 / Math.max(500, this.rip.size()));
        int broke = 0;
        for (int i = 0; i < n && this.ripIndex < this.rip.size(); i++) {
            org.bukkit.block.Block b = this.rip.get(this.ripIndex++);
            org.bukkit.block.data.BlockData data = b.getBlockData();
            if (!dmg.forceBreak(b)) continue;
            broke++;
            if (this.sucked.size() < maxShown && r.nextDouble() < showChance) flyIn(b, data, c, r);
        }
        if (broke > 0 && t % 6 == 0) {
            this.world.playSound(c, "minecraft:block.deepslate.break", SoundCategory.BLOCKS, 4.0f, 0.5f + (float) f * 0.3f);
            this.world.playSound(c, "minecraft:block.stone.break", SoundCategory.BLOCKS, 4.0f, 0.5f);
        }
        if (broke > 0 && t % 14 == 0) this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 3.0f, 0.5f);
    }

    /** Ein abgerissener Block fliegt drehend und schrumpfend in den Kern. */
    private void flyIn(org.bukkit.block.Block b, org.bukkit.block.data.BlockData data, Location core, ThreadLocalRandom r) {
        Location at = b.getLocation();
        Vector to = core.toVector().subtract(at.toVector().add(new Vector(0.5, 0.5, 0.5)));
        double dist = to.length();
        int ticks = (int) Math.max(6, Math.min(26, dist / 2.2));
        BlockDisplay d = this.world.spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(data);
            e.setViewRange(3.0f);
        });
        this.sucked.add(d);
        float spin = (float) ((r.nextDouble() - 0.5) * 6);
        Vector3f off = new Vector3f((float) to.getX() + 0.4f, (float) to.getY() + 0.4f, (float) to.getZ() + 0.4f);
        Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(new Transformation(off, new AxisAngle4f(spin, 1, 1, 0), new Vector3f(0.15f), new AxisAngle4f()));
        }, 2L);
        Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), d::remove, ticks + 3L);
    }

    /** Ringe im Todeswirbel: schneller, Achsen kippen zufaellig, beim Sog schrumpfen sie in den Kern. */
    private void deathRings(float speed, float wild, float shrink, ThreadLocalRandom r) {
        for (int i = 0; i < this.rings.length; i++) {
            this.axisDeg[i] += this.axisSpeed[i] * speed * 2;
            this.spinDeg[i] += this.spinSpeed[i] * speed * 2;
            if (wild > 0) {
                this.tilts[i].rotateX((float) ((r.nextDouble() - 0.5) * wild)).rotateZ((float) ((r.nextDouble() - 0.5) * wild));
            }
            ItemDisplay d = this.rings[i];
            if (d == null || !d.isValid()) continue;
            float scale = (float) (this.diameters[i] / 2.0) * shrink;
            Quaternionf q = new Quaternionf().rotationAxis((float) Math.toRadians(this.axisDeg[i]), this.axes[i])
                    .mul(this.tilts[i]).rotateY((float) Math.toRadians(this.spinDeg[i]));
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(2);
            d.setTransformationMatrix(new Matrix4f().rotate(q).scale(Math.max(0.001f, scale)));
        }
    }

    private void spawnRays(Location c, ThreadLocalRandom r) {
        int n = Math.max(4, (int) death("rays", 18));
        Location at = c.clone();
        at.setYaw(0);
        at.setPitch(0);
        for (int i = 0; i < n; i++) {
            // gleichmaessig ueber die Kugel (goldener Winkel), leicht verrauscht
            double y = 1 - 2 * (i + 0.5) / n;
            double rad = Math.sqrt(1 - y * y);
            double phi = i * 2.399963 + r.nextDouble() * 0.3;
            Vector dir = new Vector(Math.cos(phi) * rad, y * 0.8, Math.sin(phi) * rad).normalize();
            this.rayDirs.add(dir);
            boolean gold = i % 2 == 0;
            this.rays.add(this.world.spawn(at, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock((gold ? Material.YELLOW_STAINED_GLASS : Material.WHITE_STAINED_GLASS).createBlockData());
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(3.0f);
                e.setTransformationMatrix(rayMatrix(dir, 0.01f, 0f));
            }));
        }
        this.world.playSound(c, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 4.0f, 1.4f);
        this.world.playSound(c, "minecraft:item.trident.thunder", SoundCategory.HOSTILE, 2.0f, 1.8f);
        this.world.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.fromRGB(255, 230, 160));
    }

    /** Schmaler Balken vom Kern in Richtung {@code dir}, Laenge {@code len}, um seine Achse gedreht. */
    private static Matrix4f rayMatrix(Vector dir, float len, float roll) {
        float w = (float) death("ray-width", 0.22);
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) dir.getX(), (float) dir.getY(), (float) dir.getZ()).rotateY(roll);
        return new Matrix4f().rotate(q).translate(-w / 2, 0.6f, -w / 2).scale(w, Math.max(0.01f, len), w);
    }

    private void updateRays(Location c, int t) {
        Location at = c.clone();
        at.setYaw(0);
        at.setPitch(0);
        double max = death("ray-length", 16);
        float len;
        if (t < this.tImplode) len = (float) (max * smooth((double) (t - this.tRays) / Math.max(1, this.tImplode - this.tRays)));
        else len = (float) (max * (1 - smooth((double) (t - this.tImplode) / Math.max(1, this.tBlast - this.tImplode))));
        float roll = t * 0.05f;
        for (int i = 0; i < this.rays.size(); i++) {
            BlockDisplay b = this.rays.get(i);
            if (!b.isValid()) continue;
            if (t % 4 == 0) b.teleport(at);
            // Strahlen drehen langsam um den Kern
            Vector dir = this.rayDirs.get(i).clone().rotateAroundY(t * 0.01);
            float flicker = 0.9f + 0.1f * (float) Math.sin(t * 0.7 + i);
            b.setInterpolationDelay(0);
            b.setInterpolationDuration(2);
            b.setTransformationMatrix(rayMatrix(dir, len * flicker, roll));
        }
    }

    /** Sog: Licht und Spieler werden zur Mitte gezogen. */
    private void suck(Location c, List<Player> players, ThreadLocalRandom r) {
        double radius = death("suck-radius", 22);
        for (int k = 0; k < 24; k++) {
            Vector off = new Vector(r.nextDouble() - 0.5, (r.nextDouble() - 0.5) * 0.7, r.nextDouble() - 0.5).normalize()
                    .multiply(4 + r.nextDouble() * (radius * 0.6));
            Location from = c.clone().add(off);
            Vector v = off.clone().multiply(-1).normalize();
            this.world.spawnParticle(k % 3 == 0 ? Particle.ELECTRIC_SPARK : Particle.END_ROD, from, 0, v.getX(), v.getY(), v.getZ(),
                    0.6 + r.nextDouble() * 0.6);
        }
        double pull = death("suck-strength", 0.11);
        for (Player p : players) {
            if (p.getWorld() != this.world) continue;
            Vector to = c.toVector().subtract(p.getLocation().toVector());
            double dist = to.length();
            if (dist > radius || dist < 2.5) continue;
            Vector add = to.normalize().multiply(pull * (1 - dist / radius) + 0.03);
            add.setY(Math.max(-0.05, Math.min(0.08, add.getY())));
            p.setVelocity(p.getVelocity().add(add));
            p.setFallDistance(0f);
        }
    }

    /** Druckwelle: Licht, Knall, Einrichtung zerstoert, Spieler weggestossen (kein Schaden). */
    private void blast(Location c, List<Player> players) {
        for (BlockDisplay b : this.rays) b.remove();
        this.rays.clear();
        for (ItemDisplay d : this.rings) if (d != null) d.setTransformationMatrix(new Matrix4f().scale(0.001f));
        if (this.core != null) this.core.setTransformationMatrix(new Matrix4f().scale(0.001f));
        this.world.spawnParticle(Particle.FLASH, c, 3, 0.5, 0.5, 0.5, 0, Color.WHITE);
        this.world.spawnParticle(Particle.EXPLOSION_EMITTER, c, 2, 1, 1, 1, 0);
        this.world.spawnParticle(Particle.END_ROD, c, 500, 1, 1, 1, 0.9);
        this.world.spawnParticle(Particle.FIREWORK, c, 200, 1, 1, 1, 0.6);
        this.world.spawnParticle(Particle.DUST, c, 200, 6, 4, 6, 0, GOLD);
        this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 5.0f, 0.6f);
        this.world.playSound(c, "minecraft:entity.lightning_bolt.thunder", SoundCategory.HOSTILE, 5.0f, 0.7f);
        this.world.playSound(c, "minecraft:item.totem.use", SoundCategory.HOSTILE, 3.0f, 0.7f);
        this.world.playSound(c, "minecraft:block.bell.use", SoundCategory.HOSTILE, 4.0f, 0.5f);
        if (de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.death.pillar.enabled", true)) lightPillar();
        // Spieler: Dunkelheit weg, weggestossen, kein Fallschaden
        double radius = death("blast-radius", 20), push = death("blast-push", 1.8);
        for (Player p : players) {
            p.removePotionEffect(PotionEffectType.DARKNESS);
            if (p.getWorld() != this.world) continue;
            Vector away = p.getLocation().toVector().subtract(c.toVector());
            double dist = away.length();
            if (dist > Math.max(radius, death("rubble.scatter-radius", 21) + 2)) continue;
            away.setY(0);
            if (away.lengthSquared() < 1.0E-4) away = new Vector(0, 0, 1);
            // 0.67.3: so weit, dass man ausserhalb des Schutthaufens landet (in der Luft etwa 10 x Startgeschwindigkeit)
            double target = death("rubble.scatter-radius", 21) + death("blast-overshoot", 8);
            double hor = Math.max(push * 0.6, Math.min(death("blast-max-speed", 5.0), (target - away.length()) / 9.0));
            Vector v = away.normalize().multiply(hor);
            v.setY(death("blast-lift", 1.2));
            p.setVelocity(v);
            p.setFallDistance(0f);
            this.flung.add(p.getUniqueId());
        }
        this.flingTicks = 100;
        // Einrichtung
        CathedralDamage dmg = this.fight.damage();
        if (dmg != null) {
            dmg.breakSphere(c, death("break-radius-core", 7), 0.55);
            Location ground = this.deathSpot.clone().add(0, 2, 0);
            dmg.breakSphere(ground, death("break-radius-ground", 11), 0.45);
            dmg.wobble(this.deathSpot, death("wobble-radius", 12), 0.6);
            // 0.67.1: der Rand des Lochs im Dach stuerzt ein
            if (de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.death.rip.enabled", true)) {
                double rr = death("rip.roof-radius", 14);
                dmg.roofCollapse(this.deathSpot.getX(), this.deathSpot.getZ(), rr, rr + death("rip.collapse-width", 5),
                        (int) Math.round(death("rip.collapse-from", 30)), (int) Math.round(death("rip.collapse-to", 62)),
                        death("rip.collapse-share", 0.55));
            }
        }
        // 0.67.2: das eingestuerzte Dach liegt als grosser Schutthaufen in der Vierung
        if (dmg != null && de.patrick.forgottenruins.BalanceFile.b("bosses.ophaniel.death.rubble.enabled", true)) {
            dmg.rubblePile(this.deathSpot, death("rubble.inner-radius", 4.5), death("rubble.radius", 14),
                    death("rubble.scatter-radius", 21), (int) Math.round(death("rubble.max-height", 5)),
                    (int) Math.round(death("rubble.falling", 120)), (int) Math.round(death("rubble.delay-ticks", 48)));
        }
        // was der Sog nicht mehr geschafft hat, verschwindet jetzt
        if (this.rip != null && dmg != null) {
            for (; this.ripIndex < this.rip.size(); this.ripIndex++) dmg.forceBreak(this.rip.get(this.ripIndex));
        }
        this.rip = null;
        // der grosse Ring erscheint hoch oben und faellt
        double d = this.diameters[0];
        Location rest = ringRestCenter(this.deathSpot, d);
        this.fallFrom = c.getY() + death("fall-extra-height", 4);
        Location start = rest.clone();
        start.setY(this.fallFrom);
        start.setYaw(0);
        start.setPitch(0);
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, bigRingModel(true));
        this.fallingRing = this.world.spawn(start, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTeleportDuration(1);
            e.setViewRange(3.0f);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformationMatrix(ringRestMatrix(d, (float) (Math.PI * 2 * death("fall-turns", 3))));
        });
    }

    /**
     * 0.67.2: Grosse Lichtsaeule zur Druckwelle – vom goldenen Viereck durch das offene Dach in den Himmel. Sie schiesst
     * breit auf, steht kurz und wird dann schmal, bis sie erlischt.
     */
    private void lightPillar() {
        float radius = (float) death("pillar.radius", 4.5);
        float height = (float) death("pillar.height", 140);
        int hold = (int) Math.round(death("pillar.seconds", 2.5) * 20);
        int fade = Math.max(4, (int) Math.round(death("pillar.fade-seconds", 1.5) * 20));
        Location base = this.deathSpot.clone().add(0, -2, 0);
        base.setYaw(0);
        base.setPitch(0);
        Object[][] layers = {{Material.WHITE_STAINED_GLASS, 1.0f}, {Material.YELLOW_STAINED_GLASS, 0.62f}, {Material.WHITE_STAINED_GLASS, 0.3f}};
        for (Object[] layer : layers) {
            Material m = (Material) layer[0];
            float w = radius * 2 * (float) layer[1];
            BlockDisplay d = this.world.spawn(base, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock(m.createBlockData());
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(6.0f);
                e.setTransformation(new Transformation(new Vector3f(-0.05f, 0, -0.05f), new AxisAngle4f(),
                        new Vector3f(0.1f, height, 0.1f), new AxisAngle4f()));
            });
            this.rays.add(d);                                              // wird mit remove() aufgeraeumt
            Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), () -> {
                if (!d.isValid()) return;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(3);                             // schiesst breit auf
                d.setTransformation(new Transformation(new Vector3f(-w / 2, 0, -w / 2), new AxisAngle4f(),
                        new Vector3f(w, height, w), new AxisAngle4f()));
            }, 1L);
            Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), () -> {
                if (!d.isValid()) return;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(fade);                          // wird schmal und erlischt
                d.setTransformation(new Transformation(new Vector3f(-0.02f, 0, -0.02f), new AxisAngle4f(),
                        new Vector3f(0.04f, height, 0.04f), new AxisAngle4f()));
            }, 1L + hold);
            Bukkit.getScheduler().runTaskLater(this.fight.manager().plugin(), d::remove, 2L + hold + fade);
        }
        Location top = this.deathSpot.clone().add(0, 20, 0);
        this.world.spawnParticle(Particle.END_ROD, top, 300, radius * 0.5, 20, radius * 0.5, 0.15);
        this.world.playSound(this.deathSpot, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 5.0f, 0.5f);
        this.world.playSound(this.deathSpot, "minecraft:block.end_portal.spawn", SoundCategory.HOSTILE, 3.0f, 1.2f);
    }

    private void land(Location rest) {
        Location g = this.deathSpot.clone().add(0, 0.2, 0);
        this.world.spawnParticle(Particle.BLOCK, g, 120, 1.6, 0.2, 0.6, 0,
                this.world.getBlockAt(this.deathSpot.getBlockX(), this.deathSpot.getBlockY() - 1, this.deathSpot.getBlockZ()).getBlockData());
        this.world.spawnParticle(Particle.CLOUD, g, 60, 2.5, 0.1, 2.5, 0.15);
        this.world.spawnParticle(Particle.END_ROD, rest, 80, 1.5, 1.5, 0.3, 0.15);
        this.world.playSound(g, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 3.0f, 0.5f);
        this.world.playSound(g, "minecraft:item.trident.hit_ground", SoundCategory.HOSTILE, 3.0f, 0.5f);
        this.world.playSound(g, "minecraft:block.bell.use", SoundCategory.HOSTILE, 3.0f, 0.7f);
        CathedralDamage dmg = this.fight.damage();
        if (dmg != null) {
            dmg.wobble(this.deathSpot, 6, 0.5);
            double cr = death("crater-radius", 3);
            if (cr > 0) dmg.crater(this.deathSpot, cr);                     // 0.67.1: kleiner Krater unter dem Ring
        }
        if (this.fallingRing != null) {                                  // die Augen schliessen sich
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, bigRingModel(false));
            this.fallingRing.setItemStack(stack);
            this.fallingRing.setBrightness(null);
        }
    }

    /** Wer von der Druckwelle weggeschleudert wurde, nimmt keinen Fallschaden. */
    private void tickFlung() {
        if (this.flingTicks <= 0) return;
        this.flingTicks--;
        for (UUID id : this.flung) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.setFallDistance(0f);
        }
        if (this.flingTicks == 0) this.flung.clear();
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
        this.phase = Math.max(1, Math.min(3, phase));
        this.pauseTicks = pauseTicks;
        this.cooldown = Math.min(this.cooldown, pauseTicks);
        this.teleportTicks = Math.min(this.teleportTicks, this.cfg.teleportTicks()[this.cfg.phaseIndex(this.phase)]);
    }

    private List<String> unlocked() {
        return this.phase <= 1 ? List.of(LIGHT_BALLS, FREE_FALL)
                : this.phase == 2 ? List.of(LIGHT_BALLS, FREE_FALL, WHEEL, PILLARS, SHIELD)
                : ALL;
    }

    @Override
    public void tick(List<Player> participants) {
        if (!this.body.isValid() || this.body.isDead()) return;
        this.age++;
        if (this.dying > 0) {                                           // TP9 (0.67): Ophaniels Tod
            tickDeath(participants);
            return;
        }
        if (this.assemble > 0) {                                        // 0.65: Aufbau zu Phase 3
            tickAssembly();
            return;
        }
        if (this.grow < GROW_TICKS) this.grow++;                         // AR13: Ringe wachsen aus dem Kern
        if (this.shieldTicks > 0) {
            this.shieldTicks--;
            if (this.age % 2 == 0) shieldParticles();
        }
        Player target = nearest(participants);
        adaptHeight(target);
        if (this.evadePending && this.attack == null) {            // 0.63.1: laufende Angriffe werden nicht abgebrochen
            this.evadePending = false;
            evade(participants);
        }
        if (this.attack != null) {
            tickAttack(participants);
        } else {
            move(target);
            if (--this.cooldown <= 0 && target != null && aloft() && !de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) startAttack(pick(), target);   // 0.84 Labor
        }
        if (--this.teleportTicks <= 0 && (this.attack == null || this.attack.equals(LIGHT_BALLS))
                && aloft()) teleport(participants);
        checkStuck(participants);
        tickEffects();
        if (this.age % SPIN_INTERVAL == 0) updateRings(SPIN_INTERVAL);
        syncVisuals();
        ambient();
    }

    @Override
    public void slam(double radiusFactor) {
        this.waves.add(new Wave(groundBelow(), this.cfg.waveRadius() * radiusFactor, 0.55));
        this.world.playSound(center(), "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 2.0f, 1.4f);
        this.world.playSound(center(), "minecraft:block.bell.use", SoundCategory.HOSTILE, 2.0f, 0.6f);
    }

    @Override
    public void vanish() {
        Location c = center();
        this.world.spawnParticle(Particle.END_ROD, c, 90, 1.5, 1.5, 1.5, 0.1);
        this.world.playSound(c, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 2.0f, 0.5f);
        remove();
    }

    @Override
    public void remove() {
        for (ItemDisplay d : this.rings) if (d != null) d.remove();
        if (this.core != null) this.core.remove();
        for (LightBall b : this.balls) b.display.remove();
        for (Pillar p : this.pillars) if (p.display != null) p.display.remove();
        for (Wheel w : this.thrown) w.display.remove();
        if (this.gaze != null && this.gaze.beam != null) this.gaze.beam.remove();
        for (BlockDisplay r : this.rays) r.remove();
        this.rays.clear();
        for (BlockDisplay r : this.sucked) r.remove();
        this.sucked.clear();
        if (this.fallingRing != null) this.fallingRing.remove();
        this.fallingRing = null;
        this.balls.clear();
        this.pillars.clear();
        this.waves.clear();
        this.thrown.clear();
        this.gaze = null;
        if (this.body.isValid()) this.body.remove();
    }

    @Override
    public boolean attacking() {
        return this.attack != null;
    }

    @Override
    public String currentAttack() {
        String a = this.attack != null ? this.attack : this.lastAttack;
        return a == null ? "-" : DISPLAY_NAMES.get(a) + (this.attack != null ? " (läuft)" : "")
                + (this.shieldTicks > 0 ? ", Schutzwirbel aktiv" : "");
    }

    @Override
    public List<String> attackNames() {
        return ALL;
    }

    @Override
    public boolean forceAttack(String name) {
        if (!ALL.contains(name)) return false;
        Player t = nearest(this.fight.participants());
        if (t == null) return false;
        abortAttack();
        startAttack(name, t);
        return true;
    }

    /** Pfeile und andere Geschosse prallen ab, solange der Schutzwirbel laeuft. */
    boolean shielded() {
        return this.shieldTicks > 0;
    }

    void onDeflect(Location at) {
        this.world.spawnParticle(Particle.END_ROD, at, 6, 0.2, 0.2, 0.2, 0.08);
        this.world.playSound(at, "minecraft:item.shield.block", SoundCategory.HOSTILE, 1.0f, 1.6f);
    }

    // =====================================================================
    // Bewegung
    // =====================================================================

    private Player nearest(List<Player> players) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        Location c = center();
        for (Player p : players) {
            double d = p.getLocation().distanceSquared(c);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    /** Langsam zu einem Punkt 7..13 Bloecke vom Ziel schweben, alle paar Sekunden ein neuer Punkt. */
    private void move(Player target) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        double speed = this.cfg.driftSpeed()[this.cfg.phaseIndex(this.phase)];
        if (target != null && (this.wander == null || --this.wanderTicks <= 0
                || this.wander.distanceSquared(this.body.getLocation()) < 1.0)) {
            // 0.66 (AR20): jedes Mal eine neue Hoehe; manchmal nur senkrecht steigen oder sinken
            ThreadLocalRandom r = ThreadLocalRandom.current();
            double lo = flight("min-height", 4), hi = Math.max(lo, flight("max-height", 16));
            this.cruise = lo + r.nextDouble() * (hi - lo);
            adaptHeight(target);
            Location now = this.body.getLocation();
            this.wander = r.nextDouble() < flight("vertical-chance", 0.3)
                    ? bodyLocation(now.getX(), now.getZ(), this.airHeight) : wanderPoint(target);
            this.wanderTicks = 100;
        }
        hoverTo(this.wander, speed, this.airHeight, this.climbRate);
    }

    /**
     * 0.63.1: Platz in der Naehe des Spielers, an dem die Ringe frei schweben (keine Wand, Saeule oder Decke im Weg).
     * Darf auch ueber den Seitenschiffen und dem Querhaus liegen; null, wenn nichts passt.
     */
    private Location nearSpot(Player target, double minR, double maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double up = center().getY() - this.body.getLocation().getY();
        double radius = Math.max(1.5, this.diameters[0] / 2.0 * 0.9);
        for (int i = 0; i < 30; i++) {
            double a = r.nextDouble() * Math.PI * 2, rad = minR + r.nextDouble() * (maxR - minR);
            double x = target.getX() + Math.cos(a) * rad, z = airZ(target.getZ() + Math.sin(a) * rad);
            Location body = bodyLocation(x, z, this.airHeight);
            if (!this.fight.contains(body)) continue;
            Location c = body.clone().add(0, up, 0);
            if (collision() ? !blockedAt(body) : clear(c, radius)) return body;
        }
        return null;
    }

    private boolean clear(Location c, double radius) {
        for (double dx = -radius; dx <= radius + 0.01; dx += radius / 2) {
            for (double dy = -radius; dy <= radius + 0.01; dy += radius / 2) {
                for (double dz = -radius; dz <= radius + 0.01; dz += radius / 2) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius * 1.05) continue;
                    if (!c.clone().add(dx, dy, dz).getBlock().isPassable()) return false;
                }
            }
        }
        return true;
    }

    private Location wanderPoint(Player target) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location near = nearSpot(target, flight("near-min", 4), flight("near-max", 8));
        if (near != null) return near;
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2, rad = 7 + r.nextDouble() * 6;
            double x = target.getX() + Math.cos(a) * rad, z = target.getZ() + Math.sin(a) * rad;
            x = airX(x);
            z = airZ(z);
            Location l = new Location(this.world, x, this.floor + 1, z);
            if (this.fight.contains(l) && l.getBlock().isPassable()) return bodyLocation(x, z, this.airHeight);
        }
        return this.body.getLocation();
    }

    /** Luftraum ueber dem Mittelschiff: x so weit eingeschraenkt, dass die Ringe nicht in die Arkaden ragen. */
    private double airX(double x) {
        double c = 0.5;
        return Math.max(c - this.airHalfWidth, Math.min(c + this.airHalfWidth, x));
    }

    private static double airZ(double z) {
        double lo = de.patrick.forgottenruins.dimension.terrain.CathedralPlan.APSE_Z + 6;
        // AR8 (0.59): der Lettner ist weg, Ophaniel darf auch ueber das Langhaus schweben (bis vor die Chor-Empore)
        double hi = de.patrick.forgottenruins.dimension.CathedralBuilder.LOFT_Z0 - 8;
        return Math.max(lo, Math.min(hi, z));
    }

    /** Ein Schritt zum Ziel (Koerper-Position), Hoehe weich auf {@code height} ueber dem Boden. */
    private void hoverTo(Location goal, double speed, double height) {
        hoverTo(goal, speed, height, 0.08);
    }

    /** Wie oben, Hoehe aendert sich hoechstens um {@code rate} je Tick. */
    private void hoverTo(Location goal, double speed, double height, double rate) {
        Location now = this.body.getLocation();
        double h = this.hover + Math.max(-rate, Math.min(rate, height - this.hover));
        Vector step = new Vector(0, 0, 0);
        if (goal != null) {
            step = goal.toVector().subtract(now.toVector()).setY(0);
            double len = step.length();
            if (len > speed) step.multiply(speed / len);
        }
        double bob = Math.sin(this.age * 0.08) * 0.15;
        double sx = step.getX(), sz = step.getZ();
        Location next = bodyLocation(now.getX() + sx, now.getZ() + sz, h + bob);
        boolean wantsUpDown = Math.abs(h - this.hover) > 1.0E-4;
        this.vBlocked = false;
        if (!this.fight.contains(next)) {
            this.hover = h;
            return;
        }
        // 0.66 (AR20): nicht mehr durch Waende, Saeulen, Balkone und Decken; sitzt er schon fest, darf er heraus
        if (collision() && blockedAt(next) && !blockedAt(now)) {
            Location[] alt = {
                    bodyLocation(now.getX() + sx, now.getZ() + sz, this.hover + bob),   // nur waagrecht
                    bodyLocation(now.getX(), now.getZ(), h + bob),                      // nur senkrecht
                    bodyLocation(now.getX() + sx, now.getZ(), h + bob),                 // an der Wand entlang
                    bodyLocation(now.getX(), now.getZ() + sz, h + bob),
                    bodyLocation(now.getX() + sx, now.getZ(), this.hover + bob),
                    bodyLocation(now.getX(), now.getZ() + sz, this.hover + bob)};
            boolean[] keepsHeight = {true, false, false, false, true, true};
            boolean horizontal = Math.abs(sx) + Math.abs(sz) > 1.0E-4;
            int pick = -1;
            for (int i = 0; i < alt.length; i++) {
                if (!horizontal && i != 1) continue;
                if (this.fight.contains(alt[i]) && !blockedAt(alt[i])) {
                    pick = i;
                    break;
                }
            }
            if (horizontal && (pick < 0 || pick == 1)) this.wanderTicks = Math.min(this.wanderTicks, 1);   // Weg versperrt: bald ein neues Ziel
            if (pick < 0 || (horizontal && pick == 1) || (wantsUpDown && keepsHeight[pick])) this.blockedHits++;
            if (wantsUpDown && (pick < 0 || keepsHeight[pick])) this.vBlocked = true;
            if (pick < 0) return;
            if (!keepsHeight[pick]) this.hover = h;
            this.body.teleport(alt[pick]);
            return;
        }
        this.hover = h;
        this.body.teleport(next);
    }

    // =====================================================================
    // 0.66 (AR20): Kollision
    // =====================================================================

    private static boolean collision() {
        return flight("collision", 1) > 0;
    }

    /**
     * Nur bei den Angriffen, mit denen er die Einrichtung zerstoert (Ringwurf und die Bodenangriffe), gleitet er durch
     * Zerstoerbares; Hauptsaeulen, Aussenwaende, Empore und Gewoelbe halten ihn immer auf.
     */
    private boolean destroying() {
        return WHEEL.equals(this.attack) || WAVE.equals(this.attack) || EYES.equals(this.attack);
    }

    private boolean obstacle(org.bukkit.block.Block b, CathedralDamage dmg) {
        if (b.isPassable()) return false;
        if (dmg == null) return true;
        if (dmg.chandelier(b) >= 0) return false;                       // Kronleuchter haengen frei, die Ringe gleiten vorbei
        return !destroying() || dmg.barrier(b);
    }

    /** Ragen die Ringe an dieser Koerper-Position in einen Block? (Kugel um die Ringmitte) */
    private boolean blockedAt(Location bodyAt) {
        double up = 2.0 * this.hitboxScale;
        double cx = bodyAt.getX(), cy = bodyAt.getY() + up, cz = bodyAt.getZ();
        double r = Math.max(0.8, this.diameters[0] / 2.0 * flight("collision-scale", 0.85));
        CathedralDamage dmg = this.fight.damage();
        int x0 = (int) Math.floor(cx - r), x1 = (int) Math.floor(cx + r);
        int y0 = (int) Math.floor(cy - r), y1 = (int) Math.floor(cy + r);
        int z0 = (int) Math.floor(cz - r), z1 = (int) Math.floor(cz + r);
        for (int x = x0; x <= x1; x++) {
            double dx = cx < x ? x - cx : (cx > x + 1 ? cx - x - 1 : 0);
            for (int z = z0; z <= z1; z++) {
                double dz = cz < z ? z - cz : (cz > z + 1 ? cz - z - 1 : 0);
                if (dx * dx + dz * dz > r * r) continue;
                for (int y = y0; y <= y1; y++) {
                    double dy = cy < y ? y - cy : (cy > y + 1 ? cy - y - 1 : 0);
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    if (obstacle(this.world.getBlockAt(x, y, z), dmg)) return true;
                }
            }
        }
        return false;
    }

    /**
     * 0.66.2: Sitzt er fest (kaum bewegt, fast jeder Zug blockiert), zerstoert er ringsum, was zerstoerbar ist.
     * Hilft das nicht (nur Hauptsaeulen, Waende, Empore um ihn) oder sitzt er danach noch fest, teleportiert er sich frei.
     */
    private void checkStuck(List<Player> participants) {
        if (!collision() || this.assemble > 0) return;
        Location now = this.body.getLocation();
        if (this.stuckRef == null || this.stuckRef.getWorld() != now.getWorld()) {
            this.stuckRef = now;
            this.stuckWindow = 0;
            this.blockedHits = 0;
            return;
        }
        int window = (int) Math.max(10, flight("stuck-ticks", 40));
        if (++this.stuckWindow < window) return;
        boolean stuck = now.distanceSquared(this.stuckRef) < 0.6 * 0.6 && this.blockedHits >= window / 2;
        this.stuckRef = now;
        this.stuckWindow = 0;
        this.blockedHits = 0;
        if (!stuck) {
            this.freeTries = 0;
            return;
        }
        int broken = breakFree();
        if (broken == 0 || ++this.freeTries >= 2) {
            this.freeTries = 0;
            this.wander = null;
            Location c = center();
            this.world.spawnParticle(Particle.END_ROD, c, 60, 1.5, 1.5, 1.5, 0.08);
            this.world.playSound(c, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 2.0f, 0.8f);
            teleport(participants);
        }
    }

    /** Ringsum alles Zerstoerbare wegsprengen (Kugel etwas groesser als die Ringe). Gibt die Zahl der Bloecke zurueck. */
    private int breakFree() {
        CathedralDamage dmg = this.fight.damage();
        if (dmg == null) return 0;
        Location c = center();
        double r = Math.max(0.8, this.diameters[0] / 2.0 * flight("collision-scale", 0.85)) + flight("break-free-extra", 1.5);
        int n = 0;
        int x0 = (int) Math.floor(c.getX() - r), x1 = (int) Math.floor(c.getX() + r);
        int y0 = (int) Math.floor(c.getY() - r), y1 = (int) Math.floor(c.getY() + r);
        int z0 = (int) Math.floor(c.getZ() - r), z1 = (int) Math.floor(c.getZ() + r);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    double dx = x + 0.5 - c.getX(), dy = y + 0.5 - c.getY(), dz = z + 0.5 - c.getZ();
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    org.bukkit.block.Block b = this.world.getBlockAt(x, y, z);
                    if (b.isPassable() || !dmg.destroyable(b)) continue;
                    if (dmg.breakBlock(b, n % 3 == 0)) n++;
                }
            }
        }
        if (n > 0) {
            this.world.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, org.bukkit.Color.fromRGB(255, 240, 200));
            this.world.spawnParticle(Particle.END_ROD, c, 80, r * 0.5, r * 0.5, r * 0.5, 0.15);
            this.world.playSound(c, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 2.0f, 1.3f);
            this.world.playSound(c, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 2.0f, 1.6f);
        }
        return n;
    }

    /** In der Luft angekommen (oder kommt nicht hoeher, weil etwas im Weg ist)? */
    private boolean aloft() {
        return this.hover >= this.airHeight - 0.5 || this.vBlocked;
    }

    private void teleport(List<Player> players) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        this.teleportTicks = this.cfg.teleportTicks()[this.cfg.phaseIndex(this.phase)];
        // 0.63.1: bevorzugt dicht an einen Spieler (zufaellig gewaehlt), sonst wie bisher irgendwo ueber dem Mittelschiff
        Location near = null;
        if (!players.isEmpty()) {
            Player who = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            near = nearSpot(who, flight("near-min", 4), flight("near-max", 8));
        }
        Location spot = near != null ? near : this.fight.randomSpot(players);
        if (spot == null) return;
        if (near == null && collision()) {                             // 0.66: nicht in eine Saeule oder Wand hinein
            Location body = bodyLocation(airX(spot.getX()), airZ(spot.getZ()), this.airHeight);
            for (int i = 0; i < 8 && blockedAt(body); i++) {
                Location s2 = this.fight.randomSpot(players);
                if (s2 != null) body = bodyLocation(airX(s2.getX()), airZ(s2.getZ()), this.airHeight);
            }
            if (blockedAt(body)) return;
            near = body;
        }
        Location from = center();
        this.world.spawnParticle(Particle.END_ROD, from, 50, 1.2, 1.2, 1.2, 0.06);
        this.world.playSound(from, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 1.5f, 0.8f);
        this.hover = this.airHeight;                                   // immer in die Luft
        this.body.teleport(near != null ? near : bodyLocation(airX(spot.getX()), airZ(spot.getZ()), this.hover));
        this.wander = null;
        Location to = center();
        this.world.spawnParticle(Particle.FLASH, to, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        this.world.spawnParticle(Particle.END_ROD, to, 50, 1.2, 1.2, 1.2, 0.06);
        this.world.playSound(to, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.5f, 1.2f);
        syncVisuals();
    }

    private Location groundBelow() {
        Location c = center();
        return new Location(this.world, c.getX(), this.floor, c.getZ());
    }

    // =====================================================================
    // Angriffe: Auswahl und Ablauf
    // =====================================================================

    private String pick() {
        List<String> options = new ArrayList<>(unlocked());
        if (this.shieldTicks > 0) options.remove(SHIELD);
        if (options.size() > 1) options.remove(this.lastAttack);
        return options.get(ThreadLocalRandom.current().nextInt(options.size()));
    }

    private void startAttack(String name, Player target) {
        this.attack = name;
        this.attackTicks = 0;
        this.attackTarget = target;
        Location c = center();
        switch (name) {
            case LIGHT_BALLS -> {
                setRingModel(RING_LIT, true);                          // die Augen leuchten auf ...
                this.aligned = 1;                                      // ... und der mittlere Ring sieht das Ziel an
                this.alignDir = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getEyeLocation()).toVector().subtract(c.toVector()).normalize();
                this.world.playSound(c, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 2.0f, 0.6f);
            }
            case WAVE -> {
                this.stage = this.fromEyes ? 3 : 0;
                this.stageTicks = 0;
                if (this.fromEyes) impact();                           // schon unten: die Welle kommt sofort
                else this.world.playSound(c, "minecraft:entity.evoker.prepare_attack", SoundCategory.HOSTILE, 1.8f, 1.4f);
            }
            case WHEEL -> {
                this.stage = 0;
                this.stageTicks = 0;
                this.world.playSound(c, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 1.5f, 0.6f);
            }
            case PILLARS -> startPillars(target);
            case FREE_FALL -> startFreeFall(target);
            case SHIELD -> {
                this.shieldTicks = this.cfg.shieldTicks();
                this.world.playSound(c, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 2.0f, 1.6f);
                this.world.playSound(c, "minecraft:item.elytra.flying", SoundCategory.HOSTILE, 0.6f, 1.6f);
            }
            case GAZE -> {
                this.world.playSound(c, "minecraft:entity.elder_guardian.ambient", SoundCategory.HOSTILE, 1.5f, 1.4f);
                this.aligned = 1;
                this.alignDir = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getEyeLocation()).toVector().subtract(c.toVector()).normalize();
            }
            case EYES -> {
                this.eyesGoal = null;
                setRingModel(RING_CLOSED, false);
                this.world.playSound(c, "minecraft:entity.elder_guardian.curse", SoundCategory.HOSTILE, 1.2f, 1.2f);
                for (Player p : this.fight.participants()) {
                    p.sendActionBar(Component.text("Wende den Blick ab!", TEXT));
                }
            }
            default -> { }
        }
    }

    private void tickAttack(List<Player> players) {
        this.attackTicks++;
        Player t = this.attackTarget != null && this.attackTarget.isValid() && players.contains(this.attackTarget)
                ? this.attackTarget : nearest(players);
        switch (this.attack) {
            case LIGHT_BALLS -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                int count = this.phase;                                // 1, 2 oder 3 Kugeln
                if (this.attackTicks >= 12 && (this.attackTicks - 12) % 5 == 0 && (this.attackTicks - 12) / 5 < count) {
                    Player aim = players.isEmpty() ? null : players.get(((this.attackTicks - 12) / 5) % players.size());
                    if (aim == null) aim = t;
                    if (aim != null) shootLightBall(aim);
                }
                if (this.attackTicks >= 12 + count * 5 + 4) endAttack();
            }
            case WAVE -> tickWave(t);
            case WHEEL -> tickWheel(t);
            case FREE_FALL -> tickFreeFall();
            case PILLARS -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                if (this.pillars.isEmpty() && this.attackTicks > 5) endAttack();
            }
            case SHIELD -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                if (this.attackTicks >= 10) endAttack();
            }
            case GAZE -> tickGaze(t);
            case EYES -> tickEyes(players);
            default -> endAttack();
        }
    }

    private void endAttack() {
        this.fromEyes = false;
        this.stage = 0;
        this.stageTicks = 0;
        this.lastAttack = this.attack;
        this.attack = null;
        this.attackTarget = null;
        this.aligned = -1;
        this.alignDir = null;
        setRingModel(RING_OPEN, false);
        this.cooldown = this.pauseTicks + ThreadLocalRandom.current().nextInt(Math.max(1, this.pauseTicks / 4 + 1));
    }

    private void abortAttack() {
        for (Wheel w : this.thrown) w.display.remove();
        this.thrown.clear();
        for (int i = 0; i < this.away.length; i++) if (this.away[i]) ringBack(i);
        this.falls.clear();
        if (this.gaze != null) {
            if (this.gaze.beam != null) this.gaze.beam.remove();
            this.gaze = null;
        }
        if (this.attack != null) endAttack();
    }

    // =====================================================================
    // Schaden
    // =====================================================================

    private void hurt(Player p, double amount) {
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(ServantEffects.HOLY_DAMAGE);
        if (type == null) type = DamageType.MAGIC;
        DamageSource src = DamageSource.builder(type).withCausingEntity(this.body).withDirectEntity(this.body).build();
        p.damage(amount, src);
    }

    private static boolean fair(Player p) {
        return !p.isDead() && (p.getGameMode() == org.bukkit.GameMode.SURVIVAL || p.getGameMode() == org.bukkit.GameMode.ADVENTURE);
    }

    // =====================================================================
    // 1) Leuchtkugeln
    // =====================================================================

    private static final class LightBall {
        final ItemDisplay display;
        final Location pos;
        final Vector velocity;
        int life;

        LightBall(ItemDisplay display, Location pos, Vector velocity) {
            this.display = display;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private void shootLightBall(Player target) {
        Location c = center();
        Vector dir = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getEyeLocation()).toVector().subtract(new Vector(0, 0.4, 0)).subtract(c.toVector());
        if (dir.lengthSquared() < 1.0E-4) return;
        double speed = this.cfg.lightBallSpeed();
        double flight = dir.length() / speed;
        dir.add(target.getVelocity().clone().setY(0).multiply(Math.min(flight, 20) * 0.6)).normalize();
        Location from = c.clone().add(dir.clone().multiply(1.2));
        ItemDisplay d = itemDisplay(from, StatueAbilities.LIGHT_BALL_MODEL, true, Display.Billboard.CENTER);
        d.setTeleportDuration(1);
        d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.7f), new AxisAngle4f()));
        this.balls.add(new LightBall(d, from, dir.multiply(speed)));
        this.world.playSound(from, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.2f, 2.0f);
        this.world.spawnParticle(Particle.END_ROD, from, 10, 0.2, 0.2, 0.2, 0.05);
    }

    private boolean stepBall(LightBall b) {
        double len = b.velocity.length();
        de.patrick.forgottenruins.lab.LabZones.sphere(this.body, b.pos, 0.35);                          // 0.84 Labor: Flugbahn (Trefferbreite)
        RayTraceResult hit = this.world.rayTrace(b.pos, b.velocity.clone().normalize(), len, FluidCollisionMode.NEVER, true, 0.35,
                e -> e instanceof Player p && fair(p));
        if (hit != null && (hit.getHitEntity() != null || hit.getHitBlock() != null)) {
            b.pos.setX(hit.getHitPosition().getX());
            b.pos.setY(hit.getHitPosition().getY());
            b.pos.setZ(hit.getHitPosition().getZ());
            if (hit.getHitBlock() != null && this.fight.damage() != null) {      // AR21: Lichtball sprengt Einrichtung
                this.fight.damage().breakSphere(b.pos.clone(), dmg("light-ball-radius", 1.4), 0.5);
            }
            if (hit.getHitEntity() instanceof Player p) {
                hurt(p, this.cfg.lightBallDamage());
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0, false, true, true));
            }
            this.world.spawnParticle(Particle.END_ROD, b.pos, 18, 0.25, 0.25, 0.25, 0.1);
            this.world.spawnParticle(Particle.FLASH, b.pos, 1, 0, 0, 0, 0, Color.WHITE);
            this.world.playSound(b.pos, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.2f, 1.4f);
            return true;
        }
        b.pos.add(b.velocity);
        Location to = b.pos.clone();
        to.setYaw(0);
        to.setPitch(0);
        b.display.teleport(to);
        this.world.spawnParticle(Particle.END_ROD, b.pos, 1, 0.05, 0.05, 0.05, 0.005);
        return ++b.life > 120;
    }

    // =====================================================================
    // 2) Heilige Druckwelle (springen oder Abstand halten)
    // =====================================================================

    private static final class Wave {
        final Location center;
        final double max, speed;
        final Set<UUID> hit = new HashSet<>();
        double radius = 0.5;

        Wave(Location center, double max, double speed) {
            this.center = center;
            this.max = max;
            this.speed = speed;
        }
    }

    private boolean stepWave(Wave w) {
        double before = w.radius;
        w.radius = Math.min(w.max, w.radius + w.speed);
        int n = (int) Math.max(16, w.radius * 10);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Location l = w.center.clone().add(Math.cos(a) * w.radius, 0.15, Math.sin(a) * w.radius);
            if (i % 3 == 0) this.world.spawnParticle(Particle.END_ROD, l, 1, 0, 0.05, 0, 0);
            else this.world.spawnParticle(Particle.DUST, l, 1, 0, 0.05, 0, 0, GOLD);
        }
        de.patrick.forgottenruins.lab.LabZones.ring(this.body, w.center, Math.max(0, before - 0.6), w.radius + 0.6);   // 0.84 Labor: Druckwelle
        for (Player p : this.world.getPlayers()) {
            if (!fair(p) || w.hit.contains(p.getUniqueId())) continue;
            Location pl = p.getLocation();
            double dy = pl.getY() - w.center.getY();
            if (dy < -1.5 || dy > 2.5) continue;
            double dx = pl.getX() - w.center.getX(), dz = pl.getZ() - w.center.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < before - 0.6 || d > w.radius + 0.6) continue;
            if (!p.isOnGround() && dy > 0.45) continue;                // drueber gesprungen
            w.hit.add(p.getUniqueId());
            hurt(p, this.cfg.waveDamage());
            Vector push = d < 0.1 ? new Vector(1, 0, 0) : new Vector(dx, 0, dz).normalize();
            p.setVelocity(push.multiply(1.2).setY(0.5));
        }
        return w.radius >= w.max;
    }

    // =====================================================================
    // 3) Das Rad loest sich (Bumerang)
    // =====================================================================

    /** 2E (AR21): Werte unter bosses.ophaniel.damage. */
    private static double dmg(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.damage." + key, def);
    }

    private static double rings(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.rings." + key, def);
    }

    /**
     * 2E (0.63): Ein geworfener Ring. Er fliegt geradeaus auf Brusthoehe, senkrecht, waagrecht oder schraeg, zerschneidet
     * die Einrichtung und wird nur von den Hauptsaeulen (Vierungspfeiler) und den Aussenwaenden aufgehalten. Danach
     * kehrt er zu Ophaniel zurueck.
     */
    private static final class Wheel {
        final ItemDisplay display;
        final int ring;
        final Location pos;
        final Vector dir;
        /** Normale der Ringflaeche (senkrecht zur Flugrichtung). */
        final Vector3f normal;
        final double radius;
        final Set<UUID> hitOut = new HashSet<>(), hitBack = new HashSet<>();
        boolean returning;
        double travelled;
        float spin;

        Wheel(ItemDisplay display, int ring, Location pos, Vector dir, Vector3f normal, double radius) {
            this.display = display;
            this.ring = ring;
            this.pos = pos;
            this.dir = dir;
            this.normal = normal;
            this.radius = radius;
        }
    }

    /** Ringwurf: drei Ringe in drei Richtungen (einer aufs Ziel, zwei schraeg daneben), Lage je Ring zufaellig. */
    private void launchWheel(Player target) {
        Location c = center();
        Vector base = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation()).toVector().subtract(c.toVector()).setY(0);
        if (base.lengthSquared() < 1.0E-4) base = new Vector(0, 0, 1);
        base.normalize();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double side = Math.toRadians(r.nextDouble(45, 80));
        double[] angles = {0, side, -Math.toRadians(r.nextDouble(45, 80))};
        int[] which = {0, 1, 2};                                       // die drei grossen Ringe; der kleinste bleibt am Kern
        double y = this.floor + this.targetLift + rings("height", 1.4);    // 0.63.1: auf Hoehe des Spielers (auch Balkon)
        for (int k = 0; k < 3; k++) {
            int ring = which[k];
            Vector dir = base.clone().rotateAroundY(angles[k]).normalize();
            Vector3f perp = new Vector3f((float) -dir.getZ(), 0f, (float) dir.getX());
            Vector3f normal = switch (r.nextInt(3)) {
                case 0 -> perp;                                         // senkrecht: rollt wie ein Rad
                case 1 -> new Vector3f(0, 1, 0);                        // waagrecht: wie eine Scheibe
                default -> new Vector3f(perp).add(0, r.nextBoolean() ? 1 : -1, 0).normalize();   // schraeg
            };
            Location from = new Location(this.world, c.getX(), y, c.getZ());
            ItemDisplay d = itemDisplay(from, ringKey(ring, RING_OPEN), true, Display.Billboard.FIXED);
            d.setTeleportDuration(1);
            double radius = this.diameters[ring] / 2.0 * rings("scale", 0.75);
            this.thrown.add(new Wheel(d, ring, from.clone(), dir, normal, radius));
            this.away[ring] = true;
            if (this.rings[ring] != null) this.rings[ring].setItemStack(null);   // am Koerper ausblenden
        }
        updateRings(1);
        this.world.playSound(c, "minecraft:item.trident.throw", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(c, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 2.0f, 0.5f);
        this.world.playSound(c, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 1.5f, 1.4f);
    }

    /** True = Ring ist zurueck. */
    private boolean stepWheel(Wheel w) {
        double speed = rings("speed", 0.75);
        if (!w.returning) {
            Location next = w.pos.clone().add(w.dir.clone().multiply(speed));
            Location front = next.clone().add(w.dir.clone().multiply(w.radius * 0.8));
            CathedralDamage dmg = this.fight.damage();
            boolean blocked = dmg != null ? dmg.barrier(next.getBlock()) || dmg.barrier(front.getBlock())
                    : !next.getBlock().isPassable();
            if (blocked || w.travelled >= rings("range", 22) || !this.fight.contains(next)) {
                w.returning = true;
                this.world.playSound(w.pos, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 0.8f, 1.6f);
                this.world.spawnParticle(Particle.CRIT, w.pos, 20, 0.5, 0.5, 0.5, 0.3);
            } else {
                w.pos.add(w.dir.clone().multiply(speed));
                w.travelled += speed;
            }
        } else {
            Vector to = center().toVector().subtract(w.pos.toVector());
            if (to.length() < 1.0) {
                w.display.remove();
                ringBack(w.ring);
                updateRings(2);
                this.world.playSound(center(), "minecraft:item.trident.return", SoundCategory.HOSTILE, 1.5f, 0.6f);
                return true;
            }
            w.pos.add(to.normalize().multiply(speed * 1.1));
        }
        // AR21: der Ring schneidet durch Baenke, Deko und Saeulen
        CathedralDamage dmg = this.fight.damage();
        if (dmg != null) dmg.breakDisc(w.pos, w.normal, w.radius, 0.55);
        // Drehen in der eigenen Ebene
        w.spin += 30f;
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, w.normal.x, w.normal.y, w.normal.z).rotateY((float) Math.toRadians(w.spin));
        w.display.setInterpolationDelay(0);
        w.display.setInterpolationDuration(1);
        w.display.setTransformationMatrix(new Matrix4f().rotate(q).scale((float) w.radius));
        Location to = w.pos.clone();
        to.setYaw(0);
        to.setPitch(0);
        w.display.teleport(to);
        if (this.age % 2 == 0) this.world.spawnParticle(Particle.CRIT, w.pos, 6, 0.6, 0.6, 0.6, 0.1);
        if (this.age % 6 == 0) this.world.playSound(w.pos, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 0.8f, 0.6f);
        Set<UUID> leg = w.returning ? w.hitBack : w.hitOut;
        de.patrick.forgottenruins.lab.LabZones.disc(this.body, w.pos, new Vector(w.normal.x, w.normal.y, w.normal.z), w.radius + 0.5);   // 0.84 Labor: Ring (±1,2 dick)
        for (Player p : this.world.getPlayers()) {
            if (!fair(p) || leg.contains(p.getUniqueId())) continue;
            Vector rel = p.getLocation().add(0, 0.9, 0).toVector().subtract(w.pos.toVector());
            double plane = rel.getX() * w.normal.x + rel.getY() * w.normal.y + rel.getZ() * w.normal.z;
            if (Math.abs(plane) > 1.2 || rel.length() > w.radius + 0.5) continue;
            leg.add(p.getUniqueId());
            hurt(p, this.cfg.wheelDamage());
            Vector push = (w.returning ? center().toVector().subtract(w.pos.toVector()) : w.dir.clone()).setY(0);
            if (push.lengthSquared() > 1.0E-4) p.setVelocity(push.normalize().multiply(0.9).setY(0.4));
        }
        return false;
    }

    // =====================================================================
    // 2E (AR16): Free Fall – Spieler werden hochgerissen und fallen
    // =====================================================================

    /** Spieler, die gerade hochgerissen werden: Ort der Warnung. */
    private final Map<UUID, Location> falls = new HashMap<>();

    private static double ff(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.free-fall." + key, def);
    }

    private void startFreeFall(Player target) {
        this.falls.clear();
        List<Player> pool = new ArrayList<>(this.fight.participants());
        java.util.Collections.shuffle(pool);
        pool.remove(target);
        pool.add(0, target);
        int n = (int) Math.max(1, Math.round(ff("targets", 2)));
        for (Player p : pool) {
            if (this.falls.size() >= n) break;
            this.falls.put(p.getUniqueId(), p.getLocation());
        }
        setRingModel(RING_LIT, true);
        this.world.playSound(center(), "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 2.0f, 0.5f);
    }

    private void tickFreeFall() {
        hoverTo(null, 0, this.airHeight, this.climbRate);
        int warn = (int) Math.round(ff("warn-ticks", 22));
        if (this.attackTicks < warn) {
            if (this.attackTicks % 2 == 0) {
                for (UUID id : this.falls.keySet()) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null) continue;
                    Location f = p.getLocation();
                    for (int i = 0; i < 16; i++) {                         // Ring aus Licht um die Fuesse, der enger wird
                        double a = Math.PI * 2 * i / 16 + this.attackTicks * 0.2, rr = 1.6 - this.attackTicks * 1.2 / warn;
                        this.world.spawnParticle(Particle.DUST, f.clone().add(Math.cos(a) * rr, 0.1, Math.sin(a) * rr), 1, 0, 0, 0, 0, GOLD);
                    }
                    this.world.spawnParticle(Particle.END_ROD, f.clone().add(0, 0.3, 0), 2, 0.3, 0.6, 0.3, 0.02);
                    if (this.attackTicks % 6 == 0) p.playSound(f, "minecraft:block.note_block.chime", SoundCategory.HOSTILE, 1.0f,
                            0.8f + this.attackTicks / (float) warn);
                }
            }
            return;
        }
        if (this.attackTicks == warn) {
            double h = ff("height", 13);
            for (UUID id : this.falls.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !fair(p) || !this.fight.contains(p.getLocation())) continue;
                Location from = p.getLocation();
                Location to = null;
                for (double up = h; up >= 4; up -= 1) {                    // freie Stelle hoch ueber ihm (nicht in der Decke)
                    Location l = from.clone().add(0, up, 0);
                    if (l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable()) {
                        to = l;
                        break;
                    }
                }
                if (to == null) continue;
                this.world.spawnParticle(Particle.FLASH, from.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
                this.world.spawnParticle(Particle.END_ROD, from.clone().add(0, 1, 0), 30, 0.3, 1.0, 0.3, 0.05);
                for (double y = 0; y < to.getY() - from.getY(); y += 0.5) {
                    this.world.spawnParticle(Particle.END_ROD, from.clone().add(0, y, 0), 1, 0.05, 0.05, 0.05, 0);
                }
                p.setFallDistance(0);
                p.teleport(to);
                p.setVelocity(new Vector(0, 0.15, 0));
                this.world.playSound(to, "minecraft:entity.enderman.teleport", SoundCategory.HOSTILE, 1.5f, 0.6f);
                this.world.playSound(to, "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 1.5f, 1.2f);
            }
            return;
        }
        if (this.attackTicks >= warn + 10) {
            this.falls.clear();
            endAttack();
        }
    }

    // =====================================================================
    // 4) Lichtsaeulen
    // =====================================================================

    private static final class Pillar {
        final Location at;
        int ticks;
        BlockDisplay display;

        Pillar(Location at) {
            this.at = at;
        }
    }

    /** Vorwarnung der Lichtsaeule (balance.yml: pillar-warn-ticks). */
    private final int PILLAR_WARN;
    private static final double PILLAR_R = 1.6;
    private static final int PILLAR_HEIGHT = 22;

    private void startPillars(Player target) {
        int count = this.cfg.pillarCount()[this.cfg.phaseIndex(this.phase)];
        List<Player> players = this.fight.participants();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Location> spots = new ArrayList<>();
        for (Player p : players) {                                      // je einer unter jedem Spieler ...
            if (spots.size() >= count) break;
            spots.add(new Location(this.world, p.getX(), this.floor, p.getZ()));
        }
        for (int attempt = 0; spots.size() < count && attempt < 60; attempt++) {   // ... der Rest in der Naehe
            Player p = players.isEmpty() ? target : players.get(r.nextInt(players.size()));
            double a = r.nextDouble() * Math.PI * 2, rad = 3 + r.nextDouble() * 5;
            Location l = new Location(this.world, p.getX() + Math.cos(a) * rad, this.floor, p.getZ() + Math.sin(a) * rad);
            if (!this.fight.contains(l)) continue;
            boolean close = false;
            for (Location s : spots) if (s.distanceSquared(l) < 9) close = true;
            if (!close) spots.add(l);
        }
        for (Location l : spots) this.pillars.add(new Pillar(l));
        this.world.playSound(center(), "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 2.0f, 2.0f);
    }

    /** True = fertig. */
    private boolean stepPillar(Pillar p) {
        p.ticks++;
        if (p.ticks < PILLAR_WARN) {
            if (p.ticks % 2 == 0) {                                     // leuchtender Kreis am Boden
                int n = 18;
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * i / n;
                    this.world.spawnParticle(Particle.DUST, p.at.clone().add(Math.cos(a) * PILLAR_R, 0.1, Math.sin(a) * PILLAR_R),
                            1, 0, 0, 0, 0, GOLD);
                }
                this.world.spawnParticle(Particle.END_ROD, p.at.clone().add(0, 0.2, 0), 1, 0.4, 0.05, 0.4, 0.01);
            }
            if (p.ticks % 10 == 0) {
                this.world.playSound(p.at, "minecraft:block.note_block.chime", SoundCategory.HOSTILE, 1.0f, 0.8f + p.ticks / 40f);
            }
            return false;
        }
        if (p.ticks == PILLAR_WARN) {                                   // Einschlag
            Location base = p.at.clone();
            base.setYaw(0);
            base.setPitch(0);
            float w = (float) (PILLAR_R * 2);
            p.display = this.world.spawn(base, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock(Material.WHITE_STAINED_GLASS.createBlockData());
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(2.0f);
                e.setTransformation(new Transformation(new Vector3f(-w / 2, 0, -w / 2), new AxisAngle4f(),
                        new Vector3f(w, PILLAR_HEIGHT, w), new AxisAngle4f()));
            });
            this.world.spawnParticle(Particle.FLASH, p.at.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
            this.world.spawnParticle(Particle.END_ROD, p.at.clone().add(0, 3, 0), 40, 0.6, 3.0, 0.6, 0.05);
            this.world.playSound(p.at, "minecraft:item.trident.thunder", SoundCategory.HOSTILE, 1.0f, 1.5f);
            if (this.fight.damage() != null) {                            // AR21: die Saeule brennt sich durch die Einrichtung
                this.fight.damage().breakColumn(p.at, dmg("pillar-radius", PILLAR_R), (int) this.floor,
                        (int) this.floor + PILLAR_HEIGHT);
            }
            this.world.playSound(p.at, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 1.5f, 2.0f);
            de.patrick.forgottenruins.lab.LabZones.circle(this.body, p.at, PILLAR_R + 0.3);             // 0.84 Labor: Lichtsaeule
            for (Player pl : this.world.getPlayers()) {
                if (!fair(pl)) continue;
                Location l = pl.getLocation();
                double dx = l.getX() - p.at.getX(), dz = l.getZ() - p.at.getZ();
                if (dx * dx + dz * dz <= (PILLAR_R + 0.3) * (PILLAR_R + 0.3) && l.getY() >= this.floor - 1
                        && l.getY() <= this.floor + PILLAR_HEIGHT) {
                    hurt(pl, this.cfg.pillarDamage());
                }
            }
            return false;
        }
        if (p.ticks == PILLAR_WARN + 3 && p.display != null) {          // Saeule wird schmal und verschwindet
            p.display.setInterpolationDelay(0);
            p.display.setInterpolationDuration(10);
            p.display.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(0.01f, PILLAR_HEIGHT, 0.01f), new AxisAngle4f()));
        }
        if (p.ticks >= PILLAR_WARN + 14) {
            if (p.display != null) p.display.remove();
            return true;
        }
        return false;
    }

    // =====================================================================
    // 5) Schutzwirbel
    // =====================================================================

    private void shieldParticles() {
        Location c = center();
        double r = this.diameters[0] / 2 + 0.4;
        for (int i = 0; i < 3; i++) {
            double a = this.age * 0.5 + i * Math.PI * 2 / 3;
            this.world.spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a) * r, Math.sin(this.age * 0.3 + i) * 1.2, Math.sin(a) * r),
                    1, 0, 0, 0, 0);
        }
    }

    // =====================================================================
    // 6) Blick des Waechters
    // =====================================================================

    private static final class Gaze {
        float yaw;
        final float sweep;
        /** Hoehenaenderung je waagrechtem Block (negativ: nach unten). */
        double slope = -0.4;
        BlockDisplay beam;
        final Map<UUID, Integer> lastHit = new HashMap<>();

        Gaze(float yaw, float sweep) {
            this.yaw = yaw;
            this.sweep = sweep;
        }
    }

    private final int GAZE_WINDUP;
    private static final float GAZE_SWEEP_DEG = 150f;
    private static final float BEAM_WIDTH = 0.45f;

    private void tickGaze(Player t) {
        double high = this.airHeight;                                   // B1: der Strahl kommt aus der Luft
        if (this.attackTicks <= GAZE_WINDUP) {
            hoverTo(null, 0, high, this.climbRate);
            if (t != null) this.alignDir = de.patrick.forgottenruins.lab.LabZones.aim(this.body, t.getEyeLocation()).toVector().subtract(center().toVector()).normalize();
            if (this.attackTicks % 4 == 0) this.world.spawnParticle(Particle.END_ROD, center(), 6, 0.5, 0.5, 0.5, 0.02);
            if (this.attackTicks == GAZE_WINDUP) {
                Vector d = t == null ? new Vector(0, 0, 1) : de.patrick.forgottenruins.lab.LabZones.aim(this.body, t.getLocation()).toVector().subtract(center().toVector());
                float toTarget = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
                float dirSign = ThreadLocalRandom.current().nextBoolean() ? 1f : -1f;
                float total = GAZE_SWEEP_DEG * dirSign;
                this.gaze = new Gaze(toTarget - total / 2, total / Math.max(1, this.cfg.gazeTicks()));
                // Neigung so, dass der Strahl das Ziel auf Brusthoehe trifft (mindestens 5 Bloecke entfernt)
                double horiz = Math.max(5.0, Math.hypot(d.getX(), d.getZ()));
                this.gaze.slope = (this.floor + 1.3 - center().getY()) / horiz;
                Location c = center();
                c.setYaw(0);
                c.setPitch(0);
                this.gaze.beam = this.world.spawn(c, BlockDisplay.class, e -> {
                    e.setPersistent(false);
                    e.setBlock(Material.WHITE_STAINED_GLASS.createBlockData());
                    e.setBrightness(new Display.Brightness(15, 15));
                    e.setViewRange(3.0f);
                    e.setTeleportDuration(1);
                });
                this.world.playSound(c, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 2.0f, 1.8f);
                this.world.playSound(c, "minecraft:entity.guardian.attack", SoundCategory.HOSTILE, 2.0f, 0.6f);
            }
            return;
        }
        hoverTo(null, 0, high, this.climbRate);
        Gaze g = this.gaze;
        if (g == null) { endAttack(); return; }
        g.yaw += g.sweep;
        Location origin = center();
        double rad = Math.toRadians(g.yaw);
        Vector dir = new Vector(-Math.sin(rad), g.slope, Math.cos(rad)).normalize();
        this.alignDir = dir.clone();
        RayTraceResult hit = this.world.rayTraceBlocks(origin, dir, 48, FluidCollisionMode.NEVER, true);
        double len = hit == null ? 48 : hit.getHitPosition().distance(origin.toVector());
        // Strahl als langes, leuchtendes Glas-Display
        Quaternionf q = new Quaternionf().rotationTo(0, 0, 1, (float) dir.getX(), (float) dir.getY(), (float) dir.getZ());
        Vector3f off = q.transform(new Vector3f(-BEAM_WIDTH / 2, -BEAM_WIDTH / 2, 0));
        if (g.beam != null) {
            Location bl = origin.clone();
            bl.setYaw(0);
            bl.setPitch(0);
            g.beam.teleport(bl);
            g.beam.setInterpolationDelay(0);
            g.beam.setInterpolationDuration(1);
            g.beam.setTransformation(new Transformation(off, q, new Vector3f(BEAM_WIDTH, BEAM_WIDTH, (float) len), new Quaternionf()));
        }
        for (double s = 1.0; s < len; s += 1.2) {
            this.world.spawnParticle(Particle.END_ROD, origin.clone().add(dir.clone().multiply(s)), 1, 0.05, 0.05, 0.05, 0);
        }
        if (hit != null) this.world.spawnParticle(Particle.LAVA, hit.getHitPosition().toLocation(this.world), 1, 0.1, 0.1, 0.1, 0);
        // Treffer: Abstand zum Strahl, nur vor dem ersten Block (Saeulen schuetzen)
        Vector o = origin.toVector();
        de.patrick.forgottenruins.lab.LabZones.beam(this.body, origin, dir, len, 0.9);                  // 0.84 Labor: Blick-Strahl
        for (Player p : this.world.getPlayers()) {
            if (!fair(p)) continue;
            for (Vector pt : new Vector[] {p.getLocation().toVector().add(new Vector(0, 0.4, 0)), p.getLocation().toVector().add(new Vector(0, 1.4, 0))}) {
                Vector rel = pt.clone().subtract(o);
                double along = rel.dot(dir);
                if (along < 0 || along > len) continue;
                double dist = rel.clone().subtract(dir.clone().multiply(along)).length();
                if (dist > 0.9) continue;
                Integer last = g.lastHit.get(p.getUniqueId());
                if (last == null || this.attackTicks - last >= 8) {
                    g.lastHit.put(p.getUniqueId(), this.attackTicks);
                    hurt(p, this.cfg.gazeDamage());
                    p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, false, true));
                    p.setFireTicks(Math.max(p.getFireTicks(), 40));
                }
                break;
            }
        }
        if (this.attackTicks % 6 == 0) this.world.playSound(origin, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.5f, 2.0f);
        if (this.attackTicks >= GAZE_WINDUP + this.cfg.gazeTicks()) {
            if (g.beam != null) g.beam.remove();
            this.gaze = null;
            endAttack();
        }
    }

    // =====================================================================
    // 7) Alle Augen oeffnen sich (wegsehen!)
    // =====================================================================

    private final int EYES_WINDUP;
    /** Cosinus des Blickwinkels, ab dem man ihn "ansieht" (etwa 35 Grad). */
    private static final double LOOK_COS = 0.82;

    private void tickEyes(List<Player> players) {
        if (this.attackTicks < EYES_WINDUP) {
            hoverTo(null, 0, this.airHeight, this.climbRate);
            if (this.attackTicks % 6 == 0) this.world.spawnParticle(Particle.END_ROD, center(), 8, 1.2, 1.2, 1.2, 0.02);
            if (this.attackTicks % 8 == 0) {
                for (Player p : players) p.sendActionBar(Component.text("Wende den Blick ab!", TEXT));
            }
            return;
        }
        if (this.attackTicks == EYES_WINDUP) {
            setRingModel(RING_LIT, true);
            this.eyeHits.clear();
            Location c = center();
            this.world.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.WHITE);
            this.world.playSound(c, "minecraft:block.end_portal.spawn", SoundCategory.HOSTILE, 1.0f, 1.6f);
        }
        if (this.attackTicks % 5 == 0) {
            Location c = center();
            for (Player p : players) {
                Location eye = p.getEyeLocation();
                Vector to = c.toVector().subtract(eye.toVector());
                double dist = to.length();
                if (dist < 0.5) continue;
                double look = eye.getDirection().dot(to.multiply(1.0 / dist));
                if (look < LOOK_COS || !p.hasLineOfSight(this.body)) continue;
                hurt(p, this.cfg.eyesDamage());
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, this.cfg.blindTicks(), 0, false, false, true));
                this.eyeHits.merge(p.getUniqueId(), 1, Integer::sum);
            }
        }
        // B1: Waehrend niemand hinsehen darf, sinkt er zu einem Spieler hinab ...
        if (this.eyesGoal == null && !players.isEmpty()) {
            Player p = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            this.eyesGoal = nearSpot(p, 3.5);
            this.attackTarget = p;
        }
        double horizontal = this.eyesGoal == null ? 0 : Math.max(0.25, this.cfg.driftSpeed()[2] * 3);
        double descend = Math.max(this.climbRate, (this.airHeight - this.groundHeight) / Math.max(1.0, this.cfg.eyesTicks() * 0.7));
        hoverTo(this.eyesGoal, horizontal, this.groundHeight, descend);
        if (this.attackTicks % 10 == 0) this.world.playSound(center(), "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.2f, 0.6f);
        if (this.attackTicks >= EYES_WINDUP + this.cfg.eyesTicks()) {
            // ... und setzt sofort einen Bodenangriff ein (Rad erst ab Phase 2 freigeschaltet, "Alle Augen" kommt in 3)
            Player target = this.attackTarget != null && this.attackTarget.isValid() ? this.attackTarget : nearest(players);
            endAttack();
            if (target == null) return;
            this.fromEyes = true;
            startAttack(ThreadLocalRandom.current().nextBoolean() ? FREE_FALL : WHEEL, target);
        }
    }

    /** Koerper-Position seitlich neben dem Spieler (in der Arena), auf Bodenhoehe. */
    private Location nearSpot(Player p, double dist) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double x = p.getX() + Math.cos(a) * dist, z = p.getZ() + Math.sin(a) * dist;
            Location l = new Location(this.world, x, this.floor + 1, z);
            if (this.fight.contains(l) && l.getBlock().isPassable()) return bodyLocation(x, z, this.groundHeight);
        }
        return bodyLocation(p.getX(), p.getZ(), this.groundHeight);
    }

    // =====================================================================
    // B1: Bodenangriffe
    // =====================================================================

    /**
     * Heilige Druckwelle: 0 Ausholen in der Luft, 1 Teleport ueber das Ziel und kurz haengen (Schatten am Boden),
     * 2 Sturz, Aufprall mit Welle, 3 unten bleiben (verwundbar), 4 wieder hinauf.
     */
    private void tickWave(Player t) {
        this.stageTicks++;
        switch (this.stage) {
            case 0 -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                if (this.stageTicks % 3 == 0) this.world.spawnParticle(Particle.END_ROD, center(), 6, 1.0, 1.0, 1.0, 0.03);
                if (this.stageTicks >= 10) {
                    if (t == null) { endAttack(); return; }
                    Location from = center();
                    this.world.spawnParticle(Particle.END_ROD, from, 40, 1.2, 1.2, 1.2, 0.06);
                    this.world.playSound(from, "minecraft:entity.illusioner.mirror_move", SoundCategory.HOSTILE, 1.5f, 1.2f);
                    this.hover = this.airHeight;
                    Location above = bodyLocation(t.getX(), t.getZ(), this.hover);
                    if (this.fight.contains(above)) this.body.teleport(above);
                    this.world.spawnParticle(Particle.FLASH, center(), 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
                    this.world.playSound(center(), "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.8f, 1.6f);
                    next(1);
                }
            }
            case 1 -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                shadow();
                if (this.stageTicks >= this.waveWarn) {
                    this.world.playSound(center(), "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 2.0f, 0.6f);
                    next(2);
                }
            }
            case 2 -> {
                shadow();
                hoverTo(null, 0, this.groundHeight, this.fallRate);
                if (this.hover <= this.groundHeight + 0.01) {
                    impact();
                    next(3);
                }
            }
            case 3 -> {
                hoverTo(null, 0, this.groundHeight, this.climbRate);
                if (this.stageTicks >= this.groundLinger) next(4);
            }
            default -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                if (this.hover >= this.airHeight - 0.01 || this.vBlocked) endAttack();
            }
        }
    }

    /**
     * Das Rad loest sich: 0 hinab zum Boden, 1 Rad aufladen, 2 Rad fliegt (Bumerang), 3 kurz unten bleiben, 4 hinauf.
     */
    private void tickWheel(Player t) {
        this.stageTicks++;
        switch (this.stage) {
            case 0 -> {
                hoverTo(null, 0, this.groundHeight, Math.max(this.climbRate, 0.35));
                if (this.stageTicks % 3 == 0) this.world.spawnParticle(Particle.CRIT, center(), 4, 1.2, 1.2, 1.2, 0.1);
                if (this.hover <= this.groundHeight + 0.01) next(1);
            }
            case 1 -> {
                hoverTo(null, 0, this.groundHeight, this.climbRate);
                if (this.stageTicks % 2 == 0) this.world.spawnParticle(Particle.CRIT, center(), 8, 1.5, 1.5, 1.5, 0.2);
                if (this.stageTicks >= (this.fromEyes ? 6 : 12)) {
                    if (t == null) { next(4); return; }
                    launchWheel(t);
                    next(2);
                }
            }
            case 2 -> {
                hoverTo(null, 0, this.groundHeight, this.climbRate);
                if (this.thrown.isEmpty()) next(3);
            }
            case 3 -> {
                hoverTo(null, 0, this.groundHeight, this.climbRate);
                if (this.stageTicks >= this.groundLinger / 2) next(4);
            }
            default -> {
                hoverTo(null, 0, this.airHeight, this.climbRate);
                if (this.hover >= this.airHeight - 0.01 || this.vBlocked) endAttack();
            }
        }
    }

    private void next(int stage) {
        this.stage = stage;
        this.stageTicks = 0;
    }

    /** Leuchtender Schatten am Boden unter ihm: hier schlaegt er ein. */
    private void shadow() {
        if (this.age % 2 != 0) return;
        Location g = groundBelow();
        double r = this.diameters[0] / 2;
        int n = 20;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            this.world.spawnParticle(Particle.DUST, g.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0, GOLD);
        }
        this.world.spawnParticle(Particle.END_ROD, g.clone().add(0, 0.2, 0), 2, r / 2, 0.02, r / 2, 0.01);
    }

    /** Aufprall: Schaden direkt darunter, Welle aus dem Aufprall, Staub und Klang. */
    private void impact() {
        Location g = groundBelow();
        double r = this.diameters[0] / 2;
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, g, r);                                 // 0.84 Labor: Aufprall
        for (Player p : this.world.getPlayers()) {
            if (!fair(p)) continue;
            Location l = p.getLocation();
            double dx = l.getX() - g.getX(), dz = l.getZ() - g.getZ();
            if (dx * dx + dz * dz <= r * r && l.getY() >= this.floor - 1 && l.getY() <= this.floor + 3) {
                hurt(p, this.impactDamage);
                p.setVelocity(new Vector(dx, 0, dz).normalize().multiply(0.8).setY(0.6));
            }
        }
        this.waves.add(new Wave(g, this.cfg.waveRadius(), 0.45));
        this.world.spawnParticle(Particle.FLASH, g.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
        this.world.spawnParticle(Particle.END_ROD, g.clone().add(0, 0.5, 0), 60, r, 0.3, r, 0.15);
        this.world.spawnParticle(Particle.BLOCK, g.clone().add(0, 0.2, 0), 50, r, 0.1, r, 0,
                g.clone().add(0, -0.5, 0).getBlock().getBlockData());
        this.world.playSound(g, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.2f, 1.6f);
        this.world.playSound(g, "minecraft:block.beacon.deactivate", SoundCategory.HOSTILE, 2.0f, 1.6f);
        this.world.playSound(g, "minecraft:entity.evoker.cast_spell", SoundCategory.HOSTILE, 1.5f, 1.2f);
    }

    // =====================================================================
    // B1: nach 5 Herzen Schaden weg
    // =====================================================================

    /** Treffer, der wirklich Schaden macht (von BossManager). Ab {@code evade-damage} teleportiert er sich weg. */
    void onHurt(double amount) {
        if (this.evadeDamage <= 0 || amount <= 0) return;
        this.damageTaken += amount;
        if (this.damageTaken >= this.evadeDamage) {
            this.damageTaken = 0;
            this.evadePending = true;                                   // im naechsten Tick (nicht mitten im Schadensereignis)
        }
    }

    private void evade(List<Player> players) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        // Bodenangriff abbrechen; ein fliegendes Rad kehrt zur neuen Stelle zurueck
        if (this.attack != null && !this.attack.equals(LIGHT_BALLS) && !this.attack.equals(PILLARS)) {
            if (this.gaze != null) {
                if (this.gaze.beam != null) this.gaze.beam.remove();
                this.gaze = null;
            }
            for (Wheel w : this.thrown) w.returning = true;
            endAttack();
        }
        teleport(players);
        this.teleportTicks = this.cfg.teleportTicks()[this.cfg.phaseIndex(this.phase)];
    }

    // =====================================================================
    // Effekte, Umgebung
    // =====================================================================

    private void tickEffects() {
        for (Iterator<LightBall> it = this.balls.iterator(); it.hasNext(); ) {
            LightBall b = it.next();
            if (!b.display.isValid() || stepBall(b)) {
                b.display.remove();
                it.remove();
            }
        }
        this.waves.removeIf(this::stepWave);
        for (Iterator<Pillar> it = this.pillars.iterator(); it.hasNext(); ) {
            if (stepPillar(it.next())) it.remove();
        }
        for (Iterator<Wheel> it = this.thrown.iterator(); it.hasNext(); ) {
            if (stepWheel(it.next())) it.remove();
        }
    }

    private void ambient() {
        Location c = center();
        if (this.age % 3 == 0) this.world.spawnParticle(Particle.END_ROD, c, 1, 0.3, 0.3, 0.3, 0.01);
        if (this.age % 5 == 0) this.world.spawnParticle(Particle.DUST, c, 2, this.diameters[0] / 3, this.diameters[0] / 3,
                this.diameters[0] / 3, 0, WHITE);
        if (this.age % 120 == 0) this.world.playSound(c, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.5f, 1.4f);
    }
}
