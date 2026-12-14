package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.statue.Rig;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Aussehen des Mini-Bosses Michael (MB2): ein Item-Display je Koerperteil (Modell "michael" aus
 * {@code tools/gen_models.py}), Haltungen aus {@code statues.json} ({@code living_poses}, Reihenfolge = {@link #POSE_NAMES}).
 * <p>
 * <b>Ueberblendung (0.25.1):</b> Der Client blendet jedes Display fuer sich ueber, dreht um die Item-Mitte und
 * zerlegt die Matrix selbst in zwei Drehungen. Dabei loeste sich das Schwert von der Hand und drehte sich manchmal
 * durch den Koerper. Jetzt rechnet die Figur die Zwischenhaltungen selbst ueber das Skelett ({@link Rig}): jedes
 * Gelenk dreht relativ zu seinem Elternteil, die Kette wird jeden Tick neu verknuepft und als fertige Zerlegung
 * (Verschiebung, Drehung, Groesse) gesendet. Der Client blendet nur noch einen Tick weit.
 */
public final class MichaelFigure {

    public static final int POSE_IDLE = 0, POSE_STEP_A = 1, POSE_STEP_B = 2, POSE_WINDUP = 3, POSE_STRIKE = 4,
            POSE_SHIELD = 5, POSE_CHARGE = 6, POSE_WAVE = 7, POSE_AWAKEN = 8, POSE_GUARD = 9,
            POSE_DEATH_KNEEL = 10, POSE_DEATH_GASP = 11, POSE_DEATH_SLUMP = 12;
    /** Wie gen_pack.MICHAEL_POSE_NAMES (TP11, 0.69: drei Haltungen fuer den Tod). */
    public static final List<String> POSE_NAMES = List.of("bereit", "schritt_a", "schritt_b", "ausholen", "zuschlagen",
            "schild", "aufladen", "druckwelle", "erwachen", "wacht", "tod_knie", "tod_keuchen", "tod_zusammen");

    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);

    private final StatueModels.Variant model;
    private final Rig rig;
    private StatueModels.Finish finish;
    private final float scale;
    private final List<ItemDisplay> displays = new ArrayList<>();
    private ItemDisplay eyes;
    private Location at;
    private float yaw;
    private int pose = POSE_GUARD;
    private boolean eyesLit;
    private boolean itemFlip;

    // Ueberblendung ueber das Skelett
    private Quaternionf[] fromQ, curQ;
    private Vector3f[] fromT, curT;
    private int blendTick, blendTicks;
    /** Zuletzt gesendete Drehung je Display (Vorzeichen stetig halten, damit der Client nicht den langen Weg nimmt). */
    private Quaternionf[] sentQ;

    public MichaelFigure(StatueModels.Variant model, Rig rig, StatueModels.Finish finish, double scale) {
        this.model = model;
        // 0.62: Skelett muss so viele Haltungen haben wie die Figur (Ophaniel als Mensch hat nur 9, Michael 10)
        this.rig = rig != null && rig.partCount() == model.parts().size() && rig.poseCount() >= model.livingPoses().size() ? rig : null;
        this.finish = finish;
        this.scale = (float) scale;
    }

    /** Figur aus statues.json, null wenn das Plugin-Jar sie nicht enthaelt. */
    public static StatueModels.Variant model(StatueModels models) {
        StatueModels.Variant v = models.boss("michael");
        return v != null && v.livingPoses().size() >= POSE_NAMES.size() ? v : null;
    }

    public static int poseByName(String name) {
        return POSE_NAMES.indexOf(name);
    }

    /** Erscheinen (bzw. neu erscheinen) an dieser Stelle; Blick nach {@code yaw}, sofort in Haltung {@code pose}. */
    public void spawn(Location feet, float yaw, int pose, boolean itemFlip) {
        remove();
        this.at = feet.clone();
        this.at.setYaw(0);
        this.at.setPitch(0);
        this.yaw = yaw;
        this.itemFlip = itemFlip;
        this.pose = Math.max(0, Math.min(this.model.livingPoses().size() - 1, pose));
        World w = feet.getWorld();
        for (StatueModels.Part part : this.model.parts()) this.displays.add(display(w, part.model(this.finish), false));
        if (this.model.eyesModel() != null && !this.model.eyeLivingPoses().isEmpty()) {
            this.eyes = display(w, this.model.eyesModel(), true);
        }
        int n = this.displays.size() + (this.eyes != null ? 1 : 0);
        this.sentQ = new Quaternionf[n];
        if (this.rig != null) {
            this.curQ = copyQ(this.rig.rotations[this.pose]);
            this.curT = copyT(this.rig.offsets[this.pose]);
            this.blendTicks = 0;
            sendRig(0);
        } else {
            applyMatrices(0);
        }
    }

    private ItemDisplay display(World w, Key model, boolean bright) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        return w.spawn(this.at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTeleportDuration(2);
            e.setViewRange(3.0f);
            if (bright) {
                e.setBrightness(new Display.Brightness(15, 15));
                e.setVisibleByDefault(false);                     // Augen erst beim Erwachen
            }
        });
    }

    /** Sind alle Teile noch da? (Displays sind nicht dauerhaft und verschwinden mit dem Chunk.) */
    public boolean isValid() {
        if (this.displays.isEmpty()) return false;
        for (ItemDisplay d : this.displays) if (!d.isValid()) return false;
        return true;
    }

    public int pose() {
        return this.pose;
    }

    /** Laeuft gerade eine Ueberblendung? */
    public boolean blending() {
        return this.rig != null && this.blendTick < this.blendTicks;
    }

    /** Haltung wechseln, weich ueberblendet ueber {@code ticks}. Startet von der Zwischenhaltung, falls noch eine laeuft. */
    public void pose(int pose, int ticks, boolean itemFlip) {
        if (pose < 0 || pose >= this.model.livingPoses().size()) return;
        this.pose = pose;
        this.itemFlip = itemFlip;
        if (this.displays.isEmpty()) return;
        if (this.rig == null) {
            applyMatrices(ticks);
            return;
        }
        this.fromQ = copyQ(this.curQ);
        this.fromT = copyT(this.curT);
        this.blendTicks = Math.max(0, ticks);
        this.blendTick = 0;
        if (this.blendTicks == 0) {
            this.curQ = copyQ(this.rig.rotations[pose]);
            this.curT = copyT(this.rig.offsets[pose]);
            sendRig(0);
        }
    }

    /** Jeden Tick aufrufen: naechster Schritt der Ueberblendung. */
    public void tick() {
        if (!blending() || this.displays.isEmpty()) return;
        this.blendTick++;
        float x = (float) this.blendTick / this.blendTicks;
        float t = x * x * (3 - 2 * x);                                // sanft anfahren und abbremsen
        Quaternionf[] toQ = this.rig.rotations[this.pose];
        Vector3f[] toT = this.rig.offsets[this.pose];
        for (int i = 0; i < this.curQ.length; i++) {
            this.curQ[i] = new Quaternionf(this.fromQ[i]).slerp(toQ[i], t);   // JOML: immer der kurze Weg
            this.curT[i] = new Vector3f(this.fromT[i]).lerp(toT[i], t);
        }
        sendRig(1);
    }

    /**
     * 0.26: Figur an den Koerper (Fuesse) setzen und in Blickrichtung {@code yaw} drehen. Bewegung ueber Teleport
     * (vom Client ueber 2 Ticks geglaettet), Drehung ueber die Teilmatrizen.
     */
    public void place(Location feet, float yaw) {
        if (this.displays.isEmpty() || this.at == null) return;
        Location l = feet.clone();
        l.setYaw(0);
        l.setPitch(0);
        if (l.getWorld() != this.at.getWorld() || l.distanceSquared(this.at) > 1e-4) {
            this.at = l;
            for (ItemDisplay d : this.displays) d.teleport(l);
            if (this.eyes != null) this.eyes.teleport(l);
        }
        float diff = Math.abs(((yaw - this.yaw) % 360f + 540f) % 360f - 180f);
        if (diff > 0.5f) {
            this.yaw = yaw;
            if (!blending()) {                                         // waehrend einer Ueberblendung sendet tick() ohnehin
                if (this.rig != null) sendRig(2);
                else applyMatrices(2);
            }
        }
    }

    /** SH11: einzelnes Teil ein-/ausblenden (z. B. Satans TNT, das nur beim Wurf in der Hand liegt). */
    public void partVisible(String name, boolean visible) {
        for (int i = 0; i < this.model.parts().size() && i < this.displays.size(); i++) {
            if (this.model.parts().get(i).name().equals(name)) this.displays.get(i).setVisibleByDefault(visible);
        }
    }

    /**
     * SH16 (0.53): Fassung zur Laufzeit wechseln (Satan: Glühen bei Beschwörung und Lava-Heilung). Tauscht nur das
     * Item-Modell der Teile; Haltung und Lage bleiben.
     */
    public void finish(StatueModels.Finish finish) {
        if (finish == null || finish == this.finish) return;
        this.finish = finish;
        for (int i = 0; i < this.model.parts().size() && i < this.displays.size(); i++) {
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, this.model.parts().get(i).model(finish));
            this.displays.get(i).setItemStack(stack);
        }
    }

    /** 0.68.2: Fassung und Leuchten nur eines Teils (Glutrisse breiten sich Teil fuer Teil aus). */
    public void partFinish(int index, StatueModels.Finish finish, boolean bright) {
        if (index < 0 || index >= this.displays.size()) return;
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, this.model.parts().get(index).model(finish));
        ItemDisplay d = this.displays.get(index);
        d.setItemStack(stack);
        d.setBrightness(bright ? new Display.Brightness(15, 15) : null);
    }

    /** Paket A (0.78): Helligkeit eines Teils (Block- und Himmelslicht 0..15), z. B. sanftes Aufgluehen. */
    public void partBrightness(int index, int block, int sky) {
        if (index < 0 || index >= this.displays.size()) return;
        this.displays.get(index).setBrightness(new Display.Brightness(Math.max(0, Math.min(15, block)), Math.max(0, Math.min(15, sky))));
    }

    public int partCount() {
        return this.model.parts().size();
    }

    public String partName(int index) {
        return this.model.parts().get(index).name();
    }

    /** SH16 (0.53): alle Teile voll beleuchtet (Glühen) oder wieder normal vom Licht der Umgebung. */
    public void fullbright(boolean on) {
        for (ItemDisplay d : this.displays) d.setBrightness(on ? new Display.Brightness(15, 15) : null);
    }

    public StatueModels.Finish finish() {
        return this.finish;
    }

    /** Leuchtende Augen ein/aus (Erwachen). */
    public void eyes(boolean lit) {
        this.eyesLit = lit;
        if (this.eyes == null) return;
        this.eyes.setVisibleByDefault(lit);
    }

    public boolean eyesLit() {
        return this.eyesLit;
    }

    // =====================================================================
    // Senden
    // =====================================================================

    private Matrix4f base() {
        return new Matrix4f().rotateY((float) Math.toRadians(180.0 - this.yaw)).scale(this.scale);
    }

    /** Kette aus der aktuellen Zwischenhaltung verknuepfen und jedes Teil als fertige Zerlegung senden. */
    private void sendRig(int ticks) {
        Matrix4f base = base().mul(this.rig.prefix);
        int n = this.rig.partCount();
        Matrix4f[] g = new Matrix4f[n];
        for (int i = 0; i < n; i++) {
            Matrix4f local = new Matrix4f().translation(this.curT[i]).rotate(this.curQ[i]);
            int p = this.rig.parents[i];
            g[i] = p < 0 ? local : new Matrix4f(g[p]).mul(local);   // Eltern stehen in der Liste immer vor den Kindern
        }
        for (int i = 0; i < n && i < this.displays.size(); i++) {
            send(i, this.displays.get(i), new Matrix4f(base).mul(g[i]).mul(this.rig.suffix[i]), ticks);
        }
        if (this.eyes != null && this.rig.eyePart >= 0 && this.rig.eyeSuffix != null) {
            send(this.displays.size(), this.eyes, new Matrix4f(base).mul(g[this.rig.eyePart]).mul(this.rig.eyeSuffix), ticks);
        }
    }

    /**
     * Matrix als Verschiebung + Drehung + Groesse senden. Die Matrix ist eine Drehung mal gleichmaessige Groesse;
     * so muss der Client sie nicht selbst zerlegen (seine Zerlegung ist nicht eindeutig und kann springen).
     */
    private void send(int index, ItemDisplay d, Matrix4f m, int ticks) {
        if (this.itemFlip) m.mul(ITEM_FLIP);
        Vector3f translation = m.getTranslation(new Vector3f());
        Matrix3f r = m.get3x3(new Matrix3f());
        float s = (float) Math.cbrt(r.determinant());
        Quaternionf q = new Quaternionf().setFromNormalized(r.scale(1.0f / s));
        Quaternionf last = this.sentQ[index];
        if (last != null && last.dot(q) < 0) q.mul(-1f);                  // gleiche Drehung, stetiges Vorzeichen
        this.sentQ[index] = new Quaternionf(q);
        d.setInterpolationDuration(ticks);
        d.setInterpolationDelay(0);
        d.setTransformation(new Transformation(translation, q, new Vector3f(s, s, s), new Quaternionf()));
    }

    /** Ohne Skelett (alte statues.json): ganze Matrizen, Client blendet selbst (wie 0.25.0). */
    private void applyMatrices(int ticks) {
        Matrix4f[] mats = this.model.livingPoses().get(this.pose);
        Matrix4f base = base();
        for (int i = 0; i < this.displays.size() && i < mats.length; i++) {
            Matrix4f m = new Matrix4f(base).mul(mats[i]);
            if (this.itemFlip) m.mul(ITEM_FLIP);
            ItemDisplay d = this.displays.get(i);
            d.setInterpolationDuration(ticks);
            d.setInterpolationDelay(0);
            d.setTransformationMatrix(m);
        }
        if (this.eyes != null) {
            Matrix4f m = new Matrix4f(base).mul(this.model.eyeLivingPoses().get(this.pose));
            if (this.itemFlip) m.mul(ITEM_FLIP);
            this.eyes.setInterpolationDuration(ticks);
            this.eyes.setInterpolationDelay(0);
            this.eyes.setTransformationMatrix(m);
        }
    }

    // =====================================================================
    // TP8 (0.68): Teile abloesen (Satans Keule faellt, die Figur zerbirst)
    // =====================================================================

    /** Ort der Figur (Fuesse, ohne Drehung); null vor dem Erscheinen. */
    public Location at() {
        return this.at == null ? null : this.at.clone();
    }

    /** Index des Teils mit diesem Namen, -1 wenn es fehlt. */
    public int partIndex(String name) {
        for (int i = 0; i < this.model.parts().size(); i++) if (this.model.parts().get(i).name().equals(name)) return i;
        return -1;
    }

    /** TP13: Daten eines Teils (Modelle aller Fassungen). */
    public StatueModels.Part part(int index) {
        return this.model.parts().get(index);
    }

    /** Item-Modell eines Teils in der normalen Fassung. */
    public Key partModel(int index) {
        return this.model.parts().get(index).model(StatueModels.Finish.NORMAL);
    }

    /**
     * Aktuelle Matrix eines Teils relativ zu {@link #at()} (wie gesendet, mit Item-Drehung), aus der laufenden
     * Zwischenhaltung. Ohne Skelett aus der Zielhaltung.
     */
    public Matrix4f currentMatrix(int index) {
        Matrix4f base = base();
        Matrix4f m;
        if (this.rig != null && this.curQ != null) {
            base.mul(this.rig.prefix);
            Matrix4f[] g = new Matrix4f[this.rig.partCount()];
            for (int i = 0; i <= index && i < g.length; i++) {
                Matrix4f local = new Matrix4f().translation(this.curT[i]).rotate(this.curQ[i]);
                int p = this.rig.parents[i];
                g[i] = p < 0 ? local : new Matrix4f(g[p]).mul(local);
            }
            m = new Matrix4f(base).mul(g[index]).mul(this.rig.suffix[index]);
        } else {
            m = new Matrix4f(base).mul(this.model.livingPoses().get(this.pose)[index]);
        }
        if (this.itemFlip) m.mul(ITEM_FLIP);
        return m;
    }

    /** Matrix als Verschiebung + Drehung + gleichmaessige Groesse (fuer Displays). */
    public static Transformation decompose(Matrix4f m) {
        Vector3f translation = m.getTranslation(new Vector3f());
        Matrix3f r = m.get3x3(new Matrix3f());
        float s = (float) Math.cbrt(r.determinant());
        Quaternionf q = new Quaternionf().setFromNormalized(r.scale(1.0f / s));
        return new Transformation(translation, q, new Vector3f(s, s, s), new Quaternionf());
    }

    /**
     * Die Figur zerbirst: jedes Teil fliegt von {@code center} (relativ zu {@link #at()}) weg, dreht sich und schrumpft
     * ueber {@code ticks}. Die Displays gehoeren danach dem Aufrufer (die Figur ist leer); er entfernt sie spaeter.
     */
    public List<ItemDisplay> burst(Vector3f center, float distance, int ticks, java.util.Random r) {
        List<ItemDisplay> out = new ArrayList<>();
        for (int i = 0; i < this.displays.size(); i++) {
            ItemDisplay d = this.displays.get(i);
            if (!d.isValid()) continue;
            Matrix4f m = currentMatrix(i);
            Transformation t = decompose(m);
            Vector3f pos = new Vector3f(t.getTranslation());
            Vector3f dir = new Vector3f(pos).sub(center);
            if (dir.lengthSquared() < 1e-4f) dir.set(r.nextFloat() - 0.5f, 0.5f, r.nextFloat() - 0.5f);
            dir.normalize();
            float k = distance * (0.6f + r.nextFloat() * 0.8f);
            pos.add(dir.x * k, dir.y * k + 1.0f + r.nextFloat() * 2.5f, dir.z * k);
            Quaternionf q = new Quaternionf(t.getLeftRotation()).rotateAxis((1.5f + r.nextFloat() * 2.5f) * (r.nextBoolean() ? 1 : -1),
                    new Vector3f(r.nextFloat() - 0.5f, r.nextFloat() - 0.5f, r.nextFloat() - 0.5f).normalize());
            float sc = t.getScale().x * 0.08f;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(new Transformation(pos, q, new Vector3f(sc, sc, sc), new Quaternionf()));
            d.setBrightness(new Display.Brightness(15, 15));
            out.add(d);
        }
        this.displays.clear();
        if (this.eyes != null) this.eyes.remove();
        this.eyes = null;
        return out;
    }

    // =====================================================================
    // TP11 (0.69): Michael zerfaellt Teil fuer Teil zu Staub
    // =====================================================================

    /** TP10: Matrix eines Teils in einer festen Haltung (relativ zu {@link #at()}, mit Blickrichtung, Groesse, Item-Drehung). */
    public Matrix4f poseMatrix(int pose, int index) {
        return placed(new Matrix4f(this.model.livingPoses().get(pose)[index]));
    }

    /** Item-Modell eines Teils in der aktuellen Fassung. */
    public Key partModelNow(int index) {
        return this.model.parts().get(index).model(this.finish);
    }

    /** Ein Teil ein-/ausblenden (nach Index). */
    public void partVisible(int index, boolean visible) {
        if (index >= 0 && index < this.displays.size()) this.displays.get(index).setVisibleByDefault(visible);
    }

    /**
     * Matrix relativ zu {@link #at()} fuer eine Teilmatrix im Raum der Haltungen (wie living_poses, Gierwinkel 0):
     * mit Blickrichtung, Groesse und Item-Drehung der Figur.
     */
    public Matrix4f placed(Matrix4f local) {
        Matrix4f m = base().mul(local);
        if (this.itemFlip) m.mul(ITEM_FLIP);
        return m;
    }

    /**
     * Teil zerbroeselt: sinkt um {@code sink} Bloecke und schrumpft ueber {@code ticks} auf einen Rest. Danach mit
     * {@link #partVisible(int, boolean)} ausblenden. Nur aufrufen, wenn keine Ueberblendung mehr laeuft.
     */
    public void crumble(int index, float sink, float rest, int ticks) {
        if (index < 0 || index >= this.displays.size()) return;
        ItemDisplay d = this.displays.get(index);
        if (!d.isValid()) return;
        Transformation t = decompose(currentMatrix(index));
        Vector3f pos = new Vector3f(t.getTranslation()).add(0, -sink, 0);
        float s = t.getScale().x * rest;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(pos, t.getLeftRotation(), new Vector3f(s, s, s), new Quaternionf()));
    }

    private static Quaternionf[] copyQ(Quaternionf[] a) {
        Quaternionf[] c = new Quaternionf[a.length];
        for (int i = 0; i < a.length; i++) c[i] = new Quaternionf(a[i]);
        return c;
    }

    private static Vector3f[] copyT(Vector3f[] a) {
        Vector3f[] c = new Vector3f[a.length];
        for (int i = 0; i < a.length; i++) c[i] = new Vector3f(a[i]);
        return c;
    }

    public void remove() {
        for (ItemDisplay d : this.displays) d.remove();
        this.displays.clear();
        if (this.eyes != null) this.eyes.remove();
        this.eyes = null;
    }
}
