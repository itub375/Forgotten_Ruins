package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.statue.StatueKind;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Warden;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paket 1C (SH9/SH10, 0.50.2): Zuschauer auf den Raengen des Kolosseums.
 *
 * <p>Teufel sind je ein Item-Display mit einem ganzen Modell pro Haltung (steht, jubelt, buht; tools/gen_crowd.py),
 * Zombies, Witherskelette und Warden echte Mobs ohne KI. Alle sind Deko: nicht angreifbar, kein Ziel, werden nicht
 * gespeichert. Sie erscheinen, sobald ein Spieler in der Naehe des Kolosseums ist, und verschwinden, wenn keiner mehr
 * da ist. Rangfolge (nicht streng): unten grosse Teufel und in der ersten Reihe vereinzelt Warden, dann kleine Teufel,
 * dann Witherskelette, oben Zombies.
 *
 * <p>Reaktionen: Jubel, wenn ein Spieler in der Arena Schaden nimmt; Buhrufe, wenn ein Spieler im Kolosseum einen Teufel
 * besiegt. Werte in balance.yml unter {@code spectators}.
 */
public final class SpectatorManager implements Listener {

    private static SpectatorManager instance;

    /** Raum der gebackenen Modelle (gen_crowd.py): Mitte ueber den Fuessen und Verkleinerung. */
    private static final float MODEL_CENTER_Y = 1.25f, MODEL_SCALE = 2.0f;
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);
    /** So nah (waagrecht, um die Mitte) muss ein Spieler sein, damit die Raenge gefuellt werden. */
    private static final double AUDIENCE_RADIUS = 175;
    private static final int POSE_IDLE = 0, POSE_CHEER = 1, POSE_BOO = 2;

    private enum Type { GROSS, KLEIN, KOBOLD, ZOMBIE, WITHER, WARDEN }

    /** Ein Zuschauer: Platz, Art, Variante, Entitaet und laufende Bewegung. */
    private static final class Spec {
        final ColosseumBuilder.Seat seat;
        final Type type;
        final int variant;
        final float yawJitter, scale;
        Entity entity;
        int pose = -1;
        /** Laufende Bewegung: Art (0 = keine), Start- und Endtick. */
        int act, actStart, actEnd, hops;
        double hopHeight;

        Spec(ColosseumBuilder.Seat seat, Type type, int variant, float yawJitter, float scale) {
            this.seat = seat;
            this.type = type;
            this.variant = variant;
            this.yawJitter = yawJitter;
            this.scale = scale;
        }

        boolean display() {
            return this.type == Type.GROSS || this.type == Type.KLEIN || this.type == Type.KOBOLD;
        }

        float yaw() {
            return this.seat.yaw() + this.yawJitter;
        }
    }

    private static final int ACT_HOP = 1, ACT_ARMS = 2, ACT_CHEER = 3, ACT_BOO = 4;

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final CathedralManager cathedrals;
    private final NamespacedKey key;
    private List<ColosseumBuilder.Seat> seats;
    private final List<Spec> specs = new ArrayList<>();
    private int spawnCursor;
    private boolean active;
    private int tick, lastAudienceTick = -100000, plannedCount = -1;
    private int lastCheer = -100000, lastBoo = -100000;
    private int nextMurmur, nextShout;
    private final java.util.Map<java.util.UUID, java.util.ArrayDeque<double[]>> recentHits = new java.util.HashMap<>();
    /** Laenge eines Gemurmel-Stuecks (alle genau 20 s, weich ein- und ausgeblendet). */
    private static final int MURMUR_TICKS = 20 * 20;

    public SpectatorManager(JavaPlugin plugin, DimensionManager dims, CathedralManager cathedrals, ServantManager servants) {
        this.plugin = plugin;
        this.dims = dims;
        this.cathedrals = cathedrals;
        this.key = new NamespacedKey(plugin, "spectator");
        instance = this;
        servants.onDeath(this::onServantDeath);
    }

    public static SpectatorManager get() {
        return instance;
    }

    // =====================================================================
    // Werte
    // =====================================================================

    private static boolean enabled() {
        return BalanceFile.b("spectators.enabled", true);
    }

    private static int wantedCount() {
        return Math.max(0, BalanceFile.i("spectators.count", 600));
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    public void tick() {
        this.tick++;
        World w = this.dims.world(DimensionKind.HELL);
        if (this.tick % 40 == 0) checkAudience(w);
        if (w == null || !this.active) return;
        // nach und nach erscheinen lassen (und Verlorene nach dem Nachladen der Chunks ersetzen)
        int budget = Math.max(1, BalanceFile.i("spectators.spawn-per-tick", 40));
        int floor = floor();
        while (budget > 0 && this.spawnCursor < this.specs.size()) {
            Spec s = this.specs.get(this.spawnCursor++);
            if (s.entity != null && s.entity.isValid()) continue;
            if (!w.isChunkLoaded(s.seat.x() >> 4, s.seat.z() >> 4)) continue;
            spawn(w, floor, s);
            budget--;
        }
        idleMoves();
        ambience(w);
        for (Spec s : this.specs) {
            if (s.act != 0 && s.entity != null) animate(s);
        }
    }

    /** Spieler in der Naehe? Dann fuellen, sonst nach 10 s leeren. Aenderungen an der Zahl wirken sofort. */
    private void checkAudience(World w) {
        boolean ready = w != null && enabled() && built();
        boolean audience = false;
        if (ready) {
            for (Player p : w.getPlayers()) {
                Location l = p.getLocation();
                if (l.getX() * l.getX() + l.getZ() * l.getZ() <= AUDIENCE_RADIUS * AUDIENCE_RADIUS) { audience = true; break; }
            }
        }
        if (audience) this.lastAudienceTick = this.tick;
        if (this.active && (!ready || this.tick - this.lastAudienceTick > 200)) {
            despawn();
            return;
        }
        if (!audience) return;
        if (!this.active || this.plannedCount != wantedCount()) {
            despawn();
            plan();
            this.active = true;
        }
        this.spawnCursor = 0;                                          // Fehlende (entladene Chunks) neu setzen
    }

    private boolean built() {
        CathedralManager.State st = this.cathedrals.state(DimensionKind.HELL);
        return st != null && st.version > 0 && !this.cathedrals.building(DimensionKind.HELL);
    }

    private int floor() {
        CathedralManager.State st = this.cathedrals.state(DimensionKind.HELL);
        return st == null ? 64 : st.floor - 1;                         // Arenaboden (Block), Bauplan-y 0
    }

    /** Plaetze waehlen (nie zwei direkt nebeneinander) und je Rang die Art auslosen. Immer gleich (fester Zufall). */
    private void plan() {
        if (this.seats == null) this.seats = ColosseumBuilder.spectatorSeats();
        int want = wantedCount();
        this.plannedCount = want;
        this.specs.clear();
        List<ColosseumBuilder.Seat> order = new ArrayList<>(this.seats);
        Random rnd = new Random(0x1C);
        Collections.shuffle(order, rnd);
        Set<Long> taken = new HashSet<>();
        for (ColosseumBuilder.Seat s : order) {
            if (this.specs.size() >= want) break;
            if (taken.contains(cell(s.x() + 1, s.z())) || taken.contains(cell(s.x() - 1, s.z()))
                    || taken.contains(cell(s.x(), s.z() + 1)) || taken.contains(cell(s.x(), s.z() - 1))) continue;
            Type t = pickType(s, rnd);
            if (t == null) continue;
            taken.add(cell(s.x(), s.z()));
            int variant = switch (t) {
                case GROSS -> rnd.nextInt(6);
                case KLEIN -> rnd.nextInt(3);
                case KOBOLD -> rnd.nextInt(2);
                default -> 0;
            };
            float scale = switch (t) {
                case GROSS -> (float) BalanceFile.d("spectators.scale-big", 0.85);
                case KLEIN, KOBOLD -> (float) BalanceFile.d("spectators.scale-small", 1.0);
                default -> 1f;
            };
            this.specs.add(new Spec(s, t, variant, (rnd.nextFloat() - 0.5f) * 30f, scale));
        }
        this.spawnCursor = 0;
    }

    private static long cell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /**
     * Rangfolge: unten grosse Teufel, dann kleine Teufel, oben Witherskelette, jeweils etwas gemischt.
     * Paket A (0.78): keine Zombies mehr; ihre Plaetze teilen sich Witherskelette und kleine Teufel.
     */
    private static Type pickType(ColosseumBuilder.Seat s, Random rnd) {
        double r = rnd.nextDouble();
        if (s.rank() == 1 && s.row() <= 1 && s.headroom() >= 3 && r < BalanceFile.d("spectators.warden-chance", 0.06)) {
            return Type.WARDEN;
        }
        r = rnd.nextDouble();
        Type t = switch (s.rank()) {
            case 1 -> r < 0.62 ? Type.GROSS : r < 0.86 ? Type.KLEIN : Type.WITHER;
            case 2 -> r < 0.64 ? Type.KLEIN : r < 0.80 ? Type.GROSS : Type.WITHER;
            case 3 -> r < 0.62 ? Type.WITHER : r < 0.90 ? Type.KLEIN : Type.GROSS;
            default -> r < 0.58 ? Type.WITHER : Type.KLEIN;
        };
        if (t == Type.KLEIN && rnd.nextDouble() < 0.2) t = Type.KOBOLD;
        return t;
    }

    // =====================================================================
    // Erscheinen und Verschwinden
    // =====================================================================

    private void spawn(World w, int floor, Spec s) {
        Location at = new Location(w, s.seat.x() + 0.5, floor + s.seat.y(), s.seat.z() + 0.5);
        if (s.display()) {
            at.setYaw(0);
            ItemDisplay d = w.spawn(at, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange((float) BalanceFile.d("spectators.view-range", 2.0));
                int b = BalanceFile.i("spectators.brightness", -1);
                if (b >= 0) e.setBrightness(new Display.Brightness(Math.min(15, b), Math.min(15, b)));
                e.getPersistentDataContainer().set(this.key, PersistentDataType.BYTE, (byte) 1);
            });
            s.entity = d;
            s.pose = -1;
            setPose(s, POSE_IDLE);
            d.setTransformationMatrix(matrix(s, 0));
            return;
        }
        at.setYaw(s.yaw());
        Class<? extends Mob> cls = switch (s.type) {
            case ZOMBIE -> Zombie.class;
            case WITHER -> WitherSkeleton.class;
            default -> Warden.class;
        };
        Mob m = w.spawn(at, cls, false, e -> {
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);                             // zaehlt nicht zur Mob-Obergrenze
            e.setAI(false);
            e.setSilent(true);
            e.setInvulnerable(true);
            e.setCollidable(false);
            e.setGravity(false);
            e.setCanPickupItems(false);
            e.getPersistentDataContainer().set(this.key, PersistentDataType.BYTE, (byte) 1);
            if (e instanceof Zombie z) {
                z.setAdult();
                z.setShouldBurnInDay(false);
            }
            if (e instanceof WitherSkeleton ws) {
                ws.setShouldBurnInDay(false);
                if (ThreadLocalRandom.current().nextDouble() < 0.4) ws.getEquipment().setItemInMainHand(new ItemStack(Material.STONE_SWORD));
            }
            if (e.getEquipment() != null) {
                e.getEquipment().setItemInMainHandDropChance(0f);
            }
        });
        m.setRotation(s.yaw(), 0f);
        m.setBodyYaw(s.yaw());
        s.entity = m;
    }

    /**
     * 0.50.3: Geraeuschkulisse, solange die Raenge besetzt sind. Gemurmel laeuft durchgehend (Stuecke von 20 s, eine
     * Sekunde ueberlappend), dazu ab und zu ein einzelner Zwischenruf. Leiser als Jubel und Buhrufe.
     */
    private void ambience(World w) {
        if (!BalanceFile.b("spectators.ambience.enabled", true) || this.silenced) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (this.tick >= this.nextMurmur) {
            sound("forgotten_ruins:crowd.murmur", BalanceFile.d("spectators.ambience.murmur-volume", 1.0));
            this.nextMurmur = this.tick + MURMUR_TICKS - 20;
        }
        if (this.tick >= this.nextShout) {
            if (this.nextShout > 0) sound("forgotten_ruins:crowd.shout", BalanceFile.d("spectators.ambience.shout-volume", 1.0));
            double min = BalanceFile.d("spectators.ambience.shout-min-seconds", 6), max = BalanceFile.d("spectators.ambience.shout-max-seconds", 15);
            this.nextShout = this.tick + (int) Math.round(20 * (min + r.nextDouble() * Math.max(0, max - min)));
        }
    }

    private void despawn() {
        World hell = this.dims.world(DimensionKind.HELL);
        if (hell != null && this.active) {
            for (Player p : hell.getPlayers()) {
                p.stopSound("forgotten_ruins:crowd.murmur", SoundCategory.HOSTILE);
            }
        }
        this.nextMurmur = 0;
        this.nextShout = 0;
        this.silenced = false;
        for (Spec s : this.specs) {
            if (s.entity != null && s.entity.isValid()) s.entity.remove();
            s.entity = null;
            s.act = 0;
        }
        this.active = false;
        // Reste (z. B. nach einem Absturz) in geladenen Chunks der Hoelle
        World w = this.dims.world(DimensionKind.HELL);
        if (w != null) {
            for (Entity e : w.getEntities()) {
                if (e.getPersistentDataContainer().has(this.key)) e.remove();
            }
        }
    }

    public void shutdown() {
        despawn();
    }

    // =====================================================================
    // Bewegung
    // =====================================================================

    /** Grundmatrix eines Teufels (Gier, Hoehe beim Huepfen, Groesse, Modellraum). */
    private static Matrix4f matrix(Spec s, double lift) {
        return new Matrix4f().rotateY((float) Math.toRadians(180.0 - s.yaw())).translate(0f, (float) lift, 0f)
                .scale(s.scale).translate(0f, MODEL_CENTER_Y, 0f).scale(MODEL_SCALE).mul(ITEM_FLIP);
    }

    private static Key model(Spec s, int pose) {
        return switch (s.type) {
            case GROSS -> Key.key("forgotten_ruins", "crowd/gross_v" + s.variant + "_" + pose);
            case KLEIN -> Key.key("forgotten_ruins", "crowd/klein_v" + s.variant + "_" + pose);
            default -> Key.key("forgotten_ruins", "crowd/kobold_v" + s.variant);
        };
    }

    private void setPose(Spec s, int pose) {
        if (s.pose == pose) return;
        s.pose = pose;
        if (s.entity instanceof ItemDisplay d) {
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, model(s, pose));
            d.setItemStack(stack);
        } else if (s.entity instanceof Zombie z) {
            z.setArmsRaised(pose == POSE_CHEER);
        } else if (s.entity instanceof WitherSkeleton ws) {
            ws.setAggressive(pose == POSE_CHEER);                      // ohne Bogen: Arme nach vorn oben wie ein Zombie
        } else if (s.entity instanceof Warden wd) {
            if (pose == POSE_CHEER) wd.setPose(Pose.ROARING, true);
            else wd.setPose(Pose.STANDING, false);
        }
    }

    /** Ein paar zufaellige kleine Bewegungen, damit die Raenge leben (Huepfen, kurz die Arme heben). */
    private void idleMoves() {
        if (this.specs.isEmpty()) return;
        double perTick = BalanceFile.d("spectators.idle-moves-per-second", 6) / 20.0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = (int) perTick + (r.nextDouble() < perTick - (int) perTick ? 1 : 0);
        for (int i = 0; i < n; i++) {
            Spec s = this.specs.get(r.nextInt(this.specs.size()));
            if (s.act != 0 || s.entity == null || !s.entity.isValid()) continue;
            if (r.nextBoolean()) start(s, ACT_HOP, 0, 8, 1, 0.3 + r.nextDouble() * 0.25);
            else start(s, ACT_ARMS, 0, 20 + r.nextInt(20), 0, 0);
        }
    }

    private void start(Spec s, int act, int delay, int length, int hops, double height) {
        s.act = act;
        s.actStart = this.tick + delay;
        s.actEnd = s.actStart + length;
        s.hops = hops;
        s.hopHeight = height;
    }

    private void animate(Spec s) {
        int t = this.tick - s.actStart;
        if (t < 0) return;
        if (!s.entity.isValid()) {
            s.act = 0;
            return;
        }
        if (this.tick >= s.actEnd) {
            lift(s, 0, 3);
            setPose(s, POSE_IDLE);
            s.act = 0;
            return;
        }
        switch (s.act) {
            case ACT_ARMS -> {
                if (t == 0) {
                    setPose(s, POSE_CHEER);
                    if (s.entity instanceof Warden wd) {
                        setPose(s, POSE_IDLE);
                        wd.playEffect(EntityEffect.WARDEN_TENDRIL_SHAKE);
                    }
                }
            }
            case ACT_CHEER -> {
                if (t == 0) setPose(s, POSE_CHEER);
                hop(s, t);
            }
            case ACT_BOO -> {
                if (t == 0) {
                    setPose(s, POSE_BOO);
                    if (s.entity instanceof Warden wd) wd.playEffect(EntityEffect.WARDEN_ATTACK);
                    else if (s.entity instanceof Mob m) m.swingMainHand();
                    lift(s, -0.08, 4);
                }
                if (t % 14 == 7 && s.entity instanceof Mob m && !(m instanceof Warden)) m.swingMainHand();
            }
            default -> hop(s, t);                                       // ACT_HOP
        }
    }

    /** Huepfer: 8 Ticks je Sprung (4 hoch, 4 runter). */
    private void hop(Spec s, int t) {
        if (s.hops <= 0) return;
        int cycle = t % 8, n = t / 8;
        if (n >= s.hops) return;
        if (cycle == 0) lift(s, s.hopHeight, 4);
        else if (cycle == 4) lift(s, 0, 4);
    }

    private void lift(Spec s, double h, int ticks) {
        if (s.entity instanceof ItemDisplay d) {
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformationMatrix(matrix(s, h));
        } else if (s.entity != null) {
            Location l = s.entity.getLocation();
            l.setY(floor() + s.seat.y() + Math.max(0, h));
            l.setYaw(s.yaw());
            l.setPitch(0f);
            s.entity.teleport(l);
        }
    }

    // =====================================================================
    // Reaktionen (SH10)
    // =====================================================================

    /** 0.52.2: Intro vor dem Kampf – die Raenge verstummen (Gemurmel und Zwischenrufe aus). */
    private boolean silenced;

    /** 0.52.2: Raenge verstummen ({@code true}) bzw. wieder Geraeuschkulisse ({@code false}). */
    public void silence(boolean on) {
        if (this.silenced == on) return;
        this.silenced = on;
        World w = this.dims.world(DimensionKind.HELL);
        if (on) {
            if (w != null) {
                for (Player p : w.getPlayers()) {
                    p.stopSound("forgotten_ruins:crowd.murmur", SoundCategory.HOSTILE);
                    p.stopSound("forgotten_ruins:crowd.shout", SoundCategory.HOSTILE);
                    p.stopSound("forgotten_ruins:crowd.cheer", SoundCategory.HOSTILE);
                }
            }
        } else {
            this.nextMurmur = this.tick;
        }
    }

    /** 0.52.2: Jubel ohne Abklingzeit (Intro, Countdown). */
    public static void cheerNow() {
        if (instance != null) instance.cheer();
    }

    /** 0.52.2: siehe {@link #silence(boolean)}. */
    public static void silenceNow(boolean on) {
        if (instance != null) instance.silence(on);
    }

    /** SH14 (0.52): wird bei jedem Jubel (true) und Buhruf (false) gerufen; der Kampf laesst Satan mitmachen. */
    public static java.util.function.Consumer<Boolean> reactionHook;

    /** Jubel: Arme hoch, ein bis drei Huepfer, leicht versetzt; Klang fuer alle im Kolosseum. */
    public boolean cheer() {
        if (!this.active || !BalanceFile.b("spectators.cheer.enabled", true)) return false;
        int len = BalanceFile.ticks("spectators.cheer.seconds", 2.5);
        int hops = Math.max(1, BalanceFile.i("spectators.cheer.hops", 2));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Spec s : this.specs) {                                    // 0.50.3: alle springen fast gleichzeitig, Arme hoch
            if (s.entity == null) continue;
            start(s, ACT_CHEER, r.nextInt(3), Math.max(len, hops * 8) + r.nextInt(6), hops, 0.45 + r.nextDouble() * 0.2);
        }
        sound("forgotten_ruins:crowd.cheer", BalanceFile.d("spectators.cheer.volume", 1.0));
        this.lastCheer = this.tick;
        if (reactionHook != null) reactionHook.accept(true);              // SH14: Satan jubelt mit
        return true;
    }

    /** Buhrufe: vorgebeugt, Faeuste nach unten, die Mobs schlagen in die Luft. */
    public boolean boo() {
        if (!this.active || !BalanceFile.b("spectators.boo.enabled", true)) return false;
        int len = BalanceFile.ticks("spectators.boo.seconds", 3.0);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Spec s : this.specs) {
            if (s.entity == null || r.nextDouble() < 0.1) continue;
            start(s, ACT_BOO, r.nextInt(8), len + r.nextInt(12), 0, 0);
        }
        sound("forgotten_ruins:crowd.boo", BalanceFile.d("spectators.boo.volume", 1.0));
        this.lastBoo = this.tick;
        if (reactionHook != null) reactionHook.accept(false);             // SH14: Satan buht mit
        return true;
    }

    /** Fuer jeden Spieler im und am Kolosseum an seiner Stelle (die Raenge sind rundum). */
    private void sound(String id, double volume) {
        World w = this.dims.world(DimensionKind.HELL);
        if (w == null || volume <= 0) return;
        float pitch = 0.95f + ThreadLocalRandom.current().nextFloat() * 0.1f;
        // 0.52.2: laut im ganzen Kolosseum; in den Gaengen und auf den Wegen davor leiser werdend noch zu hoeren
        double reach = BalanceFile.d("spectators.sound-reach", 45);
        for (Player p : w.getPlayers()) {
            double d = ColosseumBuilder.ringDistance(p.getLocation().getBlockX(), p.getLocation().getBlockZ()) - (ColosseumBuilder.RING + 7);
            if (d > reach) continue;
            double f = d <= 0 ? 1.0 : Math.max(0.25, 1.0 - 0.75 * d / reach);
            p.playSound(p.getLocation(), id, SoundCategory.HOSTILE, (float) (volume * f), pitch);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || event.getFinalDamage() <= 0 || !this.active) return;
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        if (this.dims.kindOf(p.getWorld()) != DimensionKind.HELL || !this.cathedrals.inArena(p.getLocation())) return;
        // 0.50.3: nur bei viel Schaden in kurzer Zeit (Summe im Zeitfenster je Spieler)
        int window = BalanceFile.ticks("spectators.cheer.damage-window-seconds", 3.0);
        java.util.ArrayDeque<double[]> hits = this.recentHits.computeIfAbsent(p.getUniqueId(), k -> new java.util.ArrayDeque<>());
        hits.addLast(new double[]{this.tick, event.getFinalDamage()});
        while (!hits.isEmpty() && hits.peekFirst()[0] < this.tick - window) hits.removeFirst();
        double sum = 0;
        for (double[] h : hits) sum += h[1];
        if (sum < BalanceFile.d("spectators.cheer.damage-threshold", 8.0)) return;
        if (!cheerAllowed()) return;
        hits.clear();
        cheer();
    }

    private boolean cheerAllowed() {
        if (this.tick - this.lastCheer < BalanceFile.ticks("spectators.cheer.cooldown-seconds", 6)) return false;
        return this.tick - this.lastBoo >= 30;                         // Buhrufe nicht sofort ueberjubeln
    }

    private void onServantDeath(Servant s) {
        if (!this.active || s.kind() != StatueKind.TEUFEL) return;
        Location l = s.body().getLocation();
        if (this.dims.kindOf(l.getWorld()) != DimensionKind.HELL || !this.cathedrals.inInterior(l)) return;
        if (s.body().getKiller() == null) {                            // 0.50.3: von einem anderen Teufel (o. a.) getoetet
            if (BalanceFile.b("spectators.cheer.on-devil-death", true) && cheerAllowed()) cheer();
            return;
        }
        if (this.tick - this.lastBoo < BalanceFile.ticks("spectators.boo.cooldown-seconds", 4)) return;
        boo();
    }

    // =====================================================================
    // Schutz: Zuschauer sind reine Deko
    // =====================================================================

    private boolean isSpectator(Entity e) {
        return e != null && e.getPersistentDataContainer().has(this.key);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        if (isSpectator(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCombust(EntityCombustEvent event) {
        if (isSpectator(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTarget(EntityTargetEvent event) {
        if (isSpectator(event.getTarget()) || isSpectator(event.getEntity())) event.setCancelled(true);
    }

    // =====================================================================
    // Befehl /fr crowd
    // =====================================================================

    public String status() {
        int alive = 0, displays = 0, mobs = 0;
        for (Spec s : this.specs) {
            if (s.entity == null || !s.entity.isValid()) continue;
            alive++;
            if (s.display()) displays++; else mobs++;
        }
        int[] byType = new int[Type.values().length];
        for (Spec s : this.specs) byType[s.type.ordinal()]++;
        return "Zuschauer " + (this.active ? "aktiv" : "inaktiv") + ": " + alive + "/" + this.specs.size() + " sichtbar ("
                + displays + " Teufel-Modelle, " + mobs + " Mobs). Geplant: " + byType[0] + " große Teufel, "
                + (byType[1] + byType[2]) + " kleine Teufel, " + byType[4] + " Witherskelette, " + byType[3] + " Zombies, "
                + byType[5] + " Warden. Plätze insgesamt: " + (this.seats == null ? "?" : this.seats.size()) + ".";
    }

    public void respawn() {
        despawn();
        this.plannedCount = -1;
        this.lastAudienceTick = this.tick;
        checkAudience(this.dims.world(DimensionKind.HELL));
    }
}
