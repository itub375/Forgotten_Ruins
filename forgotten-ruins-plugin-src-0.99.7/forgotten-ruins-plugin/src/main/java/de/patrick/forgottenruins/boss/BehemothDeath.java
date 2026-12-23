package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * TP10 (0.71): Behemoth stirbt (etwa 11 s, dort wo er faellt).
 * <ol>
 *   <li>0 s – die Axt rutscht ihm aus der Klaue und bleibt schraeg im Boden stecken (eigenes Display); er taumelt, die
 *       Risse springen auf die letzte Stufe (TP14).</li>
 *   <li>1–4 s – aus den Rissen tritt Feuer, erst langsam, dann immer mehr.</li>
 *   <li>4–8 s – er speit unkontrolliert in wechselnde Richtungen (links, oben, rechts, unten …). Wer im Kegel steht,
 *       nimmt leichten Schaden und brennt kurz.</li>
 *   <li>8–10 s – er baeumt sich auf, das Feuer stroemt aus dem ganzen Koerper, er gluet von innen.</li>
 *   <li>10 s – Explosion: Feuerball, Lavaklumpen, die Teile fliegen weg und verglühen. Spieler werden zurueckgestossen,
 *       aber nicht verletzt. Brandflecken bleiben am Boden liegen und vergehen nach einer Weile.</li>
 *   <li>11 s – nur die Axt steckt noch: sie wird zur Beutetruhe ({@link BossRemnants}).</li>
 * </ol>
 * Keine Bloecke werden veraendert.
 */
public final class BehemothDeath implements MiniBossDeath {

    // Zeiten in Ticks ab dem toedlichen Treffer
    static final int STAGGER_BLEND = 12, AXE_FALL = 10, T_SEEP = 20, T_SPIT = 80, SPIT_EACH = 12, SPIT_BLEND = 5,
            T_REAR = 164, REAR_BLEND = 10, T_GLOW = 186, T_BOOM = 200, BURST = 18, T_END = 222;
    /** Reihenfolge beim Speien (Haltungen). */
    private static final int[] SPITS = {BehemothFigure.POSE_SPIT_LEFT, BehemothFigure.POSE_SPIT_UP, BehemothFigure.POSE_SPIT_RIGHT,
            BehemothFigure.POSE_SPIT_DOWN, BehemothFigure.POSE_SPIT_RIGHT, BehemothFigure.POSE_SPIT_LEFT, BehemothFigure.POSE_SPIT_UP};

    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(255, 110, 30), 1.4f);
    private static final Particle.DustOptions ASH = new Particle.DustOptions(Color.fromRGB(40, 36, 36), 1.6f);
    private static final BlockData STONE = Material.BLACKSTONE.createBlockData();
    private static final BlockData SCORCH = Material.BLACK_CONCRETE.createBlockData();
    private static final BlockData SCORCH_EDGE = Material.COAL_BLOCK.createBlockData();

    private final JavaPlugin plugin;
    private final MichaelFigure figure;
    private final World world;
    private final Location at;
    private final float scale;
    private final boolean test;
    private final boolean itemFlip;
    private final Supplier<List<Player>> fighters;
    private final Random random = new Random();
    private final int axeIdx, jawIdx, headIdx, bodyIdx;

    private int tick;
    private boolean done;
    private ItemDisplay axe;
    private Matrix4f axeMatrix;
    private List<ItemDisplay> shards = List.of();
    private final List<BlockDisplay> scorch = new ArrayList<>();

    public BehemothDeath(JavaPlugin plugin, MichaelFigure figure, double scale, boolean itemFlip, boolean test,
                         Supplier<List<Player>> fighters) {
        this.plugin = plugin;
        this.figure = figure;
        this.at = figure.at();
        this.world = this.at.getWorld();
        this.scale = (float) scale;
        this.itemFlip = itemFlip;
        this.test = test;
        this.fighters = fighters;
        this.axeIdx = figure.partIndex("axe");
        this.jawIdx = figure.partIndex("jaw");
        this.headIdx = figure.partIndex("head");
        this.bodyIdx = figure.partIndex("body");
        figure.finish(StatueModels.Finish.WOUND4);
        figure.eyes(true);
        figure.pose(BehemothFigure.POSE_DEATH_STAGGER, STAGGER_BLEND, itemFlip);
        Location c = point(0, 2.2f, 0);
        sound(c, "minecraft:entity.ravager.death", 2.0f, 0.45f);
        sound(c, "minecraft:entity.ender_dragon.hurt", 1.2f, 0.5f);
        sound(c, "minecraft:block.basalt.break", 1.8f, 0.5f);
        this.world.spawnParticle(Particle.LAVA, c, 20, 0.8, 1.2, 0.8, 0);
        this.world.spawnParticle(Particle.BLOCK, c, 50, 0.8, 1.2, 0.8, 0, STONE);
        dropAxe();
    }

    @Override
    public boolean test() {
        return this.test;
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    @Override
    public boolean tick() {
        if (this.done) return true;
        int t = ++this.tick;
        if (t < T_BOOM && !this.figure.isValid()) return true;            // Chunk entladen: sofort abschliessen
        if (t == AXE_FALL / 2) axeStep(2);
        if (t == AXE_FALL) axeLands();
        if (t >= T_SEEP && t < T_BOOM) seep(t);
        if (t >= T_SPIT && t < T_REAR) spit(t);
        if (t == T_REAR) rear();
        if (t > T_REAR && t < T_BOOM) quake(t);
        if (t == T_GLOW) glow();
        if (t == T_BOOM) explode();
        if (t > T_BOOM && t < T_END) afterglow(t);
        if (t == T_BOOM + BURST + 2) clearShards();
        return t >= T_END;
    }

    // ---- Axt

    /** Die Axt loest sich (eigenes Display) und faellt in zwei Stufen schraeg in den Boden. */
    private void dropAxe() {
        if (this.axeIdx < 0) return;
        Matrix4f from = this.figure.currentMatrix(this.axeIdx);
        this.axeMatrix = this.figure.poseMatrix(BehemothFigure.POSE_AXE_STUCK, this.axeIdx);
        this.axe = spawnPart(this.figure.partModel(this.axeIdx), from);
        this.figure.partVisible(this.axeIdx, false);
        axeStep(1);
        sound(partPoint(this.axeIdx), "minecraft:item.trident.throw", 1.0f, 0.5f);
    }

    private void axeStep(int stage) {
        if (this.axe == null || !this.axe.isValid()) return;
        Transformation to = MichaelFigure.decompose(this.axeMatrix);
        Transformation target = to;
        if (stage == 1) {                                                   // halb gedreht, etwas ueber dem Ziel
            Transformation from = this.axe.getTransformation();
            Vector3f mid = new Vector3f(from.getTranslation()).lerp(to.getTranslation(), 0.6f).add(0, 0.25f * this.scale, 0);
            Quaternionf q = new Quaternionf(from.getLeftRotation()).slerp(to.getLeftRotation(), 0.55f);
            target = new Transformation(mid, q, to.getScale(), new Quaternionf());
        }
        this.axe.setInterpolationDelay(0);
        this.axe.setInterpolationDuration(AXE_FALL / 2);
        this.axe.setTransformation(target);
    }

    private void axeLands() {
        Location g = axeGround();
        sound(g, "minecraft:block.anvil.land", 0.8f, 0.5f);
        sound(g, "minecraft:block.basalt.break", 1.4f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, g, 30, 0.3, 0.05, 0.3, 0, groundData());
        this.world.spawnParticle(Particle.LAVA, g, 3, 0.2, 0.05, 0.2, 0);
    }

    // ---- Feuer aus den Wunden

    /** Feuer quillt aus zufaelligen Stellen des Koerpers, immer mehr. */
    private void seep(int t) {
        float f = Math.min(1f, (t - T_SEEP) / (float) (T_REAR - T_SEEP));
        if (t >= T_REAR) f = 1.6f;
        int n = 1 + Math.round(f * 5);
        if (t % 2 != 0) return;
        for (int i = 0; i < n; i++) {
            int idx = this.random.nextInt(this.figure.partCount());
            if (idx == this.axeIdx) continue;
            Location p = partPoint(idx).add(rnd(0.25), rnd(0.25), rnd(0.25));
            this.world.spawnParticle(Particle.FLAME, p, 0, rnd(0.03), 0.04 + this.random.nextDouble() * 0.05, rnd(0.03), 1.0);
            if (this.random.nextInt(3) == 0) this.world.spawnParticle(Particle.DUST, p, 1, 0.05, 0.05, 0.05, 0, EMBER);
            if (this.random.nextInt(4) == 0) this.world.spawnParticle(Particle.SMOKE, p, 1, 0.05, 0.05, 0.05, 0.01);
        }
        if (f > 0.4f && t % 6 == 0) this.world.spawnParticle(Particle.DRIPPING_LAVA, point(0, 1.8f, 0), 2 + Math.round(f * 3), 0.6, 0.9, 0.6, 0);
        if (t % 20 == 0) {
            Location c = point(0, 1.8f, 0);
            sound(c, "minecraft:block.fire.ambient", 1.4f + f, 0.6f);
            sound(c, "minecraft:block.lava.ambient", 1.0f + f, 0.7f);
            if (t % 40 == 0) sound(c, "minecraft:entity.ravager.hurt", 1.2f, 0.45f + 0.1f * f);
        }
        if (t == T_SEEP) sound(point(0, 1.8f, 0), "minecraft:item.firecharge.use", 1.2f, 0.5f);
    }

    // ---- Unkontrolliertes Speien

    private void spit(int t) {
        int k = (t - T_SPIT) / SPIT_EACH, in = (t - T_SPIT) % SPIT_EACH;
        if (k >= SPITS.length) return;
        if (in == 0) {
            this.figure.pose(SPITS[k], SPIT_BLEND, this.itemFlip);
            Location m = mouth();
            sound(m, "minecraft:entity.ender_dragon.growl", 0.9f, 0.6f + this.random.nextFloat() * 0.3f);
        }
        if (in < SPIT_BLEND - 1) return;                                   // erst wenn der Kopf herum ist
        Location m = mouth();
        Vector dir = spitDirection();
        double half = Math.toRadians(BalanceFile.d("behemoth.death.spit-angle", 45) / 2);
        double range = BalanceFile.d("behemoth.death.spit-range", 6.0) * this.scale;
        for (int i = 0; i < 12; i++) {
            Vector v = jitter(dir, half * 0.9);
            this.world.spawnParticle(Particle.FLAME, m, 0, v.getX(), v.getY(), v.getZ(), 0.4 + this.random.nextDouble() * 0.2);
        }
        for (int i = 0; i < 2; i++) {
            Vector v = jitter(dir, half * 0.7);
            this.world.spawnParticle(Particle.LARGE_SMOKE, m, 0, v.getX(), v.getY() + 0.1, v.getZ(), 0.16);
        }
        if (in == SPIT_BLEND - 1) {
            sound(m, "minecraft:entity.blaze.shoot", 1.6f, 0.5f);
            sound(m, "minecraft:item.firecharge.use", 1.2f, 0.6f);
        }
        if (in % 4 != 0) return;
        double dmg = BalanceFile.d("behemoth.death.spit-damage", 2.0);
        int fire = (int) BalanceFile.ticks("behemoth.death.spit-fire-seconds", 2);
        for (Player p : this.fighters.get()) {
            Location c = p.getLocation().add(0, 0.9, 0);
            Vector to = c.toVector().subtract(m.toVector());
            double dist = to.length();
            if (dist > range + 0.5) continue;
            if (dist > 0.8 && to.angle(dir) > half + 0.12) continue;
            if (dmg > 0) p.damage(dmg);
            p.setFireTicks(Math.max(p.getFireTicks(), fire));
        }
    }

    /** Maul: am Unterkiefer, sonst am Kopf. */
    private Location mouth() {
        return partPoint(this.jawIdx >= 0 ? this.jawIdx : Math.max(0, this.headIdx));
    }

    /** Richtung von der Rumpfmitte zum Maul (folgt jeder Haltung, auch nach oben und unten). */
    private Vector spitDirection() {
        Location m = mouth();
        Location b = this.bodyIdx >= 0 ? partPoint(this.bodyIdx) : point(0, 1.8f, 0);
        Vector d = m.toVector().subtract(b.toVector());
        return d.lengthSquared() < 1e-4 ? new Vector(0, 0, 1) : d.normalize();
    }

    // ---- Aufbaeumen und Explosion

    private void rear() {
        this.figure.pose(BehemothFigure.POSE_DEATH_REAR, REAR_BLEND, this.itemFlip);
        Location c = point(0, 2.4f, 0);
        sound(c, "minecraft:entity.ender_dragon.growl", 2.0f, 0.45f);
        sound(c, "minecraft:entity.ravager.roar", 2.0f, 0.5f);
        sound(c, "minecraft:entity.generic.extinguish_fire", 1.5f, 0.5f);
    }

    /** Kurz vor der Explosion: Feuer aus dem ganzen Koerper, Boden bebt, Grollen. */
    private void quake(int t) {
        Location c = point(0, 1.8f, 0);
        if (t % 2 == 0) {
            this.world.spawnParticle(Particle.FLAME, c, 10, 0.8, 1.3, 0.8, 0.06);
            this.world.spawnParticle(Particle.LAVA, c, 1, 0.7, 1.0, 0.7, 0);
        }
        if (t % 5 == 0) {
            this.world.spawnParticle(Particle.BLOCK, point(0, 0.1f, 0), 14, 1.6, 0.05, 1.6, 0, groundData());
            sound(c, "minecraft:block.basalt.break", 1.4f, 0.4f + this.random.nextFloat() * 0.2f);
        }
        if (t % 10 == 0) sound(c, "minecraft:entity.warden.heartbeat", 2.0f, 0.5f + (t - T_REAR) / 80f);
    }

    /** Von innen gluehend. */
    private void glow() {
        this.figure.fullbright(true);
        Location c = point(0, 2.0f, 0);
        sound(c, "minecraft:block.respawn_anchor.charge", 2.0f, 0.5f);
        sound(c, "minecraft:entity.creeper.primed", 1.6f, 0.5f);
        this.world.spawnParticle(Particle.END_ROD, c, 30, 0.7, 1.2, 0.7, 0.05);
    }

    private void explode() {
        Location c = point(0, 2.0f, 0);
        sound(c, "minecraft:entity.generic.explode", 3.0f, 0.55f);
        sound(c, "minecraft:entity.dragon_fireball.explode", 2.5f, 0.6f);
        sound(c, "minecraft:entity.ravager.death", 2.0f, 0.4f);
        this.world.spawnParticle(Particle.EXPLOSION_EMITTER, c, 2, 0.6, 0.6, 0.6, 0);
        this.world.spawnParticle(Particle.FLAME, c, 220, 0.4, 0.6, 0.4, 0.45);
        this.world.spawnParticle(Particle.LAVA, c, 70, 1.4, 1.6, 1.4, 0);
        this.world.spawnParticle(Particle.LARGE_SMOKE, c, 80, 1.2, 1.6, 1.2, 0.12);
        this.world.spawnParticle(Particle.DUST, c, 60, 1.4, 1.6, 1.4, 0, EMBER);
        this.world.spawnParticle(Particle.BLOCK, c, 120, 1.2, 1.6, 1.2, 0, STONE);
        // Teile fliegen weg und schrumpfen (die Axt ist schon ein eigenes Display)
        Vector3f center = MichaelFigure.decompose(this.figure.placed(new Matrix4f().translation(0, 1.8f, 0))).getTranslation();
        this.shards = this.figure.burst(center, 3.5f * this.scale, BURST, this.random);
        this.figure.remove();
        knockback(c);
        scorchMarks();
    }

    /** Rueckstoss ohne Schaden (auch kein Fallschaden: kaum Hoehe, Fallstrecke zurueckgesetzt). */
    private void knockback(Location c) {
        double radius = BalanceFile.d("behemoth.death.knockback-radius", 7.0);
        double power = BalanceFile.d("behemoth.death.knockback", 1.1);
        for (Player p : this.fighters.get()) {
            Vector d = p.getLocation().toVector().subtract(c.toVector());
            d.setY(0);
            double dist = d.length();
            if (dist > radius) continue;
            if (dist < 0.1) d = new Vector(rnd(1), 0, rnd(1));
            Vector v = d.normalize().multiply(power * (1.0 - 0.5 * dist / radius)).setY(0.35);
            p.setVelocity(v);
            p.setFallDistance(0);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> p.setFallDistance(0), 10);
        }
    }

    /** Brandflecken: flache schwarze Scheiben am Boden (keine Bloecke), vergehen nach einer Weile. */
    private void scorchMarks() {
        int n = 9 + this.random.nextInt(4);
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2, r = i == 0 ? 0 : 0.8 + this.random.nextDouble() * 3.2 * this.scale;
            Location base = this.at.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Block ground = base.getBlock();
            if (!ground.getRelative(0, -1, 0).getType().isSolid()) {
                if (ground.getType().isSolid()) base.add(0, 1, 0);
                else continue;
            }
            base.setY(Math.floor(base.getY()));
            base.setYaw(0);
            base.setPitch(0);
            float w = (i == 0 ? 2.6f : 0.6f + this.random.nextFloat() * 1.1f) * this.scale;
            float d = w * (0.6f + this.random.nextFloat() * 0.5f);
            float rot = (float) (this.random.nextDouble() * Math.PI);
            BlockData data = this.random.nextInt(3) == 0 ? SCORCH_EDGE : SCORCH;
            BlockDisplay disp = this.world.spawn(base, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock(data);
                e.setViewRange(1.5f);
                e.setTransformation(flat(rot, w, d, 0.012f + this.random.nextFloat() * 0.006f));
            });
            this.scorch.add(disp);
        }
        long stay = BalanceFile.ticks("behemoth.death.scorch-seconds", 30);
        List<BlockDisplay> marks = new ArrayList<>(this.scorch);
        // rauchen eine Weile
        for (int k = 1; k <= 8; k++) {
            int kk = k;
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                for (BlockDisplay b : marks) {
                    if (!b.isValid() || this.random.nextInt(2) == 0) continue;
                    b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation().add(rnd(0.4) + 0.2, 0.1, rnd(0.4) + 0.2), 1 + (8 - kk) / 3,
                            0.15, 0.02, 0.15, 0.01);
                    if (kk < 4) b.getWorld().spawnParticle(Particle.SMALL_FLAME, b.getLocation().add(0.3, 0.05, 0.3), 1, 0.2, 0, 0.2, 0.005);
                }
            }, 10L * k);
        }
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for (BlockDisplay b : marks) {
                if (!b.isValid()) continue;
                Transformation tr = b.getTransformation();
                b.setInterpolationDelay(0);
                b.setInterpolationDuration(40);
                b.setTransformation(new Transformation(tr.getTranslation(), tr.getLeftRotation(), new Vector3f(tr.getScale().x, 0.001f, tr.getScale().z),
                        tr.getRightRotation()));
            }
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> { for (BlockDisplay b : marks) if (b.isValid()) b.remove(); }, 42);
        }, Math.max(40L, stay));
    }

    private static Transformation flat(float rot, float w, float d, float h) {
        Quaternionf q = new Quaternionf().rotateY(rot);
        Vector3f t = q.transform(new Vector3f(-w / 2, 0.003f, -d / 2), new Vector3f());
        return new Transformation(t, q, new Vector3f(w, h, d), new Quaternionf());
    }

    private void afterglow(int t) {
        if (t % 3 != 0) return;
        Location c = point(0, 1.0f, 0);
        this.world.spawnParticle(Particle.LARGE_SMOKE, c, 4, 1.2, 0.8, 1.2, 0.02);
        this.world.spawnParticle(Particle.DUST, c, 4, 1.5, 0.6, 1.5, 0, ASH);
        this.world.spawnParticle(Particle.WHITE_ASH, c, 6, 1.6, 1.0, 1.6, 0.02);
    }

    private void clearShards() {
        for (ItemDisplay d : this.shards) if (d.isValid()) d.remove();
        this.shards = List.of();
    }

    // =====================================================================
    // Uebergabe an den Ort
    // =====================================================================

    @Override
    public void handOver(boolean shuttingDown) {
        if (this.done) return;
        this.done = true;
        if (this.axeMatrix == null && this.axeIdx >= 0 && this.figure.isValid())
            this.axeMatrix = this.figure.poseMatrix(BehemothFigure.POSE_AXE_STUCK, this.axeIdx);
        if (this.axe != null) this.axe.remove();
        this.axe = null;
        clearShards();
        this.figure.remove();
        if (shuttingDown) {
            for (BlockDisplay b : this.scorch) if (b.isValid()) b.remove();
            return;
        }
        Location g = axeGround();
        sound(g, "minecraft:block.respawn_anchor.deplete", 1.6f, 0.6f);
        sound(g, "minecraft:block.lava.extinguish", 1.2f, 0.7f);
        this.world.spawnParticle(Particle.FLAME, g.clone().add(0, 0.8, 0), 30, 0.25, 0.6, 0.25, 0.02);
        this.world.spawnParticle(Particle.DUST, g.clone().add(0, 0.8, 0), 20, 0.3, 0.6, 0.3, 0, EMBER);
    }

    @Override
    public Location modelAt() {
        return this.at.clone();
    }

    @Override
    public Location remnantBase() {
        Vector3f c = this.axeMatrix != null ? MichaelFigure.decompose(this.axeMatrix).getTranslation() : new Vector3f();
        return this.at.clone().add(c.x, 0, c.z);
    }

    @Override
    public Key remnantModel() {
        return this.figure.partModel(this.axeIdx);
    }

    @Override
    public Matrix4f remnantMatrix() {
        return new Matrix4f(this.axeMatrix);
    }

    @Override
    public float remnantWidth() {
        return 1.2f * this.scale;
    }

    @Override
    public float remnantHeight() {
        return 1.6f * this.scale;
    }

    // =====================================================================
    // Hilfen
    // =====================================================================

    private ItemDisplay spawnPart(Key model, Matrix4f m) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        Location l = this.at.clone();
        l.setYaw(0);
        l.setPitch(0);
        return this.world.spawn(l, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(3.0f);
            e.setTransformation(MichaelFigure.decompose(m));
        });
    }

    private Location point(float x, float y, float z) {
        Vector3f v = this.figure.placed(new Matrix4f().translation(x, y, z)).getTranslation(new Vector3f());
        return this.at.clone().add(v.x, v.y, v.z);
    }

    private Location partPoint(int idx) {
        if (idx < 0) return point(0, 1.8f, 0);
        Vector3f v = MichaelFigure.decompose(this.figure.currentMatrix(idx)).getTranslation();
        return this.at.clone().add(v.x, v.y, v.z);
    }

    private Location axeGround() {
        if (this.axeMatrix == null) return point(0, 0.05f, -1f);
        Vector3f c = MichaelFigure.decompose(this.axeMatrix).getTranslation();
        return this.at.clone().add(c.x, 0.05, c.z);
    }

    private Vector jitter(Vector dir, double maxAngle) {
        Vector up = Math.abs(dir.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector a = dir.clone().crossProduct(up).normalize();
        Vector b = dir.clone().crossProduct(a).normalize();
        double ang = Math.sqrt(this.random.nextDouble()) * maxAngle, rot = this.random.nextDouble() * Math.PI * 2;
        return dir.clone().multiply(Math.cos(ang)).add(a.multiply(Math.sin(ang) * Math.cos(rot)))
                .add(b.multiply(Math.sin(ang) * Math.sin(rot))).normalize();
    }

    private double rnd(double r) {
        return (this.random.nextDouble() - 0.5) * 2 * r;
    }

    private BlockData groundData() {
        Block below = this.at.getBlock().getRelative(0, -1, 0);
        if (!below.getType().isSolid()) below = this.at.getBlock();
        return below.getType().isSolid() ? below.getBlockData() : STONE;
    }

    private void sound(Location l, String key, float volume, float pitch) {
        this.world.playSound(l, key, SoundCategory.HOSTILE, volume, pitch);
    }
}
