package de.patrick.forgottenruins.boss;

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
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * TP11 (0.69): Michael stirbt (etwa 8 s, dort wo er faellt).
 * <ol>
 *   <li>0 s – er sackt auf ein Knie und rammt das Schwert senkrecht in den Boden, stuetzt sich darauf.</li>
 *   <li>0,8 s – das Schwert steckt fest (ab hier ein eigenes Display, es bewegt sich nicht mehr).</li>
 *   <li>1,1 s / 2,2 s – er keucht zweimal (hebt Kopf und Schultern, Atemwolke).</li>
 *   <li>2,9 s – die Augen flackern und erloeschen.</li>
 *   <li>3,6 s – er klappt nach vorn zusammen, der Schild rutscht vom Arm, kippt um und bleibt flach liegen.</li>
 *   <li>4,6 s – er zerfaellt von oben nach unten zu Staub (Kopf und Fluegel zuerst, die Beine zuletzt), der Staub weht
 *       leicht weg, ein kleiner Staubhaufen waechst.</li>
 *   <li>8 s – nur das Schwert steckt noch im Boden: es wird zur Beutetruhe ({@link BossRemnants}). Der Staubhaufen
 *       bleibt noch kurz und verweht.</li>
 * </ol>
 * Keine Bloecke werden veraendert, niemand nimmt Schaden. Der Schild bleibt als Deko liegen (im Test verschwindet er
 * mit dem Ueberrest). Den Sieg (Gitter, Titel, Erfolge, Truhe) erledigt der Ort, wenn {@link #tick()} {@code true} liefert.
 */
public final class MichaelDeath implements MiniBossDeath {

    // Zeiten in Ticks ab dem toedlichen Treffer
    // 0.69.1: Keuchen langsamer und dezenter, Zerfall langsamer (gesamt gut 10,5 s)
    static final int KNEEL_BLEND = 14, T_SWORD = 16, T_GASP1 = 20, T_GASP2 = 56, GASP_UP = 15, GASP_DOWN = 19,
            T_EYES = 92, T_COLLAPSE = 106, COLLAPSE_BLEND = 16, SHIELD_FALL = 12,
            T_DUST = 126, DUST_SPAN = 80, CRUMBLE = 20, T_END = 212;
    /** Nach der Uebergabe: so lange bleibt der Staubhaufen, dann verweht er ueber {@link #PILE_FADE}. */
    static final int PILE_STAY = 50, PILE_FADE = 40;

    /** Schild flach auf dem Boden links neben ihm, Vorderseite (Kreuz) nach oben (Raum der Haltungen, aus gen_pack). */
    private static final float[] SHIELD_FLAT = {
            0.882948f, 0.000000f, 0.469472f, 0.000000f, -0.469472f, 0.000000f, 0.882948f, 0.000000f,
            0.000000f, -1.000000f, 0.000000f, 0.000000f, -0.916138f, 0.110375f, 0.180351f, 1.000000f};

    private static final Particle.DustOptions STONE_DUST = new Particle.DustOptions(Color.fromRGB(150, 152, 150), 1.3f);
    private static final Particle.DustOptions PALE_DUST = new Particle.DustOptions(Color.fromRGB(196, 196, 188), 1.0f);
    private static final BlockData CRUMBS = Material.ANDESITE.createBlockData();
    private static final BlockData POWDER = Material.LIGHT_GRAY_CONCRETE_POWDER.createBlockData();

    private final JavaPlugin plugin;
    private final MichaelFigure figure;
    private final World world;
    private final Location at;
    private final float scale;
    private final boolean test;
    private final Random random = new Random();
    /** Richtung, in die der Staub weht (waagrecht). */
    private final Vector3f wind;
    private final int swordIdx, shieldIdx, headIdx;
    private final boolean figureFlip;

    private int tick;
    private boolean done;
    private Matrix4f swordMatrix;
    private ItemDisplay sword;
    private ItemDisplay shield;
    private Matrix4f shieldFrom;
    /** Reihenfolge des Zerfalls (Teil-Index) und Startzeit je Eintrag. */
    private int[] dustOrder;
    private int[] dustStart;
    private final List<BlockDisplay> pile = new ArrayList<>();
    private final List<float[]> pileSize = new ArrayList<>();

    public MichaelDeath(JavaPlugin plugin, MichaelFigure figure, double scale, boolean itemFlip, boolean test) {
        this.plugin = plugin;
        this.figureFlip = itemFlip;
        this.figure = figure;
        this.at = figure.at();
        this.world = this.at.getWorld();
        this.scale = (float) scale;
        this.test = test;
        double a = this.random.nextDouble() * Math.PI * 2;
        this.wind = new Vector3f((float) Math.cos(a), 0, (float) Math.sin(a));
        this.swordIdx = figure.partIndex("sword");
        this.shieldIdx = figure.partIndex("shield");
        this.headIdx = figure.partIndex("head");
        figure.pose(MichaelFigure.POSE_DEATH_KNEEL, KNEEL_BLEND, itemFlip());
        Location c = point(0, 2.0f, 0);
        sound(c, "minecraft:entity.iron_golem.death", 1.6f, 0.55f);
        sound(c, "minecraft:entity.iron_golem.damage", 1.2f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, c, 50, 0.6, 1.0, 0.6, 0, CRUMBS);
    }

    @Override
    public boolean test() {
        return this.test;
    }

    /** Drehausgleich der Items (wie im Kampf); pose() setzt ihn jedes Mal neu. */
    private boolean itemFlip() {
        return this.figureFlip;
    }

    // =====================================================================
    // Ablauf
    // =====================================================================

    /** Jeden Tick (nach der Ueberblendung der Figur). Liefert {@code true}, sobald nur noch das Schwert steckt. */
    @Override
    public boolean tick() {
        if (this.done) return true;
        int t = ++this.tick;
        if (t > T_SWORD && !this.figure.isValid()) return true;           // Chunk entladen: sofort abschliessen
        if (t == KNEEL_BLEND) kneelImpact();
        if (t == T_SWORD) detachSword();
        if (t == T_SWORD + 1) this.figure.partVisible(this.swordIdx, false);
        if (t == T_GASP1 || t == T_GASP2) gasp(true);
        if (t == T_GASP1 + GASP_UP || t == T_GASP2 + GASP_UP) gasp(false);
        if (t == T_EYES) this.figure.eyes(false);
        if (t == T_EYES + 3) this.figure.eyes(true);
        if (t == T_EYES + 7) eyesOut();
        if (t == T_COLLAPSE - 1) detachShield();
        if (t == T_COLLAPSE) collapse();
        if (t == T_COLLAPSE + 1) shieldFall(1);
        if (t == T_COLLAPSE + 1 + SHIELD_FALL / 2) shieldFall(2);
        if (t == T_COLLAPSE + 1 + SHIELD_FALL) shieldLands();
        if (t == T_COLLAPSE + COLLAPSE_BLEND) slumpImpact();
        if (t == T_DUST) planDust();
        if (t >= T_DUST) dust(t);
        if (t >= T_COLLAPSE + COLLAPSE_BLEND) drift(t);
        return t >= T_END;
    }

    private void kneelImpact() {
        Location ground = point(0, 0.1f, -0.4f);
        sound(ground, "minecraft:block.anvil.land", 0.9f, 0.5f);
        sound(ground, "minecraft:block.stone.break", 1.5f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, ground, 40, 0.7, 0.1, 0.7, 0, groundData());
        this.world.spawnParticle(Particle.DUST, ground.clone().add(0, 0.2, 0), 20, 0.8, 0.1, 0.8, 0, STONE_DUST);
    }

    /** Das Schwert steckt im Boden: ab jetzt ein eigenes Display an genau derselben Stelle. */
    private void detachSword() {
        if (this.swordIdx < 0 || this.sword != null) return;
        this.swordMatrix = this.figure.currentMatrix(this.swordIdx);
        this.sword = spawnPart(this.figure.partModelNow(this.swordIdx), this.swordMatrix, false);
        Location tip = swordGround();
        sound(tip, "minecraft:block.stone.hit", 1.4f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, tip, 18, 0.15, 0.05, 0.15, 0, groundData());
    }

    private void gasp(boolean up) {
        this.figure.pose(up ? MichaelFigure.POSE_DEATH_GASP : MichaelFigure.POSE_DEATH_KNEEL, up ? GASP_UP : GASP_DOWN, itemFlip());
        if (!up) return;
        Location head = this.headIdx >= 0 ? partPoint(this.headIdx) : point(0, 2.2f, 0);
        Vector3f fwd = forward();
        sound(head, "minecraft:entity.horse.breathe", 1.4f, 0.5f);
        sound(head, "minecraft:entity.iron_golem.hurt", 0.6f, 0.45f);
        for (int i = 0; i < 6; i++) {
            Location p = head.clone().add(fwd.x * 0.45, -0.1, fwd.z * 0.45);
            this.world.spawnParticle(Particle.CLOUD, p, 0, fwd.x * 0.06 + (this.random.nextDouble() - 0.5) * 0.02, 0.01,
                    fwd.z * 0.06 + (this.random.nextDouble() - 0.5) * 0.02, 1.0);
        }
        this.world.spawnParticle(Particle.BLOCK, head, 8, 0.4, 0.4, 0.4, 0, CRUMBS);
    }

    private void eyesOut() {
        this.figure.eyes(false);
        Location head = this.headIdx >= 0 ? partPoint(this.headIdx) : point(0, 2.2f, 0);
        sound(head, "minecraft:block.beacon.deactivate", 1.3f, 0.7f);
        this.world.spawnParticle(Particle.END_ROD, head, 6, 0.15, 0.1, 0.15, 0.01);
    }

    /** Der Schild loest sich vom Arm (eigenes Display an derselben Stelle). */
    private void detachShield() {
        if (this.shieldIdx < 0 || this.shield != null) return;
        this.shieldFrom = this.figure.currentMatrix(this.shieldIdx);
        this.shield = spawnPart(this.figure.partModelNow(this.shieldIdx), this.shieldFrom, !this.test);
    }

    private void collapse() {
        if (this.shieldIdx >= 0) this.figure.partVisible(this.shieldIdx, false);
        this.figure.pose(MichaelFigure.POSE_DEATH_SLUMP, COLLAPSE_BLEND, itemFlip());
        Location c = point(0, 1.6f, 0);
        sound(c, "minecraft:entity.iron_golem.hurt", 1.0f, 0.4f);
        sound(c, "minecraft:block.deepslate_bricks.break", 1.4f, 0.5f);
        this.world.spawnParticle(Particle.BLOCK, c, 30, 0.6, 0.8, 0.6, 0, CRUMBS);
    }

    /** Schild kippt in zwei Stufen um: erst halb gedreht und nach aussen, dann flach auf den Boden. */
    private void shieldFall(int stage) {
        if (this.shield == null || !this.shield.isValid()) return;
        Transformation from = MichaelFigure.decompose(this.shieldFrom);
        Transformation to = MichaelFigure.decompose(this.figure.placed(new Matrix4f().set(SHIELD_FLAT)));
        Transformation target = to;
        if (stage == 1) {
            Vector3f mid = new Vector3f(from.getTranslation()).lerp(to.getTranslation(), 0.55f);
            mid.y = from.getTranslation().y + (to.getTranslation().y - from.getTranslation().y) * 0.3f;
            Quaternionf q = new Quaternionf(from.getLeftRotation()).slerp(to.getLeftRotation(), 0.45f);
            target = new Transformation(mid, q, to.getScale(), new Quaternionf());
        }
        this.shield.setInterpolationDelay(0);
        this.shield.setInterpolationDuration(SHIELD_FALL / 2);
        this.shield.setTransformation(target);
    }

    private void shieldLands() {
        Location l = point(-0.9f, 0.1f, 0.15f);
        sound(l, "minecraft:block.anvil.place", 0.5f, 1.3f);
        sound(l, "minecraft:block.stone.fall", 1.2f, 0.7f);
        this.world.spawnParticle(Particle.BLOCK, l, 16, 0.4, 0.05, 0.4, 0, groundData());
    }

    private void slumpImpact() {
        Location c = point(0, 0.6f, -0.2f);
        sound(c, "minecraft:block.stone.fall", 1.6f, 0.5f);
        sound(c, "minecraft:block.gravel.break", 1.2f, 0.6f);
        this.world.spawnParticle(Particle.BLOCK, c, 30, 0.8, 0.3, 0.8, 0, CRUMBS);
        this.world.spawnParticle(Particle.DUST, c, 24, 0.9, 0.3, 0.9, 0, STONE_DUST);
    }

    /** Teile nach Hoehe ordnen (oben zuerst); Schwert und Schild sind schon abgeloest. */
    private void planDust() {
        List<int[]> order = new ArrayList<>();
        for (int i = 0; i < this.figure.partCount(); i++) {
            if (i == this.swordIdx || i == this.shieldIdx) continue;
            float y = MichaelFigure.decompose(this.figure.currentMatrix(i)).getTranslation().y;
            order.add(new int[] {i, Math.round(y * 1000)});
        }
        order.sort(Comparator.comparingInt((int[] e) -> -e[1]));
        int n = order.size();
        this.dustOrder = new int[n];
        this.dustStart = new int[n];
        for (int k = 0; k < n; k++) {
            this.dustOrder[k] = order.get(k)[0];
            this.dustStart[k] = T_DUST + Math.round(k * (DUST_SPAN - CRUMBLE) / (float) Math.max(1, n - 1));
        }
        // Staubhaufen: drei flache Huegel unter ihm, wachsen mit dem Zerfall
        float[][] hills = {{0.0f, -0.15f, 1.5f, 0.32f, 1.2f}, {-0.45f, 0.35f, 0.9f, 0.22f, 0.8f}, {0.5f, 0.25f, 0.8f, 0.18f, 0.9f}};
        for (float[] h : hills) {
            Location base = point(h[0], 0.0f, h[1]);
            base.setYaw(0);
            base.setPitch(0);
            float rot = (float) (this.random.nextDouble() * Math.PI);
            BlockDisplay d = this.world.spawn(base, BlockDisplay.class, e -> {
                e.setPersistent(false);
                e.setBlock(POWDER);
                e.setViewRange(2.0f);
                e.setTransformation(pileTransform(rot, h[2] * this.scale, 0.01f, h[4] * this.scale));
            });
            this.pile.add(d);
            this.pileSize.add(new float[] {rot, h[2] * this.scale, h[3] * this.scale, h[4] * this.scale});
        }
    }

    private void dust(int t) {
        if (this.dustOrder == null) return;
        for (int k = 0; k < this.dustOrder.length; k++) {
            int idx = this.dustOrder[k];
            if (t == this.dustStart[k]) {
                Location p = partPoint(idx);
                this.figure.crumble(idx, 0.35f * this.scale, 0.12f, CRUMBLE);
                this.world.spawnParticle(Particle.BLOCK, p, 22, 0.25, 0.25, 0.25, 0, CRUMBS);
                this.world.spawnParticle(Particle.FALLING_DUST, p, 10, 0.3, 0.3, 0.3, 0, CRUMBS);
                this.world.spawnParticle(Particle.DUST, p, 14, 0.3, 0.3, 0.3, 0, PALE_DUST);
                sound(p, k % 2 == 0 ? "minecraft:block.gravel.break" : "minecraft:block.sand.break", 0.9f,
                        0.55f + this.random.nextFloat() * 0.25f);
                if (idx == this.headIdx) this.figure.eyes(false);
            }
            if (t == this.dustStart[k] + CRUMBLE) this.figure.partVisible(idx, false);
        }
        // Haufen waechst mit
        if (t <= T_DUST + DUST_SPAN && (t - T_DUST) % 4 == 0) {
            float f = Math.min(1f, (t - T_DUST + 4) / (float) DUST_SPAN);
            for (int i = 0; i < this.pile.size(); i++) {
                BlockDisplay d = this.pile.get(i);
                if (!d.isValid()) continue;
                float[] s = this.pileSize.get(i);
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(4);
                d.setTransformation(pileTransform(s[0], s[1] * (0.6f + 0.4f * f), Math.max(0.01f, s[2] * f), s[3] * (0.6f + 0.4f * f)));
            }
        }
    }

    /** Staub weht leicht in eine Richtung weg (auch noch eine Weile nach dem Ende). */
    private void drift(int t) {
        if (t % 2 != 0) return;
        float spread = t >= T_DUST ? 1.0f : 0.6f;
        for (int i = 0; i < 3; i++) {
            Location p = point((this.random.nextFloat() - 0.5f) * 1.6f * spread, 0.15f + this.random.nextFloat() * (t >= T_DUST ? 1.6f : 0.8f),
                    (this.random.nextFloat() - 0.5f) * 1.6f * spread);
            this.world.spawnParticle(Particle.DUST_PLUME, p, 0, this.wind.x * 0.05, 0.01, this.wind.z * 0.05, 1.0);
            this.world.spawnParticle(Particle.WHITE_ASH, p, 2, 0.2, 0.2, 0.2, 0.02);
        }
    }

    // =====================================================================
    // Uebergabe an den Ort
    // =====================================================================

    /**
     * Ablauf beenden (regulaer oder vorzeitig, z. B. beim Abschalten): Figur und Schwert-Display entfernen, Schild flach
     * hinlegen (falls er noch am Arm hing), Staubhaufen verwehen lassen. Danach stellt der Ort an {@link #swordMatrix()}
     * den Ueberrest auf.
     */
    @Override
    public void handOver(boolean shuttingDown) {
        if (this.done) return;
        this.done = true;
        if (this.swordMatrix == null && this.swordIdx >= 0) this.swordMatrix = this.figure.currentMatrix(this.swordIdx);
        if (this.shield == null && this.shieldIdx >= 0) {
            this.shield = spawnPart(this.figure.partModelNow(this.shieldIdx), this.figure.placed(new Matrix4f().set(SHIELD_FLAT)), !this.test);
        } else if (this.shield != null && this.shield.isValid() && this.tick < T_COLLAPSE + 1 + SHIELD_FALL) {
            this.shield.setInterpolationDuration(0);
            this.shield.setTransformationMatrix(this.figure.placed(new Matrix4f().set(SHIELD_FLAT)));
        }
        if (this.sword != null) this.sword.remove();
        this.sword = null;
        this.figure.remove();
        if (this.test && this.shield != null) {
            ItemDisplay s = this.shield;
            long ticks = Math.max(20L, de.patrick.forgottenruins.BalanceFile.ticks("bosses.remnant.test-seconds", 120));
            if (!shuttingDown) Bukkit.getScheduler().runTaskLater(this.plugin, () -> { if (s.isValid()) s.remove(); }, ticks);
            else s.remove();
        }
        if (shuttingDown) {
            for (BlockDisplay d : this.pile) d.remove();
            return;
        }
        Location s = swordGround();
        sound(s, "minecraft:block.bell.use", 1.6f, 0.5f);
        sound(s, "minecraft:block.amethyst_block.resonate", 2.0f, 0.8f);
        this.world.spawnParticle(Particle.END_ROD, s.clone().add(0, 1.0, 0), 40, 0.25, 0.8, 0.25, 0.04);
        List<BlockDisplay> heap = new ArrayList<>(this.pile);
        List<float[]> sizes = new ArrayList<>(this.pileSize);
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            for (int i = 0; i < heap.size(); i++) {
                BlockDisplay d = heap.get(i);
                if (!d.isValid()) continue;
                float[] z = sizes.get(i);
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(PILE_FADE);
                d.setTransformation(pileTransform(z[0], z[1] * 1.3f, 0.005f, z[3] * 1.3f));
                d.getWorld().spawnParticle(Particle.DUST_PLUME, d.getLocation().add(0, 0.2, 0), 0, this.wind.x * 0.06, 0.02,
                        this.wind.z * 0.06, 1.0);
            }
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> { for (BlockDisplay d : heap) if (d.isValid()) d.remove(); },
                    PILE_FADE + 2);
        }, PILE_STAY);
    }

    /** Ort des Modells (Figurmitte am Boden, ohne Drehung); die Matrizen sind relativ dazu. */
    @Override
    public Location modelAt() {
        return this.at.clone();
    }

    public Matrix4f swordMatrix() {
        return new Matrix4f(this.swordMatrix);
    }

    public Key swordModel() {
        return this.figure.partModelNow(this.swordIdx);
    }

    /** Fusspunkt der Klickbox: unter der Mitte des Schwerts auf dem Boden. */
    public Location swordBase() {
        Vector3f c = MichaelFigure.decompose(this.swordMatrix).getTranslation();
        return this.at.clone().add(c.x, 0, c.z);
    }

    public float swordHeight() {
        return 1.6f * this.scale;
    }

    @Override public Location remnantBase() { return swordBase(); }
    @Override public Key remnantModel() { return swordModel(); }
    @Override public Matrix4f remnantMatrix() { return swordMatrix(); }
    @Override public float remnantWidth() { return 0.8f; }
    @Override public float remnantHeight() { return swordHeight(); }

    // =====================================================================
    // Hilfen
    // =====================================================================

    private ItemDisplay spawnPart(Key model, Matrix4f m, boolean persistent) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        Location l = this.at.clone();
        l.setYaw(0);
        l.setPitch(0);
        return this.world.spawn(l, ItemDisplay.class, e -> {
            e.setPersistent(persistent);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(3.0f);
            e.setTransformation(MichaelFigure.decompose(m));
        });
    }

    private static Transformation pileTransform(float rot, float w, float h, float d) {
        Quaternionf q = new Quaternionf().rotateY(rot);
        Vector3f t = q.transform(new Vector3f(-w / 2, 0, -d / 2), new Vector3f());
        return new Transformation(t, q, new Vector3f(w, h, d), new Quaternionf());
    }

    /** Punkt relativ zur Figur in ihrer Blickrichtung (x rechts, z vorn negativ wie in den Haltungen) und Groesse. */
    private Location point(float x, float y, float z) {
        Vector3f v = this.figure.placed(new Matrix4f().translation(x, y, z)).getTranslation(new Vector3f());
        return this.at.clone().add(v.x, v.y, v.z);
    }

    private Location partPoint(int idx) {
        Vector3f v = MichaelFigure.decompose(this.figure.currentMatrix(idx)).getTranslation();
        return this.at.clone().add(v.x, v.y, v.z);
    }

    private Location swordGround() {
        if (this.swordMatrix == null) return point(0.4f, 0.05f, -0.8f);
        Vector3f c = MichaelFigure.decompose(this.swordMatrix).getTranslation();
        return this.at.clone().add(c.x, 0.05, c.z);
    }

    /** Blickrichtung (waagrecht). */
    private Vector3f forward() {
        Vector3f a = this.figure.placed(new Matrix4f()).getTranslation(new Vector3f());
        Vector3f b = this.figure.placed(new Matrix4f().translation(0, 0, -1)).getTranslation(new Vector3f());
        Vector3f f = b.sub(a);
        f.y = 0;
        return f.lengthSquared() < 1e-6f ? new Vector3f(0, 0, 1) : f.normalize();
    }

    private BlockData groundData() {
        Block below = this.at.getBlock().getRelative(0, -1, 0);
        if (!below.getType().isSolid()) below = this.at.getBlock();
        return below.getType().isSolid() ? below.getBlockData() : CRUMBS;
    }

    private void sound(Location l, String key, float volume, float pitch) {
        this.world.playSound(l, key, SoundCategory.HOSTILE, volume, pitch);
    }
}
