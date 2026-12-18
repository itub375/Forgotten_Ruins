package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.dimension.ColosseumBuilder;
import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.key.Key;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * TP8 (0.68): Satans Tod nach dem letzten Treffer, etwa 12,5 s, dort, wo er stirbt.
 * <ol>
 *   <li>0,0 s – taumelt zurueck, greift sich an die Brust, die Keule rutscht ihm aus der Hand und kippt zur Seite.</li>
 *   <li>1,1 s – sinkt auf das linke Knie (Beben beim Aufsetzen).</li>
 *   <li>2,3 s – verglueht: Glutrisse am ganzen Koerper, Lavaspuren ziehen sich vom Knie aus ueber den Boden; er schiesst
 *       Lavaklumpen wie Asmoday (immer schneller).</li>
 *   <li>5,9 s – baeumt sich auf, Arme und Fluegel weit, bruellt; er zittert immer staerker.</li>
 *   <li>10 s – Explosion: die Figur zerbirst in gluehende Stuecke, ein Krater mit Lava am Grund reisst auf, alle Saeulen
 *       der Arena zerbersten und fliegen von ihm weg (bleiben als Geroell liegen), Spieler werden weggeschleudert
 *       (kein Schaden, kein Fallschaden). Die Keule wird aus dem Krater geschleudert.</li>
 *   <li>12,5 s – Sieg: die Keule bleibt als Beutetruhe liegen.</li>
 * </ol>
 */
final class SatanDeath {

    private static final String CFG = "bosses.satan.death.";
    // 0.68.2: Knie (keucht) -> alle viere (keucht) -> baeumt sich auf und bruellt (zuckt) -> Knall.
    // Glutrisse am Koerper breiten sich vom ersten Tick an Teil fuer Teil von der Brust aus.
    static final int T_RELEASE = 16, T_CLUB_FALL = 16, T_KNEEL = 30, T_KNEEL_BLEND = 40, T_KNEE_DOWN = 70,
            T_FOURS = 120, T_FOURS_BLEND = 18, T_GLOW = 138, T_EYES = 184, T_REAR = 204, T_ROAR = 214, T_BLAST = 300,
            T_CLUB_FLIGHT = 26, T_END = 350;
    /** Ab hier waechst je Strahl alle {@code TRACE_STEP} Ticks ein Block. */
    private static final int TRACE_STEP = 4;
    private static final String[] CLUB_PARTS = {"club", "club_head", "club_head2"};
    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(255, 110, 20), 1.8f);
    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(230, 20, 10), 1.5f);
    private static final double CLUMP_GRAVITY = 0.06;

    /** Ergebnis fuer den Kampf: liegende Keule (Modelle relativ zu {@code at}) und Fusspunkt der Klickbox. */
    record Club(Location at, List<Key> models, List<Matrix4f> matrices, Location base, float width) {
    }

    private record Clump(BlockDisplay display, Location pos, Vector vel, int[] life) {
    }

    private final SatanGiant satan;
    private final World world;
    private final ArenaWreck wreck;
    private final Location start;
    private final Location spot;
    private final double crater;
    private int t;
    private boolean done;

    // Keule
    private final List<ItemDisplay> club = new ArrayList<>();
    private final List<Key> clubModels = new ArrayList<>();
    private final List<Matrix4f> clubBase = new ArrayList<>();
    private Location clubAt;
    private Vector3f pivot;
    private Vector3f fallAxis;
    private float fallAngle;
    private Matrix4f clubNow = new Matrix4f();
    private Vector3f clubFrom;
    private Matrix4f clubFinal;
    private Vector3f clubAxis;
    private Quaternionf clubQ0, clubQ1;
    private Vector3f clubDest;

    // Lavaspuren
    private final List<double[]> rays = new ArrayList<>();
    private final List<Block> traces = new ArrayList<>();
    private final Set<Long> traced = new HashSet<>();

    // Lavaklumpen, Splitter der Figur
    private final List<Clump> clumps = new ArrayList<>();
    private List<ItemDisplay> shards = List.of();
    private final Set<UUID> flung = new HashSet<>();

    SatanDeath(SatanGiant satan, ArenaWreck wreck) {
        this.satan = satan;
        this.world = satan.body().getWorld();
        this.wreck = wreck;
        this.crater = Math.max(2.5, BalanceFile.d(CFG + "crater-radius", 4.5));
        this.start = satan.body().getLocation();
        this.spot = findSpot(this.start);
    }

    static boolean enabled() {
        return BalanceFile.b(CFG + "enabled", true);
    }

    boolean done() {
        return this.done;
    }

    Location spot() {
        return this.spot.clone();
    }

    // =====================================================================
    // Ort
    // =====================================================================

    /** Stelle, an der der Krater ganz in die Arena passt und das Lavaloch nicht beruehrt; moeglichst nah. */
    private Location findSpot(Location from) {
        int floor = this.satan.floor();
        double x0 = from.getX(), z0 = from.getZ();
        if (spotOk(x0, z0)) return new Location(this.world, x0, floor, z0);
        for (int r = 1; r <= 30; r++) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                double x = x0 + Math.cos(a) * r, z = z0 + Math.sin(a) * r;
                if (spotOk(x, z)) return new Location(this.world, x, floor, z);
            }
        }
        return new Location(this.world, 0.5, floor, -15.5);
    }

    private boolean spotOk(double x, double z) {
        double reach = this.crater + 1.5;
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            double px = x + Math.cos(a) * reach, pz = z + Math.sin(a) * reach;
            if (ColosseumBuilder.ringDistance((int) Math.floor(px), (int) Math.floor(pz)) > -3) return false;
            if (SatanCracks.nearPit(px, pz) || ArenaWreck.guarded((int) Math.floor(px), (int) Math.floor(pz))) return false;
        }
        return !SatanCracks.nearPit(x, z);
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    void begin(List<Player> players) {
        this.satan.pose("tod_taumeln", 8);
        sound(this.start, "minecraft:entity.ravager.roar", 3.0f, 0.4f);
        sound(this.start, "minecraft:entity.wither.hurt", 2.5f, 0.5f);
        sound(this.start, "minecraft:entity.ender_dragon.growl", 2.0f, 0.5f);
        for (Player p : players) p.playSound(p.getLocation(), "minecraft:entity.wither.hurt", SoundCategory.HOSTILE, 1.0f, 0.4f);
        de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(true);
    }

    void tick(List<Player> players) {
        if (this.done) return;
        this.t++;
        int t = this.t;
        moveBody(t);
        tickFlung();
        tickClumps();
        if (t == T_RELEASE) releaseClub();
        if (t > T_RELEASE && t <= T_RELEASE + T_CLUB_FALL + 6) fallClub(t - T_RELEASE);
        cracks(t);
        if (t < T_BLAST) glowRamp(t);
        if (t >= 1 && t < T_BLAST) smolder(t, players);
        if (t == T_KNEEL) {                                               // sinkt langsam auf das Knie
            this.satan.pose("tod_knie", T_KNEEL_BLEND);
            sound(body(), "minecraft:entity.ravager.hurt", 2.5f, 0.45f);
            sound(body(), "minecraft:entity.wither.hurt", 2.0f, 0.4f);
        }
        if (t == T_KNEE_DOWN) kneeDown(players, this.satan.point(new double[] {0.8, 0, -0.6}), 2.0);
        if (t > T_KNEE_DOWN && t < T_FOURS - 4) breathe(t - T_KNEE_DOWN, "tod_knie2", "tod_knie", 18, 16);
        // kippt nach vorn auf alle viere, die Haende schlagen auf
        if (t == T_FOURS) {
            this.satan.pose("tod_vier", T_FOURS_BLEND);
            sound(body(), "minecraft:entity.ravager.stunned", 2.5f, 0.4f);
        }
        if (t == T_GLOW) {
            kneeDown(players, this.satan.point(new double[] {0, 0, 2.2}), 2.6);
            startTraces();                                                // Lava quillt unter den Haenden hervor
            sound(body(), "minecraft:block.lava.ambient", 3.0f, 0.5f);
        }
        if (t > T_GLOW && t < T_BLAST) growTraces(t - T_GLOW);
        if (t > T_GLOW && t < T_REAR - 4) {
            breathe(t - T_GLOW, "tod_vier2", "tod_vier", 16, 13);
            if ((t - T_GLOW) % 32 == 1) sound(body(), "minecraft:entity.ravager.ambient", 2.0f, 0.4f);
        }
        // die Augen gluehen auf
        if (t == T_EYES) {
            int head = this.satan.figure().partIndex("head");
            this.satan.figure().partFinish(head, StatueModels.Finish.HEAVEN, true);
            sound(body(), "minecraft:block.respawn_anchor.charge", 3.0f, 0.5f);
            sound(body(), "minecraft:entity.elder_guardian.curse", 2.5f, 0.5f);
            sound(body(), "minecraft:block.beacon.activate", 2.0f, 0.4f);
        }
        if (t >= T_EYES && t < T_BLAST) eyes(t);
        // baeumt sich nochmal auf, bruellt und zuckt
        if (t == T_REAR) this.satan.pose("tod_aufbaeumen", 22);
        if (t >= T_ROAR && t < T_ROAR + 50) roar(t - T_ROAR, players);
        if (t >= T_ROAR + 22 && t < T_BLAST - 8) breathe(t - T_ROAR - 22, "tod_aufbaeumen2", "tod_aufbaeumen", 10, 8);
        if (t >= T_ROAR && t < T_BLAST) {
            int every = t < T_ROAR + 40 ? 9 : t < T_BLAST - 30 ? 5 : 3;
            if (t % every == 0) clump(6, 24);
        }
        if (t == T_BLAST - 12) {                                          // kurzes Einatmen vor dem Knall
            sound(body(), "minecraft:entity.warden.sonic_charge", 4.0f, 0.5f);
            sound(body(), "minecraft:block.beacon.deactivate", 3.0f, 0.5f);
        }
        if (t == T_BLAST) blast(players);
        if (t > T_BLAST && t <= T_BLAST + T_CLUB_FLIGHT + 6) flyClub(t - T_BLAST);
        if (t == T_BLAST + 26) {
            for (ItemDisplay d : this.shards) d.remove();
            this.shards = List.of();
        }
        if (t > T_BLAST && t < T_END && t % 5 == 0) afterglow();
        if (t >= T_END) {
            this.wreck.cool(this.traces);
            de.patrick.forgottenruins.dimension.SpectatorManager.silenceNow(false);
            this.done = true;
        }
    }

    private Location body() {
        return this.satan.body().getLocation();
    }

    /** Zur Todesstelle gleiten (falls er in der Luft oder in der Lava war), danach zittern. */
    private void moveBody(int t) {
        if (t <= 12) {
            double s = t / 12.0;
            s = s * s * (3 - 2 * s);
            Location l = this.start.clone().add(this.spot.clone().subtract(this.start).toVector().multiply(s));
            if (t == 12) l = this.spot.clone();
            this.satan.moveBody(l);
        } else {
            this.satan.moveBody(this.spot);
        }
        if (t >= T_BLAST) return;
        double shake = t < T_EYES ? 0 : Math.min(0.16, 0.01 + 0.15 * (t - T_EYES) / (double) (T_BLAST - T_EYES));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location fig = body().add(shake > 0 ? r.nextDouble(-shake, shake) : 0, 0, shake > 0 ? r.nextDouble(-shake, shake) : 0);
        if (t > T_KNEE_DOWN) fig.add(this.satan.fwd().multiply(0.06 * Math.sin(t * 0.2)));   // schwankt (atmet schwer)
        this.satan.figure().place(fig, this.satan.yaw());
        this.satan.figure().tick();
    }

    private void kneeDown(List<Player> players, Location k, double radius) {
        k.setY(this.satan.floor());
        sound(k, "minecraft:item.mace.smash_ground_heavy", 3.0f, 0.5f);
        sound(k, "minecraft:entity.generic.explode", 1.5f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, k.clone().add(0, 0.2, 0), 120, 2.0, 0.2, 2.0, 0, Material.NETHERRACK.createBlockData());
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, k.clone().add(0, 0.3, 0), 20, 2.0, 0.3, 2.0, 0.02);
        for (Player p : players) {
            if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, 0.25, 0)));
            p.playSound(p.getLocation(), "minecraft:entity.warden.dig", SoundCategory.HOSTILE, 1.0f, 0.5f);
        }
        this.wreck.hit(k, radius, new Vector(), 1.0);
    }

    /** Lebendig statt starr: zwischen zwei Haltungen hin und her (keuchen, zucken). */
    private void breathe(int k, String a, String b, int period, int blend) {
        if (k % period != 0) return;
        this.satan.pose((k / period) % 2 == 0 ? a : b, blend);
    }

    /** Teile in der Reihenfolge, in der die Glutrisse sie erfassen (von der Brust nach aussen), und ihre Zeitpunkte. */
    private int[] crackOrder;
    private int[] crackAt;

    private void planCracks() {
        MichaelFigure f = this.satan.figure();
        int n = f.partCount();
        int chest = f.partIndex("body");
        Vector3f c = chest < 0 ? new Vector3f() : f.currentMatrix(chest).getTranslation(new Vector3f());
        List<Integer> parts = new ArrayList<>();
        double[] dist = new double[n];
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            String name = f.partName(i);
            if (name.equals("head") || name.startsWith("club") || name.equals("tnt")) continue;
            dist[i] = f.currentMatrix(i).getTranslation(new Vector3f()).distance(c) + r.nextDouble() * 0.9;
            parts.add(i);
        }
        parts.sort((x, y) -> Double.compare(dist[x], dist[y]));
        this.crackOrder = parts.stream().mapToInt(Integer::intValue).toArray();
        this.crackAt = new int[this.crackOrder.length];
        int span = T_REAR - 10;
        for (int i = 0; i < this.crackAt.length; i++) {
            double s = (double) i / Math.max(1, this.crackAt.length - 1);
            this.crackAt[i] = 2 + (int) Math.round(span * Math.pow(s, 0.85));
        }
    }

    /** Glutrisse am Koerper: jedes Teil bekommt zu seinem Zeitpunkt die gluehende Fassung (mit Funken). */
    private void cracks(int t) {
        if (this.crackOrder == null) planCracks();
        MichaelFigure f = this.satan.figure();
        Location at = f.at();
        for (int i = 0; i < this.crackOrder.length; i++) {
            if (this.crackAt[i] != t) continue;
            int idx = this.crackOrder[i];
            f.partFinish(idx, StatueModels.Finish.HELL, false);      // Paket A: Risse erst ohne Leuchten
            if (at != null) {
                Vector3f p = f.currentMatrix(idx).getTranslation(new Vector3f());
                Location l = at.clone().add(p.x, p.y, p.z);
                this.world.spawnParticle(Particle.LAVA, l, 1, 0.1, 0.1, 0.1, 0);
                this.world.spawnParticle(Particle.DUST, l, 4, 0.2, 0.2, 0.2, 0, EMBER);
            }
            if (ThreadLocalRandom.current().nextFloat() < 0.35f) sound(body(), "minecraft:block.pointed_dripstone.break", 1.5f, 0.5f);
        }
        if (t % 24 == 2 && t < T_REAR) sound(body(), "minecraft:block.basalt.break", 1.6f, 0.45f);
    }

    /** Paket A (0.78): Helligkeit je Teil waehrend des Aufgluehens (-1 = noch nicht gesetzt). */
    private int[] glowLevel;
    private float[] glowOffset;
    private int glowFrom = -1, ambientBlock, ambientSky;

    /** Anteil des Aufgluehens 0..1 (0 = Risse ohne Leuchten, 1 = gluehend hell kurz vor der Explosion). */
    private double glow(int t) {
        if (this.glowFrom < 0 || t <= this.glowFrom) return 0;
        double x = Math.min(1.0, (t - this.glowFrom) / (double) Math.max(1, T_BLAST - this.glowFrom));
        return x * x * (3 - 2 * x);
    }

    /**
     * Paket A (0.78): Sind alle Risse da, beginnt er orange zu gluehen – sanft und immer staerker bis zur Explosion.
     * Die Helligkeit jedes Teils steigt vom Umgebungslicht bis voll; jedes Teil springt zu einem eigenen Zeitpunkt auf
     * die naechste Stufe, damit es gleichmaessig waechst statt in Stufen.
     */
    private void glowRamp(int t) {
        if (this.crackOrder == null) return;
        if (this.glowFrom < 0) {
            int last = 0;
            for (int a : this.crackAt) last = Math.max(last, a);
            this.glowFrom = Math.min(T_BLAST - 40, last + 4);
            Block b = body().getBlock();
            this.ambientBlock = b.getLightFromBlocks();
            this.ambientSky = b.getLightFromSky();
            this.glowLevel = new int[this.crackOrder.length];
            this.glowOffset = new float[this.crackOrder.length];
            java.util.Arrays.fill(this.glowLevel, -1);
            for (int i = 0; i < this.glowOffset.length; i++) this.glowOffset[i] = ThreadLocalRandom.current().nextFloat();
        }
        if (t <= this.glowFrom) return;
        double g = glow(t);
        MichaelFigure f = this.satan.figure();
        for (int i = 0; i < this.crackOrder.length; i++) {
            int bl = (int) Math.min(15, Math.floor(this.ambientBlock + (15 - this.ambientBlock) * g + this.glowOffset[i]));
            if (bl == this.glowLevel[i]) continue;
            this.glowLevel[i] = bl;
            int sky = (int) Math.min(15, Math.round(this.ambientSky + (15 - this.ambientSky) * g));
            f.partBrightness(this.crackOrder[i], bl, sky);
        }
        if (t == this.glowFrom + 1) {
            sound(body(), "minecraft:block.respawn_anchor.charge", 2.0f, 0.4f);
            sound(body(), "minecraft:block.furnace.fire_crackle", 3.0f, 0.5f);
        }
        // orangener Schein um den Koerper, waechst mit
        double s = this.satan.scale();
        Location chest = body().add(0, 4.0 * s, 0);
        int n = (int) Math.round(10 * g);
        if (n > 0) this.world.spawnParticle(Particle.DUST, chest, n, 1.2 * s, 2.3 * s, 1.2 * s, 0, EMBER);
        if (t % 3 == 0 && g > 0.3) this.world.spawnParticle(Particle.FLAME, chest, (int) (4 * g), 1.0 * s, 2.0 * s, 1.0 * s, 0.01);
    }

    // =====================================================================
    // Keule
    // =====================================================================

    private void releaseClub() {
        MichaelFigure f = this.satan.figure();
        this.clubAt = f.at();
        if (this.clubAt == null) return;
        Vector3f head = null, shaft = null;
        for (String name : CLUB_PARTS) {
            int i = f.partIndex(name);
            if (i < 0) continue;
            Matrix4f m = f.currentMatrix(i);
            Key model = f.partModel(i);
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, model);
            ItemDisplay d = this.world.spawn(this.clubAt, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.setItemStack(stack);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange(3.0f);
                e.setTransformation(MichaelFigure.decompose(m));
            });
            this.club.add(d);
            this.clubModels.add(model);
            this.clubBase.add(m);
            f.partVisible(name, false);
            Vector3f tr = m.getTranslation(new Vector3f());
            if (name.equals("club")) shaft = tr;
            else if (head == null) head = tr;
        }
        if (head == null || shaft == null) {
            head = new Vector3f(0, 0.5f, 0);
            shaft = new Vector3f(0, 2, 0);
        }
        this.pivot = new Vector3f(head);
        Vector3f u = new Vector3f(shaft).sub(head).normalize();
        Vector right = this.satan.leftVec().multiply(-1).add(this.satan.fwd().multiply(0.35)).normalize();
        Vector3f target = new Vector3f((float) right.getX(), 0, (float) right.getZ()).normalize();
        this.fallAxis = new Vector3f(u).cross(target);
        if (this.fallAxis.lengthSquared() < 1e-6f) this.fallAxis.set(0, 0, 1);
        this.fallAxis.normalize();
        this.fallAngle = (float) Math.acos(Math.max(-1, Math.min(1, u.dot(target))));
        this.clubAxis = new Vector3f(u);
        sound(this.clubAt, "minecraft:entity.item.break", 1.5f, 0.5f);
        sound(this.clubAt, "minecraft:block.chain.break", 2.0f, 0.6f);
    }

    /** Keule kippt um den Kopf (beschleunigt), schlaegt auf, federt kurz nach. */
    private void fallClub(int k) {
        if (this.club.isEmpty()) return;
        float a;
        if (k <= T_CLUB_FALL) {
            float s = (float) k / T_CLUB_FALL;
            a = this.fallAngle * s * s;
        } else {
            int b = k - T_CLUB_FALL;                                      // 1..6: Rueckprall
            a = this.fallAngle - 0.09f * (float) Math.sin(Math.PI * b / 6.0);
        }
        this.clubNow = new Matrix4f().translate(this.pivot).rotate(a, this.fallAxis).translate(new Vector3f(this.pivot).negate());
        sendClub(this.clubNow, 1);
        if (k == T_CLUB_FALL) {
            Location p = this.clubAt.clone().add(this.pivot.x, 0, this.pivot.z);
            Vector3f c = clubCenter(this.clubNow);
            Location mid = this.clubAt.clone().add(c.x, 0, c.z);
            mid.setY(this.satan.floor());
            sound(mid, "minecraft:item.mace.smash_ground_heavy", 3.0f, 0.6f);
            sound(mid, "minecraft:block.anvil.land", 1.5f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, mid.clone().add(0, 0.2, 0), 80, 1.6, 0.2, 1.6, 0, Material.NETHERRACK.createBlockData());
            this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, mid.clone().add(0, 0.3, 0), 12, 1.4, 0.2, 1.4, 0.02);
            this.wreck.hit(mid, 1.8, new Vector(), 1.0);
            if (p.getWorld() != null) this.world.spawnParticle(Particle.LAVA, mid, 6, 1.0, 0.1, 1.0, 0);
        }
    }

    private Vector3f clubCenter(Matrix4f m) {
        Vector3f sum = new Vector3f();
        for (Matrix4f b : this.clubBase) sum.add(new Matrix4f(m).mul(b).getTranslation(new Vector3f()));
        return sum.div(Math.max(1, this.clubBase.size()));
    }

    private void sendClub(Matrix4f extra, int ticks) {
        for (int i = 0; i < this.club.size(); i++) {
            ItemDisplay d = this.club.get(i);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(MichaelFigure.decompose(new Matrix4f(extra).mul(this.clubBase.get(i))));
        }
    }

    /**
     * 0.68.1: Beim Knall wird die Keule hochgeschleudert und faellt mit dem Kopf voran in die Lava in der Mitte des
     * Kraters – sie steckt dort fast senkrecht (leicht schraeg), der Griff ragt heraus.
     */
    private void planClubFlight() {
        if (this.club.isEmpty() || this.clubAxis == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float a = this.fallAngle;
        this.clubQ0 = new Quaternionf().rotateAxis(a, this.fallAxis);
        double tilt = Math.toRadians(BalanceFile.d(CFG + "club-tilt", 12)), yaw = r.nextDouble() * Math.PI * 2;
        Vector3f target = new Vector3f((float) (Math.sin(tilt) * Math.cos(yaw)), (float) Math.cos(tilt), (float) (Math.sin(tilt) * Math.sin(yaw)));
        // Kopf unten, Griff oben, dazu eine Drehung um die eigene Achse
        this.clubQ1 = new Quaternionf().rotationTo(this.clubAxis, target).premul(new Quaternionf().rotateAxis(
                (float) (r.nextDouble() * Math.PI * 2), target));
        double lavaTop = this.satan.floor() - 4 + 0.85;                  // Oberflaeche der Lava am Kratergrund
        double sink = BalanceFile.d(CFG + "club-sink", 0.5) * this.satan.scale();
        this.clubDest = new Vector3f((float) (this.spot.getX() - this.clubAt.getX()), (float) (lavaTop - sink - this.clubAt.getY()),
                (float) (this.spot.getZ() - this.clubAt.getZ()));
        this.clubFrom = new Vector3f(this.pivot);
    }

    private Matrix4f clubMatrix(Vector3f head, Quaternionf q) {
        return new Matrix4f().translate(head).rotate(q).translate(new Vector3f(this.pivot).negate());
    }

    /** Die Keule fliegt hoch, dreht sich mit dem Kopf nach unten und rammt sich in die Lava; kurzes Nachwippen. */
    private void flyClub(int k) {
        if (this.club.isEmpty() || this.clubDest == null) return;
        if (k <= T_CLUB_FLIGHT) {
            float s = (float) k / T_CLUB_FLIGHT;
            float turn = Math.min(1f, s * 1.6f);
            turn = turn * turn * (3 - 2 * turn);
            Vector3f head = new Vector3f(this.clubFrom).lerp(this.clubDest, s * s);
            head.y = this.clubFrom.y + (this.clubDest.y - this.clubFrom.y) * s + (float) (9.0 * Math.sin(Math.PI * Math.min(1, s * 1.05)) * (1 - s * 0.35));
            Quaternionf q = new Quaternionf(this.clubQ0).slerp(this.clubQ1, turn);
            sendClub(clubMatrix(head, q), 1);
            if (k % 2 == 0) {
                Location at = this.clubAt.clone().add(head.x, head.y, head.z);
                this.world.spawnParticle(Particle.FLAME, at, 4, 0.3, 0.3, 0.3, 0.02);
                this.world.spawnParticle(Particle.LARGE_SMOKE, at, 2, 0.3, 0.3, 0.3, 0.01);
            }
            if (k == T_CLUB_FLIGHT) {
                this.clubFinal = clubMatrix(this.clubDest, this.clubQ1);
                Location at = this.clubAt.clone().add(this.clubDest.x, this.clubDest.y + 0.8, this.clubDest.z);
                sound(at, "minecraft:item.mace.smash_ground_heavy", 3.0f, 0.6f);
                sound(at, "minecraft:block.lava.extinguish", 3.0f, 0.5f);
                sound(at, "minecraft:entity.generic.explode", 2.0f, 0.8f);
                this.world.spawnParticle(Particle.LAVA, at, 60, 1.2, 0.4, 1.2, 0);
                this.world.spawnParticle(Particle.FLAME, at, 80, 1.0, 0.5, 1.0, 0.15);
                this.world.spawnParticle(Particle.LARGE_SMOKE, at, 30, 1.0, 0.6, 1.0, 0.05);
            }
        } else {                                                          // Nachwippen
            int b = k - T_CLUB_FLIGHT;
            float w = 0.06f * (float) Math.sin(Math.PI * b / 3.0) * (1f - b / 7f);
            Quaternionf q = new Quaternionf(this.clubQ1).premul(new Quaternionf().rotateAxis(w, new Vector3f(1, 0, 0)));
            sendClub(clubMatrix(this.clubDest, q), 1);
            if (b == 6) sendClub(this.clubFinal, 1);
        }
    }

    /** Fuer den Sieg: liegende Keule (die Displays verschwinden, der Kampf stellt sie als Ueberrest neu auf). */
    Club takeClub() {
        if (this.club.isEmpty() || this.clubAt == null) return null;
        Matrix4f fin = this.clubFinal != null ? this.clubFinal : this.clubNow;
        List<Matrix4f> mats = new ArrayList<>();
        for (Matrix4f b : this.clubBase) mats.add(new Matrix4f(fin).mul(b));
        Vector3f c = clubCenter(fin);
        Location base = this.clubAt.clone().add(c.x, 0, c.z);
        base.setY(this.clubDest != null ? this.satan.floor() - 3.2 : this.wreck.standY(base.getBlockX(), base.getBlockZ()));
        for (ItemDisplay d : this.club) d.remove();
        this.club.clear();
        return new Club(this.clubAt.clone(), List.copyOf(this.clubModels), mats, base, (float) (2.2 * this.satan.scale()));
    }

    // =====================================================================
    // Lavaspuren, Glut, Lavaklumpen
    // =====================================================================

    private void startTraces() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = BalanceFile.i(CFG + "traces", 7);
        double base = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = base + Math.PI * 2 * i / n + r.nextDouble(-0.25, 0.25);
            int len = 11 + r.nextInt(6);
            this.rays.add(new double[] {a, 0, len, 1.2});                 // Winkel, Seitenversatz, Laenge, Start
        }
    }

    /** Je Tick waechst jede Spur ein Stueck (alle zwei Ticks einen Block), leicht geschlaengelt, mit Seitenaesten. */
    private void growTraces(int k) {
        if (k % TRACE_STEP != 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double step = k / (double) TRACE_STEP;
        for (double[] ray : this.rays) {
            if (step + ray[3] > ray[2]) continue;
            ray[1] = Math.max(-1.3, Math.min(1.3, ray[1] + r.nextDouble(-0.45, 0.45)));
            double d = ray[3] + step;
            double x = this.spot.getX() + Math.cos(ray[0]) * d - Math.sin(ray[0]) * ray[1];
            double z = this.spot.getZ() + Math.sin(ray[0]) * d + Math.cos(ray[0]) * ray[1];
            trace(x, z);
            if (r.nextFloat() < 0.3f) trace(x + r.nextInt(-1, 2), z + r.nextInt(-1, 2));
        }
    }

    private void trace(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        long key = ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
        if (!this.traced.add(key)) return;
        if (!this.wreck.scorch(bx, bz)) return;
        Block b = this.world.getBlockAt(bx, this.satan.floor() - 1, bz);
        this.traces.add(b);
        Location top = b.getLocation().add(0.5, 1.05, 0.5);
        this.world.spawnParticle(Particle.LAVA, top, 2, 0.25, 0.05, 0.25, 0);
        this.world.spawnParticle(Particle.FLAME, top, 3, 0.3, 0.05, 0.3, 0.01);
        if (ThreadLocalRandom.current().nextFloat() < 0.2f) sound(top, "minecraft:block.lava.pop", 1.2f, 0.6f);
        // eine Spur unter einer Saeule bringt sie zum Einsturz
        this.wreck.hit(top, 0.8, new Vector(), 1.0);
    }

    /** Punkt vor dem Kopf (Augen), aus der laufenden Haltung der Figur. */
    private Location eyePoint() {
        MichaelFigure f = this.satan.figure();
        Location at = f.at();
        int head = f.partIndex("head");
        if (at == null || head < 0) return body().add(0, 6.0 * this.satan.scale(), 0);
        Vector3f h = f.currentMatrix(head).getTranslation(new Vector3f());
        return at.add(h.x, h.y, h.z).add(this.satan.fwd().multiply(0.6 * this.satan.scale()));
    }

    /** Augen gluehen rot: dichter roter Schein, anfangs pulsierend, kurze Strahlen nach vorn. */
    private void eyes(int t) {
        Location e = eyePoint();
        int k = t - T_EYES;
        this.world.spawnParticle(Particle.DUST, e, 6 + Math.min(12, k / 4), 0.3, 0.12, 0.3, 0, RED);
        if (k % 4 == 0) this.world.spawnParticle(Particle.FLASH, e, 1, 0, 0, 0, 0, Color.fromRGB(255, 30, 10));
        if (k < 26 && k % 2 == 0) {                                       // Strahlen beim Aufleuchten
            Vector f = this.satan.fwd();
            for (double d = 0.5; d < 4; d += 0.5) {
                this.world.spawnParticle(Particle.DUST, e.clone().add(f.clone().multiply(d)), 1, 0.05, 0.05, 0.05, 0, RED);
            }
        }
    }

    /** Gebruell: lange, tiefe Schreie, Feuer aus dem Maul nach oben, Staubring, die Arena wackelt. */
    private void roar(int k, List<Player> players) {
        Location mouth = eyePoint().add(0, -0.4 * this.satan.scale(), 0);
        if (k == 0 || k == 18) {
            sound(mouth, "minecraft:entity.ender_dragon.growl", 5.0f, 0.4f);
            sound(mouth, "minecraft:entity.ravager.roar", 5.0f, 0.35f);
            sound(mouth, "minecraft:entity.warden.roar", 4.0f, 0.5f);
            sound(mouth, "minecraft:entity.wither.ambient", 3.0f, 0.4f);
            for (Player p : players) p.playSound(p.getLocation(), "minecraft:entity.ender_dragon.growl", SoundCategory.HOSTILE, 1.2f, 0.4f);
        }
        if (k == 8) sound(mouth, "minecraft:entity.wither.spawn", 3.0f, 0.5f);
        Vector up = this.satan.fwd().multiply(0.25).setY(1).normalize();
        this.world.spawnParticle(Particle.FLAME, mouth, 0, up.getX(), up.getY(), up.getZ(), 0.6);
        for (int i = 0; i < 6; i++) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Vector v = up.clone().add(new Vector(r.nextDouble(-0.3, 0.3), 0, r.nextDouble(-0.3, 0.3))).normalize();
            this.world.spawnParticle(Particle.FLAME, mouth, 0, v.getX(), v.getY(), v.getZ(), 0.5 + r.nextDouble() * 0.4);
        }
        if (k % 6 == 0) {                                                 // Staubring am Boden, der sich ausbreitet
            double rad = 2 + k * 0.4;
            for (int i = 0; i < 36; i++) {
                double a = Math.PI * 2 * i / 36;
                Location g = this.spot.clone().add(Math.cos(a) * rad, 0.2, Math.sin(a) * rad);
                this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, g, 1, 0.1, 0.05, 0.1, 0.01);
            }
            for (Player p : players) {
                if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, 0.15, 0)));
            }
        }
    }

    /** Verglueht: Glut, Lava, Rauch am Koerper, immer staerker; dazu Glutpartikel am Boden. */
    private void smolder(int t, List<Player> players) {
        // Paket A (0.78): bis alle Risse da sind nur Rauch und wenig Glut, danach waechst das Gluehen (glow)
        double k = 0.1 * Math.min(1.0, t / (double) T_ROAR) + 0.9 * glow(t);
        double s = this.satan.scale();
        Location b = body();
        Location chest = b.clone().add(0, 4.0 * s, 0);
        int n = (int) (1 + 10 * k);
        if (k > 0.12) this.world.spawnParticle(Particle.FLAME, chest, n, 1.0 * s, 2.0 * s, 1.0 * s, 0.02);
        else if (t % 4 == 0) this.world.spawnParticle(Particle.SMOKE, chest, 3, 1.0 * s, 2.0 * s, 1.0 * s, 0.01);
        if (t % 2 == 0) this.world.spawnParticle(Particle.DUST, chest, n, 1.1 * s, 2.2 * s, 1.1 * s, 0, EMBER);
        if (t % 2 == 0 && k > 0.12) this.world.spawnParticle(Particle.DRIPPING_LAVA, chest, 1 + (int) (6 * k), 1.0 * s, 1.8 * s, 1.0 * s, 0);
        if (t % 3 == 0) this.world.spawnParticle(Particle.LARGE_SMOKE, chest.clone().add(0, 2 * s, 0), 2 + (int) (4 * k), 0.8, 1.0, 0.8, 0.03);
        if (t % 4 == 0) this.world.spawnParticle(Particle.LAVA, chest, 1 + (int) (4 * k), 1.0 * s, 1.5 * s, 1.0 * s, 0);
        for (Block tb : this.traces) {
            if (ThreadLocalRandom.current().nextFloat() < 0.03f) {
                this.world.spawnParticle(Particle.FLAME, tb.getLocation().add(0.5, 1.05, 0.5), 1, 0.2, 0.0, 0.2, 0.01);
            }
        }
        if (t % 20 == 0) {
            sound(b, "minecraft:block.lava.ambient", 3.0f, 0.4f + (float) (0.3 * k));
            sound(b, "minecraft:entity.blaze.burn", 2.5f, 0.4f + (float) (0.4 * k));
        }
        if (t > T_ROAR && t % 10 == 0) {                                     // die Arena bebt immer staerker
            for (Player p : players) {
                if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, 0.12 + 0.1 * k, 0)));
                p.playSound(p.getLocation(), "minecraft:entity.warden.dig", SoundCategory.HOSTILE, 0.8f, 0.5f);
            }
        }
        if (t > T_BLAST - 40) {                                           // der Kern gluehend hell
            this.world.spawnParticle(Particle.DUST, chest, 6, 0.4 * s, 0.6 * s, 0.4 * s, 0, RED);
            this.world.spawnParticle(Particle.FLASH, chest, 1, 0, 0, 0, 0, Color.fromRGB(255, 120, 30));
        }
    }

    /** Ein Lavaklumpen steil nach oben, faellt irgendwo in der Arena {@code min}..{@code max} Bloecke entfernt. */
    private void clump(double min, double max) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double s = this.satan.scale();
        Location from = body().add(r.nextDouble(-0.8, 0.8) * s, (4.5 + r.nextDouble(0, 2)) * s, r.nextDouble(-0.8, 0.8) * s);
        double tx = 0, tz = 0;
        boolean ok = false;
        for (int i = 0; i < 20 && !ok; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
            tx = this.spot.getX() + Math.cos(a) * d;
            tz = this.spot.getZ() + Math.sin(a) * d;
            ok = ColosseumBuilder.inArena(tx, tz);
        }
        if (!ok) return;
        double vy = 0.75 + r.nextDouble() * 0.35;
        double dy = this.satan.floor() - from.getY();
        double flight = (vy + Math.sqrt(Math.max(0, vy * vy - 2 * CLUMP_GRAVITY * dy))) / CLUMP_GRAVITY;
        Vector v = new Vector((tx - from.getX()) / flight, vy, (tz - from.getZ()) / flight);
        Location at = from.clone();
        at.setYaw(0);
        at.setPitch(0);
        float size = (float) (0.5 + r.nextDouble() * 0.35);
        BlockDisplay d = this.world.spawn(at, BlockDisplay.class, e -> {
            e.setPersistent(false);
            e.setBlock(Material.MAGMA_BLOCK.createBlockData());
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(1);
            e.setViewRange(1.5f);
            e.setTransformation(new Transformation(new Vector3f(-size / 2), new Quaternionf(), new Vector3f(size), new Quaternionf()));
        });
        this.clumps.add(new Clump(d, from.clone(), v, new int[] {0}));
        sound(from, "minecraft:entity.blaze.shoot", 2.0f, 0.5f);
        this.world.spawnParticle(Particle.LAVA, from, 6, 0.3, 0.3, 0.3, 0);
    }

    private void tickClumps() {
        for (Iterator<Clump> it = this.clumps.iterator(); it.hasNext(); ) {
            Clump c = it.next();
            if (++c.life()[0] > 160 || !c.display().isValid()) {
                c.display().remove();
                it.remove();
                continue;
            }
            c.vel().setY(c.vel().getY() - CLUMP_GRAVITY);
            Location next = c.pos().clone().add(c.vel());
            Block in = this.world.getBlockAt(next);
            if (c.vel().getY() < 0 && (in.getType().isSolid() || in.isLiquid() || next.getY() < this.satan.floor() - 8)) {
                splash(next, c.vel());
                c.display().remove();
                it.remove();
                continue;
            }
            c.pos().setX(next.getX());
            c.pos().setY(next.getY());
            c.pos().setZ(next.getZ());
            Location to = c.pos().clone();
            to.setYaw(0);
            to.setPitch(0);
            c.display().teleport(to);
            this.world.spawnParticle(Particle.FLAME, c.pos(), 1, 0.05, 0.05, 0.05, 0.005);
            if (c.life()[0] % 3 == 0) this.world.spawnParticle(Particle.LARGE_SMOKE, c.pos(), 1, 0.05, 0.05, 0.05, 0.005);
        }
    }

    /** Einschlag eines Lavaklumpens: Spritzer, Rauch, bricht Saeulen in der Naehe (kein Schaden an Spielern). */
    private void splash(Location at, Vector vel) {
        this.world.spawnParticle(Particle.LAVA, at, 10, 0.4, 0.2, 0.4, 0);
        this.world.spawnParticle(Particle.FLAME, at, 18, 0.5, 0.3, 0.5, 0.05);
        this.world.spawnParticle(Particle.LARGE_SMOKE, at, 6, 0.4, 0.3, 0.4, 0.02);
        this.world.playSound(at, "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 0.7f, 1.4f);
        this.world.playSound(at, "minecraft:block.lava.extinguish", SoundCategory.HOSTILE, 0.8f, 0.8f);
        this.wreck.hit(at, 1.5, vel.clone().setY(0).multiply(0.6), 0.6);
    }

    // =====================================================================
    // Explosion
    // =====================================================================

    private void blast(List<Player> players) {
        double s = this.satan.scale();
        Location c = this.spot.clone().add(0, 3.5 * s, 0);
        planClubFlight();
        // die Figur zerbirst in gluehende Stuecke
        Location at = this.satan.figure().at();
        if (at != null) {
            Vector3f center = new Vector3f((float) (c.getX() - at.getX()), (float) (c.getY() - at.getY()), (float) (c.getZ() - at.getZ()));
            this.shards = this.satan.figure().burst(center, (float) (7 * s), 24, new Random());
        }
        this.world.spawnParticle(Particle.FLASH, c, 3, 0.5, 0.5, 0.5, 0, Color.fromRGB(255, 140, 40));
        this.world.spawnParticle(Particle.EXPLOSION_EMITTER, c, 4, 2, 1.5, 2, 0);
        this.world.spawnParticle(Particle.LAVA, c, 160, 2.5, 2.5, 2.5, 0);
        this.world.spawnParticle(Particle.FLAME, c, 400, 1.5, 1.5, 1.5, 0.6);
        this.world.spawnParticle(Particle.LARGE_SMOKE, c, 120, 2.5, 2.0, 2.5, 0.2);
        this.world.spawnParticle(Particle.DUST, c, 250, 6, 4, 6, 0, EMBER);
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, this.spot.clone().add(0, 0.5, 0), 80, 5, 1, 5, 0.06);
        sound(c, "minecraft:entity.generic.explode", 6.0f, 0.5f);
        sound(c, "minecraft:entity.dragon_fireball.explode", 5.0f, 0.5f);
        sound(c, "minecraft:entity.wither.death", 3.0f, 0.6f);
        sound(c, "minecraft:entity.warden.sonic_boom", 3.0f, 0.5f);
        sound(c, "minecraft:entity.lightning_bolt.thunder", 4.0f, 0.5f);
        // Spieler weg, kein Schaden, kein Fallschaden
        double radius = BalanceFile.d(CFG + "blast-radius", 30);
        double target = this.crater + BalanceFile.d(CFG + "blast-distance", 12);
        for (Player p : this.world.getPlayers()) {
            Vector away = p.getLocation().toVector().subtract(this.spot.toVector()).setY(0);
            double dist = away.length();
            p.playSound(p.getLocation(), "minecraft:entity.generic.explode", SoundCategory.HOSTILE, 1.5f, 0.5f);
            if (dist > radius) continue;
            if (dist < 1e-3) away = this.satan.fwd();
            double hor = Math.max(0.6, Math.min(BalanceFile.d(CFG + "blast-max-speed", 2.6), (target - dist) / 9.0));
            p.setVelocity(away.normalize().multiply(hor).setY(BalanceFile.d(CFG + "blast-lift", 0.85)));
            p.setFallDistance(0f);
            p.setFireTicks(0);
            this.flung.add(p.getUniqueId());
        }
        // Krater mit Lava am Grund, ausgeworfene Brocken
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Block> thrown = this.wreck.crater(this.spot, this.crater);
        java.util.Collections.shuffle(thrown);
        int ej = Math.min(thrown.size(), BalanceFile.i(CFG + "ejecta", 40));
        for (int i = 0; i < ej; i++) {
            Block b = thrown.get(i);
            Vector away = b.getLocation().add(0.5, 0, 0.5).toVector().subtract(this.spot.toVector()).setY(0);
            away = away.lengthSquared() < 1e-3 ? new Vector(r.nextDouble(-1, 1), 0, r.nextDouble(-1, 1)).normalize() : away.normalize();
            Vector v = away.multiply(0.35 + r.nextDouble(0, 0.45)).setY(0.55 + r.nextDouble(0, 0.4));
            Material m = r.nextFloat() < 0.3f ? Material.MAGMA_BLOCK : r.nextFloat() < 0.5f ? Material.NETHERRACK : Material.BLACKSTONE;
            this.wreck.launch(b.getLocation().add(0.5, 1.2, 0.5), v, m.createBlockData(), true);
        }
        // alle Saeulen zerbersten und fliegen von ihm weg
        this.wreck.scatterAll(this.spot, BalanceFile.d(CFG + "scatter-speed", 1.1));
        for (int i = 0; i < BalanceFile.i(CFG + "blast-clumps", 18); i++) clump(8, 32);
        for (Player p : players) {
            if (p.isOnGround()) p.setVelocity(p.getVelocity().add(new Vector(0, 0.3, 0)));
        }
    }

    /** Nach dem Knall: der Krater glueht nach, Rauch steigt auf. */
    private void afterglow() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location c = this.spot.clone().add(r.nextDouble(-this.crater, this.crater), -0.5, r.nextDouble(-this.crater, this.crater));
        this.world.spawnParticle(Particle.LAVA, c, 2, 0.5, 0.1, 0.5, 0);
        this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, this.spot.clone().add(0, 0.2, 0), 4, this.crater * 0.5, 0.2, this.crater * 0.5, 0.03);
        if (this.t % 20 == 0) sound(this.spot, "minecraft:block.lava.ambient", 2.0f, 0.6f);
    }

    private void tickFlung() {
        if (this.flung.isEmpty()) return;
        for (UUID id : this.flung) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.setFallDistance(0f);
                if (this.t < T_BLAST + 40) p.setFireTicks(0);
            }
        }
        if (this.t > T_BLAST + 120) this.flung.clear();
    }

    private void sound(Location at, String key, float volume, float pitch) {
        this.world.playSound(at, key, SoundCategory.HOSTILE, volume, pitch);
    }

    /** Alles Sichtbare entfernen (Abbruch: Niederlage, Neustart). */
    void remove() {
        for (ItemDisplay d : this.club) d.remove();
        this.club.clear();
        for (ItemDisplay d : this.shards) d.remove();
        this.shards = List.of();
        for (Clump c : this.clumps) c.display().remove();
        this.clumps.clear();
    }
}
