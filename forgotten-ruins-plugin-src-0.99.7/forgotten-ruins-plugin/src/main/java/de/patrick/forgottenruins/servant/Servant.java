package de.patrick.forgottenruins.servant;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ein Diener (Phase 6.3): lebendiger Engel oder Teufel in Gestalt der mittleren Statuen, aber kleiner, in der Himmels-
 * bzw. Hoellenfassung und mit eigenen Haltungen (bereit, Schritte, Ausholen, Zuschlagen).
 * <p>
 * Koerper ist wie bei den Statuen ein unsichtbarer Zombie (Trefferbox, Wegfindung) ohne eigene KI; jedes Koerperteil
 * ist ein Item-Display. Diener erstarren nicht, wenn man sie ansieht, und nehmen normalen Waffenschaden.
 * Jeder Diener hat genau eine Faehigkeit ({@link Ability}).
 */
public final class Servant {

    /** Die eine Faehigkeit eines Dieners, festgelegt durch Figur und Variante. */
    public enum Ability {
        LIGHT_BALLS("Lichtbälle"), SHOCKWAVE("Druckwelle"), SWORD("Schwert"),
        CLAWS("Klauen"), FIRE_RING("Feuerkreis"), FIRE_TRAIL("Feuerschweif"),
        // Paket G (D1-D8)
        GATLING("Lichtsalve"), DIVE("Sturzflug"), PULL("Sog"), THRUST("Stoß"),
        LEAP("Sprungangriff"), VOLCANO("Vulkan"), BREATH("Feueratem"),
        // Phase 4 (DI1-DI6): Figuren V3-V5
        SHIELD("Schutzschild"), BLINK("Teleport"), HEAL_SONG("Heil-Lied"), HARM_SONG("Schadens-Lied"),
        HALBERD("Hellebarde"), WHIRL("Wirbel"),
        PLUNGE("Sturzangriff"), SLAM("Flächenschlag"), CLUB_THROW("Keulenwurf"), POTION("Trankwurf");

        private final String displayName;

        Ability(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return this.displayName;
        }

        public static Ability of(StatueKind kind, int variant) {
            return all(kind, variant).getFirst();
        }

        /**
         * Alle Faehigkeiten eines normalen Dieners (Paket G, Phase 4). Die erste bestimmt die Bewegung.
         * Engel: v0 Lichtbaelle + Salve, v1 Druckwelle + Sturzflug + Sog, v2 Schwert + Stoss,
         *        v3 Schild + Teleport, v4 Schadens-Lied + Heil-Lied, v5 Hellebarde + Wirbel.
         * Teufel: v0 Klauen + Sprung, v1 Feuerkreis + Vulkan, v2 Feuerschweif + Feueratem,
         *         v3 Sturzangriff, v4 Flaechenschlag + Keulenwurf, v5 Trankwurf.
         */
        public static List<Ability> all(StatueKind kind, int variant) {
            int v = Math.floorMod(variant, 6);
            if (kind == StatueKind.ENGEL) {
                return switch (v) {
                    case 0 -> List.of(LIGHT_BALLS, GATLING);
                    case 1 -> List.of(SHOCKWAVE, DIVE, PULL);
                    case 2 -> List.of(SWORD, THRUST);
                    case 3 -> List.of(SHIELD, BLINK);
                    case 4 -> List.of(HARM_SONG, HEAL_SONG);
                    default -> List.of(HALBERD, WHIRL);
                };
            }
            return switch (v) {
                case 0 -> List.of(CLAWS, LEAP);
                case 1 -> List.of(FIRE_RING, VOLCANO);
                case 2 -> List.of(FIRE_TRAIL, BREATH);
                case 3 -> List.of(PLUNGE);
                case 4 -> List.of(SLAM, CLUB_THROW);
                default -> List.of(POTION);
            };
        }

        /** Sonderfaehigkeit mit eigener Abklingzeit (die Grundfaehigkeiten teilen sich die normale). */
        public boolean special() {
            return switch (this) {
                case HALBERD, PLUNGE, SLAM, POTION -> false;
                default -> ordinal() >= GATLING.ordinal();
            };
        }
    }

    private enum State { CHASE, WINDUP, RECOVER, DASH, BURST, FLY, CHANNEL, JUMP, BREATHE, SONG, WHIRL, PLUNGE }

    /** Phase 4: Fortbewegung. WALK laeuft (Wegfindung), HOVER schwebt auf der Stelle (Engel V3), FLY fliegt dauerhaft (Teufel V3, V5). */
    private enum Move { WALK, HOVER, FLY }

    /** Pfad der Faehigkeit in balance.yml (unter servants). */
    private static String path(Ability a) {
        return switch (a) {
            case LIGHT_BALLS -> "angel.light-balls";
            case SHOCKWAVE -> "angel.shockwave";
            case SWORD -> "angel.sword";
            case CLAWS -> "devil.claws";
            case FIRE_RING -> "devil.fire-ring";
            case FIRE_TRAIL -> "devil.fire-trail";
            case GATLING -> "angel.salvo";
            case DIVE -> "angel.dive";
            case PULL -> "angel.pull";
            case THRUST -> "angel.thrust";
            case LEAP -> "devil.leap";
            case VOLCANO -> "devil.volcano";
            case BREATH -> "devil.breath";
            case SHIELD -> "angel.shield";
            case BLINK -> "angel.teleport";
            case HEAL_SONG -> "angel.heal-song";
            case HARM_SONG -> "angel.harm-song";
            case HALBERD -> "angel.halberd";
            case WHIRL -> "angel.whirl";
            case PLUNGE -> "devil.plunge";
            case SLAM -> "devil.slam";
            case CLUB_THROW -> "devil.club-throw";
            case POTION -> "devil.potion";
        };
    }

    /** Wert einer Faehigkeit aus balance.yml (servants.<pfad>.<key>). */
    private static double val(Ability a, String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("servants." + path(a) + "." + key, def);
    }

    private static int ticks(Ability a, String key, double defSeconds) {
        return de.patrick.forgottenruins.BalanceFile.ticks("servants." + path(a) + "." + key, defSeconds);
    }

    /** Ausholen (Ticks) je Faehigkeit; so lange hebt sich der Arm weich in die Ausholpose (balance.yml: windup-ticks). */
    private static int windupTicks(Ability a) {
        int def = switch (a) {
            case LIGHT_BALLS -> 12;
            case SHOCKWAVE -> 14;
            case SWORD -> 7;
            case CLAWS -> 5;
            case FIRE_RING -> 16;
            case FIRE_TRAIL -> 12;
            case GATLING -> 8;
            case DIVE -> 8;
            case PULL -> 10;
            case THRUST -> 10;
            case LEAP -> 8;
            case VOLCANO -> 14;
            case BREATH -> 12;
            case SHIELD -> 12;
            case BLINK -> 8;
            case HEAL_SONG, HARM_SONG -> 10;
            case HALBERD -> 9;
            case WHIRL -> 10;
            case PLUNGE -> 12;
            case SLAM -> 16;
            case CLUB_THROW -> 14;
            case POTION -> 10;
        };
        return de.patrick.forgottenruins.Balance.servantTicks(path(a), "windup-ticks", def);
    }

    /** Nach dem Zuschlagen so lange in der Schlagpose verharren (Ticks, balance.yml: recover-ticks). */
    private static int recoverTicks(Ability a) {
        int def = switch (a) {
            case LIGHT_BALLS -> 8;
            case SHOCKWAVE -> 12;
            case SWORD, CLAWS -> 8;
            case FIRE_RING -> 18;
            case FIRE_TRAIL -> 14;
            case GATLING, PULL -> 10;
            case DIVE, LEAP -> 16;
            case THRUST -> 12;
            case VOLCANO -> 14;
            case BREATH -> 10;
            case SHIELD -> 10;
            case BLINK -> 4;
            case HEAL_SONG, HARM_SONG -> 6;
            case HALBERD -> 10;
            case WHIRL -> 14;
            case PLUNGE -> 20;
            case SLAM -> 16;
            case CLUB_THROW -> 12;
            case POTION -> 8;
        };
        return de.patrick.forgottenruins.Balance.servantTicks(path(a), "recover-ticks", def);
    }

    /** Engel schweben etwas ueber dem Boden. */
    private static final float ANGEL_HOVER = 0.18f, ANGEL_BOB = 0.1f;
    private static final int REPATH_INTERVAL = 10;
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);
    private static final Particle.DustOptions GOLD_DUST = new Particle.DustOptions(Color.fromRGB(255, 214, 110), 1.1f);
    private static final Particle.DustOptions EMBER_DUST = new Particle.DustOptions(Color.fromRGB(255, 70, 20), 1.1f);
    private static final Particle.DustOptions SHIELD_DUST = new Particle.DustOptions(Color.fromRGB(255, 244, 200), 0.8f);
    private static final Particle.DustOptions SONG_HEAL_DUST = new Particle.DustOptions(Color.fromRGB(150, 255, 150), 1.0f);
    private static final Particle.DustOptions SONG_HARM_DUST = new Particle.DustOptions(Color.fromRGB(150, 20, 40), 1.1f);

    private final ServantManager manager;
    private final Zombie body;
    private final StatueKind kind;
    private final int variant;
    /** Faehigkeit, zu der er gerade ausholt bzw. zuletzt ausgeholt hat. */
    private Ability ability;
    private ServantOptions opts;
    private final List<ItemDisplay> displays = new ArrayList<>();
    private final List<Integer> partIndex = new ArrayList<>();
    private ItemDisplay eyes;

    private State state = State.CHASE;
    private int stateTicks;
    private int cooldown;
    private int age;
    private float yaw;

    // Animation: zuletzt gesendete Haltung, Gierwinkel und Hoehe
    private int pose = StatueModels.LIVING_IDLE;
    private int sentPose = -1;
    private float sentYaw = Float.NaN;
    private float sentBob = Float.NaN;
    private int interpEnd;
    private int stepTicks;
    private boolean stepToggle;
    private Location lastPos;
    private Location lastSynced;
    private int flashTicks;

    // Sprint mit Feuerschweif
    private Vector dashDir;
    private double dashLeft, dashSinceTrail;
    private final Set<UUID> dashHit = new HashSet<>();
    /** D5: der Sprint ist ein Schwertstoss (kein Feuer). */
    private boolean dashThrust;

    // Paket G
    /** Spielalter, ab dem eine Sonderfaehigkeit wieder bereit ist. */
    private final java.util.EnumMap<Ability, Integer> readyAt = new java.util.EnumMap<>(Ability.class);
    private int shotsLeft;
    private Player channelTarget;
    /** D3 Sturzflug / D6 Sprung: Phase, Start, Ziel, Fortschritt. */
    private int flyStage;
    private Location flyFrom, flyTo;
    private int flyTicks, flyDuration;
    private double flyHeight;

    // Phase 4
    private final Move move;
    /** DI1: Schild, das ein Engel V3 diesem Diener gegeben hat (Restdauer in Ticks). */
    private int shieldTicks;
    /** DI1: Verbuendeter, den der Engel V3 gerade abschirmen will. */
    private Servant shieldFor;
    /** DI2: laufendes Lied, Takt, Ticks ohne Wirkung. */
    private Ability song;
    private int songNote, songIdle;
    /** DI2: Spieler, der das Lied gerade unterbrochen hat (wird im naechsten Tick ausgewertet). */
    private Player songBreaker;
    /** 0.29.1: Gabriel teleportiert sich nach jedem Treffer weg (Spieler, Zeitpunkt des naechsten moeglichen). */
    private Player hitBreaker;
    private int nextHitBlink;
    /** 0.29.1 DI4: Sturzflug als Bogen (Bezier) und Neigung der Figur in Grad (positiv = Nase nach unten). */
    private Vector swoopP0, swoopP1, swoopP2;
    private double swoopT;
    private float pitch, sentPitch = Float.NaN;
    /**
     * 0.29.2: Skelett. Das Plugin rechnet Zwischenhaltungen selbst (jedes Gelenk fuer sich, Kette neu verknuepft),
     * damit Gehaltenes (Dreizack, Hellebarde) bei grossen Drehungen nicht von der Hand abreisst oder sich teilt.
     */
    private de.patrick.forgottenruins.statue.Rig rig;
    private org.joml.Quaternionf[] rigQ, rigFromQ, sentQ;
    private org.joml.Vector3f[] rigT, rigFromT;
    private int rigPose = -1, blendTick, blendTicks;
    /** 0.29.5: Server-Tick des letzten Treffers (fuer Raphaels Schild), -1 = nie getroffen. */
    private long lastHurtTick = -1;
    /** 0.29.5: Raphael schwebt langsam hin und her (Ziel der Drift, Restzeit). */
    private Location driftTo;
    private int driftTicks;
    /** DI4/DI6: Flugbahn um das Ziel (Winkel, Richtung). */
    private double orbit = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
    private int orbitDir = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
    /** DI5: geworfene Keule (null = in der Hand). */
    private ThrownClub club;
    /** SH3 (0.49.0): Rauferei. Mob oder anderer Teufel, mit dem sich dieser Teufel gerade pruegelt (null = keiner). */
    private LivingEntity brawl;
    /** 0.82: Gegner in der Arena (Spieler, Teufel oder Mob) – der naechste, hoechstens {@code fight-seconds} lang. */
    private LivingEntity foe;
    /** Ticks im Nahkampf mit {@link #foe} bzw. seit der Wahl (fuer die Hoechstdauer). */
    private int foeFight, foeChase;
    /** Zuletzt bekaempfte Gegner: UUID -> Alter, bis zu dem er nicht wieder gewaehlt wird. */
    private final java.util.Map<UUID, Integer> foeRest = new java.util.HashMap<>();
    private int foeTick = -1;
    private int brawlCooldown, brawlSwing;
    /** SH3: gerade trifft ein Rauferei-Schlag (damit der Schaden an anderen Teufeln durchgeht, mit 25 %). */
    private boolean brawlHitting;
    /** SH4: Ticks bis zum naechsten Schlendern (Teufel draussen ohne Ziel). */
    private int strollIn = 40 + ThreadLocalRandom.current().nextInt(100);
    private static final int BRAWL_SWING_TICKS = 10, BRAWL_HIT_TICK = 4;

    Servant(ServantManager manager, Zombie body, StatueKind kind, int variant, ServantOptions opts) {
        this.manager = manager;
        this.body = body;
        this.kind = kind;
        this.variant = variant;
        this.opts = opts;
        this.ability = opts.abilities().getFirst();
        this.yaw = body.getLocation().getYaw();
        this.lastPos = body.getLocation();
        // erster Einsatz nicht sofort, aber bald
        this.cooldown = 20 + ThreadLocalRandom.current().nextInt(30);
        // Sonderfaehigkeiten nicht gleich zu Beginn
        for (Ability a : opts.abilities()) {
            if (a.special()) this.readyAt.put(a, 40 + ThreadLocalRandom.current().nextInt(60));
        }
        this.move = opts.boss() ? Move.WALK : moveOf(kind, variant);
        if (this.move != Move.WALK) body.setGravity(false);         // 0.29.1: auch Raphael schwebt wirklich
    }

    /** Fortbewegung je Figur (Phase 4). */
    private static Move moveOf(StatueKind kind, int variant) {
        int v = Math.floorMod(variant, 6);
        if (kind == StatueKind.ENGEL) return v == 3 ? Move.HOVER : Move.WALK;
        return v == 3 || v == 5 ? Move.FLY : Move.WALK;
    }

    /** Fliegt dauerhaft (keine Schwerkraft, kein Fallschaden). */
    public boolean flies() {
        return this.move == Move.FLY;
    }

    /** Schwerkraft nach einem Sprung oder Sturzflug wieder herstellen (Flieger haben nie welche). */
    private void restoreGravity() {
        this.body.setGravity(this.move == Move.WALK);
    }

    // =====================================================================
    // Displays
    // =====================================================================

    private StatueModels.Variant model() {
        return this.manager.models().servantVariant(this.kind, this.variant);     // D9: eigene Figuren der Diener
    }

    private StatueModels.Finish finish() {
        return this.kind == StatueKind.ENGEL ? StatueModels.Finish.HEAVEN : StatueModels.Finish.HELL;
    }

    void spawnDisplays() {
        removeDisplays();
        StatueModels.Variant v = model();
        Location at = displayLocation();
        boolean bright = false;                     // D9: lebendige Farben, normal beleuchtet (die Augen leuchten weiter)
        for (int i = 0; i < v.parts().size(); i++) {
            // Himmels- und Hoellenfassung sind makellos: alle Teile, auch die sonst abgebrochenen
            this.displays.add(spawnPart(at, v.parts().get(i).model(finish()), bright));
            this.partIndex.add(i);
        }
        if (v.eyesModel() != null && !v.eyeLivingPoses().isEmpty()) this.eyes = spawnPart(at, v.eyesModel(), true);
        this.lastSynced = at;
        de.patrick.forgottenruins.statue.Rig r = this.manager.models().servantRig(this.kind, this.variant);
        this.rig = r != null && r.partCount() == v.parts().size() && r.poseCount() >= v.livingPoses().size() ? r : null;
        this.rigPose = -1;
        this.sentQ = new org.joml.Quaternionf[v.parts().size() + 1];
        this.sentPose = -1;
        applyPose(0);
    }

    private ItemDisplay spawnPart(Location at, net.kyori.adventure.key.Key model, boolean glowing) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTeleportDuration(2);
            e.setInterpolationDuration(2);
            e.setViewRange(2.0f);
            if (glowing) e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(this.manager.keyPart, PersistentDataType.STRING, this.body.getUniqueId().toString());
        });
    }

    /** DI5: Teile der Keule (club, club_head, club_spike). */
    private static boolean isClubPart(StatueModels.Variant v, int index) {
        return v.parts().get(index).name().startsWith("club");
    }

    void removeDisplays() {
        if (this.club != null) {
            this.club.remove();
            this.club = null;
        }
        for (ItemDisplay d : this.displays) d.remove();
        this.displays.clear();
        this.partIndex.clear();
        if (this.eyes != null) {
            this.eyes.remove();
            this.eyes = null;
        }
    }

    private Location displayLocation() {
        Location l = this.body.getLocation();
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    private float bob() {
        if (this.kind != StatueKind.ENGEL) return 0f;
        if (this.move == Move.HOVER) {
            // DI1: schwebt hoeher und hebt und senkt sich langsam (neuer Wert alle 5 Ticks, dazwischen weich)
            return 0.12f * (float) Math.sin((this.age / 5) * 0.45);
        }
        boolean up = this.pose == StatueModels.LIVING_STEP_A
                || (this.pose == StatueModels.LIVING_IDLE && this.stepToggle);
        return ANGEL_HOVER + (up ? ANGEL_BOB : 0f);
    }

    /**
     * Matrizen der aktuellen Haltung schicken, nur wenn sich Haltung, Hoehe oder Gierwinkel geaendert haben.
     * @param duration Interpolation fuer einen Haltungswechsel (Ticks). Eine reine Drehung laeuft mit der Restzeit
     *                 eines noch laufenden Wechsels, damit z. B. das langsame Ausholen nicht abgeschnitten wird.
     */
    private void applyPose(int duration) {
        float bob = bob();
        boolean poseChanged = this.pose != this.sentPose || bob != this.sentBob;
        boolean yawChanged = Float.isNaN(this.sentYaw) || Math.abs(wrap(this.yaw - this.sentYaw)) > 2.0f
                || Float.isNaN(this.sentPitch) || Math.abs(this.pitch - this.sentPitch) > 2.0f;
        if (!poseChanged && !yawChanged) return;
        int interp;
        if (poseChanged) {
            interp = duration;
            this.interpEnd = this.age + duration;
        } else {
            interp = Math.max(2, this.interpEnd - this.age);
        }
        StatueModels.Variant v = model();
        if (!v.hasLivingPoses()) return;
        int poseIndex = v.livingPose(this.pose);
        if (this.rig != null) {
            rigApply(poseIndex, poseChanged ? duration : interp, bob);
            this.sentPose = this.pose;
            this.sentBob = bob;
            this.sentYaw = this.yaw;
            this.sentPitch = this.pitch;
            return;
        }
        Matrix4f[] mats = v.livingPoses().get(poseIndex);
        Matrix4f base = baseMatrix(bob);
        for (int i = 0; i < this.displays.size(); i++) {
            Matrix4f m = new Matrix4f(base).mul(mats[this.partIndex.get(i)]);
            if (this.club != null && isClubPart(v, this.partIndex.get(i))) m.scale(0f);      // DI5: Keule ist geworfen
            send(this.displays.get(i), m, interp);
        }
        if (this.eyes != null && poseIndex < v.eyeLivingPoses().size()) {
            send(this.eyes, new Matrix4f(base).mul(v.eyeLivingPoses().get(poseIndex)), interp);
        }
        this.sentPose = this.pose;
        this.sentBob = bob;
        this.sentYaw = this.yaw;
        this.sentPitch = this.pitch;
    }

    /** Grundmatrix: Gier, Schweben, Neigung (Sturzflug, um die Koerpermitte), Groesse. */
    private Matrix4f baseMatrix(float bob) {
        float scale = (float) this.opts.scale();
        Matrix4f base = new Matrix4f().rotateY((float) Math.toRadians(180.0 - this.yaw)).translate(0f, bob, 0f);
        if (Math.abs(this.pitch) > 0.5f) {
            float c = scale * 1.0f;
            base.translate(0f, c, 0f).rotateX((float) Math.toRadians(-this.pitch)).translate(0f, -c, 0f);
        }
        return base.scale(scale);
    }

    // ---------------- 0.29.2: Ueberblendung ueber das Skelett ----------------

    /** Neue Zielhaltung: Ueberblendung ab der aktuellen Zwischenhaltung starten; sonst nur neu senden (Gier, Hoehe). */
    private void rigApply(int poseIndex, int duration, float bob) {
        if (this.rigQ == null || this.rigPose < 0) {
            this.rigQ = copyQ(this.rig.rotations[poseIndex]);
            this.rigT = copyT(this.rig.offsets[poseIndex]);
            this.rigPose = poseIndex;
            this.blendTicks = 0;
            sendRig(0);
            return;
        }
        if (poseIndex != this.rigPose) {
            this.rigFromQ = copyQ(this.rigQ);
            this.rigFromT = copyT(this.rigT);
            this.rigPose = poseIndex;
            this.blendTick = 0;
            this.blendTicks = Math.max(0, duration);
            if (this.blendTicks == 0) {
                this.rigQ = copyQ(this.rig.rotations[poseIndex]);
                this.rigT = copyT(this.rig.offsets[poseIndex]);
                sendRig(0);
            }
            return;                                              // den Rest erledigt tickRig()
        }
        if (!rigBlending()) sendRig(Math.max(1, Math.min(duration, 4)));
    }

    private boolean rigBlending() {
        return this.rig != null && this.blendTick < this.blendTicks;
    }

    /** Jeden Tick: naechster Schritt der Ueberblendung (sanft anfahren und abbremsen). */
    private void tickRig() {
        if (!rigBlending() || this.displays.isEmpty()) return;
        this.blendTick++;
        float x = (float) this.blendTick / this.blendTicks;
        float t = x * x * (3 - 2 * x);
        org.joml.Quaternionf[] toQ = this.rig.rotations[this.rigPose];
        org.joml.Vector3f[] toT = this.rig.offsets[this.rigPose];
        for (int i = 0; i < this.rigQ.length; i++) {
            this.rigQ[i] = new org.joml.Quaternionf(this.rigFromQ[i]).slerp(toQ[i], t);   // immer der kurze Weg
            this.rigT[i] = new org.joml.Vector3f(this.rigFromT[i]).lerp(toT[i], t);
        }
        sendRig(1);
    }

    /** Kette aus der aktuellen Zwischenhaltung verknuepfen und jedes Teil als fertige Zerlegung senden. */
    private void sendRig(int ticks) {
        StatueModels.Variant v = model();
        Matrix4f base = baseMatrix(bob()).mul(this.rig.prefix);
        int n = this.rig.partCount();
        Matrix4f[] g = new Matrix4f[n];
        for (int i = 0; i < n; i++) {
            Matrix4f local = new Matrix4f().translation(this.rigT[i]).rotate(this.rigQ[i]);
            int par = this.rig.parents[i];
            g[i] = par < 0 ? local : new Matrix4f(g[par]).mul(local);   // Eltern stehen immer vor den Kindern
        }
        for (int i = 0; i < this.displays.size(); i++) {
            int idx = this.partIndex.get(i);
            if (idx >= n) continue;
            if (this.club != null && isClubPart(v, idx)) {               // DI5: Keule ist geworfen
                ItemDisplay d = this.displays.get(i);
                d.setInterpolationDuration(0);
                d.setInterpolationDelay(0);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
                        new org.joml.Vector3f(), new org.joml.Quaternionf()));
                continue;
            }
            sendDecomposed(i, this.displays.get(i), new Matrix4f(base).mul(g[idx]).mul(this.rig.suffix[idx]), ticks);
        }
        if (this.eyes != null && this.rig.eyePart >= 0 && this.rig.eyeSuffix != null) {
            sendDecomposed(this.displays.size(), this.eyes, new Matrix4f(base).mul(g[this.rig.eyePart]).mul(this.rig.eyeSuffix), ticks);
        }
    }

    /**
     * Matrix als Verschiebung + Drehung + Groesse senden (eine Drehung mal gleichmaessige Groesse); so muss der
     * Client sie nicht selbst zerlegen, seine Zerlegung ist nicht eindeutig und kann springen.
     */
    private void sendDecomposed(int index, ItemDisplay d, Matrix4f m, int ticks) {
        if (this.manager.itemFlip()) m.mul(ITEM_FLIP);
        org.joml.Vector3f translation = m.getTranslation(new org.joml.Vector3f());
        org.joml.Matrix3f r = m.get3x3(new org.joml.Matrix3f());
        float s = (float) Math.cbrt(r.determinant());
        if (Math.abs(s) < 1.0E-6) return;
        org.joml.Quaternionf q = new org.joml.Quaternionf().setFromNormalized(r.scale(1.0f / s));
        org.joml.Quaternionf last = index < this.sentQ.length ? this.sentQ[index] : null;
        if (last != null && last.dot(q) < 0) q.mul(-1f);                  // gleiche Drehung, stetiges Vorzeichen
        if (index < this.sentQ.length) this.sentQ[index] = new org.joml.Quaternionf(q);
        d.setInterpolationDuration(ticks);
        d.setInterpolationDelay(0);
        d.setTransformation(new org.bukkit.util.Transformation(translation, q, new org.joml.Vector3f(s, s, s), new org.joml.Quaternionf()));
    }

    private static org.joml.Quaternionf[] copyQ(org.joml.Quaternionf[] a) {
        org.joml.Quaternionf[] c = new org.joml.Quaternionf[a.length];
        for (int i = 0; i < a.length; i++) c[i] = new org.joml.Quaternionf(a[i]);
        return c;
    }

    private static org.joml.Vector3f[] copyT(org.joml.Vector3f[] a) {
        org.joml.Vector3f[] c = new org.joml.Vector3f[a.length];
        for (int i = 0; i < a.length; i++) c[i] = new org.joml.Vector3f(a[i]);
        return c;
    }

    private void send(ItemDisplay d, Matrix4f m, int duration) {
        if (this.manager.itemFlip()) m.mul(ITEM_FLIP);
        d.setInterpolationDuration(duration);
        d.setInterpolationDelay(0);
        d.setTransformationMatrix(m);
    }

    /** Matrizen neu schicken (z. B. nach /fr debug itemflip). */
    public void refresh() {
        this.sentPose = -1;
        if (this.rig != null && this.rigQ != null) {
            sendRig(0);
            return;
        }
        applyPose(0);
    }

    private void syncDisplays() {
        Location at = displayLocation();
        if (this.lastSynced != null && this.lastSynced.getWorld() == at.getWorld()
                && this.lastSynced.distanceSquared(at) < 1.0E-6) return;
        for (ItemDisplay d : this.displays) d.teleport(at);
        if (this.eyes != null) this.eyes.teleport(at);
        this.lastSynced = at;
    }

    /** Getroffen: kurz rot umrandet. */
    void flash() {
        if (this.flashTicks == 0) {
            for (ItemDisplay d : this.displays) {
                d.setGlowColorOverride(Color.fromRGB(255, 40, 30));
                d.setGlowing(true);
            }
        }
        this.flashTicks = 5;
    }

    private void tickFlash() {
        if (this.flashTicks > 0 && --this.flashTicks == 0) {
            for (ItemDisplay d : this.displays) d.setGlowing(false);
        }
    }

    // =====================================================================
    // Ziel
    // =====================================================================

    public UUID targetId() {
        String id = this.body.getPersistentDataContainer().get(this.manager.keyTarget, PersistentDataType.STRING);
        return id == null ? null : UUID.fromString(id);
    }

    public void setTarget(Player p) {
        PersistentDataContainer pdc = this.body.getPersistentDataContainer();
        if (p == null) pdc.remove(this.manager.keyTarget);
        else pdc.set(this.manager.keyTarget, PersistentDataType.STRING, p.getUniqueId().toString());
    }

    /** Das Ziel, wenn es angreifbar ist. Sonst sucht sich der Diener den naechsten Spieler. */
    public Player target() {
        if (arenaDevil()) return arenaTarget();
        UUID id = targetId();
        Player p = id == null ? null : Bukkit.getPlayer(id);
        double range = this.opts.followRange();
        if (p != null && isFair(p) && p.getWorld() == this.body.getWorld()
                && p.getLocation().distanceSquared(this.body.getLocation()) <= range * range) {
            return p;
        }
        if (this.age % 10 != 0 && id == null) return null;
        Player best = nearestPlayer(range);
        setTarget(best);
        return best;
    }

    /**
     * 0.52.2: Teufel in der Arena (Wellen und von Satan geworfene) haben feste Abstaende: Ein Spieler naeher als
     * {@code player-lock} (12) wird zum Ziel und bleibt es, bis er weiter als {@code player-lose} (20) weg ist.
     * Andere Teufel und Mobs nur ohne Spieler-Ziel (siehe {@link #updateBrawl()}), sonst laufen sie umher.
     */
    private boolean arenaDevil() {
        if (this.kind != StatueKind.TEUFEL || this.opts.boss()) return false;
        String g = group();
        return g != null && g.startsWith("fight:");
    }

    private Player arenaTarget() {
        updateFoe();
        return this.foe instanceof Player p ? p : null;
    }

    private static double af(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("servants.devil.arena.foes." + key, def);
    }

    /**
     * 0.82 (Wunsch 08.12.): Jeder Arena-Teufel geht auf den naechsten Gegner los – Spieler, anderer Teufel oder Mob – und
     * kaempft hoechstens {@code fight-seconds} (8) mit ihm, dann sucht er sich den naechsten (den alten erst nach
     * {@code rest-seconds} wieder). Kommt ein Spieler auf {@code player-close} (2) Bloecke heran oder trifft ihn, springt
     * er sofort auf den Spieler um. Einmal pro Tick.
     */
    private void updateFoe() {
        if (this.foeTick == this.age) return;
        this.foeTick = this.age;
        Location me = this.body.getLocation();
        // Spieler direkt daneben hat Vorrang
        Player close = nearestPlayer(af("player-close", 2));
        if (close != null && close != this.foe) {
            setFoe(close);
            return;
        }
        LivingEntity f = this.foe;
        if (f != null && (!f.isValid() || f.isDead() || f.getWorld() != this.body.getWorld()
                || (f instanceof Player p && !isFair(p)))) {
            f = null;
            this.foe = null;
        }
        if (f != null) {
            double reach = 3.5 * sizeFactor() + f.getWidth() / 2;
            if (f.getLocation().distanceSquared(me) <= reach * reach) this.foeFight++;
            else this.foeChase++;
            int fightMax = (int) Math.round(af("fight-seconds", 8) * 20);
            int chaseMax = (int) Math.round(af("chase-seconds", 12) * 20);
            if (this.foeFight < fightMax && this.foeChase < chaseMax) return;
            // genug gekaempft: weiter zum naechsten
            this.foeRest.put(f.getUniqueId(), this.age + (int) Math.round(af("rest-seconds", 5) * 20));
            this.foe = null;
        }
        if (f == null && this.age % 5 != 0) return;   // ohne Gegner nur alle 5 Ticks suchen
        setFoe(nearestFoe());
    }

    private void setFoe(LivingEntity f) {
        if (f != this.foe) {
            this.foeFight = 0;
            this.foeChase = 0;
            this.brawlSwing = 0;
        }
        this.foe = f;
        if (f instanceof Player p) {
            setTarget(p);
            if (this.brawl != null) endBrawl();
        } else {
            if (targetId() != null) setTarget(null);
        }
    }

    /** Naechster Gegner in der Arena: Spieler, Arena-Teufel oder fremder Mob (nicht die Zuschauer, nicht der Boss). */
    private LivingEntity nearestFoe() {
        double range = af("range", 64);
        Location me = this.body.getLocation();
        this.foeRest.values().removeIf(t -> t <= this.age);
        LivingEntity best = null, rested = null;
        double bestD = range * range, restD = range * range;
        for (Player p : this.body.getWorld().getPlayers()) {
            if (!isFair(p)) continue;
            double d = p.getLocation().distanceSquared(me) * af("player-preference", 1.0);
            if (this.foeRest.containsKey(p.getUniqueId())) {
                if (d < restD) { restD = d; rested = p; }
            } else if (d < bestD) { bestD = d; best = p; }
        }
        if (af("devils", 1) > 0) {
            for (Entity e : this.body.getNearbyEntities(range, 12, range)) {
                if (!(e instanceof org.bukkit.entity.Mob m) || !m.isValid() || m.isDead() || !this.manager.brawlTarget(m)) continue;
                Servant o = this.manager.get(m.getUniqueId());
                if (o != null && !o.arenaDevil()) continue;            // nur Teufel aus dem Kampf, keine fremden Diener
                double d = m.getLocation().distanceSquared(me);
                if (this.foeRest.containsKey(m.getUniqueId())) {
                    if (d < restD) { restD = d; rested = m; }
                } else if (d < bestD) { bestD = d; best = m; }
            }
        }
        return best != null ? best : rested;
    }

    /** 0.99.2: Diener dieser Gruppen (draussen im Himmel) waehlen keine Spieler, fuer die das hier true liefert. */
    public static volatile java.util.function.BiPredicate<String, Player> OFF_LIMITS = (g, p) -> false;

    private Player nearestPlayer(double range) {
        Player best = null;
        double bestD = range * range;
        String g = group();
        for (Player p : this.body.getWorld().getPlayers()) {
            if (!isFair(p)) continue;
            if (g != null && OFF_LIMITS.test(g, p)) continue;
            double d = p.getLocation().distanceSquared(this.body.getLocation());
            if (d <= bestD) { bestD = d; best = p; }
        }
        return best;
    }

    /** Spieler, die angegriffen werden: Ueberleben oder Abenteuer, am Leben. */
    static boolean isFair(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    public String group() {
        return this.body.getPersistentDataContainer().get(this.manager.keyGroup, PersistentDataType.STRING);
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /** 0.59.1: fester Standplatz (Balkon/Empore): kein Laufen, nach Rueckstoss sofort zurueck; null = frei. */
    private Location anchor;

    /**
     * AR3 (0.60): Posten im Ophaniel-Kampf: "balcony" (Schuss-Engel auf den Balkonen) oder "choir" (Chor-Engel auf der
     * Empore); null = einfach verankert (Testbefehl). Posten nutzen eigene Werte unter bosses.ophaniel.posts.
     */
    private String post;

    /** Verankern (AR3-Test): der Diener bleibt an dieser Stelle stehen und greift nur von dort an. */
    public void anchor(Location at) {
        anchor(at, null);
    }

    /** AR3 (0.60): fest auf einen Posten (Balkon oder Empore) stellen; kein Laufen, Teleportieren oder Fliegen. */
    public void anchor(Location at, String post) {
        this.post = at == null ? null : post;
        this.anchor = at == null ? null : at.clone();
        if (at != null) {
            this.body.getPathfinder().stopPathfinding();
            this.body.teleport(at);
        }
    }

    public boolean anchored() {
        return this.anchor != null;
    }

    // ---------------- AR17/AR19 (0.64): betende Engel im Auftakt des Ophaniel-Kampfs ----------------

    /** 0 = normal, 1 = betet (verbeugt, regungslos), 2 = steht auf und schaut zu {@link #watch} (greift noch nicht an). */
    private int devotion;
    private Player watch;

    /**
     * AR17: an dieser Stelle in den Baenken beten: verankert, Blick nach {@code yaw}, Oberkoerper um {@code bow} Grad
     * nach vorn geneigt, unverwundbar, keine Faehigkeiten.
     */
    public void pray(Location at, float yaw, float bow) {
        anchor(at, null);
        this.yaw = yaw;
        this.pitch = bow;
        this.devotion = 1;
        setTarget(null);
        this.body.setInvulnerable(true);
    }

    /** AR19: aufstehen und den Spieler ansehen (greift noch nicht an). */
    public void standAndWatch(Player p) {
        if (this.devotion == 0) return;
        this.devotion = 2;
        this.watch = p;
        this.pitch = 0;
    }

    /** AR19: Gebet vorbei – der Engel greift an (verwundbar, frei beweglich, Ziel {@code target}). */
    public void release(Player target) {
        this.devotion = 0;
        this.watch = null;
        this.pitch = 0;
        this.body.setInvulnerable(false);
        anchor(null, null);
        setTarget(target);
        this.cooldown = Math.max(this.cooldown, 10);
    }

    public boolean praying() {
        return this.devotion != 0;
    }

    // ---------------- 0.65 (Wunsch 3): Ophaniel getroffen -> Engel stuermen auf den Spieler ----------------

    private static final org.bukkit.NamespacedKey RUSH = new org.bukkit.NamespacedKey("forgotten_ruins", "angel_rush");
    private int rushUntil;

    /** Schneller ({@code bonus}, z. B. 0.3 = +30 %) und direkt auf {@code p} zu, {@code ticks} lang. */
    public void rally(Player p, int ticks, double bonus) {
        if (p == null || this.devotion != 0 || this.anchor != null || !this.body.isValid()) return;
        setTarget(p);
        this.rushUntil = this.age + Math.max(1, ticks);
        var a = this.body.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
        if (a != null) {
            a.removeModifier(RUSH);
            a.addTransientModifier(new org.bukkit.attribute.AttributeModifier(RUSH, bonus,
                    org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    private boolean rushing() {
        if (this.rushUntil == 0) return false;
        if (this.age < this.rushUntil) return true;
        this.rushUntil = 0;
        var a = this.body.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
        if (a != null) a.removeModifier(RUSH);
        return false;
    }

    /** Tick im Gebet bzw. beim Zuschauen: nur stehen, drehen und atmen. */
    private void devotionTick() {
        this.age++;
        tickFlash();
        stop();
        holdAnchor();
        if (this.devotion == 2 && this.watch != null && this.watch.isValid()
                && this.watch.getWorld() == this.body.getWorld()) {
            face(this.watch.getLocation());
        }
        this.pose = StatueModels.LIVING_IDLE;
        applyPose(12);
        tickRig();
        syncDisplays();
        this.lastPos = this.body.getLocation();
    }

    /** AR3 (0.60): Posten ("balcony", "choir") oder null. */
    public String post() {
        return this.post;
    }

    // ---------------- 0.60.1: Chor (alle Chor-Engel singen gemeinsam, gefuehrt von Choir) ----------------

    /** Singt er gerade im Chor mit (vom Dirigenten gesteuert)? */
    private boolean choirLed;

    /** Chor-Engel singen nie allein, nur ueber {@link Choir}. */
    private boolean choirMember() {
        return "choir".equals(this.post);
    }

    boolean choirSinging() {
        return this.choirLed && this.state == State.SONG;
    }

    /** Der Dirigent beginnt ein Lied: Haltung des Lieds, kein eigener Ton, keine eigene Wirkung. */
    void choirSing(Ability a) {
        this.choirLed = true;
        this.song = a;
        this.songNote = 0;
        enter(State.SONG);
    }

    /** Lied zu Ende: zurueck in Ruhe. */
    void choirStop() {
        if (!this.choirLed) return;
        this.choirLed = false;
        this.song = null;
        enter(State.RECOVER);
    }

    /** Ein Ton des Chors: Note ueber dem Horn (der Klang kommt einmal vom Dirigenten). */
    void choirNote(int n) {
        // 0.65.1: Noten steigen aus den Haenden auf (Instrument), dazu eine zweite ueber dem Kopf – sieht aus, als spielten sie
        World w = this.body.getWorld();
        w.spawnParticle(Particle.NOTE, handPosition(1.0).add(0, 0.3, 0), 0, n / 24.0, 0, 0, 1);
        w.spawnParticle(Particle.NOTE, this.body.getLocation().add(0, 2.4 * this.opts.scale(), 0), 0, ((n + 7) % 25) / 24.0, 0, 0, 1);
    }

    /** Wert fuer Posten (balance.yml bosses.ophaniel.posts.<key>). */
    private static double postVal(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.posts." + key, def);
    }

    /** Reichweite der Lichtbaelle dieses Engels (Balkon-Posten: eigene Reichweite, AR4). */
    double lightBallReach() {
        if ("balcony".equals(this.post)) return postVal("light-balls.range", 40);
        return this.manager.balance().lightBallServantRange;
    }

    /** Radius der Lieder (Chor-Posten: eigene Radien, damit sie von der Empore bis in die Kirche reichen). */
    private double songRadius(Ability a) {
        boolean heal = a == Ability.HEAL_SONG;
        if ("choir".equals(this.post)) return postVal(heal ? "choir-songs.heal-radius" : "choir-songs.harm-radius", heal ? 40 : 30);
        return val(a, "radius", heal ? 24 : 10);
    }

    private void holdAnchor() {
        if (this.anchor == null) return;
        Location now = this.body.getLocation();
        if (now.getWorld() != this.anchor.getWorld() || now.distanceSquared(this.anchor) > 0.04) {
            Location to = this.anchor.clone();
            to.setYaw(now.getYaw());
            to.setPitch(now.getPitch());
            this.body.teleport(to);
        }
        this.body.setVelocity(new Vector());
    }

    void tick() {
        if (this.devotion != 0) {
            devotionTick();
            return;
        }
        this.age++;
        tickFlash();
        tickHitBlink();
        if (this.cooldown > 0) this.cooldown--;
        Player target = target();
        if (this.brawlCooldown > 0) this.brawlCooldown--;
        if (this.state == State.CHASE) updateBrawl();
        else endBrawl();
        switch (this.state) {
            case CHASE -> {
                if (this.brawl != null) brawlTick();
                else chase(target);
            }
            case WINDUP -> windup(target);
            case RECOVER -> {
                stop();
                if (target != null) face(target.getLocation());
                if (++this.stateTicks >= recoverTicks(this.ability)) enter(State.CHASE);
            }
            case DASH -> dash();
            case BURST -> burst(target);
            case FLY -> fly(target);
            case CHANNEL -> channel();
            case JUMP -> jump();
            case BREATHE -> breathe(target);
            case SONG -> song(target);
            case WHIRL -> whirl(target);
            case PLUNGE -> plunge();
        }
        if (this.move != Move.WALK && this.state != State.PLUNGE && this.state != State.CHASE) this.body.setVelocity(new Vector());
        if (this.move == Move.HOVER) hoverHold();
        holdAnchor();
        tickShield();
        tickClub();
        animate();
        tickRig();
        ambient();
        syncDisplays();
        this.lastPos = this.body.getLocation();
    }

    private void enter(State s) {
        this.state = s;
        this.stateTicks = 0;
    }

    private void chase(Player target) {
        // DI5: ohne Keule erst die Keule holen
        if (this.club != null) {
            fetchClub(target);
            return;
        }
        if (target == null && this.anchor != null) {
            stop();
            return;
        }
        if (target == null) {
            if (this.move == Move.FLY) {
                stop();
                hoverInPlace();
            } else if (!stroll()) {
                stop();
            }
            return;
        }
        Balance b = this.manager.balance();
        Location me = this.body.getLocation();
        double dist = me.distance(target.getLocation());
        boolean sight = this.body.hasLineOfSight(target) || de.patrick.forgottenruins.ShootThrough.sees(this.body, target);

        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) {                             // 0.84 Labor: steht und schaut, greift nur auf Befehl an
            stop();
            if (this.move == Move.FLY) hoverInPlace();
            face(target.getLocation());
            return;
        }
        // Faehigkeit bereit und Bedingung erfuellt? -> ausholen (bei mehreren: zufaellig unter den passenden)
        Ability pick = this.cooldown <= 0 ? pickAbility(target, dist, sight) : null;
        if (pick != null) {
            this.ability = pick;
            enter(State.WINDUP);
            stop();
            windupStart(target);
            return;
        }

        if (this.anchor != null) {                            // verankert: nur drehen, nicht laufen
            stop();
            face(target.getLocation());
            return;
        }
        // Bewegung je nach Hauptfaehigkeit
        Ability main = this.opts.abilities().getFirst();
        if (rushing() && this.move != Move.FLY && this.move != Move.HOVER) {   // 0.65: stuermen, kein Abstandhalten
            if (meleeReach(main) > 0 && dist <= meleeReach(main) * 0.6) stop();
            else if (this.age % 5 == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(target, 1.0);
            face(target.getLocation());
            return;
        }
        if (this.move == Move.FLY) {                          // DI4/DI6: fliegt um das Ziel
            flyAround(target);
            return;
        }
        if (this.move == Move.HOVER) {                        // DI1: schwebt hoch ueber dem Boden, driftet langsam hin und her
            drift(target);
            face(target.getLocation());
            return;
        }
        if (main == Ability.HARM_SONG && sight && dist <= val(main, "keep-distance-max", 12)) {
            if (dist < val(main, "keep-distance-min", 7)) retreatFrom(target);      // DI2: haelt Abstand
            else stop();
        } else if (main == Ability.LIGHT_BALLS && sight && dist <= b.angelKeepMax) {
            if (dist < b.angelKeepMin) retreatFrom(target);
            else stop();
        } else if (main == Ability.FIRE_TRAIL && this.opts.abilities().size() == 1 && dist < b.fireTrailMinDistance) {
            retreatFrom(target);                               // Anlauf nehmen fuer den naechsten Sprint
        } else if (meleeReach(main) > 0 && dist <= meleeReach(main) * 0.6) {
            stop();                                            // nah genug: nicht in den Spieler hineinlaufen
        } else if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
            this.body.getPathfinder().moveTo(target, 1.0);
        }
        face(target.getLocation());
    }

    // =====================================================================
    // SH3 (0.49.0): Rauferei der Teufel
    // =====================================================================

    /** Trifft gerade ein Rauferei-Schlag dieses Teufels? (fuer {@link ServantManager#onDamage}) */
    boolean brawlHitting() {
        return this.brawlHitting;
    }

    /** Pruegelt er sich gerade mit einem Mob oder Teufel? */
    public boolean brawling() {
        return this.brawl != null;
    }

    private void endBrawl() {
        this.brawl = null;
        this.brawlSwing = 0;
    }

    /**
     * Teufel greifen Mobs und andere Teufel in der Naehe an, solange kein Spieler naeher ist als der naechste Mob.
     * Kommt ein Spieler naeher, lassen sie sofort ab (geprueft alle 5 Ticks). Nicht waehrend einer Faehigkeit,
     * nicht ohne Keule (Morax holt sie erst), nie der Boss.
     */
    private void updateBrawl() {
        if (this.kind != StatueKind.TEUFEL || this.opts.boss() || this.club != null
                || !de.patrick.forgottenruins.BalanceFile.b("servants.devil.brawl.enabled", true)
                || (!de.patrick.forgottenruins.BalanceFile.b("servants.devil.brawl.in-arena", true) && !wild())) {
            endBrawl();
            return;
        }
        if (this.brawl != null && (!this.brawl.isValid() || this.brawl.isDead() || this.brawl.getWorld() != this.body.getWorld())) endBrawl();
        if (arenaDevil()) {
            arenaBrawl();
            return;
        }
        if (this.age % 5 != 0) return;
        double radius = de.patrick.forgottenruins.BalanceFile.d("servants.devil.brawl.radius", 8);
        Location me = this.body.getLocation();
        LivingEntity best = null;
        double bestD = radius * radius;
        for (Entity e : this.body.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof org.bukkit.entity.Mob m) || !m.isValid() || m.isDead() || !this.manager.brawlTarget(m)) continue;
            double d = m.getLocation().distanceSquared(me);
            // beim bisherigen Gegner bleiben, solange er nicht deutlich weiter weg ist
            if (m == this.brawl) d *= 0.6;
            if (d < bestD) { bestD = d; best = m; }
        }
        if (best == null) {
            endBrawl();
            return;
        }
        double mobD = best.getLocation().distanceSquared(me);
        for (Player p : this.body.getWorld().getPlayers()) {
            if (isFair(p) && p.getLocation().distanceSquared(me) <= mobD) {         // ein Spieler ist naeher: der geht vor
                endBrawl();
                return;
            }
        }
        if (best != this.brawl) this.brawlSwing = 0;
        this.brawl = best;
    }

    /** 0.82: Rauferei in der Arena – der Gegner kommt aus {@link #updateFoe()}. */
    private void arenaBrawl() {
        updateFoe();
        if (this.foe == null || this.foe instanceof Player) {
            if (this.brawl != null) endBrawl();
            return;
        }
        if (this.brawl != this.foe) {
            this.brawlSwing = 0;
            this.brawl = this.foe;
        }
    }

    /** Draussen umherstreifender Diener (nicht Teil einer Welle in der Arena). */
    private boolean wild() {
        String g = group();
        return g == null || g.startsWith("wild:");
    }

    private void brawlTick() {
        LivingEntity m = this.brawl;
        Location me = this.body.getLocation();
        Location to = m.getLocation();
        double reach = de.patrick.forgottenruins.BalanceFile.d("servants.devil.brawl.reach", 2.4) * sizeFactor() + m.getWidth() / 2;
        double dist = me.distance(to);
        face(to);
        if (this.brawlSwing > 0) {                                  // Schlag laeuft: ausholen, dann treffen
            stop();
            if (this.move == Move.FLY) hoverInPlace();
            if (--this.brawlSwing == BRAWL_HIT_TICK) brawlHit(m, reach + 1.0);
            return;
        }
        if (dist <= reach) {
            stop();
            if (this.move == Move.FLY) hoverInPlace();
            if (this.brawlCooldown <= 0) {
                this.brawlSwing = BRAWL_SWING_TICKS;
                this.brawlCooldown = between(de.patrick.forgottenruins.BalanceFile.ticks("servants.devil.brawl.min-seconds", 1.5),
                        de.patrick.forgottenruins.BalanceFile.ticks("servants.devil.brawl.max-seconds", 2.5));
            }
        } else if (this.move == Move.FLY) {
            flyToward(to.clone().add(0, Math.max(0.2, m.getHeight() * 0.4), 0), 0.3);
        } else if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
            this.body.getPathfinder().moveTo(m, 1.0);
        }
    }

    private void brawlHit(LivingEntity m, double range) {
        Location at = this.body.getLocation();
        World w = this.body.getWorld();
        w.spawnParticle(Particle.SWEEP_ATTACK, at.clone().add(forward().multiply(1.2)).add(0, 1.1, 0), 1, 0, 0, 0, 0);
        w.playSound(at, "minecraft:entity.ravager.attack", SoundCategory.HOSTILE, 0.9f, 1.3f);
        if (!m.isValid() || m.isDead() || m.getLocation().distance(at) > range) return;
        double damage = de.patrick.forgottenruins.BalanceFile.d("servants.devil.brawl.damage", 6) * this.opts.damageMultiplier();
        if (arenaDevil()) damage *= af("devil-damage-factor", 0.4);   // 0.82: Teufel untereinander, kein Kampf auf Leben und Tod
        org.bukkit.damage.DamageSource src = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK)
                .withCausingEntity(this.body).withDirectEntity(this.body).build();
        this.brawlHitting = true;
        try {
            m.damage(damage, src);
        } finally {
            this.brawlHitting = false;
        }
        w.spawnParticle(Particle.DUST, m.getLocation().add(0, m.getHeight() * 0.6, 0), 6, 0.3, 0.4, 0.3, 0, EMBER_DUST);
    }

    /**
     * SH4: Teufel draussen ohne Ziel schlendern ab und zu ein paar Bloecke weiter (wie normale Mobs), statt starr zu
     * stehen. Gibt false zurueck, wenn dieser Diener nicht schlendert.
     */
    private boolean stroll() {
        if (arenaDevil()) return arenaStroll();
        if (this.kind != StatueKind.TEUFEL || this.opts.boss() || !wild()
                || !de.patrick.forgottenruins.BalanceFile.b("servants.devil.stroll", true)) return false;
        if (--this.strollIn > 0) return true;
        this.strollIn = between(100, 260);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location to = this.body.getLocation().add(r.nextInt(-8, 9), 0, r.nextInt(-8, 9));
        this.body.getPathfinder().moveTo(to, 0.6);
        Vector dir = to.toVector().subtract(this.body.getLocation().toVector());
        if (dir.lengthSquared() > 0.01) this.yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
        return true;
    }

    /** 0.52.2: Ohne Ziel laeuft ein Arena-Teufel zufaellig in der Arena herum, aber nicht an den Rand. */
    private boolean arenaStroll() {
        if (--this.strollIn > 0) return true;
        this.strollIn = between(60, 160);
        Location to = this.manager.arenaWander == null ? null : this.manager.arenaWander.apply(this.body.getLocation());
        if (to == null) return false;
        this.body.getPathfinder().moveTo(to, 0.7);
        Vector dir = to.toVector().subtract(this.body.getLocation().toVector());
        if (dir.lengthSquared() > 0.01) this.yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
        return true;
    }

    /** Ein paar Bloecke vom Spieler weg (Wegfindung, also nicht durch Waende). */
    private void retreatFrom(Player target) {
        Location me = this.body.getLocation();
        Vector away = me.toVector().subtract(target.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = forward().multiply(-1);
        Location to = me.clone().add(away.normalize().multiply(4));
        if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
            this.body.getPathfinder().moveTo(to, 1.0);
        }
    }

    private double meleeReach(Ability a) {
        Balance b = this.manager.balance();
        return switch (a) {
            case SWORD -> b.swordReach * sizeFactor();
            case CLAWS -> b.clawReach * sizeFactor();
            case HALBERD -> val(a, "reach", 3.8) * sizeFactor();
            case SLAM -> val(a, "trigger-distance", 3.0) * sizeFactor();
            default -> 0;
        };
    }

    /** Groesse im Vergleich zu einem normalen Diener (Reichweiten, Wellen). */
    public double sizeFactor() {
        return Math.max(1.0, this.opts.scale() / Math.max(0.1, this.manager.balance().servantScale));
    }

    /** Darf die Faehigkeit jetzt ausgeloest werden? */
    private boolean ready(Ability a, Player target, double dist, boolean sight) {
        Balance b = this.manager.balance();
        double f = sizeFactor();
        return switch (a) {
            case LIGHT_BALLS -> sight && dist <= lightBallReach()
                    && (!"balcony".equals(this.post) || this.manager.postShotReady(group()));      // AR4: kein Dauerfeuer
            case SHOCKWAVE -> anyPlayerWithin(b.shockwaveTrigger * f);
            case SWORD -> sight && dist <= b.swordReach * f;
            case CLAWS -> sight && dist <= b.clawReach * f;
            case FIRE_RING -> dist <= b.fireRingTrigger * f;
            case FIRE_TRAIL -> sight && dist >= b.fireTrailMinDistance && dist <= b.fireTrailMaxDistance
                    && Math.abs(target.getLocation().getY() - this.body.getLocation().getY()) < 2.5;
            case GATLING -> sight && dist <= val(a, "trigger-distance", 5) * f
                    && (!"balcony".equals(this.post) || postVal("light-balls.salvo", 0) > 0);        // AR4: keine Salve vom Balkon
            case DIVE -> sight && dist >= val(a, "min-distance", 5) && dist <= val(a, "max-distance", 14)
                    && headroom(this.body.getLocation(), (int) Math.ceil(val(a, "height", 5))) && headroom(target.getLocation(), 3);
            case PULL -> sight && dist >= val(a, "min-distance", 12) && dist <= val(a, "range", 26)
                    && !anyPlayerWithin(val(a, "blocked-within", 5));
            case THRUST -> sight && dist >= val(a, "min-distance", 4) && dist <= val(a, "max-distance", 10)
                    && Math.abs(target.getLocation().getY() - this.body.getLocation().getY()) < 2.0;
            case LEAP -> sight && dist >= val(a, "min-distance", 4) && dist <= val(a, "max-distance", 10)
                    && Math.abs(target.getLocation().getY() - this.body.getLocation().getY()) < 3.0
                    && headroom(this.body.getLocation(), 3);
            case VOLCANO -> dist <= val(a, "trigger-distance", 16) * f;
            case BREATH -> sight && dist <= val(a, "range", 7) * f;
            // Phase 4
            case SHIELD -> (this.shieldFor = findShieldTarget()) != null;
            case BLINK -> flatDistance(target) < val(a, "flee-distance", 6) || !sight || dist > val(a, "max-distance", 18);
            case HEAL_SONG -> !choirMember() && anyAllyHurt(songRadius(a), val(a, "heal-below", 0.75));
            case HARM_SONG -> !choirMember() && sight && dist <= songRadius(a) * 0.9;
            case HALBERD -> sight && dist <= val(a, "reach", 3.8) * f;
            case WHIRL -> sight && dist <= val(a, "trigger-distance", 4.5) * f;
            case PLUNGE -> sight && dist >= val(a, "min-distance", 3) && dist <= val(a, "max-distance", 16);
            case SLAM -> anyPlayerWithin(val(a, "trigger-distance", 3.0) * f);
            case CLUB_THROW -> sight && dist >= val(a, "min-distance", 6) && dist <= val(a, "max-distance", 16);
            case POTION -> sight && dist <= val(a, "range", 14);
        };
    }

    /** Frei ueber dieser Stelle (fuer Sprung und Sturzflug)? */
    private static boolean headroom(Location at, int blocks) {
        Block b = at.getBlock();
        for (int dy = 2; dy <= blocks + 1; dy++) if (!b.getRelative(0, dy, 0).isPassable()) return false;
        return true;
    }

    private Ability pickAbility(Player target, double dist, boolean sight) {
        List<Ability> ok = new ArrayList<>();
        for (Ability a : this.opts.abilities()) {
            if (a.special() && this.age < this.readyAt.getOrDefault(a, 0)) continue;
            if (ready(a, target, dist, sight)) ok.add(a);
        }
        if (ok.isEmpty()) return null;
        // Eine bereite Sonderfaehigkeit hat Vorrang (sie ist selten bereit und passt zur Lage).
        // DI2: Sind Verbuendete verletzt, geht das Heil-Lied vor.
        if (ok.contains(Ability.HEAL_SONG)) return Ability.HEAL_SONG;
        for (Ability a : ok) if (a.special()) return a;
        return ok.get(ThreadLocalRandom.current().nextInt(ok.size()));
    }

    /** Sonderfaehigkeit benutzt: eigene Abklingzeit (balance.yml min-seconds .. max-seconds). */
    private void usedSpecial(Ability a) {
        int min = ticks(a, "min-seconds", 8), max = Math.max(min, ticks(a, "max-seconds", 12));
        this.readyAt.put(a, this.age + between(min, max));
    }

    private boolean anyPlayerWithin(double r) {
        for (Player p : this.body.getWorld().getPlayers()) {
            if (isFair(p) && p.getLocation().distanceSquared(this.body.getLocation()) <= r * r) return true;
        }
        return false;
    }

    private void windupStart(Player target) {
        World w = this.body.getWorld();
        Location at = this.body.getLocation();
        switch (this.ability) {
            case LIGHT_BALLS -> w.playSound(at, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.2f, 1.8f);
            case SHOCKWAVE -> w.playSound(at, "minecraft:entity.evoker.prepare_attack", SoundCategory.HOSTILE, 1.0f, 1.6f);
            case SWORD -> w.playSound(at, "minecraft:item.armor.equip_chain", SoundCategory.HOSTILE, 1.0f, 1.4f);
            case CLAWS -> w.playSound(at, "minecraft:entity.ravager.ambient", SoundCategory.HOSTILE, 0.6f, 1.6f);
            case FIRE_RING -> {
                w.playSound(at, "minecraft:entity.blaze.ambient", SoundCategory.HOSTILE, 1.4f, 0.5f);
                w.playSound(at, "minecraft:block.fire.ambient", SoundCategory.HOSTILE, 1.5f, 0.7f);
            }
            case FIRE_TRAIL -> {
                w.playSound(at, "minecraft:entity.hoglin.angry", SoundCategory.HOSTILE, 1.0f, 0.7f);
                w.playSound(at, "minecraft:block.basalt.step", SoundCategory.HOSTILE, 1.0f, 0.6f);
            }
            case GATLING -> w.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.2f, 1.8f);
            case DIVE -> w.playSound(at, "minecraft:item.elytra.flying", SoundCategory.HOSTILE, 0.5f, 1.6f);
            case PULL -> {
                w.playSound(at, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.5f, 0.6f);
                if (target != null) target.playSound(target.getLocation(), "minecraft:block.portal.trigger", SoundCategory.HOSTILE, 0.3f, 2.0f);
            }
            case THRUST -> w.playSound(at, "minecraft:item.trident.riptide_1", SoundCategory.HOSTILE, 0.8f, 1.4f);
            case LEAP -> w.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 0.5f, 1.6f);
            case VOLCANO -> {
                w.playSound(at, "minecraft:block.lava.ambient", SoundCategory.HOSTILE, 2.0f, 0.6f);
                w.playSound(at, "minecraft:entity.blaze.ambient", SoundCategory.HOSTILE, 1.4f, 0.5f);
            }
            case BREATH -> w.playSound(at, "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 0.4f, 1.8f);
            // Phase 4
            case SHIELD -> {
                w.playSound(at, "minecraft:block.beacon.power_select", SoundCategory.HOSTILE, 1.0f, 1.4f);
                w.playSound(at, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.0f, 1.2f);
            }
            case BLINK -> w.playSound(at, "minecraft:block.amethyst_cluster.step", SoundCategory.HOSTILE, 1.2f, 1.6f);
            case HEAL_SONG -> w.playSound(at, "minecraft:item.goat_horn.sound.1", SoundCategory.HOSTILE, 1.4f, 1.25f);
            case HARM_SONG -> w.playSound(at, "minecraft:item.goat_horn.sound.0", SoundCategory.HOSTILE, 1.4f, 0.8f);
            case HALBERD -> w.playSound(at, "minecraft:item.armor.equip_iron", SoundCategory.HOSTILE, 1.0f, 0.8f);
            case WHIRL -> w.playSound(at, "minecraft:entity.breeze.inhale", SoundCategory.HOSTILE, 1.2f, 0.8f);
            case PLUNGE -> {
                w.playSound(at, "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 1.4f, 0.7f);
                w.playSound(at, "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 0.8f, 1.3f);
            }
            case SLAM -> w.playSound(at, "minecraft:entity.ravager.roar", SoundCategory.HOSTILE, 0.6f, 0.7f);
            case CLUB_THROW -> w.playSound(at, "minecraft:entity.hoglin.angry", SoundCategory.HOSTILE, 1.0f, 0.5f);
            case POTION -> w.playSound(at, "minecraft:entity.witch.celebrate", SoundCategory.HOSTILE, 0.7f, 0.6f);
        }
    }

    private void windup(Player target) {
        stop();
        if (target != null) face(target.getLocation());
        windupParticles();
        if (++this.stateTicks < windupTicks(this.ability)) return;
        strike(target);
    }

    private void windupParticles() {
        World w = this.body.getWorld();
        double s = this.opts.scale();
        Location at = this.body.getLocation();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        switch (this.ability) {
            case LIGHT_BALLS -> w.spawnParticle(Particle.END_ROD, at.clone().add(0, 2.6 * s, 0), 2, 0.25, 0.2, 0.25, 0.02);
            case SHOCKWAVE -> {
                double a = this.stateTicks * 0.6;
                for (int i = 0; i < 3; i++) {
                    double ang = a + i * Math.PI * 2 / 3;
                    w.spawnParticle(Particle.END_ROD, at.clone().add(Math.cos(ang) * 1.4, 0.2 + this.stateTicks * 0.12, Math.sin(ang) * 1.4),
                            1, 0, 0, 0, 0);
                }
                w.spawnParticle(Particle.DUST, at.clone().add(0, 1.2 * s, 0), 3, 0.6, 0.8, 0.6, 0, GOLD_DUST);
            }
            case FIRE_RING -> {
                for (int i = 0; i < 4; i++) {
                    double ang = r.nextDouble() * Math.PI * 2;
                    double rad = 0.6 + r.nextDouble() * 0.9;
                    w.spawnParticle(Particle.FLAME, at.clone().add(Math.cos(ang) * rad, 0.1, Math.sin(ang) * rad), 1, 0, 0.05, 0, 0.01);
                }
                if (this.stateTicks % 3 == 0) w.spawnParticle(Particle.LAVA, at.clone().add(0, 0.3, 0), 1, 0.4, 0.1, 0.4, 0);
            }
            case FIRE_TRAIL -> {
                w.spawnParticle(Particle.FLAME, at.clone().add(0, 0.2, 0), 2, 0.3, 0.05, 0.3, 0.01);
                w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 0.4, 0), 1, 0.3, 0.1, 0.3, 0.01);
            }
            case SWORD -> w.spawnParticle(Particle.DUST, at.clone().add(0, 2.5 * s, 0), 1, 0.2, 0.2, 0.2, 0, GOLD_DUST);
            case CLAWS -> w.spawnParticle(Particle.DUST, at.clone().add(0, 2.2 * s, 0), 1, 0.3, 0.2, 0.3, 0, EMBER_DUST);
            case GATLING -> w.spawnParticle(Particle.END_ROD, handPosition(1.0), 2, 0.2, 0.2, 0.2, 0.03);
            case DIVE, PULL -> w.spawnParticle(Particle.DUST, at.clone().add(0, 1.4 * s, 0), 3, 0.7, 0.8, 0.7, 0, GOLD_DUST);
            case THRUST -> w.spawnParticle(Particle.DUST, at.clone().add(0, 1.3 * s, 0), 1, 0.3, 0.3, 0.3, 0, GOLD_DUST);
            case LEAP -> w.spawnParticle(Particle.DUST, at.clone().add(0, 0.3, 0), 2, 0.5, 0.05, 0.5, 0, EMBER_DUST);
            case VOLCANO -> {
                w.spawnParticle(Particle.LAVA, at.clone().add(0, 0.3, 0), 1, 0.5, 0.1, 0.5, 0);
                w.spawnParticle(Particle.FLAME, at.clone().add(0, 0.2, 0), 3, 0.8, 0.05, 0.8, 0.02);
            }
            case BREATH -> w.spawnParticle(Particle.SMOKE, mouthPosition(), 2, 0.1, 0.1, 0.1, 0.01);
            // Phase 4
            case SHIELD -> {
                Location staff = handPosition(0.6).add(0, 0.6 * s, 0);
                w.spawnParticle(Particle.END_ROD, staff, 2, 0.1, 0.1, 0.1, 0.01);
                if (this.shieldFor != null && this.shieldFor.body.isValid()) beam(staff, this.shieldFor.center());
            }
            case BLINK -> w.spawnParticle(Particle.END_ROD, at.clone().add(0, 1.2 * s, 0), 3, 0.4, 0.7, 0.4, 0.02);
            case HEAL_SONG, HARM_SONG -> w.spawnParticle(Particle.NOTE, handPosition(0.8), 0, this.ability == Ability.HEAL_SONG ? 0.35 : 0.95, 0, 0, 1);
            case HALBERD -> w.spawnParticle(Particle.DUST, at.clone().add(0, 2.6 * s, 0), 1, 0.2, 0.2, 0.2, 0, GOLD_DUST);
            case WHIRL -> w.spawnParticle(Particle.DUST, at.clone().add(0, 1.2 * s, 0), 3, 1.0, 0.3, 1.0, 0, GOLD_DUST);
            case PLUNGE -> w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.0 * s, 0), 2, 0.5, 0.4, 0.5, 0.01);
            case SLAM -> w.spawnParticle(Particle.DUST, at.clone().add(0, 2.6 * s, 0), 2, 0.3, 0.2, 0.3, 0, EMBER_DUST);
            case CLUB_THROW -> w.spawnParticle(Particle.DUST, at.clone().add(0, 2.2 * s, 0), 2, 0.4, 0.3, 0.4, 0, EMBER_DUST);
            case POTION -> w.spawnParticle(Particle.WITCH, handPosition(0.4), 2, 0.1, 0.1, 0.1, 0.01);
        }
    }

    private void strike(Player target) {
        Balance b = this.manager.balance();
        ServantEffects fx = this.manager.effects();
        Location at = this.body.getLocation();
        World w = this.body.getWorld();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        switch (this.ability) {
            case LIGHT_BALLS -> {
                if (target != null) {
                    if ("balcony".equals(this.post)) {               // 0.60.1: schnellere Lichtkugeln vom Balkon
                        fx.lightBall(this, handPosition(1.15), target, postVal("light-balls.damage", b.lightBallServantDamage),
                                postVal("light-balls.speed", 0.7), 0.0, 0.45);
                    } else {
                        fx.lightBall(this, handPosition(1.15), target);
                    }
                }
                if ("balcony".equals(this.post)) {                    // AR4: Balkon-Engel schiessen seltener und nacheinander
                    int min = (int) Math.round(postVal("light-balls.min-seconds", 3) * 20);
                    int max = Math.max(min, (int) Math.round(postVal("light-balls.max-seconds", 5) * 20));
                    this.cooldown = between(min, max);
                    this.manager.postShot(group(), (int) Math.round(postVal("light-balls.group-gap-seconds", 0.5) * 20));
                } else {
                    this.cooldown = between(b.lightBallServantMinTicks, b.lightBallServantMaxTicks);
                }
            }
            case SHOCKWAVE -> {
                fx.holyWave(this, at, this.opts.radiusFactor());
                this.cooldown = between(b.shockwaveMinTicks, b.shockwaveMaxTicks);
            }
            case SWORD, CLAWS -> {
                boolean sword = this.ability == Ability.SWORD;
                double reach = meleeReach(this.ability) + 0.6;
                Location front = at.clone().add(forward().multiply(1.2)).add(0, 1.1, 0);
                w.spawnParticle(Particle.SWEEP_ATTACK, front, 1, 0, 0, 0, 0);
                w.playSound(at, sword ? "minecraft:entity.player.attack.sweep" : "minecraft:entity.ravager.attack",
                        SoundCategory.HOSTILE, 1.0f, sword ? 0.8f : 1.4f);
                de.patrick.forgottenruins.lab.LabZones.circle(this.body, at, reach);                       // 0.84 Labor
                if (target != null && target.getLocation().distance(at) <= reach && (this.body.hasLineOfSight(target)
                        || de.patrick.forgottenruins.ShootThrough.sees(this.body, target))) {
                    fx.hurt(target, sword ? b.swordDamage : b.clawDamage,
                            sword ? ServantEffects.HOLY_DAMAGE : ServantEffects.CLAW_DAMAGE, this.body);
                    if (!sword) w.spawnParticle(Particle.DUST, target.getLocation().add(0, 1.0, 0), 6, 0.3, 0.4, 0.3, 0, EMBER_DUST);
                }
                this.cooldown = sword ? b.swordCooldownTicks : b.clawCooldownTicks;
            }
            case FIRE_RING -> {
                fx.fireRing(this, at, this.opts.radiusFactor());
                this.cooldown = between(b.fireRingMinTicks, b.fireRingMaxTicks);
            }
            case GATLING -> {
                usedSpecial(this.ability);
                this.shotsLeft = (int) Math.round(val(Ability.GATLING, "count", 10));
                this.channelTarget = target;
                enter(State.BURST);
                return;
            }
            case DIVE -> {
                usedSpecial(this.ability);
                if (target == null) break;
                startFly(target);
                return;
            }
            case PULL -> {
                usedSpecial(this.ability);
                this.channelTarget = target;
                enter(State.CHANNEL);
                return;
            }
            case THRUST -> {
                usedSpecial(this.ability);
                Vector dir = target == null ? forward() : de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation()).toVector().subtract(at.toVector()).setY(0);
                double len = dir.length();
                if (len < 1.0E-4) dir = forward();
                this.dashDir = dir.normalize();
                this.dashLeft = Math.min(val(Ability.THRUST, "max-distance", 10) + 2, len + 2.0);
                this.dashThrust = true;
                this.dashHit.clear();
                w.playSound(at, "minecraft:item.trident.throw", SoundCategory.HOSTILE, 1.2f, 0.8f);
                enter(State.DASH);
                return;
            }
            case LEAP -> {
                usedSpecial(this.ability);
                if (target == null) break;
                startJump(target);
                return;
            }
            case VOLCANO -> {
                usedSpecial(this.ability);
                fx.volcano(this, at, target, (int) Math.round(val(Ability.VOLCANO, "count", 8)), val(Ability.VOLCANO, "reach", 9) * sizeFactor(),
                        val(Ability.VOLCANO, "damage", 4), val(Ability.VOLCANO, "radius", 1.6), ticks(Ability.VOLCANO, "burn-seconds", 3));
            }
            case BREATH -> {
                usedSpecial(this.ability);
                this.channelTarget = target;
                enter(State.BREATHE);
                w.playSound(at, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.4f, 0.5f);
                return;
            }
            // ---------------- Phase 4 ----------------
            case SHIELD -> {
                usedSpecial(Ability.SHIELD);
                Servant ally = this.shieldFor != null ? this.shieldFor : findShieldTarget();   // Testbefehl: selbst suchen
                this.shieldFor = null;
                if (ally != null && ally.body.isValid() && !ally.body.isDead() && ally != this) {
                    int dur = ticks(Ability.SHIELD, "duration-seconds", 10);
                    ally.giveShield(dur);
                    beam(handPosition(0.6).add(0, 0.6 * this.opts.scale(), 0), ally.center());
                    // Abklingzeit zaehlt ab dem Ende des Schilds
                    this.readyAt.put(Ability.SHIELD, this.age + dur + ticks(Ability.SHIELD, "cooldown-seconds", 10));
                }
            }
            case BLINK -> {
                usedSpecial(Ability.BLINK);
                blinkAway(target, val(Ability.BLINK, "min-distance", 9), val(Ability.BLINK, "max-distance-to", 14));
            }
            case HEAL_SONG, HARM_SONG -> {
                startSong(this.ability);
                return;
            }
            case HALBERD -> {
                halberdChop(at);
                this.cooldown = ticks(Ability.HALBERD, "cooldown-seconds", 1.8);
            }
            case WHIRL -> {
                usedSpecial(Ability.WHIRL);
                this.dashHit.clear();
                w.playSound(at, "minecraft:entity.breeze.whirl", SoundCategory.HOSTILE, 1.5f, 0.7f);
                enter(State.WHIRL);
                return;
            }
            case PLUNGE -> {
                this.cooldown = between(ticks(Ability.PLUNGE, "min-seconds", 4), ticks(Ability.PLUNGE, "max-seconds", 6));
                if (target == null) break;
                startSwoop(target);
                w.playSound(at, "minecraft:entity.phantom.bite", SoundCategory.HOSTILE, 1.2f, 0.6f);
                return;
            }
            case SLAM -> {
                if (this.club != null) break;
                groundSlam(at, val(Ability.SLAM, "radius", 3.5) * sizeFactor(), val(Ability.SLAM, "damage", 8),
                        val(Ability.SLAM, "knockback", 1.0), 1.0f);
                this.cooldown = between(ticks(Ability.SLAM, "min-seconds", 3), ticks(Ability.SLAM, "max-seconds", 4.5));
            }
            case CLUB_THROW -> {
                usedSpecial(Ability.CLUB_THROW);
                if (target == null || this.club != null || !hasClub()) break;
                throwClub(target);
            }
            case POTION -> {
                if (target != null) throwPotion(target);
                this.cooldown = between(ticks(Ability.POTION, "min-seconds", 3), ticks(Ability.POTION, "max-seconds", 5));
            }
            case FIRE_TRAIL -> {
                Vector dir = target == null ? forward() : de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation()).toVector().subtract(at.toVector()).setY(0);
                if (dir.lengthSquared() < 1.0E-4) dir = forward();
                this.dashDir = dir.normalize();
                this.dashThrust = false;
                this.dashLeft = b.fireTrailLength;
                this.dashSinceTrail = 1.0;
                this.dashHit.clear();
                this.cooldown = between(b.fireTrailMinTicks, b.fireTrailMaxTicks);
                w.playSound(at, "minecraft:item.firecharge.use", SoundCategory.HOSTILE, 1.2f, 0.6f);
                w.playSound(at, "minecraft:entity.ghast.shoot", SoundCategory.HOSTILE, 0.8f, 0.5f + r.nextFloat() * 0.1f);
                if (this.opts.attackPauseTicks() > 0) this.cooldown = pause();
                enter(State.DASH);
                return;
            }
        }
        if (this.opts.attackPauseTicks() > 0) this.cooldown = pause();
        enter(State.RECOVER);
    }

    /** Sprint in gerader Linie, hinterlaesst eine brennende Spur. Endet an Waenden oder nach der vollen Laenge. */
    private void dash() {
        Balance b = this.manager.balance();
        ServantEffects fx = this.manager.effects();
        if (this.dashThrust) {
            thrustStep();
            return;
        }
        double step = Math.min(b.fireTrailSpeed, this.dashLeft);
        Location from = this.body.getLocation();
        Location next = from.clone().add(this.dashDir.clone().multiply(step));
        Location stand = standableNear(next);
        if (step <= 0.01 || stand == null) {
            enter(State.RECOVER);
            fx.trailSegment(this, from);
            from.getWorld().playSound(from, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
            return;
        }
        this.yaw = (float) Math.toDegrees(Math.atan2(-this.dashDir.getX(), this.dashDir.getZ()));
        stand.setYaw(this.yaw);
        stand.setPitch(0);
        stop();
        this.body.teleport(stand);
        this.dashLeft -= step;
        this.dashSinceTrail += step;
        if (this.dashSinceTrail >= 0.9) {
            this.dashSinceTrail = 0;
            fx.trailSegment(this, from);
        }
        World w = stand.getWorld();
        w.spawnParticle(Particle.FLAME, stand.clone().add(0, 0.6, 0), 4, 0.25, 0.4, 0.25, 0.02);
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, stand, 1.3);                         // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!isFair(p) || this.dashHit.contains(p.getUniqueId())) continue;
            Location pl = p.getLocation();
            double dx = pl.getX() - stand.getX(), dz = pl.getZ() - stand.getZ();
            if (dx * dx + dz * dz <= 1.3 * 1.3 && Math.abs(pl.getY() - stand.getY()) < 2.0) {
                this.dashHit.add(p.getUniqueId());
                fx.hurt(p, b.fireTrailContactDamage, ServantEffects.FIRE_DAMAGE, this.body);
                p.setFireTicks(Math.max(p.getFireTicks(), b.fireTrailFireTicks));
                p.setVelocity(this.dashDir.clone().multiply(0.9).setY(0.35));
            }
        }
        if (this.dashLeft <= 0.01) enter(State.RECOVER);
    }

    // =====================================================================
    // Paket G: Sonderfaehigkeiten
    // =====================================================================

    /** D5: Stoss mit gestrecktem Schwert, gerade auf das Ziel zu. Wer getroffen wird, nimmt Schaden und fliegt zurueck. */
    private void thrustStep() {
        double step = Math.min(val(Ability.THRUST, "speed", 0.85), this.dashLeft);
        Location from = this.body.getLocation();
        Location stand = standableNear(from.clone().add(this.dashDir.clone().multiply(step)));
        if (step <= 0.01 || stand == null) {
            enter(State.RECOVER);
            from.getWorld().playSound(from, "minecraft:block.anvil.land", SoundCategory.HOSTILE, 0.5f, 1.8f);
            return;
        }
        this.yaw = (float) Math.toDegrees(Math.atan2(-this.dashDir.getX(), this.dashDir.getZ()));
        stand.setYaw(this.yaw);
        stand.setPitch(0);
        stop();
        this.body.teleport(stand);
        this.dashLeft -= step;
        World w = stand.getWorld();
        Location tip = stand.clone().add(this.dashDir.clone().multiply(1.4 * this.opts.scale())).add(0, 1.2 * this.opts.scale(), 0);
        w.spawnParticle(Particle.END_ROD, tip, 1, 0.05, 0.05, 0.05, 0);
        w.spawnParticle(Particle.DUST, stand.clone().add(0, 1.0, 0), 2, 0.3, 0.4, 0.3, 0, GOLD_DUST);
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, tip.clone().subtract(0, 1.2 * this.opts.scale(), 0), 1.2);   // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!isFair(p) || this.dashHit.contains(p.getUniqueId())) continue;
            Location pl = p.getLocation();
            double dx = pl.getX() - tip.getX(), dz = pl.getZ() - tip.getZ();
            if (dx * dx + dz * dz <= 1.2 * 1.2 && Math.abs(pl.getY() - stand.getY()) < 2.0) {
                this.dashHit.add(p.getUniqueId());
                this.manager.effects().hurt(p, val(Ability.THRUST, "damage", 8), ServantEffects.HOLY_DAMAGE, this.body);
                p.setVelocity(this.dashDir.clone().multiply(1.1).setY(0.35));
                w.playSound(pl, "minecraft:entity.player.attack.crit", SoundCategory.HOSTILE, 1.0f, 0.8f);
                this.dashLeft = 0;                                           // nach dem Treffer bleibt er stehen
            }
        }
        if (this.dashLeft <= 0.01) enter(State.RECOVER);
    }

    /** D1: Salve – Lichtkugeln schnell hintereinander, leicht gestreut. */
    private void burst(Player target) {
        stop();
        Player t = this.channelTarget != null && this.channelTarget.isValid() && isFair(this.channelTarget) ? this.channelTarget : target;
        if (t != null) face(t.getLocation());
        int interval = Math.max(1, (int) Math.round(val(Ability.GATLING, "interval-ticks", 3)));
        if (++this.stateTicks % interval != 0) return;
        if (t == null || this.shotsLeft <= 0) {
            enter(State.RECOVER);
            return;
        }
        this.manager.effects().lightBall(this, handPosition(1.15), t, val(Ability.GATLING, "damage", 2),
                val(Ability.GATLING, "speed", 0.7), val(Ability.GATLING, "spread", 0.06), 0.3);
        if (--this.shotsLeft <= 0) enter(State.RECOVER);
    }

    /** D4: Sog – zieht den Spieler heran, solange er sichtbar und nicht zu nah ist. */
    private void channel() {
        stop();
        Player t = this.channelTarget;
        int dur = ticks(Ability.PULL, "seconds", 1.5);
        if (t == null || !t.isValid() || !isFair(t) || t.getWorld() != this.body.getWorld() || ++this.stateTicks > dur) {
            enter(State.RECOVER);
            return;
        }
        face(t.getLocation());
        Location me = this.body.getLocation().add(0, 1.2, 0);
        Vector to = me.toVector().subtract(t.getLocation().add(0, 1.0, 0).toVector());
        double d = to.length();
        if (d < 3.0 || !this.body.hasLineOfSight(t)) {
            enter(State.RECOVER);
            return;
        }
        double strength = val(Ability.PULL, "strength", 0.32);
        Vector v = to.multiply(1.0 / d).multiply(strength);
        v.setY(Math.max(0.05, Math.min(0.25, v.getY() + 0.08)));
        t.setVelocity(t.getVelocity().multiply(0.4).add(v));
        World w = me.getWorld();
        for (double s = 0.5; s < d; s += 1.0) {
            Location l = t.getLocation().add(0, 1.0, 0).add(to.clone().multiply(s));
            w.spawnParticle(Particle.END_ROD, l, 1, 0.08, 0.08, 0.08, 0);
        }
        if (this.stateTicks % 6 == 0) w.playSound(me, "minecraft:block.beacon.ambient", SoundCategory.HOSTILE, 1.0f, 1.8f);
    }

    /** D3: Sturzflug – steigt auf, fliegt ueber das Ziel, haengt kurz und laesst sich fallen (Welle beim Aufprall). */
    private void startFly(Player target) {
        this.flyStage = 0;
        this.flyTicks = 0;
        this.flyFrom = this.body.getLocation();
        this.flyHeight = val(Ability.DIVE, "height", 5);
        this.flyTo = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation());
        this.body.setGravity(false);
        stop();
        enter(State.FLY);
        this.body.getWorld().playSound(this.flyFrom, "minecraft:entity.phantom.flap", SoundCategory.HOSTILE, 1.2f, 0.8f);
    }

    private void fly(Player target) {
        Location now = this.body.getLocation();
        World w = now.getWorld();
        this.flyTicks++;
        switch (this.flyStage) {
            case 0 -> {                                  // aufsteigen
                Location up = now.clone().add(0, 0.5, 0);
                if (up.getY() - this.flyFrom.getY() >= this.flyHeight || !up.clone().add(0, 2.2, 0).getBlock().isPassable()) {
                    this.flyStage = 1;
                    this.flyTicks = 0;
                } else {
                    moveTo(up);
                }
                if (this.flyTicks % 4 == 0) w.playSound(now, "minecraft:entity.phantom.flap", SoundCategory.HOSTILE, 0.8f, 1.0f);
            }
            case 1 -> {                                  // ueber das Ziel fliegen (dem Ziel folgen)
                if (target != null) this.flyTo = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation());
                Vector to = this.flyTo.toVector().subtract(now.toVector()).setY(0);
                double len = to.length();
                double speed = val(Ability.DIVE, "speed", 0.6);
                if (len <= speed || this.flyTicks > 40) {
                    this.flyStage = 2;
                    this.flyTicks = 0;
                } else {
                    Location next = now.clone().add(to.multiply(speed / len));
                    if (!next.getBlock().isPassable() || !next.clone().add(0, 1.8, 0).getBlock().isPassable()) {
                        this.flyStage = 2;
                        this.flyTicks = 0;
                    } else {
                        moveTo(next);
                    }
                }
                if (target != null) face(target.getLocation());
            }
            case 2 -> {                                  // kurz haengen: Schatten am Boden
                shadowRing(groundBelow(now));
                if (this.flyTicks >= Math.max(1, (int) Math.round(val(Ability.DIVE, "hang-ticks", 10)))) {
                    this.flyStage = 3;
                    this.flyTicks = 0;
                    w.playSound(now, "minecraft:entity.phantom.swoop", SoundCategory.HOSTILE, 1.5f, 1.2f);
                }
            }
            default -> {                                 // fallen
                Location down = now.clone().add(0, -0.9, 0);
                Location ground = groundBelow(now);
                if (down.getY() <= ground.getY()) {
                    moveTo(ground);
                    landDive(ground);
                } else {
                    moveTo(down);
                }
            }
        }
    }

    private void landDive(Location at) {
        restoreGravity();
        World w = at.getWorld();
        this.manager.effects().holyWave(this, at, this.opts.radiusFactor() * val(Ability.DIVE, "radius-factor", 0.8));
        double r = val(Ability.DIVE, "impact-radius", 1.6);
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, at, r);                              // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!isFair(p)) continue;
            Location pl = p.getLocation();
            double dx = pl.getX() - at.getX(), dz = pl.getZ() - at.getZ();
            if (dx * dx + dz * dz <= r * r && Math.abs(pl.getY() - at.getY()) < 2.0) {
                this.manager.effects().hurt(p, val(Ability.DIVE, "impact-damage", 6), ServantEffects.HOLY_DAMAGE, this.body);
            }
        }
        w.spawnParticle(Particle.FLASH, at.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
        w.spawnParticle(Particle.END_ROD, at.clone().add(0, 0.5, 0), 30, 0.8, 0.2, 0.8, 0.1);
        w.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.6f, 1.7f);
        enter(State.RECOVER);
    }

    /** D6: Sprungangriff – Flugbahn als Bogen zum Ziel (Stand beim Absprung), Schaden beim Aufprall. */
    private void startJump(Player target) {
        Location from = this.body.getLocation();
        Vector to = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation()).toVector().subtract(from.toVector());
        double max = val(Ability.LEAP, "max-distance", 10);
        Vector flat = to.clone().setY(0);
        if (flat.length() > max) to = flat.normalize().multiply(max).setY(to.getY());
        this.flyFrom = from;
        this.flyTo = from.clone().add(to);
        double dist = flat.length();
        this.flyDuration = (int) Math.max(8, Math.round(6 + dist * 1.4));
        this.flyHeight = 1.5 + dist * 0.3;
        this.flyTicks = 0;
        this.body.setGravity(false);
        stop();
        enter(State.JUMP);
        from.getWorld().playSound(from, "minecraft:entity.goat.long_jump", SoundCategory.HOSTILE, 1.4f, 0.7f);
    }

    private void jump() {
        this.flyTicks++;
        double t = Math.min(1.0, this.flyTicks / (double) this.flyDuration);
        Location next = this.flyFrom.clone().add(this.flyTo.clone().subtract(this.flyFrom).toVector().multiply(t));
        next.add(0, 4 * this.flyHeight * t * (1 - t), 0);
        Location now = this.body.getLocation();
        boolean blocked = !next.getBlock().isPassable() || !next.clone().add(0, 1.8, 0).getBlock().isPassable();
        if (blocked || t >= 1.0) {
            Location land = blocked ? groundBelow(now) : groundBelow(next.clone().add(0, 0.5, 0));
            moveTo(land);
            landJump(land);
            return;
        }
        Vector d = next.toVector().subtract(now.toVector()).setY(0);
        if (d.lengthSquared() > 1.0E-4) this.yaw = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
        moveTo(next);
        next.getWorld().spawnParticle(Particle.DUST, next.clone().add(0, 0.8, 0), 1, 0.2, 0.3, 0.2, 0, EMBER_DUST);
    }

    private void landJump(Location at) {
        restoreGravity();
        World w = at.getWorld();
        double r = val(Ability.LEAP, "radius", 2.4) * sizeFactor();
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, at, r);                              // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!isFair(p)) continue;
            Location pl = p.getLocation();
            double dx = pl.getX() - at.getX(), dz = pl.getZ() - at.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d <= r && Math.abs(pl.getY() - at.getY()) < 2.0) {
                this.manager.effects().hurt(p, val(Ability.LEAP, "damage", 7), ServantEffects.CLAW_DAMAGE, this.body);
                Vector push = d < 0.1 ? forward() : new Vector(dx, 0, dz).normalize();
                p.setVelocity(push.multiply(0.8).setY(0.45));
            }
        }
        w.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.1, 0), 40, r / 2, 0.1, r / 2, 0, at.clone().add(0, -0.5, 0).getBlock().getBlockData());
        w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 0.3, 0), 10, r / 3, 0.1, r / 3, 0.02);
        w.playSound(at, "minecraft:entity.ravager.stunned", SoundCategory.HOSTILE, 0.8f, 1.2f);
        w.playSound(at, "minecraft:block.basalt.break", SoundCategory.HOSTILE, 1.2f, 0.5f);
        enter(State.RECOVER);
    }

    /** D8: Feueratem – ein Feuerstrahl nach vorn, der langsam dem Ziel folgt. */
    private void breathe(Player target) {
        stop();
        Player t = this.channelTarget != null && this.channelTarget.isValid() && isFair(this.channelTarget) ? this.channelTarget : target;
        if (t != null) {
            Vector to = de.patrick.forgottenruins.lab.LabZones.aim(this.body, t.getLocation()).toVector().subtract(this.body.getLocation().toVector());
            float want = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
            float turn = (float) val(Ability.BREATH, "turn-degrees", 4);
            this.yaw = wrap(this.yaw + Math.max(-turn, Math.min(turn, wrap(want - this.yaw))));
        }
        Location mouth = mouthPosition();
        Vector dir = forward();
        if (t != null) {
            double dy = t.getLocation().getY() + 1.0 - mouth.getY();
            double flat = Math.max(1.0, Math.hypot(t.getX() - mouth.getX(), t.getZ() - mouth.getZ()));
            dir.setY(Math.max(-0.6, Math.min(0.4, dy / flat)));
        }
        boolean hit = this.stateTicks % Math.max(1, (int) Math.round(val(Ability.BREATH, "hit-interval-ticks", 5))) == 0;
        this.manager.effects().breath(this, mouth, dir, val(Ability.BREATH, "range", 7) * sizeFactor(), val(Ability.BREATH, "angle", 22),
                hit, val(Ability.BREATH, "damage", 2), ticks(Ability.BREATH, "burn-seconds", 3));
        if (this.stateTicks % 4 == 0) {
            mouth.getWorld().playSound(mouth, "minecraft:block.fire.ambient", SoundCategory.HOSTILE, 1.5f, 0.6f);
        }
        if (++this.stateTicks >= ticks(Ability.BREATH, "seconds", 1.6)) enter(State.RECOVER);
    }

    /** Ungefaehre Position des Mauls (Kopfhoehe vor der Figur). */
    private Location mouthPosition() {
        double s = this.opts.scale();
        return this.body.getLocation().add(forward().multiply(0.6 * s)).add(0, 2.0 * s, 0);
    }

    private void moveTo(Location to) {
        to.setYaw(this.yaw);
        to.setPitch(0);
        this.body.teleport(to);
        this.body.setVelocity(new Vector());
    }

    /** Boden unter dieser Stelle (Fuesse), hoechstens 24 Bloecke tiefer. */
    private static Location groundBelow(Location at) {
        Location l = at.clone();
        l.setY(Math.floor(at.getY()));
        for (int i = 0; i < 24; i++) {
            if (!l.getBlock().getRelative(0, -1, 0).isPassable()) return l;
            l.add(0, -1, 0);
        }
        return at.clone();
    }

    private void shadowRing(Location ground) {
        if (this.age % 2 != 0) return;
        World w = ground.getWorld();
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            w.spawnParticle(Particle.DUST, ground.clone().add(Math.cos(a) * 1.4, 0.15, Math.sin(a) * 1.4), 1, 0, 0, 0, 0, GOLD_DUST);
        }
    }

    /** Stelle fuer die Fuesse nahe {@code at}: gleiche Hoehe, eine Stufe hoch oder eine tiefer. */
    private static Location standableNear(Location at) {
        for (double dy : new double[] {0, 1, -1}) {
            Location l = at.clone();
            l.setY(Math.floor(at.getY()) + dy);
            Block feet = l.getBlock();
            if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                    && !feet.getRelative(0, -1, 0).isPassable()) {
                return l;
            }
        }
        return null;
    }

    // =====================================================================
    // Phase 4 (DI1-DI6): Figuren V3-V5
    // =====================================================================

    /** Mitte des Koerpers (Brusthoehe). */
    private Location center() {
        return this.body.getLocation().add(0, 1.0 * this.opts.scale() + bob(), 0);
    }

    /** Leuchtender Strahl von a nach b (Schild, Teleport). */
    private static void beam(Location a, Location b) {
        if (a.getWorld() != b.getWorld()) return;
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 0.1) return;
        d.multiply(1.0 / len);
        for (double s = 0; s < len; s += 0.5) {
            a.getWorld().spawnParticle(Particle.END_ROD, a.clone().add(d.clone().multiply(s)), 1, 0.02, 0.02, 0.02, 0);
        }
    }

    private static boolean isStandable(Location l) {
        Block feet = l.getBlock();
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && !feet.getRelative(0, -1, 0).isPassable() && !feet.getRelative(0, -1, 0).isLiquid();
    }

    private static boolean clearLine(Location a, Location b) {
        if (a.getWorld() != b.getWorld()) return false;
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 0.1) return true;
        return a.getWorld().rayTraceBlocks(a, d.multiply(1.0 / len), len, org.bukkit.FluidCollisionMode.NEVER, true) == null;
    }

    double maxHealth() {
        org.bukkit.attribute.AttributeInstance a = this.body.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        return a == null ? this.opts.health() : a.getValue();
    }

    /** Verbuendete Diener (gleiche Seite, keine Bosse) im Umkreis, auf Wunsch mit sich selbst. */
    private List<Servant> allies(double radius, boolean self) {
        List<Servant> out = new ArrayList<>();
        Location me = this.body.getLocation();
        for (Servant o : this.manager.servants()) {
            if ((o == this && !self) || o.kind != this.kind || o.isBoss() || !o.body.isValid() || o.body.isDead()) continue;
            if (o.body.getWorld() != me.getWorld() || o.body.getLocation().distanceSquared(me) > radius * radius) continue;
            out.add(o);
        }
        return out;
    }

    // ---------------- DI1: Schutzschild und Teleport (Engel V3) ----------------

    /** Wen schirmt er ab? Verbuendete in Reichweite, in Sicht, noch ohne Schild; bevorzugt den, der am naechsten am Spieler ist. */
    private Servant findShieldTarget() {
        // 0.29.5: zuerst der Verbuendete, der zuletzt Schaden genommen hat
        Servant hurt = null;
        for (Servant o : allies(val(Ability.SHIELD, "range", 14), false)) {
            if (o.shieldTicks > 0 || o.lastHurtTick < 0 || !this.body.hasLineOfSight(o.body)) continue;
            if (hurt == null || o.lastHurtTick > hurt.lastHurtTick) hurt = o;
        }
        if (hurt != null) return hurt;
        // noch keiner getroffen: der, der am naechsten am Spieler ist
        Player t = target();
        Servant best = null;
        double bestScore = Double.MAX_VALUE;
        for (Servant o : allies(val(Ability.SHIELD, "range", 14), false)) {
            if (o.shieldTicks > 0 || !this.body.hasLineOfSight(o.body)) continue;
            double score = t == null || t.getWorld() != o.body.getWorld() ? 0 : o.body.getLocation().distanceSquared(t.getLocation());
            if (score < bestScore) {
                bestScore = score;
                best = o;
            }
        }
        return best;
    }

    /** Getroffen (ServantManager): merken fuer Raphaels Schild. */
    void markHurt() {
        this.lastHurtTick = Bukkit.getCurrentTick();
    }

    /**
     * 0.29.5: Raphael schwebt langsam hin und her: alle paar Sekunden ein neues Ziel ein paar Bloecke weiter, das im
     * Wunschabstand zum Spieler liegt und von dem aus er ihn sieht. Die Hoehe haelt hoverHold().
     */
    private void drift(Player target) {
        Location me = this.body.getLocation();
        double dxz = this.driftTo == null ? 0 : Math.hypot(this.driftTo.getX() - me.getX(), this.driftTo.getZ() - me.getZ());
        if (this.driftTo == null || this.driftTo.getWorld() != me.getWorld() || --this.driftTicks <= 0 || dxz < 0.3) {
            this.driftTo = null;
            double min = val(Ability.BLINK, "min-distance", 9) - 1, max = val(Ability.BLINK, "max-distance-to", 14) + 1;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 12 && this.driftTo == null; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = val(Ability.BLINK, "drift-min", 2) + r.nextDouble() * val(Ability.BLINK, "drift-range", 3);
                Location c = me.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                double fromPlayer = Math.hypot(c.getX() - target.getX(), c.getZ() - target.getZ());
                boolean inRange = fromPlayer >= min && fromPlayer <= max;
                boolean closer = fromPlayer > max ? fromPlayer < flatDistance(target) : fromPlayer < min && fromPlayer > flatDistance(target);
                if (!inRange && !closer) continue;
                if (!freeAt(c) || !clearLine(c.clone().add(0, 1.0, 0), target.getEyeLocation())) continue;
                this.driftTo = c;
            }
            this.driftTicks = 50 + r.nextInt(50);
            if (this.driftTo == null) return;
        }
        Vector step = this.driftTo.toVector().subtract(me.toVector()).setY(0);
        double len = step.length();
        if (len < 1.0E-3) return;
        Location next = me.clone().add(step.multiply(Math.min(val(Ability.BLINK, "drift-speed", 0.06), len) / len));
        if (freeAt(next)) moveTo(next);
        else this.driftTo = null;
    }

    void giveShield(int ticks) {
        this.shieldTicks = Math.max(this.shieldTicks, ticks);
        Location c = center();
        World w = c.getWorld();
        w.playSound(c, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.4f, 1.0f);
        w.playSound(c, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 0.7f, 1.6f);
        w.spawnParticle(Particle.END_ROD, c, 20, 0.6, 0.8, 0.6, 0.04);
    }

    public boolean shielded() {
        return this.shieldTicks > 0;
    }

    /** DI1: Kommt der Treffer von vorne (im Schildwinkel)? Ohne Herkunft (Feuer, Gift ...) blockt der Schild nichts. */
    public boolean shieldBlocks(Location from) {
        if (this.shieldTicks <= 0 || from == null || from.getWorld() != this.body.getWorld()) return false;
        Vector to = from.toVector().subtract(this.body.getLocation().toVector()).setY(0);
        if (to.lengthSquared() < 1.0E-4) return true;
        double half = Math.toRadians(Math.max(0, Math.min(360, val(Ability.SHIELD, "front-angle", 120))) / 2.0);
        return to.normalize().dot(forward()) >= Math.cos(half);
    }

    /** Anteil des Schadens, den der Schild abfaengt (0.5 = halber Schaden). */
    public static double shieldReduction() {
        return Math.max(0, Math.min(1, val(Ability.SHIELD, "block", 0.5)));
    }

    /** Ein Treffer prallt am Schild ab. */
    void shieldHit(Location from) {
        Location c = center();
        Vector to = from == null ? forward() : from.toVector().subtract(c.toVector()).setY(0);
        if (to.lengthSquared() < 1.0E-4) to = forward();
        Location at = c.clone().add(to.normalize().multiply(1.3 * sizeFactor()));
        World w = c.getWorld();
        w.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
        w.spawnParticle(Particle.END_ROD, at, 10, 0.25, 0.4, 0.25, 0.05);
        w.playSound(at, "minecraft:item.shield.block", SoundCategory.HOSTILE, 1.0f, 1.3f);
        w.playSound(at, "minecraft:block.amethyst_block.hit", SoundCategory.HOSTILE, 1.0f, 1.6f);
    }

    /** Sphaere aus Licht um den Diener; vorne (Schildwinkel) heller. */
    private void tickShield() {
        if (this.shieldTicks <= 0) return;
        this.shieldTicks--;
        Location c = center();
        World w = c.getWorld();
        double r = 1.25 * sizeFactor() * Math.max(0.8, this.opts.scale() / 0.8);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (this.age % 3 == 0) {
            for (int i = 0; i < 6; i++) {                       // ganze Kugel, blass
                Vector v = new Vector(rnd.nextGaussian(), rnd.nextGaussian() * 1.2, rnd.nextGaussian());
                if (v.lengthSquared() < 1.0E-4) continue;
                w.spawnParticle(Particle.DUST, c.clone().add(v.normalize().multiply(r)), 1, 0, 0, 0, 0, SHIELD_DUST);
            }
            double half = Math.toRadians(val(Ability.SHIELD, "front-angle", 120) / 2.0);
            Vector f = forward();
            for (int i = 0; i < 5; i++) {                       // Schildbogen vorne
                double a = -half + 2 * half * i / 4.0;
                Vector d = f.clone().rotateAroundY(a);
                double h = (rnd.nextDouble() - 0.5) * 1.6 * r;
                w.spawnParticle(Particle.END_ROD, c.clone().add(d.multiply(r)).add(0, h * 0.6, 0), 1, 0, 0, 0, 0);
            }
        }
        if (this.shieldTicks == 0) {
            w.playSound(c, "minecraft:block.amethyst_block.break", SoundCategory.HOSTILE, 1.0f, 1.4f);
            w.spawnParticle(Particle.END_ROD, c, 14, r * 0.5, r * 0.6, r * 0.5, 0.02);
        }
    }

    /**
     * Teleport an eine freie Stelle im Abstand minR..maxR um den Spieler, von der aus er ihn sieht.
     * @return false, wenn keine Stelle gefunden wurde (dann bleibt er stehen)
     */
    private boolean blinkAway(Player from, double minR, double maxR) {
        if (this.anchor != null) return false;                  // AR3: Posten teleportieren sich nie weg
        Location me = this.body.getLocation();
        Location c = from != null && from.getWorld() == me.getWorld() ? from.getLocation() : me;
        double maxJump = val(Ability.BLINK, "max-jump", 24);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = minR + r.nextDouble() * Math.max(0.5, maxR - minR);
            Location spot = c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Location stand = null;
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
                Location l = spot.clone();
                l.setY(Math.floor(c.getY()) + dy);
                if (isStandable(l)) {
                    stand = l;
                    break;
                }
            }
            if (stand == null || stand.distance(me) > maxJump || stand.distance(me) < 2.0) continue;
            if (this.move == Move.HOVER) {                          // 0.29.1: gleich in Flughoehe erscheinen
                Location high = stand.clone();
                high.setY(hoverY(stand));
                if (freeAt(high)) stand = high;
            }
            if (from != null && !clearLine(stand.clone().add(0, 1.6, 0), from.getEyeLocation())) continue;
            World w = me.getWorld();
            Location old = center();
            w.spawnParticle(Particle.END_ROD, old, 24, 0.3, 0.8, 0.3, 0.06);
            w.spawnParticle(Particle.FLASH, old, 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
            w.playSound(old, "minecraft:entity.enderman.teleport", SoundCategory.HOSTILE, 0.8f, 1.7f);
            stand.setYaw(this.yaw);
            stand.setPitch(0);
            stop();
            this.body.teleport(stand);
            if (from != null) {
                Vector look = from.getLocation().toVector().subtract(stand.toVector());
                if (look.getX() * look.getX() + look.getZ() * look.getZ() > 1.0E-4) {
                    this.yaw = (float) Math.toDegrees(Math.atan2(-look.getX(), look.getZ()));
                }
            }
            Location now = center();
            w.spawnParticle(Particle.END_ROD, now, 24, 0.3, 0.8, 0.3, 0.06);
            w.playSound(now, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 1.4f, 1.6f);
            return true;
        }
        return false;
    }

    private double flatDistance(Player p) {
        Location a = this.body.getLocation(), b = p.getLocation();
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Boden unter dieser Stelle (Fuesse), hoechstens 24 Bloecke tiefer; null ueber dem Abgrund. */
    private static Location groundOrNull(Location at) {
        Location l = at.clone();
        l.setY(Math.floor(at.getY()));
        for (int i = 0; i < 24; i++) {
            if (!l.getBlock().getRelative(0, -1, 0).isPassable()) return l;
            l.add(0, -1, 0);
        }
        return null;
    }

    /** Flughoehe von Raphael ueber diesem Boden, unter niedrigen Decken entsprechend tiefer. */
    private double hoverY(Location ground) {
        double h = ServantOptions.figureValue(this.kind, this.variant, "hover-height", 5.0);
        double want = ground.getY() + h;
        double ceil = ceilingAbove(ground, (int) Math.ceil(h) + 3);
        double room = 1.9 * sizeFactor() + 0.2;
        return want > ceil - room ? Math.max(ground.getY(), ceil - room) : want;
    }

    /** 0.29.1 DI1: Raphael haelt sich hoch ueber dem Boden (ausser Reichweite von Schwertern) und steigt bzw. sinkt sanft. */
    private void hoverHold() {
        Location me = this.body.getLocation();
        Location ground = groundOrNull(me.clone().add(0, 0.1, 0));
        if (ground == null) {
            hoverInPlace();
            return;
        }
        double dy = hoverY(ground) - me.getY();
        if (Math.abs(dy) < 0.05) {
            hoverInPlace();
            return;
        }
        Location next = me.clone().add(0, Math.max(-0.2, Math.min(0.2, dy)), 0);
        if (freeAt(next)) moveTo(next);
        else hoverInPlace();
    }

    /** 0.29.1: Gabriel springt nach jedem Treffer weg (hoechstens alle halbe Sekunde). */
    private void tickHitBlink() {
        Player p = this.hitBreaker;
        if (p == null) return;
        this.hitBreaker = null;
        if (this.state == State.SONG || this.anchor != null || this.age < this.nextHitBlink || !p.isValid()) return;
        this.nextHitBlink = this.age + 10;
        if (blinkAway(p, val(Ability.HARM_SONG, "flee-min", 8), val(Ability.HARM_SONG, "flee-max", 13)) && this.state == State.WINDUP) {
            enter(State.CHASE);                                  // Ausholen abgebrochen
        }
    }

    /** 0.29.1 DI3: beidhaendiger Schlag mit der Hellebarde auf den Boden vor ihm. */
    private void halberdChop(Location at) {
        World w = at.getWorld();
        double reach = val(Ability.HALBERD, "reach", 3.8) * sizeFactor();
        Vector f = forward();
        Location impact = groundBelow(at.clone().add(f.clone().multiply(reach * 0.85)).add(0, 1.0, 0));
        double r = val(Ability.HALBERD, "impact-radius", 1.6) * sizeFactor();
        de.patrick.forgottenruins.lab.LabZones.line(this.body, at, f, reach + 0.4, 0.9);             // 0.84 Labor: Schaft und Klinge
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, impact, r);                         // ... und Einschlag
        for (Player p : w.getPlayers()) {
            if (!isFair(p)) continue;
            Location pl = p.getLocation();
            if (Math.abs(pl.getY() - impact.getY()) > 2.5) continue;
            // getroffen: nahe der Einschlagstelle oder auf der Linie davor (Schaft und Klinge)
            double dx = pl.getX() - at.getX(), dz = pl.getZ() - at.getZ();
            double along = dx * f.getX() + dz * f.getZ();
            double side = Math.abs(dx * f.getZ() - dz * f.getX());
            boolean onLine = along > 0.3 && along < reach + 0.4 && side < 0.9;
            boolean nearImpact = Math.hypot(pl.getX() - impact.getX(), pl.getZ() - impact.getZ()) <= r;
            if (!onLine && !nearImpact) continue;
            if (!this.body.hasLineOfSight(p)) continue;
            this.manager.effects().hurt(p, val(Ability.HALBERD, "damage", 7), ServantEffects.HOLY_DAMAGE, this.body);
            p.setVelocity(f.clone().multiply(0.5).setY(0.3));
        }
        org.bukkit.block.data.BlockData ground = impact.clone().add(0, -0.5, 0).getBlock().getBlockData();
        if (ground.getMaterial().isAir()) ground = Material.STONE.createBlockData();
        w.spawnParticle(Particle.BLOCK, impact.clone().add(0, 0.1, 0), 24, 0.5, 0.1, 0.5, 0, ground);
        w.spawnParticle(Particle.CRIT, impact.clone().add(0, 0.3, 0), 12, 0.4, 0.2, 0.4, 0.2);
        w.spawnParticle(Particle.DUST, impact.clone().add(0, 0.3, 0), 6, 0.4, 0.1, 0.4, 0, GOLD_DUST);
        w.playSound(impact, "minecraft:item.mace.smash_ground", SoundCategory.HOSTILE, 1.2f, 0.9f);
        w.playSound(at, "minecraft:entity.player.attack.strong", SoundCategory.HOSTILE, 1.0f, 0.6f);
    }

    // ---------------- DI2: Heil-Lied und Schadens-Lied (Engel V4) ----------------

    /** Melodien in Halbtonschritten fuer den Notenblock (0 = Fis, 12 = Fis eine Oktave hoeher, 24 = hoechster Ton). */
    private static final int[] HEAL_MELODY = {7, 11, 14, 19, 14, 11, 7, 11, 12, 16, 19, 24, 19, 16, 14, 7};
    private static final int[] HARM_MELODY = {6, 6, 9, 6, 5, 5, 2, 5, 6, 9, 13, 12, 6, 5, 2, 1};

    private boolean anyAllyHurt(double radius, double below) {
        for (Servant o : allies(radius, true)) {
            if (o.body.getHealth() < o.maxHealth() * below) return true;
        }
        return false;
    }

    private void startSong(Ability a) {
        this.song = a;
        this.songNote = 0;
        this.songIdle = 0;
        // waehrend des Lieds sind beide Lieder gesperrt; die Pause beginnt erst am Ende
        this.readyAt.put(Ability.HEAL_SONG, Integer.MAX_VALUE);
        this.readyAt.put(Ability.HARM_SONG, Integer.MAX_VALUE);
        enter(State.SONG);
    }

    private void song(Player target) {
        if (this.choirLed) {                                  // 0.60.1: Chor – Ton und Wirkung kommen vom Dirigenten
            this.songBreaker = null;
            stop();
            if (target != null) face(target.getLocation());
            this.stateTicks++;
            return;
        }
        if (this.songBreaker != null) {
            Player p = this.songBreaker;
            this.songBreaker = null;
            endSong(true, p);
            return;
        }
        stop();
        if (target != null) face(target.getLocation());
        Ability a = this.song == null ? Ability.HARM_SONG : this.song;
        boolean heal = a == Ability.HEAL_SONG;
        int t = ++this.stateTicks;
        World w = this.body.getWorld();
        Location horn = handPosition(1.0);
        // Musik: Trompete, dazu Glocke (Heil) bzw. Didgeridoo (Schaden) auf jedem vierten Ton
        int beat = Math.max(2, (int) Math.round(val(a, "beat-ticks", heal ? 5 : 6)));
        if (t % beat == 0) {
            int[] melody = heal ? HEAL_MELODY : HARM_MELODY;
            int n = melody[this.songNote % melody.length];
            float pitch = (float) Math.pow(2.0, (n - 12) / 12.0);
            float vol = (float) val(a, "volume", 1.6);
            w.playSound(horn, "minecraft:block.note_block.trumpet", SoundCategory.HOSTILE, vol, pitch);
            if (this.songNote % 4 == 0) {
                if (heal) w.playSound(horn, "minecraft:block.note_block.bell", SoundCategory.HOSTILE, vol * 0.6f, pitch);
                else w.playSound(horn, "minecraft:block.note_block.didgeridoo", SoundCategory.HOSTILE, vol * 0.8f, 0.5f);
            }
            w.spawnParticle(Particle.NOTE, horn.clone().add(0, 0.3, 0), 0, n / 24.0, 0, 0, 1);
            this.songNote++;
        }
        double radius = songRadius(a);
        int pulse = Math.max(5, ticks(a, "pulse-seconds", heal ? 1.0 : 1.5));
        if (t % pulse == 0) {
            boolean any = heal ? healPulse(radius, val(a, "heal", 2)) : harmPulse(radius, val(a, "damage", 2));
            this.songIdle = any ? 0 : this.songIdle + pulse;
            songRing(radius, heal);
        }
        if (t >= ticks(a, "max-seconds", 20) || this.songIdle >= ticks(a, "idle-end-seconds", 3)) endSong(false, target);
    }

    private boolean healPulse(double radius, double amount) {
        boolean any = false;
        for (Servant o : allies(radius, true)) {
            double max = o.maxHealth(), h = o.body.getHealth();
            if (h >= max - 0.01) continue;
            o.body.setHealth(Math.min(max, h + amount));
            Location c = o.center().add(0, 0.8 * o.opts.scale(), 0);
            c.getWorld().spawnParticle(Particle.HEART, c, 2, 0.3, 0.2, 0.3, 0);
            c.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, o.center(), 6, 0.4, 0.6, 0.4, 0);
            any = true;
        }
        return any;
    }

    private boolean harmPulse(double radius, double damage) {
        boolean any = false;
        Location me = this.body.getLocation();
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, radius);                         // 0.84 Labor
        for (Player p : me.getWorld().getPlayers()) {
            if (!isFair(p) || p.getLocation().distanceSquared(me) > radius * radius || !this.body.hasLineOfSight(p)) continue;
            this.manager.effects().hurt(p, damage, ServantEffects.HOLY_DAMAGE, this.body);
            p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.0, 0), 8, 0.3, 0.5, 0.3, 0, SONG_HARM_DUST);
            any = true;
        }
        return any;
    }

    /** Ring am Boden, so weit das Lied reicht. */
    private void songRing(double radius, boolean heal) {
        Location c = this.body.getLocation().add(0, 0.2, 0);
        World w = c.getWorld();
        int n = (int) Math.max(16, radius * 5);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            w.spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0.05, 0, 0,
                    heal ? SONG_HEAL_DUST : SONG_HARM_DUST);
        }
    }

    /**
     * Lied zu Ende (oder abgebrochen): beide Lieder machen Pause. Abgebrochen: er teleportiert sich weg.
     */
    private void endSong(boolean interrupted, Player target) {
        Ability a = this.song == null ? Ability.HARM_SONG : this.song;
        int pause = between(ticks(a, "pause-min-seconds", 20), Math.max(ticks(a, "pause-min-seconds", 20), ticks(a, "pause-max-seconds", 25)));
        this.readyAt.put(Ability.HEAL_SONG, this.age + pause);
        this.readyAt.put(Ability.HARM_SONG, this.age + pause);
        this.song = null;
        World w = this.body.getWorld();
        Location horn = handPosition(1.0);
        if (interrupted) {
            w.playSound(horn, "minecraft:block.note_block.trumpet", SoundCategory.HOSTILE, 1.4f, 0.5f);
            w.playSound(horn, "minecraft:entity.allay.hurt", SoundCategory.HOSTILE, 1.0f, 0.7f);
            if (this.anchor == null) blinkAway(target, val(Ability.HARM_SONG, "flee-min", 8), val(Ability.HARM_SONG, "flee-max", 13));
        } else {
            w.playSound(horn, "minecraft:item.goat_horn.sound.3", SoundCategory.HOSTILE, 0.8f, 1.4f);
        }
        enter(State.RECOVER);
    }

    /** Von einem Spieler getroffen (ServantManager): ein laufendes Lied bricht ab. */
    void struckByPlayer(Player p) {
        if (arenaDevil() && isFair(p) && this.foe != p) setFoe(p);   // 0.82: wer ihn trifft, wird sofort sein Gegner
        if (this.choirLed || choirMember()) return;            // 0.60.1: der Chor singt weiter
        if (this.state == State.SONG) this.songBreaker = p;
        else if (this.opts.abilities().getFirst() == Ability.HARM_SONG) this.hitBreaker = p;    // 0.29.1: nach jedem Treffer weg
    }

    // ---------------- DI3: Wirbel (Engel V5) ----------------

    private void whirl(Player target) {
        stop();
        int dur = ticks(Ability.WHIRL, "seconds", 2.4);
        this.yaw = wrap(this.yaw + (float) val(Ability.WHIRL, "spin-degrees", 40));
        Location me = this.body.getLocation();
        World w = me.getWorld();
        // langsam auf das Ziel zu
        if (target != null && target.getWorld() == w) {
            Vector d = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation()).toVector().subtract(me.toVector()).setY(0);
            if (d.length() > 1.2) {
                Location stand = standableNear(me.clone().add(d.normalize().multiply(val(Ability.WHIRL, "move-speed", 0.12))));
                if (stand != null) moveTo(stand);
            }
        }
        double r = val(Ability.WHIRL, "radius", 3.2) * sizeFactor();
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, me, r);                              // 0.84 Labor
        int interval = Math.max(2, (int) Math.round(val(Ability.WHIRL, "hit-interval-ticks", 8)));
        if (this.stateTicks % interval == 0) {
            for (Player p : w.getPlayers()) {
                if (!isFair(p)) continue;
                Location pl = p.getLocation();
                double dx = pl.getX() - me.getX(), dz = pl.getZ() - me.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > r || Math.abs(pl.getY() - me.getY()) > 2.2) continue;
                this.manager.effects().hurt(p, val(Ability.WHIRL, "damage", 4), ServantEffects.HOLY_DAMAGE, this.body);
                Vector push = dist < 0.1 ? forward() : new Vector(dx, 0, dz).normalize();
                p.setVelocity(push.multiply(val(Ability.WHIRL, "knockback", 0.8)).setY(0.35));
            }
            w.playSound(me, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 1.0f, 0.7f);
        }
        Vector f = forward();
        for (int i = 0; i < 3; i++) {
            Vector d = f.clone().rotateAroundY(Math.PI * 2 * i / 3);
            w.spawnParticle(Particle.SWEEP_ATTACK, me.clone().add(d.multiply(r * 0.6)).add(0, 1.1 * this.opts.scale(), 0), 1, 0, 0, 0, 0);
        }
        if (this.stateTicks % 10 == 0) w.playSound(me, "minecraft:entity.breeze.whirl", SoundCategory.HOSTILE, 1.3f, 0.8f);
        if (++this.stateTicks >= dur) enter(State.RECOVER);
    }

    // ---------------- DI4 / DI6: Fliegen (Teufel V3, V5) ----------------

    /** Kreist ueber dem Ziel; die Hoehe schwankt langsam zwischen hover-height-min und -max. */
    private void flyAround(Player target) {
        Ability main = this.opts.abilities().getFirst();
        boolean potion = main == Ability.POTION;
        double radius = val(main, "orbit-radius", potion ? 7 : 5);
        double hMin = val(main, "hover-height-min", potion ? 2 : 3), hMax = Math.max(hMin, val(main, "hover-height-max", potion ? 4.5 : 5));
        this.orbit += this.orbitDir * val(main, "orbit-speed", 0.035);
        double h = hMin + (hMax - hMin) * (0.5 + 0.5 * Math.sin(this.age * 0.035));
        Location t = target.getLocation();
        Location want = t.clone().add(Math.cos(this.orbit) * radius, 0, Math.sin(this.orbit) * radius);
        want.setY(t.getY() + h);
        double ceil = ceilingAbove(t, (int) Math.ceil(hMax) + 3);
        double room = 1.9 * sizeFactor() + 0.3;
        if (want.getY() > ceil - room) want.setY(Math.max(t.getY() + 0.5, ceil - room));
        face(t);
        flyToward(want, val(main, "fly-speed", potion ? 0.28 : 0.32));
        if (this.age % 12 == 0) this.body.getWorld().playSound(this.body.getLocation(), "minecraft:entity.phantom.flap",
                SoundCategory.HOSTILE, 0.6f, potion ? 1.4f : 0.9f);
    }

    private void hoverInPlace() {
        this.body.setVelocity(new Vector());
    }

    /** Hoehe des ersten festen Blocks ueber at (hoechstens max Bloecke). */
    private static double ceilingAbove(Location at, int max) {
        Block b = at.getBlock();
        for (int dy = 1; dy <= max; dy++) if (!b.getRelative(0, dy, 0).isPassable()) return b.getY() + dy;
        return at.getY() + max + 3;
    }

    /** Platz fuer den fliegenden Koerper an dieser Stelle? */
    private boolean freeAt(Location l) {
        double height = 1.9 * sizeFactor();
        for (double dy = 0; dy <= height; dy += 0.9) {
            Block b = l.clone().add(0, dy, 0).getBlock();
            if (!b.isPassable() || b.isLiquid()) return false;
        }
        Block top = l.clone().add(0, height, 0).getBlock();
        return top.isPassable() && !top.isLiquid();
    }

    private void flyToward(Location want, double speed) {
        Location me = this.body.getLocation();
        Vector d = want.toVector().subtract(me.toVector());
        double len = d.length();
        if (len < 0.15) {
            hoverInPlace();
            return;
        }
        Vector step = d.multiply(Math.min(speed, len) / len);
        Location next = me.clone().add(step);
        if (!freeAt(next)) {
            Location up = me.clone().add(0, speed, 0);
            Location flat = me.clone().add(step.getX(), 0, step.getZ());
            if (freeAt(up) && step.getY() > -0.05) next = up;              // ueber das Hindernis steigen
            else if (freeAt(flat)) next = flat;
            else {
                this.orbitDir = -this.orbitDir;                             // andersherum weiterkreisen
                hoverInPlace();
                return;
            }
        }
        moveTo(next);
    }

    /**
     * DI4 (0.29.1): Sturzflug in einem fluessigen Bogen. Er fliegt mit dem Dreizack voraus auf den Spieler zu, durch ihn
     * hindurch (bzw. knapp daran vorbei, wenn der ausweicht) und auf der anderen Seite wieder hoch. Quadratische
     * Bezierkurve von der Flughoehe ueber die Brust des Spielers zu einem Punkt hinter ihm in Flughoehe.
     */
    private void startSwoop(Player target) {
        Location at = this.body.getLocation();
        Location tl = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation());
        Vector p0 = at.toVector();
        Vector mid = tl.toVector().add(new Vector(0, val(Ability.PLUNGE, "aim-height", 0.3), 0));
        Vector flat = mid.clone().subtract(p0).setY(0);
        if (flat.lengthSquared() < 0.25) flat = forward();
        flat.normalize();
        Vector p2 = mid.clone().add(flat.multiply(val(Ability.PLUNGE, "exit-distance", 6)));
        p2.setY(tl.getY() + val(Ability.PLUNGE, "exit-height", 4));
        // Kontrollpunkt so, dass die Kurve bei t = 0,5 genau durch mid geht
        Vector p1 = mid.clone().multiply(2).subtract(p0.clone().add(p2).multiply(0.5));
        this.swoopP0 = p0;
        this.swoopP1 = p1;
        this.swoopP2 = p2;
        this.swoopT = 0;
        this.dashHit.clear();
        enter(State.PLUNGE);
    }

    private Vector swoopAt(double t) {
        double u = 1 - t;
        return this.swoopP0.clone().multiply(u * u).add(this.swoopP1.clone().multiply(2 * u * t)).add(this.swoopP2.clone().multiply(t * t));
    }

    private Vector swoopDir(double t) {
        return this.swoopP1.clone().subtract(this.swoopP0).multiply(2 * (1 - t)).add(this.swoopP2.clone().subtract(this.swoopP1).multiply(2 * t));
    }

    private void plunge() {
        Location from = this.body.getLocation();
        World w = from.getWorld();
        Vector d = swoopDir(this.swoopT);
        double dl = Math.max(1.0E-3, d.length());
        double t2 = Math.min(1.0, this.swoopT + val(Ability.PLUNGE, "speed", 0.9) / dl);
        Location next = swoopAt(t2).toLocation(w);
        if (!freeAt(next)) {
            // am tiefsten Punkt knapp ueber den Boden heben statt abzubrechen
            Location lifted = null;
            for (int i = 1; i <= 4 && lifted == null; i++) {
                Location up = next.clone().add(0, i * 0.4, 0);
                if (freeAt(up)) lifted = up;
            }
            if (lifted == null) {
                endSwoop(from);
                return;
            }
            next = lifted;
        }
        Vector dir = swoopDir(t2);
        double horiz = Math.hypot(dir.getX(), dir.getZ());
        if (horiz > 1.0E-3) this.yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
        this.pitch = (float) Math.toDegrees(Math.atan2(-dir.getY(), Math.max(1.0E-3, horiz)));
        moveTo(next);
        this.swoopT = t2;
        Location c = next.clone().add(0, 0.9 * this.opts.scale(), 0);
        Location tip = c.clone().add(dir.clone().normalize().multiply(1.2 * this.opts.scale()));
        double r = val(Ability.PLUNGE, "hit-radius", 1.5) * sizeFactor();
        de.patrick.forgottenruins.lab.LabZones.sphere(this.body, c, r);                               // 0.84 Labor: Koerper ...
        de.patrick.forgottenruins.lab.LabZones.sphere(this.body, tip, r);                             // ... und Spitze
        for (Player p : w.getPlayers()) {
            if (!isFair(p) || this.dashHit.contains(p.getUniqueId())) continue;
            Location pc = p.getLocation().add(0, 0.9, 0);
            if (pc.distanceSquared(c) > r * r && pc.distanceSquared(tip) > r * r) continue;
            this.dashHit.add(p.getUniqueId());
            this.manager.effects().hurt(p, val(Ability.PLUNGE, "damage", 8), ServantEffects.CLAW_DAMAGE, this.body);
            Vector push = dir.clone().setY(0);
            if (push.lengthSquared() < 1.0E-4) push = forward();
            p.setVelocity(push.normalize().multiply(val(Ability.PLUNGE, "knockback", 1.0)).setY(0.45));
            w.playSound(p.getLocation(), "minecraft:item.trident.hit", SoundCategory.HOSTILE, 1.2f, 0.8f);
            w.spawnParticle(Particle.DUST, pc, 8, 0.3, 0.4, 0.3, 0, EMBER_DUST);
        }
        w.spawnParticle(Particle.LARGE_SMOKE, c, 1, 0.2, 0.2, 0.2, 0.01);
        if (this.stateTicks++ % 5 == 0) w.playSound(c, "minecraft:entity.phantom.flap", SoundCategory.HOSTILE, 1.0f, 0.6f);
        if (t2 >= 1.0) endSwoop(next);
    }

    private void endSwoop(Location at) {
        this.pitch = 0;
        at.getWorld().playSound(at, "minecraft:entity.ender_dragon.flap", SoundCategory.HOSTILE, 1.0f, 0.9f);
        enter(State.RECOVER);
    }

    // ---------------- DI5: Flaechenschlag und Keulenwurf (Teufel V4) ----------------

    /** Schlag auf den Boden: alle Spieler im Umkreis nehmen Schaden und werden weggestossen. */
    private void groundSlam(Location at, double radius, double damage, double knockback, float volume) {
        World w = at.getWorld();
        de.patrick.forgottenruins.lab.LabZones.circle(this.body, at, radius);                         // 0.84 Labor
        for (Player p : w.getPlayers()) {
            if (!isFair(p)) continue;
            Location pl = p.getLocation();
            double dx = pl.getX() - at.getX(), dz = pl.getZ() - at.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius || Math.abs(pl.getY() - at.getY()) > 2.5) continue;
            this.manager.effects().hurt(p, damage, ServantEffects.CLAW_DAMAGE, this.body);
            Vector push = d < 0.1 ? forward() : new Vector(dx, 0, dz).normalize();
            p.setVelocity(push.multiply(knockback).setY(0.5));
        }
        org.bukkit.block.data.BlockData ground = at.clone().add(0, -0.5, 0).getBlock().getBlockData();
        if (ground.getMaterial().isAir()) ground = Material.NETHERRACK.createBlockData();
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            w.spawnParticle(Particle.BLOCK, at.clone().add(Math.cos(a) * radius * 0.7, 0.2, Math.sin(a) * radius * 0.7), 4, 0.3, 0.1, 0.3, 0, ground);
        }
        w.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.4, 0), 1, 0, 0, 0, 0);
        w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 0.3, 0), 12, radius / 3, 0.1, radius / 3, 0.02);
        w.playSound(at, "minecraft:item.mace.smash_ground_heavy", SoundCategory.HOSTILE, 1.5f * volume, 0.7f);
        w.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.6f * volume, 0.6f);
    }

    /** Hat diese Figur eine Keule (Teile club...)? */
    private boolean hasClub() {
        StatueModels.Variant v = model();
        for (int i = 0; i < v.parts().size(); i++) if (isClubPart(v, i)) return true;
        return false;
    }

    /** Geworfene oder liegende Keule: die Keulenteile der Figur als eigene Displays. */
    private final class ThrownClub {
        final List<ItemDisplay> parts = new ArrayList<>();
        /** Teil relativ zum Drehpunkt der Keule, beim Flug. */
        final List<Matrix4f> flight = new ArrayList<>();
        /** Teil relativ zur Liegestelle. */
        final List<Matrix4f> lying = new ArrayList<>();
        final Location pos;
        final Vector vel;
        final org.joml.Vector3f axis;
        boolean landed;
        float spin;
        int life;

        ThrownClub(Location pos, Vector vel) {
            this.pos = pos;
            this.vel = vel;
            Vector h = vel.clone().setY(0);
            if (h.lengthSquared() < 1.0E-4) h = forward();
            h.normalize();
            this.axis = new org.joml.Vector3f((float) h.getZ(), 0f, (float) -h.getX());
        }

        void place() {
            Location at = this.pos.clone();
            at.setYaw(0);
            at.setPitch(0);
            for (int i = 0; i < this.parts.size(); i++) {
                ItemDisplay d = this.parts.get(i);
                d.teleport(at);
                Matrix4f m = this.landed ? new Matrix4f(this.lying.get(i))
                        : new Matrix4f().rotate(this.spin, this.axis).mul(this.flight.get(i));
                send(d, m, 1);
            }
        }

        void remove() {
            for (ItemDisplay d : this.parts) d.remove();
            this.parts.clear();
        }
    }

    /** Matrizen der Keulenteile in einer Haltung, mit Gier und Groesse der Figur (Displays stehen am Koerper). */
    private List<Matrix4f> clubMatrices(int pose, List<Integer> indexOut) {
        StatueModels.Variant v = model();
        Matrix4f[] mats = v.livingPoses().get(v.livingPose(pose));
        Matrix4f base = new Matrix4f().rotateY((float) Math.toRadians(180.0 - this.yaw)).scale((float) this.opts.scale());
        List<Matrix4f> out = new ArrayList<>();
        for (int i = 0; i < v.parts().size(); i++) {
            if (!isClubPart(v, i)) continue;
            out.add(new Matrix4f(base).mul(mats[i]));
            indexOut.add(i);
        }
        return out;
    }

    /** Mitte der Keule: zwischen Griff und Kopf. */
    private static org.joml.Vector3f clubCenter(List<Matrix4f> mats) {
        org.joml.Vector3f c = new org.joml.Vector3f();
        for (Matrix4f m : mats) c.add(m.getTranslation(new org.joml.Vector3f()));
        return c.div(Math.max(1, mats.size()));
    }

    private void throwClub(Player target) {
        StatueModels.Variant v = model();
        List<Integer> idx = new ArrayList<>();
        List<Matrix4f> mats = clubMatrices(StatueModels.LIVING_SPECIAL_B, idx);
        if (mats.isEmpty()) return;
        org.joml.Vector3f c = clubCenter(mats);
        Location start = this.body.getLocation().add(c.x, c.y, c.z);
        start.setYaw(0);
        start.setPitch(0);
        // Flugbahn: Bogen auf die Stelle, an der der Spieler bei der Landung ungefaehr sein wird
        double g = CLUB_GRAVITY;
        Location aim = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation());
        double flat = Math.hypot(aim.getX() - start.getX(), aim.getZ() - start.getZ());
        double tFlight = Math.max(8, Math.min(30, flat / Math.max(0.2, val(Ability.CLUB_THROW, "speed", 0.7))));
        aim.add(target.getVelocity().clone().setY(0).multiply(tFlight * 0.5));
        Vector vel = new Vector((aim.getX() - start.getX()) / tFlight,
                (aim.getY() + 0.3 - start.getY() + 0.5 * g * tFlight * tFlight) / tFlight, (aim.getZ() - start.getZ()) / tFlight);
        ThrownClub tc = new ThrownClub(start, vel);
        // ruhende Lage: die Keule aus der Ruhehaltung, um 90 Grad gekippt, liegt flach
        List<Matrix4f> rest = clubMatrices(StatueModels.LIVING_IDLE, new ArrayList<>());
        org.joml.Vector3f c0 = clubCenter(rest);
        for (int k = 0; k < mats.size(); k++) {
            tc.flight.add(new Matrix4f().translate(-c.x, -c.y, -c.z).mul(mats.get(k)));
            tc.lying.add(new Matrix4f().rotate((float) (Math.PI / 2), tc.axis).translate(-c0.x, -c0.y, -c0.z).mul(rest.get(k)));
            net.kyori.adventure.key.Key key = v.parts().get(idx.get(k)).model(finish());
            ItemDisplay d = spawnPart(start, key, false);
            d.setTeleportDuration(1);
            d.setViewRange(1.5f);
            tc.parts.add(d);
        }
        this.club = tc;
        tc.place();
        this.sentPose = -1;                                       // Keulenteile an der Figur ausblenden
        World w = start.getWorld();
        w.playSound(start, "minecraft:item.trident.throw", SoundCategory.HOSTILE, 1.4f, 0.5f);
        w.playSound(start, "minecraft:entity.player.attack.sweep", SoundCategory.HOSTILE, 1.0f, 0.5f);
    }

    private static final double CLUB_GRAVITY = 0.06;

    private void tickClub() {
        ThrownClub c = this.club;
        if (c == null) return;
        c.life++;
        World w = c.pos.getWorld();
        if (!c.landed) {
            c.vel.setY(c.vel.getY() - CLUB_GRAVITY);
            double len = c.vel.length();
            org.bukkit.util.RayTraceResult hit = len < 1.0E-4 ? null : w.rayTrace(c.pos, c.vel.clone().multiply(1.0 / len), len,
                    org.bukkit.FluidCollisionMode.ALWAYS, true, 0.35, e -> e instanceof Player p && isFair(p));
            if (hit != null || c.life > 100 || !c.pos.isChunkLoaded()) {
                Location at = hit != null ? hit.getHitPosition().toLocation(w) : c.pos.clone();
                landClub(c, at);
                return;
            }
            c.pos.add(c.vel);
            c.spin += (float) val(Ability.CLUB_THROW, "spin", 0.55);
            c.place();
            if (c.life % 3 == 0) w.spawnParticle(Particle.SMOKE, c.pos, 1, 0.05, 0.05, 0.05, 0.01);
        } else if (c.life % 15 == 0) {
            w.spawnParticle(Particle.LARGE_SMOKE, c.pos.clone().add(0, 0.2, 0), 1, 0.2, 0.05, 0.2, 0.005);
        }
    }

    private void landClub(ThrownClub c, Location at) {
        Location ground = groundBelow(at.clone().add(0, 0.5, 0));
        groundSlam(ground, val(Ability.CLUB_THROW, "radius", 3.0) * sizeFactor(), val(Ability.CLUB_THROW, "damage", 7),
                val(Ability.CLUB_THROW, "knockback", 0.9), 0.9f);
        c.landed = true;
        c.life = 0;
        c.pos.setX(ground.getX());
        c.pos.setY(ground.getY() + 0.25);
        c.pos.setZ(ground.getZ());
        c.place();
    }

    /** Ohne Keule: hingehen und aufheben. Liegt sie zu lange (unerreichbar), kehrt sie von selbst zurueck. */
    private void fetchClub(Player target) {
        ThrownClub c = this.club;
        if (!c.landed) {
            stop();
            if (target != null) face(target.getLocation());
            return;
        }
        Location me = this.body.getLocation();
        if (me.getWorld() != c.pos.getWorld()) {
            pickUpClub(false);
            return;
        }
        double dx = c.pos.getX() - me.getX(), dz = c.pos.getZ() - me.getZ();
        if (dx * dx + dz * dz <= Math.pow(val(Ability.CLUB_THROW, "pickup-distance", 1.8), 2) && Math.abs(c.pos.getY() - me.getY()) < 2.5) {
            pickUpClub(true);
            return;
        }
        if (c.life > ticks(Ability.CLUB_THROW, "fetch-timeout-seconds", 12)) {
            pickUpClub(false);
            return;
        }
        face(c.pos);
        if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) this.body.getPathfinder().moveTo(c.pos, 1.0);
    }

    private void pickUpClub(boolean byHand) {
        ThrownClub c = this.club;
        if (c == null) return;
        World w = c.pos.getWorld();
        if (byHand) {
            w.playSound(c.pos, "minecraft:item.armor.equip_netherite", SoundCategory.HOSTILE, 1.2f, 0.6f);
            w.playSound(c.pos, "minecraft:entity.hoglin.ambient", SoundCategory.HOSTILE, 0.8f, 0.6f);
        } else {
            w.spawnParticle(Particle.LARGE_SMOKE, c.pos.clone().add(0, 0.3, 0), 12, 0.3, 0.2, 0.3, 0.02);
            w.spawnParticle(Particle.FLAME, c.pos.clone().add(0, 0.3, 0), 8, 0.3, 0.2, 0.3, 0.02);
            w.playSound(c.pos, "minecraft:block.fire.extinguish", SoundCategory.HOSTILE, 1.0f, 0.6f);
            Location hand = center();
            w.spawnParticle(Particle.FLAME, hand, 10, 0.3, 0.4, 0.3, 0.02);
        }
        c.remove();
        this.club = null;
        this.sentPose = -1;                                       // Keule an der Figur wieder zeigen
        this.cooldown = Math.max(this.cooldown, 15);
    }

    // ---------------- DI6: Trankwurf (Teufel V5) ----------------

    private void throwPotion(Player target) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location from = handPosition(0.5);
        boolean harm = r.nextDouble() < val(Ability.POTION, "harming-share", 0.5);
        boolean strong = val(Ability.POTION, "strong", 0) > 0.5;
        org.bukkit.potion.PotionType type = harm ? (strong ? org.bukkit.potion.PotionType.STRONG_HARMING : org.bukkit.potion.PotionType.HARMING)
                : (strong ? org.bukkit.potion.PotionType.STRONG_POISON : org.bukkit.potion.PotionType.POISON);
        ItemStack item = ItemStack.of(Material.SPLASH_POTION);
        item.editMeta(org.bukkit.inventory.meta.PotionMeta.class, m -> m.setBasePotionType(type));
        // Bogen auf den Spieler (Wurftraenke: Schwerkraft 0,05 je Tick)
        double g = 0.05;
        Location aim = de.patrick.forgottenruins.lab.LabZones.aim(this.body, target.getLocation().add(0, 0.5, 0));
        double flat = Math.hypot(aim.getX() - from.getX(), aim.getZ() - from.getZ());
        double tFlight = Math.max(6, Math.min(30, flat / Math.max(0.2, val(Ability.POTION, "speed", 0.55))));
        aim.add(target.getVelocity().clone().setY(0).multiply(tFlight * 0.6));
        Vector vel = new Vector((aim.getX() - from.getX()) / tFlight,
                (aim.getY() - from.getY() + 0.5 * g * tFlight * tFlight) / tFlight, (aim.getZ() - from.getZ()) / tFlight);
        Location spawnAt = from.clone();
        spawnAt.setYaw(0);
        spawnAt.setPitch(0);
        org.bukkit.entity.ThrownPotion pot = from.getWorld().spawn(spawnAt, org.bukkit.entity.ThrownPotion.class, e -> {
            e.setItem(item);
            e.setShooter(this.body);
        });
        pot.setVelocity(vel);
        World w = from.getWorld();
        w.playSound(from, "minecraft:entity.witch.throw", SoundCategory.HOSTILE, 1.2f, 0.7f);
        w.spawnParticle(Particle.WITCH, from, 6, 0.15, 0.15, 0.15, 0.02);
    }

    // =====================================================================
    // Bewegung, Blickrichtung, Animation
    // =====================================================================

    private void stop() {
        this.body.getPathfinder().stopPathfinding();
    }

    private void face(Location at) {
        if (de.patrick.forgottenruins.lab.LabZones.puppet(this.body)) return;   // 0.84.1 Labor: steht fest, dreht sich nicht
        Vector to = at.toVector().subtract(this.body.getLocation().toVector());
        if (to.getX() * to.getX() + to.getZ() * to.getZ() < 1.0E-4) return;
        float want = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
        float diff = wrap(want - this.yaw);
        float maxTurn = this.state == State.CHASE ? 18f : 30f;
        this.yaw = wrap(this.yaw + Math.max(-maxTurn, Math.min(maxTurn, diff)));
    }

    private Vector forward() {
        double rad = Math.toRadians(this.yaw);
        return new Vector(-Math.sin(rad), 0, Math.cos(rad));
    }

    /** Ungefaehre Position der Haende fuer Geschosse (vor der Brust, Hoehe relativ zur Figur). */
    private Location handPosition(double forwardBy) {
        double s = this.opts.scale();
        return this.body.getLocation().add(forward().multiply(forwardBy * s)).add(0, 1.9 * s + bob(), 0);
    }

    private void animate() {
        int duration;
        switch (this.state) {
            case WINDUP -> {
                this.pose = switch (this.ability) {
                    case THRUST, BREATH -> StatueModels.LIVING_SPECIAL_B;     // Stoss ausholen, Luft holen
                    case LEAP, VOLCANO -> StatueModels.LIVING_SPECIAL_A;      // zum Sprung ducken, Vulkan
                    case SHIELD, PLUNGE, CLUB_THROW -> StatueModels.LIVING_SPECIAL_A;   // Schild, Sturz anfliegen, Wurf ausholen
                    case BLINK -> StatueModels.LIVING_SPECIAL_B;              // Teleport
                    default -> StatueModels.LIVING_WINDUP;
                };
                duration = windupTicks(this.ability);
            }
            case BURST, CHANNEL, BREATHE -> {
                this.pose = StatueModels.LIVING_SPECIAL_A;
                duration = 3;
            }
            case FLY, JUMP -> {
                this.pose = StatueModels.LIVING_SPECIAL_B;
                duration = 4;
            }
            case SONG -> {                                              // DI2: Heil-Lied A, Schadens-Lied B
                this.pose = this.song == Ability.HEAL_SONG ? StatueModels.LIVING_SPECIAL_A : StatueModels.LIVING_SPECIAL_B;
                duration = 6;
            }
            case WHIRL -> {                                             // DI3: Hellebarde ausgestreckt, Figur dreht sich
                this.pose = StatueModels.LIVING_SPECIAL_A;               // 0.29.1: Hellebarde ausgestreckt, nur die Figur dreht sich
                duration = 3;
            }
            case PLUNGE -> {                                            // DI4: Sturz
                this.pose = StatueModels.LIVING_SPECIAL_B;
                duration = 3;
            }
            case DASH -> {
                this.pose = this.dashThrust ? StatueModels.LIVING_SPECIAL_A : StatueModels.LIVING_STRIKE;
                duration = 2;
            }
            case RECOVER -> {
                this.pose = switch (this.ability) {
                    case VOLCANO, CLUB_THROW -> StatueModels.LIVING_SPECIAL_B;
                    case SHIELD -> StatueModels.LIVING_SPECIAL_A;
                    case BLINK, HEAL_SONG, HARM_SONG -> StatueModels.LIVING_IDLE;
                    case PLUNGE -> StatueModels.LIVING_STEP_A;              // 0.29.2: fliegt gleich weiter
                    default -> StatueModels.LIVING_STRIKE;
                };
                duration = 2;
            }
            default -> {
                if (this.brawlSwing > 0) {                              // SH3: Schlag in der Rauferei
                    this.pose = this.brawlSwing > BRAWL_HIT_TICK ? StatueModels.LIVING_WINDUP : StatueModels.LIVING_STRIKE;
                    applyPose(3);
                    return;
                }
                if (this.move != Move.WALK) {                           // Phase 4: Schweben und Fliegen
                    flightPose();
                    return;
                }
                Location now = this.body.getLocation();
                double dx = now.getX() - this.lastPos.getX(), dz = now.getZ() - this.lastPos.getZ();
                boolean moving = now.getWorld() == this.lastPos.getWorld() && dx * dx + dz * dz > 0.03 * 0.03;
                int period = moving ? (this.kind == StatueKind.ENGEL ? 8 : 5) : 20;
                if (++this.stepTicks >= period) {
                    this.stepTicks = 0;
                    this.stepToggle = !this.stepToggle;
                    if (moving && this.kind == StatueKind.TEUFEL && this.stepToggle) {
                        now.getWorld().playSound(now, "minecraft:block.basalt.step", SoundCategory.HOSTILE, 0.5f, 0.7f);
                    }
                }
                this.pose = moving ? (this.stepToggle ? StatueModels.LIVING_STEP_A : StatueModels.LIVING_STEP_B)
                        : StatueModels.LIVING_IDLE;
                duration = period;
            }
        }
        applyPose(duration);
    }

    /**
     * Haltung im Schweben/Fliegen: Engel V3 schlaegt sanft mit den Fluegeln, Teufel V3 wechselt zwischen zwei Flughaltungen (Dreizack vorn), und
     * Anflug, Teufel V5 zwischen "Schweben auf" und "Schweben ab".
     */
    private void flightPose() {
        int period;
        if (this.move == Move.HOVER) {
            period = 10;
            if (++this.stepTicks >= period) {
                this.stepTicks = 0;
                this.stepToggle = !this.stepToggle;
            }
            this.pose = this.stepToggle ? StatueModels.LIVING_STEP_A : StatueModels.LIVING_STEP_B;
            applyPose(5);
            return;
        }
        boolean small = this.opts.abilities().getFirst() == Ability.POTION;
        period = small ? 5 : 7;
        if (++this.stepTicks >= period) {
            this.stepTicks = 0;
            this.stepToggle = !this.stepToggle;
        }
        if (small) this.pose = this.stepToggle ? StatueModels.LIVING_SPECIAL_A : StatueModels.LIVING_SPECIAL_B;
        else this.pose = this.stepToggle ? StatueModels.LIVING_STEP_A : StatueModels.LIVING_STEP_B;   // 0.29.2: Flughaltungen, Dreizack bleibt vorn
        applyPose(period);
    }

    /** Leise Praesenz: Engel mit Lichtfunken, Teufel mit Glut und Rauch. */
    private void ambient() {
        World w = this.body.getWorld();
        double s = this.opts.scale();
        Location at = this.body.getLocation();
        if (this.kind == StatueKind.ENGEL) {
            if (this.age % 6 == 0) w.spawnParticle(Particle.END_ROD, at.clone().add(0, 1.4 * s, 0), 1, 0.5, 0.8, 0.5, 0.005);
            if (this.age % 160 == 0) w.playSound(at, "minecraft:block.amethyst_block.chime", SoundCategory.HOSTILE, 0.8f, 1.2f);
        } else {
            if (this.age % 5 == 0) w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.2 * s, 0), 1, 0.3, 0.6, 0.3, 0.005);
            if (this.age % 7 == 0) w.spawnParticle(Particle.DUST, at.clone().add(0, 1.0 * s, 0), 1, 0.4, 0.7, 0.4, 0, EMBER_DUST);
            if (this.age % 140 == 0) w.playSound(at, "minecraft:entity.blaze.ambient", SoundCategory.HOSTILE, 0.7f, 0.5f);
        }
    }

    /** Boss: feste Pause nach jedem Angriff, leicht gestreut. */
    private int pause() {
        int p = this.opts.attackPauseTicks();
        return p + ThreadLocalRandom.current().nextInt(Math.max(1, p / 4 + 1));
    }

    private static int between(int min, int max) {
        return min + ThreadLocalRandom.current().nextInt(Math.max(1, max - min + 1));
    }

    private static float wrap(float deg) {
        deg %= 360f;
        if (deg >= 180f) deg -= 360f;
        if (deg < -180f) deg += 360f;
        return deg;
    }

    // =====================================================================
    // Zugriff
    // =====================================================================

    public Zombie body() {
        return this.body;
    }

    public StatueKind kind() {
        return this.kind;
    }

    public int variant() {
        return this.variant;
    }

    public Ability ability() {
        return this.ability;
    }

    public ServantOptions options() {
        return this.opts;
    }

    public boolean isBoss() {
        return this.opts.boss();
    }

    /**
     * Phasen eines Bosskampfs: andere Faehigkeiten und eine andere Angriffspause. Was gerade laeuft, wird zu Ende gefuehrt.
     */
    public void setAbilities(List<Ability> abilities, int pauseTicks) {
        this.opts = this.opts.withAbilities(abilities, pauseTicks);
        if (!abilities.contains(this.ability) && this.state == State.CHASE) this.ability = abilities.getFirst();
        this.cooldown = Math.min(this.cooldown, pauseTicks);
    }

    /**
     * Sofortiger Flaechenangriff ohne Ausholen (Rueckkehr eines Bosses mit Wucht, Phase 6.4):
     * Engel loesen eine heilige Druckwelle aus, Teufel einen Feuerring.
     */
    public void slam(double radiusFactor) {
        ServantEffects fx = this.manager.effects();
        Location at = this.body.getLocation();
        if (this.kind == StatueKind.ENGEL) fx.holyWave(this, at, radiusFactor);
        else fx.fireRing(this, at, radiusFactor);
    }

    /** Fuer Tests (/fr boss attack): diese Faehigkeit sofort ausholen, auch wenn sie noch nicht freigeschaltet ist. */
    public boolean forceAbility(Ability a) {
        Player t = target();
        if (t == null || this.state != State.CHASE && this.state != State.RECOVER) return false;
        restoreGravity();
        this.ability = a;
        this.cooldown = 0;
        enter(State.WINDUP);
        stop();
        windupStart(t);
        return true;
    }

    /** 0.84.1 Labor: mitten in einer Faehigkeit (nicht beim Warten)? */
    public boolean busy() {
        return this.state != State.CHASE;
    }

    /** 0.84 Labor: zuletzt bzw. gerade eingesetzte Faehigkeit. */
    public String abilityName() {
        return this.ability == null ? "Nahkampf" : this.ability.displayName();
    }

    /** 0.84 Labor: Pfad der Faehigkeit in der balance.yml. */
    public static String configPath(Ability a) {
        return "servants." + path(a);
    }

    public String stateName() {
        return switch (this.state) {
            case CHASE -> "verfolgt";
            case WINDUP -> "holt aus";
            case RECOVER -> "schlägt zu";
            case DASH -> this.dashThrust ? "stößt zu" : "sprintet";
            case BURST -> "Salve";
            case FLY -> "fliegt";
            case CHANNEL -> "zieht heran";
            case JUMP -> "springt";
            case BREATHE -> "speit Feuer";
            case SONG -> this.song == Ability.HEAL_SONG ? "spielt das Heil-Lied" : "spielt das Schadens-Lied";
            case WHIRL -> "wirbelt";
            case PLUNGE -> "stürzt herab";
        } + (this.shieldTicks > 0 ? ", Schild " + (this.shieldTicks / 20) + " s" : "")
                + (this.club != null ? (this.club.landed ? ", holt die Keule" : ", Keule fliegt") : "")
                + (this.move == Move.FLY ? ", fliegt" : "")
                + (this.brawl != null ? ", prügelt sich mit " + this.brawl.getType().name().toLowerCase(java.util.Locale.ROOT) : "");
    }

    public int cooldownTicks() {
        return this.cooldown;
    }

    /** Fuer Tests: Faehigkeit sofort einsetzen (ueberspringt Abklingzeit und Bedingungen, nicht das Ausholen). */
    public void forceAbility() {
        Player t = target();
        if (t == null) return;
        this.cooldown = 0;
        enter(State.WINDUP);
        stop();
        windupStart(t);
    }

    public int displayCount() {
        return this.displays.size() + (this.eyes != null ? 1 : 0);
    }
}
