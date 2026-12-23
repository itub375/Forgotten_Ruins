package de.patrick.forgottenruins.statue;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.type.Door;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Eine mittlere Statue: unsichtbarer Zombie als Koerper (Trefferbox, Wegfindung) plus ein Item-Display pro Koerperteil.
 * Die Displays werden nicht gespeichert, sondern beim Laden aus den Daten des Zombies neu aufgebaut.
 * Alle Regeln wie in der Mod 0.3.0, siehe README.
 */
public final class Statue {

    public static final double MAX_HEALTH = 80.0;
    public static final double WALK_SPEED = 0.25;
    public static final double WALK_SPEED_MODIFIER = 0.6;
    public static final double KILL_REACH = 1.0;
    public static final double FAR_DISTANCE = 50.0;
    public static final int TELEPORT_DELAY_TICKS = 200;
    public static final int TELEPORT_RADIUS = 10;
    public static final long DUSK_TICK = 12542L, DAWN_TICK = 23460L;
    public static final int CANDLE_RADIUS = 8, TORCH_RADIUS = 5;
    public static final int DARKNESS_RADIUS = 12, DARKNESS_PULSE_TICKS = 40, DARKNESS_MIN_PAUSE = 160, DARKNESS_MAX_PAUSE = 280;
    public static final int STUCK_DELAY_TICKS = 200;
    public static final double STUCK_PROGRESS = 1.5, STUCK_TARGET_MOVED = 3.0;
    public static final int TEST_MODE_RANGE = 16;
    public static final double BLINK_LEAP = 3.0, BLINK_LEAP_KEEP_DISTANCE = 2.0;
    public static final int DUST_INTERVAL = 6;
    public static final int LURE_MIN_PAUSE = 240, LURE_MAX_PAUSE = 500;
    public static final int SCARE_MIN_PAUSE = 200, SCARE_MAX_PAUSE = 440;
    public static final double CREEPER_CHANCE = 0.45;
    public static final double FIRE_RING_INNER = 1.5, FIRE_RING_OUTER = 2.6;
    public static final double RAGE_THRESHOLD = 0.30;
    public static final int RAGE_TELEPORT_MIN = 30, RAGE_TELEPORT_MAX = 60;
    public static final int RAGE_RING_MIN = 5, RAGE_RING_MAX = 8;
    public static final int REPATH_INTERVAL = 10;
    /** So viele Bloecke vor dem Rand des simulierten Bereichs wird eine Statue abgesetzt. */
    public static final int EDGE_MARGIN = 24;
    /** Nach einer Rettung (Totem, Trophaee, Heilige Glocke): so weit weicht sie zurueck, so lange ist ihre Beruehrung harmlos. */
    public static final int RESCUE_RETREAT_MIN = 8, RESCUE_RETREAT_MAX = 12, RESCUE_HARMLESS_TICKS = 60;

    private static final BlockData STONE_DUST = Material.STONE.createBlockData();
    private static final BlockData DECAY_DUST = Material.GRAVEL.createBlockData();
    private static final net.kyori.adventure.key.Key SMALL_TOUCH_DAMAGE = net.kyori.adventure.key.Key.key("forgotten_ruins", "small_statue_touch");
    /** Der Item-Display-Renderer dreht jedes Item um 180 Grad um die Hochachse; das wird hier zurueckgedreht. */
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);

    private static final String[] LURE_SOUNDS = {
            "minecraft:block.stone.step", "minecraft:block.grass.step", "minecraft:block.wooden_door.open",
            "minecraft:block.chest.open", "minecraft:entity.villager.ambient", "minecraft:entity.experience_orb.pickup",
            "minecraft:block.note_block.chime"};
    private static final String[] SCARE_SOUNDS = {
            "minecraft:entity.skeleton.ambient", "minecraft:entity.zombie.ambient",
            "minecraft:entity.zombie.attack_wooden_door", "minecraft:entity.spider.ambient"};

    private final StatueManager manager;
    private final Zombie body;
    private final StatueKind kind;
    private final int variant;
    private final boolean weathered;
    /** Kleine Statue (Phase 4): verkleinertes Modell, eigenes, einfacheres Verhalten. */
    private final boolean small;
    /** Kleine Statuen: Standplatz, zu dem sie nach der Jagd zurueckkehren. */
    private Location home;
    private int homeStuckTicks;
    private final List<ItemDisplay> displays = new ArrayList<>();
    private final List<StatueModels.Part> shownParts = new ArrayList<>();
    private ItemDisplay eyes;

    private int pose;
    private float yaw;
    private boolean seenLastTick = true;
    private Location lastSynced;
    private Location lastPos;
    private int age;
    private int killCooldown;
    private int farTicks;
    private int stuckTicks;
    private double windowStartDistance = -1;
    private Location windowTargetPos;
    private boolean windowNoWay = true;
    private int darknessCooldown = 100;
    private int whisperCooldown = 400;
    private int lureCooldown = LURE_MIN_PAUSE;
    private int scareCooldown = SCARE_MIN_PAUSE;
    /** Kleine Statuen: Pause bis zum naechsten Posaunenstoss bzw. Kichern. */
    private int voiceCooldown = 60;
    private int rageCooldown = RAGE_TELEPORT_MAX;
    private int moveSoundCooldown;
    private boolean vanishing;
    private boolean decayedLastTick;
    private boolean presenceOn;
    /** 0.41 (NE11): haengt kopfueber unter dem Sockel (Nether-Kirche an der Decke). */
    private boolean hanging;
    /** 0.41: Platz ist ein Haengeplatz: nach der Jagd (kleine Statuen) haengt sie sich dort wieder auf. */
    private boolean hangHome;
    /** 0.41: Ticks seit Beginn des Absprungs (dreht sich, dann landet sie), -1 = keiner. */
    private int dropTicks = -1;
    /** Dauer der Drehung beim Absprung (Ticks). */
    private static final int DROP_TURN_TICKS = 14;
    /** Kopfueber: um die Blickachse auf den Kopf gedreht. */
    private static final Matrix4f HANG_FLIP = new Matrix4f().rotateZ((float) Math.PI);

    Statue(StatueManager manager, Zombie body) {
        this.manager = manager;
        this.body = body;
        PersistentDataContainer pdc = body.getPersistentDataContainer();
        this.kind = StatueKind.byId(pdc.getOrDefault(manager.keyKind, PersistentDataType.STRING, "engel"));
        this.variant = pdc.getOrDefault(manager.keyVariant, PersistentDataType.INTEGER, 0);
        this.weathered = pdc.getOrDefault(manager.keyWeathered, PersistentDataType.BOOLEAN, false);
        this.small = "small".equals(pdc.get(manager.keySize, PersistentDataType.STRING));
        String h = pdc.get(manager.keyHome, PersistentDataType.STRING);
        if (h != null) {
            String[] a = h.split(";");
            this.home = new Location(body.getWorld(), Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]),
                    Float.parseFloat(a[3]), 0f);
        }
        this.pose = pdc.getOrDefault(manager.keyPose, PersistentDataType.INTEGER, 0);
        this.yaw = pdc.getOrDefault(manager.keyYaw, PersistentDataType.FLOAT, body.getBodyYaw());
        this.hanging = pdc.getOrDefault(manager.keyHang, PersistentDataType.BOOLEAN, false);
        this.hangHome = pdc.getOrDefault(manager.keyHangHome, PersistentDataType.BOOLEAN, false);
        if (this.hanging) body.setGravity(false);
    }

    // =====================================================================
    // Displays
    // =====================================================================

    void spawnDisplays() {
        removeDisplays();
        StatueModels.Variant v = model();
        Location at = displayLocation();
        for (StatueModels.Part part : v.parts()) {
            if (this.weathered && part.broken()) continue;   // abgebrochene Teile fehlen
            this.displays.add(spawnPart(at, this.weathered ? part.weatheredModel() : part.model(), false));
            this.shownParts.add(part);
        }
        this.lastSynced = at;
        this.presenceOn = false;                          // neue Displays: Helligkeit beim naechsten Tick setzen
        applyPose(false);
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
            e.setViewRange(2.0f);                        // x64 Bloecke
            if (glowing) e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(this.manager.keyPart, PersistentDataType.STRING, this.body.getUniqueId().toString());
        });
    }

    void removeDisplays() {
        for (ItemDisplay d : this.displays) d.remove();
        this.displays.clear();
        this.shownParts.clear();
        if (this.eyes != null) {
            this.eyes.remove();
            this.eyes = null;
        }
    }

    private Location displayLocation() {
        Location l = this.body.getLocation();
        if (this.hanging) l.add(0, hangHeight(), 0);                    // 0.41: Fuesse an der Unterseite des Sockels
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    /** Matrizen der aktuellen Pose mit dem aktuellen Gierwinkel an die Displays schicken. */
    private void applyPose(boolean animate) {
        StatueModels.Variant v = model();
        Matrix4f[] mats = v.poses().get(this.pose);
        Matrix4f yawRot = new Matrix4f().rotateY((float) Math.toRadians(180.0 - this.yaw));
        if (this.hanging) {
            yawRot = this.dropTicks >= 0
                    ? new Matrix4f().translate(0, (float) -hangHeight(), 0).mul(yawRot)   // Absprung: aufgerichtet
                    // 0.41.1: erst im Modell auf den Kopf drehen (um die eigene Blickachse), dann wie sonst ausrichten.
                    // Vorher wurde nach dem Ausrichten um die Welt-z-Achse gedreht: Blick in x-Richtung kehrte sich um.
                    : new Matrix4f(yawRot).mul(HANG_FLIP);                                      // haengt kopfueber
        }
        for (int i = 0; i < this.displays.size(); i++) {
            int idx = v.parts().indexOf(this.shownParts.get(i));
            send(this.displays.get(i), new Matrix4f(yawRot).mul(mats[idx]), animate);
        }
        if (this.eyes != null && v.eyesModel() != null) send(this.eyes, new Matrix4f(yawRot).mul(v.eyePoses().get(this.pose)), animate);
        this.body.getPersistentDataContainer().set(this.manager.keyYaw, PersistentDataType.FLOAT, this.yaw);
    }

    private void send(ItemDisplay d, Matrix4f m, boolean animate) {
        if (this.manager.itemFlip) m.mul(ITEM_FLIP);
        d.setInterpolationDuration(animate ? (this.dropTicks == 0 ? DROP_TURN_TICKS : 2) : 0);
        d.setInterpolationDelay(0);
        d.setTransformationMatrix(m);
    }

    /** Matrizen neu schicken (z. B. nach /fr debug itemflip). */
    public void refresh() {
        applyPose(false);
    }

    public void setPose(int pose) {
        this.pose = Math.floorMod(pose, StatueModels.POSE_COUNT);
        this.body.getPersistentDataContainer().set(this.manager.keyPose, PersistentDataType.INTEGER, this.pose);
        applyPose(false);
    }

    /** Neue Pose, nie dieselbe wie vorher. */
    private void changePose() {
        int next = ThreadLocalRandom.current().nextInt(StatueModels.POSE_COUNT - 1);
        setPose(next >= this.pose ? next + 1 : next);
    }

    private void syncDisplays() {
        Location at = displayLocation();
        if (this.lastSynced != null && this.lastSynced.getWorld() == at.getWorld()
                && this.lastSynced.distanceSquared(at) < 1.0E-6) return;
        for (ItemDisplay d : this.displays) d.teleport(at);
        if (this.eyes != null) this.eyes.teleport(at);
        this.lastSynced = at;
    }

    /**
     * Praesenz einer wachen Statue: Der Engel leuchtet (volle Helligkeit, auch im Dunkeln sichtbar),
     * der Teufel wird fast schwarz. Ruht sie oder steht im Tageslicht, sieht sie wieder wie Stein aus.
     */
    private void updatePresence(boolean awake) {
        boolean on = awake && this.manager.balance() != null && this.manager.balance().presenceEnabled;
        if (on == this.presenceOn) return;
        this.presenceOn = on;
        Display.Brightness b = !on ? null
                : this.kind == StatueKind.ENGEL ? new Display.Brightness(15, 15) : new Display.Brightness(0, 0);
        for (ItemDisplay d : this.displays) d.setBrightness(b);
    }

    /** Leuchtender Engel: gilt nie als "im Dunkeln" (man sieht ihn auch ohne Nachtsicht). */
    public boolean glows() {
        return this.presenceOn && this.kind == StatueKind.ENGEL;
    }

    /** Wut: leuchtende Augen als eigenes Display mit voller Helligkeit. */
    private void updateEyes(boolean show) {
        StatueModels.Variant v = model();
        if (show && this.eyes == null && v.eyesModel() != null) {
            this.eyes = spawnPart(displayLocation(), v.eyesModel(), true);
            applyPose(false);
        } else if (!show && this.eyes != null) {
            this.eyes.remove();
            this.eyes = null;
        }
    }

    // =====================================================================
    // Ziel und Ort
    // =====================================================================

    public UUID targetId() {
        String id = this.body.getPersistentDataContainer().get(this.manager.keyTarget, PersistentDataType.STRING);
        return id == null ? null : UUID.fromString(id);
    }

    /** Das Ziel, wenn es online, in derselben Welt und jagdbar ist. Sonst null (die Statue wartet). */
    public Player target() {
        UUID id = targetId();
        if (id == null) return null;
        Player p = Bukkit.getPlayer(id);
        return p != null && p.getWorld() == this.body.getWorld() && !p.isDead() && isHuntable(p) ? p : null;
    }

    public void setTarget(Player p) {
        setTarget(p, p == null ? null : p.getUniqueId());
    }

    public void setTarget(Player p, UUID id) {
        if (id == null) this.body.getPersistentDataContainer().remove(this.manager.keyTarget);
        else this.body.getPersistentDataContainer().set(this.manager.keyTarget, PersistentDataType.STRING, id.toString());
        this.farTicks = 0;
        resetStuck();
    }

    public void setTestMode(boolean on) {
        this.body.getPersistentDataContainer().set(this.manager.keyTestMode, PersistentDataType.BOOLEAN, on);
    }

    public String siteId() {
        return this.body.getPersistentDataContainer().get(this.manager.keySite, PersistentDataType.STRING);
    }

    public int smallSlot() {
        return this.body.getPersistentDataContainer().getOrDefault(this.manager.keySmallSlot, PersistentDataType.INTEGER, -1);
    }

    public int socket() {
        return this.body.getPersistentDataContainer().getOrDefault(this.manager.keySocket, PersistentDataType.INTEGER, -1);
    }

    static boolean isHuntable(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    /** Testmodus (/fr summon): jagt den naechsten Spieler im Ueberlebensmodus im Umkreis von 16 Bloecken. */
    private void pickTestTarget() {
        if (!this.body.getPersistentDataContainer().getOrDefault(this.manager.keyTestMode, PersistentDataType.BOOLEAN, false)) return;
        if (this.age % 20 != 0) return;
        Player best = null;
        double bestD = TEST_MODE_RANGE * TEST_MODE_RANGE;
        for (Player p : this.body.getWorld().getPlayers()) {
            if (!isHuntable(p) || p.isDead() || this.manager.spares(this.kind, p)) continue;   // Herz des Satans (6.7)
            double d = p.getLocation().distanceSquared(this.body.getLocation());
            if (d <= bestD) { bestD = d; best = p; }
        }
        if (best != null) awaken(best);
    }

    /** Erwachen: ab jetzt wird dieser Spieler gejagt. */
    public void awaken(Player target) {
        if (target == null) return;
        setTarget(target);
        if (!isPinnedByDaylight()) {
            if (this.small) {
                smallVoice();
            } else {
                this.body.getWorld().playSound(this.body.getLocation(), "forgotten_ruins:statue.awaken", SoundCategory.HOSTILE, 1.5f, 0.8f);
            }
        }
    }

    /** 0.99.6: Abschnitt dieses Ortes in balance.yml (z. B. {@code sites.monastery.maze.statue}), leer = kein Ort. */
    private String place;

    private String place() {
        if (this.place != null) return this.place;
        String id = siteId();
        if (id == null) return this.place = "";
        de.patrick.forgottenruins.site.Site s = site();
        if (s == null) return "";
        return this.place = this.small ? s.basePath() + ".small" : s.placePath(socket()) + ".statue";
    }

    /** 0.99.6: Ort dieser Statue (oder null). */
    private de.patrick.forgottenruins.site.Site site() {
        return this.manager.sites() == null ? null : this.manager.sites().site(siteId());
    }

    /**
     * 0.99.6: Wert dieser Statue: zuerst der Eintrag ihres Ortes ({@code sites.<ort>.statue} bzw. {@code .small}), sonst
     * der allgemeine unter {@code statues.medium} bzw. {@code statues.small} (auch fuer Statuen ohne Ort).
     */
    double val(String key, double def) {
        double general = de.patrick.forgottenruins.BalanceFile.d((this.small ? "statues.small." : "statues.medium.") + key, def);
        String p = place();
        return p.isEmpty() ? general : de.patrick.forgottenruins.BalanceFile.d(p + "." + key, general);
    }

    /** "Wach": jagt, und es ist fuer sie nicht gerade Tag unter freiem Himmel. */
    public boolean isAwake() {
        return target() != null && !isPinnedByDaylight();
    }

    public boolean isRaging() {
        AttributeInstance max = this.body.getAttribute(Attribute.MAX_HEALTH);
        double m = max == null ? MAX_HEALTH : max.getValue();
        return this.body.getHealth() / m < RAGE_THRESHOLD;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /**
     * @param seen  sieht gerade irgendein Spieler (mit offenen Augen) die Statue?
     * @param leap  hat gerade der letzte Beobachter geblinzelt? Dann macht sie einen Satz.
     */
    void tick(boolean seen, boolean leap) {
        this.age++;
        if (this.killCooldown > 0) this.killCooldown--;
        if (this.vanishing) return;
        if (this.hanging) {                                // 0.41: haengt kopfueber, bis sie erwacht
            hangTick();
            syncDisplays();
            return;
        }
        decayEffects();
        Player target = target();
        if (target == null && targetId() == null) {
            pickTestTarget();
            target = target();
        }
        if (target != null && this.manager.spares(this.kind, target)) {
            // Phase 6.7: Wer das Herz des Satans traegt, den greifen Teufelsstatuen nicht an. Sie verharren als Stein.
            freeze();
            if (!this.small) {
                updateEyes(false);
                updatePresence(false);
            }
            this.seenLastTick = seen;
            syncDisplays();
            return;
        }
        if (target != null && repelStep(target, seen)) {   // BL2: Statue des Satans in der Naehe
            this.seenLastTick = seen;
            syncDisplays();
            return;
        }
        if (this.small) {
            smallTick(target, seen, leap);
            this.seenLastTick = seen;
            syncDisplays();
            return;
        }
        if (target == null && this.home != null && targetId() == null) {   // KO5: Labyrinth-Statue schleicht zum Sockel zurueck
            returnHome(seen);
            updateEyes(false);
            updatePresence(false);
            this.seenLastTick = seen;
            syncDisplays();
            return;
        }
        if (target == null) {                          // ruht auf dem Sockel, oder wartet auf ein Ziel
            freeze();
            updateEyes(false);
            updatePresence(false);
            this.seenLastTick = seen;
            syncDisplays();
            return;
        }

        boolean daylight = isPinnedByDaylight();
        double distance = this.body.getLocation().distance(target.getLocation());
        double far = val("far-distance", FAR_DISTANCE);
        this.farTicks = distance >= far ? this.farTicks + 1 : 0;
        boolean raging = isRaging();
        updateEyes(raging && !daylight);
        updatePresence(!daylight);

        if (!daylight) {
            if (tryKill(target)) { syncDisplays(); return; }
            haunt(target);
            StatueAbilities abilities = this.manager.abilities();
            if (abilities != null) {
                abilities.tickAwake(this, target, seen && !leap);
                abilities.presenceParticles(this);
            }
        }

        if (leap && !daylight) {
            leapToward(target);
            changePose();
        } else if (seen) {
            freeze();
        } else {
            if (this.seenLastTick) changePose();           // niemand sieht mehr hin -> andere Pose
            unseenStep(target, distance, daylight, raging);
        }
        this.seenLastTick = seen;
        syncDisplays();
    }

    private void unseenStep(Player target, double distance, boolean daylight, boolean raging) {
        // Ausserhalb des simulierten Bereichs bewegt sich nichts: an den Rand setzen, auf die Seite des Ziels.
        if (!isEntityTicking() && relocateToSimulationEdge(target)) return;
        // Teleport geht immer - auch am Tag und ins Licht hinein.
        // KO5: Labyrinth-Statuen (mit Sockel) tauchen beim Teleport nicht direkt neben dem Ziel auf, sondern ein paar
        // Gaenge weiter, ungesehen hinter einer Ecke: Katz und Maus statt Ueberfall
        int ringMin = this.home != null ? 6 : 3, ringMax = this.home != null ? 12 : TELEPORT_RADIUS;
        if (this.farTicks >= val("far-seconds", TELEPORT_DELAY_TICKS / 20.0) * 20 && tryTeleportNear(target, ringMin, ringMax)) {
            this.farTicks = 0;
            resetStuck();
            return;
        }
        if (daylight) {                                    // wie ein Zombie, nur ohne zu brennen: im Sonnenlicht ist sie Stein
            freeze();
            return;
        }
        if (raging && --this.rageCooldown <= 0) {
            this.rageCooldown = RAGE_TELEPORT_MIN + ThreadLocalRandom.current().nextInt(RAGE_TELEPORT_MAX - RAGE_TELEPORT_MIN + 1);
            if (tryTeleportNear(target, RAGE_RING_MIN, RAGE_RING_MAX)) return;
        }
        if (distance < val("far-distance", FAR_DISTANCE)) {
            if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
                this.body.getPathfinder().moveTo(target, val("walk-speed", WALK_SPEED_MODIFIER));
            }
            if (isStuck(distance, target) && this.age % 10 == 0 && tryTeleportNear(target, ringMin, ringMax)) {
                resetStuck();
                return;
            }
        }
        if (this.age % 5 == 0) openDoors();
        face(target.getLocation());
        traces();
    }

    private void face(Location at) {
        Vector to = at.toVector().subtract(this.body.getLocation().toVector());
        float newYaw = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
        if (Math.abs(wrap(newYaw - this.yaw)) > 2.0f) {
            this.yaw = newYaw;
            applyPose(true);
        }
    }

    private void freeze() {
        this.body.getPathfinder().stopPathfinding();
        Vector v = this.body.getVelocity();
        this.body.setVelocity(new Vector(0, Math.min(v.getY(), 0), 0));
    }

    // =====================================================================
    // 0.41 (NE11): kopfueber haengen, beim Erwachen drehen und landen
    // =====================================================================

    /** Haengt diese Statue kopfueber? */
    public boolean isHanging() {
        return this.hanging;
    }

    /**
     * Kopfueber aufhaengen: die Fuesse an {@code anchor} (Unterseite des Sockels), der Koerper darunter, ohne
     * Schwerkraft. Kleine Statuen merken sich den Platz und haengen sich nach der Jagd wieder dort auf.
     */
    public void hangFrom(Location anchor) {
        Location at = anchor.clone();
        at.setY(anchor.getY() - hangHeight());
        this.body.getPathfinder().stopPathfinding();
        this.body.setGravity(false);
        this.body.setVelocity(new Vector());
        this.body.teleport(at);
        this.hanging = true;
        this.hangHome = true;
        this.dropTicks = -1;
        PersistentDataContainer pdc = this.body.getPersistentDataContainer();
        pdc.set(this.manager.keyHang, PersistentDataType.BOOLEAN, true);
        pdc.set(this.manager.keyHangHome, PersistentDataType.BOOLEAN, true);
        if (this.home != null) {                                          // kleine Statue: Haengeplatz ist ihr Platz
            this.home = at.clone();
            pdc.set(this.manager.keyHome, PersistentDataType.STRING, at.getX() + ";" + at.getY() + ";" + at.getZ() + ";" + at.getYaw());
        }
        this.lastSynced = null;
        syncDisplays();
        applyPose(false);
    }

    /**
     * 0.99: Koerperhoehe fuer das Haengen, aus der Groesse (Attribut) gerechnet. Direkt nach dem Spawnen meldet
     * {@code getHeight()} noch die Hoehe ohne Groesse (die greift erst im naechsten Tick). Kleine Statuen (0,85) hingen
     * deshalb rund einen halben Block unter ihrem Sockel.
     */
    private double hangHeight() {
        org.bukkit.attribute.AttributeInstance a = this.body.getAttribute(org.bukkit.attribute.Attribute.SCALE);
        double scale = a == null ? 1.0 : a.getValue();
        return (this.body.isAdult() ? 1.95 : 0.975) * scale;
    }

    /** 0.41: wieder am Haengeplatz: kopfueber aufhaengen. */
    private void rehang() {
        this.body.setGravity(false);
        this.body.setVelocity(new Vector());
        this.hanging = true;
        this.dropTicks = -1;
        this.body.getPersistentDataContainer().set(this.manager.keyHang, PersistentDataType.BOOLEAN, true);
        this.lastSynced = null;
        syncDisplays();
    }

    /** Waehrend sie haengt: still halten; ist sie erwacht, dreht sie sich und springt ab. */
    private void hangTick() {
        this.body.setVelocity(new Vector());
        if (this.dropTicks < 0) {
            if (targetId() == null) {                                     // ruht
                updateEyes(false);
                return;
            }
            this.dropTicks = 0;                                           // erwacht: aufrichten (Displays drehen sich)
            Location l = this.body.getLocation().add(0, hangHeight(), 0);
            World w = this.body.getWorld();
            w.playSound(l, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 1.2f, 0.5f);
            w.playSound(l, "minecraft:block.deepslate.break", SoundCategory.HOSTILE, 1.0f, 0.6f);
            w.spawnParticle(Particle.BLOCK, l, 24, 0.4, 0.1, 0.4, Material.POLISHED_BLACKSTONE.createBlockData());
            applyPose(true);
            this.dropTicks = 1;
            return;
        }
        if (++this.dropTicks < DROP_TURN_TICKS) {
            if (this.dropTicks % 3 == 0) {
                Location l = this.body.getLocation().add(0, hangHeight(), 0);
                this.body.getWorld().spawnParticle(Particle.FALLING_DUST, l, 4, 0.3, 0.05, 0.3, Material.BLACKSTONE.createBlockData());
            }
            return;
        }
        land();
    }

    /** Abspringen und auf festem Boden landen (nicht in Lava). */
    private void land() {
        Location from = this.body.getLocation();
        Location to = landing(from);
        this.hanging = false;
        this.dropTicks = -1;
        this.body.getPersistentDataContainer().set(this.manager.keyHang, PersistentDataType.BOOLEAN, false);
        this.body.setGravity(true);
        this.body.setFallDistance(0f);
        if (to != null) {
            to.setYaw(from.getYaw());
            this.body.teleport(to);
        }
        this.lastSynced = null;
        syncDisplays();
        applyPose(false);
        World w = this.body.getWorld();
        Location l = this.body.getLocation();
        w.playSound(l, "minecraft:entity.iron_golem.damage", SoundCategory.HOSTILE, 1.4f, 0.5f);
        w.playSound(l, "minecraft:block.polished_deepslate.fall", SoundCategory.HOSTILE, 1.5f, 0.6f);
        w.spawnParticle(Particle.BLOCK, l.clone().add(0, 0.1, 0), 40, 0.7, 0.05, 0.7, Material.BLACKSTONE.createBlockData());
        w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l.clone().add(0, 0.2, 0), 6, 0.5, 0.1, 0.5, 0.01);
    }

    /**
     * Landeplatz: senkrecht unter ihr der erste feste Boden mit Platz darueber. Liegt dort Lava (oder nichts), der
     * naechste solche Boden im Umkreis (bis 16 Bloecke). Null = kein Platz gefunden (dann faellt sie einfach).
     */
    private Location landing(Location from) {
        Location best = null;
        double bestD = Double.MAX_VALUE;
        World w = from.getWorld();
        for (int r = 0; r <= 16; r++) {
            if (best != null && r > Math.sqrt(bestD) + 1) break;
            int steps = r == 0 ? 1 : r * 8;
            for (int i = 0; i < steps; i++) {
                double a = r == 0 ? 0 : i * Math.PI * 2 / steps;
                int x = (int) Math.floor(from.getX() + Math.cos(a) * r), z = (int) Math.floor(from.getZ() + Math.sin(a) * r);
                if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                Integer y = groundBelow(w, x, (int) Math.floor(from.getY()), z);
                if (y == null) continue;
                double d = (x + 0.5 - from.getX()) * (x + 0.5 - from.getX()) + (z + 0.5 - from.getZ()) * (z + 0.5 - from.getZ());
                if (d < bestD) {
                    bestD = d;
                    best = new Location(w, x + 0.5, y + 1, z + 0.5);
                }
            }
        }
        return best;
    }

    /** Erster fester Block unter {@code top} in dieser Spalte mit zwei Bloecken Platz darueber; null bei Lava/Abgrund. */
    private static Integer groundBelow(World w, int x, int top, int z) {
        for (int y = top; y > w.getMinHeight() + 1 && y > top - 96; y--) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m == Material.LAVA || m == Material.MAGMA_BLOCK || m == Material.FIRE || m == Material.SOUL_FIRE
                    || m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE) return null;
            if (b.isPassable()) continue;
            if (!m.isSolid()) return null;
            if (!b.getRelative(0, 1, 0).isPassable() || !b.getRelative(0, 2, 0).isPassable()) return null;
            return y;
        }
        return null;
    }

    // =====================================================================
    // Tageslicht
    // =====================================================================

    /** Tag, kein Gewitter und freier Himmel ueber dem Kopf -> Stillstand. Hoehlen, Keller und Blaetterdach schuetzen nicht. */
    public boolean isPinnedByDaylight() {
        World w = this.body.getWorld();
        if (w.getEnvironment() != World.Environment.NORMAL || w.isThundering()) return false;
        long time = w.getTime();
        if (time >= DUSK_TICK && time < DAWN_TICK) return false;
        return skyAbove(this.body.getEyeLocation());
    }

    private static boolean skyAbove(Location at) {
        return at.getWorld().getHighestBlockYAt(at.getBlockX(), at.getBlockZ(), HeightMap.MOTION_BLOCKING) < at.getBlockY();
    }

    // =====================================================================
    // Spuk: Dunkelheit, Lichter, Geraeusche
    // =====================================================================

    private void haunt(Player target) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = this.body.getWorld();
        if (--this.darknessCooldown <= 0) {
            this.darknessCooldown = DARKNESS_MIN_PAUSE + r.nextInt(DARKNESS_MAX_PAUSE - DARKNESS_MIN_PAUSE + 1);
            if (target.getLocation().distanceSquared(this.body.getLocation()) <= DARKNESS_RADIUS * DARKNESS_RADIUS) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, DARKNESS_PULSE_TICKS, 0, false, false));
            }
        }
        if (--this.whisperCooldown <= 0) {
            this.whisperCooldown = 300 + r.nextInt(500);
            if (target.getLocation().distanceSquared(this.body.getLocation()) < 40 * 40) whisperBehind(target);
        }
        if (this.kind == StatueKind.ENGEL && --this.lureCooldown <= 0) {
            this.lureCooldown = LURE_MIN_PAUSE + r.nextInt(LURE_MAX_PAUSE - LURE_MIN_PAUSE + 1);
            lure(target);
        }
        if (this.kind == StatueKind.TEUFEL && --this.scareCooldown <= 0) {
            this.scareCooldown = SCARE_MIN_PAUSE + r.nextInt(SCARE_MAX_PAUSE - SCARE_MIN_PAUSE + 1);
            scare(target);
        }
        if ((this.age + this.body.getEntityId()) % 20 == 0) lightsOut(w);
    }

    /** Engel: ein harmloses Geraeusch von der Seite, die vom Engel abgewandt ist. Wer sich umdreht, kehrt ihm den Ruecken zu. */
    private void lure(Player target) {
        Vector away = target.getLocation().toVector().subtract(this.body.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = new Vector(1, 0, 0);
        Location at = target.getLocation().add(away.normalize().multiply(3)).add(0, 1, 0);
        String sound = LURE_SOUNDS[ThreadLocalRandom.current().nextInt(LURE_SOUNDS.length)];
        target.playSound(at, sound, SoundCategory.NEUTRAL, 0.8f, 0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
    }

    /** Teufel: Creeper-Zischen (fast jedes zweite Mal) oder ein anderes Monster, dicht hinter dem Spieler. Nie ein echtes. */
    private void scare(Player target) {
        Vector back = target.getLocation().getDirection().setY(0);
        if (back.lengthSquared() < 1.0E-4) back = new Vector(0, 0, 1);
        Location at = target.getLocation().subtract(back.normalize().multiply(1.8)).add(0, 1, 0);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String sound = r.nextDouble() < CREEPER_CHANCE ? "minecraft:entity.creeper.primed" : SCARE_SOUNDS[r.nextInt(SCARE_SOUNDS.length)];
        target.playSound(at, sound, SoundCategory.HOSTILE, 1.0f, 0.9f + r.nextFloat() * 0.2f);
    }

    /** Fluestern direkt hinter dem Spieler. */
    public static void whisperBehind(Player p) {
        Vector back = p.getLocation().getDirection().setY(0);
        if (back.lengthSquared() < 1.0E-4) back = new Vector(0, 0, 1);
        Location at = p.getLocation().subtract(back.normalize().multiply(1.5)).add(0, 1.4, 0);
        p.getWorld().playSound(at, "forgotten_ruins:statue.whisper", SoundCategory.HOSTILE, 0.8f,
                0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
    }

    /** Kerzen und Lagerfeuer erloeschen (8 Bloecke), Fackeln und Laternen fallen herunter (5 Bloecke). */
    private void lightsOut(World w) {
        Block center = this.body.getLocation().getBlock();
        int r = Math.max(CANDLE_RADIUS, TORCH_RADIUS);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -3; dy <= 5; dy++) {
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > CANDLE_RADIUS * CANDLE_RADIUS) continue;
                    Block b = center.getRelative(dx, dy, dz);
                    Material m = b.getType();
                    if (m.isAir()) continue;
                    if ((Tag.CANDLES.isTagged(m) || Tag.CANDLE_CAKES.isTagged(m) || Tag.CAMPFIRES.isTagged(m))
                            && b.getBlockData() instanceof Lightable l && l.isLit()) {
                        l.setLit(false);
                        b.setBlockData(l);
                        Location at = b.getLocation().add(0.5, 0.6, 0.5);
                        w.playSound(at, "minecraft:block.candle.extinguish", SoundCategory.BLOCKS, 1.0f, 0.8f);
                        w.spawnParticle(Particle.SMOKE, at, 4, 0.1, 0.05, 0.1, 0.01);
                    } else if (d2 <= TORCH_RADIUS * TORCH_RADIUS && isLooseLight(m)) {
                        b.breakNaturally();                 // faellt als Gegenstand herunter
                    }
                }
            }
        }
    }

    private static boolean isLooseLight(Material m) {
        String n = m.name();
        if (n.startsWith("REDSTONE") || n.equals("JACK_O_LANTERN") || n.equals("SEA_LANTERN")) return false;
        return n.endsWith("TORCH") || n.endsWith("LANTERN");
    }

    // =====================================================================
    // Bewegung: Spuren, Tueren, Satz, Teleport
    // =====================================================================

    /** Steinstaub am Boden und von der Figur, dazu Stein auf Stein. */
    private void traces() {
        Location at = this.body.getLocation();
        boolean moved = this.lastPos != null && this.lastPos.getWorld() == at.getWorld() && this.lastPos.distanceSquared(at) > 4.0E-4;
        this.lastPos = at;
        if (!moved) return;
        World w = at.getWorld();
        if (this.age % DUST_INTERVAL == 0) {
            Block ground = at.clone().subtract(0, 0.2, 0).getBlock();
            BlockData groundData = ground.getType().isSolid() ? ground.getBlockData() : STONE_DUST;
            w.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.05, 0), 4, 0.25, 0.02, 0.25, 0, groundData);
            w.spawnParticle(Particle.FALLING_DUST, at.clone().add(0, 1.6, 0), 2, 0.3, 0.4, 0.3, 0, STONE_DUST);
        }
        if (--this.moveSoundCooldown <= 0) {
            this.moveSoundCooldown = 14 + ThreadLocalRandom.current().nextInt(10);
            if (this.small) {          // kleine: leiser, hoeheres Kratzen
                w.playSound(at, "forgotten_ruins:statue.move", SoundCategory.HOSTILE, 0.45f, 1.35f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            } else {
                w.playSound(at, "forgotten_ruins:statue.move", SoundCategory.HOSTILE, 0.9f, 0.8f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            }
        }
    }

    /** Holztueren in der Naehe oeffnen. Eisentueren halten sie auf. */
    private void openDoors() {
        Block feet = this.body.getLocation().getBlock();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block b = feet.getRelative(dx, 0, dz);
                if (!Tag.WOODEN_DOORS.isTagged(b.getType()) || !(b.getBlockData() instanceof Door door) || door.isOpen()) continue;
                Block other = door.getHalf() == org.bukkit.block.data.Bisected.Half.BOTTOM ? b.getRelative(0, 1, 0) : b.getRelative(0, -1, 0);
                door.setOpen(true);
                b.setBlockData(door);
                if (other.getBlockData() instanceof Openable o2 && Tag.WOODEN_DOORS.isTagged(other.getType())) {
                    o2.setOpen(true);
                    other.setBlockData(o2);
                }
                b.getWorld().playSound(b.getLocation(), "minecraft:block.wooden_door.open", SoundCategory.BLOCKS, 1.0f, 0.8f);
            }
        }
    }

    /** Satz beim Blinzeln: bis zu 3 Bloecke aufs Ziel zu, nicht durch Waende, nie naeher als 2 Bloecke. */
    private void leapToward(Player target) {
        leapToward(target, BLINK_LEAP, BLINK_LEAP_KEEP_DISTANCE);
    }

    private void leapToward(Player target, double maxLeap, double keepDistance) {
        Location from = this.body.getLocation();
        Vector dir = target.getLocation().toVector().subtract(from.toVector()).setY(0);
        double len = Math.min(maxLeap, dir.length() - keepDistance);
        if (len <= 0.2) return;
        dir.normalize();
        Location best = null;
        Location probe = from.clone();
        for (double s = 0.25; s <= len + 1.0E-6; s += 0.25) {
            Location next = from.clone().add(dir.clone().multiply(s));
            Location stand = standableNear(next, probe.getY());
            if (stand == null) break;
            probe = stand;
            best = stand;
        }
        if (best == null) return;
        moveTo(best, target.getLocation());
        stoneDust(best);
    }

    private void moveTo(Location to, Location lookAt) {
        Vector look = lookAt.toVector().subtract(to.toVector());
        this.yaw = (float) Math.toDegrees(Math.atan2(-look.getX(), look.getZ()));
        to.setYaw(this.yaw);
        to.setPitch(0);
        this.body.getPathfinder().stopPathfinding();
        this.body.teleport(to);
        applyPose(false);
    }

    /** Stelle, an der die Statue stehen kann: gleiche Hoehe, eine Stufe hoch oder eine tiefer. */
    private static Location standableNear(Location at, double y) {
        for (double dy : new double[] {0, 1, -1}) {
            Location l = at.clone();
            l.setY(Math.floor(y) + dy);
            if (canStand(l.getBlock())) return l;
        }
        return null;
    }

    static boolean canStand(Block feet) {
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && !feet.getRelative(0, -1, 0).isPassable();
    }

    private void stoneDust(Location at) {
        at.getWorld().spawnParticle(Particle.FALLING_DUST, at.clone().add(0, 1.2, 0), 10, 0.3, 0.6, 0.3, 0, STONE_DUST);
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.05, 0), 8, 0.3, 0.02, 0.3, 0, STONE_DUST);
    }

    /**
     * Teleport in die Naehe des Ziels (Ring minR..maxR), nur an eine Stelle, die gerade niemand sieht.
     * Geht auch am Tag; im Tageslicht taucht sie lautlos auf.
     */
    private boolean tryTeleportNear(Player target, int minR, int maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = target.getWorld();
        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2.0;
            double radius = minR + r.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(target.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(target.getZ() + Math.sin(angle) * radius);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy = 4; dy >= -6; dy--) {
                Block feet = w.getBlockAt(x, (int) Math.floor(target.getY()) + dy, z);
                if (!canStand(feet)) continue;
                Location pos = feet.getLocation().add(0.5, 0, 0.5);
                BoundingBox box = BoundingBox.of(pos.clone().add(-0.3, 0, -0.3), pos.clone().add(0.3, 1.95, 0.3));
                if (Sight.isObserved(w, box, this.manager.blinks())) break;    // diese Stelle sieht jemand
                moveTo(pos, target.getLocation());
                afterTeleport(pos);
                return true;
            }
        }
        return false;
    }

    private void afterTeleport(Location pos) {
        changePose();
        if (isPinnedByDaylight()) return;                  // im Tageslicht lautlos
        World w = pos.getWorld();
        w.playSound(pos, "forgotten_ruins:statue.teleport", SoundCategory.HOSTILE, 0.8f,
                0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
        if (this.kind == StatueKind.TEUFEL) fireRing(pos);
    }

    /** Teufel: Feuerkreis beim Teleport. Nur ohne Sonne und nur, wenn Mob-Griefing an ist. */
    private void fireRing(Location pos) {
        World w = pos.getWorld();
        Boolean griefing = w.getGameRuleValue(GameRules.MOB_GRIEFING);
        if (griefing != null && !griefing) return;
        int r = (int) Math.ceil(FIRE_RING_OUTER);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < FIRE_RING_INNER || d > FIRE_RING_OUTER) continue;
                for (int dy = 1; dy >= -1; dy--) {
                    Block b = pos.getBlock().getRelative(dx, dy, dz);
                    if (b.getType().isAir() && b.getRelative(0, -1, 0).getType().isSolid()) {
                        b.setType(Material.FIRE);
                        break;
                    }
                }
            }
        }
    }

    /** Liegt die Statue in einem Chunk, in dem Entitaeten sich bewegen? */
    private boolean isEntityTicking() {
        Chunk c = this.body.getLocation().getChunk();
        return c.getLoadLevel() == Chunk.LoadLevel.ENTITY_TICKING;
    }

    /** Am Rand des simulierten Bereichs absetzen, auf der Seite des Ziels. Von dort jagt sie weiter. */
    private boolean relocateToSimulationEdge(Player target) {
        World w = target.getWorld();
        int sim = Math.max(2, w.getSimulationDistance()) * 16 - EDGE_MARGIN;
        Vector dir = this.body.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
        double dist = Math.min(dir.length(), Math.max(8, sim));
        if (dir.lengthSquared() < 1.0E-4) return false;
        dir.normalize();
        for (int attempt = 0; attempt < 12; attempt++) {
            double d = dist - attempt * 4;
            if (d < 8) break;
            Location base = target.getLocation().add(dir.clone().multiply(d));
            int x = base.getBlockX(), z = base.getBlockZ();
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block feet = null;
            for (int dy = 0; dy <= 10 && feet == null; dy++) {           // erst auf Hoehe des Ziels suchen ...
                for (int s : new int[] {dy, -dy}) {
                    Block b = w.getBlockAt(x, target.getLocation().getBlockY() + s, z);
                    if (canStand(b)) { feet = b; break; }
                }
            }
            // ... sonst an der Oberflaeche (0.30: nicht im Nether, dort waere das die Grundgestein-Decke)
            if (feet == null && w.getEnvironment() != World.Environment.NETHER) {
                Block top = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getRelative(0, 1, 0);
                if (canStand(top)) feet = top;
            }
            if (feet == null) continue;
            Location pos = feet.getLocation().add(0.5, 0, 0.5);
            moveTo(pos, target.getLocation());
            return true;
        }
        return false;
    }

    // =====================================================================
    // Festgefahren?
    // =====================================================================

    /**
     * Fenster von 10 s: festgefahren ist sie, wenn sie im ganzen Fenster keinen Weg hatte oder dem
     * (fast stillstehenden) Ziel nicht naeher gekommen ist. Wer davonrennt, loest das nicht aus.
     */
    private boolean isStuck(double distance, Player target) {
        if (this.body.getPathfinder().hasPath()) {
            var path = this.body.getPathfinder().getCurrentPath();
            if (path != null && path.canReachFinalPoint()) this.windowNoWay = false;
        }
        if (this.windowStartDistance < 0 || this.windowTargetPos == null) {
            startStuckWindow(distance, target);
            return false;
        }
        if (++this.stuckTicks < STUCK_DELAY_TICKS) return false;
        boolean noProgress = this.windowStartDistance - distance < STUCK_PROGRESS
                && target.getLocation().distance(this.windowTargetPos) < STUCK_TARGET_MOVED;
        boolean stuck = this.windowNoWay || noProgress;
        if (!stuck) startStuckWindow(distance, target);
        return stuck;
    }

    private void startStuckWindow(double distance, Player target) {
        this.stuckTicks = 0;
        this.windowStartDistance = distance;
        this.windowTargetPos = target.getLocation();
        this.windowNoWay = true;
    }

    private void resetStuck() {
        this.stuckTicks = 0;
        this.windowStartDistance = -1;
        this.windowTargetPos = null;
    }

    // =====================================================================
    // Beruehrung, Verschwinden
    // =====================================================================

    /** Beruehrung = Tod. Gilt auch, wenn man selbst in sie hineinlaeuft. */
    private boolean tryKill(Player target) {
        if (this.killCooldown > 0) return false;
        if (!this.body.getBoundingBox().clone().expand(KILL_REACH).overlaps(target.getBoundingBox())) return false;
        this.killCooldown = 40;
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(this.kind.damageType());
        if (type == null) type = DamageType.GENERIC_KILL;
        DamageSource source = DamageSource.builder(type).withCausingEntity(this.body).withDirectEntity(this.body).build();
        target.getWorld().playSound(target.getLocation(), "forgotten_ruins:statue.kill", SoundCategory.HOSTILE, 1.5f, 1.0f);
        target.damage(1.0E6, source);
        if (target.isDead()) {
            if (siteId() == null) setTarget(null);                 // Testmodus: Jagd vorbei
        } else {
            // Gerettet (Totem, Trophaee in der zweiten Hand, Heilige Glocke): zurueckweichen, kurz harmlos.
            this.killCooldown = RESCUE_HARMLESS_TICKS;
            if (!tryTeleportNear(target, RESCUE_RETREAT_MIN, RESCUE_RETREAT_MAX)) retreatAnywhere(target);
        }
        return true;
    }

    /** Rueckzug, falls jede Stelle im Ring gerade gesehen wird: dann eben sichtbar, aber weg vom Ziel. */
    private void retreatAnywhere(Player target) {
        Vector away = this.body.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = new Vector(1, 0, 0);
        away.normalize();
        for (int d = RESCUE_RETREAT_MAX; d >= 3; d--) {
            Location base = target.getLocation().add(away.clone().multiply(d));
            Location stand = standableNear(base, target.getY());
            if (stand == null) continue;
            stand.setX(stand.getBlockX() + 0.5);
            stand.setZ(stand.getBlockZ() + 0.5);
            moveTo(stand, target.getLocation());
            stoneDust(stand);
            changePose();
            return;
        }
    }

    // =====================================================================
    // Kleine Statuen (Phase 4)
    // =====================================================================

    public boolean isSmall() {
        return this.small;
    }

    /** Figur dieser Statue: kleine haben eigene Modelle (Putto, Kobold). */
    private StatueModels.Variant model() {
        return this.manager.models().variant(this.kind, this.variant, this.small);
    }

    public Location home() {
        return this.home == null ? null : this.home.clone();
    }

    /** Liegt die kleine Statue (fast) auf ihrem Platz? */
    public boolean isHome() {
        if (this.home == null) return true;
        Location l = this.body.getLocation();
        if (l.getWorld() != this.home.getWorld()) return false;
        double dx = l.getX() - this.home.getX(), dz = l.getZ() - this.home.getZ();
        return dx * dx + dz * dz < 0.6 * 0.6 && Math.abs(l.getY() - this.home.getY()) < 0.6;   // wirklich auf dem Sockel
    }

    /**
     * Wie eine leichte mittlere Statue: bewegt sich nur ungesehen, macht beim Blinzeln einen kleinen Satz,
     * kratzt aber nur (3 HP, nur ungesehen, 3 s Abklingzeit) und gibt ab 20 Bloecken auf. Kein Teleport,
     * keine Faehigkeiten, kein Spuk. Danach laeuft sie zu ihrem Platz zurueck.
     */
    private void smallTick(Player target, boolean seen, boolean leap) {
        var balance = this.manager.balance();
        if (target == null) {
            if (targetId() != null) giveUp();                     // Ziel tot, offline, andere Welt
            returnHome(seen);
            return;
        }
        double distance = this.body.getLocation().distance(target.getLocation());
        // 0.99.6: kleine Statuen eines Ortes jagen nur auf ihrem Gelaende, solche ohne Ort bis give-up-distance
        var ground = site();
        if (ground != null ? !ground.inArea(target.getLocation()) : balance != null && distance > balance.smallGiveUpDistance) {
            giveUp();
            returnHome(seen);
            return;
        }
        boolean daylight = isPinnedByDaylight();
        if (!daylight && !seen && !leap) smallTouch(target);          // kein Leuchten, keine Aura, kein Spuk, keine Taeuschgeraeusche
        if (!daylight && --this.voiceCooldown <= 0) {
            this.voiceCooldown = SMALL_VOICE_MIN + ThreadLocalRandom.current().nextInt(SMALL_VOICE_MAX - SMALL_VOICE_MIN + 1);
            smallVoice();
        }
        if (leap && !daylight) {
            leapToward(target, 2.0, 1.0);
            changePose();
        } else if (seen || daylight) {
            freeze();
        } else {
            if (this.seenLastTick) changePose();
            if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
                this.body.getPathfinder().moveTo(target, val("walk-speed", WALK_SPEED_MODIFIER));
            }
            if (this.age % 5 == 0) openDoors();
            face(target.getLocation());
            traces();
        }
    }

    /** KO5: Jagd abbrechen (Ziel hat die Ebene verlassen). Mit Sockel kehrt die Statue dorthin zurueck. */
    public void callOff() {
        giveUp();
    }

    private void giveUp() {
        setTarget(null);
        setTestMode(false);
        this.homeStuckTicks = 0;
    }

    /** Zurueck auf den Platz, nur ungesehen. Klappt das lange nicht, taucht sie dort auf, wenn ihn niemand sieht. */
    private void returnHome(boolean seen) {
        if (this.home == null || isHome()) {
            freeze();
            if (this.home != null && !seen && Math.abs(wrap(this.home.getYaw() - this.yaw)) > 2f) {
                this.yaw = this.home.getYaw();
                applyPose(false);
            }
            return;
        }
        if (seen) {
            freeze();
            return;
        }
        if (this.seenLastTick) changePose();
        Location bl = this.body.getLocation();
        double hdx = bl.getX() - this.home.getX(), hdz = bl.getZ() - this.home.getZ();
        // 0.23.1: auch hohe Sockel (Brunnensaeule): waagrecht nah genug und hoechstens 4 Bloecke darunter
        // 0.41: ein Haengeplatz liegt hoch in der Luft: waagrecht nah genug genuegt (bis 24 Bloecke darunter)
        double maxBelow = this.hangHome ? 24.0 : 4.0;
        if (this.body.getWorld() == this.home.getWorld() && hdx * hdx + hdz * hdz < (this.hangHome ? 3.0 * 3.0 : 1.8 * 1.8)
                && this.home.getY() - bl.getY() <= maxBelow && bl.getY() - this.home.getY() < 1.8) {
            Location to = this.home.clone();                      // die letzte Stufe auf den Sockel: ungesehen hinauf
            this.body.getPathfinder().stopPathfinding();
            this.body.teleport(to);
            this.yaw = to.getYaw();
            if (this.hangHome) rehang();
            applyPose(false);
            this.homeStuckTicks = 0;
            return;
        }
        boolean far = this.body.getWorld() != this.home.getWorld() || this.body.getLocation().distance(this.home) > 48;
        if (far || ++this.homeStuckTicks > 600) {
            BoundingBox box = BoundingBox.of(this.home.clone().add(-0.3, 0, -0.3), this.home.clone().add(0.3, 1.2, 0.3));
            if (this.home.isChunkLoaded() && !Sight.isObserved(this.home.getWorld(), box, this.manager.blinks())) {
                Location to = this.home.clone();
                this.body.getPathfinder().stopPathfinding();
                this.body.teleport(to);
                this.yaw = to.getYaw();
                if (this.hangHome) rehang();
                applyPose(false);
                this.homeStuckTicks = 0;
            }
            return;
        }
        if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
            this.body.getPathfinder().moveTo(this.home, WALK_SPEED_MODIFIER);
        }
        if (this.age % 5 == 0) openDoors();
        face(this.home);
        traces();
    }

    /** Pause zwischen zwei Rufen einer kleinen Statue (Ticks). */
    private static final int SMALL_VOICE_MIN = 100, SMALL_VOICE_MAX = 260;

    /**
     * Eigene Stimme der kleinen Statuen: der Putto blaest eine kleine Posaune (hoher Ziegenhorn-Ton),
     * der Kobold kichert haesslich (Hexen-Gelaechter, hoch gepitcht). Kommt immer von der Statue selbst.
     */
    private void smallVoice() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location at = this.body.getLocation().add(0, 0.8, 0);
        if (this.kind == StatueKind.ENGEL) {
            this.body.getWorld().playSound(at, "minecraft:item.goat_horn.sound." + r.nextInt(4), SoundCategory.HOSTILE,
                    0.45f, 1.55f + r.nextFloat() * 0.3f);
        } else {
            String laugh = r.nextBoolean() ? "minecraft:entity.witch.celebrate" : "minecraft:entity.witch.ambient";
            this.body.getWorld().playSound(at, laugh, SoundCategory.HOSTILE, 0.9f, 1.55f + r.nextFloat() * 0.25f);
        }
    }

    /** Kratzen statt toeten: Schaden, kurze Abklingzeit, Ruestung zaehlt. */
    private void smallTouch(Player target) {
        if (this.killCooldown > 0) return;
        var balance = this.manager.balance();
        double reach = balance == null ? 0.5 : balance.smallTouchReach;
        if (!this.body.getBoundingBox().clone().expand(reach).overlaps(target.getBoundingBox())) return;
        int cooldown = Math.max(1, (int) Math.round(val("touch-cooldown-seconds", 3) * 20));
        // M1: die Abklingzeit gilt fuer alle kleinen Statuen gemeinsam, je Spieler (nie zwei Treffer kurz hintereinander)
        if (!this.manager.claimSmallTouch(target, cooldown)) return;
        this.killCooldown = cooldown;
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(SMALL_TOUCH_DAMAGE);
        if (type == null) type = DamageType.MOB_ATTACK;
        DamageSource source = DamageSource.builder(type).withCausingEntity(this.body).withDirectEntity(this.body).build();
        target.damage(val("touch-damage", 3), source);
        target.getWorld().playSound(target.getLocation(), "minecraft:block.stone.hit", SoundCategory.HOSTILE, 1.2f, 1.4f);
        if (this.kind == StatueKind.TEUFEL) {
            target.getWorld().playSound(this.body.getLocation(), "minecraft:entity.witch.celebrate", SoundCategory.HOSTILE, 0.8f, 1.8f);
        }
        stoneDust(target.getLocation());
    }

    // =====================================================================
    // Zerfall (Wurftrank des Zerfalls): nur dann verwundbar
    // =====================================================================

    /** Wirkt gerade Zerfall? Gemessen in Spielzeit-Ticks (unabhaengig von /time set). */
    public boolean isDecayed() {
        return decayTicksLeft() > 0;
    }

    public int decayTicksLeft() {
        long until = this.body.getPersistentDataContainer().getOrDefault(this.manager.keyDecay, PersistentDataType.LONG, 0L);
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, until - this.body.getWorld().getGameTime()));
    }

    /** Zerfall beginnt (oder wird aufgefrischt). */
    public void applyDecay(int ticks) {
        long until = this.body.getWorld().getGameTime() + ticks;
        long old = this.body.getPersistentDataContainer().getOrDefault(this.manager.keyDecay, PersistentDataType.LONG, 0L);
        this.body.getPersistentDataContainer().set(this.manager.keyDecay, PersistentDataType.LONG, Math.max(old, until));
        Location at = this.body.getLocation().add(0, 1.2, 0);
        World w = at.getWorld();
        w.spawnParticle(Particle.BLOCK, at, 40, 0.35, 0.9, 0.35, 0, DECAY_DUST);
        w.spawnParticle(Particle.LARGE_SMOKE, at, 12, 0.3, 0.8, 0.3, 0.01);
        w.playSound(at, "minecraft:block.tuff.break", SoundCategory.HOSTILE, 1.4f, 0.5f);
        w.playSound(at, "minecraft:block.grindstone.use", SoundCategory.HOSTILE, 0.8f, 0.5f);
        this.decayedLastTick = true;
    }

    /** Waehrend des Zerfalls broeckelt die Statue sichtbar. Endet er, knirscht sie hoerbar. */
    private void decayEffects() {
        boolean decayed = isDecayed();
        if (decayed && this.age % 5 == 0) {
            World w = this.body.getWorld();
            Location at = this.body.getLocation();
            w.spawnParticle(Particle.FALLING_DUST, at.clone().add(0, 1.4, 0), 3, 0.3, 0.7, 0.3, 0, DECAY_DUST);
            if (this.age % 15 == 0) w.spawnParticle(Particle.SMOKE, at.clone().add(0, 1.8, 0), 2, 0.2, 0.3, 0.2, 0.005);
        }
        if (this.decayedLastTick && !decayed) {
            this.body.getWorld().playSound(this.body.getLocation(), "minecraft:block.stone.place", SoundCategory.HOSTILE, 1.2f, 0.5f);
        }
        this.decayedLastTick = decayed;
    }

    /** Treffer, der wirklich Schaden macht: Stein splittert. */
    void onHurt() {
        Location at = this.body.getLocation().add(0, 1.2, 0);
        World w = at.getWorld();
        w.spawnParticle(Particle.BLOCK, at, 18, 0.3, 0.6, 0.3, 0, STONE_DUST);
        w.playSound(at, "minecraft:block.deepslate.break", SoundCategory.HOSTILE, 1.0f,
                0.8f + ThreadLocalRandom.current().nextFloat() * 0.3f);
    }

    // =====================================================================
    // M5: verwundbare Statue haelt nicht still
    // =====================================================================

    /** Schaden seit dem letzten Ausweich-Teleport (nur waehrend des Zerfalls). */
    private double decayDamageTaken;

    /**
     * Treffer unter Zerfall: Hat sie seit dem letzten Sprung so viel Schaden genommen (Standard 2 Herzen), teleportiert
     * sie sich an eine zufaellige Stelle im Umkreis um den Angreifer (Standard 7 Bloecke). Geht auch im Blickfeld.
     */
    void onDecayedHit(Player attacker, double damage) {
        if (this.hanging) return;                      // haengt noch: erst abspringen
        if (startDaylightFlee(attacker)) return;       // M6 hat Vorrang vor M5
        var bal = this.manager.balance();
        if (bal == null || bal.decayTeleportDamage <= 0 || this.small) return;
        this.decayDamageTaken += damage;
        if (this.decayDamageTaken < bal.decayTeleportDamage) return;
        this.decayDamageTaken = 0;
        int r = (int) Math.max(2, Math.round(bal.decayTeleportRadius));
        org.bukkit.Bukkit.getScheduler().runTask(this.manager.plugin(), () -> {
            if (!this.body.isValid() || this.body.isDead() || !attacker.isOnline()) return;
            if (!jumpAround(attacker, Math.min(4, Math.max(2, r - 1)), r)) return;   // 0.99.6: nicht direkt neben ihn (Beruehrung = Tod)
            stoneDust(this.body.getLocation());
        });
    }

    // =====================================================================
    // M6: Engel im Tageslicht verschwindet
    // =====================================================================

    /** Spielzeit, ab der er wieder fliehen darf. */
    private long fleeReadyAt;

    /**
     * Ein Engel wird im Tageslicht angegriffen: Er teleportiert sich weg, an eine Stelle, die der Angreifer nicht sieht.
     * 0.99.6: ohne vorher sichtbar rueckwaerts zu laufen. Liefert true, wenn er flieht.
     */
    private boolean startDaylightFlee(Player attacker) {
        if (this.kind != StatueKind.ENGEL || this.small || !isPinnedByDaylight()) return false;
        if (!de.patrick.forgottenruins.BalanceFile.b("statues.medium.daylight-flee.enabled", true)) return false;
        long now = this.body.getWorld().getGameTime();
        if (now < this.fleeReadyAt) return false;      // gerade erst geflohen: dann gilt wieder M5
        this.fleeReadyAt = now + de.patrick.forgottenruins.BalanceFile.ticks("statues.medium.daylight-flee.cooldown-seconds", 4);
        this.decayDamageTaken = 0;
        int min = de.patrick.forgottenruins.BalanceFile.i("statues.medium.daylight-flee.min-distance", 16);
        int max = Math.max(min + 2, de.patrick.forgottenruins.BalanceFile.i("statues.medium.daylight-flee.max-distance", 28));
        org.bukkit.Bukkit.getScheduler().runTask(this.manager.plugin(), () -> {
            if (!this.body.isValid() || this.body.isDead() || !attacker.isOnline()
                    || attacker.getWorld() != this.body.getWorld()) return;
            Location before = this.body.getLocation();
            if (teleportAwayUnseen(attacker, min, max) || jumpAround(attacker, min, max)) {
                stoneDust(before);
                before.getWorld().playSound(before, "forgotten_ruins:statue.teleport", SoundCategory.HOSTILE, 0.6f, 1.3f);
            }
        });
        return true;
    }

    /** Teleport in den Ring min..max um den Spieler, bevorzugt in seinen Ruecken und nur dorthin, wo niemand hinsieht. */
    private boolean teleportAwayUnseen(Player p, int minR, int maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = p.getWorld();
        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2.0;
            double radius = minR + r.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(p.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(p.getZ() + Math.sin(angle) * radius);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4}) {
                Block feet = w.getBlockAt(x, (int) Math.floor(p.getY()) + dy, z);
                if (!canStand(feet)) continue;
                Location pos = feet.getLocation().add(0.5, 0, 0.5);
                BoundingBox box = BoundingBox.of(pos.clone().add(-0.3, 0, -0.3), pos.clone().add(0.3, 1.95, 0.3));
                if (Sight.isObserved(w, box, this.manager.blinks())) break;
                moveTo(pos, p.getLocation());
                afterTeleport(pos);
                return true;
            }
        }
        return false;
    }

    /** Sprung an eine freie Stelle im Ring minR..maxR um den Spieler (auch wenn sie gesehen wird). */
    private boolean jumpAround(Player p, int minR, int maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World w = p.getWorld();
        if (w != this.body.getWorld()) return false;
        Location from = this.body.getLocation();
        for (int attempt = 0; attempt < 40; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2.0;
            double radius = minR + r.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(p.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(p.getZ() + Math.sin(angle) * radius);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
                Block feet = w.getBlockAt(x, (int) Math.floor(p.getY()) + dy, z);
                if (!canStand(feet)) continue;
                Location pos = feet.getLocation().add(0.5, 0, 0.5);
                stoneDust(from);
                moveTo(pos, p.getLocation());
                afterTeleport(pos);
                return true;
            }
        }
        return false;
    }

    // =====================================================================
    // BL2: Statue des Satans - Statuen fliehen aus ihrer Naehe
    // =====================================================================

    /**
     * Steht die Statue in der Zone einer aufgestellten Statue des Satans, flieht sie hinaus. Steht nur ihr Ziel
     * darin, wartet sie draussen, regungslos: Wer bei der Statue steht, ist vor allen Statuen sicher. Liefert true,
     * wenn dieser Tick damit erledigt ist.
     */
    private boolean repelStep(Player target, boolean seen) {
        Location center = this.manager.repelledAt(this.body.getLocation());
        if (center != null) {
            fleeFrom(center, seen);
            return true;
        }
        if (this.manager.repelledAt(target.getLocation()) == null) return false;
        freeze();
        if (!this.small) {
            updateEyes(false);
            updatePresence(false);
        }
        return true;
    }

    /** Gesehen: Stein wie immer. Ungesehen: an eine Stelle knapp ausserhalb der Zone, die niemand sieht, sonst weglaufen. */
    private void fleeFrom(Location center, boolean seen) {
        if (seen) {
            freeze();
            return;
        }
        Location here = this.body.getLocation();
        Vector away = here.toVector().subtract(center.toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) away = new Vector(1, 0, 0);
        away.normalize();
        double r = this.manager.repelRadius(center);
        if (this.age % 10 == 0 && teleportOutOf(center, away, r)) {
            stoneDust(here);
            here.getWorld().playSound(here, "minecraft:block.stone.slide", SoundCategory.HOSTILE, 0.7f, 0.6f);
            return;
        }
        if (this.age % REPATH_INTERVAL == 0 || !this.body.getPathfinder().hasPath()) {
            this.body.getPathfinder().moveTo(here.clone().add(away.clone().multiply(r)), WALK_SPEED_MODIFIER * 1.3);
        }
        if (this.age % 5 == 0) openDoors();
        face(here.clone().add(away));
        traces();
    }

    /** Teleport in den Ring r+2..r+7 um die Statue des Satans, bevorzugt auf der abgewandten Seite und ungesehen. */
    private boolean teleportOutOf(Location center, Vector away, double r) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        World w = center.getWorld();
        double base = Math.atan2(away.getZ(), away.getX());
        for (int attempt = 0; attempt < 40; attempt++) {
            double spread = attempt < 20 ? Math.PI / 3 : Math.PI;   // erst nach hinten, dann ringsum
            double angle = base + (rnd.nextDouble() * 2 - 1) * spread;
            double radius = r + 2 + rnd.nextDouble() * 5;
            int x = (int) Math.floor(center.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(center.getZ() + Math.sin(angle) * radius);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5}) {
                Block feet = w.getBlockAt(x, (int) Math.floor(this.body.getY()) + dy, z);
                if (!canStand(feet)) continue;
                Location pos = feet.getLocation().add(0.5, 0, 0.5);
                if (this.manager.repelledAt(pos) != null) break;          // Rand einer zweiten Statue: weiter suchen
                BoundingBox box = BoundingBox.of(pos.clone().add(-0.3, 0, -0.3), pos.clone().add(0.3, 1.95, 0.3));
                if (Sight.isObserved(w, box, this.manager.blinks())) break;
                moveTo(pos, pos.clone().add(pos.toVector().subtract(center.toVector()).setY(0)));
                changePose();
                return true;
            }
        }
        return false;
    }

    /** Statue zerfaellt (ihr Ziel ist tot). Der Ort stellt eine neue auf den Sockel. */
    public void vanish() {
        this.vanishing = true;
        Location at = this.body.getLocation();
        World w = at.getWorld();
        w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.2, 0), 40, 0.35, 0.9, 0.35, 0.01);
        w.spawnParticle(Particle.SOUL, at.clone().add(0, 1.2, 0), 12, 0.3, 0.8, 0.3, 0.02);
        w.playSound(at, "forgotten_ruins:statue.vanish", SoundCategory.HOSTILE, 1.2f, 1.0f);
        this.manager.remove(this);
    }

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

    public boolean weathered() {
        return this.weathered;
    }

    public int pose() {
        return this.pose;
    }

    int age() {
        return this.age;
    }

    public int displayCount() {
        return this.displays.size();
    }

    private static float wrap(float deg) {
        deg %= 360f;
        if (deg >= 180f) deg -= 360f;
        if (deg < -180f) deg += 360f;
        return deg;
    }
}
