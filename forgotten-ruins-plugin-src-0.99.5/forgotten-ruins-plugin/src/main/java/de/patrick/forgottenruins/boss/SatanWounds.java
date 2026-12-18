package de.patrick.forgottenruins.boss;

import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Paket A / TP12 (0.78): Satans Verletzungen. Am Ende von Phase 1 bricht ihm ein <b>Horn</b> ab, am Ende von Phase 2
 * reisst ihm der <b>linke Arm</b> (der freie, ohne Keule) ab.
 * <p>
 * Ohne neues Ressourcenpaket: die Teile der Figur werden an ihrer aktuellen Stelle als eigene Displays kopiert und in
 * der Figur ausgeblendet. Die Kopie kippt als starres Stueck um und faellt neben ihm zu Boden, wo sie bis zum Ende des
 * Kampfes liegen bleibt. An der Bruchstelle glimmt es weiter (Horn: Rauch, Arm: Glut und tropfende Lava).
 */
final class SatanWounds {

    /** Satans rechtes Horn (vom Ansatz bis zur Spitze). */
    static final String[] HORN = {"right_horn1", "right_horn2", "right_horn3", "right_horn4"};
    /** Linker Arm samt Hand, Kette und Schulterschaedeln (alles, was am Oberarm haengt). */
    static final String[] ARM = {"left_arm", "left_forearm", "left_hand1", "left_hand1t", "left_hand2", "left_hand2t",
            "left_hand3", "left_hand3t", "left_thumb", "left_chain", "left_skull", "left_skulls"};

    private static final int FALL = 14;
    private static final Particle.DustOptions EMBER = new Particle.DustOptions(Color.fromRGB(255, 110, 20), 1.4f);

    private final MichaelFigure figure;
    private final World world;
    /** Arenaboden (Weltkoordinate y): dorthin fallen die Stuecke, auch wenn er gerade in der Luft ist. */
    private final int floor;
    private boolean hornGone, armGone;
    private final List<Piece> pieces = new ArrayList<>();
    private int age;

    /** Ein abgebrochenes Stueck: Displays (Lage relativ zu {@code at}), Drehpunkt und Ziel am Boden. */
    private static final class Piece {
        final Location at;
        final List<ItemDisplay> displays = new ArrayList<>();
        final List<Matrix4f> start = new ArrayList<>();
        final Vector3f pivot;
        final Vector3f out;
        final float tilt;
        final float drop;
        int t;

        Piece(Location at, Vector3f pivot, Vector3f out, float tilt, float drop) {
            this.at = at;
            this.pivot = pivot;
            this.out = out;
            this.tilt = tilt;
            this.drop = drop;
        }
    }

    SatanWounds(MichaelFigure figure, World world, int floor) {
        this.figure = figure;
        this.world = world;
        this.floor = floor;
    }

    boolean hornGone() {
        return this.hornGone;
    }

    boolean armGone() {
        return this.armGone;
    }

    /** Ohne Fall (Satan erscheint neu in Phase 2/3, Testbefehl): Teile nur ausblenden. */
    void hideFor(int phase) {
        if (phase >= 2 && !this.hornGone) {
            hide(HORN);
            this.hornGone = true;
        }
        if (phase >= 3 && !this.armGone) {
            hide(ARM);
            this.armGone = true;
        }
    }

    /** Das Horn bricht ab und faellt herunter. */
    void breakHorn() {
        if (this.hornGone) return;
        this.hornGone = true;
        Location stump = partPos("right_horn1");
        sever(HORN, 1.4f, 100f);
        if (stump != null) {
            sound(stump, "minecraft:block.bone_block.break", 2.5f, 0.5f);
            sound(stump, "minecraft:block.basalt.break", 2.5f, 0.5f);
            sound(stump, "minecraft:entity.ravager.hurt", 2.5f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, stump, 50, 0.3, 0.3, 0.3, 0, Material.BONE_BLOCK.createBlockData());
            this.world.spawnParticle(Particle.LARGE_SMOKE, stump, 12, 0.2, 0.2, 0.2, 0.03);
        }
    }

    /** Der linke Arm reisst an der Schulter ab und faellt herunter. */
    void breakArm() {
        if (this.armGone) return;
        this.armGone = true;
        Location stump = partPos("left_arm");
        sever(ARM, 1.8f, 85f);
        if (stump != null) {
            sound(stump, "minecraft:entity.ravager.hurt", 3.0f, 0.4f);
            sound(stump, "minecraft:block.basalt.break", 3.0f, 0.5f);
            sound(stump, "minecraft:entity.zombie.break_wooden_door", 2.0f, 0.5f);
            sound(stump, "minecraft:block.lava.extinguish", 2.0f, 0.5f);
            this.world.spawnParticle(Particle.LAVA, stump, 20, 0.3, 0.3, 0.3, 0);
            this.world.spawnParticle(Particle.DUST, stump, 40, 0.4, 0.4, 0.4, 0, EMBER);
            this.world.spawnParticle(Particle.BLOCK, stump, 70, 0.4, 0.4, 0.4, 0, Material.NETHERRACK.createBlockData());
        }
    }

    /** Jeden Tick: Fall der Stuecke, Glimmen an den Bruchstellen. */
    void tick() {
        this.age++;
        for (Piece p : this.pieces) if (p.t <= FALL + 1) fall(p);
        if (this.age % 5 != 0) return;
        if (this.hornGone) {
            Location l = partPos("right_horn1");
            if (l != null) this.world.spawnParticle(Particle.SMOKE, l, 2, 0.1, 0.1, 0.1, 0.01);
        }
        if (this.armGone) {
            Location l = partPos("left_arm");
            if (l != null) {
                this.world.spawnParticle(Particle.DUST, l, 3, 0.2, 0.2, 0.2, 0, EMBER);
                if (this.age % 15 == 0) this.world.spawnParticle(Particle.DRIPPING_LAVA, l, 2, 0.15, 0.1, 0.15, 0);
            }
        }
    }

    /** Liegende Stuecke weg (Kampf vorbei). */
    void remove() {
        for (Piece p : this.pieces) for (ItemDisplay d : p.displays) d.remove();
        this.pieces.clear();
    }

    /** Ort eines Teils der Figur in der Welt (auch wenn es ausgeblendet ist: das Skelett laeuft weiter). */
    Location partPos(String name) {
        int i = this.figure.partIndex(name);
        Location at = this.figure.at();
        if (i < 0 || at == null) return null;
        Vector3f p = this.figure.currentMatrix(i).getTranslation(new Vector3f());
        return at.add(p.x, p.y, p.z);
    }

    // =====================================================================

    private void hide(String[] names) {
        for (String n : names) this.figure.partVisible(n, false);
    }

    /**
     * Teile als starres Stueck abloesen: Kopien an ihrer jetzigen Stelle, die Originale aus. Das Stueck kippt um
     * {@code tilt} Grad nach aussen und faellt {@code outward} Bloecke neben die Bruchstelle auf den Boden.
     */
    private void sever(String[] names, float outward, float tilt) {
        Location at = this.figure.at();
        int root = this.figure.partIndex(names[0]);
        if (at == null || root < 0) {
            hide(names);
            return;
        }
        Vector3f pivot = this.figure.currentMatrix(root).getTranslation(new Vector3f());
        Vector3f out = new Vector3f(pivot.x, 0, pivot.z);
        if (out.lengthSquared() < 1e-4f) out.set(1, 0, 0);
        out.normalize();
        // haengt das Stueck nach unten (Arm), kippt es mit dem unteren Ende nach aussen, sonst mit der Spitze
        float cy = 0;
        int cn = 0;
        for (String n : names) {
            int i = this.figure.partIndex(n);
            if (i < 0) continue;
            cy += this.figure.currentMatrix(i).getTranslation(new Vector3f()).y;
            cn++;
        }
        if (cn > 0 && cy / cn < pivot.y) tilt = -tilt;
        // tiefster Punkt nach dem Kippen, damit das Stueck auf dem Boden liegt (nicht darin oder darueber schwebt)
        Matrix4f turn = rigid(pivot, out, tilt, new Vector3f());
        float low = Float.MAX_VALUE;
        List<Integer> idx = new ArrayList<>();
        for (String n : names) {
            int i = this.figure.partIndex(n);
            if (i < 0) continue;
            idx.add(i);
            Vector3f p = new Matrix4f(turn).mul(this.figure.currentMatrix(i)).getTranslation(new Vector3f());
            low = Math.min(low, p.y);
        }
        float ground = (float) (this.floor - at.getY());                  // Boden relativ zur Figur
        float drop = (low == Float.MAX_VALUE ? pivot.y : low) - ground - 0.05f;
        Piece piece = new Piece(at, pivot, new Vector3f(out).mul(outward), tilt, drop);
        for (int i : idx) {
            Matrix4f m = this.figure.currentMatrix(i);
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, this.figure.partModelNow(i));
            Transformation t = MichaelFigure.decompose(m);
            ItemDisplay d = this.world.spawn(at, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.setItemStack(stack);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange(3.0f);
                e.setTransformation(t);
            });
            piece.displays.add(d);
            piece.start.add(new Matrix4f(m));
            this.figure.partVisible(i, false);
        }
        this.pieces.add(piece);
    }

    /** Kippen um {@code deg} um den Drehpunkt (Achse quer zur Richtung nach aussen), dann verschieben. */
    private static Matrix4f rigid(Vector3f pivot, Vector3f out, float deg, Vector3f move) {
        Vector3f axis = new Vector3f(0, 1, 0).cross(out, new Vector3f());
        if (axis.lengthSquared() < 1e-4f) axis.set(1, 0, 0);
        axis.normalize();
        return new Matrix4f().translation(new Vector3f(pivot).add(move))
                .rotate((float) Math.toRadians(deg), axis)
                .translate(new Vector3f(pivot).negate());
    }

    private void fall(Piece p) {
        p.t++;
        if (p.t > FALL + 1) return;
        float x = Math.min(1f, (float) p.t / FALL);
        float fallS = x * x;                                         // faellt immer schneller
        float tiltS = 1f - (1f - x) * (1f - x);                      // kippt schnell, dann langsamer
        Vector3f move = new Vector3f(p.out).mul(tiltS).add(0, -p.drop * fallS, 0);
        Matrix4f turn = rigid(p.pivot, new Vector3f(p.out).normalize(), p.tilt * tiltS, move);
        for (int i = 0; i < p.displays.size(); i++) {
            ItemDisplay d = p.displays.get(i);
            if (!d.isValid()) continue;
            Transformation t = MichaelFigure.decompose(new Matrix4f(turn).mul(p.start.get(i)));
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(1);
            d.setTransformation(t);
        }
        if (p.t == FALL) {                                           // schlaegt auf
            Location l = p.at.clone().add(p.pivot.x + p.out.x, 0, p.pivot.z + p.out.z);
            l.setY(this.floor + 0.2);
            sound(l, "minecraft:block.anvil.land", 1.6f, 0.5f);
            sound(l, "minecraft:item.mace.smash_ground", 2.0f, 0.5f);
            this.world.spawnParticle(Particle.BLOCK, l, 60, 0.8, 0.15, 0.8, 0, Material.NETHERRACK.createBlockData());
            this.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l, 8, 0.6, 0.1, 0.6, 0.02);
        }
    }

    private void sound(Location at, String key, float volume, float pitch) {
        this.world.playSound(at, key, SoundCategory.HOSTILE, volume, pitch);
    }
}
